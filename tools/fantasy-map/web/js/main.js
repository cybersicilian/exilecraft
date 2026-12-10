// Wires the atlas page: loads the bundle beside it, builds the features, the view and the chrome.
import { loadAtlas } from './atlas.js';
import { slopes } from './paint.js';
import { buildFeatures } from './features.js';
import { makeView } from './view.js';
import { makeLayers, makeSearch, showReadout, showCard, showScale, slug } from './ui.js';
import { FONT } from './labels.js';

const $ = (id) => document.getElementById(id);

async function start() {
  const status = $('loading-text');
  const A = await loadAtlas('atlas.json', (bytes) => { status.textContent = `${(bytes / 1048576).toFixed(1)} MB`; });
  status.textContent = 'Inking';
  await document.fonts.load(`16px ${FONT}`).catch(() => null);
  await document.fonts.load(`italic 16px ${FONT}`).catch(() => null);
  slopes(A);
  const feats = buildFeatures(A);
  document.title = `Atlas of seed ${A.seed}`;
  $('seed').textContent = A.seed;
  let view = null;
  const on = makeLayers(A, (tiles) => view && view.redraw(tiles));
  view = makeView($('map'), A, feats, on);
  view.fit();
  $('loading').hidden = true;

  const bySlug = new Map(feats.map((f) => [slug(f.name), f]));
  const pick = (f, fly) => {
    view.setPick(f ? f.id : null);
    showCard(A, f, () => pick(null));
    if (f && fly) view.flyTo(f.x, f.z, Math.max(view.cam.zoom, Math.min(7, Math.max(f.labelZ, f.markZ < 99 ? f.markZ : f.labelZ) + 1.2)));
    try { history.replaceState(null, '', f ? `#${slug(f.name)}` : location.pathname + location.search); } catch { /* sandboxed */ }
  };
  makeSearch(feats, (f) => pick(f, true));

  view.on('move', ([x, z]) => showReadout(A, x, z));
  view.on('click', (sx, sy) => {
    const z = view.cam.zoom;
    let best = null;
    let bd = 16;
    for (const f of feats) {
      if (!on[f.layer]) continue;
      const markOn = f.mark && z >= f.markZ;
      const labelOn = z >= f.labelZ && z <= f.labelMax;
      if (!markOn && !labelOn) continue;
      const [x, y] = view.cam.toScreen(f.x, f.z);
      const d = Math.hypot(x - sx, y - sy) - (markOn ? 4 : 0);
      if (d < bd) { bd = d; best = f; }
    }
    pick(best, false);
  });

  $('zoom-in').addEventListener('click', () => view.zoomBy(0.75));
  $('zoom-out').addEventListener('click', () => view.zoomBy(-0.75));
  $('zoom-home').addEventListener('click', () => { pick(null); view.fit(); });
  addEventListener('keydown', (e) => {
    if (e.target instanceof HTMLInputElement) return;
    const step = 120;
    const keys = { ArrowLeft: [-step, 0], ArrowRight: [step, 0], ArrowUp: [0, -step], ArrowDown: [0, step] };
    if (keys[e.key]) { view.panBy(...keys[e.key]); e.preventDefault(); }
    else if (e.key === '+' || e.key === '=') view.zoomBy(0.5);
    else if (e.key === '-') view.zoomBy(-0.5);
    else if (e.key === '/') { $('q').focus(); e.preventDefault(); }
  });
  const tick = () => { showScale((2 * A.E) / (256 * 2 ** view.cam.zoom)); requestAnimationFrame(tick); };
  tick();
  const fromHash = () => { const f = bySlug.get(location.hash.slice(1)); if (f) pick(f, true); };
  addEventListener('hashchange', fromHash);
  fromHash();
}

start().catch((e) => {
  $('loading-text').textContent = String(e.message || e);
});
