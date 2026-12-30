// The trained eye: a small model that sets the light, the contrast and the color together.
// It learned from finished photos of photographers. See tools/look/train.py on the branch train/look. It runs on the phone, and no picture leaves it.

const W = 45, H = 60;
let net = null, loading = null;

const half = v => { const e = v >> 10 & 31, m = v & 1023, s = v >> 15 ? -1 : 1; return s * (e ? 2 ** (e - 15) * (1 + m / 1024) : 2 ** -14 * m / 1024); };

/** Without the model, the measured rules in light.js work alone. */
export const load = () => loading ??= fetch(new URL('look-2.json', import.meta.url)).then(it => it.json()).then(read).catch(error => { console.warn('Look:', error?.message); loading = null; });
export const ready = () => !!net;

export function read(file) {
  const bytes = Uint8Array.from(atob(file.data), it => it.charCodeAt(0)), view = new DataView(bytes.buffer), parts = {};
  let at = 0;
  for (const name of file.order) { const size = file.shapes[name].reduce((a, b) => a * b, 1); parts[name] = Float32Array.from({ length: size }, () => { const v = half(view.getUint16(at, true)); at += 2; return v; }); }
  net = { ...file, parts };
}

/** The small picture for the model, from the 360 x 480 copy: one point is the mean of 8 x 8 points. */
export function shrink({ data, width, height }, faces) {
  const image = new Float32Array(W * H * 3), close = new Float32Array(W * H), step = width / W;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    let r = 0, g = 0, b = 0, n = 0;
    for (let py = Math.floor(y * height / H); py < Math.floor((y + 1) * height / H); py++) for (let px = Math.floor(x * step); px < Math.floor((x + 1) * step); px++) { const i = (py * width + px) * 4; r += data[i]; g += data[i + 1]; b += data[i + 2]; n++; }
    const at = y * W + x;
    image[at * 3] = r / n / 255; image[at * 3 + 1] = g / n / 255; image[at * 3 + 2] = b / n / 255;
    for (const it of faces.slice(0, 4)) { const dx = ((x + 0.5) / W - it.x) * 0.75 / it.height / 0.85, dy = ((y + 0.5) / H - it.y) / it.height / 1.15; close[at] = Math.max(close[at], Math.exp(-(dx * dx + dy * dy) * 1.1)); }
  }
  return { image, close };
}

function conv(input, channels, w, h, weight, bias) {
  const out = bias.length, nw = (w + 1) >> 1, nh = (h + 1) >> 1, result = new Float32Array(out * nw * nh);
  for (let o = 0; o < out; o++) for (let y = 0; y < nh; y++) for (let x = 0; x < nw; x++) {
    let sum = bias[o];
    for (let c = 0; c < channels; c++) for (let ky = 0; ky < 3; ky++) {
      const py = y * 2 + ky - 1;
      if (py < 0 || py >= h) continue;
      for (let kx = 0; kx < 3; kx++) { const px = x * 2 + kx - 1; if (px >= 0 && px < w) sum += input[(c * h + py) * w + px] * weight[((o * channels + c) * 3 + ky) * 3 + kx]; }
    }
    result[(o * nh + y) * nw + x] = sum > 0 ? sum : sum * 0.1;
  }
  return [result, out, nw, nh];
}

const line = (input, weight, bias) => Float32Array.from(bias, (b, o) => { let sum = b; for (let i = 0; i < input.length; i++) sum += input[i] * weight[o * input.length + i]; return sum; });

function stats(image, close) {
  const n = W * H, l = new Float32Array(n), s = new Float32Array(n), mean = [0, 0, 0], face = [0, 0, 0, 0];
  let some = 0;
  for (let i = 0; i < n; i++) {
    const r = image[i * 3], g = image[i * 3 + 1], b = image[i * 3 + 2], high = Math.max(r, g, b);
    l[i] = r * 0.299 + g * 0.587 + b * 0.114;
    s[i] = (high - Math.min(r, g, b)) / Math.max(high, 0.02);
    mean[0] += r / n; mean[1] += g / n; mean[2] += b / n;
    if (close[i] > 0.7) { some++; face[0] += l[i]; face[1] += s[i]; face[2] += r - b; }
  }
  const at = list => { const sorted = list.slice().sort(); return [0.01, 0.05, 0.25, 0.5, 0.75, 0.95, 0.99].map(q => sorted[Math.min(n - 1, Math.floor(n * q))]); };
  const d = Math.max(some, 1);
  return [...at(l), ...at(s), ...mean, face[0] / d, face[1] / d, face[2] / d, some ? 1 : 0];
}

/** The settings that a photographer would probably use, or null without the model. */
export function suggest({ image, close }) {
  if (!net) return null;
  const { parts: p, keys, low, high, oneWay } = net, n = W * H, input = new Float32Array(n * 4);
  for (let i = 0; i < n; i++) { for (let c = 0; c < 3; c++) input[c * n + i] = image[i * 3 + c] * 2 - 1; input[3 * n + i] = close[i] * 2 - 1; }
  let layer = [input, 4, W, H];
  for (const name of ['c1', 'c2', 'c3']) layer = conv(...layer, p[`${name}.weight`], p[`${name}.bias`]);
  const [deep, channels, w, h] = layer, mean = Array.from({ length: channels }, (_, c) => { let sum = 0; for (let i = 0; i < w * h; i++) sum += deep[c * w * h + i]; return sum / (w * h); });
  const inner = line([...mean, ...stats(image, close)], p['f1.weight'], p['f1.bias']).map(it => it > 0 ? it : it * 0.1);
  const last = line(inner, p['f2.weight'], p['f2.bias']);
  return Object.fromEntries(keys.map((key, i) => {
    // Some settings go only one way: face light, shadows, highlights.
    if (oneWay && (low[i] === 0 || high[i] === 0)) return [key, (low[i] || high[i]) / (1 + Math.exp(2.5 - last[i]))];
    const t = Math.tanh(last[i]);
    return [key, t > 0 ? t * high[i] : -t * low[i]];
  }));
}
