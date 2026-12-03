// Wires the export, the painted maps, the reveal, the globe and the panel together. The page draws one world-map
// export (worldmap.json beside it, or a file opened here): the real generator's own samples, nothing simulated.
import { loadExport } from './export.js';
import { buildWorld } from './real.js';
import { paintWorld, MODES, biomePalette } from './realpaint.js';
import { makeReveal, stageText, STAGES } from './reveal.js';
import { SHELLS, paintLayer, paintGrain } from './layers.js';
import { createGlobe } from './scene.js';
import * as P from './panel.js';

const $ = (id) => document.getElementById(id);
const els = Object.fromEntries(
  ['stage', 'labels', 'progress', 'mode', 'cut', 'peel', 'relief', 'reliefOut', 'readout', 'readoutTitle', 'column', 'columnNote', 'ores', 'flat', 'stats', 'legend', 'regions', 'places', 'waters', 'regionsCount', 'placesCount', 'watersCount', 'exportInfo', 'openExport', 'play', 'scrub', 'stageCap', 'skip'].map((id) => [id, $(id)]),
);
const CUTS = [
  { id: 'none', name: 'Whole' },
  { id: 'quarter', name: 'Quarter cut' },
  { id: 'half', name: 'Half cut' },
];
const view = {
  mode: 'biomes',
  relief: 1,
  layers: { rivers: true, regionBorders: false, ringBorders: false, settlements: true, landmarks: true, structures: false, graticule: true, labels: true, furniture: true },
};
const DURATION = 16000; // ms for the whole reveal
const tick = () => new Promise((r) => requestAnimationFrame(() => setTimeout(r, 0)));
const globe = createGlobe(els.stage, els.labels);
const mapCanvas = document.createElement('canvas');
let world = null;
let reveal = null;
let pinned = null;
let hover = null;
const play = { t: 1, on: false, last: 0, relief: -1 };

function labelSpecs(w) {
  const specs = [
    { text: 'Sunken Foundry', disc: [0, 0], cls: 'pole', lift: -175 },
    { text: 'The Rising', disc: [0, 10000], cls: 'pole rise', lift: 90 },
    { text: 'Crust · Y −64 to 320', callout: true, r: 0.985, alpha: 0.5, band: 0, cls: 'layer' },
    { text: 'Uncharted rock', callout: true, r: 0.62, alpha: 0.75, band: 0, cls: 'layer dim' },
    { text: 'Undergarden 1:4', callout: true, r: 0.25, alpha: 1.15, band: 1, cls: 'layer' },
    { text: 'Nether 1:8', callout: true, r: 0.12, alpha: 1.6, band: 2, cls: 'layer' },
    { text: 'Core 1:16', callout: true, r: 0.035, alpha: 2.2, band: 3, cls: 'layer' },
  ];
  const land = w.ex.regions.filter((r) => r.kind !== 'Sea' && r.ring >= 0);
  land.forEach((r, i) => specs.push({ text: r.title, disc: [r.x, r.z], cls: 'region', at: 'region', rank: i / land.length, minZoom: 3.2 }));
  for (const t of w.places.towns) specs.push({ text: t.name, disc: [t.x, t.z], cls: 'hub', at: 'place' });
  if (w.ex.names) for (const l of w.ex.names.lands.slice(0, 24)) specs.push({ text: l.name, disc: [l.x, l.z], cls: 'land', at: 'region', rank: 0.5 });
  return specs;
}

function drawFlat() {
  if (world) P.drawFlat(els.flat, mapCanvas, pinned, hover && hover.kind === 'surface' && hover.shell === 0 ? hover : null);
}

/** The finished map in the current mode and layers (the reveal's last frame). */
function paintFinal() {
  paintWorld(mapCanvas, world, view.mode, view.layers);
  globe.refreshTexture('overworld');
  globe.setLabelFilter(null);
  drawFlat();
}

