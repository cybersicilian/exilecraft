# Tightening the content (plan, 2026-12-01)

Ian, 2026-12-01: "now we need to start tightening content ... a plan of what content is in, and how we need to go
through and patch it all together." This is that plan. The ledger (`ledger/*.csv`) stays the source of truth and the
rules in [README.md](README.md) § "Rules every family follows" are the bar; this file only orders the work and says
what proves each phase done. Umbrella issue: [#1403](https://github.com/cybersicilian/exilecraft/issues/1403).

## What is in (measured 2026-12-01 at a fresh index of the pack: before the first pass, after it, after the second)

| Measure | Before | After the first pass | After the second | Source |
| --- | --- | --- | --- | --- |
| Ledger rows | 22,915 in 38 families | 23,588 in 39 | 23,688 in 40 (main added mods meanwhile) | `ledger/*.csv` |
| Live rows (not cut, merged or hidden) | 14,285 | 14,749 | 14,854 | same |
| Cut / hidden / merged | 5,442 / 2,346 / 842 | 5,589 / 2,375 / 875 | 5,615 / 2,329 / 890 | same |
| `hook` rows naming no issue | 287 of 546 | 0 of 549 | 0 of 558 | same |
| Ids with disagreeing rows in two family files | 19 | 0 | 0 (`build.py` fails on one) | same |
| Exact rows a later glob reversed | not measured | not measured | 85 found, 0 left (`build.py` fails on one) | same |
| Mods in the matrix | 239, 10 seen unplaced, 35 more hidden | 262, 0 unplaced | 262; Monster Expansion arrived unplaced (#1469) | `check_matrix.py` |
| Undeclared seams | 158 | 0 | 3, all Monster Expansion's | `check_matrix.py` |
| Weave islands | 1 (Create: New Age, which had left the pack) | 0 | 0 | `check_weave.py` |
| Ladder cells (10 pillars x 11 acts) | 110: 81 built, 8 wired, 21 designed | unchanged | 80 built, 8 wired, 22 designed (Store 6 is open, #1589); every role material in a cell | `check_ladder.py` |
| Holes | about 250 findings | 0 | 0 (`regen.sh --check` fails on one) | `check_holes.py` |
| Content with no purpose | 198 items, 73 mobs, 408 structures | 5 items, 0 mobs, 0 structures | 5 items (tree seeds with no row), 0 mobs, 5 structures (Monster Expansion's, #1469) | `check_purpose.py` |
| Flora species under two systems | 24 of 204 | 0 of 199 | 0 | `check_foods.py --species` |
| Kitchen warnings | 206 | 210 | 208 | `check_foods.py --warnings` |
| Problems in the many-roads register | 17 | 20 | 20 | `check_problems.py` |
| Required nodes on an act tab, Acts 2-9 | 4 to 12 | unchanged | 15 or 16 each (Act 8 has 14), every built pillar on every tab | `tools/advancements/gen.py` |

Half of the first column was instrument error: see [design-calls-tightening-1201.md](design-calls-tightening-1201.md),
"Instruments that were lying". Biggest families by live rows: Let's Do, food, decor, nature, vanilla, create-core,
gear, bosses, fauna, late-tech.

Rows per act after the pacing overlay (`pacing.py report`):

| Act | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Rows | 1346 | 1278 | 1066 | 1066 | 877 | 752 | 325 | 422 | 543 | 347 | 136 |
| Rows per skill level | 336 | 256 | 213 | 152 | 110 | 94 | 41 | 47 | 54 | 35 | 5 (valley) |

The shape has not changed: the front half is crowded and mostly made of other mods' content; the back half (Acts
6-10) is thin, and most of its unbuilt ladder cells are ours to make. That is phase 4, and no audit can do it.

## Where the phases stand (2026-12-01, after two passes)

- **0. Trust the instruments: done.** Eight tool bugs fixed, generated files current, a new hole, a row in two
  families, a row a later glob reverses or an act tab missing a built pillar now fails a check. Monster Expansion
  came in unplaced with its port (#1469).
- **1. Close the holes: done**, except five tree seeds with no row and the hook rows collected in #1528 (each to be
  confirmed built or filed).
- **2. Collapse what repeats: done for every pillar.** Make and Survive (one kitchen, #1384), Build (decor sets
  whole, 27 look-alikes one), Power (#1385), Materials (#1386), then Store, Move, Fight and Magic in a third pass (a
  dozen true repeats merged; the rest of the 110 shared names are different things). Ian answered the second pass's
  calls by card: the oven came back, chip, belt and spreader tiers stay as each act's grade, both sprinklers stay,
  Chipped's wood looks stay vanilla-only. Left: the kitchen's duplicate dishes and the 208 warnings (#1590), the
  Chipped bench's one recipe per input (#1591), two woods named twice (#1621), names shared by different things
  (#1622), and #1391's four material calls.
- **3. Stitch the seams: done.** Matrix, weave, and every act tab from 2 to 9 moves every built pillar (#1376, #1407);
  Act 8's fifteenth node and Act 10 wait on ids (#1408). Roads: #1390 (the Dark Realm and built roads remain).
- **4. Fill the back half: not started.** New content for Acts 6-10 (#1380, #1389); Store has no verb at Act 6 (#1589).
- **5. Prove it in game: Ian's.** Nothing in either pass was booted; he runs the tests himself.

## What "patched together" means

A piece is tight when all five hold, and each has a check:

1. **No holes.** Every recipe it needs and every recipe that needs it resolves (`check_holes`, `check_foods`).
2. **One job.** Its ledger row names its verb, or it is merged, hidden or cut with `replaced_by` (`check_purpose`,
   rule 1, 2 and 11, `material-roles.md`).
3. **Joined.** Every recipe link to another subsystem is a declared matrix link (`check_matrix` seams, `check_weave`).
4. **Placed.** Its act matches its materials and the act's curve stays smooth (`act_audit --index`, `pacing.py`).
5. **Seen working.** A GameTest or a client look has passed it (BOOT-TEST.md, the "needs a boot" issues).

## Phases

Each phase finishes before the next starts on the same family, but different families can be in different phases.

### 0. Trust the instruments (small, agents)

Re-index the full pack into a scratch folder, run `tools/progression/regen.sh --check`, and make every checker above
exit 0 or report only the backlog this plan names. Place the 10 unplaced mods in the matrix (cyberspace, deep_aether,
displaydelight, fishofthieves, merequester, sauce, starbunclemania, teallib, terramity, tradingpost). Add the checkers
CI doesn't run to `checks.yml`. **Done:** regen is current, `check_matrix` has 0 unplaced mods, CI fails on a new hole.

### 1. Close the holes (medium, agents; one lane per family, at most 4 lanes)

Mechanical, no design calls. `check_holes` to empty (#1388, then #1387, #1386, #1398); the 82 unowned cut-used rows
first, then IE (55), warfare (30 missing items), gear (27), aether (16). Every `hook` row names its issue (file one per
system where none exists). Settle the purpose list: each flagged item, block, mob and structure gets `verb:` or
merge, hide, cut. **Done:** `check_holes` empty, `check_purpose` lists nothing unsettled, 0 hooks without an issue.

### 2. Collapse what repeats (large, agents with batched calls to Ian)

By pillar, rules 1, 2, 3 and 11. In this order, biggest payoff first:

- **Make / Survive: one kitchen** (#1384): Let's Do and the Delights onto Farmer's Delight; then the 206 kitchen
  warnings. About 4,700 rows.
- **Build: decor** (1,732 live): every set whole for every material or cut (consistency rule), variants as Chipped groups.
- **Power: tiers** (#1385): generators, batteries, wires, machine upgrades; one per verb per grid.
- **Materials**: open collisions in `material-roles.md`; rose gold, duratium, source gem (#1391 calls).
- **Store, Move, Fight, Magic** after.

**Done per pillar:** its rows in `rule1-review.md` settled, no open collision in `material-roles.md` for its materials.

### 3. Stitch the seams (medium, agents)

Declare or cut the 158 undeclared seams; join the weave's island (Create: New Age); give every later problem its
roads (#1390); every act tab moves every pillar (#1376 for Acts 4-10). **Done:** `check_matrix` 0 gaps and 0
undeclared seams, `check_weave` no islands, `check_problems` no problem short of its aim from Act 4.

### 4. Fill the back half (large, agents; Ian's calls on bosses)

Acts 6-10 get new content, not moves (#1380): the 29 wired or designed ladder cells, most in Acts 6-10 (the Reaches
#1076 #1081, the Moon #943 #1075, exotics #52 #448, war-engine metals #563 #934, Reach residents #1074, radiation
#938). Pull the Act 2 and 6 valleys and the Act 5 crowd level (#1389). **Done:** `check_ladder` 110 built, `pacing.py`
shows no valley, rows per level fall steadily from Act 0 to 10.

### 5. Prove it in game (ongoing, one game slot)

One act per pass, through `tools/game-slot`: run the act's GameTests, walk its act tab in a client, close the "needs a
boot" issues that pass, file what fails. Ian's own play of the "everything (test)" profile (#1354) feeds this.
**Done:** each act ticked in BOOT-TEST.md.

## How a pass on one family or pillar runs

1. `check_holes --family F`, `check_purpose`, `act_audit --index IDX --family F`: the list of what's loose.
2. Settle every flagged row: keep (with `verb:`), merge, gate, hide or cut, `replaced_by` for the last three.
3. Declare its matrix links; update its ladder cell and `material-roles.md` if a material changed.
4. `regen.sh`, then `build.py --check`; commit with the issue number.
5. Real choices go to `DESIGN-CALLS.md` with the default applied, batched to Ian as question cards.

Ledger files are per family and pillars cross families, so two lanes never take the same family at once.
