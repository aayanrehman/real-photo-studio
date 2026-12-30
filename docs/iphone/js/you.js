// The "You" tab: the profile, the photos of the user, and the settings. All of it stays on this phone.

import { GUIDES } from './guides.js';
import { icon } from './icons.js';
import { sealed } from './seal.js';
import * as store from './store.js';
import * as voice from './voice.js';

const VOICES = [['mix', 'Mix'], ['ava', 'Ava'], ['max', 'Max'], ['emma', 'Emma']];
const dayOf = time => new Date(time).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
/** The iPhone takes many photos at one time, but the phone needs memory for them. */
const AT_ONCE = 20;

/**
 * Gives photos to the phone. The iPhone shows its menu: "Save Image" puts them in Photos, and each other app is there too.
 * The answer is "sent", "closed", "hold" (the user must hold the picture) or "failed".
 */
export async function send(files, iPhone) {
  if (navigator.canShare?.({ files })) {
    try { await navigator.share({ files }); return 'sent'; } catch (error) { return error.name === 'AbortError' ? 'closed' : 'failed'; }
  }
  if (iPhone) return 'hold';
  for (const file of files) {
    const address = URL.createObjectURL(file);
    Object.assign(document.createElement('a'), { href: address, download: file.name }).click();
    setTimeout(() => URL.revokeObjectURL(address), 10_000);
  }
  return 'sent';
}

/** The photo as the user wants to send it. */
export async function ready(photo) {
  const file = await store.photoFile(photo.id);
  if (!store.setting('stamp')) return file;
  return sealed(file, new Date(photo.time)).catch(() => file);
}

