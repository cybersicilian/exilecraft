// The overworld's ring layout, laid on the sphere (docs/globe.md § Generated on the sphere). RingLayout's rules hold
// (Voronoi cells of about 320 blocks with jittered centres and noise-bent edges, each cell in one ring chosen from its
// centre's distance with a per-cell offset; data/exile_wilderness/rings/overworld.json), but the cells are cut on the
// ball: jittered centres from a 3D lattice, kept where they fall within half a cell of the surface and pulled onto
// it, the nearest one by straight-line distance owning a point. A cell is round on the ball and long along the rim
// on the map, as a sphere's map draws it.
import { ihash3, seed32, valueNoise3 } from './hash.js';
import { SPHERE_R, POLE, toSphere, fromSphere } from './sphere.js';

export const CELL = 320;
export const WARP = 96;
export const LAND_R = POLE - 256; // 9,763: the land's circle, the pole less the Boundary Seas' 16 chunks
export const SHORE = 512; // the land falls to deep ocean over the 512 blocks inside the circle
export const WORLD_BORDER = 10000; // the rings, the pregen and placement reach here; past the land's circle it is sea
export const EXTENT = POLE; // the map's half-width: it ends at the pole

export const RINGS = [
  { id: 'wake', name: 'Wake', outer: 1200, acts: '0', act: 0, color: [238, 214, 160] },
  { id: 'settling', name: 'Settling', outer: 3000, acts: '1–2', act: 2, color: [140, 190, 110] },
  { id: 'frontier', name: 'Frontier', outer: 5400, acts: '3–4', act: 4, color: [70, 140, 90] },
  { id: 'hardlands', name: 'Hardlands', outer: 7800, acts: '5–6', act: 6, color: [120, 140, 170] },
  { id: 'outlands', name: 'Outlands', outer: WORLD_BORDER, acts: '7–9', act: 9, color: [170, 100, 140] },
];
export const BEYOND = RINGS.length;

const L = Math.ceil(SPHERE_R / CELL) + 2; // lattice reach each way
const SPAN = 2 * L + 1;
const id3 = (ix, iy, iz) => ((ix + L) * SPAN + (iy + L)) * SPAN + (iz + L);
const unpack = (id) => [Math.floor(id / (SPAN * SPAN)) - L, (Math.floor(id / SPAN) % SPAN) - L, (id % SPAN) - L];

/** The ring layout for one seed (a BigInt): cells on the sphere, each with a centre, a ring and a shade. */
export function makeRings(seed) {
  const s = seed32(seed) ^ 0x51ed270b;
  const centres = new Map(); // lattice id -> sphere point, or null where the jittered centre misses the surface
  const rings = new Map();
  const mapPos = new Map();

  function centre3(id) {
    let c = centres.get(id);
    if (c === undefined) {
      const [ix, iy, iz] = unpack(id);
      const X = (ix + 0.1 + 0.8 * ihash3(s, ix, iy, iz, 1)) * CELL;
      const Y = (iy + 0.1 + 0.8 * ihash3(s, ix, iy, iz, 2)) * CELL;
      const Z = (iz + 0.1 + 0.8 * ihash3(s, ix, iy, iz, 4)) * CELL;
      const m = Math.hypot(X, Y, Z);
      c = Math.abs(m - SPHERE_R) <= CELL / 2 ? [(X * SPHERE_R) / m, (Y * SPHERE_R) / m, (Z * SPHERE_R) / m] : null;
      centres.set(id, c);
    }
    return c;
  }

  /** The cell owning column (x, z), as a lattice id. */
  function cellAt(x, z) {
    const p = toSphere(x, z);
    let wx = p[0] + WARP * valueNoise3(s, p[0], p[1], p[2], 160, 11);
    let wy = p[1] + WARP * valueNoise3(s, p[0], p[1], p[2], 160, 12);
    let wz = p[2] + WARP * valueNoise3(s, p[0], p[1], p[2], 160, 13);
    const m = SPHERE_R / Math.hypot(wx, wy, wz);
    wx *= m;
    wy *= m;
    wz *= m;
    const bx = Math.floor(wx / CELL);
    const by = Math.floor(wy / CELL);
    const bz = Math.floor(wz / CELL);
    for (const reach of [1, 2]) {
      let best = -1;
      let bd = Infinity;
      for (let dx = -reach; dx <= reach; dx++) {
        for (let dy = -reach; dy <= reach; dy++) {
          for (let dz = -reach; dz <= reach; dz++) {
            const id = id3(bx + dx, by + dy, bz + dz);
            const c = centre3(id);
            if (!c) continue;
            const d = (c[0] - wx) ** 2 + (c[1] - wy) ** 2 + (c[2] - wz) ** 2;
            if (d < bd) {
              bd = d;
              best = id;
            }
          }
        }
      }
      if (best >= 0) return best;
    }
    return -1;
  }

  /** The map position of a cell's centre. */
  function centre(id) {
    let m = mapPos.get(id);
    if (!m) {
      const c = centre3(id);
      m = c ? fromSphere(c[0], c[1], c[2]) : [0, 0];
      mapPos.set(id, m);
    }
    return m;
  }

  /** The cell's ring: 0 is the Wake, BEYOND past the Outlands. Its centre's distance from the Foundry, offset per cell. */
  function ringOf(id) {
    let r = rings.get(id);
    if (r === undefined) {
      const [ix, iy, iz] = unpack(id);
      const [x, z] = centre(id);
      const d = Math.hypot(x, z) + (ihash3(s, ix, iy, iz, 3) - 0.5) * CELL * 0.9;
      r = RINGS.findIndex((ring) => d < ring.outer);
      if (r < 0) r = BEYOND;
      rings.set(id, r);
    }
    return r;
  }

  /** Every cell on the sphere. */
  function cells() {
    const out = [];
    for (let ix = -L; ix <= L; ix++) {
      for (let iy = -L; iy <= L; iy++) {
        for (let iz = -L; iz <= L; iz++) {
          const id = id3(ix, iy, iz);
          if (centre3(id)) out.push(id);
        }
      }
    }
    return out;
  }

  /** A per-cell shade in [0.85, 1.15], as ring_map.py draws it. */
  const shade = (id) => {
    const [ix, iy, iz] = unpack(id);
    return 0.85 + 0.3 * ihash3(s, ix, iy, iz, 99);
  };

  return { cellAt, centre, ringOf, cells, shade, seed };
}

/** The nominal ring for a distance from the Foundry (no per-cell offset). */
export function nominalRing(r) {
  const k = RINGS.findIndex((ring) => r < ring.outer);
  return k < 0 ? BEYOND : k;
}
