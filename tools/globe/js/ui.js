// The panel: controls, the readout for whatever is under the cursor, the column down through the layers, the ore
// column, the flat map, this seed's numbers and the lists of places.
import { RINGS, BEYOND, EXTENT } from './rings.js';
import { POLE, SPHERE_R, areaScale } from './sphere.js';
import { renderOreTable, familyId } from './ores.js';
import { wash } from './paint.js';
import { SEA } from './terrain.js';
import { SHELLS, BANDS, layerBiome, column } from './layers.js';
import { SETTLEMENT, LANDMARKS } from './sites.js';
import { sample } from './world.js';

const fmt = (v) => Math.round(v).toLocaleString('en-GB').replace(/^-/, '−');
const xz = (x, z) => `<span class="mono">${fmt(x)}, ${fmt(z)}</span>`;
const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
const swatch = (rgb) => `<i class="sw" style="background:rgb(${rgb.map(Math.round).join(',')})"></i>`;
const rows = (list) => list.filter(Boolean).map(([k, v]) => `<tr><th scope="row">${k}</th><td>${v}</td></tr>`).join('');
const COMPASS = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'];
/** Bearing from the Foundry, clockwise from north (-z). */
export const bearing = (x, z) => ((Math.atan2(x, -z) * 180) / Math.PI + 360) % 360;
/** Latitude on the sphere: 90° N at the Foundry, the equator 5,009 out, 90° S at the rim. */
const latText = (r) => {
  const lat = 90 - (r / POLE) * 180;
  return `${Math.abs(lat).toFixed(0)}° ${lat >= 0 ? 'N' : 'S'}`;
};
const bearingText = (x, z) => `${Math.round(bearing(x, z))}° ${COMPASS[Math.round(bearing(x, z) / 45) % 8]}`;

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
}

