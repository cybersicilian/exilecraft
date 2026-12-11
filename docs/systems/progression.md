# System: progression machinery (acts, route, gates, advancements)

What it is: the frame every other system hangs on. Eleven acts (0 to 10, plus the ending) each have a linear core route
of 20 to 25 steps with several ways to do each step (`tools/stages/spine.json`); the advancement tabs
(`tools/advancements/tabs/*.json`, 32 tabs, about 950 nodes) are the source of every node, and `gen.py` writes them
into Exile Core and Exile Frontier. `route.py` turns the spine into `route_*` nodes; step locks
(`data/exile_core/exile/step_locks/core_route.json`) hold items back until their step is done; the Wayfinder points a
player from a step to its ways. `tools/stages/build.py` makes a test-stage datapack (one function per step) and the
progression map (artifact "Exilecraft progression map", slug `62eb8e1a-b358-4d40-a5a4-7976bf1239d9`). Balance rides
on the ladder (`docs/progression/ladder/`, `check_ladder.py`, `pacing.py`) and the yardstick (#2482).
Docs: [README](../progression/README.md), [advancements.md](../progression/advancements.md),
[tools/stages/README.md](../../tools/stages/README.md).

Status 2026-12-11: about 65% (route, nodes, locks, map and the offline checks are landed and pass; nothing compiled
or walked in a client since the 12-10/11 batches; four core steps wait on content other threads own; two of Ian's
calls open). The last 20% is Ian's build and a walk of every act.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every core step has at least one way that exists in the pack (`build.py` lists no `new` ways) | 4 left, all owned elsewhere: Sculk Tuning Bell (#2292, Warden thread), Tithe Court (#2293, Wither thread), Sealed Gate guardian (#2849, Ian's call), the Landing (#3200, Hollow Star thread). Tracked in #3228 |
| 2 | Route nodes, step locks and the Wayfinder landed; `route.py --check`, `gen.py --check`, `walk.py --quiet` pass | Done (passes 2026-12-11) |
| 3 | Test stages and the progression map current (`build.py --check` clean) and the map republished | Done 2026-12-11 (rebuilt from main's tabs; rerun after every lane that adds nodes) |
| 4 | The gear ladder reaches the act's target at every act | Default landed (64165a0b, 82c24bfd); the six-question card waits on Ian, #2482 |
| 5 | The end goal is defined | Default A (the Star Brought Home) recorded in DESIGN-CALLS; Ian may overrule, #3226; ending pieces are the Hollow Star thread's |
| 6 | Every approximated node has a real hint trigger | Antigravity, #907 |
| 7 | Ladder cells closed for Acts 1-9, tightening phases done, ledger outputs regenerated, Curve laws widened | Antigravity: #2291, #1403, #3070, #3235 |
| 8 | Compiled, booted, and all ten acts' routes walked in a client | Ian's build, #3343 |

## Waiting on

- **Ian's calls:** #2482 (gear ladder card: road measured against what, when budgets move, constructs), #3226 (overrule
  the end-goal default if wanted), #2849 (who guards the Sealed Gate).
- **Ian's build:** #3343.
- **Other threads:** #2292, #2293, #3200 (bosses).
- **Antigravity:** #907, #2291, #1403, #3070, #3235.

## Upkeep

When a lane adds or moves nodes: `python3 tools/stages/route.py`, `python3 tools/advancements/gen.py`,
`python3 tools/advancements/walk.py --quiet`, then `python3 tools/stages/build.py` and republish `out/index.html`.
Build from main's tabs (not a working copy holding other lanes' unlanded nodes): `git archive HEAD tools/stages
tools/advancements/tabs docs/progression/worlds.md mods/exile-core/src/main/resources/data/exile_core/exile/step_locks`
into a scratch folder and run `build.py` there.
