// The light of the photo. It works as a photographer does: measure the face in stops, change only what is out of range, and measure again.
// The rules and their sources are in docs/HANDOFF.md, "The rules of the light".
import * as trained from './look.js';

/** No change. [ev] and [face] are in stops. The others are parts of 1, and can be negative. */
export const PLAIN = { ev: 0, face: 0, shadows: 0, highlights: 0, warmth: 0, depth: 0, color: 0 };
export const PARTS = [['ev', 'Exposure', -1.5, 1.5], ['face', 'Face light', 0, 1.5], ['shadows', 'Shadows', 0, 1], ['highlights', 'Highlights', -1, 0], ['warmth', 'Warmth', -1, 1], ['depth', 'Contrast', -0.5, 1], ['color', 'Color', -1, 1]];

export const RULES = {
  /** Zone IV to zone VI holds the faces of all people. A face below it gets more light, up to [goal]. In stops from middle gray. */
  low: -1, goal: -0.5,
  /** A dark face in good light has bright points. A face in the shade has none. So dark skin in good light stays as it is. */
  shine: 0,
  /** The two sides of a face: 2:1 to 4:1 is a usual portrait. From 3.5:1, the dark side gets light until 3:1. In stops. */
  ratio: 1.8, ratioGoal: 1.55,
  /** From the dark to the bright parts of the picture: 3 stops is flat, 4 is normal. */
  flat: 3, normal: 3.7,
  /** The part of the picture that may become pure white because of the app. */
  burn: 0.01,
  /** More than this gives a photo with noise. Then the person needs a real light. */
  most: 1.3,
  /** More light than this on the face alone makes a ring around the head. More fill than this looks painted. */
  mostFace: 0.8, mostFill: 0.6,
};
const MIDDLE = 0.18, clamp = (value, low = 0, high = 1) => Math.min(high, Math.max(low, value));
const LINE = Float32Array.from({ length: 256 }, (_, i) => (i / 255) ** 2.2);
const stops = value => Math.log2(Math.max(value, 0.0004) / MIDDLE);
const smooth = (a, b, x) => { const t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); };
const luma = (r, g, b) => r * 0.299 + g * 0.587 + b * 0.114;

/** The same work as the shader below, for one point. The plan uses it to measure its own result. Values are 0 to 1. */
export function grade(r, g, b, close, look) {
  let l = luma(r, g, b);
  const push = look.ev + look.face * close * (1 - 0.75 * smooth(0.72, 0.98, l)), gain = 2 ** push, top = 2 ** Math.max(push, 0), much = clamp(push * 3);
  const tone = value => {
    const x = value ** 2.2 * gain;
    const soft = x < 0.62 ? x : 0.62 + 0.38 * (1 - Math.exp(-(x - 0.62) / 0.38)) / (1 - Math.exp(-(top - 0.62) / 0.38));
    return clamp(x + (soft - x) * much) ** (1 / 2.2);
  };
  r = tone(r); g = tone(g); b = tone(b);
  l = luma(r, g, b);
  const k = (l + look.shadows * 0.6 * l * (1 - l) ** 3 + look.highlights * 0.12 * smooth(0.5, 0.8, l) * (1 - smooth(0.85, 1, l))) / Math.max(l, 0.001);
  const bend = value => { const x = clamp(value); return x + (x * x * (3 - 2 * x) - x) * look.depth * 0.5; };
  r = bend(r * k * (1 + 0.16 * look.warmth)); g = bend(g * k * (1 + 0.02 * look.warmth)); b = bend(b * k * (1 - 0.16 * look.warmth));
  l = luma(r, g, b);
  const part = 1 + look.color * 0.6;
  return [clamp(l + (r - l) * part), clamp(l + (g - l) * part), clamp(l + (b - l) * part)];
}

