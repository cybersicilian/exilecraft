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
