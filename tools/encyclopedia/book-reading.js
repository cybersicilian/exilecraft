// ------------------------------------------------------------ showing pages
let pos = 0;            // spread number in spread mode, page number in single mode
let busy = false, pendingTarget = null;
const maxPos = () => spread() ? Math.ceil(P.length / 2) : P.length - 1;
const pageIdxToPos = i => spread() ? Math.floor((i + 1) / 2) : i;
const visiblePages = (s = pos) => spread() ? [2 * s - 1, 2 * s].filter(i => i >= 0 && i < P.length) : [s];

function put(slot, page) { slot.replaceChildren(); if (page) slot.appendChild(page); }
function render() {
  if (spread()) { put(slotL, P[2 * pos - 1]); put(slotR, P[2 * pos]); }
  else { put(slotL, null); put(slotR, P[pos]); }
  chrome();
}
function chrome() {
  const last = maxPos();
  book.classList.toggle("closed-front", spread() && pos === 0);
  book.classList.toggle("closed-back", spread() && pos === last);
  slotR.classList.toggle("cover-slot", !!(P[spread() ? 2 * pos : pos] && /cover|back/.test(P[spread() ? 2 * pos : pos].dataset.kind)));
  slotL.classList.toggle("cover-slot", !!(spread() && P[2 * pos - 1] && P[2 * pos - 1].dataset.kind === "back"));
  const frac = last ? pos / last : 0;
  book.style.setProperty("--stackR", Math.round(2 + 10 * (1 - frac)) + "px");
  book.style.setProperty("--stackL", Math.round(2 + 10 * frac) + "px");
  const vis = visiblePages();
  const fs = vis.map(i => folio[i]).filter(Boolean);
  const kinds = vis.map(i => P[i] && P[i].dataset.kind);
  let label = fs.length ? (fs.length > 1 ? `pp. ${fs[0]}–${fs[fs.length - 1]}` : `p. ${fs[0]}`) : (kinds.includes("cover") ? "Cover" : kinds.includes("back") ? "Back cover" : kinds.includes("plate") ? "Plate" : "Endpapers");
  $("#where").textContent = label;
  $("#scrub").max = String(last); $("#scrub").value = String(pos);
  $("#btn-prev").disabled = pos <= 0; $("#btn-next").disabled = pos >= last;
  // thumb tabs
  const cur = Math.max(...vis);
  document.querySelectorAll(".thumb").forEach(t => {
    const s = +t.dataset.start, e = +t.dataset.end;
    t.classList.toggle("on", cur >= s && cur <= e);
  });
  // remember the place
  const anchor = anchorOf(vis[vis.length - 1]);
  if (anchor) {
    history.replaceState(null, "", "#at=" + anchor);
    if (pos > 0 && pos < last) store.set(KEY, anchor);
  }
}
function anchorOf(i) {
  const p = P[i]; if (!p) return null;
  const el = p.querySelector("[id]");
  return el ? el.id : "page-" + i;
}

