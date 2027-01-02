# Memory budgets

See [Shared Variant Data](variant-data.md) for the pack-wide lookup, furniture and tag comparisons. The process budget still needs verification in play.

The target in [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) is a computer with **8 GB total
system RAM**. Heap, native allocations, graphics, the operating system and other processes must fit together.
The older tests below use an 8 GiB Java heap on larger machines. Multiplayer and singleplayer need separate
verification. We have not established an 8 GB minimum requirement.

## Nightly .10 Client and Seattle Checks

[#3838](https://github.com/cybersicilian/exilecraft/issues/3838) keeps Compact multiplayer at
4096 MiB and the Seattle dedicated JVM at 8192 MiB. Keep Standard and custom preferences intact.
The completed release checks the effective client Core for all three launcher capabilities.
Missing Compact support makes the launcher fall back to Standard. The dedicated installer checks
the five managed data packs, including House of Boul. Use the matching supervisor and operator
kit before staging. The old installer rejects five packs during unpacking. Keep the .9 supervisor
and archive together for rollback.

Use the release owner's serial queue after clearance. The Standard solo run cannot verify this pair.
Use a disposable Linux host with Seattle's Java 21, CPU and memory limits, its view and simulation
distances, and a private simulation. Recheck available disk, the 14 GiB staging minimum and room for
the stopped world plus 1 GiB. Preserve live data and review removed blocks and items on a copy.

1. Capture one isolated supervisor session from startup through clean shutdown. Set
   `JDK_JAVA_OPTIONS=-Xlog:gc+init=info` only for this test. Keep raw stdout and stderr together
   without a service log prefix. Require two empty probes, then the expected archive digest.
2. Use the [managed recorder](play-measurements.md#matched-feature-tests) on the matching Compact
   client. Include title, join, a minute of active play, disconnect, rejoin and a second active
   minute. Exercise the new town and machine interfaces, leave normally and verify a clean save.
   Record the server archive SHA-256 in `exercise.json`. Keep raw logs and the recording private.
3. Run `python3 -B tools/perf/check_release.py "$PACK" "$LABEL" "$OUT" "$CONSOLE" --java "$JAVA_HOME/bin/java"`
   with the publisher's exact label. It derives both hashes from the same archive, checks the captured
   JVMs and reports each visit's heap, process footprint, frame timing and pauses. Two or more full
   collections in a play window flag memory pressure for review. Missing post-GC data stays null.
4. Review server tick times, native memory, GC stalls, simulation health, saved data and restart
   separately. A rehearsal does not establish live Seattle capacity, singleplayer performance or
   suitability for an entire 8 GB machine. Keep the release on hold if evidence is missing.

## Nightly .8 priority for both clients

The .8 source targets lower memory at startup, reload and world entry in both Standard (Normal) and
Compact. Keep the .7 server handshake, saves and content. The following isolated Java 21 replays
use the same .7 client files (`5724fe596b2b`, 444 active JARs, Distant Horizons parked) on the Mac.
The first two rows are median **retained heap increases** across three fresh processes per case.
The archive row records the original .8 plan with 93 staged files. See the
[updated staging comparison](compact-archives.md#one-archive-channel-per-copy) for the 128-file
tier and the tradeoff between temporary allocation, retained heap and file handles.
The last row counts decoded base pixels. These tests measure separate workloads. Do not add the rows
or infer a system RAM minimum, frame rate or GPU allocation from them.

| MiB | Standard .7 | Standard .8 | Compact .7 | Compact .8 |
|---|---:|---:|---:|---:|
| [194 nested archives](compact-archives.md) | 254.37 | 34.58 | 62.55 | 34.62 |
| AzureLib animation and model load | 268.36 | 4.29 | 50.96 | 4.29 |
| 91,779 static block and item PNGs | 691.14 | 691.14 | 169.23 | 103.35 |

Both profiles use deferred model paths, Decocraft editor image exclusion (3.0.11), per-scan Carry On
name reuse (mod version 2.2.6), streamed GeckoLib JSON and shared linear keys for eleven
bundled namespaces (GeckoLib 4.9.5).
Both skip empty seasonal color override allocations and compress the detached Punchy 3.2c
export map from 1,024 entries up. The offline checks exercise late tint registrations, selector
misses, small-map fallback and an independent, editable export in both modes.
Standard still has its own heap, view distance, shaders and Distant Horizons controls. Check the [archive
storage and file handle tradeoff](compact-archives.md) before changing launcher defaults.

AzureLib 3.2.10 was also baking GeckoLib resources. The .8 filter checks both namespace and source
pack before skipping a second bake. Of 722 animation and 812 geometry files, 139 and 39 respectively
still reach AzureLib's own filtering. The actual AzureLib consumer, Mobs of Mythology, retains both
caches. Overridden resources and unknown suppliers pass through. The audit scanned 731 archives
including nested dependencies for direct class references. Recheck reflective consumers on upgrades.
Use `-Dexilecraft.keepAzureCopies=true` to bypass our filter. The offline replay uses the real parsers
with a synchronous executor, a resource manager backed by the installed JARs and a logger stand-in
because live component registration is unavailable. It checks the first mod ID per JAR. It does not
simulate mod initialization, nested asset packs, concurrent load peaks or resource pack priority.

Standard preserves the original base pixels by default, including for oversized CelesTech and
Superb Warfare assets. The proposed 512 pixel cap reduced detail and was removed from the
built-in profile. A custom profile can still explicitly set `bundled_sprites.standard`.
Compact targets a 128 pixel
maximum, a 16 pixel minimum and up to three detail steps before further size limits. Coverage,
divisibility and aspect ratio checks can stop reductions earlier. These copies may look softer.
Original render textures, custom constructors and animation sheets except the two Ichor strips
below stay intact. User packs keep
their previous policy. `bundled_sprites` in `assets/exile_core/perf/profiles.json` is optional for
existing overrides. `-Dexilecraft.fullAtlas=true` skips base rescaling in either mode. The PNG
replay uses the NeoForge loader for each valid primary-namespace block or item PNG without a
metadata sidecar. The base count excludes animations, generated assets, mip chains, stitching and driver overhead.
[Native image retention](static-sprite-memory.md) covers mip chains separately for both profiles.

### Sable block physics

In both .8 profiles Sable 2.0.6 still applies all definitions and overrides in their
original order. Each property write looks for an existing result with the same references
in all slots. A miss copies the old row before applying the change. Each loading
thread keeps only 16 weak references. There is no lookup on physics reads. Use the
launcher's Block physics switch or `-Dexilecraft.optimize.sableProperties=false` to
restore per-state arrays. The dedicated server is unchanged.

`tools/perf/check-physics-rows.sh /path/to/.minecraft` weaves Sable's state mixin with
and without sharing. It keeps the NeoForge ID hook active, uses the installed light,
super light, half volume and quarter volume definitions, and substitutes a small
registry and a double-slab predicate for live game data. The .7 input gave 2,847
unique names explicitly listed in six block tags. Applying vanilla state counts to
these stairs, slabs, fences, gates, doors and trapdoors gives 125,074 simulated states.
They retained three final rows instead of 125,074. At 48 bytes per eight-slot array
with compressed pointers, the difference is about 5.7 MiB. Serial GC with Java 21
and tier 1 compilation gave 6,004,968 versus 2,552 bytes of net heap growth after
collection. Total thread allocation was similar at 40.40 versus 40.41 MiB. An earlier
prototype cloned on every call and was dropped. This excludes generated tags
and indirect entries. Runtime counts and rule layering will vary. Temporary copies
can still be allocated on reload. Check physics after a join and reconnect with
different rules and compare time and heap on the combined client under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).

### FerriteCore property layouts

The Property layouts option on both clients targets FerriteCore 7.0.3.
During construction, a 512-slot weak table looks for the same property objects at
the same indices in the same indexing mode. Only the list of immutable keys and
the private reverse lookup are shared. The exposed property set and block state
matrix stay independent. Use `-Dexilecraft.optimize.propertyLayouts=false` to compare.

Run `tools/perf/check-property-layouts.sh "/path/to/.minecraft"` with Java 21,
ModDev and a populated Every Compat resource cache. This uses real FastMap bytecode
and models property domains from complete grids of variant keys in generated Every
Compat files and top-level mod jars. These files omit some actual properties.
The test uses synthetic Boolean and integer properties, separately reusing objects
with the same name and width everywhere and giving each definition its own objects.
These are sensitivity tests. Only a real launch can show which objects are shared.

| .7 inputs, 29,609 grids and 936,478 simulated rows | Original | Shared |
|---|---:|---:|
| Repeated properties, retained MiB | 17.33 | 12.51 |
| Distinct properties, retained MiB | 52.85 | 52.81 |
| Repeated properties, constructor allocation MiB | 47.01 | 48.81 |

The distinct case kept 29,609 separate layouts. One run added 29 ms of construction
CPU time with repetition and 45 ms without it. Check actual startup, lookup speed,
state cycling, registry sync and reconnect on both clients under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).

### Block shape caches

Compact and Standard use **Block shapes** with FerriteCore 7.0.3. Disable it with
`-Dexilecraft.optimize.shapeCaches=false`. FerriteCore shares collision shapes and arrays.
At the end of cache initialization, Exile Core also shares matching records. All eight fields
must match, including the same collision shape and the same shape object at every face.
Light, skylight, solid render, full block, large collision and all support flags must agree.
The implementation never combines block states. It skips absent caches, unexpected layouts
and classes missing FerriteCore's accessors. A 1,024-slot weak table probes at most four
slots and has no role in rendering or physics reads. Reload still constructs fresh records.

`tools/perf/check-shape-caches.sh "/path/to/.minecraft"` uses Java 21, cached ModDev
dependencies and the installed FerriteCore, Copycats and ModernFix jars. It weaves the actual
mixins, verifies ordering, then replaces world-dependent construction with synthetic fields.
FerriteCore runs its real pre- and post-processing. The table shows additional retained heap
after collection in a replay of 125,074 initialized states, excluding the state objects themselves.

| Inputs | Original records | Shared records | Original MiB | Shared MiB |
|---|---:|---:|---:|---:|
| 16 repeating records | 125,074 | 16 | 6.20 | <0.01 |
| Unique synthetic light integers | 125,074 | 125,074 | 8.59 | 8.62 |
| Extra field added by another mod | 125,074 | 125,074 | 7.16 | 7.16 |

The extra-field test uses the repeating input with a larger record. The unique test deliberately
uses out-of-range light values. There is a cost at initialization. With Serial GC and `-Xbatch`,
one run took 18.4 → 30.6 ms for repeating records and 27.8 → 59.0 ms for unique records.
The real frequency of matches is unknown. ModernFix builds caches on demand, and the .7 Compact
recording did not sample any allocations of the cache object itself. Do not multiply by the
registry size. In the combined .8 client compare retained cache counts, reload and frame times,
check stairs, waterlogged slabs, supports, Copycats and moving ships for lighting and collision,
and revisit the same area after rejoining. Use the same route and profile with sharing off.

### Combining shapes

Both options are client-only and independent. **Shape unions** (`voxelJoins`) uses
one set of callbacks per voxel join on NeoForge 21.1.267. It visits cells in the
original order and preserves empty bounds. Only the four vanilla merger classes
and Lithium's double pair list use it. Other implementations, including subclasses,
keep the original traversal. **Machine shapes** (`voltaicTurns`) reuses Voltaic
1.2.2's intermediate quarter turns when building all four directions. It keeps
custom shapes, vertical inputs and modified direction tables on the original path.
Neither change keeps traversal state between calls.

Run `tools/perf/check-voxel-joins.sh "/path/to/.minecraft"` with Java 21 and cached
ModDev dependencies. The replay uses the six Lithium 0.15.4 shape mixins for merging,
matching, specialized shapes and precomputed arrays. It calls the installed Voltaic,
Electrodynamics and Nuclear Science definitions with a standalone equivalent of
`Block.box`. It checks 54,000 joins against the original method, including all 16
Boolean operations, compares bounds, occupancy and operation order, and covers a
nested join and a custom merger. Check the four ordered box captures against each other.

| Rebuilding 26 Electrodynamics and 13 Nuclear Science directional shapes | Allocated MiB |
|---|---:|
| Original | 2,735.07 |
| Only Machine shapes | 1,372.20 |
| Only Shape unions | 309.53 |
| Both | 160.69 |

These are cumulative thread allocations over one pass after warmup with the .7
inputs. They overlap. They do not measure retained memory, startup time or FPS.
CPU time varied with merger and size. Some small Lithium cases took longer.
Disable either through the launcher or `-Dexilecraft.optimize.KEY=false`. In the
combined client check loading, rotating, selecting, walking into and mining these
machines in each orientation, then reconnect and reload. Compare frame times and
whole-process memory in both profiles under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).

