# Pixel scripts for conlangs

Ian, 2026-12-04: "develop a light pixel font generator model as well that builds out a font", then: "include a vast
variety of different writing structures as well and base it on the vocabulary, phonemes, and structure of the
underlying language".

From any spec `tools/conlang/conlang.py` loads (a vocabulary list, a CSV, a JSON spec, or `urun`), this makes a
whole writing system and its font: a Minecraft bitmap font, a TrueType copy, `script.json` (every character, what
it writes, how to spell) and a specimen sheet. Like the translator, it is a model with no training: every glyph is
built from the spec by small deterministic rules, and the same spec always gives the same script.

```bash
python3 tools/conlang/font/script.py tools/conlang/examples/sarn.txt
```
```bash
python3 tools/conlang/font/script.py urun --show "kam kur nu"
```
```bash
python3 tools/conlang/font/script.py tools/conlang/examples/tazhri.txt --gallery docs/art/scripts/gallery-tazhri.png
```
```bash
python3 tools/conlang/tests/test_font.py
```

From Python, `script.make_font(spec, opts=None, namespace="exile_core")` returns the same files as
`{relative path: bytes}`; the `.conlang` bundle (`tools/conlang/bundle.py`) puts them under `font/`. The output is
deterministic (the TTF carries no timestamp), so a sha256 per file is stable. `script.json` alone is enough to draw
text: each unit's `key` (what it writes), `char`, `advance` and `bitmap` rows, and the cell's size and baseline.

Output goes to `docs/art/scripts/<name>/`. The Minecraft font is `exile_core:script/<name>` under `minecraft/assets/`
(`--namespace` changes it); copy that tree into a mod's resources to use it.

## What the language decides

| Choice | Read from | Rule |
|---|---|---|
| Letters | the words, names and sounds | every letter used, most used first; `sh th zh ch kh gh dh ph` are one letter when the sounds list them or two words use them |
| Kind of script | how syllables are built (`phonotactics.py`) | 3 vowels or fewer, or mostly consonants: **abjad**. Nearly all open syllables, no clusters, few CV pairs: **syllabary**. Closed syllables common, clusters rare: **syllable blocks**. Mostly open: **abugida**. Otherwise **alphabet** |
| Look | the consonant mix | whichever of stops, hisses and flowing sounds is furthest above its usual share: stops are cut (**angular**), hisses brushed (**round**), flowing sounds stamped (**square**) |
| Letter shapes | each sound's features | a consonant is a stem with a mark: the band says where the sound is made, the shape says how, a second mirrored mark says voiced. A vowel's mark says its height and front or back. Palatals stand on a crook; y and w are forks |
| Grammar signs | the affixes and case endings | each affix of two letters or more is one framed sign: a box for a case, an arch for a tense, a cup for number, a bracket for degree, a lid for person |
| Figures | the number base | to twelve: hanging tallies under a top line, a bar per four, a stroke per one. Thirteen to twenty: between a top line and a foot line, a stroke hanging per one and a stroke standing per five. Ten and eleven are `↊ ↋`, twelve to nineteen private-use characters from U+E3EC |
| Which band and mark mean what | the spec's seed | so two languages with the same sounds still look different |

## The kinds

| Kind | A character writes | How it is drawn |
|---|---|---|
| alphabet | one sound | the featural letter |
| abjad | a consonant | vowels go unwritten, except a word's first and last, on a carrier stroke (as matres lectionis) |
| abugida | a consonant with the commonest vowel | another vowel is a mark over it (left front, right back, a dot close, a bar mid, the full width open); two dots kill the vowel |
| syllabary | consonant + vowel | as Canadian syllabics: a figure per consonant (wedge, cup, hook, angle, zigzag by place; an inner mark by manner), turned or mirrored per vowel; a final is the figure small and raised |
| block | a whole syllable | as Hangul: the first consonant top left, the vowel beside it, the last consonant lying along the foot, each at its own 8 px size inside a 16 px square |

## Header switches

Put these in a vocabulary list's header (they land in the spec's grammar as `script`), or pass `--set key=value`:

