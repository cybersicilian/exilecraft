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

### Shared template blocks

Both clients extend **Structure coordinates** to share immutable block records during palette loading. A record must have the same position and block state by identity, with no block entity tag. Mutable positions, coordinates outside the local range and all tagged records still get independent objects. A collision only replaces a cache entry. Placement, save data and the order of the lists are unchanged.

The table holds at most 65,536 references and is created on first use. With compressed references this costs about 256 KiB, so a few small templates can cost more than they save. The existing integrated server sweep releases the whole table every 600 ticks and on shutdown. Already loaded templates keep their own references. Without an integrated server sweep the table stays bounded. Use `-Dexilecraft.optimize.templatePositions=false` to disable both forms of sharing.

The Java 21 replay above holds the same 256 templates with 671,773 blocks, including 13,723 tagged entries. It uses real NBT, positions and `StructureBlockInfo` records, with one stand-in per distinct saved palette state (1,472) instead of starting a registry. It checks the position, state and tag of every result. Both modes gave the same figures rounded to 0.01 MiB.

| Structure replay, MiB | Retained heap increase | Allocated in block loops |
|---|---:|---:|
| Existing position reuse | 37.09 | 16.71 |
| Share records in one batch | 27.76 | 7.38 |
| Clear table every 32 templates | 29.01 | 10.63 |

Each row uses a fresh VM for each mode. The cleared case simulates shorter bursts without assuming any particular loading speed. Object identity hashes, input order and sweep timing affect reuse. The offline transformer also checks that Copycats 3.0.11 still wraps the lookup with its migration in both mixin orders. Check actual migrations, block entities, placement, template eviction and reload in the combined pack.

For acceptance replay both terrain types at the same seed and settings. Confirm the Foundry and its surrounding decoration, a second living join, recipe sync, a reload, full-GC pauses and physical bytes against 6,000,000,000. Compare Short view separately at equal starting preferences and record the effective server distances. Keep 4,096 MiB for Compact until a matched run shows headroom.
