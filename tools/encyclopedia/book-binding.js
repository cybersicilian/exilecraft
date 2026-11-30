const D = JSON.parse(document.getElementById("book-data").textContent);
const $ = (s, r = document) => r.querySelector(s);
const book = $("#book"), wrap = $("#book-wrap"), inner = $("#book-inner"), slotL = $("#slotL"), slotR = $("#slotR");
const leaf = $("#leaf"), measure = $("#measure");
const BAR_H = 60;
const reduceMotion = matchMedia("(prefers-reduced-motion: reduce)").matches;
const ROMAN = ["", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV"];
const roman = n => { const v = [[1000,"m"],[900,"cm"],[500,"d"],[400,"cd"],[100,"c"],[90,"xc"],[50,"l"],[40,"xl"],[10,"x"],[9,"ix"],[5,"v"],[4,"iv"],[1,"i"]]; let s = ""; for (const [a, r] of v) while (n >= a) { s += r; n -= a; } return s; };
const store = { get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch (e) {} } };
const KEY = "compendium-ribbon";

// ------------------------------------------------------------ ornaments
const EMBLEM = (fill = "currentColor") => {
  // gear-tooth ring around a falling star: the coin's mark, and the book's
  let teeth = "";
  for (let i = 0; i < 16; i++) { const a = i * 22.5; teeth += `<rect x="46" y="3" width="8" height="10" rx="1" transform="rotate(${a} 50 50)"/>`; }
  return `<svg viewBox="0 0 100 100" aria-hidden="true"><g fill="${fill}">${teeth}<path fill-rule="evenodd" d="M50 10a40 40 0 1 1 0 80a40 40 0 1 1 0-80zm0 7a33 33 0 1 0 0 66a33 33 0 1 0 0-66z"/>
  <path d="M46 26l4.6 10 10.9 1.2-8.1 7.4 2.2 10.8-9.6-5.5-9.6 5.5 2.2-10.8-8.1-7.4 10.9-1.2z"/>
  <circle cx="60" cy="62" r="3.2"/><circle cx="66" cy="69" r="2.4"/><circle cx="71" cy="75" r="1.7"/></g></svg>`;
};
const ORN = `<svg class="ornament" viewBox="0 0 220 26" aria-hidden="true"><g fill="none" stroke="currentColor" stroke-width="1"><path d="M4 13h78M138 13h78"/><path d="M82 13c8-9 18-9 22 0M138 13c-8-9-18-9-22 0" /><path d="M82 13c8 9 18 9 22 0M138 13c-8 9-18 9-22 0"/></g><g fill="currentColor"><circle cx="110" cy="13" r="6.5" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M110 7.6l1.6 3.4 3.7.4-2.8 2.5.8 3.7-3.3-1.9-3.3 1.9.8-3.7-2.8-2.5 3.7-.4z"/><circle cx="4" cy="13" r="1.6"/><circle cx="216" cy="13" r="1.6"/></g></svg>`;
const leafSvg = `<svg viewBox="0 0 60 60" aria-hidden="true"><g fill="currentColor"><circle cx="30" cy="30" r="5"/><path d="M30 6c4 8 4 12 0 18c-4-6-4-10 0-18zM30 54c4-8 4-12 0-18c-4 6-4 10 0 18zM6 30c8-4 12-4 18 0c-6 4-10 4-18 0zM54 30c-8-4-12-4-18 0c6 4 10 4 18 0z"/></g></svg>`;

// ------------------------------------------------------------ page factory
let mode = null, PW = 560, PH = 800;
function mkPage(kind, html, { head = false } = {}) {
  const p = document.createElement("section");
  p.className = "page " + kind + (mode === "spread" ? " recto" : " single");
  if (head) {
    p.innerHTML = '<header class="pg-head"><span class="rh-a"></span><span class="rh-b"></span></header><div class="pg-body"></div><footer class="pg-foot"><span class="folio"></span></footer>';
  } else if (html != null) {
    p.innerHTML = html;
  }
  return p;
}
const bodyOf = p => p.querySelector(".pg-body");

