// Makes the 3D outline of a pose from any picture, with the same method that made the outlines of the app.

import * as eyes from './eyes.js';
import { people, specOf } from './brain.js';

const WIDTH = 600, HEIGHT = 800, SIZE = WIDTH * HEIGHT;
const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

function canvasOf(width, height) {
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  return [canvas, canvas.getContext('2d', { willReadFrequently: true })];
}
const toBlob = (canvas, type, quality) => new Promise((done, fail) => canvas.toBlob(it => it ? done(it) : fail(new Error('No picture')), type, quality));

/** The picture, upright, and not larger than the guide needs. */
async function open(file) {
  const image = new Image(), address = URL.createObjectURL(file);
  try {
    image.src = address;
    await image.decode();
    const scale = Math.min(1, 1280 / Math.max(image.naturalWidth, image.naturalHeight));
    const [canvas, pen] = canvasOf(Math.round(image.naturalWidth * scale), Math.round(image.naturalHeight * scale));
    pen.drawImage(image, 0, 0, canvas.width, canvas.height);
    return canvas;
  } finally {
    URL.revokeObjectURL(address);
  }
}

/** Returns null when there is no person with a face. */
export async function readPose(file, tell = () => {}) {
  const photo = await open(file);
  const pixels = it => it.getContext('2d').getImageData(0, 0, it.width, it.height);
  const first = await eyes.still(pixels(photo));
  const found = first.faces.length ? people(first).slice(0, 8) : [];
  if (!found.length) return null;

  // The guide expects the people in the middle of a 3:4 picture. A screenshot is taller, and a film picture is wider.
  const w = photo.width, h = photo.height;
  const middle = (Math.min(...found.map(it => it.x - it.width / 2)) + Math.max(...found.map(it => it.x + it.width / 2))) / 2 * w;
  const top = Math.min(...found.map(it => it.y - it.height)) * h, tall = w / 0.75;
  const frame = tall < h ? { x: middle - w / 2, y: clamp(top - tall * 0.04, 0, h - tall), w, h: tall } : { x: middle - h * 0.375, y: 0, w: h * 0.75, h };
  const high = Math.min(960, Math.round(frame.h)), wide = Math.round(high * 0.75), k = high / frame.h;
  const [framed, pen] = canvasOf(wide, high);
  pen.fillStyle = '#808080';
  pen.fillRect(0, 0, wide, high);
  pen.drawImage(photo, -frame.x * k, -frame.y * k, w * k, h * k);

  // The detector reads the picture again in its new frame. So all positions are those of the camera picture.
  const reading = await eyes.still(pixels(framed));
  const faces = reading.faces.length ? people(reading).slice(0, 8) : [];
  if (!faces.length) return null;

  tell('Finding the edges');
  // An iPhone has little memory for one page. So only one model runs at a time from here.
  eyes.rest();
  const mask = await maskOf(framed, faces);
  const depth = await depthOf(framed, tell);
  const [small, smallPen] = canvasOf(WIDTH, HEIGHT);
  smallPen.drawImage(framed, 0, 0, WIDTH, HEIGHT);
  const { data } = smallPen.getImageData(0, 0, WIDTH, HEIGHT), light = new Float32Array(SIZE);
  for (let i = 0; i < SIZE; i++) light[i] = (data[i * 4] * 0.3 + data[i * 4 + 1] * 0.59 + data[i * 4 + 2] * 0.11) / 255;
  const drawn = draw(mask, light, depth && scaled(resize(depth)), faces.length);
  if (!drawn) return null;
  smallPen.putImageData(new ImageData(drawn, WIDTH, HEIGHT), 0, 0);
  const shape = await toBlob(small, 'image/png');

  // The picture without the gray space beside it.
  const x = clamp(-frame.x * k, 0, wide), right = clamp((w - frame.x) * k, 0, wide);
  const [shown, shownPen] = canvasOf(Math.max(1, Math.round(right - x)), high);
  shownPen.drawImage(framed, -Math.round(x), 0);
  const picture = await toBlob(shown, 'image/jpeg', 0.9);
  for (const it of [photo, framed, small, shown]) it.width = it.height = 0;
  return { spec: specOf({ faces, body: reading.body }), people: faces.length, picture, shape };
}

