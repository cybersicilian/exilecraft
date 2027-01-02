# Vanilla family (minecraft)

Auditor pass, 29 Nov 2026. Ledger: `docs/progression/ledger/vanilla.csv` (830 rows). The vanilla tool, weapon and
armor items and recipes, arrows, shears, flint and steel, the fishing rod, horse and wolf armor and the smithing
templates belong to the gear family, so this ledger has no rows for them.

## What was checked

- **Every vanilla id the index knows** (1,524, harvested by `build.py` from vanilla's lang, tags, recipes and loot).
  All are covered except 21 that belong to the gear family: the 18 trim templates and iron, golden and diamond horse
  armor. The gear notes keep them, but the gear ledger has no rows for them yet.
- **All 1,290 vanilla recipes.** Most are unchanged: the row for each output gives its station and act, and Exile Core
  enforces them (#20). 9 recipe files changed. Before writing, I checked every other jar for recipes that use a vanilla
  item I meant to cut. See the current Signal Wiring section for the settled parts and protected structure paths.
- **All 196 non-block loot tables** (chests, entities, gameplay, archaeology, trial spawners, dispensers, pots and
  equipment). 80 of them changed. The 982 block tables are unchanged. Their shears checks are vanilla's raw data, and
  NeoForge patches those checks to tool abilities, so the Tinkers kama still shears. Emerald ore is placed in mountains only.
- **Overrides by other mods**, which my files take into account:
  - Create: Let The Adventure Begin adds Create items to the mineshaft, bastion-treasure, buried-treasure,
    cartographer and fishing tables. My rewrites start from its versions.
  - Incendium's `minecraft:dispenser` uses a bow. My dispenser recipe replaces it.
  - Oritech's `blocks/jungle_leaves` adds bananas. The pack's table is NeoForge's, without that pool since Ian's card
    of 1 Dec (#1403, "Alex's Mobs' banana"): Alex's loot modifier `alexsmobs:banana_drop` already adds the pack's one
    banana to this table, so the pool would be a second roll for it.
- **Already done elsewhere**, recorded here and not redone:
  - Exile Core: no vanilla XP (`VanillaXpRemoval`) and no brewing-stand recipe (Core's
    `data/minecraft/recipe/brewing_stand.json`).
  - Frontier: Nether portals never light (`NetherPortalLockout`). Respawn without a bed wakes you in your cryopod
    (`CryoWake`, which honours beds and respawn anchors).
  - Exile Commons: every hostile mob a player kills drops beads, scaled by its level, role and elite rank
    (`CoinDrops`, the table `exile/bead_drops/drops.json`, #3487); no mob's loot table carries money.
  - World generation: finite water and lava (exile-world game rules) and every Overworld ore (exile-ores).

## Act ladder

| Act | Vanilla content that opens |
| --- | --- |
| 0 | Oak and birch; every stone family (stone, cobble, andesite, granite, diorite, tuff, calcite, dripstone, sandstone, deepslate, bricks); terracotta and concrete; the copper block family and its oxidation; glass, wool, carpets, beds, banners, dyes and candles; coal and copper; farming and food; furnace, smoker, campfire, chest and barrel; levers and buttons |
| 1 | Spruce, dark oak, acacia, jungle, mangrove, cherry and bamboo (where they grow); red sandstone; mud; lush caves; coral; iron and redstone; buckets, rails and minecarts; anvil, blast furnace, lantern, chain and pistons. Structures: villages, mineshafts, dungeons, shipwrecks, ocean ruins, outposts, ruined portals |
| 2 | Gold; amethyst and tinted glass; clock, spyglass and bell; the jukebox (amethyst); totem; heart of the sea and the conduit; woodland mansions and buried treasure |
| 3 | Lapis; prismarine (ocean monuments, elder guardians); trial chambers (breeze, wind charges); desert and jungle temples; trail ruins; goats, camels, husks |
| 4 | The Nether through the Descent: Nether woods and stones, quartz, glowstone, obsidian, blaze, ghast and magma; the eye of ender; fortresses; strongholds |
| 5 | Netherite, ancient debris, bastions, piglin bartering, ominous trials and the heavy core, the respawn anchor and the lodestone; igloos, strays and polar bears |
| 6 | Deepslate diamonds, the Deep Dark (sculk, echo shards, the recovery compass), ancient cities, the Warden; the enchanting table (diamonds) |
| 7 | The Wither and the Nether Star; the beacon; wither roses; mushroom fields |
| 8 | The End (Hardmode): end stone, purpur, chorus, shulkers and shulker boxes, the ender chest, End cities, the dragon |

## What the data pack, configs and Core data change

**Data pack** (`datapacks/exile-progression/data/minecraft/`):

- **Recipes (9 files).**
  - Emerald recipes stay (2026-11-29: emerald is a gem, never money): the block, and smelting and blasting emerald ore.
  - `dispenser` uses string where vanilla uses a bow, since the bow is cut. This file also overrides Incendium's
    version.
  - `ender_chest` adds a shulker shell, which moves it to Act 8.
  - `jukebox` uses `#c:gems/amethyst` where vanilla uses a diamond (Act 2, not Act 6).
- **Loot (80 tables).** Each table is set to the act of where it is found. The rules applied to every table:
  - Vanilla gear becomes the matching Tinkers cast: gold casts from Act 1, sand casts at Act 0. The 162 cases include
    the trident (tough-handle cast) and armor (plating casts).
  - Flint and steel becomes flint.
  - Horse armor stays, at the act's own metal.
  - Emeralds become coins at 100 copper an emerald, 900 a block, at every act (`coin_worth.py`). Loot pays
    money, and emerald is not money; emeralds come from mountain ore.
  - XP bottles become copper coins.
  - Enchanted books become plain books, and enchantments are stripped from everything else.
  - Brewed potions are removed. Water bottles stay.
  - A material from a later act is swapped for one from the table's own act. For example, diamonds become iron in
    mineshafts and lapis in desert temples. Gold becomes iron at Act 1, and obsidian becomes flint before Act 4.
  - Structure chests get coin pools, with silver, gold and diamond chip chances by act.
  - The trial-chamber equipment tables keep their shape; scrub_gear_loot.py rebuilds their swords and armor as
    Tinkers builds (#145). Bows stay for the skeletons' AI.
  - Mob drops:
    - Zombie and zombie-villager rare drops give copper, not iron.
    - Witches no longer drop glowstone.
    - Vindicators and evokers drop silver coins.
- **Tags (3 files).**
  - `minecraft:logs_that_burn`, block and item: adds `#twilightforest:darkwood_logs`, at the twilight family's
    request.
  - `minecraft:point_of_interest_type/acquirable_job_site`: replaced with vanilla's 13 job sites. This drops AE2's
    fluix researcher, whose emerald trades sell Act 7 certus, at the storage family's request.

**Configs**: none. Vanilla has no config, and the game rules belong to world generation.

**Exile Core data**: `exile/furniture/vanilla.json` gains 53 rows for room scoring:
- storage: chests, ender chests, shulker boxes;
- workshop: the station blocks and anvils;
- study: chiseled bookshelves, the cartography table, the enchanting table;
- decor: jukebox, bell, decorated pot, flower pots and banners;
- lamps: candles, sea lanterns, soul lanterns, end rods and FE lighting,
- the beacon and the conduit;
- trophies: mob heads and the dragon egg.

`skill_xp/vanilla.json` and `foods/vanilla.json` already cover vanilla and are unchanged.

## Cuts (each with its replacement; full list in the ledger and `cuts.md`)

| Cut | Replaced by |
| --- | --- |
| Emerald trades and emeralds in loot (the emerald stays as a gem, 2026-11-29) | `exile_commons` copper and silver coins |
| Bottle o' enchanting; vanilla XP; grindstone XP | Exile Core skill XP; Resonance |
| Brewing stand (Core's file) | Exile Core alchemy bench, alchemist cauldron, flasks |
| Nether portal | The Descent (Frontier) |
| Infinite water and lava (mechanics) | Finite fluids (exile-world) |
| Hidden but kept: splash and lingering potions; bundle (experimental); spawn eggs; admin blocks; spawners, trial spawners, vaults; infested blocks; reinforced deepslate | Exile Core flasks; Sophisticated Backpacks; fauna rules |

## Hooks needed (each written so it can become an issue)

1. **Hoppers stop moving items**
   - What: placed hoppers and hopper minecarts move nothing; the item stays an ingredient (21 recipes use it).
   - Why: the design removes hoppers in favour of Create's funnels and chutes.
   - Where: Exile Core, cancelling the hopper block entity's transfer and the hopper minecart's.
   - Done when: a placed hopper moves nothing. #22.
   - State: done (#959). Exile Core's `RetiredHopperMixin` cancels the hopper's push, pull and item pickup; the hopper
     minecart is cut outright (recipe removed, hidden) rather than hooked.
2. **Cut the crafter**
   - What: `minecraft:crafter` goes from hook to cut, its recipe removed.
   - Why: there is one automation pattern system, and Create's crafters already do the job.
   - Where: late-tech replaces `minecraft:crafter` in `oritech:crafting/assembler` and `assembleralt`; then the
     vanilla ledger row and a disable file here.
   - Done when: no recipe uses the crafter and the vanilla row reads cut.
   - State: done (#959). The recipe is removed by rule; the mechanist's work block, the engineering calling station
     and the Dual Patterns perk icon point at `create:mechanical_crafter`.
3. **Finite spawners**
   - What: dungeon spawners and trial spawners stop after a spawn budget.
   - Why: a spawner, or a trial spawner after its cooldown, is a mob farm in a box before Act 7.
   - Where: Exile Core, a spawn budget per spawner block entity.
   - Done when: a spawner stops after N spawns. #16, #21.
   - State: done (#2504, 2026-12-08). No world generation places a monster spawner (world/NeverGenerates, cave
     dungeons removed); a trial spawner runs three trials and stays spent (world/DryTrialSpawners).
4. **End portal gate**
   - What: the only End portal frames are in the Sealed Gate (the rebuilt stronghold), and each Gate's frames take
     eyes of ender only after that Gate's guardian has fallen. The guardian is the lock, not a world flag: the Wither
     stays an Act 7 milestone, not a key (Ian, 2026-11-29).
   - Why: the End is Act 8, but eyes of ender exist from Act 4; a lock fought at the door reads better than a flag set
     by a fight somewhere else.
   - Where: Exile Wilderness (the Sealed Gate landmark, #157) with the frame check in Exile Frontier.
   - Done when: an eye fails on a Sealed Gate frame while its guardian lives and fits once it is dead.
   - State: the lock is built (#1543, `SealedGateLock` in Exile Frontier); a creature in
     `#exile_frontier:sealed_gate_guardians` unseals the gate it dies in. The tag is empty until a guardian is built, so
     for now every frame waits for the Wither (`killed/minecraft:wither`). The guardian is open in the Sealed Gate
     (#157) and the Dragon rework (#2295), which the End rows cite.
5. **Elytra in End ships**
   - What: the elytra in End ships' item frames becomes the Exile Tinkers wing membrane.
   - Why: gear cuts the elytra, and this one sits in an item frame, not in loot.
   - Where: a structure processor or an entity-join hook (gear family, #6).
   - Done when: End ships hold membranes.
   - Landed (#936): Lootr turns the frame into a chest (`pack/config/lootr-common.toml`) that pays a wing membrane.
6. **Drowned drop spear parts**
   - What: drowned spawn with no vanilla trident; their drop is a Tinkers part instead.
   - Why: the trident is cut, and drowned get it from spawn equipment, not loot.
   - Where: gear's spawn-equipment hook (#6).
   - Done when: drowned never hold a vanilla trident.
   - State: settled another way (gear row `minecraft:trident`, 2026-12-01). Drowned keep the trident because their AI
     checks for it; it never drops (`#exile_frontier:cut_from_drops/vanilla`) and can't be pickpocketed.
7. **Random Tinkers parts in loot**
   - What: a loot function that rolls a Tinkers part of a random material of the table's act.
   - Why: the casts standing in for vanilla gear in loot are dull; parts with act materials are better loot.
   - Where: Exile Core or Exile Tinkers; then vanilla_loot.py swaps its casts for the function (#6).
   - Done when: vanilla loot holds parts, not casts.
   - State: done (#127, #2947, 2026-12-10, not compiled): `exile_tinkers:random_part` (Exile Tinkers, `prefab/RandomPart`)
     takes the table's `materials` list. `tools/progression/part_loot.py` gives every part cast entry the function with
     the act's wield-tag materials that have the part's stat type; structure_loot.py (through gen_loot) and
     vanilla_loot.py call it, so all 40 minecraft tables that rolled casts roll parts. An entry keeps the cast's name, so
     a part no act material makes (plating in Acts 6 and 7) stays a cast.
8. **Mob drops by ring**
   - What: a loot condition `exile_core:act_at_least` that reads the ring act (or the mob level) where a mob died.
   - Why: a mob's static table can't follow where it died, so a zombie drops copper even in the Act 5 ring.
   - Where: Exile Core (#106, #16).
   - Done when: mob and fishing tables can branch on the act.
   - State: in use (#127, #2948, 2026-12-10, not compiled): `exile_core:act_at_least` (`loot/ActAtLeast`) reads the
     Exile level a mob carries from where it spawned (event/MobLevels). The zombie, husk and zombie villager's rare metal
     is an `alternatives` on it: copper, iron from Act 1, gold from Act 2, cobalt from Act 5; a mob with no level drops
     copper. No other vanilla mob table rolls an act-swapped metal. Fishing has no mob level, so it does not branch.
9. **No villager-summoned golems**
   - What: villagers never summon iron golems; golems become Commons town guards.
   - Why: golem farms are infinite iron.
   - Where: Exile Commons (#25).
   - Done when: no villager spawns a golem.
   - State: done (#2504): automata/NoVillagerGolems; a village's own golem becomes the town's first guard.
10. **Wither summon needs Ignitium** (new, Wave 2; bosses family's request)
    - What: the soul-sand T and three wither skulls summon the Wither only with Ignitium (a block of it, or an
      Ignitium ingot placed at the frame) as well.
    - Why: the Wither is Act 7's gate (it opens the End path); needing the Act 6 boss Ignis's metal hands Act 6 on to
      Act 7, so the Wither can't be rushed with skulls alone.
    - Where: Exile Core or Frontier, hooking the Wither's summoning pattern (`WitherSkullBlock.checkSpawn`); the vanilla
      ledger row `mechanic:wither_summon`.
    - Done when: a frame without Ignitium does nothing and one with it summons the Wither.
    - State: open, moved to the Wither rework (#2293); Ignitium went with Cataclysm, so the summon's key is redecided there.
11. **Stonecutter stands in for the masonry table** (ruling R8)
    - What: `minecraft:stonecutter` stays the masonry tool, as a `hook` row, until Core's masonry table lands.
    - Why: the stonecutting recipes have nowhere else to run yet.
    - Where: Exile Core's masonry table (#20); the vanilla ledger row `minecraft:stonecutter`.
    - Done when: the masonry table runs the stonecutting recipes and the stonecutter row moves to cut or hide.
    - State: done (#2411): the mason table's sides run every stonecutting recipe; the stonecutter row reads cut.
12. **Already-filed hooks this ledger points at** (no new issue needed)
    - Containers refuse blocks (#16).
    - Stations replace the crafting table and the stonecutter (#20).
    - Signal Wire carries commands. Cinnabar Dust makes wire and charged cells. Signal Torches invert a powered input (#405, #2498).
    - Commons replaces vanilla trading (#26) and the wandering trader (#29).
    - Pollution raids replace Bad Omen raids (#59).
    - The Ledger map replaces maps, compasses, the lodestone and the cartography table (#51).
    - Iron needs Hot heat to smelt (#52).
    - The Apothic-Tinkers bridge replaces the enchanting table's screen and anvil XP costs (#6).
    - Vanilla boss fights get Frontier arenas: the Warden, the Wither and the dragon.

## Wave 2

**Done for other families' requests**
- bosses: Incendium's `entities/wither` (a named netherite sword) is emptied; the nether star comes from the Wither's
  code. Incendium's ghast, silverfish and `blocks/*_log` tables, Nullscape's `blocks/amethyst_block` and Incendium's
  mechanisms follow the same cuts as other recipes. The lever stays. Timers, readers and Create machines supply
  the workshop parts. The LTAB tables were already the base of ours. Wither summon: hook 10.
- gear: Mending, Life Mending and Capturing are gone from `minecraft:enchantment/{non_treasure, treasure,
  on_random_loot, tradeable, in_enchanting_table, on_traded_equipment, on_mob_spawn_equipment}` (replace:true copies of
  every jar's members without them). Carrot and warped-fungus sticks take `#c:tools/fishing_rod`.
- materials: `minecraft:netherite_drill_smithing` disabled.
- nature: `minecraft:candle` takes `#c:wax` except Amberwax; `minecraft:gyrofuge_panel` disabled; the beehive is the Act 1 skep
  (row moved to Act 1, matching nature's `mechanic:vanilla_bees`).
- food: vanilla's crust-less `pumpkin_pie` disabled; FD's crust pie stays. Bread stays (R11).
- vehicles: `#minecraft:worldgen/world_preset/normal` replaced with vanilla's five, which drops
  `simulated:airship_ready`, `simulated:end_sea` and Bits 'n' Bobs' `ponderous_planes`. The blast furnace stays.
- late-tech: Oritech's `blocks/jungle_leaves` tested for `minecraft:shears` (cut), so it is rebuilt from NeoForge's
  table (the `shears_dig` ability, so Tinkers shears work) plus Oritech's banana pool.
- storage: pistons stay craftable; the fluix researcher is already out of `#minecraft:acquirable_job_site`.
- twilight: darkwood already burns (`#twilightforest:darkwood_logs`); the totem of undying stays.
- quark: Quark bookshelves already reach `#minecraft:enchantment_power_provider` through `#c:bookshelves` (Quark's tag
  plus materials' list). The variant furnaces follow the furnace (Act 0).
- decor: FramedBlocks and Chipped signal devices and chest pieces follow the wiring rules (#2498) and the container hook (#16).

**Declined, with the reason**
- gear's `#c:tools/bow` in the dispenser: the dispenser is Act 1 engineering and the Tinkers longbow is a built tool;
  consuming one per dispenser is a poor trade. String stands for the bow's string.
- materials' "vanilla concrete becomes TFMG concrete": vanilla concrete is a 16-colour decor family at the masonry
  table; TFMG's is uncoloured structural concrete poured from a fluid. They do different jobs, so both stay.
- nature's compostable Dynamic Trees seeds: `data/neoforge/data_maps/item/compostables.json` is outside this
  family's partition (the `neoforge` namespace). Request to the coordinator or Core: add the seeds at 0.3.
  Done since: Exile Core's `data/neoforge/data_maps/item/compostables.json` holds `#dynamictrees:seeds` at 0.3.
- gear's enchanting-table question: Apothic Enchanting re-implements the vanilla block, so `minecraft:enchanting_table`
  is the Apothic table. It stays at Act 6 (obsidian, diamonds, a book) at the arcana bench.

**Holes**: `check_holes.py --family vanilla` is at zero. The 3 cut-made recipes (brewing stand, gyrofuge panel,
netherite drill) are disabled. Of the 47 cut-used, 2 were the fishing-rod sticks (now `#c:tools/fishing_rod`) and 44
were the gold and iron nugget recycling recipes, now horse armor only (vanilla tools and armor are cut; horse armor is
still loot). The last was the drill smithing recipe, disabled.

**Generators**: `tools/progression/generators/vanilla/` (`vanilla_ledger.py`, `vanilla_loot.py .`, `vanilla_recipes.py`,
run from the repo root). The older `vanilla-family-x7/` copy there is superseded.

## Requests to other families

**gear**
- Write rows for the 18 trim templates and for iron, golden and diamond horse armor. They are the last uncovered
  vanilla ids.
- Confirm that Tinkers armor takes trims. If it doesn't, the trim templates in loot should go.
- Equip Tinkers builds on trial-chamber mobs. Done 2026-12-02 (#145): scrub_gear_loot.py rebuilds their tables.
- The heavy core becomes the hammer (mace) head material.
- The enchanting table's act: it stays at vanilla diamonds (Act 6). Move it if Apothic enchanting should come earlier.
- `apothic_enchanting:sightshelf_t2` needs an emerald block.
- Late-tech asks for an Act 8 mining tier for platinum, ilmenite and spodumene. No vanilla tag sits above netherite,
  so this belongs in the Tinkers tier table.

**bosses**
- `cataclysm:desert_eye` (emerald) and `cataclysm:abyssal_sacrifice` (emerald block) need new ingredients.
- `terralith:dispenser_alt` uses a bow: remove it.
- Check YUNG's structures: their chests may reference vanilla tables, which are now act-correct for the vanilla
  structure, not the rebuilt one.

**quark**
- `quark:tweaks/crafting/utility/misc/dispenser_bow` uses a bow: remove it.
- `supplementaries:speaker_block` and `quark:oddities/crafting/tiny_potato_no_heart` use emeralds.
- Quark bookshelves already reach `#minecraft:enchantment_power_provider` through `#c:bookshelves` (Quark's own tag),
  so the vanilla tag needs nothing. Confirm that they are in `#c:bookshelves`.

**storage, magic, create-core**
- These recipes use the cut XP bottle:
  - `megacells` experience cells;
  - `sophisticatedbackpacks:xp_pump_upgrade`;
  - `create_enchantment_industry` and `create_new_age` XP-bottle recipes;
  - `irons_spellbooks:emerald_stoneplate_ring`, which also needs an emerald.
- Magic asked about Iron's `soak_crying_obsidian`. It stays, since obsidian is already Act 4.

**late-tech**
- Swap the crafter out of the Oritech assembler recipes (hook 2). Done.
- `oritech:deepdrill/emerald` stays off: Mystical Agriculture's seed is the one renewable emerald (Act 8).

**materials**
- These `#c:` tags must resolve: `c:cobblestones`, `c:strings`, `c:dusts/redstone`, `c:obsidians`,
  `c:gems/amethyst` and `c:nuggets/copper` (used in loot).
- Create's emerald ore crushing is back (2026-11-29). Chromatic Return's doubling and Ore Excavation's emerald vein
  stay off.

**nature**
- `complicated_bees` emerald comb and the emeradic mutation are dead.
- Decided in Wave 2: the beehive is the Act 1 skep.

**World generation** (not a family; owns game rules and structures)
- Place strongholds, trial chambers and igloos to match their loot acts (4, 3 and 5).
- Decide `doTraderSpawning` once Commons' caravan exists.

**Families writing in `data/minecraft/`**
- decor, gear and magic write their mods' minecraft-namespaced recipes there. I left those files alone, and every
  file I wrote is a vanilla id.

## Wave 3 (consolidation)

`consolidate.py` gave vanilla 101 look-alikes, 1 dead end and 5 chains. Vanilla survives every tie, so no vanilla item
merges away. The work is checking that each loser really does vanilla's job, then asking the loser's family to merge
it. Every line is handled below. A re-run of the script still lists the request lines until those families write
their rows.

**Merges into vanilla (requests, 49 lines, about 55 items)**
- **twilight (23 lines):** the TF mangrove set merges into `minecraft:mangrove_*`. That is log, wood, stripped log
  and wood, planks, stairs, slab, fence, gate, door, trapdoor, plate, button, signs, hanging signs, boats, leaves,
  roots, sapling and potted sapling. It is one wood under one name, only with a different texture. TF's chest, trapped
  chest, banister and drying rack retarget to the vanilla planks. TF's mangrove trees and leaves tables should drop the
  vanilla ids.
- **quark (11 lines):** Quark's tuff family duplicates 1.21 vanilla's. Hide `quark:tuff_slab/stairs/wall`,
  `tuff_bricks`, `tuff_bricks_slab/stairs/wall`, `chiseled_tuff_bricks` and `polished_tuff(_slab/_stairs)`, with the
  vanilla id as replaced_by. Keep Quark's extras that vanilla lacks (pillars, vertical slabs).
- **decor (15 lines):**
  - Hide Chipped's exact copies with the vanilla block as replaced_by: `chipped:crying_obsidian`, `end_stone_bricks`,
    `mud_bricks`, `muddy_mangrove_roots`, `polished_andesite`, `polished_basalt`, `polished_blackstone`,
    `polished_deepslate`, `polished_diorite`, `polished_granite`, `polished_tuff`, `prismarine_bricks` and
    `tuff_bricks`.
  - Turn off Bits 'n' Bobs' `tiles` feature or hide its four deepslate tile pieces in favour of vanilla's.
- **gear:** `tconstruct:mud_bricks` (and its slab, stairs and wall, if offered) merge into `minecraft:mud_bricks`.

**Kept: different job (52 lines)**
- **TFMG's 16 coloured concretes.** I checked the vanilla side of this. TFMG concrete is poured: liquid concrete sets
  in place through TFMG's fluid code. It comes as slabs, stairs and walls at Act 1. Vanilla concrete is the Act 0
  powder-and-water block. A merge would need a fork, because the liquid sets into the TFMG id. Both stay.
  - Request to materials: drop the "vanilla powder should become this" note.
  - Also for materials: judge whether TFMG's crafting route (8 concrete and a dye) duplicates its own dyed liquid
    concrete route.
- **Create Dragons Plus' 16 dyes** are fluids for the mixer and fan catalysts, not items. Its dragon's breath and
  Garnished's are fluids too.
- **FD's `pumpkin_pie`** is the placed pie block of the vanilla item. Only the vanilla pie item exists, made on FD's
  crust (Wave 2).
- **Fluids and placed forms:**
  - Tinkers' beetroot, mushroom and rabbit stew fluids.
  - Supplementaries' placed stick, blaze rod, breeze rod and gunpowder trail.
- **Other different jobs:**
  - `chemlib:lead` (the element) against the leash.
  - `chemlib:water` (a compound item) against the water block.
  - Supplementaries' ashen basalt (its own block).
  - TF's maze slime block (non-bouncy maze wall) and TF's smoker (a smoke-jet puzzle block).
  - Create's copper door (a sliding train door).
  - Complicated Bees' bee nest. It holds genetic bees, and nature's `mechanic:vanilla_bees` hook decides the vanilla
    nest.
- **Distinct collectibles (one line each in the list):** banner patterns, music discs (different songs, mostly boss
  drops), disc fragments, and smithing templates (different trims; gear's).

**Dead end, kept:** `minecraft:glow_item_frame` is a placed decoration, an end product like any block.

**Chains, kept (5)**
- The beehive is the Act 1 skep, and Apothic's beeshelf uses it.
- Cracked deepslate tiles are a decor block fired in a furnace.
- The decorated pot, lodestone and snow layer are placed blocks; Tinkers only melts them back.
- None is a craft step that adds no verb.

**Beyond the script**
- **Two looms for one job:** `minecraft:loom` is now a hook. Banner patterns fold into the `exile:loom` station (#20),
  then the vanilla loom is hidden.
  - What: the loom's pattern screen moves to Exile Core's loom.
  - Why: one tailoring station.
  - Where: Exile Core's loom (#20).
  - Done when: the exile loom applies banner patterns and the vanilla loom row reads hide.
- **Three cooking routes at Act 0:** the furnace, smoker and campfire cook the same raw foods.
  - What: when the kitchen lands, the furnace's food smelting recipes are disabled. The campfire stays the camp route
    and the smoker becomes the kitchen's oven (`mechanic:food_cooking_routes`, hook).
  - Why: rule 1.
  - Where: Exile Core's kitchen (food family's table).
  - Done when: raw food has one route per station.
- **Brewing ingredients:** with brewing cut, I checked fermented spider eye, glistering melon, magma cream, rabbit
  foot, phantom membrane, blaze powder, ghast tear, scutes, nautilus shell, heart of the sea, echo shard, breeze rod,
  wind charge and dragon's breath. Each is still used (Tinkers modifiers, Exile Core's alchemy roster, Iron's, Apothic
  shelves), so none is a dead end.
- **Already settled:** emeralds, XP bottles, the brewing stand and the crafter (hook 2). The stonecutter (R8) and the
  crafting and cartography tables are hooks onto stations.

## Design calls

1. **When trial chambers open.**
   - Options: Acts 1-2 (they're shallow and found early); Act 3 (breezes and wind charges as that act's verb); Act 5.
   - Recommended and applied: Act 3, ominous vaults Act 5.
2. **Respawn anchor.**
   - Options: keep at Act 5 as a Nether respawn point; or cut it, so only beds and cryopods set your respawn.
   - Applied: keep. Frontier already honours anchors, and Power Loader and Oritech recipes use it.
3. **Rails and minecarts.**
   - Options: keep at Act 1 as the track Create's cart contraptions run on; or cut them for one vehicle family (Exile
     carts, then Create trains at Act 5).
   - **Decided (Ian, 29 Nov 2026): keep.** A cut was made and undone the same day ("We like minecarts").
4. **Ender chest.**
   - Options: Act 8 with a shulker shell; or cut it, since dimensional storage is Act 9.
   - Applied: Act 8.
5. **Beacon.**
   - Options: keep its speed and haste buffs at Act 7; or cut them as stat buffs that break "verbs, not numbers".
   - Applied: keep. A built pyramid is an in-world verb. Revisit if the buffs read as stat padding.
6. **Vanilla cobblestone generator** (flowing lava meeting water).
   - Options: allowed; or blocked, so Create's is the one.
   - Applied: allowed. The lava source itself is finite.
7. **Stronghold loot act.**
   - Options: Act 4, when eyes of ender open; or Act 7, when the End path opens.
   - Applied: Act 4, since strongholds are found by accident early.

## Signal Wiring (#405, #2498, #3427)

- **Materials.** Cinnabar Ore and Cinnabar Dust retain the underlying mineral IDs for recipe and save compatibility.
  Loose dust is an ingredient. `LooseDust` prevents laying it on the ground. Press nine dust with 100 mB water in a
  basin to make a Cinnabar Block. The cell decays from 15 to 0, keeps its charge when mined and cannot be unpacked.
  The default half-life is three game days. A charged cell can inflict Hunger and Weakness within two blocks.
- **Triggers.** `SignalNeedsPowerMixin` checks `#exile_core:needs_power`. A lever, button, plate, contact or reader needs
  a charged cell or FE store on a neighbouring face. The cell also emits its own level, so lead Signal Wire from
  beside the switch. Keep the cell one level below the wire. The Stepped Lever, Smoke Detector and Tornado Sensor follow the same rule.
- **Levels.** Each colour carries its strongest input from 0 to 15 without decay. Each output face gives the
  strongest colour allowed out. Doors and switches respond to any positive level. A wire set to Extract at a
  public dial carries its measurement. A default socket still accepts ordinary commands.
- **Decorative Variants.** Framed controls, the Framed Signal Source and Chipped torches also need a supply.
  The Framed Signal Source has no charge property. It passes a signal while a cell or FE store touches it.
  Chipped offers every member of a bench tag as output. Keep cells out of the reversible group. Cut a cell into
  decorative bricks on the side of a Mason Table, then change the finish at the Tinkering Table. Use Glowstone
  for decorative Signal Lamps, as in other lamp ingredient substitutions.
- **Readers.** A Threshold Switch controls a buffer between two levels. Wet Finger reads a local dial without
  supplying a signal. Use a Light Bulb on an Energy Wire. Test Lamp adds tolerance around the strand
  after checking for a direct hit. FE and commands travel separately.
- **Recipes.** `recipe_rules/wiring_s4.json` and `ingredient_swaps/{vanilla,wiring}.json` govern the cuts. Recipes
  that take a repeater use a 1 Second Timer. Recipes that take a comparator use the Threshold Switch. These
  substitutions preserve the ingredient route. Timers generate regular pulses.
  ComputerCraft fits four Signal Wires around a Wired Modem. The Ars Nouveau Signal Relay takes two Signal
  Wires and six gold ingots around a Resonance Gem Block. Each slot accepts any colour independently.
  Pistons, dispensers, droppers and observers use the matching mechanical piston, Deployer, Andesite Funnel
  and Smart Observer. An old lamp ingredient uses Glowstone. Lighting uses FE lamps.
  Vehicle assembly stores some inputs as strings, so the three affected recipes specify the replacement directly.
- **Structures.** Keep the underlying connection states and saved wiring. `exile_wilderness/exile/structure_rewrites/traps.json`
  converts six mechanism bodies into working hazards and frames. Replacing a delay or graded reader with an
  independent timer or unpowered switch would break an existing trap circuit.

## One sunflower (Ian, 2026-12-01, by card; #1403)

"Vanilla's, Spawn's as a crop." `minecraft:sunflower` is the pack's sunflower: 13 live recipes take it by id (yellow
dye three ways, cooking oil, sunny quartz, the Teru Teru Bozu, Botania's flower cycle, the hummingbird feeder, three
Hexalia recipes, the sunshine sugar bun and Spawn's seeds) and ten more by tag. Two mods had taken its patch out of
sunflower plains, the only biome that lists `minecraft:patch_sunflower`: Spawn swapped it for its own crop and Blooming
Nature removed it for its own flower. Both are undone by data at the mods' own ids (fauna.md, letsdo.md), so the
vanilla patch generates again at vanilla's rate. Restoring it cannot make a feature-order cycle: no other biome lists
it. Not booted.

## Let the cave drip: dripstone, cauldrons and clay (Acts 0-1; design call 12, #1488)

Vanilla's two dripstone verbs stay, hands-on and slow, before any pump.

- **A cauldron under a stalactite fills.** Pointed dripstone hanging from a block with water on top of it drips into
  the cauldron below (up to ten blocks down, through anything a drop falls through), a third of plain water a drip,
  as vanilla's did. The pack's only cauldron is Exile Core's (the clay cauldron of Act 0 and the iron one of Act 1),
  which vanilla's search does not know, so `DripstoneCauldronMixin` and `alchemy/CauldronDrip` look for it and its
  scheduled tick takes the drop. Lava fills an empty cauldron in one drip and can be drawn with a bucket; the vessel
  stays the same. Water, lava and brews do not mix. Implementation awaits game verification (#1488).
- **Mud over dripstone dries to clay.** Mud set on top of the block a stalactite hangs from turns to clay after a
  while (not in the Nether, whose heat leaves mud as it is). Vanilla's own behaviour: nothing in the pack touches it
  (no mixin on `PointedDripstoneBlock`'s fluid transfer, no data on mud or clay). Mud is Act 1 (water on dirt, or
  swamps and mangroves), so this road to clay opens there; it is listed among clay's roads in `problems.json`
  (`clay`).

## Archaeology by region (#1478)

Written 2026-12-13, not compiled. Design call: [design-calls-vanilla-systems.md](../design-calls-vanilla-systems.md), item 1.

- **Where the finds are.** The suspicious sand and gravel in the pack's own ruins (Exile Wilderness landmarks) roll
  one table, `exile_wilderness:archaeology/by_region`, which hands on to the table of the ring the block stands in.
  Workshop ruins (two silted spots in the floor) stand in every ring; the sand reliquary, the drowned quarter and the
  ash-buried village keep their brushable fill and now give their region's finds too.
- **The sets.** Each ring's four sherds are its collecting set, named in the atlas entry of every region in that ring:

  | Ring | Sherds | Relics |
  |---|---|---|
  | Wake | Shelter, Sheaf, Plenty, Friend | clay, flint, bone, charcoal |
  | Settling | Angler, Explorer, Miner, Brewer | brick, candle, bowl, flower pot |
  | Frontier | Archer, Prize, Arms Up, Scrape | glass bottle, paper, feather, string |
  | Hardlands | Blade, Burn, Danger, Snort | chain, iron nugget, leather, book |
  | Outlands | Mourner, Skull, Heartbreak, Howl | nautilus shell, prismarine crystals, glow ink sac, the Relic disc |

  Flow, Guster and Heart stay with vanilla's own tables (trial chambers, other mods' ruins). No gear, XP or emeralds.
- **Brushing pays Exploration.** `exile/skill_xp/vanilla.json` gives suspicious sand and gravel 40 Exploration XP
  when the find comes out (Core `BrushFindMixin`). Breaking the block pays nothing.
- **Ledger.** The sherds, suspicious blocks and the brush already have their rows (`vanilla.csv`, Exploration).
