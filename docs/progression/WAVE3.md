# Wave 3: consolidation (Ian, 2026-11-29)

Ian: "We need to clean up unnecessary items and craft chains, and consolidate if there are similar items that will
accomplish the same purpose."

`python3 tools/progression/consolidate.py` writes `docs/progression/consolidate/<family>.md` with three candidate lists
(candidates, not verdicts). Each family works its own file, judging every line and also looking beyond the script:

- **lookalikes**: the same name or the same material tag (`c:ingots/steel`, `c:plates/zinc`) in two or more mods. If
  the two do the same job, keep one and merge the others into it (`merge` row with `replaced_by`). Disable the
  recipes that make the loser. Retarget recipes that use the loser to the survivor's tag or id. Make a loot, block-drop
  or 1:1 conversion recipe give the survivor where old worlds or structures still hold the loser. Things that look
  alike but do different jobs (TFMG's structural concrete against vanilla's decor) stay, with a note.
- **deadends**: intermediates nothing uses. Cut them and the recipes that make them, or give them their missing use
  if the design wants one.
- **chains**: a step made by one recipe and used by one recipe. Fold it into the next recipe when the step adds no
  verb (no new machine, skill or place). Keep it when the step is the point (a Create sequenced assembly, a machine's
  own product).
- **beyond the script**: whole craft chains in your mods that do a job another chain already does at the same act,
  items that duplicate a pack system (a second wrench, a second meter, a second guide book), and recipe families that
  have two routes to the same output at the same act. One way per job per act (rule 1).

Who survives, in this order: vanilla; then the mod that owns that job in the design (whats-in-the-pack.md niches,
e.g. Create for kinetics, FramedBlocks for copying a look, Chipped for chisel variants, Handcrafted for furniture,
ChemLib for elements, Tinkers for metals the smeltery makes); then the one with the fuller family (logical
completion); then the one in more recipes. A family only writes rows and data for its own namespaces. To merge
another family's item into yours, write it as a request in your notes. I reconcile requests and check for merge
cycles at the end.

Chipped exact copies of vanilla or other blocks (same name, same look, e.g. `chipped:polished_basalt`) are hidden,
with the original as replaced_by.

Checks as before: `build.py --check --coverage <FAMILY>`, `check_holes.py --family <FAMILY>`,
`datapacks/tools/check_datapacks.py`. Re-run `consolidate.py` and leave every line handled or explained (merged, cut,
folded, or "kept: different job, because...").
