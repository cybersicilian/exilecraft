/* Exile Alchemy Map: flat chart, reading panel and tables. The 3D cauldron lives in view3d.js. */
const ALL = D.effects, BY = Object.fromEntries(ALL.map(e => [e.id, e])), ING = D.ingredients;
const BASES = [["water", "Water"], ["tincture", "Tincture"], ["oil", "Oil"], ["resonant", "Resonant"], ["brine", "Brine"], ["milk", "Milk"], ["gravewater", "Gravewater"]];
const NOTE = {
  water: "Act 0. Every Act 0 to 2 draught and flask, packed into its depth.",
  tincture: "Act 3, ethanol fermented in a Create basin. Holds water's nodes plus the Act 3 to 6 draughts and flasks.",
  oil: "Act 2, pressed plant oil. Coatings only.",
  resonant: "Act 7. Everything on tincture, plus an outer ring of six far regions, one per fantasy element.",
  brine: "Act 1, mixed from water and salt. The sea, boats and fishing.",
  milk: "Act 1. Tonics fed or splashed on animals.",
  gravewater: "Act 5, water from the Dissonance's edge. Thrown curses and dark draughts. Restorative excess curdles here, so the patches sit north.",
};
const FOLDED = [["Bottled Water", "Water base", "Fills the cauldron for the Act 0 map"], ["Bottled Honey", "Honey (food) and the Mending flask", "Honey is a food and a Mending ingredient"], ["Ale and Sake", "Keg drinks (Brewin' and Chewin')", "Tipsy: a small buff with a balance cost"], ["Potion sickness", "Flask charges", "Flasks refill from kills, so healing can't be spammed"]];
const FIN_ID = ["sealed", "concentrated", "splash", "lingering", "stabilised", "quick", "deep", "tacky", "resonant", "gilded"];
const FIN = [["Sealed", "Beeswax (or Aether amber)", "Honeycomb", "Lasts 50% longer", "Slightly weaker", 1], ["Concentrated", "Distilled in the alembic", "Glowstone dust", "One strength grade higher", "Lasts half as long", 2], ["Splash", "Black powder", "Gunpowder", "Thrown: hits everyone in a small area", "Weaker on each target", 1], ["Lingering", "Sulfur and resin", "Dragon's breath", "Thrown: a cloud for 30 seconds", "Much weaker per second", 4], ["Stabilised", "Alum", "Alum", "Doesn't count against draught tolerance", "Lasts a third less", 3], ["Quick (flasks)", "A drop of quicksilver", "Mercury", "The flask acts instantly", "One fewer charge", 2], ["Deep (flasks)", "A larger cast flask body", "Flask body", "One more charge", "Slower to drink", 3], ["Tacky (coatings)", "Pine resin", "Slime ball", "Twice as many hits", "", 1], ["Resonant", "Resonium dust", "Amethyst shard", "Doubles splash and lingering radius", "Costs a Resonium dust", 7], ["Gilded (draughts)", "Gilt, brushed from a gilded critter", "Gilt", "Everyone nearby gets the draught too", "Each dose lasts half as long", 1]];
const WHY = {
  quicklime: "Calcium: a light alkali that lifts", bone_ash: "Calcium phosphate: light ash, a small lift",
  shardglass_dust: "Resonant glass rings upward", magnetite_dust: "Iron: heavy, it sinks",
  arsenic: "White arsenic: a heavy poison", iodine: "Iodine: a heavy halogen from kelp ash, it sinks", silver_dust: "Silver: dense, it sinks", mercury: "Quicksilver: a dense liquid that drops through",
  gold_dust: "Gold: the heaviest metal here", resonium_reagent: "Resonance rises furthest",
  fulgurium_reagent: "Lightning is of the sky", pyrrhium_reagent: "Fire rises", prismium_reagent: "Light rises",
  tensium_reagent: "Tension pulls down", nullium_reagent: "The void sinks furthest",
  charcoal: "Carbon: light char that floats", phosphorus: "Burns upward, the lightest salt to rise this far",
  potash: "A light salt, a small lift", sulfur: "A light yellow powder, a small lift",
  green_vitriol: "An iron salt: it sinks a little", verdigris: "A copper salt: it sinks", litharge: "Lead oxide: lead is heavy",
};
const KCOL = { flask: "var(--flask)", draught: "var(--draught)", coating: "var(--coating)" };
const ELN = { resonium: "Resonium", fulgurium: "Fulgurium", tensium: "Tensium", nullium: "Nullium", pyrrhium: "Pyrrhium", prismium: "Prismium" };
const ST = { works: ["Works now", "k-draught"], system: ["Recorded", "k-coating"], instant: ["Needs its system", "k-flask"] };
const WAVE = { 2: ["wave 2", "k-prop"], 3: ["new", "k-fresh"] };
let base = "water", sel = "life_flask_1", view = "3d";

