#!/usr/bin/env python3
"""The diegetic sweep's blocks (#1842): their still models, their moving parts, their items and blockstates.

    python3 tools/textures/works_sweep.py            # write everything
    python3 tools/textures/works_sweep.py --check    # exit 1 if a file is stale

These blocks had hand-written models. Each keeps its boxes and textures as they were (the tables below), split into
what stands still (the block model, baked into the chunk) and named parts that move, each a model of its own at
models/block/works/<block>_<part>.json, drawn and moved by Exile Core's part/client package (`CoreWorks` for Core's
blocks, `ViseRenderer` for the Gunsmith's Vise). The item shows every box at rest.

| Block | Still | Part | What moves it |
|---|---|---|---|
| cauldron | legs and firebox | `pot`: walls and floor | tips over its north foot and rights itself when its rim is taken |
| clay_cauldron | nothing | `pot`: the whole vessel | the same |
| chemists_bench | bench, shelf, the small ware | `retort`: the flask and its neck | hops when a batch starts |
| toilet | the whole toilet | `soil`: the night soil in the bowl | rises with what it holds (its blockstate) |
| storage_jar | the jar | `cap`: the wax cap and its drip | sets over the mouth when it is sealed |
| gunsmith_vise | bed and fixed jaw | `jaw`: the moving jaw and its screw | closes on what is clamped |

The crock (same block entity as the jar) has no part: it takes no seal. The crucible and the clay forming board are
drawn whole by their own renderers (`PotteryRenderers.Crucible` sits it into its fire and shows the melt rising;
`ClayFormingRenderer` draws every voxel and tweens each press and pinch), and the gear rack and the other workshop
tables show what they hold through `Shows`; none of them has a model to make here.
"""
from __future__ import annotations

import argparse
import copy
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from work_surfaces import apply_surface  # noqa: E402
from working_blocks import written  # noqa: E402
from works_kit import Element, box, turn_half  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
TINKERS = ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers"
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}

