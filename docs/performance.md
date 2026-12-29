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
2. In [.8](hardware-rendering.md), the world budget limits view, simulation, entity distance, particles and
   biome blending independently. Fewer than 6 visible CPU threads, a heap under 5,500 MiB or under 12,000 MiB
   of RAM caps that budget at Medium. Compact Auto uses the Low world budget. Recognized dedicated cards
   can keep a higher visual tier, capped at High when the host budget rules out Ultra. Integrated or unknown
   GPUs use the host ceiling, with Low in Compact. Fixed graphics tiers remain selectable in both profiles.
   Launch caps take priority over the requested values.
3. In a world, Auto watches the frame rate. When the median fps of a 30-second window stays under the profile's
   floor for two windows in a row, it drops one profile and shows a toast. It skips the first minute after joining
   or changing profile, and it only counts frames that are focused, unpaused and with no screen open. The floor is
   never above 85% of the fps cap or vsync rate. Auto checks the current cap and refresh rate at the end of each
   window. Auto never raises the profile. Picking Auto again re-detects.

Auto rechecks after a machine, memory profile or shader pause change. A fixed profile is never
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

## Multiplayer on an 8 GB computer

The goal of [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) is a signed-in player on the dedicated server with **8 GB of system RAM**. An 8 GiB Java heap leaves no room for native allocations or the OS. A 4 GiB heap is a test condition. A successful launch on a larger computer alone cannot establish minimum requirements.

