"""Use the same inlays on held assemblies and placed blocks without changing the moving parts.

Each row targets the exposed plane of a particular box. Keep the existing UV unless the mark
sits on a smaller patch of the sheet. Check the original role so a reorder cannot quietly paint
a gear or the contents of a vessel instead. The tiles themselves live in station_tiles.txt.
"""
from __future__ import annotations

from copy import deepcopy
from typing import NamedTuple

ROOT = "exile_core:block/stations/"
WALLS = "north south east west"


class Mark(NamedTuple):
    sheet: str
    role: str
    boxes: tuple[int, ...]
    directions: str = "up"
    crop: tuple[int, int, int, int] | None = None


MARKS = {
    "cellar_counter": (Mark("counter_oak", "board", (6, 7), "up", (0, 1, 16, 8)),),
    "market_stall": (Mark("stall_sacking", "timber", (0,), "north south", (0, 2, 16, 16)),),
    "shop_counter": (Mark("shop_inlay", "walnut_panel", (0,), "north south", (0, 2, 16, 16)),),
    "town_ledger": (Mark("vessel_log", "book", (13,), "up", (14, 13, 2, 3)),),
    "trade_post": (Mark("post_tariff", "board", (5,)),),
    "armour_rack": (Mark("rack_join", "linen", (4, 5), "north south", (4, 5, 12, 13)),),
    "arrow_turret": (Mark("fly_belt", "timber", (15,)),),
    "barbed_coping": (Mark("barb_slots", "stone", (0,), "north south up"),),
    "bound_chest": (Mark("chest_escutcheon", "timber", (0,), "north south", (1, 6, 15, 16)),),
    "coin_turret": (Mark("mint_ring", "copper", (15,)),),
    "cooks_table": (Mark("knead_board", "board", (10,)),),
    "crank_sawmill": (Mark("saw_throat", "board", (8,)),),
    "crank_stamp_mill": (Mark("die_mortar", "mortar", (0,), "up", (1, 2, 15, 14)),),
    "drawing_bench": (Mark("draw_groove", "board", (6,)),),
    "ingot_mould": (Mark("ingot_channels", "mould_rim", (2, 5, 20)),
                    Mark("ingot_channels", "mould_rim", (2,), "north", (2, 1, 14, 5))),
    "landfill": (Mark("pit_strata", "earth_wall", (0, 1), "north south"),),
    "listening_drum": (Mark("sound_box", "timber", (4,), "north south", (3, 7, 13, 14)),),
    "munitions_rack": (Mark("rack_brace", "post", (0, 1), "up", (0, 9, 16, 14)),
                       Mark("rack_brace", "post", (0, 1), "north south", (0, 5, 16, 7))),
    "musket_turret": (Mark("powder_belt", "timber", (15,)),),
    "pick_head_mould": (Mark("pick_channels", "mould_rim", (2, 5, 36)),
                        Mark("pick_channels", "mould_rim", (2,), "north", (2, 1, 14, 5))),
    "rocker_box": (Mark("sluice_ribs", "board", (0, 1), "up", (2, 6, 14, 10)),),
    "rod_holder": (Mark("sink_spool", "post", (0,), WALLS, (6, 4, 10, 16)),),
    "sawhorse": (Mark("saw_rule", "board", (12,)),),
    "spalling_stone": (Mark("spall_scars", "split", (1,)),),
    "spinning_wheel": (Mark("wool_turn", "timber", (0,)),),
    "storage_jar": (Mark("grain_jar", "clay", (0,), WALLS, (3, 5, 13, 16)),),
    "work_crate": (Mark("case_cord", "timber", (0,), "north south up"),),
    "toilet": (Mark("cistern_ware", "clay", (5,), "north south", (2, 2, 14, 14)),
               Mark("cistern_ware", "clay", (1,), WALLS, (2, 2, 14, 7))),
    "toll_post": (Mark("coin_post", "post", (1,), WALLS),),
}
VARIANTS = {"rod_holder_set": "rod_holder", "toll_post_open": "toll_post"}


def apply_surface(name: str, model: dict) -> dict:
    """Return a decorated copy. The constructors share their source faces with the animation kit."""
    marks = MARKS.get(VARIANTS.get(name, name))
    if marks is None:
        return model
    result = deepcopy(model)
    for mark in marks:
        result["textures"][mark.sheet] = ROOT + mark.sheet
        for i in mark.boxes:
            for direction in mark.directions.split():
                face = result["elements"][i]["faces"][direction]
                if face["texture"] != "#" + mark.role:
                    raise ValueError(f"{name} box {i} {direction} needs {mark.role}, found {face}")
                face["texture"] = "#" + mark.sheet
                if mark.crop:
                    face["uv"] = list(mark.crop)
    return result
