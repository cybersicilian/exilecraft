"""Exile Commons' room rules in Python, for room_census.py: `RoomTypeRules.classify` ported (the types weighed in code)
and the data types read from `room_types.json`. Keep it in step with the Java when either changes (docs/rooms.md).

A room is a dict: volume, furniture {category: n}, hints {type: n}, work [block ids], traits {id: n}, materials
{block path: n}, light, windows, doors, crops. ``classify`` gives [(type, score)] best first.
"""
from __future__ import annotations

import json
from pathlib import Path

CATALOG = json.load(open(Path(__file__).resolve().parents[2]
                         / "mods/exile-commons/src/main/resources/data/exile_commons/exile/room_types.json"))
CATALOG = {k: v for k, v in CATALOG.items() if not k.startswith("_")}
HINT, CAP = 3.0, 4
_ENUM = (Path(__file__).resolve().parents[2]
         / "mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/room/RoomType.java").read_text()
PARENT = {a.lower(): b.lower() for a, b in __import__("re").findall(r"\b([A-Z_]+)\(([A-Z_]+)\)", _ENUM)}
FURNITURE = {
    "bedroom": {"bed": 4, "storage": .5, "wardrobe": 1, "lamp": .5},
    "kitchen": {"stove": 4, "counter": 1, "food_storage": 1.5, "sink": 1.5},
    "tavern": {"seat": .75, "table": 1.5, "barrel": 1.5, "bar": 3},
    "workshop": {"tool_rack": 1.5, "workbench": 2, "anvil": 3},
    "farmhouse": {"composter": 3, "trough": 3, "fodder": .25},
    "storehouse": {"storage": 1, "crate": 1},
    "shop": {"counter": 2, "display": 2.5, "register": 3},
    "study": {"desk": 3, "shelf": 1},
    "shrine": {"altar": 4, "candle": .5},
    "clinic": {"basin": 3, "flask_shelf": 3, "bed": .75},
    "guardhouse": {"weapon_rack": 3, "armor_stand": 2, "bed": .5},
    "town_hall": {"meeting_table": 3, "table": 1.5, "seat": .25, "banner": .5, "trophy": .5, "town_ledger": 10},
    "grave": {"coffin": 3, "headstone": 2, "candle": .5, "lamp": .5},
    "command_post": {"command_post": 6},
    "museum": {"trophy": 2, "fish_mount": 2, "fossil": 2, "photo": 1},
    "tomb": {"coffin": 2.5, "headstone": 1, "candle": .5, "lamp": .5},
    "cell": {"bed": 4, "toilet": 1},
    "market_hall": {"trading_post": 6, "counter": 2, "display": 2.5, "register": 3, "seat": .25, "table": .5},
    "cold_store": {"storage": .5, "food_storage": 1},
    "dining_room": {"table": 2, "seat": .75, "tableware": 1.5},
    "library": {"shelf": 1.25, "seat": .5, "desk": .5},
    "bathroom": {"sink": 3, "toilet": 4, "bath": 3},
    "stable": {"trough": 2, "fodder": .5},
}
TRAITS = {"smithy": {"workroom/smithy": 5}, "joinery": {"workroom/joinery": 5}, "apothecary": {"workroom/apothecary": 5},
          "laboratory": {"workroom/lab": 5}, "weaving_room": {"workroom/textile": 5}, "kitchen": {"workroom/kitchen": 3},
          "study": {"workroom/arcana": 3}, "greenhouse": {"grow_lit": 8}, "clean_room": {"clean": 12},
          "apiary": {"hive": 4}, "cold_store": {"cold_store": 3}, "stable": {"animal": 1.5}}
WORK = {"workshop": {"smeltery": 5, "minecraft:crafter": 3, "create:mechanical_crafter": 4, "create:": 1.5, "tconstruct:": 2},
        "kitchen": {"smoker": 4, "farmersdelight:stove": 4, "farmersdelight:cooking_pot": 3},
        "storehouse": {"exile_core:stockpile": 4, "exile_core:storehouse": 4}, "study": {"lectern": 3},
        "shrine": {"resonance": 3}, "town_hall": {"exile_commons:town_ledger": 10},
        "shop": {"exile_commons:market_stall": 5, "exile_commons:trade_post": 5}, "market_hall": {"exile_commons:market_stall": 5}}
CODE_TYPES = ["bedroom", "kitchen", "tavern", "workshop", "farmhouse", "storehouse", "shop", "study", "shrine", "clinic",
              "guardhouse", "town_hall", "grave", "tomb", "command_post", "market_hall", "museum", "cell", "smithy",
              "joinery", "apothecary", "laboratory", "weaving_room", "greenhouse", "clean_room", "apiary", "cold_store",
              "dining_room", "library", "bathroom", "stable", "mine"]


def n(r, cat):
    return r["furniture"].get(cat, 0)


def t(r, trait):
    return r["traits"].get(trait, 0)


def has_work(r, frag):
    return any(frag in w for w in r["work"])


def shape(r, key):
    return r[key]


def probe_any(r, p):
    return (any(n(r, k) >= v for k, v in p.get("furniture", {}).items())
            or any(has_work(r, w) for w in p.get("work", []))
            or any(t(r, k) >= v for k, v in p.get("traits", {}).items())
            or any(r["materials"].get(k, 0) >= v for k, v in p.get("materials", {}).items())
            or any(shape(r, k) >= v for k, v in p.get("shape", {}).items()))