const CRASHED = 'depthRuns';
/** The distance of each point, or null when this phone cannot measure it. */
function depthOf(framed, tell) {
  // When the phone closed the page during the last measurement, do not try again.
  try { if (localStorage.getItem(CRASHED)) return null; } catch { /* No memory of it. */ }
  const [canvas, pen] = canvasOf(392, 518);
  pen.drawImage(framed, 0, 0, 392, 518);
  const image = pen.getImageData(0, 0, 392, 518);
  canvas.width = canvas.height = 0;
  return new Promise(done => {
    let worker, timer;
    const mark = on => { try { on ? localStorage.setItem(CRASHED, '1') : localStorage.removeItem(CRASHED); } catch { /* A private window. */ } };
    const end = result => { clearTimeout(timer); worker?.terminate(); window.removeEventListener('pagehide', left); mark(false); done(result); };
    // The user closed the page. That is not a crash.
    const left = () => mark(false);
    const limit = ms => { clearTimeout(timer); timer = setTimeout(() => end(null), ms); };
    window.addEventListener('pagehide', left);
    try {
      worker = new Worker(new URL('./depth.js', import.meta.url), { type: 'module' });
      worker.onerror = event => { event.preventDefault?.(); end(null); };
      worker.onmessage = ({ data }) => {
        if (data.percent != null) {
          tell(data.percent < 100 ? `Getting the outline tool, only this first time: ${data.percent}%` : 'Drawing the outline');
          limit(60_000);
          if (data.percent >= 100) mark(true);
        } else {
          if (data.error) console.warn('Depth:', data.error);
          end(data.result || null);
        }
      };
      limit(60_000);
      worker.postMessage({ image });
    } catch { end(null); }
  });
}

/** The model sees 256 points in each direction. One look at each person gives a sharper edge than one look at all. */
async function maskOf(framed, faces) {
  const w = framed.width, h = framed.height;
  const parts = [{ x: 0, y: 0, w, h }];
  for (const face of faces.slice(0, 5)) {
    const head = face.height * h, x = clamp(face.x * w - head * 2, 0, w), right = clamp(face.x * w + head * 2, 0, w), y = clamp((face.y - face.height * 1.1) * h, 0, h), bottom = Math.min(h, y + head * 8.6);
    if ((right - x) * (bottom - y) < w * h * 0.7) parts.push({ x, y, w: right - x, h: bottom - y });
  }
  const masks = await eyes.mask(parts.map(it => {
    const [canvas, pen] = canvasOf(256, 256);
    pen.drawImage(framed, it.x, it.y, it.w, it.h, 0, 0, 256, 256);
    const image = pen.getImageData(0, 0, 256, 256);
    canvas.width = canvas.height = 0;
    return image;
  }));
  const person = new Float32Array(SIZE), face = new Float32Array(SIZE), weight = new Float32Array(SIZE);
  masks.forEach((mask, index) => {
    const part = parts[index];
    for (let y = 0; y < HEIGHT; y++) for (let x = 0; x < WIDTH; x++) {
      const u = ((x + 0.5) / WIDTH * w - part.x) / part.w, v = ((y + 0.5) / HEIGHT * h - part.y) / part.h;
      if (u < 0 || v < 0 || u >= 1 || v >= 1) continue;
      // The middle of a part is more certain than its edge. An edge of the picture is not an edge of the part.
      const edge = Math.min(part.x > 1 ? u : 1, part.x + part.w < w - 1 ? 1 - u : 1, part.y > 1 ? v : 1, part.y + part.h < h - 1 ? 1 - v : 1);
      const much = index ? 4 * clamp(edge / 0.15, 0, 1) : parts.length > 1 ? 0.35 : 1, i = y * WIDTH + x;
      person[i] += sample(mask.person, mask.width, mask.height, u, v) * much;
      face[i] += sample(mask.face, mask.width, mask.height, u, v) * much;
      weight[i] += much;
    }
  });
  for (let i = 0; i < SIZE; i++) { person[i] /= weight[i]; face[i] /= weight[i]; }
  return { person, face };
}

