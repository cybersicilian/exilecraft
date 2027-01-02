#!/usr/bin/env python3
"""The pack's chest and barrel for every crate wood (#3437, docs/plans/graded-storage-and-hearths.md § 2).

    python3 mods/exile-core/tools/gen_pack_chests.py

Ian, 2026-12-12: "Chests should have a model". Every wood with an Exile Core crate gets `<wood>_chest` and
`<wood>_barrel`. Both are drawn in the crate's own boards (the wood's `<wood>_crate` model names its side and top
textures), so no new wood textures are made; their fittings show the grade (StorageGrade, #3436):

    grade 0 Rough       cordage lashing           (exile_core:block/twine)
    grade 1 Plain       wooden pegs and hoops     (the wood's own boards)
    grade 2 Fine        copper corners and hoops  (minecraft:block/copper_block)
    grade 3 Superior    iron bands                (minecraft:block/iron_block)
    grade 4 Masterwork  brass fittings and hasp   (exile_core:block/works/brass)

Writes, under mods/exile-core/src/main/resources: five chest body templates, the lid and item templates, five barrel
templates, the crate's fittings per grade (models/block/crate_fit_g*.json, over each crate's cube in a multipart
blockstate), the same for the basket, hide sack and bound chest (models/block/<store>_fit_g*.json and their
blockstates, #3441); per wood the blockstates, body models (one per grade), the chest's lid (a moving part,
models/block/works/<wood>_chest_lid.json, drawn by part/client CoreWorks), item models, loot tables, recipes (behind the
crate recipe's own neoforge conditions), lang names, and the tags exile_core:pack_chests / pack_barrels (block and
item), c:chests/wooden, c:barrels/wooden, minecraft:mineable/axe, and exile/recipe_skills/pack_storage.json (the
chest and barrel recipes at Construction 5). Idempotent.

3D models (Ian, 2026-12-14: "Nailed crates should have 3D textures; the new chests should; etc."): the crate is
pack_crate (corner posts and rails a pixel proud of sunken boards, a batten over a sunken lid), and each wood's
`<wood>_crate` model is written here over it (gen_crates.py writes the same); the Nailed Crate (find_crate) is that
crate with a brace nailed across each face, its textures redrawn as the crate's framed boards. The chest is a boarded
body between corner posts on a plinth under a stepped, battened lid; the barrel has bellied staves, a chime round a
sunken head and hoops. Per wood, textures/block/store/<wood>_boards.png and _staves.png are drawn in the seven shades
of the wood's own crate textures.
"""
from __future__ import annotations

import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_crates  # noqa: E402  (the crate's textures: its stamps, ramp and drawing)

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(os.path.dirname(HERE), "src/main/resources")
A = os.path.join(RES, "assets/exile_core")
D = os.path.join(RES, "data")
NS = "exile_core"
SKIP = {"ammo", "work", "find"}  # ammo_crate, work_crate and the find crate are not wood crates

FIT = {0: "exile_core:block/twine", 1: None, 2: "minecraft:block/copper_block", 3: "minecraft:block/iron_block",
       4: "exile_core:block/works/brass"}


def write(path: str, data) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(data, indent=2) + "\n" if not isinstance(data, str) else data
    with open(path, "w") as f:
        f.write(text)