const $ = s => document.querySelector(s);
const esc = s => String(s ?? "").replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
const short = n => n.replace(/ (draught|flask|tonic|curse)$/, "").replace(/^Life flask /, "Life ").replace(/^Mana flask /, "Mana ");
const kindLabel = e => e.kind === "flask" ? (/_flask(_\d)?$/.test(e.id) ? "Flask" : "Flask property") : e.kind === "coating" ? "Coating"
  : e.base === "gravewater" && /_curse$/.test(e.id) ? "Curse" : /_tonic$|turnabout/.test(e.id) ? "Tonic" : "Draught";
const ingName = i => ING[i] ? ING[i].name : i;
const ingList = e => e.ingredients.map(ingName).join(", ") || "Any failed brew";
const baseName = b => b ? b[0].toUpperCase() + b.slice(1) : "Off the map";
const pill = e => `<span class="pill ${ST[e.status][1]}">${ST[e.status][0]}</span>`;
const wavePill = e => WAVE[e.wave] ? ` <span class="pill ${WAVE[e.wave][1]}">${WAVE[e.wave][0]}</span>` : "";
const depth = z => z == null ? "" : z === 0 ? '<span class="muted">0</span>' : `<span class="${z > 0 ? "up" : "down"}">${z > 0 ? "+" : "−"}${Math.abs(z).toFixed(1)}</span>`;
function route(e) { // the ideal recipe, each ingredient walked fully ground and in order
  let x = 0, y = 0, z = 0; const pts = [[0, 0, 0]];
  e.ingredients.forEach(i => (ING[i]?.path || []).forEach(([a, b, c]) => { x += a; y += b; z += c || 0; pts.push([x, y, z]); }));
  return pts;
}
function blends(e) { // nodes close enough to blend: one field leads while the other is still at a quarter strength
  if (e.x == null) return [];
  return nodesOn(base).filter(o => o !== e && o.x != null && Math.hypot(o.x - e.x, o.y - e.y, (o.z || 0) - (e.z || 0)) <= .75 * (o.r + e.r));
}
function endOf(i) { let x = 0, y = 0; (ING[i]?.path || []).forEach(([a, b]) => { x += a; y += b; }); return [x, y]; }
function bearing(x, y) { const d = ["N", "NE", "E", "SE", "S", "SW", "W", "NW"]; return d[Math.round(((Math.atan2(x, y) * 180 / Math.PI + 360) % 360) / 45) % 8]; }
const PROP = { N: "restorative", NE: "restorative, stimulant", E: "stimulant", SE: "stimulant, toxic", S: "toxic", SW: "toxic, volatile", W: "volatile", NW: "volatile, restorative" };
function nodesOn(b) { return D.maps[b].nodes.map(id => BY[id]).filter(Boolean); }

const v3 = View3D($("#cv"), {
  base: () => base, sel: () => sel, nodes: nodesOn, byId: id => BY[id], short, pick, route,
  labels: () => $("#showlabels").checked, rings: () => $("#showprop").checked, elementName: el => ELN[el] || el,
  camera: name => document.querySelectorAll("[data-cam]").forEach(b => b.setAttribute("aria-pressed", b.dataset.cam === name)),
});

