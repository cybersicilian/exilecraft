// Streams as ink lines: a drainage grid (each cell's downstream neighbour and catchment) walked into polylines,
// from every head down to a confluence, a lake or the sea. Shared by the simulation and a real export's plan.

/**
 * @param {{size: number, origin: number, cell: number, stream: (k: number) => boolean,
 *   down: (k: number) => number, acc: (k: number) => number, minAcc: number}} g
 * @returns {{pts: number[]}[]} each polyline's points as flat [x, z, width class 1-6, ...]
 */
export function streamLines(g) {
  const n = g.size * g.size;
  const keep = (k) => g.stream(k) && g.acc(k) >= g.minAcc;
  const fed = new Uint8Array(n);
  for (let k = 0; k < n; k++) {
    if (!keep(k)) continue;
    const d = g.down(k);
    if (d >= 0) fed[d] = 1;
  }
  const seen = new Uint8Array(n);
  const width = (a) => Math.max(1, Math.min(6, Math.round(Math.log2(a / g.minAcc) / 1.6) + 1));
  const pos = (k) => [g.origin + ((k % g.size) + 0.5) * g.cell, g.origin + (Math.floor(k / g.size) + 0.5) * g.cell];
  const heads = [];
  for (let k = 0; k < n; k++) if (keep(k) && !fed[k]) heads.push(k);
  const lines = [];
  for (const h of heads) {
    const pts = [];
    let k = h;
    let guard = 0;
    while (k >= 0 && guard++ < n) {
      const [x, z] = pos(k);
      pts.push(Math.round(x), Math.round(z), width(g.acc(k)));
      if (seen[k] || !keep(k)) break; // joined a line already drawn, or reached still water
      seen[k] = 1;
      k = g.down(k);
    }
    if (pts.length >= 6) lines.push({ pts });
  }
  return lines;
}

/** Douglas-Peucker on a flat [x, z, w] line, keeping every change of width class. */
export function simplify(pts, tol) {
  const m = pts.length / 3;
  if (m < 3) return pts;
  const keepIt = new Uint8Array(m);
  keepIt[0] = keepIt[m - 1] = 1;
  for (let i = 1; i < m; i++) if (pts[i * 3 + 2] !== pts[i * 3 - 1]) keepIt[i] = keepIt[i - 1] = 1;
  const stack = [[0, m - 1]];
  while (stack.length) {
    const [a, b] = stack.pop();
    let best = -1;
    let bd = tol;
    const ax = pts[a * 3], az = pts[a * 3 + 1], bx = pts[b * 3], bz = pts[b * 3 + 1];
    const len = Math.hypot(bx - ax, bz - az) || 1;
    for (let i = a + 1; i < b; i++) {
      const d = Math.abs((bx - ax) * (az - pts[i * 3 + 1]) - (ax - pts[i * 3]) * (bz - az)) / len;
      if (d > bd) { bd = d; best = i; }
    }
    if (best >= 0) { keepIt[best] = 1; stack.push([a, best], [best, b]); }
  }
  const out = [];
  for (let i = 0; i < m; i++) if (keepIt[i]) out.push(pts[i * 3], pts[i * 3 + 1], pts[i * 3 + 2]);
  return out;
}
