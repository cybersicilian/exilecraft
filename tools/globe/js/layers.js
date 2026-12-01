// The layers under the crust (docs/globe.md): each a smaller sphere round the same centre, mapped the same way as the
// overworld (the Foundry's axis at the north pole), at the portal scale the pack already uses. Their surface maps are
// stand-ins (seeded climate noise over each dimension's own biome list, sampled on each layer's own sphere); the
// scales, poles and mouths are the plan's (docs/globe.md: discs of 2,505, 1,252 and 626, a quarter, an eighth and a
// sixteenth of the pole's 10,019).
import { fbm3, valueNoise3 } from './hash.js';
import { POLE, toSphere } from './sphere.js';
import { wash } from './paint.js';

export const SHELLS = [
  { id: 'overworld', name: 'Overworld', part: 'crust', scale: 1, disc: POLE, sphere: 1, acts: '0–9' },
  { id: 'undergarden', name: 'Undergarden', part: 'mantle', scale: 4, disc: POLE / 4, sphere: 0.25, acts: '4 (catacombs 5)' },
  { id: 'nether', name: 'Nether', part: 'outer core', scale: 8, disc: POLE / 8, sphere: 0.125, acts: '4–5' },
  { id: 'core', name: 'Core', part: 'inner core', scale: 16, disc: POLE / 16, sphere: 0.0625, acts: '10' },
];

/** Cross-section bands (fractions of the crust's sphere radius); a band shows while the peel is at most `peel`. */
export const BANDS = [
  { name: 'Stone (crust, Y 0 to the surface)', inner: 0.98, outer: 'terrain', peel: 0, color: [176, 160, 132] },
  { name: 'Deepslate (Y -64 to 0)', inner: 0.96, outer: 0.98, peel: 0, color: [118, 108, 100] },
  { name: 'Uncharted rock (no dimension)', inner: 0.29, outer: 0.96, peel: 0, color: [156, 134, 104], colorIn: [176, 104, 66] },
  { name: 'Undergarden caverns', inner: 0.25, outer: 0.29, peel: 0, color: [112, 98, 132] },
  { name: 'Undergarden floor (depthrock; seam rock at the bottom)', inner: 0.21, outer: 0.25, peel: 1, color: [142, 126, 122] },
  { name: 'Uncharted rock', inner: 0.16, outer: 0.21, peel: 1, color: [154, 102, 70], colorIn: [180, 86, 52] },
  { name: 'Nether (lava seas, netherrack roof)', inner: 0.125, outer: 0.16, peel: 1, color: [196, 78, 42] },
  { name: 'Nether floor (netherrack; seam rock at the bottom)', inner: 0.09, outer: 0.125, peel: 2, color: [156, 62, 40] },
  { name: 'Uncharted rock', inner: 0.07, outer: 0.09, peel: 2, color: [132, 98, 72] },
  { name: 'Core roof', inner: 0.0625, outer: 0.07, peel: 2, color: [208, 162, 88] },
];

const B = (name, color, T, H, extra = {}) => ({ name, color, T, H, ...extra });
const UNDERGARDEN = [
  B('Forgotten Field', [146, 156, 136], 0.5, 0.3),
  B('Dense Forest', [42, 92, 82], 0.5, 0.8),
  B('Gronglegrowth', [112, 82, 134], 0.72, 0.7),
  B('Smogstem Forest', [98, 92, 76], 0.66, 0.42),
  B('Wigglewood Forest', [150, 98, 150], 0.34, 0.66),
  B('Frostfields', [200, 214, 226], 0.05, 0.4),
  B('Barren Abyss', [38, 34, 40], 0.5, 0.05),
  B('Indigo Mushroom Bog', [74, 72, 150], 0.3, 0.95),
  B('Blood Mushroom Bog', [128, 44, 48], 0.85, 0.95),
];
const NETHER = [
  B('Nether Wastes', [112, 42, 36], 0.6, 0.4),
  B('Crimson Forest', [152, 32, 42], 0.75, 0.75),
  B('Warped Forest', [32, 110, 102], 0.3, 0.75),
  B('Soul Sand Valley', [92, 76, 62], 0.3, 0.2),
  B('Basalt Deltas', [72, 72, 78], 0.85, 0.15),
  B('Quartz Flats (Incendium)', [198, 180, 170], 0.5, 0.05),
  B('Infernal Dunes (Incendium)', [182, 120, 60], 0.95, 0.3),
  B('Toxic Heap (Incendium)', [118, 150, 52], 0.15, 0.55),
  B('Weeping Valley (Incendium)', [122, 60, 92], 0.6, 0.95),
];
const CORE = [B('The Core (endgame, its own plan)', [255, 214, 140], 0.5, 0.5)];
const SEA = {
  undergarden: { name: 'Ancient Sea', color: [30, 58, 82], cut: -0.32 },
  nether: { name: 'Lava sea', color: [240, 112, 32], cut: -0.26 },
};
export const LAYER_BIOMES = { undergarden: UNDERGARDEN, nether: NETHER, core: CORE };

