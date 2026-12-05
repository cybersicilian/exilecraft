# Biome icons

The Ledger pictures a biome (the Bestiary's ranges) with a 16x16 sprite from the blocks atlas, `<ns>:biome/<path>`
(Exile Core's `assets/minecraft/atlases/blocks.json` adds the `biome` directory). This tool draws one for every biome
of the game, the pack's mods and our own, in one style: the shared day sky `7fabfe`, a 3x3 sun, two-row clouds, noise-shaded ground.

```bash
python3 tools/biome-icons/gen.py --sheet /tmp/biome-sheet.png
```

- `biomes.json`: snapshot of every biome that ships no icon and its own colours (sky, fog, grass, foliage,
  water, temperature). Grass and leaves are tinted from these, so icons follow the biome's data.
- `specs.py`: one scene per biome (sky, terrain profile, layers, water, features).
- `scene.py`: renders a spec. `paint.py`: pixel primitives (terrain, trees, props), biome-agnostic.
- Output: `mods/<mod>/src/main/resources/assets/<ns>/textures/biome/<path>.png`. Biomes of this
  repo's own mods go into that mod; every other namespace goes into exile-core.

**Adding a biome mod:** `gen.py --scan --check` rebuilds `biomes.json` from the game, `pack-run/client/mods/*.jar`
and this repo's mods (every biome with no `textures/biome` sprite anywhere) and lists the ones with
no spec. Add a spec for each, then run `gen.py`.
Output is deterministic per biome id, so re-running only changes icons whose spec changed.
