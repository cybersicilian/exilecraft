# The Urun script

Ian, 2026-12-03: "I'd like you to generate a glyph font for Urun".

Urun ([urun.md](urun.md)) was cut, not written, so its letters are runes: straight strokes and ticks a chisel makes.
They are an alphabet, one letter for each sound of the tongue file, and they are drawn from what each sound is. A
player who works out a few letters can guess the rest, the same way they work out the tongue.

![The letters, the figures and four Grove inscriptions](art/urun/specimen.png)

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
- The font has an 8 px cell with a 7 px ascent, like vanilla text. Each glyph is spaced by its own width, and a
  character the font lacks falls back to `minecraft:default`. It maps our letters (upper and lower case), `ʃ` for
  sh, `ŋ`, the digits with `↊` and `↋`, and the punctuation.
- `Script.URUN` in `libs/exile-rules` (`names/Script.java`) turns Urun in our letters into the font's characters:
  - `spell("Dunla Hosash")` gives `dunla hoʃaʃ`;
  - `figure(59)` gives `4↋`.

  Show the result in a component styled with the font:

```java
Component.literal(Script.URUN.spell(line)).withStyle(s -> s.withFont(ResourceLocation.parse(Script.URUN.font())))
```

## Where it shows

- **Cut text:** stones, posts, bells and tallies show Urun in its own letters. Line lengths stay about the same,
  since the glyphs are as wide as vanilla letters.
- **Books** keep our letters. A book is a scholar's copy, and the glossed reading (`Tongue.hear`) works on those
  letters.
- **Still to come:** what Linguistics shows on cut text, such as our letters or the gloss on hover, is open in
  [#2156](https://github.com/cybersicilian/exilecraft/issues/2156), with the Grove signs' hook-up.
