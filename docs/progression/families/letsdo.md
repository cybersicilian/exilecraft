# letsdo: the Let's Do set

Ian asked for every Let's Do mod on 2026-11-29 ("Let's pull in all the Let's Do mods"). The 19 first-party satisfyu
mods with NeoForge 1.21.1 builds are pinned with Foundation and Biolith (`pack/ROSTER.md`, "Let's Do (satisfyu)").
Vinery is the `brewing` family's. Fit passes: kitchen #579, drinks #580, worldgen #581, fauna #582, decor #583, gear #584.

Generator: `tools/progression/generators/letsdo/gen_letsdo.py --index DIR`. The calls are data in `rules.py`; the
food, furniture and farming XP defaults are in `tables.py`. Ledger: `ledger/letsdo.csv` (2302 rows). Every file it
writes is listed in `letsdo.out.json` and is rewritten on a re-run. The Serene Seasons tags and bestiary rows are
shared files, so they are append-only. Kaleidoscope Cookery is the food family's. The index needs the Let's Do
jars plus Kaleidoscope Cookery and Crabber's Delight (`tools/progression/index_jars.py` over `pack-run/server/mods`).

## Ian's calls (2026-11-29)

- **Kaleidoscope's wok is the one wok** (DESIGN-CALLS, food item 3). Wok & Bowl's wok and bamboo steamer are cut.
  Its 9 stir-fries are now Kaleidoscope wok (`pot`) recipes, and its 6 dumplings, buns and rice dishes are
  Kaleidoscope steamer recipes. The dishes stay.
- **Brewery's beers and whiskeys are keg recipes.** All 16 now ferment in Brewin' and Chewin's keg from water and
  their grains: beers take 4800 ticks, and the copper and netherite tier drinks 9600 and 12000. Each is an Exile Core
  fluid (`Beverages.FLUIDS`, `exile/beverages/brewery.json`). The keg pours beer into the wooden mug, and whiskey and
  Dark Brew into a glass bottle. The three brewing stations, their brew events, the breathalyzer and the Beer
  Elemental are cut.
- **Expanded Delight's casks are the one cheese** (food item 4). Meadow's cheese form and rennet are cut, and its
  wheels and slices merge into the cask's. Goat cheese merges into goat cheese, and the other milks into plain cheese.
  Its cheese sandwich merges into Expanded Delight's, and its cheese dishes and rack stay.
- **Palms are Beachparty's.** Crabber's Delight's palm set merges into Beachparty's, and its palm trees no longer
  generate.

## Kept, by verb

