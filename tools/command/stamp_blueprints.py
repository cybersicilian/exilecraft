"""The pack's catalogue of buildings a commander stamps from the Command Post (#1925, docs/plans/command-post-rts.md
phase 7; call 1, default (c): the catalogue first, copies of surveyed player builds later).

Writes, for each template below, `data/exile_command/command_blueprints/stamp/<id>.json` (a one-stage
blueprint, the same format `tools/millenaire/convert.py` writes) and its structure file
`data/exile_command/structure/blueprints/stamp/<id>.nbt`. The Command mod offers every blueprint under `stamp/` in the
post's template tray (`role/growth/Stamps`); the town's builders raise it from the stores like a grown building.

Each stage's act is the latest ledger act among its blocks (`tools/millenaire/acts.py`); a block the ledger cuts or
hides is refused. Plan coordinates: x east, z south, y up; the door is on the north side (z 0), orientation 0. The
floor (y 0) replaces the topsoil (ground -1). Interior air is written so the builders clear the room first.

    python3 tools/command/stamp_blueprints.py          # writes into the Command mod's resources
    python3 tools/command/stamp_blueprints.py --check-rooms  # also survey the built plans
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
    """The 5x5 storehouse the phase 7 GameTest names: four crates make Commons type the room a storehouse."""
    b = shell(5, 5, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    for x, z in ((1, 3), (2, 3), (3, 3), (3, 2)):
        b[(x, 1, z)] = ("exile_core:oak_crate", {})
    b[(1, 2, 1)] = ("minecraft:wall_torch", {"facing": "east"})
    meta = {"district": "stockpile", "icon": "exile_core:oak_crate", "size": [5, 5, 5],
            "points": [{"kind": "store", "pos": [2, 1, 3]}, {"kind": "door", "pos": [2, 1, 0]}]}
    return b, meta


def cottage() -> tuple[dict, dict]:
    """A one-room house with a bed: a bedroom for one newcomer."""
    b = shell(5, 6, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    b[(3, 1, 3)] = ("minecraft:white_bed", {"facing": "south", "part": "foot", "occupied": "false"})
    b[(3, 1, 4)] = ("minecraft:white_bed", {"facing": "south", "part": "head", "occupied": "false"})
    b[(1, 1, 4)] = ("exile_core:oak_crate", {})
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
    b[(3, 1, 1)] = ("exile_core:oak_crate", {})
    meta = {"district": "workshop", "icon": "tconstruct:smeltery_controller", "size": [5, 5, 5],
            "points": [{"kind": "work", "pos": [2, 1, 2]}, {"kind": "store", "pos": [3, 1, 1]}]}
    return b, meta


def mill() -> tuple[dict, dict]:
    """A timber mill house round a millstone: the Town tier's mill feature (#29). It grinds once a player turns it."""
    b = shell(5, 5, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", {"type": "bottom"})
    door(b, 2, 0)
    b[(2, 1, 3)] = ("create:millstone", {})
    b[(1, 1, 3)] = ("exile_core:oak_crate", {})
    b[(1, 2, 1)] = ("minecraft:wall_torch", {"facing": "east"})
    meta = {"district": "workshop", "icon": "create:millstone", "size": [5, 5, 5],
            "points": [{"kind": "work", "pos": [2, 1, 2]}, {"kind": "store", "pos": [1, 1, 3]}]}
    return b, meta


def gable(w: int, d: int, district: str, icon: str, roof: str = "oak") -> tuple[dict, dict]:
    """Timber frame and a stepped roof. The middle aisle runs from the door to the work point."""
    mid = w // 2
    b = shell(w, d, 3, "minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_planks", {})
    door(b, mid, 0)
    for z in (0, d - 1):
        for x in range(1, w - 1):
            b[x, 3, z] = ("minecraft:oak_log", {"axis": "x"})
    for z in range(d):
        for i in range(mid):
            for x, side in ((i, "east"), (w - i - 1, "west")):
                b[x, 4 + i, z] = (f"minecraft:{roof}_stairs", {"half": "bottom", "shape": "straight",
                                                                "facing": side, "waterlogged": "false"})
                for y in range(5, 4 + i):
                    b[x, y, z] = ("minecraft:oak_planks", {})
        for y in range(4, 4 + mid):
            b[mid, y, z] = ("minecraft:oak_log", {"axis": "z"}) if y == 3 + mid else ("minecraft:oak_planks", {})
        b[mid, 4 + mid, z] = (f"minecraft:{roof}_slab", {"type": "bottom", "waterlogged": "false"})
    for x in (0, w - 1):
        for z in range(2, d - 1, 2):
            b[x, 2, z] = ("minecraft:glass_pane", {"east": "false", "west": "false", "north": "true",
                                                    "south": "true", "waterlogged": "false"})
    b[1, 2, 1] = ("minecraft:wall_torch", {"facing": "east"})
    return b, {"district": district, "icon": icon, "size": [w, mid + 5, d],
               "points": [{"kind": "door", "pos": [mid, 1, 0]}]}


def crate(b: dict, meta: dict, x: int, z: int) -> None:
    b[x, 1, z] = ("exile_core:oak_crate", {})
    meta["points"].append({"kind": "store", "pos": [x, 1, z]})


# Local timber variants are one entry in the tray. A selected site's variant stays fixed through save and reload.
TIMBERS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")


def camp(lodging: bool, wood: str = "oak") -> tuple[dict, dict]:
    """A low stone sill with exposed log ends, a transverse roof and walkable beds or a joiner's bench."""
    w, d = (7, 6) if lodging else (5, 5)
    log, stone = f"minecraft:{wood}_log", "minecraft:cobblestone"
    b = shell(w, d, 3, stone, log, stone, log, {"axis": "x"})
    for x in range(1, w - 1):
        for z in (0, d - 1):
            b[x, 3, z] = (log, {"axis": "x"})
    for x in (0, w - 1):
        for z in range(1, d - 1):
            b[x, 3, z] = (log, {"axis": "z"})
    door(b, w // 2, 0, f"minecraft:{wood}_door")
    b[1, 2, 1] = ("minecraft:wall_torch", {"facing": "east"})
    meta = {"district": "residential" if lodging else "workshop",
            "icon": "minecraft:white_bed" if lodging else "exile_core:workbench", "size": [w, 5, d],
            "points": [{"kind": "door", "pos": [w // 2, 1, 0]}]}
    if lodging:
        for x in (1, 2, 4, 5):
            for part, z in (("foot", 3), ("head", 4)):
                b[x, 1, z] = ("minecraft:white_bed", {"facing": "south", "part": part, "occupied": "false"})
            meta["points"].append({"kind": "sleep", "pos": [x, 1, 3]})
        meta["beds"] = 4
    else:
        b[2, 1, 3] = ("exile_core:workbench", {"facing": "north"})
        meta["points"].append({"kind": "work", "pos": [2, 1, 3]})
    return b, meta


def workshop() -> tuple[dict, dict]:
    """A builder's own workplace with the pack's stump and bench."""
    b, meta = gable(5, 6, "workshop", "exile_core:oak_crafting_stump")
    b[1, 1, 4] = ("exile_core:oak_crafting_stump", {"facing": "east"})
    b[3, 1, 4] = ("exile_core:workbench", {"facing": "west"})
    crate(b, meta, 3, 1)
    meta["points"].append({"kind": "work", "pos": [2, 1, 4]})
    return b, meta


def bunkroom() -> tuple[dict, dict]:
    """Three full beds with walkable approaches and a clear exit."""
    b, meta = gable(7, 6, "residential", "minecraft:red_bed")
    meta["beds"] = 3
    for x in (1, 3, 5):
        for part, z in (("foot", 3), ("head", 4)):
            b[x, 1, z] = ("minecraft:white_bed", {"facing": "south", "part": part, "occupied": "false"})
        meta["points"].append({"kind": "sleep", "pos": [x, 1, 3]})
    b[5, 1, 1] = ("exile_core:oak_crate", {})
    return b, meta


def farmhouse() -> tuple[dict, dict]:
    """Fodder qualifies a farmhouse even before the neighbouring field's first sowing."""
    b, meta = gable(5, 7, "workshop", "minecraft:composter")
    b[1, 1, 4] = ("minecraft:composter", {"level": "0"})
    for z in (4, 5):
        b[3, 1, z] = ("minecraft:hay_block", {"axis": "y"})
    crate(b, meta, 1, 5)
    meta["points"].append({"kind": "work", "pos": [2, 1, 4]})
    return b, meta


def study() -> tuple[dict, dict]:
    """A Survey Desk for the Council, accessible from its top and sides, and shelves for a scribe."""
    b, meta = gable(7, 6, "workshop", "handcrafted:oak_desk", "stone_brick")
    b[3, 1, 3] = ("handcrafted:oak_desk", {"facing": "north", "waterlogged": "false"})
    for x in (1, 5):
        for y in (1, 2):
            b[x, y, 4] = ("minecraft:bookshelf", {})
    meta["points"].append({"kind": "work", "pos": [3, 1, 2]})
    return b, meta


def exchange() -> tuple[dict, dict]:
    """An Export Post with a separate row of three town stores facing the delivery aisle."""
    b, meta = gable(7, 5, "stockpile", "exile_commons:trade_post", "stone_brick")
    b[5, 1, 2] = ("exile_commons:trade_post", {"facing": "west"})
    for z in (1, 2, 3):
        b[1, 1, z] = ("exile_core:oak_barrel", {})
        meta["points"].append({"kind": "store", "pos": [1, 1, z]})
    meta["points"].append({"kind": "work", "pos": [4, 1, 2]})
    return b, meta


def homestead(name: str, wood: str = "oak") -> tuple[dict, dict]:
    """A continuous gabled roof over a porch. A floor, open entry and every bunk are part of the paid bill."""
    masonry = wood.endswith("_stone")
    wood = wood.removesuffix("_stone")
    lodge, shop = name == "camp_lodge", name == "wrights_shed"
    w, d = (7, 7) if lodge else (5, 5) if shop else (5, 7)
    mid, front = w // 2, 0 if shop else 1
    log, boards = f"minecraft:{wood}_log", f"minecraft:{wood}_planks"
    stone = "minecraft:cobblestone"
    b = {}
    for x in range(w):
        edge = x in (0, w - 1)
        peak = 3 + min(x, w - 1 - x, 2)
        for z in range(d):
            wall = z in (front, d - 1)
            if z >= front:
                b[x, 0, z] = (stone if edge or wall or shop else boards, {})
            elif x == mid:
                b[x, 0, z] = (stone, {})
            for y in (1, 2):
                if z < front:
                    block = log if edge else "minecraft:air"
                elif edge and (wall or z == d // 2):
                    block = log
                elif wall or edge:
                    block = stone if y == 1 and (shop or edge or not lodge) else log if z == front and abs(x - mid) == 1 else boards
                else:
                    block = "minecraft:air"
                b[x, y, z] = (block, {"axis": "y"} if block == log else {})
            for y in range(3, peak + 1):
                if y == peak:
                    beam = edge or x == mid or z in (0, d - 1)
                    b[x, y, z] = (log, {"axis": "z"}) if beam else (boards, {})
                # The small shop needs the full cathedral ceiling to enclose 24 walkable cells around its bench.
                elif z >= front and (wall or y == 3 and not shop):
                    b[x, y, z] = (log, {"axis": "x"}) if wall and y == 3 else (boards, {})
    if masonry:
        # Stone plinth, timber lintel and deep eaves. In a sparse stand, spend full logs only on porch posts.
        for (x, y, z), (block, props) in list(b.items()):
            if block not in (log, boards):
                continue
            if y == 3 + min(x, w - 1 - x, 2):
                if abs(x - mid) <= (1 if lodge else 0):
                    b[x, y, z] = (boards, {})
                else:
                    b[x, y, z] = (f"minecraft:{wood}_stairs",
                                  {"facing": "east" if x < mid else "west", "half": "bottom",
                                   "shape": "straight", "waterlogged": "false"})
            elif z < front and y in (1, 2):
                continue
            elif y == 3 and front < z < d - 1 and 0 < x < w - 1:
                # Keep visible tie beams at the ends, vault the central hall.
                b[x, y, z] = ("minecraft:air", {})
            elif y == 0 and lodge and x in range(1, 5) and z in (3, 4):
                b[x, y, z] = (boards, {})
            elif z == front and (y == 3 or y == 2 and abs(x - mid) == 1):
                b[x, y, z] = (boards, {})
            elif z == d - 1 and y == 3 and abs(x - mid) <= 1:
                b[x, y, z] = (boards, {})
            elif x in (0, w - 1) and y == 2 and z == d // 2:
                b[x, y, z] = (boards, {})
            else:
                b[x, y, z] = (stone, {})
    door(b, mid, front, f"minecraft:{wood}_door")
    if not shop:
        b[mid - 1, 2, 0] = ("minecraft:wall_torch", {"facing": "north"})
    b[1, 2, 2] = ("minecraft:wall_torch", {"facing": "east"})
    points = [{"kind": "door", "pos": [mid, 1, front]}]
    if lodge:
        for x in range(1, 5):
            for z, part in ((3, "foot"), (4, "head")):
                b[x, 1, z] = ("minecraft:white_bed", {"part": part, "facing": "south", "occupied": "false"})
            points.append({"kind": "sleep", "pos": [x, 1, 3]})
    else:
        b[mid, 1, d - 2] = ("exile_core:workbench", {"facing": "north"}) if shop else ("minecraft:composter", {"level": "0"})
        points.append({"kind": "work", "pos": [mid, 1, d - 2]})
    return b, {"district": "residential" if lodge else "workshop", "size": [w, 6, d], "points": points,
               "icon": "minecraft:white_bed" if lodge else "exile_core:workbench" if shop else "minecraft:composter",
               "beds": 4 if lodge else 0}


HOMESTEADS = ("camp_lodge", "croft", "wrights_shed")
CAMP = {"builders_shed": False, "crew_lodge": True}
LOCAL = set(CAMP).union(HOMESTEADS)
TEMPLATES = {**{key: (lambda key=key: homestead(key)) for key in HOMESTEADS},
             "builders_shed": lambda: camp(False), "crew_lodge": lambda: camp(True),
             "storehouse": storehouse, "cottage": cottage, "smithy": smithy, "mill": mill,
             "workshop": workshop, "bunkroom": bunkroom, "farmhouse": farmhouse, "study": study, "exchange": exchange}


# First entry is the actual room, then the broader kinds the settlement counts it toward.
# The smithy is open to the street. Its controller supplies the feature, never a workplace seat.
ROOMS = {"camp_lodge": ("bunkroom", "bedroom"), "croft": ("farmhouse",), "wrights_shed": ("joinery", "workshop"),
         "builders_shed": ("joinery", "workshop"), "crew_lodge": ("bunkroom", "bedroom"),
         "storehouse": ("storehouse",), "cottage": ("bedroom",), "smithy": (), "mill": ("gristmill", "farmhouse"),
         "workshop": ("joinery", "workshop"), "bunkroom": ("bunkroom", "bedroom"), "farmhouse": ("farmhouse",),
         "study": ("study",), "exchange": ("storehouse",)}
FIXTURES = {"croft": "minecraft:composter", "wrights_shed": "exile_core:workbench",
            "builders_shed": "exile_core:workbench", "smithy": "tconstruct:smeltery_controller", "mill": "create:millstone", "study": "handcrafted:oak_desk",
            "exchange": "exile_commons:trade_post", "workshop": "exile_core:workbench"}


def check_room(name: str, path: Path, stage: dict) -> list[str]:
    import room_census
    rooms = room_census.judge(str(path))
    found = [r["type"] for r in rooms]
    beds = sum(r["furniture"].get("bed", 0) for r in rooms)
    errors = []
    if found != list(ROOMS[name][:1]):
        errors.append(f"{name}: expected {ROOMS[name][:1]}, found {found}")
    if beds != stage["beds"]:
        errors.append(f"{name}: expected {stage['beds']} beds, found {beds}")
    if name in FIXTURES:
        _, at = room_census.load(str(path))
        if not any(block == FIXTURES[name] for block, _, _ in at.values()):
            errors.append(f"{name}: missing {FIXTURES[name]}")
    print(f"{name} · Act {stage['act']} · {', '.join(found) or 'open front'} · {beds} beds")
    return errors


def stage_act(blocks: dict, acts: ledger_acts.Acts) -> int:
    act = 0
    for name, _ in blocks.values():
        if name == "minecraft:air":
            continue
        if acts.gone(name):
            raise SystemExit(f"{name} is cut or hidden in the ledger: pick a pack block")
        act = max(act, acts.act(name) or 0)
    return act


def build(name: str, acts: ledger_acts.Acts, wood: str = "oak") -> tuple[dict, bytes]:
    if name in HOMESTEADS:
        blocks, meta = homestead(name, wood)
    else:
        blocks, meta = camp(CAMP[name], wood) if name in CAMP else TEMPLATES[name]()
    size = tuple(meta["size"])
    placed: list[Placed] = [(pos, block, props) for pos, (block, props) in sorted(blocks.items())]
    for (x, y, z), _, _ in placed:
        if not (0 <= x < size[0] and 0 <= y < size[1] and 0 <= z < size[2]):
            raise SystemExit(f"{name}: {(x, y, z)} lies outside its size {size}")
    nbt = gzip.compress(nbt_write.dump(nbt_write.template(size, placed)), compresslevel=6, mtime=0)
    stage = {"stage": 0, "act": stage_act(blocks, acts), "structure": f"exile_command:blueprints/stamp/{name}",
             "size": list(size), "priority": 1, "ground": -1, "beds": meta.get("beds", 0), "points": meta["points"]}
    bp = {"style": "stamp", "district": meta["district"], "icon": meta["icon"], "max_count": 0, "trades": [],
          "tags": ["room:" + room for room in ROOMS[name]],
          "variants": [{"variant": "a", "orientation": 0, "stages": [stage]}]}
    if name in LOCAL:
        bp["tags"].append("local_timber")
        if name in HOMESTEADS:
            bp["tags"].append("first_shelter")
        bp["variants"][0]["variant"] = wood
        stage["structure"] += "_" + wood
    return bp, nbt


def variants(name: str, acts: ledger_acts.Acts) -> tuple[dict, dict[str, bytes]]:
    bp, first = build(name, acts)
    if name not in LOCAL:
        return bp, {name: first}
    pieces = {name + "_oak": first}
    choices = list(TIMBERS[1:])
    if name in HOMESTEADS:
        choices.extend(wood + "_stone" for wood in TIMBERS)
    for wood in choices:
        other, encoded = build(name, acts, wood)
        bp["variants"].extend(other["variants"])
        pieces[name + "_" + wood] = encoded
    return bp, pieces


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true", help="fail when the written files differ")
    ap.add_argument("--check-rooms", action="store_true", help="also verify room types, beds and key fixtures")
    args = ap.parse_args(argv)
    errors = []
    acts = ledger_acts.Acts(LEDGER)
    stale = []
    for name in TEMPLATES:
        bp, pieces = variants(name, acts)
        jpath = RES / "command_blueprints" / "stamp" / f"{name}.json"
        text = json.dumps(bp, indent=2) + "\n"
        checking = args.check or args.check_rooms
        for i, (piece, nbt) in enumerate(pieces.items()):
            npath = RES / "structure" / "blueprints" / "stamp" / f"{piece}.nbt"
            if checking:
                if not npath.exists() or gzip.decompress(npath.read_bytes()) != gzip.decompress(nbt):
                    stale.append(piece)
                elif args.check_rooms:
                    errors.extend(check_room(name, npath, bp["variants"][i]["stages"][0]))
            else:
                npath.parent.mkdir(parents=True, exist_ok=True)
                npath.write_bytes(nbt)
        if checking:
            if not jpath.exists() or jpath.read_text() != text:
                stale.append(name)
            continue
        jpath.parent.mkdir(parents=True, exist_ok=True)
        jpath.write_text(text)
        print(f"{name}: act {bp['variants'][0]['stages'][0]['act']}, {jpath.relative_to(ROOT)}")
    if errors:
        print("\n".join(errors))
    if stale:
        print("stale: " + ", ".join(stale) + " (run tools/command/stamp_blueprints.py)")
        return 1
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
