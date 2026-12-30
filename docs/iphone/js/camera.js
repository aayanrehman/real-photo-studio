// The live picture and the photo. The photo is one real frame of the camera, cut to the shape that the screen shows.

export const SHAPES = { '4:3': 3 / 4, '9:16': 9 / 16, '1:1': 1 };

const quick = document.createElement('canvas');
const wait = ms => new Promise(done => setTimeout(done, ms));

export class Camera {
  front = false;
  running = false;
  turn = 0;
  /** The part of the zoom that the app does with the pixels. The camera does the rest, when it can. */
  crop = 1;

  /** [onState] gets 'starting', 'live', or an error: 'denied', 'none', 'busy', 'unsupported'. */
  constructor(video, onState) {
    this.video = video;
    this.onState = onState;
    video.muted = true;
    video.playsInline = true;
    video.setAttribute('muted', '');
    video.setAttribute('playsinline', '');
    document.addEventListener('visibilitychange', () => { if (this.wanted) document.hidden ? this.release() : this.start(this.front); });
    window.addEventListener('pageshow', event => { if (event.persisted && this.wanted) this.start(this.front); });
  }

  async start(front) {
    const mine = ++this.turn;
    this.wanted = true;
    this.front = front;
    this.crop = 1;
    // An iPhone runs one camera at a time. So the old one stops first.
    this.release();
    this.onState('starting');
    if (!navigator.mediaDevices?.getUserMedia) { this.onState('unsupported'); return false; }
    const size = { width: { ideal: 1920 }, height: { ideal: 1440 }, frameRate: { ideal: 30 } };
    const side = front ? 'user' : 'environment';
    // The last tries ask for less, for a phone that refuses the first one.
    const tries = [{ ...size, facingMode: { ideal: side } }, { facingMode: { ideal: side } }, true];
    let stream = null, problem = null;
    for (const video of tries) {
      try { stream = await navigator.mediaDevices.getUserMedia({ audio: false, video }); break; } catch (error) {
        problem = error;
        if (['NotAllowedError', 'SecurityError', 'NotFoundError'].includes(error.name)) break;
        await wait(250);
      }
      if (mine !== this.turn) return false;
    }
    if (mine !== this.turn) { stream?.getTracks().forEach(it => it.stop()); return false; }
    if (!stream) {
      this.onState({ NotAllowedError: 'denied', SecurityError: 'denied', NotFoundError: 'none' }[problem?.name] || 'busy');
      return false;
    }
    this.stream = stream;
    const track = stream.getVideoTracks()[0];
    // A computer has one camera, and it looks at the user.
    const facing = track.getSettings?.().facingMode;
    this.mirror = facing ? facing === 'user' : front;
    track.addEventListener('ended', () => { if (this.stream === stream && !document.hidden && this.wanted) this.start(this.front); });
    this.video.srcObject = stream;
    try { await this.video.play(); } catch { /* The next lines check for a picture. */ }
    for (let i = 0; i < 60 && mine === this.turn && !(this.video.videoWidth && this.video.readyState >= 2); i++) await wait(100);
    if (mine !== this.turn) return false;
    if (!this.video.videoWidth) { this.onState('busy'); return false; }
    this.running = true;
    this.onState('live');
    this.watch(mine);
    return true;
  }

  /** After a call or a different app, the picture can stay black. Then the camera starts again. */
  async watch(mine) {
    let still = 0, before = -1;
    while (mine === this.turn && this.running) {
      await wait(1000);
      if (mine !== this.turn || document.hidden) return;
      const track = this.stream?.getVideoTracks()[0];
      if (this.video.paused) this.video.play().catch(() => {});
      still = this.video.currentTime === before || track?.muted ? still + 1 : 0;
      before = this.video.currentTime;
      if (still >= 4 || track?.readyState === 'ended') { this.start(this.front); return; }
    }
  }

  release() {
    this.running = false;
    this.stream?.getTracks().forEach(it => it.stop());
    this.stream = null;
    this.video.srcObject = null;
  }

  stop() {
    this.wanted = false;
    this.turn++;
    this.release();
  }

  /** The part of the frame that has this shape, from the middle. All shapes come from the same 3:4 picture. */
  part(ratio) {
    const wide = this.video.videoWidth, high = this.video.videoHeight;
    const cut = (w, h, r) => w / h > r ? [h * r, h] : [w, w / r];
    const [w3, h3] = cut(wide, high, 3 / 4);
    const [w, h] = cut(w3, h3, ratio).map(it => it / this.crop);
    return [(wide - w) / 2, (high - h) / 2, w, h];
  }

