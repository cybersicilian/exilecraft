"""Compare the final fitting pass with unchanged providers on the same stations and unified tags."""
from __future__ import annotations

import check_duplicate_recipes as grids
from recipe_stations import StationModel, Unifier


def collisions(inventory, prior):
    """Return added conflicts, including a changed recipe hiding an unchanged one.

    Check station assignment, tag intersections and Almost Unified aliases. A Mechanical
    Crafter with regular recipes enabled also sees ordinary crafting inputs.
    """
    additions = {key for key in inventory.pack.recipes if key.startswith("exile_core:manufacturing/")}
    baseline = {k: v for k, v in prior.items() if k not in additions}
    return added_conflicts(inventory.pack, inventory.tags, baseline, inventory.changed | additions)


def added_conflicts(pack, tags, baseline, changed):
    """Check the affected IDs against *all* grids, including partial tag overlaps."""
    stations = StationModel(tags, grids.OUR_ROOTS)
    context = (Unifier(tags), stations, set(baseline))

    def find(rows):
        indexed = []
        for key, row in rows.items():
            if not pack.possible(row):
                continue
            rec = grids.read(key, tags.resolved(row), tags, {}, context)
            if rec is not None:
                if rec.station == "create:mechanical_crafting":
                    rec.mirrors = row.get("accept_mirrored", True)
                indexed.append(rec)
        found = set()
        for case, a, b in grids.clashes(indexed, workshop_ids=changed):
            if case in ("duplicate", "subsumed") and a.count == b.count:
                continue
            pair = sorted(((a.id, a.out, a.count), (b.id, b.out, b.count)))
            found.add((case, *pair))
        return found

    previous = grids.STATIONS
    try:
        grids.STATIONS = stations
        now = find(pack.recipes)
        return sorted(now - find(baseline)) if now else []
    finally:
        grids.STATIONS = previous
