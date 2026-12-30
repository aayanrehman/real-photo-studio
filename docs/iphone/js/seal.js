// The seal for a photo that this camera took: how it looks, how it lands, and the copy of the photo that carries it.

import { output } from './voice.js';

const WORDS = 'REAL PHOTO  •  NOT AI  •  ';
const FONT = '"Anek", system-ui, sans-serif';
/** The size and the place of the seal, as parts of the shorter side of the photo. */
export const SIZE = 0.27, EDGE = 0.045;

const dayOf = date => date.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }).toUpperCase();

/** The gold edge with the words. On the screen it turns slowly. */
export function drawRing(pen, x, y, r) {
  pen.save();
  pen.translate(x, y);
  const gold = pen.createLinearGradient(-r, -r, r, r);
  for (const [at, color] of [[0, '#FFE7B0'], [0.35, '#FFB938'], [0.6, '#F29A1F'], [0.8, '#FFD27A'], [1, '#E98A12']]) gold.addColorStop(at, color);
  pen.fillStyle = gold;
  pen.beginPath();
  for (let step = 0; step <= 360; step++) {
    const way = step * Math.PI / 180, far = r * (0.965 + 0.035 * Math.cos(way * 28));
    pen.lineTo(Math.cos(way) * far, Math.sin(way) * far);
  }
  pen.fill();
  pen.fillStyle = '#1B1408';
  pen.font = `800 ${r * 0.205}px ${FONT}`;
  pen.textAlign = 'center';
  pen.textBaseline = 'middle';
  const text = WORDS + WORDS, wide = [...text].map(it => pen.measureText(it).width), all = wide.reduce((a, b) => a + b);
  let at = 0;
  [...text].forEach((letter, index) => {
    pen.save();
    pen.rotate((at + wide[index] / 2) / all * 2 * Math.PI);
    pen.fillText(letter, 0, -r * 0.775);
    pen.restore();
    at += wide[index];
  });
  pen.restore();
}

/** The dark middle with the check mark and the day. */
export function drawCore(pen, x, y, r, date) {
  pen.save();
  pen.translate(x, y);
  const dark = pen.createRadialGradient(-r * 0.2, -r * 0.25, 0, 0, 0, r * 0.62);
  dark.addColorStop(0, '#3A2C12');
  dark.addColorStop(1, '#120D05');
  pen.fillStyle = dark;
  pen.beginPath();
  pen.arc(0, 0, r * 0.62, 0, 2 * Math.PI);
  pen.fill();
  pen.lineWidth = r * 0.02;
  pen.strokeStyle = 'rgba(255, 231, 176, .75)';
  pen.beginPath();
  pen.arc(0, 0, r * 0.555, 0, 2 * Math.PI);
  pen.stroke();
  pen.lineWidth = r * 0.115;
  pen.lineCap = pen.lineJoin = 'round';
  pen.strokeStyle = '#FFB938';
  pen.beginPath();
  pen.moveTo(-r * 0.23, -r * 0.1);
  pen.lineTo(-r * 0.06, r * 0.07);
  pen.lineTo(r * 0.25, -r * 0.27);
  pen.stroke();
  pen.fillStyle = '#FFE9BF';
  pen.textAlign = 'center';
  pen.textBaseline = 'middle';
  pen.font = `700 ${r * 0.135}px ${FONT}`;
  pen.fillText(dayOf(date), 0, r * 0.31);
  pen.restore();
}

/** A copy of the photo with the seal. The photo itself does not change. */
export async function sealed(file, date) {
  await document.fonts?.load?.(`800 40px ${FONT}`).catch(() => {});
  const image = new Image(), address = URL.createObjectURL(file);
  try {
    image.src = address;
    await image.decode();
    const paper = document.createElement('canvas'), w = paper.width = image.naturalWidth, h = paper.height = image.naturalHeight, pen = paper.getContext('2d');
    pen.drawImage(image, 0, 0);
    const side = Math.min(w, h), r = side * SIZE / 2, x = w - side * EDGE - r, y = h - side * EDGE - r;
    pen.save();
    pen.shadowColor = 'rgba(0, 0, 0, .45)';
    pen.shadowBlur = r * 0.22;
    pen.shadowOffsetY = r * 0.05;
    pen.fillStyle = '#F29A1F';
    pen.beginPath();
    pen.arc(x, y, r * 0.95, 0, 2 * Math.PI);
    pen.fill();
    pen.restore();
    drawRing(pen, x, y, r);
    drawCore(pen, x, y, r, date);
    const blob = await new Promise(done => paper.toBlob(done, 'image/jpeg', 0.94));
    paper.width = paper.height = 0;
    if (!blob) throw new Error('No copy');
    return new File([blob], file.name.replace(/\.jpg$/, '-real.jpg'), { type: 'image/jpeg' });
  } finally {
    URL.revokeObjectURL(address);
  }
}

/** The seal on the screen: two layers, so that the words can turn around the check mark. */
export async function show(box, date) {
  await document.fonts?.load?.(`800 40px ${FONT}`).catch(() => {});
  const size = Math.round(box.clientWidth * Math.min(3, devicePixelRatio || 1));
  [...box.querySelectorAll('canvas')].forEach((paper, index) => {
    paper.width = paper.height = size;
    (index ? drawCore : drawRing)(paper.getContext('2d'), size / 2, size / 2, size / 2, date);
  });
}

/** One short beep for each second of the timer. The last ones are higher. */
export function tick(last) {
  const box = output();
  if (!box || box.state !== 'running') return;
  const tone = box.createOscillator(), level = box.createGain(), at = box.currentTime + 0.01;
  tone.frequency.value = last ? 1318.5 : 880;
  level.gain.setValueAtTime(0.0001, at);
  level.gain.exponentialRampToValueAtTime(0.22, at + 0.006);
  level.gain.exponentialRampToValueAtTime(0.0001, at + 0.13);
  tone.connect(level).connect(box.destination);
  tone.start(at);
  tone.stop(at + 0.15);
}

/** A soft thud when the seal lands, then two bright notes. The third note is for a round number. */
export function ring(special) {
  const box = output();
  if (!box || box.state !== 'running') return;
  const now = box.currentTime + 0.01;
  const note = (from, to, at, long, loud, type = 'sine') => {
    const tone = box.createOscillator(), level = box.createGain();
    tone.type = type;
    tone.frequency.setValueAtTime(from, at);
    tone.frequency.exponentialRampToValueAtTime(to, at + long * 0.6);
    level.gain.setValueAtTime(0.0001, at);
    level.gain.exponentialRampToValueAtTime(loud, at + 0.008);
    level.gain.exponentialRampToValueAtTime(0.0001, at + long);
    tone.connect(level).connect(box.destination);
    tone.start(at);
    tone.stop(at + long + 0.02);
  };
  note(170, 55, now, 0.2, 0.5);
  [1046.5, 1568, ...(special ? [2093] : [])].forEach((pitch, index) => { note(pitch, pitch, now + 0.09 + index * 0.1, 0.55, 0.12); note(pitch * 2, pitch * 2, now + 0.09 + index * 0.1, 0.3, 0.03); });
}
