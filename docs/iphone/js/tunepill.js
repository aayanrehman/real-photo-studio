// The small sign that shows what the camera assistant does. All numbers and the light graph come from the live picture.
import { icon } from './icons.js';

const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const SHOW_MS = 2600, OFFER_MS = 7000, MOVE_MS = 900;
const NAME = { ev: 'Light', zoom: 'Zoom', shape: 'Shape', rich: 'Color' };
const sign = value => Math.abs(value) < 0.05 ? '0' : `${value > 0 ? '+' : '−'}${Math.abs(value).toFixed(1)}`;
const say = (kind, value) => kind === 'ev' ? sign(value) : kind === 'zoom' ? `${value.toFixed(1)}×` : kind === 'shape' ? value : 'Richer';
const turn = ev => Math.max(-1, Math.min(1, ev)) * 100;
const box = shape => { const [w, h] = shape === '9:16' ? [15.75, 28] : shape === '1:1' ? [22, 22] : [21, 28]; return `width:${w}px;height:${h}px`; };

const GLYPH = {
  ev: from => `<svg viewBox="0 0 36 36"><path d="M7.4 28.6a15 15 0 1 1 21.2 0" class="track"/><g class="needle" style="transform:rotate(${turn(from)}deg)"><path d="M18 18V7"/></g><circle cx="18" cy="18" r="3.4"/></svg>`,
  zoom: () => '<svg viewBox="0 0 36 36"><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="track"/><path d="M4 11V4h7M25 4h7v7M32 25v7h-7M11 32H4v-7" class="near"/></svg>',
  shape: from => `<i class="frame" style="${box(from)}"></i>`,
  rich: (_, colors) => `<span class="dots">${colors.map(it => `<i style="background:${it}"></i>`).join('')}</span>`,
};

/** [act] gets 'undo' with a kind, 'use' with a change, or 'no' with a change. */
export class Pill {
  state = 'off';
  log = [];

  constructor(root, act) {
    this.root = root;
    this.act = act;
    root.onclick = event => {
      const it = event.target.closest('[data-tune]');
      if (!it) return;
      const what = it.dataset.tune;
      if (what === 'open') this.list();
      if (what === 'close') this.fold();
      if (what === 'undo') { this.log = this.log.filter(one => one.kind !== it.dataset.kind); act('undo', it.dataset.kind); this.log.length ? this.list() : this.hide(); }
      if (what === 'use') { const change = this.offer; this.offer = null; act('use', change); this.show(change); }
      if (what === 'no') { const change = this.offer; this.offer = null; act('no', change); this.fold(); }
    };
  }

  get free() { return this.state === 'off' || this.state === 'folded' || this.state === 'reading'; }

  hide() { clearTimeout(this.timer); cancelAnimationFrame(this.run); this.state = 'off'; this.root.hidden = true; this.root.innerHTML = ''; }
  clear() { this.log = []; this.offer = null; this.hide(); }

  /** The user changed this by hand. */
  drop(kind) { this.log = this.log.filter(it => it.kind !== kind); if (this.state !== 'off') this.fold(); }

  put(state, html) {
    clearTimeout(this.timer);
    cancelAnimationFrame(this.run);
    this.state = state;
    this.root.hidden = false;
    this.root.className = state;
    this.root.innerHTML = html;
  }

  /** The live light graph. */
  read({ bars }) {
    if (this.state !== 'reading') this.put('reading', `<span class="glyph graph">${bars.map(() => '<i></i>').join('')}</span><span class="text"><b>Reading the light</b></span>`);
    [...this.root.querySelectorAll('.graph i')].forEach((it, index) => { it.style.transform = `scaleY(${Math.max(0.08, bars[index]).toFixed(2)})`; });
  }

  good() {
    this.put('done', `<span class="glyph tick">${icon('check', 22)}</span><span class="text"><b>Light and frame are good</b></span>`);
    this.timer = setTimeout(() => this.fold(), 1800);
  }

  show(change, colors = this.colors) {
    this.colors = colors;
    const { kind, from, to, why } = change, old = this.log.find(it => it.kind === kind);
    this.log = [...this.log.filter(it => it !== old), { kind, to, why }];
    // The app went back to the usual value. Then there is nothing to undo.
    if (kind === 'zoom' && to === 1 || kind === 'ev' && !to) this.log = this.log.filter(it => it.kind !== kind);
    this.put('change', `<span class="glyph">${GLYPH[kind](from, colors)}</span><span class="text"><b>${NAME[kind]}</b><small>${why}</small></span><output>${say(kind, from)}</output>`);
    this.move(kind, from, to);
    this.timer = setTimeout(() => this.fold(), SHOW_MS);
  }

  /** The value on the screen moves with the live picture. */
  move(kind, from, to) {
    const out = this.root.querySelector('output'), root = this.root;
    void root.offsetWidth;
    if (kind === 'ev') root.querySelector('.needle').style.transform = `rotate(${turn(to)}deg)`;
    if (kind === 'zoom') root.querySelector('.near').style.transform = `scale(${(from / to * (to > from ? 1 : 0.6)).toFixed(2)})`;
    if (kind === 'shape') root.querySelector('.frame').style.cssText = box(to);
    const end = () => { out.textContent = say(kind, to); root.classList.add('set'); };
    if (calm || typeof from !== 'number') { this.run = requestAnimationFrame(() => setTimeout(end, calm ? 0 : MOVE_MS / 3)); return; }
    const began = performance.now();
    const step = time => {
      const part = Math.min(1, Math.max(0, time - began) / MOVE_MS);
      if (part === 1) { end(); return; }
      out.textContent = say(kind, from + (to - from) * (1 - (1 - part) ** 3));
      this.run = requestAnimationFrame(step);
    };
    this.run = requestAnimationFrame(step);
  }

  /** The color changes only after a tap, because it is a matter of taste. */
  ask(change, colors) {
    this.colors = colors;
    this.offer = change;
    this.put('ask', `<span class="glyph">${GLYPH.rich(null, colors)}</span><span class="text"><b>Richer color?</b><small>${change.why}</small></span><button data-tune="use">Use</button><button class="no" data-tune="no" aria-label="No">${icon('x', 18)}</button>`);
    this.timer = setTimeout(() => { this.offer = null; this.fold(); }, OFFER_MS);
  }

  fold() {
    if (!this.log.length) { this.hide(); return; }
    this.put('folded', `<button data-tune="open" aria-label="What the camera changed: ${this.log.map(it => `${NAME[it.kind]} ${say(it.kind, it.to)}`).join(', ')}">${icon('sliders-horizontal', 18)}<b>${this.log.length}</b></button>`);
  }

  list() {
    this.put('list', `<header><b>Set for this photo</b><button data-tune="close" aria-label="Close">${icon('x', 18)}</button></header>${this.log.map(it => `<div><span><b>${NAME[it.kind]} ${say(it.kind, it.to)}</b><small>${it.why}</small></span><button data-tune="undo" data-kind="${it.kind}" aria-label="Undo ${NAME[it.kind]}">${icon('rotate-ccw', 17)}Undo</button></div>`).join('')}`);
  }
}
