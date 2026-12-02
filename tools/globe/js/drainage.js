// The overworld's water as one drainage plan, mirroring Exile Wilderness's geo/drainage (DrainagePlan.solve and its
// basin trace) with the data of data/exile_wilderness/drainage/overworld.json. A priority flood from the Boundary
// Seas gives every cell the level it would stand at with every basin filled and its parent toward the sea; rain
// gathers downstream; basins become lakes; water whose top runs well below the ground runs in a tunnel.
export const DRAIN = {
  cell: 32,
  streamArea: 8,
  widthArea: 100,
  dryFloor: 0.15,
  lakeDepth: 3,
  lakeCells: 2,
  lakeMaxDepth: 12,
  lakeMaxCells: 600,
  minHalf: 2.2,
  widthScale: 2.4,
  maxHalf: 12,
  tunnelCover: 8,
};
export const DRY = 1 << 30;
export const SEA_PARENT = -1;

/** A min-heap of cell indices keyed by fill, ties first-in first-out. */
class Heap {
  constructor(cap) {
    this.key = new Float64Array(cap);
    this.val = new Int32Array(cap);
    this.n = 0;
    this.seq = 0;
  }
  push(k, v) {
    let i = this.n++;
    const kk = k * 1e7 + this.seq++ / 1e3;
    while (i > 0) {
      const p = (i - 1) >> 1;
      if (this.key[p] <= kk) break;
      this.key[i] = this.key[p];
      this.val[i] = this.val[p];
      i = p;
    }
    this.key[i] = kk;
    this.val[i] = v;
  }
  pop() {
    const top = this.val[0];
    const lk = this.key[--this.n];
    const lv = this.val[this.n];
    let i = 0;
    for (;;) {
      let c = 2 * i + 1;
      if (c >= this.n) break;
      if (c + 1 < this.n && this.key[c + 1] < this.key[c]) c++;
      if (this.key[c] >= lk) break;
      this.key[i] = this.key[c];
      this.val[i] = this.val[c];
      i = c;
    }
    this.key[i] = lk;
    this.val[i] = lv;
    return top;
  }
}

/**
 * Solves the plan on an N x N grid.
 * @param grid {N, top: Int16Array ground Y, water: Uint8Array (1 where the column already holds sea-level water),
 *   seaCell: Uint8Array (1 past the land's circle), rain: Float32Array 0..1, seaLevel}
 */
