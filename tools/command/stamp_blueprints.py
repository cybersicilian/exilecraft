"""The pack's catalogue of buildings a commander stamps from the Command Post (#1925, docs/plans/command-post-rts.md
phase 7; call 1, default (c): the catalogue first, copies of surveyed player builds later).

Writes, for each template below, `data/exile_command/command_blueprints/stamp/<id>.json` (a one-variant, one-stage
blueprint, the same format `tools/millenaire/convert.py` writes) and its structure file
`data/exile_command/structure/blueprints/stamp/<id>.nbt`. The Command mod offers every blueprint under `stamp/` in the
post's template tray (`role/growth/Stamps`); the town's builders raise it from the stores like a grown building.

Each stage's act is the latest ledger act among its blocks (`tools/millenaire/acts.py`); a block the ledger cuts or
hides is refused. Plan coordinates: x east, z south, y up; the door is on the north side (z 0), orientation 0. The
floor (y 0) replaces the topsoil (ground -1). Interior air is written so the builders clear the room first.

    python3 tools/command/stamp_blueprints.py          # writes into the Command mod's resources
    python3 tools/command/stamp_blueprints.py --check  # fails when a written file differs from what it would write
"""
from __future__ import annotations

import argparse
import gzip
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "structures"))
sys.path.insert(0, str(ROOT / "tools" / "millenaire"))
import acts as ledger_acts  # noqa: E402
import nbt_write  # noqa: E402

RES = ROOT / "mods" / "exile-command" / "src" / "main" / "resources" / "data" / "exile_command"
LEDGER = ROOT / "docs" / "progression" / "ledger"

Placed = tuple[tuple[int, int, int], str, dict[str, str]]


def shell(w: int, d: int, h: int, floor: str, corner: str, wall: str, roof: str, roof_props: dict[str, str]) -> dict:
    """A closed box: floor at y 0, walls y 1..h, roof at y h+1, interior air; returns {pos: (block, props)}."""
    out: dict[tuple[int, int, int], tuple[str, dict[str, str]]] = {}
    for x in range(w):
        for z in range(d):
            out[(x, 0, z)] = (floor, {})
            out[(x, h + 1, z)] = (roof, dict(roof_props))
            edge_x, edge_z = x in (0, w - 1), z in (0, d - 1)
            for y in range(1, h + 1):
                if edge_x and edge_z:
                    out[(x, y, z)] = (corner, {"axis": "y"} if corner.endswith("_log") else {})
                elif edge_x or edge_z:
                    out[(x, y, z)] = (wall, {})
                else:
                    out[(x, y, z)] = ("minecraft:air", {})
    return out


def door(out: dict, x: int, z: int, block: str = "minecraft:oak_door") -> None:
    for half, y in (("lower", 1), ("upper", 2)):
        out[(x, y, z)] = (block, {"facing": "south", "half": half, "hinge": "left", "open": "false", "powered": "false"})


