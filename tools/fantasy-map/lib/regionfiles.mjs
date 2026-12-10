// What a live world has generated: the chunks present in its region files. A region file's first 4 KiB is a table
// of 1,024 chunk locations; a non-zero entry means the chunk is saved. Nothing past the header is read.
import { existsSync, readdirSync, openSync, readSync, closeSync } from 'node:fs';

/** @returns {{origin: number, size: number, chunks: Uint8Array, count: number} | null} chunk cells over [-extent, extent] */
export function generatedChunks(world, extent, say) {
  const dir = `${world}/region`;
  if (!existsSync(dir)) return null;
  const size = Math.ceil((2 * extent) / 16);
  const origin = -Math.ceil(extent / 16);
  const chunks = new Uint8Array(size * size);
  const head = Buffer.alloc(4096);
  let count = 0;
  let files = 0;
  for (const f of readdirSync(dir)) {
    const m = /^r\.(-?\d+)\.(-?\d+)\.mca$/.exec(f);
    if (!m) continue;
    const fd = openSync(`${dir}/${f}`, 'r');
    const got = readSync(fd, head, 0, 4096, 0);
    closeSync(fd);
    if (got < 4096) continue;
    files++;
    for (let e = 0; e < 1024; e++) {
      if (head.readUInt32BE(e * 4) === 0) continue;
      const ci = +m[1] * 32 + (e % 32) - origin;
      const cj = +m[2] * 32 + (e >> 5) - origin;
      if (ci < 0 || cj < 0 || ci >= size || cj >= size) continue;
      chunks[cj * size + ci] = 1;
      count++;
    }
  }
  say(`world: ${count} chunks generated in ${files} region files`);
  return { origin: origin * 16, size, chunks, count };
}
