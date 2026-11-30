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
| 1 | Analyzer and meter (hooks, to be the Breeder's Loupe and the Ledger's climate readout); season sensor (brass); cocoa and arid trees |
| 2 | Apiary (silver, glass; Royal Comb later), frames, combs pressed on the Create press into beeswax, honey, propolis, royal jelly, silk; queens; wax decor; honey bread and porkchop; microscope and Apid Library (hooks); dendro potions (hook to cauldron brews) |
| 3 | Mellarium, the alveary (bronze; energy cell on first electricity), mutator, temperature and humidity units, bee sorter, autolyzer (hook), ambrosia |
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
- **Rewritten (19):** apiary (silver, glass panes), analyzer (brass), microscope and Apid Library (silver), autolyzer and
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
  on, and Serene Seasons' defaults (slow growth out of season, Overworld only, 8-day sub-seasons) fit the design.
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

Hidden, not cut: tree branches, roots and technical blocks (never items in play), the Woodland Staff (creative only),
Serene Seasons' tab icon, and the honeyed wood decor set (no log or tree to complete it, and the jar has no recipes for
it; honeyed planks stay as an intermediate).

## Wood coverage: every wood needs a Dynamic Trees species

Covered: all vanilla woods and fungi (Dynamic Trees), Quark's azalea, blossom, ancient and glow shroom (DT Quark),
Terralith's trees (DT Terralith), huge mushrooms and cacti (DT Plus). Every Compat adds no woods of its own; it completes
sets for the woods below. **Gaps (no species exists):**

1. `exile_wilderness:redwood`: see design call 1.
2. Garnished nut trees (`garnished:nut_log`, ten nut saplings and leaves) and sepia (End fungus stems).
3. Tinkers' slime trees (greenheart, skyroot, bloodshroom, enderbark; `#tconstruct:slimy_logs`).
4. Twilight Forest's eight woods and the mushgloom (`#twilightforest:logs`). The magic trees (time, transformation,
   mining, sorting) are the twilight family's call.

## Hooks needed (each can become an issue)

1. **Breeder's Loupe replaces the analyzer and autolyzer**
   What: an Act 1 loupe that shows an organism's showing genes on its tooltip (carried alleles at Farming 30, true-bred
   at 60), with no honey cost. Why: design "you can see the genes". Where: the Complicated Bees fork and Exile Core
   (#54). Done when the analyzer, autolyzer and `#complicated_bees:analyzer_fuel` are cut and the loupe is the only way
   to read genes.
2. **Ledger Breeding page replaces the microscope and Apid Library**
   What: per-gene odds before breeding, mutations learned once both parents are seen, silhouettes, the pity floor.
   Why: design "you see the odds", "mutations are learned". Where: Exile Core Ledger (#54, #38). Done when both blocks
   are cut.
3. **Royal Comb gates the apiary**
   What: the apiary recipe takes the Royal Comb from the Thrummother (Exile Frontier, Waxen Hollow). Why: design Act 2
   row. Where: `data/complicated_bees/recipe/apiary*.json` (generator `tools/progression/generators/nature/`). Done when
   the recipe uses the comb and the silver stand-in is gone.
4. **Meter folds into the Ledger's climate readout**
   What: the Ledger shows temperature and humidity where you stand. Why: one climate source. Where: Exile Core climate
   (#21). Done when `complicated_bees:meter` is cut.
5. **Rooty soil reads Core's soil**
   What: dynamic tree growth and seeding drain and need the same N-P-K as farmland; `diseaseChance` then stands for
   depleted soil. Why: one soil system. Where: Exile Core soil (#21) and `dynamictrees-server.toml`. Done when a tree on
   spent soil grows slower.
6. **Dendro potions become cauldron brews**
   What: the tree verbs (grow, shrink, mega, change species, stop growth, strip) as tree tonics on the cauldron map.
   Why: one brewing method. Where: Exile Core alchemy. Done when the brewing-stand dendro recipes are gone.
7. **One genome and the gene lab**
   What: bee genetics in exile-rules; Farming XP for first breeds and true-bred lines (the explorer effect's XP goes to
   Farming); each apiary upgrade checked to be a verb; tribute and resurrection effects checked to make no gear or ore;
   the Oritech gene lab at Act 7. Where: #54, Complicated Bees fork, Oritech fork. Done when two species cross with
   Ledger odds the tests verify.
8. **Vanilla bees join the one genome**
   What: vanilla bees become Complicated Bees' common wild species; the crafted beehive is the Act 1 skep until the fork
   adds one. Why: design "vanilla bees become the common wild species". Where: the fork (#54). Done when a vanilla
   bee yields a princess and drone with genes.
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
| Chain: analyzer -> autolyzer | Kept: the autolyzer is its own machine (automation of analysis). Both go together when the Breeder's Loupe lands (hook 1) |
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
- Apiary upgrades: waxed and honeyed upgrades may be pure rate tiers too; left for the fork to check (hook 7), since
  the upgrades' effects aren't in the index.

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
3. **The apiary's act gate.** Silver (Act 2, applied) as a stand-in for the Royal Comb. Recommend the Royal Comb once
   Frontier ships the Thrummother.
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
1. Bolted and pure grist sit at Act 8 because Acts 9 and 10 have no materials in the pack yet (rule 9). When space
   metals and the Reach metals exist, move bolted grist to Act 9 and pure grist to Act 10 by changing their catalysts
   in the generator (#360).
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
2. Hanging specimens score. What: butterfly scrolls (entity `ButterflyScroll`, hung like a painting) count as decor
   2 in the room scan. Why: pinned specimens are the collection's display piece and the scan reads blocks only.
   Where: Core `world/RoomSummaries` (or the furniture table, keyed by entity type). Done when: a room with a hung
   scroll scores above the same room without it.

**Requests to other families.**
- Exile Core: `data/exile_core/tags/item/critter_catchers.json` gains `butterflies:butterfly_net` and
  `butterflies:fireproof_butterfly_net` (optional entries), with hook 1.
- Materials: a shared silk tag (`c:silk`, new) with `butterflies:silk` and `crittersandcompanions:silk`, so moth and
  spider silk do the same jobs (string, silk lead, grappling hook, Tinkers bowstrings).
- Materials: `c:rubbers` is empty; if rubber gets that tag, the hidden MA rubber crop can open (Act 7).

**Design calls.**
1. Pig iron crop: hidden (default), since pig iron is merged into cast iron and the iron crop covers iron; the other
   choice is a cast iron crop by rewriting its grist recipe to `#c:ingots/cast_iron`.
2. Two silks: share a tag (default request) or merge one into the other with Almost Unified.
3. The blue moon: kept with its Luck, its XP and enchanting discounts removed (default); or remove the blue moons.

**In-game checks.** The butterfly golem swap respects Core's NoVillagerGolems and drops silk; Enhanced Celestials loads
the 16 empty append tables and the two blue moon files without errors; CoroUtil's repairing block never appears after
an F2+ funnel; no hidden MA crop shows in EMI, and aluminum seeds need aluminum.
