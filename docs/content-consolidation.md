# Standard and Compact consolidation for .8

[Shared Variant Data](variant-data.md) supersedes the furniture experiment below. The current client shares eligible leaves in all namespaces, with `-Dexilecraft.optimize.variantData=false` as the control.

[#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [paired release checks](https://github.com/cybersicilian/exilecraft/issues/3750)

Build exile_core and exile_compat together. Verify the client mixin list, pack index and identical
unload.json on both clients and server. Keep the ordinary Java 21 control. No removals are enabled.
A 6 GiB target needs whole-process measurements in alive play, including the second visit.

## Independent experiments

Set one JVM property at a time, then repeat with the passing combination in both profiles.
Remove the switches and restart for rollback. These switches default off.

| Property | Scope and check |
| --- | --- |
| `-Dexilecraft.experiment.furnitureLeaves=true` | Every Compat Handcrafted definitions. One matching immutable model per wet/dry pair within a parse. Check distinct blockstates, rotation, UV, placement, water, breaking and custom models. |
| `-Dexilecraft.experiment.recipeScalars=true` | Within the existing recipe text pass, share booleans and exact parsed numbers. Check recipe sync, JEI, negative zero, crafting and datapack reload. |
| `-Dexilecraft.experiment.sessionTextures=true` | Disconnect only. Check the release count and rebind of bundled Superb Warfare overlays/crosshairs and Frontier entity sheets. Skip custom resources, metadata, aliases, dynamic or replaced objects. No in-play eviction or credit for first-visit RAM. |

For existing experiments Standard now accepts `-Dexilecraft.experiment.shared=true` alongside
`-Dexilecraft.experiment.NAME=true`. Compact still accepts the individual switch alone.
Test stateTraits, stateMatrix, smallSelectors, deferredScreens, modelPrefixes, denseFallback and
makeupSymbols separately with their prerequisites and version checks intact. Check Oritech menus,
first-open latency, model lookup, mod translations, chemistry and state transitions.
Use the shared flag for Standard texture tracing with the existing frame recorder. Keep diagnostic
runs separate from timing. Do not turn on Compact mode to test Standard.

## Cut audit and private trials

1. Run each client and a dedicated server with `-Dexile.unload.audit=true` in separate fresh
   directories. This considers every namespace in the generated table, honors keep and refuses
   nothing. The file config/exile_compat/unload-reached.txt is append-only. Exercise creative tabs,
   menus, dimensions, existing builds on copies, crafting, reloads, saves and rejoining.
2. Run `python3 -B tools/perf/consolidation.py logs/exile-blockstates.tsv` with the path to the census.
   Add `--standard FILE --compact FILE --server FILE` with the three audit captures. The ranking
   covers the reported largest blocks only. State counts do not translate directly into RAM.
3. Verify build, pack, table digest and run coverage independently. Check references in code,
   tags, recipes, models, structures, saved worlds, scripts and integrations. Missing holder reads
   cannot establish safety. Audit output alone never authorizes removal.
4. Only for disposable paired QA, add `--reviewed-sha256 HASH --trial-id namespace:path` to
   print an exact-ID config for review. Use an identical copy on both clients and the server,
   with auditing off, in new isolated worlds. Reject on any lost content or registry mismatch.
   Restore the unpruned config and discard test worlds. Never apply a trial to existing saves.
   Keep crops, whole jars and all other registrations intact. Preserve existing Every Compat exclusions.

## Verification

Run `bash tools/perf/check-consolidation.sh /path/to/staged/.minecraft` with the generated
Every Compat cache. An optional absolute Java 25 home repeats the fixture with compact headers
off and on. Full runtime compatibility, class loading and metaspace require separate validation.

After the Mac hold lifts, compare matched .7 and .8 controls, single changes and combined trials
using two alive visits per process. Record peak and settled footprint, post-GC live heap, native
and graphics allocations, pause time, frame-time tails and load/reload latency. Test shaders off
and on, custom packs applied, changed and removed, repeated F3+T, animated gear, vehicles, bosses,
tooltips, containers, movement and reconnects. Check visuals against control captures, registry
identity, logs and old-world compatibility. Keep any unproven or regressing path off.
