// The viewer's page: loads a boss's game assets, lists its clips, and plays any of them the way the game runs it.
import { Geo, bounds } from './geo.js';
import { layer, loadClips, poseAt } from './clips.js';
import { Renderer, grid, player, ring } from './gl.js';
import { Effects } from './effects.js';
import { Cracks } from './cracks.js';
import { EXTRA } from './models.js';

const params = new URLSearchParams(location.search);
const ASSETS = params.get('assets') || '/mods/exile-frontier/src/main/resources/assets/exile_frontier';
const DRAFTS = params.get('drafts') || '/tools/textures/boss_drafts';
const TICK = 0.05;
const DEG = 180 / Math.PI;

/**
 * What a model's GeoModel and entity add to its clips in game. transition: the action controller's ticks
 * (SlagRegentEntity.registerControllers; 0, so a clip starts on its cue); hitboxes: the part hitboxes' bones
 * (SlagRegentEntity.PARTS), for rings that follow a bone; zones: BossWear's breakable bones (SlagRegentGeoModel.ZONES);
 * flues: the crown's lit mouths and dampers driven by the draught (SlagRegentGeoModel, SlagRegentEntity.tick);
 * ambient: loops on controllers of their own that always run over the rest (the ladle's bubbling slag, the plates'
 * breath); cracks: every zone that cracks on its own, as bosses.py CRACKS lists them (BossParts' zones); seams: bones
 * whose glow follows their swell in a clip, from scale rest (coolest) to full, cooling less with strain
 * (SlagRegentGeoModel.glow); quicken: ambient loops that run at 1 + strain (the breathe controller's speed). Strain is
 * SlagRegentEntity.strain, from the crack panel's boss health: 0 at full health, 1 at half. heat: a boss whose glow
 * follows its heat meter (FoundryKeeperGeoModel.glow, the State panel's Heat slider): iron bones' glow (and their heat
 * sheet's, HeatSheet) is none below `from` of white heat, full at white heat, eased; molten bones burn from `cold` to
 * full; a bone with no glow of its own keeps its parent's, and each glow multiplies its parent's, as the game hands
 * glow down; `seam` shows only in phase 3.
 */
const MODELS = {
  slag_regent: { transition: 0, zones: ['plate_chest', 'plate_back', 'plate_left', 'plate_right', 'maul', 'ladle'],
    hitboxes: ['head', 'plate_chest', 'plate_back', 'plate_left', 'plate_right', 'maul', 'ladle'],
    flues: ['flue_1', 'flue_2', 'flue_3', 'flue_4', 'flue_centre'], shutClips: { gutter: 100 }, deathClip: 'death',
    ambient: ['slag', 'breathe'], quicken: ['breathe'],
    seams: { bones: ['plate_chest_heat', 'plate_back_heat', 'plate_left_heat', 'plate_right_heat'],
      rest: 0.94, full: 1.06 },
    cracks: ['head', 'core', 'plate_chest', 'plate_back', 'plate_left', 'plate_right', 'maul', 'ladle'] },
};
const PLAIN = { transition: 0, zones: [], hitboxes: [], flues: [], shutClips: {}, deathClip: 'death', ambient: [],
  cracks: [], quicken: [], seams: null, reveal: {}, heat: null };
const range = (prefix, n) => Array.from({ length: n }, (_, i) => `${prefix}${i}`);
MODELS.gale_orrery = { ...PLAIN, cracks: ['glass', 'bob', 'vane', ...range('segment_', 8), 'planet_a', 'planet_b',
  ...range('gimbal_', 8), ...range('orbit_a_', 4), ...range('orbit_b_', 4)] };
MODELS.tolling_ring = { ...PLAIN, cracks: [...range('bell_', 8), ...range('hoop_', 8), ...range('spoke_', 4)] };
MODELS.foundry_keeper = { ...PLAIN, zones: ['cradle', 'left_tongs'], hitboxes: ['mask', 'crucible', 'left_tongs'],
  cracks: ['head', 'cradle', 'left_tongs'],
  heat: { iron: ['hips', 'shell', 'left_leg', 'right_leg', 'left_arm', 'right_arm'],
    molten: ['crucible', 'eyes', 'right_pilot'], cold: 0.45, from: 0.3, seam: 'crucible_seam' } };
