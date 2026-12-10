// @ts-check
/** The tabs over the language: Words, Switches, Examples, Structure here; the rest in tabs_more.js. */
import {choiceCell, debounce, editCell, el, iconButton, table, td} from "./dom.js";
import {ask, edit, state, toast} from "./state.js";
import {MORE} from "./tabs_more.js";

/** @typedef {import("./api.js").DocSummary} DocSummary */
/** @typedef {{id: string, icon: string, label: string, title: string, count?: (d: DocSummary) => number,
 *   render: (pane: HTMLElement) => Promise<void>}} Tab */

const CLASSES = ["nouns", "verbs", "adjectives", "adverbs", "pronouns", "determiners", "conjunctions", "prepositions"];
let wordFilter = "", wordClass = "";

/** @type {Tab} */
const words = {
  id: "words", icon: "📖", label: "Words", title: "The lexicon: every word, its class and gender",
  count: (d) => d.words,
  async render(pane) {
    /** @type {{rows: import("./api.js").WordRow[], missing: string[]}|null} */
    const r = await ask("words", {text: state.tryText});
    if (!r) return;
    const find = /** @type {HTMLInputElement} */ (el("input", {placeholder: "🔍 find a word, either language",
      value: wordFilter, style: "width:240px"}));
    const cls = choiceCell(wordClass, ["", ...CLASSES], (v) => { wordClass = v; draw(); });
    const en = /** @type {HTMLInputElement} */ (el("input", {placeholder: "english", style: "width:130px"}));
    const word = /** @type {HTMLInputElement} */ (el("input", {placeholder: "word (blank: coin it)", style: "width:170px"}));
    const add = async () => {
      if (!en.value.trim()) return;
      let w = word.value.trim();
      let section = wordClass;
      if (!w) {
        /** @type {{coined: import("./api.js").Coined[]}|null} */
        const c = await ask("coin", {english: [en.value]});
        if (!c) return;
        w = c.coined[0].word;
        section = section || c.coined[0].section;
      }
      if (await edit([`${en.value.trim()} = ${w}`], [], section)) toast(`${en.value.trim()} = ${w}`);
    };
    word.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
    en.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
    const coinMissing = async () => {
      /** @type {{coined: import("./api.js").Coined[]}|null} */
      const c = await ask("coin", {english: r.missing});
      if (c && await edit(c.coined.map((x) => `${x.en} = ${x.word}`))) toast(`Coined ${c.coined.length} words`);
    };
    const tableBox = el("div");
    const draw = () => {
      wordFilter = find.value;
      const q = wordFilter.toLowerCase();
      const rows = r.rows.filter((w) => (!wordClass || w.section === wordClass) &&
        (!q || w.en.includes(q) || w.word.toLowerCase().includes(q)));
      const ghosts = state.ghosts.filter((g) => !r.rows.some((w) => w.en === g.en));
      tableBox.replaceChildren(table(
        [{text: "Class", cls: "cls"}, "English", state.doc?.name ?? "Word", "Gender", "In examples", {text: "", cls: "act"}],
        [...rows.map((w) => [
          td(w.icon, "cls", w.section),
          w.en,
          editCell(w.word, (v) => edit([`${w.en} = ${v}`], [], w.section)),
          editCell(w.gender, (v) => edit([`${w.en} = ${w.word}${v ? ` (${v})` : ""}`], [], w.section), "—"),
          w.uses ? String(w.uses) : "",
          td(el("span", {}, [
            iconButton("✨", "Coin it again", async () => {
              /** @type {{coined: import("./api.js").Coined[]}|null} */
              const c = await ask("coin", {english: [`${w.en}`]});
              if (c) await edit([`${w.en} = ${c.coined[0].word}`], [], w.section);
            }, ""),
            iconButton("✕", `Remove ${w.en}`, () => edit([], [w.en]), "")]), "act"),
        ]), ...ghosts.map((g) => [td("◇", "cls", "coined in the try box, not kept"), el("i", {}, [g.en]),
          el("i", {}, [g.word]), "", el("span", {class: "dim"}, ["try box"]),
          td(iconButton("＋", "Keep it", () => edit([`${g.en} = ${g.word}`], [], g.section), ""), "act")])],
        "No words match."));
    };
    find.addEventListener("input", draw);
    draw();
    pane.replaceChildren(el("div", {class: "tools"}, [find, cls, el("span", {class: "grow"}), en, word,
      iconButton("＋", "Add (Enter). A blank word is coined by meaning, in the language's sounds", add, ""),
      r.missing.length ? el("button", {title: `Coin: ${r.missing.join(", ")}`, onclick: coinMissing},
        [`✨ Coin missing (${r.missing.length})`]) : null]), tableBox);
  },
};

