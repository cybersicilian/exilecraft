/* Starfall Wiki: page pieces, views, search, rail, router and boot. */
/* ------------------------------------------------ pieces */
const HAND_ST = { "Knapping": "guide-knapping", "Clay forming": "guide-clay-forming", "Pit kiln": "guide-pit-kiln", "Crucible": "guide-casting", "Clay mould": "guide-casting" };
function stationLink(name) {
  if (HAND_ST[name] && BYSLUG.get(HAND_ST[name])) return `<a href="#${HAND_ST[name]}">${esc(name)}</a><div class="sub">By hand</div>`;
 BYTITLE.get(String(name).toLowerCase()) || BYTITLE.get(String(name).replace(/^(Oritech|Create|Core) /, "").toLowerCase());
  return p ? `<a href="#${p.s}">${esc(name)}</a>` : esc(name);
}
function uiSlot(s, big) {
  // one slot of a crafting UI: sprite, count, hover name, link, and cycling for tags
  if (!s) return `<span class="slot${big ? " big" : ""}"></span>`;
  if (s.fl) { const n = W.fluids[s.fl] || s.fl; return `<span title="${esc(n)}${s.n ? " · " + esc(s.n) + " mB" : ""}">${fluidSlot(s.fl, s.n, big ? "big" : "")}</span>`; }
  const mem = s.o || [];
  const inf = mem[0] ? itemInfo(mem[0]) : { t: s.tag || "?", k: "item" };
  const id = "g" + Math.random().toString(36).slice(2, 9);
  if (mem.length > 1) cyclers.push({ id, mem, i: 0 });
  const label = s.tag ? `Any ${tagName(s.tag)}` : inf.t;
  const inner = slotHTML(inf.sp, inf.t, inf.k, s.n, big ? "big" : "");
  return inf.s && mem.length === 1 ? `<a class="gs" id="${id}" href="#${inf.s}" title="${esc(label)}">${inner}</a>` : `<span class="gs il" id="${id}" title="${esc(label)}">${inner}</span>`;
}
function knapGrid(pat, big) {
  const cells = pat.join("").split("").map(c => `<i class="${c === "#" ? "k" : "x"}"></i>`).join("");
  return `<div class="knap${big ? " big" : ""}" role="img" aria-label="Knapping pattern">${cells}</div>`;
}
function clayCanvas(layers, size = 132) {
  const id = "v" + Math.random().toString(36).slice(2, 9);
  queueMicrotask(() => { const c = document.getElementById(id); if (c) drawVoxels(c, layers); });
  return `<canvas class="vox" id="${id}" width="${size * 2}" height="${size * 2}" style="width:${size}px;height:${size}px" role="img" aria-label="Clay shape, ${layers.length} layers"></canvas>`;
}
function drawVoxels(c, layers, col = ["#b9bdcc", "#9095a8", "#767b8f"]) {
  const x = c.getContext("2d"), H = layers.length, D = layers[0].length, Wd = layers[0][0].length;
  const filled = (l, z, xx) => l >= 0 && l < H && z >= 0 && z < D && xx >= 0 && xx < Wd && layers[l][z][xx] === "#";
  const s = Math.min(c.width / (Wd + D), c.height / ((Wd + D) / 2 + H) ) * .98;
  const ox = c.width / 2, oy = (c.height - ((Wd + D) / 2 + H) * s) / 2 + H * s;
  const P = (xx, y, z) => [ox + (xx - z) * s, oy + (xx + z) * s / 2 - y * s];
  const poly = (pts, fill) => { x.beginPath(); pts.forEach(([a, b], i) => i ? x.lineTo(a, b) : x.moveTo(a, b)); x.closePath(); x.fillStyle = fill; x.fill(); x.strokeStyle = "rgba(40,36,50,.35)"; x.lineWidth = 1; x.stroke(); };
  for (let l = 0; l < H; l++) for (let sum = 0; sum <= Wd + D - 2; sum++) for (let xx = 0; xx < Wd; xx++) {
    const z = sum - xx; if (z < 0 || z >= D || !filled(l, z, xx)) continue;
    if (!filled(l + 1, z, xx)) poly([P(xx, l + 1, z), P(xx + 1, l + 1, z), P(xx + 1, l + 1, z + 1), P(xx, l + 1, z + 1)], col[0]);
    if (!filled(l, z + 1, xx)) poly([P(xx, l + 1, z + 1), P(xx + 1, l + 1, z + 1), P(xx + 1, l, z + 1), P(xx, l, z + 1)], col[1]);
    if (!filled(l, z, xx + 1)) poly([P(xx + 1, l + 1, z), P(xx + 1, l + 1, z + 1), P(xx + 1, l, z + 1), P(xx + 1, l, z)], col[2]);
  }
}
function craftUI(r) {
  const outs = r.out.map(o => uiSlot(o, true)).join("");
  const arrow = `<span class="arrow" aria-hidden="true"></span>`;
  const mat = r.out[0] && r.out[0].mat ? `<div class="sub">${esc(r.out[0].mat)}</div>` : "";
  if (r.kn) return `<div class="cui">${uiSlot(r.in[0])}${knapGrid(r.kn)}${arrow}<div class="couts">${outs}</div></div>`;
  if (r.cl) return `<div class="cui">${uiSlot(r.in[0])}${clayCanvas(r.cl, 96)}${arrow}<div class="couts">${outs}</div></div><div class="sub">${r.cl.length} layers, built bottom first</div>`;
  if (r.fuel) return `<div class="cui"><div class="cins">${r.in.map(x => uiSlot(x)).join("")}</div><span class="flame" aria-hidden="true"></span>${arrow}<div class="couts">${outs}</div></div><div class="sub">Needs ${Number(r.fuel).toLocaleString()} fuel energy</div>`;
  if (mat) return `<div class="cui"><div class="cins">${r.in.map(x => uiSlot(x)).join("")}</div>${arrow}<div class="couts">${outs}</div></div>${mat}`;

  if (r.g) {
    const h = r.g.length, w = Math.max(...r.g.map(row => row.length));
    const isTable = /crafting grid/i.test(r.st);
    const W2 = isTable ? Math.max(3, w) : w, H2 = isTable ? Math.max(3, h) : h;
    let cells = "";
    for (let y = 0; y < H2; y++) for (let x = 0; x < W2; x++) cells += uiSlot(r.g[y] && r.g[y][x]);
    return `<div class="cui"><div class="cgrid" style="grid-template-columns:repeat(${W2}, 36px)">${cells}</div>${arrow}<div class="couts">${outs}</div></div>`;
  }
  const shapeless = /crafting_shapeless/.test(r.ty);
  const ins = r.in.map(s => uiSlot(s)).join("");
  return `<div class="cui"><div class="cins">${ins}</div>${arrow}<div class="couts">${outs}</div></div>${shapeless ? `<div class="sub">Shapeless: any arrangement</div>` : ""}`;
}
function recipeTable(ids, title) {
  if (!ids || !ids.length) return "";
  const rows = ids.slice(0, 120).map(i => {
    const r = W.recipes[i];
    const outs = r.out.map(slotFor).join("<br>");
    const names = `<div class="ings">${r.in.map(slotFor).join("")}</div>`;
    return `<tr><td>${outs}</td><td>${craftUI(r)}<details class="rg"><summary>Ingredients</summary>${names}</details></td><td class="st">${stationLink(r.st)}${r.time ? `<div class="sub">${esc(r.time)}${/[a-z]$/.test(r.time) ? "" : " ticks"}</div>` : ""}</td></tr>`;
  }).join("");
  const more = ids.length > 120 ? `<p class="note">Showing 120 of ${ids.length} recipes.</p>` : "";
  return `<h2>${esc(title)}</h2><div class="tw"><table class="wt recipes"><thead><tr><th>Result</th><th>Recipe</th><th>Station</th></tr></thead><tbody>${rows}</tbody></table></div>${more}`;
}
function dropsTable(dr, title = "Drops") {
  if (!dr || !dr.length) return "";
  const rows = dr.map(d => `<tr><td>${itemLink(d.id)}</td><td class="num">${esc(d.n)}</td><td><div style="display:flex;gap:8px;align-items:center"><div class="bar"><i style="width:${Math.min(100, d.p * 100)}%"></i></div><span class="num">${(d.p * 100).toFixed(d.p < .1 ? 1 : 0)}%</span></div></td><td class="num">${esc(d.r)}</td></tr>`).join("");
  return `<h2>${esc(title)}</h2><div class="tw"><table class="wt"><thead><tr><th>Item</th><th>Quantity</th><th>Chance per roll</th><th>Rolls</th></tr></thead><tbody>${rows}</tbody></table></div>`;
}
function infobox(p) {
  const rows = [];
  const grp = t => rows.push(`<tr><td colspan="2" class="grp">${esc(t)}</td></tr>`);
  const row = (k, v) => v !== undefined && v !== null && v !== "" && rows.push(`<tr><th>${esc(k)}</th><td>${v}</td></tr>`);
  let img = "";
  if (p.art) img = `<figure><img alt="${esc(p.t)} concept art" src="${SP["art:" + p.art.src]}"><figcaption>${esc(p.art.cap)}</figcaption></figure>`;
  else img = slotHTML(p.sp, p.t, p.k);
  if (p.art && p.sp) img += `<div style="margin-top:8px">${slotHTML(p.sp, p.t, p.k)}</div>`;
  grp("Details");
  row("Type", esc(p.sub ? `${ONE[p.k] || p.k} · ${p.sub}` : (ONE[p.k] || p.k)));
  if (p.m && W.mods[p.m]) row("Mod", modLink(p.m));
  if (p.a !== undefined && p.a !== null && p.k !== "act") row("Act", actLink(p.a));
  if (p.mk && W.elements) row("Elements", makeupChips(p.mk));
  for (const [k, v] of p.ib || []) if (!(k === "Act" && p.a !== undefined)) row(k, v);
  if (p.food) {
    grp("Nutrition");
    const f = p.food;
    row("Calories", `<b>${esc(f.calories)}</b> kcal`);
    row("Carbs · protein · fat", `${esc(f.carbs)} · ${esc(f.protein)} · ${esc(f.fat)}`);
    row("Vitamins", esc(f.vitamins));
    row("Tier", esc(cap(f.tier)));
    row("Group", esc(cap(f.group)));
  }
  if (p.ore) {
    grp("Generation");
    row("Height", `Y ${esc(p.ore.min_y)} to ${esc(p.ore.max_y)}`);
    row("Vein size", esc(p.ore.size));
    row("Veins per chunk", esc(p.ore.count));
  }
  if (p.biome) {
    grp("Climate");
    const b = p.biome;
    if (b.temp !== undefined) row("Temperature", esc(b.temp));
    if (b.rain !== undefined) row("Downfall", esc(b.rain));
    const sw = ["sky", "fog", "water", "grass", "foliage"].filter(k => b[k] !== undefined && b[k] !== null)
      .map(k => `<span class="sw" title="${k}" style="background:#${Number(b[k]).toString(16).padStart(6, "0")}"></span>`).join("");
    if (sw) row("Colours", `<span class="swatches">${sw}</span>`);
  }
  if (p.mxp) { grp("Exile Core"); for (const [k, v] of Object.entries(p.mxp)) row(cap(k) + " XP", esc(v)); }
  if (p.led) {
    const L = p.led;
    grp("Progression");
    if (L.gate) row("How to get", esc(L.gate));
    if (L.station) row("Made at", L.station);
    if (L.skill) { const sp = BYTITLE.get(L.skill.toLowerCase()); row("Requires", `${sp ? `<a href="#${sp.s}">${esc(sp.t)}</a>` : esc(L.skill)}${L.level ? ` <span class="lv">${esc(L.level)}</span>` : ""}`); }
    if (L.replaced_by) row("Replaced by", itemLink(L.replaced_by));
  }
  const id = p.id ? `<div class="id">${esc(p.id)}</div>` : "";
  return `<aside class="ib"><div class="ib-h">${esc(p.t)}</div><div class="ib-img">${img}</div><table>${rows.join("")}</table>${id}</aside>`;
}
const cap = s => s ? String(s)[0].toUpperCase() + String(s).slice(1) : "";
function actLink(a) { const p = BYSLUG.get(actSlug(a)); return p ? `<a href="#${p.s}">Act ${esc(a)}: ${esc(W.acts[a] || "")}</a>` : `Act ${esc(a)}`; }
function actSlug(a) { const p = PAGES.find(x => x.k === "act" && x.a == a); return p ? p.s : ""; }
function modLink(m) { const p = PAGES.find(x => x.k === "mod" && x.m === m); return p ? `<a href="#${p.s}">${esc(W.mods[m])}</a>` : esc(W.mods[m] || m); }
function navbox(key, curSlug) {
  const n = W.navs[key]; if (!n || !n.g.length) return "";
  const rows = n.g.filter(g => g[1].length).map(([lab, items]) => `<div class="nb-row"><b>${esc(lab)}</b><div>${items.map(([s, t]) => `<a href="#${s}"${s === curSlug ? ' class="cur"' : ""}>${esc(t)}</a>`).join("")}</div></div>`).join("");
  return `<details class="navbox" open><summary>${esc(n.t)}</summary>${rows}</details>`;
}
function navsFor(p) {
  const keys = [];
  if (p.nav) keys.push(p.nav);
  if (p.k === "skill") keys.push(p.s, "skills");
  if (p.k === "perk" && p.skill) keys.push(p.skill, "skills");
  if (p.k === "boss") keys.push("bosses");
  if (p.k === "npc") keys.push("npcs");
  if (p.k === "biome") keys.push("biomes");
  if (p.k === "material") keys.push("materials");
  if (p.k === "food") keys.push("food");
  if (p.k === "species") keys.push("species");
  if (p.k === "feat" || p.k === "background") keys.push("feats");
  if (p.m && W.navs["mod-" + p.m] && ["item", "block", "mob", "boss"].includes(p.k)) keys.push("mod-" + p.m);
  return [...new Set(keys)].map(k => navbox(k, p.s)).join("");
}
function cards(list, sub) {
  return `<div class="cards">${list.map(p => `<a class="card" href="#${p.s}">${slotHTML(p.sp, p.t, p.k)}<span>${esc(p.t)}${sub ? `<small>${esc(sub(p))}</small>` : ""}</span></a>`).join("")}</div>`;
}
const pageSub = p => [ONE[p.k], p.sub && p.k !== "item" ? p.sub : null, p.a !== undefined && p.a !== null ? "Act " + p.a : null].filter(Boolean).join(" · ");

