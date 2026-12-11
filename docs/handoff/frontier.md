# Exile Frontier: state detail (moved out of HANDOFF.md)

The longer Frontier notes from HANDOFF.md's Current state, as of 2026-11-29. The summary stays in HANDOFF.md.

Exile Frontier: slice 1 (PR #15) and slice 2, the Sunken Foundry, Foundry Keeper and the Descent (PR #23, stacked), both build and start a server cleanly on the Mac; the Foundry had a visual pass on 2026-11-28 after Ian found the first look too plain. Later that day Ian reshaped it:
- The surface gatehouse is now the Wake Hall, the world spawn, where every player first wakes from a cryopod.
- Below the Keeper's Hall is an irregular 3D labyrinth with the Descent at its far end.
- The walls are Foundry stone, which is blast-proof and nearly unbreakable without a post-dungeon tool (the first Nether-side Tinkers metal, Ian's call; Exile Tinkers now registers the breaker test, heads in `#exile_tinkers:foundry_breakers`, #65 needs a dev-world check).
- Cryopods are block entities with a door animation, sounds and an Iteration counter per death (a Shallow Grave rise counts one too, without the pod: `CryoWake.respawned` asks `BoonVerbs.rose`). A first wake ends with a wake log on a lectern by the door, two hints and starter barrels (#67).
- No other structure starts within 32 chunks of (0,0) in the overworld (`FoundryClearing` and Frontier's first mixin, exempt tag `exile_frontier:allowed_near_foundry`, #47).
- The Foundry's guardian roster is data (`exile/foundry_spawns/{upper,deep}.json`), still vanilla stand-ins until #56's own mobs land. The see-through Descent doorway (#48) waits on the Immersive Portals jar and a Mac test.

The flat four-level maze is gone. New Frontier content is paused until things look good. Per the redundancy audit (#49) Frontier is moving onto Core's room rule and Commons' townsperson.
Frontier audit (2026-11-28, branch claude/frontier-audit): #10 (rooms through Core's scanner) and #12 (Foundry, Keeper, Descent) were already done in code and are closed. The bestiary format is pinned in `libs/exile-rules` (`bestiary/BestiaryEntry`, 7 tests) and written up in `docs/bestiary.md`; Frontier ships a page for each of its four living entity types (`data/exile_frontier/exile/bestiary/`) and `BestiaryCheck` validates every namespace's pages on reload and errors on a Frontier mob without one (#18). Core's book (#19) is still to be written and should read the pages through the same record. #9 is Frontier's one client playtest issue (seven checks); #13, #14, #53, #55 stay open.
Pack manifest (PR #64): the whole roster is pinned, about 166 Modrinth mods with dependencies resolved, plus Storage Drawers, Every Compat, Chipped (Rechiseled removed), Sophisticated Backpacks and RightClickHarvest added on Ian's calls. CurseForge-only mods (Neo Tinkers', Twilight Forest, ChemLib, ExtendedAE, FTB Ultimine, CelesTech, Chisels & Bits) are added on the Mac. The server boot test reaches Done on the Mac with every mod except Immersive Portals, which clashes with Sable (Create Aeronautics, #107); see `pack/BOOT-TEST.md` and #108 for the leftovers. No client boot yet.

Bestiary (2026-11-29): [#18](https://github.com/cybersicilian/exilecraft/issues/18) is closed. All six living Exile Frontier types on `user/Ian` at 6155ce8 have a page that parses and validates against `BestiaryEntry`: tolling_ring, tolling_bell, foundry_keeper, slag_regent, gale_orrery and orrery_planet. This was checked by compiling `libs/exile-rules` and running `parse().problems()` over every page; it was not re-checked by booting the game. The Legends mobs (shade, peddler, wayfarer) have no pages yet; that is [#236](https://github.com/cybersicilian/exilecraft/issues/236). [#17](https://github.com/cybersicilian/exilecraft/issues/17) remains open: the AI hook is explicitly deferred, and its drop-in bundle acceptance has not been met.

Frontier art (2026-11-29): [#14](https://github.com/cybersicilian/exilecraft/issues/14) is done on the local branch `claude/frontier-art-14` (commit 70c533f, based on `user/Ian` at 6155ce8). The branch has not been pushed because this agent was told not to push.

What the branch does:
- The Tolling Ring, the loose bell and the Foundry Keeper use real models, textures and glow layers, taken from the art workspace's batch 05b (`~/Documents/Projects/fg27-art/out/05b`). They have vanilla keyframe animations triggered by entity events, and GeckoLib is not used.
- The five residents have painted skins (batch 04).
- Eight items have their own textures: the first-slice items and scorchsteel.
- The keeper seal, cast lock, ascent gate and descent gate have their own textures.
- The four bestiary sketches are in `assets/exile_frontier/textures/bestiary/`.
- `tools/model-preview/` bakes and poses entity models offline into a textured contact sheet.

How it was checked: `./gradlew :exile-frontier:build --offline` passes, and every animation pose was rendered offline. It has not been seen in a game client.

Frontier placeholders the branch does not touch:
- The Foundry stone family and the cryopod belong to #66.
- The Slag Regent, the Gale Orrery and five rung 5 items belong to #181.

Town folk (2026-11-29): [#11](https://github.com/cybersicilian/exilecraft/issues/11) is closed. On `user/Ian` at 1f6b468, Frontier has no resident code left. Its specialists are Commons data (`data/exile_frontier/exile/townsfolk/*.json`), and boss flags reach Commons through `DailyTick.setArrivalFlagPredicate`. A headless GameTest, run from a scratch export, showed the Wayfinder, Peddler (coin held) and Mender (potion held) arriving through `DailyTick.runDay` as Commons townsperson entities. A negative control (no coin) failed as expected. The test is not in the repo yet: its patch is on [#243](https://github.com/cybersicilian/exilecraft/issues/243), along with a mock-player login crash and stale resident docs. This was not checked in a client.

Frontier playtest (2026-11-29): [#9](https://github.com/cybersicilian/exilecraft/issues/9) passes headless, and its work is on the local branch `claude/frontier-playtest-9` (commit c0fc8231, based on `user/Ian` at 1f6b468, worktree `/private/tmp/fg9-wt`). The branch has not been pushed. It adds four GameTests (`TollingRingGameTest`, `PortalLockoutGameTest` and two in `FoundryGameTest`) and a `gametest/TestPlayers` helper. `runServer` now sets `neoforge.enableGameTest`, so `/test runall` works on a real dev world.

What passed:
- The Tolling Ring: the fork summons it, the boss bar shows, a toll hits a grounded player and misses an airborne one, and four bells break off at half health.
- Nether portal frames do not light.
- `/locate biome exile_frontier:verdigris_wilds` finds the biome 45 blocks from spawn on a real world with TerraBlender.
- The Wake Hall is the spawn, and a new player's first wake puts them in a pod.
- At night the Archivist wakes the Keeper. Its death drops the Keeper's Crucible and opens the Descent.

How it was checked: all four tests pass on `runGameTestServer` and through `/test runall`. Two negative controls fail, as they should. #9's Housing and Peddler checks are superseded by the Commons migration and covered by #11/#243. Nothing was looked at in a client.
