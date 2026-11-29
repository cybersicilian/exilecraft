# Handoff

**Last updated:** 2026-11-29 14:57 MST, by local-agent-mode-eng-journal: Rails cut reverted (b10bdc85): Ian, "We like minecarts. Earlier hand-offs are under Deltas and in `ej handoff log`.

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

The design source of truth is one Claude Doc, the design document: https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm (rebuilt 2026-11-29 in the new claude.ai account from the archive in `docs/handoff/design-doc/`; the old account's artifact is not carried over). Its Design tab (formerly the design bible) holds order, numbers, rules and style; its What's in the pack tab (formerly the pack plan, https://claude.ai/artifact/7JJigxn1maUtEEhHH4Jtmo, now frozen) holds contents. Concept art: the Art Gallery, https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7.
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
- `mods/exile-wilderness/`: redwoods (wood set, 1x1 to 7x7 saplings, grove biome via TerraBlender, hollow elders), #71. Also the ring layout (`world/rings/`), landmarks (`world/landmark/`) and named geography (`geo/` pure core with JUnit tests, `world/places/`, data in `data/exile_wilderness/geography/`; #485).
- `mods/exile-command/`: the Command Post, a raised town building from which players command townspeople and other `#exile_command:commandable` mobs in line of sight (design in `docs/invasions-and-command.md`). Gradle project `:exile-command`; GameTests: `./gradlew :exile-command:runGameTestServer`.
- `mods/exile-lens/`: dev-only client mod that makes a world, flies a camera tour and saves screenshots (not in the pack).
- Remote: https://github.com/cybersicilian/friendsgiving-mc-27 (private). Working branch `user/Ian`; from #16's branch on (2026-11-29) `main` also carries the pack, merged from `user/Ian` at 1f6b468.
- `docs/inspiration/`: idea and mod waves that wait for Ian's verdicts before they move into the design document (2026-11-29: 11 game ideas and about 30 mods checked against Modrinth, #274).
- `tools/encyclopedia/`: the Artificer's Compendium, the design document bound as a book-style encyclopaedia (published at https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m). `python3 tools/encyclopedia/build.py`; to regenerate, see its README.
- `tools/wiki/`: the Starfall Wiki, static pages (one HTML file per page, PNG icons, search index loaded on first search) built by `build.py` → `sitegen.py`, deployed to https://cybersicilian.github.io/friendsgiving-mc-27/ from `main` by `.github/workflows/wiki.yml`; see its README.
- Ian's local checkout: `~/Documents/Projects/friendsgiving-mc-27`. Modlab workspace: `~/Documents/Projects/modlab`.

## Current state

- #468: `postNeedsHeight` now controls all ring samples near the world ceiling; compilation passed, but the ten GameTest runs remain unverified because the sandbox cannot write the shared game-slot lock in `~/.cache`. Run `./gradlew :exile-command:runGameTestServer` ten times with the shared slot available.

One build (2026-11-29): `main` now carries every branch and PR: `release/0.2.0` and `integrate/round2` (gunsmithing #500, brewing #501, combat bestiary), the seven lanes, Immersive Portals everywhere (#531), golem automata, Frontier playtest 9, and the cherry-picked Terraria wave, Gilt, Frontier art, stone family (#297), Numismatics (#507), the DH shader (#232), multiblocks, storehouse and pollution (#16), then the turret fix (#530) and CC: Tweaked (#534). JEI 19.76 needs MezzConfig, now pinned (#553), without which the pack didn't load. `wip/spellcraft-528` stays out on purpose (slice 1 of #528 is in). `./gradlew buildMods` and the rules tests pass, `check_datapacks` is clean, and `pack/tools/export.sh` writes one `.mrpack` with the Exile jars and the Tide fork inside. Generated outputs that couldn't be regenerated here are #537; Core's congruency audit fails on Iron's mithril (#545, also on `main` before the merge). The branches' older status paragraphs are in [docs/handoff/pack-state/05-merged-branches-status-2026-11-29.md](docs/handoff/pack-state/05-merged-branches-status-2026-11-29.md).

Exile Core first slice ([#5](https://github.com/cybersicilian/friendsgiving-mc-27/issues/5)): skills, meals, house scanning and multiplied XP already exist; a pure-rules regression checks the scanned-room, meals and Mining XP calculation. Room scans now score furniture on a boundary once and treat the configured Chisels & Bits furniture block as a boundary; partial carvings are approximated as closed blocks. Dev-world XP acceptance, actual Chisels & Bits IDs and enclosure behavior remain to verify; only `chiselsandbits:chiseled_block` is listed.

Earlier detailed state is also preserved in [the 2026-11-29 state snapshot](docs/handoff/current-state-2026-11-29.md).

2026-11-29 14:20 MST. `main` holds all the work below unless a line names a branch. Paragraph-length detail for each item moved to [docs/handoff/pack-state.md](docs/handoff/pack-state.md) ("Current state detail, 2026-11-29"); the issue named on each line has the checks.

**Recovery (2026-11-29 14:05).** Composite's stash-and-fast-forward at 13:41 dropped 119 untracked files and reset 15 edits in this checkout (see Known issues). They were restored from the stash and committed: game slot `863f9d6c`, coins `43b0a6d0`, Wilderness `615cf458`, Command `9b9188ff`, Core Resonance faces `a5fb93df`, static wiki `50ecfc61`, progression data `15236465`. Main compiles; rules, Commons, Wilderness and Command tests, `check_datapacks.py` and `build.py --check` pass. Safety refs: `refs/rescue/tree-20261129` (whole tree), tag `rescue/stash-20261129-1341` (the stash). Spellcraft's first slice is on main since Ian's yes (#528); its unfinished Core package is on local branch `wip/spellcraft-528` and does not compile yet.

Built, waiting on a look in a client (one game at a time, `tools/game-slot`):
- Action-bar audit #518 (third-party messages #245); forging feedback #392; knapping clarity #289; crucible #288.
- Coins: the diamond chip replaces the platinum coin (aliases for old saves), forgery, inflation, coin die, Coin Cannon; piles unseen in a world. The shop #502 (`ShopGameTest` passes).
- Named geography and maps #485, #520 (compass bar, inked maps, the atlas); the wayside #499; world to 10,000 blocks, Wake biomes and void edge #106, #334, #476; Sedgemere pool crash #527.
- Ammo stores and turrets #477-#479 (arrow turret test flaky, #530); room climate #436; irrigation ([docs/irrigation-and-water.md](docs/irrigation-and-water.md)); weather and relief #480, #510, #511; kill cam #441; vanity #426; redstone on electricity #405; continence #370; pack animals; subtle motion #366; contextual keys #234; heat haze (Exile Lantern, Nether look).
- Townsfolk and merchants #452; invasions and the Command Post #422 (territory and lookouts added); family audit #343 (59 GameTests pass).
- Magic: *The Resonant Art* across Iron's Spells, Ars Nouveau, Botania and Neo Vitae; pools, Source jars and the altar have Liquid Resonance faces (#384); Ars' Source costs #509; Spellcraft #528 approved by Ian 2026-11-29: Ars' ten damage glyphs are back under their schools (`9b0163a4`), rules in `libs/exile-rules` `spellcraft/`, Core side unfinished on `wip/spellcraft-528` ([docs/progression/spellcraft.md](docs/progression/spellcraft.md)); Ars 'n Spells #529.
- Starfall Wiki is static pages (#532: the github-pages environment must allow `main` before the first deploy).

Elsewhere: guns and brewing on local branches `claude/gunsmithing` (`../fg-gunsmithing`) and `claude/brewing-fluids` (`../fg-guns-brewing`), #489-#498; the integration branch `integrate/friendsgiving` (2026-11-29 afternoon) is merging every open PR (#500, #501, #514, #531) and lane branch, #19's Core slices included; #312's ledger aliases are on main (`dcaee4bb`). Older branches (stockpiles #228, Act 0 animations #215, campfire stages #229, block art #297, commons townsperson, broken-not-gone #37, materials #52) are listed in pack-state.md.

Inspiration waves waiting on Ian: #274, #451, #473, the Acts 5-11 plot, mechanics and story #533 ([plot](docs/inspiration/2026-11-29-acts-5-onward.md), [mechanics](docs/inspiration/2026-11-29-acts-5-onward-mechanics.md), [story](docs/inspiration/2026-11-29-story-acts-0-11.md)), the Abiotic Factor notes ([docs/inspiration/](docs/inspiration/)). Compatibility matrix: 125 mods, `check_matrix.py` clean. Memory budget #443; energy wires #406; Oritech fork #8; Leads #259, #260, #470; Living world #153.

## Triage

- Agents: [#527](https://github.com/cybersicilian/friendsgiving-mc-27/issues/527) small: the Sedgemere pool (`minecraft:lake` with `in_square`) crashes chunk generation ("Requested chunk unavailable"); done when pools never read outside the 3×3 region and a run through Sedgemere chunks generates cleanly.
- Agents: #510 small: positionless `isRaining()`/`isThundering()` under WS&T (cauldrons, sleeping); done when a `-PwithWeather2` GameTest fills a cauldron under a storm only.
- Agents: #480 medium (client): boot with WS&T, tour each storm, spark-profile one; done when the boot test passes and particle rates are set.
- Agents: #490 medium: Create: Gunsmithing at runtime, then PRs for `claude/gunsmithing` and `claude/brewing-fluids` (Ian pushes); done when a nailgun plan builds and NTGL damage scales by barrel.
- Agents: [#499](https://github.com/cybersicilian/friendsgiving-mc-27/issues/499) small (dev client, then Ian): look pass on the `wayside` tour, tune spacing and loot; done when the shots pass and docs/worldgen.md records the tuning.
- Agents: [#476](https://github.com/cybersicilian/friendsgiving-mc-27/issues/476) small (dev client): first look at the Wake biomes (`-PlensTour=wake`) and the void beyond the border; done when the issue's boxes are ticked.
- Agents: [#572](https://github.com/cybersicilian/friendsgiving-mc-27/issues/572) medium (pairs with `claude/brewing-fluids`): Vinery's lean fit (its barrel makes and ages wine only, apple press hidden, trader and trees off, food rows, Cooking XP, seasons, decor); done when the boxes are ticked and the boot test is clean.
- Agents: [#574](https://github.com/cybersicilian/friendsgiving-mc-27/issues/574) medium: Alex's Caves Continued in the depths family (acts by depth and payout, bosses with bands, one uranium, nuke damage off), with the Delight bridges [#575](https://github.com/cybersicilian/friendsgiving-mc-27/issues/575); done when both issues' boxes are ticked.
- Agents: [#573](https://github.com/cybersicilian/friendsgiving-mc-27/issues/573) medium (dev client): Trek trial (villages off, adoption tour, spacing with #569, then keep, trim or cut); done when the verdict is in ROSTER.md and docs/worldgen.md.
- Human (Ian): [#566](https://github.com/cybersicilian/friendsgiving-mc-27/issues/566) small: calls on the boss plans (first-kill drops, side-boss roster rows, rung-5+ phase counts, the slag wave, then up to three per boss in `docs/bosses/README.md`); done when each verdict is in its plan.
- Agents: [#560](https://github.com/cybersicilian/friendsgiving-mc-27/issues/560) medium: boss primitives, starting with a multipart-hitbox spike on the Tolling Ring after `claude/frontier-art-14` merges; done when a GameTest matches hitboxes to bones and the built four run on the shared core unchanged.
- Human (Ian): [#503](https://github.com/cybersicilian/friendsgiving-mc-27/issues/503) small: pick which of the twelve drafted microbiomes to build (docs/biomes.md); then it is an agents' medium.
- Agents: [#520](https://github.com/cybersicilian/friendsgiving-mc-27/issues/520) medium (dev client): drawing maps by skill (per-pixel detail, Core `SurveyRules` over IMC), the atlas screen, merging maps at a cartography table; done when the issue's Done-when holds.
- Agents: [#452](https://github.com/cybersicilian/friendsgiving-mc-27/issues/452) small (client): first look at townsfolk and merchants in a world with a village (conversion, day and beds, guards, merchant circuits and trades); done when every box on the issue is ticked or split off.
- Agents: [#425](https://github.com/cybersicilian/friendsgiving-mc-27/issues/425) small: the full-manifest client crashes entering any world (Immersive Portals 6.0.7 vs Sodium 0.8.13); blocks every client check below. Done when a full-manifest client enters a singleplayer world and the roster row says which way it went.
- Agents: [#443](https://github.com/cybersicilian/friendsgiving-mc-27/issues/443) medium (client): finish the 8 GB memory budget (fresh-terrain flight, an e4mc host with friends, a client on a server); done when `docs/memory-budget.md` has all three rows with 2 GB free or a lever applied.
- Agents: [#426](https://github.com/cybersicilian/friendsgiving-mc-27/issues/426) small: what is left of the wild and hostile mods (lore lines, hunt banners, client and spawn check, including a first look at the new vanity slots and banner cloaks). Done when every box on the issue is ticked or split off.
- Agents: #477 small (pack run): fire control on a real CBC mount; done when it kills a hostile for every facing.
- Human (Ian): [#502](https://github.com/cybersicilian/friendsgiving-mc-27/issues/502) small: trade at a wandering trader with the shop's counter (sell, barter, ctrl-click, market goods in gold) and call the controls and the 0.6 traveller's cut; done when his changes are in.
- Human (Ian): #479 small: ammo store and turret art; done when approved.
- Human (Ian): [#533](https://github.com/cybersicilian/friendsgiving-mc-27/issues/533) and [#451](https://github.com/cybersicilian/friendsgiving-mc-27/issues/451) small: verdicts on the Acts 5-11 plot, mechanics and story, and the late-game mod wave; done when every call and row has a verdict.
- Human (Ian): [#473](https://github.com/cybersicilian/friendsgiving-mc-27/issues/473) small: verdicts on the SevTech wave (4 staging ideas, 6 mods); decide the shared act first (#262). Done when every row has a verdict.
- Human (Ian): [#475](https://github.com/cybersicilian/friendsgiving-mc-27/issues/475) small: step 1 (dry fields) is built; go-ahead on step 2 (cistern, dew cairn, wells), then it is an agents' medium.
- Human (Ian): [#423](https://github.com/cybersicilian/friendsgiving-mc-27/issues/423) small: invasion and Command Post calls (more invasions per rung, who moves in after a victory, post recipe, act, height, art); done when each is answered in the design document.
- Agents: [#234](https://github.com/cybersicilian/friendsgiving-mc-27/issues/234) small (needs the client slot free): launch the pack client once, run `keybinds.py --report <instance>/logs/exile-keys.tsv`, fix any CLASH, and try the checks on #234 (R with and without a chisel, falling, a Create seat); done when the report shows no pair outside the shared keys and each check passes.
- Agents: #406 small (client): energy wire checks; done when each passes.
- Agents: [#528](https://github.com/cybersicilian/friendsgiving-mc-27/issues/528) medium: Spellcraft's Core slices (Ian said yes 2026-11-29; slice 1, the ten damage glyphs, is on main). Next: finish Core's `spellcraft/` from `wip/spellcraft-528` (GlyphSchools, StainTicks, ArsSpellcraft, IronsSpellcraft), then concentration and dual-cast GameTests, fallen stars, loot and words; done when each slice's box on #528 is ticked.
- Agents: [#460](https://github.com/cybersicilian/friendsgiving-mc-27/issues/460) small (client): ammo and bullet slot checks (slots and icons, Tinkers bow and crossbow, Iron's Arms and Gunsmithing reloads once the guns merge, pickups with a full bag, growth after a relog); Ian has two calls on it. Done when every box is ticked.
- Agents: [#405](https://github.com/cybersicilian/friendsgiving-mc-27/issues/405) small: boot the pack server, tag any `unsorted` row in `logs/exile-power.tsv`, then the client checks on the issue; done when every box is ticked or split off.

The rest of the ranked list (in flight, client checks, Ian's calls): [docs/handoff/triage-backlog.md](docs/handoff/triage-backlog.md).

Agents:
- #77 then #78, #82, #83, #85, #87 (review and merge, Ian): the Exile Core slices; done when merged and a dev client plays each system once.
The rest of the agents' backlog: [docs/handoff/triage-backlog.md](docs/handoff/triage-backlog.md).

Human (Ian):
- #3 small: make the Prism instance and register it in Modlab.
- #9 medium: Frontier's client playtest (seven checks listed on the issue; needs the Mac's client).
- #179 small (needs the client slot free): boot a separate client test instance to a singleplayer world with every mod and exile_compat; add BOOT_CLIENT=1 to boot-test.sh; done when BOOT-TEST.md records it.
- #178 medium: restore the Immersive Portals and Sable hooks a later overwrite discards (ChunkMap.getPlayers first); done when each is patched or recorded harmless.
- #150 small: play-test Immersive Portals with Sable ships and Create contraptions in the first-look client (exile_compat, Immersive Portals and the spark config in the instance); done when each check in the issue is noted in BOOT-TEST.md.
- #89 small: review the Magic tab (one magic system on Iron's Spells, foci, constructs, accessories).
- #58 small: review the flora, fauna and food draft.
- #63 small: review the Alchemy tab (roster, cauldron map, Alchemy as its own skill; flask and draught properties now verbs).

Blocked: #478 medium (gun turret) waits for `claude/gunsmithing` to merge.

**Agents can pick up:**
1. [#243](https://github.com/cybersicilian/friendsgiving-mc-27/issues/243) — small — land the arrival GameTest from its patch on `user/Ian`, guard Core's `ledger_hud` login payload for mock players, and fix the stale resident docs. Done when `:exile-frontier:runGameTestServer` passes with the mock player.
2. [#1](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1) — medium — establish Java 25, locate or install Minecraft, register Modlab, build and run the client.

**Needs a human:**

## Set up/run/test/deploy

**One modded Minecraft per machine (Ian, 29 Nov 2026).** Parallel agents each starting a dev client, GameTest server or pack server swamped the Mac (11 game JVMs, load average past 200). Before `runClient`, `runServer`, `runGameTestServer`, `runData` or `pack/tools/boot-test.sh`, the launch waits for the machine's single game slot (`tools/game-slot/game-slot.sh`; it lists who holds it). Stop your game as soon as you have what you need, and never leave a client or server running at the end of a turn. Run tasks get the wait through `tools/game-slot/game-slot.init.gradle`: install it once with `tools/game-slot/install.sh` (links it into `~/.gradle/init.d`), or pass `-I tools/game-slot/game-slot.init.gradle`. `EXILE_GAME_SLOTS` raises the limit only when Ian says so; `EXILE_GAME_SLOT_WAIT` (seconds, default 1800) sets the wait.

Java 21. `./gradlew buildMods` from the root, or `./gradlew :exile_core:build`. A dev client: `cd mods/exile-core && ../../gradlew runClient`.
Rules tests: `cd libs/exile-rules && ../../gradlew test` (plain Java, runs anywhere). Core GameTests with Botania, Ars Nouveau, Neo Vitae, Create and CEI (the Resonance faces, #384): `./gradlew :exile-core:runGameTestServer -PwithMagic` (the congruency audit then fails on the magic mods' blocks by design; run it in a copy of the tree when other sessions are building, since a shared `build/` can vanish mid-run). Data packs: `python3 datapacks/tools/check_datapacks.py`. World look: `(cd mods/exile-wilderness && ../../gradlew build)`, then `cd mods/exile-lens && ../../gradlew runClient -PlensTour=survey` (or `redwoods`) (graphical session; shots in `run/screenshots/`). In game: `/exile stats`, `/exile scanroom`. Deploy: install jars into a launcher instance with Modlab (Install links `dist/<modid>.jar` into `mods/`);
the pack ships as one `.mrpack`: `pack/tools/export.sh` (builds the Exile mods and the Tide fork, rebuilds the shader zip, and bundles the jars packwiz can't pin as `overrides/mods`; `SKIP_BUILD=1` reuses built jars) writes `dist/Friendsgiving-2027-<version>.mrpack`. `cd pack && packwiz modrinth export` alone leaves out every Exile mod. Server boot test: `pack/tools/boot-test.sh` (Mac; needs packwiz and network). Client: import the `.mrpack` from `pack/tools/export.sh` into Prism Launcher, or point a Prism instance's pre-launch command at packwiz-installer-bootstrap with `pack/pack.toml`. Server hosting is not chosen.

## Open work

- Weather (docs/weather.md): #480 boot and client check; #510 positionless vanilla weather; #511 towns sending each other relief.

- [#485](https://github.com/cybersicilian/friendsgiving-mc-27/issues/485) Named geography: region-kind tuning on more seeds, fords for #131, Commons town name check.
- [#520](https://github.com/cybersicilian/friendsgiving-mc-27/issues/520) Maps: drawing by skill, the atlas screen, cartography-table merging, a census for `discovery_xp` densities.
- [#452](https://github.com/cybersicilian/friendsgiving-mc-27/issues/452): townsfolk and merchants, first look in a client. [#453](https://github.com/cybersicilian/friendsgiving-mc-27/issues/453): village biome accents on outfits. [#454](https://github.com/cybersicilian/friendsgiving-mc-27/issues/454): specialists' personal names.
- [#131](https://github.com/cybersicilian/friendsgiving-mc-27/issues/131): settlements rework (steadings, hamlets, hubs; siting, paths to hubs). [#469](https://github.com/cybersicilian/friendsgiving-mc-27/issues/469): hubs grow on their own (repair derelicts, then build on plots).
Leads (quests): issues and detail in [docs/handoff/open-issues.md](docs/handoff/open-issues.md).
- [#533](https://github.com/cybersicilian/friendsgiving-mc-27/issues/533): Ian's verdicts on the Acts 5-11 content plot, its mechanics and the story through all acts (docs/inspiration/2026-11-29-acts-5-onward*.md, docs/inspiration/2026-11-29-story-acts-0-11.md).
- [#451](https://github.com/cybersicilian/friendsgiving-mc-27/issues/451): Ian's verdicts on the late-game holes wave (docs/inspiration/2026-11-29-late-game-holes.md).

- [#447](https://github.com/cybersicilian/friendsgiving-mc-27/issues/447) Industrial weave (detail in [docs/handoff/open-issues.md](docs/handoff/open-issues.md)).
- Ammo stores and turrets: #477 fire control on a real CBC mount; #478 gun turret; #479 art review.
- [#436](https://github.com/cybersicilian/friendsgiving-mc-27/issues/436) Room climate: in-world check of the bands, then camp stations, greenhouses, critters, thaw and the Ledger line read it; Serene Seasons.
- [#475](https://github.com/cybersicilian/friendsgiving-mc-27/issues/475) Irrigation and water capture (`docs/irrigation-and-water.md`): step 1, dry fields, built (Core `world/FieldWater`, uncommitted at writing; client check pending); next cistern, dew cairn, wells on a shared region aquifer, then ditch, olla, bronze drip line.
- [#441](https://github.com/cybersicilian/friendsgiving-mc-27/issues/441) Kill cam: first look in a client, cancelling, two players, tuning the points and cooldown.
- Compatibility matrix gaps (`docs/progression/matrix.md`): #427, #428, #429, #430; rule 1 overlaps #432 (Ian); vanilla jar index #433; Acts 10-11 empty #434; Sable idle lag in the client #203.
- [#337](https://github.com/cybersicilian/friendsgiving-mc-27/issues/337) Horseman, whistle gated by Herder's Training.
- [#338](https://github.com/cybersicilian/friendsgiving-mc-27/issues/338) Create Horse Power and its JEI dependency.
- [#421](https://github.com/cybersicilian/friendsgiving-mc-27/issues/421) Invasions: first client playtest and tuning.
- [#422](https://github.com/cybersicilian/friendsgiving-mc-27/issues/422) Command Post: first client check and gaps.
- [#423](https://github.com/cybersicilian/friendsgiving-mc-27/issues/423) Invasions and the Command Post: Ian's calls.
- [#466](https://github.com/cybersicilian/friendsgiving-mc-27/issues/466) Exile Command roles: fidelity gaps.
- [#467](https://github.com/cybersicilian/friendsgiving-mc-27/issues/467) Exile Command RTS controls: gaps and sync cost.
- [#468](https://github.com/cybersicilian/friendsgiving-mc-27/issues/468) Flaky GameTest `postNeedsHeight`.
- [#406](https://github.com/cybersicilian/friendsgiving-mc-27/issues/406): energy wires (Ender IO, four colours): client check.
- [#407](https://github.com/cybersicilian/friendsgiving-mc-27/issues/407): cut Oritech's energy pipe now that the wires carry FE; the superconductor.
- [#408](https://github.com/cybersicilian/friendsgiving-mc-27/issues/408): energy wire follow-ups: design document, EMI hiding of cut conduit kinds, Ender IO's built-in packs, the worn reveal.
- [#405](https://github.com/cybersicilian/friendsgiving-mc-27/issues/405): redstone on electricity: client and pack-server checks, the switch-draw and lead-lining calls, dead structure traps, design document update.
- [#425](https://github.com/cybersicilian/friendsgiving-mc-27/issues/425): client crash on entering a world, Immersive Portals 6.0.7's Sodium mixin vs Sodium 0.8.13.
- [#443](https://github.com/cybersicilian/friendsgiving-mc-27/issues/443): memory budget, the cases not yet measured (`docs/memory-budget.md`).
- [#366](https://github.com/cybersicilian/friendsgiving-mc-27/issues/366): swinging doors and the subtle-animation mods: check in the pack client (Sodium, Iris, two players), tune the swing, fps budget.
- [#286](https://github.com/cybersicilian/friendsgiving-mc-27/issues/286): clay forming controls: no accidental form change when clay runs out, backward cycling, a whole-form view or layer count.
- [#287](https://github.com/cybersicilian/friendsgiving-mc-27/issues/287): native copper has no source; the first_copper hint and its melting row are dead.
- [#288](https://github.com/cybersicilian/friendsgiving-mc-27/issues/288): verify crucible pours: casting matches `#c:molten_copper`, the crucible makes `tconstruct:molten_copper`.
- [#289](https://github.com/cybersicilian/friendsgiving-mc-27/issues/289): knapping clarity: soft-stone tooltip on servers, hint matches, empty chert tag, head hints.
- [#274](https://github.com/cybersicilian/friendsgiving-mc-27/issues/274): Ian's verdicts on the inspiration wave in `docs/inspiration/`.
- [#298](https://github.com/cybersicilian/friendsgiving-mc-27/issues/298): Carry On gated by Construction. [#299](https://github.com/cybersicilian/friendsgiving-mc-27/issues/299): hunt trophies that ward settlements.
- [#314](https://github.com/cybersicilian/friendsgiving-mc-27/issues/314): bug collecting (Bok's Butterflies, critter jars). [#315](https://github.com/cybersicilian/friendsgiving-mc-27/issues/315): rockhounding specimens. [#316](https://github.com/cybersicilian/friendsgiving-mc-27/issues/316): husbandry on the shared genome, Naturalist for wild species.
- Inspiration waves #320-#334: detail in [docs/handoff/open-issues.md](docs/handoff/open-issues.md).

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
- New mods 2026-11-29 (Ian): [#572](https://github.com/cybersicilian/friendsgiving-mc-27/issues/572) Vinery into brewing, food and Cooking XP; [#573](https://github.com/cybersicilian/friendsgiving-mc-27/issues/573) Trek on trial (villages off); [#574](https://github.com/cybersicilian/friendsgiving-mc-27/issues/574) Alex's Caves Continued (depths, bosses, uranium); [#575](https://github.com/cybersicilian/friendsgiving-mc-27/issues/575) Alex's Mobs and Caves Delight bridges.
- #37 Broken, not gone: repairable broken items
- #40 World gen: configure Terralith, YUNG's and Let The Adventure Begin to the look and the lore
- #41 World gen: the reworked Nether on Incendium and Amplified Nether
- #42 World gen: keep the world centre clear for the Sunken Foundry
- #43 World gen: artificer ruins that tell the story (pylons, survey posts and wells built as wayside kinds; towers and workshops left)
- [#527](https://github.com/cybersicilian/friendsgiving-mc-27/issues/527) Sedgemere pool crashes chunk generation (bug)
- [#499](https://github.com/cybersicilian/friendsgiving-mc-27/issues/499) Wayside structures: look pass, spacing and loot tuning, faster goto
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

- Mod-specific gotchas (Stockpile sorting, mock GameTest players, Apotheosis loot categories, Distant Horizons generation, perk ids, campfire burn stages): [docs/handoff/gotchas.md](docs/handoff/gotchas.md).
- `minecraft:lake` on the surface with `in_square` reads biomes up to two chunks east and south (its 16×16 freeze pass plus the biome zoom's fuzz) and crashes world generation; keep lake-like features to a small footprint or a fixed origin (#527, 2026-11-29).

- Mixin targets on methods NeoForge overloads (`HumanoidArmorLayer.renderArmorPiece`, renderers' `render`) must name the full descriptor: a bare name picks the first match, which may be a forwarding stub, and a required injection that finds nothing crashes every client at startup (#519, 2026-11-29).

- Weather: with WS&T loaded, positionless `level.isRaining()` is nearly always false; ask `world/weather/Sky` (#510). A `@GameTestHolder` class is loaded in every GameTest run, so one naming another mod's classes breaks runs without it: register it from compat instead (`Weather2GameTest`).
- Boot tests: a server dying seconds after Done is Simple Voice Chat failing to bind UDP 24454 (another server holds it); `boot-test.sh` uses `BOOT_VOICE_PORT`. Test after ModernFix's "took N seconds to load", not Done (`pack/BOOT-TEST.md` run 19).
- Named geography's core is in Exile Wilderness (`geo/`), not `libs/exile-rules`: Wilderness doesn't depend on Core (Lens's runtime lacks it). Commons gets the namer over IMC.
- Uncommitted edits in the shared `main` checkout can be lost when another session fast-forwards it. On 2026-11-29 at 12:49 and 12:51, the reflog shows `merge ej/...: Fast-forward` followed by `reset: moving to HEAD`. Afterwards, Commons' `lang/en_us.json` and `docs/decisions.md` matched HEAD again, losing the diamond chip rename and the counterfeiting and Coin Cannon strings; both were restored by hand. If your work disappears, check `git reflog` and `git stash list`.
- `tools/pack-audit/keeps_state.py` skips any path containing `.claude`, so it reports "All 0 block entities" when run from an agent worktree. Copy `mods/*/src/main/java` and the script out of the worktree to get a real result.
- Stockpiles: only axis-aligned rectangles form. A pile added by using a block on a block flickers on the client until the server corrects it. The rope a player is holding is lost on restart (#228).

- A new block entity must implement `KeepsState` (listing any contents it spills in `spilledKeys`) or be `@KeepsState.Exempt`; `tools/pack-audit/keeps_state.py` fails otherwise.
- `tools/pack-audit/keeps_state.py` skips any path with a `.claude` part, so run from an agent worktree under `.claude/worktrees/` it scans nothing and reports "All 0 block entities"; run it from a checkout elsewhere for a real result.

- Progression: `build.py --index DIR` expands every family's globs against DIR and rewrites every family's generated file. Given an index of only a few jars, it empties the other families' `exile/progression/*.json`, the hidden tag, `cuts.md` and `coverage.md`. Without the full content index, merge just your family's rows (as the fauna pass did, `docs/progression/families/fauna.md`).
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
- Mods that depend on another pack mod through the composite (Frontier on Core, Tinkers on Frontier and Core) must be built from the root, `./gradlew :exile-tinkers:build`; `cd mods/exile-tinkers && ../../gradlew build` cannot resolve `com.cybersicilian.exile_frontier`.
- Add later decisions to the journal page "Friendsgiving 2027 design log" (the journal is sometimes unreachable from cloud sessions; then append to `docs/journal/`).

**Older branch note (`user/Ian` versus `main`, 2026-11-29 05:30):** moved to [docs/handoff/pack-state.md](docs/handoff/pack-state.md); see Where things live for which branch carries the pack now.


More GameTest gotchas, from #9:
- The GameTest world (`mods/exile-frontier/run/world`) persists between runs, so a one-shot test such as the Keeper kill fails on a rerun until that folder is deleted.
- The GameTest world is flat, with no TerraBlender biomes. Test biomes with `runServer`.
- The `empty` template leaves a barrier at relative (1, 2, 1).
- NeoForge FakePlayers never tick, so they keep vanilla's 60-tick spawn invulnerability, and they cannot teleport, because they have no connection. Use `TestPlayers`, which handles both.
- The GameTest keeps only its own chunks entity-ticking, so a mob that moves away freezes. Force-load the arena's chunks.
- On a dev server, `/test` results go only to players' chat; failures also reach the log through `LogTestReporter`, so to read results over RCON, grep the log for `failed at`.

## Decisions

- 2026-11-29 (one build, Ian: "Include everything", "Get all PRs pulled in"): every branch was merged into `main`, the GitHub default (`user/Ian` is an ancestor of it). Where two versions of a system met, `main`'s recovered work won the structure and the branch's content was folded into it: knapping tags (#289), ForgeEvents (#392, plate armor moved into gen_forging's PARTS), Core's `compat/portals` over Frontier's portal bridge (#531). The Exile mods and the Tide fork ship inside the `.mrpack` as overrides because packwiz pins only published files.
- 2026-11-29 (rings follow climate, Ian: "make sure biome generation follows reasonable tectonics and climatology"): a ring's swap picks the allowed biome nearest the original's niche, learned by sampling the climate map each start (temperature, humidity, continentalness, erosion, weirdness, and the biome's own temperature, rainfall and snow), not a random same-kind pick per cell; anchors are sited where the ground suits them and take only columns they fit. When nothing allowed fits, a non-gating biome keeps its place: content gates are absolute, the act palette is a preference. Snow never replaces rain or the reverse, even for a forced anchor.
- 2026-11-29 (world edge, Ian: "it should just be void beyond that radius"): chunks wholly outside the 10,000-block border generate empty, by two Wilderness mixins asking the ring source (`void_beyond_border`), rather than a density function, because a density function can't see x and z and Tectonic owns the noise settings. Microbiomes (Ian: "volcanoes, calderas, basins") are features inside biomes, not biomes, so they need no climate slot or ring change (#503).
- 2026-11-29 (named geography, #485): regions are clumps of ring cells, so they end where biomes change and never cross a ring; rivers are traced to their whole run so one river has one name; all from the seed, nothing saved; villages are named at their structure start so title and town agree.
- 2026-11-29 (maps, #520): the vanilla filled map is the survey map (#239), not a second map item; the atlas holds maps by id and starts the next on vanilla's grid for continuity. Discovery XP is sized from a budget (twice level 99 over all places inside the border), not hand-set. The compass bar and location tag are Ian's exception to "no words on the HUD". Geography work has its own thread pool, never chunk generation's.
- 2026-11-29 (ammo stores and turrets): stores are tag-filtered storage boxes; turrets are one Core core with a launcher per ammo kind, and fire control only lays and fires a CBC mount (by reflection), so CBC stays the one mounted-gun family. Why: [docs/ammo-and-turrets.md](docs/ammo-and-turrets.md).
- 2026-11-29 (settlements, Ian: "primitive, almost-post-apocalyptic settlement patterns; though I'd like a few larger than others to act as naturally growing hubs"; hubs grow "both" ways): equal villages per ring became steadings, hamlets and one hub per inner ring, sited for water, a crossing and a ruin. Growth uses Commons' existing rules (a free bedroom grows a town; unhappy people move to happier towns with beds), so only the builder's bedroom-making is new (#469): repair derelicts first, then build on plots. Only hubs have a builder and plots, so holdouts stay small without the player, and city tier stays the player's.
- 2026-11-29 (townsfolk, Ian: "absorb all the vanilla villager types too into this system", "soldiers / guards"): vanilla villagers are converted on join, not run beside townsfolk, so there is one kind of villager and one economy; guards are a duty outside the job market (a job needs a product), drafted by town size and guardhouses. Looks are layers chosen by UUID, not saved, so a mod adds outfits by data. Merchants are lasting people on `Traveler` legs, a stay being a leg that starts and ends at the square, so the walker machinery needed no second path; they replace the wandering trader rather than compete with it.
- 2026-11-29 (world size, Ian: "expand it out to about 10,000 blocks radius, and set a world border"; "not every biome has to generate in that radius as long as no meaningful content is gated, but I'd like structures that are story relevant to generate"): rings scale ×2 to 10,000 with a square border there; only gating biomes get anchor cells; our landmarks are placed in code inside their ring, so they always generate, and other mods' story structures are checked under #158.
- 2026-11-29 (starting kit): the Survivalist's Guide is a vanilla written book, not a Patchouli book (Patchouli stays hidden under the no-menus rule, #38) and not a Ledger page (Ian asked for an item in the inventory). Its pages are translation keys, so text fixes reach books already handed out. Server configs live in `pack/config/`, never `pack/defaultconfigs/`.
- 2026-11-29 (keys, Ian: "keybinds need to be parsed out and used contextually and smartly"): context before relocation. A shared key is fine when a situation decides who gets it (holding a tool, riding, falling, a screen); only two always-live bindings on one key get a new default. Specific beats general: riding beats holding, one named item beats a mod's tool family, a rule beats no rule. Rules never take walking, chat, inventory or the hotbar. The rules are client resources read by Exile Core, not a separate mod, so they ship with the pack and stay rebindable in Controls.
- 2026-11-29 (industry weave; Ian asked for the industry mods to be "seamlessly woven" and to "build on each other"): the weave goes through keystone parts, not every machine. Each tier's few signature parts (Oritech's cores, coil, motor and processing unit; AE2's inscriber, charger and energy acceptor; CelesTech's structure assembler) take the earlier tier's signature parts, so every machine built from them inherits the hand-off and few recipes change. A hand-off counts only when it uses a part one mod makes, never a shared `#c:` material. The spine is data (`weave.json`) checked by `check_weave.py`, so later recipe passes can't quietly cut a seam.
- 2026-11-29 (wiki, Ian: "faster to load … individual pages (a la javadoc) … updated with all the content"): static pages replace the single-page app, which downloaded about 7 MB gzipped of JSON before showing anything; icons are drawn to PNG in Python at build time (cached by content), and the jars' recipes, loot and tags are read under the pack's data packs, so pages show every recipe in play, not only the repository's.
- 2026-11-29 (Vinery, Trek, Alex's Caves; Ian picked each fit): Vinery joins lean. Brewin' and Chewin's keg stays the one fermenter, and Vinery's barrel only makes wine, because its own verb is aging (the age lives on the bottle, so wine stays a bottle, not a fluid). Trek, the only mod by that name with a NeoForge 1.21.1 build (150+ structures, takes over about half of vanilla villages), goes in on trial with its villages switched off, because villages are Commons'. Alex's Caves uses the Continued build, the same line as Alex's Mobs Continued on CodxLib, placed like Aquamirae because cave biomes can't be tied to rings.
- Earlier and settled decisions: [docs/decisions.md](docs/decisions.md).

## Deltas

<!-- composite:deltas · newest first; Composite rewrites this block on every merge (ej handoff merge / merge_handoff) -->
- **2026-11-29 14:57 MST** · local-agent-mode-eng-journal · `main` `b10bdc8`→`76facb7` (1 commit) · `h-acaabc` — Rails cut reverted (b10bdc85): Ian, "We like minecarts. Undo this". Every file 84f1e756 changed is restored and its HANDOFF lines dropped; design call vanilla 3 now reads "Decided: keep". #538 closed as not planned. **Decided:** Minecarts and rails stay at Act 1 alongside Create trains at Act 5 (design call vanilla 3 decided: keep), so it should not be raised again. **Issues:** closed #538.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-11-29 14:55 MST** · local-agent-mode-eng-journal · `h-5e7e21` — CC: Tweaked 1.122.0 is in the pack (#534) on branch claude/cc-tweaked-a86bed (de886b7e, 1727d05b, 8d224ac1, not pushed). **Next:** #553: pin mezz_config so the pack boots without BOOT_SKIP=jei. **Issues:** opened #534, #539, #544, #553.
- **2026-11-29 14:53 MST** · local-agent-mode-eng-journal · `h-d18b28` — Design pass (docs only, uncommitted): docs/invasions-and-defense.md proposes 13 invasions (Acts 1-11), one defence verb each, on a shared RaidRole set (fighter, breacher, climber, sapper, thief, arsonist, flier, bombard) plus when/target fields; what each lea… **Next:** #554 Ian's calls (keep all 13? **Issues:** opened #554, #555, #556, #557.
- **2026-11-29 14:48 MST** · local-agent-mode-eng-journal · `h-580880` — Ian reviewed the combat-class pass in session (#540 closed): every item kept except the Hide drum, with Mace and Quarterstaff added; all 16 boss trophy parts and the Starforge transfer kept. **Next:** #547: perk trees, unlocks and flat bonuses for the 30 skills (agents draft, Ian reviews). **Late for:** `h-051cd1`. **Issues:** opened #547, #548; closed #540.
- **2026-11-29 14:46 MST** · local-agent-mode-eng-journal · `h-51b12c` — #530 fixed on branch claude/turret-530-54bd84 (9619a72c). **Next:** Integrator: merge claude/turret-530-54bd84. **Issues:** opened #546; closed #512, #530.
- **2026-11-29 14:36 MST** · local-agent-mode-eng-journal (after codex-mcp-client) · `h-e2c5dc` — #289 knapping clarity seen in a dev client and closed. **Next:** Integration should take bd2b0318 (#519 re-fix) and 58684d0a (the tour) from claude/client-checks-240fab. **Issues:** closed #289.
- **2026-11-29 14:34 MST** · local-agent-mode-eng-journal · `h-051cd1` — Combat-class design pass (docs only, uncommitted): docs/progression/combat-classes.md groups the seven Fight skills into four archetypes (Melee, Ranged, Magic, Summoning) with group roles (Guard, Trapper, Healer, Bard) and gives each something at every act 0-… **Next:** #540 Ian's verdicts; then #542 (Exile Tinkers class tool types) and #543 (trophy parts, accessories, wireless resupply, sentry acts). **Issues:** opened #540, #541, #542, #543.
- **2026-11-29 14:32 MST** · local-agent-mode-eng-journal · `h-c62fb4` — Rails and minecarts cut (Ian's design call, 29 Nov 2026): Create trains are the only rail logistics. **Next:** #538 (in Open work, not triage: Triage is at its size limit): in-game check (no cart/rail recipes, rails break to nuggets, trains still run, Accelerate glyph crafts) and a content-index rebuild with… **Issues:** opened #538.
- **2026-11-29 14:31 MST** · local-agent-mode-eng-journal · `h-b25c02` — Added the story through Acts 0 to 11 (docs/inspiration/2026-11-29-story-acts-0-11.md: spine, five threads, act-by-act table, the Hollowed's arc, the Pod Log) and the Act 5-11 mechanics (docs/inspiration/2026-11-29-acts-5-onward-mechanics.md: every fight tests… **Next:** #533: Ian's verdicts on plot, story and mechanics.
- **2026-11-29 14:25 MST** · me · `h-36b60a` — Score decorated room boundaries without opening the wall **Next:** Issue 5 remains open: run a dev world to verify scanned home and meal multiplied XP and actual Chisels & Bits IDs and enclosure; partial carvings are currently treated as closed blocks.
- **2026-11-29 14:22 MST** · local-agent-mode-eng-journal · `h-0d5113` — Plotted Acts 5 to 11: docs/inspiration/2026-11-29-acts-5-onward.md gives each act a pillar-by-pillar table mixing our own content with pinned mods, #451 rows and port candidates; borrows Terraria's late-game shapes (gate-boss world change, ore seeding, summon… **Next:** #533: Ian's verdicts. **Issues:** opened #533.
- **2026-11-29 14:10 MST** · local-agent-mode-eng-journal · `h-777c7f` — Late-game mod research closed out: docs/inspiration/2026-11-29-late-game-holes.md proposes 29 NeoForge 1.21.1 mods for the matrix's empty Acts 4-9 cells (#451 has Ian's verdicts). **Next:** #451: Ian's verdicts on the 29 proposals; agents then add the accepted mods.
- **2026-11-29 14:08 MST** · me · `h-690368` — Verified existing first-slice wiring and added a rules regression for scanned home and meal multiplied Mining XP **Next:** Issue #5: verify XP in a dev world and actual Chisels & Bits decoration and enclosure behavior
- **2026-11-29 13:42 MST** · local-agent-mode-eng-journal · `h-06f544` — Starfall Wiki is now static pages (javadoc-style): one HTML file per page (6,600; median 9 KB), icons pre-drawn to PNG in pure Python (parallel, content-cached), search index fetched on first search, old #slug links redirect. **Next:** #532: Ian allows main in the github-pages environment; then commit and push the wiki change to main and confirm the first deploy. **Issues:** opened #532.
- **2026-11-29 13:37 MST** · me · `h-9e84bc` — Audited prior #518 replacements and listed intentional grep matches; corrected place discovery documentation. **Next:** Verify compilation and playtest cues under #518; third-party messages remain #245.
<!-- /composite:deltas -->

Earlier plain-text deltas: [docs/handoff/deltas-archive.md](docs/handoff/deltas-archive.md).

## Updating this document

Follow the handoff policy above at the end of any work session.
