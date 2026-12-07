# Ledger pass, 6 Dec 2026 (#1652, #1593, #1093)

Agent defaults made while clearing the ledger's open flags; each can be overturned.

## Recipes ledgered before their reagent's act (#1652)

1. **Sigil of Withdrawal opens at Act 4** with the blaze rod it is made of (was Act 3). A move, not a second road:
   the blaze rod stays an Act 4 reagent.
2. **Goety's echo-shard recipes keep Goety's act (5).** Goety's own brazier makes echo shards (amethyst, sculk sensor,
   grave dust), so the road to the shard is open at Act 5 and the recipes need no move. The echo shard from the Ancient
   City stays Act 6 for everything else (Iron's Cinderous Soulcaller is boss loot, not a recipe; the Echo Bobber and the
   Modular Golems workbench take the brazier road or wait for Act 6).
3. **The rest are recipe edits, not ledger moves.** Frontlights, the End Fluid Cannon (shulker shell, Act 8), the Scorched
   Pasture seeds, the Immersive Armors robe look and the Pearl Bobber are not rows of their own: the ledger places their
   glob rows. Each takes a reagent of its own act through a `recipe_edits` entry in `pacing.json` once the pack index can
   name the recipes (needs `regen.sh` with the index), or a data pack override by the recipe lane.

## Act audit flags (#1093)

1. **Second sweep, `material-acts-2` (pacing.json).** About 65 crafted rows the first sweep left (smokers, bullet boxes,
   hanging signs, AE2 add-on parts, Immersive Engineering slopes and windows, Tide's fishing hook and lines, Chemlib
   dusts, and the like) move to the act of their latest ingredient. Moving a row is a soft placement: nothing is locked,
   the game already held the craft back; the curve counts it where it opens.
2. **Left on purpose: obtained from the world, loot or a boss.** The audit follows the cheapest recipe, which is not the
   only road to these: the sculk family (sculk, catalyst, sensor, shrieker, vein), amethyst cluster and budding amethyst,
   mangrove propagule, sunflower, nether star, glow goop, golden amber, icestone, the Legendary Monsters eyes and soul
   candle, Tide's baits, jelly torch and enchanted pocket watch, gelatinous slime drop. Their ledger act is the earliest
   road in. The audit has no skip list; adding one with a reason per row is a check-tools change (new issue).
3. **Left as wrong recipes, for the recipe lane (the #1093 list):** `tfmg:factory_floor` (1 to 9), the Apotheosis tables,
   sigils, gem case and god-fused pearl, `apothic_enchanting:raven_enchanting_table`, `pantographsandwires:pencil`,
   `chemlib:sodium_chloride_dust`, `horseman:copper_horn`, `tconstruct:tinkers_chest`, `quark:ender_watcher` and
   `redstone_randomizer`, `dndesires:*_asphalt`, `cgs:nail_steel` and `round_gatling_piercing`,
   `superbwarfare:defuser`, `botania` and `ore_map`/`travellers_wings` (hook rows). Each takes a reagent of its own act in
   a data pack override, or its ledger act is raised once the recipe is settled.
