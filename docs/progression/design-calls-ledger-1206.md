# Ledger pass, 6 Dec 2026 (#1652, #1593, #1093)

Agent defaults made while clearing the ledger's open flags; each can be overturned.

## Recipes ledgered before their reagent's act (#1652)

1. **Sigil of Withdrawal opens at Act 4** with the blaze rod it is made of (was Act 3). A move, not a second road:
   the blaze rod stays an Act 4 reagent.
2. **Goety's echo-shard recipes keep Goety's act (5).** Goety's own brazier makes echo shards (amethyst, a goat horn,
   grave dust; Call 17), so the echo shard's row is Act 5 and the recipes need no move. Iron's Cinderous Soulcaller is
   Act 5 boss loot. The Echo Bobber gets a row of its own at Act 5 (it was under `tide:*_bobber` at Act 0).
3. **The rest, settled (agent defaults, 2026-12-06):**
   - **Design n' Decor's frontlights take any luminant.** A data pack override of the eight `*_frontlight` recipes puts
     `#exile_core:luminants` (glow ink, Act 1; phosphorus, Act 2) in the slot that took glowstone, prismarine or a
     blaze rod; prismarine and the rod stay as alternatives. This is Call 13 carried to the one light Core's role could
     not reach (a mixed slot). A `dndecor:*_frontlight` row places the copper and andesite ones at Act 1; the metal rows
     after it still win where the metal opens later (gold 2, netherite 5).
   - **The End Fluid Cannon opens at Act 8** with its shulker shell (row of its own; the survey's call: fix its act, not
     the shell).
   - **The Pearl Bobber opens at Act 1** with its ender pearl (row of its own).
   - **The Scorched Pasture seeds and the Immersive Armors robe look need nothing:** the fire-reagent role (Call 14)
     already reaches them, so fire essence (Act 3) stands in for blaze powder; the seeds' row is Act 3, and the look
     template's row already says each look opens at its materials' act.
   - **Left open: the Golem Workbench** ([#2513](https://github.com/cybersicilian/exilecraft/issues/2513)). Its echo
     shards are not what holds it back: the full bench also takes the Golem Slicing Axe (Act 6), while the golems are
     made at it from Act 1. Which bench assembles golems decides the fix.
4. **The check.** `act_audit.py --check` (run by `pacing.py check --index`, so by `regen.sh --check`) fails on a row
   ledgered before its materials' act, now including ids placed only by a glob row (`--globs`), unless it is in
   `tools/progression/early_rows_known.tsv`: the 781 findings standing when the check came in, whose sweep is
   [#2512](https://github.com/cybersicilian/exilecraft/issues/2512).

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
3. **The wrong-recipe list, settled (#1093, 10 Dec 2026).** Where the late reagent is incidental, the recipe takes one
   of the row's own act by data pack override: the Tinkers' chest takes copper ingots for the lapis, the gem case a
   wooden chest and polished deepslate for the ender chest and basalt, the factory floor cast iron for the aluminium,
   and the defuser iron for the steel (so it comes with the claymore at Act 3). Where the late reagent is the thing's
   point, the row rises: the reforging table to Act 6 (arcane sands, the epic material, for rerolls up to mythic); the
   augmenting table, the Sigil of Enhancement and the God-Fused Pearl to Act 9 (the godforged pearl, mythic); the ender
   watcher to Act 4 (an eye of ender); the redstone randomizer to Act 3 (prismarine crystals); the copper horn to Act 3
   (the goat horn it is built on); and the steel nail and piercing gatling round to Act 4 (steel), split from `cgs:*`.
   ChemLib's salt is mined and pan-dried at Act 0, which its gate now says. The simple reforging table, raven table,
   pencil and asphalt had settled already. The hook rows (`ore_map`, `travellers_wings`) still wait on their hooks.

## Early-rows sweep, 7 Dec 2026 (#2512)

`early_rows_known.tsv` went from 781 findings to 51, each now with its reason (a sixth column that
`act_audit.py --write-known` keeps).

1. **Glob rows say what the game does.** If every id a glob row places needs a later act, the row is raised (notes
   "raised: its materials open at Act N (#2512)"). Examples: Macaw's concrete, red sandstone and Act 1 wood roofs, the
   Handcrafted wood trims, Garnished's nut sacks, Quark's mud and crop sacks. If only some ids need a later act, a
   narrower row goes right below the glob (notes "Split from GLOB"). That row is a wood or material prefix where a
   whole prefix shares the act (`handcrafted:spruce_*`), otherwise the exact id (Create's wood windows, Friends & Foes'
   beehives, Tide's bobbers, AE2's paint balls as `ae2:*paint_ball`). In the vanilla family only oak and birch are Act
   0 woods. Spruce, acacia, bamboo, cherry, dark oak, jungle and mangrove are Act 1, and crimson and warped are Act 4,
   so most of the 690 glob ids were furniture and trim made from the Act 1 woods.
2. **The second sweep's move is applied.** `material-acts-2` had never been applied. `pacing.py apply` now moves its
   65 rows, and `material-acts-3` takes the one row that a moved row held back again (the bulk item cell).
3. **Felled wood is a world source** in the audit (`felled` joins the words that mark one). The Mystical Agriculture
   wood-essence and Twilight giant-log recipes no longer flag the vanilla logs and saplings.
4. **The audit follows build.py's rule for hidden ids.** A later cut, hide or merge glob beats an earlier row, so an id
   under one is gone (Design n' Decor's dye-depot velvets, Create Casing's creative and chorium parts). The audit had
   priced them as live.
5. **Left on purpose (the 51):** world, loot and boss sources (the list in Act audit flags 2, plus the slime-island
   enderbark roots, Starfall sky stone, Denizen totems, Nether nylium and stems, coloured archwood saplings). The two
   hook rows wait on their hooks. The wrong-recipe list (Act audit flags 3, Apotheosis and the rest) stays with #1093's
   recipe lane, and its rows rise when those recipes are settled.
