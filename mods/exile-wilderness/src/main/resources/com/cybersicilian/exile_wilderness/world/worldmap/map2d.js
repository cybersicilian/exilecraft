// map2d.js: the canvas map, the ledger and the readout, and the namespace (window.WM) the other modules hook into.
// Hooks (WM.on): load (async, after the grids), paint, overlay (world units), labels:under / labels (screen),
// click / move (2D pointer), readout (extra lines), select.
(() => {
"use strict";
const WM = window.WM = { hooks: {}, view: "map" };
WM.on = (ev, fn) => { (WM.hooks[ev] ||= []).push(fn); };
WM.emit = (ev, ...a) => (WM.hooks[ev] || []).map((fn) => fn(...a));
const $ = WM.$ = (s) => document.querySelector(s);
const fmt = WM.fmt = new Intl.NumberFormat("en-US"), fmt1 = WM.fmt1 = new Intl.NumberFormat("en-US", { maximumFractionDigits: 1 });
const signed = WM.signed = (v) => (v < 0 ? "−" : "") + fmt.format(Math.abs(Math.round(v)));
const cap = WM.cap = (s) => s.charAt(0).toUpperCase() + s.slice(1);
const css = WM.css = (name) => getComputedStyle(document.documentElement).getPropertyValue(name).trim();
const store = WM.store = { get(k, d) { try { const v = localStorage.getItem("worldmap." + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem("worldmap." + k, JSON.stringify(v)); } catch { /* per-viewer only */ } } };
const LAYERS = { relief: true, borders: true, names: true, rings: true, peaks: true, graticule: true, settlements: true, landmarks: true, structures: true, duchies: true, kingdoms: true, lands: true, waters: true };
const S = WM.S = { s: 1, cx: 0, cy: 0, layers: { ...LAYERS, ...store.get("layers", {}) },
  mode: store.get("mode", "natural"), tab: store.get("tab", "regions"), pick: null, sort: {}, q: "", flight: 0 };
let M = null;
Object.defineProperty(WM, "M", { get: () => M });
const canvas = WM.canvas = $("#map"), ctx = canvas.getContext("2d"), off = document.createElement("canvas");
const reduced = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

const inflate = WM.inflate = async (b64) => {
  const bin = atob(b64), u = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) u[i] = bin.charCodeAt(i);
  const stream = new Blob([u]).stream().pipeThrough(new DecompressionStream("gzip"));
  return new Uint8Array(await new Response(stream).arrayBuffer());
};

async function load(d) {
  if (typeof DecompressionStream === "undefined") throw new Error("This browser can't unpack the map. Open it in a current Chrome, Safari or Firefox.");
  const g = d.grids, [b, h, r, k] = await Promise.all([g.biome, g.height, g.region, g.ring].map(inflate));
  M = { d, N: d.size, step: d.step, origin: d.origin, VOID: d.void, sea: d.seaLevel, biome: new Uint16Array(b.buffer),
    height: new Int16Array(h.buffer), region: new Uint16Array(r.buffer), ring: k };
  analyse(); colours();
  await Promise.all(WM.emit("load", M));
  $("#l-graticule").hidden = !WM.pole();
  edges(); paint(); M.ready = true; fit(false); ledger(); facts();
}

// ---------------------------------------------------------------- what the grid holds
function analyse() {
  const { N, biome, region, ring, VOID, d } = M;
  M.bio = d.biomes.map((b, i) => ({ ...b, i, n: 0, rings: 0 }));
  M.reg = d.regions.map((r, i) => ({ ...r, i, n: 0, box: [1e9, 1e9, -1e9, -1e9] }));
  M.rin = d.rings.map((r, i) => ({ ...r, i, n: 0, regions: new Set(), biomes: new Set() }));
  M.land = 0;
  for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) {
    const k = j * N + i, b = biome[k];
    if (b === VOID) continue;
    M.land++;
    const B = M.bio[b], q = ring[k], R = region[k] !== VOID ? M.reg[region[k]] : null;
    B.n++;
    if (q !== 255) { B.rings |= 1 << q; const g = M.rin[q]; if (g) { g.n++; g.biomes.add(b); if (R) g.regions.add(R.i); } }
    if (R) { R.n++; const x = R.box; if (i < x[0]) x[0] = i; if (j < x[1]) x[1] = j; if (i > x[2]) x[2] = i; if (j > x[3]) x[3] = j; }
  }
}
const km2 = WM.km2 = (n) => n * M.step * M.step / 1e6;
const ringSpan = (mask) => {
  const ks = M.rin.filter((r) => mask & (1 << r.i)).map((r) => r.i);
  if (!ks.length) return "—";
  const contiguous = ks.every((k, j) => j === 0 || k === ks[j - 1] + 1);
  return contiguous && ks.length > 1 ? cap(M.rin[ks[0]].name) + "–" + cap(M.rin[ks.at(-1)].name) : ks.map((k) => cap(M.rin[k].name)).join(", ");
};

// ---------------------------------------------------------------- colour: the biome's own climate, or one hue each
const hex = WM.hex = (c) => [(c >> 16) & 255, (c >> 8) & 255, c & 255];
const mix = WM.mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const scale = WM.scale = (a, f) => [a[0] * f, a[1] * f, a[2] * f];
const probe = document.createElement("canvas").getContext("2d");
WM.rgbOf = (str) => { // any CSS colour (a token's value) as [r, g, b]
  probe.fillStyle = "#000"; probe.fillStyle = str; const s = probe.fillStyle;
  if (s[0] === "#") return hex(parseInt(s.slice(1), 16));
  const m = s.match(/[\d.]+/g) || [0, 0, 0]; return [+m[0], +m[1], +m[2]];
};
WM.tok = (name) => WM.rgbOf(css(name));
function grass(b) { // vanilla's grass colour map, read as the triangle it is (lush, dry and cold corners)
  if (b.grass != null) return hex(b.grass);
  const t = Math.min(1, Math.max(0, b.temperature)), d = Math.min(1, Math.max(0, b.downfall)) * t;
  const x = 1 - t, y = 1 - d;
  let c = mix(mix([71, 205, 51], [191, 183, 85], y), [128, 180, 151], x);
  if (b.modifier === "swamp") c = [106, 112, 57];
  if (b.modifier === "dark_forest") c = scale(mix(c, [40, 52, 10], .5), 1);
  return c;
}
function natural(b) {
  const g = grass(b), water = hex(b.water);
  switch (b.ground) {
    case "ocean": return mix(water, b.deep ? [16, 36, 70] : [30, 64, 104], .55);
    case "river": return mix(water, [58, 111, 168], .45);
    case "shore": return mix(g, [222, 208, 156], .7);
    case "marsh": return mix(g, [79, 93, 58], .25);
    case "dry": return mix(g, [219, 196, 140], .55);
    case "snow": return mix(g, [238, 243, 246], .78);
    case "peak": return b.temperature < .2 ? mix(g, [228, 234, 238], .7) : mix(g, [141, 143, 138], .6);
    case "wood": return scale(b.foliage != null ? hex(b.foliage) : g, .74);
    default: return g;
  }
}
function hash(s) { let h = 2166136261; for (const ch of s) { h ^= ch.charCodeAt(0); h = Math.imul(h, 16777619); } return h >>> 0; }
function hsl(h, s, l) { const f = (n) => { const k = (n + h * 12) % 12, a = s * Math.min(l, 1 - l); return 255 * (l - a * Math.max(-1, Math.min(k - 3, 9 - k, 1))); }; return [f(0), f(8), f(4)]; }
function colours() {
  for (const b of M.bio) {
    const h = hash(b.id), jitter = 0.94 + 0.12 * ((h & 255) / 255);
    b.nat = scale(natural(b), jitter).map((v) => Math.max(0, Math.min(255, v)));
    const water = b.ground === "ocean" || b.ground === "river";
    b.dis = water ? hsl(0.55 + 0.08 * ((h >>> 8 & 255) / 255), .55, b.ground === "river" ? .62 : .38 + .12 * ((h >>> 16 & 255) / 255))
      : hsl(((h >>> 8) % 997) / 997, .5 + .25 * ((h & 255) / 255), .45 + .15 * ((h >>> 16 & 255) / 255));
  }
}
const rgb = WM.rgb = (c) => `rgb(${c.map((v) => Math.round(v)).join(",")})`;
WM.isWater = (B) => B.ground === "ocean" || B.ground === "river";

// ---------------------------------------------------------------- the raster: colour, relief, the selection lit
// Any grid of the shared biomes paints the same way (the globe's lower layers too). SOLID heights (a ceilinged map's
// column that is rock all the way down) paint as rock tinted by their biome.
const SOLID = WM.SOLID = -32768;
WM.raster = (G, o) => {
  const { N, biome, height, VOID, step, sea } = G, img = new ImageData(N, N), px = img.data, key = o.mode === "natural" ? "nat" : "dis";
  const z = 2.4 / step, pick = o.pick, rock = o.rock || [120, 116, 110];
  const at = (k, h) => { const v = height[k]; return v === SOLID ? h : v; };
  for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) {
    const k = j * N + i, b = biome[k], q = k * 4;
    if (b === VOID) { px[q + 3] = 0; continue; }
    const B = M.bio[b], water = B.ground === "ocean" || B.ground === "river";
    let c = B[key], h = height[k];
    if (h === SOLID) c = mix(scale(c, .6), rock, .72);
    else {
      if (o.mode === "natural") {
        if (B.ground === "ocean") c = mix(c, [10, 26, 46], Math.min(.6, Math.max(0, sea - h) / 70));
        else if (!water && h > 110) c = mix(c, [246, 244, 238], Math.min(.3, (h - 110) / 260));
      }
      if (o.relief) {
        const hl = at(k - (i > 0 ? 1 : 0), h), hr = at(k + (i < N - 1 ? 1 : 0), h);
        const hu = at(k - (j > 0 ? N : 0), h), hd = at(k + (j < N - 1 ? N : 0), h);
        const dx = (hr - hl) * z, dy = (hd - hu) * z, n = Math.hypot(dx, dy, 1);
        const shade = (-dx * .5 - dy * .5 + .7071) / n; // light from the north-west, 45 degrees up
        c = scale(c, 1 + (shade - .7071) * (water ? .35 : .9));
      }
    }
    if (pick && !pick(k)) c = mix(scale(c, .55), [96, 100, 104], .55);
    px[q] = c[0]; px[q + 1] = c[1]; px[q + 2] = c[2]; px[q + 3] = 255;
  }
  return img;
};
// What a selection can be: each kind says which cells it holds, its name, its ledger tab and the box to fly to.
WM.picks = {
  biome: { tab: "biomes", test: (k, i) => M.biome[k] === i, name: (i) => M.bio[i].name },
  region: { tab: "regions", test: (k, i) => M.region[k] === i, name: (i) => M.reg[i].title, box: (i) => M.reg[i].box.map((v, k) => v + (k > 1 ? 1 : 0)) },
  ring: { tab: "rings", test: (k, i) => M.ring[k] === i, name: (i) => cap(M.rin[i].name),
    box: (i) => { const r = M.rin[i].outer / M.step, c = toGrid(0); return [c - r, c - r, c + r, c + r]; } },
};
const picked = (k) => { const p = S.pick; return !p || WM.picks[p.type].test(k, p.i); };
function paint() {
  M.img = WM.raster(M, { mode: S.mode, relief: S.layers.relief, pick: S.pick ? picked : null });
  off.width = off.height = M.N;
  off.getContext("2d").putImageData(M.img, 0, 0);
  WM.emit("paint");
}
WM.paint = () => { if (M) { paint(); draw(); } };

