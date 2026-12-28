# Nightly .8 pack-wide hardware checks

[Hardware profiles](hardware-rendering.md) · [Launcher](launcher-optimizations.md) · [Windows route](performance.md#check-a-windows-multiplayer-session) · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)

## Texture memory

In Standard, leave **Smaller textures** on Auto and enable **Oversized textures** (`largeSprites`) to try this. It defaults off because fine details can soften. Compact, an explicit texture choice, a configured Standard sprite budget and the full atlas override keep their own behavior.

The loader chooses whole Minecraft mip steps toward 256 px before stitching. Both edges must stay at least 32 px. Coverage checks at alpha 1, 26 and 128 can veto a reduction. Animations, custom constructors and user overrides keep their original path. The shared coverage scan now counts each threshold with integer arithmetic. A separate test checked all 256 alpha values against the old comparisons.

Replaying installed .7 assets through the .8 loader with the option off and on gave these decoded base pixel totals. The replay enumerated static block and item PNGs in each mod's primary namespace without metadata sidecars.

| Source | Changed / checked | Fewer MiB |
|---|---:|---:|
| CelesTech | 50 / 524 | 170.161 |
| Superb Warfare | 21 / 424 | 57.750 |
| Mobs of Mythology | 2 / 10 | 7.500 |
| Oritech | 9 / 544 | 6.750 |
| All 255 namespaces including the above | 96 / 91,779 | 258.093 |

Base RGBA bytes fell from 691.144 to 433.051 MiB. All resized pixels matched the reference mip and all other pixels matched the baseline. Only sprites selected at runtime contribute to the stitched atlas. Atlas padding, mip levels and driver allocation affect actual RAM, transfer and VRAM. The table cannot predict process savings.

## Machine model loading

**Vertex data** (`vertex`) runs in both profiles. On cache misses the parser converts short decimals with exactly representable integer operands by one binary32 division. Other inputs use Java's parser. On 53 installed CelesTech mesh files, all 15,998,896 array numbers matched Java's raw float bits. Conversion allocated 95.04 → 0.31 MiB on the test thread and used 433 → 381 ms CPU in one paired run. This excludes I/O, JSON token creation and the rest of loading. The allocations are cumulative.

## World rendering

Enable **GPU measurements** (`gpuTimers`, default off) and look for `GPU world-` in the client log. Consecutive NeoForge milestones after sky, cutout blocks, entities, block entities, tripwire, particles and weather delimit six intervals. Each includes other mods drawing between those boundaries. Missing endpoints discard the interval. Reports are cumulative every 600 complete intervals and at logout.

Wall time includes CPU work and stalls. Every eighth interval requests GPU timestamps when supported. A four-slot ring skips busy queries and never waits for a result. The world sampler never opens elapsed queries across callbacks. The local M5 Max driver exposed zero timestamp bits and 32 elapsed bits. It passed gap, teardown and external-query checks, with wall time only for world intervals. Local checks used no billable resources (USD 0 for all attempts).

## Reproduce

Use Java 21 with existing NeoForge 21.1.267 dev artifacts and the matching installed mod jars. Run one check at a time. The final argument opens a hidden GL window.

```sh
bash tools/perf/check-large-sprites.sh "$GAME"
bash tools/perf/check-hardware.sh "$GAME" --gl
```

On 8 GB Windows, check both profiles on shared and discrete graphics. Compare the same alive multiplayer route, renderer, view, shaders and mip settings. Toggle one option at a time. Check CelesTech panels and weapons up close, reload and rejoin, then compare actual atlas dimensions, process memory, VRAM, frame percentiles and stage logs. Confirm GPU samples on a timestamp-capable driver. Keep instrumentation off for final FPS comparisons.
