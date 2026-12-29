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
- **Brewery's beers and whiskeys are keg recipes.** All 16 ferment in Brewin' and Chewin's keg. Hopped wheat finishes plain beer with hops and dried wheat. Dark Brew blends three whiskeys. For timing, beers take 4800 ticks, and the copper and netherite tier drinks 9600 and 12000. Each is an Exile Core
  fluid (`Beverages.FLUIDS`, `exile/beverages/brewery.json`). The keg pours beer into the same tankard used for plain beer, and whiskey and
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
  A bag on the ground or in a tent gives one layer of insulation while sleeping. Both train Bushcraft at least
  64 blocks from a home or town. Sleeping at camp keeps your respawn point. A night in your own home or a
  housemate’s home restores the home bonus and uses home quality for healing. Hardy Traveller can rest anywhere.
  A sealed room can still relieve pressure sickness away from home.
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
- **Fish oil** is a furnace fuel (1600 ticks, set in WilderNature's code), the Clean Gut perk's yield, and the
  bald eagle's taming treat. It is the pack's one fish oil: Alex's Mobs' is merged into it (#1650).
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

## One kitchen, 1 Dec 2026 (#1384)

The second pass of #1403 (rule 1). What each second-kitchen block does was read from its jar, not its name.

- **Candlelight's cooking pot and pan are cut** for Farmer's Delight's pot. Their block entities extend Farm & Charm's
  pot and roaster, so they ran the 25 pot and 17 roaster recipes that moved on 29 Nov and had nothing left to cook.
- **Bakery's Jam Pot is cut.** Its five jams (`bakery:jam_cooking`) cook in Farmer's Delight's pot and are served by
  the `bakery:jar` (`data/bakery/recipe/exile/jam_cooking`). Its "perfect jam" is gone; the cook's grade does that job.
- **The eleven Candlelight stoves are looks of Farm & Charm's stove**: the same block entity, so each
  bakes the stove's recipes, and Candlelight already puts them in `#farmersdelight:heat_sources`. Their own recipes are
  off, and a Chipped bench turns the stove into any of them (`candlelight:stove_looks`, a tag and a
  `chipped:workbench` recipe under Candlelight's namespace). Every look is Act 1, as its base is.
- **Blooming Nature's stove is hidden**: the jar ships an item model and registers nothing behind it.
- **The copper tea kettle is a look of the tea kettle** (the same block class and recipes; `herbalbrews:kettle_looks`).
- **`bakery:dough` merges into Create's dough.** Nothing made or took it.

Stations, before and after: three pots to one, two pans to one (the roaster's dishes are pot dishes; the skillet is the
pan), twelve stoves to one with eleven looks (Cultural Delights' six-slot oven stays beside it: Ian, by card), two
kettles to one with a look. Written by the lane's scripts
(`convert.py`, `ledger.py`), which are not in the repository; the rule file is
`exile_core/exile/recipe_rules/collapse_kitchen.json`. Nothing was booted.

Open: the looks' Chipped group is not in the decor family's `looks.json`; the Jam Pot and the copper kettle have no
furniture change. The duplicate dishes are settled below.

## Duplicate dishes and staples, 1 Dec 2026 (#1590)

`consolidate.py` listed 240 names shared by two ids for this family. Most are furniture the decor ledger already
holds as looks, or one name on two different things. These were the same dish or staple twice (rule 1); each has a
`merge` row, and nothing is booted.

| Merged | Into | What moved |
| --- | --- | --- |
| Bakery's apple, glowberry and sweetberry jam | Fruits Delight's jams | Bakery's three pot recipes are deleted. Pudding takes either mod's jam. The apple cupcake and the sweetberry cake, cookie and cupcake are topped from the bottle and hand the bottle back (`data/bakery/recipe/blank_cake_interaction`). Strawberry jam and chocolate spread have no twin and stay in the jar. `#bakery:jam` is not widened: bread with a Fruits Delight jam is already Fruits Delight's jam bread, and both recipes would match |
| Bakery's apple pie and slice | Farmer's Delight's | The stove bake and its slicing are off (`recipe_rules/loose_kitchen.json`) |
| Farm & Charm's onion soup | Farmer's Delight's | Its pot recipe and food row are gone. Its row gave warm_belly; Farmer's Delight's gives no table effect |
| Brewery's fried chicken and potato salad | Rustic Delight's | Both recipes are off; neither had a food row |
| Wok and Bowl's egg fried rice | Kaleidoscope's | Both cooked in Kaleidoscope's pot; recipe and food row gone |
| Wok and Bowl's rice ball | Cultural Delights' | Board recipe and food row gone |
| Camping's marshmallow | Create Confectionery's | Camping's hand recipe (sugar and an egg) makes the pack's marshmallow, so it is Act 0; Camping's stick and campfire roast take it (`data/camping/recipe`) |
| Candlelight's chocolate box | Bakery's | Board recipe gone |

Not merges, each checked in data or the jar:

- **Dumplings.** Brewery's are potato dumplings (mashed potato and cabbage, a plate block); Farmer's Delight's are
  filled dumplings (dough, cabbage, onion, meat). Two plates with one name.
- **Strawberry tea, lavender tea, coffee** (coffee overruled on 8 Dec, #1364: below). Create Cafe's are fluids (the milk tea a cup is filled with); Farm &
  Charm's and Herbal Brews' are the drinks and their placed blocks.
- **Cooked cod and cooked salmon.** Farm & Charm's are plated meals (fish with cabbage, butter and a vegetable, a food
  row with taut_line); vanilla's are the plain fish.
- **Dog food.** Farm & Charm's pet bowl takes its own dog and cat food by item (`PetBowlBlock`); Farmer's Delight's is
  the bowl fed to a wolf by hand.
- **Quiche, bag of strawberries.** `bakery:quiche` and `bakery:strawberry_crate` are names left in Bakery's lang
  file; the jar registers neither.
- **Tray, canvas, jar, sausage, toast, pretzel, pudding.** One name on two different things: a baker's
  tray and a skewer tray, cloth and a painter's canvas, a jam jar and a storage jar, a plate and a Simple Hats hat or
  a DecoCraft prop.
- **Salad.** Candlelight's is cabbage, tomato and cheese in the mixing bowl; Garnished's is leaves, nuts and berries
  in the pot.

Also here: **Meadow's cheese stick is Act 2** (bread dipped in a fondue pot of cask cheese; the cask opens at Act 2).

Left: Camping's marshmallow on a stick roasts in the hand at a campfire while Create Confectionery's two-marshmallow
skewer caramelizes on one; the furniture row of the merged potato salad (`exile/furniture/brewery.json`); the wood and
stone look-alikes (Alpine Whispers', Beachparty's and Meadow's cabinets beside Furniture's, Lili's bricks, Meadow's
limestone, Hearth and Timber's shingles), which are sets and merge whole or not at all.

## The content pass's merge wave, 8 Dec 2026 (#1364)

The 30 Nov content pass found pairs doing one job one way. #1403 and #1590 had settled most of them already (the
lemon, the hazard concrete, the Dusty barrels, the pot, pan and stove, Naturalist's catfish and blobfish, and seven of
the dishes). The rest, each with a `merge` (or `cut`) row; nothing is booted:

| Merged | Into | What moved |
| --- | --- | --- |
| Beachparty's coconut and its placed block | Crabber's Delight's coconut | No recipe made or took it. The hanging coconut, a thrown coconut and Beachparty's chests give Crabber's (loot follows the merge) |
| Beachparty's open coconut | Crabber's coconut halve | The palm bar's coconut cocktail takes the halve (`data/beachparty/recipe/palm_bar_mixing/coconut_cocktail.json`) |
| Blooming Nature's dried black and oolong tea | HerbalBrews' | HerbalBrews owns steeping; nothing made or took Blooming Nature's |
| HerbalBrews' coffee and milk coffee, and their placed cups | Create Cafe's iced coffee and iced coffee with milk | Create Cafe owns coffee (its beans and crop were merged before). The two kettle recipes are off (`recipe_rules/merge_wave_1364.json`), their food rows are gone, and the Deeprush effect goes with them. HarvestCraft's hot coffee points at Create Cafe's too. This overrules the "not a merge" call above: Create Cafe's coffee is a fluid, but its iced coffees are the drinks |
| Brewery's gingerbread | Create Confectionery's | Farm & Charm's stove bake is off; nothing took it |
| Wilder Nature's brown and red mushroom colonies | Farmer's Delight's | No recipe; a placed one breaks into Farmer's Delight's |

Refiled, not merged: **Brewery's dumplings and mashed potatoes are Act 1 kitchen rows** (Farmer's Delight's pot and
Farm & Charm's mincer make them), not Act 0 carpentry-bench ones.

Still not merges: Brewery's potato dumplings, the dog food and the salad (above); Rustic Delight's pancake stacks (its
own six flavours; DESIGN-CALLS letsdo 1).

Settled 9 Dec (#2888): **Wok and Bowl's pork and vegetable dumplings and Kaleidoscope's dumpling merge into Farmer's
Delight's.** Their routes stay and make the owner: `wok_and_bowl:exile/steaming/*_dumplings` (Kaleidoscope's steamer)
and `kaleidoscope_cookery:stockpot/dumpling_count_1..9` now give `farmersdelight:dumplings`, so the raw dumplings and
stuffed dough keep a use. The three food rows are gone; `naturalist:entities/ray` drops Quark's crab leg like the crab.

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **Flower crowns.** Candlelight's is the second piece of its Evening Dress set (with the dress; the set makes Table
  Set dishes fill more), made here from four roses. Immersive Weathering's azalea crown makes bees follow the wearer.
  Simple Hats' is a hat-bag cosmetic. Three things with one name; both of ours have their verb on the row.
- **Meadow's pine is the pack's one pine (Ian, 1 Dec 2026, #1621).** Goety's pine set is merged into it (goety.md):
  placed Goety pine blocks and the Wind Shrine chest give Meadow's pieces, Goety's jade crystal lamps take Meadow's
  pine fence and beam, and hills and mountains grow the `meadow_pine` species where Goety's pine grew. Meadow's
  Dynamic Trees ids keep `meadow_` in them.
- **Wilder Nature's rotten log** is a log termites have eaten (moisture and infestation states), not a wood; it
  shares a name with Goety's and Spawn's rotten woods, which stay two sets.
- **Blooming Nature's dry grass** is a plant that generates on beaches and in the oasis; Botania's is a grass block.

## One sunflower, 1 Dec 2026 (#1403, Ian's card)

Ian, by card: "Vanilla's, Spawn's as a crop". `bloomingnature:sunflower` is a `merge` row into `minecraft:sunflower`:
it had no recipe, and vanilla's carries the pack's sunflower recipes. How Blooming Nature changed sunflower plains, and
what the data pack does about it (`datapacks/exile-progression/data/bloomingnature/`):

- Its biome modifier `removals_sunflower_plains` removed three vanilla features from the biome: two grass patches and
  `minecraft:patch_sunflower`. Our override of that file keeps the grass removals, no longer removes vanilla's
  sunflower patch, and removes Blooming Nature's own sunflower patch
  (`bloomingnature:flowers/sunflower_plains_sunflower_patch_placed`) instead. Its patch is a copy of vanilla's (one
  chunk in three, 96 tries), so leaving both would double the flowers. Removals run after additions, so its
  `additions_sunflower_plains` list is untouched and its golden rod, forsythia, freesia and genisteae still grow there.
- Its configured feature `flowers/sunflower_plains_sunflower_patch` places `minecraft:sunflower` now, so nothing can
  place the merged block.
- `loot_table/blocks/sunflower.json`: one already standing in a world breaks into vanilla's.

Spawn's swap of the same vanilla patch is switched off beside it (fauna.md). Blooming Nature's wild sunflower (aspen
forest, its own yellow dye recipe) is a different flower and stays. The block and its block entity stay registered: a
merge does not unload them. Not booted: read from the two jars' data and NeoForge's modifier phases.
