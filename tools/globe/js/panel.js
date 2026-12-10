// The panel: controls, the readout for whatever is under the cursor, the column down through the layers, the ore
// column, the flat map, the export's numbers and its lists. Everything shown is read from the export.
import { POLE, SPHERE_R, areaScale, geoText } from './sphere.js';
import { renderOreTable } from './ores.js';
import { wash, css, RIVER, RUBRIC, PARCH, CULTURE_COLOR } from './realpaint.js';
import { SHELLS, BANDS, column } from './layers.js';
import { sample, layerSample, RING_STYLE } from './real.js';

const fmt = (v) => Math.round(v).toLocaleString('en-GB').replace(/^-/, '−');
const pct = (v) => `${(v * 100).toFixed(0)}%`;
const xz = (x, z) => `<span class="mono">${fmt(x)}, ${fmt(z)}</span>`;
export const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
const swatch = (rgb) => `<i class="sw" style="background:${css(rgb)}"></i>`;
const rows = (list) => list.filter(Boolean).map(([k, v]) => `<tr><th scope="row">${k}</th><td>${v}</td></tr>`).join('');
const cap = (s) => s.charAt(0).toUpperCase() + s.slice(1);
const COMPASS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'];
/** Bearing from the Foundry, clockwise from north (-z). */
const bearing = (x, z) => ((Math.atan2(x, -z) * 180) / Math.PI + 360) % 360;
const bearingText = (x, z) => `${Math.round(bearing(x, z))}° ${COMPASS[Math.round(bearing(x, z) / 45) % 8]}`;
/** A place as the game shows it, latitude and longitude, with the map's blocks beside it (for /tp). */
const place = (x, z, pole) => `${geoText(x, z, pole)} <span class="muted">${xz(x, z)}</span>`;
const biomeText = (world, b) => (b ? `${swatch(world.palette[world.biomes.indexOf(b)])}${esc(b.name)} <span class="muted">${esc(b.id)}</span>` : '—');

/** A row of toggle buttons; calls onChange(value). */
export function segmented(host, options, value, onChange) {
  host.textContent = '';
  const buttons = options.map((o) => {
    const b = document.createElement('button');
    b.type = 'button';
    b.textContent = o.name;
    b.setAttribute('aria-pressed', String(o.id === value));
    b.addEventListener('click', () => {
      buttons.forEach((x) => x.setAttribute('aria-pressed', String(x === b)));
      onChange(o.id);
    });
    host.appendChild(b);
    return b;
  });
  return buttons;
}

/** What the cursor is over, as label/value rows. */
export function renderReadout(table, info, world) {
  if (!info || !world) {
    table.innerHTML = rows([['', '<span class="muted">Point at the globe or the flat map.</span>']]);
    return;
  }
  if (info.kind === 'band') {
    const band = BANDS[info.band];
    table.innerHTML = rows([
      ['Cross-section', band ? esc(band.name) : 'The Core (inner core)'],
      ['Depth', `≈ ${fmt((1 - info.depth) * SPHERE_R)} blocks under sea level, at the globe's scale`],
      ['Radius', `${(info.depth * 100).toFixed(1)}% of the crust's sphere (${fmt(info.depth * SPHERE_R)} of ${fmt(SPHERE_R)})`],
    ]);
    return;
  }
  const sh = SHELLS[info.shell];
  if (info.shell > 0) {
    const s = layerSample(world, sh.id, info.x, info.z);
    table.innerHTML = rows([
      ['Layer', `${sh.name}, the ${sh.part} (1:${sh.scale}) · Acts ${sh.acts}`],
      ['Position', place(info.x, info.z, sh.disc)],
      ['From its centre', `${fmt(Math.hypot(info.x, info.z))} of ${fmt(sh.disc)} blocks · ${bearingText(info.x, info.z)}`],
      ['Biome', s ? biomeText(world, s.biome) : '<span class="muted">not in this export</span>'],
      s && ['Floor', s.y === -32768 ? 'rock all the way down' : `Y ${s.y}`],
      ['Overworld above', xz(info.x * sh.scale, info.z * sh.scale)],
    ]);
    return;
  }
  const s = sample(world, info.x, info.z);
  if (!s) return;
  const sea = world.seaLevel;
  table.innerHTML = rows([
    ['Position', place(s.x, s.z, POLE)],
    ['From the Foundry', `${fmt(s.r)} blocks · ${bearingText(s.x, s.z)}`],
    ['Ring', s.ring ? `${swatch(wash(s.ring.color, 0.3))}${s.ring.name} · Acts ${s.ring.acts}` : s.beyond ? 'Boundary Seas' : '—'],
    ['Surface', `${fmt(s.y - sea)} m <span class="muted">Y ${s.y}</span>`],
    ['Biome', biomeText(world, s.biome)],
    s.biome && ['Climate', `<span class="mono">T ${s.biome.temperature.toFixed(2)} · downfall ${s.biome.downfall.toFixed(2)}</span> · ${esc(s.biome.ground)}`],
    ['Region', s.region ? `${esc(s.region.title)} <span class="muted">· ${esc(s.region.kind)} · ${esc(s.region.voice)}</span>` : '—'],
    s.region && s.region.levels && ['Recommended', `levels ${esc(s.region.levels.replace('-', ' to '))}`],
    s.region && s.region.peak && ['Its peak', esc(typeof s.region.peak === 'string' ? s.region.peak : s.region.peak.name || '')],
  ]);
}

