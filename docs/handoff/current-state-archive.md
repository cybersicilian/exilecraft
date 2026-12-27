# Current state detail

**Act 10 Reaches (12/19):** The ladder matches the lean Reach spec; lingering cut mid-boss and citadel references were removed from boss plans. The stabilizer GameTest now fails on missing prerequisites, but is uncompiled and unrun. Remaining work: sprite provenance and visual review [#3639](https://github.com/cybersicilian/exilecraft/issues/3639), focus recipe and material validation [#3640](https://github.com/cybersicilian/exilecraft/issues/3640), and the round-trip GameTest [#3641](https://github.com/cybersicilian/exilecraft/issues/3641).

**Sand-swimmer #2183 (12/20):** Existing implementation has the spawn, lures and bestiary, with the Mare Lurker as a stand-in. A surfaced swimmer now resumes its surface phase on reload; a GameTest covers surfaced and buried reloads. 997cb666e built. The reload test passed on both dedicated seeds. #2183 remains open for cue/spawn runtime verification, its own shared model and the unbuilt boss reuse.


**Long Noon #3300 (12/20):** Existing biome spawns, Belfry, dust recipes, outfit and generic repair verb are present; Act 10 pacing reports 234 rows. Overlapping players no longer multiply sunlight scan output. The quarter-rate helper has no production callers, the scan injects FE rather than routing the existing laser mirrors and sinks, and the Mirror Raider has no base-targeting behavior. Complete and verify those under [#3300](https://github.com/cybersicilian/exilecraft/issues/3300); Java is uncompiled and runtime checks are unrun.


**Stillwork #3302 (12/20):** The biome spawns, Tensium ore and drone loot, Great Dial and Horologist repair definition exist; Act 10 has 234 pacing rows. The rule only scans nearby vanilla furnaces and is incomplete for off-rule machines; the shaft-wound spring is absent, and the gear raider has no shaft-targeting behavior. Deduplicated overlapping player furnace scans. Java is uncompiled and gameplay unverified; continue [#3302](https://github.com/cybersicilian/exilecraft/issues/3302).

**Structure traps #1878 (12/20):** Existing replacements are wired but placed trap families remain unverified; see [structure rewrites](docs/structure-rewrites.md). Keep [#1878](https://github.com/cybersicilian/exilecraft/issues/1878) open; art is [#3391](https://github.com/cybersicilian/exilecraft/issues/3391). No build or game run.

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


**Windmill [#2700](https://github.com/cybersicilian/exilecraft/issues/2700) (12/20):** Existing forming trigger, speed upgrades and GameTest inspected. The test checks the speed registry, skips successfully without Create, and does not prove bearing output; compilation, actual GameTest and client verification remain. The build queue could not create its cache directory in this sandbox. The mill-specific sound and town worldgen remain open; LTAB lists `big_windmill` in its plains structure set but town placement and appearance are unverified. See [windmills](docs/windmills.md).


**Seed packet tests [#3525](https://github.com/cybersicilian/exilecraft/issues/3525) (12/20):** Fix 9f461a893 passed both tests in the packaged runner. The module-specific `:exile-genomics:runGameTestServer` remains unverified: sandbox denied Gradle cache and game-slot process access. Run with the game-slot guard; keep #3525 open.


## Fossils slice #2531 (2026-12-20)

Pinned 1.4.9 jar SHA-512 verified; 25 spawn-egg creatures and tree parts pass naming coverage; 21 bestiary pages are current. Expanded Legacy ledger globs into hidden tag and recipe cuts using a jar index; Species common dig-site loot now includes fossils. Upstream fossil ore still drops ancient gear artifacts: audit all acquisition and Anu summon paths, woods, worldgen and brushing integration; regenerate loot through its source and verify in game. `gen_systema.py --check` reports unrelated missing `exile_frontier:hundredcar`; progression generator reports pre-existing bosses ledger errors. No game boot.


**December 20, 17:01 MST · fg27-test-all.** Installed wave 9 packages through bf30ea225. The baseline and updated New World reported [#3634](https://github.com/cybersicilian/exilecraft/issues/3634) LIVE season 1201, economy clock, 108 lands, 703 sites and price 0.80. Opened Self, returned, saved and exited. No forced turn or publish. Hashes, launch logs and recordings are under work/w9 in the Dec 19 sum workspace. Subsequent concurrent commits and test-only c25d5c0be are outside this build.

**Tar pits [#3273](https://github.com/cybersicilian/exilecraft/issues/3273) (12/20):** Existing named bowl, Outlands placement, Oritech crude and ledger entries were checked against their generated data and refinery tag; generator reproduces the checked-in files. New-world generation and appearance remain unverified in game; keep #3273 open until checked.

**Tepui endemics [#3275](https://github.com/cybersicilian/exilecraft/issues/3275) (12/20):** Removed Blooming Nature’s two original jungle Bird of Paradise features; the existing tepui cap placement, herbarium and alchemy entries remain. JSON and upstream feature IDs checked; newly generated worlds and collecting/alchemy gameplay remain unverified. Flutter placement and overworld spawn removal also need runtime verification. Keep #3275 open.

- **#1910 on-screen realm siege:** Existing integration and culture files were audited; siege events now reach the handler without the chronicle teller, and faded sieges report a defender hold with a distinct deed per invasion run. Uncompiled and GameTest unrun. The existing GameTest calls `raiseAt` directly and manually copies IDs, so it does not prove the event-to-outcome path. Pending sieges can miss their only handover while another raid is active; wave timing can finish before two nights. Complete and verify these under [#1910](https://github.com/cybersicilian/exilecraft/issues/1910).

**December 20 playtest:** See [current state detail](docs/handoff/current-state-archive.md).

- Preserve the existing save and economy link. The original link with f730b8b66 and 2fff21ec4 took 80 seconds and generated 1,939 Chronicle entries. Last pass one manual turn moved 1200 to 1201. cfe42e5d4 separates queued turns from the acknowledged season. Use the launcher's bundled Microsoft Java 21, an awake display, pack/tools/client-launch.py and the game slot. If GLFW reports no primary monitor, check display sleep. No account sign-in is needed for offline Tester. The old CLI profile failed an admin request. Do not replace the save with the pre-link backup.
- Rolling buildMods and rules passed in 13m57s with 3,475 passes and five skips in five suites. Verified 23 dedicated and 22 installed client jars. Six changed. [#3638](https://github.com/cybersicilian/exilecraft/issues/3638) The installed client and dedicated server agreed on all 55,386 active recipe IDs. The plastic conflict and both missing model warnings disappeared. Four other tag conflicts remain.
- **Packaged checks.** Wave 9 recovered Claude’s hearth automation guard, real crop-drop tests and Cook’s Table test isolation in 9f461a893 and the Dissonance visual changes in bd8d7d1e3. The focused packaged run passed 35 of 36 checks. Only the greenhouse formation fixture failed. New Delve dials and clues survived save, unload and reload. The gate rejected wrong settings and opened on the correct answer. After reloading both chunks, three movable and three fixed pointers retained their items and zero drop chance. Existing empty plots still need review. c25d5c0be replaces the client-config-dependent mock in GreenhouseLadderGameTest. Retest on the next build.
- **Profile.** [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) The fixed New World view improved from 30.99 to 44.56 FPS and from 50.47 to 37.08 ms p95 per frame. Integrated TPS fell from 19.60 to 19.36 and p95 tick time rose from 68.74 to 82.62 ms. Host load was lower and more entities were loaded. The server regression remains open.
- [#3643](https://github.com/cybersicilian/exilecraft/issues/3643) closed for the original delivery check. Repeat reliability remains under [#3613](https://github.com/cybersicilian/exilecraft/issues/3613) and [#3636](https://github.com/cybersicilian/exilecraft/issues/3636). The middle run reached a harness cap with 54 results after a kill dropped strips and hooves without beef. The final run fetched a bow, delivered beef, left a pair and passed the three other hunt cases. Check the drop list alongside the crate under Async.
- [#3636](https://github.com/cybersicilian/exilecraft/issues/3636) recovery. Claude changes restored in 9f461a893 and bd8d7d1e3 include the stove tick guard and Dissonance variants. [#3496](https://github.com/cybersicilian/exilecraft/issues/3496) terrain and cave generation remain outside this build. [#3463](https://github.com/cybersicilian/exilecraft/issues/3463) 6b42d663e shares live requests, isolates cancellation and rejects stale quest completions. 19 Scribe and 18 HTTP fixture tests passed. No provider calls. [#1733](https://github.com/cybersicilian/exilecraft/issues/1733) still needs 62 modifier sprites. [#1454](https://github.com/cybersicilian/exilecraft/issues/1454) plans consume cores and the skill bridge exists. Individual activations remain unverified.

- [#3312](https://github.com/cybersicilian/exilecraft/issues/3312) closed for the reload criterion. fb2b8f4b9 fixed all 28 crystal recipe inputs. The two integrated and two dedicated loads had no matching modifier, Endless or retired lore errors. Both dedicated logs were also clean of the old leaf, laser, quarry and Prometheum errors. The corrected models reached the client title without the five loader errors. All test processes exited and the temporary probe jar was removed. Other work merged after the build, including the Act 10 Reach changes, so the installed jars only attest to the tested revisions.
- [#3553](https://github.com/cybersicilian/exilecraft/issues/3553) closed. d7ef67192 drops stale reclaimed unload retries and probes command readiness. d2a2f4e8f avoids waiting on unloaded crystal neighbors. f912fa241 reads only ready stores on the server thread. Standard Async Survey pass 2 on the s27 copy stopped in 7.01, 4.73 and 4.31 seconds. All saved, all exit 0. Changed blocks persisted across both restarts. The first pass skipped 1,460 stale retries and drained to zero. [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) covers remaining play stalls and re-profiling.
- The installed module matched local WASM. A disposable reconstruction at ff9b5356c matched all 25 live table definitions. With deletion disabled, the upgrade retained test worlds, ledgers, seasons and economy IDs. The matching live plan required a client disconnect for the rebuilt my_worlds view. History replay matched 33,027 events. The scheduler turned season 1207 without a player (e7518d228). All 18 simulation client tests passed against the local server with installed and freshly compiled clients. [#3534](https://github.com/cybersicilian/exilecraft/issues/3534) closed after testing all 16 Java terrain feature kinds through turn 1201 and the Rust parity check. The hosted schema matches all 33 tables and 26 reducers.
- Focused Java checks passed, including 21 story and writing tests and 27 sky tests. All 971 advancement nodes, 10,963 part sprites and 11,372 datapack JSON files passed their respective checks. Composite returned #1164, #1569 and #1662 to review via work-state after receipt checks. Retain the evidence on those cards and preserve the old worktrees.


**Sea creatures #3624 (12/20):** Ian approved all 25; first-draft entities and spawn eggs exist. The sea generator's `--check` passes for 109 files. Each creature has an individual completion issue [#3648–#3672](docs/oceans.md#sea-creatures-of-our-own-2026-12-18) for its unfinished job and verification. Client checks of third-party natural spawns and sea fullness remain outstanding under #3624; art and eggs are tracked in #3628. Game-slot status could not inspect processes in this environment, so no client was launched. Keep [#3624](https://github.com/cybersicilian/exilecraft/issues/3624) open.


**Skill Ponder [#3238](https://github.com/cybersicilian/exilecraft/issues/3238) (12/20):** All 163 skills have generated scenes and `--untold` reports zero. Corrected the Notice Board card scene and regenerated the stale Mining skill scene; both Ponder generator checks pass. Skill-page playback still needs an in-game check; no client was launched. Keep #3238 open.
**Fantasy atlas [#3207](https://github.com/cybersicilian/exilecraft/issues/3207) (12/20):** The existing Ledger map repaints carried map sheets and syncs live overlays; it does not read the shared atlas or world-map export. Fixed border-grid coverage at the far edge and added a regression test. The feature still needs shared-bundle integration and an in-game check; game-slot process inspection was denied, and this change was not compiled.


**Thrummother visuals [#2659](https://github.com/cybersicilian/exilecraft/issues/2659) (12/20):** Added a dedicated heat-bee shell texture and Piping gear ledger row. Synced heat tint, heat particles, pipe and modifier sprites, and heat-ball sound already exist. Particle-set check passes; ledger generator has two pre-existing errors and stale outputs. Java was not compiled and appearance was not checked in game; keep #2659 open for compilation, client verification, and ledger regeneration.


**Starforge transfer [#2987](https://github.com/cybersicilian/exilecraft/issues/2987) (12/20):** Corrected the GameTest’s assumption that trophy parts cannot also be ordinary station ingredients; it checks unready vises do not transfer or spend fuel, then exercises transfer and repeat refusal. GameTest remains unrun: game-slot process inspection returned an error and machine load exceeded 100. Keep #2987 open for a slot-guarded run and fixes for any failures.


**Strikefields [#3299](https://github.com/cybersicilian/exilecraft/issues/3299) (12/20):** Weather2 is configured for the Reach and scheduled strikes now require a thunder-capable storm overhead; rod search checks every column and compares rod height with exposed players. Existing hall, fauna, Fulgurium and Lineman repair wiring need in-game verification. The quarter-rate multiplier still has no machine callers; native Weather2 bolts do not yet target conductors or charge capacitors, and the scheduled strike is still separate from those bolts. Verify Weather2 dimension-list parsing, grounding and multiplayer behavior; complete the rate integration before closing #3299. Act 10 pacing reports 234 rows. Java was not compiled or booted. Pack config checks also report a pre-existing Distant Horizons generatorPlan mismatch.


**Twilight map cuts [#3512](https://github.com/cybersicilian/exilecraft/issues/3512) (12/20):** The Twilight ledger generator now reproduces its 661-row CSV, preserving later decisions in `ledger_overrides.json`; its `--check` passes. Map cuts and loot replacements remain gated on the atlas play checks (#2489/#3450); #1790 remains unchecked, and the Labyrinth layer and map focus still need decisions. Keep #3512 open.

- 9239890f1 completes country rock and shape fallback ([#3632](https://github.com/cybersicilian/exilecraft/issues/3632)). 39ea1d85e restores Tinkers wear and ff869f034 selects an ingot with known makeup. 556f3add5 corrects the Ars turret tile, shade expiry, quarry condition and globe expectation. With Tide 2.1.1, all three [#3607](https://github.com/cybersicilian/exilecraft/issues/3607) checks passed twice after a9fd84fc1 and the [#3606](https://github.com/cybersicilian/exilecraft/issues/3606) baited-line test passed above and below ground. Both closed. The 84 pre-existing worktree paths belong to other sessions.

**Element roads [#2782](https://github.com/cybersicilian/exilecraft/issues/2782) (12/20):** Beryl and zircon lab recipes and zirconium rod cladding are wired; thorium lab ring requirements corrected. Specific Apotheosis gem matching is implemented but Java is uncompiled and the roads are not tested in game. Verify tags, recipe visibility, gem matching and both thorium sources in a pack session; keep #2782 open until verified.


**Sky critter art [#2785](https://github.com/cybersicilian/exilecraft/issues/2785) (12/20):** Prompts and registrations added; draft shell was denied, so models and concept sheets remain to generate and verify in client. Existing creature asset check passes; Java uncompiled.


**Fantasy atlas [#3207](https://github.com/cybersicilian/exilecraft/issues/3207) (12/20):** The existing Ledger map repaints carried map sheets and syncs live overlays; it does not read the shared atlas or world-map export. Fixed border-grid coverage at the far edge and added a regression test. The feature still needs shared-bundle integration and an in-game check; game-slot process inspection was denied, and this change was not compiled.

## December 20 wave 10 checks

**December 20, 19:52 MST · fg27-test-all.** Wave 10 through 713d178fc installed. 3,476 tests passed, five skipped. Verified all 23 dedicated and 22 client jars. New World reported [#3634](https://github.com/cybersicilian/exilecraft/issues/3634) LIVE season 1202, economy clock, 108 lands and 703 sites. Ledger, save and exit passed. No forced turn or publish. Logs under Dec 19 sum work/w10. See [earlier runs](docs/handoff/current-state-archive.md).

- [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) First run compared with baseline. New World improved from 26.25 to 29.41 FPS and frame p99 from 87.84 to 79.97 ms. Integrated TPS fell from 17.76 to 13.77. Ticks over 100 ms rose from 160 to 391. This remains a server regression. A repeat with fewer late entities reached 37.62 FPS and 18.98 TPS. Tiger lost all five prey links on reload. All 55,386 active recipes matched byte for byte between the updated installed client and the fresh packaged server. The incorrect oritech:plastic_blockblockinv remained absent and tfmg:crafting/materials/plastic_sheet produced nine oritech sheets. Both ecology exports retained the same 1,408 rows. See [#3638](https://github.com/cybersicilian/exilecraft/issues/3638) for reload variance.
- [#3636](https://github.com/cybersicilian/exilecraft/issues/3636) 41 of 43 checks passed on the fresh packaged server. Greenhouse formation, watering, lighting and sealing passed. Frost and fed hydroponic growth failed. Six fixed or movable Delve pointers retained arrows and zero drop chance after unloading and reloading both chunks. Restored inventory-only fur [#3310](https://github.com/cybersicilian/exilecraft/issues/3310) and Slider projectile deflection [#732](https://github.com/cybersicilian/exilecraft/issues/732). [#3496](https://github.com/cybersicilian/exilecraft/issues/3496) 91fcd6b78 restored Claude 6193d36d79a terrain and cave work. All 10 Lens views completed on full-pack seed 2027. Five sampled chasm floor points have connected air routes down at least 18 blocks. Biome edges, ordinary rifts and generation cost remain open.



**Provocations [#3375](https://github.com/cybersicilian/exilecraft/issues/3375) (12/20):** A standalone check exercises the shipped threshold rows. Grove warden, species-specific predators and hive/jelly remain to implement; machine integration and spawns need game verification.

**Provocation spawns [#3375](https://github.com/cybersicilian/exilecraft/issues/3375) (12/20):** Existing implementation now guarantees a warning before a spawn even for a large increment and isolates hunting counters by species; only player kills provoke. Pure rule compiled and exercised independently. Java integration is uncompiled; existing generic predator/guardian placeholders, jelly and hive behavior need review and in-game verification before closing the issue.



**Winter Giant [#3381](https://github.com/cybersicilian/exilecraft/issues/3381) (12/20):** Existing seasonal giant, bestiary and rules tests are present. Target selection now considers only towns eligible for an invasion, preventing an unwatched larger town from blocking a watched one. Three pure rules tests passed with a standalone Java harness; Legends integration is uncompiled and its GameTest and in-game encounter remain unverified. Invasions require a player within 128 blocks, despite the giant rules' 512-block selection range; assess that constraint in the game check.


**Provocations [#3375](https://github.com/cybersicilian/exilecraft/issues/3375) (12/20):** A standalone check exercises shipped threshold rows; grove warden, species-specific predators and hive/jelly remain. Existing implementation now guarantees a warning before a spawn even for a large increment and isolates hunting counters by species; only player kills provoke. Pure rule compiled and exercised independently. Java integration is uncompiled; existing generic predator/guardian placeholders, jelly and hive behavior need review and in-game verification before closing the issue.


**Cybernetics Interface [#3554](https://github.com/cybersicilian/exilecraft/issues/3554) (12/20):** Remote use now shares the empty-hand gesture packet and checks its conditions on the server. Java is uncompiled; game-slot process inspection was denied, so verify an implanted player with Interface can use a terminal five blocks away and check the negative cases before closing the issue.

**Cloud underside [#3491](https://github.com/cybersicilian/exilecraft/issues/3491) (12/20):** Interpolated mountain distances and added smooth variation to the outer closure fade while preserving the closed core. Java and the new regression test are unbuilt; the game-slot guard could not inspect processes, so the required y~70 mountain screenshot and visual acceptance remain open.
**Olsyippius templates [#3480](https://github.com/cybersicilian/exilecraft/issues/3480) (12/20):** Investigated placement and recorded the four pieces’ coordinates and integration constraints in `docs/places/olsyippius.md`. All four designs, templates, placement changes and in-game checks remain open; quarter templates are not currently placed by `Capitals.lay`.





**Abyss seabed siting [#3610](https://github.com/cybersicilian/exilecraft/issues/3610) (12/20):** Selected overworld seabed landmark sites reject open abyss columns and floors below y -44; vanilla monument starts reject open abyss columns. Java is uncompiled. Vent Field smoker, floor and sulphide mound features still need an overworld-only abyss guard; preserve Fathom smokers. Boot and placement audit remain blocked because game-slot cannot inspect processes in this sandbox.

**Twilight map cuts [#3512](https://github.com/cybersicilian/exilecraft/issues/3512) (12/20):** Ledger check passes; atlas play checks and map decisions remain. [Details](docs/handoff/current-state-archive.md).

## Current state details archived 2026-12-20

**Loaded-edge fog [#3588](https://github.com/cybersicilian/exilecraft/issues/3588) (12/20):** DH coverage selects the loaded wrapper for the current client level in multiplayer and every dimension; unavailable coverage stays unknown. DH 3.4.1 bytecode supports this lookup. Java is uncompiled and live client-only repository responses and fog behavior remain unverified; check server, Nether and Welkin, shader and DH combinations, fast flight and reopening.

**Commission windows [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) (12/20):** Dressing selects stocked period panes with a wall-family preference and the Wayworks helper replaces plain pane cells in commissioned templates. Eight generated farmhouse templates across four traditions and two pane choices passed a decoded-cell check; Java remains uncompiled and in-game billing needs verification.

**Provocations [#3375](https://github.com/cybersicilian/exilecraft/issues/3375) (12/20):** Threshold checks pass; warning precedes spawns, hunting counters are per species, and only player kills provoke. Java integration is uncompiled; grove warden, species-specific predators, hive/jelly, machine integration and spawns need implementation or in-game verification.

**Glasswort [#3350](https://github.com/cybersicilian/exilecraft/issues/3350) (12/20):** Added campfire burning to ChemLib soda ash; existing marsh placement, lab route and glass flux are linked. Data checks pass. Installed-mod reuse audit and in-game placement and recipe verification remain; no game was launched.

**Skill Ponder [#3238](https://github.com/cybersicilian/exilecraft/issues/3238) (12/20):** All 163 skills have generated scenes and `--untold` reports zero. Corrected the Notice Board card scene and regenerated the stale Mining skill scene; both Ponder generator checks pass. Skill-page playback still needs an in-game check; no client was launched. Keep #3238 open.

## December 20 additional current state

**Notice-board scripts [#3586](https://github.com/cybersicilian/exilecraft/issues/3586) (12/20):** Sound-derived Deepsong and Between parity fixtures added and generated fixtures refreshed; generator freshness checks pass. Requested Gradle tests and compilation cannot enter the shared build queue in this sandbox; the game slot cannot inspect processes, so the in-game figure, reading, book and sign checks remain.

**Reach sprites [#3639](https://github.com/cybersicilian/exilecraft/issues/3639) (12/20):** The three current item PNGs match the committed `standins_07` draft and `item_drafts.py` fitting exactly. Ore and translucent rift remain from the original Reach art; their draft and generator have not been located. Screen capture reports a locked display, and game-slot status cannot inspect processes in this sandbox. Visual style review in-game for all five and block provenance or redraw remain open.

**Rift stabilizer [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) (12/20):** GameTest uses formed-machine dispatch and checks the return position; missing prerequisites already fail. Build and GameTest are blocked by sandbox access to the build queue and Gradle wrapper; round trip remains unverified.

**Weather [#3559](https://github.com/cybersicilian/exilecraft/issues/3559) (12/20):** Oarfish uses local storm outlook; rain guard passes. Build, fresh-world Wayworks and pack weather checks remain open.


**Notice-board scripts [#3586](https://github.com/cybersicilian/exilecraft/issues/3586) (12/20):** Details and remaining verification: [current-state archive](docs/handoff/current-state-archive.md).

**Reach sprites [#3639](https://github.com/cybersicilian/exilecraft/issues/3639) (12/20):** Details and remaining verification: [current-state archive](docs/handoff/current-state-archive.md).

**Rift stabilizer [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) (12/20):** Details and remaining verification: [current-state archive](docs/handoff/current-state-archive.md).

- #3592: Sky towns now receive a `site:sky` market basket for stone, ore and timber (including existing recorded docks); structure discovery marks the dock gate through `WayIn`. Uncompiled and not booted. Exports, flyer kit and usable perches, berths, water and verification remain open; see `docs/sky-cities.md`.

**Weather [#3559](https://github.com/cybersicilian/exilecraft/issues/3559) (12/20):** Details and remaining verification: [current-state archive](docs/handoff/current-state-archive.md).

**Loaded-edge fog [#3588](https://github.com/cybersicilian/exilecraft/issues/3588) (12/20): Work and verification remain open; [details](docs/handoff/current-state-archive.md).
**Commission windows [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) (12/20): Work and verification remain open; [details](docs/handoff/current-state-archive.md).

**Annal daemon [#3189](https://github.com/cybersicilian/exilecraft/issues/3189) (12/20):** Batch tail frames now recover all rows or none after a torn write; legacy single-row frames remain readable, but older readers need the updated format. Store and daemon Rust tests pass. The existing Unix-gated TCP, owner token, range streaming and Java client are partial U2 pieces; native rules, signed deeds, non-Unix TCP, in-process fallback, game-managed sidecar and the under-5-ms game round trip remain open.


**Fishing progression [#3608](https://github.com/cybersicilian/exilecraft/issues/3608) (12/20):** Regenerated the progression ledger and added level-one Fishing XP for all five made bait recipes. The progression check and regeneration verification pass; in-game XP was not tested.

**Instrument HUD [#2949](https://github.com/cybersicilian/exilecraft/issues/2949) (12/20):** Existing nine synced gauges and overlay suppression were audited; creature tally switching and packet detail lengths were hardened. Figures now draw persistently beside rows, and names appear on pointer hover or Alt. Hover availability while playing, layout, reading fidelity, compilation, GameTests and live display remain unverified; keep #2949 open.

**Starforge transfer [#2987](https://github.com/cybersicilian/exilecraft/issues/2987) (12/20):** Verification remains open. [Details](docs/handoff/current-state-archive.md).

**Resident outfits [#2995](https://github.com/cybersicilian/exilecraft/issues/2995) (12/20):** The Wallwright and Hollowed defector have distinct generated wide and slim outfit parts, registered in the look kit. `python3 tools/skins/build.py --check` passes; in-game appearance has not been checked.

**Fossils [#2531](https://github.com/cybersicilian/exilecraft/issues/2531) (12/20):** Naming passes on pinned jar; cut globs expanded and dig-site fossils added. Acquisition cuts, generation and in-game checks remain; see [detail](docs/handoff/current-state-archive.md).


**Hive seam [#3566](https://github.com/cybersicilian/exilecraft/issues/3566) (12/20):** Hive floor has a separate Act 7 seam, accepting starsteel, adamant and tier-8 heads; the Undergarden retains iron. An epoch 10 replay upgrades existing hive mantle seams. JSON parsed; Java compilation, GameTests and live migration remain unverified.


**Town Salepoints [#3283](https://github.com/cybersicilian/exilecraft/issues/3283) (12/20):** Unsafe purchase and hint hooks disabled; buffer holds customer offers. Implement real owner-stock purchases and verify in game; Java uncompiled.


### Current state carried forward from merge 2026-12-21

**Cleaner Shrimp [#3661](https://github.com/cybersicilian/exilecraft/issues/3661):** Added an injured native large-swimmer station queue and a GameTest; reef spawn modifier checked statically. Queue order uses entity ID, and third-party fish and healthy fish do not join; no special drop was specified. Compile, run the GameTest, verify natural reef spawning, and inspect model, animation, egg and behavior in a client. Sandbox denied build queue access and game-slot process inspection.

**Fathom fishing [#3686](https://github.com/cybersicilian/exilecraft/issues/3686):** Investigation found no deep-line implementation: Tide hooks float and expire beyond ~35 blocks; the depth meter reads the player, and Tide biome matching also accepts a nearby biome. Zone catch tables and a reachable, seam-aware deep-line mechanism remain to be designed and verified; see `docs/fathom.md`.

**Whale Shark [#3662](https://github.com/cybersicilian/exilecraft/issues/3662):** Added GameTest coverage for empty-hand fin holding and krill pursuit and eating. Spawn data lists all three intended waters. Compilation, GameTest, natural spawning and client inspection remain unverified: sandbox denied build queue access and game-slot process inspection. No special drop was specified.

**Horseshoe Crab [#3663](https://github.com/cybersicilian/exilecraft/issues/3663):** Spring-tide shore targets and spawning particles now require exposed sand beside water; GameTest added and generated roster/skins checked. Game slot cannot inspect processes and build queue access is denied in the sandbox: compile, GameTest, natural spawns and client inspection remain open. No eggs are laid; no special drop was selected.

**Hermit Crab [#3664](https://github.com/cybersicilian/exilecraft/issues/3664):** Shell trade now synchronizes and restores a larger shell; GameTest added. Spawn modifiers and gift table checked statically. Compile and run the GameTest, verify natural spawning in all three waters, and inspect shell, model, animation and egg in a client; game-slot process inspection is denied in the sandbox. The larger existing shell is a placeholder for art review #3628.

**Yeti Crab [#3665](https://github.com/cybersicilian/exilecraft/issues/3665):** Natural spawn heat check and wandering now use nearby magma; tall smoker tips are included. GameTest added but unrun; compile, natural spawns and client inspection remain open because sandbox denied build queue and game-slot process inspection. Magma is a proxy for a live vent; a crab whose vent is removed remains in place rather than despawning.

**Oarfish [#3668](https://github.com/cybersicilian/exilecraft/issues/3668):** Depth and storm movement implemented; standalone rules and spawn entries checked. Compile, natural spawns and client inspection remain open; sandbox denied build queue and game-slot process inspection.

**Sea cucumber [#3669](https://github.com/cybersicilian/exilecraft/issues/3669):** Current-facing and submerged clay gating added; six standalone bearing cases and generated spawn data checked. Gradle queue access denied; Java integration, natural spawning, herd behavior and client model, animation and egg remain unverified. Still ocean water uses a northward placeholder bearing.

**Pack Crab [#3670](https://github.com/cybersicilian/exilecraft/issues/3670):** Its self-steering now follows a lead holder; a GameTest covers cargo persistence and speed. Generated roster and skins match sources. Java remains uncompiled: Gradle wrapper lock was denied by the sandbox. Run the GameTest and verify natural spawning, lead, cargo, model, animation and egg in a client; style checker needs SciPy.

**Escapement [#3547](https://github.com/cybersicilian/exilecraft/issues/3547):** 112 collision errors remain; 135 skipped-clip overlaps are documented todos.

**Capital water landings [#3550](https://github.com/cybersicilian/exilecraft/issues/3550):** New avenue extensions reach water; Java uncompiled. Verify seed 314 Starwatch and Settler in newly generated chunks.

**Windspar [#3540](https://github.com/cybersicilian/exilecraft/issues/3540) (12/20):** Eastward crown kit added; JSON parses, Java uncompiled. Gradle wrapper lock denied. Run both requested Dynamic Trees GameTests and inspect summit crowns; confirm prevailing wind direction.

**Purpose verbs [#3695](https://github.com/cybersicilian/exilecraft/issues/3695):** Recorded implementation-backed jobs for Kobeko, Magpie and Former Self; Kobeko’s row follows the technical-entity wildcard so the audit sees it. The Kobeko menu holds equipment, not general cargo.

**Specialist relocation [#3611](https://github.com/cybersicilian/exilecraft/issues/3611):** Corrected three wares against the progression ledger: Cook sells ChemLib salt, and Trapper’s nonexistent hunt-banner item and Marshal’s world-only dart trap are removed. The 15 original definitions parse and none of their wares occur in the recipe-viewer hidden tag. The existing relocation GameTest covers ledger movement, but not a member invoking the packet or the Census Board display. A 2026-12-18 issue comment reports both builds and 86 Commons GameTests passed; this turn’s build was denied access to the rolling queue, and game-slot process inspection was denied. Booted pack verification, all ware registry resolution, and arrival/appearance/shop checks remain open. Aeronaut uses the Gale Orrery flag and a bedroom, not a held item.


### Current state moved from HANDOFF, 2026-12-27

**Market wind stall [#3448](https://github.com/cybersicilian/exilecraft/issues/3448):** Weather2 Sky uses global/gust/event speed instead of positional terrain sampling, and Wind Sense is checked before visibility wind. Java remains uncompiled. Profile settlement layout and repeat seed 27 market reload and clean quit at render 7/simulation 5 with and without the perk; game-slot process inspection is denied in this sandbox. Wind no longer includes Weather2’s local height adjustment.

**Man o' War [#3656](https://github.com/cybersicilian/exilecraft/issues/3656):** Sting now includes native sea creatures in water, excluding its own kind; a boundary GameTest was added. Sargasso spawn modifier and regenerated roster checked statically. Compile and run the GameTest, observe natural spawning, and inspect the model, animation, egg and behavior in a client; game-slot process inspection was denied in the sandbox. The drift uses random water targets rather than wind, the sting is a rectangular volume, and the longest model thread is shorter than the five-block sting; review appearance under #3628. No special drop specified.

**Moray [#3659](https://github.com/cybersicilian/exilecraft/issues/3659):** Ambush targets swimmers near its saved home and returns there after a bite; GameTest added but unrun. Generated reef spawn entry matches roster. Compile, run MorayGameTest, observe natural reef spawning, and inspect model, animation, egg and behavior in a client; game-slot process inspection is denied in the sandbox. Home is an anchor, not a physical reef hole; no special drop was selected.

**Cuttlefish [#3660](https://github.com/cybersicilian/exilecraft/issues/3660):** Camouflage samples the first non-water, non-air block down to the world floor instead of only five blocks; a GameTest covers deep sampling and changing substrate. Generated roster and skins pass checks, and both intended biome modifiers list it. Compilation, GameTest, natural spawning and client inspection remain open: sandbox denied the build queue and game-slot process inspection. Map colour is a single uniform tint, not a texture or pattern; no special drop was specified.

- [#3667](https://github.com/cybersicilian/exilecraft/issues/3667): Vampire Squid escape has a brief visible cloak pose and reload visibility fix; compile, GameTest, natural Fathom spawn and client appearance/behavior inspection remain unverified. Escape uses a random nearby water target.

## Field trials and current work recorded December 20–26, 2026

**2026-12-26 · Local main 0f8eca0ae.** [Plan](http://exo/office/o-6d8b58abd03c) · [Trials](http://exo/office/o-3c1053ab7bd4) · [Teams](http://exo/office/o-f47d9e8ff5bb). Caretaker spares, grazing rest, freight receipts and Reach returns. Check the standing body before entry. Hints follow the level. A Take expires with its page. 24 Java files parsed, 4 JSON checked, 93 other entries preserved. No Gradle or game.

**Sea farming art [#3506](https://github.com/cybersicilian/exilecraft/issues/3506) (12/21):** The pen float models now add a rope cradle using Exile Core’s fish-pot rope texture, with both fed states generated from `gen_sea_farming.py`; JSON and bounds checked. The eleven requested textures remain stand-ins and the float has not been inspected in game. Redraw the full set and review at 16 px and in a client before closing.

**Dynamic Trees third pass [#3497](https://github.com/cybersicilian/exilecraft/issues/3497) (12/20):** Welkin static-tree generator and eight orphan features were removed in 441b4cbca. Frontier's three sour blockstates exist in source, but this worktree has no refreshed pack run; `dt_species.py --check` reports 172 stale files and missing pack-run resources. Core build was retried on 12/21 and remains blocked by sandbox denial creating the rolling build queue under `~/.cache/exile-build-slots`; game-slot status still cannot inspect processes. Compile, full-pack GameTest, Lens tours, sapling and soil checks, visual decisions and playtest tuning remain open; retain GlassedTreeFeature until its replacement is accepted.

**Ocean wave 2 [#3505](https://github.com/cybersicilian/exilecraft/issues/3505):** Directory is readable. A standalone check of the actual `Tides` formulas passed all eight moon phases and periodicity with Minecraft types stubbed; this is not a game test. Compilation was denied access to the rolling build queue under `~/.cache/exile-build-slots`, and the game-slot guard could not inspect processes. No client or GameTest ran. Add the requested sea farming and barge GameTests, compile Core, Commons and Wilderness, run them and inspect flooding and appearance in game. Harvest XP remains absent.

**December 21, 2026 · [#3574](https://github.com/cybersicilian/exilecraft/issues/3574).** Gloom Skink and Stonewasp habitats now include Quark glimmering weald and seven Terralith cave biomes; the Knocker family also includes Deep Dark. The existing habitat audit reports 54 modifier mobs and zero registered-biome faults, but does not prove biome occurrence at a particular Y or natural spawning. Still needed: observe a Knocker in a cave and Frontier mobs among vanilla mobs at night on Terralith ground. Game-slot status was refused because process inspection is unavailable in this sandbox; no game was launched.

## December 27 · Before the second sale and the freight recount

**2026-12-27 · [Field trials](http://exo/office/o-6d8b58abd03c) · [Teams](http://exo/office/o-bcfde8a95f6f).** Local main a53b5f4805 extends 0f8eca0ae. Inspect a distant collector, coupled train wear, wool and loadout cues. Recheck footing before travel, stale replies and tracks before spending, public stock before sale and a carried heirloom before one shared deed. Parsed 41 Java files, checked 260,365 model cases. Map 2ed4aacd03 matches 27,091 rows and 531 systems. No compile or gameplay run. For [#3705](https://github.com/cybersicilian/exilecraft/issues/3705), 21ff2f1a6b counts old public stock before the first real transfer. Partial openings retain surveyed chunks until a complete count. Seven Java files parsed and 92,717 model cases passed. See [shelf counts](../economy.md).

## Earlier checks retained on 2026-12-27

**Progression reconciliation [#3697](https://github.com/cybersicilian/exilecraft/issues/3697):** Regenerated 17 stale bestiary mob spans and folded three recipe removal overrides into their existing namespace rules. Both progression checks and the shared recipe-rule cases pass; no build or game boot was run for these data-only changes.

**Towns of fifty [#3584](https://github.com/cybersicilian/exilecraft/issues/3584):** Kept ordinary hubs small at founding; cavern floor-room settlers are additional to the ten-person blueprint cap. Existing crowd timing covers NPC entity CPU, and its single task snapshot does not establish sustained productive work. Generated Wayworks town over 24, sustained busy workload under 8 ms, and full-pack play/profile remain open. Game-slot status could not inspect processes in this sandbox. See `docs/performance.md`.

**Leafy Sea Dragon [#3651](https://github.com/cybersicilian/exilecraft/issues/3651):** Finds nearby wet, unobstructed shelter on any side of kelp and holds beside stalks or tops; GameTest added but unrun. Kelp forest spawn entry, jar catchability and generated art checked statically. Compile and run LeafySeaDragonGameTest, observe natural spawning and inspect model, animation, egg and behavior in a client; game-slot process inspection was denied in this sandbox. Shelter search is local and periodic; no special death drop was specified.

**Humpback whale [#3654](https://github.com/cybersicilian/exilecraft/issues/3654):** Breaches require an unobstructed water column to air within four blocks; GameTest covers clearance, seasonal choices and krill feeding but is unrun. Generated modifiers list all three intended waters. Compile and run HumpbackWhaleGameTest, observe natural seasonal spawning, and inspect the model, animation, egg and behavior in a client; the sandbox denied game-slot process inspection. Migration remains a seasonal spawn rule, not a journey; no special drop was specified.
