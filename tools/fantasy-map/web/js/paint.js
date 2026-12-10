// One map tile, painted by hand: parchment washed by biome, hill shading, inked coasts with ripple lines offshore,
// dotted region borders, the Boundary Seas hatched; then the glyphs (glyphs.js) and the lines (lines.js) over it.
import { hash, wobble } from './noise.js';
import { drawGlyphs } from './glyphs.js';
import { drawLines } from './lines.js';

export const TILE = 256;
const PAPER = [212, 190, 146];
const INK = [54, 38, 25];
const RUBRIC = [128, 42, 30];
const SEA = [170, 172, 146];
const DEEP = [118, 128, 118];
const ROUND = [92, 98, 90];
const SNOW = [236, 230, 214];

const mixInto = (o, c, t) => { o[0] += (c[0] - o[0]) * t; o[1] += (c[1] - o[1]) * t; o[2] += (c[2] - o[2]) * t; };

/** Per-cell slopes for the hill shading, read bilinearly per pixel. */
export function slopes(A) {
  const { N, height } = A;
  const gx = new Float32Array(N * N);
  const gz = new Float32Array(N * N);
  for (let j = 1; j < N - 1; j++) for (let i = 1; i < N - 1; i++) {
    const k = j * N + i;
    gx[k] = (Math.max(A.seaLevel, height[k + 1]) - Math.max(A.seaLevel, height[k - 1])) / (2 * A.cell);
    gz[k] = (Math.max(A.seaLevel, height[k + N]) - Math.max(A.seaLevel, height[k - N])) / (2 * A.cell);
  }
  A.gx = gx;
  A.gz = gz;
}

/** The world square a tile covers: [x0, z0, size in blocks]. */
export function tileBounds(A, L, tx, ty) {
  const S = (2 * A.E) / 2 ** L;
  return [-A.E + tx * S, -A.E + ty * S, S];
}

/** The warp of the drawn edges at a world point: big wobble of a few cells and a fine hand tremor. */
function warpAt(A, x, z, bpp, out) {
  const big = A.cell * 0.6;
  const fine = Math.min(A.cell * 0.2, bpp * 2.5);
  const fs = Math.max(bpp * 10, 6);
  out[0] = x + wobble(x, z, A.cell * 3, 11) * big + wobble(x, z, fs, 13) * fine;
  out[1] = z + wobble(x, z, A.cell * 3, 12) * big + wobble(x, z, fs, 14) * fine;
}

/**
 * @param {object} A the atlas
 * @param {number} L zoom level @param {number} tx @param {number} ty
 * @param {number} ratio device pixels per CSS pixel
 * @param {Record<string, boolean>} on layers
 */
