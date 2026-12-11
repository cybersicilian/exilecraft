// What stands on the land: settlements sited for a reason, Via Romana roads planned on the terrain, the landmark
// roster, the wayside, the Sands' ziggurats and the two poles. Rules from docs/worldgen.md ("Settlement pattern",
// "Landmarks", "The wayside") and DESIGN-CALLS "No infinite railway; town roads meander" (#1463).
import { ihash } from './hash.js';
import { RINGS, BEYOND, LAND_R, EXTENT, WORLD_BORDER } from './rings.js';
import { areaScale, arc, chord2For } from './sphere.js';
import { FAMILIES, FAMILY, SEA } from './terrain.js';
import { DRAIN, halfWidth } from './drainage.js';
import { FloatHeap } from './heap.js';
import { buildGeography } from './geography.js';

export const SETTLEMENT = {
  steading: { name: 'Steading', counts: [8, 12, 12, 8, 4], spacing: 250, needs: 1 },
  hamlet: { name: 'Hamlet', counts: [2, 3, 3, 2, 1], spacing: 600, needs: 2 },
  hub: { name: 'Hub', counts: [0, 1, 1, 1, 0], spacing: 2500, needs: 3 },
};
export const FOUNDRY_CLEAR = 512; // nothing generated within the Foundry's own ground
export const PREGEN = 1728; // the pregenerated circle

const fams = (...ids) => ids.map((id) => FAMILY[id]);
// prefers: families, plus 'high' (highest dry ground), 'river', 'coast', 'dry'
export const LANDMARKS = [
  { id: 'observatory', name: 'Starfall Observatory', rings: [1], culture: 'starwatch', prefers: fams('taiga', 'old_growth_taiga', 'windswept_hills', 'meadow'), tag: 'high' },
  { id: 'drowned_bell', name: 'Drowned bell tower', rings: [1], culture: 'settler', prefers: fams('swamp', 'sedgemere', 'mangrove_swamp') },
  { id: 'toll_bridge', name: 'Toll bridge', rings: [1], culture: 'settler', prefers: [], tag: 'river' },
  { id: 'glasshouse', name: 'Glasshouse', rings: [2], culture: 'artificer', prefers: fams('jungle', 'bamboo_jungle', 'verdigris_wilds', 'flower_forest') },
  { id: 'smeltery', name: 'Smeltery outworks', rings: [2], culture: 'artificer', prefers: fams('badlands', 'eroded_badlands', 'jagged_peaks'), tag: 'high' },
  { id: 'lighthouse', name: 'Lighthouse', rings: [2], culture: 'settler', prefers: [], tag: 'coast' },
  { id: 'waystation', name: 'Waystation', rings: [2], culture: 'settler', prefers: fams('desert', 'scintillant_sands') },
  { id: 'archive', name: 'Archive of the Artificers', rings: [3], culture: 'artificer', prefers: fams('jagged_peaks', 'frozen_peaks', 'snowy_slopes'), tag: 'high' },
  { id: 'airship', name: 'Frozen airship', rings: [3], culture: 'artificer', prefers: fams('snowy_plains', 'snowy_taiga', 'ice_spikes', 'snowy_slopes') },
  { id: 'orrery', name: 'Orrery', rings: [4], culture: 'starwatch', prefers: fams('volcanic_crater', 'caldera') },
  { id: 'caldera_forge', name: 'Caldera forge', rings: [4], culture: 'artificer', prefers: fams('caldera', 'volcanic_peaks', 'volcanic_crater') },
  { id: 'skyland_anchor', name: 'Skyland anchor', rings: [4], culture: 'starwatch', prefers: fams('skylands', 'cloud_forest') },
];