async function flipTo(target) {
  const last = maxPos();
  target = Math.max(0, Math.min(last, target));
  if (target === pos) return;
  if (busy) { pendingTarget = target; return; }
  busy = true;
  closeResults();
  const from = pos, fwd = target > from;
  if (reduceMotion) { pos = target; render(); busy = false; return drain(); }
  const front = leaf.querySelector(".front"), back = leaf.querySelector(".back");
  const clear = f => [...f.querySelectorAll(".page")].forEach(n => n.remove());
  clear(front); clear(back);
  let frontPage, backPage, anim;
  const dur = Math.abs(target - from) > 1 ? 650 : 760;
  book.classList.add("flipping");
  if (spread()) {
    if (fwd) {
      frontPage = P[2 * from]; backPage = P[2 * target - 1];
      put(slotR, P[2 * target] || null);
      leaf.style.left = "var(--pw)"; leaf.style.transformOrigin = "0 50%";
      if (frontPage) front.prepend(frontPage); if (backPage) back.prepend(backPage);
      leaf.style.display = "block";
      pos = target; chromeLight();
      anim = leaf.animate([{ transform: "rotateY(0deg)" }, { transform: "rotateY(-180deg)" }], { duration: dur, easing: "cubic-bezier(.35,.05,.25,1)" });
      shade(front, back, dur);
      await anim.finished;
      put(slotL, backPage || null);
    } else {
      frontPage = P[2 * from - 1]; backPage = P[2 * target];
      put(slotL, P[2 * target - 1] || null);
      leaf.style.left = "0px"; leaf.style.transformOrigin = "100% 50%";
      if (frontPage) front.prepend(frontPage); if (backPage) back.prepend(backPage);
      leaf.style.display = "block";
      pos = target; chromeLight();
      anim = leaf.animate([{ transform: "rotateY(0deg)" }, { transform: "rotateY(180deg)" }], { duration: dur, easing: "cubic-bezier(.35,.05,.25,1)" });
      shade(front, back, dur);
      await anim.finished;
      put(slotR, backPage || null);
    }
  } else {
    leaf.style.left = "0px"; leaf.style.transformOrigin = "0 50%";
    if (fwd) {
      frontPage = P[from]; put(slotR, P[target]); front.prepend(frontPage); leaf.style.display = "block";
      pos = target; chromeLight();
      anim = leaf.animate([{ transform: "rotateY(0deg)", opacity: 1 }, { transform: "rotateY(-105deg)", opacity: 0 }], { duration: 560, easing: "cubic-bezier(.4,.1,.6,1)" });
      await anim.finished;
    } else {
      frontPage = P[target]; front.prepend(frontPage); leaf.style.display = "block";
      pos = target; chromeLight();
      anim = leaf.animate([{ transform: "rotateY(-105deg)", opacity: 0 }, { transform: "rotateY(0deg)", opacity: 1 }], { duration: 560, easing: "cubic-bezier(.3,.1,.4,1)" });
      await anim.finished;
      put(slotR, frontPage);
    }
  }
  leaf.style.display = "none";
  clear(front); clear(back);
  book.classList.remove("flipping");
  busy = false;
  chrome();
  drain();
}
function shade(front, back, dur) {
  front.querySelector(".shade").animate([{ opacity: 0 }, { opacity: .9 }], { duration: dur / 2, fill: "forwards" }).finished.then(() => front.querySelector(".shade").getAnimations().forEach(a => a.cancel()));
  back.querySelector(".shade").animate([{ opacity: .9, offset: 0 }, { opacity: .9, offset: .5 }, { opacity: 0, offset: 1 }], { duration: dur });
}
function chromeLight() {
  const last = maxPos();
  book.classList.toggle("closed-front", spread() && pos === 0);
  book.classList.toggle("closed-back", spread() && pos === last);
}
function drain() { if (pendingTarget != null) { const t = pendingTarget; pendingTarget = null; flipTo(t); } }
function goPage(i, flashId) {
  if (i == null || !P[i]) return;
  flipTo(pageIdxToPos(i)).then(() => {
    if (flashId) { const el = document.getElementById(flashId); if (el && !el.matches(".ch-head, .plate-wrap, .sec-title")) { el.classList.remove("flash"); void el.offsetWidth; el.classList.add("flash"); } }
  });
}
function goAnchor(id) {
  if (!id) return;
  if (/^page-\d+$/.test(id)) return goPage(+id.slice(5));
  const i = anchorPage.get(id);
  if (i != null) goPage(i, id === "index" ? null : id);
}

