// @ts-check
/** Conlang Studio: the bar, the try box, the tabs and the New language dialog. */
import {call} from "./api.js";
import {chip, debounce, el, iconButton} from "./dom.js";
import {ask, edit, loadLanguages, onChange, open, state, take, toast, undo} from "./state.js";
import {TABS} from "./tabs.js";

/** @typedef {import("./api.js").DocSummary} DocSummary */

const $ = (/** @type {string} */ id) => /** @type {HTMLElement} */ (document.getElementById(id));
let scores = {exact: 0, trips: 0, total: 0};

// --- the bar --------------------------------------------------------------------------------------------------
function renderBar() {
  const d = state.doc;
  const pick = /** @type {HTMLSelectElement} */ (el("select", {title: "Open a language"}, [
    ...state.languages.map((l) => el("option", {value: l.path}, [`${l.dialect ? "🌿 " : ""}${l.name} — ${l.rel}`])),
    el("option", {value: "+new"}, ["＋ New language…"]),
  ]));
  if (d) pick.value = d.path;
  pick.addEventListener("change", () => { pick.value === "+new" ? newDialog() : open(pick.value); });
  const chips = d ? [
    chip(`✓ ${scores.exact}/${scores.total}`, scores.exact === scores.total ? "ok" : "bad",
      "Examples the network says exactly"),
    chip(`⟲ ${scores.trips}/${scores.total}`, scores.trips === scores.total ? "ok" : "bad",
      "Round trips: English → the language → English → the language"),
    chip(`📖 ${d.words}`, "", "Words in the lexicon"),
    d.dirty ? chip("● unsaved", "bad", "A bundle or .json is saved by 💾; a list saves on every change") :
      chip("✓ saved", "ok", d.kind === "list" ? "A list saves on every change" : "Saved"),
  ] : [];
  $("bar").replaceChildren(
    el("h1", {}, ["Conlang Studio"]), pick, ...chips, el("span", {class: "grow"}),
    iconButton("↶", "Undo (⌘Z)", undo),
    iconButton("💾", "Save (⌘S)", async () => { if (take(await ask("save"))) toast("Saved"); }),
    iconButton("📦", "Pack the .conlang: rebuilds the translators and the script", pack),
    iconButton("✔", "Verify the .conlang: hashes, rebuilt sections, checks", () => { state.tab = "bundle"; renderTabs(); }),
    iconButton("⬇", "Download the .conlang", () => {
      if (!d?.bundled) { toast("Pack it first (📦)", true); return; }
      window.location.href = `/download/${encodeURIComponent(d.bundle)}`;
    }),
  );
}

async function pack() {
  toast("Packing: compiling both translators and the script…");
  const res = await ask("pack");
  if (res && take(/** @type {{doc: DocSummary}} */ (res))) toast(`Packed ${state.doc?.bundle.split("/").pop()}`);
}

// --- the try box ----------------------------------------------------------------------------------------------
const fwdIn = /** @type {HTMLTextAreaElement} */ (el("textarea", {spellcheck: true}));
const backIn = /** @type {HTMLTextAreaElement} */ (el("textarea", {spellcheck: false}));
const fwdOut = el("div", {class: "out"}), fwdGloss = el("div", {class: "gloss"}), fwdGlyphs = el("div");
const fwdNeed = el("div", {class: "need"}), backOut = el("div", {class: "out"}), backNote = el("div", {class: "need"});

// Who speaks to whom: the culture's classes (Culture lane), so a line is said and read in that register.
const speakerSel = /** @type {HTMLSelectElement} */ (el("select", {title: "Who speaks"}));
const listenerSel = /** @type {HTMLSelectElement} */ (el("select", {title: "Who is spoken to"}));
const register = el("div", {class: "register"}), fwdLevel = el("span", {class: "dim"});
const pair = () => ({speaker: speakerSel.value, listener: listenerSel.value});

