// The sign on the camera that shows the work of the photographer. All numbers come from the live picture.
import { icon } from './icons.js';
import { PARTS, PLAIN, RULES, WORDS, changed } from './light.js';

const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const SHOW_MS = 2600, LIGHT_MS = 4500, IDEAS_MS = 9000, MOVE_MS = 1100;
const sign = value => Math.abs(value) < 0.05 ? '0' : `${value > 0 ? '+' : '−'}${Math.abs(value).toFixed(1)}`;
const amount = (key, value) => key === 'ev' || key === 'face' ? sign(value) : !Math.round(value * 100) ? '0' : `${value > 0 ? '+' : '−'}${Math.abs(Math.round(value * 100))}`;
const list = look => changed(look).map(([key, name]) => `${name} ${amount(key, look[key])}`);
/** The measured result, in words. */
const proofOf = (why, a, b) => {
  if ((why === 'dark' || why === 'behind') && a.face) return `Your face is ${(b.face.level - a.face.level).toFixed(1)} stops brighter`;
  if (why === 'side') return `Bright side to dark side: ${(2 ** a.face.ratio).toFixed(1)} to 1, now ${(2 ** b.face.ratio).toFixed(1)} to 1`;
  return '';
};
const NAME = { zoom: 'Zoom', shape: 'Shape' };
const say = (kind, value) => kind === 'zoom' ? `${value.toFixed(1)}×` : value;
const box = shape => { const [w, h] = shape === '9:16' ? [15.75, 28] : shape === '1:1' ? [22, 22] : [21, 28]; return `width:${w}px;height:${h}px`; };
const GLYPH = {
  zoom: () => '<svg viewBox="0 0 36 36"><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="track"/><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="near"/></svg>',
  shape: from => `<i class="frame" style="${box(from)}"></i>`,
};

/** [act] gets 'undo' with a kind, 'light' with new settings from the user, 'before' with true or false, or 'ideas', which answers with the ideas for this place. */
export class Pill {
  state = 'off';
  log = [];
  light = PLAIN;
  part = 'ev';
  ideas = [];
  /** The idea that the user selected. */
  chosen = null;

  constructor(root, desk, act) {
    this.root = root;
    this.desk = desk;
    this.act = act;
    root.onclick = event => {
      const it = event.target.closest('[data-tune]'), what = it?.dataset.tune;
      if (what === 'open') this.open();
      if (what === 'fold') this.fold();
      if (what === 'idea') { this.use(it.dataset.key); this.used(); }
    };
    desk.onclick = event => {
      const it = event.target.closest('[data-tune]'), what = it?.dataset.tune;
      if (what === 'close') this.fold();
      if (what === 'undo') { this.log = this.log.filter(one => one.kind !== it.dataset.kind); act('undo', it.dataset.kind); this.open(); }
      if (what === 'idea') { this.use(it.dataset.key); this.mark(); }
      if (what === 'part') { this.part = it.dataset.key; this.mark(); }
      if (what === 'reset') { this.light = PLAIN; this.chosen = null; act('light', PLAIN); this.open(); }
    };
    desk.oninput = ({ target }) => {
      this.light = { ...this.light, [this.part]: Number(target.value) };
      this.chosen = null;
      this.mark();
      act('light', this.light);
    };
    // The user holds the button to compare.
    desk.onpointerdown = event => { if (event.target.closest('[data-tune=before]')) act('before', true); };
    for (const name of ['pointerup', 'pointercancel', 'pointerleave']) desk.addEventListener(name, () => act('before', false));
    desk.oncontextmenu = event => event.preventDefault();
  }

  get free() { return this.state === 'off' || this.state === 'folded'; }

  hide() { clearTimeout(this.timer); cancelAnimationFrame(this.run); this.state = 'off'; this.root.hidden = this.desk.hidden = true; this.root.innerHTML = this.desk.innerHTML = ''; }
  clear() { this.log = []; this.ideas = []; this.chosen = null; this.light = PLAIN; this.hide(); }
  /** The user changed this by hand. */
  drop(kind) { this.log = this.log.filter(it => it.kind !== kind); if (this.state !== 'off') this.fold(); }

  put(state, html) {
    clearTimeout(this.timer);
    cancelAnimationFrame(this.run);
    this.state = state;
    this.desk.hidden = true;
    this.root.hidden = false;
    this.root.className = state;
    // The light card is big. It stays below the face.
    this.root.parentElement.classList.toggle('low', state === 'light');
    this.root.innerHTML = html;
  }

  /** The user selects an idea. A second tap goes back to the light that the app set. */
  use(key) {
    const it = this.ideas.find(one => one.key === key);
    if (!it) return;
    const back = this.chosen === key;
    this.chosen = back ? null : key;
    this.light = back ? this.act('auto') : it.look;
    if (!back) this.act('idea', it.look);
  }

  /** Shows the settings of the selected idea, while the picture changes. */
  used() {
    const it = this.ideas.find(one => one.key === this.chosen);
    if (!it) { this.fold(); return; }
    this.put('light', `<b>${it.name}</b><p>${list(it.look).join('<br>')}</p>`);
    this.timer = setTimeout(() => this.fold(), LIGHT_MS);
  }

  rows() { return this.ideas.map(it => `<button data-tune="idea" data-key="${it.key}"><b>${it.name}</b><small>${list(it.look).join(', ')}</small></button>`).join(''); }

