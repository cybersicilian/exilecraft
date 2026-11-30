# Handoff

**Last updated:** 2026-11-29 06:50 MST, by local-agent-mode-eng-journal: Head mugs in Exile Core (branch claude/head-mugs, uncommitted in worktree .claude/worktrees/head-mugs): head + clay ball on a crafting stump makes a cosmetic coffee mug that renders that head (vanilla skull models, play… Earlier hand-offs are under Deltas and in `ej handoff log`.

## Handoff policy

Any repository you work in must stay in a state where another agent (Claude, Codex, Gemini, Antigravity, or a human) can pick up the work cold, with no access to this conversation. Two things make that true, and you maintain both:

1. **`HANDOFF.md` at the repository root.** The single entry point for whoever comes next. It holds: what the project is and where its pieces live (code, data, services, deploy targets); the current state, under a dated stamp; how to set up, run, test and deploy; the open work, each item linked to its GitHub issue; a **triage** list ranking what to pick up next (lanes for agents, a human, and blocked; one issue per line with its size and what done looks like); known issues and gotchas; recent decisions and why; and this handoff policy itself, in full, so the instruction survives the handoff.
2. **GitHub issues for every open piece of work.** Anything unfinished, deferred, newly discovered, or decided against for now gets an issue with enough context to act on without this conversation: what, why, where in the code, and what done looks like. Close issues when the work lands and reference them from the commit or PR. The open-work list in `HANDOFF.md` points at issues; it never carries work that has no issue.

**When to update:** at the end of any session or turn that changed code, state, configuration, or plans, before the final commit or push. Refresh the current-state stamp, add or close issues, and record decisions made. If a repository has no `HANDOFF.md`, create it and the issues as your first act there. If it has no GitHub remote, say so in `HANDOFF.md` and keep an `## Open work` list there until one exists.

**Fork and merge (the standard form, with Zed Delta's workflow):** Composite keeps hand-offs in one standard form (sections: Handoff policy, What this is, Where things live, Current state, Triage, Set up/run/test/deploy, Open work, Known issues and gotchas, Decisions, Deltas, Updating this document). When you start work in a repository, after `orient`, call the eng-journal MCP tool `fork_handoff` with the working directory, what you set out to do and, when you take a triage item, `claim=#N`: it records your base commit and shows what was merged lately and who else is working there. When you finish, rewrite Current state to what is true now, then call `merge_handoff` with the fork's id, a summary, next steps, decisions and the issues you opened and closed. It writes the `## Deltas` block and a one-line stamp into `HANDOFF.md`, so do not prepend "Previous stamp:" chains or append history to Current state. If the fork left nothing to hand on, call `discard_handoff`. `get_handoff` says what a repository's file lacks against the form. Without those tools, the same commands are `uv run --project ~/Documents/Projects/composite ej handoff check|init|fork|merge|discard` (run from the repository).

**Triage:** when you start, take the top unclaimed item in the agents' lane unless you were given a task, and claim it (`fork_handoff` with `claim=#N`, or `ej handoff fork --claim N`) so no other agent takes it. When you finish, re-rank: drop what you closed, add what you found, move items between lanes when that changed (a human is needed, something blocks it). Keep it short: the next handful, not the whole backlog; the rest stays in Open work.

**Propagation:** every `HANDOFF.md` you create or update contains this policy, so an agent that reads only the repository learns to keep maintaining it. Also mirror it in the repository's `AGENTS.md` (read by Codex, Gemini CLI and others) and have the repository's `CLAUDE.md` import that file with `@AGENTS.md`.

## What this is

Friendsgiving 2027 is a private Minecraft modpack for Ian's friend group, on NeoForge 1.21.1 (NeoForge 21.1.267, Java 21).
The design is one cohesive pack: our own Craft-to-Exile-2-style ARPG core (Exile Core) tied into a physical,
skeuomorphic tech ladder (Create first), all gear from Tinkers plus Apotheosis (no vanilla tools, weapons or armor),
magic rooted in tech, Eco-style meals and homes multiplying RuneScape-style skill XP, and a boss ladder (with the
Warden, Wither and Ender Dragon as rungs, then four pillar dimensions) ending at an original final boss, the Hollow Star.

The design source of truth is one Claude Doc, the design document: https://claude.ai/artifact/Ujt8iJHEGp1DKJyh1uttep. Its Design tab (formerly the design bible) holds order, numbers, rules and style; its What's in the pack tab (formerly the pack plan, https://claude.ai/artifact/7JJigxn1maUtEEhHH4Jtmo, now frozen) holds contents. Concept art: the Art Gallery, https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7.
Prior work and decisions also sit in Ian's Engineering Journal (Composite), journal project `friendsgiving-mc-27`.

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
- `mods/exile-wilderness/`: redwoods (wood set, 1x1 to 7x7 saplings, grove biome via TerraBlender, hollow elders), #71.
- `mods/exile-lens/`: dev-only client mod that makes a world, flies a camera tour and saves screenshots (not in the pack).
- Remote: https://github.com/cybersicilian/friendsgiving-mc-27 (private). Working branch `user/Ian`; from #16's branch on (2026-11-29) `main` also carries the pack, merged from `user/Ian` at 1f6b468.
- `tools/encyclopedia/`: the Artificer's Compendium, the design document bound as a book-style encyclopaedia (published at https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m). `python3 tools/encyclopedia/build.py`; to regenerate, see its README.
- Ian's local checkout: `~/Documents/Projects/friendsgiving-mc-27`. Modlab workspace: `~/Documents/Projects/modlab`.

## Current state

Head mugs (2026-11-29, branch `claude/head-mugs`, #307): any mob or player head plus a clay ball, on a crafting stump, makes a cosmetic coffee mug rendering that head (player skins kept; modded heads work through `AbstractSkullBlock`); the mug alone in your own grid gives the head back; it counts as a trophy (value 3) in the room scanner. Code in `mods/exile-core/.../cosmetics/`. Compiles and `HeadMugGameTest` passes; nothing has been rendered in a client yet (#307).

Oritech fork (#8, 2026-11-29 05:57, claude-code): #8 Oritech fork, first pass (24f62b77, 72244945 on main via this branch; mods/oritech/FORK.md lists the changes).

Exile Core world systems (#16, 2026-11-29): Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Materials (#52, partial, branch `claude/materials-table`): the design metal/ore rows, heat and process descriptions are recorded in `datapacks/exile-progression/data/exile_core/exile/materials/materials.json`. `tools/materials/materials.py` checks design/ore-table coverage and local duplicate mixer outputs and generates the existing brass, bronze and steel mixer recipes. No runtime reader, remaining alloy set, complete material registry audit or machine integration is implemented; #52 and #34 remain open. #35 requires runtime work and remains open. See `tools/materials/README.md`.

Living world (2026-11-29): the design document's Living world tab (13 Dwarf Fortress-inspired ideas) is built in one new mod, Exile Legends (`mods/exile-legends`, #153), all 13 ideas in a first slice. Commons gained small hooks for it (`town/MoodModifiers`, `town/TownEvents`, `Needs.modifier`, GRAVE and TOMB room types). The first slice (Chronicle, memorials, storied items) compiles, passes 20 tests and starts a server on the Mac; the rest is merged and waiting for its Mac compile. Nothing has been played in a client yet. The By hand tab (Vintage Story-style Act 0) is built by the Act 0 thread (#156).

Stockpiles, roped (2026-11-29, branch `claude/stockpile-view`, **uncompiled**, #228). Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Act 0, by hand (2026-11-29, branch `claude/project-thread-en4zi6`, closes #156): Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Act 0 animations (2026-11-29, branch `claude/act0-animations`, #215, uncompiled: Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Campfire burn stages (2026-11-29, branch `claude/campfire-stages`, #229, uncompiled: Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Branch `claude/commons-townsperson` merges `user/Ian` and contains incomplete #11/#25 integration: Frontier resident code is removed and specialist definitions are Commons data. Both mods build and Commons tests pass in a temporary copy. A Commons-only dedicated server booted, but console input did not reach it; #24 player interactions and #11/#25 arrivals, schedules, villager conversion and keeper acceptance remain unverified or unimplemented. Test servers on ports 25671 and 25672 could not be stopped under the sandbox; stop them before resuming. Do not run a Minecraft client.

Progression ledger (PR #113, 2026-11-29): Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

#37 partial on `claude/broken-not-gone`: Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

The Tinkers slice is recorded in the 2026-11-28 delta below.

On `claude/commons-market`, #26/#28 are partial: Charter placement, a town hall fixture, reloadable economy tables and a Trade Post item capability are implemented; Commons builds offline with the copied Gradle cache. Player counter trading and refusal pages remain unimplemented pending integration with the townsperson entity and Core's player Ledger (#51). The Trade Post uses abstract commodity stock, not Core stockpiles, and has not been exercised in a running world. Keep both issues open pending integration and playtest.


The repo was restructured on `user/Ian` from the old Forge 26.3 starter into the layout above. Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

Own textures for the Foundry and redwood (2026-11-29, branch `claude/project-thread-fv1hee`): Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

The Exile pack lives on `origin/user/Ian` (see Known issues). Before you conclude that a system is missing, check that branch, for example with `git ls-tree -r --name-only origin/user/Ian`. On that branch, the bestiary format is `libs/exile-rules/.../bestiary/BestiaryEntry.java` (spec in `docs/bestiary.md`). Pages go in `data/<ns>/exile/bestiary/<entity>.json`, and Frontier's per-mob checklist is `BestiaryCheck.LIVING` in `mods/exile-frontier/.../bestiary/`.

On `main`, a minimal starter was adapted from the Forge MDK for Minecraft 26.3 and Forge 66.1.9. The starter built successfully with a temporary Temurin Java 25 runtime using `./gradlew build`; no tests were present. The development client downloaded assets and identified the Friendsgiving mod, but crashed before opening a window: SDL reported `No available video device`. See `run/crash-reports/crash-2026-11-28_12.42.02-client.txt` locally; retry in an interactive graphical session. Modlab registration and an installed Minecraft launcher were not verified.

The starter on `main` has no gameplay registries, furniture/material/price tables, Ledger objectives, or content-bundle validator yet. The Exile pack code on `user/Ian` has them (see Where things live).

The active NeoForge pack is on `origin/user/Ian` (6155ce89 when checked); `main` remains the separate Forge starter. Issue [#20](https://github.com/cybersicilian/friendsgiving-mc-27/issues/20) must be continued on the pack baseline, not reimplemented here. Its issue comment revises the original no-grid requirement: inventory is 1x1 and station grids expand by purchased cells. Act 0 crafting is already present on that branch; the full overhaul remains open.

Oritech fork (2026-11-29, #8): the fork in `mods/oritech` now has its first pack changes, on `main` (24f62b77, 72244945; list in `mods/oritech/FORK.md`): recipe viewers show counted ingredients and the foundry runs netherite as 4 scrap + 4 gold; all energy text is J/W (`util/EnergyUnits`); cables pull from pure FE sources; clumps and gems are renamed Washed X Grit and X Concentrate. `:neoforge:build` passes, and the dev server reached Done with no errors. Nothing has been checked in a client, and the cable pull has not been run against a Crafts and Additions alternator (#120). `user/Ian` still has the unchanged fork, and its progression pack switches off the foundry netherite (#267).

Exile Frontier (2026-11-29; detail in [docs/handoff/frontier.md](docs/handoff/frontier.md)): Detail: [docs/handoff/pack-state.md](docs/handoff/pack-state.md).

## Triage

- Agents: [#307](https://github.com/cybersicilian/friendsgiving-mc-27/issues/307) small — look at head mugs in a dev client (coffee on every head, handle, item transforms, a player skin); done when screenshots look right or the numbers are tuned.
- Agents: #228 medium — compile and playtest roped stockpiles (posts, rope cost, piles of 8, live height, slate/floor, the view, old stakes converting); done when it passes or each gap has an issue.
- Agents: #226 medium — ghost icons for third-party filtered slots (Tinkers' stations; Oritech after #8) through `GhostIcons.register`.

- Human (Ian): #219 small — play the Ledger (J, or the red ribbon on the inventory), the HUD gain ticker and the nearby-storage sheet once; done when each works or has a fix issue.
- Agents: #217 small — purse and Resonance on the Ledger's Self page, once #206 merges and a Resonance pool exists.
- Agents: #209 small — check the one-handle merge in a dev client (slots, EMI, smeltery); Ian decides whether broad axe, sledge hammer, warhammer and spear take 2 handles.
- Agents: #215 small — compile `claude/act0-animations` on the Mac, confirm the bow drill enum extension loads and tune the Act 0 animations with two clients.
- Agents: #229 small — compile `claude/campfire-stages`, confirm CampfireStageMixin and CampfireSmokeMixin apply, and walk a fire through all seven stages in a client; done when each stage reads at a glance.
- Agents: #221 small — compile `claude/fuel-energy` on the Mac and play the kiln fill, campfire burn-down and hammerstone wear once each; done when its boxes are ticked.
- Agents: #164 medium — playtest Act 0 by hand in a dev world (runtime mixins, the full loose-stone-to-copper-pick path, sounds); done when each check passes or has a fix issue.
- Agents: #165 medium — ledger rows and station data for the ~80 new Act 0 ids, drop part builder references in Core's gear data, the station-coverage test.
- Agents: #168 medium — by-hand follow-ups (obsidian shard, chert, grid binding, charcoal heat, native copper and malachite nuggets in the ore table, roof shingles, hint ids).
- Agents: #167 medium, #169 medium, #166 small, #170 small — Act 0 storage, food, wood completion and stump follow-ups.
- Human (Ian): #170 small — two calls: remove the vanilla crafting table outright or keep it as an ingredient; fire bricks and terracotta in the pit kiln instead of the furnace.
- Agents: [#26](https://github.com/cybersicilian/friendsgiving-mc-27/issues/26) large — integrate the other branch's townsperson with a physical market counter, coin/change, service gates and the single Ledger's refusal objectives; test player trades and factory automation in a world.
- Agents: [#28](https://github.com/cybersicilian/friendsgiving-mc-27/issues/28) medium — playtest Charter, town hall and datapack reload; replace placeholder assets/recipes and verify the item act/input/output requirements.

Agents:
- #77 then #78, #82, #83, #85, #87 (review and merge, Ian): the Exile Core slices; done when merged and a dev client plays each system once.
- #57 medium: compile the third-draft skills rework (branch claude/project-thread-t54dpi) on the Mac, then write the hooks it leaves open: table-effect gameplay (steady_hands, green_thumb, taut_line, warm_belly, sure_foot, keen_nose), flask combat verbs (fury, steadfast, fletch, heft), perk verbs, feat verbs, and XP sources for Channeling, Summoning and Tailoring; done when it compiles and each hook has an issue or lands.
- #16 large: Exile Core world systems. Done: XP HUD hidden, carried inventory on the backpack, mob-loot and breeding limits (GameTests pass). Left: the multiblock framework plus storehouse, and pollution plus garbage (API for Commons); done when each has a passing GameTest and its numbers in data.
- The rest of the agents' backlog: [docs/handoff/triage-backlog.md](docs/handoff/triage-backlog.md).

Human (Ian):
- #3 small: make the Prism instance and register it in Modlab.
- #9 medium: Frontier's client playtest (seven checks listed on the issue; needs the Mac's client).
- #179 small (needs the client slot free): boot a separate client test instance to a singleplayer world with every mod and exile_compat; add BOOT_CLIENT=1 to boot-test.sh; done when BOOT-TEST.md records it.
- #178 medium: restore the Immersive Portals and Sable hooks a later overwrite discards (ChunkMap.getPlayers first); done when each is patched or recorded harmless.
- #150 small: play-test Immersive Portals with Sable ships and Create contraptions in the first-look client (exile_compat, Immersive Portals and the spark config in the instance); done when each check in the issue is noted in BOOT-TEST.md.
- #89 small: review the Magic tab (one magic system on Iron's Spells, foci, constructs, accessories).
- #58 small: review the flora, fauna and food draft.
- #63 small: review the Alchemy tab (roster, cauldron map, Alchemy as its own skill; flask and draught properties now verbs).

Blocked: none.

**Agents can pick up:**
1. [#243](https://github.com/cybersicilian/friendsgiving-mc-27/issues/243) — small — land the arrival GameTest from its patch on `user/Ian`, guard Core's `ledger_hud` login payload for mock players, and fix the stale resident docs. Done when `:exile-frontier:runGameTestServer` passes with the mock player.
2. [#1](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1) — medium — establish Java 25, locate or install Minecraft, register Modlab, build and run the client.

**Needs a human:**

## Set up/run/test/deploy

Java 21. `./gradlew buildMods` from the root, or `./gradlew :exile_core:build`. A dev client: `cd mods/exile-core && ../../gradlew runClient`.
Rules tests: `cd libs/exile-rules && ../../gradlew test` (plain Java, runs anywhere). Data packs: `python3 datapacks/tools/check_datapacks.py`. World look: `(cd mods/exile-wilderness && ../../gradlew build)`, then `cd mods/exile-lens && ../../gradlew runClient -PlensTour=survey` (or `redwoods`) (graphical session; shots in `run/screenshots/`). In game: `/exile stats`, `/exile scanroom`. Deploy: install jars into a launcher instance with Modlab (Install links `dist/<modid>.jar` into `mods/`);
the pack ships as a packwiz export (`cd pack && packwiz modrinth export`). Server boot test: `pack/tools/boot-test.sh` (Mac; needs packwiz and network). Client: import the `.mrpack` from `packwiz modrinth export` into Prism Launcher, or point a Prism instance's pre-launch command at packwiz-installer-bootstrap with `pack/pack.toml`. Server hosting is not chosen.

## Open work

- [#228](https://github.com/cybersicilian/friendsgiving-mc-27/issues/228): roped stockpiles. Compile, playtest, the listed gaps and the art requests.
- [#226](https://github.com/cybersicilian/friendsgiving-mc-27/issues/226): ghost icons for third-party slots.

- #51: the Ledger. First slice landed (Self, Feats, Settle/Make/Fight with perk constellations, Meals and home, Body); Housing, Library, Bestiary and the in-hand first-person form remain.
- #217: purse and Resonance on the Ledger. #218: Ledger and nearby-storage sprites (art). #219: nearby storage playtest and reach growth.
- [#216](https://github.com/cybersicilian/friendsgiving-mc-27/issues/216): scroll recycling has no home since Iron's alchemist cauldron is hidden.
- [#26](https://github.com/cybersicilian/friendsgiving-mc-27/issues/26): counter and Ledger integration, physical stockpile/automation and live verification remain.
- [#28](https://github.com/cybersicilian/friendsgiving-mc-27/issues/28): native verification and final assets/recipes remain.

- #3 Create the dev instance and register it in Modlab
- #4 Pack manifest: first wave of third-party mods (roster pinned in PR #64; done when the exported .mrpack launches)
- #72 Create: Power Loader: gate or limit its chunk loading
- #73 Contraption Terminals: retool off Tom's Simple Storage
- #76 Storage Drawers: Resonium-gated, drawers count as stockpiles
- #91 Chipped: variants for our woods and stones
- #95 Sophisticated Backpacks: accessory slot, act-gated tiers, upgrade rulings
- #101 RightClickHarvest: works with every crop, Farming XP, soil
- #107 Immersive Portals vs Sable: server won't boot with both (compat mixin)
- #108 Boot-test leftovers: Broken Bad duplicate (Ian's call), Advanced Electricity manual download, broken recipes and loot tables
- #5 Exile Core: first slice (stats, skills, room scanner)
- #6 Exile Tinkers: first slice (bridge, spear, hammer, wings, rod; draft PR, needs a client check)
- #209 One handle: in-game check of the tough handle merge; Ian to decide 2 handles for single-handle heavy tools
- #141 Exile Tinkers: forging step; #142 Resonance pays enchanting and anvil costs; #143 Curios slot group and accessory affixes; #144 own tool and material art; #145 remove vanilla gear; #146 bridge sync hooks and game test
- #65 Foundry stone breaker: wired from Exile Tinkers (cobalt-family heads); Frontier owner to check in a dev world
- #7 The one ore data pack
- #8 Oritech: fork and fit it as the multiblock tier; #266 Roast step and chain yields; #267 the fork on `user/Ian` and the 4 + 4 netherite; #268 retexture to the pack look
- #9, #11, #13, #14 Exile Frontier (client playtest, town folk into Exile Commons, rest of the first wave, art); #53, #55 its new bosses
- #16 Exile Core: world systems (left: multiblocks and storehouse, pollution and garbage)
- #265 Exile Core: single-kind inventory slots from Exploration and Construction perks
- #17 Later: dynamic content hooks for AI-generated content
- #19 Exile Core: combat skills, Agility, bestiary (format and Frontier's pages done, see `docs/bestiary.md`; the book itself open), map, body parts, sickness, implants
- #20 Exile Core: crafting overhaul
- #24-#29 Exile Commons: server playtest, townsperson entity, market screen, Core wiring, Charter and data, links between towns
- #60 Exile Commons: room pictures for Jev (client renders on close calls; glue uncompiled; Core's Jev client must send them as images)
- #30 Vehicles; #31 One-mod rule as pack tests; #32 UI kit and resource pack
- #35 Units: one energy, power and fluid system
- #36 Shaders and performance stack
- #49 Redundancy audit: nothing done two ways (table in the bible)
- #38 Surfaces: in-world interfaces instead of menus
- #39 Second wave of mods
- #37 Broken, not gone: repairable broken items
- #40 World gen: configure Terralith, YUNG's and Let The Adventure Begin to the look and the lore
- #41 World gen: the reworked Nether on Incendium and Amplified Nether
- #42 World gen: keep the world centre clear for the Sunken Foundry
- #43 World gen: artificer ruins that tell the story
- #44 World gen: villages rebuilt for Exile Commons
- #45 Lore books: logged in the Ledger, treatises raise skills
- #71 Redwoods: compile, tune, textures, per-tree Logging XP
- #88 Logical completion: full block families (Every Compat for wood, our generator for stone)
- #34 Chemistry: one periodic table under alchemy, ores, alloys, soil and pollution
- #52 Materials: one table, alloy recipes, heat ladder and processing chain
- #54 Bees and genetics: one genome for bees, crops, trees and livestock
- #57 Skills, perk trees and the talent tree (draft on the Skills and perks tab, waiting on Ian)
- #58 Flora, fauna and the culinary system (Flora, fauna and food tab)
- #59 Abiotic Factor ideas: backgrounds, research by teardown, bench attachments, hazards, raids
- #62 Exile Core: Jev client for JudgeService (text and room pictures)
- #63 Alchemy: flasks, draughts and coatings brewed on a cauldron map (Alchemy tab)
- #68 Regenerate the Artificer's Compendium after the skill-tree rework and cryopod intro
- #69 Draw the five embedded diagrams as Compendium plates
- #89 Magic items and weapons: one magic system on Iron's Spells, Channeling and Summoning (Magic tab)
- #90 Logical completion: family manifest, pack test and gap fill
- #79 Jev follow-ups; #80 body follow-ups; #81 wiring follow-ups; #84 food follow-ups; #86 alchemy follow-ups
- #153 Living world in Exile Legends: all 13 ideas built as a first slice; follow-ups #171-#173 (roads, raids, Calling), #175 (Chronicle, memorials, storied items), #176 (townsfolk, graves, reeve), #177 (Record, vermin, seeps, heat, wanderers)
- #164-#170 Act 0 by hand: playtest, ledger rows, wood completion, storage, by-hand, food and stump follow-ups
- #215 Act 0 animations (bow drill, knapping, clay, stump, kiln): compile and tune
- #229 Campfire burn stages (model, light, particles per stage): compile and tune
- #114-#128 Progression hooks by family: bosses, create-core, create-power, decor, food, gear, late-tech, magic, materials, nature, quark, storage, twilight, vanilla, vehicles; #139 frameworks (fluid units, gas venting, in-place dye routes, hidden results)

## Known issues and gotchas

- `tools/pack-audit/keeps_state.py` skips any path containing `.claude`, so it reports "All 0 block entities" when run from an agent worktree. Copy `mods/*/src/main/java` and the script out of the worktree to get a real result.
- Stockpiles: only axis-aligned rectangles form. A pile added by using a block on a block flickers on the client until the server corrects it. The rope a player is holding is lost on restart (#228).

- A new block entity must implement `KeepsState` (listing any contents it spills in `spilledKeys`) or be `@KeepsState.Exempt`; `tools/pack-audit/keeps_state.py` fails otherwise.
- `tools/pack-audit/keeps_state.py` skips any path with a `.claude` part, so run from an agent worktree under `.claude/worktrees/` it scans nothing and reports "All 0 block entities"; run it from a checkout elsewhere for a real result.
- Campfires carry a `burn` property (`CampfireStage`), and Exile Core overrides `minecraft:blockstates/campfire.json`; a resource pack that replaces the campfire blockstate hides the stages. Soul campfires get the property too but keep vanilla's models (their light still dims by stage, capped at 10).

- Distant Horizons: the pack ships `config/DistantHorizons.toml` with `chunkGeneratorMode = PRE_EXISTING_ONLY`, 4 threads and a 0.5 run-time ratio. DH's defaults generate full Tectonic/Terralith terrain on the integrated server and singleplayer falls behind every ~20 s. DH also warns about G1; ZGC (`-XX:+UseZGC -XX:+ZGenerational`) is the recommended JVM flag, set in the launcher, since packwiz can't carry JVM args.
- Progression: specific ledger rows must come after globs, because later rows win in both `build.py` and `check_holes.py`. Reindex jars on the Mac VM with `tools/progression/index_jars.py` in the foreground; device_bash background jobs die when the call ends. Data pack stand-ins: `c:dusts/resonium` uses amethyst, `c:gems/starglass` glass, `c:gems/shardglass` tinted glass, and tin comes from milling sand, all until #122.
- [#9](https://github.com/cybersicilian/friendsgiving-mc-27/issues/9): Frontier first-slice playtest. It passes headless on the local branch `claude/frontier-playtest-9`; it needs a push, a PR into `user/Ian` and a merge.
- [#14](https://github.com/cybersicilian/friendsgiving-mc-27/issues/14): Frontier art. Done on the local branch `claude/frontier-art-14`; it still needs a push, a PR into `user/Ian` and one client check.
- [#20](https://github.com/cybersicilian/friendsgiving-mc-27/issues/20): continue the crafting overhaul on the NeoForge integration baseline; verify the revised grid design and station recipe coverage in a dev world.
- [#1](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1): complete and verify setup.
- [#243](https://github.com/cybersicilian/friendsgiving-mc-27/issues/243): land the townsfolk arrival GameTest, fix the mock-player login payload, tidy the resident docs (follow-up to #11).
- [#236](https://github.com/cybersicilian/friendsgiving-mc-27/issues/236): bestiary pages for the Legends shade, peddler and wayfarer.
- [#17](https://github.com/cybersicilian/friendsgiving-mc-27/issues/17): keep future registries, value tables and Ledger objectives data-driven; later implement and validate drop-in generated content against the design bible.


- The toolchain builds on Ian's Mac (#2 closed). The cloud cannot reach maven.neoforged.net, so compile through the Mac session. The template's versions come from the official MDK-1.21.1-ModDevGradle; Gradle wrapper is 9.2.1.
- Included builds share the root Gradle and root `gradle.properties`; each mod's own `gradle.properties` sets its versions and mod metadata.
- The cloud container and the device VM cannot reach Modrinth or CurseForge. Resolve Modrinth versions through the Mac's built-in browser (API fetch) or on the Mac; CurseForge only through packwiz on the Mac.
- Server-only worldgen mods are `side = "both"` in the manifest: the group hosts from a client over e4mc, whose integrated server needs them.
- Third-party ARR mods (CelesTech, Ars Nouveau, Chipped, Sophisticated Backpacks, Macaw's) may be forked for this private pack only, never published.
- `main` is stale (Forge 26.3); work merges into `user/Ian`. Main's last note: the dev client crashed headless with SDL "No available video device"; run clients in a graphical session.
- A mod that compiles `libs/exile-rules` in and also loads exile_core at runtime fails runServer with "Modules exile_frontier and exile_core export package com.cybersicilian.exile.rules" (dev runs load build/classes, so jar excludes don't help). Take the rules through `compileOnly` plus `localRuntime` exile_core, as Frontier does; Commons needs the same once Core is on its runtime.
- The root gradle.properties turns the configuration cache on; build scripts must not read project properties inside task actions (copyToDist did; fixed 2026-11-28).
- Third-draft perk ids replaced most second-draft ones. `AlchemyPlayers` still asks for `alchemy.wide_nodes`, `alchemy.deep_pot` and `alchemy.clean_seal`, which no longer exist (always false); `alchemy.steady_paddle`, `alchemy.compound_lore` and `alchemy.fourth_finish` still match. The roster's `fury` flask is still +10% damage, not the tab's "attacks can't be interrupted" (#86).
- Mods that depend on another pack mod through the composite (Frontier on Core, Tinkers on Frontier and Core) must be built from the root, `./gradlew :exile-tinkers:build`; `cd mods/exile-tinkers && ../../gradlew build` cannot resolve `com.cybersicilian.exile_frontier`.
- Apotheosis resolves loot categories before NeoForge attaches item data maps, so its `loot_category_overrides` data map cannot categorise Tinkers tools in time for affix loot entries to validate; Exile Tinkers' `LootCategoryMixin` reads the bridge table instead. The bridge's reload listener is registered at highest priority so it loads before Placebo's registries. The dev server also logs Apotheosis' own `apotheosis:book` recipe error (Patchouli absent); not ours.
- Add later decisions to the journal page "Friendsgiving 2027 design log" (the journal is sometimes unreachable from cloud sessions; then append to `docs/journal/`).

**Work the pack from `user/Ian`, not `main`.** As of 2026-11-29 05:30, `main` also carries an older copy of the pack under `mods/` (merged in from feature branches; Frontier there still has `resident/`). `origin/user/Ian` has 198 commits that are not on `main`. Before that merge, this note read: `main` (the GitHub default) holds only this Forge 26.3 starter. The Friendsgiving 2027 pack itself (NeoForge 1.21.1, `mods/exile-*`, its own `HANDOFF.md` and triage) lives on branch `user/Ian`; feature PRs (e.g. #148, #161 for Exile Tinkers #6) merge into `user/Ian`. Issues that name `mods/...` paths must be worked from `origin/user/Ian`, not from a worktree of `main`. Checked 2026-11-29: #6's first slice is merged there; its remaining acceptance is a client check (affixed Tinkers tool with rarity modifier and socket), and follow-ups are #141–#146.

Pack GameTests: `GameTestHelper.makeMockServerPlayerInLevel()` crashes on `user/Ian`, because a Core login handler sends `exile_core:ledger_hud` to a connection that can't carry it (#243). A GameTest whose holder is not `exile_core` also needs its own `structure/empty.nbt`, because the holder prefixes the template with its own namespace. Java 21 is at `/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home`, and `./gradlew --offline :exile-frontier:runGameTestServer` works from the pack root.

More GameTest gotchas, from #9:
- The GameTest world (`mods/exile-frontier/run/world`) persists between runs, so a one-shot test such as the Keeper kill fails on a rerun until that folder is deleted.
- The GameTest world is flat, with no TerraBlender biomes. Test biomes with `runServer`.
- The `empty` template leaves a barrier at relative (1, 2, 1).
- NeoForge FakePlayers never tick, so they keep vanilla's 60-tick spawn invulnerability, and they cannot teleport, because they have no connection. Use `TestPlayers`, which handles both.
- The GameTest keeps only its own chunks entity-ticking, so a mob that moves away freezes. Force-load the arena's chunks.
- On a dev server, `/test` results go only to players' chat; failures also reach the log through `LogTestReporter`, so to read results over RCON, grep the log for `failed at`.

A temporary Java 25 runtime at `/private/tmp/friendsgiving-jdk25/Contents/Home` was used for the build; this is not a durable installation. A Minecraft launcher installation has not been found. The development client created the Minecraft assets cache but failed before rendering because SDL reported no available video device. Composite CLI access was hanging; Modlab does not list a Minecraft-specific template. Do not claim the project has been registered or launched without checking.

## Decisions

- 2026-11-29 (#16): inventory growth is the worn backpack (design call 3, #95, #167), not new pack-frame items: one system grows carried storage. The mob-loot rule runs on LivingDropsEvent at low priority, so equipment and other mods' drops are filtered too; fake players count as no player. Soil fertility stays with #21/#101 (one soil system). This branch merged `origin/user/Ian` into `main`, so `main` carries the pack.
- Earlier and settled decisions: [docs/decisions.md](docs/decisions.md).

## Deltas

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-11-29 06:50 MST** · local-agent-mode-eng-journal · `claude/head-mugs` at `395552e`, no commits · `h-74e3b8` — Head mugs in Exile Core (branch claude/head-mugs, uncommitted in worktree .claude/worktrees/head-mugs): head + clay ball on a crafting stump makes a cosmetic coffee mug that renders that head (vanilla skull models, player skins, modded AbstractSkullBlock heads); mug alone gives the head back; trophy row value 3. Compiles; HeadMugGameTest passes. Not yet seen in a client. **Next:** #307: look at the mugs in a dev client and tune scale, coffee height and item transforms; then commit and merge claude/head-mugs. **Decided:** Mug stores the source head item (exile_core:mug_head) plus vanilla minecraft:profile, so any AbstractSkullBlock head works with no data and uncrafting is lossless. Clay ball as the cost (Act 0, by-hand). Two cells, so it is a stump recipe; the reverse is one cell, so your own grid does it. Counts as a trophy at a skull's value (3), so making a mug never changes a room's score much. Game test registered from HeadMugs.init, not ExileCore's game-test line, to avoid clashing with another session's uncommitted edit there. **Issues:** opened #307.
- **2026-11-29 06:20 MST** · local-agent-mode-eng-journal · `main` at `395552e`, no commits · `h-616e81` — Wrote docs/inspiration/2026-11-29-games-and-mods.md, an inspiration wave: 13 ideas from new game sources, each with act, owner and how it settles any audit clash, and about 30 mods, each checked on Modrinth for a NeoForge 1.21.1 build (version, date, license), with verdicts proposed. Filed #274 for Ian's verdicts; HANDOFF.md updated (Where things live, Current state, human triage lane, Open work). Uncommitted: HANDOFF.md and docs/inspiration/ (the checkout has another session's unrelated uncommitted changes; stage by explicit path). **Next:** Ian gives verdicts on #274, shortlist first. Then move the accepted rows into the design document's tabs and pack/ROSTER.md, open an issue for each accepted row, and add a .pw.toml for each accepted mod and boot-test it. **Decided:** Proposals go in a repo doc, not the design document, until Ian gives a verdict (the same pattern as earlier waves). Verdicts proposed: Tide 2 is the fishing engine, with Frontier shipping the data. Exposure is the machine tier of the sketching kit's study verb. Prosthetics are the implant system's early tier. Constellation shrines add perks to the Ledger's existing perk constellations, with no new currency. **Issues:** opened #274.
- **2026-11-29 06:05 MST** · claude-code · `ej/20261129-052957-2202b4` `172951f`→`c502eae` (50 commits) · `h-edf3dc` — #16 partial on ej/20261129-052957-2202b4, which also merges origin/user/Ian (1f6b468) into main. Done: XP bar and level HUD hidden; carried inventory settled on design call 3 (own hotbar plus one row, the worn Sophisticated Backpack adds 9/18/27/36), dead frame-tier path removed; finite-world farm limits (world/FiniteWorld: no gear or #exile_core:player_kill_loot from mobs dying with no real player near; crowded animals don't breed; numbers in data/exile_core/exile/finite_world/rules.json); congruency exception for Nether wood in the charcoal-pit tag. Rules tests and both new GameTests pass; not checked in a client. HANDOFF.md slimmed under the limit (docs/decisions.md, docs/handoff/pack-state.md, docs/handoff/triage-backlog.md). **Next:** #16: the multiblock framework plus storehouse, and pollution plus garbage (with a PollutionAccess API for Commons). Two subagents started these in separate Claude worktrees (.claude/worktrees/agent-*) and stopped before reporting; check those for partial commits first. Then a client look at the XP HUD and farm limits. #265 waits on #57. **Decided:** Built on user/Ian, not main's starter (merged origin/user/Ian in, so main carries the pack). Inventory growth is the backpack (design call 3, #95, #167), not new pack-frame items. Mob-loot rule on LivingDropsEvent at low priority so equipment and other mods' drops are filtered; fake players count as no player. Soil fertility left to #21/#101. **Issues:** opened #265.
- **2026-11-29 05:57 MST** · claude-code · `ej/20261129-053804-679f8a` `7149747`→`c15c276` (3 commits) · `h-d089eb` — #8 Oritech fork, first pass (24f62b77, 72244945 on main via this branch; mods/oritech/FORK.md lists the changes). Recipe viewers (EMI/JEI/REI) now merge repeated ingredients into counted slots (OritechRecipe.getCountedInputs), so the foundry runs netherite as 4 scrap + 4 gold; all player-visible energy text is J/W through util/EnergyUnits (1 FE = 100 J, 1 FE/t = 2 kW, 3 significant figures; configs stay FE); energy cables pull from pure FE sources and foreign storages report real canReceive/canExtract (late-tech hook 12); clumps/gems renamed Washed X Grit / X Concentrate (Wash/Refine steps); dropped upstream's dead zh_TW.json (case clash on macOS). :neoforge:build passes and :neoforge:runServer reached Done with no errors; nothing checked in a client. **Next:** #267 (small): cherry-pick 24f62b77 and 72244945 onto user/Ian, delete datapacks/exile-progression/data/oritech/recipe/foundry/alloy/netherite.json (the neoforge:false stub), update the ledger row; check EMI shows 4 + 4 and the foundry crafts it. Then the in-world cable check on #120 (CA alternator -> Oritech cable -> Oritech machine). #266: Roast step with SO2, retune yields to ~2.5/ore in MetalProcessingChainBuilder. #268: retexture to brass/copper/iron/glass. **Decided:** Recipe cuts stay in user/Ian's progression data pack (one ledger owns them; the fork stays near upstream); the fork only changes what data can't. Counts via repeated entries (upstream format, matching/crafting already handle them) with display-side merging, rather than a new count field in the codec. Cables pull only from drain-only storages so energy can't bounce between batteries and the network. No Create rotation input while design call 2 keeps Oritech at Act 7, where FE exists. Display units only; stored values and configs stay FE. **Issues:** opened #266, #267, #268.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-11-29 05:27 MST** · claude-code · `h-1a50e8` — #9 Frontier first-slice playtest passes headless. **Next:** Ian: git push origin claude/frontier-playtest-9, open a PR into user/Ian, merge it, close #9.
- **2026-11-29 05:02 MST** · claude-code · `h-790dce` — #11 verified and closed on user/Ian at 1f6b468. **Next:** #243: apply the patch on a branch off user/Ian (plus a copy of empty.nbt), switch the test to the mock player once Core's login payload is guarded, fix the Frontier README and specialists.md, and ope… **Issues:** opened #243; closed #11.
- **2026-11-29 05:01 MST** · claude-code · `h-79252a` — #14 Frontier art done on the LOCAL branch claude/frontier-art-14 (70c533f, off user/Ian 6155ce8; not pushed, this harness forbids pushing). **Next:** Ian: git push origin claude/frontier-art-14, open a PR into user/Ian, and check in a client: the Ring (toll and break), a loose bell, the Keeper (pour, slam, death, glow), residents, items, and the a…
- **2026-11-29 03:18 MST** · claude-code · `h-74a8cf` — Checked #18 on user/Ian at 6155ce8. **Next:** #236: Legends bestiary pages. **Issues:** opened #236; closed #18.
- **2026-11-28 19:13 MST** · codex-mcp-client · `h-5cfab1` — Partial #52: record design metals, ores, heat and process in a checked data table; generate three existing mixer recipes and detect duplicate local mixer outputs. **Next:** Complete #52 material and recipe coverage, loaded-registry and upstream-recipe audit, Tinkers/Oritech adapters, heat and processing runtime; leave #34 and #35 open.
- **2026-11-28 18:48 MST** · claude-code · `h-3a03d9` — Exile Tinkers first slice (#6) on claude/exile-tinkers-slice-1, commit 8751090: Apotheosis bridge (Apothic Enchanting rows in Tinkers' merged enchantment map; Tinkers tools categorised for Apotheosis by the bridge table through one mixin on LootCategory.forIt…
- **2026-11-28 18:09 MST** · codex-mcp-client · `h-a7fc69` — Partial #90/#31: family inventory and runtime registry GameTest, offline source/tag audit with focused forbidden-mod and resident checks; current audit fails on unresolved entries. **Next:** Complete the family inventory and data/asset gaps, add non-item adapters and exported-pack reachable item/recipe checks for all audit rows, build and exercise GameTest with the full pack; #90, #31 an…
- **2026-11-28 18:07 MST** · codex-mcp-client · `h-8accd9` — Partial #26/#28: Charter, town hall fixture, reloadable economy tables, Trade Post item capability, refusal persistence; Commons build passes offline. **Next:** Integrate physical counter with townsperson branch and Core's single Ledger, finish stockpile and package integration, verify datapacks and gameplay in a world; issues #26 and #28 remain open.
- **2026-11-28 16:02 MST** · local-agent-mode-eng-journal · `h-4dc5e5` — Exile Core implementation in six draft PRs into user/Ian, all compiled and server-started on the Mac: skills/character level/perks/attributes (#77, base for the rest), Jev client (#78, closes #62), body on First Aid New (#82), roster wiring (#83), food tiers/… **Next:** Ian reviews and merges #77 first, then the rest; play each system once in a dev client. **Issues:** opened #79, #80, #81, #84, #86.
- **2026-11-28 13:17 MST** · codex-mcp-client · `h-90d219` — Reviewed #17 against the starter; documented its data-driven constraint and deferred acceptance in HANDOFF.md. **Next:** When gameplay systems are built, use data packs/JSON for registries, value tables and Ledger objectives; later implement and verify generated-bundle validation against the design bible.
<!-- /composite:deltas -->

- 2026-11-29: roped stockpiles on `claude/stockpile-view` (uncompiled): stick posts and cordage replace stakes, live height, piles of 8, rope cordon, floor and tally slate, corner-post view, old stakes convert; pack-wide ghost-icon helper. Opens #226, #228. (Written by hand: the eng-journal merge_handoff tool was not reachable from this session.)
- 2026-11-29: Act 0 by hand: crafting stump and 1x1 grid, stockpiles and items-only storage, inventory rows, campfire tier and bow drill, knapping, clay forming, pit kiln, charcoal pit, crucible and moulds, first-hour hints, wake log, cryopod sounds. Closes #156; opens #164-#170.
- 2026-11-29: wiki renders 3D inventory icons (Java model elements, GeckoLib machines, Bedrock vanilla mob geometry) and adds in-game tooltips, ponder steps and advancements; ~300 pages still lack an icon (mostly Twilight Forest mobs drawn by code, and our own exile_frontier items without art). sync_art.py refreshes the PixelLab art zip.
- 2026-11-29: wiki groups every material's forms on one page; sprites from the client jar, all mod jars (CI fetches them) and the PixelLab art packs; reads the merged ledger (last row per id wins); served from GitHub Pages (custom domain optional). Closes #109, #110.
- 2026-11-29: wiki clusters variants onto one page and drops content the ledger does not place (5,700 pages, 617 recipes).
- 2026-11-29: wiki wired to the progression ledger (PR #113 branch; 6,900 pages, cut/hidden/merged rows on "Removed content"), shaped recipes drawn as crafting grids, GitHub Pages workflow for starfall.iancaltabiano.com.
- 2026-11-29: tools/wiki (the Starfall Wiki generator) added and published; #109, #110, #111 opened.
- 2026-11-28: tools/encyclopedia (the Artificer's Compendium generator) added and published; #68 and #69 opened.
- 2026-11-28: libs/exile-rules (tested) and Exile Core first slice code (uncompiled, #2, #5).
- 2026-11-28: restructured from the Forge starter into mods/pack/datapacks; issues #2-#8 opened, #1 closed as superseded.
- 2026-11-28: design bible written; #16 and #17 opened; journal backfill in docs/journal.
- 2026-11-28: Exile Commons first slice merged (PR #33): builds and 25 tests green on the Mac; issues #24-#29 opened.

## Updating this document

Follow the handoff policy above at the end of any work session.
