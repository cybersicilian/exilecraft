// A clip's own effects in the viewer: the particle and sound keyframes tools/textures/anim_fx.py bakes into the
// animation file, played the way the mod's BossFxClient plays them. A particle keyframe spawns its count at its bone
// (plus its offset) as the clip poses that bone at the keyframe's time; each particle then flies, falls and fades
// roughly as its vanilla type does, or a boss's own particle as its set says (boss_particles/<boss>.json, coloured as its
// first sprite). The run is seeded per keyframe, so scrubbing back and forth shows the same burst.

const TICK = 0.05;
const BLOCK = 16; // model pixels a block

/** @typedef {{t: number, effect: string, bone: string, at: number[], dir: number[], count: number, spread: number,
 *             speed: number, up: number, ring: number, ground: boolean}} Burst  one particle keyframe, t in clip seconds */
/** @typedef {{pos: number[], dir: number[]|null}} Origin  where a burst leaves and which way it is thrown, posed */
/** @typedef {{t: number, sound: string, volume: number, pitch: number}} Cue  one sound keyframe */
/** @typedef {{life: number[], size: number, color: number[], drag?: number, fall?: number, rise?: number,
 *             pop?: boolean, grow?: boolean, still?: boolean}} Look  ticks, pixels, blocks a tick */

/** Roughly how each vanilla particle moves and looks (net.minecraft.client.particle). */
const LOOKS = /** @type {Record<string, Look>} */ ({
  flame: { life: [12, 40], size: 2.4, color: [1.0, 0.62, 0.2], drag: 0.96 },
  small_flame: { life: [12, 40], size: 1.4, color: [1.0, 0.78, 0.35], drag: 0.96 },
  soul_fire_flame: { life: [12, 40], size: 2.4, color: [0.35, 0.85, 1.0], drag: 0.96 },
  lava: { life: [16, 60], size: 2.0, color: [1.0, 0.45, 0.1], fall: 0.03, pop: true },
  smoke: { life: [10, 32], size: 2.2, color: [0.3, 0.29, 0.32], drag: 0.96, rise: 0.004, grow: true },
  large_smoke: { life: [12, 40], size: 5.5, color: [0.24, 0.23, 0.26], drag: 0.96, rise: 0.004, grow: true },
  campfire_cosy_smoke: { life: [60, 120], size: 7, color: [0.5, 0.5, 0.52], rise: 0.01, grow: true },
  explosion: { life: [6, 10], size: 22, color: [0.9, 0.86, 0.8], still: true, grow: true },
  poof: { life: [8, 20], size: 3, color: [0.9, 0.9, 0.9], drag: 0.9 },
  cloud: { life: [8, 20], size: 4, color: [0.95, 0.95, 0.95], drag: 0.96 },
  block: { life: [4, 40], size: 1.6, color: [0.6, 0.55, 0.5], fall: 0.04, drag: 0.98 },
  falling_lava: { life: [30, 80], size: 1.2, color: [1.0, 0.45, 0.1], fall: 0.02 },
  dripping_lava: { life: [30, 80], size: 1.2, color: [1.0, 0.45, 0.1], fall: 0.02 },
  white_ash: { life: [30, 70], size: 1.0, color: [0.86, 0.84, 0.8], fall: 0.003, drag: 0.98 },
  ash: { life: [30, 70], size: 1.0, color: [0.3, 0.3, 0.3], fall: 0.003, drag: 0.98 },
  crit: { life: [10, 20], size: 1.6, color: [0.9, 0.85, 0.6], drag: 0.7, fall: 0.02 },
  electric_spark: { life: [6, 12], size: 1.2, color: [0.9, 0.95, 1.0], drag: 0.8 },
  end_rod: { life: [40, 52], size: 1.4, color: [1.0, 0.97, 0.88], drag: 0.91, fall: 0.0005 },
  white_smoke: { life: [10, 32], size: 2.2, color: [0.92, 0.92, 0.94], drag: 0.96, rise: 0.004, grow: true },
  small_gust: { life: [8, 12], size: 6, color: [0.86, 0.9, 0.95], still: true, grow: true },
  gust: { life: [10, 14], size: 12, color: [0.86, 0.9, 0.95], still: true, grow: true },
  gust_emitter_small: { life: [10, 14], size: 16, color: [0.86, 0.9, 0.95], still: true, grow: true },
  dust: { life: [8, 40], size: 1.6, color: [1.0, 0.0, 0.0], drag: 0.96 },
});
const PLAIN = { life: [10, 30], size: 2, color: [0.8, 0.8, 0.8], drag: 0.96 };
/** Block particles take their block's colour; these are the ones a boss throws. */
const BLOCKS = { magma_block: [0.62, 0.22, 0.08], basalt: [0.3, 0.3, 0.33], blackstone: [0.17, 0.15, 0.18],
  deepslate: [0.3, 0.3, 0.34], stone: [0.5, 0.5, 0.5], netherrack: [0.45, 0.16, 0.15],
  raw_copper_block: [0.6, 0.38, 0.27], raw_gold_block: [0.87, 0.66, 0.2] };

