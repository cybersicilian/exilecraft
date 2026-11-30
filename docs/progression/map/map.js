// The progression map: data loading, the act-by-pillar ladder, the details panel and the view router.
// Data comes from map-data.json, written by tools/progression/progression_map.py.
"use strict";

const PILLARS = [
  ["survive", "Survive", "body, food, climate"], ["settle", "Settle", "homes, towns, trade"],
  ["build", "Build", "blocks, decor"], ["make", "Make", "materials, crafting"],
  ["power", "Power", "rotation, FE, heat"], ["store", "Store", "storage, logistics"],
  ["move", "Move", "vehicles, travel"], ["magic", "Magic", "spells, mana, Source"],
  ["fight", "Fight", "gear, mobs, bosses"], ["explore", "Explore", "terrain, structures"],
];
const VIEWS = ["ladder", "fight", "materials", "weave", "ledger"];

const PM = {
  data: null,
  subs: new Map(),
  state: { q: "", family: "", pillars: new Set(PILLARS.map(p => p[0])), selected: null },
};

const $ = (sel, root = document) => root.querySelector(sel);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const shortName = n => { const s = n.split(":")[0]; return s.length > 60 ? s.slice(0, 57) + "…" : s; };
const pillarVar = p => `var(--p-${p})`;

function store(key, value) {
  try { if (value === undefined) return localStorage.getItem(key); localStorage.setItem(key, value); } catch (e) { return null; }
  return null;
}

// ---------- ladder ----------
function bossesFor(act) {
  return PM.data.bosses.filter(b => b.act === act);
}

function ledgerBar(act, max) {
  const counts = PM.data.stats.ledger.byActChange[String(act)] || {};
  const total = Object.values(counts).reduce((a, b) => a + b, 0);
  const w = max ? Math.max(1, Math.round((total / max) * 100)) : 0;
  return `<div class="bar" title="${total} ledger rows first reachable at this act">
    <svg viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">
      <rect x="0" y="0" width="100" height="10" fill="var(--soft)"></rect>
      <rect x="0" y="0" width="${w}" height="10" fill="var(--brass)"></rect></svg>
    <span>${total.toLocaleString()}</span></div>`;
}

const BANDS = [
  ["Opens with", a => esc(a.opens)],
  ["Boss", a => bossesFor(a.act).map(b => `<span class="boss${b.side ? " side" : ""}"><b>${esc(b.boss)}</b>${b.side ? ` <span class="tag">${esc(b.rung.replace(/^\d+\w?\s*/, "") || "side")}</span>` : ""}</span>`).join("") || '<span class="faint">No boss</span>'],
  ["Tech", a => esc(a.tech)],
  ["World", a => esc(a.world)],
  ["Materials", a => esc(a.materials)],
  ["Power", a => esc(a.power) || '<span class="faint">as before</span>'],
  ["Storage", a => esc(a.storage) || '<span class="faint">as before</span>'],
  ["Heat", a => esc(a.heat) || '<span class="faint">as before</span>'],
];

function renderLadder() {
  const { acts, subsystems } = PM.data;
  const maxLedger = Math.max(...acts.map(a => Object.values(PM.data.stats.ledger.byActChange[String(a.act)] || {}).reduce((x, y) => x + y, 0)));
  let html = `<colgroup><col class="lab">${acts.map(() => '<col class="act">').join("")}</colgroup><thead><tr><th class="rowlab">Act</th>`;
  html += acts.map(a => `<th class="acthead" scope="col"><span class="num">${a.act}</span><span class="nm">${esc(a.name)}</span><span class="age">${esc(a.age)}</span>
    <span class="meta"><span class="tag" title="Monster level band">Lv ${esc(a.band)}</span><span class="tag coin">${esc(a.coin)}</span><span class="tag" title="Default skill level for this act's gates">Skill ${a.skill}</span></span></th>`).join("");
  html += "</tr></thead><tbody>";
  for (const [label, fn] of BANDS) {
    html += `<tr><th class="rowlab" scope="row">${label}</th>${acts.map(a => `<td class="cell-text">${fn(a)}</td>`).join("")}</tr>`;
  }
  html += `<tr><th class="rowlab" scope="row">Ledger rows<small>items placed here</small></th>${acts.map(a => `<td>${ledgerBar(a.act, maxLedger)}</td>`).join("")}</tr>`;
  html += `<tr class="divider"><th colspan="${acts.length + 1}"><span>Subsystems by pillar · ${subsystems.length} subsystems, ${PM.data.stats.matrix.links.toLocaleString()} links</span></th></tr>`;
  for (const [pid, pname, pdesc] of PILLARS) {
    html += `<tr data-pillar="${pid}" style="--pc:${pillarVar(pid)}"><th class="rowlab pillar" scope="row" style="--pc:${pillarVar(pid)}">${pname}<small>${pdesc}</small></th>`;
    for (const a of acts) {
      const here = subsystems.filter(s => s.pillar === pid && s.act === a.act);
      const t = ((PM.data.tiers || {})[pid] || {})[String(a.act)];
      const line = e => `<p class="verb st-${esc(e.status || "hole")}" title="${esc([e.status, e.issue, e.gate].filter(Boolean).join(" · "))}">${esc(e.verb || "")}${e.materials && e.materials.length ? `<small>${esc(e.materials.join(", "))}</small>` : ""}</p>`;
      const verb = t ? [t, ...(t.also || [])].map(line).join("") : "";
      html += `<td>${verb}${here.length ? `<span class="count">${here.length}</span><div class="chips">${here.map(chip).join("")}</div>` : (verb ? "" : '<span class="faint">·</span>')}</td>`;
    }
    html += "</tr>";
  }
  $("#ladder").innerHTML = html + "</tbody>";
  applyFilters();
}

