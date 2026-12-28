# Model file paths in Nightly .8

[Memory work #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 27 December 2026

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
| Blockstate filenames | 3.24 | Kept separate. ModernFix looks up resource stacks here, including all contributing packs. |
| Punchy item rules | 2.42 | Live lookup keys. |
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
  no target. `-Dexilecraft.optimize.modelPaths=false` disables both the index and the earlier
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

## Reproduction

Run with Java 21, cached ModDev dependencies and `GAME` set to the managed .7 `.minecraft`
directory. The test uses a separate output directory. The full run opens all 160,127 files twice
and can take several minutes on a busy Mac.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-model-files.sh "$GAME" --measure
```

Omit `--measure` for the focused checks. The tests weave ModernFix and Exile Core offline, verify
the unique post-copy call with dynamic loading and zero calls without it, and cover both switch
values, equal hashes, namespaces, concurrent reads, metadata, pack priority, edits, deletion,
missing lookups and fresh reloads. The option suite in `tools/perf/options` also covers missing
mods and wrong versions.

For live approval compare both launcher profiles with the same pack order, generated resources
and world. Check overrides, F3+T, new models on cache miss, missing-model fallback, JEI,
reload time, process footprint and GC pauses. Verify which generated suppliers were recognized
before crediting any savings. Keep the 8 GB target experimental.
