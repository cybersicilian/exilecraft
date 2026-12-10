// The glyphs of a hand-drawn map, scattered on a jittered lattice in world space so neighbouring tiles agree:
// trees, conifers, palms, reeds, dunes, mesas, hills, mountains and volcanoes, each inked over a pale wash.
import { hash } from './noise.js';

const INK = 'rgb(54,38,25)';
const PAPER = [222, 204, 164];
const GLYPH = { sea: 0, grass: 1, forest: 2, conifer: 3, jungle: 4, marsh: 5, desert: 6, badlands: 7, snow: 8, peaks: 9, volcanic: 10, hills: 11, beach: 12, odd: 13, river: 14 };
const DENSITY = [0, 0.18, 0.85, 0.85, 0.9, 0.5, 0.35, 0.45, 0.28, 0.6, 0.3, 0.55, 0, 0.45, 0];

const tint = (wash, t) => `rgb(${PAPER.map((p, i) => Math.round(p + (wash[i] - p) * t)).join(',')})`;

function ink(ctx, s) {
  ctx.strokeStyle = INK;
  ctx.lineWidth = Math.max(0.7, s * 0.075);
}

function tree(ctx, x, y, s, fill) {
  ink(ctx, s);
  ctx.beginPath(); ctx.moveTo(x, y); ctx.lineTo(x, y - s * 0.4); ctx.stroke();
  ctx.beginPath();
  ctx.arc(x - s * 0.17, y - s * 0.6, s * 0.24, Math.PI * 0.6, Math.PI * 1.55);
  ctx.arc(x, y - s * 0.82, s * 0.25, Math.PI * 1.1, Math.PI * 1.95);
  ctx.arc(x + s * 0.18, y - s * 0.6, s * 0.24, Math.PI * 1.45, Math.PI * 0.4);
  ctx.closePath();
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
}

function conifer(ctx, x, y, s, fill) {
  ink(ctx, s);
  ctx.beginPath(); ctx.moveTo(x, y); ctx.lineTo(x, y - s * 0.25); ctx.stroke();
  ctx.beginPath();
  ctx.moveTo(x, y - s * 1.15);
  ctx.lineTo(x - s * 0.2, y - s * 0.7); ctx.lineTo(x - s * 0.12, y - s * 0.72);
  ctx.lineTo(x - s * 0.32, y - s * 0.25); ctx.lineTo(x + s * 0.32, y - s * 0.25);
  ctx.lineTo(x + s * 0.12, y - s * 0.72); ctx.lineTo(x + s * 0.2, y - s * 0.7);
  ctx.closePath();
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
}

function palm(ctx, x, y, s) {
  ink(ctx, s);
  ctx.beginPath(); ctx.moveTo(x, y); ctx.quadraticCurveTo(x + s * 0.15, y - s * 0.5, x + s * 0.05, y - s * 0.9); ctx.stroke();
  for (const d of [-1, -0.4, 0.4, 1]) {
    ctx.beginPath();
    ctx.moveTo(x + s * 0.05, y - s * 0.9);
    ctx.quadraticCurveTo(x + d * s * 0.3, y - s * 1.12, x + d * s * 0.45, y - s * 0.78);
    ctx.stroke();
  }
}

function reeds(ctx, x, y, s) {
  ink(ctx, s * 0.8);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.35, y); ctx.lineTo(x + s * 0.35, y);
  for (const d of [-0.18, 0, 0.18]) { ctx.moveTo(x + d * s, y); ctx.lineTo(x + d * s * 1.8, y - s * 0.45); }
  ctx.stroke();
}

function dunes(ctx, x, y, s) {
  ink(ctx, s * 0.8);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.55, y); ctx.quadraticCurveTo(x - s * 0.2, y - s * 0.35, x + s * 0.1, y);
  ctx.moveTo(x - s * 0.05, y - s * 0.12); ctx.quadraticCurveTo(x + s * 0.25, y - s * 0.4, x + s * 0.55, y);
  ctx.stroke();
}

function mesa(ctx, x, y, s, fill) {
  ink(ctx, s);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.5, y); ctx.lineTo(x - s * 0.3, y - s * 0.45); ctx.lineTo(x + s * 0.3, y - s * 0.45); ctx.lineTo(x + s * 0.5, y);
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
  ctx.beginPath();
  for (const d of [0.1, 0.22, 0.34]) { ctx.moveTo(x + d * s, y - s * 0.42); ctx.lineTo(x + d * s + s * 0.04, y - s * 0.05); }
  ctx.stroke();
}

function tuft(ctx, x, y, s) {
  ink(ctx, s * 0.7);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.22, y - s * 0.18); ctx.lineTo(x - s * 0.1, y);
  ctx.moveTo(x, y - s * 0.28); ctx.lineTo(x, y);
  ctx.moveTo(x + s * 0.22, y - s * 0.18); ctx.lineTo(x + s * 0.1, y);
  ctx.stroke();
}

function sparkle(ctx, x, y, s, fill) {
  ink(ctx, s * 0.8);
  ctx.beginPath();
  ctx.moveTo(x, y - s * 0.55); ctx.lineTo(x + s * 0.12, y - s * 0.25); ctx.lineTo(x, y); ctx.lineTo(x - s * 0.12, y - s * 0.25);
  ctx.closePath();
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
}

