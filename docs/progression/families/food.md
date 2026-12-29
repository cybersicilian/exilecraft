# Food family: Farmer's Delight, Garnished, Create Confectionery, Create Cafe, RightClickHarvest

Auditor notes, 29 Nov 2026. Ledger: `docs/progression/ledger/food.csv` (717 rows; covers 229/229 Farmer's Delight,
1092/1092 Garnished, 87/87 Confectionery, 199/199 Cafe ids; RightClickHarvest has no items, so it has mechanic rows).

## What I checked

- Every item and block of the four item mods (content index), all their recipes (FD 333, Garnished 2319 with dye
  blowing, Confectionery 119, Cafe 196), every loot table (FD chest injections, 663 Garnished block tables, Confectionery and
  Cafe), Garnished world generation (nut trees, kelps, Nether/End flora, ritualistic stone blobs), enchantments,
  installed configs (`farmersdelight-common`, `garnished-common/-server`, `createcafe-common/-server`,
  `rightclickharvest.json5`).
- Design: `design.md` "Calories and cuisine", `flora-fauna-food.md` (newer copy), the existing
  `exile/foods/farmersdelight.json` (11 rows, kept as written) and `FoodTable.java` / `TableEffects.java` (six table
  effects exist: steady_hands, green_thumb, taut_line, warm_belly, sure_foot, keen_nose; only complex dishes carry one).
- Every overridden recipe and loot id exists at the same path in the index (generator asserts it); every config key
  exists in the installed default. `build.py --check --coverage food`: 0 errors, 0 uncovered. `check_datapacks.py`: OK.

## Act ladder

| Act | Food content | Station, skill |
| --- | --- | --- |
| 0 | Wild crops, mushroom colonies, nut trees and raw nuts, bok choy, kelps, prickly pear, cashew fruit, polar bear meat and hide; coffee and cassava crops; FD raw cuts on the cutting board (Tinkers dagger); campfire foods (bacon, patties, slices, smoked ham); straw, rope, canvas, tatami, crates, sacks, nut wood; ritualistic stone | forage / `minecraft:campfire` / cutting board, Farming 1, Cooking 1 |
| 1 | Stove, cooking pot, skillet; FD cooked dishes (soups, sandwiches, salads, stews, drinks), pie crust, cabinets, rich soil and compost (hook) | `exile:kitchen`, Cooking 5 |
| 2 | FD complex dishes (pies, pasta, dumplings, noodle soup, feasts) with table effects | `exile:kitchen`, Cooking 10 |
| 3 | Create kitchen: Garnished nut processing, mixes, glazes, ciders, pastries; Confectionery chocolate, caramel, marshmallow, gingerbread; Cafe coffee, boba, milk teas, iced coffees; zultanite/mastic/carnotite/amber decor; fan freezing | mixer, press, deployer, fan, spout; Cooking 15 (complex 20) |
| 4 | Garnished Nether: sepia fungus and wood, crimson tusk, soul roots, brews, tangles, abyssal and unstable stone | Cooking 22 (complex 27) |
| 6 | Tenebrous meat dishes (deep dark), vex wing | Cooking 38 (complex 43) |
| 8 | End: chorus foods, ender jelly, void and cosmic dishes, dragon egg shells, dragon stone, ruby chocolate and every candy filled on a ruby bar | Cooking 55 (complex 60) |

## What the data pack, configs and Core data change

Data pack (`datapacks/exile-progression/data/{farmersdelight,garnished,create_confectionery,createcafe,rightclickharvest}`):
101 recipes removed, 42 replaced, 10 loot tables, 3 tags.

- **Gear (rule 6):** FD knives (5) and their nugget smelts, Garnished hatchets (18), Confectionery candy cane tools (5)
  removed. `tconstruct:dagger` added to `farmersdelight:tools/knives`; `farmersdelight:enchantable/knife` narrowed to
  the cut FD knives so Backstabbing reaches nothing. Knives taken out of FD chest loot (butcher, bastion, ruined portal,
  end city); cooking pot and skillet out of mineshaft chests.
- **One way each:** FD wheat dough merged into `create:dough` (FD dough and dough-to-bread recipes removed). Garnished
  salt compound merged into ChemLib `#c:dusts/sodium_chloride` (28 recipes rewritten; the limestone salt chain now ends in
  `chemlib:sodium_chloride_dust`, its iron/zinc nugget byproducts dropped). Garnished sugar cube merged into
  Supplementaries' (sweet tea takes sugar). Garnished cider bottle merged into `farmersdelight:apple_cider` (the Create
  fluid stays and bottles into FD cider). Confectionery hot chocolate bottle merged into `farmersdelight:hot_cocoa`. Cafe
  caramel syrup merged into Confectionery caramel. FD flower-to-dye cuts removed (dye is vanilla crafting and milling).
  Garnished hazelnut chocolate (a second chocolate) and macadamia cookie assembly (a second cookie) removed.
- **One fan freezing:** all 35 `garnished:freezing/*` recipes rewritten at the same path as `create_dragons_plus:freezing`
  (14 Garnished-unique: frost, chilled apple, icy mastic, void dust, voltaic sea grass, brittle dust, scoria, kelp
  conversions, chorus flower, netherrack, soul soil, powder snow) or removed (21: Dragons Plus duplicates, mastic-paste
  dye multiplication, garnish-powder sugar loop, blackstone to end stone).
- **Finite early (rule 5):** zultanite extruding kept as a decor-stone generator like Create's cobblestone, but every
  crushing that turned generated stone into metal, glowstone or gold (zultanite x4, unstable stone, carnotite) removed;
  cashew mixture to end stone, dragon egg re-assembly and haunting crestfallen flora into dragon's breath removed.
- **No food buffs:** Garnished effect-nut compacting removed and the nine effect nuts hidden.
- **Loot bugs:** four Garnished decor blocks dropped a different block; fixed to drop themselves.
- **RightClickHarvest:** Dynamic Trees fruit/cocoa added to `rightclickharvest:blacklist`.

Configs: `pack/config/farmersdelight-common.toml` (FD villager and wandering trades off, rich soil boost 0, pot recipe
book off, vanilla soup extra effects off), `pack/config/rightclickharvest.json5` (harvestInRadius off, the hoe warning
silenced), `pack/config/garnished-server.toml` (conditionalEffectsUponConsumption off),
`pack/config/createcafe-server.toml` (effectDuration 1).

