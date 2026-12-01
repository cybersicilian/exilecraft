// Wires the generators, the painted maps, the globe and the panel together.
import { buildWorld } from './world.js';
import { paintWorld, MODES } from './paint.js';
import { SHELLS, paintLayer, paintGrain } from './layers.js';
import { createGlobe } from './scene.js';
import { seed32 } from './hash.js';
import * as UI from './ui.js';

const $ = (id) => document.getElementById(id);
const els = {
  form: $('seedForm'),
  seed: $('seed'),
  random: $('randomSeed'),
  stage: $('stage'),
  labels: $('labels'),
  progress: $('progress'),
  mode: $('mode'),
  cut: $('cut'),
  peel: $('peel'),
  relief: $('relief'),
  reliefOut: $('reliefOut'),
  readout: $('readout'),
  readoutTitle: $('readoutTitle'),
  column: $('column'),
  columnNote: $('columnNote'),
  ores: $('ores'),
  flat: $('flat'),
  stats: $('stats'),
  legend: $('legend'),
  towns: $('towns'),
  marks: $('marks'),
  rivers: $('rivers'),
  townsCount: $('townsCount'),
  marksCount: $('marksCount'),
  riversCount: $('riversCount'),
};
const CUTS = [
  { id: 'none', name: 'Whole' },
  { id: 'quarter', name: 'Quarter cut' },
  { id: 'half', name: 'Half cut' },
];
const PEELS = SHELLS.map((s, i) => ({ id: i, name: s.name }));
const view = {
  mode: 'biomes',
  layers: { water: true, buried: false, roads: true, settlements: true, landmarks: true, wayside: true, ringBorders: false, graticule: true, labels: true, furniture: true },
};

const tick = () => new Promise((r) => requestAnimationFrame(() => setTimeout(r, 0)));
const globe = createGlobe(els.stage, els.labels);
const mapCanvas = document.createElement('canvas');
let world = null;
let s32 = 0;
let pinned = null;
let hover = null;

/** Numbers are seeds as typed; text hashes the way Minecraft hashes a text seed (Java's String.hashCode). */
function parseSeed(text) {
  const t = text.trim() || '0';
  if (/^-?\d+$/.test(t)) return BigInt.asIntN(64, BigInt(t));
  let h = 0;
  for (let i = 0; i < t.length; i++) h = (Math.imul(31, h) + t.charCodeAt(i)) | 0;
  return BigInt(h);
}

function labelSpecs(w) {
  const S = w.sites;
  const specs = [
    { text: 'Sunken Foundry', disc: [0, 0], cls: 'pole', lift: -175 },
    { text: 'The Rising', disc: [0, 10000], cls: 'pole rise', lift: 90 },
    { text: 'Crust · Y −64 to 320', callout: true, r: 0.985, alpha: 0.5, band: 0, cls: 'layer' },
    { text: 'Uncharted rock', callout: true, r: 0.62, alpha: 0.75, band: 0, cls: 'layer dim' },
    { text: 'Undergarden 1:4', callout: true, r: 0.25, alpha: 1.15, band: 1, cls: 'layer' },
    { text: 'Nether 1:8', callout: true, r: 0.12, alpha: 1.6, band: 2, cls: 'layer' },
    { text: 'Core 1:16', callout: true, r: 0.035, alpha: 2.2, band: 3, cls: 'layer' },
  ];
  for (const p of S.settlements) if (p.size !== 'steading') specs.push({ text: p.name, disc: [p.x, p.z], cls: p.size });
  for (const z of S.ziggurats) specs.push({ text: z.name, disc: [z.x, z.z], cls: 'zig' });
  for (const l of S.landmarks) specs.push({ text: l.kind, disc: [l.x, l.z], cls: 'mark', minZoom: 2.4 });
  return specs;
}

function repaint() {
  if (!world) return;
  paintWorld(mapCanvas, world, view.mode, view.layers);
  globe.refreshTexture('overworld');
  drawFlat();
}

