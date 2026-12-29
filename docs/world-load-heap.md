# Heap during integrated world loading

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher settings](launcher-optimizations.md) · [Measurements](play-measurements.md)

## Three .7 failures

On December 28, the Compact local test on build `5724fe596b2b` used G1 with a 4,096 MiB heap. The normal-terrain run (`7-compact-normal`) and both flat runs (`7-compact` and `7-compact-near`) used Compact.

* Normal terrain recorded 3,871 MiB used after a full collection near the 57,347-recipe reload and 3,438 MiB after the next full collection. Spawn preparation took 106.53 seconds. After that, a chunk failed at `structure_starts` while the first Frontier startup handler waited for the Foundry area. There were 27 full collections totaling 46.8 s between border setup and the reported failure. The last allocation stack in density mapping does not identify which objects filled the heap.
* Flat terrain recorded 3,874 MiB after a full collection near recipe loading. It finished the Foundry, then the integrated server raised view to 12 and simulation to 8. It reached player login and ran out of heap. The GC log includes 146 full collections through shutdown.
* The flat rerun with 6/5 confirmed on the integrated server reached login. At 08:02:26.961 the heap failed while processing the recipe update. The recipe book asked whether a shaped recipe was incomplete. Moonlight's `BlockTypeSwapIngredient.convertItems` was copying its entire input list. In the last 30 seconds, 20 full collections accompanied 29.61 seconds of GC pauses. Median physical footprint in that window was 8.469 GB and the process high-water mark across the run was 8.848 GB (decimal). This identifies work we can avoid without attributing the whole heap to that list.
* The recordings have GC summaries but no retained-object graph. The recipe window overlaps other reload work. A local server shares the heap with the client. These cases do not measure multiplayer memory or establish an 8 GB minimum.

## Larger-heap control on .7

A separate flat-world replay, `7-compact-near-six`, used the same 6/5 distances and a 6,144 MiB heap. The two one-minute windows reached a median physical footprint of 11.645 and 11.582 GB. The process high-water mark was 11.683 GB. The median heap used after ordinary collections was 4,267.73 and 4,895.64 MiB. Neither window included a full collection, so the 627.91 MiB difference cannot establish a leak or a minimum live set. Investigate reload and rejoin separately. The larger heap is a diagnostic control only. The memory report does not include frame timing.

## Changes in both client profiles

**Recipe book checks** (`ingredientChecks`) can prove a single ordinary item or populated item tag is present without expanding all its stacks. This includes Moonlight 1.21.1-3.8.5 swaps. Its conversion returns one or more converted stacks or falls back to the full input. Already cached swaps, nested custom inputs, missing and empty tags, barriers, patched stacks and ambiguous cases use the original check. Actual matching, display, crafting and packet formats stay unchanged. The failed run's Every Compat cache contained 12,291 generated recipe JSON files with 23,918 swap definitions. Of these, 22,165 wrapped one item and 1,753 wrapped one tag. These are input shapes before recipe filtering, not measured hits. Test resized and refilled tags, disabled recipes, recipe book, Ledger and crafting after sync.

**Data pack text** (`recipeText`) shares short immutable property names and string primitives while reading recipes, loot tables and advancements. Each scan gets its own bounded tables. A collision only loses reuse. The loader builds each object and array once, so editors still receive independent mutable trees. Gson reads the scalar values and takes over entire subtrees beyond depth 64. The existing scalar experiment remains recipe-only. Resource precedence, conditions and IDs stay with the original scanner and data consumers.

**Structure coordinates** reuses immutable BlockPos values for local coordinates in [0,48) × [0,32) × [0,48). The process-wide table is lazy and bounded at 73,728 positions. World locations, mutable positions, block states and NBT stay outside it. Disable `templatePositions` to restore ordinary allocation.

All three switches default on in Compact and Standard. **Short view** (`distance`, Compact default, Standard optional) also caps the integrated server at the active low preset's view and simulation radii, normally 6 and 5. Smaller preferences stay smaller. Settings on disk and dedicated servers are unchanged. The cap takes effect during ticking, after initial spawn preparation. It cannot fix a failure before server startup by itself.

## Offline evidence

Run `bash tools/perf/check-world-heap.sh /path/to/.minecraft` with the existing Java 21 build caches. The replay applies the five client mixins to NeoForge 21.1.267, verifies the distance call sites, checks launcher overrides and runs stock and transformed directory scans in separate small VMs. It samples seven mod jars including Create, Goety, Botania and Oritech. It checks canonical JSON for every output, nested mutations and key collisions.

