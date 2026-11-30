#!/usr/bin/env python3
"""Audit: every alchemy effect and ingredient in a mod's rosters has its name in that mod's en_us.json (#1111).

Recipe cards and the EMI alchemy pages show `<mod>.alchemy.effect.<id>` (and `.desc`) and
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
    return problems


if __name__ == "__main__":
    found = scan()
    if found:
        print("\n".join(found))
        print(f"{len(found)} missing; regenerate with mods/exile-core/tools/gen_alchemy.py src/main/resources")
        sys.exit(1)
    print("OK: every alchemy effect and ingredient has its name")
