# Current state overflow, 27 December 2026

**Weapon and mob play-check [#3515](https://github.com/cybersicilian/exilecraft/issues/3515) (12/20):** 12/22 · Seeded the common role for five sea creatures by behaviour and regenerated budgets. `python3 tools/progression/mob_budgets.py --check` passes (472 roles). Sandbox still denies shared build queue state creation and game-slot process inspection, so no build, GameTests, client checks, balance dump or timed fights ran. Boss health constants match 1500/2300/3450; silver, bronze, steel and manyullyn head data read 2.5/3.0/3.5/4.0. Resume #3515 with shared queue access.

**Boss health [#3517](https://github.com/cybersicilian/exilecraft/issues/3517):** Raised 20 Frontier entity health values and included 11 previously omitted bosses; all 28 yardstick entries are in their act windows. Yardstick includes a modeled summoner estimate, not a playtest. The Ender Dragon uses a vanilla entity and the three Echoes override entity health by variant; add their actual fight health paths to the budget and bring them onto the road. Java was not compiled and fights were not tested. Keep #3517 open.

**Dynamic Trees third pass [#3497](https://github.com/cybersicilian/exilecraft/issues/3497) (12/20):** Welkin static-tree generator and eight orphan features were removed in 441b4cbca. Frontier's three sour blockstates exist in source, but this worktree has no refreshed pack run; `dt_species.py --check` reports 172 stale files and missing pack-run resources. Core build was retried on 12/21 and remains blocked by sandbox denial creating the rolling build queue under `~/.cache/exile-build-slots`; game-slot status still cannot inspect processes. Compile, full-pack GameTest, Lens tours, sapling and soil checks, visual decisions and playtest tuning remain open; retain GlassedTreeFeature until its replacement is accepted.

## Nightly .6 release record

**2026-12-27 · [Nightly .6](http://exo/#/card/c-4b4446) · [#3722](https://github.com/cybersicilian/exilecraft/issues/3722)** · Published [modpack 64f38a66c](https://github.com/cybersicilian/exilecraft/tree/modpack-v0.1.0-alpha.20261227.6) and [launcher 1.1.4 build 105](https://github.com/cybersicilian/exilecraft/tree/launcher-v1.1.4-b105). Inputs through 9d7d75ffa plus the preview world audit baseline. Later Plinth, Blueprint and sauna changes belong to a future release. Mac d0ee349d7cf4 verified 14,053 files. VPS requested 171ef9b0b235 and rechecked, then public Java status recovered. No direct VPS state read. Keep .5 rollback, private trial and the signed builds in ~/Documents/Codex/2026-12-27/ok/work. 1,124 tests passed, one replay skipped. #3714 clean with 470-entry index including Immersive Lanterns. #3721 audit passed. See [changelog](https://mc.iancaltabiano.com/changelog).

## Recent room and title updates

**2026-12-27 · #3725** · Below 15% humidity, [parched rooms](docs/rooms.md#parched-rooms) dry mud, roots, sponges and mossy masonry. Exposed fuels raise existing fire odds after three samples. 72 tests passed. No Gradle or game.
**2026-12-27 · MOTDs** · [256 title splashes](pack/config/fancymenu/assets/exilecraft_splashes.txt) redraw on menu reload. Added 80 Exilecraft lines, 24 Terraria nods and 24 classic Minecraft nods. Minceraft is intentional. 22 pack tests, all 256 font checks and packwiz hashes passed. No build or deploy.
**2026-12-27 · #3723** · Closed dry rooms cure wood on racks. Stair benches and heated pans make saunas. Damp now weathers joinery, bales, thatch, masonry and metals. See [rooms](docs/rooms.md). 84 tests passed. Pack unbuilt.
**2026-12-27 · [Drying rooms](docs/rooms.md#drying-rooms) · [#3719](https://github.com/cybersicilian/exilecraft/issues/3719)** · Plain flesh makes jerky, salted flesh cures to leather. Rehang below 30% for Dry Leather. Reinforced Travelers’ gear, pack panels, saddles and accessories. Shipped .6.
**2026-12-27 · [Damp cellars](docs/rooms.md#damp-cellars) · [#3720](https://github.com/cybersicilian/exilecraft/issues/3720)** · Humidity now ages exposed timber and soils and grows planted mushrooms. Honeycomb or pressed plant oil seals wood. 58 rules tests passed. Shipped .6.

## Earlier Nightly features and test results

**2026-12-27 · [Multiblocks](../../docs/multiblocks.md) · [#3716](https://github.com/cybersicilian/exilecraft/issues/3716)** · 93151b74a gives Acts 0–10 53 formed families including 20 hand-fed machines and adds 50 optional Ledger goals. All 29 advancement tests passed. Cached rules accepted 352 rotated frames and rejected 1,880 gaps. Eight Java files passed offline type analysis. Built in .5. In-game checks pending.

**2026-12-27 · [Stories & favours](../../docs/dialogue/favours.md) · [#3702](https://github.com/cybersicilian/exilecraft/issues/3702)** · Legends adds 14 tracked favours, 41 species exchanges and local or parent renown. 19 isolated rule tests, 10 dialogue checks and cached Java type analysis passed. Built in .5.

**2026-12-27 · [#3715](https://github.com/cybersicilian/exilecraft/issues/3715)** · Esc → API Keys for owners and OPs. Test drafts and switch Jev, OpenAI or Claude live. Java 21 source analysis and two staging tests passed. Built in .5.

**2026-12-27 · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700)** · 145 Ledger directions revised. Skill goals name the level and how to train. Haunt Lantern uses the inlaid stump. Python checks and route walk passed. Built in .5.

**2026-12-27 · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700)** · Advancement recipes use a generated item index, pack grids in the wiki and live read-only examples in the Ledger. Eye of Air and Many Ribs include placement text. 26 Python tests passed. Focused wiki checks at 390 and 1280 px passed. Built in .5. Check Cumulonimbus before discovery and cycle the two First Spark outputs.

**2026-12-27 · Brass Compass [#3713](https://github.com/cybersicilian/exilecraft/issues/3713)** · One at Shards and Steam or next login if missed. Use in open air for five metals or five surface biomes. Seven files type-checked against existing jars, ring data checked on three seeds, Acts 0–10 walked. Built in .5.

**2026-12-27 · [#3711](https://github.com/cybersicilian/exilecraft/issues/3711)** · Casting grips, pour and anvil cues. 86 rule paths passed. Built in .5.

**2026-12-27 · [#3707](https://github.com/cybersicilian/exilecraft/issues/3707)** · [Contabo](../../server/README.md) requested f388de544ff4 at 16:00:52 MST, reconfirmed 16:01:05, closed admission and reopened 16:07:07. Previous a050b04262af. Public status lacks running SHA. [#3708](https://github.com/cybersicilian/exilecraft/issues/3708). Pod overflow uses safe hall floor locally. Run WakeArrivalGameTest (#3337). Stopped backup tested. QA 28d61da292c8 unbootable. Rollback simulated.

**2026-12-27 · [#3703](https://github.com/cybersicilian/exilecraft/issues/3703)** · [Launcher](../../launcher/README.md) 1.1.3 build 104 superseded by signed 105. Site favicon and native icons match. Verified all downloads, 1.1.0 upgrade and Apple silicon Dock. Existing installs need a fresh download for Finder or Explorer. 2026-12-27/the/work/release has receipts, for/work/release holds 103. Roll forward only. No OS publisher signatures. Receiver offline.

## Nightly .7 release record

**2026-12-27 · [Nightly .7](http://exo/#/card/c-39a7a8) · [#3726](https://github.com/cybersicilian/exilecraft/issues/3726)** · [Published](https://github.com/cybersicilian/exilecraft/issues/3726#issuecomment-8138839250) 7001070e1, client 5724fe596b2b and server bc3d113da9fa. Both profiles reached title. Host fetched the exact archive and reopened 21:22 MST (767, 0/8). Status omits hash. .6 retained. Launcher 106 activated .7 on Mac, 14,054 hashes verified. Compact 4 GiB, 444 active JARs, DH parked. [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Same process joined in 21.2 s and rejoined in 19.8 s. Death at 51 s, rejoin on death screen. No respawn or playability pass.