// ---------------------------------------------------------------- borders as paths in grid units, runs merged
const outline = WM.outline = (at, skip) => {
  const { N } = M, p = new Path2D();
  for (let j = 0; j < N - 1; j++) for (let i = 0; i < N;) {
    if (!skip(at(j * N + i), at((j + 1) * N + i))) { i++; continue; }
    const i0 = i; while (i < N && skip(at(j * N + i), at((j + 1) * N + i))) i++;
    p.moveTo(i0, j + 1); p.lineTo(i, j + 1);
  }
  for (let i = 0; i < N - 1; i++) for (let j = 0; j < N;) {
    if (!skip(at(j * N + i), at(j * N + i + 1))) { j++; continue; }
    const j0 = j; while (j < N && skip(at(j * N + i), at(j * N + i + 1))) j++;
    p.moveTo(i + 1, j0); p.lineTo(i + 1, j);
  }
  return p;
};
function edges() {
  const V = M.VOID, R = M.region, G = M.ring;
  M.regionPath = outline((k) => R[k], (a, b) => a !== b && a !== V && b !== V);
  M.ringPath = outline((k) => G[k], (a, b) => a !== b && a !== 255 && b !== 255);
  M.pickPath = null;
}
function pickOutline() {
  if (!S.pick) return null;
  const { test } = WM.picks[S.pick.type], i = S.pick.i;
  return outline((k) => test(k, i), (a, b) => a !== b);
}

