# Boot test

**Date:** 2026-11-28, on Ian's Mac (Apple M5 Max, Homebrew OpenJDK 21.0.11), NeoForge 21.1.267 dedicated server,
installed by `tools/boot-test.sh` (packwiz-installer v0.5.14).

**Mod count:** 179 `.pw.toml` files when run 7 was tested (Ars Nouveau was removed later, in 630b491). The server got
171 jars (8 mods are client-only) and the client mods folder got 179.

**Result:** with the `exile_compat` mod (`mods/exile-compat`, #107) **every mod boots together, Immersive Portals,
Sable, Create Aeronautics and Cosmonautics included** (run 12): Done in 6.1 s of server start (about 2 min 20 s from
launch), then the world ticked for more than 9 minutes with no mixin errors and no crash. Earlier, run 7 reached Done
with everything except Immersive Portals, and run 9 showed Immersive Portals boots with Create once Sable is out.

## Runs

| Run | What changed | Outcome |
|---|---|---|
| 1 | first install | packwiz-installer refused Create: Advanced Electricity (author excludes it from the CurseForge API) |
| 2 | jar placed by hand | Modrinth CDN timeouts on 8 mods |
| 3 | retry | mod loading failed: Iron's Lib missing, Petrolpark too old, TFMG too old for Power Grid and Bits 'n' Bobs |
| 4 | fixes 3-5 below | mixin crash: Immersive Portals vs Sable |
| 5 | Immersive Portals set aside | all mods loaded; port 25565 already taken by another server on the Mac |
| 6 | boot on port 25599 | crash creating the world: Distant Horizons -> Chunky on the server |
| 7 | Distant Horizons client-only | **Done** |
| 8 | Immersive Portals in; Sable and Aeronautics set aside | mod loading failed: Cosmonautics bundles `dimensional_sable` and `rocketnautics`, which need them |
| 9 | as 8, Cosmonautics also set aside | **Done**: Immersive Portals boots alongside Create |
| 10 | everything in, plus `exile_compat` (collision patch) | **Done** with no collision errors, then a crash on the first tick: Sable's `TrackedEntityMixin` cannot inject into `updatePlayer`, which Immersive Portals overwrites (conflict 1b) |
| 11 | `exile_compat` also patches entity tracking; `BOOT_HOLD=90` | **Done**, world ticked about 70 s, then the JVM died: SIGSEGV in spark's async-profiler (`ThreadFilter::accept`, conflict 7) |
| 12 | as 11, spark on its Java profiler engine (`config/spark/config.json`), `BOOT_HOLD=180` | **Done**, ticked 9+ minutes cleanly. The hold's `stop` never reached the console (#149), so I stopped the server with SIGTERM; it saved and exited |
| 13 | `exile_compat` also patches Sable's stand-up check (conflict 1c); booted straight from `pack-run/server` (no reinstall), held 75 s | **Done**, ticked 75 s; `Cancelled mixin ...TrackedEntityMixin` as before, error count as run 12. `echo stop > console.fifo` from a fresh writer stopped it cleanly. The patch is client-side, so this only shows the refactored canceller still works; the client boot is still to run (#179) |
| 14 (2026-11-29) | `main` plus Bok's Banging Butterflies 7.10.12 (#314); install cloned from the earlier pack-run, synced by packwiz, port 25611 | Butterfly Mod loaded with no errors of its own; then `Failed to load datapacks` at Create's sequenced-assembly parser (IndexOutOfBounds, the #308 failure already on `main`), so no world. Data packs are not in this boot, so the jar tag and loot override were not exercised |
| 15 (2026-11-29) | #308 fix: `boot-test.sh` mirrors `datapacks/*` into the world (`level-name`) before each boot; Create Aeronautics' optional tag entries in `exile-progression` made `required: false`; port 25601 | **Done** (8.2 s). The #308 crash came from a stale hand-copied `exile-progression` in the cloned install's `progression-test` world (no `mod_loaded` conditions), not from `main`. jdb on the IndexOutOfBounds showed the transitional item `simulated:incomplete_engine_assembly` decoding to air. Our three data packs now load in every boot. Errors left are the known third-party ones (#108): 665 loot tables, 15 recipes, Every Compat Dynamic Trees tags. The voice chat UDP port clashed with the other sessions' boots that were running at the same time |
| 16 (2026-11-29; 15 is PR #378's) | `main` plus Ars Nouveau 5.13.5, Botania 1.21.1-457-SNAPSHOT, Neo Vitae 1.1.54 and Modonomicon (#382); data packs mirrored into the world by hand (#378's fix), before the magic audits; port 25611 | **Done (8.1 s)**. All four loaded. New errors: Almost Unified can't unify 9 Botania pure-daisy and marimorphosis recipes (it can't parse `#botania:marimorphosis_convertable`); the recipes still load. Everything else matches the known baseline (665 loot tables, Every Compat tags) |
| 17 (2026-11-29) | as 16, plus the ars, botania and vitae families' data packs and configs; `BOOT_HOLD=30` | **Done (3.3 s)**. NeoForge "corrected" the Ars and Botania configs: it filled in missing keys and kept every value we set, including the 21 disabled glyphs. Loot errors are 672: the 7 new ones are Neo Vitae and Ars tables that name `exile_commons` coins, the same class as Iron's tables in the baseline, and they clear when Commons ships (#24). Botania's Loonium village tables warn about vanilla village chests (warnings only). Not checked: a client |
| 18 (2026-11-29) | `main` plus the hostile-and-wild mods: Variants&Ventures 1.0.30, Creeper Overhaul 4.0.6, Enderman Overhaul 2.0.3, Friends&Foes 5.0.5, Ender Zoology 21.1.4, Alex's Mobs Continued 2.3.0, with Resourceful Config 3.0.11 and CodxLib 1.6.1; full reinstall, `BOOT_HOLD=60` | **Done (14.5 s)**. All six loaded with no errors of their own (only the usual refmap warnings for Variants&Ventures and Friends&Foes). Simple Voice Chat's UDP socket failed at shutdown, so the script reported an error exit after the stop. Other errors are from the rest of `main` (753 loot-table lines against run 17's 672; none name the new mods). `tools/bestiary/gen_systema.py --coverage pack-run/server/mods`: 267 mobs with spawn eggs, every one named. Not checked: a client, mob spawns in a world |
| 19 (2026-11-29) | `main` with Create Aeronautics 1.3.3, Sable 2.0.6 and Cosmonautics 26.08.307 back, exile_compat's `SABLE_IDLE_PHYSICS` patch (#203), `sable-server.toml` at one substep; `BOOT_HOLD=60`, voice chat on the new spare port | **Done (52.6 s)**, then stopped by itself 60 s later (#149 fixed: the console is held open on fd 3). The patch applied with no mixin errors. Why earlier holds died seconds after Done with no crash report (and run 18's "Voice Chat failed at shutdown"): Simple Voice Chat could not bind UDP 24454 while another server held it, and the JVM exited; `BOOT_VOICE_PORT` (default 24599) now avoids that. Idle check, server with no players: 20 Server-thread samples 30 s after full load, 17 parked waiting for the tick and 0 in Sable or Rapier (the idle step was 7 of 10 client samples before). "Done" prints before mods finish creating their dimensions; ModernFix's "took N seconds to load" line is the real end (Sable spends about 3 s a dimension on block physics properties). Load took 473 s with other sessions' servers running. Not checked: a client |
| 19 (2026-11-29) | run 18's install plus Naturalist 2.0.7, booted from an APFS clone of `pack-run/server` (another session was booting the original) with a fresh world, today's `datapacks/` copied in, including the fauna family's (recipe and loot overrides, `remove_spawns` dedupe, five Tinkers modifier recipes, `exile_core:hides`, the regenerated jar and cage tags); port 25633, held 45 s | **Done (100.1 s, a new world)**. No error names the seven mob mods or any fauna file. Loot-table error lines are 672, the same as runs 17 and 18. The exit code is 1 because Simple Voice Chat could not bind UDP 24454 (the other server held it). Exile Core is not in this boot, so the fauna foods, Alchemy roster and bestiary pages were not loaded. Not checked: a client; whether the dedupe really removes the duplicate spawns in a world |
| i14 (side branch) | `claude/inspiration-mods` (2026-11-29): Carry On, Diagonal Fences/Walls/Windows, Just Mob Heads, Immersive Lanterns, Dynamic FPS, Controlling and their libraries | mod loading failed: Accessories needs owo-lib, which Modrinth does not list |
| i15 (side branch) | as 14, plus owo-lib | every mod constructs; then `Failed to load datapacks`: Create `SequencedRecipe.initFromSequencedAssembly` IndexOutOfBounds (#308) |
| i16 (side branch) | control: as 15 with the new mods set aside (`BOOT_SKIP`) | same datapack failure, so #308 is already on `main` (395552eb) |
| i17 (side branch) | as 15, plus the Accessories Compatibility Layer | every mod constructs, no Accessories or Curios errors (833 errors vs 832 in the control); stops at #308 |
| i18 (side branch) | `claude/look-and-perf-pass` (2026-11-29, port 25606): the look pass and performance suite (#323, #324); on the server that is FastSuite and Noisium, plus CreativeCore before it was made client-only | every mod constructs (238 mod files); FastSuite, Noisium and CreativeCore load with no mixin or other errors; 833 errors, as in run 17; stops at #308 |
| i19 (side branch) | control: as 18 with CreativeCore client-only and FastSuite and Noisium set aside (`BOOT_SKIP`) | 833 errors, the same #308 stop, so the new mods add none. The server's mods folder holds none of the 14 client-only mods. The client mods folder got all 17 new jars |
| i18r (side branch, roofing) | `claude/roofing-stone-pass-9ee407` (#320): as 17, plus Macaw's Roofs and Stoneworks; `BOOT_PORT=25604` | every mod constructs; Every Compat loads its Macaw's Roofs module (252 roofs for modded woods); stops at #308 with 833 errors |
| i19r (side branch, roofing) | control: as 18 with both mods set aside (`BOOT_SKIP="mcw-roofs Stoneworks"`) | the same #308 stop and the same 833 errors; the only differing lines are Almost Unified's in another order, so the two mods add no errors |
| i18c (side branch, Carry On) | `claude/carry-on-construction-937020` (#298) control: as 17 on port 25602, `BOOT_SKIP=exile_core` | every mod constructs; 833 errors; stops at #308 |
| i19c (side branch, Carry On) | as 18 with Exile Core (Carry On gated by Construction) | every mod constructs, `CarryOnCompat` loads; 833 errors and the same 75 tag errors as the control (no `exile:carry` tag errors); stops at #308 |
| i15m (side branch, Mystical Agriculture) | branch `claude/mystical-agriculture-act7-5ca18d` (#332): Mystical Agriculture 8.0.29 + Cucumber 8.0.16. Install cloned from the main checkout's pack-run, port 25607. Control: `BOOT_SKIP="MysticalAgriculture Cucumber"` | Control **Done** (42.7 s), 734 ERROR lines. With MA and Cucumber: **Done** (8.2 s), the same 734 lines (normalised; only the order of two Almost Unified messages differs). With MA's config (`mysticalagriculture-common.toml`): **Done** (11.1 s), 739: the same set plus five `RuntimeDistCleaner` lines for `BlockColors`, logged while Apotheosis registers data (caught, harmless; the control has the same kind for other client classes). MA logs no errors of its own; NeoForge fills the config's missing keys and keeps the pack values. The data pack and Exile Core are not in this test (they are not in the manifest) |
| i15a (side branch, Aquamirae) | `main` plus Aquamirae 7.2.13, Fragmentum 5.4.0 and Deeper and Darker 1.4.1 (#327, #328); install cloned from the main checkout's pack-run, port 25608 | All three mods loaded with no errors of their own; then `Failed to load datapacks` at the #308 sequenced-assembly failure, 832 ERROR lines |
| i16a (side branch, Aquamirae) | control for i15a: `BOOT_SKIP="aquamirae fragmentum deeperdarker"`, port 25608 | Same stop at #308, 832 ERROR lines, so the three mods add none. Data packs and our own mods are not in this boot, so the depths loot overrides, `cut_from_drops` and the bestiary pages were not exercised |
| i15f (side branch, fauna wave 1) | fauna wave (Naturalist 2.0.7, Critters and Companions 2.7.0, Hybrid Birds 1.3.4, HAPI, YACL) on run 13's server with the nine CurseForge jars `main`'s manifest no longer installs put back; fresh world; the fauna data pack as a Moonlight global pack; 69 species summoned at spawn and ticked 120 s | **Done** (6.2 s). All 69 summoned, 64 alive after 2 min (catfish and piranha on land, deer and snail eaten by their neighbours), no entity or tick errors. The four Naturalist blacklist tags resolve. Without those nine jars, `main`'s manifest fails at data pack load (#308) |
| i15t (side branch, Tide) | branch `claude/tide-fishing-engine-693848` (#322): the Tide fork jar (`mods/tide`, 2.1.1 + catch gates) and this branch's `exile_core.jar` added to `pack-run/server/mods`; install cloned from the main checkout's pack-run, synced by packwiz; fresh world, port 25605 | **Done** (72.6 s). Tide initialized and loaded 106 fish, 10 loot, 9 crate, 10 bait and 5 rod-accessory entries; `Exile Core: Fishing gates sent to Tide`. 734 ERROR lines, none from Tide or Exile Core. One expected WARN: Tide's optional Stardew Fishing mixin target is absent. The #308 failure did not appear on this install (cause not investigated) |
| i16t (side branch, Tide) | control for i15t: same install and jars, `BOOT_SKIP=tide`, fresh world | **Done** (46.7 s). The same 734 ERROR lines as run 15 (one AlmostUnified message names its two tags in the other order), so Tide adds no errors |
| 632-1 (2026-11-29, the consolidated boot) | `main` at b5db16fa, full reinstall into a scratch pack-run, our ten mods built from that commit (no Tide fork build), fresh world | mod loading failed: More Mob Variants: Renewed V1.0.0 (its only release) loads `RenderLayerParent` on the dedicated server ([#631](https://github.com/cybersicilian/exilecraft/issues/631)). Every later run sets it aside with `BOOT_SKIP=moremobvariants` |
| 632-2 | as 1, More Mob Variants set aside | `Failed to load datapacks`: Terramity's three fairy spawn modifiers were malformed. Fixed in be5de105 |
| 632-3 | as 2 with the Terramity fix | **Done** (75.8 s), then the watchdog killed the server on its first tick (60 s): Exile Frontier built the Sunken Foundry on the server thread (40.5 s), then CC: Tweaked's `onServerStarted` rebuilt every creative tab (Every Compat is slow there). [#833](https://github.com/cybersicilian/exilecraft/issues/833) |
| 632-4 | as 3, `max-tick-time=-1` in the run's server.properties only, `BOOT_HOLD=90` | **Done** (13.7 s, the world from run 3), Foundry built in 16.0 s, held 90 s, clean stop, no crash. Errors read from this log: 14 Goety recipes and 33 Goety loot tables fail in our data pack (generated from Goety's dead 1.20 tree; the indexer bug is [#834](https://github.com/cybersicilian/exilecraft/issues/834)); `minecraft:mineable/axe` and every tool tag built on it fail, because our Chipped door and trapdoor groups named Macaw's blocks that don't register (`mcwdoors:crimson_nether_door` and 39 more); 12 Almost Unified parse errors (Botania, Tinkers); Tide's 6 loot tables and 2 baits fail because the Tide fork wasn't built for this boot; the rest are other mods' data errors ([#835](https://github.com/cybersicilian/exilecraft/issues/835)). "Built the Nether landing at" (#424) never logged in the 90 s hold |
| 632-5 | as 4, from branch `goety-121-index` (6f4f5fc5): Goety regenerated from its 1.21 data, Chipped groups with optional foreign ids, Almost Unified ignoring Botania's and three Tinkers recipes; `BOOT_HOLD=30` | **Done** (14.2 s), held, clean stop. Goety: 0 loot-table errors (was 33) and 0 recipe errors of ours (was 14; Goety's Delight's own `minecraft:eggs` ritual is upstream). `minecraft:mineable/axe` loads. Almost Unified: 0 unify errors (was 12). Two `chipped:exile/*` window groups still failed; the rewrite had missed that subfolder, and its 255 files are fixed in the same branch. New in this run: 25 Fruits Delight and Seed Delight recipes, because those mods reached `main` after this run's install (not a regression; the next full install covers them) |
| 632-6 (2026-11-30, issue sweep) | `main` at 220976b7 with every 30 Nov sweep landing (mods rebuilt with `buildMods`), 385 server jars, fresh world, `BOOT_HOLD=60` | **Done (62.7 s)**, held 60 s and stopped cleanly; no error from any Exile mod. Recipe rules: 188 files, 13,811 recipes removed by id and 1,376 by type or output (#607 asked for 274 or more). Left: third-party data noise only (Sable's physics tag names a missing `create_connected:copycat_catwalk`, 18 lines; Immersive Weathering's `dtterralith` loot tables don't parse; Curios' `curio` slot type unknown; six Mystical Agradditions materials name an unregistered stat type), recorded on #835 |

## Fixes made

1. **CurseForge slugs.** `neo-tinkers`, `neo-mantle` and `create-advanced-electricity` did not resolve. The real
   projects are `neotinkers` (1809650) and `neomantle` (1809664), both by vancevoj, and
   `create-advanced-electricity-addon` (1743391). `tools/add-curseforge.sh` now uses the confirmed slugs. See the
   CurseForge table in `ROSTER.md` for versions. Every CurseForge mod on the list has a NeoForge 1.21.1 file.
2. **packwiz duplicates.** `jade.pw.toml` had an escaped emoji in its name (`Jade 🔍`), which packwiz cannot
   parse. While it could not read the folder, `curseforge add` re-added AE2, Create, GeckoLib, Architectury and GuideME
   from CurseForge over the Modrinth files. I reverted those and renamed the entry to `Jade`.
3. **Iron's Spells 'n Spellbooks** needs Iron's Lib `[1.21.1-2,1.21.1-3)`: added `irons-lib` 1.21.1-2.4.0.
4. **Petrol's Parts** needs Petrolpark's Library `>= 1.5.13`: updated `petrolpark` 1.5.12 -> 1.5.14 (beta; no release
   build is new enough yet).
5. **TFMG.** Power Grid 0.6.2 supports only TFMG `[1.3.0,1.4.0)`, and Bits 'n' Bobs refuses TFMG `<= 1.2.2`. The
   original TFMG stops at 1.2.2 on both Modrinth and CurseForge, so `create-tfmg` 1.2.0 is replaced by
   **Create: TFMG Community Edition 1.3.3a** (`tfmg-community-edition`, same mod id `tfmg`, the fork Bits 'n' Bobs names).
6. **Distant Horizons** set to `side = "client"`. On the server, its Chunky accessor ran while the spawn chunks
   generated and threw `IllegalStateException: Chunky is not loaded` (run 6). The roster already listed it as
   optional and client-side.
7. **`.packwizignore`** added so `tools/`, `README.md`, `ROSTER.md` and this file are no longer installed into the
   game folder.
8. **`tools/boot-test.sh`:**
   - The summary now runs even when the server fails.
   - It boots on `BOOT_PORT` (default 25599).
   - `BOOT_SKIP="jar-prefix ..."` sets jars aside for one run.
   - It kills a crashed server that hangs on its own threads (run 6 sat for 50 minutes).

## Remaining conflicts and problems

1. **Immersive Portals vs Sable (Create Aeronautics' physics library)**, history only: Immersive Portals left the pack on
   2026-11-30 (#1228) and these patches went with it. It was fixed by `exile_compat` (#107). Two clashes,
   both patched in `mods/exile-compat` only when both mods are loaded (`CompatPatch`), through MixinSquared (nested in
   the compat jar, so the pack needs no entry for it):
   - **a. Collision.** Both `@Redirect` the `Entity.collide` call in `Entity.move`. Sable's
     (`entity_sublevel_collision.EntityMixin`, priority 1100) wins, and Immersive Portals'
     `common.collision.MixinEntity.redirectHandleCollisions` then failed its `require = 1` check, a critical mixin error
     (run 4). `PortalCollisionAdjuster` lowers that one redirect's `require` to 0, and `SableCollidePortalMixin` wraps
     the vanilla `collide` call inside Sable's redirect (`@TargetHandler` + `@WrapOperation`) with Immersive Portals'
     collision step (`PortalCollision`, a line-for-line copy of 6.0.7's). Order per move: Sable's sub-level collision,
     then portal-aware block collision. The rest of Immersive Portals' `MixinEntity` is untouched.
   - **b. Entity tracking.** Immersive Portals `@Overwrite`s `ChunkMap.TrackedEntity.updatePlayer` with an empty body
     and tracks entities in its own `ip_updateEntityTrackingStatus`. Sable's `entity_tracking.TrackedEntityMixin` (one
     redirect of `entity.position()` in `updatePlayer`) then cannot inject, and the server crashed the first time an
     entity was tracked (run 10, after Done). `CompatCanceller` cancels that one Sable mixin, and
     `SableTrackingPortalMixin` applies its rule inside Immersive Portals' tracker: an entity on a sub-level is tracked
     from the chunk it appears in (`SableCompanion.projectOutOfSubLevel`), not its plot chunk.
   - **c. Stand-up check (client).** Immersive Portals `@Overwrite`s `Player.canPlayerFitWithinBlocksAndEntitiesWhen`
     (`common.collision.MixinPlayer_Collision`, priority 1000). Sable's client-only `player_standup.PlayerMixin` wraps
     the `Level.noCollision` call in it at the same priority, and Mixin refuses an injection into a method another mixin
     merged at the same or higher priority, so the client crashed at start-up (first-look instance, 19:12). The server
     never applies that Sable mixin. `CompatCanceller` (the tracking canceller, now table-driven from `CompatPatch`)
     cancels it, and `SableStandupPortalMixin` (client, priority 1500) wraps the same `noCollision` call inside Immersive
     Portals' body with Sable's rule (no standing up into a sub-level, `CanFallAtleastHelper`).
     The crash came back on 2026-11-29 (#637) in an Exile Lens `-PlensPack` client run from `pack-run/client/mods`,
     which holds no jars of ours, so Exile Compat and this patch were absent. A full-pack client needs Exile Compat:
     `boot-client.sh` now copies our built jars (`mods/*/dist`, `CLIENT_OURS=0` leaves them out), and a Lens pack run
     needs `-PlensMods=exile-compat` (or the jar in the pack's `mods/`). Client confirmation rides #632.

   **Static sweep** (`pack/tools/mixin-clash/run.sh immersive_portals`, which reads every mixin's `@Mixin`, priority,
   injectors and `@At` targets from the jars): against Sable, Create Aeronautics (with Simulated and Offroad) and
   Cosmonautics there are 7 clashes; a, b and c above are the three that crash. The other four lose one side's hook
   silently, because a later `@Overwrite` (higher priority) replaces the method (#178):
   - `ChunkMap.getPlayers`: Immersive Portals overwrites it (priority 1100) after Sable's `plot.ChunkMapMixin` inject,
     so Sable's "who sees this plot chunk" rule is gone; block changes on ships may not reach players.
   - `PlayerList.broadcast`: both overwrite; Sable's (1000) replaces Immersive Portals' (800) cross-portal broadcast.
   - `Entity.getInBlockState`: Sable's overwrite (1100) replaces the method after Immersive Portals' HEAD inject (1000),
     so Immersive Portals' horizontal-portal block check is gone (this corrects the note below, which assumed it lands).
   - `LevelRenderer.isSectionCompiled`: Sable's Sodium overwrite (1002) drops Immersive Portals' inject.
   Against the whole client mods folder it also flags Immersive Portals vs Sodium (`LevelRenderer.setupRender` and
   `isSectionCompiled`, same-priority overwrite), vs Iris (`GameRenderer.renderLevel` wrap vs redirect, three
   redirect-vs-inject pairs) and vs ModernFix (`GameRenderer.render`). Immersive Portals supports Sodium and Iris, and
   the scan cannot see mixin plugins or Mixin's injector ordering, so these are for the client boot to settle (#179).

   Not covered by a server boot: anything in play (walking on a ship near a portal, contraptions or ships through a
   portal, entities on ships staying visible). Immersive Portals itself warns that some Create contraptions can be
   invisible. Sable also `@Overwrite`s `Entity.getInBlockState`, where Immersive Portals `@Inject`s at HEAD
   (the block an entity stands in while crossing a horizontal portal); the log shows no error, but the sweep above shows
   the inject is discarded (#178). A fuller route is IPSable
   (github.com/r2smith141/IPSable), a fork of Immersive Portals built for Sable 2.0.3, not on Modrinth.
2. **Create: Broken Bad twice.** Create: Mad Lab requires Create: Broken Bad (CurseForge 4.1.0). The pack already has
   Broken Bad ReBroken 1.1.3 from Modrinth (`create-broken-bad-fabric`). Both use mod id `createbb`, so NeoForge loads
   only 4.1.0 and ignores ReBroken. Choose one: keep 4.1.0 for Mad Lab and drop ReBroken, or drop Mad Lab.
3. **Create: Advanced Electricity cannot be fetched by packwiz-installer.** Its author excludes it from the CurseForge
   API. Anyone installing the pack (the server, the Prism instance, friends) must download
   `create_advanced_electricity-neoforge-1.21.1_1.0.10.jar` into `mods/`: from its CurseForge files page (file 9482843), or
   directly from the CDN, `https://mediafilez.forgecdn.net/files/9482/843/create_advanced_electricity-neoforge-1.21.1_1.0.10.jar`.
   The installer accepts it when the sha1 matches. To avoid this: host the jar with the pack if the licence allows,
   or drop the mod.
4. **Data errors at load (the server still boots):**
   - Broken recipes:
     - Create Chromatic Return: 17 recipes, plus its unification errors in Almost Unified.
     - Create: Garnished: 15 Quark dye-blowing recipes.
     - Create: Misc and Things: 6 sail recipes.
     - Create Cafe: 4 recipes, including its altar compat recipes.
     - Every Compat: 5 Dynamic Trees hedge recipes.
     - One each from Extended Wrenches, Create Deco and Create Crafts & Additions.
   - Loot tables pointing at missing items:
     - Create: Design n' Decor (`dndecor`): 256.
     - Steam 'n' Rails (`railways`): 243.
     - Create: Connected: 16.
     - Create Encased (`createcasing`): 9.
     - ExtendedAE and Create: Better Motors: 1 each.

     Those mods ship tables for blocks that their 1.21.1 builds do not register. This is noise unless the blocks matter.
   - Sable: `Failed to apply tag physics properties. Unknown block: copycats:copycat_catwalk` (about 20 times).
5. **Mixin overwrite conflicts (warnings; one side is skipped):**
   - Pantographs & Wires vs Lithium on `BlockGetter.clip`.
   - Iron's Spells vs Amendments on lectern block entity sync. Iron's lectern changes are skipped; check lecterns in game.
   - Create Train Parts vs Create: Mixed Casing on `layeredCasing`.
   - Lithium vs ModernFix in two places. This pairing is known and harmless.
6. **Power Grid:** `Native backend failed to load. Accelerated solver will not be available!` (Apple Silicon). It falls
   back to the Java solver.
7. **spark's background profiler crashed the JVM on the Mac** (run 11): SIGSEGV in its bundled async-profiler
   (`libasyncProfiler.so`, `ThreadFilter::accept`, from `WallClock::threadEntry`) about 70 s after Done. The pack now
   ships `config/spark/config.json` with `"backgroundProfilerEngine": "java"`; run 12 ran 9+ minutes with it. The
   client runs the same background profiler, so the instance needs that file too.

**Where conflicts 2 to 6 stand (2026-11-29, #108):**

- 2, Broken Bad: settled. Both Broken Bad builds and Mad Lab left the pack (ROSTER, Removed: drug synthesis has no place
  on the acts).
- 3, Advanced Electricity: settled. Its `.pw.toml` now downloads from the CurseForge CDN by URL, so packwiz-installer
  fetches it like any other mod (sha1 unchanged); `packwiz update` still reads the CurseForge project.
- 4, data errors: the twelve third-party recipes that failed to parse in the last full boot (11:18, 29 Nov) are removed
  by `neoforge:false` overrides at their own ids in `datapacks/exile-progression` (createdeco placard, Misc and
  Things' two, Create Cafe's three, Every Compat's five Dynamic Trees hedges, Create's AE2 fluix milling), so the
  broken files are never parsed; none of them ever loaded. Our own overrides that failed then (Create's campfire bread, the two backpacks) named Exile items the
  before parsing by `datapacks/exile-progression/data/exile_core/exile/recipe_rules/boot_errors.json`; none of them
  ever loaded. Our own overrides that failed then (Create's campfire bread, the two backpacks) named Exile items the
  install lacked at the time. The coin errors in that log (`exile_commons:*_coin` in our loot tables, about 140) were
  the same: Commons wasn't installed. The loot tables for blocks Design n' Decor (256), Steam 'n' Rails (243),
  Connected (16), Encased (9), ExtendedAE and Better Motors (1 each) don't register stay as log noise: no such block
  can be placed or broken, so nothing drops wrong, and 526 override files would hide nothing a player sees.
- 5, mixin overwrites: recorded above; Iron's lecterns (skipped for Amendments') are a playtest item for #632.
- Pre-releases: Petrolpark's Library is still 1.5.14 beta (no release at or above 1.5.13 yet); TFMG Community Edition
  1.3.3a is a release.
- The clean log check (no broken-recipe or missing-item errors from pack mods) rides the single boot, #632.

## Fps budget: look pass and performance suite (#323, #324)

The budget (#36): 60 fps with shaders and 90 without, at 12 chunks on a mid-range laptop in a busy Act 6 base. These
are **expected** costs, from what each mod does and the defaults we changed. Nothing here was measured: there is no
client in this test. The measurements are #344. None was expected to break the budget alone, so all went in. Particle
Rain and Sound Physics Remastered are the two to watch.

| Mod | Side | Expected cost | What keeps it in budget |
|---|---|---|---|
| More Culling | client | a gain, most in forests (hidden leaf faces), museums and shops (item frames) | defaults |
| Sodium Extra | client | none at defaults; a gain if a player turns animations or particles off | defaults |
| Reese's Sodium Options | client | none (a settings screen) | |
| Better Beds (trial) | client | a small gain in towns: beds become baked models, not block entities | |
| FastSuite | both | none on the client; lower server MSPT on recipe lookups (crafters, Create, AE2) | |
| Noisium (trial) | both | none at runtime; faster chunk generation | seed check first (#345) |
| Sound Physics Remastered | client | CPU on every sound played: a few percent of frame time in a loud Create base | reverb rays 24 x 3 instead of 32 x 4 (about 44% less tracing) |
| AmbientSounds | client | about 1%: 100 block-scan steps a tick, an environment check every 2 s | defaults |
| Presence Footsteps | client | under 1%, rising with the number of walking mobs in range | defaults; recheck near mob farms |
| Particle Rain | client | 1 to 5% in a storm, more with shaders (particles draw in the translucent pass) | 1000 particles, down from 1500 |
| ItemPhysic Lite | client | none to speak of | |
| 3D Skin Layers | client | under 1% with up to eight friends in view | |
| FancyMenu, Drippy Loading Screen | client | none in a world; a second or two of launch and some memory | |
| CreativeCore, Konkrete, Melody | client | libraries | |
| Create: Train Perspective | client | none to speak of: one camera transform a frame while riding a train, nothing otherwise | defaults |

## Every Compat coverage (#88)

**Modules loaded (13):** Chipped (5), Farmer's Delight, Handcrafted, Storage Drawers, Macaw's Furniture, Create, Quark,
The Twilight Forest, Extended Wrenches. Together they registered 5,950 blocks, 23.5% of all registered blocks. Every
Compat warns that Chipped plus Every Compat "can easily explode" the block count.

**Wood families detected** (`config/everycomp-entries.toml`), besides vanilla:

| Mod | Woods |
|---|---|
| Ars Nouveau | archwood (gone now that Ars is removed) |
| Create: Diesel Generators | chip_wood |
| Create: Garnished | sepia, nut |
| Quark | azalea, ancient, blossom |
| Neo Tinkers' | greenheart, skyroot, bloodshroom, enderbark |
| The Twilight Forest | twilight_oak, canopy, mangrove, dark, time, transformation, mining, sorting |

**Gaps:**
- **Dynamic Trees Terralith (`dtterralith`) and Dynamic Trees Quark (`dtquark`).** Every Compat generates Chipped leaf
  tags and Quark hedge recipes for their leaves, which do not exist as blocks: 66 and 8 broken tags, plus 5 broken
  hedge recipes. Blacklist those two namespaces in `everycomp-common.toml`.
- **Wood-shaped blocks in mods Every Compat has no module for.** These stay vanilla woods only:
  - Create: Misc and Things sails (its sail recipes already fail).
  - Create: Wooden Sails.
  - Steam 'n' Rails tracks.
  - Create Deco.
  - Create: Design n' Decor.
  - FramedBlocks (no per-wood blocks, so nothing is lost there).

  Supplementaries and Amendments generate their own wood variants through Moonlight, so they are not gaps.

## RightClickHarvest (Ian: it must work with everything)

RightClickHarvest 4.7.2 harvests and replants only these block classes: subclasses of `CropBlock`, plus cocoa, nether
wart, sugar cane and cactus. I scanned every jar's classes for plant blocks with an age property.

**Works:**
- vanilla crops
- Farmer's Delight tomatoes (`TomatoBlock`; RightClickHarvest's own tag blacklists FD tomatoes
  because FD harvests them itself)
- Create: Stats & Power `SimpleCropBlock`
- Broken Bad ephedra
- Mad Lab ergot wheat
- Garnished bok choy
- Oritech withered crops
- Supplementaries flax

**Does not work** (they extend `BushBlock`, not `CropBlock`):
- Farmer's Delight rice, budding bushes and mushroom colonies
- Create: Stats & Power `HarvestBushBlock`
- Garnished soul fungus colonies

FD's mushroom colonies are sheared by design and the budding bushes are growth stages. That leaves FD **rice** and
Stats & Power's **harvest bushes** as the real gaps.

Dynamic Trees fruit, sweet berries and glow berries are vanilla-style "use" harvests and are unaffected.

This was a class scan; nobody has right-clicked anything in game yet.

**Integration audit, 2026-12-02:** inspection of the pinned 4.7.2 NeoForge jar confirms it posts a break event,
then a place event, then computes normal block drops and resets the crop. Core pays the break event; however, that
payment precedes the place check, so a denied place can still pay. The synthetic place event snapshots the ripe crop,
which may cause Core's placed-block tracking to suppress XP on the next harvest. Green Thumb also intercepts the
synthetic break event. These interactions need in-game regression tests and a fix before XP parity is established.
The jar subtracts one matching seed when present but resets the crop even when no seed dropped, so it does not enforce
seed-funded replanting. Dynamic Trees fruit and saplings are outside the supported crop classes in the class scan;
their own use behavior still needs an in-game check. Soil N-P-K is not implemented yet (#979); its right-click hook
and parity test remain open in #924. Quark Simple Harvest and RCH hunger are disabled in the pack configs.

Covered since (#101): Exile Core's `event/HarvestEvents` harvests rice from its lower half
(`#exile_core:harvest/lower_half`) and pays Farming XP for plants that pick themselves on use
(`#exile_core:harvest/on_use`: sweet berries, Stats & Power blueberries, FD tomatoes, cave vines). The pack test
`RightClickHarvestGameTest` fails on any other aged plant not exempted in `data/exile_core/exile/right_click_harvest.json`
(colonies, budding bushes, stems, saplings and Garnished's sepia fungus colony are exempt with reasons).

## Client checks for the playtest (after #632)

- Nearby storage (#219): with chests (items) and a stockpile (blocks) within 4 blocks, the inventory's nearby sheet
  lists them, Take pulls a stack (shift: one), a search lights the holding containers and cells for 8 s, and Stack to
  nearby fills the storage that already holds an item. A tamed donkey with chests within 4 blocks shows its packs the
  same way and the stump crafts from them. A Storage Drawers controller within 4 blocks makes the sheet's title read
  8 blocks and reaches the drawers and chests that far.
- Steam 'n' Rails (#128, the unofficial 1.21.1 port): build a short line and run a train on coal; pour Tinkers'
  molten cast iron into a Big Cannons cast (`#c:molten_cast_iron`); string Pantographs & Wires catenary between two
  poles and check it moves no FE until a tensioning device is fitted. A failure gets its own issue.