/** Shows the reveal at t (0 noise, 1 the finished map) on the globe, the flat map and the player. */
function showAt(t) {
  play.t = Math.max(0, Math.min(1, t));
  els.scrub.value = String(Math.round(play.t * 1000));
  if (play.t >= 1) {
    play.on = false;
    els.play.textContent = '↻ Replay';
    els.stageCap.textContent = 'The world as the export holds it';
    if (play.relief !== view.relief) globe.setRelief((play.relief = view.relief));
    paintFinal();
    return;
  }
  if (mapCanvas.width !== reveal.size) {
    mapCanvas.width = reveal.size;
    mapCanvas.height = reveal.size;
  }
  const stage = reveal.draw(mapCanvas, play.t);
  els.stageCap.textContent = stageText(stage);
  // Relief rises with the router's stage, in a few steps (each one rebuilds the crust's mesh).
  const rise = Math.round(Math.min(1, play.t / STAGES[0].until) * 8) / 8;
  if (rise * view.relief !== play.relief) globe.setRelief((play.relief = rise * view.relief));
  globe.setLabelFilter((l) => reveal.formed(l, play.t));
  globe.refreshTexture('overworld');
  drawFlat();
}

function frame(now) {
  if (!play.on) return;
  const dt = play.last ? now - play.last : 0;
  play.last = now;
  showAt(play.t + dt / DURATION);
  if (play.on) requestAnimationFrame(frame);
}

function setPlaying(on) {
  play.on = on && world !== null;
  els.play.textContent = play.on ? '❚❚ Pause' : play.t >= 1 ? '↻ Replay' : '▶ Play';
  if (play.on) {
    if (play.t >= 1) play.t = 0;
    play.last = 0;
    requestAnimationFrame(frame);
  }
}

function show(info) {
  const target = info || (pinned && { kind: 'surface', shell: 0, x: pinned.x, z: pinned.z });
  els.readoutTitle.textContent = info ? 'Under the cursor' : pinned ? 'Pinned point' : 'Under the cursor';
  P.renderReadout(els.readout, target, world);
  P.renderOres(els.ores, target, world);
}

function pin(x, z) {
  pinned = { x, z };
  globe.setPin(pinned);
  P.renderColumn(els.column, els.columnNote, { kind: 'surface', shell: 0, x, z });
  show(null);
  drawFlat();
}

/** Shows an export; `inPlace` takes it without replaying the reveal (a later pass of the same world). */
async function open(source, inPlace = false) {
  els.progress.hidden = false;
  setPlaying(false);
  try {
    const ex = await loadExport(source, (m) => (els.progress.textContent = m));
    world = await buildWorld(ex, (m) => (els.progress.textContent = m));
  } catch (e) {
    els.progress.innerHTML = `${P.esc(e.message || e)}<br>Open a world-map export (the <span class="mono">worldmap.json</span> that <span class="mono">/exile_wilderness worldmap</span> writes) with the button above.`;
    return;
  }
  const { meta } = world;
  els.exportInfo.innerHTML = `Seed <b class="mono">${P.esc(meta.seed)}</b> · exported ${meta.made ? new Date(meta.made).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' }) : '—'} · version ${meta.version}`;
  els.progress.textContent = 'Painting the maps';
  await tick();
  world.palette = biomePalette(world.biomes);
  mapCanvas.width = 1024; // blank until the reveal (or the finished map) paints it
  mapCanvas.height = 1024;
  const textures = { overworld: mapCanvas };
  for (const sh of SHELLS.slice(1)) textures[sh.id] = paintLayer(document.createElement('canvas'), sh, world, world.palette, 512);
  globe.setWorld(world, textures, paintGrain(document.createElement('canvas'), 1612));
  globe.setLabels(labelSpecs(world));
  P.renderStats(els.stats, world);
  P.renderLegend(els.legend, world);
  P.renderLists(world, els, (it) => {
    if (globe.state.peel !== 0) els.peel.querySelector('button').click(); // back to the surface first
    globe.flyTo(it.x, it.z);
    pin(it.x, it.z);
  });
  show(null);
  reveal = await makeReveal(world, view.layers, (m) => (els.progress.textContent = m));
  els.progress.hidden = true;
  const still = inPlace || matchMedia('(prefers-reduced-motion: reduce)').matches;
  showAt(still ? 1 : 0);
  setPlaying(!still);
}

