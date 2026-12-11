"""Block models and blockstates for the Chemist's lab (#1189); textures are drawn by chemists_lab.py.

Every face carries an explicit UV (the game's default where none is named), so block_preview and the game agree.
Appliances are drawn facing north (their tap, ash-pit mouth or tuyere on the north side, the retort's beak running
east) and turned by ApplianceBlock.FACING; the bench has no facing.

Kept clear for ApplianceRenderer (#1156, #1161): the centre column about 7.5-10 px up (the working charge) and the
space over the top centre (finished products).
"""
from __future__ import annotations

from block_preview import default_uv

Face = tuple[str, list[float] | None]
Element = dict[str, object]
SIDES = ("north", "south", "west", "east")

# block -> has a facing property
BLOCKS: dict[str, bool] = {"chemists_bench": False, "leaching_tub": True, "roasting_hearth": True, "retort": True,
                           "cupel_hearth": True}


def box(frm: list[float], to: list[float], faces: dict[str, Face], rot: tuple[str, float, list[float]] | None = None,
        cull_down: bool = False) -> Element:
    """An element; `faces` maps a face (or "sides" for all four) to (texture key, uv or None for the default)."""
    spread: dict[str, Face] = {}
    for k, v in faces.items():
        for f in (SIDES if k == "sides" else (k,)):
            spread[f] = v
    out: dict[str, dict[str, object]] = {}
    for f in ("north", "south", "west", "east", "up", "down"):
        if f not in spread:
            continue
        tex, uv = spread[f]
        face: dict[str, object] = {"uv": uv or default_uv(frm, to, f), "texture": "#" + tex}
        if f == "down" and cull_down:
            face["cullface"] = "down"
        out[f] = face
    el: Element = {"from": frm, "to": to}
    if rot:
        el["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": rot[2]}
    el["faces"] = out
    return el


def model(textures: dict[str, str], elements: list[Element], render_type: str | None = None) -> dict:
    m: dict[str, object] = {"parent": "minecraft:block/block"}
    if render_type:
        m["render_type"] = render_type
    m["textures"] = {k: f"exile_core:block/{v}" for k, v in textures.items()}
    m["elements"] = elements
    return m


def bench() -> dict:
    legs = [box([x, 0, z], [x + 2, 11, z + 2], {"sides": ("wood", [0, 3, 2, 14]), "down": ("boards", [0, 0, 2, 2])},
                cull_down=True) for x in (1, 13) for z in (1, 13)]
    return model({"top": "chemists_bench_top", "wood": "chemists_bench_wood", "boards": "chemists_bench_boards",
                  "ware": "chemists_bench_ware", "shelf": "works/shelf", "particle": "chemists_bench_wood"}, [
        box([0, 11, 0], [16, 14, 16], {"sides": ("wood", [0, 0, 16, 3]), "up": ("top", None),
                                        "down": ("boards", [0, 0, 16, 16])}),
        *legs,
        box([2, 3, 2], [14, 4, 14], {"sides": ("wood", [2, 1, 14, 2]), "up": ("boards", [2, 2, 14, 14]),
                                      "down": ("boards", [2, 2, 14, 14])}),
        # on the worktop: a mortar and pestle (front-left), a corked flask (back-right)
        box([2, 14, 2], [6, 16, 6], {"sides": ("ware", [0, 0, 4, 2]), "up": ("ware", [0, 2, 4, 6])}),
        box([4, 15, 3], [5, 18, 4], {"sides": ("ware", [4, 0, 5, 3]), "up": ("ware", [4, 3, 5, 4])},
            rot=("z", 22.5, [4.5, 15, 3.5])),
        box([10, 14, 10], [14, 17, 14], {"sides": ("ware", [6, 0, 10, 3]), "up": ("ware", [6, 3, 10, 7])}),
        box([11, 17, 11], [13, 19, 13], {"sides": ("ware", [10, 0, 12, 2]), "up": ("ware", [10, 2, 12, 4])}),
        # the shelf's step behind the bottom board (#1863), as the grid benches': what is kept there is drawn where it
        # stands (WorkshopTableBlockEntity's Shelf), so no jars are baked onto it
        box([2, 4, 8], [14, 6, 14], {"sides": ("wood", [2, 1, 14, 3]), "up": ("shelf", [2, 8, 14, 14])}),  # #2848
    ])


def walls(x0: int, x1: int, y0: int, y1: int, t: int, outer: str, inner: str, top: str) -> list[Element]:
    """Four walls of thickness t round [x0, x1) in x and z: the north and south walls run full length (their ends
    are outside faces), the west and east walls fit between them."""
    def wall(frm: list[float], to: list[float], out_face: str, in_face: str, ends: tuple[str, ...]) -> Element:
        faces: dict[str, Face] = {out_face: (outer, None), in_face: (inner, None), "up": (top, None)}
        for e in ends:
            faces[e] = (outer, None)
        return box(frm, to, faces)
    return [
        wall([x0, y0, x0], [x1, y1, x0 + t], "north", "south", ("west", "east")),
        wall([x0, y0, x1 - t], [x1, y1, x1], "south", "north", ("west", "east")),
        wall([x0, y0, x0 + t], [x0 + t, y1, x1 - t], "west", "east", ()),
        wall([x1 - t, y0, x0 + t], [x1, y1, x1 - t], "east", "west", ()),
    ]