// ---------------------------------------------------------------- view: grid units, world blocks, screen pixels
const toGrid = WM.toGrid = (x) => (x - M.origin) / M.step + .5;
const toWorld = WM.toWorld = (g) => M.origin + (g - .5) * M.step;
const size = WM.size = () => ({ w: canvas.clientWidth, h: canvas.clientHeight });
const screen = WM.screen = (gx, gy) => { const { w, h } = size(); return [(gx - S.cx) * S.s + w / 2, (gy - S.cy) * S.s + h / 2]; };
const unscreen = WM.unscreen = (sx, sy) => { const { w, h } = size(); return [(sx - w / 2) / S.s + S.cx, (sy - h / 2) / S.s + S.cy]; };
const fit = WM.fit = (animate, box, ms) => {
  const { w, h } = size();
  if (!w || !h) { S.later = [box]; return Promise.resolve(); } // not laid out yet: fit on the first frame that has a size
  const b = box || [0, 0, M.N, M.N], bw = Math.max(8, b[2] - b[0]), bh = Math.max(8, b[3] - b[1]);
  return go((b[0] + b[2]) / 2, (b[1] + b[3]) / 2, Math.min(w / bw, h / bh) * .92, animate, ms);
};
WM.tween = (ms, fn) => new Promise((done) => { // eased 0..1 over ms; fn returns false to stop early
  if (!ms || reduced()) { fn(1); done(); return; }
  const t0 = performance.now();
  const tick = (t) => {
    const u = Math.min(1, (t - t0) / ms), e = u < .5 ? 2 * u * u : 1 - (-2 * u + 2) ** 2 / 2;
    if (fn(e) === false || u >= 1) done(); else requestAnimationFrame(tick);
  };
  requestAnimationFrame(tick);
});
const go = WM.go = (cx, cy, s, animate, ms = 380) => {
  const id = ++S.flight;
  if (!animate || reduced()) { Object.assign(S, { cx, cy, s }); draw(); return Promise.resolve(); }
  const from = { cx: S.cx, cy: S.cy, s: S.s };
  return WM.tween(ms, (e) => {
    if (S.flight !== id) return false;
    S.cx = from.cx + (cx - from.cx) * e; S.cy = from.cy + (cy - from.cy) * e; S.s = Math.exp(Math.log(from.s) + (Math.log(s) - Math.log(from.s)) * e);
    draw();
  });
};
const zoomAt = WM.zoomAt = (f, sx, sy) => {
  const [gx, gy] = unscreen(sx, sy), s = Math.min(64, Math.max(.05, S.s * f));
  const { w, h } = size(); S.s = s; S.cx = gx - (sx - w / 2) / s; S.cy = gy - (sy - h / 2) / s; draw();
};

