// Paints an export's overworld onto a square canvas over the map out to the pole, as a hand-tinted Renaissance globe
// would carry it: watercolour washes on parchment (each biome's own colour from its grass, foliage and water, as the
// world-map viewer reads them), sepia relief, the inked coast with engraved water-lines, the graticule, and every mark
// sized on the ball (ink.js). The globe wraps this canvas round the sphere. The reveal (reveal.js) reuses the layers.
import { POLE } from './sphere.js';
import { ihash } from './hash.js';
import { texFrame, sphereDot, graticule, coastDistance } from './ink.js';
import { RING_STYLE, BEYOND, inland } from './real.js';

export const TEX = 2048;
export const MODES = [
  { id: 'biomes', name: 'Biomes' },
  { id: 'height', name: 'Height' },
  { id: 'regions', name: 'Regions' },
  { id: 'rings', name: 'Rings' },
];
export const PARCH = [236, 224, 194];
export const INK = [58, 40, 26];
export const RUBRIC = [150, 46, 32];
const UMBER = [86, 60, 38];
const HIGHLIGHT = [250, 243, 222];
const SEA_SHALLOW = [176, 196, 182];
const SEA_DEEP = [118, 148, 148];
const SEA_BOUNDARY = [96, 122, 128];
export const RIVER = [112, 150, 170];
export const CULTURE_COLOR = { starwatch: '#4f6a9a', artificer: '#a86a26', settler: '#6e5a3a', hollowed: '#8a2e2a' };

export const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const scale = (a, f) => [a[0] * f, a[1] * f, a[2] * f];
export const css = (c) => `rgb(${c.map(Math.round).join(',')})`;
/** A colour as a wash on parchment: lighter, a little greyed, warmed. */
export function wash(c, a = 0.3) {
  const m = mix(c, PARCH, a);
  const g = (m[0] + m[1] + m[2]) / 3;
  return mix(m, [g * 1.04, g, g * 0.9], 0.18);
}

const hex = (c) => [(c >> 16) & 255, (c >> 8) & 255, c & 255];
/** Vanilla's grass colour map, read as the triangle it is (lush, dry and cold corners), as the world-map viewer does. */
function grass(b) {
  if (b.grass != null) return hex(b.grass);
  const t = Math.min(1, Math.max(0, b.temperature));
  const d = Math.min(1, Math.max(0, b.downfall)) * t;
  let c = mix(mix([71, 205, 51], [191, 183, 85], 1 - d), [128, 180, 151], 1 - t);
  if (b.modifier === 'swamp') c = [106, 112, 57];
  if (b.modifier === 'dark_forest') c = mix(c, [40, 52, 10], 0.5);
  return c;
}
/** A biome's natural colour from its own climate and ground; `dry` paints a river's ground as the land it cuts. */
function natural(b, dry = false) {
  const g = grass(b);
  switch (dry && b.ground === 'river' ? 'open' : b.ground) {
    case 'ocean':
      return mix(hex(b.water), b.deep ? [16, 36, 70] : [30, 64, 104], 0.55);
    case 'river':
      return RIVER;
    case 'shore':
      return mix(g, [222, 208, 156], 0.7);
    case 'marsh':
      return mix(g, [79, 93, 58], 0.25);
    case 'dry':
      return mix(g, [219, 196, 140], 0.55);
    case 'snow':
      return mix(g, [238, 243, 246], 0.78);
    case 'peak':
      return b.temperature < 0.2 ? mix(g, [228, 234, 238], 0.7) : mix(g, [141, 143, 138], 0.6);
    case 'wood':
      return scale(b.foliage != null ? hex(b.foliage) : g, 0.74);
    default:
      return g;
  }
}
/** Every biome's wash, keyed by its index; `dry` with rivers as the ground they cut (for the reveal). */
export function biomePalette(biomes, dry = false) {
  return biomes.map((b) => {
    const h = ihash(91, b.id.length, b.id.charCodeAt(b.id.length - 1), b.id.charCodeAt(0));
    return wash(scale(natural(b, dry), 0.94 + 0.12 * h), 0.3);
  });
}

