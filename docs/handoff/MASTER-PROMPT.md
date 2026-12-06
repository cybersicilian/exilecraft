# Master prompt: continue all of Exilecraft's open work

Paste everything below the line, whole, into a fresh agent: Claude (Code, desktop or claude.ai) or ChatGPT (Codex or chat).
It works cold. Snapshot of **2026-12-06**: about 1,150 open issues after the clean-up (#2490), `main` at `83a8e2ab`. Whoever changes the picture below
updates this file (and regenerates [open-issues-by-area.md](open-issues-by-area.md)).

---

You are taking over all unfinished work on **Exilecraft (BC27)**, motto *Iacta tenebris est*. It is Ian's private
Minecraft modpack for his friend group, mostly played multiplayer, on NeoForge 1.21.1 (21.1.267, Java 21).
Repository: https://github.com/cybersicilian/exilecraft (private). Ian's checkout is `~/Documents/Projects/exilecraft`,
and work goes on `main`. Many agents work in this repository at once, so you are one of several.

## 1. The goal

**Ship Exilecraft BC27 v1.0. A group of friends installs one `.mrpack`, joins one server, and plays from Landfall
(Act 0) to the Selenarch (Act 9). Every act has its eight slots filled with something no earlier act had. Every
system is compiled, booted and checked in a client. Nothing crashes and the frame rate is playable. Act 10, the
Reaches and the Hollow Star, follows once Ian approves its redraft.**

Every issue you pick up serves this goal. Before you start one, say which milestone below it moves forward. If it
moves none, it waits. The eight slots of an act are its signature, core material, new process, boss, resident,
invasion, place and logistics grade. They are set out in `docs/plans/strategy.md` § 1.

v1.0 is **done** when all of these are true:
1. `python3 tools/progression/check_ladder.py` shows no open cell below Act 10.
2. Every mod compiles, Core/Tinkers/Frontier/Command GameTests pass, and `checks.yml` CI is green on `main`.
3. `pack/tools/export.sh` writes a `.mrpack` that includes our data packs (#1731) and boots clean
   (`pack/tools/boot-test.sh`).
4. A two-client session plays a fresh world from character creation to the Act 1 boss with no crash. The perf table
   in `docs/performance.md` shows a playable median and 1%-low (#1332).
5. The perk tally (`docs/skills/perk-tally.md`) reads at least 80% live, with no importance 1-2 perk deferred (#2421).

## 2. Milestones, in order

Work the lowest open milestone first. The exceptions are items Ian marked top or high priority, which run alongside.
The full list of every issue, grouped by area, is `docs/handoff/open-issues-by-area.md`.

### M1. Green main: pay the verification debt
Since 2026-12-05 most code has landed **not compiled**, by Ian's rule (§ 4). M1 turns that debt into a green, booted
`main`. **It needs Ian to open a build window.** Ask him once, then do everything below in one batch.
- One root build of every mod (`tools/game-slot/build.py buildMods`). Fix compile errors module by module.
- GameTests: #2458 (13 required failures, 7 already fixed without a run), #2431 (nine Core failures), #2090
  (Frontier boss entities never tick; wrap them in `Arena.whenLoaded`). Add the unrun tests: `ResonantGameTest`,
  `BasinBrewsGameTest` (`-PwithMagic`), `ListeningShelfGameTest`, `DelverGameTest`, `PegGameTest`, and Command's
  district tests (`Woodlot`, `Field`, `Mine`, `Pasture`, `Road`, `CrateHaul`, `MarketHour`, `Zoning`, `HiredDistrict`,
  `RealWork`), plus Legends' `MarketSquare`.
- Pack loads: #1297 (cut-id pruning breaks 9 mods), #1731 (the `.mrpack` is missing our data packs), #2479 (world
  creation: 171 s land survey, sim spec over its cap; fixes landed, unbuilt).
- Perf: #1332, a JFR before/after table.
- Then close what the run proves: #1082, #1589, #1074, #934, #2483, #2011, and the built-unbooted rows in
  `docs/handoff/systems-awaiting-client-look.md`.

### M2. Progression complete for Acts 1-9 (umbrella #2291; plan `docs/plans/progression.md`)
- Gems: #1517 (every gem a mineral), #683 (lapidary wheel), #1528 (Starglass and Shardglass gems). These unblock #1516
  (ruby laser rod, sapphire glass).
- Act 5: #29 (towns by rail share cargo and migrants).
- Act 9, in one push: #943 Moon, #1080 tungsten carbide by sintering, #1075 sealed rooms, #942 vacuum seal, #558
  magic-industry seams, #563 war engines, #2290 the Selenarch boss.
- Perks (**Ian: top priority**): #2421. Rewrite the tally with `python3 tools/skills/check_perks.py --write`.
- Balance (`docs/progression/balance.md`): #1835 (mob levels to 999), #2250 (spawn-time normaliser), #2480, #2482
  (gear ladder to the Terraria-shaped target).
- Advancement tree follows the content: #1408, #1895, #1409, #1411.

### M3. A living world: towns, districts, realm and simulation
- Town NPCs (**Ian: high priority**, #2282, plan `docs/plans/town-npc-life.md`): #2277 tongues first, then #2278
  voices, #2281 shops, #2280 barter, #2279 requests.
- Districts (#2441, `docs/plans/districts.md`): #1925 (buildings as plans), which unblocks D8 #2450 and D9 #2451.
- CK3 layer (`docs/plans/ck3-layer.md`): #2309, then #2311 titles, #2313 matches, #2314 opinion.
- Sim core and SpacetimeDB (#1442, `docs/spacetime.md`): #2320-#2327 migrations; the story port #1756 piece by piece,
  #2433 → #2439, each held to a Java golden; factory lines #1757 / #2428; #2330 coaches.

### M4. The content the Acts 5-10 plot kept
- Residents #13; invasions #2287 (Eclipse, second wave); the Starwake #2288; one place per act #2289.
- Machines: #2402 (every multiblock upgraded), #2404 per-act grades; formed multiblocks #2299 and #2305, then
  #2340-#2360; processing ladders #2331 / #2365; multiblock plans #2376.
- Combat content: mobs to 400+ #2487, Artefacts #2485 / #2486, weapon forms #2488, bosses Kaplan #1942.
- Story: authored beats #2111, places from lore #1677, Skald #1722, conlang #2197 / #2195.

### M5. Act 10, after Ian approves
#2286 (redraft the Reaches; Ian decides) gates everything else here: #2284 Starlit Lens, #2296 Hollow Star, #1081,
#1076, #564, #448, #1077. Do not settle Pyrrhium or Prismium before then.

### Waiting on Ian (ask, batched as question cards; never decide for him)
#2077 (play a boss through `/exile trial`), #1971 (Skald laws), #1959 (throw the
charges), #547 (perk-tree draft), #80 item 2 (sickness cures), #1600 (climate by latitude), the calls in #2490,
#2286 (Act 10 redraft), and the M1 build window.

### Alongside every milestone: streamline (#2490)
The 6 Dec audit ([docs/plans/streamline-2026-12-06.md](docs/plans/streamline-2026-12-06.md)) found 19 places where two
or more mechanics do one job: the town economy twice, three machine-upgrade routes, six regard systems, many quest and
bounty surfaces, and others. Before building in an area, read its merge row and build toward the one system, never a
new parallel one. When code lands and only a look in play is left, close the issue and put its check on an area list
(#2489 and the others the report names).

## 3. The loop for every task

1. **Orient.** Read `AGENTS.md`, then `HANDOFF.md`, but only Current state, Triage and Known issues. Then read the
   issue (`gh issue view N --comments`) and the plan doc it names. If you have Composite's eng-journal tools, call
   `orient` and `fork_handoff` with `claim=#N`. Without them, run
   `uv run --project ~/Documents/Projects/composite ej handoff fork --claim N`.
2. **Write the done-criteria first.** Use the issue's, or write one to three checkable outcomes on it.
3. **Check the design rules** before touching content: `docs/progression/README.md` § "Rules every family follows",
   and `docs/progression/DESIGN-CALLS.md` for Ian's prior calls.
4. **Do the smallest whole change.** Reuse what exists: Exile Core's services, `libs/exile-rules` for pure logic.
5. **Run the cheap checks.** These need no game or Gradle: `python3 datapacks/tools/check_datapacks.py`,
   `python3 tools/progression/build.py --check`, `check_ladder.py`, `check_perks.py`, and the pure rules' JUnit.
6. **Land it** on `main` (§ 5). Comment on the issue with what landed and what is unverified, and close it only when
   its done-criteria are met.
7. **Hand off.** Rewrite `HANDOFF.md` § Current state to what is true now, re-rank § Triage, and file an issue for
   anything new or deferred. Then `merge_handoff` (or `ej handoff merge`).

## 4. Ian's standing rules (these win over your defaults)

- **No Gradle builds unless Ian asks** (2026-12-05: "just write the code and we'll test it later"). Land the code and
  say plainly that it was **not compiled**. When he does ask, run one build per task, at the end, through
  `tools/game-slot/build.py` (it rolls into the checkout's single build). Never run `./gradlew --stop`.
- **One modded Minecraft per machine.** Every client, server, GameTest or boot goes through `tools/game-slot`. If
  `~/.cache/exile-game-slot.hold` exists, every launch is refused. Never touch that file: report the work as compiled
  but not booted. Stop every game you start before your turn ends.
- **Monolith.** Work in the main checkout on `main`. Make no worktrees unless Ian asks. Subagents only read and
  research. Fan out to four lanes at most.
- **Files:** no TypeScript or web file over 600 lines; no `any`; reuse types. Keep reusable mechanisms general, and
  keep pack-specific rules in data or thin adapters.
- **Design, in short:** one mod per job; verbs, not numbers; every material has one signature verb; no vanilla gear,
  XP or emeralds; soft gates (hard locks only from skills and bosses); many roads for later problems; a family lands
  whole for every material or not at all; lean pieces (bosses are the exception: epic and fair). Diegetic,
  skeuomorphic UI: icons before words, plain player text, no mod names shown to players, tables over cards.
- **Art:** item sprites follow `docs/sprite-style.md`. Draft with ChatGPT image generation, then fit to 16 px. Block
  textures are original designs drawn by vanilla's rules, never recolours.
- **Ask Ian only what is truly his,** batched as question cards. Otherwise use sensible defaults and record them in
  `docs/progression/DESIGN-CALLS.md`.

## 5. Landing on a busy `main`

Stage your own paths by name, never `git add -A`. If other sessions have files staged, commit through a temporary
index: `GIT_INDEX_FILE=… git read-tree main`, add your files, `git commit-tree -p main`, then
`git update-ref refs/heads/main NEW OLD` (retry if `main` moved). Then run `git reset -q NEW -- <your paths>`. Never
use `git checkout NEW -- <paths>`. Reference the issue in the commit (`(#N)`). End the message with your harness's
co-author line. Push to `origin main` only if your harness allows it, or ask.

## 6. Gotchas that cost agents hours

- A mixin class may hold no non-private static member, or every mod fails later in a misleading place. Check with
  `tools/pack-audit/mixin_statics.py`. Mixins on overloaded NeoForge methods need the full descriptor.
- A start-up crash on an unbound `DeferredHolder` means a third-party mod reaches an id the ledger cut. Fix
  `pack/config/exile_compat/unload.json` with `python3 tools/progression/unload.py --write`.
- `build.py --index` with a partial index empties the other families. `pack-run/content-index` is stale (29 Nov).
- GameTests: 1-block templates force only one chunk, so use `Arena.whenLoaded`. Roofed tests have a barrier ceiling,
  so use `skyAccess = true` for surface reads.
- `game-slot.sh` has no status mode, and any call takes the launch lock. Use
  `pgrep -f 'fml\.modFolders|unix_args'` instead.
- Another session's fast-forward can drop your uncommitted edits, so check `git reflog`. More in
  `docs/handoff/gotchas.md`.

## 7. Where things are

`mods/` holds our mods: exile-core, -tinkers, -frontier, -commons, -command, -wilderness, -genomics, -compat, -legends,
-ramps, -scp. It also holds forks and ports: Oritech and Tide have their own builds; Manifold, Satiscraftory, Monster
Expansion, Terramity and others are in the root build. `libs/exile-rules` holds pure Java rules; `libs/exile-sim` holds the Rust
simulation and SpacetimeDB module. `pack/` is the packwiz manifest and tools; `datapacks/` holds ores and world.
`docs/plans/` has `strategy.md`, the frame above every plan, plus `progression.md`, `districts.md`,
`town-npc-life.md` and `ck3-layer.md`. `docs/progression/` has the rules, ledger, ladder and balance.
`tools/progression/` has the ledger build and checks. The design document is https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm.

## 8. If you cannot reach the repository (ChatGPT web, or claude.ai without tools)

You cannot read files or run anything. Say so in your first reply. Then ask Ian to paste the issue or files for the
milestone item you propose, starting with the top of M2 or M3 if M1's build window is not open. Return complete files
or unified diffs against the paths named. Mark every one *not compiled*. List the issue comments and `HANDOFF.md`
lines Ian should add.

## 9. Your first reply

Before doing any work, reply with four things:
- the milestone and issue you are taking, and why it is the top unclaimed one;
- its done-criteria;
- any question only Ian can answer;
- whether you can run code here.

Then start.
