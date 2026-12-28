# Handoff

**Last updated:** 2026-12-27 17:45 MST · Nightly .7 waiting for chat completion. Earlier hand-offs are under Deltas and in `ej handoff log`.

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

## Current state

**Sea towns [#3675](https://github.com/cybersicilian/exilecraft/issues/3675), 2026-12-27:** A deterministic bounded site-survey rule and fail-closed water-breather predicate are in progress. Offline model checks pass; they are not Java or worldgen execution. Integrate persisted selection, structure placement, founding and breathing; compile and visit/reload in game before closing.

**2026-12-27 · Tread roads [#3678](https://github.com/cybersicilian/exilecraft/issues/3678):** Bounded floor search, route and visited-waystation persistence, a loaded-block floor probe and an additive discovery hook are in source. Java GameTests cover pending, obstacles, limits, duplicates and reload but have not run; no JVM or Gradle was authorized. Path orchestration, Via Romana, lamps and caravans remain to be integrated. Resume h-35d2c8.

**2026-12-27 · Checkout maintenance.** Retired 91 clean, integrated Exilecraft checkouts and retained all branches. The 209 remaining linked checkouts include 163 without exact integration and 26 Git locks. Keep local changes and outstanding test assignments intact. See h-4843f9.

**2026-12-26 · Local main 0f8eca0ae.** [Plan](http://exo/office/o-6d8b58abd03c) · [Trials](http://exo/office/o-3c1053ab7bd4) · [Teams](http://exo/office/o-f47d9e8ff5bb). Caretaker spares, grazing rest, freight receipts and Reach returns. Check the standing body before entry. Hints follow the level. A Take expires with its page. 24 Java files parsed, 4 JSON checked, 93 other entries preserved. No Gradle or game.

**Act 0 alternatives [#3700](https://github.com/cybersicilian/exilecraft/issues/3700):** Guide descriptions and the act map now name later guide dependencies after alternate route credit; full-pack model regression checks cover the reported blockers and both final alternatives. Survival discovery, actual production and Act 1 opening remain unverified: the game-slot guard could not inspect processes in this sandbox.

#3701 · fg27-test-all installed. Verified 2,971 icons and 92 grouped traits.

#3573 · Spawn lookup passed offline. Boot pending.

[Landfall](http://exo/office/o-1bb1597d7059) · Act 1 reached in simulation only.

**2026-12-23 · [#3698](https://github.com/cybersicilian/exilecraft/issues/3698)**. Installer binds rollbacks to name, file identity and SHA-256. Retain changed, failed, pinned and ambiguous archives. Nine temporary-profile tests. No live install or build.

**Kitchen pot [#3132](https://github.com/cybersicilian/exilecraft/issues/3132):** Separate ingredient slots, correct output detection and cold clock; expanded GameTest unrun. Verify with and without FD; multi-serving containers and collection remain open.

**Person opinion [#2314](https://github.com/cybersicilian/exilecraft/issues/2314):** Not implemented; [plan](docs/plans/ck3-layer.md) records attribution constraints and build queue denial.

**Magnesium [#3536](https://github.com/cybersicilian/exilecraft/issues/3536):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Lighthouse [#3503](https://github.com/cybersicilian/exilecraft/issues/3503):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Afflicted garments [#3478](https://github.com/cybersicilian/exilecraft/issues/3478):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Narwhal [#3648](https://github.com/cybersicilian/exilecraft/issues/3648):** Details and remaining checks are in [recent work](docs/handoff/recent-work-2026-12-22.md).

**Third-party Fathom spawns [#3681](https://github.com/cybersicilian/exilecraft/issues/3681):** Inventoried all 11 configured creatures and inspected several native predicate methods in `docs/fathom.md` using SHA-512 verified pinned jars. Placement registration, inherited checks and natural spawning remain unverified; the game-slot guard cannot inspect processes. Complete inspection and collect client evidence per creature.
**Landmark ledger [#3696](https://github.com/cybersicilian/exilecraft/issues/3696):** Reconciled; [details and remaining play checks](docs/handoff/notes-2026-12-11.md).

**Sea farming art [#3506](https://github.com/cybersicilian/exilecraft/issues/3506) (12/21):** The pen float models now add a rope cradle using Exile Core’s fish-pot rope texture, with both fed states generated from `gen_sea_farming.py`; JSON and bounds checked. The eleven requested textures remain stand-ins and the float has not been inspected in game. Redraw the full set and review at 16 px and in a client before closing.

**Long Noon [#3300](https://github.com/cybersicilian/exilecraft/issues/3300):** See [current state detail](docs/handoff/current-state-archive.md).

**December 20 client and economy check:** See [current state detail](docs/handoff/current-state-archive.md).
**Overworld Abyssal Chasm [#3682](https://github.com/cybersicilian/exilecraft/issues/3682):** Disabled its Alex’s Caves biome placement and removed its explicit ring-pass entry; retained the biome for existing chunks. Pack hashes and Fathom spawn modifier data checked. New-world generation, existing-world reload and natural Fathom spawns remain unverified: game-slot process inspection was denied in this sandbox. Keep #3682 open; spawn verification also belongs to #3681.

**Fathom sound beds [#3687](https://github.com/cybersicilian/exilecraft/issues/3687):** All three biomes are added to AmbientSounds’ ocean region, with generated resources checked. Client listening and transitions remain open: the game-slot guard could not inspect processes in this sandbox.

**Fathom places [#3690](https://github.com/cybersicilian/exilecraft/issues/3690):** Six sea-floor structures have stage graph entries and progression ledger rows. The act 5 placement is organizational; depth, air and pressure are soft access constraints, not a boss flag. Generated maps and locate functions pass static checks; pressure bands and hull ratings remain under #3689, and in-game verification remains in the Fathom follow-up issues.

**Fathom pressure [#3689](https://github.com/cybersicilian/exilecraft/issues/3689), 27 December:** Fathom exposure and sounding use a seam-matching curve, the submarine has an inclusive 800-block rating, and periodic warnings identify exposure and the hull limit. Existing air refuge, decay and sealed-room sleep remain. Three offline data/contract checks pass; Java, actual hull flooding/leaks, crossing, riders, old saves and recovery have not been compiled or played. A damage/leak state is not wired: inspect the real submarine contract before implementing it. Details and verification cases in `docs/fathom.md`; keep the issue open.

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

Further open work and recent verification: [20 December current-state overflow](docs/handoff/current-state-2026-12-20-overflow.md).

Further work and its latest recorded status are in the [2026-12-20 status archive](docs/handoff/current-state-2026-12-20.md) and the linked issues.

Additional current work is recorded in [the current state archive](docs/handoff/current-state-archive.md).
Additional [weapon and mob, boss health and Dynamic Trees status](docs/handoff/current-state-2026-12-27-overflow.md).

## Current state

**2026-12-27 · [Nightly .7](http://exo/#/card/c-39a7a8) · [#3726](https://github.com/cybersicilian/exilecraft/issues/3726)** · Hold until all active chats finish per Ian. h-1a447c owns integration in 2026-12-27/so/work. .6 remains live. Changes through 37815e7cd include 15 rites, building sharing, rooms, 128 splashes, crystal guard and hints. Signed 105 runs Compact on the same pack.

**2026-12-27 · [Nightly .6](http://exo/#/card/c-4b4446) · [#3722](https://github.com/cybersicilian/exilecraft/issues/3722)** · Published [modpack 64f38a66c](https://github.com/cybersicilian/exilecraft/tree/modpack-v0.1.0-alpha.20261227.6) and [launcher 1.1.4 build 105](https://github.com/cybersicilian/exilecraft/tree/launcher-v1.1.4-b105). Inputs through 9d7d75ffa plus the preview world audit baseline. Later Plinth, Blueprint and sauna changes belong to a future release. Mac d0ee349d7cf4 verified 14,053 files. VPS requested 171ef9b0b235 and rechecked, then public Java status recovered. No direct VPS state read. Keep .5 rollback, private trial and the signed builds in ~/Documents/Codex/2026-12-27/ok/work. 1,124 tests passed, one replay skipped. #3714 clean with 470-entry index including Immersive Lanterns. #3721 audit passed. See [changelog](https://mc.iancaltabiano.com/changelog).

**2026-12-27 · #3725** · Below 15% humidity, [parched rooms](docs/rooms.md#parched-rooms) dry mud, roots, sponges and mossy masonry. Exposed fuels raise existing fire odds after three samples. 72 tests passed. No Gradle or game.

**2026-12-27 · MOTDs** · [128 title splashes](pack/config/fancymenu/assets/exilecraft_splashes.txt) redraw on menu reload. New private and playtest servers have two-line greetings. Existing private MOTDs and Chronicle loading lore stay intact. 22 pack tests and 128 font checks passed. No build or deploy.

**2026-12-27 · #3723** · Closed dry rooms cure wood on racks. Stair benches and heated pans make saunas. Damp now weathers joinery, bales, thatch, masonry and metals. See [rooms](docs/rooms.md). 84 tests passed. Pack unbuilt.

**2026-12-27 · [Launcher](launcher/README.md#play)** · Build 105 protects active, migration, rollback and pinned instances. Restore recovered all 445 test JARs. Updates follow the pack.

**2026-12-27 · [Drying rooms](docs/rooms.md#drying-rooms) · [#3719](https://github.com/cybersicilian/exilecraft/issues/3719)** · Plain flesh makes jerky, salted flesh cures to leather. Rehang below 30% for Dry Leather. Reinforced Travelers’ gear, pack panels, saddles and accessories. Shipped .6.

**2026-12-27 · [Damp cellars](docs/rooms.md#damp-cellars) · [#3720](https://github.com/cybersicilian/exilecraft/issues/3720)** · Humidity now ages exposed timber and soils and grows planted mushrooms. Honeycomb or pressed plant oil seals wood. 58 rules tests passed. Shipped .6.

**2026-12-27 · [Journal multiblocks](docs/multiblocks.md#plans-one-viewer-for-every-multiblock)** · Post-.6 Act 6 Blueprint uses UUID libraries and building-scale M1 codes. Run PlanGameTest (#3716).

**2026-12-27 · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Ian chose Experimental Auto on eligible packs at up to 8192 MiB. Offline .6 Mac title in 241 s at 7.56 GiB peak sampled RSS with 4 GiB heap, 12 full GCs. Standard 149 s at 18.86 GiB. No 8 GB hardware claim. Title labels checked in files only.

**2026-12-27 · [Foundry Keeper](docs/bosses/06-foundry-keeper.md)** · The Archivist requires the caller's own Act 4 or later and local night. Offline Java analysis and 264 simulated cases passed. Run FoundryGameTest on the next authorized build and check mixed-act visitors in [#3702](https://github.com/cybersicilian/exilecraft/issues/3702).

**2026-12-27 · [Multiblocks](docs/multiblocks.md) · [#3716](https://github.com/cybersicilian/exilecraft/issues/3716)** · 93151b74a gives Acts 0–10 53 formed families including 20 hand-fed machines and adds 50 optional Ledger goals. All 29 advancement tests passed. Cached rules accepted 352 rotated frames and rejected 1,880 gaps. Eight Java files passed offline type analysis. Built in .5. In-game checks pending.

**2026-12-27 · [Stories & favours](docs/dialogue/favours.md) · [#3702](https://github.com/cybersicilian/exilecraft/issues/3702)** · Legends adds 14 tracked favours, 41 species exchanges and local or parent renown. 19 isolated rule tests, 10 dialogue checks and cached Java type analysis passed. Built in .5.

**2026-12-27 · [#3715](https://github.com/cybersicilian/exilecraft/issues/3715)** · Esc → API Keys for owners and OPs. Test drafts and switch Jev, OpenAI or Claude live. Java 21 source analysis and two staging tests passed. Built in .5.

**2026-12-27 · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700)** · 145 Ledger directions revised. Skill goals name the level and how to train. Haunt Lantern uses the inlaid stump. Python checks and route walk passed. Built in .5.

**2026-12-27 · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700)** · Advancement recipes use a generated item index, pack grids in the wiki and live read-only examples in the Ledger. Eye of Air and Many Ribs include placement text. 26 Python tests passed. Focused wiki checks at 390 and 1280 px passed. Built in .5. Check Cumulonimbus before discovery and cycle the two First Spark outputs.

**2026-12-27 · Sacrificial Plinth [#3712](https://github.com/cybersicilian/exilecraft/issues/3712)** · [15 rites](docs/crafting-stations.md#heartblood-circle) including temporary allies, soul-bound gear and sky changes. Illustrated grimoire and v4 protocol. Unbuilt after .6. Offline checks passed apart from existing index drift.

**2026-12-27 · Brass Compass [#3713](https://github.com/cybersicilian/exilecraft/issues/3713)** · One at Shards and Steam or next login if missed. Use in open air for five metals or five surface biomes. Seven files type-checked against existing jars, ring data checked on three seeds, Acts 0–10 walked. Built in .5.

**2026-12-27 · [#3711](https://github.com/cybersicilian/exilecraft/issues/3711)** · Casting grips, pour and anvil cues. 86 rule paths passed. Built in .5.

**2026-12-27 · .5 rollback** · Stock 5464d77937f4 / f388de544ff4. Keep 2026-12-27/resu/work inputs and private RAM trial. [#3706](https://github.com/cybersicilian/exilecraft/issues/3706).

**2026-12-27 · [Field trials](http://exo/office/o-76e9617a04cd) · [#3705](https://github.com/cybersicilian/exilecraft/issues/3705)** · 9380797735 plate, smith, train, order and Delve. Ledger 8c06a6bf43. Frontier c125229a7f17 had four old hints. 7792ea9645 fixes Act 10 regeneration. 30 tests and 1,198 nodes passed. [Nightly .6](http://exo/#/card/c-4b4446) verifies packaged hints and play.

**2026-12-27 · Hints.** 326 hints, [36 clues](docs/history-skill.md), 9 new firsts. Tests passed before #3450. Cave-ins and discovery require upright floor-to-roof props. [#1352](https://github.com/cybersicilian/exilecraft/issues/1352) · Cinnabar, signals and power across game and web UI. Check `tools/lang/power_words.py --check-owned` and `--check MODS` against Nightly .4. Verified 768 labels and 149 manuals offline. Pre-existing #3716 stage and #3702 notice-board fixture drift unchanged. Next pack check names, manual links, narration and advanced tooltips under #3450.

[Earlier field trials and routes](docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#field-trials-and-routes) · [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) check Ledger in the pack. [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) needs two people from Wake to rejoin.

Prior alpha and server ZIP checks in 2026-12-27/break. Keep `refs/rescue/exilecraft-alpha-20261227-premerge` per #3704.

[#3573](https://github.com/cybersicilian/exilecraft/issues/3573) · Bundled advancement polling, kiln yard, HUD, Hoplite and wilderness search changes. Offline work counts only. Recheck join, reload, mixed kilns, projectile cover, target changes and matched frame and tick profiles. Check Create Jetpack reload, Curios slot and overlapping item tags on a second boot. Run KilnYardGameTest and the new FathomHeightGameTest (#3692).

**2026-12-27 · [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) · [Guide](http://exo/office/o-c1b2032003f6) · [NPCs](http://exo/office/o-769f42c51b43).** aefaf894a4 in alpha 44f91ba79 adds 465 replies, 99 personal hints, 36 lessons, town growth advice, reserves and paid deliveries. [Checks](docs/dialogue/neighbours.md) passed including 5 GameTests. Two-player Survival remains open. Local [personal stories](docs/dialogue/neighbours.md) add 1,085 choices across 31 roles with next-day rapport. Offline checks passed. GameTest pending.

**2026-12-27 · [#3707](https://github.com/cybersicilian/exilecraft/issues/3707)** · [Contabo](server/README.md) requested f388de544ff4 at 16:00:52 MST, reconfirmed 16:01:05, closed admission and reopened 16:07:07. Previous a050b04262af. Public status lacks running SHA. [#3708](https://github.com/cybersicilian/exilecraft/issues/3708). Pod overflow uses safe hall floor locally. Run WakeArrivalGameTest (#3337). Stopped backup tested. QA 28d61da292c8 unbootable. Rollback simulated.

**2026-12-27 · [#3706](https://github.com/cybersicilian/exilecraft/issues/3706)** · [Player site and release notes](docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#player-site-and-release-notes-27-december).

**2026-12-27 · [#3703](https://github.com/cybersicilian/exilecraft/issues/3703)** · [Launcher](launcher/README.md) 1.1.3 build 104 superseded by signed 105. Site favicon and native icons match. Verified all downloads, 1.1.0 upgrade and Apple silicon Dock. Existing installs need a fresh download for Finder or Explorer. 2026-12-27/the/work/release has receipts, for/work/release holds 103. Roll forward only. No OS publisher signatures. Receiver offline.

**2026-12-27 · [Fathom and roads](docs/handoff/current-state-archive/01-current-state-detail.md#fathom-and-roads)** · #3675/#3676 sea founding, #3686 deep fishing and #3678 caravans await real tests. Keep paving disabled where provenance is unknown.

**2026-12-27 · Checkout maintenance.** Retired 91 clean, integrated Exilecraft checkouts and retained all branches. The 209 remaining linked checkouts include 163 without exact integration and 26 Git locks. Keep local changes and outstanding test assignments intact. See h-4843f9.

2026-12-27 #1733 #3701 [#3285](https://github.com/cybersicilian/exilecraft/issues/3285) · 41 icons, 497 layers, 256,400 recipes. Export checks client JARs via pack/tools/verify_sprites.py. Check live in .6 (#3722).

[Landfall](http://exo/office/o-1bb1597d7059) · Act 1 reached in simulation only.

[Earlier checks before Nightly 5](docs/handoff/current-state-archive/03a-earlier-checks-before-nightly-5.md#earlier-checks-before-nightly-5) · Installer, kitchen, combat, landmarks, Fathom and Tread.

Further current-state details: [current state archive](docs/handoff/current-state-archive.md).

## Triage

- Blocked, L, [#3726](https://github.com/cybersicilian/exilecraft/issues/3726) — Wait for chats, then verify paired .7, both profiles and rollback.

- Blocked, S, #3725 — Next requested pack build: verify dry materials, fire odds and recovery.
- Blocked, S, #3723 — Next requested build: verify curing, sauna and damp transitions in survival.
- Blocked, S, [#3719](https://github.com/cybersicilian/exilecraft/issues/3719) — Verify racks, pans, armor and packs at the next build.
- Agents, M, [#3724](https://github.com/cybersicilian/exilecraft/issues/3724) — Recheck 40 station clashes on the release index.

- Blocked, S, [#3720](https://github.com/cybersicilian/exilecraft/issues/3720) — Next requested full-pack build, run the three DampRoomsGameTest cases and check seal persistence.

- Human, M, [#3722](https://github.com/cybersicilian/exilecraft/issues/3722) — Check .6 title, join, hover, ordinary play and rejoin (#3708, #3710).

- Agents, M, [#3721](https://github.com/cybersicilian/exilecraft/issues/3721) — Audit clean. Exercise choices and verify full Checks on main.

- Human, M, [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) — Measure multiplayer headroom on a physical 8 GB Windows PC.

- Human, M, [#3716](https://github.com/cybersicilian/exilecraft/issues/3716) — Check machine credit, blueprint migration, M1 sharing and drones.

- Human, S, [#3715](https://github.com/cybersicilian/exilecraft/issues/3715) — On Nightly .6 verify owner, OP, denied guest and live key changes.

- Human, S, [#3712](https://github.com/cybersicilian/exilecraft/issues/3712) — Check the grimoire at game scale and verify two-player soul ownership, summons and weather.

- Human, S, [#3713](https://github.com/cybersicilian/exilecraft/issues/3713) — On Nightly .6 follow Lead, Silver and Dissonance with two players and verify private arrows and one gift per player.

- Human, M, [#3711](https://github.com/cybersicilian/exilecraft/issues/3711) — On Nightly .6 lift a partial melt, pour and forge a blank unaided. Check aim and heat on two clients.

- Agents, M, [#3710](https://github.com/cybersicilian/exilecraft/issues/3710) — Validate container hover and rejoin on .5 through Exilecraft.

- Agents, M, [#3708](https://github.com/cybersicilian/exilecraft/issues/3708) — Verify entry and rejoin on the paired release, then check the running SHA and split packet ID.

- Human, M, [#3705](https://github.com/cybersicilian/exilecraft/issues/3705) — On .6 check cold and rotated landings, wrong-slot gear, 11/12-car splits, two last sellers, a stale character prompt and the .5 board, tracks, freight and fork cases.

- Human, M, [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) — Try the Wake Hall and How’s the town? with two Survival characters. Check personal marks, one paid delivery, household holds and [favour receipts](docs/dialogue/favours.md) after restart.

- Human, M, [#3707](https://github.com/cybersicilian/exilecraft/issues/3707) — Test direct join with a second authenticated account and confirm provider backups. Rehearse off-host restore and a second approved release on disposable data.

- Human, M, [#3706](https://github.com/cybersicilian/exilecraft/issues/3706) — Verify Nightly .5 and rollback with players before promoting stable. Never use TPD.

- Owners, M, [#3704](https://github.com/cybersicilian/exilecraft/issues/3704) — Reconcile each recovered file with its owner and latest main before applying it.
- Human, M, [#3703](https://github.com/cybersicilian/exilecraft/issues/3703) — Verify first launch on clean Windows and Mac, personal signing, signed-in Multiplayer entry and world rollback.

- Agents, M, [#3580](https://github.com/cybersicilian/exilecraft/issues/3580) — Run construction reserve, poster and fixed-stock tests. Confirm a stale offer cannot pay.
- Agents, M, [#3091](https://github.com/cybersicilian/exilecraft/issues/3091) — Close and reprice a load. Reject its old Take. Reload a partial slip and reject duplicate pay.
- Human, M, [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) — Start Survival, share a spare, mill flour, open The Tolling Ring and rejoin. Record unaided stalls.
- Agents, M, [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) — Test tall and wide visitors, both rotations, a blocked door, decoys and a quick return before a hint.
- Agents, M, [#3341](https://github.com/cybersicilian/exilecraft/issues/3341) — Check field notes, species, region edges and salt attraction on expiry.
- Agents, S, [#3699](https://github.com/cybersicilian/exilecraft/issues/3699) — Teach plain use for posts and verify against whittling.
- Agents, M, [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) — Play alternate routes through Mossback on the alpha. Verify the press, cupel, heart credit, join and rejoin without grants.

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
the pack ships as one `.mrpack`: `pack/tools/export.sh` (builds the Exile mods and the Tide fork, rebuilds the shader zip, and bundles the jars packwiz can't pin as `overrides/mods`; `SKIP_BUILD=1` reuses built jars) writes `dist/Exilecraft-BC27-<version>.mrpack`. `cd pack && packwiz modrinth export` alone leaves out every Exile mod. Server boot test: `pack/tools/boot-test.sh` (Mac; needs packwiz and network). Client: import the `.mrpack` from `pack/tools/export.sh` into Prism Launcher, or point a Prism instance's pre-launch command at packwiz-installer-bootstrap with `pack/pack.toml`. Private Linux hosting is documented in [server/README.md](server/README.md). No host has been provisioned.

## Open work

- [#3726](https://github.com/cybersicilian/exilecraft/issues/3726) · Reconcile #3709 follow-up and artwork with the [chat list](http://exo/#/card/c-39a7a8) before tagging.

- [#3725](https://github.com/cybersicilian/exilecraft/issues/3725) — DryRoomsGameTest and survival fire checks.
- [#3723](https://github.com/cybersicilian/exilecraft/issues/3723) — Run room and rack GameTests plus survival checks.
- [#3719](https://github.com/cybersicilian/exilecraft/issues/3719) · Run DryingRackClimateGameTest, SaltPanGameTest, TextileRoomGameTest and PartBuilderByHandGameTest. Check armor layers and loom recipes in Survival.
- [#3724](https://github.com/cybersicilian/exilecraft/issues/3724) · Resolve pre-existing recipe clashes until check_duplicate_recipes.py passes.

- [#3720](https://github.com/cybersicilian/exilecraft/issues/3720) · Verify wet and dry cellars, Spawn decay, mushroom beds and survival oil handling after a save and reload.

- [#3722](https://github.com/cybersicilian/exilecraft/issues/3722) · [Released](http://exo/#/card/c-4b4446). Verify the remaining live player and device checks before any support claim.

- [#3721](https://github.com/cybersicilian/exilecraft/issues/3721) · 716553790 and gameplay fixes cleared the audit. Check interactive choices and the rest of CI.

- [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Measure both multiplayer entries, tooltip, ordinary play and system pressure on 8 GB Windows hardware. Keep the automatic low-memory mode experimental until verified.

- [#3716](https://github.com/cybersicilian/exilecraft/issues/3716) · Run HandProcessGameTest, GreenhouseLadderGameTest and CloningVatGameTest with Frontier. Verify all acts in Survival, including remote client and rejoin.

- [#3715](https://github.com/cybersicilian/exilecraft/issues/3715) · Run ApiKeysTest and OpenAiWriterTest, then verify model probes, isolation, rotation and writing on integrated and dedicated hosts. See [host settings](docs/exile-ai.md#server-api-keys).

- [#3712](https://github.com/cybersicilian/exilecraft/issues/3712) · Run HeartbloodAltarGameTest with Frontier and Iron’s. Test v4 on paired client/server, soul binding and rejoin, safe spawning and expiry, vanilla and Weather2 sky, cancellation, chalices and boss tray.

- [#3713](https://github.com/cybersicilian/exilecraft/issues/3713) · Run CompassBearingGameTest and paired Survival checks, including full inventory, rejoin and Waymark.

- [#3711](https://github.com/cybersicilian/exilecraft/issues/3711) · Run CrucibleGameTest with Tinkers, CopperCastingGameTest, ForgeGameTest, CastAndFoldGameTest and ForgeHeatGameTest. Check both practice kits, including a cold strike, short pour and mid-draw reheat.

- [#3710](https://github.com/cybersicilian/exilecraft/issues/3710) · .3 crashed on ContainerScreen hover after live play. CuriosCompat now checks occupied slots individually and skips missing bridge mappings. Recheck chest and gear hover and login twice. See 2026-12-27/ple/work/hotfix.

- [#3708](https://github.com/cybersicilian/exilecraft/issues/3708) · .3 joined live at 14:50 MST, 29.34s to in-game, local player and overworld synced, 16 advancements and character creator visible. Ian created the character and played until #3710. Mac .5 matches 391 shared JARs and 13,401 pack files in the published archive. Both joins on .5 and a VPS receipt remain open. See 2026-12-27/ple/work/{fix,live5}. Use Exilecraft only and coordinate with #3709 before play.

- [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) · Check alternate opening routes in the [Survival guide](http://exo/office/o-fe5ba64ffd76) with two players.

- [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) · [Player checks](docs/dialogue/neighbours.md) cover the Caretaker, trade memory, speech, visitor permissions, confirmed orders and saved stock levels. Run FavourGameTest.chalkAndCopper and [check parent credit](docs/dialogue/favours.md) on the next requested build.

- [#3707](https://github.com/cybersicilian/exilecraft/issues/3707) · [VPS acceptance](server/README.md) — Confirm signed-in play, recovery from backup and real idle update, failed trial and manual rollback on a disposable world. Keep production separate.

- [#3706](https://github.com/cybersicilian/exilecraft/issues/3706) · Use the isolated operator profile in the 2026-12-27 exil Codex workspace (work/private-cloud, XDG_CONFIG_HOME and owner.json). Preserve its keys outside Git. The owner replaced account gating with copyable launcher access. See [operator guide](launcher/delivery/README.md) for rotation, suspension and rebuilding. Publish with the current checkout or paired operator ZIP from i-want-an-exilecraft-server-please. Older deployments drop the server route. Share only Exilecraft-Player.zip.

- [#3704](https://github.com/cybersicilian/exilecraft/issues/3704) · Keep refs/composite/kept/77e0e338f… (46 tracked) and 91d7a6153… (47 untracked in its third parent). Verified against 93 starting digests after concurrent merges. No blanket restore.
- [#3705](https://github.com/cybersicilian/exilecraft/issues/3705) · On the next requested build, verify coupling splits, wool pairs, equipment slots and one shared deed. Check 5 delivered, 3 lost, 2 remaining. Repeat on a legacy save with ten earlier sacks, six outside view. Expect 12 after reload and two counts. Write-off and refill wait for all census chunks.
- [#3506](https://github.com/cybersicilian/exilecraft/issues/3506), [#3497](https://github.com/cybersicilian/exilecraft/issues/3497), [#3505](https://github.com/cybersicilian/exilecraft/issues/3505), [#3574](https://github.com/cybersicilian/exilecraft/issues/3574) · [Art, trees, tides and habitats](docs/handoff/current-state-archive.md) still need play checks.
- [#3703](https://github.com/cybersicilian/exilecraft/issues/3703) · Verify the launcher on macOS, Linux and Windows. Keep the [receiver](launcher/receiver/README.md) offline until deployment is requested.

- [#3580](https://github.com/cybersicilian/exilecraft/issues/3580) and [#3091](https://github.com/cybersicilian/exilecraft/issues/3091) · Verify physical origin, locked slots, loaded double storage, authority over the exact plan, failed placement, paid stock while away, partial delivery and legacy receipts. Run ParcelGameTest, ConstructionSupplyGameTest, CarryReceiptGameTest and TalkOffersGameTest on the next requested build. Verify a replaced, expired or replayed question cannot move goods.
- [#3341](https://github.com/cybersicilian/exilecraft/issues/3341), [#3641](https://github.com/cybersicilian/exilecraft/issues/3641) and [#3300](https://github.com/cybersicilian/exilecraft/issues/3300) · Run SaltRestGameTest. Spend one wheat, reload and compare a second species and adjacent regions across 24,000 ticks. Run both RiftStabilizerGameTest orientations. Check a replaced marker, two decoys, blocked teleport, a rejoin before return and charge conservation. Verify protected seals and finite optical paths with sided receivers. Repeat with missing terrain.
- [#3297](https://github.com/cybersicilian/exilecraft/issues/3297), [#3450](https://github.com/cybersicilian/exilecraft/issues/3450) and [#2391](https://github.com/cybersicilian/exilecraft/issues/2391) · Equip the soles and lining. Confirm actual pin geometry at ten degrees and on the eleven-car boundary. Visit a settled delve with a second reader. Confirm the original reward remains unique. Run DeepMineGameTest and check timber props during the cave-in warning (#3450).
- [#3337](https://github.com/cybersicilian/exilecraft/issues/3337) · Run WakeArrivalGameTest and WakeSparesGameTest. Race two arrivals for the same named blade, then check private stores and the solo route. Blind run on the shipping build. Watch the [stockpile instruction](https://github.com/cybersicilian/exilecraft/issues/3699) and [later dependencies](https://github.com/cybersicilian/exilecraft/issues/3700).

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
- [Build, client, keybinding, texture and world height notes](docs/handoff/gotchas.md#pack-and-build-notes-from-27-december-2026).
- Recent asset and checkout gotchas (Z-fighting, packwiz cache, loading-screen mouse, lang values and stale working copies): [details](docs/handoff/gotchas.md#recent-asset-language-and-checkout-gotchas-910-december-2026).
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

2026-12-27 · #3726 · Check the final JARs against each chat because .6 froze before later commits landed.

- 2026-12-27 · #3722 · Ian grouped all current Exo changes with the lower system requirements in .6. A 4 GiB heap trial alone cannot establish 8 GB PC support.

- 2026-12-27 · #3706 · Keep public build tags separate from local pipeline tags. Preserve exact .4 and .5 release trees outside main so newer gameplay edits never change a shipped build.

- 2026-12-27 · [#3716](https://github.com/cybersicilian/exilecraft/issues/3716) · Count a formed family once by namespace and group, regardless of size. The minimum is 2 + ceil(act / 2). Credit hand-fed jobs on success and keep their goals optional to preserve existing routes.

- [#3713](https://github.com/cybersicilian/exilecraft/issues/3713) · Use the existing Brass Compass and gold arrow. The atlas filters find suitable host rock in the right ring. Leave individual veins to prospecting and underground biomes to cave maps.

- [December 23–26 decisions](docs/handoff/decisions-archive.md#december-23-26)

- [December 18–20 decisions](docs/handoff/decisions-2026-12-18-20.md) include the earlier mob-cap, settlement, equipment and client choices.

- 13 December decisions (moved 2026-12-15, #958 hand-off): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#13-december-moved-2026-12-15).
- 11–12 December decisions (moved 2026-12-15): [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md#moved-2026-12-15).
- [December 10–11 decisions](docs/handoff/notes-2026-12-11.md#decisions) include settlement systems, biomes, gems, endgame mods, ore and fittings.
- Older long entries: [docs/handoff/decisions-moved-2026-12-10.md](docs/handoff/decisions-moved-2026-12-10.md).

- Older decisions: [docs/handoff/decisions-archive.md](docs/handoff/decisions-archive.md).
## Deltas

- **2026-12-27 17:42 MST** · codex-mcp-client · `h-c558dd` — Sacrificial Plinth #3712 · Illustrated grimoire, temporary allies, Soul Stitch and Sky rites. **Next:** Paired v4 client/server GameTest, effects and rejoin.
- **2026-12-27 17:04 MST** · codex-mcp-client · `h-65910b` — Sacrificial Plinth #3712 · Nine tiered rituals, offhand sacrifices, storage-only chalices, portable Blood Vessels and animated Dusk UI. Post-.6 freeze, unbuilt.
- **2026-12-27 17:25 MST** · codex-mcp-client · `main` `bd60324`→`7792ea9` (1 commit) · `h-bcf6b0` — Act 10 hints 7792ea9645. All 30 tests passed. **Next:** Check Frontier in #3722. **Decided:** Fix both routes at their source.
<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-27 17:39 MST** · codex-mcp-client · `h-cdd007` — UUID blueprint libraries, whole buildings and M1 sharing (#3716). **Next:** Post-.6 run PlanGameTest, verify migration, restart, codes and drones with two players.
- **2026-12-27 17:37 MST** · codex-mcp-client · `h-b90e50` — Nightly .6 and launcher 105 shipped. **Next:** RAM UI owns the two joins. **Issues:** closed #3714.
- **2026-12-27 17:36 MST** · codex-mcp-client · `h-1de3e4` — Expanded the title rotation from 48 to 128 unique MOTDs. **Next:** Included in source for the next regular pack release.
- **2026-12-27 17:35 MST** · codex-mcp-client · `h-6f449b` — 8bf36fdb9 · Parched rooms dry mud, roots, sponges and moss and raise fire odds (#3725). **Next:** Verify DryRoomsGameTest and survival fire recovery in the next requested build. **Issues:** opened #3725.
- **2026-12-27 17:33 MST** · codex-mcp-client · `h-b41c41` — Refreshed Exilecraft MOTDs with 48 title lines, reload rotation, compact placement and two-line private and playtest greetings. **Next:** Include the pack config in the next regular release.
- **2026-12-27 17:25 MST** · codex-mcp-client · `h-bcf6b0` — Act 10 hints 7792ea9645. **Next:** Check Frontier in #3722.
- **2026-12-27 17:25 MST** · me · `h-676bf1` — Refreshed progression coverage and matrix reports for #3714 against an isolated current-source index; earlier commit 716553790 fixed ledger and matrix references. **Next:** Complete #3714 with a full current pack index including immersivelanterns-1.0.7.jar; the shared default index is stale.
- **2026-12-27 17:03 MST** · codex-mcp-client · `h-40cc58` — 3803e13498 · Dry-room rack curing, saunas and wider material weathering (#3723). **Next:** Run rack and sauna GameTests and survival checks in the next requested pack build (#3723). **Issues:** opened #3723.
- **2026-12-27 17:02 MST** · me · `h-3b7c71` — Guard Draconic crystal ticks in Ponder worlds (#3717). **Next:** Build and run the full client: open from guide and crystal, play all beats, close and repeat; test a real linked pair.
<!-- /composite:deltas -->

Earlier 27 December entries are in [the dated archive](docs/handoff/deltas-2026-12-27.md). Detailed recent deltas are preserved in [the 2 December archive](docs/handoff/pack-state/94-handoff-deltas-2026-12-02.md) and `ej handoff log`.

## Updating this document
