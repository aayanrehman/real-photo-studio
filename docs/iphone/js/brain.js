// The rules of the guide: what is wrong, what to say, when to take the photo, and what to draw.
// The same rules and limits as in the Android app (director/*.kt). X and Y of the marks use the height of the picture as the unit.

export const STEPS = ['place', 'body', 'hands', 'face'];
export const WIDE = 0.75;

/** cue: [step, kind of praise, usual words] */
const CUES = {
  findFace: ['place', null, 'Step into the frame'],
  onePerson: ['place', null, 'One person only, please'],
  findPeople: ['place', null, 'Bring everyone into the picture'],
  faceTheLight: ['place', 'light', 'Turn around to face the light'],
  moreLight: ['place', 'light', 'Move closer to a window'],
  lessLight: ['place', 'light', 'Too bright. Find some shade'],
  closer: ['place', 'position', 'Come a little closer'],
  back: ['place', 'position', 'Take a small step back'],
  center: ['place', 'position', 'Move to the middle'],
  raise: ['place', 'position', 'Raise the phone a little'],
  lower: ['place', 'position', 'Lower the phone a little'],
  everyoneIn: ['place', 'position', 'Someone is cut off. Move together'],
  twoRows: ['place', 'position', 'Make two rows'],
  closeGap: ['place', 'position', 'Stand closer together'],
  sameDistance: ['place', 'position', 'Stand at the same distance'],
  showFeet: ['place', 'position', 'Show your feet too. Step back'],
  shoulders: ['body', 'pose', 'Relax. Keep your shoulders level'],
  leftArm: ['hands', 'pose', 'Left arm: match the small photo'],
  rightArm: ['hands', 'pose', 'Right arm: match the small photo'],
  handsDown: ['hands', 'pose', 'Move your hands away from your face'],
  levelHead: ['face', 'pose', 'Keep your head straight'],
  chinDown: ['face', 'pose', 'Chin down a little'],
  chinUp: ['face', 'pose', 'Chin up a little'],
  turn: ['face', 'pose', 'Turn your face a little to one side'],
  look: ['face', 'pose', 'Look at the camera'],
  everyoneLooks: ['face', 'pose', 'Everyone, look at the camera'],
  openEyes: ['face', 'face', 'Open your eyes'],
  smile: ['face', 'face', 'Now a gentle smile'],
  hold: [null, null, 'Perfect. Hold still'],
};
const stepOf = cue => CUES[cue][0];
const FIXED = new Set(['findFace', 'onePerson', 'findPeople', 'closer', 'back', 'center', 'raise', 'lower', 'everyoneIn']);
/** The user can skip it, and the guide drops it after some time. A wrong reading must never stop the photo. */
export const canSkip = cue => cue !== 'hold' && !FIXED.has(cue);

const inside = (value, [low, high]) => value >= low && value <= high;
const left = face => face.x - face.width / 2, right = face => face.x + face.width / 2;

/** The people of the photo, the largest face first. Much smaller faces are strangers in the background. */
export function people(reading, spec) {
  const all = reading.faces.filter(it => it.height >= reading.faces[0].height * 0.4);
  return spec?.people === 2 ? all.slice(0, 2) : all;
}

const closed = face => (face.open ?? 1) < 0.35;
const smiles = face => (face.smile ?? 1) >= 0.22;

function lightFault({ light }) {
  if (light.blownBackground > 0.18 && light.frame - (light.face ?? light.frame) > 45) return 'faceTheLight';
  if (light.frame < 45) return 'moreLight';
  if (light.blownFace > 0.15) return 'lessLight';
  return null;
}

/** All that is wrong now, in the order of the steps. */
export function faults(reading, spec) {
  const found = spec.people === 1 ? alone(reading, spec) : together(reading, spec);
  return found.filter(Boolean).sort((a, b) => STEPS.indexOf(stepOf(a)) - STEPS.indexOf(stepOf(b)));
}

