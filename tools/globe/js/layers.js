// The layers under the crust (docs/globe.md): each a smaller sphere round the same centre, mapped the same way as the
// overworld (the Foundry's axis at the north pole), at the portal scale the pack already uses. Their surface maps are
// the export's own (version 2 maps each loaded layer); the scales, poles and mouths are the plan's (docs/globe.md:
// discs of 2,505, 1,252 and 626, a quarter, an eighth and a sixteenth of the pole's 10,019).
import { fbm3 } from './hash.js';
import { POLE } from './sphere.js';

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

const SOLID = -32768; // a ceilinged map's column that is rock all the way down (docs/worldmap.md)

/**
 * Paints a layer's disc onto a square canvas over [-disc, disc] from the export's own map of it (version 2), each
 * biome in its wash and rock where the column is solid, with its centre landing and rim mouth marked. A layer the
 * export didn't map is left as blank, hatched parchment: nothing is made up for it.
 */
export function paintLayer(canvas, shell, world, palette, size = 768) {
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const img = ctx.createImageData(size, size);
  const d = img.data;
  const D = shell.disc;
  const L = world.layers[shell.id];
  const G = L && L.grid;
  for (let py = 0; py < size; py++) {
    for (let px = 0; px < size; px++) {
      const x = ((px + 0.5) / size) * 2 * D - D;
      const z = ((py + 0.5) / size) * 2 * D - D;
      const o = (py * size + px) * 4;
      let c = [214, 200, 170];
      if (G) {
        const i = Math.round((x - G.origin) / G.step); // the map is in the layer's own blocks
        const j = Math.round((z - G.origin) / G.step);
        const s = i >= 0 && j >= 0 && i < G.size && j < G.size ? j * G.size + i : -1;
        const b = s >= 0 ? G.biome[s] : world.meta.VOID;
        if (b !== world.meta.VOID) {
          c = palette[b];
          if (G.height[s] === SOLID) c = [c[0] * 0.45 + 66, c[1] * 0.45 + 62, c[2] * 0.45 + 58];
        }
      } else if ((px + py) % 14 < 1.5) c = [180, 164, 134]; // hatching: not in this export
      d[o] = c[0];
      d[o + 1] = c[1];
      d[o + 2] = c[2];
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
