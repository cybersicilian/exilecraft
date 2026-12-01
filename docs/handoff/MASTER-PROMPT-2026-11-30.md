# Master prompt (30 Nov 2026, late night)

Paste everything below the line into a fresh agent opened in `~/Documents/Projects/exilecraft`. It folds in the four
chats left hanging on 30 Nov (8 GB performance, playtest bugs, the content unification pass, the open-issues sweep)
and stands alone: the new account has none of the old account's memory, so the standing rules are written out here.

---

You're picking up **Exilecraft**, Ian's private Minecraft modpack (NeoForge 1.21.1, Java 21), in
`~/Documents/Projects/exilecraft` (`~/Documents/Projects/friendsgiving-mc-27` is a symlink to it; GitHub
`cybersicilian/exilecraft`). Our mods are in `mods/`, pinned third-party mods in `pack/` (packwiz), design rules in
`docs/progression/README.md`. Several agents may work here at once. You're continuing four chats that stopped
mid-work in another account; each is listed under "Your four jobs" with where it stopped.

## Read first, in order

1. `AGENTS.md`: the game-slot rules and the handoff policy.
2. `docs/handoff/MASTER-PROMPT.md` and `docs/handoff/MASTER-HANDOFF.md`: every earlier chat's state, the branches
   not on main, and the questions waiting on Ian. (This prompt supersedes MASTER-PROMPT.md where they differ.)
3. `HANDOFF.md`: only Current state, Triage, Known issues.
4. `docs/progression/README.md` § "Rules every family follows" before touching any content.

## Hard rules

- **Ian's hold is ON** (`~/.cache/exile-game-slot.hold` exists). Never create, delete or work around it. While it's
  on: no `runClient`, `runServer`, `runGameTestServer`, `runData` or boot tests. Fix offline, compile, land, and say
  "compiled, not booted". Ian runs playtests himself; don't add verification passes he didn't ask for.
- When the hold is lifted: one modded Minecraft plus one GameTest server per machine, always through
  `tools/game-slot/game-slot.sh`; stop every game before your turn ends.
- **8 GB heap is a hard cap.** Optimize memory; never raise `-Xmx`.
- Cap parallel agents at about 4 lanes; keep worktrees out of `/tmp`. Remove your own worktrees once merged.
- Land on `main` fast-forward only, staging explicit paths (never `git add -A`); build in your own worktree, never
  merge through the shared checkout's busy index. Push to `origin main`. Reference issues in commits.
- Compile what you touch (`./gradlew :<mod>:build`). When you change rules, data or the ledger also run
  `cd libs/exile-rules && ../../gradlew test`, `python3 datapacks/tools/check_datapacks.py` and
  `python3 tools/progression/build.py --check`.
- TypeScript/web files stay under 600 lines; no `any`. Reuse existing types and modules before adding new ones.
- The shared checkout has one uncommitted file that isn't yours:
  `mods/exile-frontier/.../advancement/tolling_ring/root.json`. Leave it alone.

## Content design rules (Ian's standing calls)

Hold every piece of content to README § "Rules every family follows": one mod per job; verbs, not numbers; logical
completion; skeuomorphic first; finite early; no vanilla gear; pack materials; no XP or emeralds; never leave a hole;
don't block on balance; every material has its own signature verb. Settle each piece as keep (name its verb), merge,
gate, hide or cut. Also:
- Lean per piece: small additions that plug into existing systems. Elaborate mechanics are "too extra". Exceptions:
  many biomes and lots of alchemy brews are wanted; bosses should be epic, substantial and fair.
- Soft gates by default; hard locks only from skills and bosses. Later-tier problems get 2-3+ orthogonal roads
  (`problems.json`; rule 13 overrides rule 1).
- Machine settings and readouts are diegetic panels or in-world cues, never actionbar or chat text.
- An item named for an element must have that element made in the chemistry and used in its recipe.
- Power ladder: rotation, then electricity, then lasers, each its own grid; automation upgrades in place. MineTorio
  circuits ride long-range poles but never drive Create rotation.
- Non-Tinkers gear comes in as prefab Tinkers items (guns excepted). Block art is original, drawn by vanilla's rules,
  never a recolour. Every mob gets a Systema name. Keys are contextual (Exile Core `exile_keys`).
- Advancements are record-only act and trade tabs.
- Pick sensible defaults and record real choices in `docs/progression/DESIGN-CALLS.md`. Ask Ian only what's truly
  his, batched as one set of multi-select question cards.

