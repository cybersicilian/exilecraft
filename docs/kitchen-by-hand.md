# Kitchen by hand: culinary tasks in the world

Ian, 2026-11-29: "I would like certain culinary tasks to be more diegetic as well as part of the culinary system (and
have culinary stations, etc.)". His answers on the question card the same day:

- **Hand verbs:** all four, meaning dough (knead and roll), grinding (mortar and pestle), dairy (churn and press), and curing
  and smoking meat.
- **Grid food:** every dish made in the crafting grid moves to a Prep Table.
- **Vessels:** one in-world vessel rule for every cooking vessel that opens a menu.
- **Stations:** mods first (one installed mod's station per job), and Core builds only the missing ones.

Design rules this follows: `docs/progression/README.md` § "Rules every family follows", above all rule 1 (one mod per
job) and rule 4 (skeuomorphic first). The design calls are at the end of this file (§ Design calls).

## The rule

Every culinary task happens on a kitchen surface in the world, never in a menu or the plain crafting grid. Each one
goes through `Cooking.dishCooked`, which pays Cooking XP and stamps the batch day and the cook's grade, and each
surface joins the Cook's Table's kitchen through an `exile_core:kitchen/<kind>` block tag. A finished kitchen is a room
of appliances you can see and use.

## One station per job

| Job | Station | From | State |
| --- | --- | --- | --- |
| Assemble dishes (sandwiches, salads, pastries, bottled drinks) | **Prep Table** | Core | Built: `exile_core:prep_table` station file |
| Knead dough | Prep Table (flour and water laid out) | Core | Built: Create's crafting dough is the table's |
| Roll dough flat | Ube's Delight baking mat with the wooden rolling pin | Ube's Delight | Kept by #598; joins the kitchen as `prep`; Cooking XP still to hook; Bakery's second pin is settled in #579 |
| Cut | Farmer's Delight cutting board with the Tinkers dagger | Farmer's Delight | Already in-world; Cooking XP still to hook |
| Grind | Core's mortar and pestle (the alchemy one) on the Prep Table | Core | Built: wheat to flour, the Act 0 flour (#169); Garnished nuts shelled (#709); chili, cinnamon or ginger to spice mix, the Act 2 curries' seasoning (#1373) |
| Stir and mix, butter | Farm & Charm crafting bowl | Let's Do | Joins the kitchen as `prep`; fit in #579 |
| Make cheese | Expanded Delight's cheese cask | Expanded Delight | The kitchen's `dairy`: milk in, a wheel out by hand; the one cheese maker (DESIGN-CALLS food item 4 cut Meadow's cheese form for it; #1384) |
| Cure meat with salt | **Larder** | Core | Built (#706, [food-systems.md](food-systems.md) § The slice): salted cuts hang on four hooks and cure after three cool days |
| Smoke meat and fish | Let's Do Smoker's smoking station | Smoker | Joins the kitchen as `smoker`; fit in #579. Spice mix used on it rubs the meat or sausage it holds: smoked, it comes out spiced (`food/Spicing`, #1402) |
| Dry | Twilight Forest drying rack | Twilight Forest | In-world already; Cooking XP (#169) |
| Stew, soup, pot dishes | Farmer's Delight cooking pot | Farmer's Delight | Menu: goes in-world by the vessel rule |
| Fry and grill | Farmer's Delight skillet (placed) and stove top | Farmer's Delight | In-world already. What they cook is stamped, keeps the raw item's loads and pays Cooking to the last player who used the block (`SkilletDishMixin`, `FarmersStoveDishMixin`, `SurfaceWork.beginHot`, #3327; not compiled or played yet). The skillet held in the hand is not hooked |
| Ferment, brew, tea | Brewin' and Chewin' keg, Vinery barrel, HerbalBrews kettle | Those mods | By hand, no menus (#498, #2561) |
| Keep cold | Ice box, then cold room | **Core gap** | #84 |

## The Prep Table

`exile_core:prep_table` is the crafting stump's grid on a butcher's block. It is the same block code, but it works by its own
station file (`data/exile_core/exile/stations/prep_table.json`):

- It owns every shaped and shapeless recipe whose result has a food-table row of tier campfire, cooked or complex
  (`"output_food_tiers"`, a new station-file selector), plus a short list of raw prep recipes (stuffed cod, turducken,
  bratwurst, Create's dough). Crate and sack unpacking stays at the stump. A new food mod needs no station line.
- What it makes goes through `Cooking.dishCooked` (skill `cooking`), so the dish trains Cooking and carries the cook's
  grade. Cells of ring 3 cost copper, as on the stump. The recipe-card rack works as on the stump.
- It is the kitchen's `prep` appliance, so a Cook's Table beside it counts it.
- Recipe: two planks over a wooden frame and a log, at the stump. Its art is a placeholder (stripped oak) until the block-art pass.

Counted from the installed jars on 2026-11-29: 175 dish recipes move (106 cooked, 60 complex, 9 campfire). 62 raw-tier
grid recipes stay, and 11 of those are named for the table.

## Handwork: tools on the board

`food/kitchen/Handwork` reads `data/<ns>/exile/handwork/*.json`. To use it, lay an ingredient on a Prep Table cell and use a
kitchen tool on that cell. Each use is one stroke: crumbs fly and the tool sounds, and a progress cue shows what the
ingredient will become. After the recipe's strokes the ingredient turns into its worked form in place. That spends
calories, trains Cooking and wears the tool. The tool is an item tag (`exile_core:kitchen_tools/<tool>`), so another mod's
tool joins by tag. Strokes in progress are not saved; a restart loses a half-ground handful.

First row: `#c:crops/wheat` under the pestle (`exile_core:mortar_and_pestle`, the same mortar alchemy grinds herbs with) becomes
`create:wheat_flour` in 6 strokes. That is the Act 0 flour the millstone automates at Act 3. Each Garnished nut (ungarnished)
shells into its cracked nut in 3 strokes, the Act 0 shelling that Create crushing automates at Act 3 (#709).
Any of `#exile_core:spices` (chili pepper, cinnamon, ginger) grinds into `exile_core:spice_mix` in 5 strokes, which the
millstone automates; the curries take it (#1373).

## The in-world vessel rule (to build)

A vessel is used without its menu:
1. **Load:** use an ingredient on the vessel to drop one in. The vessel shows what it holds, floating over it as on the stump.
2. **Work:** heat comes from the stove or fire under it, as the mod already checks. Use it with an empty hand to stir. Some
   recipes may ask for stirs.
3. **Serve:** when it is done, use a bowl, bottle or cup on it to ladle out a serving.

Core drives each mod's own block entity through its item handler, so the mod's recipes, timing and heat checks stay
its own. Core only blocks the menu and does the loading and serving. Which blocks follow the rule is a block tag. The
brewer or cook is credited through `Vessels.batchDone`, as the keg and barrel already are. Farmer's Delight's pot comes first, then the keg
(#498), the kettle, Vinery's barrel and any Let's Do pot #579 keeps.

Built so far: the pot is used by hand (#704, `HandFed`); its inputs float over it (`VesselRenderer`, which names each
vessel's block entity type) and, on the fire, an empty hand with nothing finished to take stirs it (`Vessels.stirs`,
`Cue.stirred`, #1097). The tag is `exile_core:kitchen/in_world_vessels`. Off the fire, the empty hand takes the last
ingredient back instead, so taking back means lifting the pot off the heat.

The keg (#498), Vinery's fermentation barrel, HerbalBrews' tea kettle (both looks) and Farm & Charm's stove (#2561) are
used by hand the same way (`KegHandUseMixin`, `FermentationBarrelHandUseMixin`, `TeaKettleHandUseMixin`,
`StoveHandUseMixin`); the Let's Do vessels get their item handlers from `WorldlyVessels`. Each lays a held item in
through the faces its own rules allow: the barrel through the face used, then the other (juice and bottles on top,
other ingredients from a side); the stove fuel through the side first, anything else through the top first. The keg,
barrel and kettle show their inputs floating over them; the stove draws its own. Using the keg also shows its warmth as
a dial (`KegTemperature`, frigid to hot), the one thing its screen showed. Limits: the barrel and kettle keep
ingredients once laid in (their rules give back only the finished goods), so a wrong one comes back only by breaking the
vessel; each has a how-to card (`process_steps.json`, the food family in `exile_processes`).

## Table effects

Every complex dish gives its diner a table effect, a work verb no brew gives, for its minutes (ten by default); a cooked
dish gives it once its cook has Cooking 60 (`Cuisine.tableEffect`). Twelve verbs (`food/TableEffects.java`). The first
six follow what the dish is called (`dish_stats.EFFECT_WORDS`); the other six follow its kitchen (#2191,
`dish_stats.CUISINE_EFFECTS`), so every complex dish of that kitchen gives its verb.

| Verb | What it does | Given by |
| --- | --- | --- |
| Steady Hands (`steady_hands`) | No wobble in the forging game | Dough, noodles, rice, pies, cakes, bread |
| Green Thumb (`green_thumb`) | Replant as you harvest | Any dish no other rule names |
| Taut Line (`taut_line`) | A bite never gets away | Fish and seafood |
| Warm Belly (`warm_belly`) | No chill from weather | Soups, stews, curries, porridge |
| Sure Foot (`sure_foot`) | No slipping on ice or mud | Meat dishes |
| Keen Nose (`keen_nose`) | Smell forage and truffles nearby | Mushrooms, cheese, offal |
| Stone Brow (`stone_brow`) | Falling blocks and dripstone don't hurt | Cave kitchens: Miner's Delight, Alex's Caves, Alex's Caves Delight |
| Grave Blood (`grave_blood`) | Wither doesn't take hold | Goety's Delight |
| Sea Legs (`sea_legs`) | You never get dizzy or seasick (no nausea) | Ocean's Delight, Aquamirae, Crabber's Delight |
| Bee Friend (`bee_friend`) | Bees never turn on you: take a hive without smoke | Bakery, Create Confectionery, Create Crafts & Additions |
| Thorn Walk (`thorn_walk`) | Berry bushes, cacti and thorns don't hurt | Twilight Delight, the Twilight Forest, Fruits Delight |
| Strong Gut (`strong_gut`) | Spoiled and raw food don't make you sick | Brewin' and Chewin', Wok and Bowl, Ube's Delight |
| Jaw Walk (`jaw_walk`) | The Otherside's sculk jaws don't close on you | The Deep Table (Act 6): Lamplit Chowder, Bloom Berry Tart ([late-tables.md](late-tables.md)) |
| Light Bones (`light_bones`) | When a shulker's lift lets go, you drift down | The Void Table (Act 8): Chorus Dumplings, Chorus Brittle ([late-tables.md](late-tables.md)) |

The last two are late-table verbs (2026-12-14, uncompiled): only their own dishes carry them, and a signature can't
choose them (`TableEffects.LATE`). The cuisine verbs act in `food/TableVerbs.java`. `refine_foods.py --effects` names the effect of every complex dish that
lacks one or carries another than its kitchen's; `--check` fails on either.

## What is reusable

- `output_food_tiers` lets any station claim recipes by what they make, with no per-recipe lists.
- A `CraftingStumpBlock` takes its station id, so any later bench (workbench, carpentry bench) is the stump's grid with
  its own station file and no new block code.
- Handwork is a general "tool on an item lying on a surface" rule. Curing at the larder and gem or ore work could use the
  same data shape with another surface tag.

## Design calls

Defaults applied under the wire-in pass; each names its option.

1. **Which grid recipes the Prep Table takes.** Options: every recipe whose result is food; dishes only (campfire,
   cooked, complex tiers) plus named raw prep; Ian's "all". Default applied: dishes by tier plus 11 named raw prep
   recipes (stuffed cod, turducken, bratwurst, Create's dough...). Crate, sack and barrel unpacking, decanting milk and
   pressing sugar cubes stay at the stump: they are storage, not cooking. Option: name more raw recipes in the station file.
2. **Rolling dough is Ube's Delight's baking mat** (kept by #598, with its one wooden rolling pin), not a second rolling
   rule on the Prep Table (rule 1). Handwork carries no rolling rows. Bakery's rolling pin stays #579's call.
3. **Grinding uses Core's mortar and pestle**, the one alchemy already grinds herbs with (bowl, stone, stick). The
   Prep Table's handwork grinds wheat into Create's wheat flour with it (the Act 0 flour, #169). Garnished's legacy
   mortar stays hidden (rule 1: one mortar).
4. **Ring 3 at the Prep Table costs copper, as on the stump**, not a Cooking-level gate like the Cook's Table's ring. One
   grid rule for every grid station. Option: tie the ring to Cooking level.
5. **Stations, mods first.** Stir and butter: Farm & Charm's crafting bowl. Cheese: Expanded Delight's cheese cask (the `dairy`
   kitchen kind; Meadow's cheese form is cut, #1384). Smoking: the Smoker mod's smoking station. Drying: Twilight Forest's drying rack. Cutting: Farmer's
   Delight's board. Core builds only the larder for salt curing (#706) and the ice box and cold room (#84). A separate
   churn is not built: the crafting bowl's butter is the churn's job (rule 1). Option: a Core churn if Ian wants butter
   as its own block.
6. **Strokes in progress are not saved** across a restart (a half-ground handful is lost). Sensible for a few clicks' work.
