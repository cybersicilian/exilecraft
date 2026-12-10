# Twilight family: The Twilight Forest (`twilightforest` 4.8.3345)

Auditor pass, 29 Nov 2026. Ledger: `ledger/twilight.csv` (519 rows after wave 2; `build.py --check --coverage twilight`: 0 errors, every
one of the mod's 1115 item and block ids covered).

## What was checked

- All 1115 item/block ids, 79 entities, 21 structures, 553 recipes, 634 loot tables (125 non-block ones read entry by entry; the
  509 block tables drop only TF blocks or vanilla sticks, candles and heads), 309 worldgen files, the 9 biome restrictions
  and the progression advancements.
- The restriction, stalactite and advancement JSON is not in the content index (it stores names only). I read it from TF's
  `1.21.1` branch on GitHub (`src/generated/resources`), which matches 4.8. I also read `Restriction.java` and `PlayerHelper.java`
  there, because the gate design depends on how the lock checks its advancements.
- Neo Tinkers' index: materials `tconstruct:ironwood`, `steeleaf`, `knightmetal`, `fiery` (and `dragon_scale`, which is
  vanilla's) exist, with melting, casting and part recipes keyed to `c:ingots/<metal>`. Tinkers also has its own
  `tconstruct:knightmetal_ingot`, nugget, shard and cluster (ender geode, End).

## The act ladder

| Act | Level band | TF rung | Lock (TF's own, plus ours) | What it opens in our tech |
| --- | --- | --- | --- | --- |
| 0 | 1 | Nothing in the dimension. Overworld-craftable TF pieces: drying racks and banisters for every vanilla wood, hollow logs, TF stone decor, jerky | none | The drying rack (Act 0 camp station) |
| 4 | 22-30 | Portal; TF surface (hollow hills, hedge maze, quest grove, camps, ruins); **Naga**; **Lich** | Portal: Foundry Keeper slain (`twilightforest:exile/keeper_slain`), and a **Scorchsteel ingot** tossed into the flower-ringed pool (was diamond, which is Act 6) | Ironwood and steeleaf (Tinkers materials); naga scale; exanimate essence |
| 5 | 30-38 | Swamp: Labyrinth, **Minoshroom**; fire swamp: **Hydra**; dark forest: Knight Stronghold, **Knight Phantoms** | Lich (TF) for swamp and dark forest; the stroganoff for the fire swamp | Knightmetal (Tinkers), fiery (Tinkers, cast at Blazing heat from Hydra blood) |
| 6 | 38-46 | Dark forest centre: Dark Tower, **Ur-Ghast**; snowy forest: **Alpha Yeti**; glacier: Aurora Palace, **Snow Queen** | TF chain **plus the Warden slain** (`exile/warden_slain`) | Carminite (arctic and alpha yeti fur cut in wave 3: yetis drop leather) |
| 7 | 46-55 | Highlands (troll caves, Lamp of Cinders), thornlands, final plateau, final castle; giants | Hydra, Ur-Ghast and Snow Queen (TF) **plus the Wither slain or a Nether Star held** (`exile/wither_slain`) | Giant blocks, uberous soil, magic beans; the end of TF's ladder (4.8 has no final boss) |

Bosses: Naga 26, Lich 30, Minoshroom 32, Hydra 36, Knight Phantoms 36, Alpha Yeti 40, Ur-Ghast 42, Snow Queen 46.

## What the data pack changes (`datapacks/exile-progression/data/twilightforest/`, 244 files after wave 3)

- **Portal and locks.** `tags/item/portal/activator.json` (replace: Scorchsteel). `advancement/exile/`: `keeper_slain`, `warden_slain`,
  `wither_slain`, and five composite gates (`gate_act6_lich`, `gate_act6_knights`, `gate_act6_yeti`, `gate_act7_merge`,
  `gate_act7_troll`), with no display, so they are hidden. `twilight/restrictions/` overrides `snowy_forest`, `dark_forest_center`, `glacier`, `highlands`,
  `thornlands` and `final_plateau` to need those composites. TF's own `PlayerHelper.playerHasRequiredAdvancements` returns
  on the first entry of the list (a bug), so each restriction lists exactly one composite advancement, which uses `minecraft:tick` with
  an advancements predicate, as TF's own do.
- **World generation.** `neoforge/biome_modifier/remove_tf_ores.json` removes TF's vanilla-style ore placement (coal to diamond in
  every TF biome) and the iron, gold, copper and essence oreberry bushes from all 22 TF biomes: there is one ore table.
  `twilight/stalactites/large_hollow_hill.json` drops the diamond and emerald stalactites. Iron, coal, copper, glowstone,
  gold, redstone and lapis stalactites stay, as finite treasure inside hollow hills.
- **Recipes (81 files).** Removed: all 57 `equipment/*` gear recipes, including the scepter repairs and the crafting-grid `fiery_ingot_crafting`
  (the Tinkers cast is the one way to make it), the uncrafting table, the charm upgrades, the copper nugget pair, the six oreberry
  smelting and blasting recipes, rope, the carminite reactor, and eight XP-bottle auto-repair traveller's gear modifiers. Rewritten:
  `material/raw_ironwood` (to `#c:raw_materials/iron`) and `mason_jar` (to `#c:glass_blocks/colorless`).
- **Loot (41 tables).** Every vanilla and TF tool, weapon and armor piece is gone, and so are XP bottles, potions, brewing stands,
  charms, uncrafting tables, ore magnets and ender chests. Emeralds became coins at 100 copper an emerald, and diamonds in
  Act 4-5 tables became coins too. Knight Phantoms drop 1-2 armor shard clusters each instead of gear. Giants drop giant cobblestone or obsidian, and the
  mazebreaker jackpot gives a steeleaf block. Helmet crabs lose their armor shards, so knightmetal stays in the stronghold.

## Configs

`pack/config/twilightforest-common.toml`: `multiplayerFightAdjuster=MORE_LOOT_AND_HEALTH`,
`portalUnlockedByAdvancement=twilightforest:exile/keeper_slain`, `disableUncraftingTable=true`, and all four `*CoreRange=0`.
Portals stay Overworld-only (the default), and TF has no way into the Nether or End.

## Core data

`exile/foods/twilightforest.json` (32 foods: berries, jerkies as preserved, venison, meef, stroganoff with warm_belly, hydra chop);
`exile/furniture/twilightforest.json` (boss trophies 6-12 by act, drying racks as kitchen counters, skull candles, jars, moon
dial, candelabra); `exile/skill_xp/twilightforest.json` (Mining: liveroot, deadrock, trollsteinn).

## Cuts (full list in the ledger and cuts.md)

| Cut | Replaced by |
| --- | --- |
| All TF gear: ironwood, steeleaf, knightmetal, fiery, arctic, yeti, phantom, naga armor and tools; ice, ender, triple and seeker bows; ice and glass swords; giant sword and pickaxe; mazebreaker; minotaur axes; block and chain; knightmetal shield and ring; cube of annihilation | Tinkers (ironwood, steeleaf, knightmetal, fiery materials; naga scale stays as a trim material) |
| The four Lich scepters | Iron's Spells (Magic Missile, Blood Siphon, Raise Dead, Fortify) |
| Charms of keeping, keepsake caskets | `gravestone:gravestone` |
| Charms of life | `minecraft:totem_of_undying` (design call) |
| Brittle and greater potion flasks | `exile_core:flask` |
| Uncrafting table | Create crushing and Tinkers recycling |
| Ore magnet | Create mechanical drill |
| Oreberry bushes and berries | `datapacks/exile-ores` |
| TF rope | `supplementaries:rope` |
| Carminite reactor (recipe) | none needed (stays as a Dark Tower hazard) |
| TF copper nugget (merge) | `#c:nuggets/copper` |

## Magic trees: done one way?

None of the four passes, and all four are off by config. The trees stay as decor and their cores are inert logs.
- **Time:** it sped up every block in range for free, which is free power and speeds crops past the soil and climate model (rule 5).
- **Transformation:** it rewrites biomes, which breaks the climate layer and the Harmonizer, the one system that purifies Dissonance.
- **Mining:** it mines a 16-block sphere into the core with no power. That is finite, so it is not an Act 7 infinite, but it is a second way to automate mining beside Create drills and Ore Excavation.
- **Sorting:** it duplicates stockpiles, Create logistics and AE2.

## Woods: Every Compat gaps

TF ships full sets for all eight woods (twilight oak, canopy, TF mangrove, darkwood, time, trans, mine, sort): log, wood,
stripped, planks, stairs, slab, fence, gate, door, trapdoor, plate, button, sign, hanging sign, chest, trapped chest, boat,
chest boat, banister, drying rack, hollow log, leaves and sapling. It also adds banisters, drying racks and hollow logs to every
vanilla wood. Tags are complete (`c:stripped_logs`, `c:chests/wooden`, `c:fence_gates/wooden`, boats, planks), with these
gaps:
- **Darkwood is missing from `minecraft:logs_that_burn`.** Request to the vanilla family below.
- **Only canopy has a bookshelf, chiseled bookshelf and window.** Every Compat should give the other seven woods their
  bookshelves and windows (Create windows), FD cabinets, Handcrafted and Macaw's furniture, Quark ladders, posts and
  hedges, Supplementaries signposts and Chipped variants. Decor family: confirm that Every Compat's TF module is on.
- **TF trees are not Dynamic Trees** (there is no `dttwilightforest`), so TF wood is felled block by block (nature family).

## Hooks needed (each can become an issue)

1. **Bestiary entries for Twilight Forest mobs and bosses** (done, #961: 54 entries under `data/twilightforest/exile/bestiary`;
   the adherent has no natural spawn, the cubes are hidden and the plateau boss is a placeholder, so none of them gets a page)
   - What: give the 49 mob rows and 9 boss rows bestiary entries in Core's format, each with its level band.
   - Why: design rule "no mob without a bestiary entry".
   - Where: Exile Core #19 (bestiary); the rows are `mob:twilightforest:*` in `ledger/twilight.csv`.
   - Done when: every one of those rows has an entry.
2. **Scale Twilight Forest mobs to the act level bands** (done, #961: every mob row carries its act's band, 22-30 to 46-55)
   - What: TF mobs and bosses take the bands 22-55 through Core's monster scaling.
   - Why: TF's stats are tuned for vanilla diamond gear.
   - Where: Exile Core monster scaling.
   - Done when: a Naga fight at level 26 and a Snow Queen fight at 46 play right in a four-player test.
3. **Fold the Twilight Forest maps into the Ledger map**
   - What: the magic, maze and ore maps, and their foci, become layers or ingredients of the Ledger's drawn map.
   - Why: maps are one system.
   - Where: #19 (map); the hook rows in `twilight.csv`.
   - Done when: those rows change from `hook` to `cut` and the TF map recipes are removed.
4. **Replace the ore meter with the survey theodolite**
   - What: the Resonance theodolite (Exploration 50) counts ores, and then `twilightforest:ore_meter` is cut.
   - Why: one prospecting tool.
   - Where: #19 (survey tools).
   - Done when: the theodolite exists and the ore meter row is `cut`.
5. **Settle the traveller's gear** (done, #961)
   - Folded by design call 4: the six Curios accessories and the modifier mechanic are `cut`, so ledger_cuts removes
     every recipe that makes them (the gear's own and each `add_modifier_to_travellers_gear` recipe). Each row's
     replaced_by names where its verbs live: the Paraglider (glide), Botania's Cirrus Amulet (double jump), the roll
     (dodge, side step), Neo Vitae's frost sigil (water walk), Exile Core flasks (haste, night vision), the Stealth skill,
     Tinkers' slime boots (fall bounce). The hotbar swap and the goggles' item display are let go.
6. **Optional: magic tree cores at Act 7**
   - What: Core re-enables a core's function only for players past Act 7.
   - Why: TF's config is global, so it cannot gate by act.
   - Where: Exile Core, plus the `[Magic Trees]` keys in `twilightforest-common.toml`.
   - Done when: Ian asks for it, and a chosen core works only after Act 7.

## Wave 2 (29 Nov 2026)

- **Holes: 28 to 0.** `check_holes` counts every matching cut row, even when a later row keeps the id. So the per-material gear globs
  (`ironwood_*` and the rest), which had swallowed the ingots, blocks, furs and naga trophy and banner, are now one precise row per piece and tool.
  I disabled `relinquish_keepsakes`, because it uncrafts the cut casket. I also disabled the traveller's vest `arrow_magnetism_modifier`, because it needs the cut ore magnet;
  that one modifier is lost.
- **Quark (one hollow log per vanilla wood).** TF's ten vanilla-wood hollow logs are now `hide` (replaced by `quark:hollow_*`), and their
  stonecutting recipes are removed. TF structures still place them. TF-wood hollow logs stay as TF's. (Wave 3: the recipes now cut the vanilla log into Quark's hollow log instead of being off; see below.)
- **Materials (wrought iron).** `twilightforest:wrought_iron_bar` stays its own item. A new Act 5 recipe,
  `twilightforest:exile/wrought_iron_bar` (2 `#c:ingots/iron` + `#c:nuggets/cobalt` makes 2), means the candelabra and the wrought
  iron fence can be made. Both are now Act 5.
- **Nature (Dynamic Trees).** Recorded exception `mechanic:twilightforest:tree_felling`: no Dynamic Trees addon exists for TF on 1.21.1.
- **Magic.** The Lich's loot override has a new pool, `{"type":"minecraft:loot_table","value":"irons_spellbooks:entities/lich_scrolls"}`
  (magic's table), so the Lich drops Iron's scrolls in place of the cut scepters.
- **Gear.** Confirmed: ironwood, steeleaf, knightmetal and fiery stay Tinkers materials; nothing to change.
- **R4.** One rope: TF's rope was already cut, in favour of Supplementaries'.
- **R8.** The stonecutter rows stay as `minecraft:stonecutter` until the masonry table lands (#20).
- **Generators.** Saved in `tools/progression/generators/twilight/`: `gen_ledger.py`, `gen_loot.py`, `gen_recipes.py` and `gen_data.py`, with TF's
  upstream restriction and stalactite JSON in `upstream/`.

## Wave 3: consolidation (29 Nov 2026)

`consolidate/twilight.md` went from 31 lookalikes and 4 chains to 6 and 3, and every remaining line is explained below.
Counts: **48 merges** (31 TF mangrove ids, the 14 chests and trapped chests of the other seven woods, 3 maze slime items), **4 cuts** (arctic fur,
arctic fur block, alpha yeti fur, tannin), **1 fold** (tannin into treated leather) and **1 hide** (stronghold shield). 32 more recipes are off (123 in all),
13 are rewritten (the 11 hollow-log stonecutting recipes, treated leather, water walk), and 47 more loot tables are overridden (88 in all, 44 of them block drops).
The data pack now holds 244 files.

- **TF mangrove into vanilla mangrove (vanilla's request).** These are the log, wood, stripped log and wood, planks, stairs, slab, fence, gate, door, trapdoor,
  plate, button, the four signs, leaves, sapling (to the propagule), potted sapling, root (to `mangrove_roots`), boat, chest boat, chest and trapped chest.
  The banister and drying rack go to TF's own `vangrove_*`, and the four hollow logs to `quark:hollow_mangrove_log`. They have the same name and do the same job,
  so vanilla wins. TF's swamp trees still generate with the TF look, but every block drops the vanilla id. All `wood/mangrove_*` recipes and both boats are off.
- **Chests.** All 16 TF chests and trapped chests merge into `minecraft:chest` and `minecraft:trapped_chest`, the same ruling as Quark's
  variant chests. The 16 recipes are off and the blocks drop the vanilla chest. TF chest boats take `#c:chests/wooden`, so they still craft.
- **Maze slime into slime.** `maze_slime_ball` merges into `minecraft:slime_ball` (it was already `#c:slime_balls`), `maze_slime_block` into
  `minecraft:slime_block`, and `gelatinous_maze_slime_drop` into `gelatinous_slime_drop`. These recipes are off: the block, the drying, and three alternate routes to vanilla items
  (lead, sticky piston, magma cream). Maze slimes drop slime balls, and the water walk modifier takes `#c:slime_balls`.
- **Arctic fur and naga scale (gear's ask).** Arctic fur, its block and alpha yeti fur are **cut**. They fed only the cut armor, and the
  pack has no cold system that a fur lining would serve. Yetis and winter wolves drop leather, the Alpha Yeti 6 leather plus extra per player, and a placed
  fur block drops white wool. Naga scale is **kept** as a modifier input: it is a trim material (`#minecraft:trim_materials`), and Tinkers armor takes
  trims through `tconstruct:armor_trim_modifier`. Gear's hook 3 needs no new modifier from Twilight.
- **Chain folds.** Tannin is cut. Its ingredients (a water bottle, a twilight oak sapling, a root strand and twilight oak leaves) go straight into treated leather
  with `#c:leathers`, and it is gone from camp loot. Treated leather to tanned leather stays, because drying is a new verb. The magic map focus to magic map
  and maze map to ore map chains stay as hooks: they are cut whole when the Ledger's drawn map lands (Exile Core #19).
- **Vanilla's ask: `stronghold_shield`.** It is not a shield. It is the Knight Stronghold's unbreakable wall cover: it has no recipe and drops nothing.
  It is now hidden, with nothing to merge into the Tinkers shield.
- **Boot test (hollow logs).** Every Compat uses `stonecutting/birch_log/hollow_birch_log` as a template, so the ten vanilla-wood
  hollow-log stonecutting recipes are no longer `neoforge:false`. Each now cuts the vanilla log into the right `quark:hollow_*`, with vangrove going to
  `quark:hollow_mangrove_log`. TF mangrove's own hollow-log recipe does the same.
- **Kept: different job, or a different thing.** The banner patterns and music discs are each a different pattern or song. The brazier is a structure-only block in the final castle;
  Iron's is the craftable one (magic). TF's smoker is a swamp particle vent and the encased smoker's part, not a cooking block. TF's iron ladder is the one
  iron ladder: Quark's is cut, and `createdeco:iron_ladder` is a request to decor. The firefly jar is TF's (magic merged Iron's into it).
- **Risk for the boot test.** If Every Compat also uses `wood/twilight_oak_chest` as a template, its generated woods lose their chest
  recipes. That is the intended result (one chest), but watch the log for template errors.

## Requests to other families

- **gear:** (a) keep `tconstruct:ironwood`, `steeleaf`, `knightmetal` and `fiery` as the Tinkers carriers of the TF metals, at Acts 4, 4, 5 and 5;
  (b, c) withdrawn in wave 3: arctic and alpha yeti fur are cut, and naga scale stays only as a trim material; (d) TF's enchantments (fire_react, chill_aura, renewal, destruction) with
  Apothic Enchanting; (e) check whether `mystic_crown` gives armor; (f) Tinkers' own ender-geode knightmetal (Act 8) is a second knightmetal source.
  Cut it, or accept it as late knightmetal.
- **magic:** done in wave 2: the Lich's loot pulls `irons_spellbooks:entities/lich_scrolls`. The peacock feather fan and the traveller's gear may
  belong with the magic accessories.
- **materials:** unify `tconstruct:knightmetal_ingot` with `twilightforest:knightmetal_ingot` (TF's should win: it is the Act 5 source) and the
  copper nugget. Is `c:ingots/wrought_iron` (`twilightforest:wrought_iron_bar`) a pack alloy? Nothing makes it, and the
  candelabra and wrought iron fence need it. Carminite could take a Resonance or redstone-tier role.
- **world generation / exile-ores:** TF now has no ore generation of its own. Decide whether the ore table places any ore in
  the TF dimension (no default applied).
- **create-core:** switch off `petrolpark`'s `drying_rack` feature. TF's drying rack is the one rack, with every wood and every
  meat.
- **vanilla:** add `#twilightforest:dark_logs` to `minecraft:logs_that_burn` (darkwood is the only TF wood missing). Is the totem of
  undying staying? The charms of life were cut in its favour.
- **quark:** done: Quark's iron ladder is cut into TF's.
- **food:** check whether jerky needs salt (TF's drying recipes use meat alone). Decide the uberous soil's place in the soil model.
- **decor (wave 3):** merge `createdeco:iron_ladder` into `twilightforest:iron_ladder` (Act 1, iron bars and nuggets), or tell twilight to merge
  the other way. Every Compat's TF module may also generate TF-style chests for other woods. If it does, hide them into `minecraft:chest`.
- **gear (wave 3):** settled. Arctic fur and alpha yeti fur are cut and naga scale is a trim material, so no fur lining or plating modifier is needed. Your Tinkers recycling
  for TF arctic and yeti armor stays off.
- **Exile Core alchemy:** ingredient rows for TF reagents: torchberries, stingberry, duskberry, blightberry, mushgloom,
  liveroot, fiery blood and tears, borer essence, exanimate essence, raven feather, firefly, moonworm.

## Design calls

1. **Which act opens the portal, and with what.** Options: Act 3 (early side dimension); Act 4 after the Foundry Keeper;
   Act 5 beside the Overworld bosses. **Recommend and applied: Act 4.** Both gates are needed: the Keeper kill (advancement)
   and a Scorchsteel ingot in place of the diamond. TF's Naga and Lich are the Act 4 on-ramp, and its later bosses run beside Acts 5-7.
2. **Cross-locks with our bosses.** Options: TF's own chain only; plus the Warden for the Act 6 zones and the Wither for
   the Act 7 zones. **Applied: the cross-locks**, so that TF's late zones cannot outrun the main ladder.
   The cost: a group that loves TF waits on the Warden before it can go on in TF.
3. **The magic tree cores.** Options: keep them; off; off until Act 7 through a Core hook. **Applied: all four off.** Recommend
   leaving them off. If one comes back, the time core at Act 7 is the least harmful.
4. **The traveller's gear.** Options: keep it as an Act 5 accessory line; fold it into the magic accessories, draughts and perks.
   **Applied: kept as a hook**, with the XP-bottle repair removed. Recommend folding it in, since its verbs (double jump, glide,
   water walk, night vision) already belong to other pack systems.
5. **The charms of life against the totem of undying.** **Applied: the charms are cut** in favour of the totem. If the vanilla family cuts the
   totem, the charm of life is the better-themed one to keep.
6. **Hollow hill ore stalactites.** Options: remove them all, under a strict one ore table; keep them as finite structure treasure.
   **Applied: kept, without diamond and emerald.** They are TF's signature and finite.
7. **TF mangrove (wave 3).** Options: merge it into vanilla mangrove; keep it as an eighth TF look, renamed "Twilight Mangrove". TF's planks look
   different from vanilla's, but the name is the same and so is the job. **Applied: merged.** The TF look survives on the trees in the world. To undo it, drop the mangrove
   rows in `gen_ledger.py` and the `wood/mangrove_` match in `gen_recipes.py`.
8. **Arctic fur (wave 3).** Options: cut; keep it for a fur lining modifier. With no cold system, the lining would have no job. **Applied: cut**, and the yetis drop
   leather. If a temperature system ever joins the pack, restore the fur as the lining input.

Unverified: whether the questing ram places its reward-block table as blocks (if it does, the coin entries do nothing);
what the pocket watch and mystic crown do; and whether Every Compat's TF module covers every mod listed above. None of the files
have been loaded in a game yet.

## 2026-12-01: weave pass (#1403)

The Harbinger Cube and the Roving Cube are `hide` now: nothing in TF 4.8 spawns them (no biome, structure or spawner
names either; the jar's classes only register them), and they drop nothing. `UNSPAWNED` in
`tools/progression/generators/twilight/gen_ledger.py`.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- **One blueberry.** The Twilight bush stays and gives Fruits Delight's blueberry (its berry table, which the bush
  rolls when broken or picked); `twilightforest:blueberry` is a `merge` row, as the island mango's fruit became
  Fruits Delight's (#1314). Rows in `gen_ledger.py`. Twilight Delight's `#twilightdelight:berries` still lists the
  merged id and not Fruits Delight's: a food-family tag.
- **Not merges:** the smoker (a swamp vent), the brazier (a castle block, tagged work in progress), the magic beans
  (the giants' beanstalk), the fallen leaves (a forest floor block and a stew ingredient) and the fiddlehead fern
  (Alex's Caves' fiddlehead is a Primordial plant with its own salad).
- **Banisters.** 19 Twilight banisters (11 vanilla woods, 8 Twilight woods) are crafted from slabs and sticks while
  Dusty Decorations' 12 are looks of Macaw's railing at a Chipped bench (#597). Left for the decor family.
