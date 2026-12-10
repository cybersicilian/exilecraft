[← Test and review guide: the next build (2026-12-08) (index)](../test-guide-2026-12-08.md)

## How to run this build, in order

1. **Compile first.** Most of this landed unbuilt under the monolith rule, so expect compile errors. One build covers every mod: `tools/game-slot/build.py buildMods`. Likeliest breaks named in the checks: Thrummother's curtain renderer (vertex calls, `GeoBone` tint), the `@Pseudo` mixins of #2647 (`MixinAudit` lists any that did not apply at server start), and the jar task's mixin-config guard (if it trips, build again).
2. **Run the GameTests** (one GameTest server at a time, through the game slot). The 55 named suites are listed below. Some need Create and Additions loaded (`DressingGameTest`, `StockGameTest`) and skip otherwise.
3. **Boot a client on a new world** and work the tables below. The "New since this morning" section comes first because it hasn't been looked at by anyone; after that the areas are ordered for one play session: start in a town, go out into the world, then bosses last (Dissonant or immortal via `/exile trial`).
4. Process kits set a missing state with `/exile demo_state <name>`; `/function diegetics:help` gives the process-checklist kits ([#2557](https://github.com/cybersicilian/exilecraft/issues/2557)).

| Area | Checks |
|---|---|
| Command Post, defence and invasions | 25 |
| Bosses | 31 |
| Towns, NPCs, crime and quests | 61 |
| Creatures and bestiary | 18 |
| World, worldgen and sky | 51 |
| Food, farming, fishing and alchemy | 43 |
| Crafting, processing and machines | 70 |
| Gear and combat | 8 |
| Character, Ledger and UI | 25 |
| Compile, boot and pack | 8 |
| Other | 20 |
| **Total** | **360** |

## New since this morning's build (19 commits, no #2489 line yet)

| ✓ | Commit | What to check |
|---|---|---|
| ☐ | eafa1644 [#2124](https://github.com/cybersicilian/exilecraft/issues/2124) | Talk to townsfolk: they say what their town is short of. |
| ☐ | d643bde5 [#2128](https://github.com/cybersicilian/exilecraft/issues/2128) | Townsfolk of each species carry their species' basket (`TownWants.traits` adds `species:<id>`). |
| ☐ | d32d8317 [#1940](https://github.com/cybersicilian/exilecraft/issues/1940) | A toll post counts goods in backpacks, on mounts, in carts and on ridden contraptions, not only the inventory. |
| ☐ | 4f3e5b94 [#2125](https://github.com/cybersicilian/exilecraft/issues/2125) | At a market stall, copy a town's prices onto a price slip; compare two towns on the Ledger's Plan page. |
| ☐ | 92941e7a [#2208](https://github.com/cybersicilian/exilecraft/issues/2208) | Docs only (a linked town's mood comes from the database's day); read docs/economy.md. |
| ☐ | ee912252 [#2116](https://github.com/cybersicilian/exilecraft/issues/2116) | Creation sheet and the Self page list the character's dialogue tags, each attributed to the pick that gave it. |
| ☐ | d9361177 [#2151](https://github.com/cybersicilian/exilecraft/issues/2151) | Creation sheet: pick a cloak cut (cape, short, long, mantle, wide); each draws on the body in play. |
| ☐ | 447ca4c1 [#2142](https://github.com/cybersicilian/exilecraft/issues/2142) | Figures are rounded on the look-at panel, Bestiary, Home pages and the bucket gauge; the `/exile trial` screen stays exact. |
| ☐ | e54330e7 [#2189](https://github.com/cybersicilian/exilecraft/issues/2189) | Fishing a cave pool needs Fishing 10, a sky lake Fishing 20; Tide's real fish show up as alchemy reagents. |
| ☐ | e1c434aa [#2188](https://github.com/cybersicilian/exilecraft/issues/2188) | Net a critter and use it as live bait; earthworms turn up after rain. |
| ☐ | 076dba8c [#2184](https://github.com/cybersicilian/exilecraft/issues/2184) | Mushroom kin live in the Foxfire Hollows by depth; spawns follow the weather; roosts wake. |
| ☐ | 87b8d081 [#2063](https://github.com/cybersicilian/exilecraft/issues/2063) | The petrified heart gives a wood-opal specimen and opal's rough; the Lapidary finds it. |
| ☐ | e4e29846 [#2085](https://github.com/cybersicilian/exilecraft/issues/2085) | Splinter Matriarch perches only within her pounce's reach (no stranded perches). |
| ☐ | 04190b1f [#2088](https://github.com/cybersicilian/exilecraft/issues/2088) | Tolling Ring: ember cracks on the hub and every bell yoke; re-baked skin and glowmask read right. |
| ☐ | d01014b2 [#2166](https://github.com/cybersicilian/exilecraft/issues/2166) | F3+T: boss heat and crack sheets clear on a resource reload; a heat sheet draws only on a GlowStrength model. |
| ☐ | 66f96db0 [#2044](https://github.com/cybersicilian/exilecraft/issues/2044) | The Storm Lens calls the Gale Orrery in the Welkin, not only the overworld. |
| ☐ | 7b278938 [#2769](https://github.com/cybersicilian/exilecraft/issues/2769), [#2689](https://github.com/cybersicilian/exilecraft/issues/2689) | New icons at 16 px: Geiger dials, Ooze Regent drops, chisel, soft mallet. |
| ☐ | 80b58aaa [#2053](https://github.com/cybersicilian/exilecraft/issues/2053) | Tool, not game: the geo viewer's Heat slider and Phase 3 toggle draw the Foundry Keeper's heat sheet as in game. |
| ☐ | 3532164f | HANDOFF only (missing-art backfill batch 3); nothing to play. |

## GameTests to run

`AlarmGameTest`, `ArtefactVerbsGameTest`, `BeltDriveTest`, `CharcoalPitGameTest`, `CraftToolsGameTest`, `CrafterFirstRunGameTest`, `CreateBoostGameTest`, `CritterNetGameTest`, `CuringChamberGameTest`, `CutPlanTest`, `DressingGameTest`, `EinharsGroveGameTest`, `ElectricHeaterGameTest`, `EveryCompDrawersGameTest`, `FactionGameTest`, `FactoryGameTest`, `KilnGameTest`, `LegendSeekerGameTest`, `LumberMillGameTest`, `MachineBoostGameTest`, `MachineWrenchGameTest`, `MemorialGameTest`, `MoonFaunaGameTest`, `MossbackShrineGameTest`, `NodeShardGameTest`, `OozeGameTest`, `OozeGroundGameTest`, `OreScanRulesTest`, `PartBuilderByHandGameTest`, `PassiveVerbsGameTest`, `PatternGateGameTest`, `PicklingGameTest`, `PrefabGameTest`, `RaiseGameTest`, `RealmHistoryTest`, `RecruitGameTest`, `SaltPanGameTest`, `SapTappingGameTest`, `SelenarchShelfGameTest`, `SmeltingGameTest`, `SnareGameTest`, `StaticTreesGameTest`, `StationWorkGameTest`, `StockGameTest`, `StoneLadderGameTest`, `SuperPerksGameTest`, `SuperskillsGameTest`, `TackleGameTest`, `ThrumChamberGameTest`, `ThrumHeatGameTest`, `TownLedgerGameTest`, `TownWantsTest`, `WireGameTest`, `WorktableWorkGameTest`.

All lines that say only "run its GameTests" are in the tables below with an empty GameTests column.

## Stand-alone check issues (open, outside #2489)

| ✓ | Issue | What |
|---|---|---|
| ☐ | [#2697](https://github.com/cybersicilian/exilecraft/issues/2697) | Boot check: settlements on the Millénaire town layouts |
| ☐ | [#2668](https://github.com/cybersicilian/exilecraft/issues/2668) | Cloud cover: the three cloud heights in a client |
| ☐ | [#2712](https://github.com/cybersicilian/exilecraft/issues/2712) | Holders: all holders, pins, belt |
| ☐ | [#2738](https://github.com/cybersicilian/exilecraft/issues/2738) | Wounded gaits: crutch lean, mid-topple, LEG_SLOW |
| ☐ | [#2855](https://github.com/cybersicilian/exilecraft/issues/2855) | Storage furniture looks against their bases |
| ☐ | [#2859](https://github.com/cybersicilian/exilecraft/issues/2859) | Adopted structures look-check tour |
| ☐ | [#2863](https://github.com/cybersicilian/exilecraft/issues/2863) | Native 1.21.1 client check of the S6 art |
| ☐ | [#2825](https://github.com/cybersicilian/exilecraft/issues/2825) | Keg loads: piped fluid keeps loads; stockpot syrup; #2820's API guesses |
| ☐ | [#2339](https://github.com/cybersicilian/exilecraft/issues/2339) | Sawhorse and crank sawmill |
| ☐ | [#2136](https://github.com/cybersicilian/exilecraft/issues/2136) | Joinery follow-ups client check |
| ☐ | [#2522](https://github.com/cybersicilian/exilecraft/issues/2522) | HarvestCraft 2: compile, boot, wild garden |
| ☐ | [#2069](https://github.com/cybersicilian/exilecraft/issues/2069) | Vohr Ym Terat: GameTests and client check |
| ☐ | [#2073](https://github.com/cybersicilian/exilecraft/issues/2073) | Vohr Ym Terat combos in game |
| ☐ | [#1469](https://github.com/cybersicilian/exilecraft/issues/1469) | Monster Expansion port: boot, GameTests, regen |
| ☐ | [#1414](https://github.com/cybersicilian/exilecraft/issues/1414) | Pack boot: Core leaves with no items, Oritech laser recipes |
| ☐ | [#1496](https://github.com/cybersicilian/exilecraft/issues/1496) | Hexalia herbcraft brews in world |
| ☐ | [#1495](https://github.com/cybersicilian/exilecraft/issues/1495) | Drop the Meat butchery in world |
| ☐ | [#1493](https://github.com/cybersicilian/exilecraft/issues/1493) | Create: Molten Metals, 30 metals |
| ☐ | [#1050](https://github.com/cybersicilian/exilecraft/issues/1050) | Create Propulsion and Clay Soldiers |
| ☐ | [#2691](https://github.com/cybersicilian/exilecraft/issues/2691) | Chunk generation pass: measure and check identical terrain |


# Every open check on #2489, by area

New-since-build rows are above; within each area, checks with a named GameTest come first.

## Command Post, defence and invasions (25)

| ✓ | Issue | What to check | GameTests |
|---|---|---|---|
| ☐ | [#1239](https://github.com/cybersicilian/exilecraft/issues/1239) | Faction standing: towns earn reputation with invasion forces by trade and gifts: Run FactionGameTest (gifts win a friend, a kill loses it; a wary member leaves) | `FactionGameTest` |
| ☐ | [#1282](https://github.com/cybersicilian/exilecraft/issues/1282) | Faction recruits: allied factions' fighters join Command Post squads, paid in their wants (#1239): Run RecruitGameTest.aRecruitInASquadEatsFromItsSquadsCrate | `RecruitGameTest` |
| ☐ | [#1284](https://github.com/cybersicilian/exilecraft/issues/1284) | Kobold bands: a nightly raid force from swamps and caves that sets snares (#1239): Run SnareGameTest; a town by a swamp draws kobold bands that lay snares, a friendly town does not | `SnareGameTest` |
| ☐ | [#1945](https://github.com/cybersicilian/exilecraft/issues/1945) | Command Post: run the alarm and prep list GameTests and look in a client: Run AlarmGameTest and the prep list GameTest, and look at the alarm lamps, rally point and prep list in a client | `AlarmGameTest`, `GameTest` |
| ☐ | [#2506](https://github.com/cybersicilian/exilecraft/issues/2506) | a full-pack GameTest run passes EveryCompDrawersGameTest; a burning Endoflame raises pollution; the Chipped workbench offers the palette-stone and chalk looks | `EveryCompDrawersGameTest`, `GameTest` |
| ☐ | [#35](https://github.com/cybersicilian/exilecraft/issues/35) | Units: one energy, power and fluid system (J, W, mB) |  |
| ☐ | [#1048](https://github.com/cybersicilian/exilecraft/issues/1048) | Exile Command: volley and shield-wall orders (from Villager Recruits) |  |
| ☐ | [#1049](https://github.com/cybersicilian/exilecraft/issues/1049) | Exile Command: squads saved with the town, with upkeep (from Villager Recruits) |  |
| ☐ | [#1115](https://github.com/cybersicilian/exilecraft/issues/1115) | Pollution: land absorbs air; raids grow with cumulative pollution |  |
| ☐ | [#1146](https://github.com/cybersicilian/exilecraft/issues/1146) | Engine 7/9: MineTorio narrowed: horror biters, bot network, base defence |  |
| ☐ | [#1171](https://github.com/cybersicilian/exilecraft/issues/1171) | Invasions: the Long Toll, a summoned night of climbing waves (Acts 6-7) |  |
| ☐ | [#1240](https://github.com/cybersicilian/exilecraft/issues/1240) | The Drowned Muster: a Deep One invasion from the water (Act 4) |  |
| ☐ | [#1923](https://github.com/cybersicilian/exilecraft/issues/1923) | Command Post: Guard posts and patrol routes saved with the town |  |
| ☐ | [#1924](https://github.com/cybersicilian/exilecraft/issues/1924) | Command Post: Turret cards: priority, ammo crates fed by haulers |  |
| ☐ | [#1951](https://github.com/cybersicilian/exilecraft/issues/1951) | Commanding skill: the Command Post's progression (Ian, 2026-12-03) |  |
| ☐ | [#2307](https://github.com/cybersicilian/exilecraft/issues/2307) | Command Post: the battle report (who felled the foes, who was lost, how long) |  |
| ☐ | [#1327](https://github.com/cybersicilian/exilecraft/issues/1327) | Biters played for horror: in-game checks once the game-slot hold is lifted: Biter horror in game: raids, nests, Queen hunting the player, fallback without MineTorio |  |
| ☐ | [#1929](https://github.com/cybersicilian/exilecraft/issues/1929) | Defence: the muster reads the walls (built): run its GameTests and see a herald name roles: Run the muster and wall-survey GameTests and watch a herald name raider roles |  |
| ☐ | [#1930](https://github.com/cybersicilian/exilecraft/issues/1930) | Command Post: the plan table (built): walls planned from the post, raised from the stores; see it in a client: Client: plan walls from the Command Post table; menders raise them from the stores |  |
| ☐ | [#2440](https://github.com/cybersicilian/exilecraft/issues/2440) | Command Post: a town layer on the strategy bar (stations and hands, rooms, people and tier): Client: toggle the Command Post town layer and see idle stations and free beds in a test town |  |
| ☐ | [#2515](https://github.com/cybersicilian/exilecraft/issues/2515) | an advanced blast furnace raises pollution only while its fire burns, not when it is cold or merely formed |  |
| ☐ | [#2356](https://github.com/cybersicilian/exilecraft/issues/2356) | Biogas digester: a hollow 3x3x4 industrial-iron tank, a barrel at the front foot, an iron valve at the front of layer 2, a barrel on the roof's back edge and a Create fluid tank in the roof's centre; strike the shell. Night soil in the roof barrel gives methane in the tank after about 20 s and bone meal after 4 units; break the shell and the tank, barrels and gas stay. |  |
| ☐ | [#2502](https://github.com/cybersicilian/exilecraft/issues/2502), [#2601](https://github.com/cybersicilian/exilecraft/issues/2601) | /#2601 Fuel table: pipe digester methane into a small diesel engine with no redstone; it turns and drains about 2.3 mB a second. Ethanol drains about 1.7 mB a second; a bucket of diesel in a 6144 su engine lasts about 6.5 minutes. A bio pellet burns 1000 ticks in a furnace. A lit flare stack raises its chunk's air on the pollution map; an idle one doesn't. |  |
| ☐ | [#2607](https://github.com/cybersicilian/exilecraft/issues/2607) | Engine units: goggle a running water wheel and see a "Power: ... W" line under its su. Ride a minecart past a running engine (or stand on an airship with a portable engine) and look at it: "Uses ... MJ per km at ... km/h" shows while moving and goes when you stop. |  |
| ☐ | [#2619](https://github.com/cybersicilian/exilecraft/issues/2619) | Command Post: draw a circle with three or more units selected; each stops at its ring slot facing outward; a line faces the stroke's side, a wedge its point. If line/arc/ring/wedge recognition misfires with a real mouse, note which strokes (DrawnFormation thresholds). |  |