// ------------------------------------------------------------ measuring and splitting
function fits(box) {
  const last = box.lastElementChild;
  if (!last) return true;
  return last.getBoundingClientRect().bottom <= box.getBoundingClientRect().bottom + 0.5 &&
         last.getBoundingClientRect().right <= box.getBoundingClientRect().right + 1;
}
function tokenize(h) { return h.match(/<[^>]+>|[^<\s]+\s*|\s+/g) || []; }
function countWords(t) { return t.filter(x => x[0] !== "<" && x.trim()).length; }
function splitTokens(toks, n) {
  const stack = []; let words = 0, i = 0, first = "";
  for (; i < toks.length; i++) {
    const t = toks[i];
    if (t[0] === "<") {
      if (t[1] === "/") stack.pop();
      else if (!/\/>$/.test(t) && !/^<(br|img|hr|wbr)\b/i.test(t)) stack.push(t);
      first += t;
    } else {
      if (t.trim()) { if (words >= n) break; words++; }
      first += t;
    }
  }
  const close = stack.slice().reverse().map(t => "</" + t.match(/^<([a-z0-9]+)/i)[1] + ">").join("");
  return [first + close, stack.join("") + toks.slice(i).join("")];
}
// Put as much of el's text as fits into a clone appended to holder. Returns the clone, or null.
function splitText(el, holder, box) {
  const toks = tokenize(el.innerHTML), total = countWords(toks);
  if (total < 14) return null;
  const part = el.cloneNode(false);
  holder.appendChild(part);
  let lo = 6, hi = total - 5, best = 0;
  while (lo <= hi) {
    const mid = (lo + hi) >> 1;
    part.innerHTML = splitTokens(toks, mid)[0];
    if (fits(box)) { best = mid; lo = mid + 1; } else hi = mid - 1;
  }
  if (!best) { holder.removeChild(part); return null; }
  const [a, b] = splitTokens(toks, best);
  part.innerHTML = a; el.innerHTML = b;
  el.removeAttribute("id"); el.classList.remove("lede"); el.classList.add("cont");
  return part;
}
function splitTable(t, box) {
  const rows = [...t.tBodies[0].rows];
  if (rows.length < 4) return null;
  const part = t.cloneNode(false);
  part.appendChild(t.tHead.cloneNode(true));
  const tb = document.createElement("tbody"); part.appendChild(tb);
  const cap = t.querySelector("caption"); if (cap) part.insertBefore(cap.cloneNode(true), part.firstChild);
  box.appendChild(part);
  let k = 0;
  while (k < rows.length - 2) { tb.appendChild(rows[k]); if (!fits(box)) { t.tBodies[0].insertBefore(rows[k], t.tBodies[0].firstChild); break; } k++; }
  // no lonely rows: at least two on each side of the break
  if (k < 2) { while (tb.rows.length) t.tBodies[0].insertBefore(tb.rows[tb.rows.length - 1], t.tBodies[0].firstChild); box.removeChild(part); return null; }
  if (!t.querySelector("caption")) { const c = document.createElement("caption"); c.textContent = "continued"; t.insertBefore(c, t.firstChild); }
  return part;
}
function splitList(l, box) {
  const items = [...l.children];
  const part = l.cloneNode(false); part.removeAttribute("id");
  box.appendChild(part);
  let k = 0;
  while (k < items.length) { part.appendChild(items[k]); if (!fits(box)) { l.insertBefore(items[k], l.firstChild); break; } k++; }
  let partial = false;
  if (k < items.length) {
    const li = l.firstElementChild;
    if (splitText(li, part, box)) { li.classList.add("cont"); partial = true; }
  }
  if (!part.children.length) { box.removeChild(part); return null; }
  // the continued item keeps its number (hidden); the next one carries on from there
  if (l.tagName === "OL") l.start = (part.start || 1) + part.children.length - (partial ? 1 : 0);
  return part;
}
function trySplit(el, box) {
  if (el.tagName === "TABLE") return splitTable(el, box);
  if (el.tagName === "UL" || el.tagName === "OL") return splitList(el, box);
  if (el.tagName === "P" && !el.classList.contains("formula")) return splitText(el, box, box);
  return null;
}
const isHeadish = el => el && (/^H[2-4]$/.test(el.tagName) || el.classList.contains("kwn"));
const frame = () => new Promise(r => requestAnimationFrame(() => r()));

