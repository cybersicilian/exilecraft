# Compact compression trials

[8 GB investigation](https://github.com/cybersicilian/exilecraft/issues/3709) · [Nightly .8](https://github.com/cybersicilian/exilecraft/issues/3750)

Three independent experiments start off. Test one at a time on a disposable Compact registration. Leave Standard, the launcher heap, Distant Horizons policy and shared server files unchanged. Remove the relevant game JVM property and restart to restore the original path. Do not edit a managed profile in place.

## Duplicate block state references

`-Dexilecraft.experiment.stateMatrix=true` requires FerriteCore 7.0.3 and its state map. At the end of StateDefinition construction, retain the original immutable list and every state object. Share the list for an exact order match. For another dense order, store one unsigned byte per slot through 256 states or two bytes through 65,536. A transient identity index verifies the entire permutation. Leave tiny, oversized, missing, sparse, duplicate or incompatible tables alone. No cross-block sharing, ID remap, serialization change or alteration to property keys.

The transformed FerriteCore matrix passed every property transition by reference identity for synthetic definitions of 64, 256 and 1,536 states. Separate permutation tests covered boundaries and malformed lists. The extra indirection and startup index have costs. Check cold startup, real eligible counts, state changes, old saves, integrated and remote worlds, reconnect and frame times before enabling by default.

## Animated Ichor

`-Dexilecraft.experiment.ichor=true` requires Smaller effects, The Sift 2.0.6, Sodium 0.8.13 and the original interpolated 64-frame, eight-tick strips reduced to 64 pixels per frame. After a synchronous upload, preserve all base pixels. Store the upper levels as independent deflated differences from the preceding level. Compare each decoded record before handing ownership to the two-frame ticker. The original interpolation code blends the two slots. Advance the inactive slot only at a frame boundary. Rebuild the full chain on a second upload, additional mip request or fallback ticker. Unsupported sequences, shaders or inadequate savings keep the ordinary chain.

| Pinned .7 assets with .8 policy | Original upper levels, bytes | Packed records, scratch and two slots, bytes |
|---|---:|---:|
| Still, two mips | 327,680 | 115,005 |
| Flow, two mips | 327,680 | 114,402 |
| Still, four mips | 348,160 | 125,099 |
| Flow, four mips | 348,160 | 124,512 |

Direct deflation of the still strip missed the savings threshold. The final predictor passed it. Both limits include a further 65,536-byte margin for uncounted overhead. These are component sizes, excluding unchanged base images, Java headers and codec internals. On macOS OpenGL 4.1 the isolated vanilla delegates matched in all 640 sampled pairs over four 512-tick loops. Verify Sodium visibility changes, fluid motion, fast travel, reload, resource overrides and re-entry in the actual game.

## Standalone GPU textures

`-Dexilecraft.experiment.bc7=true` requests BC7 storage during synchronous loading of six 1024² Frontier base textures. Only Kaplan, Mossback Engine, Sapper Leviathan, Hundredcar, Iron Harrier and Selenarch qualify. No atlas, crack sheet, emissive mask, UV or shader path is compressed. Skip overrides, companion maps, nonstandard transfers and unsupported hardware. Driver compression is lossy and can increase load time. Verify the actual format, dimensions and byte count, read it back, require identical alpha, color error up to 32 per channel and overall RGB RMS error up to 3. Otherwise reallocate and upload normally.

The test Mac reported no BPTC. Unsupported hardware and the readback acceptance rules passed. The supported driver path still needs a Windows GPU. Each accepted texture requests 1 MiB of GPU storage instead of 4 MiB RGBA8. Driver residency and system RAM require separate observations. Check appearance and first-use latency before drawing conclusions.

## Checks

Run `bash tools/perf/compression/check.sh "/path/to/.minecraft"` with Java 21 and populated caches. Add `--gl` for the isolated hidden context. The class transformations run without the game. For acceptance use [matched play](play-measurements.md) with the same assets and controls, including a baseline with all three off. The checks do not establish the 6 GB process goal.
