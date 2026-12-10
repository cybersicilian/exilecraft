// The world forming, as a diffusion model draws an image: the finished export is the clean picture, and the reveal
// runs from pure noise toward it, coarse structure first and detail last, in the order the generator itself works.
//   1. The noise router: continents, erosion and height (the hypsometric map, its relief rising on the globe).
//   2. The biome source: climate picks each column's biome, ring by ring (washes settle over the relief).
//   3. Rivers: the drainage plan's streams and lakes run in from the sea along its parent links (#1627); an export
//      without the plan shows the River biome along the router's valleys, by height from the sea up.
//   4. Regions: claimed, grown and named.
//   5. Places: structure sets placed by their spacing, settlements founded (version 2 exports).
// Each stage denoises a pyramid of its picture: the level drawn falls from 8 pixels across to the full texture while
// the noise's weight falls to nothing. It is a presentation of the export, not a recording of the game generating.
import { texFrame, graticule } from './ink.js';
import { baseImage, paintPlaces, paintFrame, css, INK, RIVER, wash } from './realpaint.js';
import { inland } from './real.js';

export const STAGES = [
  { id: 'router', name: 'Noise router', what: 'continents, erosion and height', until: 0.34 },
  { id: 'biomes', name: 'Biome source', what: 'climate picks each column’s biome, ring by ring', until: 0.62 },
  { id: 'rivers', name: 'Rivers', what: 'streams and lakes, from the sea inland', until: 0.76 },
  { id: 'regions', name: 'Regions', what: 'claimed, grown and named', until: 0.88 },
  { id: 'places', name: 'Places', what: 'structure sets by their spacing; settlements founded', until: 1 },
];
const SIZE = 1024;
const LEVELS = 8; // 1024 down to 8 pixels across
const BANDS = 8; // rivers appear in this many bands, nearest the sea first

const canvas = (w = SIZE) => {
  const c = document.createElement('canvas');
  c.width = w;
  c.height = w;
  return c;
};
const ease = (u) => u * u * (3 - 2 * u);
const clamp01 = (v) => Math.max(0, Math.min(1, v));

/** A picture and its halvings, each drawn back up with smoothing for the blur of a coarse step. */
function pyramid(img) {
  const levels = [canvas()];
  levels[0].getContext('2d').putImageData(img, 0, 0);
  for (let l = 1; l < LEVELS; l++) {
    const w = SIZE >> l;
    const c = canvas(w);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(levels[l - 1], 0, 0, w, w);
    levels.push(c);
  }
  return levels;
}

/** Fixed per-pixel noise on parchment, the ε every frame shares (as a deterministic sampler's would). */
function noiseCanvas(seed) {
  const c = canvas();
  const img = new ImageData(SIZE, SIZE);
  let s = seed >>> 0 || 1;
  const rnd = () => {
    s ^= s << 13;
    s ^= s >>> 17;
    s ^= s << 5;
    return (s >>> 0) / 4294967296;
  };
  for (let o = 0; o < img.data.length; o += 4) {
    const v = (rnd() + rnd() + rnd()) / 3;
    const tint = rnd() * 0.18 - 0.09;
    img.data[o] = 255 * clamp01(v + tint);
    img.data[o + 1] = 255 * clamp01(v);
    img.data[o + 2] = 255 * clamp01(v - tint);
    img.data[o + 3] = 255;
  }
  c.getContext('2d').putImageData(img, 0, 0);
  return c;
}

/**
 * Inland water split into bands, each a transparent overlay, so rivers run in from the sea: by the drainage cells the
 * water runs to reach the sea where the export has the plan (`world.reach`), else by height.
 */
function riverBands(world) {
  const { N, water, top, reach } = world;
  const key = reach || top;
  const ys = [];
  for (let k = 0; k < N * N; k++) if (inland(water[k])) ys.push(key[k]);
  ys.sort((a, b) => a - b);
  const cut = Array.from({ length: BANDS }, (_, b) => ys[Math.floor(((b + 1) / BANDS) * (ys.length - 1))] ?? 0);
  const imgs = Array.from({ length: BANDS }, () => new ImageData(SIZE, SIZE));
  const ink = wash(RIVER, 0.15);
  const f = N / SIZE;
  for (let py = 0; py < SIZE; py++) {
    const j = Math.min(N - 1, Math.floor((py + 0.5) * f));
    for (let px = 0; px < SIZE; px++) {
      const k = j * N + Math.min(N - 1, Math.floor((px + 0.5) * f));
      if (!inland(water[k])) continue;
      let b = 0;
      while (b < BANDS - 1 && key[k] > cut[b]) b++;
      const d = imgs[b].data;
      const o = (py * SIZE + px) * 4;
      d[o] = ink[0];
      d[o + 1] = ink[1];
      d[o + 2] = ink[2];
      d[o + 3] = 235;
    }
  }
  return imgs.map((img) => {
    const c = canvas();
    c.getContext('2d').putImageData(img, 0, 0);
    return c;
  });
}

