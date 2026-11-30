# Mod-specific gotchas

Moved from HANDOFF.md's Known issues on 2026-11-29 to keep the hand-off under its size limit. The general gotchas stay in HANDOFF.md.

- Exile Core `storage/StockpileService` sorts with lambdas, not `BlockPos::getY` references: since `BlockPos.getY(long)` came in with another session's work the references are ambiguous and Core would not compile. A Lens run that starts while another session rebuilds a jar it loads crashes with a `ClassNotFoundException` (seen with `Purse`); run it again. Lens shots came out as the pause menu until `pauseOnLostFocus:false` was set in `mods/exile-lens/run/options.txt` (the run folder is local); set it on a fresh checkout.
- Campfires carry a `burn` property (`CampfireStage`), and Exile Core overrides `minecraft:blockstates/campfire.json`; a resource pack that replaces the campfire blockstate hides the stages. Soul campfires get the property too but keep vanilla's models (their light still dims by stage, capped at 10).
- Distant Horizons: the pack ships `config/DistantHorizons.toml` with `chunkGeneratorMode = PRE_EXISTING_ONLY`, 4 threads and a 0.5 run-time ratio. DH's defaults generate full Tectonic/Terralith terrain on the integrated server and singleplayer falls behind every ~20 s. DH also warns about G1; ZGC (`-XX:+UseZGC -XX:+ZGenerational`) is the recommended JVM flag, set in the launcher, since packwiz can't carry JVM args.
- Third-draft perk ids replaced most second-draft ones. `AlchemyPlayers` still asks for `alchemy.wide_nodes`, `alchemy.deep_pot` and `alchemy.clean_seal`, which no longer exist (always false); `alchemy.steady_paddle`, `alchemy.compound_lore` and `alchemy.fourth_finish` still match. The roster's `fury` flask is still +10% damage, not the tab's "attacks can't be interrupted" (#86).
- Apotheosis resolves loot categories before NeoForge attaches item data maps, so its `loot_category_overrides` data map cannot categorise Tinkers tools in time for affix loot entries to validate; Exile Tinkers' `LootCategoryMixin` reads the bridge table instead. The bridge's reload listener is registered at highest priority so it loads before Placebo's registries. The dev server also logs Apotheosis' own `apotheosis:book` recipe error (Patchouli absent); not ours.
- Pack GameTests: `GameTestHelper.makeMockServerPlayerInLevel()` works since #243 (2026-11-29): a mock player's connection negotiated no channels and NeoForge throws on any modded payload, so Core and Commons send every play payload through `exile_core/net/ToClient.send`, which skips such players. New code must do the same (a bare `PacketDistributor.sendToPlayer` in a login or tick handler breaks every GameTest that makes a mock player). A GameTest whose holder is not `exile_core` also needs its own `structure/empty.nbt`, because the holder prefixes the template with its own namespace. Java 21 is at `/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home`, and `./gradlew --offline :exile-frontier:runGameTestServer` works from the pack root.

- Iron's previously reported the default evocation school in GameTests before a player synced spell config. Core now builds that config at server start (#663); select a focus from the spell's reported school, and the school regression checks Firebolt and Ray of Frost.

## More GameTest gotchas, from #9 (moved from HANDOFF.md 2026-11-29)
- The GameTest world (`mods/exile-frontier/run/world`) persists between runs, so a one-shot test such as the Keeper kill fails on a rerun until that folder is deleted.
- The GameTest world is flat, with no TerraBlender biomes. Test biomes with `runServer`.
- The `empty` template leaves a barrier at relative (1, 2, 1).
- NeoForge FakePlayers never tick, so they keep vanilla's 60-tick spawn invulnerability, and they cannot teleport, because they have no connection. Use `TestPlayers`, which handles both.
- The GameTest keeps only its own chunks entity-ticking, so a mob that moves away freezes. Force-load the arena's chunks.
- On a dev server, `/test` results go only to players' chat; failures also reach the log through `LogTestReporter`, so to read results over RCON, grep the log for `failed at`.

## Build, environment and progression gotchas

Moved from HANDOFF.md's Known issues on 2026-11-29 evening (compaction).

- First Aid New cancels vanilla `actuallyHurt` for players, so `LivingDamageEvent.Post` never fires when a player is the victim. Hits a player takes must be read in `LivingIncomingDamageEvent` (Sentinel XP does, at LOWEST priority, #548).
- Tinkers `viseUnseatsTheLastNtglAttachment` fails with guns on and logs no reason: [#971](https://github.com/cybersicilian/friendsgiving-mc-27/issues/971).
- XP is floored after the meal multiplier (a fresh player has 0.5), so a base XP of 1 gives nothing; give every act_xp or skill_xp row a base of 2 or more.
- Named geography's core is in Exile Wilderness (`geo/`), not `libs/exile-rules`: Wilderness doesn't depend on Core (Lens's runtime lacks it). Commons gets the namer over IMC.
- Stockpiles: only axis-aligned rectangles form. A pile added by using a block on a block flickers on the client until the server corrects it. The rope a player is holding is lost on restart (#228).
- Progression: specific ledger rows must come after globs, because later rows win in both `build.py` and `check_holes.py`. Reindex jars on the Mac VM with `tools/progression/index_jars.py` in the foreground; device_bash background jobs die when the call ends. Data pack stand-ins: `c:dusts/resonium` uses amethyst, `c:gems/starglass` glass, `c:gems/shardglass` tinted glass, and tin comes from milling sand, all until #122.
- Included builds share the root Gradle and root `gradle.properties`; each mod's own `gradle.properties` sets its versions and mod metadata.
- The cloud container and the device VM cannot reach Modrinth or CurseForge. Resolve Modrinth versions through the Mac's built-in browser (API fetch) or on the Mac; CurseForge only through packwiz on the Mac.
- Server-only worldgen mods are `side = "both"` in the manifest: the group hosts from a client over e4mc, whose integrated server needs them.
- e4mc rewrites the login cipher (`ServerLoginPacketListenerImpl.getCipher`) with a required mixin. A networking mod that redirects the same call (Krypton Reno did, cut 2026-11-30) breaks every singleplayer join with "failed to connect" and leaves the world "locked by another running instance". Check new networking mods against e4mc in a singleplayer world.
- Third-party ARR mods (CelesTech, Ars Nouveau, Chipped, Sophisticated Backpacks, Macaw's) may be forked for this private pack only, never published.
- Run dev clients in a graphical session: headless, the client crashes with SDL "No available video device".
- The root gradle.properties turns the configuration cache on; build scripts must not read project properties inside task actions (copyToDist did; fixed 2026-11-28).
- Add later decisions to the journal page "Friendsgiving 2027 design log" (the journal is sometimes unreachable from cloud sessions; then append to `docs/journal/`).

- Mixin targets on methods NeoForge overloads (`HumanoidArmorLayer.renderArmorPiece`, renderers' `render`) must name the full descriptor: a bare name picks the first match, which may be a forwarding stub, and a required injection that finds nothing crashes every client at startup (#519, 2026-11-29).
- Uncommitted edits in the shared `main` checkout can be lost when another session fast-forwards it. On 2026-11-29 at 12:49 and 12:51, the reflog shows `merge ej/...: Fast-forward` followed by `reset: moving to HEAD`. Afterwards, Commons' `lang/en_us.json` and `docs/decisions.md` matched HEAD again, losing the diamond chip rename and the counterfeiting and Coin Cannon strings; both were restored by hand. If your work disappears, check `git reflog` and `git stash list`.
- Progression: `build.py --index DIR` expands every family's globs against DIR and rewrites every family's generated file. Given an index of only a few jars, it empties the other families' `exile/progression/*.json`, the hidden tag, `cuts.md` and `coverage.md`. Without the full content index, merge just your family's rows (as the fauna pass did, `docs/progression/families/fauna.md`).
- A mod that compiles `libs/exile-rules` in and also loads exile_core at runtime fails runServer with "Modules exile_frontier and exile_core export package com.cybersicilian.exile.rules" (dev runs load build/classes, so jar excludes don't help). Take the rules through `compileOnly` plus `localRuntime` exile_core, as Frontier does; Commons needs the same once Core is on its runtime.
