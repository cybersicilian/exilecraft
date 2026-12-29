# Effect buffers and screen previews

## Color-only intermediate targets

**Effect Buffer Memory** (`caveSwap`) defaults on in Compact and Standard.
Turn it off in the launcher or set `-Dexilecraft.optimize.caveSwap=false` and restart.
The separate **Defer cave effects** option stays off by default. The two settings can be combined.

The five-effect hook requires Alex’s Caves Continued 1.1.3 and NeoForge 21.1.267.
It covers the registry’s three private chains plus [Minecraft blur and entity
outlines](#blur-and-entity-outlines). The property keeps its original name so a
saved opt-out still disables the whole change.

## Sky Weave Depth

Ars Nouveau 5.13.5 draws a second sky for Sky Weave blocks. When no Sky Weave
has drawn for a second, the existing pass gate skips that draw. **Effect Buffer
Memory** then shrinks the private depth texture to 1 × 1 in Compact and Normal.
The last sky stays in the full-size color texture so a returning block can
sample it immediately. Before the next sky pass, the hook restores full depth
and Ars clears it as usual. After this first restoration the target
keeps its full depth, even if the blocks leave view. This limits the risk
of a driver stall to one release and one restoration per target.

The hook keeps the same framebuffer and texture IDs and follows target
replacement on window resize. It requires NeoForge 21.1.267 and skips
stencil, immutable and custom targets. Turning **Effect Buffer Memory** off
keeps the existing draw policy and full depth storage.

The Java 21 check applies the mixin to the published .8 jar, verifies the
color sampler and depth clear, and uses Ars’s own target setup in a hidden
OpenGL context. It compares every color pixel before and after each
transition and checks depth at the far corner, bindings, repeated idle
frames, resize, stencil recreation, version changes and the launcher opt-out.
Set `GAME` to the managed `.minecraft` directory.

```sh
bash tools/perf/check-sky-depth.sh "$GAME" --gl
bash tools/perf/check-sky-depth.sh "$GAME" --mac
```

The Mac test runs Auto and Off in separate processes in opposite order for
each profile. Use the median of the last five of 21 physical footprint
samples at each stage. Compare the restored target with the idle target in
the same process and subtract the same change with the option off. This
avoids treating memory that persists after destruction as a saving.

| Profile | Resolution | Idle Reduction | Release | Restore |
| --- | --- | ---: | ---: | ---: |
| Normal | 1920 × 1080 | 8.50 MB | 12.32 ms | 0.24 ms |
| Compact | 1920 × 1080 | 8.45 MB | 8.57 ms | 0.17 ms |
| Normal | 3456 × 2168 | 30.62 MB | 11.02 ms | 0.11 ms |
| Compact | 3456 × 2168 | 22.05 MB | 4.35 ms | 0.52 ms |

Each row covers one isolated comparison on a busy Mac. At 3456 × 2168,
Compact moved 30.61 MB in Auto and 8.55 MB in Off. Treat the difference
as approximate given the control drift. The timings include
a GPU wait. An earlier trial saw a 188 ms release and a transient 145 MB
swing in the Compact 1080p control. We discarded that pair and reran all
four after limiting releases. The separate final color check saw a 46 ms
Compact restoration. Check first-draw stalls, resize and returning sky color
with and without Iris in both clients. Whole-game RAM and FPS remain open.

## Lodestone scene depth

The same **Effect Buffer Memory** option controls Lodestone 1.8.2 on
NeoForge 21.1.267 independently of Alex’s Caves. Lodestone normally copies
main depth even for empty batches. Its particle shader takes scene color
directly from Minecraft. The cache starts at 1 × 1 and skips copies until
the first depth texture lookup, which can happen during uniform setup even
before a particle is visible. That lookup allocates and copies full-size
depth. Subsequent frames copy normally, including after resize and stencil
changes. A driver that rejects a depth-only framebuffer gets the regular
target. The depth-only path saves one RGBA8 image throughout active use.

The .8 mod scan found no other direct user of this cache in 385 manifest
jars and 50 overrides, including a search inside nested jars. If an add-on
needs the cache’s color ID or expects its public dimensions to reflect the
window before the first lookup, disable **Effect Buffer Memory** and restart.

Two hidden macOS GL runs used 16 fresh JVMs to test the pinned handler with
empty batches and then requested depth. Each memory range compares Off
with Auto, subtracting each process’s footprint after cache destruction.
Samples use the median of the last five readings over two seconds.
Transient driver memory made half-second samples unreliable. At high
resolution the difference after destruction was itself 8 to 10 MB.

| Profile | Resolution | Before lookup | After lookup | First lookup with Auto |
| --- | --- | ---: | ---: | ---: |
| Normal | 1920 × 1080 | 16.8–18.8 MB | 8.31–8.36 MB | 8.14–12.99 ms |
| Compact | 1920 × 1080 | 16.7–17.8 MB | 8.29–8.37 MB | 6.10–9.12 ms |
| Normal | 3456 × 2168 | 61.3–62.5 MB | 30.03–30.08 MB | 8.81–10.83 ms |
| Compact | 3456 × 2168 | 60.8–61.8 MB | 29.97–29.98 MB | 10.33–11.84 ms |

The first lookup includes a GPU wait. Off has already allocated and copied
the image by then. Over 24 empty calls before lookup the average time per
call ranged from 0.009 to 0.018 ms with Auto and 0.135 to 0.815 ms with Off.
An early lookup can eliminate most of this idle interval. These isolated
figures cannot predict game RAM or FPS. Check initial frame time, particle
intersections, resource reload, re-entry and Iris on both profiles.

With Java 21 and the pinned client dependencies, set `GAME` to the
installed `.minecraft` directory and run the following checks.

```sh
bash tools/perf/check-lodestone-depth.sh "$GAME" --gl
bash tools/perf/check-lodestone-depth.sh "$GAME" --mac
```

The GL check draws the installed Lodestone fragment shader with deterministic
vertex inputs. It verifies color and alpha at three depths, including a
resize, with stencil off, enabled at startup and enabled later. The Mac
check measures separate processes without the extra shader draw.

## Seamless Loading Screen

**Effect Buffer Memory** covers Seamless Loading Screen 2.2.1+1.21 on
NeoForge 21.1.267 in both profiles. The off setting keeps the original
storage behavior and the existing missing-folder fix.

The mod uploads a saved picture for the join background and fade. After
three seconds of uninterrupted gameplay with no menu or overlay, the client
checks both fade flags and texture ownership before releasing that picture.
It releases the private blur input on a separate frame once unbound. Shader
reloads reuse the input. While dormant, it records resizes without allocating.
The next background upload restores the input before the first draw. Direct
blur use can also restore it when there is no saved picture.

On exit the mod saves the image as usual. If it queues a world icon, the
worker keeps ownership until it finishes. Otherwise the render thread now
closes the capture even on errors. At the default Normal screenshot setting
(4000 × 1600), each unclaimed RGBA capture accounts for 25.6 MB of raw
pixels. This is a separate lifetime from the join textures measured below.

### Transition Measurements

Eight fresh Mac JVMs ran in sequence with a synthetic 4000 × 1600 screenshot.
The table compares changes in process physical footprint from the loaded
background to each stage, with the option off versus on. Each sample uses
the median of the final five readings. The reload column includes the
post-fade reduction. The last column shows residual drift after manually
freeing both sets of test textures. All units are decimal MB.

| Profile | Window | After Fade | After Three Shader Reloads | After Cleanup |
| --- | --- | ---: | ---: | ---: |
| Normal | 1920 × 1080 | 59.79 | 89.08 | 1.11 |
| Compact | 1920 × 1080 | 59.82 | 85.92 | 1.08 |
| Normal | 3456 × 2168 | 81.41 | 174.56 | 2.79 |
| Compact | 3456 × 2168 | 81.48 | 174.62 | 2.90 |

Each synchronized disposal took 0.30–2.66 ms in this run. A pilot under
load showed a long stall, so disposal is split across frames. At the larger
size the next join's decode, upload and restore took 27–28 ms versus
19–21.5 ms with the option off. The subsequent blit took 2.1–2.6 ms versus
6.5–7.7 ms. The timing sample omits the final shader draw. Measure actual
frame times, Iris rendering, saved world icons and repeated server changes
in both clients before drawing conclusions about 8 GB systems.

Run `tools/perf/check-transition-storage.sh "$GAME"` against the matching
.minecraft directory for version and opt-out checks. Add `--gl` to compare
five complete blur frames per profile with the bundled shader and test six
exit paths. Add `--mac` instead for the physical footprint comparison.
For each stage subtract `adjustedSavings.loaded` from its
`adjustedSavings` value to reproduce the table.

## WATUT screen previews

**Effect Buffer Memory** also covers What Are They Up To 1.21.0-1.2.7
on NeoForge 21.1.267. Its resize callback runs at the end of each
Minecraft post-chain resize. WATUT prepares two targets, a full-window
input and a separate scaled output. Only the first changes. The configured
preview size, cropping, blur, privacy choices and network path stay with
WATUT. The installed default output is 256 × 256. A server using full
previews can still request full resolution for the second target.

Before capture, the input uses 1 × 1 storage and remembers the latest
requested dimensions. On the first capture it grows before WATUT clears
and draws the screen. An active input can reuse both textures at the same
size when a full clear is possible. Scissor or write masks force the
regular resize so a partial clear cannot leave old preview pixels. A
replacement target supplied by another mod keeps its original behavior.

The first frame after ten seconds without capture can shrink the unbound
input once the screen is closed. If the render thread spent at least
4 ms growing the target, it stays allocated for that world visit.
It can shrink when the world closes. The guard uses elapsed time
inside the allocation call. GPU work can complete later. The first draw
and the first draw after release can still hitch.

At 1920 × 1080, the full RGBA8 and 32-bit depth pair holds 16.59 MB
of image data. At 3456 × 2168 the pair holds 59.94 MB. An active capture
uses both original full-size attachments. These are storage calculations.
Driver overhead, memory retained after release and dedicated VRAM can
all change the impact on system RAM.

In the revised hidden Mac test, each profile and size used a separate
Off and Auto process. The numbers compare each process with its own
reading after both targets were destroyed. The post-release difference
relative to startup reached 3.9 MB. Each sample uses the median of the last
five readings over two seconds. The release test simulated leaving the
world. The in-world cutoff was tightened from 16.67 to 4 ms after
these runs. The forced world-exit path is independent of that cutoff.
Differences during active capture ranged from 0.03 to 8.39 MB.
Treat that variation as noise, with no expected active saving.

| Profile | Window | Before use | After idle release | First bind CPU | First bind with GPU wait | Reopen with GPU wait |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Normal | 1920 × 1080 | 19.8 MB | 8.4 MB | 1.19 ms | 18.51 ms | 10.14 ms |
| Compact | 1920 × 1080 | 16.7 MB | 11.5 MB | 2.05 ms | 11.58 ms | 8.76 ms |
| Normal | 3456 × 2168 | 66.4 MB | 38.9 MB | 2.13 ms | 17.31 ms | 12.05 ms |
| Compact | 3456 × 2168 | 65.9 MB | 38.9 MB | 1.34 ms | 73.54 ms | 27.34 ms |

The batch of five resize callbacks included setup and varied from
21.9 to 472.5 ms with Off and 27.2 to 217.4 ms with Auto. Reducing allocations
did not yield a consistent speedup. These are isolated samples on a busy
machine. An early trial under load took 1.04 seconds to reopen once.
The current version
prepares its resize callbacks at setup and guards against slow repeat
allocations. Scheduling and driver costs still vary. The guard measures
the render-thread call without a forced GPU wait. Measure full frame times
before inferring a gameplay improvement.

Run with Java 21, cached NeoForge dependencies and the pinned client
directory. The hidden graphics check invokes the actual WATUT resize
callback and draws a synthetic screen through the installed horizontal
blur shader. It compares every output pixel across Off and Auto, including
reopening, masks and both preview sizes. A separate check verifies that
a replacement target binds normally. The test does not capture the
desktop or send data. Use `--mac` to add physical
footprint sampling in eight separate JVMs.

```sh
bash tools/perf/check-watut-target.sh "$GAME" --gl
bash tools/perf/check-watut-target.sh "$GAME" --mac
```

Verify the first preview, repeated inventory use, resize, screen close,
shader packs and rejoin with two clients. Check the receiving player's
image and frame times on both profiles. To restore the original behavior,
disable **Effect Buffer Memory** and restart.

## Shared color storage

On Compact and Normal, the three Alex’s Caves effects, menu blur and entity
outline share one full-size RGBA8 scratch texture per OpenGL context and
resolution. Each pass sequence writes `swap` before reading it and finishes
before the next effect starts. Only that intermediate color is temporary.
The nine framebuffer objects, all four final images, final depth and
individual stencil masks stay separate. Main framebuffer allocation is unchanged.

A chain restores its own texture filter before drawing. A scissored or
channel-masked clear resets the entire scratch image, then restores the
caller’s masks for the draw. A nested effect gets a temporary texture for
the duration of its passes. Resizing or closing one chain releases its claim
on the old image. Minecraft deletes the texture when the last user leaves.
One-pixel placeholders, replacement post-chain definitions and other effects
keep private storage. A mod reading a bundled `swap` after its chain returns
could see a later effect’s intermediate pixels. Use the final image instead.

The hidden GL checks compare all five outputs after drawing, repeated resize
and a real size change. They also verify independent stencil masks, rendering
inside another chain, recursive attachment restoration, clipped clears,
changing size on one chain and closing the original owner first. A real size
change now creates five full-size color images. At the same size it creates
none on the unmasked path. The cave registry alone creates four full-size
color images for its six targets. Test portals, Iris and shader packs,
outlines, menu blur, all three effects together, reload and rejoin in both
profiles before changing system requirements.

### Incremental Mac results

The baseline uses the previous optimized `CavePostChain` and `CaveSwapTarget`
at `8d8a4de`, including color-only swaps, private stencil masks and unchanged-size
reuse. Both arms run the same five bundled effects with stencil. Each resolution
uses four fresh Java 21 processes in previous, shared, shared, previous order.
The table reports reductions in decimal MB of process physical footprint.
Each cell shows both run orders. Each number subtracts the process’s own empty reading with the main target
live. The final column follows three same-size resizes and redraws.

| Resolution | Settled MB | Five effects drawn MB | Three resizes and redraws MB |
| --- | ---: | ---: | ---: |
| 1920 × 1080 | 33.31 / 36.52 | 36.45 / 33.29 | 33.28 / 33.28 |
| 3456 × 2168 | 120.24 / 120.32 | 117.10 / 123.52 | 120.26 / 120.44 |

The requested attachment total fell from 126,489,600 to 93,312,000 bytes
at 1080p and from 457,049,088 to 337,167,360 bytes at 3456 × 2168. The
difference is four RGBA8 images, or 16 bytes per pixel. All eight processes
returned within 1.4 MiB of their empty readings after cleanup.

The memory trial includes idle waits between samples. One resize in an
early trial took 4.2 seconds. The cause is unknown. Separate active redraw tests
alternated two otherwise identical sets of five chains in one context,
with sharing disabled on one set at allocation. Each profile ran 12 warmup
pairs and 64 timed pairs at 1080p. Each operation waited for GPU completion.
Median paired draw differences were −0.012 ms in Normal and +0.009 ms in
Compact. The corresponding resize differences were −0.028 ms for both.
These short fixture runs do not establish an FPS change, a game-session
memory saving or a minimum RAM requirement. Dedicated graphics cards may
show the savings in video memory.

The earlier tests below isolate other changes with separate scratch images.
Do not sum their measurements. The current `--mac-combined` commands compare
the original unoptimized effects against all enabled changes together.

## Alex’s Caves

The bundled irradiation, hologram and purple witch chains each run four passes.
They read color from `final` and write to `swap`, then reverse the direction and repeat.
No pass samples the intermediate depth. Minecraft clears the destination before drawing
with the depth function set to always pass. Keep scene depth on each private output and
omit the three intermediate depth textures. Each intermediate retains its own stencil
mask when enabled. Custom post-chain definitions, other effects and other owners of
the same resource names use the original attachments.

Java 21 and Metal OpenGL 4.1 with .8 ABCD assets passed 108 pixel comparisons across
both settings, including simultaneous effects, resizing, reload, separate stencil and
combined depth/stencil. At 1708 × 960 without stencil, the full-size component total fell
from 78,704,640 to 59,028,480 bytes. See the stencil results below.
The existing bumpy shader warned about its unused OutSize uniform on both paths.

Run `bash tools/perf/check-cave-effects.sh "$GAME"` with the .8 client directory.
On macOS append `--mac-swap` for a separate 3456 × 2168 test, using the same guarded
command described below with a 2 GiB cap. The fixture loads the actual effects, keeps
the main target live, and samples the hidden process in original, optimized, optimized,
original order. Both sides warm the same paths and keep eager allocation.

The first two four-process comparisons failed the 12 MiB empty-to-released baseline
check and were excluded. The final run used a pre-touched 224 MiB heap, Serial GC,
tier 1 compilation and one JVM processor on both sides. It waited five seconds
after warmup and two seconds at the settled, hot and released samples. The four
baseline shifts were within 2.5 MiB. At this size without stencil the two reversed
pairs measured 91.87 and 91.82 MB less physical memory after settling. Both measured
91.77 MB less after drawing all three effects. Synchronized target requests took
0.033–0.072 ms on the original path and 0.034–0.090 ms with color-only swaps.
This measures the isolated Mac process. Keep the transient allocation sample separate.
Check in-game shader packs, first draw, frame times and process peak on both profiles.
Discrete GPU savings may appear in VRAM.

## Five effects together

The combined Java 21 check keeps Minecraft blur and entity outlines plus
irradiation, holograms and purple witch effects on one main framebuffer.
All nine private targets stay live. The existing **Effect Buffer Memory**
switch controls all five chains on Compact and Standard.

### Repeated display resize

Minecraft can send a resize while the pixel dimensions stay the same. Keep
projection and pass matrix updates. When a private target already matches
both the view and storage size, reset filtering and clear its color, depth
and stencil in place. Changing pixel size, scissoring, partial write masks
or an unexpected target type keeps the original allocation path.

Before sharing color, the GL check counted nine full-size allocations on an unchanged
resize without reuse and zero with it. Actual size changes still made nine.
The test fills prior attachments, checks clears, bindings and filtering,
and compares five outputs before resize, after an identical resize and after
a true resize. All 45 pixel comparisons passed across stencil off, separate
stencil and combined depth/stencil. The other 126 comparisons also passed.

### Combined Mac results

Use the matching .8 client directory and the Java 21 environment described below.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-cave-effects.sh "$GAME" --mac-combined-hd
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-cave-effects.sh "$GAME" --mac-combined
```

Each resolution used four fresh processes in original, optimized, optimized,
original order. Both paths warmed up first. Each process used a fixed 224 MiB
heap and stencil on the main target. The sampler waited five seconds for the
empty baseline and two seconds at each settled draw. Each difference subtracts
the process’s own empty reading with the main framebuffer still live. Positive
values mean the optimized process used less physical memory.

| Memory saved | 1920 × 1080 | Reversed | 3456 × 2168 | Reversed |
| --- | ---: | ---: | ---: | ---: |
| After setup settled | 54.08 MB | 54.07 MB | 193.27 MB | 196.44 MB |
| After drawing all five | 42.42 MB | 45.29 MB | 153.01 MB | 156.29 MB |
| After three resizes and redraws | 42.55 MB | 45.89 MB | 152.91 MB | 156.29 MB |

All eight processes returned within 2 MiB of the empty baseline after release.
The combined result includes the earlier private stencil and depth changes.
Use it in place of adding the separate effect runs below. Immediate samples
can include driver allocations and are unsuitable for estimating the peak.

### Isolating unchanged-size reuse

A third four-process run at 1080p compared the same five optimized chains
at `6abe9e3aef` with this change. Both paths requested 126,489,600 attachment
component bytes. Each process sent three identical resizes and redrew all
effects between them. The median time to resize through GPU completion fell
from 48.67 to 36.49 ms across six samples per path. Times varied widely
(24.32–90.81 ms before and 17.66–64.29 ms after). The main target stayed
live and was excluded from the resize.

Immediate physical samples were 0.39–3.33 MB higher with reuse. After drawing,
the differences were within baseline drift. Attribute the resident savings
above to the combined buffer layout. The resize change removes nine allocation
calls and showed a lower median time in this small trial.

A synchronized resize in this fixture does not measure gameplay FPS. Check
GUI scale, fullscreen, portals, glowing entities and packs with the complete
game in both profiles. Discrete GPUs may show savings in VRAM.

## Blur and entity outlines

Minecraft loads its menu blur and entity outline chains during renderer setup.
Both owners resize immediately. They use the same initialization and private
stencil masks as the cave chains. The blur writes back to the main framebuffer.
The outline keeps full depth on its separate `final` target. Only `swap` loses
the unused depth texture. Both retain full resolution and filtering.

The hook is limited to `GameRenderer.loadBlurEffect` and `LevelRenderer.initOutline`
and checks for the original `vanilla` resource pack and the two expected paths.
Replacement post chains, other owners, and screens one pixel wide or high use
the original constructor. The shader programs and their inputs are unchanged.

Run the hidden test above to check both transformed call sites. The fixture also
runs the stock and optimized chains with the packaged shaders. All 18 pixel
comparisons matched, covering resize, stencil off, separate stencil and combined
depth/stencil. The checks also verify mask readback, depth on the outputs,
custom pack fallback and cleanup.

For the separate Mac comparison use Java 21 and the matching client directory.

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-cave-effects.sh "$GAME" --mac-screen
```

At 3456 × 2168 with stencil enabled, attachment components for these two chains
fell from 202,300,416 to 142,359,552 bytes. Each test used four fresh processes
in original, optimized, optimized, original order. Both paths warmed up first.
The main target stayed live. Measurements subtract each process’s empty baseline.

| Mac physical memory saved | First pair | Reversed pair | Repeat | Reversed repeat |
| --- | ---: | ---: | ---: | ---: |
| After setup settled | 74.17 MB | 77.28 MB | 77.30 MB | 77.25 MB |
| After both effects drew | 61.23 MB | 61.16 MB | 61.26 MB | 58.02 MB |

All eight released baselines returned within 2.7 MiB. Samples immediately after
allocation varied widely and do not establish a peak.

These measurements isolate the two screen effects. Measure all five effects
together in game before quoting a combined saving. Check menu blur, glowing
entities, shader packs, resource reload, portal crossings and frame pacing
under both profiles. A discrete GPU may account for savings in VRAM.

## Private stencil masks

In the .8 ABCD client log, Exile Portals enabled stencil on the main target before
Alex’s Caves loaded the bumpy shader. The earlier optimization skipped this case.
The three private `swap` targets now use 8-bit stencil renderbuffers. No pass samples
these masks. A driver that rejects the attachment gets a packed 24-bit depth and
8-bit stencil renderbuffer instead. Resizing recreates the mask and closing frees it.
The portal target, main framebuffer and three `final` textures stay unchanged.

The hidden GL test writes different patterns to the intermediate and output masks,
draws with stencil testing active and checks pixels and stencil readback. All 108
comparisons passed, including reload, resize and both NeoForge attachment modes.
A separate test forced the packed fallback and passed the same checks.

| Three chains at 1708 × 960 with stencil | Attachment components in bytes |
| --- | ---: |
| Original | 88,542,720 |
| Private masks | 68,866,560 |
| Forced packed fallback | 83,623,680 |

These totals count components. To measure the Mac process with stencil enabled, run

```sh
~/.local/bin/agent-check --gib 2 -- bash tools/perf/check-cave-effects.sh "$GAME" --mac-stencil
```

At 3456 × 2168 the same four-process protocol measured 116.13 and 116.05 MB less
physical memory at rest, then **92.03 and 91.88 MB less after all three effects**.
All four baselines returned within 2.5 MiB. The immediate allocation sample varied
in sign. No peak reduction is established. These results describe an alternative
to the no-stencil case above and cannot be added to it. A combined build still
needs portal crossings with shaders, simultaneous effects and a resource reload in
Compact and Standard. Measure actual Windows process memory and frame times there.

## Single allocation at reload

With **Effect Buffer Memory** on and **Defer cave effects** off, all six targets
are full size before the registry returns. Minecraft creates each target, may
recreate its buffers when enabling stencil, then resizes the chain to the window.
During construction only, the bundled targets use 1 × 1 storage. Minecraft still
receives the original size for its list of targets that must follow the window.
The registry’s immediate resize creates each full-size buffer once.

The hidden pixel test counts calls to `RenderTarget.createBuffers` during actual
registry initialization. It also checks the published dimensions when the main
target and window differ, plus first use, reload and release.

| Full-size allocations for three chains | No stencil | Stencil |
| --- | ---: | ---: |
| Original registry | 12 | 18 |
| Private masks at `7a38280665` | 12 | 15 |
| Single full-size allocation per target | 6 | 6 |

A separate comparison ran without allocation counters. Four fresh Java 21
processes used the same 3456 × 2168 Mac setup with stencil, in previous, new,
new, previous order. Each warmed both the original registry and its assigned
version, waited five seconds and measured one load and two reloads. The sampler
read physical footprint about every millisecond through GPU completion, and
again two seconds later. Values subtract each process’s empty baseline. All
four released footprints were within 3 MiB of that baseline.

| Median of six observations | `7a38280665` | Single allocation |
| --- | ---: | ---: |
| Sampled increase during load or reload | 885.10 MB | 406.76 MB |
| Increase after two seconds | 226.29 MB | 226.19 MB |
| Load or reload through GPU completion | 64.66 ms | 39.98 ms |

Matched peaks fell 478.33–478.40 MB in this fixture. Settled memory was
essentially unchanged. Keep this transient reduction separate from the earlier
resident savings. Resolution, driver and other work during a resource reload
will affect the game result. Check first load, reload and fullscreen changes
in both profiles on Windows before revising system requirements.

## One ready output

This client trial is off in both profiles. With **Effect Buffer Memory** on
and **Defer cave effects** off, use `-Dexilecraft.experiment.warmCaves=true`.
Normal (Standard) also needs `-Dexilecraft.experiment.shared=true`.
Remove the trial flag and restart to restore the usual three ready outputs.
Defer cave effects takes precedence. The existing version and resource checks
still apply.

At registry reload the three bundled effects get one full-size reserve
between them. The first request takes that unused framebuffer, including
color, depth and stencil. A queued effect can take it during processing.
Each remaining effect grows its own output on demand. No drawn image is
handed to another effect. Outputs stay large once requested, even when
the effect disappears. Closing the registry releases an unused reserve.
The shared scratch texture, menu blur and entity outlines are unchanged.

### Mac fixture results

One serial run with eight fresh JVMs compared the existing shared-scratch
path to the trial on Java 21 and Metal OpenGL 4.1 with stencil enabled.
The table gives the difference in process growth from the warmed empty
registry, in decimal MB. Each reading uses the median of the last five
samples over two seconds. Requests were purple witch, hologram, irradiation.
These are target lookups with a GPU wait. No world or game frame was timed.

| Profile | Window | Before requests | After one | After two | First / second / third lookup in ms |
| --- | --- | ---: | ---: | ---: | ---: |
| Compact | 1920 × 1080 | 38.14 | 38.08 | 18.91 | 0.19 / 6.04 / 5.59 |
| Normal | 1920 × 1080 | 38.11 | 38.19 | 19.02 | 0.27 / 7.21 / 6.08 |
| Compact | 3456 × 2168 | 137.30 | 137.30 | 68.50 | 0.17 / 6.75 / 6.62 |
| Normal | 3456 × 2168 | 137.27 | 137.30 | 68.57 | 0.18 / 11.77 / 7.75 |

After all three requests the difference was under 0.1 MB. After release
the two baselines drifted by up to 8.46 MB, so the last digits describe
the samples only. An earlier prototype measured 38.08–38.13 MB and
137.23–137.36 MB after one request. Avoid adding these numbers to the
deferred trial below. The two trials cover the same outputs.

Run `~/.local/bin/agent-check --gib 1.5 -- bash tools/perf/check-cave-effects.sh "$GAME"`
for the gate matrix, pixel and lifetime tests. Append `--mac-warm` for
process samples. In that report `off` is the existing shared-scratch path
and `auto` is the explicitly enabled trial. The table uses `adjustedSavings`.
The first lookup requires no new full-size allocation in any of six orders.
Secondary allocations can still stall a frame. Before considering a default,
check all effects, portals, actual shader packs with Iris, reloads and
rejoin in both profiles. Check any mod that caches framebuffer IDs before
the registry hands out its targets. Track real frame times and RAM in [#3709](https://github.com/cybersicilian/exilecraft/issues/3709).

## Deferred allocation

The **Defer cave effects** option is experimental and off in both profiles. It affects only the three Alex’s Caves Continued 1.1.3 post-processing chains. Toggle it in the Exilecraft launcher and restart. The published .7 build has no such option.

### What changes

The mod registers irradiation, hologram and purple witch effects. These earlier measurements use full depth on both targets with Effect buffer memory off. The launcher property `exilecraft.optimize.caveEffects=true` enables two client mixins on this version alone. Other mods, unknown resources and user-supplied post-chain definitions retain the original behavior.

The shaders still compile at resource load. Each chain starts with two 1×1 targets. The first request for the final target expands both to the latest window size before depth copy. A queued effect can reach processing first and expands there as well. The targets retain their identity and selected attachment layout. The draw restores read and draw framebuffer bindings, texture and pixel unpack bindings, viewport, masks, tests and clear values. Expanded storage stays live while playing. Back at the title screen or server list with the world and connection gone, each unbound pair shrinks to 1×1. Subsequent draws expand the same targets at the latest size. This also works with Return idle memory disabled. [Offline lifecycle checks](native-pressure.md) cover the menu behavior. The GL measurements below predate menu release.

### Hidden OpenGL measurements

On the M5 Max with OpenGL 4.1, both the original registry and the two transformed classes ran the actual three four-pass chains. The test uses an isolated file provider, window dimensions, clock and synthetic inputs. All 27 output readbacks matched byte for byte, including both stencil configurations. Repeated resize, first call through processing, an overridden source pack, a reload before first use and cleanup passed. Both versions warned that the bumpy shader lacks the OutSize uniform. No GL error was observed.

The following are **component bytes** queried at 1708 × 960. Driver allocation granularity, caches and physical RAM can differ.

| Case | Original | No effect used | One used | Two used | Three used |
|---|---:|---:|---:|---:|---:|
| Color and depth | 78,704,640 | 48 | 26,234,912 | 52,469,776 | 78,704,640 |
| Color, depth and stencil | 88,542,720 | 54 | 29,514,276 | 59,028,498 | 88,542,720 |

One-time expansion adds work. Across two local runs the first target request, including a GPU finish, took 1.71–11.61 ms with deferral and 0.003–0.15 ms without. The render check alone cannot predict gameplay frame time.

### Whole-process comparison in the fixture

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
