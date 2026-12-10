// The gallery: every model in index.json (build_index.py) and any the folders hold that it doesn't yet, as one table
// grouped by rung, shots, adds and creatures, each row with its thumbnail, clips, size and audit marks, and one
// click to open it in the viewer.
import { Thumbs, SIZE } from './thumbs.js';

/**
 * An index.json row (build_index.py). Fields past Entry's are there for bosses only, or once the index has run.
 * @typedef {import('./thumbs.js').Entry & {
 *   title: string, kind: string, group: string, order: number, clips: number, cubes: number, bones?: number,
 *   rung?: string, owner?: string, plan?: string, epithet?: string, fresh?: boolean,
 *   status?: {ok: number, partial: number, no: number, failing: string[]},
 *   overhaul?: {rank: number, redo: string, issue: number|null}
 * }} Row
 */
/** @typedef {{generated: string, roots: {assets: string, dir: string}[], models: Row[]}} Index */

const DEFAULT_ASSETS = '/mods/exile-frontier/src/main/resources/assets/exile_frontier';
const ISSUES = 'https://github.com/cybersicilian/exilecraft/issues/';
const $ = (id) => /** @type {HTMLElement} */ (document.getElementById(id));
const esc = (s) => String(s ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c] || c);

/** @returns {Promise<Index>} */
async function loadIndex() {
  try {
    const r = await fetch('index.json', { cache: 'no-store' });
    if (r.ok) return /** @type {Index} */ (await r.json());
  } catch { /* no index yet: the folders alone */ }
  return { generated: '', roots: [{ assets: DEFAULT_ASSETS, dir: 'geo/entity' }], models: [] };
}

/**
 * Models the folders hold that the index doesn't (landed since it was written), from the server's listing.
 * @param {Index} index
 * @returns {Promise<Row[]>}
 */
async function discover(index) {
  const known = new Set(index.models.map((m) => `${m.assets}|${m.model}`));
  const found = [];
  for (const root of index.roots) {
    let text = '';
    try {
      const r = await fetch(`${root.assets}/${root.dir}/`, { cache: 'no-store' });
      if (!r.ok) continue;
      text = await r.text();
    } catch { continue; }
    const lead = root.dir.replace(/^geo\/entity\/?/, '');
    for (const [, stem] of text.matchAll(/href="([^"/]+)\.geo\.json"/g)) {
      const model = lead ? `${lead}/${decodeURIComponent(stem)}` : decodeURIComponent(stem);
      if (known.has(`${root.assets}|${model}`)) continue;
      found.push({ id: `${root.assets}|${model}`, model, assets: root.assets, skin: null, title: model, kind: 'new',
        group: 'New since the index (run build_index.py)', order: 900, clips: 0, cubes: 0, fresh: true });
    }
  }
  return found;
}

/** @param {Row} m */
function viewerLink(m) {
  const q = new URLSearchParams({ model: m.model });
  if (m.assets !== DEFAULT_ASSETS) q.set('assets', m.assets);
  if (m.skin && m.skin !== m.model) q.set('tex', m.skin);
  return `index.html?${q}`;
}

/** @param {Row} m */
function marks(m) {
  const s = m.status;
  if (!s) return '<span class="dim">–</span>';
  const tip = s.failing.length ? s.failing.join('\n') : 'every check passes';
  return `<span title="${esc(tip)}"><b class="ok">${s.ok}✓</b> <b class="part">${s.partial}~</b> <b class="no">${s.no}✗</b></span>`;
}

/** @param {Row} m */
function overhaul(m) {
  const o = m.overhaul;
  if (!o) return '';
  const issue = o.issue ? ` <a href="${ISSUES}${o.issue}" target="_blank" rel="noopener">#${o.issue}</a>` : '';
  return `<span class="rank" title="${esc(o.redo)}">#${o.rank}</span>${issue}<div class="redo">${esc(o.redo)}</div>`;
}

/** @param {Row} m */
function row(m) {
  const what = m.kind === 'boss' ? [m.rung && `rung ${m.rung}`, m.epithet && `<i>${esc(m.epithet)}</i>`].filter(Boolean).join(' · ')
    : m.owner ? `${m.kind} of ${esc(m.owner.replace(/_/g, ' '))}` : esc(m.kind);
  const plan = m.plan ? ` <a class="dim" href="/${esc(m.plan)}" target="_blank" rel="noopener">plan</a>` : '';
  return `<tr data-id="${esc(m.id)}" data-href="${esc(viewerLink(m))}" tabindex="0">`
    + `<td class="thumb"><canvas width="${SIZE}" height="${SIZE}"></canvas></td>`
    + `<td><a href="${esc(viewerLink(m))}">${esc(m.title)}</a>${plan}<div class="dim">${what} · <code>${esc(m.model)}</code></div></td>`
    + `<td class="num" data-clips>${m.clips || ''}</td><td class="num">${m.cubes || ''}</td>`
    + `<td>${marks(m)}</td><td>${overhaul(m)}</td></tr>`;
}

