"""Trains the small model that sets the light, the contrast and the color of a photo.

The photos come from the Unsplash Lite dataset (its terms allow the training of models for business use).
They stay on this computer: never save, print or upload a photo or its address.

A finished photo is the goal. The script makes it worse with a random change, and the model learns the settings that
bring it back. `grade` is the same work as `grade` in docs/iphone/js/light.js. Keep them the same.
"""
import base64, csv, glob, io, json, math, os, random, sys, time, zipfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np, requests, torch, torch.nn as nn, torch.nn.functional as F
from PIL import Image

random.seed(7); np.random.seed(7); torch.manual_seed(7)
W, H = 45, 60
KEYS = ['ev', 'face', 'shadows', 'highlights', 'warmth', 'depth', 'color']
LOW = torch.tensor([-1.0, 0, 0, -1, -1, -.5, -1]); HIGH = torch.tensor([1.5, .8, .8, 0, 1, .8, 1])
WEIGHT = torch.tensor([.299, .587, .114]).view(1, 3, 1, 1)
luma = lambda x: (x * WEIGHT).sum(1, keepdim=True)
smooth = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(((x - a) / (b - a)).clamp(0, 1))


def grade(x, close, p):
    ev, face, shadows, highlights, warmth, depth, color = [p[:, i].view(-1, 1, 1, 1) for i in range(7)]
    l = luma(x)
    push = ev + face * close * (1 - .75 * smooth(.72, .98, l))
    top, much = 2 ** push.clamp(min=0), (push * 3).clamp(0, 1)
    y = x.clamp(min=1e-4) ** 2.2 * 2 ** push
    soft = torch.where(y < .62, y, .62 + .38 * (1 - torch.exp(-(y - .62) / .38)) / (1 - torch.exp(-(top - .62) / .38)))
    x = (y + (soft - y) * much).clamp(1e-5, 1) ** (1 / 2.2)
    l = luma(x)
    x = x * (l + shadows * .6 * l * (1 - l) ** 3 + highlights * .12 * smooth(.5, .8, l) * (1 - smooth(.85, 1, l))) / l.clamp(min=.001)
    x = (x * torch.cat([1 + .16 * warmth, 1 + .02 * warmth, 1 - .16 * warmth], 1)).clamp(0, 1)
    x = x + (x * x * (3 - 2 * x) - x) * depth * .5
    l = luma(x)
    return (l + (x - l) * (1 + color * .6)).clamp(0, 1)


def spoil(x, close):
    """A worse picture, as a phone takes it in bad light. One in four stays as it is."""
    n = len(x); r = lambda a, b: torch.empty(n, 1, 1, 1).uniform_(a, b); on = lambda p: (torch.rand(n, 1, 1, 1) < p).float()
    keep = (torch.rand(n, 1, 1, 1) < .25).float()
    dark = on(.65) * r(-2, 0) + 0; bright = (dark == 0).float() * on(.35) * r(0, .7)
    back = on(.2) * r(-1.4, -.3) * close.amax((2, 3), keepdim=True).round()
    y = x ** 2.2 * 2 ** (dark + bright + back * close)
    tint = on(.45) * r(-1, 1); y = y * torch.cat([2 ** (tint * .4 + on(.3) * r(-.1, .1)), torch.ones(n, 1, 1, 1), 2 ** (tint * -.4 + on(.3) * r(-.1, .1))], 1)
    y = y.clamp(0, 1) ** (1 / 2.2)
    mean = luma(y).mean((2, 3), keepdim=True); y = mean + (y - mean) * (1 + on(.5) * r(-.45, .15))
    much = 1 + on(.65) * r(-.65, .5); l = luma(y); y = l + (y - l) * much
    y = (y + torch.randn_like(y) * .008).clamp(0, 1)
    # The change of the color that brings the photo back: warmth and color.
    back = torch.cat([(-tint * .75).view(-1, 1), ((1 / much - 1) / .6).view(-1, 1)], 1).clamp(-1, 1) * (1 - keep.view(-1, 1))
    return (torch.where(keep > 0, x, y) * 255).round() / 255, keep.view(-1), back


