// Seeded hashes and value noise for the hand-drawn look: wobbling coasts and borders, paper grain, glyph jitter.
// The same world point always gives the same value, so adjacent tiles agree at their seams.

/** A 32-bit integer hash of (x, z, salt) to [0, 1). */
export function hash(x, z, salt) {
  let h = Math.imul(x | 0, 0x27d4eb2d) ^ Math.imul(z | 0, 0x165667b1) ^ Math.imul(salt | 0, 0x9e3779b1);
  h = Math.imul(h ^ (h >>> 15), 0x85ebca6b);
  h = Math.imul(h ^ (h >>> 13), 0xc2b2ae35);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}

const fade = (t) => t * t * (3 - 2 * t);

/** Value noise at a world point on a lattice of `scale` blocks, in [-1, 1]. */
export function noise(x, z, scale, salt) {
  const fx = x / scale;
  const fz = z / scale;
  const ix = Math.floor(fx);
  const iz = Math.floor(fz);
  const tx = fade(fx - ix);
  const tz = fade(fz - iz);
  const a = hash(ix, iz, salt);
  const b = hash(ix + 1, iz, salt);
  const c = hash(ix, iz + 1, salt);
  const d = hash(ix + 1, iz + 1, salt);
  return 2 * (a + (b - a) * tx + (c - a) * tz + (a - b - c + d) * tx * tz) - 1;
}

/** Two octaves: the wobble of a drawn line. */
export const wobble = (x, z, scale, salt) => noise(x, z, scale, salt) * 0.7 + noise(x, z, scale / 3, salt + 17) * 0.3;
