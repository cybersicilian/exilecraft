# Handoff

**Last updated:** 2026-12-01 11:16 MST, by local-agent-mode-eng-journal: HANDOFF.md is back within Composite's limits with room to spare: 45 KB (was 88 KB this morning; 0c204b53 had taken it to 59 KB with deltas, but Open work was still 24 KB). Earlier hand-offs are under Deltas and in `ej handoff log`.

## Handoff policy

Any repository you work in must stay in a state where another agent (Claude, Codex, Gemini, Antigravity, or a human) can pick up the work cold, with no access to this conversation. Two things make that true, and you maintain both:

1. **`HANDOFF.md` at the repository root.** The single entry point for whoever comes next. It holds: what the project is and where its pieces live (code, data, services, deploy targets); the current state, under a dated stamp; how to set up, run, test and deploy; the open work, each item linked to its GitHub issue; a **triage** list ranking what to pick up next (lanes for agents, a human, and blocked; one issue per line with its size and what done looks like); known issues and gotchas; recent decisions and why; and this handoff policy itself, in full, so the instruction survives the handoff.
2. **GitHub issues for every open piece of work.** Anything unfinished, deferred, newly discovered, or decided against for now gets an issue with enough context to act on without this conversation: what, why, where in the code, and what done looks like. Close issues when the work lands and reference them from the commit or PR. The open-work list in `HANDOFF.md` points at issues; it never carries work that has no issue.

**When to update:** at the end of any session or turn that changed code, state, configuration, or plans, before the final commit or push. Refresh the current-state stamp, add or close issues, and record decisions made. If a repository has no `HANDOFF.md`, create it and the issues as your first act there. If it has no GitHub remote, say so in `HANDOFF.md` and keep an `## Open work` list there until one exists.

