# Design calls: pressing goods (2026-12-11)

Ian, 2026-12-11: "make it so making 'blocks' of things (compressed goods) has a technological / automation challenge
to solve in it."

1. **One verb: press.** Every compressed block (a uniform 2x2 or 3x3 grid of one item that unpacks back by hand, or
   sits in `#c:storage_blocks`) is made by a Mechanical Press over a Basin (`create:compacting`), never in a grid.
   Unpacking by hand stays. Found from the content index, not by hand: `tools/progression/pressing.py`, rules in
   `tools/progression/pressing.json`, the full table in `pressing.md`. 263 blocks pressed; 452 grid recipes off
   (188 of them belong to blocks the ledger already cuts, merges or hides, which get no press recipe).
2. **Tuned by what it packs (skeuomorphic, verbs not numbers).** Cold: crops, food, hides, scales, coins, fibre.
   Wet: powders and gels, with 100 mB of water in the basin as a binder. Hot: ingots and raw ore on a lit blaze
   burner. Superheated: gems, crystals and magic stock on a blaze cake (Act 4). Coal, charcoal and coke stay cold
   because the burner is made from a coal block.
3. **Loop fixed.** Create's press took an iron block; its head is now three iron ingots
   (`data/create/recipe/crafting/kinetics/mechanical_press.json`).
4. **Pinned by hand.** Lapis is wet (a soft pigment stone used at Act 3); Ars' source gem block is hot (Ars uses it at
   Act 3, before blaze cakes); amethyst beetroot, sourceberries and Ice and Fire's amethyst and bronze scales are cold
   (their names matched a gem or metal rule). Not goods, left as grids: D&D lamps, maple leaves, aerial bombs, the
   safety net, the burlap block, chocolate bricks, the vanilla quartz block and a few more (`not_goods`).
5. **Compacting stays consistent.** Compacting drawers and the backpack compacting upgrade read crafting recipes, so
   with the grids gone they stop making these blocks (nuggets to ingots still compacts). No config change.
6. **Left open:** ledger rows (station, act), a boot check and a fresh index: #3229.

Agent default; Ian can swap the design (one plain cold press for everything, or a new Exile machine with a pressure
dial) by changing `pressing.json` or asking.
