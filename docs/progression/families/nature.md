# Nature family: Dynamic Trees, DT Plus, DT Quark, DT Terralith, Complicated Bees, Serene Seasons

Audit of 29 Nov 2026, wave 2 the same day. Ledger: `ledger/nature.csv` (171 rows; every item and block of the six namespaces covered,
`build.py --check --coverage nature` clean). Sources: the content index for the six jars, the installed default
configs, design.md "Climate, soil and living things" and "Bees and genetics", the flora tab, docs/wiring.md.

## What was checked

- Every item, block, recipe (Complicated Bees: 214, Serene Seasons: 2, Dynamic Trees: 4), loot table and worldgen
  piece of the six jars. Dynamic Trees and its addons ship no gear and no out-of-act loot; their loot is logs, sticks,
  seeds and fruit.
- Complicated Bees: all 63 mutations (parents, conditions), all 25 centrifuge recipes, every crafting recipe's inputs
  against the acts, all 18 nest biome modifiers and their features.
- Serene Seasons: the fertility tags against every crop block in the pack (the `#minecraft:crops`,
  `maintains_farmland` and sapling tags of every indexed jar, plus our redwood sapling).
- Wood coverage: every log and plank tag in the pack against the Dynamic Trees species that exist.

## Act ladder

| Act | What opens |
| --- | --- |
| 0 | Dynamic trees everywhere, whole-tree felling (Logging XP from Core), seeds, mega seeds, dynamic mushrooms and cacti; seasons and crop fertility; wild bee nests (princesses and drones), the scoop; the calendar |
| 1 | The Breeder's Loupe reads bees (Exile Genomics, #804; the analyzer is cut); the Ledger's climate readout in place of the meter (#807); season sensor (brass); cocoa and arid trees |
| 2 | Apiary (the Thrummother's Royal Comb, glass), frames, combs pressed on the Create press into beeswax, honey, propolis, royal jelly, silk; queens; wax decor; honey bread and porkchop; microscope and Apid Library (hooks); tree tonics on the cauldron map (burgeoning, gigas, depletion, harvest; #809) |
| 3 | Mellarium, the alveary (bronze; energy cell on first electricity), mutator, temperature and humidity units, bee sorter, ambrosia |
| 4 | Nether trees and bees (infernal line), hot, twisting and deadly frames, twisted upgrade, steel frame housing, temporal simulator |
| 5 | Large frame housing (cobalt) |
| 7 | Withered upgrade (Nether Star); gene lab in the Oritech fork (hook) |
| 8 | Ender and terraforming bee lines, pearl shards to ender pearls, endenic upgrade, chorus seeds |

## What the data pack, configs and Core data change

- **Removed (70 recipes):** the bee centrifuge and its 25 recipes, the gyrofuge multiblock (16), the honey and furnace
  generators and the honey fuels (10), apiarist armor (4), the beeswax candle, the Patchouli book recipe, and the 12
  metal and mineral bee mutations. The first-join guide book loot table is emptied.
- **New (24):** `complicated_bees:pressing/*`, one `create:pressing` recipe per comb and for propolis, with the old
  centrifuge chances. Ore combs press to wax and honey only.
- **Rewritten (19):** apiary (Royal Comb, glass panes), analyzer (brass), microscope and Apid Library (silver), autolyzer and
  bee sorter (bronze, brass), every mellarium part (bronze at Act 3, copper wire on the energy cell, steel for the second
  frame housing and the temporal simulator, cobalt for the third, amethyst bronze in the mutator), the calendar (paper
  and ink, was a clock) and the season sensor (brass, was Nether quartz). All on `#c:` tags.
- **Worldgen:** the nine Complicated Bees nest features that were whole non-dynamic trees (birch, jungle and Terralith
  trees with a nest) now place a ground nest of the same species, so no static tree generates.
- **Tags:** Serene Seasons' spring, summer, autumn, winter and year-round crop tags (block and item) now hold every crop
  in the pack: Farmer's Delight (cabbage, tomato, onion, rice and the wild crops, mushroom colonies), Supplementaries
  (flax, rope and stick tomatoes), Create Cafe (cassava, coffee), Create Stats (strawberry, blueberry), Broken Bad
  (ephedra), Mad Lab (ergot wheat), Garnished (bok choy, the nut saplings), Oritech (wither crop), Quark's blossom and
  ancient saplings and our redwood sapling. All entries are `required: false`. Hot biomes (`#c:is_hot/overworld`, so
  Terralith's too) get the tropical wet and dry cycle.
- **Config:** `pack/config/dynamictrees-common.toml`: `replaceVanillaSaplings = true` (one tree system). Nothing else
  needed changing: seasonal growth, seed and fruit factors are on by default, Complicated Bees' item switches all stay
  on, and Serene Seasons' defaults (slow growth out of season, Overworld only) and the pack's 14-day sub-seasons, which are the calendar's months (docs/calendar.md), fit the design.
- **Core data:** `foods/complicated_bees.json` (honey bread, honey porkchop, ambrosia), `skill_xp/complicated_bees.json`
  (Farming for wild nests), `machine_xp/complicated_bees.json` (apiary, sorter, mellarium parts).

## Cuts (each with its replacement; full list in the ledger and cuts.md)

| Cut | Replaced by |
| --- | --- |
| Bee centrifuge and its recipes | Create mechanical press (comb pressing), Oritech centrifuge at Act 7 |
| Gyrofuge multiblock | Create press, then the Oritech centrifuge |
| Honey generator, furnace generator | Crafts and Additions (rotation to FE, Act 3) |
| Apiarist's armor | Tinkers armor (gear: a bee-proof modifier) |
| Ore bees (12 species) and their mutations | Mining; Resonant bees in the fork from Act 7 |
| Experience droplet | Exile Core skill XP and Resonance |
| Beeswax candle recipe | `minecraft:candle` |
| Apiarist's guide, Dynamic Trees manual, first-join book | The Ledger |
| Gyrofuge panel | (with the gyrofuge) |
| Meter | The Ledger's climate readout (Home spread, #807) |
| Dendro agents and their brewing-stand recipes | Tree tonics on the cauldron map (#809) |
| Analyzer and autolyzer | The Breeder's Loupe (Exile Genomics, #804) |

Hidden, not cut: tree branches, roots and technical blocks (never items in play), the Woodland Staff (creative only),
Serene Seasons' tab icon, and the honeyed wood decor set (no log or tree to complete it, and the jar has no recipes for
it; honeyed planks stay as an intermediate).

## Wood coverage: every wood needs a Dynamic Trees species

Covered: all vanilla woods and fungi (Dynamic Trees), Quark's azalea, blossom, ancient and glow shroom (DT Quark),
Terralith's trees (DT Terralith), huge mushrooms and cacti (DT Plus). Every Compat adds no woods of its own; it completes
sets for the woods below. Every other wood is an Exile Core species from
`tools/progression/generators/nature/dt_woods/` (#812): the modded overworld woods, the orchards, Tinkers' slime trees,
the Twilight Forest, the Aether, the Undergarden, the Otherside and Trail&Tales' crystal crabapple. The 1 Dec 2026
audit of `#minecraft:logs` records every wood without a species and why in DESIGN-CALLS § "Every #minecraft:logs wood
(#812 audit)". Young and mature redwoods are species since #1374 (great and elder stay ours, #71) and Garnished's
sepia fungus since #1375. What stays static, with reasons: `EXCEPTIONS` in `tools/pack-audit/static_trees.py`.

## Hooks needed (each can become an issue)

1. **Breeder's Loupe replaces the analyzer and autolyzer**
   What: an Act 1 loupe that shows an organism's showing genes on its tooltip (carried alleles at Farming 30, true-bred
   at 60), with no honey cost. Why: design "you can see the genes". Where: the Complicated Bees fork and Exile Core
   (#54). Done when the analyzer, autolyzer and `#complicated_bees:analyzer_fuel` are cut and the loupe is the only way
   to read genes.
   **Done 2026-11-30:** Exile Genomics' `BeeGenes` reads Complicated Bees' genome by name. With the loupe in your
   inventory a bee's tooltip shows its genes in place of the mod's "not analyzed" line; the loupe used with a bee in the
   other hand gives the full reading (carried genes at Farming 30, true-bred at 60). The analyzer and autolyzer are cut
   (recipes gone, hidden, no outputs) and `#complicated_bees:analyzer_fuel` is emptied. Test: `BeeLoupeGameTest`.
2. **Ledger Breeding page replaces the microscope and Apid Library**
   What: per-gene odds before breeding, mutations learned once both parents are seen, silhouettes, the pity floor.
   Why: design "you see the odds", "mutations are learned". Where: Exile Core Ledger (#54, #38). Done when both blocks
   are cut.
3. **Royal Comb gates the apiary**
   What: the apiary recipe takes the Royal Comb from the Thrummother (Exile Frontier, Waxen Hollow). Why: design Act 2
   row. Where: `data/complicated_bees/recipe/apiary*.json` (generator `tools/progression/generators/nature/`). Done when
   the recipe uses the comb and the silver stand-in is gone. **Done 2026-12-09 (#806):** `apiary.json` and its `_r9`
   twin take `exile_frontier:royal_comb` where the silver was (`PGP / CRC / PPP`: two combs flank it). She drops it by
   kill (`exile_frontier:entities/thrummother`: one per player present on the first kill, then one a kill), so each
   apiary costs a Royal Comb. The skep's Breeding page and first royal jelly stay with #54.
4. **Meter folds into the Ledger's climate readout**
   What: the Ledger shows temperature and humidity where you stand. Why: one climate source. Where: Exile Core climate
   (#21). Done when `complicated_bees:meter` is cut. **Done 2026-11-30:** the Home spread reads the climate where you
   stand when the book opens (°C and humidity; the tooltip says indoors or out, and the bee bands Complicated Bees reads
   there), from `RoomClimates`; the meter is cut.
5. **Rooty soil reads Core's soil**
   What: dynamic tree growth and seeding drain and need the same N-P-K as farmland; `diseaseChance` then stands for
   depleted soil. Why: one soil system. Where: Exile Core soil (#21) and `dynamictrees-server.toml`. Done when a tree on
   spent soil grows slower.
   **Done 2026-12-09:** `RootySoilNutrientsMixin` caps rooty soil's fertility by its N-P-K, draws a tree's demand for
   each fertility spent, and below comfort lets its growth roll through only at the soil's odds (#2501, #2633); test
   `SoilGameTest.wornRootySoilSlowsItsTree`. Seedlings land on rooty soil, so seeding reads the same store.
   `diseaseChance` stays 0: DT's disease strikes every fully grown tree, not only worn soil (DESIGN-CALLS, "Rooty
   soil: spent soil, not disease").
6. **Dendro potions become cauldron brews**
   What: the tree verbs (grow, shrink, mega, change species, stop growth, strip) as tree tonics on the cauldron map.
   Why: one brewing method. Where: Exile Core alchemy. Done when the brewing-stand dendro recipes are gone.
   **Done 2026-11-30:** four tonics on the tincture map (Act 2): burgeoning, gigas, depletion and harvest, one per
   agent Dynamic Trees 1.7.2 has (shrink, change species, stop growth and strip were agents of older versions; stop
   growth is depletion here). Splashed on a trunk a tonic runs down to the roots; drunk, it reaches the trees rooted
   near you. Core hands each tree the matching agent (`compat/TreeTonics`), so Dynamic Trees' own rules apply, and
   skips its code-registered brewing-stand recipes (`DendroBrewingMixin`); the agent item is cut.
7. **One genome and the gene lab**
   What: bee genetics in exile-rules; Farming XP for first breeds and true-bred lines (the explorer effect's XP goes to
   Farming); each apiary upgrade checked to be a verb; tribute and resurrection effects checked to make no gear or ore;
   the Oritech gene lab at Act 7. Where: #54, Complicated Bees fork, Oritech fork. Done when two species cross with
   Ledger odds the tests verify.
   **Audit 2026-12-20 (#810):** The pack pins upstream Complicated Bees 3.6.2, not a checked-in fork.
   `BeeGenes` reads its own chromosomes; the shared `Breeding` and `Mutation` rules currently drive crops, not
   apiary crosses. The Ledger's existing breeding page is crop-oriented. The pinned jar's `UpgradeItem` exposes
   speed, efficiency, output and processing modifiers; its guide explicitly describes basic and royal as speed and
   efficiency boosts. These are machine upgrades, not proven apiary verbs; all eight need a use-by-use audit and
   a pack decision or implementation. Its `TributeEffect` selects a nearby animal and rolls that animal's loot table,
   so modded loot can include prohibited items; it is not safe to assume its output is limited. `ResurrectionEffect`
   consumes listed drops and spawns mobs, which can in turn have arbitrary loot; direct and indirect outputs need
   checking. `ExplorerEffect` calls vanilla `giveExperiencePoints`, not Farming XP.

   **Implementation sequence:** (1) integrate the shipped bee breeding path with the shared genome, including
   existing bee data and explicit species-mutation conditions and persisted failure counts; (2) expose the same
   mutation and current bad-luck odds in the Ledger and verify a real two-species cross against them; (3) award
   Farming XP once per discovered species and true-bred line, and route explorer rewards to Farming; (4) implement
   and test the upgrade verbs and an output policy for tribute and resurrection; (5) build the Act 7 Oritech
   sample-and-imprint machine with recipes and tests. Keep #810 open until the integration and runtime checks pass.
8. **Vanilla bees join the one genome**
   What: vanilla bees become Complicated Bees' common wild species; the crafted beehive is the Act 1 skep until the fork
   adds one. Why: design "vanilla bees become the common wild species". Where: the fork (#54). Done when a vanilla
   bee yields a princess and drone with genes.
   **Done 2026-11-30 (in Core, not the fork):** the scoop used on an adult vanilla bee takes it whole as a princess and
   a drone of `complicated_bees:common` with that species' genes (`compat/bees/WildBees`); the scoop is in
   `#exile_core:critter_catchers`, so the catch is a study of the bee's page. The species is fixed (common) rather
   than read from the biome: the nests already give the biome species.
9. **Dynamic Trees species for the woods that have none**
   What: species for redwood (design call 1), Garnished's nut trees and sepia, Tinkers' slime trees and Twilight
   Forest's woods, or a recorded exception each. Why: logical completion (every wood gets a species). Where: a small
   Dynamic Trees addon in our mods (species, families and their branch blocks are registered at start-up from mod
   resources, not from a data pack). Done when every `#minecraft:logs` wood has a species or an exception.

## Requests to other families

- **materials:** a `#c:wax` tag (`complicated_bees:beeswax`; `minecraft:honeycomb` if vanilla keeps waxing with it), and
  `#c:gems/shardglass`, `#c:gems/starglass`, `#c:gems/resonium` so the apiary (Shardglass window) and the mutator
  (Resonium) can move onto act materials. Until then they use silver and amethyst bronze.
- **vanilla:** switch `minecraft:candle` to `#c:wax`; remove `minecraft:gyrofuge_panel` (a Complicated Bees recipe in
  the minecraft namespace); make Dynamic Trees seeds compostable (`neoforge:data_maps/item/compostables`, 0.3 like
  saplings: they already burn through `#minecraft:saplings`); decide whether the vanilla beehive is the Act 1 skep.
- **food:** a food-table row for Dynamic Trees Plus' saguaro fruit drop; confirm honey bread and honey porkchop
  against Farmer's Delight's honey dishes (merge if one is a duplicate); a DT species request for Garnished's nut trees.
- **gear:** a bee-proof Tinkers armor modifier to carry the apiarist suit; decide whether the scoop becomes a Tinkers
  tool or stays a utility like shears; confirm the Bee Staff's function (cut it if it is a weapon). FTB Ultimine must
  not vein-mine dynamic branches (Dynamic Trees is the one felling).
- **late-tech:** the Oritech centrifuge runs the same comb recipes as `complicated_bees:pressing/*` at Act 7.
- **Exile Core (congruency):** an exception in `congruency/pack.json` for `dynamictrees:*_branch` and the addons'
  branches in the logs family (in `#minecraft:logs` for felling XP, but never items, so no planks or charcoal).
- **bosses/world generation:** Dynamic Trees overrides the vanilla village tree pools; the Commons village pools should
  plant dynamic trees too. Run an Exile Lens tour over forests and jungles to check the new ground-nest density.
- **twilight, gear (Tinkers), food (Garnished):** Dynamic Trees species for their woods, or a recorded exception.

## Wave 2

- **R9 applied.** The apiary's window is `#c:gems/shardglass` and the mutator's catalyst seat `#c:dusts/resonium`.
  Neither tag has an item yet, so each recipe is two files with exactly one active: `apiary.json` and
  `mellarium_mutator.json` (the stand-ins, glass panes and amethyst bronze) load only while the tag is empty;
  `apiary_r9.json` and `mellarium_mutator_r9.json` load once materials' tag has an item. Nothing goes uncraftable.
- **Requests done:** `#c:foods/banana`, `blackberry`, `raspberry`, `blueberry` and `strawberry` (Oritech banana,
  Twilight berries, Create Stats fruit) so Create Cafe's teas for those fruits turn on. These are `c:` food tags outside
  my namespaces; written because food asked nature and no family owns `c:foods/*` (materials owns material tags). Only
  singular names: Cafe's plural-tag recipes duplicate the singular ones.
- **Vanilla bees (asked by vanilla):** they stay, as the Act 0-1 wild honey source (honeycomb, honey bottles) and the
  crafted beehive as the Act 1 skep; hook 8 folds them into the one genome. The vanilla family keeps their rows.
- **Dead emerald comb and emeradic mutation (asked by vanilla):** the mutation is removed; emerald combs can't be made
  and would press to wax and honey only. Nothing left to do.
- **Gear's answers taken:** the scoop stays a utility; branches are in `#minecraft:logs` and excluded from Ultimine;
  gear adds the bee-proof modifier.
- **Declined: Dynamic Trees species for Garnished's nut trees** as data. Species, families and branch blocks register
  at start-up from mod resources, so it needs an addon mod: hook 9.
- **Quark's note** (dtquark places blossom and ancient trees and glow shrooms; the Glimmering Weald stays on): matches
  the ledger.
- `check_holes.py --family nature`: 0. The first-pass `minecraft:gyrofuge_panel` leak is closed (vanilla removed it).
- Generators saved in `tools/progression/generators/nature/` (`nature_ledger.py`, `nature_datapack.py`).

## Wave 3: consolidation

Every line of `consolidate/nature.md` judged, plus a pass beyond it. Counts: 3 merges, 2 cuts (folds), 0 new cuts of
whole systems.

| Line | Verdict |
| --- | --- |
| Lookalike: `complicated_bees:bee_nest` / `minecraft:bee_nest` | Kept: different job for now. The vanilla nest is the Act 0 wild honey source (honeycomb, honey bottles, vanilla bees); the Complicated Bees nest yields princesses and drones with genes. They become one when vanilla bees join the genome (hook 8) |
| Chain: analyzer -> autolyzer | **Cut** (#804): the Breeder's Loupe reads genes with no machine and no honey, so there is no analysis left to automate |
| Chain: pearl shard -> ender pearl | **Folded.** Pressing a mysterious comb gives `minecraft:ender_pearl` at a quarter of the old shard chance; `pearl_shard` and `shard_to_pearl` cut |
| Chain: woven mesh -> silky upgrade | **Folded.** With apiarist armor cut, the mesh's only use was the silky upgrade, which now takes silk wisps; `woven_mesh` cut |
| Chain: calendar -> season sensor | Kept: the calendar is an item in its own right (hung in an item frame, the in-world season surface) |

Beyond the script:
- **Frames merged.** The waxed and honeyed frames are production tiers of the frame (rule 2: numbers, no verb), so both
  merge into `complicated_bees:frame`; the climate and effect frames (icy, dry, wet, hot, twisting, restrictive,
  soothing, deadly) stay, each a verb. Their effects are inferred from Complicated Bees' Forestry model: the jar has no
  frame data in the index, so the fork should confirm (hook 7).
- **One frame stick.** The honeyed stick merges into the waxed stick (the soothing frame now uses waxed sticks).
- Kept, checked: honey droplet (the pressing product; bottles and Create honey are filled from it, not a second
  route), honeyed planks (intermediate for two recipes), the wax decor set (decor), the meter (already hooked to the
  Ledger as a second meter), the Dynamic Trees dirt bucket and mega seeds (verbs), the analyzer and microscope (hooked).
- Machine upgrades: all eight expose numeric machine modifiers in the pinned jar; their actual consumers and any
  intended distinct verbs still need checking and implementation (hook 7).

Requests: none new. Old worlds: none exist yet, so no conversion recipes for the merged frames.

## Design calls

1. **Redwood and Dynamic Trees.** Our redwoods grow 1x1 to 7x7 trunks from GregTech-style squares, and elders are
   hollow with rooms and loot. Dynamic Trees tops out at 3x3 trunks. Options: (a) young and mature redwoods become a
   Dynamic Trees species (1x1 and 3x3), great and elder stay ours as landmark trees, with Core's per-tree felling for
   them only; (b) all redwoods stay ours, felled by Exile Wilderness' own code (a second felling system); (c) all
   redwoods become Dynamic Trees (elders lose their size and rooms). Recommend (a). Default applied: nothing changed;
   redwood stays as Exile Wilderness has it, listed as a gap.
2. **Ore bees.** Cut outright now (default applied), or keep the species in the data and gate them at Act 7 as the
   design's "few Resonant bees" allow. Recommend cutting now and adding one Resonant line in the fork.
3. **The apiary's act gate.** Settled 2026-12-09 (#806): the Thrummother's Royal Comb replaced the silver stand-in;
   each apiary takes one (DESIGN-CALLS § Royal Comb: each apiary takes one).
- Integration (boot test): the six three-output comb recipes (stringy, royal, silky, mysterious, simmering, rotten) became create:milling, because Create pressing allows only two outputs. Carry this into the nature generator before re-running it.

## Mystical Agriculture (#332, 2026-11-29)

Ian: "in, late. Resource crops from Act 7, when infinite production starts, as the top tier of agriculture and botany",
and "Mystical Agriculture in general will need some aesthetic updates". Generated by
`tools/progression/generators/nature/mystical_agriculture.py` from the jar (rows, data pack, Farming XP, names); run
it again after a version bump. Config: `pack/config/mysticalagriculture-common.toml`.

**The way in (Act 7).** No MA ore or stone generates and mobs drop no grist. Star grit (MA's prosperity shard) is crushed
from a Nether Star (the Wither, Act 7) with eight certus quartz, sixteen at a time. Star grit makes the first seeds
(coarse grist seeds: star grit and bone meal around wheat seeds), seed blanks and the eight infusion pedestals; the
Infusion Altar takes a Nether Star, steel and obsidian. Machine frame and watering can take star grit too, so nothing
from MA can be made before Act 7.

**Grades of grist (MA's essence tiers) on the ledger.** Each grade is four of the grade below and one of its act's
materials, and brings a verb (rule 2):

| Grade (MA name) | Act | Farming | Upgrade from below | Verb | Crop tier (seeds) |
| --- | --- | --- | --- | --- | --- |
| Coarse grist (inferium) | 7 | 46 | grows from coarse grist seeds | infuse: the altar presses resource seeds | 1: stone, dirt, wood, ice, elements |
| Sifted grist (prudentium) | 7 | 50 | certus quartz | fertilise: star fertilizer ripens a crop | 2: nature, dye, coal, amethyst, silicon... |
| Fine grist (tertium) | 7 | 54 | fluix crystal | quicken: the growth accelerator | 3: iron, copper, redstone, tin, silver, lead... |
| Bolted grist (imperium) | 8 | 55 | platinum ingot | harvest: the harvester reaps and replants | 4: gold, lapis, steel, nickel, uranium... |
| Pure grist (supremium) | 8 | 60 | dragon's breath | the rarest seeds | 5: diamond, emerald, netherite, platinum... |

**Earlier acts' economy is safe.** A resource seed's infusion consumes four of its own material, so no crop ever yields
a material before that material's act, and every crop is Act 7 or later. Coins have no crop (coins can't be made).

**Cut** (hidden, recipes off): essence gear and its augments and tinkering table (rule 6); essence ingots, nuggets,
gemstones and their blocks, and the upgrades (stat tiers; they only fed gear and machines); everything soul (soulium,
soulstone, soul glass and jars, daggers, extractor, spawner: no mob farm in a box); mob crops and the experience crop
(rule 8); the awakening altar line (it only fed gear); infusion crystals (the act materials replace them); the
essence furnaces and reprocessors (a second way); four of the five growth accelerators (range tiers); the enchanter
(enchanting module off); ores. Mob crops' grist is replaced by hunting drops.

**Farming.** `exile/skill_xp/mysticalagriculture.json` pays Farming XP for a ripe resource crop (3, 4, 5, 7, 9 by
tier). They are `CropBlock`s, so RightClickHarvest reaps them. The ledger records the Farming level of each grade; Core
does not yet enforce skill levels on MA's recipes (no station owns them).

**Names and look.** Exile Core carries the art, names and item text (`assets/mysticalagriculture/`; it loads after
MA). Renamed in plain words (style guide): essence is grist, prosperity shard is star grit, the wand is the altar
striker, agglomeratios are compounds. Old names show on the tooltip's second line (`ItemTextClient`). The textures are
redrawn by `tools/textures/mystical_agriculture.py` (contact sheets in `docs/media/mystical-agriculture/`).

**Design calls.**
1. Bolted and pure grist stay at Act 8 (platinum, dragon's breath). The Act 9 grade is Mystical Agradditions'
   insanium grist (four pure grist around a Prometheum ingot, Farming 65), which came in after this call was first
   written, so the ladder already reaches Act 9 with one material per step. Moving bolted grist onto Prometheum too
   would give one material two grades. There is no Act 10 grade: the Reach metals are what the Reaches are for, and a
   resource crop for them would be an infinite source of the last act's materials (#360, DESIGN-CALLS nature 5).
2. Grist farmland keeps MA's code tint (it reuses vanilla farmland and dirt with a tint per grade); a texture override
   can't change the tint.
3. Air, earth, water and fire grist, their compounds and MA's templates are grey textures that MA tints in code with
   its own saturated colours; calming them needs an item and block colour override in Exile Core (checked in #361).

## Weave pass (2026-11-29): Bok's Butterflies, Mystical Agriculture 8.0.29, Weather2, CoroUtil, Enhanced Celestials

Checked against today's jars (the earlier rows were written against older indexes). Every id of these five mods now has
a row: butterflies 946, mysticalagriculture 804, weather2 15, coroutil 3, enhancedcelestials 5 (build.py coverage 0
missing for the family). check_holes reports nothing for nature's recipes.

**Bok's Banging Butterflies (#314).** One catch-all row `butterflies:*` first (the per-species item names Bok's keeps
as lang keys), then the real items by glob, so every species variant shares one row and one behaviour: nets holding a
species (plain Act 0, fireproof Act 4), caterpillars, eggs, bottled critters (decor 2), scrolls (pinned specimens, Act 1:
paper and an iron nugget), the 13 flower buds of pollination, spawn eggs and code templates hidden. The fireproof net's
id was wrong (`fireproof_butterfly_net`, fixed). The microscope needs a spyglass, so it is Act 2 (ledger and furniture
tier). The feeder scores decor 1 (Act 1, iron). The butterfly golem, which Bok's swaps in for an iron golem, drops silk
instead of 3-5 iron (no golem iron before Act 7), and the peacemaker lair, which generates under every Overworld
biome, loses its iron ingots and arrows too. Neither the infested apple nor the peacemaker honey is food (no food
component), so no food rows. Peacemakers and the golem already have Systema names.

**Mystical Agriculture 8.0.29.** The generator (`tools/progression/generators/nature/mystical_agriculture.py`) was
extended and re-run; its other outputs did not change (lang identical):
- 44 crops are hidden with their seeds, grist and crop block, and their infusion, seed and grist recipes are off: 31
  whose material the pack lacks (Thermal, Mekanism, Powah, Astral Sorcery, Draconic, Extreme Reactors, Refined
  Storage, PneumaticCraft, Integrated Dynamics, Redstone Arsenal, Immersive Engineering, and empty `c:` gem and rubber
  tags) and 13 whose material the pack cut or merged (Ender IO's alloys and grains, TFMG constantan, iridium, emerald by
  rule 8, pig iron merged into cast iron).
- A crop is never reachable before its material: aluminum seeds, grist and crop are Act 9 (Farming 65); every other
  kept crop's material is at or before its grade's act (checked).
- Every crop block (`*_crop`) now has a row with its seeds' act; augments, the gear model ids (bow and crossbow pulling,
  rod cast), awakened supremium, experience capsules, the static accelerator models, essence model templates and the
  name templates are covered. Farming XP no longer lists hidden crops.

**Weather2 and CoroUtil.** The placeable sand layer item follows the cut sand layer; pocket sand (a thrown blinding
item, no recipe), the manual siren and two legacy sensor and siren ids are hidden. CoroUtil's repairing block, gel and
blank block are code or creative only: hidden.

**Enhanced Celestials.** Mechanic rows for the event engine, the blood, harvest, blue and super moons, and Exile Core's
three quiet nights (Moth Night, Glow Tide, Aurora; #458). Its 16 `append_loot_tables` (lucky bonus loot: diamonds,
emeralds, ancient debris, totems, iron and diamond gear) are emptied in the data pack. The blue moons keep their Luck
but their x2 and x4 vanilla XP and cheaper anvil and enchanting table go back to x1. Blood and harvest moons ship as
they are (ROSTER). Meteor and space moss ids are lang keys left from older versions; nothing is registered.

**Hooks needed (each can become an issue).**
1. Net catches as bestiary studies. What: a butterfly or moth caught with Bok's net counts as a study and pays
   Exploration XP, like a jar or bucket catch (#414). Why: catching is the bug-collecting verb. Where: Core
   `bestiary/CritterCatch` watches right-click interacts with `#exile_core:critter_catchers`, but Bok's
   `ButterflyNetItem` catches on a left click (`onLeftClickEntity`), so add an `AttackEntityEvent` watch and the two
   nets to the tag. Done when: a game test catches a butterfly with the net and its page gains a study.
   2026-12-02 (Ian: "The butterfly net should work with all critters"): Exile Core's `critters/CritterNet` makes the
   empty nets (`#exile_core:critter_nets`) catch every creature whose bestiary page is a critter, into
   `exile_core:netted_critter` (Bok's full net art); Bok's butterflies still go into Bok's own nets. Using it frees
   the critter, or puts it in the jar, cage or water bucket in the other hand. A plain net burns on a fiery critter.
   GameTests: `CritterNetGameTest` (three, not yet run).
2. Hanging specimens score. What: butterfly scrolls (entity `ButterflyScroll`, hung like a painting) count as decor
   2 in the room scan. Why: pinned specimens are the collection's display piece and the scan reads blocks only.
   Where: Core `world/RoomSummaries` (or the furniture table, keyed by entity type). Done when: a room with a hung
   scroll scores above the same room without it.

**Requests to other families.**
- Exile Core: `data/exile_core/tags/item/critter_catchers.json` gains `butterflies:butterfly_net` and
  `butterflies:fireproof_butterfly_net` (optional entries), with hook 1.
- Materials: a shared silk tag (`c:silk`, new) with `butterflies:silk` and `crittersandcompanions:silk`, so moth and
  spider silk do the same jobs (string, silk lead, grappling hook, Tinkers bowstrings).
- Materials: `c:rubbers` is empty; if rubber gets that tag, the hidden MA rubber crop can open (Act 7). Done
  2026-11-30: the rubber crop is open. The tag MA reads is `c:rubber` (singular, `ModCrops`); the file
  (`datapacks/exile-progression/data/c/tags/item/rubber.json`, holding `#c:ingots/rubber`, TFMG's rubber sheet from
  latex) landed 2026-12-09 (#621).

**Design calls.**
1. Pig iron crop: hidden (default), since pig iron is merged into cast iron and the iron crop covers iron. Cast iron
   now has its own crop (Exile Core's, below), so the pig iron crop stays hidden.
2. Two silks: share a tag (default request) or merge one into the other with Almost Unified.
3. The blue moon: kept with its Luck, its XP and enchanting discounts removed (default); or remove the blue moons.

**In-game checks.** The butterfly golem swap respects Core's NoVillagerGolems and drops silk; Enhanced Celestials loads
the 16 empty append tables and the two blue moon files without errors; CoroUtil's repairing block never appears after
an F2+ funnel; no hidden MA crop shows in EMI, and aluminum seeds need aluminum.

## The pack's own crops (2026-11-30)

Ian: "make sure Mystic Ag is thoroughly supported throughout all the new content we're adding." MA grows vanilla and
the common `c:` metals; the pack's own materials had no crop. Now every material of the role table
(`material-roles.md`) that is mined, grown, smelted or alloyed and has an item in the pack has one, so the Act 7
promise (resource crops are the first infinite source) covers the whole pack.

**How.** One table, `CROPS` in `tools/progression/generators/nature/mystical_crops.py`, run by the MA generator. It
writes Exile Core's `data/exile_core/exile/mystical_crops.json`, which `compat/mysticalagriculture/ExileCropsPlugin`
(an MA plugin, found by MA's annotation scan, so never loaded without MA) registers when MA asks for crops. The items
are MA's (`mysticalagriculture:<name>_seeds`, `_essence`, `_crop`); names are `crop.exile_core.<name>`. MA builds each
seed's infusion itself (four of the material and four of its grade's grist around a seed blank; the plugin turns off
the dynamic seed crafting and reprocessor recipes, both cut). The generator also writes each grist recipe
(`data/mysticalagriculture/recipe/essence/exile_core/`, the material's tag where it has one, so Almost Unified's
canonical item comes out), MA's `crops`, `seeds` and `essences` tags, names and item text, Farming XP and ledger rows. A
crop whose mod isn't loaded is not registered at all.

**Grades.** A material sits on the grade of MA's crops most like it, and never opens before its own act. Richer grades
give less per recipe (eight grist: 6, 4, 2, 1 from fine to insanium; three sifted grist give 8).

| Grade | Act | Crops |
| --- | --- | --- |
| Sifted (2) | 7 | andesite alloy, salt, mercury, white arsenic |
| Fine (3) | 7 | cast iron, bellbronze, scarlet and azure neodymium, cloggrum |
| Bolted (4) | 8 | froststeel, utherium, regalium, rogdorium, scorchsteel, forgotten metal, cinderite, zanite, ambrosium, golden amber, icestone, jade, cursed metal, nethersteel, lithium |
| Pure (5) | 8 | cinderslime, gravitite, echo shard, adamant, energite, chromatic compound, refined radiance, starsteel, shadow steel, duratium, enderite |
| Insanium (6, Agradditions) | 9 | titanium, tungsten, prometheum |

Insanium is Mystical Agradditions' grade, registered by its own plugin in whatever order the mod scan gives: those three
crops are made on grade 5 and moved to the grade of value 6 once every plugin has run (off without Agradditions).
Agradditions' kept insanium crops (Nether Star, dragon egg, Gaia spirit) now pay Farming XP too (11, like ours).

**Rubber.** `c:rubber` (the tag MA's rubber crop reads) holds `#c:ingots/rubber`, so MA's own rubber crop opens (sifted, Act 7); its grist
and infusion recipes left the recipe rules.

**Seasons.** `#mysticalagriculture:crops` and `#mysticalagriculture:seeds` are year-round in Serene Seasons: resource
crops are magic, and an infinite source that stops for winter isn't one.

**Not given a crop** (each with its reason): mob and boss drops (carminite, ender slime; hunting supplies them, as for
MA's cut mob crops); the war engines' loot-only metals (engine bronze, gunmetal, drill carbide, C8); coins; processed
forms whose base has a crop (coke, plates, wires; verdigris dust, crushed from oxidized copper, which the copper crop
feeds); materials with no item yet (resonium's salts, the Reach metals): these get a row in `CROPS`
when their item lands (resonium #948, the Reach metals #2286). Verdigris alloy got its crop when its ingot landed (#934, #3141). Starsteel, enderite, mercury
(`chemlib:mercury`, from the retort) and white arsenic (`chemlib:arsenic_dust`) got their items and their crops (#1010).

**Design calls.** (1) Which materials get crops: every made or mined one with an item (default), or only those of a
listed act. (2) Insanium for Act 9 metals (default) rather than pure grist with a later act. (3) Year-round resource
crops (default), or seasonal ones by material.

**In-game checks (#1011).** The log's `Exile Core: 35 resource crops for Mystical Agriculture`; seeds, grist and crops in EMI with
their tint; each seed's infusion on the altar; titanium seeds need insanium grist with Agradditions loaded; a ripe cast
iron crop pays Farming XP; rubber seeds infuse from TFMG rubber sheets.

## Autumnity (2026-11-29)

Ian added Autumnity (Team Abnormals, 6.0.1, with its library Blueprint) and asked for it woven through all the
content. Ledger: 53 Autumnity rows and one Blueprint row in `ledger/nature.csv`; every one of its 111 ids is covered.
Matrix: `autumnity:biomes`, `maple`, `food`, `pumpkins`; Blueprint is under `excluded` (a library).

**What was checked.** Every item, block, recipe (110), loot table, tag, biome modifier, biome and structure in the
jar; how Blueprint places the biomes; which recipes are conditional on mods the pack lacks (Woodworks, Boatload, Berry
Good, Caverns and Chasms, Endergetic, Incubation); every other jar's tags and recipes that name Autumnity
(Supplementaries' `pancake_syrup`, Create's cutting and milling compat, Create: Integrated Farming's turkey roost).

**Where it sits: the Settling ring, Act 1.** Blueprint wraps the overworld's biome source at server start with
"slices": one slice in six (`autumnity:autumn`, weight 20 against the original's 100) swaps a cold, low-weirdness
niche of the climate map for maple forest or pumpkin fields and keeps every other column from the map underneath
(Terralith's). It runs before Exile Wilderness puts the ring layer on at level load, so the rings see Autumnity's
biomes like any other. Unlisted, they would only be allowed from the Hardlands out; listed in the Settling ring (cool,
beside taiga and dark forest) with two maple forest anchors, the maple is a short trip from the Wake. That change is in `rings/overworld.json`, which the coordinator applies. Terralith is untouched: Autumnity only
takes columns inside its own slices.

**Trees.** Dynamic Trees' cancellers only remove `minecraft` tree features in `minecraft` biomes, so Autumnity's own
maples stay static trees in its biomes. Its three biome modifiers that put static maples into vanilla forests, flower
forests, windswept forests, dark forests and taiga (Act 0, Dynamic Trees' ground) are off. The maple needs a Dynamic
Trees species (hook 10). Logging XP and fuel come through `#minecraft:logs` and `#minecraft:planks`.

**Wood completion (rule 3).** Every Compat finds the `autumnity:maple` wood type like any other: Chipped, Macaw's,
Handcrafted, Farmer's Delight cabinets, Quark posts, hedges, ladders and bookshelves, Create windows, Storage Drawers.
No config change is needed. Autumnity's own chest, trapped chest, ladder, bookshelves, beehive and boards only have
Woodworks recipes, so they are hidden (chests are vanilla's; the vanilla beehive is the one skep). The furnace and
large boats are Boatload's: hidden. Tinkers takes maple planks as plain wood: no material of its own (rule 11).
Immersive Weathering must not generate maple leaf piles: Autumnity's four are the ones (`woodworks:leaf_piles`).

**Food.** `foods/autumnity.json` rates foul berries, foul soup, syrup and pumpkin bread; `kitchen_recipes/autumnity.json`
puts syrup, pumpkin bread and foul soup on the Cook's Table; `skill_xp/autumnity.json` pays Farming for ripe foul
berry bushes. Serene Seasons: maple saplings spring and autumn, foul berries summer and autumn (block and item tags).
Garbage: foul soup is already `#c:foods/soup`. Compost: Autumnity's own data map.

**One job each (rule 1).**

| Autumnity | Owner | What happens |
| --- | --- | --- |
| Turkey (mob, raw and roast, pieces, eggs) | Hybrid Birds (ROSTER: one mod per animal) | Spawn modifier off, so chickens stay; recipes removed; items cut |
| Snail, snail goo, snail shell blocks | Spawn (snail, shell; #657) | Spawn modifier off; recipes removed; items cut; the Extension potion (snail goo) goes with it |
| Snail shell chestplate | Tinkers armor (rule 6) | Cut |
| Pancake | Supplementaries' pancake, which takes Autumnity's syrup as a topping | Recipe removed |
| Sugar from sap | Sugar cane | Recipe removed; sap goes to syrup |
| Maple syrup | Autumnity (no other syrup in the pack: Create Cafe's are coffee flavourings) | Kept |
| Jack o'lanterns | Chipped's faces are cosmetic; Autumnity's soul (blue light, Act 4) and redstone (signal-lit, Act 1) ones are verbs | Kept; cupric and ender ones need mods we lack: hidden |
| Giant pumpkin slices | Autumnity (nothing else builds a 2x2x2 pumpkin) | Kept |
| Maple hut | A second witch's house beside the Hedge House | Kept and adopted as a Settler landmark (coordinator); loot loses snail goo and glowstone (Nether) |

**Hooks (new).**

10. **A Dynamic Trees species for maple.** What: a species and family for `autumnity:maple_log` (four leaf colours,
    sappy logs), placed in Autumnity's biomes. Why: logical completion; one felling system. Where: the small Dynamic
    Trees addon of hook 9 (check first whether a DT-Autumnity addon exists for 1.21.1: a port candidate). Done when
    maple forests grow dynamic maples and the static maple features are off.
    Checked 29 Nov 2026 (#656): no Dynamic Trees addon for Autumnity exists on Modrinth for any version (CurseForge
    not checked), so the species is ours to write. Dynamic Trees 1.7.2 reads a `trees/<namespace>/` tree pack
    from every mod jar, but the branch, sapling and seed blocks of a new family are registered by an addon's
    `NeoForgeRegistryHandler.setup(modid, modBus)` and need their own models: this is the hook 9 addon (#812), and
    maple is its first species. Dynamic Trees: Universal Compat (all rights reserved, beta, says it auto-generates
    species for every modded wood) would cover hooks 9 and 10 at once; not added, a trial is a pack call.
11. ~~**Foul Taste under Exile Core's calories.**~~ Ruled (#658): its "eat when full" half works (a full reserve
    still takes a meal's nutrients and variety); the extra hunger is cosmetic, since Core rewrites vanilla's food level
    from calories every second. No calorie bonus. The autumn crocus is on the Alchemy map as colchicine, a poison
    (`exile/alchemy_ingredients/autumnity.json`).

**Requests to other families.**
- **fauna:** Hybrid Birds' turkey should spawn in `#autumnity:is_autumnal` (the Friendsgiving bird in the autumn
  country), and Naturalist's snail there too if it fits.
- **fishing:** add `autumnity:maple_forest` and `autumnity:pumpkin_fields` to the temperate fishing region; hide
  `create_integrated_farming:autumnity_turkey_roost` (its turkey never spawns).
- **decor / Immersive Weathering:** no Every Compat leaf piles for Autumnity's maple leaves; check on the first boot
  that Every Compat made maple ladders and bookshelves.
- **gear:** a "shell" Tinkers modifier (crouch to take less damage) could carry the snail shell chestplate's idea.

**Design calls.**
4. **Who owns the turkey.** Default applied: Hybrid Birds (the pack's rule). The other way: Autumnity's turkey, whose
   roast is a placed block eaten slice by slice (a Friendsgiving centrepiece), with Create: Integrated Farming's
   turkey roost; Hybrid Birds' turkey would then be cut.
5. **Which ring.** Default applied: Settling (Act 1), by climate. The Wake would put the autumn country at the start,
   but its niche is the cold band, so most anchors there would be forced.
6. **Autumnity's snail.** Default applied: cut (Spawn owns the snail since the Spawn pass, #657). The other way: keep it as a second,
   larger species (*Cepaea nemoralis*, the grove snail) for its sticky goo; its shell blocks would still be cut.

## Pillars pass (2026-12-01, #1403)

- **Dragon scale: merged into Tinkers'** (rule 1). Both mods drop a scale from the Ender Dragon: Tinkers' when an
  explosion hurts it, Mystical Agradditions' eight on its death (`MobDropsHandler`, `dragonScalesAmount`). The second
  fed one recipe, the dragon egg crux (four scales), which now takes `tconstruct:dragon_scale`
  (`ingredient_swaps/pillars_arms.json` in Exile Core). The drop itself is code: it stops with
  `dragonScalesAmount = 0` in `mysticalagradditions-common.toml`, which the pack does not ship yet.
- **Same name, different thing:** the growth accelerators. AE2's speeds the budding quartz beside it; Mystical
  Agriculture's one kept accelerator grows the plant above it. Both read "Growth Accelerator" at Act 7, since Exile
  Core's lang shortened the second's name.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- **One silk.** `butterflies:silk` is the pack's silk and Critters and Companions' spider silk is merged into it
  (fauna's row), so the earlier default, a shared `c:silk` tag, is superseded: no recipe read the tag.
- **Not merges:** the bee nests (Complicated Bees' holds a species), the drones, the microscopes and calendars (Deco
  Craft's are props), the two watering cans (Meadow's wooden can wears out and is refilled at Act 0; Mystical
  Agriculture's is the Act 7 can of bronze and star grit), Dynamic Trees' mangrove seed beside vanilla's propagule (every vanilla
  sapling has a seed; only this pair shares a name), and the island mango's leaves beside the grafted mango's (two
  varieties of one family, on one wood, with one fruit).
- **Left for Ian:** three sunflowers (vanilla's, Blooming Nature's and Spawn's crop); facts in the pass's report.
  Answered by card on 1 Dec ("Vanilla's, Spawn's as a crop"): vanilla's grows in sunflower plains, Blooming Nature's
  merges into it (letsdo.md) and Spawn's is a planted seed crop (fauna.md).
- **Plants behind two other cards (1 Dec, #1403).** The banana plant's rows here are unchanged: it grows where it
  grew, and its ripe clusters give the pack's one banana, Alex's Mobs' (food.md). The Dynamic Trees lemon's fruit
  block (`exile_core:lemon_fruit`) drops the pack's one lemon, Fruits Delight's, and Fruits Delight's lemon bush is cut
  (food.md); the tree still grows from `exile_core:lemon_seed`. `dt_woods/culturaldelights.json` still names
  `culturaldelights:lemon` as the lemon fruit's item: change it before `dt_species.py` is run again, or the run writes
  the old drop back.
