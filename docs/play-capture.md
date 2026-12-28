# Record one Exilecraft session

Select the installed build, then **Diagnostics → Record & play**. The launcher opens your reports folder and starts Prism or the official launcher. In the official launcher, press **Play** for that same installation. Start within 15 minutes. An ordinary launch through Exilecraft clears the pending request for that installation.

Join the multiplayer server and play normally with the game in front. If possible, move around for at least a minute, disconnect, rejoin and repeat the same route. Quit Minecraft. Send only the newest **Exilecraft-….jsonl.gz** file from the folder. It compresses automatically. Send it as-is. If the game crashes or hangs, the file so far is useful. If the folder closed, select the same installation and use **Diagnostics → Open reports**.

The recording stays in the instance’s `.minecraft/Exilecraft Reports` folder. Delete it whenever you want. It is separate from automatic error reporting. It excludes account details, chat, raw logs, file paths, server addresses, coordinates and save names. Recording stops at game exit, 30 minutes or 12 MiB before compression. Collection begins when Exile Core initializes. A failure before then can leave no file. In that case, tell the tester which screen you reached.

## Windows playtest invitation

The separate Windows playtest launcher has a **Play & share** button. Tell each tester about the requirement before sharing the invitation. The regular launcher and **Diagnostics → Record & play** keep their existing behavior. The invitation applies to anyone using that test executable. Never use the regular Windows download for this trial.

The notice for testers is below.

> This Windows playtest shares performance measurements with Exilecraft server admins. Open the playtest launcher and select Play & share. If Minecraft Launcher opens, start the selected installation within 15 minutes. Join the usual Exilecraft server. You can play normally and reconnect. You don’t need to send us a file.
>
> For up to 30 minutes from game initialization, the game measures memory, system paging, GPU usage, frame times, garbage collection and cache activity. It sends numbers and a build identifier only while connected to our server. The server knows your signed-in player and keeps measurements in its logs. No chat, files, raw logs or stack traces are sent. Use /stopperf to end sharing for this launch or use the regular launcher for ordinary play.

### Checking the results

Run `/perfwatch` in the dedicated server console or as a level 4 operator. Only the caller sees the response. It includes the latest sample per tester, its age, accumulated layer, spare and mesh bytes, received readings and sequence gaps. Up to 16 recent testers are shown for an hour after the last update or until server shutdown. Online players are identified by their server account. Offline entries show the trial ID. The server logs numeric lines beginning with `Windows playtest trial=` for historical review under the normal server log retention policy. Keep them private.

* The game takes a Windows sample about every five seconds. A trial ID lasts one launch. The visit number changes on reconnect. Peak bytes cover the lifetime of the game process, including loading. Other memory readings are snapshots. Dedicated and shared GPU values stay separate. Page-ins are system-wide.
* Each report gives the worst p99 from completed focused, living frame windows during that interval. Pressure 0–3 is the highest [adaptive level](compact-pacing.md#adaptive-memory-controller) observed, from normal to critical. GC milliseconds and action counts are interval totals. Layer closures, spare deletions and mesh compression are separate logical byte counters. Check actual working set and paging before claiming a saving. A minus one or question mark means unavailable. Missing pressure data can mean Frame pacing is disabled.
* The game sends only over the encrypted, negotiated Exilecraft multiplayer connection on the two official hostnames. A local world or another server ends the trial. There is no upload on exit, offline queue or retrospective delivery of samples from other worlds. No connection means no server report. The newest pending sample replaces older ones if the client stalls. The next received sequence exposes gaps. Client reports are diagnostic evidence, never a basis for gameplay decisions.
* Verify the [separate download](../launcher/delivery/README.md#windows-playtest-invitation) after the paired build. Check the Play notice, a signed-in Windows visit, reconnect, /stopperf, a normal launch and a local recording. Confirm the operator sees advancing samples only in the test case. Check that ordinary players cannot run /perfwatch.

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