/** Every layer's coordinates under the point and under its antipode. */
export function renderColumn(table, note, info) {
  if (!info || info.kind !== 'surface') {
    table.innerHTML = '';
    note.textContent = 'Pin a point to see what lies under it and under its antipode.';
    return;
  }
  const sh = SHELLS[info.shell];
  const x = info.x * sh.scale;
  const z = info.z * sh.scale;
  const r = Math.hypot(x, z);
  table.innerHTML =
    `<thead><tr><th scope="col">Layer</th><th scope="col">Under here</th><th scope="col">Under the antipode</th></tr></thead><tbody>` +
    column(x, z)
      .rows.map((row) => `<tr><th scope="row">${row.shell.name} <span class="muted">1:${row.shell.scale}</span></th><td>${xz(...row.here)}</td><td>${xz(...row.there)}</td></tr>`)
      .join('') +
    '</tbody>';
  note.innerHTML =
    `Antipode: ${fmt(POLE - r)} out on the opposite bearing. Pole to pole is ${fmt(POLE)}; the map stretches a feature here ${(1 / Math.max(0.01, areaScale(r))).toFixed(1)}× along the rim. ` +
    `Ways down: the Descent at the Foundry (${fmt(r)} away) or the Rising due south on the rim.`;
}

/** The ore table under the point: every ore that forms here against the column, the rest folded away. */
export function renderOres(host, info, world) {
  const at = { layer: 'overworld', family: '', ocean: false, ring: -1, act: null, sea: world ? world.seaLevel : 63, surface: null };
  if (info && info.kind === 'surface') {
    at.layer = SHELLS[info.shell].id;
    const s = info.shell === 0 && world ? sample(world, info.x, info.z) : null;
    if (s) {
      at.surface = s.y;
      at.ring = s.ring ? s.ring.index : -1;
      at.act = s.ring ? s.ring.act : null;
      at.ocean = world.water[s.k] === 1;
      at.family = s.biome ? s.biome.id : '';
    }
  }
  renderOreTable(host, at);
}

/** The flat map: the painted disc square with the pinned point, its antipode and the cursor. */
export function drawFlat(canvas, src, pin, hover) {
  const size = canvas.clientWidth * (window.devicePixelRatio || 1);
  if (!size) return;
  if (canvas.width !== size) {
    canvas.width = size;
    canvas.height = size;
  }
  const ctx = canvas.getContext('2d');
  ctx.drawImage(src, 0, 0, size, size);
  const P = (v) => ((v + POLE) / (2 * POLE)) * size;
  const ring = (x, z, r, c) => {
    ctx.beginPath();
    ctx.arc(P(x), P(z), r, 0, Math.PI * 2);
    ctx.lineWidth = 2;
    ctx.strokeStyle = c;
    ctx.stroke();
  };
  if (pin) {
    const r = Math.hypot(pin.x, pin.z);
    const k = r > 0 ? (POLE - r) / r : 0;
    const ax = r > 0 ? -pin.x * k : 0;
    const az = r > 0 ? -pin.z * k : POLE;
    ctx.setLineDash([5, 4]);
    ctx.beginPath();
    ctx.moveTo(P(pin.x), P(pin.z));
    ctx.lineTo(P(ax), P(az));
    ctx.strokeStyle = 'rgba(255,255,255,0.8)';
    ctx.lineWidth = 1.5;
    ctx.stroke();
    ctx.setLineDash([]);
    ring(pin.x, pin.z, 6, '#ff5f6d');
    ring(ax, az, 6, '#ffffff');
  }
  if (hover) ring(hover.x, hover.z, 4, 'rgba(255,255,255,0.9)');
}

/** Block position under a pointer on the flat map. */
export function flatPos(canvas, ev) {
  const r = canvas.getBoundingClientRect();
  return { x: ((ev.clientX - r.left) / r.width) * 2 * POLE - POLE, z: ((ev.clientY - r.top) / r.height) * 2 * POLE - POLE };
}