MODELS.splinter_matriarch = { ...PLAIN, zones: ['spire_a', 'spire_b1', 'spire_b2', 'spire_c1', 'spire_c2'],
  hitboxes: ['head', 'thorax', 'abdomen', 'core'], deathClip: 'death',
  cracks: ['core', 'spire_a', 'spire_b1', 'spire_b2', 'spire_c1', 'spire_c2'] };
MODELS.mossback_engine = { ...PLAIN, cracks: ['heart'], ambient: ['whirr'] };
// under: ambient loops whose controllers the entity registers before the action's (the Ooze Regent's gel), so a
// clip's keys win over theirs, as a later GeckoLib controller's do; the rest run over everything.
MODELS.ooze_regent = { ...PLAIN, cracks: ['nucleus'], ambient: ['gel'], under: ['gel'] };
// The Act 9 trio (#2079). reveal: bones the GeoModel hides (bosses.py HIDDEN), shown only while a listed clip plays.
const PLATES = Array.from({ length: 14 }, (_, i) => `plate_${String(i).padStart(2, '0')}`);
MODELS.sapper_leviathan = { ...PLAIN, cracks: [...PLATES, 'teeth_top', 'teeth_l', 'teeth_r', 'goad_seat'] };
const HEADS = ['bucket', 'torch', 'hook', 'ball'];
MODELS.crane_foreman = { ...PLAIN,
  cracks: [...HEADS.map((h) => `head_${h}`), ...HEADS.map((h) => `hose_${h}`), 'furnace', 'head_foreman'] };
// The Harrier's wings beat on a controller of their own, under the action clips, which key the wings themselves.
MODELS.iron_harrier = { ...PLAIN, ambient: ['beat'], under: ['beat'],
  cracks: [...['fl', 'fr', 'bl', 'br'].flatMap((w) => range(`sail_${w}_`, 4)), 'eye'],
  reveal: { afterburner: ['burn'], grapnel: ['grapnel', 'grapnel_drag', 'grapnel_reel'] } };
// The Selenarch (#2425): eight anorthosite plates and the two horns break on their own (SelenarchRig.PARTS).
MODELS.selenarch = { ...PLAIN, zones: [...Array.from({ length: 8 }, (_, i) => `plate_${i + 1}`), 'horn_l', 'horn_r'],
  hitboxes: [...Array.from({ length: 8 }, (_, i) => `plate_${i + 1}`), 'head', 'jaw', 'horn_l', 'horn_r', 'body'],
  cracks: [...Array.from({ length: 8 }, (_, i) => `plate_${i + 1}`), 'horn_l', 'horn_r'] };
// models.js: entries for bosses that landed without one here; an entry above wins.
for (const [name, cfg] of Object.entries(EXTRA)) MODELS[name] ??= { ...PLAIN, ...cfg };
const LIGHT = { day: 1.0, dusk: 0.82, night: 0.45 };
const VIEWS = { '¾': [-35, 18], Front: [0, 10], Right: [90, 10], Back: [180, 10], Left: [-90, 10], Top: [-20, 70] };

const $ = (id) => /** @type {HTMLElement} */ (document.getElementById(id));
const canvas = /** @type {HTMLCanvasElement} */ ($('view'));
const renderer = new Renderer(canvas);
const cracks = new Cracks($('cracks'));

const state = {
  model: params.get('model') || 'slag_regent', cfg: PLAIN, geo: /** @type {Geo|null} */ (null),
  clips: new Map(), marks: new Map(), bpm: new Map(), clip: params.get('clip') || '',
  t: 0, clocks: new Map(), playing: true, speed: 1, repeat: true, gameTiming: true, base: 'idle', drawing: true,
  fx: /** @type {Effects|null} */ (null), showFx: true,
  broken: new Set(), heat: 0, phase3: false, light: 'dusk', showPlayer: true, playerAt: [-60, 40], cam: { yaw: -35, pitch: 18, dist: 300, target: [0, 60, 0] },
};

async function json(url) {
  const r = await fetch(url, { cache: 'no-store' });
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  return r.json();
}

async function bitmap(url) {
  const r = await fetch(url, { cache: 'no-store' });
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  return createImageBitmap(await r.blob(), { premultiplyAlpha: 'none', colorSpaceConversion: 'none' });
}

