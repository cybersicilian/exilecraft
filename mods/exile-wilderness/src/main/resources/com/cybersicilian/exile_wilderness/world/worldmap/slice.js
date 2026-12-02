// slice.js: the overworld's underground (`volume`) and the Slice tool. Two clicks on the map draw a segment; the panel
// shows the true-scale vertical section under it: cells by kind, tinted by the cave biome, the surface line over them.
// WM.cellColour and WM.cellName colour and name a volume cell the same way here and on the globe's cut faces.
(() => {
"use strict";
const { $, S, css, store, esc, signed, fmt } = WM;
const X = WM.slice = { on: false, a: null, b: null, hover: null, mark: null, geo: null, ex: store.get("slice.ex", 1), canvas: $("#slice-canvas"),
  isOpen: () => !$("#slice").hidden };
const base = document.createElement("canvas");
let PAL = null;

// ---------------------------------------------------------------- the volume: kinds in cells up from minY, cave biomes in bands
WM.on("load", async (M) => {
  end(); M.vol = null;
  const V = M.d.volume; $("#c-slice").hidden = !V;
  if (!V) return;
  const [cells, b] = await Promise.all([V.cell, V.biome].map(WM.inflate)), bio = new Uint16Array(b.buffer), n = V.size;
  M.vol = { ...V, topY: V.minY + V.cells * V.cellHeight,
    col: (x, z) => { const i = Math.round((x - V.origin) / V.step), j = Math.round((z - V.origin) / V.step); return i < 0 || j < 0 || i >= n || j >= n ? -1 : j * n + i; },
    kind: (col, y) => { const k = Math.floor((y - V.minY) / V.cellHeight); return col < 0 || k < 0 || k >= V.cells ? -1 : cells[col * V.cells + k]; },
    biome: (col, y) => col < 0 ? M.VOID : bio[col * V.bands + Math.min(V.bands - 1, Math.max(0, Math.floor((y - V.minY) / V.bandHeight)))] };
  palette();
});
function palette() {
  const V = WM.M && WM.M.vol; if (!V) return;
  const tok = (k) => (css("--k-" + k) ? WM.tok("--k-" + k) : null), stone = WM.tok("--k-stone");
  PAL = { names: V.kinds, air: WM.tok("--k-air"), stone, of: V.kinds.map((k) => tok(k) || stone), cache: new Map() };
}
matchMedia("(prefers-color-scheme: dark)").addEventListener("change", palette);
const kindName = (k) => (k < 0 ? "air" : PAL.names[k] || "stone");
function tint(kind, biome) { // a kind's colour, air and stone tinted by the cave biome; cached per pair
  const key = (kind + 1) * 65536 + biome; let c = PAL.cache.get(key);
  if (c) return c;
  const name = kindName(kind), M = WM.M, B = biome !== M.VOID ? M.bio[biome] : null;
  c = kind < 0 ? PAL.air : PAL.of[kind];
  if (name === "air") c = B ? WM.mix(PAL.air, B.nat, .42) : PAL.air;
  else if (name === "stone" && B) c = WM.mix(c, B.nat, .14);
  PAL.cache.set(key, c); return c;
}
WM.cellColour = (kind, biome, depth = .5) => { // depth: 0 at the bottom, 1 at the surface
  const c = tint(kind, biome), f = .76 + .3 * Math.min(1, Math.max(0, depth));
  return [c[0] * f, c[1] * f, c[2] * f];
};
WM.cellName = (kind, biome) => {
  const M = WM.M, B = biome !== M.VOID ? M.bio[biome] : null;
  return `<span><i class="sw" style="background:${WM.rgb(WM.cellColour(kind, biome))}"></i><b>${esc(kindName(kind))}</b>${B ? " · " + esc(B.name) : ""}</span>`;
};
const surface = (x, z) => { // the overworld's ground (h) and its top (the water's, over water)
  const p = WM.sampleWorld(x, z), M = WM.M; if (!p || M.biome[p.k] === M.VOID) return null;
  const h = M.height[p.k]; return { h, top: WM.isWater(M.bio[M.biome[p.k]]) ? Math.max(h, M.sea) : h };
};

// ---------------------------------------------------------------- the tool: two clicks, a panel, Esc ends it
const btn = $("#c-slice");
btn.onclick = () => (X.on ? end() : begin());
function begin() {
  if (!WM.M || !WM.M.vol) return;
  X.on = true; X.a = X.b = X.hover = X.mark = null; btn.setAttribute("aria-pressed", true); WM.canvas.classList.add("aim");
  $("#readout").innerHTML = "<span>Click where the section starts, then where it ends. Esc ends.</span>";
  WM.canvas.focus();
}
function end() {
  X.on = false; X.a = X.b = X.hover = X.mark = X.geo = null; btn.setAttribute("aria-pressed", false); WM.canvas.classList.remove("aim");
  $("#slice").hidden = true; $("#stage").classList.remove("slicing"); if (WM.M) WM.draw();
}
X.end = end;
$("#slice-close").onclick = end;
document.addEventListener("keydown", (e) => { if (e.key === "Escape" && X.on) { e.stopImmediatePropagation(); end(); } }, true);
WM.on("view", (v) => { if (v !== "map") end(); btn.hidden = v !== "map" || !(WM.M && WM.M.vol); });
WM.on("click", (p, at) => {
  if (!X.on) return false;
  const [gx, gy] = WM.unscreen(...at), w = { x: WM.toWorld(gx), z: WM.toWorld(gy) };
  if (!X.a || X.b) { X.a = w; X.b = null; X.hover = null; } else { X.b = w; open(); }
  WM.draw(); return true;
});
WM.on("move", (at) => {
  if (!X.on || !X.a || X.b) return;
  const [gx, gy] = WM.unscreen(...at); X.hover = { x: WM.toWorld(gx), z: WM.toWorld(gy) }; WM.draw();
});
WM.on("overlay", (ctx) => {
  if (!X.on || !X.a) return;
  const s = S.s, g = (p) => [WM.toGrid(p.x), WM.toGrid(p.z)], e = X.b || X.hover, pick = css("--pick"), halo = css("--map-halo");
  ctx.lineCap = "round";
  if (e) {
    ctx.beginPath(); ctx.moveTo(...g(X.a)); ctx.lineTo(...g(e));
    ctx.lineWidth = 5 / s; ctx.strokeStyle = halo; ctx.stroke(); ctx.lineWidth = 2.2 / s; ctx.strokeStyle = pick; ctx.stroke();
  }
  for (const p of [X.a, X.b]) if (p) { ctx.beginPath(); ctx.arc(...g(p), 4.5 / s, 0, Math.PI * 2); ctx.fillStyle = pick; ctx.fill(); ctx.lineWidth = 1.5 / s; ctx.strokeStyle = halo; ctx.stroke(); }
  if (X.mark) { ctx.beginPath(); ctx.arc(...g(X.mark), 6 / s, 0, Math.PI * 2); ctx.lineWidth = 2 / s; ctx.strokeStyle = halo; ctx.stroke(); }
});
function open() {
  const { a, b } = X, len = Math.hypot(b.x - a.x, b.z - a.z);
  $("#slice").hidden = false; $("#stage").classList.add("slicing");
  $("#slice-facts").textContent = `${fmt.format(Math.round(len))} blocks, x ${signed(a.x)} z ${signed(a.z)} to x ${signed(b.x)} z ${signed(b.z)}`;
  section();
}
for (const b of document.querySelectorAll("#slice [data-ex]")) b.onclick = () => { X.ex = +b.dataset.ex; store.set("slice.ex", X.ex); exButtons(); if (X.b) section(); };
const exButtons = () => { for (const b of document.querySelectorAll("#slice [data-ex]")) b.setAttribute("aria-pressed", +b.dataset.ex === X.ex); };
exButtons();
new ResizeObserver(() => { if (X.b && X.isOpen()) section(); }).observe(X.canvas);

// ---------------------------------------------------------------- the section: one pixel column per step along the line
function section() {
  const cv = X.canvas, dpr = devicePixelRatio || 1, w = cv.clientWidth, h = cv.clientHeight, M = WM.M, V = M.vol;
  if (!w || !h || !V) return;
  base.width = cv.width = Math.round(w * dpr); base.height = cv.height = Math.round(h * dpr);
  const cx = base.getContext("2d"), { a, b } = X, len = Math.max(1, Math.hypot(b.x - a.x, b.z - a.z)), minY = V.minY, maxY = V.topY;
  const pad = { l: 46, r: 14, t: 10, b: 22 }, pw = w - pad.l - pad.r, ph = h - pad.t - pad.b;
  const s = Math.min(pw / len, ph / ((maxY - minY) * X.ex)), sw = len * s, sh = (maxY - minY) * s * X.ex;
  const G = X.geo = { ox: pad.l, oy: pad.t + (ph - sh) / 2, s, sw, sh, len, minY, maxY };
  const along = (t) => ({ x: a.x + (b.x - a.x) * t, z: a.z + (b.z - a.z) * t });
  const W = Math.max(1, Math.round(sw * dpr)), H = Math.max(1, Math.round(sh * dpr)), img = cx.createImageData(W, H), o = img.data;
  for (let u = 0; u < W; u++) {
    const p = along((u + .5) / W), col = V.col(p.x, p.z), sf = surface(p.x, p.z);
    for (let v = 0; v < H; v++) {
      const y = maxY - (v + .5) / H * (maxY - minY), q = (v * W + u) * 4, k = V.kind(col, y);
      if (col < 0 || (kindName(k) === "air" && (!sf || y > sf.h))) continue; // the sky (and past the land) stays clear
      const c = WM.cellColour(k, V.biome(col, y), sf ? (y - minY) / Math.max(1, sf.top - minY) : .5);
      o[q] = c[0]; o[q + 1] = c[1]; o[q + 2] = c[2]; o[q + 3] = 255;
    }
  }
  cx.putImageData(img, Math.round(G.ox * dpr), Math.round(G.oy * dpr));
  cx.setTransform(dpr, 0, 0, dpr, 0, 0);
  const yPx = (y) => G.oy + (maxY - y) / (maxY - minY) * sh, ink = css("--ink"), muted = css("--muted"), line = css("--line");
  cx.beginPath(); cx.setLineDash([4, 3]); cx.moveTo(G.ox, yPx(M.sea)); cx.lineTo(G.ox + sw, yPx(M.sea)); cx.strokeStyle = css("--k-water"); cx.lineWidth = 1; cx.stroke(); cx.setLineDash([]);
  cx.beginPath(); let pen = false;
  for (let u = 0; u <= sw; u += 1) {
    const p = along(u / sw), sf = surface(p.x, p.z);
    if (!sf) { pen = false; continue; }
    const yy = yPx(sf.h); if (pen) cx.lineTo(G.ox + u, yy); else cx.moveTo(G.ox + u, yy); pen = true;
  }
  cx.strokeStyle = ink; cx.lineWidth = 1.5; cx.stroke();
  cx.font = `10.5px ${css("--f-data")}`; cx.fillStyle = muted; cx.strokeStyle = line; cx.lineWidth = 1;
  cx.strokeRect(G.ox - .5, G.oy - .5, sw + 1, sh + 1);
  const ystep = nice((maxY - minY) / Math.max(1, sh / 28)); cx.textAlign = "right"; cx.textBaseline = "middle";
  for (let y = Math.ceil(minY / ystep) * ystep + 0; y <= maxY; y += ystep) { cx.fillText(fmt.format(y), G.ox - 6, yPx(y)); cx.beginPath(); cx.moveTo(G.ox - 3, yPx(y)); cx.lineTo(G.ox, yPx(y)); cx.stroke(); }
  const xstep = nice(len / Math.max(1, sw / 90)); cx.textAlign = "center"; cx.textBaseline = "top";
  for (let d = 0; d <= len; d += xstep) { const xx = G.ox + d * s; cx.fillText(fmt.format(d), xx, G.oy + sh + 5); cx.beginPath(); cx.moveTo(xx, G.oy + sh); cx.lineTo(xx, G.oy + sh + 3); cx.stroke(); }
  show();
}
function nice(v) { const p = 10 ** Math.floor(Math.log10(v)); return [1, 2, 5, 10].map((m) => m * p).find((n) => n >= v) || p * 10; }
function show() { // the base section with the pointer's crosshair
  const cv = X.canvas, cx = cv.getContext("2d"), G = X.geo, dpr = devicePixelRatio || 1;
  cx.setTransform(1, 0, 0, 1, 0, 0); cx.clearRect(0, 0, cv.width, cv.height); cx.drawImage(base, 0, 0);
  if (!G || !X.hit) return;
  cx.setTransform(dpr, 0, 0, dpr, 0, 0); cx.strokeStyle = css("--pick"); cx.lineWidth = 1;
  cx.beginPath(); cx.moveTo(X.hit[0], G.oy); cx.lineTo(X.hit[0], G.oy + G.sh); cx.moveTo(G.ox, X.hit[1]); cx.lineTo(G.ox + G.sw, X.hit[1]); cx.stroke();
}
X.canvas.addEventListener("pointermove", (e) => {
  const G = X.geo, V = WM.M && WM.M.vol; if (!G || !V) return;
  const r = X.canvas.getBoundingClientRect(), px = e.clientX - r.left, py = e.clientY - r.top;
  const dist = (px - G.ox) / G.s, y = G.maxY - (py - G.oy) / (G.s * X.ex);
  if (dist < 0 || dist > G.len || y < G.minY || y > G.maxY) { leave(); return; }
  const t = dist / G.len, x = X.a.x + (X.b.x - X.a.x) * t, z = X.a.z + (X.b.z - X.a.z) * t, col = V.col(x, z), k = V.kind(col, y), sf = surface(x, z);
  const sky = kindName(k) === "air" && (!sf || y > sf.h);
  $("#slice-read").innerHTML = `${fmt.format(Math.round(dist))} along · x ${signed(x)} · z ${signed(z)} · y ${signed(y)} · `
    + (col < 0 ? "past the land" : sky ? "<b>sky</b>" : WM.cellName(k, V.biome(col, y)).replace(/<\/?span>/g, ""));
  X.hit = [px, py]; X.mark = { x, z }; show(); WM.draw();
});
const leave = () => { $("#slice-read").textContent = "Point at the section"; X.hit = null; X.mark = null; show(); WM.draw(); };
X.canvas.addEventListener("pointerleave", leave);
})();
