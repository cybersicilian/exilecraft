# Storage (stockpiles, crates, holders, seed library)

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[holders.md](../holders.md), [progression/families/storage.md](../progression/families/storage.md) (the modded storage
mods) and the design doc's "Storage" and "Inventory" sections; the roadmap rows are `docs/progression/plan-100.csv`
(Kind=System, Item "Storage (stockpiles, crates, holders, seed library)").

## What the system is

Blocks take floor space: chests, barrels, shulkers and placed packs hold items only (`storage/ItemsOnly`, the
`mixin/storage` set), and blocks go in a **stockpile**, a patch of ground roped off with stick posts and cordage
(`StockpileStake`, `Ropes`, `StockpilePile`, the tally board), or later in a drawer or a Resonium cell. Around that sit
the hand-scale stores: crates of every pack wood, baskets, the hide sack, the bound chest, jars and the crock (each with
a tray board, `BoxTray`), gear racks and bench shelves, the parts pouch, pack animals, and the town storehouse multiblock.
Everything that crafts reads nearby storage (`storage/nearby`), haulers move goods between them (Exile Command).
**Holders** fold one kind of thing into one item that keeps every item whole (seed packet, bee box, creel, brew
bandolier, critter jar, specimen tray, letter bundle; `holder/`), pinned seed packets replant fields, and the **seed
library** keeps every seed line in one cabinet (Exile Genomics `library/`). Above that: backpacks as the inventory
growth, Storage Drawers at Act 3, AE2 at Act 7 (families/storage.md).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Built and landed: items-only containers, stockpiles and roping, crates/baskets/sack/bound chest with trays, gear racks, parts pouch, pack animals, nearby storage and the listening shelf, storehouse, haulers (#76, #167, #556, #1862, #2338, #2447, #2568, #2809 closed) | Done in code, compiled in the 10 Dec jars |
| 2 | Holders: seven holders, belt, pins, crafting from holders, worn-pack folding (#2684-#2687, #2712-#2715, #2930 closed) | Done in code, compiled in the 10 Dec jars |
| 3 | Seed library built and compile-consistent | Landed 9e92b3d6 (2026-12-11); read-checked and given `SeedLibraryGameTest` 2026-12-11. Compile, test and play: #3332 (Ian's build) |
| 4 | The modded storage hooks of families/storage.md (Resonium cell holds blocks, drawers as stockpiles, chests refuse blocks, the backpack as inventory, CraftGrid grids, feeding and smoking rules, Starfall craters, P2P attunement, shared patterns, no fluix researcher) | Done in code (#950, #951, #953, #96, #2490, #2575; `P2PAttunementMixin`; `acquirable_job_site` replaced). Hook 9, the accessory pool's growth, sits with docs/accessories.md |
| 5 | Wired into the Ledger: the core route's "Set up a stockpile" (Landfall `keep`), the bandolier and specimen tray nodes, and nodes for the seed packet, seed library, creel and critter jar | Done 2026-12-11 (Fields `packet`, `seed_library`; Fishing `creel`; Critters `critter_jar`). Uncompiled data |
| 6 | The storage GameTests pass in one run (list below) | Waits on Ian's build; the 9 Dec run's failures are tracked in #2916 |
| 7 | Seen in play: ropes sag, slates readable day and night, piles fill bottom first; the holder client list (bandolier, creel, jar, tray, belt) | Waits on Ian's play checks, #2489 and #3091 |
| 8 | How-to shown: Ponder scenes for the storage cards; single-kind inventory slots from perks; a profile of a busy storehouse | Antigravity lane: #3239, #265, #3333 |
| 9 | Ian's calls settled: the cellar courier refilling a started ferment (A items, B items and fluid, C no) | Waits on Ian, #2739 |
| 10 | Docs current: this page, holders.md, families/storage.md | Done 2026-12-11 |

Sprites: the holder sprites are drawn (#2685 closed); the seed library's block texture is a drawn stand-in.

## GameTests to run (outcome 6)

- `:exile-core`: `storage/StockpileGameTest`, `CrateGameTest`, `CreateStoresGameTest`, `GearRackGameTest`,
  `AmmoStoreGameTest`, `PackAnimalGameTest`, `nearby/ListeningShelfGameTest`, `pouch/PouchGameTest`,
  `multiblock/storehouse/StorehouseGameTest`, `holder/HolderGameTest`, `compat/EveryCompDrawersGameTest`,
  `compat/CuriosAccessoryGameTest`, `compat/pack` `PackRulesGameTest`, `compat/ae2/Ae2BeamGameTest` (`-PwithAe2`).
- `:exile-genomics`: `gametest/SeedPacketGameTest`, `library/SeedLibraryGameTest`.
- `:exile-command`: `role/CrateHaulGameTest`.
- Unit: `libs/exile-rules` `StorageRulesTest`.

## Percent

72% before 2026-12-11 (plan-100.csv). 74% after the lane: the Ledger nodes and the seed library test close the agent
work. The rest is Ian's build and play (outcomes 3, 6, 7: about 20%), the Antigravity rows (outcome 8) and one call
(outcome 9).
