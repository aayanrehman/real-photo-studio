// The camera assistant. It measures the live picture and selects the light, the zoom, the shape and the color.
// It never shows an invented number: each value on the screen is a value that the photo uses.
import { people } from './brain.js';

/** Light in steps of a camera, as a factor for the pixels. */
export const gainOf = ev => 2 ** (ev / 2.2);
export const USUAL = { ev: 0, zoom: 1, shape: '4:3', rich: false };
const RICH = { saturate: 1.16, contrast: 1.04 };
const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

/** The same look for the live picture. The browser uses the parts in this order, and [develop] does too. */
export const filterOf = ({ ev, rich }) => [ev ? `brightness(${gainOf(ev).toFixed(3)})` : '', rich ? `contrast(${RICH.contrast}) saturate(${RICH.saturate})` : ''].filter(Boolean).join(' ') || 'none';

/** Writes the look in the photo. It works on a few rows at a time, because an iPhone has little memory for a page. */
export function develop(pen, width, height, { ev, rich }) {
  if (!ev && !rich) return;
  const gain = gainOf(ev), c = rich ? RICH.contrast : 1, s = rich ? RICH.saturate : 1;
  const curve = Uint8ClampedArray.from({ length: 256 }, (_, i) => (Math.min(255, Math.round(i * gain)) - 127.5) * c + 127.5);
  const [rr, rg, rb, gr, gg, gb, br, bg, bb] = [0.213 + 0.787 * s, 0.715 - 0.715 * s, 0.072 - 0.072 * s, 0.213 - 0.213 * s, 0.715 + 0.285 * s, 0.072 - 0.072 * s, 0.213 - 0.213 * s, 0.715 - 0.715 * s, 0.072 + 0.928 * s];
  for (let top = 0; top < height; top += 256) {
    const part = pen.getImageData(0, top, width, Math.min(256, height - top)), data = part.data;
    for (let i = 0; i < data.length; i += 4) {
      const r = curve[data[i]], g = curve[data[i + 1]], b = curve[data[i + 2]];
      if (s === 1) { data[i] = r; data[i + 1] = g; data[i + 2] = b; continue; }
      data[i] = rr * r + rg * g + rb * b;
      data[i + 1] = gr * r + gg * g + gb * b;
      data[i + 2] = br * r + bg * g + bb * b;
    }
    pen.putImageData(part, 0, top);
  }
}

/** Measures the color and the range of the light. [bars] is the real light graph. [top] is the brightest part that still has detail. */
export function toneOf({ data, width, height }) {
  const bars = new Array(9).fill(0), all = new Uint32Array(256), swatches = [[], [], []];
  let strength = 0, colored = 0, count = 0;
  for (let y = 3; y < height; y += 8) for (let x = 3; x < width; x += 8) {
    const i = (y * width + x) * 4, r = data[i], g = data[i + 1], b = data[i + 2], value = r * 0.3 + g * 0.59 + b * 0.11;
    all[Math.round(value)]++; count++;
    bars[Math.min(8, Math.floor(value / 28.4))]++;
    if (value > 30 && value < 235) { const high = Math.max(r, g, b); strength += (high - Math.min(r, g, b)) / high; colored++; }
    swatches[Math.min(2, Math.floor(y / height * 3))].push(i);
  }
  let left = (count - all.slice(250).reduce((a, b) => a + b, 0)) * 0.03, top = 249;
  while (top > 60 && (left -= all[top]) > 0) top--;
  const most = Math.max(...bars);
  return { bars: bars.map(it => it / most), top, strength: colored ? strength / colored : 0, swatches: swatches.map(list => {
    // The strongest color of each third of the picture.
    let best = list[0], power = -1;
    for (const i of list) { const it = Math.max(data[i], data[i + 1], data[i + 2]) - Math.min(data[i], data[i + 1], data[i + 2]); if (it > power) { power = it; best = i; } }
    return `rgb(${data[best]},${data[best + 1]},${data[best + 2]})`;
  }) };
}

/** The best light for this picture, in thirds, from -0.7 to +1. The skin alone never decides. */
export function lightFor(light, tone) {
  const room = 2.2 * Math.log2(250 / tone.top);
  let want = 0;
  // Strong colors in the dark are neon signs or a sunset. That light is the reason for the photo.
  if (tone.strength > 0.35 && (light.face == null || light.face > 55)) return 0;
  if (light.face != null && light.blownFace < 0.05 && light.frame - light.face > 40) want = 2.2 * Math.log2(Math.min(1.37, (light.frame - 15) / light.face));
  else if (light.frame < 80) want = 2.2 * Math.log2(95 / Math.max(light.frame, 45));
  else if (light.frame > 185 && light.blownBackground < 0.05 && light.blownFace > 0.02) want = -0.67;
  // A night picture stays a night picture.
  want = clamp(want, -0.67, light.frame < 45 ? 0.67 : 1);
  if (want > 0) want = Math.min(want, Math.max(0, room) + (light.blownBackground > 0.05 ? 0.67 : 0));
  return Math.round(want * 3) / 3;
}