/** Region borders alone, as a transparent overlay. */
function borderCanvas(world) {
  const { N, region } = world;
  const img = new ImageData(SIZE, SIZE);
  const f = N / SIZE;
  for (let py = 0; py < SIZE; py++) {
    const j = Math.min(N - 1, Math.floor((py + 0.5) * f));
    for (let px = 0; px < SIZE; px++) {
      const i = Math.min(N - 1, Math.floor((px + 0.5) * f));
      const k = j * N + i;
      const kr = j * N + Math.min(N - 1, i + 1);
      const kd = Math.min(N - 1, j + 1) * N + i;
      if (region[k] === region[kr] && region[k] === region[kd]) continue;
      const o = (py * SIZE + px) * 4;
      img.data.set([INK[0], INK[1], INK[2], 120], o);
    }
  }
  const c = canvas();
  c.getContext('2d').putImageData(img, 0, 0);
  return c;
}

/**
 * Prepares the reveal for a world and returns its painter: draw(target, t) paints the frame at t in [0, 1] onto the
 * target canvas (SIZE x SIZE) and returns the stage under way; formed(spec, t) says whether a label has formed.
 */
export async function makeReveal(world, layers, progress = () => {}) {
  const tick = () => new Promise((r) => setTimeout(r, 0));
  progress('Preparing the reveal: the height map');
  await tick();
  const height = pyramid(baseImage(world, 'height', { size: SIZE, dry: true, borders: null }));
  progress('Preparing the reveal: the biome map');
  await tick();
  const biomes = pyramid(baseImage(world, 'biomes', { size: SIZE, dry: true, borders: null }));
  progress('Preparing the reveal: rivers and borders');
  await tick();
  const rivers = riverBands(world);
  const borders = borderCanvas(world);
  let h = 2166136261;
  for (const ch of world.meta.seed) h = Math.imul(h ^ ch.charCodeAt(0), 16777619);
  const noise = noiseCanvas(h);
  const T = texFrame(SIZE);
  const hasPlaces = world.places.sites.length + world.places.towns.length > 0;

  /** Draws a pyramid at a fractional level (0 sharp, LEVELS - 1 coarsest), blending the two levels around it. */
  function level(ctx, pyr, lv, alpha) {
    const a = Math.max(0, Math.min(LEVELS - 1, Math.floor(lv)));
    const b = Math.min(LEVELS - 1, a + 1);
    ctx.globalAlpha = alpha;
    ctx.drawImage(pyr[a], 0, 0, SIZE, SIZE);
    if (b !== a && lv > a) {
      ctx.globalAlpha = alpha * (lv - a);
      ctx.drawImage(pyr[b], 0, 0, SIZE, SIZE);
    }
    ctx.globalAlpha = 1;
  }

  function draw(target, t) {
    const ctx = target.getContext('2d');
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    const stage = STAGES.findIndex((s) => t <= s.until);
    const from = stage > 0 ? STAGES[stage - 1].until : 0;
    const u = clamp01((t - from) / (STAGES[stage].until - from));
    if (stage === 0) {
      // From pure noise to the height map, coarse to fine.
      const a = ease(u);
      level(ctx, height, (LEVELS - 1) * (1 - a), 1);
      ctx.globalAlpha = Math.pow(1 - a, 0.7);
      ctx.drawImage(noise, 0, 0);
      ctx.globalAlpha = 1;
    } else {
      level(ctx, height, 0, 1);
      const a = stage === 1 ? ease(u) : 1;
      level(ctx, biomes, (LEVELS - 2) * (1 - a), Math.min(1, a * 1.4));
      if (stage === 1 && a < 1) {
        ctx.globalAlpha = 0.28 * (1 - a);
        ctx.drawImage(noise, 0, 0);
        ctx.globalAlpha = 1;
      }
    }
    if (stage >= 2) {
      const shown = stage === 2 ? u * BANDS : BANDS;
      for (let b = 0; b < BANDS && b < shown; b++) {
        ctx.globalAlpha = Math.min(1, shown - b);
        ctx.drawImage(rivers[b], 0, 0);
      }
      ctx.globalAlpha = 1;
    }
    if (stage >= 3) {
      ctx.globalAlpha = stage === 3 ? ease(u) : 1;
      ctx.drawImage(borders, 0, 0);
      ctx.globalAlpha = 1;
    }
    ctx.globalAlpha = stage === 0 ? 0.25 + 0.75 * u : 1;
    graticule(ctx, T, css(INK));
    ctx.globalAlpha = 1;
    if (stage >= 4 && hasPlaces) paintPlaces(ctx, T, world, layers, stage === 4 ? ease(u) * 10100 : Infinity);
    paintFrame(ctx, T, world);
    return stage;
  }

  /** Whether a label has formed by t: region names from stage 4 (by their rank), places from stage 5, outward. */
  function formed(spec, t) {
    if (!spec.at) return true;
    const regions = STAGES[2].until;
    const places = STAGES[3].until;
    if (spec.at === 'region') return t > regions + (places - regions) * (spec.rank ?? 0);
    return t > places + (1 - places) * Math.min(1, Math.hypot(spec.disc[0], spec.disc[1]) / 10100);
  }

  return { draw, formed, size: SIZE, hasPlaces };
}

/** A stage's caption: "II · Biome source — climate picks …". */
export const stageText = (i) => `${['I', 'II', 'III', 'IV', 'V'][i]} · ${STAGES[i].name} — ${STAGES[i].what}`;