/** @type {Tab} */
const switches = {
  id: "switches", icon: "⚙", label: "Switches", title: "The grammar: every switch, with a sample line it changes",
  async render(pane) {
    /** @type {{rows: import("./api.js").SwitchRow[]}|null} */
    const r = await ask("switches");
    if (!r) return;
    /** @type {Node[][]} */
    const rows = [];
    let group = "";
    for (const s of r.rows) {
      if (s.group !== group) {
        group = s.group;
        rows.push([td(group, "group")]);
      }
      const save = (/** @type {string} */ v) => {
        let key = s.key;
        if (key === "case.(new)") {
          const name = window.prompt("The new case's name (e.g. acc, loc)")?.trim();
          if (!name) return;
          key = `case.${name}`;
        }
        edit([`# ${key}: ${v}`]);
      };
      rows.push([s.label, s.kind === "choice" ? choiceCell(s.value, s.options, save) :
        editCell(s.value, save, s.key.startsWith("case.(") ? "-x to add a case" : "—"),
      el("span", {class: "mono"}, [s.said]), el("span", {class: "gloss"}, [s.sample])]);
    }
    pane.replaceChildren(el("p", {class: "caption"}, ["Each switch writes one `# key: value` line; the sample is " +
      "said again after every change. Endings: -x suffix, x- prefix, +x particle after, x+ particle before."]),
    table(["Switch", "Value", "Says", "Sample"], rows));
  },
};

/** @type {Tab} */
const examples = {
  id: "examples", icon: "✎", label: "Examples", title: "Sentences and what the language should say",
  count: (d) => d.examples,
  async render(pane) {
    /** @type {{rows: import("./api.js").ExampleRow[]}|null} */
    const r = await ask("examples");
    if (!r) return;
    const en = /** @type {HTMLInputElement} */ (el("input", {placeholder: "English sentence", style: "width:320px"}));
    const add = async () => {
      if (!en.value.trim()) return;
      /** @type {{out: string}|null} */
      const t = await ask("forward", {text: en.value});
      if (t) await edit([`${en.value.trim()} => ${t.out}`]);
    };
    en.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
    pane.replaceChildren(el("div", {class: "tools"}, [en,
      iconButton("＋", "Add it, with what the network says now (edit the line after)", add, ""),
      el("span", {class: "grow"}),
      el("span", {class: "dim"}, [`${r.rows.filter((x) => x.ok).length}/${r.rows.length} said exactly`])]),
    table(["English", "Should say", "Network says", "", {text: "", cls: "act"}], r.rows.map((x) => [
      el("span", {title: x.gloss}, [x.en]),
      editCell(x.want, (v) => edit([`${x.en} => ${v}`])),
      el("span", {class: x.ok ? "" : "bad", title: x.gloss}, [x.got]),
      td(x.ok ? "✓" : "✗", x.ok ? "ok" : "bad", x.trip ? "reads back" : "does not read back"),
      td(el("span", {}, [x.ok ? null : iconButton("⇐", "Take the network's line", () => edit([`${x.en} => ${x.got}`]), ""),
        iconButton("✕", "Remove", () => edit([], [`${x.en} =>`]), "")]), "act"),
    ]), "No examples yet: add an English sentence above."));
  },
};

