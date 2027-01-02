// The progression map's other views: bosses and classes, materials, the industry weave and the ledger search.
// Each Views[name](section, data) renders once, the first time its tab is opened.
"use strict";

const escV = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const statusClass = s => (String(s).match(/built|drafted|new|ok|open|keep|cut|hide|merge|hook|gate|recipe|retag|config|loot|worldgen/) || ["new"])[0];

function table(cols, rows, opts = {}) {
  const head = cols.map(c => `<th scope="col">${escV(c.label)}</th>`).join("");
  const body = rows.map(r => `<tr${opts.rowClass ? ` class="${opts.rowClass(r)}"` : ""}>${cols.map(c => `<td${c.cls ? ` class="${c.cls}"` : ""}>${c.html ? c.html(r) : escV(r[c.key])}</td>`).join("")}</tr>`).join("");
  return `<div class="scroll${opts.wide ? " wide" : ""}"><table class="data"><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table></div>`;
}

function section(title, intro, inner) {
  return `<div class="section"><h2>${escV(title)}</h2>${intro ? `<p>${intro}</p>` : ""}${inner}</div>`;
}

const actCell = { label: "Act", cls: "act", html: r => escV(r.label ?? r.rung ?? r.act) };

const Views = {
  fight(el, data) {
    const bosses = table([
      { label: "Rung", cls: "act", html: r => escV(r.rung) },
      { label: "Boss", html: r => `<b>${escV(r.boss)}</b>` },
      { label: "Signature verb", key: "verb" },
      { label: "Status", html: r => `<span class="status ${statusClass(r.status)}">${escV(r.status)}</span>` },
      { label: "Model", key: "model" },
    ], data.bosses, { wide: true, rowClass: r => (r.side ? "side" : "") });
    const combat = table([actCell,
      { label: "Melee (Sentinel)", key: "Melee (and Sentinel)" },
      { label: "Ranged (Trapper, Rogue)", key: "Ranged (and Trapper, Rogue)" },
      { label: "Magic (Healer)", key: "Magic (and Healer)" },
      { label: "Summoning (Bard)", key: "Summoning (and Bard)" },
    ], data.combat, { wide: true });
    const magic = table([actCell,
      { label: "School opens", key: "School opens" }, { label: "Foci", key: "Foci (Magic tab)" },
      { label: "Tome and ink", key: "Tome and ink" }, { label: "Summoning", key: "Summoning" },
      { label: "Accessory", key: "Accessory" }, { label: "Built today", key: "Built today" },
    ], data.magic, { wide: true });
    el.innerHTML =
      section("Boss ladder", "Rung N is Act N's boss; Act 0 has none. Greyed rows are side bosses and the post-finale tiers. From docs/bosses/README.md.", bosses) +
      section("Combat classes by act", "Four archetypes, each with something new to do at every act. ✓ built, ◇ designed elsewhere, ✚ new in the classes pass. From combat-classes.md.", combat) +
      section("Magic by act", "Iron's Spells is the engine; schools open by act. From magic-by-act.md (its Act 11 row is the finale, now part of Act 10).", magic);
  },

  materials(el, data) {
    const acts = [...new Set(data.materials.map(m => m.act))].filter(a => a !== null).sort((a, b) => a - b);
    el.innerHTML = section("Material roles",
      "Every material brings one signature verb no other material has (rule 11). Status marks open collisions (C1 to C11) still to settle. From material-roles.md.",
      `<div class="filters"><label class="field"><span>Find</span><input id="mat-q" type="search" placeholder="Material or role" autocomplete="off"></label>
       <label class="field"><span>Act</span><select id="mat-act"><option value="">All acts</option>${acts.map(a => `<option value="${a}">Act ${a}</option>`).join("")}</select></label>
       <label class="field"><span>Where</span><select id="mat-where"><option value="">Anywhere</option>${["gear", "machine", "magic", "alchemy", "world"].map(w => `<option>${w}</option>`).join("")}</select></label></div>
       <div id="mat-table"></div>`);
    const draw = () => {
      const q = el.querySelector("#mat-q").value.toLowerCase(), act = el.querySelector("#mat-act").value, where = el.querySelector("#mat-where").value;
      const rows = data.materials.filter(m => (!q || `${m.material} ${m.role}`.toLowerCase().includes(q)) && (!act || String(m.act) === act) && (!where || m.where.includes(where)));
      el.querySelector("#mat-table").innerHTML = table([
        { label: "Act", cls: "act", html: r => escV(r.acts) }, { label: "Material", html: r => `<b>${escV(r.material)}</b>` },
        { label: "Signature role", key: "role" }, { label: "Where", key: "where" },
        { label: "Status", html: r => `<span class="status ${/^ok/.test(r.status) ? "ok" : /open|C\d/.test(r.status) ? "open" : "new"}">${escV(r.status)}</span>` },
      ], rows, { wide: true });
    };
    el.addEventListener("input", draw);
    draw();
  },

  weave(el, data) {
    const names = data.weave.industry;
    const label = id => { const mod = id.split(":")[0]; return `<b>${escV(names[mod] || mod)}</b> <code>${escV(id.split(":").slice(1).join(":") || id)}</code>`; };
    el.innerHTML = section("Industry weave",
      "How the tech mods hand off to each other. A part hand-off is a recipe (checked against the pack's recipes); a flow happens in the world (power, fluids, heat, ore); a product is one mod's machine making another's part. From weave.json.",
      table([
        { label: "Kind", html: r => `<span class="status ${r.kind === "part" ? "built" : r.kind === "flow" ? "drafted" : "new"}">${escV(r.kind)}</span>` },
        { label: "From", html: r => label(r.from) }, { label: "To", html: r => label(r.to) },
        { label: "Why", key: "why" },
      ], data.weave.handoffs, { wide: true }));
  },

  ledger(el, data) {
    const fams = Object.keys(data.stats.ledger.byFamilyAct).sort();
    const changes = Object.keys(data.stats.ledger.byChange).filter(Boolean).sort();
    el.innerHTML = section("The ledger",
      `Every item, block, mob, structure, recipe family and mechanic in the pack: its act, its gate and what was changed. ${data.stats.ledger.rows.toLocaleString()} rows from docs/progression/ledger/*.csv. Shows the first 300 matches.`,
      `<div class="filters">
        <label class="field"><span>Find</span><input id="led-q" type="search" placeholder="Item id, name or gate" autocomplete="off"></label>
        <label class="field"><span>Act</span><select id="led-act"><option value="">All acts</option>${data.acts.map(a => `<option value="${a.act}">Act ${a.act}</option>`).join("")}<option value="cut">Cut (no act)</option></select></label>
        <label class="field"><span>Family</span><select id="led-fam"><option value="">All families</option>${fams.map(f => `<option>${escV(f)}</option>`).join("")}</select></label>
        <label class="field"><span>Change</span><select id="led-change"><option value="">Any change</option>${changes.map(c => `<option>${escV(c)}</option>`).join("")}</select></label>
       </div><p class="note" id="led-count">Loading the ledger…</p><div id="led-table"></div>`);
    let rows = null, timer = 0;
    const draw = () => {
      if (!rows) return;
      const q = el.querySelector("#led-q").value.trim().toLowerCase();
      const act = el.querySelector("#led-act").value, fam = el.querySelector("#led-fam").value, ch = el.querySelector("#led-change").value;
      const hits = [];
      let total = 0;
      for (const r of rows) {
        const [family, item, name, , a, gate, change] = r;
        if (fam && family !== fam) continue;
        if (ch && change !== ch) continue;
        if (act === "cut" ? a !== null : act && String(a) !== act) continue;
        if (q && !`${item} ${name} ${gate}`.toLowerCase().includes(q)) continue;
        total++;
        if (hits.length < 300) hits.push(r);
      }
      el.querySelector("#led-count").textContent = `${total.toLocaleString()} rows match${total > 300 ? "; showing the first 300" : ""}.`;
      el.querySelector("#led-table").innerHTML = table([
        { label: "Act", cls: "act", html: r => (r[4] === null ? "–" : r[4]) },
        { label: "Item", html: r => `<code>${escV(r[1])}</code>${r[2] ? `<br>${escV(r[2])}` : ""}` },
        { label: "Kind", key: 3 }, { label: "Family", key: 0 },
        { label: "Requirements", key: 5 },
        { label: "Skill", html: r => r[7] ? escV(r[7]) + (r[8] ? " · Rating " + escV(r[8]) : "") : "" },
        { label: "Change", html: r => `<span class="status ${statusClass(r[6])}">${escV(r[6])}</span>${r[10] ? `<br><span class="note">→ ${escV(r[10])}</span>` : ""}` },
      ], hits, { wide: true });
    };
    el.addEventListener("input", () => { clearTimeout(timer); timer = setTimeout(draw, 120); });
    fetch("ledger.json").then(r => { if (!r.ok) throw new Error(`HTTP ${r.status}`); return r.json(); })
      .then(json => { rows = json; draw(); })
      .catch(e => { el.querySelector("#led-count").textContent = `The ledger didn't load (${e.message}). Reload to try again.`; });
  },
};

globalThis.Views = Views;
