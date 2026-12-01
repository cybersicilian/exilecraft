// Drawing on the map texture so it reads true on the ball: a stroke or a mark is sized in blocks of sphere, so where
// the map stretches along the rim (by 1 / areaScale) it is drawn that much longer along the rim, and the globe shows
// it round and even. Also the graticule, which a Renaissance globe carries, and the coast's distance field for the
// engraver's water-lining.
import { POLE, areaScale } from './sphere.js';
import { FloatHeap } from './heap.js';

const MAX_STRETCH = 24; // the last few hundred blocks round the pole: cap the widening

/** Map-to-texture transform for a TEX-wide canvas over [-POLE, POLE]. */
export function texFrame(TEX) {
  const s = TEX / (2 * POLE);
  return { s, px: (v) => (v + POLE) * s };
}

/** The map-space half-offset for a stroke of half-width w (blocks of sphere) crossing direction (dx, dz) at (x, z). */
function offset(x, z, dx, dz, w) {
  const r = Math.hypot(x, z);
  if (r < 1) {
    const l = Math.hypot(dx, dz) || 1;
    return [(-dz / l) * w, (dx / l) * w];
  }
  const ux = x / r;
  const uz = z / r;
  const k = Math.max(1 / MAX_STRETCH, areaScale(r));
  // the direction in the sphere's own frame (radial, along the rim), then its normal, then back to the map
  const dr = ux * dx + uz * dz;
  const dt = (ux * dz - uz * dx) * k;
  const l = Math.hypot(dr, dt) || 1;
  const nr = -dt / l;
  const nt = dr / l;
  const mr = nr * w;
  const mt = (nt * w) / k;
  return [ux * mr - uz * mt, uz * mr + ux * mt];
}

/**
 * Adds a polyline (flat [x0, z0, x1, z1, ...] in blocks) to the current path as filled quads of sphere half-width w,
 * with a mark at each joint so bends stay closed.
 */
export function sphereStroke(ctx, T, pts, w) {
  for (let i = 0; i + 3 < pts.length; i += 2) {
    const ax = pts[i];
    const az = pts[i + 1];
    const bx = pts[i + 2];
    const bz = pts[i + 3];
    const dx = bx - ax;
    const dz = bz - az;
    const [oax, oaz] = offset(ax, az, dx, dz, w);
    const [obx, obz] = offset(bx, bz, dx, dz, w);
    ctx.moveTo(T.px(ax + oax), T.px(az + oaz));
    ctx.lineTo(T.px(bx + obx), T.px(bz + obz));
    ctx.lineTo(T.px(bx - obx), T.px(bz - obz));
    ctx.lineTo(T.px(ax - oax), T.px(az - oaz));
    ctx.closePath();
    if (i) sphereDot(ctx, T, ax, az, w);
  }
}

/** Adds a mark of sphere radius w at (x, z): an ellipse long along the rim on the map, round on the ball. */
export function sphereDot(ctx, T, x, z, w) {
  const r = Math.hypot(x, z);
  const k = Math.max(1 / MAX_STRETCH, areaScale(r));
  const rot = r > 1 ? Math.atan2(z, x) : 0;
  const rx = Math.max(0.6, w * T.s);
  const ry = Math.max(0.6, (w / k) * T.s);
  ctx.moveTo(T.px(x) + rx * Math.cos(rot), T.px(z) + rx * Math.sin(rot));
  ctx.ellipse(T.px(x), T.px(z), rx, ry, rot, 0, Math.PI * 2);
}

/** Meridians every 30° and parallels every 15°, the equator heavier, as on a printed globe's gores. */
export function graticule(ctx, T, ink) {
  const c = T.px(0);
  ctx.save();
  ctx.strokeStyle = ink;
  for (let lat = 75; lat > -90; lat -= 15) {
    const r = ((90 - lat) / 180) * POLE;
    ctx.globalAlpha = lat === 0 ? 0.75 : 0.32;
    ctx.lineWidth = lat === 0 ? 1.6 : 0.8;
    ctx.setLineDash(lat === 0 ? [] : [5, 4]);
    ctx.beginPath();
    ctx.arc(c, c, r * T.s, 0, Math.PI * 2);
    ctx.stroke();
  }
  ctx.setLineDash([]);
  ctx.globalAlpha = 0.32;
  ctx.lineWidth = 0.8;
  ctx.beginPath();
  for (let lon = 0; lon < 360; lon += 30) {
    const a = (lon * Math.PI) / 180;
    const r0 = (15 / 180) * POLE; // meridians stop short of the Foundry's own ground
    ctx.moveTo(c + Math.sin(a) * r0 * T.s, c - Math.cos(a) * r0 * T.s);
    ctx.lineTo(c + Math.sin(a) * POLE * T.s, c - Math.cos(a) * POLE * T.s);
  }
  ctx.stroke();
  ctx.restore();
}

/**
 * Distance on the ball from each sea cell to the nearest land, out to `limit` blocks (Infinity beyond, 0 on land):
 * a Dijkstra over the grid with true step lengths, for the coast's engraved water-lines.
 */
export function coastDistance(world, limit) {
  const { N, water, drain, frame } = world;
  const n = N * N;
  const wet = (k) => water[k] === 1 || drain.kind[k] === 2;
  const dist = new Float32Array(n).fill(Infinity);
  const heap = new FloatHeap(1 << 16);
  for (let k = 0; k < n; k++) {
    if (wet(k)) continue;
    dist[k] = 0;
    const i = k % N;
    const j = (k / N) | 0;
    if ((i > 0 && wet(k - 1)) || (i < N - 1 && wet(k + 1)) || (j > 0 && wet(k - N)) || (j < N - 1 && wet(k + N))) heap.push(0, k);
  }
  while (heap.n > 0) {
    const d0 = heap.peek();
    const a = heap.pop();
    if (d0 > dist[a]) continue;
    const ai = a % N;
    const aj = (a / N) | 0;
    for (let dj = -1; dj <= 1; dj++) {
      for (let di = -1; di <= 1; di++) {
        if (!di && !dj) continue;
        const bi = ai + di;
        const bj = aj + dj;
        if (bi < 0 || bj < 0 || bi >= N || bj >= N) continue;
        const b = bj * N + bi;
        if (!wet(b)) continue;
        const nd = d0 + frame.len(a, di, dj);
        if (nd >= dist[b] || nd > limit) continue;
        dist[b] = nd;
        heap.push(nd, b);
      }
    }
  }
  return dist;
}
