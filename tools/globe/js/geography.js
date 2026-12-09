// Named geography (docs/worldgen.md "Named geography"): regions grown over the terrain from uneven sites
// (geo/RegionGrowth, geo/RegionClaims), then rivers and lakes named on the drainage plan.
import { ihash, valueNoise } from './hash.js';
import { BEYOND, LAND_R, EXTENT } from './rings.js';
import { areaScale, arc } from './sphere.js';
import { FAMILIES, SEA } from './terrain.js';
import { DRAIN } from './drainage.js';
import { FloatHeap } from './heap.js';
import { makeNamer } from './names.js';

const SLOT = 480; // sites stand in slots 480 apart, three by three to a block
const TILE_CELLS = 3; // the claim spreads over 96-block tiles (3 drainage cells)
const REACH = 2400 / 96; // a Dijkstra to 2,400 blocks, in tile steps
const KIND_COST = { downs: 1, waste: 1, fells: 1.3, wood: 1.5, snow: 1.5, marsh: 1.6, range: 2, water: 1 };
const REGION_KINDS = ['sea', 'coast', 'range', 'fells', 'snowfield', 'waste', 'marsh', 'vale', 'wood', 'hills', 'downs'];

/**
 * Uneven sites: each block keeps one slot for certain, the rest fill by a slow seeded density field. On the sphere a
 * slot r out stands for areaScale(r) of the ball it would at the Foundry, so it is kept with that chance: sites stand
 * as thick on the ball everywhere.
 */
function placeSites(world, s) {
  const { N, STEP, top, ring } = world;
  const at = (x, z) => {
    const i = Math.floor((x + EXTENT) / STEP);
    const j = Math.floor((z + EXTENT) / STEP);
    return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
  };
  const sites = [];
  const B = SLOT * 3;
  const nb = Math.ceil(EXTENT / B);
  for (let bx = -nb; bx < nb; bx++) {
    for (let bz = -nb; bz < nb; bz++) {
      const certain = Math.floor(ihash(s, bx, bz, 8200) * 9);
      const density = 0.07 + 0.19 * (0.5 + 0.5 * valueNoise(s, bx * B, bz * B, 5200, 8300));
      for (let slot = 0; slot < 9; slot++) {
        if (slot !== certain && ihash(s, bx * 9 + slot, bz, 8400) >= density) continue;
        const ox = bx * 3 + (slot % 3);
        const oz = bz * 3 + Math.floor(slot / 3);
        let x = (ox + 0.5) * SLOT + (ihash(s, ox, oz, 8500) - 0.5) * 0.7 * SLOT;
        let z = (oz + 0.5) * SLOT + (ihash(s, ox, oz, 8600) - 0.5) * 0.7 * SLOT;
        if (Math.hypot(x, z) >= LAND_R) continue;
        if (ihash(s, ox, oz, 8650) >= areaScale(Math.hypot(x, z))) continue;
        let k = at(x, z);
        if (k < 0) continue;
        if (top[k] < SEA) {
          // step onto dry ground when the slot has any
          let best = null;
          for (let a = -2; a <= 2; a++) {
            for (let b = -2; b <= 2; b++) {
              const px = (ox + 0.5 + a * 0.2) * SLOT;
              const pz = (oz + 0.5 + b * 0.2) * SLOT;
              const pk = at(px, pz);
              if (pk >= 0 && top[pk] >= SEA && (!best || Math.hypot(px - x, pz - z) < best.d)) best = { x: px, z: pz, k: pk, d: Math.hypot(px - x, pz - z) };
            }
          }
          if (best) ({ x, z, k } = best);
        }
        if (ring[k] >= BEYOND) continue;
        sites.push({ id: sites.length, x, z, k, ring: ring[k], weight: 0.75 + 0.6 * ihash(s, ox, oz, 8700) });
      }
    }
  }
  return sites;
}