const ASSETS = '/mods/exile-frontier/src/main/resources/assets/exile_frontier';
/** Boss particle sets asked for, by boss; and each boss particle's look once its set and first sprite are read. */
const SETS = new Set();
const BESPOKE = /** @type {Map<string, Look>} */ (new Map());

/** A boss's own particle ("boss/name"), as its set says; plain until the set has loaded. */
function bespoke(name) {
  const boss = name.split('/')[0];
  if (!SETS.has(boss)) {
    SETS.add(boss);
    fetch(`${ASSETS}/boss_particles/${boss}.json`, { cache: 'no-store' }).then((r) => r.json()).then((set) => {
      for (const [part, p] of Object.entries(set.particles || {})) {
        spriteColour(`${ASSETS}/textures/particle/${boss}/${part}_0.png`).then((c) => BESPOKE.set(`${boss}/${part}`, lookOf(p, c)));
      }
    }).catch(() => {});
  }
  return BESPOKE.get(name) || PLAIN;
}

/** The viewer's look for a set's particle (sizes from blocks to pixels, its tint's first stop on the sprite). */
function lookOf(p, colour) {
  const size = p.size || [0.1, 0.1], scale = p.scale || [1], g = p.gravity || 0;
  const tint = (p.tint || ['ffffff'])[0].match(/../g).map((h) => parseInt(h, 16) / 255);
  return { life: p.life || [20, 20], size: (size[0] + size[1]) * BLOCK, color: colour.map((c, i) => c * tint[i]),
    drag: p.friction ?? 0.96, fall: Math.max(g, 0), rise: Math.max(-g, 0), grow: scale[scale.length - 1] > scale[0],
    pop: Boolean(p.pop) };
}

/** The mean colour of a sprite's drawn pixels. */
function spriteColour(url) {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => {
      const c = document.createElement('canvas');
      c.width = img.width;
      c.height = img.height;
      const g = /** @type {CanvasRenderingContext2D} */ (c.getContext('2d'));
      g.drawImage(img, 0, 0);
      const d = g.getImageData(0, 0, img.width, img.height).data;
      const sum = [0, 0, 0];
      let n = 0;
      for (let i = 0; i < d.length; i += 4) if (d[i + 3] > 0) { sum[0] += d[i]; sum[1] += d[i + 1]; sum[2] += d[i + 2]; n++; }
      resolve(n ? sum.map((s) => s / n / 255) : PLAIN.color);
    };
    img.onerror = () => resolve(PLAIN.color);
    img.src = url;
  });
}