/* ------------------------------------------------ views */
function viewPage(p) {
  let h = `<div class="crumbs"><a href="#main">Starfall Wiki</a> › <a href="#${catSlug(TYPE[p.k] || p.k)}">${esc(TYPE[p.k] || p.k)}</a>${p.m && W.mods[p.m] ? ` › ${modLink(p.m)}` : ""}</div>`;
  h += `<h1>${esc(p.t)}</h1><div class="body">`;
  if (p.cut) h += `<p class="cutnote">This is cut from the pack by the progression ledger${p.led && p.led.replaced_by ? `; use ${/^[a-z0-9_]+:/.test(p.led.replaced_by) ? itemLink(p.led.replaced_by) : esc(p.led.replaced_by)} instead` : ""}.</p>`;
  if (p.k !== "guide") h += infobox(p);
  h += p.d || "";
  if (p.q && p.q.length) h += "";
  for (const [hd, b] of p.sec || []) h += `<h2>${esc(hd)}</h2>${b}`;
  if (p.k === "act") h += actContents(p);
  if (p.k === "mod") h += modContents(p);
  if (p.k === "biome" || p.k === "boss") { const mobs = (p.mobs || []).map(s => BYSLUG.get(s)).filter(Boolean); if (mobs.length) h += `<h2>Inhabitants</h2>${cards(mobs, pageSub)}`; }
  if (p.hab && p.hab.length) h += `<h2>Found in</h2>${cards(p.hab.map(s => BYSLUG.get(s)).filter(Boolean), pageSub)}`;
  h += dropsTable(p.dr, p.k === "chest" ? "Contents" : p.k === "block" ? "Drops when mined" : "Drops");
  if (p.fr && p.fr.length) {
    const groups = {};
    for (const [how, s] of p.fr) (groups[how] = groups[how] || []).push(s);
    h += `<h2>Obtained from</h2><ul>${Object.entries(groups).map(([how, ss]) => `<li><b>${esc(how)}</b>: ${ss.map(s => { const q = BYSLUG.get(s); return q ? `<a href="#${q.s}">${esc(q.t)}</a>` : esc(s); }).join(", ")}</li>`).join("")}</ul>`;
  }
  h += recipeTable(p.rc, "Crafting");
  h += recipeTable(p.ru, "Used in");
  if (p.usedby && p.usedby.length) h += `<h2>Used in brews</h2>${cards(p.usedby.map(s => BYSLUG.get(s)).filter(Boolean), pageSub)}`;
  if (p.path) h += pathDiagram(p.path);
  if (p.var && p.var.length) { const mat = p.k === "material"; h += `<h2>${mat ? "Forms" : "Variants"}</h2><p class="meta">${mat ? `${p.var.length} forms of ${esc(p.t)}, from every mod in the pack, share this page` : `${p.var.length} variants share this page`}; recipes and drops below cover all of them.</p><div class="tw"><table class="wt"><thead><tr><th>${mat ? "Form" : "Variant"}</th><th>ID</th><th>Act</th></tr></thead><tbody>${p.var.map(([id, t, a]) => { const i = itemInfo(id); return `<tr><td><span class="il">${slotHTML(i.sp, t, "item")}<span>${esc(t)}</span></span></td><td><code>${esc(id)}</code></td><td class="num">${a ?? ""}</td></tr>`; }).join("")}</tbody></table></div>`; }
  if (p.mem && p.mem.length) h += `<h2>Members</h2><p class="meta">${p.memn} entr${p.memn === 1 ? "y" : "ies"} match <code>${esc(p.pat || "")}</code> and share this row of the ledger${p.memn > p.mem.length ? `; the first ${p.mem.length} are shown` : ""}.</p><div class="cards">${p.mem.map(id => { const i = itemInfo(id); return `<${i.s ? `a href="#${i.s}"` : "span"} class="card">${slotHTML(i.sp, i.t, i.k)}<span>${esc(i.t)}<small>${esc(id)}</small></span></${i.s ? "a" : "span"}>`; }).join("")}</div>`;
  h += `</div>`;
  h += navsFor(p);
  h += `<div class="cats"><b>Categories:</b>${(p.c || []).map(c => `<a href="#${catSlug(c)}">${esc(c)}</a>`).join("")}</div>`;
  return h;
}
function pathDiagram(legs) {
  let x = 0, y = 0; const pts = [[0, 0]];
  for (const [dx, dy] of legs) { x += dx; y += dy; pts.push([x, y]); }
  const xs = pts.map(p => p[0]), ys = pts.map(p => p[1]);
  const minx = Math.min(...xs, 0) - 1, maxx = Math.max(...xs, 0) + 1, miny = Math.min(...ys, 0) - 1, maxy = Math.max(...ys, 0) + 1;
  const w = maxx - minx, hh = maxy - miny, sc = 160 / Math.max(w, hh);
  const P = ([a, b]) => `${((a - minx) * sc + 10).toFixed(1)},${((maxy - b) * sc + 10).toFixed(1)}`;
  const end = pts[pts.length - 1];
  return `<h2>Path on the cauldron map</h2><p>Each ingredient moves the brew across the cauldron map. Its legs, east and north in map units:</p>
  <svg viewBox="0 0 ${w * sc + 20} ${hh * sc + 20}" style="max-width:260px;width:100%;background:var(--panel-2);border:1px solid var(--rule);border-radius:4px">
  <polyline points="${pts.map(P).join(" ")}" fill="none" stroke="var(--res)" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"/>
  <circle cx="${P([0, 0]).split(",")[0]}" cy="${P([0, 0]).split(",")[1]}" r="5" fill="var(--brass)"/>
  <circle cx="${P(end).split(",")[0]}" cy="${P(end).split(",")[1]}" r="5" fill="var(--copper)"/></svg>`;
}
function actContents(p) {
  const by = {};
  for (const q of PAGES) if (q.a == p.a && q.k !== "act" && q.k !== "perk") (by[q.k] = by[q.k] || []).push(q);
  let h = "";
  const acts = PAGES.filter(q => q.k === "act").sort((a, b) => a.a - b.a);
  const i = acts.indexOf(p);
  h += `<p class="meta">${i > 0 ? `← <a href="#${acts[i - 1].s}">${esc(acts[i - 1].t)}</a>` : ""}${i > 0 && i < acts.length - 1 ? " · " : ""}${i < acts.length - 1 ? `<a href="#${acts[i + 1].s}">${esc(acts[i + 1].t)}</a> →` : ""}</p>`;
  for (const k of BROWSE) if (by[k]) h += `<h2>${esc(TYPE[k])} in this act</h2>${cards(by[k].sort((a, b) => a.t.localeCompare(b.t)), pageSub)}`;
  return h;
}
function modContents(p) {
  const by = {};
  for (const q of PAGES) if (q.m === p.m && q.k !== "mod" && p.m) (by[q.k] = by[q.k] || []).push(q);
  let h = "";
  for (const k of BROWSE) if (by[k]) h += `<h2>${esc(TYPE[k])}</h2>${cards(by[k].sort((a, b) => a.t.localeCompare(b.t)), pageSub)}`;
  return h;
}
function viewCategory(c) {
  const list = (CATS.get(c) || []).slice().sort((a, b) => a.t.localeCompare(b.t));
  let h = `<div class="crumbs"><a href="#main">Starfall Wiki</a> › <a href="#all">Categories</a></div><h1>Category: ${esc(c)}</h1>`;
  h += `<p class="meta">${list.length} page${list.length === 1 ? "" : "s"}.</p>`;
  const acts = [...new Set(list.map(p => p.a).filter(a => a !== undefined && a !== null))].sort((a, b) => a - b);
  if (acts.length > 1 && list.length > 12) h += `<div class="filters" id="actf"><button class="chip on" data-a="">All acts</button>${acts.map(a => `<button class="chip" data-a="${a}">Act ${a}</button>`).join("")}</div>`;
  h += `<div id="catlist">${catList(list)}</div>`;
  return h;
}
function catList(list) {
  if (list.length <= 40) return cards(list, pageSub);
  const by = {};
  for (const p of list) { const L = (p.t.replace(/^the /i, "")[0] || "#").toUpperCase(); (by[L] = by[L] || []).push(p); }
  return Object.keys(by).sort().map(L => `<div class="letter">${esc(L)}</div>${cards(by[L], pageSub)}`).join("");
}
function viewAllCats() {
  const groups = { "By type": [], "By act": [], "By mod": [], "Other": [] };
  const mods = new Set(Object.values(W.mods));
  for (const c of [...CATS.keys()].sort()) {
    if (Object.values(TYPE).includes(c)) groups["By type"].push(c);
    else if (/^Act \d+$/.test(c)) groups["By act"].push(c);
    else if (mods.has(c)) groups["By mod"].push(c);
    else groups["Other"].push(c);
  }
  groups["By act"].sort((a, b) => parseInt(a.slice(4)) - parseInt(b.slice(4)));
  let h = `<div class="crumbs"><a href="#main">Starfall Wiki</a></div><h1>All categories</h1>`;
  for (const [g, cs] of Object.entries(groups)) if (cs.length) h += `<h2>${g}</h2><div class="tiles">${cs.map(c => `<a class="tile" href="#${catSlug(c)}">${esc(c)}<span>${CATS.get(c).length}</span></a>`).join("")}</div>`;
  return h;
}
function viewGuide(g) {
  let h = `<div class="crumbs"><a href="#main">Starfall Wiki</a> › Guides</div><h1>${esc(g.t)}</h1><div class="body">`;
  if (g.gen === "progression" || g.gen === "start") h += progressionTable(g.gen === "start");
  if (g.gen === "elements") h += periodicTable();
  h += g.html + `</div>`;
  h += `<details class="navbox" open><summary>Guides</summary><div class="nb-row"><b>${g.grp === "hands" ? "By hand" : g.grp ? "Ledger notes" : "Guides"}</b><div>${W.guides.filter(x => (x.grp || "") === (g.grp || "")).map(x => `<a href="#${x.s}"${x.s === g.s ? ' class="cur"' : ""}>${esc(x.t)}</a>`).join("")}</div></div></details>`;
  return h;
}
function progressionTable(startOnly) {
  const acts = PAGES.filter(q => q.k === "act").sort((a, b) => a.a - b.a);
  if (startOnly) {
    const a0 = acts[0];
    return `<p>You wake in a cryopod in the <b>Wake Hall</b>, the surface hall of the Sunken Foundry at the centre of the world. Everything below is what Act 0 gives you to work with, before the first boss.</p>${a0 ? actContents(a0) : ""}<h2>Where the Foundry fits</h2>`;
  }
  const rows = acts.map(a => {
    const get = k => ((a.ib || []).find(r => r[0] === k) || [, ""])[1];
    const n = PAGES.filter(q => q.a == a.a && q.k !== "act").length;
    return `<tr><td><a href="#${a.s}"><b>${esc(a.t)}</b></a></td><td>${get("Gate")}</td><td>${get("Tech that opens")}</td><td>${get("World that opens")}</td><td class="num">${get("Level band")}</td><td class="num">${n}</td></tr>`;
  }).join("");
  return `<p>The pack is played in twelve acts. Each ends with a boss whose core the next act's tech needs. Open an act to see every page placed in it.</p><div class="tw"><table class="wt"><thead><tr><th>Act</th><th>Gate</th><th>Tech that opens</th><th>World that opens</th><th>Levels</th><th>Pages</th></tr></thead><tbody>${rows}</tbody></table></div>`;
}
function viewSearch(q) {
  const res = search(q, 300);
  return `<div class="crumbs"><a href="#main">Starfall Wiki</a></div><h1>Search results</h1><p class="meta">${res.length} result${res.length === 1 ? "" : "s"} for “${esc(q)}”.</p>${cards(res, pageSub)}`;
}
function viewMain() {
  const m = W.meta, cnt = k => PAGES.filter(p => p.k === k).length;
  const bosses = PAGES.filter(p => p.k === "boss" && p.order).sort((a, b) => a.order - b.order);
  const acts = PAGES.filter(p => p.k === "act").sort((a, b) => a.a - b.a);
  const npcs = PAGES.filter(p => p.q && p.q.length);
  const qp = npcs.length ? npcs[Math.floor(Math.random() * npcs.length)] : null;
  const qt = qp ? qp.q[Math.floor(Math.random() * qp.q.length)] : "";
  let h = `<section class="hero"><canvas id="sky"></canvas><div><h1>Starfall Wiki</h1><p>${esc(m.tagline)}. Every item, block, mob, boss, brew, dish, skill and perk, generated from the pack's own data and its design document.</p>
  <div class="stats"><span><b>${PAGES.length}</b>pages</span><span><b>${W.recipes.length}</b>recipes</span><span><b>${cnt("boss")}</b>bosses</span><span><b>${cnt("skill")}</b>skills</span><span><b>${cnt("perk")}</b>perks</span></div></div></section>`;
  h += `<div class="mp"><div style="display:grid;gap:18px;min-width:0">`;
  h += `<section class="box"><h2>The ladder</h2><div class="in"><div class="ladder">${acts.map(a => `<a class="rung${a.a >= 8 ? " hm" : ""}" href="#${a.s}"><span class="no">${a.a}</span><span>${esc(W.acts[a.a] || a.t)}</span></a>`).join("")}</div><p class="meta" style="margin:10px 0 0">Act 8, the Ender Dragon, starts Hardmode: the Second Starfall.</p></div></section>`;
  h += `<section class="box"><h2>Browse</h2><div class="in"><div class="tiles">${BROWSE.filter(k => cnt(k)).map(k => `<a class="tile" href="#${catSlug(TYPE[k])}">${esc(TYPE[k])}<span>${cnt(k)}</span></a>`).join("")}</div></div></section>`;
  h += `<section class="box"><h2>Bosses</h2><div class="in">${cards(bosses, p => p.a !== undefined ? "Act " + p.a : "")}</div></section>`;
  h += `</div><div style="display:grid;gap:18px;align-content:start;min-width:0">`;
  if (W.guides.some(g => g.grp === "hands")) h += `<section class="box"><h2>By hand: Act 0 crafts</h2><div class="in guides">${W.guides.filter(g => g.grp === "hands").map(g => `<a href="#${g.s}">${esc(g.t)}<small>${esc(g.blurb)}</small></a>`).join("")}</div></section>`;
  h += `<section class="box"><h2>Guides</h2><div class="in guides">${W.guides.filter(g => !g.grp).map(g => `<a href="#${g.s}">${esc(g.t)}<small>${esc(g.blurb)}</small></a>`).join("")}</div></section>`;
  if (qp) h += `<section class="box"><h2>Overheard</h2><div class="in"><p class="quote">“${esc(qt)}”</p><div>The <a href="#${qp.s}">${esc(qp.t)}</a></div></div></section>`;
  h += `<section class="box"><h2>About this wiki</h2><div class="in meta"><p>Pages regenerate from the repository whenever content changes, so they never drift from the game. Planned content comes from the <a href="${esc(m.design_doc)}" target="_blank" rel="noopener">design document</a>; the long-form version is <a href="${esc(m.compendium)}" target="_blank" rel="noopener">The Artificer's Compendium</a>; art is reviewed in the <a href="${esc(m.gallery)}" target="_blank" rel="noopener">Art Gallery</a>.</p>
  <p>Built ${esc(m.built)}${m.rev ? ` from <code>${esc(m.rev)}</code>` : ""}. ${m.ledger_rows ? `${m.ledger_rows} progression ledger rows.` : "The progression ledger is not merged yet."} ${m.vanilla ? "" : "Vanilla sprites show as glyphs until the build is given a client jar."}</p>
  <p><a href="#all">All categories</a> · <a href="#${catSlug("Pages without a sprite")}">Pages without a sprite</a> · <a href="#${catSlug("Planned (design document)")}">Planned content</a></p></div></section>`;
  h += `</div></div>`;
  return h;
}