function sample(values, w, h, u, v) {
  const x = clamp(u * w - 0.5, 0, w - 1.001), y = clamp(v * h - 0.5, 0, h - 1.001), l = Math.floor(x), t = Math.floor(y), a = x - l, b = y - t, k = t * w + l;
  return (values[k] * (1 - a) + values[k + 1] * a) * (1 - b) + (values[k + w] * (1 - a) + values[k + w + 1] * a) * b;
}
const resize = ({ values, width, height }) => {
  const out = new Float32Array(SIZE);
  for (let y = 0; y < HEIGHT; y++) for (let x = 0; x < WIDTH; x++) out[y * WIDTH + x] = sample(values, width, height, (x + 0.5) / WIDTH, (y + 0.5) / HEIGHT);
  return out;
};

/** Moves the soft edge of the mask to the real edge in the guide: the photo, or the depth. (Guided filter, He and others.) */
function follow(mask, guide, reach, soft) {
  const mean = it => blur(it, reach, 1), times = (a, b) => a.map((it, i) => it * b[i]);
  const g = mean(guide), m = mean(mask), gg = mean(times(guide, guide)), gm = mean(times(guide, mask));
  const slope = gm.map((it, i) => (it - g[i] * m[i]) / (gg[i] - g[i] * g[i] + soft));
  const base = m.map((it, i) => it - slope[i] * g[i]), a = mean(slope), b = mean(base);
  return mask.map((_, i) => clamp(a[i] * guide[i] + b[i], 0, 1));
}

/** The mean of a square, one direction at a time. */
function blur(source, reach, times = 2) {
  let from = source;
  const pass = (count, length, step, next) => {
    const to = new Float32Array(SIZE);
    for (let line = 0; line < count; line++) {
      const start = line * next;
      let sum = 0;
      for (let i = -reach; i <= reach; i++) sum += from[start + clamp(i, 0, length - 1) * step];
      for (let i = 0; i < length; i++) {
        to[start + i * step] = sum / (2 * reach + 1);
        sum += from[start + Math.min(i + reach + 1, length - 1) * step] - from[start + Math.max(i - reach, 0) * step];
      }
    }
    from = to;
  };
  for (let i = 0; i < times; i++) { pass(HEIGHT, WIDTH, 1, WIDTH); pass(WIDTH, HEIGHT, WIDTH, 1); }
  return from;
}

