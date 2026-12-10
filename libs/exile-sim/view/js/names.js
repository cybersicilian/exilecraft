// What every id is called. Ids are unique across all kinds of record, so one map holds them all. The game spells the
// names of sites, beasts and heirlooms; here they are called by what they are and where.

const SEASONS = ['spring', 'summer', 'autumn', 'winter'];
const ROMAN = ['', '', ' II', ' III', ' IV', ' V', ' VI', ' VII', ' VIII', ' IX', ' X'];

export const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
export const words = (s) => String(s ?? '').toLowerCase().replace(/_/g, ' ');
export const title = (s) => { const w = words(s); return w.charAt(0).toUpperCase() + w.slice(1); };
export const when = (turn) => `Year ${Math.floor(turn / 4)}, ${SEASONS[((turn % 4) + 4) % 4]}`;

const FIELDS = [['people', 'person'], ['houses', 'house'], ['holdings', 'holding'], ['sites', 'site'], ['wars', 'war'],
  ['artifacts', 'artifact'], ['beasts', 'beast'], ['plots', 'plot'], ['grudges', 'grudge']];
const BORN = { PersonBorn: { person: 'person' }, HouseRaised: { house: 'house', founder: 'person' },
  HamletFounded: { barony: 'holding' }, Elevated: { created: 'holding' }, Usurped: { title: 'holding' },
  WarDeclared: { war: 'war' }, ArtifactMade: { artifact: 'artifact' }, BeastWoke: { beast: 'beast' },
  SiteMade: { site: 'site' }, PlotHatched: { plot: 'plot' }, GrudgeSworn: { grudge: 'grudge' } };

export class Names {
  constructor(world) {
    this.all = new Map();
    this.lands = new Map(world.lands.map((l) => [l.id.v, l]));
    this.cultures = new Map(world.config.cultures.map(([id, c]) => [id.v, c]));
    this.domain = new Map();
    const put = (kind, rec) => rec?.id && this.all.set(rec.id.v, { kind, rec });
    for (const e of world.events) {
      for (const [field, kind] of Object.entries(BORN[e['@type']] ?? {})) put(kind, e[field]);
    }
    for (const s of world.snapshots) for (const [field, kind] of FIELDS) for (const r of s.state[field] ?? []) put(kind, r);
    const { duchies = [], kingdoms = [] } = world.snapshots[0].state.deJure ?? {};
    const seat = new Map(duchies.map(([id, lands]) => [id.v, lands[0]?.v]));
    for (const [id, land] of seat) this.domain.set(id, land);
    for (const [id, of] of kingdoms) this.domain.set(id.v, seat.get(of[0]?.v));
  }

  get(id) { return this.all.get(id); }

  land(id) { return this.lands.get(id)?.name ?? (id < 0 ? 'nowhere' : `land ${id}`); }

  people(culture) { return title(culture); }

  house(id) {
    const h = this.all.get(id)?.rec;
    return h?.nameKey ? h.nameKey.replace(/^house\./, '') : `house ${id}`;
  }

  person(id) {
    const p = this.all.get(id)?.rec;
    if (!p?.given) return `person ${id}`;
    const epithet = p.epithetKey ? ` ${words(p.epithetKey.replace(/^epithet\.(player\.)?/, ''))}` : '';
    return this.given(id) + epithet;
  }

  /** A person's name without what they came to be called. */
  given(id) {
    const p = this.all.get(id)?.rec;
    return p?.given ? p.given + (ROMAN[p.ordinal] ?? ` ${p.ordinal}`) : `person ${id}`;
  }

  holding(id) {
    const h = this.all.get(id)?.rec;
    if (!h) return `holding ${id}`;
    const n = this.cultures.get(h.culture.v)?.names ?? {};
    const land = h.lands[0]?.v ?? this.domain.get(id);
    return `${n[h.rank.toLowerCase()] ?? title(h.rank)} of ${land === undefined ? id : this.land(land)}`;
  }

  site(id) {
    const s = this.all.get(id)?.rec;
    if (!s) return `site ${id}`;
    return `${words(s.kind)} at ${this.land(s.land.v)}${s.to ? ` to ${this.land(s.to.v)}` : ''}`;
  }

  artifact(id) {
    const a = this.all.get(id)?.rec;
    return a ? `${words(a.form)} of ${a.materialTag.split('/').pop()}` : `heirloom ${id}`;
  }

  beast(id) {
    const b = this.all.get(id)?.rec;
    return b ? `the ${words(b.kind)} of ${this.land(b.land.v)}` : `beast ${id}`;
  }

  /** An id's name, whatever it is. */
  of(id) {
    const k = this.all.get(id)?.kind;
    if (k && typeof this[k] === 'function') return this[k](id);
    if (k === 'war') {
      const w = this.all.get(id).rec;
      return `${this.house(w.attacker.v)} against ${this.house(w.defender.v)}`;
    }
    return k ? `${k} ${id}` : `${id}`;
  }

  /** A name as a button that selects the thing it names. */
  ref(id, label) { return `<button class="ref" data-id="${id}">${esc(label ?? this.of(id))}</button>`; }

  landRef(id) { return id < 0 ? '' : `<button class="ref" data-land="${id}">${esc(this.land(id))}</button>`; }
}

/** The realm of every land: the house at the top of its barony's lieges. */
export function realms(state) {
  const byId = new Map(state.holdings.map((h) => [h.id.v, h]));
  const person = new Map(state.people.map((p) => [p.id.v, p]));
  const out = new Map();
  for (const h of state.holdings) {
    if (!h.lands.length) continue;
    let top = h;
    for (let n = 0; top.liege && byId.has(top.liege.v) && n < 9; n++) top = byId.get(top.liege.v);
    const ruler = top.holder && person.get(top.holder.v);
    const held = { barony: h, top, house: ruler?.house.v ?? null, ruler: ruler?.id.v ?? null };
    for (const l of h.lands) out.set(l.v, held);
  }
  return out;
}

/** A house's colour, the same at every turn. */
export const colour = (house) => (house === null || house === undefined ? 'var(--land)'
  : `hsl(${(house * 137.508) % 360} 42% ${48 + (house % 3) * 6}%)`);