export function solveDrainage(grid) {
  const { N, top, water, seaCell, rain, area, seaLevel } = grid; // area: sphere area per cell (1 by default)
  const n = N * N;
  const sea = seaLevel - 1;
  const parent = new Int32Array(n).fill(-2);
  const fill = new Int32Array(n);
  const order = new Int32Array(n);
  const heap = new Heap(n + 8);
  let popped = 0;
  for (let k = 0; k < n; k++) {
    const i = k % N;
    const j = (k / N) | 0;
    if (seaCell[k] || i === 0 || j === 0 || i === N - 1 || j === N - 1) {
      parent[k] = SEA_PARENT;
      fill[k] = Math.max(top[k], sea);
      heap.push(fill[k], k);
    }
  }
  while (heap.n > 0) {
    const k = heap.pop();
    order[popped++] = k;
    const i = k % N;
    const j = (k / N) | 0;
    for (let dj = -1; dj <= 1; dj++) {
      for (let di = -1; di <= 1; di++) {
        if (!di && !dj) continue;
        const a = i + di;
        const b = j + dj;
        if (a < 0 || b < 0 || a >= N || b >= N) continue;
        const nb = b * N + a;
        if (parent[nb] !== -2) continue;
        parent[nb] = k;
        fill[nb] = Math.max(top[nb], fill[k]);
        heap.push(fill[nb], nb);
      }
    }
  }

  const acc = new Float32Array(n);
  for (let q = popped - 1; q >= 0; q--) {
    const c = order[q];
    if (parent[c] === SEA_PARENT) continue;
    acc[c] += Math.max(DRAIN.dryFloor, rain[c]) * (area ? area[c] : 1);
    acc[parent[c]] += acc[c];
  }

  const inBasin = (k) => fill[k] > top[k] && fill[k] > sea;
  const lake = new Int32Array(n).fill(DRY);
  const basin = new Int32Array(n).fill(-1);
  const sealedBasin = new Uint8Array(n);
  let lakes = 0;
  const queue = new Int32Array(n);
  for (let s = 0; s < n; s++) {
    if (basin[s] >= 0 || !inBasin(s)) continue;
    let qh = 0;
    let qt = 0;
    queue[qt++] = s;
    basin[s] = s;
    let floor = Infinity;
    let brim = -Infinity;
    let wet = false;
    let fed = false;
    const cells = [];
    while (qh < qt) {
      const k = queue[qh++];
      cells.push(k);
      floor = Math.min(floor, top[k]);
      brim = Math.max(brim, fill[k]);
      wet ||= water[k] === 1;
      fed ||= acc[k] >= DRAIN.streamArea;
      const i = k % N;
      const j = (k / N) | 0;
      for (let dj = -1; dj <= 1; dj++) {
        for (let di = -1; di <= 1; di++) {
          const a = i + di;
          const b = j + dj;
          if ((!di && !dj) || a < 0 || b < 0 || a >= N || b >= N) continue;
          const nb = b * N + a;
          if (basin[nb] < 0 && inBasin(nb)) {
            basin[nb] = s;
            queue[qt++] = nb;
          }
        }
      }
    }
    let lv;
    let sealed = false;
    if (wet) {
      lv = sea; // sea-level water shut in by land keeps its level and drains under the land
      sealed = true;
    } else if (!fed && (brim - floor < DRAIN.lakeDepth || cells.length < DRAIN.lakeCells)) {
      continue;
    } else {
      lv = Math.min(brim, floor + DRAIN.lakeMaxDepth);
      if (cells.length > DRAIN.lakeMaxCells) {
        const tops = cells.map((k) => top[k]).sort((a, b) => a - b);
        lv = Math.min(lv, tops[DRAIN.lakeMaxCells]);
      }
      lv = Math.max(lv, floor + 1);
      sealed = lv < brim;
    }
    lakes++;
    for (const k of cells) {
      lake[k] = lv;
      if (sealed) sealedBasin[k] = 1;
    }
  }

  const flooded = (k) => lake[k] !== DRY && (top[k] < lake[k] || water[k] === 1);
  const heads = oneOutlet(N, parent, order, popped, basin, flooded);
  acc.fill(0);
  for (const c of heads) {
    if (parent[c] === SEA_PARENT) continue;
    acc[c] += Math.max(DRAIN.dryFloor, rain[c]) * (area ? area[c] : 1);
    acc[parent[c]] += acc[c];
  }

  // Water tops, from the heads down: a stream never rises downstream.
  const level = new Int32Array(n).fill(DRY);
  const inflow = new Int32Array(n).fill(DRY);
  const fedCell = new Uint8Array(n);
  const kind = new Uint8Array(n); // 0 dry, 1 sea, 2 lake, 3 stream, 4 buried stream
  const stats = { streams: 0, lakes, lakeCells: 0, buried: 0 };
  for (const c of heads) {
    if (parent[c] === SEA_PARENT || fill[c] <= sea) {
      if (top[c] < seaLevel) kind[c] = 1;
      continue;
    }
    const stream = acc[c] >= DRAIN.streamArea;
    const flooded = lake[c] !== DRY && (top[c] < lake[c] || water[c] === 1);
    if (!stream && !flooded && !fedCell[c]) continue;
    const t = Math.min(fill[c], lake[c], inflow[c]);
    level[c] = t;
    if (flooded) {
      kind[c] = 2;
      stats.lakeCells++;
    } else if (top[c] - t > DRAIN.tunnelCover) {
      kind[c] = 4;
      stats.buried++;
    } else {
      kind[c] = 3;
      if (stream) stats.streams++;
    }
    const p = parent[c];
    inflow[p] = Math.min(inflow[p], t);
    fedCell[p] = 1;
  }
  return { parent, fill, acc, level, lake, kind, sealedBasin, stats };
}

