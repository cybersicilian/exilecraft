// Annal's seats and roads (`annal-seats 1`, libs/annal/crates/annal-history): every region's settlement, living or
// in ruin, and the roads between living seats. The game reads the same text (Exile Command's AnnalSeats): a living
// seat is a settlement, a ruin of history is a delve's site. Here each gets a name in its region's voice.
import { existsSync, readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { gridOf } from './grid.mjs';

const ROOT = new URL('../../../', import.meta.url).pathname;
const SEATS_BIN = `${ROOT}libs/annal/target/release/examples/seats`;

/** The seats text for a world: the world's own, else the pack's for its seed, else Annal's seats tool if built. */
export function findSeats({ world, seats, seed }, say) {
  const tries = [seats, world && `${world}/annal/seats.txt`, `${ROOT}pack/config/exile_command/annal-seats-${seed}.txt`].filter(Boolean);
  for (const p of tries) if (existsSync(p)) {
    say(`seats: ${p}`);
    return readFileSync(p, 'utf8');
  }
  if (existsSync(SEATS_BIN)) {
    say(`seats: running Annal's seats tool for ${seed}`);
    return execFileSync(SEATS_BIN, [String(seed)], { encoding: 'utf8', maxBuffer: 64 << 20 });
  }
  say('seats: none found; the map has no Annal settlements');
  return null;
}

/** @param {string} text */
export function parseSeats(text) {
  const lines = text.split('\n');
  if (!lines[0].startsWith('annal-seats 1')) throw new Error('not annal-seats 1 text');
  const seats = [];
  const roads = [];
  for (const line of lines.slice(1)) {
    const f = line.trim().split(/\s+/);
    if (f[0] === 'seat') seats.push({ region: +f[1], x: +f[2], z: +f[3], fate: f[4], people: +f[5] || 0 });
    else if (f[0] === 'road') roads.push([+f[1], +f[2]]);
  }
  return { seats, roads };
}

/** AnnalSeats.REACH: a settlement start this near a seat reads its fate. */
const REACH = 128;
/** Nothing generates on the Sunken Foundry's own ground (the globe's FOUNDRY_CLEAR). */
const FOUNDRY_CLEAR = 512;

export const TIERS = [['city', 700], ['town', 400], ['village', 150], ['hamlet', 0]];
const tierOf = (people) => TIERS.find(([, min]) => people >= min)[0];

/** Seats on the terrain: nudged onto dry ground as the game does, named, tiered. */
export function placeSeats(t, parsed) {
  const g = gridOf(t);
  const dry = (k) => k >= 0 && t.water[k] === 0;
  const near = (k, r, test) => { for (const c of g.around(k, r)) if (test(c)) return true; return false; };
  const out = [];
  let drowned = 0;
  for (const s of parsed.seats) {
    if (s.fate === 'none') continue;
    if (Math.hypot(s.x, s.z) < FOUNDRY_CLEAR) { drowned++; continue; }
    let k = g.at(s.x, s.z);
    let x = s.x;
    let z = s.z;
    if (!dry(k)) {
      // the game reads a seat for any settlement start within 128 blocks (AnnalSeats.REACH); none can start at sea
      const to = [...g.around(k, Math.ceil(REACH / g.cell))].find(dry);
      if (to === undefined) { drowned++; continue; }
      k = to;
      [x, z] = g.pos(k).map(Math.round);
    }
    const r = t.region[k] !== 65535 ? t.regions[t.region[k]] : null;
    const voice = r?.voice || 'settler';
    let form = 'settlement';
    if (near(k, 2, (c) => t.water[c] === 1)) form = 'settlement_coast';
    else if (near(k, 1, (c) => t.water[c] === 3)) form = 'settlement_river';
    else if (near(k, 2, (c) => t.water[c] === 2)) form = 'settlement_lake';
    else if (t.height[k] >= 110) form = 'settlement_high';
    else if (r && (r.kind === 'wood' || r.kind === 'marsh')) form = `settlement_${r.kind}`;
    const name = t.namer.name(voice, form, x, z).name;
    out.push({ id: s.region, name, x, z, fate: s.fate, people: s.people, tier: s.fate === 'living' ? tierOf(s.people) : 'ruin', k });
  }
  return { settlements: out, drowned };
}
