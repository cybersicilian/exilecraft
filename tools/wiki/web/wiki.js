/* Starfall Wiki: the small script every static page shares. Pages are complete without it; it adds the theme
   toggle, the mobile menu, search (its index loads on first use), cycling tag slots, act filters and the
   main page's decoration. Old single-page links (index.html#slug) redirect to slug.html. */
(() => {
"use strict";
const $ = (s, el = document) => el.querySelector(s);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

/* ------------------------------------------------ old links */
if (location.hash.length > 1 && /(^|\/)(index\.html)?$/.test(location.pathname)) {
  const s = decodeURIComponent(location.hash.slice(1));
  if (/^[a-z0-9-]+$/.test(s) && s !== "main" && !document.getElementById(s)) location.replace(s === "all" ? "all.html" : s + ".html");
}

// Pagination can shift as the pack adds methods. Follow a surviving recipe
// to its current grid without loading the crafting book on ordinary articles.
async function movedRecipe() {
  const id = location.hash.slice(1);
  if (!/^recipe-[a-z0-9-]+$/.test(id) || document.getElementById(id)) return;
  try {
    const map = await fetch("recipe-routes.json").then(r => r.json());
    if (location.hash !== "#" + id) return;
    const page = map[id];
    if (page && /^[a-z0-9-]+\.html$/.test(page) && !location.pathname.endsWith("/" + page)) {
      location.replace(page + "#" + id);
    } else {
      document.getElementById("crafting")?.scrollIntoView();
    }
  } catch { /* The local article already lists the available methods. */ }
}
movedRecipe();
window.addEventListener("hashchange", movedRecipe);

/* ------------------------------------------------ search */
let IDX = null;
function index() { // [title, slug, kind, icon, ids, optional guide topics] for every page; loaded once, on first use
  if (!IDX) IDX = fetch("search.json").then(r => r.json()).then(rows => rows.map(r => ({
    t: r[0], s: r[1], k: r[2], i: r[3], l: r[0].toLowerCase(), id: (r[4] || "").toLowerCase(), topics: r[5] || ""
  }))).catch(error => { IDX = null; throw error; });
  return IDX;
}

/* ------------------------------------------------ #id/<namespace>:<path>, from the game's look-up key (Exile Core WikiLookup) */
if (location.hash.startsWith("#id/")) {
  const rid = decodeURIComponent(location.hash.slice(4)).toLowerCase();
  index().then(all => {
    const p = all.find(r => r.id.split(" ").includes(rid));
    location.replace(p ? p.s + ".html" : "search.html?q=" + encodeURIComponent(rid.split(":").pop().replace(/_/g, " ")));
  });
}
function score(p, q, words) {
  const t = p.l;
  if (q.includes(":") && p.id.split(" ").includes(q)) return 110;
  let s = 0;
  if (t === q || t === "the " + q) s = 100; else if (t.startsWith(q)) s = 80; else if (t.split(/[\s'-]+/).some(w => w.startsWith(q))) s = 60;
  else if (words.length > 1 && words.every(w => t.split(/[\s'-]+/).some(x => x.startsWith(w)))) s = 55;
  else if (t.includes(q)) s = 45; else if (p.id.includes(q)) s = 35;
  else if (words.length > 1 && words.every(w => t.includes(w))) s = 40;
  else { let j = 0; for (const ch of t) if (ch === q[j]) j++; if (j === q.length && q.length > 2) s = 10; }
  if (p.topics && q.length >= 3 && s < 90) {
    const terms = words.filter(w => !/^(a|an|the|how|do|does|can|i|my|to|where|is|are|in|for|make|get|find|what|why|on|of|it)$/.test(w));
    const tokens = (t + " " + p.topics).split(/[\s'-]+/);
    if (terms.length && terms.every(w => tokens.includes(w))) {
      s = Math.max(s, (" " + p.topics + " ").includes(" " + q + " ") ? 88 : 75);
    }
  }
  // A task like "first night" can also be a Ledger title. Keep the guide above the map entry.
  if (p.k.startsWith("Advancement")) s = Math.min(s, 86);
  if (p.k === "Disambiguation" && s === 100) return 105;
  if (p.k.startsWith("Material") && s === 100) s += 1;
  return s ? s + (p.k.startsWith("Perk") ? -3 : 0) - t.length / 100 : 0;
}
async function search(q, lim) {
  q = q.trim().toLowerCase().replace(/^the\s+/, "").replace(/[?!.]+$/, "");
  if (!q) return [];
  const words = q.split(/\s+/), out = [];
  for (const p of await index()) { const s = score(p, q, words); if (s) out.push([s, p]); }
  return out.sort((a, b) => b[0] - a[0]).slice(0, lim).map(x => x[1]);
}
function slot(p) {
  const symbol = p.s === "recipe-chain" ? '<span class="chain-symbol" aria-hidden="true"></span>' : "";
  const icon = p.i ? '<img src="icons/' + esc(p.i) + '" alt="" loading="lazy">' : symbol;
  return '<span class="slot">' + icon + '</span>';
}
function rows(list) {
  return `<div class="tw"><table class="wt list"><thead><tr><th>Page</th><th>Type</th></tr></thead><tbody>${list.map(p =>
    `<tr><td><a class="il" href="${esc(p.s)}.html">${slot(p)}<span>${esc(p.t)}</span></a></td><td>${esc(p.k)}</td></tr>`).join("")}</tbody></table></div>`;
}
function setupSearch() {
  const q = $("#q"), box = $("#sugg");
  if (!q) return;
  let sel = -1, list = [], seq = 0;
  const close = () => {
    seq++;
    sel = -1;
    list = [];
    box.hidden = true;
    box.replaceChildren();
  };
  const draw = async () => {
    close();
    const mine = seq;
    const res = await search(q.value, 10).catch(() => []);
    if (mine !== seq) return;
    list = res;
    if (!list.length) { box.hidden = true; return; }
    box.innerHTML = list.map(p => `<a href="${esc(p.s)}.html">${slot(p)}<span>${esc(p.t)}</span><span class="k">${esc(p.k)}</span></a>`).join("");
    box.hidden = false;
  };
  q.addEventListener("focus", () => { void index().catch(() => {}); }, { once: true });
  q.addEventListener("input", draw);
  q.addEventListener("keydown", e => {
    if (e.key === "Escape") { close(); return; }
    if (box.hidden) return;
    const items = [...box.querySelectorAll("a")];
    if (e.key === "ArrowDown") { sel = Math.min(items.length - 1, sel + 1); e.preventDefault(); }
    else if (e.key === "ArrowUp") { sel = Math.max(-1, sel - 1); e.preventDefault(); }
    else if (e.key === "Enter" && sel >= 0 && list[sel]) { e.preventDefault(); location.href = list[sel].s + ".html"; return; }
    items.forEach((a, i) => a.classList.toggle("on", i === sel));
    if (e.key === "ArrowDown" || e.key === "ArrowUp") items[sel]?.scrollIntoView({block: "nearest"});
  });
  document.addEventListener("click", e => { if (!e.target.closest(".search")) close(); });
  document.addEventListener("keydown", e => {
    if (e.key === "/" && document.activeElement !== q && !/input|textarea/i.test(document.activeElement.tagName)) { e.preventDefault(); q.focus(); }
  });
}
async function resultsPage() { // search.html?q=... and the 404 page
  const out = $("#sr");
  if (!out) return;
  const meta = $("#sr-meta");
  const q = meta ? new URLSearchParams(location.search).get("q") || "" : decodeURIComponent(location.pathname.split("/").pop().replace(/\.html$/, "")).replace(/-/g, " ");
  if (meta && $("#q")) $("#q").value = q;
  const res = await search(q, meta ? 300 : 30).catch(() => null);
  if (!res) {
    if (meta) meta.textContent = "Search is unavailable.";
    out.innerHTML = '<p><a href="all.html">Browse All Categories</a></p>';
    return;
  }
  if (meta) meta.textContent = `${res.length} result${res.length === 1 ? "" : "s"} for “${q}”.`;
  out.innerHTML = res.length ? rows(res) : "<p>Nothing matches.</p>";
}
async function random() {
  if (!/random\.html$/.test(location.pathname)) return;
  const all = await index();
  location.replace(all[Math.floor(Math.random() * all.length)].s + ".html");
}

/* ------------------------------------------------ cycling tag slots */
function cyclers() {
  const els = [...document.querySelectorAll("[data-cyc]")];
  if (!els.length || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const members = [], active = new Map();
  const watch = "IntersectionObserver" in window && new IntersectionObserver(entries => {
    for (const item of entries) {
      if (item.isIntersecting) active.set(item.target, state.get(item.target));
      else active.delete(item.target);
    }
  });
  const state = new Map();
  for (const el of els) {
    const value = JSON.parse(el.dataset.cyc);
    if (Array.isArray(value)) members.push(value);
    const mem = Array.isArray(value) ? value : members[value];
    state.set(el, { el, mem, i: 0 });
    if (watch) watch.observe(el);
    else active.set(el, state.get(el));
  }
  setInterval(() => {
    if (document.hidden) return;
    for (const c of active.values()) {
      if (!c.el.isConnected || c.el.matches(":focus-within, :hover") || !c.mem?.length) continue;
      c.i = (c.i + 1) % c.mem.length;
      const [icon, name] = c.mem[c.i], s = c.el.querySelector(".slot");
      if (!s) continue;
      const n = s.querySelector(".n");
      const preview = document.createElement(icon ? "img" : "span");
      if (icon) {
        preview.src = "icons/" + icon;
        preview.alt = "";
      } else {
        preview.className = "glyph k-item";
        preview.textContent = name.trim().split(/\s+/).slice(0, 2).map(s => s[0]).join("").toUpperCase();
      }
      s.replaceChildren(preview);
      if (n) s.append(n);
      if (!c.el.hasAttribute("data-choices")) s.title = name;
    }
  }, 1200);
}

/* ------------------------------------------------ act filter on category tables */
function actFilter() {
  const f = $("#actf");
  if (!f) return;
  f.addEventListener("click", e => {
    const b = e.target.closest(".chip");
    if (!b) return;
    f.querySelectorAll(".chip").forEach(c => c.classList.toggle("on", c === b));
    const a = b.dataset.a;
    document.querySelectorAll(".wt.list tbody tr").forEach(tr => {
      if (tr.classList.contains("letter")) return;
      tr.hidden = a !== "" && tr.dataset.a !== a;
    });
    document.querySelectorAll(".wt.list tr.letter").forEach(tr => {
      let n = tr.nextElementSibling, any = false;
      while (n && !n.classList.contains("letter")) { if (!n.hidden) { any = true; break; } n = n.nextElementSibling; }
      tr.hidden = !any;
    });
  });
}

/* ------------------------------------------------ the Chemist's Chart (chart.py): the card follows pointer and focus */
function chart() {
  const t = $(".stchart");
  if (!t) return;
  const show = ev => { const g = ev.target.closest("[data-i]"), c = g && $("#el-" + g.dataset.i); if (c) $("#ptcard").innerHTML = c.innerHTML; };
  t.addEventListener("mouseover", show); t.addEventListener("focusin", show);
  const chips = $("#ptf");
  if (chips) chips.addEventListener("click", e => {
    const b = e.target.closest(".chip");
    if (!b) return;
    chips.querySelectorAll(".chip").forEach(c => c.classList.toggle("on", c === b));
    const lim = b.dataset.a === "" ? Infinity : +b.dataset.a;
    t.querySelectorAll("[data-a]").forEach(g => g.classList.toggle("later", g.dataset.a !== "" && +g.dataset.a > lim));
  });
}

/* ------------------------------------------------ decoration */
function logo() {
  const c = $("#logo");
  if (!c) return;
  const x = c.getContext("2d");
  const px = (col, pts) => { x.fillStyle = col; for (const [a, b] of pts) x.fillRect(a, b, 1, 1); };
  const ring = [];
  for (let i = 0; i < 16; i++) for (let j = 0; j < 16; j++) { const d = Math.hypot(i - 7.5, j - 7.5); if (d > 5.6 && d < 7.6) ring.push([i, j]); }
  px("#a07a32", ring);
  px("#6e5020", [[7, 0], [8, 0], [0, 7], [0, 8], [15, 7], [15, 8], [7, 15], [8, 15], [2, 2], [13, 2], [2, 13], [13, 13]]);
  px("#cfa94e", ring.filter(([i, j]) => i + j < 13));
  px("#f2faff", [[7, 7], [8, 7], [7, 8], [8, 8], [7, 5], [8, 10], [5, 8], [10, 7]]);
  px("#9fcdef", [[7, 6], [8, 9], [6, 8], [9, 7], [6, 6], [9, 9]]);
}
function sky() {
  const c = $("#sky");
  if (!c) return;
  const r = c.getBoundingClientRect(), d = Math.min(2, devicePixelRatio || 1);
  c.width = r.width * d; c.height = r.height * d;
  const x = c.getContext("2d");
  const g = x.createLinearGradient(0, 0, 0, c.height); g.addColorStop(0, "#151417"); g.addColorStop(1, "#2a2118");
  x.fillStyle = g; x.fillRect(0, 0, c.width, c.height);
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  for (let i = 0; i < 180; i++) {
    const s = rnd() < .9 ? d : 2 * d;
    x.fillStyle = rnd() < .2 ? "#9fcdef" : rnd() < .5 ? "#f8ebbd" : "#8c7853"; x.globalAlpha = .4 + rnd() * .6;
    x.fillRect(Math.floor(rnd() * c.width), Math.floor(rnd() * c.height), s, s);
  }
  x.globalAlpha = 1;
  const sx = c.width * .78, sy = c.height * .25;
  const tg = x.createLinearGradient(sx - 160 * d, sy - 60 * d, sx, sy); tg.addColorStop(0, "rgba(242,250,255,0)"); tg.addColorStop(1, "rgba(242,250,255,.9)");
  x.strokeStyle = tg; x.lineWidth = 2 * d; x.beginPath(); x.moveTo(sx - 160 * d, sy - 60 * d); x.lineTo(sx, sy); x.stroke();
  x.fillStyle = "#f2faff"; x.fillRect(sx - 2 * d, sy - 2 * d, 4 * d, 4 * d);
  const hx = c.width * .93, hy = c.height * .7, hr = 22 * d;
  x.strokeStyle = "rgba(220,100,32,.55)"; x.lineWidth = 3 * d; x.beginPath(); x.arc(hx, hy, hr, 0, Math.PI * 2); x.stroke();
  x.fillStyle = "#151417"; x.beginPath(); x.arc(hx, hy, hr - 2 * d, 0, Math.PI * 2); x.fill();
}
function theme() {
  const b = $("#theme-btn");
  if (!b) return;
  let t = null;
  try { t = localStorage.getItem("wiki-theme"); } catch (e) { /* private mode */ }
  const apply = () => {
    if (t) document.documentElement.dataset.theme = t; else delete document.documentElement.dataset.theme;
    b.textContent = t === "dark" ? "Dark" : t === "light" ? "Light" : "Auto";
  };
  apply();
  b.addEventListener("click", () => {
    t = t === null ? "dark" : t === "dark" ? "light" : null;
    try { t ? localStorage.setItem("wiki-theme", t) : localStorage.removeItem("wiki-theme"); } catch (e) { /* private mode */ }
    apply();
  });
}

// Keep links native. Start a mouse drag only after movement, and let touch scroll normally.
function advancementTree() {
  const view = $(".adv-window");
  if (!view) return;
  const root = $(".adv-node", view), info = $(".adv-info"), home = $("[data-home]");
  const center = node => {
    const plane = node.offsetParent;
    view.scrollLeft = plane.offsetLeft - view.offsetLeft + node.offsetLeft - view.clientWidth * (node === root ? .18 : .5);
    view.scrollTop = node.offsetTop - view.clientHeight / 2;
  };
  const extra = document.createElement("div");
  info.append(extra);
  let recipePreview, timer, pending;
  const explain = node => {
    clearTimeout(timer);
    pending?.abort();
    extra.replaceChildren();
    if (recipePreview) recipePreview.hidden = true;
    recipePreview = document.getElementById(node.id.replace(/^node-/, "make-"));
    if (recipePreview) recipePreview.hidden = false;
    $("b", info).textContent = node.getAttribute("aria-label");
    const copy = $(":scope > span", info);
    const key = node.id.slice(5);
    const template = document.getElementById("about-" + key);
    const runs = window.advancementNotes?.[key];
    if (template instanceof HTMLTemplateElement) copy.replaceChildren(template.content.cloneNode(true));
    else if (runs) copy.replaceChildren(...runs.map(part => {
      if (typeof part === "string") return part;
      const [href, icon, kind, name, label] = part;
      const anchor = document.createElement("a");
      anchor.className = "item-ref";
      anchor.href = href;
      anchor.dataset.name = name;
      anchor.dataset.kind = kind;
      if (icon) {
        const img = new Image();
        img.src = "icons/" + icon;
        img.alt = "";
        anchor.append(img);
      }
      anchor.append(label);
      return anchor;
    }));
    else copy.textContent = node.dataset.about || "See your Ledger for the skill requirement.";
    if (!node.hasAttribute("data-preview") || location.protocol === "file:") return;
    // Passing across a whole branch shouldn't load each recipe along the way.
    timer = setTimeout(async () => {
      pending = new AbortController();
      const {signal} = pending;
      try {
        const response = await fetch(node.href, {signal, mode: "same-origin"});
        if (!response.ok) return;
        const source = document.createElement("template");
        source.innerHTML = await response.text();
        const diagram = source.content.querySelector("#making + .step-recipe");
        if (diagram && !signal.aborted) extra.replaceChildren(diagram);
      } catch { /* The node always links to the complete step, even offline. */ }
    }, 140);
  };
  for (const node of view.querySelectorAll("a")) {
    node.addEventListener("mouseenter", () => explain(node));
    node.addEventListener("focus", () => explain(node));
  }
  const selected = $(".adv-tabs [aria-current]");
  if (selected) selected.parentElement.scrollLeft = selected.offsetLeft - selected.parentElement.offsetLeft - selected.parentElement.clientWidth / 2;
  function locate() {
    const target = $(".adv-node:target");
    center(target || root);
    if (target) explain(target);
  }
  locate();
  window.addEventListener("hashchange", locate);
  home.hidden = false;
  home.addEventListener("click", () => { center(root); explain(root); });
  let start = null;
  view.addEventListener("dragstart", e => e.preventDefault());
  view.addEventListener("pointerdown", e => {
    if (e.pointerType !== "mouse" || e.button !== 0) return;
    start = { x: e.clientX, y: e.clientY, left: view.scrollLeft, top: view.scrollTop };
  });
  view.addEventListener("pointermove", e => {
    if (!start || !(e.buttons & 1)) return;
    const dx = e.clientX - start.x, dy = e.clientY - start.y;
    if (!view.hasPointerCapture(e.pointerId)) {
      if (Math.hypot(dx, dy) < 5) return;
      view.setPointerCapture(e.pointerId);
      view.classList.add("dragging");
    }
    view.scrollTo(start.left - dx, start.top - dy);
  });
  const end = () => { start = null; view.classList.remove("dragging"); };
  window.addEventListener("pointerup", end);
  view.addEventListener("lostpointercapture", end);
}
advancementTree();


logo(); theme(); setupSearch(); cyclers(); actFilter(); chart(); sky(); resultsPage(); random();
const menu = $("#menu-btn"), rail = $("#rail");
if (menu && rail) {
  const setMenu = open => {
    rail.classList.toggle("open", open);
    menu.setAttribute("aria-expanded", String(open));
  };
  menu.addEventListener("click", () => {
    const open = !rail.classList.contains("open");
    setMenu(open);
    if (open) rail.querySelector("a")?.focus();
  });
  rail.addEventListener("keydown", event => {
    if (event.key === "Escape" && rail.classList.contains("open")) {
      setMenu(false);
      menu.focus();
    }
  });
  rail.addEventListener("click", event => {
    if (event.target.closest("a")) setMenu(false);
  });
}
})();
