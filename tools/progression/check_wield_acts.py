#!/usr/bin/env python3
"""Every kept Tinkers head material asks a wield level (#241, #2946; docs/wield.md).

    python3 tools/progression/check_wield_acts.py

A Tinkers weapon asks the default skill level of the latest act among its head materials, read from the material
tags #exile_tinkers:wield/act_N (compat/TinkersWield). A head material in none of them asks nothing, so a kept one
left out is a weapon anyone wields at full strength. This fails when:

    1. a head material (one with "tconstruct:head" stats) is in no act tag and is not cut;
    2. a material sits in two act tags;
    3. a material listed as cut below still has a live way into parts: none of its Tinkers material recipes is
       removed by the tconstruct recipe rules, and the materials table doesn't cut it either.

Head materials are read from the repo's material stats files and from the Tinkers jar's, as recorded in
docs/progression/balance/jar_values.json (so the check needs no jar). Tinkers merges stats files across packs, so a
repo file that adds only Exile stat types to a Tinkers material keeps the jar's head stats.
"""
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TAGS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data/exile_tinkers/tinkering/tags/materials/wield")
JAR = os.path.join(ROOT, "docs/progression/balance/jar_values.json")
RULES = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/tconstruct.json")
TABLE = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/exile/materials/materials.json")
HEAD = "tconstruct:head"

# Head materials the pack cut: every Tinkers material recipe for them is removed (recipe_rules/progression/
# tconstruct.json), so no part of them can be made and they need no act. Rule 3 keeps this list honest.
CUT = {
    "tconstruct:ancient", "tconstruct:blazing_bone", "tconstruct:chorus", "tconstruct:constantan",
    "tconstruct:invar", "tconstruct:knightslime", "tconstruct:nahuatl", "tconstruct:necronium",
    "tconstruct:necrotic_bone", "tconstruct:nicrosil", "tconstruct:osmium", "tconstruct:pewter",
    "tconstruct:plated_slimewood", "tconstruct:scorched_stone", "tconstruct:seared_stone",
    "tconstruct:treated_wood", "tconstruct:venombone", "tconstruct:whitestone",
}


def material_id(path):
    """namespace:name of a data/<ns>/tinkering/materials/stats/<name>.json path."""
    parts = path.replace(os.sep, "/").split("/")
    ns = parts[parts.index("data") + 1]
    return f"{ns}:{os.path.splitext(parts[-1])[0]}"


def head_materials():
    heads = set()
    jar = json.load(open(JAR))["tinkers"]["files"]
    for path, body in jar.items():
        if "/tinkering/materials/stats/" in path and HEAD in body.get("stats", {}):
            heads.add(material_id(path))
    for path in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/tinkering/materials/stats/*.json")):
        if HEAD in json.load(open(path)).get("stats", {}):
            heads.add(material_id(path))
    return heads


def act_tags():
    """material id -> [act numbers whose tag lists it]"""
    acts = {}
    for path in sorted(glob.glob(os.path.join(TAGS, "act_*.json"))):
        act = int(os.path.basename(path)[len("act_"):-len(".json")])
        for value in json.load(open(path))["values"]:
            acts.setdefault(value["id"] if isinstance(value, dict) else value, []).append(act)
    return acts


def cut_by_data(material):
    """True when the recipe rules remove its Tinkers material recipes, or the materials table cuts it."""
    ns, name = material.split(":", 1)
    removed = json.load(open(RULES))["remove"]
    prefixes = [f"{ns}:tools/materials/{kind}{name}" for kind in ("", "casting/", "composite/")]
    if any(r.startswith(p) for r in removed for p in prefixes):
        return True
    return name in json.load(open(TABLE)).get("tinkers_coverage", {}).get("cut", [])


def check():
    errors = []
    heads, acts = head_materials(), act_tags()
    for m in sorted(heads - set(acts) - CUT):
        errors.append(f"{m}: a kept head material in no #exile_tinkers:wield/act_N tag (give it the act it is obtained in)")
    for m, found in sorted(acts.items()):
        if len(found) > 1:
            errors.append(f"{m}: in more than one act tag ({', '.join(f'act_{a}' for a in found)})")
    for m in sorted(CUT):
        if not cut_by_data(m):
            errors.append(f"{m}: listed as cut, but no recipe rule removes its material recipes; tag its act instead")
    return errors, heads, acts


def main():
    errors, heads, acts = check()
    if errors:
        print("\n".join(errors))
        return 1
    print(f"OK: {len(heads)} head materials, {len(heads & set(acts))} in an act tag, {len(heads & CUT)} cut")
    return 0


if __name__ == "__main__":
    sys.exit(main())