/** Grows every site's claim over the tile grid and returns the owning site per drainage cell. */
function growRegions(world, s, sites) {
  const { N, STEP, top, ring, water, fam, drain } = world;
  const TN = Math.ceil(N / TILE_CELLS);
  const tn = TN * TN;
  const tRing = new Uint8Array(tn);
  const tY = new Float32Array(tn);
  const tWater = new Uint8Array(tn);
  const tCost = new Float32Array(tn);
  const tLen = new Float32Array(tn * 9); // true length of each step out of a tile, in tile widths
  const TS = STEP * TILE_CELLS;
  for (let tj = 0; tj < TN; tj++) {
    for (let ti = 0; ti < TN; ti++) {
      const t = tj * TN + ti;
      const kc = Math.min(N - 1, tj * TILE_CELLS + 1) * N + Math.min(N - 1, ti * TILE_CELLS + 1);
      tRing[t] = ring[kc];
      tY[t] = Math.max(top[kc], SEA);
      let wet = water[kc] || drain.kind[kc] === 2;
      for (let a = 0; a < TILE_CELLS && !wet; a++) {
        for (let b = 0; b < TILE_CELLS; b++) {
          const k = Math.min(N - 1, tj * TILE_CELLS + b) * N + Math.min(N - 1, ti * TILE_CELLS + a);
          if (drain.kind[k] === 3 && drain.acc[k] >= 6 * DRAIN.widthArea) wet = true;
        }
      }
      tWater[t] = wet ? 1 : 0;
      const kind = wet || fam[kc] < 0 ? 'water' : FAMILIES[fam[kc]].kind;
      const x = -EXTENT + (ti + 0.5) * TS;
      const z = -EXTENT + (tj + 0.5) * TS;
      tCost[t] = (KIND_COST[kind] || 1) * (1 + 0.5 * (0.5 + 0.5 * valueNoise(s, x, z, 420, 8800)));
      const kc0 = Math.min(N - 1, tj * TILE_CELLS + 1) * N + Math.min(N - 1, ti * TILE_CELLS + 1);
      for (let d = 0; d < 9; d++) tLen[t * 9 + d] = world.frame.len(kc0, (d % 3) - 1, ((d / 3) | 0) - 1) / STEP;
    }
  }
  const tileOf = (x, z) => {
    const ti = Math.min(TN - 1, Math.max(0, Math.floor((x + EXTENT) / TS)));
    const tj = Math.min(TN - 1, Math.max(0, Math.floor((z + EXTENT) / TS)));
    return tj * TN + ti;
  };

  const best = new Float64Array(tn).fill(Infinity);
  const owner = new Int32Array(tn).fill(-1);
  const heap = new FloatHeap(tn);
  for (const site of sites) {
    const t = tileOf(site.x, site.z);
    if (best[t] > 0) {
      best[t] = 0;
      owner[t] = site.id;
      heap.push(0, t);
    }
  }
  while (heap.n > 0) {
    const d0 = heap.peek();
    const a = heap.pop();
    if (d0 > best[a]) continue;
    const site = sites[owner[a]];
    const ai = a % TN;
    const aj = (a / TN) | 0;
    for (let dj = -1; dj <= 1; dj++) {
      for (let di = -1; di <= 1; di++) {
        if (!di && !dj) continue;
        const bi = ai + di;
        const bj = aj + dj;
        if (bi < 0 || bj < 0 || bi >= TN || bj >= TN) continue;
        const b = bj * TN + bi;
        if (tRing[b] !== site.ring) continue; // a region never crosses a ring
        const len = Math.max(0.05, tLen[a * 9 + (dj + 1) * 3 + (di + 1)]); // on the ball, in tile widths
        let c = tCost[b];
        const slope = Math.abs(tY[b] - tY[a]) / (96 * len);
        if (slope > 0.15) c += (slope - 0.15) * 30;
        if (tWater[b] && !tWater[a]) c += 16;
        else if (!tWater[b] && tWater[a]) c += 32;
        c *= len;
        const nd = best[a] + c / site.weight;
        if (nd > REACH || nd >= best[b]) continue;
        best[b] = nd;
        owner[b] = site.id;
        heap.push(nd, b);
      }
    }
  }

  // A ring-layout cell joins the site that claims its centre most cheaply (else the nearest site of its ring).
  const byRing = new Map();
  for (const site of sites) {
    if (!byRing.has(site.ring)) byRing.set(site.ring, []);
    byRing.get(site.ring).push(site);
  }
  const nearest = (x, z, rk) => {
    let bestSite = -1;
    let bd = Infinity;
    for (const site of byRing.get(rk) || []) {
      const d = arc(site.x, site.z, x, z);
      if (d < bd) {
        bd = d;
        bestSite = site.id;
      }
    }
    return bestSite;
  };
  const cellOwner = new Map();
  const n = N * N;
  for (let k = 0; k < n; k++) {
    if (ring[k] >= BEYOND || cellOwner.has(world.cell[k])) continue;
    const id = world.cell[k];
    const [x, z] = world.rings.centre(id);
    const t = tileOf(x, z);
    const o = owner[t];
    cellOwner.set(id, o >= 0 && sites[o].ring === ring[k] ? o : nearest(x, z, ring[k]));
  }
  keepWhole(world, sites, cellOwner);
  const regionOf = new Int32Array(n).fill(-1);
  for (let k = 0; k < n; k++) if (ring[k] < BEYOND) regionOf[k] = cellOwner.get(world.cell[k]);
  return regionOf;
}