function rng(seed) { // mulberry32
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function gauss(r) { return Math.sqrt(-2 * Math.log(r() || 1e-9)) * Math.cos(2 * Math.PI * r()); }

/** The particle type's short name and, for a block particle, its block's colour. */
function look(effect) {
  const m = effect.match(/^[a-z0-9_.-]+:([a-z0-9_./-]+)(.*)$/);
  const name = m ? m[1] : effect;
  if (name.includes('/')) return bespoke(name);
  const base = LOOKS[name] || PLAIN;
  const block = name === 'block' && (m?.[2] || '').match(/:([a-z0-9_]+)"/);
  if (block) return { ...base, color: BLOCKS[block[1]] || base.color };
  const dust = name === 'dust' && (m?.[2] || '').match(/color:\[([-0-9.]+),([-0-9.]+),([-0-9.]+)\](?:,scale:([0-9.]+))?/);
  return dust ? { ...base, color: dust.slice(1, 4).map(Number), size: base.size * Number(dust[4] || 1) } : base;
}

/** The bursts and sound cues each clip's keyframes hold, by clip name. */
function keyframes(anim, model) {
  /** @type {Map<string, {bursts: Burst[], cues: Cue[]}>} */
  const out = new Map();
  for (const [full, clip] of Object.entries(anim.animations || {})) {
    const name = full.startsWith(`animation.${model}.`) ? full.slice(model.length + 11) : full;
    const bursts = Object.entries(clip.particle_effects || {}).map(([t, p]) => {
      const v = Object.fromEntries([...(p.pre_effect_script || '').matchAll(/v\.(\w+)\s*=\s*(-?[0-9.]+)/g)]
        .map((m) => [m[1], Number(m[2])]));
      return { t: Number(t), effect: p.effect, bone: p.locator, at: [v.ox || 0, v.oy || 0, v.oz || 0],
        dir: [v.dx || 0, v.dy || 0, v.dz || 0],
        count: v.count ?? 6, spread: v.spread ?? 0.25, speed: v.speed ?? 0.02, up: v.up ?? 0, ring: v.ring ?? 0,
        ground: (v.ground ?? 0) > 0.5 };
    });
    const cues = Object.entries(clip.sound_effects || {}).map(([t, s]) => {
      const [sound, volume, pitch] = String(s.effect).split('|');
      return { t: Number(t), sound, volume: Number(volume ?? 1), pitch: Number(pitch ?? 1) };
    });
    if (bursts.length || cues.length) out.set(name, { bursts, cues });
  }
  return out;
}

/**
 * Where a bone's pivot plus at (model pixels, file axes) stands in a pose, and the way dir (file axes, in the bone's
 * frame) points then, both in the game's axes (x mirrored back); dir null when it is zero.
 * @returns {Origin|null}
 */
function originOf(geo, matrices, bone, at, dir) {
  const m = matrices.get(bone);
  const b = geo.byName.get(bone);
  if (!m || !b) return null;
  const turn = (v) => [0, 1, 2].map((i) => m.r[i * 3] * v[0] + m.r[i * 3 + 1] * v[1] + m.r[i * 3 + 2] * v[2]);
  const w = turn([b.pivot[0] + at[0], b.pivot[1] + at[1], b.pivot[2] + at[2]]);
  const d = turn(dir);
  const len = Math.hypot(...d);
  return { pos: [-(w[0] + m.t[0]), w[1] + m.t[1], w[2] + m.t[2]], dir: len > 1e-6 ? [-d[0] / len, d[1] / len, d[2] / len] : null };
}

/** The right and up of the camera's view (gl.js viewProj), for quads that face it. */
function facing(cam) {
  const y = (cam.yaw * Math.PI) / 180, p = (cam.pitch * Math.PI) / 180;
  const z = [Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p)];
  const xl = Math.hypot(z[2], z[0]) || 1;
  const x = [z[2] / xl, 0, -z[0] / xl];
  return [x, [z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]]];
}

export class Effects {
  /**
   * @param {import('./geo.js').Geo} geo
   * @param {object} anim the parsed animation file, with its keyframes
   * @param {object|null} authored boss_drafts/<model>.effects.json, for the table, if there is one
   * @param {string} model
   * @param {(clip: string, t: number) => object} poseAt the clip alone posed at t
   * @param {Map<string, number>} bpm the choreography's tempo for clips written in beats
   */
  constructor(geo, anim, authored, model, poseAt, bpm) {
    this.geo = geo;
    this.byClip = keyframes(anim, model);
    this.authored = authored;
    this.poseAt = poseAt;
    this.bpm = bpm;
    /** @type {Map<string, (Origin|null)[]>} each clip's burst origins, posed once */
    this.origins = new Map();
  }

