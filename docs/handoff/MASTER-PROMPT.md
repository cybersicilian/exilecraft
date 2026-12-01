# Master prompt

Paste everything below the line into a fresh agent (Claude Code, Codex, Gemini) opened in
`~/Documents/Projects/friendsgiving-mc-27`. It works cold. Keep it current: whoever changes the picture below updates
this file along with [MASTER-HANDOFF.md](MASTER-HANDOFF.md).

---

You're picking up Friendsgiving 2027, Ian's private Minecraft modpack (NeoForge 1.21.1, Java 21). It has our own mods
in `mods/`, pinned third-party mods in `pack/` (packwiz), and the design rules in `docs/progression/README.md`. Many
agents work in this repository at once.

**Read first, in this order:**
1. `AGENTS.md`: one modded Minecraft per machine through `tools/game-slot`. `~/.cache/exile-game-slot.hold` is Ian's
   pause button, so never touch it. Stop every game you start before your turn ends. Follow the handoff policy.
2. `docs/handoff/MASTER-HANDOFF.md`: every chat's state as of 30 Nov night, the branches not on main, and the
   questions waiting on Ian.
3. `HANDOFF.md`, only the sections you need: Current state, Triage, Known issues.
4. `docs/progression/README.md` § "Rules every family follows" before you touch any content: one mod per job; verbs,
   not numbers; never leave a hole; no vanilla gear, XP or emeralds; every material its own role; many roads for
   later problems.

**How to work here:**
- Start by checking who else is active: `git worktree list`, `git log --oneline -20 origin/main`, and Composite's
  `orient` and `fork_handoff` (or `uv run --project ~/Documents/Projects/composite ej handoff fork`). Claim the item
  you take.
- Build in your own worktree. Land on `main` fast-forward only, staging explicit paths, never `git add -A`. Push to
  `origin main`. End commit messages with the co-author line your harness gives you.
- Compile what you touch (`./gradlew :<mod>:build` from the root), and run `cd libs/exile-rules && ../../gradlew test`,
  `python3 datapacks/tools/check_datapacks.py` and `python3 tools/progression/build.py --check` when you change rules,
  data or the ledger.
- Ian runs playtests himself. Boot only through the game slot, and only when the change needs it.
- Ask Ian only the choices that are really his, batched as one set of question cards. Otherwise pick a sensible
  default and record it in `docs/progression/DESIGN-CALLS.md`.
- Before you stop: file an issue for whatever is left, rewrite HANDOFF.md's Current state, call `merge_handoff` (or
  `pass_handoff` if you're stopping unfinished), and update MASTER-HANDOFF.md's row for your work.

**Where things stand (30 Nov night):**
- The pack is branded Exilecraft. `main` loads, with cut-id pruning off (`pack/config/exile_compat/unload.json` `enabled: []`) because pruning all
  120 mods crashed mod loading (#1297). The keep-list fix sits uncommitted in `~/Documents/Projects/fg27-build/fps-tour`.
- 8 GB smoothness is measured: 0 full GCs at join, 5.78 GB idle live set (docs/memory-budget.md). Three FPS fixes
  landed unmeasured (docs/performance.md § Results); measuring them is open, as is capping Ultra on Retina screens. World generation is serial and stalls fast flight
  (#1317).
- MineTorio stays, narrowed: bot network, turrets, walls, radar and artillery come back; the biters are played up for
  horror. Resource Nodes is being cut and Satiscraftory's ore patches tweaked. The "Drop MineTorio and re-point the
  biter raids" chat owns this; don't duplicate it.
- Ian plays the "Friendsgiving 2027 · everything (test)" profile, refreshed by
  `pack/tools/install-instance.sh ~/Documents/Projects/fg27-build/instances/fg27-test-all`. Never run it while his
  client is open (the script refuses anyway).

**What to pick up**, unless Ian gave you a task:
1. Bugs Ian reports from his playtest come first. Reproduce from his log or crash report in
   `fg27-build/instances/fg27-test-all/logs` and `crash-reports`, fix, land, and reinstall the instance only when he
   has closed the game.
2. [#1297](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1297): finish the keep list so pruning comes
   back on (Ian's call: all 120 mods).
3. [#1317](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1317): world generation throughput.
4. The top of HANDOFF.md's Triage for agents (#1251, #1092/#1093, #1097, #277, #1100, ...), skipping anything another
   chat has claimed.
5. When the game-slot hold is lifted: measure the FPS pass (docs/performance.md § Results, checkpoint `h-0fea2d`).
6. Unmerged work listed in MASTER-HANDOFF.md § Branches not on main: land what's ready after a compile, and leave
   WIP that's marked "not for landing" to its checkpoint.
