// The camera assistant. It selects the light, the zoom and the shape before the photo, one at a time.
// It never shows an invented number: each value on the screen is a value that the photo uses.
import { people } from './brain.js';
import { PLAIN, far, kindOf, planLight } from './light.js';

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

/** Selects one change at a time, when the picture is calm. */
export class Tuner {
  look = { ...USUAL };
  /** What the user refused, or set by hand. The app then leaves it alone. */
  off = new Set();
  since = {};
  rest = 0;
  setAt = null;
  kind = null;

  constructor(spec, selfie) { this.spec = spec; this.selfie = selfie; }

  /** [reading] is the light from [readLight]. The answer is one change, or null. */
  update({ reading, faces = [], body }, now, holding = false) {
    const { look, spec } = this, found = [];
    const add = (kind, to, why, more) => { if (!this.off.has(kind)) found.push({ kind, from: look[kind], to, why, ...more }); };
    const before = this.setAt, plan = this.off.has('light') || (before && Math.abs(reading.frame - before.frame) < 12 && kindOf(reading) === this.kind) ? { look: look.light, kind: this.kind } : planLight(reading);
    // A person who moves gives a new plan each time. The app waits for a calm one.
    if (this.plan && far(plan.look, this.plan)) delete this.since.light;
    this.plan = plan.look;
    // The light stays until the place changes. Without this, the picture goes up and down.
    const moved = !before || Math.abs(reading.frame - before.frame) > 22 || plan.kind !== this.kind || !before.face !== !reading.face;
    // The first reading always gives an answer. In good light the answer is "no change".
    if (before ? moved && far(plan.look, look.light) : plan.after) add('light', plan.look, plan.kind, { before: reading, after: plan.after });
    if (!holding) {
      const tall = spec ? spec.full : body?.leftAnkle && body?.rightAnkle && people({ faces }).length === 1;
      if (tall && look.shape !== '9:16') add('shape', '9:16', 'Room for the whole body');
      const zoom = this.selfie ? null : zoomFor(spec?.people > 1 ? people({ faces }) : faces, body, look.zoom, spec);
      if (zoom && zoom !== look.zoom) add('zoom', zoom, zoom > look.zoom ? 'You look small in the frame' : 'You are close now');
    }
    for (const kind of Object.keys(this.since)) if (!found.some(it => it.kind === kind)) delete this.since[kind];
    for (const it of found) this.since[it.kind] ??= now;
    if (now < this.rest) return null;
    const next = found.find(it => now - this.since[it.kind] >= STILL_MS);
    if (!next) return null;
    this.rest = now + REST_MS;
    if (next.kind === 'light') { this.setAt = { frame: reading.frame, face: reading.face }; this.kind = next.why; }
    this.use(next);
    delete this.since[next.kind];
    return next;
  }

  use({ kind, to }) { this.look = { ...this.look, [kind]: to }; }
  refuse(kind) { this.off.add(kind); this.use({ kind, to: USUAL[kind] }); }
  byHand(kind, to) { this.off.add(kind); this.use({ kind, to }); }
}
