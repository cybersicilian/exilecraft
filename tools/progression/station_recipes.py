#!/usr/bin/env python3
"""Fill a grid station's recipe list from the ledger's `station` column (#1499, #1185).

    python3 -I tools/progression/station_recipes.py exile:arcana_bench [--index DIR] [--check]

A ledger row names where its item is made (`station`). For a grid station Exile Core builds (an `exile:<name>` station
whose file is `exile/stations/<name>.json`), this writes the file's `recipes`: every crafting-grid recipe that makes one
of that station's rows, from the pack's jars (the content index) and our own recipe files (Exile Core's resources and the
datapacks, which override a jar recipe of the same id). Rows made another way (an altar, a ritual, the apparatus, a
casting basin) keep their own station and are listed as skipped. Recipe ids win over everything else in
StationAssignments, so a named recipe crafts only at this station.

The file's other fields are left as they are. --check exits 1 when the file's list differs from a regeneration.
"""
import argparse
import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402

PROGRESSION = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/progression")
STATIONS = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/stations")
OURS = [os.path.join(REPO, "mods/exile-core/src/main/resources/data"),
        os.path.join(REPO, "mods/exile-frontier/src/main/resources/data"), *glob.glob(os.path.join(REPO, "datapacks/*/data"))]
# Recipe types that are worked on a crafting grid (StationAssignments sees them as RecipeType.CRAFTING).
GRID = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped", "exile_core:shaped_colour",
        "ars_nouveau:book_upgrade", "ars_nouveau:dye"}


def output(recipe):
    res = recipe.get("result") if isinstance(recipe, dict) else None
    out = (res.get("id") or res.get("item")) if isinstance(res, dict) else res
    return out if isinstance(out, str) else None


def station_rows(station):
    rows = {}
    for path in sorted(glob.glob(os.path.join(PROGRESSION, "*.json"))):
        with open(path) as f:
            for e in json.load(f).get("entries", []):
                if e.get("station") == station and e.get("change") not in ("cut", "hide", "merge"):
                    rows[e["id"]] = e
    return rows


def recipes(index):
    """recipe id -> (output, type): the jars' first, then ours over them."""
    out = {}
    for path in sorted(glob.glob(os.path.join(index, "*.json"))):
        with open(path) as f:
            for rid, r in json.load(f).get("recipes", {}).items():
                if isinstance(r, dict):
                    out[rid] = (output(r), r.get("type"))
    for root in OURS:
        for path in glob.glob(os.path.join(root, "*/recipe/**/*.json"), recursive=True):
            rel = os.path.relpath(path, root)
            ns, rest = rel.split(os.sep + "recipe" + os.sep, 1)
            try:
                with open(path) as f:
                    r = json.load(f)
            except (OSError, ValueError):
                continue
            if isinstance(r, dict):
                out[f"{ns}:{rest[:-5].replace(os.sep, '/')}"] = (output(r), r.get("type"))
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("station", help="the ledger's station, e.g. exile:arcana_bench")
    ap.add_argument("--index", default=CONTENT_INDEX)
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    name = a.station.split(":", 1)[1]
    path = os.path.join(STATIONS, name + ".json")
    rows = station_rows(a.station)
    ids, made = set(), set()
    for rid, (out, kind) in recipes(a.index).items():
        if out in rows and kind in GRID:
            ids.add(rid)
            made.add(out)
    with open(path) as f:
        station = json.load(f)
    want = sorted(ids)
    skipped = sorted(set(rows) - made)
    print(f"{a.station}: {len(rows)} ledger rows, {len(want)} grid recipes for {len(made)} of them; "
          f"{len(skipped)} made another way: {', '.join(skipped)}")
    if a.check:
        sys.exit(0 if station.get("recipes") == want else 1)
    station["recipes"] = want
    with open(path, "w") as f:
        json.dump(station, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    main()