function alone(reading, spec) {
  const all = people(reading, spec);
  if (all.length !== 1) return [all.length ? 'onePerson' : 'findFace'];
  const face = all[0], body = reading.body;
  return [
    lightFault(reading),
    face.height < spec.height[0] && 'closer', face.height > spec.height[1] && 'back',
    Math.abs(face.x - 0.5) > 0.14 && 'center',
    // A face near the top means that the camera points too low.
    face.y < spec.y[0] && 'raise', face.y > spec.y[1] && 'lower',
    spec.full && body && !(body.leftAnkle || body.rightAnkle) && 'showFeet',
    ...(body ? spec.arms ? [wrongArm(armsOf(body), spec.arms)] : [
      !spec.inHand && tilt(body) > 12 && 'shoulders',
      !spec.handsNearFace && [body.leftWrist, body.rightWrist].some(it => it && Math.hypot(it.x - face.x * WIDE, it.y - face.y) < face.height * 0.6) && 'handsDown',
    ] : []),
    Math.abs(face.roll) > 18 && 'levelHead',
    face.pitch > spec.pitch[1] && 'chinDown', face.pitch < spec.pitch[0] && 'chinUp',
    Math.abs(face.yaw) < spec.turn[0] && 'turn', Math.abs(face.yaw) > spec.turn[1] && 'look',
    spec.pitch[1] >= 0 && closed(face) && 'openEyes', spec.smile && !smiles(face) && 'smile',
  ];
}

function together(reading, spec) {
  const all = people(reading, spec);
  if (all.length < 2) return ['findPeople'];
  const row = [...all].sort((a, b) => a.x - b.x), big = all[0].height, small = all.at(-1).height;
  const from = Math.min(...all.map(left)), to = Math.max(...all.map(right)), middle = all.reduce((sum, it) => sum + it.y, 0) / all.length;
  const gap = Math.max(...row.slice(1).map((it, index) => left(it) - right(row[index])));
  return [
    lightFault(reading),
    (from < 0.01 || to > 0.99 || Math.min(...all.map(it => it.y - it.height / 2)) < 0.01) && 'everyoneIn',
    big < spec.height[0] && 'closer', big > spec.height[1] && 'back',
    Math.abs((from + to) / 2 - 0.5) > 0.13 && 'center',
    middle < spec.y[0] && 'raise', middle > spec.y[1] && 'lower',
    // One long row makes each face small.
    all.length >= 6 && Math.max(...all.map(it => it.y)) - Math.min(...all.map(it => it.y)) < big && 'twoRows',
    // People who walk need more space than people who hug.
    gap > all[0].width * (spec.spacing ?? (spec.people === 2 ? 0.7 : 1.3)) && 'closeGap',
    small < big * 0.62 && 'sameDistance',
    all.some(it => Math.abs(it.yaw) > spec.turn[1] || Math.abs(it.pitch) > 28) && 'everyoneLooks',
    all.some(closed) && 'openEyes',
    spec.smile && all.filter(it => !smiles(it)).length * 2 > all.length && 'smile',
  ];
}

// The arms. The numbers are the directions of the four parts, in radians.

const direction = (a, b) => a && b ? Math.atan2(b.y - a.y, b.x - a.x) : null;
export const armsOf = body => [direction(body.leftShoulder, body.leftElbow), direction(body.leftElbow, body.leftWrist), direction(body.rightShoulder, body.rightElbow), direction(body.rightElbow, body.rightWrist)];
const apart = (a, b) => {
  if (a == null || b == null) return 0;
  const turn = Math.abs(a - b) % (2 * Math.PI);
  return Math.min(turn, 2 * Math.PI - turn);
};
const worst = (now, goal) => {
  const l = Math.max(apart(now[0], goal[0]), apart(now[1], goal[1])), r = Math.max(apart(now[2], goal[2]), apart(now[3], goal[3]));
  return l >= r ? ['leftArm', l] : ['rightArm', r];
};
function wrongArm(now, goal) {
  const flip = it => it == null ? null : Math.PI - it;
  const other = [flip(goal[2]), flip(goal[3]), flip(goal[0]), flip(goal[1])];
  // The mirror of the pose is good too, but only when it is clearly nearer. Else the voice would change the arm.
  const [arm, far] = worst(now, worst(now, other)[1] < worst(now, goal)[1] - 0.1 ? other : goal);
  return far > 0.7 ? arm : null;
}