def stats(x, close):
    """Numbers of the whole picture and of the face. JavaScript makes the same ones."""
    l = luma(x).flatten(1); high, low = x.amax(1).flatten(1), x.amin(1).flatten(1); s = (high - low) / high.clamp(min=.02)
    c = close.flatten(1); skin = (c > .7).float(); some = skin.sum(1, keepdim=True)
    part = lambda v: (v * skin).sum(1, keepdim=True) / some.clamp(min=1)
    at = lambda v: torch.stack([v.sort(1).values[:, min(W * H - 1, int(W * H * q))] for q in (.01, .05, .25, .5, .75, .95, .99)], 1)
    face = torch.cat([part(l), part(s), part(x[:, 0].flatten(1)) - part(x[:, 2].flatten(1)), (some > 0).float()], 1)
    return torch.cat([at(l), at(s), x.mean((2, 3)), face], 1)


class Look(nn.Module):
    def __init__(self):
        super().__init__()
        self.c1, self.c2, self.c3 = nn.Conv2d(4, 12, 3, 2, 1), nn.Conv2d(12, 24, 3, 2, 1), nn.Conv2d(24, 32, 3, 2, 1)
        self.f1, self.f2 = nn.Linear(32 + 21, 48), nn.Linear(48, 7)
        nn.init.zeros_(self.f2.weight); nn.init.zeros_(self.f2.bias)

    def forward(self, x, close):
        y = torch.cat([x, close], 1) * 2 - 1
        for c in (self.c1, self.c2, self.c3): y = F.leaky_relu(c(y), .1)
        y = self.f2(F.leaky_relu(self.f1(torch.cat([y.mean((2, 3)), stats(x, close)], 1)), .1))
        # Some settings go only one way. They start near zero, and they can always learn.
        one, t = torch.sigmoid(y - 2.5), torch.tanh(y)
        return torch.where(LOW == 0, one * HIGH, torch.where(HIGH == 0, one * LOW, torch.where(t > 0, t * HIGH, -t * LOW)))


def fetch(url):
    for wait in (0, 1, 4):
        time.sleep(wait)
        try:
            a = requests.get(url, params={'w': 360, 'q': 85, 'fm': 'jpg'}, timeout=20)
            if a.ok: return Image.open(io.BytesIO(a.content)).convert('RGB')
        except Exception: pass


def data(limit):
    if os.path.exists('data.npz'): d = np.load('data.npz'); return d['x'], d['c'], d['who'], d['faces']
    with requests.get('https://unsplash.com/data/lite/latest', stream=True, timeout=60) as a, open('lite.zip', 'wb') as f:
        for part in a.iter_content(1 << 20): f.write(part)
    with zipfile.ZipFile('lite.zip') as z: z.extractall('lite')
    csv.field_size_limit(1 << 30)
    def rows(name):
        for path in glob.glob(f'lite/**/{name}.*sv*', recursive=True):
            with open(path, encoding='utf8') as f: yield from csv.DictReader(f, delimiter='\t')
    words = {'portrait', 'person', 'people', 'woman', 'man', 'face', 'human', 'girl', 'boy', 'couple', 'friends', 'smile'}
    people = {}
    for it in rows('keywords'):
        if it['keyword'].lower() in words: people[it['photo_id']] = people.get(it['photo_id'], 0) + 1
    photos = list(rows('photos')); random.shuffle(photos)
    photos.sort(key=lambda it: -(people.get(it['photo_id'], 0) > 1)); photos = photos[:limit]
    print('photos', len(photos), 'with people', sum(people.get(it['photo_id'], 0) > 1 for it in photos), flush=True)
    import mediapipe as mp
    from mediapipe.tasks import python as tasks
    finder = tasks.vision.FaceDetector.create_from_options(tasks.vision.FaceDetectorOptions(base_options=tasks.BaseOptions(model_asset_path='face.tflite'), min_detection_confidence=.6))
    xs, cs, who, count = [], [], [], []
    gx, gy = np.meshgrid((np.arange(W) + .5) / W, (np.arange(H) + .5) / H)
    with ThreadPoolExecutor(24) as pool:
        for it, im in zip(photos, pool.map(lambda it: fetch(it['photo_image_url']), photos)):
            if im is None: continue
            boxes = [b.bounding_box for b in finder.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.array(im))).detections]
            w, h = im.size; cw = min(w, h * .75); ch = cw / .75
            mx, my = (np.mean([b.origin_x + b.width / 2 for b in boxes]), np.mean([b.origin_y + b.height / 2 for b in boxes])) if boxes else (w / 2, h / 2)
            x0, y0 = min(max(mx - cw / 2, 0), w - cw), min(max(my - ch * .4, 0), h - ch)
            small = np.array(im.crop((int(x0), int(y0), int(x0 + cw), int(y0 + ch))).resize((W * 4, H * 4), Image.BILINEAR), np.float32)
            # A gray photo has no color to learn.
            if (small.max(2) - small.min(2)).mean() < 6: continue
            close = np.zeros((H, W), np.float32); near = 0
            for b in sorted(boxes, key=lambda b: -b.height)[:4]:
                fx, fy, fh = (b.origin_x + b.width / 2 - x0) / cw, (b.origin_y + b.height / 2 - y0) / ch, b.height / ch * 1.1
                if not (0 < fx < 1 and 0 < fy < 1) or fh < .04: continue
                near += 1; close = np.maximum(close, np.exp(-(((gx - fx) * .75 / fh / .85) ** 2 + ((gy - fy) / fh / 1.15) ** 2) * 1.1))
            xs.append(small.reshape(H, 4, W, 4, 3).mean((1, 3)).round().astype(np.uint8)); cs.append(close.astype(np.float32)); who.append(it['photographer_username']); count.append(near)
            if len(xs) % 2000 == 0: print(len(xs), flush=True)
    names = {n: i for i, n in enumerate(sorted(set(who)))}
    d = np.stack(xs), np.stack(cs), np.array([names[n] for n in who]), np.array(count)
    np.savez('data.npz', x=d[0], c=d[1], who=d[2], faces=d[3]); return d


