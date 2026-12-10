// Map symbols drawn crisp over the tiles, at a fixed size on screen: settlements by size, fallen seats (delves),
// landmarks, the wayside and the Sunken Foundry in Resonance light.

export const COLORS = {
  ink: 'rgb(54,38,25)', paper: 'rgb(232,216,180)', rubric: 'rgb(128,42,30)', water: 'rgb(40,70,92)',
  resonance: 'rgb(214,236,255)', brass: 'rgb(200,154,82)',
};

function disc(ctx, x, y, r, fill, stroke, w) {
  ctx.beginPath(); ctx.arc(x, y, r, 0, 2 * Math.PI);
  if (fill) { ctx.fillStyle = fill; ctx.fill(); }
  if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = w; ctx.stroke(); }
}

const draw = {
  city(ctx, x, y, s) {
    ctx.beginPath();
    for (let i = 0; i < 16; i++) {
      const a = (i / 16) * 2 * Math.PI;
      const r = (i % 2 ? 6.2 : 7.6) * s;
      ctx.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r);
    }
    ctx.closePath();
    ctx.fillStyle = COLORS.paper; ctx.fill();
    ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.5 * s; ctx.stroke();
    disc(ctx, x, y, 3.4 * s, COLORS.ink);
  },
  town(ctx, x, y, s) { disc(ctx, x, y, 5 * s, COLORS.paper, COLORS.ink, 1.5 * s); disc(ctx, x, y, 2.2 * s, COLORS.ink); },
  village(ctx, x, y, s) { disc(ctx, x, y, 3.3 * s, COLORS.ink, COLORS.paper, 1 * s); },
  hamlet(ctx, x, y, s) { disc(ctx, x, y, 2.4 * s, COLORS.paper, COLORS.ink, 1.2 * s); },
  delve(ctx, x, y, s) {
    ctx.strokeStyle = COLORS.rubric; ctx.lineWidth = 1.6 * s; ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(x - 4 * s, y + 4 * s); ctx.lineTo(x - 4 * s, y - 2 * s); ctx.arc(x, y - 2 * s, 4 * s, Math.PI, Math.PI * 1.55);
    ctx.moveTo(x + 4 * s, y + 4 * s); ctx.lineTo(x + 4 * s, y - 0.5 * s); ctx.lineTo(x + 2.6 * s, y - 3.4 * s);
    ctx.moveTo(x - 6 * s, y + 4 * s); ctx.lineTo(x + 6 * s, y + 4 * s);
    ctx.stroke();
  },
  landmark(ctx, x, y, s) {
    ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.3 * s;
    ctx.beginPath(); ctx.moveTo(x, y + 4 * s); ctx.lineTo(x, y - 7 * s); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(x, y - 7 * s); ctx.lineTo(x + 6 * s, y - 5 * s); ctx.lineTo(x, y - 3 * s); ctx.closePath();
    ctx.fillStyle = COLORS.rubric; ctx.fill();
    disc(ctx, x, y + 4 * s, 1.6 * s, COLORS.ink);
  },
  ziggurat(ctx, x, y, s) {
    ctx.fillStyle = COLORS.paper; ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.2 * s;
    for (let i = 0; i < 3; i++) {
      const w = (7 - i * 2.2) * s;
      ctx.beginPath(); ctx.rect(x - w, y - (i + 1) * 3 * s, 2 * w, 3 * s); ctx.fill(); ctx.stroke();
    }
  },
  wayside(ctx, x, y, s) {
    ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.2 * s;
    ctx.beginPath(); ctx.moveTo(x, y - 4 * s); ctx.lineTo(x, y + 3 * s); ctx.moveTo(x - 2.5 * s, y - 1.5 * s); ctx.lineTo(x + 2.5 * s, y - 1.5 * s); ctx.stroke();
  },
  structure(ctx, x, y, s) {
    ctx.fillStyle = COLORS.paper; ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.1 * s;
    ctx.beginPath(); ctx.rect(x - 2.8 * s, y - 2.8 * s, 5.6 * s, 5.6 * s); ctx.fill(); ctx.stroke();
  },
  foundry(ctx, x, y, s) {
    ctx.save();
    ctx.shadowColor = COLORS.resonance; ctx.shadowBlur = 16 * s;
    ctx.beginPath();
    for (let i = 0; i < 24; i++) {
      const a = (i / 24) * 2 * Math.PI;
      const r = (Math.floor(i / 2) % 2 ? 8 : 10.5) * s;
      ctx.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r);
    }
    ctx.closePath();
    ctx.fillStyle = COLORS.brass; ctx.fill();
    ctx.restore();
    ctx.strokeStyle = COLORS.ink; ctx.lineWidth = 1.4 * s; ctx.stroke();
    disc(ctx, x, y, 4.6 * s, COLORS.resonance, COLORS.ink, 1.2 * s);
    disc(ctx, x, y, 1.6 * s, COLORS.ink);
  },
};

/** Draws a symbol by its kind at a screen point, `s` CSS pixels to the unit (device pixels folded in). */
export function drawMark(ctx, kind, x, y, s) {
  (draw[kind] || draw.structure)(ctx, x, y, s);
}

/** A Resonance ring round the chosen place. */
export function drawPick(ctx, x, y, s, t) {
  ctx.save();
  ctx.strokeStyle = COLORS.resonance;
  ctx.shadowColor = COLORS.resonance;
  ctx.shadowBlur = 12 * s;
  ctx.lineWidth = 2.2 * s;
  ctx.globalAlpha = 0.65 + 0.35 * Math.sin(t / 260);
  ctx.beginPath(); ctx.arc(x, y, (15 + 2 * Math.sin(t / 260)) * s, 0, 2 * Math.PI); ctx.stroke();
  ctx.restore();
}
