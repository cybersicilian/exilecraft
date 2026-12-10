#!/usr/bin/env python3
"""Audit: every alchemy effect and ingredient in a mod's rosters has its name in that mod's en_us.json (#1111).

Recipe cards and the Ledger's alchemy pages show `<mod>.alchemy.effect.<id>` (and `.desc`) and
`<mod>.alchemy.ingredient.<id>`; a missing key shows as the raw key. Wave 2 once shipped 80 effects that way.
The names come from mods/exile-core/tools/gen_alchemy.py, which merges them into en_us.json.

Run: python3 tools/pack-audit/alchemy_lang.py   (exit 1 lists each missing key)
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]


def missing(effects, ingredients, lang, mod):
    """The lang keys an effect (name and description) or ingredient (name) of these rosters lacks."""
    keys = []
    for e in effects:
        keys += [f"{mod}.alchemy.effect.{e}", f"{mod}.alchemy.effect.{e}.desc"]
    keys += [f"{mod}.alchemy.ingredient.{i}" for i in ingredients]
    return [k for k in keys if k not in lang]


def scan(root=ROOT):
    problems = []
    for roster in sorted(root.glob("mods/*/src/main/resources/data/*/exile/alchemy_effects/roster.json")):
        data = roster.parents[3]
        mod = roster.parents[2].name
        lang_path = data.parent / "assets" / mod / "lang" / "en_us.json"
        lang = json.loads(lang_path.read_text(encoding="utf-8")) if lang_path.exists() else {}
        effects = json.loads(roster.read_text(encoding="utf-8"))["effects"]
        ing_path = roster.parents[1] / "alchemy_ingredients" / "roster.json"
        ings = json.loads(ing_path.read_text(encoding="utf-8"))["ingredients"] if ing_path.exists() else {}
        rel = lang_path.relative_to(root)
        problems += [f"{rel}: no {k}" for k in missing(effects, ings, lang, mod)]
    # Ingredients added beside the roster (another mod's file, or a data pack's) are still named by the mod whose
    # tables they join: the cauldron and the Ledger read <mod>.alchemy.ingredient.<id> whatever file added it.
    # Fourteen had no name before this ran over them (#1403).
    for mod_lang in sorted(root.glob("mods/*/src/main/resources/assets/*/lang/en_us.json")):
        mod = mod_lang.parents[1].name
        if not (mod_lang.parents[3] / "data" / mod / "exile" / "alchemy_ingredients" / "roster.json").exists():
            continue
        lang = json.loads(mod_lang.read_text(encoding="utf-8"))
        extra = list(root.glob("mods/*/src/main/resources/data/*/exile/alchemy_ingredients/*.json")) + \
            list(root.glob("datapacks/*/data/*/exile/alchemy_ingredients/*.json"))
        for f in sorted(extra):
            if f.name == "roster.json":
                continue
            ings = json.loads(f.read_text(encoding="utf-8")).get("ingredients", {})
            problems += [f"{f.relative_to(root)}: no {mod}.alchemy.ingredient.{i} in {mod_lang.relative_to(root)}"
                         for i in ings if f"{mod}.alchemy.ingredient.{i}" not in lang]
    return problems


if __name__ == "__main__":
    found = scan()
    if found:
        print("\n".join(found))
        print(f"{len(found)} missing; regenerate with mods/exile-core/tools/gen_alchemy.py src/main/resources")
        sys.exit(1)
    print("OK: every alchemy effect and ingredient has its name")
