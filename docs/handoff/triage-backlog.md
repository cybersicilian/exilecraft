# Triage backlog

## Moved from HANDOFF.md Triage (2026-12-02, size limit)

- Human (Ian): [#1391](https://github.com/cybersicilian/exilecraft/issues/1391) medium: the 2026-12-01 audit's calls (HV wires, machine upgrades, emeralds in treasure, chicken boxes, magnets, source gem, rose gold, duratium).
- Agents: [#1879](https://github.com/cybersicilian/exilecraft/issues/1879) medium, data: give the 128 flora species that feed one system a second use, or exempt them with a reason; done when `check_foods.py --index DIR --species` exits 0 and `regen.sh --check` is clean.
- Agents (one game slot): [#1800](https://github.com/cybersicilian/exilecraft/issues/1800) small: see the resistances in a client; done when its checks are seen, then balance.
- Agents (one game slot): [#1688](https://github.com/cybersicilian/exilecraft/issues/1688) small: boot the local sky; done when each check on the issue is seen or has its own issue.
- Agents: [#1750](https://github.com/cybersicilian/exilecraft/issues/1750) small: the slot wait comes before the GameTest world is wiped; done when a run queued in one checkout leaves the running world alone and starts fresh.
- Agents: [#1768](https://github.com/cybersicilian/exilecraft/issues/1768) small: done when two queued Lens tours each shoot their own.
- Agents: [#1689](https://github.com/cybersicilian/exilecraft/issues/1689) medium (no game): our night systems (storm nights, invasions, vermin, raids, forms, town schedules) read the sun over their place, not the world clock; done when each reads `LocalSky` or is listed in docs/sky.md as on the world clock.
- Agents (one game slot): [#1421](https://github.com/cybersicilian/exilecraft/issues/1421) small: a new world against `libs/exile-sim/module/local.sh`; done when its Chronicle opens with the history. Then [#1423](https://github.com/cybersicilian/exilecraft/issues/1423), the live season.
- Agents: [#1773](https://github.com/cybersicilian/exilecraft/issues/1773) small (Ian picks the rule): who may make worlds, before Maincloud; done when `check.py` proves it.
- Agents: [#1656](https://github.com/cybersicilian/exilecraft/issues/1656) large (no game; live run needs `ANTHROPIC_API_KEY` on the server): the `Writer` contract and fact check, the Claude adapter and `ExileServices.ai()`; done when a fake writer's invented name is turned down, a keyed run keeps one questline, and a keyless run is clean.
- Agents: [#1698](https://github.com/cybersicilian/exilecraft/issues/1698) large (pure part first): events from ties and the season's ledger, letters with replies; it stages plots' signs and strikes on players. Done when a pure test turns a history plus ties into a season within budget, and one letter is answered in game. Then [#1716](https://github.com/cybersicilian/exilecraft/issues/1716) medium: ties and epithets in play.
- Agents: [#1687](https://github.com/cybersicilian/exilecraft/issues/1687) medium (no game): capital loot tables by room kind at each ring's act, then regen; done when `regen.sh --check` passes.
- Agents (one game slot): [#1572](https://github.com/cybersicilian/exilecraft/issues/1572) large: Exile Portals with the spike's changes (listed on the issue); done as the issue says.
- Agents: [#1733](https://github.com/cybersicilian/exilecraft/issues/1733) small: Tinkers' 22 other modifiers without an icon; done when the issue's table is clear.
- Agents: [#1677](https://github.com/cybersicilian/exilecraft/issues/1677) large: ledger sites built as structures in game, from `RealmData.sites`; then [#1694](https://github.com/cybersicilian/exilecraft/issues/1694) medium: the pack's beast roster as data, live beasts, raids near players.

## Found 2026-12-02 (sprite style guide)

- Agents: [#1794](https://github.com/cybersicilian/exilecraft/issues/1794) large (no game): one shared draft fitter that snaps to the ramps (the vanity clothes landed in a39af03f; 29 of their 48 icons are over 16 colours), then item icons set by set, exile-core first; done when each set is looked at on a 1x sheet and kept or redrawn.

## Moved from HANDOFF.md Triage (2026-12-02, dusk pass; Ian stopped tours)

- Agents (one game slot): [#1740](https://github.com/cybersicilian/exilecraft/issues/1740) small: look at the softer shake and pale edge, and Bravery, in a client; done when each check on the issue is seen or has its own issue.
- Agents (one game slot): [#1629](https://github.com/cybersicilian/exilecraft/issues/1629) small: one client look at latitude, longitude and altitude on BetterF3 and vanilla F3, the Ledger and the obituary, in the overworld, a lower layer, the Welkin and the End; done with screenshots.
- Agents (one game slot): [#1469](https://github.com/cybersicilian/exilecraft/issues/1469) small: boot Monster Expansion (mixins apply, the seven creatures spawn, a roll evades), then regen the index-backed outputs; then [#1470](https://github.com/cybersicilian/exilecraft/issues/1470) medium: its gear as Tinkers prefabs.
- Agents (one game slot): [#1551](https://github.com/cybersicilian/exilecraft/issues/1551) small: one boot checks the disc world (the coast, the crossing over the south pole at 10,019 by boat, swimming and elytra, scaled borders, Twilight Forest 1:8, Sealed Gate eyes, `/locate`); done when its boxes are ticked.

## Moved from HANDOFF.md Triage (2026-12-02, library pass)

- Agents (one game slot): [#1606](https://github.com/cybersicilian/exilecraft/issues/1606), [#1635](https://github.com/cybersicilian/exilecraft/issues/1635) and [#1672](https://github.com/cybersicilian/exilecraft/issues/1672) small: boot a new world, climb a summit past y 600 in a thunderhead, `/locate` the floating islands, look at the cloud deck from both sides under Sodium and Iris, cross up and down a piercing mountain, light an Aether portal in the Welkin, run `/exile_wilderness welkin survey 8000` and `WelkinGameTest`; done with screenshots and the survey numbers in docs/welkin.md.

## Added 2026-12-01 (History and Linguistics)

- Agents (one game slot): [#1724](https://github.com/cybersicilian/exilecraft/issues/1724) small: client look at the Ledger's History and Tongues pages, a bubble and a lore book in a tongue, and `HistoryGameTest` and `LinguisticsGameTest`; done when its checks are ticked.

## Moved from HANDOFF.md Triage (2026-12-01, RimWorld pass)

- Agents: [#1651](https://github.com/cybersicilian/exilecraft/issues/1651) small: one saltpeter (Core's into chemlib's); then [#1650](https://github.com/cybersicilian/exilecraft/issues/1650) small: one cooking-oil tag, one fish oil with a job; [#1652](https://github.com/cybersicilian/exilecraft/issues/1652) medium: recipes ledgered before their reagent's act, plus a check.

## Moved from HANDOFF.md Triage (2026-12-01, sky pass)

- Agents (one game slot): [#1565](https://github.com/cybersicilian/exilecraft/issues/1565) small: client look at dyed armour (plain, mordants, blend, glow, flow, ember, stars, a status dye, Tinkers, the cloak, the Iris fallback), the vanity and dye strip, and Sodium's cost; done with screenshots.
- Agents (one game slot): [#1595](https://github.com/cybersicilian/exilecraft/issues/1595) small: paint in a client (pot, roller, sprayer, soap, Glow at night, Ghost with a wrench, a chest, a shaft, a moving contraption); done with screenshots.
- Agents: [#1585](https://github.com/cybersicilian/exilecraft/issues/1585) medium: the rare dye plants as alchemy ingredients, one verb each; done when each feeds a brew or is recorded dye-only.
- Agents (one game slot): [#1579](https://github.com/cybersicilian/exilecraft/issues/1579) small: running water under Sodium and Iris in the pack profile, a tunnel coming out as a spring (`nearest tunnel above`) and a boat afloat on a brook (`drainage-look`); done with screenshots.

## Moved from HANDOFF.md Triage (2026-12-01, capitals pass)

- Agents: [#1640](https://github.com/cybersicilian/exilecraft/issues/1640) medium: the tightening pass's leftovers; done per line.

## Moved from HANDOFF.md Triage (2026-12-01, Exile AI pass)

- Agents: [#1593](https://github.com/cybersicilian/exilecraft/issues/1593) small: cut the Undergarden Catalysts and portal frame from the ledger, fix the "only way into the Nether" text, regen with the pack index; done when `regen.sh --check` passes.
- Agents: [#1510](https://github.com/cybersicilian/exilecraft/issues/1510) small: Apotheosis's 23 gems become minerals (lang, makeup, Opal's XP line); then [#1509](https://github.com/cybersicilian/exilecraft/issues/1509) medium: 56 new gem kinds as data from gems.json; done when each issue's GameTests pass.

## Moved from HANDOFF.md Triage (2026-12-01, characters pass)

- Agents (one game slot): [#1604](https://github.com/cybersicilian/exilecraft/issues/1604) small: in a world, `/exile_wilderness places` on an island names the land with a small land timing; landing on an islet or bigger rings the bell and records `land/<size>`; a held map letters islands and bays and straits as seas; done with screenshots or log lines.
- Agents (one game slot): [#1563](https://github.com/cybersicilian/exilecraft/issues/1563) small: on a pregenerated dedicated server add a test world update listing an ore; done when unvisited land regenerates and visited land gains the ore.
- Agents (one game slot): [#1458](https://github.com/cybersicilian/exilecraft/issues/1458) small: boot look at the nine fruit woods (signs, boats, Every Compat sets, fruit trees on their own trunks, grafting on a wild stock seed), then regenerate the index-backed progression outputs from an index that holds the new Exile Wilderness jar.
- Agents (one game slot): [#1531](https://github.com/cybersicilian/exilecraft/issues/1531) small: one boot checks that cut vanilla stays out (Tinkers armour on mobs, no bow or trident drops, no lifted bow, inert church brewing stand with its cue, temple piston breaks into nothing); done when the issue's seven checks hold.
- Agents (one game slot): [#1464](https://github.com/cybersicilian/exilecraft/issues/1464) small: town roads pave, chart and carry travelers on Via Romana in game; done when the issue's four checks are seen.
- Agents: [#1601](https://github.com/cybersicilian/exilecraft/issues/1601) medium: Exile Lantern lights window geometry by the far world's rules; done as the issue says.
- Agents: [#1613](https://github.com/cybersicilian/exilecraft/issues/1613) small (no game): sphere primitives in `GlobeMap` (`toSphere`, `arc`, `areaScale`, `stepLen`) with GlobeMapTest cases; then [#1614](https://github.com/cybersicilian/exilecraft/issues/1614) medium (one game slot): spike a density function that samples Tectonic's fields at the sphere point and report its cost; done as each issue says.
- Agents: [#1593](https://github.com/cybersicilian/exilecraft/issues/1593) small: cut the Undergarden Catalysts and portal frame from the ledger, fix the "only way into the Nether" text, regen with the pack index; done when `regen.sh --check` passes.
- Agents: [#1510](https://github.com/cybersicilian/exilecraft/issues/1510) small: Apotheosis's 23 gems become minerals (lang, makeup, Opal's XP line); then [#1509](https://github.com/cybersicilian/exilecraft/issues/1509) medium: 56 new gem kinds as data from gems.json; done when each issue's GameTests pass.
- Agents (one game slot): [#1584](https://github.com/cybersicilian/exilecraft/issues/1584) small: Exile Lens survey finds all eighteen rare dye plants in their biomes and cochineal off the prickly pear; done with screenshots or log lines.
- Agents (one game slot, Undergarden installed): [#1574](https://github.com/cybersicilian/exilecraft/issues/1574) small: run `GlobeGameTest` (exile-wilderness) and Frontier's `FoundryGameTest`, `DescentDropGameTest`, `FoundryClearingGameTest`, `PortalLockoutGameTest` for #1573-#1575, then walk Descent → Undergarden → its floor → Nether → its floor → Core → the far side; done when they pass and each crossing lands in its lantern hollow.

## Moved from HANDOFF.md Triage (2026-12-01, Exile Portals spike pass)

- Agents (rides on any full boot): [#1520](https://github.com/cybersicilian/exilecraft/issues/1520) small: Systema audit with `--log`; done when it prints 0 without a name.
- Agents: [#1447](https://github.com/cybersicilian/exilecraft/issues/1447) small: Pickpocketing's lifted-items-sell bonus; done when a GameTest sells a lifted stack for more at 99.
- Agents (one game slot): [#1448](https://github.com/cybersicilian/exilecraft/issues/1448) small: client look at the pocket view and a live lift; done with screenshots.
- Agents (one game slot): [#1506](https://github.com/cybersicilian/exilecraft/issues/1506) large: run the checks of the 103 issues commented "needs a boot" on 1 Dec; close what passes, comment what fails.
- Agents (one game slot): [#1358](https://github.com/cybersicilian/exilecraft/issues/1358) medium: boot a played save after #1360's block-state cuts and measure the live set; done when it measures under 5 GB.

## Moved from HANDOFF.md Triage (2026-12-01, Welkin pass)

- Agents (one game slot): [#1198](https://github.com/cybersicilian/exilecraft/issues/1198) medium: Exile Lens tour of a new world's Sunken Foundry and its GameTests, then the rest of the issue (halls, atrium, traps, portcullis, rosters, Lootr, deeper layers); done as the issue says.

## Moved from HANDOFF.md Triage (2026-12-01, named-geography pass)

- Agents (one game slot): [#1521](https://github.com/cybersicilian/exilecraft/issues/1521) small: run `noGuideOnFirstLogin`, then look at the Wake Hall's library and bays in a new world with the pack's mods; done when the issue's newest comment's checks are seen or have an issue each.
- Agents (one game slot): [#1038](https://github.com/cybersicilian/exilecraft/issues/1038) small: run `aTorRecordsItsSite` (exile-wilderness) and `placesNewestFirstAndNotedOnce` (exile-core), then in a new world carry a brass compass onto a region, a river and a tor: the location tag names each, the Ledger's Places lists them, a held map letters the tor; done with screenshots.
- Agents (one game slot): [#1556](https://github.com/cybersicilian/exilecraft/issues/1556) small: run `ZigguratGameTest` and climb floors 1 to 4 in a client; done when the three tests pass and the trials play as docs/ziggurat.md says.

## Moved from HANDOFF.md Triage (2026-12-01, globe pass)

- Agents: [#1403](https://github.com/cybersicilian/exilecraft/issues/1403) large: tightening, what is left of phase 2 ([#1590](https://github.com/cybersicilian/exilecraft/issues/1590) duplicate dishes and kitchen warnings, [#1591](https://github.com/cybersicilian/exilecraft/issues/1591) decor, then Store, Move, Fight and Magic), then phase 4 (#1380, [#1589](https://github.com/cybersicilian/exilecraft/issues/1589)); done per pillar as [TIGHTENING.md](docs/progression/TIGHTENING.md) says. Small: [#1528](https://github.com/cybersicilian/exilecraft/issues/1528) confirm or file the hook rows.
- Agents: [#1405](https://github.com/cybersicilian/exilecraft/issues/1405) large: finer advancements; plan in [granular-plan.md](docs/progression/acts/granular-plan.md); next the act lanes #1407 and #1408.
- Agents: [#1518](https://github.com/cybersicilian/exilecraft/issues/1518) medium: edit a wand's deck on the Arcana bench worktop (logic cards are written there with a sigil per test, #1499; compiled, not booted); then unravelling ([#1028](https://github.com/cybersicilian/exilecraft/issues/1028)).
- Agents: [#1468](https://github.com/cybersicilian/exilecraft/issues/1468) small: stumps and crates for the seven pack woods that have none; done as the issue says.

## Moved from HANDOFF.md Triage (2026-12-01)

- Human (Ian) and agents (one game slot): mod wave 1201 (Underground Bunkers, Cosy Critters, Drop the Meat, Hexalia, Create: Molten Metals; calls in `docs/progression/design-calls-mod-wave-1201-{a,b,c,d}.md`) is wired but not booted: in-world checks [#1466](https://github.com/cybersicilian/exilecraft/issues/1466), [#1460](https://github.com/cybersicilian/exilecraft/issues/1460), [#1495](https://github.com/cybersicilian/exilecraft/issues/1495), [#1496](https://github.com/cybersicilian/exilecraft/issues/1496), [#1493](https://github.com/cybersicilian/exilecraft/issues/1493); then re-index the pack and rerun `structure_loot.py --only 'underground_bunkers:*'` once the jars are in pack-run. Open calls: [#1494](https://github.com/cybersicilian/exilecraft/issues/1494) metals with no kept molten fluid (aluminium/tungsten contradiction), [#1497](https://github.com/cybersicilian/exilecraft/issues/1497) Hexalia gear as Tinkers prefabs, [#1498](https://github.com/cybersicilian/exilecraft/issues/1498) taxonomy species files. Fast Server Pings ported as `mods/fast-server-pings` (client only; in-game checks [#1467](https://github.com/cybersicilian/exilecraft/issues/1467)). Goety: Awaken cut (#1461 closed).
- Agents: [#1097](https://github.com/cybersicilian/exilecraft/issues/1097) small: the in-world vessels' held-ingredient renderer and stir verb (left from #704).
- Agents: [#277](https://github.com/cybersicilian/exilecraft/issues/277) medium: ghost icons for Oritech's charger, energy storage and fluid generator slots, then the other mods the issue lists, and a dev-client look.
- Agents: [#1450](https://github.com/cybersicilian/exilecraft/issues/1450) small: flags-only G1 A/B at low load (old flags vs the held set vs its variants), land the one that keeps medians and drops full GCs; [#1392](https://github.com/cybersicilian/exilecraft/issues/1392) medium: cache MineTorio's resource-patch plan (8-13% of worldgen).
- Agents (hold lifted 1 Dec, one game slot): [#1332](https://github.com/cybersicilian/exilecraft/issues/1332) small: measure the 30 Nov FPS pass with `tours/perf.json` (before: bd1bc15d jars, after: main) and cap Auto's Ultra by resolution; then [#1333](https://github.com/cybersicilian/exilecraft/issues/1333) medium: the remaining tick costs (Snow Under Trees, Enhanced Celestials spawns, Sable, client tickers). Supersedes #1100's measuring step.
- Agents: [#1101](https://github.com/cybersicilian/exilecraft/issues/1101) small: Exile Lantern's SHADOWS and GENERATED_DEPTH aren't Iris options; done when Candle turns shadows off.
- Agents: [#1249](https://github.com/cybersicilian/exilecraft/issues/1249) small (one game slot, rides on #632's client boot): look at the laser mirror, receiver and beam in-world; done with screenshots in the issue.
- Agents: [#1252](https://github.com/cybersicilian/exilecraft/issues/1252) small (one game slot): client look at the rebuilt energy wires and facades; done when each point in the issue is seen working or filed.
- Agents: [#1116](https://github.com/cybersicilian/exilecraft/issues/1116) medium: drive shards and echo cores, then [#1117](https://github.com/cybersicilian/exilecraft/issues/1117) FE breakers and [#1118](https://github.com/cybersicilian/exilecraft/issues/1118) geothermal vents (all from `docs/progression/design-calls-factory-games.md`); done as each issue says.
- Human (Ian): [#1342](https://github.com/cybersicilian/exilecraft/issues/1342) small: boot check of Foxfire Hollows, the glowing mushroom cave biome (42967fdd, 36d99490, 9339a982); done as the issue says.
- Agents: [#1372](https://github.com/cybersicilian/exilecraft/issues/1372) small (rides on #1251's boot): check the deepened Act 1-3 nodes fire, then mineshaft/ruin nodes; done as the issue says.
- Human (Ian): the factory-sim calls: [#1336](https://github.com/cybersicilian/exilecraft/issues/1336) MineTorio radar, poles, blueprints, magazines; [#1328](https://github.com/cybersicilian/exilecraft/issues/1328) what stops an eruption, always-midnight biter dimension; [#1271](https://github.com/cybersicilian/exilecraft/issues/1271) miner drain, rates, deposit rarity.
- Human (testing hold): [#1273](https://github.com/cybersicilian/exilecraft/issues/1273) runs the engine tests and checks written during the hold (adapters, nodes, biters); [#1225](https://github.com/cybersicilian/exilecraft/issues/1225) the first dev-client look. #1141, #1144, #1146, #1271, [#1327](https://github.com/cybersicilian/exilecraft/issues/1327) (biter horror) and [#1335](https://github.com/cybersicilian/exilecraft/issues/1335) (MineTorio defence and bots) close on that run.
- Agents: [#1122](https://github.com/cybersicilian/exilecraft/issues/1122) medium: elements by flame (flame test, element firsts, Chart fill-in, brew-map fog) on the lab built in #1120; done as the issue says.
- Human (Ian): run the sweep's unrun GameTests, listed with their flags in [sweep-1130-for-ian.md](docs/handoff/sweep-1130-for-ian.md) (#1169, #1115, #744, #1239, #1240, #1150-#1153, #1130, #1166, #1127, #1155, #1291, #1172, #1165, #1171, #1295 and more); each issue closes when its tests pass. The same file lists the calls with no default (#1278, #1274, #1280, #1285).
- Agents: [#1310](https://github.com/cybersicilian/exilecraft/issues/1310) medium: keystone herbs' worldgen (one biome tag per herb, placed features), their sprites, ledger rows, then the roster swap to the `_bloom` items; plan on the issue.
- Agents: [#1187](https://github.com/cybersicilian/exilecraft/issues/1187), [#1188](https://github.com/cybersicilian/exilecraft/issues/1188) medium: the carpenter's shop and textile room on the apothecary's pattern (findings on each issue); [#1185](https://github.com/cybersicilian/exilecraft/issues/1185) and [#1186](https://github.com/cybersicilian/exilecraft/issues/1186) wait on Ian's calls in sweep-1130-for-ian.md.
- Agents: [#1281](https://github.com/cybersicilian/exilecraft/issues/1281) medium: faction envoys (a friendly town gets a resident with a shop), then [#1283](https://github.com/cybersicilian/exilecraft/issues/1283) the kobold delver and [#1282](https://github.com/cybersicilian/exilecraft/issues/1282) recruits; standing itself (#1239) is built.
- Agents (one game slot, hold lifted): [#1297](https://github.com/cybersicilian/exilecraft/issues/1297) medium: finish the cut-id keep list (uncommitted in `~/Documents/Projects/fg27-build/fps-tour`), boot until the pack loads with pruning on, then restore `enabled` (Ian's call: all 120, #1231; then #1269). Pruning is off on main until then.
- Agents: [#1323](https://github.com/cybersicilian/exilecraft/issues/1323) small (one game slot): client look at the Wake Hall's Specimen Glass and Reckoning Board; done when the four checks in the issue are seen.
- Human (Ian): [#547](https://github.com/cybersicilian/exilecraft/issues/547) medium: adjust the perk-tree draft (docs/progression/perk-trees-30.md); done when the skills tab has 30 skills and no banner.
- Agents: [#1388](https://github.com/cybersicilian/exilecraft/issues/1388) small: the recipes still blocked by cut inputs; done when `check_holes` lists none of them. Then [#1387](https://github.com/cybersicilian/exilecraft/issues/1387), [#1386](https://github.com/cybersicilian/exilecraft/issues/1386) and [#1398](https://github.com/cybersicilian/exilecraft/issues/1398) as each says.
- Agents: [#1389](https://github.com/cybersicilian/exilecraft/issues/1389) medium: the Act 2 and 6 valleys and the Act 5 boss crowd (pacing moves listed); [#1385](https://github.com/cybersicilian/exilecraft/issues/1385) medium: late-tech tiers; [#1390](https://github.com/cybersicilian/exilecraft/issues/1390) problems short of roads.
- Human (Ian): [#1391](https://github.com/cybersicilian/exilecraft/issues/1391) and the 2026-12-01 audit's calls (HV wires, machine-upgrade system, emeralds in treasure, chicken boxes, magnets, source gem, rose gold, duratium).
- Agents: [#1251](https://github.com/cybersicilian/exilecraft/issues/1251) small (one game slot): progression on advancements in game (filter counts, Better Advancements, toast and sounds, act card, Twilight and Aether locks, the new tab grounds); done when each is ticked in BOOT-TEST.md.
- Agents: [#1092](https://github.com/cybersicilian/exilecraft/issues/1092) and [#1093](https://github.com/cybersicilian/exilecraft/issues/1093) medium: pacing (owned by the `claude/pacing-2` session when it is live); [#1380](https://github.com/cybersicilian/exilecraft/issues/1380) large: new content for the thin Acts 7, 9 and 10 (moves can't fill them after the 1 Dec smoothing); [#1381](https://github.com/cybersicilian/exilecraft/issues/1381) small: Rustic Delight pepper colours merge call.
- Agents: [#1453](https://github.com/cybersicilian/exilecraft/issues/1453) small: the Celestisynth port is on main at `mods/celestisynth` (boots, 4 GameTests pass; [FORK.md](mods/celestisynth/FORK.md)); left: a dev-client look at the weapons' skills, client mixins and world features. Ian asks the author (aqupalooza) in parallel. Then [#1454](https://github.com/cybersicilian/exilecraft/issues/1454) its weapons as Tinkers prefabs, [#1455](https://github.com/cybersicilian/exilecraft/issues/1455) its world features, [#1456](https://github.com/cybersicilian/exilecraft/issues/1456) its animations as Better Combat finishers. Techniques landed ([#1457](https://github.com/cybersicilian/exilecraft/issues/1457), [docs/techniques.md](docs/techniques.md)): `Techniques.play` with timed marks; the javelin throw releases on its mark; prefab plans take a `technique` for #1454. Next consumers: the sling, parry, stealth strike, taunt, lunge. Plan in [docs/progression/families/celestial.md](docs/progression/families/celestial.md); licence note there.

## Moved from HANDOFF.md Triage (2026-11-30)

- Agents: [#663](https://github.com/cybersicilian/exilecraft/issues/663) small: Iron's reports Firebolt as evocation on the dev server; done when a GameTest asserts fire.
- Agents: #480 medium (client): boot with WS&T, tour each storm, spark-profile one; done when the boot test passes and particle rates are set.
- Agents: [#499](https://github.com/cybersicilian/exilecraft/issues/499) small (dev client, then Ian): look pass on the `wayside` tour, tune spacing and loot; done when the shots pass and docs/worldgen.md records the tuning.
- Agents: [#476](https://github.com/cybersicilian/exilecraft/issues/476) small (dev client): first look at the Wake biomes (`-PlensTour=wake`) and the Boundary Seas past the land's edge; done when the issue's boxes are ticked.
- Agents: [#581](https://github.com/cybersicilian/exilecraft/issues/581) medium: Let's Do biomes into the rings through Biolith, trees against Dynamic Trees; done when each biome has a ring or is off and a fresh world generates cleanly. Then [#584](https://github.com/cybersicilian/exilecraft/issues/584), [#583](https://github.com/cybersicilian/exilecraft/issues/583).
- Agents: [#599](https://github.com/cybersicilian/exilecraft/issues/599) large: every Aves species lays into Incubation's nests through a taxonomy-driven `EggLayer`, with 19 new eggs; done when a GameTest shows a non-chicken bird filling a nest and hatching.
- Agents: [#574](https://github.com/cybersicilian/exilecraft/issues/574) small: Alex's Caves is wired (loot by cave act, gear cut, hazmat a hook, no craters); left are boss bands in docs/bosses and Systema names in tools/bestiary; done when both are in and `gen_systema.py --check` passes.
- Agents: [#573](https://github.com/cybersicilian/exilecraft/issues/573) medium (dev client, after #632): Trek trial (villages off, loot held to the acts); done when the keep, trim or cut verdict is in ROSTER.md and docs/worldgen.md.
- Agents: [#615](https://github.com/cybersicilian/exilecraft/issues/615) medium: looks pass follow-ups (Every Compat and Let's Do woods into `looks.json`, oak looks refused, a bench check in game); done when its boxes are ticked.
- Agents: [#644](https://github.com/cybersicilian/exilecraft/issues/644) small: fauna wave 3 leftovers (Spectralibur chamber hook, limpet ores call, older mods' loot swaps, fracture page); done when each is fixed or ruled in fauna.md.
- Agents: [#642](https://github.com/cybersicilian/exilecraft/issues/642) medium (dev client): Legendary Monsters' Lens ring tour, party-size scaling hook, block-breaking call, merge checks; done when the tour is made and each item is fixed, hooked or ruled.
- Agents: [#731](https://github.com/cybersicilian/exilecraft/issues/731) large: the Valkyrie Queen's Tilt and Core's `ParryWindow` (docs/bosses/aether-side-bosses.md), first of the Aether reworks; done when the fight runs as planned and `ParryWindow` has a GameTest.
- Agents: [#671](https://github.com/cybersicilian/exilecraft/issues/671) medium: Core writes monster levels at spawn from dimension and structure bands; done when a silver-dungeon mob is 45-55.
- Agents: [#697](https://github.com/cybersicilian/exilecraft/issues/697) small (needs the jars, a download Ian approves): install the 15 manifest jars installed nowhere (Goety, Decocraft, Fruits Delight, Superb Warfare, wave 1129d…), rebuild the index, re-run `regen.sh` without `REGEN_ALLOW_MISSING`, fold Superb Warfare's removals, judge the tag audit's `new-material` lines; done when `regen.sh --check` passes on a full index.
- Agents: [#906](https://github.com/cybersicilian/exilecraft/issues/906) medium, after #13: trade chapters in Leads (`kind: trade`, lead `act`), then the data in docs/leads-plot.md (#260); done when a trade chapter writes in and shows after the act chapters.
- Agents: [#1048](https://github.com/cybersicilian/exilecraft/issues/1048) medium: Exile Command's volley (F) and shield-wall (B) orders from Villager Recruits; done when `RtsGameTest` shows a volley landing with no mob, a wall blocking arrows, and an off-land volley refused. Then [#1049](https://github.com/cybersicilian/exilecraft/issues/1049) (squads with upkeep), which needs no game slot until its GameTest.
- Agents: [#1052](https://github.com/cybersicilian/exilecraft/issues/1052) small: rerun `gen_slots.py` (ten mods' per-kind slots still on the player); done when `--check` passes and each override is looked at.
- Agents: [#1053](https://github.com/cybersicilian/exilecraft/issues/1053) small: one melon juice fluid (ours or Delightful Creators'); done when `gen_beverages.py --scan` needs no hand edit.

## Moved from HANDOFF.md Triage (2026-11-29)

Agents:
- #77 then #78, #82, #83, #85, #87 (review and merge, Ian): the Exile Core slices; done when merged and a dev client plays each system once.
The rest of the agents' backlog: [docs/handoff/triage-backlog.md](docs/handoff/triage-backlog.md).

Human (Ian):
- #3 small: make the Prism instance and register it in Modlab.
- #9 medium: Frontier's client playtest (seven checks listed on the issue; needs the Mac's client).
- #179 small (needs the client slot free): boot a separate client test instance to a singleplayer world with every mod and exile_compat; add BOOT_CLIENT=1 to boot-test.sh; done when BOOT-TEST.md records it.
- #178 medium: restore the Immersive Portals and Sable hooks a later overwrite discards (ChunkMap.getPlayers first); done when each is patched or recorded harmless.
- #150 small: play-test Immersive Portals with Sable ships and Create contraptions in the first-look client (exile_compat, Immersive Portals and the spark config in the instance); done when each check in the issue is noted in BOOT-TEST.md.
- #89 small: review the Magic tab (one magic system on Iron's Spells, foci, constructs, accessories).
- #58 small: review the flora, fauna and food draft.
- #63 small: review the Alchemy tab (roster, cauldron map, Alchemy as its own skill; flask and draught properties now verbs).

Agents: #478 medium (gun turret): `claude/gunsmithing` merged on 29 Nov, so it is unblocked.

**Agents can pick up:**
1. [#243](https://github.com/cybersicilian/exilecraft/issues/243) — small — land the arrival GameTest from its patch on `user/Ian`, guard Core's `ledger_hud` login payload for mock players, and fix the stale resident docs. Done when `:exile-frontier:runGameTestServer` passes with the mock player.
2. [#1](https://github.com/cybersicilian/exilecraft/issues/1) — medium — establish Java 25, locate or install Minecraft, register Modlab, build and run the client.

**Needs a human:**

# Triage backlog (agents)

Moved out of HANDOFF.md's Triage on 2026-11-29 (size limit); HANDOFF.md keeps the next handful. Each line is also in Open work.

- Agents: [#452](https://github.com/cybersicilian/exilecraft/issues/452) small (client): first look at townsfolk and merchants in a world with a village (conversion, day and beds, guards, merchant circuits and trades); done when every box on the issue is ticked or split off.
- Agents: [#425](https://github.com/cybersicilian/exilecraft/issues/425) small: the full-manifest client crashes entering any world (Immersive Portals 6.0.7 vs Sodium 0.8.13); blocks every client check below. Done when a full-manifest client enters a singleplayer world and the roster row says which way it went.
- Agents: [#443](https://github.com/cybersicilian/exilecraft/issues/443) medium (client): finish the 8 GB memory budget (fresh-terrain flight, an e4mc host with friends, a client on a server); done when `docs/memory-budget.md` has all three rows with 2 GB free or a lever applied.
- Agents: [#426](https://github.com/cybersicilian/exilecraft/issues/426) small: what is left of the wild and hostile mods (lore lines, hunt banners, client and spawn check, including a first look at the new vanity slots and banner cloaks). Done when every box on the issue is ticked or split off.
- Agents: #477 small (pack run): fire control on a real CBC mount; done when it kills a hostile for every facing.
- Human (Ian): [#502](https://github.com/cybersicilian/exilecraft/issues/502) small: trade at a wandering trader with the shop's counter (sell, barter, ctrl-click, market goods in gold) and call the controls and the 0.6 traveller's cut; done when his changes are in.
- Human (Ian): #479 small: ammo store and turret art; done when approved.
- Human (Ian): [#533](https://github.com/cybersicilian/exilecraft/issues/533) and [#451](https://github.com/cybersicilian/exilecraft/issues/451) small: verdicts on the Acts 5-11 plot, mechanics and story, and the late-game mod wave; done when every call and row has a verdict.
- Human (Ian): [#473](https://github.com/cybersicilian/exilecraft/issues/473) small: verdicts on the SevTech wave (4 staging ideas, 6 mods); decide the shared act first (#262). Done when every row has a verdict.
- Human (Ian): [#475](https://github.com/cybersicilian/exilecraft/issues/475) small: step 1 (dry fields) is built; go-ahead on step 2 (cistern, dew cairn, wells), then it is an agents' medium.
- Human (Ian): [#423](https://github.com/cybersicilian/exilecraft/issues/423) small: invasion and Command Post calls (more invasions per rung, who moves in after a victory, post recipe, act, height, art); done when each is answered in the design document.
- Agents: [#234](https://github.com/cybersicilian/exilecraft/issues/234) small (needs the client slot free): launch the pack client once, run `keybinds.py --report <instance>/logs/exile-keys.tsv`, fix any CLASH, and try the checks on #234 (R with and without a chisel, falling, a Create seat); done when the report shows no pair outside the shared keys and each check passes.
- Agents: [#736](https://github.com/cybersicilian/exilecraft/issues/736) medium: Spellcraft's wands and staves as Exile Tinkers tools (parts' stats into `Vessel.Stats`, burn, staff charge, the Arcana bench, found wands), replacing the test wand of #552; done when a Tinkers wand plays its deck with its parts' stats and the test wand is gone from survival.
- Agents: #406 small (client): energy wire checks; done when each passes.
- Agents: [#460](https://github.com/cybersicilian/exilecraft/issues/460) small (client): ammo and bullet slot checks (slots and icons, Tinkers bow and crossbow, Iron's Arms and Gunsmithing reloads once the guns merge, pickups with a full bag, growth after a relog); Ian has two calls on it. Done when every box is ticked.
- Agents: [#405](https://github.com/cybersicilian/exilecraft/issues/405) small: boot the pack server, tag any `unsorted` row in `logs/exile-power.tsv`, then the client checks on the issue; done when every box is ticked or split off.
- Agents: #297 medium — check the new Foundry, forge and redwood art in a client beside vanilla (and Chipped bench conversion), then draw the remaining blocks (Act 0, coin piles, #250) with `tools/textures/designs.py`; done when every block texture is a design and passes in game.
- Agents: #228 medium — compile and playtest roped stockpiles (posts, rope cost, piles of 8, live height, slate/floor, the view, old stakes converting); done when it passes or each gap has an issue.
- Agents: #226 medium — ghost icons for third-party filtered slots (Tinkers' stations; Oritech after #8) through `GhostIcons.register`.
- Agents: [#131](https://github.com/cybersicilian/exilecraft/issues/131) large: settlements rework, now steadings, hamlets and hubs (Ian 2026-11-29: primitive, post-collapse holdouts with a few naturally growing hubs; `docs/worldgen.md` "Settlement pattern"); done when a fresh world has all three sizes per ring, named, pathed to hubs, registered by Commons. Then [#469](https://github.com/cybersicilian/exilecraft/issues/469) medium: hubs grow by the builder repairing derelicts, then building on plots; done when its game test passes.
- Agents: [#449](https://github.com/cybersicilian/exilecraft/issues/449) medium: start the industrial weave ([#447](https://github.com/cybersicilian/exilecraft/issues/447)) with its shell rule in `libs/exile-rules` (ports by role, heat rung) and port cores on the Oritech foundry; done when an item-out port feeds only products to a Create belt and the rule has tests.
- #81 large: wiring follow-ups (Create/AE2/Oritech first-run mixins, Resonance bridge, placed-block XP); done when each item is wired or decided.
- #84 medium: food follow-ups (stack merging in containers, storage aging, body links).
- #86 large: alchemy follow-ups (effect consumers, chemistry fluids and salts, node tuning).
- #80 medium: body follow-ups (First Aid pack config, callers).
- #79 small (human, server host and key): one budget and contest re-asks done (2fa4509f); run `JevLiveCheck` on the server host; done when it prints PASS.
- #5 large: Exile Core first slice (compiles and loads at 3694b4f; needs an in-game check); done when skill XP rises with the meal x home multiplier in a dev world.
- #4 medium: first wave of mods in `pack/`; done when the exported .mrpack launches.
- #6 large (review and merge, Ian): Exile Tinkers first slice, draft PR from claude/exile-tinkers-slice-1; done when merged and a dev client finds an affixed Tinkers tool with its rarity modifier and a socket.
- #146 medium: bridge sync hooks and a game test (rarity and sockets); done when the test is green.
- #145 large: remove vanilla and other mods' gear per the gear rule; done when the pack test finds none.
- #141 large: the forging step (heat, shape, quench, temper); done when a steel head is forged in a dev world.
- #7 medium: the ore data pack (claimed by the world generation thread; table and vanilla rows done); done when vanilla and mod ores are placed only by it.
- World generation, looks first: build exile-wilderness, re-run the Exile Lens `survey` and `redwoods` tours on the Mac and judge them (#71), then #40 (configs), #42 (centre), #44 (villages), #43 (ruins), #45 (lore books), #41 (Nether).
- #19 large: Exile Core combat skills, Agility, bestiary, map, body, implants.
- #20 large: Exile Core crafting overhaul (stations, menu, craft from nearby).
- #8 large: Oritech fork as the multiblock tier. First pass is on `main` (24f62b77): ingredient counts (4 + 4 netherite), J/W units, cables carry any FE, ore chain names. The recipe cuts live in `user/Ian`'s progression data pack. Next: #267 small (bring the fork to `user/Ian` and drop the netherite stub; done when EMI shows 4 + 4 and the foundry crafts it), #266 medium (Roast step, about 2.5 per ore), #268 large (retexture).
- #54 large: bees and genetics (one genome in exile-rules, Complicated Bees fork); done when two bee species cross with Ledger odds the tests verify.
- #90: the manifest, audit and fill tool landed (2026-12-02) and the audit is green; the content gaps are #1826 to #1833 (each medium to large, done when `check.py --strict` lists none of its members).
- #59 medium: split the Abiotic Factor verdicts into owner-mod work (bench attachments into #20, research into #22, hazards, raids).
- #52 large: materials as data (one table, one alloy recipe set, heat ladder, processing chain); done when the pack test finds no material without a row and no alloy with two recipes.
- #24 medium: playtest Exile Commons' first slice in a server (build and 25 tests already green on the Mac); done when the checks in the issue pass.
- #27 large: wire Commons to Core's room scanner, stockpiles and judge (after #5, #16).
- #68 small: regenerate the Compendium once the skill-tree rework and cryopod intro are in the doc; done when the published book matches the doc.
- #69 medium: draw the 5 embedded diagrams as Compendium plates.
- #13 large, #53 large, #55 large: the rest of Frontier's first wave and the two new boss pairs (Thrummother; Ooze Regent and Gleam Consort); each new mob needs a bestiary page (`docs/bestiary.md`). #14 medium: art for the Ring, Keeper and town folk, plus bestiary sketches. Sequenced after the visual pass.

## Moved from HANDOFF.md triage (2026-11-29)

- Agents: [#321](https://github.com/cybersicilian/exilecraft/issues/321) medium: deep mine (canary cage, Davy lamp, firedamp as a pollution species sampled at mine time, timber props); done when its GameTest passes.
- Agents: #286 medium — clay forming controls that can't misfire (no accidental form change, backward cycle, layer N of M).
- Agents: #215 small — compile `claude/act0-animations` on the Mac, confirm the bow drill enum extension loads and tune the Act 0 animations with two clients.
- Agents: #229 small — compile `claude/campfire-stages`, confirm CampfireStageMixin and CampfireSmokeMixin apply, and walk a fire through all seven stages in a client; done when each stage reads at a glance.
- Agents: #221 small — compile `claude/fuel-energy` on the Mac and play the kiln fill, campfire burn-down and hammerstone wear once each; done when its boxes are ticked.
- Agents: #164 medium — playtest Act 0 by hand in a dev world (runtime mixins, the full loose-stone-to-copper-pick path, sounds); done when each check passes or has a fix issue.
- Agents: #165 medium — ledger rows and station data for the ~80 new Act 0 ids, drop part builder references in Core's gear data, the station-coverage test.
- Agents: #168 medium — by-hand follow-ups (obsidian shard, chert, grid binding, charcoal heat, native copper and malachite nuggets in the ore table, roof shingles, hint ids).
- Agents: #167 medium, #169 medium, #166 small, #170 small — Act 0 storage, food, wood completion and stump follow-ups.
- Agents: [#26](https://github.com/cybersicilian/exilecraft/issues/26) large — integrate the other branch's townsperson with a physical market counter, coin/change, service gates and the single Ledger's refusal objectives; test player trades and factory automation in a world.
- Agents: [#28](https://github.com/cybersicilian/exilecraft/issues/28) medium — playtest Charter, town hall and datapack reload; replace placeholder assets/recipes and verify the item act/input/output requirements.
- #57 medium: compile the third-draft skills rework (branch claude/project-thread-t54dpi) on the Mac, then write the hooks it leaves open: table-effect gameplay (steady_hands, green_thumb, taut_line, warm_belly, sure_foot, keen_nose), flask combat verbs (fury, steadfast, fletch, heft), perk verbs, feat verbs, and XP sources for Channeling, Summoning and Tailoring; done when it compiles and each hook has an issue or lands.
- #16 large: Exile Core world systems. Done: XP HUD hidden, carried inventory on the backpack, mob-loot and breeding limits (GameTests pass). Left: the multiblock framework plus storehouse, and pollution plus garbage (API for Commons); done when each has a passing GameTest and its numbers in data.
- Agents: #217 small — purse and Resonance on the Ledger's Self page, once #206 merges and a Resonance pool exists.
- Agents: #209 small — check the one-handle merge in a dev client (slots, EMI, smeltery); Ian decides whether broad axe, sledge hammer, warhammer and spear take 2 handles.
- Agents: #288 small — in a dev world melt 2 raw copper and pour a pick head; fix the `#c:molten_copper` tag match if it fails (Act 0 can't make copper otherwise).
- Agents: [#397](https://github.com/cybersicilian/exilecraft/issues/397) small: index the Cosmonautics and Aeronautics jars and add a CelesTech-to-rockets part hand-off; done when `check_weave.py` has no UNINDEXED line.
- Agents: [#337](https://github.com/cybersicilian/exilecraft/issues/337) small: Horseman, with its whistle gated by Herder's Training perk; done when it boots and the gate is in place.
- Agents: [#338](https://github.com/cybersicilian/exilecraft/issues/338) small: Create Horse Power; settle its hard JEI dependency (the pack uses EMI) first; done when it boots and ROSTER.md records the JEI call.


## Moved from HANDOFF.md Triage (2026-11-29, second pass)

- In flight (fan-out sessions, 2026-11-29, one worktree each): [#308](https://github.com/cybersicilian/exilecraft/issues/308) (the blocker: main fails at datapack load), #298, #299, #320, #322, #323/#324, #332, #327/#328. Review their PRs, #308 first; #298, #299, #320 and #323 stack on `claude/inspiration-mods`.
- Agents: [#370](https://github.com/cybersicilian/exilecraft/issues/370) small: continence client check and rate tuning; done when each check passes or has a fix.
- Agents: [#314](https://github.com/cybersicilian/exilecraft/issues/314) small: Bok's Butterflies is pinned and wired; in a dev world catch a butterfly, jar it in a Supplementaries jar (stays animated?) and check the room scanner counts jar and bottle as decor.
- Agents: [#315](https://github.com/cybersicilian/exilecraft/issues/315) medium: mineral specimens from one data table; done when its GameTest drops one and the scanner counts it.
- Agents: [#335](https://github.com/cybersicilian/exilecraft/issues/335) medium: AstikorCarts Redux as the Act 1 cart (supply cart as nearby storage, plow trains Farming); done when it boots and the cart's GameTest passes.
- Agents: [#319](https://github.com/cybersicilian/exilecraft/issues/319) small: put the four accepted mount rows (all yes, Ian 2026-11-29) in the design document.
- Human (Ian): [#404](https://github.com/cybersicilian/exilecraft/issues/404) small: settle material-role calls C1-C10 in `docs/progression/material-roles.md` (each has a recommendation; C10 is recipe ingredients); then agents put the chosen verbs on the Exile Tinkers rows (#6 hook 2) and move the C10 recipes. Done when every row is ok, restated or resolved.
- Human (Ian): [#274](https://github.com/cybersicilian/exilecraft/issues/274) small: give a verdict on each row of the inspiration wave (shortlist first); done when the accepted rows are in the design document and each has an issue.
- Human (Ian): #219 small — play the Ledger (J, or the book button on the inventory), the HUD gain ticker and the nearby-storage sheet once; done when each works or has a fix issue.
- Agents: [#395](https://github.com/cybersicilian/exilecraft/issues/395) small, after #308 merges: boot-test and craft the industry-weave keystones (core 1, coil, motor, inscriber, structure assembler); done when the boot log is clean, EMI shows one route each and `check_weave.py` passes.
- Human (Ian): [#396](https://github.com/cybersicilian/exilecraft/issues/396) small: three industry-weave calls (Oritech at Act 7 or 3-4, crushed ore into Oritech, the weave rule in the design document); done when the design document and the ledger agree.
- Agents: [#508](https://github.com/cybersicilian/exilecraft/issues/508) small: Core's GameTest server crashes at start without Weather 2 (`Weather2GameTest`'s `@GameTestHolder`); done when it runs every test without Weather 2.
- Agents: [#509](https://github.com/cybersicilian/exilecraft/issues/509) small: restore Ars' Source costs now that pipes fill jars (#384 landed), and check the rituals run on a piped jar; done when the costs are back and the sanctuary ritual runs in a pack run.
- Agents: [#383](https://github.com/cybersicilian/exilecraft/issues/383) medium: Resonance Bridge body bar (Ars mana, Botania mana items and Neo Vitae sigils on Iron's pool); done when each lowers Iron's bar in a GameTest and the stand-in rows are cut.
- Human (Ian): [#368](https://github.com/cybersicilian/exilecraft/issues/368) small: rule on the magic pass's design changes (`docs/progression/magic-by-act.md`). Done when the Magic and Design tabs match.
- Human (Ian): #170 small — two calls: remove the vanilla crafting table outright or keep it as an ingredient; fire bricks and terracotta in the pit kiln instead of the furnace.

- Agents: [#441](https://github.com/cybersicilian/exilecraft/issues/441) small (client): first look at the kill cam (`../../gradlew runClient -PlensTour=killcam -PlensMods=exile-core` in `mods/exile-lens`, then real kills in the pack client with Sodium and Iris) and tune its points with Ian; done when every box on the issue is ticked.
- Agents: [#421](https://github.com/cybersicilian/exilecraft/issues/421) small (client): play the Hollowed Muster in a dev client (herald, bar, sides, breachers, townspeople targeted) and tune chance and wave sizes; done when every box on the issue is ticked or has a fix.
- Agents: [#422](https://github.com/cybersicilian/exilecraft/issues/422) medium (client): by hand in a dev client: live pan, turn, zoom and orders in the bird's-eye view, Sodium and Iris with the fog; done when every box on the issue is ticked or has a fix.


## Additional triage entries (2026-11-29)

- Agents: [#234](https://github.com/cybersicilian/exilecraft/issues/234) small (needs the client slot free): launch the pack client once, run `keybinds.py --report <instance>/logs/exile-keys.tsv`, fix any CLASH, and try the checks on #234 (R with and without a chisel, falling, a Create seat); done when the report shows no pair outside the shared keys and each check passes.
- Agents: #406 small (client): energy wire checks; done when each passes.
- Agents: [#737](https://github.com/cybersicilian/exilecraft/issues/737) medium: where Spellcraft's cards come from (deck cards by act in loot and the Scribe, named cards at the inscription table, charge refills); done when a survival player gets a Twin card and a named card and refills a spent one.
- Agents: [#460](https://github.com/cybersicilian/exilecraft/issues/460) small (client): ammo and bullet slot checks (slots and icons, Tinkers bow and crossbow, Iron's Arms and Gunsmithing reloads once the guns merge, pickups with a full bag, growth after a relog); Ian has two calls on it. Done when every box is ticked.
- Agents: [#405](https://github.com/cybersicilian/exilecraft/issues/405) small: boot the pack server, tag any `unsorted` row in `logs/exile-power.tsv`, then the client checks on the issue; done when every box is ticked or split off.
- Agents: [#613](https://github.com/cybersicilian/exilecraft/issues/613) small (dev client): fit Enhanced Celestials' blood and harvest moons against invasions (#422), crops and the action bar (#518); done when the issue's boxes are ticked.
- Agents: [#640](https://github.com/cybersicilian/exilecraft/issues/640) medium: Exile Core merchant hook, other mods' emerald trades become coins (the quackling first); done when a GameTest turns an emerald offer into coins.

## Moved from HANDOFF.md Triage (2026-11-29, third pass)

- Agents: [#591](https://github.com/cybersicilian/exilecraft/issues/591) medium: an Exile Commons hook that turns Ribbit merchants' hard-coded amethyst trades into coin trades and drops their enchanted-gear trades; done when a GameTest shows a Ribbit's offers in coins.
- Agents: [#662](https://github.com/cybersicilian/exilecraft/issues/662) small: food-table rows for Expanded Delight and Kaleidoscope, one peanut, one cinnamon; done when both food files exist and the checks pass.
- Agents: [#560](https://github.com/cybersicilian/exilecraft/issues/560) medium: boss primitives, starting with a multipart-hitbox spike on the Tolling Ring after `claude/frontier-art-14` merges; done when a GameTest matches hitboxes to bones and the built four run on the shared core unchanged.
- Agents: [#520](https://github.com/cybersicilian/exilecraft/issues/520) medium (dev client): drawing maps by skill (per-pixel detail, Core `SurveyRules` over IMC), the atlas screen, merging maps at a cartography table; done when the issue's Done-when holds.
- Agents: [#610](https://github.com/cybersicilian/exilecraft/issues/610) small (at the #632 boot): Superb Warfare (docs/warfare.md) in a world: config holds, ores and chest loot gone, the CIWS shoots fireballs down and spares IFF carriers and townsfolk; done when the issue's points are shown and the numbers set in data.
- Agents: [#609](https://github.com/cybersicilian/exilecraft/issues/609) large: Superb Warfare's perks as gun modifiers at the vise (Exile Tinkers; the mapping is in docs/warfare.md); done when each new modifier seats on both gun mods with a GameTest.
- Agents: [#666](https://github.com/cybersicilian/exilecraft/issues/666) small (needs the content index): regenerate and check Abridged, Barbeque's, Crabber's and Dusty (build.py, gen_looks, matrix, merges, holes); done when they run clean and the outputs are committed.
- Agents: [#646](https://github.com/cybersicilian/exilecraft/issues/646) medium: Goety's crafting rituals onto Ars' apparatus (generator rewrite); done when every kept `goety:craft` ritual is an apparatus recipe or listed as staying, and `check_datapacks.py` is clean.
- Agents: [#645](https://github.com/cybersicilian/exilecraft/issues/645) medium: Resonance Bridge adapter for Goety's soul energy; done when foci and rituals draw on the body bar and the Totem of Souls is cut.
- Agents: [#669](https://github.com/cybersicilian/exilecraft/issues/669) medium: the lich form in Exile Core (no bodily needs, multiplier from the home alone); done when the rules test and each need's tick cover a lich.
- Agents: [#670](https://github.com/cybersicilian/exilecraft/issues/670) small: Jump Over Fences' hop gated by Agility; done when a test shows the hop below and at the level.

Agents:
- #77 then #78, #82, #83, #85, #87 (review and merge, Ian): the Exile Core slices; done when merged and a dev client plays each system once.

Human (Ian):
Moved 2026-11-29 15:50 (size limit):

- Human (Ian): [#473](https://github.com/cybersicilian/exilecraft/issues/473) small: verdicts on the SevTech wave (4 staging ideas, 6 mods); decide the shared act first (#262). Done when every row has a verdict.
- Human (Ian): [#423](https://github.com/cybersicilian/exilecraft/issues/423) small: invasion and Command Post calls (more invasions per rung, who moves in after a victory, post recipe, act, height, art); done when each is answered in the design document.
- Agents: [#234](https://github.com/cybersicilian/exilecraft/issues/234) small (needs the client slot free): launch the pack client once, run `keybinds.py --report <instance>/logs/exile-keys.tsv`, fix any CLASH, and try the checks on #234 (R with and without a chisel, falling, a Create seat); done when the report shows no pair outside the shared keys and each check passes.
- Agents: [#528](https://github.com/cybersicilian/exilecraft/issues/528) medium: Spellcraft's Core slices (Ian said yes 2026-11-29; slice 1, the ten damage glyphs, is on main). Next: finish Core's `spellcraft/` from `wip/spellcraft-528` (GlyphSchools, StainTicks, ArsSpellcraft, IronsSpellcraft), then concentration and dual-cast GameTests, fallen stars, loot and words; done when each slice's box on #528 is ticked.
Human (Ian), older:
- #3 small: make the Prism instance and register it in Modlab.
- #9 medium: Frontier's client playtest (seven checks listed on the issue; needs the Mac's client).
- #179 small (needs the client slot free): boot a separate client test instance to a singleplayer world with every mod and exile_compat; add BOOT_CLIENT=1 to boot-test.sh; done when BOOT-TEST.md records it.
- #178 medium: restore the Immersive Portals and Sable hooks a later overwrite discards (ChunkMap.getPlayers first); done when each is patched or recorded harmless.
- #150 small: play-test Immersive Portals with Sable ships and Create contraptions in the first-look client (exile_compat, Immersive Portals and the spark config in the instance); done when each check in the issue is noted in BOOT-TEST.md.
- #89 small: review the Magic tab (one magic system on Iron's Spells, foci, constructs, accessories).
- #58 small: review the flora, fauna and food draft.
- #63 small: review the Alchemy tab (roster, cauldron map, Alchemy as its own skill; flask and draught properties now verbs).

**Agents can pick up:**
1. [#243](https://github.com/cybersicilian/exilecraft/issues/243) — small — land the arrival GameTest from its patch on `user/Ian`, guard Core's `ledger_hud` login payload for mock players, and fix the stale resident docs. Done when `:exile-frontier:runGameTestServer` passes with the mock player.
2. [#1](https://github.com/cybersicilian/exilecraft/issues/1) — medium — establish Java 25, locate or install Minecraft, register Modlab, build and run the client.

## Moved from HANDOFF.md Triage (2026-11-30 night)

- Agents: [#1319](https://github.com/cybersicilian/exilecraft/issues/1319) small: stop Seamless Loading Screen crashing on world leave; done when leaving a world in a client doesn't crash. [#1320](https://github.com/cybersicilian/exilecraft/issues/1320) small: keep armour and heads out of `exile_tinkers:accessory` and cover every rarity it rolls; done when a 10-min idle logs no AffixLootRule errors. [#1317](https://github.com/cybersicilian/exilecraft/issues/1317) medium: world generation keeps up with fast flight.
- Human (Ian): [#1264](https://github.com/cybersicilian/exilecraft/issues/1264) small: Every Compat's Handcrafted furniture for every wood (287K states) or a short list.
- Agents: [#1263](https://github.com/cybersicilian/exilecraft/issues/1263) small: measure the heap with one recipe index (EMI is out); done when the histogram is in docs/memory-budget.md.
- Agents: [#1266](https://github.com/cybersicilian/exilecraft/issues/1266) medium: the skill passives still waiting on systems (Arcana resonance and crystals, machine speed, survey radius, tailoring quality); wire each when its system exists, or rewrite it as a verb.

## Moved from HANDOFF.md Triage (2026-12-02)

- Human (Ian): [#1611](https://github.com/cybersicilian/exilecraft/issues/1611) small: crossings with shaders on: an Iris mixin that keeps the globe's pipelines (VRAM), or accept a ~2-4 s freeze.
- Human (Ian): [#1522](https://github.com/cybersicilian/exilecraft/issues/1522) small: look at the redrawn Specimen Glass (verdigris reliquary on a deepslate plinth) and Reckoning Board (deepslate dial, ten studs) in a client.
- Human (Ian): [#1308](https://github.com/cybersicilian/exilecraft/issues/1308) small: playtest look at the Twilight Forest with Dynamic Trees (structures, dark forest canopy).
- Agents (one game slot): [#1736](https://github.com/cybersicilian/exilecraft/issues/1736) small: `StaticTreesGameTest` in the full pack and one look at the biomes whose static trees went; done when each line on the issue is seen or fixed.
- Blocked: [#1685](https://github.com/cybersicilian/exilecraft/issues/1685) medium: each capital at its faction's seat in the site ledger, after #1421.