let queued = false;
const draw = WM.draw = () => { if (!queued) { queued = true; requestAnimationFrame(() => { queued = false; render(); }); } };
function render() {
  if (!M || !M.ready) return; // the load hooks may still be running
  const dpr = devicePixelRatio || 1, { w, h } = size();
  if (!w || !h) return; // hidden (the globe is showing): keep the last frame
  if (S.later) { const [box] = S.later; S.later = null; fit(false, box); return; }
  if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) { canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr); }
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0); ctx.clearRect(0, 0, w, h);
  ctx.save(); ctx.translate(w / 2, h / 2); ctx.scale(S.s, S.s); ctx.translate(-S.cx, -S.cy);
  ctx.imageSmoothingEnabled = S.s < 1.5; ctx.drawImage(off, 0, 0);
  const pole = WM.pole();
  if (pole && S.layers.graticule) graticule(pole); // under the borders, rings and places
  if (S.layers.borders && S.s > .35) { ctx.lineWidth = 1 / S.s; ctx.strokeStyle = css("--edge-region"); ctx.stroke(M.regionPath); }
  if (S.layers.rings) {
    ctx.lineWidth = 3 / S.s; ctx.strokeStyle = css("--edge-ring-case"); ctx.stroke(M.ringPath);
    ctx.setLineDash([7 / S.s, 5 / S.s]); ctx.lineWidth = 1.4 / S.s; ctx.strokeStyle = css("--edge-ring"); ctx.stroke(M.ringPath); ctx.setLineDash([]);
  }
  WM.emit("overlay", ctx);
  if (M.d.border) { // the edge of the world
    ctx.beginPath(); ctx.arc(toGrid(0), toGrid(0), M.d.border / M.step, 0, Math.PI * 2);
    ctx.lineWidth = 1.5 / S.s; ctx.strokeStyle = css("--edge-world"); ctx.stroke();
  }
  if (pole) { // the south pole: the rim, where a course crosses to the opposite bearing
    ctx.beginPath(); ctx.arc(toGrid(0), toGrid(0), pole / M.step, 0, Math.PI * 2);
    ctx.setLineDash([4 / S.s, 4 / S.s]); ctx.lineWidth = 1.2 / S.s; ctx.strokeStyle = css("--edge-world"); ctx.stroke(); ctx.setLineDash([]);
  }
  if (S.pick) { M.pickPath ||= pickOutline(); ctx.lineWidth = 2.2 / S.s; ctx.strokeStyle = css("--pick"); ctx.stroke(M.pickPath); }
  ctx.restore();
  labels(w, h); scalebar();
}