/** Calls [use] with the points of each connected part, and tells if the part touches the edge of the picture. */
function parts(inside, around, use) {
  const seen = new Uint8Array(SIZE), queue = new Int32Array(SIZE);
  for (let start = 0; start < SIZE; start++) {
    if (seen[start] || !inside(start)) continue;
    let count = 0, next = 0, edge = false;
    queue[count++] = start;
    seen[start] = 1;
    while (next < count) {
      const i = queue[next++], x = i % WIDTH, y = i / WIDTH | 0;
      if (!x || !y || x === WIDTH - 1 || y === HEIGHT - 1) edge = true;
      for (let dy = -1; dy < 2; dy++) for (let dx = -1; dx < 2; dx++) {
        if (!around && dx && dy || x + dx < 0 || x + dx >= WIDTH || y + dy < 0 || y + dy >= HEIGHT) continue;
        const j = i + dy * WIDTH + dx;
        if (!seen[j] && inside(j)) { seen[j] = 1; queue[count++] = j; }
      }
    }
    use(queue.subarray(0, count), edge);
  }
}
const step = (from, to, value) => { const x = clamp((value - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); };
const slopeOf = (it, i, far) => Math.hypot(it[i + far] - it[i - far], it[i + far * WIDTH] - it[i - far * WIDTH]);

/** The same drawing as the outlines of the app (design/outlines/draw.html): thin lines where the depth jumps, and light on the round parts. */
function draw({ person, face }, light, depth, count) {
  let soft = follow(person, light, 9, 0.0008);
  if (depth) { const by = follow(person, depth, 9, 0.0004); soft = soft.map((it, i) => (it + by[i]) / 2); }
  soft = blur(soft, 2);
  const body = Uint8Array.from(soft, it => it > 0.5 ? 1 : 0), all = [];
  parts(i => body[i], false, it => all.push(it.slice()));
  const most = Math.max(0, ...all.map(it => it.length));
  if (most < SIZE / 200) return null;
  for (const it of all) if (it.length < most / 8) for (const i of it) body[i] = 0;
  // A small hole is a mistake of the mask. The space between an arm and the body is larger.
  parts(i => !body[i], false, (it, edge) => { if (it.length < 700 && !edge) for (const i of it.slice()) body[i] = 1; });
  const mask = blur(Float32Array.from(body), 2), skin = blur(face, 6);

  const line = new Float32Array(SIZE), glow = new Float32Array(SIZE), dark = new Float32Array(SIZE), edge = new Float32Array(SIZE);
  if (depth) {
    let low = 1e9, high = -1e9;
    for (let i = 0; i < SIZE; i++) if (mask[i] > 0.95) { low = Math.min(low, depth[i]); high = Math.max(high, depth[i]); }
    const flat = depth.map(it => (it - low) / (high - low || 1)), fine = blur(flat, 1), broad = blur(flat, count > 1 ? 4 : 6);
    // Friends need more lines between them.
    const [from, to] = count > 1 ? [0.028, 0.085] : [0.045, 0.12];
    each(2, i => { if (mask[i] > 0.5) line[i] = step(from, to, slopeOf(fine, i, 2)); });
    specks(line, 300);
    each(2, i => {
      if (mask[i] < 0.03) return;
      const gx = (broad[i + 2] - broad[i - 2]) * 55, gy = (broad[i + 2 * WIDTH] - broad[i - 2 * WIDTH]) * 55, up = 1 / Math.sqrt(1 + gx * gx + gy * gy);
      const lit = (gx * 0.55 + gy * 0.6 + 0.58) * up, rim = 0.62 * (1 - up) ** 1.1 + 0.38 * step(0.45, 1, lit), inside = step(0.4, 0.7, mask[i]), clear = 1 - 0.65 * skin[i];
      glow[i] = inside * Math.min(1, clear * (0.03 + 0.5 * rim) + 0.75 * line[i] * (1 - 0.5 * skin[i]));
      dark[i] = inside * clear * 0.3 * step(0.42, -0.1, lit);
    });
  } else {
    // No depth on this phone: only the sharp edge, and a little light near it. Never a soft shape.
    const near = blur(mask, 10);
    each(2, i => { if (mask[i] > 0.5) { const gx = near[i + 2] - near[i - 2], gy = near[i + 2 * WIDTH] - near[i - 2 * WIDTH]; glow[i] = clamp(0.05 + (gx + gy) * 1.3, 0, 0.3); dark[i] = clamp(-(gx + gy) * 1.3, 0, 0.22); } });
  }
  each(1, i => { edge[i] = step(0.1, 0.3, slopeOf(mask, i, 1)); });
  specks(edge, 300);
  const halo = blur(edge.map((it, i) => Math.max(it, glow[i] > 0.5 ? glow[i] : 0)), 3);
  const out = new Uint8ClampedArray(SIZE * 4);
  for (let i = 0; i < SIZE; i++) {
    const white = Math.max(glow[i], edge[i]), black = Math.min(0.5, Math.max(dark[i], halo[i] * 0.75)), sum = white + black * (1 - white);
    out[i * 4] = out[i * 4 + 1] = out[i * 4 + 2] = sum ? 255 * white / sum : 0;
    out[i * 4 + 3] = 255 * sum;
  }
  return out;
}

function each(border, use) { for (let y = border; y < HEIGHT - border; y++) for (let x = border; x < WIDTH - border; x++) use(y * WIDTH + x); }
/** Removes the short pieces of line that do not help the user. */
function specks(line, least) { parts(i => line[i] >= 0.22, true, it => { if (it.length < least) for (const i of it) line[i] = 0; }); }
/** From 0 to 1, so that all pictures have the same limits. */
function scaled(it) {
  let low = 1e9, high = -1e9;
  for (const value of it) { low = Math.min(low, value); high = Math.max(high, value); }
  return it.map(value => (value - low) / (high - low || 1));
}
