# Wave 2: cross-family requests, rulings and holes

All 15 families finished their first pass (7,408 rows, 27,514 of 27,535 ids). Wave 2 closes the seams between them.
Same partition rules as BRIEF.md: write only your own files, no git commands.

1. **Requests to you.** `docs/progression/requests-wave1.txt` has every family's "Requests to other families" section.
   Do every request addressed to your family that you haven't already done, inside your partition. If you decline
   one, say why in your notes.
2. **Holes in your namespaces.** Run `python3 tools/progression/check_holes.py --family <FAMILY>` (first-pass output
   in `holes-wave1.txt`). It lists recipes in your namespaces that make a cut item (`cut-made`: disable them),
   need a cut item (`cut-used`: rewrite the input or disable the recipe), name an empty tag (`empty-tag`) or a
   missing item (`missing-item`). Get it to zero, or explain each line left in your notes. Rule 9 holds: nothing the
   player needs may become uncraftable.
3. **Rulings** (the coordinator's calls on conflicts between families; apply the ones that touch you):
   - R1 Oil. One crude oil: Oritech's (Act 7, finite wells). TFMG's oil chain stays cut. create-power checks Oritech's
     refinery recipes in the index: if Oritech refines crude into the fuels Diesel Generators' engines burn, Oritech's
     refinery is the one refinery and Diesel's distillation stays cut; otherwise Diesel's distillation comes back and
     takes Oritech's crude. Either way Diesel's crude oil merges into Oritech's (not TFMG's, which is cut), Diesel's
     fuels are un-merged from TFMG's, and asphalt is Diesel's. late-tech makes no second refinery or fuel line.
   - R2 Trains are Act 5. create-core regates Create's train parts (casing, track, station, bogeys, controls) with an
     Act 5 material; vehicles keeps Steam 'n' Rails at 5.
   - R3 The AE2 controller keeps the Nether Star (storage). Witherite becomes gear's Withering modifier; bosses makes no
     AE2 change.
   - R4 One rope: Supplementaries'. food hides `farmersdelight:rope` (merge, replaced_by `supplementaries:rope`).
   - R5 One set of wooden sails: Create: Things and Misc's (create-core fixed them). decor cuts Create Wooden Sails' set.
   - R6 create-core hides `create:copycat_step` and `create:copycat_panel` (FramedBlocks covers them).
   - R7 create-core cuts `create:experience_nugget` and `create:experience_block`; Liquid Resonance replaces them.
   - R8 The vanilla stonecutter stays as the masonry tool until Core's masonry table lands (#20): a `hook` row.
   - R9 Materials no mod registers yet. Frontier already has `exile_frontier:scorchsteel_ingot`,
     `bellbronze_ingot`, `bell_shard`, `tuned_core` and `keepers_crucible`: materials tags the two ingots
     (`c:ingots/scorchsteel`, `c:ingots/bellbronze`). For Resonium (dust/salts, Act 3), Starglass (Act 1) and Shardglass
     (Act 2), materials writes their tags with the planned Core id (`exile_core:resonium_salts`, `exile_core:starglass`,
     `exile_core:shardglass`, each `required: false`) plus one stand-in item that exists today at that act, records the
     stand-in as a `hook` row ("remove when Core registers it"), and lists the stand-ins in its notes. Tin: no tin ore
     exists in any jar, so materials adds an interim tin source (a recipe in a namespace it owns, at Act 1) and a hook for
     the real ore (world generation, #7), so bronze and Act 3 are reachable.
   - R10 Liquid Resonance: magic tags Create: Enchantment Industry's fluid (or whatever is Liquid Resonance) into the
     `c:experience` fluid tag and makes it placeable, so AE2's transforms (storage) work.
   - R11 Bread from dough beside the Act 0 three-wheat bread stays as is for now (a design call for Ian).
   - R12 gear writes the last 21 vanilla rows (trims, horse armor) and adds `tconstruct:dagger` to `#c:tools/knife`
     (this tag is gear's).
4. **Hooks become GitHub issues** (the coordinator files them). Make sure each hook in your notes starts with a short
   title line, then what, why, where, done when.
5. **Your generator**: if you used a script, save its final version under `tools/progression/generators/<FAMILY>/`
   (the shared scratch copies collided).

Finish with: `build.py --check --coverage <FAMILY>` clean, `check_holes.py --family <FAMILY>` at zero or explained,
`check_datapacks.py` OK. Report back in under 250 words: what you changed, what's left, any new design call.