async function models() {
  try {
    const r = await fetch(`${ASSETS}/geo/entity/`, { cache: 'no-store' });
    const names = [...(await r.text()).matchAll(/href="([^"/]+)\.geo\.json"/g)].map((m) => m[1]);
    return names.length ? names : [state.model];
  } catch {
    return [state.model];
  }
}

/** Loads a model's game assets, and from its choreography (if any) the server's timings for each clip. */
async function load(model) {
  $('status').textContent = `Loading ${model}…`;
  const geo = new Geo(await json(`${ASSETS}/geo/entity/${model}.geo.json`));
  const anim = await json(`${ASSETS}/animations/entity/${model}.animation.json`);
  const clips = loadClips(anim);
  // ?tex= names the skin when it isn't the model's own name (a remodel's variants: remodel/rat_brown)
  const skin = (model === params.get('model') && params.get('tex')) || model;
  const base = await bitmap(`${ASSETS}/textures/entity/${skin}.png`);
  const glow = await bitmap(`${ASSETS}/textures/entity/${skin}_glowmask.png`).catch(() => null);
  const crackMap = await bitmap(`${ASSETS}/textures/entity/${model}_cracks.png`).catch(() => null);
  const heatSheet = await bitmap(`${ASSETS}/textures/entity/${model}_heat.png`).catch(() => null);
  const choreo = await json(`${DRAFTS}/${model}.choreo.json`).catch(() => null);
  renderer.setTextures(base, glow, crackMap, heatSheet);
  Object.assign(state, { model, geo, clips, cfg: MODELS[model] || PLAIN, marks: new Map(), bpm: new Map() });
  cracks.reset(state.cfg.cracks, !!crackMap);
  for (const [name, c] of Object.entries(choreo?.clips || {})) {
    const beat = c.bpm ? 60 / c.bpm : 1;
    if (c.bpm) state.bpm.set(name, c.bpm);
    // marks are a list; a clip whose choreography keys something else there (the Keeper's kneel_strike ring) has none
    state.marks.set(name, (Array.isArray(c.marks) ? c.marks : []).map((m) => ({ ...m, t: m.t * beat })));
  }
  const authored = await json(`${DRAFTS}/${model}.effects.json`).catch(() => null);
  state.fx = new Effects(geo, anim, authored, model, (name, t) => poseAt(clips.get(name), t), state.bpm);
  if (!clips.has(state.clip)) state.clip = [...clips.keys()][0] || '';
  if (!clips.has(state.base)) state.base = clips.has('idle') ? 'idle' : '';
  state.broken = new Set([...state.broken].filter((z) => state.cfg.zones.includes(z)));
  const b = bounds(geo.mesh({}, new Set()));
  const size = Math.max(b.hi[1] - b.lo[1], b.hi[0] - b.lo[0], b.hi[2] - b.lo[2]);
  state.cam.target = [0, (b.lo[1] + b.hi[1]) / 2, 0];
  state.cam.dist = size * 3.4;
  state.playerAt = [b.lo[0] - 20, b.hi[2] + 20]; // beside it and behind, out of the main views' line
  buildPanels();
  select(state.clip);
  $('status').textContent = `${model}: ${geo.bones.length} bones, ${geo.faceCount / 6} cubes, ${clips.size} clips`;
}

const current = () => state.clips.get(state.clip);
const isLoop = (c) => c?.loop === true;
const blendTime = () => (state.gameTiming ? state.cfg.transition * TICK : 0);
/** Where the clip's own clock starts on the timeline: after the blend, for a move. */
const clipStart = () => (isLoop(current()) ? 0 : blendTime());

/** Seconds the timeline runs: a loop once round; a move from its cue through its blend, its clip and a little after. */
function total() {
  const c = current();
  if (!c) return 1;
  if (isLoop(c)) return c.length;
  return blendTime() + c.length + (c.loop === 'hold' ? 1.0 : 0.6);
}

function endMark() {
  return (state.marks.get(state.clip) || []).find((m) => m.end);
}