function tilt({ leftShoulder: a, rightShoulder: b }) {
  // A person who stands sideways has a short shoulder line. Its angle means nothing.
  if (!a || !b || Math.abs(a.x - b.x) < 0.08) return 0;
  return Math.atan2(Math.abs(a.y - b.y), Math.abs(a.x - b.x)) * 180 / Math.PI;
}

// The guide.

const SETTLE = 350, HOLD = 1200, GAP = 2600, REPEAT = 8000, PATIENCE = 12_000, LOST = 500;
const READ = { place: 4500, body: 6000, hands: 6000, face: 4500 };

/**
 * Takes the user through the four steps. Each step first shows its instruction. Then the guide corrects one thing at a time.
 * A pose of the user has no words for the steps: [steps] is false, and the guide only corrects.
 */
export class Coach {
  auto = true;
  constructor(spec, steps) {
    this.spec = spec;
    this.steps = steps;
    this.step = steps ? 'place' : 'face';
    this.skipped = new Set();
    this.shown = null;
    this.candidate = null;
    this.candidateAt = 0;
    this.repeats = 0;
    this.spokenAt = -1e9;
    this.done = false;
  }

  go(step) { this.step = step; this.since = null; this.holdAt = null; this.heard = null; }

  /** Drops the correction when the photo is good without it, or goes to the next step. */
  next() {
    if (this.fix && canSkip(this.fix)) { this.skipped.add(this.fix); return; }
    const after = STEPS[STEPS.indexOf(this.step) + 1];
    if (after) this.go(after);
  }

  /** The user wants the same pose again. */
  again() { this.done = false; this.holdAt = null; this.spoken = null; this.go(this.steps ? 'place' : 'face'); }

  /** [reading] is null when there is no detector. Then only the instructions show. */
  update(reading, now) {
    this.since ??= now;
    const read = () => !this.steps || now - this.since >= READ[this.step];
    if (!reading) return { step: this.step, cue: null, progress: 0, take: false, speak: this.steps && this.speaks(this.step, now), turn: 0 };

    const place = STEPS.indexOf(this.step);
    const wrong = faults(reading, this.spec).find(it => !this.skipped.has(it) && STEPS.indexOf(stepOf(it)) <= place) ?? null;
    if (wrong !== this.candidate) { this.candidate = wrong; this.candidateAt = now; }
    if (now - this.candidateAt >= SETTLE && this.shown !== wrong) { this.shown = wrong; this.shownAt = now; }
    if (this.shown && canSkip(this.shown) && now - this.shownAt >= PATIENCE) this.skipped.add(this.shown);

    const calm = !wrong && !this.shown;
    if (calm && read() && this.step !== 'face') { this.go(STEPS[place + 1]); this.since = now; }
    const ready = calm && this.step === 'face' && read();
    // One bad reading during the hold is a mistake of the camera more often than of the person.
    if (ready) { this.holdAt ??= now; this.goodAt = now; }
    else if (this.holdAt != null && (this.shown || now - this.goodAt > LOST)) this.holdAt = null;
    const holding = this.holdAt != null;
    const progress = holding && this.auto ? Math.min(1, (now - this.holdAt) / HOLD) : 0;
    const take = progress >= 1 && ready && !this.done;
    if (take) this.done = true;

    // The instruction comes first. A person who left the correct place hears that at once.
    this.fix = this.shown && (read() || STEPS.indexOf(stepOf(this.shown)) < STEPS.indexOf(this.step)) ? this.shown : null;
    const cue = this.fix || (holding ? 'hold' : null) || (this.steps ? null : this.before ?? null);
    this.before = cue;
    const speak = (cue || this.steps) && this.speaks(cue || this.step, now);
    return { step: this.step, cue, progress, take, speak, turn: this.repeats };
  }