/** The best zoom. The pose gives the size of the face. Null: no change. */
export function zoomFor(faces, body, zoom, spec) {
  const face = faces[0];
  if (!face || spec?.inHand) return null;
  const low = spec ? spec.height[0] : 0.1, high = spec ? spec.height[1] : 0.5;
  const inside = z => faces.every(it => {
    const k = z / zoom, x = 0.5 + (it.x - 0.5) * k, y = 0.5 + (it.y - 0.5) * k;
    return x - it.width * k / 2 > 0.03 && x + it.width * k / 2 < 0.97 && y - it.height * k * 0.75 > 0.02 && y < 0.7 && (!spec || (y > spec.y[0] && y < spec.y[1]));
  });
  const round = value => Math.round(value * 10) / 10;
  if (zoom > 1 && (face.height > high || !inside(zoom))) return Math.max(1, round(zoom * Math.min(0.8, (low + high) / 2 / face.height)));
  if (face.height >= (spec ? low : 0.17)) return null;
  // A photo that shows the shoes must keep them.
  const feet = Math.max(body?.leftAnkle?.y ?? 0, body?.rightAnkle?.y ?? 0);
  if (!spec && (feet || faces.length > 1)) return null;
  const want = round(clamp(zoom * (spec ? low * 1.2 : 0.22) / face.height, 1, 2));
  return want / zoom >= 1.15 && face.height * want / zoom >= low && inside(want) && (!spec?.full || 0.5 + (feet - 0.5) * want / zoom < 0.96) ? want : null;
}

const STILL_MS = 900, REST_MS = 2700;

/** Selects one change at a time, when the picture is calm. */
export class Tuner {
  look = { ...USUAL };
  /** What the user refused, or set by hand. The app then leaves it alone. */
  off = new Set();
  offered = false;
  since = {};
  rest = 0;
  setAt = null;

  constructor(spec, selfie) { this.spec = spec; this.selfie = selfie; }

  /** [seen] has the light, the tone, the faces and the body. The answer is one change, or null. */
  update(seen, now, holding = false) {
    const { light, tone, faces = [], body } = seen, { look, spec } = this;
    const found = [];
    const add = (kind, to, why, ask) => { if (!this.off.has(kind) && to !== look[kind]) found.push({ kind, from: look[kind], to, why, ask }); };
    if (!holding) {
      if (spec ? spec.full : body?.leftAnkle && body?.rightAnkle && people({ faces }).length === 1) add('shape', '9:16', 'Room for the whole body');
      const zoom = this.selfie ? null : zoomFor(spec?.people > 1 ? people({ faces }) : faces, body, look.zoom, spec);
      if (zoom) add('zoom', zoom, zoom > look.zoom ? 'You look small in the frame' : 'You are close now');
    }
    const ev = lightFor(light, tone);
    // The light stays until the place changes. Without this, the picture goes up and down.
    if (Math.abs(ev - look.ev) > 0.34 || (this.setAt == null && ev)) if (this.setAt == null || Math.abs(light.frame - this.setAt) > 22) add('ev', ev, ev > look.ev ? (light.face != null && light.frame - light.face > 40 ? 'The light is behind you' : 'It is a bit dark') : 'It is very bright');
    // This question comes last, when the person is in the frame.
    if (!found.length && faces.length && !look.rich && !this.offered && tone.strength > 0.045 && tone.strength < 0.12 && light.frame > 60) add('rich', true, 'The colors look flat', true);
    for (const kind of Object.keys(this.since)) if (!found.some(it => it.kind === kind)) delete this.since[kind];
    for (const it of found) this.since[it.kind] ??= now;
    if (now < this.rest) return null;
    const next = found.find(it => now - this.since[it.kind] >= (it.ask ? 2 * STILL_MS : STILL_MS));
    if (!next) return null;
    this.rest = now + (next.ask ? 0 : REST_MS);
    if (next.ask) this.offered = true;
    if (next.kind === 'ev') this.setAt = light.frame;
    if (!next.ask) this.use(next);
    delete this.since[next.kind];
    return next;
  }

  use({ kind, to }) { this.look = { ...this.look, [kind]: to }; }
  refuse(kind) { this.off.add(kind); this.look = { ...this.look, [kind]: USUAL[kind] }; }
  byHand(kind, value) { this.off.add(kind); this.look = { ...this.look, [kind]: value }; }
}
