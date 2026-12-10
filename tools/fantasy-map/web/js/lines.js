// The map's drawn lines inside a tile: the rings, streams and rivers, Annal's roads and the brass rim of the disc.

const RIVER = 'rgb(48,78,100)';
const ROAD = 'rgb(112,50,28)';
const INK = 'rgba(54,38,25,0.38)';
const BRASS = 'rgb(176,134,64)';

const hits = (box, T, m) => box[2] >= T.x0 - m && box[0] <= T.x0 + T.S + m && box[3] >= T.z0 - m && box[1] <= T.z0 + T.S + m;

/** Strokes a flat [x, z, attr] line; with `pick`, only the segments whose both ends it accepts. */
function stroke(ctx, T, pts, pick) {
  let pen = false;
  ctx.beginPath();
  for (let i = 0; i < pts.length; i += 3) {
    const [px, py] = T.toPx(pts[i], pts[i + 1]);
    const want = !pick || pick(pts[i + 2]);
    if (want && pen) ctx.lineTo(px, py);
    else ctx.moveTo(px, py);
    pen = want;
  }
  ctx.stroke();
}

export const zoomScale = (L) => Math.max(0.7, Math.min(2.2, 2 ** ((L - 3) / 2)));

export function drawLines(ctx, A, T, on, pass) {
  const r = T.ratio;
  const zs = zoomScale(T.L);
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  const [cx, cz] = T.toPx(0, 0);
  if (pass === 'under') {
    if (on.rings) {
      ctx.strokeStyle = INK;
      ctx.lineWidth = 1.2 * r;
      ctx.setLineDash([10 * r, 6 * r]);
      for (const ring of A.rings) {
        if (ring.outer >= A.landR) continue;
        ctx.beginPath();
        ctx.arc(cx, cz, ring.outer / T.bpp, 0, 2 * Math.PI);
        ctx.stroke();
      }
      ctx.setLineDash([]);
    }
    return;
  }
  if (on.rivers) {
    const minW = Math.max(1, 5 - T.L);
    ctx.strokeStyle = RIVER;
    for (const s of A.streams) {
      if (s.w < minW || !hits(s.box, T, 64 * T.bpp)) continue;
      // draw by width class so a river thickens downstream
      for (let w = minW; w <= s.w; w++) {
        ctx.lineWidth = r * (0.45 + 0.32 * w) * zs;
        stroke(ctx, T, s.pts, (a) => a >= w);
      }
    }
  }
  if (on.roads && T.L >= 2) {
    ctx.strokeStyle = ROAD;
    ctx.lineWidth = r * 1.1 * zs;
    for (const road of A.roads) {
      if (!hits(road.box, T, 32 * T.bpp)) continue;
      ctx.setLineDash([5 * r * zs, 3.5 * r * zs]);
      stroke(ctx, T, road.pts, (a) => a === 0);
      ctx.setLineDash([1 * r, 3 * r * zs]);
      stroke(ctx, T, road.pts, (a) => a === 1);
    }
    ctx.setLineDash([]);
  }
  // the rim: the south pole, where the map ends
  ctx.strokeStyle = BRASS;
  ctx.lineWidth = 5 * r;
  ctx.beginPath();
  ctx.arc(cx, cz, A.E / T.bpp + 3 * r, 0, 2 * Math.PI);
  ctx.stroke();
  ctx.strokeStyle = 'rgb(54,38,25)';
  ctx.lineWidth = 1.2 * r;
  ctx.beginPath();
  ctx.arc(cx, cz, A.E / T.bpp, 0, 2 * Math.PI);
  ctx.stroke();
}
