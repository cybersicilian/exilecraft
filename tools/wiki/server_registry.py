"""Use a full server observation for the public recipe graph.

The server loads generated recipes, applies mod compatibility changes and runs
station predicates after the raw recipe files have been read. A build with
partial inputs can still use the local data projection for development.
"""
from __future__ import annotations

from collections import defaultdict
from pathlib import Path
import json

SNAPSHOT = Path(__file__).with_name("server_routes.json")
THERMAL = {"minecraft:smelting", "minecraft:blasting", "exile_core:firing", "exile_core:blast"}


def load() -> dict:
    with SNAPSHOT.open(encoding="utf-8") as source:
        return json.load(source)


def project(rows: list[dict], registry: dict, excluded: set[str]) -> list[dict]:
    """Remove stale public recipes and keep the pack's station bills.

    For heat, use only inputs that actually reached the station with the
    selected recipe. An unused fallback or a rejected food has no route.
    """
    absent = set(registry["absent"])
    kept = [row for row in rows if row["ty"] not in THERMAL and
            row["id"] not in absent]
    routes = defaultdict(list)
    for rid, kind, ingredient, output, count, station, ticks in registry["heat"]:
        if ingredient not in excluded and output not in excluded:
            routes[rid, kind, output, count, station, ticks].append(ingredient)
    for (rid, kind, output, count, station, ticks), ingredients in sorted(routes.items()):
        kept.append({"id": rid, "ty": kind, "m": "exile_core", "st": station, "time": ticks,
                     "in": [{"o": ingredients}], "out": [{"o": [output], "n": count}]})
    return kept
