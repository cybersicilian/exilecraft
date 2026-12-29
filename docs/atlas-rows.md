# Nightly .8 · block atlas and shared memory checks

[#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Owners](http://exo/office/o-940d12ed4967) · [Combined acceptance](static-sprite-memory.md#combined-nightly-8-release-checks)

**Experimental in both profiles.** Auto preserves the original dimensions. Use the Atlas layout switch or `-Dexilecraft.optimize.atlasRows=true` only for controlled comparisons. Sodium packs terrain UVs into 15 bits. A smaller texture can shift a boundary across a sprite edge even if every floating-point lookup is correct.

## What changed

With trimming enabled, both profiles keep the packer's exact sprite positions. After stitching, Exile Core walks the placements once more and rounds the occupied height up to a 256-row boundary. The loader still applies its minimum dimensions. Only the block atlas is eligible, with a power-of-two starting height from 4096 through 16384, and mip levels 0 through 8. A missing, out-of-bounds or misaligned placement fails conservatively. No image is cropped or resampled by this step.

Fabric, Applied Energistics 2 and GuideME use normalized UV quadtrees. Simply shrinking the texture drove one Compact finder from roughly 7 to 352 MiB of heap in an early local probe. Many edges crossed a split at every depth. The three trees now index and query V in power-of-two units, with a scale local to each finder across reloads. Rendered UVs still address the real texture. The off control keeps all original dimensions and lookup units. The broader `-Dexilecraft.fullAtlas=true` also disables this change.

## Reproduce locally

Use JDK 21, the populated NeoForge 21.1.267 ModDev caches and the pinned game directory. No game or GL context is needed.

```sh
~/.local/bin/agent-check -- bash tools/perf/check-atlas-rows.sh "/path/to/.minecraft"
```

The replay applies four client mixins to eight target classes offline. It models directory sources in the vanilla client and the installed client’s top-level jars with .8 sprite policies, then runs STB packing at candidate sizes. It compares on/off runs with identical input and checks bounds, overlap, mip alignment, UV round trips, tree sizes and three queries on every sprite in each finder. It does not reproduce the complete resource stack, generated and single sources, nested packs, live ordering, reload minima, GPU allocation or other transformations on the targets.

| Modeled input | Padded → trimmed | Mip levels included | Raw RGBA8 difference | Nodes per finder off → on |
|---|---|---|---:|---:|
| Compact, cap on | 8192 × 8192 → 8192 × 4864 | 0–2 | 136.50 MiB | 149,179 → 149,179 |
| Compact, cap off | 8192 × 8192 → 8192 × 4864 | 0–4 | 138.53 MiB | 39,419 → 39,419 |
| Normal (Standard) | 16384 × 16384 → 16384 × 12288 | 0–4 | 341.00 MiB | 55,742 → 55,742 |

Client `5724fe596b2b`, 30 directory prefixes, 102,762 distinct sprites after 12 panorama exclusions. Each switch position passed 2,774,574 queries. Frame table SHA-256 `849ef5c1f573d2788787f8f11446b11e96d92fd31486073ca460cb3ac0682af8`. These differences describe one modeled texture. The real resource set may cross a different size boundary. Never subtract them from physical footprint or add them to separate image tests.

### Compact after hardware detection

On an 8 GB machine, [Auto can lift the mip cap](hardware-rendering.md) on the next launch after detecting a dedicated GPU. With trimming off, the same 102,762 Compact frames at mip 2 and mip 4 fit 8192 × 8192 in both cases. Mip alignment raised base area from 144.255 to 144.696 MiB. Full RGBA8 storage rose from 336 to 341 MiB. Each tested lookup tree needed 109,760 fewer nodes with the coarser alignment. Tree shape depends on placement. These counts measure neither live heap savings nor VRAM residency.

The separate `tools/perf/check-client-memory.sh "$GAME" --atlas-only` replay checks CPU image ownership on 91,779 static PNGs. It reloads the Compact sprite from the original resource for each depth. The simulated first upload released 32.29 MiB from 91,765 sprites with the cap, and 34.30 MiB from 91,735 sprites without it. Rebuilt levels matched the saved pixels at each depth. Unsupported sizes retain the chain. Verify the full generated atlas, reload peak and frame pacing on the target before attributing a process memory difference to this switch.

## Packed terrain vertices

Sodium 0.8.13 rounds the coordinate to 1/32768, moves it one step toward the quad center and encodes the direction. Its default terrain shader compensates using the texture size and the device's subtexel precision. At eight subtexel bits, a sweep of mip-aligned starting rows gives outward shifts of up to 0.067 texel at 4864 and 0.122 texel at 12288. The power-of-two controls stay 1/256 texel inside. The hardware may use a different precision. These checks model full-sprite boundaries. Visible seams require an in-game check.

### Terrain correction after .8

The opt-in now adjusts only the V shrink uniform during default terrain pass setup on Sodium `0.8.13+mc1.21.1`. It leaves the shader, vertex format, model data and U calculation alone. Auto, fullAtlas, absent Sodium and other Sodium versions skip the hook. A different shader can bypass the correction. Leave trimming off for unverified clients.

For an integer row and a height divisible by 256 up to 16384, the fractional part of the encoded coordinate is a multiple of 1/d, where d is the odd part of the height. Rounding can move the edge by at most (d − 1)/(2d) steps. Leave that fraction of the inward step in place plus one float rounding margin. Power-of-two heights keep Sodium's exact result. The probe found that at height 22016 an endpoint on row 22015 can wrap to zero in the packed field before shader setup. Keep larger original atlases intact.

The Java 21 test extracts the woven uniform calculation, supplies the atlas and subtexel precision, captures both floats before upload and runs the installed vertex encoder. It checks the GLSL expressions and models their decode on CPU. All 3,194,880 tested one-row endpoints at 256-row intervals of atlas height through 16384 stayed in their rows at 4, 8 and 12 subtexel bits. At 8 bits the padded controls had zero outward endpoints. The following counts compare the same trimmed layout with and without compensation.

| Directory inputs | Mode | Height | Outward before → after | Largest inward shift after, texels | Raw RGBA8 saved by trimming |
|---|---|---:|---:|---:|---:|
| .8 Light pilot | Compact capped | 4352 | 86,235 → 0 | 0.1292 | 157.50 MiB |
| .8 Light pilot | Compact uncapped | 4352 | 86,408 → 0 | 0.1292 | 159.84 MiB |
| .8 Light pilot | Standard policies | 9728 | 87,064 → 0 | 0.2859 | 554.13 MiB |
| .7 | Compact capped | 4864 | 97,183 → 0 | 0.1449 | 136.50 MiB |
| .7 | Compact uncapped | 4864 | 97,546 → 0 | 0.1449 | 138.53 MiB |
| .7 | Standard policies | 12288 | 68,562 → 0 | 0.2547 | 341.00 MiB |

Light pilot `99e7c49eea6e` provided 91,858 sprites, or 183,716 endpoints per mode. Frame table SHA-256 `977db3c4692f14b4a6599fb395bdd62f1acd17c178004cfcf532d3587f98840c`. Sodium, AE2 and GuideME matched published .8. The Standard row applies its policies to the same Light files. The .7 fixture has 205,524 endpoints per mode. The correction itself saves zero extra bytes. Counts represent potential crossings on full-sprite quads. The replay also checks 5% and 95% insets. Check fractional and degenerate UVs, face edges in motion, distant mips, transparent and animated surfaces, Veil and alternative shaders in game. The inward shift can change filtering. Require matched frame times and physical memory through reload and rejoin before promotion.

## Five checks for the combined client

1. **Atlas and native images.** Include Exile Core and the shared launcher setting. Record the live block atlas dimensions at boot and after two reloads. Compare the on/off switch at the same mip level. Inspect animated blocks and items, models using UV lookup, AE2, GuideME, shader packs and texture overrides. Watch both native memory and retained heap. Keep the original layout if either grows or sprites break.
2. **Class metadata.** The .7 recording provides aggregate counts and about 1,058 MiB of metaspace. Count class space once. A scan of 3,078 FancyMenu and Drippy classes on disk gives no loaded-class cost. Keep features available. Sample loaded/unloaded classes and used/committed metaspace at equivalent phases. Profile the paired menu switch separately if attribution is needed.
3. **Block states.** Alongside [state IDs and physics](memory-budget.md), FurnitureTable now caches one result per encountered block including misses. Check two property variants of the same block, ordered tag and namespace fallbacks, then rebind tags and reload rules. ID and save data stay unchanged.
4. **Renderer.** Include Satiscraftory. Verify a scan, expiration, another scan, resize, disconnect mid-pulse and rejoin. The private full-screen color/depth target should be released on the first inactive frame or logout. Check framebuffers, shader textures, post-disconnect plateau and second-join peak. This only helps when the scanner ran.
5. **Heap and actual RAM.** The .7 reconnect full collection left 3,673 MiB live. Keep Compact at 4 GiB by default. Require measured headroom and healthy frame times and pauses through reload and rejoin before testing 3,840 then 3,584 MiB separately. Match the .7 machine, window, scene and living time. Report the first 50 s separately from sustained play and from the second visit. The goal is 6,000,000,000 bytes for the game process. Also show 6 GiB separately. Track launcher, paging and pressure on an actual 8 GB machine independently.

## Check a saved flight recording

Run `python3 tools/perf/jfr_headroom.py heap.jfr` on a single client recording. Use `--start` and `--end` with ISO timestamps including the offset for matched phases. Use `--timeline` for individual collections and `--caps` to model the selected profile's heap sizes in MiB. The script joins events by GC ID and reports the prior class sample with its own time. It skips incomplete groups. A missing full collection stays unknown.

The .7 two-join file gave 305 paired collections and 71 class samples. Immediately after young collection 303, heap use reached 4,093.9 MiB, only 2.1 MiB below the cap. Full collection 304 paused for 1.150 s and left 3,673.1 MiB, 89.1 MiB over the proposed 3,584 MiB cap. The maximum observed post-collection metaspace was 1,058.6 MiB including 226.7 MiB of class space. Separate young occupancy from full-GC retention. A positive arithmetic margin alone says nothing about allocation bursts, JVM ergonomics, resident pages or smooth play.

In a separate mock registry check, 3,000 furniture queries required three cache rows, preserving property priority, ordered tags, namespace fallback, misses and invalidation. Verify the actual datapack and tag lifecycle in game.
