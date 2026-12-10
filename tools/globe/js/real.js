// The globe's world, from a world-map export: the real generator's samples (biome, surface height, region, ring)
// read onto the globe's map grid over [-POLE, POLE], the Foundry at the centre and the rim the south pole. Each cell
// takes the export sample nearest its centre, so every value shown is one the game produced. Past the export's square
// (round the pole) is the open Boundary Seas. The places, named geography and lower layers come from version 2, and
// the pack's own streams and lakes from the drainage plan's `water` grid and `drainage` cells (#1627).
import { POLE, metricFrame } from './sphere.js';

export const N = 1024;
export const STEP = (2 * POLE) / N;
/** Ring grid values: an index into the export's rings, BEYOND past the land's circle, NONE where nothing was sampled. */
export const BEYOND = 5;
export const NONE = 255;

/** Each ring's acts, its last act, and its wash (data/exile_wilderness/rings/overworld.json; colours the globe's). */
export const RING_STYLE = {
  wake: { acts: '0', act: 0, color: [238, 214, 160] },
  settling: { acts: '1–2', act: 2, color: [140, 190, 110] },
  frontier: { acts: '3–4', act: 4, color: [70, 140, 90] },
  hardlands: { acts: '5–6', act: 6, color: [120, 140, 170] },
  outlands: { acts: '7–9', act: 9, color: [170, 100, 140] },
};

/**
 * The globe's water codes: open sea, a river or stream, a lake, a stream run underground. An export with the drainage
 * plan's `water` grid (#1627) gives all four; an older one only the sea and the River biome (as RIVER).
 */
export const WATER = { DRY: 0, SEA: 1, RIVER: 2, LAKE: 3, BURIED: 4 };
/** The export's water codes (0 dry, 1 sea, 2 lake, 3 stream, 4 buried; docs/worldmap.md) as the globe's. */
const FROM_EXPORT = [WATER.DRY, WATER.SEA, WATER.LAKE, WATER.RIVER, WATER.BURIED];
/** Open water inland, drawn and revealed with the rivers: a river, a stream or a lake. */
export const inland = (w) => w === WATER.RIVER || w === WATER.LAKE;
/** The neighbour each drainage `down` code (1 to 8) points to, as [di, dj] (docs/worldmap.md). */
const DOWN = [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]];

const tick = () => new Promise((r) => setTimeout(r, 0));
const cap = (s) => s.charAt(0).toUpperCase() + s.slice(1);

/** Grid index of a block position, or -1 outside the square. */
export function gridIndex(x, z) {
  const i = Math.floor((x + POLE) / STEP);
  const j = Math.floor((z + POLE) / STEP);
  return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
}

/** Block position of a grid cell's centre. */
export const cellPos = (k) => [-POLE + ((k % N) + 0.5) * STEP, -POLE + (((k / N) | 0) + 0.5) * STEP];

/** The export sample nearest a block position on a grid {size, step, origin}, or -1 off it. */
function nearest(G, x, z) {
  const i = Math.round((x - G.origin) / G.step);
  const j = Math.round((z - G.origin) / G.step);
  return i < 0 || j < 0 || i >= G.size || j >= G.size ? -1 : j * G.size + i;
}

/** The places as records: each site's kind and layer (settlement, landmark or structure), and the founded towns. */
function readPlaces(ex) {
  const P = ex.places;
  if (!P) return { sites: [], towns: [], kinds: [] };
  const sites = [];
  for (let q = 0; q + 2 < P.at.length; q += 3) {
    const kind = P.kinds[P.at[q + 2]];
    if (kind) sites.push({ x: P.at[q], z: P.at[q + 1], kind, layer: kind.layer, name: kind.name, r: Math.hypot(P.at[q], P.at[q + 1]) });
  }
  const towns = (P.towns || []).map((t) => ({ ...t, r: Math.hypot(t.x, t.z) }));
  return { sites, towns, kinds: P.kinds };
}

/** The lower layers the export mapped, by the globe's shell id, each with its map grid. */
function readLayers(ex) {
  const out = {};
  for (const L of ex.layers) {
    const id = /undergarden/.test(L.dimension) ? 'undergarden' : /nether/.test(L.dimension) ? 'nether' : /core/.test(L.dimension) ? 'core' : null;
    if (id && L.map >= 0 && ex.maps[L.map]) out[id] = { ...L, grid: ex.maps[L.map] };
  }
  return out;
}

