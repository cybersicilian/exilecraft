# Nightly .8 hardware rendering

[Multiplayer on 8 GB, #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher options](launcher-optimizations.md) · [Live route](performance.md#check-a-windows-multiplayer-session)

## Separate memory and graphics

Select Compact or Standard in the launcher. In either profile, choose Auto or a fixed graphics tier in the Ledger, Sodium or `/graphics`. A fixed tier applies the requested video options. The launcher can still cap distance and block mipmaps, pause shaders or park Distant Horizons. Auto continues to honor pinned settings and step down after slow frames.

The current OpenGL renderer and pack rules select the visual tier. The cheaper world tier controls the view and simulation radius, biome blend, particle count and entity distance. The launcher retains the heap, cache, asset and processor policy. Compact defaults to 4 GiB of Java heap and four visible processors on the target PC. Ultra stays out of Auto when host limits rule out shaders.

| Simulated renderer on 8 GB | Auto visual | Auto world | Requested block mip levels after detection |
|---|---|---|---|
| Radeon RX 580 | Medium | Low, six chunks | 4 |
| GeForce RTX 4070 | High | Low, six chunks | 4 |
| Intel UHD 620, Radeon 780M, Apple M5 Max or unknown | Low | Low, six chunks | 2 |

Desktop GPU names are hints. The launcher remembers only RAM, tier and an optional dedicated marker, with no device ID. A legacy two-line hint stays conservative. First launch can start with a two-level cap. After the game identifies the active renderer, the next managed launch can lift that cap. A stale hint, mismatched RAM or invalid record cannot grant the exemption. Switching GPUs on the same PC can leave a previous launch hint until the next registration. Check the active renderer, real atlas dimensions and actual mip levels. Packs, alignment and available GPU memory still matter.

## High Seas sails on Windows

On the first launch with an active AMD or ATI OpenGL driver, Exile Core sets `visual.shaderpackSails = false` in `config/create_high_seas-client.toml`. This applies to new and existing profiles, including fixed graphics tiers. It leaves Iris enabled if selected and draws flat sails to avoid the High Seas shader probe that crashed during login. The active GPU determines eligibility, so an AMD CPU alone has no effect.

After the migration, `config/exile_core/windows-amd-sails-v1` preserves later choices in that instance. Removing just this marker reapplies the default on the next matching launch. Keep sails flat until the driver interaction is resolved. For the next build, [check first join and reconnect on Windows AMD](https://github.com/cybersicilian/exilecraft/issues/3784).

## Renderer controls

| Launcher setting | Auto | Mechanism and rollback |
|---|---|---|
| Release painted pixels (`uploadOnly`) | Compact | Atlas paper joins the existing GeneratedTexture path. Its fully painted 256² RGBA canvas can be closed after synchronous upload. Off keeps a DynamicTexture. |
| Cloud shading (`cloudVectors`) | Both | The underside reuses the rim until radius changes. Contiguous arrays let Java 21 vectorize shading. Off runs scalar shading. Both paths share the grid layout. |
| GPU flocks (`flockInstances`) | Off | A resident 720-byte bird mesh draws all visible birds in one instanced call. The CPU supplies position, heading, beat and opacity. The vertex shader moves both wing joints. Off uses the existing Minecraft vertex writer. |
| GPU measurements (`gpuTimers`) | Off | Log cumulative draw and vertex upload counts and sample every eighth draw on cloud and bird passes. Also measure [six world intervals](pack-hardware.md) with timestamps where available. Off skips instrumentation. |

The instance path requires OpenGL 3.3, no active Iris shader pack and vanilla position-color shader resources. It stages at most 171 poses in each of three separately fenced buffers. A zero-timeout check must pass before reuse. Busy buffers fall back to the original draw for that frame. A rejected program or failed map disables the path until reconnect. The renderer restores the program, VAO and buffer bindings. Logout retires buffers, fences, queries and cloud keys. The shape and shader are independent of world state and resource textures.

Timers prefer timestamp pairs. With only elapsed queries, skip an already active query. Read only available results four sample slots later. Missing counters report unavailable. Counts exclude uniforms, driver copies and other mods. The CPU bird path includes submission in the measured bracket. The instanced path times its draw after staging. Use frame times and CPU profiles alongside these measurements.

## Checks on 27 December 2026

Use Java 21, the populated NeoForge 21.1.267 ModDev cache and the installed .7 client (5724fe596b2b). The optional GL check creates a hidden window and reads validation pixels outside the production path. On macOS run it with normal window-system access.

```sh
~/.local/bin/agent-check -- bash tools/perf/check-hardware.sh "$GAME" --gl
```

* The launcher suite exercised official and Prism registration, edits, manual overrides and generated argument signatures. Fourteen client cases covered seven renderer strings and two memory budgets.
* The original bird writer matched 9,216 triangle vertices across 256 poses. Per bird per frame the vertex payload changes from 384 bytes to 28 bytes, excluding first upload. One local two-bird fixture transferred 5,200 bytes over 80 draws including the mesh. The equivalent expanded payload would be 61,440 bytes. Actual bus traffic and frame rate remain unmeasured.
* A hidden Apple M5 Max OpenGL 4.1 context rendered two visits of 80 draws with alternating poses. Two distinct images per visit, preserved bindings and clean teardown passed. The driver exposed zero timestamp bits and 32 elapsed bits. Each run returned six elapsed samples. The timestamp branch still needs a supporting driver.
* Scalar and vector cloud paths matched on 2,028,000 component checks and produced CRC32 5099f525 over 12 sea and underside meshes, also matched against the pre-change writer. The rim cache costs 16,900 payload bytes. A separate HotSpot C2 print of CloudGrid.shadeRows under batch compilation, disassembled with LLVM, showed four-lane ARM NEON floating-point subtraction, multiplication and addition. Other JVMs can choose scalar code.
* All checks ran locally. No billable GPU resources, USD 0 for attempts and completed checks. These are correctness checks and payload counts. No game FPS or whole-process improvement has been established.

## Combined acceptance

Include the launcher, Exile Core with exile-rules and Exile Wilderness in the shared .8 build. On the physical Ryzen 5 3600 and RX 580 target and on shared memory, compare both profiles with a matching route, world time, entities, focus, player state, resolution and warm-up. Test first launch, detection on relaunch, manual tier, pinned options, restored Auto, shader override, F3+T, the atlas book and reconnect. Check bird silhouettes during dry spring or autumn daylight and both cloud surfaces. Verify the fallback with shaders and pack overrides.

Use the existing Windows watcher and recorder. Compare one switch at a time. Keep timing probes out of the final frame comparison. Report p95 and p99 frame times, process working set against 6,000,000,000 bytes, available RAM, paging, GC, dedicated VRAM and shared GPU usage separately. Require two living visits per profile, including five minutes after reconnect. Keep GPU flocks opt-in until driver, visual and frame-time comparisons pass.
