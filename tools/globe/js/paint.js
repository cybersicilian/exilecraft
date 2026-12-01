// Paints one seed's overworld onto a square canvas over the map out to the pole, in one of several map modes, as a
// hand-tinted Renaissance globe would carry it: watercolour washes on parchment, sepia relief, an inked coast with
// engraved water-lines, the graticule, and every mark sized on the ball (ink.js). The globe wraps this canvas round
// the sphere.
import { RINGS, BEYOND, LAND_R } from './rings.js';
import { POLE, areaScale } from './sphere.js';
import { FAMILIES, WATER, SEA } from './terrain.js';
import { DRAIN, halfWidth } from './drainage.js';
import { FOUNDRY_CLEAR, PREGEN } from './sites.js';
import { ihash } from './hash.js';
import { texFrame, sphereStroke, sphereDot, graticule, coastDistance } from './ink.js';

export const TEX = 2048;
export const MODES = [
  { id: 'biomes', name: 'Biomes' },
  { id: 'rings', name: 'Rings' },
  { id: 'height', name: 'Height' },
  { id: 'regions', name: 'Regions' },
  { id: 'drainage', name: 'Drainage' },
];
export const PARCH = [236, 224, 194];
export const INK = [58, 40, 26];
export const RUBRIC = [150, 46, 32];
const UMBER = [86, 60, 38];
const HIGHLIGHT = [250, 243, 222];
const SEA_SHALLOW = [176, 196, 182];
const SEA_DEEP = [118, 148, 148];
const SEA_BOUNDARY = [96, 122, 128];
const LAKE_C = [160, 186, 178];
export const CULTURE_COLOR = { starwatch: '#4f6a9a', artificer: '#a86a26', settler: '#6e5a3a', hollowed: '#8a2e2a' };
export const RIVER_INK = 'rgb(62,92,112)';
export const ROAD_INK = 'rgb(128,52,32)';

const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
/** A colour as a wash on parchment: lighter, a little greyed, warmed. */
export function wash(c, a = 0.3) {
  const m = mix(c, PARCH, a);
  const g = (m[0] + m[1] + m[2]) / 3;
  return mix(m, [g * 1.04, g, g * 0.9], 0.18);
}
const css = (c) => `rgb(${c.map(Math.round).join(',')})`;

const HYPSO = [
  [SEA, [120, 150, 92]],
  [95, [162, 170, 108]],
  [130, [184, 164, 110]],
  [170, [160, 126, 92]],
  [220, [196, 186, 170]],
  [320, [248, 244, 232]],
];
function hypso(y) {
  for (let i = 1; i < HYPSO.length; i++) {
    if (y <= HYPSO[i][0]) return mix(HYPSO[i - 1][1], HYPSO[i][1], (y - HYPSO[i - 1][0]) / (HYPSO[i][0] - HYPSO[i - 1][0]));
  }
  return HYPSO[HYPSO.length - 1][1];
}

/** A soft per-region colour. */
function regionColor(id) {
  const h = ihash(77, id, 3, 1) * 360;
  const s = 0.3 + 0.2 * ihash(77, id, 4, 2);
  const l = 0.55 + 0.12 * ihash(77, id, 5, 3);
  const f = (n) => {
    const k = (n + h / 30) % 12;
    return 255 * (l - s * Math.min(l, 1 - l) * Math.max(-1, Math.min(k - 3, 9 - k, 1)));
  };
  return [f(0), f(8), f(4)];
}