function draw2d() {
  const m = D.maps[base], R = m.radius, V = R + 3.2, svg = $("#map");
  svg.setAttribute("viewBox", `${-V} ${-V} ${2 * V} ${2 * V}`);
  const lab = $("#showlabels").checked, ring = $("#showprop").checked, fs = R / 34;
  let h = `<rect x="${-V}" y="${-V}" width="${2 * V}" height="${2 * V}" fill="var(--paper)"/><circle r="${R}" fill="var(--chart)" stroke="var(--chart-line)" stroke-width="${fs * .25}"/>`;
  m.far.forEach(f => {
    const a0 = f.from * Math.PI / 180, a1 = (f.to < f.from ? f.to + 360 : f.to) * Math.PI / 180, r0 = m.inner, r1 = R;
    const p = (r, a) => `${(r * Math.sin(a)).toFixed(2)} ${(-r * Math.cos(a)).toFixed(2)}`;
    h += `<path d="M${p(r0, a0)} L${p(r1, a0)} A${r1} ${r1} 0 0 1 ${p(r1, a1)} L${p(r0, a1)} A${r0} ${r0} 0 0 0 ${p(r0, a0)}Z" fill="var(--far)" fill-opacity=".55" stroke="var(--chart-line)" stroke-width="${fs * .2}"/>`;
    const am = (a0 + a1) / 2, rl = R + 1.6;
    h += `<text x="${(rl * Math.sin(am)).toFixed(2)}" y="${(-rl * Math.cos(am) + fs * .4).toFixed(2)}" text-anchor="middle" font-size="${fs * 1.15}" fill="var(--muted)" font-family="var(--f-label)">${ELN[f.element]}</text>`;
  });
  if (m.far.length) h += `<circle r="${m.inner}" fill="none" stroke="var(--chart-line)" stroke-width="${fs * .25}" stroke-dasharray="${fs} ${fs * .6}"/>`;
  for (let r = 4; r < R; r += 4) h += `<circle r="${r}" fill="none" stroke="var(--chart-line)" stroke-width="${fs * .12}"/>`;
  h += `<line x1="${-R}" y1="0" x2="${R}" y2="0" stroke="var(--chart-line)" stroke-width="${fs * .12}"/><line x1="0" y1="${-R}" x2="0" y2="${R}" stroke="var(--chart-line)" stroke-width="${fs * .12}"/>`;
  [["Restorative", 0, -R - 1.1, "middle"], ["Stimulant", R + 1.2, 0, "start"], ["Toxic", 0, R + 1.9, "middle"], ["Volatile", -R - 1.2, 0, "end"]].forEach(([t, x, y, a]) => {
    h += `<text x="${x}" y="${y}" text-anchor="${a}" dominant-baseline="middle" font-size="${fs * 1.3}" font-family="var(--f-label)" font-weight="700" fill="var(--ink)">${t}</text>`;
  });
  m.curdles.forEach(c => { h += `<circle cx="${c.x}" cy="${-c.y}" r="${c.radius}" fill="var(--curdle)" fill-opacity=".8"/>`; });
  const list = nodesOn(base), s = BY[sel];
  if (s && s.ingredients.length && list.includes(s)) {
    const rt = route(s), pts = rt.map(([x, y]) => `${x.toFixed(2)} ${(-y).toFixed(2)}`), [ex, ey] = rt[rt.length - 1];
    h += `<polyline points="${pts.join(",")}" fill="none" stroke="var(--ink)" stroke-width="${fs * .28}" stroke-dasharray="${fs * .5} ${fs * .35}" stroke-linejoin="round" opacity=".7"/><circle r="${fs * .5}" fill="var(--ink)"/>`;
    h += `<line x1="${ex}" y1="${-ey}" x2="${s.x}" y2="${-s.y}" stroke="var(--ink)" stroke-width="${fs * .16}" stroke-dasharray="${fs * .12} ${fs * .4}" opacity=".7"/>`;
  }
  list.forEach(e => {
    const on = e.id === sel, nw = e.wave > 1 && ring, r = e.r || 1;
    const rc = e.wave === 2 ? "var(--proposed)" : "var(--fresh)", dash = e.wave === 2 ? `stroke-dasharray="${fs * .5} ${fs * .3}"` : "";
    h += `<g class="nd" data-id="${e.id}" tabindex="0" role="button" aria-label="${esc(e.name)}" style="cursor:pointer">`;
    h += nw ? `<circle class="node" cx="${e.x}" cy="${-e.y}" r="${r * .78}" fill="${KCOL[e.kind]}" stroke="${rc}" stroke-width="${fs * .4}" ${dash}/>`
      : `<circle class="node" cx="${e.x}" cy="${-e.y}" r="${r * .7}" fill="${KCOL[e.kind]}" stroke="var(--paper)" stroke-width="${fs * .2}"/>`;
    if (on) h += `<circle cx="${e.x}" cy="${-e.y}" r="${r * 1.15}" fill="none" stroke="var(--ink)" stroke-width="${fs * .3}"/>`;
    if (lab || on) h += `<text x="${e.x}" y="${-e.y + r + fs * 1.05}" text-anchor="middle" font-size="${fs * (on ? 1.05 : .8)}" font-family="var(--f-label)" fill="${nw ? rc : "var(--ink)"}" paint-order="stroke" stroke="var(--chart)" stroke-width="${fs * .35}">${esc(short(e.name))}</text>`;
    h += "</g>";
  });
  svg.innerHTML = h;
  svg.querySelectorAll(".nd").forEach(n => {
    n.addEventListener("click", () => pick(n.dataset.id));
    n.addEventListener("keydown", ev => { if (ev.key === "Enter" || ev.key === " ") { ev.preventDefault(); pick(n.dataset.id); } });
  });
}

