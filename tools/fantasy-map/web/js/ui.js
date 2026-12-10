// The chrome round the map: search, layers, zoom, the place card, the readout under the pointer and the scale.

export const LAYERS = [
  ['relief', 'Relief', true, true], ['biomes', 'Biomes', true, true], ['glyphs', 'Trees and mountains', true, true],
  ['rivers', 'Rivers and lakes', true, true], ['regions', 'Regions', true, true], ['rings', 'Rings', false, true],
  ['roads', 'Roads', true, true], ['settlements', 'Settlements', true, false], ['delves', 'Fallen seats', true, false],
  ['landmarks', 'Landmarks', true, false], ['wayside', 'Wayside', false, false], ['chunks', 'Generated chunks', false, true],
];

const $ = (id) => document.getElementById(id);
const fold = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
export const slug = (s) => fold(s).replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const fmt = (n) => Math.round(n).toLocaleString('en-US').replace(/,/g, ' ');

function remembered() {
  try { return JSON.parse(localStorage.getItem('atlas-layers') || '{}'); } catch { return {}; }
}

/** The layer switches; returns the live state object the painters read. */
export function makeLayers(A, onChange) {
  const saved = remembered();
  const on = {};
  const box = $('layer-list');
  for (const [id, label, dflt, tiles] of LAYERS) {
    if (id === 'chunks' && !A.chunkCells) continue;
    on[id] = id in saved ? !!saved[id] : dflt;
    const row = document.createElement('label');
    row.className = 'switch';
    const input = document.createElement('input');
    input.type = 'checkbox';
    input.id = `layer-${id}`;
    input.checked = on[id];
    input.addEventListener('change', () => {
      on[id] = input.checked;
      try { localStorage.setItem('atlas-layers', JSON.stringify(on)); } catch { /* private mode */ }
      onChange(tiles);
    });
    const span = document.createElement('span');
    span.textContent = label;
    row.append(input, span);
    box.append(row);
  }
  on.water = true;
  $('layers-toggle').addEventListener('click', () => {
    const open = $('layers').classList.toggle('open');
    $('layers-toggle').setAttribute('aria-expanded', String(open));
  });
  return on;
}

/** Search over every named place; `go` flies to and picks one. */
export function makeSearch(feats, go) {
  const q = $('q');
  const list = $('hits');
  const index = feats.filter((f) => f.kind !== 'structure' && f.kind !== 'wayside').map((f) => [fold(f.name), f]);
  let hits = [];
  let sel = 0;
  function render() {
    list.replaceChildren(...hits.map((f, i) => {
      const li = document.createElement('li');
      li.id = `hit-${i}`;
      li.setAttribute('role', 'option');
      li.setAttribute('aria-selected', String(i === sel));
      const n = document.createElement('span');
      n.textContent = f.name;
      const k = document.createElement('small');
      k.textContent = f.word;
      li.append(n, k);
      li.addEventListener('pointerdown', (e) => { e.preventDefault(); choose(i); });
      return li;
    }));
    list.hidden = hits.length === 0;
    q.setAttribute('aria-expanded', String(hits.length > 0));
    if (hits.length) q.setAttribute('aria-activedescendant', `hit-${sel}`);
  }
  function choose(i) {
    const f = hits[i];
    if (!f) return;
    go(f);
    q.blur();
    hits = [];
    render();
  }
  q.addEventListener('input', () => {
    const t = fold(q.value.trim());
    sel = 0;
    if (!t) { hits = []; render(); return; }
    const scored = [];
    for (const [n, f] of index) {
      const at = n.indexOf(t);
      if (at < 0) continue;
      const s = at === 0 ? 0 : n[at - 1] === ' ' ? 1 : 2;
      scored.push([s, -f.prio, n.length, f]);
    }
    scored.sort((a, b) => a[0] - b[0] || a[1] - b[1] || a[2] - b[2]);
    hits = scored.slice(0, 8).map((s) => s[3]);
    render();
  });
  q.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowDown') { sel = Math.min(hits.length - 1, sel + 1); render(); e.preventDefault(); }
    else if (e.key === 'ArrowUp') { sel = Math.max(0, sel - 1); render(); e.preventDefault(); }
    else if (e.key === 'Enter') choose(sel);
    else if (e.key === 'Escape') { q.value = ''; hits = []; render(); }
  });
  q.addEventListener('blur', () => setTimeout(() => { hits = []; render(); }, 120));
}

/** What stands under a block position: biome, region, ground height. */
export function describeAt(A, x, z) {
  const k = A.at(x, z);
  if (k < 0 || Math.hypot(x, z) > A.E) return null;
  const b = A.biomes[A.biome[k]];
  const r = A.region[k] !== 65535 ? A.regions[A.region[k]] : null;
  return { biome: b ? b.name : '', region: r ? r.name : '', y: Math.round(A.height[k]) };
}

export function showReadout(A, x, z) {
  const d = describeAt(A, x, z);
  const el = $('readout');
  if (!d) { el.textContent = ''; return; }
  el.textContent = `${d.region ? `${d.region} · ` : ''}${d.biome} · x ${fmt(x)} z ${fmt(z)} · y ${d.y}`;
}

export function showCard(A, f, close) {
  const card = $('card');
  if (!f) { card.hidden = true; return; }
  const d = describeAt(A, f.x, f.z);
  $('card-name').textContent = f.name;
  const bits = [f.word];
  if (f.people) bits.push(`${fmt(f.people)} people`);
  if (f.height) bits.push(`${f.height} m`);
  if (f.levels) bits.push(`levels ${f.levels}`);
  $('card-kind').textContent = bits.join(' · ');
  $('card-where').textContent = d && d.region && f.kind !== 'region' && f.kind !== 'sea' ? d.region : '';
  $('card-xz').textContent = `x ${fmt(f.x)}  z ${fmt(f.z)}`;
  card.hidden = false;
  $('card-copy').onclick = async () => {
    try { await navigator.clipboard.writeText(`${Math.round(f.x)} ${Math.round(f.z)}`); $('card-copy').textContent = 'Copied'; } catch { $('card-copy').textContent = `${Math.round(f.x)} ${Math.round(f.z)}`; }
    setTimeout(() => { $('card-copy').textContent = 'Copy coordinates'; }, 1600);
  };
  $('card-close').onclick = close;
}

/** A scale bar of a round length about 110 px long at the current zoom (true along any line from the Foundry). */
export function showScale(blocksPerPx) {
  const steps = [10, 20, 50, 100, 200, 500, 1000, 2000, 5000];
  const len = steps.find((s) => s / blocksPerPx >= 80) || 5000;
  $('scale-bar').style.width = `${(len / blocksPerPx).toFixed(1)}px`;
  $('scale-label').textContent = len >= 1000 ? `${len / 1000} km` : `${len} m`;
}
