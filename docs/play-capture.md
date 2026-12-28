# Record one Exilecraft session

Select the installed build, then **Diagnostics → Record & play**. The launcher opens your reports folder and starts Prism or the official launcher. In the official launcher, press **Play** for that same installation. Start within 15 minutes. An ordinary launch through Exilecraft clears the pending request for that installation.

Join the multiplayer server and play normally with the game in front. If possible, move around for at least a minute, disconnect, rejoin and repeat the same route. Quit Minecraft. Send only the newest **Exilecraft-….jsonl.gz** file from the folder. It compresses automatically. Send it as-is. If the game crashes or hangs, the file so far is useful. If the folder closed, select the same installation and use **Diagnostics → Open reports**.

The recording stays in the instance’s `.minecraft/Exilecraft Reports` folder. Delete it whenever you want. It is separate from automatic error reporting. It excludes account details, chat, raw logs, file paths, server addresses, coordinates and save names. Recording stops at game exit, 30 minutes or 12 MiB before compression. Collection begins when Exile Core initializes. A failure before then can leave no file. In that case, tell the tester which screen you reached.

## Reviewing the file

Run `python3 -B tools/perf/read_capture.py FILE.jsonl.gz` on the returned file. The reader also accepts earlier plain JSONL. The game flushes the gzip stream after each sample. If a crash interrupts compression, the reader recovers complete lines and flags the recording as partial. A checksum mismatch is an error. A missing end marker means partial data. A shutdown marker only means the JVM ran its shutdown hook. It does not confirm a successful disconnect.

* Header fields include the selected client receipt hash, JVM, OS family, observed heap limit, processors and Compact state. The optional bit string gives the effective managed options in the shipping launcher's `Optimization.values()` order. Empty means unavailable. Do not decode across different launcher revisions.
* JVM samples include epoch and uptime milliseconds, heap and nonheap, direct buffers, cumulative GC time and count, and CPU time in nanoseconds where supported. A running render thread can contribute up to ten class and method locations once per second. A frame age of at least 250 ms produces a stall sample. These samples can include background frame limiting. Correlate them with scene and focus.
* Windows x64 adds working set, lifetime peak, private commit, process page faults (including soft faults), system commit and available physical memory. PDH counters can add system pages read per second and per-process dedicated and shared GPU memory. Missing counters are unknown. Never add these overlapping measures. The peak includes startup before the first sample.
* Frame windows carry milliseconds since epoch at the end and monotonic intervals in microseconds. Each groups a single scene, focus, world kind, visit, HUD and life state. Settings are sampled at the start of the window. The reader weights FPS by time and keeps focused living HUD gameplay separate by visit. Inspect each window’s p95, p99, worst frame, movement, ping, cap, shader and GPU settings. Transitions and the last unfinished window are omitted. A full queue increments `dropped`. Long sampling gaps, missing counters, `frameError` or no frames limit the conclusions.
* This is field triage for [#3709](https://github.com/cybersicilian/exilecraft/issues/3709). One session cannot qualify Auto changes or prove server identity. Use [matched play measurements](play-measurements.md) to test a suspected cause.

## Release checks

[The paired release](https://github.com/cybersicilian/exilecraft/issues/3750) needs both the updated launcher and Exile Core. Check the launcher JAR for `exile/PlayReports.class` and both JARs for `com/cybersicilian/exile_core/client/perf/PlayRequest.class`. Check the client for `PlayCapture`, `PlayRecorder`, `PlayFrames` and `WindowsMemory` in the same package. Earlier clients cannot arm a recording.

Run `python3 -B launcher/build.py --test`, `tools/perf/check-play-capture.sh "$GAME"` with the cached development dependencies and installed Iris API, and `(cd tools/perf && python3 -B -m unittest test_capture)`. The Win64 fixture simulates counters. For live acceptance, use the packaged Windows launcher, check that the folder opens and first samples persist through a disconnect and rejoin, compare working set against Windows and confirm a subsequent normal launch creates no file.
