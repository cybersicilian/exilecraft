# Handoff

**Last updated:** 2027-01-02 13:53 MST, by me: Custom tool animations paused on request (#3838) Earlier hand-offs are under Deltas and in `ej handoff log`.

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

**Last updated:** 2027-01-02 13:53 MST, by me: Custom tool animations paused on request (#3838) Earlier hand-offs are under Deltas and in `ej handoff log`.

2027-01-02 · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) · Held Tinkers rod uses resolved material sprites, six bending sections, a turning crank and Tide hook tick tension, including offscreen hooks. Core dev client with Magic, Tinkers and Tide checked wood and iron casts and retrieval in first and front third person, plus rear third person for iron. Tension was injected for the load test. Preview excluded unrelated MillRunnerGameTest. Include in next .10.2 package.

2027-01-02 · Adult grazers can drop Sinew (one at 50%). Splints, rod holders and tackle belts use #exile_core:lashings. Tool bindings and carving accept Sinew as Tinkers string material without widening #c:strings. Data checked, unbuilt per checkout policy.

2027-01-02 · MysticAg e174ead547 links the Wither to First Iron Harvest in The Fields. The Dragon still requires only altar placement for this branch.

[Prior .10.2 Builds](docs/handoff/january-2-nightly-10-2-builds.md)

2027-01-02 · [Gunnery and Gunsmithing](https://github.com/cybersicilian/exilecraft/issues/3838) passed 434 server checks. Run `python3 tools/progression/gun_matrix/run.py NEW_DIR`. Jars assembled. RouteIdentityTest blocked the wider suite (#3879).

2027-01-02 · [Nightly .10.2 #3838](https://github.com/cybersicilian/exilecraft/issues/3838) — Combined private candidate ~/Documents/Codex/2027-01-02/goal-exilecraft-guns-should-be-harder/outputs/Exilecraft-0.1.0-alpha.20270101.10.2.mrpack SHA-256 346ddeda98a08efd687389b43a3f7356a652b50c26c16401d5089e8436d9cf2b. All 16 changed Java sources from 05db29f73 to ff01c849f compiled together on Java 21. Source snapshot e2d293ad3 includes a12f6fe66 resolved-count export and sand and gravel fixes. Gun workshop, material models, backpack counts, reloads, 85 px welcomes and quantitative Chemistry included. Verified 176 stock entries, ten offline tests and 378 external mod hashes. [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) still holds release. Pre-fix raw audit flagged four Create outcomes. Targeted sediment checks now pass. Unresolved inputs and three malformed resources still require review. Raw recipes are incomplete evidence. Run quantifiedRegistry and check.py, check both tooltip modes and paired play before signoff. Seattle .10.1 remains held under [#3894](https://github.com/cybersicilian/exilecraft/issues/3894).

2027-01-02 · Nightly .11.1 only · [Regional Kitchens](docs/economy.md#regional-kitchens--nightly-111) [#3895](https://github.com/cybersicilian/exilecraft/issues/3895). Four kitchen orders share cooks and seats. Market audits and 24 focused tests passed against cached classes. No Gradle or pack launch.

2027-01-02 · Station Progression (#3838). Wooden Frames lead into benches and graded machine frames. All working parts and installation fittings use earlier Exilecraft ingredients. Layout and supply checks passed for 112 active plans and three optional plans modeled locally. Unbuilt. Existing structures may need replacement parts.

2027-01-02 · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) · Replace ordinary Kiln and Blast Furnace walls with Kiln Bricks and Firebricks respectively. Copper hinges let a built Kiln fire the shaft lining before first iron. All 13 layouts checked, unbuilt.

2027-01-02 · Nearby supplies cover grid fills, builds and material bills. Type checks and isolated simulations passed. Survival pending [#3893](https://github.com/cybersicilian/exilecraft/issues/3893).

[January 2 Workshop and Interface Checks](docs/handoff/january-2-workshop-checks.md)

[January 2 Gun Checks](docs/handoff/january-2-gun-checks.md) — forging barrels and locks, carving stocks, reloads and balance. Client and GameTest checks pending under #3838.

2027-01-02 — [#3891](https://github.com/cybersicilian/exilecraft/issues/3891) Creative filters retired entries and groups stock in eight themed tabs. Verify the combined client.

2027-01-02 — Grand Assembly uses native Hydraulic Press and Robotic Arm blocks. Supply FE to the press or frame receiver. Manual Tier 3 remains. Run BenchTierGameTest.theGrandTableIsAMultiblock at the next build.

Offhand Field Notes audit in Checks. Run `offhandNotesFollowTools` and verify tooltips next build ([#3838](https://github.com/cybersicilian/exilecraft/issues/3838)).

2027-01-02 — J opens Journal and H controls World Cues. For older profiles use `python3 pack/tools/keybinds/keybinds.py --apply INSTANCE --reserved-only` with Minecraft closed. Verified 12 moves and four Python tests. Java unbuilt.

2027-01-02 · 0.10.2 release hold [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) — 15,409 item and 63 fluid bills in .10.2. Raw vanilla replay flags 32 special recipes including missing live samples. All 27 selected Create ore routes pass with vanilla members. All 250 vanilla stonecutting routes checked offline. Copper and red nether brick retain substrate-first profiles. Unfired mud retains paid dirt stock. Large independent ingredient sets checked per element. 459 of 768 mounted and optical routes priced. Source checks cover 82 woods, 49 Create routes and 167 hardware and frame routes with reference inputs. Require live storage and fluid tags, trim combinations and actual pot face samples. Pending Java compilation and live capture. Recheck other components and unsupported providers before approval.

2027-01-02 — Assembly treats an outstanding fitting as stock before striking. Empty-hand and premature strike cues show a missing item for compatible gun and Tinkers layouts. With Iron's Arms enabled, run gunPlanBuildsAMusket and verify the flint ghost at the stump in the next combined build ([#3838](https://github.com/cybersicilian/exilecraft/issues/3838)).

2027-01-02 — Two-handed station actions, offhand tongs cues and top or side loading are in source. The Diegetics checks and isolated placement and pose probes passed. Run the bench-side GameTest and [offhand play checks](tools/diegetics/README.md#offhand-and-placement-checks) on the next requested build ([#3838](https://github.com/cybersicilian/exilecraft/issues/3838)).

**2027-01-02 · [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) · Item Chemistry.** All 6,636 retained literal item IDs in the progression map have element rows. The .11 atom catalog passes 44 effective composition checks, including coal and wet clay. See [Item Chemistry](docs/materials/atom-machines.md#item-chemistry). No Gradle build or game run.

**2027-01-02 · Station Feedback · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** Anvil placement and strikes name the required hardness. Locked cells and tray recipes show the next upgrade. Awaiting combined build and playtest.

2027-01-02 — Third-person work clips mirror the player's main arm. [Offhand checks](tools/diegetics/README.md#offhand-and-placement-checks) cover both views and steel kits. In-game signoff awaits the next requested build ([#3838](https://github.com/cybersicilian/exilecraft/issues/3838)).

2027-01-02 — TrainingPace scales XP by activity and level with smooth diminishing returns across bursts, party payback and mastery overflow. JDK 21 `python3 tools/skills/check_pace.py` passed all 151 direct rates across 98 boundaries. Pack unbuilt by policy.

**2027-01-02 · NeoTinkers Tanks.** 786fda948 guards null still and flowing NeoTinkers tank textures client-side.

**2027-01-02 · Skip History · [#3887](https://github.com/cybersicilian/exilecraft/issues/3887).** New worlds can skip the pre-Wake survey and simulation via More → Game Rules → Miscellaneous. The default keeps history enabled. Source checks passed for the creation and retry guards. Uncompiled under the shared build policy.

**2027-01-02 · Nightly .10 Loot · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** The private .10 server went from 82 loot parse errors to 20 after restoring 52 block drops and 10 flint entries, then to zero after guarding the 20 optional Seamless Ores drops. F01-16 passed the provider guard. Seattle still has the published .10 package. Continue the private gameplay checks under the single release queue and keep .11 separate.

**2027-01-02 · Open Production** through 460cbe4092. Offline rules passed 2,924 with four skipped. All 10,155 Java sources type-checked. Playtest pending.

**2027-01-02 · [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) · Nightly .11 Syllabary.** [Platform, ink and editor](docs/syllabary.md) use `-Dexile.syllabary11=true` on both sides. A charged lever advanced the inner and exit counters to 1 in the isolated client. The `syllabary` GameTest passed with power interruption, recovery, range and frame checks. The Dusk editor compares Bound and Draft, gives ink and circle feedback, and supports keyboard editing. Focused Java and layout checks passed.

[January 1 Checks](docs/handoff/january-1-checks.md)

**2027-01-02 · [#3883](https://github.com/cybersicilian/exilecraft/issues/3883) · Nightly .11 Atom Machines.** [Chemvault, Atomizer and Fabricator](docs/materials/atom-machines.md) use the materials switch. Targeted Java compilation and isolated checks of 44 bills, 1,331 chamber sizes and all rotations passed. The two GameTests and the combined pack remain to be run.

**2027-01-02 · [#3869](https://github.com/cybersicilian/exilecraft/issues/3869) · [#3874](https://github.com/cybersicilian/exilecraft/issues/3874) · [#3877](https://github.com/cybersicilian/exilecraft/issues/3877) · Infinity and Production.** Act 6–9 fittings, the seven boss machines, eight World Engine wings, physical service routes, 86-part assembly, Recurrence challenges, six industrial builds and five Endless abilities are in source. See exile-core/infinity, exile-frontier/boss, exile-tinkers/infinity, libs/exile-rules/infinity and guide-automation.md. Seven recipe tests, 395 installation outputs, 14 frame layouts in four rotations, 256 service combinations, 15 catalytic routes and eight reward masks passed. The endgame map matches all 302 source rows. The seven supply contacts take separate operating stock and the ore line requires a retained die. The Manifold has a 3+2 socket pair and a Create rail throat. The mod changes await compilation and gameplay verification. [#3873](https://github.com/cybersicilian/exilecraft/issues/3873) tracks matrix drift.

**2027-01-02 · [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) · Nightly .11 Laser Optics.** Silvered Glass, Runeglass, five devices, per-face spell snapshots and arrival redstone are in source. Focused Java checks, pulse arithmetic and recipe checks passed. The combined pack still needs the [optics checks](docs/handoff/nightly-11-agenda.md#laser-power).

**2027-01-02 · [#3880](https://github.com/cybersicilian/exilecraft/issues/3880) · Thaumatic Lenses.** 70a96fd943 adds the spell readers and scoped sentry casting in power/thaumic and compat. The #3879 optics own the injector, routing and bench. Isolated Java 21 compilation with the optics sources succeeded. Recipe and progression entries checked. Hunter and portable inputs compile against the transformed Oritech dependencies. In-game checks await the combined candidate.

**2027-01-02 · [Nightly .11 Agenda](docs/handoff/nightly-11-agenda.md).** Laser power, shared genetics and the Act 7 Gene Lab join material discovery. Verify the staged laser grid in the full pack. Build the Gene Lab and connect bee and tree breeding to the shared genome.

[Feature Checks for January 1–2](docs/handoff/january-2-feature-checks-and-backlog.md#feature-checks)

[December 31 Follow-Up](docs/handoff/december-30-31-checks.md#december-31-follow-up)

[December 30–31 Industry, Signals, Materials, Filters, Crafting and Orders](docs/handoff/december-30-31-checks.md#feature-checks)

[December 31 Release Notes](docs/handoff/december-30-31-checks.md#december-31-release-notes)

[December 30–31 Release Checks](docs/handoff/december-30-31-checks.md#release-checks)

**2026-12-29 · [Nightly .9](docs/handoff/nightly-9-release-2026-12-29.md) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Client and server are live. Check multiplayer and visuals under #3798. [Launcher, Guide, Atlas and memory checks](docs/handoff/nightly-9-release-2026-12-29.md#verification-notes) include #3750.

[December 29–31 construction, manufacturing, hand tools, machine controls, guides and earlier checks](docs/handoff/december-workshops-and-guides.md)

## Triage

- Blocked, M, [#3895](https://github.com/cybersicilian/exilecraft/issues/3895) — Verify physical food orders, linked trade and reload in the next authorized .11.1 pack.

- Agents, S, [#3891](https://github.com/cybersicilian/exilecraft/issues/3891) — Check Creative pages and search in the next combined client with the new progression tag.

- Agents, XL, [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) — Finish quantitative coverage before #3838.

- Blocked, M, [#3856](https://github.com/cybersicilian/exilecraft/issues/3856) — Integration owner to check novice, veteran and reset on the same equipment.

- Blocked, M, [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) — Exercise the two-desk circuit and the ink recipe on the next combined .11 build.

- Blocked, M, [#3883](https://github.com/cybersicilian/exilecraft/issues/3883) — On the combined .11 build verify the three structures, atom conservation, study, shared withdrawals and the disabled path.

- Agents, XL, [#3877](https://github.com/cybersicilian/exilecraft/issues/3877) — Exercise the seven service lines, bearing railway, commissioning and moon outpost. Verify the supply and recovery path for each stage.
- Agents, XL, [#3874](https://github.com/cybersicilian/exilecraft/issues/3874) — Verify the Dimensional Manifold, paired Cold Room fight, five abilities and multiplayer rewards in the combined pack.

- Blocked, M, [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) — Verify the .11 optical route, six-face lens and full-receiver clock on the next combined build.

- Blocked, M, [#3880](https://github.com/cybersicilian/exilecraft/issues/3880) — On the combined .11 candidate verify engraved pages and last-lens payment across a mirror.

- Agents, XL, [#810](https://github.com/cybersicilian/exilecraft/issues/810) and [#54](https://github.com/cybersicilian/exilecraft/issues/54) — Implement shared breeding and the Act 7 Gene Lab. Prove an earned allele survives imprinting, breeding and reload.

- Blocked, M, [#3878](https://github.com/cybersicilian/exilecraft/issues/3878) — Verify the biotic greenhouse loop and combat in the combined pack.

- Human, M, [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) — Verify paper controls and unload/reload in a full pack world.

- Blocked, M, [#3875](https://github.com/cybersicilian/exilecraft/issues/3875) — Run the fixed transport GameTests on the next authorized combined build and check a live belt line.

- Blocked, M, #3872 — Test a player-built Recurrence line and Tinkers casting on the combined pack.

- Blocked, M, [#3870](https://github.com/cybersicilian/exilecraft/issues/3870) — Exercise all six frames, flight seats and the paver in the next integrated build.

- Blocked, S, [#3871](https://github.com/cybersicilian/exilecraft/issues/3871) — Verify both recipes and the scanner against a live Mk. 1 in the shared #3838 build.

- Blocked, M, [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) — Use the next integrated [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) build to verify both profiles on the same pre-change save copy with matching client and server.

- Agent, M, #3864 — Verify heat migration and the generated planner against the next integrated pack.

- Agent, M, #3863 — Confirm replayed recipe grids and sparse item pages.
- Blocked, M, [#3861](https://github.com/cybersicilian/exilecraft/issues/3861) — Verify whole and crushed feed, grade changes, reload and multiplayer Ledger pages on the combined .10 build.

- Blocked, S, #3862 — Test recipe methods in-client.

- Blocked, M, #3860 — Check hand filing, gear pours, press ownership, legacy molds and supported basins on .10.

- Agents, XL, [#3859][3859] — Verify powered chains, privacy, vise, reload and .10 off.

- Blocked, M, #3858 — Check worker programs, native fallback and all seven targets in the next authorized build.

- Human, M, #3851 — Check both tiers, old frames and orders in P01.
- Agents, L, #3845 — Serial #3849 tests of circuits, lanes and hatches.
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

[39 Earlier Playtests for the Human Lane](docs/handoff/december-30-31-checks.md#human-playtests)

- Agents, L, #3798 — Complete the paired gameplay, visual and performance checks on Nightly .9.

- Human, M, [#267](https://github.com/cybersicilian/exilecraft/issues/267) — Verify the 4+4 foundry recipe in EMI and craft one ingot. Check the motor and conversion tooltips.

- Human, M, #3759 — Check remaining layouts, motion, reload and independent remote rendering on a dedicated server.

- Human, S, #3757 — Confirm Exo approval and a successful first daily retention receipt, including a safe no-op.

- Blocked, L, #3750 — h-d65612 to verify explicit Mac clearance, finish the source review, then build, test and deploy the paired Nightly. Compare two isolated visits per profile.
- Agents, L, #3751 — Verify all ten removals together on fresh worlds, including site generation, fatal hits and sigil payments. Preserve the save-loss warning.
- Blocked, L, #3749 — Run the 356 boon trials on a paired build.
- Agents, L, #3709 — Prioritize .8 Compact and Standard. Compare paired .7 routes, RAM, GC, reload and rejoin. Verify 8 GB Windows headroom with a player.
- Human, S, #3737 — Verify live map and shared photos at #3798.
- Blocked, S, #3733 — Verify open and closed vents in pack.
- Blocked, S, #3730 — Test steam and fire rates in pack.
- Agents, S, #3728 — Restore the installer fixture so all nine backup tests pass.
- Human, S, #3746 — Verify two accounts on the server list with distinct characters.

- Blocked, S, #3719 — Verify racks, pans, armor and packs at the next build.
- Agents, M, #3724 — Recheck 40 station clashes on the release index.

[Earlier Trials and Recovery Through #3722](docs/handoff/earlier-checks-2026-12-31-lua.md#earlier-trials)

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

- [#3895](https://github.com/cybersicilian/exilecraft/issues/3895) · Nightly .11.1 Regional Kitchens in Survival.

- [#3893](https://github.com/cybersicilian/exilecraft/issues/3893) · Verify nearby supplies and refunds in Survival.

- [#3891](https://github.com/cybersicilian/exilecraft/issues/3891) — Verify the Creative cleanup with modded variants and Creative-only items after reload.

- [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) — Verify every stack and recipe. See tools/chemistry/README.md.

- [#3887](https://github.com/cybersicilian/exilecraft/issues/3887) — Playtest Skip History on new worlds with the rule on and off, including reload and pending history retry.

- [#3856](https://github.com/cybersicilian/exilecraft/issues/3856) — Run GameTests and paired checks on disposable copies with #3838 and #3883. Compare hand, pack, terminal, Alt + Use, shared 6×6, powered work, precision cuts, quench, lab and atom bills. Check costs, credit and missing inputs.

- [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) — Verify crafting, upgrades, re-encoding and nested operation in the [combined .11 world](docs/handoff/nightly-11-agenda.md#syllabary).

- [#3883](https://github.com/cybersicilian/exilecraft/issues/3883) — Run the [Atom Machines sequence](docs/handoff/nightly-11-agenda.md#atom-machines) with the .11 release owner. Check study, stock recovery, automation and reloads.

- [#3869](https://github.com/cybersicilian/exilecraft/issues/3869) — Verify the post–Act 3 production chains in survival, including the Enderic Laser and Bedrock Extractor.
- [#3873](https://github.com/cybersicilian/exilecraft/issues/3873) — Check the missing iron pouring entry and reconcile the generated progression reports.
- [#3874](https://github.com/cybersicilian/exilecraft/issues/3874) — Verify real industrial transfer, rail passage, boss combinations and the full playthrough. Test save/reload, ingot recovery, Starseed refunds and multiplayer ownership.
- [#3877](https://github.com/cybersicilian/exilecraft/issues/3877) — Validate active service loss and restart, manufacturing, real train routing, staged stability, region effects and moon terraforming.

- [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) — Run the full-receiver GameTest and verify the [optics sequence](docs/handoff/nightly-11-agenda.md#laser-power) in a disposable .11 world.

- [#3880](https://github.com/cybersicilian/exilecraft/issues/3880) — Run LensSpellGameTest and verify spell families, reloading, author presence, override and handheld/hunter coverage in the pack.

- [#3878](https://github.com/cybersicilian/exilecraft/issues/3878) — Run greenhouse_breeding with Tinkers and verify both forms in play.

- [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) — Full pack acceptance for the Quantum Illuminator. See the three-dimension fixture in tools/multiblocks/gametest/quantum.

- [#3875](https://github.com/cybersicilian/exilecraft/issues/3875) — Run BeltBodyGameTest.fixedMachineTransfers, fixedOutputFeedsBeltWithoutFunnel and retainedKilnHatchUsesNativeAdmission. Check both directions, blocked belts, tunnels, Hold and Eject, sealed ports and dismantling on the next build.

- [#3872](https://github.com/cybersicilian/exilecraft/issues/3872) — Verify the charger feed, fight through reload and cast Infinity from the last arena's reward.

- [#3870](https://github.com/cybersicilian/exilecraft/issues/3870) — Run the mortar, pilot and paver GameTests on the shared candidate. Verify blocked and rotated deployments, stock after reload, driver input and engine draw.

- [#3871](https://github.com/cybersicilian/exilecraft/issues/3871) — Check Mining 44/45, claimed and unloaded sites, matching client/server protocol 3 and FE in both directions.

[Open Work for January 1–2](docs/handoff/january-2-feature-checks-and-backlog.md#open-work) includes earlier issue links, owners and verification steps. All release holds remain in force.

[gh3628]: https://github.com/cybersicilian/exilecraft/issues/3628
[gh3630]: https://github.com/cybersicilian/exilecraft/issues/3630
[gh3631]: https://github.com/cybersicilian/exilecraft/issues/3631
[gh3629]: https://github.com/cybersicilian/exilecraft/issues/3629

## Known issues and gotchas

- #3856 — Run `python3 -B tools/progression/test_open_production.py`. Compare shared baselines.

[Current gotchas and operational cautions](docs/handoff/gotchas-2026-12-29.md).

## Decisions

2027-01-02 · Ian moved the Kingdoms Reborn city-builder direction to .11.1. Keep the four regional foods together for that release. Existing workshop orders let households and traders compete for the same stock.

- **Item Chemistry ([#3889](https://github.com/cybersicilian/exilecraft/issues/3889)).** Allow losses, forbid surplus. Preserve assay and mark estimates.

- [Production and Practice](docs/progression/README.md#production-and-practice) — Player skill can compensate at level 1. Training improves handling, speed or yield. Hands start at 3×3. Larger stations keep physical costs.

- [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) — A binding owns the drawing and pays upkeep at its desk. The physical Runes run the signal so their targets and memory persist. The first platform accepts one Fork and a common Join.

- **2027-01-02 07:54 MST** · codex-mcp-client · `h-898694` — 801d59d3e1 updates the .11 Syllabary editor with Dusk styling, symbolic stroke actions, inline ink and replacement feedback. **Next:** Check the redesigned editor in the isolated client when the shared game slot opens.
- **Atom Machines (#3883).** Reuse MakeupData for identities and explicit game units for quantities. A complete bill settles in one tick, so no partial reservation survives a restart. Revalidate the connected route before each payment.

- #3874 and #3877. Two challenges pay three ingots. Full operation uses ten ring ingots, seven suppliers and a second Seam endpoint. Keep each machine's stock and sockets recoverable. The tool's single catalyst selects its ability. Omniform takes custody of the other tools.

- #3880. Hunter and Portable Laser shots enter registered optics on a paid hit. A relay takes the pulse in place of direct damage, mining or an explosion. Check both handheld modes, hunter targeting and ordinary hits in the next fork candidate. Snapshot a selected spell at engraving, reserve a forged flight's maximum cost for its own delayed effects and restore sentry mana after each prepaid resolution.

- #3879. Silver foil and crystal glass supply the optical base. A marked combiner input selects one spell. Sample arrival on the following tick for ticker-order independence.


- #3878. Grow in the house and repair the original with matching tissue pairs and names.

- #267. Build and stage Oritech like Tide. Migrate only the hash-verified upstream jar. #3876 shares live laser power equally across loaded outlets.

- [#3875](https://github.com/cybersicilian/exilecraft/issues/3875) — Use public sided inventory. Create handles tunnel routing and spacing. Each moving segment takes one product per second from a touching fixed outlet. Fitted ports retain their paid routes.

- [#3870](https://github.com/cybersicilian/exilecraft/issues/3870) — Use materials and physical layouts for production. Remove the new hard skill gates. A forming hammer consumes each complete emplacement and carried components once. Forward travel paves from the hopper. Piloting belongs to Wayfarer.

- [#3871](https://github.com/cybersicilian/exilecraft/issues/3871) — Use the drill’s actual column for the estimate. An Act 6 transformer and steel components replace the late materials.

- [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) — Pool exact immutable values and repeated path fragments while keeping every registry key. Components can cost more per stack and would require migration for existing worlds.
- [#3864](https://github.com/cybersicilian/exilecraft/issues/3864) — Reapply the same removal rules after startup and reload. Cut indirect fossil outputs by ID. Preserve heat inputs for the kiln, hearth and beam under pack-owned IDs. The ledger's broad recipe descriptions defer to the pack's precise rule files so specific kept recipes survive.

- #3860 — Keep forging primary and Tinkers in charge of piped pours. The vise and shop share cuts so material, temper and GTNH yields agree.

- [#3859][3859] — Keep native costs and identities. Keep observations private to each character.

[3859]: https://github.com/cybersicilian/exilecraft/issues/3859

- #3858 · Lua selects native jobs before dispatch. Keep stock, power, combat and travel in native code. Release expired orders to autonomous work. A fleet order reserves no stock.

- #3838 · Convert at display and entry to preserve saves. Keep 1 B = 1,000 mB. `python3 -B tools/lang/check_readouts.py`.

- #3821 · Both cabinet views use the same task bindings. A grip follows the installed rack and face revision so a reload ends it and an adjacent refit leaves it in place. Read local redstone separately from relay demand. A fitted route shares the native reading and transfer limits. Keep inventory transfers in the opened panel. Suppress the legacy lever under an active desk.

- [December 29 decisions](docs/handoff/decisions-2026-12-29-pm.md).

- [Earlier decisions](docs/handoff/decisions-and-deltas-2026-12-29-am.md).

## Deltas

- **2027-01-02 13:59 MST** · me · `main` at `d72b82f`, no commits · `h-1a6a5e` — 0.10.2 d4d7730dd adds 93 bills, 459/768 mounted and optical routes now priced. 54 tests per branch. **Next:** #3889 and #3838 held. Resolve 38 mounted inputs including superconductors, research workpieces, fluid routes, 32 vanilla specials and runtime stack evidence. **Decided:** Account for two coke from upgraded hearths and two dusts per graphite. Verify retained dies and both coil yields.

- **2027-01-02 13:53 MST** · me · `main` `2103fd1`→`ab39f7c` (1 commit) · `h-0c527b` — 0.10.2 bc4bd841c adds 550 item bills, 416/768 mounted and optical routes pass with reference tags. Both branches pass 50 tests. **Next:** #3889 and #3838 held. Resolve 41 mounted inputs. Review Exo scratch in ~/Documents/Codex/2027-01-02/goal-every-item-in-exilecraft-should/work/lanes for motor, magnetic, coke, ae, special, kits, oritech, dynamic. Test live stacks and recipes. **Decided:** Use lower powered frame cost, resolve logic and timer cycles from paid starts, preserve unresolved alternatives as blockers.

- **2027-01-02 13:53 MST** · me · `main` at `ab39f7c`, no commits · `h-d7ef4c` — Custom tool animations paused on request (#3838) **Next:** Leave disabled until requested. Review kit occlusion and paddle grip before re-enabling (#3838). **Decided:** One switch bypasses work events, paired hands and custom held models. Preserve the code for later.

- **2027-01-02 13:43 MST** · me · `main` `4dba284`→`2103fd1` (1 commit) · `h-908faa` — Paired grips for sketching, assay, survey and heavy tools (#3838) **Next:** Review new grips on the next requested client run (#3838). **Decided:** Attach wrists to the same transforms as moving parts. Preserve one-handed fallback for occupied offhands.

- **2027-01-02 13:42 MST** · me · `main` `7ee2de0`→`4dba284` (1 commit) · `h-a546d0` — 0.10.2 28c1dd26f adds 35 Create quantities. Both branches pass 47 chemistry tests covering 49 Create reference routes. **Next:** #3889 and #3838 held. Resolve 73 remaining direct mounted inputs, working parts, dynamic stacks, 32 vanilla specials and the live candidate audit. **Decided:** Preserve gold Act 2 and brass Act 3. Check the first installed cog and each weighted outcome independently. Replace clock, crushed gold and ingot failures with paid salvage.

- **2027-01-02 13:36 MST** · me · `main` `1d0d2c8`→`7ee2de0` (11 commits) · `h-c0df50` — Checked the 3D Tinkers fishing rod in both hand views with Tide (#3838) **Next:** Include in the next .10.2 package and check live fish fights. **Decided:** Use hook ticks for tension so the rod bends even with the bobber behind the camera.

- **2027-01-02 13:34 MST** · me · `main` at `118c003`, no commits · `h-f6446c` — 0.10.2 0457acc3c adds alloy and hardware quantities. 43 tests per branch, 167 reference routes. Both local checks reject the existing archive. **Next:** #3889 and #3838 held. Resolve 92 missing direct inputs to 768 mounted recipes, dynamic stacks, alternate provider routes and 32 vanilla specials. Require live candidate replay. **Decided:** Count surviving tools in full. Powered yields bound retained quantities. Loss is implicit.

- **2027-01-02 13:25 MST** · me · `main` `33e1f6a`→`dbc98b9` (1 commit) · `h-899eea` — Patch ecd4fbfd5 quantifies 466 more items. Both branches pass 41 tests, including 328 storage recipes and 303 stump log alternatives across 81 stumps. **Next:** Verify actual stripping, tags and all #3889 provider recipes. Audit 0.10.2 separately because its shaped recipe set differs from .11. **Decided:** Reserve bark for unstripped logs. Include copper fittings and minimum cordage. Avoid assuming non-item blocks register as items.

- **2027-01-02 13:17 MST** · me · `main` `fa6d6b6`→`6016322` (1 commit) · `h-559969` — Patch a0b641f12 adds 375 item quantities. Both branches passed 39 offline tests. Raw vanilla flags 32 special recipes. Earlier feature detail and backlog retained under docs/handoff. **Next:** Verify Exile Core items, generated stacks, special recipes and live providers before #3889 approval. **Decided:** Budget full simultaneous ore recovery. Retain the least amount paid across alternate ingredients.

- **2027-01-02 13:06 MST** · me · `h-036f7f` — Patch 9ee04051f adds 244 item and four fluid quantities. **Next:** Live fluid tags and actual sample checks pending.

- **2027-01-02 12:58 MST** · me · `h-ee96c3` — Patch 691a09646 adds four stack-specific pot faces. **Next:** Require the live trim and pot probes on the actual candidate.

- **2027-01-02 12:54 MST** · me · `h-e4294c` — Two-handed tool grips and camera framing verified in 35 paired dev scenarios (#3838) **Next:** Check optional mod triggers with the full pack under #3838.

- **2027-01-02 12:52 MST** · me · `h-551d6b` — Patch a726921c2 accounts for current trim and requires runtime assembly evidence. **Next:** Check actual smithing and replacement at authorized registry run.

- **2027-01-02 12:47 MST** · me · `h-ea1771` — Patch 6c9565d02 adds equipment, workstations and nine smithing transforms. **Next:** Audit trim stacks, special recipes, missing food and remaining providers before #3889 approval.

- **2027-01-02 12:44 MST** · me · `h-0ba4ab` — Patch 8910e92a6 verifies 39 vanilla dye and 32 Create mill routes. **Next:** Cover remaining gear, food, special recipes and loaded overrides before #3889 approval.

- **2027-01-02 12:40 MST** · me · `h-48e745` — Patch 1fdc1761b adds 526 item quantities. **Next:** Dyes, smithing, special recipes, modded alternatives and live registry evidence remain under #3889.

- **2027-01-02 12:38 MST** · me · `h-aaae48` — Patch a7d56d025 validates large recipe sets. **Next:** Resolve cherry, bamboo, warped and crimson stock.

- **2027-01-02 12:33 MST** · me · `h-789784` — Test exact mud quantities against dirt instead of requiring unpaid aluminum. **Next:** Audit alternate mud and clay processing and retain #3889 hold.

- **2027-01-02 12:31 MST** · me · `h-1d4ec6` — Keep bulk substrate first. **Next:** Verify live mill_runner recipe and all other providers before #3889 signoff.

- **2027-01-02 12:27 MST** · me · `h-490c2f` — Gun matrix passed 434 cases (#3838). **Next:** Wider suite awaits optics (#3879).
- **2027-01-02 12:28 MST** · me · `h-f66a98` — Patch a5d021643 adds 3,404 item bills and checks all 250 vanilla stonecutting routes. **Next:** Keep #3889 and #3838 held for missing quantities, unsupported recipes, live registry replay and deployment checks.

- **2027-01-02 12:16 MST** · me · `h-9c14f0` — 0dfe37565 verifies both directions for 122 quantified Chipped groups, 2669 variants (#3889). **Next:** Complete other base stock and check actual live tags and integrations.

- **2027-01-02 12:12 MST** · me · `h-3e100d` — ChemLib formulas and metal forms e8331075e (#3889). **Next:** Verify glass alternatives in live export.

- **2027-01-02 12:09 MST** · me · `h-376171` — MysticAg e174ead547 links Wither and Star to The Fields through the first ripe iron harvest. **Next:** During the next pack playtest, follow Star Grit in The Fields and right-click ripe Iron Seeds.

- **2027-01-02 12:08 MST** · me · `h-983d8f` — 00e5a3293 resolves 4,849 captured generated batches (#3889). **Next:** Test actual chest alternatives and fitted recipes at runtime.

- **2027-01-02 12:04 MST** · me · `h-43f71c` — Timber stock 1424acf75 on 0.10.2. **Next:** Verify live alternatives and quantify remaining composite and generated items.

- **2027-01-02 11:58 MST** · me · `h-2af6a4` — Voxel-based pottery at 46b7104cc on .10.2 (#3889), plus .11 kiln bricks and assembly refresh. **Next:** Complete remaining quantities and provider coverage before approval.

- **2027-01-02 11:54 MST** · me · `h-a4a440` — Sediment e2d293ad3 and proof replay a12f6fe66 (#3889). **Next:** Finish quantity coverage before release.

- **2027-01-02 11:44 MST** · me · `h-2b04e2` — Gunnery and Gunsmithing across both firearm families (#3838). **Next:** Next approved pack run: gunTradeAndChambers and gunDamageAfterSwappingToBow, paired shots, fan, coatings, safety and splash.
- **2027-01-02 11:48 MST** · me · `h-9cfa7b` — 0.10.2 source bd2f1978c guards publication and permits implicit losses (#3889 #3838). **Next:** Complete count coverage and surplus remediation.

- **2027-01-02 11:41 MST** · me · `h-3a371f` — Expanded #3889 release hold. **Next:** Use tools/chemistry/README.md.

- **2027-01-02 11:35 MST** · me · `h-896c00` — Articulated the pestle, drill, roller, kits, striker, cutters and survey instruments **Next:** Verify both hand views on the next approved client run (#3838).

- **2027-01-02 11:24 MST** · me · `h-1d7e50` — Nightly .11.1 Regional Kitchens (#3895). **Next:** Verify the .11.1 pack in Survival and linked towns under #3895. **Issues:** opened #3895.

- **2027-01-02 11:23 MST** · me · `h-196665` — Chained stations, frames and fittings through prior Exilecraft parts (#3838). **Next:** Verify in game at the next requested build (#3838).
- **2027-01-02 10:49 MST** · me · `h-6e6dad` — Kiln Bricks from pit-fired shingles and a wet tray. **Next:** Run KilnGameTest and SmeltingGameTest on the next requested build (#3838).
- **2027-01-02 10:52 MST** · me · `h-843ea8` — Nearby crafting, construction and material payments. **Next:** Combined Survival verification #3893. **Issues:** opened #3893.

- **2027-01-02 10:49 MST** · me · `main` `52703db`→`a5d9fb0` (13 commits) · `h-331dab` — Organized Creative into eight themed groups. Retired entries removed from category and search lists. Standalone and datapack checks passed. **Next:** Check full client tabs and search under #3891. **Decided:** Keep explicit Creative-only supplies, variant stacks and item owners. Use the shared progression tag. **Issues:** opened #3891.

- **2027-01-02 10:45 MST** · me · `h-3f8d72` — 7a8218be1 powers formed Grand Assembly with native heads. **Next:** Run BenchTierGameTest at next build.
- **2027-01-02 10:44 MST** · me · `h-add5fb` — Added offhand Field Notes CI audit and missing notes (#3838). **Next:** Verify offhand tooltips next build (#3838).
- **2027-01-02 10:34 MST** · me · `h-5e447f` — Audited offhand tool notes and added shared ability checks, skill and station instructions, and optional pack tags (#3838). **Next:** Run offhandNotesFollowTools and verify station priority with Left Handed and third-party items on current pack (#3838).
- **2027-01-02 10:34 MST** · me · `h-d5b982` — Gunnery covers 11 gun plans and shooter-only damage (#3838). **Next:** Run gunDamageAfterSwappingToBow at the next approved combined GameTest pass.
- **2027-01-02 10:07 MST** · me · `h-a7b73b` — Animated held tools across 25 work verbs **Next:** Check first and third person in the next approved client pass (#3838).

- **2027-01-02 10:03 MST** · me · `h-f58f6f` — Item Chemistry (#3889) landed on 0.10.2 at e04fe99f5. **Next:** Verify the live registry and tabs with #3838 and repeat with #3883.

- **2027-01-02 10:04 MST** · me · `h-0b392a` — Derived offhand Field Notes from tool capabilities and registered actions (#3838). **Next:** Run offhandNotesFollowTools on the combined build (#3838).
- **2027-01-02 10:04 MST** · me · `h-d201d7` — Gun fitting, live ammunition, material models and phased reloads (#3838). **Next:** Next requested build: run both gun bench GameTests and verify GUI, F5 and both ammo families.
- **2027-01-02 09:59 MST** · me · `h-6e19dc` — Added offhand instructions to shared item Field Notes for seven tool categories (#3838). **Next:** Verify tool notes in the next combined client build (#3838).

- **2027-01-02 09:36 MST** · me · `h-a5ffcc` — Added two-handed work beats, consumable visuals, anvil and assembly base loading, station hints and supported steel kits (#3838). **Next:** On next requested build run StationGameTest.loadPartsThroughBenchSide and tools/diegetics/README.md Offhand checks in both views. Check the final additive and bucket return. **Decided:** Reuse server work beats and real stock acceptance. Keep ambiguous assembly starts on sneak. The client retains only a short-lived picture of a spent item.

[January 1–2 Work Deltas](docs/handoff/january-1-2-work-deltas.md)

[Through 18:58 MST, December 30](docs/handoff/deltas-2026-12-30-through-1858.md)

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2027-01-02 09:15 MST** · me · `h-9727b1` — Replaced XP burst ceilings with continuous diminishing returns. **Next:** Use python3 tools/skills/check_pace.py for pacing regressions.
- **2027-01-02 09:09 MST** · me · `h-1d4e86` — Rebalanced skill XP and limited routine bursts. **Next:** Use tools/skills/check_pace.py when tuning activity rates.
- **2027-01-02 04:38 MST** · codex-mcp-client · `h-36b3bb` — Open Production #3856 through 460cbe4092. **Next:** Check the same setups with novice, expert and reset operators on the next authorized build.
- **2027-01-01 23:12 MST** · codex-mcp-client · `h-10f920` — Oritech 1.2.15 is a shared private fork in the pack. **Next:** Full client, foundry and reload checks under #267 and #3876.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2027-01-01 23:03 MST** · codex-mcp-client · `h-cb6ecb` — Added biotic spear and coat cultivation and repair. **Next:** Run greenhouse_breeding with Tinkers and check combat, grade and reload in play under #3878. **Issues:** opened #3878.
- **2027-01-01 22:05 MST** · codex-mcp-client · `h-7b6dcd` — Added the Act 9 Quantum Illuminator and optical outlet, controller art, recipe, Ledger blueprint and progression. **Next:** Verify #3876 on the next authorized build with the Oritech fork #267 and a cross-dimensional multi-end link. **Issues:** opened #3876.
- **2027-01-01 21:16 MST** · codex-mcp-client · `h-cc2c44` — Shared variant data behind existing IDs in 2009d0982b (#3865). **Next:** On the next #3838 pair, run the #3865 old-save, crafting, furniture, rejoin, reload and memory checks in docs/variant-data.md. **Issues:** opened #3865.
- **2027-01-01 18:54 MST** · codex-mcp-client · `h-b696ed` — Integrated the Arrastra and Rocker Box with native frames, fittings, drives, previews, animated models, Ponder and wiki plans. **Next:** Keep compilation, GameTests, remote Ledger and visual checks in the private #3838 queue.
- **2027-01-01 18:22 MST** · codex-mcp-client · `h-93a8cc` — Landed e586f384b8 locally. **Next:** Under #3863 confirm managed replay and fill sparse entries. **Issues:** opened #3863.
- **2027-01-01 17:56 MST** · codex-mcp-client · `h-4f6972` — Recipes and Nearby tabs now flank the nameplate and open independent outer panels. **Next:** Verify #3862 with the #3838 release owner at multiple GUI scales, including backpack tabs, focus, transfers, highlights and recipe methods.
- **2027-01-01 17:33 MST** · codex-mcp-client · `h-75c087` — Fence joinery #3819 landed locally in 279f6c656c. **Next:** Under #3819 rerun ~/.local/bin/agent-check -- python3 -B /Users/iancaltabiano/Documents/Codex/2027-01-01/ap/work/test_fences.py when capacity opens.
<!-- /composite:deltas -->

## Updating this document