```
# script.kind: alphabet | abjad | abugida | syllabary | block
# script.style: angular | round | square
# script.cell: 8 .. 16              # script.weight: 1 | 2          # script.slant: 0 .. 0.4
# script.vowels: stem | ring | box   # script.design: featural | free  (free: arbitrary Latin-like letters)
# script.places: lab tip back        # script.marks: stop=tick nasal=pocket fric=hook sib=bar liquid=fall
# script.digraphs: sh th | none      # script.signs: yes | no        # script.direction: ltr | rtl
```

## Reading it back

`Script.read(glyphs)` is the exact inverse of `spell` (`reader.py`): each character's key turned back into letters
(an abugida's bare consonant with its inherent vowel, `k|` alone, a syllable block whole, a sign as its affix), and a
run of figures read in the language's base. An abjad leaves vowels out, so it is read as abjads are, by the words:
each written stem is looked up among the language's words and grammar words, or as a word plus the grammar's
endings; `readings()` gives every candidate when two words are written alike. A word no entry fits reads as its
consonants with the commonest vowel between them. `tests/test_font.py` holds `read(spell(w)) == w` for every word
and example line of every example language in its own script, every kind but the abjad on three of them (and
right to left), and `spell(read(x)) == x` everywhere.

In a `.conlang` the script is the derived section `script/` (`tools/conlang/sections/script.py`), which also gives
translation its hook: `spell(spec, text)`, `read(spec, glyphs)`, `readings`, `looks_written` and `png`.

## The invariants

`check.py` (and `tests/test_font.py`) hold every script to:

- **legible at its cell**: no glyph's strokes run together (no solid 2 x 2 at stroke 1; no merged band at heavier
  strokes), nothing below the baseline, the cell 16 px or less;
- **no collisions**: every two glyphs differ by at least two pixels; when the features would draw two letters alike,
  the generator adds the first mark from a fixed ladder (a bar over, a bar under, a dot over, ...) that sets it apart;
- **coverage**: every word of the language spells into characters the font has, and every figure of its base is
  drawn.

When a cell is too small for that, the next size up is tried. Rounded scripts start at 12 px, syllable blocks need
16.

## Files

| File | What |
|---|---|
| `script.py` | the command |
| `letters.py` | the letter inventory and each letter's sound features |
| `phonotactics.py` | syllables and the choice of kind |
| `glyphs.py` | the lattice, the featural design, styles, drawing, the ladder, figures, marks, sign frames |
| `forms.py` | syllabary figures and turns; syllable blocks |
| `structures.py` | building a script of each kind, and spelling text in it |
| `write.py` | the Minecraft font, the TTF, `script.json`, the specimen and the gallery |
| `check.py` | the invariants |
| `reader.py` | reading glyph text back into words (`Script.read`) |
| `parity.py` | fixtures holding the game's speller (exile-rules) to this one |

Urun also has its own hand-built runes (`tools/urun/script/glyphs.py`, `exile_core:urun`), which this generalises;
the generated Urun script is a separate font and replaces nothing.

## In Minecraft: two sizes

The main font (`<ns>:script/<name>`) draws its pixels 1:1, which suits signs, banners and stones. A script 14 px tall
or more (syllable blocks, rounded scripts with marks over them) runs to two lines of vanilla text, so it also gets
`<ns>:script/<name>_line` at half the height, to sit in a line of chat or a book (sharp at GUI scale 2 and up).
Scripts 9 to 13 px tall keep the one 1:1 font: at most a line and a half, and halving them would lose strokes.
`script.json`'s `minecraft` lists each font with its height and what it is for.

## Limits

- The game spells in a generated script with `Script.generated(json)` (exile-rules `names/GeneratedScript.java`),
  a port of `spell` held to it by `parity.py`'s fixtures (`GeneratedScriptTest`; rerun `parity.py` after changing
  the speller). `script.py SPEC --install mods/exile-core/src/main/resources` ships a script: its fonts and
  `data/exile_core/scripts/<name>.json`. Generated Urun is installed; no sign or book uses it yet (#2156). The
  game does not read glyphs back; only Python does.
- Bases above twenty have no figures; `build` refuses them.
