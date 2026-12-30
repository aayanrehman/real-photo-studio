import { GUIDES, OCCASIONS, STYLES, guideOf, peopleText, posesFor } from './guides.js';
import { Coach, STEPS, Talk, asSeen, canSkip, marks, people } from './brain.js';
import { Camera, SHAPES, lightOf } from './camera.js';
import { icon } from './icons.js';
import { Tuner, USUAL } from './tune.js';
import { PLAIN, Studio, WORDS, kindOf, readLight } from './light.js';
import { Pill } from './tunepill.js';
import * as eyes from './eyes.js';
import * as store from './store.js';
import * as voice from './voice.js';
import * as seal from './seal.js';
import { pages, send } from './you.js';

const $ = id => document.getElementById(id);
const esc = text => String(text).replace(/[&<>"']/g, it => `&#${it.charCodeAt(0)};`);
const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const agent = navigator.userAgent;
const iPhone = /iPhone|iPad|iPod/.test(agent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const installed = navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;
const inApp = /FBAN|FBAV|Instagram|Line\/|MicroMessenger|Snapchat|TikTok|musical_ly|BytedanceWebview|Twitter|LinkedInApp|Pinterest|GSA\//i.test(agent);
const late = () => { const hour = new Date().getHours(); return hour >= 19 || hour < 6; };
const poseOf = id => guideOf(id) || store.find(id);
const STEP_ICON = { place: 'map-pin', body: 'person-standing', hands: 'hand', face: 'smile' };
const STEP_NAME = { place: 'Place', body: 'Body', hands: 'Hands', face: 'Face' };

// The screens. The browser keeps the list of them, so a swipe from the edge goes back.

let now = { name: 'home' };
const tops = new Map();

function go(name, more = {}, replace = false) {
  tops.set(now.name, scrollY);
  const next = { name, ...more };
  history[replace ? 'replaceState' : 'pushState'](next, '');
  show(next);
}
const back = () => history.state && history.state.name !== 'home' ? history.back() : go('home', {}, true);
addEventListener('popstate', event => { closeSheet(); show(event.state || { name: 'home' }, true); });

function show(next, returned = false) {
  const leaves = now.name;
  now = next;
  clearInterval(heroTimer);
  hideResult();
  const dark = next.name === 'camera';
  document.documentElement.classList.toggle('dark', dark);
  document.querySelector('meta[name=theme-color]').content = dark ? '#0B0B0C' : '#ffffff';
  $('camera').hidden = !dark;
  $('page').hidden = dark;
  if (leaves === 'camera' && !dark) closeCamera();
  $('bar').hidden = !['home', 'find', 'you'].includes(next.name);
  if (dark) { $('page').innerHTML = ''; openCamera(next.pose); return; }
  ({ home, find, pose, own, fresh, ...me.views }[next.name] || home)();
  if (!$('bar').hidden) bar();
  scrollTo(0, returned ? tops.get(next.name) || 0 : 0);
}

document.addEventListener('click', event => {
  const it = event.target.closest('[data-do]');
  if (it) actions[it.dataset.do]?.(it.dataset.to, it);
});

const actions = {
  back,
  home: () => go('home', {}, ['find', 'you'].includes(now.name)),
  find: to => go('find', { occasion: to || now.occasion || OCCASIONS[0].id }, ['find', 'you'].includes(now.name)),
  pose: id => go('pose', { pose: id }),
  own: id => go('own', { pose: id }),
  // The voice and the camera need this tap.
  guide: id => { voice.unlock(); go('camera', { pose: id }); },
  camera: () => { voice.unlock(); go('camera'); },
  people: to => choose('people', +to),
  style: to => choose('style', to),
  add: askPicture,
  library: () => { closeSheet(); $('library').click(); },
  snap: () => { closeSheet(); $('snap').click(); },
  closeSheet,
  hint: () => { store.set('hint', false); document.querySelector('.hint')?.remove(); },
  rename: askName,
  remove: askRemove,
};

const me = pages({ $, esc, go, back, sheet, closeSheet, current: () => now, iPhone, installed });
Object.assign(actions, me.actions);

function choose(name, value) {
  const next = { ...now, [name]: now[name] === value ? null : value };
  if (next.style && !posesFor(null, next.people, next.style).length) next.style = null;
  history.replaceState(next, '');
  now = next;
  const scrolls = [...document.querySelectorAll('.chips')].map(it => it.scrollLeft);
  find();
  document.querySelectorAll('.chips').forEach((it, index) => { it.scrollLeft = scrolls[index] || 0; });
}

function bar() {
  const tab = (name, title, sign) => `<button data-do="${name}" aria-current="${now.name === name}">${icon(sign)}${title}</button>`;
  $('bar').innerHTML = `<div class="glass">${tab('home', 'Home', 'house')}${tab('find', 'Library', 'images')}${tab('you', 'You', 'user')}</div><button data-do="camera" aria-label="Open the camera">${icon('camera', 28)}</button>`;
}

const HEROES = ['s_hero', 's_shades', 's_friends', 's_lapels', 's_hug'];
let heroTimer = 0;

const ownRow = list => `<div class="row"><button class="add" data-do="add"><i>${icon('plus', 26)}</i>Add a photo</button>${list.map(it =>
  `<button class="card small" data-do="own" data-to="${it.id}"><img src="${it.image}" alt="">${done(it.id)}<span>${esc(it.title)}</span></button>`).join('')}</div>`;
const done = id => store.isDone(id) ? `<i class="done" role="img" aria-label="You have this pose">${icon('check', 17)}</i>` : '';

function home() {
  const have = GUIDES.filter(it => store.isDone(it.id)).length, next = GUIDES.find(it => !store.isDone(it.id));
  $('page').innerHTML = `
    <h1 class="head">Real Photo Studio</h1>
    <div class="hero">${HEROES.map((it, index) => `<img ${index ? `data-src` : 'class="on" src'}="img/${it}.jpg" alt="">`).join('')}
      <div class="glass"><h1>Light like a photographer.</h1><button class="button gold" data-do="camera">${icon('camera', 20)}Take a photo</button><button class="button clear" data-do="find">${icon('images', 20)}Reference photos</button></div></div>
    ${next ? `<button class="progress" data-do="pose" data-to="${next.id}">
      <svg viewBox="0 0 58 58" fill="none" stroke-width="6" stroke-linecap="round"><circle cx="29" cy="29" r="26" stroke="#fff" stroke-opacity=".18"/>${have ? `<circle cx="29" cy="29" r="26" stroke="#FFB938" pathLength="100" stroke-dasharray="${have / GUIDES.length * 100} 100" transform="rotate(-90 29 29)"/>` : ''}<text x="29" y="36">${have}</text></svg>
      <span><b>${have ? `${have} of ${GUIDES.length} poses` : 'Get your first pose'}</b><small>Next: ${next.title}</small></span><img src="${next.thumb}" alt=""></button>` : ''}
    <h2 class="section">Reference photos</h2>
    <div class="row">${OCCASIONS.map(it => { const poses = posesFor(it.id), got = poses.filter(p => store.isDone(p.id)).length;
      return `<button class="card occasion" data-do="find" data-to="${it.id}"><img src="img/t/${it.cover}.jpg" alt=""><span>${it.title}<small>${got ? `${got} of ${poses.length} done` : `${poses.length} poses`}</small></span></button>`; }).join('')}</div>
    <h2 class="section">Your references</h2>${ownRow(store.mine())}
    ${iPhone && !installed && !inApp && store.setting('hint') ? `<div class="hint"><b>Keep it on your Home Screen</b>In Safari, tap ${icon('share', 18)} and then "Add to Home Screen". It then opens like an app. Poses that you add here do not move there, so do this first.<button class="close" data-do="hint" aria-label="Close">${icon('x', 20)}</button></div>` : ''}
    <p class="note">Your photos and poses stay on this phone. Example pictures are made with AI. Your photo is always real.</p>`;
  const pictures = [...document.querySelectorAll('.hero > img')];
  let index = 0;
  if (!calm) heroTimer = setInterval(async () => {
    const from = pictures[index], to = pictures[index = (index + 1) % pictures.length];
    if (to.dataset.src) { to.src = to.dataset.src; delete to.dataset.src; }
    try { await to.decode(); } catch { return; }
    from.classList.remove('on');
    to.classList.add('on');
  }, 4500);
}

const card = it => `<button class="card" data-do="pose" data-to="${it.id}"><img src="${it.thumb}" alt="" loading="lazy">${done(it.id)}<em>${it.label}</em><span>${it.title}</span></button>`;
const chip = (name, value, title, on, sign) => `<button class="chip" data-do="${name}" data-to="${value}" aria-pressed="${on}">${sign ? icon(sign, 18) : ''}${title}</button>`;

function find() {
  const { occasion, people: count, style } = now, poses = posesFor(occasion, count, style);
  // A choice must never give an empty page. Poses from the other occasions come below.
  const others = count || style ? posesFor(null, count, style).filter(it => !poses.includes(it)) : [];
  const own = store.mine().filter(it => !count || Math.min(it.people, 3) === count);
  $('page').innerHTML = `
    <h1 class="head" style="padding:0 16px;font-size:28px">Reference photos</h1>
    <div class="chips">${OCCASIONS.map(it => chip('find', it.id, it.title, it.id === occasion)).join('')}</div>
    <p class="label">How many people?</p>
    <div class="chips">${[1, 2, 3].map(it => chip('people', it, it === 3 ? '3+' : it, it === count, it === 1 ? 'user' : 'users')).join('')}</div>
    <div class="chips">${STYLES.filter(it => posesFor(null, count, it.id).length).map(it => chip('style', it.id, it.title, it.id === style)).join('')}</div>
    ${own.length ? `<h2 class="section" style="padding:16px 16px 10px">Your poses</h2>${ownRow(own)}<h2 class="section" style="padding:20px 16px 0">Poses to try</h2>` : ''}
    <div class="grid">${poses.map(card).join('')}</div>
    ${others.length ? `<h2 class="section" style="padding:${poses.length ? 24 : 8}px 16px 0">From other occasions</h2><div class="grid">${others.map(card).join('')}</div>` : ''}
    ${own.length ? '' : `<div style="padding:16px 16px 0"><button class="button plain" data-do="add">${icon('plus', 20)}Add a pose you like</button></div>`}`;
  document.querySelector('.chips [aria-pressed=true]')?.scrollIntoView({ block: 'nearest', inline: 'center' });
}

function pose() {
  const it = guideOf(now.pose);
  if (!it) return home();
  $('page').innerHTML = `<div class="cover"><img src="${it.image}" alt="${it.title}"><button class="icon" data-do="back" aria-label="Back">${icon('arrow-left')}</button></div>
    <div class="about"><h1>${it.title}</h1><p class="fact">${icon('smartphone', 18)}${it.phone}</p>${it.prop ? `<p class="fact">${icon('shopping-bag', 18)}${it.prop}</p>` : ''}<div style="height:10px"></div>
    ${STEPS.map(step => `<div class="step"><i>${icon(STEP_ICON[step], 20)}</i><p><b>${STEP_NAME[step]}</b>${it[step]}</p></div>`).join('')}
    <p class="note" style="padding:12px 0 0">Example picture made with AI. Your photo is always real.</p></div>
    <div class="foot"><button class="button" data-do="guide" data-to="${it.id}">${icon('camera', 20)}Shoot this</button></div>`;
}

// The poses of the user.

function own() {
  const it = store.find(now.pose);
  if (!it) return home();
  $('page').innerHTML = `<div class="fixed"><div class="titled"><button class="icon" data-do="back" aria-label="Back">${icon('arrow-left')}</button><h1>${esc(it.title)}</h1>
    <button class="icon" data-do="rename" aria-label="Change the name">${icon('pencil')}</button><button class="icon" data-do="remove" aria-label="Delete">${icon('trash-2')}</button></div>
    <div class="shape"><div><img src="${it.image}" alt="${esc(it.title)}"></div></div><button class="button gold" data-do="guide" data-to="${it.id}">${icon('camera', 20)}Guide me</button></div>`;
}

function sheet(html, locked = false) {
  $('sheet').innerHTML = html;
  $('sheet').oncancel = event => { if (locked) event.preventDefault(); };
  $('sheet').onclick = event => { if (!locked && event.target === $('sheet')) closeSheet(); };
  if (!$('sheet').open) $('sheet').showModal();
}
function closeSheet() { if ($('sheet').open) $('sheet').close(); }

function askPicture() {
  sheet(`<h2>Add a photo you like</h2><p>Use any picture with a clear face. The app reads the pose and keeps the photo as a reference. The picture stays on this phone.</p>
    <button class="button gold" data-do="library">${icon('images', 20)}From your library</button><button class="button plain" data-do="snap">${icon('camera', 20)}With the camera</button><button class="button spare" data-do="closeSheet">Not now</button>`);
}

let draft = null;
for (const id of ['library', 'snap']) $(id).addEventListener('change', async event => {
  const file = event.target.files[0];
  event.target.value = '';
  if (!file) return;
  sheet('<div class="busy"><div class="spin"></div><h2>Reading the pose</h2><p id="reading">The first time takes a little longer.</p></div>', true);
  try {
    const { readPose } = await import('./outline.js');
    draft = await readPose(file, text => { if ($('reading')) $('reading').textContent = text; });
    if (!draft) return sorry('No clear person here', 'Use a picture where the face and the body are easy to see.');
    closeSheet();
    go('fresh');
  } catch (error) {
    console.warn('Pose:', error?.message || error);
    sorry('That did not work', 'This picture did not open. Please try a different one.');
  }
});
const sorry = (title, text) => sheet(`<h2>${title}</h2><p>${text}</p><button class="button gold" data-do="library">Choose another picture</button><button class="button plain" data-do="closeSheet">Close</button>`);

function fresh() {
  if (!draft) return go('home', {}, true);
  const address = URL.createObjectURL(draft.picture), usual = `My pose ${store.mine().length + 1}`;
  $('page').innerHTML = `<div class="fixed"><div class="titled"><button class="icon" data-do="back" aria-label="Close">${icon('x')}</button><h1>We got the pose</h1></div>
    <div class="shape"><div><img src="${address}" alt="Your reference photo"><em>${peopleText(draft.people)}</em></div></div>
    <input type="text" id="name" maxlength="40" placeholder="Name: ${usual}" aria-label="Name" autocomplete="off" enterkeyhint="done">
    <div class="pair"><button class="button plain" id="save">${icon('bookmark-plus', 20)}Save</button><button class="button gold" id="saveTry" style="flex:1.4">${icon('camera', 20)}Save and try</button></div></div>`;
  $('name').onkeydown = event => { if (event.key === 'Enter') event.target.blur(); };
  const save = async start => {
    if (start) voice.unlock();
    $('save').disabled = $('saveTry').disabled = true;
    try {
      const it = await store.add({ ...draft, title: $('name').value.trim() || usual });
      URL.revokeObjectURL(address);
      draft = null;
      // "Back" goes to the pose, not to the form.
      go('own', { pose: it.id }, true);
      if (start) go('camera', { pose: it.id });
    } catch (error) {
      console.warn('Save:', error?.message || error);
      $('save').disabled = $('saveTry').disabled = false;
      sheet('<h2>The pose is not saved</h2><p>This phone did not give space for it. A private window cannot keep poses.</p><button class="button plain" data-do="closeSheet">Close</button>');
    }
  };
  $('save').onclick = () => save(false);
  $('saveTry').onclick = () => save(true);
}

function askName() {
  const it = store.find(now.pose);
  sheet(`<h2>Name</h2><input type="text" id="newName" maxlength="40" aria-label="Name" value="${esc(it.title)}" autocomplete="off" style="margin:8px 0 4px"><button class="button gold" id="keepName">Save</button><button class="button plain" data-do="closeSheet">Not now</button>`);
  $('keepName').onclick = async () => {
    const title = $('newName').value.trim();
    if (!title) return;
    closeSheet();
    await store.rename(it.id, title).catch(error => console.warn(error));
    own();
  };
}

function askRemove() {
  sheet('<h2>Delete this pose?</h2><p>The photos that you took with it stay.</p><button class="button" id="yes" style="background:#C62828">Delete</button><button class="button plain" data-do="closeSheet">Keep</button>');
  $('yes').onclick = async () => { closeSheet(); await store.remove(now.pose).catch(error => console.warn(error)); back(); };
}

// The camera.

let guide = null, coach = null, talk = null, shape = '4:3', drawn = false, session = 0, finishedSteps = 0;
const camera = new Camera($('video'), cameraState);

/** Only a selfie pose starts with the front camera. When the user changed the camera for a pose, the app remembers it. */
const cameraFor = it => (it && store.setting('cameras')?.[it.id]) ?? it?.front === true;

function openCamera(id) {
  guide = poseOf(id) || null;
  // The assistant changes the shape for a full-length pose, so that the user sees it.
  shape = guide?.spec.full && !store.setting('tune') ? '9:16' : '4:3';
  tuner = null;
  pill.clear();
  coach = guide && new Coach(guide.spec, !guide.own);
  talk = guide && new Talk(guide.own ? null : guide, guide.spec);
  if (coach) coach.auto = store.setting('auto');
  finishedSteps = 0;
  if (guide) voice.change(store.setting('speaker'));
  $('outline').hidden = $('example').hidden = $('panel').hidden = !guide;
  // The photo in the corner is the reference. The outline is only for people who turn it on.
  drawn = !!store.setting('shape3d');
  if (!drawn) $('outline').hidden = true;
  $('example').classList.remove('large');
  if (guide) { $('outline').src = guide.outlineUrl; $('example').firstChild.src = guide.thumb || guide.image; }
  else { $('outline').removeAttribute('src'); $('marks').innerHTML = ''; }
  $('ring').classList.remove('on');
  $('words').textContent = '';
  $('panelIcon').dataset.name = '';
  controls();
  layout();
  camera.start(cameraFor(guide));
}

function closeCamera() {
  stopCount();
  session++;
  tuner = null;
  told = null;
  studio.stop();
  pill.clear();
  camera.stop();
  voice.stop();
  guide = coach = talk = null;
}

function controls() {
  const speaks = store.setting('voice');
  $('tools').innerHTML = `<button class="icon" data-cam="close" aria-label="Close">${icon('x')}</button><button class="icon" data-cam="shape" aria-label="Photo shape: ${shape}"><b>${shape}</b></button>${guide
    ? `<button class="icon" data-cam="voice" aria-label="${speaks ? 'Turn the voice off' : 'Turn the voice on'}">${icon(speaks ? 'volume-2' : 'volume-x')}</button>` : '<span class="icon"></span>'}`;
  $('modes').innerHTML = `<button role="tab" data-cam="guided" aria-selected="${!!guide}">Guided</button><button role="tab" data-cam="photo" aria-selected="${!guide}">Photo</button>`;
  $('auto').style.visibility = guide ? '' : 'hidden';
  $('auto').setAttribute('aria-checked', store.setting('auto'));
  $('auto').setAttribute('aria-label', 'Take the photo automatically');
  $('auto').innerHTML = `${icon('aperture')}Auto`;
  $('flip').innerHTML = icon('switch-camera', 24);
  const wait = store.setting('timer');
  $('timer').innerHTML = `${icon('timer')}${wait ? `<b>${wait}s</b>` : ''}`;
  $('timer').classList.toggle('on', !!wait);
  $('timer').setAttribute('aria-label', wait ? `Timer: ${wait} seconds` : 'Timer is off');
  $('steps').innerHTML = guide && !guide.own ? STEPS.map(it => `<button data-cam="step" data-step="${it}">${STEP_NAME[it]}</button>`).join('') : '';
}

/** The picture on the screen has the shape of the photo. The user sees exactly what the camera takes. */
function layout() {
  const box = $('camera'), css = getComputedStyle(box), wide = box.clientWidth, high = box.clientHeight - parseFloat(css.paddingTop) - parseFloat(css.paddingBottom);
  const usual = Math.min(wide * 4 / 3, high - (high < 650 ? 236 : 250)), tall = shape === '9:16' && !guide;
  const h = tall ? Math.min(wide * 16 / 9, high) : shape === '1:1' ? usual * 0.75 : usual, w = h * SHAPES[shape];
  const full = w * 4 < h * 3 ? h : w * 4 / 3;
  box.classList.toggle('tall', tall);
  for (const [name, value] of Object.entries({ usual, w, h, fw: full * 0.75, fh: full, down: tall ? 0 : (usual - h) / 2 })) box.style.setProperty(`--${name}`, `${value}px`);
}
addEventListener('resize', () => { if (now.name === 'camera') layout(); });

const TROUBLE = {
  denied: ['The camera is off for this page', installed ? 'Open the iPhone Settings, then Apps, Safari, Camera. Choose Allow. Then come back.' : 'Tap the page menu next to the address, then Website Settings, and set Camera to Allow. Then try again.', 'Try again'],
  none: ['No camera here', 'This device has no camera that the app can use.', 'Try again'],
  busy: ['The camera did not start', 'A different app may use it. Close that app, then try again.', 'Try again'],
  unsupported: ['This browser has no camera access', 'Open this page in Safari.', null],
};

function cameraState(state) {
  $('shutter').disabled = state !== 'live';
  if (state !== 'live') stopCount();
  $('flip').disabled = state === 'starting';
  $('trouble').hidden = !TROUBLE[state];
  $('video').classList.toggle('mirror', !!camera.mirror);
  $('outline').classList.toggle('mirror', !!camera.mirror);
  $('example').classList.toggle('mirror', !!camera.mirror);
  if (TROUBLE[state]) {
    session++;
    voice.stop();
    const app = inApp && ['denied', 'unsupported'].includes(state);
    const [title, text, again] = app ? ['Open this page in Safari', 'The browser inside this app cannot use the camera. Copy the link, and paste it in Safari.', null] : TROUBLE[state];
    $('trouble').innerHTML = `${icon('camera-off', 34)}<h2>${title}</h2><p>${text}</p>${again ? `<button class="button gold" data-cam="retry">${again}</button>` : `<button class="button gold" data-cam="copy">${icon('copy', 18)}Copy the link</button>`}`;
  }
  if (state === 'live') { layout(); newTuner(); if ($('result').hidden) watch(); }
}

$('camera').addEventListener('click', async event => {
  const it = event.target.closest('[data-cam]');
  if (!it) return;
  switch (it.dataset.cam) {
    case 'close': back(); break;
    case 'shape': { const all = Object.keys(SHAPES); shape = all[(all.indexOf(shape) + 1) % all.length]; tuner?.byHand('shape', shape); pill.drop('shape'); controls(); steps(); layout(); break; }
    case 'voice': voice.unlock(); store.set('voice', !store.setting('voice')); if (!store.setting('voice')) voice.stop(); controls(); steps(); break;
    case 'guided': if (!guide) go('find', { occasion: OCCASIONS[0].id }, true); break;
    case 'photo': if (guide) { closeCamera(); go('camera', {}, true); } break;
    case 'step': coach.go(it.dataset.step); break;
    case 'retry': camera.start(camera.front); break;
    case 'copy': try { await navigator.clipboard.writeText(location.href); it.textContent = 'Copied'; } catch { it.textContent = location.host + location.pathname; } break;
  }
});
$('next').onclick = () => coach?.next();
$('example').onclick = () => $('example').classList.toggle('large');
$('auto').onclick = () => { store.set('auto', !store.setting('auto')); coach.auto = store.setting('auto'); coach.holdAt = null; $('auto').setAttribute('aria-checked', coach.auto); };
$('flip').onclick = () => {
  const front = !camera.front;
  if (guide) store.set('cameras', { ...store.setting('cameras'), [guide.id]: front });
  camera.start(front);
};
$('shutter').onclick = () => { voice.unlock(); press(); };
$('timer').onclick = () => { stopCount(); store.set('timer', { 0: 3, 3: 5, 5: 10 }[store.setting('timer')] || 0); controls(); steps(); };

// The timer. The app counts, so that the user has time to go to the place. A second press stops it.

let left = 0, clock = null;

function press() {
  const seconds = store.setting('timer');
  if (left) stopCount();
  else if (!seconds) shoot();
  else if (camera.running && !busy) count(seconds);
}

function count(seconds) {
  left = seconds;
  voice.stop();
  if (coach) coach.holdAt = null;
  $('camera').classList.add('counting');
  $('shutter').setAttribute('aria-label', 'Stop the timer');
  $('count').hidden = false;
  const line = $('count').querySelector('circle:last-child'), number = $('count').querySelector('b'), end = performance.now() + seconds * 1000;
  line.style.transition = 'none';
  line.style.strokeDashoffset = 0;
  void line.getBoundingClientRect();
  line.style.transition = `stroke-dashoffset ${seconds}s linear`;
  line.style.strokeDashoffset = 1;
  const show = () => {
    number.textContent = left;
    number.classList.remove('new');
    void number.offsetWidth;
    number.classList.add('new');
    if (store.setting('sound')) seal.tick(left <= 3);
  };
  show();
  // The clock of the phone gives the time, because a busy phone can miss a step.
  clock = setInterval(() => {
    const next = Math.ceil((end - performance.now()) / 1000);
    if (next <= 0) { stopCount(); shoot(); } else if (next < left) { left = next; show(); }
  }, 50);
}

function stopCount() {
  clearInterval(clock);
  left = 0;
  $('camera').classList.remove('counting');
  $('shutter').setAttribute('aria-label', 'Take the photo now');
  $('count').hidden = true;
}

// The camera assistant.

let tuner = null, readFrom = 0;
const studio = new Studio($('grade'), $('video'));
const pill = new Pill($('tune'), $('desk'), (what, it) => {
  if (what === 'before') { studio.before = it; return; }
  if (!tuner) return;
  if (what === 'undo') tuner.refuse(it);
  if (what === 'light') tuner.byHand('light', it);
  showLook();
});

function newTuner() {
  const old = tuner;
  tuner = store.setting('tune') ? new Tuner(guide?.spec, camera.mirror) : null;
  // The light, the shape and what the user refused stay for the other camera.
  if (tuner && old) { tuner.off = old.off; tuner.look = { ...old.look, zoom: 1, light: old.off.has('light') ? old.look.light : PLAIN }; pill.light = tuner.look.light; pill.log = pill.log.filter(it => it.kind !== 'zoom'); }
  else if (tuner) tuner.look = { ...USUAL, shape };
  if (tuner && !guide && shape !== '4:3') tuner.off.add('shape');
  pill.hide();
  readFrom = 0;
  studio.start();
  showSun(null);
  showLook();
}

/** The live picture has the same look as the photo. */
function showLook() {
  const look = tuner?.look || { ...USUAL, shape };
  studio.set(look.light);
  if (look.shape !== shape) { shape = look.shape; controls(); steps(); layout(); }
  const mine = tuner;
  camera.setZoom(look.zoom).then(() => { if (mine === tuner) $('view').style.setProperty('--crop', camera.crop); });
}

function assist(image, faces, body, holding) {
  if (!tuner) return;
  const now = performance.now(), reading = readLight(image, faces);
  follow(faces);
  direct(reading, faces[0], now);
  if (!pill.free) return;
  if (!readFrom && tuner.off.has('light')) readFrom = -1;
  if (!readFrom) { readFrom = now; $('sweep').classList.remove('on'); void $('sweep').offsetWidth; $('sweep').classList.add('on'); }
  if (readFrom > 0) {
    pill.read(reading);
    // The detector can need a moment. The light of a photo is the light on the face, so the app waits for it.
    if (now - readFrom < (eyes.state === 'ready' || eyes.state === 'failed' ? 1300 : 6000)) return;
  }
  const change = tuner.update({ reading, faces, body }, now, holding);
  if (change) { readFrom = -1; pill.show(change); showLook(); } else if (readFrom > 0 && now - readFrom > 7500) { readFrom = -1; pill.fold(); }
}

/** The faces are parts of the 3:4 picture. The light needs their place in the full picture of the camera. */
function follow(faces) {
  const [x, y, w, h] = camera.part(3 / 4), { videoWidth: wide, videoHeight: high } = $('video');
  studio.follow(faces.map(it => ({ x: (x + it.x * w) / wide, y: (y + it.y * h) / high, height: it.height * h / high })));
}

/** Shows where the light comes from, and says what the person can do. A better place is always better than a correction. */
let told = null, toldAt = 0, seenKind = null, seenAt = 0;
function direct(reading, face, now) {
  const kind = kindOf(reading), [title, ask] = WORDS[kind](reading);
  if (kind !== seenKind) { seenKind = kind; seenAt = now; }
  if (now - seenAt < 700) return;
  if (kind !== told) { told = kind; toldAt = now; }
  // A good light needs no long talk.
  const shows = now - toldAt < 5000 || pill.state === 'light' || (ask && now - toldAt < 14000);
  showSun(shows ? reading : null, face, kind);
  if (guide) return;
  $('panel').hidden = !shows || !ask;
  if (ask && $('words').textContent !== ask) { $('words').textContent = ask; $('panelIcon').innerHTML = icon('sun', 24); $('panelIcon').dataset.name = 'sun'; $('next').hidden = true; }
}

function showSun(reading, face, kind) {
  const sun = $('sun'), flip = camera.mirror ? -1 : 1;
  let x = null, y = null;
  if (reading && kind === 'behind' && reading.spot) { x = camera.mirror ? 1 - reading.spot.x : reading.spot.x; y = reading.spot.y; }
  else if (reading && face && (Math.abs(reading.side) > 0.06 || reading.up > 0.1)) {
    // On a circle around the head, on the side of the light.
    const way = Math.atan2(Math.max(0.05, reading.up + 0.12), reading.side * flip), fx = camera.mirror ? 1 - face.x : face.x;
    const away = Math.max(face.height * 0.95, 0.15);
    x = fx + Math.cos(way) * away / 0.75; y = face.y - Math.sin(way) * away;
    sun.style.setProperty('--way', `${Math.atan2(face.y - y, (fx - x) * 0.75)}rad`);
  }
  sun.classList.toggle('on', x != null);
  sun.classList.toggle('behind', kind === 'behind');
  if (x == null) return;
  if (!sun.firstChild) sun.innerHTML = `${icon('sun', 30)}<i></i><i></i><i></i>`;
  sun.style.left = `${Math.min(94, Math.max(6, x * 100))}%`;
  sun.style.top = `${Math.min(80, Math.max(12, y * 100))}%`;
}

/** Looks at the picture about eight times each second, and guides. In the photo mode it is slower. */
async function watch() {
  const mine = ++session;
  if (!guide && !tuner) return;
  eyes.start();
  let face = null, errors = 0;
  while (mine === session && camera.running) {
    // During the timer nothing changes and nobody talks.
    if (left) { await new Promise(done => setTimeout(done, 150)); continue; }
    const began = performance.now();
    let reading = null, image = null, light = null;
    if (eyes.state === 'ready') {
      try {
        // A person who stands far away, or a group, needs more detail.
        image = camera.look(!guide || guide.spec.height[0] < 0.08 || guide.spec.people > 2 ? 960 : 640);
        if (image) {
          light = lightOf(image, face);
          // The detector takes the picture away, so the assistant measures a small copy.
          const copy = tuner ? camera.look(480) : null;
          reading = { ...await eyes.live(image, guide?.spec.people ?? 1), light };
          image = copy;
          errors = 0;
        }
      } catch (error) {
        if (++errors > 5) await new Promise(done => setTimeout(done, 1000));
      }
      if (mine !== session) return;
      face = reading?.faces[0] || null;
      if (!reading) { await new Promise(done => setTimeout(done, 120)); continue; }
    } else {
      if (eyes.state === 'off') eyes.start();
      image = tuner && camera.look(480);
    }
    if (left) continue;
    if (guide) guideNow(reading);
    if (mine !== session) return;
    if (image) assist(image, reading?.faces || [], reading?.body, coach?.holdAt != null);
    await new Promise(done => setTimeout(done, Math.max(20, (guide && reading ? 120 : 250) - (performance.now() - began))));
  }
}

function guideNow(reading) {
  const state = coach.update(reading, performance.now()), { auto } = coach;
  const words = talk.line(state, auto, late()) || (drawn ? 'Move into the outline' : 'Copy the photo in the corner');
  if ($('words').textContent !== words) { $('words').textContent = words; $('words').classList.remove('new'); void $('words').offsetWidth; $('words').classList.add('new'); }
  const sign = state.cue === 'hold' ? 'check' : STEP_ICON[state.step];
  if ($('panelIcon').dataset.name !== sign) { $('panelIcon').dataset.name = sign; $('panelIcon').innerHTML = icon(sign, 24); }
  $('next').hidden = guide.own ? !(state.cue && canSkip(state.cue)) : state.step === 'face' && !(state.cue && canSkip(state.cue));
  const good = state.cue === 'hold';
  $('outline').classList.toggle('good', good);
  $('outline').classList.toggle('quiet', !!state.cue && !good && state.cue !== 'findFace' && state.cue !== 'findPeople');
  $('ring').classList.toggle('on', state.progress > 0);
  for (const it of $('ring').children) it.style.strokeDashoffset = 1 - state.progress;
  $('marks').innerHTML = reading && drawn ? marks(state.cue, asSeen(reading, camera.mirror), guide.spec, camera.mirror).map(draw).join('') : '';
  $('chip').hidden = eyes.state === 'ready';
  $('chip').textContent = eyes.state === 'failed' ? 'No live guide on this phone. Copy the photo and press the button' : 'Getting the live guide ready…';
  steps(state.step, good);
  if (state.speak && store.setting('voice')) voice.say(reading ? talk.spoken(state, reading, auto, late()) : words);
  if (state.take) shoot();
}

let shownStep = 'place', shownGood = false;
function steps(step = shownStep, good = shownGood) {
  shownStep = step; shownGood = good;
  const place = good ? STEPS.length : STEPS.indexOf(step);
  [...$('steps').children].forEach((it, index) => {
    const ok = index < place;
    if (ok && !it.classList.contains('ok')) { it.innerHTML = `${icon('check', 15)}${STEP_NAME[STEPS[index]]}`; if (place > finishedSteps) it.classList.add('pop'); }
    if (!ok && it.classList.contains('ok')) it.textContent = STEP_NAME[STEPS[index]];
    it.classList.toggle('ok', ok);
    it.classList.toggle('now', index === place);
  });
  finishedSteps = place;
}

const f = value => (value * 1000).toFixed(1);
/** A dark edge keeps each line visible on a white wall. */
const stroke = (path, width = 7) => `<path d="${path}" stroke="#000" stroke-opacity=".4" stroke-width="${width + 5}"/><path d="${path}" stroke="#FFB938" stroke-width="${width}"/>`;
function arrow(x1, y1, x2, y2) {
  const way = Math.atan2(y2 - y1, x2 - x1), side = turn => `${f(x2 - 0.026 * Math.cos(way + turn))} ${f(y2 - 0.026 * Math.sin(way + turn))}`;
  return stroke(`M${f(x1)} ${f(y1)}L${f(x2)} ${f(y2)}M${side(0.65)}L${f(x2)} ${f(y2)}L${side(-0.65)}`);
}
function draw(it) {
  switch (it.kind) {
    case 'arrow': return arrow(it.x1, it.y1, it.x2, it.y2);
    case 'line': return stroke(`M${it.points.map(p => `${f(p.x)} ${f(p.y)}`).join('L')}`, 9);
    case 'ring': return stroke(`M${f(it.x - it.w / 2)} ${f(it.y)}a${f(it.w / 2)} ${f(it.h / 2)} 0 1 0 ${f(it.w)} 0a${f(it.w / 2)} ${f(it.h / 2)} 0 1 0 ${f(-it.w)} 0`);
    case 'smile': return stroke(`M${f(it.x - it.w / 2)} ${f(it.y)}q${f(it.w / 2)} ${f(it.w * 0.55)} ${f(it.w)} 0`);
    case 'phone': {
      const side = it.up ? -1 : 1, x = 0.68, y = 0.45;
      return `<rect x="${f(x - 0.028)}" y="${f(y - 0.05)}" width="56" height="100" rx="10" stroke="#fff" stroke-width="6"/>${arrow(x, y + side * 0.075, x, y + side * 0.15)}`;
    }
    case 'resize': return [-1, 1].flatMap(sx => [-1, 1].map(sy => {
      const x = Math.min(0.68, Math.max(0.07, it.x + sx * it.w / 2)), y = Math.min(0.74, Math.max(0.07, it.y + sy * it.h / 2)), x2 = x + sx * 0.05, y2 = y + sy * 0.05;
      return it.larger ? arrow(x, y, x2, y2) : arrow(x2, y2, x, y);
    })).join('');
  }
  return '';
}

// The photo.

const PRAISE = ["That's the one", 'Look at you', 'Frame this', 'Effortless', 'Oh, this is good', 'New profile photo?'];
let photo = null, busy = false, praise = 0;

async function shoot() {
  if (busy || !camera.running) return;
  busy = true;
  session++;
  $('flash').classList.remove('on');
  void $('flash').offsetWidth;
  $('flash').classList.add('on');
  voice.stop();
  try {
    const taken = await camera.photo(SHAPES[shape], tuner && studio);
    if (now.name !== 'camera') return;
    const stamp = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 19).replace(/[:T]/g, '-');
    showResult(new File([taken.blob], `real-photo-${stamp}.jpg`, { type: 'image/jpeg' }));
  } catch (error) {
    console.warn('Photo:', error?.message || error);
    $('chip').hidden = false;
    $('chip').textContent = 'That photo did not work. Please try again';
    coach?.again();
    if (camera.running) setTimeout(watch, 1200);
  } finally {
    busy = false;
  }
}

/** Each kept photo counts. A round number gets a larger party. */
const special = count => count === 1 || count === 10 || count % 25 === 0;

function showResult(file) {
  const date = new Date(), count = (store.setting('real') || 0) + 1, party = special(count);
  photo = { file, address: URL.createObjectURL(file) };
  const shares = !!navigator.canShare?.({ files: [file] }), shown = photo, first = guide && !store.isDone(guide.id);
  // The photo stays in the app at once. "Retake" removes it.
  shown.kept = store.addPhoto(file, guide?.title || 'Photo', date.getTime()).then(id => {
    if (shown.thrown) return void store.removePhoto(id).catch(() => {});
    return id;
  }, error => {
    console.warn('Keep:', error?.message);
    if (photo === shown) document.querySelector('.tell').textContent = 'This phone did not give space for the photo. Save it to Photos now.';
  });
  store.set('real', count);
  if (guide) store.markDone(guide.id);
  shown.undo = () => { shown.thrown = true; shown.kept.then(id => id && store.removePhoto(id)).catch(() => {}); store.set('real', count - 1); if (first) store.unmarkDone(guide.id); };
  $('result').innerHTML = `<img class="back" src="${photo.address}" alt=""><div class="top"><h1>${PRAISE[praise++ % PRAISE.length]}</h1><button class="icon" id="close" aria-label="Done">${icon('x')}</button></div><p class="name">${guide ? esc(guide.title) : 'Photo'}</p>
    <div id="photo"><div><img src="${photo.address}" alt="Your photo"><i></i>
      <button id="seal" aria-label="Real photo seal" aria-pressed="true"><canvas></canvas><canvas></canvas><b></b></button></div></div><canvas id="sparks"></canvas>
    <p class="count"><b>Real photo #${count}</b><span id="sealTip">Tap the seal to remove it</span></p>
    <p class="tell">${shares && iPhone ? 'Tap "Save Image" in the next menu. Instagram, WhatsApp and your other apps are there too.' : 'The photo is in the app, in "You".'}</p>
    <div class="pair"><button class="button plain" id="retake">${icon('rotate-ccw', 20)}Retake</button><button class="button gold" id="keep" style="flex:1.4">${icon('download', 20)}Save to Photos</button></div>`;
  $('result').hidden = false;
  $('photo').style.setProperty('--room', `${$('photo').clientHeight}px`);
  const picture = $('photo').querySelector('img'), ready = seal.sealed(file, date).then(copy => { shown.copy = copy; }, error => { console.warn('Seal:', error?.message); });
  const withSeal = () => store.setting('stamp') !== false;
  /** What the user sees is what the app sends. */
  const display = () => {
    if (photo !== shown || !$('seal')) return;
    const on = withSeal();
    $('seal').setAttribute('aria-pressed', on);
    $('sealTip').textContent = on ? 'Tap the seal to remove it' : 'Tap the corner to add the seal';
    if (shares || !shown.copy) return;
    // Without the share menu, the user holds the photo to save it. So the photo must have the seal itself.
    shown.copyAddress ||= URL.createObjectURL(shown.copy);
    picture.src = on ? shown.copyAddress : shown.address;
    $('seal').classList.toggle('inside', on);
  };
  picture.decode().catch(() => {}).then(async () => {
    if (photo !== shown) return;
    await seal.show($('seal'), date);
    if (photo !== shown) return;
    display();
    if (!withSeal()) { if (!calm) sparks($('sparks'), party); return; }
    // First the photo lands, then the seal hits it.
    setTimeout(() => {
      if (photo !== shown || !$('seal')) return;
      $('seal').classList.add('land');
      setTimeout(() => {
        if (photo !== shown || !$('photo')) return;
        $('photo').classList.add('hit');
        if (store.setting('sound')) seal.ring(party);
        navigator.vibrate?.(party ? [18, 60, 18, 60, 30] : 22);
        if (!calm) sparks($('sparks'), party);
        ready.then(() => setTimeout(display, 900));
      }, calm ? 0 : 190);
    }, calm ? 0 : 520);
  });
  $('seal').onclick = () => { const on = !withSeal(); store.set('stamp', on); $('seal').classList.remove('land'); void $('seal').offsetWidth; $('seal').classList.add('land'); display(); };
  $('close').onclick = back;
  $('retake').onclick = () => { if (!shown.sent) shown.undo(); again(); };
  $('keep').onclick = async () => {
    // The iPhone opens the menu only soon after the tap. The copy is usually ready before it.
    if (withSeal() && !shown.copy) await Promise.race([ready, new Promise(done => setTimeout(done, 2500))]);
    const chosen = withSeal() && shown.copy || file;
    const answer = await send([chosen], iPhone);
    if (answer === 'sent') { shown.sent = true; shown.kept.then(id => id && store.markSent([id])); }
    if (photo !== shown || answer === 'closed') return;
    if (answer !== 'sent') {
      document.querySelector('.tell').textContent = answer === 'hold' ? 'Hold the photo for a moment, then choose "Save to Photos".' : 'The menu did not open. Tap the button again.';
      return;
    }
    $('retake').innerHTML = `${icon('camera', 20)}Take more`;
    $('keep').innerHTML = `${icon('check', 20)}Done`;
    $('keep').onclick = back;
  };
}

function hideResult() {
  $('result').hidden = true;
  $('result').innerHTML = '';
  if (photo) { URL.revokeObjectURL(photo.address); if (photo.copyAddress) URL.revokeObjectURL(photo.copyAddress); }
  photo = null;
}

function again() {
  hideResult();
  coach?.again();
  finishedSteps = 0;
  if (!camera.running) camera.start(camera.front);
  else watch();
}

/** One burst of sparks from the edge of the photo. */
function sparks(canvas, big = false) {
  const scale = Math.min(2, devicePixelRatio || 1), w = canvas.clientWidth, h = canvas.clientHeight, pen = canvas.getContext('2d');
  canvas.width = w * scale;
  canvas.height = h * scale;
  const colors = ['#FFB938', '#FFB938', '#FFE9BF', '#FF7A59'];
  const all = Array.from({ length: big ? 96 : 48 }, () => ({ angle: Math.random() * 2 * Math.PI, speed: 0.35 + Math.random() * 0.65, size: 0.6 + Math.random(), color: colors[Math.floor(Math.random() * 4)], spin: Math.random() * 9 - 4.5, start: Math.random() * 0.12 }));
  const began = performance.now();
  const frame = () => {
    const time = (performance.now() - began) / (big ? 1900 : 1300);
    if (!canvas.isConnected) return;
    pen.setTransform(scale, 0, 0, scale, 0, 0);
    pen.clearRect(0, 0, w, h);
    if (time >= 1) return;
    for (const it of all) {
      const age = Math.max(0, (time - it.start) / (1 - it.start));
      if (!age) continue;
      // Fast at first, then slow. The weight pulls them down.
      const far = 1 - (1 - age) ** 3, wide = 5 * it.size;
      pen.save();
      pen.translate(w / 2 + Math.cos(it.angle) * w * (0.4 + 0.2 * far * it.speed), h / 2 + Math.sin(it.angle) * h * (0.32 + 0.18 * far * it.speed) + age * age * 90);
      pen.rotate(it.spin * age);
      pen.globalAlpha = 1 - age * age;
      pen.fillStyle = it.color;
      pen.fillRect(-wide / 2, -wide, wide, wide * 2);
      pen.restore();
    }
    requestAnimationFrame(frame);
  };
  requestAnimationFrame(frame);
}

// The start.

document.addEventListener('visibilitychange', () => { if (document.hidden) { stopCount(); session++; voice.stop(); } });
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js', { updateViaCache: 'none' }).catch(error => console.warn('Offline copy:', error?.message));
history.replaceState({ name: 'home' }, '');
show({ name: 'home' });
Promise.all([store.load(), store.loadPhotos()]).then(() => { const again = { home, find, you: me.views.you }[now.name]; if (again && (store.mine().length || now.name === 'you')) again(); });
