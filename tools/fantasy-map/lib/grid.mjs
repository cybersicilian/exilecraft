// Lookups on a terrain model's grid ({origin, cell, size}; cell (i, j) covers origin + i * cell onward).

/** @param {{grid: {origin: number, cell: number, size: number}}} t */
export function gridOf(t) {
  const { origin, cell, size } = t.grid;
  const at = (x, z) => {
    const i = Math.floor((x - origin) / cell);
    const j = Math.floor((z - origin) / cell);
    return i < 0 || j < 0 || i >= size || j >= size ? -1 : j * size + i;
  };
  const pos = (k) => [origin + ((k % size) + 0.5) * cell, origin + (Math.floor(k / size) + 0.5) * cell];
  /** Cells within `r` cells of k, nearest first. */
  function* around(k, r) {
    const i0 = k % size;
    const j0 = Math.floor(k / size);
    const offs = [];
    for (let dj = -r; dj <= r; dj++) for (let di = -r; di <= r; di++) if (di * di + dj * dj <= r * r) offs.push([di, dj]);
    offs.sort((a, b) => a[0] ** 2 + a[1] ** 2 - b[0] ** 2 - b[1] ** 2);
    for (const [di, dj] of offs) {
      const i = i0 + di;
      const j = j0 + dj;
      if (i >= 0 && j >= 0 && i < size && j < size) yield j * size + i;
    }
  }
  return { at, pos, around, size, cell, origin };
}
