#!/usr/bin/env python3
"""Exercise household bills against the effective pack. Gathering and machine operation are play checks."""
from collections import Counter
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/multiblocks"))
from check_frame_sources import read_world, require
import frame_stock

CORE = "exile_core:"
STUMP = CORE + "crafting_stump"
FRAME, PEG, HINGE, PANEL = (CORE + x for x in ("wooden_frame", "wooden_peg", "rope_hinge", "woven_panel"))
FIBRE, CORD = "exile_tinkers:plant_fibre", "exile_tinkers:cordage"
STICK = "minecraft:stick"
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core"


def check(pack):
    # One clear path in a fresh game, then one with a fitted stump. Tools and
    # harvesting are boundaries. Prove every occupied cell accepts the sample.
    cut = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile/knapping/wooden_peg.json"
    pegs = json.loads(cut.read_text())
    require(pegs["result"] == PEG and pegs["plain_count"] == 4 and "wood" in pegs["media"], "carving yield")
    sources = frame_stock.all_directions(frame_stock.sources())
    available = {STICK, PEG, FIBRE, "exile_wilderness:withy", "minecraft:oak_planks", "minecraft:oak_log",
                 "minecraft:bone", "minecraft:charcoal"}
    uses = Counter()

    def build(item, *required, size=2):
        rid = sources[item]["recipe"]
        where, cells, side, count, _ = pack.inspect(item, rid)
        require(where == STUMP and side == size and count == 1, f"{rid} at {where}, size {side}, yield {count}")
        for options in cells:
            require(available & options, f"{rid} needs unavailable {sorted(options)[:5]}")
        for part in required:
            require({part} in cells, f"{rid} must use {part}")
        uses.update(set(required))
        available.add(item)

    build(CORD, FIBRE)
    build(FRAME, STICK, CORD)
    build(PANEL, FIBRE, "exile_wilderness:withy")
    build(HINGE, PEG, CORD)
    build(CORE + "prep_table", FRAME)
    build(CORE + "larder", FRAME)
    build(CORE + "fish_pot", FRAME, PANEL)
    build(CORE + "box_trap", FRAME, HINGE, PEG)
    build(CORE + "work_crate", HINGE, "minecraft:charcoal")
    available.update("minecraft:" + x for x in ("leather", "bucket", "stone_bricks", "clay_ball", "oak_slab", "bowl"))
    for name, parts in {
        "well": [FRAME, "minecraft:bucket"], "rain_cistern": [PANEL, "minecraft:clay_ball"],
        "parts_pouch": [PANEL, PEG, "minecraft:leather"], "cooks_table": [FRAME, PEG, "minecraft:bowl"],
        "rocker_box": [PANEL, PEG], "weapon_rack": [FRAME, PEG], "armour_rack": [FRAME, PEG],
        "brew_shelf": [FRAME, PEG], "arrow_rack": [FRAME, PANEL], "storehouse_rack": [FRAME, PEG]
    }.items():
        build(CORE + name, *parts, size=3)
    for part in (FRAME, PEG, HINGE, PANEL):
        require(uses[part] >= 2, f"{part} needs a second use beyond shelter")

    pocket = pack.tags.items("exile_core:small_items")
    require({PEG, HINGE} <= pocket and not {FRAME, PANEL, CORE + "parts_pouch"} & pocket,
            "pouch should accept small fittings only")

    # Keep the first options independent of the household parts.
    for name in ("basket", "hide_sack", "bow_drill", "dew_cairn", "campfire_by_hand"):
        rid = CORE + name
        row = pack.raw[rid]
        _, cells, side, _, _ = pack.inspect(row["result"]["id"], rid)
        require(all(opts - {FRAME, PEG, HINGE, PANEL} for opts in cells), f"{rid} depends on shelter")
        require(side <= 2 or name == "dew_cairn", f"{rid} needs an inlay")

    family = CORE + "metal_family/lantern/"
    lamps = {rid: row["result"]["id"] for rid, row in pack.raw.items() if rid.startswith(family)}
    require(len(lamps) == 10 and lamps[family + "copper"] == CORE + "copper_lantern", "metal lantern set")
    lamps.update({k: k for k in ("minecraft:lantern", "minecraft:soul_lantern")})
    for rid, item in lamps.items():
        _, cells, _, _, _ = pack.inspect(item, rid)
        torch = "minecraft:soul_torch" if rid == "minecraft:soul_lantern" else "minecraft:torch"
        require({torch} in cells and len(cells) == 9, f"{rid} flame")
        for pane in ("exile_wilderness:crude_glass_pane", "minecraft:glass_pane"):
            require(sum(pane in opts for opts in cells) == 2, f"{rid} glazing with {pane}")

    saw = pack.raw[CORE + "joinery/pegs"]
    require(saw["type"] == "create:cutting" and saw["ingredients"] == [{"tag": "c:rods/wooden"}]
            and saw["results"] == [{"id": PEG, "count": 4}], "saw shortcut")
    sticks = pack.cell(saw["ingredients"][0])
    require({STICK, "aether:skyroot_stick", "immersiveengineering:stick_treated"} <= sticks, "saw stock")
    jig = pack.raw[CORE + "joinery/frames"]
    require(jig["type"] == "create:mechanical_crafting" and jig["result"] == {"id": FRAME, "count": 2},
            "frame batch")
    inputs = [pack.cell(jig["key"][k]) for line in jig["pattern"] for k in line if k != " "]
    require(len(inputs) == 6 and sum(STICK in opts for opts in inputs) == 4
            and sum(CORD in opts for opts in inputs) == 2, "frame jig stock")
    loom = json.loads((DATA / "exile/multiblocks/power_loom.json").read_text())
    weaves = loom["properties"]["power_loom"]["weaves"]
    require(weaves[FIBRE] == {"in": 3, "out": PANEL, "count": 1} and "minecraft:string" in weaves
            and "farmersdelight:straw" in weaves, "loom outputs")
    print(f"15 household bills, 5 early alternatives, {len(lamps)} lights, saw, crafter and loom OK")


if __name__ == "__main__":
    check(read_world())
