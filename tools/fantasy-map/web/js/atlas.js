// The atlas bundle (tools/fantasy-map/build.mjs): loaded, its grids decoded, and the lookups every painter shares.

const TYPES = { u8: Uint8Array, u16: Uint16Array, i16: Int16Array };

async function unpack(b64, type) {
  const raw = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
  const body = new Blob([raw]).stream().pipeThrough(new DecompressionStream('gzip'));
  const bytes = await new Response(body).arrayBuffer();
  return new TYPES[type](bytes);
}

/** Fetches with progress in bytes (the bundle comes without a length). */
async function fetchText(url, progress) {
  const res = await fetch(url);
  if (!res.ok || !res.body) throw new Error(`${url}: ${res.status}`);
  const reader = res.body.getReader();
  const parts = [];
  let got = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    parts.push(value);
    got += value.length;
    progress(got);
  }
  return new TextDecoder().decode(await new Blob(parts).arrayBuffer());
}

/** Distance in cells from each still-water cell to the nearest land (two-pass chamfer), 0 on land. */
function shoreDistance(N, still) {
  const d = new Float32Array(N * N);
  const BIG = 1e6;
  for (let k = 0; k < N * N; k++) d[k] = still[k] ? BIG : 0;
  const D = 1.414;
  for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) {
    const k = j * N + i;
    if (!d[k]) continue;
    let v = d[k];
    if (i > 0) v = Math.min(v, d[k - 1] + 1);
    if (j > 0) v = Math.min(v, d[k - N] + 1, i > 0 ? d[k - N - 1] + D : BIG, i < N - 1 ? d[k - N + 1] + D : BIG);
    d[k] = v;
  }
  for (let j = N - 1; j >= 0; j--) for (let i = N - 1; i >= 0; i--) {
    const k = j * N + i;
    if (!d[k]) continue;
    let v = d[k];
    if (i < N - 1) v = Math.min(v, d[k + 1] + 1);
    if (j < N - 1) v = Math.min(v, d[k + N] + 1, i < N - 1 ? d[k + N + 1] + D : BIG, i > 0 ? d[k + N - 1] + D : BIG);
    d[k] = v;
  }
  return d;
}

/** Chaikin's corner cutting on a flat [x, z, attr] line, twice: a drawn line rather than a staircase. */
function smooth(pts) {
  let p = pts;
  for (let it = 0; it < 2; it++) {
    if (p.length < 9) return p;
    const out = [p[0], p[1], p[2]];
    for (let i = 0; i + 3 < p.length; i += 3) {
      out.push(0.75 * p[i] + 0.25 * p[i + 3], 0.75 * p[i + 1] + 0.25 * p[i + 4], p[i + 2]);
      out.push(0.25 * p[i] + 0.75 * p[i + 3], 0.25 * p[i + 1] + 0.75 * p[i + 4], p[i + 5]);
    }
    out.push(p[p.length - 3], p[p.length - 2], p[p.length - 1]);
    p = out;
  }
  return p;
}

const bboxOf = (pts) => {
  let x0 = Infinity, z0 = Infinity, x1 = -Infinity, z1 = -Infinity;
  for (let i = 0; i < pts.length; i += 3) {
    x0 = Math.min(x0, pts[i]); x1 = Math.max(x1, pts[i]);
    z0 = Math.min(z0, pts[i + 1]); z1 = Math.max(z1, pts[i + 1]);
  }
  return [x0, z0, x1, z1];
};

export async function loadAtlas(url, progress) {
  const json = JSON.parse(await fetchText(url, progress));
  if (json.format !== 'exile-atlas 1') throw new Error('not an atlas bundle');
  const { origin, cell, size: N } = json.grid;
  const height = await unpack(json.grids.height, 'i16');
  const water = await unpack(json.grids.water, 'u8');
  const biome = await unpack(json.grids.biome, 'u16');
  const region = await unpack(json.grids.region, 'u16');
  const hasStreams = json.streams.length > 0;
  const still = new Uint8Array(N * N);
  for (let k = 0; k < N * N; k++) {
    const w = water[k];
    still[k] = w === 1 ? 1 : w === 2 ? 2 : w === 3 && !hasStreams ? 2 : 0;
  }
  const H = new Float32Array(height);
  const glyph = new Uint8Array(json.biomes.map((b) => b.glyph));
  const A = {
    ...json, N, origin, cell, E: json.extent, height: H, water, still, biome, region, glyph,
    shore: shoreDistance(N, still),
    chunkCells: json.chunks ? await unpack(json.chunks.cells, 'u8') : null,
    streams: json.streams.map((s) => { const pts = smooth(s.pts); return { pts, box: bboxOf(pts), w: Math.max(...pts.filter((_, i) => i % 3 === 2)) }; }),
    roads: json.roads.map((r) => { const pts = smooth(r.pts); return { ...r, pts, box: bboxOf(pts) }; }),
  };
  /** The grid cell holding a block position, or -1 off the grid. */
  A.at = (x, z) => {
    const i = Math.floor((x - origin) / cell);
    const j = Math.floor((z - origin) / cell);
    return i < 0 || j < 0 || i >= N || j >= N ? -1 : j * N + i;
  };
  /** Bilinear read of a grid at a block position (cell centres), clamped at the edges. */
  A.bil = (arr, x, z) => {
    let fx = (x - origin) / cell - 0.5;
    let fz = (z - origin) / cell - 0.5;
    fx = Math.max(0, Math.min(N - 1.001, fx));
    fz = Math.max(0, Math.min(N - 1.001, fz));
    const i = fx | 0;
    const j = fz | 0;
    const tx = fx - i;
    const tz = fz - j;
    const k = j * N + i;
    const a = arr[k], b = arr[k + 1], c = arr[k + N], d = arr[k + N + 1];
    return a + (b - a) * tx + (c - a) * tz + (a - b - c + d) * tx * tz;
  };
  /** 1 where the cell is open or lake water, for the coastline's field. */
  A.wet = new Float32Array(N * N);
  for (let k = 0; k < N * N; k++) A.wet[k] = still[k] ? 1 : 0;
  A.chunkAt = (x, z) => {
    if (!A.chunkCells) return 1;
    const C = json.chunks;
    const i = Math.floor((x - C.origin) / 16);
    const j = Math.floor((z - C.origin) / 16);
    return i < 0 || j < 0 || i >= C.size || j >= C.size ? 0 : A.chunkCells[j * C.size + i];
  };
  return A;
}
