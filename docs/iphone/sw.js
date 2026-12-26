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

async function keep(name, request, answer) {
  // A part of a file, or an error page, must not stay.
  if (answer.status === 200) { try { await (await caches.open(name)).put(request, answer.clone()); } catch { /* The phone is full. */ } }
  return answer;
}

async function serverFirst(request) {
  const old = await caches.match(request, { ignoreSearch: true });
  const fresh = fetch(request, { cache: 'no-cache' }).then(it => keep(CODE, request, it));
  if (!old) return fresh;
  fresh.catch(() => {});
  const late = new Promise(done => setTimeout(done, SLOW_MS));
  return Promise.race([fresh, late]).then(it => it?.ok ? it : old, () => old);
}

async function phoneFirst(name, request) {
  return await caches.match(request) || keep(name, request, await fetch(request));
}

self.addEventListener('fetch', event => {
  const { request } = event, address = new URL(request.url);
  if (request.method !== 'GET' || address.origin !== self.location.origin || request.headers.has('range')) return;
  const large = /\/vendor\/|\/fonts\//.test(address.pathname), image = /\.(jpg|webp|png)$/.test(address.pathname);
  event.respondWith(large ? phoneFirst(LARGE, request) : image ? phoneFirst(IMAGES, request) : serverFirst(request));
});