async function loadClasses() {
  /** @type {{classes: string[]}|null} */
  const r = await ask("classes", {});
  const ks = r?.classes ?? [];
  for (const sel of [speakerSel, listenerSel]) {
    const was = sel.value;
    sel.replaceChildren(el("option", {value: ""}, ["—"]), ...ks.map((k) => el("option", {value: k}, [k])));
    sel.value = ks.includes(was) ? was : "";
  }
  register.replaceChildren(...(ks.length ? ["🗣 ", speakerSel, " → 👂 ", listenerSel, " ", fwdLevel] : []));
}

function renderTry() {
  const name = state.doc?.name ?? "the language";
  $("try").replaceChildren(
    el("div", {class: "box"}, [el("label", {}, [`English → ${name}`]), register, fwdIn, fwdOut, fwdGloss, fwdGlyphs,
      fwdNeed]),
    el("div", {class: "box"}, [el("label", {title: "Masks: _ one letter, * any"}, [`${name} → English`]), backIn,
      backOut, backNote]),
  );
}

async function runForward() {
  state.tryText = fwdIn.value;
  localStorage.setItem("conlang.try", fwdIn.value);
  if (!fwdIn.value.trim()) { fwdOut.textContent = ""; fwdGloss.textContent = ""; return; }
  /** @type {{out: string, gloss: string, glyphs: string, level: string, coined: import("./api.js").Coined[]}|null} */
  const r = await ask("forward", {text: fwdIn.value, ...pair()});
  if (!r) return;
  fwdOut.textContent = r.out;
  fwdLevel.textContent = r.level ? `level: ${r.level}` : "";
  fwdGloss.textContent = r.gloss;
  fwdGlyphs.replaceChildren(r.glyphs.startsWith("data:") ? el("img", {class: "glyphs", src: r.glyphs,
    alt: "The line in the language's script", title: "In the language's script"}) : el("span", {class: "dim"}, [r.glyphs]));
  state.ghosts = r.coined;
  fwdNeed.replaceChildren(...(r.coined.length ? [el("span", {}, ["Coined for this line: "]),
    ...r.coined.map((c) => el("span", {}, [el("b", {}, [`${c.en} = ${c.word}`]), " ",
      iconButton("＋", `Keep ${c.en} = ${c.word}`, () => edit([`${c.en} = ${c.word}`], [], c.section), ""), " "])),
    iconButton("＋ all", "Keep every coined word", () => edit(r.coined.map((c) => `${c.en} = ${c.word}`)), "")] : []));
  if (!backIn.value.trim() || backIn.dataset.auto === "1") {
    backIn.value = r.out;
    backIn.dataset.auto = "1";
    runBack();
  }
}

async function runBack() {
  if (!backIn.value.trim()) { backOut.textContent = ""; backNote.textContent = ""; return; }
  /** @type {{out: string, again: string, level: string, round_trip: boolean}|null} */
  const r = await ask("back", {text: backIn.value, ...pair()});
  if (!r) return;
  backOut.textContent = r.out;
  backNote.replaceChildren("Read back → ", el("span", {class: r.round_trip ? "ok" : "bad"},
    [`${r.again} ${r.round_trip ? "✓" : "✗"}`]), r.level ? el("span", {class: "dim"}, [`  level: ${r.level}`]) : "");
}

fwdIn.addEventListener("input", debounce(runForward, 450));
for (const sel of [speakerSel, listenerSel]) sel.addEventListener("change", () => { backIn.dataset.auto = "1"; runForward(); });
backIn.addEventListener("input", () => { backIn.dataset.auto = "0"; });
backIn.addEventListener("input", debounce(runBack, 450));

async function refreshScores() {
  /** @type {{rows: import("./api.js").ExampleRow[]}|null} */
  const r = await ask("examples");
  if (!r) return;
  scores = {exact: r.rows.filter((x) => x.ok).length, trips: r.rows.filter((x) => x.trip).length, total: r.rows.length};
  renderBar();
}

// --- the tabs -------------------------------------------------------------------------------------------------
function renderTabs() {
  const d = state.doc;
  $("tabs").replaceChildren(...TABS.map((t) => el("button", {
    class: t.id === state.tab ? "on" : "", role: "tab", title: t.title,
    onclick: () => { state.tab = t.id; renderTabs(); },
  }, [`${t.icon} ${t.label}`, d && t.count ? el("span", {class: "count"}, [String(t.count(d))]) : null])));
  const tab = TABS.find((t) => t.id === state.tab) ?? TABS[0];
  const pane = $("pane");
  if (!d) { pane.replaceChildren(el("p", {class: "dim"}, ["Open a language, or make a new one."])); return; }
  pane.classList.add("busy");
  tab.render(pane).finally(() => pane.classList.remove("busy"));
}