def uv(face: str, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    if face in ("north", "south"):
        return [x1, 16 - y2, x2, 16 - y1]
    if face in ("east", "west"):
        return [z1, 16 - y2, z2, 16 - y1]
    return [x1, z1, x2, z2]


def box(f, t, tex, faces=("north", "south", "east", "west", "up", "down"), uvtex=None):
    return {"from": list(f), "to": list(t),
            "faces": {fc: {"uv": uv(fc, f, t), "texture": tex} for fc in faces}}


SIDES = ("north", "south", "east", "west")


def ring(y1, y2, lo, hi, tex):
    """A band round a box from lo to hi on x and z, standing a hair proud of it."""
    return box((lo, y1, lo), (hi, y2, hi), tex, SIDES)


# --- vanilla-faithful boxes: a face's default UV is the one the game would give it, and a face may name its own ---
def vuv(face: str, f, t):
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def vbox(f, t, faces: dict, rotation: dict | None = None) -> dict:
    """faces: face -> texture, or (texture, uv) / (texture, uv, rotation). Faces on the block's bounds cull."""
    out = {}
    bound = {"down": f[1] == 0, "up": t[1] == 16, "north": f[2] == 0, "south": t[2] == 16, "west": f[0] == 0,
             "east": t[0] == 16}
    for face, spec in faces.items():
        tex, uvs, rot = (spec, None, 0) if isinstance(spec, str) else (tuple(spec) + (None, 0))[:3]
        d = {"uv": [min(16, max(0, v)) for v in (uvs or vuv(face, f, t))], "texture": tex}
        if rot:
            d["rotation"] = rot
        if bound[face] and not rotation:
            d["cullface"] = face
        out[face] = d
    el = {"from": list(f), "to": list(t), "faces": out}
    if rotation:
        el["rotation"] = rotation
    return el


ALL = SIDES + ("up", "down")


def every(tex, faces=ALL) -> dict:
    return {fc: tex for fc in faces}


def crate_model() -> list[dict]:
    """The crate (#3436, Ian 2026-12-14: "Nailed crates should have 3D textures"): a frame of corner posts and rails
    standing a pixel proud of the boards, a lid of boards set a pixel down inside the top rails, and its batten across
    it. Every face reads its own pixels of the crate's side and top textures, which are drawn as a framed box of
    boards (gen_crates.py SIDE / TOP), so the paint and the shape agree."""
    els = [vbox((1, 0, 1), (15, 15, 15), {**every("#side", SIDES), "up": "#top", "down": "#top"})]
    for x in (0, 14):  # corner posts
        for z in (0, 14):
            els.append(vbox((x, 0, z), (x + 2, 16, z + 2), {**every("#side", SIDES), "up": "#top", "down": "#top"}))
    for lo, hi in ((0, 1), (15, 16)):  # bottom rails, a pixel deep; their lit top edge is the frame's top row
        els.append(vbox((2, 0, lo), (14, 2, hi), {"north" if lo == 0 else "south": "#side", "up": ("#side", [2, 0, 14, 1]),
                                                  "down": "#top"}))
        els.append(vbox((lo, 0, 2), (hi, 2, 14), {"west" if lo == 0 else "east": "#side", "up": ("#side", [2, 0, 14, 1]),
                                                  "down": "#top"}))
    for lo, hi in ((0, 2), (14, 16)):  # top rails, round the sunken lid
        els.append(vbox((2, 14, lo), (14, 16, hi), {**every("#side", ("north", "south", "down")), "up": "#top"}))
        els.append(vbox((lo, 14, 2), (hi, 16, 14), {**every("#side", ("east", "west", "down")), "up": "#top"}))
    els.append(vbox((2, 15, 7), (14, 16, 9), {"up": "#top", "north": ("#top", [2, 7, 14, 8]),
                                              "south": ("#top", [2, 8, 14, 9])}))  # the batten over the lid
    return els


def pack_crate() -> dict:
    return {"parent": "minecraft:block/block", "textures": {"particle": "#side"}, "elements": crate_model()}


def find_crate() -> dict:
    """The Nailed Crate (a structure's find, loot/find): the crate's frame, a brace nailed corner to corner across each
    face's boards, and iron nail heads on its rails."""
    els = crate_model()
    brace = {"up": "#top", "down": "#top"}
    bu = [0, 7, 16, 9]
    for z0, z1, face, angle in ((0.25, 1, "north", 45), (15, 15.75, "south", -45)):
        els.append(vbox((-0.5, 7, z0), (16.5, 9, z1), {face: ("#top", bu), **brace},
                        {"origin": [8, 8, (z0 + z1) / 2], "axis": "z", "angle": angle}))
    for x0, x1, face, angle in ((0.25, 1, "west", 45), (15, 15.75, "east", -45)):
        els.append(vbox((x0, 7, -0.5), (x1, 9, 16.5), {face: ("#top", [0, 7, 16, 9], 90), "north": "#top", "south": "#top"},
                        {"origin": [(x0 + x1) / 2, 8, 8], "axis": "x", "angle": angle}))
    nail = "#nail"
    for a in (3, 12):
        for y in (1, 14):
            els += [vbox((a, y, -0.5), (a + 1, y + 1, 0), every(nail, ("north", "east", "west", "up", "down"))),
                    vbox((a, y, 16), (a + 1, y + 1, 16.5), every(nail, ("south", "east", "west", "up", "down"))),
                    vbox((-0.5, y, a), (0, y + 1, a + 1), every(nail, ("west", "north", "south", "up", "down"))),
                    vbox((16, y, a), (16.5, y + 1, a + 1), every(nail, ("east", "north", "south", "up", "down")))]
    return {"parent": "minecraft:block/block", "textures": {"particle": "#side", "side": "exile_core:block/find_crate_side",
                                                             "top": "exile_core:block/find_crate_top",
                                                             "nail": "minecraft:block/iron_block"}, "elements": els}


FRAME_COL = [0, 6, 2, 16]  # the side texture's left frame column, its lower ten rows


def chest_body(grade: int) -> dict:
    """The chest's body (Ian 2026-12-14: the new chests should have 3D models), facing north: boards set a pixel in
    between four corner posts on a plinth rail; the lid is its own model (pack_chest_lid), hinged at the back."""
    # Recess the item bed one texel below the rim (ChestLayout).
    els = [vbox((2, 0, 2), (14, 9, 14), every("#boards"))]
    for edge in (2, 13):
        els.append(vbox((3, 9, edge), (13, 10, edge + 1), every("#boards")))
        els.append(vbox((edge, 9, 3), (edge + 1, 10, 13), every("#boards")))
    for x in (1, 13):
        for z in (1, 13):
            els.append(vbox((x, 0, z), (x + 2, 10, z + 2), {**{fc: ("#side", FRAME_COL) for fc in SIDES},
                                                             "up": ("#side", [0, 0, 2, 2]), "down": ("#side", [0, 0, 2, 2])}))
    ledge = ("#side", [3, 0, 13, 1])
    els += [vbox((3, 0, 1), (13, 2, 2), {"north": "#side", "up": ledge, "down": "#side"}),
            vbox((3, 0, 14), (13, 2, 15), {"south": "#side", "up": ledge, "down": "#side"}),
            vbox((1, 0, 3), (2, 2, 13), {"west": "#side", "up": ledge, "down": "#side"}),
            vbox((14, 0, 3), (15, 2, 13), {"east": "#side", "up": ledge, "down": "#side"})]
    fit = "#fit"
    if grade == 0:  # cordage lashed round twice
        els += [ring(3, 4, 0.9, 15.1, fit), ring(7, 8, 0.9, 15.1, fit)]
    elif grade == 1:  # pegged: four pegs in the front boards
        for x in (4, 11):
            for y in (3, 7):
                els.append(vbox((x, y, 1), (x + 1, y + 1, 2), every("#side", ("north", "east", "west", "up", "down"))))
    else:  # metal brackets round each post, top and foot
        for x in (0.75, 12.75):
            for z in (0.75, 12.75):
                for y0, y1 in ((0, 2), (8, 10)):
                    els.append(box((x, y0, z), (x + 2.5, y1, z + 2.5), fit))
        if grade >= 3:  # banded
            els.append(ring(5, 6, 0.9, 15.1, fit))
        if grade == 4:  # a hasp on the front
            els.append(box((7, 5, 1), (9, 10, 2), fit, ("north", "east", "west", "up", "down")))
    return {"parent": "minecraft:block/block", "textures": {"particle": "#side"}, "elements": els}


# the lid: a framed band, a lid of boards stepped in a pixel above it and a batten across; pivots at (8, 10, 15)
LID = [vbox((1, 10, 1), (15, 12, 15), {**{fc: ("#side", [1, 0, 15, 2]) for fc in SIDES}, "down": "#boards",
                                       "up": ("#side", [1, 1, 15, 15])}),
       vbox((2, 12, 2), (14, 13, 14), {**{fc: ("#side", [2, 1, 14, 2]) for fc in SIDES}, "up": "#top"}),
       vbox((2, 13, 7), (14, 14, 9), {"up": "#top", "north": ("#top", [2, 7, 14, 8]), "south": ("#top", [2, 8, 14, 9]),
                                      "east": ("#top", [7, 7, 9, 8]), "west": ("#top", [7, 7, 9, 8])})]


def barrel(grade: int) -> dict:
    """The barrel: staves bellied out a pixel between its two ends, the top's chime standing round a sunken head of
    boards; hoops show the grade."""
    st = "#staves"
    els = [vbox((2, 2, 2), (14, 14, 14), {**every(st, SIDES), "up": st, "down": st}),
           vbox((3, 0, 3), (13, 2, 13), {**every(st, SIDES), "down": "#boards"}),
           vbox((4, 14, 4), (12, 15, 12), {"up": "#boards"}),
           vbox((3, 14, 3), (13, 16, 4), {**every(st, ("north", "south", "east", "west")), "up": st}),
           vbox((3, 14, 12), (13, 16, 13), {**every(st, ("north", "south", "east", "west")), "up": st}),
           vbox((3, 14, 4), (4, 16, 12), {**every(st, ("east", "west")), "up": st}),
           vbox((12, 14, 4), (13, 16, 12), {**every(st, ("east", "west")), "up": st})]
    fit = "#fit" if FIT[grade] else "#boards"
    ys = [(3, 4), (12, 13)] + ([(7.5, 8.5)] if grade >= 3 else [])
    els += [ring(a, b, 1.8, 14.2, fit) for a, b in ys]
    els.append(ring(0.5, 1.5, 2.8, 13.2, fit))  # and one round the foot
    if grade == 4:  # a brass bung plate
        els.append(box((7, 6, 1.5), (9, 9, 2), fit, ("north", "east", "west", "up", "down")))
    return {"parent": "minecraft:block/block", "textures": {"particle": "#staves"}, "elements": els}


def crate_fit(grade: int) -> dict | None:
    """The crate's fittings at a grade, drawn over its own cube model (a multipart blockstate); Plain has none."""
    if not FIT[grade]:
        return None
    fit = "#fit"
    lo, hi = -0.1, 16.1
    if grade == 0:  # cordage lashed round twice
        els = [ring(3, 4, lo, hi, fit), ring(12, 13, lo, hi, fit)]
    else:  # metal corner posts, banded from Superior, two bands at Masterwork
        els = [box((x, 0, z), (x + 1.6, 16, z + 1.6), fit, SIDES + ("up", "down"))
               for x, z in ((lo, lo), (hi - 1.6, lo), (lo, hi - 1.6), (hi - 1.6, hi - 1.6))]
        bands = {3: [(7.5, 8.5)], 4: [(4, 5), (11, 12)]}.get(grade, [])
        els += [ring(a, b, lo, hi, fit) for a, b in bands]
    for el in els:  # the hair proud of the cube stays inside the texture
        for face in el["faces"].values():
            face["uv"] = [min(16, max(0, v)) for v in face["uv"]]
    return {"parent": "minecraft:block/block", "textures": {"particle": FIT[grade], "fit": FIT[grade]}, "elements": els}


def bars(y1, y2, x1, z1, x2, z2, w, tex):
    """Four bars round a box from (x1, z1) to (x2, z2), each w thick and standing w/2 proud of it: a rim or band
    with its own top and underside, so it reads as solid from above."""
    h = w / 2
    lo_x, hi_x, lo_z, hi_z = x1 - h, x2 + h, z1 - h, z2 + h
    els = [box((lo_x, y1, lo_z), (hi_x, y2, lo_z + w), tex), box((lo_x, y1, hi_z - w), (hi_x, y2, hi_z), tex),
           box((lo_x, y1, lo_z + w), (lo_x + w, y2, hi_z - w), tex, ("east", "west", "up", "down")),
           box((hi_x - w, y1, lo_z + w), (hi_x, y2, hi_z - w), tex, ("east", "west", "up", "down"))]
    return els


def clamp(model: dict) -> dict:
    for el in model["elements"]:
        for face in el["faces"].values():
            face["uv"] = [min(16, max(0, v)) for v in face["uv"]]
    return model


TWINE, BRASS = "exile_core:block/twine", "exile_core:block/works/brass"


def basket_fit(grade: int) -> dict | None:
    """The basket's weave at a grade (#3441), over its own model (2..14 across, 9 high): Rough is mended with a
    lashing of cord, Fine has a rolled rim, Superior a foot ring under it too, Masterwork two handles as well."""
    if grade == 1:
        return None
    tex = {"particle": "exile_core:block/basket_side", "fit": "exile_core:block/basket_side"}
    if grade == 0:
        tex = {"particle": TWINE, "fit": TWINE}
        els = bars(4, 5, 2, 2, 14, 14, 0.4, "#fit")
    else:
        els = bars(8, 9.5, 2, 2, 14, 14, 1, "#fit")
        if grade >= 3:
            els += bars(0.02, 1, 2, 2, 14, 14, 0.6, "#fit")  # a hair up, off the basket's own underside
        if grade == 4:  # a looped handle standing over each end of the rim
            for x in (1.5, 13.5):
                els += [box((x, 9.5, 5), (x + 1, 11.5, 6), "#fit"), box((x, 9.5, 10), (x + 1, 11.5, 11), "#fit"),
                        box((x, 11.5, 5), (x + 1, 12.5, 11), "#fit")]
    return clamp({"parent": "minecraft:block/block", "textures": tex, "elements": els})


def sack_fit(grade: int) -> dict | None:
    """The hide sack's sewing at a grade (#3441), over its own model: Rough wears a sewn-on patch, Fine a drawstring
    round its neck, Superior stitched seams down each side too, Masterwork a brass toggle on the string as well."""
    if grade == 1:
        return None
    tex = {"particle": TWINE, "fit": TWINE}
    if grade == 0:
        tex = {"particle": "exile_core:block/hide_sack_inside", "fit": "exile_core:block/hide_sack_inside"}
        els = [box((4, 2, 1.8), (8, 6, 2), "#fit", ("north", "east", "west", "up", "down")),
               box((14, 3, 8), (14.2, 6, 12), "#fit", ("east", "north", "south", "up", "down"))]
    else:
        els = bars(7, 8, 2, 2, 14, 14, 0.4, "#fit")
        if grade >= 3:
            els += [box((7.75, 0, 1.8), (8.25, 7, 2), "#fit", ("north", "east", "west")),
                    box((7.75, 0, 14), (8.25, 7, 14.2), "#fit", ("south", "east", "west")),
                    box((1.8, 0, 7.75), (2, 7, 8.25), "#fit", ("west", "north", "south")),
                    box((14, 0, 7.75), (14.2, 7, 8.25), "#fit", ("east", "north", "south"))]
        if grade == 4:
            tex["toggle"] = BRASS
            els.append(box((7, 6.5, 1.2), (9, 8.5, 1.8), "#toggle", ("north", "east", "west", "up", "down")))
    return clamp({"parent": "minecraft:block/block", "textures": tex, "elements": els})


def bound_chest_fit(grade: int) -> dict | None:
    """The bound chest's binding at a grade (#3441), over its own iron-banded model (body 1..15 by 2..14, 9 high; lid
    to 12.5), facing north: Rough has a band gone and cord lashed in its place, Fine a copper band round the lid,
    Superior iron round lid and body, Masterwork brass round both and brass caps on the lid's corners."""
    if not FIT[grade]:
        return None
    tex = {"particle": FIT[grade], "fit": FIT[grade]}
    if grade == 0:
        els = bars(3.5, 4.5, 1, 2, 15, 14, 0.4, "#fit")
    else:
        els = bars(10, 11, 0.75, 1.75, 15.25, 14.25, 0.4, "#fit")
        if grade >= 3:
            els += bars(3.5, 4.5, 1, 2, 15, 14, 0.4, "#fit")
        if grade == 4:
            for x, z in ((0.6, 1.6), (13.9, 1.6), (0.6, 12.9), (13.9, 12.9)):
                els.append(box((x, 11.5, z), (x + 1.5, 12.7, z + 1.5), "#fit"))
    return clamp({"parent": "minecraft:block/block", "textures": tex, "elements": els})


def small_stores() -> None:
    """The basket, hide sack and bound chest show their grade as the crate does (#3441): a multipart blockstate of the
    store's own model and its grade's fittings (GradedBoxBlock.GRADE; BoundChestBlock keeps its facing)."""
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    for name, fit, faced in (("basket", basket_fit, False), ("hide_sack", sack_fit, False),
                             ("bound_chest", bound_chest_fit, True)):
        grades = []
        for g in range(5):
            model = fit(g)
            if model:
                write(os.path.join(A, f"models/block/{name}_fit_g{g}.json"), model)
                grades.append(g)
        if not faced:
            parts = [{"apply": {"model": f"{NS}:block/{name}"}}]
            parts += [{"when": {"grade": str(g)}, "apply": {"model": f"{NS}:block/{name}_fit_g{g}"}} for g in grades]
        else:
            def turned(model, r):
                return {"model": model, "y": r} if r else {"model": model}
            parts = [{"when": {"facing": f}, "apply": turned(f"{NS}:block/{name}", r)} for f, r in rot.items()]
            parts += [{"when": {"facing": f, "grade": str(g)}, "apply": turned(f"{NS}:block/{name}_fit_g{g}", r)}
                      for g in grades for f, r in rot.items()]
        write(os.path.join(A, f"blockstates/{name}.json"), {"multipart": parts})


def crate_woods() -> list[str]:
    out = []
    for name in sorted(os.listdir(os.path.join(A, "blockstates"))):
        m = re.fullmatch(r"(.+)_crate\.json", name)
        if m and m.group(1) not in SKIP:
            out.append(m.group(1))
    return out


# --- the chest's boards and the barrel's staves, drawn per wood in the crate's own seven shades (gen_crates.KEY) ---
def _boards_art() -> list[str]:
    """Four courses of boards, each a joint row, a lit edge, its face and a shadow row; a butt joint in each course,
    staggered."""
    rows = []
    for butt in (5, 12, 2, 9):
        rows.append("j" * 16)
        for r in ("S", "W", "w"):
            rows.append("".join("j" if x == butt else r for x in range(16)))
    return rows


def _staves_art() -> list[str]:
    """Four upright staves, each a shadowed joint column, a lit edge and two of face."""
    return ["wSWW" * 4] * 16


def texture(ref: str) -> str:
    ns, path = ref.split(":")
    return os.path.join(RES, "assets", ns, "textures", path + ".png")


def ramp_from(*refs: str) -> list[str]:
    """The wood's seven shades, read off its crate's own textures (gen_crates.ramp_of: darkest first)."""
    from PIL import Image
    imgs = [Image.open(texture(r)).convert("RGBA") for r in refs]
    imgs = [im.crop((0, 0, im.width, im.width)) for im in imgs]
    both = Image.new("RGBA", (16 * len(imgs), 16))
    for i, im in enumerate(imgs):
        both.paste(im.resize((16, 16)), (16 * i, 0))
    return gen_crates.ramp_of(both)


def draw_store_textures(wood: str, side: str, top: str) -> tuple[str, str]:
    ramp, seed = ramp_from(side, top), sum(map(ord, wood))
    out = []
    for name, art, salt in (("boards", _boards_art(), 211), ("staves", _staves_art(), 307)):
        ref = f"{NS}:block/store/{wood}_{name}"
        os.makedirs(os.path.dirname(texture(ref)), exist_ok=True)
        with open(texture(ref), "wb") as f:
            f.write(gen_crates.draw(art, ramp, seed + salt))
        out.append(ref)
    return out[0], out[1]


def draw_find_crate() -> None:
    """The Nailed Crate's side and top, redrawn as the crate's framed boards so its 3D frame lands on frame pixels:
    in its own weathered greys (the ramp of the textures it had), its batten doubling as the braces' wood."""
    side, top = f"{NS}:block/find_crate_side", f"{NS}:block/find_crate_top"
    ramp, seed = ramp_from(side, top), sum(map(ord, "find_crate"))
    for ref, art, salt in ((side, gen_crates.SIDE, 0), (top, gen_crates.TOP, 101)):
        data = gen_crates.draw(art, ramp, seed + salt)
        with open(texture(ref), "wb") as f:
            f.write(data)


def main() -> None:
    lang_path = os.path.join(A, "lang/en_us.json")
    lang = json.load(open(lang_path))
    for g in range(5):
        write(os.path.join(A, f"models/block/pack_chest_g{g}.json"), chest_body(g))
        write(os.path.join(A, f"models/block/pack_barrel_g{g}.json"), barrel(g))
    write(os.path.join(A, "models/block/pack_chest_lid.json"),
          {"parent": "minecraft:block/block", "textures": {"particle": "#side"}, "elements": LID})
    item = chest_body(1)
    item["elements"] = item["elements"] + LID
    write(os.path.join(A, "models/block/pack_chest_item.json"), item)

    for g in range(5):
        fit = crate_fit(g)
        if fit:
            write(os.path.join(A, f"models/block/crate_fit_g{g}.json"), fit)

    small_stores()

    write(os.path.join(A, "models/block/pack_crate.json"), pack_crate())
    write(os.path.join(A, "models/block/find_crate.json"), find_crate())
    draw_find_crate()

    woods = crate_woods()
    tags = {"chest": [], "barrel": []}
    skilled = []  # recipes that ask Construction 5 (exile/recipe_skills/pack_storage.json): rougher below it
    new_lang = {}
    for w in woods:
        crate = json.load(open(os.path.join(A, f"models/block/{w}_crate.json")))
        side, top = crate["textures"]["side"], crate["textures"]["top"]
        # the crate's own model: the framed 3D crate (pack_crate) in its wood's side and top
        write(os.path.join(A, f"models/block/{w}_crate.json"),
              {"parent": f"{NS}:block/pack_crate", "textures": {"side": side, "top": top}})
        boards, staves = draw_store_textures(w, side, top)
        recipe_path = os.path.join(D, NS, "recipe", f"{w}_crate.json")
        crate_recipe = json.load(open(recipe_path)) if os.path.exists(recipe_path) else None
        # the crate's grade shows on it (#3436): its own cube, and the grade's fittings over it
        parts = [{"apply": {"model": f"{NS}:block/{w}_crate"}}]
        parts += [{"when": {"grade": str(g)}, "apply": {"model": f"{NS}:block/crate_fit_g{g}"}} for g in range(5) if FIT[g]]
        write(os.path.join(A, f"blockstates/{w}_crate.json"), {"multipart": parts})
        for kind in ("chest", "barrel"):
            block = f"{w}_{kind}"
            tags[kind].append(f"{NS}:{block}")
            for g in range(5):
                tex = {"side": side, "top": top, "boards": boards}
                if kind == "barrel":
                    tex = {"boards": boards, "staves": staves}
                if FIT[g]:
                    tex["fit"] = FIT[g]
                write(os.path.join(A, f"models/block/{block}_g{g}.json"),
                      {"parent": f"{NS}:block/pack_{kind}_g{g}", "textures": tex})
            if kind == "chest":
                write(os.path.join(A, f"models/block/works/{block}_lid.json"),
                      {"parent": f"{NS}:block/pack_chest_lid", "textures": {"side": side, "top": top, "boards": boards}})
                write(os.path.join(A, f"models/item/{block}.json"),
                      {"parent": f"{NS}:block/pack_chest_item",
                       "textures": {"side": side, "top": top, "boards": boards}})
                rot = {"north": 0, "east": 90, "south": 180, "west": 270}
                variants = {f"facing={f},grade={g}": ({"model": f"{NS}:block/{block}_g{g}", "y": r} if r else
                                                      {"model": f"{NS}:block/{block}_g{g}"})
                            for f, r in rot.items() for g in range(5)}
            else:
                write(os.path.join(A, f"models/item/{block}.json"), {"parent": f"{NS}:block/{block}_g1"})
                variants = {f"grade={g}": {"model": f"{NS}:block/{block}_g{g}"} for g in range(5)}
            write(os.path.join(A, f"blockstates/{block}.json"), {"variants": variants})
            write(os.path.join(D, NS, "loot_table/blocks", f"{block}.json"), {
                "type": "minecraft:block",
                "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{block}"}],
                           "conditions": [{"condition": "minecraft:survives_explosion"}]}],
                "random_sequence": f"{NS}:blocks/{block}"})
            if crate_recipe:
                planks = crate_recipe["key"]["P"]
                r = {}
                if "neoforge:conditions" in crate_recipe:
                    r["neoforge:conditions"] = crate_recipe["neoforge:conditions"]
                pattern = ["PIP", "P P", "PPP"] if kind == "chest" else ["PIP", "P P", "PIP"]
                r.update({"type": "minecraft:crafting_shaped", "category": "misc", "group": f"{NS}:{kind}",
                          "pattern": pattern, "key": {"P": planks, "I": {"tag": "c:rods/copper"}},
                          "result": {"id": f"{NS}:{block}", "count": 1}})
                write(os.path.join(D, NS, "recipe", f"{block}.json"), r)
                skilled.append(f"{NS}:{block}")
            crate_name = lang.get(f"block.{NS}.{w}_crate")
            if crate_name:
                new_lang[f"block.{NS}.{block}"] = re.sub(r"Crate$", kind.capitalize(), crate_name)

    for kind, ids in tags.items():
        for reg in ("block", "item"):
            write(os.path.join(D, NS, f"tags/{reg}/pack_{kind}s.json"), {"replace": False, "values": ids})
            write(os.path.join(D, "c", f"tags/{reg}/{kind}s/wooden.json"),
                  {"replace": False, "values": [f"#{NS}:pack_{kind}s"]})
            write(os.path.join(D, "c", f"tags/{reg}/{kind}s.json"),
                  {"replace": False, "values": [f"#c:{kind}s/wooden"]})

    write(os.path.join(D, NS, "exile/recipe_skills/pack_storage.json"), {
        "_note": "Chests and barrels train Construction. Below the practice rating the container comes out one grade rougher, down to Rough (StorageGrade.made, #3436). Their grade otherwise comes from the bench's ladder (exile/station_ladders/joinery.json). "
                 "Written by mods/exile-core/tools/gen_pack_chests.py.",
        "skill": "construction", "level": 5, "recipes": sorted(skilled)})

    axe_path = os.path.join(D, "minecraft/tags/block/mineable/axe.json")
    axe = json.load(open(axe_path))
    for ref in ("#exile_core:pack_chests", "#exile_core:pack_barrels"):
        if ref not in axe["values"]:
            axe["values"].append(ref)
    write(axe_path, axe)

    # lang: add the names after the crates', keeping the file's order and two-space layout
    # only when a name is missing: a rewrite would also fold the file's duplicate keys, which is not this tool's call
    missing = {k: v for k, v in new_lang.items() if k not in lang}
    if missing:
        lang.update(missing)
        write(lang_path, json.dumps(lang, indent=2, ensure_ascii=False) + "\n")
    print(f"{len(woods)} woods: {len(woods) * 2} blocks")


if __name__ == "__main__":
    main()
