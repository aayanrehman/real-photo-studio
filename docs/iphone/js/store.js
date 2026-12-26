// The poses of the user, and which poses are done. All of it stays on this phone.

const open = () => new Promise((done, fail) => {
  const ask = indexedDB.open('studio', 1);
  ask.onupgradeneeded = () => ask.result.createObjectStore('poses', { keyPath: 'id' });
  ask.onsuccess = () => done(ask.result);
  ask.onerror = () => fail(ask.error);
  ask.onblocked = () => fail(new Error('Blocked'));
});

async function use(mode, job) {
  const base = await open();
  try {
    return await new Promise((done, fail) => {
      const change = base.transaction('poses', mode), ask = job(change.objectStore('poses'));
      change.oncomplete = () => done(ask.result);
      change.onerror = change.onabort = () => fail(change.error);
    });
  } finally {
    base.close();
  }
}

/** The pictures are plain bytes. Some versions of Safari lose a Blob in the database. */
const pack = async blob => ({ type: blob.type, bytes: await blob.arrayBuffer() });

let poses = [];
/** The newest pose is first. */
export const mine = () => poses;
export const find = id => poses.find(it => it.id === id);

const show = it => ({ ...it, own: true, image: URL.createObjectURL(new Blob([it.picture.bytes], { type: it.picture.type })), outlineUrl: URL.createObjectURL(new Blob([it.shape.bytes], { type: it.shape.type })) });
const hide = it => { URL.revokeObjectURL(it.image); URL.revokeObjectURL(it.outlineUrl); };

export async function load() {
  try { poses = (await use('readonly', it => it.getAll())).sort((a, b) => b.time - a.time).map(show); } catch (error) { console.warn('No poses:', error?.message); }
}

export async function add({ title, spec, picture, shape }) {
  const time = Date.now();
  const pose = { id: `mine-${time}`, time, title, spec, people: spec.people, picture: await pack(picture), shape: await pack(shape) };
  await use('readwrite', it => it.put(pose));
  // Ask the phone not to clear the poses when it needs space.
  navigator.storage?.persist?.().catch(() => {});
  poses = [show(pose), ...poses];
  return poses[0];
}

export async function rename(id, title) {
  const pose = find(id), { image, outlineUrl, own, ...plain } = pose;
  await use('readwrite', it => it.put({ ...plain, title }));
  pose.title = title;
}

export async function remove(id) {
  await use('readwrite', it => it.delete(id));
  hide(find(id));
  poses = poses.filter(it => it.id !== id);
}

function read(key, usual) { try { return JSON.parse(localStorage.getItem(key)) ?? usual; } catch { return usual; } }
function write(key, value) { try { localStorage.setItem(key, JSON.stringify(value)); } catch { /* A private window has no memory. */ } }

const finished = new Set(read('done', []));
export const isDone = id => finished.has(id);
export function markDone(id) { finished.add(id); write('done', [...finished]); }

const settings = { voice: true, auto: true, hint: true, stamp: true, real: 0, ...read('settings', {}) };
export const setting = name => settings[name];
export function set(name, value) { settings[name] = value; write('settings', settings); }