/** What the cursor is over, as label/value rows. */
export function renderReadout(table, info, world, s32) {
  if (!info || !world) {
    table.innerHTML = rows([['', '<span class="muted">Point at the globe or the flat map.</span>']]);
    return;
  }
  if (info.kind === 'band') {
    const band = BANDS[info.band];
    const depth = (1 - info.depth) * SPHERE_R;
    table.innerHTML = rows([
      ['Cross-section', band ? esc(band.name) : 'The Core (inner core)'],
      ['Depth', `≈ ${fmt(depth)} blocks under sea level, at the globe's scale`],
      ['Radius', `${(info.depth * 100).toFixed(1)}% of the crust's sphere (${fmt(info.depth * SPHERE_R)} of ${fmt(SPHERE_R)})`],
    ]);
    return;
  }
  const sh = SHELLS[info.shell];
  if (info.shell > 0) {
    const b = layerBiome(sh, s32, info.x, info.z);
    const r = Math.hypot(info.x, info.z);
    table.innerHTML = rows([
      ['Layer', `${sh.name}, the ${sh.part} (1:${sh.scale}) · Acts ${sh.acts}`],
      ['Position', xz(info.x, info.z)],
      ['From its centre', `${fmt(r)} of ${fmt(sh.disc)} blocks · ${bearingText(info.x, info.z)}`],
      ['Biome', `${swatch(b.color)}${esc(b.name)} <span class="muted">(stand-in layout)</span>`],
      ['Overworld above', xz(info.x * sh.scale, info.z * sh.scale)],
    ]);
    return;
  }
  const s = sample(world, info.x, info.z);
  if (!s) return;
  const ring = s.ring >= BEYOND ? null : RINGS[s.ring];
  const S = world.sites;
  const river = S.riverAt(s.k);
  const lake = S.lakeAt(s.k);
  let water = s.water ? esc(s.water) : 'dry';
  if (lake) water = `${esc(lake.name)}${lake.sealed ? ' · sealed basin, drains under the land' : ''}`;
  else if (s.water.startsWith('stream')) water += ` · catchment ${fmt(s.catchment)} cells`;
  table.innerHTML = rows([
    ['Position', xz(s.x, s.z)],
    ['From the Foundry', `${fmt(s.r)} blocks · ${bearingText(s.x, s.z)} · latitude ${latText(s.r)}`],
    ['Ring', ring ? `${swatch(ring.color)}${ring.name} · Acts ${ring.acts}` : 'The Boundary Seas'],
    ['Surface', `Y ${s.y}${s.y < SEA ? ` · ${SEA - s.y} under sea level` : ''}`],
    ['Biome', `${esc(s.biome)}${s.swapped ? ' <span class="muted">(swapped in by the ring)</span>' : ''}`],
    ['Water', water],
    river && ['River', esc(river.name)],
    ['Region', s.region ? `${esc(s.region.name)} <span class="muted">· ${s.region.kind} · ${s.region.voice}</span>` : '—'],
    s.region && s.region.peak && ['Its peak', `${esc(s.region.peak.name)} · Y ${s.region.peak.y}`],
    ['Climate', `<span class="mono">T ${s.T.toFixed(2)} · H ${s.H.toFixed(2)}</span>`],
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
  const col = column(x, z);
  const r = Math.hypot(x, z);
  table.innerHTML =
    `<thead><tr><th scope="col">Layer</th><th scope="col">Under here</th><th scope="col">Under the antipode</th></tr></thead><tbody>` +
    col.rows.map((row) => `<tr><th scope="row">${row.shell.name} <span class="muted">1:${row.shell.scale}</span></th><td>${xz(...row.here)}</td><td>${xz(...row.there)}</td></tr>`).join('') +
    '</tbody>';
  note.innerHTML =
    `Antipode: ${fmt(POLE - r)} out on the opposite bearing. Pole to pole is ${fmt(POLE)}; the map stretches a feature here ${(1 / Math.max(0.01, areaScale(r))).toFixed(1)}× along the rim. ` +
    `Ways down: the Descent at the Foundry (${fmt(r)} away) or the Rising at <span class="mono">0, 10,000</span>.`;
}

/** The ore table under the point: every ore that forms here against the column, the rest folded away. */
export function renderOres(host, info, world) {
  const at = { layer: 'overworld', family: '', ocean: false, ring: -1, surface: null };
  if (info && info.kind === 'surface') {
    at.layer = SHELLS[info.shell].id;
    if (info.shell === 0 && world) {
      const s = sample(world, info.x, info.z);
      if (s) {
        at.surface = s.y;
        at.ring = s.ring;
        at.ocean = world.water[s.k] === 1;
        at.family = familyId(world.fam[s.k]);
      }
    }
  }
  renderOreTable(host, at);
}

/** The flat map: the painted disc square with the pinned point, its antipode and the cursor. */
export function drawFlat(canvas, src, pin, hover) {
  const size = canvas.clientWidth * (window.devicePixelRatio || 1);
  if (canvas.width !== size) {
    canvas.width = size;
    canvas.height = size;
  }
  const ctx = canvas.getContext('2d');
  ctx.drawImage(src, 0, 0, size, size);
  const P = (v) => ((v + EXTENT) / (2 * EXTENT)) * size;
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
  return { x: ((ev.clientX - r.left) / r.width) * 2 * EXTENT - EXTENT, z: ((ev.clientY - r.top) / r.height) * 2 * EXTENT - EXTENT };
}

export function renderStats(table, world) {
  const S = world.sites;
  const kinds = {};
  for (const r of S.live) kinds[r.kind] = (kinds[r.kind] || 0) + 1;
  const bySize = (sz) => S.settlements.filter((p) => p.size === sz).length;
  const want = (sz) => SETTLEMENT[sz].counts.reduce((a, b) => a + b, 0);
  const d = world.drain.stats;
  table.innerHTML = rows([
    ['Regions', `${S.live.length} <span class="muted">· ${Object.entries(kinds).sort((a, b) => b[1] - a[1]).map(([k, n]) => `${n} ${k}`).join(', ')}</span>`],
    ['Rivers named', `${S.rivers.length}`],
    ['Lakes', `${S.lakes.length} <span class="muted">· ${S.lakes.filter((l) => l.sealed).length} sealed basins</span>`],
    ['Stream cells', `${fmt(d.streams)} open · ${fmt(d.buried)} underground <span class="muted">(31-block map cells)</span>`],
    ['Settlements', `${bySize('hub')}/${want('hub')} hubs · ${bySize('hamlet')}/${want('hamlet')} hamlets · ${bySize('steading')}/${want('steading')} steadings`],
    ['Via Romana', `${S.roads.length} roads · ${fmt(S.roads.reduce((a, r) => a + r.length, 0) / 1000)} km on the ball · ${S.roads.reduce((a, r) => a + r.bridges, 0)} bridge cells`],
    ['Landmarks', `${S.landmarks.length} <span class="muted">(${LANDMARKS.length} kinds, two each)</span> · ${S.ziggurats.length} Sands ziggurats`],
    ['Wayside finds', fmt(S.wayside.length)],
    ['Gating anchors', `${world.anchors.size} cells`],
    ['Generated in', `${fmt(world.ms)} ms`],
  ]);
}

/** A sortable-enough list: click a row to fly there and pin it. */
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

export function renderLists(world, els, onPick) {
  const S = world.sites;
  const ringName = (rk) => (rk < BEYOND ? RINGS[rk].name : '—');
  const order = { hub: 0, hamlet: 1, steading: 2 };
  const towns = [...S.settlements].sort((a, b) => order[a.size] - order[b.size] || a.ring - b.ring);
  const why = (p) => [p.why.water && 'water', p.why.crossing && 'crossing', p.why.ruin && 'ruin'].filter(Boolean).join(', ') || '—';
  listTable(els.towns, ['Name', 'Size', 'Ring', 'Sited for'], towns, (p) => [esc(p.name), SETTLEMENT[p.size].name, ringName(p.ring), why(p)], onPick);
  listTable(els.marks, ['Name', 'Ring', 'In its biome'], [...S.landmarks, ...S.ziggurats.map((z) => ({ ...z, kind: 'Ziggurat', ring: 2, fits: true }))], (l) => [esc(l.name), ringName(l.ring), l.fits ? 'yes' : 'nearest fit'], onPick);
  const rivers = [...S.rivers].sort((a, b) => b.length - a.length).slice(0, 40);
  listTable(els.rivers, ['River', 'Length', 'Catchment'], rivers, (r) => [esc(r.name), `${fmt(r.length)} b`, `${fmt(r.acc)}`], (r) => onPick({ x: r.label[0], z: r.label[1] }));
  els.townsCount.textContent = S.settlements.length;
  els.marksCount.textContent = S.landmarks.length + S.ziggurats.length;
  els.riversCount.textContent = Math.min(40, S.rivers.length);
}

export function renderLegend(host) {
  const ringRows = RINGS.map((r, i) => `<tr><td>${swatch(wash(r.color, 0.3))}</td><th scope="row">${r.name}</th><td>Acts ${r.acts}</td><td class="mono">${fmt(i ? RINGS[i - 1].outer : 0)}–${fmt(r.outer)}</td></tr>`).join('');
  host.innerHTML = `<table class="legend"><thead><tr><th></th><th scope="col">Ring</th><th scope="col">Acts</th><th scope="col">Blocks out</th></tr></thead><tbody>${ringRows}</tbody></table>
  <ul class="marks">
    <li><i class="mk ci" style="--c:#9a3322"></i>The Sunken Foundry, the north pole. Vermilion axis: the Descent and the floors' seams</li>
    <li><i class="mk ci" style="--c:#3f8f86"></i>The Rising, the south pole: a sea stack at <span class="mono">0, 10,000</span>, a mouth in every layer. Verdigris axis</li>
    <li><i class="mk ci big" style="--c:#962e20"></i>Hub <i class="mk ci dotted" style="--c:#ece0c2"></i>Hamlet <i class="mk ci small" style="--c:#3a281a"></i>Steading</li>
    <li><i class="mk ln" style="--c:rgb(128,52,32)"></i>Via Romana town roads <i class="mk ln" style="--c:rgb(62,92,112)"></i>Streams <i class="mk ln dash" style="--c:rgb(150,60,140)"></i>Underground runs</li>
    <li><i class="mk ci" style="--c:#4f6a9a"></i>Starwatch <i class="mk ci" style="--c:#a86a26"></i>Artificer <i class="mk ci" style="--c:#6e5a3a"></i>Settler landmarks <i class="mk ci" style="--c:#9a4f86"></i>Sands ziggurat</li>
    <li><i class="mk dot" style="--c:#3a281a"></i>Wayside finds: camps, shrines, wells, stands, apiaries, folds, pylons, survey posts</li>
    <li><i class="mk ring" style="--c:#3a281a"></i>Pregenerated circle (1,728) <i class="mk ring" style="--c:#9a3322"></i>Foundry ground (512). Graticule: 30° meridians, 15° parallels, the equator 5,009 out</li>
  </ul>`;
}
