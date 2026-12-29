# Handoff

**Last updated:** 2026-12-29 01:37 MST, by codex-mcp-client: #3798 Local trade and gesture cues 76798cafe5. Earlier hand-offs are under Deltas and in `ej handoff log`.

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

**2026-12-29 · [Worldgen](docs/worldgen.md#bridges) #3798 #3497** · Intact spans, protected frames and living trees. Verify new banks, cave growth and redwoods in .9.

**2026-12-29 · [Party #3801](https://github.com/cybersicilian/exilecraft/issues/3801)** · Company Ledger invites, party trade and nearby charted places. Targeted Java 21 and offline checks passed. Exo h-4c808a retains the source checkout pending reconciliation and paired play.

**2026-12-29 · Trade #3798** · Local counters, gestures and shop fixes. Java 21 and 57 tests passed. .9 play pending.

**2026-12-29 · [Nightly .9 review fixes](https://github.com/cybersicilian/exilecraft/issues/3798)** · Inventory, picker, hints, guide focus, cellar, apothecary and station cues. Targeted javac and five tests passed. Check paired play and latest owner revisions before release.

**2026-12-28 · Towns #3800** · .9 Ledger → World → Towns, desk and law links. Java 21 and offline checks passed. Paired play pending.

**2026-12-29 · [Player changelog](https://mc.iancaltabiano.com/changelog) · [#3706](https://github.com/cybersicilian/exilecraft/issues/3706)** · Live Worker cf17406d-a8a2-426a-8c6a-a9835aa2e481. Production matched 16 releases, 70 bullets and 21 headings on both routes. Filters passed at 320/390/1280 px. Site-only patch from 7800e3f37 on the live baseline (7f38b7c66 plus existing RAM copy). Previous Worker 2e99cb0d-4c70-4806-91fa-4affea4e223f. Offline copy awaits next signed launcher.

**2026-12-28 · [#3797](https://github.com/cybersicilian/exilecraft/issues/3797)** · Court letters and active destinations on M. Waymark earns one bearing. Core, Commons, Legends and Wilderness passed targeted javac and three selection tests.

**2026-12-28 · Bladder [#3803](https://github.com/cybersicilian/exilecraft/issues/3803)** · At 25% the pot appears and open ground works. Sneak and use the top of dirt, grass or sand with an empty main hand. First-use hint and guide updated. Unbuilt.

**2026-12-28 · [Meadow art](tools/textures/meadow.py) · [#1781](https://github.com/cybersicilian/exilecraft/issues/1781)** · 0677e1b198 replaces 24 flower stages and ten goldenrod and sungrass textures. Offline models and seams checked. Nightly .9 verification under [#3798](https://github.com/cybersicilian/exilecraft/issues/3798).

**2026-12-28 · [Household progression #3794](https://github.com/cybersicilian/exilecraft/issues/3794)** · Shelter parts now serve 15 household recipes. Twelve lanterns take panes. Saw, crafter and loom handle batches. Data checks pass. Survival pending.

**2026-12-28 · [Veil first load](docs/veil-buffers.md#first-load) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Both profiles defer bundled light and post targets until requested. Check world entry, first effect and frame times.

**2026-12-29 · [Atlas #3799](https://github.com/cybersicilian/exilecraft/issues/3799)** · F frames the party. P pings for 15s. Waymark shares pins. Targeted javac and 20 tests passed. Paired .9 play pending.

**2026-12-28 · [Ponder scenes](docs/state-memory.md#deferred-ponder-scenes) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · sceneSuppliers off. The .8 replay deferred 117 of 129 scene classes and preserved 395 callback destinations. Check first guide, reload, frame times and process memory in both profiles.

**2026-12-28 · Disguises [#3796](https://github.com/cybersicilian/exilecraft/issues/3796)** · Simple Hats use head vanity. The Wicked Mask uses the actual helmet slot. Targeted Java 21 compilation passed. Survival check pending.

**2026-12-28 · [Feats](docs/creation-playtests.md#boons) · [#3461](https://github.com/cybersicilian/exilecraft/issues/3461)** · All 356 feats are selectable. The last 284 have 152 Alt + Use actions and passive hooks. Standalone Java, creation and picker codecs, trait combinations and 3,257 sprites passed. No Gradle build or play pass.

**2026-12-28 · [#3802](https://github.com/cybersicilian/exilecraft/issues/3802) · Ledger crafting** · Hand previews match autofill. Rack slips and the world Ledger use the targeted stump’s active cells, including offsets and mirrors. Java 21, 14 tests and an offline Ledger fixture passed. Combined client pending.

**2026-12-28 · Nightly .9 [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Include all active chat contributions. Run `python3 ~/Documents/Codex/2026-12-27/so/work/night9/check.py` in main. Inspect since-8.json, receipts and passes.json before cutoff. Reconcile local dials, machine costs and routes, late roads and food UI, branch fixes and both #3755 checks. Ported Starheath codec from .8, no .9 build or deployment.

**2026-12-28 · [First shelter #3790](https://github.com/cybersicilian/exilecraft/issues/3790)** · The 2×2 Wattle Door and Meadow Straw Bed lead to A Home. Independent 3×3 recipes add rawhide fittings to simple doors, beds and sleeping bags. Rustic and Wake Lodge palettes use primitive furniture. Targeted Java and offline recipe checks passed. Combined build and Survival pending.

**2026-12-28 · [Inventory crafting](https://github.com/cybersicilian/exilecraft/issues/388)** · Both inventories show Joinery and Construction level 5 without hovering. Taking Joinery opens 2×2. Fine Work opens 3×3. Ledger and starter guides agree. Source, layout and copy checked. Unbuilt.

**2026-12-28 · [Ledger chart](https://github.com/cybersicilian/exilecraft/issues/3793)** · Scrollable notes, map overview and compass. Targeted javac, 41 tests and simulated layout passed. In-game check pending.

**2026-12-28 · Starfall lens [#3771](https://github.com/cybersicilian/exilecraft/issues/3771)** · Lens reads the crater’s daily remainder separately from the pump’s tick allowance. Extracted Java tally regression passed; GameTest and in-play pump-on/off particles and registration remain unverified because game-slot cannot inspect processes in the sandbox.

**2026-12-28 · [Veil textures](docs/veil-buffers.md) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Both clients release manager-owned buffers at reload and defer five images. Check Iris, End Sea and RAM.

**2026-12-28 · [Healing dial](https://github.com/cybersicilian/exilecraft/issues/3792)** · Timed treatments and healing drinks show a heart above the sight. Targeted javac, five dial positions and 30 simulations passed. Paired play pending.

**2026-12-28 · [Property maps and model names](docs/state-memory.md#model-names-without-opening-property-maps) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · stateViews off. In a mixed replay, 32,640 model names opened zero maps vs 32,640 in .8. Check real overrides, saves, first draws, heap and FPS. [Previous state results](docs/handoff/earlier-checks-2026-12-28-night.md).

**2026-12-28 · [Field medicine](docs/systems/body.md#field-medicine)** · #3791 Landfall teaches dressings. #3795 Three flower drops ease illness. Fever tonic cures infection and delays buildup. Targeted javac and cauldron checks passed.

**2026-12-28 · [Stockpile crates](https://github.com/cybersicilian/exilecraft/issues/3788)** · One quarter stack per square, minimum one. Both ends need take v2. Targeted javac and 10 rules tests passed.

[Inventory, structures, perks, crafting, sails, lanterns, effects, web and guide checks](docs/handoff/earlier-checks-2026-12-28-late.md)

[Earlier checks for controls, machines, teaching, .8 art, guides and retention](docs/handoff/earlier-checks-2026-12-28-night.md)

**2026-12-28 · [Nightly .8](https://github.com/cybersicilian/exilecraft/issues/3750)** · Published paired Nightly at c30b8a8f1 per h-d65612 at 21:09 MST (night8/PROGRESS.md). No game validation or Seattle change. Review A–D and server overlays for .9.

**2026-12-28 · [Seattle](server/README.md#private-simulation-on-the-seattle-server)** · Private DB restored. 12 towns and 52 residents verified. Keep storage.py on updates.

[Boss damage, pack hardware, content review, compact architecture, generated content and title memory](docs/handoff/earlier-checks-2026-12-28-afternoon.md).

**2026-12-28 · Nightly .8 [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · [Detailed state and pending checks](docs/handoff/nightly-8-state-2026-12-28.md).

Build [launcher](docs/launcher-optimizations.md), satiscraftory and exile-{earlywindow, compat, core, frontier, legends, tinkers, wilderness} together. Exclude native diagnostics from timings. [Inlay reloads](docs/native-rendering.md#armor-reload-memory) passed offline. Check both clients live. Verify [states and physics](docs/memory-budget.md), [shape sharing](docs/memory-budget.md#block-shape-caches), [shape unions](docs/memory-budget.md#combining-shapes), [property layouts](docs/memory-budget.md#ferritecore-property-layouts), [tag resets](docs/memory-budget.md#registry-tags), [data pack text](docs/world-load-heap.md#data-pack-text) (112,052 entries matched, check loot and advancements live), [template records](docs/world-load-heap.md#shared-template-blocks) (8.08–9.33 MiB less retained offline, verify placement and eviction), [text](docs/shared-text.md), [model and blockstate files, Punchy IDs](docs/model-files.md) (28 Dec · 4.06 MiB heap in replay, live results pending), [archives](docs/compact-archives.md#one-archive-channel-per-copy) (128 staged in both profiles, 6.57–6.58 MiB less retained, 70 more descriptors, check Windows handles), [tints](docs/compact-memory.md), [Punchy and meshes](docs/mesh-memory.md), HUD, frames, uploads, scanner logout, overrides, F3+T, shaders, [ship smoke](docs/performance.md#sable-particle-contacts), Ichor and NeoVitae.

[Earlier checks, Landfall, Fathom pressure and December 20–27 archives](docs/handoff/earlier-checks-and-decisions-2026-12-28.md#earlier-checks).

## Triage

- Human, S, #3800 — Check the Towns spread and both shortcuts in .9.

- Human, S, #3797 — Check a summons before and after replying, then decline or finish.

- Agents, S, #3801 — Reconcile Exo party follow-up with main, check requests during other screens and verify paired .9 play.

- Human, S, #3794 — Try the free stump traps, kitchen, pouch and bulk production with #3790 on .9.

- Human, S, #3799 — Verify bearings, party privacy, ping expiry and pin accuracy in .9.

- Human, S, #3796 — Try Grandma, Gnome and plain Disguise over a helmet, then an imprinted Wicked Mask in the helmet slot.

- Human, S, #3802 — Check cordage and partial stump inlays.

- Agents, L, #3798 — Verify each .9 owner receipt, reconcile reviewed fixes and .8 overlays, then check both packaged sides when authorized.

- Human, S, #3790 — Check primitive furniture in rustic sites, craft and place both pieces, sleep, claim and make fitted versions independently.

- Human, S, #3793 — Check Landfall chart, drag, compass and long notes at minimum scale.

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
- Blocked, S, #3737 — Verify .8 event jumps live.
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

- Human, S, #3715 — On Nightly .6 verify owner, OP, denied guest and live key changes.

- Human, M, #3712 — Verify paired v7, horn effects, allied aid, pipes and FE. Check Battle and Peace at each stack, timed → star, restart, neutral, damage and repair.

- Human, S, #3713 — On Nightly .6 follow Lead, Silver and Dissonance with two players and verify private arrows and one gift per player.

- Human, M, #3711 — On Nightly .6 lift a partial melt, pour and forge a blank unaided. Check aim and heat on two clients.

- Agents, M, #3710 — Validate container hover and rejoin on .5 through Exilecraft.

- Agents, M, #3708 — Verify entry and rejoin on the paired release, then check the running SHA and split packet ID.

- Human, M, #3705 — On .6 check cold and rotated landings, wrong-slot gear, 11/12-car splits, two last sellers, a stale character prompt and the .5 board, tracks, freight and fork cases.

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

- [#3800](https://github.com/cybersicilian/exilecraft/issues/3800) · Two readers, court heat, desk and law in paired .9 play.

- [#3797](https://github.com/cybersicilian/exilecraft/issues/3797) · Check private quest marks and Waymark on paired .9 clients.

- [#3801](https://github.com/cybersicilian/exilecraft/issues/3801) · Check trade cancellation, consent and full packs on two clients, then discovery credit and private marks. Retain .claude/worktrees/ej-20261228-230023-f8391a on ej/20261228-230023-f8391a at 24658efe8 with owner h-4c808a until Exo reconciles its party sources, test files and unfinished TradeConsent helper.

- [#3803](https://github.com/cybersicilian/exilecraft/issues/3803) — Run ContinenceGameTest.openGroundWorksAsSoonAsThePotAppears and check the gesture and Diary on the next combined build.

- [#3794](https://github.com/cybersicilian/exilecraft/issues/3794) — Run `python3 -I tools/progression/check_household.py` and play the household routes on the next combined build. Check nearby pouch draws, crude glass and powered batches.

- [#3799](https://github.com/cybersicilian/exilecraft/issues/3799) — [Atlas](docs/worldgen.md#maps-and-the-atlas) sharing and ping playtest.

- [#3796](https://github.com/cybersicilian/exilecraft/issues/3796) — Run the two disguise tests in VanityGameTest with Simple Hats and Species loaded. Verify the model, eye toggle, retrieval and imprint in survival.

- [#3802](https://github.com/cybersicilian/exilecraft/issues/3802) · Compare the rack slip, ghost, placement and world Ledger on partly inlaid stumps. Verify hand autofill on 2×2 and 3×3.

- [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) — Combined Nightly .9 scope, optimization, visuals and paired acceptance.

- [#3790](https://github.com/cybersicilian/exilecraft/issues/3790) — Next combined build: run ShelterGameTest and WhittleGameTest, then check placement, sleep and recovery in Survival. See [first shelter](docs/act0-first-hour.md#first-shelter).

- [#3793](https://github.com/cybersicilian/exilecraft/issues/3793) · Playtest the [Ledger chart](docs/progression/advancements.md#what-the-player-sees) in the next combined build.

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

- [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) — Verify Worker and exilecraft-world rollout, saved layer visits and fog. Check event jumps, playback and Live after succession, land transfers and peace. Verify invasion alerts and private marks.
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

- [#3716](https://github.com/cybersicilian/exilecraft/issues/3716) · Run HandProcessGameTest, GreenhouseLadderGameTest and CloningVatGameTest with Frontier. Verify all acts in Survival, including remote client and rejoin.

- [#3715](https://github.com/cybersicilian/exilecraft/issues/3715) · Run ApiKeysTest and OpenAiWriterTest, then verify model probes, isolation, rotation and writing on integrated and dedicated hosts. See [host settings](docs/exile-ai.md#server-api-keys).

- [#3712](https://github.com/cybersicilian/exilecraft/issues/3712) · Run HeartbloodAltarGameTest with Frontier and Iron’s. Check old Beacon → Cairn, one refund, saved stars, Gaia and route credit. On paired v7 check six pages, horn and companion beams, course damage, hostile vs townsperson aid, cancellation, amethyst cues, tap, rod hits, soul binding, summons, weather and boss tray. Check real pipe faces, partial saves, glass arms and keyed coil. Verify NaturalSpawner mixin at startup and compare uncapped natural monster attempts inside and outside 48 m for 0–3 stacks, opposition, overlap and expiry. Bind live stacks and check crimson blades or jade lotus after ten minutes, reload, repair, alongside two auras and after teardown. Check spawners and passive mobs stay unchanged.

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

- [#3794](docs/progression/DESIGN-CALLS.md#household-progression-2026-12-28-3794) — Keep first necessities local. Share joinery across trades and mechanize repeat work.

- [#3784](https://github.com/cybersicilian/exilecraft/issues/3784) — Apply the sail default once after config load using the active GL driver. This covers existing and fixed tiers before login and preserves later edits.

- [#3780](https://github.com/cybersicilian/exilecraft/issues/3780) — Reserve J/H even under modifiers to preserve sneak gestures. Share the previous and next defaults between the pack generator and the client. Keep forward double-tap and the existing stamina and injury checks.

- 2026-12-28 · Use explicit physical fittings for specialist feeds. The general grade search cannot reach those jobs. Keep Oritech in charge of its own assembly, socket positions and yield.

- [December 27 and earlier decisions](docs/handoff/earlier-checks-and-decisions-2026-12-28.md#earlier-decisions).

## Deltas

- **2026-12-29 01:22 MST** · codex-mcp-client · `h-bd9288` — #3706 Deployed and verified the 16-release changelog on both production routes. **Next:** Next signed launcher picks up offline notes.
- **2026-12-29 01:06 MST** · codex-mcp-client · `h-1b0539` — #3798 Intact crossings, protected timber and dimension-scoped DT growth. **Next:** Fresh terrain and paired tree checks in .9 (#3798, #3497).

- **2026-12-28 23:47 MST** · codex-mcp-client · `h-9a33a2` — #3790 Fitted door, bed and sleeping bag recipes use parts directly. **Next:** Run ShelterGameTest, WhittleGameTest and Survival checks in the combined .9 build.
- **2026-12-28 23:31 MST** · codex-mcp-client · `h-a82977` — #3798 Added since-8.json to the shared .9 check. **Next:** Run night9/check.py in main.
- **2026-12-28 23:18 MST** · codex-mcp-client · `h-1d2994` — #3800 Nightly .9 Towns register, relations and crime in the Ledger. **Next:** Run town_ledger and check paired .9. **Issues:** opened #3800.
- **2026-12-28 23:17 MST** · codex-mcp-client · `h-68809c` — #3802 Stump slips and world Ledger diagrams use the same active cells as ghosts and placement. **Next:** Test the partially inlaid stump and hand grids in the combined client under #3802.
- **2026-12-28 23:17 MST** · codex-mcp-client · `h-3723e5` — #3706 Revised 16 player releases through Nightly .8 and launcher 1.1.5. **Next:** Deploy the Worker and verify /changelog with the next authorized release.
- **2026-12-28 23:15 MST** · codex-mcp-client · `h-a7c4e4` — #3795 Herbal medicine and Fever tonic. **Next:** Paired play #3795. **Issues:** opened #3795.

- **2026-12-28 23:15 MST** · codex-mcp-client · `h-eed7a6` — #3794 Shared household parts, glazed lighting and bulk production. **Next:** Survival on .9 with #3790. **Issues:** opened #3794.

[28 December through 10:29 MST](docs/handoff/deltas-2026-12-28-am.md)

[10:44–11:36 MST](docs/handoff/deltas-2026-12-28-1136.md) · [17:06–18:01 MST](docs/handoff/deltas-2026-12-28-evening.md)

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-12-29 01:37 MST** · codex-mcp-client · `h-d7b080` — #3798 Local trade and gesture cues 76798cafe5. **Next:** Check bare counter, signals and haggle tiles on .9.
- **2026-12-29 00:49 MST** · codex-mcp-client · `h-8b1741` — #3799 Party flags, 15s pings, Navigation accuracy. **Next:** Check privacy, expiry and accuracy on paired .9 under #3799.
- **2026-12-28 23:12 MST** · codex-mcp-client · `main` `2a08c16`→`976cd63` (13 commits) · `h-e08f06` — #3797 Private quest marks on M, Waymark bearing. Java 21, 3 tests and 18,144 projections passed. **Next:** Check populated payloads and play in .9 with #3799. Standalone codec needs game registries. **Decided:** Three destinations, one edge arrow, one earned compass bearing. Keep invitations off the compass. **Issues:** opened #3797.
- **2026-12-28 23:15 MST** · codex-mcp-client · `h-67b818` — #3803 Day-one bladder relief. **Next:** Check the new GameTest and Survival controls on the next combined build (#3803). **Issues:** opened #3803.
- **2026-12-28 23:16 MST** · codex-mcp-client · `main` `eb13962`→`ff75e88` (20 commits) · `h-9a8bce` — #1781 Meadow art 0677e1b198. Verified 34 cutouts and crossed previews offline. Coverage #297 reports 661 unrelated unowned textures. **Next:** Check the clearing in the combined .9 client (#3798). **Decided:** Use native stamps sized to the open blooms and mod_look for tinted grass and goldenrod.
- **2026-12-28 23:15 MST** · codex-mcp-client · `h-2337f4` — #3709 Veil first load on both profiles. **Next:** Coordinate combined Nightly via memory receipt.
<!-- /composite:deltas -->

Earlier 27 December entries are in [the dated archive](docs/handoff/deltas-2026-12-27.md). Detailed recent deltas are preserved in [the 2 December archive](docs/handoff/pack-state/94-handoff-deltas-2026-12-02.md) and `ej handoff log`.

## Updating this document
