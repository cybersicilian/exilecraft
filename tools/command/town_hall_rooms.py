"""Each culture's Town Hall room (Ian, 2026-12-11: "it should have its own room"): a one-room hall the Town Ledger
stands in, laid beside a generated settlement's hall by `TownPlan` (Exile Command) so the town's book is indoors on its
floor from the first day, in a room Commons judges a Town Hall (the ledger, and a table with two seats as its meeting table) and the
town owns. The culture's big hall keeps its own rooms for its trades.

Writes, for each style below, `data/exile_command/command_blueprints/<style>/town_hall.json` (one variant, one stage,
the format `tools/millenaire/convert.py` writes) and `data/exile_command/structure/blueprints/<style>/town_hall/a_0.nbt`
into the exile-world data pack, next to the style's converted buildings. The materials are the style's own (its halls'
commonest wall, floor and roof blocks). Plan coordinates as `stamp_blueprints.py`: x east, z south, y up, the door on
the north side (z 0), the floor at y 0 replacing the topsoil.

    python3 tools/command/town_hall_rooms.py          # writes into the exile-world data pack
    python3 tools/command/town_hall_rooms.py --check  # fails when a written file differs from what it would write
"""
from __future__ import annotations

import argparse
import gzip
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "command"))
sys.path.insert(0, str(ROOT / "tools" / "structures"))
sys.path.insert(0, str(ROOT / "tools" / "millenaire"))
import acts as ledger_acts  # noqa: E402
import nbt_write  # noqa: E402
from stamp_blueprints import door, shell, stage_act  # noqa: E402

RES = ROOT / "datapacks" / "exile-world" / "data" / "exile_command"
LEDGER = ROOT / "docs" / "progression" / "ledger"
W, D, H = 7, 7, 3   # outside footprint and wall height: a 5 x 3 x 5 room inside
SIZE = (W, H + 3, D)

# floor, corner posts, walls, roof course, roof cap slab, door, banner colour
STYLES = {
    "byzantines": ("minecraft:smooth_stone", "minecraft:acacia_log", "minecraft:sandstone", "minecraft:bricks",
                   "minecraft:brick_slab", "minecraft:spruce_door", "purple"),
    "indian": ("minecraft:sandstone", "minecraft:acacia_log", "minecraft:mud_bricks", "minecraft:smooth_red_sandstone",
               "minecraft:smooth_red_sandstone_slab", "minecraft:acacia_door", "orange"),
    "inuits": ("minecraft:spruce_planks", "minecraft:spruce_log", "minecraft:birch_planks", "minecraft:spruce_planks",
               "minecraft:spruce_slab", "minecraft:spruce_door", "light_blue"),
    "japanese": ("minecraft:oak_planks", "minecraft:spruce_log", "minecraft:oak_planks", "minecraft:spruce_planks",
                 "minecraft:spruce_slab", "minecraft:spruce_door", "red"),
    "mayan": ("minecraft:smooth_stone", "minecraft:jungle_log", "minecraft:cobblestone", "minecraft:cobblestone",
              "minecraft:cobblestone_slab", "minecraft:oak_door", "green"),
    "norman": ("minecraft:oak_planks", "minecraft:dark_oak_log", "minecraft:stone_bricks", "minecraft:dark_oak_planks",
               "minecraft:dark_oak_slab", "minecraft:spruce_door", "blue"),
    "seljuk": ("minecraft:oak_planks", "minecraft:oak_log", "minecraft:mud_bricks", "minecraft:mud_bricks",
               "minecraft:mud_brick_slab", "minecraft:spruce_door", "cyan"),
}
PANE = {"east": "false", "west": "false", "north": "false", "south": "false", "waterlogged": "false"}


def hall(style: str) -> dict:
    floor, post, wall, roof, cap, door_block, banner = STYLES[style]
    b = shell(W, D, H, floor, post, wall, roof, {})
    for x in range(1, W - 1):   # a slab cap over the room, so the roof reads as one
        for z in range(1, D - 1):
            b[(x, H + 2, z)] = (cap, {"type": "bottom", "waterlogged": "false"})
    door(b, 3, 0, door_block)
    for x in (1, 5):
        b[(x, 2, 0)] = ("minecraft:glass_pane", dict(PANE, east="true", west="true"))
    for x in (0, 6):
        b[(x, 2, 3)] = ("minecraft:glass_pane", dict(PANE, north="true", south="true"))
    # the town's book at the back, facing the door, on the floor
    b[(3, 1, 5)] = ("exile_commons:town_ledger", {"facing": "north"})
    # the meeting table: a table with a bench either side, under a hanging lantern; banners either side of the book
    b[(3, 1, 3)] = ("handcrafted:oak_table", {})
    b[(2, 1, 3)] = ("minecraft:spruce_stairs", {"facing": "west", "half": "bottom", "shape": "straight", "waterlogged": "false"})
    b[(4, 1, 3)] = ("minecraft:spruce_stairs", {"facing": "east", "half": "bottom", "shape": "straight", "waterlogged": "false"})
    for x in (2, 4):
        b[(x, 3, 5)] = (f"minecraft:{banner}_wall_banner", {"facing": "north"})
    b[(3, 3, 3)] = ("minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
    return b


def build(style: str, acts: ledger_acts.Acts) -> tuple[dict, bytes]:
    blocks = hall(style)
    placed = [(pos, block, props) for pos, (block, props) in sorted(blocks.items())]
    for (x, y, z), _, _ in placed:
        if not (0 <= x < SIZE[0] and 0 <= y < SIZE[1] and 0 <= z < SIZE[2]):
            raise SystemExit(f"{style}: {(x, y, z)} lies outside its size {SIZE}")
    nbt = gzip.compress(nbt_write.dump(nbt_write.template(SIZE, placed)), compresslevel=6, mtime=0)
    stage = {"stage": 0, "act": stage_act(blocks, acts), "structure": f"exile_command:blueprints/{style}/town_hall/a_0",
             "size": list(SIZE), "priority": 1, "ground": -1, "beds": 0,
             "points": [{"kind": "door", "pos": [3, 1, 0]}, {"kind": "ledger", "pos": [3, 1, 5], "facing": "north"},
                        {"kind": "leisure", "pos": [3, 1, 2]}]}
    bp = {"style": style, "id": "town_hall", "category": "town_hall_room", "district": "commercial",
          "icon": "exile_commons:town_ledger", "max_count": 1, "trades": [], "tags": [],
          "variants": [{"variant": "a", "orientation": 0, "stages": [stage]}]}
    return bp, nbt


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true", help="fail when the written files differ")
    args = ap.parse_args(argv)
    acts = ledger_acts.Acts(LEDGER)
    stale = []
    for style in STYLES:
        bp, nbt = build(style, acts)
        jpath = RES / "command_blueprints" / style / "town_hall.json"
        npath = RES / "structure" / "blueprints" / style / "town_hall" / "a_0.nbt"
        text = json.dumps(bp, indent=2) + "\n"
        if args.check:
            if not jpath.exists() or jpath.read_text() != text or not npath.exists() or gzip.decompress(npath.read_bytes()) != gzip.decompress(nbt):
                stale.append(style)
            continue
        jpath.parent.mkdir(parents=True, exist_ok=True)
        npath.parent.mkdir(parents=True, exist_ok=True)
        jpath.write_text(text)
        npath.write_bytes(nbt)
        print(f"{style}: act {bp['variants'][0]['stages'][0]['act']}, {jpath.relative_to(ROOT)}")
    if stale:
        print("stale: " + ", ".join(stale) + " (run tools/command/town_hall_rooms.py)")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
