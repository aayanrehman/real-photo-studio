// Keeps the app on the phone, so that it opens fast and without internet.
// Pages, styles and code always come from the server first, so an update is never stuck behind an old copy.
// The large files have a version in their path. A new version gets a new path, and the old files go away.

const CODE = 'code-1', IMAGES = 'images-1', LARGE = 'large-1';
const SLOW_MS = 6000;

self.addEventListener('install', () => self.skipWaiting());

self.addEventListener('activate', event => event.waitUntil((async () => {
  for (const name of await caches.keys()) if (![CODE, IMAGES, LARGE].includes(name)) await caches.delete(name);
  await self.clients.claim();
})()));

/** Gives the answer at once, and stores a copy while it comes in. */
function keep(event, name, answer) {
  // A part of a file, or an error page, must not stay.
  if (answer.status === 200) { const copy = answer.clone(); event.waitUntil(caches.open(name).then(it => it.put(event.request, copy)).catch(() => { /* The phone is full. */ })); }
  return answer;
}

async function serverFirst(event) {
  const { request } = event;
  const old = await caches.match(request, { ignoreSearch: true });
  const fresh = fetch(request, { cache: 'no-cache' }).then(it => keep(event, CODE, it));
  if (!old) return fresh;
  fresh.catch(() => {});
  const late = new Promise(done => setTimeout(done, SLOW_MS));
  return Promise.race([fresh, late]).then(it => it?.ok ? it : old, () => old);
}

async function phoneFirst(event, name) {
  return await caches.match(event.request) || keep(event, name, await fetch(event.request));
}

self.addEventListener('fetch', event => {
  const { request } = event, address = new URL(request.url);
  if (request.method !== 'GET' || address.origin !== self.location.origin || request.headers.has('range')) return;
  const large = /\/vendor\/|\/fonts\//.test(address.pathname), image = /\.(jpg|webp|png)$/.test(address.pathname);
  event.respondWith(large ? phoneFirst(event, LARGE) : image ? phoneFirst(event, IMAGES) : serverFirst(event));
});