Exile Core: `foods/farmersdelight.json` (11 kept + 77 new), `foods/garnished.json` (225), `foods/create_confectionery.json`
(44), `foods/createcafe.json` (64): calories, carbs/protein/fat/vitamins, tier, spoilage group, poison, table effect on
complex dishes, and a `variety` key that merges duplicates (chocolate bars, glazed berries, nut mixes, milk teas, iced
coffees, pie and cake slices, cookies) into one flavour for Core's variety score. `skill_xp/farmersdelight.json`
extended (rice, tomatoes, sandy shrub), new `skill_xp/garnished.json` (bok choy, sepia colony, flowers) and
`skill_xp/createcafe.json` (coffee, cassava).

## Cuts and merges (full list in the ledger)

| Cut / merged | Replaced by |
| --- | --- |
| FD knives (5), Backstabbing | `tconstruct:dagger`; gear family modifier |
| Garnished hatchets (18), 6 enchantments | `tconstruct:hand_axe`; gear family modifiers |
| Candy cane axe, hoe, pickaxe, shovel, sword | Tinkers hand axe, kama, pickaxe, mattock, sword |
| `farmersdelight:wheat_dough` | `create:dough` |
| `farmersdelight:rope` (R4) | `supplementaries:rope` |
| `garnished:salt_compound` (+ block) | `chemlib:sodium_chloride_dust` |
| `garnished:sugar_cube` | `supplementaries:sugar_cube` |
| `garnished:apple_cider` (bottle) | `farmersdelight:apple_cider` |
| `create_confectionery:hot_chocolate_bottle` | `farmersdelight:hot_cocoa` |
| `createcafe:caramel_syrup` (+ bucket) | `create_confectionery:caramel` |
| Garnished fan freezing | Create: Dragons Plus freezing |

Hidden (no source in the pack): 9 Garnished effect nuts, legacy Garnished items (dusk alloy/sheet, mortar and pestle,
ice bucket, base venerable delicacy, nut plant), Cafe teas/milk teas/syrups of 37 absent fruits (their recipes already
skip on empty tags), Cafe blood orange, mana berries, black coffee, FD debug pie and mug, Confectionery icon and spawn egg.

## Underground meals

Roast a wild cave carrot over a campfire. At the kitchen, simmer one arthropod with three more arthropods
or silverfish eggs. The same pot takes two bat wings for soup. Use cooked insects on bread. Wraps and
sandwiches share variety credit, as do plain and gilded nutritional bars.

A baked carrot gives one full patty. Three baked carrots and an onion make four small plates of carrot
loaf. Glazed arachnid limbs also serve four, with honey, rice and berries alongside the four legs.

The two Primordial roasts count as one preparation. In the Forlorn Hollows either cooked vesper strips
or a cooked gloom cut works in confit with fat, pure darkness and moth dust. Each cave still has its own
ingredients. Check both fillings at the pot and eat each plate of both feasts in Survival.

## Hooks needed (issue-ready)

1. Strip food-sourced mob effects
   - What: Core removes effects applied by eating (FD Comfort and Nourishment; Garnished dish effects; Cafe caffeine
     and crash; Confectionery sugar effects).
   - Why: the design cuts Comfort/Nourishment and wants table effects (verbs), not buffs; FD puts them in food
     components with no config switch.
   - Where: Core's eat handler (`LivingEntityUseItemEvent.Finish`, or `MobEffectEvent.Applicable` while a food finishes).
   - Done when: eating any FD, Garnished, Cafe or Confectionery food applies only calories, nutrients and its table
     effect; `pack/config/createcafe-server.toml` effectDuration can then go back to default or caffeine becomes a stamina verb.
