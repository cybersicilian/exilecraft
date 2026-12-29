# Veil texture memory

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher settings](launcher-optimizations.md)

**Veil textures** is on by default for Normal and Compact. It requires Veil 4.3.2,
Sable 2.0.6 and NeoForge 21.1.267. Disable it with the launcher switch or
`-Dexilecraft.optimize.veilBuffers=false`. Sable embeds this Veil version.

## Resource reloads

Veil groups its own manually cleared framebuffers with those supplied by other
renderers. At reload, `FramebufferManager.free` drops that group from its map
before disposing of the rest. The .8 client logged three definitions. Veil's light
and post targets and Create Aeronautics' End Sea shadow target all specify
`autoClear=false`.

The manager now remembers each target it created. Before cleanup, it includes
only those that are still registered under the same name and identity in its
normal disposal pass. A caller that removes a target or registers one manually
takes responsibility for its lifetime. Per-frame clearing stays unchanged.

## Physical memory during reload

Mac OpenGL 4.1, separate Java 21 processes and a 192 MiB heap. Each process loaded
three successive sets of the same three definitions. Between sets the real Veil
manager ran its cleanup method. Each number is the median of three physical
footprint samples in decimal MB, taken with all three new buffers present. This is
the whole test process, including the JVM. Compare only within a row.

| Profile | Resolution | Original, first → third load | Fixed, first → third load | Difference on third load |
|---|---|---:|---:|---:|
| Normal | 1920 × 1080 | 530.0 → 628.6 | 531.0 → 527.8 | 100.8 MB |
| Normal | 3456 × 2168 | 635.2 → 963.3 | 635.8 → 644.6 | 318.7 MB |
| Compact | 1920 × 1080 | 531.0 → 628.6 | 530.7 → 530.6 | 98.0 MB |
| Compact | 3456 × 2168 | 647.5 → 966.3 | 648.0 → 648.0 | 318.2 MB |

These are individual pairs. Profile order reverses which process runs first.
Driver caching and OS memory pressure affect the readings. The ownership check
also queries GL directly after each cleanup. The original leaves three framebuffers,
four textures and one renderbuffer live per set. The fix releases all eight, while
detached and borrowed targets stay usable. The effect depends on reloading.
This does not establish an initial world-entry saving or an FPS change.

## First load

Both profiles defer Veil's bundled light and post targets. The manager keeps
the latest dimensions through resizes and runs Veil's original builder and
clear when a caller first requests a target. It restores the caller's texture,
renderbuffer, pixel upload buffer, separate read and draw bindings, viewport
and write masks. The original resolution and manual clearing stay unchanged. The Mac
depth-format correction is described below.

This applies only to the two definitions from `mod/veil`. End Sea shadows,
custom packs, manual buffers and editor definitions keep their existing
allocation paths. Asking for the full framebuffer map opens both targets.
The view stays live, so future reloads on that manager allocate immediately.
Moving creation can change iteration order.

The first-load fixture uses the same .8 definitions and reload fix in both
processes. The eager control labels the resources as a custom pack. The table
shows the eager process minus the deferred process in decimal MB. Each cell
uses three physical footprint samples after a two-second wait. Each row
represents one pair. The final column times the first Java lookup on the
deferred path in milliseconds, without waiting for GPU completion.

| Profile | Resolution | Before use | Light open | Both open | Light / post ms |
|---|---|---:|---:|---:|---:|
| Normal | 1920 × 1080 | 46.4 | 20.2 | 3.4 | 7.98 / 1.46 |
| Normal | 3456 × 2168 | 174.0 | 74.4 | 17.4 | 12.00 / 0.80 |
| Compact | 1920 × 1080 | 48.1 | 18.8 | 2.1 | 5.67 / 0.59 |
| Compact | 3456 × 2168 | 165.6 | 65.8 | 2.5 | 7.07 / 0.46 |

The original draw method requests lighting even with no visible lights.
The idle check below can delay that request. A post pipeline
or inspector can open both targets. Once both are open there is no storage
saving from deferral. Treat the remaining difference as run-to-run variation.
In the deferred process itself the post target added 16.7 MB at 1080p and
57–60 MB at the larger size. These measurements do not add to the reload
numbers or establish a whole-game memory minimum.

An earlier trial mixed setup reloads into each process and sampled after
350 ms. Its fully opened controls differed by up to 186 MB. The table uses
fresh processes without those reloads. Check first-frame cost in game,
especially the first light lookup.

## Idle lighting

Veil 4.3.2 normally opens the light target before checking the light list.
Both profiles skip this pass while the bundled target is still pending,
the light renderer has no registered types and all dynamic buffers are off.
With those conditions Veil would return false and disable already inactive
channels. The caller still unbinds. Empty passes omit the lighting profiler
section. Once any type registers, even a fully culled one, Veil runs as usual.
Reading the target directly or requesting the entire map still allocates it.

