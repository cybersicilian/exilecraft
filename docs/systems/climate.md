# System: climate, seasons, weather, sky, calendar and farming

Owner lane: s-climate (2026-12-11). Plan rows: `docs/progression/plan-100.csv`, Kind=System, this Item.

## What it is

The year the world runs on and what grows in it. **Calendar**: the Reckoning of the Fall, twelve months of fourteen
days, four feasts ([calendar.md](../calendar.md)). **Sky**: the sun's path by latitude on the sphere, local night and
sleep, seasons by hemisphere ([sky.md](../sky.md)). **Seasons in the simulation**: harvest calendar, stores and
spoilage, lean months, campaign season, seasonal asks ([seasons.md](../seasons.md)). **Weather**: Weather2 storms,
blizzards, dawn mist and rainbows. **Climate**: biomes by act and ring, room climate. **Farming**: Serene Seasons
crop seasons, crop climate bands, soil, irrigation ([irrigation-and-water.md](../irrigation-and-water.md)).

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Calendar and feasts built: date, months, Bellmorn, Starfall Night (and random Starfall nights), Harvest Home, Hearthwatch | Built, not compiled. Random Starfall nights landed 2026-12-11 (#3276) |
| 2 | Sky by latitude: sun path, local night, sleep, hemispheric seasons, stars and moon | Built; waits on a client boot (#2489, #1688: Ian's build) |
| 3 | Seasons in the town simulation: harvest calendar (N1), stores and spoilage (N2), seasonal asks and talk (N6) | Built, not booted. N6's famine half waits on #2239 |
| 4 | Lean months, campaign season and the history's harvests (N3, N5, N7) | **Ian's call**: defer until the base is seen working, or build (#2239, #2240, #2242) |
| 5 | Crop climate bands and irrigation step 1 (the dry rule) | Built 2026-12-11, not compiled (#3006, #475). Band readout in Jade and the Ledger is Antigravity's (#3309) |
| 6 | Irrigation steps 2-4 (cistern, dew cairn, wells) or cut to step 1 | **Ian's call** (#475) |
| 7 | Weather: Weather2 storm density and the one-mod-per-job culls | **Ian's call** (#1397) |
| 8 | Climate by latitude on the sphere | **Ian's call** (#1600); default applied: climate stays per act |
| 9 | Farming perks whole: the Seed Vault perk has a mechanic | Done, not compiled (#3036; Ian, 2026-12-11: "Re-aim the perk"): a seed packet pinned by a Seed Vault farmer replants from its line and pays no seed (`PinnedPackets.Pin.vaulted`) |
| 10 | Seasonal bloom: wildflowers show bud, bloom and seed head | Written, not compiled (#1781, 2026-12-13): rule `BloomStage`, Core `world/bloom/Blooms` and `client/bloom/SeasonalFlowers` for the twelve drawn dye flowers; the look in a client and the month-end rebuild are unmeasured |
| 11 | Compiled and seen in game: SoilGameTest, FieldWaterGameTest, seasons tests, a dry-band crop grows unwatered; a client sees the sun, nights, sleep and a storm | **Ian's build** (#475, #2489) |

## Questions for Ian

- #475: build irrigation steps 2-4 (cistern, dew cairn, wells with recharge), or stop at the dry rule?
- #1600: climate by latitude: leave per act (default), a light tint, or full latitude climate?
- #1397: Weather2 storm density; keep Clumps and Cull Leaves or cut one per job?
- #2239 / #2240 / #2242: build famine, campaign season and the history's harvests now, or after the base is seen working?

## Log

- 2026-12-11: system doc written; random Starfall nights (#3276) landed, uncompiled.
