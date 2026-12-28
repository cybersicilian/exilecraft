# Nightly .8 geometry memory

Both profiles can keep unused models smaller. The target is an 8 GB **computer** under
[#3709](https://github.com/cybersicilian/exilecraft/issues/3709). See [memory budgets](memory-budget.md)
for the rest of the process, the managed client and the live test plan. The Compact .7 run on
27 December reached 8.81 GiB median process footprint in the first minute on a unified-memory
Mac. That window includes a death and the rejoin reached a death screen. It does not establish
playability. None of these isolated Java measurements should be subtracted from that footprint.

## Which mods hold the geometry?

The .7 primary-namespace scan found 79,072 cubes. Three mods supplied 66,939. The last column
measures the added heap after opening all the previously packed models of one mod, with the others
held constant between collections. The values depend on order and JVM noise.

| Mod | Cubes scanned | Heap added on expansion |
|---|---:|---:|
| Superb Warfare | 33,954 | 23.85–26.78 MiB |
| CelesTech | 19,796 | 23.06 MiB |
| Exile Frontier | 13,189 | 12.11 MiB |
| NTGL | 2,107 | 2.72 MiB |
| CGS | 1,276 | 0.95 MiB |
| Oritech | 1,181 | 1.54 MiB |

GeckoLib 4.9.5 builds the mesh as usual. After a successful bake, the hook packs the cube lists
before the cache publishes them. A model retains its own mutable bones and locator extensions.
The first list access puts all cubes back and releases the compressed data. Accessing the model
again does no more decoding. No global eviction, file reads or second bake on the render thread.
Storing the parsed tree instead took more heap in an initial test and required repeating the bake.

Only the built-in factory and audited mod sources qualify. Models outside 16–2,048 cubes and
unsupported face layouts keep their original lists. In the replay 374 of 812 models qualified.
The scratch buffer is bounded to 475 bytes per cube. LZ4 uses the Java implementation already
in Minecraft. The test checks all 73,556 packed cubes and 1,414,472 vertices, including raw
floating-point bits, UVs, missing faces and identity sharing between corners. It exercises concurrent
first access, mutation, independent reloads, custom factories and pack overrides.

| Retained heap increase in the model replay | Previous | Packed |
|---|---:|---:|
| Before model use | 117.03–117.04 MiB | 44.06–46.93 MiB |
| After opening a seeded quarter of the files | 117.04–117.05 MiB | 68.83–71.69 MiB |
| After opening every model | 113.63–113.64 MiB | 113.67–113.68 MiB |

Two pairs of fresh JVMs used Serial GC and a 384 MiB heap, before and after adding the default-on switches. The baseline's drift shows the
noise in process-wide heap deltas. The seeded sample illustrates partial use. A real route may
load a different mix. Expect negligible savings after every mesh has been accessed. First access
to a packed model took 1.38–1.76 ms at p95. The slowest observations were 8.59 and 12.37 ms in these low-priority replays. Check simultaneous first
draws in inventory and combat, especially on a slower CPU. Packing adds temporary allocation
and CPU during reload. No frame-rate improvement or whole-game peak reduction is established here.

## Punchy geometry

Punchy 3.2c also reads every geo file for its own bone lookup. The .7 scan of 731 archives
including nested dependencies found no rp_geo_map.json file and no other class calling the
direct getGeoModel method. With no mapping files, defer bundled resources until requested.
A direct lookup uses Punchy's own parser once, including negative results. A mapping file
anywhere restores the eager path. User overrides and unfamiliar suppliers stay eager. Reload
replaces the lookup table. Punchy Moves, mod selection and export compression are independent.

In fresh JVMs the initial scan opened 812 files before and zero after. Cumulative thread
allocation fell from 421.58 to 0.24 MiB. Retained heap fell from 4.77 to 0.08 MiB. The offline
manager holds the source index on both sides, so live resource retention can differ. A separate
full traversal matched 19,102 bones and tested overrides, mappings and failed parse caching.

## Repeat and disable

Run `tools/perf/check-geometry.sh "$GAME"` with Java 21, the cached NeoForge 21.1.267 ModDev
artifacts and the .7 managed .minecraft directory. Use the local agent-check wrapper where
installed. The tests use the pinned jars, a logger stand-in, simulated packs and direct hook
calls. They do not simulate mixin transformation or third-party factory registration. Counts
are pinned to the measured corpus. The animation control logs the four existing .7 parse errors listed in [memory budgets](memory-budget.md#nightly-8-mod-loading-and-effects). Recheck the consumers, version gates and limits on upgrades.

| JVM property, default true | Set false to disable |
|---|---|
| `exilecraft.optimize.geometry` | Cold mesh packing |
| `exilecraft.optimize.animationKeys` | Linear animation key sharing |
| `exilecraft.optimize.punchyGeometry` | Deferral of unmapped Punchy geometry |

The diagnostic overrides `-Dexilecraft.eagerMeshes=true` and `-Dexilecraft.eagerPunchyGeometry=true`
take precedence. Neither changes the JSON streaming switch. Verify both profiles with the next
combined build, including F3+T twice, a custom pack, different weapons, Frontier bosses and
CelesTech machines. Compare matched joins, active gameplay near new models, post-GC heap,
paging and frame stalls on 8 GB Windows hardware before revising player requirements.
