# Wayworks in Exilecraft

The new normal preset selects `exile_wilderness:wayworks_living`. This is a source change. The earlier test installation used `exile_wilderness:wayworks`. Both IDs remain registered. Only the new ID enables the extra layers. Flat, amplified, large biome and single biome presets keep their definitions. Existing saves retain the generator they serialized.

## What to look for

- Outside the Foundry reserve, Flight's ridges and arches rise over Exilecraft's continents. Karst adds connected passages to the final density. The pack still chooses aquifers, ores, surface blocks, biome rings and the Welkin uplift. Uplift from Wayworks fades near sea level, the outer shore and high peaks. The first 512 blocks retain the original terrain offset. Karst cuts begin beyond 704.
- The existing drainage plan supplies streams, pools, falls and dams. Its final pass surveys both banks of a straight channel for an unobstructed sheltered crossing contained in one chunk. The Flight cover fields select plants along actual banks and gentle slopes. Local precipitation, temperature, ground and survival rules still apply.
- Try `/locate structure exile_wilderness:wayworks_market`. A new market contains four connected 32-block parcels with streets and furnished buildings. The thirteen compiled plans use the Act 0 palette with no inventory rewards. They depend on the pack's Chipped, Handcrafted, Lili's Pottery and Exile Core blocks. The regional building tradition also supplies nearby bridge profiles. Markets are physical structures. They do not register new Town Ledgers or spawn an extra population.
- The inhabited capitals keep their own residents, floor plans, shop roles, room furnishings, stairs and loot. Ordinary gables, tower roofs, merlons and avenue courses pick up the local or occupational tradition. Existing town upgrades and road builders keep their authority.
- In the Nether the model opens lower vaults above Y 24 outside radius 128. In the End it adds shelves beyond radius 1,088. Native dimensions, spawn rules, structures, high Nether passages and the central arena remain in the pack's pipeline. The Flight launcher and its Creative mode are separate.

## Structure generation in terrace worlds

Wayworks takes over the filtered structure sets for each dimension when the Overworld uses terraces.
The registered structure IDs, biome checks, exclusions and vetoes still apply. Keep the sets enabled.
Turning a set's frequency down to zero suppresses its Wayworks starts too.

| Layout | What Wayworks does | Dependencies |
| --- | --- | --- |
| Direct | Places one weighted terminal template | Template pool, assets and processors |
| Connected | Resolves anchors, attachments, terrain projections, junctions and interior space | Pools, elements, processors and assets |
| Registered | Selects starts and passes the chosen entry to its builder | Provider code for geometry, special checks, bosses and progression |

Large plans index fixed pool pieces per chunk. Moving pieces still receive a live bounds check.
All routes preserve the original piece format, placement callbacks and the pack's finds conversion.
Do not uninstall providers based on these counts. Decorations emitted as features can bypass structure sets.

Use Java 21. Set `mods` to the test instance's mods directory and `world` to a saved world.
The first three commands work with Minecraft stopped. The last requires a registry captured in a fresh
world with `-Dexile.wayworks.audit=true`. The registry describes eligibility. Inspect actual starts separately.

```sh
python3 -B tools/worldgen/structure_model.py "$mods" --list > /tmp/wayworks-model.jsonl
python3 -B tools/worldgen/wayworks_audit.py /tmp/wayworks-model.jsonl "$mods" --world "$world"
python3 -B tools/worldgen/tests/replay_wayworks.py /tmp/wayworks-model.jsonl "$world"
python3 -B tools/worldgen/wayworks_audit.py /tmp/wayworks-model.jsonl "$mods" --registry "$world/wayworks-registry.jsonl"
```

For a same-seed control in another fresh world use `-Dexile.wayworks.nativeStarts=true` to bypass the
scheduler, layouts and piece index. `-Dexile.wayworks.nativePools=true` isolates pool expansion.
Compare piece order, finds, quests, terrain seams and distant views before disabling other generation.

### Custom layouts for offline qualification (#3493)

The installed candidate keeps the registered layout path by default. Set
`-Dexile.wayworks.customLayouts=true` **only in a fresh test world** to substitute the reviewed
ID and type pairs in `mods/exile-wilderness/src/main/resources/wayworks/custom_layouts.json`.
Leave provider jars, their assets and the structure sets enabled. This replaces the start
layout call while preserving registry IDs, biome checks, piece codecs, loot conversion and
post-placement callbacks. A rejected layout consumes that attempt. The same entry cannot
retry with its original generator. Use the same seed without this flag for the control.

| Candidate | IDs | Required checks before using it in an existing world |
| --- | ---: | --- |
| Pool | 133 | Check root rotation and heights, burial, buried entrances, processor behavior, required rooms and mob triggers. Include the monastery and the Sift. |
| Attached wing | 16 | Follow each Goety door, stairs and vertical connection. Confirm access to the boss and vault. |
| Terrain | 39 | Check cave volumes and ore, meteorites and presses, island biomes and dragon spawns. |
| Forest | 20 | Check room connectivity, conquest flags, structure protection and advancement gates in Twilight Forest. |
| Site | 24 | Check the mansion, bridge banks, settlements, statue access, fortress connectivity, spawners and finds. |

