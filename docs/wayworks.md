# Wayworks in Exilecraft

New normal worlds use `exile_wilderness:wayworks` for the Overworld. The client and dedicated server use the same `minecraft:normal` preset. Existing worlds keep their serialized generator. Explicit flat, amplified, large biome and single biome presets retain their definitions.

Wayworks shapes inland banks, channels and hills. Exile Wilderness pins the Flight relief model inside the mod. It needs no Python installation, external atlas, Flight jar or launcher flags. The native pack keeps its inhabited settlements, act gates and loot. Flight's showcase towns, Creative player setup and fixed tour destinations are separate.

## How the layers fit

- `SkyWiring` applies the seeded model to the terrain offset before Welkin uplift in the same pass as Boundary Seas. The 512-block Foundry reserve, offshore ground, outer shore and cloud peaks keep their original offset. The model fades in over 192 blocks and follows the altitude of the pack's continents. At a base elevation of 77 the full local offset matches Flight. Caves, jaggedness, structures and surface rules still affect the finished blocks.
- The normal preset keeps the multi-noise source and Overworld settings. TerraBlender, Lithostitched, biome rings, drainage, feature placement, ore, structure exclusions and progression surveys still use the pack pipeline. The Nether and End retain their settings. Additional dimension stems still come from the pack.
- The saved generator ID identifies this terrain version. Freeze its weights and seed conversion. Introduce a new version for any future terrain change that would leave seams on existing saves.

## Checks

Run `python3 tools/worldgen/tests/test_wayworks.py` with Java 21. Compare the embedded model from Wayworks with `.venv/bin/python -m flight.exile_export --check ../exilecraft/mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks`.

[Full pack acceptance](https://github.com/cybersicilian/exilecraft/issues/3440) requires the next authorized build and a guarded disposable run. Use normal creation with seed 27, inspect the saved generator and rings, visit spawn, an inhabited settlement and a Sealed Gate, and compare terrain and a player edit after reload. Check the server default, a second seed and a legacy save too.
