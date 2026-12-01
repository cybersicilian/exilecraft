// Builds one seed's overworld on a 640 x 640 map grid out to the pole (about 31 blocks a cell), every column read at
// the sphere point it stands for, then the water, regions, settlements, roads and landmarks on top of it. The grid's
// metric frame carries the sphere's true lengths and areas (sphere.js), so every placer measures on the ball.
import { makeRings, RINGS, BEYOND, LAND_R, EXTENT } from './rings.js';
import { toSphere, metricFrame } from './sphere.js';
import { makeTerrain, placeAnchors, pickFamily, oceanKind, FAMILIES, SEA, MOUNTAIN_Y } from './terrain.js';
import { solveDrainage } from './drainage.js';
import { buildSites } from './sites.js';

export const N = 640;
export const STEP = (2 * EXTENT) / N;
export const PIT_FILL = Number(globalThis.PIT_FILL ?? 10);

const tick = () => new Promise((r) => setTimeout(r, 0));

/** Grid index of a block position, or -1 outside the square. */
export function gridIndex(x, z) {
  const i = Math.floor((x + EXTENT) / STEP);
  const j = Math.floor((z + EXTENT) / STEP);
  return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
}

/** Block position of a grid cell's centre. */
export const cellPos = (k) => [-EXTENT + ((k % N) + 0.5) * STEP, -EXTENT + (((k / N) | 0) + 0.5) * STEP];

export async function buildWorld(seed, progress = () => {}) {
  const t0 = performance.now();
  const rings = makeRings(seed);
  const terrain = makeTerrain(seed);
  progress('Siting anchor cells for gating biomes');
  await tick();
  const anchors = placeAnchors(rings, terrain);
  const frame = metricFrame(N, STEP, EXTENT);

  const n = N * N;
  const top = new Int16Array(n);
  const ring = new Uint8Array(n);
  const cell = new Int32Array(n);
  const fam = new Int16Array(n);
  const swapped = new Uint8Array(n);
  const T = new Float32Array(n);
  const H = new Float32Array(n);
  const water = new Uint8Array(n);
  const seaCell = new Uint8Array(n);
  const ocean = new Array(n);

  for (let j = 0; j < N; j++) {
    if (j % 40 === 0) {
      progress(`Reading terrain and rings, row ${j} of ${N}`);
      await tick();
    }
    for (let i = 0; i < N; i++) {
      const k = j * N + i;
      const x = -EXTENT + (i + 0.5) * STEP;
      const z = -EXTENT + (j + 0.5) * STEP;
      const r = Math.hypot(x, z);
      if (r > EXTENT) {
        // past the pole the map is the far side again (GlobeMap.overPole): open sea, not generated twice
        top[k] = SEA - 40;
        ring[k] = BEYOND;
        cell[k] = -1;
        water[k] = 1;
        seaCell[k] = 1;
        fam[k] = -1;
        ocean[k] = 'boundary';
        continue;
      }
      const p = toSphere(x, z);
      const y = Math.round(terrain.heightAt(p, r));
      const id = r >= LAND_R ? -1 : rings.cellAt(x, z);
      const rk = id < 0 ? BEYOND : rings.ringOf(id);
      const [t, h] = terrain.climateAt(p, y);
      top[k] = y;
      ring[k] = rk;
      cell[k] = id;
      T[k] = t;
      H[k] = h;
      seaCell[k] = r >= LAND_R ? 1 : 0;
      if (y < SEA) {
        water[k] = 1;
        fam[k] = -1;
        ocean[k] = oceanKind(t, y, r);
        continue;
      }
      const high = y >= MOUNTAIN_Y;
      const anchor = anchors.get(id);
      if (anchor && FAMILIES[anchor.family].high === high && rk < BEYOND) {
        fam[k] = anchor.family;
      } else {
        const p = pickFamily(t, h, high, Math.min(rk, RINGS.length - 1));
        fam[k] = p.family;
        swapped[k] = p.swapped ? 1 : 0;
      }
    }
  }

  // Beaches: low land touching open water.
  const beach = new Uint8Array(n);
  for (let k = 0; k < n; k++) {
    if (water[k] || top[k] > SEA + 2) continue;
    const i = k % N;
    const j = (k / N) | 0;
    if ((i > 0 && water[k - 1]) || (i < N - 1 && water[k + 1]) || (j > 0 && water[k - N]) || (j < N - 1 && water[k + N])) beach[k] = 1;
  }

  progress('Flooding from the Boundary Seas: streams, lakes and buried runs');
  await tick();
  // Value noise leaves far more closed pits than Tectonic's carved terrain, so the stand-in's shallow pits are filled
  // first (PIT_FILL blocks or less); the plan then runs on that ground with the pack's own rules.
  // A cell's rain counts the ball it stands for (frame.k), so a catchment near the rim isn't swollen by the map.
  const pre = solveDrainage({ N, top, water, seaCell, rain: H, area: frame.k, seaLevel: SEA });
  for (let k = 0; k < n; k++) {
    const depth = pre.fill[k] - top[k];
    if (!water[k] && depth > 0 && depth <= PIT_FILL) top[k] = pre.fill[k];
  }
  const drain = solveDrainage({ N, top, water, seaCell, rain: H, area: frame.k, seaLevel: SEA });

  const world = { seed, rings, terrain, anchors, N, STEP, frame, top, ring, cell, fam, swapped, T, H, water, seaCell, ocean, beach, drain };
  progress('Growing regions, siting settlements, laying Via Romana and landmarks');
  await tick();
  world.sites = buildSites(world);
  world.ms = Math.round(performance.now() - t0);
  return world;
}

/** Everything known about the column under a block position. */
export function sample(world, x, z) {
  const k = gridIndex(x, z);
  if (k < 0) return null;
  const r = Math.hypot(x, z);
  const { top, ring, fam, water, ocean, beach, drain, sites, T, H } = world;
  let biome;
  if (water[k]) biome = r >= LAND_R ? 'Boundary Seas' : ocean[k] === 'deep' ? 'Deep ocean' : 'Ocean';
  else if (beach[k]) biome = 'Beach';
  else biome = FAMILIES[fam[k]].name;
  const kinds = ['', 'sea', 'lake', 'stream', 'stream (underground)'];
  const region = sites.regionAt(k);
  return {
    k,
    x,
    z,
    r,
    y: top[k],
    ring: ring[k],
    biome,
    swapped: !!world.swapped[k],
    water: kinds[drain.kind[k]] || (water[k] ? 'sea' : ''),
    catchment: drain.acc[k],
    region,
    T: T[k],
    H: H[k],
  };
}