def storehouse() -> tuple[dict, dict]:
    """The 5x5 storehouse the phase 7 GameTest names: four barrels make Commons type the room a storehouse."""
    b = shell(5, 5, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    for x, z in ((1, 3), (2, 3), (3, 3), (3, 2)):
        b[(x, 1, z)] = ("minecraft:barrel", {"facing": "up", "open": "false"})
    b[(1, 2, 1)] = ("minecraft:wall_torch", {"facing": "east"})
    meta = {"district": "stockpile", "icon": "minecraft:barrel", "size": [5, 5, 5],
            "points": [{"kind": "store", "pos": [2, 1, 3]}, {"kind": "door", "pos": [2, 1, 0]}]}
    return b, meta


def cottage() -> tuple[dict, dict]:
    """A one-room house with a bed: a bedroom for one newcomer."""
    b = shell(5, 6, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    b[(3, 1, 3)] = ("minecraft:white_bed", {"facing": "south", "part": "foot", "occupied": "false"})
    b[(3, 1, 4)] = ("minecraft:white_bed", {"facing": "south", "part": "head", "occupied": "false"})
    b[(1, 1, 4)] = ("minecraft:chest", {"facing": "east", "type": "single", "waterlogged": "false"})
    b[(1, 2, 1)] = ("minecraft:wall_torch", {"facing": "east"})
    b[(0, 2, 3)] = ("minecraft:glass_pane", {"east": "false", "west": "false", "north": "true", "south": "true", "waterlogged": "false"})
    b[(4, 2, 2)] = ("minecraft:glass_pane", {"east": "false", "west": "false", "north": "true", "south": "true", "waterlogged": "false"})
    meta = {"district": "residential", "icon": "minecraft:white_bed", "size": [5, 5, 6], "beds": 1,
            "points": [{"kind": "door", "pos": [2, 1, 0]}, {"kind": "sleep", "pos": [3, 1, 3]}]}
    return b, meta


def smithy() -> tuple[dict, dict]:
    """A stone smithy with a smeltery controller in seared brick: the Town tier's smithy feature (#29)."""
    b = shell(5, 5, 3, "minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:stone_brick_slab",
              {"type": "bottom", "waterlogged": "false"})
    for x in (1, 2, 3):  # an open front, two high, for the heat
        for y in (1, 2):
            b[(x, y, 0)] = ("minecraft:air", {})
    b[(1, 1, 3)] = ("tconstruct:seared_bricks", {})
    b[(3, 1, 3)] = ("tconstruct:seared_bricks", {})
    b[(2, 1, 3)] = ("tconstruct:smeltery_controller", {"facing": "north"})
    b[(3, 1, 1)] = ("minecraft:barrel", {"facing": "up", "open": "false"})
    meta = {"district": "workshop", "icon": "tconstruct:smeltery_controller", "size": [5, 5, 5],
            "points": [{"kind": "work", "pos": [2, 1, 2]}, {"kind": "store", "pos": [3, 1, 1]}]}
    return b, meta


def mill() -> tuple[dict, dict]:
    """A timber mill house round a millstone: the Town tier's mill feature (#29). It grinds once a player turns it."""
    b = shell(5, 5, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    b[(2, 1, 3)] = ("create:millstone", {})
    b[(1, 1, 3)] = ("minecraft:barrel", {"facing": "up", "open": "false"})
    b[(1, 2, 1)] = ("minecraft:wall_torch", {"facing": "east"})
    meta = {"district": "workshop", "icon": "create:millstone", "size": [5, 5, 5],
            "points": [{"kind": "work", "pos": [2, 1, 2]}, {"kind": "store", "pos": [1, 1, 3]}]}
    return b, meta


TEMPLATES = {"storehouse": storehouse, "cottage": cottage, "smithy": smithy, "mill": mill}


def stage_act(blocks: dict, acts: ledger_acts.Acts) -> int:
    act = 0
    for name, _ in blocks.values():
        if name == "minecraft:air":
            continue
        if acts.gone(name):
            raise SystemExit(f"{name} is cut or hidden in the ledger: pick a pack block")
        act = max(act, acts.act(name) or 0)
    return act


def build(name: str, acts: ledger_acts.Acts) -> tuple[dict, bytes]:
    blocks, meta = TEMPLATES[name]()
    size = tuple(meta["size"])
    placed: list[Placed] = [(pos, block, props) for pos, (block, props) in sorted(blocks.items())]
    for (x, y, z), _, _ in placed:
        if not (0 <= x < size[0] and 0 <= y < size[1] and 0 <= z < size[2]):
            raise SystemExit(f"{name}: {(x, y, z)} lies outside its size {size}")
    nbt = gzip.compress(nbt_write.dump(nbt_write.template(size, placed)), compresslevel=6, mtime=0)
    stage = {"stage": 0, "act": stage_act(blocks, acts), "structure": f"exile_command:blueprints/stamp/{name}",
             "size": list(size), "priority": 1, "ground": -1, "beds": meta.get("beds", 0), "points": meta["points"]}
    bp = {"style": "stamp", "district": meta["district"], "icon": meta["icon"], "max_count": 0, "trades": [], "tags": [],
          "variants": [{"variant": "a", "orientation": 0, "stages": [stage]}]}
    return bp, nbt


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true", help="fail when the written files differ")
    args = ap.parse_args(argv)
    acts = ledger_acts.Acts(LEDGER)
    stale = []
    for name in TEMPLATES:
        bp, nbt = build(name, acts)
        jpath = RES / "command_blueprints" / "stamp" / f"{name}.json"
        npath = RES / "structure" / "blueprints" / "stamp" / f"{name}.nbt"
        text = json.dumps(bp, indent=2) + "\n"
        if args.check:
            if not jpath.exists() or jpath.read_text() != text or not npath.exists() or gzip.decompress(npath.read_bytes()) != gzip.decompress(nbt):
                stale.append(name)
            continue
        jpath.parent.mkdir(parents=True, exist_ok=True)
        npath.parent.mkdir(parents=True, exist_ok=True)
        jpath.write_text(text)
        npath.write_bytes(nbt)
        print(f"{name}: act {bp['variants'][0]['stages'][0]['act']}, {jpath.relative_to(ROOT)}")
    if stale:
        print("stale: " + ", ".join(stale) + " (run tools/command/stamp_blueprints.py)")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