/** Takes points from a small picture. [faces] can be empty. X, Y and the sizes are parts of the picture. */
export function readLight(image, faces = []) {
  const { data, width, height } = image;
  const main = faces[0], points = [], step = 6, wide = width / height;
  const near = (x, y) => faces.some(it => Math.abs(x - it.x) < it.width * 0.8 && y > it.y - it.height * 0.85);
  let sum = 0, red = 0, blue = 0, strength = 0, colored = 0;
  const point = (px, py) => {
    const i = (py * width + px) * 4, x = (px + 0.5) / width, y = (py + 0.5) / height;
    let close = 0;
    for (const it of faces.slice(0, 4)) { const dx = (x - it.x) * wide / it.height / 0.85, dy = (y - it.y) / it.height / 1.15; close = Math.max(close, Math.exp(-(dx * dx + dy * dy) * 1.1)); }
    return { r: data[i] / 255, g: data[i + 1] / 255, b: data[i + 2] / 255, x, y, close };
  };
  for (let py = 1; py < height; py += step) for (let px = 1; px < width; px += step) {
    const it = point(px, py), value = luma(it.r, it.g, it.b) * 255, high = Math.max(it.r, it.g, it.b), part = high ? (high - Math.min(it.r, it.g, it.b)) / high : 0;
    // The sky, a window or a lamp. Clothes are not a light, so the search stops at the chin.
    it.behind = !near(it.x, it.y) && (!main || it.y < main.y + main.height * 0.6);
    points.push(it);
    sum += value;
    if (value > 30 && value < 235) { strength += part; colored++; if (part < 0.5 && !near(it.x, it.y)) { red += it.r; blue += it.b; } }
  }
  // Each face gets its own close points: the skin, with no hair and no background.
  const skins = faces.slice(0, 4).map(it => {
    const list = [], fx = it.width * 0.34, y0 = it.y - it.height * 0.22, y1 = it.y + it.height * 0.32, sx = Math.max(1, Math.round(fx * width / 12)), sy = Math.max(1, Math.round((y1 - y0) * height / 24));
    for (let py = Math.max(0, Math.round(y0 * height)); py < Math.min(height, y1 * height); py += sy) for (let px = Math.max(0, Math.round((it.x - fx) * width)); px < Math.min(width, (it.x + fx) * width); px += sx) list.push({ ...point(px, py), left: (px + 0.5) / width < it.x });
    return list;
  }).filter(it => it.length > 20);
  const reading = { points, skins, frame: sum / points.length, cast: blue ? red / blue : 1, strength: colored ? strength / colored : 0 };
  if (trained.ready()) reading.small = trained.shrink(image, faces);
  return Object.assign(reading, measure(reading, PLAIN));
}

/** The numbers of a photographer, in stops from middle gray, for the picture with this [look]. */
export function measure({ points, skins }, look) {
  const plain = !changed(look).length, light = it => { const [r, g, b] = plain ? [it.r, it.g, it.b] : grade(it.r, it.g, it.b, it.close, look); return LINE[Math.round(luma(r, g, b) * 255)]; };
  const middle = list => 2 ** (list.reduce((all, it) => all + Math.log2(Math.max(it, 0.0004)), 0) / (list.length || 1));
  const at = (sorted, part) => sorted[Math.min(sorted.length - 1, Math.floor(sorted.length * part))];
  const all = points.map(light).sort((a, b) => a - b), white = LINE[248];
  let back = 0, bright = 0;
  for (const it of points) if (it.behind) { back++; if (light(it) >= LINE[244]) bright++; }
  const faces = skins.map(list => {
    const values = list.map(light), sorted = [...values].sort((a, b) => a - b), l = middle(values.filter((_, i) => list[i].left)), r = middle(values.filter((_, i) => !list[i].left));
    return { level: stops(middle(values)), shine: stops(at(sorted, 0.93)), ratio: Math.abs(Math.log2(l / r)), side: r > l ? 1 : -1, burned: sorted.filter(it => it >= white).length / sorted.length };
  });
  // In a group, the face with the least light needs the help.
  const face = faces.length ? faces.reduce((a, b) => need(b) > need(a) ? b : a) : null;
  return { face, range: stops(at(all, 0.95)) - stops(at(all, 0.05)), top: stops(at(all, 0.98)), level: stops(middle(all)), burned: all.filter(it => it >= white).length / all.length, bright: back ? bright / back : 0 };
}

/** How many stops of light a face misses. Zero for a face in range, and for dark skin in good light. */
const need = it => it.level < RULES.low && it.shine < RULES.shine ? Math.min(RULES.goal - it.level, RULES.shine + 0.5 - it.shine) : 0;

/** A dark face gets light until here. This is more than the lowest limit, so that the face looks good and not only correct. */
const enough = it => it.level >= RULES.goal - 0.05 || it.shine >= RULES.shine + 0.5;

/** What a photographer sees first. */
export function kindOf(it) {
  if (it.face) {
    if (need(it.face) > 0) return it.bright > 0.07 ? 'behind' : 'dark';
    if (it.face.burned > 0.06) return 'hard';
    if (it.face.ratio > RULES.ratio) return 'side';
  } else if (it.level < -2.6 && it.top < 0.3) return 'dark';
  // A plain wall is flat by nature. Only a photo of a person needs the contrast.
  return it.face && it.range < RULES.flat ? 'flat' : 'good';
}

