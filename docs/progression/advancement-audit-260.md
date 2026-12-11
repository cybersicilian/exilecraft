# Act advancement audit (#260), 2026-12-10

The former Leads chapters are advancement tabs. The current act table has Acts 0–10: the four Reaches and Dark Realm share Act 10, not a separate Act 11. Each next root implicitly requires the previous root and all its required nodes; it is not opened by a single last node. `walk.py` passes its simulated progression, but that does not prove content can be obtained or that optional branches are optional.

## Transitions and side verbs

| Act | Tab | Transition evidence and examples of verbs |
| --- | --- | --- |
| 0 | landfall | `turning` places a water wheel and millstone; all required nodes open Act 1. |
| 1 | tolling_ring | `ring_falls` kills the Tolling Ring; press, brass, pipes and other required nodes also gate Act 2. |
| 2 | shards_and_steam | `matriarch` kills the Splinter Matriarch; steam, mechanical arm and other required nodes gate Act 3. Boss node is conditional on the Splinter Core item existing. |
| 3 | first_spark | `mossback` kills the Mossback Engine; `spark`, `wiring`, `drawers` and `drawer_controller` cover electricity and storage but are required. Boss node is conditional on the Gearwork Heart existing. |
| 4 | foundry_keeper | `keeper` kills the Keeper; `packager` and `frogport` cover logistics and are required. Undergarden nodes are also required after the Keeper. |
| 5 | slag_regent | Both `regent` and `orrery` kills are required; rails and timetable are required. |
| 6 | warden | `warden_falls` kills the Warden; core sampling, bucket wheel and Aether nodes also gate Act 7. |
| 7 | wither | `wither_falls` kills the Wither; AE2 materials and processors, laser and diesel nodes also gate Act 8. |
| 8 | ender_dragon | `dragon_falls` kills the dragon; AE2 `network`, `storage_bus`, `autocraft` and other nodes also gate Act 9. |
| 9 | above_the_sky | The three war-engine kills are required, conditional on their core items. No Selenarch or Lodestar node exists, although the current act table names its Lodestar as Act 10's opener. |
| 10 | hollow_star | The Hollow Star kill exists and is conditional on its spawn egg; Reach-specific nodes remain missing. There is no next act. |

The older plot says branches never block the spine, but current tabs explicitly mark many side verbs required and the boss nodes often depend on them. Changing that policy across all tabs needs reconciliation with the later advancement design and #260; this audit does not silently alter progression. Several criteria record ownership or placement as a proxy for a verb, rather than demonstrating operation (for example first electricity and drawer storage). The walk awards criteria synthetically and cannot verify those interactions.

## Gap markers

- Act 5 `settle`: the Commons `rail_town` node records two stations, not evidence that two towns are actually linked.
- Act 7 `survive` and `settle`: beacon and essence seeds are placed in Act 8, after the Wither supplies the Nether Star.
- Act 8 `magic`: Ender Source Jar is in Act 9, after the End opens.
- Act 10 `required`: per-Reach entry, hazard, exotic, resident and focus nodes wait on the undecided Reach redraft [#2286](https://github.com/cybersicilian/exilecraft/issues/2286) and implementation [#1408](https://github.com/cybersicilian/exilecraft/issues/1408).

The conditional boss nodes are skipped if their item is absent, so the walk can pass while a boss is unavailable. The Act 9 opener discrepancy and optional-branch policy remain part of [#260](https://github.com/cybersicilian/exilecraft/issues/260); do not close it on this audit alone.

The ID checker has two act warnings: `ender_dragon/bulk_cell` names an Act 9 bulk item cell in Act 8, and `landfall/ride` names an Act 3 copper horn in Act 0. Their ledger timing and recipes need reconciliation under #260; neither is an invalid ID.
