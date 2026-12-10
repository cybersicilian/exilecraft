#!/usr/bin/env python3
"""List what each material is an ingredient for, across the recipes we ship.

Usage: python3 tools/progression/material_uses.py [--material NAME] [ROOT...]

ROOT defaults to the data pack and every mod's own data under mods/*/src/main/resources/data. A material counts as used
when a recipe's ingredients name its `#c:` form tag (ingots, nuggets, plates, storage_blocks, rods, wires, gears, dusts,
gems) or a canonical item such as `minecraft:iron_ingot`. Disabled recipes (a lone `neoforge:conditions`) are skipped.
The base mods' own recipes are not read; this shows what our rewrites ask for. Feeds the "today" column of
docs/progression/material-roles.md (Ingredient roles).
"""
from __future__ import annotations

import argparse
import collections
import glob
import json
import os
import re

FORMS = "ingots|nuggets|plates|storage_blocks|rods|wires|gears|dusts|gems"
ITEM_MODS = "minecraft|create|tfmg|alloyed|createaddition|chemlib|tconstruct|oritech|celestech|ae2|ars_nouveau"
ITEM_FORMS = "ingot|nugget|sheet|plate|block|rod|wire|gear|dust|gem"
MATERIAL = re.compile(rf'c:(?:{FORMS})/([a-z_]+)|"(?:{ITEM_MODS}):([a-z_]+?)_(?:{ITEM_FORMS})"')


def output_id(recipe: dict) -> str | None:
    """The recipe's first result id, whichever of the usual result shapes it uses."""
    result = recipe.get("result")
    if result is None:
        results = recipe.get("results")
        result = results[0] if isinstance(results, list) and results else None
    if isinstance(result, dict):
        result = result.get("id") or result.get("item")
    return result if isinstance(result, str) else None


def scan(roots: list[str]) -> tuple[int, dict[str, list[str]]]:
    uses: dict[str, list[str]] = collections.defaultdict(list)
    count = 0
    for root in roots:
        for path in glob.glob(os.path.join(root, "**/recipe/**/*.json"), recursive=True):
            try:
                with open(path) as handle:
                    recipe = json.load(handle)
            except (OSError, json.JSONDecodeError):
                continue
            if not isinstance(recipe, dict) or list(recipe) == ["neoforge:conditions"]:
                continue
            out = output_id(recipe)
            if out is None:
                continue
            body = json.dumps({k: v for k, v in recipe.items() if k not in ("result", "results")})
            count += 1
            for tagged, item in MATERIAL.findall(body):
                uses[tagged or item].append(out)
    return count, uses


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("roots", nargs="*")
    parser.add_argument("--material", help="print every output for one material")
    args = parser.parse_args()
    here = os.path.dirname(os.path.abspath(__file__))
    repo = os.path.dirname(os.path.dirname(here))
    roots = args.roots or [os.path.join(repo, "datapacks/exile-progression/data"),
                           *glob.glob(os.path.join(repo, "mods/*/src/main/resources/data"))]
    count, uses = scan(roots)
    if args.material:
        for out in sorted(set(uses.get(args.material, []))):
            print(out)
        return
    print(f"{count} recipes")
    for material, outs in sorted(uses.items(), key=lambda kv: -len(kv[1])):
        names = sorted({o.split(":", 1)[-1] for o in outs})
        print(f"{material:18} {len(outs):4}  {', '.join(names)}")


if __name__ == "__main__":
    main()
