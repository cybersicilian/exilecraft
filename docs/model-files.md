# Model file paths in Nightly .8

[Shared Variant Data](variant-data.md) covers the current representation of repeated material names and tails. The resource eligibility checks below still apply.

[Memory work #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 28 December 2026

## Which paths are safe to shrink

The [sanitized .6b paths](shared-text.md) cover 872,361 backing arrays first reached through
`ResourceLocation.path`. They total 52.33 MiB in groups above the reporting threshold. Other
objects can reference the same array. The original snapshot was deleted. These numbers locate
owners and do not measure reclaimable space.

| Owner | MiB | Decision |
|---|---:|---|
| ModernFix model file listing | 20.16 | Pack eligible names and preserve the original pack and namespace root. |
| FancyMenu resource picker | 14.98 | All four reference chains combined. The [existing picker setting](client-allocations.md) already defers expansion. |
| Fluid sprites | 6.06 | NeoForge 21.1.267 sets `FluidSpriteCache.textureLookup` to `atlas.getTextures()`, a read-only view of the live atlas. Dropping the view would free no keys. |
| Blockstate filenames | 3.24 | Pack the frozen name set. Resolve all contributing packs on demand. |
| Punchy item rules | 2.42 | Reuse the exact registered item ID when available. |
| Recipe holders | 2.11 | Required by recipe lookup and synchronization. |
| Sound, atlas, registry, book and dynamic pack entries | 3.36 | Keep the live keys. |

## Change

Both profiles use the existing **Model paths** launcher setting. The [previous optimization](compact-archives.md)
keeps a namespace root and relative path for each eligible file. The new index acts after ModernFix
has taken an immutable snapshot and all overrides have been resolved. This private catalog supports
membership, ordered enumeration and on-demand file opens. The actual parser and its cache stay intact.

* Store the ASCII portion between `models/` and `.json` in one byte array, with entry offsets and
  a hash table. Compare the complete name and namespace on lookup, including collisions.
* Reuse the winning pack and the exact root. Resolve a new stream only for that entry.
  Unsupported streams, debug wrappers, resource subclasses and metadata-bearing resources keep
  their original keys and resources. A fresh reload gets a separate index. No global pool.
* Skip small listings (under 4,096 entries) or those with fewer than half eligible. The
  version gate requires ModernFix 5.28.0+mc1.21.1. With dynamic loading disabled the hook has
  no target. `-Dexilecraft.optimize.modelPaths=false` disables both indexes and the earlier
  PathPackResources supplier. The before measurements below keep that earlier saving enabled.

## Offline measurements

Java 21.0.11 on Mac, one active processor, G1, 768 MiB heap limit, string deduplication enabled.
No client or world started. These values measure Java heap in offline processes, not process RAM
or total launch time. The new index is built while the original listing still exists, so the
retained saving does not establish a lower reload peak.

### Installed file comparison

Use 14 installed UnionFS archives (Chipped, Macaw and Exile Core) plus the generated Every Compat
directory from .7 client `5724fe596b2b`. PathPackResources and FallbackResourceManager select
34,936 archive entries and 125,191 generated entries. This deliberately exercises path-backed packs.
The live loader may use other suppliers. Each process measures heap after six explicit collections
before and after loading. The delta includes class initialization. No explicit collection runs in game.

One pair measured **44.41 → 30.58 MiB, saving 13.84 MiB** above the pre-listing baseline.
Both versions read the same 43,828,805 bytes. Ordered enumeration matched the original snapshot.
The SHA-256 over sorted IDs and file contents was
`0ed6faec19ce9ff8ead6735e3eb93c9c1d09930e53a27c12addd31137df254dd` in both processes.
Creating the index took 2.12 seconds of wall time in this run on a busy Mac.

Only 40 of these 160,127 entries repeated an exact path string. With one aligned Java byte array
per distinct ASCII name, the calculated cost is 12.29 MiB. Packed name payload is 7.47 MiB.
The remainder of the heap benefit includes fewer string and identifier objects, suppliers, resource
wrappers and map entries. The name saving is already part of the heap comparison.

### Sensitivity to supplier coverage

For a separate test, replay just the installed names with stand-in pack roots. Build
a fresh map, measure settled heap, replace the map and measure again after four collections
at each step. Discard the first pair per scenario and report the median of three paired
differences. This test excludes real file access, filesystem caches and pack-manager state.

| Modeled input | Entries | Heap saved |
|---|---:|---:|
| Same paths as installed comparison, all eligible | 160,127 | 19.17 MiB |
| All installed mod JARs, distinct namespace and model path | 157,591 | 18.74 MiB |
| All JARs plus Every Compat, generated files keep their original file suppliers | 282,782 | 14.82 MiB |
| Same combined names, all use checked model suppliers | 282,782 | 34.31 MiB |

The last two rows model different coverage of generated pack providers. They do not establish
how many entries are eligible in-game. The 282,782 names have 279,603 distinct path strings.
Most paths cannot be deduplicated by content alone.

These are overlapping workloads. Do not sum their savings or add the picker change. The index
trades work at reload and on cache misses for retained heap. For the 160,127-name simulation, median
indexing cost was 192 ms of thread CPU time. A membership check plus a successful lookup took
132 ns before and 776 ns after indexing in the warm loop. This deliberately omits opening and parsing.
ModernFix caches parsed models. Check actual reload and frame timing before judging this tradeoff.

## Single Lookup Model Files

The .9 Lens log shows the ModernFix loader, CompactModelPathsMixin,
ModelIndexMixin and ResourceAccess on the control route. In ModernFix
5.28.0, the outer map checks the key set and uses a loading cache. On a
cache miss, loadSingleBlockModel calls get on the private file map.
That map checks membership and then searches the same namespace and
filename a second time to build a resource.

The private patch looks up the row once. It also uses the current row to
enumerate entries in order. The first version added about 2.43 MiB of
temporary allocation for a complete entry scan and 3.65 MiB for a values
scan under C1. The revision assembles each complete path in a byte buffer
local to one iterator. The result string copies those validated ASCII
bytes. This avoids a temporary string for every packed name. The same
iterator handles blockstate filenames. The stored index is unchanged.

The replay pins the .9 ModernFix archive and 14 archives for Chipped,
Macaw and Exile Core. In the .9 Lens control cache, Every Compat added
123,836 paths to the archives' 35,548. The frozen listing and first trial
read the same 60,258,100 bytes across 159,384 files. Both trials checked
each ordered key, selected pack and supplier against the frozen map.
The extended test also covers long paths, interleaved iterators, overlay
precedence, collisions, original resource identity, metadata, deletions,
reloads and immutable entries. The prefix option ran separately in the
functional tests. Neither the directory replay nor the synthetic supplier
mix establishes which providers are present at runtime.

These are median thread CPU milliseconds and allocated MiB for one batch
on Java 21. Each JVM ran four warmup pairs and seven alternating measured
pairs. Lookups used 65,536 shuffled IDs. Scans walked the whole listing.
The left number uses the current implementation and the right uses the
revised patch.

| Operation | C1 ms | Tiered ms | Tiered MiB |
|---|---:|---:|---:|
| Hit | 54.41 → 41.05 | 46.33 → 44.51 | 2.72 → 2.72 |
| Miss | 15.27 → 14.95 | 12.02 → 13.00 | 0 → 0 |
| One miss in eight | 51.05 → 41.59 | 46.51 → 41.07 | 2.38 → 2.38 |
| Membership | 39.45 → 40.26 | 34.35 → 35.97 | 0 → 0 |
| Entries | 191.17 → 126.21 | 96.98 → 48.65 | 37.49 → 28.44 |
| Values | 189.95 → 114.89 | 92.97 → 41.56 | 33.84 → 26.01 |
| Keys | 130.02 → 122.91 | 60.77 → 58.03 | 27.23 → 15.74 |

With every fourth supplier replaced by a custom opener, tiered entry scans
fell from 108.24 to 45.94 ms and allocated 6.18 MiB less. Key scans saved
8.62 MiB but took about the same time. Membership took 6.2% longer.
The mixed lookups and entry scans were faster in all seven pairs in both
JVMs for both supplier mixes. The tests exercise one process per compiler
configuration for the revision. Small timing differences need replication.

Keep the patch private. The scan savings are temporary allocations for
alternative operations. They cannot be added to one another or subtracted
from process memory. Before adopting it, measure actual map reads, cache
misses and resource providers during join and reload. Compare first draw,
frame times and physical memory on the same route under #3750. Replay
inputs, raw windows and the patch are in the #3709 files9 evidence archive.

## Ghostly Pickaxe Model Scan

Alex's Mobs Continued 2.3.0 scans every model key for the text
`alexsmobs:ghostly_pickaxe` in ModifyBakingResult. ModernFix 5.28.0
attributed 937 ms to the mod in the .9 Lens control. The entire event
took 12.82 seconds. The log cannot isolate the cost of formatting keys.

The private `ghostKey` patch replaces the adjacent toString and contains
calls in ClientProxy.onBakingCompleted. The search can match across the
colon, within a component or inside a variant. The hash separator cannot
be part of a match. A different search term, a null ID or a nonstandard
ID class takes the original path. The same handler still requests the
keys and wraps matching models in the original order. No new index or
draw hook is required. The patch is off by default and requires NeoForge
21.1.267. Standard also requires the shared trial switch.

The replay checked 435 pinned roots and 384 nested archives. It paired
319,198 variants from complete file grids with 573,706 from the .9
Every Compat cache, then appended 66,007 distinct item paths as inventory
keys. All 958,911 keys were distinct. This is a file workload. It does
not reconstruct registry order, pack selection or runtime residency.

Java 21 used Mixin on the installed handler. The isolated method kept
the loop, branches, key formatting in the control, map calls and wrapper
construction. The fixture supplied the event, models and wrapper types.
It checked the identity and order of every model read and replacement.
The registry fixtures covered 64 switch and version combinations and the
rewriter declined 11 changed method or class layouts.

All arms wrapped only `alexsmobs:ghostly_pickaxe#inventory` in this
catalog. Separate tests compared 1,696 searches over 212 unusual keys.
All three handlers wrapped the same 107 matching keys in order. None of
the eight logged mixins on ResourceLocation and ModelResourceLocation
named toString, getPath or getNamespace in its class bytes. The fixture
uses the developer versions of those two classes with variant strings
shared by value. Check the actual transformed classes before promotion.

### Memory During the Scan

Each compiler mode used one Java 21 G1 process with one active processor.
The two processes reversed index order. Each index ran three warmup pairs
and seven alternating measured pairs. CPU is median caller time for one
scan. Live heap is growth from before index creation after three forced
collections at each endpoint. It includes keys and initialization costs.

| Compiler | Index | Live Heap MiB | Original ms | Patched ms | Allocation Avoided MiB |
|---|---|---:|---:|---:|---:|
| C1 | ModernFix | 62.92 | 400.25 | 293.36 | 190.15 |
| C1 | Grouped | 46.29 | 151.90 | 64.71 | 190.15 |
| Tiered | ModernFix | 62.92 | 287.25 | 196.76 | 190.15 |
| Tiered | Grouped | 46.20 | 76.93 | 37.84 | 190.15 |

All 28 pairs took less CPU with the patch. Individual times drifted on
the busy Mac. Allocation fell by 199,390,936 bytes per scan with either
index. These strings are temporary. The separate 16.63–16.72 MiB live
difference comes from the existing [grouped index](state-memory.md#model-keys-during-baking)
while the keys are reachable. It overlaps prior estimates for `bakeKeys`.
Neither result establishes a physical memory or FPS change.

Keep `work/ghost9/ghost.patch` private. After #3750 clearance compare
the same client with each switch alone and both together. Check runtime
key counts, pickaxe rendering in hand and inventory, overrides, reload,
GC pauses, frame times, rejoin and total process memory. The offline
inputs, Java fixtures and raw timings are in `work/ghost9/evidence.zip`.

## Remaining 11.13 MiB of paths

The blockstate and Punchy rows account for 5.66 MiB of the old path arrays.
The other 5.47 MiB splits into recipes (2.11), sound files and events (1.27),
registry and registration data (0.96), the sprite-to-atlas lookup (0.82),
book resources (0.17) and generated textures (0.14). The snapshot shows no
verified replacement for those keys. Recipe IDs survive synchronization and
sound events and sound files use different names. Keep the active lookups.

Both profiles keep the existing switches and mod version checks.

* **Model paths** packs only the ordered filenames from ModernFix's frozen
  `Set.copyOf` after listing blockstate stacks. The redirect name is generated,
  so the post-apply hook requires one matching redirect sequence. Other methods
  with the same descriptor are left alone. Small or unexpected listings pass
  through. Each lookup still calls the original loader on a cache miss.
* **Punchy** reuses the registry holder's immutable location for group and
  individual rules in 3.2c. Neither missing items nor aliases change identity.
  All rule values remain independently editable. No extra pool outlives a reload.
  Use `-Dexilecraft.optimize.punchy=false` to bypass this and the other tuning changes.

### Paired retained heap replay

| Change | Replay input | Median saved |
|---|---|---:|
| Frozen blockstate names | 51,050 distinct .7 mod and generated pack paths | 0.96 MiB |
| Punchy keys | 45,140 packaged item names used as a proxy for matching rules | 3.10 MiB |
| Both | Eight paired trials across two warmed JVMs | 4.06 MiB |

Combined savings ranged from 4.03 to 4.11 MiB. The two four-pair medians
were 4.06 and 4.05 MiB. The Java 21 test uses G1, string deduplication, one active processor and a 512 MiB
heap. It samples used heap after five explicit collections per step, alternating
which change runs first. The baseline uses the original frozen set and reparsed
rule keys. A second list keeps 11,465 Every Compat keys reachable to model sharing
with the generated pack. The item test uses the installed makeup list, stand-in
registry holders, the real Punchy rule map and synthetic poses. Actual rule coverage,
shared strings and generated content can differ in play.

These deltas include Java objects and index overhead. The original 11.13 MiB
counts only backing arrays. Do not subtract one figure from the other or treat
this as a process footprint measurement. Compare actual rule matches, pack reload,
frame time and GC in matched live visits under #3709.

## Reproduction

Run with Java 21, cached ModDev dependencies and `GAME` set to the managed .7 `.minecraft`
directory. The test uses a separate output directory. The full run opens all 160,127 files twice
and can take several minutes on a busy Mac.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-model-files.sh "$GAME" --measure
```

Run the blockstate and item replay independently. It prints the input hashes,
raw heap bytes and paired differences. The focused checks also cover stack order
and deletion across two packs, the two item parse sites, aliases and unknown IDs.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-path-heap.sh "$GAME"
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-punchy-snapshots.sh "$GAME" 2048
```

Omit `--measure` from the model script for the focused checks. The tests weave ModernFix and Exile Core offline, verify
the unique post-copy call with dynamic loading and zero calls without it, and cover both switch
values, equal hashes, namespaces, concurrent reads, metadata, pack priority, edits, deletion,
missing lookups and fresh reloads. The option suite in `tools/perf/options` also covers missing
mods and wrong versions.

For live approval compare both launcher profiles with the same pack order, generated resources
and world. Check overrides, F3+T, new models on cache miss, missing-model fallback, JEI,
reload time, process footprint and GC pauses. Verify which generated suppliers were recognized
before crediting any savings. Keep the 8 GB target experimental.
