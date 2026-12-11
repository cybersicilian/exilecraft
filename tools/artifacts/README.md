# Artifact parts library

Generated artifacts (docs/realms.md R9, #1425) draw their sprite from parts: `ArtifactGenerator` gives each artifact an
`ArtRecipe` (library ids, bottom layer first), and `ArtSprite.compose` (libs/exile-rules, pure) stacks the parts. No
image model runs in game.

## The contract

- **Ids** (`ArtLibrary`): `<form>/<part>/<material>` for a part in one material (`blade/head/silver`),
  `<form>/engraving/<motif>_<n>` (4 drawings of each of 5 motifs), `<form>/wear/<worn|battered|tarnished>`. A fine
  artifact has no wear layer.
- **Files:** `mods/exile-legends/src/main/resources/assets/exile_legends/textures/artifact/<id>.png`, each a whole
  16x16 square with the part already in its place on its form's layout (`layouts.json`). Assembly is only stacking.
- **Stacking:** a part is drawn over what is beneath; engravings and wear are clipped to the ink beneath. A missing
  engraving drawing falls back to that motif's `_0`; a missing material part is left out and reported, never
  recoloured from another material (the block-art rule).
- **What must exist:** `library.txt`, generated from `ArtLibrary.required(ArtifactMaterials.STARTER)` (357 ids: 104
  material parts, 220 engravings, 33 wear layers). `ArtSpriteTest` fails when the two differ. To regenerate it, run
  `ArtSpriteTest.main` and write its output to `library.txt`.

## The tool

```
uv run --with pillow --with numpy tools/artifacts/artparts.py prompts [FORM...]  # drafts/<form>_{parts,marks}_prompt.txt
uv run --with pillow --with numpy tools/artifacts/artparts.py draw [FORM...]     # codex image_gen, sheets with no draft
uv run --with pillow --with numpy tools/artifacts/artparts.py fit [FORM...]      # drafts -> library (--into DIR to try)
uv run --with pillow --with numpy tools/artifacts/artparts.py check              # coverage by form
uv run --with pillow --with numpy tools/artifacts/artparts.py preview            # preview.png of assembled samples
```

`fit` takes a form's sheet (`drafts/<form>_<kind>_raw.png`, magenta-keyed, cut by `sprite_fit.cells`) or one-part
files on a clear background (`drafts/<form>/<part>_<rest>.png`, e.g. `drafts/blade/gem_amethyst.png`), snaps each to
its material's ramps (`materials.json`, ramps in `tools/textures/palette.json`) and fits its ink into its box with
`sprite_fit`'s vote, rim and colour cap.

## Drawing: what the pilot showed (2026-12-11)

- Codex `image_gen` (the sprite-style route) was out of credits until 2026-12-15, so the pilot used PixelLab
  (`create_image_pixflux`, 64x64, no background; ten generations). The drafts are in `drafts/pilot-pixellab-blade/`.
- **PixelLab ignores "alone, no hilt":** every "blade head" came back as a whole sword, and the oak "hilt" as a wooden
  sword. A whole-object generator does not draw separable parts, so those drafts are not library parts and were not
  fitted. The standalone pieces (a gem, an engraving of crossed swords) came out fine and fit cleanly
  (`drafts/blade/`).
- **Next method (#3285):** draw one base sprite per form, then for each part and material *inpaint* only that part's
  region of the base with the material's words, and cut the part out by its mask. The parts line up by construction,
  and each is still drawn in its own material, not recoloured. Engravings, wear and gems can stay one-part drafts.
