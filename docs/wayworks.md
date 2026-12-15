# Wayworks in Exilecraft

The new normal preset selects `exile_wilderness:wayworks_living`. This is a source change. The earlier test installation used `exile_wilderness:wayworks`. Both IDs remain registered. Only the new ID enables the extra layers. Flat, amplified, large biome and single biome presets keep their definitions. Existing saves retain the generator they serialized.

## What to look for

- Outside the Foundry reserve, Flight's ridges and arches rise over Exilecraft's continents. Karst adds connected passages to the final density. The pack still chooses aquifers, ores, surface blocks, biome rings and the Welkin uplift. Uplift from Wayworks fades near sea level, the outer shore and high peaks. The first 512 blocks retain the original terrain offset. Karst cuts begin beyond 704.
- The existing drainage plan supplies streams, pools, falls and dams. Its final pass surveys both banks of a straight channel for an unobstructed sheltered crossing contained in one chunk. The Flight cover fields select plants along actual banks and gentle slopes. Local precipitation, temperature, ground and survival rules still apply.
- Try `/locate structure exile_wilderness:wayworks_market`. A new market contains four connected 32-block parcels with streets and furnished buildings. The thirteen compiled plans use the Act 0 palette with no inventory rewards. They depend on the pack's Chipped, Handcrafted, Lili's Pottery and Exile Core blocks. The regional building tradition also supplies nearby bridge profiles. Markets are physical structures. They do not register new Town Ledgers or spawn an extra population.
- The inhabited capitals keep their own residents, floor plans, shop roles, room furnishings, stairs and loot. Ordinary gables, tower roofs, merlons and avenue courses pick up the local or occupational tradition. Existing town upgrades and road builders keep their authority.
- In the Nether the model opens lower vaults above Y 24 outside radius 128. In the End it adds shelves beyond radius 1,088. Native dimensions, spawn rules, structures, high Nether passages and the central arena remain in the pack's pipeline. The Flight launcher and its Creative mode are separate.

## Implementation and replay

The saved Overworld generator selects a terrain version. `WayworksTerrain` adjusts the land before Welkin uplift. `SpanDensity` wraps the seeded router after sphere wiring so base columns and generated blocks use the same spans. `Waterside` runs at world generation, after drainage. `MarketQuarter` hands off to the native template piece after surveying the site; the piece grades a 24-block apron round the square so its streets meet the land as walkable slopes, not walls ([#3446](https://github.com/cybersicilian/exilecraft/issues/3446), `SiteApron`). Landforms, which come after the structures, skip a spot where any structure's piece (a market's apron included) stands within 8 blocks under or 32 over their ground (`StructureCover`), so no loess pillar stands in a square. `CityRoofs` draws inside the capital's normal chunk clip. Freeze inputs for published generator versions to avoid seams across chunk boundaries.

From Exilecraft run `python3 tools/worldgen/tests/test_wayworks.py` using Java 21. From the Wayworks repository compare the pinned Java kernels and the uncompressed market data with the following commands. Omit the check flag only when deliberately regenerating a new version.

```sh
root=../exilecraft/mods/exile-wilderness/src/main
.venv/bin/python -B -m flight.living_export --check "$root/java/com/cybersicilian/exile_wilderness/world/wayworks"
.venv/bin/python -B -m flight.quarter_export --check "$root/resources/data/exile_wilderness/structure/wayworks"
```

[Normal creation and legacy saves](https://github.com/cybersicilian/exilecraft/issues/3440) and [living world acceptance](https://github.com/cybersicilian/exilecraft/issues/3445) require a guarded client and dedicated server check after an authorized build. Use seed 27 and a second seed. Check dry approaches, structure collisions, cave wetness, capital access, Sealed Gates, dimension travel, generation time and persistence after editing a block and reloading. Offline tests exercise arithmetic and templates only.