// The wayside: random_spread (spacing / separation in chunks) inside a band (from `from`, if given, out to `band`),
// on its biome tag.
const OPEN = fams('plains', 'forest', 'taiga', 'meadow', 'savanna');
export const WAYSIDE = [
  { id: 'cold_camp', name: 'Cold camp', band: 3000, spread: [26, 9], biomes: OPEN },
  { id: 'shrine', name: 'Wayside shrine', band: LAND_R, spread: [30, 10], biomes: [...OPEN, FAMILY.windswept_hills] },
  { id: 'old_well', name: 'Old well', band: 5400, spread: [34, 12], biomes: fams('plains', 'savanna', 'meadow', 'forest', 'desert') },
  { id: 'hunters_stand', name: "Hunter's stand", band: LAND_R, spread: [30, 10], biomes: fams('forest', 'taiga', 'birch_forest') },
  { id: 'apiary', name: 'Apiary', band: 5400, spread: [36, 12], biomes: fams('flower_forest', 'plains', 'meadow', 'cherry_grove', 'birch_forest', 'lavender_grove') },
  { id: 'sheepfold', name: 'Sheepfold', band: 5400, spread: [36, 12], biomes: fams('meadow', 'plains', 'windswept_hills') },
  { id: 'relay_pylons', name: 'Relay pylons', band: 3000, spread: [40, 14], biomes: [...OPEN, ...fams('windswept_hills', 'jagged_peaks')] },
  { id: 'survey_post', name: 'Survey post', band: 3000, spread: [36, 12], biomes: OPEN },
  { id: 'blade_stone', name: 'Blade in the stone', band: 3000, spread: [72, 24], biomes: OPEN },
  { id: 'tuning_tower', name: 'Tuning tower', from: 1200, band: 3000, spread: [44, 16], biomes: fams('plains', 'forest', 'taiga', 'meadow', 'windswept_hills', 'jagged_peaks') },
  { id: 'workshop_ruin', name: 'Workshop ruin', from: 2000, band: 5400, spread: [40, 14], biomes: [...OPEN, ...fams('badlands')] },
];

/** Grid helpers shared by every placer. */
function gridOps(world) {
  const { N, STEP } = world;
  const at = (x, z) => {
    const i = Math.floor((x + EXTENT) / STEP);
    const j = Math.floor((z + EXTENT) / STEP);
    return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
  };
  const pos = (k) => [-EXTENT + ((k % N) + 0.5) * STEP, -EXTENT + (((k / N) | 0) + 0.5) * STEP];
  const dry = (k) => k >= 0 && !world.water[k] && world.drain.kind[k] !== 2 && world.drain.kind[k] !== 3;
  /** Calls fn(nk) for every cell within `rad` cells of k. */
  const around = (k, rad, fn) => {
    const i = k % N;
    const j = (k / N) | 0;
    for (let b = Math.max(0, j - rad); b <= Math.min(N - 1, j + rad); b++) {
      for (let a = Math.max(0, i - rad); a <= Math.min(N - 1, i + rad); a++) fn(b * N + a);
    }
  };
  return { at, pos, dry, around };
}

/** Why a spot suits a settlement: water, a crossing and shelter (a ruin to build into). */
function reasons(world, geo, g, k, s) {
  const { drain, water } = world;
  let river = -1;
  let lake = -1;
  let coast = false;
  let crossing = false;
  g.around(k, 2, (nk) => {
    if (drain.kind[nk] === 3 && geo.riverOf[nk] >= 0 && river < 0) river = geo.riverOf[nk];
    if (drain.kind[nk] === 3 && halfWidth(drain.acc[nk]) <= 2.5) crossing = true; // a ford or narrows
    if (drain.kind[nk] === 2 && lake < 0) lake = geo.lakeOf[nk];
    if (water[nk] && drain.kind[nk] === 1) coast = true;
  });
  const [x, z] = g.pos(k);
  const ruin = ihash(s, Math.floor(x / 96), Math.floor(z / 96), 9100) < 0.14;
  const waterNear = river >= 0 || lake >= 0 || drain.kind[k] === 4; // a buried stream is an old well's water
  return { river, lake, coast, crossing, ruin, water: waterNear };
}