/** The pose at t seconds after the cue, as the game's two controllers and GeoModel make it. */
function frame(t) {
  const c = current();
  let pose = {};
  const below = state.cfg.under || [];
  // each ambient loop on its own controller and clock
  const ambient = (p, over) => state.cfg.ambient.filter((name) => below.includes(name) !== over).reduce((q, name) => {
    const a = state.clips.get(name);
    return a && name !== state.clip ? layer(q, poseAt(a, state.clocks.get(name) || 0), 1) : q;
  }, p);
  if (c && isLoop(c)) {
    pose = ambient(poseAt(c, t), false);
  } else if (c) {
    const base = state.clips.get(state.base);
    const under = ambient(base ? poseAt(base, t) : {}, false);
    const blend = blendTime();
    const ta = t - blend;
    if (ta < 0) pose = layer(under, poseAt(c, 0), blend > 0 ? t / blend : 1);
    else if (ta <= c.length || c.loop === 'hold') pose = layer(under, poseAt(c, ta), 1);
    else pose = under;
  } else {
    pose = ambient(pose, false);
  }
  pose = ambient(pose, true);
  const hidden = new Set();
  // BossWear: a destroyed zone's bone hides, and its _crack1, _crack2 and _stump bones show from wear 1, 2 and 3
  for (const zone of new Set([...state.cfg.zones, ...state.cfg.cracks])) {
    const wear = state.broken.has(zone) ? 3 : cracks.wear(zone);
    if (wear >= 3) hidden.add(zone);
    if (wear < 1 || wear >= 3) hidden.add(`${zone}_crack1`);
    if (wear < 2 || wear >= 3) hidden.add(`${zone}_crack2`);
    if (wear < 3) hidden.add(`${zone}_stump`);
  }
  for (const [bone, clips] of Object.entries(state.cfg.reveal || {})) if (!clips.includes(state.clip)) hidden.add(bone);
  if (state.cfg.heat && !state.phase3) hidden.add(state.cfg.heat.seam); // the crucible's crack: Dissonant phase only
  state.cfg.flues.forEach((flue) => {
    const open = flap(t);
    if (open < 0.35) hidden.add(`${flue}_lit`);
    if (open > 0.95) hidden.add(`${flue}_shut`);
    pose[`${flue}_shut`] = { ...pose[`${flue}_shut`], rotation: [open * 1.6 * DEG, 0, 0] }; // setRotX(rest - open * 1.6)
  });
  return { pose, hidden };
}

/** How far the crown's dampers stand open t seconds after the cue (SlagRegentEntity.tick): fast open, slow shut. */
function flap(t) {
  const shutFor = state.cfg.shutClips[state.clip] || 0;
  const dying = state.clip === state.cfg.deathClip;
  let open = state.drawing ? 1 : 0, before = open;
  const ticks = t / TICK;
  for (let i = 1; i <= Math.floor(ticks) + 1; i++) {
    const want = state.drawing && !dying && !(i < shutFor);
    before = open;
    open = want ? Math.min(1, open + 0.25) : Math.max(0, open - 0.1);
  }
  return before + (open - before) * (ticks - Math.floor(ticks));
}

/**
 * Moves the timeline to t. The ambient loops' clocks (state.clocks) move by as much, so they scrub with it, but they
 * run on when the clip repeats or another is picked: in game they are controllers of their own.
 */
function seek(t) {
  tickClocks(t - state.t);
  state.t = t;
}

/** How near the Regent's shed, from the crack panel's boss health (SlagRegentEntity.strain). */
const strain = () => Math.min(1, Math.max(0, 2 * (1 - cracks.health)));

/** Runs the ambient loops' clocks on by dt seconds, a quickened loop at 1 + strain. */
function tickClocks(dt) {
  for (const name of state.cfg.ambient) {
    const rate = state.cfg.quicken.includes(name) ? 1 + strain() : 1;
    state.clocks.set(name, (state.clocks.get(name) || 0) + dt * rate);
  }
}

/** A bone's glow strength in this pose: a seam's follows its swell (SlagRegentGeoModel.glow), the rest glow fully. */
function glowOf(pose) {
  if (state.cfg.heat) return heatGlow(state.cfg.heat);
  const seams = state.cfg.seams;
  if (!seams) return null;
  const cool = 0.25 + 0.5 * strain();
  return (bone) => {
    if (!seams.bones.includes(bone)) return 1;
    const scale = pose[bone]?.scale?.[0] ?? 1;
    const swell = Math.min(1, Math.max(0, (scale - seams.rest) / (seams.full - seams.rest)));
    return cool + (1 - cool) * swell;
  };
}

