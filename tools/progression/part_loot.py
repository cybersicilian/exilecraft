#!/usr/bin/env python3
"""Loot casts roll Tinkers parts of the table's act (#2947; vanilla hook 7, docs/progression/families/vanilla.md).

    python3 tools/progression/part_loot.py TABLE.json...

A loot entry naming a Tinkers part cast (tconstruct:pick_head_cast, its sand and red-sand casts) gets the loot
function exile_tinkers:random_part (Exile Tinkers, prefab/RandomPart) with "parts": ["tconstruct:pick_head"], which
turns the cast into that part in a random material of the act. The entry keeps the cast's name, so the ledger reads it
at the cast's act, and a roll no listed material can make stays the cast. The act's materials are its wield tag
#exile_tinkers:wield/act_N, the same list that sets what level a weapon of that material asks (compat/TinkersWield),
narrowed to the materials that have the part's stat type (head, handle, binding, limb, grip, plating, ...) in the
Tinkers jar (docs/progression/balance/jar_values.json) or in the repo's own stats files: Tinkers merges both. If none
of the act's materials can make the part (no wooden plating), the entry stays a plain cast.

The structure rebuild (structure_loot.py, through gen_loot.rewrite_entry) and the vanilla family's rules
(vanilla_loot.fix_entry, which Tide's tables use) call with_part. The command line applies it to tables kept by hand
whose _comment names their act ("act 5."), and rewrites only those that change.
"""
import copy
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WIELD = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data/exile_tinkers/tinkering/tags/materials/wield")
JAR = os.path.join(ROOT, "docs/progression/balance/jar_values.json")
REPO_STATS = os.path.join(ROOT, "mods/*/src/main/resources/data/*/tinkering/materials/stats/*.json")
FUNCTION = "exile_tinkers:random_part"
CAST_RE = re.compile(r"^tconstruct:(\w+?)(?:_sand|_red_sand)?_cast$")
# The Tinkers casts that shape a tool or armour part (not ingots, nuggets, gems, plates, gears, coins, rods, wires or
# repair kits), each with the material stat type its part is made from.
PARTS = {
    **dict.fromkeys(("pick_head", "small_axe_head", "small_blade", "adze_head", "hammer_head", "broad_blade",
                     "broad_axe_head", "large_plate"), "tconstruct:head"),
    "tool_binding": "tconstruct:binding", "tool_handle": "tconstruct:handle", "tough_handle": "tconstruct:handle",
    "bow_limb": "tconstruct:limb", "bow_grip": "tconstruct:grip", "maille": "tconstruct:maille",
    "shield_core": "tconstruct:shield_core", "helmet_plating": "tconstruct:plating_helmet",
    "chestplate_plating": "tconstruct:plating_chestplate", "leggings_plating": "tconstruct:plating_leggings",
    "boots_plating": "tconstruct:plating_boots",
}
ACT_RE = re.compile(r"\bact (\d+)\b", re.IGNORECASE)
_MATERIALS = {}
_STATS = {}


def materials(act):
    """The Tinkers material ids of an act's wield tag, in the tag's order (act 8 and later read act 8)."""
    act = max(0, min(act, 8))
    if act not in _MATERIALS:
        values = json.load(open(os.path.join(WIELD, f"act_{act}.json")))["values"]
        ids = [v["id"] if isinstance(v, dict) else v for v in values]
        _MATERIALS[act] = [i for i in ids if not i.startswith("#")]
    return _MATERIALS[act]


def _material_id(path):
    """namespace:name of a data/<ns>/tinkering/materials/stats/<name>.json path."""
    parts = path.replace(os.sep, "/").split("/")
    return f"{parts[parts.index('data') + 1]}:{os.path.splitext(parts[-1])[0]}"


def stat_types(material):
    """The stat types a material has, the jar's and the repo's together (Tinkers merges stats files across packs)."""
    if not _STATS:
        for path, body in json.load(open(JAR))["tinkers"]["files"].items():
            if "/tinkering/materials/stats/" in path:
                _STATS.setdefault(_material_id(path), set()).update(body.get("stats", {}))
        for path in glob.glob(REPO_STATS):
            _STATS.setdefault(_material_id(path), set()).update(json.load(open(path)).get("stats", {}))
    return _STATS.get(material, set())


def part_of(item):
    """The part item a cast shapes (tconstruct:pick_head for tconstruct:pick_head_sand_cast), or None."""
    m = CAST_RE.match(item)
    return f"tconstruct:{m.group(1)}" if m and m.group(1) in PARTS else None


def materials_for(part, act):
    """The act's materials the part can be made of."""
    stat = PARTS[part.split(":", 1)[1]]
    return [m for m in materials(act) if stat in stat_types(m)]


def with_part(entry, act):
    """The entry as a part of the act's materials, if it names a part cast one of them can make; else the entry
    itself (the same object)."""
    if not entry.get("type", "").endswith("item") or not isinstance(entry.get("name"), str):
        return entry
    if any(isinstance(f, dict) and f.get("function") == FUNCTION for f in entry.get("functions", [])):
        return entry  # already a part roll: a second pass changes nothing
    part = part_of(entry["name"])
    mats = materials_for(part, act) if part else []
    if not mats:
        return entry
    out = copy.deepcopy(entry)
    out["functions"] = out.get("functions", []) + [{"function": FUNCTION, "parts": [part], "materials": mats}]
    return out


def apply(obj, act):
    """Every entry under obj (pools, children, set_contents lists) through with_part."""
    if isinstance(obj, list):
        return [apply(x, act) for x in obj]
    if not isinstance(obj, dict):
        return obj
    return with_part({k: apply(v, act) for k, v in obj.items()}, act)


def main(paths):
    changed = 0
    for path in paths:
        table = json.load(open(path))
        m = ACT_RE.search(table.get("_comment", ""))
        if not m:
            print(f"{path}: no act in its _comment; left alone", file=sys.stderr)
            continue
        new = apply(table, int(m.group(1)))
        if new != table:
            with open(path, "w") as f:
                json.dump(new, f, indent=2)
                f.write("\n")
            changed += 1
    print(changed, "tables rewritten")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