// ------------------------------------------------------------ layout to the window
function decideMode() { return innerWidth >= 960 && innerWidth / innerHeight > 1.12 && innerHeight >= 520 ? "spread" : "single"; }
function sizeFor(m) {
  if (m === "spread") return { w: 560, h: 800 };
  const w = Math.max(300, Math.min(innerWidth - 20, 620));
  const h = Math.max(440, Math.min(innerHeight - BAR_H - 20, 980));
  return { w, h };
}
function fit() {
  const avW = innerWidth - (spread() ? 120 : 20), avH = innerHeight - BAR_H - (spread() ? 56 : 20);
  const bw = spread() ? 2 * PW : PW;
  const k = spread() ? Math.min(avW / bw, avH / PH, 1.35) : 1;
  book.style.transform = `scale(${k})`;
  wrap.style.width = bw * k + "px"; wrap.style.height = PH * k + "px";
}
let binding = false;
async function rebuild(keepAnchor) {
  binding = true;
  const lb = $("#loadbar"), ld = $("#loading");
  ld.classList.remove("done");
  mode = decideMode();
  ({ w: PW, h: PH } = sizeFor(mode));
  document.documentElement.style.setProperty("--pw", PW + "px");
  document.documentElement.style.setProperty("--ph", PH + "px");
  book.classList.toggle("single", !spread());
  put(slotL, null); put(slotR, null);
  await bind(f => { lb.style.width = Math.round(f * 100) + "%"; });
  buildTabs();
  fit();
  pos = 0;
  const target = keepAnchor && keepAnchor !== "cover" ? anchorPage.get(keepAnchor) ?? (/^page-\d+$/.test(keepAnchor) ? +keepAnchor.slice(5) : null) : null;
  if (target != null) pos = pageIdxToPos(target);
  render();
  lb.style.width = "100%";
  ld.classList.add("done");
  binding = false;
}
function buildTabs() {
  const nav = $("#tabs"); nav.replaceChildren();
  const marks = D.chapters.map(c => ({ label: ROMAN[c.num], title: c.title, start: chapterStart[c.id], go: c.id }));
  marks.push({ label: "Ix", title: "Index", start: indexStart, go: "index" });
  marks.forEach((m, i) => {
    const b = document.createElement("button"); b.className = "thumb"; b.type = "button";
    b.textContent = m.label; b.title = m.title; b.setAttribute("aria-label", m.title);
    b.dataset.start = m.start; b.dataset.end = i + 1 < marks.length ? marks[i + 1].start - 1 : P.length;
    b.addEventListener("click", e => { e.stopPropagation(); goAnchor(m.go); });
    nav.appendChild(b);
  });
}

// ------------------------------------------------------------ input
function next() { flipTo(pos + 1); }
function prev() { flipTo(pos - 1); }
book.addEventListener("click", e => {
  const a = e.target.closest("a");
  if (a) {
    if (a.dataset.page && !a.dataset.go) { e.preventDefault(); goPage(+a.dataset.page); return; }
    if (a.dataset.go) { e.preventDefault(); goAnchor(a.dataset.go); return; }
    return; // external links open normally
  }
  if (e.target.closest("button")) return;
  const sel = getSelection(); if (sel && String(sel).length > 0) return;
  if (busy) { /* allow queued turns */ }
  const r = book.getBoundingClientRect();
  const x = (e.clientX - r.left) / r.width;
  if (spread()) {
    if (pos === 0) return next();
    if (pos === maxPos()) return prev();
    if (x > .5) next(); else prev();
  } else {
    if (x > .62) next(); else if (x < .38) prev();
  }
});
addEventListener("keydown", e => {
  if (e.target.closest("input")) { if (e.key === "Escape") { e.target.blur(); closeResults(); } return; }
  if (["ArrowRight", "PageDown", " "].includes(e.key)) { e.preventDefault(); next(); }
  else if (["ArrowLeft", "PageUp"].includes(e.key)) { e.preventDefault(); prev(); }
  else if (e.key === "Home") { e.preventDefault(); flipTo(0); }
  else if (e.key === "End") { e.preventDefault(); goAnchor("index"); }
  else if (e.key === "/") { e.preventDefault(); $("#find").focus(); }
});
let tx = null, ty = null;
$("#stage").addEventListener("touchstart", e => { const t = e.touches[0]; tx = t.clientX; ty = t.clientY; }, { passive: true });
$("#stage").addEventListener("touchend", e => {
  if (tx == null) return; const t = e.changedTouches[0]; const dx = t.clientX - tx, dy = t.clientY - ty; tx = null;
  if (Math.abs(dx) > 45 && Math.abs(dx) > Math.abs(dy) * 1.3) { dx < 0 ? next() : prev(); }
}, { passive: true });
$("#btn-next").addEventListener("click", next);
$("#btn-prev").addEventListener("click", prev);
$("#btn-cover").addEventListener("click", () => flipTo(0));
$("#btn-toc").addEventListener("click", () => { const i = P.findIndex(p => p.dataset.kind === "toc"); goPage(i); });
$("#btn-index").addEventListener("click", () => goAnchor("index"));
$("#btn-ribbon").addEventListener("click", () => { const a = store.get(KEY); if (a) goAnchor(a); else { const i = P.findIndex(p => p.dataset.kind === "toc"); goPage(i); } });
const scrub = $("#scrub");
scrub.addEventListener("input", () => { const v = +scrub.value; const vis = visiblePages(v); const fs = vis.map(i => folio[i]).filter(Boolean); $("#where").textContent = fs.length ? "p. " + fs.join("–") : "…"; });
scrub.addEventListener("change", () => flipTo(+scrub.value));

