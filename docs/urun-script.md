# The Urun script

Ian, 2026-12-03: "I'd like you to generate a glyph font for Urun". Then: "make it a bit more compressed as well -
maybe some runes can appear in the same character?"

Urun ([urun.md](urun.md)) was cut, not written, so its letters are runes: straight strokes and ticks a chisel makes.
They are an alphabet, one letter for each sound of the tongue file, and they are drawn from what each sound is. A
player who works out a few letters can guess the rest, the same way they work out the tongue.

![The letters, the figures, the bound syllables and four Grove inscriptions](art/urun/specimen.png)

## How the letters are made

- **Consonants** stand the full height on a stem.
  - Where the mark sits says where the sound is made: at the head for the lips (p b m f v), at the middle for the
    tongue tip (t d n s z sh), at the foot for the back of the mouth (k g ng h).
  - What the mark is says how the sound is made: a rising tick is a stop, a pocket closed by the stem is a nasal, a
    flat bar is a hiss, and two bars are sh.
  - A voiced sound mirrors its mark onto the other side of the stem: t has one tick, d has two.
- **Flowing sounds:**
  - r and l have a falling tick (a stop's tick rises): r's at the head, l's at the middle.
  - y is a fork.
- **Vowels** are short stems, so a word's vowels stand out below its consonants.
  - A mark at the head is a close vowel (i, u) and a mark at the middle a mid one (e, o).
  - A mark on the left is a front vowel (i, e) and one on the right a back vowel (u, o).
  - a, the open vowel, spreads at the foot.
- **Figures** are tallies in twelves on a ground line, like the colliers' tallies. Each four is a bar over the line
  and each one is a stroke rising from it, so 7 is one bar and three strokes. Zero is the bare line, and 59 is
  written 4↋ (four twelves and eleven).
- **Marks:** two cuts end a sentence and one cut is a comma. The script has no capitals.

## Bound syllables

A consonant and the vowel after it are cut as one rune. The vowel leaves its own stem and becomes a mark over the
consonant, one row above it with a free row between, and the mark keeps the vowel's features:

| Vowel | Mark over the consonant | Why |
|---|---|---|
| i | a dot at the left | close (small), front (left) |
| e | a short bar at the left | mid (longer), front |
| u | a dot at the right | close, back (right) |
| o | a short bar at the right | mid, back |
| a | a bar over the whole rune | open: it spreads |

So *ka* is k with a bar over it, *ruk* is r with a dot at its right and then a bare k, and *eka* is a lone e and
then a bound *ka*. A vowel stands alone only at the start of a word or after another vowel, and a consonant stands
bare only when no vowel follows it. That makes Grove texts 35 to 40% shorter in runes: "Einhar Tamun hunur dunim ve
rukimut piraka." is 23 runes instead of 37. Every consonant binds every vowel (18 x 5 = 90 syllables), so binding
never depends on the word.

Urun never uses f, z or ng, but they follow from the rules, so foreign names can be spelled. Other letters fold
onto Urun ones: c and q become k, w becomes v, j becomes y, and x becomes ks.

## Files

- `tools/urun/script/glyphs.py` draws every glyph from those rules. `--show "rukimut"` prints glyphs as text. Run
  it with no arguments to write three files:
  - the Minecraft font, `exile_core:urun`: `mods/exile-core/src/main/resources/assets/exile_core/font/urun.json`
    and `textures/font/urun.png`;
  - `docs/art/urun/Urun.ttf`, a TrueType copy for documents and tools;
  - the specimen above.

  The script checks that no two glyphs are alike and that every sound in the tongue file has a letter.
- The font has two bitmap sheets:
  - `urun.png` holds the plain runes: our letters in upper and lower case, `ʃ` for sh, `ŋ`, the digits with `↊`
    and `↋`, and the punctuation. Its cells are 8 px with a 7 px ascent, like vanilla text.
  - `urun_bound.png` holds the bound syllables, at U+E100 onward. Its cells are 10 px with a 9 px ascent, so the
    vowel mark rides two rows above the rune. That still leaves a free row between sign lines, which are 10 px apart.

  Each glyph is spaced by its own width, and a character the font lacks falls back to `minecraft:default`.
- `Script.URUN` in `libs/exile-rules` (`names/Script.java`) turns Urun in our letters into the font's characters:
  - `spell(text)` binds each consonant with the vowel after it;
  - `loose("Dunla Hosash")` gives `dunla hosaʃ`, every rune alone, for a key that teaches the letters;
  - `figure(59)` gives `4↋`.

  The syllables' order (`pbmfvtdnszʃkgŋhrly` x `aeiou`, from U+E100) is the same in `Script.URUN` and
  `glyphs.py`. Change one and you must change the other.

  Show the result in a component styled with the font:

```java
Component.literal(Script.URUN.spell(line)).withStyle(s -> s.withFont(ResourceLocation.parse(Script.URUN.font())))
```

## Where it shows

- **Cut text:** stones, posts, bells and tallies show Urun in its own letters. A line of runes is narrow: loose it
  takes about 0.7 of the width of the same line in vanilla letters, and bound about half, so one sign line holds
  what took two.
- **Books** keep our letters. A book is a scholar's copy, and the glossed reading (`Tongue.hear`) works on those
  letters.
- **Still to come:** what Linguistics shows on cut text, such as our letters or the gloss on hover, is open in
  [#2156](https://github.com/cybersicilian/exilecraft/issues/2156), with the Grove signs' hook-up.
