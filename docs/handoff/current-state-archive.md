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