/** The per-cell colour for a mode (before light), already washed onto parchment. */
function cellColors(world, mode) {
  const { N, top, ring, fam, water, ocean, beach, drain, sites, rings, cell } = world;
  const n = N * N;
  const col = new Uint8ClampedArray(n * 3);
  for (let k = 0; k < n; k++) {
    let c;
    const wet = water[k] === 1;
    const lake = drain.kind[k] === 2;
    const seaC = () => (ocean[k] === 'boundary' ? SEA_BOUNDARY : mix(SEA_SHALLOW, SEA_DEEP, Math.min(1, Math.max(0, (SEA - top[k] - 4) / 40))));
    if (mode === 'rings') {
      const rk = ring[k];
      c = rk >= BEYOND || cell[k] < 0 ? SEA_BOUNDARY : wash(RINGS[rk].color.map((v) => v * rings.shade(cell[k])), 0.3);
      if (wet || lake) c = mix(c, SEA_DEEP, 0.55);
    } else if (mode === 'height') {
      c = wet ? seaC() : lake ? LAKE_C : wash(hypso(top[k]), 0.25);
    } else if (mode === 'regions') {
      const r = sites.regionOf[k];
      c = r >= 0 ? wash(regionColor(r), 0.3) : SEA_BOUNDARY;
      if (wet || lake) c = mix(c, SEA_DEEP, 0.6);
    } else if (mode === 'drainage') {
      const kd = drain.kind[k];
      if (wet) c = [92, 112, 128];
      else if (kd === 2) c = drain.sealedBasin[k] ? [200, 128, 64] : [76, 132, 196];
      else if (kd === 3) c = mix([110, 160, 214], [36, 86, 190], Math.min(1, Math.log(Math.max(1, drain.acc[k] / 160)) / Math.log(500)));
      else if (kd === 4) c = [178, 74, 160];
      else {
        const g = 150 + Math.min(80, (top[k] - SEA) * 0.45);
        c = [g * 1.02, g, g * 0.9];
      }
    } else if (wet) c = seaC();
    else if (lake) c = drain.sealedBasin[k] ? mix(LAKE_C, UMBER, 0.2) : LAKE_C;
    else if (beach[k]) c = wash(WATER.beach.color, 0.35);
    else c = wash(FAMILIES[fam[k]].color);
    col[k * 3] = c[0];
    col[k * 3 + 1] = c[1];
    col[k * 3 + 2] = c[2];
  }
  return col;
}

/** Relief per cell, light from the north-west, slopes measured on the ball (along the rim the map's cell is shorter). */
function hillshade(world, exaggeration) {
  const { N, STEP, top, water, drain, frame } = world;
  const sh = new Float32Array(N * N);
  const y = (k) => Math.max(top[k], SEA);
  for (let j = 0; j < N; j++) {
    for (let i = 0; i < N; i++) {
      const k = j * N + i;
      if (water[k] || drain.kind[k] === 2) {
        sh[k] = 1;
        continue;
      }
      const dx = (y(j * N + Math.min(N - 1, i + 1)) - y(j * N + Math.max(0, i - 1))) / (2 * STEP);
      const dz = (y(Math.min(N - 1, j + 1) * N + i) - y(Math.max(0, j - 1) * N + i)) / (2 * STEP);
      const ux = frame.ux[k];
      const uz = frame.uz[k];
      const kk = Math.max(0.05, frame.k[k]);
      const gr = dx * ux + dz * uz;
      const gt = (dz * ux - dx * uz) / kk;
      const gx = gr * ux - gt * uz;
      const gz = gr * uz + gt * ux;
      sh[k] = Math.max(0.5, Math.min(1.35, 1 - (gx + gz) * 0.75 * exaggeration));
    }
  }
  return sh;
}