  speaks(words, now) {
    if (this.done) return false;
    const quiet = now - this.spokenAt, step = STEPS.includes(words);
    const speak = step ? words !== this.heard : words !== this.spoken ? quiet >= GAP : words !== 'hold' && quiet >= REPEAT * (this.repeats + 1);
    if (speak) {
      this.repeats = words === this.spoken ? this.repeats + 1 : 0;
      this.spoken = words;
      if (step) this.heard = words;
      this.spokenAt = now;
    }
    return speak;
  }
}

// The words. Each line comes one time before a line comes again.

const START = {
  place: ["Let's find your spot.", 'First, the place.', "Okay, let's build this photo.", ''],
  body: ['Good. Now your body.', 'Nice start. Next part.', 'That works. Now this.', ''],
  hands: ['Now the hands. They change everything.', 'Hands next.', 'Give your hands a job.', ''],
  face: ['Last part, your face.', 'Almost there.', 'Now breathe out. This is the photo.', ''],
};
const PRAISE = {
  light: ['Good, the light works now.', 'Better light already.', 'Yes, much better.', ''],
  position: ['Good spot.', 'Right there.', 'That distance is good.', ''],
  pose: ['Nice, that looks natural.', "That's it.", 'Good angle.', ''],
  face: ['There you are.', 'Lovely.', ''],
};
const TAKE_IT = ['This is it. Press the button', 'Looks great. Take it', 'All good. Shoot when you like'];
const LINES = {
  findFace: ["I can't see you yet. Step in", 'Ready when you are. Come into the picture', 'Your spot is free. Come in front of the camera'],
  onePerson: ['This one is a solo. Just you', 'I see someone else. Ask them to step out'],
  findPeople: ['I need everyone in here. Come in', 'Someone is missing. Get them into the picture'],
  closer: ['Come in. I want to see your eyes', 'One step to me. You look small in the frame', 'Closer. The photo is about you, not the wall', 'A bit nearer. Fill the frame'],
  back: ['Too close. Ease back a little', 'Half a step back. Let the place show too', 'Give yourself some air. Move back a touch', "I'm losing your shoulders. Go back a bit"],
  center: ['You drift to one side. Slide back to the middle', 'Shift over a little. The middle is yours', 'Line up with the middle of the screen'],
  raise: ['Your head is near the top. Phone up a little', 'Lift the phone a touch. Give your hair some space'],
  lower: ['Too much empty space above. Phone down a little', 'Phone down a touch. Less space, more you'],
  everyoneIn: ['One of you is half out. Squeeze in', 'I am losing someone at the edge. Come in'],
  closeGap: ['Too much air between you. Close the gap', 'Move in. Shoulders nearly touch'],
  sameDistance: ['One of you is much nearer to the phone. Make one line', 'Line up, so that the faces have the same size'],
  showFeet: ['I want the shoes too. A step back', 'Your feet are cut off. Give them some space'],
  shoulders: ['Roll your shoulders back, then let them drop', 'Shake it out. Then let go', 'One shoulder is up. Let it fall'],
  handsDown: ['Your hand hides your face. Let it drop', 'Hands off the face. We want to see you'],
  leftArm: ['Almost. Check your left arm in the small photo', 'Left arm, small change. Copy the photo'],
  rightArm: ['Almost. Check your right arm in the small photo', 'Right arm, small change. Copy the photo'],
  levelHead: ['Your head tips to one side. Bring it back up', 'Grow tall, like a string pulls you up'],
  chinDown: ['I see too much chin. Bring it down a touch', 'Forehead a little to the camera. Softer now', 'Chin down, eyes up. That look is strong'],
  chinUp: ['Lift your chin. Let the light reach your eyes', 'Eyes up from the floor. Chin with them'],
  look: ['Eyes on the lens, not on the screen', 'Look into the lens like it is a friend', 'Come back to me. Turn your face here'],
  everyoneLooks: ['Someone looks away. All eyes here', 'Find the lens, all of you'],
  turn: ['Straight on is flat. Turn your nose a little', 'Give me a small angle with your face'],
  openEyes: ['I caught a blink. Eyes open', 'Close your eyes, breathe in, now open them'],
  smile: ['Think of the last thing that made you laugh', 'Breathe out, then let the smile come', 'Smile with your eyes first', 'Picture a person you like at the door', 'Fake a big laugh. The real one comes after', 'Less posing, more you. Soften your face'],
  hold: ['There it is. Stay right there', "Yes, this one. Don't move", 'Love it. Keep it just like that', 'Freeze. This looks great', 'You have it. Hold that look'],
};
/** The phone is in the hand of the user, so "step back" has no meaning. */
const IN_HAND = {
  closer: ['Bend your elbow a little', 'Phone nearer. I want to see your eyes'],
  back: ['Stretch your arm a bit more', 'Too close. Give your face some space'],
  center: ['Turn the phone until you are in the middle', 'Swing the phone a little. Put yourself in the middle'],
};
const GROUP = {
  closer: ['Come in, all of you. I want to see your eyes', 'One step to me, together', 'You all look small. Come nearer'],
  back: ['Too close for all of you. Ease back a little', 'Half a step back, together'],
  center: ['Slide over together. The middle is yours', 'The whole group a little to the middle'],
  raise: ['Your heads are near the top. Phone up a little'],
  smile: ['Look at each other first, then at the camera', 'On three, everyone shout your favorite food', 'The first one to laugh pays for coffee'],
};
/** The first line is the best solution. The next lines are for a person who cannot do the first one. */
function lightLines(cue, late) {
  if (cue === 'faceTheLight') return late
    ? ['Bright light behind you. Turn it off', 'Or turn around, so that it lights your face', 'Or move the phone until that light is not in the picture']
    : ['The background is too bright. Turn around', 'Or close the curtain behind you', 'Or put a wall behind you'];
  if (cue === 'moreLight') return late
    ? ['Turn on a lamp in front of your face', 'Or stand one step behind the ceiling light', 'Or use a white screen as a lamp']
    : ['It is dark here. Move closer to a window', 'Or turn on the room light'];
  return late ? ['The light on your face is too strong. Move away from it', 'Or turn the lamp to a white wall'] : ['Strong sun on your face. Go into the shade', 'Or turn, so that the sun is behind your shoulder'];
}

