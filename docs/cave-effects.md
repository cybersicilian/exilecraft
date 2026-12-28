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

Each comparison starts four fresh Java 21 processes in original, deferred, deferred, original order. Each warms both paths and clears them. Tests use a fixed, pre-touched 224 MiB heap and 1708 × 960 targets without stencil. The runner takes three macOS physical footprint samples 50 ms apart per marker and subtracts each process’s own empty reading from the median. The table reports the median of the two paired differences in MiB. Positive values mean the deferred version used less physical memory. The two runs use independent sets of processes.

| Identical rendering on both paths | First test | Repeat |
|---|---:|---:|
| Before use, after two seconds | +76.05 | +76.34 |
| After irradiated | +50.52 | +50.93 |
| After hologram too | +25.07 | +25.48 |
| After all three including purple witch | -0.27 | +0.16 |
| Two seconds after all three | -0.27 | +0.12 |

Both paths clear the background, copy depth and run the same shader passes. Each effect is exercised in sequence. Previous targets stay allocated. After the first background clear and before any effect the difference remained unchanged. The first requested target in a chain still has a cost. In the repeat the six synchronized requests took 0.042–0.172 ms on the original and 1.813–38.891 ms with deferral (median 2.992 ms). These include driver synchronization and scheduling. Only one took over 5 ms, during a shared build. Measure the first rendered frame in game before considering Auto.

The earlier control requested targets without drawing. That case showed 76.14 MiB less after settling and 170.28 MiB more immediately after requesting all three in the original four-process test. Only the deferred path issued new GL work in those requests. The apparent extra ~170 MiB disappeared with equivalent rendering. Use the matched comparison for an active scene. Absolute idle readings and first-use latency can vary with driver state.

The result now includes the change from empty to released in each JVM. A 12 MiB tolerance on this difference is just under half the size of one full-size chain. If any absolute change exceeds that bound the command keeps all samples and paired differences, omits the medians and exits with a failure. A further idle-only rerun failed this check when one process ended 138.08 MiB under its empty marker. The two draw comparisons and both earlier idle-only runs passed the same check. Avoid comparing the immediate startup marker before driver allocations have settled.

Run `~/.local/bin/agent-check --gib 1.8 -- tools/perf/check-cave-effects.sh "$GAME"` from the repository root with Java 21, Python 3.11+, a desktop GL context, cached NeoForge dependencies and the matching .minecraft or fixture directory for pixel parity. On macOS add `--mac-footprint` for the matched draws or `--mac-idle-control` for the request-only diagnostic. Each uses the pack’s SHA-512 pin and verifies the target and pass graph. The JSON contains raw bytes, paired differences and request timings in nanoseconds for the draw test. This uses a hidden GL context without a game, account or live process attachment. Local runs and attempts used no billable GPU resources (USD 0 in cloud charges).

Keep [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) open. Check first activation, all three effects together, portals with stencil, full screen, window resize, resource reload and rejoin with Iris present and absent on both profiles. Verify the first frame and compare real RAM, graphics residency, paging and worst frames using the [play recorder](play-measurements.md). Separate the in-game comparison from this fixture. The driver checks establish neither a player-session saving nor an 8 GB Windows minimum.