/** Tags a mock-up may write on a word: suffixes as -TAG, NEG as a prefix (as the gloss writes them). */
const TAGS = /** @type {[string, string][]} */ ([["PL", "plural"], ["PAST", "past"], ["FUT", "future"],
  ["NEG-", "negative"], ["DEF", "the"], ["INDEF", "a"], ["ACC", "object case"], ["GEN", "owner case"],
  ["LOC", "place case"], ["CMP", "comparative"], ["SUP", "superlative"], ["PTCP", "participle"], ["IMP", "command"]]);

/**
 * The mock-up's tokens as chips to drag into the language's order; the text box stays the source of truth.
 * @param {HTMLInputElement} mock
 * @param {() => void} changed called after a drag, a dropped tag or a removed word
 */
function mockChips(mock, changed) {
  const row = el("div", {class: "chips", title: "Drag the words into the order the language says them"});
  /** @type {number} */
  let from = -1;
  /** a tag from the palette being dragged onto a word @type {string} */
  let tag = "";
  const palette = el("div", {class: "chips", title: "Drop a tag on a word to mark it (king + PL = king-PL)"},
    [el("span", {class: "dim"}, ["Tags:"]), ...TAGS.map(([t, what]) => {
      const c = el("span", {class: "tok tag", draggable: "true", title: what}, [t]);
      c.addEventListener("dragstart", () => { tag = t; from = -1; });
      return c;
    })]);
  const draw = () => {
    const toks = mock.value.split(/\s+/).filter(Boolean);
    row.replaceChildren(...toks.map((tok, i) => {
      const c = el("span", {class: "tok", draggable: "true", title: "Drag to move; double-click to drop it"}, [tok]);
      c.addEventListener("dragstart", () => { from = i; tag = ""; });
      c.addEventListener("dragover", (e) => e.preventDefault());
      c.addEventListener("drop", (e) => {
        e.preventDefault();
        if (tag) {
          const [pre, post] = tag.endsWith("-") ? [tag, ""] : ["", `-${tag}`];
          toks[i] = `${pre}${toks[i]}${post}`;
          tag = "";
          mock.value = toks.join(" ");
          mock.dataset.auto = "0";
          draw();
          changed();
          return;
        }
        if (from < 0 || from === i) return;
        const [t] = toks.splice(from, 1);
        toks.splice(i, 0, t);
        mock.value = toks.join(" ");
        mock.dataset.auto = "0";
        draw();
        changed();
      });
      c.addEventListener("dblclick", () => {
        toks.splice(i, 1); mock.value = toks.join(" "); mock.dataset.auto = "0"; draw(); changed();
      });
      return c;
    }));
  };
  mock.addEventListener("input", () => { mock.dataset.auto = "0"; draw(); changed(); });
  return {row: el("div", {}, [row, palette]), draw};
}

/**
 * The tags a hand-typed mock-up's words should carry (suggest.py), each a chip that applies it in one click.
 * @param {HTMLInputElement} en
 * @param {HTMLInputElement} mock
 * @param {() => void} redraw the word chips, after a change is taken
 */
function tagHints(en, mock, redraw) {
  const box = el("div", {class: "chips", title: "Tags the English line says each word carries"});
  /** @type {() => void} */
  let fetchHints = () => {};
  fetchHints = debounce(async () => {
    if (!en.value.trim() || !mock.value.trim() || mock.dataset.auto !== "0") { box.replaceChildren(); return; }
    const asked = mock.value;
    /** @type {import("./api.js").MockSuggestion|null} */
    const s = await ask("structure/suggest", {text: en.value, mock: asked});
    if (!s || mock.value !== asked) return;
    const take = (/** @type {string} */ v) => { mock.value = v; redraw(); fetchHints(); };
    const one = (/** @type {import("./api.js").MockChange} */ c) => {
      const toks = asked.split(/\s+/).filter(Boolean);
      toks.splice(c.at, 1, ...(c.to ? [c.to] : []));
      take(toks.join(" "));
    };
    box.replaceChildren(...(s.changes.length ? [el("span", {class: "dim"}, ["Suggested:"]),
      ...s.changes.map((c) => el("span", {class: "tok tag", title: "Take it", onclick: () => one(c)},
        [c.to ? `${c.from} → ${c.to}` : `drop ${c.from}`])),
      el("button", {onclick: () => take(s.mock), title: s.mock}, ["✓ Take all"])] : []),
    ...(s.unmarked.length ? [el("span", {class: "dim", title: "Add the ending under Switches, then its tag"},
      [`No ending yet for ${s.unmarked.join(", ")}`])] : []));
  }, 350);
  return {box, fetchHints};
}

