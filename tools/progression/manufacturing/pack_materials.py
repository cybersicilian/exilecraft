"""Measure effective item grids and guard pack-specific progression after all recipe rewrites."""
from __future__ import annotations

from collections import Counter
import json
from pathlib import Path

import world
from .checks import alive
from .inventory import slots

RESOURCES = Path(world.ROOT) / "mods" / "exile-core" / "src/main/resources/data/exile_core/exile"
FITTINGS = Path(world.ROOT) / "mods" / "exile-tinkers" / "src/main/resources/data/exile_tinkers/recipe/gun_perk"
GRIDS = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped",
         "exile_core:tool_shapeless", "create:mechanical_crafting"}


def active(pack, item):
    return alive(pack, item) and pack.last.get(item, {}).get("change") not in {"merge", "hide", "cut"}


def act(pack, item):
    value = pack.last.get(item, {}).get("act", "")
    return int(value) if str(value).isdigit() and active(pack, item) else None


def bill(inv, row):
    """Keep alternatives per slot. A single tag containing a modded item need not require one."""
    stock = []
    for value in slots(row):
        # Stack predicates (e.g. a water bottle) restrict variants, not the base item's provider.
        if isinstance(value, dict) and value.get("type") == "neoforge:components":
            value = value.get("items")
        stock.append({i for i in inv.tags.choices(value) if active(inv.pack, i)})
    return stock


def classify(choices):
    if not choices or not all(choices):
        return "unresolved"
    vanilla = [{item.startswith("minecraft:") for item in slot} for slot in choices]
    if all(x == {True} for x in vanilla):
        return "vanilla only"
    if all(True in x for x in vanilla):
        return "vanilla possible"
    return "pack required"


def grids(inv):
    """Count each enabled recipe once. Skip unknown conditions and non-grid serializers."""
    for rid, row in inv.pack.recipes.items():
        if row.get("type") not in GRIDS or not inv.pack.enabled(row):
            continue
        result = row.get("result")
        item = result.get("id", "") if isinstance(result, dict) else result
        if isinstance(item, str) and item.startswith("exile_") and active(inv.pack, item):
            yield rid, classify(bill(inv, row))


def fitting(inv, rid):
    row = inv.pack.recipes.get(rid)
    if not row or not inv.pack.enabled(row) or row.get("type") not in GRIDS:
        return [f"{rid} missing or disabled fitting"]
    stock = bill(inv, row)
    if classify(stock) != "pack required":
        return [f"{rid} needs pack stock and a provider for every slot"]
    first = [min((a for i in slot if (a := act(inv.pack, i)) is not None), default=None) for slot in stock]
    if None in first:
        return [f"{rid} has no dated source for {sorted(stock[first.index(None)])}"]
    item = row.get("result", {})
    if not isinstance(item, dict) or item.get("id") != rid.replace(":gun_perk/", ":"):
        return [f"{rid} does not produce its fitting"]
    item = item["id"]
    expected = act(inv.pack, item)
    if max(first) != expected:
        return [f"{rid} first complete bill is Act {max(first)}, {item} lists Act {expected}"]
    return []


def inputs(pack, label, limit, items):
    for item in items:
        first = act(pack, item)
        if first is None or first > limit:
            yield f"{label} needs {item} by Act {limit}, " + ("no active source" if first is None else f"listed Act {first}")


def route(pack, label, row):
    stock = [row[key]["item"] for key in ("feed", "extra")]
    if all(i.startswith("minecraft:") for i in stock):
        yield f"{label} both inputs are vanilla"
    yield from inputs(pack, label, row["act"], stock)


def audit(inv, data=RESOURCES, fittings=FITTINGS):
    """Report the whole population. Apply gates only to systems with an explicit material contract."""
    totals = Counter(kind for _, kind in grids(inv))
    errors = []
    for path in sorted(fittings.glob("*.json")):
        totals["fittings"] += 1
        errors.extend(fitting(inv, "exile_tinkers:gun_perk/" + path.stem))
    for path in sorted((data / "production_routes").glob("*.json")):
        for name, row in json.loads(path.read_text()).items():
            totals["routes"] += 1
            errors.extend(route(inv.pack, f"{path.stem}/{name}", row))
    for path in sorted((data / "multiblocks/fortifications").glob("*.json")):
        plan = json.loads(path.read_text())
        post = plan["properties"]["fortification"]
        if "fuel" not in post:
            continue
        totals["fuelled posts"] += 1
        batch = post.get("batch", {})
        item = batch.get("item", "")
        uses = batch.get("uses")
        if not item or item.startswith("minecraft:") or not isinstance(uses, int) or not 2 <= uses <= 64:
            errors.append(f"{path.stem} needs a prepared pack fuel for 2 to 64 uses")
        errors.extend(inputs(inv.pack, path.stem, plan["act"], [post["fuel"], item]))
    for origin in json.loads((data / "characters/origins.json").read_text())["origins"]:
        totals["origins"] += 1
        errors.extend(inputs(inv.pack, origin["id"], 0, [item["id"] for item in origin.get("keepsake", [])]))
    for family in ("fittings", "routes", "fuelled posts", "origins"):
        if not totals[family]:
            errors.append(f"No {family} checked")
    return errors, totals
