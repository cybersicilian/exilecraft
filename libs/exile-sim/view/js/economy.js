// The economy page (docs/economy.md § Seeing it outside the game): follows the economy live in its SpacetimeDB
// database on Maincloud (economy-live.js), as the game pushes it and the schedule runs its days. When Maincloud can't
// be reached it falls back, and says so, to the snapshot the game writes into its save (<world>/exile/economy.json and
// economy-history.jsonl), then to made-up sample towns under a plain banner. Plain tables; a row picks a town.

import { esc, words } from './names.js';

/**
 * @typedef {{good: string, stock: number, target: number, perDay: number, need: boolean, ratio: number, price: number,
 *            reserve: number, met?: number}} Row
 * @typedef {{trait: string, people: number, adds: Object<string, number>, scale: number}} Driver
 * @typedef {{id: string, trade?: string, specialist?: string, child: boolean, purse: number, wage: number, mood: number,
 *            needsMet?: number, wantsMet?: number, level?: number, doing?: string, made?: number}} Person
 * @typedef {{id: string, name: string, tier: string, population: number, treasury: number, mood: number,
 *            dimension: string, x: number, z: number, market: Row[], demand: Driver[], people?: Person[],
 *            purses?: number, wages?: number, spent?: number, alms?: number}} Town
 * @typedef {{a: string, b: string, kind: string, length: number, carries: boolean, cargoPerDay: number, owed: number}} Link
 * @typedef {{from: string, to: string, good: string, units: number, received: number, paid: number, owed: number,
 *            toll: number, onRoad?: boolean, arrivesIn?: number}} Shipment
 * @typedef {{version: number, world: string, day: number, priceLevel: number,
 *            goods: {id: string, base: number, kind: string, food: boolean, minTier: string}[],
 *            towns: Town[], links: Link[], shipments: Shipment[], factories?: Factory[]}} Snapshot
 * @typedef {{line: string, name: string, x: number, z: number, held: boolean, seq: number,
 *            stages: {stage: string, kind: string, running: number}[],
 *            stores: {store: string, good: string, amount: number, capacity: number, whole: boolean}[]}} Factory
 * @typedef {{day: number, priceLevel: number, towns: Object<string, Object<string, number>>}} Day
 */

const VERSION = 1;
const SAVE = '.world/economy.json';
const SAMPLE = 'economy-sample.json';
const HISTORY = ['.world/economy-history.jsonl'];
const REFRESH_MS = 60_000;
/** How long to wait for Maincloud before falling back. */
const LIVE_WAIT_MS = 12_000;
const params = new URLSearchParams(location.search);
const $ = (id) => document.getElementById(id);

/** @type {{snap: Snapshot|null, history: Day[], town: string|null, tab: string, search: string, sort: [number, number]|null, from: string|null, fallback: string}} */
const view = { snap: null, history: [], town: null, tab: 'Market', search: '', sort: null, from: null, fallback: '' };

