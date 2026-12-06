// @ts-check
/** The Studio's state and the actions every part shares: the open language, changes, undo, the toast. */
import {call, ApiError} from "./api.js";

/** @typedef {import("./api.js").DocSummary} DocSummary */
/** @typedef {import("./api.js").Coined} Coined */

export const state = {
  /** @type {DocSummary|null} */ doc: null,
  /** @type {import("./api.js").LanguageRef[]} */ languages: [],
  tab: "words",
  /** words the try box coined and the language hasn't kept yet @type {Coined[]} */ ghosts: [],
  tryText: "",
};

/** @type {(() => void)[]} */
const listeners = [];
/** Run fn after every change to the open language. @param {() => void} fn */
export function onChange(fn) { listeners.push(fn); }
function changed() { for (const fn of listeners) fn(); }

/** @param {string} msg @param {boolean} [bad] */
export function toast(msg, bad = false) {
  const t = /** @type {HTMLElement} */ (document.getElementById("toast"));
  t.textContent = msg;
  t.className = `show ${bad ? "bad" : ""}`;
  window.clearTimeout(Number(t.dataset.timer));
  t.dataset.timer = String(window.setTimeout(() => { t.className = ""; }, bad ? 6000 : 2500));
}

let busy = 0;
/** @param {number} d */
function setBusy(d) {
  busy += d;
  document.body.style.cursor = busy ? "progress" : "";
}

/**
 * A call about the open language (its path is added); errors become a toast and resolve to null.
 * @template T @param {string} verb @param {Record<string, unknown>} [body] @returns {Promise<T|null>}
 */
export async function ask(verb, body = {}) {
  if (!state.doc) return null;
  setBusy(1);
  try {
    return await call(verb, {path: state.doc.path, ...body});
  } catch (e) {
    toast(e instanceof ApiError ? e.message : String(e), true);
    return null;
  } finally {
    setBusy(-1);
  }
}

/** Take a new summary of the open language and redraw. @param {{doc: DocSummary}|null} res */
export function take(res) {
  if (!res) return false;
  state.doc = res.doc;
  changed();
  return true;
}

/**
 * Change the language by list lines (# key: value, english = word, english => line) and drops.
 * @param {string[]} lines @param {string[]} [drops] @param {string} [section]
 */
export async function edit(lines, drops = [], section = "") {
  return take(await ask("edit", {lines, drops, section}));
}

export async function undo() { if (take(await ask("undo"))) toast("Undone"); }

/** Open a language by its path. @param {string} path */
export async function open(path) {
  setBusy(1);
  try {
    const res = /** @type {{doc: DocSummary}} */ (await call("open", {path}));
    state.ghosts = [];
    take(res);
    localStorage.setItem("conlang.last", path);
  } catch (e) {
    toast(String(e instanceof Error ? e.message : e), true);
  } finally {
    setBusy(-1);
  }
}

export async function loadLanguages() {
  const res = /** @type {{languages: import("./api.js").LanguageRef[]}} */ (await call("languages"));
  state.languages = res.languages;
}
