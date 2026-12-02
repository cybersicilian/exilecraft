# The world's pace

Ian, 29 Nov 2026: "Let's add some pacing so things like farming and such are spread out. The game should have a more casual pace." His picks: crops and trees grow slower, seasons run longer, and hunger and spoilage ease off to match, at **3x slower** growth.

The idea is that the world runs on slower clocks than vanilla. You plant, leave, and come back days later. Your body and your pantry also ask less of you in the meantime, so a slow farm never starves anyone. Work you do yourself keeps its price. Only time is slowed.

| Clock | Vanilla | Pack | Where it lives |
|---|---|---|---|
| Crop growth (every `CropGrowEvent`: farmland crops, stems, berries, cane, cactus, wart, cocoa, modded crops) | 1 | 1/3 of growth ticks kept | `data/exile_core/exile/pace/pace.json` `crop_growth`, applied in `FieldWater`'s one roll |
| Tree growth (Dynamic Trees, which plants every sapling) | 0.5 (DT default) | 0.167 | `pack/config/dynamictrees-server.toml` `treeGrowthMultiplier` |
| Calorie burn at rest and exerting | 1 Cal/s (1,200 a day) | half (600 a day; a full reserve lasts about 5 days idle) | `pace.json` `calorie_burn`, in `FoodEvents` |
| Food shelf life | food table days | x3 (cooked food fresh 9 days, rotten at 24) | `pace.json` `shelf_life`, in `FoodStacks.shelf` |
| Sub-season | 8 days | 14 days (a 42-day season, a 168-day year; each sub-season is a month of the calendar, [calendar.md](calendar.md)) | `pack/config/sereneseasons/seasons.toml` |
| Seasons on an empty server | pass | wait for players | same file, `progress_season_while_offline = false` |

## Rules

- **One roll per growth tick.** The pace multiplies whatever irrigation leaves a crop: a parched desert field keeps 1/3 x 1/3 = 1/9. Pure rule: `libs/exile-rules/.../Pace.java`, tested in `PaceTest`.
- **Bone meal is not a clock.** It skips `CropGrowEvent`, so it still works at full speed. This makes it worth more. Create harvesters and deployers are not slowed either, but they still hit the soil and feed limits.
- **Preserving multiplies on top.** Salting is x3 on the paced shelf, so the preserving verbs stay as valuable as before. Relative to growth, food lasts as many harvests as it did before.
- **Action costs keep their price.** Calories spent felling a tree (`DynamicTreesCompat`) are a cost of the act, not of time, so they are not halved.
- **A reload re-stamps food.** Stacks already in an inventory take the new shelf on their next inventory pass, as they do when the food table changes.

## Not paced (yet)

Animal breeding and growing up were not picked. Bee generations follow the design's "minutes, not an hour" rule. Fishing hours and Commons' town clocks are unchanged.

## Checks

Rules: `cd libs/exile-rules && ../../gradlew test --tests '*PaceTest'`. The dry-field GameTests (`FieldWaterGameTest`) now expect the paced share. They have not run yet: boot and GameTest runs are paused until #632.
