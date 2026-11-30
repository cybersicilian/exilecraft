# Memory budget: 8 GB

The pack must run with **8 GB given to Minecraft** (`-Xmx8G`), client and server alike. Singleplayer is the worst
case, because the client and the integrated server share that one heap. This page says how that is measured, what
the last measurement showed, and what keeps the pack inside the budget.

## How it is measured

- **Server:** `pack/tools/boot-test.sh` boots under `-Xmx${BOOT_XMX:-8G}` and writes a GC log to
  `pack-run/server/logs/gc.log`. A boot that only fits with more is a regression. Before 2026-11-29 the boot test
  set no cap, so on the 128 GB dev Mac the JVM could take 32 GB and an over-budget pack would still have booted.
- **Client (singleplayer, the worst case):** Exile Lens runs the whole pack under a cap:

  ```bash
  pack/tools/boot-test.sh                     # installs the client jars into pack-run/client/mods
  cd mods/exile-lens && ../../gradlew runClient -PlensPack=<dir with mods/ and config/> \
      -PlensXmx=8G -PlensGc=<dir>/gc.log -PlensTour=memory
  ```

  `tours/memory.json` makes a fresh world at render distance 12, flies 2,000 blocks through new terrain so chunks
  generate and unload, then waits at spawn. The number that matters is the **live set**, the heap left after a
  mixed or full collection (`->` side of the GC log's pause lines), not the heap in use, which includes garbage
  that has not been collected yet. Headroom is the budget minus the peak live set.

## Last measurement (2026-11-29, M-series Mac, Java 21, G1)

| Case | Heap cap | Live set (after a full GC) | Process (RSS) | Verdict |
|---|---|---|---|---|
| Dedicated server, idle, 167 mods | 8 GB | about 1.5 GB old generation after 2.5 h | 2.9 GB | Fits with room |
| Client + integrated server, fresh world at spawn, 191 jars | 8 GB | **4.1 GB** (three full GCs: 4,097, 4,104, 4,073 MB) | 8.7 GB in world, **14.5 GB peak** while loading | Fits, about 4 GB headroom |
| Dedicated server, full pack (about 580 entries), fresh world, 90 s after Done (2026-11-30) | 8 GB | **3.7 GB** with the memory savers below (3,696 to 3,758 MB); 3,755 to 3,774 MB without | not taken | Fits, about 4 GB headroom |

The 30 Nov server run (#1047) used the same install and seed twice, changing only the FerriteCore and ModernFix
options below: about 1% smaller, because the largest cost is the pack's 4.6 million block states (about 520 MB for
the state objects alone) and their item stacks, which those options do not remove. The client was not re-measured
(#443).

- Client start to title screen took about 7 minutes; the heap grew to 7.7 GB committed during resource loading, but
  most of it was garbage: mixed collections left 4.6 to 4.9 GB, and the full GCs in the world left 4.1 GB.
- The process is far bigger than the heap. Texture atlases are stitched in native memory, so RSS peaked at
  14.5 GB during the resource reload and settled near 8.7 GB in the world. That is why players need a 16 GB machine
  for an 8 GB allocation.
- **Not yet measured:** the flight through fresh terrain (the client crashed on joining the world, #425, and a second
  run without Immersive Portals was killed during loading), a host with friends connected over e4mc (each player
  adds the server-side chunks around them to the host's heap), and the client-only live set when joining a
  dedicated server. These are #443.

## What keeps it inside

- ModernFix, FerriteCore, Lithium, Entity Culling and ImmediatelyFast are in the pack (`pack/ROSTER.md`,
  "Performance and shaders"). ModernFix's `dynamic_resources` is **on** (`pack/config/modernfix-mixins.properties`,
  #1047): block and item models are baked when the world first shows them. A mod that reads every model in
  `ModelEvent.ModifyBakingResult` defeats it, because ModernFix bakes and pins each model it is asked for there; ModernFix
  logs a per-mod breakdown ("Posting dynamic ModelEvent.ModifyBakingResult ... took"). Our mods wrap models through
  ModernFix's `onBakedModelLoad` instead (Exile Core's swinging doors, `SwingModelsOnDemand`). Also changed from the
  defaults: ModernFix `deduplicate_location` (share ResourceLocation strings) and FerriteCore `compactFastMap` (smaller
  block-state maps, `config/ferritecore-mixin.toml`); FerriteCore's `useSmallThreadingDetector` stays off (rare crashes).
- Simulation distance 8 for new players (`config/defaultoptions/options.txt`); the host's integrated server ticks
  every player's chunks, so this is the host's biggest lever on tick time.
- **Block states are the budget's biggest line.** Each state costs roughly 400 to 500 bytes of heap for the whole game
  (the state, its shapes and caches, its model key and variant string) before any model. Exile Core's state census
  (`logs/exile-blockstates.tsv`, written at every server start: per mod, then the top 200 blocks) names the cost. Every
  Compat is the largest source; its cuts sit in `everycomp-hazardous.toml` (the only file it reliably honours) and are
  listed in DESIGN-CALLS § "The 8 GB client budget".
- Every Compat generates its assets in `CACHED` mode (on disk, read like any pack), not `ALWAYS` (held in the heap).
- Render distance 12 is the default the budget is measured at. Distant Horizons is out (30 Nov 2026), so no far-terrain
  LODs or their worker threads count against it.
- A mod that pushes the live set above about 6 GB (75% of the cap) needs a measurement and a decision before it
  goes in; the boot test's GC log is the first place to see it.

## For players

Give the instance 8 GB (Prism: the instance's Settings, Java, Maximum memory allocation 8192 MiB; Modrinth app: the
instance's Options, Java and memory). A .mrpack carries no memory setting, so this is a one-time step per player. Use
the launcher's default Java 21 flags; no special GC tuning is needed. The host, who runs the world for everyone over
e4mc, is the one closest to the limit.