/** The base map: nearest-cell wash, bilinear relief in sepia, the inked coast, water-lines, borders where asked. */
function paintBase(ctx, world, mode, opts) {
  const { N, ring, sites, water, drain } = world;
  const col = cellColors(world, mode);
  const sh = hillshade(world, opts.shade ?? 1);
  const coast = coastDistance(world, 520);
  const wetA = new Uint8Array(N * N);
  for (let k = 0; k < N * N; k++) wetA[k] = water[k] === 1 || drain.kind[k] === 2 ? 1 : 0;
  const region = sites.regionOf;
  const img = ctx.createImageData(TEX, TEX);
  const d = img.data;
  const f = N / TEX;
  const half = TEX / 2;
  const [pr, pg, pb] = PARCH;
  for (let py = 0; py < TEX; py++) {
    const gy = (py + 0.5) * f - 0.5;
    const j0 = Math.max(0, Math.min(N - 1, Math.floor(gy)));
    const j1 = Math.min(N - 1, j0 + 1);
    const ty = Math.max(0, Math.min(1, gy - j0));
    const jn = Math.max(0, Math.min(N - 1, Math.round(gy)));
    const dy = py + 0.5 - half;
    for (let px = 0; px < TEX; px++) {
      const o = (py * TEX + px) * 4;
      d[o + 3] = 255;
      const dx = px + 0.5 - half;
      if (dx * dx + dy * dy > half * half) {
        d[o] = pr;
        d[o + 1] = pg;
        d[o + 2] = pb;
        continue;
      }
      const gx = (px + 0.5) * f - 0.5;
      const i0 = Math.max(0, Math.min(N - 1, Math.floor(gx)));
      const i1 = Math.min(N - 1, i0 + 1);
      const tx = Math.max(0, Math.min(1, gx - i0));
      const ir = Math.max(0, Math.min(N - 1, Math.round(gx)));
      const k = jn * N + ir;
      const a00 = j0 * N + i0;
      const a01 = j0 * N + i1;
      const a10 = j1 * N + i0;
      const a11 = j1 * N + i1;
      let r = col[k * 3];
      let g = col[k * 3 + 1];
      let b = col[k * 3 + 2];
      let t = 0; // how far toward the tint colour
      let tr = 0;
      let tg = 0;
      let tb = 0;
      if (wetA[k]) {
        const dc = (coast[a00] * (1 - tx) + coast[a01] * tx) * (1 - ty) + (coast[a10] * (1 - tx) + coast[a11] * tx) * ty;
        if (dc > 18 && dc < 500 && (dc / 70) % 1 < 0.14) {
          t = 0.22 * (1 - dc / 500); // engraved lines following the shore, fading out to sea
          [tr, tg, tb] = INK;
        }
      } else {
        const s = (sh[a00] * (1 - tx) + sh[a01] * tx) * (1 - ty) + (sh[a10] * (1 - tx) + sh[a11] * tx) * ty;
        if (s < 1) {
          t = (1 - s) * 0.95;
          [tr, tg, tb] = UMBER;
        } else {
          t = (s - 1) * 0.7;
          [tr, tg, tb] = HIGHLIGHT;
        }
      }
      r += (tr - r) * t;
      g += (tg - g) * t;
      b += (tb - b) * t;
      const kr = jn * N + Math.min(N - 1, ir + 1);
      const kd = Math.min(N - 1, jn + 1) * N + ir;
      let e = 0;
      let ec = INK;
      if (wetA[k] !== wetA[kr] || wetA[k] !== wetA[kd]) e = 0.78; // the coast in ink
      else if (opts.ringBorders && mode !== 'regions' && (ring[kr] !== ring[k] || ring[kd] !== ring[k])) {
        e = 0.55;
        ec = RUBRIC;
      } else if (mode === 'regions' && (region[kr] !== region[k] || region[kd] !== region[k])) e = 0.45;
      if (e) {
        r += (ec[0] - r) * e;
        g += (ec[1] - g) * e;
        b += (ec[2] - b) * e;
      }
      d[o] = r;
      d[o + 1] = g;
      d[o + 2] = b;
    }
  }
  ctx.putImageData(img, 0, 0);
}

/** Streams as inked strokes from each cell to the one it drains into, sized on the ball; buried runs dotted. */
function paintWater(ctx, T, world, mode, buried) {
  const { N, STEP, drain } = world;
  const { kind, parent, acc } = drain;
  const pos = (k) => [-POLE + ((k % N) + 0.5) * STEP, -POLE + (((k / N) | 0) + 0.5) * STEP];
  const passes = [
    { kd: 3, color: mode === 'drainage' ? 'rgba(36,86,190,0.95)' : RIVER_INK },
    ...(buried ? [{ kd: 4, color: 'rgba(150,60,140,0.75)' }] : []),
  ];
  for (const pass of passes) {
    ctx.fillStyle = pass.color;
    const buckets = new Map();
    for (let k = 0; k < N * N; k++) {
      if (kind[k] !== pass.kd || parent[k] < 0) continue;
      const w = Math.round((3 + 9 * (halfWidth(acc[k]) / DRAIN.maxHalf)) * 2) / 2; // half-width in blocks of ball
      if (!buckets.has(w)) buckets.set(w, []);
      buckets.get(w).push(k);
    }
    for (const [w, list] of buckets) {
      ctx.beginPath();
      for (const k of list) {
        const [x0, z0] = pos(k);
        const [x1, z1] = pos(parent[k]);
        if (pass.kd === 4) sphereDot(ctx, T, x0, z0, w * 0.7);
        else sphereStroke(ctx, T, [x0, z0, x1, z1], w);
      }
      ctx.fill();
    }
  }
}