  /** The zoom of the camera keeps all points of the photo. Without it, the app cuts the picture. */
  async setZoom(value) {
    const track = this.stream?.getVideoTracks()[0], range = track?.getCapabilities?.().zoom, turn = this.turn;
    let lens = 1;
    if (range?.max > 1 && (range.min ?? 1) <= 1) {
      try {
        const want = Math.min(value, range.max);
        await track.applyConstraints({ advanced: [{ zoom: want }] });
        // Some phones accept the value and do nothing.
        if (Math.abs((track.getSettings().zoom ?? 1) - want) < 0.05) lens = want;
      } catch { /* The app cuts the picture. */ }
    }
    if (turn === this.turn) this.crop = value / lens;
  }

  /** A small 3:4 copy for the detector, as the camera sees it, without the mirror. */
  look(height) {
    if (!this.running || this.video.readyState < 2) return null;
    const width = Math.round(height * 0.75);
    if (quick.width !== width || quick.height !== height) { quick.width = width; quick.height = height; }
    const pen = this.pen ??= quick.getContext('2d', { willReadFrequently: true });
    pen.drawImage(this.video, ...this.part(3 / 4), 0, 0, width, height);
    return pen.getImageData(0, 0, width, height);
  }

  /** Takes the photo in full size. A selfie is the same as on the screen.
   *  The frame is frozen first. So a change after the press is not in the photo, and [develop] can take its time. */
  async photo(ratio, develop) {
    if (!this.running || !this.video.videoWidth) throw new Error('No picture');
    const [x, y, w, h] = this.part(ratio), { mirror } = this, area = this.part(3 / 4), raw = document.createElement('canvas');
    raw.width = this.video.videoWidth;
    raw.height = this.video.videoHeight;
    const first = raw.getContext('2d');
    if (!first) throw new Error('No memory');
    first.drawImage(this.video, 0, 0);
    const small = height => {
      const copy = document.createElement('canvas');
      copy.width = Math.round(height * 0.75);
      copy.height = height;
      const pen = copy.getContext('2d', { willReadFrequently: true });
      pen.drawImage(raw, ...area, 0, 0, copy.width, height);
      return pen.getImageData(0, 0, copy.width, height);
    };
    const source = develop ? await develop(raw, small, area) : raw;
    const canvas = document.createElement('canvas');
    canvas.width = Math.round(w);
    canvas.height = Math.round(h);
    const pen = canvas.getContext('2d');
    if (!pen) throw new Error('No memory');
    if (mirror) { pen.translate(canvas.width, 0); pen.scale(-1, 1); }
    pen.drawImage(source, x, y, w, h, 0, 0, canvas.width, canvas.height);
    raw.width = raw.height = 0;
    const blob = await new Promise(done => canvas.toBlob(done, 'image/jpeg', 0.95));
    const size = [canvas.width, canvas.height];
    // An iPhone gives the memory back only when the canvas is empty.
    canvas.width = canvas.height = 0;
    if (!blob) throw new Error('No photo');
    return { blob, size };
  }
}

/** The light of the picture, 0 to 255. White areas have no detail. It never uses the brightness of the skin alone. */
export function lightOf(image, face) {
  const { data, width, height } = image, step = 6;
  let sum = 0, count = 0, faceSum = 0, faceCount = 0, faceWhite = 0, backCount = 0, backWhite = 0;
  const l = face ? face.x - face.width / 2 : 2, r = face ? face.x + face.width / 2 : 2, t = face ? face.y - face.height / 2 : 2, b = face ? face.y + face.height / 2 : 1;
  const w = r - l, h = b - t;
  for (let py = 0; py < height; py += step) for (let px = 0; px < width; px += step) {
    const i = (py * width + px) * 4, value = data[i] * 0.3 + data[i + 1] * 0.59 + data[i + 2] * 0.11, x = px / width, y = py / height;
    sum += value; count++;
    if (x > l && x < r && y > t && y < b) { faceSum += value; faceCount++; if (value >= 250) faceWhite++; }
    else if (y < b && !(x > l - w * 0.4 && x < r + w * 0.4 && y > t - h * 0.5)) { backCount++; if (value >= 250) backWhite++; }
  }
  return { frame: sum / count, face: faceCount ? faceSum / faceCount : null, blownFace: faceCount ? faceWhite / faceCount : 0, blownBackground: backCount ? backWhite / backCount : 0 };
}
