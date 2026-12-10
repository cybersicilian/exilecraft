// The overlay drawn every frame over the tiles: symbols, then names placed greedily by priority so none overlap,
// each with a parchment halo. Sizes are CSS pixels; `r` folds in the device ratio.
import { drawMark, drawPick, COLORS } from './marks.js';

export const FONT = '"IM Fell English", "Iowan Old Style", Georgia, serif';
const HALO = 'rgba(226,208,168,0.9)';

/** [size px, italic, colour, caps letter spacing em or 0, weight] */
const STYLES = {
  foundry: [17, false, COLORS.ink, 0.04, 700],
  city: [16, false, COLORS.ink, 0, 400],
  town: [14, false, COLORS.ink, 0, 400],
  village: [12.5, false, COLORS.ink, 0, 400],
  hamlet: [11.5, false, COLORS.ink, 0, 400],
  ruin: [12, true, COLORS.rubric, 0, 400],
  landmark: [12, true, COLORS.ink, 0, 400],
  small: [11, true, COLORS.ink, 0, 400],
  region: [14, false, 'rgba(54,38,25,0.78)', 0.22, 400],
  sea: [15, true, COLORS.water, 0.14, 400],
  land: [14, false, 'rgba(54,38,25,0.85)', 0.16, 400],
  peak: [11.5, true, COLORS.ink, 0, 400],
  river: [12, true, COLORS.water, 0.04, 400],
};

class Boxes {
  constructor() { this.cells = new Map(); }
  keys(b) {
    const out = [];
    for (let i = Math.floor(b[0] / 96); i <= Math.floor(b[2] / 96); i++) for (let j = Math.floor(b[1] / 96); j <= Math.floor(b[3] / 96); j++) out.push(`${i},${j}`);
    return out;
  }
  free(b) {
    for (const k of this.keys(b)) for (const o of this.cells.get(k) || []) if (b[0] < o[2] && b[2] > o[0] && b[1] < o[3] && b[3] > o[1]) return false;
    return true;
  }
  add(b) { for (const k of this.keys(b)) { if (!this.cells.has(k)) this.cells.set(k, []); this.cells.get(k).push(b); } }
}

function fontOf(st, scale, r) {
  return `${st[1] ? 'italic ' : ''}${st[4]} ${(st[0] * scale * r).toFixed(1)}px ${FONT}`;
}

/**
 * @param {CanvasRenderingContext2D} ctx @param {object[]} feats @param {{toScreen: (x: number, z: number) => number[],
 *   zoom: number, W: number, H: number, r: number}} cam @param {Record<string, boolean>} on @param {number|null} pick
 */
export function drawOverlay(ctx, feats, cam, on, pick, t) {
  const { zoom: z, W, H, r } = cam;
  const boxes = new Boxes();
  const shown = [];
  const pad = 40;
  for (const f of feats) {
    if (!on[f.layer]) continue;
    const vis = z >= f.markZ || (z >= f.labelZ && z <= f.labelMax);
    if (!vis && f.id !== pick) continue;
    const [sx, sy] = cam.toScreen(f.x, f.z);
    if (sx < -pad || sy < -pad || sx > W + pad || sy > H + pad) continue;
    shown.push([f, sx, sy]);
  }
  shown.sort((a, b) => b[0].prio - a[0].prio);
  // symbols first: they hold their ground against names
  for (const [f, sx, sy] of shown) {
    if (!f.mark || (z < f.markZ && f.id !== pick)) continue;
    drawMark(ctx, f.mark, sx * r, sy * r, r);
    boxes.add([sx - 7, sy - 8, sx + 7, sy + 6]);
  }
  ctx.textBaseline = 'middle';
  ctx.lineJoin = 'round';
  for (const [f, sx, sy] of shown) {
    if ((z < f.labelZ || z > f.labelMax) && f.id !== pick) continue;
    const st = STYLES[f.style];
    const grow = f.style === 'region' || f.style === 'sea' || f.style === 'land' ? Math.max(0.9, Math.min(1.35, 0.85 + (z - 2) * 0.17)) : 1;
    ctx.font = fontOf(st, grow, r);
    if ('letterSpacing' in ctx) ctx.letterSpacing = `${(st[3] * st[0] * grow * r).toFixed(1)}px`;
    const text = st[3] >= 0.1 ? f.name.toUpperCase() : f.name;
    const w = ctx.measureText(text).width / r;
    const h = st[0] * grow;
    const tries = f.mark ? [[10, 0, 'left'], [-10, 0, 'right'], [0, -13, 'center'], [0, 13, 'center']] : [[0, 0, 'center']];
    for (const [dx, dy, align] of tries) {
      const x0 = align === 'left' ? sx + dx : align === 'right' ? sx + dx - w : sx - w / 2;
      const rot = f.angle || 0;
      const ext = Math.abs(Math.sin(rot)) * w * 0.5;
      const b = [x0 - 2, sy + dy - h / 2 - 1 - ext, x0 + w + 2, sy + dy + h / 2 + 1 + ext];
      if (!boxes.free(b) && f.id !== pick) continue;
      boxes.add(b);
      ctx.save();
      ctx.translate((x0 + w / 2) * r, (sy + dy) * r);
      if (rot) ctx.rotate(rot);
      ctx.textAlign = 'center';
      ctx.strokeStyle = HALO;
      ctx.lineWidth = 3.2 * r;
      ctx.strokeText(text, 0, 0);
      ctx.fillStyle = f.id === pick ? 'rgb(20,40,64)' : st[2];
      ctx.fillText(text, 0, 0);
      ctx.restore();
      break;
    }
  }
  if ('letterSpacing' in ctx) ctx.letterSpacing = '0px';
  if (pick !== null) {
    const f = feats[pick];
    const [sx, sy] = cam.toScreen(f.x, f.z);
    drawPick(ctx, sx * r, sy * r, r, t);
  }
}
