# Making, gathering and husbandry

Part of the [master list](../README.md). CORE, RULES, COREDATA as in [progression.md](progression.md). Surveyed
2026-12-04; nothing booted.

## 0. Findings

1. **Acts disagree between the ledger and the docs or data:** Resonance cell (`automata.csv` 3;
   `docs/automata.md` 2); Cook's Table (ledger 0; diegetics map 1); rod holder (`fishing.csv` 9 at Fishing 70; map 0);
   storehouse controller (ledger 0; map 2+); energy wires (`wiring.csv` made at `exile:workbench`;
   `docs/wiring-conduits.md` engineering bench).
2. `docs/diegetics-map.md` says clay forming and knapping have no GameTest; `ClayFormingGameTest` (3) and
   `KnapStrikeGameTest` exist.
3. Big grids: `design-calls-big-grids.md:10` says 89 items in 22 mods; specs hold 108 recipes in 24 files.
4. Unpaid verbs (#2145): wires, factory ports, market stall and trade post deals, irrigation.
5. 103 issues with code on `main` wait for a boot (#1506); the Act 0 first hour has never been played (#164).

## 1. Act 0 by hand: wake to bound tool

- **Where:** `docs/act0-first-hour.md`, `docs/grove-of-einhar.md`; `mods/exile-tinkers/.../act0/` (`StumpCut`,
  `BarkStrips`, `knapping/`, `carving/`, `world/LooseRockFeature`, `GroundClutterBlock`); hints
  `COREDATA/hints/first_steps.json` (23) and Frontier's `wake.json`; ledger `mechanic:exile_tinkers:act0_first_hour`.
- **Checks:** Tinkers `StumpCutGameTest`, `KnapStrikeGameTest`, `KnapTagsGameTest`, `HammerWearGameTest`,
  `WhittleGameTest`, `CopperCastingGameTest`, `BindingTraitGameTest`, `OneHandleGameTest`; Core `BowDrillGameTest`,
  `StarterKitGameTest`; rules `KnapGridTest`, `CarveGridTest`.
- **Test criteria:** barrels by the Wake Hall's south door give 2-4 flint; grass drops fibre 1 in 3 by hand, 3 in 4
  with a knife; a bare blade cuts the stump; a stump forms from a log top and drops itself with its cells; the first
  dagger needs no binding; a hand axe takes two cordage; tanning on the rack takes about 8 minutes and rain stops an
  open rack. **Gaps:** never played (#164); nothing tests that the Wake Hall at (0,0) is on grass; the bark-strip hook
  is uncompiled; identical knapping previews (handed-on fork h-0a9eef).
- **Balance criteria:** fibre 0.34 by hand, 0.75 with a knife (`loot_modifiers/plant_fibre*.json`); bare blade 96 cuts
  (`HammerWear.java:36`); hammerstone 48 uses (`KnapTable.java:78`); knapping 6 XP per head, XP capped at level 10;
  knap grid 8x8, carve splits at 3; carving 5 XP, stroke gap 6 ticks; cordage = 3 fibre; one cordage ropes 4 blocks;
  drying about 8 min (doc only); bow drill 50 ticks and 5 calories.
- **Progression:** flint → knife → stump → planks, sticks, cordage → handle → patterns and Tinker Station → dagger →
  hand axe → bark and rawhide → drying rack → fire → clay. Skills: Smithing (knapping), Construction (stump),
  Firemaking, Tailoring and Cooking (rack). Seven woods have no stump (#1468); stump checks #1760.

## 2. Crafting stump and grid benches (joinery ladder)

- **Where:** `CORE/crafting/` (`CraftingStumpBlockEntity`, `RecipeRack`, `StumpWork`, `TierWork`, `TrayWork`,
  `tier/Workrooms`); `COREDATA/stations/{crafting_stump,workbench,engineering_bench,grand_assembly_table,hand,prep_table,
  arcana_bench}.json`; `station_ladders/joinery.json`; `RULES/station/`, `CraftGrid` and `RecipeSkills`.
- **Checks:** GameTests `BenchTierGameTest`, `StumpWoodsGameTest`, `StumpWorkGameTest`, `RecipeRackGameTest`,
  `BenchShelfGameTest`, `BigGridGameTest`, `StationCoverageGameTest`, `CarpenterShopGameTest`, `ArcanaStudyGameTest`,
  `StationXpGameTest`; JUnit `StationLadderTest`, `CraftGridTest`, `BoardGridTest`.
- **Test criteria:** a tier drops when a part or the workroom is missing; inlaid cells past a tier's ring sit idle; a
  level 1 and level 99 both produce the recipe’s output. Practice improves grade and bonus yield. Upgrading in place keeps tray, shelf and facing. Gaps: rack
  look (#1737, #1874), ladder follow-ups (#2136), vanilla blocks folded into stations (#2153).
- **Balance criteria:** cell costs ring 3 = 10 garnet beads at the stump and 3 on the joinery ladder, ring 4 = 2 topaz, ring 5 = 2 sapphire, ring 6 = 1 diamond;
  XP per ingredient stump 0.5, workbench 0.75, engineering bench 1.0, grand table 1.25, prep table 0.5, arcana bench
  1.0; reach 4 blocks; batch cap 256; rack 120 cards, 64 sets. The joinery starts with a 3×3 Workbench.
  Fit a Carpenter’s Table in the workroom for 4×4, move to an Engineering Bench for 5×5 and form
  the Grand Assembly for 6×6. See [Production and Practice](../../progression/README.md#production-and-practice).

## 3. Big-grid recipes and recipe rules

- **Big grids:** `tools/progression/big_recipes.py` and `big_recipes/*.json` (24 specs, 108 recipes; Oritech 18,
  MineTorio 12, AE2 11), `recipe_rules/big_grid.json`; CI `big_recipes.py --check`; `BigGridGameTest`. Criteria: the
  jar's 3x3 recipe is replaced; ring matches act (2-4 → 4, 5-7 → 5, 8+ → 6); no alternate recipe for the same item.
- **Recipe rules:** `docs/recipe-rules.md`; `CORE/mixin/RecipeManagerRulesMixin`, `crafting/rules/RecipeRuleFiles`;
  `RULES/recipes/{RecipeRules,IdPatterns}`; CI `recipe_rules.py check`, `test_recipe_rules.py` (shared cases
  `libs/exile-rules/src/test/resources/recipe_rules_cases.txt`); `RecipeRulesTest`, `RecipeRulesGameTest`. Criterion:
  the boot log line "Exile recipe rules: N files … removed X"; without Core about ten thousand removed recipes return.
  Open: #607 (575 recipes still make cut items), #632. Duplicate and conflicting recipes: `check_duplicate_recipes.py`
  (#2231, 42 removals).

## 4. Clay, kilns, charcoal

- **Where:** `CORE/pottery/` (`ClayFormingBlock`, `PitKilnBlockEntity`, `CharcoalPitBlockEntity`,
  `KilnHatchBlockEntity`, `KilnRecipes`); `COREDATA/clay_forming/*.json` (14 forms), `kiln_firing/pottery.json`,
  `kiln/pack.json`, `fuel/fuel.json`; `RULES/pottery/` (`ClayForm`, `ClayPattern`, `KilnRules`, `Chamber`), `FireRules`.
- **Checks:** `ClayFormingGameTest` (3), `KilnGameTest` (4), `KilnWorkGameTest` (3); `ClayFormTest`, `ChamberTest`,
  `FireRulesTest`; diegetics kit `pottery`.
- **Test criteria:** the pit runs pieces → grass → sticks → fuelled → burning → fired; rain douses it; logs are refused
  (to the charcoal pit), ores refused (to crucible or blast furnace); glazed terracotta only in a built kiln.
- **Balance criteria:** pit kiln 4 slots, default 16,000 ticks; bowl, flower pot, shingles 12,000 ticks and 1,200
  energy; crucible 16,000 and 2,400. Fuel energy stick 100, log 300, charcoal or coal 1,600, kindling 50 (at least one
  kindling). Charcoal pit 12,000 ticks, up to 125 logs. Built kiln inner size up to 5, 16 pieces per block, time factor
  0.5; firing 2,000-16,000 ticks at 40 ticks per cook tick. Clay 16 voxels per ball, 8x8 grid, 8 layers. XP: form 4
  Pottery; fire 2 + 1 per level; glaze 4.
- **Progression:** pit kiln and charcoal pit Act 0; built kiln Act 1 (Construction). Process cards missing (#1885).

## 5. Fire and fuel

`CORE/food/campfire/{CampfireStage,CampfireFuel,CampWeather}`, `RULES/FireRules.java`, `COREDATA/fuel/fuel.json`.
Checks: `FireGameTest` (5), `BowDrillGameTest` (5), `FireRulesTest`. Lighting gives 480 energy (about 2 minutes), max
7,200, burns 1 unit per 5 ticks. Stages: laid, out, doused; dying below 60, low below 200, steady below 400, roaring
400+. Light 15/13/10/6. Bands low 120, steady 600, roaring 2,400. Rain douses open fires.

## 6. Crucible and moulds

`CORE/pottery/{CrucibleBlock*,MouldBlock*,Molten}`, `COREDATA/crucible_melting/metals.json`, `mould_casting/copper.json`.
Checks: `CrucibleGameTest` (2), `CopperCastingGameTest`, `AlloyCrucibleGameTest`. Capacity 360 mB. Copper nugget or
native 10 mB in 100 ticks; raw copper 90 mB in 600; copper ingot 90 mB in 400; tin nugget 10 mB in 80; raw tin 90 mB
in 500. A head takes 180 mB and cools in 400 ticks. No process card.

## 7. Blast furnace

`CORE/smelting/BlastFurnaceBlockEntity`, `RULES/pottery/BlastRules.java`; `SmeltingGameTest` (5). Heat ambient 20,
smoulder 700, peak 1,500, rises 2.0, cools 1.0; pump 60 ticks, blast to 240; smelt 200 ticks; shaft 3-8 high, 8 charge
per block; fuel cap 16 x 3,200; 2.0 XP per ingot. Act 1, Smithing; coke from the built kiln.

## 8. Smithing: forge, quench, assembly, vise, grindstone, fletching

`mods/exile-tinkers/.../{forge,assembly,vise,station}/`, `RULES/forging/`, `assembly/ToolGrade`;
`mods/exile-tinkers/README.md` L75-142. Checks: `ForgeGameTest`, `ForgeHeatGameTest`, `AssemblyGameTest`,
`ViseGameTest`, `StationGameTest`, `WorktopWorkGameTest`, `GunAssemblyGameTest`, `GunFormsGameTest`, `TrimGameTest`,
`PrefabGameTest`; `ForgingRulesTest`, `AssemblyRulesTest`, `GradingTest`; kits `forging`, `grindstone`. Forge heat
rate 0.0123, cooling 0.00075, cold below 60; glows from 550; hardening 727. An early quench risks shock. The safe window grows with practice. Strike 8 ticks;
assembly up to 6 parts, 4 XP; vise 6 XP per seat; grindstone 8 cranks, 5 XP; fletching 4 arrows, 3 XP. Smithy practice ratings by tier and Act follow.
tier 1 Act 1 Smithing 0; 2 Act 3 at 25; 3 Act 5 at 50; 4 Act 7 at 75 (#2132, #1186). Grades and temper in
[combat.md](combat.md) § 4.2. Tongs, purity, folding #300-#304.

## 9. Workshops ("a room is the machine")

- **Where:** `docs/workshops.md`, `docs/workshops-in-the-world.md`; `CORE/workshop/` (`WorkshopTableBlockEntity`,
  `WorkshopScanner`, `ApplianceBlock*`, `Batch`, `TextileRoom`), `alchemy/Apothecary`, `crafting/{CarpenterShop,
  StationRooms}`; `RULES/Workshop.java`; `COREDATA/workshops/{apothecary,arcana,carpenter,joinery,lab,textile}.json`.
- **Checks:** `WorkshopWorldGameTest` (6), `LabGameTest` (6, `-PwithChemLib`), `TextileRoomGameTest`
  (`-PwithAmendments`), `CarpenterShopGameTest` (`-PwithChipped`), `ApothecaryGameTest` (`-PwithTwilight`),
  `CooksTableWorkGameTest`; `WorkshopTest`; `tools/progression/check_workshops.py` against
  `docs/progression/workshops-baseline.json` (not in CI; fails when a recipe's need-act is later than its result's or
  than the baseline; three known violations, #1162; the baseline changes only with Ian's say-so).
- **Balance criteria (lab):** speed per extra kind 0.08, time floor 0.5, max 48 blocks; a stroke takes 0.05 off (0.10
  with a tool); water halves the tub's time; heat hot 0.75, blazing 0.6, starfire 0.5; a vent halves smoke.
- **Status:** built; appliances use placeholder models (#1189).

## 10. Chemistry

- **Where:** `docs/progression/chemistry-early.md`; `CORE/chemistry/` (`ChemistsChart`, `ElementChartData`,
  `SaltLine`); `COREDATA/element_chart/chart.json`, `workshop_recipes/lab/hand_chemistry.json`;
  `RULES/chemistry/ElementChart`.
- **Checks:** `LabGameTest`, `ElementChartGameTest` (5, not run), `SaltLineGameTest` (4, not run),
  `ChemistryReagentsGameTest`; `ElementChartTest`.
- **Balance criteria** (s / calories / XP / first-time XP / smoke): potash tub+heat 20/15/3/30; tannin tub 20/10/2;
  iron-gall ink 20/10/3/30; green vitriol x2 20/10/4; sulfur hearth 15/10/4/30/3; quicklime 15/10/3/30/1; bone ash
  15/10/2/-/1; slaked lime tub 10/5/2; lye 20/10/3; quicksilver retort 30/20/6/40/3; phosphorus 30/20/8/40; silver x2
  cupel 40/25/6/40/1; iodine 30/20/6/40/2; white arsenic 30/20/6/40/4; aqua fortis 30/20/6/40/4. Cupellation: 4 lead +
  1 bone ash → 2 silver nuggets + 3 litharge. First isolation of an element 50 XP once. Fog patch radius 2.5. 14 of
  the Chart's 32 elements can be made by hand. A complete lab can run a separation at Chemistry 1.
  Training improves recovery, up to a 40% chance of one extra unit of the first product at 99.
- **Progression:** tub and hearth Act 0; retort Act 1 (glass, copper); cupel Act 2 (fireclay). The Shard Bath
  stamps a shard with the element and school named in the recipe.

## 11. Alchemy (Potion Craft-style)

- **Where:** `docs/alchemy-scheme.md`; `CORE/alchemy/` (`AlchemistCauldronBlockEntity`, `ApothecaryBench`,
  `RememberedBrews`, `*Verbs`, `KeystoneHerbBlock`); `RULES/alchemy/` (`AlchemyCauldron`, `AlchemySkill`,
  `AlchemyFog`); `COREDATA/alchemy_*`; art `tools/gui/alchemy_scheme/`.
- **Checks:** CI `alchemy_lang.py`; GameTests `AlchemyBaseFillGameTest` (6), `AlchemyDepthGameTest` (7),
  `AlchemyVerbsGameTest` (8), `ApothecaryGameTest` (6), `BrewLastingGameTest`, `BrewWaresGameTest`,
  `KeystoneHerbGameTest`, `RememberedBrewsGameTest`, `WildVerbsGameTest`; JUnit `AlchemyCauldronTest`,
  `AlchemyDepthTest`, `AlchemyMemoryTest`, `AlchemyRulesTest`, `KeystoneBloomTest`; local
  `mods/exile-core/tools/alchemy_map/build.py --check`.
- **Balance criteria:** fog rings at Alchemy 1, 20, 45, 70; path preview from 10; cauldron 3 thirds of water; drink
  flask 24 ticks, draught 32; splash radius 2.0, throw range 8; flask verbs keen 10%, thrift 20%; mortar cooldown 8
  ticks; apothecary rack 60 cards, 12 marks; apothecary practice ratings in Alchemy 0, 15, 40, 65 (Acts 0, 1, 3, 6).
- **Status:** built, never seen in a client; #2108, #2109, #2134, #1219; flask body and two draughts placeholders; no
  still (#762, #1082).

## 12. Cooking

- **Where:** `docs/kitchen-by-hand.md`; `CORE/food/` (`Cooking`, `Vessels`, `FoodStacks`, `kitchen/{Handwork,
  SurfaceWork,CooksTableBlockEntity}`); `RULES/{Food,FoodTier,Cuisine,Stomach,Kitchen}`;
  `COREDATA/handwork/exile_core.json`, `stations/prep_table.json`, `kitchen_recipes/`, `foods/`.
- **Checks:** `PrepTableGameTest`, `SurfaceWorkGameTest`, `CooksTableWorkGameTest`, `CookingPotHandGameTest`,
  `CookingPotXpGameTest`, `FoodFluidGameTest`, `HandFedGameTest`; `CuisineTest`, `StomachTest`; `check_foods.py`
  (regen); kits `kitchen`, `cooks_kitchen`.
- **Balance criteria:** strokes wheat → flour 6, nuts 3, spice mix 5; surface XP cut 1, roll 2, press 4; 175 dishes on
  the prep table (106 cooked, 60 complex, 9 campfire), 62 raw on the stump; kitchen ladder 4, 6, 9, 12 places at
  Cooking 0, 15, 35, 60 (Acts 0, 1, 2, 4). Meals and grades in [character.md](character.md) § 9.
- **Gaps:** Cooking XP not on Ube's baking mat or the cutting board (#169); keg, kettle, barrel not in-world (#1097,
  #498); larder #706, ice box and cold room #84, smokehouse #1402; half-done strokes lost on restart by design.

## 13. Spoilage and storage of food

`RULES/{Spoilage,FoodConfig}.java`, `CORE/food/FoodStacks`, `pottery/PotteryStorageBlockEntity`; `SpoilageTest`,
`DecayTest`. Quality Fresh 1.0, Good 0.85, Stale 0.6, Spoiling 0.3, Rotten 0. Room rate hot 1.5, warm 1.0, cellar 0.5,
icebox 0.25, cold room 0.1, sealed 0. Container open 1.0, storage jar 0.75, crock 0.5. Fresh/rot days: raw fish 1/3,
raw meat 2/5, fruit 3/8, cooked 3/8, root 6/20, bread 4/12 (stops at Stale), preserved 15/60; x3 by pace. Salted x3,
smoked or dried x4, pickled x6, canned never. Food ages by batch day and never breaks stacks (#84). Spoil rates #2207.

## 14. Beverages

`tools/beverages/gen_beverages.py` (`--check`, not in CI), `shipped.json`; `COREDATA/beverages/*.json` (10);
`CORE/food/{Beverages,FluidBatch}`; `docs/guns-and-brewing.md`. `BeverageGameTest` (3). Each table row becomes spout,
drain and keg recipes. Keg by hand #1097, #498.

## 15. Gemcutting and jewelry

`docs/gemcutting-and-jewelry.md`, `docs/gemstones.md`, `gems.json`; `ET/bridge/GemSetting.java`. CI `check_gems.py`;
`GemSettingGameTest`, `AccessoryCategoryGameTest`. At the lapidary wheel, check step, rose and brilliant
cuts at Gemcutting 1. Grinding the waste precisely can finish each cut. Practice steadies the wheel near the
edge. Grinding into the heart still ruins a stone. At the vise, pry the last gem out whole and use a Sigil
of Withdrawal for all of them. Fit three sockets with three sigils, then repeat with Socketwright and two sigils.
A parcel holds four bulk stones or one specimen. The Act 1 ring and Act 2 pendant each have one setting.
The Act 4 circlet has three. Jewels #684; finds #1512-#1514; bonuses #1511; ruby rod #1516; umbrella #1517.

## 16. Dyes, paint, textiles

`docs/dyes.md`, `dyes.json`; `CORE/paint/`, `vanity/dye/`, `workshop/TextileRoom`, `mixin/DyeVatMixin`;
`mods/exile-wilderness/tools/gen_dye_plants.py`. CI `check_dyes.py`, `gen_dyes.py`; `PaintGameTest` (9), `DyeGameTest`
(6), `TextileRoomGameTest`, `LoomXpGameTest`, `DyePlantsGameTest`. Dye vat 2 Tailoring XP; a dye act 3 Dyeing XP; rare
dye plants by act at `dyes.md:119-125`; textile ladder practice ratings in Tailoring 0, 20, 45, 70. Wearable dye slots still a menu; no
spinning wheel, mordants, sewing or drying line (#1188, #985, #1809, #2135).

## 17. Explosives

`CORE/explosive/`, `COREDATA/explosives/charges.json`, `tools/explosives/{gen.py,sprites.py}` (`--check`, not in CI),
`docs/explosives.md`, `ledger/explosives.csv`; `ExplosivesGameTest` (10). Fuse ticks / size: clay grenade 60/2.5;
powder 60/3.0; dynamite 100/4.5; bore 60/12; fill 60/2.5; wet, honey, beenade 40/4; magma 40/1.5; dry 60/4; smoke 30/4;
popper 30/0; bomb fish 60/3. Snuffing pays 8 Bomb Squad XP. Siegecraft practice ratings are 10, 15 and 22. Strength rises to +30% at 99. Art
#1960.

## 18. Factory buildings

`CORE/multiblock/factory/`, `RULES/factory/FactoryLayout`, `docs/factory-buildings.md`. A 7x7 shell opens on a
32x12x32 room; air vents every 10 s; Act 9, controller at the engineering bench, Engineering practice rating 65. Only
`FactoryLayoutTest`; **no GameTest** (#714, #2147); never checked in game (#712).

## 19. Energy wires

`CORE/wiring/`, `docs/wiring-conduits.md`, `ledger/wiring.csv`, art `tools/textures/wire_conduits.py`. `WireGameTest`
(6), `BreakerGameTest`, `MachineXpGameTest`; `WiringRulesTest`, `BreakerTest`, `EnergyUnitsTest`. 10,000 FE/t per
connection; 1 FE = 100 J; 1 FE/t = 2,000 W; a craft gives 8 wires; Act 3; hardened facades Act 4.
Look unchecked (#1252); signal wiring #22; lasers #1104; pays no XP (#2145).

## 20. Automata

`CORE/automata/`, `RULES/automata/Automaton`, `docs/automata.md`, Lens tour `golems.json`. `AutomataGameTest` (5),
`AutomatonTest`. A cell holds 100 R, drains 1 R a minute (about 100 minutes), a press costs 1 R more; filling from a
mana pool 10,000 mana; each powered iron golem +5 Safety to 25; tuff golem carries within 8; first cell per kind pays
100 Engineering XP. #444, #445, #446, #676.

## 21. Station workers, Work Crates, watching, lessons

`docs/station-work.md`; `CORE/work/`; Command `role/work/{StationHand,Hauler}`; Commons `town/Employment`,
`world/{Payroll,TownLessons}`; `RULES/work/{StationPace,Wages,Watching,Lessons}`; Rust `econ/steps.rs`. Checks:
`WorkCrateGameTest`, `KilnWorkGameTest`, `StumpWorkGameTest`, `WorktopWorkGameTest`, `StationHandGameTest`,
`CrateHaulGameTest`; `StationPaceTest`, `WagesTest`, `WatchingTest`, `LessonsTest`; Lens `station-work.json`. Pace
`1 + 0.02(level - 1)` to 99, default stroke 20 ticks; wages at least 1 copper, quits after 3 unpaid days; watching within
8 blocks, gaze cosine 0.9, idle after 60 s, needs a 5-level gap (capped 30), 1 XP + 1 Observation, halves at the 20th
stroke, stops after 120 a day; lessons 25 XP for 2 copper per teacher level; crate 9 slots; hauler range 24. #687-#693,
#2155.

## 22. Stockpiles and storage

`CORE/storage/`, `COREDATA/stockpiles/sizes.json`, `RULES/Stockpiles`; `StockpileGameTest` (6), `CrateGameTest`,
`CreateStoresGameTest`, `GearRackGameTest`, `AmmoStoreGameTest`, `PackAnimalGameTest`, `StorehouseGameTest` (9),
`StorageRulesTest`. Allow eight blocks per cell. Lay four posts on the same level and join them with cordage,
one per four blocks of each edge, rounded up. Give each post two ropes. Test the full 24×24×3 envelope at
Construction 1 and check that occupied cells and oversize spans still fail. Crates and baskets stand a tray up over themselves, no chest screen (`BoxTray`, #167); tally board look #1737; roping guide
5acbf062.

## 23. Automation mods

Ledger `create-core.csv`, `factory-sim.csv` (324 MineTorio rows, 172 cut or without an act; 18 Satiscraftory),
`late-tech.csv`, `storage.csv`; `design-calls-factory-games.md`; forks `mods/oritech`, `mods/satiscraftory`,
`mods/manifold`. Create millstone and andesite casing Act 0; mechanical press Act 1, AE2 controller
and Oritech pulverizer Act 7. Their Engineering practice ratings are 5 and 46 respectively. Checks: CI `check.py`; `MachineXpGameTest`, `MachineBoostGameTest`,
`CreateBoostGameTest`, `Ae2BeamGameTest`, `MachineWrenchGameTest` (10), `ElectricHeaterGameTest` (7). Research packs,
production stats, drive shards, echo cores designed only (#22). Per-part detail: [../mods/](../mods/README.md).

## 24. Genomics

`mods/exile-genomics`, `RULES/genome/`, `data/exile_genomics/exile_genomics/kind/crop.json`, `docs/genomics.md`.
`CropGenomicsGameTest`, `BeeLoupeGameTest`, `GenomeTest`. Yield bountiful x1.5, meagre x0.75; growth brisk x1.5,
sluggish x0.7; hybrid vigour +0.4 yield, +0.25 growth; wild weights 0.86/0.06/0.08; cold or dry places 30% hardy; the
loupe reads carried genes at Farming 30, true-breeding at 60; loupe Act 1. #1012-#1016, #54, #810.

## 25. Techniques

`CORE/technique/`, `docs/techniques.md`: full-body animations whose named marks fire server effects; priority 1500,
fade 2/4 ticks. **No checks.**

## 26. Gathering

- **Mining and ore** (`datapacks/exile-ores`, `datapacks/tools/gen_ores.py`, `COREDATA/skill_xp/{vanilla,common}.json`):
  CI `check_datapacks.py` (each ore placed once; rich deposits held to the Frontier ring, #1271); `FiniteWorldGameTest`,
  `UltimineRangeTest`. XP stone 1 (2 calories), coal 8, copper 10, iron 18, gold 30, redstone and lapis 20, diamond and
  emerald 60, ancient debris 120; tin 12, lead and aluminium 14, silver 28, other ores 15.
- **Rockhounding** (`CORE/rockhound/`, `COREDATA/specimens/core.json`): `SpecimenGameTest` (2), `SpecimenTest`. Chance /
  first-find XP: pyrite cube 0.003/20 (y -32 to 64), quartz point 0.003/15, malachite 0.04/20 (copper ore), geode
  nodule 0.002/30 (below y 0), fossil 0.01/25 (sandstone), beryl 0.003/30 (mountains above y 64). Display only until the
  lapidary (#683) and kit (#983).
- **Logging** (Dynamic Trees; `CORE/trees/`; Wilderness coppice, sap): CI `static_trees.py`; `StaticTreesGameTest`,
  `TreeTonicsGameTest`, `GiantTreesGameTest`, `SapTappingGameTest`. 4 XP per log; felling formula in
  [character.md](character.md) § 2.
- **Farming and field water** (`CORE/world/FieldWater`, `RULES/{Irrigation,SoilNutrients,SeasonYield}`;
  `docs/irrigation-and-water.md`, `docs/seasons.md`): `FieldWaterGameTest` (6), `RightClickHarvestGameTest`,
  `MysticalCropsGameTest`, `LocalSeasonsGameTest`; `IrrigationTest`, `SoilNutrientsTest`, `SeasonYieldTest`. 3 XP per
  crop; water reach 4, wide 8; dry below humidity 0.3, damp above 0.65. Only the dry rule is built: no ditch, olla,
  drip line, cistern or well, and Hydrology pays nothing (#475, #2145). Seasons #2236-#2242.
- **Fishing** (`CORE/fishing/`, `RULES/{FishingRules,FishingHours}`, `tools/fishing/`, the Tide fork): `TackleGameTest`,
  `NightLinesGameTest`, `LegendSeekerGameTest`, `BossCatchGameTest`, `FishReleaseGameTest`, `FishingPerksGameTest`,
  `FishTrapsGameTest`, `TideRodGameTest`; `FishingRulesTest`, `FishingHoursTest`; `gen_fishing_data.py` has no
  `--check`. Waters (level / XP): river and lake 1/4, sea 30/8, lava 60/14, night storm 75/18, void 90 (Abyssal)/20,
  legendary 99/60; a species' first catch x5; crate 6 XP, others 2; releasing an undersized fish needs 45 and pays 3;
  traps hold 8 and refill every 6,000 ticks; night lines bite between 22,000 and 23,000; lure 64 uses; about one catch
  in ten undersized. Four obsidian fragments make one block and train Fishing (`recipe_skills/tide.json`).
- **Critters and Bestiary** (`CORE/critters/`, `bestiary/`; `tools/guides/`): `CritterNetGameTest`,
  `CritterCatchGameTest`, `GildingGameTest`, `GiltGameTest`, `BestiaryGameTest`, `BugBibleGameTest`; `SpecimenTest`,
  `BestiaryEntryTest`, `SystemaTest`. Gilt brushing once per 24,000 ticks, brush 16 uses; net Act 0, Farming 1. The net
  leads nowhere yet: specimen case #2148, terrarium #1181, #1480.
- **Husbandry:** XP breed 8, shear 3, milk 2, hunt 6, mounted trophy 15 (`act_xp/exile_core.json` L3-7);
  `HuntTrophyGameTest`, `PeltGameTest`, `BirdNestGameTest`, `BeeRoomGameTest`, `WildBeesGameTest`, `SaltLickGameTest`.
  Pens designed only (#316); pack animals #1715.