- **Farm & Charm.** Its fields: barley, oat, corn, lettuce, strawberry, emmer, nettle and ribwort are new crops. It
  keeps husbandry (coops, stables, cattle grid, scarecrow), the stove for baking, the crafting bowl for mixing, the
  mincer and the silo for drying. The water sprinkler is gated to Act 3 (#475).
- **Bakery, Candlelight, Smoker.** Baking, the table setting and smoking. Their cooking moved to Farmer's Delight's
  pot and board (below). Smoker keeps its one block.
- **HerbalBrews.** Steeping: the kettles, teas and dried leaves. Its stove is a hook: hide it once the kettle takes
  Farmer's Delight heat.
- **Wok & Bowl.** Its dishes, which cook in Kaleidoscope's wok and steamer, plus sticky rice, rattan and tatami.
- **Meadow.** Cheese dishes, the alpine buckets, and its woods and decor.
- **BloomingNature, Alpine Whispers.** The biomes, woods and plants (#581, placed through Biolith).
- **WilderNature.** Its new animals: beaver, boar, cassowary, dog, mini sheep, scorpion, squirrel, swift fox,
  termite, water buffalo, and the woolly, umbra and warped cows. Each has a Systema name in `tools/bestiary`.
- **Beachparty, Camping.** The palm bar and cocktails. The sleeping bags and tents are woven on the loom (Tailoring).
- **Furniture, Hearth & Timber, Lili's Pottery.** Furniture. Every block is in `exile/furniture/` with its category,
  value, room and act.

## Merged (63)

The merged ids stay registered, and recipes and loot that name them take the replacement.

- **Into Expanded Delight:** Meadow's cheese wheels, slices and sandwich.
- **Into Farmer's Delight:**
  - Farm & Charm's tomato, onion, their seeds, wild patches and bags (to crates).
  - Farm & Charm's bacon, chicken cuts, minced beef (to the patty), pasta, rich soil, farmland and compost.
  - Wok & Bowl's rice set.
- **Into Create:** flour and dough.
- **Into the other pack mods:**
  - Rope to Supplementaries.
  - HerbalBrews' coffee beans to Create Cafe.
  - Meadow's alpine salt to ChemLib's sodium chloride.
  - WilderNature's thick leather to leather.
  - Crabber's palms to Beachparty.

The tomato, onion and rice crop blocks are hidden, because nothing plants them any more.

## Cut and hidden

- **One cooking pot and one cutting board.** Farm & Charm's pot, saucepan and roaster, and Meadow's cookpot, are cut
  for Farmer's Delight's pot. Farm & Charm's board is cut for Farmer's Delight's board, and its plated assemblies are
  now shapeless crafts.
- **Converted recipes.** 149 recipes now run on the pack's stations (`data/<ns>/recipe/exile/`). The pot, roaster and
  board recipes are Farmer's Delight cooking and cutting recipes, the wok and steamer recipes are Kaleidoscope's, and
  the brewing recipes are the keg's. 116 recipes are off through `exile_core/exile/recipe_rules/letsdo/`.
- **Rule 6 (no other mod's gear).** Every wearable is cut. So are the cleavers, the pitchfork, the multitool, the
  walking stick, the blunderbuss, and Lucky Lures' rods, spear, nets and dynamite (Tide is the fishing engine, #322).
- **One mod per job.**
  - The trough is cut for Animal Feeding Trough.
  - The plow, seeder and supply cart are cut for AstikorCarts.
  - Fertilizer is cut for rich soil.
  - Backpacks are cut for Sophisticated Backpacks.
  - The grill is cut for Barbeque's Delight.
  - The woodcutter is cut for Chipped's tables.
  - The cauldron and flasks are cut for the alchemy bench.
  - Floaties and the mini fridge are cut.
- **Rules 4 and 8 (skeuomorphic first; no XP or emeralds).** WilderNature's bounty board, bounties, trophies and loot bags are cut for
  Exile Commons' bounties and Just Mob Heads, and the completionist banners for the Ledger. The field guide is hidden.
- **Wandering gardener.** It is cut (no trader mobs). It has no config, so it stays as a spawn to remove with a hook.

## Worldgen and spawns

- **Off.** Farm & Charm's wild tomatoes and onions, Wok & Bowl's wild rice, and Crabber's palm trees
  (`neoforge:none` biome modifiers).
- **Zero spawn weight.** WilderNature's deer, giraffe, hippo, elephant, lion, hedgehog, turkey, bison and raccoon are
  set to 0 in `pack/config/wildernature-common.toml`. Naturalist, Alex's Mobs and Hybrid Birds already have them.

## Configs (`pack/config`, only changed keys)

- **`wildernature-common.toml`:** the spawn weights above, the bounty board off, and bounty XP at 0.
- **`brewery-common.toml`:** brew events and Beer Elementals off.
- **`farm_and_charm-common.toml`:** fertilizer off, and cooking XP off (rule 8).

## Tables

- **Foods.** `exile/foods/<ns>.json` rows by kind: drinks, raw meat and fish, bread, fruit, and cooked or complex
  dishes.
- **Furniture.** `exile/furniture/<ns>.json` rows by keyword.
- **Farming XP.** `exile/skill_xp/<ns>.json` rows for crops and wild plants.
- **Seasons.** The Serene Seasons tags hold 12 kept crops, with temperate defaults by crop: barley and oat from spring
  to autumn, corn and rice in summer, lettuce in spring and autumn, and strawberry, hops and teas in spring and summer.

The table rows are defaults (rule 10). A family audit may tune any row by hand, and the generator never overwrites a
row another table already has.

## Purpose audit, 1 Dec 2026 (#1403)

- **WilderNature's ten duplicate animals are `cut` rows** (bison, deer, elephant, giraffe, hedgehog, hippo, lion,
  lioness, raccoon, turkey). They were `worldgen` rows, which the purpose audit reads as live mobs; their spawn weights
  are 0 in `pack/config/wildernature-common.toml`, and they have no bestiary page. The elephant's `replaced_by` is
  Alex's elephant now: Naturalist's own elephant never spawns.
- **The scorpion** is tamed (fed until it trusts a player) and drops the scorpion poison gland at Naturalist's
  scorpions' odds (`wildernature/loot_table/entities/scorpion.json`), so every scorpion feeds the same reagent. **The
  termite** works a mound: it carries woodmeal, a small furnace fuel, into the mound's store.
- **Fish oil** is a furnace fuel (1600 ticks, set in WilderNature's code) and the Clean Gut perk's yield. Alex's Mobs
  has its own fish oil, which tames the bald eagle; both are kept with their own verbs (a merge is a design call).
- **Tea cups** are poured from the placed tea jug. **Meadow's photo** comes from its camera block and hangs as a photo
  frame (a second camera beside Exposure's: a design call).
- **Structures** with a row now: Blooming Nature's cottage, little house and tree stump, Brewery's brewfest tent,
  Meadow's chalet and chapel. The chalet places `meadow:cookpot`, `meadow:cheese_form` and Meadow's cheese wheels,
  which the ledger cuts or merges: it needs a structure processor that swaps them (open).

## Open

- **Lili's pottery kiln against Exile Core's kiln** (#583): the kiln is kept for glazing until that call.
- **The HerbalBrews stove hook:** hide the stove once the kettle reads Farmer's Delight heat.
- **The wandering gardener spawn hook.**
- **A boot and an EMI look:** deferred to #632.
