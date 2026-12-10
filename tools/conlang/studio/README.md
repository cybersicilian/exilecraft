# Conlang Studio

A local page for building languages: start one from five choices, edit it in tables, try it both ways as you go,
and pack it as a `.conlang`.

```bash
python3 tools/conlang/conlang.py studio            # opens http://127.0.0.1:8765/ in the browser
python3 tools/conlang/conlang.py studio examples/tazhri.txt --port 8800
```

In the Claude desktop app's Browser pane it is the `conlang-studio` entry of `.claude/launch.json`. It needs a
`python3` with numpy and fontTools (the script section draws the font).

## Test everything in one pass

Open **Tazhri** (the default: it has every section), then:

1. **English → language → English:** type in the left box; the right box reads it back, with ✓ when the round trip
   holds. The line in Tazhri's own script is drawn under the gloss. Paste script text in the right box to read it.
2. **Speech levels (Culture):** pick 🗣 a speaker and 👂 a listener above the left box (beggar → king, king →
   carter); the line changes level and the right box names the level it reads.
3. **Word forms:** "The prince's hall", "the children", "mightier", "the mightiest" keep one root with an ending.
4. **Build:** add or coin words (Words), flip a switch and watch its sample (Switches), take the network's line for an
   example (Examples), drag a sentence into order (Structure), make a dialect (Dialects).
5. **Modular file:** Bundle → Pack it writes the `.conlang` (one section per part) and Verify checks every hash.

## What it does

- **Try box**, always on screen: English into the language (with the gloss, the line in the language's script,
  and the words it coined, kept with one click) and the language back into English, with the round trip checked.
- **Words**: the lexicon as a table; find, filter by class, edit in place, add (a blank word is coined by meaning
  in the language's sounds), coin again, remove, coin every word the examples need.
- **Switches**: every grammar switch with a sample line it changes, said again after each change.
- **Examples**: each sentence, what it should say and what the network says; take the network's line in a click.
- **Structure**: grammar by example. Type an English line: its words come back tagged (PAST, PL, NEG…) from the
  language's own gloss, as chips; drag them into the order the language should say them, drop a tag on a word,
  then Find searches the switches (`structure.py`) and Apply writes them. A mock typed in plain words gets its
  tags suggested as chips (`suggest.py`: "Rule well did not the king" -> rule-NEG PAST, drop did, not, the), one
  click each or Take all; each mock that doesn't match yet shows its likely switch, which Find tries first.
- **Dialects**: make a dialect of the open language; edit its sound changes and see what they do.
- **Script**: the Scripts lane's section: its options and the examples written in it.
- **Culture**: any section beyond the spec (the Culture lane's, and whatever is added to `sections/`), edited as
  its own list lines.
- **Bundle**: pack, the sections with sizes and versions, and verify.

A list (`.txt`) is edited as text and saved on every change, so its comments stay; ⌘Z undoes. A `.json` or
`.conlang` is edited in memory and saved by 💾 (a `.conlang` by packing). New languages and dialects go to
`tools/conlang/languages/`.

## How it is built

Standard library only. `server.py` (HTTP, one POST per verb under `/api/`), `docs.py` (open languages, changes,
undo, save, pack, verify), `views.py` (what each tab shows), `newlang.py` (a language from the five choices). Every
change goes through `edit.py`, the same code as `conlang.py edit`. The page is plain ES modules with JSDoc types
(`// @ts-check`), no build step: `js/app.js` (bar, try box, New language), `js/tabs.js` and `js/tabs_more.js` (the
tabs), `js/state.js`, `js/dom.js`, `js/api.js`. `mockup.html` is the mockup Ian approved on 2026-12-04.
