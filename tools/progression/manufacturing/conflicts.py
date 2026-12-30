"""Compare the final fitting pass with unchanged providers on the same stations and unified tags."""
from __future__ import annotations

import check_duplicate_recipes as grids
from recipe_stations import StationModel, Unifier

from .families import family_of


def collisions(inventory, prior):
    """Return added conflicts, including a changed recipe hiding an unchanged one.

    A regular stove and a metered casting line do not share a grid. This check deliberately
    uses the progression checker's station assignment, mirror rules and Almost Unified aliases.
    """
    tags = inventory.tags
    stations = StationModel(tags, grids.OUR_ROOTS)
    additions = {key for key in inventory.pack.recipes if key.startswith("exile_core:manufacturing/")}
    baseline = {k: v for k, v in prior.items() if k not in additions}
    context = (Unifier(tags), stations, set(baseline))
    changed = inventory.changed | additions

    def find(rows):
        indexed = []
        for key, row in rows.items():
            if not inventory.pack.possible(row):
                continue
            rec = grids.read(key, tags.resolved(row), tags, {}, context)
            if rec is not None:
                if rec.station == "create:mechanical_crafting":
                    rec.mirrors = row.get("accept_mirrored", True)
                indexed.append(rec)
        found = set()
        for case, a, b in grids.clashes(indexed):
            if case in ("duplicate", "subsumed") and a.count == b.count:
                continue
            if not ({a.id, b.id} & changed):
                continue
            if not (family_of(a.out) or family_of(b.out)):
                continue
            pair = sorted(((a.id, a.out, a.count), (b.id, b.out, b.count)))
            found.add((case, *pair))
        return found

    previous = grids.STATIONS
    try:
        grids.STATIONS = stations
        now = find(inventory.pack.recipes)
        return sorted(now - find(baseline)) if now else []
    finally:
        grids.STATIONS = previous
