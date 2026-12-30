// The photographer: it reads the light on the face, sets the light of the photo, and tells the person where to turn.
// Each number comes from the live picture. The brightness of the skin alone never decides: a face is compared with itself and with its background.

/** No change. [ev] is in camera steps. The others are parts of 1, and can be negative. */
export const PLAIN = { ev: 0, face: 0, shadows: 0, highlights: 0, warmth: 0, depth: 0, color: 0 };
export const PARTS = [['ev', 'Exposure', -1.5, 1.5], ['face', 'Face light', 0, 1], ['shadows', 'Shadows', 0, 1], ['highlights', 'Highlights', -1, 0], ['warmth', 'Warmth', -1, 1], ['depth', 'Depth', 0, 1], ['color', 'Color', -1, 1]];
const clamp = (value, low = 0, high = 1) => Math.min(high, Math.max(low, value));
const tenth = value => Math.round(value * 10) / 10 || 0;

/** Reads a small picture. [faces] can be empty. X, Y and the sizes are parts of the picture. */
export function readLight({ data, width, height }, faces = []) {
  const main = faces[0], bars = new Array(9).fill(0), all = new Uint32Array(256);
  const near = (x, y) => faces.some(it => Math.abs(x - it.x) < it.width * 0.8 && y > it.y - it.height * 0.85);
  const sums = { left: [0, 0], right: [0, 0], top: [0, 0], bottom: [0, 0], face: [0, 0] };
  // The bright places on the left and on the right of the head. One mean point would be on the face.
  const spots = [[0, 0, 0], [0, 0, 0]], others = faces.map(() => [0, 0]);
  const add = (name, value) => { sums[name][0] += value; sums[name][1]++; };
  let sum = 0, count = 0, white = 0, back = 0, backCount = 0, faceWhite = 0, red = 0, blue = 0, strength = 0, colored = 0;
  for (let py = 1; py < height; py += 3) for (let px = 1; px < width; px += 3) {
    const i = (py * width + px) * 4, r = data[i], g = data[i + 1], b = data[i + 2], value = r * 0.299 + g * 0.587 + b * 0.114, x = px / width, y = py / height;
    sum += value; count++; all[Math.round(value)]++; bars[Math.min(8, Math.floor(value / 28.4))]++;
    if (value > 30 && value < 235) {
      const high = Math.max(r, g, b), part = (high - Math.min(r, g, b)) / high;
      strength += part; colored++;
      if (part < 0.5 && !near(x, y)) { red += r; blue += b; }
    }
    faces.forEach((it, index) => { if (index && Math.abs(x - it.x) < it.width * 0.34 && Math.abs(y - it.y) < it.height * 0.28) { others[index][0] += value; others[index][1]++; } });
    if (main) {
      // The middle of the face: no hair, no background, no beard edge.
      const fx = (x - main.x) / main.width, fy = (y - main.y) / main.height;
      if (Math.abs(fx) < 0.34 && fy > -0.22 && fy < 0.32) {
        add('face', value); add(fx < 0 ? 'left' : 'right', value); add(fy < 0.05 ? 'top' : 'bottom', value);
        if (value >= 248) faceWhite++;
      }
    }
    // The sky, a window or a lamp. Clothes are not a light, so the search stops at the chin.
    if (!near(x, y) && (!main || y < main.y + main.height * 0.6)) {
      back += value; backCount++;
      if (value >= 244) { white++; const it = spots[main && x > main.x ? 1 : 0]; it[0]++; it[1] += x; it[2] += y; }
    }
  }
  const mean = name => sums[name][1] ? sums[name][0] / sums[name][1] : null;
  const level = part => { let left = count * part, i = 0; while (i < 255 && (left -= all[i]) > 0) i++; return i; };
  const l = mean('left'), r = mean('right'), t = mean('top'), b = mean('bottom'), most = Math.max(...bars);
  const spot = spots[0][0] > spots[1][0] ? spots[0] : spots[1], lit = main ? Math.max(mean('face') ?? 0, ...others.filter(it => it[1]).map(it => it[0] / it[1])) : null;
  return {
    frame: sum / count, face: mean('face'),
    // In a group, the face with the most light. When one face has good light, the light is not behind the people.
    lit, back: backCount ? back / backCount : sum / count, white: backCount ? white / backCount : 0,
    faceWhite: sums.face[1] ? faceWhite / sums.face[1] : 0, spot: spot[0] > 8 ? { x: spot[1] / spot[0], y: spot[2] / spot[0] } : null,
    // From -1 to 1: the side and the height that the light comes from.
    side: l == null ? 0 : clamp((r - l) / ((r + l) / 2 + 1), -1, 1), up: t == null ? 0 : clamp((t - b) / ((t + b) / 2 + 1), -1, 1),
    ratio: l == null ? 1 : (Math.max(l, r) + 4) / (Math.min(l, r) + 4),
    low: level(0.05), high: level(0.95), cast: blue ? red / blue : 1, strength: colored ? strength / colored : 0, bars: bars.map(it => it / most),
  };
}

