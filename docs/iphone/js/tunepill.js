// The sign on the camera that shows the work of the photographer. All numbers and the light graph come from the live picture.
import { icon } from './icons.js';
import { PARTS, PLAIN, WORDS, changed } from './light.js';

const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const SHOW_MS = 2600, LIGHT_MS = 4200, MOVE_MS = 1100;
const sign = value => Math.abs(value) < 0.05 ? '0' : `${value > 0 ? '+' : '−'}${Math.abs(value).toFixed(1)}`;
const amount = (key, value) => key === 'ev' ? sign(value) : !Math.round(value * 100) ? '0' : `${value > 0 ? '+' : '−'}${Math.abs(Math.round(value * 100))}`;
const NAME = { zoom: 'Zoom', shape: 'Shape' };
const say = (kind, value) => kind === 'zoom' ? `${value.toFixed(1)}×` : value;
const box = shape => { const [w, h] = shape === '9:16' ? [15.75, 28] : shape === '1:1' ? [22, 22] : [21, 28]; return `width:${w}px;height:${h}px`; };
const GLYPH = {
  zoom: () => '<svg viewBox="0 0 36 36"><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="track"/><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="near"/></svg>',
  shape: from => `<i class="frame" style="${box(from)}"></i>`,
};
/** Where a value is on its line, 0 to 1. */
const place = (low, high, value) => (value - low) / (high - low);
const fill = (low, high, value) => { const zero = place(low, high, 0), here = place(low, high, value); return [Math.min(zero, here), Math.abs(here - zero), here]; };

/** [act] gets 'undo' with a kind, 'light' with new settings from the user, or 'before' with true or false. */
export class Pill {
  state = 'off';
  log = [];
  light = PLAIN;
  part = 'ev';

  constructor(root, desk, act) {
    this.root = root;
    this.desk = desk;
    this.act = act;
    root.onclick = event => { if (event.target.closest('[data-tune=open]')) this.open(); };
    desk.onclick = event => {
      const it = event.target.closest('[data-tune]'), what = it?.dataset.tune;
      if (what === 'close') this.fold();
      if (what === 'undo') { this.log = this.log.filter(one => one.kind !== it.dataset.kind); act('undo', it.dataset.kind); this.open(); }
      if (what === 'part') { this.part = it.dataset.key; this.mark(); }
      if (what === 'reset') { this.light = PLAIN; act('light', PLAIN); this.open(); }
    };
    desk.oninput = ({ target }) => {
      this.light = { ...this.light, [this.part]: Number(target.value) };
      this.mark();
      act('light', this.light);
    };
    // The user holds the button to compare.
    desk.onpointerdown = event => { if (event.target.closest('[data-tune=before]')) act('before', true); };
    for (const name of ['pointerup', 'pointercancel', 'pointerleave']) desk.addEventListener(name, () => act('before', false));
    desk.oncontextmenu = event => event.preventDefault();
  }

  get free() { return this.state === 'off' || this.state === 'folded' || this.state === 'reading'; }

  hide() { clearTimeout(this.timer); cancelAnimationFrame(this.run); this.state = 'off'; this.root.hidden = this.desk.hidden = true; this.root.innerHTML = this.desk.innerHTML = ''; }
  clear() { this.log = []; this.light = PLAIN; this.hide(); }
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

  /** The live light graph. */
  read({ bars }) {
    if (this.state !== 'reading') this.put('reading', `<span class="glyph graph">${bars.map(() => '<i></i>').join('')}</span><span class="text"><b>Reading the light</b></span>`);
    [...this.root.querySelectorAll('.graph i')].forEach((it, index) => { it.style.transform = `scaleY(${Math.max(0.08, bars[index]).toFixed(2)})`; });
  }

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

  /** The controls of the light move at the same time as the live picture. */
  relight({ from, to, why, reading }) {
    this.light = to;
    const rows = PARTS.filter(([key]) => Math.abs(to[key]) > 0.04 || Math.abs(from[key]) > 0.04);
    this.put('light', `<header>${icon('sun', 18)}<b>${WORDS[why](reading)[0]}</b></header>${rows.map(([key, name]) => `<label data-key="${key}"><span>${name}</span><i><u></u></i><output></output></label>`).join('')}`);
    const lines = [...this.root.querySelectorAll('label')];
    this.glide(part => lines.forEach(it => { const { key } = it.dataset; this.line(it, key, from[key] + (to[key] - from[key]) * part); }));
    this.timer = setTimeout(() => this.fold(), LIGHT_MS);
  }

  line(row, key, value) {
    const [, , low, high] = PARTS.find(it => it[0] === key), [start, long, here] = fill(low, high, value);
    row.style.setProperty('--start', start);
    row.style.setProperty('--long', long);
    row.style.setProperty('--here', here);
    row.querySelector('output').textContent = amount(key, value);
  }

  fold() {
    const parts = changed(this.light).length;
    if (!parts && !this.log.length) { this.hide(); return; }
    const what = [...changed(this.light).map(([key, name]) => `${name} ${amount(key, this.light[key])}`), ...this.log.map(it => `${NAME[it.kind]} ${say(it.kind, it.to)}`)].join(', ');
    this.put('folded', `<button data-tune="open" aria-label="Light desk. ${what}">${icon('sun', 18)}<b>${parts ? 'Light set' : 'Light'}</b></button>`);
  }

  /** The light desk: the user can change each part. */
  open() {
    clearTimeout(this.timer);
    cancelAnimationFrame(this.run);
    this.state = 'desk';
    this.root.hidden = true;
    this.desk.hidden = false;
    this.part = 'ev';
    this.desk.innerHTML = `<header>${icon('sun', 18)}<b>Light desk</b><button data-tune="before">Hold: before</button><button data-tune="reset">Reset</button><button data-tune="close" aria-label="Close the light desk">${icon('x', 20)}</button></header>
      <div class="parts">${PARTS.map(([key, name]) => `<button data-tune="part" data-key="${key}">${name}<output></output></button>`).join('')}</div>
      <input type="range" step="0.05">
      ${this.log.length ? `<div class="more">${this.log.map(it => `<button data-tune="undo" data-kind="${it.kind}" aria-label="Undo ${NAME[it.kind]}">${icon('rotate-ccw', 15)}${NAME[it.kind]} ${say(it.kind, it.to)}</button>`).join('')}</div>` : ''}`;
    this.mark();
  }

  /** One slider changes the selected part. */
  mark() {
    const [, name, low, high] = PARTS.find(it => it[0] === this.part), slider = this.desk.querySelector('input');
    for (const it of this.desk.querySelectorAll('.parts button')) { it.setAttribute('aria-pressed', it.dataset.key === this.part); it.querySelector('output').textContent = amount(it.dataset.key, this.light[it.dataset.key]); }
    slider.min = low;
    slider.max = high;
    slider.value = this.light[this.part];
    slider.setAttribute('aria-label', name);
  }
}
