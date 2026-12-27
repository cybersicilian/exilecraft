[← Current state detail (index)](../current-state-archive.md)

## December 20 additional current state

**Notice-board scripts [#3586](https://github.com/cybersicilian/exilecraft/issues/3586) (12/20):** Sound-derived Deepsong and Between parity fixtures added and generated fixtures refreshed; generator freshness checks pass. Requested Gradle tests and compilation cannot enter the shared build queue in this sandbox; the game slot cannot inspect processes, so the in-game figure, reading, book and sign checks remain.

**Reach sprites [#3639](https://github.com/cybersicilian/exilecraft/issues/3639) (12/20):** The three current item PNGs match the committed `standins_07` draft and `item_drafts.py` fitting exactly. Ore and translucent rift remain from the original Reach art; their draft and generator have not been located. Screen capture reports a locked display, and game-slot status cannot inspect processes in this sandbox. Visual style review in-game for all five and block provenance or redraw remain open.

**Rift stabilizer [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) (12/20):** GameTest uses formed-machine dispatch and checks the return position; missing prerequisites already fail. Build and GameTest are blocked by sandbox access to the build queue and Gradle wrapper; round trip remains unverified.

**Weather [#3559](https://github.com/cybersicilian/exilecraft/issues/3559) (12/20):** Oarfish uses local storm outlook; rain guard passes. Build, fresh-world Wayworks and pack weather checks remain open.


**Notice-board scripts [#3586](https://github.com/cybersicilian/exilecraft/issues/3586) (12/20):** Details and remaining verification: [current-state archive](../../handoff/current-state-archive.md).

**Reach sprites [#3639](https://github.com/cybersicilian/exilecraft/issues/3639) (12/20):** Details and remaining verification: [current-state archive](../../handoff/current-state-archive.md).

**Rift stabilizer [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) (12/20):** Details and remaining verification: [current-state archive](../../handoff/current-state-archive.md).

- #3592: Sky towns now receive a `site:sky` market basket for stone, ore and timber (including existing recorded docks); structure discovery marks the dock gate through `WayIn`. Uncompiled and not booted. Exports, flyer kit and usable perches, berths, water and verification remain open; see `docs/sky-cities.md`.

**Weather [#3559](https://github.com/cybersicilian/exilecraft/issues/3559) (12/20):** Details and remaining verification: [current-state archive](../../handoff/current-state-archive.md).

**Loaded-edge fog [#3588](https://github.com/cybersicilian/exilecraft/issues/3588) (12/20): Work and verification remain open; [details](../../handoff/current-state-archive.md).
**Commission windows [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) (12/20): Work and verification remain open; [details](../../handoff/current-state-archive.md).

**Annal daemon [#3189](https://github.com/cybersicilian/exilecraft/issues/3189) (12/20):** Batch tail frames now recover all rows or none after a torn write; legacy single-row frames remain readable, but older readers need the updated format. Store and daemon Rust tests pass. The existing Unix-gated TCP, owner token, range streaming and Java client are partial U2 pieces; native rules, signed deeds, non-Unix TCP, in-process fallback, game-managed sidecar and the under-5-ms game round trip remain open.


**Fishing progression [#3608](https://github.com/cybersicilian/exilecraft/issues/3608) (12/20):** Regenerated the progression ledger and added level-one Fishing XP for all five made bait recipes. The progression check and regeneration verification pass; in-game XP was not tested.

**Instrument HUD [#2949](https://github.com/cybersicilian/exilecraft/issues/2949) (12/20):** Existing nine synced gauges and overlay suppression were audited; creature tally switching and packet detail lengths were hardened. Figures now draw persistently beside rows, and names appear on pointer hover or Alt. Hover availability while playing, layout, reading fidelity, compilation, GameTests and live display remain unverified; keep #2949 open.

**Starforge transfer [#2987](https://github.com/cybersicilian/exilecraft/issues/2987) (12/20):** Verification remains open. [Details](../../handoff/current-state-archive.md).

**Resident outfits [#2995](https://github.com/cybersicilian/exilecraft/issues/2995) (12/20):** The Wallwright and Hollowed defector have distinct generated wide and slim outfit parts, registered in the look kit. `python3 tools/skins/build.py --check` passes; in-game appearance has not been checked.

**Fossils [#2531](https://github.com/cybersicilian/exilecraft/issues/2531) (12/20):** Naming passes on pinned jar; cut globs expanded and dig-site fossils added. Acquisition cuts, generation and in-game checks remain; see [detail](../../handoff/current-state-archive.md).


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

**2026-12-27 · [Field trials](http://exo/office/o-6d8b58abd03c) · [Teams](http://exo/office/o-bcfde8a95f6f).** Local main a53b5f4805 extends 0f8eca0ae. Inspect a distant collector, coupled train wear, wool and loadout cues. Recheck footing before travel, stale replies and tracks before spending, public stock before sale and a carried heirloom before one shared deed. Parsed 41 Java files, checked 260,365 model cases. Map 2ed4aacd03 matches 27,091 rows and 531 systems. No compile or gameplay run. For [#3705](https://github.com/cybersicilian/exilecraft/issues/3705), 21ff2f1a6b counts old public stock before the first real transfer. Partial openings retain surveyed chunks until a complete count. Seven Java files parsed and 92,717 model cases passed. See [shelf counts](../../economy.md).

## Earlier checks retained on 2026-12-27

**Progression reconciliation [#3697](https://github.com/cybersicilian/exilecraft/issues/3697):** Regenerated 17 stale bestiary mob spans and folded three recipe removal overrides into their existing namespace rules. Both progression checks and the shared recipe-rule cases pass; no build or game boot was run for these data-only changes.

**Towns of fifty [#3584](https://github.com/cybersicilian/exilecraft/issues/3584):** Kept ordinary hubs small at founding; cavern floor-room settlers are additional to the ten-person blueprint cap. Existing crowd timing covers NPC entity CPU, and its single task snapshot does not establish sustained productive work. Generated Wayworks town over 24, sustained busy workload under 8 ms, and full-pack play/profile remain open. Game-slot status could not inspect processes in this sandbox. See `docs/performance.md`.

**Leafy Sea Dragon [#3651](https://github.com/cybersicilian/exilecraft/issues/3651):** Finds nearby wet, unobstructed shelter on any side of kelp and holds beside stalks or tops; GameTest added but unrun. Kelp forest spawn entry, jar catchability and generated art checked statically. Compile and run LeafySeaDragonGameTest, observe natural spawning and inspect model, animation, egg and behavior in a client; game-slot process inspection was denied in this sandbox. Shelter search is local and periodic; no special death drop was specified.

**Humpback whale [#3654](https://github.com/cybersicilian/exilecraft/issues/3654):** Breaches require an unobstructed water column to air within four blocks; GameTest covers clearance, seasonal choices and krill feeding but is unrun. Generated modifiers list all three intended waters. Compile and run HumpbackWhaleGameTest, observe natural seasonal spawning, and inspect the model, animation, egg and behavior in a client; the sandbox denied game-slot process inspection. Migration remains a seasonal spawn rule, not a journey; no special drop was specified.

## Sky, sea and loot checks carried forward on December 27

**Welkin sky cities [#3589](https://github.com/cybersicilian/exilecraft/issues/3589):** Existing sky-site, dock and Aviari founding paths and both structure sets were inspected; all five sky worldgen JSON files parse. Prior seed 3589 server checks are recorded in `docs/sky-cities.md`. A client tour, live Commons/Aviari founding and clearance against actual terrain remain unverified; the game-slot guard cannot inspect processes in this sandbox. Keep #3589 open.

**Overworld Abyssal Chasm [#3682](https://github.com/cybersicilian/exilecraft/issues/3682):** Disabled its Alex’s Caves biome placement and removed its explicit ring-pass entry; retained the biome for existing chunks. Pack hashes and Fathom spawn modifier data checked. New-world generation, existing-world reload and natural Fathom spawns remain unverified: game-slot process inspection was denied in this sandbox. Keep #3682 open; spawn verification also belongs to #3681.

**Fathom sound beds [#3687](https://github.com/cybersicilian/exilecraft/issues/3687):** All three biomes are added to AmbientSounds’ ocean region, with generated resources checked. Client listening and transitions remain open: the game-slot guard could not inspect processes in this sandbox.

**Fathom places [#3690](https://github.com/cybersicilian/exilecraft/issues/3690):** Six sea-floor structures have stage graph entries and progression ledger rows. The act 5 placement is organizational; depth, air and pressure are soft access constraints, not a boss flag. Generated maps and locate functions pass static checks; pressure bands and hull ratings remain under #3689, and in-game verification remains in the Fathom follow-up issues.

**Fathom pressure [#3689](https://github.com/cybersicilian/exilecraft/issues/3689):** Investigation found the Deep biome tag excludes all Fathom biomes, so exposure and sounding drop to zero across the seam; its existing vehicle tag has no depth rating. No behavior changed. Implement a continuous curve and rated hulls, and verify protection, seam and vehicle behavior in game; game-slot status was refused because process inspection is unavailable in this sandbox. Details in `docs/fathom.md`.

**Hole audit [#3694](https://github.com/cybersicilian/exilecraft/issues/3694):** Item-stack components and Tinkers material selectors no longer produce item-registry false positives; their actual item matches and ordinary item tags remain checked. Representative Python tests pass, and the full audit no longer reports reach foci or anvil_metals. Other audit findings remain under #3498.

**Cut loot [#3693](https://github.com/cybersicilian/exilecraft/issues/3693):** Applied existing gear and ledger loot scrub passes to eleven Fossils Legacy and Vampirism tables; the hole audit now reports no cut-loot. Pools retain entries and gear scrub tests pass. In-game loot loading and rolls remain unverified: game-slot process inspection was denied in this sandbox. Keep #3693 open.

## Earlier checks before Nightly 5

**2026-12-23 · [#3698](https://github.com/cybersicilian/exilecraft/issues/3698)**. Installer binds rollbacks to name, file identity and SHA-256. Retain changed, failed, pinned and ambiguous archives. Nine temporary-profile tests. No live install or build.

**Weapon and mob play-check [#3515](https://github.com/cybersicilian/exilecraft/issues/3515) (12/20):** 12/22 · Seeded the common role for five sea creatures by behaviour and regenerated budgets. `python3 tools/progression/mob_budgets.py --check` passes (472 roles). Sandbox still denies shared build queue state creation and game-slot process inspection, so no build, GameTests, client checks, balance dump or timed fights ran. Boss health constants match 1500/2300/3450; silver, bronze, steel and manyullyn head data read 2.5/3.0/3.5/4.0. Resume #3515 with shared queue access.

**Kitchen pot [#3132](https://github.com/cybersicilian/exilecraft/issues/3132):** Separate ingredient slots, correct output detection and cold clock; expanded GameTest unrun. Verify with and without FD; multi-serving containers and collection remain open.

**Person opinion [#2314](https://github.com/cybersicilian/exilecraft/issues/2314):** Not implemented; [plan](../../plans/ck3-layer.md) records attribution constraints and build queue denial.

**Third-party Fathom spawns [#3681](https://github.com/cybersicilian/exilecraft/issues/3681):** Inventoried all 11 configured creatures and inspected several native predicate methods in `docs/fathom.md` using SHA-512 verified pinned jars. Placement registration, inherited checks and natural spawning remain unverified; the game-slot guard cannot inspect processes. Complete inspection and collect client evidence per creature.
**Landmark ledger [#3696](https://github.com/cybersicilian/exilecraft/issues/3696):** Reconciled; [details and remaining play checks](../../handoff/notes-2026-12-11.md).

**Boss health [#3517](https://github.com/cybersicilian/exilecraft/issues/3517):** Raised 20 Frontier entity health values and included 11 previously omitted bosses; all 28 yardstick entries are in their act windows. Yardstick includes a modeled summoner estimate, not a playtest. The Ender Dragon uses a vanilla entity and the three Echoes override entity health by variant; add their actual fight health paths to the budget and bring them onto the road. Java was not compiled and fights were not tested. Keep #3517 open.

**Hold shell and lamp polyps [#3674](https://github.com/cybersicilian/exilecraft/issues/3674):** Living shell, wet frame growth, renewable age-lit polyps, landmarks, assets and survival resources are implemented; offline truth-table and resource checks pass. Compilation, GameTests and client verification of growth, frame loss, fluid containment, lighting, drops and appearance remain open. See `docs/fathom.md` and handoff h-fa6e0e.

**Tread roads and caravans [#3678](https://github.com/cybersicilian/exilecraft/issues/3678):** Inspected waystations, road and caravan integrations, and the existing pack crab; recorded implementation constraints and verification steps in `docs/fathom.md`. No Tread routes or caravans were implemented. The game-slot guard refused process inspection, so in-game verification remains open.

- #3680: New Fathom towns select Deepsong; Tidetongue-born characters understand at least half. Mutual kin and a town GameTest are added. Code is uncompiled; run the GameTest and verify speech and comprehension in a Fathom town before closing the issue.