/** What a photographer sees first. */
export function kindOf(it) {
  if (it.frame < 42) return 'dark';
  if (it.face != null) {
    if (it.white > 0.07 && it.back - it.lit > 45 && it.lit < it.back * 0.62) return 'behind';
    if (it.faceWhite > 0.08 || (it.ratio > 1.9 && it.high > 215)) return 'hard';
    if (it.ratio > 1.55) return 'side';
  }
  if (it.frame < 78) return 'dim';
  if (it.high - it.low < 105) return 'flat';
  return it.face != null && it.ratio > 1.14 ? 'soft' : 'even';
}

const where = side => side < 0 ? 'the left' : 'the right';
/** The words for each type of light. [ask] is what the person can do. It is better than any correction. */
export const WORDS = {
  dark: () => ['It is too dark', 'Find a window or a lamp, and face it'],
  behind: () => ['The light is behind you', 'Turn around, so that it falls on your face'],
  hard: () => ['Hard light on your face', 'Step into open shade, or turn away from the sun'],
  side: it => [`Strong light from ${where(it.side)}`, 'Turn your face a little to the light'],
  dim: () => ['The light is low', null],
  flat: () => ['Flat, gray light', null],
  soft: it => [`Soft light from ${where(it.side)}`, null],
  even: () => ['Even light', null],
};

/** The settings for this light. A small finish is always there: a little more light on the face, and a little depth. */
export function planLight(it) {
  const kind = kindOf(it), look = { ...PLAIN };
  // Neon signs and a sunset are the reason for the photo. They keep their light.
  const mood = it.strength > 0.34 && it.frame > 40;
  if (it.face != null) look.face = 0.2;
  look.depth = 0.2;
  if (kind === 'behind') {
    const much = clamp((it.back - it.face - 45) / 70);
    look.ev = 0.2 + 0.4 * much; look.face = 0.5 + 0.4 * much; look.shadows = 0.3 + 0.3 * much; look.highlights = -0.6 - 0.3 * much;
  } else if (kind === 'hard' || kind === 'side') {
    const much = clamp((it.ratio - 1.5) / 1.2);
    look.shadows = 0.4 + 0.4 * much; look.highlights = kind === 'hard' ? -0.7 : -0.3; look.depth = 0;
    if (it.faceWhite > 0.08) { look.ev = -0.4; look.face = 0; } else if (it.frame < 85) look.ev = clamp(1.6 * Math.log2(95 / it.frame), 0, 0.8);
  } else if (kind === 'dark' || kind === 'dim') {
    const room = 2.2 * Math.log2(250 / Math.max(it.high, 60));
    look.ev = mood ? 0.2 : clamp(2.2 * Math.log2(100 / Math.max(it.frame, 40)), 0, Math.min(kind === 'dark' ? 1 : 1.2, room + 0.4));
    look.shadows = 0.3; look.face = it.face == null ? 0 : 0.4; look.highlights = -0.3;
  } else if (kind === 'flat') look.depth = 0.6;
  else if (it.frame > 190) look.ev = -0.4;
  // It removes only a part of a strong color cast, because warm evening light must stay warm.
  if (!mood && it.cast > 1.55) look.warmth = -clamp(Math.log2(it.cast / 1.35) * 0.7, 0, 0.6);
  if (!mood && it.cast < 0.9) look.warmth = clamp(Math.log2(1.02 / it.cast) * 0.9, 0, 0.6);
  // A gray place has no color to make stronger.
  if (it.strength > 0.045 && it.strength < 0.13) look.color = 0.3;
  for (const key of Object.keys(look)) look[key] = tenth(look[key]);
  return { kind, look };
}

