// Thumbnails for the gallery: every model drawn through one shared WebGL renderer on a canvas kept off screen, then
// copied into the row's own small canvas, so a page of sixty models costs one GL context. Models are drawn one at a
// time and their skins let go after, since a boss's 2048² sheets would not all fit in memory at once; the row under
// the mouse keeps its model and plays its idle live.
import { Geo, bounds } from './geo.js';
import { layer, loadClips, poseAt } from './clips.js';
import { Renderer } from './gl.js';

/**
 * One gallery row's model, as build_index.py writes it (index.json) or as the folder listing finds it.
 * @typedef {object} Entry
 * @property {string} id
 * @property {string} model   path under geo/entity, without .geo.json (remodel/rat)
 * @property {string} assets  the namespace folder, from the repository root
 * @property {string|null} skin  the texture under textures/entity, without .png
 * @property {string[]} [ambient]  loops played over the idle
 * @property {string[]} [hidden]   bones hidden at rest
 */

/**
 * @typedef {object} Loaded
 * @property {Geo} geo
 * @property {Map<string, import('./clips.js').Clip>} clips
 * @property {ImageBitmap} base
 * @property {ImageBitmap|null} glow
 * @property {Set<string>} hidden
 * @property {string[]} ambient
 * @property {{yaw: number, pitch: number, dist: number, target: number[]}} cam
 */

const SIZE = 112;
/** Bones a model shows only once broken or wounded (BossWear): never at rest. */
const WEAR = /_(stump|crack1|crack2)$/;

async function fetchJson(url) {
  const r = await fetch(url, { cache: 'no-store' });
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  return r.json();
}

/** @returns {Promise<ImageBitmap|null>} */
async function fetchBitmap(url) {
  const r = await fetch(url, { cache: 'no-store' });
  if (!r.ok) return null;
  return createImageBitmap(await r.blob(), { premultiplyAlpha: 'none', colorSpaceConversion: 'none' });
}

/** A plain grey skin for a model whose texture isn't found, so it still shows its shape. */
async function greySkin() {
  const c = new OffscreenCanvas(1, 1);
  const g = /** @type {OffscreenCanvasRenderingContext2D} */ (c.getContext('2d'));
  g.fillStyle = '#8a8496';
  g.fillRect(0, 0, 1, 1);
  return createImageBitmap(c);
}

export class Thumbs {
  constructor() {
    const canvas = document.createElement('canvas');
    Object.assign(canvas.style, { position: 'fixed', left: '-10000px', top: '0', width: `${SIZE}px`, height: `${SIZE}px` });
    document.body.append(canvas);
    this.renderer = new Renderer(canvas);
    /** @type {Promise<void>} draws run one after another: they share the renderer's textures */
    this.queue = Promise.resolve();
    /** @type {{id: string, loaded: Loaded}|null} the model whose skin the renderer holds */
    this.held = null;
  }

  /**
   * Fetches a model's files.
   * @param {Entry} e
   * @returns {Promise<Loaded>}
   */
  async load(e) {
    const geo = new Geo(await fetchJson(`${e.assets}/geo/entity/${e.model}.geo.json`));
    const clips = await fetchJson(`${e.assets}/animations/entity/${e.model}.animation.json`)
      .then(loadClips).catch(() => new Map());
    const skin = e.skin || e.model;
    const base = (await fetchBitmap(`${e.assets}/textures/entity/${skin}.png`)) || (await greySkin());
    const glow = await fetchBitmap(`${e.assets}/textures/entity/${skin}_glowmask.png`);
    const hidden = new Set([...geo.bones.map((b) => b.name).filter((n) => WEAR.test(n)), ...(e.hidden || [])]);
    const b = bounds(geo.mesh({}, hidden));
    const size = Math.max(b.hi[1] - b.lo[1], b.hi[0] - b.lo[0], b.hi[2] - b.lo[2]);
    const cam = { yaw: -35, pitch: 18, dist: size * 2.5, target: [(b.lo[0] + b.hi[0]) / 2, (b.lo[1] + b.hi[1]) / 2, (b.lo[2] + b.hi[2]) / 2] };
    return { geo, clips, base, glow, hidden, ambient: e.ambient || [], cam };
  }

  /**
   * The pose t seconds into the idle (or rest), with the model's ambient loops over it.
   * @param {Loaded} m
   * @param {number} t
   */
  pose(m, t) {
    const idle = m.clips.get('idle');
    let pose = idle ? poseAt(idle, t) : {};
    for (const name of m.ambient) {
      const a = m.clips.get(name);
      if (a) pose = layer(pose, poseAt(a, t), 1);
    }
    return pose;
  }

  /**
   * Draws m at t into the 2D canvas `into`.
   * @param {string} id
   * @param {Loaded} m
   * @param {number} t
   * @param {HTMLCanvasElement} into
   */
  drawInto(id, m, t, into) {
    if (this.held?.id !== id) {
      this.renderer.setTextures(m.base, m.glow);
      this.held = { id, loaded: m };
    }
    this.renderer.draw(this.geoMesh(m, t), m.cam, { sky: 0.9, lines: [], tris: [] });
    const g = /** @type {CanvasRenderingContext2D} */ (into.getContext('2d'));
    const dpr = window.devicePixelRatio || 1;
    if (into.width !== SIZE * dpr) { into.width = SIZE * dpr; into.height = SIZE * dpr; }
    g.clearRect(0, 0, into.width, into.height);
    g.drawImage(this.renderer.canvas, 0, 0, into.width, into.height); // same task as the draw, so the buffer is whole
  }

  /** @param {Loaded} m @param {number} t */
  geoMesh(m, t) {
    return m.geo.mesh(this.pose(m, t), m.hidden);
  }

  /**
   * Queues a still thumbnail of e into `into`; resolves with the model's clip count, or rejects if it can't load.
   * @param {Entry} e
   * @param {HTMLCanvasElement} into
   * @returns {Promise<number>}
   */
  still(e, into) {
    const job = this.queue.then(async () => {
      const m = await this.load(e);
      this.drawInto(e.id, m, 0, into);
      if (this.held?.id === e.id) this.held = null; // its skin goes with the next model's
      m.base.close();
      m.glow?.close();
      return m.clips.size;
    });
    this.queue = job.then(() => undefined, () => undefined);
    return job;
  }

  /**
   * Plays e's idle in `into` until the returned stop function is called.
   * @param {Entry} e
   * @param {HTMLCanvasElement} into
   * @returns {() => void}
   */
  live(e, into) {
    let on = true;
    const start = performance.now();
    this.queue = this.queue.then(async () => {
      if (!on) return;
      const m = await this.load(e);
      const frame = () => {
        if (!on) { m.base.close(); m.glow?.close(); if (this.held?.id === e.id) this.held = null; return; }
        this.drawInto(`${e.id}#live`, m, (performance.now() - start) / 1000, into);
        requestAnimationFrame(frame);
      };
      frame();
    }).catch(() => undefined);
    return () => { on = false; };
  }
}

export { SIZE };