function chip(s) {
  return `<button class="chip${s.gap ? " gap" : ""}" type="button" data-id="${esc(s.id)}" style="--pc:${pillarVar(s.pillar)}" title="${esc(s.name)}"><small>${esc(s.modName)}</small>${esc(shortName(s.name))}</button>`;
}

function applyFilters() {
  const { q, family, pillars, selected } = PM.state;
  const needle = q.trim().toLowerCase();
  const sel = selected ? PM.subs.get(selected) : null;
  const up = new Set(sel ? sel.takes.filter(t => t.known).map(t => t.from) : []);
  const down = new Set(sel ? sel.feeds.map(f => f.to) : []);
  document.querySelectorAll("#ladder tr[data-pillar]").forEach(tr => { tr.hidden = !pillars.has(tr.dataset.pillar); });
  document.querySelectorAll("#ladder .chip").forEach(el => {
    const s = PM.subs.get(el.dataset.id);
    const hay = `${s.id} ${s.name} ${s.modName} ${s.role}`.toLowerCase();
    const match = (!needle || hay.includes(needle)) && (!family || s.family === family);
    const related = sel && (s.id === sel.id || up.has(s.id) || down.has(s.id));
    el.classList.toggle("dim", sel ? !related : !match);
    el.classList.toggle("sel", !!sel && s.id === sel.id);
    el.classList.toggle("up", up.has(s.id));
    el.classList.toggle("down", down.has(s.id));
  });
}

// ---------- details ----------
function linkLine(id, via, what, warnLater) {
  const s = PM.subs.get(id);
  const label = s ? `<button class="linkbtn" type="button" data-id="${esc(id)}">${esc(s.modName)} · ${esc(shortName(s.name))}</button> <span class="tag">Act ${s.act}</span>` : `<code>${esc(id)}</code>`;
  const later = warnLater && s && s.act > warnLater.act ? ` <span class="later">later act</span>` : "";
  return `<li><span class="via">${esc(via)}</span><span>${label}${later}</span>${what ? `<span class="what">${esc(what)}</span>` : ""}</li>`;
}

function showDetail(id) {
  const s = PM.subs.get(id);
  if (!s) return;
  PM.state.selected = id;
  const takes = s.takes.map(t => linkLine(t.from, t.via + (t.optional ? " · opt" : ""), t.what, t.optional ? null : s)).join("");
  const feeds = s.feeds.map(f => linkLine(f.to, f.via, f.what, null)).join("");
  $("#detail-body").innerHTML = `
    <span class="eyebrow">${esc(s.modName)} · ${esc(s.family)}</span>
    <h2>${esc(s.name)}</h2>
    <div class="kv"><span class="tag">Act ${s.act}</span><span class="tag" style="box-shadow:inset 3px 0 0 ${pillarVar(s.pillar)}">${esc(s.pillar)}</span><code class="tag">${esc(s.id)}</code></div>
    <p>${esc(s.role)}</p>
    ${s.gap ? `<p class="gapnote">Orphan today; owned by ${esc(s.gap)}</p>` : ""}
    <h3>Takes from (${s.takes.length})</h3>${takes ? `<ul class="links">${takes}</ul>` : '<p class="note">Nothing: a root.</p>'}
    <h3>Feeds (${s.feeds.length})</h3>${feeds ? `<ul class="links">${feeds}</ul>` : '<p class="note">Nothing takes from it: a leaf.</p>'}
    <p class="note">Highlighted in the ladder: green outline takes, brass outline feeds.</p>`;
  $("#detail").hidden = false;
  applyFilters();
  const el = document.querySelector(`#ladder .chip[data-id="${CSS.escape(id)}"]`);
  if (el && !$("#view-ladder").hidden) el.scrollIntoView({ block: "nearest", inline: "nearest" });
}