  originsOf(clip) {
    let o = this.origins.get(clip);
    if (!o) {
      const cache = new Map();
      o = (this.byClip.get(clip)?.bursts || []).map((b) => {
        if (!cache.has(b.t)) cache.set(b.t, this.geo.matrices(this.poseAt(clip, b.t)));
        return originOf(this.geo, cache.get(b.t), b.bone, b.at, b.dir);
      });
      this.origins.set(clip, o);
    }
    return o;
  }

  /**
   * The particles alive t seconds into clip, as solid triangles facing cam; bursts from a hidden bone (a broken
   * part, or below one) throw nothing, as in game.
   * @param {string} clip @param {number} t @param {Set<string>} shown bones drawn @param {object} cam
   */
  particles(clip, t, shown, cam) {
    const k = this.byClip.get(clip);
    if (!k || t < 0) return [];
    const [right, up] = facing(cam);
    const origins = this.originsOf(clip);
    const out = [];
    k.bursts.forEach((b, i) => {
      const age = (t - b.t) / TICK;
      const at = origins[i];
      if (age < 0 || age > 120 || !at || !shown.has(b.bone)) return;
      const lk = look(b.effect);
      const r = rng(i * 7919 + Math.round(b.t * 1e4));
      for (let n = 0; n < b.count; n++) {
        const life = lk.life[0] + r() * (lk.life[1] - lk.life[0]);
        const p = this.spawn(b, at, lk, n, r);
        if (age > life) continue;
        const pos = fly(p, lk, age);
        const f = age / life;
        const size = lk.size * (lk.grow ? 0.6 + 0.8 * f : 1 - 0.5 * f * f) * (0.8 + 0.4 * p.jitter);
        const shade = 0.85 + 0.3 * p.jitter;
        quad(out, pos, right, up, size, lk.color.map((c) => Math.min(1, c * shade)), Math.min(1, 1.6 * (1 - f)));
      }
    });
    return out;
  }

  /** One particle's start, as BossFxClient.particle spawns it (in pixels and pixels a tick). */
  spawn(b, origin, lk, n, r) {
    const s = b.spread * BLOCK, v = b.speed * BLOCK, at = origin.pos, d = origin.dir;
    const pos = [at[0] + (r() * 2 - 1) * s, b.ground ? 1.6 : at[1] + (r() * 2 - 1) * s, at[2] + (r() * 2 - 1) * s];
    let vel;
    if (b.ring > 0) {
      const a = ((n + r() * 0.5) * Math.PI * 2) / b.count;
      pos[0] += Math.cos(a) * b.ring * BLOCK;
      pos[2] += Math.sin(a) * b.ring * BLOCK;
      vel = [Math.cos(a) * v, b.up * BLOCK, Math.sin(a) * v];
    } else if (d) { // a jet: thrown along dir, a little spread
      vel = [(d[0] + gauss(r) * 0.2) * v, b.up * BLOCK + (d[1] + gauss(r) * 0.2) * v, (d[2] + gauss(r) * 0.2) * v];
    } else {
      vel = [gauss(r) * v, b.up * BLOCK + gauss(r) * v, gauss(r) * v];
    }
    if (lk.pop) vel = [vel[0] * 0.8 + (r() - 0.5) * 1.6, (r() * 0.4 + 0.05) * BLOCK, vel[2] * 0.8 + (r() - 0.5) * 1.6];
    if (lk.still) vel = [0, 0, 0];
    return { pos, vel, jitter: r() };
  }

