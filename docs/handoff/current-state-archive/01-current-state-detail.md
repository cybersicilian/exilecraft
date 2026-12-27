[← Current state detail (index)](../current-state-archive.md)

## Current state detail

**Act 10 Reaches (12/19):** The ladder matches the lean Reach spec; lingering cut mid-boss and citadel references were removed from boss plans. The stabilizer GameTest now fails on missing prerequisites, but is uncompiled and unrun. Remaining work: sprite provenance and visual review [#3639](https://github.com/cybersicilian/exilecraft/issues/3639), focus recipe and material validation [#3640](https://github.com/cybersicilian/exilecraft/issues/3640), and the round-trip GameTest [#3641](https://github.com/cybersicilian/exilecraft/issues/3641).

**Sand-swimmer #2183 (12/20):** Existing implementation has the spawn, lures and bestiary, with the Mare Lurker as a stand-in. A surfaced swimmer now resumes its surface phase on reload; a GameTest covers surfaced and buried reloads. 997cb666e built. The reload test passed on both dedicated seeds. #2183 remains open for cue/spawn runtime verification, its own shared model and the unbuilt boss reuse.


**Long Noon #3300 (12/20):** Existing biome spawns, Belfry, dust recipes, outfit and generic repair verb are present; Act 10 pacing reports 234 rows. Overlapping players no longer multiply sunlight scan output. The quarter-rate helper has no production callers, the scan injects FE rather than routing the existing laser mirrors and sinks, and the Mirror Raider has no base-targeting behavior. Complete and verify those under [#3300](https://github.com/cybersicilian/exilecraft/issues/3300); Java is uncompiled and runtime checks are unrun.


**Stillwork #3302 (12/20):** The biome spawns, Tensium ore and drone loot, Great Dial and Horologist repair definition exist; Act 10 has 234 pacing rows. The rule only scans nearby vanilla furnaces and is incomplete for off-rule machines; the shaft-wound spring is absent, and the gear raider has no shaft-targeting behavior. Deduplicated overlapping player furnace scans. Java is uncompiled and gameplay unverified; continue [#3302](https://github.com/cybersicilian/exilecraft/issues/3302).

**Structure traps #1878 (12/20):** Existing replacements are wired but placed trap families remain unverified; see [structure rewrites](../../structure-rewrites.md). Keep [#1878](https://github.com/cybersicilian/exilecraft/issues/1878) open; art is [#3391](https://github.com/cybersicilian/exilecraft/issues/3391). No build or game run.

**Oak galls #3268 (12/20):** Existing gall item, pasture loot, tannin and dye recipes, icon and ledger row are wired. Added the pinned Dynamic Trees oak block loot-table ID and preserved the gall model when regenerating ring biomes. Static references checked against Dynamic Trees 1.7.2; no build or in-game verification. Keep [#3268](https://github.com/cybersicilian/exilecraft/issues/3268) open for pasture leaf drops and tub/dye gameplay verification.

**Reindeer lichen #3270 (12/20):** Existing carpet block, texture, lichen_mat, purple dye recipes, ruminant food tags and ledger row are present. Replaced moss substrate in lichen_ground with podzol and coarse dirt; its ground-replacement feature cannot safely place a carpet as soil. Static checks passed. Hand feeding and trough consumption, especially horses, llamas and reindeer, need runtime verification; Java and the game were not run. Keep [#3270](https://github.com/cybersicilian/exilecraft/issues/3270) open.

**Bee genetics #810 (12/20):** The checkout is readable. Audited the hash-verified pinned Complicated Bees 3.6.2 jar and recorded the integration sequence in `docs/progression/families/nature.md`: bees still use their own genome, upgrades expose numeric modifiers, Tribute rolls animal loot, Resurrection spawns mobs from drops, and Explorer awards vanilla XP. No implementation or runtime verification yet; [#810](https://github.com/cybersicilian/exilecraft/issues/810) remains open.

**Biome gems #3272 (12/20):** Existing generated Outwash rows and worldgen-only opalised bone supply alexandrite, kunzite and black opal; all three gem definitions exist. Strengthened GemFindsGameTest checks named hosts, biomes, tools and chances. Static data checks pass; Java is uncompiled and the GameTest unrun. Keep [#3272](https://github.com/cybersicilian/exilecraft/issues/3272) open until runtime verification.



**Art pass 12/19** (included in the newer fg27-test-all build, **individual art still needs review**, [#3628](https://github.com/cybersicilian/exilecraft/issues/3628)): the 25 sea creatures have their own silhouettes, painted skins and spawn eggs (`tools/textures/sea_creatures.py` with `sea_shapes.py`, `sea_kit.py`, `sea_paint.py`; `docs/art/sea-creatures.png`); the Fish Pot and Box Trap have their own textures and models (`tools/textures/traps.py`); the 17 gadgets and 16 trinkets have their own icons (sheets `gadgets_01`, `trinkets_01`, drafts from PixelLab while ChatGPT's quota was out) and wings and packs are drawn on the wearer (`gadget/client/WornGadgets`, `tools/accessories/wing_skins.py`). `missing_art.py` lists 41 stand-ins, down from 74. The audit of sky cities, specialists and jobs found no missing art, only reuse to decide: [#3629](https://github.com/cybersicilian/exilecraft/issues/3629).


**Art audit #3629 (12/20):** Decisions recorded in `docs/progression/DESIGN-CALLS.md`; implementation remains at [#3629](https://github.com/cybersicilian/exilecraft/issues/3629). Scanner: 39 stand-ins, two no-model reports.


**Mob variants [#2182](https://github.com/cybersicilian/exilecraft/issues/2182) (12/20):** Existing shared trait rules, shardling with bestiary/Systema name, and Dissonant Shard Brood/Backlash references were audited. Starwake now takes precedence over Dissonance and night Starborn souring bolts have a target. JSON checks passed; game-slot status cannot inspect processes in this sandbox, so GameTests are unrun and Java uncompiled. The requested Resonant mote drop is absent; earlier #533 call 2 removed motes, but the current request explicitly asks for them. Implement the item/drop and verify progression use; exercise natural spawn gates, every trait, shardling splitting and both invasion files in GameTests before closing #2182.


**Realm trade [#1919](https://github.com/cybersicilian/exilecraft/issues/1919) (12/20):** Checkout readable; #1849 closed. Existing player orders and gift deeds cover part; NPC proposals and letters are missing. Implement Java/Rust parity and LIVE fixture; run golden and cargo tests. No implementation completed.

**Set pieces #3241 (12/20):** Existing parser, matcher, twelve drawings, reload listener and delve/Haunt wiring were audited. Grave, lost-item, lair and telling glyphs now anchor matching existing plan contents; halls are recalculated around them. Focused standalone Java compilation and parser/matcher/anchor smoke check passed; no Gradle build or game run. Still needed: in-game verification, collision and traversal coverage, lord/risen/puzzle role integration, whole-delve fit and world-persistent once semantics. The renderer uses `r` for rubble, conflicting with the requested risen role. Keep #3241 open.


**War engines #1913 (12/20):** Bombard and Command gun crew implementations and registered GameTests already exist. The bombard test starts within range and checks a guard flag and a shell, not the approach or guard placement; the Command test uses a stand-in gun, and crewing recognizes artillery rather than vehicles. Actual Superb Warfare firing and vehicle sorties remain unverified or unimplemented. Game slot status could not inspect processes in this sandbox, so no GameTests were run. Continue [#1913](https://github.com/cybersicilian/exilecraft/issues/1913).


**December 20, 17:01 MST · fg27-test-all.** Installed wave 9 packages through bf30ea225. The baseline and updated New World reported [#3634](https://github.com/cybersicilian/exilecraft/issues/3634) LIVE season 1201, economy clock, 108 lands, 703 sites and price 0.80. Opened Self, returned, saved and exited. No forced turn or publish. Hashes, launch logs and recordings are under work/w9 in the Dec 19 sum workspace. Subsequent concurrent commits and test-only c25d5c0be are outside this build.


**Long Noon #3300 (12/20):** Existing biome spawns, Belfry, dust recipes, outfit and generic repair verb are present; Act 10 pacing reports 234 rows. Overlapping players no longer multiply sunlight scan output. The quarter-rate helper has no production callers, the scan injects FE rather than routing the existing laser mirrors and sinks, and the Mirror Raider has no base-targeting behavior. Complete and verify those under [#3300](https://github.com/cybersicilian/exilecraft/issues/3300); Java is uncompiled and runtime checks are unrun.
**Artefact summon art [#3355](https://github.com/cybersicilian/exilecraft/issues/3355) (12/20):** Added registered Phantom and Endermite types for the Wyrmling and bead serpent, retaining their vanilla behavior while synchronizing appearance through entity type. Added cuboid animated models and generated UV textures; changed the verbs to spawn them. They are uncompiled and unverified in game. The game slot refused launch because this sandbox cannot inspect running processes. Compile when authorized and inspect both summon silhouettes, animation, texture UVs, late tracking, reload and ordinary vanilla mobs in game; revise art as needed before closing #3355. Existing Wyrmling breath tracking uses a server weak map and is not restored on reload, independently of the new visual identity.

**Regional animals [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) (12/20):** Existing climate regrowth rules, persistent regional store, natural spawn gate, Bestiary abundance and registered GameTests are present. Newly player-bred offspring are marked as livestock and no longer thin wild populations; older livestock lack that marker. Java is uncompiled and GameTests unrun: game-slot process inspection was denied in this sandbox. Verify breeding exclusion and the actual spawn event, run the existing rules tests and GameTests, and decide how to handle pre-existing livestock before closing #3341.


**Hollowed oath [#3308](https://github.com/cybersicilian/exilecraft/issues/3308) (12/20):** Existing oath and title adapter paths were audited. The defector must now be near both player and member; a regression GameTest was added. The bargain test bypasses the real place check, whose blackstone heuristic admits other citadel rooms. Use generated sigil-hall room bounds and test actual interactions, including the Vigil titled beat. Java is uncompiled and GameTests unrun; #3308 remains open.


- [#2310](https://github.com/cybersicilian/exilecraft/issues/2310): existing map folio and signed letters submit realm orders. Letter events now run even without a chronicle teller, and the cached local view is invalidated when orders change. Still uncompiled and unverified in game: exercise actual table click through forged-claim war and season-event delivery through letter reply; the existing GameTest calls submission and delivery directly and does not prove either end-to-end outcome. Check offline recipients and local versus module turn behavior.


**Hollowing #3244 (12/20):** A tagged Haunt Heart is now placed in a clear spot in newly generated Haunt heart rooms when Exile Tinkers is present; the surface lantern no longer triggers Hollowing. JSON and diff checks passed; Java was not compiled and no game was run. The existing implementation is incomplete: its overcap scales every positive item attribute rather than rerolling only the chosen affix past cap; sealing only guards some pack stations, not every Apotheosis or other modification route; and the GameTest is not registered. Verify heart placement and interaction in a Haunt, implement and test those missing guarantees, and keep [#3244](https://github.com/cybersicilian/exilecraft/issues/3244) open.


**Room verbs [#3305](https://github.com/cybersicilian/exilecraft/issues/3305) (12/20):** Existing snapshot and database rules carry keep, yield, make and coin. The snapshot now counts workers eligible for room make using the local rule; the Rust day clears removed keeping factors. The 24 focused Rust life tests pass and the database module compiles (its unit suite has zero tests). Java is uncompiled and a live push/step remains unverified. Worker eligibility is an aggregate from the last game snapshot, bounded by database residents; pending database deaths or migrations can temporarily make it inaccurate until the game catches up. Keep #3305 open for end-to-end verification and resolving that limitation.


**Stillwork #3302 (12/20):** The biome spawns, Tensium ore and drone loot, Great Dial and Horologist repair definition exist; Act 10 has 234 pacing rows. The rule only scans nearby vanilla furnaces and is incomplete for off-rule machines; the shaft-wound spring is absent, and the gear raider has no shaft-targeting behavior. Deduplicated overlapping player furnace scans. Java is uncompiled and gameplay unverified; continue [#3302](https://github.com/cybersicilian/exilecraft/issues/3302).


**Long Noon #3300 (12/20):** Existing biome spawns, Belfry, dust recipes, outfit and generic repair verb are present; Act 10 pacing reports 234 rows. Overlapping players no longer multiply sunlight scan output. The quarter-rate helper has no production callers, the scan injects FE rather than routing the existing laser mirrors and sinks, and the Mirror Raider has no base-targeting behavior. Complete and verify those under [#3300](https://github.com/cybersicilian/exilecraft/issues/3300); Java is uncompiled and runtime checks are unrun.


**Regional animals [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) (12/20):** Existing climate regrowth rules, persistent regional store, natural spawn gate, Bestiary abundance and registered GameTests are present. Newly player-bred offspring are marked as livestock and no longer thin wild populations; older livestock lack that marker. Java is uncompiled and GameTests unrun: game-slot process inspection was denied in this sandbox. Verify breeding exclusion and the actual spawn event, run the existing rules tests and GameTests, and decide how to handle pre-existing livestock before closing #3341.


**Realm trade [#1920](https://github.com/cybersicilian/exilecraft/issues/1920) (2026-12-20):** Live Rust module far-town trade and focused tests exist, and full rules Cargo (including nine golden histories) and module Cargo pass. History SyntheticTowns does not run trade or carry its ledger; implement Java/Rust history parity and golden coverage before closing #1920. Portability guard fixed; #3645 closed.


**Gorse [#3266](https://github.com/cybersicilian/exilecraft/issues/3266) (12/20):** Existing shrub, worldgen, harvesting, sprites, dye and fuel data inspected; fixed generator to preserve the shipped item models. Static resource checks pass. Java remains uncompiled and new-world placement, harvesting, dye and kiln use need in-game verification; keep #3266 open.

- [#3627](https://github.com/cybersicilian/exilecraft/issues/3627) closed. After 8d979d6fd, both fresh seed 3589 jar-only runs saved 590 pieces in the Wind Shrine at chunk -287,-329. ba4024aae skips recursive shrine assembly when surveying natural heights. The same two wonder sites took 1.51s to find, down from 155s. First working command moved from 311s to 165s. [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) On the installed seed, a fresh isolated world with the standard parent grid and full frequency still produced zero plans in 142 candidates. The usual frequency produced zero in 61. Increasing frequency alone is insufficient. No worldgen change shipped. Goety skips C and E on the previous trial because their stairs would intersect tower roofs. Compare nonempty planned expansions against saved starts.


**Capital migration [#3551](https://github.com/cybersicilian/exilecraft/issues/3551) (12/20):** Static audit only: `lookup` includes the steered original ring chunk after current positions, and `/locate` sorts candidates by distance; placement still uses current history and has no saved-world access. Settler, Starwatch and Hollowed sets name seats; Adherent currently does not. No pre-history replay or duplicate prevention verified. This worktree has no pack server or built mod artifacts, and game-slot status cannot inspect processes. Replay a saved pre-history start with a matching old build, then upgrade, locate from both sides and visit the seat; design a world-aware saved-start guard and test fresh worlds and restart behavior. Keep #3551 open.


**Windmill [#2700](https://github.com/cybersicilian/exilecraft/issues/2700) (12/20):** Existing forming trigger, speed upgrades and GameTest inspected. The test checks the speed registry, skips successfully without Create, and does not prove bearing output; compilation, actual GameTest and client verification remain. The build queue could not create its cache directory in this sandbox. The mill-specific sound and town worldgen remain open; LTAB lists `big_windmill` in its plains structure set but town placement and appearance are unverified. See [windmills](../../windmills.md).


**Seed packet tests [#3525](https://github.com/cybersicilian/exilecraft/issues/3525) (12/20):** Fix 9f461a893 passed both tests in the packaged runner. The module-specific `:exile-genomics:runGameTestServer` remains unverified: sandbox denied Gradle cache and game-slot process access. Run with the game-slot guard; keep #3525 open.
