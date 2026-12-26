// Speaks with recordings of a natural voice. Each pose gets a different voice.
// The voice of the phone speaks only when a line has no recording, or when the recordings are not here yet.

const NAMES = ['ava', 'max', 'emma'];
const BREATH = 0.28, REST = 900;
// The iPhone also has joke voices. These are the natural ones.
const GOOD = ['Ava', 'Samantha', 'Zoe', 'Allison', 'Evan', 'Nathan', 'Joelle', 'Noelle', 'Susan', 'Tom', 'Nicky', 'Aaron', 'Daniel', 'Kate', 'Serena', 'Jamie', 'Karen'];

const speech = window.speechSynthesis;
let sound = null, pack = null, unlocked = false, speaking = false, pending = null, turn = 0, timer = 0, playing = [];

/** One sound output for the app. The iPhone starts it only in a tap. */
export function output() {
  if (!sound) {
    const Sound = window.AudioContext || window.webkitAudioContext;
    if (!Sound) return null;
    // Without this, the switch on the side of the iPhone also turns the guide off.
    try { if (navigator.audioSession) navigator.audioSession.type = 'playback'; } catch { /* An older iPhone. */ }
    sound = new Sound();
  }
  return sound;
}

/** The iPhone lets a page speak only after a tap. Call this in the tap. */
export function unlock() {
  output()?.resume?.().catch(() => {});
  if (unlocked) return;
  unlocked = true;
  try {
    const quiet = new SpeechSynthesisUtterance(' ');
    quiet.volume = 0;
    speech.speak(quiet);
  } catch { /* The recordings are sufficient. */ }
}

async function load(name) {
  const [places, bytes] = await Promise.all([fetch(`voices/${name}.json`), fetch(`voices/${name}.m4a`)].map(async (answer, index) => {
    const it = await answer;
    if (!it.ok) throw new Error(`${it.status} ${name}`);
    return index ? it.arrayBuffer() : it.json();
  }));
  // After an update, an old list must not cut the new recordings.
  if (Math.max(...Object.values(places).map(([from, size]) => from + size)) !== bytes.byteLength) throw new Error(`The list of ${name} is old`);
  return { name, places, bytes, ready: new Map() };
}

/** Each pose gets a different voice, or always the one that the user selected. */
export function change(fixed = 'mix') {
  let last = null;
  try { last = localStorage.getItem('voice'); } catch { /* A private window has no memory. */ }
  const name = NAMES.includes(fixed) ? fixed : NAMES[(NAMES.indexOf(last) + 1) % NAMES.length];
  return load(name).then(it => {
    pack = it;
    try { localStorage.setItem('voice', name); } catch { /* The next pose starts with the same voice. */ }
  }).catch(error => console.warn('Voice:', error?.message));
}

/** The recordings for these words, or null. The longest one comes first, so "Good. Now your body." stays in one piece. */
export function pieces(text, places) {
  const words = text.trim().split(/\s+/), found = [];
  for (let from = 0; from < words.length;) {
    let to = words.length;
    while (to > from && !places[words.slice(from, to).join(' ')]) to--;
    if (to === from) return null;
    found.push(words.slice(from, to).join(' '));
    from = to;
  }
  return found;
}

function recording(voice, text) {
  if (!voice.ready.has(text)) {
    const [from, size] = voice.places[text];
    // The old form with functions also works on an older iPhone.
    voice.ready.set(text, new Promise((done, fail) => output().decodeAudioData(voice.bytes.slice(from, from + size), done, fail)));
  }
  return voice.ready.get(text);
}

/** When more words come while it speaks, only the newest words count. */
export function say(text) {
  if (!text) return;
  if (speaking) { pending = text; return; }
  pending = null;
  speaking = true;
  const mine = ++turn, voice = pack, parts = voice && output() ? pieces(text, voice.places) : null;
  if (parts) play(voice, parts, mine).catch(error => { console.warn('Recording:', error?.message); if (mine === turn) read(text, mine); });
  else read(text, mine);
}

function rest(mine, wait = REST) {
  clearTimeout(timer);
  timer = setTimeout(() => { if (mine !== turn) return; speaking = false; if (pending) say(pending); }, wait);
}

async function play(voice, parts, mine) {
  const box = output();
  if (box.state !== 'running') await Promise.race([box.resume(), new Promise(done => setTimeout(done, 400))]);
  if (box.state !== 'running') throw new Error('The sound is off');
  const buffers = await Promise.all(parts.map(it => recording(voice, it)));
  if (mine !== turn) return;
  let at = box.currentTime + 0.02;
  playing = buffers.map(buffer => {
    const it = box.createBufferSource();
    it.buffer = buffer;
    it.connect(box.destination);
    it.start(at);
    at += buffer.duration + BREATH;
    return it;
  });
  rest(mine, (at - box.currentTime - BREATH) * 1000 + REST);
}

/** The voice of the phone. */
function read(text, mine) {
  if (!speech) return rest(mine, 0);
  try {
    const words = new SpeechSynthesisUtterance(text), all = speech.getVoices().filter(it => /^en[-_]/i.test(it.lang) && GOOD.some(name => it.name.startsWith(name)));
    const rank = it => (/premium/i.test(it.name + it.voiceURI) ? 0 : /enhanced/i.test(it.name + it.voiceURI) ? 1 : 2) * 100 + (/US/i.test(it.lang) ? 0 : 50) + GOOD.findIndex(name => it.name.startsWith(name));
    words.voice = all.sort((a, b) => rank(a) - rank(b))[0] || null;
    words.lang = words.voice?.lang || 'en-US';
    words.rate = 0.92;
    words.onend = words.onerror = () => { if (mine === turn) rest(mine); };
    speech.resume();
    speech.speak(words);
  } catch { /* The words on the screen are sufficient. */ }
  // Some browsers never tell that they finished.
  rest(mine, 3000 + text.length * 120);
}

export function stop() {
  turn++;
  pending = null;
  speaking = false;
  clearTimeout(timer);
  for (const it of playing) try { it.stop(); } catch { /* It did not start. */ }
  playing = [];
  try { if (speech?.speaking || speech?.pending) speech.cancel(); } catch { /* Nothing to stop. */ }
}
