// @ts-check
/** Small helpers for building the page: elements, icon buttons, editable table cells. */

/**
 * @param {string} tag
 * @param {Record<string, string|number|boolean|((e: Event) => void)>} [attrs]
 * @param {(Node|string|null|undefined|false)[]} [kids]
 * @returns {HTMLElement}
 */
export function el(tag, attrs = {}, kids = []) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (typeof v === "function") e.addEventListener(k.replace(/^on/, ""), v);
    else if (k === "class") e.className = String(v);
    else if (typeof v === "boolean") { if (v) e.setAttribute(k, ""); }
    else e.setAttribute(k, String(v));
  }
  for (const k of kids) if (k !== null && k !== undefined && k !== false) e.append(k);
  return e;
}

/**
 * An icon button: the icon shows, the words show on hover.
 * @param {string} icon @param {string} title @param {() => void} onClick @param {string} [cls]
 */
export function iconButton(icon, title, onClick, cls = "icon") {
  return el("button", {class: cls, title, "aria-label": title, onclick: () => onClick()}, [icon]);
}

/**
 * A cell whose text is edited in place; Enter or leaving the cell saves it when it changed, Escape undoes.
 * @param {string} value @param {(v: string) => void} onSave @param {string} [placeholder]
 */
export function editCell(value, onSave, placeholder = "") {
  const input = /** @type {HTMLInputElement} */ (el("input", {value, placeholder, spellcheck: false}));
  const save = () => { if (input.value !== value) onSave(input.value); };
  input.addEventListener("keydown", (e) => {
    if (e.key === "Enter") input.blur();
    if (e.key === "Escape") { input.value = value; input.blur(); }
  });
  input.addEventListener("change", save);
  return input;
}

/**
 * A select whose choice saves at once.
 * @param {string} value @param {string[]} options @param {(v: string) => void} onSave
 */
export function choiceCell(value, options, onSave) {
  const all = options.includes(value) ? options : [value, ...options];
  const s = /** @type {HTMLSelectElement} */ (el("select", {}, all.map((o) => el("option", {value: o}, [o || "—"]))));
  s.value = value;
  s.addEventListener("change", () => onSave(s.value));
  return s;
}

/**
 * A table: headers, then rows of cells.
 * @param {(string|{text: string, cls?: string, title?: string})[]} heads @param {Node[][]} rows
 * @param {string} [empty]
 */
export function table(heads, rows, empty = "Nothing here yet.") {
  const head = el("tr", {}, heads.map((h) => typeof h === "string" ? el("th", {}, [h])
    : el("th", {class: h.cls ?? "", title: h.title ?? ""}, [h.text])));
  const body = rows.length ? rows.map((r) => el("tr", {}, r.map((c) => c instanceof HTMLTableCellElement ? c
    : el("td", {}, [c])))) : [el("tr", {}, [el("td", {colspan: heads.length, class: "dim"}, [empty])])];
  return el("table", {}, [head, ...body]);
}

/** @param {Node|string} content @param {string} cls @param {string} [title] */
export function td(content, cls, title = "") {
  return /** @type {HTMLTableCellElement} */ (el("td", {class: cls, title}, [content]));
}

/** @param {string} text @param {"ok"|"bad"|""} [tone] @param {string} [title] */
export function chip(text, tone = "", title = "") {
  return el("span", {class: `chip ${tone}`, title}, [text]);
}

/** @param {number} n */
export function bytes(n) {
  return n < 1024 ? `${n} B` : n < 1048576 ? `${(n / 1024).toFixed(1)} KB` : `${(n / 1048576).toFixed(1)} MB`;
}

/** Calls fn at most once per `ms` of quiet. @param {() => void} fn @param {number} ms */
export function debounce(fn, ms) {
  /** @type {number|undefined} */
  let t;
  return () => { window.clearTimeout(t); t = window.setTimeout(fn, ms); };
}
