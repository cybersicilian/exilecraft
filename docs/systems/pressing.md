# Pressing (compressed goods as automation)

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[progression/pressing.md](../progression/pressing.md) (the generated table of every pressed block) and
[progression/design-calls-pressing.md](../progression/design-calls-pressing.md); the roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Pressing (compressed goods as automation)"); follow-up issue #3229.

## What the system is

Ian, 2026-12-11: "make it so making 'blocks' of things (compressed goods) has a technological / automation challenge
to solve in it." No block of anything is packed in a crafting grid. A Mechanical Press over a Basin
(`create:compacting`) packs nine (or four) items into the block, tuned by what it packs:

| tier | the basin needs | what | act |
| --- | --- | --- | --- |
| cold | a powered press and a basin | crops, food, hides, scales, coins, fibre, coal | 1 |
| wet | 100 mB of water in the basin (a binder) | powders, dusts, gels, redstone, lapis | 1 |
| hot | a lit blaze burner | ingots, raw ore, alloys | 1 |
| superheated | a blaze burner on a blaze cake | gems, crystals, magic stock | 4 |

Unpacking a block by hand stays. Compacting drawers and the backpack compacting upgrade read crafting recipes, so they
stop making these blocks too (nuggets to ingots still compacts). The Mechanical Press itself takes three iron ingots
instead of an iron block, so the loop closes; coal stays cold because the blaze burner is made from a coal block.

Pieces:

- Generator: `tools/progression/pressing.py` (rules in `tools/progression/pressing.json`). It reads the content index,
  finds every uniform 2x2/3x3 packing grid, writes the removal list
  `datapacks/exile-progression/data/exile_core/exile/recipe_rules/pressing.json`, one compacting recipe per live block
  under `datapacks/exile-progression/data/exile_core/recipe/pressing/<ns>/<block>.json`, and the table
  `docs/progression/pressing.md`. Never edit the output by hand: tune `tier_of` / `not_goods` and rerun.
- Press head: `datapacks/exile-progression/data/create/recipe/crafting/kinetics/mechanical_press.json`.
- Ledger: Tolling Ring `press_goods` (cold, wet and hot) and Foundry Keeper `superheat_press`, the ways of the core
  route steps `pack_goods` (Act 1) and `superheat_press` (Act 4) in `tools/stages/spine.json`.
- Test: `mods/exile-core/.../crafting/PressingGameTest.java` (the grids are gone, the press recipes are there with
  their tiers' types, unpacking stays, the press head takes no iron block).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Built and landed: generator, 263 compacting recipes, 452 grids removed by id, the press head loop fixed; `pressing.py --check` clean on the current index | Done 8f5d5c0e; `--check` clean 2026-12-11. Uncompiled data |
| 2 | Wired into the Ledger: an advancement node for pressing goods (Act 1) and for the superheated press (Act 4), the route steps `pack_goods` and `superheat_press` name them (no longer "not in the pack yet"), map and walk checks pass | Done 2026-12-11 (route.py, gen.py, walk.py --quiet, stages build.py --check clean). Uncompiled data |
| 3 | Player text current: the Mechanical Press node says three iron ingots; the Brass node says the burner's coal block is pressed | Done 2026-12-11 |
| 4 | A GameTest that checks the data in the real recipe load | Done f5ee9c2e (uncompiled; runs in Ian's build, #3229 item 2) |
| 5 | Ledger CSV rows: the 263 pressed blocks say `create:mechanical_press` and act 1 or 4; Act 0 decor made from a pressed block moves to Act 1; progression JSON regenerated | Antigravity row, #3229 item 1 and 3 |
| 6 | Fresh index: rerun `pressing.py` after the next `index_pack.sh` so newer mods (Draconic, Avaritia, Terramity) are covered, `--check` clean | Antigravity row, #3229 item 4 (needs a new index from the built pack) |
| 7 | Boot: press a block at each tier in a world, grids gone in JEI/EMI, a compacting drawer no longer makes blocks; `PressingGameTest` passes | Ian's build, #3229 item 2 |
| 8 | Docs current: this page, progression/pressing.md, design-calls-pressing.md | Done 2026-12-11 |

No open design call: the four tiers are the agent default recorded in design-calls-pressing.md; Ian can swap them (one
plain cold press, or an Exile machine with a pressure dial) by editing `pressing.json`.

## Status

2026-12-11: about 55% before this lane (data built, uncompiled, not in the Ledger); outcomes 1-4 and 8 done in code and
data. Left: 5 and 6 (Antigravity), 7 (Ian's build and boot).

## How to apply to a new mod

A mod with storage blocks: rerun `python3 tools/progression/pressing.py` (then `--check`); fix a misfit tier in
`pressing.json` `tier_of`, or keep a decor grid with `not_goods`.