/** RegionClaims: a site keeps the run of its cells holding its own; a stray run goes whole to the neighbour it touches most. */
function keepWhole(world, sites, cellOwner) {
  const { N, cell, ring } = world;
  const adj = new Map();
  const link = (a, b) => {
    if (!adj.has(a)) adj.set(a, new Map());
    adj.get(a).set(b, (adj.get(a).get(b) || 0) + 1);
  };
  for (let j = 0; j < N; j++) {
    for (let i = 0; i < N; i++) {
      const k = j * N + i;
      if (ring[k] >= BEYOND) continue;
      for (const nk of [i + 1 < N ? k + 1 : -1, j + 1 < N ? k + N : -1]) {
        if (nk < 0 || cell[nk] === cell[k] || ring[nk] !== ring[k]) continue;
        link(cell[k], cell[nk]);
        link(cell[nk], cell[k]);
      }
    }
  }
  const cellsOf = new Map();
  for (const [c, o] of cellOwner) {
    if (!cellsOf.has(o)) cellsOf.set(o, []);
    cellsOf.get(o).push(c);
  }
  const homeCell = new Map(sites.map((s) => [s.id, cell[s.k]]));
  for (const [o, cells] of cellsOf) {
    const seen = new Set();
    const runs = [];
    for (const c0 of cells) {
      if (seen.has(c0)) continue;
      const run = [c0];
      seen.add(c0);
      for (let q = 0; q < run.length; q++) {
        for (const nb of (adj.get(run[q]) || new Map()).keys()) {
          if (!seen.has(nb) && cellOwner.get(nb) === o) {
            seen.add(nb);
            run.push(nb);
          }
        }
      }
      runs.push(run);
    }
    if (runs.length < 2) continue;
    const home = runs.find((r) => r.includes(homeCell.get(o))) || runs.reduce((a, b) => (b.length > a.length ? b : a));
    for (const run of runs) {
      if (run === home) continue;
      const touch = new Map();
      for (const c of run) {
        for (const [nb, w] of adj.get(c) || new Map()) {
          const other = cellOwner.get(nb);
          if (other !== undefined && other !== o) touch.set(other, (touch.get(other) || 0) + w);
        }
      }
      let to = -1;
      let tw = 0;
      for (const [other, w] of touch) {
        if (w > tw) {
          tw = w;
          to = other;
        }
      }
      if (to >= 0) for (const c of run) cellOwner.set(c, to);
    }
  }
}