| Isolated .7 asset replay | Result |
|---|---:|
| 8,779 recipe files, stock retained heap increase | 21,911,320 bytes |
| Same files, shared | 13,520,032 bytes |
| Same sample, reduction | 8.00 MiB (38.3%) |
| 256 structure templates, repeated positions reused | 613,409 of 671,773 |

The test replays the injected presence check for 44 cases and the pinned Moonlight conversion method for 364 input sequences using small registry and item fixtures. The template replay reads up to 64 small files per jar from Additional Structures, Explorify, Moog's Voyager Structures and Dungeons and Taverns. It counts repeated identities across the sample, independent of live world access. The measured recipe delta is one isolated pair. Do not extrapolate either figure to process RAM.

### Data pack text

Run `bash tools/perf/check-data-text.sh /path/to/.minecraft` with the same development caches. The offline replay weaves the NeoForge 21.1.267 directory scanner with Flerovium 1.2.0's retained reader in both arms. The control applies the prior second pass on recipe map insertion. For loot and advancements the control uses the ordinary scanner. Both arms check every result against Minecraft's strict GsonHelper output, including member order and numeric spelling.

| 11 installed .7 mods | Files | Retained before → after (MiB) | Allocated before → after (MiB) |
|---|---:|---:|---:|
| Recipes | 16,990 | 23.34 → 23.34 | 114.91 → 91.16 |
| Advancements | 7,929 | 30.40 → 18.83 | 58.97 → 57.52 |
| Loot tables | 10,699 | 31.37 → 21.05 | 68.27 → 66.42 |

The sample includes Create, Create Deco, Decocraft, Design n' Decor, Quark, Botania, Goety, Garnished, Immersive Engineering, NeoTinkers and Exile Core. A fresh Java 21 VM ran each arm in each profile. Both profiles agreed to 0.01 MiB. Retained heap is the change after forced collection with one directory's output still live. Allocations count cumulative bytes on the scanning thread. The three scans need not overlap. These figures cannot establish process RAM, elapsed time or FPS.

Append `--all` for a separate parser comparison against every matching entry in the installed top-level mod JARs, before pack precedence. All 54,103 recipes, 25,803 advancements and 32,146 loot tables matched. That comparison excludes generated packs, vanilla data and nested dependencies. The scanner test also covers malformed input, fallback beyond 64 levels, duplicate keys, independent edits, reload and unrelated directories. Check the combined pack's dynamic recipes, Almost Unified edits, advancement criteria and loot after a reload and a second join.

### Structure Placement

After a mod processes a structure piece, Exile Core shares one `PieceView`
across the stages that change blocks, add footings or decorate rooms. Previously
it allocated a position map sized for twice the block count on every such piece.
The view now waits for the first lookup by position. If the bounding box
has at most two cells per input block, one integer per cell points to the
last row at that position. Zero marks a hole. Sparse pieces, positions outside
the packed range and mutable inputs use a map sized for the actual row count.
Mutable inputs are indexed immediately. Additional blocks beyond a grid go
into a side map. No index survives its view.

The existing **Structure coordinates** switch controls the grid and deferred
index. Use `-Dexilecraft.optimize.templatePositions=false` for the eager map.
Both paths allocate the array of rotated states on first read and invalidate
edited rows in place. Only additions require growing the array.

#### Placement Measurements

Java 21 G1 replay of 310 .8 files against `82e58f9f4`. Each process warmed
up on the small group, then ran two passes. Normal ran the original first,
Compact ran the new code first. The fixture rotates and translates the saved
coordinates, queries every block and checks the neighbor above every eighth
block. The edited case also reads each state, writes every 97th row and
settles those writes. It uses state tokens with identity transforms.

| Workload | Files | Normal MiB | Compact MiB |
| --- | ---: | ---: | ---: |
| Small, lookups | 256 | 33.51 → 3.53 | 33.51 → 3.52 |
| Medium, lookups | 42 | 138.28 → 12.99 | 138.28 → 12.99 |
| Large, lookups | 12 | 272.50 → 21.95 | 272.50 → 21.95 |
| Large, lookups and edits | 12 | 339.48 → 68.53 | 339.48 → 68.72 |