The comparison uses the installed draw method with and without this check,
with the same transformed managers in each process. It supplies a test
renderer for shader changes and runs Veil's actual light dispatch. These are
two rounds of fresh Mac OpenGL 4.1 processes using Java 21 with a fixed
192 MiB heap and first-tier compilation. The table gives the reduction in
physical footprint after 1,000 empty calls in decimal MB. Each measurement
takes three samples after two seconds and uses their median. Timings in the
last two columns show original / optimized. Empty cost is the median of
seven batches of 10,000 calls. Activation times the first call after adding a
visible light, including the deferred allocation and excluding GPU completion.

| Round | Profile | Resolution | MB saved | Empty ns per call | Activation ms |
|---|---|---|---:|---:|---:|
| 1 | Normal | 1920 × 1080 | 25.0 | 45 / 42 | 0.03 / 5.75 |
| 1 | Normal | 3456 × 2168 | 101.9 | 41 / 67 | 0.03 / 8.01 |
| 1 | Compact | 1920 × 1080 | 26.9 | 90 / 42 | 0.05 / 6.21 |
| 1 | Compact | 3456 × 2168 | 99.1 | 90 / 226 | 0.07 / 54.67 |
| 2 | Normal | 1920 × 1080 | 26.3 | 52 / 57 | 0.04 / 6.75 |
| 2 | Normal | 3456 × 2168 | 99.9 | 46 / 44 | 0.03 / 6.70 |
| 2 | Compact | 1920 × 1080 | 27.3 | 43 / 39 | 0.02 / 3.68 |
| 2 | Compact | 3456 × 2168 | 100.8 | 52 / 43 | 0.03 / 5.24 |

The initial and post-registration footprints differed by at most 1.6 MB.
The light saving disappears once opened. It overlaps the first-load numbers.
Empty-call timings were mixed. Compact at high resolution took 54.67 ms to
activate once and 5.24 ms on repeat. Check for a first-light hitch in play.
This fixture does not measure world FPS or how often real scenes qualify.

### Light depth on macOS

The original first lit frame on this Mac returned GL_INVALID_OPERATION
during the depth blit. Minecraft's MainTarget used 32-bit float depth and
Veil's renderbuffer used fixed-point 32. The bundled light renderbuffer now
uses 32-bit float depth when that matches MainTarget. The change applies at
creation and resize. It leaves other packs, stencil formats, manual targets
and other platforms alone. The check reads a color marker and the copied
depth value of 0.375 at the far corner before and after resize. Real shaders,
Iris and Windows still need coverage.

## Dynamic textures

Veil also creates five screen-sized images for albedo, normals, light coordinates,
light color and debug data. None is exposed by the manager until its bit is
active. Keep the texture names, formats, filters and wrapping modes. Start each
at one pixel. Expand a newly requested image before Veil notifies shaders.
Multiple layers contribute to the mask. Switching layers preserves earlier
images and their contents until Veil itself resizes the screen. On resize only
active images need full storage. A first activation can incur allocation latency.

| Requested channel storage | Original | Inactive | Albedo alone | All active |
|---|---:|---:|---:|---:|
| 1920 × 1080 | 41,472,000 B | 20 B | 8,294,416 B | 41,472,000 B |
| 3456 × 2168 | 149,852,160 B | 20 B | 29,970,448 B | 149,852,160 B |

These are image dimensions times channel sizes. The 1080p albedo example is
calculated. Padding, driver metadata and physical residency vary. The hidden
Mac fixture showed no measurable reduction in physical bytes from the untouched
images. Recheck dedicated GPU allocation and first activation on Windows.

## Reproduction

Use Java 21, the .8 client and existing NeoForge development caches. Run from
the repository root. Each invocation uses disposable files. The last four need
a desktop OpenGL context and open only hidden windows.

```sh
~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-veil-buffers.sh "$GAME"
~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-veil-buffers.sh "$GAME" --gl
~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-veil-buffers.sh "$GAME" --mac
~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-veil-buffers.sh "$GAME" --mac-start
~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-veil-buffers.sh "$GAME" --mac-lights
```

The fixture transforms the pinned managers and private texture record. It checks
all 32 masks, layered activation, pixel preservation, binding restoration, Iris
bypass and cleanup. It uses the actual framebuffer JSON, builders and legacy GL
backend. It supplies the window, GL capability queries and a render executor.
It omits game shader notifications and wrapper teardown. Verify a real resource
reload, End Sea shadows, lighting, shader toggles, resize, frame times and total
process memory on both clients after #3750 clearance.