/** The words for each problem. [ask] is what the person can do. It is better than any correction. */
export const WORDS = {
  dark: it => [it.face ? 'Your face is too dark' : 'The picture is too dark', 'Face a window or a lamp'],
  behind: () => ['The light is behind you', 'Turn around, so that it falls on your face'],
  hard: () => ['Part of your face is pure white', 'Step into the shade'],
  side: () => ['One side of your face is too dark', 'Turn your face to the light'],
  flat: () => ['The picture is flat', null],
  good: () => ['The light is good', null],
};

/** A change that nobody can see is no change. */
const TOUCH = { ev: 0.15, face: 0.15, shadows: 0.1, highlights: 0.15, warmth: 0.1, depth: 0.1, color: 0.1 };

/** The settings of the trained model, all together. The measured rules then stop each change that goes too far. */
function planTrained(it) {
  const kind = kindOf(it), look = { ...PLAIN }, wish = trained.suggest(it.small);
  for (const [key, , low, high] of PARTS) if (Math.abs(wish[key]) >= TOUCH[key]) look[key] = Math.round(clamp(wish[key], low, high) * 20) / 20;
  look.ev = clamp(look.ev, -1, RULES.most); look.face = clamp(look.face, 0, RULES.mostFace); look.shadows = clamp(look.shadows, 0, RULES.mostFill);
  // Neon and an evening keep their color.
  if (it.strength > 0.34) look.warmth = clamp(look.warmth, -0.15, 0.15);
  const less = (key, bad) => { while (look[key] > 0 && bad(measure(it, look))) look[key] = Math.max(0, Math.round((look[key] - 0.1) * 20) / 20); };
  if (it.face && need(it.face) === 0) {
    // This face has good light. So nobody makes it brighter: dark skin stays dark skin.
    const brighter = now => now.face.level - it.face.level > 0.35;
    less('face', brighter); less('ev', brighter); less('shadows', brighter);
  }
  less('ev', now => now.burned - it.burned > RULES.burn);
  // A face that is still too dark gets the rest of the light.
  if (it.face && need(it.face) > 0) for (const [key, most] of [['ev', RULES.most], ['face', RULES.mostFace]]) while (look[key] < most) {
    const now = measure(it, look);
    if (enough(now.face) || (key === 'ev' && now.burned - it.burned > RULES.burn)) break;
    look[key] = Math.min(most, Math.round((look[key] + 0.1) * 20) / 20);
  }
  for (const key of Object.keys(look)) if (Math.abs(look[key]) < 0.05) look[key] = 0;
  return { kind, look, title: titleOf(kind, look), before: it, after: measure(it, look) };
}

/** Names the largest change, when the light on the face is not the problem. */
function titleOf(kind, look) {
  if (kind !== 'good' || !changed(look).length) return null;
  const [key] = changed(look).map(([name]) => name).sort((a, b) => Math.abs(look[b]) / TOUCH[b] - Math.abs(look[a]) / TOUCH[a]), up = look[key] > 0;
  return { ev: up ? 'A little dark' : 'Too bright', face: 'Your face needs light', shadows: 'The shadows are too dark', highlights: 'The bright parts are too strong', warmth: up ? 'The colors are too cold' : 'The colors are too yellow', depth: up ? 'Not enough contrast' : 'Too much contrast', color: up ? 'The colors are weak' : 'The colors are too strong' }[key];
}

/** The settings for this light. Each one is the smallest value that brings the measured picture into the range. */
export function planLight(it) {
  if (it.small) return planTrained(it);
  const kind = kindOf(it), look = { ...PLAIN };
  /** The smallest value, in steps, that passes the test. */
  const find = (key, from, to, step, good) => { for (let value = from; value <= to + 0.001; value += step) { look[key] = Math.round(value * 20) / 20; if (good(measure(it, look))) return; } };
  if (kind === 'dark' || kind === 'behind') {
    const done = now => now.face ? need(now.face) === 0 && now.face.level >= RULES.goal - 0.05 || now.face.shine >= RULES.shine + 0.5 : now.top >= 1.2 || now.level >= -1.6;
    // First the exposure of the whole picture. It stops before the bright parts lose their detail.
    let last = 0;
    for (let ev = 0.1; ev <= RULES.most + 0.001; ev += 0.1) {
      look.ev = Math.round(ev * 10) / 10;
      const now = measure(it, look);
      if (now.burned - it.burned > RULES.burn) { look.ev = last; break; }
      last = look.ev;
      if (done(now)) break;
    }
    // Then only the face, as with a reflector.
    if (it.face && !done(measure(it, look))) find('face', 0.1, RULES.mostFace, 0.1, done);
  }
  if (it.face && kind !== 'hard' && measure(it, look).face.ratio > RULES.ratio) find('shadows', 0.1, RULES.mostFill, 0.1, now => now.face.ratio <= RULES.ratioGoal);
  if (kind === 'flat') find('depth', 0.1, 0.6, 0.1, now => now.range >= RULES.normal);
  // The phone sets the white balance. The app removes only a part of a strong cast, and never the color of neon or an evening.
  if (it.strength < 0.34) {
    if (it.cast > 1.55) look.warmth = -Math.round(clamp(Math.log2(it.cast / 1.35) * 0.7, 0, 0.6) * 10) / 10;
    if (it.cast < 0.87) look.warmth = Math.round(clamp(Math.log2(1.02 / it.cast) * 0.9, 0, 0.6) * 10) / 10;
  }
  return { kind, look, before: it, after: measure(it, look) };
}