const HYPSO = [
  [63, [120, 150, 92]],
  [95, [162, 170, 108]],
  [130, [184, 164, 110]],
  [170, [160, 126, 92]],
  [220, [196, 186, 170]],
  [320, [248, 244, 232]],
];
function hypso(y) {
  for (let i = 1; i < HYPSO.length; i++) {
    if (y <= HYPSO[i][0]) return mix(HYPSO[i - 1][1], HYPSO[i][1], Math.max(0, (y - HYPSO[i - 1][0]) / (HYPSO[i][0] - HYPSO[i - 1][0])));
  }
  return HYPSO[HYPSO.length - 1][1];
}

/** A soft colour per region. */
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

/** The per-cell colour for a mode, washed onto parchment. `dry` paints river cells as their land. */
function cellColors(world, mode, dry) {
  const { N, top, ring, region, water, biome, meta, ex } = world;
  const pal = dry ? (world.dryPalette ||= biomePalette(world.biomes, true)) : (world.palette ||= biomePalette(world.biomes));
  const col = new Uint8ClampedArray(N * N * 3);
  const sea = world.seaLevel;
  const planned = !!ex.grid.water; // the drainage plan's streams and lakes, not only the River biome (#1627)
  for (let k = 0; k < N * N; k++) {
    let c;
    const wet = water[k] === 1;
    const seaC = () => (ring[k] === BEYOND ? SEA_BOUNDARY : mix(SEA_SHALLOW, SEA_DEEP, Math.min(1, Math.max(0, (sea - top[k] - 4) / 40))));
    if (wet && mode !== 'regions') c = seaC();
    else if (mode === 'height') c = inland(water[k]) && !dry ? wash(RIVER, 0.25) : wash(hypso(top[k]), 0.25);
    else if (mode === 'rings') {
      const r = ex.rings[ring[k]];
      c = r ? wash(RING_STYLE[r.name]?.color || [200, 200, 200], 0.3) : SEA_BOUNDARY;
      if (inland(water[k]) && !dry) c = mix(c, SEA_DEEP, 0.5);
    } else if (mode === 'regions') {
      c = region[k] === meta.VOID ? SEA_BOUNDARY : wash(regionColor(region[k]), 0.3);
      if (wet) c = mix(c, SEA_DEEP, 0.6);
    } else if (biome[k] === meta.VOID) c = SEA_BOUNDARY;
    else c = planned && !dry && inland(water[k]) ? wash(RIVER, 0.25) : pal[biome[k]];
    col[k * 3] = c[0];
    col[k * 3 + 1] = c[1];
    col[k * 3 + 2] = c[2];
  }
  return col;
}

