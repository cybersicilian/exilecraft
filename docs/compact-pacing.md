# Compact frame pacing

[Launcher options](launcher-optimizations.md) · [Windows test](performance.md#check-a-windows-multiplayer-session) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [#3750](https://github.com/cybersicilian/exilecraft/issues/3750)

**Frame pacing** is automatic in Compact. Turn it off and relaunch to disable adaptive pressure control and keep the regular median FPS check. Standard retains its previous defaults. Only Graphics Auto can lower a visual tier. Fixed choices and manual pins remain in effect.

* After five seconds of focused, living play, the controller checks the 99th percentile frame duration and counts frames over 50 and 100 ms. At 60 FPS, three frames over 50 ms with p99 at least 40 ms, or two over 100 ms, mark a slow interval. Lower caps raise the threshold. A menu, overlay, lost focus or reconnect clears the sequence. Three consecutive slow intervals let Auto step down. One isolated hitch cannot trigger a tier change.
* During slow intervals or memory pressure, the Sodium 0.8.13 submission estimate is capped at 1.5 ms, rising to 2 ms at 64 deferred and initial sections and returning to Sodium at 128. This is a scheduling estimate. Immediate builds, required jobs, staging byte limits and completed mesh ownership stay with Sodium.
* **Light effects** is opt-in for Compact under Optimizations. It caps the session at 60 FPS without raising lower limits or rewriting the video setting. Animated menus, Sound physics, Particle Rain, Particular, and Explosion effects use their lighter fallback when set to Auto. 3D skin layers stay on unless explicitly turned off. The skin layer cache is independent. Turn individual features on to keep them. Turning Light effects off and relaunching restores the usual Auto choices. The existing pinned client-only file groups handle removal and restoration. No gameplay files, recipes, saves or network messages change.

## Adaptive memory controller

The watchdog reads available physical memory and cumulative collection time every two seconds. The installed RAM threshold only selects a launch preset. A manual Compact selection works on larger machines. Frame pacing can also be enabled separately. Each optimization still requires its own hook and settings.

| Level | Available memory | Layer and spare buffer limits | Nonurgent look queue | Additional actions |
| --- | --- | --- | --- | --- |
| NORMAL | At least 2048 MiB | 8 and 12 MiB | 16 | Usual idle mesh delay of 300 ticks |
| WATCH | 1024 to below 2048 MiB | 4 and 6 MiB | 8 | Admit fewer background bakes |
| TIGHT | 512 to below 1024 MiB | 2 and 3 MiB | 4 | Pace terrain uploads and repack idle meshes after 100 ticks |
| CRITICAL | Below 512 MiB | 1 and 1.5 MiB | 2 | Also limit eligible multiplayer Auto views to four chunks and use minimal optional particles |

Two consecutive samples must both meet or exceed a severity before entering it. At least 150 ms of collection time in an interval counts as TIGHT. Recovery requires three quieter samples per step with at least 768, 1280 and 2304 MiB respectively. Unknown memory uses collection time alone. These thresholds need testing on Windows.

The client closes the oldest decoded source images between paints and on cache misses. A newly borrowed oversized image stays valid for its paint. Sodium releases only detached spare buffers after uploads. CelesTech compresses immutable mesh data on its existing worker and restores exact floats on use. No forced GC, unloading live models, deleting playing sounds or moving game files. Active voice lifetimes belong to the sound engine. Long sound streaming remains a separate opt-in experiment.

In multiplayer the client changes effective and requested distance together using the normal options packet. Short view must be enabled. The controller leaves fixed profiles, pinned settings and changes since the previous Auto application alone. It never writes these temporary limits to disk. Normal FPS-based tier changes remain independent.

## Verification

Run `bash tools/perf/check-menu-memory.sh` with Java 21 for the deterministic controller and real class transformations. Use the launcher offline tests for registration and file rollback. Compare the same world route with [the recorder](play-measurements.md) over two focused visits, movement through a town, factory, cave and new terrain, combat, menus and reload. Include a 30-minute Windows session, check missing effects and catch-up time, and compare p99 and worst frame, GC, available memory, paging and game working set. Report Light effects separately because it changes the cap and presentation. The 6 GB process goal and smooth play on 8 GB Windows remain unverified.