/** Each bone's glow at the State panel's heat (FoundryKeeperGeoModel.glow, handed down as BossGeoRenderer does). */
function heatGlow(h) {
  const skin = Math.min(1, Math.max(0, (state.heat - h.from) / (1 - h.from)));
  const own = (bone) => (h.iron.includes(bone) ? skin * skin * (3 - 2 * skin)
    : h.molten.includes(bone) ? h.cold + (1 - h.cold) * state.heat : -1);
  return (bone) => {
    let lit = 1;
    for (let b = bone; b; b = state.geo?.byName.get(b)?.parent || null) {
      const g = own(b);
      if (g >= 0) lit *= g;
    }
    return lit;
  };
}

function select(name) {
  state.clip = name;
  state.t = 0;
  state.playing = true;
  const query = new URLSearchParams(location.search); // keeps ?assets= and ?tex= (the gallery's links)
  if (query.get('model') !== state.model) query.delete('tex');
  query.set('model', state.model);
  query.set('clip', name);
  query.delete('t');
  history.replaceState(null, '', `?${query}`);
  for (const row of document.querySelectorAll('#clips tbody tr')) row.classList.toggle('on', row.dataset.clip === name);
  const marks = state.marks.get(name) || [];
  $('marks').innerHTML = marks.length
    ? marks.map((m, i) => `<tr data-i="${i}"><td>${m.t.toFixed(2)} s</td><td>${Math.round(m.t / TICK)}</td><td>${m.label ?? m.note ?? ''}</td></tr>`).join('')
    : '<tr><td colspan="3" class="dim">No server timings recorded for this clip.</td></tr>';
  document.querySelectorAll('#marks tr[data-i]').forEach((row) => row.addEventListener('click', () => {
    seek(marks[Number(/** @type {HTMLElement} */ (row).dataset.i)].t);
    state.playing = false;
  }));
  state.fx?.table($('effects'), name, (t) => { seek(t + clipStart()); state.playing = false; });
}

function buildPanels() {
  const kinds = { true: 'loop', false: 'once', hold: 'hold' };
  $('clips').querySelector('tbody').innerHTML = [...state.clips.values()].map((c) => {
    const n = (state.marks.get(c.name) || []).length;
    const bpm = state.bpm.get(c.name);
    return `<tr data-clip="${c.name}"><td>${c.name}</td><td>${c.length.toFixed(2)} s</td><td>${kinds[String(c.loop)]}</td>`
      + `<td>${n || ''}${bpm ? ` · ${bpm} bpm` : ''}</td></tr>`;
  }).join('');
  document.querySelectorAll('#clips tbody tr').forEach((row) => row.addEventListener('click', () => select(/** @type {HTMLElement} */ (row).dataset.clip)));
  const loops = [...state.clips.values()].filter(isLoop).map((c) => c.name);
  $('base').innerHTML = ['', ...loops].map((n) => `<option value="${n}" ${n === state.base ? 'selected' : ''}>${n || 'none'}</option>`).join('');
  $('zones').innerHTML = state.cfg.zones.map((z) => `<label><input type="checkbox" value="${z}" ${state.broken.has(z) ? 'checked' : ''}> ${z}</label>`).join('')
    || '<span class="dim">none</span>';
  $('zones').querySelectorAll('input').forEach((box) => box.addEventListener('change', () => {
    const input = /** @type {HTMLInputElement} */ (box);
    if (input.checked) state.broken.add(input.value); else state.broken.delete(input.value);
  }));
  $('flueRow').hidden = !state.cfg.flues.length;
  $('heatRow').hidden = !state.cfg.heat;
  $('timingRow').hidden = !state.cfg.transition;
}

