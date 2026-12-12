#!/usr/bin/env python3
"""Generate Exile Core vehicle work head assets, loot tables, and recipes (#3071, #381 route B).

    python3 tools/progression/generators/vehicles/gen_work_heads.py          # write files
    python3 tools/progression/generators/vehicles/gen_work_heads.py --check  # fail if any output differs
"""
from __future__ import annotations

import json
import pathlib
import sys

REPO = pathlib.Path(__file__).resolve().parents[4]
RES = REPO / "mods" / "exile-core" / "src" / "main" / "resources"

HEADS = {
    "loader_bucket": {
        "front": "minecraft:block/hopper_top",
        "side": "minecraft:block/blast_furnace_side",
        "top": "minecraft:block/anvil",
        "recipe": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["P P", "PSP", "IBI"],
            "key": {
                "P": {"tag": "c:plates/steel"},
                "S": {"tag": "c:ingots/steel"},
                "I": {"tag": "c:plates/brass"},
                "B": {"item": "minecraft:piston"},
            },
            "result": {"id": "exile_core:loader_bucket", "count": 1},
        },
    },
    "excavator_bucket": {
        "front": "minecraft:block/anvil_top",
        "side": "minecraft:block/blast_furnace_side",
        "top": "minecraft:block/cauldron_top",
        "recipe": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["S S", "PBP", "PPP"],
            "key": {
                "S": {"tag": "c:ingots/steel"},
                "P": {"tag": "c:plates/steel"},
                "B": {"item": "minecraft:piston"},
            },
            "result": {"id": "exile_core:excavator_bucket", "count": 1},
        },
    },
    "dump_bed": {
        "front": "minecraft:block/iron_block",
        "side": "minecraft:block/blast_furnace_side",
        "top": "minecraft:block/hopper_inside",
        "recipe": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["P P", "PCP", "IBI"],
            "key": {
                "P": {"tag": "c:plates/steel"},
                "C": {"tag": "c:chests/wooden"},
                "I": {"tag": "c:plates/iron"},
                "B": {"item": "minecraft:piston"},
            },
            "result": {"id": "exile_core:dump_bed", "count": 1},
        },
    },
}


def outputs() -> dict[pathlib.Path, dict]:
    out: dict[pathlib.Path, dict] = {}
    for name, cfg in HEADS.items():
        # HorizontalDirectionalBlock blockstate (north/east/south/west)
        out[RES / f"assets/exile_core/blockstates/{name}.json"] = {
            "variants": {
                "facing=north": {"model": f"exile_core:block/{name}"},
                "facing=east": {"model": f"exile_core:block/{name}", "y": 90},
                "facing=south": {"model": f"exile_core:block/{name}", "y": 180},
                "facing=west": {"model": f"exile_core:block/{name}", "y": 270},
            }
        }
        out[RES / f"assets/exile_core/models/block/{name}.json"] = {
            "parent": "minecraft:block/orientable",
            "textures": {
                "top": cfg["top"],
                "front": cfg["front"],
                "side": cfg["side"],
            },
        }
        out[RES / f"assets/exile_core/models/item/{name}.json"] = {
            "parent": f"exile_core:block/{name}",
        }
        out[RES / f"data/exile_core/loot_table/blocks/{name}.json"] = {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"exile_core:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
            "random_sequence": f"exile_core:blocks/{name}",
        }
        out[RES / f"data/exile_core/recipe/{name}.json"] = cfg["recipe"]
    return out


def main(argv: list[str]) -> int:
    check = "--check" in argv
    stale = []
    for path, data in outputs().items():
        text = json.dumps(data, indent=2) + "\n"
        if check:
            if not path.exists() or path.read_text(encoding="utf-8") != text:
                stale.append(str(path.relative_to(REPO)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
    if check:
        if stale:
            print("Stale vehicle work head files:", ", ".join(stale), file=sys.stderr)
            return 1
        print(f"OK: {len(outputs())} vehicle work head files up to date")
    else:
        print(f"Wrote {len(outputs())} vehicle work head files")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
