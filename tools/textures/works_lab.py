"""The chemist's lab's appliances as they work (#3558). chemists_lab_models.py keeps the boxes that stand still and
chemists_lab.py draws their faces; here the boxes that move are taken out of them and what the work shows is added:

| Block | Moves |
|---|---|
| leaching_tub | `liquor` drains off through the tap as the charge leaches; `paddle` goes round with a stroke |
| roasting_hearth | `fire` glows round the dish; `rake` draws over the charge |
| retort | `fire` in the brazier's mouth; `charge` boils down in the bulb and `distillate` gathers; `cap` lifts |
| cupel_hearth | `fire` round the cupel; `lead` shrinks in it; `poker` stirs the coals |
| electrolysis_cell | `rods` sink into the bath; `collars` glow while current runs |

The charge and the products lie where workshop/client/ApplianceRenderer seats them, over each block's middle.
"""
from __future__ import annotations

import copy

import chemists_lab_models as lab
from works_foundry import GLOW
from works_kit import Element, Works, box


def drawn(block: str, boxes: list[Element], *more: str) -> tuple[list[Element], dict[str, str]]:
    """The lab's boxes with each face's key made the block's own, and where those faces are drawn."""
    out = copy.deepcopy(boxes)
    for el in out:
        for f in el["faces"].values():
            f["texture"] = f"#{block}_{f['texture'][1:]}"
    keys = {f["texture"][1:] for el in out for f in el["faces"].values()} | {f"{block}_{m}" for m in more}
    return out, {k: f"exile_core:block/{k}" for k in sorted(keys)}


def lit(*at: float, tex: str = "embers", **faces: str) -> Element:
    """A box that shines by itself."""
    return {**box(*at, tex, **faces), "neoforge_data": dict(GLOW)}


def leaching_tub() -> Works:
    walls_and_tap, given = drawn("leaching_tub", lab.tub()["elements"], "liquor")
    still = [el for el in walls_and_tap if el["from"] != [2, 0, 2]]
    still.append(box(2, 0, 2, 14, 1, 14, "leaching_tub_top", omit="north south west east"))
    liquor = [box(2, 7, 2, 14, 8, 14, "leaching_tub_liquor", omit="north south west east down")]
    paddle = [box(11, 4, 7.5, 12, 15, 8.5, "post"), box(10, 4, 7.5, 11, 7, 8.5, "post"), box(12, 4, 7.5, 13, 7, 8.5, "post")]
    return Works(still=still, parts={"liquor": liquor, "paddle": paddle}, particle="leaching_tub_side", given=given)


def roasting_hearth() -> Works:
    still, given = drawn("roasting_hearth", lab.roasting_hearth()["elements"])
    rake = [box(4, 7, 10.5, 7, 8, 11.5, "bar"), box(5, 8, -1, 6, 9, 11.5, "post")]
    return Works(still=still, parts={"fire": [lit(2, 6, 2, 14, 6.75, 14)], "rake": rake}, unshown=("fire",),
                 particle="roasting_hearth_side", given=given)


def retort() -> Works:
    boxes, given = drawn("retort", lab.retort()["elements"])
    cap = [el for el in boxes if el["from"] == [6, 10, 6]]
    still = [el for el in boxes if el not in cap]
    return Works(still=still, parts={"cap": cap, "fire": [lit(7, 1, 4.75, 9, 2, 5.25)],
                                     "charge": [box(5.5, 4, 5.5, 10.5, 7, 10.5, "brine")],
                                     "distillate": [box(11.5, 0.5, 6.5, 14.5, 3.5, 9.5, "roll")]},
                 unshown=("fire", "charge", "distillate"), particle="retort_glass", given=given, layer="minecraft:translucent")


def cupel_hearth() -> Works:
    still, given = drawn("cupel_hearth", lab.cupel_hearth()["elements"])
    poker = [box(11, 9, -1, 12, 10, 12, "bar"), box(11, 7, 11, 12, 9, 12, "bar")]
    return Works(still=still, parts={"fire": [lit(3, 6, 3, 13, 6.75, 13)], "lead": [lit(6.5, 7, 6.5, 9.5, 7.5, 9.5, tex="molten")],
                                     "poker": poker}, unshown=("fire", "lead"), particle="cupel_hearth_side", given=given)


def electrolysis_cell() -> Works:
    def rod(x: float) -> Element:
        side = ("electrolysis_cell_rod", [0, 0, 2, 5])
        return box(x, 10, 7, x + 2, 15, 9, "electrolysis_cell_rod", sides=side)
    case = box(2, 0, 2, 14, 10, 14, "electrolysis_cell_side", up="electrolysis_cell_top")
    collars = [box(x - 0.5, 10, 6.5, x + 2.5, 11, 9.5, "coil", omit="down") for x in (4, 10)]
    return Works(still=[case], parts={"rods": [rod(4), rod(10)], "collars": collars}, particle="electrolysis_cell_side",
                 given={f"electrolysis_cell_{k}": f"exile_core:block/electrolysis_cell_{k}" for k in ("side", "top", "rod")})


def models() -> dict[str, Works]:
    return {f.__name__: f() for f in (leaching_tub, roasting_hearth, retort, cupel_hearth, electrolysis_cell)}