2. RightClickHarvest pays Farming XP and draws soil (#101)
   - What: listen to RCH's post-harvest event, pay the crop's `skill_xp` and deplete soil as a break-and-replant would.
   - Why: soil depletion must match a break. (XP is done: RCH 4.7.2 on NeoForge posts `BlockEvent.BreakEvent` before
     each harvest, which Core's `WorkEvents` already pays at lowest priority; the soil draw should hook the same event.)
   - Where: Core farming listener (`exile/skill_xp`, soil model).
   - Done when: right-click harvesting a ripe wheat, FD, Garnished or Cafe crop pays the same XP and soil cost as breaking it.
3. Read `variety` in the food table
   - What: Core's variety score groups by the `variety` key when present, else by id.
   - Why: duplicates across mods (chocolate bars, milk teas, cakes, milkshakes, pie slices) should count as one flavour.
   - Where: `FoodTable.java` (unknown keys are ignored today) and the variety score.
   - Done when: eating three different chocolate bars counts as one flavour.
4. Rich soil, mulch and uberous soil as soil types
   - What: FD rich soil and rich soil farmland, Garnished mulch and Twilight's uberous soil read as fertile
     (high-nitrogen) soil or moisture cover in Core's soil model.
   - Why: FD's random growth boost is set to 0 so Core alone decides growth.
   - Where: Core soil model.
   - Done when: crops on rich or uberous soil grow faster through Core's nitrogen, not through the mods' own ticks.
5. Storage aging for food containers (#84)
   - What: Core's aging covers FD baskets and cabinets, Garnished sacks, FD and Quark crop crates (a crate ages like
     its crop) by each row's `group`.
   - Why: spoilage is Core's; these blocks hold food.
   - Where: Core storage aging.
   - Done when: food in a cabinet ages by the cellar rule and a crate of carrots ages like carrots.
6. Cook's Table drives the cooking pot (now the in-world vessel rule, #704; docs/kitchen-by-hand.md)
   - What: the Cook's Table loads FD's cooking pot in-world (right-click ingredients).
   - Why: skeuomorphic first; the pot's menu is a stopgap.
   - Where: Core kitchen (exile:kitchen).
   - Done when: a dish cooks without opening the pot's menu.
7. Station and level gates reach Create food recipes
   - What: Core enforces the ledger's Cooking levels on mixer, press, deployer, spout and fan food recipes.
   - Why: most Act 3 dishes are Create processing, not crafting.
   - Where: Core progression gate (`exile/progression/food.json`).
   - Done when: a mixer refuses a Cooking-20 dish for an owner below level 20.
8. Cutting-board salvaging into teardown (#37)
   - What: FD's `salvaging/*` cuts move to Core's teardown.
   - Why: one way to take things apart.
   - Where: datapack (remove `farmersdelight:salvaging/*`) once Core teardown exists.
   - Done when: salvaging is done at Core's teardown and the FD recipes are removed.
9. Space rations for Act 9
   - What: Act 9 needs portable rations (Creating Space's space food is cut).
   - Why: logical completion; space travel needs food that keeps.
   - Where: a Core item or a food row for an existing preserved dish, with `group: preserved`.
   - Done when: an Act 9 ration exists with a food row and a recipe at the Act 9 station.
   - State: done (#926). `exile_core:space_ration`: two cooked meats, bread and a plastic sheet at a ring-6 Cook's
     Table with a cold store make two; its food row is group `never`, so it does not spoil.

## Requests to other families

- **gear:** decide Tinkers modifiers for Backstabbing and the Garnished enchantments; Tinkers' bacon and cheese rows
  (`tconstruct` foods) should not duplicate FD bacon. (Dagger in `#c:tools/knife`: done by R12.)
- **vanilla:** drop vanilla pumpkin pie's crust-less recipe (FD crust version stays); keep 3-wheat bread as the Act 0
  bread (R11); `#minecraft:crops` is fine as is.
- **quark:** Simple Harvest off (RightClickHarvest); Quark's vanilla crop crates off (FD crates kept). Rope: settled by
  R4 (Supplementaries').
- **create-core:** Dragons Plus dye-fluid contact colouring off (Garnished dye blowing is the bulk dye); Dragons Plus
  bulk ending of cobblestone into end stone gated to Act 8; DnDesires freezing duplicates (one fan freezing); add
  `variety: chocolate_bar` to `create:bar_of_chocolate` in `foods/create.json`.
- **create-power:** Create Crafts & Additions straw merge into FD straw; Create Stats flour/toaster/cake overlaps with FD.
- **materials:** `#c:flours/nut` for `garnished:nut_flour`; one plant oil (`garnished:peanut_oil` vs others); confirm
  `#c:dusts/sodium_chloride` is the one salt and that something makes it before Act 3 (Garnished's limestone chain is Act 3).
- **nature:** Dynamic Trees species for Garnished nut trees; `#c:foods/banana` etc. tags for oritech banana, Twilight
  berries and Create Stats fruit so Cafe teas of those fruits turn on.
- **decor / every compat (#88):** complete nut and sepia wood sets.

## Wave 2 (29 Nov 2026)

- **R4, one rope:** `farmersdelight:rope` merged into `supplementaries:rope` (hidden); FD rope and rope-from-net recipes
  removed; rope fence, gate and safety net take `#c:ropes`; FD chest loot gives Supplementaries rope;
  `defaultTomatoVineRope = "supplementaries:rope"`.
- **R11:** bread from Create dough and the Act 0 three-wheat bread both stay (FD's own dough stays merged into Create's).
- **R12:** gear adds the dagger to `#c:tools/knife`, so the knife cut leaves no hole.
- **Holes:** cooking pot's wooden shovel (cut gear) replaced by `#c:rods/wooden`; `salvaging/leather_armor` removed
  (leather armour is cut). `check_holes.py --family food` is at zero.
- **Requests done:** food rows for Crafts & Additions honey and chocolate cakes (`foods/createaddition.json`), Design n'
  Desires' five milkshakes (`foods/dndesires.json`) and `oritech:banana` (`foods/oritech.json`); these mods had no
  foods file, so I created them, and rows already in a file are never overwritten.
- **Checked, no change:** crab meat, lionfish and Luminous Jelly rows (fine); `foods/create.json` (fine, but Create's
  `bar_of_chocolate` should carry `variety: chocolate_bar` like the Confectionery bars: create-core's file); Create's
  dough to bread is the R11 route; Quark crab legs and Supplementaries candy already have rows.
- **Declined:** Dynamic Trees Plus saguaro fruit has no edible drop (it drops the seed), so it gets no food row. Honey
  bread and honey porkchop (Complicated Bees) do not duplicate FD's honey dishes (honey cookie, honey-glazed ham), so
  no merge. Twilight jerky without salt stays as it is: drying meat alone is a real preserve, and salt curing is the
  gap listed below (cured meats).
- Generator: `tools/progression/generators/food/build_food.py` with `foods.py` (the older copies at
  `generators/build_food.py`, `generators/foods.py` and `generators/food/gen/` are first-pass scratch).

## Wave 3: consolidation (29 Nov 2026)

Worked `docs/progression/consolidate/food.md` and looked beyond it at the dishes, drinks, glazes, fluids and pastes of the
four food mods. Counts: 49 rows (38 merges, 9 cuts, 2 hides) plus one mechanic row for recipe routes, 47
duplicate dish recipes removed, 112 Cafe recipes retargeted.

Merges and cuts:
- **One molten sugar:** `createcafe:melted_sugar` (+ bucket) merged into `create_confectionery:caramel` (both are sugar
  heated in a basin); 112 Cafe tea, syrup and coffee recipes now take caramel; Cafe's sugar-melting recipe removed.
- **One route per Garnished dish:** Garnished shipped every dish twice (a crafting-table or Create recipe plus a cooking
  pot copy). The cooking pot (the kitchen) keeps the 35 dishes that were also crafted by hand (crafting copies
  removed); the 12 built by Create machines (mechanical crafting, sequenced assembly: blazing delight, ghandercken,
  grim stew, galvanic haunting, tangles, senile sweets) lose their pot copy. Garnished's pot recipe for illuminating
  cocktail made grim stew (mod bug): fixed.
- **Sweetened nuts are garnished nuts:** 9 sugar-coated nuts and the sweetened nut mix merged into the garnished
  (garnish-coated, already sugar) nut of the same kind; `garnished:sweetened_nuts` now points at `#garnished:garnished_nuts`
  so nutty melody still assembles.
- **Melted cinder nuts (9) cut:** they fed only the effect nuts removed in wave 1 (replaced by the cinder nut).
- **Chocolate candies 16 to 4:** the `_1/_2/_3` candies (the same chocolate shell on a chocolate, white or ruby bar)
  merged into the one candy per chocolate, filled on caramel; 12 recipes removed. Legacy dark chocolate candy and
  glazed berries hidden (black chocolate is the dark one).
- **Colour variants:** 5 venerable delicacy colours merged into one (`_red`, the sequence takes any coloured mastic
  paste); 6 mastic-coated slime drops merged into the plain slime drop.
- **Lookalikes:** `garnished:dragon_breath` (+ bucket) merged into Create: Dragons Plus' fluid (Garnished's own bottle
  filling and emptying removed; its recipes read `#c:dragon_breath`). Ender dust: see Wave 3b (the merge
  went the other way).

Kept, with reasons (every remaining consolidate line):
- Pumpkin Pie: `farmersdelight:pumpkin_pie` is the placed block of vanilla's item (different job: a pie on a table).
- Chains kept because each step is a different machine or the point of the recipe: cocoa crushing then pressing
  (Confectionery), raw boba compacting then mixing, iced-coffee cup deploying then filling, oreo dough pressing, then
  smoking, then the oreo sequenced assembly (Cafe), bristled flour crushing then the tortilla press, coral wrapping
  pressing, fiendish spore, nut nacho and yam-o-glow compacting, hollowed chorus milling, wheat graze mixing (each feeds a
  pot dish), glow ink roll and pecan pie (whole and slice: the slice is the serving), nut boat to chest boat (vanilla
  pattern).
- Glazed berries and marshmallows per chocolate (Confectionery's chocolate matrix) and Garnished's garnished, honeyed and
  chocolate nut coats stay: each is a different glaze verb, and the food table's `variety` key already counts each
  family as one flavour.
- Create-automated FD items (FD's own Create pie crust and chocolate pie, Garnished's mixer cider and Confectionery's
  hot chocolate bottled as FD drinks) stay as the Create rung of a kitchen item, at a later act.

Checks: `build.py --check --coverage food` 0 food errors, 0 uncovered (other families' rows had errors mid-wave);
`check_datapacks.py` OK. `check_holes.py --family food` lists 7 lines that are not holes: 6 "empty-tag #c:milk" are
fluid-tag ingredients (`neoforge:tag` fluid, filled by NeoForge's `c:milk` fluid tag; the checker reads them as item
tags), and the lavender tea recipe names `biomesoplenty:lavender` under a `mod_loaded` condition (it never loads).

Requests: **create-core:** Dragons Plus' dragon's breath fluid is the one; tag `variety: chocolate_bar` on
`create:bar_of_chocolate` and `variety: glazed_berries` on `create:chocolate_glazed_berries` in `foods/create.json`.

Design call: **Garnished dishes in the pot or by hand.** Options: keep both routes; keep the crafting table; keep the pot.
Recommend the pot (the kitchen station, Cooking skill, skeuomorphic), except where Create assembly is the dish's point.
Default applied: pot.

## Wave 3b: frameworks (29 Nov 2026)

- **One plant oil:** `garnished:peanut_oil` (bottle and fluid) and its bucket merged into `createdieselgenerators:plant_oil`.
  Garnished's peanut mixing makes Diesel's plant oil; the peanut cinder sandwich takes `#c:plantoil`; the peanut oil
  bottle fill/empty, its Crafts and Additions burning recipe (fuels come from the fuel table) and its extruder dripstone
  recipe are removed.
- **One dye catalyst:** the 16 `garnished:fan_processing_catalysts/dye/<colour>` fluid tags are replaced by
  `#c:dyes/<colour>` alone (mastic resin is no longer a second dye fluid); the 16 block tags are emptied (Create
  Connected's catalyst blocks dropped). Base zultanite now dyes by fan (16 new `garnished:dye_blowing/garnished/<colour>/zultanite`
  recipes); its cut and polished forms follow by stonecutting. Dye blowing is the one bulk dyer for every set.
- **Integration carried into the generator:** Garnished's crushed ender pearl is the survivor of `#c:dusts/ender_pearl`
  (storage merges AE2's ender dust into it); food's milling rewrite to `ae2:ender_dust` is gone and the row is `keep`
  (Garnished recipes still read the tag). `garnished:dye_blowing/quark/*` (80) are off: Quark's framed glass is
  merged into Create Framed's.
- Checks: `build.py --check --coverage food` 0 errors, 0 uncovered; `check_datapacks.py` OK; `check_holes.py` unchanged
  (the same 7 explained lines: fluid-tag `#c:milk` and the never-loading lavender tea).

## Cultural Delights (29 Nov 2026)

Job: world cuisines (tacos, burritos, curries, rolls, pickles, cocktails) from its own crops. Cook's Collection is
not in the pack.

- **Crops kept (CD owns them):** cucumber (swamps), beans (dark forests, swamps; vines on a rope or stick), lemon trees
  and agave (savannas), mint (mountains): Act 1. Eggplant and avocado (jungles): Act 3, with their dishes. Salt
  deposits in dripstone caves (Act 0); spikes regrow on salt blocks. Season tags under `culturaldelights:seasons/*`.
- **Merged (one item each, recipes on the kept item's tag):** corn, kernels, crate and wild corn to Farm & Charm (CD's
  wild corn biome modifier off); butter to `farm_and_charm:butter` (`#c:butter`); cheese to B&C flaxen cheese; beer,
  vodka, mead, rum, bloody mary to B&C; cider to FD; wine and glow wine to Vinery; marshmallow and the sticks to
  Confectionery; squid and calamari to Miner's Delight; cinnamon to Expanded Delight's tree; ginger to Ube's Delight;
  sunflower seeds to Spawn; salt to ChemLib (Almost Unified already covers it). Cooking oil stays as the bottle of
  Diesel's plant oil (a beverage row).
- **The vat is cut** (the B&C keg is the one fermenter). CD's own drinks are keg recipes: a cold keg chills (cola, ice
  cream, margarita, mojito), a warm keg distils (brandy, gin, tequila, whiskey, lemon liqueur on vodka, butterbeer on
  beer); ginger beer, vinegar, pickles and pickled eggs ferment plain. Tofu moves to the cooking pot. Acid hidden.
- **Drinks are fluids (#659).** Each of CD's own drinks (cola, ginger beer, lemonade, tequila, gin, brandy, whiskey,
  lemon liqueur, butterbeer, mojito, margarita) is an Exile Core fluid of the same name (`food/Beverages` FLUIDS): the
  keg makes 250 mB of it in place of a bottle (no glass bottle in the keg; the margarita now chills on tequila as its
  base fluid), and the beverage table pours it into a glass bottle at the keg, fills a bottle at a spout and empties
  one at a drain. Lemonade stays a cooking pot dish that a drain can turn back into fluid.
- **Removed second routes:** nine tofu stand-ins, milk from beans, raw pasta, the baked eggplant parmesan plate (the
  feast serves it), the vat's poisonous potato and rotten tomato. CD overrides FD's pie crust to need its butter, so
  `culturaldelights:pie_crust_alt` now carries FD's own recipe (wheat around a milk) until that override is lifted.
- **No emeralds:** magic beans take glow berries in place of the emerald. CD's farmer villager emerald trades (code,
  `VillagerTradesEvent`: an emerald for its crops) become coins through Exile Core's `shop/MerchantCoins` (#640), like
  every other merchant's; an offer of a cut item is dropped (#660).
- **No eat effects (#660):** `exile/food_effect_strip/culturaldelights.json` (Exile Core `food/FoodEffectStrip`,
  `mixin/EatEffectMixin`) skips every effect a CD food would apply when eaten (cheesy, intoxication, speed, FD comfort
  and nourishment, and its few harmful ones: raw-food poisoning is Core's one mechanism). The mechanism is the food
  family's hook 1 (#84): one file per mod, with a `keep` list for exempt foods.
- **The oven** stays as a kitchen oven for its own bakes (muffins, crackers, wafer, rustic loaf, sausages and mash,
  chips with cheese, the butterscotch pie). Its copies of FD, B&C and Create dishes are other namespaces' files
  (request to remove them).
- **Core data:** `foods` (83 rows; complex plates carry table effects; spirits never spoil), `beverages` (cooking oil
  and the eleven drinks),
  `skill_xp` (farming), `furniture` (oven, cabinet, counters), `alchemy_ingredients` (mint, agave), `garbage` (bowl
  and plate dishes). No `kitchen_recipes`: the dishes are made on FD stations, which the Cook's Table drives.
- **Market:** `culturaldelights:commodities/produce` and `/meals` tags, for exile_commons to include.

Requests: remove CD's 40 oven copies in `farmersdelight`, `brewinandchewin` and `create`; restore FD's pie crust and
mutton wrap, the vanilla squid loot (ink), the fermented spider eye (CD makes it vat-only: a hole now the vat is cut)
and the three vanilla stews CD removes; `c:seeds/corn` gets F&C
kernels; kitchen tags get the oven, cabinet and counters; RCH blacklist gets the bean vines; Serene Seasons tags
include CD's season tags; nature adds Dynamic Trees species for lemon and avocado; Every Compat completes the three
woods.

Design calls: **one oven** (CD's or the Let's Do stove; recommend the Let's Do stove if it stays, default: CD's kept
as the kitchen oven). ~~**Drinks as fluids**~~ done (#659): Core registers the fluids, so the default of bottles is
retired.

## Food family gaps (logical completion)

- Fruit: apples have no dried apple, jam or tart; sweet/glow berries no juice, jam or dried; melon no dried or jam;
  cashew apple and prickly pear only one dish each.
- Grain: wheat has no porridge; rice has no flour, dough, bread or porridge.
- Milk: no cream or butter outside Petrolpark; cheese only Tinkers and Garnished almond cheese; no goat or sheep milk.
- Meat: no cured or smoked beef, chicken, mutton or fish (only FD smoked ham); polar bear and tenebrous meat are only
  raw/cooked; jerky only Twilight's.

## Design calls

1. **Knives become Tinkers daggers.** Options: keep FD knives as kitchen tools (not weapons); cut to the dagger. Recommend
   cut (rule 6; a dagger is the knife). Default applied: cut, dagger tagged as a knife. Needs the gear family's tag.
2. **Dough is Create's.** Options: keep FD hand dough (wheat + water, Act 0); merge into Create dough (flour, millstone).
   Recommend merge (one dough; the millstone is cheap and hand-cranked). Default: merged; Act 0 bread is vanilla's.
   R11 keeps both bread routes (Create dough and three wheat) for now as a call for Ian.
3. **Zultanite generator.** Options: keep extruding as a decor generator; replace with finite compacting. Recommend keep
   (it is Create's cobblestone generator for a dye palette) and strip every resource it could become. Default: kept.
4. **Garnished's Create cider and hot chocolate as automation of FD drinks.** Options: two recipes per drink (kitchen
   pot and Create mixer) or one. Recommend both (the mixer is the Act 3 rung of the same drink, like a press for a
   crafting recipe). Default: both, bottling into the FD item.
5. **Cafe effects.** Options: config minimum now and strip later; keep caffeine as a stamina verb. Default: duration 1
   and the strip hook; caffeine-as-stamina left for Core.

## Unfinished or unverified

- Calorie and nutrient numbers are first-pass defaults (scaled to vanilla.json's 120 kcal per hunger point).
- Food rows for hidden Cafe milk teas stay in the table (harmless).
- Recipe rewrites were checked against the index, not loaded in game; Dragons Plus freezing's `count`/`chance`
  fields follow Create 6's processing output format.
- Integration: the ender dust merge cycle is resolved for Garnished's crushed ender pearl (storage's direction). Food's milling rewrite to ae2:ender_dust is removed. Carry this into the food generator before re-running it.
- Integration (wave 3, quark's request): the garnished:dye_blowing/quark/* recipes are off, because Quark's framed glass is merged into Create Framed's.

## Expanded Delight and Kaleidoscope Cookery (29 Nov 2026, #590)

Generator: `tools/progression/generators/food/fit_kitchen_mods.py --index DIR` (re-runnable; it owns these two mods'
rows in `ledger/food.csv` and lists every data pack file it writes in `fit_kitchen_mods.json`). The calls are in
`DESIGN-CALLS.md` ("mods added 2026-11-29: Expanded Delight, Kaleidoscope Cookery..."), items 1 to 4.

- **Expanded Delight** (99 items): crops and cinnamon wood at Act 0 (Farming, Logging), rock salt at Act 0 (the first
  salt, now ChemLib's), and the juicer, casks, jams, cheese and dishes at Act 1 in the kitchen. The sweet roll merges
  into Create's, the crushing mallet is cut, and its extra FD dough recipe is off.
- **Kaleidoscope Cookery** (242 items, 663 recipes): its dishes sit at the act of their latest ingredient (Nether
  dishes Act 4, sculk Act 6, chorus and dragon's breath Act 8, the rest Act 1). There are 15 merges and 16 cuts (the kitchen shelf needs the cut dispenser), 4
  hidden crop blocks and 269 station recipes off. Its 14 cuts are on FD's cutting board, oil comes from Create milling,
  the Tinkers dagger is in its kitchen-knife tag, and its furniture stays with the decor looks pass (`ledger/decor.csv`).
- **Left as shipped, for later passes:** Expanded Delight's peanut beside Garnished's (both are `#c:crops/peanut`;
  Garnished's own recipes still name its peanut), its cinnamon beside Create Stats' (create-power family: merge into
  `expandeddelight:cinnamon`), its apple juice beside Vinery's (#580), and its cheese beside Meadow's and Brewin' and
  Chewin's (DESIGN-CALLS item 4). Kaleidoscope's crops still appear where its village crop processor places them.
- **Food table (#662).** `exile/foods/expandeddelight.json` (52 rows) and `kaleidoscope_cookery.json` (108) are
  written by `tools/progression/generators/food/fit_kitchen_foods.py`, one row per edible item the ledger keeps. Each
  dish is read from its recipe by `dish_stats.py` (its ingredients' rows summed per serving, then its technique:
  simmer, fry, steam, bake, roast, press, brew, split or assemble), so dishes differ as their ingredients do;
  complex dishes get the table effect their name or main ingredient says. Produce, cask cheese, teas and the wok's
  failures have hand rows (`OVERRIDE`), and the rice bowls are their stir-fry plus cooked rice. `dish_stats.py` is
  general: any generator can read its dishes the same way (#747).

## Kitchen by hand (29 Nov 2026, #703)

Ian: culinary tasks in the world, with stations. Every grid dish (campfire, cooked and complex tier, plus 11 named raw
prep recipes) is now the Prep Table's (`exile_core:prep_table`), which trains Cooking and stamps the grade. Core's
mortar and pestle (the alchemy one) grinds wheat to flour on the table (the Act 0 flour, #169); Garnished's stays
hidden. Ube's baking mat, Farm & Charm's crafting bowl, Meadow's cheese form and the Smoker mod's station join the
kitchen by tag. Design and the station-per-job table: `docs/kitchen-by-hand.md`; calls: its § Design calls.

## Wave 4: Vinery, Ocean's Delight, Alex's Delights (29 Nov 2026)

Generator: `tools/progression/generators/food/build_food_delights.py --index DIR` with `delights_data.py` (replaces only
these four mods' ledger rows; the createcafe grape and lavender rows are edited in place). Run it after
`build_food.py`, which rewrites the same seven Create Cafe recipe files and the ledger. 274 rows; coverage 186/186
Vinery, 25/25 Ocean's Delight, 52/52 Alex's Mobs Delight, 36/36 Alex's Caves Delight.

**Vinery (#572, Ian's lean plan).** Brewin' and Chewin's keg stays the one fermenter; Vinery's fermentation barrel makes
and ages wine only (Act 1, planks and iron hoops at the carpentry bench, like the keg). Wine stays a bottle (the age is
on the bottle) and never spoils; grapes spoil fast (2 fresh, 5 rotten days). Wild grape bushes stay (Act 0, Farming XP
on ripe bushes); the grapevine pot stomps juice (Act 0).
- One cider, one mead: the apple press, apple juice and mash are hidden (their mashing and fermenting recipes removed);
  Vinery's cider and apple wine merge into `farmersdelight:apple_cider`, its mead into `brewinandchewin:mead`. Jellie
  wine took apple wine; it takes clark wine now.
- Trees off (Dynamic Trees owns trees): `add_apple_tree` and `add_cherry_tree` biome modifiers are `neoforge:none`.
  The apple wood and the dark cherry wood sets are cut to vanilla oak and cherry; Vinery's cellar furniture (table, big
  table, chair, cabinet, drawer, shelf, barrel, beam, floorboard) is kept on vanilla cherry planks. Cherries have no
  source now: cherry, cherry bag, rotten cherry and the four cherry wines are `hook` until Dynamic Trees cherry leaves
  drop `vinery:cherry` (nature request).
- Winemaker off: wandering winemaker and mules off (`spawnChance 0`, `spawnWithMules false`), the winemaker villager's
  five trade levels emptied (rule 8). Winemaker apron, leggings and boots cut (Tinkers armour); the straw hat is a
  vanity hook. The Completionist Banner keeps its trophy row; its buff aura is off and the netherite smithing copy
  (a duplicator) removed. Wine bottles: two glass bottles make two, not four.
- Wine effects are kept (aging is Vinery's verb and strengthens them), minus Mojang Noir's experience effect (rule 8)
  and the merged drinks' entries (`pack/config/vinery-common.toml`). Design call below.
- Furniture: lattices (decor), wine racks (small/mid/big storage, kitchen), wine box, storage pot, the cherry cellar
  furniture, stackable log and the banner (`exile/furniture/vinery.json`; `check_furniture.py` passes).
- Unfinished in the mod (no block or recipe): crimson and warped lattices, basket, flower box, big flower pot, big
  bottle, applesauce, loam: hidden.

**Ocean's Delight (#577).** Squid tentacles (dagger kills, through the mod's Farmer's Delight loot modifiers that read
`#farmersdelight:tools/knives`), fugu and stuffed fish are Act 0-1; guardian and Elder Guardian dishes are Act 5 (ocean
monuments; the Elder Guardian is an Act 5 boss). Guardian soup is a complex feast with `taut_line`. Stuffed cod took
Farmer's Delight rope (merged): it takes `#c:ropes`. No Tide overlap (Tide adds no squid, fugu or guardian food).

**Alex's Mobs and Alex's Caves Continued Delight (#575).** Every dish has a food row; acts follow each source mob's act
in `fauna.csv`. No input of either mod is cut, so no dish is dead. One fat: `amcdelight:animal_fat` and
`accdelight:cave_tallow` merge into `naturalist:fat` (the fauna family's lard and blubber); the cuttings that made them
give it and the confits and jerkies take it. Radgill jerky's sulfur is `#c:dusts/sulfur`, irradiated goulash's uranium
is `#c:nuggets/uranium` (Act 8, uranium's act; #574's one uranium), magnetic marrow stew's iron nugget
`#c:nuggets/iron`. Alex's Caves dishes take their cave's act from the depths family (#574, `CAVE` in `delights_data.py`): Primordial 2,
Magnetic 3, Abyssal 4 (gossamer worm grubs), Candy 5, Forlorn and the Forsaken's pure darkness 6, Toxic 8.
Configs: dish effects off in both (no food buffs; complex dishes carry table effects), Alex's Mobs Delight's
`alwaysEdible` off, Alex's Caves Delight's raw-meal sickness off (Core's raw-food poison chance is the one mechanism).
Their butchery (a raw cut from mobs with no meat drop) stays.

**Food holes fixed.** `createcafe:mixing/lavender_tea_mixing` named `biomesoplenty:lavender` (not in the pack): it
takes `minecraft:lilac` now, unconditioned, and the Druidcraft and Abundance copies are removed; lavender tea and milk
tea are no longer hidden. `grape_tea_mixing` takes `#c:grapes` (Vinery) and its three copies are removed; grape tea
and grape milk tea are no longer hidden. `create:campfire_cooking/bread` makes `exile_core:ash_flatbread`, which is
real: Exile Core registers it in `food/campfire/CampfireRegistry.java` (`ASH_FLATBREAD`, wired from `ExileFood`); the
checker flags it only because Exile Core is not in the content index (create-core: no recipe change needed; tooling:
index Exile Core's registered ids).

Checks: `build.py --check --coverage food` 0 errors, 0 uncovered; `check_furniture.py` 0 violations;
`check_datapacks.py` OK; `fixup_datapack.py` 0 fixes; `check_holes.py --family food` lists 6 Create Cafe recipes under
`neoforge:mod_loaded` conditions for mods not in the pack (Atmospheric, Cultural Delights, Neapolitan): they never load.

Design calls (defaults applied):
1. **Vinery wine effects.** Keep them (aging's payoff; wine exempt from Core's food-effect strip, #84), or strip them like
   every food and let aging feed Core's quality grade (hook). Default: kept, experience effect removed.
2. **Dark cherry furniture.** Keep Vinery's cellar furniture on vanilla cherry wood, or cut it with the wood (Handcrafted
   and Macaw's cover tables and chairs). Default: kept (Ian's plan names cabinets).
3. **Lavender stand-in.** Lilac for lavender tea, or keep the tea hidden. Default: lilac.

Requests:
- nature: Dynamic Trees cherry leaves drop `vinery:cherry` (unhooks cherries and four wines); Serene Seasons: the eight
  grape bushes and seeds into `sereneseasons:summer_crops` and `autumn_crops` (block and item tags).
- materials (`c:` tags): `#c:foods/grape` and `#c:crops/grape` hold `#c:grapes`; `#c:storage_blocks/grape` the grape
  bags; `#c:foods/jerky` adds `amcdelight:tendon_jerky` and `accdelight:radgill_jerky`; `#c:foods/raw_fish` and
  `cooked_fish` the fillets, slices and tentacles; `#c:foods/raw_meat` and `cooked_meat` the cuts; `#c:foods/soup` the
  bowls; `#c:foods/banana` adds `#c:fruits/banana`.
- exile_commons: merchants and townsfolk sell Vinery wine for coins.
- decor: Every Compat entries for `vinery:dark_cherry` off (the wood is cut).
- brewing: none (Vinery never touches the keg).
- pack: `pack/config/vinery-common.toml`, `amcdelight.json`, `accdelight.json` are new: `packwiz refresh` for
  `pack/index.toml`.
- matrix: `docs/progression/matrix/food.json` lacks subsystems for the four mods (`check_matrix.py` lists them unplaced).

Hooks (issue-ready): Cooking XP for stomping and for the barrel finishing a wine (#497); Core's food-effect strip (#84)
must exempt wine; Bestiary: no new mobs (the mule and winemaker are cut).

In-game checks (game slot): the barrel recipe and a wine from juice; jellie wine with clark wine; no apple or cherry
trees in a new world, wild grapes present; winemaker absent, winemaker villager with no trades; Ocean's Delight
tentacles on a dagger kill; `amcdelight.json`/`accdelight.json` read from `config/` (CodxLib); lavender and grape tea in
EMI; the dark cherry cabinet crafts from cherry planks.

## One kitchen, 1 Dec 2026 (#1384)

- **Cultural Delights' oven stays as the kitchen's six-slot oven** (Ian, 2026-12-01, by card). The pass had cut it
  for Farm & Charm's stove and moved its nine bakes there; the stove has three slots, so five of them lost an
  ingredient. That is undone: the oven keeps its own bakes (`culturaldelights:baking`) and the stove bakes its own.
  Two ovens, two jobs: the stove's three slots and the heat under a pot, and the oven's six slots for the big bakes.
- **Kaleidoscope's teapot stays, with its verb**: tea by the cup, steeped from a tea bag in a placed pot over any heat
  source and poured in the world. Seven teas come only from it. The kettle steeps leaves into bottles.
- **Expanded Delight's cask is the one cheese maker** (Ian, 29 Nov). Cultural Delights' merged cheese now points at the
  cask's wheel and slice, since the keg's flaxen cheese it pointed at merges there too (`families/brewing.md`).
- **Exile Core:** the kitchen's oven tag names the oven, Farm & Charm's stove and Candlelight's stoves, its dairy tag
  names the casks (it named Meadow's cut cheese form), and the furniture rows of the cut pot and Jam Pot are gone.

Open: `CheeseFormWorkMixin` and `CheeseFormTakeMixin` still pay Cooking XP at Meadow's cut cheese form, and nothing pays
it at the cask; `docs/kitchen-by-hand.md` still names the form as the cheese station.

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **Cultural Delights' salt block is the pack's one salt block.** Hexalia's (nine salt packed, no other job) is
  merged into it (magic.md).

## Duplicate dishes and staples, 1 Dec 2026 (#1590)

The same dish or staple under two ids is one now (rule 1); the Let's Do side is in `letsdo.md`.

- **Cooking oil is Cultural Delights' bottle.** Rustic Delight's bottle merges into it and its pot recipe is off;
  `#rusticdelight:cooking_oil` takes the pack's bottle, so Rustic Delight's six fried dishes still cook.
- **Fried fish is Crabber's Delight's** (the fish sandwich takes it); Rustic Delight's is merged.
- **One cherry, Vinery's.** Seed Delight's cherry and its crate merge into Vinery's cherry and bag. Cutting cherry
  leaves on the board gives Vinery's cherry, so the cherry is Act 0 again, and Seed Delight's jam jar, cherry pork,
  ice cream and mousse take it (`ingredient_swaps/loose_kitchen.json`).
- **One marshmallow, Create Confectionery's**, from Act 0: Camping's hand recipe makes it.
- **Wheat dough had a hole.** Farmer's Delight's wheat dough was merged into Create's dough on 29 Nov, but five recipes
  still asked for it by id and two still made it. They take any wheat dough now (`#c:foods/dough/wheat`: the swap table,
  and an override for Delightful Creators' dumpling line); the Recipe Tome cuts back into Create's dough and the
  Tinkers casting recipe for it is off.
- **Avocado tea is offered.** Its rows hid it as "a fruit the pack lacks", but Create Cafe's own recipe mixes Cultural
  Delights' cut avocado, so it could be made all along.
- **The Foodgeist no longer gives mithril cheese**, which is cut (`data/farmers_spell/loot_table/gameplay`).
- **98 dead food rows dropped** from `exile/foods/` (rows for ids the ledger cuts, hides or merges), after checking
  that no live recipe, loot table or loot modifier still gives one.

Not merges: Goety Delight's baklava (a necromancer's ritual) beside Garnished's (the mixer), Farmer's Spell's Butter
Beer (the arcane pot) beside Cultural Delights' butterbeer (the keg), Kaleidoscope's steamed bamboo tube rice beside
Trail and Tales Delight's pot-cooked one, and Rustic Delight's pancake beside Supplementaries': different
ingredients, stations and food values. Create Cafe's mango and peach tea are fluids; Fruits Delight's are bottles.

Open: two lemons (Cultural Delights' tree and Fruits Delight's bush), two bananas, two clam chowders and two
blueberries each need a ledger outside this family or a loot table of Exile Core's; six of Farmer's Spell's drinks have
calories between 20,470 and 81,500 in `exile/foods/farmers_spell.json`. (The lemons and bananas are settled below.)

## One banana, one lemon, 1 Dec 2026 (#1403, Ian's cards)

Ian answered two of the open look-alikes by card. The sunflower's side is in `letsdo.md`, `fauna.md` and `vanilla.md`.

- **The banana is Alex's Mobs'** ("Alex's Mobs' banana"). `fishofthieves:banana` is a `merge` row into
  `alexsmobs:banana` (fauna's row has the verb), as `oritech:banana` is (late-tech). The banana plant still grows on
  its island and in sparse jungle, and its ripe clusters give Alex's banana
  (`data/fishofthieves/loot_table/blocks/ripe_banana_cluster.json` and `ripe_banana_cluster_plant.json`). The seapost
  barrel rolls it, and the two chest pools Fish of Thieves adds in code (shipwreck supply and jungle temple,
  `FOTLootManager`) are swapped by a loot modifier, `data/fishofthieves/loot_modifiers/one_banana.json` (Mantle's
  `replace_item`, registered in the pack's `global_loot_modifiers.json`). The food row is the one in
  `exile/foods/alexsmobs.json`; `foods/fishofthieves.json` held only the banana and is gone. No recipe took a banana by
  id: the sliced banana takes `#alexsmobs:bananas`, Create Cafe's banana tea `#c:foods/banana` or `#c:fruits/banana`.
- **The lemon grows on the tree** ("One lemon, on the tree, and move the lemon slice to that lemon"). The kept id is
  `fruitsdelight:lemon`: the Dynamic Trees lemon's fruit block drops it (Exile Core
  `loot_table/blocks/lemon_fruit.json`), and it is still the lemon the board cuts into the slice. Fruits Delight
  names its lemon in code and in data only it reads (a chest-find loot modifier, a wandering-trader offer, and
  `#c:foods/fruits/lemon` under the slice, jam, tart, cookie and juice), while Cultural Delights' lemon was named only
  by the tree's fruit table and its crate, so moving the tree's drop left nothing behind. `culturaldelights:lemon`
  and `culturaldelights:lemon_crate` are `merge` rows (their two crate recipes are off), the produce commodity tag
  names the kept lemon, and `culturaldelights:fruiting_lemon_leaves`, which nothing has placed since #812, is hidden.
- **The lemon bush is cut**: `fruitsdelight:lemon_tree`, `fruitsdelight:lemon_seeds`, the wild patches
  (`data/fruitsdelight/neoforge/biome_modifier/lemon.json`, off like the apple and cranberry beside it) and the grid
  recipe that turned a lemon into seeds (`recipe_rules/loose_orchard.json`). The cutting board gives four slices and
  no seed (`data/fruitsdelight/recipe/cutting/lemon.json`); the tree grows from its own pip.
- **The lemon is Act 2 now, and the jams with it.** Every Fruits Delight jam takes a lemon slice in both of its
  recipes, so the 21 jams (chorus jam stays Act 8), their blocks, the jellos, jam bread, the hawberry roll, mango
  salad and fig pudding move from Act 1 to Act 2, with the lemon slice, juice, tart and cookie. The jams and the
  lemon's own dishes have exact rows: `act_audit.py` reads the first glob that matches an id, `build.py` the last.
  Bakery's pudding stays Act 1 (chocolate jam). Cultural Delights' lemonade, muffin, liqueur, mojito and margarita
  were Act 2 already and Create Cafe's lemon tea Act 3.
- **Food rows.** Fruits Delight's lemon row stays (80 kcal); Cultural Delights' (20 kcal) is removed with the merge.

Defaults to overrule: a cut lemon gives no pip (it could give one `exile_core:lemon_seed`); a lemon can still turn up
in a village, igloo or shipwreck chest (Fruits Delight's `chest_fruits_and_saplings` modifier, one roll in twenty, one
item of sixteen) or in a wandering trader's offer before the player reaches a savanna.

Outside this family's files, for whoever holds them: `tools/progression/generators/nature/dt_woods/culturaldelights.json`
still says the lemon fruit's item is `culturaldelights:lemon`, so a rerun of `dt_species.py` would write the old drop
back, and `trees/exile_core/fruits/lemon.json` (`item_stack`, the fruit block's pick) still names it;
`tools/bestiary/flora.csv` line 192 and `taxonomy/flora/fruitsdelight.json` name the cut bush and seeds as the Lemon
species; `exile/skill_xp/fruitsdelight.json` still has the bush. Create Cafe's four syrups (banana, raspberry,
strawberry, vanilla) read `neoforge:fruits/*` tags that nothing fills, so they cannot be mixed.