### Registry tags

Both .8 clients use **Registry tags** on NeoForge 21.1.267. The reverse map starts at
the holder count. Per-holder lists start with two slots. Identical sequences of tag key
references, including order and duplicates, can share one immutable set during that bind.
The scratch index has at most 16,384 slots and is discarded with the registry update.
A hash collision only loses a sharing opportunity. Tags outside the batch still use
`Set.copyOf`. Use `-Dexilecraft.optimize.tagSets=false` to compare.

Run `tools/perf/check-tag-sets.sh "/path/to/.minecraft" pack-run/server/dynamic-data-pack-cache`
with Java 21 and cached ModDev dependencies. The second argument is optional. Results below use
the .7 client jars and local generated data. The workload unions valid direct IDs, including
optional entries. It omits nested tag expansion, conditions, removals and pack precedence.
It exercises the real registry, holder and named tag classes in separate JVMs with Serial GC
and tier 1 compilation. Each rebind follows a reset. Allocation measures the binding thread.
Retained heap is the change after full collection with the registries and named tags already present.

| Workload | Tagged holders | Allocation MiB, stock → shared | Retained MiB, stock → shared |
|---|---:|---:|---:|
| Items | 44,880 | 19.81 → 9.28–9.30 | 1.95 → 1.06 |
| Blocks | 45,749 | 21.22 → 11.77–11.79 | 2.46 → 1.51 |

