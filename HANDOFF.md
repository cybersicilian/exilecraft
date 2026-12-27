# Handoff

**Last updated:** 2026-12-27 08:47 MST, by codex-mcp-client: #3573 advancement polling 315e5a9ccd reduced modeled slot visits from 17,138 to 5,084 and earned lookups from 1,926 to 964. Earlier hand-offs are under Deltas and in `ej handoff log`.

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

- Project workstream references and issues: [project references](docs/handoff/project-references.md).
- `mods/exile-core/`, `mods/exile-tinkers/`: our mods, each a standalone ModDevGradle 2 project (package
  `com.cybersicilian.<modid>`), rendered from Composite Modlab's `neoforge-mod` template
  (tenpointdata/composite, `src/ejournal/modlab/templates/neoforge-mod/`). `./gradlew build` copies the jar to `dist/<modid>.jar`.
- Characters (sleepers, creation sheet; [docs/characters.md](docs/characters.md)): `mods/exile-core/.../exile_core/character/` (server, wire, `client/` screens), pure rules in `libs/exile-rules/.../rules/character/` (`CharacterRulesTest`), data in `data/exile_core/exile/characters/`; sleeper bodies on disk at `<world>/exile_sleepers/<account>/<id>.dat`.
- `libs/exile-rules/`: the pack's pure rules in plain Java (XP curve, calories and stomach, spoilage, crafting grid cells, room scan, home score,
  multiplier, scaling, coins, inventory). No Minecraft classes; tested with `cd libs/exile-rules && ../../gradlew test`.
  Exile Core compiles these sources into its jar (`srcDir` in its `build.gradle`).
