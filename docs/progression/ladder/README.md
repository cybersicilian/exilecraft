# The tier ladder

What each pillar gives the player at each act, from Landfall (0) to the four Reaches (10). The matrix
(`../matrix/`) places each subsystem at the act it **first** opens, so a mod that keeps growing (Iron's Spells from Act 1
to 8, Create from 0 to 7) shows only once. The ladder is the other view: one cell per pillar and act, naming the new
verb that act brings to that pillar, the materials that do it (each for its role in `../material-roles.md`), the gate,
and the subsystems that deliver it.

Goal (Ian, 2026-11-30): "flesh out materials and progression in all pillars through all tiers". The ladder is how that
is checked: every cell is filled, every material is used for its role somewhere on the ladder, and no cell is a hole.

- `<pillar>.json`: one file per pillar (`survive`, `settle`, `build`, `make`, `power`, `store`, `move`, `magic`,
  `fight`, `explore`; the matrix's pillars).
- `tools/progression/check_ladder.py` checks them against the matrix and the material-roles table and writes
  `../ladder.md` (do not edit that file). It exits 1 on any problem, so run it before committing a change here.
  `--check` fails when `../ladder.md` is stale.

## Schema

```json
{
  "pillar": "magic",
  "acts": {
    "3": {
      "verb": "Grow focus crystals: refined Resonium in Resonance machines, and Liquid Resonance charges rare ink.",
      "materials": ["resonium", "certus quartz"],
      "gate": "Mossback Engine (Act 3), Resonance Pool and ink",
      "by": ["irons_spellbooks:spells", "ars_nouveau:glyphs"],
      "status": "built",
      "issue": "#368",
      "notes": "optional, short"
    }
  }
}
```

- **acts**: every act from `0` to `10`, each once.
- **verb**: the one new thing a player can do in this pillar at this act: a verb, a trait or a place, never a bigger
  number (README rule 2). One or two sentences.
- **materials**: names from the first column of `../material-roles.md` (any one of a row's comma- or "and"-separated
  names, without its parenthesis, lower case: `bronze`, `verdigris alloy`, `zanite`, `tensium`). Each is used here for
  its role in that table. A cell with no material says so with `[]` and the verb carries it (a place, a boss).
- **gate**: what opens it in plain words (a boss, an Act material or a station). For production, follow [Production and Practice](../README.md#production-and-practice).
- **by**: matrix subsystems (`mod:subsystem`, or a bare mod id with one subsystem) that deliver the verb. Each must be
  in the matrix at this act or earlier.
- **status**:
  - `built`: in the pack and wired (it may still wait on the in-world checks of #632).
  - `wired`: data and configs land it, but a piece of code or art is still owed; `issue` names it.
  - `designed`: decided and written down, not built; `issue` names the work.
  - `hole`: nothing yet; `issue` names the design work. The goal is no holes.
- **issue**: required for `wired`, `designed` and `hole`.
- **also** (optional): a second track in the same pillar and act, such as alchemy beside spells in Magic. A list of
  entries with the same keys (`verb`, `materials`, `gate`, `by`, `status`, `issue`; `gate` optional), checked the same way.
  The cell's own verb stays the pillar's headline for the act.
- **gear** (Fight cells only, required): every material the cell and its `also` entries name, sorted once into
  `climb` (an object: at most one material per climbing type, `head`, `plate`, `handle`), `sidegrades` (a list: same
  tier, another verb) and `parts` (an object: material to reason, for what goes on gear without being a gear
  material; the reason starts `socket`, `trim`, `ingredient`, `upgrade`, `reagent`, `folded` or `not gear`).

## Rules the checker holds

1. Every pillar has all eleven acts, each with a verb, a gate and a status.
2. Every `by` subsystem exists in the matrix and opens at or before the cell's act.
3. Every material name resolves to exactly one row of the role table; two rows that share a name are an error (a
   material has one role).
4. Every material in the role table that is not cut or merged appears in at least one cell, at or after its act: no
   material without a job on the ladder.
5. `designed`, `wired` and `hole` cells name an issue.
6. The gear cap (Ian, 2026-12-11, #2482: "up to 5 materials per act - 3 different sidegrades (at a maximum) and a
   progression of 3 types of materials"): each Fight cell has at most five gear materials, a climb of at most one per
   type (head, plate, handle) and at most three sidegrades. A target, not a hard rule (Ian, 2026-12-12: "You can stay
   over the material limit"): an act over it prints a warning and shows "(over)" in ladder.md, and never fails. A
   material whose verb is not a blow or a guard belongs in its own pillar; nothing is kept by renaming it a part.

The report (`../ladder.md`) shows the grid by status, the gear per act, the materials per act, and each pillar's cells in full.