function placeSettlements(world, geo, g) {
  const s = world.terrain.s;
  const F = world.frame; // spacing is measured on the ball: squared chords against the chord of the spacing
  const c2 = (a, b) => (F.sx[a] - F.sx[b]) ** 2 + (F.sy[a] - F.sy[b]) ** 2 + (F.sz[a] - F.sz[b]) ** 2;
  const need2 = { same: {}, other: chord2For(250) };
  for (const sz of Object.keys(SETTLEMENT)) need2.same[sz] = chord2For(SETTLEMENT[sz].spacing);
  const placed = [];
  const order = ['hub', 'hamlet', 'steading'];
  for (const size of order) {
    const spec = SETTLEMENT[size];
    RINGS.forEach((ring, rk) => {
      const count = spec.counts[rk];
      const inner = rk === 0 ? FOUNDRY_CLEAR + 150 : RINGS[rk - 1].outer;
      for (let c = 0; c < count; c++) {
        let best = null;
        for (let attempt = 0; attempt < 24 && !(best && best.ok); attempt++) {
          const ang = ((c + ihash(s, c, rk, 9200 + attempt)) / count) * Math.PI * 2 + ihash(s, rk, 0, 9300 + size.length) * 6.283;
          const rad = inner + (ring.outer - inner) * (0.15 + 0.7 * ihash(s, c, rk, 9400 + attempt));
          const k0 = g.at(rad * Math.sin(ang), -rad * Math.cos(ang));
          if (k0 < 0) continue;
          g.around(k0, 6, (k) => {
            if (!g.dry(k) || world.ring[k] !== rk || world.top[k] > 170) return;
            const [x, z] = g.pos(k);
            if (Math.hypot(x, z) < FOUNDRY_CLEAR) return;
            for (const p of placed) {
              if (c2(p.k, k) < (p.size === size ? need2.same[size] : need2.other)) return;
            }
            const why = reasons(world, geo, g, k, s);
            if (size === 'hub') why.ruin = true; // a hub always sits on a ruin
            const met = (why.water ? 1 : 0) + (why.crossing ? 1 : 0) + (why.ruin ? 1 : 0);
            const score = met + 0.2 * ihash(s, k, rk, 9500);
            if (!best || score > best.score) best = { k, x, z, why, score, ok: met >= spec.needs };
          });
        }
        if (!best) continue;
        placed.push({ size, ring: rk, k: best.k, x: best.x, z: best.z, why: best.why, ok: best.ok });
      }
    });
  }
  // Names key off where they stand: a ford on a named river, a staithe by a lake, a hythe on the coast, and so on.
  for (const p of placed) {
    const region = geo.regions[geo.regionOf[p.k]];
    const voice = region ? region.voice : 'settler';
    const x = Math.round(p.x);
    const z = Math.round(p.z);
    let form = 'settlement';
    let stem = null;
    if (p.why.river >= 0) {
      form = 'settlement_river';
      stem = geo.rivers[p.why.river].stem;
    } else if (p.why.lake >= 0) {
      form = 'settlement_lake';
      stem = geo.lakes[p.why.lake].stem;
    } else if (p.why.coast) form = 'settlement_coast';
    else if (world.top[p.k] >= 110) form = 'settlement_high';
    else if (region && region.kind === 'wood') form = 'settlement_wood';
    else if (region && region.kind === 'marsh') form = 'settlement_marsh';
    p.name = geo.namer.name(voice, form, x, z, stem).name;
    p.region = region ? region.name : '';
  }
  return placed;
}

/** RoutePlanner: A* where a climb costs the square of its rise and water costs about 50 blocks of road per 8 blocks. */
function planRoad(world, g, from, to, scratch) {
  const { N, top, water, drain } = world;
  const { gs, came, stamp, heap } = scratch;
  scratch.tick++;
  const tick = scratch.tick;
  const F = world.frame;
  const h = (k) => F.chord(k, to); // the straight line through the ball: never more than the road
  heap.clear();
  gs[from] = 0;
  came[from] = -1;
  stamp[from] = tick;
  heap.push(h(from), from);
  const y = (k) => Math.max(top[k], SEA);
  let found = false;
  let expanded = 0;
  while (heap.n > 0 && expanded < 160000) {
    const a = heap.pop();
    expanded++;
    if (a === to) {
      found = true;
      break;
    }
    const ai = a % N;
    const aj = (a / N) | 0;
    for (let dj = -1; dj <= 1; dj++) {
      for (let di = -1; di <= 1; di++) {
        if (!di && !dj) continue;
        const bi = ai + di;
        const bj = aj + dj;
        if (bi < 0 || bj < 0 || bi >= N || bj >= N) continue;
        const b = bj * N + bi;
        if (water[b]) continue; // never out over the sea
        const d = F.len(a, di, dj); // the step's true length on the ball
        const rise = y(b) - y(a);
        let c = d + (rise * rise) / 4;
        if (water[b] || drain.kind[b] === 2) c += d * 5.25;
        else if (drain.kind[b] === 3) c += 50 * Math.max(1, halfWidth(drain.acc[b]) / 2);
        const ng = gs[a] + c;
        if (stamp[b] === tick && ng >= gs[b]) continue;
        stamp[b] = tick;
        gs[b] = ng;
        came[b] = a;
        heap.push(ng + h(b), b);
      }
    }
  }
  if (!found) return null;
  const cells = [];
  for (let k = to; k >= 0; k = came[k]) cells.push(k);
  cells.reverse();
  let bridges = 0;
  let length = 0;
  const pts = [];
  cells.forEach((k, i) => {
    if (water[k] || drain.kind[k] === 2 || drain.kind[k] === 3) bridges++;
    const [x, z] = g.pos(k);
    if (i) length += F.len(cells[i - 1], (k % N) - (cells[i - 1] % N), ((k / N) | 0) - ((cells[i - 1] / N) | 0));
    pts.push(x, z);
  });
  return { pts: chaikin(pts, 2), length, bridges };
}

