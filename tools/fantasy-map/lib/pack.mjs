// Grids in the atlas bundle: a little-endian typed array, gzipped, then base64 (the world-map export's encoding,
// docs/worldmap.md), so one decoder reads both.
import { gzipSync, gunzipSync } from 'node:zlib';

/** @param {ArrayBufferView} a */
export function packGrid(a) {
  return gzipSync(Buffer.from(a.buffer, a.byteOffset, a.byteLength), { level: 9 }).toString('base64');
}

const TYPES = { u8: Uint8Array, u16: Uint16Array, i16: Int16Array, i32: Int32Array, f32: Float32Array };

/** @param {string} b64 @param {keyof typeof TYPES} type */
export function unpackGrid(b64, type) {
  const raw = gunzipSync(Buffer.from(b64, 'base64'));
  const T = TYPES[type];
  const copy = new Uint8Array(raw.byteLength);
  copy.set(raw);
  return new T(copy.buffer, 0, copy.byteLength / T.BYTES_PER_ELEMENT);
}