def error(a, b, close):
    """The mean difference in brightness and color, 0 to 255. The face counts four times."""
    weight = 1 + 3 * close; la, lb = luma(a), luma(b)
    return ((a - b).abs().mean(1, keepdim=True) * weight).mean((1, 2, 3)) + 1.5 * (((a - la) - (b - lb)).abs().mean(1, keepdim=True) * weight).mean((1, 2, 3))


def main(limit, minutes):
    x, c, who, faces = data(limit)
    x = torch.from_numpy(x).permute(0, 3, 1, 2); c = torch.from_numpy(c).unsqueeze(1); faces = torch.from_numpy(faces)
    # A photographer is in the training or in the test, never in both.
    test = torch.from_numpy(np.isin(who, np.random.permutation(who.max() + 1)[:max(1, (who.max() + 1) // 8)]))
    train = (~test).nonzero().view(-1); test = test.nonzero().view(-1)
    print('train', len(train), 'test', len(test), 'with a face', int((faces > 0).sum()), flush=True)
    model = Look(); best = Look(); start, step, top = time.time(), 0, 1e9
    print('parameters', sum(p.numel() for p in model.parameters()))
    optimizer = torch.optim.AdamW(model.parameters(), 2e-3, weight_decay=1e-4)
    odds = 1 + 2 * (faces[train] > 0).float()
    torch.manual_seed(1); bad = [(lambda g, k: (g, k, *spoil(g, k)))(x[t].float() / 255, c[t]) for t in test.split(256)]
    def score(net):
        net.eval()
        with torch.no_grad(): return torch.cat([error(grade(s, k, net(s, k)), g, k) for g, k, s, _, _ in bad])
    while time.time() - start < minutes * 60:
        part = min(1, (time.time() - start) / minutes / 60)
        for g in optimizer.param_groups: g['lr'] = 2e-3 * (.02 + .98 * .5 * (1 + math.cos(math.pi * part)))
        i = train[torch.multinomial(odds, 64, replacement=True)]; goal, close = x[i].float() / 255, c[i]
        if random.random() < .5: goal, close = goal.flip(3), close.flip(3)
        have, _, back = spoil(goal, close); model.train(); p = model(have, close)
        # A small price for each change, so that the model changes nothing without a reason.
        loss = error(grade(have, close, p), goal, close).mean() + .0004 * p.abs().sum(1).mean() + .015 * F.smooth_l1_loss(p[:, [4, 6]], back, beta=.3)
        optimizer.zero_grad(); loss.backward(); nn.utils.clip_grad_norm_(model.parameters(), 1.); optimizer.step(); step += 1
        if step % (1500 if minutes > 2 else 50) == 0:
            now = score(model).mean().item() * 255
            print(f'{step} {time.time() - start:.0f}s train {loss.item() * 255:.2f} test {now:.2f}', flush=True)
            if now < top: top = now; best.load_state_dict(model.state_dict())
    report(best, bad, score); save(best)


def report(net, bad, score):
    goal, close, have, keep, back = [torch.cat(v) for v in zip(*bad)]
    with torch.no_grad(): p = torch.cat([net(a, b) for a, b in zip(have.split(256), close.split(256))]); after = score(net) * 255
    before = error(have, goal, close) * 255
    # A usual "auto" button: it stretches the picture from dark to bright.
    flat = luma(have).flatten(1).sort(1).values; lo, hi = flat[:, 27].view(-1, 1, 1, 1), flat[:, -28].view(-1, 1, 1, 1)
    auto = error(((have - lo) / (hi - lo).clamp(min=.1)).clamp(0, 1), goal, close) * 255
    spoiled, kept = keep == 0, keep > 0; r = {}
    r['spoiled'] = {'before': before[spoiled].mean().item(), 'model': after[spoiled].mean().item(), 'usual auto': auto[spoiled].mean().item(), 'better than before %': (after < before)[spoiled].float().mean().item() * 100}
    r['good photos'] = {'model changes by': after[kept].mean().item(), 'usual auto changes by': auto[kept].mean().item(), 'settings, middle': dict(zip(KEYS, p[kept].abs().median(0).values.tolist())), 'settings, 90 %': dict(zip(KEYS, p[kept].abs().quantile(.9, 0).tolist()))}
    for i, k, name in ((0, 4, 'warmth'), (1, 6, 'color')):
        a, b = p[spoiled][:, k], back[spoiled][:, i]; big = b.abs() > .3
        r[f'{name}, right direction when it was clearly wrong, %'] = ((a * b)[big] > 0).float().mean().item() * 100
        r[f'{name}, part of the error that it removes'] = (1 - (a - b)[big].abs().mean() / b[big].abs().mean()).item()
    r['settings, spread on spoiled photos'] = dict(zip(KEYS, p[spoiled].std(0).tolist()))
    # Dark and light skin must get the same care. The groups come from the finished photo.
    skin = (close > .7).float(); some = skin.sum((1, 2, 3)); level = lambda v: (luma(v) * skin).sum((1, 2, 3)) / some.clamp(min=1)
    done = grade(have, close, p); has = some > 0; g = level(goal); cut = g[has].quantile(torch.tensor([.25, .5, .75]))
    for name, a, b in (('darkest faces', 0, cut[0]), ('dark', cut[0], cut[1]), ('light', cut[1], cut[2]), ('lightest faces', cut[2], 2)):
        for kind, mask in (('good photos', kept), ('spoiled', spoiled)):
            m = has & (g >= a) & (g < b) & mask
            r[f'{name}, {kind}'] = {'photos': int(m.sum()), 'face brighter than the photographer made it, 0 to 255': ((level(done) - g)[m].mean() * 255).item(), 'before': ((level(have) - g)[m].mean() * 255).item()}
    text = json.dumps(r, indent=1, default=float); print(text); open('report.json', 'w').write(text)


def save(net):
    net.eval(); parts = {k: v.numpy().astype('<f4') for k, v in net.state_dict().items()}
    out = {'about': 'Settings for a photo. Trained with tools/look/train.py on the Unsplash Lite Dataset.', 'oneWay': True, 'keys': KEYS, 'low': LOW.tolist(), 'high': HIGH.tolist(),
           'shapes': {k: list(v.shape) for k, v in parts.items()}, 'order': list(parts), 'data': base64.b64encode(b''.join(v.astype('<f2').tobytes() for v in parts.values())).decode()}
    json.dump(out, open('look.json', 'w'))
    # Made pictures, not photos, to check that JavaScript gives the same answers.
    checks = []
    with torch.no_grad():
        for v in parts: net.state_dict()[v].copy_(torch.from_numpy(parts[v].astype('<f2').astype('<f4')))
        for i in range(4):
            gy, gx = torch.meshgrid(torch.linspace(0, 1, H), torch.linspace(0, 1, W), indexing='ij')
            a = torch.stack([(gx * (i + 1) * 60 + 20) % 256, (gy * 200 + i * 17) % 256, ((gx + gy) * 90 + i * 40) % 256]).floor()
            k = torch.exp(-(((gx - .5) / .2) ** 2 + ((gy - .4) / .2) ** 2)) * (i % 2); k = (k * 255).round() / 255
            checks.append({'image': a.permute(1, 2, 0).int().flatten().tolist(), 'close': k.flatten().tolist(), 'settings': net(a[None] / 255, k[None, None])[0].tolist()})
    json.dump(checks, open('checks.json', 'w'))


if __name__ == '__main__': main(int(sys.argv[1]), float(sys.argv[2]))
