// Reads a world-map export: the JSON that the pack's `/exile_wilderness worldmap` command writes from the real
// generator (docs/worldmap.md, version 1 or 2). The globe draws only what an export holds; nothing here is simulated.

/** Grid element types. A grid is a little-endian array, gzipped, then base64 (docs/worldmap.md). */
const TYPES = { u8: Uint8Array, u16: Uint16Array, i16: Int16Array, i32: Int32Array, f32: Float32Array };

/** @returns {Promise<Uint8Array|Uint16Array|Int16Array|Int32Array|Float32Array>} */
async function unpack(b64, type) {
  const raw = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
  const body = new Blob([raw]).stream().pipeThrough(new DecompressionStream('gzip'));
  const bytes = await new Response(body).arrayBuffer();
  const T = TYPES[type];
  return new T(bytes, 0, bytes.byteLength / T.BYTES_PER_ELEMENT); // every browser that runs this is little-endian
}

/**
 * The export at `source` (a URL or a File), its grids decoded. Version 1 holds the overworld's grids, biomes, regions
 * and rings; version 2 adds the lower layers' maps, the places, the named geography and the drainage plan's water.
 */
export async function loadExport(source, progress = () => {}) {
  progress('Reading the world-map export');
  const json = typeof source === 'string' ? await (await fetch(source)).json() : JSON.parse(await source.text());
  if (!json.grids || !json.biomes) throw new Error('This is not a world-map export (no grids or biomes).');
  progress('Unpacking its grids');
  const g = json.grids;
  const grid = {
    size: json.size,
    step: json.step,
    origin: json.origin,
    biome: await unpack(g.biome, 'u16'),
    height: await unpack(g.height, 'i16'),
    region: await unpack(g.region, 'u16'),
    ring: await unpack(g.ring, 'u8'),
    water: g.water ? await unpack(g.water, 'u8') : null, // the drainage plan's water per sample (#1627)
  };
  const D = json.drainage;
  const drainage = D
    ? { ...D, kind: await unpack(D.kind, 'u8'), down: await unpack(D.down, 'u8'), catchment: await unpack(D.catchment, 'f32') }
    : null;
  const maps = [];
  for (const m of json.maps || []) {
    maps.push({ ...m, biome: await unpack(m.grids.biome, 'u16'), height: await unpack(m.grids.height, 'i16') });
  }
  const places = json.places ? { ...json.places, at: await unpack(json.places.at, 'i32') } : null;
  return {
    meta: {
      version: json.version,
      dimension: json.dimension,
      seed: String(json.seed),
      made: json.made,
      millis: json.millis,
      seaLevel: json.seaLevel ?? 63,
      border: json.border,
      sea: json.sea || null,
      VOID: json.void ?? 65535,
    },
    biomes: json.biomes,
    regions: json.regions || [],
    rings: json.rings || [],
    grid,
    maps,
    layers: json.globe ? json.globe.layers : [],
    places,
    names: json.names || null,
    drainage,
    holdings: json.holdings || null,
  };
}
