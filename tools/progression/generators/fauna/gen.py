#!/usr/bin/env python3
"""Writes the fauna family's files from species.py. Run from the repo root: python3 tools/progression/generators/fauna/gen.py

- docs/progression/ledger/fauna.csv: one row per mob and per item that needs one
- datapacks/exile-progression/data/...: Naturalist's duplicate species switched off, clashing recipes removed,
  Hybrid Birds' egg tag widened to #c:eggs
- mods/exile-core/.../exile/foods/<ns>.json: food rows for every new meat and fish
- mods/exile-core/.../data/<ns>/exile/bestiary/<mob>.json: a bestiary page per species that spawns; habitat and
  drops come from spawns.json (spawns.py reads them from the mods), lore and behaviour from book.py
- mods/exile-core/.../lang/en_us.json: the pages' lore and behaviour lines
- the rawhide (Exile Tinkers) and herd (Exile Legends) entity tags gain the new hoofed and herd animals
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/fauna.csv is kept by hand now. A run on 30 Nov changed 59 files (304+/1149- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/fauna.csv"), "generators/fauna/gen.py")
import csv, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from species import SPECIES, ITEMS, FOODS, HOOFED, HERDS, NATURALIST_OFF, REMOVED_RECIPES  # noqa: E402
from book import BOOK  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data")
LANG = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/lang/en_us.json")
SPAWNS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "spawns.json")
COLUMNS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
           "replaced_by", "notes"]
OWNER = {"duck": "duckling:duck", "turkey": "hybrid_birds:turkey",
         "dragonfly": "crittersandcompanions:dragonfly", "crab": "quark:crab", "snail": "spawn:snail",
         "butterfly": "butterflies:*", "caterpillar": "butterflies:*", "rat": "exile_legends:rat"}


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def ledger():
    rows = []
    for ns, path, name, act, kind, change, gate, notes in SPECIES:
        mech = {"keep": "none", "cut": "datapack" if ns == "naturalist" else "config"}[change]
        rows.append({"mod": ns, "item": f"mob:{ns}:{path}", "name": name, "kind": "mob", "act": act, "gate": gate,
                     "change": change, "mechanism": mech,
                     "replaced_by": OWNER.get(path, "") if change == "cut" else "", "notes": notes})
    for item, name, act, gate, change, repl, notes in ITEMS:
        ns = item.split(":")[1] if item.startswith("recipe:") else item.split(":")[0]
        kind = "recipe" if item.startswith("recipe:") else "item"
        mech = {"hide": "datapack", "merge": "datapack", "cut": "datapack", "gate": "datapack", "hook": "core-hook"}
        rows.append({"mod": ns, "item": item, "name": name, "kind": kind, "act": act, "gate": gate, "change": change,
                     "mechanism": mech.get(change, "none"), "replaced_by": repl, "notes": notes})
    for ns, foods in FOODS.items():
        for path, (cal, *_rest) in foods.items():
            if any(r["item"] == f"{ns}:{path}" for r in rows):
                continue
            rows.append({"mod": ns, "item": f"{ns}:{path}", "name": path.replace("_", " ").title(), "kind": "item",
                         "act": 0, "gate": "Hunting, fishing or livestock; cooked at a campfire", "change": "keep",
                         "mechanism": "none", "notes": f"Food row in foods/{ns}.json ({cal} kcal)"})
    out = os.path.join(ROOT, "docs/progression/ledger/fauna.csv")
    with open(out, "w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=COLUMNS, lineterminator="\n")
        w.writeheader()
        for r in rows:
            w.writerow({c: r.get(c, "") for c in COLUMNS})
    return len(rows)


def datapack():
    overworld = {"replace": False, "values": ["#minecraft:is_overworld"]}
    for path in NATURALIST_OFF:
        write_json(f"{DP}/naturalist/tags/worldgen/biome/blacklist/blacklist_{path}.json", overworld)
    off = {"neoforge:conditions": [{"type": "neoforge:false"}]}
    for rid in REMOVED_RECIPES:
        ns, path = rid.split(":")
        write_json(f"{DP}/{ns}/recipe/{path}.json", off)
    write_json(f"{DP}/hybrid_birds/tags/item/eggs.json", {"replace": False, "values": [{"id": "#c:eggs", "required": False}]})


def foods():
    for ns, table in FOODS.items():
        out = {}
        for path, (cal, carbs, protein, fat, vit, tier, group, poison) in table.items():
            row = {"calories": cal, "carbs": carbs, "protein": protein, "fat": fat, "vitamins": vit, "tier": tier,
                   "group": group}
            if poison:
                row["poison"] = poison
            out[f"{ns}:{path}"] = row
        write_json(f"{CORE}/exile_core/exile/foods/{ns}.json", out)


def bestiary():
    """One page per species that spawns, and its lore and behaviour lines in Core's lang file."""
    with open(SPAWNS, encoding="utf-8") as f:
        spawns = json.load(f)
    with open(LANG, encoding="utf-8") as f:
        lang = json.load(f)
    n, errors = 0, []
    for ns, path, _name, act, kind, change, _gate, _notes in SPECIES:
        page_file = f"{CORE}/{ns}/exile/bestiary/{path}.json"
        mob, key = f"{ns}:{path}", f"exile_core.bestiary.{ns}.{path}"
        if change == "cut":
            if os.path.exists(page_file):
                os.remove(page_file)
            lang.pop(f"{key}.lore", None)
            lang.pop(f"{key}.behaviour", None)
            continue
        spawn, lines = spawns.get(mob), BOOK.get(mob)
        if not spawn or not spawn["habitat"]:
            errors.append(f"{mob}: no habitat in spawns.json (rerun spawns.py)")
            continue
        if not lines:
            errors.append(f"{mob}: no lore and behaviour in book.py")
            continue
        page = {"entity": mob, "kind": kind, "act": act, "habitat": spawn["habitat"]}
        if spawn["loot"]:
            page["drops"] = f"{ns}:entities/{path}"
        page["lore"], page["behaviour"] = f"{key}.lore", f"{key}.behaviour"
        lang[page["lore"]], lang[page["behaviour"]] = lines
        write_json(page_file, page)
        n += 1
    if errors:
        sys.exit("fauna: " + "; ".join(errors))
    write_json(LANG, lang)
    return n


def add_to_tag(path, ids):
    with open(path, encoding="utf-8") as f:
        tag = json.load(f)
    have = {v if isinstance(v, str) else v["id"] for v in tag["values"]}
    tag["values"] += [{"id": i, "required": False} for i in ids if i not in have]
    write_json(path, tag)


if __name__ == "__main__":
    rows = ledger()
    datapack()
    foods()
    pages = bestiary()
    add_to_tag(f"{ROOT}/mods/exile-tinkers/src/main/resources/data/exile_tinkers/tags/entity_type/drops_rawhide.json", HOOFED)
    add_to_tag(f"{ROOT}/mods/exile-legends/src/main/resources/data/exile_legends/tags/entity_type/herd_animals.json", HERDS)
    print(f"fauna: {rows} ledger rows, {pages} bestiary pages, {sum(map(len, FOODS.values()))} food rows")
