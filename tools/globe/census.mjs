// A census of the places discovery XP pays for (#2975), on the reference simulation over several seeds:
//
//     node tools/globe/census.mjs [SEED ...]        (default: 2027 20261201 1 42 777)
//
// Counts the regions (seas among them), their peaks, the settlements and the landmarks (with the Sands' ziggurats)
// that stand inside the world border, per km² of map inside it (pi x 10 km x 10 km), which is the area
// geo/DiscoveryXp counts them over on the globe. Prints each seed's counts, the mean density per kind, and the ball
// area each ring holds inside the border (the ring factors' weights), for geography/overworld.json's discovery_xp.
//
// The simulation's water is read on a 31-block grid and misses the small lakes and courses the drainage plan makes,
// and it has no named landform sites, islands or other mods' adopted landmarks: those kinds are counted elsewhere
// (the plan's own census, #1579; the world-map export) and this script leaves them alone.
import { buildWorld } from './js/world.js';
import { WORLD_BORDER, RINGS } from './js/rings.js';

const seeds = (process.argv.length > 2 ? process.argv.slice(2) : ['2027', '20261201', '1', '42', '777']).map(BigInt);
const KM2 = (Math.PI * WORLD_BORDER * WORLD_BORDER) / 1e6;
const inside = (x, z) => Math.hypot(x, z) <= WORLD_BORDER;

const rows = [];
const ringBall = new Array(RINGS.length).fill(0);
for (const seed of seeds) {
  const w = await buildWorld(seed, () => {});
  const S = w.sites;
  const regions = S.live.filter((r) => inside(r.x, r.z));
  rows.push({
    seed: String(seed),
    region: regions.length,
    peak: regions.filter((r) => r.peak).length,
    village: S.settlements.filter((p) => inside(p.x, p.z)).length,
    landmark: S.landmarks.filter((l) => inside(l.x, l.z)).length + S.ziggurats.filter((z) => inside(z.x, z.z)).length,
  });
  // Ball area by the ring a point is paid as (past the last ring, the last), inside the border.
  for (let k = 0; k < w.N * w.N; k++) {
    const x = -w.STEP * w.N / 2 + ((k % w.N) + 0.5) * w.STEP;
    const z = -w.STEP * w.N / 2 + (((k / w.N) | 0) + 0.5) * w.STEP;
    if (!inside(x, z)) continue;
    ringBall[Math.min(w.ring[k], RINGS.length - 1)] += w.frame.k[k];
  }
}

const kinds = ['region', 'peak', 'village', 'landmark'];
console.log(`km² of map inside the border: ${KM2.toFixed(1)}`);
console.log(['seed', ...kinds].join('\t'));
for (const r of rows) console.log([r.seed, ...kinds.map((k) => r[k])].join('\t'));
const per = Object.fromEntries(kinds.map((k) => [k, rows.reduce((a, r) => a + r[k], 0) / rows.length / KM2]));
console.log('per_km2', JSON.stringify(Object.fromEntries(kinds.map((k) => [k, Number(per[k].toFixed(3))]))));
const ball = ringBall.reduce((a, b) => a + b, 0);
console.log('ring shares of the ball', JSON.stringify(Object.fromEntries(RINGS.map((r, i) => [r.id, Number((ringBall[i] / ball).toFixed(3))]))));