/** The export's own numbers, measured on the ball. */
export function renderStats(table, world) {
  const { meta, stats, ex, places } = world;
  const made = meta.made ? new Date(meta.made).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' }) : '—';
  const byLayer = (l) => places.sites.filter((s) => s.layer === l).length;
  const kinds = Object.entries(stats.kinds).sort((a, b) => b[1] - a[1]).map(([k, n]) => `${n} ${esc(k)}`).join(', ');
  const lower = Object.keys(world.layers).map(cap).join(', ');
  table.innerHTML = rows([
    ['Seed', `<span class="mono">${esc(meta.seed)}</span>`],
    ['Exported', `${made} · ${fmt((meta.millis || 0) / 60000)} min · version ${meta.version}`],
    ['Sampled', `every ${ex.grid.step} blocks, ${fmt(ex.grid.size)}² samples`],
    ['Sea', `${pct(stats.sea)} of the ball`],
    ['Land heights', `<span class="mono">Y ${stats.land.join(' / ')}</span> <span class="muted">(10th / 50th / 90th / 99th percentile)</span>`],
    ['Rivers', stats.planned ? `${pct(stats.river)} of the land is streams and lakes (the drainage plan)` : `${pct(stats.river)} of the land is River biome`],
    ['Biomes', `${stats.present} of ${world.biomes.length} present`],
    ['Regions', `${ex.regions.length} <span class="muted">· ${kinds}</span>`],
    meta.version >= 2 && ['Places', `${byLayer('settlement')} settlement sites · ${places.towns.length} towns · ${byLayer('landmark')} landmarks · ${byLayer('structure')} structures`],
    meta.version >= 2 && ex.names && ['Named', `${ex.names.lands.length} lands · ${ex.names.waters.length} rivers and lakes`],
    ['Lower layers', lower || '<span class="muted">not in this export (version 2 maps them)</span>'],
  ]);
}

/** A list: click or Enter on a row to fly there and pin it. */
function listTable(host, head, items, cells, onPick) {
  host.innerHTML =
    `<thead><tr>${head.map((h) => `<th scope="col">${h}</th>`).join('')}</tr></thead><tbody>` +
    items.map((it, i) => `<tr tabindex="0" data-i="${i}">${cells(it).map((c) => `<td>${c}</td>`).join('')}</tr>`).join('') +
    '</tbody>';
  const go = (tr) => tr && onPick(items[Number(tr.dataset.i)]);
  host.onclick = (e) => go(e.target.closest('tr[data-i]'));
  host.onkeydown = (e) => {
    if (e.key === 'Enter') go(e.target.closest('tr[data-i]'));
  };
}

/** The export's lists: regions always; with version 2, settlements and landmarks, and the named waters. */
export function renderLists(world, els, onPick) {
  const { ex, places } = world;
  const ringName = (i) => (ex.rings[i] ? cap(ex.rings[i].name) : '—');
  const land = ex.regions.filter((r) => r.kind !== 'Sea').sort((a, b) => a.ring - b.ring || a.title.localeCompare(b.title));
  listTable(els.regions, ['Region', 'Kind', 'Ring', 'Levels'], land, (r) => [esc(r.title), esc(r.kind), ringName(r.ring), esc(r.levels ?? '—')], onPick);
  els.regionsCount.textContent = land.length;
  const towns = places.towns.map((t) => ({ ...t, label: t.name, what: `Town · ${esc(t.tier ?? '')}` }));
  const sites = places.sites.filter((s) => s.layer !== 'structure').sort((a, b) => a.r - b.r).map((s) => ({ ...s, label: s.name, what: cap(s.layer) }));
  const list = [...towns, ...sites];
  listTable(els.places, ['Place', 'What', 'From the Foundry'], list, (p) => [esc(p.label), p.what, fmt(p.r)], onPick);
  els.placesCount.textContent = list.length || '—';
  const waters = ex.names ? ex.names.waters.slice(0, 60) : [];
  listTable(els.waters, ['Water', 'Kind', 'km²'], waters, (w) => [esc(w.name), cap(w.kind), w.km2.toFixed(1)], onPick);
  els.watersCount.textContent = waters.length || '—';
}

export function renderLegend(host, world) {
  const ringRows = world.ex.rings
    .map((r, i, all) => {
      const st = RING_STYLE[r.name] || { acts: '?', color: [200, 200, 200] };
      return `<tr><td>${swatch(wash(st.color, 0.3))}</td><th scope="row">${cap(r.name)}</th><td>Acts ${st.acts}</td><td class="mono">${fmt(i ? all[i - 1].outer : 0)}–${fmt(r.outer)}</td></tr>`;
    })
    .join('');
  host.innerHTML = `<table class="legend"><thead><tr><th></th><th scope="col">Ring</th><th scope="col">Acts</th><th scope="col">Blocks out</th></tr></thead><tbody>${ringRows}</tbody></table>
  <ul class="marks">
    <li><i class="mk ci" style="--c:#9a3322"></i>The Sunken Foundry, the north pole. Vermilion axis: the Descent and the floors' seams</li>
    <li><i class="mk ci" style="--c:#3f8f86"></i>The Rising, the south pole: a mouth in every layer. Verdigris axis</li>
    <li><i class="mk ln" style="--c:${css(wash(RIVER, 0.15))}"></i>River biome <i class="mk ci big" style="--c:${css(RUBRIC)}"></i>Founded town <i class="mk ci dotted" style="--c:${css(PARCH)}"></i>Settlement site</li>
    <li><i class="mk ci" style="--c:${CULTURE_COLOR.starwatch}"></i>Landmark <i class="mk dot" style="--c:#3a281a"></i>Structure (forecast from its structure set)</li>
    <li>Graticule: 30° meridians, 15° parallels, the equator 5,009 out</li>
  </ul>`;
}
