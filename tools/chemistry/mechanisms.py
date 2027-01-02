"""Common retained material across alternate machine and hand routes."""
from collections import defaultdict
from functools import reduce
import json
from operator import and_

from capture_mechanisms import PARTS, SOURCE
from ordinary import retained
from storage_stock import TAGS as STORAGE

TAGS = {
    "c:plates/gold": ["create:golden_sheet"],
    "c:barrels/wooden": ["minecraft:barrel"], "c:dusts/redstone": ["minecraft:redstone"],
    "c:gems/quartz": ["minecraft:quartz"], "c:glass_panes": ["minecraft:glass_pane"],
    "c:ingots/brass": ["create:brass_ingot"], "c:nuggets/copper": ["create:copper_nugget"],
    "c:nuggets/iron": ["minecraft:iron_nugget"], "c:nuggets/zinc": ["create:zinc_nugget"],
    "c:screws": ["exile_core:" + m + "_screw" for m in ("brass", "bronze", "cobalt", "duratium", "steel")],
    "c:stones": ["minecraft:" + k for k in ("stone", "andesite", "granite", "diorite")],
    "c:stripped_logs": ["minecraft:stripped_oak_log"], "c:stripped_woods": ["minecraft:stripped_oak_wood"],
    "c:wires/copper": ["createaddition:copper_wire"], "minecraft:planks": ["minecraft:oak_planks"],
    "minecraft:wooden_slabs": ["minecraft:oak_slab"], "minecraft:wool": STORAGE["minecraft:wool"],
    **{"c:ingots/" + k: ["minecraft:" + k + "_ingot"] for k in ("copper", "gold", "iron")},
    **{"c:plates/" + k: ["create:" + k + "_sheet"] for k in ("brass", "iron", "copper")},
}


def extend(bills):
    routes = defaultdict(list)
    for name, row in json.loads(SOURCE.read_text()).items():
        if row["type"] == "create:sequenced_assembly":
            continue
        if row["type"] == "create:mechanical_crafting":
            row["type"] = "minecraft:crafting_shaped"
            row.pop("accept_mirrored", None)
        elif "results" in row:
            result, = row["results"]
            row = {"type": "minecraft:crafting_shapeless", "ingredients": row["ingredients"], "result": result}
        key = row["result"]["id"]
        # Reverse packing and filter clearing are checked after forward derivation.
        if name.endswith(("/andesite_alloy_from_block.json", "/filter_clear.json")):
            continue
        routes[key].append(row)
    while routes:
        before = len(routes)
        for key, rows in list(routes.items()):
            alternatives = [retained(row, TAGS, bills) for row in rows]
            if None in alternatives:
                continue
            value = reduce(and_, alternatives)
            if not value or key in bills:
                raise ValueError("conflicting mechanism " + key)
            bills[key] = dict(value)
            del routes[key]
        if before == len(routes):
            raise ValueError("unpriced mechanisms " + str(sorted(routes)))
    # Both routes install a cog first. Their gold and brass substrates
    # have no common metal. The screwed route yields two from one cog.
    from timber import batch
    bills["create:incomplete_precision_mechanism"] = bills["create:cogwheel"].copy()
    bills["create:precision_mechanism"] = batch({"create:cogwheel": 1}, 2, bills)
    if any(not bills.get("create:" + name) for name in PARTS):
        raise ValueError("incomplete mechanism sources")
