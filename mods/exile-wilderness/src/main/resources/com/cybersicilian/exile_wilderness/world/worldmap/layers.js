// layers.js: the map's layers past the land itself. Places (settlements, landmarks, structures, towns) from `places`;
// holdings (duchies and kingdoms, drawn by merging their regions' cells) from `holdings`, once Realms 2 writes them.
// Each adds its chips, its ledger tab and what it draws; with no data the chips and the tab stay hidden.
(() => {
"use strict";
const { $, S, esc, fmt, fmt1, cap, css, store } = WM;
const CHIP = { settlement: "settlements", town: "settlements", landmark: "landmarks", structure: "structures" };
const NONE = 65534;
S.mod = store.get("mod", "");
S.place = null;
let places = [], ranked = [], H = null;
const RANK = { town: 0, settlement: 1, landmark: 2, structure: 3 }; // who keeps a crowded spot

// ---------------------------------------------------------------- places: the sites as the generator places them, and the towns
WM.on("load", async (M) => {
  places = []; S.place = null;
  const P = M.d.places;
  if (P) {
    for (const t of P.towns || []) places.push({ name: t.name, layer: "town", mod: "", id: "", x: t.x, z: t.z, tier: t.tier, population: t.population });
    const at = Array.isArray(P.at) ? P.at : new Int32Array((await WM.inflate(P.at)).buffer);
    for (let n = 0; n + 2 < at.length; n += 3) {
      const K = P.kinds[at[n + 2]];
      if (K) places.push({ name: K.name, layer: K.layer, mod: K.mod, id: K.id, x: at[n], z: at[n + 1] });
    }
  }
  places.forEach((p, i) => { p.i = i; p.r = Math.hypot(p.x, p.z); });
  M.places = places;
  ranked = places.slice().sort((a, b) => RANK[a.layer] - RANK[b.layer] || a.i - b.i);
  for (const chip of new Set(Object.values(CHIP))) $("#l-" + chip).hidden = !places.some((p) => CHIP[p.layer] === chip);
  const mods = [...new Set(places.filter((p) => p.layer === "structure").map((p) => p.mod))].sort(), sel = $("#l-mod");
  sel.hidden = mods.length < 2;
  sel.innerHTML = '<option value="">All mods</option>' + mods.map((m) => `<option value="${esc(m)}">${esc(m)}</option>`).join("");
  if (!mods.includes(S.mod)) S.mod = "";
  sel.value = S.mod;
  $("#t-places").hidden = !places.length;
  holdings(M);
});
$("#l-mod").addEventListener("change", (e) => { S.mod = e.target.value; store.set("mod", S.mod); WM.draw(); });
const visible = (p) => S.layers[CHIP[p.layer]] && (p.layer !== "structure" || !S.mod || p.mod === S.mod);
const colour = (layer) => css("--site-" + layer);

function symbol(ctx, layer, x, y, r) {
  ctx.beginPath();
  if (layer === "landmark") { ctx.moveTo(x, y - r * 1.25); ctx.lineTo(x + r * 1.1, y); ctx.lineTo(x, y + r * 1.25); ctx.lineTo(x - r * 1.1, y); ctx.closePath(); }
  else if (layer === "structure") ctx.rect(x - r * .9, y - r * .9, r * 1.8, r * 1.8);
  else ctx.arc(x, y, layer === "town" ? r * 1.45 : r, 0, Math.PI * 2);
  ctx.stroke(); ctx.fill();
  if (layer === "town") { ctx.fillStyle = css("--map-halo"); ctx.beginPath(); ctx.arc(x, y, r * .55, 0, Math.PI * 2); ctx.fill(); }
}
let spots = [];
// The symbols, under the region names. A crowd thins out: one symbol to each spot of the screen, the highest rank first
// (towns, settlements, landmarks, structures), so a whole world's tens of thousands of sites don't bury the land, and
// zooming in brings the rest back. The spots are fixed to the map, not the screen, so panning doesn't reshuffle them.
WM.on("labels:under", (L) => {
  spots = [];
  if (!places.length) return;
  const bpp = WM.M.step / S.s, r = bpp > 40 ? 2.2 : bpp > 12 ? 3 : 4, ctx = L.ctx, cell = 22, taken = new Set(), kept = [];
  for (const p of ranked) {
    if (!visible(p)) continue;
    const gx = WM.toGrid(p.x), gy = WM.toGrid(p.z), [x, y] = WM.screen(gx, gy); if (!L.inView(x, y)) continue;
    const spot = Math.floor(gx * S.s / cell) * 1e6 + Math.floor(gy * S.s / cell); if (taken.has(spot)) continue;
    taken.add(spot); kept.push([p, x, y]);
  }
  for (let n = kept.length - 1; n >= 0; n--) { // towns last, on top
    const [p, x, y] = kept[n];
    ctx.lineWidth = 1.5; ctx.strokeStyle = L.halo; ctx.fillStyle = colour(p.layer); symbol(ctx, p.layer, x, y, r);
    spots.push(kept[n]);
  }
});
WM.on("labels", (L) => { // their names, and the place chosen in the ledger
  if (!places.length) return;
  const bpp = WM.M.step / S.s, r = bpp > 40 ? 2.2 : bpp > 12 ? 3 : 4, ctx = L.ctx, font = css("--f-ui");
  for (let n = spots.length - 1; n >= 0; n--) {
    const [p, x, y] = spots[n];
    if (p.layer === "town" ? bpp < 30 : bpp < 5) L.text(p.name, x + r + 5, y, p.layer === "town" ? `600 12px ${font}` : `400 11px ${font}`, L.ink, L.halo, L.boxes, "left");
  }
  if (S.place != null && places[S.place]) {
    const p = places[S.place], [x, y] = WM.screen(WM.toGrid(p.x), WM.toGrid(p.z));
    ctx.lineWidth = 2.5; ctx.strokeStyle = css("--pick"); ctx.beginPath(); ctx.arc(x, y, r + 7, 0, Math.PI * 2); ctx.stroke();
  }
});
WM.on("readout", (p) => { // the nearest visible place under the pointer
  if (!places.length || WM.view !== "map" || !p) return "";
  const [sx, sy] = WM.screen(WM.toGrid(p.x), WM.toGrid(p.z));
  let best = null, bd = 81;
  for (const q of places) {
    if (!visible(q)) continue;
    const [x, y] = WM.screen(WM.toGrid(q.x), WM.toGrid(q.z)), d = (x - sx) ** 2 + (y - sy) ** 2;
    if (d < bd) { bd = d; best = q; }
  }
  return best ? `<span><i class="sym ${best.layer}"></i><b>${esc(best.name)}</b> · ${placeKind(best)}</span>` : "";
});
const placeKind = (p) => p.layer === "town" ? `town, tier ${p.tier}, ${fmt.format(p.population)} people` : `${p.layer} · ${esc(p.mod)}`;
WM.flyTo = (x, z) => { // the map (or the globe) to a world point
  if (WM.view === "globe") { WM.globe.face(x, z); return Promise.resolve(); }
  const M = WM.M; return WM.go(WM.toGrid(x), WM.toGrid(z), Math.max(WM.S.s, M.step / 3), true, 700);
};
WM.tabs.places = { cols: [["name", "Place"], ["layer", "Layer"], ["mod", "Mod"], ["r", "Out", "n"]], sort: { key: "layer", dir: -1 },
  rows: () => places.map((p) => ({ ...p, type: "place", find: `${p.name} ${p.layer} ${p.mod} ${p.id}` })),
  cell: (r, key) => key === "name" ? `<i class="sym ${r.layer}"></i>${esc(r.name)}<small>x ${WM.signed(r.x)} · z ${WM.signed(r.z)}</small>`
    : key === "layer" ? (r.layer === "town" ? `Town<small>tier ${r.tier} · ${fmt.format(r.population)}</small>` : cap(r.layer))
    : key === "mod" ? esc(r.mod || "—") : key === "r" ? fmt.format(Math.round(r.r)) : esc(r[key]),
  selected: (r) => S.place === r.i,
  choose: (i) => { S.place = S.place === i ? null : i; WM.ledger(); WM.draw(); if (S.place != null) WM.flyTo(places[i].x, places[i].z); } };

// ---------------------------------------------------------------- names: lands and islands, rivers and lakes (#1602)
let lands = [], waters = [];
WM.on("load", (M) => {
  lands = M.d.names?.lands || []; waters = M.d.names?.waters || [];
  $("#l-lands").hidden = !lands.length; $("#l-waters").hidden = !waters.length;
});
WM.on("labels:under", (L) => { // largest first, each once it spans enough of the screen to carry its name
  const bpp = WM.M.step / S.s, f = css("--f-map");
  const put = (list, minPx, font, ink) => {
    for (const o of list) {
      if (Math.sqrt(o.km2) * 1000 / bpp < minPx) continue;
      const [x, y] = WM.screen(WM.toGrid(o.x), WM.toGrid(o.z));
      if (L.inView(x, y)) L.text(o.name, x, y, font, ink, L.halo, L.boxes);
    }
  };
  if (S.layers.lands) put(lands, 70, `italic 600 13px ${f}`, L.ink);
  if (S.layers.waters) put(waters, 18, `italic 500 12px ${f}`, css("--water-ink"));
});

// ---------------------------------------------------------------- holdings: duchies of baronies (regions), kingdoms of duchies
function holdings(M) {
  const h = M.d.holdings, dl = h?.duchies || [], kl = h?.kingdoms || [];
  H = null;
  $("#l-duchies").hidden = !dl.length; $("#l-kingdoms").hidden = !kl.length; $("#t-kingdoms").hidden = !dl.length && !kl.length;
  if (!dl.length && !kl.length) return;
  const { N, VOID, region, biome } = M, cells = N * N;
  const ofReg = new Uint16Array(M.reg.length).fill(NONE), ofDuchy = new Uint16Array(dl.length).fill(NONE);
  dl.forEach((d, i) => (d.baronies || []).forEach((r) => { if (r >= 0 && r < ofReg.length) ofReg[r] = i; }));
  kl.forEach((k, i) => (k.duchies || []).forEach((d) => { if (d >= 0 && d < ofDuchy.length) ofDuchy[d] = i; }));
  const cellD = new Uint16Array(cells), cellK = new Uint16Array(cells);
  for (let k = 0; k < cells; k++) {
    if (biome[k] === VOID) { cellD[k] = cellK[k] = VOID; continue; }
    const r = region[k], d = r === VOID ? NONE : ofReg[r];
    cellD[k] = d; cellK[k] = d === NONE ? NONE : ofDuchy[d];
  }
  const skip = (a, b) => a !== b && a !== VOID && b !== VOID;
  H = { cellD, cellK, dPath: WM.outline((k) => cellD[k], skip), kPath: kl.length ? WM.outline((k) => cellK[k], skip) : null,
    duchies: dl.map((d, i) => ({ ...d, i, kingdom: ofDuchy[i] })), kingdoms: kl.map((k, i) => ({ ...k, i })) };
  parts(M, cellD, H.duchies); parts(M, cellK, H.kingdoms);
  const box = (list) => (i) => list[i].box.map((v, k) => v + (k > 1 ? 1 : 0));
  WM.picks.duchy = { tab: "kingdoms", test: (k, i) => cellD[k] === i, name: (i) => H.duchies[i].name, box: box(H.duchies) };
  WM.picks.kingdom = { tab: "kingdoms", test: (k, i) => cellK[k] === i, name: (i) => H.kingdoms[i].name, box: box(H.kingdoms) };
}
// Each holding's area, box and the point to letter it: the cell nearest the middle of its largest connected part.
function parts(M, id, list) {
  const { N } = M, cells = N * N, comp = new Int32Array(cells).fill(-1), queue = new Int32Array(cells), sizes = [], sums = [];
  for (const o of list) { o.n = 0; o.box = [1e9, 1e9, -1e9, -1e9]; o.best = -1; }
  for (let s = 0; s < cells; s++) {
    const v = id[s]; if (comp[s] >= 0 || v >= list.length) continue;
    const c = sizes.length; let head = 0, tail = 0, n = 0, si = 0, sj = 0; queue[tail++] = s; comp[s] = c;
    const o = list[v], b = o.box;
    while (head < tail) {
      const k = queue[head++], i = k % N, j = (k - i) / N; n++; si += i; sj += j;
      if (i < b[0]) b[0] = i; if (j < b[1]) b[1] = j; if (i > b[2]) b[2] = i; if (j > b[3]) b[3] = j;
      for (const q of [i > 0 ? k - 1 : -1, i < N - 1 ? k + 1 : -1, j > 0 ? k - N : -1, j < N - 1 ? k + N : -1]) {
        if (q >= 0 && comp[q] < 0 && id[q] === v) { comp[q] = c; queue[tail++] = q; }
      }
    }
    sizes.push(n); sums.push([si / n, sj / n]); o.n += n;
    if (o.best < 0 || n > sizes[o.best]) o.best = c;
  }
  const near = list.map(() => [1e18, 0, 0]);
  for (let k = 0; k < cells; k++) {
    const v = id[k]; if (v >= list.length || comp[k] !== list[v].best) continue;
    const i = k % N, j = (k - i) / N, [ci, cj] = sums[comp[k]], d = (i - ci) ** 2 + (j - cj) ** 2;
    if (d < near[v][0]) near[v] = [d, i + .5, j + .5];
  }
  list.forEach((o, v) => { o.at = o.best >= 0 ? [near[v][1], near[v][2]] : null; o.part = o.best >= 0 ? sizes[o.best] : 0; });
}
WM.on("overlay", (ctx) => {
  if (!H) return; const s = S.s;
  if (S.layers.duchies) { ctx.setLineDash([5 / s, 3.5 / s]); ctx.lineWidth = 1.6 / s; ctx.strokeStyle = css("--edge-duchy"); ctx.stroke(H.dPath); ctx.setLineDash([]); }
  if (S.layers.kingdoms && H.kPath) {
    ctx.lineWidth = 5 / s; ctx.strokeStyle = css("--edge-kingdom-case"); ctx.stroke(H.kPath);
    ctx.lineWidth = 2.2 / s; ctx.strokeStyle = css("--edge-kingdom"); ctx.stroke(H.kPath);
  }
});
WM.on("labels:under", (L) => {
  if (!H) return;
  const f = css("--f-map"), ink = css("--edge-kingdom");
  const put = (o, minSpan, font, str, fill) => {
    if (!o.at || Math.sqrt(o.part) * S.s < minSpan) return;
    const [x, y] = WM.screen(o.at[0], o.at[1]); if (L.inView(x, y)) L.text(str, x, y, font, fill, L.halo, L.boxes);
  };
  if (S.layers.kingdoms) for (const k of H.kingdoms) put(k, 90, `700 15px ${f}`, k.name.toUpperCase().split("").join(" "), ink);
  if (S.layers.duchies) for (const d of H.duchies) put(d, 140, `italic 500 13px ${f}`, d.name, ink);
});
WM.tabs.kingdoms = { cols: [["name", "Holding"], ["kind", "Kind"], ["holder", "Holder"], ["parts", "Parts", "n"], ["area", "Area km²", "n"]], sort: { key: "area", dir: -1 },
  rows: () => !H ? [] : H.kingdoms.map((k) => ({ i: k.i, type: "kingdom", name: k.name, kind: "Kingdom", of: "", holder: k.holder || "—", parts: (k.duchies || []).length, area: WM.km2(k.n),
    find: `${k.name} kingdom ${k.holder || ""}` })).concat(H.duchies.map((d) => {
    const K = H.kingdoms[d.kingdom]; return { i: d.i, type: "duchy", name: d.name, kind: "Duchy", of: K ? K.name : "no kingdom", holder: d.holder || "—",
      parts: (d.baronies || []).length, area: WM.km2(d.n), find: `${d.name} duchy ${d.holder || ""} ${K ? K.name : ""}` };
  })),
  cell: (r, key) => key === "name" ? `${esc(r.name)}${r.of ? `<small>${esc(r.of)}</small>` : ""}` : key === "area" ? fmt1.format(r.area) : esc(r[key]) };
})();