def catalog_score(typ, r):
    e = CATALOG[typ]
    if not all(probe_any(r, g) for g in e["requires"]):
        return 0.0
    if e.get("forbids") and probe_any(r, e["forbids"]):
        return 0.0
    if any(shape(r, k) > v for k, v in e.get("limits", {}).items()):
        return 0.0
    w = e.get("weights", {})
    s = e.get("bonus", 0)
    s += sum(n(r, k) * v for k, v in w.get("furniture", {}).items())
    s += sum(v for k, v in w.get("work", {}).items() for b in r["work"] if k in b)
    s += sum(min(t(r, k), CAP) * v for k, v in w.get("traits", {}).items())
    return s + r["hints"].get(typ, 0) * HINT


def special(typ, r, s):
    if typ == "mine":
        return 0  # shape traits aren't read from templates
    if typ == "library":
        return s if n(r, "shelf") >= 6 else 0
    if typ == "dining_room":
        return 0 if n(r, "bar") > 0 or n(r, "table") == 0 or n(r, "seat") < 2 else s
    if typ == "greenhouse":
        return s + min(r["crops"], 16) * .25 + 2 if r["crops"] >= 4 and (t(r, "grow_lit") > 0 or r["windows"] >= 8) else 0
    if typ == "stable":
        return s if t(r, "animal") >= 2 else 0
    if typ == "apiary":
        return s if t(r, "hive") > 0 else 0
    if typ == "bathroom":
        return s if n(r, "sink") > 0 else 0
    if typ == "bedroom":
        return s if n(r, "bed") > 0 else 0
    if typ == "study":
        desks = n(r, "desk") + t(r, "workroom/arcana") + sum(1 for b in r["work"] if "lectern" in b)
        cooking = t(r, "workroom/kitchen") > 0 or n(r, "stove") >= desks or any(k in b for b in r["work"] for k in WORK["kitchen"])
        if desks == 0 or cooking or n(r, "shelf") >= max(6, 3 * desks):
            return 0  # walls of shelves round a desk or two are a library
        return max(0, s - 3 * min(n(r, "bed"), 2))
    if typ == "tavern":
        return s if n(r, "bar") + n(r, "barrel") > 0 else 0
    if typ == "workshop":
        fixed = n(r, "workbench") + n(r, "anvil") + n(r, "tool_rack") > 0 or any(k in b for b in r["work"] for k in WORK["workshop"])
        return s if fixed else 0
    if typ == "kitchen":
        return s + n(r, "hearth") * 4 if n(r, "pot") > 0 else s
    if typ in ("smithy", "joinery", "apothecary", "laboratory", "weaving_room", "clean_room", "cold_store"):
        return s if s > 0 and any(t(r, k) > 0 for k in TRAITS[typ]) else 0
    return s


def burial(typ, r, s):
    coffins = n(r, "coffin")
    if coffins == 0 or n(r, "headstone") == 0 or r["light"] < 4:
        return 0
    if typ == "grave":
        return s if coffins == 1 else s * .5
    walls = sum(r["materials"].values())
    stone = sum(v for k, v in r["materials"].items() if "stone" in k or "brick" in k or "deepslate" in k)
    return s + 2 if coffins >= 2 and walls and stone * 2 >= walls else 0


def cell(r, s):
    bars = r["materials"].get("iron_bars", 0)
    door = "iron_door" in r["materials"]
    bed = n(r, "bed") > 0
    if not (bars >= 3 or door and bars >= 1) or not bed and not door or r["volume"] > 40:
        return 0
    return s + (0 if bed else 4) + min(bars, 4) * .75 + (2 if door else 0)


def classify(r):
    scores = []
    for typ in CODE_TYPES:
        if typ == "town_hall" and n(r, "town_ledger") == 0 and not has_work(r, "exile_commons:town_ledger"):
            scores.append((typ, 0.0))
            continue
        if typ == "market_hall" and (n(r, "trading_post") == 0 or r["volume"] < 120):
            scores.append((typ, 0.0))
            continue
        s = sum(n(r, k) * v for k, v in FURNITURE.get(typ, {}).items())
        s += sum(v for k, v in WORK.get(typ, {}).items() for b in r["work"] if k in b)
        s += r["hints"].get(typ, 0) * HINT
        s += sum(min(t(r, k), CAP) * v for k, v in TRAITS.get(typ, {}).items())
        if typ == "farmhouse":
            s += min(r["crops"], 16) * .25
        s = special(typ, r, s)
        if typ == "shrine":
            s += sum(v for k, v in r["materials"].items() if "stained_glass" in k) * .1
        if typ in ("grave", "tomb"):
            s = burial(typ, r, s)
        if typ == "cell":
            s = cell(r, s)
        if typ == "tavern" and n(r, "seat") < 4:
            s *= .5
        scores.append((typ, s))
    scores += [(typ, catalog_score(typ, r)) for typ in CATALOG]
    outranked = {PARENT[typ] for typ, s in scores if PARENT.get(typ) and (s > 0 if typ in CATALOG else s >= 4)}  # a child outranks its parent
    scores = [(typ, 0.0 if typ in outranked else s) for typ, s in scores]
    scores.sort(key=lambda x: -x[1])
    return scores


def confident(ranked):
    top, second = ranked[0][1], ranked[1][1]
    return top >= 4 and top - second >= max(2, top * .25)