/** Builds the globe's world from a decoded export. */
export async function buildWorld(ex, progress = () => {}) {
  const t0 = performance.now();
  const { grid: G, meta, biomes } = ex;
  const VOID = meta.VOID;
  const sea = meta.seaLevel;
  const n = N * N;
  const biome = new Uint16Array(n).fill(VOID);
  const top = new Int16Array(n).fill(sea - 40);
  const region = new Uint16Array(n).fill(VOID);
  const ring = new Uint8Array(n).fill(NONE);
  const water = new Uint8Array(n); // WATER codes
  const ground = biomes.map((b) => b.ground);
  for (let j = 0; j < N; j++) {
    if (j % 128 === 0) {
      progress(`Reading the export onto the globe, row ${j} of ${N}`);
      await tick();
    }
    for (let i = 0; i < N; i++) {
      const k = j * N + i;
      const x = -POLE + (i + 0.5) * STEP;
      const z = -POLE + (j + 0.5) * STEP;
      const s = Math.hypot(x, z) <= POLE ? nearest(G, x, z) : -1;
      const b = s >= 0 ? G.biome[s] : VOID;
      if (b === VOID) {
        water[k] = 1; // past the export's square: the Boundary Seas round the pole
        ring[k] = BEYOND;
        continue;
      }
      biome[k] = b;
      top[k] = G.height[s];
      region[k] = G.region[s];
      ring[k] = G.ring[s];
      water[k] = G.water ? FROM_EXPORT[G.water[s]] ?? WATER.DRY
        : ground[b] === 'ocean' ? WATER.SEA : ground[b] === 'river' ? WATER.RIVER : WATER.DRY;
    }
  }
  progress('Measuring it on the ball');
  await tick();
  const frame = metricFrame(N, STEP, POLE);
  const places = readPlaces(ex);
  const reach = ex.drainage ? seaReach(ex.drainage, water) : null;
  const world = { ex, meta, biomes, N, STEP, frame, biome, top, region, ring, water, reach, places, layers: readLayers(ex), seaLevel: sea };
  world.stats = measure(world);
  world.ms = Math.round(performance.now() - t0);
  return world;
}

/** Each drainage cell's count of cells to the sea along its `down` links (0 at the sea or off the plan). */
function stepsToSea(D) {
  const n = D.size * D.size;
  const steps = new Int32Array(n).fill(-1);
  const next = (k) => {
    const d = D.down[k];
    if (d === 0 || D.kind[k] === WATER.SEA) return -1;
    const i = (k % D.size) + DOWN[d - 1][0];
    const j = ((k / D.size) | 0) + DOWN[d - 1][1];
    return i < 0 || j < 0 || i >= D.size || j >= D.size ? -1 : j * D.size + i;
  };
  const path = [];
  for (let c = 0; c < n; c++) {
    let k = c;
    while (steps[k] < 0) {
      const p = next(k);
      if (p < 0 || path.length > n) {
        steps[k] = 0;
        break;
      }
      path.push(k);
      k = p;
    }
    let s = steps[k];
    while (path.length) steps[path.pop()] = ++s;
  }
  return steps;
}

/**
 * For each globe cell of inland water, how many drainage cells its water runs before it reaches the sea along the
 * plan's parent links (0 elsewhere), so the reveal runs the rivers in from the sea.
 */
function seaReach(D, water) {
  const steps = stepsToSea(D);
  const out = new Uint16Array(N * N);
  for (let k = 0; k < N * N; k++) {
    if (!inland(water[k])) continue;
    const [x, z] = cellPos(k);
    const i = Math.floor((x - D.origin) / D.cell);
    const j = Math.floor((z - D.origin) / D.cell);
    if (i >= 0 && j >= 0 && i < D.size && j < D.size) out[k] = Math.min(65535, steps[j * D.size + i]);
  }
  return out;
}

/** The export's numbers, each counted on the ball (a cell weighs the sphere area it stands for). */
function measure(world) {
  const { N, biome, top, water, frame, meta, ex } = world;
  let ball = 0;
  let seaA = 0;
  let riverA = 0;
  const land = [];
  const present = new Set();
  for (let k = 0; k < N * N; k++) {
    const [x, z] = cellPos(k);
    if (Math.hypot(x, z) > POLE) continue;
    const a = frame.k[k];
    ball += a;
    if (water[k] === WATER.SEA) seaA += a;
    else {
      if (inland(water[k])) riverA += a;
      land.push(top[k]);
    }
    if (biome[k] !== meta.VOID) present.add(biome[k]);
  }
  land.sort((a, b) => a - b);
  const pct = (p) => (land.length ? land[Math.min(land.length - 1, Math.floor(p * land.length))] : 0);
  const kinds = {};
  for (const r of ex.regions) kinds[r.kind] = (kinds[r.kind] || 0) + 1;
  return { sea: seaA / ball, river: riverA / Math.max(1, ball - seaA), planned: !!ex.grid.water, land: [pct(0.1), pct(0.5), pct(0.9), pct(0.99)], present: present.size, kinds };
}

/** Everything the export says about the column under a block position. */
export function sample(world, x, z) {
  const k = gridIndex(x, z);
  const r = Math.hypot(x, z);
  if (k < 0 || r > POLE) return null;
  const { biomes, ex, meta } = world;
  const b = world.biome[k];
  const rk = world.ring[k];
  const rg = world.region[k];
  const ringRec = rk < ex.rings.length ? ex.rings[rk] : null;
  return {
    k,
    x,
    z,
    r,
    y: world.top[k],
    biome: b === meta.VOID ? null : biomes[b],
    ring: ringRec ? { index: rk, name: cap(ringRec.name), ...(RING_STYLE[ringRec.name] || { acts: '?', act: 0, color: [200, 200, 200] }) } : null,
    beyond: rk === BEYOND,
    region: rg === meta.VOID ? null : ex.regions[rg] || null,
    water: ['', 'sea', 'river', 'lake', 'buried stream'][world.water[k]],
  };
}

/** The lower layer's sample under a point in that layer's own blocks, or null where the export has no map for it. */
export function layerSample(world, shellId, x, z) {
  const L = world.layers[shellId];
  if (!L) return null;
  const s = nearest(L.grid, x, z);
  if (s < 0) return null;
  const b = L.grid.biome[s];
  return { biome: b === world.meta.VOID ? null : world.biomes[b], y: L.grid.height[s], ceiling: L.grid.ceiling };
}