function closeDetail() {
  PM.state.selected = null;
  $("#detail").hidden = true;
  applyFilters();
}

// ---------- filters ----------
function setupFilters() {
  const fams = [...new Set(PM.data.subsystems.map(s => s.family))].sort();
  $("#fam").insertAdjacentHTML("beforeend", fams.map(f => `<option value="${esc(f)}">${esc(f)}</option>`).join(""));
  $("#legend").innerHTML = PILLARS.map(([id, name]) => `<button class="pill-toggle" type="button" aria-pressed="true" data-pillar="${id}" style="--pc:${pillarVar(id)}"><i></i>${name}</button>`).join("");
  $("#q").addEventListener("input", e => { PM.state.q = e.target.value; applyFilters(); });
  $("#fam").addEventListener("change", e => { PM.state.family = e.target.value; applyFilters(); });
  $("#legend").addEventListener("click", e => {
    const b = e.target.closest(".pill-toggle");
    if (!b) return;
    const p = b.dataset.pillar, on = PM.state.pillars;
    // A click on one pillar while all are shown isolates it; another click adds or removes.
    if (on.size === PILLARS.length) { on.clear(); on.add(p); } else if (on.has(p)) { on.delete(p); if (!on.size) PILLARS.forEach(x => on.add(x[0])); } else on.add(p);
    document.querySelectorAll(".pill-toggle").forEach(x => x.setAttribute("aria-pressed", on.has(x.dataset.pillar)));
    applyFilters();
  });
  $("#clear").addEventListener("click", () => {
    PM.state.q = ""; PM.state.family = ""; $("#q").value = ""; $("#fam").value = "";
    PILLARS.forEach(x => PM.state.pillars.add(x[0]));
    document.querySelectorAll(".pill-toggle").forEach(x => x.setAttribute("aria-pressed", "true"));
    closeDetail();
  });
  document.addEventListener("click", e => {
    const b = e.target.closest(".chip, .linkbtn");
    if (b && b.dataset.id) {
      if (b.classList.contains("chip") && PM.state.selected === b.dataset.id) closeDetail(); else showDetail(b.dataset.id);
    }
  });
  $("#detail-close").addEventListener("click", closeDetail);
  document.addEventListener("keydown", e => { if (e.key === "Escape" && PM.state.selected) closeDetail(); });
}

// ---------- router ----------
const rendered = new Set(["ladder"]);
function route() {
  const name = VIEWS.includes(location.hash.slice(1)) ? location.hash.slice(1) : "ladder";
  VIEWS.forEach(v => { $(`#view-${v}`).hidden = v !== name; });
  document.querySelectorAll(".tabs a").forEach(a => { if (a.dataset.view === name) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current"); });
  if (name !== "ladder" && PM.state.selected) closeDetail();
  if (!rendered.has(name) && globalThis.Views && Views[name]) { Views[name]($(`#view-${name}`), PM.data); rendered.add(name); }
  store("pm-view", name);
}

async function boot() {
  try {
    const res = await fetch("map-data.json");
    if (!res.ok) throw new Error(`map-data.json: HTTP ${res.status}`);
    PM.data = await res.json();
  } catch (e) {
    $("#lede").textContent = `The map's data didn't load (${e.message}). Reload the page; if it persists, regenerate it with tools/progression/progression_map.py.`;
    return;
  }
  PM.data.subsystems.forEach(s => PM.subs.set(s.id, s));
  const st = PM.data.stats;
  $("#foot").textContent = `Generated from the repository's ledger (${st.ledger.rows.toLocaleString()} rows), compatibility matrix (${st.matrix.subsystems} subsystems across ${st.matrix.mods} mods), boss plans, combat classes, magic by act, material roles and the industry weave. Source: tools/progression/progression_map.py.`;
  setupFilters();
  renderLadder();
  if (!location.hash) { const last = store("pm-view"); if (last && last !== "ladder" && VIEWS.includes(last)) location.hash = last; }
  route();
  window.addEventListener("hashchange", route);
}

document.addEventListener("DOMContentLoaded", boot);
