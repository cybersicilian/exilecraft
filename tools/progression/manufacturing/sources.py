"""Acquisition outside RecipeManager. Keep the provider and original resource in the route export."""
from __future__ import annotations

from collections import Counter
import json
from pathlib import Path
import tomllib

from repo_paths import REPO
from .checks import alive
from .commerce import DATA
from .conservation import CLAY
from .families import family_of
from .inventory import Route

FIRING = {"exile_core:unfired_bowl": ("minecraft:bowl", 1),
          "exile_core:unfired_bricks": ("minecraft:brick", 4),
          "exile_core:unfired_flower_pot": ("minecraft:flower_pot", 1)}
ROOMS = {"kiln_house": ("pots", {"clay": 3, "fuel": 1}),
         "tannery": ("straps", {"raw_hide": 1 / 3}),
         "scriptorium": ("books", {"paper": 3, "cloth": 1})}


def files(root, folder):
    for p in sorted(root.glob("mods/*/src/main/resources/data/*/exile/" + folder + "/**/*.json")):
        yield p, json.loads(p.read_text())


def controlled(economy, root=Path(REPO)):
    """Identify direct prices on secondary counters whose stacks must go through the common resale bound."""
    prices = {item: good for good, members in economy.items.items() for item in members}
    for folder in ("townsfolk", "profession_wares"):
        for file, source in files(root, folder):
            for field in ("wares", "buys"):
                for row in source.get(field, []):
                    item = row.get("item")
                    if item in prices:
                        yield file, field, prices[item], row


def market_sources(economy, root=Path(REPO)):
    issues, stats = [], Counter()
    for file, field, good, row in controlled(economy, root):
        stats["direct commodity listings"] += 1
        if row.get("copper", 0) < 1 or not 1 <= row.get("count", 1) <= 64 or row.get("per_day", 1) < 1:
            issues.append(f"{file.stem} {field} {good} invalid quota, price or count")
    rooms = json.loads((root / DATA / "exile/room_types.json").read_text())
    for name, (good, bill) in ROOMS.items():
        found = False
        for row in rooms[name]["unlocks"]:
            if row.get("does") != "make" or row.get("good") != good:
                continue
            parts = row.get("from", {})
            if row.get("amount", 0) > 0 and all(parts.get(k, 0) >= n for k, n in bill.items()):
                found = True
        if not found:
            issues.append(f"{name} needs a paid {good} route from {bill}")
        stats["room recipes"] += 1
    config = tomllib.loads((root / "pack/config/twilightforest-common.toml").read_text())
    if not config.get("Uncrafting Table", {}).get("disableUncraftingTable"):
        issues.append("Uncrafting would return a different bill from the paid hand or powered recipe")
    return issues, stats


def supplement(inv, economy, root=Path(REPO)):
    problems, stats = [], Counter()
    fired, formed = {}, {}

    def register(key, item, count, station, stage, inputs, source):
        if not isinstance(item, str) or not alive(inv.pack, item):
            return
        raw = {"type": "exile_core:" + station, "ingredients": inputs,
               "result": {"id": item, "count": count}, "source": source}
        r = Route(key, item, raw, stage, False, False)
        inv.after[item].append(r)
        family = family_of(item)
        if family:
            inv.rows[family].append(r)
        stats[station] += 1

    for file, row in files(root, "clay_forming"):
        item, count = row["result"], row.get("count", 1)
        n = sum(line.count("#") for layer in row["layers"] for line in layer)
        formed[item] = n / count
        register(file.stem, item, count, "clay_forming", "bench",
                 [{"tag": "exile_core:pottery/clay"}] * ((n + 15) // 16), row)
    for file, source in files(root, "kiln_firing"):
        for i, entry in enumerate(source["entries"]):
            part = entry["input"]
            slot = {"tag": part[1:]} if part.startswith("#") else {"item": part}
            item, count = entry["result"], entry.get("count", 1)
            if part in FIRING:
                fired[part] = (item, count)
                if entry.get("ticks", 16000) <= 0:
                    problems.append(f"{part} no firing time")
            register(f"{file.stem}/{i}", item, count, "kiln_firing", "heat", [slot], entry)
    for part, expected in FIRING.items():
        if formed.get(part) != CLAY[part]:
            problems.append(f"{part} clay budget differs from hand forming {formed.get(part)}")
        if fired.get(part) != expected:
            problems.append(f"{part} should fire to {expected}")
    for file, source in files(root, "workshop_recipes"):
        for key, row in source.items():
            if key.startswith("_") or not isinstance(row, dict):
                continue
            result = row.get("result", {})
            if isinstance(result, dict):
                register(key, result.get("item"), result.get("count", 1), "workshop", "bench",
                         row.get("ingredients", []), row)
    for file, source in files(root, "handwork"):
        for key, row in source.items():
            if key.startswith("_") or not isinstance(row, dict) or "output" not in row:
                continue
            result = row["output"]
            register(key, result.get("id"), result.get("count", 1), "handwork", "bench",
                     [row["input"], {"tag": row["tool"]}], row)
    inv.recovery_rows = []
    for station in ("crucible_melting", "mould_casting"):
        for file, source in files(root, station):
            for i, entry in enumerate(source["entries"]):
                v = entry["fluid"]
                stock = {"tag": v[1:]} if v.startswith("#") else {"fluid": v}
                stock["amount"] = entry["amount"]
                if station == "mould_casting":
                    row = {"type": "tconstruct:casting_table", "fluid": stock, "result": entry["result"]}
                else:
                    item = entry["input"]
                    slot = {"tag": item[1:]} if item.startswith("#") else {"item": item}
                    row = {"type": "tconstruct:melting", "ingredient": slot, "result": stock}
                inv.recovery_rows.append((f"{station}/{file.stem}/{i}", row))
                stats[station] += 1
    for good, order in economy.orders.items():
        if "make" in order and not order["make"].get("gather"):
            item = economy.items[good][0]
            if not inv.after.get(item):
                problems.append(f"{good} has no player production route to {item}")
    return problems, stats