// Flow a list of detached block elements over as many pages as needed.
async function flow(blocks, makePage, progress) {
  const pages = [];
  let page = makePage(0), box = bodyOf(page);
  measure.appendChild(page);
  const next = () => {
    const carry = [];
    while (box.children.length > 1 && isHeadish(box.lastElementChild)) carry.unshift(box.removeChild(box.lastElementChild));
    pages.push(page); measure.removeChild(page);
    page = makePage(pages.length); box = bodyOf(page); measure.appendChild(page);
    carry.forEach(c => box.appendChild(c));
  };
  const queue = blocks.slice();
  let count = 0;
  while (queue.length) {
    const el = queue.shift();
    box.appendChild(el);
    if (++count % 60 === 0) { progress && progress(); await frame(); }
    if (fits(box)) continue;
    box.removeChild(el);
    const head = trySplit(el, box);
    if (head) { next(); queue.unshift(el); continue; }
    const onlyHeads = [...box.children].every(isHeadish);
    if (onlyHeads) {
      // nothing else on this page and it still does not fit: let it run to the foot
      box.appendChild(el); next(); continue;
    }
    next(); queue.unshift(el);
  }
  pages.push(page); measure.removeChild(page);
  return pages;
}

// ------------------------------------------------------------ the fixed pages
function coverPage() {
  const p = mkPage("leather cover", `<div class="cover-hinge"></div><div class="gilt-frame"></div>
    <div class="corner tr"></div><div class="corner br"></div><div class="clasp"></div>
    <div class="cover-in">
      <div class="cv-top gilt">The</div>
      <div class="cv-title gilt">${esc(D.meta.title.replace(/^The\s+/i, ""))}</div>
      <div class="cv-sub gilt">${esc(cap(D.meta.subtitle))}</div>
      <div class="cv-emblem gilt" style="color:#e9be45">${EMBLEM("#e9be45")}</div>
      <div class="cv-foot gilt">Friendsgiving · MMXXVII</div>
      <div class="cv-open">Turn the cover to begin</div>
    </div>`);
  p.dataset.kind = "cover";
  return p;
}
function backCoverPage() {
  const p = mkPage("leather back-cover", `<div class="cover-hinge"></div><div class="gilt-frame"></div>
    <div class="corner tl"></div><div class="corner bl"></div>
    <div class="cover-in"><div class="cv-emblem blind" style="color:#b98252">${EMBLEM("#b98252")}</div>
    <div class="cv-foot blind" style="color:#b98252">Set and bound at the Sunken Foundry</div></div>`);
  p.dataset.kind = "back";
  return p;
}
const endpaper = () => { const p = mkPage("endpaper", ""); p.dataset.kind = "endpaper"; return p; };
function blankPage() { const p = mkPage("blank", `<div class="blank-orn">${leafSvg}</div>`); p.dataset.kind = "blank"; return p; }
function flyleaf() {
  const p = mkPage("plain flyleaf", `<div class="bookplate"><div class="ex">Ex Libris</div><div class="emblem">${EMBLEM()}</div>
    <div class="owner">An exile of the Starfall</div><div class="line"></div><div class="hint">Turn the page by clicking its edge, swiping, or with the arrow keys</div></div>`);
  p.dataset.kind = "flyleaf";
  return p;
}
function platePage(pl) {
  const p = mkPage("plain plate", `<div class="plate-wrap" id="${esc(pl.id)}"><div class="plate-num">Plate ${esc(pl.numeral || "")}</div>
    <div class="plate-mount"><img src="${pl.src}" alt="${esc(pl.title)}"></div>
    <div class="plate-title">${esc(pl.title)}</div><div class="plate-cap">${esc(pl.caption)}</div>
    <div class="plate-src">From the Art Gallery · approved concept</div></div>`);
  p.dataset.kind = "plate";
  return p;
}
function titlePage() {
  const m = D.meta;
  const p = mkPage("plain title", `<div class="title-page"><div class="t-the">The</div><h1>${esc(m.title.replace(/^The\s+/i, ""))}</h1>
    <div class="t-sub">${esc(cap(m.subtitle))}</div><div class="emblem">${EMBLEM()}</div>
    <div class="t-by">${esc(m.byline || "")}</div><div class="t-rule"></div>
    <div class="t-imprint">${esc(m.imprint || "")}</div><div class="t-date">Edition of ${esc(m.builtLong)}</div></div>`);
  p.dataset.kind = "title";
  return p;
}
function editionPage() {
  const m = D.meta;
  const rows = D.chapters.map(c => `<dt>${ROMAN[c.num]}</dt><dd>${esc(c.title)} <span style="color:var(--ink-faint)">· the ${esc(c.tab)} tab</span></dd>`).join("");
  const p = mkPage("plain edition-p", `<div class="edition"><h2>About this edition</h2>
    <p>This book is the pack's design document, set as an encyclopaedia. Each chapter is one tab of the document, printed whole, in the document's own order. Nothing here is new: where this book and the document differ, the document is right and this edition is out of date.</p>
    <dl>${rows}</dl>
    <p>Numbers marked as first drafts in the document are first drafts here too. Diagrams that live in the document appear as figure notes. The plates are concept art the Art Gallery has approved.</p>
    <p>The book is printed from the document by a script in the pack repository (<code>tools/encyclopedia</code>), so a new edition follows each change to the design.</p>
    <p style="margin-top:.6em"><a class="ext" href="${esc(m.source.url)}" target="_blank" rel="noopener">Open the design document</a> · <a class="ext" href="${esc(m.gallery_url || "#")}" target="_blank" rel="noopener">Open the Art Gallery</a></p>
    <p style="color:var(--ink-faint);font-style:italic;margin-top:1.4em">Printed ${esc(m.builtLong)}.</p></div>`);
  p.dataset.kind = "edition";
  return p;
}
function esc(s) { return String(s ?? "").replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c])); }
function cap(s) { s = String(s || ""); return s.charAt(0).toUpperCase() + s.slice(1); }

