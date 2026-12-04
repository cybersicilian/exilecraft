// The Chemist's Chart as a star chart (design doc, Chemistry and alchemy): the fallen star at the centre, acts as
// rings going outward, families as sectors. W.elements comes from build.py (elements.py; makeups from makeup.py).
const FAMS = [["life", "Life"], ["earth", "Earth and salts"], ["metal", "Working metals"], ["precious", "Precious and heavy"], ["starfall", "Starfall"]];
const TILE = 34, CORE = 54, RING_GAP = 6, LABEL_GAP = 0.3; // px, px, px, radians kept clear at the top for act labels
let ELBY = null;
const elBySym = y => (ELBY ||= new Map((W.elements || []).map((e, i) => [e.y, i])), ELBY.get(y));

// Rings and sectors, laid out from the inside: each sector of a ring fills rows outward until its elements fit.
function starLayout(E) {
  const acts = [...new Set(E.map(e => e.a ?? 99))].sort((a, b) => a - b);
  const fams = FAMS.filter(([f]) => E.some(e => e.fam === f));
  const weight = fams.map(([f]) => Math.max(3, Math.max(...acts.map(a => E.filter(e => e.fam === f && (e.a ?? 99) === a).length))));
  const total = weight.reduce((s, w) => s + w, 0), span = 2 * Math.PI - LABEL_GAP;
  let a0 = -Math.PI / 2 + LABEL_GAP / 2;
  const sectors = fams.map(([f, label], i) => { const s = { f, label, from: a0, to: a0 + span * weight[i] / total }; a0 = s.to; return s; });
  const placed = [], rings = [];
  let r = CORE;
  for (const act of acts) {
    let rows = 1;
    for (const s of sectors) {
      const list = E.map((e, i) => [e, i]).filter(([e]) => e.fam === s.f && (e.a ?? 99) === act).sort(([x], [y]) => (x.z || 999) - (y.z || 999));
      let k = 0, row = 0;
      while (k < list.length) {
        const rr = r + (row + 0.5) * TILE, arc = (s.to - s.from) * rr - 6;
        const cap = Math.max(1, Math.floor(arc / TILE)), take = list.slice(k, k + cap), step = (s.to - s.from) / take.length;
        take.forEach(([e, i], j) => { const t = s.from + step * (j + 0.5); placed.push({ e, i, x: rr * Math.cos(t), y: rr * Math.sin(t) }); });
        k += take.length; row++;
      }
      rows = Math.max(rows, row);
    }
    rings.push({ act, r0: r, r1: r + rows * TILE });
    r += rows * TILE + RING_GAP;
  }
  return { sectors, rings, placed, R: r + 26 };
}

function periodicTable() {
  const E = W.elements || [];
  if (!E.length) return `<p>No element data in this build: ChemLib's jar was not read.</p>`;
  const L = starLayout(E), R = L.R, f1 = n => n.toFixed(1);
  const arcPath = (r, a, b) => `M${f1(r * Math.cos(a))} ${f1(r * Math.sin(a))}A${f1(r)} ${f1(r)} 0 ${b - a > Math.PI ? 1 : 0} 1 ${f1(r * Math.cos(b))} ${f1(r * Math.sin(b))}`;
  const arcBack = (r, a, b) => `M${f1(r * Math.cos(a))} ${f1(r * Math.sin(a))}A${f1(r)} ${f1(r)} 0 ${a - b > Math.PI ? 1 : 0} 0 ${f1(r * Math.cos(b))} ${f1(r * Math.sin(b))}`;
  const ring = g => `<path class="st-ring" d="${arcPath(g.r1 + RING_GAP / 2, L.sectors[0].from, L.sectors.at(-1).to)}"/>`
    + `<text class="st-act" x="0" y="${f1(-(g.r0 + g.r1) / 2)}" data-a="${g.act}">${g.act === 99 ? "?" : g.act}</text>`;
  const spoke = s => `<line class="st-spoke" x1="${f1(CORE * Math.cos(s.from))}" y1="${f1(CORE * Math.sin(s.from))}" x2="${f1((R - 24) * Math.cos(s.from))}" y2="${f1((R - 24) * Math.sin(s.from))}"/>`;
  const famLabel = (s, k) => { const r = R - 12, id = `st-fl${k}`; const low = Math.sin((s.from + s.to) / 2) > 0.2; // lower half: run the arc backwards so the words read upright
    return `<path id="${id}" d="${low ? arcBack(r + 8, s.to, s.from) : arcPath(r, s.from, s.to)}" fill="none"/><text class="st-fam"><textPath href="#${id}" startOffset="50%">${esc(s.label)}</textPath></text>`; };
  const tile = ({ e, i, x, y }) => {
    const cls = `st-el${e.fan ? " fan" : ""}${e.iso === false ? " noiso" : ""}`;
    const g = `<g class="${cls}" data-i="${i}" data-a="${e.a ?? ""}" style="--el:#${esc(e.col)}" tabindex="0" transform="translate(${f1(x)} ${f1(y)})">`
      + `<circle r="${TILE / 2 - 2}"/><text class="sy" y="4">${esc(e.y)}</text><text class="z" y="-8">${e.fan ? "✦" : e.z}</text><title>${esc(e.n)}</title></g>`;
    return e.s ? `<a href="#${e.s}">${g}</a>` : g;
  };
  const star = `<g class="st-core"><circle r="${CORE - 10}"/><path d="${[...Array(10)].map((_, k) => { const r = k % 2 ? 12 : 30, t = -Math.PI / 2 + k * Math.PI / 5; return `${k ? "L" : "M"}${f1(r * Math.cos(t))} ${f1(r * Math.sin(t))}`; }).join("")}Z"/><text y="${CORE - 16}">the fallen star</text></g>`;
  const acts = L.rings.map(g => g.act).filter(a => a !== 99);
  const real = E.filter(e => !e.fan).length, fan = E.length - real;
  return `<p>Every item in the pack is made of the elements on this chart: the ${real} real ones its world uses and the ${fan} that only the Starfall brought. Rings are acts, going outward from the fallen star: the act you can first isolate an element in. Sectors are families. Point at an element for its card and what it is in; click it for its page. A dashed ring means no ledger row isolates it yet.</p>`
    + (acts.length > 1 ? `<div class="filters" id="ptf"><button class="chip on" data-a="">Everything</button>${acts.map(a => `<button class="chip" data-a="${a}">By Act ${a}</button>`).join("")}</div>` : "")
    + `<div class="starchart"><svg class="stchart" viewBox="${-R} ${-R} ${2 * R} ${2 * R}" role="img" aria-label="The Chemist's Chart">`
    + L.rings.map(ring).join("") + L.sectors.map(spoke).join("") + L.sectors.map(famLabel).join("") + star + L.placed.map(tile).join("")
    + `</svg><div class="ptcard" id="ptcard">${chartCard(E.find(e => e.fan) || E[0])}</div></div>`;
}

