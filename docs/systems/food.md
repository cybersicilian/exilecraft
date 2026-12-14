# Food, calories, cooking and spoilage

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[food-systems.md](../food-systems.md), [food-late.md](../food-late.md), [kitchen-by-hand.md](../kitchen-by-hand.md) and
[design-calls-food.md](../progression/design-calls-food.md); the roadmap rows are `docs/progression/plan-100.csv`
(Kind=System, Item "Food, calories, cooking and spoilage").

## What the system is

Calories replace hunger, and a stomach's density, balance and variety set the XP multiplier and the variety hearts
(`libs/exile-rules` `Cuisine`, `Stomach`, `FoodConfig`). Every mod's food sits in one food table of four tiers
(`exile/foods/*.json`). Food ages by batch day at the rate of the room it is kept in (`Spoilage`, `RoomClimates`), and
keeps longer salted, cured on a larder or in a curing chamber, pickled in a crock or sealed in a waxed jar. Cooking is
by hand: the Prep Table, the Cook's Table kitchen, Farmer's Delight's pot used without its menu, kegs and barrels
(`food/kitchen`, `food/larder`, `food/pickle`, `HandFed`, `Vessels`). The cook's Cooking level grades the dish; complex
dishes carry a table effect; Signature Dish and Master Chef name a dish. Late acts grow food under control (the grow
room's LIT, SEALED and FILTERED tests, food-late.md).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | The loop is built and landed: calories and stomach, tiers, spoilage by room, salting, larder, curing chamber, pickling crock, sealed jar, kitchen by hand, vessels by hand, Signature Dish, tastes by species, table effects, grow room (#706, #980, #2374, #2362, #2363, #704, #498, #1097, #1822, #1791, #2191, #2359, #2382, #2385 all closed) | Done in code; uncompiled pieces are named in their issues |
| 2 | The Kitchen advancement tab asks for the system's own verbs, not just other mods' blocks: cure a cut, pickle a batch, the Cook's Table, the curing chamber, the grain silo | Done 2026-12-11 (`exile_core:cured` and `exile_core:pickled` hint triggers; five Kitchen nodes). Uncompiled |
| 3 | The clay cooking pot has one verb in play or is cut | Done, uncompiled: Ian ruled 2026-12-11 it is the Act 0 form of Farmer's Delight's pot. `pottery/ClayPot` makes it the pot's own block in clay (every cooking-pot recipe, by hand over a lit campfire); the cast-iron pot is made around one (#2910) |
| 4 | The #84 kitchen follow-ups are landed or split (Cook's Table surface renderer, kitchen value in the room scan, FD stations and Create mixers through `Cooking.dishCooked`, food-mod rows, hearts with First Aid, storage marks in backpacks) | Antigravity lane: #1792; also #3132 (FD pot through the kitchen hub), #3114 (intermediates ratchet) |
| 5 | Every food family is whole: meat and fish cured/smoked/jerky (#3127), grain (#1828), dairy (#1829), fruit forms (#1830), and no same-input recipe clashes (#2231) | #3127, #2231 Antigravity lane; #1828-#1830 wait on Ian's calls |
| 6 | The food GameTests pass in one run (list below) | Waits on Ian's build |
| 7 | Seen in play: eat, starve, cook at the Prep Table, watch a larder age food, cure a cut, pickle a batch | Waits on Ian's play check, #2489 |
| 8 | Docs current: this page, food-systems.md, food-late.md, the hint-trigger table in progression/advancements.md | Done 2026-12-11 |
| 9 | The late acts have something to cook: a late table (two dishes, one table effect of its own) for each late place, or a recorded reason for none ([late-tables.md](../late-tables.md), #3500) | Acts 6 and 8 written 2026-12-14, uncompiled (the Deep Table: Jaw Walk; the Void Table: Light Bones). Ian's calls answered the same day: new verbs only, no Act 7 table, a Moon Table with Moon meat, one dish per Reach. The Moon Table, the Reach dishes (after #3299-#3302), icons, a GameTest and research patterns are on #3500 |

Open calls for Ian that touch food but sit outside the rows: #2739 (cellar courier refills a started ferment), #1302
(Twilight Delight's ice creams). #3036 is settled: the Seed Vault perk is re-aimed onto pinned seed packets, with no
seed spoilage.

## GameTests to run (outcome 6)

All in `:exile-core` (`./gradlew :exile-core:runGameTestServer` through the game slot): `food/BeverageGameTest`,
`CookingPotHandGameTest`, `CookingPotXpGameTest`, `FoodFluidGameTest`, `FurnaceFlavorGameTest`, `GrownWhereGameTest`,
`StationLoadsGameTest`, `campfire/BowDrillGameTest`, `campfire/SaltPanGameTest`, `kitchen/CooksTableWorkGameTest`,
`kitchen/SurfaceWorkGameTest`, `larder/LarderGameTest`, `larder/CellarGameTest`, `larder/CuringChamberGameTest`,
`larder/FermentGameTest`, `larder/KegLoadsGameTest`, `larder/KegWorkGameTest`, `pickle/PicklingGameTest`,
`silo/GrainSiloGameTest`, `compat/BasinCookingGameTest`. Rules unit tests: `libs/exile-rules` `CuisineTest`,
`CuringTest`, `PicklingTest`, `SpoilageTest`, `StomachTest`. Record the result here and on #2489.

## Where it stands

About 55%: the design is built in code and data, and the Kitchen tab now walks the system's own verbs. What is left
is the Antigravity lane's follow-ups, Ian's calls (#1828-#1830) and the compile, GameTest and play checks,
which are the last 20%.