// ------------------------------------------------------------ assembling the book
let P = [], anchorPage = new Map(), folio = [], firstBody = 0, chapterStart = {}, indexStart = 0, texts = [];
const spread = () => mode === "spread";

async function bind(onProgress) {
  P = []; anchorPage = new Map(); chapterStart = {};
  const push = p => { P.push(p); return p; };
  const padTo = parity => { if (spread() && P.length % 2 !== parity) push(blankPage()); };
  const totalBlocks = D.chapters.reduce((a, c) => a + (c.html.match(/<\/(p|h\d|table|ul|ol|figure)>/g) || []).length, 0) + D.index.length / 3;
  let done = 0;
  const tick = n => { done += n; onProgress(Math.min(.98, done / totalBlocks)); };

  push(coverPage());
  push(endpaper());
  push(flyleaf());
  const frontis = D.plates.find(x => x.place === "frontispiece");
  if (frontis) push(platePage(frontis)); else if (spread()) push(blankPage());
  push(titlePage());
  push(editionPage());

  // contents
  padTo(0);
  const tocBlocks = [];
  const tt = document.createElement("div"); tt.className = "sec-title kwn"; tt.innerHTML = `<div class="k">Contents</div>${ORN}`; tocBlocks.push(tt);
  for (const pl of D.plates) {
    // plates are listed with the chapter they face
  }
  for (const c of D.chapters) {
    const a = document.createElement("a"); a.className = "toc-ch"; a.dataset.go = c.id; a.href = "#" + c.id;
    a.innerHTML = `<span class="n">${ROMAN[c.num]}.</span><span class="t">${esc(c.title)}</span><span class="p"></span>`;
    tocBlocks.push(a);
    const deep = c.sections.filter(s => s.lvl === 2).length < 12;
    for (const s of c.sections) {
      if (s.lvl === 3 && !deep) continue;
      const r = document.createElement("a"); r.className = "toc-sec" + (s.lvl === 3 ? " sub" : ""); r.dataset.go = s.id; r.href = "#" + s.id;
      r.innerHTML = `<span class="t">${esc(s.title)}</span><span class="p"></span>`;
      tocBlocks.push(r);
    }
  }
  const ixRow = document.createElement("a"); ixRow.className = "toc-ch"; ixRow.dataset.go = "index"; ixRow.href = "#index";
  ixRow.innerHTML = `<span class="n"></span><span class="t">Index</span><span class="p"></span>`; tocBlocks.push(ixRow);
  const tocPages = await flow(tocBlocks, () => mkPage("toc", null, { head: true }));
  tocPages.forEach(p => { p.dataset.kind = "toc"; p.dataset.rh = "Contents"; push(p); });

  // chapters
  for (const c of D.chapters) {
    const plate = D.plates.find(x => x.place === "before:" + c.id);
    if (plate) { padTo(1); push(platePage(plate)); } else padTo(0);
    const holder = document.createElement("div"); holder.innerHTML = c.html;
    const blocks = [...holder.children];
    const head = document.createElement("div"); head.className = "ch-head kwn"; head.id = c.id;
    head.innerHTML = `<div class="ch-num">Chapter ${ROMAN[c.num]}</div><div class="ch-title">${esc(c.title)}</div>${c.subtitle ? `<div class="ch-sub">${esc(c.subtitle)}</div>` : ""}${ORN}<div class="ch-from">from the ${esc(c.tab)} tab</div>`;
    const firstP = blocks.find(b => b.tagName === "P"); if (firstP && blocks.indexOf(firstP) < 3) firstP.classList.add("lede");
    blocks.unshift(head);
    let lastCount = 0;
    const pages = await flow(blocks, i => mkPage(i === 0 ? "text opener" : "text", null, { head: true }), () => tick(60));
    tick(Math.max(0, blocks.length - lastCount));
    chapterStart[c.id] = P.length;
    if (!firstBody) firstBody = P.length;
    let sec = "";
    pages.forEach((p, i) => {
      p.dataset.kind = i === 0 ? "opener" : "text";
      p.dataset.ch = c.id;
      const h2 = p.querySelector(".pg-body h2");
      p.dataset.secStart = sec;
      if (h2) sec = h2.textContent;
      p.dataset.sec = p.dataset.secStart || sec;
      push(p);
    });
  }
  firstBody = chapterStart[D.chapters[0]?.id] ?? P.length;

  assignFolios();
  P.forEach((p, i) => { for (const el of p.querySelectorAll("[id]")) if (!anchorPage.has(el.id)) anchorPage.set(el.id, i); });
  // index
  padTo(0);
  indexStart = P.length;
  const ixPages = await buildIndex(() => tick(30));
  ixPages.forEach(p => push(p));
  // back matter: inside back cover on the right, the back cover on the left
  padTo(0);
  push(endpaper());
  push(backCoverPage());
  if (spread() && P.length % 2 !== 0) P.splice(P.length - 2, 0, blankPage());

  assignFolios();
  for (let i = 0; i < P.length; i++) for (const el of P[i].querySelectorAll("[id]")) if (!anchorPage.has(el.id)) anchorPage.set(el.id, i);
  anchorPage.set("index", indexStart);
  // contents page numbers
  for (const p of tocPages) for (const a of p.querySelectorAll("[data-go]")) {
    const i = anchorPage.get(a.dataset.go); a.querySelector(".p").textContent = i != null ? folio[i] : "";
  }
  // running heads, sides and folios
  P.forEach((p, i) => {
    p.classList.remove("verso", "recto", "single");
    p.classList.add(spread() ? (i % 2 ? "verso" : "recto") : "single");
    p.setAttribute("aria-label", folio[i] ? "Page " + folio[i] : (p.dataset.kind || "page"));
    const head = p.querySelector(".pg-head");
    if (head) {
      const a = head.querySelector(".rh-a"), b = head.querySelector(".rh-b");
      const ch = D.chapters.find(c => c.id === p.dataset.ch);
      let ta = "", tb = "";
      if (p.dataset.kind === "opener") { ta = ""; tb = ""; }
      else if (ch) { ta = `${ROMAN[ch.num]} · ${ch.title}`; tb = p.dataset.sec || ch.title; }
      else { ta = D.meta.title; tb = p.dataset.rh || ""; }
      if (spread()) {
        if (i % 2) { a.textContent = ta; b.textContent = ""; } else { a.textContent = ""; b.textContent = tb; }
        if (!ch && p.dataset.rh) { if (i % 2) a.textContent = D.meta.title; else b.textContent = p.dataset.rh; }
      } else { a.textContent = ch ? ta : D.meta.title; b.textContent = ch ? (p.dataset.kind === "opener" ? "" : tb) : (p.dataset.rh || ""); }
      if (!a.textContent && !b.textContent) head.innerHTML = "";
    }
    const f = p.querySelector(".folio"); if (f) f.textContent = folio[i] || "";
  });
  texts = P.map(p => {
    const w = document.createTreeWalker(p, NodeFilter.SHOW_TEXT), out = [];
    while (w.nextNode()) out.push(w.currentNode.nodeValue);
    return out.join(" ").replace(/\s+/g, " ").replace(/ ([.,;:)])/g, "$1");
  });
}

