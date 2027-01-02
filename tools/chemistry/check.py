"""Audit a registry snapshot from ChemistrySnapshot against shipped element counts."""
import argparse
from collections import Counter
import json
from pathlib import Path
import sys
from balance import audit, vector
from capture_timber import swap_ingredients
from derive import solve
from stock import ASSETS, compile_stock


def check(snapshot, bills):
    for group in ("items", "recipes", "tags", "remainders"):
        if not isinstance(snapshot.get(group), dict):
            raise ValueError("missing snapshot section " + group)
    items, recipes = snapshot["items"], snapshot["recipes"]
    if not items or not recipes or len(items) != snapshot["itemCount"] or len(recipes) != snapshot["recipeCount"]:
        raise ValueError("empty or truncated snapshot")
    for key, symbols in items.items():
        if key not in bills:
            yield key, None, "unquantified", symbols
        elif not set(symbols) <= bills[key].keys():
            yield key, None, "symbol mismatch", sorted(set(symbols) - bills[key].keys())
    for name, recipe in recipes.items():
        try:
            row = swap_ingredients(recipe, items)
        except (KeyError, ValueError, TypeError, AttributeError) as error:
            yield name, None, "unsupported", str(error)
            continue
        yield from audit({name: row}, bills, snapshot["tags"], snapshot["remainders"],
                         trims=snapshot.get("trims"), pots=snapshot.get("pots"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("snapshot", type=Path)
    parser.add_argument("--propose", type=Path, help="Review forced bills and conflicts separately from signoff")
    parser.add_argument("--assets", type=Path, default=ASSETS)
    args = parser.parse_args()
    rows = json.loads((args.assets / "element_counts.json").read_text())
    if rows != compile_stock(args.assets):
        raise SystemExit("Stale element counts")
    symbols = set(json.loads((args.assets / "makeup.json").read_text())["elements"])
    bills = {k: vector(row, symbols) for k, row in rows.items()}
    snapshot = json.loads(args.snapshot.read_text())
    if args.propose:
        known, evidence, conflicts = solve(snapshot, bills)
        proposals = {k: {"counts": {s: str(n) for s, n in known[k].items()}, "sources": v}
                     for k, v in evidence.items()}
        args.propose.write_text(json.dumps({"proposals": proposals, "conflicts": conflicts}, indent=2))
    failures = Counter()
    for entry in check(snapshot, bills):
        print(json.dumps(entry))
        failures[entry[2]] += 1
    print(snapshot["itemCount"], "items,", snapshot["recipeCount"], "recipes,", dict(failures), file=sys.stderr)
    return int(bool(failures))


if __name__ == "__main__":
    sys.exit(main())