function drawTimeline() {
  const tl = /** @type {HTMLCanvasElement} */ ($('timeline'));
  const dpr = window.devicePixelRatio || 1;
  tl.width = tl.clientWidth * dpr;
  tl.height = tl.clientHeight * dpr;
  const g = tl.getContext('2d');
  g.scale(dpr, dpr);
  const w = tl.clientWidth, h = tl.clientHeight, T = total(), x = (t) => (t / T) * w;
  g.fillStyle = '#1b1a21';
  g.fillRect(0, 0, w, h);
  const c = current();
  if (c && !isLoop(c)) {
    g.fillStyle = '#3b3550';
    g.fillRect(x(blendTime()), 18, x(c.length), h - 30);
    g.fillStyle = '#6b5a8a';
    g.fillRect(0, 18, x(blendTime()), h - 30);
  } else {
    g.fillStyle = '#3b3550';
    g.fillRect(0, 18, w, h - 30);
  }
  g.fillStyle = '#5d5870';
  for (let t = 0; t <= T + 1e-6; t += TICK) g.fillRect(x(t), h - 10, 1, Math.round(t / TICK) % 20 === 0 ? 10 : 4);
  const bpm = state.bpm.get(state.clip);
  if (bpm) {
    g.fillStyle = '#9b93b5';
    for (let b = 0; b * 60 / bpm <= T; b++) g.fillRect(x(b * 60 / bpm), 18, 1, 6);
  }
  g.font = '11px ui-sans-serif, system-ui';
  (state.marks.get(state.clip) || []).forEach((m, i) => {
    g.fillStyle = '#ff8a4c';
    g.fillRect(x(m.t) - 1, 4, 2, h - 14);
    g.fillText(String(i + 1), Math.min(w - 8, x(m.t) + 3), 13);
  });
  state.fx?.ticks(g, state.clip, x, clipStart(), h);
  g.fillStyle = '#ffffff';
  g.fillRect(x(state.t) - 1, 0, 2, h);
  const ta = state.t - (c && !isLoop(c) ? blendTime() : 0);
  const clipTime = c && ta >= 0 && ta <= c.length ? `clip ${ta.toFixed(2)} / ${c.length.toFixed(2)} s` : ta < 0 ? 'blending in' : 'clip over';
  $('time').textContent = `${state.t.toFixed(2)} s · tick ${Math.floor(state.t / TICK + 1e-6)} · ${clipTime}`;
}

/**
 * Where a mark's ring stands: [forward, radius] is that many blocks before the model; {bone, radius} is round that
 * bone's hitbox middle on the mark's frame, posed by the clip alone, as BossParts.boneAt aims the server's blow.
 */
function ringAt(m) {
  if (Array.isArray(m.ring)) return [0, -m.ring[0] * 16];
  const c = current();
  if (!c || !state.geo) return null;
  const apart = new Set(state.cfg.hitboxes.filter((b) => b !== m.ring.bone));
  const p = state.geo.marker(poseAt(c, Math.max(0, m.t - blendTime())), m.ring.bone, apart);
  return p && [p[0], p[2]];
}

function scene(removed, hidden) {
  const lines = grid(8);
  for (const m of state.marks.get(state.clip) || []) {
    const at = m.ring && ringAt(m);
    if (!at) continue;
    const near = Math.max(0, 1 - Math.abs(state.t - m.t) / 0.3);
    lines.push(...ring(at, Array.isArray(m.ring) ? m.ring[1] : m.ring.radius, 0.25 + 0.75 * near));
  }
  const fx = state.showFx && state.fx && state.geo
    ? state.fx.particles(state.clip, state.t - clipStart(), state.geo.shown(hidden), state.cam) : [];
  return { sky: LIGHT[state.light], lines, tris: state.showPlayer ? player(...state.playerAt) : [], fx, removed };
}

let last = performance.now();
function loop(now) {
  const dt = Math.min(0.1, (now - last) / 1000);
  last = now;
  if (state.playing && state.geo) {
    state.t += dt * state.speed;
    tickClocks(dt * state.speed);
    if (state.t > total()) {
      if (state.repeat) state.t = 0;
      else { state.t = total(); state.playing = false; }
    }
  }
  $('play').textContent = state.playing ? '❚❚' : '▶';
  if (state.geo) {
    const end = endMark();
    const removed = !!end && state.t >= end.t;
    const { pose, hidden } = frame(state.t);
    cracks.tick(dt);
    const mesh = removed ? null : state.geo.mesh(pose, hidden, cracks.damageOf(state.geo), glowOf(pose));
    renderer.draw(mesh, state.cam, scene(removed, hidden));
    $('removed').hidden = !removed;
    drawTimeline();
  }
  requestAnimationFrame(loop);
}

