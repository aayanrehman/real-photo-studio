// Speaks like a calm photographer: slow, a pause between sentences, and one sentence ends before the next one starts.

const speech = window.speechSynthesis;
const SPEED = 0.88, BREATH = 450, REST = 900;
// The iPhone also has joke voices. These are the natural ones.
const GOOD = ['Ava', 'Samantha', 'Zoe', 'Allison', 'Evan', 'Nathan', 'Joelle', 'Noelle', 'Susan', 'Tom', 'Nicky', 'Aaron', 'Daniel', 'Kate', 'Serena', 'Jamie', 'Stephanie', 'Karen', 'Matilda', 'Lee', 'Moira', 'Tessa'];

let unlocked = false, speaking = false, pending = null, turn = 0, timer = 0, voice = null, kept = null;

function goodVoices() {
  const found = speech.getVoices().filter(it => /^en[-_]/i.test(it.lang) && it.localService !== false && GOOD.some(name => it.name.startsWith(name)));
  const rank = it => (/premium/i.test(it.name + it.voiceURI) ? 0 : /enhanced/i.test(it.name + it.voiceURI) ? 1 : 2) * 100 + (/US/i.test(it.lang) ? 0 : 50) + GOOD.findIndex(name => it.name.startsWith(name));
  found.sort((a, b) => rank(a) - rank(b));
  const best = found.filter(it => Math.floor(rank(it) / 100) === Math.floor(rank(found[0]) / 100));
  return best.slice(0, 4);
}

/** The iPhone lets a page speak only after a tap. Call this in the tap. */
export function unlock() {
  if (!speech || unlocked) return;
  unlocked = true;
  try {
    speech.getVoices();
    const quiet = new SpeechSynthesisUtterance(' ');
    quiet.volume = 0;
    speech.speak(quiet);
  } catch { /* The words on the screen are sufficient. */ }
}

/** Each pose gets a different voice. */
export function change() {
  if (!speech) return;
  try {
    const voices = goodVoices(), last = localStorage.getItem('voice');
    voice = voices.length ? voices[(voices.findIndex(it => it.voiceURI === last) + 1) % voices.length] : null;
    if (voice) localStorage.setItem('voice', voice.voiceURI);
  } catch { voice = null; }
}

const phrases = text => (text.match(/[^.!?]+[.!?]*/g) || []).map(it => it.trim()).filter(it => /\w/.test(it));

/** When more words come while it speaks, only the newest words count. */
export function say(text) {
  if (!speech || !text) return;
  if (speaking) { pending = text; return; }
  pending = null;
  speaking = true;
  const mine = ++turn;
  const parts = phrases(text);
  const next = index => {
    if (mine !== turn) return;
    clearTimeout(timer);
    if (index >= parts.length) {
      timer = setTimeout(() => { if (mine !== turn) return; speaking = false; if (pending) say(pending); }, REST);
      return;
    }
    // The browser forgets a sentence that nothing holds. Then it never tells the end.
    kept = new SpeechSynthesisUtterance(parts[index]);
    if (!voice) change();
    if (voice) { kept.voice = voice; kept.lang = voice.lang; } else kept.lang = 'en-US';
    kept.rate = SPEED;
    let ended = false;
    const end = () => { if (ended) return; ended = true; clearTimeout(timer); timer = setTimeout(() => next(index + 1), index < parts.length - 1 ? BREATH : 0); };
    kept.onend = end;
    kept.onerror = end;
    // Some browsers never tell that they finished.
    timer = setTimeout(end, 2500 + parts[index].length * 130);
    try { speech.resume(); speech.speak(kept); } catch { end(); }
  };
  next(0);
}

export function stop() {
  turn++;
  pending = null;
  speaking = false;
  clearTimeout(timer);
  try { if (speech?.speaking || speech?.pending) speech.cancel(); } catch { /* Nothing to stop. */ }
}
