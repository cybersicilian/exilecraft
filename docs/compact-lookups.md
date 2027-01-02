# Compact model names, translations and chemistry

For the current model index, see [Shared Variant Data](variant-data.md). Set `-Dexilecraft.optimize.variantPaths=false` to isolate the original directory-prefix experiment below.

[Memory #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Nightly .8 #3750](https://github.com/cybersicilian/exilecraft/issues/3750)

Three independent opt-in trials run only with `-Dexilecraft.compact=true`. Add one JVM property before startup. Remove it and restart to restore the normal profile. None changes the heap cap, server protocol, saves, item IDs or graphics settings.

| Property | What changes | What stays in place |
|---|---|---|
| `-Dexilecraft.experiment.modelPrefixes=true` | In the existing [model file index](model-files.md), one byte encodes a leading `block/` or `item/` inside a qualified model name. That saves five or four bytes per match. | Only validated ASCII paths participate. Bytes 0 and 1 are outside the path alphabet. Lookup compares the original directory and full suffix. Enumeration restores the exact path. Unknown suppliers, metadata, overlay ordering and blockstate lists keep their existing behavior. |
| `-Dexilecraft.experiment.denseFallback=true` | The [fallback text](shared-text.md) hook builds the detached English snapshot in an ordered fastutil table, exposed through an unmodifiable map. It still reuses the same pooled key and value objects. | The primary language remains untouched. Existing bypasses apply. Restrict to 4,096 through 1,000,000 entries and skip when the estimated cost of two reference arrays and one link array approaches the cost of individual entries. The estimate assumes four-byte references and uses the actual power-of-two capacity. Verify lookup cost and reload peak separately. |
| `-Dexilecraft.experiment.makeupSymbols=true` | Equal symbol strings across different element rows share one reference during the private chemistry parse. The temporary dictionary expires after parsing. | Existing whole-row sharing, symbol order, duplicates, row identity per distinct input, compounds and overrides are unchanged. |

The model trial works on filenames owned by Exilecraft. The JDK ZipFS central directory and lookup nodes remain live for resource and class access. Adding another table beside them would increase retention. The Java 25 compact-header comparison is a separate lab trial. Java 21 remains the baseline.

## Checks

Use the existing Java 21 caches and a private game directory with the installed client JARs and generated Every Compat resources. The checks run offline. Wait for the shared machine to be available before any measurement.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-model-files.sh "$GAME" --prefixes
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-shared-text.sh "$GAME" --retained
```

Omit the last argument for functional checks. Model checks exercise resource overlays, hash collisions, exact directory boundaries, unknown suppliers, metadata, reads after changes, deletion, order and reload. The extended run compares every model's bytes and ID digest. Language checks exercise translated values, immutability, insertion order, capacity fallback and actual listener reloads. The chemistry check compares every symbol sequence with its JSON input. On the pinned .7 data the same 45,140 IDs and 1,470 distinct rows held 8,639 symbol objects with the .8 row pool alone and 124 with symbol sharing.

Each extended replay uses fresh processes in off/on/on/off order with the existing optimizations enabled. Compare the median post-collection heap across like cases. The replay measures isolated heap, not client RAM. JVM collection calls belong only to offline fixtures.

For [matched play](play-measurements.md), compare the same package, heap, helper, resolved flags, world, route and cache state. Record both living visits, pauses and the whole-process physical footprint. Include each switch separately and all three together. The combined delta against the unchanged control accounts for overlap. Compare Java 25 headers off and on separately at fixed application settings. Do not sum deltas from different JDKs, heaps or visits. Reject incomplete runs and report regressions.