/** The biome at (x, z) in a layer's own coordinates. */
export function layerBiome(shell, s, x, z) {
  const list = LAYER_BIOMES[shell.id];
  if (!list) return null;
  const r = Math.hypot(x, z);
  if (r > shell.disc) return { name: 'Past the rim', color: [10, 10, 12] };
  if (shell.id === 'core') return list[0];
  const sc = shell.disc / 2.2;
  const salt = shell.scale * 1000;
  const sea = SEA[shell.id];
  const p = toSphere(x, z, shell.disc / Math.PI); // this layer's own sphere
  if (sea && fbm3(s, p, sc * 0.7, 3, salt + 3) < sea.cut) return sea;
  const T = 0.5 + fbm3(s, p, sc, 3, salt + 1) * 1.15;
  const H = 0.5 + fbm3(s, p, sc, 3, salt + 2) * 1.15;
  let best = list[0];
  let bd = Infinity;
  for (const b of list) {
    const d = (b.T - T) ** 2 + (b.H - H) ** 2;
    if (d < bd) {
      bd = d;
      best = b;
    }
  }
  return best;
}

/** Paints a layer's disc onto a square canvas over [-disc, disc], with its centre landing and rim mouth marked. */
export function paintLayer(canvas, shell, s, size = 768) {
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const img = ctx.createImageData(size, size);
  const d = img.data;
  const D = shell.disc;
  for (let py = 0; py < size; py++) {
    for (let px = 0; px < size; px++) {
      const x = ((px + 0.5) / size) * 2 * D - D;
      const z = ((py + 0.5) / size) * 2 * D - D;
      const o = (py * size + px) * 4;
      let c;
      let m;
      if (shell.id === 'core') {
        const r = Math.hypot(x, z) / D;
        const p = toSphere(x + 40 * Math.sin(z / 50), z, D / Math.PI);
        const swirl = 0.5 + 0.5 * fbm3(s, p, 90, 4, 16001);
        c = [255, 196 + 50 * swirl, 110 + 120 * swirl * (1 - r)];
        m = 0.65 + 0.45 * swirl;
      } else {
        const b = layerBiome(shell, s, x, z);
        c = wash(b.color, 0.28);
        const p = toSphere(x, z, D / Math.PI);
        m = 0.82 + 0.3 * (0.5 + 0.5 * valueNoise3(s, p[0], p[1], p[2], D / 60, shell.scale * 1000 + 9));
      }
      d[o] = c[0] * m;
      d[o + 1] = c[1] * m;
      d[o + 2] = c[2] * m;
      d[o + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
  const toPx = (v) => ((v + D) / (2 * D)) * size;
  const dot = (x, z, r, fill) => {
    ctx.beginPath();
    ctx.arc(toPx(x), toPx(z), r, 0, Math.PI * 2);
    ctx.fillStyle = fill;
    ctx.fill();
    ctx.lineWidth = 1.5;
    ctx.strokeStyle = 'rgba(0,0,0,0.8)';
    ctx.stroke();
  };
  dot(0, 0, 7, '#b0412a'); // the centre: the Descent's landing in the Undergarden, the floors' seams below it
  dot(0, D - 16, 7, '#3f8f86'); // the Rising's mouth, 16 blocks inside the rim, due south
  return canvas;
}

/** The cross-section's engraving: fine strata lines (the cut faces map v to depth, so lines run as concentric arcs). */
export function paintGrain(canvas, s, size = 256) {
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const img = ctx.createImageData(size, size);
  for (let i = 0; i < size * size; i++) {
    const x = i % size;
    const z = (i / size) | 0;
    const wobble = 3 * fbm3(s, [x * 6, 0, z * 2], 90, 2, 17001);
    const line = (((z + wobble) % 16) + 16) % 16 < 2.4; // a stratum line every 16 texels
    const v = line ? 150 : 238 + 17 * fbm3(s, [x * 8, 0, z * 8], 64, 2, 17002);
    img.data[i * 4] = v;
    img.data[i * 4 + 1] = v * 0.97;
    img.data[i * 4 + 2] = v * 0.9;
    img.data[i * 4 + 3] = 255;
  }
  ctx.putImageData(img, 0, 0);
  return canvas;
}

/** Every layer's coordinates under an overworld point, and under its antipode (10,019 - r on the opposite bearing). */
export function column(x, z) {
  const r = Math.hypot(x, z);
  const k = r > 0 ? (POLE - r) / r : 0;
  const ax = r > 0 ? -x * k : 0;
  const az = r > 0 ? -z * k : POLE;
  return {
    antipode: [ax, az],
    rows: SHELLS.map((sh) => ({ shell: sh, here: [x / sh.scale, z / sh.scale], there: [ax / sh.scale, az / sh.scale] })),
  };
}
