# The globe

A 3D cutaway globe of the layered world (`docs/globe.md`). It shows the overworld sphere (radius 3,189) and the
Undergarden, Nether and Core inside it. It is also the reference implementation for generating the world on the
sphere (§ Generated on the sphere, epic #1612). Every generator here follows the four rules:
1. fields are sampled at the sphere point;
2. distances are great-circle;
3. cells are laid on the ball;
4. amounts count ball area.

The map only draws the result.

Published at https://claude.ai/artifact/BRTMUD33KUadDoFV4zAWBU (private to Ian; republish to the same URL).

## Run it

```sh
tools/globe/preview.sh          # then open http://localhost:8765/preview.html
node tools/globe/stats.mjs 20261201   # generation stats for a seed, no browser
```

`globe.html` has no `<head>`: the artifact host wraps it. `preview.sh` adds the same skeleton. three.js r160 comes
from jsDelivr through the import map. There are no other dependencies.

## What mirrors what in the pack

| Module | Does | Pack counterpart | Port issue |
|---|---|---|---|
| `js/sphere.js` | `toSphere`, `fromSphere`, `areaScale`, `arc`, `stepLen`, the per-cell metric frame | `world/globe/GlobeMap` | #1613 |
| `js/hash.js` | `hash64`/`unit` (bit-identical to RingLayout); 3D value noise stand-ins | `RingLayout.hash`; Tectonic's noise | #1614 |
| `js/rings.js` | ring cells on a 3D jittered lattice, 3D warp | `world/rings/RingLayout`, `mods/exile-wilderness/tools/ring_map.py` | #1615 |
| `js/terrain.js` | continent, height and climate at the sphere point; biome families and anchors | Tectonic router, `RingNiches`, `ClimateMatch` | #1614 |
| `js/world.js` | the sampled grid and its metric frame | `geo/drainage/DrainageGrid` | #1616 |
| `js/drainage.js` | priority flood and catchments weighted by ball area | `geo/drainage/DrainagePlan`, `PriorityFlood` | #1616 |
| `js/geography.js` | regions grown on the ball, rivers, lakes, peaks | `geo/RegionClaims`, `RegionGrowth` | #1617 |
| `js/sites.js` | settlements, roads, landmarks, ziggurats, wayside, all spaced on the ball | `town/RoutePlanner`, `world/landmark/*` | #1617 |
| `js/layers.js` | the lower layers' biomes on their own spheres, and the column readout | Undergarden, Nether and Core sources | #1618 |
| `js/ores.js` | the ore table for a point | `datapacks/exile-ores/.../ore_table.json` | none |
| `js/names.js` | place names from the geography voices and ring weights | `data/exile_wilderness/geography/voices.json`, `overworld.json` | none |
| `js/paint.js`, `js/ink.js` | the map texture: wash, hillshade, water-lines and marks sized on the ball | display only | none |
| `js/scene.js`, `js/furniture.js`, `js/ui.js`, `js/main.js`, `globe.html` | the 3D view, the brass stand, the panels and the page | display only | none |

What is stand-in rather than exact is listed in the page's "What is exact and what is simulated" section. The
terrain stand-in is tuned (`CONTINENTS` in `js/terrain.js`) to the 2026-12-01 export of the real generator
(`pack-run/worldmap/site/worldmap.json`): about 60% of the ball is sea, ring by ring as in the game, and land heights
match its spread. Each seed's sea offset is set from 4,000 even points on the ball. `js/drainage.js` gives each lake
one outlet (`oneOutlet`). The pack's `DrainagePlan` still lacks this (#1625), so there a lake below its brim pours out
as a sheet of parallel streams. The ore
rows are copied from `ore_table.json`, so update `js/ores.js` when `datapacks/tools/gen_ores.py` changes.

## Rules for editing

- Keep every file under 600 lines. `scene.js` is the largest.
- Keep it in the Renaissance style: parchment and lamplight themes, IM Fell English and EB Garamond, rubric, verdigris
  and brass. Draw any mark that should look round on the ball with `ink.js`.
- Prefer compact tables in the panels (the ore table is the model), not cards or charts.
