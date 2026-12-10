// @ts-check
/** Calls to the Studio's server (studio/server.py): POST JSON to /api/<verb>, JSON back. */

/**
 * @typedef {{path: string, name: string, kind: "list"|"bundle"|"spec", dirty: boolean, version: number,
 *   undo: number, words: number, examples: number, structure: number, switches: number,
 *   dialect: Record<string, unknown>|null, bundle: string, bundled: boolean, parts: string[]}} DocSummary
 * @typedef {{path: string, rel: string, name: string, kind: string, dialect: boolean}} LanguageRef
 * @typedef {{en: string, word: string, section: string}} Coined
 * @typedef {{section: string, icon: string, en: string, word: string, gender: string, uses: number}} WordRow
 * @typedef {{key: string, label: string, group: string, kind: "text"|"choice", value: string,
 *   options: string[], sample: string, said: string}} SwitchRow
 * @typedef {{en: string, want: string, got: string, ok: boolean, trip: boolean, gloss: string}} ExampleRow
 * @typedef {{en: string, mock: string, ok: boolean, likely: string}} MockRow
 * @typedef {{at: number, from: string, to: string}} MockChange
 * @typedef {{mock: string, changes: MockChange[], unmarked: string[]}} MockSuggestion
 * @typedef {{kind: string, derived: boolean, heads: string[], keys: string[], has: boolean, describe: string,
 *   problems: string[], text: string, editable: boolean}} PartRow
 * @typedef {{kind: string, derived: boolean, version: number, files: number, bytes: number, requires: string[]}} SectionRow
 */

export class ApiError extends Error {}

/**
 * @template T
 * @param {string} verb
 * @param {Record<string, unknown>} body
 * @returns {Promise<T>}
 */
export async function call(verb, body = {}) {
  const res = await fetch(`/api/${verb}`, {
    method: "POST", headers: {"Content-Type": "application/json"}, body: JSON.stringify(body),
  });
  /** @type {T & {error?: string}} */
  const out = await res.json();
  if (out.error) throw new ApiError(out.error);
  return out;
}