/** Rounds a polyline's corners (the planned line's long bends). */
function chaikin(pts, passes) {
  let p = pts;
  for (let r = 0; r < passes; r++) {
    if (p.length < 6) return p;
    const out = [p[0], p[1]];
    for (let i = 0; i + 3 < p.length; i += 2) {
      out.push(0.75 * p[i] + 0.25 * p[i + 2], 0.75 * p[i + 1] + 0.25 * p[i + 3]);
      out.push(0.25 * p[i] + 0.75 * p[i + 2], 0.25 * p[i + 1] + 0.75 * p[i + 3]);
    }
    out.push(p[p.length - 2], p[p.length - 1]);
    p = out;
  }
  return p;
}

/**
 * Each cell's landmass: connected ground, with lakes and rivers counted as part of the land they lie in (a road may
 * bridge them), split only by sea-level water. -1 at sea.
 */
function landmasses(world) {
  const { N, water } = world;
  const n = N * N;
  const sea = (k) => water[k] === 1; // sea-level water, open or shut in by land
  const land = new Int32Array(n).fill(-1);
  const queue = new Int32Array(n);
  for (let s = 0; s < n; s++) {
    if (land[s] >= 0 || sea(s)) continue;
    let qt = 0;
    queue[qt++] = s;
    land[s] = s;
    for (let qh = 0; qh < qt; qh++) {
      const k = queue[qh];
      const i = k % N;
      const j = (k / N) | 0;
      for (let dj = -1; dj <= 1; dj++) {
        for (let di = -1; di <= 1; di++) {
          const a = i + di;
          const b = j + dj;
          if ((!di && !dj) || a < 0 || b < 0 || a >= N || b >= N) continue;
          const nb = b * N + a;
          if (land[nb] < 0 && !sea(nb)) {
            land[nb] = s;
            queue[qt++] = nb;
          }
        }
      }
    }
  }
  return land;
}

/**
 * Links between towns that trade: on each landmass, hubs and hamlets joined by a spanning tree, and each steading to
 * its nearest bigger town there. Roads never cross the sea; an island's towns keep to their island.
 */
function linkTowns(placed, land) {
  const links = [];
  const byLand = new Map();
  for (const p of placed) {
    const id = land[p.k];
    if (!byLand.has(id)) byLand.set(id, []);
    byLand.get(id).push(p);
  }
  for (const towns of byLand.values()) links.push(...linkOneLand(towns));
  return links;
}

function linkOneLand(placed) {
  const big = placed.filter((p) => p.size !== 'steading');
  const links = [];
  const inTree = new Set([0]);
  while (big.length && inTree.size < big.length) {
    let best = null;
    for (const a of inTree) {
      for (let b = 0; b < big.length; b++) {
        if (inTree.has(b)) continue;
        const d = arc(big[a].x, big[a].z, big[b].x, big[b].z);
        if (!best || d < best.d) best = { a, b, d };
      }
    }
    inTree.add(best.b);
    links.push([big[best.a], big[best.b]]);
  }
  for (const p of placed) {
    if (p.size !== 'steading') continue;
    let near = null;
    let nd = Infinity;
    for (const q of big) {
      const d = arc(p.x, p.z, q.x, q.z);
      if (d < nd) {
        nd = d;
        near = q;
      }
    }
    if (near) links.push([p, near]);
  }
  return links;
}

function layRoads(world, g, placed) {
  const n = world.N * world.N;
  const scratch = { gs: new Float64Array(n), came: new Int32Array(n), stamp: new Uint32Array(n), heap: new FloatHeap(1 << 16), tick: 0 };
  const roads = [];
  for (const [a, b] of linkTowns(placed, landmasses(world))) {
    const road = planRoad(world, g, a.k, b.k, scratch);
    if (road) roads.push({ a: a.name, b: b.name, ...road });
  }
  return roads;
}