- `libs/exile-sim/`: the simulation in Rust, outside Gradle: `rules` (`cargo test`), `module` (the SpacetimeDB database; `local.sh`), `view` (its web page, `preview.sh`) and the finished `spike`. The game's half: `rules.sim` in `libs/exile-rules`, `exile_core/sim/`. Each server (a launcher instance counts) has one database, `exile-<uuid>` on Maincloud under tpd-ian, holding history and economy: `libs/exile-sim/new-server.sh GAME_DIR` publishes or updates it and writes `GAME_DIR/exile-sim.key` and `config/exile_core-sim.toml`; with no url/database there the link is off and towns run in the game.
- `mods/exile-commons/`: settlements, market, coins, townspeople, chunk keeping (see its README). First slice merged
  2026-11-28: builds and passes 25 tests on the Mac; not yet run in a server (#24).
- `mods/oritech/`: our private Oritech fork (upstream 1.2.15, CC0), its own Gradle build: `cd mods/oritech && ./gradlew :neoforge:build` (about 5 min warm; `:neoforge:runServer` boots in about 3 min, run dir `neoforge/run`, gitignored). FORK.md lists every pack change. Recipe cuts for Oritech live in `user/Ian`'s `datapacks/exile-progression`, not in the fork.
- `mods/exile-frontier/`: the Terraria-track mod (bosses, biomes, the Sunken Foundry); see its README. Gradle project `:exile-frontier`.
- `settings.gradle` (root): one Gradle build, each mod a subproject named after its folder (`:exile-core` is `mods/exile-core`), plus `:exile-rules` (#1705); `build.gradle` sets the ModDevGradle version once and has `buildMods` and `cleanMods`. Tide, Oritech and the portals spike keep their own builds.
- `pack/`: packwiz manifest. `pack/mods/` pins every third-party mod to a NeoForge 1.21.1 build (one `.pw.toml` each); `pack/ROSTER.md` lists them by role with version, license and notes; `pack/tools/add-curseforge.sh` adds the CurseForge-only mods; `pack/tools/boot-test.sh` installs into `pack-run/` (gitignored) and boots a server; results in `pack/BOOT-TEST.md`.
- `datapacks/exile-ores/`: the one ore data pack (pack_format 48), generated from one act-keyed table by `datapacks/tools/gen_ores.py`.
- `datapacks/exile-world/`: the world's rules and shape (finite fluids, structure spacing; later ruins and village pieces).
- `docs/worldgen.md`: the world generation spec (stack, ores, structures, storytelling and lore books, villages).
- `mods/exile-wilderness/`: redwoods (wood set, 1x1 to 7x7 saplings, grove biome placed by slot sharing on old-growth taiga ground, hollow elders, per-tree Logging through Core's `GiantTrees`), #71. Also the ring layout (`world/rings/`), landmarks (`world/landmark/`) and named geography (`geo/` pure core with JUnit tests, `world/places/`, data in `data/exile_wilderness/geography/`; #485).
- `mods/exile-command/`: the Command Post, a raised town building from which players command townspeople and other `#exile_command:commandable` mobs in line of sight (design in `docs/invasions-and-command.md`). Gradle project `:exile-command`; GameTests: `./gradlew :exile-command:runGameTestServer`.
- `mods/exile-genomics/`: Exile Genomics, the one genome for everything you breed, crops first (#54). Genome rules in `libs/exile-rules` (`genome` package, `GenomeTest`); gene sets are a synced datapack registry (`data/exile_genomics/exile_genomics/kind/crop.json`); GameTests: `./gradlew :exile-genomics:runGameTestServer`. Design and code map: [docs/genomics.md](docs/genomics.md).
- `mods/exile-earlywindow/`: the startup window, the window NeoForge shows while the game loads (#2869). Not a mod: a jar that provides NeoForge's `ImmediateWindowProvider` service, picked by `earlyWindowProvider = "exilecraft"` in `pack/config/fml.toml`. It extends NeoForge's own `DisplayWindow` (window, GL context, hand-over kept) and swaps its draw list for `ExileScene`: backdrop, the title logo's tech-ladder animation, bars coloured by the logo's era. Art baked by `pack/tools/earlywindow-art.py` from `title-logo-anim.py`'s frames.
- `mods/exile-lens/`: dev-only client mod that makes a world, flies a camera tour and saves screenshots (not in the pack).
- Remote: https://github.com/cybersicilian/exilecraft (private). Working branch `user/Ian`; from #16's branch on (2026-11-29) `main` also carries the pack, merged from `user/Ian` at 1f6b468.
- `docs/inspiration/`: idea and mod waves that wait for Ian's verdicts before they move into the design document (2026-11-29: 11 game ideas and about 30 mods checked against Modrinth, #274).
- `tools/diegetics/`: test-only data pack, one creative `/function diegetics:<name>` per hand-worked station group (its README lists them); installed in `fg27-test-all`.
- `tools/encyclopedia/`: the Artificer's Compendium, the design document bound as a book-style encyclopaedia (published at https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m). `python3 tools/encyclopedia/build.py`; to regenerate, see its README.
- `tools/globe/`: reference globe; see its README.
- `tools/wiki/`: the Starfall Wiki, static pages (one HTML file per page, PNG icons, search index loaded on first search) built by `build.py` → `sitegen.py`, deployed to https://cybersicilian.github.io/exilecraft/ from `main` by `.github/workflows/wiki.yml`; see its README.

**Magnesium [#3536](https://github.com/cybersicilian/exilecraft/issues/3536):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Lighthouse [#3503](https://github.com/cybersicilian/exilecraft/issues/3503):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Afflicted garments [#3478](https://github.com/cybersicilian/exilecraft/issues/3478):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Narwhal [#3648](https://github.com/cybersicilian/exilecraft/issues/3648):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Long Noon [#3300](https://github.com/cybersicilian/exilecraft/issues/3300):** See [current state detail](docs/handoff/current-state-archive.md).

**December 20 client and economy check:** See [current state detail](docs/handoff/current-state-archive.md).

Further open work and recent verification: [20 December current-state overflow](docs/handoff/current-state-2026-12-20-overflow.md).

Further work and its latest recorded status are in the [2026-12-20 status archive](docs/handoff/current-state-2026-12-20.md) and the linked issues.

Additional current work is recorded in [the current state archive](docs/handoff/current-state-archive.md).

## Current state

#3573 · 12/27 · Hint journal saves 3 wraps per full open frame. Live check pending.

**2026-12-27 · [#3686](https://github.com/cybersicilian/exilecraft/issues/3686):** Deep-line source and exact-zone Tide data are implemented. The hand reel sounds loaded water across the seam, rolls once through Tide on retrieval and credits Fishing; unloaded chunks wait, obstruction or distance loses line wear, and cancellation clears deployment. Offline data and source/model checks pass. Java compilation, JUnit, chunk tickets, real catch selection and client survival play remain unverified by request; keep #3686 open. Handoff h-0b53dc.

**Sea towns [#3675](https://github.com/cybersicilian/exilecraft/issues/3675), 2026-12-27:** Source now includes a saved seed-ordered candidate, unique placement, ordinary Holds, shell chambers, founding and gilled Merrow breathing. Seven Python source/model checks pass; Java is uncompiled and no game ran. The bounded search can find no site, an occupied town can prevent founding, and court, succession and styles are absent. Compile, run breathing GameTest, check real basin/site generation across seeds and reload/order, inspect dry entry and trade, and finish the missing capital features before closing.

**2026-12-27 · Tread roads [#3678](https://github.com/cybersicilian/exilecraft/issues/3678):** Waystation discovery, bounded floor planning, one-shot paving and lamps, Via Romana signs, and a bead-trading traveller with an optional pack crab are in source. Existing waystations must be visited; approaches reach just outside structure bounds. Java is uncompiled and GameTests unrun (no JVM/Gradle authorized); verify trader and crab clearance along the whole road, trading, chart/sign persistence and crash-window UUID recovery in a requested build/game. Issue remains open; resume h-35d2c8.

**2026-12-27 · Checkout maintenance.** Retired 91 clean, integrated Exilecraft checkouts and retained all branches. The 209 remaining linked checkouts include 163 without exact integration and 26 Git locks. Keep local changes and outstanding test assignments intact. See h-4843f9.

**2026-12-26 · Local main 0f8eca0ae.** [Plan](http://exo/office/o-6d8b58abd03c) · [Trials](http://exo/office/o-3c1053ab7bd4) · [Teams](http://exo/office/o-f47d9e8ff5bb). Caretaker spares, grazing rest, freight receipts and Reach returns. Check the standing body before entry. Hints follow the level. A Take expires with its page. 24 Java files parsed, 4 JSON checked, 93 other entries preserved. No Gradle or game.

**Act 0 alternatives [#3700](https://github.com/cybersicilian/exilecraft/issues/3700):** Guide descriptions and the act map now name later guide dependencies after alternate route credit; full-pack model regression checks cover the reported blockers and both final alternatives. Survival discovery, actual production and Act 1 opening remain unverified: the game-slot guard could not inspect processes in this sandbox.

#3573 · Kiln yard 628999a652 verified offline only.

#3573 · 12/27 · Advancement polling 315e5a9ccd passed offline. Join, reload and chained awards await server checks.

#3701 · fg27-test-all installed. Verified 2,971 icons and 92 grouped traits.

#3573 · Spawn + Hoplite checks offline only.

[Landfall](http://exo/office/o-1bb1597d7059) · Act 1 reached in simulation only.

**2026-12-23 · [#3698](https://github.com/cybersicilian/exilecraft/issues/3698)**. Installer binds rollbacks to name, file identity and SHA-256. Retain changed, failed, pinned and ambiguous archives. Nine temporary-profile tests. No live install or build.

**Weapon and mob play-check [#3515](https://github.com/cybersicilian/exilecraft/issues/3515) (12/20):** 12/22 · Seeded the common role for five sea creatures by behaviour and regenerated budgets. `python3 tools/progression/mob_budgets.py --check` passes (472 roles). Sandbox still denies shared build queue state creation and game-slot process inspection, so no build, GameTests, client checks, balance dump or timed fights ran. Boss health constants match 1500/2300/3450; silver, bronze, steel and manyullyn head data read 2.5/3.0/3.5/4.0. Resume #3515 with shared queue access.

**Kitchen pot [#3132](https://github.com/cybersicilian/exilecraft/issues/3132):** Separate ingredient slots, correct output detection and cold clock; expanded GameTest unrun. Verify with and without FD; multi-serving containers and collection remain open.

**Person opinion [#2314](https://github.com/cybersicilian/exilecraft/issues/2314):** Not implemented; [plan](docs/plans/ck3-layer.md) records attribution constraints and build queue denial.

**Third-party Fathom spawns [#3681](https://github.com/cybersicilian/exilecraft/issues/3681):** Inventoried all 11 configured creatures and inspected several native predicate methods in `docs/fathom.md` using SHA-512 verified pinned jars. Placement registration, inherited checks and natural spawning remain unverified; the game-slot guard cannot inspect processes. Complete inspection and collect client evidence per creature.
**Landmark ledger [#3696](https://github.com/cybersicilian/exilecraft/issues/3696):** Reconciled; [details and remaining play checks](docs/handoff/notes-2026-12-11.md).

**Boss health [#3517](https://github.com/cybersicilian/exilecraft/issues/3517):** Raised 20 Frontier entity health values and included 11 previously omitted bosses; all 28 yardstick entries are in their act windows. Yardstick includes a modeled summoner estimate, not a playtest. The Ender Dragon uses a vanilla entity and the three Echoes override entity health by variant; add their actual fight health paths to the budget and bring them onto the road. Java was not compiled and fights were not tested. Keep #3517 open.

**Sea farming art [#3506](https://github.com/cybersicilian/exilecraft/issues/3506) (12/21):** The pen float models now add a rope cradle using Exile Core’s fish-pot rope texture, with both fed states generated from `gen_sea_farming.py`; JSON and bounds checked. The eleven requested textures remain stand-ins and the float has not been inspected in game. Redraw the full set and review at 16 px and in a client before closing.

**Dynamic Trees third pass [#3497](https://github.com/cybersicilian/exilecraft/issues/3497) (12/20):** Welkin static-tree generator and eight orphan features were removed in 441b4cbca. Frontier's three sour blockstates exist in source, but this worktree has no refreshed pack run; `dt_species.py --check` reports 172 stale files and missing pack-run resources. Core build was retried on 12/21 and remains blocked by sandbox denial creating the rolling build queue under `~/.cache/exile-build-slots`; game-slot status still cannot inspect processes. Compile, full-pack GameTest, Lens tours, sapling and soil checks, visual decisions and playtest tuning remain open; retain GlassedTreeFeature until its replacement is accepted.

**Ocean wave 2 [#3505](https://github.com/cybersicilian/exilecraft/issues/3505):** Directory is readable. A standalone check of the actual `Tides` formulas passed all eight moon phases and periodicity with Minecraft types stubbed; this is not a game test. Compilation was denied access to the rolling build queue under `~/.cache/exile-build-slots`, and the game-slot guard could not inspect processes. No client or GameTest ran. Add the requested sea farming and barge GameTests, compile Core, Commons and Wilderness, run them and inspect flooding and appearance in game. Harvest XP remains absent.

**Hold shell and lamp polyps [#3674](https://github.com/cybersicilian/exilecraft/issues/3674):** Living shell, wet frame growth, renewable age-lit polyps, landmarks, assets and survival resources are implemented; offline truth-table and resource checks pass. Compilation, GameTests and client verification of growth, frame loss, fluid containment, lighting, drops and appearance remain open. See `docs/fathom.md` and handoff h-fa6e0e.

**Tread roads and caravans [#3678](https://github.com/cybersicilian/exilecraft/issues/3678):** Inspected waystations, road and caravan integrations, and the existing pack crab; recorded implementation constraints and verification steps in `docs/fathom.md`. No Tread routes or caravans were implemented. The game-slot guard refused process inspection, so in-game verification remains open.

- #3680: New Fathom towns select Deepsong; Tidetongue-born characters understand at least half. Mutual kin and a town GameTest are added. Code is uncompiled; run the GameTest and verify speech and comprehension in a Fathom town before closing the issue.

**Welkin sky cities [#3589](https://github.com/cybersicilian/exilecraft/issues/3589):** Existing sky-site, dock and Aviari founding paths and both structure sets were inspected; all five sky worldgen JSON files parse. Prior seed 3589 server checks are recorded in `docs/sky-cities.md`. A client tour, live Commons/Aviari founding and clearance against actual terrain remain unverified; the game-slot guard cannot inspect processes in this sandbox. Keep #3589 open.

**Overworld Abyssal Chasm [#3682](https://github.com/cybersicilian/exilecraft/issues/3682):** Disabled its Alex’s Caves biome placement and removed its explicit ring-pass entry; retained the biome for existing chunks. Pack hashes and Fathom spawn modifier data checked. New-world generation, existing-world reload and natural Fathom spawns remain unverified: game-slot process inspection was denied in this sandbox. Keep #3682 open; spawn verification also belongs to #3681.

**Fathom sound beds [#3687](https://github.com/cybersicilian/exilecraft/issues/3687):** All three biomes are added to AmbientSounds’ ocean region, with generated resources checked. Client listening and transitions remain open: the game-slot guard could not inspect processes in this sandbox.

**Fathom places [#3690](https://github.com/cybersicilian/exilecraft/issues/3690):** Six sea-floor structures have stage graph entries and progression ledger rows. The act 5 placement is organizational; depth, air and pressure are soft access constraints, not a boss flag. Generated maps and locate functions pass static checks; pressure bands and hull ratings remain under #3689, and in-game verification remains in the Fathom follow-up issues.

**Fathom pressure [#3689](https://github.com/cybersicilian/exilecraft/issues/3689):** Investigation found the Deep biome tag excludes all Fathom biomes, so exposure and sounding drop to zero across the seam; its existing vehicle tag has no depth rating. No behavior changed. Implement a continuous curve and rated hulls, and verify protection, seam and vehicle behavior in game; game-slot status was refused because process inspection is unavailable in this sandbox. Details in `docs/fathom.md`.

**Hole audit [#3694](https://github.com/cybersicilian/exilecraft/issues/3694):** Item-stack components and Tinkers material selectors no longer produce item-registry false positives; their actual item matches and ordinary item tags remain checked. Representative Python tests pass, and the full audit no longer reports reach foci or anvil_metals. Other audit findings remain under #3498.

**Cut loot [#3693](https://github.com/cybersicilian/exilecraft/issues/3693):** Applied existing gear and ledger loot scrub passes to eleven Fossils Legacy and Vampirism tables; the hole audit now reports no cut-loot. Pools retain entries and gear scrub tests pass. In-game loot loading and rolls remain unverified: game-slot process inspection was denied in this sandbox. Keep #3693 open.

**Progression reconciliation [#3697](https://github.com/cybersicilian/exilecraft/issues/3697):** Regenerated 17 stale bestiary mob spans and folded three recipe removal overrides into their existing namespace rules. Both progression checks and the shared recipe-rule cases pass; no build or game boot was run for these data-only changes.

**December 21, 2026 · [#3574](https://github.com/cybersicilian/exilecraft/issues/3574).** Gloom Skink and Stonewasp habitats now include Quark glimmering weald and seven Terralith cave biomes; the Knocker family also includes Deep Dark. The existing habitat audit reports 54 modifier mobs and zero registered-biome faults, but does not prove biome occurrence at a particular Y or natural spawning. Still needed: observe a Knocker in a cave and Frontier mobs among vanilla mobs at night on Terralith ground. Game-slot status was refused because process inspection is unavailable in this sandbox; no game was launched.

**Towns of fifty [#3584](https://github.com/cybersicilian/exilecraft/issues/3584):** Kept ordinary hubs small at founding; cavern floor-room settlers are additional to the ten-person blueprint cap. Existing crowd timing covers NPC entity CPU, and its single task snapshot does not establish sustained productive work. Generated Wayworks town over 24, sustained busy workload under 8 ms, and full-pack play/profile remain open. Game-slot status could not inspect processes in this sandbox. See `docs/performance.md`.

**Leafy Sea Dragon [#3651](https://github.com/cybersicilian/exilecraft/issues/3651):** Finds nearby wet, unobstructed shelter on any side of kelp and holds beside stalks or tops; GameTest added but unrun. Kelp forest spawn entry, jar catchability and generated art checked statically. Compile and run LeafySeaDragonGameTest, observe natural spawning and inspect model, animation, egg and behavior in a client; game-slot process inspection was denied in this sandbox. Shelter search is local and periodic; no special death drop was specified.

**Humpback whale [#3654](https://github.com/cybersicilian/exilecraft/issues/3654):** Breaches require an unobstructed water column to air within four blocks; GameTest covers clearance, seasonal choices and krill feeding but is unrun. Generated modifiers list all three intended waters. Compile and run HumpbackWhaleGameTest, observe natural seasonal spawning, and inspect the model, animation, egg and behavior in a client; the sandbox denied game-slot process inspection. Migration remains a seasonal spawn rule, not a journey; no special drop was specified.

**Market wind stall [#3448](https://github.com/cybersicilian/exilecraft/issues/3448):** Weather2 Sky uses global/gust/event speed instead of positional terrain sampling, and Wind Sense is checked before visibility wind. Java remains uncompiled. Profile settlement layout and repeat seed 27 market reload and clean quit at render 7/simulation 5 with and without the perk; game-slot process inspection is denied in this sandbox. Wind no longer includes Weather2’s local height adjustment.

**Man o' War [#3656](https://github.com/cybersicilian/exilecraft/issues/3656):** Sting now includes native sea creatures in water, excluding its own kind; a boundary GameTest was added. Sargasso spawn modifier and regenerated roster checked statically. Compile and run the GameTest, observe natural spawning, and inspect the model, animation, egg and behavior in a client; game-slot process inspection was denied in the sandbox. The drift uses random water targets rather than wind, the sting is a rectangular volume, and the longest model thread is shorter than the five-block sting; review appearance under #3628. No special drop specified.

**Moray [#3659](https://github.com/cybersicilian/exilecraft/issues/3659):** Ambush targets swimmers near its saved home and returns there after a bite; GameTest added but unrun. Generated reef spawn entry matches roster. Compile, run MorayGameTest, observe natural reef spawning, and inspect model, animation, egg and behavior in a client; game-slot process inspection is denied in the sandbox. Home is an anchor, not a physical reef hole; no special drop was selected.

**Cuttlefish [#3660](https://github.com/cybersicilian/exilecraft/issues/3660):** Camouflage samples the first non-water, non-air block down to the world floor instead of only five blocks; a GameTest covers deep sampling and changing substrate. Generated roster and skins pass checks, and both intended biome modifiers list it. Compilation, GameTest, natural spawning and client inspection remain open: sandbox denied the build queue and game-slot process inspection. Map colour is a single uniform tint, not a texture or pattern; no special drop was specified.

- [#3667](https://github.com/cybersicilian/exilecraft/issues/3667): Vampire Squid escape has a brief visible cloak pose and reload visibility fix; compile, GameTest, natural Fathom spawn and client appearance/behavior inspection remain unverified. Escape uses a random nearby water target.

## Triage

- Blocked on Ian requesting a build, M, [#3580](https://github.com/cybersicilian/exilecraft/issues/3580) — Run construction reserve, poster and fixed-stock tests. Confirm a stale offer cannot pay.
- Blocked on the same build, M, [#3091](https://github.com/cybersicilian/exilecraft/issues/3091) — Close and reprice a load. Reject its old Take. Reload a partial slip and reject duplicate pay.
- Human, M, [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) — Start Survival, share a spare, mill flour, open The Tolling Ring and rejoin. Record unaided stalls.
- Blocked on a requested build, M, [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) — Test tall and wide visitors, both rotations, a blocked door, decoys and a quick return before a hint.
- Blocked on a requested build, M, [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) — Check field notes, species, region edges and salt attraction on expiry.
- Agents, S, [#3699](https://github.com/cybersicilian/exilecraft/issues/3699) — Teach plain use for posts and verify against whittling.
- Agents, M, [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) — Verify alternate routes reveal their later requirements.

- Agents, M, [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) — Check LocalMobCapMixin applies and mob limits hold across moving players. Compare matched saves and entity counts for tick CPU, scheduling gaps, tag lookups and the late entity spike.
- Agents, M, [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) — Rank by the projected shrine start and recheck the installed seed with the original spread, links and biome gates.
- Agents, S, [#1484](https://github.com/cybersicilian/exilecraft/issues/1484) — All 21 boss tables loaded. Check painting, disc and comparator on each first kill and the repeat table on refight.
- Agents, M, [#3636](https://github.com/cybersicilian/exilecraft/issues/3636) — Resolve the frost and fed-tray checks, then verify natural digs, spell hits and gravity.
- Agents, M, [#3463](https://github.com/cybersicilian/exilecraft/issues/3463) — Verify host batch results and recovery against a live provider when authorized.
- Agents, M, [#3638](https://github.com/cybersicilian/exilecraft/issues/3638) — Trace the 17 intermittent Create Dragons Plus polishing IDs and continue the remaining pack audit.
- Blocked, S, [#3637](https://github.com/cybersicilian/exilecraft/issues/3637) — Verify the older 504/1200 generation on its own next connection or with an authorized owner read.

- Human (Ian, one client): [#3618](https://github.com/cybersicilian/exilecraft/issues/3618) and [#3613](https://github.com/cybersicilian/exilecraft/issues/3613) (S) · outline a smithy from the post, read its bill on the Works tab, watch a craftsperson at the bench, and try the Jobs tab (O); done when each reads right or its fault is filed.
- Agents: [#3626](https://github.com/cybersicilian/exilecraft/issues/3626) (S) · two Command GameTests fail on and off (the volley, the builder waiting for materials); done when each passes five runs in a row or the cause is named.
- Agents (Ian's build, one client): [#3628](https://github.com/cybersicilian/exilecraft/issues/3628) (S) · compile Core and Wilderness, then look at the sea creatures, eggs, traps, icons and worn wings; done when the issue's table is ticked.
- Agents (Ian's build, one boot): [#3630](https://github.com/cybersicilian/exilecraft/issues/3630) + [#3631](https://github.com/cybersicilian/exilecraft/issues/3631) (S) · compile Core, Command, Wilderness; look at towns in desert, coast, taiga, swamp and at hub rails; done when both issues' "done when" hold.
- Human (Ian): [#3629](https://github.com/cybersicilian/exilecraft/issues/3629) (S) · decide the audit's reuse rows (specialists' outfits, job icons, Aviari blocks).
Further triage is in [the December 17–19 archive](docs/handoff/current-state-2026-12-17.md#triage) and [the December 18 archive](docs/handoff/overflow-2026-12-18.md#triage).

## Set up/run/test/deploy

**One modded Minecraft at a time**, launched through `tools/game-slot`; rules and setup in [AGENTS.md](AGENTS.md).

**A queue for the builds (Ian, 2026-12-01):** at most two Gradle builds on the machine, one per checkout; `tools/game-slot/build-slot.sh status`. Rules in [AGENTS.md](AGENTS.md).

**Monolith (Ian, 2026-12-01).** Work in the main checkout on `main`. Make no new worktrees unless Ian asks, and run one root Gradle build per task, after all its edits. The whole rule is in AGENTS.md § "Monolith: one checkout, few builds".

Java 21. `./gradlew buildMods` from the root, or `./gradlew :exile-core:build`. A dev client: `cd mods/exile-core && ../../gradlew runClient`.
Full pack dev client: `cd mods/exile-lens && ../../gradlew runClient -PlensPack=<client-instance-dir> -PlensXmx=8G` (see [Lens README](mods/exile-lens/README.md) for required Exile mods). The instance retains Seamless Loading Screen; Lens temporarily moves its jar to `mods-dev-aside` for the dev run and restores it afterward. `-PlensJars=<mods-dir>` also excludes it from the dev classpath (#1588). Production clients load it normally.
Rules tests: `cd libs/exile-rules && ../../gradlew test` (plain Java, runs anywhere). Core GameTests with Botania, Ars Nouveau, Neo Vitae, Create and CEI (the Resonance faces, #384): `./gradlew :exile-core:runGameTestServer -PwithMagic` (the congruency audit then fails on the magic mods' blocks by design; run it in a copy of the tree when other sessions are building, since a shared `build/` can vanish mid-run). Data packs: `python3 datapacks/tools/check_datapacks.py`. World look: `(cd mods/exile-wilderness && ../../gradlew build)`, then `cd mods/exile-lens && ../../gradlew runClient -PlensTour=survey` (or `redwoods`) (`-PlensPreset=minecraft:flat` or `minecraft:amplified` for another world preset; `-PlensWithFoundry -PlensTour=wake-stair` looks at the Foundry's stair) (graphical session; shots in `run/screenshots/`). In game: `/exile stats`, `/exile scanroom`. Deploy: install jars into a launcher instance with Modlab (Install links `dist/<modid>.jar` into `mods/`);

Some batches of a mod's GameTests only: `EXILE_GAMETEST_BATCHES=<prefix>,<prefix> ./gradlew :<mod>:runGameTestServer` (Exile Core's `OnlyBatches`, any mod, no build change). A test whose floor or action reaches past its template uses Exile Core's `Arena` (the runner walls and roofs each template in barriers), and fake players never join a boss's fight (`BossFights.fighter`).
the pack ships as one `.mrpack`: `pack/tools/export.sh` (builds the Exile mods and the Tide fork, rebuilds the shader zip, and bundles the jars packwiz can't pin as `overrides/mods`; `SKIP_BUILD=1` reuses built jars) writes `dist/Exilecraft-BC27-<version>.mrpack`. `cd pack && packwiz modrinth export` alone leaves out every Exile mod. Server boot test: `pack/tools/boot-test.sh` (Mac; needs packwiz and network). Client: import the `.mrpack` from `pack/tools/export.sh` into Prism Launcher, or point a Prism instance's pre-launch command at packwiz-installer-bootstrap with `pack/pack.toml`. Server hosting is not chosen.

## Open work

- [#3580](https://github.com/cybersicilian/exilecraft/issues/3580) and [#3091](https://github.com/cybersicilian/exilecraft/issues/3091) · Verify physical origin, locked slots, loaded double storage, authority over the exact plan, failed placement, paid stock while away, partial delivery and legacy receipts. Run ParcelGameTest, ConstructionSupplyGameTest, CarryReceiptGameTest and TalkOffersGameTest on the next requested build. Verify a replaced, expired or replayed question cannot move goods.
- [#3341](https://github.com/cybersicilian/exilecraft/issues/3341), [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) and [#3300](https://github.com/cybersicilian/exilecraft/issues/3300) · Run SaltRestGameTest. Spend one wheat, reload and compare a second species and adjacent regions across 24,000 ticks. Run both RiftStabilizerGameTest orientations. Check a replaced marker, two decoys, blocked teleport, a rejoin before return and charge conservation. Verify protected seals and finite optical paths with sided receivers. Repeat with missing terrain.
- [#3297](https://github.com/cybersicilian/exilecraft/issues/3297), [#3450](https://github.com/cybersicilian/exilecraft/issues/3450) and [#2391](https://github.com/cybersicilian/exilecraft/issues/2391) · Equip the soles and lining. Confirm actual pin geometry at ten degrees and on the eleven-car boundary. Visit a settled delve with a second reader. Confirm the original reward remains unique.
- [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) · Run WakeSparesGameTest. Race two arrivals for the same named blade, then check private stores and the solo route. Blind run on the shipping build. Watch the [stockpile instruction](https://github.com/cybersicilian/exilecraft/issues/3699) and [later dependencies](https://github.com/cybersicilian/exilecraft/issues/3700).

- **Boss arenas every world has** ([#3595](https://github.com/cybersicilian/exilecraft/issues/3595), 2026-12-18): the Act 9 hangars, Mossback shrine, Weighing Hall, a Tithe Court, the Hushed City and the Mother moved onto guaranteed placements; built, and checked on fresh worlds of three seeds (every one stands but the Mother, on one seed of three). Left: why Vampirism refuses her start at a vampire forest. The charting rule for finding unique places waits on Ian ([#3596](https://github.com/cybersicilian/exilecraft/issues/3596)).

- [#3597](https://github.com/cybersicilian/exilecraft/issues/3597) · Wings, jetpacks and grappling hooks (Ian, 2026-12-18: "all necessaries"): seventeen Exile Core items in three families, one verb each (`gadget/`, rules in `libs/exile-rules/.../gadget/`, words and recipes from `tools/accessories/gadgets.py`, page `docs/accessories-catalogue.md`). Built and tested; owed: own sprites (ChatGPT's quota was out, vanilla icons stand in), worn models, a rope with body.
- [#3600](https://github.com/cybersicilian/exilecraft/issues/3600) · Follow-ups for the three families and the sixteen worn pieces (`trinket/`, `tools/accessories/trinkets.py`; built 2026-12-18 on Ian's "build everything", with ParCool's and Critters and Companions' hooks cut): research unlocks (`gen_research.py` not re-run), loot, combinations, a played balance pass, Sail-Wings' new verb. The sixteen show vanilla stand-in icons until their sheet is drawn (#3597), and the fins and the soles are client-only code no test covers.
- [#3594](https://github.com/cybersicilian/exilecraft/issues/3594) · Boss spoils (Ian, 2026-12-18): six unique pieces a boss, each with a verb from its fight, Terraria's way. Catalogue and rule landed as data (`docs/progression/boss_spoils.json`, `docs/bosses/spoils.md`, `tools/progression/boss_spoils.py --check`); the 128 arms are items (`spoils/SpoilItems`) and a kill pays one piece a player (`spoils/SpoilDrops`), neither compiled; owed: a build, the verbs' code (`born` in the json), keepsakes and oddities, sprites. `artefacts.py --emit` rewrites stale Artefact files on main (left uncommitted in the checkout; see the issue).
- Buildings by outline (docs/commissions.md): [#3618](https://github.com/cybersicilian/exilecraft/issues/3618) client look; [#3620](https://github.com/cybersicilian/exilecraft/issues/3620) library without the planner; [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) period glass.
- Townsfolk jobs: [#3613](https://github.com/cybersicilian/exilecraft/issues/3613) client look; [#3615](https://github.com/cybersicilian/exilecraft/issues/3615) mod plants in gardens; [#3616](https://github.com/cybersicilian/exilecraft/issues/3616) database twin. Command GameTests that fail on and off: [#3626](https://github.com/cybersicilian/exilecraft/issues/3626).
- Specialists: [#3611](https://github.com/cybersicilian/exilecraft/issues/3611) playtest the town move, the nineteen system specialists and their verbs in a booted pack (compiled; Commons GameTests pass).
- Townsfolk relations: [#3581](https://github.com/cybersicilian/exilecraft/issues/3581) playtest and tune; [#3582](https://github.com/cybersicilian/exilecraft/issues/3582) townsfolk act on their ties.
- [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) covers remaining frame and tick costs, [#3340](https://github.com/cybersicilian/exilecraft/issues/3340) covers storehouse expansion, [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) covers high shrine starts.
- [#3637](https://github.com/cybersicilian/exilecraft/issues/3637) tracks historical row 3, seen at 504/1200 before the upgrade. No association with the working save is established. Never substitute identities or open a stale copy to test it.
- [#3638](https://github.com/cybersicilian/exilecraft/issues/3638) tracks remaining loot, tag and rendering failures. Both final client reloads accepted the corrected recipes.
- [#3635](https://github.com/cybersicilian/exilecraft/issues/3635) belongs to the specialist dialogue session. Preserve its uncommitted trees and data.
- [#3636](https://github.com/cybersicilian/exilecraft/issues/3636) lists the verified local ports, evidence, remaining work and required play checks.
- [#1484](https://github.com/cybersicilian/exilecraft/issues/1484) needs painting and disc checks on first kills. [#3541](https://github.com/cybersicilian/exilecraft/issues/3541) needs a rerun of the globe arrival fixture.
- [#3632](https://github.com/cybersicilian/exilecraft/issues/3632) still needs the remaining code-built structures checked against local materials.
- [#3593](https://github.com/cybersicilian/exilecraft/issues/3593) still belongs to the Welkin handoff owner. The size constraint was addressed in the December 19 archive.

Earlier open work is in [the December 17–19 archive](docs/handoff/current-state-2026-12-17.md#open-work) and [the December 18 archive](docs/handoff/overflow-2026-12-18.md#open-work).

One line per piece of work lives in the issues; the full open-work list (every item with its issue links) is [docs/handoff/history-2026-12.md § Open work, in full](docs/handoff/history-2026-12.md). Open items by area: CK3 #2309, processing #2331, delves #1677, ages #2294, progression #2291, town NPCs #2282, bosses (Kaplan #1942, Selenarch #2290), conlang #2197, crafting stations, factions #2111, superskills #2011, Stellar Cannon #1500s, perks #2421, upgrades #2402, sim core #2319-#2327, Spacetime epic #1442 (#1756 story port, now #2433-#2439, #2216 played check, #2428 factory sales), room panel #2454 (unbuilt: compile and see it in a client), room verbs #3198 (50 room kinds as data, docs/rooms.md; room tests pass; each storey is its own room; every town style and world family fitted with `tools/structures/room_census.py` and `room_fit.py`, fits in `tools/structures/room_fits/`, all 0 off), room rule misreads #3216, themes with no room #3217, out-of-act blocks left in structures #3218.

- Pack tooling and performance items (#3156, #2902, #2905, #3073–#3090, #3126, #2906, #2901): [docs/handoff/open-work-infra-perf.md](docs/handoff/open-work-infra-perf.md).

## Known issues and gotchas

- **#567 dynamic lights:** Immersive Lanterns is back (unofficial 1.0.7, not booted); the dynamic-light engine is still open. Findings and plan: [docs/handoff/dynamic-lights-567.md](docs/handoff/dynamic-lights-567.md).

- `tools/game-slot/game-slot.sh status` is not a status command: any argument is a label, so it queues for the slot and launches nothing. See holders with `pgrep -f "unix_args.txt nogui"`. A server hung in `stop` (#3553) survives SIGTERM (only `run.sh` dies) and holds the slot until killed.

- Running exile-rules tests without Gradle: see [gotchas](docs/handoff/gotchas.md).

- **The content index in `pack-run` is stale (7 Dec; [#3070](https://github.com/cybersicilian/exilecraft/issues/3070)).** It lacks Vampirism, Burnt, Electrodynamics, Pam's HC2 crops and others, and has no `missing.txt`. So `tools/progression/build.py --write` drops thousands of their progression entries and hidden ids. Until `tools/progression/index_pack.sh` reruns, `--check` lists 27 stale index-dependent outputs on main. Don't land a `--write`: keep its index-free outputs (cuts.md, map/) and patch your own rows into the rest.
- Default Options writes the pack's keys (`pack/config/defaultoptions/keybindings.txt`) only on an instance's first start: an older instance keeps the mods' defaults, and on 2026-12-11 H still opened Accessories and cut the how-to hold short. The how-to key now claims H in the world (exile_keys/pack.json); applying the plan to old instances is #3319.
- **ChatGPT drafts: quota trouble passed (2026-12-12).** On 2026-12-11 `draft.sh` failed with a usage limit said to last until 2026-12-15; on 2026-12-12 drafting worked again and waves 1 and 2 of docs/art/queue.md were drawn. If draft.sh fails with a usage limit again, block textures can still be Python designs (tools/textures/README.md, `designs_palette.py`), and item sprites wait for drafts (docs/sprite-style.md). A sheet drawn "5 columns by 4 rows" with fewer icons binds with `item_drafts_bind.py ... --rows 4`.
- Recent asset and checkout gotchas (Z-fighting, packwiz cache, loading-screen mouse, lang values and stale working copies): [details](docs/handoff/gotchas.md#recent-asset-language-and-checkout-gotchas-910-december-2026).
- One root build since #1705. A branch from before it that names a sibling mod by Maven coordinates (`com.cybersicilian.exile_core:exile_core:0.1.0`, `io.github.stainlessstasis:manifold:…`) fails to resolve after merging `main`: write `project(':exile-core')` instead. A new mod is a `mod('<folder>')` line in `settings.gradle`, not an `includeBuild`. A mod's `build.gradle` applies `net.neoforged.moddev` without a version and has no `wrapper` block (the root has both).
- Two Gradle builds in the same checkout write the same `build/` folders and can fail each other ("Unable to delete directory … New files were found"). The build queue runs one build per checkout ([#1706](https://github.com/cybersicilian/exilecraft/issues/1706)), so it should only happen beside a running game (a run task gives its build slot back).
- A source edited while a build runs can land in the jar half-done: on 2026-12-07 `exile_core.jar` packed a mixin config naming `GeneratorPowerReadoutMixin` with classes compiled before it existed, and the client died at boot (launcher "exit code 1"). Every mod's jar task now fails when a mixin config names a class the jar lacks (root `build.gradle`); if it trips, build again. Code lands unbuilt by default, so `main` can stop compiling: run one build before installing jars in an instance.
- The Nether's real height is the generator's, not the dimension type's: Amplified Nether makes its noise 256 high and keeps a logical height of 128, so its roof bedrock is at 251-255. Read it from the noise settings, as `GlobeLayers.roofTop` does.
- The progression audits read jars from `pack-run`, which a worktree lacks: `check_purpose.py` falls back to the main checkout's, the others take `--run` (#1545). A row for an id another family already has fails `build.py`: edit the row where it lives.
- A client "not responding" on Singleplayer or a world load is usually a slow data reload, not a deadlock: thread-dump it (`jstack <pid>` from the game's bundled runtime) and look at the busy `Worker-ResourceReload` thread. A mod calling `ResourceManager.listResources` once per registry entry is quadratic in this pack; route it through Exile Compat's `listing/ListingCache` (#1072).
- Mod-specific gotchas (`build.py --write` reverting others' work, the Boundary Seas wiring, Stockpile sorting, mock GameTest players, Apotheosis loot categories, perk ids, campfire burn stages, kiln hatches, trims, Curios slots, WS&T rain, surface lakes, `KeepsState`): [docs/handoff/gotchas.md](docs/handoff/gotchas.md); more general ones (builds, cloud reach, progression order, ARR forks) are there too.
- Exile Compat unregistering cut ids of `enabled` namespaces (#1106, #1231, #1297), and one-block GameTest templates forcing only the origin chunk: [docs/handoff/gotchas.md](docs/handoff/gotchas.md#moved-from-handoffmd-on-2026-12-12).
- Mixins on methods NeoForge overloads must name the full descriptor, or a required injection crashes every client (#519; [gotchas](docs/handoff/gotchas.md)).
- A mixin class may hold no non-private static field or method (except `@Shadow`/`@Overwrite`): Mixin refuses it, construction fails, no mod gets its registry events, and the game dies later in some other mod (5 Dec: Immersive Armors' "Registry is already frozen"). Always read `latest.log` for the first FATAL/ERROR before blaming the mod in the stack. `tools/pack-audit/mixin_statics.py` checks it ([#2283](https://github.com/cybersicilian/exilecraft/issues/2283)).
- Carry On lifts any block entity on sneak + use with both hands empty, before the block's own listener or `useWithoutItem` sees it. A block whose sneak-use is its own verb goes in `#exile:sneak_use` (its mod's `data/exile/tags/block/sneak_use.json`), which Carry On refuses ([#1867](https://github.com/cybersicilian/exilecraft/issues/1867)).
- Another session's fast-forward of the shared checkout can lose your uncommitted edits there; check `git reflog` if work vanishes ([gotchas](docs/handoff/gotchas.md)).
- `build.py --index DIR` rewrites every family's generated files, so a partial index empties the rest; `regen.sh` with `REGEN_ALLOW_MISSING` plus carrying the missing families back is the workaround until #697 ([gotchas](docs/handoff/gotchas.md)).
- The toolchain builds on Ian's Mac (#2 closed). The cloud cannot reach maven.neoforged.net, so compile through the Mac session. The template's versions come from the official MDK-1.21.1-ModDevGradle; Gradle wrapper is 9.2.1.
- A mod that compiles `libs/exile-rules` in and loads exile_core at runtime clashes on its package; use `compileOnly` plus `localRuntime` exile_core, as Frontier does ([gotchas](docs/handoff/gotchas.md)).
- A worktree or branch that seems to have vanished may be in `refs/backup/worktrees/<name>` or `refs/backup/branches/<name>` (30 Nov cleanup): `git worktree add <dir> refs/backup/worktrees/<name>` restores the snapshot, uncommitted files included.
- Never `./gradlew --stop`: it kills every session's builds. Jars rewritten under a running game: fixed, d7790d0d ([gotchas](docs/handoff/gotchas.md)).
- A roofed GameTest (the default, `skyAccess = false`) has a barrier ceiling, so a heightmap read over it hits the roof: a walker set down "on the surface" walks the roof. Give tests that set things down or read the top block `skyAccess = true` ([#1985](https://github.com/cybersicilian/exilecraft/issues/1985); likely part of [#1995](https://github.com/cybersicilian/exilecraft/issues/1995)).

## Decisions

- 2026-12-26 · #3641 keeps the actual return height on the trip. Crouching empty-handed recovers an old or damaged marker at the origin. The server retains the address until transfer succeeds.

- 2026-12-26 · [Spares, grazing and freight](docs/progression/DESIGN-CALLS.md#spares-grazing-and-freight-2026-12-26) use existing stock and species data. A displayed action belongs to one conversation. A receipt ends it to prevent duplicate clicks from reversing the transfer.

- 2026-12-26 · Separate paid construction inventory from public or mobile chests. A funded workpiece is consumed when the matching builder succeeds. A hand carrier takes the actual goods and a saved quote. Read the 1.3.16 client data with `python3 tools/progression/route_costs.py` on Python 3.11+. Bulk ethanol doubles the yield at the same 400 recipe ticks.
**2026-12-23 · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573)**. Core's LocalMobCapMixin reuses the last nearby-player list within a single spawn calculation and skips an intermediate table resize on larger scans. Local javac and tools/perf/SpawnLookupBench passed. In three JVMs the synthetic radius-8, five-category scan made 356 vs 1,145 map calls and used 21–29% less CPU. Smaller one-category scans cost up to 0.56 µs extra. No pack build or in-game measurement yet.

- 2026-12-23 · #3698. A remount can change the device number. Allow this only after reading the same file and matching its saved digest. Keep old markers unchanged and require exact legacy identity with readable gzip before rotation.

- [December 18–20 decisions](docs/handoff/decisions-2026-12-18-20.md) include the earlier mob-cap, settlement, equipment and client choices.

- 13 December decisions (moved 2026-12-15, #958 hand-off): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#13-december-moved-2026-12-15).
- 11–12 December decisions (moved 2026-12-15): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#moved-2026-12-15).
- [December 10–11 decisions](docs/handoff/notes-2026-12-11.md#decisions) include settlement systems, biomes, gems, endgame mods, ore and fittings.
- Older long entries: [docs/handoff/decisions-moved-2026-12-10.md](docs/handoff/decisions-moved-2026-12-10.md).

- Older decisions: [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md).
## Deltas

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-12-27 08:47 MST** · codex-mcp-client · `main` `c59bf1e`→`e5f3a58` (20 commits) · `h-bdbebf` — #3573 advancement polling 315e5a9ccd reduced modeled slot visits from 17,138 to 5,084 and earned lookups from 1,926 to 964. Offline walk passed. **Next:** Verify join, incremental awards, reload and timing on the alpha dedicated server. **Decided:** Scope literal counts to a single read and reuse resolved holders. Keep complex matches and deferred checks intact.
- **2026-12-27 08:45 MST** · codex-mcp-client · `main` `c59bf1e`→`35ddca9` (18 commits) · `h-9864ff` — #3573 d9f6342980 reuses hint journal headlines within a frame. Four open entries wrap 7→4 times for a process or 6→3 for plain text. 7,668 offline draw traces and click bounds matched with stubbed fonts and graphics. **Next:** Alpha owner to build and compare matched focused frames, station switches, wrapping and chat clearing. No game or build here. **Decided:** Keep wrapping local to each frame to reflect font and language changes. Lens tracking is opt-in. Left the concurrent HANDOFF edits unstaged by this lane.
- **2026-12-27 08:42 MST** · codex-mcp-client · `main` `c59bf1e`→`fe2aca3` (11 commits) · `h-bac566` — #3573 kiln yard 628999a652 skips 1,014 block entity probes per waiting or blocked decision. Eight waiting stacks need 16 recipe calls instead of 72 per board read. Offline model matched 1,023 cases. **Next:** Rolling build owner to run KilnYardGameTest and profile matched burning kilns. Uncompiled here. **Decided:** Reuse duration only within one board read to respect changed loads and recipes.
- **2026-12-27 08:41 MST** · codex-mcp-client · `h-96022f` — #3573 Hoplite sight checks fell from 680 to 20 over ten simulated clear throws. **Next:** Rolling build owner to compile, verify javelins against changing cover and profile matched encounters.
- **2026-12-27 07:56 MST** · me · `ej/20261227-075529-d91392` at `96280ec`, no commits · `h-25ab01` — Investigated #3601 sky-city Wayworks integration and documented deterministic fallback and placement constraints; implementation remains open. **Next:** Implement bounded Wayworks sky building and garden feature templates, preserve founding and dwellers, and verify in a world with start timings under #3601. **Decided:** Do not add synchronous per-building helper waits to sky starts; a helper-independent fallback is needed.
- **2026-12-27 07:37 MST** · codex-mcp-client · `main` at `f9cfd0c`, no commits · `h-4843f9` — Retired 91 of 300 linked Exilecraft checkouts after exact integration into main and the local origin/main tracking ref. Rechecked retained branches, Git registrations and Exo continuation records. Archived the superseded handoffs for #1476 and #3447 with their histories. No game code changed. **Next:** Keep 209 remaining checkouts. Of these, 163 lack exact integration, 26 have Git locks and 20 have other local state, work assignments or build evidence. Use work/retire/retained.tsv in the 2026-12-26/for-f maintenance workspace for individual conditions. Work on main under the project rules. **Decided:** Kept all branches and unresolved handoffs. Verified recovery copies for ignored files before removing eligible trees. No force, branch deletion, game launch or build.
- **2026-12-26 20:53 MST** · codex-mcp-client · `main` `f3cb360`→`0f8eca0` (2 commits) · `h-50ec31` — 0f8eca0ae and 341b12109 protect visible freight offers, species reports and Reach returns. A standing traveller must fit. Discard misplaced hints before display. Parsed 24 Java and four JSON files. No build. **Next:** #3091 #3341 #3303 #3641. On the next requested build exercise one-use Take, field notes, old markers and scaled clearance. Try a rapid return before a delayed hint. Verify both door rotations in Survival. **Decided:** Keep receipts private. Require an exact offer. Clear spatial hints on dimension change without consuming the display interval. Preserve the 93 unrelated entries.
- **2026-12-26 19:09 MST** · codex-mcp-client · `main` `9adf5b8`→`04ea48b` (1 commit) · `h-a3f6fd` — 04ea48b2d records the exact return marker and verifies the arrival before consuming the trip. The five paths matched their expected contents. Java parsed, no build or game. **Next:** Under #3641 and #3303 run both RiftStabilizerGameTest orientations on the next requested build. Try a compass in either hand, a stacked decoy, reload before return, lost marker and refused teleport. **Decided:** Preserve a usable address on failure and require a deliberate recovery at the origin. Never place a block or load a chunk during a return check.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-26 18:34 MST** · codex-mcp-client · `h-4b2648` — Local source 3ea2fc196 includes the Caretaker transfer, regional herd rest and named freight settlement. **Next:** On the next requested build run TalkOffersGameTest, WakeSparesGameTest, SaltRestGameTest and CarryReceiptGameTest.
- **2026-12-26 09:56 MST** · codex-mcp-client · `h-e677d3` — Local source e63c8e889 includes the first-grove and fuel checks (02fae1cae), funded work and provision routes (98f55f9bf), tracks, Reaches, gearing, pins and delve readings. **Next:** At Ian’s next requested build, exercise #3580, #3091, #3341, #3641, #3300, #3297, #3450 and #2391.
- **2026-12-23 13:45 MST** · codex-mcp-client · `h-9493b7` — Verified all 92 NeoForge dependency files and shared 73 byte-identical copies on APFS in the detached exilecraft-build-9594e2f build at 9e2b2bd85. **Next:** Keep local world data and run evidence until their owner verifies a separate recovery.
- **2026-12-23 12:41 MST** · me · `h-fe168a` — Clarified the top face and required spacing in the #3699 Ledger text; regenerated localization and checked it. **Next:** Issue #3699 remains open: a Survival playthrough must compare plain and sneak-use and confirm loop, storage and keep credit; static-only scope did not run the game.
- **2026-12-23 12:32 MST** · me · `h-9619a0` — Corrected #3699 Stockpile Ledger instructions and regenerated localization; generator check passes. **Next:** Survival comparison and credit verification remain for #3699; static-only scope did not run the game.
- **2026-12-23 12:32 MST** · me · `h-904e34` — Clarified Act 0 alternate-route prerequisites and added model regression checks for #3700. **Next:** Run an alternate route in Survival; inspect Ledger and Wayfinder at the stall, verify actual milling or windmill production and Act 1 opening.
- **2026-12-23 12:13 MST** · codex-mcp-client · `h-373e8a` — Rebuilt Exile Core (63 tests passed) and installed the 468 sprites and trait groups from 8086a14ed and 19678654c in fg27-test-all. **Next:** Ready for normal play.
- **2026-12-23 11:46 MST** · codex-mcp-client · `h-b35b91` — Filled all 438 missing skill and Growth icons. **Next:** No Gradle build or client run for this art change. **Issues:** closed #3701.
- **2026-12-23 11:18 MST** · codex-mcp-client · `h-3ff189` — Grouped 30 active written boons and supplied their sprites. **Next:** Check Traits in the next requested game build. **Issues:** opened #3701.
- **2026-12-23 10:51 MST** · codex-mcp-client · `h-33756b` — Reduced repeated spawn lookups for #3573. **Next:** Verify mob caps with moving players and profile matched saves.
- **2026-12-23 10:42 MST** · codex-mcp-client · `h-5daacc` — Checked the installed Landfall advancement graph and created the launch playtest sheet. **Next:** Run #3337 blind on the release candidate. **Issues:** opened #3699, #3700.
<!-- /composite:deltas -->

Detailed recent deltas are preserved in [the 2 December archive](docs/handoff/pack-state/94-handoff-deltas-2026-12-02.md) and `ej handoff log`.

## Updating this document
