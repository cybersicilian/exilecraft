# World re-entry memory in .8

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) covers both Compact and Standard (Normal). Cleanup runs on the corresponding NeoForge events in both profiles. It leaves the heap limit, graphics, simulation and collection schedule unchanged.

## What can keep a world alive

* On logout the HUD, hints and sky drop their player or level, the Ledger drops its previous screen, and Applied Energistics stops queued pattern work and releases its terminal. The terminal and sketch also release their owners on completion. A player can reach its client level and connection.
* On client level unload the atlas drops the player and result of the last minimap lookup. Jar, specimen case, specimen glass and wanted poster renderers clear both the level and the entities created in it. A cached entity itself points back to the world. The handlers check the departing level so an integrated server unload or a different dimension cannot erase the current cache.
* On server stop the six recipe indexes (quern, stock, dressing, machine results, hand patterns and settlement crafts) release the previous manager and derived results. Progress triggers release the advancement manager. Survey readings drop registries, deposits and crater lookups. CC tab initialization releases its server identity. Optional integrations stay lazy.

## Measurement boundary

The .7 local runs below record the first and second 60-second visits in a single process. Physical footprint is in decimal GB. Heap figures are median used MiB after collections during play. The two profiles have different settings and should each be compared with their own matched rerun.

| .7 run | Physical GB | Heap MiB | GC samples | Full collections during play |
| --- | ---: | ---: | ---: | ---: |
| 7-compact-near-six, 6 GiB heap, flat, distances 6/5 | 11.645 → 11.582 | 4267.7 → 4895.6 | 12 → 15 | 0 → 0 |
| 7-standard-route | 25.689 → 25.653 | 5730.1 → 6059.7 | 23 → 21 | 0 → 0 |

The Standard exit full collections ended at 5170 and 5535 MiB. Compact had no full collection on either exit. The Compact process high water was 11,682,752,304 bytes against the 6,000,000,000 byte target. This control used a larger heap after the 4 GiB failures documented in [world load](world-load-heap.md). Collection timing, newly warmed caches and remaining live data can all affect these numbers. There are no retained-size or object-path measurements for these roots.

## Checks

Run `bash tools/perf/check-reentry.sh "/path/to/.minecraft"` with Java 21, the managed AE2 jar and existing local mod build dependencies. The offline test isolates compiled cleanup methods with identity tokens, exercises two visits and duplicate cleanup, and checks foreign level, server identity and side guards. It does not start Minecraft or verify actual event dispatch.

For acceptance repeat each [matched route](play-measurements.md) with the same build inputs, heap, world, view, route and focus rules. Check the minimap, HUD, recipe results, posters, jars and specimens after a dimension switch and re-entry. Leave during pattern encoding and verify no delayed clicks. Include an ordinary 4 GiB Compact retry. Compare menu, join peaks, active play, exit and post-collection figures separately. Use a separate diagnostic session to inspect old client levels, players, servers and recipe managers after exit and full collection. Keep intrusive heap inspections outside the timed route.