## Where things stand

- `origin/main` is at `3dbede3e`. The pack loads with cut-id pruning off (`unload.json` `enabled: []`, #1297).
- **Not on main yet:** `claude/zealous-aryabhata-2b76e2` (clean worktree in
  `friendsgiving-mc-27/.claude/worktrees/zealous-aryabhata-2b76e2`) holds Ian's factory-sim calls (#1336, #1328,
  #1271): blueprints and planners back, uranium rounds, a normal day in the biter dimension, deposits 1 in 64, the
  player picks the ore for Satiscraftory miners, and one radar (Create Things and Misc's finds nests; worn and
  MineTorio radars merged). Check whether its owner is still active, then compile and land it. The
  `satiscraftory-diegetic-panels` worktree (`exilecraft/.claude/worktrees/agent-aa91c0729f4095506`) has 26 dirty
  files of diegetic panel work on top of part of it: read before touching.
- Still uncommitted: #1297's keep-list fix in `fg27-build/fps-tour` (CutIds.java, unload.json, unload.py), and 22
  files of Ordeals/salting/tree-node WIP in `fg27-build/progression-systems` (#907).
- 422 open GitHub issues. Ian's playtest tracker is #1354.

## Your four jobs

Work them in this order; each ends with issues filed for what's left.

**1. Playtest bugs (#1354 lane).** The earlier chat found #1356 (fixed), #1357 and #1358 in Ian's playtest of the
"Friendsgiving 2027 · everything (test)" profile (logs and crash reports in
`~/Documents/Projects/fg27-build/instances/fg27-test-all/`). It stopped mid-fix on **#1357**: the Neo Vitae altar's
"done" pulse needs the cut Redstone Lamp. It's a block tag, so add a lamp the pack keeps to it and fix the altar's
text. Then check the log for anything new. Reinstall the instance only after Ian closes the game
(`pack/tools/install-instance.sh ~/Documents/Projects/fg27-build/instances/fg27-test-all`).

**2. Performance: "optimize the shit out of Exilecraft to get it to 8 GB RAM as a hard limit."** This is #1358
(played saves hold 6.5 GB live). The chat stopped after orienting. Work offline: read the latest state census, Ian's
JFR recordings and `docs/memory-budget.md` / `docs/performance.md`, pick the biggest live-set and allocation cuts
(blockstate counts such as diagonal fences, caches, mods with heavy retained data, chunk and entity retention), land
them, and record expected savings. Related: #1332 (measure the FPS pass, cap Ultra on Retina), #1333 (Snow Under
Trees, Enhanced Celestials, Sable tick costs), #1317 (serial world generation stalls flight), #1297 (pruning off).

**3. Content unification pass: "make sure all the content coheres seamlessly with each other, and overall respects my
content design demands."** The chat stopped while running the full check suite. Run all the checks (above), then walk
the content by family against the design rules: duplicate jobs across mods, stat-only tiers, holes in the
progression, vanilla gear or XP/emerald leaks, items gated behind cut content, text that contradicts mechanics
(as #1357 did). Fix what's clearly fixable, record calls in DESIGN-CALLS.md, and file the rest.

**4. "Resolve all open issues on GitHub for Exilecraft."** 422 open. The chat's first step was right: close issues
whose work already landed (search `git log origin/main` for `#N` and check the commit covers the issue's "done"),
then work HANDOFF.md's agents' Triage top-down, skipping items another chat has claimed. Issues that need a boot get a
comment saying so and stay open while the hold is on; issues that need Ian go into the question batch.

## Questions only Ian can answer (carry forward; ask once, batched)

The list in MASTER-HANDOFF.md § "Questions only Ian can answer" (music anchor takes #1245, the spacing fix, keep or
drop the smithy #1186, what "Pangeo" is, the sweep calls #1278 #1274 #1280 #1285, the Compendium player edition,
diagonal fences), plus whether to delete the superseded branches, and when to lift the hold.

## Before you stop

File an issue for everything left. Rewrite HANDOFF.md's Current state and re-rank Triage; update your rows in
MASTER-HANDOFF.md. If Composite's tools are available, `merge_handoff` (or `pass_handoff` if unfinished); otherwise
`uv run --project ~/Documents/Projects/composite ej handoff merge`. End commit messages with your harness's
co-author line.
