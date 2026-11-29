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

1. **Immersive Portals vs Sable (Create Aeronautics' physics library): fixed by `exile_compat` (#107).** Two clashes,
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