function chartCard(e) {
  if (!e) return "";
  const kind = e.fan ? "Starfall element" : [e.st, e.mt].filter(Boolean).join(" ");
  const row = (k, v) => v ? `<tr><th>${k}</th><td>${v}</td></tr>` : "";
  const ex = (e.ex || []).map(([s, t]) => `<a href="#${s}">${esc(t)}</a>`).join(", ");
  const inItems = e.in ? `${e.in} item${e.in === 1 ? "" : "s"}${ex ? `, such as ${ex}` : ""}` : "";
  const when = e.a == null ? "" : e.iso === false ? ` · in items from Act ${e.a}; no ledger row isolates it yet` : ` · isolated from Act ${e.a}`;
  return `<div class="pc-sym" style="--el:#${esc(e.col)}"><small>${e.fan ? "✦" : e.z}</small><b>${esc(e.y)}</b></div>`
    + `<div><h3>${esc(e.n)}</h3><p class="sub">${esc(kind)}${when}</p>`
    + `<table>${row("Where from", esc(e.src || ""))}${row("What it does", esc(e.job || ""))}${row("Makes", esc(e.makes || ""))}${row("In", inItems)}</table>`
    + (e.s ? `<a href="#${e.s}">Open its page →</a>` : `<p class="sub">No page of its own.</p>`) + `</div>`;
}

function wireChart(v) { // the card follows the pointer and focus; the act chips dim what comes later
  const t = $(".stchart", v); if (!t) return;
  const show = ev => { const g = ev.target.closest("[data-i]"); if (g) $("#ptcard").innerHTML = chartCard(W.elements[+g.dataset.i]); };
  t.addEventListener("mouseover", show); t.addEventListener("focusin", show);
  const chips = $("#ptf", v);
  if (chips) chips.addEventListener("click", e => {
    const b = e.target.closest(".chip"); if (!b) return;
    chips.querySelectorAll(".chip").forEach(c => c.classList.toggle("on", c === b));
    const lim = b.dataset.a === "" ? Infinity : +b.dataset.a;
    t.querySelectorAll("[data-a]").forEach(g => g.classList.toggle("later", g.dataset.a !== "" && +g.dataset.a > lim));
  });
}

function makeupChips(mk) { // an item's elements, each linking to its page (or the chart), main element first
  const chart = (W.guides || []).find(g => g.gen === "elements");
  return `<span class="mk">${String(mk).split(" ").map(y => {
    const e = W.elements[elBySym(y)], href = e && e.s ? e.s : chart ? chart.s : "";
    const inner = `<b>${esc(y)}</b>`, at = `class="mk-el${e && e.fan ? " fan" : ""}" style="--el:#${esc(e ? e.col : "888888")}" title="${esc(e ? e.n : y)}"`;
    return href ? `<a href="#${href}" ${at}>${inner}</a>` : `<span ${at}>${inner}</span>`;
  }).join("")}</span>`;
}
