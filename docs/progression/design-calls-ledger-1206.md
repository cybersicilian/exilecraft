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
3. **Left as wrong recipes, for the recipe lane (the #1093 list):** `tfmg:factory_floor` (1 to 9), the Apotheosis tables,
   sigils, gem case and god-fused pearl, `apothic_enchanting:raven_enchanting_table`, `pantographsandwires:pencil`,
   `chemlib:sodium_chloride_dust`, `horseman:copper_horn`, `tconstruct:tinkers_chest`, `quark:ender_watcher` and
   `redstone_randomizer`, `dndesires:*_asphalt`, `cgs:nail_steel` and `round_gatling_piercing`,
   `superbwarfare:defuser`, `botania` and `ore_map`/`travellers_wings` (hook rows). Each takes a reagent of its own act in
   a data pack override, or its ledger act is raised once the recipe is settled.