Large lookups took 306 → 108 ms of thread CPU in Normal and 328 → 118 ms
in Compact. A separate run also favored the grid. CPU times varied under
host load. The test does not measure FPS.

These are cumulative allocations on the replay thread after the input list
already exists. They measure temporary placement work separately from retained
template memory. The largest single lookup workload allocated 51.11 → 3.54 MiB.
Real processors may filter blocks or skip stages entirely. Check generation
time, block facing, loot, footings and decor in both clients and on a paired
server before drawing gameplay conclusions.

Run `bash tools/perf/check-world-heap.sh "$GAME" --pieces` for the focused
Java 21 checks. Both switch values are tested against packed-key lookups
including duplicate keys, extreme bounds, holes, edits and discarded writes.

### Shared Template Blocks

Both clients use **Structure Coordinates** to share immutable block records
while loading structure palettes. Reuse requires identical position and block
state objects. Mutable positions, tagged blocks and positions outside the
supported range receive separate records. Block entity data stays private.
Disable with `-Dexilecraft.optimize.templatePositions=false`.

For local coordinates inside 48 × 32 × 48, the existing position array stays
the same size. A direct table preserves the first state at each position.
Other states use a 65,536-slot hash table. A collision can only lose a hit.
Together the two record tables occupy about 544 KiB with compressed references
once allocated, plus the records themselves.

Larger structures reuse the most recent record at each position up to 95
inclusive on each axis. These records supply their own positions, avoiding
a second position array. Only occupied 8 × 8 × 8 pages are allocated. The
outer index has room for 811,008 record references at most, about 3.1 MiB
plus page metadata and the records themselves. It is softly held so the
collector can reclaim it under pressure. The integrated server drops all
record tables every 600 ticks and on shutdown. Loaded palettes keep their
own references. Reuse never changes the order or size of their block lists.

#### Palette Measurements

The comparison uses the same .8 files and the previous shared reader at
`dac0969a3`. Each row holds all palettes in that set at once. The Java 21
fixture reads real NBT including block entity data and uses one state token
per distinct saved palette entry in place of a full registry. It checks every
position and the identity of every state and tag. Each profile used a fresh
pair of 512 MiB G1 processes with the order reversed between profiles.

| Retained Heap Above Baseline | Blocks | Normal MiB | Compact MiB |
| --- | ---: | ---: | ---: |
| 42 medium structures | 2,814,276 | 91.09 → 52.01 | 91.15 → 52.01 |
| 12 large structures | 5,372,071 | 250.21 → 120.20 | 250.37 → 120.24 |
| Same large structures after index cleanup | 5,372,071 | 249.96 → 117.04 | 250.11 → 116.92 |

The large group includes Incendium, YUNG’s Better Ocean Monuments and
Legendary Monsters. The medium group covers Moog’s End Structures, Moog’s
Voyager Structures, YUNG’s Better Jungle Temples and Dungeons and Taverns.
Loading the large batch used 1.60 → 1.67 seconds of reader thread CPU in
Normal and 1.55 → 1.59 in Compact. The medium batch took 1.02 → 1.01 and
1.07 → 1.05 seconds respectively. Timing varies with the host.

Reuse depends on which templates overlap between sweeps. A separate
coordinate replay kept state identities and tagged flags, with empty tags
in place of block entity contents. Loading the first large template alone
cost 2.03 MiB extra for the index. Clearing the index every three large
files saved about 73 MiB across the twelve retained palettes. Clearing it
after every file eliminated the saving. These measurements overlap and
cannot establish a whole-game RAM reduction.

Run `bash tools/perf/check-world-heap.sh "$GAME" --palettes` with the pinned
.8 files for the two larger groups and concurrent cleanup checks. The default
suite covers the small templates and Copycats migration. Verify actual
generation, placements, frame times and cache expiry in both clients.

#### Earlier Small Template Replay

The earlier 65,536-slot reader was measured with the same 256 templates with 671,773 blocks, including 13,723 tagged entries. It uses real NBT, positions and `StructureBlockInfo` records, with one stand-in per distinct saved palette state (1,472) instead of starting a registry. It checks the position, state and tag of every result. Both modes gave the same figures rounded to 0.01 MiB.

| Structure replay, MiB | Retained heap increase | Allocated in block loops |
|---|---:|---:|
| Existing position reuse | 37.09 | 16.71 |
| Share records in one batch | 27.76 | 7.38 |
| Clear table every 32 templates | 29.01 | 10.63 |

