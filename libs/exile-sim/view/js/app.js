import { openHistory, snapshotAt } from './source.js';
import { Names, esc, realms, title, when, words, colour } from './names.js';
import { RealmMap } from './map.js';
import { tell } from './tell.js';
import { TABS, table } from './tables.js';

const RECORDED = ['featured_40', 'featured_90', 'plain_40', 'heirs_48', 'live_48', 'live_heirs_40'];
const FIXTURES = new URL('../../rules/tests/fixtures/', import.meta.url);
const LIMIT = 400;
/** Below this salience an event is bookkeeping (tithes, drift). */
const LOUD = { all: 0, notable: 20, great: 40 };

const $ = (id) => document.getElementById(id);
const view = { turn: 0, tab: 'Chronicle', search: '', kind: '', loud: 'notable', land: null, id: null, sort: null, timer: null };
let world, names, map;

async function load(name, blob) {
  $('status').textContent = `Reading ${name}…`;
  try {
    world = await openHistory(name, blob);
  } catch (e) {
    $('status').textContent = `Could not read ${name}: ${e.message}`;
    return;
  }
  names = new Names(world);
  map = new RealmMap($('map'), world, names, (l) => select({ land: view.land === l ? null : l, id: null }));
  Object.assign(view, { turn: world.end, land: null, id: null, sort: null, kind: '' });
  Object.assign($('time'), { min: world.start, max: world.end, value: world.end });
  $('kind').innerHTML = '<option value="">Every kind</option>' + [...new Set(world.events.map((e) => e['@type']))].sort()
    .map((k) => `<option value="${k}">${esc(words(k.replace(/([a-z])([A-Z])/g, '$1 $2')))}</option>`).join('');
  $('status').textContent = `${world.lands.length} lands, ${world.events.length.toLocaleString()} events, `
    + `${(world.end - world.start) / 4} years`;
  render();
}

function select(what) {
  Object.assign(view, what);
  if (what.id !== undefined && what.id !== null) view.tab = 'Chronicle';
  render();
}

function matches(e) {
  if (e.turn >= view.turn || e.head.salience < LOUD[view.loud]) return false;
  if (view.kind && e['@type'] !== view.kind) return false;
  if (view.land !== null && e.head.where.v !== view.land) return false;
  return view.id === null || e.head.figures.includes(view.id) || concerns(e, view.id);
}

/** Whether an event's own fields name the id (a war's goal, a holding that changed hands). */
function concerns(e, id) {
  return Object.values(e).some((v) => v && typeof v === 'object' && (v.v === id || v.id?.v === id));
}

function chronicle() {
  const cols = [['When', (e) => e.turn, (e) => esc(when(e.turn))],
    ['What', (e) => plain(tell(e, names)), (e) => tell(e, names)],
    ['Where', (e) => names.land(e.head.where.v), (e) => names.landRef(e.head.where.v)],
    ['Weight', (e) => e.head.salience, (e) => e.head.salience, 'num']];
  return { cols, rows: world.events.filter(matches).reverse() };
}

const plain = (html) => html.replace(/<[^>]+>/g, '');

function render() {
  const snap = snapshotAt(world, view.turn);
  $('when').textContent = when(view.turn);
  $('asof').textContent = snap.turn === view.turn ? '' : `map and tables as of ${when(snap.turn)}`;
  $('time').value = view.turn;
  map.draw(snap, view.land);
  $('tabs').innerHTML = ['Chronicle', ...Object.keys(TABS)].map((t) => `<button role="tab" data-tab="${t}" `
    + `aria-selected="${t === view.tab}">${t}</button>`).join('');
  $('chosen').innerHTML = [view.land === null ? '' : chip('land', names.land(view.land)),
    view.id === null ? '' : chip('id', names.of(view.id), about(snap))].join('');
  const isLog = view.tab === 'Chronicle';
  for (const id of ['kind', 'loud']) $(id).hidden = !isLog;
  const tab = isLog ? chronicle() : { cols: TABS[view.tab].cols(names, snap), rows: TABS[view.tab].rows(snap) };
  const q = view.search.toLowerCase();
  const rows = q ? tab.rows.filter((r) => tab.cols.some(([, get]) => String(get(r)).toLowerCase().includes(q))) : tab.rows;
  $('table').innerHTML = rows.length ? table(tab.cols, rows, view.sort, LIMIT) : '<p class="none">Nothing matches.</p>';
  $('count').textContent = `${Math.min(rows.length, LIMIT).toLocaleString()} of ${rows.length.toLocaleString()}`;
  legend(snap);
}

const chip = (what, label, more = '') => `<span class="chip">${esc(label)}${more}<button data-clear="${what}" aria-label="Clear">×</button></span>`;

/** What is known of the chosen figure, beside its name. */
function about(snap) {
  const rec = names.get(view.id);
  if (rec?.kind === 'person') {
    const p = rec.rec;
    const held = snap.state.holdings.filter((h) => h.holder?.v === view.id).map((h) => names.holding(h.id.v));
    return esc(` of ${names.house(p.house.v)}, born ${when(p.bornTurn)}${p.traits.length ? `; ${p.traits.map(words).join(', ')}` : ''}`
      + `${held.length ? `; holds ${held.join(', ')}` : ''}`);
  }
  return rec ? ` <small>${esc(rec.kind)}</small>` : '';
}

function legend(snap) {
  const size = new Map();
  for (const [, h] of realms(snap.state)) size.set(h.house, (size.get(h.house) ?? 0) + 1);
  $('legend').innerHTML = [...size].sort((a, b) => b[1] - a[1]).slice(0, 12)
    .map(([h, n]) => `<span><i style="background:${colour(h)}"></i>${h === null ? 'no house' : names.ref(h)} ${n}</span>`).join('');
}

function play() {
  if (view.timer) {
    clearInterval(view.timer);
    view.timer = null;
  } else {
    if (view.turn >= world.end) view.turn = world.start;
    view.timer = setInterval(() => {
      view.turn = Math.min(world.end, view.turn + 4);
      if (view.turn >= world.end) play();
      render();
    }, 120);
  }
  $('play').textContent = view.timer ? 'Pause' : 'Play';
}

document.addEventListener('click', (ev) => {
  const b = ev.target.closest('button');
  if (!b || !world) return;
  const d = b.dataset;
  if (d.tab) { view.tab = d.tab; view.sort = null; render(); }
  else if (d.id) select({ id: Number(d.id) });
  else if (d.land) select({ land: Number(d.land) });
  else if (d.clear) select({ [d.clear]: null });
  else if (d.sort) {
    const i = Number(d.sort);
    view.sort = view.sort?.[0] === i ? (view.sort[1] ? null : [i, true]) : [i, false];
    render();
  }
});
$('play').onclick = () => world && play();
$('time').oninput = (ev) => { view.turn = Number(ev.target.value); render(); };
$('search').oninput = (ev) => { view.search = ev.target.value; render(); };
$('kind').onchange = (ev) => { view.kind = ev.target.value; render(); };
$('loud').onchange = (ev) => { view.loud = ev.target.value; render(); };
$('file').onchange = (ev) => { const f = ev.target.files[0]; if (f) load(f.name, f); };
$('world').innerHTML = RECORDED.map((r) => `<option value="${r}">${title(r.replace(/_/g, ' '))}</option>`).join('');
const recorded = async (name) => {
  const r = await fetch(new URL(`${name}.jsonl.gz`, FIXTURES));
  if (r.ok) await load(name, await r.blob());
  else $('status').textContent = `No ${name} at ${r.url}`;
};
$('world').onchange = (ev) => recorded(ev.target.value);
recorded(RECORDED[0]);