**Fork and merge (the standard form, with Zed Delta's workflow):** Composite keeps hand-offs in one standard form (sections: Handoff policy, What this is, Where things live, Current state, Triage, Set up/run/test/deploy, Open work, Known issues and gotchas, Decisions, Deltas, Updating this document). When you start work in a repository, after `orient`, call the eng-journal MCP tool `fork_handoff` with the working directory, what you set out to do and, when you take a triage item, `claim=#N`: it records your base commit and shows what was merged lately and who else is working there. When you finish, rewrite Current state to what is true now, then call `merge_handoff` with the fork's id, a summary, next steps, decisions and the issues you opened and closed. It writes the `## Deltas` block and a one-line stamp into `HANDOFF.md`, so do not prepend "Previous stamp:" chains or append history to Current state. If the fork left nothing to hand on, call `discard_handoff`. `get_handoff` says what a repository's file lacks against the form. Without those tools, the same commands are `uv run --project ~/Documents/Projects/composite ej handoff check|init|fork|merge|discard` (run from the repository).

**Triage:** when you start, take the top unclaimed item in the agents' lane unless you were given a task, and claim it (`fork_handoff` with `claim=#N`, or `ej handoff fork --claim N`) so no other agent takes it. When you finish, re-rank: drop what you closed, add what you found, move items between lanes when that changed (a human is needed, something blocks it). Keep it short: the next handful, not the whole backlog; the rest stays in Open work.

**Propagation:** every `HANDOFF.md` you create or update contains this policy, so an agent that reads only the repository learns to keep maintaining it. Also mirror it in the repository's `AGENTS.md` (read by Codex, Gemini CLI and others) and have the repository's `CLAUDE.md` import that file with `@AGENTS.md`.

## What this is

**Exilecraft** (subtitle **BC27**, motto *Iacta tenebris est*, "into shadow we are cast"; renamed from Friendsgiving 2027 on 2026-11-30) is a private Minecraft modpack for Ian's friend group, on NeoForge 1.21.1 (NeoForge 21.1.267, Java 21).
The design is one cohesive pack: our own Craft-to-Exile-2-style ARPG core (Exile Core) tied into a physical,
skeuomorphic tech ladder (Create first), all gear from Tinkers plus Apotheosis (no vanilla tools, weapons or armor),
magic rooted in tech, Eco-style meals and homes multiplying RuneScape-style skill XP, and a boss ladder (with the
Warden, Wither and Ender Dragon as rungs, then four pillar dimensions) ending at an original final boss, the Hollow Star.

The design source of truth is one Claude Doc, the design document: https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm (rebuilt 2026-11-29 in the new claude.ai account from the archive in `docs/handoff/design-doc/`; the old account's artifact is not carried over). Its Design tab (formerly the design bible) holds order, numbers, rules and style; its What's in the pack tab (formerly the pack plan, https://claude.ai/artifact/7JJigxn1maUtEEhHH4Jtmo, now frozen) holds contents. Concept art: the Art Gallery, https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7.
Prior work and decisions also sit in Ian's Engineering Journal (Composite), journal project `exilecraft`.

**Moving to another Claude account?** [`docs/HANDOFF-REBUILD.md`](docs/HANDOFF-REBUILD.md) (2026-11-29) has the setup steps, all links, every rule and decision, the thread states, paste-ready project instructions and memory, and a starter prompt per workstream. The design document's 9 tabs and the project memory are archived in [`docs/handoff/`](docs/handoff/), since claude.ai artifacts don't move between accounts.

## Where things live

- `mods/exile-core/`, `mods/exile-tinkers/`: our mods, each a standalone ModDevGradle 2 project (package
  `com.cybersicilian.<modid>`), rendered from Composite Modlab's `neoforge-mod` template
  (tenpointdata/composite, `src/ejournal/modlab/templates/neoforge-mod/`). `./gradlew build` copies the jar to `dist/<modid>.jar`.
- `libs/exile-rules/`: the pack's pure rules in plain Java (XP curve, calories and stomach, spoilage, crafting grid cells, room scan, home score,
  multiplier, scaling, coins, inventory). No Minecraft classes; tested with `cd libs/exile-rules && ../../gradlew test`.
  Exile Core compiles these sources into its jar (`srcDir` in its `build.gradle`).
- `mods/exile-commons/`: settlements, market, coins, townspeople, chunk keeping (see its README). First slice merged
  2026-11-28: builds and passes 25 tests on the Mac; not yet run in a server (#24).
- `mods/oritech/`: our private Oritech fork (upstream 1.2.15, CC0), its own Gradle build: `cd mods/oritech && ./gradlew :neoforge:build` (about 5 min warm; `:neoforge:runServer` boots in about 3 min, run dir `neoforge/run`, gitignored). FORK.md lists every pack change. Recipe cuts for Oritech live in `user/Ian`'s `datapacks/exile-progression`, not in the fork.
- `mods/exile-frontier/`: the Terraria-track mod (bosses, biomes, the Sunken Foundry); see its README. Gradle project `:exile-frontier`.
- `settings.gradle` (root): Gradle composite, `includeBuild` per mod; `build.gradle` has `buildMods` and `cleanMods`.
- `pack/`: packwiz manifest. `pack/mods/` pins every third-party mod to a NeoForge 1.21.1 build (one `.pw.toml` each); `pack/ROSTER.md` lists them by role with version, license and notes; `pack/tools/add-curseforge.sh` adds the CurseForge-only mods; `pack/tools/boot-test.sh` installs into `pack-run/` (gitignored) and boots a server; results in `pack/BOOT-TEST.md`.
- `datapacks/exile-ores/`: the one ore data pack (pack_format 48), generated from one act-keyed table by `datapacks/tools/gen_ores.py`.
- `datapacks/exile-world/`: the world's rules and shape (finite fluids, structure spacing; later ruins and village pieces).
- `docs/worldgen.md`: the world generation spec (stack, ores, structures, storytelling and lore books, villages).
- `mods/exile-wilderness/`: redwoods (wood set, 1x1 to 7x7 saplings, grove biome via TerraBlender, hollow elders), #71. Also the ring layout (`world/rings/`), landmarks (`world/landmark/`) and named geography (`geo/` pure core with JUnit tests, `world/places/`, data in `data/exile_wilderness/geography/`; #485).
- `mods/exile-command/`: the Command Post, a raised town building from which players command townspeople and other `#exile_command:commandable` mobs in line of sight (design in `docs/invasions-and-command.md`). Gradle project `:exile-command`; GameTests: `./gradlew :exile-command:runGameTestServer`.
- `mods/exile-genomics/`: Exile Genomics, the one genome for everything you breed, crops first (#54). Genome rules in `libs/exile-rules` (`genome` package, `GenomeTest`); gene sets are a synced datapack registry (`data/exile_genomics/exile_genomics/kind/crop.json`); GameTests: `./gradlew :exile-genomics:runGameTestServer`. Design and code map: [docs/genomics.md](docs/genomics.md).
- `mods/exile-lens/`: dev-only client mod that makes a world, flies a camera tour and saves screenshots (not in the pack).
- Remote: https://github.com/cybersicilian/exilecraft (private). Working branch `user/Ian`; from #16's branch on (2026-11-29) `main` also carries the pack, merged from `user/Ian` at 1f6b468.
- `docs/inspiration/`: idea and mod waves that wait for Ian's verdicts before they move into the design document (2026-11-29: 11 game ideas and about 30 mods checked against Modrinth, #274).
- `tools/encyclopedia/`: the Artificer's Compendium, the design document bound as a book-style encyclopaedia (published at https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m). `python3 tools/encyclopedia/build.py`; to regenerate, see its README.
- `tools/wiki/`: the Starfall Wiki, static pages (one HTML file per page, PNG icons, search index loaded on first search) built by `build.py` → `sitegen.py`, deployed to https://cybersicilian.github.io/exilecraft/ from `main` by `.github/workflows/wiki.yml`; see its README.
- Ian's local checkout: `~/Documents/Projects/exilecraft`. The old `~/Documents/Projects/friendsgiving-mc-27` path is a symlink to it (moved 2026-11-30), so older worktrees and scripts still resolve. Modlab workspace: `~/Documents/Projects/modlab`.

## Current state

2026-12-01: **The Sunken Foundry reads as a dungeon** ([#1198](https://github.com/cybersicilian/exilecraft/issues/1198), part; Ian: the top layer, the cryochamber and the descent "don't look very dungeonesque"). The Wake Hall is a barrow crypt (`WakeHall`: deepslate piers, arches and rib vault, soul lanterns over the pods, a barred skull gate, an earth berm); the stair is a catacomb well (`FoundryStair`: damp brick, burial niches with bones, skulls and candles, barred slots onto sealed cells, light only in pools); the Archive is a ruined library (`FoundryArchive`: columned arcades, shelf aisles with carrels, reading tables, barred cells with the Archivist's open); labyrinth layer 0 is the prison layer (`LabyrinthCarver.line`/`ribs`, `LabyrinthRooms`: lined rooms, ribbed corridors, new kinds CELLS, OSSUARY, STACKS, the warders' room). Shared dressing in `FoundryDecor`; both old classes split under 600 lines. Spawn, pods, devices, Archivist, Keeper and layout top are where they were. Compiled; not booted; only new worlds get it. Still open on #1198: long and sloping halls, the atrium, traps, the Keeper's portcullis, rosters by room and act, Lootr, the deeper layers' looks, and an in-game tour.

2026-12-01: **Recent work pulled together for the launcher** (Ian: "get all the recent work pulled together and available in launcher"): lockpicking ([#1431](https://github.com/cybersicilian/exilecraft/issues/1431)), pickpocketing ([#1430](https://github.com/cybersicilian/exilecraft/issues/1430)), realms trade ([#1422](https://github.com/cybersicilian/exilecraft/issues/1422)), artifacts ([#1425](https://github.com/cybersicilian/exilecraft/issues/1425)) and regions ([#1420](https://github.com/cybersicilian/exilecraft/issues/1420)) merged onto main from their finished branches. Commons' `Transport.Link` keeps both Via Romana's `route`/`paved`/`charted` and realms trade's `owed` tab; `Transport.trade` is gone in favour of `economy.trade.TownTrade`. Every Exile mod built; Manifold's two timing-budget tests (`AdapterTest`, `MeasuredClockTest`) failed under a load average near 240 and its jar was built without tests ([#1273](https://github.com/cybersicilian/exilecraft/issues/1273)). Ian's "everything (test)" profile (`fg27-build/instances/fg27-test-all`) is installed from bce4caf5 (`install-instance.sh`, 436 jars; with Celestisynth, Fast Server Pings, Molten Metals, Drop the Meat, Hexalia, Cosy Critters, Underground Bunkers and Via Romana); backup of its previous mods and config in `backups/mods-config-2026-12-01-1055.tgz`. Left out: the Monster Expansion port (`claude/monster-expansion-port`, WIP and still being written). Not booted (Ian tests).

Still true from the entries moved below: cut-id pruning is off (`unload.json` `enabled: []`) until [#1297](https://github.com/cybersicilian/exilecraft/issues/1297)'s keep list is booted, and 103 issues whose code is on `main` wait on a boot ([#1506](https://github.com/cybersicilian/exilecraft/issues/1506)).

**Moved to [pack-state/24](docs/handoff/pack-state/24-moved-from-handoffmd-current-state-2026-12-01-third-pass.md):** the rest of 1 Dec (Via Romana roads and no infinite railway, coins by worth, region entries, loot with no purpose, stealth, realms, lockpicking, pickpocketing, the FPS pass, the content rules audit, Acts 0-3 pillars, the master-prompt coordinator, Satiscraftory's panels, one mango, the master handoff) and the pointers to every earlier part.

**Systems built earlier, waiting on a client look:** skills, meals, coins and shops, townsfolk, invasions, the Resonant Art, turrets, weather, irrigation, wires and the aesthetic pass; the list with its issues is in [docs/handoff/systems-awaiting-client-look.md](docs/handoff/systems-awaiting-client-look.md).

**Waiting on Ian:** verdicts on the Acts 5-10 plot ([#533](https://github.com/cybersicilian/exilecraft/issues/533)) and the perk-tree draft ([#547](https://github.com/cybersicilian/exilecraft/issues/547)).

## Triage

- Agents (one game slot): [#1458](https://github.com/cybersicilian/exilecraft/issues/1458) small: boot look at the nine fruit woods (signs, boats, Every Compat sets, fruit trees on their own trunks, grafting on a wild stock seed), then regenerate the index-backed progression outputs from an index that holds the new Exile Wilderness jar.
- Agents (one game slot): [#1464](https://github.com/cybersicilian/exilecraft/issues/1464) small: town roads pave, chart and carry travelers on Via Romana in game; done when the issue's four checks are seen.
- Agents: [#1447](https://github.com/cybersicilian/exilecraft/issues/1447) small: Pickpocketing's lifted-items-sell bonus; done when a GameTest sells a lifted stack for more at 99.
- Agents (one game slot): [#1448](https://github.com/cybersicilian/exilecraft/issues/1448) small: client look at the pocket view and a live lift; done with screenshots.
- Agents: [#1468](https://github.com/cybersicilian/exilecraft/issues/1468) small: stumps and crates for the seven pack woods that have none; done as the issue says.
- Agents: [#1518](https://github.com/cybersicilian/exilecraft/issues/1518) medium: edit a wand's deck on the Arcana bench worktop (logic cards are written there with a sigil per test, #1499; compiled, not booted); then unravelling ([#1028](https://github.com/cybersicilian/exilecraft/issues/1028)).
- Agents (one game slot): [#1506](https://github.com/cybersicilian/exilecraft/issues/1506) large: run the checks of the 103 issues commented "needs a boot" on 1 Dec; close what passes, comment what fails.
- Agents (one game slot): [#1358](https://github.com/cybersicilian/exilecraft/issues/1358) medium: boot a played save after #1360's block-state cuts and measure the live set; done when it measures under 5 GB.
- Agents: [#1403](https://github.com/cybersicilian/exilecraft/issues/1403) large: tighten the content in phases; plan and each phase's check in [TIGHTENING.md](docs/progression/TIGHTENING.md).
- Agents: [#1405](https://github.com/cybersicilian/exilecraft/issues/1405) large: finer advancements; plan in [granular-plan.md](docs/progression/acts/granular-plan.md); next the act lanes #1407 and #1408.
- Agents (one game slot): [#1198](https://github.com/cybersicilian/exilecraft/issues/1198) medium: Exile Lens tour of a new world's Sunken Foundry and its GameTests, then the rest of the issue (halls, atrium, traps, portcullis, rosters, Lootr, deeper layers); done as the issue says.
- Human (Ian): [#1354](https://github.com/cybersicilian/exilecraft/issues/1354) small: play the "everything (test)" profile; agents fix what he reports first (logs in `fg27-build/instances/fg27-test-all`).
- Human (Ian): [#1308](https://github.com/cybersicilian/exilecraft/issues/1308) small: playtest look at the Twilight Forest with Dynamic Trees (structures, dark forest canopy).
- Human (Ian): [#1391](https://github.com/cybersicilian/exilecraft/issues/1391) medium: the 2026-12-01 audit's calls (HV wires, machine upgrades, emeralds in treasure, chicken boxes, magnets, source gem, rose gold, duratium).
- Blocked: [#478](https://github.com/cybersicilian/exilecraft/issues/478) medium: the gun turret waits for `claude/gunsmithing` to merge.

The rest of the ranked list, with each item's done-criteria: [docs/handoff/triage-backlog.md](docs/handoff/triage-backlog.md). Every open item is a line in Open work.

## Set up/run/test/deploy

**One modded Minecraft per machine (Ian, 29 Nov 2026).** Parallel agents each starting a dev client, GameTest server or pack server swamped the Mac (11 game JVMs, load average past 200). Before `runClient`, `runServer`, `runGameTestServer`, `runData` or `pack/tools/boot-test.sh`, the launch waits for the machine's game slot (`tools/game-slot/game-slot.sh`; it lists who holds it). GameTest servers have a second slot of their own (Ian, #902), so one game plus one GameTest run at most. Stop your game as soon as you have what you need, and never leave a client or server running at the end of a turn. Run tasks get the wait through `tools/game-slot/game-slot.init.gradle`: install it once with `tools/game-slot/install.sh` (links it into `~/.gradle/init.d`), or pass `-I tools/game-slot/game-slot.init.gradle`. `EXILE_GAME_SLOTS` and `EXILE_GAMETEST_SLOTS` raise the limits only when Ian says so; `EXILE_GAME_SLOT_WAIT` (seconds, default 1800) sets the wait.

Java 21. `./gradlew buildMods` from the root, or `./gradlew :exile_core:build`. A dev client: `cd mods/exile-core && ../../gradlew runClient`.
Rules tests: `cd libs/exile-rules && ../../gradlew test` (plain Java, runs anywhere). Core GameTests with Botania, Ars Nouveau, Neo Vitae, Create and CEI (the Resonance faces, #384): `./gradlew :exile-core:runGameTestServer -PwithMagic` (the congruency audit then fails on the magic mods' blocks by design; run it in a copy of the tree when other sessions are building, since a shared `build/` can vanish mid-run). Data packs: `python3 datapacks/tools/check_datapacks.py`. World look: `(cd mods/exile-wilderness && ../../gradlew build)`, then `cd mods/exile-lens && ../../gradlew runClient -PlensTour=survey` (or `redwoods`) (graphical session; shots in `run/screenshots/`). In game: `/exile stats`, `/exile scanroom`. Deploy: install jars into a launcher instance with Modlab (Install links `dist/<modid>.jar` into `mods/`);
the pack ships as one `.mrpack`: `pack/tools/export.sh` (builds the Exile mods and the Tide fork, rebuilds the shader zip, and bundles the jars packwiz can't pin as `overrides/mods`; `SKIP_BUILD=1` reuses built jars) writes `dist/Exilecraft-BC27-<version>.mrpack`. `cd pack && packwiz modrinth export` alone leaves out every Exile mod. Server boot test: `pack/tools/boot-test.sh` (Mac; needs packwiz and network). Client: import the `.mrpack` from `pack/tools/export.sh` into Prism Launcher, or point a Prism instance's pre-launch command at packwiz-installer-bootstrap with `pack/pack.toml`. Server hosting is not chosen.

## Open work

One line per piece of work; the issue holds the detail. The section's full text as of 1 Dec is in [pack-state/25](docs/handoff/pack-state/25-moved-from-handoffmd-open-work-2026-12-01.md); older epics and backlog in [open-issues.md](docs/handoff/open-issues.md).

- [#1506](https://github.com/cybersicilian/exilecraft/issues/1506) Boot sweep: the 103 issues whose code waits on a game.
- [#1354](https://github.com/cybersicilian/exilecraft/issues/1354) Ian's first playtest of the "everything (test)" profile; agents fix what he reports first.
- [#1198](https://github.com/cybersicilian/exilecraft/issues/1198) The Sunken Foundry as a dungeon: the Lens tour and GameTests, then halls, atrium, traps and deeper layers.
- [#1458](https://github.com/cybersicilian/exilecraft/issues/1458) Fruit woods: boot look and index regen; #1468 stumps and crates for seven pack woods.
- [#1403](https://github.com/cybersicilian/exilecraft/issues/1403) Tighten the content in phases ([TIGHTENING.md](docs/progression/TIGHTENING.md)).
- [#1405](https://github.com/cybersicilian/exilecraft/issues/1405) Finer advancements: #1407 and #1408 act lanes, #1409 and #1411 trade lanes, #1410 the coverage check.
- [#1251](https://github.com/cybersicilian/exilecraft/issues/1251) Progression on advancements in game; #1372 Acts 1-3 nodes, #1376 Acts 4-10 in every pillar, #262 party, #907 triggers, #260 nodes waiting on content.
- [#1478](https://github.com/cybersicilian/exilecraft/issues/1478) Vanilla 1.21 systems ([design calls](docs/progression/design-calls-vanilla-systems.md)), #1478-#1491: archaeology, sniffer crops, critter buckets, froglights, vaults, damage types, trophies, attribute passives, gravity brews, sculk, dripstone, signal smoke, patina, the sculk XP check.
- [#1464](https://github.com/cybersicilian/exilecraft/issues/1464) Via Romana town roads: the in-game check.
- [#1418](https://github.com/cybersicilian/exilecraft/issues/1418) Realms epic ([realms.md](docs/realms.md)), phases #1419-#1428; #1459 regional staples into towns.
- [#1427](https://github.com/cybersicilian/exilecraft/issues/1427) Realms 9, crime and law: reads the lockpick and pickpocket reports; five crime skills wait on it.
- [#1446](https://github.com/cybersicilian/exilecraft/issues/1446) Rogue: Stealth Strike and Vanish on thrown blades.
- [#1449](https://github.com/cybersicilian/exilecraft/issues/1449) Lockpicking follow-ups: client look, lock sync, hopper bypass, padlock.
- [#1447](https://github.com/cybersicilian/exilecraft/issues/1447) Pickpocketing: lifted items sell for more; #1448 the client look.
- [#1452](https://github.com/cybersicilian/exilecraft/issues/1452) Region gazetteer: holding, law, trade and history sections after the realms phases.
- [#1501](https://github.com/cybersicilian/exilecraft/issues/1501) Niche skills wave 5, crime ([skills-niche-6.md](docs/progression/skills-niche-6.md)).
- [#1499](https://github.com/cybersicilian/exilecraft/issues/1499) Arcana bench worktop: logic card tests and sigils; then #1028 named cards and unravelling.
- [#1453](https://github.com/cybersicilian/exilecraft/issues/1453) Celestisynth port: dev-client look; then #1454 Tinkers prefabs, #1455 world features, #1456 Better Combat finishers.
- [#1466](https://github.com/cybersicilian/exilecraft/issues/1466) Mod wave 1201 in-world checks: #1460, #1466, #1467, #1493, #1495, #1496; calls #1494 molten metals, #1497 Hexalia gear, #1498 Systema species.
- [#1358](https://github.com/cybersicilian/exilecraft/issues/1358) 8 GB: played saves under 5 GB live; #1450 G1 flags A/B.
- [#1047](https://github.com/cybersicilian/exilecraft/issues/1047) 8 GB smoothness ([memory-budget.md](docs/memory-budget.md)): #1317, #1319, #1320, #1263, #1264, #1265.
- [#1332](https://github.com/cybersicilian/exilecraft/issues/1332) Measure the 30 Nov FPS pass; #1333 remaining tick costs; #1100 fps per profile; #1392 MineTorio patch plans.
- [#1101](https://github.com/cybersicilian/exilecraft/issues/1101) Exile Lantern: Iris doesn't see SHADOWS or GENERATED_DEPTH.
- [#717](https://github.com/cybersicilian/exilecraft/issues/717) Exile Lantern: in-game look at the new worlds and block groups.
- [#1297](https://github.com/cybersicilian/exilecraft/issues/1297) Cut-id pruning: finish the keep list, boot with pruning on; then #1231 and #1269.
- [#1308](https://github.com/cybersicilian/exilecraft/issues/1308) Twilight Forest with Dynamic Trees: playtest look; #1313 frond art for the four palms.
- [#1342](https://github.com/cybersicilian/exilecraft/issues/1342) Foxfire Hollows: boot check.
- [#1323](https://github.com/cybersicilian/exilecraft/issues/1323) Wake Hall: client look at the Specimen Glass and Reckoning Board.
- [#1384](https://github.com/cybersicilian/exilecraft/issues/1384) Content rules audit: #1384 one kitchen, #1385, #1386, #1387, #1388 blocked recipes, #1389 smooth the curve, #1390, #1398; Ian's calls #1391.
- [#1092](https://github.com/cybersicilian/exilecraft/issues/1092) Pacing: #1092 Act 6, #1093 act_audit flags, #1086 soft gates in world, #1380 Acts 7, 9, 10 content, #1381 pepper merge.
- [#1139](https://github.com/cybersicilian/exilecraft/issues/1139) Factory simulation ([simulation-engine.md](docs/simulation-engine.md)): #1273 run list and #1225 client look close #1141, #1144, #1146, #1271, #1327, #1335; calls #1328, #1336; to build #1145, #1147, #1224, #1194, #1195.
- [#1116](https://github.com/cybersicilian/exilecraft/issues/1116) Factory-game additions: #1116 drive shards, #1117 FE breakers, #1118 geothermal vents, #1115 pollution.
- [#1249](https://github.com/cybersicilian/exilecraft/issues/1249) Laser grid: in-world look; #1247 Stellar Cannon beam charge; #1248 AE2 spatial test.
- [#1343](https://github.com/cybersicilian/exilecraft/issues/1343) Power tiers ([design calls](docs/progression/design-calls-power-tiers.md)): #1343, #1344, #1345, #1346.
- [#1252](https://github.com/cybersicilian/exilecraft/issues/1252) Energy wires and facades: client look.
- [#1122](https://github.com/cybersicilian/exilecraft/issues/1122) Early chemistry ([chemistry-early.md](docs/progression/chemistry-early.md)): #1122 flame test, #1123, #1126, #1127.
- [#34](https://github.com/cybersicilian/exilecraft/issues/34) Chemistry weave: #974 server-side makeup first, then #975 and readers #976-#987.
- [#1310](https://github.com/cybersicilian/exilecraft/issues/1310) Keystone herbs: worldgen, sprites, ledger rows, the `_bloom` swap.
- [#1097](https://github.com/cybersicilian/exilecraft/issues/1097) In-world vessels: held-ingredient renderer and stir verb.
- [#277](https://github.com/cybersicilian/exilecraft/issues/277) Ghost icons for filtered slots, Oritech first.
- [#1184](https://github.com/cybersicilian/exilecraft/issues/1184) Workshops ([workshops-in-the-world.md](docs/workshops-in-the-world.md)): #1184, #1186 (keep or drop), #1187, #1188, #1189, #1233.
- [#1281](https://github.com/cybersicilian/exilecraft/issues/1281) Faction envoys; then #1283 kobold delver, #1282 recruits; #1239 standing, #1240 the Drowned Muster.
- [sweep-1130-for-ian.md](docs/handoff/sweep-1130-for-ian.md): the 30 Nov sweep's unrun GameTests (#1169, #1150, #1153, #1130, #1166, #1291, #1172, #1295, #1165, #1171) and calls with no default (#1278, #1274, #1280).
- [#1245](https://github.com/cybersicilian/exilecraft/issues/1245) Soundtrack and scenes ([music.md](docs/music.md)): #1245, #1255, #1256, #1257.
- [#1170](https://github.com/cybersicilian/exilecraft/issues/1170) The Deep; #1164 the Surveyor; #13 the Dissonance (the Backlash, Sour Moon and Act 2 sour rain wait on it).
- [#1155](https://github.com/cybersicilian/exilecraft/issues/1155) The Wixie and Ars Additions' locate ritual.
- [#1236](https://github.com/cybersicilian/exilecraft/issues/1236) Pelts ([purpose-map.md](docs/progression/purpose-map.md)).
- [#1107](https://github.com/cybersicilian/exilecraft/issues/1107) Forms ([forms.md](docs/progression/forms.md)): #1107, #1108, #1109, #1110.
- [#1261](https://github.com/cybersicilian/exilecraft/issues/1261) Biome icons in EMI Ores in a client.
- [#1050](https://github.com/cybersicilian/exilecraft/issues/1050) Mod wave 1130 in-world checks, then a full `regen.sh`.
- [#1055](https://github.com/cybersicilian/exilecraft/issues/1055) ParcoolXSable and Player Tilt in-world checks.
- [#54](https://github.com/cybersicilian/exilecraft/issues/54) Exile Genomics ([genomics.md](docs/genomics.md)): #1012, #1013, #1014, #1015, #1016.
- [#1011](https://github.com/cybersicilian/exilecraft/issues/1011) Mystical Agriculture in game; #1010 crops for materials with items later.
- [#712](https://github.com/cybersicilian/exilecraft/issues/712) Factory buildings in game; #714 GameTests.
- [#758](https://github.com/cybersicilian/exilecraft/issues/758) Decocraft boot check against the 8 GB budget.
- [#723](https://github.com/cybersicilian/exilecraft/issues/723) Big grids part 2; #700 the in-game look.
- [#747](https://github.com/cybersicilian/exilecraft/issues/747) Food table placeholder stats and tiers (chart: Office sheet `o-511f1e9817fb`).
- [#703](https://github.com/cybersicilian/exilecraft/issues/703) Kitchen by hand; #706 larder curing.
- [#736](https://github.com/cybersicilian/exilecraft/issues/736) Spellcraft: wands and staves; #735 tomes hold cards; #549 the Scribe.
- [#697](https://github.com/cybersicilian/exilecraft/issues/697) Shared-tag audit follow-ups.
- [#686](https://github.com/cybersicilian/exilecraft/issues/686) Brews in the world: client look.
- [#683](https://github.com/cybersicilian/exilecraft/issues/683) Gemcutting: the lapidary wheel; #684 jewelry.
- [#673](https://github.com/cybersicilian/exilecraft/issues/673) The world's pace in play.
- [#609](https://github.com/cybersicilian/exilecraft/issues/609) Superb Warfare perks at the vise.
- [#731](https://github.com/cybersicilian/exilecraft/issues/731) Aether reworks ([aether.md](docs/progression/families/aether.md)): #731, #732, #734, #733; #671 monster levels at spawn.
- [#547](https://github.com/cybersicilian/exilecraft/issues/547) Combat classes and 30 skills: #547 perk trees, #543, #915, #916.
- [#1008](https://github.com/cybersicilian/exilecraft/issues/1008) Niche skills' last XP hooks; #1001 unlocks, perks and stats.
- [#740](https://github.com/cybersicilian/exilecraft/issues/740) Perk and feat icons (335 sprites).
- [#628](https://github.com/cybersicilian/exilecraft/issues/628) Trims on Tinkers tools on the assembly bench.
- [#604](https://github.com/cybersicilian/exilecraft/issues/604) Mobs of Mythology: Systema names, acts, bronze.
- [#485](https://github.com/cybersicilian/exilecraft/issues/485) Named geography; #520 the atlas.
- [#682](https://github.com/cybersicilian/exilecraft/issues/682) Family life follow-ups.
- [#131](https://github.com/cybersicilian/exilecraft/issues/131) Settlements rework; #469 hubs grow.
- [#533](https://github.com/cybersicilian/exilecraft/issues/533) Ian's verdicts on the Acts 5-10 plot.
- [#759](https://github.com/cybersicilian/exilecraft/issues/759) Engineering weave: return flows in game.
- [#447](https://github.com/cybersicilian/exilecraft/issues/447) Industrial weave.
- [#478](https://github.com/cybersicilian/exilecraft/issues/478) Gun turret (after `claude/gunsmithing`).
- [#475](https://github.com/cybersicilian/exilecraft/issues/475) Irrigation and water capture.
- [#1048](https://github.com/cybersicilian/exilecraft/issues/1048) Exile Command volley and shield wall; #1049 squads with upkeep.
- [#51](https://github.com/cybersicilian/exilecraft/issues/51) The Ledger: Housing, Library, Bestiary, in-hand form.
- [#26](https://github.com/cybersicilian/exilecraft/issues/26) Commons: counters and Ledger integration.
- [#581](https://github.com/cybersicilian/exilecraft/issues/581) Let's Do worldgen; #583 decor.
- Inspiration waves #321, #325, #329: [open-issues.md](docs/handoff/open-issues.md).

## Known issues and gotchas

- Exile Compat leaves every cut block and item of a kept mod unregistered (`pack/config/exile_compat/unload.json`, #1106, #1231). A start-up crash on a missing block, item or `DeferredHolder` ("Trying to access unbound value") from a third-party mod most likely means that mod's own code reaches an id the ledger cut: take its namespace out of `enabled` (or un-cut the id in the ledger) and rerun `python3 tools/progression/unload.py --write`, which keeps `enabled` as you left it. Regenerate after every ledger change that cuts or restores ids.
- A client "not responding" on Singleplayer or a world load is usually a slow data reload, not a deadlock: thread-dump it (`jstack <pid>` from the game's bundled runtime) and look at the busy `Worker-ResourceReload` thread. A mod calling `ResourceManager.listResources` once per registry entry is quadratic in this pack; route it through Exile Compat's `listing/ListingCache` (#1072).
- A built kiln's hatch in the middle of a face has only its front free for a Work Crate; set it beside an edge of the face (edges and corners aren't wall) so the edge cell takes the second crate ([docs/station-work.md](docs/station-work.md) §3).
- Armor trims are inlaid by hand on the assembly bench (`TrimPlans.java`), not at the Tinker Station ([detail](docs/handoff/pack-state/08-moved-from-handoffmd-current-state-2026-11-29-fourth-pass.md)).
- Mod-specific gotchas (Stockpile sorting, mock GameTest players, Apotheosis loot categories, perk ids, campfire burn stages): [docs/handoff/gotchas.md](docs/handoff/gotchas.md); more general ones (builds, cloud reach, progression order, ARR forks) are there too.
- `minecraft:lake` on the surface with `in_square` reads biomes up to two chunks east and south (its 16×16 freeze pass plus the biome zoom's fuzz) and crashes world generation; keep lake-like features to a small footprint or a fixed origin (#527, 2026-11-29).
- Build a Curios slot with the 11-argument `CurioSlot` constructor (renders, `getActiveStates()`, canToggle, false, false), as Curios' own menu does: the 8-argument one leaves its active states null and `CurioSlot.set` crashes the client on a shift-click (#1094).
- Mixins on methods NeoForge overloads must name the full descriptor, or a required injection crashes every client (#519; [gotchas](docs/handoff/gotchas.md)).
- Weather: with WS&T loaded, positionless `level.isRaining()` is nearly always false; ask `world/weather/Sky` (#510). A `@GameTestHolder` class is loaded in every GameTest run, so one naming another mod's classes breaks runs without it: register it from compat instead (`Weather2GameTest`).
- Boot tests: a server dying seconds after Done is Simple Voice Chat failing to bind UDP 24454 (another server holds it); `boot-test.sh` uses `BOOT_VOICE_PORT`. Test after ModernFix's "took N seconds to load", not Done (`pack/BOOT-TEST.md` run 19).
- Another session's fast-forward of the shared checkout can lose your uncommitted edits there; check `git reflog` if work vanishes ([gotchas](docs/handoff/gotchas.md)).
- `tools/pack-audit/keeps_state.py` skips any path with a `.claude` part, so from an agent worktree it scans nothing and reports "All 0 block entities"; run it from a checkout elsewhere.
- A new block entity must implement `KeepsState` (listing any contents it spills in `spilledKeys`) or be `@KeepsState.Exempt`; `tools/pack-audit/keeps_state.py` fails otherwise.
- `build.py --index DIR` rewrites every family's generated files, so a partial index empties the rest; `regen.sh` with `REGEN_ALLOW_MISSING` plus carrying the missing families back is the workaround until #697 ([gotchas](docs/handoff/gotchas.md)).
- The toolchain builds on Ian's Mac (#2 closed). The cloud cannot reach maven.neoforged.net, so compile through the Mac session. The template's versions come from the official MDK-1.21.1-ModDevGradle; Gradle wrapper is 9.2.1.
- A mod that compiles `libs/exile-rules` in and loads exile_core at runtime clashes on its package; use `compileOnly` plus `localRuntime` exile_core, as Frontier does ([gotchas](docs/handoff/gotchas.md)).
- Mods that depend on another pack mod through the composite (Frontier on Core, Tinkers on Frontier and Core) must be built from the root, `./gradlew :exile-tinkers:build`; `cd mods/exile-tinkers && ../../gradlew build` cannot resolve `com.cybersicilian.exile_frontier`.
- A worktree or branch that seems to have vanished may be in `refs/backup/worktrees/<name>` or `refs/backup/branches/<name>` (30 Nov cleanup): `git worktree add <dir> refs/backup/worktrees/<name>` restores the snapshot, uncommitted files included.
- `scrub_purposeless_loot.py` reads pack-run's jars: until exile-wilderness and exile-scp are rebuilt into pack-run it re-adds data-pack copies of their four chest tables (#1451).
- The shared `pack-run/content-index` is from 29 Nov and lacks several mods: re-index into a scratch folder before trusting `build.py --index`.

## Decisions

- 2026-12-01 (Ian: "this journal needs to be reworked"; by question card: too many bookmarks, text overflowing, too much prose; direction "Full-screen menu"): the Ledger is a full-screen menu, not a held book, an exception to skeuomorphic-first for the Ledger only. The world dims behind it; a grouped sidebar (You, Skills, Found, Crafts, Settings) replaces the bookmarks, one click to any page, with settings in the sidebar (no turning the book over; this supersedes the Settings bookmark below). Pages lay out on a ~640x360 canvas at any GUI scale with dynamic column width (`LedgerScreen.pageW()`, about 257 against the book's 142) and are clipped to the panel; the attributes are a table; Self and Meals moved to `SelfPage`/`MealsPage`. Compiled, not booted: [#1503](https://github.com/cybersicilian/exilecraft/issues/1503).
- 2026-12-01 (Ian: "Let's make the max level 999"): `CharacterLevel.MAX_LEVEL = 999`, replacing "no cap" (PR #237); XP past it is kept, the Self page shows a full bar there.
- 2026-12-01 (Ian: "Let's imagine some more skills to add! Looting, Plundering, Arson, various crime related ones"): wave 5 of niche skills is crime, and he kept all 16 drafted ([skills-niche-6.md](docs/progression/skills-niche-6.md), build [#1501](https://github.com/cybersicilian/exilecraft/issues/1501)). Defaults taken with it: `CrimeKind` gains ARSON (4) and FRAUD (2); none of the 16 acts on a player or their team; Forgery never makes coins (#1359); Arson never touches fire spread.
- 2026-12-01 (Ian: "Let's get rid of the infinite railway too, and let's also have roads meander around the terrain"): Create: Transcontinental cut; town roads are planned on the terrain and wander in long bends, with plank bridges over water (#1463).
- 2026-12-01 (Ian: "coins should not be directly tied to the act"): no coin belongs to an act. A payment is a worth in copper and its coins fall out of the amount; amounts may still grow with a source's danger. Default kept: an emerald in loot pays what its act's coin paid; the other road (100 copper at every act, the merchant rate) is Ian's call (#1500).
- 2026-12-01 (Ian, asked what the Arcana bench should be: "Study table"): the Arcana bench is a 3x3 grid station (Act 1, on the stump) that owns the magic grid recipes the ledger gives it, by id, filled by `tools/progression/station_recipes.py`; it is the hub of the Arcana study, a room by tag whose shelves all lend to its rack (`crafting/StationRooms`, a workshop's `grid_hub`, now shared with the carpenter's shop). Call in DESIGN-CALLS (#1185).
- Earlier and settled decisions: [docs/decisions.md](docs/decisions.md) (the 30 Nov ones moved by the issue sweep are its first part); the last three of 29 Nov (leads plot, engineering weave, kitchen by hand) in [pack-state/13](docs/handoff/pack-state/13-moved-from-handoffmd-current-state-2026-11-30-third-pass.md).

## Deltas

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-12-01 11:16 MST** · local-agent-mode-eng-journal · `claude/mystifying-dubinsky-0b679c` `0465b5c`→`5e9d704` (4 commits) · `h-85eb21` — HANDOFF.md is back within Composite's limits with room to spare: 45 KB (was 88 KB this morning; 0c204b53 had taken it to 59 KB with deltas, but Open work was still 24 KB). Open work is one line per piece of work led by its issue (full text in docs/handoff/pack-state/25); Triage is one issue per line, the next handful plus Ian's and blocked lanes; the issue-less "needs a boot" triage line now points at #1506, opened to track the 103 issues commented "needs a boot" on 1 Dec. get_handoff reports the file matches the standard form. **Next:** Agents take the triage from the top (#1458). When adding to Current state, move the oldest entry to the next docs/handoff/pack-state/ file once the section nears 16 KB; keep Open work to one line per issue. **Decided:** Open work lines name the issue that leads each piece and list related issues as bare #N, to keep the section near 12 KB; closed issues were dropped (#1360 gave way to #1358 in Triage). Built on the Foundry session's trim (0c204b53) rather than replacing it: its pack-state/24, decisions part 00b and triage-backlog block stay as they are. **Issues:** opened #1506.
- **2026-12-01 11:12 MST** · local-agent-mode-eng-journal · `main` `b924881`→`0c204b5` (37 commits) · `h-ee1f57` — The Sunken Foundry now reads as a dungeon in the four parts Ian named. The Wake Hall is a barrow crypt (WakeHall), the stair a catacomb well (FoundryStair), the Archive a ruined library (FoundryArchive), and labyrinth layer 0 a prison layer (LabyrinthCarver, LabyrinthRooms) with new room kinds CELLS, OSSUARY and STACKS. Shared dressing lives in FoundryDecor, and FoundryBuilder and FoundryLabyrinth are split under 600 lines. Landed on main in 408805af. Compiled, not booted. HANDOFF.md trimmed from 89 KB to 54 KB by moving older entries verbatim (0c204b53): Current state to pack-state/24, Triage overflow to triage-backlog.md, 17 decisions to docs/decisions/00b. **Next:** Look at a new world's Foundry in game (Exile Lens tour) and run the Foundry GameTests. Then the rest of #1198: long and sloping halls and the atrium, plate traps and spike pits, the Keeper's portcullis, rosters by room kind and act, Lootr chests, and dressing for the forge and deep layers. **Decided:** Kept every coordinate that gameplay and GameTests read (spawn, pods, WakeDevices, Archivist, Keeper, layout top = upperFloor + 8) and rebuilt only the dressing around them. The Wake Hall stays fully lit (pods plus soul lanterns) so world spawn never spawns monsters; the rest of the dungeon gets pooled, dark light. Prison floor furnishings (cells, ossuary, stacks) only go in rooms without shafts, because shafts are carved after dressing. Stair niches and the corridor ribs only touch the shaft's own wall or plain stone, so they never open a shortcut into a hall.
- **2026-12-01 05:13 MST** · local-agent-mode-eng-journal · `main` at `a49cb2c`, no commits · `h-2b394c` — Smoothed content across the ten acts (a49cb2c0): twelve pacing moves push kitchens, kinetic add-ons, copycats, gunsmithing mods, Beach Party and 97 structures from Acts 0-1 into Acts 1-3 (soft Cooking/Engineering/Smithing/Construction keys; structures by settling/frontier ring holds, which pacing.py now writes), and Mystical Agriculture's pure and Insanium tiers to Acts 9-10. Rows per level 369/261/150/147 → 312/247/209/148 for Acts 0-3. **Next:** #1380: build content for Acts 7, 9 and 10 (thin because unbuilt, not misplaced); #1381 pepper merge call; #1086 in-world check of the new soft keys and ring holds at the next boot. **Decided:** Soft gates only (rule 12): keys botch below level, structures held by ring. Let's Do furniture and Blooming Nature wood palettes stay at Act 0 (cosmetic, wood is Act 0). Dimension content stays paced by its bosses. Recorded in DESIGN-CALLS "Smoothing the ten acts". **Issues:** opened #1380, #1381.
- **2026-12-01 04:56 MST** · local-agent-mode-eng-journal · `main` at `3432a57`, no commits · `h-3e99f6` — Acts 0-3 now record a node in every pillar their ladder cells build (3432a57b): required nodes 20/15/10/11 (were 16/4/5/6 this morning). Added stove, market, brew, delve, feast, quicksilver, machine kitchen, novice book, sown, petals and more; structures found by location on ids read from the mod jars. Pillars-by-act table in docs/progression/acts/acts-1-3.md. gen.py --check and check_ids.py clean; not booted. **Next:** #1372 at #1251's boot: confirm the new criteria fire (location raws, the market trade hint, cave map plus biome). #1376: the same pillar pass for Acts 4-10. **Decided:** Ian: acts should represent progression in most, if not all, pillars. Every pillar the act's ladder builds gets an act node even when a trade tab records the craft (the act node asks for the act's step). A node is required when one player can do it alone and it isn't a long chain; the deed, mellarium, subterranodon flight, bit printer and Act 0 ruins stay optional. This supersedes this morning's "act tabs carry the spine" call (DESIGN-CALLS). **Issues:** opened #1376.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-01 04:48 MST** · local-agent-mode-eng-journal · `h-0deed2` — Acts 0-3 deepened on the advancement tabs (112bc422, merged ef22ce99): Tolling Ring 10 required/17 optional (was 4/13), Shards and Steam 8/10 (was 5/6), First Spark 9/8 (was 6/5), Landfall +dressed. **Next:** #1372 at #1251's boot: confirm cart, deep_map, concrete, wire and the raw tavern location fire; then hidden mineshaft/ruin nodes once structure ids are checked; a Discord Heart node before the Matria… **Issues:** opened #1372.
- **2026-12-01 04:46 MST** · local-agent-mode-eng-journal · `h-5beb93` — Coordinated the 30 Nov master prompt: fanned jobs 2-4 out to three sessions (perf-8gb, content-unify, issue-sweep). **Next:** perf-8gb session: land #1360 cuts and measure the live set (#1358). **Issues:** closed #1357.
- **2026-12-01 03:58 MST** · codex-mcp-client · `h-4be7c6` — Recovered diegetic Satiscraftory panels and Manifold cues; merged main and built and tested both mods. **Next:** After the game-slot hold is lifted, check miner and scanner panels and cues in the client under #1225 and #1271.
- **2026-12-01 00:05 MST** · codex-mcp-client · `h-ccbfb5` — Recovered client disconnect cancellation and merged user/Ian; server bundle and 43 focused tests pass. **Next:** Integrate branch; existing server typecheck issues include #207.
- **2026-11-30 21:43 MST** · local-agent-mode-eng-journal · `h-8e6424` — Act 0's knife-handle loop fixed (987f0cc9): a bare knapped blade (#exile_tinkers:bare_blades) is a knife on its own, so it cuts fibre and whittles the first handle, and wears out after 96 cuts. **Next:** Ian boots: whittle a stick with a bare knife blade; check the ghost part reads (size/height in TargetGhost) on knapping, carving, anvil. **Issues:** opened #1356; closed #1356.
- **2026-11-30 21:27 MST** · local-agent-mode-eng-journal · `h-f1f675` — Handoff refreshed to 1 Dec ~21:30 MST: HANDOFF.md Current state (master-handoff entry rewritten to now: test profile at e715274c, pruning off until #1297, FPS pass unmeasured, the night's compile-only landings), Triage (closed #632/#704/#1120/#1279/#1318/#132… **Next:** Ian plays (#1354); agents fix what he reports first. **Issues:** opened #1354.
- **2026-11-30 21:12 MST** · local-agent-mode-eng-journal · `h-394b90` — The Sunken Foundry no longer litters spawn with drops (88e56a37). **Next:** Ian checks a fresh world's spawn for loose items.
- **2026-11-30 21:06 MST** · local-agent-mode-eng-journal · `h-f689b5` — Alchemy in 3D: position alone decides what brews (no reagent keys, no far-element gate); nodes are fields that blend weaker effects where they overlap; ten core ingredients with one even leg each; gen_alchemy.py places brews in 3D (tools/alchemy_place.py), re… **Next:** Ian runs AlchemyDepthGameTest and ChemistryReagentsGameTest and looks at a blended brew in game (#1350). **Issues:** opened #1350.
- **2026-11-30 20:52 MST** · local-agent-mode-eng-journal · `h-16225f` — Asked to drop MineTorio, Ian redirected: MineTorio stays for horror biters (night fog and chittering, creeping nests, erupting burrowers, a hunting hive dimension), its bot network and all base defence (FE straight into each machine); Resource Nodes and its p… **Next:** Ian's calls: #1336 (radar, poles, blueprints, magazines), #1328 (what stops an eruption, always-midnight dimension), #1271 (miner drain, rates, deposit rarity). **Issues:** opened #1327, #1328, #1329, #1335, #1336; closed #1142, #1221.
- **2026-11-30 10:37 MST** · local-agent-mode-eng-journal · `h-8f1eed` — Pacing batch 2 landed on main (d5958b89): README rule 12 restated (smooth curve is the goal; soft gates by default, hard locks allowed).
- **2026-11-30 10:31 MST** · codex-mcp-client · `h-31a216` — Preserved 17 telemetry UX files in 392531abc2; fixed plural helper call sites and merged user/Ian, preserving touch-accessible relationship actions. **Next:** Integrate branch after validating client build with matching @tpd/office dependency; focused plural and UI tests passed.
<!-- /composite:deltas -->

Earlier plain-text deltas: [docs/handoff/deltas-archive.md](docs/handoff/deltas-archive.md).

## Updating this document

Follow the handoff policy above at the end of any work session.
