// The tabs: each a table over one kind of record. A column is [heading, what to sort and search by, what to show].

import { esc, realms, title, when, words } from './names.js';

const num = (head, get) => [head, get, (r) => esc(get(r)), 'num'];
const text = (head, get) => [head, get, (r) => esc(get(r))];
const ref = (head, n, get) => [head, (r) => (get(r) === null ? '' : n.of(get(r))), (r) => (get(r) === null ? '' : n.ref(get(r)))];
const land = (head, n, get) => [head, (r) => n.land(get(r)), (r) => n.landRef(get(r))];
const id = (x) => x?.v ?? null;

export const TABS = {
  Realms: {
    rows: ({ state }) => {
      const held = new Map();
      for (const [l, h] of realms(state)) {
        const row = held.get(h.top.id.v) ?? { ...h, lands: [], vassals: new Set() };
        row.lands.push(l);
        if (h.barony !== h.top) row.vassals.add(h.barony.id.v);
        held.set(h.top.id.v, row);
      }
      return [...held.values()].sort((a, b) => b.lands.length - a.lands.length);
    },
    cols: (n) => [ref('Title', n, (r) => r.top.id.v), ref('House', n, (r) => r.house), ref('Ruler', n, (r) => r.ruler),
      text('People', (r) => n.people(r.top.culture.v)), num('Lands', (r) => r.lands.length),
      num('Baronies under it', (r) => r.vassals.size), num('Legitimacy', (r) => r.top.legitimacy)],
  },
  Houses: {
    rows: ({ state }) => state.houses,
    cols: (n, s) => {
      const size = new Map(), lands = new Map();
      for (const p of s.state.people) if (alive(p)) size.set(p.house.v, (size.get(p.house.v) ?? 0) + 1);
      for (const [, h] of realms(s.state)) lands.set(h.house, (lands.get(h.house) ?? 0) + 1);
      return [ref('House', n, (r) => r.id.v), text('People', (r) => n.people(r.culture.v)),
        num('Living', (r) => size.get(r.id.v) ?? 0), num('Lands of its realm', (r) => lands.get(r.id.v) ?? 0),
        num('Raised', (r) => Math.floor(r.foundedTurn / 4)), text('Ended', (r) => (r.endedTurn ? when(r.endedTurn) : '')),
        text('Player', (r) => (r.player ? 'yes' : ''))];
    },
  },
  People: {
    rows: ({ state }) => state.people,
    cols: (n, s) => [ref('Name', n, (r) => r.id.v), ref('House', n, (r) => r.house.v), text('Sex', (r) => words(r.sex)),
      num('Age', (r) => Math.floor(((alive(r) ? s.turn : r.diedTurn) - r.bornTurn) / 4)),
      text('Lives', (r) => (alive(r) ? 'yes' : '')), ref('Spouse', n, (r) => id(r.spouse)),
      ref('Father', n, (r) => id(r.father)), ref('Mother', n, (r) => id(r.mother)),
      text('Traits', (r) => r.traits.map(words).join(', '))],
  },
  'Wars and pacts': {
    rows: ({ state }) => [
      ...state.wars.map((w) => ({ kind: 'war', a: w.attacker.v, b: w.defender.v, why: w.casus, since: w.startTurn, note: `score ${w.score}` })),
      ...state.pacts.map((p) => ({ kind: p.kind, a: p.a.v, b: p.b.v, why: p.marriage ? 'marriage' : '', since: null, note: `until ${when(p.untilTurn)}` })),
      ...state.grudges.map((g) => ({ kind: 'grudge', a: g.holder.v, b: g.against.v, why: g.tag, since: g.sinceTurn, note: `heat ${g.heat}` })),
      ...state.claims.map((c) => ({ kind: 'claim', a: c.house.v, b: c.on.v, why: c.kind, since: c.sinceTurn, note: `strength ${c.strength}` }))],
    cols: (n) => [text('Kind', (r) => words(r.kind)), ref('Of', n, (r) => r.a), ref('With, against or on', n, (r) => r.b),
      text('Why', (r) => words(r.why)), text('Since', (r) => (r.since === null ? '' : when(r.since))), text('Now', (r) => r.note)],
  },
  Plots: {
    rows: ({ state }) => state.plots ?? [],
    cols: (n) => [text('Plot', (r) => words(r.kind)), ref('Plotter', n, (r) => r.plotter.v), ref('Against', n, (r) => r.against.v),
      ref('Victim', n, (r) => id(r.victim)), text('By', (r) => words(r.method)), text('Motive', (r) => words(r.motive)),
      text('Began', (r) => when(r.startTurn)), text('Struck', (r) => (r.struckTurn ? when(r.struckTurn) : ''))],
  },
  Towns: {
    rows: ({ towns }) => towns,
    cols: (n) => [land('Town', n, (r) => r.land.v), text('Size', (r) => words(r.rank)), num('Population', (r) => r.population),
      num('Treasury, copper', (r) => r.treasuryCopper), num('Income', (r) => r.incomeCopper), num('Fed, %', (r) => r.fedPermille / 10),
      num('Mood, %', (r) => r.moodPermille / 10), num('Guards', (r) => r.guards), num('Walls', (r) => r.walls)],
  },
  Sites: {
    rows: ({ state }) => state.sites,
    cols: (n) => [ref('Site', n, (r) => r.id.v), land('Land', n, (r) => r.land.v), text('Built by', (r) => n.people(r.builder.v)),
      ref('House', n, (r) => id(r.house)), num('Made', (r) => Math.floor(r.made.turn / 4)),
      text('Fell', (r) => (r.fell ? `${words(r.fell.how)}${r.fell.turn === undefined ? '' : `, ${when(r.fell.turn)}`}` : ''))],
  },
  Heirlooms: {
    rows: ({ state }) => state.artifacts,
    cols: (n) => [ref('Heirloom', n, (r) => r.id.v), ref('Made for', n, (r) => r.maker.v), ref('Kept by', n, (r) => id(r.holder)),
      [...land('Lost at', n, (r) => id(r.lostAt) ?? -1)].map((x, i) => (i === 1 ? (r) => (r.lostAt ? n.land(r.lostAt.v) : '') : x)),
      text('Made', (r) => (r.life[0] ? when(r.life[0].turn) : '')), num('Events', (r) => r.life.length)],
  },
  Beasts: {
    rows: ({ state }) => state.beasts ?? [],
    cols: (n) => [ref('Beast', n, (r) => r.id.v), land('Land', n, (r) => r.land.v), text('Woke', (r) => when(r.woke)),
      num('Houses wronged', (r) => r.wronged.length), ref('Slain by', n, (r) => id(r.slain?.by)),
      text('Slain', (r) => (r.slain ? when(r.slain.cause.turn) : ''))],
  },
};

export const alive = (p) => !p.diedTurn;
export { title };

/** A sortable table of rows; `sort` is [column, descending]. */
export function table(cols, rows, sort, limit) {
  const list = sort === null ? rows : [...rows].sort((a, b) => {
    const get = cols[sort[0]][1], x = get(a), y = get(b);
    const d = typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y));
    return sort[1] ? -d : d;
  });
  const head = cols.map(([h, , , c], i) => `<th class="${c ?? ''}"><button data-sort="${i}">${esc(h)}`
    + `${sort?.[0] === i ? (sort[1] ? ' ▾' : ' ▴') : ''}</button></th>`).join('');
  const body = list.slice(0, limit).map((r) => `<tr>${cols.map(([, , show, c]) => `<td class="${c ?? ''}">${show(r)}</td>`).join('')}</tr>`);
  return `<table><thead><tr>${head}</tr></thead><tbody>${body.join('')}</tbody></table>`;
}
