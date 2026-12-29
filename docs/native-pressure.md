# Terrain, cave effects and audio memory

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher options](launcher-optimizations.md)

These source changes follow the .8 test build. In Compact and Standard (Normal), choose On for one option at a time and restart. Auto leaves all three off until [matched play measurements](play-measurements.md) establish frame pacing, RAM and compatibility.

* **Smaller terrain allocations** (`terrainStart`) changes only the initial geometry and index capacities of Sodium 0.8.13+mc1.21.1. With 20-byte vertices and 4-byte indices, a region starts at 1,064,448 bytes in Compact and 2,128,896 in Standard, down from 4,257,792. This size describes requested storage. Growth, reuse and driver behavior determine actual residency. Dense terrain may need extra copies. The [spare buffer limit](menu-memory.md) remains independent.
* **Defer cave effects** (`caveEffects`) also [releases expanded targets at the menu](cave-effects.md). It does not shrink them mid-fight. Compare first draw, window resize, repeated logout and rejoin, reload and other resource packs.
* **Stream long sounds** (`streamLongSounds`) routes 14 bundled clips from six mods through the existing streaming decoder on NeoForge 21.1.267. It keeps the original channel pool. Already streamed or preloaded sounds, other clip IDs and overrides of the sound file or namespace sound definitions retain their original routing. In the retained .7 assets these files span 105 to 313 seconds each. Their combined 16-bit decoded size is 232.16 MiB if all are cached. Check actual playback, concurrent sounds, looping, stopping and resource reload. Silent scenes may gain nothing.

With the existing Java 21 build caches run `bash tools/perf/check-native-pressure.sh`. The test transforms the pinned SoundEngine and Sodium classes, checks both launchers, copies deterministic bytes through Sodium’s arena with simulated storage, checks sound pack identity and simulates the lifecycle of three post chains. It opens no graphics or audio device. Measure whole-process bytes separately against the 6,000,000,000-byte target. These estimates cannot be added to process savings.

## Sound Buffer Memory

Compact and Normal enable `soundSizes` on NeoForge 21.1.267. Disable **Sound Buffer
Memory** in the launcher or use `-Dexilecraft.optimize.soundSizes=false` and restart.
**Stream Long Sounds** remains a separate opt-in. Streams bypass this change.

When the game decodes a sound in full, it normally fills 16 KiB direct buffers
and then copies the samples into a contiguous buffer. We size the first buffer
from the Ogg file's final sample position and channel count. The same JOrbis
decoder and Minecraft sample writer still determine every byte, playback format
and final limit. A short hint can grow through the original writer. An overestimate
leaves unused capacity. Neither case adds or trims samples.

The .8 index has 879 entries in 56 primary mod namespaces, including two preload
candidates. It covers top-level NeoForge mods with matching sound definitions
and Ogg Vorbis files from 512 KiB to 32 MiB decoded. It stores resource IDs and
byte counts. Unknown names, other pack sources, missing hints and streams without
a matching available byte count at open take the original path. A matching length
is a sizing check only. The small index stays in memory once loaded.

### Decoder Measurements

Five installed effects cover First Aid's heartbeat, the Species totem loop,
Aether portal travel, and the mill and fermenter from Immersive Engineering.
The offline check uses the NeoForge union archive reader and the transformed
game cache. Mono and stereo output and format matched byte for byte on both
profiles. The mill returned 768 fewer bytes than its hint. The checks include
a simultaneous pair of requests, cache clear and reload, user override, corrupt
input, stream routing and stale sizes. They open no audio device.

| Across Five Complete Decodes | Off | On |
| --- | ---: | ---: |
| Direct allocations by the sample writer | 2,156 | 5 |
| Direct bytes allocated | 70,445,640 | 35,204,424 |
| Direct bytes retained after collection with samples held | 35,203,656 | 35,204,424 |

In four fresh Java 21 processes on macOS, physical footprint growth from a
warmed baseline through decode fell from 70.22 to 34.73 MB in Normal and from
70.12 to 35.59 MB in Compact. These are single comparisons with opposite
orders and pre-touched 192 MiB heaps. Direct capacity returned to baseline
after release and collection. Process footprint remained elevated in the
short observation window. The benefit is lower temporary demand during decode.
The final sound cache and OpenAL playback still need storage.

### Reproduction

With Java 21 and the cached NeoForge dependencies, run
`bash tools/perf/check-sound-storage.sh "$GAME"` against the matching .minecraft
directory. Append `--mac` for process measurements. Each phase uses the median
of the final five of nine physical readings at 50 ms intervals. Check the
shared launcher and independent streaming controls with
`bash tools/perf/check-native-pressure.sh`.

Run `python3 tools/perf/sound/sound_sizes.py "$GAME"` with Python 3.11 or later
to print a candidate index. Compare it with
`mods/exile-core/src/main/resources/exile_core/sound-sizes.tsv` using the full
release mod set. Reduced clients can omit eligible files. Verify that the index
is packaged, then test first playback, overlapping effects, loops, resource
reload, frame times and actual RAM on both clients under [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).