/** @type {Tab} */
const structure = {
  id: "structure", icon: "⇄", label: "Structure", title: "Grammar by example: sentences in the language's word order",
  count: (d) => d.structure,
  async render(pane) {
    /** @type {{rows: import("./api.js").MockRow[]}|null} */
    const r = await ask("structure");
    if (!r) return;
    const en = /** @type {HTMLInputElement} */ (el("input", {placeholder: "English sentence", style: "width:300px"}));
    const mock = /** @type {HTMLInputElement} */ (el("input", {placeholder: "its words, tagged, in the language's order",
      style: "width:340px", spellcheck: false}));
    /** @type {() => void} */
    let hint = () => {};
    const chips = mockChips(mock, () => hint());
    const hints = tagHints(en, mock, () => chips.draw());
    hint = hints.fetchHints;
    const suggest = debounce(async () => {
      if (!en.value.trim() || mock.dataset.auto === "0") return;
      /** @type {import("./api.js").MockSuggestion|null} */
      const s = await ask("structure/suggest", {text: en.value});
      if (s && mock.dataset.auto !== "0") { mock.value = s.mock; mock.dataset.auto = "1"; chips.draw(); }
    }, 350);
    en.addEventListener("input", () => { if (!mock.value.trim()) mock.dataset.auto = "1"; suggest(); hint(); });
    const add = async () => {
      if (!en.value.trim() || !mock.value.trim()) return false;
      return edit([`${en.value.trim()} => ${mock.value.trim()}`], [], "structure");
    };
    mock.addEventListener("keydown", (e) => { if (e.key === "Enter") add(); });
    const found = el("div");
    const find = async () => {
      await add();  // a line typed but not added yet counts
      found.replaceChildren(el("span", {class: "dim"}, ["Searching the switches…"]));
      /** @type {{matched: number, of: number, lines: Record<string, string>, report: string[]}|null} */
      const f = await ask("structure/find");
      if (!f) { found.replaceChildren(); return; }
      const lines = Object.entries(f.lines).map(([k, v]) => `# ${k}: ${v}`);
      found.replaceChildren(el("div", {class: "row"}, [`Found: ${lines.join(", ") || "no change"} → ${f.matched}/${f.of} match`,
        lines.length ? el("button", {onclick: () => edit(lines)}, ["✓ Apply"]) : null]),
      el("div", {class: "gloss"}, f.report.filter((x) => !x.startsWith("ok")).map((x) => el("div", {}, [x]))));
    };
    pane.replaceChildren(el("p", {class: "caption"}, ["Write an English line: its words come back tagged (PAST, PL, " +
      "NEG…) in the order the language says them now. Drag them into the order you want, or type the words " +
      "yourself and take the suggested tags; Find tries the likely switch first."]),
    el("div", {class: "tools"}, [en, mock, iconButton("＋", "Add", add, ""), el("span", {class: "grow"}),
      el("button", {onclick: find, title: "Search the switches that say every mock-up in its order"}, ["🔍 Find switches"])]),
    chips.row, hints.box, found,
    table(["English", "In the language's order", "", "Likely switch", {text: "", cls: "act"}], r.rows.map((m) => [m.en,
      editCell(m.mock, (v) => edit([`${m.en} => ${v}`], [], "structure")), td(m.ok ? "✓" : "✗", m.ok ? "ok" : "bad"),
      el("span", {class: "mono dim"}, [m.likely]),
      td(iconButton("✕", "Remove", () => edit([], [`${m.en} =>`], "structure"), ""), "act")]),
    "No mock-ups yet."));
  },
};

/** @type {Tab[]} */
export const TABS = [words, switches, examples, structure, ...MORE];