/** Relief per cell, light from the north-west, slopes measured on the ball (along the rim a map cell is shorter). */
function hillshade(world) {
  if (world.shade) return world.shade;
  const { N, STEP, top, water, frame } = world;
  const sea = world.seaLevel;
  const sh = new Float32Array(N * N);
  const y = (k) => Math.max(top[k], sea);
  for (let j = 0; j < N; j++) {
    for (let i = 0; i < N; i++) {
      const k = j * N + i;
      if (water[k] === 1) {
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
      sh[k] = Math.max(0.5, Math.min(1.35, 1 - (gr * ux - gt * uz + gr * uz + gt * ux) * 0.75));
    }
  }
  return (world.shade = sh);
}

/**
 * The base map as pixels: nearest-cell wash, bilinear relief in sepia, the inked coast and its water-lines, region or
 * ring borders where asked. opts: {size, dry (rivers as land), borders: 'regions' | 'rings' | null}.
 */
export function baseImage(world, mode, opts) {
  const { N, ring, region, water } = world;
  const size = opts.size;
  const col = cellColors(world, mode, opts.dry);
  const sh = hillshade(world);
  const coast = (world.coast ||= coastDistance(N, world.frame, (k) => water[k] === 1, 520));
  const wetA = (k) => water[k] === 1 || (!opts.dry && inland(water[k]));
  const img = new ImageData(size, size);
  const d = img.data;
  const f = N / size;
  const half = size / 2;
  const line = size / 2048; // engraving weights were set for the full texture
  for (let py = 0; py < size; py++) {
    const gy = (py + 0.5) * f - 0.5;
    const j0 = Math.max(0, Math.min(N - 1, Math.floor(gy)));
    const j1 = Math.min(N - 1, j0 + 1);
    const ty = Math.max(0, Math.min(1, gy - j0));
    const jn = Math.max(0, Math.min(N - 1, Math.round(gy)));
    const dy = py + 0.5 - half;
    for (let px = 0; px < size; px++) {
      const o = (py * size + px) * 4;
      d[o + 3] = 255;
      const dx = px + 0.5 - half;
      if (dx * dx + dy * dy > half * half) {
        [d[o], d[o + 1], d[o + 2]] = PARCH;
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
      let t = 0;
      let tc = INK;
      if (water[k] === 1) {
        const dc = (coast[a00] * (1 - tx) + coast[a01] * tx) * (1 - ty) + (coast[a10] * (1 - tx) + coast[a11] * tx) * ty;
        if (dc > 18 && dc < 500 && (dc / 70) % 1 < 0.14 / Math.max(0.5, line)) t = 0.22 * (1 - dc / 500);
      } else {
        const s = (sh[a00] * (1 - tx) + sh[a01] * tx) * (1 - ty) + (sh[a10] * (1 - tx) + sh[a11] * tx) * ty;
        t = s < 1 ? (1 - s) * 0.95 : (s - 1) * 0.7;
        tc = s < 1 ? UMBER : HIGHLIGHT;
      }
      r += (tc[0] - r) * t;
      g += (tc[1] - g) * t;
      b += (tc[2] - b) * t;
      const kr = jn * N + Math.min(N - 1, ir + 1);
      const kd = Math.min(N - 1, jn + 1) * N + ir;
      let e = 0;
      let ec = INK;
      if (wetA(k) !== wetA(kr) || wetA(k) !== wetA(kd)) e = inland(water[k]) || inland(water[kr]) || inland(water[kd]) ? 0.4 : 0.78;
      else if (opts.borders === 'rings' && (ring[kr] !== ring[k] || ring[kd] !== ring[k])) {
        e = 0.55;
        ec = RUBRIC;
      } else if (opts.borders === 'regions' && (region[kr] !== region[k] || region[kd] !== region[k])) e = 0.45;
      d[o] = r + (ec[0] - r) * e;
      d[o + 1] = g + (ec[1] - g) * e;
      d[o + 2] = b + (ec[2] - b) * e;
    }
  }
  return img;
}

export const SETTLEMENT_R = 46; // blocks of ball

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

/** The export's places (version 2): structures as dots, landmarks and settlements as rings, founded towns in red. */
export function paintPlaces(ctx, T, world, layers, upTo = Infinity) {
  const { sites, towns } = world.places;
  if (layers.structures) {
    ctx.fillStyle = 'rgba(58,40,26,0.5)';
    ctx.beginPath();
    for (const s of sites) if (s.layer === 'structure' && s.r <= upTo) sphereDot(ctx, T, s.x, s.z, 14);
    ctx.fill();
  }
  if (layers.landmarks) for (const s of sites) if (s.layer === 'landmark' && s.r <= upTo) glyph(ctx, T, s.x, s.z, 34, CULTURE_COLOR[s.kind.id.split(':')[0]] || '#6e5a3a', true);
  if (layers.settlements) {
    for (const s of sites) if (s.layer === 'settlement' && s.r <= upTo) glyph(ctx, T, s.x, s.z, SETTLEMENT_R * 0.6, css(PARCH), true);
    for (const t of towns) if (t.r <= upTo) glyph(ctx, T, t.x, t.z, SETTLEMENT_R, css(RUBRIC), true);
  }
}

/** The Foundry, the land's circle and the disc's own edge (the south pole), inked double like a planisphere's limb. */
export function paintFrame(ctx, T, world) {
  const c = T.px(0);
  glyph(ctx, T, 0, 0, 70, css(RUBRIC), true);
  const land = world.meta.sea ? world.meta.sea.radius : world.meta.border;
  if (land && land < POLE) {
    ctx.lineWidth = 1.2;
    ctx.strokeStyle = 'rgba(58,40,26,0.5)';
    ctx.beginPath();
    ctx.arc(c, c, land * T.s, 0, Math.PI * 2);
    ctx.stroke();
  }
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

/** Paints the whole map onto `canvas` (TEX x TEX) in a mode, with the layers asked for. */
export function paintWorld(canvas, world, mode, layers, size = TEX) {
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const borders = mode === 'regions' || layers.regionBorders ? 'regions' : layers.ringBorders ? 'rings' : null;
  ctx.putImageData(baseImage(world, mode, { size, dry: !layers.rivers, borders }), 0, 0);
  const T = texFrame(size);
  if (layers.graticule !== false) graticule(ctx, T, css(INK));
  paintPlaces(ctx, T, world, layers);
  paintFrame(ctx, T, world);
  return canvas;
}