/**
 * Gives every lake one outlet. The flood crosses a filled basin in straight first-in first-out lines to its spill, so
 * left alone each cell on a lake's spill side starts its own line, and a lake that stands below its brim (capped deep
 * or wide) pours out as a sheet of parallel streams. Instead: each pool drains out at the cell the flood reached
 * first; the way from there to the spill keeps the flood's parents; the pool's other cells run to that outlet; and
 * the basin's dry ground runs down into the pool. Re-points `parent` in place and returns the cells with every cell
 * before its parent (heads first), for the passes that gather downstream.
 */
function oneOutlet(N, parent, order, popped, basin, flooded) {
  const n = N * N;
  const rank = new Int32Array(n).fill(-1);
  for (let q = 0; q < popped; q++) rank[order[q]] = q;
  const pool = new Int32Array(n).fill(-1); // the pool's outlet, for flooded cells
  const keep = new Uint8Array(n);
  const queue = new Int32Array(n);
  const near = (k, visit) => {
    const i = k % N;
    const j = (k / N) | 0;
    for (let dj = -1; dj <= 1; dj++) {
      for (let di = -1; di <= 1; di++) {
        const a = i + di;
        const b = j + dj;
        if ((di || dj) && a >= 0 && b >= 0 && a < N && b < N) visit(b * N + a);
      }
    }
  };
  for (let s = 0; s < n; s++) {
    if (pool[s] >= 0 || !flooded(s) || rank[s] < 0) continue;
    // the pool's cells, then its outlet: the one the flood reached first
    let qt = 0;
    queue[qt++] = s;
    pool[s] = s;
    for (let qh = 0; qh < qt; qh++) {
      near(queue[qh], (nb) => {
        if (pool[nb] < 0 && flooded(nb) && rank[nb] >= 0) {
          pool[nb] = s;
          queue[qt++] = nb;
        }
      });
    }
    let out = s;
    for (let q = 0; q < qt; q++) if (rank[queue[q]] < rank[out]) out = queue[q];
    // the way out keeps its parents all the way to the next pool or the sea (stopping at the basin's edge let a way
    // that steps out and back in loop, #1579); the pool runs to the outlet
    for (let p = parent[out]; p >= 0 && !flooded(p) && !keep[p]; p = parent[p]) keep[p] = 1;
    for (let q = 0; q < qt; q++) pool[queue[q]] = -1;
    let h = 0;
    let t = 0;
    queue[t++] = out;
    pool[out] = out;
    while (h < t) {
      const k = queue[h++];
      near(k, (nb) => {
        if (pool[nb] < 0 && flooded(nb) && rank[nb] >= 0) {
          pool[nb] = out;
          parent[nb] = k;
          queue[t++] = nb;
        }
      });
    }
  }
  // the basin's dry ground runs down into its pool, nearest first
  const seen = new Uint8Array(n);
  let t = 0;
  for (let k = 0; k < n; k++) {
    if (pool[k] >= 0) {
      seen[k] = 1;
      queue[t++] = k;
    }
  }
  for (let h = 0; h < t; h++) {
    const k = queue[h];
    near(k, (nb) => {
      if (seen[nb] || keep[nb] || basin[nb] !== basin[k] || rank[nb] < 0) return;
      seen[nb] = 1;
      parent[nb] = k;
      queue[t++] = nb;
    });
  }
  // heads first: a cell once all that drains into it is placed
  const kids = new Int32Array(n);
  for (let q = 0; q < popped; q++) {
    const p = parent[order[q]];
    if (p >= 0) kids[p]++;
  }
  const heads = new Int32Array(popped);
  let m = 0;
  for (let q = 0; q < popped; q++) if (kids[order[q]] === 0) heads[m++] = order[q];
  for (let q = 0; q < m; q++) {
    const p = parent[heads[q]];
    if (p >= 0 && --kids[p] === 0) heads[m++] = p;
  }
  return heads;
}

/** A stream's half width in blocks for its catchment (cells of full rain). */
export const halfWidth = (acc) =>
  Math.min(DRAIN.maxHalf, DRAIN.minHalf + DRAIN.widthScale * Math.sqrt(Math.max(0, acc) / DRAIN.widthArea));
