# The globe

A 3D cutaway globe of the layered world (`docs/globe.md`). It shows the overworld sphere (radius 3,189) and the
Undergarden, Nether and Core inside it, drawn from one **world-map export**: the JSON that the pack's
`/exile_wilderness worldmap` command writes from the real generator (`docs/worldmap.md`). The page draws only what
the export holds (Ian, 2026-12-01: "Real export only"), and it opens with a reveal of the world forming from noise,
coarse to fine, in the order the generator works ("show the world generation as the world generates, a la diffusion
model").

The folder also keeps the **reference implementation** of generating on the sphere (§ Generated on the sphere, epic
#1612). It is a simulation that the Java ports mirror and `stats.mjs` runs; the page doesn't use it.

Published at https://claude.ai/artifact/BRTMUD33KUadDoFV4zAWBU (private to Ian). The export goes up beside the page
as `worldmap.json`. Republish to the same URL.

## Run it

```sh
cp <world>/exile_worldmap/overworld.json tools/globe/worldmap.json   # any export, version 1 or 2 (gitignored)
tools/globe/preview.sh                                               # then open http://localhost:8765/preview.html (PORT=8774 for another)
node tools/globe/stats.mjs 20261201                                  # the reference simulation's stats, no browser
```

`globe.html` has no `<head>`, because the artifact host wraps it; `preview.sh` adds the same skeleton. The page
fetches `worldmap.json` beside it, and "Open export…" loads any other export. `preview.html?live` watches
`worldmap.json` and takes each new one in place, so a world sharpens as coarse passes (`worldmap quick 128`, then
finer) and the full export are copied in. three.js r160 comes from jsDelivr
through the import map; there are no other dependencies.

## The page

| Module | Does |
|---|---|
| `js/export.js` | loads an export and decodes its grids (gzip + base64, little-endian) |
| `js/real.js` | reads the export onto the globe's 1,024² grid over the map out to the pole (nearest sample), its numbers measured on the ball, the column readout's sample, places and lower-layer maps |
| `js/realpaint.js` | the map texture: each biome's wash from its grass, foliage and water (as the world-map viewer reads them), hillshade, the inked coast and water-lines, borders, places sized on the ball |
| `js/reveal.js` | the generation reveal: a pyramid of each stage's picture denoised from fixed noise, coarse to fine; the noise router's heights, then the biome source, rivers (the drainage plan's streams and lakes, from the sea inland), regions and places |
| `js/layers.js` | the shells and cross-section bands, and the lower layers painted from the export's maps (version 2); a layer it didn't map stays hatched |
| `js/ores.js` | the ore table for a point (`datapacks/exile-ores/.../ore_table.json`; biome filters matched on ids, approximately) |
| `js/panel.js`, `js/app.js`, `js/scene.js`, `js/furniture.js`, `js/ink.js`, `globe.html` | the panel, the wiring, the 3D view, the brass stand, sphere-true marks, the page |

An export made since 2026-12-09 carries the drainage plan's water (`grids.water` and `drainage`, #1627): the page
draws the pack's streams and lakes, and the reveal runs them in from the sea along the plan's parent links. An older
export has only the sea and the River biome, and the page draws those. A version 1 export has no places, named geography or lower-layer maps, and the panel says so.

## The reference implementation (what mirrors what in the pack)

| Module | Does | Pack counterpart | Port issue |
|---|---|---|---|
| `js/sphere.js` | `toSphere`, `fromSphere`, `areaScale`, `arc`, `stepLen`, the per-cell metric frame | `world/globe/GlobeMap` (landed) | #1613 |
| `js/hash.js` | `hash64`/`unit` (bit-identical to RingLayout); 3D value noise stand-ins | `RingLayout.hash`; Tectonic's noise | #1614 |
| `js/rings.js` | ring cells on a 3D jittered lattice, 3D warp | `world/rings/RingLayout`, `mods/exile-wilderness/tools/ring_map.py` | #1615 |
| `js/terrain.js` | continent, height and climate at the sphere point; biome families and anchors | Tectonic router, `RingNiches`, `ClimateMatch` | #1614 |
| `js/world.js` | the sampled grid and its metric frame | `geo/drainage/DrainageGrid` | #1616 |
| `js/drainage.js` | priority flood, one outlet per lake (`oneOutlet`), catchments weighted by ball area | `geo/drainage/DrainagePlan`, `PriorityFlood`, `LakeOutlets` | #1616 |
| `js/geography.js` | regions grown on the ball, rivers, lakes, peaks | `geo/RegionClaims`, `RegionGrowth` | #1617 |
| `js/sites.js` | settlements, roads, landmarks, ziggurats, wayside, all spaced on the ball | `town/RoutePlanner`, `world/landmark/*` | #1617 |
| `js/names.js` | place names from the pack's own files, read in Node: the voices' forms, the ring weights, the cultures' `land` and `place` words | `geography/voices.json`, `world/places/PeopleWords`, `geo/NameBook` | none |
| `js/naming.js` | the name engine: list, syllabic, Markov, derived and mix generators, spelling rules (the same odds, not the same draws) | `libs/exile-rules` `names`, `geo/Voice` | none |

The terrain stand-in is tuned (`CONTINENTS` and `HOME` in `js/terrain.js`) to what the pack asks of the real generator
(`boundary_sea` in `rings/overworld.json`): 35% of the ball is sea on every seed, with land round the Foundry. Its land
heights match the spread of the 2026-12-01 export.

## Rules for editing

- Keep every file under 600 lines. `scene.js` is the largest.
- The page shows only what an export holds. Anything it can't show yet is a gap in the exporter: file an issue, don't simulate it.
- Keep it in the Renaissance style: parchment and lamplight themes, IM Fell English and EB Garamond, rubric, verdigris
  and brass. Draw any mark that should look round on the ball with `ink.js`.
- Prefer compact tables in the panels (the ore table is the model), not cards or charts.
