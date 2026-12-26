// Finds the people in a picture: faces, arms, and the shape of the body. Everything runs on this phone.
// MediaPipe 0.10.35 on purpose: later versions send usage data to Google, and this one does not.
import { FaceDetector, FaceLandmarker, ImageSegmenter, PoseLandmarker } from '../vendor/mediapipe-0.10.35/vision_bundle.mjs';

const at = path => new URL(`../vendor/${path}`, import.meta.url).href;
const wasm = 'mediapipe-0.10.35/vision_wasm_module_internal';

/** Each task takes the factory one time, so each one needs it again. */
async function fileset() {
  self.ModuleFactory = (await import(at(`${wasm}.js`))).default;
  return { wasmLoaderPath: '', wasmBinaryPath: at(`${wasm}.wasm`) };
}
// The processor is slower than the graphics chip, but its results are the same on all iPhones.
const base = model => ({ modelAssetPath: at(`models/${model}`), delegate: 'CPU' });

const NOSE = 0, L_EYE = 2, R_EYE = 5, L_EAR = 7, R_EAR = 8, L_MOUTH = 9, R_MOUTH = 10;
const JOINTS = { leftShoulder: 11, rightShoulder: 12, leftElbow: 13, rightElbow: 14, leftWrist: 15, rightWrist: 16, leftHip: 23, rightHip: 24, leftAnkle: 27, rightAnkle: 28, leftEye: L_EYE, rightEye: R_EYE };
const clamp = (value, low, high) => Math.min(high, Math.max(low, value));
const degrees = 180 / Math.PI;

export class Detector {
  last = 0;
  before = [];
  turn = 0;

  async load() {
    // This one finds all faces, also small ones in a group. The next one reads one face at a time.
    this.finder = await FaceDetector.createFromOptions(await fileset(), { baseOptions: base('blaze_face_full_range.tflite'), runningMode: 'IMAGE', minDetectionConfidence: 0.45 });
    this.face = await FaceLandmarker.createFromOptions(await fileset(), {
      baseOptions: base('face_landmarker.task'), runningMode: 'IMAGE', numFaces: 2, minFaceDetectionConfidence: 0.3, minFacePresenceConfidence: 0.3,
      outputFaceBlendshapes: true, outputFacialTransformationMatrixes: true,
    });
    this.pose = await PoseLandmarker.createFromOptions(await fileset(), { baseOptions: base('pose_landmarker_lite.task'), runningMode: 'VIDEO', numPoses: 1 });
    this.mode = 'VIDEO';
  }

  /** One picture of the camera. [people] is how many the pose needs. */
  async live(image, people) {
    // A group has no rules for the arms. So it needs no body, and stays fast.
    if (people > 1) return this.read(image, [], 2);
    if (this.mode !== 'VIDEO') { await this.pose.setOptions({ runningMode: 'VIDEO' }); this.mode = 'VIDEO'; }
    // The time must always increase.
    this.last = Math.max(this.last + 1, performance.now());
    return this.read(image, this.pose.detectForVideo(image, this.last).landmarks, 2);
  }

  /** One photo, without the pictures before it. */
  async still(image) {
    if (this.mode !== 'IMAGE') { await this.pose.setOptions({ runningMode: 'IMAGE' }); this.mode = 'IMAGE'; }
    this.before = [];
    return this.read(image, this.pose.detect(image).landmarks, 9);
  }

  /** [looks] is how many faces it reads in detail now. The others keep their last details for a short time. */
  read(image, bodies, looks) {
    const { width, height } = image, now = performance.now();
    const found = this.finder.detect(image).detections.map(({ boundingBox: b }) => ({ x: (b.originX + b.width / 2) / width, y: (b.originY + b.height / 2) / height, width: b.width / width * 1.18, height: b.height / height * 1.22 }))
      .sort((a, b) => b.height - a.height);
    const same = face => this.before.find(it => Math.hypot((it.x - face.x) / face.width, (it.y - face.y) / face.height) < 0.6 && now - it.at < 1500);
    const old = found.map(same);
    // The face that waited longest comes first.
    const order = found.map((_, index) => index).sort((a, b) => (old[a]?.at ?? 0) - (old[b]?.at ?? 0)).slice(0, looks);
    const faces = found.map((face, index) => {
      const fresh = order.includes(index) ? this.detail(image, face) : null;
      if (fresh) return { ...fresh, at: now };
      const it = old[index];
      return it ? { ...it, x: face.x, y: face.y } : { ...face, yaw: 0, pitch: 0, roll: 0, smile: null, open: null, at: 0 };
    }).sort((a, b) => b.height - a.height);
    this.before = faces.filter(it => it.at);
    // The person looks away. The body still tells the place and the size of the head.
    if (!faces.length && bodies.length) { const it = head(bodies[0], width / height); if (it) faces.push({ ...it, pitch: 0, smile: null, open: null }); }
    const body = faces.length ? nearest(bodies, faces[0], width / height) : null;
    return { faces, body: body ? joints(body, width / height) : null, aspect: width / height };
  }