// The sphere's graticule (docs/globe.md): a parallel every 15° of latitude, r = pole × (90 − lat) / 180, and a
// meridian every 30° of bearing, from the 75th parallel out to the pole.
function graticule(pole) {
  const c = toGrid(0), R = pole / M.step; ctx.beginPath();
  for (let lat = 75; lat > -90; lat -= 15) { const r = R * (90 - lat) / 180; ctx.moveTo(c + r, c); ctx.arc(c, c, r, 0, Math.PI * 2); }
  for (let b = 0; b < 360; b += 30) { const a = b * Math.PI / 180; ctx.moveTo(c + Math.sin(a) * R / 12, c - Math.cos(a) * R / 12); ctx.lineTo(c + Math.sin(a) * R, c - Math.cos(a) * R); }
  ctx.lineWidth = 1.2 / S.s; ctx.strokeStyle = css("--graticule"); ctx.stroke();
}
// The south pole's distance from the Foundry, or 0 for a flat map (no Boundary Seas).
WM.pole = () => (M.d.sea && (M.d.sea.pole || M.d.sea.half)) || 0;
const COMPASS = ["N", "NE", "E", "SE", "S", "SW", "W", "NW"];
// A place as the game shows it (docs/globe.md § Coordinates; tools/globe's sphere.js latLong): latitude, 90° N at the
// Foundry to 90° S at the rim; longitude east positive from the meridian due south (+z); altitude above sea level.
const hemi = (v, pos, neg, plain) => {
  const u = Math.round(Math.abs(v) * 100), t = `${(u / 100).toFixed(2)}°`;
  return u === 0 || (plain && u === 18000) ? t : `${t} ${v > 0 ? pos : neg}`;
};
WM.latLong = (x, z, pole) => {
  let r = Math.hypot(x, z), lon = r < 1e-9 ? 0 : Math.atan2(x, z) * 180 / Math.PI;
  if (r > pole) { r = Math.max(0, 2 * pole - r); lon += lon > 0 ? -180 : 180; }
  if (lon <= -180) lon += 360;
  return { lat: 90 - 180 * r / pole, lon };
};
// Latitude, longitude and altitude, then the bearing from the Foundry: 0 is north on the map (−z), 90 east (+x).
const onBall = WM.onBall = (x, z, y) => {
  const pole = WM.pole(); if (!pole) return "";
  const { lat, lon } = WM.latLong(x, z, pole), b = (Math.atan2(x, -z) * 180 / Math.PI + 360) % 360;
  const alt = y == null ? "" : ` · ${signed(y - M.sea)} m`;
  return `<span>${hemi(lat, "N", "S")}, ${hemi(lon, "E", "W", true)}${alt} · bearing ${Math.round(b)}° ${COMPASS[Math.round(b / 45) % 8]}</span>`;
};

// ---------------------------------------------------------------- lettering, the way a survey sheet letters it
function text(str, x, y, font, fill, halo, boxes, align = "center") {
  ctx.font = font; ctx.textAlign = align; ctx.textBaseline = "middle";
  const tw = ctx.measureText(str).width, hgt = parseFloat(font.match(/(\d+(\.\d+)?)px/)[1]);
  const x0 = align === "center" ? x - tw / 2 : x, box = [x0 - 3, y - hgt / 2 - 2, x0 + tw + 3, y + hgt / 2 + 2];
  if (boxes && boxes.some((b) => box[0] < b[2] && box[2] > b[0] && box[1] < b[3] && box[3] > b[1])) return false;
  ctx.lineJoin = "round"; ctx.lineWidth = 3.5; ctx.strokeStyle = halo; ctx.strokeText(str, x, y);
  ctx.fillStyle = fill; ctx.fillText(str, x, y); if (boxes) boxes.push(box); return true;
}
function labels(w, h) {
  const boxes = [], ink = css("--map-ink"), halo = css("--map-halo"), ringInk = css("--edge-ring"), cs = css("--edge-ring-case");
  const inView = (x, y) => x > -60 && y > -20 && x < w + 60 && y < h + 20;
  const L = { ctx, w, h, boxes, ink, halo, inView, text };
  if (M.rin.length) {
    const [fx, fy] = screen(toGrid(0), toGrid(0));
    ctx.fillStyle = css("--pick"); ctx.beginPath(); ctx.arc(fx, fy, 4, 0, Math.PI * 2); ctx.fill();
    if (S.s * 1200 / M.step > 60) text("The Sunken Foundry", fx, fy - 13, "700 12px " + css("--f-map"), ink, halo, boxes);
  }
  if (S.layers.rings) M.rin.forEach((r, i) => {
    const inner = i ? M.rin[i - 1].outer : 0, [x, y] = screen(toGrid(0), toGrid(-(inner + r.outer) / 2));
    if (inView(x, y) && (r.outer - inner) / M.step * S.s > 22) text(r.name.toUpperCase().split("").join(" "), x, y, "700 12px " + css("--f-map"), ringInk, cs, boxes);
  });
  WM.emit("labels:under", L);
  if (S.layers.names) {
    const regs = M.reg.filter((r) => r.n).sort((a, b) => b.n - a.n);
    for (const r of regs) {
      const span = Math.sqrt(r.n) * S.s; if (span < 46) continue;
      const [x, y] = screen(toGrid(r.x), toGrid(r.z)); if (!inView(x, y)) continue;
      const fs = Math.min(17, 10 + span / 40), dim = S.pick && !(S.pick.type === "region" && S.pick.i === r.i) && S.pick.type === "region";
      text(r.title, x, y, `500 ${fs.toFixed(1)}px ` + css("--f-map"), dim ? css("--map-ink-dim") : ink, halo, boxes);
    }
  }
  if (S.layers.peaks) for (const r of M.reg) {
    if (!r.peak || Math.sqrt(r.n) * S.s < 70) continue;
    const [x, y] = screen(toGrid(r.peak.x), toGrid(r.peak.z)); if (!inView(x, y)) continue;
    ctx.fillStyle = ink; ctx.beginPath(); ctx.moveTo(x, y - 5); ctx.lineTo(x + 4.5, y + 3); ctx.lineTo(x - 4.5, y + 3); ctx.closePath();
    ctx.lineWidth = 2; ctx.strokeStyle = halo; ctx.stroke(); ctx.fill();
    if (S.s * 140 / M.step > 1) text(`${r.peak.name} ${r.peak.y}`, x + 8, y, "italic 400 11px " + css("--f-ui"), ink, halo, boxes, "left");
  }
  WM.emit("labels", L);
}
function scalebar() {
  const target = 110 / S.s * M.step, pow = 10 ** Math.floor(Math.log10(target)), nice = [1, 2, 5, 10].map((m) => m * pow).filter((v) => v <= target).at(-1) || pow;
  $("#scale-bar").style.width = (nice / M.step * S.s).toFixed(1) + "px";
  $("#scale-label").textContent = fmt.format(nice) + " blocks";
}

