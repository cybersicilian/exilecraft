# 27 December current state

**2026-12-27 · [Nightly .7](../../docs/handoff/current-state-2026-12-27-overflow.md#nightly-7-release-record) · [#3726](https://github.com/cybersicilian/exilecraft/issues/3726)** · Client 5724fe596b2b, server bc3d113da9fa. Joined twice, died at 51 s, no playability pass.

**2026-12-27 · Nightly .6:** [Release record](../../docs/handoff/current-state-2026-12-27-overflow.md#nightly-6-release-record).

**2026-12-27 · Title footer** · Core and layout shipped together. Two JUnit and four pack tests passed. Check both scales (#3746).

**2026-12-27 · Loading screens** · [Aether trivia](../../pack/config/aether-startup.toml) disabled in .7. Pack tests pin the fix. Lore and title splashes unchanged.

**2026-12-27 · [Launcher](../../launcher/README.md#play)** · 1.1.5 build 106 ships the heap slider and reversible DH exclusion in Compact. Prism and official launcher tested. Restore recovered 445 test JARs.

**2026-12-27 · [Journal multiblocks](../../docs/multiblocks.md#plans-one-viewer-for-every-multiblock)** · Grid, orbit, zoom, cutaways, folders and sharing. Shipped in .7 (#3716).

**2026-12-27 · [Foundry Keeper](../../docs/bosses/06-foundry-keeper.md)** · The Archivist requires the caller's own Act 4 or later and local night. Offline Java analysis and 264 simulated cases passed. Run FoundryGameTest on the next authorized build and check mixed-act visitors in [#3702](https://github.com/cybersicilian/exilecraft/issues/3702).

**2026-12-27 · Sacrificial Plinth [#3712](https://github.com/cybersicilian/exilecraft/issues/3712)** · [15 rites](../../docs/crafting-stations.md#heartblood-circle) including temporary allies, soul-bound gear and sky changes. Illustrated grimoire and v4 protocol. Shipped in .7. Offline checks passed apart from existing index drift.

**2026-12-27 · .5 rollback** · Stock 5464d77937f4 / f388de544ff4. Keep 2026-12-27/resu/work inputs and private RAM trial. [#3706](https://github.com/cybersicilian/exilecraft/issues/3706).

**2026-12-27 · [Field trials](http://exo/office/o-76e9617a04cd) · [#3705](https://github.com/cybersicilian/exilecraft/issues/3705)** · 9380797735 plate, smith, train, order and Delve. Ledger 8c06a6bf43. Frontier c125229a7f17 had four old hints. 7792ea9645 fixes Act 10 regeneration. 30 tests and 1,198 nodes passed. [Nightly .6](http://exo/#/card/c-4b4446) verifies packaged hints and play.

**2026-12-27 · Hints.** 327 hints, [36 clues](../../docs/history-skill.md), 9 new firsts. Tests passed before #3450. Cave-ins and discovery require upright floor-to-roof props. [#1352](https://github.com/cybersicilian/exilecraft/issues/1352) · Cinnabar, signals and power across game and web UI. Check `tools/lang/power_words.py --check-owned` and `--check MODS` against Nightly .4. Verified 768 labels and 149 manuals offline. Pre-existing #3716 stage drift remains. Notice-board kit refreshed. Next pack check names, manual links, narration and advanced tooltips under #3450.

[Earlier field trials and routes](../../docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#field-trials-and-routes) · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) check Ledger in the pack. [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) needs two people from Wake to rejoin.

Prior alpha and server ZIP checks in 2026-12-27/break. Keep `refs/rescue/exilecraft-alpha-20261227-premerge` per #3704.

[#3573](https://github.com/cybersicilian/exilecraft/issues/3573) · Bundled advancement polling, kiln yard, HUD, Hoplite and wilderness search changes. Offline work counts only. Recheck join, reload, mixed kilns, projectile cover, target changes and matched frame and tick profiles. Check Create Jetpack reload, Curios slot and overlapping item tags on a second boot. Run KilnYardGameTest and the new FathomHeightGameTest (#3692).

**2026-12-27 · [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) · [Guide](http://exo/office/o-c1b2032003f6) · [NPCs](http://exo/office/o-769f42c51b43).** aefaf894a4 in alpha 44f91ba79 adds 465 replies, 99 personal hints, 36 lessons, town growth advice, reserves and paid deliveries. [Checks](../../docs/dialogue/neighbours.md) passed including 5 GameTests. Two-player Survival remains open. Local [personal stories](../../docs/dialogue/neighbours.md) add 1,085 choices across 31 roles with next-day rapport. Offline checks passed. GameTest pending.

**2026-12-27 · [#3706](https://github.com/cybersicilian/exilecraft/issues/3706)** · [Player site and release notes](../../docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#player-site-and-release-notes-27-december).

**2026-12-27 · [Fathom and roads](../../docs/handoff/current-state-archive/01-current-state-detail.md#fathom-and-roads)** · #3675/#3676 sea founding, #3686 deep fishing and #3678 caravans await real tests. Keep paving disabled where provenance is unknown.

2026-12-27 · [#3726](https://github.com/cybersicilian/exilecraft/issues/3726) · Core, Legends and Tinkers shipped together. The 11 forms and IModifiable drops inherit gem cuts and trim from ID, power and deed. Check native and animated icons, unique claims, rejoin and bench transfer in game.

2026-12-27 · [#3726](https://github.com/cybersicilian/exilecraft/issues/3726) · .7 verified all 543 reviewed layers, sprite bytes and 132 gear textures. All 264 states passed offline.

[Earlier checks before Nightly 5](../../docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#earlier-checks-before-nightly-5) · Installer, kitchen, combat, landmarks, Fathom and Tread.

**2026-12-27 · [Hardware rendering](../../docs/hardware-rendering.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · b1f59b9d0 and 6e9f88530 split graphics from RAM. Cloud SIMD and isolated Mac GL passed. Keep GPU flocks and timers opt-in. Check GPU hints on relaunch, real mips, shader fallback, paper and both .8 profiles on Windows.

**2026-12-27 · Appearance [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · 16 tests passed. Offline validation 882 → 50 B, shapes 316 → 52 B. See tools/perf/{CheckAppearanceValidation,CheckLookAround}.java. Test creation and clothes in both clients.

**2026-12-27 · [World map](https://mc.iancaltabiano.com/world#atlas) · [#3736](https://github.com/cybersicilian/exilecraft/issues/3736)** · [Map exporter](../../server/README.md#overworld-map) live on Seattle .6. Verified one witnessed chunk and two pins against the save, mobile and desktop selection, and automatic refresh. Game stayed up. Rollback /opt/exilecraft/world-rollback.MpXXBhVb. During [#3726](https://github.com/cybersicilian/exilecraft/issues/3726) verify Discoveries.visited grows on a new Overworld visit and survives a save.

**2026-12-27 · #3733** · [Ventilation](../../docs/rooms.md#ventilation) links room heat and humidity through open doors, windows and hatches. 91 tests passed, no Gradle or game.

**2026-12-27 · [Tutorials](../../docs/process-checklist.md) · [#3727](https://github.com/cybersicilian/exilecraft/issues/3727)** · Hints, Ledger, guides, advancements and demos refreshed, including Blueprint Workbench. All 215 cards have a kit or a documented trigger. All 69 processes have kits. All 422 scenes match their captions and NBT, including 52 frames and 78 rooms. Check wrapping, kits and playback in the next requested pack. No build or launch.

**2026-12-27 · Checkout maintenance.** Retired 91 clean, integrated Exilecraft checkouts and retained all branches. The 209 remaining linked checkouts include 163 without exact integration and 26 Git locks. Keep local changes and outstanding test assignments intact. See h-4843f9.