Each row uses a fresh VM for each mode. The cleared case simulates shorter bursts without assuming any particular loading speed. Object identity hashes, input order and sweep timing affect reuse. The offline transformer also checks that Copycats 3.0.11 still wraps the lookup with its migration in both mixin orders. Check actual migrations, block entities, placement, template eviction and reload in the combined pack.

### Block Coordinates

**Structure Coordinates** in both profiles now stores the three integer tags of
each block position in a single list object. The ordinary `ListTag` still owns
a separate, mutable list. Its first edit moves the tags into an array. Each
coordinate uses Minecraft's integer reader with the original byte accounting.

This targets compressed template input on NeoForge 21.1.267 with Lithium
0.15.4+mc1.21.1. The hook checks the list factory and its consumers, then
starts the fill loop at the number of elements already read. Only a three-int
`pos` in a block row qualifies. Other lists start empty and take the ordinary
loop. Use `-Dexilecraft.optimize.templatePositions=false` to bypass this and
the other coordinate changes.

The comparison starts with the inline block fields at `9fc2f14de`. It excludes
earlier map savings. Retained heap is the decoded tree above the pre-read
baseline after collection. Each file was read separately with a 192 MiB heap.

| Structure | Blocks | Previous MiB | Normal MiB | Compact MiB |
| --- | ---: | ---: | ---: | ---: |
| Incendium, sanctum top | 815,936 | 110.40 | 91.71 | 91.73 |
| YUNG’s Better Ocean Monuments, start | 607,824 | 81.96 | 68.05 | 68.05 |
| Legendary Monsters, station main | 558,742 | 75.04 | 62.25 | 62.25 |

Serialized NBT and accounting matched across 6,152,235 blocks in 76 structures
in both profiles. The checks include all 12 truncated byte lengths, fallback
lists, live views across edits, independent copies and resetting element type.
Use `bash tools/perf/check-world-heap.sh "$GAME" --input` and repeat with
`--large-input` to compare against stock Lithium with the installed .8 assets.

With Java 21 limited to first-tier compilation, read CPU across the 16 timed
files went from 2.33 to 2.45 s in Normal and 2.60 to 2.47 s in Compact. These
single comparisons reused the same baseline runs across two implementations.
A separate test used normal tiered compilation, a 160 MiB heap and five reads
of the Incendium file in each fresh VM. Median CPU for the last three reads
went from 190 to 161 ms in Normal and 193 to 189 ms in Compact. Visiting all
coordinates took 10.3 to 8.2 ms and 15.1 to 8.5 ms respectively. The host was
busy and timings varied. The measured benefit is about 24 bytes per block
while the input tree is live. Check placement, generation times, frame times
and process RAM separately in the integrated game.

### Block fields

With **Structure coordinates** on in Normal or Compact, the pinned Lithium
reader keeps a template block’s `state`, `pos` and `nbt` directly in its map.
Each block owns its mutable values. Standard keys iterate in the same order
as the previous eight-slot table. A custom key or null mapping switches just
that row to the previous table. Views held across this change remain live.
Saving the structure iterates the keys without expanding the map.

This runs only on compressed structure input under NeoForge 21.1.267 with
Lithium 0.15.4+mc1.21.1. Use `-Dexilecraft.optimize.templatePositions=false`
to bypass this and the other structure coordinate changes. Test large custom
structures, block entities, terrain generation and reconnect in both profiles.

The .8 input replay below compares this change to the **already optimized**
eight-slot reader at `3a2d944c7`. It includes one file at a time. The numbers
show the decoded tree above the pre-read heap after GC, then total allocation
on the reader thread. Both profiles gave the same figures to the precision
shown. The columns overlap. Each structure is a separate observation.

| Structure | Blocks | Retained MiB before → after | Allocated MiB before → after |
|---|---:|---:|---:|
| Incendium, sanctum top | 815,936 | 212.37 → 106.54 | 293.77 → 187.86 |
| YUNG’s Better Ocean Monuments, start | 607,824 | 160.80 → 81.96 | 216.48 → 137.64 |
| Legendary Monsters, station main | 558,742 | 147.51 → 75.04 | 198.67 → 126.21 |
| Dungeons and Taverns, lower citadel frame 12 | 98,173 | 28.85 → 16.12 | 37.96 → 25.23 |
| Moog’s Voyager, jungle tower base | 94,548 | 25.14 → 12.88 | 33.81 → 21.54 |
| Additional Structures, pyramid dungeon | 15,979 | 3.67 → 1.60 | 5.93 → 3.86 |
| Explorify, badlands pyramid | 8,609 | 2.30 → 1.19 | 3.10 → 1.99 |