function draw() {
  const list = nodesOn(base);
  document.querySelectorAll("#tabs .tab").forEach(t => t.setAttribute("aria-pressed", t.dataset.base === base));
  const moved = list.filter(e => e.z).length;
  $("#basenote").textContent = `${NOTE[base]} ${list.length} nodes, ${moved} above or below the surface, ${list.reduce((n, e) => n + blends(e).length, 0) / 2} pairs close enough to blend, depth ±${D.maps[base].depth}.`;
  if (view === "2d") draw2d(); else v3.draw();
  panel();
}

function panel() {
  const e = BY[sel]; if (!e) return;
  const kc = e.wave === 3 ? "k-fresh" : e.wave === 2 ? "k-prop" : "k-" + e.kind;
  const rows = e.ingredients.map(i => {
    const g = ING[i], [x, y] = endOf(i);
    const vert = g?.dz ? ` <span class="compass">${g.dz > 0 ? "↑ rises" : "↓ sinks"} ${Math.abs(g.dz).toFixed(1)}</span>` : "";
    return `<li><b>${esc(g?.name || i)}</b> <span class="muted">· ${esc(g?.group || "")}</span><br><span class="mono">${esc((g?.items || []).join(", "))}</span> ${Math.hypot(x, y) > .01 ? `<span class="compass">→ ${bearing(x, y)} ${Math.hypot(x, y).toFixed(1)}</span>` : ""}${vert}</li>`;
  }).join("");
  const where = e.x != null ? `<dt>Node</dt><dd class="mono">${e.x.toFixed(1)} E, ${e.y.toFixed(1)} N · ${bearing(e.x, e.y)} (${PROP[bearing(e.x, e.y)]})</dd><dt>Depth</dt><dd>${e.z ? depth(e.z) + (e.z > 0 ? " (in the steam)" : " (in the sediment)") : "On the surface"}</dd>${blends(e).length ? `<dt>Blends with</dt><dd>${blends(e).map(o => esc(short(o.name))).join(", ")}</dd>` : ""}${e.was && e.was !== e.base ? `<dt>Moved</dt><dd>From ${baseName(e.was)}</dd>` : ""}` : "";
  $("#panel").innerHTML = `<div class="kind ${kc}">${kindLabel(e)}${e.wave === 2 ? " · wave 2" : e.wave === 3 ? " · new since the last map" : ""}</div><h3 style="font-size:1.45rem">${esc(e.name)}</h3><p>${esc(e.desc)}</p>
  <dl><dt>In game</dt><dd>${pill(e)}</dd><dt>Terraria</dt><dd>${esc(e.terraria || "None (ours)")}</dd><dt>Base</dt><dd>${baseName(e.base)}</dd><dt>Act</dt><dd>${e.act}</dd>${where}</dl>
  <div><div class="kind muted">Ideal recipe, fully ground</div><ul style="margin:6px 0 0;padding-left:1.1em;display:grid;gap:6px">${rows || "<li>Any brew that crossed a curdle</li>"}</ul></div>
  ${e.ingredients.length ? `<p class="muted" style="font-size:.88rem">The dashed line walks the ideal recipe fully ground; grinding less shortens a leg, and the dotted rest is that difference. It is one road of several: any reagents that add up to the same depth, or other ingredients that reach the same point, brew the same thing.</p>` : ""}`;
}

