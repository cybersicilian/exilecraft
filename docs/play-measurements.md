# Measuring the client during play

[#3709](https://github.com/cybersicilian/exilecraft/issues/3709) tracks the whole game process on an 8 GB computer. Record the profile, build hash, machine, scene, display and time window. Keep the launcher separate. A 4 GiB Java heap cap alone tells us little about other residents such as textures, code and native buffers.

## One operator and one recorder

Use Python 3.11+ and a JDK 21. Select the version and settings in Exilecraft first. Let the sole operator hold the shared game slot. Arm after registration and before Play. The recorder cannot launch, drive or quit the game. Use a new private output directory outside the instance.

```sh
python3 -B tools/perf/record_play.py "$GAME" "$OUT" --build "$CLIENT_SHA256" --profile COMPACT --jcmd "$JAVA_HOME/bin/jcmd"
```

On macOS, GAME is the actual game directory. Supply the full SHA-256 of the client index. Standard uses `--profile STANDARD`. Defaults are 4096 and 8192 MiB respectively. Wait for `ARMED`, then use the Exilecraft launcher. Look for `Recording` and the matching Java PID. Stop with `touch "$OUT/stop"` or normal client exit. Confirm `ended.json`. Keep the raw evidence private. The JFR configuration omits command lines, allocation stacks and chat. The default observation stops after an hour. Use a shorter run where possible.

For the authorized isolated .7/.8 comparison, use a separate QA copy with a launcher-generated profile and identical save. Append `--index "$INDEX" --lab-sha256 "$LAB_SHA256"` for the pinned content index and the single extra `mods/exile_lab.jar`. The helper is prohibited in managed installs. Keep Compact without Distant Horizons, Standard with it. Match the helper, seed, route, view, activity, settings and cache state across builds. Record epoch milliseconds from the test controller. Supply enough padding for frames on both edges.

```json
{"world":"integrated","intervals":[
  {"phase":"join1","startMs":1800000000000,"endMs":1800000020000},
  {"phase":"static1","startMs":1800000025000,"endMs":1800000085000,"scene":"game","visit":1},
  {"phase":"flight1","startMs":1800000090000,"endMs":1800000150000,"scene":"game","visit":1}
]}
```

Replace these example times and add disconnect, re-entry and second-visit windows. Run `python3 -B tools/perf/play.py phases "$OUT" windows.json --out result.json`. Read `problems` even when a phase has valid RAM data. Status 2 indicates invalid or partial evidence. Each label must start with a letter and contain only letters and digits, up to 64 characters. A window without scene and visit requests memory and GC only. The .7 client has no frame events. No FPS can be inferred from it. Integrated worlds share the client JVM with a local server and report its tick time. They cannot establish public admission or physical 8 GB acceptance.

## Matched feature tests

* `python3 -B tools/perf/play.py plan` lists four fresh processes per feature, ON/OFF/OFF/ON. Use `--only firstPerson` or another launcher key to narrow it. Repeat blocks when results vary. The command changes no settings. Exercise first-person Punchy and third-person Moves separately, use the same camera in each block and trigger the effect under test.
* A managed .8 recording stores `registration.json` with the selected and resolved options. To validate separately use `python3 -B tools/perf/play.py verify "$GAME" "$CLIENT_SHA256" --out "$OUT/registration.json"`. Verify the actual loaded IDs, parked files and dependent switches. Iris present and shader pack active are independent observations. A dedicated GPU hint can affect Auto even within the same GPU tier.
* On Windows run `tools/perf/Watch-Exilecraft.ps1 -IntervalSeconds 1 -OutputDirectory $Out` before Play. Keep the resulting CSV as `os.csv`. For a full managed comparison use the same JDK 21 JFR settings on that verified game PID only. Check `jcmd $GamePid JFR.check` for an existing recorder, then use `jcmd $GamePid JFR.start name=Play settings=tools/perf/play.jfc filename=play.jfr dumponexit=true maxsize=128m` with absolute paths to the configuration and new output file. Stop only this recording with `jcmd $GamePid JFR.stop name=Play` or normal exit.
* In `exercise.json` include `context` with anonymous alphanumeric labels for `machine`, `route`, `conditions`, the tested `feature`, `world` (`remote` or `integrated`) and the full `server` SHA-256. Confirm `publicServer` or `isolatedWorld`, `sameRoute`, `triggerObserved` and `normalDisconnect` as true only when observed. Use ordered nonoverlapping `intervals` as above, with the required phases `title`, `join1`, `play1`, `disconnect`, `join2`, `play2`. Each play window needs 60 living, focused HUD seconds. Include at least 10 seconds for the title or optional inventory, container and post-reload views. Optional labels are `loading`, `inventory1`, `container1`, `reload`, `afterReload`.
* Run `python3 -B tools/perf/play.py report "$OUT" --out run1.json` for each recording, then `python3 -B tools/perf/play.py compare run1.json run2.json run3.json run4.json`. Each delta is OFF minus ON. Read paired values as well as medians. Reject missing samples, changed graphics settings, lost focus, death screens, unknown active groups and unrelated option changes. Do not tune Auto from an isolated window or a single pair.

## Interpreting the results

Mac physical footprint and Windows working set measure different things. Report each phase's median, sampled peak, final residency and running process high-water mark in bytes. Both 6,000,000,000 bytes and 6 GiB (6,442,450,944 bytes) are checked. Include available RAM and paging on Windows. Compare GPU dedicated and shared memory separately. The 1% low is the reciprocal of the 99th percentile frame time. Inspect pauses and the worst frame alongside averages.

Use a separate diagnostic run for native attribution. The launcher's explicit `-Dexilecraft.benchmarkNmt=summary` opts into JVM Native Memory Tracking. Compare a matched pair with `play.py diagnostic normal.json tracked.json`. Optional macOS `footprint -f bytes` summaries belong in `<phase>.foot` with the matching `snapshotMs`. JVM estimates overlap OS categories and exclude some graphics and third-party allocations. Do not add them to process memory. The diagnostic adds overhead and cannot qualify a change for Auto.

## Offline checks

Run `(cd tools/perf && python3 -B -m unittest test_play)` and the simulated Windows checks in `tools/perf/Test-Watch-Exilecraft.ps1`. The standalone Java 21 fixture `CheckFrameEvents.java` compiles alongside `FrameEvents.java`. Its arguments are the path to `play.jfc`, a fresh recording path and a boolean indicating the NMT run. It exercises lazy activation, sequence ordering and shutdown. These checks require no account, server or game.
