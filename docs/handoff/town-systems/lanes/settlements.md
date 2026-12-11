# Lane: Settlements and town growth (Millénaire)

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/settlements.md](../inventory/settlements.md) (generated).
Design docs: `docs/worldgen.md` § Settlements on the town layouts (and § Settlement pattern, the older #131 design),
`docs/cavern-towns.md`, `docs/capitals.md`, `docs/plans/districts.md` (D8, D9), DESIGN-CALLS § Settlements on the
town layouts and § Millénaire towns. Written 2026-12-07 by the agent that built the settlement layer.

## Why this lane exists

Ian, 2026-12-07: "I'm not finding any settlements or anything?" At that point a world's only towns were converted
vanilla villages, about 700 blocks apart, and #131 (steadings, hamlets, hubs) had never been built. Then: "Let's start
building out all of this content on top of the Millenaire work." So settlements are built on the Millénaire
adaptation (#2508): Kinniken's converted plans and layouts are the one building kit, and a generated settlement is a
layout started at worldgen and then grown by the town itself.

## State today (2026-12-07)

Nothing in this lane has been compiled or booted (no Gradle by default, AGENTS.md). Everything below is written.

| Piece | Where | What it does |
|---|---|---|
| Converted Millénaire data | `datapacks/exile-world/data/exile_command/command_blueprints/` (1,245 stages, each with an `act`), `command_town_layouts/` (32 layouts with tiers CENTRE, START, CORE, SECONDARY, EXTRA and `biome_tags`); converter `tools/millenaire/convert.py`, acts `tools/millenaire/acts.py` | The building kit |
| Blueprints | Command `role/growth/Blueprint`, `Blueprints` (`layoutFor(culture, biome, seed)`, `get(id)`), `StageSteps` (rotation, footprint, `place`), `Sites` (`Rect`, `ring`, `facing`, `MARGIN`, `MAX_LEVEL`), `SitePoints` | Reads the data |
| Growth | Command `role/growth/TownGrowth` (per Commons town: hall, culture, act, needs, districts via `CommonsTowns.View`), pure `libs/exile-rules/.../rules/growth/VillageGrowth` (tiers; never builds CENTRE; upgrades complete sites), `TownBuilds` (saved: sites per town, layout, `founded` starts), `BuildWork` (builder's steps) | A town raises its next building from its layout as it needs it |
| **Generated settlements (7914b780)** | Command `role/growth/`: `Settlements` (registers structure type `exile_command:settlement` and pieces `settlement_building`, `settlement_cavern`; enums `Size` STEADING/HAMLET/HUB and `Site` SURFACE/CAVERN), `SettlementStructure` (codec: `size`, `culture`, `min_radius`, `max_radius`, `act`, `site`), `TownPlan` (pure layout from a `Ground`: hall first, then the start buildings spiralling round it; `plan(...)`, `flat(y)`), `SettlementPiece` (levels the ground, places the first stage, puts the Town Ledger on the hall's first `sign` point), `CavernPiece` (chamber and spiral-stair mouth), `SettlementFounding` (on chunk load: `CommonsTowns.townFor` founds or joins a town, `TownBuilds.standing` records each building, settlers via `CommonsTowns.settle` → Commons `VillagerConversion.settle`), `SettlementGameTest` (4 tests on `TownPlan` and the stair) | Steadings, hamlets and hubs stand from the start and become Commons towns |
| Placement | `datapacks/exile-world/data/exile_command/worldgen/structure{,_set}/settlement_*.json`, placement `exile_wilderness:globe_spread` | Steadings 20/8 chunks (320-block grid), hamlets 36/12 (576), hubs 90/30 (1,440, radius 1,200-7,800); cavern steadings 40/14 from 1,200, cavern hamlets 128/40 from 3,000 |
| Roads between towns | Commons `world/TownLinks` (opens links by reach and realm, daily), `world/RoadWorks`, `town/Transport`; Via Romana charts them | Generated towns are ordinary Commons towns, so they get links with no extra code (#2699 checks it) |
| **Away growth, scaffolding, yards, boards (2026-12-11, #3336, uncompiled)** | Command `role/growth/AwayGrowth`, `Scaffolds`, `TownFixtures`, `Specialty`, `Blueprints.borrow`; Commons `world/BuildAsks`, `StoreKeeping`; Core `Ropes.ropeYard`; Legends `reeve/NoticeBoard` | Towns build while unloaded and catch up from their stores on load; works in scaffolding; every town's stockpile yard and notice board; building asks; books and stores in step; borrowed buildings and ground specialties. [docs/town-growth.md](../../../town-growth.md) |
| Capitals | `docs/capitals.md`, `CityPlannerTest`, `tools/capitals/plan.sh` | Three capitals designed; #1685, #1686, #2264 open |

## Shared contracts (change only with the lanes that read them)

- `Blueprint`/`Blueprints` JSON shape (`command_blueprints`, `command_town_layouts`): produced by `tools/millenaire/convert.py`, read by growth and settlements. Regenerating the data is fine; changing its fields needs the converter and both readers updated together.
- `VillageGrowth.Tier`/`Slot`/`Layout` (exile-rules): read by `TownGrowth`, `TownPlan`, the districts rules.
- `TownBuilds` save format (`towns`, sites, `founded`): saved data, so add only.
- `CommonsTowns.View`, `CommonsTowns.townFor`, `CommonsTowns.settle`: the only way Command reaches Commons towns. Keep Commons optional (`ModList` guard).
- Commons `SettlementData` (`found`, `TOWN_RADIUS`, `towns()`, `links()`): Commons owns it; the defence lane (#524) and districts (#1925) also want edits. One writer at a time.
- `VillagerConversion.settle(dimension, pos, profession, village)`: queues a settler; the profession must be one of `DailyTick.professions`.

## Open issues in order

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2697 | Boot check: compile Command and Commons, run `SettlementGameTest`, `/locate structure exile_command:settlement_hamlet` (and `_steading`, `_hub` past 1,200, `_cavern_steading`, `_cavern_hamlet`) in a new world, see each founded, named and peopled. Tune spacing from what is seen | S-M | Ian's build | verify |
| 2 | #2661 | Cavern site kind: built, uncompiled (chamber, mouth, placement; 2026-12-08 site scoring `CavernSite`, column refusal, paths end at the mouth, `CavernSiteGameTest`). Left: boot it on a fresh world and tune counts (#2697); deep peoples by site moved to #2662 | S | #2697 | play |
| 3 | #2699 | Paths. **Built (uncompiled)**: trails wear a one-block dirt footpath (`RoadWorks.wear`, `Link.worn`). Generated towns link like any town: realm roads inside a realm, reach only outside (Ian's card; a hamlet-tier town reaches 320 blocks by trail, so two hamlets 576 apart outside a realm stay unlinked until one grows to a village). Left: see it in #2697's boot | S | #2697 | verify |
| 4 | #2698 | **Done** (94a5d038, closed 2026-12-08): vanilla's and Terralith's village sets at frequency 0, Nova's and Trek's villages cut; the settlements carry `#minecraft:village`. A stray vanilla villager joins the nearest town (#2744) | — | — | done |
| 5 | #1322 | Its villages half is done by #2698; what is left is the Infinite Railways trial verdict | S | none | code |
| 6 | #131 | Umbrella: steadings/hamlets/hubs by ring, named, joined by paths, on the map, every home passing the room scan. The structure exists; what is left is map markers and the room-scan check | M | #2697, #2699 | code |
| 7 | #29 | Commons links, migration, tiers' buildings, village worldgen. Worldgen is now this layer; links exist; check migration between two generated towns | M | #2697 | code/verify |
| 8 | #2662 | Undergarden towns: the cavern kind in the Undergarden (about 20 steadings, 8 hamlets, 3 hubs; a hub carves a ~120×40 cavern with `exile_wilderness:hollow`); light that follows local time | L | #2661 | code |
| 9 | #2663 | Delve: inverted market, guides and route slips, bunks, Thanok's migrants (touches the economy and folk lanes) | L | #2662 | code |
| 10 | #1685, #1686, #2264 | Capitals: seat from the lore ledger, the Settler and Starwatch capitals as living Commons towns, a terraced layout | L | #2697 | code |
| 11 | #1925 | Command Post buildings as plans, rooms that report tier features. Millénaire growth serves the plans half; re-scope to rooms reporting tier features | M | none | code |
| 12 | #2450, #2451 | Districts D8, D9: code in place (`Sites.find` places by district kind; `VillageGrowth` weighs bedrooms short and short trades). Left: their GameTests | S | Ian's build | verify |
| 13 | #2508 | Millénaire adaptation umbrella: closes when its lanes are booted and a converted village grows with townsfolk working, trading and asking errands | — | Ian's build | verify |

## Sub-lanes that can run at once

| Sub-lane | Owns | Issues |
|---|---|---|
| **S-A Worldgen settlements** | `role/growth/Settlement*`, `TownPlan`, `CavernPiece`, `datapacks/exile-world/data/exile_command/worldgen/` | #2697, #2661, #2698, #1322, #2662 |
| **S-B Links and paths** | Commons `world/TownLinks`, `RoadWorks`, `town/Transport` (shared with the travel lane: take turns) | #2699, #29 |
| **S-C Capitals** | `docs/capitals.md`, the capital planner and its tests (`CityPlanner*`), `tools/capitals/` | #1685, #1686, #2264 |
| **S-D Growth inside districts** | `role/growth/TownGrowth`, `VillageGrowth` (rules), `Sites` | #1925, #2450, #2451 (coordinate with the districts lane, which owns `post/Zoning` and `rules/district/`) |

## Seams

- **Commons**: `CommonsTowns.townFor` → `SettlementData.found`, `PlaceNamer`. Settlers through `VillagerConversion.settle`. The Town Ledger block `exile_commons:town_ledger`.
- **Defence**: generated towns are raid targets like any other town. Guard posts (`Duties.guardsWanted`) apply once a town has a Command Post.
- **Realms**: `TownLinks.realms` (Legends `realm/RealmRoads`) joins towns of one realm. Generated towns join realms by Legends' own rules (*unverified* whether Legends adopts a town founded after the history runs; check in #2697).
- **Folk**: settlers' names come from Peoples by ring (#1542, folk lane); cavern towns want the deep peoples (#2661).
- **Economy**: each building's `trades()` sets the first settlers' professions; shops follow professions (`TownShop`).

## Gotchas

- `SettlementFounding` runs on chunk load and founds each start once (`TownBuilds.found(chunkLong)`). A world made before 7914b780 gets settlements only in chunks generated after it.
- `TownPlan` reads ground heights from the generator, before carvers, so a lot can land over a ravine. `SettlementPiece.groundwork` fills 8 blocks under the floor, which covers small cases.
- Steadings have no hall; their town is founded at the homestead's middle.
- The cavern floor search reads `ChunkGenerator.getBaseColumn`, which includes noise caves but not carver caves.
- A building whose template is missing (`StructureManager.get` empty) leaves levelled ground; growth may raise it later.
- Commit with `tools/git/land.py` (see the master plan § Working rules). `git read-tree` into a temporary index took over ten minutes at load 260.