The ranges cover two runs with different identity hashes. The replay checks both directions of membership, iteration order, equal but distinct keys,
duplicates, untagged entries, immutability, invalid owners and rebinding. This is an offline
workload. On the combined build check server tags, recipes, mining and a second join with
changed data in both profiles. Record the live heap, pauses and whole process separately.

### NeoForge block state IDs

Every Compat alone contributed 727,125 of the 2,396,560 block states in the 18 December
server census. Both .8 clients keep NeoForge 21.1.267's forward list and registration order.
They store a reverse ID hint on each state and check object identity in the list before using
it. Clearing or changing order cannot give a new state an old state's ID. A non-append write
restores the original reverse map before handing control back to NeoForge. Other ID maps and
the dedicated server are unchanged. Use `-Dexilecraft.optimize.stateIds=false` to disable both hooks.

Run `tools/perf/check-state-ids.sh` with Java 21 and the cached ModDev classpath. It weaves the
real registry and BlockState mixins offline, then substitutes a minimal state body to avoid
game startup. At the census count, the reverse table stayed at 1,025 slots instead of
4,194,305. The two fixtures cover different object layouts under compressed pointers.

| Java 21 registry replay | Retained after collection | Allocated during registration |
|---|---:|---:|
| Original registry | 79.37 MiB | 132.96 MiB |
| New ID costs eight bytes per state | 65.55 MiB | 87.26 MiB |
| New ID fits existing padding | 47.32 MiB | 68.97 MiB |

Allocation includes short-lived buffers. Shuffled lookup timings varied across runs on the
shared host, so use a matched in-game test for frame time. These fixtures measure the list, map and simplified
states together. Actual object layout depends on the other active mixins. The older census
sets the workload size only. For [#3709](https://github.com/cybersicilian/exilecraft/issues/3709),
check the combined .8 state count, registry sync, chunk decoding and in-process reconnect in
both profiles before making any claims about total RAM.

### Nightly .8 mod loading and effects

These comparisons use the same .7 inputs as above. They represent different memory costs.
The Java 21 checks call the hooks directly, outside the game and without a mixin transformation.

| Isolated workload | Before | .8 Normal | .8 Compact |
|---|---:|---:|---:|
| 839 GeckoLib JSON files, cumulative thread allocation | 889.53 MiB | 646.47 MiB | 646.47 MiB |
| 258 animation files, median retained heap increase | 42.36 MiB | 33.45 MiB | 33.45 MiB |
| 4,175 static particle PNGs, decoded base images | 38.05 MiB | 38.05 MiB | 19.17 MiB |
| Two animated Ichor strips, decoded base images | 32 MiB | 32 MiB | 2 MiB |

The first two rows measure one shared code path. The loader now passes a UTF-8 reader to the
same Gson adapter, avoiding a complete string copy for each animation and geometry file. The
allocation probe warms the adapter, counts allocations around each parse with ThreadMXBean
and compares the ordered JSON serialization outside the count. Both readers produced identical
output on all 839 files. Use `-Dexilecraft.fullGeometryStrings=true` to restore the original reader.

The key comparison isolates the nine additions to Core and Frontier. CelesTech, Superb Warfare,
NeoVitae, NTGL, Oritech, Iron's Spells, Mowzie's Mobs, CGS and Terramity now use the same
per-file sharing. The baseline loads these nine without sharing. Three pairs of fresh JVMs
(1 GiB heap, two processors) released the temporary GeckoLib constant cache before measuring
retained heap. All 344,130 key positions survived. The 222,287 replacements match on raw duration
bits and endpoint identity. That count includes the first immutable copy of each unique linear key.
The replay uses GeckoLib's parser with a logger stand-in. Both sides logged the same four existing
clip errors (`attack_single`, `supernova`, `animation.qbz_95.edit`, `animation.vector.edit`).
The custom pack control bypassed both changes. Recheck the client consumers of easing arguments
when updating mods. The .7 audit covered 731 archives, including nested JARs.

Compact uses the existing `compact_sprites` limits on selected built-in effects. The particle
test stitches primary-namespace PNGs without sidecars at mip level zero. That subset went from
4096 × 4096 to 4096 × 2048 in Minecraft's stitcher. The live atlas also has generated and
pack-specific inputs. The Sift's two strips retain all 64 frames, eight-tick timing and interpolation.
Each reduced frame matches Minecraft mip 2 pixel for pixel, with coverage checked per frame.
Expect softer particles and Ichor in Compact. `-Dexilecraft.fullEffects=true` disables these
two reductions. Standard keeps the original particle loader and full-resolution strips.

### Shared frame loops

Both profiles apply three client changes from the two .7 Compact visit traces. The first visit
included the death overlay. The second opened to that overlay. The traces identify allocation
sites to investigate. Sample weights do not establish how much live memory the changes save.

| Mod and site | Change | Allocated MiB per million calls | Median ms per million calls |
|---|---|---:|---:|
| CelesTech 0.601.2 sky sprites | Reuse one immutable key per texture, excluding seeded textures | 22.89 → <0.01 | 10.19 → 6.28 |
| EntityCulling 1.12.2 dynamic block entity checks | Publish rule order when a rule is registered, evaluate fresh on each query | 30.52 → <0.01 | 29.53 → 5.13 |

AmbientSounds 6.3.11 reads the same six directions for the length and index in its pocket
scanner. It now reuses a private array. The offline check verifies that both original calls
only read the array and both redirects apply. No audio behavior or scan limits change.

Run `tools/perf/check-frame-loops.sh "$GAME"` under `~/.local/bin/agent-check --` with Java 21,
Python 3 and the same cached artifacts as the other checks. This uses Sponge Mixin and
MixinExtras on the installed mod classes in an isolated JVM. It bypasses live mod discovery,
substitutes a key sink for drawing and uses simple stand-ins for entity classes. It checks all
32 texture keys, the separate seeded path, duplicate and late registrations, type filtering,
rule order and short circuiting. The table reports one run with one warm-up and three measured
rounds, including method handle overhead. Timings vary. These are loop costs, not FPS or RSS.

Use `-Dexilecraft.originalFrameLoops=true` to disable all three before startup. In the next
combined build compare frame times, GC and allocation stacks on matched alive-player routes,
including night sky, underground sound transitions and a busy block entity area. Verify moving
entities, dynamic visibility exceptions, procedural textures and resource reload in both profiles
under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).