// ---------------------------------------------------------------- pointing, dragging, pinching
const pointers = new Map(); let dragged = 0, pinch = null;
const sampleAt = WM.sampleAt = (sx, sy) => {
  const [gx, gy] = unscreen(sx, sy), i = Math.floor(gx), j = Math.floor(gy);
  if (i < 0 || j < 0 || i >= M.N || j >= M.N) return null;
  return { k: j * M.N + i, x: toWorld(gx), z: toWorld(gy) };
};
WM.sampleWorld = (x, z) => { // the overworld cell under a world point, or null
  const i = Math.floor(toGrid(x)), j = Math.floor(toGrid(z));
  return i < 0 || j < 0 || i >= M.N || j >= M.N ? null : { k: j * M.N + i, x, z };
};
const readout = WM.readout = (p) => {
  const el = $("#readout");
  if (!p) { el.innerHTML = '<span class="xy">Point at the map</span>'; return; }
  const b = M.biome[p.k], xy = `<span class="xy">x ${signed(p.x)} · z ${signed(p.z)}${b === M.VOID ? "" : " · y " + M.height[p.k]}</span>`;
  if (b === M.VOID) { el.innerHTML = xy + `<span>${M.d.sea ? "Past here the sea wraps round to the far side" : "The void past the edge of the world"}</span>`; return; }
  const B = M.bio[b], R = M.region[p.k] !== M.VOID ? M.reg[M.region[p.k]] : null, q = M.rin[M.ring[p.k]];
  el.innerHTML = onBall(p.x, p.z, M.height[p.k]) + xy + `<span><i class="sw" style="background:${rgb(B[S.mode === "natural" ? "nat" : "dis"])}"></i>${esc(B.name)}</span>`
    + (R ? `<span><b>${esc(R.title)}</b> · ${esc(R.kind)}</span>` : "") + (q ? `<span>${cap(q.name)}</span>` : "")
    + (M.d.sea && p.x * p.x + p.z * p.z > M.d.sea.radius ** 2 ? "<span>The Boundary Seas</span>" : "")
    + WM.emit("readout", p).join("");
};
const esc = WM.esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
const local = (e) => { const r = canvas.getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
canvas.addEventListener("pointerdown", (e) => { canvas.setPointerCapture(e.pointerId); pointers.set(e.pointerId, local(e)); dragged = 0; if (pointers.size === 1) canvas.classList.add("drag"); });
canvas.addEventListener("pointermove", (e) => {
  if (!M) return;
  const now = local(e), was = pointers.get(e.pointerId);
  if (!was) { readout(sampleAt(...now)); WM.emit("move", now); return; }
  pointers.set(e.pointerId, now);
  if (pointers.size === 2) {
    const [a, b] = [...pointers.values()], dist = Math.hypot(a[0] - b[0], a[1] - b[1]), mid = [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2];
    if (pinch) zoomAt(dist / pinch, ...mid); pinch = dist; dragged = 99; return;
  }
  dragged += Math.abs(now[0] - was[0]) + Math.abs(now[1] - was[1]);
  S.cx -= (now[0] - was[0]) / S.s; S.cy -= (now[1] - was[1]) / S.s; draw();
});
const lift = (e) => {
  const was = pointers.get(e.pointerId); pointers.delete(e.pointerId); if (pointers.size < 2) pinch = null;
  canvas.classList.remove("drag");
  if (was && dragged < 5 && e.type === "pointerup" && M) {
    const at = local(e), p = sampleAt(...at), r = p && M.region[p.k];
    if (WM.emit("click", p, at).some(Boolean)) return;
    if (!p || M.biome[p.k] === M.VOID || r === M.VOID) select(null);
    else select(S.pick && S.pick.type === "region" && S.pick.i === r ? null : { type: "region", i: r }, false, true);
  }
};
canvas.addEventListener("pointerup", lift); canvas.addEventListener("pointercancel", lift);
canvas.addEventListener("pointerleave", () => { if (!pointers.size && M) readout(null); });
canvas.addEventListener("wheel", (e) => { e.preventDefault(); if (M) zoomAt(Math.exp(-e.deltaY * (e.deltaMode ? .05 : .0015)), ...local(e)); }, { passive: false });
canvas.addEventListener("dblclick", (e) => M && zoomAt(2, ...local(e)));
canvas.addEventListener("keydown", (e) => {
  if (!M) return; const { w, h } = size(), pan = 80 / S.s;
  const keys = { "+": () => zoomAt(1.4, w / 2, h / 2), "=": () => zoomAt(1.4, w / 2, h / 2), "-": () => zoomAt(1 / 1.4, w / 2, h / 2), "0": () => fit(true),
    ArrowLeft: () => { S.cx -= pan; draw(); }, ArrowRight: () => { S.cx += pan; draw(); }, ArrowUp: () => { S.cy -= pan; draw(); }, ArrowDown: () => { S.cy += pan; draw(); } };
  if (keys[e.key]) { e.preventDefault(); keys[e.key](); }
});
document.addEventListener("keydown", (e) => { if (e.key === "Escape" && S.pick && M) select(null); });
const globeOr = (fn2d, f) => () => { if (WM.view === "globe") WM.globe.zoom(f); else if (M) fn2d(); };
$("#z-in").onclick = globeOr(() => { const { w, h } = size(); zoomAt(1.5, w / 2, h / 2); }, 1 / 1.5);
$("#z-out").onclick = globeOr(() => { const { w, h } = size(); zoomAt(1 / 1.5, w / 2, h / 2); }, 1.5);
$("#z-fit").onclick = globeOr(() => fit(true), 0);
new ResizeObserver(() => draw()).observe(canvas);

// ---------------------------------------------------------------- layers and colour mode, applied at once
for (const name of Object.keys(S.layers)) {
  const b = $("#l-" + name); if (!b) continue; b.setAttribute("aria-pressed", S.layers[name]);
  b.onclick = () => { S.layers[name] = !S.layers[name]; b.setAttribute("aria-pressed", S.layers[name]); store.set("layers", S.layers); if (name === "relief") paint(); draw(); };
}
for (const mode of ["natural", "distinct"]) $("#m-" + mode).onclick = () => { S.mode = mode; store.set("mode", mode); modeButtons(); if (M) { paint(); draw(); ledger(); } };
function modeButtons() { for (const m of ["natural", "distinct"]) $("#m-" + m).setAttribute("aria-pressed", S.mode === m); }
modeButtons();

// ---------------------------------------------------------------- the ledger: one tab per kind of row (layers.js adds more)
WM.tabs = {
  regions: { cols: [["title", "Region"], ["kind", "Kind"], ["ring", "Ring"], ["area", "Area km²", "n"], ["peak", "Peak", "n"]], sort: { key: "area", dir: -1 }, sortKeys: { ring: "ringOrder" },
    rows: () => M.reg.filter((r) => r.n).map((r) => ({ i: r.i, type: "region", title: r.title, kind: r.kind, ring: M.rin[r.ring] ? cap(M.rin[r.ring].name) : "—",
      ringOrder: r.ring, area: km2(r.n), peak: r.peak ? r.peak.y : -1, peakName: r.peak ? r.peak.name : "", voice: r.voice, find: `${r.title} ${r.kind} ${r.voice}` })),
    cell: (r, key) => key === "title" ? `${esc(r.title)}<small>${esc(r.voice)}</small>` : key === "area" ? fmt1.format(r.area)
      : key === "peak" ? (r.peak < 0 ? "" : `${esc(r.peakName)}<small>y ${r.peak}</small>`) : esc(r[key]) },
  biomes: { cols: [["name", "Biome"], ["share", "Share", "n"], ["rings", "Rings"]], sort: { key: "name", dir: -1 }, sortKeys: { rings: "ringOrder" },
    rows: () => M.bio.filter((b) => b.n).map((b) => ({ i: b.i, type: "biome", name: b.name, id: b.id, share: b.n / M.land,
      rings: ringSpan(b.rings), ringOrder: Math.log2(b.rings & -b.rings), colour: b[S.mode === "natural" ? "nat" : "dis"], find: `${b.name} ${b.id} ${b.ground}` })),
    cell: (r, key) => key === "name" ? `<i class="sw" style="background:${rgb(r.colour)}"></i>${esc(r.name)}<small>${esc(r.id)}</small>`
      : key === "share" ? (r.share < .001 ? "&lt;0.1%" : fmt1.format(r.share * 100) + "%") : esc(r[key]) },
  rings: { cols: [["name", "Ring"], ["outer", "Out to", "n"], ["area", "Land km²", "n"], ["regions", "Regions", "n"], ["biomes", "Biomes", "n"]], sort: { key: "outer", dir: 1 },
    rows: () => M.rin.map((r) => ({ i: r.i, type: "ring", name: cap(r.name), outer: r.outer, area: km2(r.n), regions: r.regions.size, biomes: r.biomes.size, find: r.name })),
    cell: (r, key) => key === "outer" ? fmt.format(r.outer) : key === "area" ? fmt.format(Math.round(r.area)) : esc(r[key]) },
};
const shown = (t) => !$("#t-" + t).hidden;
const ledger = WM.ledger = () => {
  if (!M) return;
  if (!WM.tabs[S.tab] || !shown(S.tab)) S.tab = "regions";
  for (const t of Object.keys(WM.tabs)) { $("#t-" + t).setAttribute("aria-selected", S.tab === t); if (shown(t)) $("#c-" + t).textContent = fmt.format(WM.tabs[t].rows().length); }
  const T = WM.tabs[S.tab], cols = T.cols, sort = S.sort[S.tab] || T.sort, q = S.q.trim().toLowerCase();
  const sortKey = (T.sortKeys || {})[sort.key] || sort.key;
  const list = T.rows().filter((r) => !q || r.find.toLowerCase().includes(q))
    .sort((a, b) => (a[sortKey] > b[sortKey] ? 1 : a[sortKey] < b[sortKey] ? -1 : 0) * sort.dir);
  const on = (r) => (T.selected ? T.selected(r) : !!S.pick && S.pick.type === r.type && S.pick.i === r.i);
  $("#th").innerHTML = "<tr>" + cols.map(([k, label, n]) => `<th class="${n || ""}"><button data-k="${k}">${label}${sort.key === k ? (sort.dir > 0 ? " ↑" : " ↓") : ""}</button></th>`).join("") + "</tr>";
  $("#tb").innerHTML = list.map((r) => `<tr tabindex="0" data-type="${r.type}" data-i="${r.i}" aria-selected="${on(r)}">`
    + cols.map(([k, , n]) => `<td class="${n || ""}">${T.cell(r, k)}</td>`).join("") + "</tr>").join("")
    || `<tr><td colspan="${cols.length}">Nothing matches “${esc(S.q)}”.</td></tr>`;
  for (const b of $("#th").querySelectorAll("button")) b.onclick = () => {
    const k = b.dataset.k; S.sort[S.tab] = { key: k, dir: sort.key === k ? -sort.dir : (T.cols.find((c) => c[0] === k)[2] ? -1 : 1) }; ledger();
  };
};
$("#tb").addEventListener("click", (e) => { const tr = e.target.closest("tr[data-i]"); if (tr) choose(tr); });
$("#tb").addEventListener("keydown", (e) => { const tr = e.target.closest("tr[data-i]"); if (tr && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); choose(tr); } });
function choose(tr) {
  const T = WM.tabs[S.tab]; if (T.choose) { T.choose(+tr.dataset.i); return; }
  const p = { type: tr.dataset.type, i: +tr.dataset.i };
  select(S.pick && S.pick.type === p.type && S.pick.i === p.i ? null : p, true);
}
for (const t of Object.keys(WM.tabs).concat(["places", "kingdoms"])) $("#t-" + t).onclick = () => { S.tab = t; store.set("tab", t); ledger(); };
$("#q").addEventListener("input", (e) => { S.q = e.target.value; ledger(); });
$("#pick-clear").onclick = () => select(null);

