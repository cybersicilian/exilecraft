# System: pack build and test health

What it is: the checks that keep `main` buildable and bootable while most Java lands unbuilt ("write the code and
we'll test it later", AGENTS.md). Three layers:

1. **Source checks that need no Minecraft** (`.github/workflows/checks.yml`, run on every push; each step is a
   Python script under `tools/`). CI stops at the first failing step, so one red step hides every later one.
2. **The build**: `tools/game-slot/build.py buildMods` with unit tests (Ian's step; #3213 holds the failures).
3. **GameTests and boot**: required GameTests (#2916, #3092), world-load data errors (#3312), and the play-check
   trackers (#3091, #2489).

Static compile check: `python3 tools/pack-audit/java_refs.py` reads every `com.cybersicilian.*` source and fails on
an import of one of our classes or packages that does not exist, or a `Type.member` naming a member our class does
not declare (it caught `RoomType.GATEHOUSE` on 2026-12-11). It is a token check, not javac: it never checks calls on
instances, method signatures, generics or outside libraries, so a clean run does not mean the code compiles.

Status 2026-12-11: about 45%. The 2026-12-11 sweep of the ~345 commits and 666 Java files that landed that day found
one compile break (fixed, 475c00a0) and twelve advancement nodes whose tab sources never landed (fixed, 91ba1edf and
8ca30bdf). CI was invalid YAML until 2026-12-11; now that it parses, about a dozen steps fail (table below, #3390).

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every import and `Type.member` in our Java resolves (`java_refs.py`, in CI) | Done 2026-12-11 on main and the working copy |
| 2 | Every CI step in `checks.yml` passes on main | Open, #3390: see the table below |
| 3 | `buildMods` passes with unit tests (no `-x test`) | Open, #3213 (Antigravity lane; RoomVerbsTest's compile error fixed here) |
| 4 | Required GameTests pass and none hang | Open, #2916 and #3092 (Antigravity) |
| 5 | A world loads with no data errors | Open, #3312 (Antigravity) |
| 6 | The play-check trackers are worked through | Open, #3091 (Ian's build), #2489 (Ian's call) |
| 7 | The Frontier GameTest server boots | Open, #2165 (bosses thread) |
| 8 | Compiled and booted: everything above holds in Ian's build | Ian's build |

## CI steps failing on main (2026-12-11)

Found by running every `checks.yml` step on a clean export of main. Each needs the lane that owns the content.

| Step | What fails | Fix |
| --- | --- | --- |
| action_bar.py (#518) | 44 chat or action-bar calls, most new today (exile_legends family rings, Vigil letters, snowmelt) | Move them to the Cue kit or allow-list with a reason |
| howto_coverage.py | 9 hand-worked blocks with no how-to card (implant mirror, nullium bin, spinning wheel, dart trap, cannon frame, choir mirror, mossback plinth, seed library, glowbulb plant) | Write the cards |
| keeps_state.py (#664) | 9 block entities neither keep state nor say why | `KeepsState` or `@KeepsState.Exempt` |
| check_bare_refusals.py (#2540) | 5 `Cue.no` calls with no reason (Observatory, FindBlock, DaylightBreeder, CrankStoneSaw, TeleporterPad) | Give each a Why |
| check_ladder.py | 19 problems: subsystems missing from the matrix, Act 8 materials with no ladder cell | Ladder rows |
| gen_ponder.py --check | 2 ponder lang lines missing (sintering furnace frame) | `gen_ponder.py --lang`, land with `--compose` |
| check_folded.sh, build.py --check | Folded ledgers and 12 index-free outputs stale | Rerun the generators (`regen.sh`) |
| big_recipes.py --check | 16 ledger rows not updated | `tools/progression/big_recipes.py` |
| check_datapacks.py | Recipes that make items the ledger cuts (Manifold splitter/merger, Minetorio logistic chests, Satiscraftory belts) | Cut the recipes or uncut the rows |
| check_world_updates.py (#1568) | Wild-garden biome modifiers in no world update | A world update file, or the baseline |

## Only a build can confirm

- That the ~666 Java files touched on 2026-12-11 compile: `java_refs.py` checks names, not types, signatures,
  overloads, generics, access or anything from Minecraft, NeoForge or other mods.
- That unit tests pass (#3213): RoomVerbsTest now compiles in principle, but its numbers are untested.
- That every new registry id, block entity, mixin and GameTest loads (#3312, #2916).
