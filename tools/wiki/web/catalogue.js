/* A–Z and page turns are native links. Only a filter needs the compact index for this one list. */
(() => {
"use strict";
const book = document.querySelector("article.catalogue");
if (!book || location.protocol === "file:") return;
const one = s => book.querySelector(s), all = s => [...book.querySelectorAll(s)];
const scope = one(".scope"), find = one("input"), kind = one("select"), clear = one(".reset");
const message = one(".list-message"), body = one("tbody"), alphabet = one(".alphabet");
const src = book.dataset.source, base = src.slice(0, -5), size = Number(book.dataset.size);
const buttons = all("button[data-a]");
const columns = (book.dataset.cols ?? "type act mod").split(" ").filter(Boolean);
const full = n => n.toLocaleString("en-US");
let pending = null, entries = null, act = "", version = 0;

function node(tag, name, text) {
  const el = document.createElement(tag);
  if (name) el.className = name;
  if (text != null) el.textContent = text;
  return el;
}
function rowFor([slug, title, type, label, era, mod, icon]) {
  const tr = node("tr"), link = node("a", "il"), slot = node("span", "slot");
  link.href = slug + ".html";
  if (icon) {
    const img = node("img");
    img.alt = ""; img.loading = "lazy"; img.decoding = "async"; img.src = "icons/" + icon;
    slot.append(img);
  } else {
    const initials = title.replace(/^the /i, "").split(/\s+/).slice(0, 2).map(s => s[0]).join("");
    slot.append(node("span", "glyph k-" + type, initials.toUpperCase()));
  }
  link.append(slot, node("span", "", title));
  tr.insertCell().append(link);
  if (era != null) tr.dataset.a = String(era);
  const labels = {type: label, act: era ?? "", mod};
  for (const name of columns) {
    const cell = tr.insertCell();
    cell.textContent = labels[name];
    if (name === "act") cell.className = "num";
  }
  return tr;
}
function address(n) {
  const args = new URLSearchParams();
  if (find.value.trim()) args.set("find", find.value.trim());
  if (kind?.value) args.set("kind", kind.value);
  if (act) args.set("act", act);
  if (!args.size) return base + (n > 1 ? "--p" + n : "") + ".html";
  if (n > 1) args.set("page", n);
  return base + ".html?" + args;
}
function show(n, hash, historyMode) {
  const terms = find.value.trim().toLowerCase().split(/\s+/).filter(Boolean);
  const rows = entries.filter(r => (!act || String(r.data[4]) === act) &&
    (!kind?.value || r.data[2] === kind.value) && terms.every(term => r.text.includes(term)));
  const count = rows.length, last = Math.ceil(count / size);
  n = Math.max(1, Math.min(n, last));
  const start = (n - 1) * size, end = Math.min(start + size, count);
  const range = count ? full(start + 1) + "–" + full(end) + " of " + full(count) : "0 of " + full(entries.length);
  const jumps = new Map(), seen = new Set(), content = document.createDocumentFragment();
  rows.forEach(({letter}, i) => {
    if (!jumps.has(letter)) jumps.set(letter, 1 + Math.floor(i / size));
  });
  for (const {data, letter} of rows.slice(start, end)) {
    if (!seen.has(letter)) {
      const tr = node("tr", "letter");
      tr.id = "letter-" + letter;
      const td = tr.insertCell();
      td.colSpan = 1 + columns.length; td.textContent = letter === "other" ? "#" : letter;
      content.append(tr);
      seen.add(letter);
    }
    content.append(rowFor(data));
  }
  body.replaceChildren(content);
  one(".tw").hidden = !count;
  for (const a of all("[data-jump]")) {
    const letter = a.dataset.jump;
    a.hidden = !jumps.has(letter);
    if (!a.hidden) a.href = address(jumps.get(letter)) + "#letter-" + letter;
  }
  alphabet.hidden = jumps.size < 2;
  for (const el of all(".range")) el.textContent = range;
  for (const link of all("[data-step]")) {
    const step = link.dataset.step;
    const page = step === "first" ? 1 : step === "last" ? last : n + Number(step);
    if (page >= 1 && page <= last && page !== n) {
      link.href = address(page);
      link.removeAttribute("aria-disabled");
    } else {
      link.removeAttribute("href");
      link.setAttribute("aria-disabled", "true");
    }
  }
  message.classList.toggle("sr-only", count > 0);
  message.textContent = count ? "Showing " + range + " entries." : "No matches. Try a different name or clear the filters.";
  if (historyMode) {
    try { history[historyMode](null, "", address(n) + hash); } catch { /* Browsers can throttle rapid typing. */ }
  }
  if (hash) document.getElementById(hash.slice(1))?.scrollIntoView();
}

async function apply(n = 1, hash = "", historyMode = "replaceState") {
  const current = ++version;
  for (const b of buttons) {
    b.setAttribute("aria-pressed", String(b.dataset.a === act));
    b.classList.toggle("on", b.dataset.a === act);
  }
  clear.hidden = !(find.value || kind?.value || act);
  if (!entries) {
    if (!pending && clear.hidden) {
      message.textContent = "";
      if (historyMode) history[historyMode](null, "", address(Number(book.dataset.number)));
      return;
    }
    book.setAttribute("aria-busy", "true");
    message.textContent = "Filtering the full list…";
    try {
      pending ??= fetch(src).then(r => {
        if (!r.ok) throw new Error("Missing catalogue");
        return r.json();
      }).then(data => data.map(row => {
        const title = row[1].toLowerCase().replace(/^the /, "");
        const letter = /^[a-z]/.test(title) ? title[0].toUpperCase() : "other";
        return {data: row, letter, text: [row[1], row[3], row[5]].join(" ").toLowerCase()};
      }));
      entries = await pending;
    } catch {
      pending = null;
      if (current === version) {
        message.textContent = clear.hidden ? "" : "Filter unavailable. Use the letter links or page arrows to browse.";
      }
      return;
    } finally {
      if (current === version) book.removeAttribute("aria-busy");
    }
  }
  if (current === version) show(n, hash, historyMode);
}
function restore() {
  const args = new URLSearchParams(location.search);
  find.value = args.get("find") || "";
  if (kind) kind.value = args.get("kind") || "";
  if (kind && kind.selectedIndex < 0) kind.selectedIndex = 0;
  act = buttons.find(b => b.dataset.a === args.get("act"))?.dataset.a || "";
  const page = Number(args.get("page") || book.dataset.number);
  apply(Number.isSafeInteger(page) ? page : 1, location.hash, "");
}

scope.hidden = false;
find.addEventListener("input", () => apply());
kind?.addEventListener("change", () => apply());
for (const b of buttons) b.addEventListener("click", () => { act = b.dataset.a; apply(); });
clear.addEventListener("click", () => {
  find.value = act = "";
  if (kind) kind.selectedIndex = 0;
  apply(); find.focus();
});
book.addEventListener("click", event => {
  const link = event.target.closest("a[data-step], a[data-jump]");
  if (!link?.hasAttribute("href") || !entries || clear.hidden ||
      event.altKey || event.metaKey || event.ctrlKey || event.shiftKey || event.button) return;
  event.preventDefault();
  const url = new URL(link.href);
  apply(Number(url.searchParams.get("page") || 1), url.hash, "pushState");
  if (!url.hash) one(".list-nav").scrollIntoView({block: "start"});
});
window.addEventListener("popstate", restore);
restore();
})();