function pick(id) { const e = BY[id]; if (!e) return; sel = id; if (e.base && !D.maps[base].nodes.includes(id)) base = e.base; draw(); }
function setView(v) {
  view = v; $("#pane3d").hidden = v !== "3d"; $("#ctl3d").hidden = v !== "3d"; $("#pane2d").hidden = v !== "2d";
  document.querySelectorAll("[data-view]").forEach(b => b.setAttribute("aria-pressed", b.dataset.view === v));
  if (v === "3d") v3.start(); draw();
}
function rowsFor(list, cols) { return list.map(e => `<tr tabindex="0" data-id="${e.id}">${cols(e)}</tr>`).join(""); }

function tables() {
  const q = $("#tq").value.toLowerCase().trim(), m = s => !q || s.toLowerCase().includes(q), order = { flask: 0, draught: 1, coating: 2 };
  const ter = ALL.filter(e => e.terraria && m([e.terraria, e.name, e.desc, ingList(e), "act " + e.act, e.base].join(" ")))
    .sort((a, b) => order[a.kind] - order[b.kind] || a.act - b.act || a.terraria.localeCompare(b.terraria));
  let tr = rowsFor(ter, e => `<td>${esc(e.terraria)}</td><td><b>${esc(e.name)}</b>${wavePill(e)}</td><td><span class="pill k-${e.kind}">${kindLabel(e)}</span></td><td>${esc(e.desc)}</td><td>${esc(ingList(e))}</td><td>${baseName(e.base)}</td><td class="num">${e.act}</td><td>${pill(e)}</td>`);
  const fo = FOLDED.filter(f => m(f.join(" ")));
  fo.forEach(([t, o, d]) => tr += `<tr><td>${t}</td><td><b>${o}</b></td><td class="muted">Folded in</td><td>${d}</td><td></td><td></td><td></td><td><span class="pill muted">Merged</span></td></tr>`);
  $("#tt tbody").innerHTML = tr; $("#tcount").textContent = `${ter.length + fo.length} rows`;

  const aq = $("#aq").value.toLowerCase().trim(), only = $("#onlynew").checked; let ar = "", n = 0;
  BASES.concat([[null, "Off the map"]]).forEach(([b, label]) => {
    const es = ALL.filter(e => e.base === b && (!only || e.wave === 3) && (!aq || [e.name, e.desc, ingList(e), kindLabel(e), ST[e.status][0], "act " + e.act].join(" ").toLowerCase().includes(aq)))
      .sort((x, y) => order[x.kind] - order[y.kind] || x.act - y.act);
    if (!es.length) return; n += es.length;
    ar += `<tr class="grp"><td colspan="7">${label} <span class="muted" style="font-weight:500">· ${es.length}</span></td></tr>` +
      rowsFor(es, e => `<td><b>${esc(e.name)}</b>${wavePill(e)}</td><td><span class="pill k-${e.kind}">${kindLabel(e)}</span></td><td>${esc(e.desc)}</td><td>${esc(ingList(e))}</td><td class="num">${depth(e.z)}</td><td class="num">${e.act}</td><td>${pill(e)}</td>`);
  });
  $("#at tbody").innerHTML = ar; $("#acount").textContent = `${n} brews`;

  const iq = $("#iq").value.toLowerCase().trim(), used = {};
  ALL.forEach(e => e.ingredients.forEach(i => (used[i] = used[i] || []).push(e)));
  const groups = ["Core", "Keystone herb", "Common herb", "Movement and the body", "Senses and light", "Water and air", "Fire and cold", "Poisons", "Mind and luck", "Earth and building", "Element salts", "Creature parts", "Other secondaries", "Echo specimens", "Far-region reagent"];
  let ir = "", ni = 0;
  groups.forEach(g => {
    let block = "";
    Object.keys(ING).filter(k => ING[k].group === g).forEach(k => {
      const v = ING[k], u = used[k] || [], [x, y] = endOf(k);
      if (iq && ![v.name, v.items.join(" "), u.map(e => e.name).join(" "), g].join(" ").toLowerCase().includes(iq)) return;
      ni++;
      block += `<tr><td><b>${esc(v.name)}</b>${v.new ? ' <span class="pill k-fresh">new</span>' : ""}</td><td class="mono">${esc(v.items.join(", "))}</td><td>${Math.hypot(x, y) > .01 ? `${bearing(x, y)} <span class="muted">(${PROP[bearing(x, y)]})</span>` : '<span class="muted">Straight up or down</span>'}</td><td class="num">${Math.hypot(x, y).toFixed(1)}</td><td class="num">${depth(v.dz)}</td><td>${v.herb ? esc(v.herb[0]) + '<br><span class="muted">' + esc(v.herb[1]) + " · Act " + v.herb[2] + "</span>" : ""}</td><td>${u.map(e => `<span class="${e.wave === 3 ? "k-fresh" : e.wave === 2 ? "k-prop" : ""}">${esc(short(e.name))}</span>`).join(", ") || '<span class="muted">Unused</span>'}</td></tr>`;
    });
    if (block) ir += `<tr class="grp"><td colspan="7">${g}</td></tr>` + block;
  });
  $("#it tbody").innerHTML = ir; $("#icount").textContent = `${ni} ingredients`;

  document.querySelectorAll("tr[data-id]").forEach(r => {
    const go = () => { pick(r.dataset.id); $(view === "3d" ? "#cv" : "#map").scrollIntoView({ behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth", block: "center" }); };
    r.onclick = go; r.onkeydown = ev => { if (ev.key === "Enter") go(); };
  });
}

function reagents() {
  const rs = Object.entries(ING).filter(([, v]) => v.dz).sort((a, b) => b[1].dz - a[1].dz);
  $("#rt").innerHTML = rs.map(([k, v]) => {
    const u = ALL.filter(e => e.ingredients.includes(k));
    return `<tr><td><b>${esc(v.name)}</b></td><td class="mono">${esc(v.items.join(", "))}</td><td class="num">${depth(v.dz)}</td><td>${esc(WHY[k] || "")}</td><td>${u.map(e => esc(short(e.name))).join(", ") || '<span class="muted">Unused</span>'}</td></tr>`;
  }).join("");
}

$("#tabs").innerHTML = BASES.map(([b, l]) => `<button class="tab" data-base="${b}" id="tab-${b}">${l} · Act ${D.maps[b].act}</button>`).join("");
$("#ft").innerHTML = FIN.map((f, n) => `<tr><td><b>${f[0]}</b></td><td>${f[1]}</td><td class="mono">${esc((D.finishes[FIN_ID[n]] || [f[2]]).join(", "))}</td><td>${f[3]}</td><td>${f[4]}</td><td class="num">${f[5]}</td></tr>`).join("");
const cnt = s => ALL.filter(e => e.status === s).length, fresh = ALL.filter(e => e.wave === 3);
$("#facts").innerHTML = `<span><b>${ALL.length}</b> brews${fresh.length ? ` (<b>${fresh.length}</b> new)` : ""}</span><span><b>${cnt("works")}</b> work now</span><span><b>${cnt("system") + cnt("instant")}</b> wait on a system</span><span><b>${ALL.filter(e => e.terraria).length + FOLDED.length}</b> Terraria items covered, none dropped</span><span><b>${Object.keys(ING).length}</b> ingredients, <b>10</b> core, <b>${Object.values(ING).filter(v => v.dz).length}</b> that rise or sink</span><span><b>7</b> bases · <b>6</b> far regions</span>`;
const waiting = ALL.filter(e => e.status !== "works");
$("#left").innerHTML = [
  `<b>Consumers.</b> ${cnt("system")} recorded effects and ${cnt("instant")} instants still have nothing reading them: ${waiting.map(e => esc(short(e.name))).join(", ")} (#86).`,
  `<b>Fields, not keys (1 Dec, #1219).</b> Position alone decides what brews: no potion asks for a particular reagent, and the far regions open to any brew that reaches them. Every potion is a field; pump where two overlap and the brew takes weaker versions of both (any field at a quarter strength or more), so the crowded regions give the most varied potions. Each brew has three roads, checked when the tables are built: its ideal recipe, a creative one without its key herbs, and other reagents for the same depth.`,
  `<b>The core ten.</b> Grain, apple, sugar, red cap, rotten flesh, wood ash, coal and egg each walk two units along one of the eight headings; bone ash lifts two, magnetite sinks two. They get you into a brew's neighbourhood, and a brew crowded off its ideal point takes one or two in its ideal recipe.`,
  `<b>Redistributed.</b> ${ALL.filter(e => e.was && e.was !== e.base).length} brews moved base: a base opens by its act, so Act 0 to 2 draughts and flasks live on water now, tincture carries Acts 3 to 6, and the sea's brews went to brine. Brews fill the cauldron's depth instead of crowding its surface: ${ALL.filter(e => e.z).length} sit above or below it.`,
  `<b>New ingredients.</b> ${Object.values(ING).filter(v => v.new).length}: seven element salts from the Chemist's lab, each with a vertical leg (#1127, #1219), and creature parts from six mods. The salts steer and set depth without keying a brew of their own; of the creature parts, ${Object.entries(ING).filter(([k, v]) => v.new && v.group === "Creature parts" && !ALL.some(e => e.ingredients.includes(k))).map(([, v]) => esc(v.name)).join(", ") || "none"} still key no brew.`,
  `<b>Elements are real chemistry.</b> Iodine (four dried kelp with green vitriol) and white arsenic (roasted pyrite) come from the retort at Act 2, so the iodine draught takes iodine and arsenic is no longer a poisonous potato. The iron flask takes magnetite. The six fantasy reagents carry the brew out toward their far regions again as well as up or down. In-game checks are Ian's (#1350).`,
  `<b>Remembered recipes (#1220).</b> Every brew you make is kept in an alchemist's ledger, and bookmarked ones repeat at the cauldron in one step. Recipe cards stay for sharing and machines.`,
  `<b>Bases are real fluids.</b> Ethanol, plant oil, milk, liquid soul and Liquid Resonance fill their bases (#1082), and brine is mixed from water and salt (#1246).`,
  `<b>Stand-ins left.</b> Quicklime, bone ash, mercury and the salts are the Chemist's ChemLib products now; iodine and arsenic too; most herbs and critters are still vanilla until the flora and fauna threads land (#58). Keystone herbs bloom on their moment and the cauldron takes the blooms (#1310).`,
].map(s => `<li>${s}</li>`).join("");

document.querySelectorAll("#tabs .tab").forEach(t => t.addEventListener("click", () => { base = t.dataset.base; draw(); }));
document.querySelectorAll("[data-view]").forEach(b => b.addEventListener("click", () => setView(b.dataset.view)));
document.querySelectorAll("[data-cam]").forEach(b => b.addEventListener("click", () => { v3.camera(b.dataset.cam); document.querySelectorAll("[data-cam]").forEach(c => c.setAttribute("aria-pressed", c === b)); }));
$("#spin").checked = !matchMedia("(prefers-reduced-motion: reduce)").matches;
$("#spin").addEventListener("change", () => v3.spin($("#spin").checked));
["#showprop", "#showlabels"].forEach(s => $(s).addEventListener("change", draw));
["#tq", "#aq", "#iq"].forEach(s => $(s).addEventListener("input", tables));
$("#onlynew").addEventListener("change", tables);
v3.spin($("#spin").checked);
tables(); reagents(); setView("3d");
