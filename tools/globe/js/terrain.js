// Terrain, climate and biomes. The game reads Tectonic's continents and Terralith's climate map; here seeded noise
// stands in for both. What follows the pack's rules exactly: the coast eases toward deep ocean (continentalness -0.47)
// over the land's last 512 blocks, the circle itself is always sea, a ring allows its own biomes and every inner
// ring's, a biome from a later ring swaps for the allowed biome nearest its niche, and each gating biome gets two
// anchor cells in its ring, sited where the climate suits it best and spread round the ring (RingLayout.placeAnchors).
import { fbm3, ridged3, valueNoise3, seed32, smoothstep, clamp } from './hash.js';
import { CELL, LAND_R, SHORE, RINGS } from './rings.js';
import { SPHERE_R, toSphere, arc } from './sphere.js';

export const SEA = 63;
export const MOUNTAIN_Y = 150;
/**
 * The land's tuning against the 2026-12-01 export of the real generator (pack-run/worldmap, seed 7345393490440590965):
 * 60% sea inside the land's circle (by ring 39, 57, 71, 65 and 51% from the Wake out), a few great continents among
 * islands; land Y 76 at the median, 171 at the 90th percentile, 14% of it at 150 and over; sea floor 25 at the median.
 * `sea` is the share of the ball that is sea; each seed's offset is set to meet it (Tectonic's continents are tuned
 * the same way for any seed, and a field on a ball this small swings more from seed to seed than on the flat map).
 */
export const CONTINENTS = { sea: 0.35, amp: 2.2, depth: 70, floor: -10, rise: 45, peaks: 250 };
/** The home land round the Foundry (boundary_sea.home): continentalness at least 0.1 within 300, the pull easing off over 1,500. */
export const HOME = { radius: 300, shore: 1500, floor: 0.1 };

// kind feeds region naming: wood, marsh, snow, waste, downs, range, fells
const F = (id, name, ring, T, H, kind, color, opts = {}) => ({ id, name, ring, T, H, kind, color, high: !!opts.high, gating: !!opts.gating });
export const FAMILIES = [
  F('plains', 'Plains', 0, 0.6, 0.35, 'downs', [141, 179, 96]),
  F('forest', 'Forest', 0, 0.55, 0.6, 'wood', [74, 128, 62]),
  F('birch_forest', 'Birch forest', 0, 0.5, 0.55, 'wood', [110, 150, 88], { gating: true }),
  F('flower_forest', 'Flower forest', 0, 0.62, 0.7, 'wood', [118, 160, 90]),
  F('hazel_coppice', 'Hazel Coppice', 0, 0.5, 0.75, 'wood', [96, 140, 74], { gating: true }),
  F('sedgemere', 'Sedgemere', 0, 0.55, 0.9, 'marsh', [98, 132, 96]),
  F('chalk_downs', 'Chalk Downs', 0, 0.45, 0.28, 'downs', [170, 182, 132]),
  F('meadow', 'Meadow', 0, 0.45, 0.5, 'fells', [132, 170, 104], { high: true }),
  F('taiga', 'Taiga', 1, 0.25, 0.55, 'wood', [62, 102, 78], { gating: true }),
  F('dark_forest', 'Dark forest', 1, 0.6, 0.85, 'wood', [46, 84, 46], { gating: true }),
  F('swamp', 'Swamp', 1, 0.75, 0.92, 'marsh', [86, 104, 70], { gating: true }),
  F('savanna', 'Savanna', 1, 0.85, 0.15, 'downs', [178, 168, 92], { gating: true }),
  F('maple_forest', 'Maple forest', 1, 0.4, 0.65, 'wood', [176, 96, 52], { gating: true }),
  F('lavender_grove', 'Lavender grove', 1, 0.65, 0.45, 'downs', [150, 132, 176]),
  F('windswept_hills', 'Windswept hills', 1, 0.3, 0.35, 'fells', [126, 134, 120], { high: true }),
  F('redwood_grove', 'Redwood grove', 2, 0.4, 0.8, 'wood', [124, 70, 50], { gating: true }),
  F('old_growth_taiga', 'Old growth taiga', 2, 0.2, 0.75, 'wood', [70, 92, 66]),
  F('jungle', 'Jungle', 2, 0.95, 0.95, 'wood', [52, 130, 40], { gating: true }),
  F('verdigris_wilds', 'Verdigris Wilds', 2, 0.7, 0.8, 'wood', [70, 150, 130], { gating: true }),
  F('mangrove_swamp', 'Mangrove swamp', 2, 0.9, 0.98, 'marsh', [80, 112, 64], { gating: true }),
  F('desert', 'Desert', 2, 1.0, 0.0, 'waste', [222, 204, 146], { gating: true }),
  F('badlands', 'Badlands', 2, 0.95, 0.08, 'waste', [196, 112, 62], { gating: true }),
  F('scintillant_sands', 'Scintillant Sands', 2, 0.85, 0.05, 'waste', [214, 176, 214], { gating: true }),
  F('cherry_grove', 'Cherry grove', 2, 0.55, 0.6, 'fells', [226, 170, 196], { high: true, gating: true }),
  F('jagged_peaks', 'Jagged peaks', 2, 0.2, 0.4, 'range', [200, 204, 210], { high: true, gating: true }),
  F('snowy_plains', 'Snowy plains', 3, 0.05, 0.35, 'snow', [232, 238, 240], { gating: true }),
  F('snowy_taiga', 'Snowy taiga', 3, 0.08, 0.6, 'snow', [178, 200, 196], { gating: true }),
  F('ice_spikes', 'Ice spikes', 3, 0.0, 0.5, 'snow', [196, 226, 244], { gating: true }),
  F('windswept_savanna', 'Windswept savanna', 3, 0.9, 0.3, 'fells', [162, 150, 96], { gating: true }),
  F('eroded_badlands', 'Eroded badlands', 3, 1.0, 0.12, 'waste', [208, 96, 50]),
  F('bamboo_jungle', 'Bamboo jungle', 3, 0.95, 0.85, 'wood', [92, 156, 48]),
  F('frozen_peaks', 'Frozen peaks', 3, 0.0, 0.3, 'range', [222, 236, 248], { high: true, gating: true }),
  F('snowy_slopes', 'Snowy slopes', 3, 0.05, 0.55, 'range', [212, 222, 228], { high: true, gating: true }),
  F('volcanic_crater', 'Volcanic crater', 4, 0.95, 0.25, 'waste', [92, 72, 70]),
  F('yellowstone', 'Yellowstone', 4, 0.75, 0.35, 'waste', [196, 172, 92]),
  F('skylands', 'Skylands', 4, 0.45, 0.75, 'fells', [150, 196, 186], { high: true }),
  F('amethyst_canyon', 'Amethyst canyon', 4, 0.6, 0.25, 'range', [146, 104, 190], { gating: true }),
  F('cloud_forest', 'Cloud forest', 4, 0.7, 0.97, 'wood', [96, 150, 120]),
  F('caldera', 'Caldera', 4, 0.7, 0.35, 'range', [120, 84, 72], { high: true }),
  F('volcanic_peaks', 'Volcanic peaks', 4, 0.75, 0.12, 'range', [70, 60, 62], { high: true }),
];
export const FAMILY = Object.fromEntries(FAMILIES.map((f, i) => [f.id, i]));

