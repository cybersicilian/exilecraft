// Hashes and noise.
// hash64/unit are Exile Wilderness's own (RingLayout.java, tools/ring_map.py), so the ring layout matches the game.
// ihash/valueNoise/fbm/ridged are seeded stand-ins for terrain the game reads from Tectonic's noise.

const M = (1n << 64n) - 1n;
const C1 = 0x9e3779b97f4a7c15n;
const C2 = 0xc2b2ae3d27d4eb4fn;
const C3 = 0x165667b19e3779f9n;
const F1 = 0xff51afd7ed558ccdn;
const F2 = 0xc4ceb9fe1a85ec53n;

/** RingLayout's hash: 64-bit, the same bits as the Java and Python versions. */
export function hash64(seed, x, z, salt) {
  let h = (seed ^ (BigInt(x) * C1) ^ (BigInt(z) * C2) ^ (BigInt(salt) * C3)) & M;
  h ^= h >> 33n;
  h = (h * F1) & M;
  h ^= h >> 33n;
  h = (h * F2) & M;
  h ^= h >> 33n;
  return h;
}

/** A hash's top 53 bits as a double in [0, 1). */
export const unit = (h) => Number(h >> 11n) * 2 ** -53;

/** Folds a 64-bit seed to 32 bits for the fast stand-in noise. */
export const seed32 = (seed) => Number(BigInt.asIntN(32, seed ^ (seed >> 32n)));

/** A fast 32-bit hash to [0, 1). */
export function ihash(s, x, z, salt) {
  let h = s ^ Math.imul(x | 0, 0x27d4eb2d) ^ Math.imul(z | 0, 0x165667b1) ^ Math.imul(salt | 0, 0x9e3779b9);
  h = Math.imul(h ^ (h >>> 15), 0x85ebca6b);
  h = Math.imul(h ^ (h >>> 13), 0xc2b2ae35);
  h ^= h >>> 16;
  return (h >>> 0) / 4294967296;
}

const fade = (t) => t * t * (3 - 2 * t);

/** Value noise in [-1, 1] at wavelength `scale` blocks. */
export function valueNoise(s, x, z, scale, salt) {
  const fx = x / scale;
  const fz = z / scale;
  const ix = Math.floor(fx);
  const iz = Math.floor(fz);
  const tx = fade(fx - ix);
  const tz = fade(fz - iz);
  const a = ihash(s, ix, iz, salt);
  const b = ihash(s, ix + 1, iz, salt);
  const c = ihash(s, ix, iz + 1, salt);
  const d = ihash(s, ix + 1, iz + 1, salt);
  const top = a + (b - a) * tx;
  const bot = c + (d - c) * tx;
  return (top + (bot - top) * tz) * 2 - 1;
}

/** Fractal value noise, roughly in [-1, 1]. */
export function fbm(s, x, z, scale, octaves, salt) {
  let sum = 0;
  let amp = 1;
  let norm = 0;
  let f = scale;
  for (let o = 0; o < octaves; o++) {
    sum += amp * valueNoise(s, x, z, f, salt + o * 31);
    norm += amp;
    amp *= 0.5;
    f *= 0.5;
  }
  return sum / norm;
}

/** Ridged noise in [0, 1]: sharp crests where the base noise crosses zero. */
export function ridged(s, x, z, scale, octaves, salt) {
  let sum = 0;
  let amp = 1;
  let norm = 0;
  let f = scale;
  for (let o = 0; o < octaves; o++) {
    const n = 1 - Math.abs(valueNoise(s, x, z, f, salt + o * 17));
    sum += amp * n * n;
    norm += amp;
    amp *= 0.5;
    f *= 0.5;
  }
  return sum / norm;
}

/** A fast 32-bit hash of a 3D lattice point to [0, 1). */
export function ihash3(s, x, y, z, salt) {
  let h = s ^ Math.imul(x | 0, 0x27d4eb2d) ^ Math.imul(y | 0, 0x3c6ef372) ^ Math.imul(z | 0, 0x165667b1) ^ Math.imul(salt | 0, 0x9e3779b9);
  h = Math.imul(h ^ (h >>> 15), 0x85ebca6b);
  h = Math.imul(h ^ (h >>> 13), 0xc2b2ae35);
  h ^= h >>> 16;
  return (h >>> 0) / 4294967296;
}

/** 3D value noise in [-1, 1] at wavelength `scale` blocks: what the generators sample at a sphere point. */
export function valueNoise3(s, x, y, z, scale, salt) {
  const fx = x / scale;
  const fy = y / scale;
  const fz = z / scale;
  const ix = Math.floor(fx);
  const iy = Math.floor(fy);
  const iz = Math.floor(fz);
  const tx = fade(fx - ix);
  const ty = fade(fy - iy);
  const tz = fade(fz - iz);
  const a0 = ihash3(s, ix, iy, iz, salt);
  const a1 = ihash3(s, ix + 1, iy, iz, salt);
  const a2 = ihash3(s, ix, iy + 1, iz, salt);
  const a3 = ihash3(s, ix + 1, iy + 1, iz, salt);
  const b0 = ihash3(s, ix, iy, iz + 1, salt);
  const b1 = ihash3(s, ix + 1, iy, iz + 1, salt);
  const b2 = ihash3(s, ix, iy + 1, iz + 1, salt);
  const b3 = ihash3(s, ix + 1, iy + 1, iz + 1, salt);
  const p0 = a0 + (a1 - a0) * tx;
  const p1 = a2 + (a3 - a2) * tx;
  const q0 = b0 + (b1 - b0) * tx;
  const q1 = b2 + (b3 - b2) * tx;
  const z0 = p0 + (p1 - p0) * ty;
  const z1 = q0 + (q1 - q0) * ty;
  return (z0 + (z1 - z0) * tz) * 2 - 1;
}

/** Fractal 3D value noise, roughly in [-1, 1]; p is a sphere point [x, y, z]. */
export function fbm3(s, p, scale, octaves, salt) {
  let sum = 0;
  let amp = 1;
  let norm = 0;
  let f = scale;
  for (let o = 0; o < octaves; o++) {
    sum += amp * valueNoise3(s, p[0], p[1], p[2], f, salt + o * 31);
    norm += amp;
    amp *= 0.5;
    f *= 0.5;
  }
  return sum / norm;
}

/** Ridged 3D noise in [0, 1]. */
export function ridged3(s, p, scale, octaves, salt) {
  let sum = 0;
  let amp = 1;
  let norm = 0;
  let f = scale;
  for (let o = 0; o < octaves; o++) {
    const n = 1 - Math.abs(valueNoise3(s, p[0], p[1], p[2], f, salt + o * 17));
    sum += amp * n * n;
    norm += amp;
    amp *= 0.5;
    f *= 0.5;
  }
  return sum / norm;
}

export const smoothstep = (a, b, x) => {
  const t = Math.min(1, Math.max(0, (x - a) / (b - a)));
  return t * t * (3 - 2 * t);
};

export const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