// Controls.
P.segmented(els.mode, MODES, view.mode, (m) => {
  view.mode = m;
  if (world) showAt(1);
});
P.segmented(els.cut, CUTS, 'none', (c) => globe.setCut(c));
globe.setCut('none'); // the reveal plays on the whole globe; the cuts open it afterwards
P.segmented(els.peel, SHELLS.map((s, i) => ({ id: i, name: s.name })), 0, (p) => globe.setPeel(p));
let reliefFrame = 0;
els.relief.addEventListener('input', () => {
  view.relief = Number(els.relief.value);
  els.reliefOut.textContent = view.relief === 0 ? 'flat' : `${view.relief}×`;
  cancelAnimationFrame(reliefFrame);
  reliefFrame = requestAnimationFrame(() => {
    if (play.t >= 1) globe.setRelief((play.relief = view.relief));
  });
});
document.querySelectorAll('input[data-layer]').forEach((box) => {
  box.checked = !!view.layers[box.dataset.layer];
  box.addEventListener('change', () => {
    view.layers[box.dataset.layer] = box.checked;
    if (box.dataset.layer === 'labels') globe.setLabelsOn(box.checked);
    else if (box.dataset.layer === 'furniture') globe.setFurnitureOn(box.checked);
    else if (world) showAt(1);
  });
});
els.play.addEventListener('click', () => setPlaying(!play.on));
els.skip.addEventListener('click', () => {
  setPlaying(false);
  if (world) showAt(1);
});
els.scrub.addEventListener('input', () => {
  setPlaying(false);
  if (world) showAt(Number(els.scrub.value) / 1000);
});
els.openExport.addEventListener('change', () => {
  if (els.openExport.files[0]) open(els.openExport.files[0]);
});

// Pointing and picking on the globe: hover reads out, a click (not a drag) pins.
let hoverFrame = 0;
let down = null;
els.stage.addEventListener('pointermove', (e) => {
  if (!world) return;
  cancelAnimationFrame(hoverFrame);
  hoverFrame = requestAnimationFrame(() => {
    hover = globe.pick(e.clientX, e.clientY);
    show(hover);
    drawFlat();
  });
});
els.stage.addEventListener('pointerleave', () => {
  hover = null;
  show(null);
  drawFlat();
});
els.stage.addEventListener('pointerdown', (e) => (down = [e.clientX, e.clientY]));
els.stage.addEventListener('pointerup', (e) => {
  if (!world || !down || Math.hypot(e.clientX - down[0], e.clientY - down[1]) > 5) return;
  const info = globe.pick(e.clientX, e.clientY);
  if (info && info.kind === 'surface') {
    const sc = SHELLS[info.shell].scale;
    pin(info.x * sc, info.z * sc);
  }
});
els.flat.addEventListener('pointermove', (e) => {
  if (!world) return;
  hover = { kind: 'surface', shell: 0, ...P.flatPos(els.flat, e) };
  show(hover);
  drawFlat();
});
els.flat.addEventListener('pointerleave', () => {
  hover = null;
  show(null);
  drawFlat();
});
els.flat.addEventListener('click', (e) => {
  if (!world) return;
  const p = P.flatPos(els.flat, e);
  pin(p.x, p.z);
});
new ResizeObserver(drawFlat).observe(els.flat);

const EXPORT = new URL('worldmap.json', document.baseURI).href;

/** Watches the export beside the page and takes each new one in place, so a world sharpens as its passes land. */
async function watch() {
  let seen = null;
  for (;;) {
    const res = await fetch(EXPORT, { method: 'HEAD', cache: 'no-store' }).catch(() => null);
    const stamp = res && res.ok ? res.headers.get('last-modified') : null;
    if (stamp && stamp !== seen) {
      const first = seen === null;
      seen = stamp;
      await open(`${EXPORT}?${Date.parse(stamp)}`, !first);
    }
    await new Promise((r) => setTimeout(r, 4000));
  }
}

if (new URLSearchParams(location.search).has('live')) watch();
else open(EXPORT);