(() => {
"use strict";
const $ = (selector, root) => root.querySelector(selector);
// Shared inventory lists work under file:// too. This only runs when a
// reader asks for further rows, keeping the graph off ordinary articles.
const pendingLists = new Map();
window.inventoryUses = (key, rows) => {
  const resolve = pendingLists.get(key);
  pendingLists.delete(key);
  resolve?.(rows);
};
function inventoryRows(key) {
  return new Promise((resolve, reject) => {
    if (!/^[0-9a-f]{20}$/.test(key)) return reject(new Error("Unknown inventory list"));
    const script = document.createElement("script");
    pendingLists.set(key, resolve);
    script.src = "uses/" + key + ".js";
    script.onload = script.onerror = () => {
      script.remove();
      if (pendingLists.delete(key)) reject(new Error("Missing inventory list"));
    };
    document.head.append(script);
  });
}
/* A local search covers every page of a long table. Keep native paging usable if the index is unavailable. */
function lookup(section) {
  const extra = section.dataset.uses;
  const scope = $(".scope", section), results = extra ? section : $(".matches", section);
  const original = $(".unfiltered", section);
  if (!results || (!extra && results.dataset.rows && location.protocol === "file:")) return;
  const key = section.id || "find";
  const input = $("input", scope), clear = $(".reset", scope), more = $(".more", results);
  const body = $("tbody", results), status = $("[role=status]", results);
  const normalize = text => text.toLowerCase().replace(/[-_]/g, " ").replace(/\s+/g, " ").trim();
  let matching = [], pending, sequence = 0, count = 0;
  async function download() {
    if (extra) return inventoryRows(extra);
    const response = await fetch(results.dataset.rows, {mode: "same-origin"});
    if (!response.ok) throw new Error("Missing table");
    return response.json();
  }
  async function load() {
    let rows;
    if (extra || results.dataset.rows) {
      const template = document.createElement("template");
      template.innerHTML = "<table><tbody>" + (await download()).join("") + "</tbody></table>";
      rows = template.content.querySelector("tbody").rows;
    } else {
      // Short reference tables have every row on the page. Keep the grouped originals for Clear.
      rows = Array.from(original.querySelectorAll("tbody > tr"), row => row.cloneNode(true));
    }
    return Array.from(rows, row => {
      const text = [...row.cells].map(cell => cell.textContent);
      for (const cell of row.querySelectorAll(".gs[aria-label]")) text.push(cell.getAttribute("aria-label"));
      for (const tag of row.querySelectorAll("[data-tag]")) {
        const label = tag.querySelector("strong")?.textContent || tag.getAttribute("aria-label") || "";
        text.push(RecipeChoices.tagTerms({id: tag.dataset.tag, label}));
      }
      return {row, text: normalize(text.join(" "))};
    });
  }
  function append() {
    for (const {row} of matching.slice(count, count + 24)) body.append(row);
    count = body.rows.length;
    status.textContent = count ? "Showing " + count + " of " + matching.length + (matching.length === 1 ? " match" : " matches") : "No matches. Try a shorter name.";
    more.hidden = count >= matching.length;
    $(".tw", results).hidden = !count;
  }
  async function filter() {
    const request = ++sequence, q = normalize(input.value);
    const url = new URL(location.href);
    if (q) url.searchParams.set(key, input.value);
    else url.searchParams.delete(key);
    try { history.replaceState(history.state, "", url); } catch { /* Back still works without a saved query. */ }
    clear.hidden = !q;
    if (!extra) {
      results.hidden = !q;
      original.hidden = Boolean(q);
      if (!q) return;
      body.replaceChildren();
      $(".tw", results).hidden = true;
    }
    more.hidden = true;
    status.textContent = q ? "Searching…" : "Loading recipes…";
    try {
      pending ??= load();
      const rows = await pending;
      if (request !== sequence) return;
      if (extra) body.replaceChildren();
      const terms = q.split(" ");
      matching = rows.filter(entry => terms.every(term => entry.text.includes(term)));
      count = 0;
      append();
    } catch {
      if (request !== sequence) return;
      pending = null;
      if (extra) {
        status.textContent = "Couldn’t load the recipes.";
        more.textContent = "Retry";
        more.hidden = false;
      } else {
        status.textContent = "Filter unavailable. Browse the table below.";
        original.hidden = false;
      }
    }
  }
  scope.hidden = false;
  input.addEventListener("input", filter);
  clear.addEventListener("click", () => { input.value = ""; filter(); input.focus(); });
  more.addEventListener("click", () => {
    if (extra && !pending) {
      more.textContent = "Show More";
      filter();
    } else append();
  });
  input.value = new URLSearchParams(location.search).get(key) || "";
  if (input.value) filter();
}
document.querySelectorAll(".lookup").forEach(lookup);
})();