/** Via Romana as the itinerary maps drew roads: a fine red-brown line, sized on the ball. */
function paintRoads(ctx, T, roads) {
  ctx.fillStyle = ROAD_INK;
  ctx.beginPath();
  for (const r of roads) sphereStroke(ctx, T, r.pts, 7);
  ctx.fill();
}

export const SETTLEMENT_R = { hub: 52, hamlet: 36, steading: 22 }; // blocks of ball

function glyph(ctx, T, x, z, w, fill, ring) {
  ctx.beginPath();
  sphereDot(ctx, T, x, z, w);
  ctx.fillStyle = fill;
  ctx.fill();
  if (ring) {
    ctx.lineWidth = 1.1;
    ctx.strokeStyle = css(INK);
    ctx.stroke();
  }
}

function paintSites(ctx, T, world, layers) {
  const S = world.sites;
  if (layers.wayside) {
    ctx.fillStyle = 'rgba(58,40,26,0.55)';
    ctx.beginPath();
    for (const w of S.wayside) sphereDot(ctx, T, w.x, w.z, 9);
    ctx.fill();
  }
  if (layers.settlements) {
    for (const p of S.settlements) {
      const r = SETTLEMENT_R[p.size];
      glyph(ctx, T, p.x, p.z, r, p.size === 'hub' ? css(RUBRIC) : p.size === 'hamlet' ? css(PARCH) : css(INK), p.size !== 'steading');
      if (p.size === 'hamlet') glyph(ctx, T, p.x, p.z, r * 0.36, css(INK), false);
    }
  }
  if (layers.landmarks) {
    for (const l of S.landmarks) glyph(ctx, T, l.x, l.z, 40, CULTURE_COLOR[l.culture], true);
    for (const z of S.ziggurats) glyph(ctx, T, z.x, z.z, 62, '#9a4f86', true);
  }
  // The Foundry, its cleared ground and the pregenerated circle.
  const c = T.px(0);
  ctx.save();
  ctx.setLineDash([6, 5]);
  ctx.lineWidth = 1.2;
  ctx.strokeStyle = 'rgba(58,40,26,0.6)';
  ctx.beginPath();
  ctx.arc(c, c, PREGEN * T.s, 0, Math.PI * 2);
  ctx.stroke();
  ctx.strokeStyle = 'rgba(150,46,32,0.8)';
  ctx.beginPath();
  ctx.arc(c, c, FOUNDRY_CLEAR * T.s, 0, Math.PI * 2);
  ctx.stroke();
  ctx.restore();
  glyph(ctx, T, 0, 0, 70, css(RUBRIC), true);
  // The land's circle: past it, the Boundary Seas to the pole.
  ctx.lineWidth = 1.2;
  ctx.strokeStyle = 'rgba(58,40,26,0.5)';
  ctx.beginPath();
  ctx.arc(c, c, LAND_R * T.s, 0, Math.PI * 2);
  ctx.stroke();
}

/** The disc's own edge, the south pole, inked double like a planisphere's limb. */
function paintLimb(ctx) {
  const c = TEX / 2;
  ctx.strokeStyle = css(INK);
  for (const [r, w] of [
    [c - 1.5, 2],
    [c - 7, 0.8],
  ]) {
    ctx.lineWidth = w;
    ctx.beginPath();
    ctx.arc(c, c, r, 0, Math.PI * 2);
    ctx.stroke();
  }
}

/** Paints the whole map onto `canvas` (TEX x TEX). */
export function paintWorld(canvas, world, mode, layers) {
  canvas.width = TEX;
  canvas.height = TEX;
  const ctx = canvas.getContext('2d');
  const T = texFrame(TEX);
  paintBase(ctx, world, mode, { ringBorders: layers.ringBorders, shade: 1 });
  if (layers.graticule !== false) graticule(ctx, T, css(INK));
  if (layers.water && mode !== 'drainage') paintWater(ctx, T, world, mode, layers.buried);
  if (mode === 'drainage') paintWater(ctx, T, world, mode, true);
  if (layers.roads) paintRoads(ctx, T, world.sites.roads);
  paintSites(ctx, T, world, layers);
  paintLimb(ctx);
  return canvas;
}

/** Stretch along the rim the map draws at r (for readouts). */
export const stretchAt = (r) => 1 / Math.max(1e-3, areaScale(r));
