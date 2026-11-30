"""Tiered compressed bulk blocks: everything but the Java registration, from Exile Core's one table.

The table (mods/exile-core/src/main/resources/exile_core/compressed_blocks.json) lists the materials and the tier
count; Core's CompressionRegistry registers the blocks from the same file. Pure: `plan(table)` returns what to write
(paths relative to the mod's resource root -> JSON), the pairs for the audit, the recipes, the English names, the tag
values and the ledger rows. compress.py writes or checks them.
"""
from __future__ import annotations

from dataclasses import dataclass, field

from compression import Pair, pack_recipe, unpack_recipe

NS = "exile_core"
PARENT = f"{NS}:block/compressed"
ITEM_TAG = f"{NS}:compressed_blocks"
MECHANIC = f"mechanic:{NS}:storage_pairs"


@dataclass
class Plan:
    files: dict = field(default_factory=dict)      # resource path -> json
    recipes: dict = field(default_factory=dict)    # recipe id -> json
    pairs: list = field(default_factory=list)
    names: dict = field(default_factory=dict)      # lang key -> English
    mineable: dict = field(default_factory=dict)   # tool -> block ids
    ids: list = field(default_factory=list)
    rows: list = field(default_factory=list)


def block_id(material: str, tier: int) -> str:
    return f"compressed_{material}_{tier}"


def parent_model() -> dict:
    """A cube of the base texture with the tier's overlay drawn over it (same faces; cutout keeps its holes)."""
    face = lambda tex, d: {"texture": tex, "cullface": d}  # noqa: E731
    sides = ("north", "south", "east", "west")
    base = {d: face("#side", d) for d in sides} | {d: face("#end", d) for d in ("up", "down")}
    over = {d: face("#overlay", d) for d in sides + ("up", "down")}
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"particle": "#side"},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": base},
                         {"from": [0, 0, 0], "to": [16, 16, 16], "faces": over}]}


def loot(bid: str) -> dict:
    return {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/{bid}", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]}


def row(item: str, name: str, act: int, gate: str, notes: str, kind: str = "block", station: str = "") -> dict:
    return dict(mod=NS, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill="",
                level="", change="keep", mechanism="none", replaced_by="", notes=notes)


def plan(table: dict) -> Plan:
    out = Plan()
    tiers, act = int(table["tiers"]), int(table["act"])
    assert len(table["names"]) == tiers and len(table["overlays"]) == tiers, "one name and one overlay per tier"
    out.files[f"assets/{NS}/models/block/compressed.json"] = parent_model()
    out.rows.append(row(MECHANIC, "Storage forms pack and unpack", 0,
                        "Any grid: packing takes the grid its shape needs, unpacking works in your own",
                        "tools/compression (docs/compression.md): every storage pair (nugget, ingot, block, gem, raw "
                        "block, bales) packs and unpacks at one ratio with #c: inputs, so Create's press, the "
                        "compacting drawer and MEGA's compression card agree", kind="mechanic"))
    for m in table["materials"]:
        side = m.get("side", m["base"].replace(":", ":block/"))
        end = m.get("end", side)
        below = m["base"]
        for t in range(1, tiers + 1):
            bid = block_id(m["id"], t)
            full = f"{NS}:{bid}"
            out.ids.append(full)
            out.files[f"assets/{NS}/blockstates/{bid}.json"] = {"variants": {"": {"model": f"{NS}:block/{bid}"}}}
            out.files[f"assets/{NS}/models/block/{bid}.json"] = {
                "parent": PARENT, "render_type": "minecraft:cutout", "textures": {"side": side, "end": end, "overlay": table["overlays"][t - 1]}}
            out.files[f"assets/{NS}/models/item/{bid}.json"] = {"parent": f"{NS}:block/{bid}"}
            out.files[f"data/{NS}/loot_table/blocks/{bid}.json"] = loot(bid)
            out.recipes[f"{NS}:compressed/{bid}"] = pack_recipe(below, full, 9)
            out.recipes[f"{NS}:compressed/{bid}_unpack"] = unpack_recipe(full, below, 9)
            out.pairs.append(Pair(below, full, 9, "bulk"))
            name = f"{table['names'][t - 1]} {m['name']}"
            out.names[f"block.{NS}.{bid}"] = name
            out.mineable.setdefault(m["tool"], []).append(full)
            count = 9 ** t
            out.rows.append(row(full, name, act, f"Nine {'of the tier below' if t > 1 else m['name']} in a 3x3 "
                                f"(the stump's ring 3 cells), from Act {act}",
                                f"Bulk storage (docs/compression.md): {count} {m['name']}; unpacks to nine",
                                station=f"{NS}:crafting_stump"))
            below = full
    for rid, j in out.recipes.items():
        out.files[f"data/{NS}/recipe/{rid.split(':', 1)[1]}.json"] = j
    out.files[f"data/{NS}/tags/item/compressed_blocks.json"] = {"replace": False, "values": list(out.ids)}
    return out
