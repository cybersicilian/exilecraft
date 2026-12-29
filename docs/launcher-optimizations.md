# Hardware Auto and per-launch controls

Nightly .8, [#3709](https://github.com/cybersicilian/exilecraft/issues/3709). These are experimental multiplayer settings. The 8 GB Windows target still needs a gameplay test.

Open **Optimizations** beside the Java heap slider. The selected dot shows the saved choice. The Auto button shows the hardware recommendation even when a manual choice wins. Settings save immediately and take effect when you open a supported game through Exilecraft. **All auto** clears individual choices and leaves the memory selector and heap slider alone. To recover the normal visual settings, choose Standard and reset the individual choices. Use the same launcher to restore parked files before switching to another launcher version.

## Policy

* Memory Auto selects Compact up to 8,192 MiB of detected physical RAM, otherwise Standard. Compact defaults to a 4 GiB maximum Java heap, Standard to 8 GiB. A manual heap is independent. When RAM is unknown and no custom heap is selected, preserve existing settings. Pick a profile to override detection.
* Compact normally reports four processors to Java and lets soft caches expire sooner. Auto leaves the processor count alone on smaller CPUs. Both profiles share identical Java strings by default. Each setting can be changed without altering the heap limit.
* Shared optimizations run in both profiles. Cold assets use less resident storage in Compact, at up to 12,288 MiB RAM or with at most four CPU threads. Standard keeps visual detail. A known low GPU under Memory Auto also enables the view, mipmap, lighting and shader caps. The game records a coarse tier and an optional dedicated-card hint from the active GL renderer under `~/.exilecraft/render-tier`. The launcher ignores mismatched RAM, unknown renderers and hints older than 30 days. First launch can use RAM and CPU alone.
* Graphics Auto selects the active renderer in either memory profile. On the next managed launch a recognized Medium or better dedicated card can lift the Compact mipmap limit. Compact still budgets host-side assets and chunks separately. Manual switches win. Choose a fixed graphics tier in the game with the usual launcher safety limits. See [hardware checks](hardware-rendering.md).
* In the three client mod sections, On loads a feature and Off parks its files. Auto keeps the presentation features, except Distant Horizons in Compact. A missing optional Distant Horizons file remains absent in Auto. Keeping Iris available while pausing shader packs is intentional. Removing Iris is experimental because other mods reference it.
* In the three optimization sections On applies the saving. Off disables it. For example, **Pause shaders** On temporarily suppresses packs. Off lets the saved shader setting take effect if Iris is available. An option requiring an absent feature stays inactive with its preference intact. Existing safety exclusions and mod version checks still win.

## Light effects

In Compact, including Memory Auto on up to 8,192 MiB, turn **Light effects** On to cap play at 60 FPS and park six files across five features set to Auto. Those features are Animated menus (FancyMenu and Drippy), Sound physics, Particle Rain, Particular and Explosion effects. A lower frame cap still applies. 3D skin layers stay on in Auto. The skin layer cache has its own switch.

Choose On to keep an individual effect or Off to park it regardless of the preset. To undo the preset, choose Auto or Off for Light effects and relaunch through Exilecraft. Standard ignores the preset. Individual preferences persist, including a previous Off for skins. Switching the heap slider leaves the feature policy alone. Extra ambience stays independent. See [matched trials](play-measurements.md) for the separate checks.

## Releasing launcher memory

In Compact, **Close Exilecraft on game start** waits up to ten minutes for the selected instance’s early loading window. Choose **Keep open** while waiting or set the option to Off. Automatic close only disposes the idle Exilecraft window. Open dialogs, sign-in, other operations, another instance and custom profiles prevent it. Minecraft and Prism are left alone. Live launcher diagnostics pause while the launcher is closed. The next open scans recent reports again.

An isolated macOS Java 21 test created the launcher panel with a temporary home, two CPUs, a 512 MiB heap limit and an 890×540 offscreen paint. One second after painting, three fresh JVMs had physical footprints of 86,476,168, 86,246,768 and 86,279,512 bytes (median 82.3 MiB). The real window, updater and diagnostics can change this. Report any released launcher memory separately from game process measurements.

## Reversibility

The settings live in `~/.exilecraft/optimizations`. The launcher generates a marker and a matching set of Java arguments for the official launcher and Prism. Edits to the generated arguments make the profile custom. No automatic rewrite or feature moves persist for a custom profile. Older builds keep their previous launch policy. New client capabilities are marked by `META-INF/exilecraft/optimizations-v1` and `client-features-v1` in Exile Core.

[Feature groups](../launcher/feature-groups.json) use client-only pack pins. Verify SHA-512, both possible locations, and the listed libraries before moving any file. Keep FancyMenu with Drippy, Iris with both bridges and CreativeCore whenever AmbientSounds or ItemPhysic Lite needs it. Keep the lunar events core, libraries, controls, resource packs, gameplay and networking. Static screens use the pack logo, label and early loading lore. Punchy hand and body animations can be turned off separately. Fluid & Foolish stays installed.

Saved JARs live beside `.minecraft` as `.exilecraft-compact-<filename>.disabled`. Registration rolls file moves back on failure. Retry interrupted switches through Exilecraft. Resolve conflicts without overwriting player files. A changed pin needs a matching launcher. Dependency checks cover the shipped roster. Third-party additions may still require an optional feature.

## Matched runs

Use the same build, machine, heap, route, resolution, render distance, shader settings and warm-up. Start with Compact and All auto. Change one option in the panel or set one line such as `airScan=off` in the settings file while the launcher is closed. Valid values are `on` and `off`. Omit the line for Auto. A feature change can also deactivate dependent optimizations. Compare the full report each time.

For a separate lab trial only, first establish post-GC headroom with the unchanged 4 GiB Compact heap. On supported managed builds and with the heap slider reset, passing `-Dexilecraft.trialHeapMiB=3840` to the launcher JVM before `-jar` requests a marked 3,840 MiB heap for either profile. A second 3,584 MiB step is available after measuring the first. These sizes can cause long pauses or failure. The option is never automatic. Check the reported heap before recording. Re-register through Exilecraft without this JVM option to restore the profile default. Direct launches from the underlying launcher retain the last registered settings.

To break down HotSpot native memory, use the explicit launcher JVM argument `-Dexilecraft.benchmarkNmt=summary` before `-jar`. Only supported, managed game profiles get `-XX:NativeMemoryTracking=summary` and the accompanying marker. Confirm `nativeMemoryTracking` is `summary` in the registration report. Exclude instrumented runs from ordinary performance pairs. Register again without the argument and confirm `off`. Both bench options survive a signed launcher update from this version.

Read `.exilecraft-optimizations.json` beside `.minecraft`. Schema 1 includes `managed`, `buildSha256` from the release receipt when present, `profile`, `heapMiB`, `physicalMiB`, `threads`, `gpuTier`, `dedicatedGpu` and `options.<key>.{choice,enabled,kind}`. A dependent entry also names its immediate prerequisite in `requires`. For example, `punchySnapshots` needs `punchy`, which needs `firstPerson`. `closeLauncher` is a launcher preference only. Check whether the launcher actually closed before counting the benefit. Use only the latest successful managed registration. This is launcher intent and file state. Confirm loaded mods, applied hooks, real atlas dimensions and shader state in the running client. Compare two playable joins including reconnect, terrain traversal, menus, animations, first-use stalls and resource reloads. Record frame times, GC pauses, physical memory, swap and available system memory. Exclude death screens and failed joins from gameplay comparisons.

| Auto rule | Setting | Key |
| --- | --- | --- |
| Shared | File-backed mods | `archives` |
| Shared | Model paths | `modelPaths` |
| Shared | Animation imports | `azure` |
| Shared | GeckoLib meshes | `geometry` |
| Shared | Punchy model loading | `punchyGeometry` |
| Shared | Stream models | `streamGeometry` |
| Shared | Animation keys | `animationKeys` |
| Experimental, requires Animation keys. Expand bundled Frontier clips on first use. Savings decrease with playback. | Frontier animations | `coldClips` |
| Shared | Furniture models | `decocraft` |
| Shared. Requires Furniture models. | [Furniture rotations](mesh-memory.md#furniture-rotations) | `furnitureTransforms` |
| Experimental, off. Requires Furniture models. | [Furniture parts](mesh-memory.md#furniture-parts) | `furnitureIndex` |
| Shared. Requires Furniture geometry. | [Shared furniture surfaces](mesh-memory.md#large-furniture-models) | `furnitureColumns` |
| Shared | Furniture faces | `decocraftFaces` |
| Shared | Furniture geometry | `decocraftQuads` |
| Shared. Requires Furniture geometry. | [Furniture pages](mesh-memory.md#furniture-pages) | `furniturePages` |
| Shared | [Block registration rules](entry-rules.md) | `entryRules` |
| Shared | Generated resource folders | `generatedFolders` |
| Experimental, off | [Generated file names](mod-costs.md) | `generatedNames` |
| Shared | Block model variants | `exactVariants` |
| Experimental, off | Chiseled block samples | `chiselSamples` |
| Shared | Registry names | `registryNames` |
| Shared | Model exports | `punchy` |
| Experimental, Apple Metal only | Mac texture uploads | `atlasUpload` |
| Experimental, off due to possible Sodium texture coordinate rounding | Atlas layout | `atlasRows` |
| Experimental, off. Requires Punchy pose snapshots. | [Punchy snapshot names](mesh-memory.md#punchy-snapshot-names) | `poseKeys` |
| Shared | Punchy pose snapshots | `punchySnapshots` |
| Compact | Close Exilecraft on game start | `closeLauncher` |
| Shared | Share Java strings | `strings` |
| Compact | Expire soft caches sooner | `softRefs` |
| Compact | Four Java processors | `workers` |
| Shared | Fallback translations | `fallbackText` |
| Shared | Skip menu copies | `panoramaCopies` |
| Shared | [Moving structure lighting](performance.md#sable-lighting) | `lightSections` |
| Shared | [Block physics](memory-budget.md#sable-block-physics) | `sableProperties` |
| Shared | [Property layouts](memory-budget.md#ferritecore-property-layouts) | `propertyLayouts` |
| Experimental, off. Reuse chair shapes across wood types in Macaw’s Furniture. | Chair rotations | `chairRotations` |
| Shared | [Block shapes](memory-budget.md#block-shape-caches) | `shapeCaches` |
| Experimental, off | Wall shapes | `wallShapes` |
| Shared | [Machine shapes](memory-budget.md#combining-shapes) | `voltaicTurns` |
| Experimental, requires Machine shapes. Simplify eligible collision shapes once per quarter turn. | Batch machine boxes | `voltaicBatches` |
| Shared | [Shape unions](memory-budget.md#combining-shapes) | `voxelJoins` |
| Shared | [Submarine hulls](client-allocations.md#submarine-hulls) | `hullSettings` |
| Shared | [Recipe book checks](world-load-heap.md) | `ingredientChecks` |
| Shared | [Structure coordinates](world-load-heap.md) | `templatePositions` |
| Shared | [Recipe lookups](shared-client-memory.md#recipe-lookups) | `recipeRows` |
| Shared | [Ledger discovery](shared-client-memory.md#ledger-discovery) | `ledgerItems` |
| Shared | [Data pack text](world-load-heap.md#data-pack-text) | `recipeText` |
| Shared | [Registry tags](memory-budget.md#registry-tags) | `tagSets` |
| Shared | Block state IDs | `stateIds` |
| Shared | Smaller chunk buffers | `chunkBuffers` |
| Shared | On-demand armor inlays | `inlays` |
| Shared | Guide backgrounds | `guideLayers` |
| Shared | Boss damage | `damageSheets` |
| Shared | Release static mipmaps | `spriteMips` |
| Compact | Release painted pixels | `uploadOnly` |
| Compact | Skin layer cache | `layers` |
| Cold | Defer meshes | `meshes` |
| Cold | Resource lists | `locations` |
| Shared | Item tooltips | `tooltips` |
| Cold | Sky rendering | `sky` |
| Shared | [Accessory checks](mod-costs.md) | `slotNames` |
| Shared | [Weapon attachments](mesh-memory.md#attachment-name-checks) | `attachmentNames` |
| Shared | [Accessory sorting](mod-costs.md) | `slotOrder` |
| Shared | [Instrument checks](mod-costs.md) | `instrumentScan` |
| Shared | [Menu buttons](mod-costs.md) | `scopeProbe` |
| Shared | [Fairy Lights](mod-costs.md) | `fastenerScan` |
| Shared | [Season checks](mod-costs.md) | `dimensionName` |
| Shared | Acoustic scanning | `airScan` |
| Shared | Particle collisions (Sable 2.0.6) | `particleContacts` |
| Shared | Visibility checks | `culling` |
| Shared | [Biome Colors](client-allocations.md#biome-colors) | `biomeColors` |
| Shared | Sky textures | `skyKeys` |
| Shared | Vertex data | `vertex` |
| Shared | [Item data](client-allocations.md#derived-item-components) | `emptyPatch` |
| Shared | Model names | `modelPrefix` |
| Shared | HUD drawing | `hud` |
| Shared | Seasonal tints | `tints` |
| Compact | Smaller textures | `textures` |
| Compact | Smaller effects | `effects` |
| GPU and memory | Limit mipmaps | `mips` |
| Compact | [Short view](world-load-heap.md) | `distance` |
| Compact | Pause shaders | `shaders` |
| Compact | Simpler lighting | `vortex` |
| Experimental, off | Tinkers part models | `materialModels` |
| Experimental, off | Smaller sprite sheets | `smallAtlases` |
| Experimental, off | Shrink sheets on reload | `shrinkAtlas` |
| Experimental, off | Repeated animation frames | `frameStrips` |
| Shared | [Load world cues on demand](menu-memory.md) | `worldCues` |
| Compact | [Return idle memory](menu-memory.md) | `menuHeap` |
| Compact | [Limit spare terrain buffers](menu-memory.md) | `spareBuffers` |
| Experimental, off | [Smaller terrain allocations](native-pressure.md) | `terrainStart` |
| Shared | [Sound Buffer Memory](native-pressure.md#sound-buffer-memory) | `soundSizes` |
| Shared | [Release Unused Sounds](native-pressure.md#release-unused-sounds) | `soundCache` |
| Experimental, off | [Stream long sounds](native-pressure.md) | `streamLongSounds` |
| Shared | [Veil textures](veil-buffers.md) | `veilBuffers` |
| Shared | [Effect Buffer Memory](cave-effects.md#color-only-intermediate-targets) | `caveSwap` |
| Experimental, off | [Defer cave effects](cave-effects.md) | `caveEffects` |
| Experimental, off | Share frame buffers | `shareTargets` |
| Experimental, off | [Oversized textures](pack-hardware.md) | `largeSprites` |
| Shared | Cloud shading | `cloudVectors` |
| Experimental, off | GPU flocks | `flockInstances` |
| Experimental, off | GPU measurements | `gpuTimers` |
| Loaded | Animated menus | `title` |
| Loaded | First-person animation | `firstPerson` |
| Loaded | Third-person animation | `thirdPerson` |
| Loaded | Shader support | `iris` |
| Standard only | Distant Horizons | `horizons` |
| Loaded | Sound physics | `soundPhysics` |
| Loaded | Particle Rain | `rain` |
| Loaded | Particular | `particular` |
| Loaded | Explosion effects | `explosions` |
| Loaded | Presence Footsteps | `footsteps` |
| Loaded | AmbientSounds | `ambience` |
| Loaded | Cosy Critters | `critters` |
| Loaded | Perception | `perception` |
| Loaded | 3D skin layers | `skins` |
| Loaded | Better Animations | `animations` |
| Loaded | ItemPhysic Lite | `items` |
| Loaded | Immersive UI | `immersiveUi` |
| Loaded | Train perspective | `trains` |
| Loaded | Seamless loading | `seamless` |

The four [sprite and buffer experiments](shared-client-memory.md) are independent of the normal atlas layout. Leave them on Auto until testing on both profiles. Furniture faces and geometry require Furniture models. Unknown RAM in Auto without a manual heap leaves existing files and Java settings in place and invalidates any previous measurement report.

## Checks and release

With JDK 21, run `python3 launcher/build.py --test` in a disposable output location. Set `EXILE_TEST_FEATURE_GAME` to a matching managed .minecraft directory for a read-only source of real client pins. The test switches copies in temporary official and Prism profiles, compares restored bytes and checks the report. The hardware transition cases use simulated 8 GiB with a dedicated GPU, 7,904 MiB with shared graphics, missing RAM information and 32 GiB. They verify profile generation and file state. They cannot establish frame rates or RAM headroom. The release smoke test’s `--reuse` path only supplies files to the temporary profile.

Run `bash tools/perf/check-texture-reloads.sh /path/to/.minecraft` using the cached NeoForge development artifacts. The 384-layer 128×128 synthetic cache test holds 8 MiB of native pixels with the budget and 24 MiB without. A single oversized borrow can exceed the budget until the next miss. The reload tests use real files with stand-ins for GPU uploads. Neither measurement predicts total process savings. Check generated map, alchemy and heirloom uploads on a real renderer.

Include the launcher, exile-earlywindow, exile-compat, exile-core, exile-frontier, exile-legends, exile-tinkers and exile-wilderness in the shared .8 build. Retest after pack changes. Keep the minimum spec experimental until the 8 GB target passes.
