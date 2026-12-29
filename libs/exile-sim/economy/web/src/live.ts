// The economy page's live link (docs/economy.md § Seeing it outside the game, #2127): subscribes to a
// server's world database (?db=exile-<uuid>, on Maincloud by default) with the client SDK and hands the page a snapshot in the same shape the game
// writes (Exile Commons `EconomyView`), again each time the reducers change its rows. Built into
// libs/exile-sim/view/js/economy-live.js by `npm run build` (see ../README.md); the page itself needs no build.
import { DbConnection, tables } from './module_bindings';
import { rebuild, type Rows, type Snapshot, type Day, type WorldRow } from './shape';

export const MAINCLOUD = 'wss://maincloud.spacetimedb.com';
export const DATABASE = 'exile-sim';
/** Rows that change in one transaction arrive together; redraw at most this often. */
const SETTLE_MS = 250;

export interface WorldChoice { key: string; label: string }

export interface Follow {
  host?: string;
  database?: string;
  world?: string;
  onWorlds(worlds: WorldChoice[], chosen: string, pick: (key: string) => void): void;
  onSnapshot(snap: Snapshot, history: Day[], from: string): void;
  onLost(reason: string): void;
}

/** Connects, subscribes to every economy table, and calls back with the chosen world as it changes. */
export function follow(f: Follow): void {
  const database = f.database ?? DATABASE;
  const where = (f.host ?? MAINCLOUD) === MAINCLOUD ? 'Maincloud' : (f.host ?? '').replace(/^wss?:\/\//, '');
  let chosen = '';
  let timer: ReturnType<typeof setTimeout> | undefined;
  let conn: DbConnection | undefined;

  const all = (): Rows => {
    const db = conn!.db;
    return {
      worlds: [...db.econ_world.iter()] as WorldRow[],
      goods: [...db.econ_good.iter()],
      towns: [...db.econ_town.iter()],
      markets: [...db.econ_market.iter()],
      people: [...db.econ_person.iter()],
      drivers: [...db.econ_driver.iter()],
      roads: [...db.econ_road.iter()],
      caravans: [...db.econ_caravan.iter()],
      recipes: [...db.econ_recipe.iter()],
      processes: [...db.econ_process.iter()],
      prices: [...db.econ_price.iter()],
      lines: [...db.factory_line.iter()],
      stores: [...db.factory_store.iter()],
      stages: [...db.factory_stage.iter()],
    };
  };

  const draw = (): void => {
    timer = undefined;
    const rows = all();
    const worlds = [...rows.worlds].sort((a, b) =>
      Number(a.sample) - Number(b.sample) || Number(b.pushedAt.microsSinceUnixEpoch - a.pushedAt.microsSinceUnixEpoch));
    if (!worlds.length) return;
    if (!worlds.some((w) => w.key === chosen)) {
      chosen = (f.world && worlds.find((w) => w.name === f.world)?.key) || worlds[0].key;
    }
    f.onWorlds(worlds.map((w) => ({ key: w.key, label: w.sample ? `${w.name} (sample)` : w.name })), chosen, (k) => {
      chosen = k;
      draw();
    });
    const w = worlds.find((x) => x.key === chosen)!;
    const { snap, history } = rebuild(rows, w);
    const heard = Date.now() - Number(w.heardAt.microsSinceUnixEpoch / 1000n) < 60_000;
    const how = w.sample ? 'running on its own clock' : heard ? 'running on the game\'s clock' : 'the game is off: standing still';
    f.onSnapshot(snap, history, `${where} ${database} · ${how}`);
  };
  const soon = (): void => {
    if (timer === undefined) timer = setTimeout(draw, SETTLE_MS);
  };

  conn = DbConnection.builder()
    .withUri(f.host ?? MAINCLOUD)
    .withDatabaseName(database)
    .onConnect((c) => {
      c.subscriptionBuilder()
        .onApplied(draw)
        .onError(() => f.onLost('subscription refused'))
        .subscribe([
          tables.econ_world, tables.econ_good, tables.econ_town, tables.econ_market, tables.econ_person,
          tables.econ_driver, tables.econ_road, tables.econ_caravan, tables.econ_recipe, tables.econ_process, tables.econ_price,
          tables.factory_line, tables.factory_store, tables.factory_stage,
        ]);
    })
    .onConnectError((_c, e) => f.onLost(String(e?.message ?? e)))
    .onDisconnect(() => f.onLost('disconnected'))
    .build();
  for (const t of [conn.db.econ_world, conn.db.econ_good, conn.db.econ_town, conn.db.econ_market,
    conn.db.econ_person, conn.db.econ_driver, conn.db.econ_road, conn.db.econ_caravan, conn.db.econ_recipe, conn.db.econ_process,
    conn.db.econ_price, conn.db.factory_line, conn.db.factory_store, conn.db.factory_stage]) {
    t.onInsert(soon);
    t.onDelete(soon);
    if ('onUpdate' in t) (t as { onUpdate: (cb: () => void) => void }).onUpdate(soon);
  }
}
