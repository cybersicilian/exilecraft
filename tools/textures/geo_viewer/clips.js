// GeckoLib animation clips: keyframes sampled as GeckoLib samples them, and two controllers layered as in game.
//
// A keyframe's easing shapes the stretch that ends on it (GeckoLib's EasingType names); "pre"/"post" values make a
// jump; a molang string counts as 0. Controllers are layered per bone and per channel: a later controller's clip
// wins every channel it keys, and the channels it leaves alone keep the earlier one's (the base loop's). A triggered
// clip first blends from the pose it finds to its own first frame over the controller's transition ticks, and only
// then starts, which is how GeckoLib's AnimationController runs a trigger.

/** @typedef {{t: number, pre: number[], post: number[], easing: string}} Key */
/** @typedef {{keys: Key[]}} Track */
/** @typedef {{rotation?: Track, position?: Track, scale?: Track}} BoneTracks */
/** @typedef {{name: string, length: number, loop: boolean|'hold', bones: Record<string, BoneTracks>}} Clip */
/** @typedef {import('./geo.js').Pose} Pose */

const CHANNELS = /** @type {const} */ (['rotation', 'position', 'scale']);

function vec(v) {
  const arr = Array.isArray(v) ? v : [v, v, v];
  return arr.map((c) => (typeof c === 'number' ? c : Number.parseFloat(c) || 0));
}

/** @returns {Track|undefined} */
function track(raw) {
  if (raw === undefined || raw === null) return undefined;
  if (Array.isArray(raw) || typeof raw !== 'object') return { keys: [{ t: 0, pre: vec(raw), post: vec(raw), easing: 'linear' }] };
  if ('vector' in raw) return { keys: [{ t: 0, pre: vec(raw.vector), post: vec(raw.vector), easing: 'linear' }] };
  const keys = Object.entries(raw).map(([t, v]) => {
    if (Array.isArray(v) || typeof v !== 'object') return { t: Number(t), pre: vec(v), post: vec(v), easing: 'linear' };
    const mid = v.vector ?? v.post ?? v.pre ?? [0, 0, 0];
    const pre = v.pre?.vector ?? v.pre ?? mid, post = v.post?.vector ?? v.post ?? mid;
    return { t: Number(t), pre: vec(pre), post: vec(post), easing: v.easing || 'linear' };
  });
  keys.sort((a, b) => a.t - b.t);
  return { keys };
}

/**
 * Every clip of an animation file, by short name ("animation.slag_regent.maul_slam" is "maul_slam").
 * @returns {Map<string, Clip>}
 */
export function loadClips(file) {
  const out = new Map();
  for (const [full, raw] of Object.entries(file.animations || {})) {
    const name = full.split('.').pop();
    const bones = {};
    for (const [bone, ch] of Object.entries(raw.bones || {})) {
      bones[bone] = {};
      for (const c of CHANNELS) {
        const tr = track(ch[c]);
        if (tr) bones[bone][c] = tr;
      }
    }
    const loop = raw.loop === 'hold_on_last_frame' ? 'hold' : raw.loop === true || raw.loop === 'loop';
    out.set(name, { name, length: Number(raw.animation_length) || longest(bones), loop, bones });
  }
  return out;
}

function longest(bones) {
  let t = 0;
  for (const b of Object.values(bones)) for (const tr of Object.values(b)) t = Math.max(t, tr.keys.at(-1).t);
  return t;
}

const C1 = 1.70158, C3 = C1 + 1;
const IN = {
  sine: (x) => 1 - Math.cos((x * Math.PI) / 2),
  quad: (x) => x * x,
  cubic: (x) => x ** 3,
  quart: (x) => x ** 4,
  quint: (x) => x ** 5,
  expo: (x) => (x === 0 ? 0 : 2 ** (10 * x - 10)),
  circ: (x) => 1 - Math.sqrt(1 - x * x),
  back: (x) => C3 * x ** 3 - C1 * x * x,
  elastic: (x) => (x === 0 || x === 1 ? x : -(2 ** (10 * x - 10)) * Math.sin((x * 10 - 10.75) * ((2 * Math.PI) / 3))),
  bounce: (x) => 1 - bounceOut(1 - x),
};

function bounceOut(x) {
  const n = 7.5625, d = 2.75;
  if (x < 1 / d) return n * x * x;
  if (x < 2 / d) return n * (x -= 1.5 / d) * x + 0.75;
  if (x < 2.5 / d) return n * (x -= 2.25 / d) * x + 0.9375;
  return n * (x -= 2.625 / d) * x + 0.984375;
}

/** GeckoLib's easing by name: linear, step, easeIn<Kind>, easeOut<Kind>, easeInOut<Kind>. */
function ease(name, x) {
  if (name === 'step') return x >= 1 ? 1 : 0;
  const m = /^ease(InOut|In|Out)(\w+)$/.exec(name || '');
  const f = m && IN[m[2].toLowerCase()];
  if (!f) return x;
  if (m[1] === 'In') return f(x);
  if (m[1] === 'Out') return 1 - f(1 - x);
  return x < 0.5 ? f(2 * x) / 2 : 1 - f(2 - 2 * x) / 2;
}

/** @param {Track} tr */
function sample(tr, t) {
  const k = tr.keys;
  if (t <= k[0].t) return k[0].pre;
  for (let i = 1; i < k.length; i++) {
    if (t <= k[i].t) {
      const span = k[i].t - k[i - 1].t;
      const a = span <= 0 ? 1 : ease(k[i].easing, (t - k[i - 1].t) / span);
      const from = k[i - 1].post, to = k[i].pre;
      return [0, 1, 2].map((j) => from[j] + (to[j] - from[j]) * a);
    }
  }
  return k.at(-1).post;
}

/**
 * A clip's offsets at time t (seconds into the clip): a loop wraps, a held clip stops on its last frame.
 * @param {Clip} clip
 * @returns {Pose}
 */
export function poseAt(clip, t) {
  const at = clip.loop === true ? ((t % clip.length) + clip.length) % clip.length : Math.min(Math.max(t, 0), clip.length);
  const pose = {};
  for (const [bone, tracks] of Object.entries(clip.bones)) {
    pose[bone] = {};
    for (const c of CHANNELS) if (tracks[c]) pose[bone][c] = sample(tracks[c], at);
  }
  return pose;
}

const REST = { rotation: [0, 0, 0], position: [0, 0, 0], scale: [1, 1, 1] };

/**
 * The action layered over the base, per bone and channel. While a trigger's transition runs (blend < 1), each channel
 * the action keys goes from where the base has it to the action's first frame.
 * @param {Pose} base
 * @param {Pose|null} action
 * @param {number} blend 0 at the trigger, 1 once the transition is done
 * @returns {Pose}
 */
export function layer(base, action, blend) {
  if (!action) return base;
  const out = {};
  for (const [bone, p] of Object.entries(base)) out[bone] = { ...p };
  for (const [bone, p] of Object.entries(action)) {
    const o = (out[bone] ||= {});
    for (const c of CHANNELS) {
      if (!p[c]) continue;
      const from = o[c] || REST[c];
      o[c] = blend >= 1 ? p[c] : [0, 1, 2].map((j) => from[j] + (p[c][j] - from[j]) * blend);
    }
  }
  return out;
}