When the pack has the `META-INF/exilecraft/compact-v1` marker, [the Exilecraft launcher](../launcher/README.md#computer-memory) can choose compact mode before the first resource reload. Default Compact caps the requested and visible radius at six chunks. A recognized Medium or stronger dedicated GPU can lift the two-level block-atlas mip limit on the next managed launch. Large static sprites can use smaller Minecraft mips as their base. Animated textures, custom sprite constructors and gameplay registries keep their original data. Iris shaders are suppressed for this launch. The compact Distant Horizons preference starts off and remains separate from the regular setting. Full game content, the connection protocol and the server remain the same.

### Check a Windows multiplayer session

1. Use the matching Exilecraft build and the same server and character for both visits. Close previous games. Record CPU, GPU, RAM, storage, desktop resolution and other significant activity. For the target PC, check Ryzen 5 3600, RX 580 with 8 GB dedicated VRAM and one 8 GB DDR4-2666 module.
2. From PowerShell in the checkout, run `& .\tools\perf\Watch-Exilecraft.ps1 -Summary`. Set `-Instances` to the Prism instances directory if needed. The watcher reads the active build, waits up to twelve minutes for the matching game and samples for up to 25 minutes. It launches nothing. It writes one local CSV with counters, a build hash and timings. It discards raw command lines and log text.
3. Start through Exilecraft. Check the exact installation in the downstream launcher. Enter the public world, wait for rendered terrain, move around, open the Ledger, and inspect an occupied Curios slot. Disconnect, reconnect and repeat. Spend at least five minutes in ordinary play after reconnecting. Record visible stalls, missing models, menu responsiveness and connection errors separately.
4. Read the local JSON report printed at the end. To review the same run again, use `& .\tools\perf\Measure-Exilecraft.ps1 -Path .\exilecraft-<session>.csv` with the actual CSV filename. It summarizes each loading, connecting, menu and world interval locally. For Compact, verify that `HeapLimitMiB` and `ObservedHeapMiB` both read 4096 and that `CompactRequested` and `CompactObserved` are true. The game reports the actual heap limit, available processors and initial framebuffer pixel count at first use. A missing reading means unknown. Record any mismatch between requested and observed limits. Look for two separate world entries and no error markers. Confirm both entries on screen. The `unverified` phase means the game reported entry without a local player sync. The report excludes this phase from timed visits. Check for a death screen and time spent in menus even on counted visits. Record loading and joining peaks, median and peak in-world working set, lowest available system memory and total system commit. Check sustained paging alongside visible stalls. An occasional page-in also occurs while reading game files.
5. The Java heap is part of the working set. Private commit, working set and system commit overlap. Keep dedicated GPU memory separate from shared system memory. Blank GPU counters denote unavailable data. A successful test requires headroom for Windows, tolerable frame pacing and ordinary gameplay on the physical machine. Keep the hardware claim open until that is observed.

On .8 the game logs `Compact runtime` at startup even if graphics are fixed. The watcher also reads the older .7 marker. Compare the observed process peak (`ProcessPeakWorkingSetBytes`) with the 6,000,000,000 byte target. `ObservedOver6GBBytes` gives the measured excess, including on a failed run. `Within6GB` uses this decimal target and `Within6GiB` uses 6,442,450,944 bytes. Both are null without byte counters, with a missing end marker or after a logged error. These fields describe only the observed memory peak. Check visit coverage, focused play, frame times and paging separately.

The last row carries final log counters and no memory readings. Look for both session and end markers, then check the visit spans, gaps and error flag. The summary counts public visits with at least 60 seconds of samples and no gap above 10 seconds by default. A counted five-minute revisit requires an earlier counted visit. Use the default three-second polling interval for comparable runs. Sparse data, earlier CSV versions and truncated recordings can still help diagnose problems. Treat them as incomplete evidence. Peak process working set is a lifetime counter. Each interval also shows its own maximum sampled working set.

**Adaptive memory on Windows.** Use a build containing the [controller](compact-pacing.md#adaptive-memory-controller). Select Compact and leave Frame pacing on. Start the watcher from the checkout before Play. Allow time to load and then play for 30 minutes.

```powershell
& .\tools\perf\Watch-Exilecraft.ps1 -Minutes 45 -Summary
```

Read the printed report. A missing `Adaptive` object means no valid telemetry. Check `MissingSequences`, `MaxPollLagMs` and coverage before interpreting a quiet period. A change in `PressureTransitions` shows a decision. Check `ResourceActionSamples` separately. Zero means there was no recorded layer release, spare deletion or early mesh compression. When pressure never occurred, the run did not exercise emergency behavior.

For the timeline, substitute the printed file name below. Compare the same route with Frame pacing off, including a reconnect. Inspect the period before and after pressure for headroom, sustained page-ins, GC and visible hitches.

```powershell
$run = & .\tools\perf\Measure-Exilecraft.ps1 -Path .\exilecraft-SESSION.csv -Timeline -AsObject
$run.AdaptiveTimeline | Format-Table Sequence,Level,FreeMiB,LayerClosedBytes,SpareDeletedBytes,MeshPayloadReductionBytes,WorkingSetMiB,PagesInputPerSec,P99Ms
```

Each CSV `AdaptiveV1` cell contains all new watchdog readings separated by a vertical bar. The timeline expands them by sequence and UTC milliseconds. Action counts cover the interval ending at the reading. The level is the decision at its end. A Windows poll can cover multiple readings. Compare `PollUnixMillis` and `PollLagMs` before attributing changes. Final log-only readings lack OS counters. P99 is from a newly completed five-second focused play window, capped at 250 ms. Blank means unknown.

Layer bytes count extra native pixels closed beyond normal eviction. Spare bytes count extra GL buffer deletions. Mesh bytes count the reduction in stored payload after early compression. These are cumulative actions. Reuse can reverse them, and driver or JVM memory may stay resident. Never add the three to estimate RAM savings. Upload limits and particle decisions count policy applications. View cap samples show when the temporary limit was active. Confirm process working set, shared and dedicated GPU usage, and smooth play separately. No raw log messages or account data are exported.

Run `& .\tools\perf\Test-Watch-Exilecraft.ps1` and `& .\tools\perf\Test-Measure-Exilecraft.ps1` separately for synthetic counter, path, log and privacy checks. These fixtures do not exercise Windows CIM providers or the game.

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

**1 Dec 2026, second FPS pass (#1333; DESIGN-CALLS § "The 8 GB client budget" items 25-30).** Four lanes (JVM/GC,
optimization-mod configs, render-thread costs, worldgen) found the costs below; perf.json tours on the M5 Max measured
main (`perf-1201c-before`, load ~26-33) against this pass plus the held G1 flags (`perf-1201c-after`, load ~34);
`unfocused_pct` was 0 on every row of both. Files are in `pack-run/` (TSV, JFR and gc log per run).

| Stop | Main: median / 1% low / worst | Pass + G1 flags: median / 1% low / worst |
|---|---|---|
| spawn, Low | 106.3 / 15.4 / 187 ms | 55.3 / 33.7 / 42 ms |
| spawn, High | 112.2 / 32.8 / 324 ms | 50.5 / 29.9 / 63 ms |
| spawn, Ultra (shaders) | 116.2 / 47.4 / 162 ms | 41.6 / 24.9 / 131 ms |
| forest, High | 114.0 / 35.0 / 127 ms | 48.3 / 20.5 / 109 ms |
| herd, High | 111.5 / 10.1 / 313 ms | 51.7 / 22.9 / 76 ms |
| flight, High | 113.8 / 34.0 / 174 ms | 47.6 / 15.9 / 285 ms |
| G1 full GCs in the run | 2 in the earlier 1 Dec run (996 ms, 1.10 s) | 0 |

How to read it: with the G1 set (15% reserve, 50 ms goal, fixed pre-touched heap) the full GCs and the 150-320 ms
frames went, but the median sat near 50 fps at every profile, Low included: at 120 Hz with vsync a frame that misses
8.3 ms falls to the next interval. The same code with the old flags reached 108.6 (forest, High) in a rerun too noisy
to tabulate (load 169, `perf-1201d-oldflags`). So the flags are held for a flags-only A/B (#1450) and what landed is the
code and config below, measured only as part of that run.

| Change | Cost it removes (share) | Where |
|---|---|---|
| Vanilla ambient-particle roll skips its zoomed biome lookup in quiet sections | 6.4% render thread, idle | exile-core `QuietAmbientBiomeMixin` |
| ParCool x Sable reflective lookups cached | 8.2% render idle, 3.7% render allocation | Exile Compat `PARCOOL_X_SABLE_METHOD_CACHE` |
| Iron's Spells' curio check kept per tick | 1.2% render, 1.9% allocation | Exile Compat `IRONS_CURIO_EQUIPPED_CACHE` |
| Contextual keys arbitrate only on change | 3.0% render allocation | exile-core `KeyContexts` |
| Folk looks kept per entity | 1.9% render allocation (townsfolk in view) | exile-commons `FolkRenderer` |
| Rain checks test storms before the biome | 1.1% server thread | exile-core `Sky` |
| Landmark start search, relay pylons | 38% fewer height scans; ~2% of worldgen workers | exile-wilderness `SiteSearch` |
| spark background profiler off | thread-dump sampling all session | `pack/config/spark` |
| ModernFix faster item rendering | GUI item panels | `modernfix-mixins.properties` (#1361 checks it) |

Harness fixes found on the way: the ~14.8 fps stops were macOS App Nap on the unfocused test window (Exile Lens now holds
a latency-critical activity; Dynamic FPS is off in tours), a client with no display now stops instead of hanging on
NeoForge's dialog, and Auto graphics no longer applies before models are baked (it crashed fresh first launches).
Left as issues: MineTorio resource patches 8-13% of worldgen (#1392), Ars Nouveau's second sky pass (#1393), allocation
leftovers (#1394), `processUnloads` chains (#1395), mods to try (#1396), Ian's content calls (#1397), G1 flags (#1450).

**2 Dec 2026, third FPS pass (3823b55e; compiled, not measured: no boots that day).** Ian: "your primary objective is
to improve FPS across all performance bands". The costs below hit every graphics profile, because they sit on the
render thread or feed the GC whatever the settings. In the 30 Nov and 1 Dec JFRs the stutter was long G1 young pauses
(20-30 ms median, up to 300 ms) with the old generation near full (5.5-6.4 GB live of 8 GB), so leaks and per-frame
garbage count as well as CPU.

| Change | Cost it removes | Where |
|---|---|---|
| Star plasma drawn off the render thread (pixel-exact port; the render thread only uploads) | 22.5% render thread on 30 Nov; the 4-tick throttle left a spike every fourth tick | Exile Compat `COSMONAUTICS_STAR_PLASMA` |
| Ars' second sky pass only while a Sky Weave block drew in the last second | a whole second sky render per frame (#1393) | Exile Compat `ARS_SKY_PASS_ON_DEMAND` |
| Monster Expansion's two full-screen scene copies only while a distortion drew in the last second | two framebuffer blits per frame | `DistortionFboManager` |
| A cloaked mob's shadow hidden per renderer | a reflective write to every renderer's shadow on every living render | `CloakedEffectInvisibilityEvents` |
| Cloud deck mesh kept on the GPU, rebuilt only on change; bank cover counted per chunk | the whole deck rebuilt and uploaded every frame; the bank set rebuilt per chunk load | exile-wilderness `DeckBuffer`, `DeckFootprint` |
| Celestisynth's animation layers on each player, not in static maps | every player seen, and their worlds, kept for the session | `CSAnimator` |
| Townsfolk body drawn as cutout with its overlays | one draw and a translucent sort per person | exile-commons `FolkRenderer` |
| Baked looks kept five minutes and their ids reused | a town re-baked in one frame when you turn round; render-type caches growing per bake | exile-core `LookBaker` |
| Zombie townsfolk's wearer worked out once a tick | 6-8 registry lookups per zombie per frame | `ZombieFolkRenderer` |
| Bench shelf and grid items only within 24 blocks; crates skip the rack renderer | up to 35 item draws per bench in view; a light read per crate per frame | `StumpRenderer`, `GearRackRenderer` |

Left as issues: townsfolk, bench and HUD costs from the review (#1880), the ~370 exceptions a second (#1881),
Cosmonautics' second overworld sky (#1882, Ian's call), a night stop for perf.json (#1883), and CelesTech's sky
sprites (#1362, plan on the issue). Measure with #1332.

**4 Dec 2026, fourth pass: server tick and client frame (compiled, not measured).** Ian: "let's figure out how we can
improve tick rate, fps, and all the other performance metrics". Three read-only surveys (third-party server tick,
third-party client render, our own tick and frame handlers) re-read the 30 Nov, 1201c and 1201e JFRs and the code; the
machine sat at load ~100, so no tour ran. Decisions: DESIGN-CALLS § "The 8 GB client budget" items 31-33.

| Change | Cost it removes | Where |
|---|---|---|
| `LocalSky.local` answered without the cache lock; darkness read once a second per chunk; chunk lat/lon kept per frame | a lock on every entity and block-entity tick; globe trig redone for every spawn, burn and brightness check every tick | exile-core `LocalSky` |
| Snow Under Trees walks chunks every 8th tick at 8x the odds; Serene Seasons melt the same | 4-7% server | Exile Compat `SNOW_UNDER_TREES_BATCHED`, `SNOW_UNDER_TREES_MELT_BATCHED` |
| Enhanced Celestials' lunar event kept for the tick on the server | 3.4-6.2% server (a year's schedule scanned per spawn check) | Exile Compat `LUNAR_EVENT_MEMO` |
| Wither Reincarnated's flee goal searches only while a wither is loaded | ~2% server, billed to Sable and Butterflies | Exile Compat `WITHER_AVOID_GATE` |
| Hotbar maps drawn one a tick, only where you stand | every carried map updated every tick, each pixel through the map inking | exile-wilderness `PlaceMaps` |
| Redstone signal reads check needs-power only for a signal above 0 | a callback allocation and tag check on every block's every signal read | exile-core `SignalNeedsPowerMixin` |
| Wire bundles with no extracting face return before the breaker | six signal reads per bundle per tick | exile-core `WireEnergy` |
| River currents every other tick, twice the push; multiblock watcher reads packed positions | block and biome reads per swimmer per tick; a BlockPos per controller per block update | `Currents`, `MultiblockWatcher` |
| Lightning rolls before the biome lookup | a biome read per player per tick | `BiomeLightning` |
| Cloud deck rebuilt five times a second, its fade in 1/64ths | 65x65 cover noise, 4,096 quads and an upload every tick | exile-wilderness `CloudDeck` |
| Townsfolk look worked out once per draw; worn meshes through the fast vertex path (positions and UVs pre-divided) | 3-5 `Looks.Who` per person per frame; 3-4x a player's vertices through the slow `addVertex` chain | exile-commons `FolkRenderer`, `FolkLayer`; exile-core `WornMesh` (#1880 items 2, 5) |
| Bench shelf list, cell offsets and cell art cached; what blocks hold drawn within 24 blocks | a list, `float[2]`s and two atlas lookups per bench per frame; stall, post and store items to 64 blocks | `Shelf`, `StumpRenderer`, `PartRenderer` (#1880 item 4) |
| Clothes layers, Immersive Armors piece ids and item-model textures kept | strings, ids and lists per worn piece per frame | `ClothesLayer`, `ImmersiveArmorsLooks`, `ItemModelLooks` (#1880 item 6) |
| HUD right rows read once, skill-row text laid out on change, level banner built once, marks' values cached | repeated small work every frame | `HudPlate`, `SkillRows`, `LevelBanner`, `MarkRenderer` (#1880 item 7) |
| Survey instruments read once a tick on the client; instrument faces' ids kept | 4-8 inventory and Curios walks per frame (compass bar, minimap, roll) | exile-core `Survey`, `InstrumentRoll` |
| Curios builds each item's cache key once | a default stack and a component string per "is it worn" call (1.3% allocation) | Exile Compat `CURIOS_ITEM_KEY_CACHE` |

Found and left: Species' `DisguiseTickContext.runQueuedTask` and Sable's `SubLevelInclusiveLevelEntityGetter.get` are
wrappers that the profiles charge for other work (#1290's Species line is a misreading), and Cosmonautics' `StarNoise` is
already off the render thread (`COSMONAUTICS_STAR_PLASMA`). Follow-ups are filed as issues: CelesTech's sky sprites need
pooling, not a static buffer, because every star twinkles (#1362); Quark's per-event wrappers (#1394); Weather2 particle
counts (Ian's call, #1397); Incendium's every-tick entity selectors; `jfr_hot.py` should skip wrapper frames; and the
smaller own-code items. Measure the pass with #1332.

**17 Dec 2026, in-play pass (type-checked with javac, not built, not booted, no after-run).** From a six-minute JFR of
Ian's running game (08:33 to 08:39, Wayworks overworld, simulation and view distance 16). The integrated server was 2 to
9 s behind about every 20 s through most of it. Shares are inclusive and overlap. Server thread: entities 54.6%, chunk
ticking 19.1%, block entities 11.6%. Worldgen workers: decoration 29%, structure starts 23%, noise fill 20.5%.
Collection was not the main cause (recent young pauses mostly 10 to 60 ms), though 7.5 of 8 GB was in use.

| Change | Share it was charged | Where |
|---|---|---|
| The cut-content audit (`-Dexile.unload.audit=true` only) asks each holder once, not on every read | 6.6% server, 2.8% render | Exile Compat `unload.DeferredHolderAuditMixin` |
| The Sift's ichor check: no enchantment lookup on an empty chest slot; a creature out of ichor looks every 4 ticks | 3.9% server | Exile Compat `SIFT_ICHOR_CHECK` |
| Data Anchor's second lookup of each ticking block entity skipped while no block entity data is registered | 3.0% server | Exile Compat `DATA_ANCHOR_BLOCK_ENTITIES` |
| Vanilla's avoid goal searches on every 5th asking | 2.3% server (Mowzie's goal) | Exile Compat `AVOID_LOOK_BEAT` |
| A Farm and Charm stove checks its ingredient count before planning a recipe | 2.1% server | Exile Compat `FARM_AND_CHARM_STOVE` |
| A trap reads its trigger when a neighbour changed, else on its 4-tick beat | 1.9% server | exile-core `Trap`, `TurretBlock` |
| A workshop table's plate (a room scan) refreshes only with a player within 40 blocks | 1.7% server | exile-core `WorkshopTableBlockEntity`, `MachinePlates.watched` |
| A landmark reads no slope where no spot's biome would hold it, and measures slopes from the best spot down | `SiteSearch` about 20% of worldgen workers, over half of it slopes | exile-wilderness `SiteSearch`, `SiteSurveys`, `LandmarkStructure` |

`SiteSearchTest` passes (4 tests): 4,000 random trials pick the same spot as the plain search. Mixin targets were not
validated. Checks to do in play, and the costs left alone: #3573. The noise-fill cull is separate work (`SkyCull`).

## Towns of fifty

Ian, 2026-12-17: "I would like NPC towns and villages to support seamlessly up to 50 NPCs"
([#3584](https://github.com/cybersicilian/exilecraft/issues/3584)). `CrowdGameTest` (Exile Command, batch `crowd`) stands
50 townsfolk with stations, crates and stores on one ground and times each one's tick in server-thread CPU; it fails
over 8 ms a tick. Run it alone with `EXILE_GAMETEST_BATCHES=crowd ./gradlew :exile-command:runGameTestServer` and read
the `CROWD` line.

| 2026-12-17 | 50 folk, a tick | Worst tick of one person | A cook, a tick |
|---|---|---|---|
| Before | 5.94 ms | 33.8 ms | 482 us |
| After | 3.31 ms | 12.1 ms | 156 us |

Read two runs against each other only when their `none` figure (folk with no trade) is alike: it is the same work every
time, so it says how fast the machine ran. It was 42 us before and 37 us in the run above. Two other runs after the cuts
read 0.72 and 0.92 ms, with `none` at 7 and 9 us: the machine was faster, not the code.

About two thirds of those fifty are idle, so a second test (batch `crowd_busy`, line `BUSY`) gives the same fifty fields,
woodlots, pastures and roads; 28 of them are then at work or on the way to it.

The budget only measures time inside townsperson entity ticks, after a 600-tick warm-up; it is not total server tick
cost or a client frame-time measurement. The test logs a single end-of-run task snapshot, but does not assert that most
folk are working throughout the measurement. `WAITING_FOR_MATERIALS`, `OUTPUT_FULL` and `UNPAID` are not productive
work even though they are not `Task.free()`. Before treating the budget as met, sample task states throughout the
measurement in a town with sustained supplies, mines and building sites, and report productive work separately from
waiting and leisure. Then profile a generated 50-person town in the full pack while playing nearby; inspect server tick
and client frame-time stalls as well as the NPC CPU share.

**Founding decision (#3584):** Keep ordinary hubs' ten-person cap for now: their design is a small starting settlement
that grows, and their initial population is also constrained by beds in the placed blueprints. Raising the cap alone
cannot guarantee a larger or functioning town. Cavern floor rooms add their own settlers after that cap, so ten is not a
universal hub maximum. Wayworks uses a separate 50-person cap and one settler per template bed; no generated town above
24 has yet been observed. Verify its actual beds, employment and frame/tick profile before changing starting sizes.

| 2026-12-17, the busy town | 50 folk, a tick | A farmer | A shepherd | Machine (`none`) |
|---|---|---|---|---|
| A fresh path every tick for whoever can't arrive | 11.79 ms | 381 us | 694 us | 35 us |
| A wait between failed searches (`Work.walk`) | 3.18 ms | 69 us | 103 us | 25 us |

**What is read once for everyone:** a town's stations, every skill in one search (`TradeStations`, every 60 s); what its
haulers look over (`HaulBoard`, every second, struck when one of them moves goods); its stock (`Hand.stock`, every 2 s);
and each cell of a room, once a scan (`RoomScan`). New town work should ask these before it searches for itself.

**17 Dec 2026, second in-play pass (no after-run).** Leftovers from the same recording:

| Change | Share it was charged | Where |
|---|---|---|
| An animal over 48 blocks from every player chooses its next goal every 8th tick, not every 2nd (not while hunting, hurt, ridden or led) | choosing goals was 9.1% server, all mobs | Exile Compat `FAR_ANIMAL_BEAT` |
| A level's lunar forecast is looked up once a tick | 2.1% server | Exile Compat `LUNAR_FORECAST_LOOKUP` |
| Serene Seasons' melting walks the chunks every 8th tick with 8 times the rolls | 2.0% server | Exile Compat `SERENE_MELT_BEAT` |

Side effect: goals picked by chance (a stroll, a sheep grazing) come up about four times less often for far animals.

**19 Dec 2026, third pass (javac only, not built, not booted).** A JFR of Ian's game from world creation through four
minutes of play (simulation distance 16 again, most of the play paused in menus, so only 330 server samples in play:
too few to check the 17 Dec cuts). JFR's clock ran 16 min 25 s behind the log's after the Mac slept at the title screen.

| Change | Cost | Where |
|---|---|---|
| Single player saves on a pause only once the pause has lasted 8 s (leaving the world saves as before) | each pause held the server 2 to 6 s (`saveEverything` 22% of the server thread in play; every "Can't keep up" in the log sat on a pause) | Exile Compat `PAUSE_SAVE_DELAY` |

Seen and left (#3573): The Sift's main portal search holds the server thread 16 s when a world is first made
(`SiftPortalStructure.findBestCandidate`, about 4,400 column heights); landmark ground reads are 8.4% of worldgen
workers (`SiteSearch.spots`; the slope reads of 17 Dec are gone from the profile); `FeatureSorter` behind
`applyBiomeDecoration`'s `Lazy` 7.4%; sculk patches 5.3%; Patchouli rebuilds its books on the first advancement packet
(5.7% of the render thread after joining). World creation took 3 min 23 s: 78 s of datapacks, 64 s making the levels
(wonder sites 5 s, drainage 15 s, land survey 25 s), 15 s of spawn chunks, 46 s of server-started work.

## Chunk generation

**7 Dec 2026, chunk generation pass (compiled: no; Ian: "improve and optimize chunk generation speed and loading").**
Read from `pack-run/perf-1204-before.jfr`, the `Worker-Main-*` threads (9,789 samples; 6,070 once Streams Reflowing's
samples are taken out, since that mod is cut). The globe's noise on the ball (`SphereNoise.compute`) was 47% of worker
time without Streams. Much of it re-read flat (2D) fields for a column it had just read: the aquifer's surface probe
(`NoiseChunk.computePreliminarySurfaceLevel`, 16%) steps down a column eight blocks at a time past the chunk's flat
cache and re-ran every 2D field at each step, and the climate sampler reads temperature and humidity at every biome
height. Structure starts' `getBaseHeight` was 15%: each ask builds a one-column noise chunk and scans it.

| Change | Cost it removes | Where |
|---|---|---|
| Flat globe reads memoised per thread and column (exact: an entry answers only its own function instance and column) | the 2D fields and their warp re-run at every height of a column outside a chunk's caches | exile-wilderness `FlatMemo`, `SphereNoise`, `SphereShift` |
| `getBaseHeight` answers kept per world noise (65,536 columns), every heightmap from one scan down to the ocean floor, dropped when the globe replaces the router; `-Dexile.baseHeightCache=false` turns it off | a noise chunk and a column scan per repeated ask and per heightmap (jigsaw targets per candidate and turn, start corners, landmark floors, a town's footprints read every two blocks for water: a quarter of server and worker time on 2026-12-12) | exile-core `BaseHeights`, `BaseHeightCacheMixin` |
| Play server writes regions with LZ4 | deflate on every chunk load and save | `pack/tools/play-server.sh` |

What a flat read is: no vertical scale and a warp built only from flat shifts, constants and vanilla's pass-through
wrappers (`FlatMemo.flat`). A chunk's copy of a function (mapAll) takes a new memo id, because its warp sits behind
the chunk's flat cache, which snaps to quart corners. Features ran one chunk at a time through vanilla's worldgen queue
(#1317: the next entry), and the other large shares were other mods' (Goety's wind shrine planner
about 7%, Blueprint's and Lithostitched's biome-source layers about 7%).
Measure it with #2691.

**17 Dec 2026, Sky culling (Ian: "can we implement the Wayworks culling?"; checked outside the game, not booted).** The
Wayworks Overworld's noise fill stops at a height over which a chunk can only be air. `DensityBounds` proves that height
by interval arithmetic over the chunk's own density functions (column fields read exactly, a 3D noise at the most it can
be, an unknown function without limit); `SkyCull` turns it into the cells to fill, a skyline over which the aquifer
answers air at once, and a lower start for the preliminary surface scan. Structures count up to 32 blocks over their
highest piece. No cut where old chunks blend in. `-Dexile.skyCull=false` turns it off. A density function of ours must say its limits
(`Bounded`), or the cull finds no cut above it.

A bench ran the game's generator, with the four mixins applied by Mixin itself, on the pack's Tectonic and Terralith data
and our own wiring (globe, Boundary Seas, relief without graded sites, spans, uplift). Cut and whole chunks matched in
every block, heightmap, fluid update and preliminary surface: 520 of 520 chunks (two seeds, Thanok's cavern, a third with a
structure near). 32 to 40% of the height was skipped. Timed side by side over 100 chunks on a loaded Mac, the fill took
14% less time in total (median pair 22% less, quartiles 3 to 32%); separate runs at different loads disagreed, so treat
it as rough. Cutting `getBaseHeight`'s single column too gave no gain, so it is left whole. Other mods' hooks on
the same code were read, not run. Measure it in play with #3573.

**7 Dec 2026, chunk steps in parallel (#1317, road 1 done in our own code; compiled: no).** Vanilla 1.21.1 sends every
generation step through `ChunkMap`'s one "worldgen" queue. Noise and biomes hand back futures that run on the worker
pool, but structure starts, surface, carvers and features did their work in place, one chunk at a time, on whichever
worker held the queue: in the Dec 4 run those four were about 47% of worker samples, and jstack during Chunky showed
1 of 17 workers busy. Exile Core now runs them on the pool (`ParallelSteps`, `ParallelStepsMixin`): the step hands
back an unfinished future, which frees the queue, and the chunk's task carries on when it completes, as it does after
noise. Each step holds the chunks it writes while it runs (`WriteAreas`): its own chunk, and for features the 3x3 round
it (Mojang's `blockStateWriteRadius`), so no two steps write one chunk at once; steps queue first come, first served
per chunk, and nothing blocks a worker. Which steps run in parallel is `config/exile_core-worldgen.toml`'s
`parallel_steps` (default all four; empty is vanilla). Loading saved chunks is untouched. The risk is another mod's
worldgen code that kept state assuming one queue; what was checked: our own static worldgen state is concurrent or
synchronized, Dynamic Trees' disc cache is a concurrent map with a synchronized generator, and Goety's wind shrine
planner already runs on the noise workers. If new chunks crash or come out wrong, drop `features`, then
`structure_starts`, from the list.

**7 Dec 2026, fifth pass: resources and leftovers (not compiled, not measured).** Ian: "a resource and performance
optimization passthrough". The machine sat at load ~290 (other tools' processes, not the game), so no build or tour
ran. Each change below is a leftover named on an issue, with the cost it was filed against.

| Change | Cost it removes | Where |
|---|---|---|
| Incendium's 1-tick clock folded from ~11 whole-entity scans to 4 (same work per entity, moved into helper functions) | 3.3% server thread (#2257) | `datapacks/exile-world` `incendium:clocks/main` override, `exile_world:incendium/*` |
| Each lunar event keeps one spawn multiplier per mob category | 2.7% server: an Optional, a map lookup and a boxed Double per spawn check (#2261 item 12) | Exile Compat `LUNAR_SPAWN_MULTIPLIER_MEMO` |
| Sable's physics block properties written once per data read, not once per level loaded | ~20 identical 0.3-0.5 s passes at world load (#2261 item 13) | Exile Compat `SABLE_BLOCK_PROPERTIES_ONCE` |
| Client Curios lookups by a stateless predicate go through Curios' per-tick cache | every slot walked per call, several times a frame, from Goety, Botania, CelesTech (#2261 item 14, #1394) | Exile Compat `CURIOS_PREDICATE_KEY_CACHE`, `CuriosPredicateKeys` |
| Wire bundles keep a `BlockCapabilityCache` per own face and per network end | two uncached capability lookups per transfer (#2261 item 4, first half) | exile-core `WireEnergy` |
| Monster Expansion's 29 long sounds (boss themes and the like) streamed: `stream` moved from the event, where Minecraft ignores it, onto each sound entry | each loaded fully decoded into sound memory at resource load | `monsterexpansion/sounds.json` (its misplaced `attenuation_distance` is #2724) |

The Incendium override changes one thing: an entity summoned by a mob's init is first checked on the next tick instead
of later in the same tick. Diff Incendium's `clocks/main.mcfunction` against ours on every Incendium update.

Left, with reasons on their issues: Curios
mirrors (#2261 item 1, dupe-sensitive), per-network wire versions (#2261
item 4, second half) and the EntityTick dispatcher (#2261 item 7). Measure the pass with #1332.

**9 Dec 2026, #2261 closed (not compiled, not measured).** The fifth pass's leftovers:

| Change | Cost it removes | Where |
|---|---|---|
| Fused mirrors planned only when a cheap hash of the hosts' parts and the worn mirrors changed (checked every tick; a full plan every second as a collision backstop) | the whole mirror plan per player per tick: Curios lookups, a TreeMap, an `ItemStack.copy` per mirror (item 1) | exile-core `CuriosFusedMirrors` |
| Wire walks kept per network (`WireGrid.Net`): a wire change stales only the walks on it or beside it; a tile back from a chunk load stales its neighbours' | one wire change anywhere re-walked every source's network (item 4, second half) | exile-core `WireGrid`, `WireEnergy`, `WireBundleBlockEntity` |
| Exile Core's thirteen `EntityTickEvent.Post` hooks behind one listener: the client side returns at once, the server matches an entity's class once (`ClassValue`) | fourteen listeners per entity per tick on both sides, each failing an `instanceof` (item 7) | exile-core `event/EntityTicks` |

Kept: item 9 (`KeyContexts.refresh` already arbitrates only on change; the rules' `when` tests read more than held
items, screen, vehicle and ground). Item 8 is #1880. The other mods' entity tick hooks (Frontier, Tinkers, Wilderness)
stay on the bus; they can move onto `EntityTicks` when next touched.

**9 Dec 2026, #1394 closed (not compiled, not measured).** Quark's per-event wrappers: the fifth pass misread Zeta. Its
wrapper function comes from a per-event-class map, so every handler of one Zeta event already shares it. Exile Compat
`ZETA_SHARED_WRAPPERS` (`zeta.SharedWrappers`) puts one memo in front of each function: the handlers of one NeoForge
event now share one wrapper (about 13 per GUI layer per frame and 4 per living tick before, 2.3% of client allocation).
It shares only the 27 per-frame and per-tick wrapper classes checked in Zeta 1.1-41 to hold nothing but the final
event; recheck that list on a Zeta update. That pass left Sable's particles (about 2.2%) alone. The allocation is inside Sable's
own particle mixin (`ParticleMixin.sable$moveWithSubLevels`, a bounding box, a hash set and six vectors per particle
move, plus `sable$checkSubLevelLightColor`). The later .8 pass changes only temporary storage.

## Sable particle contacts

Nightly .8 [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) enables **Particle collisions**
in Compact and Standard for Sable 2.0.6. Turn it off in the launcher or use
`-Dexilecraft.optimize.particleContacts=false` before startup to compare. This controls temporary
storage only. Particle count, ship collision math, tracking, inherited motion and light checks stay in place.

Four allocation samples in the first 50 seconds of the .7 Compact visit pointed at the per-move
FastUtil set, including campfire smoke and suspended particles. Exile Compat starts with the
smallest table and restores the original capacity before adding a second distinct ship. This
keeps collision order even when hash codes collide. Empty moves also reuse FastUtil’s empty
iterator. Overlapping ships pay for the small initial table before the set grows.

| Distinct ships | Stock tier 1 | .8 tier 1 | Stock with optimizing compiler | .8 with optimizing compiler |
|---|---:|---:|---:|---:|
| 0 | 616 | 456 | 272 | 112 |
| 1 | 616 | 496 | 232 | 152 |
| 2 | 616 | 648 | 232 | 304 |

Figures are temporary bytes per move in a Java 21 replay, averaged over 50,000 moves per case
after warmup. The second run uses `-Xbatch` to wait for compilation. A discarded version skipped
five scratch vectors in empty moves. Its hooks interfered with JVM allocation elimination and
raised the optimized single-contact case to 456 bytes. The .8 patch leaves those vectors alone.

Run `tools/perf/check-particle-contacts.sh "/path/to/.minecraft"` with Java 21, cached ModDev
dependencies and the matching Sable and Exile Compat jars. It transforms the actual handler,
substitutes a synthetic scan and collision observer, and stops before the final tracking kick.
The 291 cases per version cover duplicates, tracked and removed ships, hash collisions, growth,
motion and collision order. The replay cannot predict retained RAM or FPS.

Before release compare smoke on land, aboard one moving ship and between overlapping ships
in both clients. Check motion and tracking on departure and compare frame times and allocation rates.

## Sable lighting

Sable 2.0.6 checks up to 27 neighbours per changed light section. On the
static lighting path, each neighbour used a fresh stream to search the
Flywheel scene maps. The first 51.015 seconds of living play in the .7
Compact recording included 32 allocation samples at this expression.

**Moving structure lighting** checks the current maps directly. It keeps
Sable's scene selection, sublevel checks, coordinates and lighting updates.
A lone scene with a nonzero ID still participates. No lighting data is
cached across checks. The hook requires Flywheel 1.0.6 and the original
membership expression. Both clients enable it on Auto. Disable with
`-Dexilecraft.optimize.lightSections=false` or the frame diagnostics
switch `-Dexilecraft.originalFrameLoops=true`.

| Scene layout | Stock bytes/check | Both profiles bytes/check | Stock CPU ms | Compact CPU ms | Normal CPU ms |
|---|---:|---:|---:|---:|---:|
| Empty | 144 | 0 | 1.443 | 0.021 | 0.020 |
| Static only | 120 | 0 | 1.452 | 0.602 | 0.572 |
| One moving scene | 120 | 0 | 1.840 | 1.151 | 1.159 |
| Two scenes | 120 | 0 | 2.278 | 1.502 | 1.443 |
| Eight scenes | 120 | 0 | 5.388 | 3.078 | 3.304 |

These are medians of five warm passes of 41,472 membership checks per
layout with the Java 21 optimizing compiler and `-Xbatch`. With compilation
limited to tier 1, allocation fell from 192 bytes per check to zero for
empty and static-only maps, and 40 for the other layouts. The fixture
extracts the actual expression from the transformed Sable class and supplies
synthetic scene indexes and packed section positions. It checks every result
and 20,000 map edits against the original predicate.

Run `tools/perf/check-light-sections.sh "$GAME" --jit` with the installed
client directory and cached ModDev dependencies. After release clearance,
compare light updates on land and moving ships, at section boundaries and
after removing a ship. Measure allocation and frame times in both clients.
This replay measures temporary objects and lookup CPU only.