### Lossless texture sharing investigation

The offline loader check verifies every Standard base pixel and the original loader on rollback.
It groups images by dimensions
and a SHA-256 digest of every decoded RGBA channel, including transparent pixels, separately for each .8 profile.
Of 91,779 eligible PNGs, repeated copies beyond the first accounted for 2,317 images (8.50 MiB)
in Standard and 2,320 (2.34 MiB) in Compact. These are raw base pixels across files. Actual
atlas residency and GPU savings depend on resource selection, packing and mipmaps.

Keep the audit offline. NeoForge 21.1.267 SpriteContents exposes mutable image data and closes
its own mip chain. Sharing a buffer could couple separate edits or leave an invalid image after
reload. Identical pixels also need independent IDs for resource pack overrides.

A separate inventory of the .7 Standard 445 top-level JARs found 1,496 byte-identical repeats
among 29,329 distinct PNG paths outside block/ and item/ with no metadata sidecar. Counting
width × height × 4 per extra copy gives 59.55 MiB if all are decoded together. NeoVitae's
parallax backgrounds account for 21 MiB across three groups of eight 512 × 512 images.

### Guide layers and damage overlays in .8

Both profiles redirect just the two Modonomicon 1.123.1 background reads in
`BookCategoryNodeScreen.renderBackgroundParallaxLayer`. NeoVitae 1.1.54's seven guide chapters
reference 21 of the 24 files above. Their three groups of seven byte-identical PNGs need three
distinct texture IDs across all chapters. This avoids up to 18 MiB of base pixels on a cold tour of
the guide. Already loaded textures stay under Minecraft's control. No atlas changes are involved.

Each reload invalidates the old redirects before preparing a new immutable map. Only bundled
`mod/neovitae` files without metadata and at most 256 KiB qualify. The first eligible layer is
compared byte for byte to its peers. Overrides, metadata-only packs, filtered paths, failed reads
and changed bytes keep their own names. A failed barrier leaves redirects off, and an older
reload cannot overwrite a newer selection.

Frontier's fallback for shader packs or an unavailable boss shader generates a cutout when a bone
first needs that damage level. A 1024 × 1024 cutout has 4 MiB of RGBA pixels. The Boss damage
option (`damageSheets`, both profiles) now retires unused levels after a full idle interval.
Every 30 seconds after rendering, forget usage marks and release only owned levels untouched
since the previous check. A level used in the current frame stays active. Logging out or
reloading clears the cache. Returning to an evicted level decodes it again. With Boss damage
off, all eight levels load together and stay until reload. The native boss shader is unchanged.

Release painted pixels (`uploadOnly`, Compact by default) also releases the private CPU image
of each on-demand cutout after synchronous upload. Off or queued uploads keep a DynamicTexture.
To test actual uploads, append `--gl` to the command below in a desktop session. This separate
test uses a hidden OpenGL context with only the missing-texture singleton stubbed. On macOS
both profiles matched all pixels and deleted idle textures on 752 uploads from the .7 Frontier
jar. Those uploads passed 639,631,360 bytes in sequence. Compact held no CPU canvas after each
upload. Standard held one until eviction. These are cumulative test bytes, not process savings.

Run `~/.local/bin/agent-check -- bash tools/perf/check-texture-reloads.sh "$GAME"` with the Java
setup below. This offline test weaves the real guide class, alternates pack selection through
Minecraft's reload manager 20 times per profile, and checks failed and overlapping reloads.
It compares 94 maps × eight levels pixel for pixel, checks 20 custom overlay replacements
and verifies sparse cleanup. Filtered and missing-file warnings are intentional. The test
substitutes the GPU upload and missing-texture singleton. These figures are pixel counts,
not measured process savings.

