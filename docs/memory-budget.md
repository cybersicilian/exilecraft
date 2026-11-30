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
  "Performance and shaders"), all at their defaults. ModernFix's `dynamic_resources` (load block and item models on
  demand) is off; it is the first lever if the client's live set grows (baked models are likely the largest part of it; not yet profiled).
- Render distance 12 is the default the budget is measured at. Distant Horizons is out (30 Nov 2026), so no far-terrain
  LODs or their worker threads count against it.
- A mod that pushes the live set above about 6 GB (75% of the cap) needs a measurement and a decision before it
  goes in; the boot test's GC log is the first place to see it.

## For players

Give the instance 8 GB (Prism: the instance's Settings, Java, Maximum memory allocation 8192 MiB; Modrinth app: the
instance's Options, Java and memory). A .mrpack carries no memory setting, so this is a one-time step per player. Use
the launcher's default Java 21 flags; no special GC tuning is needed. The host, who runs the world for everyone over
e4mc, is the one closest to the limit.
