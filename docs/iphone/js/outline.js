// Makes the 3D shape of a pose from any picture: a white edge, and soft light and shade inside. The same method as in the Android app.

import * as eyes from './eyes.js';
import { people, specOf } from './brain.js';

const WIDTH = 540, HEIGHT = 720;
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
export async function readPose(file) {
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

  const mask = await maskOf(framed, faces);
  const [small, smallPen] = canvasOf(WIDTH, HEIGHT);
  smallPen.drawImage(framed, 0, 0, WIDTH, HEIGHT);
  const { data } = smallPen.getImageData(0, 0, WIDTH, HEIGHT), light = new Float32Array(WIDTH * HEIGHT);
  for (let i = 0; i < light.length; i++) light[i] = (data[i * 4] * 0.3 + data[i * 4 + 1] * 0.59 + data[i * 4 + 2] * 0.11) / 255;
  const drawn = draw(mask, light, WIDTH, HEIGHT, faces);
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

/** The model sees 256 points in each direction. One look at each person gives a sharper edge than one look at all. */
async function maskOf(framed, faces) {
  const w = framed.width, h = framed.height;
  const parts = [{ x: 0, y: 0, w, h }];
  for (const face of faces.slice(0, 5)) {
    const head = face.height * h, x = clamp(face.x * w - head * 2, 0, w), right = clamp(face.x * w + head * 2, 0, w), y = clamp((face.y - face.height * 1.1) * h, 0, h), bottom = Math.min(h, y + head * 8.6);
    if ((right - x) * (bottom - y) < w * h * 0.7) parts.push({ x, y, w: right - x, h: bottom - y });
  }
  const images = parts.map(it => {
    const [canvas, pen] = canvasOf(256, 256);
    pen.drawImage(framed, it.x, it.y, it.w, it.h, 0, 0, 256, 256);
    const image = pen.getImageData(0, 0, 256, 256);
    canvas.width = canvas.height = 0;
    return image;
  });
  const masks = await eyes.mask(images);
  const all = new Float32Array(WIDTH * HEIGHT);
  masks.forEach((mask, index) => {
    // The whole picture finds the people when they are large. The parts replace it when they are small.
    const part = parts[index];
    if (index === 0 && parts.length > 1) return;
    const value = (x, y) => mask.values[clamp(y, 0, mask.height - 1) * mask.width + clamp(x, 0, mask.width - 1)];
    for (let y = 0; y < HEIGHT; y++) for (let x = 0; x < WIDTH; x++) {
      const u = ((x + 0.5) / WIDTH * w - part.x) / part.w, v = ((y + 0.5) / HEIGHT * h - part.y) / part.h;
      if (u < 0 || v < 0 || u >= 1 || v >= 1) continue;
      const mx = u * mask.width - 0.5, my = v * mask.height - 0.5, l = Math.floor(mx), t = Math.floor(my), a = mx - l, b = my - t;
      const it = (value(l, t) * (1 - a) + value(l + 1, t) * a) * (1 - b) + (value(l, t + 1) * (1 - a) + value(l + 1, t + 1) * a) * b;
      const i = y * WIDTH + x;
      if (it > all[i]) all[i] = it;
    }
  });
  return all;
}

const EDGE = 4, DEEP = 46;

/** Pixels: a white edge with a dark line around it, and the light and the folds of the body inside. */
function draw(mask, light, wide, high, faces) {
  const smooth = blur(blur(mask, wide, high, 3), wide, high, 3), size = wide * high;
  const some = new Uint8Array(size);
  for (let i = 0; i < size; i++) some[i] = smooth[i] > 0.5 ? 1 : 0;
  const people = largeParts(some, wide, high, largest => largest / 10);
  if (!people.some(it => it)) return null;
  // A small hole is a mistake of the mask. The space between an arm and the body is larger.
  const space = largeParts(people.map(it => 1 - it), wide, high, () => size / 200), body = space.map(it => 1 - it);
  const within = distance(body, wide, high, 1), around = distance(body, wide, high, 0);
  // A round body: high in the middle, low at the edge. The light comes from the top left.
  const rise = new Float32Array(size);
  for (let i = 0; i < size; i++) rise[i] = body[i] ? Math.sqrt(Math.min(within[i], DEEP) / DEEP) : 0;
  const round = blur(blur(rise, wide, high, 5), wide, high, 5);
  const fine = blur(blur(light, wide, high, 6), wide, high, 6), broad = blur(blur(light, wide, high, 24), wide, high, 24);
  const out = new Uint8ClampedArray(size * 4);
  const at = (x, y) => round[clamp(y, 0, high - 1) * wide + clamp(x, 0, wide - 1)];
  for (let y = 0; y < high; y++) for (let x = 0; x < wide; x++) {
    const i = y * wide + x;
    if (!body[i]) { out[i * 4 + 3] = clamp(1 - (around[i] - 0.5) / 5, 0, 1) * 0.55 * 255; continue; }
    // The edge of the picture is not an edge of the body.
    const cut = x < 5 || x >= wide - 5 || y >= high - 5 || y < 5, edge = cut ? 0 : clamp(1 - (within[i] - EDGE), 0, 1);
    const slope = (at(x + 3, y) - at(x - 3, y)) * 1.1 + (at(x, y + 3) - at(x, y - 3)) * 0.8;
    // No folds on a face, so that the face of the other person does not lie on the face of the user.
    let clear = 9;
    for (const it of faces) clear = Math.min(clear, Math.hypot((x / wide - it.x) / it.width, (y / high - it.y) / it.height));
    const fold = clamp((fine[i] - broad[i]) * 0.9, -0.16, 0.16) * clamp((clear - 0.75) / 0.35, 0, 1);
    const shade = clamp(0.14 + slope * 1.9 + fold, -0.38, 0.42);
    out[i * 4] = out[i * 4 + 1] = out[i * 4 + 2] = shade >= 0 ? 255 : 255 * edge;
    out[i * 4 + 3] = Math.max(edge, Math.abs(shade)) * 255;
  }
  return out;
}

/** The mean of a square, one direction at a time. */
function blur(source, wide, high, reach) {
  const pass = (from, count, length, step, next) => {
    const to = new Float32Array(from.length);
    for (let line = 0; line < count; line++) {
      const start = line * next;
      let sum = 0;
      for (let i = -reach; i <= reach; i++) sum += from[start + clamp(i, 0, length - 1) * step];
      for (let i = 0; i < length; i++) {
        to[start + i * step] = sum / (2 * reach + 1);
        sum += from[start + Math.min(i + reach + 1, length - 1) * step] - from[start + Math.max(i - reach, 0) * step];
      }
    }
    return to;
  };
  return pass(pass(source, high, wide, 1, wide), wide, high, wide, 1);
}

/** The distance from each pixel to the nearest pixel of the other kind. */
function distance(body, wide, high, kind) {
  const far = new Float32Array(body.length);
  for (let i = 0; i < far.length; i++) far[i] = body[i] === kind ? 1e6 : 0;
  const near = (i, x, y, dx, dy, cost) => { if (x + dx >= 0 && x + dx < wide && y + dy >= 0 && y + dy < high) far[i] = Math.min(far[i], far[i + dy * wide + dx] + cost); };
  for (let y = 0; y < high; y++) for (let x = 0; x < wide; x++) { const i = y * wide + x; near(i, x, y, -1, 0, 1); near(i, x, y, 0, -1, 1); near(i, x, y, -1, -1, 1.414); near(i, x, y, 1, -1, 1.414); }
  for (let y = high - 1; y >= 0; y--) for (let x = wide - 1; x >= 0; x--) { const i = y * wide + x; near(i, x, y, 1, 0, 1); near(i, x, y, 0, 1, 1); near(i, x, y, 1, 1, 1.414); near(i, x, y, -1, 1, 1.414); }
  return far;
}

/** Removes the small parts. [least] gets the size of the largest part, and gives the smallest size to keep. */
function largeParts(body, wide, high, least) {
  const part = new Int32Array(body.length), queue = new Int32Array(body.length), sizes = [0];
  for (let start = 0; start < body.length; start++) {
    if (!body[start] || part[start]) continue;
    const name = sizes.length;
    let count = 0, next = 0;
    queue[count++] = start;
    part[start] = name;
    const visit = j => { if (body[j] && !part[j]) { part[j] = name; queue[count++] = j; } };
    while (next < count) {
      const i = queue[next++], x = i % wide;
      if (x > 0) visit(i - 1);
      if (x < wide - 1) visit(i + 1);
      if (i >= wide) visit(i - wide);
      if (i < wide * (high - 1)) visit(i + wide);
    }
    sizes.push(count);
  }
  const limit = least(Math.max(...sizes));
  return body.map((it, i) => it && sizes[part[i]] >= limit ? 1 : 0);
}
