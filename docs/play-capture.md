# Record one Exilecraft session

Select the installed build, then **Diagnostics → Record & play**. The launcher opens your reports folder and starts Prism or the official launcher. In the official launcher, press **Play** for that same installation. Start within 15 minutes. An ordinary launch through Exilecraft clears the pending request for that installation.

Join the multiplayer server and play normally with the game in front. If possible, move around for at least a minute, disconnect, rejoin and repeat the same route. Quit Minecraft. Send only the newest **Exilecraft-….jsonl.gz** file from the folder. It compresses automatically. Send it as-is. If the game crashes or hangs, the file so far is useful. If the folder closed, select the same installation and use **Diagnostics → Open reports**.

The recording stays in the instance’s `.minecraft/Exilecraft Reports` folder. Delete it whenever you want. It is separate from automatic error reporting. It excludes account details, chat, raw logs, file paths, server addresses, coordinates and save names. Recording stops at game exit, 30 minutes or 12 MiB before compression. Collection begins when Exile Core initializes. A failure before then can leave no file. In that case, tell the tester which screen you reached.

## Windows playtest invitation

The separate Windows playtest launcher has a **Play & share** button. Tell each tester about the requirement before sharing the invitation. The regular launcher and **Diagnostics → Record & play** keep their existing behavior. The invitation applies to anyone using that test executable. Never use the regular Windows download for this trial.

The notice for testers is below.

> This Windows playtest shares performance measurements with Exilecraft server admins. Open the playtest launcher and select Play & share. If Minecraft Launcher opens, start the selected installation within 15 minutes. Join the usual Exilecraft server. You can play normally and reconnect. You don’t need to send us a file.
>
> Play & share starts a separate Windows helper before the game opens. Even if joining fails, it sends the build, a random launch ID, startup stage, elapsed time, memory readings and any exit or out-of-memory signal to Exilecraft admins. It checks the game log locally for failure messages. No chat, paths, player names, raw logs or crash files are uploaded by the helper. It waits up to 15 minutes for startup and monitors loading for up to 30 minutes. Admins can see startup reports for up to seven days. A failed upload may retry on another playtest launch within 24 hours.
>
> In game, memory, system paging, GPU usage, frame times, garbage collection and cache activity go through the Exilecraft server for up to 30 minutes from game initialization. The server knows your signed-in player and keeps measurements in its logs. Use /stopperf to stop in-game sharing. Use the regular launcher for ordinary play.

### Checking the results

From the repository root with the private operator configuration, list the last 50 reported attempts or inspect one launch in sequence order.

~~~sh
python3 -B launcher/delivery/cloud.py --owner "$OWNER" trials
python3 -B launcher/delivery/cloud.py --owner "$OWNER" trials "$TRIAL_ID"
~~~

The independent helper sends immediately, on stage changes and about every 15 seconds. RAM and peak are game working set. Free and low are currently available and lowest observed system RAM. Heap and limit appear after Core starts. A dash means unknown. Received UTC includes any delay from a retry. Seconds are relative to Play & share. Before joining, identify a test by time and build. Anyone with the invitation can send a report, so an ID alone cannot identify a person.

| Phase | What the evidence establishes |
| --- | --- |
| opening | The helper started. The game has yet to identify itself. |
| loading / core | The loading window or Core supplied the game PID. |
| exit | The game ended before handoff. The exit code may be unavailable. A normal quit also counts. |
| oom / failed | A fresh Java memory error appeared in latest.log, or a crash marker or launcher failure was observed, respectively. |
| timeout | The observer reached its time limit. |
| joined | The client dispatched its first Exilecraft sample. Confirm receipt with /perfwatch using the same ID. |

A silent exit before Java identifies itself can leave only opening and timeout. A lost connection or power failure can leave just the last checkpoint. Low free memory alone cannot establish the cause of a crash. The helper keeps only the latest undelivered checkpoint per attempt and retries up to eight recent attempts on later playtest launches. It skips uploads older than 24 hours. The Worker limits reads to seven days and prunes expired records and rows beyond 10,000 on writes.

Run `/perfwatch` in the dedicated server console or as a level 4 operator. Only the caller sees the response. It includes the latest sample per tester, its age, accumulated layer, spare and mesh bytes, received readings and sequence gaps. Up to 16 recent testers are shown for an hour after the last update or until server shutdown. Online players are identified by their server account. Offline entries show the trial ID. The server logs numeric lines beginning with `Windows playtest trial=` for historical review under the normal server log retention policy. Keep them private.

* The game takes a Windows sample about every five seconds. A trial ID lasts one launch. The visit number changes on reconnect. Peak bytes cover the lifetime of the game process, including loading. Other memory readings are snapshots. Dedicated and shared GPU values stay separate. Page-ins are system-wide.
* Each report gives the worst p99 from completed focused, living frame windows during that interval. Pressure 0–3 is the highest [adaptive level](compact-pacing.md#adaptive-memory-controller) observed, from normal to critical. GC milliseconds and action counts are interval totals. Layer closures, spare deletions and mesh compression are separate logical byte counters. Check actual working set and paging before claiming a saving. A minus one or question mark means unavailable. Missing pressure data can mean Frame pacing is disabled.
* Multiplayer samples travel only over the encrypted, negotiated Exilecraft multiplayer connection on the two official hostnames. A local world or another server ends the trial. Only the startup helper queues retries. The newest pending sample replaces older ones if the client stalls. The next received sequence exposes gaps. Client reports are diagnostic evidence, never a basis for gameplay decisions.
* Verify the [separate download](../launcher/delivery/README.md#windows-playtest-invitation) after the paired build. Check the Play notice, a pre-join exit in the operator history, a signed-in Windows visit, reconnect, /stopperf, a normal launch and a local recording. Confirm the operator sees advancing samples only in the test case. Check that ordinary players cannot run /perfwatch.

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
