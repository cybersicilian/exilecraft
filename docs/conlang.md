# The conlang project: plan, lanes and who owns what

Ian, 2026-12-04: "consolidate all of our work on the conlang project, reorganize it into new chats with clean labels
and purposes." The work had spread over nine sessions all named "Grove of Einhar emergent lore (fork N)" that edited
the same files and twice built the same packer. They were wound down on 2026-12-04 and their work landed on `main`.
From here the project runs in four lanes, one session each, with the file ownership below.

The tool itself is documented in [tools/conlang/README.md](../tools/conlang/README.md) (how to use it) and
[tools/conlang/font/README.md](../tools/conlang/font/README.md) (scripts). This page is the plan.

## The four principles (Ian, 2026-12-04)

1. **`.conlang` files are plug and play and modular**, holding everything a language needs so a loader can load it.
2. **A utility for building conlangs.**
3. **Translation from English into the language's script and back.**
4. **Sociolinguistics tied to the language's culture:** class-based figures of speech, terms of respect, aphorisms
   and the like.
5. **Everything from the seed** (Ian, 2026-12-04): "All the specific linguistic features we're adding should
   ideally be inferred from the seed file that provides the initial vocabulary, etc. - either it is explicitly
   codified, or it is inferred from what is put there. Either way, it should kick off a WSP process to train a
   .conlang file." Every switch is *stated* (a `# key:` line), implied by the *word list* or found from the
   *examples*; `tools/conlang/seed.py SEED.txt` infers and then compiles the `.conlang`
   ([#2199](https://github.com/cybersicilian/exilecraft/issues/2199)). So a lane that adds a switch to
   `DEFAULT_GRAMMAR` also adds its Route in `infer/routes.py`; `tests/test_infer.py` fails until it does.

## Lanes

| Lane | Session | Issue | Principle | Owns |
|---|---|---|---|---|
| Format & builder | "Conlang: format and builder" | [#2173](https://github.com/cybersicilian/exilecraft/issues/2173) | 1, 2 | `bundle.py`, `sections/` (registry; lexicon, grammar, corpus, translator, dialect sections), `conlang.py`, `learn.py`, `dialect.py`, `structure.py`, `studio/`, the I/O half of `spec.py` |
| Translation engine | "Conlang: translation engine" | [#2174](https://github.com/cybersicilian/exilecraft/issues/2174), [#2154](https://github.com/cybersicilian/exilecraft/issues/2154), [#2158](https://github.com/cybersicilian/exilecraft/issues/2158), [#2177](https://github.com/cybersicilian/exilecraft/issues/2177), [#2195](https://github.com/cybersicilian/exilecraft/issues/2195) | 3 (text) | `program.py`, `keys.py`, `nn.py`, `translator.py`, `english.py` (English morphology: lemma + features), `embed/` (embedding on lemmas), `agree.py`, `tokens.py`, `words.py`, `mask.py`, `back/`, `adapters/`, `tests/`, `tools/urun/wsp/`, the grammar-key half of `spec.py`, grammar lines in `examples/*.txt` |
| Scripts & fonts | "Conlang: scripts and fonts" | [#2175](https://github.com/cybersicilian/exilecraft/issues/2175), [#2169](https://github.com/cybersicilian/exilecraft/issues/2169), [#2170](https://github.com/cybersicilian/exilecraft/issues/2170), [#2171](https://github.com/cybersicilian/exilecraft/issues/2171) | 3 (glyphs) | `font/`, `sections/script.py`, `docs/art/scripts/`, exile-rules `names/Script.java` and its test |
| Culture | "Conlang: culture and registers" | [#2176](https://github.com/cybersicilian/exilecraft/issues/2176) | 4 | `culture/`, `sections/culture.py`, `[culture]`-family sections in `examples/*.txt`, `docs/conlang-culture.md` |

Seed inference ([#2199](https://github.com/cybersicilian/exilecraft/issues/2199), principle 5) owns `infer/`,
`seed.py`, `sections/inference.py` and `tests/test_infer.py`; it reads `spec.py`, `structure.py` and `bundle.py`
and edits none of them. A lane adding a switch adds the switch's Route to `infer/routes.py` itself (an ending
switch needs only `ending=True`: the probe reads it without new code).

Paths are under `tools/conlang/` unless they say otherwise. A lane edits only what it owns. `spec.py` is the one
shared file: Format owns parsing and serialising, Translation owns grammar keys and their validation; each stages
only its own hunks and says so in the commit. `README.md` sections belong to the lane whose code they describe. A
lane that needs a change in another's file sends that session a message instead of editing it.

## The contract every lane builds against

This is what lets the lanes work at once. Format builds it first (a small commit), the rest code against it.

**A `.conlang` (v2)** is a zip:

```text
manifest.json        {"format": "conlang", "version": 2, "id", "name", "sections": {KIND: {"version", "files": {path: sha256}, "requires": [KIND...], "derived": bool}}, "compiler": commit, "scores": {...}}
lexicon/…            words, names, coined, genders, sounds              (source)
grammar/…            the switches                                       (source)
corpus/…             [examples] and [structure] lines                   (source)
culture/…            classes, registers, address, idioms, aphorisms     (source, Culture lane)
dialect/…            base id and what it changed (provenance)           (source, when a dialect)
translator/…         forward.npz, back.npz                              (derived: rebuilt from the source, hash checked)
script/…             script.json, TTF, specimen, Minecraft provider     (derived from the source plus `# script.*` lines)
README.md            the same, for a person who unzips it
```

- **Source sections are lossless:** a `.conlang` reopens in the builder and saves back identical. Derived sections are
  rebuilt from source and their hashes compared (`verify`).
- **A section is a module** in `tools/conlang/sections/<kind>.py`: `KIND`, `VERSION`, `parse(text)` (its `[sections]` in
  a list file), `pack(lang) -> {path: bytes}`, `load(files) -> object`, `check(object) -> [problems]`. Adding one means
  adding a module; `bundle.py` never names a section.
- **The loader** verifies every hash, loads the sections it knows, carries unknown ones through untouched, and refuses
  only when a required section is missing. v1 bundles still load.
- **`spec.from_list`** hands any `[section]` it doesn't own to the registered parser for it.
- **Register hook:** both translation directions take an optional `register` (speaker class, listener class). With no
  culture section it does nothing. Culture defines what it does; Translation applies it.
- **Script hook:** `translate --script` passes the language's words to the script section's `spell`; `back` accepts
  glyph text and runs the script's `read` first.

## Order of work

1. **Format** lands the section registry, the manifest v2 and the `from_list` hook first, then the CLI and Studio.
2. **Translation** fixes #2177, then Ian's chosen switches from #2154, forward and back together, then the register hook.
3. **Scripts** writes `read` (the inverse of `spell`), packs as a section once the registry lands, then #2171 and #2170.
4. **Culture** asks Ian the class set and register scheme by question card, designs the section against the contract,
   then builds the generator and plugs into the register hook.

Builds: everything here is Python except #2170 (exile-rules Java), which builds once at the end through
`tools/game-slot/build.py`. Tests that take long go in the background; no lane starts a game.

## State at the consolidation (2026-12-04)

- Forward compiler: seven example languages pass their hand-written lines (Tazhri, Osvtest, Vessan, Ostrak, Lirenna,
  Varr, Sarn); articles, gender, verb agreement, pro-drop and complement clauses are in. Urun parity 32/35 practice;
  fixtures 19/22 (#2177: were 21/22).
- Reverse translator: articles, gender, agreement, pro-drop, complement clauses; masked words read as partial English.
- Structure by example (`structure.py`), dialects (`dialect.py`, Hill Tazhri), coinage by meaning (`embed/`, `learn.py`).
- `.conlang` v1 (`bundle.py`): spec, both weight sets, font, provenance for a dialect.
- Scripts: generated from the spec in five kinds and three looks (#2169); `make_font(spec)`; bound Urun runes in game.

Open threads carried over: coordinated pronouns ("he and I" as 1pl) and a subject after a long fronted place phrase
(#2154); Urun nouns whose stem ends in -im can't show a plural (a language-design call, Translation lane).

## The old sessions

The nine "Grove of Einhar emergent lore (fork …)" conlang sessions and "Pixel font generator for conlangs (WSP)" are
done. Their hand-off notes (e.g. Composite hand-off h-edeb7b) describe the same state as this page. The root "Grove of
Einhar emergent lore" session is the Grove's lore and signs, not conlang, and goes on.