export function paintTile(A, L, tx, ty, ratio, on) {
  const P = Math.round(TILE * ratio);
  const [x0, z0, S] = tileBounds(A, L, tx, ty);
  const bpp = S / P;
  const canvas = new OffscreenCanvas(P, P);
  const ctx = canvas.getContext('2d');
  // The warp on a coarse lattice (every 4 px), read bilinearly: it is smooth at that scale.
  const Q = 4;
  const WN = Math.ceil((P + 2) / Q) + 2;
  const WX = new Float32Array(WN * WN);
  const WZ = new Float32Array(WN * WN);
  const tmp = [0, 0];
  for (let b = 0; b < WN; b++) for (let a = 0; a < WN; a++) {
    warpAt(A, x0 + (a * Q - 1) * bpp, z0 + (b * Q - 1) * bpp, bpp, tmp);
    WX[b * WN + a] = tmp[0];
    WZ[b * WN + a] = tmp[1];
  }
  // Field, region and shore per pixel, one pixel of border for the edge tests.
  const M = P + 2;
  const V = new Float32Array(M * M);
  const R = new Uint16Array(M * M);
  const D = new Float32Array(M * M);
  const BI = new Uint16Array(M * M);
  for (let py = 0; py < M; py++) {
    const fb = py / Q;
    const b = fb | 0;
    const tb = fb - b;
    for (let px = 0; px < M; px++) {
      const fa = px / Q;
      const a = fa | 0;
      const ta = fa - a;
      const w = b * WN + a;
      const wx = WX[w] + (WX[w + 1] - WX[w]) * ta + (WX[w + WN] - WX[w]) * tb;
      const wz = WZ[w] + (WZ[w + 1] - WZ[w]) * ta + (WZ[w + WN] - WZ[w]) * tb;
      const m = py * M + px;
      V[m] = A.bil(A.wet, wx, wz);
      D[m] = A.bil(A.shore, wx, wz);
      const k = A.at(wx, wz);
      R[m] = k < 0 ? 65535 : A.region[k];
      BI[m] = k < 0 ? 65535 : A.biome[k];
    }
  }
  const img = ctx.createImageData(P, P);
  const px4 = img.data;
  const c = [0, 0, 0];
  const sp = Math.max(bpp * 7 * ratio, 4);
  for (let py = 0; py < P; py++) {
    const z = z0 + (py + 0.5) * bpp;
    for (let px = 0; px < P; px++) {
      const x = x0 + (px + 0.5) * bpp;
      const m = (py + 1) * M + px + 1;
      const o = (py * P + px) * 4;
      const r = Math.hypot(x, z);
      const grain = (hash(Math.floor(x / bpp), Math.floor(z / bpp), L) - 0.5) * 10;
      if (r > A.E) {
        px4[o] = 23 + grain * 0.3; px4[o + 1] = 17 + grain * 0.3; px4[o + 2] = 11; px4[o + 3] = 255;
        continue;
      }
      const wet = V[m] > 0.5;
      c[0] = PAPER[0]; c[1] = PAPER[1]; c[2] = PAPER[2];
      if (wet) {
        const d = Math.max(0, D[m] * A.cell - A.cell * 0.5);
        mixInto(c, SEA, 0.85);
        mixInto(c, DEEP, Math.min(1, d / (A.cell * 14)));
        if (r > A.landR) {
          mixInto(c, ROUND, 0.7);
          if (((px + py) % Math.round(7 * ratio)) === 0) mixInto(c, INK, 0.25);
        }
        if (on.relief) for (let q = 1; q <= 3; q++) {
          if (Math.abs(d - q * sp) < bpp * 0.65 * ratio) mixInto(c, INK, 0.42 / q);
        }
      } else {
        const bi = BI[m];
        if (on.biomes && bi !== 65535) {
          const b = A.biomes[bi];
          if (b) {
            mixInto(c, b.wash, 0.26);
            if (b.glyph === 8) mixInto(c, SNOW, 0.55);
          }
        }
        if (on.relief) {
          const sh = 1 + Math.max(-0.35, Math.min(0.25, (A.bil(A.gx, x, z) + A.bil(A.gz, x, z)) * -1.6));
          c[0] *= sh; c[1] *= sh; c[2] *= sh;
        }
        if (on.regions && R[m] !== 65535 && ((R[m] !== R[m + 1] && V[m + 1] <= 0.5) || (R[m] !== R[m + M] && V[m + M] <= 0.5))) {
          if (((px + py) >> Math.max(1, Math.round(ratio))) % 2 === 0) mixInto(c, RUBRIC, 0.75);
        }
      }
      // the inked shore: the field crosses one half between this pixel and a neighbour
      if (wet !== V[m + 1] > 0.5 || wet !== V[m - 1] > 0.5 || wet !== V[m + M] > 0.5 || wet !== V[m - M] > 0.5) mixInto(c, INK, 0.92);
      if (on.chunks && A.chunkCells && !A.chunkAt(x, z)) {
        mixInto(c, [60, 46, 34], 0.45);
        if (((px - py) % Math.round(6 * ratio)) === 0) mixInto(c, INK, 0.3);
      }
      px4[o] = c[0] + grain; px4[o + 1] = c[1] + grain; px4[o + 2] = c[2] + grain * 0.8; px4[o + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
  const T = { x0, z0, S, P, bpp, ratio, L, toPx: (x, z) => [(x - x0) / bpp, (z - z0) / bpp] };
  drawLines(ctx, A, T, on, 'under');
  if (on.glyphs) drawGlyphs(ctx, A, T);
  drawLines(ctx, A, T, on, 'over');
  return canvas;
}
