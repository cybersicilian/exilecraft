# Current state, 15 December 2026 (moved from HANDOFF.md on 17 December)

Still true when moved; the open work is on the linked issues.

**2026-12-15 implants #3389:** The implant frame opens one more socket in every CelesTech zone, up to CelesTech's three (`ImplantConfig.sockets`, `celestech.ImplantFrameSocketsMixin` + `ImplantSurgeryPatientMixin`, and two chair-screen client mixins); the frame flag syncs to its owner's client (`ImplantData.Sync`). The mirror reads CelesTech implants (`CelestechImplants.installedIn`). `ImplantGameTest` checks the frame's socket. Written unbuilt: not compiled, GameTest not run, not tried with CelesTech in a client; #3389 stays open for that check. Decision in DESIGN-CALLS.

**Exile: SCP GameTests 12/15**: `:exile-scp:runGameTestServer` compiles and passes all 19 tests (2026-12-15 08:18), the power leech's drain (#1057) and the pest swarm (#1056, #3532: the test hurt the pest on its spawn tick, which HurtByTargetGoal ignores) among them. The leech's in-pack check is #3533.

**Town growth in Annal 12/15** — #3353 steps 2-4: on servers with the save-local adapter (`-Dexile.annal`), `annal-exile` runs a `building` round of `annal-std-building` per dimension once a minute. Command's `AnnalGrowth` sends towns in sight (stores, works) and away (candidates). It applies the steps laid per work as `Work.due`, which `AwayGrowth.catchUp` sets on load, server-off time included. Rust: `cargo test --offline -p annal-exile -p annal-std-building` passes. The Command Java is uncompiled and not booted. Step 5 (retire the Java away books) waits for the cutover, #3168. See docs/town-growth.md § "In the simulation layer".

**Far terrain 12/15**: [#3451](https://github.com/cybersicilian/exilecraft/issues/3451). The seed source for Distant Horizons (`world/wayworks/far/`) now draws the drainage plan's streams, lakes and cut valleys (`FarWater`, the carve's rules). It is switched by `config/exile_wilderness-far-terrain.toml` `source = CHUNKS | WAYWORKS`. The default stays CHUNKS: no structures are drawn far off yet ([#3535](https://github.com/cybersicilian/exilecraft/issues/3535)). `/exile_wilderness far check [radius]` measures the fit against loaded chunks. On 12/15 the six `far/` files and `ExileWilderness.java` passed a plain `javac` against the 12/14 Gradle classes (no Gradle build). `FarWater.cut` was also read against `Carve.column`'s rules. Not Gradle-built or booted yet: that needs Ian's build and a client with DH. See docs/wayworks.md § "Far terrain for Distant Horizons".

**Vehicle parts 12/15** — [#958](https://github.com/cybersicilian/exilecraft/issues/958): Exile Compat `trains/` adds tracks in 55 pack woods and B&W parts in 9 metals (`tools/gen_train_parts.py`). Family check: 0 gaps. Uncompiled; build and `TrainPartsGameTest` owed.

2026-12-15: landforms skip structures (#3446, `StructureCover`; javac only).

**Wayworks live survey 12/15** ([#3445](https://github.com/cybersicilian/exilecraft/issues/3445)): seeds 27 and 314 surveyed on a dedicated server (docs/wayworks.md § Live acceptance; tools `tools/worldgen/live_survey.py`, `world_blocks.py`, `world_features.py`). Left: #3552, #3543, #3553 (stop livelock); keep the preset unpromoted.

**Perk and feat verbs 12/15** (#3461): 1261 of 1617 perks live (356 deferred), 284 written feats deferred. All of it compiles, and `EXILE_GAMETEST_BATCHES=perk_verbs ./gradlew :exile-core:runGameTestServer` passes 14 tests (one verb per #3461 class plus Rough Living perks and creature feats; #3546 closed). Gotchas: a pool feat stays in `feats/written.json` and only drops `"deferred"` (plus a `verbs` row in `characters/feats.json`); the `empty` GameTest template is 1×1×1 with a barrier roof one block up, so open it with `Arena.open` before building above y=1.
