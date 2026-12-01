# Tightening the content (plan, 2026-12-01)

Ian, 2026-12-01: "now we need to start tightening content ... a plan of what content is in, and how we need to go
through and patch it all together." This is that plan. The ledger (`ledger/*.csv`) stays the source of truth and the
rules in [README.md](README.md) § "Rules every family follows" are the bar; this file only orders the work and says
what proves each phase done. Umbrella issue: [#1403](https://github.com/cybersicilian/exilecraft/issues/1403).

## What is in (measured 2026-12-01 on main, content index of 30 Nov 23:39)

| Measure | Count | Source |
| --- | --- | --- |
| Ledger rows | 22,915 in 38 families | `ledger/*.csv` |
| Live rows (not cut, merged or hidden) | 14,285 | same |
| Cut / hidden / merged | 5,442 / 2,346 / 842 | same |
| `hook` rows (wait on our code) | 546, of which 287 name no issue | same |
| Mods in the matrix | 239, 478 subsystems, 1,445 links; 10 mods unplaced | `check_matrix.py` |
| Undeclared seams (recipes join two subsystems, no link says so) | 158 | `check_matrix.py` |
| Ladder cells (10 pillars x 11 acts) | 110: 81 built, 8 wired, 21 designed | `check_ladder.py` |
| Holes (recipes using cut or missing items, empty tags) | about 250 findings | `check_holes.py` |
| Content with no purpose | 157 items, 173 block leads, 27 mobs, 186 scenery structures | `check_purpose.py` |
| Kitchen warnings | 206 | `check_foods.py --warnings` |
| Open issues | 430; 101 marked "needs a boot" | GitHub |

Biggest families by live rows: Let's Do 2,051, food 1,819, decor 1,732, create-core 735, vanilla 803, nature 780,
gear 631, fauna 541, bosses 550, late-tech 513. Kitchen and decor alone are about half the live pack.

Rows per act after the pacing overlay (`pacing.py`):

| Act | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Rows | 1300 | 1229 | 1046 | 1038 | 842 | 702 | 310 | 403 | 496 | 333 | 137 |
| Rows per skill level | 325 | 246 | 209 | 148 | 105 | 88 | 39 | 45 | 50 | 33 | 5 (valley) |

The shape: the front half is crowded and mostly made of other mods' content; the back half (Acts 6-10) is thin, and
most of its unbuilt ladder cells are ours to make (the Reaches, the Moon, the war-engine metals, the exotics).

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
