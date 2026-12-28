# Shared text in Nightly .8

[Memory work #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · 27 December 2026

## Which strings can go

The sanitized [.6b paths](compact-archives.md) include **181.31 MiB in 2,827,631 string backing
arrays** across 139 reported groups. These are first strong references above a reporting threshold.
The snapshot is gone. These totals identify owners and cannot tell us whether the contents match.

| First relevant owner | MiB | Decision |
|---|---:|---|
| Resource paths | 52.33 | Includes 20.16 for model listings, 12.05 for the FancyMenu picker and 6.06 for fluid sprites. Keep live keys. The [picker](client-allocations.md) already defers its listing. |
| Language dictionaries | 26.14 | 15.88 primary and 10.26 in the separate Superb Warfare English fallback. Reuse equal immutable strings on publication. |
| Decocraft texture source | 12.03 | Skipped by the existing model change. |
| UnionFS path components | 10.28 | Includes the model supplier paths already addressed by [reconstructing them](compact-archives.md). |
| ASM type text, class loading locks and scan member names | 23.25 | Loading and reflection still use these. No global interning or eviction. |
| Model variants and FerriteCore variant identities | 10.26 | Preserve the registry and identity rules. |
| Punchy item settings | 5.61 | Leave to the [snapshot optimization](mesh-memory.md). |
| Chemistry base table | 2.09 | Keep every item ID. Share the immutable ordered symbol lists. |
| Other reported groups | 39.32 | No changes based on size alone. |

## Matched offline results

Java 21.0.11 on Mac, one active processor, 512 MiB heap, G1 with string deduplication.
Each cell is the median retained heap in three fresh processes per condition after eight
test-only collections with 200 ms waits. Order was off, on, on, off, off, on. No collection
or profiling calls were added to the game.

| Replay | Before MiB | After MiB | Saved MiB |
|---|---:|---:|---:|
| English dictionary plus fallback | 65.93 | 57.62 | 8.31 |
| Spanish over English plus fallback | 67.87 | 60.41 | 7.46 |
| Chemistry parser | 27.51 | 21.67 | 5.84 |
| English and chemistry together | 78.59 | 64.63 | 13.96 |

The combined row comes from its own six runs. Heap includes the test harness. These results
cannot predict process footprint, GC pauses or playability. In particular, **do not subtract
the saving from 181.31 MiB**. In the English replay, 728,436 string objects became 364,218.
After G1 settled, both versions had 333,610 backing arrays occupying 18.76 MiB including headers.
Spanish removed 326,830 string objects and both retained 21.26 MiB of arrays. A single English
control pair with JVM deduplication off saved 19.90 MiB of array storage. This control does
not represent the launcher's normal settings.

The language replay reads plain primitive entries from 406 English JSON files in the .7
client's installed mods and overlays 135 Spanish files for the second case. It loads English
twice independently, sorts JARs by path and normalizes numeric placeholders. The fallback
has 182,109 keys. Actual packs, mod hooks and language order may change the overlap.
The parser replay checks the ordered symbols of all 45,140 items against the packaged
makeup table. Unique list objects fell to 1,470 and symbol strings fell from 165,463 to
8,639. Rows are immutable. Only the final item table survives the parse.

## Safety and verification

The launcher switch **Fallback translations** defaults on for both profiles. Set
`-Dexilecraft.optimize.fallbackText=false` to disable the two client hooks. The hooks
require Superb Warfare 0.8.9.2. At reload apply time a temporary set indexes equal strings.
The fallback gets its own immutable map with exactly its original order, values, components
and writing direction. Changes to the active dictionary cannot alter it. Unknown language
implementations, lazy maps and editable fallback storage bypass sharing. This costs a
temporary index and a rebuilt map during reload. The cold sharing step took a median
222 ms for English and 245 ms for Spanish in the isolated replay, with no per-frame work.
The separate chemistry parser change is common to client and server.

From the repository with Java 21, the cached ModDev libraries and the .7 client
`5724fe596b2b` in `GAME` (the path to `.minecraft`), run

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-shared-text.sh "$GAME" --measure
```

Omit `--measure` for the short correctness suite. It transforms the pinned listener and
ClientLanguage offline, exercises three publications each way and checks the real parser.
The option tests in `tools/perf/options` cover both profiles, opt-out, missing and mismatched
pins. For the parser baseline compile MakeupData from `a94b8d46e` ahead of the packaged
classes and run CheckMakeupRows with argument `false`. For the combined case retain
`MakeupData.base()` in the same JVM before CheckSharedText. Use the old parser with
sharing off and the new one with sharing on.

Verify on the next authorized combined client run with the switch on and off. Check English,
another locale, a changed resource pack, fallback tooltips and chemistry lines across reload.
Record total reload time, settled heap, process footprint and pauses during matched living
visits. Keep the 8 GB hardware target experimental.
