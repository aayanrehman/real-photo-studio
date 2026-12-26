// Runs the detector beside the screen, so that the camera and the shutter never wait for it.
// The library must not reach any other server.
const load = self.fetch.bind(self);
self.fetch = (what, options) => new URL(what?.url || what, self.location.href).origin === self.location.origin ? load(what, options) : Promise.reject(new TypeError('Blocked'));

let detector, ready;

self.onmessage = async ({ data }) => {
  const { id, job } = data;
  try {
    if (job === 'mask') { const { Detector } = await import('./detect.js'); self.postMessage({ id, result: await new Detector().mask(data.images) }); return; }
    ready ??= import('./detect.js').then(async ({ Detector }) => { detector = new Detector(); await detector.load(); });
    await ready;
    const result = job === 'live' ? await detector.live(data.image, data.people) : job === 'still' ? await detector.still(data.image) : true;
    self.postMessage({ id, result });
  } catch (error) {
    self.postMessage({ id, error: String(error?.message || error) });
  }
};