For [#3709](https://github.com/cybersicilian/exilecraft/issues/3709), build Core and Frontier
together. In each profile tour all categories, override `alchemy_array_base.png` and only the
metadata of `altar_base.png`, then reload and remove the pack. Check each chapter independently.
Repeat F3+T with a damaged boss, replace its `_cracks.png`, toggle shaders and confirm the
original art returns on pack removal. Leave the boss out of view for two 30-second intervals,
return, disconnect and rejoin. Check first-use stalls, stale textures and graphics residency.

### Repeating the .8 checks

With Java 21, the cached NeoForge 21.1.267 ModDev client artifacts and matching LWJGL natives,
run `tools/perf/check-client-memory.sh "$GAME"` from the root under `~/.local/bin/agent-check --`
where installed. GAME is the absolute .7 instance's .minecraft directory. The installed cache
filter comes from its exile_core.jar. The candidate comes from source. The sprite control uses the
same configuration without the optional bundled budgets. Repeat the [archive test](compact-archives.md#repeat-the-archive-check)
separately. Add `--effects-only` after the game path for the animation and effects subset.
The sample counts and stitch dimensions are pinned to the .7 corpus. Re-audit when it changes.
Keep test classes out of mod and game directories.

In the next requested combined build check atlas dimensions, F3+T reload, distant and close-up
machine surfaces, weapon icons, thin overlays, furniture, mobs, animations, ritual particles,
weapon smoke and flowing and still Ichor. Exercise custom packs,
inventory, recipes and two joins in one process. Match route, resolution and settings within each profile
against .7. Include post-GC occupancy, stalls, process footprint, OS paging and dedicated VRAM on
the target Windows machine. The [8 GB goal](https://github.com/cybersicilian/exilecraft/issues/3709) remains open.

## 8 GB investigation status (2026-12-27)

**Experimental Compact reaches the server, but the 4 GiB heap is still too full for smooth play.**
Both signed-in visits below used Exilecraft 1.1.4 build 105, Nightly `0.1.0-alpha.20261227.6`
(managed digest `d0ee349d7cf4`), Java 21 with G1, four processors and a 4 GiB maximum heap.
The test computer was a 128 GiB Apple M5 Max Mac. The target Windows Ryzen 5 3600 with an RX 580 and
8 GB of system RAM still needs a hardware test.

| Measurement | First visit | Fresh launch without Distant Horizons |
|---|---:|---:|
| Active client jars | 445 | 444 |
| Screenshot dimensions in pixels | 3456 × 2168 | 1708 × 960 |
| Startup to title | 197.899 s | 195.355 s |
| Sampled startup peak, game process | 7.956 GiB | 7.930 GiB |
| Successful connection to in-game | 111.548 s | 75.885 s |
| Sampled connection peak, game process | 9.617 GiB | 8.541 GiB |
| First minute median / peak, game process | 9.691 / 9.767 GiB | 8.535 / 8.550 GiB |
| First minute median used heap, periodic | 4048.0 MiB | 4016.4 MiB |
| First minute median used heap after full collection | 4035.8 MiB | 4011.3 MiB |
| Full collections in first minute | 32 | 25 |
| First minute paused for GC | 48.098 s (80.16%) | 36.433 s (60.72%) |

The game process figures are macOS physical footprint at roughly one-second intervals. Heap, RSS and
graphics allocations overlap. The first-minute windows start at ModernFix's in-game event after player
sync, at 18:04:14.589 and 18:44:04.077 MST. They contain 55 and 58 valid process samples. JFR pause
durations are clipped to each window. Idle time between startup and connecting is excluded. Both windows
include menus. The second operator check confirmed unobscured terrain and HUD at 18:44:57.478.

The first game ended by force quit before disconnect. The second client returned to the server list after
1.514 seconds on its initial attempt and reached the world on retry. These were two separate Java processes.
Both window size and the mod list changed, so the comparison cannot isolate the effect of Distant Horizons.
Neither visit reproduced the original oversized frame. Both logged
[NTGL projectile sync](https://github.com/cybersicilian/exilecraft/issues/3731),
[Sable transport](https://github.com/cybersicilian/exilecraft/issues/3732) and the
[known catwalk mapping](https://github.com/cybersicilian/exilecraft/issues/3638).
See [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) for the measurement record.

### Changes awaiting an in-game comparison

The next Compact client skips the optional Vortex lighting index and effects, reuses registry names during
Carry On wildcard scans and avoids exceptions on Punchy selector misses. It compresses a large, rarely
read Punchy export copy until first access. AzureLib avoids a second parse of built-in GeckoLib resources
from three more mods while allowing custom pack overrides. Eleven additional object textures can use the
existing atlas size and alpha checks. These changes apply to the client and preserve the server protocol.

In isolated tests the 211-rule Carry On scan over 39,249 blockstate resource names allocated 260.31 MiB
originally and 5.83 MiB with name reuse. The median AzureLib load retained 67.40 MiB originally and
55.27 MiB with the extra filtering. Eleven atlas images saved 8.83 MiB decoded. These figures cover
different types of memory and must be measured together in the running game. Check Standard, Compact,
custom resource overrides, Punchy export, lighting, terrain, inventory and rejoining the same server.
Preserve the Exilecraft launcher path and share the game slot with other tests.

The initial Compact optimization shared identical constant, linear keys within each bundled
Exile Core and Frontier animation file in GeckoLib 4.9.5. The .8 changes above extend it to both profiles. A per-file table compares the exact duration bits and canonical endpoint objects.
The cache disappears after each bake. Scripted values, easing curves, events, other mods and custom resource
packs keep their original data. Recheck the pinned version and all readers of easing arguments on upgrades.

In three paired Java 21 runs with the same 136 files, median retained heap for this load fell from 69.45 to
36.62 MiB. The extra work increased total allocation during loading by about 25 MiB. The measured animations
kept all 1,086,003 key positions, durations and values. Sharing reduced distinct key objects to 382,571.
A custom pack control kept every original object. Verify animated mobs, item poses and resource reloads
in the combined build. See also the [archive and model checks](compact-archives.md).

Run `tools/perf/CheckCompactAnimationKeys.java` with Java 21 and assertions enabled. Set `CP` to the
client's GeckoLib 4.9.5 JAR and the NeoForge development classpath, including FastUtil.
From the repository root, use a fresh disposable output directory.

```sh
out="$(mktemp -d)"
javac -proc:none --release 21 -cp "$CP" -d "$out" \
  mods/exile-core/src/main/java/com/cybersicilian/exile_core/client/optional/CompactAnimationKeys.java \
  tools/perf/CheckCompactAnimationKeys.java
java -ea -cp "$out:$CP" CheckCompactAnimationKeys
```

For the next controlled comparison, use the same pinned client and paired server release, account, world, view,
render and simulation distances, and a repeatable route for both regular and candidate profiles. Record OS and
version, CPU, GPU and VRAM, physical RAM, Java and launcher versions, release hashes and effective JVM/graphics
settings. Sample whole-system available/committed memory, swap or pagefile use and graphics memory alongside the
client's physical footprint and heap. Record baseline, startup peak, post-collection retained heap, time to title and
world, GC pause counts and durations, and stalls during a timed route and interactions. Include resource loading,
join, useful play (inventory, recipes, terrain and progression), disconnect, save and rejoin. Record failures and
settings changes, and restore the original profile and user settings afterward. Repeat on real 8 GB hardware before
claiming support, with separate results for dedicated multiplayer and integrated singleplayer. Preserve the full
handshake, registry, progression and save compatibility. Do not lower advertised minimums on the basis of a capped
test or title-screen measurement.

| Workload | Budget | How it is verified |
|---|---|---|
| Multiplayer on an 8 GB computer, [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) | 8 GB of system RAM for the entire machine. Experimental 4 GiB Java heap cap on supported builds. | [Measure two signed-in world entries and ordinary play](performance.md#multiplayer-on-an-8-gb-computer), including process memory, OS headroom and paging. |
| Dedicated server or full singleplayer test | 8 GiB Java heap per JVM | Boot the server and run the integrated client measurement below. |

Singleplayer puts the client and the integrated server in one JVM. Its heap test covers a different workload from joining a dedicated server on a computer with 8 GB installed. Neither heap cap includes the JVM's native allocations, class metadata, graphics memory or other programs. Leave the physical 8 GB target open until the whole machine has been measured.

## Measuring the 8 GiB heap

- **Server:** `pack/tools/boot-test.sh` boots under `-Xmx${BOOT_XMX:-8G}` and writes a GC log to
  `pack-run/server/logs/gc.log`. A boot that only fits with more is a regression. Before 2026-11-29 the boot test
  set no cap, so on the 128 GB dev Mac the JVM could take 32 GB and an over-budget pack would still have booted.
- **Client (singleplayer, the worst case):** Exile Lens runs the whole pack under a cap:

  ```bash
  pack/tools/boot-test.sh                     # installs the client jars into pack-run/client/mods
  cd mods/exile-lens && ../../gradlew runClient -PlensPack=<dir with mods/ and config/> \
      -PlensXmx=8G -PlensGc=<dir>/gc.log -PlensTour=memory
  ```

  `tours/memory.json` makes a fresh world at render distance 12, flies 2,000 blocks through new terrain so chunks
  generate and unload, then waits at spawn. The number that matters is the **live set**, the heap left after a
  mixed or full collection (`->` side of the GC log's pause lines), not the heap in use, which includes garbage
  that has not been collected yet. Headroom is the budget minus the peak live set.

## Last measurement (2026-11-29, M-series Mac, Java 21, G1)

| Case | Heap cap | Live set (after a full GC) | Process (RSS) | Verdict |
|---|---|---|---|---|
| Dedicated server, idle, 167 mods | 8 GB | about 1.5 GB old generation after 2.5 h | 2.9 GB | Fits with room |
| Client + integrated server, fresh world at spawn, 191 jars | 8 GB | **4.1 GB** (three full GCs: 4,097, 4,104, 4,073 MB) | 8.7 GB in world, **14.5 GB peak** while loading | Fits, about 4 GB headroom |
| Dedicated server, full pack (about 580 entries), fresh world, 90 s after Done (2026-11-30) | 8 GB | **3.7 GB** with the memory savers below (3,696 to 3,758 MB); 3,755 to 3,774 MB without | not taken | Fits, about 4 GB headroom |

The 30 Nov server run (#1047) used the same install and seed twice, changing only the FerriteCore and ModernFix
options below: about 1% smaller, because the largest cost is the pack's 4.6 million block states (about 520 MB for
the state objects alone) and their item stacks, which those options do not remove. The client was not re-measured
(#443).

- Client start to title screen took about 7 minutes; the heap grew to 7.7 GB committed during resource loading, but
  most of it was garbage: mixed collections left 4.6 to 4.9 GB, and the full GCs in the world left 4.1 GB.
- The process is far bigger than the heap. Texture atlases are stitched in native memory, so RSS peaked at
  14.5 GB during the resource reload and settled near 8.7 GB in the world. That is why players need a 16 GB machine
  for an 8 GB allocation.
- **Not yet measured:** the flight through fresh terrain (the client crashed on joining the world, #425, and a second
  run without Immersive Portals was killed during loading), a host with friends connected over e4mc (each player
  adds the server-side chunks around them to the host's heap), and the client-only live set when joining a
  dedicated server. These are #443.

## Singleplayer smoothness (2026-11-30, #1047)

The choppiness was the heap, not the renderer. In singleplayer at 8 GB the live set sat at 6.5 to 7.7 GB, so G1 ran a
full collection about every 4 s, each freezing the game for about 3.5 s, and the integrated server fell behind ("Can't
keep up"). Measured with `CLIENT_TOUR=mods/exile-lens/tours/smooth.json pack/tools/boot-client.sh`, `CLIENT_JVM`
adding a GC log and a JFR recording (`jfr view allocation-by-site`), and `jcmd <pid> GC.class_histogram` in the world.

| Run | Live set at load | Live set in world | Full GCs |
|---|---|---|---|
| Before the cuts | 6.5 to 7.7 GB | at the cap | about 3.5 s every 4 s |
| After the first cuts (Every Compat trimmed, Distant Horizons and Diagonal Walls/Windows out, swinging doors lazy) | 3.7 GB | 5.0 to 5.6 GB, growing to about 6.1 GB | 2 to 5 s, every few minutes |
| After the garbage cuts below (30 Nov, 16:33, Every Compat pruning off for the run) | 5.56 GB | 7.1 to 7.8 GB at world creation, 7.40 GB by histogram in play | about 40 in a row at world creation and join (about 1 s each, 1.5 s apart, "Can't keep up" up to 33 s); then one 2.0 s; then 7 minutes of play with no pause over 56 ms |
| Plus `TemplateExpiry` and the wider DFU trim (30 Nov, 18:04) | | 5.95 GB by histogram at idle (was 7.40) | still 84 at world creation and join; none over 200 ms in 11 minutes of idle |
| Plus More Culling's lazy cull shapes (30 Nov, 19:12) | | heap back to 5.36 GB after the join's full collection | 2 at join (0.9 s), 1 in the flight (0.8 s); the run was killed from outside at 19:20, before the idle |
| All of the above, full run (30 Nov, 19:26, `run-full`) | | 5.78 GB by histogram at idle | none at join (EMI's 151 s reload had young pauses of 0.23 and 0.45 s); 1 in the flight (1.7 s, inside a worldgen stall); 1 in the idle (1.1 s, when the tour opened the creative inventory); otherwise young pauses of 10 to 45 ms |

The second row ran on a machine at load average about 62, so its lag numbers are pessimistic. The garbage cuts
(DESIGN-CALLS § "The 8 GB client budget", items 8 to 10) remove the largest allocation sources JFR found:
Gears n' Kinetics' block and item remapping mixins (about 50 GB of garbage per 20 minutes), Iris's `ResourceLocation`
injects (22 GB), Advanced Electricity's camera texture sampler (froze the render thread after join and pinned every
block model), and DataFixerUpper's rewrite caches (about 0.45 GB held after old structure templates are upgraded;
Exile Core's `DfuCacheTrim` lets them go).

The third row is the state the garbage cuts left: steady play is smooth, but world creation and joining are not,
because the live set is too close to the cap. What held it (histogram in the world, after a full collection):
`byte[]` 1.07 GB, `Object[]` 612 MB, EMI's `ItemEmiStack` 301 MB (6.26 million, #1263), block states 272 MB (2.27
million states), DataFixerUpper types about 370 MB (3.5 million `Product`, `Sum` and `Tag` types in fewer than 10,000
rewrite-cache entries, so the old 10,000-entry bar never let them go), and structure templates about 150 MB (3.08 million
template blocks and their positions). The templates were only softly held by ModernFix's cache, but G1 keeps a soft
reference for a second per free megabyte since its last use, so on a full 8 GB heap nothing recent is let go. JFR saw up
to 950,000 soft references per collection, so soft caches are a large share of the "live" set. Two fixes follow, both
compiled and not yet measured:

- `DfuCacheTrim` checks every minute with a bar of 500 entries, also clears DFU's two `Fold` memo maps, and empties
  everything once the server has started (spawn generation fills the caches hardest).
- `TemplateExpiry` swaps the server's template map, before any level loads, for one that drops a template two minutes
  after its last use, swept every 30 s.

Both are now measured (fourth row): the in-world live set fell to 5.95 GB, but the string of full collections at join
stayed. A histogram taken during it found the cause: 13.8 million `BakedQuad`s and their vertex arrays, about 1.5 GB of
block models. JFR traced them to More Culling, whose reload pass asks every block state for its model so it can cache
cull shapes; under ModernFix's on-demand models that bakes all 2.27 million, and ModernFix pins each to its state through
a soft reference that a full 8 GB heap never lets go. Exile Compat's `MORE_CULLING_LAZY_SHAPES` now fills a state's cull
shapes the first time a face is culled against it (fifth row: two full collections at join instead of 84 to 104).
Turning off JEI's search modes alone made no difference and was dropped; JEI's whole GUI is off instead (#1263).
What is left at join is server lag of up to 19 s while the integrated server raises simulation distance and loads the
spawn area on a loaded machine: no GC pause, and spread over many callers.

The sixth row is the measured state with every fix in (load average about 38 from other sessions). Joining ran no full
collection. In the idle the heap cycled between 5.7 and 7.7 GB on young collections of 10 to 45 ms. The one idle full
collection came when the tour switched to creative and opened the inventory: vanilla then builds its creative search
trees, about 0.6 GB of suffix arrays at once, and that burst outran G1's concurrent marking (an evacuation failure, then
the full collection). A survival player never builds them. Since #2590 (2026-12-07) Exile Core replaces those trees with a name-and-id index per tab (`CreativeIndex`), a few megabytes, so creative no longer makes this burst (not yet measured in a client). Two things are still not smooth, and neither is the heap:
the flight stalls whenever world generation falls behind, because 1.21.1 generates through one serial queue (#1317);
and the integrated server fell about 2 s behind every 80 s at idle, spread over ordinary tick work (butterflies, Enhanced
Celestials, natural spawning), which is CPU on a shared machine, not memory. The run ended at 19:44 when Seamless Loading
Screen crashed the client on leaving the world (#1319); Apotheosis also logged an affix error every 2 s (#1320).
What still holds the 5.78 GB is unchanged from the third row apart from the cuts: `byte[]` 1.07 GB, EMI's
`ItemEmiStack` 300 MB (#1263) and the 2.27 million block states.

The same run also had one 174 s server stall, on the fourth leg. That one comes from how the tour moves: it teleports 64
blocks every 4 s, and once world generation (YUNG's jigsaw structures sample terrain height for every piece) fell behind
the flight, a hop landed on a chunk that was not generated yet. NeoForge's `Entity.setPosRaw` loads the target chunk
synchronously, so the server waited for the whole neighbourhood to generate. A player flying past generation only sees
unloaded chunks; a `/tp` or pearl into ungenerated land would stall the same way. Read the tour's legs after the first
with that in mind, or run them over pregenerated land.

## Played saves (#1358, 30 Nov 2026, night)

Ian's played save ("Iacta", about 20 dimensions visited) sat at 6.2 to 6.5 GB after every collection
(`fg27-build/perf-run/live-1130/live.jfr`), against 5.78 GB for the fresh-world idle above. No histogram of that save
exists yet, so the cuts below rest on the 5.78 GB histogram (`fg27-build/smooth8g-run/run-full/histo-idle.txt`) and the
live JFR. Compiled, not booted (the game-slot hold was on); the savings are estimates to confirm with
`jcmd <pid> GC.class_histogram` in a played world.

| Cut | Where | Holder | Expected saving |
|---|---|---|---|
| EMI is out (#1758, 2 Dec 2026) | the Ledger's recipes: pages are drawn from each recipe when shown | `ItemEmiStack` 6.26 M, 300 MB | all of EMI's recipe and stack index, not measured yet |
| G1 string deduplication | `-XX:+UseStringDeduplication` (launch flags) | `String` 7.87 M (189 MB) and most of `byte[]` (1.07 GB) | not measured; equal strings that survive a few collections share one `byte[]`. `-Xlog:stringdedup` in the GC log reports the bytes saved |
| Soft caches let go sooner | `-XX:SoftRefLRUPolicyMSPerMB=100` (launch flags; default 1000) | ModernFix's on-demand models, other soft caches (up to 950,000 soft references per collection) | not measured; a soft reference unused for 100 ms per free MB is cleared (200 s with 2 GB free, 50 s with 500 MB), so a heap near the cap drops caches untouched for a minute or two instead of half an hour. Models dropped this way are rebaked when next drawn |

The launch flags are in `pack/tools/boot-test.sh` and `pack/tools/client-launch.py` (`JVM_FLAGS`), and
`pack/README.md` tells players to add them in their launcher; a .mrpack cannot carry them.

The garbage side of the same JFR (about 0.46 GB a second after dropping each thread's first sample, which JFR weights with
the thread's whole history and which first made Curios, Lithium's fluid spread and Create: Transcontinental look like the
top sites) is spread out: vanilla world generation and lighting about half, CelesTech's sky sprites 4% (#1362),
`CallbackInfoReturnable` 9% over many injects. No single site is worth a patch the way Gears n' Kinetics was.

**Status of #1358 (9 Dec 2026), what is left.** Landed: EMI out, string dedup, soft-reference flag, block-state cuts,
`TemplateExpiry`, DFU trim, lazy cull shapes. Not done, and why: (1) the played-save histogram (`jcmd <pid>
GC.class_histogram` in "Iacta", at the end of Ian's session) needs his game and save, so the 6.5 GB is still unattributed
and the "under 5 GB after a full GC" target is unmeasured; (2) Netty: vanilla's local-channel packet buffers come from
`FriendlyByteBuf`s built on `Unpooled` heap buffers and `ResourceLocation.toString` allocations; whether a mixin that
uses `PooledByteBufAllocator.DEFAULT.directBuffer` is worth it depends on the JFR split between those two, which the
live JFR's `byte[]` 57% does not give. Next: take the histogram and a `jfr view allocation-by-site` filtered to `byte[]`
by stack, then cut by holder. This is a record, not a code change; nothing was compiled or booted.

What else holds memory, and where it is tracked:
- Block states, about 1 GB for 2.28 M states. Ian's cuts of 1 Dec (#1360, DESIGN-CALLS item 19) take out about
  555,000 of them, a quarter: Diagonal Fences (225,280), Quark's wooden posts (about 122,000) and Every Compat's
  modded-wood Handcrafted benches, couches, fancy beds and tables (about 207,000). At 400 to 500 bytes a state that is
  **about 220 to 280 MB** of live set, more where those blocks' models get baked. Bakery's 25,728-state cooking pot
  stays (his call). **Measured** (1 Dec, dedicated server, fresh world, main at 89a637d0, `BOOT_XMX=8G` with the new
  launch flags): the census counts **1,767,897 states**, down from 2,282,860 (Every Compat 501,589 to 294,549, Quark
  144,914 to 57,434, Diagonal Fences gone; Quark's two oak posts stay registered, hidden, because Every Compat needs them).
  A forced full collection 7 minutes after Done left **2,536 MB** live (`BlockState` 1.76 M, 197 MB), against 3,696 to
  3,758 MB in the 30 Nov server row above; that gap also holds the other cuts landed since (template expiry, DFU trim,
  launch flags), so it is not all block states. The client, where EMI's cut lands, is not re-measured yet.
  **Undone the same day:** the Every Compat Handcrafted trim (about 207,000 of those states, roughly 90 MB) came
  back: Ian, "Consistency and cohesion is a mandatory requirement"; a furniture set is whole for every wood or not in
  the pack (DESIGN-CALLS item 19). Expect the next census near 1.97 M states.
- Mixin and ASM data kept after launch, about 130 MB on the client, and eager entity renderers: ModernFix options
  `clear_mixin_classinfo` and `dynamic_entity_renderers` (#1361). **Dedicated server, 9 Dec** (worktree pack, load
  average near 200, so the boot took 63 minutes): a histogram after Done holds 62 MB of `org.objectweb.asm` and 20 MB of
  `org.spongepowered.asm` in a 3.34 GB live set. `clear_mixin_classinfo` frees none of it there. Its audit force-loads
  every mixin target, and Sable's common-side `compatibility.create.frogports.ChainPackageInteractionHandlerMixin` needs
  the client-only `LocalPlayer`, so Mixin throws `MixinTransformerError`. That is an `Error`, which ModernFix does not
  catch, so the clear task dies before it frees anything ("Caught exception in thread Worker-ResourceReload-0",
  no "Cleared mixin data structures"). The server keeps running. The client loads `LocalPlayer`, so its result is below.
- GeckoLib (74 MB) and AzureLib (81 MB) each keep every geo model and animation of their mods for the session
  (`GeoVertex` 2.4 M between them). Two copies of one job; no option shrinks them.
- `Object[]` 523 MB and `int[]` 427 MB: not yet attributed; a heap dump of a played save names their owners (#1358).

## What keeps it inside

- ModernFix, FerriteCore, Lithium, Entity Culling and ImmediatelyFast are in the pack (`pack/ROSTER.md`,
  "Performance and shaders"). ModernFix's `dynamic_resources` is **on** (`pack/config/modernfix-mixins.properties`,
  #1047): block and item models are baked when the world first shows them. A mod that reads every model in
  `ModelEvent.ModifyBakingResult` defeats it, because ModernFix bakes and pins each model it is asked for there; ModernFix
  logs a per-mod breakdown ("Posting dynamic ModelEvent.ModifyBakingResult ... took"). Our mods wrap models through
  ModernFix's `onBakedModelLoad` instead (Exile Core's swinging doors, `SwingModelsOnDemand`). Also changed from the
  defaults: ModernFix `deduplicate_location` (share ResourceLocation strings) and FerriteCore `compactFastMap` (smaller
  block-state maps, `config/ferritecore-mixin.toml`); FerriteCore's `useSmallThreadingDetector` stays off (rare crashes).
- Simulation distance 8 for new players (`config/defaultoptions/options.txt`); the host's integrated server ticks
  every player's chunks, so this is the host's biggest lever on tick time.
- **Block states are the budget's biggest line.** Each state costs roughly 400 to 500 bytes of heap for the whole game
  (the state, its shapes and caches, its model key and variant string) before any model. Exile Core's state census
  (`logs/exile-blockstates.tsv`, written at every server start: per mod, then the top 200 blocks) names the cost. Every
  Compat is the largest source; its cuts sit in `everycomp-hazardous.toml` (the only file it reliably honours) and are
  listed in DESIGN-CALLS § "The 8 GB client budget".
- Every Compat generates its assets in `CACHED` mode (on disk, read like any pack), not `ALWAYS` (held in the heap).
- **Amendments wall lanterns (#2873).** Amendments registers a wall lantern for every lantern in the pack: 44 blocks
  at 1,536 states each (facing 4, attachment 6, lit 2, `light_level` 16, waterlogged 2), 67,584 states, about 27 to
  34 MB by the figure above. `tools/perf/wall_lanterns.py WORLD...` reads saves' region files and prints which
  `light_level` values placed wall lanterns hold. On 2026-12-09 it read every copied save in `pack-run` (the playtest
  servers, bc2027, progression-test, the perf saves): **no Amendments wall lantern placed in any of them**. Worldgen
  never places one (villages and structures use Macaw's own wall lanterns, which are separate blocks); only a player
  putting a lantern on a wall does. Narrowing `light_level` to one value would leave 4,224 states (about 2 MB), but the
  lit block reads the stored level and changing the property changes save decoding, so it needs a migration mixin.
  Default: no schema change for at most about 30 MB (Every Compat alone is 836,621 states); revisit only if a heap run
  shows the wall lanterns matter. Seven of the 44 (`amendments:mcwlights/wall_*`) shadow Macaw's own wall lanterns.
- **Boss sheets at most 1024 a side, boss clips thinned** (Ian, 2026-12-11, #2725). Boss skins, glowmasks and
  cracks layers were 2048 x 2048 on the largest bosses (16 MB each on the GPU, 48 MB a boss once drawn); `bosses.py`
  now halves any sheet over 1024 (`tools/textures/sheet_cap.py`: colour layers averaged, damage maps keep their
  exact texels), a quarter of the memory. The baked clips (a keyframe every 0.05 s on every channel) drop the
  keyframes linear interpolation already reproduces within 0.05 degrees, 0.005 px or 0.0005 scale
  (`tools/textures/anim_thin.py`): 56 files, 43.5 MB to 20.2 MB, keyframes 2-3x fewer, which GeckoLib parses and
  keeps at resource load. The Hollow Star (another thread's) is still 2048. Monster Expansion's shockwave ring
  particle went 1024 to 256, so the particle atlas no longer grows for it. GeckoLib's cache size after reload is
  not measured yet (#1358's histogram, `software.bernie.geckolib`).
- Render distance 12 is the default the budget is measured at. Distant Horizons is back (8 Dec 2026), client only and
  capped in `pack/config/DistantHorizons.toml`: `SURFACE_THEN_CHUNKS` with `FEATURES` chunk LODs (saves no `.mca`
  chunks; `PRE_EXISTING_ONLY` left missing-chunk holes and rough snow monoliths), 2
  worker threads at half duty, LOD radius 128 chunks (half DH's default), horizontal quality LOW and vertical quality
  MEDIUM. Its heap share is not measured yet: the check is a smooth-tour run at 8 GB with DH on, no full-GC stalls
  past this budget (#2877). A player who raises the radius or quality spends the heap they free elsewhere.
- **Garbage counts as much as the live set.** A mixin `@Inject` on a hot method allocates a callback object per call;
  on `Block`, `BlockState`, `ItemStack` or `ResourceLocation` methods that is gigabytes a minute, and G1 then runs
  full collections. Exile Compat replaces or cancels such mixins (`CompatPatch`, MixinSquared) and uses
  `@ModifyReturnValue`, which allocates nothing. A JFR `allocation-by-site` view names the culprit.
- **One recipe-viewer index (#1263, #1758).** The Ledger is the recipe viewer; JEI is only its reader of other mods'
  plugins. JEI's own GUI is off (Core's `compat/jei/LedgerJeiPlugin`, JEI's own `IJeiFeatures.disableJeiGui`), so JEI
  builds no ingredient list, search index, overlay or bookmarks. Its library half runs: recipes, categories and its
  registered-ingredient index (one `NormalizedTypedItem` per item, about 56,000) stay. Saving: not measured yet. To
  measure, in a client in a world after join, `jcmd <pid> GC.class_histogram | grep mezz.jei`.
- A mod that pushes the live set above about 6 GB (75% of the cap) needs a measurement and a decision before it
  goes in; the boot test's GC log is the first place to see it.

## For players

Exilecraft launcher 1.1.4 defaults to Auto. It selects experimental Compact on systems reporting at most
8192 MiB of physical memory and Standard on larger machines. The default maximum heaps are 4096 MiB
and 8192 MiB respectively. Check the actual profile for existing overrides. Compact still needs the play
and rejoin checks above on an 8 GB machine. A .mrpack carries no memory setting. Preserve player settings
and saves when testing. Hosting adds an integrated server workload.