// find
const findEl = $("#find"), results = $("#results");
function closeResults() { results.classList.remove("on"); }
function clearMarks() { document.querySelectorAll("mark.hit").forEach(m => { const t = document.createTextNode(m.textContent); m.replaceWith(t); t.parentNode && t.parentNode.normalize(); }); }
function markIn(page, q) {
  const re = new RegExp(q.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"), "gi");
  const walker = document.createTreeWalker(page, NodeFilter.SHOW_TEXT);
  const nodes = []; while (walker.nextNode()) nodes.push(walker.currentNode);
  for (const n of nodes) {
    if (!re.test(n.nodeValue)) continue; re.lastIndex = 0;
    const frag = document.createDocumentFragment(); let last = 0, m;
    while ((m = re.exec(n.nodeValue))) { frag.append(n.nodeValue.slice(last, m.index)); const mk = document.createElement("mark"); mk.className = "hit"; mk.textContent = m[0]; frag.append(mk); last = m.index + m[0].length; }
    frag.append(n.nodeValue.slice(last)); n.replaceWith(frag);
  }
}
function runFind() {
  const q = findEl.value.trim();
  clearMarks();
  if (q.length < 2) { closeResults(); return; }
  const ql = q.toLowerCase(), hits = [];
  for (let i = 0; i < texts.length && hits.length < 60; i++) {
    const t = texts[i], k = t.toLowerCase().indexOf(ql);
    if (k >= 0 && folio[i]) hits.push({ i, s: t.slice(Math.max(0, k - 50), k + q.length + 70) });
  }
  results.replaceChildren();
  if (!hits.length) { const d = document.createElement("div"); d.className = "none"; d.textContent = "Not found in this book."; results.appendChild(d); }
  for (const h of hits) {
    const b = document.createElement("button"); b.className = "r"; b.type = "button";
    const sn = esc(h.s).replace(new RegExp(esc(q).replace(/[.*+?^${}()|[\]\\]/g, "\\$&"), "gi"), m => `<mark class="hit">${m}</mark>`);
    b.innerHTML = `<b>p. ${folio[h.i]}</b>…${sn}…`;
    b.addEventListener("click", () => { closeResults(); goPage(h.i); setTimeout(() => markIn(P[h.i], q), 50); });
    results.appendChild(b);
  }
  results.classList.add("on");
}
let findTimer = null;
findEl.addEventListener("input", () => { clearTimeout(findTimer); findTimer = setTimeout(runFind, 220); });
findEl.addEventListener("keydown", e => { if (e.key === "Enter") { runFind(); const f = results.querySelector(".r"); if (f) f.click(); } });
document.addEventListener("click", e => { if (!e.target.closest("#results, #find")) closeResults(); });

let rt = null, lastSize = [innerWidth, innerHeight];
addEventListener("resize", () => {
  clearTimeout(rt);
  rt = setTimeout(() => {
    if (binding) return;
    const m = decideMode();
    const [w0, h0] = lastSize;
    const big = Math.abs(innerWidth - w0) > 40 || Math.abs(innerHeight - h0) > 120;
    if (m !== mode || (m === "single" && big)) {
      lastSize = [innerWidth, innerHeight];
      const vis = visiblePages(); rebuild(anchorOf(vis[vis.length - 1]));
    } else fit();
  }, 300);
});

(async () => {
  try { await Promise.race([document.fonts.ready, new Promise(r => setTimeout(r, 3500))]); } catch (e) {}
  const h = decodeURIComponent(location.hash || "");
  const at = h.startsWith("#at=") ? h.slice(4) : null;
  await rebuild(at);
})();