// --- New language ---------------------------------------------------------------------------------------------
const CHOICES = /** @type {[string, string, [string, string][]][]} */ ([
  ["order", "Word order", [["SVO", "SVO"], ["SOV", "SOV"], ["VSO", "VSO"], ["VOS", "VOS"], ["OVS", "OVS"], ["OSV", "OSV"]]],
  ["adposition", "Adpositions", [["pre", "in the hall"], ["post", "the hall in"]]],
  ["endings", "How words change", [["suffix", "-endings"], ["prefix", "prefixes-"], ["particle", "particles"]]],
  ["sounds", "Sounds", [["soft", "soft"], ["rough", "rough"], ["flowing", "flowing"], ["clipped", "clipped"]]],
  ["gender", "Genders", [["none", "none"], ["m/f", "m/f"], ["animate/inanimate", "animate/inanimate"]]],
]);

function newDialog() {
  const dlg = /** @type {HTMLDialogElement} */ ($("new"));
  /** @type {Record<string, string>} */
  const pick = {order: "SVO", adposition: "pre", endings: "suffix", sounds: "rough", gender: "none"};
  const name = /** @type {HTMLInputElement} */ (el("input", {placeholder: "Name", value: "", style: "width:180px"}));
  const rows = CHOICES.map(([key, title, opts]) => {
    const group = el("span", {class: "pick", title});
    const draw = () => group.replaceChildren(...opts.map(([v, label]) => el("button", {
      class: pick[key] === v ? "on" : "", type: "button", onclick: () => { pick[key] = v; draw(); },
    }, [label])));
    draw();
    return el("div", {class: "row"}, [el("span", {class: "dim", style: "width:130px"}, [title]), group]);
  });
  const create = async () => {
    try {
      const res = /** @type {{doc: DocSummary}} */ (await call("new", {name: name.value, ...pick}));
      dlg.close();
      await loadLanguages();
      state.ghosts = [];
      take(res);
      localStorage.setItem("conlang.last", res.doc.path);
      toast(`Made ${res.doc.name}: ${res.doc.words} words`);
    } catch (e) { toast(e instanceof Error ? e.message : String(e), true); }
  };
  name.addEventListener("keydown", (e) => { if (e.key === "Enter") create(); });
  dlg.replaceChildren(el("h3", {}, ["＋ New language"]), el("div", {class: "row"}, [name]), ...rows,
    el("div", {class: "caption"}, ["It starts with the core words coined in these sounds; everything is editable after."]),
    el("div", {class: "row"}, [el("span", {class: "grow"}), el("button", {onclick: () => dlg.close()}, ["Cancel"]),
      el("button", {onclick: create}, ["Create ↵"])]));
  dlg.showModal();
  name.focus();
  renderBar();
}

// --- start ----------------------------------------------------------------------------------------------------
document.addEventListener("keydown", (e) => {
  if (!(e.metaKey || e.ctrlKey)) return;
  if (e.key === "z" && !(e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement)) {
    e.preventDefault(); undo();
  }
  if (e.key === "s") { e.preventDefault(); ask("save").then((r) => { if (take(/** @type {{doc: DocSummary}} */ (r))) toast("Saved"); }); }
});

onChange(() => { renderBar(); renderTry(); renderTabs(); loadClasses().then(runForward); refreshScores(); });

(async () => {
  renderTry();
  await loadLanguages();
  fwdIn.value = localStorage.getItem("conlang.try") ?? "The old king did not build the great hall.";
  const last = localStorage.getItem("conlang.last");
  const first = state.languages.find((l) => l.path === last)
    ?? state.languages.find((l) => l.path.endsWith("/tazhri.txt")) ?? state.languages[0];  // Tazhri has every section
  if (first) await open(first.path); else { renderBar(); renderTabs(); }
})();
