// Terrain from a real world-map export: the JSON `/exile_wilderness worldmap` writes from the game's generator
// (docs/worldmap.md, version 1 or 2). Nothing here is simulated; fields the export lacks are left out.
import { readFileSync } from 'node:fs';
import { makeNamer } from '../../globe/js/names.js';
import { seed32 } from '../../globe/js/hash.js';
import { glyphOf, washOf } from './classes.mjs';
import { unpackGrid } from './pack.mjs';
import { streamLines, simplify } from './rivers.mjs';

const DOWN = [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]];
const MAX_SIZE = 1024;

/** @param {string} path @param {(s: string) => void} say */
export function exportTerrain(path, say) {
  say(`export: reading ${path}`);
  const ex = JSON.parse(readFileSync(path, 'utf8'));
  if (!ex.grids || !ex.biomes) throw new Error(`${path} is not a world-map export (no grids or biomes)`);
  const VOID = ex.void ?? 65535;
  const src = {
    biome: unpackGrid(ex.grids.biome, 'u16'),
    height: unpackGrid(ex.grids.height, 'i16'),
    region: unpackGrid(ex.grids.region, 'u16'),
    water: ex.grids.water ? unpackGrid(ex.grids.water, 'u8') : null,
  };
  const f = Math.ceil(ex.size / MAX_SIZE);
  const size = Math.ceil(ex.size / f);
  const cell = ex.step * f;
  const origin = ex.origin - ex.step / 2;
  const n = size * size;
  const biomes = ex.biomes.map((b) => {
    const glyph = glyphOf(b.id, b.ground);
    return { id: b.id, name: b.name, glyph, wash: washOf(glyph, b.foliage ?? b.grass) };
  });
  const SEA_BIOME = biomes.push({ id: 'boundary_sea', name: 'Boundary Seas', glyph: 0, wash: washOf(0) }) - 1;
  const ground = ex.biomes.map((b) => b.ground);
  const height = new Int16Array(n).fill(ex.seaLevel - 40);
  const water = new Uint8Array(n).fill(1);
  const biome = new Uint16Array(n).fill(SEA_BIOME);
  const region = new Uint16Array(n).fill(65535);
  say(`export: ${ex.size}² samples at ${ex.step} blocks, drawn at ${cell}`);
  for (let j = 0; j < size; j++) {
    for (let i = 0; i < size; i++) {
      const k = j * size + i;
      const si = Math.min(ex.size - 1, i * f + (f >> 1));
      const sj = Math.min(ex.size - 1, j * f + (f >> 1));
      const s = sj * ex.size + si;
      const b = src.biome[s];
      if (b === VOID) continue;
      biome[k] = b;
      height[k] = src.height[s];
      region[k] = src.region[s];
      let w = src.water ? src.water[s] : ground[b] === 'ocean' ? 1 : 0;
      if (!src.water && w === 0) {
        // a river biome anywhere in the block keeps a thin river visible when drawn coarser
        for (let dj = 0; dj < f && !w; dj++) for (let di = 0; di < f && !w; di++) {
          const t = Math.min(ex.size - 1, j * f + dj) * ex.size + Math.min(ex.size - 1, i * f + di);
          if (src.biome[t] !== VOID && ground[src.biome[t]] === 'river') w = 3;
        }
      }
      water[k] = w;
    }
  }

  let streams = [];
  const D = ex.drainage;
  if (D) {
    const kind = unpackGrid(D.kind, 'u8');
    const down = unpackGrid(D.down, 'u8');
    const catchment = unpackGrid(D.catchment, 'f32');
    streams = streamLines({
      size: D.size, origin: D.origin, cell: D.cell, minAcc: D.streamArea || 8,
      stream: (k) => kind[k] === 3 || kind[k] === 4,
      acc: (k) => catchment[k],
      down: (k) => {
        const d = down[k];
        if (!d) return -1;
        const i = (k % D.size) + DOWN[d - 1][0];
        const j = Math.floor(k / D.size) + DOWN[d - 1][1];
        return i < 0 || j < 0 || i >= D.size || j >= D.size ? -1 : j * D.size + i;
      },
    }).map((l) => ({ pts: simplify(l.pts, D.cell * 0.35) }));
  }

  const P = ex.places;
  const sites = [];
  const towns = [];
  if (P) {
    const at = unpackGrid(P.at, 'i32');
    for (let q = 0; q + 2 < at.length; q += 3) {
      const kd = P.kinds[at[q + 2]];
      if (!kd) continue;
      const group = kd.layer === 'landmark' ? 'landmark' : 'structure';
      sites.push({ group, type: kd.id, kind: kd.name, name: kd.name, x: at[q], z: at[q + 1] });
    }
    for (const t of P.towns || []) towns.push({ name: t.name, x: t.x, z: t.z, people: t.population || 0, tier: t.tier });
  }
  const waters = ex.names?.waters || [];
  const seed = BigInt(ex.seed);
  return {
    source: 'export',
    seed: String(ex.seed),
    made: ex.made,
    grid: { origin, cell, size },
    extent: ex.sea?.pole ?? 10019,
    landR: ex.border,
    seaLevel: ex.seaLevel,
    height, water, biome, biomes, region,
    regions: ex.regions.map((r) => ({
      name: r.title, kind: String(r.kind).toLowerCase(), voice: r.voice, ring: r.ring, x: r.x, z: r.z, levels: r.levels,
      peak: r.peak && { name: r.peak.name, x: r.peak.x, z: r.peak.z, y: r.peak.y },
    })),
    rings: ex.rings,
    streams,
    rivers: waters.filter((w) => w.kind === 'river').map((w) => ({ name: w.name, x: w.x, z: w.z })),
    lakes: waters.filter((w) => w.kind === 'lake').map((w) => ({ name: w.name, x: w.x, z: w.z })),
    lands: (ex.names?.lands || []).map((l) => ({ name: l.name, x: l.x, z: l.z, size: l.size })),
    sites,
    towns,
    namer: makeNamer(seed32(seed)),
  };
}