function step(ticks) {
  state.playing = false;
  seek(Math.min(total(), Math.max(0, Math.round(state.t / TICK + ticks) * TICK)));
}

function wire() {
  $('play').addEventListener('click', () => { state.playing = !state.playing; });
  $('back').addEventListener('click', () => step(-1));
  $('fwd').addEventListener('click', () => step(1));
  $('speed').addEventListener('change', (e) => { state.speed = Number(/** @type {HTMLSelectElement} */ (e.target).value); });
  $('repeat').addEventListener('change', (e) => { state.repeat = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('gameTiming').addEventListener('change', (e) => { state.gameTiming = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('base').addEventListener('change', (e) => { state.base = /** @type {HTMLSelectElement} */ (e.target).value; });
  $('drawing').addEventListener('change', (e) => { state.drawing = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('heat').addEventListener('input', (e) => {
    state.heat = Number(/** @type {HTMLInputElement} */ (e.target).value) / 100;
    $('heatValue').textContent = `${Math.round(state.heat * 100)}`;
  });
  $('phase3').addEventListener('change', (e) => { state.phase3 = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('light').addEventListener('change', (e) => { state.light = /** @type {HTMLSelectElement} */ (e.target).value; });
  $('showPlayer').addEventListener('change', (e) => { state.showPlayer = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('showFx').addEventListener('change', (e) => { state.showFx = /** @type {HTMLInputElement} */ (e.target).checked; });
  $('reload').addEventListener('click', () => load(state.model).catch(fail));
  $('model').addEventListener('change', (e) => load(/** @type {HTMLSelectElement} */ (e.target).value).catch(fail));
  $('views').innerHTML = Object.keys(VIEWS).map((v) => `<button data-view="${v}">${v}</button>`).join('');
  $('views').querySelectorAll('button').forEach((b) => b.addEventListener('click', () => {
    [state.cam.yaw, state.cam.pitch] = VIEWS[/** @type {HTMLElement} */ (b).dataset.view];
  }));
  const tl = $('timeline');
  const scrub = (e) => {
    const r = tl.getBoundingClientRect();
    seek(Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)) * total());
    state.playing = false;
  };
  tl.addEventListener('pointerdown', (e) => { tl.setPointerCapture(e.pointerId); scrub(e); });
  tl.addEventListener('pointermove', (e) => { if (e.buttons) scrub(e); });
  canvas.addEventListener('pointerdown', (e) => canvas.setPointerCapture(e.pointerId));
  canvas.addEventListener('pointermove', (e) => {
    if (!e.buttons) return;
    state.cam.yaw += e.movementX * 0.4;
    state.cam.pitch = Math.max(-80, Math.min(85, state.cam.pitch + e.movementY * 0.4));
  });
  canvas.addEventListener('wheel', (e) => { e.preventDefault(); state.cam.dist *= Math.exp(e.deltaY * 0.001); }, { passive: false });
  window.addEventListener('keydown', (e) => {
    if (e.target instanceof HTMLSelectElement) return;
    const names = [...state.clips.keys()];
    const i = names.indexOf(state.clip);
    if (e.key === ' ') { state.playing = !state.playing; e.preventDefault(); }
    else if (e.key === 'ArrowLeft') step(-1);
    else if (e.key === 'ArrowRight') step(1);
    else if (e.key === 'ArrowUp' && i > 0) select(names[i - 1]);
    else if (e.key === 'ArrowDown' && i < names.length - 1) select(names[i + 1]);
    else if (e.key === 'Home') seek(0);
    else if (e.key === 'r') load(state.model).catch(fail);
    else return;
    e.preventDefault();
  });
}

function fail(err) {
  $('status').textContent = String(err);
  console.error(err);
}

async function start() {
  wire();
  const names = await models();
  if (!names.includes(state.model)) state.model = names[0];
  $('model').innerHTML = names.map((n) => `<option ${n === state.model ? 'selected' : ''}>${n}</option>`).join('');
  await load(state.model);
  if (params.has('t')) { seek(Number(params.get('t')) || 0); state.playing = false; } // a link to one frame
  if (params.get('view') in VIEWS) [state.cam.yaw, state.cam.pitch] = VIEWS[params.get('view')];
  requestAnimationFrame(loop);
}

start().catch(fail);
