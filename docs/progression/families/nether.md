# nether: Eternal Nether

Ian asked for Bygone Nether on 2026-11-29. It has no NeoForge 1.21.1 build. Eternal Nether 21.1.3 (MIT) is its
continuation and carries the mobs and three of the structures on. Bygone's reworked fortress (Bygone Fortress Plus)
has no build either, so it intersects YUNG's Better Nether Fortresses (Ian, 2026-11-29): YUNG's keeps the layout, and
Bygone's Wither Skeleton Knights (weight 4) and Wex (3) join its monster pool, with wither skeletons thinned from 8 to
5. The generator writes `data/betterfortresses/worldgen/structure/fortress.json` when its index holds YUNG's jar.

Generator: `tools/progression/generators/nether/gen_nether.py INDEX_DIR`. Ledger: `ledger/nether.csv`. Matrix:
`matrix/nether.json`.

- **Act 4**, with the Nether behind the Foundry Keeper. The Catacombs (soul sand valleys) hold Wither Skeleton Knights
  on withered horses, Wex, Wraithers, Corpors and Piglin Prisoners to free. Piglin Manors (crimson forests) hold
  Piglin Hunters. The Citadel (warped forests, Act 5) holds the warped endermen.
- **Spacing:** the mod spaces each structure 12 chunks apart. Here the Catacombs and Manors are 28 (separation 10) and
  the Citadel 32 (12), so they don't crowd Incendium, Amplified Nether and YUNG's fortresses.
- **Open (#647):** the fortress pool in game: knights on horses inside YUNG's corridors may need a lower weight.
- **Cut:** the Cutlass and the Gilded Netherite Shield (rule 6). The two chests lose their vanilla diamond gear and the
  golden sword, and diamonds become silver coins.
- **Kept:** the withered blackstone and warped nether brick sets (masonry table), soul stone, withered bone (Nether
  bone meal), the netherite bell (decor, never a source of netherite), the warped ender pearl and the music disc.
- **Open (#647):** two warped endermen, this mod's in the Citadel and Enderman Overhaul's in the warped forest. If they
  read as one mob twice, cut this one from the Citadel's pool. Also look at the structures beside Incendium's.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- **Cobbled blackstone twice.** Eternal Nether makes blackstone drop a cobbled form (its override of
  `minecraft:blocks/blackstone`) and Stoneworks cuts its own cobbled blackstone with stairs, slabs, walls and a
  Chipped group. The same block; Stoneworks' is the one to keep. Not applied here: the drop and two tags are in the
  `minecraft` namespace, the vanilla family's. The files are prepared (pass report).