const select = WM.select = (p, fly, fromMap) => {
  S.pick = p; M.pickPath = null; paint();
  const el = $("#pick"); el.hidden = !p;
  if (p) {
    const P = WM.picks[p.type];
    $("#pick-name").textContent = `${cap(p.type)}: ${P.name(p.i)}`;
    if (fromMap && S.tab !== P.tab) { S.tab = P.tab; store.set("tab", P.tab); }
    if (fly && P.box && WM.view === "map") fit(true, P.box(p.i));
  }
  ledger(); draw(); WM.emit("select", p, fly);
  const row = p && $(`#tb tr[data-type="${p.type}"][data-i="${p.i}"]`); if (row && fromMap) row.scrollIntoView({ block: "nearest" });
};

function facts() {
  const d = M.d, rows = [["Dimension", d.dimension], ["Seed", d.seed], ["Every", d.step + " blocks"],
    ["Edge", d.border ? fmt.format(d.border) + " blocks out" : "none"], ["Sampled in", fmt1.format(d.millis / 1000) + " s"], ["Made", d.made.slice(0, 10)]];
  $("#facts").innerHTML = rows.map(([k, v]) => `<span>${k} <b>${esc(v)}</b></span>`).join("");
  $("#title").textContent = d.dimension === "minecraft:overworld" ? "Exilecraft World Map" : `Exilecraft World Map · ${d.dimension.split(":").pop().replace(/_/g, " ")}`;
}

WM.start = async (d) => {
  try { await load(d); $("#empty").hidden = true; }
  catch (err) { console.error(err); $("#empty").hidden = false; $("#empty p").textContent = "Couldn't read the map: " + err.message; }
};
})();
