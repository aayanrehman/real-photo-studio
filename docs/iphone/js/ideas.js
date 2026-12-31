// What a photographer would try in this place, when the light is already good. Each idea is a full set of settings.
// An idea has a goal that the app can measure. The app looks for the smallest settings that reach it, so the numbers are different in each place.
// app/.../camera/Ideas.kt does the same work. Change both together.
import { PARTS, PLAIN, RULES, changed, grade } from './light.js';

const LINE = value => Math.max(value, 0.0004) ** 2.2, stops = value => Math.log2(Math.max(value, 0.0004) / 0.18), LUMA = (r, g, b) => r * 0.299 + g * 0.587 + b * 0.114;

/** [light], [low] and [range] are in stops: the face (or the picture), the dark parts, and the distance from dark to bright. [cast] and [strength] are factors. */
const WAYS = {
  bright: { name: 'Bright and soft', why: 'Open shadows, light skin tones', light: 0.35, low: 0.5, range: -0.3 },
  golden: { name: 'Warm glow', why: 'Like the last hour of sun', light: 0.12, range: 0.15, cast: 1.12, strength: 1.12 },
  moody: { name: 'Deep and moody', why: 'Darker, with strong shadows', light: -0.4, range: 0.6, strength: 0.92 },
  vivid: { name: 'Rich color', why: 'The colors of the place stand out', range: 0.3, strength: 1.2 },
  clean: { name: 'Cool and clean', why: 'Clear whites, calm colors', light: 0.2, range: 0.2, cast: 0.93, strength: 0.94 },
};
/** The first idea fits the place best. */
const PLACES = {
  evening: ['Evening light', ['moody', 'vivid', 'golden']],
  warm: ['Warm light', ['golden', 'bright', 'moody']],
  strong: ['Strong light and shadow', ['moody', 'bright', 'vivid']],
  colorful: ['A colorful place', ['vivid', 'bright', 'moody']],
  gray: ['Soft, gray light', ['golden', 'clean', 'moody']],
  bright: ['A bright place', ['bright', 'clean', 'golden']],
  even: ['Soft, even light', ['bright', 'golden', 'moody']],
};

/** A smaller group of points is enough, and fast. */
const sample = it => ({ dots: it.points.filter((_, i) => i % 6 === 0), skin: (it.skins[0] || []).filter((_, i) => i % 2 === 0) });

/** What the eye sees in the picture with this [look]. */
function feel({ dots, skin }, look) {
  const plain = !changed(look).length, at = it => plain ? [it.r, it.g, it.b] : grade(it.r, it.g, it.b, it.close, look);
  const lights = [];
  let red = 0, blue = 0, strength = 0, colored = 0, white = 0, sum = 0;
  for (const it of dots) {
    const [r, g, b] = at(it), l = LUMA(r, g, b), high = Math.max(r, g, b), part = high ? (high - Math.min(r, g, b)) / high : 0;
    lights.push(l);
    sum += stops(LINE(l));
    if (l > 0.97) white++;
    // The same points before and after. Else a change of the light looks like a change of the color.
    if (it.l > 0.12 && it.l < 0.92) { strength += part; colored++; red += r; blue += b; }
  }
  lights.sort((a, b) => a - b);
  const low = stops(LINE(lights[Math.floor(lights.length * 0.1)])), high = stops(LINE(lights[Math.floor(lights.length * 0.92)]));
  let face = 0;
  for (const it of skin) face += stops(LINE(LUMA(...at(it))));
  return { light: skin.length ? face / skin.length : sum / dots.length, level: sum / dots.length, low, range: high - low, cast: blue ? red / blue : 1, strength: colored ? strength / colored : 0, white: white / dots.length };
}

/** The kind of light in this place, from the measured numbers. */
function placeOf(it, now) {
  if (now.level < -2.3) return 'evening';
  if (now.cast > 1.32) return 'warm';
  if (it.face ? it.face.ratio > 1.1 : now.range > 5) return 'strong';
  if (now.strength > 0.36) return 'colorful';
  if (now.strength < 0.17) return 'gray';
  return now.level > -0.7 ? 'bright' : 'even';
}

/** Three full suggestions for this place, on top of the light [base] that the app already set. */
export function ideasFor(it, base = PLAIN) {
  const some = sample(it);
  for (const dot of some.dots) dot.l = LUMA(dot.r, dot.g, dot.b);
  const now = feel(some, base), place = placeOf(it, now), [title, ways] = PLACES[place];
  const list = ways.map(key => {
    const way = WAYS[key], look = { ...base };
    /** Moves one setting in small steps until [done]. It goes back one step when the picture gets [bad]. */
    const move = (part, step, most, done, bad = () => false) => {
      for (let i = 0; i < most && !done(feel(some, look)); i++) {
        const old = look[part];
        look[part] = Math.round((old + step) * 20) / 20;
        const [, , least, top] = PARTS.find(it => it[0] === part), highest = part === 'ev' ? RULES.most : top;
        if (look[part] < least || look[part] > highest || bad(feel(some, look))) { look[part] = old; return; }
      }
    };
    const burned = seen => seen.white - now.white > RULES.burn;
    if (way.low) move('shadows', 0.05, 10, seen => seen.low - now.low >= way.low);
    // A picture with a strong contrast gets only a little more.
    if (way.range > 0) move('depth', 0.05, now.range < 5.5 ? 10 : 4, seen => seen.range - now.range >= way.range);
    if (way.range < 0) move('depth', -0.05, 5, seen => seen.range - now.range <= way.range);
    // Contrast changes the light too, so the exposure comes after it. The face never becomes too dark or white.
    if (way.light > 0) move('ev', 0.05, 12, seen => seen.light - now.light >= way.light, seen => burned(seen) || (some.skin.length && seen.light > 1.3));
    // The sky can stop the exposure. Then only the face gets the rest, as with a reflector.
    if (way.light > 0 && some.skin.length) move('face', 0.05, 8, seen => seen.light - now.light >= way.light, seen => seen.light > 1.3);
    if (way.light < 0) move('ev', -0.05, 12, seen => seen.light - now.light <= way.light, seen => some.skin.length && seen.light < Math.min(RULES.low, now.light - 0.15));
    if (!way.light) { const up = feel(some, look).light < now.light; move('ev', up ? 0.05 : -0.05, 8, seen => up ? seen.light >= now.light : seen.light <= now.light, burned); }
    // Light that is very warm already gets no more of it.
    if (way.cast > 1) { const goal = Math.min(now.cast * way.cast, Math.max(now.cast * 1.04, 1.36)); move('warmth', 0.05, 8, seen => seen.cast >= goal); }
    if (way.cast < 1) move('warmth', -0.05, 6, seen => seen.cast <= now.cast * way.cast);
    // Strong colors get only a little more.
    if (way.strength > 1) { const goal = now.strength * (now.strength > 0.4 ? 1.06 : way.strength); move('color', 0.05, 9, seen => seen.strength >= goal); }
    if (way.strength < 1) move('color', -0.05, 6, seen => seen.strength <= now.strength * way.strength);
    return { key, name: way.name, why: way.why, look };
  });
  return { place, title, list: list.filter(({ look }) => Object.keys(PLAIN).some(key => Math.abs(look[key] - base[key]) > 0.14)) };
}