const copper = (c) => {
  const n = Math.round(c);
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(2)} ◆`;
  if (n >= 10_000) return `${(n / 10_000).toFixed(1)} sapph.`;
  if (n >= 100) return `${(n / 100).toFixed(n >= 1000 ? 0 : 1)} topaz`;
  return `${n} garnet${n === 1 ? '' : 's'}`;
};
const pct = (v) => `${Math.round(v * 100)}%`;
const fixed = (v, d = 1) => (Number.isFinite(v) ? v.toFixed(d) : '—');
const townName = (id) => view.snap?.towns.find((t) => t.id === id)?.name ?? id.slice(0, 8);
const selected = () => view.snap?.towns.find((t) => t.id === view.town) ?? null;
const heat = (ratio) => (ratio >= 1.25 ? 'dear' : ratio <= 0.8 ? 'cheap' : '');

/** A column: heading, the value to sort and search by, and the cell's HTML. */
const col = (head, get, show = (r) => esc(String(get(r))), num = false) => ({ head, get, show, num });
const n = (head, get, show) => col(head, get, show ?? ((r) => esc(String(get(r)))), true);

const TABS = {
  Market: {
    rows: () => selected()?.market ?? [],
    cols: () => [
      col('Good', (r) => r.good, (r) => `<span class="${r.need ? 'need' : 'want'}" title="${r.need ? 'need' : 'want'}">${r.need ? '●' : '○'}</span> ${esc(words(r.good))}`),
      n('In store', (r) => r.stock, (r) => fixed(r.stock)),
      n('Wanted in store', (r) => r.target, (r) => fixed(r.target)),
      n('Days held', (r) => (r.perDay > 0 ? r.stock / r.perDay : Infinity), (r) => (r.perDay > 0 ? fixed(r.stock / r.perDay) : '—')),
      n('Used a day', (r) => r.perDay, (r) => fixed(r.perDay, 2)),
      n('Price', (r) => r.price, (r) => `<span class="${heat(r.ratio)}">${esc(copper(r.price))}</span>`),
      n('Against base', (r) => r.ratio, (r) => `<span class="${heat(r.ratio)}">×${fixed(r.ratio, 2)}</span>`),
      n('Met yesterday', (r) => r.met ?? -1, (r) => (r.met === undefined ? '' : `${pct(r.met)}<i class="bar${r.met < 0.7 ? ' low' : ''}" style="width:${Math.round(r.met * 40)}px"></i>`)),
      n('Kept back', (r) => r.reserve, (r) => (r.reserve > 0 ? fixed(r.reserve) : '')),
      col('Over time', (r) => r.good, (r) => spark(view.town, r.good)),
    ],
  },
  People: {
    rows: () => selected()?.people ?? [],
    cols: () => [
      col('Who', (r) => r.specialist ?? r.trade ?? (r.child ? 'child' : 'no trade'),
        (r) => esc(words((r.specialist ?? '').split(':').pop() || r.trade || (r.child ? 'child' : 'no trade')))),
      n('Level', (r) => r.level ?? 0, (r) => (r.level ? String(r.level) : '')),
      col('Doing', (r) => r.doing ?? '', (r) => esc(r.doing ?? '')),
      n('Made this shift', (r) => r.made ?? 0, (r) => (r.made ? fixed(r.made, 0) : '')),
      n('Purse', (r) => r.purse, (r) => esc(copper(r.purse))),
      n('Last wage', (r) => r.wage, (r) => (r.wage ? esc(copper(r.wage)) : '')),
      n('Needs met', (r) => r.needsMet ?? -1, (r) => (r.needsMet === undefined ? '' : `<span class="${r.needsMet < 0.7 ? 'dear' : ''}">${pct(r.needsMet)}</span>`)),
      n('Wants met', (r) => r.wantsMet ?? -1, (r) => (r.wantsMet === undefined ? '' : pct(r.wantsMet))),
      n('Mood', (r) => r.mood, (r) => fixed(r.mood, 0)),
    ],
  },
  'Who wants what': {
    rows: () => selected()?.demand ?? [],
    cols: () => [
      col('Trait', (r) => r.trait, (r) => esc(r.trait.replace(':', ': '))),
      n('People', (r) => r.people),
      col('Each adds a day', (r) => Object.keys(r.adds).join(' '),
        (r) => esc(Object.entries(r.adds).map(([g, v]) => `${words(g)} ${v}`).join(', ') + (r.scale !== 1 ? `${Object.keys(r.adds).length ? '; ' : ''}everything ×${r.scale}` : ''))),
    ],
  },
  'Prices across towns': {
    rows: () => {
      const s = view.snap;
      if (!s) return [];
      return s.goods.map((g) => ({ good: g.id, base: g.base, at: s.towns.map((t) => t.market.find((m) => m.good === g.id) ?? null) }))
        .filter((r) => r.at.some(Boolean));
    },
    cols: () => {
      const towns = view.snap?.towns ?? [];
      const cheapest = (r) => Math.min(...r.at.filter(Boolean).map((m) => m.price));
      const dearest = (r) => Math.max(...r.at.filter(Boolean).map((m) => m.price));
      return [
        col('Good', (r) => r.good, (r) => esc(words(r.good))),
        n('Base', (r) => r.base, (r) => esc(copper(r.base))),
        ...towns.map((t, i) => n(t.name, (r) => r.at[i]?.price ?? -1, (r) => {
          const m = r.at[i];
          if (!m) return '';
          const mark = m.price === cheapest(r) && cheapest(r) < dearest(r) ? ' ↓buy' : m.price === dearest(r) && cheapest(r) < dearest(r) ? ' ↑sell' : '';
          return `<span class="${heat(m.ratio)}">${esc(copper(m.price))}</span><small>${mark}</small>`;
        })),
        n('Gap', (r) => dearest(r) - cheapest(r), (r) => esc(copper(dearest(r) - cheapest(r)))),
      ];
    },
  },
};

function spark(town, good) {
  const pts = view.history.map((d) => d.towns[town]?.[good]).filter((v) => v !== undefined);
  if (pts.length < 2) return '';
  const lo = Math.min(...pts), hi = Math.max(...pts), w = 120, h = 22;
  const xy = pts.map((v, i) => `${(i / (pts.length - 1)) * w},${h - 2 - ((v - lo) / Math.max(1, hi - lo)) * (h - 4)}`);
  return `<svg class="spark" viewBox="0 0 ${w} ${h}" role="img" aria-label="${esc(good)}: ${lo} to ${hi}"><polyline points="${xy.join(' ')}"/></svg>`;
}

/** Draws rows under columns into `el`, sortable by heading, filtered by the search line when `search` is set. */
function table(el, cols, rows, opts = {}) {
  let shown = rows;
  if (opts.search) {
    const q = opts.search.toLowerCase();
    shown = rows.filter((r) => cols.some((c) => String(c.get(r)).toLowerCase().includes(q)));
  }
  if (opts.sort) {
    const [i, dir] = opts.sort;
    const get = cols[i].get;
    shown = [...shown].sort((a, b) => {
      const x = get(a), y = get(b);
      return (typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y))) * dir;
    });
  }
  if (!shown.length) {
    el.innerHTML = `<p class="none">${esc(opts.empty ?? 'Nothing here.')}</p>`;
    return shown.length;
  }
  const head = cols.map((c, i) => `<th class="${c.num ? 'num' : ''}"><button data-sort="${i}">${esc(c.head)}${opts.sort?.[0] === i ? (opts.sort[1] > 0 ? ' ▲' : ' ▼') : ''}</button></th>`).join('');
  const body = shown.map((r, k) => `<tr class="${opts.pick ? 'pick' : ''}${opts.on?.(r) ? ' on' : ''}" data-row="${k}">${cols.map((c) => `<td class="${c.num ? 'num' : ''}">${c.show(r)}</td>`).join('')}</tr>`).join('');
  el.innerHTML = `<table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table>`;
  el.querySelectorAll('th button').forEach((b) => b.addEventListener('click', () => opts.onSort?.(Number(b.dataset.sort))));
  if (opts.pick) el.querySelectorAll('tbody tr').forEach((tr) => tr.addEventListener('click', () => opts.pick(shown[Number(tr.dataset.row)])));
  return shown.length;
}

const townSort = { by: null };
function renderTowns() {
  const s = view.snap;
  const towns = s?.towns ?? [];
  const short = (t) => t.market.filter((m) => m.need && m.perDay > 0 && m.stock / m.perDay < 1).length;
  const cols = [
    col('Town', (t) => t.name, (t) => esc(t.name)),
    col('Size', (t) => t.tier, (t) => esc(words(t.tier))),
    n('People', (t) => t.population),
    n('Treasury', (t) => t.treasury, (t) => esc(copper(t.treasury))),
    n('Folk\'s coin', (t) => t.purses ?? 0, (t) => (t.purses === undefined ? '' : esc(copper(t.purses)))),
    n('Mood', (t) => t.mood, (t) => fixed(t.mood, 0)),
    n('Needs short', short, (t) => (short(t) ? `<span class="dear">${short(t)}</span>` : '0')),
    col('Where', (t) => `${t.x} ${t.z}`, (t) => esc(`${t.x}, ${t.z}`)),
  ];
  const count = table($('towns'), cols, towns, {
    sort: townSort.by, pick: (t) => { view.town = t.id; render(); }, on: (t) => t.id === view.town,
    onSort: (i) => { townSort.by = [i, townSort.by?.[0] === i ? -townSort.by[1] : 1]; renderTowns(); },
    empty: 'No towns yet.',
  });
  $('towncount').textContent = `${count} towns`;
}

const roadSort = { by: null };
function renderRoads() {
  const s = view.snap;
  if (!s) return;
  const rows = s.links.map((l) => ({ ...l, moved: s.shipments.filter((x) => (x.from === l.a && x.to === l.b) || (x.from === l.b && x.to === l.a)) }))
    .filter((l) => !view.town || l.a === view.town || l.b === view.town);
  const cols = [
    col('Between', (l) => `${townName(l.a)} ${townName(l.b)}`, (l) => esc(`${townName(l.a)} — ${townName(l.b)}`)),
    col('Road', (l) => l.kind, (l) => esc(words(l.kind)) + (l.carries ? '' : ' <small>(too far yet)</small>')),
    n('Blocks', (l) => l.length),
    n('Carries a day', (l) => l.cargoPerDay),
    col('Went along it today', (l) => l.moved.map((m) => m.good).join(' '), (l) => esc(l.moved.map((m) => `${m.units} ${words(m.good)} to ${townName(m.to)} for ${copper(m.paid)}${m.toll ? ` (toll ${copper(m.toll)})` : ''}${m.owed ? ` (${copper(m.owed)} on the tab)` : ''}${m.onRoad ? `, on the road (${Math.ceil((m.arrivesIn ?? 0) / 1000)} h to go)` : ''}`).join('; '))),
    n('On the tab', (l) => Math.abs(l.owed), (l) => (l.owed ? esc(`${copper(Math.abs(l.owed))} owed by ${townName(l.owed > 0 ? l.b : l.a)}`) : '')),
  ];
  const count = table($('roads'), cols, rows, {
    sort: roadSort.by, empty: view.town ? 'No roads from this town yet.' : 'No roads yet.',
    onSort: (i) => { roadSort.by = [i, roadSort.by?.[0] === i ? -roadSort.by[1] : 1]; renderRoads(); },
  });
  $('roadcount').textContent = `${count} roads`;
}

function renderTab() {
  $('tabs').innerHTML = Object.keys(TABS).map((t) => `<button role="tab" aria-selected="${t === view.tab}" data-tab="${esc(t)}">${esc(t)}</button>`).join('');
  $('tabs').querySelectorAll('button').forEach((b) => b.addEventListener('click', () => { view.tab = b.dataset.tab; view.sort = null; render(); }));
  const t = TABS[view.tab];
  const town = selected();
  const coin = town && town.wages !== undefined
    ? ` · paid ${esc(copper(town.wages))} in wages, took ${esc(copper(town.spent ?? 0))} at its stores, gave ${esc(copper(town.alms ?? 0))} in alms` : '';
  $('chosen').innerHTML = view.tab === 'Prices across towns' || !town ? ''
    : `<span class="chip">${esc(town.name)}, ${esc(words(town.tier))}, ${town.population} people</span><small>${coin}</small>`;
  const count = table($('table'), t.cols(), t.rows(), {
    search: view.search, sort: view.sort, empty: view.snap ? 'Nothing here.' : 'Open an economy.json to begin.',
    onSort: (i) => { view.sort = [i, view.sort?.[0] === i ? -view.sort[1] : 1]; renderTab(); },
  });
  $('count').textContent = `${count} rows`;
}

/** Factory lines the database runs while nobody is near (docs/simulation-engine.md, #1757). */
function renderFactories() {
  const lines = view.snap?.factories ?? [];
  const amount = (s) => `${s.whole ? Math.floor(s.amount) : fixed(s.amount / 1000, 0) + 'k'} / ${s.whole ? s.capacity : fixed(s.capacity / 1000, 0) + 'k'} ${words(s.good.split(':').pop())}`;
  const cols = [
    col('Line', (l) => l.name, (l) => esc(l.name) + `<br><small>${l.x}, ${l.z}${l.held ? '' : ' · back in the game'}</small>`),
    col('Running', (l) => l.stages.map((s) => s.stage).join(' '), (l) => l.stages.map((s) => `<span class="${s.running < 0.5 ? 'dear' : ''}">${esc(s.stage)} ${pct(s.running)}</span>`).join('<br>')),
    col('Holds', (l) => l.stores.map((s) => s.store).join(' '), (l) => l.stores.map((s) => `${esc(s.store)}: ${esc(amount(s))}`).join('<br>')),
  ];
  const count = table($('factories'), cols, lines, { empty: 'No factory lines handed over yet.' });
  $('factorycount').textContent = `${count} lines`;
}

function render() {
  renderTowns();
  renderRoads();
  renderFactories();
  renderTab();
}

/** Takes a snapshot in; keeps the chosen town when it is still there. */
function take(snap, from) {
  if (!snap || !Array.isArray(snap.towns)) throw new Error('not an economy snapshot');
  view.snap = snap;
  view.from = from;
  if (!snap.towns.some((t) => t.id === view.town)) view.town = snap.towns[0]?.id ?? null;
  const newer = snap.version > VERSION ? ' (written by a newer game; some columns may be missing)' : '';
  $('status').textContent = `${snap.world}, day ${snap.day}, price level ×${fixed(snap.priceLevel, 3)} · ${from}${newer}`;
  banner(snap.sample ? 'Sample data: made-up towns to show the page working, not a played world.' : view.fallback);
  render();
}

/** The strip under the header: why what is shown is not a live played world. Empty hides it. */
function banner(text) {
  $('banner').textContent = text || '';
  $('banner').hidden = !text;
}

function takeHistory(text) {
  view.history = text.split('\n').filter(Boolean).map((l) => JSON.parse(l)).sort((a, b) => a.day - b.day);
}

async function fetchFirst(paths) {
  for (const p of paths) {
    try {
      const r = await fetch(p, { cache: 'no-store' });
      if (r.ok) return { path: p, text: await r.text() };
    } catch { /* next */ }
  }
  return null;
}

/** The fallback: the world's save (preview.sh with EXILE_WORLD), else the sample; again each minute. */
async function refresh() {
  const src = params.get('src');
  const got = await fetchFirst(src ? [src] : [SAVE, SAMPLE]);
  if (!got) {
    $('status').textContent = 'Maincloud unreachable and no snapshot found: open a world\'s exile/economy.json.';
    render();
    return;
  }
  view.fallback = got.path === SAMPLE ? '' : 'Fallback: the save file, a day at a time, because Maincloud could not be reached.';
  try {
    take(JSON.parse(got.text), got.path);
  } catch (e) {
    $('status').textContent = `Could not read ${got.path}: ${e.message}`;
  }
  const hist = await fetchFirst(HISTORY);
  if (hist) {
    takeHistory(hist.text);
    renderTab();
  }
}

let timer = 0;
function fallBack() {
  if (timer) return;
  refresh();
  timer = setInterval(refresh, REFRESH_MS);
}

/** Follows the live database: every change to its rows redraws the page. */
async function follow() {
  const { follow: live } = await import('./economy-live.js');
  let heard = false;
  const wait = setTimeout(() => { if (!heard) fallBack(); }, LIVE_WAIT_MS);
  live({
    host: params.get('host') ?? undefined,
    database: params.get('db') ?? undefined,
    world: params.get('world') ?? undefined,
    onWorlds(worlds, chosen, pick) {
      const sel = $('worlds');
      sel.hidden = worlds.length < 2;
      sel.replaceChildren(...worlds.map((w) => new Option(w.label, w.key, false, w.key === chosen)));
      sel.onchange = () => pick(sel.value);
    },
    onSnapshot(snap, history, from) {
      heard = true;
      clearTimeout(wait);
      if (timer) { clearInterval(timer); timer = 0; }
      view.fallback = '';
      view.history = history;
      take(snap, from);
    },
    onLost(reason) {
      $('status').textContent = `Lost Maincloud (${reason}); showing the fallback.`;
      fallBack();
    },
  });
}

$('file').addEventListener('change', async (e) => {
  for (const f of e.target.files) {
    const text = await f.text();
    try {
      view.fallback = 'Opened by hand, not live.';
      if (f.name.endsWith('.jsonl')) { takeHistory(text); render(); } else take(JSON.parse(text), f.name);
    } catch (err) {
      $('status').textContent = `Could not read ${f.name}: ${err.message}`;
    }
  }
  clearInterval(timer); // a file chosen by hand stays put
});
$('search').addEventListener('input', (e) => { view.search = e.target.value; renderTab(); });

if (params.get('src')) fallBack(); else follow().catch((e) => { $('status').textContent = `No live link: ${e.message}`; fallBack(); });

// A live redraw can never replace a pinned what-if frame.
$('simulate').onclick = async () => {
  const panel = $('observatory');
  panel.hidden = !panel.hidden;
  $('simulate').setAttribute('aria-expanded', String(!panel.hidden));
  if (panel.hidden || panel.shadowRoot) return;
  try {
    const [{mount}, {default: engine}] = await Promise.all([import('./observatory.mjs'), import('./observatory-engine.mjs')]);
    await mount(panel, {bytes: Uint8Array.from(atob(engine), c => c.charCodeAt(0)),
      worker: './js/observatory-worker.mjs', latest: () => [view.snap, view.from]});
  } catch { panel.textContent = 'Unable to load the economic rules. Close and reopen to retry.'; }
};