/* ------------------------------------------------ search */
let SIDX;
function search(q, lim = 12) {
  q = q.trim().toLowerCase().replace(/^the\s+/, ""); if (!q) return [];
  if (!SIDX) SIDX = PAGES.map(p => [p, p.t.toLowerCase(), ((p.id || "") + " " + (p.var || []).map(v => v[0] + " " + v[1]).join(" ")).toLowerCase()]);
  const words = q.split(/\s+/);
  const out = [];
  for (const [p, t, id] of SIDX) {
    let s = 0;
    if (t === q || t === "the " + q) s = 100; else if (t.startsWith(q)) s = 80; else if (t.split(/[\s'-]+/).some(w => w.startsWith(q))) s = 60;
    else if (t.includes(q)) s = 45; else if (id.includes(q)) s = 35;
    else if (words.length > 1 && words.every(w => t.includes(w))) s = 40;
    else { let j = 0; for (const ch of t) if (ch === q[j]) j++; if (j === q.length && q.length > 2) s = 10; }
    if (s) { s += (p.k === "perk" ? -3 : 0) + (p.m && p.m.startsWith("exile") ? 2 : 0) - t.length / 100; out.push([s, p]); }
  }
  return out.sort((a, b) => b[0] - a[0]).slice(0, lim).map(x => x[1]);
}
function setupSearch() {
  const q = $("#q"), box = $("#sugg"); let sel = -1, list = [];
  const draw = () => {
    list = search(q.value, 10); sel = -1;
    if (!list.length) { box.hidden = true; return; }
    box.innerHTML = list.map((p, i) => `<a href="#${p.s}" data-i="${i}">${slotHTML(p.sp, p.t, p.k)}<span>${esc(p.t)}</span><span class="k">${esc(pageSub(p))}</span></a>`).join("");
    box.hidden = false;
  };
  q.addEventListener("input", draw);
  q.addEventListener("keydown", e => {
    const items = [...box.querySelectorAll("a")];
    if (e.key === "ArrowDown") { sel = Math.min(items.length - 1, sel + 1); e.preventDefault(); }
    else if (e.key === "ArrowUp") { sel = Math.max(-1, sel - 1); e.preventDefault(); }
    else if (e.key === "Enter") { e.preventDefault(); go(sel >= 0 && list[sel] ? list[sel].s : (list[0] && list[0].t.toLowerCase() === q.value.trim().toLowerCase() ? list[0].s : "search")); box.hidden = true; return; }
    else if (e.key === "Escape") { box.hidden = true; return; }
    items.forEach((a, i) => a.classList.toggle("on", i === sel));
  });
  box.addEventListener("click", () => { box.hidden = true; q.blur(); });
  document.addEventListener("click", e => { if (!e.target.closest(".search")) box.hidden = true; });
  document.addEventListener("keydown", e => { if (e.key === "/" && document.activeElement !== q) { e.preventDefault(); q.focus(); } });
}
let lastQuery = "";
function go(slug) { if (slug === "search") lastQuery = $("#q").value; location.hash = slug; if (slug === "search") route(); }

/* ------------------------------------------------ rail */
function rail(cur) {
  const cnt = k => PAGES.filter(p => p.k === k).length;
  const a = (href, t, n) => `<a href="#${href}"${href === cur ? ' class="on"' : ""}>${esc(t)}${n !== undefined ? `<span>${n}</span>` : ""}</a>`;
  $("#rail").innerHTML = `<h4>Wiki</h4>${a("main", "Main page")}${W.guides.slice(0, 4).map(g => a(g.s, g.t)).join("")}
  <h4>Browse</h4>${BROWSE.filter(k => cnt(k)).map(k => a(catSlug(TYPE[k]), TYPE[k], cnt(k))).join("")}
  ${W.guides.some(g => g.grp === "hands") ? `<h4>By hand</h4>${W.guides.filter(g => g.grp === "hands").map(g => a(g.s, g.t)).join("")}` : ""}
  <h4>More guides</h4>${W.guides.filter(g => !g.grp).slice(4).map(g => a(g.s, g.t)).join("")}
  ${W.guides.some(g => g.grp === "ledger") ? `<h4>Progression ledger</h4>${W.guides.filter(g => g.grp === "ledger").map(g => a(g.s, g.t)).join("")}` : ""}
  <h4>Tools</h4>${a("random", "Random page")}${a("all", "All categories")}`;
}

/* ------------------------------------------------ router */
function route() {
  let s = decodeURIComponent(location.hash.slice(1)) || "main";
  if (s === "random") { const p = PAGES[Math.floor(Math.random() * PAGES.length)]; location.replace("#" + p.s); return; }
  cyclers.length = 0;
  const v = $("#view"); let h, title = "Starfall Wiki";
  const pg = BYSLUG.get(s);
  if (s === "main") h = viewMain();
  else if (s === "all") { h = viewAllCats(); title = "All categories · Starfall Wiki"; }
  else if (s === "search") h = viewSearch(lastQuery || $("#q").value);
  else if (s.startsWith("cat-") && catFromSlug(s)) { const c = catFromSlug(s); h = viewCategory(c); title = c + " · Starfall Wiki"; }
  else if (pg && pg.k === "guide") { h = viewGuide(pg); title = pg.t + " · Starfall Wiki"; }
  else if (pg) { h = viewPage(pg); title = pg.t + " · Starfall Wiki"; }
  else { const r = search(s.replace(/-/g, " "), 30); h = `<h1>No page called “${esc(s)}”</h1><p>It may have been renamed when the data changed. Closest matches:</p>${cards(r, pageSub)}`; }
  v.innerHTML = s === "main" ? h : `<article class="page">${h}</article>`;
  if (pg && pg.k === "guide") guideWidgets(v);
  hydrate(v);
  document.title = title;
  rail(s);
  $("#rail").classList.remove("open");
  wireChart(v);
  const f = $("#actf");
  if (f) f.addEventListener("click", e => {
    const b = e.target.closest(".chip"); if (!b) return;
    f.querySelectorAll(".chip").forEach(c => c.classList.toggle("on", c === b));
    const c = catFromSlug(s), list = (CATS.get(c) || []).filter(p => b.dataset.a === "" || p.a == b.dataset.a).sort((x, y) => x.t.localeCompare(y.t));
    $("#catlist").innerHTML = catList(list);
  });
  if (s === "main") sky();
  window.scrollTo(0, 0);
}

/* ------------------------------------------------ decoration */
function logo() {
  const c = $("#logo"), x = c.getContext("2d");
  const px = (col, pts) => { x.fillStyle = col; for (const [a, b] of pts) x.fillRect(a, b, 1, 1); };
  const ring = []; for (let i = 0; i < 16; i++) for (let j = 0; j < 16; j++) { const d = Math.hypot(i - 7.5, j - 7.5); if (d > 5.6 && d < 7.6) ring.push([i, j]); }
  px("#a07a32", ring);
  const teeth = [[7, 0], [8, 0], [0, 7], [0, 8], [15, 7], [15, 8], [7, 15], [8, 15], [2, 2], [13, 2], [2, 13], [13, 13]]; px("#6e5020", teeth);
  px("#cfa94e", ring.filter(([i, j]) => i + j < 13));
  px("#f2faff", [[7, 7], [8, 7], [7, 8], [8, 8], [7, 5], [8, 10], [5, 8], [10, 7]]);
  px("#9fcdef", [[7, 6], [8, 9], [6, 8], [9, 7], [6, 6], [9, 9]]);
}
function sky() {
  const c = $("#sky"); if (!c) return;
  const r = c.getBoundingClientRect(), d = Math.min(2, devicePixelRatio || 1);
  c.width = r.width * d; c.height = r.height * d;
  const x = c.getContext("2d");
  const g = x.createLinearGradient(0, 0, 0, c.height); g.addColorStop(0, "#151417"); g.addColorStop(1, "#2a2118");
  x.fillStyle = g; x.fillRect(0, 0, c.width, c.height);
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  for (let i = 0; i < 180; i++) { const s = rnd() < .9 ? d : 2 * d; x.fillStyle = rnd() < .2 ? "#9fcdef" : rnd() < .5 ? "#f8ebbd" : "#8c7853"; x.globalAlpha = .4 + rnd() * .6; x.fillRect(Math.floor(rnd() * c.width), Math.floor(rnd() * c.height), s, s); }
  x.globalAlpha = 1;
  // the falling star
  const sx = c.width * .78, sy = c.height * .25;
  const tg = x.createLinearGradient(sx - 160 * d, sy - 60 * d, sx, sy); tg.addColorStop(0, "rgba(242,250,255,0)"); tg.addColorStop(1, "rgba(242,250,255,.9)");
  x.strokeStyle = tg; x.lineWidth = 2 * d; x.beginPath(); x.moveTo(sx - 160 * d, sy - 60 * d); x.lineTo(sx, sy); x.stroke();
  x.fillStyle = "#f2faff"; x.fillRect(sx - 2 * d, sy - 2 * d, 4 * d, 4 * d);
  // the hollow star
  const hx = c.width * .93, hy = c.height * .7, hr = 22 * d;
  x.strokeStyle = "rgba(220,100,32,.55)"; x.lineWidth = 3 * d; x.beginPath(); x.arc(hx, hy, hr, 0, Math.PI * 2); x.stroke();
  x.fillStyle = "#151417"; x.beginPath(); x.arc(hx, hy, hr - 2 * d, 0, Math.PI * 2); x.fill();
}

/* ------------------------------------------------ boot */
function theme() {
  const b = $("#theme-btn"); let t = null;
  try { t = localStorage.getItem("wiki-theme"); } catch (e) {}
  const apply = () => { if (t) document.documentElement.dataset.theme = t; else delete document.documentElement.dataset.theme; b.textContent = t === "dark" ? "Dark" : t === "light" ? "Light" : "Auto"; };
  apply();
  b.addEventListener("click", () => { t = t === null ? "dark" : t === "dark" ? "light" : null; try { t ? localStorage.setItem("wiki-theme", t) : localStorage.removeItem("wiki-theme"); } catch (e) {} apply(); });
}
async function boot() {
  logo(); theme();
  $("#menu-btn").addEventListener("click", () => $("#rail").classList.toggle("open"));
  try {
    if (window.__WIKI__) { W = window.__WIKI__; SP = window.__SPRITES__ || {}; }
    else {
      const [a, b, m] = await Promise.all([fetch("data/wiki.json").then(r => r.json()), fetch("data/sprites.json").then(r => r.json()),
        fetch("data/models.json").then(r => r.ok ? r.json() : {}).catch(() => ({}))]);
      W = a; SP = Object.assign(b, m);
    }
  } catch (e) {
    $("#view").innerHTML = `<div class="loading">The wiki's data didn't load. Reload the page; if it keeps failing, the build is missing data/wiki.json.</div>`;
    return;
  }
  window.__spriteURL = spriteURL; // for icon checks from tests
  index(); setupSearch();
  window.addEventListener("hashchange", route);
  route();
}
boot();
