# Performance: graphics profiles and how we measure

Players choose one **graphics profile** instead of tuning thirty video settings. Auto picks a profile for the machine
on first launch and lowers it if the game runs slow. The fps budget the profiles aim at is #36's: 60 fps with shaders
and 90 without, at 12 chunks, on a mid-range laptop.

## Graphics profiles

**Where players find it:** Video Settings > Exilecraft > Graphics, one switch with five choices: *Auto (High)*,
Low, Medium, High and Ultra. The same choices work as the chat command `/graphics <auto|low|medium|high|ultra>`.
`/graphics` with no argument shows the profile in force, what Auto would pick on this machine and why, and the fps.

| | Low | Medium | High | Ultra |
|---|---|---|---|---|
| Render / simulation distance | 6 / 5 | 8 / 6 | 12 / 8 | 12 / 8 |
| Graphics | fast | fast | fancy | fancy |
| Biome blend | 0 | 1 | 2 | 2 |
| Particles | decreased | all | all | all |
| Entity distance, shadows | 75%, off | 100%, on | 100%, on | 100%, on |
| Mipmaps | 2 | 4 | 4 | 4 |
| Clouds | off | fast | fancy | fancy |
| Leaves, weather (Sodium) | fast | default | default | default |
| Shaders | off | off | off | Exile Lantern, Lantern quality |
| Auto steps down under | 30 fps | 40 fps | 50 fps | 45 fps |

**How Auto picks:**
1. The GPU decides. The GL renderer string is matched against an ordered list of patterns (Apple M-series Max/Ultra,
   RTX x070 and up, RX 6800 and up give Ultra; Apple Pro chips, other RTX cards, GTX 1070/1080 and RX x600/x700
   give High; base Apple M chips, Iris Xe, Arc iGPUs, GTX 1060/1650 and RX 580 give Medium; older Intel HD/UHD,
   Vega APUs, MX cards and software renderers give Low). An unknown GPU gets Medium.
2. The rest of the machine can only lower it. Fewer than 6 CPU threads, a heap under 5.5 GB or under 12 GB of RAM
   caps the profile at Medium.
3. In a world, Auto watches the frame rate. When the median fps of a 30-second window stays under the profile's
   floor for two windows in a row, it drops one profile and shows a toast. It skips the first minute after joining
   or changing profile, and it only counts frames that are focused, unpaused and with no screen open. The floor is
   never above 85% of the fps cap or vsync rate. Auto never raises the profile; picking Auto again re-detects.

Auto runs again on its own only when the machine changes (GPU, CPU threads, heap or RAM). A fixed profile is never
re-applied at launch, so a player's own changes to single settings stay.

**Auto respects the player's own settings.** Every time Auto applies a profile it records each setting's value.
Before it applies another (a step-down, a re-detect, picking Auto again), any setting whose value no longer matches
is **pinned**: the player set it, and Auto leaves it alone from then on, stepping down only the rest. Pins are kept
in `config/exile_core/graphics.json` and listed by `/graphics`. The pinnable settings are the ten vanilla options in
the table, Sodium's leaves and weather, and shaders (on/off together with the shader profile).

**Turning Auto off:** pick Low, Medium, High or Ultra. That applies the whole preset, clears the pins, and Auto
neither watches the frame rate nor changes anything again until Auto is picked.

**Where it lives:**
- Rules (pure, tested): `libs/exile-rules/.../rules/perf/` (`Detection`, `FpsWatch`, `PerfTier`, `Hardware`,
  `ManualPins`); `PerfRulesTest`, `ManualPinsTest`.
- Data: `mods/exile-core/src/main/resources/assets/exile_core/perf/profiles.json` (the tiers, GPU patterns and caps).
  A pack can replace it with `config/exile_core/perf-profiles.json`, and a new GPU line is a JSON edit.
- Client: `mods/exile-core/.../client/perf/`. `PerfClient` holds the choice, the watch and the command,
  `PerfSettings` names each setting and reads it back as text, `PerfApplier` applies a profile around the pins, `SodiumBridge` sets leaves and weather, `IrisBridge` turns shaders on or
  off and writes the chosen Exile Lantern profile's values into `shaderpacks/<pack>.txt`, and `SodiumPerfPage` is
  the Video Settings page (Sodium 0.8's config API).
- The player's choice is saved in `config/exile_core/graphics.json`.

## Measuring

`mods/exile-lens/tours/perf.json` is the benchmark. It runs in a fresh world (seed 2027) at spawn, in a dark forest,
with a herd of 24 mobs, and in flight over new terrain. At each spot it sets a profile with `/graphics`, waits for
the terrain to remesh, and records 20 seconds of frame times with Exile Lens's `@perf` step. Each sample is one row
in `screenshots/lens-perf.tsv`: mean, median and 1%-low fps, the worst frame, render distance, rendered sections,
entities, the integrated server's mean tick time, heap in use, and whether shaders are on.

```bash
CLIENT_TOUR=mods/exile-lens/tours/perf.json CLIENT_JVM="-XX:StartFlightRecording=filename=perf.jfr,settings=profile,dumponexit=true" pack/tools/boot-client.sh
```

`tools/perf/jfr_hot.py perf.jfr --after HH:MM:SS` shows where the render thread ("main" on macOS) spends its time, by
code owner (sodium, create, exile_core and so on) and by method. Use `--thread "Server thread"` for the integrated
server. The game slot rule applies (`tools/game-slot`): one game at a time, stopped when done. Another agent's build
on the machine skews fps, so note the load average next to each run. `--within PREFIX` (a package such as
`com.bokmcdok.butterflies`) lists that code's methods by inclusive share and the callers that reach it.

## Results

**30 Nov 2026, FPS pass (compiled, not yet measured).** The perf.json baseline was started at 20:05 (load average
about 60) and was stopped from outside at 20:18, during world creation, when the game-slot hold went on; no
after-run followed. The changes rest on JFR of the 30 Nov smoothness run (`fg27-build/smooth8g-run/run-full/run.jfr`,
the idle after 19:36, Auto picked Ultra with shaders on the M5 Max):

| Cost found (share of thread samples) | Thread | Change (DESIGN-CALLS § "The 8 GB client budget") |
|---|---|---|
| Create Cosmonautics' star plasma texture rebuilt every tick, 22.5% | render | redrawn every 4 ticks (item 13) |
| Bok's Butterflies' rest goal searching for a perch every tick, 8.4% (butterflies 15.9%) | server | at most once a second (item 14) |
| Contextual keys compiling regexes every tick, 1.6% | render | compiled once (item 15) |
| Iris shadow pass 6.3% (Ultra), Snow Under Trees 4.8%, Enhanced Celestials' spawn hooks 3.4%, Superb Warfare's camera trace 1.6% | both | not changed |

To measure: `CLIENT_TOUR=mods/exile-lens/tours/perf.json` with JFR (above), once on jars from before these changes and
once after, the same load average if possible; compare median and 1%-low fps per stop and the server's mean tick.