  detail(image, face) {
    const { width, height } = image, reach = face.height * height * 1.1, x = face.x * width, y = face.y * height;
    const left = Math.round(clamp(x - reach, 0, width - 2)), top = Math.round(clamp(y - reach, 0, height - 2));
    const p = { left, top, width: Math.round(clamp(x + reach, left + 2, width)) - left, height: Math.round(clamp(y + reach, top + 2, height)) - top };
    const result = this.face.detect(cut(image, p));
    // In a hug, the part of one face also has the other face.
    const far = points => Math.hypot(p.left + points[1].x * p.width - x, p.top + points[1].y * p.height - y);
    let best = -1;
    result.faceLandmarks.forEach((it, index) => { if (far(it) < face.height * height * 0.5 && (best < 0 || far(it) < far(result.faceLandmarks[best]))) best = index; });
    if (best < 0) return null;
    const points = result.faceLandmarks[best];
    let l = 1, r = 0, t = 1, b = 0;
    for (const it of points) { l = Math.min(l, it.x); r = Math.max(r, it.x); t = Math.min(t, it.y); b = Math.max(b, it.y); }
    const shapes = Object.fromEntries((result.faceBlendshapes[best]?.categories || []).map(it => [it.categoryName, it.score])), m = result.facialTransformationMatrixes[best]?.data;
    return {
      // The limits of the poses are for a box that also has a part of the forehead.
      x: (p.left + (l + r) / 2 * p.width) / width, y: (p.top + (t + b) / 2 * p.height) / height, width: (r - l) * p.width / width * 1.15, height: (b - t) * p.height / height * 1.15,
      // The third column of the matrix is the direction of the nose.
      yaw: m ? Math.atan2(m[8], m[10]) * degrees : 0, pitch: m ? Math.asin(clamp(m[9], -1, 1)) * degrees : 0, roll: m ? Math.atan2(m[1], m[0]) * degrees : 0,
      smile: ((shapes.mouthSmileLeft ?? 0) + (shapes.mouthSmileRight ?? 0)) / 2,
      // Both eyes must be closed. Narrow eyes, or eyes in a laugh, are open.
      open: 1 - Math.min(shapes.eyeBlinkLeft ?? 0, shapes.eyeBlinkRight ?? 0),
    };
  }

  /** How much each point belongs to a person, and to the skin of a face, 0 to 1. The model comes only when the user adds a pose. */
  async mask(images) {
    const cutter = await ImageSegmenter.createFromOptions(await fileset(), { baseOptions: base('selfie_multiclass_256x256.tflite'), runningMode: 'IMAGE', outputConfidenceMasks: true, outputCategoryMask: false });
    try {
      return images.map(image => {
        const result = cutter.segment(image), [back, , , face] = result.confidenceMasks;
        const copy = { width: back.width, height: back.height, person: back.getAsFloat32Array().map(it => 1 - it), face: face.getAsFloat32Array().slice() };
        result.close?.();
        return copy;
      });
    } finally {
      cutter.close();
    }
  }
}

/** The head of a body, from the eyes, the ears and the mouth. */
function head(points, aspect) {
  const p = index => ({ x: points[index].x * aspect, y: points[index].y });
  if ((points[NOSE].visibility ?? 1) < 0.5) return null;
  const [nose, le, re, la, ra, lm, rm] = [NOSE, L_EYE, R_EYE, L_EAR, R_EAR, L_MOUTH, R_MOUTH].map(p);
  const eyes = { x: (le.x + re.x) / 2, y: (le.y + re.y) / 2 }, mouth = { x: (lm.x + rm.x) / 2, y: (lm.y + rm.y) / 2 };
  const down = Math.hypot(eyes.x - mouth.x, eyes.y - mouth.y), wide = Math.hypot(la.x - ra.x, la.y - ra.y);
  const height = Math.max(down * 2.6, wide * 1.1);
  if (height < 0.02) return null;
  const x = (la.x + ra.x) / 2, off = wide > 0.005 ? (nose.x - x) / (wide / 2) : 1;
  return {
    x: ((eyes.x + mouth.x) / 2 * 0.6 + x * 0.4) / aspect, y: eyes.y * 0.55 + mouth.y * 0.45, height, width: height * 0.8 / aspect,
    yaw: clamp(off, -1, 1) * 45, roll: Math.atan2(le.y - re.y, le.x - re.x) * degrees,
  };
}

function cut(image, part) {
  const data = new Uint8ClampedArray(part.width * part.height * 4);
  for (let y = 0; y < part.height; y++) {
    const start = ((part.top + y) * image.width + part.left) * 4;
    data.set(image.data.subarray(start, start + part.width * 4), y * part.width * 4);
  }
  return new ImageData(data, part.width, part.height);
}

function nearest(bodies, face, aspect) {
  let best = null, least = face.height * 0.9;
  for (const it of bodies) {
    const far = Math.hypot((it[NOSE].x - face.x) * aspect, it[NOSE].y - face.y);
    if (far < least) { least = far; best = it; }
  }
  return best;
}

/** The parts that the camera really sees. The model also guesses the others. The height of the picture is the unit. */
function joints(points, aspect) {
  const body = {};
  for (const [name, index] of Object.entries(JOINTS)) {
    const it = points[index];
    if ((it.visibility ?? 1) > 0.65 && it.x >= 0 && it.x <= 1 && it.y >= 0 && it.y <= 1) body[name] = { x: it.x * aspect, y: it.y };
  }
  return body;
}