function assignFolios() {
  folio = P.map(() => "");
  let t = P.findIndex(p => p.dataset.kind === "title");
  for (let i = t; i >= 0 && i < firstBody; i++) folio[i] = roman(i - t + 1);
  for (let i = firstBody; i < P.length; i++) {
    const k = P[i].dataset.kind;
    if (k === "endpaper" || k === "back") break;
    folio[i] = String(i - firstBody + 1);
  }
}

async function buildIndex(progress) {
  const entries = [];
  let letter = "";
  for (const e of D.index) {
    const pages = [...new Set(e.r.map(id => anchorPage.get(id)).filter(i => i != null))].sort((a, b) => a - b);
    if (!pages.length) continue;
    const L = (e.t.replace(/^(the|a|an)\s+/i, "").match(/[A-Za-z0-9]/) || ["#"])[0].toUpperCase();
    if (L !== letter) { letter = L; const h = document.createElement("div"); h.className = "ix-l kwn"; h.textContent = /[0-9]/.test(L) ? "#" : L; entries.push(h); }
    const d = document.createElement("div"); d.className = "ix-e";
    d.innerHTML = esc(e.t) + ", " + pages.map(i => `<a href="#" data-page="${i}" data-go="${esc(e.r[0])}">${folio[i] || "·"}</a>`).join(", ");
    // link each number to its own anchor
    const links = d.querySelectorAll("a");
    pages.forEach((pi, j) => { const id = e.r.find(r => anchorPage.get(r) === pi); if (id) links[j].dataset.go = id; });
    entries.push(d);
  }
  // pages with two columns (one in single mode)
  const pages = [];
  const cols = spread() ? 2 : 1;
  let first = true, page, colsEl, col, colN = 0;
  const newPage = () => {
    page = mkPage("index", null, { head: true }); page.dataset.kind = "index"; page.dataset.rh = "Index";
    const box = bodyOf(page);
    if (first) {
      box.innerHTML = `<div class="sec-title" id="index-title"><div class="k">Index</div>${ORN}</div><div class="ix-note">Headings, and the first column of every table: the things the document names.</div>`;
      first = false;
    }
    colsEl = document.createElement("div"); colsEl.className = "ix-cols"; box.appendChild(colsEl);
    measure.appendChild(page);
    const avail = box.getBoundingClientRect().bottom - colsEl.getBoundingClientRect().top;
    colsEl.style.height = avail + "px";
    colN = 0; col = document.createElement("div"); col.className = "ix-col"; colsEl.appendChild(col);
  };
  const nextCol = () => {
    const carry = [];
    while (col.children.length > 1 && isHeadish(col.lastElementChild)) carry.unshift(col.removeChild(col.lastElementChild));
    colN++;
    if (colN >= cols) { measure.removeChild(page); pages.push(page); newPage(); }
    else { col = document.createElement("div"); col.className = "ix-col"; colsEl.appendChild(col); }
    carry.forEach(c => col.appendChild(c));
  };
  newPage();
  let n = 0;
  for (const el of entries) {
    col.appendChild(el);
    if (++n % 120 === 0) { progress(); await frame(); }
    if (!fits(col)) { col.removeChild(el); if (!col.children.length) { col.appendChild(el); nextCol(); continue; } nextCol(); col.appendChild(el); }
  }
  measure.removeChild(page); pages.push(page);
  if (pages[0]) pages[0].querySelector(".sec-title").id = "index-title";
  return pages;
}