// Water and shore families (oceans, rivers and beaches pass through every ring).
export const WATER = {
  boundary: { name: 'Boundary Seas', color: [22, 46, 74] },
  deep: { name: 'Deep ocean', color: [30, 62, 104] },
  frozen: { name: 'Frozen ocean', color: [120, 150, 180] },
  cold: { name: 'Cold ocean', color: [44, 80, 128] },
  ocean: { name: 'Ocean', color: [40, 86, 142] },
  warm: { name: 'Warm ocean', color: [44, 120, 158] },
  beach: { name: 'Beach', color: [224, 212, 160] },
};

/**
 * Terrain and climate for one seed (a BigInt), sampled at the sphere point a column stands for (docs/globe.md
 * § Generated on the sphere): a hill is round on the ball, and long along the rim on the map.
 */
export function makeTerrain(seed) {
  const s = seed32(seed);

  /** The field before its offset. */
  function rawContinent(p) {
    return fbm3(s, p, 2600, 5, 101) * CONTINENTS.amp + 0.1 * valueNoise3(s, p[0], p[1], p[2], 900, 109);
  }

  /** The offset that makes CONTINENTS.sea of the ball inside the shore band sea, from evenly spread points. */
  function seaOffset() {
    const M = 4000;
    const v = [];
    for (let i = 0; i < M; i++) {
      const y = 1 - (2 * (i + 0.5)) / M;
      const r = SPHERE_R * Math.acos(y);
      if (r >= LAND_R - SHORE) continue;
      const a = i * 2.399963229728653;
      const q = Math.sqrt(1 - y * y) * SPHERE_R;
      v.push(rawContinent([q * Math.cos(a), y * SPHERE_R, q * Math.sin(a)]));
    }
    v.sort((a, b) => a - b);
    return -0.11 - v[Math.floor(CONTINENTS.sea * (v.length - 1))];
  }
  const offset = seaOffset();

  /**
   * Continentalness at sphere point p, r from the Foundry: lifted to land round the Foundry (HOME, as BoundarySea.Home),
   * eased to deep ocean over the shore band, sea past it. Tuned to the pack by CONTINENTS.
   */
  function continentAt(p, r) {
    let c = rawContinent(p) + offset;
    const home = 1 - smoothstep(HOME.radius, HOME.radius + HOME.shore, r);
    if (home > 0 && c < HOME.floor) c += (HOME.floor - c) * home;
    const t = smoothstep(LAND_R - SHORE, LAND_R, r);
    c += (-0.47 - c) * t;
    if (r >= LAND_R) c = Math.min(c, -0.6);
    return c;
  }

  /** Surface Y at sphere point p (sea level 63). */
  function heightAt(p, r) {
    const c = continentAt(p, r);
    if (c < -0.11) return Math.max(CONTINENTS.floor, SEA - 6 - (-0.11 - c) * CONTINENTS.depth);
    let mountains = 0; // only where the continent rises far enough to carry them (the noise is the costly part)
    if (c > 0.08) {
      const e = fbm3(s, p, 1800, 4, 202);
      const m = smoothstep(0.08, 0.5, c) * smoothstep(-0.3, 0.2, -e);
      if (m > 0) mountains = m * ridged3(s, p, 1500, 5, 303) * CONTINENTS.peaks;
    }
    const hills = fbm3(s, p, 360, 3, 404) * 14 * smoothstep(-0.11, 0.12, c); // coasts shelve gently, so bays stay open
    return clamp(SEA + 2 + (c + 0.11) * CONTINENTS.rise + hills + mountains, SEA - 4, 318);
  }

  /** Temperature and humidity in [0, 1] at sphere point p; altitude cools. */
  function climateAt(p, y) {
    let T = clamp(0.5 + fbm3(s, p, 3400, 3, 505) * 1.15, 0, 1);
    const H = clamp(0.5 + fbm3(s, p, 2900, 3, 606) * 1.15, 0, 1);
    T = clamp(T - Math.max(0, y - 120) / 420, 0, 1);
    return [T, H];
  }

  const continent = (x, z) => continentAt(toSphere(x, z), Math.hypot(x, z));
  const height = (x, z) => heightAt(toSphere(x, z), Math.hypot(x, z));
  const climate = (x, z, y) => climateAt(toSphere(x, z), y);
  return { continent, height, climate, continentAt, heightAt, climateAt, s };
}