/** Reads each region's kind from probes over its own cells and names it in its ring's voice. */
function describeRegions(world, sites, regionOf, namer) {
  const { N, STEP, top, water, fam, drain } = world;
  const R = sites.length;
  const count = new Float64Array(R);
  const wet = new Float64Array(R);
  const sumY = new Float64Array(R);
  const sx = new Float64Array(R);
  const sz = new Float64Array(R);
  const maxY = new Float64Array(R).fill(-1);
  const peakK = new Int32Array(R).fill(-1);
  const river = new Uint8Array(R);
  const highN = new Float64Array(R);
  const kinds = sites.map(() => ({}));
  const n = N * N;
  for (let k = 0; k < n; k++) {
    const r = regionOf[k];
    if (r < 0) continue;
    count[r]++;
    sx[r] += k % N;
    sz[r] += (k / N) | 0;
    if (water[k] || drain.kind[k] === 2) {
      wet[r]++;
      continue;
    }
    sumY[r] += top[k];
    if (top[k] >= 150) highN[r]++;
    if (top[k] > maxY[r]) {
      maxY[r] = top[k];
      peakK[r] = k;
    }
    if (drain.kind[k] === 3 && drain.acc[k] >= 8 * DRAIN.widthArea) river[r] = 1;
    const kd = FAMILIES[fam[k]].kind;
    kinds[r][kd] = (kinds[r][kd] || 0) + 1;
  }
  const pos = (k) => [-EXTENT + ((k % N) + 0.5) * STEP, -EXTENT + (((k / N) | 0) + 0.5) * STEP];
  const regions = sites.map((site, r) => {
    if (!count[r]) return null;
    const land = count[r] - wet[r];
    const wf = wet[r] / count[r];
    const meanY = land ? sumY[r] / land : SEA;
    let dom = 'downs';
    let domN = 0;
    for (const [kd, c] of Object.entries(kinds[r])) {
      if (c > domN) {
        domN = c;
        dom = kd;
      }
    }
    const share = land ? domN / land : 0;
    const highShare = land ? highN[r] / land : 0;
    const woodShare = land ? (kinds[r].wood || 0) / land : 0;
    // As geo/RegionKind.classify: fells only on high, open ground (a wooded height is a forest, a river cut a vale);
    // rolling ground that is not high is hills (Ian, 2026-12-04: too many places were named Fells).
    let kind;
    if (wf >= 0.6) kind = 'sea';
    else if (wf >= 0.25) kind = 'coast';
    else if (highShare >= 0.4 || meanY >= 165) kind = 'range';
    else if (dom === 'snow' && share >= 0.4) kind = 'snowfield';
    else if (dom === 'waste' && share >= 0.4) kind = 'waste';
    else if (dom === 'marsh' && share >= 0.4) kind = 'marsh';
    else if (highShare >= 0.15 || meanY >= 110) kind = woodShare >= 0.45 ? 'wood' : river[r] ? 'vale' : 'fells';
    else if (river[r]) kind = 'vale';
    else if (dom === 'wood') kind = 'wood';
    else if (dom === 'fells' && share >= 0.4) kind = 'hills';
    else kind = 'downs';
    const voice = namer.voiceFor(site.ring, Math.round(site.x), Math.round(site.z));
    const { name, stem } = namer.name(voice, kind, Math.round(site.x), Math.round(site.z));
    const ci = Math.round(sx[r] / count[r]);
    const cj = Math.round(sz[r] / count[r]);
    const label = pos(cj * N + ci);
    let peak = null;
    if (maxY[r] >= 150 && peakK[r] >= 0) {
      const [px, pz] = pos(peakK[r]);
      peak = { name: namer.name(voice, 'peak', Math.round(px), Math.round(pz)).name, x: px, z: pz, y: maxY[r] };
    }
    return { id: r, name, stem, kind, voice, ring: site.ring, x: site.x, z: site.z, cells: count[r], label, peak };
  });
  return regions;
}

