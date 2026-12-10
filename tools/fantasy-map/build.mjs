#!/usr/bin/env node
// Builds a world's atlas bundle (atlas.json) for the hand-drawn map viewer (web/).
//   node tools/fantasy-map/build.mjs --seed 2027                       the reference simulation's terrain + the seed's seats
//   node tools/fantasy-map/build.mjs --world <server>/<world>          a live world: its world-map export, seats, chunks
//   node tools/fantasy-map/build.mjs --export <file.json> [--seats <annal-seats.txt>] [--out <dir>]
// The bundle goes to <out>/atlas.json beside a copy of the viewer, so <out> opens as a page.
import { existsSync, mkdirSync, writeFileSync, cpSync } from 'node:fs';
import { simTerrain } from './lib/terrain-sim.mjs';
import { exportTerrain } from './lib/terrain-export.mjs';
import { findSeats, parseSeats, placeSeats } from './lib/seats.mjs';
import { layRoads } from './lib/roads.mjs';
import { generatedChunks } from './lib/regionfiles.mjs';
import { packGrid } from './lib/pack.mjs';
import { GLYPHS } from './lib/classes.mjs';

const HERE = new URL('./', import.meta.url).pathname;
const arg = (name) => {
  const i = process.argv.indexOf(`--${name}`);
  return i > 0 ? process.argv[i + 1] : undefined;
};
const say = (m) => process.stderr.write(`${m}\n`);

const world = arg('world');
let exportPath = arg('export');
if (!exportPath && world) {
  exportPath = ['minecraft_overworld.json', 'overworld.json'].map((f) => `${world}/exile_worldmap/${f}`).find(existsSync);
}
if (!exportPath && !arg('seed')) {
  say('usage: build.mjs --seed N | --world DIR | --export FILE  [--seats FILE] [--out DIR]');
  process.exit(2);
}

const t = exportPath ? exportTerrain(exportPath, say) : await simTerrain(BigInt(arg('seed')), say);
const seed = t.seed;
const seatsText = findSeats({ world, seats: arg('seats'), seed }, say);
const parsed = seatsText ? parseSeats(seatsText) : { seats: [], roads: [] };
const { settlements, drowned } = placeSeats(t, parsed);
say(`seats: ${settlements.filter((s) => s.fate === 'living').length} living, ${settlements.filter((s) => s.fate === 'ruin').length} ruins, ${drowned} left off (no dry ground within 128 blocks, or on the Foundry's ground)`);
const roads = layRoads(t, settlements, parsed.roads);
say(`roads: ${roads.length} of ${parsed.roads.length} laid`);
const chunks = world ? generatedChunks(world, t.extent, say) : null;

const sites = [
  { group: 'foundry', type: 'sunken_foundry', kind: 'The Sunken Foundry', name: 'The Sunken Foundry', x: 0, z: 0 },
  ...t.sites,
  ...settlements.filter((s) => s.fate === 'ruin').map((s) => ({ group: 'delve', type: 'fallen_seat', kind: 'Fallen seat', name: s.name, x: s.x, z: s.z })),
].map((s) => ({ ...s, x: Math.round(s.x), z: Math.round(s.z) }));

const atlas = {
  format: 'exile-atlas 1',
  seed,
  terrain: t.source,
  made: new Date().toISOString(),
  terrainMade: t.made || null,
  grid: t.grid,
  extent: t.extent,
  landR: t.landR,
  seaLevel: t.seaLevel,
  glyphs: GLYPHS,
  biomes: t.biomes,
  grids: { height: packGrid(t.height), water: packGrid(t.water), biome: packGrid(t.biome), region: packGrid(t.region) },
  regions: t.regions,
  rings: t.rings,
  streams: t.streams,
  rivers: t.rivers,
  lakes: t.lakes,
  lands: t.lands || [],
  settlements: [
    ...settlements.filter((s) => s.fate === 'living').map(({ id, name, x, z, people, tier }) => ({ id, name, x, z, people, tier })),
    ...(t.towns || []).map((s) => ({ id: -1, name: s.name, x: s.x, z: s.z, people: s.people, tier: s.people >= 700 ? 'city' : s.people >= 400 ? 'town' : 'village' })),
  ],
  roads,
  sites,
  chunks: chunks && { origin: chunks.origin, size: chunks.size, count: chunks.count, cells: packGrid(chunks.chunks) },
};

const out = arg('out') || `${HERE}out/${seed}`;
mkdirSync(out, { recursive: true });
cpSync(`${HERE}web`, out, { recursive: true });
const json = JSON.stringify(atlas);
writeFileSync(`${out}/atlas.json`, json);
say(`wrote ${out}/atlas.json (${(json.length / 1048576).toFixed(1)} MB): ${atlas.regions.filter(Boolean).length} regions, ${atlas.streams.length} stream lines, ${atlas.settlements.length} settlements, ${roads.length} roads, ${sites.length} sites`);
