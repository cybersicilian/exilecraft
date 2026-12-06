// @ts-check
/** The tabs beyond the core language: Dialects, Script, Culture (and any other section), Bundle. */
import {bytes, editCell, el, iconButton, table, td} from "./dom.js";
import {ask, edit, loadLanguages, open, state, take, toast} from "./state.js";

/** @typedef {import("./api.js").DocSummary} DocSummary */
/** @typedef {{id: string, icon: string, label: string, title: string, count?: (d: DocSummary) => number,
 *   render: (pane: HTMLElement) => Promise<void>}} Tab */
/** @typedef {{base: string, shifts: string[][], steps: string[], changed: string[], changed_count: number}} DialectInfo */

/**
 * A table of sound changes, edited in place.
 * @param {string[][]} shifts @param {(s: string[][]) => void} onChange
 */
function shiftTable(shifts, onChange) {
  const rows = shifts.map((s, i) => [
    editCell(s[0], (v) => onChange(shifts.map((x, j) => j === i ? [v, x[1]] : x)), "regex, e.g. ^r"),
    editCell(s[1], (v) => onChange(shifts.map((x, j) => j === i ? [x[0], v] : x)), "becomes"),
    td(iconButton("✕", "Remove", () => onChange(shifts.filter((_, j) => j !== i)), ""), "act"),
  ]);
  const a = /** @type {HTMLInputElement} */ (el("input", {placeholder: "regex, e.g. ^r"}));
  const b = /** @type {HTMLInputElement} */ (el("input", {placeholder: "becomes, e.g. l"}));
  const add = () => { if (a.value) onChange([...shifts, [a.value, b.value]]); };
  b.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
  rows.push([a, b, td(iconButton("＋", "Add the sound change", add, ""), "act")]);
  return table(["Sound change", "→", {text: "", cls: "act"}], rows);
}

/** @type {Tab} */
const dialects = {
  id: "dialects", icon: "🌿", label: "Dialects", title: "A language built on another by sound changes and samples",
  async render(pane) {
    /** @type {{dialect: DialectInfo|null}|null} */
    const r = await ask("dialect");
    if (!r) return;
    if (r.dialect) {
      const d = r.dialect;
      const setShifts = async (/** @type {string[][]} */ s) => {
        /** @type {{dialect: DialectInfo}|null} */
        const res = await ask("dialect", {shifts: s});
        if (res) { await open(/** @type {DocSummary} */ (state.doc).path); }
      };
      pane.replaceChildren(el("p", {}, [`A dialect of ${d.base}. Its own words, samples and mock-ups are in the ` +
        "other tabs; a word the samples teach replaces the inherited one."]),
      el("div", {class: "split"}, [shiftTable(d.shifts, setShifts), el("div", {}, [
        el("h3", {}, [`What the changes do (${d.changed_count} words)`]),
        el("div", {class: "mono"}, d.changed.map((x) => el("div", {}, [x]))),
        el("h3", {}, ["Each step"]), el("div", {class: "gloss"}, d.steps.map((x) => el("div", {}, [x])))])]));
      return;
    }
    const name = /** @type {HTMLInputElement} */ (el("input", {placeholder: "The dialect's name", style: "width:200px"}));
    /** @type {string[][]} */
    let shifts = [];
    const box = el("div");
    const draw = () => box.replaceChildren(shiftTable(shifts, (s) => { shifts = s; draw(); }));
    draw();
    const make = async () => {
      if (!name.value.trim()) { toast("Name the dialect", true); return; }
      const res = /** @type {{doc: DocSummary}|null} */ (await ask("dialect/new", {name: name.value, shifts}));
      if (res) { await loadLanguages(); take(res); toast(`Made ${res.doc.name}`); }
    };
    pane.replaceChildren(el("p", {}, [`Make a dialect of ${state.doc?.name}: its words go through the sound ` +
      "changes in order; then give it its own words, mock-ups and samples."]),
    el("div", {class: "row"}, [name, el("button", {onclick: make}, ["🌿 Make the dialect"])]), box);
  },
};

/** @type {Tab} */
const script = {
  id: "script", icon: "ᚱ", label: "Script", title: "The language's writing and font (the Scripts lane's section)",
  async render(pane) {
    /** @type {{script: {options: Record<string, string>, describe: string, lines: {text: string, png: string}[]}|null}|null} */
    const r = await ask("script", {text: state.tryText});
    if (!r) return;
    if (!r.script) { pane.replaceChildren(el("p", {class: "dim"}, ["No script section is registered."])); return; }
    const s = r.script;
    const k = /** @type {HTMLInputElement} */ (el("input", {placeholder: "option, e.g. kind"}));
    const v = /** @type {HTMLInputElement} */ (el("input", {placeholder: "value"}));
    const add = () => { if (k.value) edit([`# script.${k.value}: ${v.value}`]); };
    v.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
    pane.replaceChildren(el("p", {}, [s.describe || "Packed into the bundle from the language and these options."]),
      el("div", {class: "split"}, [
        table(["Option", "Value", {text: "", cls: "act"}], [
          ...Object.entries(s.options).map(([key, val]) => [key, editCell(val, (x) => edit([`# script.${key}: ${x}`])),
            td(iconButton("✕", "Remove", () => edit([], [`# script.${key}`]), ""), "act")]),
          [k, v, td(iconButton("＋", "Add", add, ""), "act")]], "Defaults: the script is chosen from the language."),
        el("div", {}, s.lines.map((x) => el("div", {}, [el("div", {class: "gloss"}, [x.text]),
          x.png.startsWith("data:") ? el("img", {class: "glyphs", src: x.png, alt: x.text}) :
            el("span", {class: "bad"}, [x.png])])))]));
  },
};