const left_ = new Map(), last_ = new Map();
export function pick(key, lines) {
  let rest = left_.get(key);
  if (!rest?.length) {
    rest = [...lines].sort(() => Math.random() - 0.5);
    if (rest.length > 1 && rest.at(-1) === last_.get(key)) rest.unshift(rest.pop());
    left_.set(key, rest);
  }
  const line = rest.pop();
  last_.set(key, line);
  return line;
}

export class Talk {
  constructor(guide, spec) { this.guide = guide; this.spec = spec; }

  /** The words for the screen. They stay the same until the cue changes, or until the guide says it again. */
  line(state, auto, late) {
    if (!state.cue) return this.guide?.[state.step] || '';
    const key = `${state.cue} ${state.turn} ${auto}`;
    if (key !== this.key) { this.key = key; this.words = this.choose(state, auto, late); }
    return this.words;
  }

  choose({ cue, turn }, auto, late) {
    if (['faceTheLight', 'moreLight', 'lessLight'].includes(cue)) { const lines = lightLines(cue, late); return lines[turn % lines.length]; }
    if (cue === 'hold' && !auto) return pick('take', TAKE_IT);
    const kind = this.spec.inHand && IN_HAND[cue] ? IN_HAND : this.spec.people > 1 && GROUP[cue] ? GROUP : LINES;
    return pick(`${cue} ${kind === LINES ? '' : kind === GROUP ? 'group' : 'hand'}`, [...(kind[cue] || []), ...(kind === LINES ? [CUES[cue][2]] : [])]);
  }