export function pages({ $, esc, go, back, sheet, closeSheet, current, iPhone, installed }) {
  let address = null, prepared = null;

  const face = size => {
    const photo = store.photo(store.setting('face')), name = store.setting('name');
    return `<span class="face" style="width:${size}px;height:${size}px;font-size:${size * 0.42}px">${photo ? `<img src="${photo.thumb}" alt="">` : name ? esc([...name][0].toUpperCase()) : icon('user', size * 0.45)}</span>`;
  };

  function you() {
    const photos = store.photos(), have = GUIDES.filter(it => store.isDone(it.id)).length, name = store.setting('name'), fresh = photos.filter(it => !it.sent);
    $('page').innerHTML = `
      <div class="head" style="justify-content:space-between;padding-right:8px"><h1>You</h1><button class="icon" data-do="settings" aria-label="Settings">${icon('settings', 25)}</button></div>
      <button class="profile" data-do="profile">${face(72)}<span><b>${name ? esc(name) : 'Add your name'}</b><small>On this phone only</small></span>${icon('pencil', 19)}</button>
      <div class="numbers"><p><b>${store.setting('real')}</b>real photos</p><p><b>${have}</b>of ${GUIDES.length} poses</p><p><b>${store.mine().length}</b>your own poses</p></div>
      <h2 class="section">Your photos</h2>
      ${photos.length ? `${fresh.length ? `<div style="padding:0 16px 14px"><button class="button gold" data-do="saveAll">${icon('download', 20)}Save ${fresh.length === 1 ? '1 photo' : `${Math.min(fresh.length, AT_ONCE)} photos`} ${iPhone ? 'to your iPhone' : ''}</button></div>` : ''}
      <div class="photos">${photos.map(it => `<button data-do="photo" data-to="${it.id}" aria-label="${esc(it.title)}, ${dayOf(it.time)}"><img src="${it.thumb}" alt="" loading="lazy">${it.sent ? '' : '<i></i>'}</button>`).join('')}</div>
      <p class="note">${fresh.length ? 'A yellow dot: this photo is only in the app. ' : ''}Save the photos you love to Photos. The iPhone can clear this app when you do not use it.</p>`
      : `<div class="empty">${icon('images', 34)}<b>Your first photo goes here</b><button class="button" data-do="find">${icon('person-standing', 20)}Find a pose</button></div>`}`;
  }

  function photo() {
    const it = store.photo(current().photo);
    if (!it) return go('you', {}, true);
    const on = store.setting('stamp');
    $('page').innerHTML = `<div class="fixed"><div class="titled"><button class="icon" data-do="back" aria-label="Back">${icon('arrow-left')}</button><div style="flex:1;min-width:0"><h1>${esc(it.title)}</h1><small>${dayOf(it.time)}</small></div>
      <button class="icon" data-do="deletePhoto" aria-label="Delete">${icon('trash-2')}</button></div>
      <div class="frame"><img id="large" src="${it.thumb}" alt="${esc(it.title)}"></div><p class="tell" id="tell" style="margin:0;color:var(--quiet)">${iPhone ? 'Tap "Save Image" in the next menu. Your other apps are there too.' : ''}</p>
      <div class="pair"><button class="button plain${on ? ' on' : ''}" data-do="photoSeal" aria-pressed="${on}">${icon(on ? 'check' : 'plus', 19)}Seal</button><button class="button plain" data-do="useFace">${icon('user', 19)}${store.setting('face') === it.id ? 'Your picture' : 'Profile'}</button></div>
      <button class="button gold" id="savePhoto" disabled>${icon('download', 20)}Save to Photos</button></div>`;
    prepared = null;
    ready(it).then(file => {
      if (current().photo !== it.id || !$('large')) return;
      if (address) URL.revokeObjectURL(address);
      address = URL.createObjectURL(file);
      $('large').src = address;
      prepared = file;
      $('savePhoto').disabled = false;
    }).catch(error => { console.warn('Photo:', error?.message); if ($('tell')) $('tell').textContent = 'This photo did not open.'; });
    $('savePhoto').onclick = async () => {
      const answer = await send([prepared], iPhone);
      if (answer === 'sent') { await store.markSent([it.id]); if ($('savePhoto')) $('savePhoto').innerHTML = `${icon('check', 20)}Done. Send again`; }
      if (answer === 'hold') $('tell').textContent = 'Hold the photo, then choose "Save to Photos".';
      if (answer === 'failed') $('tell').textContent = 'The menu did not open. Tap the button again.';
    };
  }

  const toggle = (name, title, text) => `<button class="set" role="switch" aria-checked="${!!store.setting(name)}" data-do="toggle" data-to="${name}"><span><b>${title}</b><small>${text}</small></span><i></i></button>`;
  function settings() {
    $('page').innerHTML = `<div class="titled" style="padding:8px 8px 0;margin:0"><button class="icon" data-do="back" aria-label="Back">${icon('arrow-left')}</button><h1>Settings</h1></div>
      <h2 class="group">Guide</h2><div class="sets">
        ${toggle('voice', 'Voice', 'The guide speaks to you.')}
        <div class="set" style="display:block"><b>Who speaks</b><small>"Mix" changes the voice with each pose.</small><div class="chips" style="padding:10px 0 2px">${VOICES.map(([id, title]) => `<button class="chip" data-do="speaker" data-to="${id}" aria-pressed="${store.setting('speaker') === id}">${title}</button>`).join('')}</div></div>
        ${toggle('auto', 'Automatic photo', 'It takes the photo when all is correct.')}
        ${toggle('tune', 'Photographer', 'It sets the light, the zoom and the shape before each photo.')}
        ${toggle('shape3d', 'Pose outline', 'Draws the pose on the live picture.')}</div>
      <h2 class="group">Photos</h2><div class="sets">
        ${toggle('stamp', 'Real photo seal', 'Puts the gold seal on photos that you save or send.')}
        ${toggle('sound', 'Seal sound', 'Plays when the seal lands on a new photo.')}</div>
      <h2 class="group">Your data</h2><div class="sets">
        <div class="set"><span><b>Only on this phone</b><small>There is no account. Your photos do not go to a server.</small></span></div>
        <button class="set" data-do="eraseAll"><span><b style="color:#C62828">Delete everything</b><small>Photos, poses, name and settings in this app.</small></span></button></div>
      ${iPhone && !installed ? `<p class="note">To open this like an app: in Safari, tap ${icon('share', 15)} and then "Add to Home Screen".</p>` : ''}
      <p class="note">Test version, 30 December 2026</p>`;
  }

  const actions = {
    you: () => go('you', {}, ['find', 'you'].includes(current().name)),
    settings: () => go('settings'),
    photo: id => go('photo', { photo: id }),
    toggle: (name, it) => { store.set(name, !store.setting(name)); it.setAttribute('aria-checked', store.setting(name)); if (name === 'voice') voice.stop(); },
    speaker: async id => {
      voice.unlock();
      store.set('speaker', id);
      document.querySelectorAll('[data-do=speaker]').forEach(it => it.setAttribute('aria-pressed', it.dataset.to === id));
      voice.stop();
      await voice.change(id);
      if (current().name === 'settings' && store.setting('speaker') === id) voice.say('Love it. Keep it just like that');
    },
    photoSeal: () => { store.set('stamp', !store.setting('stamp')); photo(); },
    useFace: () => { store.set('face', current().photo); photo(); },
    profile: () => {
      sheet(`<h2>Your name</h2><p>Only this phone knows it.</p><input type="text" id="myName" maxlength="40" aria-label="Your name" value="${esc(store.setting('name'))}" autocomplete="given-name" enterkeyhint="done"><button class="button gold" id="keepName">Save</button><button class="button plain" data-do="closeSheet">Not now</button>`);
      const keep = () => { store.set('name', $('myName').value.trim()); closeSheet(); you(); };
      $('keepName').onclick = keep;
      $('myName').onkeydown = event => { if (event.key === 'Enter') keep(); };
    },
    deletePhoto: () => {
      const id = current().photo;
      sheet('<h2>Delete this photo?</h2><p>A copy that you saved to Photos stays there.</p><button class="button" id="yes" style="background:#C62828">Delete</button><button class="button plain" data-do="closeSheet">Keep</button>');
      $('yes').onclick = async () => { closeSheet(); await store.removePhoto(id).catch(error => console.warn(error)); back(); };
    },
    saveAll: async () => {
      const list = store.photos().filter(it => !it.sent).slice(0, AT_ONCE);
      sheet('<div class="busy"><div class="spin"></div><h2>Getting your photos ready</h2></div>', true);
      try {
        const files = [];
        for (const it of list) files.push(await ready(it));
        // The iPhone opens its menu only from a new tap.
        sheet(`<h2>${files.length === 1 ? 'Your photo is ready' : `${files.length} photos are ready`}</h2><p>${iPhone ? `In the next menu, tap "Save ${files.length === 1 ? 'Image' : `${files.length} Images`}".` : 'Keep them on this device.'}</p><button class="button gold" id="saveNow">${icon('download', 20)}Save to Photos</button><button class="button plain" data-do="closeSheet">Not now</button>`);
        $('saveNow').onclick = async () => {
          const answer = await send(files, iPhone);
          if (answer === 'closed') return;
          closeSheet();
          if (answer === 'sent') { await store.markSent(list.map(it => it.id)); you(); }
          else sheet('<h2>Save them one by one</h2><p>This iPhone did not take all the photos at one time. Open a photo, then tap "Save to Photos".</p><button class="button plain" data-do="closeSheet">Close</button>');
        };
      } catch (error) {
        console.warn('Save all:', error?.message);
        sheet('<h2>That did not work</h2><p>Open a photo, then tap "Save to Photos".</p><button class="button plain" data-do="closeSheet">Close</button>');
      }
    },
    eraseAll: () => {
      sheet('<h2>Delete everything?</h2><p>This deletes all photos, poses and settings in this app. You cannot get them back. Copies in Photos stay.</p><button class="button" id="yes" style="background:#C62828">Delete everything</button><button class="button plain" data-do="closeSheet">Keep</button>');
      $('yes').onclick = async () => { await store.eraseAll().catch(error => console.warn(error)); location.reload(); };
    },
  };
  return { views: { you, photo, settings }, actions };
}
