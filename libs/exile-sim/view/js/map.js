// The map: a cell for each land, coloured by the realm it answers to, with its seat and the ways between lands. A land
// stands where its features are; a world with few of those is laid out by its links.

import { colour, esc, realms, title } from './names.js';

const SIZE = 1000;

function places(lands) {
  const at = new Map();
  for (const l of lands) {
    if (l.features.length) at.set(l.id.v, ['x', 'z'].map((k) => mean(l.features.map((f) => f[k]))));
  }
  if (at.size * 2 < lands.length) return springs(lands);
  for (const l of lands) {
    const near = at.has(l.id.v) ? [] : l.links.map((k) => at.get(k.to.v)).filter(Boolean);
    if (near.length) at.set(l.id.v, [0, 1].map((i) => mean(near.map((p) => p[i]))));
  }
  return at.size === lands.length ? at : springs(lands);
}

const mean = (list) => list.reduce((a, b) => a + b, 0) / list.length;

/** Lands pulled together by their links and pushed apart by each other, from a fixed start. */
function springs(lands) {
  const steps = 600, reach = Math.sqrt(lands.length);
  const p = new Map(lands.map((l, i) => [l.id.v, [Math.sqrt(i + 1) * Math.cos(i * 2.4), Math.sqrt(i + 1) * Math.sin(i * 2.4)]]));
  for (let step = 0; step < steps; step++) {
    const heat = reach * 0.25 * (1 - step / steps) ** 2;
    const move = new Map(lands.map((l) => [l.id.v, [0, 0]]));
    const pull = (a, b, f) => {
      const dx = p.get(b)[0] - p.get(a)[0], dz = p.get(b)[1] - p.get(a)[1], d = Math.hypot(dx, dz) || 0.01;
      for (const [id, s] of [[a, f(d) / d], [b, -f(d) / d]]) {
        move.get(id)[0] += dx * s;
        move.get(id)[1] += dz * s;
      }
    };
    lands.forEach((a, i) => {
      for (const b of lands.slice(i + 1)) pull(a.id.v, b.id.v, (d) => -1 / d);
      for (const k of a.links) if (k.to.v > a.id.v && p.has(k.to.v)) pull(a.id.v, k.to.v, (d) => d * d);
    });
    for (const [id, [x, z]] of move) {
      const d = Math.hypot(x, z) || 1, s = Math.min(d, heat) / d, q = p.get(id);
      q[0] += x * s;
      q[1] += z * s;
    }
  }
  return p;
}

/** A round cell about each point, cut halfway to every other point. */
function cells(points) {
  const all = [...points.values()];
  const side = (i) => Math.max(...all.map((p) => p[i])) - Math.min(...all.map((p) => p[i]));
  const radius = Math.sqrt((side(0) * side(1)) / all.length) * 0.75;
  const out = new Map();
  for (const [id, a] of points) {
    let poly = Array.from({ length: 28 }, (_, i) => [a[0] + radius * Math.cos(i * Math.PI / 14), a[1] + radius * Math.sin(i * Math.PI / 14)]);
    for (const b of all) if (b !== a) poly = clip(poly, a, b);
    out.set(id, poly);
  }
  return out;
}

function clip(poly, a, b) {
  const side = (p) => (p[0] - (a[0] + b[0]) / 2) * (b[0] - a[0]) + (p[1] - (a[1] + b[1]) / 2) * (b[1] - a[1]);
  const out = [];
  poly.forEach((p, i) => {
    const q = poly[(i + 1) % poly.length], sp = side(p), sq = side(q);
    if (sp <= 0) out.push(p);
    if ((sp < 0) !== (sq < 0) && sp !== sq) {
      const t = sp / (sp - sq);
      out.push([p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t]);
    }
  });
  return out;
}

export class RealmMap {
  constructor(svg, world, names, onLand) {
    this.svg = svg;
    this.world = world;
    this.names = names;
    const raw = places(world.lands);
    const xs = [...raw.values()].map((p) => p[0]), zs = [...raw.values()].map((p) => p[1]);
    const lo = [Math.min(...xs), Math.min(...zs)];
    const span = Math.max(Math.max(...xs) - lo[0], Math.max(...zs) - lo[1]) || 1;
    const k = SIZE * 0.82 / span;
    const off = [(SIZE - (Math.max(...xs) - lo[0]) * k) / 2, (SIZE - (Math.max(...zs) - lo[1]) * k) / 2];
    this.at = new Map([...raw].map(([id, p]) => [id, [(p[0] - lo[0]) * k + off[0], (p[1] - lo[1]) * k + off[1]]]));
    this.cell = new Map([...cells(this.at)].map(([id, poly]) => [id, poly.map((p) => `${p[0].toFixed(1)},${p[1].toFixed(1)}`).join(' ')]));
    svg.setAttribute('viewBox', `0 0 ${SIZE} ${SIZE}`);
    svg.onclick = (ev) => { const id = ev.target.closest('[data-land]')?.dataset.land; if (id !== undefined) onLand(Number(id)); };
  }

  draw(snap, selected) {
    const held = realms(snap.state);
    const town = new Map(snap.towns.map((t) => [t.land.v, t]));
    const roads = [];
    for (const s of snap.state.sites) {
      if (!s.to || s.fell || !['ROAD', 'BRIDGE'].includes(s.kind)) continue;
      const a = this.at.get(s.land.v), b = this.at.get(s.to.v);
      if (a && b) roads.push(`<line class="road" x1="${a[0]}" y1="${a[1]}" x2="${b[0]}" y2="${b[1]}"/>`);
    }
    const cellsHtml = [], marks = [];
    for (const l of this.world.lands) {
      const id = l.id.v, h = held.get(id), t = town.get(id), [x, z] = this.at.get(id);
      const who = h ? `${this.names.house(h.house)}, ${this.names.holding(h.top.id.v)}` : 'unheld';
      const tip = `${l.name} (${l.kindTag}): ${who}${t ? `, ${title(t.rank)} of ${t.population}` : ''}`;
      cellsHtml.push(`<polygon class="cell${selected === id ? ' on' : ''}" data-land="${id}" points="${this.cell.get(id)}" `
        + `style="fill:${colour(h?.house)}"><title>${esc(tip)}</title></polygon>`);
      const r = t ? 4 + Math.min(9, Math.sqrt(t.population)) : 0;
      const top = h && h.top.lands.some((v) => v.v === id);
      if (t) marks.push(`<circle class="town${top ? ' seat' : ''}" cx="${x}" cy="${z}" r="${r.toFixed(1)}"/>`);
      marks.push(`<text x="${x}" y="${(z + r + 15).toFixed(1)}">${esc(l.name)}</text>`);
    }
    for (const w of snap.state.wars) {
      const lands = (house) => [...held].filter(([, h]) => h.house === house).map(([id]) => this.at.get(id));
      const a = lands(w.attacker.v)[0], d = lands(w.defender.v)[0];
      if (a && d) marks.push(`<line class="war" x1="${a[0]}" y1="${a[1]}" x2="${d[0]}" y2="${d[1]}"/>`);
    }
    this.svg.innerHTML = `<g>${cellsHtml.join('')}</g><g>${roads.join('')}</g><g class="marks">${marks.join('')}</g>`;
  }
}