  /** The words for the voice. The praise is only for a fault that is really gone. */
  spoken(state, reading, auto, late) {
    const words = this.line(state, auto, late);
    if (!state.cue) { this.before = null; return `${pick(state.step, START[state.step])} ${words}`.trim(); }
    const old = this.before;
    this.before = state.cue;
    if (!old || old === state.cue || state.cue === 'hold' || !CUES[old][1] || faults(reading, this.spec).includes(old)) return words;
    return `${pick('praise ' + CUES[old][1], PRAISE[CUES[old][1]])} ${words}`.trim();
  }
}

// The marks on the live picture. One mark shows the part to correct.

/** The reading as the user sees it: a selfie is a mirror picture. */
export function asSeen(reading, mirror) {
  if (!mirror) return reading;
  const body = reading.body && Object.fromEntries(Object.entries(reading.body).map(([name, it]) => [name, { x: WIDE - it.x, y: it.y }]));
  return { ...reading, body, faces: reading.faces.map(it => ({ ...it, x: 1 - it.x, yaw: -it.yaw, roll: -it.roll })) };
}

export function marks(cue, seen, spec, mirror) {
  const all = seen ? people(seen, spec) : [];
  if (!cue || cue === 'hold' || !all.length) return [];
  const face = all[0], body = seen.body, h = face.height, w = face.width * WIDE, x = face.x * WIDE, y = face.y;
  const many = spec.people > 1;
  const area = many ? (() => {
    const l = Math.min(...all.map(left)) * WIDE, r = Math.max(...all.map(right)) * WIDE, t = Math.min(...all.map(it => it.y - it.height / 2)), b = Math.max(...all.map(it => it.y + it.height / 2));
    return { x: (l + r) / 2, y: (t + b) / 2, w: (r - l) * 1.12, h: (b - t) * 1.4 };
  })() : { x, y, w: w * 1.2, h: h * 1.3 };
  const ring = it => ({ kind: 'ring', x: it.x * WIDE, y: it.y, w: Math.max(it.width * WIDE, it.height * 0.76) * 1.12, h: it.height * 1.18 });
  const arrow = (x1, y1, x2, y2) => ({ kind: 'arrow', x1, y1, x2, y2 });
  const smile = it => ({ kind: 'smile', x: it.x * WIDE, y: it.y + it.height * 0.27, w: it.height * 0.36 });
  const line = (...points) => { const seenPoints = points.filter(Boolean); return seenPoints.length > 1 ? [{ kind: 'line', points: seenPoints }] : []; };
  switch (cue) {
    case 'onePerson': return all.slice(1).map(ring);
    case 'closer': case 'back': return [{ kind: 'resize', ...area, larger: cue === 'closer' }];
    case 'showFeet': return [{ kind: 'resize', x, y: y + h * 3.4, w: h * 3, h: h * 8.6, larger: false }];
    case 'center': {
      const gap = WIDE / 2 - area.x, side = Math.sign(gap), start = area.x + side * (many ? area.w / 2 + 0.02 : h * 0.5);
      return Math.abs(gap) < 0.02 ? [] : [arrow(start, area.y, start + side * Math.max(0.07, Math.abs(gap)), area.y)];
    }
    case 'raise': case 'lower': return [{ kind: 'phone', up: cue === 'raise' }];
    case 'everyoneIn': return all.flatMap(it => left(it) < 0.01 ? [arrow(right(it) * WIDE + 0.02, it.y, right(it) * WIDE + 0.11, it.y)] : right(it) > 0.99 ? [arrow(left(it) * WIDE - 0.02, it.y, left(it) * WIDE - 0.11, it.y)] : []);
    case 'closeGap': {
      const row = [...all].sort((a, b) => a.x - b.x);
      const [a, b] = row.slice(1).map((it, index) => [row[index], it]).sort((p, q) => left(q[1]) - right(q[0]) - left(p[1]) + right(p[0]))[0];
      const from = right(a) * WIDE + 0.015, to = left(b) * WIDE - 0.015, middle = (from + to) / 2;
      return [arrow(from, a.y, middle - 0.01, a.y), arrow(to, b.y, middle + 0.01, b.y)];
    }
    case 'sameDistance': return [ring(all.at(-1))];
    case 'everyoneLooks': return all.filter(it => Math.abs(it.yaw) > spec.turn[1] || Math.abs(it.pitch) > 28).map(ring);
    case 'openEyes': return many ? all.filter(closed).map(ring) : [];
    case 'smile': return all.filter(it => !smiles(it)).map(smile);
    case 'shoulders': return line(body?.leftShoulder, body?.rightShoulder);
    case 'leftArm': return line(body?.leftShoulder, body?.leftElbow, body?.leftWrist);
    case 'rightArm': return line(body?.rightShoulder, body?.rightElbow, body?.rightWrist);
    case 'handsDown': return [body?.leftWrist, body?.rightWrist].filter(it => it && Math.hypot(it.x - x, it.y - y) < h * 0.75).map(it => arrow(it.x, it.y, it.x, it.y + h * 0.5));
    case 'levelHead': return line(body?.leftEye, body?.rightEye);
    case 'chinDown': return [arrow(x, y + h * 0.62, x, y + h * 0.94)];
    case 'chinUp': return [arrow(x, y + h * 0.94, x, y + h * 0.62)];
    // The lens of a selfie is above the picture.
    case 'look': return mirror ? [arrow(x, y - h * 0.75, WIDE / 2, Math.min(0.03, y - h * 0.75 - 0.04))] : [];
    default: return [];
  }
}