Across 76 files and 6,152,235 block rows, the serialized NBT and accounting
digests matched in both profiles. The tests exercise all subsets and orders
of the three fields, edits through iterators, custom keys and independent
copies. The largest structure saved about 136 bytes per block during decoding.
The saving survived writing the structure back out. Summed over the 16
timed inputs, reading took 3.36 → 3.11 seconds of thread CPU in Normal and
3.39 → 2.75 in Compact. Writing took 6.03 → 6.89 seconds in Normal and
5.78 → 5.68 in Compact. Each profile used one pair with order reversed
between profiles. Timings varied across files.

A second replay ran the 12 large templates one at a time with a 192 MiB
heap for the optimized reader in each profile. It checked independent copies
of sample rows and serialized the complete structures. The heap savings
are temporary during structure input. Whole-process RAM, terrain generation
time, FPS and 8 GB readiness still need in-game tests.

The next table measures the earlier change from 32 to eight slots.

### Reading large structures

The original .8 reader used **Structure coordinates** for this step in Normal and Compact.
A block in a compressed template has a position, a state and sometimes a block entity.
On NeoForge 21.1.267 the reader reuses the names of those fields while charging each
read as before. Inside the root `blocks` list, Lithium 0.15.4+mc1.21.1 can start each
row with eight map slots instead of 32. That preserves the order of these three
keys and still permits additions. Extra custom keys may iterate in a different order.
Nested block entity data, other root fields and ordinary saves keep their default sizing.
The map change requires the pinned Lithium factory and checks its instructions.
Both changes follow `exilecraft.optimize.templatePositions`.

These measurements use the .8 ABCD fixture `99e7c49eea6e` and the actual Lithium
reader mixin. Each number is for **one** decoded template before data fixes or
placement. The heap column measures an increase after collection with the decoded
tree still live. The allocation column counts bytes allocated by the decoding thread.
The two metrics overlap. Both profiles gave the same reductions to within 0.1 MiB.

| Template | Blocks | Heap MiB before → after | Allocated MiB before → after |
|---|---:|---:|---:|
| Incendium, sanctum top | 815,936 | 436.51 → 212.38 | 443.23 → 293.82 |
| YUNG’s Better Ocean Monuments, start | 607,824 | 327.77 → 160.80 | 327.78 → 216.48 |
| Legendary Monsters, station main | 558,742 | 300.97 → 147.51 | 300.98 → 198.67 |
| Dungeons and Taverns, lower citadel frame 12 | 98,173 | 55.92 → 28.85 | 55.93 → 37.96 |
| Moog’s Voyager, jungle tower base | 94,548 | 51.11 → 25.14 | 51.12 → 33.81 |
| Additional Structures, pyramid dungeon | 15,979 | 8.05 → 3.67 | 8.85 → 5.93 |
| Explorify, badlands pyramid | 8,609 | 4.67 → 2.30 | 4.68 → 3.10 |

Use Java 21 and run `bash tools/perf/check-world-heap.sh "$GAME" --input` for
64 templates from the last four mods. Use `--large-input` separately for the first
three mods with a single 896 MiB heap at a time. The station pool references
`space_station_main` and nine parts. The separate six-million-block
`space_station.nbt` was excluded. The 76 templates contain 6,152,235 rows.
The replay checks serialized NBT and byte accounting together, depth limits, growth
and edits. CPU time varied. Reading the sanctum took 499 → 553 ms of thread CPU in
the first Normal pair. These results show no consistent speedup. Keep the per-file results
separate from one another and from block record reuse. Verify actual world
generation, custom packs, reloads, frame times and peak process RAM on 8 GB Windows.

For acceptance replay both terrain types at the same seed and settings. Confirm the Foundry and its surrounding decoration, a second living join, recipe sync, a reload, full-GC pauses and physical bytes against 6,000,000,000. Compare Short view separately at equal starting preferences and record the effective server distances. Keep 4,096 MiB for Compact until a matched run shows headroom.
