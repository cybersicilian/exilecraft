// Where a world's record comes from. Everything else reads what this returns and never asks how it got here, so a live
// world (SpacetimeDB, #1755) is one more function beside openHistory.

/**
 * @typedef {{turn: number, state: object, towns: object[]}} Snapshot  the records as they stood when `turn` began
 * @typedef {{name: string, lands: object[], config: object, start: number, end: number,
 *            snapshots: Snapshot[], events: object[]}} World
 */

/**
 * Reads a recorded history: JSON lines, gzipped or not (libs/exile-sim/rules' golden histories). The first line is the
 * start; each other line a turn's events, some with the state and towns that turn left.
 * @returns {Promise<World>}
 */
export async function openHistory(name, blob) {
  const magic = new Uint8Array(await blob.slice(0, 2).arrayBuffer());
  const zipped = magic[0] === 0x1f && magic[1] === 0x8b;
  const stream = zipped ? blob.stream().pipeThrough(new DecompressionStream('gzip')) : blob.stream();
  const lines = (await new Response(stream).text()).split('\n').filter(Boolean);
  const first = JSON.parse(lines[0]);
  if (!first.state || !first.world?.lands) throw new Error(`${name} is not a recorded history`);
  const snapshots = [{ turn: first.state.turn, state: first.state, towns: first.world.towns }];
  const events = [];
  let end = first.state.turn;
  for (const line of lines.slice(1)) {
    const t = JSON.parse(line);
    for (const e of t.events) events.push({ ...e, turn: t.turn });
    end = t.turn + 1;
    if (t.next) {
      snapshots.push({ turn: t.next.turn, state: t.next, towns: (t.after ?? t.input ?? first.world).towns });
    }
  }
  return { name, lands: first.world.lands, config: first.config, start: first.state.turn, end, snapshots, events };
}

/** The last snapshot at or before a turn. */
export function snapshotAt(world, turn) {
  let best = world.snapshots[0];
  for (const s of world.snapshots) if (s.turn <= turn) best = s;
  return best;
}
