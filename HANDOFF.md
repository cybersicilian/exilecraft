# Handoff

**Last updated:** 2027-01-02 12:54 MST, by me: Two-handed tool grips and camera framing verified in 35 paired dev scenarios (#3838) Earlier hand-offs are under Deltas and in `ej handoff log`.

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

2027-01-02 · 0.10.2 release hold [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) — 13,716 item and 59 fluid bills in .10.2. All vanilla plank alternatives quantified. All 250 vanilla stonecutting routes checked offline. Copper and red nether brick retain substrate-first profiles. Unfired mud retains paid dirt stock. Large independent ingredient sets checked per element. Require live fluid tags, trim combinations and actual pot face samples. Pending Java compilation and live capture. Recheck other components and unsupported providers before approval.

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

**2027-01-02 · [#3859][3859] · Lab Bench.** Private notebooks for hand trials and crate batches. Legacy sharing records round-trip as inactive data. 30 material rule tests, three lab checks and four catalog checks passed. Verify character isolation and save reload in the combined pack.

**2027-01-02 · #3878 · [Biotic Gear](docs/genomics.md#biotic-weapons-and-armor).** Greenhouse spear and coat growth and repair. 19 genome tests and cached compilation passed.

**2027-01-02 · [#267](https://github.com/cybersicilian/exilecraft/issues/267) · [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) · Quantum Illuminator.** The pack now stages the private Oritech 1.2.15 fork in shared overrides. The verified upstream pin is retired. Both builds and 19 staging tests passed. Two stock beams crossed the Overworld, Nether and End. Each receiver stored 96 FE. Readdressing, breakage and obstruction passed.

**2027-01-02 · [#3875](https://github.com/cybersicilian/exilecraft/issues/3875) · Fixed Multiblock Transport.** Direct Create belt input and output use fixed item faces. Source checks passed. Run three GameTests in the next combined build.

**2027-01-02 · [#3872](https://github.com/cybersicilian/exilecraft/issues/3872) · [The Recurrence](docs/progression/families/endgame.md#the-recurrence).** A woken empty Cannon charger accepts one Starseed by hand or item transfer. A machine starts the same fights without a party. Collect Infinite Potential at the last arena, melt it into 90 mB of Molten Infinity and cast an ingot. The source and recipe checks cover the chain. The combined pack still needs the live fight and casting check.

**2027-01-02 · [#3870](https://github.com/cybersicilian/exilecraft/issues/3870) · Emplacements, Piloting and the Asphalt Paver.** Hammer six frames into Superb Warfare entities. The drivable paver lays three tiles across a pass and stores 256 blocks. Pilot seats train Piloting and reduce engine draw. Source checks passed for 31 vehicles, six frames, 11 aircraft, 24 ammunition IDs and 35 road surfaces. See [Warfare](docs/warfare.md).

**2027-01-02 · [#3871](https://github.com/cybersicilian/exilecraft/issues/3871) · Factory Survey and Power.** Engineering 22 opens the Act 4 scanner. Mining 45 shows the selected ore’s base yield underfoot. Engineering 38 opens the Act 6 Grid Interface and Deep Prospectus teaches it. Scoped recipe, Ledger and research checks passed. Java and play checks await the integrated build.

**2027-01-01 · [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) · [Shared Variant Data](docs/variant-data.md).** Public IDs and recipes are unchanged. Both profiles retained about 5.6 MiB less heap in the 266,869-file model index replay. All 32 mixed blockstate samples shrank per profile. All 74,903 recipe rule lookups matched. The 59 selected Java unit tests and offline compatibility checks passed. The full build and live save, crafting, reload and memory checks are pending with [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).

**2027-01-01 · [#3866](https://github.com/cybersicilian/exilecraft/issues/3866) · Starfall Wiki.** Pages run 53241500292 deployed 87807b8e6. Checked 450 public heat routes against first-tick station behavior, 321 grid links across 237 pages, and 22,127 registered IDs. Another 180 bills come from station and kitchen data. The public snapshot uses previously published items only. Keep the private server capture outside the repository. Refresh the public projection on the next pack change.

**2027-01-01 · [#3864](https://github.com/cybersicilian/exilecraft/issues/3864) · Thermal Recipes.** Pages run 53233500137 published the furnace fix. The full server audit used N10-3838-F01-04 with all 363 manifest server jars, current datapacks and the updated Core classes. At first tick all 62,238 unique recipes passed 244 rule files and exact ledger cuts. Seven late bulb recipes were removed. Both fossil ID cuts held, the four iron inputs and glass passed, and the server shut down cleanly. Keep [#3866](https://github.com/cybersicilian/exilecraft/issues/3866) for 50 unmatched wiki heat recipe IDs.

**2027-01-01 · [Starfall Wiki](tools/wiki/wiki.json).** The eleven acts use distinct pack sprites across their infoboxes, index, progression table and home page. The offline player test checks rendered PNG uniqueness and image links. Local main.

**2027-01-01 · [Starfall Wiki](tools/wiki/article_reference.py) · [#3863](https://github.com/cybersicilian/exilecraft/issues/3863).** Recipe grids, article tables, room effects and disambiguation landed locally. The local preview passed links on 34,757 pages. Verify the managed pack replay before publication.

**2027-01-01 · [Joinery](docs/progression/manufacturing.md) · [#3819](https://github.com/cybersicilian/exilecraft/issues/3819).** Check paired metal fittings and the powered routes on the next authorized combined build.

**2027-01-01 · [Multiblock Operator Goals](docs/progression/advancements.md#operator-goals)** · [#3793](https://github.com/cybersicilian/exilecraft/issues/3793). The Ledger has 345 First Run entries for 70 plan families, 90 installations and the Act 2 Machine Core. All 161 have a success goal. Of the 140 new optional goals, 56 use a direct result, 19 accept a result or a delivered production route, and 65 require a delivered route. Keep shared use independent of building. The 77 advancement tests and 10 wiki tests passed. Java syntax checked only. Run the new operator and broken-route GameTests with the next authorised [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) pass.

**2027-01-01 · [Live Wiki Plans](https://cybersicilian.github.io/exilecraft/multiblocks.html).** [Pages 53213979515](https://github.com/cybersicilian/exilecraft/actions/runs/53213979515) deployed `d364aa677` on `user/Ian`. All 32,659 pages passed. Verified 1,356 links on 528 live pages, 99 filtered links and search for 70 plans and 205 goals.

**2027-01-01 · Act 0 Soft Mallet** · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838). Two whittled sticks supply the Hammer Head and Tool Handle. The Ledger points to the Crafting Stump. The Sledge Hammer retains Act 1 and Smithing 5. Run `python3 -B -m unittest discover -s tools/progression -p test_soft_mallet.py`. The Java carving and joint rules passed offline. Run `WhittleGameTest.softMalletFromTwoSticks` and cycle to the mallet on a fresh stump in the authorized combined check. The full stock audit separately hits a removed lead recipe ([#3861](https://github.com/cybersicilian/exilecraft/issues/3861)).

**2027-01-01 · [Field Guide Advancements](tools/wiki/multiblock_links.py).** Current plan IDs link 183 walkthroughs and 77 advancement pages; 13 fortifications match their controllers. Sifter round trip passed at 390 and 1366 px. Tests: `cd tools/wiki && python3 -B -m unittest test_multiblock_links test_construction_pages test_fieldguide test_map_roles`.

**2027-01-01 · Ore Processing · [#3861](https://github.com/cybersicilian/exilecraft/issues/3861).** The Arrastra and Rocker Box form on an empty Spalling Stone or box and run one ore per stroke through the shared stock and fitting system. Unformed hand batches still take up to four. The Sifter’s recoverable fibre, copper and iron controllers set 40/30/20 ticks and pan 6/7/8 of nine. Mining lists 24 main bands, regional Lead and three Moon bands. Recheck with `python3 -B tools/multiblocks/check_build_book.py` and `python3 -B -m unittest discover -s tools/wiki -p test_construction_pages.py`. Source checks cover 94 plans, 57 frame schematics and the five ore lessons. Unrelated Ponder text and progression outputs still drift. Compile and play through the private [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) queue.

**2027-01-01 · [Multiblock Plans](docs/progression/advancements.md#multiblock-plans) · [#3793](https://github.com/cybersicilian/exilecraft/issues/3793).** Landfall teaches the Sifter in three steps. All 11 acts suggest a build. The Ledger links 85 entries to 57 families, with separate builder and operator credit. All 71 advancement tests passed. Java syntax checked only. Check the linked plans and return path in the next combined build.

**2027-01-01 · Inventory Recipes · [#3862](https://github.com/cybersicilian/exilecraft/issues/3862).** Recipes and Nearby open independently and remember choices until disconnect. Java 21 and 64 offline checks passed. Live checks await #3838.

**2027-01-01 · Tinkers [#3860](https://github.com/cybersicilian/exilecraft/issues/3860).** `1368ece9e` and `e15b0e32eb` bring the anvil to 86 outlines. [Hand Filing](tools/wiki/guides/06-forging.md#hand-filing) covers GTNH stock and fittings. Eight offline tests passed. No pack build or gameplay check. #3838 hold.

**2027-01-01 · [Single Panel Controls](docs/multiblock-look-and-panels.md#using-a-cabinet-in-the-world) · [#3821](https://github.com/cybersicilian/exilecraft/issues/3821).** Full-height fitted panels keep the active product, quantity, progress and timed countdown below Work, Resources, Automation and Diagnostics. Aim at the operating end of a joined wall for the same details. Public faces keep state and progress. Verified 80 focused JUnit cases and 18 private .10 M02 captures including two batches on the same furnace, service tabs and one operator across one, two and three panels. Capture record in 2027-01-01/thes/work/batch/session/verified-frames.json. Paired acceptance and release remain with #3821 and #3838.

**2027-01-01 · [Terramity Assets #3855](https://github.com/cybersicilian/exilecraft/issues/3855).** Restored 40 private textures and two sidecars. Offline checks passed. Verify blocks, lamps, key, fluid and bucket on the next authorized client.

**2027-01-01 · [Wiki Actions #3853](https://github.com/cybersicilian/exilecraft/issues/3853).** Direct Pages workflow actions target Node 24. `upload-pages-artifact@v4` still pins `upload-artifact@v4.6.2` (Node 20); monitor upstream and update when fixed. An authorized deployed run must verify both job annotations, search and recipe indexes, and a tagged recipe before closing #3853.

**2027-01-01 · [Chemistry #3852](https://github.com/cybersicilian/exilecraft/issues/3852).** The animal tether has an ID-specific C H O N S makeup; lead metal rows retain Pb. Solver and 69 wiki tests passed. Full table regeneration and rendered wiki verification remain open: the worktree lacks fetched pack jars and the generator reported missing chart elements. Regenerate with the verified pack inputs, compare all rows, and check the tether and metal pages before closing #3852.

**2027-01-01 · [.11 Lab Bench](docs/materials/lab-bench.md) · [#3859][3859].** Machines, Veil Series and private observations. Off on .10.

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

- [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) — [Variant checks](docs/variant-data.md#live-checks-and-rollback) on the [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) pair. Compare furniture, saved grids, exact and tagged crafting, XP, drops, rejoin, heap and reload time.

- [#3864](https://github.com/cybersicilian/exilecraft/issues/3864) — Run SmeltingGameTest.retiredFurnacesHaveNoRecipes and verify the managed wiki build and published recipe index for iron, glass and cut items.

- [#3863](https://github.com/cybersicilian/exilecraft/issues/3863) — Verify the managed wiki build and sparse item uses.
- [#3861](https://github.com/cybersicilian/exilecraft/issues/3861) — Run Dressing, Bloomery, Lab, Gas Wash and Dissolving Plant GameTests in the private #3838 queue. Confirm old stock recovery and physical handoffs using the issue checklist.

- [#3862](https://github.com/cybersicilian/exilecraft/issues/3862) — Check nameplate tabs on both inventories at different GUI scales, long names, narrow overlays, transfers, highlights, keyboard focus and filter persistence. Verify fresh-character methods, late JEI, hand autofill, station overflow and first-open performance.

- [#3860](https://github.com/cybersicilian/exilecraft/issues/3860) — Run `gearPoursUseOneRecipeAndNeedFinishing` and check live Create transfers. Compare vise and shop yields, reject soft steel, check iron Plate Shield assembly and bore a steel barrel.

- [#3859][3859] — [Coverage](docs/materials/README.md), gameplay, privacy, live Jev cost and rollback.

- [#3858](https://github.com/cybersicilian/exilecraft/issues/3858) — Run both worker GameTests and [program examples](docs/programmable-units.md). Check real launches, cargo, permissions, recovery and optional mod loading.

- [#3852](https://github.com/cybersicilian/exilecraft/issues/3852) · Verify Pb on the animal lead.
- [#3853](https://github.com/cybersicilian/exilecraft/issues/3853) · Update Pages actions for Node.js 24.

- [#3851](https://github.com/cybersicilian/exilecraft/issues/3851) — Run filterTiers, portableRules, mixedPartitions and depotsAreTheRobotsEnds.
- [#3845](https://github.com/cybersicilian/exilecraft/issues/3845) · [#3846–49](docs/multiblocks/machine-interfaces.md#remaining-work)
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

- [#267](https://github.com/cybersicilian/exilecraft/issues/267) — The fork is bundled. Confirm foundry crafting and the converter tooltips in the private client.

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

- #3880. Hunter and Portable Laser shots enter registered optics on a paid hit. A relay takes the pulse in place of direct damage, mining or an explosion. Check both handheld modes, hunter targeting and ordinary hits in the next fork candidate.

- #3879. Silver foil and crystal glass supply the optical base. A marked combiner input selects one spell. Sample arrival on the following tick for ticker-order independence.

- #3880. Snapshot a selected spell at engraving, reserve a forged flight's maximum cost for its own delayed effects and restore sentry mana after each prepaid resolution.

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