# Each block's boxes as its hand-written model had them, in order.
BLOCKS: dict[str, dict[str, object]] = {
    "cauldron": {
        "head": {"parent": "minecraft:block/block", "ambientocclusion": False},
        "textures": {"top": "exile_core:block/cauldron_top", "bottom": "exile_core:block/cauldron_bottom", "side": "exile_core:block/cauldron_side", "inner": "exile_core:block/cauldron_inner", "particle": "exile_core:block/cauldron_side"},
        "boxes": [
            {"from": [0, 3, 0], "to": [2, 16, 16], "faces": {"west": {"uv": [0, 0, 16, 13], "texture": "#side", "cullface": "west"}, "east": {"uv": [0, 0, 16, 13], "texture": "#inner"}, "north": {"uv": [14, 0, 16, 13], "texture": "#side"}, "south": {"uv": [0, 0, 2, 13], "texture": "#side"}, "up": {"uv": [0, 0, 2, 16], "texture": "#top"}, "down": {"uv": [0, 0, 2, 16], "texture": "#bottom"}}},
            {"from": [14, 3, 0], "to": [16, 16, 16], "faces": {"east": {"uv": [0, 0, 16, 13], "texture": "#side", "cullface": "east"}, "west": {"uv": [0, 0, 16, 13], "texture": "#inner"}, "north": {"uv": [0, 0, 2, 13], "texture": "#side"}, "south": {"uv": [14, 0, 16, 13], "texture": "#side"}, "up": {"uv": [14, 0, 16, 16], "texture": "#top"}, "down": {"uv": [14, 0, 16, 16], "texture": "#bottom"}}},
            {"from": [2, 3, 0], "to": [14, 16, 2], "faces": {"north": {"uv": [2, 0, 14, 13], "texture": "#side", "cullface": "north"}, "south": {"uv": [2, 0, 14, 13], "texture": "#inner"}, "up": {"uv": [2, 0, 14, 2], "texture": "#top"}, "down": {"uv": [2, 0, 14, 2], "texture": "#bottom"}}},
            {"from": [2, 3, 14], "to": [14, 16, 16], "faces": {"south": {"uv": [2, 0, 14, 13], "texture": "#side", "cullface": "south"}, "north": {"uv": [2, 0, 14, 13], "texture": "#inner"}, "up": {"uv": [2, 14, 14, 16], "texture": "#top"}, "down": {"uv": [2, 14, 14, 16], "texture": "#bottom"}}},
            {"from": [2, 3, 2], "to": [14, 4, 14], "faces": {"up": {"uv": [2, 2, 14, 14], "texture": "#bottom"}, "down": {"uv": [2, 2, 14, 14], "texture": "#bottom"}}},
            {"from": [0, 0, 0], "to": [2, 3, 2], "faces": {"north": {"uv": [0, 13, 2, 16], "texture": "#side"}, "south": {"uv": [0, 13, 2, 16], "texture": "#side"}, "west": {"uv": [0, 13, 2, 16], "texture": "#side"}, "east": {"uv": [0, 13, 2, 16], "texture": "#side"}, "down": {"uv": [0, 0, 2, 2], "texture": "#bottom"}}},
            {"from": [14, 0, 0], "to": [16, 3, 2], "faces": {"north": {"uv": [0, 13, 2, 16], "texture": "#side"}, "south": {"uv": [0, 13, 2, 16], "texture": "#side"}, "west": {"uv": [0, 13, 2, 16], "texture": "#side"}, "east": {"uv": [0, 13, 2, 16], "texture": "#side"}, "down": {"uv": [0, 0, 2, 2], "texture": "#bottom"}}},
            {"from": [0, 0, 14], "to": [2, 3, 16], "faces": {"north": {"uv": [0, 13, 2, 16], "texture": "#side"}, "south": {"uv": [0, 13, 2, 16], "texture": "#side"}, "west": {"uv": [0, 13, 2, 16], "texture": "#side"}, "east": {"uv": [0, 13, 2, 16], "texture": "#side"}, "down": {"uv": [0, 0, 2, 2], "texture": "#bottom"}}},
            {"from": [14, 0, 14], "to": [16, 3, 16], "faces": {"north": {"uv": [0, 13, 2, 16], "texture": "#side"}, "south": {"uv": [0, 13, 2, 16], "texture": "#side"}, "west": {"uv": [0, 13, 2, 16], "texture": "#side"}, "east": {"uv": [0, 13, 2, 16], "texture": "#side"}, "down": {"uv": [0, 0, 2, 2], "texture": "#bottom"}}},
            {"from": [2, 0, 2], "to": [14, 3, 14], "faces": {"north": {"uv": [0, 13, 12, 16], "texture": "#inner"}, "south": {"uv": [0, 13, 12, 16], "texture": "#inner"}, "west": {"uv": [0, 13, 12, 16], "texture": "#inner"}, "east": {"uv": [0, 13, 12, 16], "texture": "#inner"}, "down": {"uv": [2, 2, 14, 14], "texture": "#bottom"}}, "shade": False},
        ],
    },
    "clay_cauldron": {
        "head": {"parent": "minecraft:block/block", "ambientocclusion": False},
        "textures": {"particle": "exile_core:block/clay_cauldron_side", "side": "exile_core:block/clay_cauldron_side", "rim": "exile_core:block/clay_cauldron_rim", "inner": "exile_core:block/clay_cauldron_inner", "bottom": "exile_core:block/clay_cauldron_bottom"},
        "boxes": [
            {"from": [4, 0, 4], "to": [12, 1, 12], "faces": {"north": {"uv": [4, 15, 12, 16], "texture": "#side"}, "south": {"uv": [4, 15, 12, 16], "texture": "#side"}, "west": {"uv": [4, 15, 12, 16], "texture": "#side"}, "east": {"uv": [4, 15, 12, 16], "texture": "#side"}, "down": {"uv": [4, 4, 12, 12], "texture": "#bottom"}}},
            {"from": [3, 1, 3], "to": [13, 2.5, 13], "faces": {"north": {"uv": [3, 13.5, 13, 15], "texture": "#side"}, "south": {"uv": [3, 13.5, 13, 15], "texture": "#side"}, "west": {"uv": [3, 13.5, 13, 15], "texture": "#side"}, "east": {"uv": [3, 13.5, 13, 15], "texture": "#side"}, "down": {"uv": [3, 3, 13, 13], "texture": "#bottom"}}},
            {"from": [2, 2.5, 2], "to": [14, 10, 14], "faces": {"north": {"uv": [2, 6, 14, 13.5], "texture": "#side"}, "south": {"uv": [2, 6, 14, 13.5], "texture": "#side"}, "west": {"uv": [2, 6, 14, 13.5], "texture": "#side"}, "east": {"uv": [2, 6, 14, 13.5], "texture": "#side"}, "down": {"uv": [2, 2, 14, 14], "texture": "#bottom"}, "up": {"uv": [2, 2, 14, 14], "texture": "#inner"}}},
            {"from": [3, 10, 3], "to": [13, 12, 4], "faces": {"north": {"uv": [3, 4, 13, 6], "texture": "#side"}, "south": {"uv": [3, 4, 13, 6], "texture": "#inner"}, "west": {"uv": [3, 4, 4, 6], "texture": "#side"}, "east": {"uv": [12, 4, 13, 6], "texture": "#side"}}},
            {"from": [3, 10, 12], "to": [13, 12, 13], "faces": {"north": {"uv": [3, 4, 13, 6], "texture": "#inner"}, "south": {"uv": [3, 4, 13, 6], "texture": "#side"}, "west": {"uv": [12, 4, 13, 6], "texture": "#side"}, "east": {"uv": [3, 4, 4, 6], "texture": "#side"}}},
            {"from": [3, 10, 4], "to": [4, 12, 12], "faces": {"north": {"uv": [12, 4, 13, 6], "texture": "#side"}, "south": {"uv": [3, 4, 4, 6], "texture": "#side"}, "west": {"uv": [4, 4, 12, 6], "texture": "#side"}, "east": {"uv": [4, 4, 12, 6], "texture": "#inner"}}},
            {"from": [12, 10, 4], "to": [13, 12, 12], "faces": {"north": {"uv": [3, 4, 4, 6], "texture": "#side"}, "south": {"uv": [12, 4, 13, 6], "texture": "#side"}, "west": {"uv": [4, 4, 12, 6], "texture": "#inner"}, "east": {"uv": [4, 4, 12, 6], "texture": "#side"}}},
            {"from": [2, 12, 2], "to": [14, 13.5, 4], "faces": {"north": {"uv": [2, 2.5, 14, 4], "texture": "#side"}, "south": {"uv": [2, 2.5, 14, 4], "texture": "#inner"}, "west": {"uv": [2, 2.5, 4, 4], "texture": "#side"}, "east": {"uv": [12, 2.5, 14, 4], "texture": "#side"}, "up": {"uv": [2, 2, 14, 4], "texture": "#rim"}}},
            {"from": [2, 12, 12], "to": [14, 13.5, 14], "faces": {"north": {"uv": [2, 2.5, 14, 4], "texture": "#inner"}, "south": {"uv": [2, 2.5, 14, 4], "texture": "#side"}, "west": {"uv": [12, 2.5, 14, 4], "texture": "#side"}, "east": {"uv": [2, 2.5, 4, 4], "texture": "#side"}, "up": {"uv": [2, 12, 14, 14], "texture": "#rim"}}},
            {"from": [2, 12, 4], "to": [4, 13.5, 12], "faces": {"north": {"uv": [12, 2.5, 14, 4], "texture": "#side"}, "south": {"uv": [2, 2.5, 4, 4], "texture": "#side"}, "west": {"uv": [4, 2.5, 12, 4], "texture": "#side"}, "east": {"uv": [4, 2.5, 12, 4], "texture": "#inner"}, "up": {"uv": [2, 4, 4, 12], "texture": "#rim"}}},
            {"from": [12, 12, 4], "to": [14, 13.5, 12], "faces": {"north": {"uv": [2, 2.5, 4, 4], "texture": "#side"}, "south": {"uv": [12, 2.5, 14, 4], "texture": "#side"}, "west": {"uv": [4, 2.5, 12, 4], "texture": "#inner"}, "east": {"uv": [4, 2.5, 12, 4], "texture": "#side"}, "up": {"uv": [12, 4, 14, 12], "texture": "#rim"}}},
        ],
    },
    "chemists_bench": {
        "head": {"parent": "minecraft:block/block"},
        "textures": {"top": "exile_core:block/chemists_bench_top", "wood": "exile_core:block/chemists_bench_wood", "boards": "exile_core:block/chemists_bench_boards", "ware": "exile_core:block/chemists_bench_ware", "shelf": "exile_core:block/works/shelf", "particle": "exile_core:block/chemists_bench_wood"},
        "boxes": [
            {"from": [0, 11, 0], "to": [16, 14, 16], "faces": {"north": {"uv": [0, 0, 16, 3], "texture": "#wood"}, "south": {"uv": [0, 0, 16, 3], "texture": "#wood"}, "west": {"uv": [0, 0, 16, 3], "texture": "#wood"}, "east": {"uv": [0, 0, 16, 3], "texture": "#wood"}, "up": {"uv": [0, 0, 16, 16], "texture": "#top"}, "down": {"uv": [0, 0, 16, 16], "texture": "#boards"}}},
            {"from": [1, 0, 1], "to": [3, 11, 3], "faces": {"north": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "south": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "west": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "east": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "down": {"uv": [0, 0, 2, 2], "texture": "#boards", "cullface": "down"}}},
            {"from": [1, 0, 13], "to": [3, 11, 15], "faces": {"north": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "south": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "west": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "east": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "down": {"uv": [0, 0, 2, 2], "texture": "#boards", "cullface": "down"}}},
            {"from": [13, 0, 1], "to": [15, 11, 3], "faces": {"north": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "south": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "west": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "east": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "down": {"uv": [0, 0, 2, 2], "texture": "#boards", "cullface": "down"}}},
            {"from": [13, 0, 13], "to": [15, 11, 15], "faces": {"north": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "south": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "west": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "east": {"uv": [0, 3, 2, 14], "texture": "#wood"}, "down": {"uv": [0, 0, 2, 2], "texture": "#boards", "cullface": "down"}}},
            {"from": [2, 3, 2], "to": [14, 4, 14], "faces": {"north": {"uv": [2, 1, 14, 2], "texture": "#wood"}, "south": {"uv": [2, 1, 14, 2], "texture": "#wood"}, "west": {"uv": [2, 1, 14, 2], "texture": "#wood"}, "east": {"uv": [2, 1, 14, 2], "texture": "#wood"}, "up": {"uv": [2, 2, 14, 14], "texture": "#boards"}, "down": {"uv": [2, 2, 14, 14], "texture": "#boards"}}},
            {"from": [2, 14, 2], "to": [6, 16, 6], "faces": {"north": {"uv": [0, 0, 4, 2], "texture": "#ware"}, "south": {"uv": [0, 0, 4, 2], "texture": "#ware"}, "west": {"uv": [0, 0, 4, 2], "texture": "#ware"}, "east": {"uv": [0, 0, 4, 2], "texture": "#ware"}, "up": {"uv": [0, 2, 4, 6], "texture": "#ware"}}},
            {"from": [4, 15, 3], "to": [5, 18, 4], "rotation": {"angle": 22.5, "axis": "z", "origin": [4.5, 15, 3.5]}, "faces": {"north": {"uv": [4, 0, 5, 3], "texture": "#ware"}, "south": {"uv": [4, 0, 5, 3], "texture": "#ware"}, "west": {"uv": [4, 0, 5, 3], "texture": "#ware"}, "east": {"uv": [4, 0, 5, 3], "texture": "#ware"}, "up": {"uv": [4, 3, 5, 4], "texture": "#ware"}}},
            {"from": [10, 14, 10], "to": [14, 17, 14], "faces": {"north": {"uv": [6, 0, 10, 3], "texture": "#ware"}, "south": {"uv": [6, 0, 10, 3], "texture": "#ware"}, "west": {"uv": [6, 0, 10, 3], "texture": "#ware"}, "east": {"uv": [6, 0, 10, 3], "texture": "#ware"}, "up": {"uv": [6, 3, 10, 7], "texture": "#ware"}}},
            {"from": [11, 17, 11], "to": [13, 19, 13], "faces": {"north": {"uv": [10, 0, 12, 2], "texture": "#ware"}, "south": {"uv": [10, 0, 12, 2], "texture": "#ware"}, "west": {"uv": [10, 0, 12, 2], "texture": "#ware"}, "east": {"uv": [10, 0, 12, 2], "texture": "#ware"}, "up": {"uv": [10, 2, 12, 4], "texture": "#ware"}}},
            {"from": [2, 4, 8], "to": [14, 6, 14], "faces": {"north": {"uv": [2, 1, 14, 3], "texture": "#wood"}, "south": {"uv": [2, 1, 14, 3], "texture": "#wood"}, "west": {"uv": [2, 1, 14, 3], "texture": "#wood"}, "east": {"uv": [2, 1, 14, 3], "texture": "#wood"}, "up": {"uv": [2, 8, 14, 14], "texture": "#shelf"}}},
        ],
    },
    "toilet": {
        "head": {"parent": "minecraft:block/block"},
        "textures": {"clay": "exile_core:block/fired_clay", "inner": "exile_core:block/clay_cauldron_inner", "particle": "exile_core:block/fired_clay"},
        "boxes": [
            {"from": [5, 0, 6], "to": [11, 4, 12], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [3, 4, 4], "to": [13, 9, 14], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#inner"}, "down": {"texture": "#clay"}}},
            {"from": [3, 9, 12], "to": [13, 10, 14], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [3, 9, 5], "to": [5, 10, 12], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [11, 9, 5], "to": [13, 10, 12], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [2, 4, 1], "to": [14, 14, 5], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [1, 14, 0], "to": [15, 15, 6], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
        ],
    },
    "storage_jar": {
        "head": {},
        "textures": {"clay": "exile_core:block/fired_clay", "particle": "exile_core:block/fired_clay", "wax": "exile_core:block/jar_wax"},
        "boxes": [
            {"from": [3, 0, 3], "to": [13, 11, 13], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [5, 11, 5], "to": [11, 13, 11], "faces": {"north": {"texture": "#clay"}, "south": {"texture": "#clay"}, "east": {"texture": "#clay"}, "west": {"texture": "#clay"}, "up": {"texture": "#clay"}, "down": {"texture": "#clay"}}},
            {"from": [4.5, 12.5, 4.5], "to": [11.5, 14, 11.5], "faces": {"north": {"texture": "#wax", "uv": [4.5, 2, 11.5, 3.5]}, "south": {"texture": "#wax", "uv": [4.5, 2, 11.5, 3.5]}, "east": {"texture": "#wax", "uv": [4.5, 2, 11.5, 3.5]}, "west": {"texture": "#wax", "uv": [4.5, 2, 11.5, 3.5]}, "up": {"texture": "#wax", "uv": [4.5, 4.5, 11.5, 11.5]}, "down": {"texture": "#wax", "uv": [4.5, 4.5, 11.5, 11.5]}}},
            {"from": [6, 10.5, 4], "to": [7.5, 12.5, 4.5], "faces": {"north": {"texture": "#wax", "uv": [6, 4, 7.5, 6]}, "south": {"texture": "#wax", "uv": [6, 4, 7.5, 6]}, "east": {"texture": "#wax", "uv": [6, 4, 7.5, 6]}, "west": {"texture": "#wax", "uv": [6, 4, 7.5, 6]}, "down": {"texture": "#wax", "uv": [6, 4, 7.5, 6]}}},
        ],
    },
    "gunsmith_vise": {
        "head": {"parent": "block/block"},
        "textures": {"particle": "exile_tinkers:block/vise_base", "base": "exile_tinkers:block/vise_base", "jaw": "exile_tinkers:block/vise_jaw", "screw": "exile_tinkers:block/vise_screw"},
        "boxes": [
            {"from": [2, 0, 2], "to": [14, 4, 14], "faces": {"north": {"texture": "#base"}, "south": {"texture": "#base"}, "east": {"texture": "#base"}, "west": {"texture": "#base"}, "up": {"texture": "#base"}, "down": {"texture": "#base"}}},
            {"from": [4, 4, 3], "to": [12, 10, 6], "faces": {"north": {"texture": "#jaw"}, "south": {"texture": "#jaw"}, "east": {"texture": "#jaw"}, "west": {"texture": "#jaw"}, "up": {"texture": "#jaw"}, "down": {"texture": "#jaw"}}},
            {"from": [4, 4, 10], "to": [12, 10, 13], "faces": {"north": {"texture": "#jaw"}, "south": {"texture": "#jaw"}, "east": {"texture": "#jaw"}, "west": {"texture": "#jaw"}, "up": {"texture": "#jaw"}, "down": {"texture": "#jaw"}}},
            {"from": [7, 6, 13], "to": [9, 8, 16], "faces": {"north": {"texture": "#screw"}, "south": {"texture": "#screw"}, "east": {"texture": "#screw"}, "west": {"texture": "#screw"}, "up": {"texture": "#screw"}, "down": {"texture": "#screw"}}},
        ],
    },
}

# Which boxes (by their place in the table) make each moving part; the rest stand still.
PARTS: dict[str, dict[str, list[int]]] = {
    "cauldron": {"pot": [0, 1, 2, 3, 4]},
    "clay_cauldron": {"pot": list(range(11))},
    "chemists_bench": {"retort": [8, 9]},
    "toilet": {},
    "storage_jar": {"cap": [2, 3]},
    "gunsmith_vise": {"jaw": [2, 3]},
}
# Blocks whose item is the block's own model: it needs every box, so it is written here once a part leaves the model.
ITEMS = ("cauldron", "clay_cauldron", "chemists_bench", "gunsmith_vise")
# The toilet's bowl opens at y = 9 between the seat's rails (x 5..11, z 5..12), a texel under the seat's top.
SOIL = (5, 9, 5, 11, 9.9, 12)


def assets(block: str) -> Path:
    return TINKERS if block == "gunsmith_vise" else CORE


def namespace(block: str) -> str:
    return "exile_tinkers" if block == "gunsmith_vise" else "exile_core"


def boxes(block: str) -> list[Element]:
    return copy.deepcopy(BLOCKS[block]["boxes"])


def moving(block: str) -> dict[str, list[Element]]:
    """Each part's boxes. A part is not culled by its neighbours: it leaves its place."""
    all_boxes = boxes(block)
    out = {name: [all_boxes[i] for i in which] for name, which in PARTS[block].items()}
    for part in out.values():
        for el in part:
            for face in el["faces"].values():
                face.pop("cullface", None)
    if block == "toilet":
        # The toilet's model faces south and the part kit draws parts as the block faces north: turned half round.
        out["soil"] = [turn_half(box(*SOIL, "soil", omit="down"))]
    return out


def still(block: str) -> list[Element]:
    gone = {i for which in PARTS[block].values() for i in which}
    return [el for i, el in enumerate(boxes(block)) if i not in gone]


def textures(block: str, elements: list[Element]) -> dict[str, str]:
    """The block's textures a model's faces use, and its particle."""
    known = dict(BLOCKS[block]["textures"])
    if block == "toilet":
        known["soil"] = "exile_core:block/works/loam"
    used = {f["texture"][1:] for el in elements for f in el["faces"].values()}
    missing = used - set(known)
    if missing:
        raise ValueError(f"{block}: no texture for {sorted(missing)}")
    return {"particle": known["particle"], **{k: known[k] for k in sorted(used)}}


def model(block: str, elements: list[Element]) -> dict[str, object]:
    """A model of some of the block's boxes, under the same parent and settings as the block's own."""
    return {**BLOCKS[block]["head"], "textures": textures(block, elements), "elements": elements}


def states() -> dict[str, dict[str, object]]:
    """Only the jar's changes: sealed or not it is the same jar, and its cap is a part."""
    jar = {"model": "exile_core:block/storage_jar"}
    return {"storage_jar": {"variants": {"sealed=false": jar, "sealed=true": jar}}}


def files() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    for block in BLOCKS:
        base = assets(block)
        out[base / f"models/block/{block}.json"] = written(apply_surface(block, model(block, still(block)))).encode()
        for part, elements in moving(block).items():
            out[base / f"models/block/works/{block}_{part}.json"] = written(model(block, elements)).encode()
        if block in ITEMS:
            out[base / f"models/item/{block}.json"] = written(apply_surface(block, model(block, boxes(block)))).encode()
    for name, data in states().items():
        out[CORE / f"blockstates/{name}.json"] = written(data).encode()
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if a file differs from what would be written")
    args = ap.parse_args()
    made = files()
    stale = [p for p, data in made.items() if not p.exists() or p.read_bytes() != data]
    gone = CORE / "models/block/storage_jar_sealed.json"   # the cap is a part now
    if gone.exists():
        if args.check:
            stale.append(gone)
        else:
            gone.unlink()
    if not args.check:
        for p in stale:
            if p == gone:
                continue
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(made[p])
    print(f"{len(made)} files, {len(stale)} {'stale' if args.check else 'written'}")
    for p in stale if args.check else []:
        print("stale:", p.relative_to(ROOT))
    return 1 if args.check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