function drawFlat() {
  if (world) UI.drawFlat(els.flat, mapCanvas, pinned, hover && hover.kind === 'surface' && hover.shell === 0 ? hover : null);
}

function show(info) {
  const target = info || (pinned && { kind: 'surface', shell: 0, x: pinned.x, z: pinned.z });
  els.readoutTitle.textContent = info ? 'Under the cursor' : pinned ? 'Pinned point' : 'Under the cursor';
  UI.renderReadout(els.readout, target, world, s32);
  UI.renderOres(els.ores, target, world);
}

function pin(x, z) {
  pinned = { x, z };
  globe.setPin(pinned);
  UI.renderColumn(els.column, els.columnNote, { kind: 'surface', shell: 0, x, z });
  show(null);
  drawFlat();
}

async function generate(text) {
  els.progress.hidden = false;
  els.progress.textContent = 'Starting';
  await tick();
  const seed = parseSeed(text);
  world = await buildWorld(seed, (msg) => (els.progress.textContent = msg));
  s32 = seed32(seed);
  els.progress.textContent = 'Painting the maps';
  await tick();
  paintWorld(mapCanvas, world, view.mode, view.layers);
  const textures = { overworld: mapCanvas };
  for (const sh of SHELLS.slice(1)) textures[sh.id] = paintLayer(document.createElement('canvas'), sh, s32, 512);
  globe.setWorld(world, textures, paintGrain(document.createElement('canvas'), s32));
  globe.setLabels(labelSpecs(world));
  UI.renderStats(els.stats, world);
  UI.renderLists(world, els, (it) => {
    if (globe.state.peel !== 0) els.peel.querySelector('button').click(); // back to the surface first
    globe.flyTo(it.x, it.z);
    pin(it.x, it.z);
  });
  const first = world.sites.settlements.find((p) => p.size === 'hub') || world.sites.settlements[0];
  if (first) pin(first.x, first.z);
  else show(null);
  els.progress.hidden = true;
}

// Controls.
UI.segmented(els.mode, MODES, view.mode, (m) => {
  view.mode = m;
  repaint();
});
UI.segmented(els.cut, CUTS, 'quarter', (c) => globe.setCut(c));
UI.segmented(els.peel, PEELS, 0, (p) => globe.setPeel(p));
let reliefFrame = 0;
els.relief.addEventListener('input', () => {
  const v = Number(els.relief.value);
  els.reliefOut.textContent = v === 0 ? 'flat' : `${v}×`;
  cancelAnimationFrame(reliefFrame);
  reliefFrame = requestAnimationFrame(() => globe.setRelief(v));
});
document.querySelectorAll('input[data-layer]').forEach((box) => {
  box.checked = !!view.layers[box.dataset.layer];
  box.addEventListener('change', () => {
    view.layers[box.dataset.layer] = box.checked;
    if (box.dataset.layer === 'labels') globe.setLabelsOn(box.checked);
    else if (box.dataset.layer === 'furniture') globe.setFurnitureOn(box.checked);
    else repaint();
  });
});
els.form.addEventListener('submit', (e) => {
  e.preventDefault();
  generate(els.seed.value);
});
els.random.addEventListener('click', () => {
  const a = new Uint32Array(2);
  crypto.getRandomValues(a);
  els.seed.value = String(BigInt.asIntN(64, (BigInt(a[0]) << 32n) | BigInt(a[1])));
  generate(els.seed.value);
});

// Pointing and picking on the globe: hover reads out, a click (not a drag) pins.
let frame = 0;
let down = null;
els.stage.addEventListener('pointermove', (e) => {
  if (!world) return;
  cancelAnimationFrame(frame);
  frame = requestAnimationFrame(() => {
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
  const p = UI.flatPos(els.flat, e);
  hover = { kind: 'surface', shell: 0, ...p };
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
  const p = UI.flatPos(els.flat, e);
  pin(p.x, p.z);
});
new ResizeObserver(drawFlat).observe(els.flat);

UI.renderLegend(els.legend);
generate(els.seed.value);
