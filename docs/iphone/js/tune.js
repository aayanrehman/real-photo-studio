// The camera assistant. It selects the light, the zoom and the shape before the photo, one at a time.
// It never shows an invented number: each value on the screen is a value that the photo uses.
import { people } from './brain.js';
import { PLAIN, changed, far, fits, kindOf, planLight } from './light.js';

export const USUAL = { light: PLAIN, zoom: 1, shape: '4:3' };
const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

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
/** A new place gets a new light fast. An empty picture loses its zoom, but not when a face is hidden for a moment. */
const MOVED_MS = 350, EMPTY_MS = 2000;

/** Selects one change at a time, when the picture is calm. */
export class Tuner {
  look = { ...USUAL };
  /** What the user refused, or set by hand. The app then leaves it alone. */
  off = new Set();
  since = {};
  rest = 0;
  setAt = null;
  kind = null;
  /** The light that the app selected. The ideas start from it. */
  auto = PLAIN;

  constructor(spec, selfie) { this.spec = spec; this.selfie = selfie; }

  /** [reading] is the light from [readLight]. The answer is one change, or null. */
  update({ reading, faces = [], body }, now, holding = false) {
    const { look, spec } = this, found = [];
    const add = (kind, to, why, more) => { if (!this.off.has(kind)) found.push({ kind, from: look[kind], to, why, ...more }); };
    this.release(reading, now);
    const before = this.setAt, tint = before && (Math.abs(Math.log2(reading.cast / before.cast)) > 0.2 || Math.abs(reading.strength - before.strength) > 0.06);
    const plan = this.off.has('light') || (before && !tint && Math.abs(reading.frame - before.frame) < 12 && kindOf(reading) === this.kind) ? { look: look.light, kind: this.kind } : planLight(reading);
    // A person who moves gives a new plan each time. The app waits for a calm one.
    if (this.plan && far(plan.look, this.plan)) delete this.since.light;
    this.plan = plan.look;
    // The light stays until the place changes. Without this, the picture goes up and down.
    const moved = !before || tint || Math.abs(reading.frame - before.frame) > 22 || plan.kind !== this.kind || !before.face !== !reading.face;
    // The first reading always gives an answer. In good light the answer is "no change".
    if (before ? moved && far(plan.look, look.light) : plan.after) add('light', plan.look, plan.kind, { title: plan.title, before: reading, after: plan.after, again: !!before, news: plan.kind !== this.kind });
    if (!holding) {
      const tall = spec ? spec.full : body?.leftAnkle && body?.rightAnkle && people({ faces }).length === 1;
      if (tall && look.shape !== '9:16') add('shape', '9:16', 'Room for the whole body');
      const zoom = this.selfie ? null : zoomFor(spec?.people > 1 ? people({ faces }) : faces, body, look.zoom, spec);
      if (!faces.length && look.zoom > 1) add('zoom', 1, 'Nobody is in the picture');
      if (zoom && zoom !== look.zoom) add('zoom', zoom, zoom > look.zoom ? 'You look small in the frame' : 'You are close now');
    }
    for (const kind of Object.keys(this.since)) if (!found.some(it => it.kind === kind)) delete this.since[kind];
    for (const it of found) this.since[it.kind] ??= now;
    const wait = it => it.again ? MOVED_MS : it.kind === 'zoom' && !faces.length ? EMPTY_MS : STILL_MS;
    const next = found.find(it => (it.again || now >= this.rest) && now - this.since[it.kind] >= wait(it));
    if (!next) return null;
    // The same problem with a different amount needs no new card.
    next.quiet = next.again && (!next.news || now < this.rest);
    if (!next.quiet) this.rest = now + REST_MS;
    if (next.kind === 'light') { this.setAt = { frame: reading.frame, face: reading.face, cast: reading.cast, strength: reading.strength }; this.kind = next.why; this.auto = next.to; }
    this.use(next);
    delete this.since[next.kind];
    return next;
  }

  /** The light for the photo itself. The place can change between the last measurement and the press, so the photo has the last word. */
  final(reading) {
    const { light } = this.look;
    if (this.off.has('light') || (!reading.small && fits(reading, light))) return light;
    const { look } = planLight(reading);
    // A small difference is only noise. The photo is then the same as the screen.
    return reading.small && !far(look, light) ? light : look;
  }

  /** What the user set by hand is for this place. In a clearly different light, the app works again. "Reset" and "Undo" stay. */
  release(reading, now) {
    if (!this.off.has('light') || !changed(this.look.light).length) return;
    const place = this.hand ??= { frame: reading.frame };
    if (Math.abs(reading.frame - place.frame) < 40) { place.since = null; return; }
    place.since ??= now;
    if (now - place.since < STILL_MS) return;
    this.off.delete('light');
    this.hand = this.setAt = this.kind = null;
  }

  use({ kind, to }) { this.look = { ...this.look, [kind]: to }; }
  refuse(kind) { this.off.add(kind); this.use({ kind, to: USUAL[kind] }); }
  byHand(kind, to) { this.off.add(kind); this.hand = null; this.use({ kind, to }); }
}