const dist2 = (f, T, H) => (f.T - T) ** 2 + (f.H - H) ** 2;

/** The climate map's own pick, then the ring's swap: the allowed biome nearest the natural one's niche. */
export function pickFamily(T, H, high, ring) {
  let natural = -1;
  let best = Infinity;
  for (let i = 0; i < FAMILIES.length; i++) {
    const f = FAMILIES[i];
    if (f.high !== high) continue;
    const d = dist2(f, T, H);
    if (d < best) {
      best = d;
      natural = i;
    }
  }
  if (FAMILIES[natural].ring <= ring) return { family: natural, swapped: false };
  const n = FAMILIES[natural];
  let swap = natural;
  best = Infinity;
  for (let i = 0; i < FAMILIES.length; i++) {
    const f = FAMILIES[i];
    if (f.high !== high || f.ring > ring) continue;
    const d = dist2(f, n.T, n.H);
    if (d < best) {
      best = d;
      swap = i;
    }
  }
  return { family: swap, swapped: true, natural };
}

/**
 * Anchor cells: each gating biome gets two cells in its own ring, the best fits for its climate (plus a small seeded
 * jitter), spread at least max(2 cells, a quarter of the ring's mid circumference on the ball) apart, measured on the ball.
 */
export function placeAnchors(rings, terrain) {
  const byRing = RINGS.map(() => []);
  for (const id of rings.cells()) {
    const k = rings.ringOf(id);
    if (k < RINGS.length) byRing[k].push(id);
  }
  const anchors = new Map();
  RINGS.forEach((ring, k) => {
    const inner = k === 0 ? 0 : RINGS[k - 1].outer;
    const mid = (inner + ring.outer) / 2;
    const minSep = Math.max(2 * CELL, (2 * Math.PI * SPHERE_R * Math.sin(Math.min(Math.PI, mid / SPHERE_R))) / 4);
    FAMILIES.forEach((f, fi) => {
      if (!f.gating || f.ring !== k) return;
      const sites = byRing[k]
        .filter((id) => !anchors.has(id))
        .map((id) => {
          const [x, z] = rings.centre(id);
          const y = terrain.height(x, z);
          if (y < SEA) return null;
          const [T, H] = terrain.climate(x, z, f.high ? Math.max(y, MOUNTAIN_Y) : Math.min(y, 110));
          // a mountain family only takes on high ground, so it ranks cells whose centre stands high first
          const low = f.high && y < MOUNTAIN_Y ? 1 + (MOUNTAIN_Y - y) / 100 : 0;
          const score = 1 - Math.sqrt(dist2(f, T, H)) - low + (0.05 * ((id * 7919 + fi * 31) % 97)) / 97;
          return { id, x, z, score };
        })
        .filter(Boolean)
        .sort((a, b) => b.score - a.score);
      const chosen = [];
      for (const site of sites) {
        if (chosen.length >= 2) break;
        if (chosen.every((c) => arc(c.x, c.z, site.x, site.z) >= minSep)) chosen.push(site);
      }
      chosen.forEach((c) => anchors.set(c.id, { family: fi, x: c.x, z: c.z }));
    });
  });
  return anchors;
}

/** Which ocean a sea column is. */
export function oceanKind(T, y, r) {
  if (r >= LAND_R) return 'boundary';
  if (y < 38) return 'deep';
  if (T < 0.15) return 'frozen';
  if (T < 0.35) return 'cold';
  if (T > 0.8) return 'warm';
  return 'ocean';
}
