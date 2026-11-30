# Moved from HANDOFF.md Current state (2026-11-30)

Moved verbatim to keep HANDOFF.md under its 60 KB limit.

**Detail:** each entry's full text as of the third trim is in [docs/handoff/pack-state/06-moved-from-handoffmd-current-state-2026-11-29-third-pass.md](docs/handoff/pack-state/06-moved-from-handoffmd-current-state-2026-11-29-third-pass.md); earlier detail in [docs/handoff/pack-state.md](docs/handoff/pack-state.md) and [the 2026-11-29 snapshot](docs/handoff/current-state-2026-11-29.md). The 29 Nov 13:41 recovery left safety refs `refs/rescue/tree-20261129` and tag `rescue/stash-20261129-1341`.
- Mod waves 1129d and 1129f (2026-11-29, Ian's lists): what came in, what was left out and why are in [1129d](docs/progression/design-calls-mod-wave-1129d.md) and [1129f](docs/progression/design-calls-mod-wave-1129f.md), with their generators in `tools/progression/generators/_waves/`. Open: 1129d's checks on #632, Biomancy into SCP [#757](https://github.com/cybersicilian/friendsgiving-mc-27/issues/757), 1129f's checks [#895](https://github.com/cybersicilian/friendsgiving-mc-27/issues/895), Async on trial [#896](https://github.com/cybersicilian/friendsgiving-mc-27/issues/896), the name tag port [#897](https://github.com/cybersicilian/friendsgiving-mc-27/issues/897).
- The orchard (2026-11-29, Ian: "fruit trees / grafting are a want"): Fruits Delight added; grafting (scion leaves + Dynamic Trees seed + straw, Farming 10) is the way to a fruit tree. `fit_fruits_delight.py`; DESIGN-CALLS "fruit trees and grafting"; boot #632. #696 done: picking pays Farming XP (`"use"` entries in `exile/skill_xp`), a graft needs Farming 10 at the workbench and trains Farming (new Core table `exile/recipe_skills`, `RecipeSkills`), one cranberry (Expanded Delight's), and every Fruits Delight plant row has a climate band for #21. Ledger levels stay descriptive pack-wide: Ian's call, #803.

Pack 0.2.0 test build (2026-11-29, `main` 172be5fd): a ready-to-play instance at `~/Documents/Projects/fg27-build/instances/fg27-0.2.0`, launcher profile "Friendsgiving 2027 · 0.2.0 test"; how to rebuild it is in [detail](docs/handoff/pack-state/08-moved-from-handoffmd-current-state-2026-11-29-fourth-pass.md). Ian's playtest is the check, then #632.

- Townsfolk family life (#674, 2026-11-29, MCA Reborn as the design reference). Legends `talk/` is a sneak-use talk parchment whose options are data. Legends `family/` covers marriage by any `#exile_legends:proposal_rings` ring, household pregnancy (PG: nothing happens to anyone's body), births through Commons `Settlement.bear`, coming of age, and a family tree that outlives death. Commons children don't work or stand guard and share a room. The unit tests pass. The in-game look waits for the single boot #632, and follow-ups are #682.
**Issue clean-up (2026-11-29 evening).** Every open issue was classified against origin/main. Close to 200 were closed with evidence. In-game checks moved to the 0.2.0 playtest checklist #672 and boot-only checks to #632; their GameTest runs are listed there too.

Twelve agent lanes worked the rest and all of their commits are on `main`. New problems the lanes found are issues #730, #742-#743, #750-#756 and #760-#783. Partial issues stay open with a comment saying what is left. Lane `pack-manifest-main` (#631, #108, #637, #120 slice) is based on local main and lands only after local main is pushed.

Ian's calls, recorded on each issue:
- #451 and #274: agents settle the rows by the design rules.
- #657: Autumnity is the turkey dish and Hybrid Birds the turkey mob.
- #503: all twelve microbiomes.
- #522: all five specimens join Exile: SCP.
- #273: closed, rectangles only.
- #17: stays parked.
- #547: the perk trees wait for his review of perk-trees-30.md.

Next wave: run the lane brief again on what is still open, smallest first, after the usage window resets (2026-12-01 21:00 MST). Things to know first:
- Regenerate outputs with `build.py --index <dir>`, where the index comes from `tools/progression/index_pack.sh <dir> <run>` and `<run>/client/mods` points at the 0.2.0 instance's mods. pack-run lacks three jars (#537).
- Never use `git stash` in a lane: the stash list is shared across worktrees.
