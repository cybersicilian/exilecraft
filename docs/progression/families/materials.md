# Materials family

Mods: ChemLib 2.1.5 (`chemlib`), Create: The Factory Must Grow 1.3.3a (`tfmg`), Create Metallurgy 1.0.3
(`createmetallurgy`), Alloyed 3.0.7 (`alloyed`), Mechanical Extruder (`create_mechanical_extruder`), Diamond & Factory
(`create_diamond_factory`), Broken Bad (`createbb`, two jars: 1.1.3 and 4.1.0), Mad Lab (`createmadlab`), Chromatic
Return (`createchromaticreturn`), Better Material (`better_material`), Ore Excavation 1.6.8 (`createoreexcavation`),
Almost Unified 1.4.2 (`almostunified`, config only). This family also owns every shared `#c:` material tag
(`datapacks/exile-progression/data/c/tags/`) and the Almost Unified config (`pack/config/almostunified/`).

Ledger: `ledger/materials.csv`, 1,044 rows. The seven freeze-chain entries describe the individual stations. The final mixer recipe has a separate entry.

## What was checked

- **Content index.** Every item, block, lang id, recipe (about 2,400), tag, worldgen and biome-modifier entry of the 12
  jars. Both createbb jars were indexed separately. The installed configs in `pack-run/server/config`
  were read too: almostunified/*, tfmg-common, alloyed, createoreexcavation-server, create_mechanical_extruder-server
  and chemlib-common.
- **Tag scan.** A cross-pack scan of every `c:` material tag in all jars, including jar-in-jar entries: ingots,
  nuggets, dusts, plates, gems, storage_blocks, raw_materials, ores, rods, wires and gears. It found:
  - 95 tags filled by more than one mod.
  - Celestech's tags all point at Spanish ids that don't exist (`lingote_acero` and so on).
  - `oritech:biosteel_ingot` is tagged `c:ingots/steel`.
  - TFMG's canonical `tfmg:coal_coke` is missing from `c:coal_coke`, which held Pantographs' and Metallurgy's cokes.
- **Design sources.** These were read against the scan:
  - `/mnt/project-files/art/design/materials.md` (the material table).
  - design.md: the redundancy audit, Audit 2026-11-28, and chemistry and alchemy.
  - docs/worldgen.md and datapacks/exile-ores.
  - The Core congruency, skill_xp and machine_xp files.
  - Every other family's notes, for requests addressed to materials.
- **Validation.** Every overridden recipe and biome-modifier id was checked against the index. All exist, except 20
  new ids that were added on purpose: the coke smelting recipe, 16 dyed concretes, the lead vein and its drilling
  recipe, and Metallurgy's biome modifier, which exists under the `neoforge/` key.
  - Every config key exists in the installed default.
  - `build.py --check --coverage materials` reports 0 errors in this family and 0 uncovered ids. The 4 errors it
    reported mid-session were in create-power.csv and were gone on the last run.
  - `check_datapacks.py` reports OK.

## Act ladder

| Act | Materials |
| --- | --- |
| 0 | Copper and carbon (ChemLib elements: Chart only). Copper metal decor (TFMG). Chart compounds: water, salt, cellulose, starch, sucrose, protein, lime, silica, kaolinite. **Hand chemistry** (Chemist's lab, #1120): potash, quicklime and slaked lime, lye, green vitriol, bone ash, sulfur and iron oxide, tannin. |
| 1 | **Cast iron** (TFMG: Fe + C, press, replaces pig iron). **Coke**: smelt coal by hand, or the TFMG coke oven (Create tier, recovers creosote). **Concrete**: limesand, cement, mixture, liquid concrete poured with bucket or spout, dyed by hand (8 set concrete + dye). Fireclay and fireproof bricks (the refractory). Smokestacks, factory floor, caution blocks. Sulfur block (mined). Gunpowder from KNO3 + S + C. Iron, tin, zinc, sulfur, potassium and calcium on the Chart. |
| 2 | **Lead** (`tfmg:lead_ore`, raw lead; ChemLib lead ingot, plate and block). Lead decor. Silver, gold and mercury on the Chart. **Lab**: quicksilver and phosphorus in the retort; silver and litharge on the cupel hearth (#1120). |
| 3 | **Bronze** (Alloyed: 3 Cu + 1 Sn, heated mixer; Tinkers alloying the same ratio). Bronze decor, casing and bell. H, Li, O, Na, P and Cl; sulfuric acid and lye on the Chart. |
| 4 | **Steel** (Alloyed: Fe + coke, superheated mixer, Blazing; Tinkers foundry the same). Steel decor and casing, rebar concrete, cinder blocks. Chromatic compound (mixer). |
| 5 | Cobalt (Tinkers ore, ChemLib ingot), arsenic. |
| 7 | Nickel (Oritech ore, ChemLib ingot), silicon (AE2). Nickel decor. Refined radiance (Create's item, certus gate). Mechanical Extruder (bulk stone, upgraded with brass and nickel). Diamond & Factory (ice and nickel grow a second diamond from a sample). |
| 8 | Platinum and uranium (Oritech ores). Shadow steel (Create's item, chorus gate). **Ore Excavation**: infinite base metal veins (iron, copper, zinc, lead, plus what Oritech and New Age add). The drilling machine and extractor need a platinum block; the drill needs steel. |
| 9 | Aluminium (ChemLib; aluminium decor), titanium, tungsten, iridium, helium. |

Nothing is infinite before Act 7: Ore Excavation veins are at Act 8. The Mechanical Extruder's cobblestone recipe is
removed, because createcobblestone keeps that job.

## Canonical table

Other families can cite this section. There is one item per material. Almost Unified (AU) folds every other copy into
it, in recipes, loot and world generation, and hides the copies in the recipe viewer.

| Material | Forms | Canonical mod | How |
| --- | --- | --- | --- |
| Iron, copper, gold | ingot, nugget, block, sheet | minecraft / create | priority (minecraft, create first) |
| Iron, copper, gold | dust | chemlib | priority |
| Zinc | ingot, nugget, block, ore, raw | create | priority; ChemLib's zinc merges |
| Zinc | plate, dust | chemlib | priority (Create has no zinc sheet) |
| Tin, lead, nickel, aluminium, lithium, platinum, silver, titanium, tungsten, uranium | ingot, nugget, block, plate, dust (where something makes it) | chemlib | priority |
| Cobalt | ingot, nugget, block | tconstruct | priority_overrides (wave 3: one cobalt) |
| Ethanol | fluid | createdieselgenerators | ChemLib bucket merged (wave 3) |
| Sulfuric acid | fluid | oritech | ChemLib bucket merged (wave 3) |
| Andesite alloy sheet | sheet | createdeco | priority (wave 3 placeholder) |
| Biomass block | block | createaddition | priority (wave 3 placeholder) |
| Lead | ore, raw | tfmg | only source |
| Nickel, platinum, uranium | ore, raw, raw block | oritech | priority_overrides |
| Cobalt | ore, raw, raw block | tconstruct | priority_overrides |
| Titanium | ore, raw | rocketnautics | priority (before celestech) |
| Lithium | ingot | chemlib; crushed from CelesTech spodumene (Act 8, exile-ores); brine is #946 | TFMG ore off; CelesTech dust and ingot merged |
| Steel | ingot, nugget, block, plate | alloyed | priority_overrides; biosteel removed from the tag and ignored |
| Bronze | ingot, nugget, block, sheet | alloyed | priority |
| Bronze, steel | gear, dust | exile_core | priority_overrides |
| Tin, zinc | dust | chemlib | shared mill and crusher outputs |
| Iron, copper, tin | gear | exile_core | stamped plates and a rod, or a cast |
| Lead | wire | exile_core | rolling or casting |
| Steel | rod | exile_core | building rebar melts separately at half an ingot |
| Cast iron | ingot, nugget, block, sheet | tfmg | priority; Create Deco industrial iron folds in (tag substitution) |
| Electrum | ingot, block | createaddition | priority |
| Rose gold | ingot | tconstruct | only source |
| Knightmetal | ingot, nugget, block | twilightforest | priority_overrides |
| Coke | item, dust, block | tfmg | priority; `c:coal_coke` unify tag |
| Copper wire | wire | createaddition | priority (before tfmg) |
| Plastic | sheet, block | oritech | priority_overrides; `c:ingots/plastic` and `c:plastics` substituted into `c:plates/plastic` |
| Silicon | item | ae2 | `c:silicon` unify tag; extendedae for the block |
| Fluix | gem, block | ae2 | Oritech fluxite tagged fluix; `c:gems/fluxite` substituted |
| Saltpeter (KNO3) | dust | chemlib:potassium_nitrate_dust | `c:dusts/niter` and `c:dusts/potassium_nitrate` substituted into `c:dusts/saltpeter` |
| Salt (NaCl) | dust | chemlib:sodium_chloride_dust | `c:salts`, `c:dusts/salt` |
| Refined radiance, shadow steel, chromatic compound | item | create | Chromatic Return copies tagged and merged |
| Black steel (Cataclysm) | ingot, nugget, block | merged into steel | tags (bosses design call 4) |
| Ancient metal (Cataclysm) | ingot, nugget, block | merged into bronze | tags (bosses design call 4) |
| Graphite | ingot | pantographsandwires | Metallurgy's graphite cut; ChemLib's graphite hidden |
| Nethersteel | ingot | createbigcannons | only source (vehicles) |
| Rubber | `c:ingots/rubber` = tfmg:rubber_sheet | tfmg | the vulcanized rubber item (hook #54) |

**AU mod priority order:** minecraft, create, chemlib, tconstruct, alloyed, createaddition, tfmg, oritech, ae2,
extendedae, twilightforest, createdeco, createbigcannons, pantographsandwires, powergrid, createcasing, creatingspace,
rocketnautics, celestech, garnished, createmetallurgy, createbb, createmadlab, createchromaticreturn.

## What the data pack, configs and Core data change

**Data pack (`datapacks/exile-progression/data/`).** There are 1,634 files in this family's 11 namespaces, plus 50 tag
files under `c/`.

- **1,603 recipes removed:**

  | Mod | Recipes removed |
  | --- | --- |
  | Create Metallurgy | 571 (all of it) |
  | TFMG | 380 |
  | ChemLib | 283 (every recipe whose output is a hidden ChemLib item) |
  | Chromatic Return | 140 |
  | Broken Bad (both jars) | 89 |
  | Mad Lab | 77 |
  | Alloyed (forge, mechanical crafting, the x3 bronze, the vanilla-bell bronze bell) | 33 |
  | Ore Excavation (veins and drilling for non-base ores, the diamond drill) | 27 |
  | Better Material | 2 |
  | Mechanical Extruder (cobblestone) | 1 |

- **30 recipes written:**
  - TFMG:
    - Hand-tier coke: smelting `tfmg:smelting/coal_coke_from_coal`.
  - Alloyed:
    - Bronze: heated, 3 `c:ingots/copper` + `c:ingots/tin` gives 4.
    - Steel: superheated, `c:ingots/iron` + `c:coal_coke`.
  - Chromatic Return (each outputs Create's item):
    - Chromatic compound: obsidian dust, polished rose quartz, glowstone.
    - Refined radiance: plus certus quartz.
    - Shadow steel: plus popped chorus.
  - Diamond & Factory: the freeze base takes `c:ingots/nickel`.
  - Mechanical Extruder: fit the original machine into the brass upgrade. Both End Stone recipes require an End biome. The advanced recipe also needs an End Stone catalyst and consumes lava.
  - Ore Excavation:
    - A lead vein and its drilling recipe (`tfmg:raw_lead`).
    - The drilling machine and extractor take `c:storage_blocks/platinum`.
    - The drill takes steel.
- **Biome modifier:** Create Metallurgy's wolframite ore is off.
- **Tags (`c/tags/item`, `c/tags/block`):**
  - Steel: `c:ingots/steel` adds Alloyed, Celestech and Cataclysm black steel, and removes `oritech:biosteel_ingot`.
    Black steel is also added to the steel nuggets and storage blocks.
  - Bronze: ancient metal is added to the bronze tags.
  - Celestech's real ids are tagged into their c: tags:
    - ingots: steel, nickel, lithium, titanium, invar
    - plates: steel, nickel, titanium, iridium, solar alloy, degenerate matter
    - ores: the three ores, as item and block tags, plus ores_in_ground
    - raw_materials: pentlandite, spodumene, ilmenite
    - `c:silicon`
  - `c:coal_coke` += `tfmg:coal_coke`.
  - `c:plates/plastic` += the TFMG sheet.
  - Fluix: `c:gems/fluix` += fluxite, and `c:storage_blocks/fluix` gets the AE2 and Oritech blocks.
  - Salts: `c:dusts/saltpeter` gets ChemLib KNO3; `c:dusts/salt` and `c:salts` get ChemLib NaCl.
  - `c:ingots/refined_radiance` and `c:ingots/shadow_steel` get the Chromatic Return copies.
  - New tags:
    - `c:chromatic_compounds`.
    - `c:ingots/cast_iron` (TFMG).
    - `c:ingots/scorchsteel` (`exile_frontier:scorchsteel_ingot`, optional).
    - `c:wax`: beeswax and honeycomb.
  - `c:stones` += `create:limestone`.
  - `c:bookshelves` += the 13 Quark bookshelves.

**Configs.**

- `pack/config/almostunified/`: the AU files are JSON, so they cannot carry comments. Each one is the installed
  default with only these keys changed:
  - `unification/materials.json`:
    - `mod_priorities` and `priority_overrides`, as in the canonical table.
    - `tags` adds `c:coal_coke`, `c:silicon`, `c:chromatic_compounds` and `c:salts`.
    - `ignored_items` lists the three Oritech biosteel items, a separate alloy.
    - `loot_unification` is `true`, so c: tag loot and boss drops give the one item (bosses asked for this).
  - `placeholders.json`: adds cast_iron, coal_coke, fluix, knightmetal, lithium, plastic, refined_radiance, rose_gold,
    salt, saltpeter, shadow_steel, silicon, sodium_chloride and titanium.
  - `tags.json`: `tag_substitutions` for saltpeter, fluix, plastic, salt and industrial iron (into cast iron).
  - `startup.json`: `world_gen_unification` is `true`, so any duplicate ore that still generates places the
    canonical block.
- `pack/config/tfmg-common.toml`: only changed keys, with comments.
  - Off: `oil_deposits`, `oil_wells`, `nickel_ore`, `lithium_ore`, `bauxite`, `galena` and `lignite`.
  - Left on: `lead_ore`, `sulfur`, `fireclay` and `nether_fireclay`, until world generation places them.
- Left at their defaults:
  - Alloyed `integratedForges=false`.
  - Ore Excavation `defaultInfinite=true`, which is right at Act 8.
  - ChemLib rendering.

**Core data** (`mods/exile-core/.../exile/`):

- `machine_xp/tfmg.json`: coke oven, build 3.
- `machine_xp/createoreexcavation.json`: drilling machine and extractor 15, sample drill 8.
- `machine_xp/create_mechanical_extruder.json`: both extruders, 10.
- `skill_xp/tfmg.json`: mining `tfmg:sulfur`, 8 xp. Lead ore is already in `common.json` through `#c:ores/lead`.

## Cuts and replacements

The full list is in `ledger/materials.csv` and in the generated `docs/progression/cuts.md`.

**ChemLib:**

- Hidden: about 700 of its 814 ids.
  - Kept: the 32 Chart elements, the 35 Chart compounds and their canonical forms.
  - The Chart elements are carbon, copper, sulfur, potassium, calcium, iron, zinc, tin, silver, gold, mercury, lead, H,
    Li, O, Na, P, Cl, cobalt, arsenic, nitrogen, silicon, nickel, platinum, uranium, plutonium, He, aluminium,
    titanium, tungsten, iridium and promethium.
- Merged into Create's items: ChemLib's Fe, Cu and Au plates, and its zinc ingot, nugget and block.

**TFMG:**

- Electricity (56 ids) → Crafts & Additions at Act 3, then the FE network at Act 7.
- Engines (11) → Diesel Generators.
- Oil, gas and refinery fluids (29) → Oritech at Act 7, Diesel fuels and ChemLib fluids.
- Pumpjack, distillation, vat, blast furnace, industrial mixer, centrifuge and compressor → Oritech machines, Create's
  mixer and basin, and the blaze burner.
- Material pipes, tanks and pumps → Create's.
- Material cogwheels, casings and steel mechanism → Create's and Alloyed's.
- Guns, tools, explosives and armor (26) → Tinkers and Create Big Cannons.
- Asphalt → `createdieselgenerators:asphalt_block`.
- Synthetic leather and string → vanilla leather and string.
- Bauxite, galena and lignite → ChemLib aluminium (Act 9), lead ore, vanilla coal.
- Lithium ore → spodumene (Act 8); brine (#946) waits on a call.
- Merged into ChemLib: TFMG lead, nickel, aluminium and lithium ingots, nuggets, blocks and sheets.
- Steel and steel decor → Alloyed.
- Constantan → electrum.
- Nickel ore → Oritech's.
- Plastic → Oritech's.
- Silicon → AE2's.

**Create Metallurgy** (all of it):

- The foundry, ladle and casting → the Tinkers smeltery and foundry, with the Create mixer as the Create tier.
- Steel → Alloyed. Coke → TFMG. Dusts and tungsten → ChemLib. Slag → IE's (1 Dec, below; it was TFMG's). Refractory → TFMG fireclay and bricks.
  Graphite → Pantographs.
- Light bulbs → the light bulb addon.
- Wolframite → tungsten as Act 9 hangar loot.

**Alloyed:**

- Steel tools and armor (16) → Tinkers.
- The Alloy Forge → the heated mixer.

**Broken Bad (both jars) and Mad Lab** (all of it):

- Reagents → ChemLib compounds.
- Effects → Exile Core flasks (#34).
- Plants → Core alchemy.
- Bell → vanilla bell.

**Chromatic Return** (all of it) → Create's refined radiance and shadow steel, and Tinkers gear.

**Better Material:**

- Material scrap and auto tuff are cut.
- Its override of `create:crushing/tuff` goes back to Create's own recipe. That is a request to create-core, below.

**Ore Excavation:** cut 2026-11-30 (#1043, IE call 3): IE's excavator is the one vein system. The notes below are
history.

- Diamond and netherite drills → the steel drill.
- Raw diamond and raw redstone → their ores.
- Raw emerald: no replacement (emeralds are out).
- Veins for coal, gold, nether gold, redstone, lapis, glowstone, quartz, diamond, hardened diamond, emerald and
  netherite → their finite ores. These were removed.

**Alex's Caves uranium** (the depths family's merges, `families/depths.md` § "One uranium"; recorded here for #621):

- `alexscaves:uranium` → `oritech:raw_uranium`; `uranium_shard` → `chemlib:uranium_nugget`; `block_of_uranium` →
  `chemlib:uranium_metal_block`. Six recipes off (the shard and raw loop, the raw block pair, ore-to-raw smelting).
- `alexscaves:radrock_uranium_ore` is the Toxic Caves' uranium deposit at Act 8, a `hook` on the Act 8 mining tier
  (`mechanic:tconstruct:mining_tier_8`): it joins that tier's tag once the tier exists.

## Hooks (each can become an issue)

1. **Chemist's Chart (#34).**
   - What: a Core wall chart replaces `chemlib:periodic_table`. It shows the 32 kept elements, and the 34 compounds as
     formula tooltips.
   - Why: ChemLib's 800 items are hidden. The Chart is the one place chemistry is read.
   - Where: exile_core client and items. The element list is in this file (Act ladder) and in `ledger/materials.csv`
     (rows noted "Chemist's Chart").
   - Done when: the chart lists those ids by act, and the periodic_table row in this family's ledger moves to `hide`.
2. **Element-isolated firsts for Arcana XP (#34).**
   - What: the first time a player obtains each Chart element's canonical material (the ingot, dust or item in the
     Canonical table, since ChemLib's own element items are hidden in wave 3), they get Arcana XP. The ledger rows carry `skill=arcana`
     and the act level.
   - Where: Core skill events, read from `exile_core/progression/materials.json`.
   - Done when: each element gives XP once per player.
3. **Chemistry fluids and sulfuric acid (#86).**
   - What: one production line for sulfuric acid (SO2 → SO3 → H2SO4), hydrogen and ethylene. It replaces TFMG's cut
     vat and distillation.
   - Where: Core recipes or Create mixing with ChemLib fluids.
   - Done when: ChemLib's sulfuric acid, hydrogen and ethylene buckets each have one recipe.
4. **Slag from the Reduce step (#86).**
   - What: slag is `immersiveengineering:slag` (`#c:slag`), which IE's blast furnace gives today (Act 4). TFMG's
     slag, slag block and slag bricks had no source since TFMG's blast furnace was cut, and are merged or cut for
     IE's (1 Dec, "Loose ends" below). If the Core ore Reduce step gives slag, it gives `#c:slag`.
   - Done when: the Reduce step (if built) gives `#c:slag`. Slag, slag bricks, slag glass and slag gravel are
     already obtainable from the blast furnace.
5. **Vulcanized rubber (#54).**
   - What: `tfmg:rubber_sheet` (the `c:ingots/rubber` item) is made from latex and sulfur. Its oil recipe is removed.
   - Done when: the sheet has one non-oil recipe. Create belts (create-core) and tires (vehicles) depend on it.
6. **Tin ore.**
   - What: no jar in the pack has a tin ore block or raw tin. Bronze at Act 3 needs tin. Interim (R9): sand milled at
     the millstone gives 12% cassiterite (`chemlib:tin_oxide_dust`), smelted to `chemlib:tin_ingot` (Act 1). The ledger
     rows are `recipe:chemlib:milling/cassiterite_from_sand` and `mechanic:tin_ore`. Remove the interim once a real ore
     lands (#7).
   - Where: either Core adds `exile_core:tin_ore` and raw tin, or the ore pack places one. Cassiterite is SnO2, which
     matches `chemlib:tin_oxide`.
   - Done when: `#c:ores/tin` has a placed member and the sand milling recipe is removed.
   - **Done (#7):** Exile Wilderness's tin stone (`exile_wilderness:cassiterite_ore`, in `#c:ores/tin`) is placed by
     the ore pack's `tin` row (stone, -16 to 80); it breaks into `chemlib:tin_oxide_dust`, smelted to tin. The sand
     milling recipe is deleted and its row cut.
7. **Lithium from brine.**
   - What: an evaporation step from brine or salt water to `chemlib:lithium_dust`.
   - Where: a Core or Create recipe; late-tech's evaporation tower if it has one.
   - Done when: lithium has one source.
   - State (30 Nov 2026, #946): lithium has one source, CelesTech spodumene (exile-ores, Act 8) crushed to lithium
     dust; no brine exists in the pack. A brine route would be a second recipe for the same output (rule 1), so it
     waits on Ian's call: brine replaces spodumene, comes earlier as its own act's route, or is dropped.
8. **Sulfur from roasting.**
   - What: roasting sulfide ores (pyrite `iron_disulfide`, galena `lead_sulfide`, `zinc_sulfide`) gives sulfur dioxide
     and then sulfur. It replaces TFMG's sulfur deposits once world generation drops them.
   - Done when: roasting has one recipe per sulfide.
   - State (30 Nov 2026, #947): no roasting machine exists yet (#266 closed on yields; the Oritech roast step was never
     added). The roast line, its SO2 and the sulfur it frees are tracked in #795. Until then sulfur comes from TFMG's
     deposit (Act 1) and fumaroles (Act 5); the sulfide dusts stay hidden with no source.
   - State (9 Dec 2026, #794, #795): two roasts now exist. The Chemist's roasting hearth (Act 0) roasts pyrite to
     sulfur and iron oxide; the Oritech refinery (Act 7) roasts iron, copper and nickel concentrate to their oxides and
     a bucket of sulphur dioxide, which an air scrubber turns into four sulphuric acid (an item drain pours each as
     250 mB of Oritech's acid, so a roast feeds one leach). ChemLib's sulfide dusts stay hidden: the pack's pyrite is
     Exile Core's cube. TFMG's sulfur deposit stays in world generation (DESIGN-CALLS "Oritech roast and the
     scrubber's acid").

9. **Register Resonium, Starglass and Shardglass (R9).**
   - What: Core registers `exile_core:resonium_salts`, `exile_core:starglass` and `exile_core:shardglass`.
   - Why: the tags `c:dusts/resonium`, `c:gems/resonium`, `c:gems/starglass` and `c:gems/shardglass` hold stand-ins
     (amethyst shard, glass, tinted glass) until then.
   - Where: exile_core items, then the four tag files under `datapacks/exile-progression/data/c/tags/item/`.
   - Done when: the items exist, the stand-ins are removed from the tags, and the three `mechanic:*_standin` rows are
     dropped.

## Requests to other families

- **world generation:**
  - Add rows to `ore_table.json` for lead (`tfmg:lead_ore` and the deepslate variant, Act 2) and sulfur
    (`tfmg:sulfur`, Act 1). Then set `lead_ore` and `sulfur` false in `pack/config/tfmg-common.toml`, or ask me to.
  - Add a tin ore (hook 6).
  - Nickel, platinum and uranium are Oritech's blocks.
  - Titanium is rocketnautics' block, at Act 9.
- **create-core** (paths in the `create/` namespace; I did not write them, and the folder was regenerated):
  - Disable the 12 Create Metallurgy recipes in Create's namespace with `neoforge:false`:
    - `create:crushing/wolframite_ore`
    - `create:milling/crushed_raw_{copper,gold,iron,tungsten,zinc}`
    - `create:pressing/graphite`
    - `create:splashing/dirty_{copper,gold,iron,tungsten,zinc}_dust`
  - Restore `create:crushing/tuff` and `create:crushing/tuff_recycling` to Create's own JSON. Better Material, Better
    Motors and Crafts & Additions all override them.
  - Bronze and steel unify, as the canonical table shows. Biosteel is out of the steel tag.
  - The limesand recipe is TFMG's crushing-wheel one and is kept.
- **vanilla:**
  - Disable `minecraft:netherite_drill_smithing`. Ore Excavation ships it in the minecraft namespace, and its drill is
    cut.
- **create-power:**
  - TFMG's electricity and engines are cut, as you asked.
  - Cut Diesel Generators' cement and concrete buckets in favour of TFMG's concrete.
  - Asphalt is Diesel's.
  - The tags you need are filled: `#c:ingots/bronze`, `#c:plates/{bronze,steel,nickel,lead,platinum,plastic}` and
    `#c:ingots/platinum`.
- **vehicles:**
  - With TFMG's casting and vat cut, check that `createbigcannons:compacting/forge_*` still works. TFMG's jar disables
    some of those.
  - Graphite is `pantographsandwires:graphite_ingot`. Nethersteel stays CBC's Act 5 alloy. `#c:ingots/rubber` is the
    vulcanized rubber tag.
- **gear:**
  - Tinkers rows for cast iron (Act 1), lead (2), bronze (3), steel (4), using the same Fe+C and 3Cu:Sn ratios.
  - Decide whether refined radiance and shadow steel are Tinkers materials.
  - `#c:ingots/knightmetal` resolves to Twilight's.
- **late-tech:**
  - Celestech's ids are tagged.
  - Give ilmenite and spodumene a Create crush step. That is your namespace or create-core's.
  - Fluxite merges into fluix.
  - Oritech biosteel is ignored by AU, as its own alloy.
  - Prometheum is `oritech:prometheum_ingot`, not ChemLib's promethium element.
- **nature and storage:**
  - `#c:wax` exists.
  - No items for shardglass, starglass or resonium exist in any jar. Name the items, or the Core ids, and I will add
    `#c:gems/shardglass`, `#c:gems/starglass`, `#c:gems/resonium` and `#c:dusts/resonium`.
  - Silicon is AE2's. There is no quartz-plus-carbon recipe here, so ExtendedAE's quartz blend smelting stays.
- **twilight:**
  - `twilightforest:wrought_iron_bar` stays its own item (`c:ingots/wrought_iron`), with no new source. If the
    candelabra and fence need one, add an Act 5 recipe from iron in the twilightforest namespace.
- **magic:**
  - These tags resolve: `#c:ingots/silver`, `#c:ingots/electrum`, `#c:ingots/cobalt`, `#c:ingots/platinum` and
    `#c:plates/brass`. `#c:gems/lapis`, `#c:dyes/black` and `#c:ender_pearls` are NeoForge built-ins.
  - Pyrium stays an Iron's Spellbooks item. It does not merge.
- **decor:**
  - `createdeco:zinc_sheet` and `createdeco:netherite_nugget` were already tagged.
  - Create Deco's industrial iron ingot, nugget and sheet fold into cast iron by AU tag substitution. Create's
    industrial iron block stays.
- **quark:**
  - `create:limestone` is in `#c:stones`.
  - The Quark bookshelves are in `#c:bookshelves`.
  - Lye (`#c:dusts/potassium_hydroxide`, ChemLib) from wood ash is a recipe for Core or Supplementaries' namespace. It
    is not one of my mods.

## Design calls

1. **Foundry overlap.**
   - Options:
     - (a) Tinkers smeltery and foundry plus the Create mixer as its Create tier.
     - (b) Create Metallurgy's foundry as the Create tier.
     - (c) Both.
   - Recommend (a): Metallurgy repeats both the melt-cast verb and the mixer's alloying, and brings a third steel and
     coke.
   - Default applied: Create Metallurgy cut wholesale.
2. **TFMG's scope.**
   - Options:
     - (a) Keep only concrete, coke, refractory, cast iron, lead, metal decor and smokestacks; cut oil, refining,
       engines, electricity and guns.
     - (b) Also keep the pumpjack and distillation tower as the Act 7 Create-tier oil line.
   - Recommend (a): Oritech owns oil at Act 7, Diesel owns engines, and Crafts & Additions owns electricity. (b) is the
     alternative if the Oritech fork drops oil.
   - Default applied: (a).
3. **Broken Bad and Mad Lab.**
   - Options:
     - (a) Cut every item and recipe, and drop both jars.
     - (b) Keep the reagents.
   - Recommend (a): ChemLib plus the Core flasks cover chemistry and effects.
   - Default applied: everything cut and every recipe removed.
   - The createbb jars: **4.1.0 survives** if either mod is kept, since Mad Lab is built for it. Remove 1.1.3 in either
     case.
4. **Chromatic Return.**
   - Options:
     - (a) Keep only refined radiance (Act 7) and shadow steel (Act 8), as Create's own items, made in the mixer.
     - (b) Cut entirely.
   - Recommend (a): they give Create's decor casings an act.
   - Default applied: (a).
5. **Aluminium act.**
   - Options:
     - (a) Act 9, from space ores.
     - (b) Act 5, from bauxite.
   - Recommend (a): the material table has no Earth bauxite, and the bauxite family is cut.
   - Default applied: Act 9.
6. **Cobalt ingot.** Superseded in wave 3: Tinkers' cobalt is the one cobalt (see Wave 3).
   - Options:
     - (a) ChemLib's, by the one-element rule.
     - (b) Tinkers'.
   - Recommend (a). Tinkers recipes are unified by AU either way.
   - Default applied: ChemLib's ingot, with the ore and raw from Tinkers.
7. **Industrial iron.**
   - Options:
     - (a) Fold it into cast iron.
     - (b) Keep it separate.
   - Recommend (a): both are "iron, worked", and two would need two recipes.
   - Default applied: (a), by tag substitution.

## Wave 2

**Holes.** `check_holes.py --family materials` went from 307 cut-made and 185 cut-used to 0.
- Most were false positives. The default `tfmg:*` cut glob matched kept TFMG items, and the checker doesn't apply the
  ledger's later-rows-win rule. The generator now expands each cut glob that later rows override into the ids it still
  wins.
- The real holes were fixed:
  - TFMG's 6 `createbigcannons:melting` recipes are disabled. They have a mod_loaded condition, which the first-pass
    generator skipped.
  - `tfmg:crafting/materials/concrete_hose` is disabled.
  - TFMG's 4 lead and nickel ore crushing recipes no longer give `create:experience_nugget` (R7).

**R9 tags.** Nature's recipes follow these exact names.
- `c:ingots/scorchsteel` and `c:ingots/bellbronze` hold the Frontier ingots.
- The other three hold the planned Core id (`required: false`) plus one stand-in. Each stand-in is a `hook` row
  (`mechanic:<name>_standin`). Remove the stand-in when Core registers the item.

| Tag | Planned id | Stand-in | Act |
| --- | --- | --- | --- |
| `c:dusts/resonium`, `c:gems/resonium` | `exile_core:resonium_salts` | `minecraft:amethyst_shard` | 3 |
| `c:gems/starglass` | `exile_core:starglass` | `minecraft:glass` | 1 |
| `c:gems/shardglass` | `exile_core:shardglass` | `minecraft:tinted_glass` | 2 |

**Interim tin (R9).** This was hook 6; cut once tin stone was placed (#7). All new recipes are in the `chemlib` namespace.

**Requests done in wave 2:**
- `c:asphalt` (Diesel's asphalt block, for create-power).
- `c:flours/nut` (Garnished's nut flour, for food).
- One salt: `c:salt` (Garnished's salt compound) is substituted into `c:dusts/salt`, so ChemLib NaCl is the one salt.
  There is a new Act 1 source, `chemlib:mixing/salt_from_water` (heated mixer). Water is infinite, so this salt
  source is infinite from Act 1, an exception to "nothing infinite before Act 7".
- Lye from ash: `chemlib:mixing/lye_from_ash` (2 `c:dusts/ash` + 250 mB water gives KOH, Act 1), for quark.
- Create crush steps for ilmenite and spodumene (Act 8): `chemlib:crushing/ilmenite` and `chemlib:crushing/spodumene`.
  A new tag, `c:dusts/ilmenite`, holds Celestech's ilmenite dust; Celestech's own arc furnace needs it.
- Canonical forms for late-tech's metals: invar, titanium alloy, solar alloy and iridium alloy are Celestech's only.
  Titanium and lithium are ChemLib's (canonical table).
- Sky steel and sky bronze stay MEGA's own Act 8 alloys (storage).

**Declined:**
- Create's `crushed_raw_*` washing recipes (create-core's request) are in the `create` namespace. AU already rewrites
  their outputs to the canonical nugget, so nothing is needed there.
- Brass 2:1 mixing is in the `create` namespace too, so it is create-core's.
- One plant oil is food's and create-power's call. Neither of the oils is in a materials namespace.
- Corundum gets no row: nothing in the pack uses alumina.

**Generator:** `tools/progression/generators/materials/gen.py` (ledger and recipes) and `tags.py` (c: tags). The AU
config files were written once by hand from the installed defaults.

## Wave 3: consolidation

`consolidate.py` listed 39 look-alikes and 8 chains. Each line, and everything found beyond the script, is now merged,
cut, folded or kept with a reason. A re-run leaves 19 look-alikes and 6 chains, all explained below.

**One ChemLib form per job: 132 ids hidden.**
- ChemLib is a library: none of its element or compound items has a recipe in this pack.
- `tools/progression/generators/materials/chem_sources.py` finds every ChemLib id that something in the pack makes,
  directly or through a sibling that Almost Unified (AU) folds into it. ChemLib's own nugget, ingot and block
  conversions don't count; they are circular.
- Only those 49 forms stay: the metals' ingots, nuggets, blocks and plates, a few dusts, and the salt, lye, saltpeter
  and cassiterite dusts.
- The 67 Chart element and compound items are hidden. Each has `replaced_by` set to its canonical material. The
  Chemist's Chart (#34) shows them by formula, and hook 2 now keys on the canonical material.
- Dusts with no source are hidden too, for example calcium, cobalt and lead dust. Tinkers melting recipes for them
  stay, but they can never run.
- Cadmium and chromium count as made only through Tinkers' casting into tags, and nothing in the pack makes
  their molten metals. They stay hidden. Osmium was hidden the same way until Ian gave it ingots (2026-12-01, #1494):
  washing crushed raw platinum now gives a 1 in 4 osmium nugget, and its ingot, nugget and block are kept at Act 8.
- Gunpowder needed `c:dusts/sulfur`. `tfmg:crushing/sulfur` now gives 1 `chemlib:sulfur_dust`, plus 50% for a second.

**Merges (9 new):**
- ChemLib's cobalt ingot, nugget and block merge into Tinkers' cobalt. Tinkers is the smeltery metal and has the ore
  and the tool material. create-core asked for one cobalt so trains can't open early. AU overrides
  `c:{ingots,nuggets,storage_blocks}/cobalt` → tconstruct.
- `chemlib:ethanol_bucket` → `createdieselgenerators:ethanol_bucket`.
- `chemlib:sulfuric_acid_bucket` → `oritech:still_sulfuric_acid_bucket`.
- `chemlib:silicon` → `ae2:silicon`, for storage: one silicon, AE2's.
- Merges whose target this family hides now point at the visible end of the chain:
  - Metallurgy's tungsten dust → `chemlib:tungsten_ingot`.
  - Metallurgy's zinc dust → `create:zinc_ingot`.
  - TFMG's lithium nugget and block → `chemlib:lithium_ingot`.

**Cuts and folds (18):**
- The 16 dyed liquid concretes are cut. TFMG's own "8 set concrete + dye" crafting is the one dyeing route, and my
  wave 1 mixer recipes are deleted. This answers vanilla's question: it was a second route.
- The `tfmg:cinderblock` and `tfmg:cinderflourblock` items are folded away. They were one-use steps with no verb.
  Each block recipe now takes concrete or cinder flour directly (6 + 2 rebar + liquid concrete or a nether wart block
  makes 8).

**Kept, with the reason:**
- **TFMG concrete against vanilla concrete (16 colours):** different jobs. TFMG's is poured, reinforced structural
  concrete; vanilla's is powder decor. My earlier request to vanilla is withdrawn.
- **Steel ingot (Alloyed, Oritech biosteel, Tinkers):** Alloyed wins. Gear merged Tinkers' steel into it.
  late-tech merges `oritech:biosteel_ingot` into steel in its own ledger. Here it stays out of `c:ingots/steel` and
  on AU's ignore list, so AU doesn't fold it a second time.
- **Name-only look-alikes:** `tfmg:sulfur` is the mined deposit block, while ChemLib's sulfur is the hidden element.
  `minecraft:lead` (the leash) and `chemlib:water` are name clashes only.
- **Diamond & Factory.** Drain ice for 100 mB apiece. The drain and bucket can handle the fluid in Act 1,
  before it has a use. Five nickel ingots make four blanks in Act 7. Fill each with 250 mB at a spout.
  Split freeze ingots between crushing wheels and the Exile blast furnace. Polish the quartz with sandpaper.
  Superheat two polished quartz, two powder and one diamond. The mixer returns two freeze ingots and
  two diamonds. Keep one diamond in circulation and send the other to the workshop. The Act 9 farm
  instead takes four diamonds and four pure grist at the altar, then nine diamond grist per diamond.
- **Fireproof brick:** follows vanilla's clay-ball-to-brick-to-bricks pattern.
- **Slag:** IE's blast furnace's byproduct (hook 4), and its reuse in concrete is a verb (TFMG's concrete mixture
  takes `#c:slag`).

**Who survives (confirming the coordinator's list):**
- Alloyed steel, Create's copper nugget and Tinkers' netherite nugget. The netherite nugget follows AU priority:
  tconstruct before createdeco.
- ChemLib's zinc and iridium plates. Create has no zinc or andesite sheet, so ChemLib's zinc plate and Create Deco's
  andesite sheet are the survivors; Create's own items cannot win. This answers create-core's question.
- Create Deco's andesite sheet, and Crafts & Additions' biomass block.

**Tags (late-tech's request):**
- `celestech:iridium_plate` is removed from `c:plates/iridium`; ChemLib's plate is the survivor.
- New fluid tag `c:sulfuric_acid` (`data/c/tags/fluid/sulfuric_acid.json`, beside the auditor's `experience.json`):
  `chemlib:sulfuric_acid` and its flowing form, both `required: false`. Oritech's and TFMG's jars already fill it.

**Requests (wave 3):**
- **create-core:** set `create:refined_radiance`, `create:shadow_steel` and `create:chromatic_compound` back to keep:
  Act 7, 8 and 4, made by the rewritten Chromatic Return mixer recipes.
  - Also set back to keep the radiance and shadow casings, whose Create recipes use them.
  - AU already picks Create's copies. Chromatic Return's own three items merge into them.
  - Until you change those rows, `check_merges.py` reports these three chains. The other way round would make the
    Chromatic Return jar required for Create's own items.
- **late-tech:**
  - Merge `celestech:iridium_plate` → `chemlib:iridium_plate`.
  - Merge Celestech's steel, nickel and titanium plates, and its metal dusts, into the canonical table's items.
  - Merge `oritech:steel_ingot` and `steel_block` → Alloyed's, and Oritech's metal dusts → ChemLib's.
  - Merge `oritech:biomass` block → `createaddition`'s.
- **decor:**
  - Merge `createdeco:zinc_sheet` → `chemlib:zinc_plate`.
  - Merge `createdeco:netherite_nugget` → `tconstruct:netherite_nugget`.
  - Merge `createcasing:zinc_sheet` and `createcasing` andesite sheet → `chemlib:zinc_plate` and
    `createdeco:andesite_sheet`.
- **create-power:**
  - Merge `createaddition:zinc_sheet` and `powergrid:zinc_sheet` → `chemlib:zinc_plate`.
  - Merge the light bulb addon's `steel_door` → `alloyed:steel_door`.

## Wave 3b: frameworks

1. **`tfmg:concrete_hose`** was kept by the later `tfmg:*concrete*` glob. The generator now moves any exact-id row that
   a later glob would override to after that glob. The concrete hose is the only id whose outcome changed: it is now
   cut.
2. **Argon: declined.** Nothing in the pack makes `chemlib:argon`. CelesTech's air intake and gas centrifuge make
   `celestech:argon` in code, so CelesTech's argon is the one argon. ChemLib's argon stays hidden, and I removed it
   from `c:argon` and `c:gaseous`.
3. **ChemLib's fluid ids.** ChemLib's `FluidRegistry` (on GitHub, branch 1.21.1) registers:
   - the source fluid as `chemlib:<name>_fluid`;
   - the flowing fluid as `chemlib:<name>_flowing`;
   - the liquid block as `chemlib:<name>`;
   - the bucket as `chemlib:<name>_bucket`.

   So every `chemlib:<name>` entry in `data/c/tags/fluid/` named the block, not the fluid. I corrected 26 entries in
   16 files to `_fluid`, including sulfuric acid. Late-tech's hook 13 should use `chemlib:sulfuric_acid_fluid`.
4. **Fan dyeing.** Added the bulk route of the colour framework for TFMG's 9 colour sets:
   - The sets: concrete, rebar concrete and their slabs, stairs and walls, plus caution blocks.
   - 144 `garnished:<colour>_dye_blowing` recipes. Each takes any colour of its set, through the tags
     `tfmg:dyeable/<set>`.
   - 8 `create:splashing` recipes from `tfmg:dyed/<set>` back to the undyed base. The caution blocks have no base, so
     they get none.
   - Ledger rows: `recipe:tfmg:dye_blowing/*` and `recipe:tfmg:splashing/undye/*`.
5. **Merge requests from wave 3.** Late-tech, create-power, decor and create-core have done all of them except one.
   Still open for late-tech: `celestech:iridium_plate` (kept) should merge into `chemlib:iridium_plate`. It is already
   out of `c:plates/iridium`.

## Unverified

- The AU configs were written by hand against the 1.4.2 defaults. No game run has confirmed them. The AU log, with
  `log_invalid_tags`, should be checked on the first launch.
- NeoForge tag `remove` (biosteel) is supported on 1.21.1 but was not tested in game.

## Loose ends of the tightening pass (2026-12-01, #1403)

The look-alike review of this family's lists (`consolidate.py`), checked against Almost Unified's own log of the
1 Dec boot (`pack-run/client-test/logs/almostunified/almostunified.log`), which says what AU hides and unifies.

- **One slag, IE's.** `tfmg:slag` and `tfmg:slag_bricks` merge into `immersiveengineering:slag` and `slag_brick`;
  `tfmg:slag_block` is cut (never made). TFMG's concrete mixture from slag takes `#c:slag`.
- **One cinder block, Alex's Caves'.** `tfmg:cinder_block` merges into `alexscaves:cinder_block` (the same block, with
  a slab, stairs and wall; any concrete makes its cinder bricks). The cinderflour block stays.
- **Four canonical forms were hidden as "no source" and are made today**: ChemLib's aluminium, lead and silver dust
  (Oritech's IE-compat grinder, pulverizer and refinery recipes make IE's grit, and AU folds it into ChemLib's) and
  its platinum plate (Create Propulsion's press). They are `keep` again. `chem_sources.py` did not see them because
  the recipes came live with IE.
- **One aluminium wire, TFMG's item.** AU's priority picks `tfmg:aluminum_wire` over IE's, so IE's three wire recipes
  give it and IE's HV wire coil takes it; its row is `keep` (Act 9). The rest of TFMG's electric content stays cut.
- **Dust follows the mill.** Steel and bronze grind to the workshop dusts. Electrum has no active dust.
  Existing workshop tin and zinc dust stacks still belong to their material tags. Milling gives the ChemLib stacks.
- **`c:` tags.** TFMG's cut lithium ore and raw lithium leave `c:ores/lithium` and `c:raw_materials/lithium`: AU
  preferred them over CelesTech's spodumene, hid the spodumene, turned its ore's drop into `tfmg:raw_lithium` and
  removed the pack's own `exile_ores:spodumene` feature from world generation. The waxed bronze block leaves
  `c:storage_blocks/bronze`: AU read it as a second bronze block, hid it and made its recipe and its drop a plain
  bronze block (the cost: a waxed block is scraped before it unpacks to ingots).
- **Left for `pack/config/almostunified`** (not this pass's to edit): `c:silicon` needs a priority override to `ae2`
  (AU picks `tfmg:silicon_ingot` today and hides AE2's silicon, the opposite of the table above).
