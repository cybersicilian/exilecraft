// Annal's roads laid on the terrain: an A* between two living seats over the grid, climbing slowly, bridging
// streams and taking a ferry over water only where nothing dry reaches. The game lays its own (Commons'
// TownLinks.history); this is the map's drawing of the same links.
import { gridOf } from './grid.mjs';
import { simplify } from './rivers.mjs';

const STEPS = [[1, 0, 1], [-1, 0, 1], [0, 1, 1], [0, -1, 1], [1, 1, 1.414], [1, -1, 1.414], [-1, 1, 1.414], [-1, -1, 1.414]];

class Heap {
  constructor() { this.k = []; this.p = []; }
  get size() { return this.k.length; }
  push(k, p) {
    const { k: K, p: P } = this;
    let i = K.length;
    K.push(k); P.push(p);
    while (i > 0) {
      const u = (i - 1) >> 1;
      if (P[u] <= p) break;
      K[i] = K[u]; P[i] = P[u]; i = u;
    }
    K[i] = k; P[i] = p;
  }
  pop() {
    const { k: K, p: P } = this;
    const top = K[0];
    const k = K.pop();
    const p = P.pop();
    if (K.length) {
      let i = 0;
      for (;;) {
        let c = 2 * i + 1;
        if (c >= K.length) break;
        if (c + 1 < K.length && P[c + 1] < P[c]) c++;
        if (P[c] >= p) break;
        K[i] = K[c]; P[i] = P[c]; i = c;
      }
      K[i] = k; P[i] = p;
    }
    return top;
  }
}

/** @returns {{a: number, b: number, pts: number[]}[]} pts flat [x, z, on water 0/1, ...] */
export function layRoads(t, settlements, links) {
  const g = gridOf(t);
  const { size } = g;
  const byRegion = new Map(settlements.filter((s) => s.fate === 'living').map((s) => [s.id, s]));
  const cost = new Float64Array(size * size);
  const from = new Int32Array(size * size);
  const stamp = new Int32Array(size * size);
  let run = 0;
  const roads = [];
  for (const [ra, rb] of links) {
    const A = byRegion.get(ra);
    const B = byRegion.get(rb);
    if (!A || !B) continue;
    run++;
    const ai = A.k % size, aj = (A.k / size) | 0, bi = B.k % size, bj = (B.k / size) | 0;
    const pad = 24;
    const lo = [Math.max(0, Math.min(ai, bi) - pad), Math.max(0, Math.min(aj, bj) - pad)];
    const hi = [Math.min(size - 1, Math.max(ai, bi) + pad), Math.min(size - 1, Math.max(aj, bj) + pad)];
    const h = (i, j) => Math.hypot(i - bi, j - bj);
    const open = new Heap();
    cost[A.k] = 0; from[A.k] = -1; stamp[A.k] = run;
    open.push(A.k, h(ai, aj));
    let found = false;
    while (open.size) {
      const k = open.pop();
      if (k === B.k) { found = true; break; }
      const i = k % size, j = (k / size) | 0;
      for (const [di, dj, d] of STEPS) {
        const ni = i + di, nj = j + dj;
        if (ni < lo[0] || nj < lo[1] || ni > hi[0] || nj > hi[1]) continue;
        const nk = nj * size + ni;
        const w = t.water[nk];
        let c = d * (1 + Math.abs(t.height[nk] - t.height[k]) * 0.12);
        if (w === 1 || w === 2) c += 30 * d;
        else if (w === 3) c += 5;
        const nc = cost[k] + c;
        if (stamp[nk] === run && nc >= cost[nk]) continue;
        stamp[nk] = run; cost[nk] = nc; from[nk] = k;
        open.push(nk, nc + h(ni, nj));
      }
    }
    if (!found) continue;
    const pts = [];
    for (let k = B.k; k >= 0; k = from[k]) {
      const [x, z] = g.pos(k);
      pts.push(Math.round(x), Math.round(z), t.water[k] === 1 || t.water[k] === 2 ? 1 : 0);
    }
    roads.push({ a: ra, b: rb, pts: simplify(pts, g.cell * 0.4) });
  }
  return roads;
}
