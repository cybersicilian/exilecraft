# Terrain, cave effects and audio memory

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher options](launcher-optimizations.md)

These source changes follow the .8 test build. In Compact and Standard (Normal), choose On for one option at a time and restart. Auto leaves all three off until [matched play measurements](play-measurements.md) establish frame pacing, RAM and compatibility.

* **Smaller terrain allocations** (`terrainStart`) changes only the initial geometry and index capacities of Sodium 0.8.13+mc1.21.1. With 20-byte vertices and 4-byte indices, a region starts at 1,064,448 bytes in Compact and 2,128,896 in Standard, down from 4,257,792. This size describes requested storage. Growth, reuse and driver behavior determine actual residency. Dense terrain may need extra copies. The [spare buffer limit](menu-memory.md) remains independent.
* **Defer cave effects** (`caveEffects`) also [releases expanded targets at the menu](cave-effects.md). It does not shrink them mid-fight. Compare first draw, window resize, repeated logout and rejoin, reload and other resource packs.
* **Stream long sounds** (`streamLongSounds`) routes 14 bundled clips from six mods through the existing streaming decoder on NeoForge 21.1.267. It keeps the original channel pool. Already streamed or preloaded sounds, other clip IDs and overrides of the sound file or namespace sound definitions retain their original routing. In the retained .7 assets these files span 105 to 313 seconds each. Their combined 16-bit decoded size is 232.16 MiB if all are cached. Check actual playback, concurrent sounds, looping, stopping and resource reload. Silent scenes may gain nothing.

With the existing Java 21 build caches run `bash tools/perf/check-native-pressure.sh`. The test transforms the pinned SoundEngine and Sodium classes, checks both launchers, copies deterministic bytes through Sodium’s arena with simulated storage, checks sound pack identity and simulates the lifecycle of three post chains. It opens no graphics or audio device. Measure whole-process bytes separately against the 6,000,000,000-byte target. These estimates cannot be added to process savings.