def tub() -> dict:
    tub_walls = walls(1, 15, 0, 10, 1, "side", "inner", "top")
    for w in tub_walls:
        w["faces"]["down"] = {"uv": default_uv(w["from"], w["to"], "down"), "texture": "#top", "cullface": "down"}
    return model({"side": "leaching_tub_side", "inner": "leaching_tub_inner", "top": "leaching_tub_top",
                  "liquor": "leaching_tub_liquor", "particle": "leaching_tub_side"}, [
        *tub_walls,
        box([2, 0, 2], [14, 8, 14], {"up": ("liquor", None), "down": ("top", [2, 2, 14, 14])}, cull_down=True),
        box([7, 1, 0], [9, 3, 1], {"north": ("inner", [0, 0, 2, 2]), "west": ("inner", [2, 0, 3, 2]),
                                   "east": ("inner", [2, 0, 3, 2]), "up": ("inner", [2, 0, 4, 1]),
                                   "down": ("inner", [2, 1, 4, 2])}),
    ])


def roasting_hearth() -> dict:
    return model({"side": "roasting_hearth_side", "front": "roasting_hearth_front", "top": "roasting_hearth_top",
                  "dish": "roasting_hearth_dish", "particle": "roasting_hearth_side"}, [
        box([0, 0, 0], [16, 6, 16], {"north": ("front", None), "south": ("side", None), "west": ("side", None),
                                     "east": ("side", None), "up": ("top", None), "down": ("side", None)},
            cull_down=True),
        *walls(0, 16, 6, 8, 2, "side", "side", "top"),
        box([4, 6, 4], [12, 7, 12], {"sides": ("dish", [4, 1, 12, 2]), "up": ("dish", None)}),
    ])


def retort() -> dict:
    return model({"stand": "retort_stand", "glass": "retort_glass", "copper": "retort_copper",
                  "particle": "retort_glass"}, [
        box([5, 0, 5], [11, 4, 11], {"sides": ("stand", None), "up": ("stand", None), "down": ("stand", None)},
            cull_down=True),
        box([5, 4, 5], [11, 10, 11], {"sides": ("glass", [5, 6, 11, 12]), "up": ("glass", [5, 0, 11, 6])}),
        box([6, 10, 6], [10, 12, 10], {"sides": ("copper", [0, 0, 4, 2]), "up": ("copper", [0, 2, 4, 6])}),
        box([10, 10, 7.5], [14.5, 11, 8.5], {"north": ("copper", [0, 8, 4.5, 9]), "south": ("copper", [0, 8, 4.5, 9]),
                                             "up": ("copper", [0, 8, 4.5, 9]), "down": ("copper", [0, 8, 4.5, 9]),
                                             "east": ("copper", [6, 8, 7, 9])},
            rot=("z", -45, [10, 10.5, 8])),
        box([11, 0, 6], [15, 4, 10], {"sides": ("glass", [0, 6, 4, 10]), "up": ("glass", [0, 10, 4, 14]),
                                      "down": ("glass", [0, 10, 4, 14])}, cull_down=True),
        box([12, 4, 7], [14, 7, 9], {"sides": ("glass", [12, 6, 14, 9]), "up": ("glass", [12, 9, 14, 11])}),
    ], render_type="minecraft:translucent")


def cupel_hearth() -> dict:
    return model({"side": "cupel_hearth_side", "top": "cupel_hearth_top", "cupel": "cupel_hearth_cupel",
                  "particle": "cupel_hearth_side"}, [
        box([1, 0, 1], [15, 6, 15], {"sides": ("side", None), "up": ("top", None), "down": ("side", None)},
            cull_down=True),
        *walls(1, 15, 6, 9, 2, "side", "side", "top"),
        box([6, 6, 6], [10, 7, 10], {"sides": ("cupel", [6, 0, 10, 1]), "up": ("cupel", None)}),
        box([7, 2, 0], [9, 4, 1], {"north": ("cupel", [0, 0, 2, 2]), "west": ("cupel", [2, 0, 3, 2]),
                                   "east": ("cupel", [2, 0, 3, 2]), "up": ("cupel", [2, 0, 4, 1]),
                                   "down": ("cupel", [2, 1, 4, 2])}),
    ])


def models() -> dict[str, dict]:
    return {"chemists_bench": bench(), "leaching_tub": tub(), "roasting_hearth": roasting_hearth(),
            "retort": retort(), "cupel_hearth": cupel_hearth()}


def blockstate(name: str, facing: bool) -> dict:
    m = f"exile_core:block/{name}"
    if not facing:
        return {"variants": {"": {"model": m}}}
    turns = {"north": 0, "east": 90, "south": 180, "west": 270}
    return {"variants": {f"facing={d}": ({"model": m, "y": y} if y else {"model": m}) for d, y in turns.items()}}