// A pose of the user.

/** What the guide checks for a new pose. [faces] has the largest face first. */
export function specOf({ faces, body }) {
  const face = faces[0], count = faces.length;
  const near = (value, less, more, low, high) => [Math.max(low, value - less), Math.min(high, value + more)];
  if (count === 1) {
    const h = Math.min(0.65, Math.max(0.08, face.height)), turn = Math.abs(face.yaw), pitch = Math.min(30, Math.max(-30, face.pitch));
    return {
      height: [h * 0.8, h * 1.22], y: near(face.y, 0.09, 0.09, 0, 1), turn: [Math.max(0, turn - 12), turn + 12], pitch: [pitch - 12, pitch + 12],
      smile: (face.smile ?? 0) > 0.45, full: !!(body?.leftAnkle && body?.rightAnkle), arms: body ? armsOf(body) : null, people: 1, spacing: null, inHand: false,
      handsNearFace: !!body && [body.leftWrist, body.rightWrist].some(it => it && Math.hypot(it.x - face.x * WIDE, it.y - face.y) < face.height * 0.6),
    };
  }
  const row = [...faces].sort((a, b) => a.x - b.x), middle = faces.reduce((sum, it) => sum + it.y, 0) / count, usual = count === 2 ? 0.7 : 1.3;
  const gap = Math.max(...row.slice(1).map((it, index) => (left(it) - right(row[index])) / Math.max(it.width, row[index].width)));
  return {
    height: [face.height * 0.7, Math.min(0.7, face.height * 1.35)], y: near(middle, 0.12, 0.12, 0, 1), turn: [0, Math.max(28, Math.max(...faces.map(it => Math.abs(it.yaw))) + 12)], pitch: [-28, 28],
    smile: faces.filter(it => (it.smile ?? 0) > 0.45).length * 2 > count, full: false, arms: null, people: count, spacing: gap * 1.4 > usual ? gap * 1.4 : null, inHand: false, handsNearFace: true,
  };
}