/** Tells if these settings are still right for this picture. If not, the light changed. */
export function fits(it, look) {
  const plain = !changed(look).length;
  if (kindOf(it) === 'good') return plain;
  const after = measure(it, look);
  return !plain && kindOf(after) === 'good' && after.burned - it.burned <= RULES.burn * 2;
}

export const changed = look => PARTS.filter(([key]) => Math.abs(look[key]) > 0.04);
export const far = (a, b) => PARTS.some(([key]) => Math.abs(a[key] - b[key]) > (key === 'ev' || key === 'face' ? 0.35 : 0.25));

const WIPE_MS = 1500;
const VERTEX = 'attribute vec2 p; varying vec2 uv; void main() { uv = vec2(p.x + 1., 1. - p.y) * .5; gl_Position = vec4(p, 0., 1.); }';
const FRAGMENT = `precision highp float;
varying vec2 uv; uniform sampler2D image; uniform vec4 faces[4]; uniform float aspect, ev, face, shadows, highlights, warmth, depth, color, wipe;
const vec3 W = vec3(.299, .587, .114);
void main() {
  vec3 c = texture2D(image, uv).rgb;
  if (uv.x > wipe) { gl_FragColor = vec4(c, 1.); return; }
  float l = dot(c, W), near = 0.;
  for (int i = 0; i < 4; i++) { vec2 d = (uv - faces[i].xy) * vec2(aspect, 1.) / max(faces[i].z, .001) / vec2(.85, 1.15); near = max(near, faces[i].w * exp(-dot(d, d) * 1.1)); }
  // The light for the face must not make a ring on a bright wall behind the head.
  near *= 1. - .75 * smoothstep(.72, .98, l);
  float push = ev + face * near;
  vec3 x = pow(c, vec3(2.2)) * exp2(push);
  // Bright parts bend, as on film. They do not become a white hole.
  float top = exp2(max(push, 0.));
  vec3 soft = .62 + .38 * (1. - exp(-(x - .62) / .38)) / (1. - exp(-(top - .62) / .38));
  x = mix(x, mix(x, soft, step(.62, x)), clamp(push * 3., 0., 1.));
  c = pow(clamp(x, 0., 1.), vec3(1. / 2.2));
  l = dot(c, W);
  // White stays white. Only the parts just below it become darker, else a window looks gray.
  float t = l + shadows * .6 * l * pow(1. - l, 3.) + highlights * .12 * smoothstep(.5, .8, l) * (1. - smoothstep(.85, 1., l));
  c *= t / max(l, .001);
  c *= vec3(1. + .16 * warmth, 1. + .02 * warmth, 1. - .16 * warmth);
  c = clamp(c, 0., 1.);
  c = mix(c, c * c * (3. - 2. * c), depth * .5);
  c = mix(vec3(dot(c, W)), c, 1. + color * .6);
  gl_FragColor = vec4(clamp(c, 0., 1.), 1.);
}`;

/** Draws the camera picture with the light. The live picture and the photo use the same code, so they are the same. */
export class Studio {
  now = { ...PLAIN };
  goal = { ...PLAIN };
  faces = [];
  /** The user holds the button to see the picture without the light. */
  before = false;

  constructor(canvas, video) {
    this.canvas = canvas;
    this.video = video;
    canvas.addEventListener('webglcontextlost', event => { event.preventDefault(); this.gl = null; this.lost = true; canvas.hidden = true; });
    canvas.addEventListener('webglcontextrestored', () => { this.lost = false; });
  }

