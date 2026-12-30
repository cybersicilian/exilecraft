# Block textures: our designs, Minecraft's style

Ian (2026-11-29): "Block art should more reasonably match minecraft's style and variants should be rooted in the chiseled / cosmetic block system", then "Don't just fucking do recolors, but keep it in the style."

So the textures are our own designs drawn by Mojang's rules, and a family's variants convert to one another at Chipped's benches.

## The pieces

- `pixel_style.py` is general, with no pack names in it. It holds the rules we measured from vanilla's textures, plus drawing primitives that follow them:
  - **Light:** from the top-left. A unit's top row and left column are its brightest shades; its bottom row is a shadow.
  - **Joints:** 1 px, in the darkest one or two shades.
  - **Faces:** clumpy noise in three shades, with the middle one the most common. No dithering and no gradients.
  - **Shades and tiling:** 6–7 shades per material, and every texture tiles.
  - **Primitives:** running-bond `courses`, `grid` tiles, `bevel`, `clumps` and `streaks` (wood grain), `crack`, ASCII `stamp`s for hand-drawn motifs, `rings` for log ends, and Voronoi `cells` for crusts.
- `designs_foundry.py` holds the Sunken Foundry's two stones in the order's bell-foundry theme (concept art and drafts in `docs/art/foundry-theme/` and `foundry_drafts/`):
  - Foundry stone: soot-black bellstone, cobalt-glazed tiles, bell-bronze bands on the pillar and a carved bell on the chiseled face. Fitted from a ChatGPT draft sheet with `block_fit.fit_fine`; the bell-mouthed shingles and the carved bell are drawn by hand, since the fit lost them.
  - Forge stone: rust firebrick with molten bell-metal (ember) in its joints and cracks, cast-iron bands, and a bell being cast on the chiseled face.
