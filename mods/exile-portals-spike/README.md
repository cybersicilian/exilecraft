# Exile Portals spike (#1571)

A throwaway client and server mod that answered two questions for Exile Portals (#1572, `docs/globe.md` § Exile Portals).
It is not in the root composite build and never ships in the pack. The report is on
[#1571](https://github.com/cybersicilian/exilecraft/issues/1571). Contact sheets and raw numbers are in `report/`.

**What it does.**
- `/portalspike open` builds a 21x21 platform at y 199 with a 3x3 hole. The hole looks down into a cave in the Undergarden.
- The server sends a far box: 5x5 chunks, 48 blocks below and 16 above the far end, as palette sections with light.
  After that it sends block deltas from a `sendBlockUpdated` mixin.
- The client meshes the box with vanilla's block renderer into its own static buffers. It draws them in one of four modes:
  - `STENCIL`: a stencil window after solid terrain.
  - `OVERLAY`: an unshaded far image, composited after the shader pack.
  - `GLOW`: a flat quad.
  - `OFF`.
- Falling through the hole changes dimension. The client cancels "Loading terrain" and keeps drawing the box until the real chunks are compiled.

**Run** (through the game slot, see AGENTS.md):

```bash
../../gradlew runClient -PspikeAuto
```

The game needs the pack's Sodium, Iris and The Undergarden jars in `run/mods`, copied from `pack-run/client/mods`. Sodium's jar-in-jar does not load from the dev classpath. For shaders, add `run/shaderpacks/ExileLantern.zip`.

`-PspikeSteps=sodium,cross,iris,iriscross` picks the parts to run. The driver writes `run/spike/results.txt` and screenshots, then quits.

**Worth keeping for #1572:**
- `FarBox`: a `BlockAndTintGetter` over sections that came over the network.
- `FarLightmap`: the far world's lightmap.
- `Crossing`: screen cancel, draw at home, prediction.
- `GpuTimer`.

The rest is scaffolding.
