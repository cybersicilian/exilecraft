# Foundry Keeper: three focused corrections — 2026-12-09

Completed two painted review rounds against `foundry_keeper_raw.png`.
Only the build script, its generated geometry/materials and `_preview/` changed.
No Gradle, git, installation, animation or live-game work.

Round 1: four graduated octagonal courses including the foot; larger cut-corner
plus eyes and dark sockets; stepped caps and two short trapezius steps per side.
Review exposed gaps in the molten cross and a foot that painted too orange.

Round 2: filled the entire rim cavity, joined all wall segments, blackened the
closed foot and added the second V-notch step. Stopped with 320 cubes and
mirror-adjusted sheet cost 8807.625. Rim is 13 wide at y53–54.5, body courses
12/11/9.5 wide, foot 8 wide at y41. Hoops are 0.5 proud, with corner rivets.
Molten top is y54, 0.5 below the rim. Eyes are 2.5 square with 0.5 corner cuts,
at x +/-2, 0.25 proud of 0.5-deep dark sockets. Caps are 4.5 x 3 x 5.

All 43 required hooks, cold/heat rules, quarter grid, budget, bounds, mirrors,
arm gaps, knee/jaw constraints and torch sweep pass. Additional checks sample
every quarter-grid mouth cell for gaps/overlap and every eye face cell for
front and bilateral 45-degree occlusion. Both JSON validations pass.
Every non-target bone matches the saved baseline exactly; shell differs only
by removal of its long horizontal hanger. Full check output:
`keeper_targeted_checks.txt`.

The stock painter-order renderer incorrectly overdraws the far eye with a
whole helmet face at 45 degrees. `keeper_depth_preview.py` uses the same
geo_preview camera, nearest-neighbour painted box UVs, light and glow but
compares depth per pixel. It edits no geometry. Depth-tested views show both
eyes on both sides; analytic eye rays independently verify no obstruction.
Stock renders are retained for continuity with earlier reviews.

Final visual review: `keeper_targeted_round2_review.png`,
`keeper_targeted_round2_depth_front_comparison.png`.
Baseline: `keeper_targeted_baseline.geo.json` and materials/build siblings.

Reproduce from this folder:

```sh
PYTHONDONTWRITEBYTECODE=1 python3 foundry_keeper_chatgpt_build.py
PYTHONDONTWRITEBYTECODE=1 python3 ../geo_paint.py foundry_keeper_chatgpt.geo.json foundry_keeper_chatgpt.materials.json _preview/keeper_targeted_round2.geo.json _preview/keeper_targeted_round2_skin.png --density 4
PYTHONDONTWRITEBYTECODE=1 python3 _preview/keeper_depth_preview.py keeper_targeted_round2
```

The source geometry still has placeholder box UV [0,0] and a 128-square
texture declaration; only preview copies are packed and painted. No further
model corrections remain in this three-feature scope.
