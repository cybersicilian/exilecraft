# Handoff

**Last updated:** 2026-12-20 21:50 MST, by me: Select current client level for DH loaded-edge coverage (#3588) Earlier hand-offs are under Deltas and in `ej handoff log`.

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
- `tools/globe/`: a 3D cutaway globe of the layered world, which is also the reference implementation for generating on the sphere (published at https://claude.ai/artifact/BRTMUD33KUadDoFV4zAWBU). `tools/globe/preview.sh` serves it; `node tools/globe/stats.mjs <seed>` prints generation stats; its README maps each module to the pack class it mirrors.
- `tools/wiki/`: the Starfall Wiki, static pages (one HTML file per page, PNG icons, search index loaded on first search) built by `build.py` → `sitegen.py`, deployed to https://cybersicilian.github.io/exilecraft/ from `main` by `.github/workflows/wiki.yml`; see its README.
- Ian's local checkout: `~/Documents/Projects/exilecraft`. The old `~/Documents/Projects/friendsgiving-mc-27` path is a symlink to it (moved 2026-11-30), so older worktrees and scripts still resolve. Modlab workspace: `~/Documents/Projects/modlab`.

## Current state

**Loaded-edge fog [#3588](https://github.com/cybersicilian/exilecraft/issues/3588) (12/20):** DH coverage selects the loaded wrapper for the current client level in multiplayer and every dimension; unavailable coverage stays unknown. DH 3.4.1 bytecode confirms its terrain repository resolves supplied loaded wrappers and distinguishes absent data from an unloaded world. Java is uncompiled and live client-only repository responses and fog behavior remain unverified; check server, Nether and Welkin, shader and DH combinations, fast flight and reopening.
**Commission windows [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) (12/20):** Dressing selects stocked period panes with a wall-family preference and the Wayworks helper replaces plain pane cells in commissioned templates. Eight generated farmhouse templates across four traditions and two pane choices passed a decoded-cell check; Java remains uncompiled and in-game billing needs verification.

**Abyss seabed siting [#3610](https://github.com/cybersicilian/exilecraft/issues/3610) (12/20):** Selected overworld seabed landmark sites reject open abyss columns and floors below y -44; vanilla monument starts reject open abyss columns. Java is uncompiled. Vent Field smoker, floor and sulphide mound features still need an overworld-only abyss guard; preserve Fathom smokers. Boot and placement audit remain blocked because game-slot cannot inspect processes in this sandbox.

**Winter Giant [#3381](https://github.com/cybersicilian/exilecraft/issues/3381) (12/20):** Existing seasonal giant, bestiary and rules tests are present. Target selection now considers only towns eligible for an invasion, preventing an unwatched larger town from blocking a watched one. Three pure rules tests passed with a standalone Java harness; Legends integration is uncompiled and its GameTest and in-game encounter remain unverified. Invasions require a player within 128 blocks, despite the giant rules' 512-block selection range; assess that constraint in the game check.

**Provocations [#3375](https://github.com/cybersicilian/exilecraft/issues/3375) (12/20):** Threshold checks pass; warning precedes spawns, hunting counters are per species, and only player kills provoke. Java integration is uncompiled; grove warden, species-specific predators, hive/jelly, machine integration and spawns need implementation or in-game verification.

**Mob affixes [#3373](https://github.com/cybersicilian/exilecraft/issues/3373) (12/20):** Act gating and metal targeting fixed; data checks pass. Java uncompiled; multi-trait tells and Charged need game verification.

**Glasswort [#3350](https://github.com/cybersicilian/exilecraft/issues/3350) (12/20):** Added campfire burning to ChemLib soda ash; existing marsh placement, lab route and glass flux are linked. Data checks pass. Installed-mod reuse audit and in-game placement and recipe verification remain; no game was launched.

**Mob scaling [#3521](https://github.com/cybersicilian/exilecraft/issues/3521) (12/20):** Runtime work remains; [details](docs/handoff/mob-scaling-2026-12.md).

**Cybernetics Interface [#3554](https://github.com/cybersicilian/exilecraft/issues/3554) (12/20):** Remote use now shares the empty-hand gesture packet and checks its conditions on the server. Java is uncompiled; game-slot process inspection was denied, so verify an implanted player with Interface can use a terminal five blocks away and check the negative cases before closing the issue.

**Generated quays [#3507](https://github.com/cybersicilian/exilecraft/issues/3507) (12/20):** Investigation only; placement and late sea-lane integration remain. [Details](docs/handoff/wayworks-2026-12.md).

**Keel Widow [#3508](https://github.com/cybersicilian/exilecraft/issues/3508) (12/20):** Organ drop uncompiled; lure, bank, encounter, icon and verification remain. See `docs/bosses/32-keel-widow.md`.

**Element roads [#2782](https://github.com/cybersicilian/exilecraft/issues/2782) (12/20):** Recipes and gem matching wired; Java uncompiled and game verification remains. [Details](docs/handoff/current-state-archive.md).

**Sky critter art [#2785](https://github.com/cybersicilian/exilecraft/issues/2785) (12/20):** Models, concept sheets and client verification remain. [Details](docs/handoff/current-state-archive.md).

**Strikefields [#3299](https://github.com/cybersicilian/exilecraft/issues/3299) (12/20):** Storm gating and Weather2 configuration added; integration and in-game verification remain. [Details](docs/handoff/current-state-archive.md).

**Twilight map cuts [#3512](https://github.com/cybersicilian/exilecraft/issues/3512) (12/20):** Ledger check passes; atlas play checks and map decisions remain. [Details](docs/handoff/current-state-archive.md).

**Cloud underside [#3491](https://github.com/cybersicilian/exilecraft/issues/3491) (12/20):** Interpolated mountain distances and added smooth variation to the outer closure fade while preserving the closed core. Java and the new regression test are unbuilt; the game-slot guard could not inspect processes, so the required y~70 mountain screenshot and visual acceptance remain open.
**Olsyippius templates [#3480](https://github.com/cybersicilian/exilecraft/issues/3480) (12/20):** Investigated placement and recorded the four pieces’ coordinates and integration constraints in `docs/places/olsyippius.md`. All four designs, templates, placement changes and in-game checks remain open; quarter templates are not currently placed by `Capitals.lay`.

**Thrummother visuals [#2659](https://github.com/cybersicilian/exilecraft/issues/2659) (12/20):** Verification remains open. [Details](docs/handoff/current-state-archive.md).

**Skill Ponder [#3238](https://github.com/cybersicilian/exilecraft/issues/3238) (12/20):** All 163 skills have generated scenes and `--untold` reports zero. Corrected the Notice Board card scene and regenerated the stale Mining skill scene; both Ponder generator checks pass. Skill-page playback still needs an in-game check; no client was launched. Keep #3238 open.
**Fantasy atlas [#3207](https://github.com/cybersicilian/exilecraft/issues/3207) (12/20):** Border fix unbuilt; bundle integration and game check remain. [Details](docs/handoff/current-state-archive.md).

**Sea creatures [#3624](https://github.com/cybersicilian/exilecraft/issues/3624) (12/20):** Individual creature issues and client checks remain open. [Details](docs/handoff/current-state-archive.md).

**Artefact summon art [#3355](https://github.com/cybersicilian/exilecraft/issues/3355) (12/20):** Dedicated summon entity types, animated models and textures are implemented but uncompiled and unverified in game; the game-slot process inspection was denied. See [current state detail](docs/handoff/current-state-archive.md).

**Framed town roofs [#3492](https://github.com/cybersicilian/exilecraft/issues/3492) (12/20):** Investigation only; generator and live-world verification remain. [Details](docs/handoff/wayworks-2026-12.md).

**Mossback [#2648](https://github.com/cybersicilian/exilecraft/issues/2648) (12/20):** Cog brass and plinth frame added; fitted parts, animation, tile, scorching, mound and in-game checks remain. Scoop cogs remain wood. Sound assets already exist.

**Resident outfits [#2995](https://github.com/cybersicilian/exilecraft/issues/2995) (12/20):** The Wallwright and Hollowed defector have distinct generated wide and slim outfit parts, registered in the look kit. `python3 tools/skins/build.py --check` passes; in-game appearance has not been checked.

**Starforge transfer [#2987](https://github.com/cybersicilian/exilecraft/issues/2987) (12/20):** Verification remains open. [Details](docs/handoff/current-state-archive.md).

**Fossils [#2531](https://github.com/cybersicilian/exilecraft/issues/2531) (12/20):** Naming passes on pinned jar; cut globs expanded and dig-site fossils added. Acquisition cuts, generation and in-game checks remain; see [detail](docs/handoff/current-state-archive.md).

**Seed packet tests [#3525](https://github.com/cybersicilian/exilecraft/issues/3525) (12/20):** Module GameTest remains unverified. [Details](docs/handoff/current-state-archive.md).

**Annal epic [#3163](https://github.com/cybersicilian/exilecraft/issues/3163) (12/20):** Implementation is underway; factory integration, parity and performance gates remain open. See the [Annal hand-off](docs/handoff/annal/README.md).

**Windmill [#2700](https://github.com/cybersicilian/exilecraft/issues/2700) (12/20):** Verification and remaining sound and worldgen work are open. [Details](docs/handoff/current-state-archive.md).

Annal U1 [#3165](https://github.com/cybersicilian/exilecraft/issues/3165): kernel tests and renewed receipt pass; world-size rollback timing, law acceptance and waist freeze remain. [Evidence](docs/handoff/annal/README/01-pick-it-up-cold-six-steps.md).

**Gorse [#3266](https://github.com/cybersicilian/exilecraft/issues/3266) (12/20):** Static checks pass; compilation and game verification remain. [Details](docs/handoff/current-state-archive.md).

**Rock flour [#3271](https://github.com/cybersicilian/exilecraft/issues/3271) (12/20):** Existing find and polish integration inspected; gameplay verification remains open.

**Tar pits [#3273](https://github.com/cybersicilian/exilecraft/issues/3273) (12/20):** Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Room verbs [#3305](https://github.com/cybersicilian/exilecraft/issues/3305) (12/20):** Database rules and snapshot updated; Rust checks pass, Java and live database verification remain. Worker eligibility needs reconciliation for unread deaths and moves. See [current state detail](docs/handoff/current-state-archive.md).

**Tepui endemics [#3275](https://github.com/cybersicilian/exilecraft/issues/3275) (12/20):** Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Realm trade [#1920](https://github.com/cybersicilian/exilecraft/issues/1920) (12/20):** Live trade and tests pass; history parity remains open. See [current state detail](docs/handoff/current-state-archive.md).

**Set pieces [#3241](https://github.com/cybersicilian/exilecraft/issues/3241) (12/20):** Role anchoring improved; focused Java check passed. Game verification and remaining semantics are open; see [current state detail](docs/handoff/current-state-archive.md).

- [#2310](https://github.com/cybersicilian/exilecraft/issues/2310): Realm letter delivery fixed; compile and verify in game. See [current state detail](docs/handoff/current-state-archive.md).

**Hollowed oath [#3308](https://github.com/cybersicilian/exilecraft/issues/3308):** Distance guard added; generated hall bounds and in-game verification remain. See [current state detail](docs/handoff/current-state-archive.md).

**Regional animals [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) (12/20):** Livestock exclusion added; compilation, GameTests and older livestock remain open. See [current state detail](docs/handoff/current-state-archive.md).

**Mob variants [#2182](https://github.com/cybersicilian/exilecraft/issues/2182) (12/20):** See [current state detail](docs/handoff/current-state-archive.md); implementation and verification remain open.

**Art audit #3629 (12/20):** See [current state detail](docs/handoff/current-state-archive.md); implementation remains at [#3629](https://github.com/cybersicilian/exilecraft/issues/3629).

**Realm trade [#1919](https://github.com/cybersicilian/exilecraft/issues/1919) (12/20):** See [current state detail](docs/handoff/current-state-archive.md).

**War engines [#1913](https://github.com/cybersicilian/exilecraft/issues/1913) (12/20):** See [current state detail](docs/handoff/current-state-archive.md).
**Realm siege [#1910](https://github.com/cybersicilian/exilecraft/issues/1910)** (12/20): Implementation and verification remain open; see [current state detail](docs/handoff/current-state-archive.md).

**Hollowing [#3244](https://github.com/cybersicilian/exilecraft/issues/3244) (12/20):** Heart placement added; compilation, gameplay and missing guarantees remain open. See [current state detail](docs/handoff/current-state-archive.md).

**Valkyrie Queen [#731](https://github.com/cybersicilian/exilecraft/issues/731) (12/20):** Challenge-order wrap fixed and focused Java check passed. Slice uncompiled and unbooted; complete the [Queen plan](docs/bosses/aether-side-bosses.md), ParryWindow GameTest and four-player check at #632.

**Long Noon [#3300](https://github.com/cybersicilian/exilecraft/issues/3300) (12/20):** Implementation and gameplay verification remain; see [current state detail](docs/handoff/current-state-archive.md).

**Stillwork [#3302](https://github.com/cybersicilian/exilecraft/issues/3302) (12/20):** Implementation and gameplay verification remain; see [current state detail](docs/handoff/current-state-archive.md).

**Sand-swimmer #2183 (12/20):** Reload test passed; remaining runtime and model work is in [current state detail](docs/handoff/current-state-archive.md).

**Sintering furnace #3294 (12/19):** Existing 6c7e4f02a adds the formed Act 9 furnace and marks the age built; its carbide cycle has not been compiled or run in-game. Explicitly remove the old CelesTech arc-furnace recipe ID alongside Superb Warfare blasting so another data source cannot restore it. `python3 tools/progression/ages.py --check` passes; #3294 remains open for runtime verification.

**Act 10 Reaches (12/19):** See [current state detail](docs/handoff/current-state-archive.md) for open verification and art issues.

**December 20 wave 10 checks:** See [current state detail](docs/handoff/current-state-archive.md); #3573 and #3636 remain open.

**Surveyor model #3162:** See [the detailed handoff](docs/handoff/surveyor-3162.md); client verification, sounds and crew remain open.

**December 19 checks:** See [dedicated and integrated checks](docs/handoff/dedicated-checks-2026-12-19.md); #3633 closed and #3573 remains open.

- [#3627](https://github.com/cybersicilian/exilecraft/issues/3627) closed; seed-3589 placement evidence is in [current state detail](docs/handoff/current-state-archive.md). [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) 713d178fc produced a locatable 583-piece Wind Shrine in a fresh four-pack world on seed 3589. The installed seed still yielded no plans in 61 eligible rolls.
- a4bd293a2 repairs 21 rejected boss loot tables ([#1484](https://github.com/cybersicilian/exilecraft/issues/1484)). Item names use encoded JSON strings. Painting and disc each have a pool. The generator check passed and non-trophy drops are unchanged.
- Earlier December 19 checks: see [current state detail](docs/handoff/current-state-archive.md).

Read prior states [Dec 12](docs/handoff/current-state-2026-12-12.md), [Dec 13](docs/handoff/current-state-2026-12-13-merge.md), [Dec 14](docs/handoff/current-state-2026-12-14.md) [Dec 15, closed work](docs/handoff/current-state-2026-12-15.md) and [Dec 15, implants, SCP, town growth, far terrain, vehicles, Wayworks survey, perks](docs/handoff/current-state-2026-12-15-more.md) first. Older paragraphs, more triage and the rest of the open work, moved out whole on 2026-12-18 to keep this file in its limit: [docs/handoff/overflow-2026-12-18.md](docs/handoff/overflow-2026-12-18.md).

**Art pass 12/19:** See [current state detail](docs/handoff/current-state-archive.md); individual art remains under [#3628](https://github.com/cybersicilian/exilecraft/issues/3628).

**Structures by place (12/19):** Offline checks passed; code-built structures remain under [#3632](https://github.com/cybersicilian/exilecraft/issues/3632). Details: [handoff archive](docs/handoff/structures-by-place-2026-12-19.md).

**December 17–18** — Town jobs, commissions, specialists, fishing, the Fathom, Welkin cities, relations and flags are described in [the December 17–19 archive](docs/handoff/current-state-2026-12-17.md). Start with [#3613](https://github.com/cybersicilian/exilecraft/issues/3613) and [#3618](https://github.com/cybersicilian/exilecraft/issues/3618) for towns, [#3589](https://github.com/cybersicilian/exilecraft/issues/3589) for cities and [#3617](https://github.com/cybersicilian/exilecraft/issues/3617) for the sea.

## Triage

- Agents, M, [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) — Repeat on a quieter Mac with matched saves, measure scheduling gaps, then isolate nearby-player mob caps, tag lookup and the late entity spike.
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

- December 20, 19:52 MST · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573). Buffer timings until exit and compare thread CPU to elapsed time alongside JFR. [#3644](https://github.com/cybersicilian/exilecraft/issues/3644). Keep the original grid and thinning for the parent and all eight expansions. [#3636](https://github.com/cybersicilian/exilecraft/issues/3636). Only refill empty frames that match the saved plot, position, role and orientation.
- December 20, 17:01 MST · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573). Record local entity counts, weather and host load beside frame and tick CPU. [#3496](https://github.com/cybersicilian/exilecraft/issues/3496). Recover the visual variants separately so deeper terrain sampling can be profiled before adoption. [#3644](https://github.com/cybersicilian/exilecraft/issues/3644). Keep standard frequency after 0/142 at full frequency. Optional expansions must still clear collision checks.
- December 20, 16:00 MST · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573). Retain the same scene and options and report thread CPU alongside elapsed frame time. Keep startup and loaded gameplay separate. [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) Diagnostic placement changes stay in disposable worlds until verified across seeds.
- December 20, 08:29 MST · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573), [#3636](https://github.com/cybersicilian/exilecraft/issues/3636). Use loaded section palettes and preserve closest-block tie order. Keep server CPU and elapsed ticks separate. Local solar midnight uses longitude with a darkness check because elevation alone misses seasonal nights. Gate impossible shrine chunks before Goety samples terrain. Preserve the active world link and keep provider calls off during tests.
- December 20, 06:02 MST · [#3573](https://github.com/cybersicilian/exilecraft/issues/3573), [#3636](https://github.com/cybersicilian/exilecraft/issues/3636). Index the audited families per reload. Give bestiary work a smaller slice during slow ticks and keep it advancing. The magnitude index preserves draw order across unsorted catalogs. The CelesTech adapter owns the brightness rule. Limit fresh drafts to available checks, retaining verified cache hits.

- 2026-12-18 · Ian: 15 tongues is "probably too many". None were cut; towns draw their home tongue from six regional ones only, and the nine tongues of mobs, factions and ruins stay at the edges. Merging the six down to three was held off (each species got its own starting tongue on 12/11).
- 2026-12-16 · Ian's Q1-Q7 (cards): late bosses take their act's health (Regent 5,400, Orrery 5,200, Warden 8,000, Wither 12,000); Apotheosis elites follow min(player act, place act); layer floors refuse the wrong pick outright (`SeamRefusal`); the Monument takes one Elder Guardian or the Ice Maze; town prices by ring (Wake 1, Settling 1.5, Frontier 3, Hardlands 8, Outlands 20, `RingPrices`); Wake chests 4-12 garnets, Settling 8-24; the stump's inlay 10 garnets a cell; yardstick gates bow 0.8, spell 0.7, stacked kit 1.5 (Acts 0-7). Tinkers arrow heads add no damage (traits only).
- 2026-12-16 · [#3555](https://github.com/cybersicilian/exilecraft/issues/3555) · A swing only adds: holding the button keeps its old rate, townsfolk and machines work at 1, and there is no XP bonus. Stations that already reward aim (knapping, carving, forge, assembly, cauldron) have no swing.
- 2026-12-15 · [#2375](https://github.com/cybersicilian/exilecraft/issues/2375) · Spatial IO sets a room in a bay in its plot owner's Cyberspace (rows south of the anchor, one bay per plot). An owner with no Cyberspace floor is refused. Players are never carried between their world and Cyberspace by the swap. Old captures stay in AE2's dimension. Details: DESIGN-CALLS § "Spatial IO is replaced by moving a build into Cyberspace".
- 2026-12-15 · [#2550](https://github.com/cybersicilian/exilecraft/issues/2550) · A sculpt is a script of game boxes (cut at block edges, no mixels) built and exported through Blender, not a free mesh. No GeckoLib where `FormLook`'s motions already move the part. Details: DESIGN-CALLS § "The formed machines are redone in Blender".
- 2026-12-15 · [#958](https://github.com/cybersicilian/exilecraft/issues/958) · Vehicle parts follow the family manifest: every wood variant with planks and a slab, and every metal variant. No rubber track (jungle planks) and no door steps (cut). Textures are recolours.
- 2026-12-15 · [#3451](https://github.com/cybersicilian/exilecraft/issues/3451) · The Wayworks far-terrain source is a config setting (`exile_wilderness-far-terrain.toml`), not a JVM flag. It defaults to CHUNKS until it draws structures ([#3535](https://github.com/cybersicilian/exilecraft/issues/3535)) and passes the seed-27 fit check. This keeps the 2026-12-13 call that guessed columns must not hide bridges and towns. Far sections with columns 4 blocks or narrower paint streams and banks. Coarser ones draw lakes only, because painting a box kilometres wide costs more than the streams it would show.
- 2026-12-15 · [#3520](https://github.com/cybersicilian/exilecraft/issues/3520) · Ian: "mobs should really feel minecrafty". Every wild mob holds to docs/plans/mob-rosters.md § "Mobs feel like Minecraft" (whole-pixel boxes, skins of 24 hard-edged colours; numbers moved 2026-12-16, vanilla-style motion, one plain idea, a verb that plays with blocks); `python3 tools/textures/minecrafty.py --check` before landing a model or skin, PixelLab skins included.
- 2026-12-15 · [#3519](https://github.com/cybersicilian/exilecraft/issues/3519) · A new mob gets a role, a span and a level band on its page and nothing else: health and damage come from the budgets by role, beads from the role, elite hosting from `mob_roles.json`. What makes it worth meeting is one threat verb with two answers, recorded as a problem in `problems.json`. Stand-in models come from a generator so PixelLab art can replace skins without touching code.

- 13 December decisions (moved 2026-12-15, #958 hand-off): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#13-december-moved-2026-12-15).
- 11–12 December decisions (moved 2026-12-15): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#moved-2026-12-15).
- [December 10–11 decisions](docs/handoff/notes-2026-12-11.md#decisions) include settlement systems, biomes, gems, endgame mods, ore and fittings.
- Older long entries: [docs/handoff/decisions-moved-2026-12-10.md](docs/handoff/decisions-moved-2026-12-10.md).

- Older decisions: [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md).
## Deltas

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-12-20 21:50 MST** · me · `ej/20261220-214757-15d0cc` at `9fc6b04`, no commits · `h-0d1267` — Select current client level for DH loaded-edge coverage (#3588) **Next:** Keep #3588 open: compile and check client-only DH responses and fog on multiplayer, Nether and Welkin; test Lantern and DH combinations, fast flight and reopening. **Decided:** Match loaded DH wrappers by client-level identity and leave missing wrappers and errors unknown.
- **2026-12-20 21:48 MST** · codex-mcp-client · `ej/20261220-214535-3b19b9` at `e60333e`, no commits · `h-16e02e` — Use local weather outlook for oarfish and attempt #3559 verification; rain guard passes. **Next:** Keep #3559 open: run requested Gradle tests and compiles, fresh-world tower/keep and saved choice checks, and all pack weather checks where build and game slots are accessible. **Decided:** Use the same local Sky.outlook forecast as the weather radio for the oarfish storm sense.
- **2026-12-20 21:46 MST** · codex-mcp-client · `ej/20261220-214504-5a6fcf` at `e60333e`, no commits · `h-1a6728` — Select period glass panes for commissioned buildings (#3622) **Next:** Keep #3622 open for Java compilation and in-game commission bill verification. **Decided:** Prefer wall-matched stocked period panes, falling back to a registered period pane; replace plain window cells at template output.
- **2026-12-20 21:45 MST** · codex-mcp-client · `ej/20261220-214352-d88706` at `e60333e`, no commits · `h-a2a611` — Guard selected seabed landmark sites and vanilla monument starts against open abyss columns (#3610). **Next:** Keep #3610 open: guard overworld Vent Field smoker, floor and sulphide mound features without disabling Fathom placements; compile and boot, then audit seabed placement heights. Game slot cannot inspect processes in this sandbox. **Decided:** Validate the selected landmark origin because the survey predicate does not filter its eventual choice; leave Fathom landmarks on their own floor.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-20 21:40 MST** · codex-mcp-client · `h-7d25ae` — Fix seasonal giant target selection to use invasion-eligible towns; verify existing pure rules tests and bestiary data (#3381). **Next:** Keep #3381 open for requested later build, WinterGiant GameTest and in-game verification, including watched-town range and target selection.
- **2026-12-20 21:38 MST** · me · `h-5bc676` — Add standalone check for shipped provocation thresholds (#3375) **Next:** Keep #3375 open: replace placeholder mobs with a grove warden and species-specific predators; implement hive and jelly; verify machine, spawn and in-game behavior.
- **2026-12-20 21:34 MST** · me · `h-661282` — Prevent skipped warnings and isolate hunting provocations by species (#3375) **Next:** Keep #3375 open: implement species-appropriate predators and actual grove warden and hive/jelly behavior; compile and verify machine and spawn integration in game.
- **2026-12-20 21:34 MST** · codex-mcp-client · `h-3728bf` — Correct affix act gating and Charged conductive armour detection (#3373) **Next:** Keep #3373 open: compile and verify multi-trait icons and telegraphs, and Charged against metal and nonmetal armour in game.
- **2026-12-20 21:28 MST** · me · `h-76ab9e` — Add campfire burning of glasswort into soda ash (#3350) **Next:** Keep #3350 open for full installed-mod reuse audit and in-game verification of Salt Marsh generation, campfire and glass recipe.
- **2026-12-20 21:21 MST** · me · `h-54f5ef` — List rare creatures per act in the content census **Next:** Keep #3521 open: implement rare budget and party scaling, look-at marker, act spawn packs and reader; verify spawn composition in GameTest.
- **2026-12-20 21:21 MST** · me · `h-bad805` — Verify existing sea blocks and require a pickaxe for manganese nodules **Next:** Keep #3349 open: implement a smooth overworld Trench biome depth offset compatible with ring slot sharing and Fathom; compile and verify placement and uses in game.
- **2026-12-20 21:20 MST** · codex-mcp-client · `h-0d31d5` — Route Cybernetics Interface remote use through the existing server gesture packet (#3554). **Next:** Keep #3554 open: compile and verify a crouched, empty-handed implanted player with Interface can use a terminal five blocks away; check missing perk, implant and blocked line of sight.
- **2026-12-20 21:16 MST** · me · `h-59629a` — Attempt power leech play check (#3533); game-slot process inspection denied **Next:** Keep #3533 open: run charged Oritech machine scenario where game-slot process inspection works, and verify seek, latch, effects, drain, release and retaliation.
- **2026-12-20 21:15 MST** · me · `h-96abaa` — Investigate generated town quay integration **Next:** Keep #3507 open: implement coastal and late sea-lane quay placement and verify feature, room, and BARGE behavior
- **2026-12-20 21:15 MST** · me · `h-2b3c45` — Add amp eel organ drop for Keel Widow **Next:** Keep #3508 open: build lure, Drowned Bank, swell and full fight, assets and verify trial and generation; replace organ placeholder icon
<!-- /composite:deltas -->

Detailed recent deltas are preserved in [the 2 December archive](docs/handoff/pack-state/94-handoff-deltas-2026-12-02.md) and `ej handoff log`.

## Updating this document