export const changed = look => PARTS.filter(([key]) => Math.abs(look[key]) > 0.04);
export const far = (a, b) => PARTS.some(([key]) => Math.abs(a[key] - b[key]) > (key === 'ev' ? 0.35 : 0.25));

const VERTEX = 'attribute vec2 p; varying vec2 uv; void main() { uv = vec2(p.x + 1., 1. - p.y) * .5; gl_Position = vec4(p, 0., 1.); }';
const FRAGMENT = `precision highp float;
varying vec2 uv; uniform sampler2D image; uniform vec4 faces[4]; uniform float aspect, ev, face, shadows, highlights, warmth, depth, color;
const vec3 W = vec3(.299, .587, .114);
void main() {
  vec3 c = texture2D(image, uv).rgb;
  float l = dot(c, W), near = 0.;
  for (int i = 0; i < 4; i++) { vec2 d = (uv - faces[i].xy) * vec2(aspect, 1.) / max(faces[i].z, .001) / vec2(.85, 1.15); near = max(near, faces[i].w * exp(-dot(d, d) * 1.1)); }
  // The light for the face must not make a ring on a bright wall behind the head.
  near *= 1. - .75 * smoothstep(.72, .98, l);
  float push = ev + face * .95 * near;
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
    this.at = Object.fromEntries(['faces', 'aspect', ...Object.keys(PLAIN)].map(name => [name, gl.getUniformLocation(program, name)]));
    this.gl = gl;
    return true;
  }

  draw(source, width, height, look, faces) {
    const { gl, canvas, at } = this;
    if (canvas.width !== width || canvas.height !== height) { canvas.width = width; canvas.height = height; }
    gl.viewport(0, 0, width, height);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, source);
    gl.uniform1f(at.aspect, width / height);
    for (const key of Object.keys(PLAIN)) gl.uniform1f(at[key], look[key]);
    gl.uniform4fv(at.faces, Float32Array.from({ length: 16 }, (_, i) => { const it = faces[i >> 2]; return it ? [it.x, it.y, it.height, it.on ?? 1][i % 4] : 0; }));
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }

  /** Moves the light slowly to the new settings. */
  set(look) { this.goal = { ...look }; if (!this.running) this.loop(); }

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
      const plain = still && !changed(this.goal).length;
      if (this.off || plain || !this.ready()) { canvas.hidden = true; this.running = false; return; }
      if (video.videoWidth && video.readyState >= 2) {
        // The screen does not need all points of the camera.
        const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight));
        this.draw(video, Math.round(video.videoWidth * scale), Math.round(video.videoHeight * scale), this.before ? PLAIN : this.now, this.faces.map(it => ({ x: it.sx, y: it.sy, height: it.sh })));
        canvas.hidden = false;
      } else canvas.hidden = true;
      video.requestVideoFrameCallback && still ? video.requestVideoFrameCallback(step) : requestAnimationFrame(step);
    };
    step();
  }

  stop() { this.off = true; this.canvas.hidden = true; this.now = { ...PLAIN }; this.goal = { ...PLAIN }; this.faces = []; this.running = false; }
  start() { this.off = false; }

  /** The full picture with the light, or the plain video. The caller must copy it at once. */
  still() {
    const { video } = this;
    if (!changed(this.goal).length || !this.ready()) return video;
    try { this.draw(video, video.videoWidth, video.videoHeight, this.goal, this.faces); return this.gl.isContextLost() ? video : this.canvas; } catch (error) { console.warn('Light:', error?.message); return video; }
  }
}