/**
 * Draws the table, one body per group in index order, filtered by the search box and the kind buttons.
 * @param {Row[]} rows
 */
function render(rows) {
  const q = /** @type {HTMLInputElement} */ ($('search')).value.trim().toLowerCase();
  const kinds = new Set([...document.querySelectorAll('#kinds input:checked')].map((b) => /** @type {HTMLInputElement} */ (b).value));
  const shown = rows.filter((m) => (kinds.has(m.kind) || (m.kind === 'new' && kinds.size))
    && (!q || `${m.title} ${m.model} ${m.owner || ''} ${m.epithet || ''} ${m.rung || ''}`.toLowerCase().includes(q)));
  const groups = new Map();
  for (const m of shown) (groups.get(m.group) || groups.set(m.group, []).get(m.group)).push(m);
  const table = /** @type {HTMLTableElement} */ ($('models'));
  table.querySelectorAll('tbody').forEach((b) => b.remove());
  for (const [name, list] of groups) {
    const body = document.createElement('tbody');
    body.innerHTML = `<tr class="group"><th colspan="6">${esc(name)} <span class="dim">${list.length}</span></th></tr>`
      + list.map(row).join('');
    table.append(body);
  }
  $('count').textContent = `${shown.length} of ${rows.length} models`;
  return shown;
}

/**
 * Thumbnails for rows as they scroll into view, and the hovered row's idle live.
 * @param {Thumbs} thumbs
 * @param {Map<string, Row>} byId
 */
function wireThumbs(thumbs, byId) {
  const drawn = new Set();
  const seen = new IntersectionObserver((items) => {
    for (const it of items) {
      if (!it.isIntersecting) continue;
      const tr = /** @type {HTMLElement} */ (it.target);
      const m = byId.get(tr.dataset.id || '');
      const canvas = tr.querySelector('canvas');
      seen.unobserve(tr);
      if (!m || !canvas || drawn.has(m.id)) continue;
      drawn.add(m.id);
      thumbs.still(m, canvas).then((n) => {
        const cell = tr.querySelector('[data-clips]');
        if (cell && !cell.textContent) cell.textContent = String(n);
      }).catch(() => { tr.classList.add('broken'); });
    }
  }, { rootMargin: '200px' });
  return () => {
    document.querySelectorAll('#models tr[data-id]').forEach((tr) => {
      const id = /** @type {HTMLElement} */ (tr).dataset.id || '';
      drawn.delete(id); // a re-render made new canvases
      seen.observe(tr);
      let stop = /** @type {(() => void)|null} */ (null);
      tr.addEventListener('mouseenter', () => {
        const m = byId.get(id);
        const canvas = tr.querySelector('canvas');
        if (m && canvas) stop = thumbs.live(m, canvas);
      });
      tr.addEventListener('mouseleave', () => { stop?.(); stop = null; });
      tr.addEventListener('click', (e) => {
        if (e.target instanceof HTMLAnchorElement) return;
        location.href = /** @type {HTMLElement} */ (tr).dataset.href || '';
      });
      tr.addEventListener('keydown', (e) => { if (/** @type {KeyboardEvent} */ (e).key === 'Enter') location.href = /** @type {HTMLElement} */ (tr).dataset.href || ''; });
    });
  };
}

async function start() {
  const index = await loadIndex();
  const rows = [...index.models, ...(await discover(index))];
  const byId = new Map(rows.map((m) => [m.id, m]));
  $('generated').textContent = index.generated ? `index written ${index.generated}` : 'no index.json yet: folders only';
  const kinds = [...new Set(rows.map((m) => m.kind).filter((k) => k !== 'new'))];
  $('kinds').innerHTML = kinds.map((k) => `<label><input type="checkbox" value="${k}" checked> ${k.endsWith('s') ? `${k}es` : `${k}s`}</label>`).join('');
  const thumbs = new Thumbs();
  const observe = wireThumbs(thumbs, byId);
  const redraw = () => { render(rows); observe(); };
  $('search').addEventListener('input', redraw);
  $('kinds').addEventListener('change', redraw);
  redraw();
}

start().catch((err) => { $('count').textContent = String(err); console.error(err); });