- `works_lab.py` holds the lab appliances' moving parts (leaching tub, hearths, retort, electrolysis cell); their still boxes are in `chemists_lab_models.py`, their faces in `chemists_lab.py`.
- `works_pit.py` holds the pit kiln by stage, the charcoal pit, the landfills and the Nullium bin, faces from `block_drafts/works_pit.png` (ChatGPT).
- `works_room.py` holds the workshops' furniture (the five grid benches, weapon and armour racks, specimen case, pickling crock, rod holder, scrubber, storehouse rack) the same way, its faces fitted from `block_drafts/works_room.png` (ChatGPT). A `Works` may name a render type (`layer`) and textures it doesn't write (`given`: the specimen case's frame is the wood's own planks, which each wood's model replaces).
- `works_hand.py` holds the ten hand stations (quern, crank saws, stamp mill, drawing bench, vise, rocker box, sawhorse, spalling stone, spinning wheel): boxes and moving parts for the working-block kit, and their faces fitted from `block_drafts/works_hand.png` (ChatGPT). Exile Core's `part/client/HandWorks` moves them; `working_blocks.py` writes them, with `--check`.
- `works_foundry.py` holds the Foundry's modelled pieces (bell mould, casting ladle, bell spout, bell jack): boxes and faces for the working-block kit, written by `working_blocks.py` with the rest of #1838's blocks. The ladle's bowl, metal and stream and the jack's arm and bell are moving parts (Exile Frontier's `FoundryWorksClient`); `Works.unshown` keeps a part (the ladle's stream) out of the item model.
- `traps.py` draws the Fish Pot and the Box Trap (Exile Core, `fishing/trap`): a woven pot with a rope rim and a cork float that rises when it is full, and a slatted crate (cutout gaps) tipped on a prop stick, baited, or sprung flat. It writes their textures and their block and item models; `--check`, `--sheet` (`docs/art/traps.png`).
- `sea_creatures.py` builds the 25 sea creatures (Exile Wilderness): `sea_shapes.py` holds each one's parts, boxes, cut-out fins and skin, `sea_kit.py` the box unwrap and preview, `sea_paint.py` the skin painter. It writes the skins and `SeaShapes.java`; `--check`, `--sheet` (`docs/art/sea-creatures.png`).
- `metal_family.py` writes the metal family's item forms no mod has (#1826: dust, rod, wire, gear) from one table shared with Exile Core's `crafting/MetalFamily.java`: the icon (drawn here, in the metal's ramp), item model, name, `#c:` tag, recipe, ledger row and family-manifest member; `--check` fails on a stale file or when the two tables differ, `--sheet OUT.png` lays the icons out for review. The decor blocks and the tin and silver ores are not in it yet.
- `works_sweep.py` writes the diegetic sweep's blocks (#1842: both cauldrons, the chemist's bench, the toilet, the storage jar, the Gunsmith's Vise): each keeps the boxes its hand-written model had, split into the still block model and its moving parts at `models/block/works/<block>_<part>.json` (the pot that tips, the retort, the night soil, the wax cap, the vise's jaw), plus items and the jar's blockstate; `--check` fails on a stale file.
- `designs.py` holds the pack's other own designs, and the masonry, polished slab and embers the stones share:
  - Redwood: deep wandering bark fissures with cross-checks, square growth rings with a bark rim, long-grain boards with staggered end joints, framed door and trapdoor panes with iron hinges, flat leaf sprays, and a sapling.
- `designs_wild.py` holds the Wake ring's designs (Exile Wilderness), merged into the same table by `build_families.py`:
  - Chalk: soft lumps with faint bedding and flint grit, the same chalk with flint nodules (white cortex, glint, cast shadow), a polished slab, and small ashlar.
  - Wetland and coppice: a rush tuft with lateral seed heads, smooth hazel bark with lenticels, a stool top ringed with cut stubs, hazel shoots at three heights, woven wattle (withies in front of one stake and behind the next), and the withy item.
- `designs_petrified.py` holds the Stonewood Barrens' petrified wood (#1711), a stone family with a wood grain: grey stone bark with the rust stone in its fissures and a clean cross fracture, rust and cream banded rounds with a radial check, the heart's opal glints, and dressed forms that keep the grain (parquet tiles, shakes for shingles, a fluted pillar, agate-banded polish, a carved fern). Its block data uses `blockdata.py`'s `silk`, `crafting_2x2`, `stonecutting` and `shape_cuts`.
- `designs_town.py` holds the town buildings' designs (Exile Command), merged the same way:
  - Command Post: a campaign table, an oak top in mitred boards around a pinned parchment map (inked shore, river, compass cross, copper and brass pins), plank aprons, square legs shod in brass, and a brass pointer rod (#752).
- `designs_redwood_items.py` draws the redwood door, sign, hanging sign, boat and chest boat item icons (#297). Only the boat and sign entity textures and the hanging-sign screen stay recolours, because they are UV atlases.
- `designs_fruitwoods.py` draws the nine fruit woods (pear, peach, lychee, mango, mangosteen, durian, bayberry, fig, hawthorn) from a trait table: each wood's bark (alligator plates, lenticel bands with gum, mottled, scaly fissures, sleek, flaking plates, speckled, elephant-skin folds, scaly strips with a thorn), grain, log end, board layout and door metal feed shared drawing functions. `designs_fruitwood_doors.py` holds each wood's own door and trapdoor joinery (f-holes, blossom, ledge-and-brace, herringbone, studded grille, lozenge, fretwork, arch, saltire); the door icon is the block door shrunk to an item, the other icons are the redwood shapes in each wood's ramps.
- `designs_dyeplants.py` draws the eighteen rare dye plants (#1536) on vanilla's cross model and the cochineal item (#1533), each told apart by its habit first (a beaded rush, a gold rosette, a trumpet bush, arching bells, black sedge with a marsh-light, a heather tuft, a briar dome, a lily, a buried bell, a weeping fern, a floret cushion, a frosted flower, a thistle, a pale upright bramble, a face-on trumpet vine, an ember star, a candle wick, a starburst) and its colour second; `mods/exile-wilderness/tools/gen_dye_plants.py` writes their models, loot and worldgen.
- `tree_icons.py` draws the emblem items that stand as tree icons for formed machines with no item of their own (the stoneworks yard, milking parlour, abattoir and cloning vat; registered by Exile Core's `progress/TreeIcons.java`): hand-placed 16 px drawings in palette ramps to [docs/sprite-style.md](../../docs/sprite-style.md), and their item models. `--check`, `--sheet out.png`.
- `canopy.py` draws the grafted orchard leaves (#2521) and selected wild bark, log ends and leaves in `mod_look`. `terrain.py` draws rock and ground faces there, using the same mineral grains as `ore_look` baked directly into each host. Both accept `--check`. Use `test_terrain.py` through unittest discovery to check coverage, model slots and ore visibility.
- `structure_faces.py` owns the Wayworks floors and terracotta, fortress masonry, bookshelves and webs in `mod_look`, plus the wattle door, ruin finds, grave markers and dungeon traps. The urn uses the crock's rim slot for the sides. Check with `python3 tools/textures/structure_faces.py --check` and `python3 -m unittest discover -s tools/textures -p 'test_structure_faces.py'`.
- `depths.py` draws Wilderness seabed, reef and selenite textures. `reef_fit.py` runs just the three reef blocks and previews them beside the roe from `item_drafts.py`. `dimension_flora.py` draws cave and dimension overrides in `mod_look`, including the animation timing for glitterkelp and oxyhelium. Run each with `--check`. Keep glow overlays on the same grid as their base and run `test_depths.py` through unittest discovery after changing stems or frames.
- `biome_flora.py` owns the biome and wild crop cutouts in `mod_look`. Keep tall stems aligned across every top and bottom pair. `gardens.py` writes the six climate variants of the wild garden using the existing kind and ripe states. `mushroom_fit.py` draws woodland caps with a shared White Button shape and fits the item drafts. Each supports `--check`.
- `meadow.py` owns the 12 seasonal flowers’ buds and seed heads (#1781) and the goldenrod and tinted sungrass cutouts in Core’s `mod_look` pack. Their ground anchors and profiles are drawn for the crossed block planes. Compare them to the open flowers at 1× and run `python3 tools/textures/meadow.py --check` after editing.
- `sky_crops.py` draws the sky crops (docs/sky-life.md, #2701): cloudcotton's and sunmelon's eight growth stages on vanilla's crop model and starmoss's hanging tuft, in the keystone herbs' way; `keystone_herbs.py` draws stormbloom, the eighth herb, and leaves a picked bloom that `item_drafts.py` fits to that script. `--check`, `--sheet`.
- `gems.py` generates the 79 mineral-coloured rough and cut pairs and standalone models from `docs/progression/gems.json`; `--check` verifies the assets and `docs/art/gems-contact-sheet.png`. The lapidary mapping selects each pair through `GemModels`. The `precious` and `kernels` sheets feed `crop_mineral_drafts.py` for gems and crop seeds. Run `mystical_agriculture.py --check` for seeds and their animation metadata.
- For the remaining crop pairs run `arcane_crops.py` and `item_icon_models.py` together. Both accept `--check`. The pack crops use the flower hue from `mystical_crops.json` to paint their items offline. Only their flowers receive the mod tint. Air, earth, water and fire use neutral sprites and the mod tint on both items. Their item models go in Core's `mod_look` pack above the originals.
- `layered_drafts.py` fits the field kit and orchard sheets, including the whole skill drawings. Run `../skills/skill_icons.py` after it to publish the latter. The three logic ribbons belong to `../art/gen_logic_card_faces.py`, the two casing marks to `../explosives/sprites.py` and the nine steps to `mods/exile-compat/tools/gen_train_parts.py`.
- `reactor_art.py --check` verifies the RBMK faces and fuel icons. `mod_look_items.py --check` verifies the foundry metals, HarvestCraft seeds, Fossils Legacy cuts and Neovitae vials in Core’s top resource pack. The repairs and aquatic items use `item_drafts.py` and `layered_drafts.py`.
- The iron, copper, gold and zinc chains use the hand-fitted grids in `item_drafts/foundry_metals_fit.json`. The prompt and source sheet sit beside them. Digits index the first ramp and letters the second. A dot leaves the slot clear. Keep rough ore and the cast bar full width, with the single nugget centered at 12 px inside the same 16 px slot. Regenerate with `python3 -B tools/textures/mod_look_items.py` and check the wiki with `python3 -B -m unittest discover -s tools/wiki -p 'test_item_art.py'`.
- `bee_nests.py` redraws Complicated Bees' wild nest, which Exile Core ships over the mod's own (Core loads after it): a shell of papery scales, a comb top and a rooty mud bottom, untinted, under a grey wax layer (comb caps, the entrance lip, drips) that the game tints with the species' nest colour (tintindex 1, cutout). It also writes the eight wild species' muted nest colours into `exile-progression`'s species overrides (`--cb <jar>` re-copies them from the mod). Designed from a ChatGPT draft (`nest_drafts/`); `--check`, and `--sheet out.png` for every species beside the old nest.
- `chemists_lab.py` draws the Chemist's lab (#1189): the bench, leaching tub, roasting hearth, retort and cupel hearth, and writes their block models, blockstates and item models (`chemists_lab_models.py`) with `--check`; `--sheet` renders each model with `block_preview.py` (a general three-quarter view of any block model: element rotations, UVs, translucency) into `docs/art/chemists-lab.png`.
- `modifier_icons.py` draws one icon for each of exile_tinkers' Tinkers modifiers (#1733) from the pixel maps in `modifier_icons_art.py`, and for each Tinkers material trait that came without one (`modifier_icons_traits*.py`, whose shared shapes are in `modifier_icons_shapes.py`), and writes `tinkering/modifier_icons.json`; `--check` fails on a modifier with no icon, a drawing with no modifier, or two modifiers sharing a picture, and `--sheet out.png` shows them all.
- `tools/skills/skill_icons.py` (outside this folder, painted with `modifier_icons.paint`) draws the icon of every skill, perk, unlock, bonus and boon (#740).
- `item_drafts.py` fits ChatGPT-drawn sheets to 16x16 item sprites ([docs/sprite-style.md](../../docs/sprite-style.md), #1794): `item_drafts/<sheet>_raw.png` and its prompt, cut and fitted by the general `sprite_fit.py` (ramp snap, cell vote, rim, 16 colours at most), bound to textures and ramps in `item_drafts/sheets.json`; `--check`, and `--sheet out.png` for before and after. `item_drafts_bind.py` binds a new sheet (current ramps kept, strays refused); a generator that still draws one of these skips what `item_drafts.drawn()` names. A clay drawing serves the fired and the unfired item on two ramps.
- The other ChatGPT drafts are fitted the same way, each script with its drafts beside it and `--check`: `icon_drafts.py` (the shapes of `tools/skills/skill_icons.py` and `modifier_icons.py`), `layered_drafts.py` (tinted layers, animated strips, 18 px effects), `large_drafts.py` (sprites of 24 to 64 px) and `tinkers_tool_drafts.py` (our Tinkers tools: one drawing a tool, its parts told apart by hue, with every material variant).
- `block_faces.py` fits ChatGPT-drawn sheets of block faces (`block_drafts/<sheet>.png`, drawn by `block_drafts/draft.sh` from `<sheet>_prompt.txt`) to 16 px tiles with `block_fit.face`, bound to textures and ramps in `block_drafts/faces.json` (`--bind SHEET COLUMNS NAME...` picks each face's nearest ramps; `--cut NAME` keeps the draft's magenta as clear texels, for a pane); `--check`, `--sheet out.png`.
- `upgrade_blocks.py` writes the machine upgrade grade blocks' models and blockstates (#2602) on faces fitted from `block_drafts/blocks_05.png`: a cube of the grade's metal with its kind's plate standing proud on each side, the lit plate while the upgrade counts (`addon_used`); a core is a column on the iron casing. `--check`.
- `coverage.py` names who draws every block texture in our mods: a family member, an `elsewhere` entry in `families.json` (a glob and its generator or a note, for hand art and names built in code), or a generator script that names the file. It exits 1 on any unowned texture.
- `missing_art.py` lists the item art still missing, where a ChatGPT backfill starts: a model naming a texture of ours that no file holds, an item model drawn only with vanilla textures (or whose `_comment` calls it a placeholder or stand-in), and an item in the lang file with no model. It exits 1 on any gap.
- `art_queue.py` writes [docs/art/queue.md](../../docs/art/queue.md), the one ordered queue of art the pack still owes, from `docs/art/queue.json` joined with plan-100.csv's art rows, the art lines of `docs/systems/*.md`, prompts staged with no drawing yet and `missing_art.py`'s gaps; `--check` fails on a row or issue with no entry. A staged item sheet is `item_drafts/<sheet>_prompt.txt` plus `<sheet>_cells.json` (the cells `item_drafts_bind.py` takes) and no `_raw.png`: `draft.sh` draws only those.
- Other mods' textures drawn in the pack's look (Create's coal burner, Steam 'n' Rails, Bells & Whistles) go into Core's top pack `resourcepacks/mod_look` (always on, above every mod): `item_drafts.path()` sends a texture there when no mod of ours holds its namespace. `tools/multiblocks/look_check.py --check` fails on a formed model drawing from vanilla or another era's sheet (#2546).
- `families.json` holds the ramps and the members. A member with `"draw"` is a design. A member with `"from"` recolours a vanilla texture; only entity and item textures do that (boats, signs, the door item), because their UV layout must match vanilla's. `compare` names the vanilla texture that sits beside a design on review sheets.
- `build_families.py` writes everything:
  - each texture;
  - LabPBR `_n`/`_s` maps (`pbr.py`);
  - for glowing designs, a flickering emissive overlay and a two-element model with `neoforge_data` light 15, so the forge glows without shaders;
  - for families with `"chipped"`, an item tag `<ns>:chipped/<group>` and a `chipped:workbench` recipe, conditional on Chipped being loaded.
- `blockdata.py` writes, for a family with `"blocks"`, everything a block needs besides its Java registration: blockstates and models (cube, pillar, stairs, slab, wall; the tables match vanilla's stone bricks), item models, loot (with a `breaker:#tag` rule and Silk Touch drops), tags, stairs/slab/wall/mossy/smelting recipes, lang, and the family's members in Exile Core's families manifest. It fails if the Java source named in `"java"` lacks a registration for any id it writes.
- `ctm.py` cuts Athena's four connected-texture sprites (empty, horizontal, vertical, center) from a framed texture; a member with `"ctm": true` gets them under `<texture>_ctm/` with `_n`/`_s` maps, and its blockstate gets the `athena:ctm` loader (#641). Polished foundry, forge and chalk connect; bricks, tiles and logs already tile.
- `vanilla_kit.py` reads the client jar, makes contact sheets and holds the recolour tools used for entity and item textures.

```bash
python3 tools/textures/build_families.py                          # build everything
python3 tools/textures/build_families.py --family redwood --sheet /tmp/sheets   # vanilla / before / after sheets
python3 tools/textures/build_families.py --check                  # exit 1 if any output is stale
python3 tools/textures/coverage.py                                # exit 1 if any block texture has no owner
```

The scripts need Pillow and numpy. Output is deterministic: every design has a fixed seed. The client jar is found in the launcher folder or the Gradle cache; pass `--jar` to use a different one.

## Cohesion rules (the aesthetic pass, 2026-11-29)

Every texture in our mods follows these, so the pack reads as one set. `style_audit.py` measures them.

- **One palette.** Draw from `palette.json`'s shared ramps (fired clay, copper, brass, iron, steel, stone, wood, rope, leather, parchment, linen, glass, salt, resonance, ember, foliage, gold, ink). Two textures of one material use the same ramp. A new material gets one ramp there.
- **Shades:** blocks 5–7 per material; items at most about 16 colours in all (vanilla's busiest items about 20). No gradients, no dithering, no smooth-resized painting; a pixel-art draft is fitted by rule ([docs/sprite-style.md](../../docs/sprite-style.md)).
- **Items and icons** follow [docs/sprite-style.md](../../docs/sprite-style.md), Ian's reference sheet (2026-12-02): a silhouette lit from the top-left (`sprite_kit.dome_shade`), rimmed in the darkest shade of the material it bounds, never pure black. Vanilla's ingots, flint and bottle are the comparison. Size 16x16 (Tinkers' large tools 32x32).
- **Blocks:** no outlines, every face textured (no flat fills: even smooth metal or glass has a clump or streak layer and a bevel), tiles seamlessly.
- **Saturation:** at most about 0.75 mean; vivid colour is kept for glow (ember, Resonance) and for gems.
- **Glow means something.** Resonance is the one blue-white (`resonance` ramp); heat is `ember`. Nothing else glows in those colours.
- **By act:** a texture's materials match its act's signature look (design document, Look table; summary in `palette.json`'s `_doc`).

```bash
python3 tools/textures/style_audit.py mods/exile-*/src/main/resources/assets --out /tmp/audit   # audit.tsv + contact sheets
```

## How Chipped variants work

Chipped 4.0.2 pools every `chipped:workbench` recipe, and any Chipped bench takes the first recipe whose ingredient list matches the item. So a mod adds its own group with one item tag and one recipe over it, without overriding Chipped's `mason_table.json`. Keep each item in only one group. Chipped's art is All Rights Reserved; we never copy or recolour it. Groups now: `exile_frontier:chipped/foundry_stone`, `exile_frontier:chipped/forge_stone` and `exile_wilderness:chipped/petrified_wood` (every full-block member except cobbled and mossy, which are crafted, not chiselled). Every Compat's Chipped modules are disabled for modded woods, including redwood, following Ian's 2026-12-01 vanilla-only decision (see `docs/progression/design-calls-tightening-1201.md`, call 49).

## Logical completion

Ian (2026-11-29, #297): a stone family carries every member of Exile Core's `stone` family: raw, cobbled, polished, bricks, cracked and mossy bricks, tiles, pillar, chiseled, stairs, slab, wall, Chipped variants and a Create-style cut block. Foundry and forge stone both do. Raw stone drops cobbled unless mined with Silk Touch; cobbled smelts back to raw; mossy bricks are bricks plus a moss block; stairs, slabs and walls come from cobbled, polished, bricks and tiles. All of it needs `#exile_frontier:foundry_breakers` to drop.

## Adding or changing a design

1. Write a function in `designs.py` that returns `(Canvas, glow mask or None)`. Lay it out with `courses`, `grid` or a `stamp`, fill faces with `clumps` or `streaks`, light it with `bevel`, and set joints to shades 0–1. Draw motifs by hand as 16x16 ASCII.
2. Add a ramp to `families.json`: exactly the shades used, darkest first. For stone and wood: 0–1 joints, 2 shadow, 3–5 faces, 6 highlight.
3. Add the member, then build with `--sheet`. Judge it at 1x and 8x, tiled 3x3 beside its `compare` texture, before calling it done.

## Boss models (GeckoLib)

Boss entity models are painted here too, by `geo_paint.py` and `skin.py` from the same `palette.json` ramps, with
their own tools: `geo_build.py` (rings and rods out of rotated cubes), `anim.py` (choreography baked into clips),
`anim_fx.py` (a clip's particles and sounds, `<model>.effects.json`, baked in as GeckoLib keyframes),
`geo_preview.py` (a still or a strip of a clip, without a game), `geo_cracks.py` (a parted boss's damage crack map),
`geo_zfight.py` (stands flush faces apart so joints don't flicker),
`oritech_machines.py` (Oritech's machine models repainted in the Foundry look on their own UVs, #268; `geo_preview.py`
reads Blockbench's per-face UVs as well as box UV),
`bosses.py` (writes them into Exile Frontier) and
`geo_viewer/` (a browser page that plays the mod's clips as the game layers them, with the server's timings on the
timeline; serve the repository with the `geo-viewer` entry in `.claude/launch.json`).
Drafts and rig scripts live in `boss_drafts/`. The whole pipeline is in `docs/bosses/README.md` § Building a boss's
look.

Other mods' mobs drawn on models of ours (the rat first) use the same painter at one texel a pixel: drafts in
`creature_drafts/`, written into Exile Core by `creatures.py` (`docs/creatures.md`).