  /** The timeline's effect ticks: particles above the clip bar, sounds below it. */
  ticks(g, clip, x, offset, h) {
    const k = this.byClip.get(clip);
    if (!k) return;
    g.fillStyle = 'rgba(255, 200, 90, 0.7)';
    for (const b of k.bursts) g.fillRect(x(offset + b.t), 26, 1, 5);
    g.fillStyle = 'rgba(120, 200, 255, 0.9)';
    for (const c of k.cues) g.fillRect(x(offset + c.t) - 1, h - 22, 3, 6);
  }

  /** The clip's effects as authored (or as baked, without a draft), one row each; a row jumps to its time. */
  table(el, clip, jump) {
    const rows = this.rows(clip);
    el.innerHTML = rows.length
      ? rows.map((row, i) => `<tr data-i="${i}"><td>${row.at}</td><td>${row.what}</td><td>${row.where}</td></tr>`).join('')
      : '<tr><td colspan="3" class="dim">No effects on this clip.</td></tr>';
    el.querySelectorAll('tr[data-i]').forEach((tr) => tr.addEventListener('click', () => {
      jump(rows[Number(/** @type {HTMLElement} */ (tr).dataset.i)].t);
    }));
  }

  rows(clip) {
    const entries = this.authored?.clips?.[clip];
    const short = (id) => id.replace(/^[a-z0-9_.-]+:/, '').replace(/\{block_state:"minecraft:([a-z_]+)"\}/, ' ($1)');
    if (entries) {
      const bpm = this.bpm.get(clip);
      const unit = bpm ? 60 / bpm : 1;
      return entries.map((e) => {
        const span = Array.isArray(e.t);
        const t0 = (span ? e.t[0] : e.t) * unit;
        const at = span ? `${(e.t[0] * unit).toFixed(2)}–${(e.t[1] * unit).toFixed(2)} s` : `${t0.toFixed(2)} s`;
        const what = e.sound ? `♪ ${short(e.sound)}` : `${e.count ?? 6} × ${short(e.particle)}${e.ring ? ` ring ${e.ring}` : ''}`;
        return { t: t0, at, what: e.note ? `${what}<br><span class="dim">${e.note}</span>` : what,
          where: e.sound ? '' : e.from || e.bone || '' };
      });
    }
    const k = this.byClip.get(clip);
    if (!k) return [];
    return [...k.bursts.map((b) => ({ t: b.t, at: `${b.t.toFixed(2)} s`, what: `${b.count} × ${short(b.effect)}`, where: b.bone })),
      ...k.cues.map((c) => ({ t: c.t, at: `${c.t.toFixed(2)} s`, what: `♪ ${short(c.sound)}`, where: '' }))]
      .sort((a, b) => a.t - b.t);
  }
}

/** Where a particle is age ticks after it left, tick by tick as the game moves it. */
function fly(p, lk, age) {
  const pos = [...p.pos], vel = [...p.vel];
  const drag = lk.drag ?? 0.98;
  const ticks = Math.floor(age), frac = age - ticks;
  for (let i = 0; i <= ticks; i++) {
    const step = i === ticks ? frac : 1;
    for (let k = 0; k < 3; k++) pos[k] += vel[k] * step;
    if (step < 1) break;
    vel[1] += ((lk.rise || 0) - (lk.fall || 0)) * BLOCK;
    for (let k = 0; k < 3; k++) vel[k] *= drag;
    if (lk.fall && pos[1] < 0.5) { pos[1] = 0.5; vel[0] = vel[1] = vel[2] = 0; } // landed
  }
  return pos;
}

/** A square of side size centred on pos, facing the camera, as two triangles (x y z r g b a). */
function quad(out, pos, right, up, size, color, alpha) {
  const h = size / 2;
  const c = (sx, sy) => [pos[0] + (right[0] * sx + up[0] * sy) * h, pos[1] + (right[1] * sx + up[1] * sy) * h,
    pos[2] + (right[2] * sx + up[2] * sy) * h];
  const [a, b, d, e] = [c(-1, -1), c(1, -1), c(1, 1), c(-1, 1)];
  for (const v of [a, b, d, a, d, e]) out.push(v[0], v[1], v[2], color[0], color[1], color[2], alpha);
}
