# Compact client memory on Nightly .6

[8 GB investigation, #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 27 December 2026

See [the two live visits](memory-budget.md) for the full test conditions. All figures below refer to the
second signed-in visit without Distant Horizons, windowed at 1708 × 960 on the 128 GiB Mac. The goal is
smooth multiplayer on an 8 GB Windows machine with a dedicated GPU. This run still stalled severely.

## Where the memory went

macOS `footprint -f bytes -p PID` dirty totals, in MiB, grouped once per category. The in-world snapshot
at 18:48:27 MST was 8,849.52 MiB. The independent process sampler reported 8,849.5 MiB in that second.
Earlier, the first 60 seconds in-world had a median footprint of 8.535 GiB.

| Category | Menu | In world | Increase |
|---|---:|---:|---:|
| Untagged, including JVM mappings | 5,225.72 | 5,410.98 | 185.27 |
| Explicit graphics, mapped and unmapped | 1,199.73 | 1,691.31 | 491.58 |
| CoreMedia Capture Data tag, also used by LWJGL jemalloc | 864.22 | 914.77 | 50.55 |
| Malloc categories | 674.75 | 741.23 | 66.48 |
| Other, including surfaces, stacks and page tables | 70.74 | 91.23 | 20.48 |
| Total | 8,035.16 | 8,849.52 | 814.36 |

The JVM reported a 4,096 MiB committed heap with 4,026.7 MiB used at 18:48:26.
Class metadata used 1,057.0 MiB with 1,069.8 MiB committed, including class space. Earlier JFR
statistics showed around 107 MiB of used code cache and 29 MiB in tracked direct buffers. These JVM
figures help explain the OS categories and overlap them. Committed memory and physical footprint
have different definitions. Never add reserved address space, heap, class space or RSS to the total.
The Mac charges graphics against unified memory. A discrete GPU needs its own VRAM measurement.

The logged 16384 × 8192 block atlas alone implies 672 MiB of raw RGBA8 data at mip levels 0 through 2.
That is a size calculation within the graphics budget. It excludes driver overhead and doesn't prove residency.
The native allocator also keeps CPU-side images. An isolated LWJGL 3.3.3 probe with 128 MiB of buffers
grew the CoreMedia tag by 131 MiB. Its name alone cannot establish the owner of every byte in that category.
Purging free arenas returned 128 MiB after freeing all test buffers. Replaying 115,340 pack sprite sizes
with two additional mip levels and keeping the images live used about 489 MiB for 466.6 MiB of payload.
Both purge trials returned no measurable memory relative to two controls. No purge hook ships.

## Why the game stalls

In the minute beginning at 18:44:04.077 MST, 25 full G1 compactions started. The median before and after
were 4,091.2 and 4,011.3 MiB. A typical full collection reclaimed only 80 MiB and paused for 1.49 s.
All GC pauses clipped to that minute occupied 36.433 s. Calculate this with JFR GCPhasePause intervals,
not the sum of overlapping concurrent collector events. The heap was 98% occupied after cleanup.
Short-lived allocations refill the remaining space quickly. Lowering the heap cap would make this worse.

Two later natural collections (JFR GC IDs 1009 and 1011) showed similar live object counts.
The first included the following shallow sizes. The array rows pool data across many owners.

| Objects | Count | MiB |
|---|---:|---:|
| Byte arrays | 4,981,712 | 823.3 |
| Block states | 2,344,922 | 268.4 |
| Object arrays | 2,559,037 | 260.4 |
| Strings, excluding backing arrays | 8,151,857 | 186.6 |
| Integer arrays | 1,481,938 | 168.1 |
| Float arrays | 146,052 | 99.0 |
| GeckoLib keyframes | 1,659,951 | 63.3 |
| ZIP file system index nodes | 1,007,948 | 38.5 |

These counts cannot identify a leak or assign shared arrays to particular mods. A separate Java 21 process
mounted the 444 top-level client jars as ZIP file systems without loading mod code. Their 766,162 entries
had 78.42 MiB of central directories. Opening those indexes increased the isolated heap by 202.39 MiB.
This includes arrays and nodes. Closing game-owned filesystems would break resource reads.

## Changes and verification

The allocation samples repeatedly entered Serene Seasons 10.1.0.9 during grass and foliage tinting.
A missing override previously built a temporary set, view and iterator for each lookup. Compact now
iterates an empty set for missing keys and still queries the original values for registered keys.
The calendar also reuses a private array of enum constants. No colors, calendar rules or mod registry
entries change.

In an isolated Java 21 check, transform the pinned SeasonColorHandlers with the client mixin and compare
one million alternating grass and foliage override lookups with Guava HashMultimap.get, after warmup.
Measure current-thread allocated bytes. With neither key registered, temporary allocations fell from
167.85 MiB to below 0.01 MiB. With one key registered they fell from 129.70 to 45.78 MiB. With both
registered the two paths each allocated 91.55 MiB. Ordered values, duplicate handling, late registration,
clearing and the Standard live view were checked. All eight LocalSeason tests passed. This measures
allocation churn, not retained heap savings or an in-game frame rate gain.

For the [combined build](https://github.com/cybersicilian/exilecraft/issues/3726), compare the same
resolution, route, settings, content and server. Check grass and foliage on both sides of the equator,
inventory, a same-process rejoin and sustained play. Compare post-full-GC occupancy and pause time,
as well as OS footprint, before claiming an improvement. Measure Windows paging and dedicated graphics
separately on the 8 GB target.
