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

Status 2026-12-11 (late): about 65%. The 2026-12-11 sweep of the ~345 commits and 666 Java files that landed that
day found one compile break (fixed, 475c00a0) and twelve advancement nodes whose tab sources never landed (fixed,
91ba1edf and 8ca30bdf). CI was invalid YAML until 2026-12-11; once it parsed, twelve steps failed. All twelve are fixed in data and
scripts (#3390), the two design calls with recorded defaults (DESIGN-CALLS, "CI defaults"); none is known red.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every import and `Type.member` in our Java resolves (`java_refs.py`, in CI) | Done 2026-12-11 on main and the working copy |
| 2 | Every CI step in `checks.yml` passes on main | Every known step fixed 2026-12-11 (#3390); lanes landing new content can turn one red again |
| 3 | `buildMods` passes with unit tests (no `-x test`) | Open, #3213 (Antigravity lane; RoomVerbsTest's compile error fixed here) |
| 4 | Required GameTests pass and none hang | Open, #2916 and #3092 (Antigravity) |
| 5 | A world loads with no data errors | Open, #3312 (Antigravity) |
| 6 | The play-check trackers are worked through | Open, #3091 (Ian's build), #2489 (Ian's call) |
| 7 | The Frontier GameTest server boots | Open, #2165 (bosses thread) |
| 8 | Compiled and booted: everything above holds in Ian's build | Ian's build |

## CI steps on main (2026-12-11)

Found by running every `checks.yml` step on a clean export of main. Lanes keep landing while these are fixed, so a
fixed step can go red again with new content; rerun the step and fix the new lines the same way.

| Step | What failed | Now |
| --- | --- | --- |
| action_bar.py (#518) | 44 chat or action-bar calls | Fixed: Cue kit or letters (f544389b); six designs allow-listed pending #3397 |
| howto_coverage.py | 9, then 4 more, hand-worked blocks with no how-to card | Fixed: 13 cards (d28ecd27, 175848e4); structure traps exempt |
| keeps_state.py (#664) | 11 block entities neither keep state nor say why | Fixed: `@KeepsState.Exempt` with reasons; ports exempted in the script |
| check_bare_refusals.py (#2540) | 5 `Cue.no` calls with no reason | Fixed (c3a214d9, 63ce79c5) |
| gen_ponder.py --check | 2 ponder lang lines missing | Fixed by its lane |
| check_folded.sh | All six folded family ledgers hand-edited since 7 Dec | Fixed: the six generators retired the #1293 way (99ce6bd9) |
| build.py --check | `mod-code` mechanism on six rows; 3 generated outputs stale | Fixed: `core-hook`, outputs regenerated (57c05844) |
| big_recipes.py --check | Stale rows and files, cut items' specs | Fixed (863738b5); `ae2:pattern_provider` widened to ring 6 by default (7c97abd3) |
| check_datapacks.py | 16 recipes for cut items; tin host ores missing from ore_table.json | Fixed (863738b5) |
| check_world_updates.py (#1568) | 79 new placed features in no world update | Fixed: world update epoch 7 (1bdf14ce, dea55da0) |
| gen.py --check (advancements) | 12 nodes without sources; Commons lang order | Fixed (91ba1edf, 8ca30bdf, dea55da0) |
| check_ladder.py | 19 problems: subsystems missing from the matrix, materials with no ladder cell | Fixed by default (7c97abd3): four matrix rows, an oxygen role row, 13 materials given cells; Ian may overrule |

Second sweep (2026-12-11, evening, 3c75a742): four steps red again on main 7de2c7ca. 86 new placed features in the
Aether, End, Moon, Twilight Forest and Sift had no world update (now in epoch 7, `other_worlds_2026_12_11.json`); the
Starwake's rows used `mod-code`; advancement lang, cuts.md, map/ledger.json and the stages datapack were stale; and the
sprite step imports NumPy, which CI never installed (now installed). Defaults in DESIGN-CALLS, "CI defaults, second
sweep". Every step, Act 0's included, passes on the merge 542248b0.

Third sweep (2026-12-12, #3390): seven steps red after new content landed on `main` and post-rebase upstream commits:
`AdherentPowers.java:78` and `DreadLichEntity.java:379` raw action-bar calls became `Cue.overheard`; `WorkHeadBlock`
(`loader_bucket`, `excavator_bucket`, `dump_bed`) and `exile_wilderness:starheath` (`StarheathBlock`) gained process
how-to cards; `WorkHeadBlock`'s five bare `Cue.no` calls and `CraftingStumpBlockEntity.java:474,498` gained explicit
`Why` reasons; `ponder/rooms.json` and ponder lang lines were synced without duplicates; `hollow_star.json` gained Act 10
`survive` node `reach_hazards`; `global_loot_modifiers.json` was synced via `gen_dyes.py`; `lunar_ores_2026_12_12.json`
(epoch 8) added `#943`'s lunar ores; `tools/wood/gen_woods.py` & `mods/exile-tinkers/tools/gen_act0.py` resolved
`wood/windspar` family gaps (`crafting_stump` open on `#3393`); and `progression/build.py --write` refreshed map outputs.
All 36 `.github/workflows/checks.yml` steps and 22 `tools/skald` Bun tests pass locally (Java changes uncompiled).

Fourth sweep (2026-12-12, on main fffdacad): five steps red, all stale generated files, regenerated from main's own
sources: six stage functions and the stage graph (`tools/stages/build.py`), `cuts.md`, the
progression map, `skills.json` and `skill_programming.nbt` (Ponder). Two sources fixed where #3427 hand-edited the
outputs: the decider combinator's big-grid spec names the threshold switch, the Logic node's icon the AND gate. Every `checks.yml` step passes on the result. The Hollow Star advancement and TFMG magnet
failures seen locally came from a working copy behind main (a staged `hollow_star.json` without `reach_hazards`, a
staged `ledger_cuts.json` still cutting `tfmg:magnet`); both pass on main.

The sprite-generator step fails locally only where Python lacks Pillow and NumPy; CI installs both.

## Only a build can confirm

- That the ~666 Java files touched on 2026-12-11 compile: `java_refs.py` checks names, not types, signatures,
  overloads, generics, access or anything from Minecraft, NeoForge or other mods.
- That unit tests pass (#3213): RoomVerbsTest now compiles in principle, but its numbers are untested.
- That every new registry id, block entity, mixin and GameTest loads (#3312, #2916).