/** @type {Tab} */
const culture = {
  id: "culture", icon: "👑", label: "Culture", title: "Culture and any other section: registers, address, sayings",
  async render(pane) {
    /** @type {{parts: import("./api.js").PartRow[]}|null} */
    const r = await ask("parts");
    if (!r) return;
    const parts = r.parts.filter((p) => !["script", "dialect"].includes(p.kind));
    if (!parts.length) {
      pane.replaceChildren(el("p", {class: "dim"}, ["No culture section is registered yet (the Culture lane " +
        "writes sections/culture.py). Any section added there shows here."]));
      return;
    }
    pane.replaceChildren(...parts.map((p) => {
      const text = /** @type {HTMLTextAreaElement} */ (el("textarea", {class: "block", spellcheck: false}));
      text.value = p.text;
      const heads = [...p.heads.map((h) => `[${h}]`), ...p.keys.map((k) => `# ${k}.…`)].join("  ");
      return el("div", {}, [el("h3", {}, [`${p.kind}${p.has ? "" : " (none yet)"}`]),
        el("p", {class: "caption"}, [p.describe || `Written in the list as ${heads}`]),
        ...p.problems.map((x) => el("div", {class: "bad"}, [`⚠ ${x}`])),
        p.editable ? text : null,
        p.editable ? el("div", {class: "row"}, [el("span", {class: "dim"}, [heads]), el("span", {class: "grow"}),
          el("button", {onclick: async () => {
            const res = /** @type {{doc: DocSummary}|null} */ (await ask("section", {kind: p.kind, text: text.value}));
            if (res && take(res)) toast(`${p.kind} saved`);
          }}, ["💾 Save these lines"])]) : null]);
    }));
  },
};

/** @type {Tab} */
const bundleTab = {
  id: "bundle", icon: "📦", label: "Bundle", title: "The .conlang: its sections, sizes and checks",
  async render(pane) {
    /** @typedef {{exists: boolean, path: string, rows?: import("./api.js").SectionRow[], size?: number, created?: string,
     *   notes?: string[], scores?: Record<string, Record<string, number>>, report?: string[], failures?: string[]}} BundleInfo */
    const draw = (/** @type {BundleInfo} */ b) => {
      if (!b.exists) {
        pane.replaceChildren(el("p", {}, ["Not packed yet. "]), el("button", {onclick: async () => {
          toast("Packing…");
          if (take(/** @type {{doc: DocSummary}|null} */ (await ask("pack")))) dialog();
        }}, ["📦 Pack it"]));
        return;
      }
      const verify = async () => {
        toast("Verifying: rebuilding the derived sections…");
        /** @type {BundleInfo|null} */
        const v = await ask("bundle", {verify: true});
        if (v) { draw(v); toast(v.failures?.length ? "Verify found problems" : "Verified", Boolean(v.failures?.length)); }
      };
      pane.replaceChildren(
        el("div", {class: "tools"}, [el("span", {class: "mono"}, [b.path.split("/").pop() ?? ""]),
          el("span", {class: "dim"}, [`${bytes(b.size ?? 0)}, packed ${b.created}`]), el("span", {class: "grow"}),
          el("button", {onclick: verify}, ["✔ Verify"])]),
        table(["Section", "Kind", "Version", "Files", "Size", "Needs"], (b.rows ?? []).map((s) => [s.kind,
          s.derived ? "derived" : "source", `v${s.version}`, String(s.files), bytes(s.bytes), s.requires.join(", ")])),
        ...Object.entries(b.scores ?? {}).map(([k, sc]) => el("p", {class: "caption"},
          [`${k}: ` + Object.entries(sc).map(([a, x]) => `${a.replaceAll("_", " ")} ${x}`).join(", ")])),
        ...(b.notes ?? []).map((n) => el("div", {class: "dim"}, [n])),
        b.report ? el("div", {class: "gloss"}, b.report.map((x) => el("div", {
          class: x.includes("DIFFERENT") ? "bad" : ""}, [x]))) : null);
    };
    const dialog = async () => {
      /** @type {BundleInfo|null} */
      const b = await ask("bundle");
      if (b) draw(b);
    };
    await dialog();
  },
};

/** @type {Tab[]} */
export const MORE = [dialects, script, culture, bundleTab];
