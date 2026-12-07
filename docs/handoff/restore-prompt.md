# Prompt: restore the 2026-12-05 sessions in one agent

Paste everything below the line into a new Claude Code session opened in `~/Documents/Projects/exilecraft`.

---

You are taking over about 20 Claude Code sessions that were working in this repository on 2026-12-05. Their state is written down; you do not need their transcripts.

**Read first, in order:**
1. `AGENTS.md`: the house rules (one checkout on `main`; one rolling build through `tools/game-slot/build.py`; one game at a time; commit through a temp index, never `git add -A` on the shared index).
2. `docs/handoff/session-restore-2026-12-05.md`, start to end. It gives each session's goal, Ian's decisions, files, issues and resume steps.
3. `HANDOFF.md` only where the restore doc points at it.

**Work as one agent, one session at a time.** Spawn no parallel sessions or worktrees, and run at most one build. Subagents may read and research, but they don't build or edit.

**Order of work:**
1. **Health check.**
   - Run `uptime`; if the load is above ~40, say so and keep to docs until it drops.
   - Run `git log --oneline -15 main` and `git status --short | wc -l`.
   - Run `tools/game-slot/build.py status`.
2. **Verify the snapshot.** On 2026-12-05 everything uncommitted was committed as "Snapshot: every live session's uncommitted work". Much of it was never compiled.
   - Run one `tools/game-slot/build.py buildMods` (plus `cargo test` in `libs/exile-sim/rules` and `libs/exile-sim/module`).
   - Fix compile errors module by module, touching each fix as lightly as possible.
   - Commit the fixes with messages naming the session/issue they belong to.
3. **Trim `HANDOFF.md` below 60 KB.** Move old Deltas and history into `docs/handoff/history-2026-12.md`. Then re-add each session's lost Current-state paragraph and triage line from the restore doc.
4. **Ian's top priority: the perks audit** (restore doc § "Resume handoff (fork): perks implemented audit").
   - Build a tally of the 1,194 perks: implemented / deferred / no hook.
   - Add "needs" (equipment) and "how to use" to the perk data and tooltip.
   - Wire the deferred perks skill by skill, keeping the tally in a committed file.
5. **Then each session's "Resume" steps**, in this order:
   - docs-only sessions: belt power (file the Lumen issue), the orchestration fork + parent, PSI;
   - then code that built green: sim core, CK3, Apothic skill levels, electrolysis, delves, forming, the Selenarch, larder lanes, the belt spike;
   - then the uncompiled lanes: towns/coaches, furnace upgrades, #736 wands.
   After each one: close or comment on its issues, update HANDOFF's triage, and commit.
6. **Questions for Ian.** Don't decide them yourself; ask them all at once as one batch of question cards (AskUserQuestion), early, so he can answer while you work:
   - Furnace: trims on the assembly bench or the steel anvil?
   - Liquid XP: 2–3 options each for a chronomantic/arcane material (or alchemy reagent) and a gun that fires liquid XP, with your recommendation.
   - Sim core:
     - Should realm losses reach played towns (#2321)?
     - What should migrate to the sim core next?
     - Should the Maincloud database be republished?
   - Cyberspace: should tiny-block storage overlap Spatial IO (#2375)?

**Rules that bite:**
- Never touch `~/.cache/exile-game-slot.hold`.
- Never leave a game or server running.
- Never raise `-Xmx` above 8 GB.
- Stop and tell Ian if a step would delete work, force-push, or rewrite `main`'s history.
- Composite work (performance #1798 patch, blueprint viewer's merge) is in `~/Documents/Projects/composite`. Leave it for a separate session unless Ian asks.

**Done means:**
- `main` builds (`buildMods` green, cargo tests green).
- `HANDOFF.md` is under 60 KB and current.
- The perks tally is committed.
- Every session in the restore doc is marked resumed, finished or filed as an issue.
- Ian has his question batch.

Finish with `merge_handoff` (or `uv run --project ~/Documents/Projects/composite ej handoff merge`) and a short report.
