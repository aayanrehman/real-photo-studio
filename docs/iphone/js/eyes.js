// The page talks to the detector here. When the worker does not start, the detector runs in the page.

const START_MS = 60_000, JOB_MS = 12_000;

let worker = null, local = null, starting = null, count = 0, stops = 0;
const waiting = new Map();
/** 'off', 'loading', 'ready' or 'failed'. */
export let state = 'off';

function stop(reason) {
  worker?.terminate();
  worker = null;
  for (const { fail } of waiting.values()) fail(new Error(reason));
  waiting.clear();
}

function ask(message, limit, transfer = []) {
  return new Promise((done, fail) => {
    const id = ++count;
    const timer = setTimeout(() => { waiting.delete(id); fail(new Error('Too slow')); }, limit);
    const end = then => value => { clearTimeout(timer); waiting.delete(id); then(value); };
    waiting.set(id, { done: end(done), fail: end(fail) });
    worker.postMessage({ id, ...message }, transfer);
  });
}

async function begin() {
  state = 'loading';
  try {
    worker = new Worker(new URL('./worker.js', import.meta.url), { type: 'module' });
    worker.onmessage = ({ data }) => { const job = waiting.get(data.id); data.error ? job?.fail(new Error(data.error)) : job?.done(data.result); };
    worker.onerror = event => { event.preventDefault?.(); stop('The worker stopped'); };
    await ask({ job: 'start' }, START_MS);
  } catch (first) {
    console.warn('Detector in the page:', first.message);
    stop('Not used');
    try {
      const { Detector } = await import('./detect.js');
      local = new Detector();
      await local.load();
    } catch (second) {
      console.warn('No detector:', second?.message || second);
      local = null;
      starting = null;
      state = 'failed';
      return false;
    }
  }
  state = 'ready';
  return true;
}

/** Loads the models one time. Returns false when this phone cannot use them. */
export const start = () => starting ??= stops > 2 ? Promise.resolve((state = 'failed', false)) : begin();

async function run(message, transfer) {
  if (!await start()) throw new Error('No detector');
  if (local) return message.job === 'live' ? local.live(message.image, message.people) : local.still(message.image);
  try {
    return await ask(message, message.job === 'live' ? JOB_MS : START_MS, transfer);
  } catch (error) {
    // A stopped worker starts again with the next picture.
    if (!worker || error.message === 'Too slow') { stop('Again'); starting = null; state = 'off'; stops++; }
    throw error;
  }
}

export const live = (image, people) => run({ job: 'live', image, people }, [image.data.buffer]);
export const still = image => run({ job: 'still', image });

/** Closes the detector, so that a large job has the memory. The next picture opens it again. */
export function rest() {
  if (local || state !== 'ready') return;
  stop('Rest');
  starting = null;
  state = 'off';
}

/** The mask model runs one time for each new pose. It has its own worker, and gives all its memory back. */
export function mask(images) {
  return new Promise((done, fail) => {
    const once = new Worker(new URL('./worker.js', import.meta.url), { type: 'module' });
    const timer = setTimeout(() => end(() => fail(new Error('Too slow'))), START_MS);
    const end = then => { clearTimeout(timer); once.terminate(); then(); };
    once.onmessage = ({ data }) => end(() => data.error ? fail(new Error(data.error)) : done(data.result));
    once.onerror = event => { event.preventDefault?.(); end(() => fail(new Error('The worker stopped'))); };
    once.postMessage({ id: 0, job: 'mask', images });
  });
}
