// Terrain from the globe's reference simulation (tools/globe/js): the same rules the pack's generator follows
// (rings, drainage, regions, names, landmarks), on stand-in noise where the game reads Tectonic. Used when no
// real world-map export exists for the seed.
import { buildWorld } from '../../globe/js/world.js';
import { FAMILIES } from '../../globe/js/terrain.js';
import { RINGS, EXTENT, LAND_R } from '../../globe/js/rings.js';
import { WAYSIDE } from '../../globe/js/sites.js';
import { glyphOf, washOf, GLYPH } from './classes.mjs';
import { streamLines, simplify } from './rivers.mjs';

const OCEANS = [
  ['boundary', 'Boundary Seas'], ['deep', 'Deep ocean'], ['frozen', 'Frozen ocean'], ['cold', 'Cold ocean'],
  ['warm', 'Warm ocean'], ['ocean', 'Ocean'],
];

/** @param {bigint} seed @param {(s: string) => void} say */
export async function simTerrain(seed, say) {
  const w = await buildWorld(seed, (m) => say(`sim: ${m}`));
  const { N, STEP, top, fam, water, ocean, beach, drain, sites } = w;
  const n = N * N;
  const biomes = FAMILIES.map((f) => ({ id: f.id, name: f.name, glyph: glyphOf(f.id, ''), wash: f.color || washOf(glyphOf(f.id, '')) }));
  const BEACH = biomes.push({ id: 'beach', name: 'Beach', glyph: GLYPH.beach, wash: washOf(GLYPH.beach) }) - 1;
  const oceanAt = {};
  for (const [id, name] of OCEANS) oceanAt[id] = biomes.push({ id: `${id}_ocean`, name, glyph: GLYPH.sea, wash: washOf(GLYPH.sea) }) - 1;

  const height = new Int16Array(n);
  const wet = new Uint8Array(n);
  const biome = new Uint16Array(n);
  const region = new Uint16Array(n).fill(65535);
  for (let k = 0; k < n; k++) {
    height[k] = top[k];
    wet[k] = drain.kind[k] || (water[k] ? 1 : 0);
    biome[k] = water[k] ? oceanAt[ocean[k]] ?? oceanAt.ocean : beach[k] ? BEACH : fam[k] >= 0 ? fam[k] : BEACH;
    const r = sites.regionOf[k];
    if (r >= 0) region[k] = r;
  }
  const regions = sites.regions.map((r) => r && {
    name: r.name, kind: r.kind, voice: r.voice, ring: r.ring,
    x: Math.round(r.label ? r.label[0] : r.x), z: Math.round(r.label ? r.label[1] : r.z),
    peak: r.peak && { name: r.peak.name, x: Math.round(r.peak.x), z: Math.round(r.peak.z), y: r.peak.y },
  });

  const streams = streamLines({
    size: N, origin: -EXTENT, cell: STEP, minAcc: 8,
    stream: (k) => drain.kind[k] === 3 || drain.kind[k] === 4,
    down: (k) => drain.parent[k],
    acc: (k) => drain.acc[k],
  }).map((l) => ({ pts: simplify(l.pts, STEP * 0.35) }));

  const sitesOut = [
    ...sites.landmarks.map((l) => ({ group: 'landmark', type: l.type, kind: l.kind, name: l.name, x: l.x, z: l.z })),
    ...sites.ziggurats.map((z) => ({ group: 'landmark', type: 'ziggurat', kind: 'Ziggurat', name: z.name, x: z.x, z: z.z })),
    ...sites.wayside.map((s) => ({ group: 'wayside', type: WAYSIDE[s.kind].id, kind: WAYSIDE[s.kind].name, name: WAYSIDE[s.kind].name, x: s.x, z: s.z })),
  ];

  return {
    source: 'simulation',
    seed: String(seed),
    grid: { origin: -EXTENT, cell: STEP, size: N },
    extent: EXTENT,
    landR: LAND_R,
    seaLevel: 63,
    height, water: wet, biome, biomes, region, regions,
    rings: RINGS.map((r) => ({ name: r.name, outer: r.outer })),
    streams,
    rivers: sites.rivers.map((r) => ({ name: r.name, x: Math.round(r.label[0]), z: Math.round(r.label[1]) })),
    lakes: sites.lakes.filter((l) => l.cells >= 3).map((l) => ({ name: l.name, x: Math.round(l.x), z: Math.round(l.z) })),
    sites: sitesOut,
    namer: sites.namer,
  };
}
