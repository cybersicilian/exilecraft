# Current state detail

**Act 10 Reaches (12/19):** The ladder matches the lean Reach spec; lingering cut mid-boss and citadel references were removed from boss plans. The stabilizer GameTest now fails on missing prerequisites, but is uncompiled and unrun. Remaining work: sprite provenance and visual review [#3639](https://github.com/cybersicilian/exilecraft/issues/3639), focus recipe and material validation [#3640](https://github.com/cybersicilian/exilecraft/issues/3640), and the round-trip GameTest [#3641](https://github.com/cybersicilian/exilecraft/issues/3641).

**Sand-swimmer #2183 (12/20):** Existing implementation has the spawn, lures and bestiary, with the Mare Lurker as a stand-in. A surfaced swimmer now resumes its surface phase on reload; a GameTest covers surfaced and buried reloads. 997cb666e built. The reload test passed on both dedicated seeds. #2183 remains open for cue/spawn runtime verification, its own shared model and the unbuilt boss reuse.


**Long Noon #3300 (12/20):** Existing biome spawns, Belfry, dust recipes, outfit and generic repair verb are present; Act 10 pacing reports 234 rows. Overlapping players no longer multiply sunlight scan output. The quarter-rate helper has no production callers, the scan injects FE rather than routing the existing laser mirrors and sinks, and the Mirror Raider has no base-targeting behavior. Complete and verify those under [#3300](https://github.com/cybersicilian/exilecraft/issues/3300); Java is uncompiled and runtime checks are unrun.


**Stillwork #3302 (12/20):** The biome spawns, Tensium ore and drone loot, Great Dial and Horologist repair definition exist; Act 10 has 234 pacing rows. The rule only scans nearby vanilla furnaces and is incomplete for off-rule machines; the shaft-wound spring is absent, and the gear raider has no shaft-targeting behavior. Deduplicated overlapping player furnace scans. Java is uncompiled and gameplay unverified; continue [#3302](https://github.com/cybersicilian/exilecraft/issues/3302).