  /** False on a phone without graphics for the page. The photo then stays as the camera sees it. */
  ready() {
    if (this.gl) return true;
    if (this.lost || this.broken) return false;
    const gl = this.canvas.getContext('webgl', { alpha: false, antialias: false, depth: false, powerPreference: 'low-power' });
    if (!gl) { this.broken = true; return false; }
    const program = gl.createProgram();
    for (const [type, code] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]]) { const it = gl.createShader(type); gl.shaderSource(it, code); gl.compileShader(it); gl.attachShader(program, it); }
    gl.linkProgram(program);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) { console.warn('Light:', gl.getProgramInfoLog(program)); this.broken = true; return false; }
    gl.useProgram(program);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0);
    gl.bindAttribLocation(program, 0, 'p');
    gl.vertexAttribPointer(gl.getAttribLocation(program, 'p'), 2, gl.FLOAT, false, 0, 0);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    for (const [name, value] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, name, value);
    this.at = Object.fromEntries(['faces', 'aspect', 'wipe', ...Object.keys(PLAIN)].map(name => [name, gl.getUniformLocation(program, name)]));
    this.gl = gl;
    return true;
  }

  /** [wipe] is the part of the picture, from the left, that has the light. */
  draw(source, width, height, look, faces, wipe = 2) {
    const { gl, canvas, at } = this;
    if (canvas.width !== width || canvas.height !== height) { canvas.width = width; canvas.height = height; }
    gl.viewport(0, 0, width, height);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, source);
    gl.uniform1f(at.aspect, width / height);
    gl.uniform1f(at.wipe, wipe);
    for (const key of Object.keys(PLAIN)) gl.uniform1f(at[key], look[key]);
    gl.uniform4fv(at.faces, Float32Array.from({ length: 16 }, (_, i) => { const it = faces[i >> 2]; return it ? [it.x, it.y, it.height, it.on ?? 1][i % 4] : 0; }));
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }

  /** Shows the new light. With [show], it comes in from one side, so that the user sees before and after. */
  set(look, show) {
    this.goal = { ...look };
    if (show && changed(look).length) { this.now = { ...look }; this.since = performance.now(); }
    if (!this.running) this.loop();
  }

  /** The faces in parts of the full camera picture. They move slowly too, so that the light does not jump. */
  follow(faces) {
    this.faces = faces.slice(0, 4).map(face => {
      const old = this.faces.find(it => Math.hypot(it.x - face.x, it.y - face.y) < face.height);
      return { x: face.x, y: face.y, height: face.height, on: 1, sx: old?.sx ?? face.x, sy: old?.sy ?? face.y, sh: old?.sh ?? face.height };
    });
  }

  loop() {
    this.running = true;
    let last = performance.now();
    const step = () => {
      const { video, canvas } = this, time = performance.now(), part = 1 - Math.exp(-(time - last) / 260);
      last = time;
      let still = true;
      for (const key of Object.keys(PLAIN)) { this.now[key] += (this.goal[key] - this.now[key]) * part; if (Math.abs(this.goal[key] - this.now[key]) > 0.004) still = false; else this.now[key] = this.goal[key]; }
      for (const it of this.faces) { it.sx += (it.x - it.sx) * part; it.sy += (it.y - it.sy) * part; it.sh += (it.height - it.sh) * part; }
      let wipe = this.since ? (time - this.since) / WIPE_MS : 2;
      if (wipe >= 1) { this.since = 0; wipe = 2; } else { wipe = wipe * wipe * (3 - 2 * wipe); still = false; }
      const plain = still && !changed(this.goal).length;
      if (this.off || plain || !this.ready()) { canvas.hidden = true; this.running = false; return; }
      if (video.videoWidth && video.readyState >= 2) {
        // The screen does not need all points of the camera.
        const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight));
        this.draw(video, Math.round(video.videoWidth * scale), Math.round(video.videoHeight * scale), this.before ? PLAIN : this.now, this.faces.map(it => ({ x: it.sx, y: it.sy, height: it.sh })), wipe);
        this.edge?.(wipe);
        canvas.hidden = false;
      } else canvas.hidden = true;
      video.requestVideoFrameCallback && still ? video.requestVideoFrameCallback(step) : requestAnimationFrame(step);
    };
    step();
  }

  stop() { this.off = true; this.since = 0; this.canvas.hidden = true; this.now = { ...PLAIN }; this.goal = { ...PLAIN }; this.faces = []; this.running = false; }
  start() { this.off = false; }

  /** The full photo with the light, or the plain photo. The caller must copy it at once. */
  still(photo, look, faces) {
    if (!changed(look).length || !this.ready()) return photo;
    try { this.draw(photo, photo.width, photo.height, look, faces); return this.gl.isContextLost() ? photo : this.canvas; } catch (error) { console.warn('Light:', error?.message); return photo; }
  }
}
