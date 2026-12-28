# On-demand cave effects

The **Defer cave effects** option is experimental and off in both profiles. It affects only the three Alex’s Caves Continued 1.1.3 post-processing chains. Toggle it in the Exilecraft launcher and restart. The published .7 build has no such option.

## What changes

The mod registers irradiation, hologram and purple witch effects. Each has four passes and two screen-sized targets with color and depth. The launcher property `exilecraft.optimize.caveEffects=true` enables two client mixins on this version alone. Other mods, unknown resources and user-supplied post-chain definitions retain the original behavior.

The shaders still compile at resource load. Each chain starts with two 1×1 targets. The first request for the final target expands both to the latest window size before depth copy. A queued effect can reach processing first and expands there as well. The targets retain identity, depth and stencil behavior. The draw restores read and draw framebuffer bindings, texture and pixel unpack bindings, viewport, masks, tests and clear values. Expanded storage stays live while playing. Back at the title screen or server list with the world and connection gone, each unbound pair shrinks to 1×1. Subsequent draws expand the same targets at the latest size. This also works with Return idle memory disabled. [Offline lifecycle checks](native-pressure.md) cover the menu behavior. The GL measurements below predate menu release.

## Hidden OpenGL measurements

On the M5 Max with OpenGL 4.1, both the original registry and the two transformed classes ran the actual three four-pass chains. The test uses an isolated file provider, window dimensions, clock and synthetic inputs. All 27 output readbacks matched byte for byte, including both stencil configurations. Repeated resize, first call through processing, an overridden source pack, a reload before first use and cleanup passed. Both versions warned that the bumpy shader lacks the OutSize uniform. No GL error was observed.

The following are **component bytes** queried at 1708 × 960. Driver allocation granularity, caches and physical RAM can differ.

| Case | Original | No effect used | One used | Two used | Three used |
|---|---:|---:|---:|---:|---:|
| Color and depth | 78,704,640 | 48 | 26,234,912 | 52,469,776 | 78,704,640 |
| Color, depth and stencil | 88,542,720 | 54 | 29,514,276 | 59,028,498 | 88,542,720 |

One-time expansion adds work. Across two local runs the first target request, including a GPU finish, took 1.71–11.61 ms with deferral and 0.003–0.15 ms without. The render check alone cannot predict gameplay frame time.

## Whole-process comparison in the fixture

Four fresh Java 21 processes ran in original, deferred, deferred, original order. Each warmed both paths, closed them, then used a fixed 224 MiB pre-touched heap and an identical 1708 × 960 target without stencil. On the same Mac, the median of three macOS physical footprint samples at each marker was compared with that process’s empty marker. A separate experiment reusing one process had unstable starting levels, so only fresh-process comparisons follow.

At idle after two seconds the two differences were **79,708,160 and 79,970,304 bytes less** with deferral (median 76.14 MiB). The first allocation moved to use time. When all effects were requested back to back, transient process memory ran about 170 MiB higher than the already initialized control. Two seconds later the adjusted footprints differed by less than 0.4 MiB. Repeating the four fresh processes with the committed command returned the same 76.14 MiB median idle difference. That repeat showed a 170.28 MiB transient increase and at most 3 MiB difference after settling. Keep this feature opt-in. Test first-use pressure as well as idle savings, especially on a tight system.

On macOS append `--mac-footprint` to the command below to repeat this comparison. It starts four disposable fixture processes in sequence. Positive differences indicate lower memory with deferral. Driver timing can change results. No game session, player account or live Java process is inspected.

## Verification

Run `~/.local/bin/agent-check --gib 1.8 -- tools/perf/check-cave-effects.sh "$GAME"` from the repo with Java 21, Python 3.11+, a desktop GL context and the pinned NeoForge artifacts. GAME is the matching .minecraft directory. This isolated driver test does not start the game. It uses the pack’s SHA-512 pin and verifies the target and pass graph first. No billable GPU resources were used. Local successes and attempts cost USD 0 in cloud charges.

Keep [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) open. Check first activation, all three effects together, portals with stencil, full screen, window resize, resource reload and rejoin with Iris present and absent on both profiles. Verify the first frame and compare real RAM, graphics residency, paging and worst frames using the [play recorder](play-measurements.md). Separate the in-game comparison from this fixture. The driver checks establish neither a player-session saving nor an 8 GB Windows minimum.