  /** Good light: the app changes nothing alone, and says what a photographer would try here. */
  suggest() {
    const { title, list: ideas } = this.act('ideas');
    this.ideas = ideas;
    if (!ideas.length) return false;
    this.put('light', `<header><span><b>${title}</b><small>No fix needed. Try one of these:</small></span><button data-tune="fold" aria-label="Close the ideas">${icon('x', 18)}</button></header><div class="ideas">${this.rows()}</div>`);
    this.root.classList.add('wide');
    this.timer = setTimeout(() => this.fold(), IDEAS_MS);
    // The user can need more time while the row moves.
    this.root.querySelector('.ideas').onscroll = () => { clearTimeout(this.timer); this.timer = setTimeout(() => this.fold(), IDEAS_MS); };
    return true;
  }

  /** The amount changed, but not the problem. The picture shows it, and the sign stays small. */
  quiet(light) { this.light = light; this.chosen = null; if (this.state === 'folded' || this.state === 'off') this.fold(); }

  show(change) {
    if (change.kind === 'light') { this.relight(change); return; }
    const { kind, from, to, why } = change;
    this.log = [...this.log.filter(it => it.kind !== kind), { kind, to, why }];
    // The app went back to the usual value. Then there is nothing to undo.
    if (kind === 'zoom' && to === 1) this.log = this.log.filter(it => it.kind !== kind);
    this.put('change', `<span class="glyph">${GLYPH[kind](from)}</span><span class="text"><b>${NAME[kind]}</b><small>${why}</small></span><output>${say(kind, from)}</output>`);
    const { root } = this, out = root.querySelector('output');
    void root.offsetWidth;
    if (kind === 'zoom') root.querySelector('.near').style.transform = `scale(${(from / to * (to > from ? 1 : 0.6)).toFixed(2)})`;
    if (kind === 'shape') root.querySelector('.frame').style.cssText = box(to);
    this.glide(part => { out.textContent = say(kind, typeof from === 'number' ? from + (to - from) * part : part < 0.4 ? from : to); if (part === 1) root.classList.add('set'); });
    this.timer = setTimeout(() => this.fold(), SHOW_MS);
  }

  glide(draw) {
    const began = performance.now();
    const step = time => {
      const part = calm ? 1 : Math.min(1, Math.max(0, time - began) / MOVE_MS);
      draw(1 - (1 - part) ** 3);
      if (part < 1) this.run = requestAnimationFrame(step);
    };
    this.run = requestAnimationFrame(step);
  }

  /** Says what was wrong, what the app changed, and the measured result. In good light it says that nothing changes. */
  relight({ to, why, title: name, before, after }) {
    this.light = to;
    this.chosen = null;
    if (why === 'good' && !changed(to).length && this.suggest()) return;
    const parts = changed(to), title = name || WORDS[why](before)[0], proof = to.ev >= RULES.most ? 'This is the limit. A real light is better' : proofOf(why, before, after);
    this.put('light', `<b>${title}</b>${parts.length ? `<p>${parts.map(([key, part]) => `${part} <output>${amount(key, to[key])}</output>`).join('<br>')}</p>${proof ? `<small>${proof}</small>` : ''}` : '<small>No change</small>'}`);
    this.timer = setTimeout(() => this.fold(), parts.length ? LIGHT_MS : 1800);
  }

  fold() {
    const parts = changed(this.light).length;
    if (!parts && !this.log.length && !this.ideas.length) { this.hide(); return; }
    const what = [...changed(this.light).map(([key, name]) => `${name} ${amount(key, this.light[key])}`), ...this.log.map(it => `${NAME[it.kind]} ${say(it.kind, it.to)}`)].join(', ');
    this.put('folded', `<button data-tune="open" aria-label="Light desk. ${what}">${icon('sun', 18)}<b>${this.ideas.find(it => it.key === this.chosen)?.name || (parts ? 'Light set' : 'Ideas')}</b></button>`);
  }

  /** The light desk: the user can change each part. */
  open() {
    clearTimeout(this.timer);
    cancelAnimationFrame(this.run);
    this.state = 'desk';
    this.root.hidden = true;
    this.desk.hidden = false;
    this.part = 'ev';
    // The place can be different now. A selected idea stays in the list.
    if (!this.chosen) this.ideas = this.act('ideas').list;
    this.desk.innerHTML = `<header>${icon('sun', 18)}<b>Light desk</b><button data-tune="before">Hold: before</button><button data-tune="reset">Reset</button><button data-tune="close" aria-label="Close the light desk">${icon('x', 20)}</button></header>
      ${this.ideas.length ? `<div class="looks">${this.ideas.map(it => `<button data-tune="idea" data-key="${it.key}">${it.name}</button>`).join('')}</div>` : ''}
      <div class="parts">${PARTS.map(([key, name]) => `<button data-tune="part" data-key="${key}">${name}<output></output></button>`).join('')}</div>
      <input type="range" step="0.05">
      ${this.log.length ? `<div class="more">${this.log.map(it => `<button data-tune="undo" data-kind="${it.kind}" aria-label="Undo ${NAME[it.kind]}">${icon('rotate-ccw', 15)}${NAME[it.kind]} ${say(it.kind, it.to)}</button>`).join('')}</div>` : ''}`;
    this.mark();
  }

  /** One slider changes the selected part. */
  mark() {
    const [, name, low, high] = PARTS.find(it => it[0] === this.part), slider = this.desk.querySelector('input');
    for (const it of this.desk.querySelectorAll('.looks button')) it.setAttribute('aria-pressed', it.dataset.key === this.chosen);
    for (const it of this.desk.querySelectorAll('.parts button')) { it.setAttribute('aria-pressed', it.dataset.key === this.part); it.querySelector('output').textContent = amount(it.dataset.key, this.light[it.dataset.key]); }
    slider.min = low;
    slider.max = high;
    slider.value = this.light[this.part];
    slider.setAttribute('aria-label', name);
  }
}
