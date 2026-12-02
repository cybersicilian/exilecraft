// globe.js: the layered globe (docs/globe.md) in three.js r128. Each layer's disc is an azimuthal-equidistant sphere
// map: a disc point at distance r and bearing b = atan2(x, z) sits at polar angle PI * r / disc and longitude b, the
// centre (the Foundry) at the north pole, the rim at the south pole. The crust carries relief; a wedge cutaway between
// two meridian half-planes opens it, and caps paint the cut faces: one band per layer, the crust's from `volume`.
(() => {
"use strict";
const { $, S, css, store, esc, signed } = WM;
const PI = Math.PI, TAU = PI * 2, DEG = PI / 180, TERRACE = .22;
const G = WM.globe = { ex: store.get("g.ex", 2), cut: store.get("g.cut", 0), bearing: store.get("g.bearing", 150), terrace: store.get("g.terrace", true),
  spin: false, az: .5, el: .55, dist: 0, ready: false, data: null };
let T = null, L = [], dirty = true, running = false, crustStale = false, innerMode = null;
const pretty = (dim) => dim.split(":").pop().replace(/_/g, " ");
const capital = WM.cap;
const LAYER_TOKEN = ["--layer-crust", "--layer-mantle", "--layer-outer", "--layer-inner"];

WM.on("load", (M) => {
  if (WM.view === "globe") WM.setView("map");
  dispose();
  const g = M.d.globe; G.data = g && g.layers && g.layers.length ? g : null;
  $("#views").hidden = !G.data;
});

// ---------------------------------------------------------------- the view switch
WM.setView = async (v) => {
  if (v === WM.view || !WM.M) return;
  if (v === "globe") {
    if (!G.data) return;
    if (typeof THREE === "undefined") { $("#readout").innerHTML = '<span>The globe needs three.js from cdnjs, which didn’t load. The map still works.</span>'; return; }
    if (!G.ready) await build();
  }
  WM.view = v;
  const g = v === "globe";
  $("#v-map").setAttribute("aria-pressed", !g); $("#v-globe").setAttribute("aria-pressed", g);
  for (const id of ["#map", "#tools", "#scale"]) $(id).hidden = g;
  for (const id of ["#globe", "#gtools", "#glabels"]) $(id).hidden = !g;
  $("#stage").setAttribute("aria-label", g ? "Globe" : "Map");
  WM.emit("view", v);
  if (g) { if (!G.dist) G.zoom(0); refresh(); facePick(); dirty = true; start(); } else WM.draw();
  WM.readout(null);
};
$("#v-map").onclick = () => WM.setView("map");
$("#v-globe").onclick = () => WM.setView("globe");

// ---------------------------------------------------------------- grids for each layer: the overworld's, or one of `maps`
async function grid(def) {
  const M = WM.M;
  if (def.map < 0) return { N: M.N, biome: M.biome, height: M.height, VOID: M.VOID, step: M.step, origin: M.origin, sea: M.sea, minY: M.d.minY ?? -64, maxY: M.d.maxY ?? 320 };
  const m = M.d.maps && M.d.maps[def.map]; if (!m) return null;
  const [b, h] = await Promise.all([m.grids.biome, m.grids.height].map(WM.inflate));
  return { N: m.size, biome: new Uint16Array(b.buffer), height: new Int16Array(h.buffer), VOID: M.VOID, step: m.step, origin: m.origin, sea: m.seaLevel,
    minY: m.minY, maxY: m.maxY, ceiling: !!m.ceiling };
}
const cellOf = (g, x, z) => {
  const i = Math.floor((x - g.origin) / g.step + .5), j = Math.floor((z - g.origin) / g.step + .5);
  return i < 0 || j < 0 || i >= g.N || j >= g.N ? -1 : j * g.N + i;
};
const discPoint = (l, phi, lon) => { const r = phi / PI * l.def.disc; return [r * Math.sin(lon), r * Math.cos(lon)]; };

// ---------------------------------------------------------------- building the scene
function init() {
  const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
  renderer.localClippingEnabled = true;
  renderer.setPixelRatio(Math.min(devicePixelRatio || 1, 2));
  const canvas = renderer.domElement;
  canvas.tabIndex = 0; canvas.setAttribute("aria-label", "Globe: drag to turn, scroll or pinch to zoom, click the crust to select a region");
  $("#globe").append(canvas);
  const scene = new THREE.Scene(), camera = new THREE.PerspectiveCamera(32, 1, 10, 200000), sun = new THREE.DirectionalLight(undefined, .62);
  scene.add(camera); camera.add(sun); sun.position.set(-.6, .8, 1);
  scene.add(new THREE.AmbientLight(undefined, .55));
  T = { renderer, scene, camera, canvas, ray: new THREE.Raycaster() };
  new ResizeObserver(() => { dirty = true; }).observe($("#globe"));
  bindPointer(canvas);
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => { theme(); dirty = true; });
}
function theme() {
  if (!T) return;
  T.renderer.setClearColor(new THREE.Color(css("--void")));
  L.forEach((l, k) => { if (k) for (const c of l.caps) c.material.color.set(css(LAYER_TOKEN[Math.min(k, 3)])); });
  if (L[0]) paintCaps();
}
async function build() {
  if (!T) init();
  const defs = [...G.data.layers].sort((a, b) => b.sphere - a.sphere);
  L = [];
  for (const def of defs) { const g = await grid(def); if (g) L.push({ def, g, R: def.sphere }); }
  L.forEach((l, k) => {
    l.rin = L[k + 1] ? L[k + 1].R : 0;
    l.fill = WM.tok(LAYER_TOKEN[Math.min(k, 3)]);
    const crust = k === 0, segU = crust ? 480 : 160, segV = segU / 2;
    l.tex = new THREE.CanvasTexture(document.createElement("canvas"));
    l.tex.anisotropy = 4;
    l.planes = [new THREE.Plane(new THREE.Vector3(1, 0, 0), 1e9), new THREE.Plane(new THREE.Vector3(-1, 0, 0), 1e9)];
    l.mesh = new THREE.Mesh(sphereGeo(l, segU, segV, crust), new THREE.MeshLambertMaterial({ map: l.tex, clippingPlanes: l.planes, clipIntersection: true }));
    const capMat = (side) => crust ? new THREE.MeshLambertMaterial({ side: THREE.DoubleSide, alphaTest: .5, transparent: false, map: side.tex })
      : new THREE.MeshLambertMaterial({ side: THREE.DoubleSide, color: new THREE.Color(css(LAYER_TOKEN[Math.min(k, 3)])) });
    l.caps = [0, 1].map(() => {
      const side = {};
      if (crust) { side.canvas = document.createElement("canvas"); side.canvas.width = 512; side.canvas.height = 640; side.tex = new THREE.CanvasTexture(side.canvas); }
      const m = new THREE.Mesh(new THREE.BufferGeometry(), capMat(side)); m.userData = side; m.visible = false; return m;
    });
    T.scene.add(l.mesh, ...l.caps);
  });
  relief(); G.dist ||= 0; camera(); theme(); innerMode = null; crustStale = true;
  G.ready = true;
}
function dispose() {
  if (T) for (const l of L) for (const m of [l.mesh, ...l.caps]) {
    T.scene.remove(m); m.geometry.dispose(); m.material.dispose(); if (m.material.map) m.material.map.dispose();
  }
  L = []; G.ready = false;
}
// A sphere of (segU x segV) quads in longitude and polar angle; each vertex keeps its unit direction and, on the crust,
// the land's elevation over the sea (the water's surface where there is water), so relief only rescales.
function sphereGeo(l, segU, segV, crust) {
  const n = (segU + 1) * (segV + 1), dir = new Float32Array(n * 3), uv = new Float32Array(n * 2), elev = new Float32Array(n), idx = [];
  for (let v = 0, q = 0; v <= segV; v++) {
    const phi = v / segV * PI, sp = Math.sin(phi), cp = Math.cos(phi);
    for (let u = 0; u <= segU; u++, q++) {
      const lon = u / segU * TAU - PI;
      dir[q * 3] = sp * Math.sin(lon); dir[q * 3 + 1] = cp; dir[q * 3 + 2] = sp * Math.cos(lon);
      uv[q * 2] = u / segU; uv[q * 2 + 1] = 1 - v / segV;
      if (crust) elev[q] = elevation(l, ...discPoint(l, phi, lon));
    }
  }
  for (let v = 0; v < segV; v++) for (let u = 0; u < segU; u++) {
    const a = v * (segU + 1) + u, b = a + segU + 1;
    idx.push(a, b, a + 1, b, b + 1, a + 1);
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute("position", new THREE.BufferAttribute(new Float32Array(n * 3), 3));
  g.setAttribute("uv", new THREE.BufferAttribute(uv, 2));
  g.setIndex(idx); g.userData = { dir, elev };
  return g;
}
function top(g, k) { // the surface's y over a cell: the water's top where it is water, the ground's elsewhere; null past the land
  if (k < 0 || g.biome[k] === g.VOID) return null;
  const h = g.height[k], B = WM.M.bio[g.biome[k]];
  return WM.isWater(B) && h < g.sea ? g.sea : h;
}
function elevation(l, x, z) { // bilinear over the four nearest cells
  const g = l.g, fx = (x - g.origin) / g.step, fz = (z - g.origin) / g.step, i = Math.floor(fx), j = Math.floor(fz), tx = fx - i, tz = fz - j;
  let sum = 0, w = 0;
  for (const [di, dj, ww] of [[0, 0, (1 - tx) * (1 - tz)], [1, 0, tx * (1 - tz)], [0, 1, (1 - tx) * tz], [1, 1, tx * tz]]) {
    const ii = i + di, jj = j + dj; if (ii < 0 || jj < 0 || ii >= g.N || jj >= g.N) continue;
    const y = top(g, jj * g.N + ii); if (y == null) continue; sum += (y - g.sea) * ww; w += ww;
  }
  return w ? sum / w : 0;
}
function relief() {
  for (const [k, l] of L.entries()) {
    const geo = l.mesh.geometry, { dir, elev } = geo.userData, pos = geo.attributes.position.array, ex = k ? 0 : G.ex;
    for (let q = 0; q < elev.length; q++) { const r = l.R + elev[q] * ex; pos[q * 3] = dir[q * 3] * r; pos[q * 3 + 1] = dir[q * 3 + 1] * r; pos[q * 3 + 2] = dir[q * 3 + 2] * r; }
    geo.attributes.position.needsUpdate = true; geo.computeVertexNormals(); geo.computeBoundingSphere();
  }
  const c = L[0]; c.rout = c.R + Math.max(0, (c.g.maxY - c.g.sea)) * G.ex + 1;
  for (const [k, l] of L.entries()) for (const m of l.caps) { m.geometry.dispose(); m.geometry = capGeo(l.rin, k ? l.R : l.rout); }
  cut(); dirty = true;
}
// A half-annulus in the half-plane x = 0, z >= 0 (bearing 0), turned to its bearing about the polar axis.
// Texture u runs out from the inner radius, v down from the north pole.
function capGeo(rin, rout, seg = 256) {
  const pos = [], uv = [], idx = [];
  for (let v = 0; v <= seg; v++) {
    const phi = v / seg * PI;
    for (const [w, r] of [[0, rin], [1, rout]]) { pos.push(0, r * Math.cos(phi), r * Math.sin(phi)); uv.push(w, 1 - v / seg); }
    if (v < seg) { const a = v * 2; idx.push(a, a + 1, a + 2, a + 1, a + 3, a + 2); }
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute("position", new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute("uv", new THREE.Float32BufferAttribute(uv, 2));
  g.setIndex(idx); g.computeVertexNormals(); return g;
}

// ---------------------------------------------------------------- textures: each layer's raster, read as a sphere map
function refresh() {
  if (!G.ready) return;
  if (crustStale) { crustStale = false; equirect(L[0], WM.M.img, 2048, 1024); }
  if (innerMode !== S.mode) {
    innerMode = S.mode; const rock = WM.tok("--k-stone");
    L.forEach((l, k) => { if (k) equirect(l, WM.raster(l.g, { mode: S.mode, relief: true, rock }), k === 1 ? 1024 : 512, k === 1 ? 512 : 256); });
  }
  dirty = true;
}
WM.on("paint", () => { crustStale = true; if (WM.view === "globe") refresh(); });
function equirect(l, img, W, H) {
  const c = l.tex.image; c.width = W; c.height = H;
  const cx = c.getContext("2d"), out = cx.createImageData(W, H), o = out.data, src = img.data, g = l.g, f = l.fill;
  const sn = new Float32Array(W), cs = new Float32Array(W);
  for (let u = 0; u < W; u++) { const lon = (u + .5) / W * TAU - PI; sn[u] = Math.sin(lon); cs[u] = Math.cos(lon); }
  for (let v = 0; v < H; v++) {
    const r = (v + .5) / H * l.def.disc;
    for (let u = 0; u < W; u++) {
      const k = cellOf(g, r * sn[u], r * cs[u]), q = k * 4, t = (v * W + u) * 4;
      if (k >= 0 && src[q + 3]) { o[t] = src[q]; o[t + 1] = src[q + 1]; o[t + 2] = src[q + 2]; } else { o[t] = f[0]; o[t + 1] = f[1]; o[t + 2] = f[2]; }
      o[t + 3] = 255;
    }
  }
  cx.putImageData(out, 0, 0); l.tex.needsUpdate = true;
}
// The crust's cut face along a bearing: polar angle down the rows, radius out along the columns. The volume fills an
// outer band as deep as the real ground, (surface - minY) blocks at the relief's own scale, so the slider moves both;
// under it, deep rock grades from deepslate to a dull heat at the mantle, with a thin line at the band's floor.
const depthAt = (l, rad, y0, surf) => y0 - (surf - rad) / Math.max(1e-6, G.ex); // a cut-face radius as a y in the band
function paintCap(m, theta) {
  const l = L[0], side = m.userData, c = side.canvas, W = c.width, H = c.height, cx = c.getContext("2d");
  const out = side.img ||= cx.createImageData(W, H), o = out.data, g = l.g, V = WM.M.vol, ex = G.ex, sn = Math.sin(theta), cs = Math.cos(theta);
  const band = l.fill, minY = V ? V.minY : g.minY, deep = WM.tok("--rock-deep"), hot = WM.tok("--rock-hot"), ink = WM.tok("--map-ink");
  const texel = (l.rout - l.rin) / W;
  for (let v = 0; v < H; v++) {
    const r = (v + .5) / H * l.def.disc, x = r * sn, z = r * cs, y0 = top(g, cellOf(g, x, z));
    const surf = y0 == null ? 0 : l.R + (y0 - g.sea) * ex, floor = surf - (y0 - minY) * ex, col = V ? V.col(x, z) : -1;
    for (let u = 0; u < W; u++) {
      const rad = l.rin + (u + .5) / W * (l.rout - l.rin), t = (v * W + u) * 4;
      if (y0 == null || rad > surf) { o[t + 3] = 0; continue; }
      let k;
      if (Math.abs(rad - floor) < texel * .6) k = ink;
      else if (rad < floor) { const d = (floor - rad) / Math.max(1, floor - l.rin); k = WM.mix(deep, hot, d * d); }
      else { const y = depthAt(l, rad, y0, surf); k = col >= 0 ? WM.cellColour(V.kind(col, y), V.biome(col, y), (y - minY) / Math.max(1, y0 - minY)) : band; }
      o[t] = k[0]; o[t + 1] = k[1]; o[t + 2] = k[2]; o[t + 3] = 255;
    }
  }
  cx.putImageData(out, 0, 0); side.tex.needsUpdate = true;
}
function paintCaps() { if (G.cut > 0 && L[0] && L[0].caps[0].userData.canvas) L[0].caps.forEach((m) => paintCap(m, m.rotation.y)); }

// ---------------------------------------------------------------- the cutaway: a wedge per layer, narrower inward when terraced
// The cut faces a compass bearing (0 north, −z; 90 east, +x), as the map's readout gives it; the sphere measures from +z.
const face = () => (180 - G.bearing) * DEG;
const half = (k) => G.cut / 2 * DEG * (G.terrace ? 1 - k * TERRACE : 1);
function cut() {
  const open = G.cut > 0, b = face();
  L.forEach((l, k) => {
    const a = half(k), t1 = b - a, t2 = b + a;
    l.planes[0].normal.set(-Math.cos(t1), 0, Math.sin(t1)); l.planes[1].normal.set(Math.cos(t2), 0, -Math.sin(t2));
    l.planes[0].constant = l.planes[1].constant = open ? 0 : 1e9;
    l.caps[0].rotation.y = t1; l.caps[1].rotation.y = t2;
    for (const m of l.caps) m.visible = open;
  });
  paintCaps(); dirty = true;
}
const inWedge = (p, k) => {
  if (G.cut <= 0) return false;
  const d = ((Math.atan2(p.x, p.z) - face()) % TAU + TAU * 1.5) % TAU - PI;
  return Math.abs(d) < half(k);
};

// ---------------------------------------------------------------- camera, controls and the render loop
function camera() {
  const c = T.camera, ce = Math.cos(G.el);
  c.position.set(G.dist * ce * Math.sin(G.az), G.dist * Math.sin(G.el), G.dist * ce * Math.cos(G.az));
  c.lookAt(0, 0, 0); dirty = true;
}
const fitDist = () => { // the whole crust in view, whichever side of the stage is shorter
  const el = $("#globe"), a = (el.clientWidth || 1) / (el.clientHeight || 1), v = T.camera.fov / 2 * DEG, h = Math.atan(Math.tan(v) * a);
  return L[0].R * 1.18 / Math.sin(Math.min(v, h));
};
G.zoom = (f) => { if (!G.ready) return; G.dist = f ? Math.min(L[0].R * 12, Math.max(L[0].R * 1.12, G.dist * f)) : fitDist(); camera(); };
G.face = (x, z, ms = 700) => { // turn the globe so a crust point faces the viewer
  if (!G.ready) return Promise.resolve();
  const r = Math.hypot(x, z), az = Math.atan2(x, z), el = Math.max(-1.45, Math.min(1.45, PI / 2 - PI * r / L[0].def.disc));
  const a0 = G.az, e0 = G.el, da = ((az - a0) % TAU + TAU * 1.5) % TAU - PI;
  return WM.tween(ms, (e) => { G.az = a0 + da * e; G.el = e0 + (el - e0) * e; camera(); });
};
function facePick() {
  const p = S.pick, P = p && WM.picks[p.type]; if (!P || !P.box || p.type === "ring") return;
  const b = P.box(p.i); G.face(WM.toWorld((b[0] + b[2]) / 2), WM.toWorld((b[1] + b[3]) / 2));
}
WM.on("select", (p, fly) => { if (WM.view === "globe" && fly) facePick(); });
function start() { if (!running) { running = true; last = 0; requestAnimationFrame(loop); } }
let last = 0;
function loop(t) {
  if (WM.view !== "globe") { running = false; return; }
  requestAnimationFrame(loop);
  const dt = last ? Math.min(.1, (t - last) / 1000) : 0; last = t;
  if (G.spin) { G.az += dt * .35; camera(); }
  if (!dirty) return;
  dirty = false;
  const el = $("#globe"), w = el.clientWidth, h = el.clientHeight, r = T.renderer, sz = r.getSize(new THREE.Vector2());
  if (w && h && (sz.x !== w || sz.y !== h)) { r.setSize(w, h, false); T.camera.aspect = w / h; T.camera.updateProjectionMatrix(); }
  r.render(T.scene, T.camera); labels(w, h);
}
G.render = () => { if (T && G.ready) { dirty = true; loop(performance.now()); } };
// Layer names on the cut face that looks at the viewer: a dot in the layer's band, the name beside it, stacked
// downward with a leader where the inner bands crowd together.
const meter = document.createElement("canvas").getContext("2d");
function labels(w, h) {
  const box = $("#glabels"), cam = T.camera.position, out = [], placed = [];
  meter.font = `700 12px ${css("--f-map")}`;
  if (G.cut > 0) L.forEach((l, k) => {
    const a = half(k), b = face(), rad = k ? (l.rin + l.R) / 2 : l.rin + (l.R - l.rin) * .7, phi = .4 * PI;
    let best = null;
    for (const [theta, sgn] of [[b - a, 1], [b + a, -1]]) {
      const p = new THREE.Vector3(rad * Math.sin(phi) * Math.sin(theta), rad * Math.cos(phi), rad * Math.sin(phi) * Math.cos(theta));
      const n = new THREE.Vector3(Math.cos(theta), 0, -Math.sin(theta)).multiplyScalar(sgn), facing = n.dot(cam.clone().sub(p).normalize());
      if (facing > .05 && (!best || facing > best.f)) best = { p, f: facing };
    }
    if (!best) return;
    const s = best.p.clone().project(T.camera); if (s.z > 1) return;
    const ax = (s.x + 1) / 2 * w, ay = (1 - s.y) / 2 * h, name = capital(l.def.name), dim = pretty(l.def.dimension);
    const bw = meter.measureText(name).width + dim.length * 6 + 24, bh = 20;
    let x = Math.min(w - bw / 2 - 4, ax + 16 + bw / 2), y = ay;
    for (let n = 0; n < 12 && placed.some((q) => Math.abs(q[0] - x) < (q[2] + bw) / 2 + 4 && Math.abs(q[1] - y) < bh + 3); n++) y += bh + 4;
    placed.push([x, y, bw]); out.push({ x, y, ax, ay, w: bw, name, dim });
  });
  G.labels = out;
  box.innerHTML = `<svg width="${w}" height="${h}" aria-hidden="true">${out.map((o) => `<circle cx="${o.ax.toFixed(1)}" cy="${o.ay.toFixed(1)}" r="3"/>`
    + `<line x1="${o.ax.toFixed(1)}" y1="${o.ay.toFixed(1)}" x2="${(o.x - o.w / 2).toFixed(1)}" y2="${o.y.toFixed(1)}"/>`).join("")}</svg>`
    + out.map((o) => `<span style="left:${o.x.toFixed(0)}px;top:${o.y.toFixed(0)}px">${esc(o.name)}<small>${esc(o.dim)}</small></span>`).join("");
}

// ---------------------------------------------------------------- what the pointer is over: the spheres and cut faces, solved exactly
function hit(sx, sy) {
  const rect = T.canvas.getBoundingClientRect();
  T.ray.setFromCamera({ x: (sx / rect.width) * 2 - 1, y: -(sy / rect.height) * 2 + 1 }, T.camera);
  const o = T.ray.ray.origin, d = T.ray.ray.direction;
  let best = null;
  const take = (t, h) => { if (t > 0 && (!best || t < best.t)) best = { t, ...h, p: o.clone().addScaledVector(d, t) }; };
  L.forEach((l, k) => {
    const bq = o.dot(d), c = o.lengthSq() - l.R * l.R, disc = bq * bq - c;
    if (disc >= 0) for (const t of [-bq - Math.sqrt(disc), -bq + Math.sqrt(disc)]) {
      if (t > 0 && !inWedge(o.clone().addScaledVector(d, t), k)) { take(t, { k, face: false }); break; }
    }
    if (G.cut > 0) for (const theta of [face() - half(k), face() + half(k)]) {
      const n = new THREE.Vector3(Math.cos(theta), 0, -Math.sin(theta)), den = n.dot(d); if (Math.abs(den) < 1e-9) continue;
      const t = -n.dot(o) / den, p = o.clone().addScaledVector(d, t), rad = p.length();
      if (p.x * Math.sin(theta) + p.z * Math.cos(theta) >= 0 && rad >= l.rin && rad <= (k ? l.R : l.rout)) take(t, { k, face: true, theta });
    }
  });
  if (!best) return null;
  const p = best.p, l = L[best.k], phi = Math.acos(Math.max(-1, Math.min(1, p.y / p.length()))), lon = best.face ? best.theta : Math.atan2(p.x, p.z);
  const [x, z] = discPoint(l, phi, lon);
  return { ...best, l, x, z, rad: p.length() };
}
function describe(h) {
  if (!h) return null;
  const { l, x, z } = h, g = l.g, k = cellOf(g, x, z), where = `${capital(l.def.name)} · ${esc(pretty(l.def.dimension))}`;
  if (!h.face && h.k === 0) { const p = WM.sampleWorld(x, z); if (p) { WM.readout(p); return true; } }
  if (h.face && h.k === 0) {
    const y0 = top(g, k); if (y0 == null) return `<span>${where}</span>`;
    const V = WM.M.vol, minY = V ? V.minY : g.minY, surf = l.R + (y0 - g.sea) * G.ex;
    if (h.rad > surf) return `<span class="xy">x ${signed(x)} · z ${signed(z)}</span><span>Above the ground</span>`;
    if (h.rad < surf - (y0 - minY) * G.ex) return `<span class="xy">x ${signed(x)} · z ${signed(z)}</span><span>Deep rock, under the lowest y</span><span>${where}, cut face</span>`;
    const y = depthAt(l, h.rad, y0, surf), col = V ? V.col(x, z) : -1;
    const what = col >= 0 ? WM.cellName(V.kind(col, y), V.biome(col, y)) : "";
    return `<span class="xy">x ${signed(x)} · z ${signed(z)} · y ${signed(y)}</span>${what}<span>${where}, cut face</span>`;
  }
  if (h.face) return `<span>${where}, cut face</span>`;
  const b = k >= 0 ? g.biome[k] : g.VOID, hh = k >= 0 ? g.height[k] : 0;
  if (b === g.VOID) return `<span class="xy">x ${signed(x)} · z ${signed(z)}</span><span>${where}</span>`;
  const B = WM.M.bio[b];
  return `<span class="xy">x ${signed(x)} · z ${signed(z)}${hh === WM.SOLID ? " · solid rock" : " · floor y " + hh}</span>`
    + `<span><i class="sw" style="background:${WM.rgb(B[S.mode === "natural" ? "nat" : "dis"])}"></i>${esc(B.name)}</span><span>${where}</span>`;
}
function bindPointer(cv) {
  const pointers = new Map(); let dragged = 0, pinch = null;
  const local = (e) => { const r = cv.getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
  const hover = (at) => { const r = describe(hit(...at)); if (r === true) return; if (r) $("#readout").innerHTML = r; else WM.readout(null); };
  cv.addEventListener("pointerdown", (e) => { cv.setPointerCapture(e.pointerId); pointers.set(e.pointerId, local(e)); dragged = 0; cv.classList.add("drag"); });
  cv.addEventListener("pointermove", (e) => {
    const now = local(e), was = pointers.get(e.pointerId);
    if (!was) { hover(now); return; }
    pointers.set(e.pointerId, now);
    if (pointers.size === 2) {
      const [a, b] = [...pointers.values()], dist = Math.hypot(a[0] - b[0], a[1] - b[1]);
      if (pinch) G.zoom(pinch / dist); pinch = dist; dragged = 99; return;
    }
    dragged += Math.abs(now[0] - was[0]) + Math.abs(now[1] - was[1]);
    G.az -= (now[0] - was[0]) * .006; G.el = Math.max(-1.45, Math.min(1.45, G.el + (now[1] - was[1]) * .006)); camera();
  });
  const lift = (e) => {
    const was = pointers.get(e.pointerId); pointers.delete(e.pointerId); if (pointers.size < 2) pinch = null;
    cv.classList.remove("drag");
    if (!was || dragged >= 5 || e.type !== "pointerup") return;
    const h = hit(...local(e)), M = WM.M;
    if (!h || h.face || h.k !== 0) return;
    const p = WM.sampleWorld(h.x, h.z), r = p && M.region[p.k];
    if (!p || M.biome[p.k] === M.VOID || r === M.VOID) WM.select(null);
    else WM.select(S.pick && S.pick.type === "region" && S.pick.i === r ? null : { type: "region", i: r }, false, true);
  };
  cv.addEventListener("pointerup", lift); cv.addEventListener("pointercancel", lift);
  cv.addEventListener("pointerleave", () => { if (!pointers.size) WM.readout(null); });
  cv.addEventListener("wheel", (e) => { e.preventDefault(); G.zoom(Math.exp(e.deltaY * (e.deltaMode ? .05 : .0012))); }, { passive: false });
  cv.addEventListener("keydown", (e) => {
    const keys = { "+": () => G.zoom(1 / 1.3), "=": () => G.zoom(1 / 1.3), "-": () => G.zoom(1.3), "0": () => G.zoom(0),
      ArrowLeft: () => { G.az -= .12; camera(); }, ArrowRight: () => { G.az += .12; camera(); },
      ArrowUp: () => { G.el = Math.min(1.45, G.el + .1); camera(); }, ArrowDown: () => { G.el = Math.max(-1.45, G.el - .1); camera(); } };
    if (keys[e.key]) { e.preventDefault(); keys[e.key](); }
  });
}

// ---------------------------------------------------------------- the globe's controls, applied at once
let pending = null;
const apply = (what) => { // sliders move fast: one rebuild per frame at most
  pending = pending === "relief" || what === "relief" ? "relief" : "cut";
  requestAnimationFrame(() => { if (!pending || !G.ready) return; const p = pending; pending = null; if (p === "relief") relief(); else cut(); });
};
const sliders = { ex: ["#g-ex", (v) => "×" + v, "relief"], cut: ["#g-cut", (v) => v + "°", "cut"], bearing: ["#g-bearing", (v) => v + "°", "cut"] };
for (const [key, [sel, show, what]] of Object.entries(sliders)) {
  const input = $(sel), out = $(sel + "-o"); input.value = G[key]; out.textContent = show(G[key]);
  input.addEventListener("input", () => { G[key] = +input.value; out.textContent = show(G[key]); store.set("g." + key, G[key]); apply(what); });
}
G.set = (key, v) => { // for the tour: move a control as if by hand
  G[key] = v; const [sel, show, what] = sliders[key]; $(sel).value = v; $(sel + "-o").textContent = show(v);
  if (G.ready) (what === "relief" ? relief : cut)();
};
const toggles = { terrace: "#g-terrace", spin: "#g-spin" };
for (const [key, sel] of Object.entries(toggles)) {
  const b = $(sel); b.setAttribute("aria-pressed", G[key]);
  b.onclick = () => { G[key] = !G[key]; b.setAttribute("aria-pressed", G[key]); if (key === "terrace") { store.set("g.terrace", G.terrace); if (G.ready) cut(); } };
}
G.setSpin = (on) => { G.spin = on; $("#g-spin").setAttribute("aria-pressed", on); };
})();