/** Rivers: each named run follows its biggest feeder upstream from where it joins a bigger water. */
function nameRivers(world, namer) {
  const { N, STEP, ring, drain } = world;
  const { kind, acc, parent } = drain;
  const n = N * N;
  const isStream = (k) => kind[k] === 3 || kind[k] === 4;
  const mainUp = new Int32Array(n).fill(-1);
  const upAcc = new Float32Array(n);
  const cand = [];
  for (let c = 0; c < n; c++) {
    if (!isStream(c)) continue;
    const p = parent[c];
    if (p >= 0 && isStream(p) && acc[c] > upAcc[p]) {
      upAcc[p] = acc[c];
      mainUp[p] = c;
    }
    if (acc[c] >= 6 * DRAIN.widthArea) cand.push(c);
  }
  cand.sort((a, b) => acc[b] - acc[a]);
  const riverOf = new Int32Array(n).fill(-1);
  const rivers = [];
  const pos = (k) => [-EXTENT + ((k % N) + 0.5) * STEP, -EXTENT + (((k / N) | 0) + 0.5) * STEP];
  for (const mouth of cand) {
    if (riverOf[mouth] >= 0) continue;
    const id = rivers.length;
    const run = [];
    for (let c = mouth; c >= 0 && riverOf[c] < 0; c = mainUp[c]) {
      riverOf[c] = id;
      run.push(c);
    }
    const source = run[run.length - 1];
    const [sx, sz] = pos(source);
    const voice = namer.voiceFor(Math.min(ring[source], BEYOND), Math.round(sx), Math.round(sz));
    const { name, stem } = namer.name(voice, 'river', Math.round(sx), Math.round(sz));
    let length = 0; // along the ball
    for (let q = 1; q < run.length; q++) {
      const di = (run[q] % N) - (run[q - 1] % N);
      const dj = ((run[q] / N) | 0) - ((run[q - 1] / N) | 0);
      length += world.frame.len(run[q - 1], di, dj);
    }
    rivers.push({ id, name, stem, mouth, source, length: Math.max(STEP, length), acc: acc[mouth], label: pos(run[run.length >> 1]) });
  }
  return { rivers, riverOf };
}

/** Lakes: each closed run of still water, named; a sealed basin drains under the land. */
function nameLakes(world, namer) {
  const { N, STEP, ring, drain } = world;
  const n = N * N;
  const lakeOf = new Int32Array(n).fill(-1);
  const lakes = [];
  const queue = new Int32Array(n);
  for (let s0 = 0; s0 < n; s0++) {
    if (drain.kind[s0] !== 2 || lakeOf[s0] >= 0) continue;
    const id = lakes.length;
    let qh = 0;
    let qt = 0;
    queue[qt++] = s0;
    lakeOf[s0] = id;
    let sx = 0;
    let sz = 0;
    let sealed = false;
    while (qh < qt) {
      const k = queue[qh++];
      sx += k % N;
      sz += (k / N) | 0;
      sealed ||= drain.sealedBasin[k] === 1;
      const i = k % N;
      const j = (k / N) | 0;
      for (let dj = -1; dj <= 1; dj++) {
        for (let di = -1; di <= 1; di++) {
          const a = i + di;
          const b = j + dj;
          if (a < 0 || b < 0 || a >= N || b >= N) continue;
          const nb = b * N + a;
          if (drain.kind[nb] === 2 && lakeOf[nb] < 0) {
            lakeOf[nb] = id;
            queue[qt++] = nb;
          }
        }
      }
    }
    const x = -EXTENT + (sx / qt + 0.5) * STEP;
    const z = -EXTENT + (sz / qt + 0.5) * STEP;
    const voice = namer.voiceFor(Math.min(ring[s0], BEYOND), Math.round(x), Math.round(z));
    const { name, stem } = namer.name(voice, 'lake', Math.round(x), Math.round(z));
    lakes.push({ id, name, stem, x, z, cells: qt, sealed, level: drain.level[s0] });
  }
  return { lakes, lakeOf };
}

export function buildGeography(world) {
  const s = world.terrain.s;
  const namer = makeNamer(s);
  const sites = placeSites(world, s);
  const regionOf = growRegions(world, s, sites);
  const regions = describeRegions(world, sites, regionOf, namer);
  const { rivers, riverOf } = nameRivers(world, namer);
  const { lakes, lakeOf } = nameLakes(world, namer);
  const live = regions.filter(Boolean);
  return { namer, sites, regions, live, regionOf, rivers, riverOf, lakes, lakeOf, kinds: REGION_KINDS };
}
