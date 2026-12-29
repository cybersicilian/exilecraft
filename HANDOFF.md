# Handoff

**Last updated:** 2026-12-29 13:57 MST, by codex-mcp-client: Rhev Boul #2274 landed in dd145d142f. Earlier hand-offs are under Deltas and in `ej handoff log`.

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
- `libs/exile-sim/` (Rust rules, module, view) ↔ `rules.sim`, `exile_core/sim/`. [Seattle](server/README.md#private-simulation-on-the-seattle-server) uses loopback. `new-server.sh` defaults to Maincloud.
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

**2026-12-29 · [Rhev’s Snap #2274](https://github.com/cybersicilian/exilecraft/issues/2274)** · `dd145d142f` adds the first-visit reveal and attacker-only death. Scoped javac and 24 offline tests passed. GameTest and play pending.

**2026-12-29 · [World Almanac #3737](https://github.com/cybersicilian/exilecraft/issues/3737)** · Map menus support right-click, long-press and Shift+F10. Only browser stars offer Rename Marker and Remove Marker with Undo. Run launcher/delivery/test_map_menu.mjs with Playwright and Chrome. Local Worker tests passed. Publication belongs to the website release.

**2026-12-29 · [Cargo Quotes #3829](https://github.com/cybersicilian/exilecraft/issues/3829)** · [Alt on an item](docs/economy.md#what-the-player-sees) compares bulk prices. A fresh crouch confirms the tray order. The board counts today's settled units. Focused javac, 48 tests and packet round-trip passed. Combined play pending.

**2026-12-29 · [Crafting Grid Progression](docs/progression/design-calls-big-grids.md#designing-later-assemblies)** · Use earned space through 6×6 for later assemblies. The 110 hand and powered recipe pairs match their specs. All 110 shapes and three bench upgrades passed the offline grid check.

**2026-12-29 · [Starfall Wiki #3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · [Getting Started](https://cybersicilian.github.io/exilecraft/guide-getting-started.html) has four steps and links to Landfall. The player edition has 25 guides. [Authoring and offline checks](tools/wiki/README.md#player-copy). Keep the starter under 16 KiB with [Field Guide #3817](https://github.com/cybersicilian/exilecraft/issues/3817) enabled.

**2026-12-29 · Ledger #3793** · Pinned goal HUD. Playtest pending.

**2026-12-29 · [Economic Observatory](libs/exile-sim/observatory/README.md)** · Pair module, viewer and game for [#3798](https://github.com/cybersicilian/exilecraft/issues/3798). Check native and served replay against the same export.

**2026-12-29 · [Mechanics Audit #1821](https://github.com/cybersicilian/exilecraft/issues/1821)** · [Review](tools/skills/mechanics_review.tsv) covers 1,617 perks and 356 feats. 62 changed, 14 partial. Continue #3461 and #3749 with `python3 tools/skills/check_mechanics.py --open`. Pair Core, Compat and Monster Expansion for #3798. Run hand_work and perk_verbs before acceptance.

**2026-12-29** — [#3825](https://github.com/cybersicilian/exilecraft/issues/3825) adds workshop recipes across 14 families. Mechanical Crafters produce larger batches of bars, ordinary rails, glass panes and carpets. Pure Java tests and offline recipe replay passed. Combined game checks remain with #3798.

**2026-12-29 · [Known Markets #3826](https://github.com/cybersicilian/exilecraft/issues/3826)** · [Item cards](docs/economy.md#what-the-player-sees) compare shop lots in known towns within Trade range. Focused javac and 42 tests passed. Combined play pending.

**2026-12-29 · [Field Guide #3817](https://github.com/cybersicilian/exilecraft/issues/3817)** · [Player site](https://mc.iancaltabiano.com/wiki) and [Starfall Wiki](https://cybersicilian.github.io/exilecraft/field-guide.html) live. 20 sections, 411 walkthroughs. Edit `tools/wiki/field/`. Source `82b6f93f96`. Public search, 52 HTTP checks and 10 browser views passed.

**2026-12-29 · #3755** · [Field Guide](http://exo/office/o-75df57919f73) covers 92 builds. [Siegecraft](http://exo/office/o-2704646251d3) adds two offline trials. A098 lists 20 repeats and 116 open BC27 checks.

**2026-12-29 · Living Finance [#3820](https://github.com/cybersicilian/exilecraft/issues/3820)** · [Charters, competing banks, creditor priority and Explorer comparisons](docs/finance/implementation-3820.md). Java probe and exporter passed. Responsive local Worker passed with Observatory sources present. Verify those imports from a clean candidate (#3798). Hosted mirror cannot fund town or NPC transfers. Paired game pending #3798.

**2026-12-29 · [Bookcase Storage #3824](https://github.com/cybersicilian/exilecraft/issues/3824)** · Bindings follow stored books. Jade reads the aimed title. Offline model checks passed. Java and play checks pending.

**2026-12-29 · House of Boul #3823** · Crouch with a clock to call the arch. Modded interiors and revised cases. 23 offline tests pass. Combined play pending.

**2026-12-29 · [Construction and Joinery #3819](https://github.com/cybersicilian/exilecraft/issues/3819)** · Fitted hand recipes and powered wood profiles at recipe load. Offline replay only.

**2026-12-29 · [Skill Perks #1821](https://github.com/cybersicilian/exilecraft/issues/1821)** · [Field gear, sentries, summons, artillery and collectors](docs/progression/DESIGN-CALLS.md#perk-controls-and-verification-2026-12-28-3461). Combined play checks pending.

**2026-12-29 · Corner Posts #3816** · Aim at any finished corner for a slate with footprint and live height (↕). Check all four with a low roof in #3798.

**2026-12-29 · [Open Progression #3818](https://github.com/cybersicilian/exilecraft/issues/3818)** · Acts 0–10 check working solutions. Survival pending (#3809, #3811).

**2026-12-29 · [Minecraft Website Sign-In](server/README.md#minecraft-website-sign-in) · [#3814](https://github.com/cybersicilian/exilecraft/issues/3814)** · Pause → Website opens the Almanac signed in. `/website` keeps manual confirmation. Java 21, simulated button, HTTPS Worker and Chrome passed. Disabled pending #3798 paired activation.

**2026-12-29 · [Economy Explorer](server/README.md#trade-routes-and-caravans) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · World Almanac wagons show route arrows and fractional trade units for [#3737](https://github.com/cybersicilian/exilecraft/issues/3737). The menu distinguishes whole items. Rust tests cover 8.5 units through delivery with one whole-bead payment. Local browser and Worker checks passed. Pair Worker, exporter (world_economy.py + world_traffic.py), Commons and Live Map. Check gem prices, visible routes, cart motion, cargo and arrival after dawn.

**2026-12-29 · Stockpiles #3816** · Sneak + Use releases rope. X/Z cues and private tally tiers. Pair Core v2 for #3798.

**2026-12-29 · [#3815](https://github.com/cybersicilian/exilecraft/issues/3815)** · Tile Blending defaults on for 18 natural surfaces in Core. Offline checks passed. Verify in #3798.

**2026-12-29 · Controls [#3780](https://github.com/cybersicilian/exilecraft/issues/3780)** · Existing .9 implementation reserves J/H, migrates twelve old shortcuts and supports directional sprinting. The recorded .8 replay covered 512 bindings; current 566-binding plan and Python checks pass. Default Options and Balm remain pinned. Fresh and carried controls, sprint directions, jumps and stop conditions await the next authorized game session.

**2026-12-29 · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Pair company_marks v2. Test .9 Core and Commons shops, parties, Ledger, holding, workers and loot.

**2026-12-29 · [Location Screenshots](docs/location-screenshots.md) · [#3737](https://github.com/cybersicilian/exilecraft/issues/3737)** · Server album per world and explored label. Two reviewed Almanac views. Java 21, mock Jev and local Worker/browser passed. Pair Core, Wilderness and Worker at #3798. Two-player, restart and live Jev checks pending.

**2026-12-29 · [World Map](https://mc.iancaltabiano.com/world#atlas) · [#3737](https://github.com/cybersicilian/exilecraft/issues/3737)** · Seattle shows eight layers, profiles and saved X/Z. Local Map Key, terrain, overlay and label checks passed at 320–1440 px. Verify paired styling under #3798. [Live Player Positions](server/README.md#live-player-positions) passed local Java, exporter, Worker and desktop/mobile checks. At #3798 only, pair Wilderness, Worker and exporter with EXILECRAFT_LIVE_MAP=1 at the planned service restart.

**2026-12-29 · Feats** · [#3749](https://github.com/cybersicilian/exilecraft/issues/3749) needs paired [world trials](docs/creation-playtests.md#boons) for weather, wildlife, water, histories and container exits.

**2026-12-29 · [#3813](https://github.com/cybersicilian/exilecraft/issues/3813)** · Pair Rules and Core (creation_view v4) in #3798. Ten choices per side from 356 boons and 356 flaws. 81 exclusions and eight study traits. Focused Java 21, 44 tests, codec and 56,416 offline draws passed. Live trials pending.

**2026-12-29 · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Both profiles. Check [sound buffers](docs/native-pressure.md#sound-buffer-memory), [template memory](docs/world-load-heap.md#shared-template-blocks), [placement](docs/world-load-heap.md#structure-placement), [biome colors](docs/client-allocations.md#biome-colors) and [effects](docs/cave-effects.md) in play. Verify cold replay after a skipped visit, generation, reload, fades, icons, WATUT, Lodestone, caves, portals, Iris, RAM and frame times. Keep warmCaves off.

**2026-12-29 · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Pair nearby, Ledger, trade, quotes, panels and company_houses v2 per interaction-lag receipt. Check Monster Lore, party hitbox counts, tell_refresh with mixed permissions, outfit changes and Bestiary tracking on paired Core. Run PartyMobsGameTest and compare matched frame and tick times. Test gas, pack swaps, builds, trophies, owned chests and affiliations alongside prior #3801 checks.

**2026-12-29 · #3709** · [State and model trials](docs/state-memory.md#full-census-replay) off. [First Aid](docs/state-memory.md#first-aid-screen-effects) private. Check RAM, pixels and FPS after #3750.

**2026-12-29 · Favicons** · [Player site](https://mc.iancaltabiano.com/) and [Starfall Wiki](https://cybersicilian.github.io/exilecraft/) use `launcher/icons` for browser and touch icons. Published `910088ae8` and verified both live.

**2026-12-29 · [Settlement Register](docs/town-growth.md#reading-a-settlement) [#3812](https://github.com/cybersicilian/exilecraft/issues/3812)** · New and existing towns gain Town Hall signs and a Census Board with the roll, vacancies and growth advice. Isolated checks passed for 32 bearings, 28 layouts and reloads. Paired play pending.

**2026-12-29 · [Landfall storage #3809](https://github.com/cybersicilian/exilecraft/issues/3809)** · Stump stores and early stockpile credit lead to optional Act 1 chests and barrels after stockpile and copper. Fire and night still gate the route. See tools/advancements/test_landfall_storage.py.

**2026-12-29 · #3801** · Party trade and nearby discovery sharing are integrated in `352ff644a` and `449e983bb`. The standalone trade staging check passed 10,000 randomized cases; paired acceptance remains open. This request prohibited Gradle and game boots.

**2026-12-29 · [Diary sketches](docs/dialogue/neighbours.md) #3702** · Stories, trades and tasks pick margin art. After the .9 source cut. Paired check pending.

[Herbalism](docs/systems/body.md#herbalism) · 35 plants. Pair Core for #3810.

**2026-12-29 · [Nightly .9 source cut](https://github.com/cybersicilian/exilecraft/issues/3798)** · 34 contributions. Recheck night9/check.py, check_reviews.py and stitch.py HEAD at cut. Use combined-3798.json overlay order, rebuild both sides with the server fixes, verify gameplay. Ledger regenerated against 470 indexed inputs.

**2026-12-29 · Recipe hover [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · PageSheet supplies hover colors. KitchenPages prints world conditions without block tag lookup. Recheck first Ledger recipe hover, Starfire and hidden items in paired .9.

**2026-12-29 · #3798** · Terrain `5e8f4760fd`, 28 mob skins `9a958d8fa8`. 25 tests passed. Check foliage, ores, reefs, traps and boss phase lighting in .9.

**2026-12-29 · [Nightly .9 production](https://github.com/cybersicilian/exilecraft/issues/3798)** · 213 routes, costs, 13 fortifications, portal access and pack supply together (#3760 #3755). The Q3 core guide follows the Steel Rod recipe, yielding two rods per ingot. Check formation, ammunition, permissions, output and progression in paired play.

[Earlier Checks for Amenities, Diary, Skills, Nightly .9 and Worldgen](docs/handoff/field-checks-2026-12-29.md)

[Earlier checks for rendering, plants, gear, trade, party, Atlas and the changelog](docs/handoff/earlier-checks-2026-12-29-am.md)

**2026-12-28 · Nightly .9 [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Include all active chat contributions. Run `python3 ~/Documents/Codex/2026-12-27/so/work/night9/check.py` in main. Inspect since-8.json, receipts and passes.json before cutoff. Reconcile local dials, machine costs and routes, late roads and food UI, branch fixes and both #3755 checks. Ported Starheath codec from .8, no .9 build or deployment.

[December 28 checks, Nightly .8, Seattle and pending client checks](docs/handoff/earlier-checks-2026-12-29-perks.md)

[Earlier checks, Landfall, Fathom pressure and December 20–27 archives](docs/handoff/earlier-checks-and-decisions-2026-12-28.md#earlier-checks).

[28 December checks for towns, quest marks, bladder, meadow art, households, Veil, Ponder and crafting](docs/handoff/checks-2026-12-28-towns.md)

## Triage

- Blocked, M, #3825 — Run workshopProfiles on #3798.

- Human, S, #3829 — Compare a tray order with its cargo quote and the board after a shipment.
- Human, S, #3826 — Compare two characters’ market cards against the town counter in the combined client.

- Blocked, M, #3755 — Check material supply and raids in Survival when the game slot clears.

- Agents, L, #3820 — Prove migrated custody and character succession, then extend institutional and world-event coverage.

- Human, S, #3824 — Check titles and binding continuity across 64 and 18 slots, old saves, hoppers, restart and drops.

- Human, M, #3823 — Verify clock summoning, old arches, revised cases and the private function.

- Human, M, #3819 — Check hand joinery, saw filters and masonry on the next combined build.

- Human, M, #3818 — Check improvised routes in Survival.

- Human, S, #3814 — Pair Core, Worker and host credential at #3798. Check one-click launch, two players, switching and sign-out.

- Human, S, #3816 — Two-player rope and tally checks.
- Human, S, #3815 — Check terrain seams and chunk rebuilds on both .9 profiles.

- Human, L, #3813 — Verify 10 + 10 draws, exclusions, learning supports and flaw trials on paired profiles.

- Human, S, #3812 — Follow signs to old and new halls. Check Census Boards, the roll and growth.
- Human, S, #3811 — Run both paper tests on an improvised line, then check train, air, inscriber and crown credit in Survival.

- Human, S, #3810 — Check remedies and rejoin.

- Human, S, #3809 — Check early stores, sack pickup, stockpile credit after night, chest/barrel placement, shared work, saves and both power networks.

- Human, S, #3807 — Try both tiers in a fresh lodge, sheepfold and settler capital after .9 integration.

- Human, S, #3808 — Cycle parts and aim straight down across all three grids in the next client.

- Human, S, #3805 — Verify survival slots, clothing swaps and wearable effects in .9.

- Human, S, #3806 — Follow a regional road to the seat and compare surfaces after reload.

- Human, S, #3804 — Check Precision 0/20/45, compact labels, half portions, last calorie and six meals on paired .9.

- Human, S, #3800 — Check the Towns spread and both shortcuts in .9.

- Human, S, #3797 — Check a summons before and after replying, then decline or finish.

- Human, S, #3801 — Check invitations, trade cancellation and first discovery credit with two clients in .9.

- Human, S, #3794 — Try the free stump traps, kitchen, pouch and bulk production with #3790 on .9.

- Human, S, #3799 — Verify bearings, party privacy, ping expiry and pin accuracy in .9.

- Human, S, #3796 — Try Grandma, Gnome and plain Disguise over a helmet, then an imprinted Wicked Mask in the helmet slot.

- Human, S, #3802 — Check cordage and partial grids up to 6×6.

- Agents, L, #3798 — Verify each .9 owner receipt, reconcile reviewed fixes and .8 overlays, then check both packaged sides when authorized.

- Human, S, #3790 — Check steading and hub furnishings, resident sleep, theft, both shelter crafts, claim and independent fitted versions.

- Human, S, #3793 — Test routed and direct pins beside quest and recipe slips.

- Human, S, #3792 — Check the dial during treatment, early release and Splint Self in the next paired build.

- Human, S, #3795 — Test herbs, tonic and rejoin.
- Human, S, #3791 — Test care order, tips and two broken legs.

- Human, S, #3788 — Check crate rendering and retrieval after reload in Survival.

- Human, S, #3787 — Check chest transfers and grid splits on the paired .9 client and server.

- Human, L, #1821 — Check Alt + Use in the combined build. Try a missed target, a party command and a returned parcel.

- Human, S, #3785 — Check counts, split preview and release on 3×3 and 6×6 grids.

- Human, S, #3786 — Check 9 vs 10 garnets on a stump with Carry On.

- Human, S, #3784 — Verify first join and reconnect with Iris on Windows AMD in the next combined client.

- Human, S, #3783 — Strafe past the Wake Hall stair. Check the orange pillar rings and wall textures with Lantern enabled.

- Human, S, #3782 — Search Cassowary, sketch it and reopen the Ledger on the next combined build.

- Human, S, #3781 — Inspect found and crafted gear in both profiles without the temporary pack.

- Human, S, #3780 — Check J/H on a mount and with a blueprint, custom keys on update, then sideways and backward sprints and jumps.

- Human, S, #3760 — Form a patterned silo, recover a tuned meter and verify mixed grades at both benches.

- Human, M, #3769 — Verify modular bays, shared supplies and removal in the next authorized game run.

- Blocked, M, #267 — Keep the pack pin. On an approved fork build verify LaserGridGameTest and one receiver driving a 256 RPM motor.

- Human, M, #3759 — Check remaining layouts, motion, reload and independent remote rendering on a dedicated server.

- Human, S, #3757 — Confirm Exo approval and a successful first daily retention receipt, including a safe no-op.

- Blocked, L, #3750 — h-d65612 to verify explicit Mac clearance, finish the source review, then build, test and deploy the paired Nightly. Compare two isolated visits per profile.
- Agents, L, #3751 — Test individual package cuts, building, species and progression against the review. Keep player saves intact.
- Blocked, L, #3749 — Run the 356 boon trials on a paired build.
- Agents, L, #3709 — Prioritize .8 Compact and Standard. Compare paired .7 routes, RAM, GC, reload and rejoin. Verify 8 GB Windows headroom with a player.
- Human, S, #3737 — Verify live map and shared photos at #3798.
- Blocked, S, #3733 — Verify open and closed vents in pack.
- Blocked, S, #3730 — Test steam and fire rates in pack.
- Agents, S, #3728 — Restore the installer fixture so all nine backup tests pass.
- Human, S, #3746 — Verify two accounts on the server list with distinct characters.

- Blocked, S, #3719 — Verify racks, pans, armor and packs at the next build.
- Agents, M, #3724 — Recheck 40 station clashes on the release index.

- Human, M, #3722 — Check .6 title, join, hover, ordinary play and rejoin (#3708, #3710).

- Agents, M, #3721 — Audit clean. Exercise choices and verify full Checks on main.

- Agents, M, #3731 — Restore NTGL login data.
- Agents, M, #3732 — Check Sable UDP errors.

- Human, M, #3716 — Check machine credit, grid, orbit, zoom, roof cut, filing, migration, M1, offline offers and drones.

- Agents, L, #1821 — Trace open perk and feat descriptions with `tools/skills/check_mechanics.py --open`. Run gameplay trials under #3749.

[Earlier trials from #3715 through #3705](docs/handoff/field-checks-2026-12-29.md#earlier-trials)

- Owners, M, #3704 — Reconcile each recovered file with its owner and latest main before applying it.

- Agents, M, #3580 — Run construction reserve, poster and fixed-stock tests. Confirm a stale offer cannot pay.
- Agents, M, #3091 — Close and reprice a load. Reject its old Take. Reload a partial slip and reject duplicate pay.
- Human, M, #3337 — Start Survival, share a spare, mill flour, open The Tolling Ring and rejoin. Record unaided stalls.
- Agents, M, #3641 — Test tall and wide visitors, both rotations, a blocked door, decoys and a quick return before a hint.
- Agents, M, #3341 — Check field notes, species, region edges and salt attraction on expiry.
- Agents, S, #3699 — Teach plain use for posts and verify against whittling.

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

- [#2274](https://github.com/cybersicilian/exilecraft/issues/2274) — Run `RhevSnapGameTest` on the next requested build. Check the counter pop, attacker-only death, grave outside the door and continued trade for witnesses.

- [#3825](https://github.com/cybersicilian/exilecraft/issues/3825) — Check hand and powered counts, modded inputs, Ledger hints and remelting with workshopProfiles. See [Workshop Fabrication](docs/progression/DESIGN-CALLS.md#workshop-fabrication-3825).

- [#3829](https://github.com/cybersicilian/exilecraft/issues/3829) — Run stall_cargo and town_shop_news, then verify Alt prices, confirmation, shelf debits, board volume and dawn reset in the combined client.

- [#3826](https://github.com/cybersicilian/exilecraft/issues/3826) — Run town_shop_news and town_ledger, then check prices, stock depletion, range, language, Shift paging and timing in play.

- [#3774](https://github.com/cybersicilian/exilecraft/issues/3774) — Check 116 BC27 procedures without direct coverage and repeat the flagged trials in play.

- [#3789](https://github.com/cybersicilian/exilecraft/issues/3789) — Capture the Nightly workshops and Ritual Cairn in play and check the illustrated instructions.

- [#3755](https://github.com/cybersicilian/exilecraft/issues/3755) — Verify herb drops, pot exchange, loaders, portals and Patch in play.

- [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) — [Living finance acceptance and follow-ups](docs/finance/implementation-3820.md).

- [#3824](https://github.com/cybersicilian/exilecraft/issues/3824) — Run BookcaseGameTest and check [Bookcase Storage](docs/progression/DESIGN-CALLS.md#bookcase-storage-3824) in a client.

- [#3823](https://github.com/cybersicilian/exilecraft/issues/3823) — [House of Boul checks](docs/progression/DESIGN-CALLS.md#house-of-boul-3823).

- [#3819](https://github.com/cybersicilian/exilecraft/issues/3819) — Run ConstructionRecipesTest and ConstructionGameTest, then check the Ledger, stump, Create, Chipped and Every Compat in Survival. [Patterns](docs/act0-first-hour.md#construction-and-joinery).

- [#3818](https://github.com/cybersicilian/exilecraft/issues/3818) — Check saves, shared credit, cost and Crown firing.

- [#3814](https://github.com/cybersicilian/exilecraft/issues/3814) — Follow [Paired Activation](server/README.md#paired-activation) for Minecraft Website Sign-In and verify a real online-mode session.

- [#3816](https://github.com/cybersicilian/exilecraft/issues/3816) — StockpileGameTest, release, X/Z, two skills at opposite posts, low roofs, private limits, take and search.

- [#3815](https://github.com/cybersicilian/exilecraft/issues/3815) — Compare exposed terrain, corners, covered edges, biome tint and chunk updates with tileBlending on/off in exile_core-motion.toml. Check shader lighting and frame time.

- [#3813](https://github.com/cybersicilian/exilecraft/issues/3813) — Record [creation trials](docs/creation-playtests.md#flaws) on v4 including earlier saves, reconnect, refused pairs, turnings, study credit and Iris.

- [#3812](https://github.com/cybersicilian/exilecraft/issues/3812) — Run HallSignsGameTest, CensusFixtureGameTest and TownLedgerGameTest. Check both sign faces, board adoption, blocked space, reload, removal, the roll beyond 60, both shortcuts, first farmer, food, mood and tiers.
- [#3811](https://github.com/cybersicilian/exilecraft/issues/3811) — Check late-act events and trial feedback in the combined game. Cover legacy saves, multiplayer, interrupted deliveries and ending gates.

- [#3810](https://github.com/cybersicilian/exilecraft/issues/3810) · Check herbal_medicine and paired rescue.

- [#3809](https://github.com/cybersicilian/exilecraft/issues/3809) — Verify milling by wind/water, loaded haul or horse mill, heated brass, steam under load, stocked warehouses and distant energy delivery. Check empty, stalled and simulated operations.

- [#3807](https://github.com/cybersicilian/exilecraft/issues/3807) — Run HomecraftGameTest and check both tiers, fitting orientation and fixture drops in new chunks. Offline audit with `python3 tools/progression/check_homecraft.py`.

- [#3808](https://github.com/cybersicilian/exilecraft/issues/3808) — Verify the names follow the selection in Jade and no text floats over the knapping, carving or forge grid.

- [#3805](https://github.com/cybersicilian/exilecraft/issues/3805) — Run the full-pack wearable GameTests and check [equipment](docs/accessories.md) in survival.

- [#3806](https://github.com/cybersicilian/exilecraft/issues/3806) — Check regional roads, sea lanes and partial paving with the matching economy module in the next combined build.

- [#3804](https://github.com/cybersicilian/exilecraft/issues/3804) · Food HUD, Meals and hover checks for #3798.

- [#3800](https://github.com/cybersicilian/exilecraft/issues/3800) · Two readers, court heat, desk and law in paired .9 play.

- [#3797](https://github.com/cybersicilian/exilecraft/issues/3797) · Check private quest marks and Waymark on paired .9 clients.

- [#3801](https://github.com/cybersicilian/exilecraft/issues/3801) · Verify trade consent, cancellation, disconnect, full inventories, discovery credit and private marks in paired play. The implementation and follow-up are already integrated; h-4c808a was finalized. Do not reapply them.

- [#3803](https://github.com/cybersicilian/exilecraft/issues/3803) — Run ContinenceGameTest.openGroundWorksAsSoonAsThePotAppears and check the gesture and Diary on the next combined build.

- [#3794](https://github.com/cybersicilian/exilecraft/issues/3794) — Run `python3 -I tools/progression/check_household.py` and play the household routes on the next combined build. Check nearby pouch draws, crude glass and powered batches.

- [#3799](https://github.com/cybersicilian/exilecraft/issues/3799) — [Atlas](docs/worldgen.md#maps-and-the-atlas) sharing and ping playtest.

- [#3796](https://github.com/cybersicilian/exilecraft/issues/3796) — Run the two disguise tests in VanityGameTest with Simple Hats and Species loaded. Verify the model, eye toggle, retrieval and imprint in survival.

- [#3802](https://github.com/cybersicilian/exilecraft/issues/3802) · Compare the rack slip, ghost, placement and world Ledger on partial stumps and benches through 6×6. Verify hand autofill on 2×2 and 3×3.

- [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) — Combined Nightly .9 scope, optimization, visuals and paired acceptance.

- [#3790](https://github.com/cybersicilian/exilecraft/issues/3790) — Next combined build: run ShelterGameTest and WhittleGameTest, then check placement, sleep and recovery in Survival. See [first shelter](docs/act0-first-hour.md#first-shelter).

- [#3793](https://github.com/cybersicilian/exilecraft/issues/3793) · Playtest the Ledger in .9.

- [#3792](https://github.com/cybersicilian/exilecraft/issues/3792) — Check healing dial timing, readability and cancellation on a connected client.

- [#3795](https://github.com/cybersicilian/exilecraft/issues/3795) — Run herbal_medicine and paired play.
- [#3791](https://github.com/cybersicilian/exilecraft/issues/3791) — Verify Landfall first aid in play, including early actions, existing saves and Revenari.

- [#3788](https://github.com/cybersicilian/exilecraft/issues/3788) · Run StockpileGameTest and verify mixed piles in the combined client.

- [#3787](https://github.com/cybersicilian/exilecraft/issues/3787) — Verify the final .9 archive, run hand_work and recheck bead credit, split counts, remainders, timers and resyncs in both inventory hosts.

- [#1818](https://github.com/cybersicilian/exilecraft/issues/1818) · [#1819](https://github.com/cybersicilian/exilecraft/issues/1819) · [#1821](https://github.com/cybersicilian/exilecraft/issues/1821) — Run `perk_verbs` and existing wave GameTests on the next approved build. Verify controls with trained and untrained players, including two-player actions. Record only observed perks in `verified.json`. [#3461](https://github.com/cybersicilian/exilecraft/issues/3461) also tracks feats.

- [#3785](https://github.com/cybersicilian/exilecraft/issues/3785) — Run hand_work and verify drag placement, cancellation and inlay on the matching client and server.

- [#3786](https://github.com/cybersicilian/exilecraft/issues/3786) — Run GridInlayGameTest and verify live Survival feedback.

- [#3784](https://github.com/cybersicilian/exilecraft/issues/3784) — Test new and upgraded Windows AMD profiles with shaders enabled. Record driver, build and login results.

- [#3783](https://github.com/cybersicilian/exilecraft/issues/3783) — Verify final .9 manifest and Wake Hall movement with the built-in ExileLantern.zip and no optional .8 shader.

- [#3782](https://github.com/cybersicilian/exilecraft/issues/3782) — Check field guide discovery and shared forms with [#3572](https://github.com/cybersicilian/exilecraft/issues/3572).

- [#3781](https://github.com/cybersicilian/exilecraft/issues/3781) — Check the next combined client for material variation on tools and instruments, including after reload.

- [#3780](https://github.com/cybersicilian/exilecraft/issues/3780) — Check fresh and imported controls in the next authorized game run. Verify sprint gates, mounts, swimming and stopping.

- [#3769](https://github.com/cybersicilian/exilecraft/issues/3769) — Check thirteen expanded machines in play, including partial loads and dismantling.

- [#267](https://github.com/cybersicilian/exilecraft/issues/267) — At fork adoption refresh the power_words guide overlay and verify all four conversion tooltips and the 60% optical return.

- [#3756](https://github.com/cybersicilian/exilecraft/issues/3756) — Prove laser and pump behavior with stock loaded through removal and reload.
- [#3759](https://github.com/cybersicilian/exilecraft/issues/3759) — Live inspection, chutes, treatment, graphics and structure placement.
- [#3760](https://github.com/cybersicilian/exilecraft/issues/3760) — Review placement, new part grades and optional finishes from player height.
- [#3773](https://github.com/cybersicilian/exilecraft/issues/3773) — Reproduce the isolated flat-world decoration crash near chunk (609, −2).

- [#3757](https://github.com/cybersicilian/exilecraft/issues/3757) — [Source archive retention](tools/release_archives/README.md) runs at 03:40 America/Denver after approval. Confirm the first scheduled pass preserves all local releases.

- [#3750](https://github.com/cybersicilian/exilecraft/issues/3750) — Nightly .8 release and client comparisons.
- [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) — Follow the content review through matched new and copied worlds. Check survivor routes, rescue_trial, rewards and client/server compatibility.

- [#3749](https://github.com/cybersicilian/exilecraft/issues/3749) — Verify combat timing, recovery, wound care and the [boon trials](docs/creation-playtests.md#boons). Include a two-player purse, pack revocation, sleep and character switch.

- [#3738](https://github.com/cybersicilian/exilecraft/issues/3738) · Next requested client only. Run the shop_counter kit and check the stock, then try the kitchen and apothecary.
- [#3739](https://github.com/cybersicilian/exilecraft/issues/3739) · Next requested client only. Play Ballast Breaker, Lumber Mill, Sintering Furnace and Sauna. Check the item links and client log.

- [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) — Activate [Live Player Positions](server/README.md#live-player-positions) with #3798. Check profiles, skin, movement before save, dimension travel, logout, expiry, saved layer visits and fog. Check event jumps, playback and Live after succession, land transfers and peace. Verify invasion alerts and private marks. Check [location screenshots](docs/location-screenshots.md#verification) with Jev on and off, then review the remaining public pins.
- [#3733](https://github.com/cybersicilian/exilecraft/issues/3733) — VentilationGameTest and survival checks.
- [#3730](https://github.com/cybersicilian/exilecraft/issues/3730) — CombinedClimateGameTest and survival checks.
- [#3729](https://github.com/cybersicilian/exilecraft/issues/3729) — ThermalRoomsGameTest and survival checks.
- [#3728](https://github.com/cybersicilian/exilecraft/issues/3728) — Include the pack version helper in the installer backup test fixture.
- [#3746](https://github.com/cybersicilian/exilecraft/issues/3746) · Confirm account isolation, skin refresh and roster after rejoin.
- [#3745](https://github.com/cybersicilian/exilecraft/issues/3745) · Guide confirmed .7 crashes displaying the first saved blueprint in MultiblocksPage.detail.
- [#3744](https://github.com/cybersicilian/exilecraft/issues/3744) · Check and repair three Every Compat cured furniture textures in both profiles.

- [#3725](https://github.com/cybersicilian/exilecraft/issues/3725) — DryRoomsGameTest and survival fire checks.
- [#3723](https://github.com/cybersicilian/exilecraft/issues/3723) — Run room and rack GameTests plus survival checks.
- [#3719](https://github.com/cybersicilian/exilecraft/issues/3719) · Run DryingRackClimateGameTest, SaltPanGameTest, TextileRoomGameTest and PartBuilderByHandGameTest. Check armor layers and loom recipes in Survival.
- [#3724](https://github.com/cybersicilian/exilecraft/issues/3724) · Resolve pre-existing recipe clashes until check_duplicate_recipes.py passes.

- [#3720](https://github.com/cybersicilian/exilecraft/issues/3720) · Verify wet and dry cellars, Spawn decay, mushroom beds and survival oil handling after a save and reload.

- [#3722](https://github.com/cybersicilian/exilecraft/issues/3722) · [Released](http://exo/#/card/c-4b4446). Verify the remaining live player and device checks before any support claim.

- [#3721](https://github.com/cybersicilian/exilecraft/issues/3721) · 716553790 and gameplay fixes cleared the audit. Check interactive choices and the rest of CI.

- [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Compare .8 with .7 in both profiles, check textures, animations and tooltips, reconnect in-process and measure 8 GB Windows play.
- [#3731](https://github.com/cybersicilian/exilecraft/issues/3731) · Verify NTGL projectile sync on login and rejoin.
- [#3732](https://github.com/cybersicilian/exilecraft/issues/3732) · Verify Sable UDP or fallback and vehicle physics on Nightly.

[Production, writer, altar, compass, crucible and .3 play checks](docs/handoff/earlier-play-checks-2026-12-29.md) · #3716, #3715, #3712, #3713, #3711, #3710, #3708.

- [#3700](https://github.com/cybersicilian/exilecraft/issues/3700) · Check alternate opening routes in the [Survival guide](http://exo/office/o-fe5ba64ffd76) with two players.

- [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) · [Player checks](docs/dialogue/neighbours.md) cover the Caretaker, trade memory, speech, visitor permissions, confirmed orders and saved stock levels. Run FavourGameTest.chalkAndCopper and [check parent credit](docs/dialogue/favours.md) on the next requested build.

- [#3707](https://github.com/cybersicilian/exilecraft/issues/3707) · [VPS acceptance](server/README.md) — Confirm signed-in play, recovery from backup and real idle update, failed trial and manual rollback on a disposable world. Keep production separate.

- [#3706](https://github.com/cybersicilian/exilecraft/issues/3706) · Use the isolated operator profile in the 2026-12-27 exil Codex workspace (work/private-cloud, XDG_CONFIG_HOME and owner.json). Preserve its keys outside Git. The owner replaced account gating with copyable launcher access. See [operator guide](launcher/delivery/README.md) for rotation, suspension and rebuilding. Publish with the current checkout or paired operator ZIP from i-want-an-exilecraft-server-please. Older deployments drop the server route. Share only Exilecraft-Player.zip.

- [#3704](https://github.com/cybersicilian/exilecraft/issues/3704) · Keep refs/composite/kept/77e0e338f… (46 tracked) and 91d7a6153… (47 untracked in its third parent). Verified against 93 starting digests after concurrent merges. No blanket restore.
- [#3705](https://github.com/cybersicilian/exilecraft/issues/3705) · On the next requested build, verify coupling splits, wool pairs, equipment slots and one shared deed. Check 5 delivered, 3 lost, 2 remaining. Repeat on a legacy save with ten earlier sacks, six outside view. Expect 12 after reload and two counts. Write-off and refill wait for all census chunks.
- [#3506](https://github.com/cybersicilian/exilecraft/issues/3506), [#3497](https://github.com/cybersicilian/exilecraft/issues/3497), [#3505](https://github.com/cybersicilian/exilecraft/issues/3505), [#3574](https://github.com/cybersicilian/exilecraft/issues/3574) · [Art, trees, tides and habitats](docs/handoff/current-state-archive.md) still need play checks.
- [#3703](https://github.com/cybersicilian/exilecraft/issues/3703) · Verify the launcher on macOS, Linux and Windows. Keep the [receiver](launcher/receiver/README.md) offline until deployment is requested.

[Play checks for deliveries, wake, delves, bosses and equipment](docs/handoff/older-play-checks-2026-12-29.md) · #3580, #3091, #3341, #3641, #3300, #3297, #3450, #2391, #3337, #3699, #3700, #3595, #3596, #3597, #3600, #3594.

[Earlier open issues for towns, structures, performance, saves and play checks](docs/handoff/earlier-checks-and-decisions-2026-12-28.md#older-open-work).

Earlier open work is in [the December 17–19 archive](docs/handoff/current-state-2026-12-17.md#open-work) and [the December 18 archive](docs/handoff/overflow-2026-12-18.md#open-work).

One line per piece of work lives in the issues; the full open-work list (every item with its issue links) is [docs/handoff/history-2026-12.md § Open work, in full](docs/handoff/history-2026-12.md). Open items by area: CK3 #2309, processing #2331, delves #1677, ages #2294, progression #2291, town NPCs #2282, bosses (Kaplan #1942, Selenarch #2290), conlang #2197, crafting stations, factions #2111, superskills #2011, Stellar Cannon #1500s, perks #2421, upgrades #2402, sim core #2319-#2327, Spacetime epic #1442 (#1756 story port, now #2433-#2439, #2216 played check, #2428 factory sales), room panel #2454 (unbuilt: compile and see it in a client), room verbs #3198 (50 room kinds as data, docs/rooms.md; room tests pass; each storey is its own room; every town style and world family fitted with `tools/structures/room_census.py` and `room_fit.py`, fits in `tools/structures/room_fits/`, all 0 off), room rule misreads #3216, themes with no room #3217, out-of-act blocks left in structures #3218.

- Pack tooling and performance items (#3156, #2902, #2905, #3073–#3090, #3126, #2906, #2901): [docs/handoff/open-work-infra-perf.md](docs/handoff/open-work-infra-perf.md).

[gh3463]: https://github.com/cybersicilian/exilecraft/issues/3463
[gh3628]: https://github.com/cybersicilian/exilecraft/issues/3628
[gh3630]: https://github.com/cybersicilian/exilecraft/issues/3630
[gh3631]: https://github.com/cybersicilian/exilecraft/issues/3631
[gh3629]: https://github.com/cybersicilian/exilecraft/issues/3629

- Agents, M, #3573 — Check LocalMobCapMixin applies and mob limits hold across moving players. Compare matched saves and entity counts for tick CPU, scheduling gaps, tag lookups and the late entity spike.
- Agents, M, #3644 — Rank by the projected shrine start and recheck the installed seed with the original spread, links and biome gates.
- Agents, S, #1484 — All 21 boss tables loaded. Check painting, disc and comparator on each first kill and the repeat table on refight.
- Agents, M, #3636 — Resolve the frost and fed-tray checks, then verify natural digs, spell hits and gravity.
- Agents, M, [#3463][gh3463] — Verify host batch results and recovery against a live provider when authorized.
- Agents, M, #3638 — Trace the 17 intermittent Create Dragons Plus polishing IDs and continue the remaining pack audit.
- Blocked, S, #3637 — Verify the older 504/1200 generation on its own next connection or with an authorized owner read.

- Human, S, #3618 and #3613 — One client. Outline a smithy from the post, check its Works bill, bench worker and Jobs (O). File any faults.
- Agents, S, #3626 — Command volley and builder waiting for materials must pass five runs straight or have the cause named.
- Agents, S, [#3628][gh3628] — Ian’s Core and Wilderness build. Tick the sea creatures, eggs, traps, icons and worn wings table in one client.
- Agents, S, [#3630][gh3630] + [#3631][gh3631] — Ian’s Core, Command and Wilderness boot. Verify desert, coast, taiga, swamp towns and hub rails against both issues.
- Human, S, [#3629][gh3629] — Decide reuse of specialist outfits, job icons and Aviari blocks.

## Known issues and gotchas

[Current gotchas and operational cautions](docs/handoff/gotchas-2026-12-29.md).

## Decisions

- #3813 · Keep seeds until successful creation. Filter fixed grants before the limit and explain optional conflicts. Keep existing holdings and Silver Tongue with Notorious. Reading supports defer first lessons without altering text or spending credit.

- [Earlier decisions](docs/handoff/decisions-and-deltas-2026-12-29-am.md).

## Deltas

[Earlier handoffs](docs/handoff/decisions-and-deltas-2026-12-29-am.md#deltas)

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-12-29 13:57 MST** · codex-mcp-client · `main` `3772cd7`→`dd145d1` (12 commits) · `h-9d3941` — Rhev Boul #2274 landed in dd145d142f. Per-viewer boss intro, neutral sales, lethal finger snap on direct or player-attributed attacks. Scoped javac passed on main and concurrent shop sources, 24 offline tests plus a synthetic server check passed. **Next:** Next requested combined build: run RhevSnapGameTest and check the reveal, snap and grave outside the door in multiplayer (#2274). **Decided:** Preserve the season ban. Record death at the exit to keep gear accessible through dimension transfer. Use the built-in click for the snap.
- **2026-12-29 13:49 MST** · codex-mcp-client · `h-65e929` — World Almanac map context menus (#3737). **Next:** Include map_menu.mjs with the next World Almanac website release.
- **2026-12-29 13:45 MST** · codex-mcp-client · `main` `7f157ed`→`fe97647` (13 commits) · `h-8b28e4` — #3709 Alex’s Caves biome colors share the sky blend. Both profiles passed Java 21 color, pin and launcher checks. **Next:** #3798 Check fog, lighting, water, Iris, RAM and frame times. **Decided:** Keep every lookup and store only immutable RGB results. Shared biomeColors switch.
- **2026-12-29 13:45 MST** · codex-mcp-client · `main` `693596c`→`fe97647` (8 commits) · `h-a0a864` — Crafting Grid Progression (#700). Future assemblies use earned space through 6×6. Synced two crystal glass specs and five ledger notes with existing recipes. Indexed check passed with five advisory warnings. CraftGrid accepted 110 patterns and three upgrades at their intended size and rejected each a tier below. **Next:** Follow docs/progression/design-calls-big-grids.md when adding advanced assemblies. Shared map generation is unchanged by this work. **Decided:** Use the shape to show how parts fit together. The table is Act 7, generated six-wide or six-tall recipes start in Act 8. No change to game data.

- **2026-12-29 13:45 MST** · codex-mcp-client · `main` `18e4f32`→`fe97647` (50 commits) · `h-5e07e4` — Starfall Wiki #3798 published at 562869fa7e and integrated at 3772cd71f7. All 25 guides and #3817 link together. Getting Started is 6,357 bytes with four steps and no table. The 19,062-page check and 58 live browser checks passed. **Next:** Wiki complete. #3798 stays with the release owner for game acceptance. **Decided:** Link to the Landfall catalogue and guard the starter at 16 KiB. Keep the technical reference separate. Only the verified wiki paths went to Pages.
- **2026-12-29 13:43 MST** · codex-mcp-client · `main` `61f4fb5`→`e8c9b05` (5 commits) · `h-4a0775` — #3793 Pinned HUD e8c9b05297. Offline layout and visibility passed. **Next:** Check direct and routed pins beside quests in .9. **Decided:** Put the actionable item on a ribbon. Separate the goal fraction and queue count.
- **2026-12-29 13:24 MST** · codex-mcp-client · `main` `80ccd63`→`693596c` (8 commits) · `h-ccc772` — #3709 First Aid buffer replay. **Next:** Verify in play after #3750. **Decided:** Private patch only.
- **2026-12-29 13:16 MST** · codex-mcp-client · `main` `0c54d6e`→`1fc0dc4` (39 commits) · `h-86908d` — #3461 Screened 1,617 perks and 356 feats. Changed 37 perks and 25 feats across combat, movement, workshops, field work, sleep, towns and trails. See tools/skills/mechanics_review.tsv. **Next:** #1821 #3749 Continue check_mechanics.py --open. 531 candidate gaps, 613 traces, 14 partial changes. Pair Core, Compat and Monster Expansion for #3798 trials. No build or launch. **Decided:** Keep an explicit unresolved queue. Description coverage and Java references cannot verify game behavior.
- **2026-12-29 13:18 MST** · codex-mcp-client · `main` `c9360b0`→`95408a2` (11 commits) · `h-d8622e` — Shared server album 1fc0dc4b99 (#3737, #3798). Replaces private albums. 22 Java tests and two real screenshots through Minecraft NativeImage, upload, mock Jev and reopen passed. **Next:** #3798 paired build: verify two players, fog and shared sheets, reconnect, server restart and live Jev on/off per docs/location-screenshots.md. Keep public views reviewed. **Decided:** Bind a single PNG to the world and server map decoration. Serialize comparison per site and send previews only for explored labels. Stream native decode to fit real screenshots.
- **2026-12-29 13:04 MST** · codex-mcp-client · `h-cf8a17` — #3709 Reduced structure placement allocations on both profiles. **Next:** #3798 Verify generation, facing, loot, RAM and frame times.
- **2026-12-29 13:02 MST** · codex-mcp-client · `h-22c627` — #3709 Fixed heap and model key replay. **Next:** Check live RAM and FPS after #3750.
- **2026-12-29 13:00 MST** · codex-mcp-client · `h-43e7e2` — Published #3817, the native Exilecraft Field Guide. **Next:** #3774 and #3789 cover in-game acceptance. **Issues:** opened #3817; closed #3817.
- **2026-12-29 12:53 MST** · codex-mcp-client · `h-1cbadc` — Location screenshots ed80f3da4b (#3737). **Next:** At #3798 pair Core, Wilderness and Worker.
- **2026-12-29 12:49 MST** · codex-mcp-client · `h-c7643a` — #3755 Field Guide, workshop supplies, herbal art, pot exchange and raid trials. **Next:** Test Survival supply and live raids after clearance. **Issues:** opened #3755.
- **2026-12-29 12:26 MST** · codex-mcp-client · `main` `de3565b`→`181f15d` (3 commits) · `h-78e4ad` — #3823 House of Boul clock summons, modded masonry and fixtures, revised cases. 23 offline tests pass. **Next:** Combined playtest including clock, migration, warrants and gallery. **Decided:** One saved site. Only refit matching old stones.
- **2026-12-29 12:15 MST** · codex-mcp-client · `main` `49dd8e1`→`f4d2732` (9 commits) · `h-df79da` — #3709 Two neighbor layouts rejected. Census fixture saved 129.53 MiB heap with three opt-ins. **Next:** Recheck work/rowcost/full at fixed heap when admitted. Live occupancy and FPS after #3750. **Decided:** Keep original lookups and .9 defaults.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-29 13:11 MST** · codex-mcp-client · `h-fb15e1` — Launcher 1.1.6 build 107 signed and published #3706. **Next:** Use 108 or later for any next launcher or rollback.
- **2026-12-29 12:02 MST** · codex-mcp-client · `h-b1880b` — #3709 Reuse overlapping template palettes. **Next:** #3798 Check placement and RAM.
- **2026-12-29 11:39 MST** · codex-mcp-client · `h-eeb77b` — Desktop Changelog #3706 groups notes by topic and highlights player actions. **Next:** Include in the next authorized signed launcher update.
- **2026-12-29 11:32 MST** · codex-mcp-client · `h-a0c867` — #3823 House of Boul. **Next:** Combined arch, town and council playtest. **Issues:** opened #3823.
- **2026-12-29 11:24 MST** · codex-mcp-client · `h-db8c9f` — #3709 Neighbor scan verified 435 .8 jars. **Next:** Replay work/neighborcheck after queue clears.
- **2026-12-29 11:02 MST** · codex-mcp-client · `h-546fdd` — World map routes and live caravan cargo 856826de58. **Next:** #3737 #3798 Verify fog, loads and arrival in paired .9.
- **2026-12-29 11:01 MST** · codex-mcp-client · `h-0cf39c` — #3709 Inline template positions. **Next:** #3798 Check terrain and RAM.
- **2026-12-29 10:48 MST** · codex-mcp-client · `h-cd54a2` — #3798 Mob skins 9a958d8fa8, 28 sheets and 25 tests passed. **Next:** Check mob lighting in .9.
<!-- /composite:deltas -->

## Updating this document