/** Every landmark type stands twice in its ring, spread round it, nudged toward its biomes, on the highest dry ground near. */
function placeLandmarks(world, geo, g) {
  const s = world.terrain.s;
  const out = [];
  LANDMARKS.forEach((type, ti) => {
    const rk = type.rings[0];
    const inner = rk === 0 ? FOUNDRY_CLEAR : RINGS[rk - 1].outer;
    const outer = RINGS[rk].outer;
    const minSep = Math.min(3500, (inner + outer) * 0.8);
    const base = ihash(s, ti, rk, 9600) * Math.PI * 2;
    const copies = [];
    for (let c = 0; c < 2; c++) {
      const aim = base + c * Math.PI;
      let best = null;
      for (let q = 0; q < 220; q++) {
        const ang = aim + (ihash(s, ti * 7 + c, q, 9700) - 0.5) * 1.4;
        const rad = inner + (outer - inner) * (0.1 + 0.8 * ihash(s, ti * 7 + c, q, 9800));
        const x = rad * Math.sin(ang);
        const z = -rad * Math.cos(ang);
        const k = g.at(x, z);
        if (!g.dry(k) || world.ring[k] !== rk) continue;
        if (copies.some((o) => arc(o.x, o.z, x, z) < minSep)) continue;
        let score = type.prefers.includes(world.fam[k]) ? 1 : 0;
        let near = null;
        if (type.tag === 'river' || type.tag === 'coast') {
          g.around(k, 2, (nk) => {
            if ((type.tag === 'river' && world.drain.kind[nk] === 3) || (type.tag === 'coast' && world.drain.kind[nk] === 1)) near = nk;
          });
          if (near !== null) score += 1;
        }
        score += (type.tag === 'high' ? 0.8 : 0.3) * Math.min(1, (world.top[k] - SEA) / 180) + 0.1 * ihash(s, k, q, 9900);
        if (!best || score > best.score) best = { k, x, z, score };
      }
      if (best) copies.push(best);
    }
    copies.forEach((c, i) => {
      const region = geo.regions[geo.regionOf[c.k]];
      const place = geo.namer.place(type.culture, Math.round(c.x), Math.round(c.z));
      const title = region && i % 2 ? `${type.name} in ${region.name}` : `${place} ${type.name}`;
      out.push({ type: type.id, kind: type.name, name: title, culture: type.culture, x: c.x, z: c.z, y: world.top[c.k], ring: rk, fits: c.score >= 1 });
    });
  });
  return out;
}

function placeWayside(world, g) {
  const s = world.terrain.s;
  const out = [];
  WAYSIDE.forEach((w, wi) => {
    const [spacing, sep] = w.spread;
    const span = spacing * 16;
    const reach = Math.ceil(w.band / span) + 1;
    for (let rx = -reach; rx < reach; rx++) {
      for (let rz = -reach; rz < reach; rz++) {
        const ox = Math.floor(ihash(s, rx, rz, 10000 + wi * 2) * (spacing - sep));
        const oz = Math.floor(ihash(s, rx, rz, 10001 + wi * 2) * (spacing - sep));
        const x = (rx * spacing + ox) * 16 + 8;
        const z = (rz * spacing + oz) * 16 + 8;
        const r = Math.hypot(x, z);
        if (r > w.band || r < Math.max(FOUNDRY_CLEAR, w.from || 0)) continue;
        if (ihash(s, rx, rz, 10500 + wi) >= areaScale(r)) continue; // as thick on the ball everywhere
        const k = g.at(x, z);
        if (!g.dry(k) || !w.biomes.includes(world.fam[k])) continue;
        out.push({ kind: wi, x, z });
      }
    }
  });
  return out;
}

export function buildSites(world) {
  const g = gridOps(world);
  const geo = buildGeography(world);
  const settlements = placeSettlements(world, geo, g);
  const roads = layRoads(world, g, settlements);
  const landmarks = placeLandmarks(world, geo, g);
  const wayside = placeWayside(world, g);
  const ziggurats = [];
  for (const a of world.anchors.values()) {
    if (a.family !== FAMILY.scintillant_sands) continue;
    const k = g.at(a.x, a.z);
    const region = k >= 0 ? geo.regions[geo.regionOf[k]] : null;
    ziggurats.push({ x: a.x, z: a.z, name: `Ziggurat of ${geo.namer.place('artificer', Math.round(a.x), Math.round(a.z))}`, region: region ? region.name : '' });
  }
  return {
    ...geo,
    settlements,
    roads,
    landmarks,
    wayside,
    ziggurats,
    poles: { descent: { x: 0, z: 0, name: 'The Sunken Foundry (the Descent)' }, rising: { x: 0, z: WORLD_BORDER, name: 'The Rising (sea stack)' } },
    regionAt: (k) => (geo.regionOf[k] >= 0 ? geo.regions[geo.regionOf[k]] : null),
    riverAt: (k) => (geo.riverOf[k] >= 0 ? geo.rivers[geo.riverOf[k]] : null),
    lakeAt: (k) => (geo.lakeOf[k] >= 0 ? geo.lakes[geo.lakeOf[k]] : null),
    beyond: BEYOND,
    familyName: (i) => FAMILIES[i].name,
    drainParams: DRAIN,
  };
}
