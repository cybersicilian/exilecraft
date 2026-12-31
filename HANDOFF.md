# Handoff

**Last updated:** 2026-12-31 08:09 MST, by codex-mcp-client: Dial Clearance (#3821) after connected panels 90c61d1ca. Earlier hand-offs are under Deltas and in `ej handoff log`.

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

**2026-12-31 · Industry Inventory [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** Reviewed the flour tag and both Signal Wire patterns. Verify all 2,598 rows with `python3 -B tools/multiblocks/industry.py`. Source only.

**2026-12-31 · [Wireless Controls](http://exo/office/o-bf13c91d81cc) · #3838.** Two Signal Wires per pair of links or controller. Offline checks passed. Next play check covers mixed colours, sensor power and dial outputs.

**2026-12-31 · [Regional Supplies](docs/progression/variant-supplies.md) · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** Local plants, livestock, game, monsters and rock now supply 414 existing recipes and 16 new ones. Pinned and cached generated recipes replayed offline. No pack build. At the next authorized survival check, try Hydroangeas, grass, a stone quern, crop credit, milk returns and regional loot.

**2026-12-31 · [Guide #3774](http://exo/office/o-aed73d0a1fc9)** · Private .9 passed 38/38.

**2026-12-31 · Signals #3838.** 859d6c2019 offline. Check AE2 steps, cargo, climate, Wet Finger, Count, one-way cells and framed controls.

**2026-12-31 · [Nightly .10 Source Integration](https://github.com/cybersicilian/exilecraft/issues/3838).** Ian authorized shared source only. Prioritize Multiblock, Spellforging and City Management. Keep both stopped attempts (cf1ed0e10, 1ae29ddf0) and private fixes. No build, staging, launch, push, publication or hosted writes. Check both construction order interfaces after loss of local authority. [All ten removals](https://github.com/cybersicilian/exilecraft/issues/3751) approved for source review. Preserve original saves. [Play checks](http://exo/office/o-4eb12b2d6f14) remain open, seed 35173 before solo W3838-01. Peer tests deferred.

**2026-12-30 · Portable Item Filters [#3851](https://github.com/cybersicilian/exilecraft/issues/3851).** Filter and Routing Filter share native editors. Legacy stacks protected. Unbuilt.

**2026-12-30 · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) · Campfires and Gliders.** Keep empty lit fires ticking for fuel use. Only Lithium’s lit campfire sleep option changes. The glider check waits for open sky, roof shadow and returning light. Verify fuel exhaustion, regeneration range, rain and both lift transitions on [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).

**2026-12-30 · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) · Pressure Checks.** The .9 test rider could never board and its diver read stale eye fluid. Verify empty-hand boarding, hull damage and repair, wet and dry eyes, two pressure bands and breath loss on [#3838](https://github.com/cybersicilian/exilecraft/issues/3838). Keep the monument trial separate.

**2026-12-30 · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) · Machine Checks.** Both saved .9 assemblers held four oak planks beside empty items-only chests. Check chest refusal and dropper delivery separately. The depot test checks the filtered stack at 64, 16 and the pack default. Run both assembler checks and depotsAreTheRobotsEnds on the combined private candidate under [#3838](https://github.com/cybersicilian/exilecraft/issues/3838). No gameplay change.

**2026-12-30 · [Spellbuilding #3850](https://github.com/cybersicilian/exilecraft/issues/3850) · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** Include `cda871c813` (Rare Ink) after hold. Verify 118 [recipes](http://exo/office/o-7438f5c78eb2) from gathering through book UI and scribing. Supplied tests missed survival and 12 filters changed. [Play](http://exo/office/o-dc786914dc04) · [Checks](http://exo/office/o-44bc464f5398) · [Paired steps](docs/progression/spellbuilding-checks.md). Pair Core, rules, Tinkers, Progression and seven Ars configs. Check tabs, decks, Forge, Jev, Runes, two owners, claims, restart and GatherGameTest storage retries.

**2026-12-30 · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) · Research.** Grand Assembly Table items reserved for Act 8 and 9 capstones validate again. All 114 generated technologies match the previous generator output. Review 29 pre-existing technology file differences before refreshing the tree. Keep the private provider trials separate.

**2026-12-30 · [Pack Materials](docs/progression/pack-materials.md) · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** The .10 source uses pack supplies across origins, field actions, production, defenses, fittings, travel gear, trinkets and tackle through `76e74ba978`. On 1,405 matched grids, vanilla-only costs fell from 78 to 35. Pinned and generated replays agree on all 1,411 current rows. Six paired large layouts, 213 production routes, 92 plans and 197 kits passed offline checks. Use the release owner’s shared build for the [fresh and migrated player checks](docs/progression/pack-materials.md#in-game-checks). No new pack pin or game run here.

**2026-12-31 · [Machine Panels #3846](docs/multiblocks/machine-interfaces.md).** Eight roles across six frame grids. All 48 passed offline recipe, station and collision checks against 22,773 station recipes. Existing mixed-grade faces and IDs retained. No build or boot. Verify crafting, old saves, controls and transfer limits with the serial #3849 owner. Keep #3838 and #3751 holds.

**2026-12-30 · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) · [Follow-Through Register](http://exo/office/o-ccf1884fa338).** All ten .9 client and nine server omissions ran. Across 135 copied-world checks, ten failures matched the control. Only Extended Wrenches and Diamond & Factory lost stock. Keep both until migration. Trial 86, 87 and 133 together privately via #3838. Check 46 on the HUD. Keep 102, 184, 185 and 186 out of existing-world cuts pending terrain and saved sites. The first 186 crashed in game-rule setup. A single background worker let it finish. Preserve both receipts. All 63 groups have findings. Thirteen had related failures.

Run FatalHitGameTest (741fa3a5f2) and the short and duplicate sigil tests (6004a40026) in the combined .10 check. Count graves and credits after a rescue. Verify costs with Neo Vitae 1.1.54. Leave rescue defaults unchanged. Evidence under Codex/2026-12-27/goal-in-exilecraft-go-through-every/work/trial111/intake115.json.

**2026-12-30 · [Ritual Cairn #3789](https://github.com/cybersicilian/exilecraft/issues/3789).** All 33 seals use native pixel art. The two starter patterns stay unchanged. Use the [book’s updated patterns](docs/crafting-stations.md) to reset older wells by hand. Tempest now uses positional cues, rising chalice levels, a compact cast display and a cosmetic fork. Verify all six leaves, offhand costs, bottle and pipe transfers, linked timing, cancellation and flash suppression in play.

**2026-12-30 · House of Boul #3834 · .10** · [Seven rooms and live shop](docs/progression/DESIGN-CALLS.md#nightly-10-city-3834). Stage five packs with the updated supervisor. #3838 P01 owes 20 live checks and nine captures. Use disposable Annal H3838-Ports for committed crossings, never Commons W3838-01.

**2026-12-30 · Living Finance [#3820](https://github.com/cybersicilian/exilecraft/issues/3820)** · [Day Hires and Dated Shifts](docs/finance/implementation-3820.md#day-hires-and-dated-shifts). Payroll checks both hires. Letter purchases require NPC surplus at payment. 156 rule groups and 56 station cases passed. Hosted transfers off. Paired play and migration pending #3838.

**2026-12-30 · #3709** · .8/.9 traits and lighting off. Private [frame caches](docs/state-memory.md#frame-caches-and-note-instruments) and [state thresholds](docs/state-memory.md#block-state-break-even-points). Check reads, frames and RAM via #3750.

**2026-12-29 · [Atlas #3799](https://github.com/cybersicilian/exilecraft/issues/3799)** · New pin and ping radii after .9 are 32/16/8/4/0 blocks. Saved readings persist.

**2026-12-30 · [Nightly .10](http://exo/office/o-9993b05f5c22) · #3838** · [Checks](http://exo/office/o-4eb12b2d6f14). Unpinned. Required Three Scales With Finance on N10-3838-P01 / W3838-01. See night10/PLAN.md and Checks rows 127–147. One private build authorized after all six confirm integration. Include verifyLocalAnnal for the matching local adapter. Check night10/build_readiness.py and the queue before the sole request. Retry seed 35173 before production. 4581324f05 guards #71. Pair dacd8f05b9 and ead0fcb4f finance. Hosted writes off. Pair 85a280282 and 0bddbb3ee for city visits. Retest 6004a40026 sigils, fc06a07c7 Chalk Sign and 1c9c2c2ce Light Fingers. Retest 3b54819cd willow and paper after packaging. 613a15d4b8 adds map targets. 55b1cd3e5d adds fittings. Pair panel v4 through aa2f3be04. #3751 h-719bde and h-1e6357 own .9 trials. Control-b 136/150, fixture 23/29. Client 96 local pass, 42 partial. Reopen stock first. Run ~/Documents/Codex/2026-12-27/so/work/night10/audit.py on main. No removals.

**2026-12-29 · [Launcher 1.1.7 Build 108](https://github.com/cybersicilian/exilecraft/tree/launcher-v1.1.7-b108) · [#3706](https://github.com/cybersicilian/exilecraft/issues/3706)** · Signed update and Nightly .9 history live. Source `18668ab14c`, JAR `3f03662bee07`, ZIP `a2ad1094e15d`. Verified offline 107 → 108, both profile migrations and the installed Mac updater. Keep signing material outside Git.

**2026-12-29 · [Nightly .9](docs/handoff/nightly-9-release-2026-12-29.md) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Client and server are live; multiplayer and visual checks remain under #3798.

**2026-12-30 · [Three Scales of Play](docs/plans/three-scales.md) · #3833 / #3828** · Local main through `1b4c6c6f0c` includes district joins and sight previews, supply trips `ee3d498662`, yard, tools, staffing, skills and Council. Command 15. P01 source checks pass. The single private game remains with #3838. Retry seed 35173 first. Keep the direct setup distinct from actual Charter controls and distant pickup. W3838-01 uses local Commons with #3820. Preserve original saves and captures. The route and checks are in the linked guide.

**2026-12-30 · [Manufacturing #3827](docs/progression/manufacturing.md)** · 15 families, 424 trials passed. The current economy audit and 37 manufacturing tests pass; all 426 provider pins verified, but the full replay needs Core's generated NeoForge development classpath. Run it in the populated combined-build checkout; settlement and Ledger checks remain with #3798. [Gem prices](http://exo/office/o-07aceb2e3208) f5b97d05b9. Map 674b2119d2 covers 27,392 entries. #3840 fixed at 2dc6112040. .9 lacks hook and sign fix 528fc57056.

**2026-12-30 · [Workshop Autocrafting #700 #2575](docs/progression/design-calls-big-grids.md#workshop-autocrafting)** · 268 hand layouts through 6×6. Create fills 12 gaps. AE2, Wixies, Create orders and Oritech parcels use learned patterns. [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) requires [P01 checks 148–158](http://exo/office/o-4eb12b2d6f14). Four expanded tests and six controls selected. Verify the sealed build on the wall, Create logistics, AE2 encoding and delivery, formed ExtendedAE Matrix, Wixie and powered Oritech. Planks alone cannot verify Matrix assembly. Keep specific Ledger rows after defaults.

**2026-12-29 · Hand Tools and Shared Stock [#3830](https://github.com/cybersicilian/exilecraft/issues/3830)** · Hand tools cover pegs, rods, screws and wire. The vise is optional. Powered work credits the same 47 side steps. All 92 plans pass by act. Run `handToolsAndPoweredStockAgree` in #3798 for tool wear and both cast iron finishes on both grids.

**2026-12-31 · [Machine Controls #3821](https://github.com/cybersicilian/exilecraft/issues/3821)** · [World cabinets](tools/gui/machine/README.md) for #3838. Fitted neighbors share rails and a live Wall close-up. Check empty-hand Use on both Lumber Factory faces and Alt + Use on its operator in P01. 22 isolated tests and offline close-up passed. Raised dial figures clear the rim at 12 test angles. Configured tabs on 78 assemblies, raised housings, real port contents and opt-in [Lens](tools/lens/README.md) timing. Checked #3845 and #3847 paid panels and relay interlocks. Guarded native drawer clicks and ended stale grips on rack reload. Run PanelRefreshGameTest.reloadingAFrameEndsTheOldGrip with the paired candidate. Offline checks cover 65 tests, 180 variants, 216 wall projections and 6,128 rotated port views. The earlier private furnace film is silent. Verify both Jade targets, crouch cues, remote demand with local zero, both plate distances, permissions, automation and 45 devices with sound on M3838-Devices in the paired P01 test.

[December 29 materials, item tooltips, Emporium, Rhev, map menus and cargo checks](docs/handoff/items-and-maps-2026-12-29.md)

**2026-12-30 · [Nightly .9 Guides](https://cybersicilian.github.io/exilecraft/guide-crafting.html) · [#3751](https://github.com/cybersicilian/exilecraft/issues/3751)** · Pages b49e33ff3 verified four guides and nine item links. [Gameplay ledger](http://exo/office/o-ccf1884fa338) L–M tracks private .9 trials. Ten Standard omissions recorded 190 scenes. Bare Diamond Factory removal broke two recipes. Same-client reload and local return passed. #42 still needs another speaker and visible dialogue. Server control 136/150, 13 of 63 groups had failing methods. See ~/Documents/Codex/2026-12-29/alr/work/trials/client-evidence.json and trial111. Keep .10 corrections separate.

**2026-12-31 · [Starfall Wiki #3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · [Item References #3842](https://github.com/cybersicilian/exilecraft/issues/3842) live at `e09876271b`.

**2026-12-29 · Metal Sprites #3838** · Local `c7a7a1dfbc` adds 16 `mod_look` icons. Check Andesite Alloy in the next pack and published wiki.

**2026-12-29 · Ledger #3793** · Pinned goal HUD. Playtest pending.

**2026-12-29 · [Economic Observatory](libs/exile-sim/observatory/README.md)** · 244cd26a3e labels public markets by village, nearby pin or chunk centre across the Almanac. 6c2018946. Seattle live boards, 26/26 visible quotes and 643/643 opening prices matched on days 59–61. Native and served replay agree. Day 61 had one copper less than forecast. Pair the game, database and viewer and trace dawn transactions in [#3798](https://github.com/cybersicilian/exilecraft/issues/3798).

**2026-12-30 · #1821 #3838** · 0 catalog reviews open. Historical checks ongoing. Pair-test Borrower credit, Moonsworn consent, rocket rows and combat.

**2026-12-30 · #3838 #3749 #3813** [Creation Trials](docs/creation-playtests.md) · 356 boons and 356 flaws retain grant IDs. P01 pending for draws, payment, Last Stand, fatigue, consent, meal and animal links across character switches.

[December 29 current state and paired-play checks](docs/handoff/current-state-checks-2026-12-29.md)

[Earlier Checks for Amenities, Diary, Skills, Nightly .9 and Worldgen](docs/handoff/field-checks-2026-12-29.md)

[Earlier checks for rendering, plants, gear, trade, party, Atlas and the changelog](docs/handoff/earlier-checks-2026-12-29-am.md)

[December 28 checks, Nightly .8, Seattle and pending client checks](docs/handoff/earlier-checks-2026-12-29-perks.md)

[Earlier checks, Landfall, Fathom pressure and December 20–27 archives](docs/handoff/earlier-checks-and-decisions-2026-12-28.md#earlier-checks).

[28 December checks for towns, quest marks, bladder, meadow art, households, Veil, Ponder and crafting](docs/handoff/checks-2026-12-28-towns.md)

## Triage

- Human, M, #3851 — Check both tiers, old frames and orders in P01.
- Agents, L, #3845 — Verify all six panel grades and mixed retrofits against machine transfers and retained simulation cases through the serial test owner.
- Agents, L, #3838 — Reconcile late sources, measured displays, gameplay evidence and removal decisions before the .10 pin.
- Agents, S, #3836 — Play the Bathhouse and board tutorials on both profiles.
- Blocked, M, #3833 — Verify the first deposit, four paid and staffed sites, two Woodlot seams and reload. Run the separate 78-block pickup and off-duty recall on the matched candidate.
- Blocked, M, #3828 — Follow a paid ingot, hire, Council release, freight, Toolsmith shift, sale and reconnect on W3838-01 with #3820.

- Blocked, M, #3827 — Check assembly, manufacturing, delivery and favours in .10.

- Blocked, M, #3830 — Run handToolsAndPoweredStockAgree and follow the stock and assembly branches in the combined pack.

- Agents, M, #3821 — Verify frame relays, wall interactions, controls, transfers, privacy and original game effects in the paired #3838 device run.

- Blocked, S, #3831 — Check ranked, wrapped and nested tooltips in the next authorized client build.

- Blocked, M, #3825 — Run workshopProfiles on #3798.

- Human, S, #3829 — Compare a tray order with its cargo quote and the board after a shipment.
- Human, S, #3826 — Check contextual tabs, character changes and town prices in the combined client.

- Blocked, M, #3755 — Check material supply and raids in Survival when the game slot clears.

- Agents, L, #3820 — Verify trading UI, autonomous mandates and succession in paired play. Extend institutions, labour and hosted custody.

- Human, S, #3824 — Check spine labels, covered faces, 64 and 18 slots, old saves, hoppers, restart and drops.

- Agents, L, #3834 — Verify both saves, rooms, freight, sky and shop returns on the #3838 pair.
- Human, M, #3823 — Check arch, eleven assignments, shared sky, cameos and private function in play.

- Human, M, #3819 — Check hand joinery, saw filters and masonry on the next combined build.

- Human, M, #3818 — Check improvised routes in Survival.

- Human, S, #3814 — On the published #3798 pair check one-click launch, two players, switching and sign-out.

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

- Human, S, #3799 — Check bearings, privacy, expiry and doubled margins after .9.

- Human, S, #3796 — Try Grandma, Gnome and plain Disguise over a helmet, then an imprinted Wicked Mask in the helmet slot.

- Human, S, #3802 — Check cordage and partial grids up to 6×6.

- Agents, L, #3798 — Complete the paired gameplay, visual and performance checks on Nightly .9.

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
- Agents, L, #3751 — Verify the combined private cuts, fatal hits and sigil payments. Check saved sites and migration on fixtures before retiring providers.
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

[Earlier trials from #3715 through #3705](docs/handoff/field-checks-2026-12-29.md#earlier-trials)

- Owners, M, #3704 — Reconcile each recovered file with its owner and latest main before applying it.

[Earlier play checks](docs/handoff/earlier-play-and-delivery-2026-12-29.md#play-checks) · #3580, #3091, #3337, #3641, #3341, #3699.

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

- [#3852](https://github.com/cybersicilian/exilecraft/issues/3852) · Verify Pb on the animal lead.
- [#3853](https://github.com/cybersicilian/exilecraft/issues/3853) · Update Pages actions for Node.js 24.

- [#3851](https://github.com/cybersicilian/exilecraft/issues/3851) — Run filterTiers, portableRules, mixedPartitions and depotsAreTheRobotsEnds.
- [#3845](https://github.com/cybersicilian/exilecraft/issues/3845) — [Coverage](https://github.com/cybersicilian/exilecraft/issues/3846), [ports and simulation](https://github.com/cybersicilian/exilecraft/issues/3847), [controls](https://github.com/cybersicilian/exilecraft/issues/3848), [acceptance](https://github.com/cybersicilian/exilecraft/issues/3849).
- [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) — Verify .9 carryover and .10 source, dependencies and paired checks.
- [#3836](https://github.com/cybersicilian/exilecraft/issues/3836) — Verify the hot pool, basins and board instructions on both profiles.
- [#3833](https://github.com/cybersicilian/exilecraft/issues/3833) — Check empty founding, districts, worker priorities, drafts, paid construction, permissions, rooms, reload and away growth. See [Three Scales of Play](docs/plans/three-scales.md).
- [#3828](https://github.com/cybersicilian/exilecraft/issues/3828) — Verify a real Export Post delivery, local trade, paid shift, Council ruling and return to the player. See [Three Scales of Play](docs/plans/three-scales.md).

- [#3827](https://github.com/cybersicilian/exilecraft/issues/3827#issuecomment-8209638227) — Verify .10 pack and [settlements across dawn and reload](docs/progression/manufacturing.md#combined-settlement-verification).

- [#3830](https://github.com/cybersicilian/exilecraft/issues/3830) — Verify tool wear, stock identity, aluminium rods versus airframe sheet and the optional craft sequences on #3798. See [Hand Tools and Shared Stock](docs/progression/DESIGN-CALLS.md#hand-tools-and-shared-stock-3830).

- [#3832](https://github.com/cybersicilian/exilecraft/issues/3832) — Check Tofabbit and Tofacon at all three cooking stations after reload.

- [#3821](https://github.com/cybersicilian/exilecraft/issues/3821) — Check [transport](docs/multiblock-look-and-panels.md#tuning-a-connection), sound, redstone, Tinkers and two operators.

- [#3831](https://github.com/cybersicilian/exilecraft/issues/3831) — Verify [item tooltips](docs/feedback.md#the-look-of-a-screen-dusk) at GUI scale 3 and narrow widths, including Alt links, gear comparison and custom mod components.

- [#3822](https://github.com/cybersicilian/exilecraft/issues/3822) — Verify Emporium exchanges, literacy, The Fine Print, lab payments, graft reflexes, extra organs, charts, shared jars and multiplayer in the full pack.

- [#2274](https://github.com/cybersicilian/exilecraft/issues/2274) — Run `RhevSnapGameTest` in the next requested build. Confirm the victim and witnesses see the burst, the grave stays accessible and witnesses can still trade.

- [#3825](https://github.com/cybersicilian/exilecraft/issues/3825) — Run workshopProfiles on #3798. Check painted acacia, Skyroot stools, scaffolding, cast iron finishes, powered furniture, remelting and Ledger hints. See [Workshop Fabrication](docs/progression/DESIGN-CALLS.md#workshop-fabrication-3825).

- [#3829](https://github.com/cybersicilian/exilecraft/issues/3829) — In the full pack, compare an actual tray order, change and board volume with the displayed cargo quote after a shipment.

- [#3826](https://github.com/cybersicilian/exilecraft/issues/3826) — Compare two characters’ offers with the shop. At narrow GUI scales check food warnings, long recipes, gear comparisons, hidden minerals, local seasons, stolen goods and cart limits. See [Tooltip Pages](docs/progression/DESIGN-CALLS.md#tooltip-pages-3826-3829).

- [#3774](https://github.com/cybersicilian/exilecraft/issues/3774) — Recheck D280. G135 stays private.

- [#3789](https://github.com/cybersicilian/exilecraft/issues/3789) — Capture the Nightly workshops and Ritual Cairn in play and check the illustrated instructions.

- [#3755](https://github.com/cybersicilian/exilecraft/issues/3755) — Verify herb drops, pot exchange, loaders, portals and Patch in play.

- [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) — [Living finance acceptance and follow-ups](docs/finance/implementation-3820.md).

- [#3824](https://github.com/cybersicilian/exilecraft/issues/3824) — Run BookcaseGameTest and check [Bookcase Storage](docs/progression/DESIGN-CALLS.md#bookcase-storage-3824) in a client.

- [#3834](https://github.com/cybersicilian/exilecraft/issues/3834) — [.10 City](docs/progression/DESIGN-CALLS.md#nightly-10-city-3834).
- [#3823](https://github.com/cybersicilian/exilecraft/issues/3823) — [House of Boul checks](docs/progression/DESIGN-CALLS.md#house-of-boul-3823).

- [#3819](https://github.com/cybersicilian/exilecraft/issues/3819) — Run handAndPoweredProfiles and check the stump, saw filters, Chipped and Every Compat in Survival. Compare oak and date wood on all five Macaw stair styles. [Patterns](docs/act0-first-hour.md#construction-and-joinery).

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

- [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) — Complete Nightly .9 multiplayer, artwork and performance acceptance on the published pair.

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

- [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) — Test [Live Player Positions](server/README.md#live-player-positions) on Nightly .9. Check profiles, skin, movement before save, dimension travel, logout, expiry, saved layer visits and fog. Check event jumps, playback and Live after succession, land transfers and peace. Verify invasion alerts, private marks and a road detour with the new walking survey. Check [location screenshots](docs/location-screenshots.md#verification) with Jev on and off, then review the remaining public pins.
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

[Earlier play, hosting and launcher checks](docs/handoff/earlier-play-and-delivery-2026-12-29.md#open-work) · #3700, #3702, #3707, #3706, #3704, #3705, #3506, #3497, #3505, #3574, #3703. Keep the receiver offline until requested. Preserve operator keys outside Git and follow the delivery checks before release.

[Play checks for deliveries, wake, delves, bosses and equipment](docs/handoff/older-play-checks-2026-12-29.md) · #3580, #3091, #3341, #3641, #3300, #3297, #3450, #2391, #3337, #3699, #3700, #3595, #3596, #3597, #3600, #3594.

[Earlier open issues by area, including room checks, pack tooling and performance](docs/handoff/earlier-open-work-2026-12-29.md)\n\n[gh3463]: https://github.com/cybersicilian/exilecraft/issues/3463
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

- #3838 · Convert at display and entry to preserve saves. Keep 1 B = 1,000 mB. `python3 -B tools/lang/check_readouts.py`.

- #3821 · Both cabinet views use the same task bindings. A grip follows the installed rack and face revision so a reload ends it and an adjacent refit leaves it in place. Read local redstone separately from relay demand. A fitted route shares the native reading and transfer limits. Keep inventory transfers in the opened panel. Suppress the legacy lever under an active desk.

- [December 29 decisions](docs/handoff/decisions-2026-12-29-pm.md).

- [Earlier decisions](docs/handoff/decisions-and-deltas-2026-12-29-am.md).

## Deltas

[Through 18:58 MST, December 30](docs/handoff/deltas-2026-12-30-through-1858.md)

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-31 08:09 MST** · codex-mcp-client · `h-247222` — Dial Clearance (#3821) after connected panels 90c61d1ca. **Next:** Check panel joins and both Use routes in P01.
- **2026-12-31 07:59 MST** · codex-mcp-client · `h-994714` — Connected Panels (#3821, #3838). **Next:** P01 owner checks both fitted faces, Alt + Use, split and refit.
- **2026-12-31 08:00 MST** · codex-mcp-client · `h-f40799` — Six Machine Panel grades (#3846). **Next:** Run panel GameTests and saved-face checks in the next authorized #3849 build.
- **2026-12-31 07:59 MST** · codex-mcp-client · `h-07af89` — Signal Wire for Create links and controllers (#3838). **Next:** At the next authorized #3838 play check, verify mixed-colour crafts, switch supply transitions and Oritech dials.
- **2026-12-31 07:59 MST** · codex-mcp-client · `h-90498c` — Signals 859d6c2019 (#3838). **Next:** Hold builds.
- **2026-12-31 07:19 MST** · codex-mcp-client · `h-823b0e` — Regional Supplies (#3838). **Next:** Keep .10 held.
- **2026-12-31 05:47 MST** · codex-mcp-client · `h-9e7803` — Starfall Wiki #3842 live at e09876271b. **Next:** Track #3852 and #3853. **Issues:** opened #3842, #3852, #3853; closed #3842.
- **2026-12-31 05:43 MST** · codex-mcp-client · `h-21d56a` — Field Guide 248/248 (#3774). **Next:** Check D280 on the next approved pack.
- **2026-12-31 03:53 MST** · codex-mcp-client · `h-c29084` — Player measurements a9c2ababc7 (#3838). **Next:** At the next authorized #3838 combined test, compare Jade, goggles, machine panels and recipe units.
<!-- /composite:deltas -->

## Updating this document
