// The overworld is a sphere of radius 3,189 (docs/globe.md), and the map is its azimuthal-equidistant projection
// round the Foundry, the north pole: a point's distance from the centre is its true distance from the pole, and the
// rim at pi x 3,189 = 10,019 is the south pole. Every generator here works on the ball and the map only draws it
// (docs/globe.md § Generated on the sphere):
//   1. fields (terrain, climate, warps) are sampled at the sphere point, never at the map's (x, z);
//   2. distances are great-circle: spacing, reach, route lengths;
//   3. cells are laid on the sphere;
//   4. amounts per area count sphere area: a map block r out stands for areaScale(r) blocks of ball.
// Pure geometry, no generator state: the same calls serve every layer, each with its own radius.

export const SPHERE_R = 3189; // rings/overworld.json boundary_sea.sphere_radius
export const POLE = Math.PI * SPHERE_R; // 10,019: the rim, which is the south pole

/** Sphere area per map area at distance r from the centre: 1 at the Foundry, 0.64 at the equator, 0 at the pole. */
export function areaScale(r, R = SPHERE_R) {
  if (r < 1e-6) return 1;
  return Math.max(0, Math.sin(r / R) / (r / R));
}

/** The sphere point (blocks; +Y toward the Foundry) a map position stands for. */
export function toSphere(x, z, R = SPHERE_R) {
  const r = Math.hypot(x, z);
  const t = areaScale(r, R);
  return [x * t, R * Math.cos(r / R), z * t];
}

/** The map position of a sphere point (any length; only its direction counts). The south pole maps due south. */
export function fromSphere(X, Y, Z, R = SPHERE_R) {
  const m = Math.hypot(X, Y, Z) || 1;
  const phi = Math.acos(Math.max(-1, Math.min(1, Y / m)));
  const h = Math.hypot(X, Z);
  const r = R * phi;
  return h > 1e-9 ? [(X / h) * r, (Z / h) * r] : [0, phi > 1.5 ? r : 0];
}

/** Great-circle distance between two map positions. */
export function arc(ax, az, bx, bz, R = SPHERE_R) {
  const a = toSphere(ax, az, R);
  const b = toSphere(bx, bz, R);
  return arcOf(a, b, R);
}

/** Great-circle distance between two sphere points on radius R. */
export function arcOf(a, b, R = SPHERE_R) {
  const chord = Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
  return 2 * R * Math.asin(Math.min(1, chord / (2 * R)));
}

/** The squared chord that spans a great-circle distance: compare squared chords instead of calling arc in a loop. */
export function chord2For(d, R = SPHERE_R) {
  const c = 2 * R * Math.sin(Math.min(Math.PI, d / R) / 2);
  return c * c;
}

/** Squared chord between two sphere points. */
export const chord2 = (a, b) => (a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2 + (a[2] - b[2]) ** 2;

/**
 * The true length of a short step (dx, dz) on the map at (x, z): the radial part is true, the part along the rim
 * shrinks by areaScale(r). With `frame` precomputed for a grid ({ux, uz, k} per cell), see metricFrame.
 */
export function stepLen(x, z, dx, dz, R = SPHERE_R) {
  const r = Math.hypot(x, z);
  if (r < 1e-6) return Math.hypot(dx, dz);
  const ux = x / r;
  const uz = z / r;
  const k = areaScale(r, R);
  const dr = ux * dx + uz * dz;
  const dt = ux * dz - uz * dx;
  return Math.sqrt(dr * dr + k * k * dt * dt);
}

/**
 * Per-cell metric for a square grid of n x n cells of `step` blocks over [-half, half]: the radial unit (ux, uz),
 * the rim factor k, and the sphere point (sx, sy, sz), so placers measure true lengths without trig in their loops.
 */
export function metricFrame(n, step, half, R = SPHERE_R) {
  const N2 = n * n;
  const f = { ux: new Float32Array(N2), uz: new Float32Array(N2), k: new Float32Array(N2), sx: new Float32Array(N2), sy: new Float32Array(N2), sz: new Float32Array(N2) };
  for (let j = 0; j < n; j++) {
    for (let i = 0; i < n; i++) {
      const c = j * n + i;
      const x = -half + (i + 0.5) * step;
      const z = -half + (j + 0.5) * step;
      const r = Math.hypot(x, z);
      f.ux[c] = r > 1e-6 ? x / r : 1;
      f.uz[c] = r > 1e-6 ? z / r : 0;
      f.k[c] = areaScale(r, R);
      const p = toSphere(x, z, R);
      f.sx[c] = p[0];
      f.sy[c] = p[1];
      f.sz[c] = p[2];
    }
  }
  /** True length of the grid step (di, dj) leaving cell c, in blocks. */
  f.len = (c, di, dj) => {
    const dr = f.ux[c] * di + f.uz[c] * dj;
    const dt = f.ux[c] * dj - f.uz[c] * di;
    return step * Math.sqrt(dr * dr + f.k[c] * f.k[c] * dt * dt);
  };
  /** Straight-line (chord) distance between two cells' sphere points: never more than the true path. */
  f.chord = (a, b) => Math.hypot(f.sx[a] - f.sx[b], f.sy[a] - f.sy[b], f.sz[a] - f.sz[b]);
  return f;
}

// Latitude and longitude as the game shows them (docs/globe.md § Coordinates; Exile's rules `world/Geo`): 90° N at the
// Foundry, the equator half the pole distance out, 90° S at the rim; longitude east positive from the meridian due
// south (+z) of the Foundry, 180° due north (−z). A layer passes its own pole distance (its disc).

/** Degrees north (+) and east (+) of a map position, over the pole when it lies past the rim. */
export function latLong(x, z, pole = POLE) {
  let r = Math.hypot(x, z);
  let lon = r < 1e-9 ? 0 : (Math.atan2(x, z) * 180) / Math.PI;
  if (r > pole) {
    r = Math.max(0, 2 * pole - r);
    lon += lon > 0 ? -180 : 180;
  }
  if (lon <= -180) lon += 360;
  return { lat: 90 - (180 * r) / pole, lon };
}

const hemisphere = (v, d, pos, neg, plain) => {
  const units = Math.round(Math.abs(v) * 10 ** d);
  const text = `${(units / 10 ** d).toFixed(d)}°`;
  return units === 0 || plain(units) ? text : `${text} ${v > 0 ? pos : neg}`;
};
/** `12.35° N`, no letter on the equator. */
export const latText = (lat, d = 2) => hemisphere(lat, d, 'N', 'S', () => false);
/** `45.68° E`, no letter on the prime meridian or its antimeridian. */
export const lonText = (lon, d = 2) => hemisphere(lon, d, 'E', 'W', (u) => u === 180 * 10 ** d);
/** `12.35° N, 45.68° E` for a map position. */
export function geoText(x, z, pole = POLE, d = 2) {
  const { lat, lon } = latLong(x, z, pole);
  return `${latText(lat, d)}, ${lonText(lon, d)}`;
}
