// The poses and the photos of the user, and which poses are done. All of it stays on this phone.

const open = () => new Promise((done, fail) => {
  const ask = indexedDB.open('studio', 2);
  // Version 2 adds the photos. The list has the small pictures, so that the large files load only when the user opens one.
  ask.onupgradeneeded = () => { for (const name of ['poses', 'photos', 'files']) if (!ask.result.objectStoreNames.contains(name)) ask.result.createObjectStore(name, { keyPath: 'id' }); };
  ask.onsuccess = () => done(ask.result);
  ask.onerror = () => fail(ask.error);
  ask.onblocked = () => fail(new Error('Blocked'));
});

async function use(mode, job, name = 'poses') {
  const base = await open();
  try {
    return await new Promise((done, fail) => {
      const change = base.transaction(name, mode), ask = job(change.objectStore(name));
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

// The photos.

let photoList = [];
/** The newest photo is first. */
export const photos = () => photoList;
export const photo = id => photoList.find(it => it.id === id);
const showPhoto = it => ({ ...it, thumb: URL.createObjectURL(new Blob([it.small.bytes], { type: it.small.type })) });

export async function loadPhotos() {
  try { photoList = (await use('readonly', it => it.getAll(), 'photos')).sort((a, b) => b.time - a.time).map(showPhoto); } catch (error) { console.warn('No photos:', error?.message); }
}

async function smaller(file) {
  const image = new Image(), address = URL.createObjectURL(file);
  try {
    image.src = address;
    await image.decode();
    const paper = document.createElement('canvas'), scale = 480 / Math.min(image.naturalWidth, image.naturalHeight);
    paper.width = Math.round(image.naturalWidth * scale);
    paper.height = Math.round(image.naturalHeight * scale);
    paper.getContext('2d').drawImage(image, 0, 0, paper.width, paper.height);
    return await new Promise((done, fail) => paper.toBlob(it => it ? done(it) : fail(new Error('No small picture')), 'image/jpeg', 0.82));
  } finally {
    URL.revokeObjectURL(address);
  }
}

/** Keeps a new photo in the app. */
export async function addPhoto(file, title, time) {
  const id = `photo-${time}`, small = await pack(await smaller(file));
  const { type, bytes } = await pack(file);
  await use('readwrite', it => it.put({ id, name: file.name, type, bytes }), 'files');
  const entry = { id, time, title, small, sent: false };
  await use('readwrite', it => it.put(entry), 'photos');
  navigator.storage?.persist?.().catch(() => {});
  photoList = [showPhoto(entry), ...photoList];
  return id;
}

export async function photoFile(id) {
  const it = await use('readonly', store => store.get(id), 'files');
  if (!it?.bytes) throw new Error('No file');
  return new File([it.bytes], it.name, { type: it.type });
}

export async function markSent(ids) {
  for (const it of photoList.filter(one => ids.includes(one.id) && !one.sent)) {
    it.sent = true;
    const { thumb, ...plain } = it;
    await use('readwrite', store => store.put(plain), 'photos').catch(error => console.warn(error?.message));
  }
}

export async function removePhoto(id) {
  await use('readwrite', it => it.delete(id), 'photos');
  await use('readwrite', it => it.delete(id), 'files');
  const old = photo(id);
  if (old) URL.revokeObjectURL(old.thumb);
  photoList = photoList.filter(it => it.id !== id);
}

export async function eraseAll() {
  for (const name of ['poses', 'photos', 'files']) await use('readwrite', it => it.clear(), name);
  localStorage.clear();
}

function read(key, usual) { try { return JSON.parse(localStorage.getItem(key)) ?? usual; } catch { return usual; } }
function write(key, value) { try { localStorage.setItem(key, JSON.stringify(value)); } catch { /* A private window has no memory. */ } }

const finished = new Set(read('done', []));
export const isDone = id => finished.has(id);
export function markDone(id) { finished.add(id); write('done', [...finished]); }
export function unmarkDone(id) { finished.delete(id); write('done', [...finished]); }

const settings = { voice: true, auto: true, tune: true, timer: 0, hint: true, stamp: true, real: 0, shape3d: false, sound: true, speaker: 'mix', name: '', face: null, ...read('settings', {}) };
export const setting = name => settings[name];
export function set(name, value) { settings[name] = value; write('settings', settings); }