The terrain and site layouts include new designs. They can differ from the original geometry.
The candidate still calls mod-specific piece factories, child expansion, terrain predicates and
door metadata. Twilight uses the mod's first-piece factory. Keep those APIs available. Mod
injections into a provider's old generator may be bypassed. Recheck mod updates and data overrides
against the manifest. No provider can be retired based on the inventory count.

```sh
python3 -B tools/worldgen/custom_layouts.py /tmp/wayworks-model.jsonl --check
python3 -B tools/worldgen/tests/check_wayworks_bindings.py "$mods"
python3 -B tools/worldgen/wayworks_audit.py /tmp/wayworks-model.jsonl "$mods" --custom --list
```

After a permitted test with both custom layouts and `-Dexile.wayworks.audit=true`, collect
the registry and the matching server log. The trace marks **attempts**, including prediction.
It cannot prove successful placement. Combine `--custom --trace LOG --world SAVE --registry REGISTRY`
on the same fresh run. The audit checks saved starts in the Overworld, Nether, End and modded
dimensions. It flags absent IDs, malformed pool layouts and missing boss or vault chambers.
The combined check fails on missing saves even if prediction attempted every layout.
Inspect the actual rooms, connections and new terrain beside the control.

```sh
python3 -B tools/worldgen/wayworks_audit.py /tmp/wayworks-model.jsonl "$mods" --custom \
  --registry "$world/wayworks-registry.jsonl" --world "$world" --trace "$log"
```

## Far terrain for Distant Horizons (#3451)

`config/exile_wilderness-far-terrain.toml` picks where Distant Horizons gets far terrain when a world loads. `source = "CHUNKS"` (default) leaves DH generating real chunks under `DistantHorizons.toml`. `source = "WAYWORKS"` registers `world/wayworks/far/DhFarTerrain` as DH's generator (`API_DATA_SOURCES`) for the overworld: each LOD section is read from the seed by `FarTerrain.section`, with no chunk generated. Ground height comes from the final density (exile_core `BaseHeights`). The top block comes from the biome's kind of ground, and woods get a leaf canopy. `FarWater` applies the drainage plan with the carve's own rules: stream tops and beds, lakes, underground runs left alone, and valley sides cut to their banks. Sections with columns 4 blocks or narrower paint streams and banks. Coarser ones draw lakes only. Structures are not drawn yet ([#3535](https://github.com/cybersicilian/exilecraft/issues/3535)), so the default stays `CHUNKS` until the seed-27 check below passes. `-Dexile.farTerrain.approximate=true` forces `WAYWORKS` for one run.

To measure the fit, stand anywhere with chunks loaded and run `/exile_wilderness far check [radius]` (radius in chunks, default 4). It compares 16 columns per loaded chunk with the real ground or water top and reports the mean and median miss, the share within 2 blocks and the worst column. The command works with either source. Trees and buildings count as misses, so judge by the median. Acceptance (#3451): on a fresh seed-27 world with `WAYWORKS`, far terrain fills out to 256 chunks with no `DH-World Gen` chunk generation in the server profile. The median miss must be 2 blocks or less at 5 places. Server tick time while flying must stay under 50 ms.

## Implementation and replay

The saved Overworld generator selects a terrain version. `WayworksTerrain` adjusts the land before Welkin uplift. `SpanDensity` wraps the seeded router after sphere wiring so base columns and generated blocks use the same spans. `Waterside` runs at world generation, after drainage. `MarketQuarter` hands off to the native template piece after surveying the site. Landforms, which come after the structures, skip a spot where any structure's piece stands within 8 blocks under or 32 over their ground (`StructureCover`), so no loess pillar stands in a square ([#3446](https://github.com/cybersicilian/exilecraft/issues/3446)). `CityRoofs` draws inside the capital's normal chunk clip. Freeze inputs for published generator versions to avoid seams across chunk boundaries.

From Exilecraft run `python3 tools/worldgen/tests/test_wayworks.py` using Java 21. From the Wayworks repository compare the pinned Java kernels and the uncompressed market data with the following commands. Omit the check flag only when deliberately regenerating a new version.

```sh
root=../exilecraft/mods/exile-wilderness/src/main
.venv/bin/python -B -m flight.living_export --check "$root/java/com/cybersicilian/exile_wilderness/world/wayworks"
.venv/bin/python -B -m flight.quarter_export --check "$root/resources/data/exile_wilderness/structure/wayworks"
```

[Normal creation and legacy saves](https://github.com/cybersicilian/exilecraft/issues/3440) and [living world acceptance](https://github.com/cybersicilian/exilecraft/issues/3445) require a guarded client and dedicated server check after an authorized build. Use seed 27 and a second seed. Check dry approaches, structure collisions, cave wetness, capital access, Sealed Gates, dimension travel, generation time and persistence after editing a block and reloading. Offline tests exercise arithmetic and templates only.
