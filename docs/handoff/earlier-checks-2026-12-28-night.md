# 28 December 2026 · .8 art, guides, services, retention and client checks

**2026-12-28 · [Advancement icons](../../docs/progression/advancements.md) · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)** · [Wiki](https://cybersicilian.github.io/exilecraft/adv-exile_core-landfall-root.html#node-adv-exile_core-landfall-route_food) published at eac212dba. Nightly .8 requires ad47ae955 and the pack verifier. Rebuild Core, Frontier and Commons. Both sides must match all 1,230 display files. Cached JARs rejected, fresh fixtures passed. h-d65612 retains the stability hold.

**2026-12-28 · Bead icons · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)** · Purse and town amounts share inline item art. Hover a purse row for its bead name. Targeted javac, economy tests and font preview passed. Check 803 garnets on the paired client for 8 topaz and 3 garnet icons.

**2026-12-28 · [Machine services](../../docs/machine-services.md)** · #3759. Fixed Oritech glow masks (#268) and formed body lighting. Full pack with private 1.2.15 (release still 1.2.14), seeded Survival, one client and a second player's packets. All three grades, 11 specialists, shared fans, two chute axes, bench, lamps and sparks checked. Powered pairs took 84/77/72 ticks vs 100. Core + Wilderness 471 passed, one replay skipped. Rebuild Wilderness with Legends for surfaceVisitsSince.

**2026-12-28 · [Every Compat](../../docs/everycomp-models.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · [.8 consolidation](../../docs/content-consolidation.md) shared 142,244 wet/dry model pairs in replay. All trials off, zero IDs pruned. After #3750 clearance h-d65612 tests both profiles, registry audit, RAM, shaders, packs and rejoin.

**2026-12-28 · [Compact lookups](../../docs/compact-lookups.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Model prefix tokens, ordered English fallback and chemistry symbol sharing are Compact-only experiments, off by default. Offline overlays, language reloads and all 45,140 chemistry rows passed. [#3750](https://github.com/cybersicilian/exilecraft/issues/3750) holds the game until stable. Verify combined physical bytes on two living visits. Compare Java 25 headers separately.

**2026-12-28 · Tutorial QA** · #3750 requires `7001070e1`, `73be1cd0e` and `b3d23953c`. Resume h-9e708f for #3738 and #3739 when h-d65612 confirms the shared .8 package and slot.

**2026-12-28 · [Journal guides](../../tools/guides/check_journal.py) · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)** · 37 titles, A–Z, chapter search and return. Ponder plays inside the Ledger from chapters (100 links across 16 guides plus item matches), Watch marks and stations. Paired .8 check Pouring → Moulds, Back, Space, overlays, reload and unlocks.

**2026-12-28 · [Exo archive retention](../../tools/release_archives/README.md) · [#3757](https://github.com/cybersicilian/exilecraft/issues/3757)** · Seven days minimum plus the newest three source archives per pipeline. Deployed builds and local rollbacks stay. Nine fixtures and the macOS file check passed. Live preview and apply removed zero. Verify approval and first run of `rn-c8fc7a7ff91b9eb6fb3a3c9c`.

**2026-12-28 · Sketching Kit · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)** · A quill draws a paw, leaf or crystal on accepted uses. Seven files compiled with cached dependencies. In the paired client check all three, a miss and hidden HUD.

**2026-12-28 · [Sprites](../../tools/textures/README.md) · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)** · `678fb53a68` grist, `0e38c855f2` 556 textures, `bf2a083f5` 276 distinct icons including 43 crop pairs. Offline checks only. In the combined client check dark slots, seeds, gems, stone/amethyst recipes, flowers, steps, cards and mod_look.

**2026-12-28 · [Compact compression](../../docs/compact-compression.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Three opt-in paths preserve gameplay. State identity, streamed mip pixels and unsupported GPU fallback passed offline. #3750 check packaging, two live visits, resource reload and supported BC7 on Windows.

**2026-12-28 · [Windows invitation](../../docs/play-capture.md#windows-playtest-invitation) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · After #3750 verify pre-join exit via cloud.py trials and /perfwatch on join.

**2026-12-28 · [Compact pacing and pending checks](../../docs/handoff/compact-pacing-2026-12-28.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Offline measurements and live verification remain recorded in the linked state.

**2026-12-28 · [Compact residency](../../docs/compact-residency.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Private diagnostic only. Java 21 offline checks covered 90 packaged keys and a pinned skin class. Both revisions are in the release inputs. Use residency.py --windows to compare Ledger, scope, exit and rejoin. 90 distinct decoded images on .7. No live saving verified. Keep diagnostic flags out of timing runs. [#3750](https://github.com/cybersicilian/exilecraft/issues/3750) holds live RAM work with h-d65612.

**2026-12-28 · Carving [#3752](https://github.com/cybersicilian/exilecraft/issues/3752)** · Enclosed waste can be pared without tearing retained wood; all 23 shipped wood masks have a clean rule-level cut order. Targeted Java checks passed. Full-pack selection, output, grades, stock variant and bone/soft-stock/blade regression remain to be verified on a matching build; issue stays open.

**2026-12-28 · [448 mod checks](../../docs/mod-costs.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Auto covers instruments, light, seasons, menus and two worn-item checks. Auto checks the FPS cap at window end. Test goggles, tanks, slot changes and reconnect in both clients. [Windows checks](../../docs/performance.md#check-a-windows-multiplayer-session) report exact bytes and observed Compact heap. Packed names stay opt-in because a full listing cost 6.04 MiB more. Physical 8 GB Windows play remains open.

**2026-12-28 · [Cave masks](../../docs/cave-effects.md#private-stencil-masks) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Both profiles use private masks and [allocate once](../../docs/cave-effects.md#single-allocation-at-reload). [Blur and outlines](../../docs/cave-effects.md#blur-and-entity-outlines) saved 61 MB in a separate Mac test. Verify portal crossings, shaders and frame times in a future combined client.

**2026-12-28 · [Ritual Cairn](../../docs/crafting-stations.md#heartblood-circle) · [#3712](https://github.com/cybersicilian/exilecraft/issues/3712)** · 33 rites, horn arcs, NPC aid, piped cups, Confluence and tier V coil. A fitted star sustains the live Battle or Peace balance independently of both auras. Opposing casts remove one stack. Paired v7 unchanged. Swap redstone tap blocks for bone blocks and dust foci for lapis. Star and cup saves persist. Focused Java, motion and 14 offline checks passed. #3750 owns live checks.

**2026-12-28 · [Creation balance](../../docs/characters.md#boons-and-flaws) · [#3749](https://github.com/cybersicilian/exilecraft/issues/3749)** · Silver Tongue and Notorious cancel for standing. Run [paired trials](../../docs/creation-playtests.md) and three GameTests on matching builds.

**2026-12-28 · [World Almanac](https://mc.iancaltabiano.com/world) · [#3737](https://github.com/cybersicilian/exilecraft/issues/3737)** · .8 [timeline events](../../server/README.md#world-almanac-layers) through d7a67e5cf verified offline. #3750 owns rollout. Check after a change.
