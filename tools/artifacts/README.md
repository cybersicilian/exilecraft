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
- **Ordinary rolls** use the 497 ids in `library.txt`, checked against `ArtLibrary.required(ArtifactMaterials.all())`.
  Run `python3 tools/artifacts/gen_library.py --write` after changing the material table.
- **Realm commissions** use the materials in `legends/realm/peoples/*.json`. `Making` chooses the material and
  `Heirlooms.main` allows it for the main part even when the ordinary table uses it only as a gem.
  `artparts.drawing_library()` adds these combinations for blades, banners, crowns, rings and chalices (relics).
  The shipped library now has 543 layers. Regenerate the drawings after changing a culture's material list.
  Keep the five forms in sync with `Heirlooms.form`.

## Shipped artwork

`pixel_parts.py` holds the original 16px drawings. Each line of a piece is a row in its layout box.
The surface patterns carve wood grain, facets, highlights and seams inside the joins. Stones have socket-specific
cuts. Engravings use a dark recess under a bright 3×5 or 5×5 motif.
Wear follows the edges in paired scratches, chips and patina without covering the inlay or gem.
The colour budgets allow for every layer in a finished item. Rendering requires Pillow and NumPy.

```sh
python3 tools/artifacts/gen_library.py --check
python3 tools/artifacts/pixel_parts.py --write  # or --into DIR for a trial library
python3 tools/artifacts/pixel_parts.py --check  # compare every pixel with the source drawings
python3 tools/artifacts/artparts.py check       # exact coverage, dimensions, transparency and distinct artwork
python3 tools/artifacts/artparts.py preview
```

## Check a build

The exporter and the drawing tools share the ordinary and commissioned inventory in `part_ids.py`.
The archive verifier checks the effective client JARs after client overrides. Run it on the candidate
and use the three JARs from that same build for the optional Java 21 contact sheet.

```sh
python3 -B pack/tools/verify_sprites.py "$ARCHIVE"
core=mods/exile-core/dist/exile_core.jar
legends=mods/exile-legends/dist/exile_legends.jar
tinkers=mods/exile-tinkers/dist/exile_tinkers.jar
java -Djava.awt.headless=true -cp "$core:$legends" tools/artifacts/CheckHeirlooms.java "$legends" "$tinkers" /tmp/heirlooms.png
```

The sheet fixes one artifact identity, tests three powers per form against all seven deeds and no deed,
and checks visible, repeatable inlays with unchanged alpha on the native gear textures. In-game checks
still cover animated models, actual registry drops, bench transfer and rejoining.

## Engravings for equipment

`GearPatterns` stores the wide and slim cuts and metal palettes. `GearEtching` fits them to the
resolved model and places wear around the crest. The registry ID selects the host's motifs and
damage sites. An inherited jewel and wear state travel with the history. Models without a usable
inventory surface get a small seal. A server-marked unique keeps its own art and claim, including
when it receives an heirloom power. It cannot be spent as a donor.

Run the following with Java 21, Pillow and the installed mods directory in `MODS` (core as above).
The test exercises the renderer directly even for types normally carrying a unique mark.
It uses representative part masks and front projections of boxes. Only a client can check final
perspectives, model substitutions, materials and decoration ordering.

```sh
out=$(mktemp -d)
client=mods/exile-tinkers/src/main/java/com/cybersicilian/exile_tinkers/forge/client
python3 -B tools/artifacts/gear_masks.py "$MODS" > "$out/masks.tsv" &&
javac -proc:none -cp "$core" -d "$out" "$client/GearEtching.java" "$client/GearPatterns.java" tools/artifacts/CheckGear.java &&
java -Xmx256m -cp "$out:$core" com.cybersicilian.exile_tinkers.forge.client.CheckGear "$out/masks.tsv"
```

## Alternative draft workflow

Use `fit --into DIR` to experiment separately from the shipped artwork.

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
- **Shipped method (#3285)** draws directly inside each layout box at inventory resolution. The source maps,
  material cuts and mark placements in `pixel_parts.py` keep the mating edges aligned without resampling.
