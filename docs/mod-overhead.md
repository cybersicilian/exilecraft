# Generated content and model working sets

Nightly .8 · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 28 December 2026

Keep complete material sets and existing saves. Changes are client only. No new block,
item or property definitions, removals, pack edits, network changes or save migrations.
The shared controls work on Compact and Normal (Standard). Test one control at a time.

## Every Compat and furniture

Moonlight 1.21.1-3.8.5 caches Every Compat on disk. FastSearchPathPackResources builds a
private tree over generated files. Each getResource tests a folder for emptiness by collecting
every ID below it. After indexing, generatedFolders replaces the tree with immutable ranges
over one list in original traversal order. It pools namespace strings and uses ModelFile
for everycomp model JSON only after checking the exact resolved file. Moonlight still
checks existence and opens the file, including after a cache rebuild. Other providers,
small trees and other packs keep their existing behavior. Set
`-Dexilecraft.optimize.generatedFolders=false` to disable. Both implementations coexist
during construction, so the reload peak needs a live check.

Java 21 Serial GC replay on installed .7 client 5724fe596b2b with real Moonlight bytecode,
a logger stub and woven hooks. All 149,450 entries (133,648,283 bytes) matched in sequence
and content, with 6,333 folder and boundary probes including trailing slashes. Across three runs.

| Quantity | Original | Changed |
|---|---:|---:|
| Retained index | 28.94–28.95 MiB | 24.70 MiB |
| Index with full file listing retained | 79.96 MiB | 41.60–41.61 MiB |
| Allocated during 1,541 sampled lookups | 24.69–24.78 MiB | 4.32–4.34 MiB |

The full listing is a stress case. ModernFix retains a different subset after pack
selection and [model filename packing](model-files.md). These measurements overlap.
No figure here is a whole-process saving.

## Virtual model variants and large state sets

The block model loader normally checks each possible state against each parsed rule.
For complete rules over at least 64 states, exactVariants computes the state ordinal
from the properties in StateDefinition order. The original predicate must confirm the
result and the candidate list must be the same full list. Partial keys, multipart rules,
filtered lists, unknown layouts and failed checks retain the ordinary selection path.
The caller still handles pack precedence, overlapping models, rotations and errors.
No state or model is substituted across blocks. Disable with
`-Dexilecraft.optimize.exactVariants=false`.

The stock loader accepted both injections offline. The real Java StateDefinition with
synthetic property domains produced the same matches over 1,088 bench, 1,024 couch and
1,536 lantern states (4,591,616 pair comparisons). A complete bench table would go from
1,183,744 predicate tests to 1,088 confirmations. This is conditional work avoided, not
a frame-time result. The installed cache has 404,440 Handcrafted keys within Every Compat.
Actual coverage depends on the block's properties. Amendments and FramedBlocks include
partial and multipart rules. Keep those rules and all light levels. Check actual coverage
in the combined client before attributing improvements to either mod.

## Tinkers and geometry

The optional `-Dexilecraft.optimize.materialModels=true` trial applies only to NeoTinkers
1.21.1-3.12.1-v1.33-dev. Its per-part override handler keeps 64 recent models strongly
and reuses any older models still held elsewhere through weak values. A reload creates
a new handler. Stacks, recipes, material IDs, textures and the baker are unchanged.

The test weaves the installed handler and substitutes a minimal constructor before
testing cache behavior using 190 installed definition names as keys and synthetic values.
A hard 64-entry limit took 380 misses for two scans. The revised cache took 190 with
first-pass values held and kept 64 after release and collection. Independent reload and
concurrent first access passed. Stay opt-in until JEI scrolling, repeated full sweeps with GC,
marks, forms, inlays, material swaps and frame times pass. A collected value must be rebaked.

[GeckoLib packing](mesh-memory.md) now leaves geometry compressed on root size and
emptiness queries. Access to bones still restores the full editable model. On 812 files,
374 packed, heap above baseline was 47.01 MiB before counting and 47.02 MiB after.
Opening a seeded quarter reached 71.76 MiB, opening all reached 113.65 MiB in a separate
run. First access p95 1.03 ms, max 3.48 ms. Verified 73,556 cubes and 1,414,472 vertices,
override and custom-factory bypass, concurrent access, mutation and reload. Check warmed
Superb Warfare, CelesTech and Exile Frontier movement, weapons and effects live.

## Selective omission without changing saves

Use the generated folder replay in fresh JVMs. Earlier same-JVM repeats drifted as
previous samples stayed live. Exclusions apply only to matching generated path groups.
The control includes only the everycomp namespace, sorted input and parser overhead.
No JARs or world data were removed. The table reports the standalone run.
The full test classpath raised the baseline. Excluding Handcrafted cut 11.65 MiB there
versus 11.69 MiB standalone, Macaw's 7.37 versus 7.40 MiB. Repeated controls differed
by at most 0.02 MiB within each run.

| Folder replay | IDs | Heap above input baseline |
|---|---:|---:|
| All | 147,959 | 31.94 MiB |
| Omit Handcrafted | 60,142 | 20.25 MiB |
| Omit Macaw's | 95,289 | 24.54 MiB |
| All repeated | 147,959 | 31.93 MiB |

These deltas describe the generated index alone. The separate Python census reports
primary-namespace files and entire RGBA image sheets (including animations), not the
stitched atlas, RAM or marginal install cost. Its registry input is the 18 December
census (SHA256 a380a30f934d75756c248d5fc16c74ba1fe874f2d7518013dafb829f3f16e145).
For example, it counts 25,600 Tinkers sheets and 55,468 historical states.

## Reproduce and accept

Set GAME to the managed .minecraft directory with its populated cache. Use Java 21,
Python 3.12+ and the cached ModDev artifacts. Run sequentially from the checkout.

```sh
~/.local/bin/agent-check -- bash tools/perf/check-mod-overhead.sh "$GAME"
~/.local/bin/agent-check -- python3 tools/perf/mod_overhead.py "$GAME" pack-run/server/logs/exile-blockstates.tsv
~/.local/bin/agent-check -- bash tools/perf/check-geometry.sh "$GAME"
```

The single release owner and recorder should compare matched builds on both profiles
with identical settings, pack order, alive focused route, reload and reconnect. On a copy
of an older save check benches, couches, doors, roofs, lantern brightness and waterlogging,
framed facades, texture overrides and inventory icons. Check registry and palette parity
before and after. Compare physical process footprint, peak, GC, frame p95 and lows. The
Compact target is 6,000,000,000 bytes. Use only disposable matched client/server pairs with
fresh worlds for any full mod omission, after checking required dependencies, tags, recipes
and synchronized registries. A failed load is not a memory result.