function hill(ctx, x, y, s, fill) {
  ink(ctx, s);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.6, y); ctx.quadraticCurveTo(x - s * 0.1, y - s * 0.75, x + s * 0.6, y);
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
  ctx.beginPath();
  for (const d of [0.12, 0.26, 0.4]) { ctx.moveTo(x + d * s, y - s * (0.42 - d * 0.6)); ctx.lineTo(x + d * s - s * 0.05, y - s * 0.03); }
  ctx.lineWidth = Math.max(0.5, s * 0.05); ctx.stroke();
}

function mountain(ctx, x, y, s, fill, snow, cone) {
  const top = cone ? s * 0.12 : 0;
  ink(ctx, s);
  ctx.beginPath();
  ctx.moveTo(x - s * 0.75, y); ctx.lineTo(x - top, y - s * 1.05); ctx.lineTo(x + top, y - s * 1.05); ctx.lineTo(x + s * 0.75, y);
  ctx.fillStyle = fill; ctx.fill(); ctx.stroke();
  // the shaded flank, hatched away from the light
  ctx.beginPath();
  for (let i = 1; i <= 5; i++) {
    const t = i / 6;
    ctx.moveTo(x + top + (s * 0.75 - top) * t * 0.95, y - s * 1.05 * (1 - t));
    ctx.lineTo(x + top * 0.5 + s * 0.1 * t, y - s * 0.05);
  }
  ctx.lineWidth = Math.max(0.5, s * 0.045); ctx.stroke();
  if (snow && !cone) {
    ctx.beginPath();
    ctx.moveTo(x - s * 0.22, y - s * 0.74); ctx.lineTo(x, y - s * 1.05); ctx.lineTo(x + s * 0.22, y - s * 0.74);
    ctx.lineTo(x + s * 0.08, y - s * 0.8); ctx.lineTo(x - s * 0.04, y - s * 0.7); ctx.closePath();
    ctx.fillStyle = 'rgb(240,236,224)'; ctx.fill();
  }
  if (cone) {
    ctx.beginPath();
    ctx.moveTo(x, y - s * 1.1);
    ctx.bezierCurveTo(x - s * 0.2, y - s * 1.3, x + s * 0.25, y - s * 1.4, x + s * 0.05, y - s * 1.6);
    ctx.lineWidth = Math.max(0.5, s * 0.05); ctx.stroke();
  }
}

/** Draws every glyph whose foot falls in or near the tile, north to south so nearer ones overlap. */
export function drawGlyphs(ctx, A, T) {
  const g = 14 * T.ratio;
  const sp = 15 * T.ratio * T.bpp;
  const margin = 3 * g * T.bpp;
  const j0 = Math.floor((T.z0 - margin) / sp);
  const j1 = Math.ceil((T.z0 + T.S + margin) / sp);
  const i0 = Math.floor((T.x0 - margin) / sp);
  const i1 = Math.ceil((T.x0 + T.S + margin) / sp);
  const salt = T.L * 97;
  for (let j = j0; j <= j1; j++) {
    for (let i = i0; i <= i1; i++) {
      const wx = (i + 0.15 + 0.7 * hash(i, j, salt + 1)) * sp;
      const wz = (j + 0.15 + 0.7 * hash(i, j, salt + 2)) * sp;
      if (Math.hypot(wx, wz) > A.landR) continue;
      const k = A.at(wx, wz);
      if (k < 0 || A.bil(A.wet, wx, wz) > 0.3 || A.water[k] === 3) continue;
      const bi = A.biome[k];
      const b = A.biomes[bi];
      if (!b) continue;
      const cls = b.glyph;
      const y = A.bil(A.height, wx, wz);
      const roll = hash(i, j, salt + 3);
      const size = g * (0.85 + 0.3 * hash(i, j, salt + 4));
      const [px, py] = T.toPx(wx, wz);
      const fill = tint(b.wash, 0.45);
      if (y >= 160) {
        if ((i + j) % 2 || roll > 0.75) continue;
        const big = Math.min(1.9, 1 + (y - 160) / 110);
        mountain(ctx, px, py, size * big, tint([150, 132, 104], 0.4), y >= 210 || cls === GLYPH.snow, cls === GLYPH.volcanic);
        continue;
      }
      if (y >= 118 && (cls === GLYPH.peaks || cls === GLYPH.hills || cls === GLYPH.snow || roll < 0.25)) {
        if (roll < 0.7) hill(ctx, px, py, size, fill);
        continue;
      }
      if (roll >= DENSITY[cls]) continue;
      switch (cls) {
        case GLYPH.forest: tree(ctx, px, py, size, fill); break;
        case GLYPH.conifer: conifer(ctx, px, py, size, fill); break;
        case GLYPH.jungle: palm(ctx, px, py, size); break;
        case GLYPH.marsh: reeds(ctx, px, py, size); break;
        case GLYPH.desert: dunes(ctx, px, py, size); break;
        case GLYPH.badlands: mesa(ctx, px, py, size, fill); break;
        case GLYPH.peaks: case GLYPH.hills: hill(ctx, px, py, size * 0.8, fill); break;
        case GLYPH.volcanic: mountain(ctx, px, py, size * 0.8, tint([110, 96, 90], 0.5), false, true); break;
        case GLYPH.snow: case GLYPH.grass: tuft(ctx, px, py, size); break;
        case GLYPH.odd: sparkle(ctx, px, py, size, fill); break;
        default: break;
      }
    }
  }
}
