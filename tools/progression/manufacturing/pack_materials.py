"""Measure effective item grids and guard pack-specific progression after all recipe rewrites."""
from __future__ import annotations

from collections import Counter
import csv
import json
from pathlib import Path

import world
from .checks import alive
from .inventory import labels, slots

RESOURCES = Path(world.ROOT) / "mods" / "exile-core" / "src/main/resources/data/exile_core/exile"
FITTINGS = Path(world.ROOT) / "mods" / "exile-tinkers" / "src/main/resources/data/exile_tinkers/recipe/gun_perk"
GRIDS = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped",
         "exile_core:tool_shapeless", "create:mechanical_crafting"}


def active(pack, item):
    return alive(pack, item) and pack.last.get(item, {}).get("change") not in {"merge", "hide", "cut"}


def act(pack, item):
    value = pack.last.get(item, {}).get("act", "")
    return int(value) if str(value).isdigit() and active(pack, item) else None


def ingredients(row):
    for value in slots(row):
        # Stack predicates (e.g. a water bottle) restrict variants, not the base item's provider.
        if isinstance(value, dict) and value.get("type") == "neoforge:components":
            value = value.get("items")
        yield value


def bill(inv, row):
    """Keep alternatives per slot. A single tag containing a modded item need not require one."""
    return [{i for i in inv.tags.choices(value) if active(inv.pack, i)} for value in ingredients(row)]


def earliest(pack, stock):
    return [min((a for i in slot if (a := act(pack, i)) is not None), default=None) for slot in stock]


def classify(choices):
    if not choices or not all(choices):
        return "unresolved"
    vanilla = [{item.startswith("minecraft:") for item in slot} for slot in choices]
    if all(x == {True} for x in vanilla):
        return "vanilla only"
    if all(True in x for x in vanilla):
        return "vanilla possible"
    return "pack required"


def enabled_grids(inv):
    """Count each enabled recipe once. Skip unknown conditions and non-grid serializers."""
    for rid, row in inv.pack.recipes.items():
        if row.get("type") not in GRIDS or not inv.pack.enabled(row):
            continue
        result = row.get("result")
        item = result.get("id", "") if isinstance(result, dict) else result
        if isinstance(item, str) and item.startswith("exile_") and active(inv.pack, item):
            yield rid, item, row


def grids(inv):
    for rid, _, row in enabled_grids(inv):
        yield rid, classify(bill(inv, row))


def write_grids(inv, path):
    """A recipe-level audit. A blank material act means at least one slot lacks a dated provider."""
    with path.open("w", newline="", encoding="utf-8") as out:
        writer = csv.writer(out)
        kinds = ["vanilla only", "vanilla possible", "pack required", "unresolved"]
        writer.writerow(["Recipe", "Output", "Listed Act", "First Material Act", "Requirement",
                         "Vanilla Slots", "Flexible Slots", "Pack Slots", "Unresolved Slots", "Ingredients"])
        for rid, item, row in sorted(enabled_grids(inv)):
            stock = bill(inv, row)
            first = earliest(inv.pack, stock)
            counts = Counter(classify([slot]) for slot in stock)
            costs = Counter(" or ".join(sorted(labels(v))) or "?" for v in ingredients(row))
            writer.writerow([rid, item, act(inv.pack, item), max(first) if first and None not in first else None,
                             classify(stock), *(counts[k] for k in kinds),
                             " + ".join(f"{n} × {cost}" for cost, n in costs.items())])


def equipment(inv, rid):
    """The output uses the last path component, including when there is no subdirectory."""
    namespace, _, path = rid.partition(":")
    target = namespace + ":" + path.rsplit("/", 1)[-1]
    row = inv.pack.recipes.get(rid)
    if not row or not inv.pack.enabled(row) or row.get("type") not in GRIDS:
        return [f"{rid} missing or disabled equipment recipe"]
    stock = bill(inv, row)
    if classify(stock) != "pack required":
        return [f"{rid} needs pack stock and a provider for every slot"]
    first = earliest(inv.pack, stock)
    if None in first:
        return [f"{rid} has no dated source for {sorted(stock[first.index(None)])}"]
    item = row.get("result", {})
    if not isinstance(item, dict) or item.get("id") != target or item.get("count", 1) != 1:
        return [f"{rid} must produce one {target}"]
    item = item["id"]
    expected = act(inv.pack, item)
    if max(first) != expected:
        return [f"{rid} first complete bill is Act {max(first)}, {item} lists Act {expected}"]
    return []


def device(inv, name, family="gadget"):
    rid = f"exile_core:{family}/{name}"
    issues = equipment(inv, rid)
    if issues:
        return issues
    hand = inv.pack.recipes[rid]
    if hand["type"] == "exile_core:shaped":
        powered = f"exile_core:mechanical/{family}/{name}"
        issues = equipment(inv, powered)
        if not issues:
            drive = inv.pack.recipes[powered]
            if (drive["type"] != "create:mechanical_crafting" or hand.get("pattern") != drive.get("pattern")
                    or bill(inv, hand) != bill(inv, drive)):
                issues.append(f"{powered} needs the same layout and stock as {rid}")
    return issues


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


WORKSHOP_STOCK = {"#c:rods/wooden": "minecraft:stick", "#c:leathers": "minecraft:leather",
                  "#exile_core:writing_surfaces": "minecraft:paper"}


def paired_roles(inv):
    """A driven batch may have a different yield. The same stock must work on either route."""
    prefix = "exile_core:workshop/"
    for rid, drive in inv.pack.recipes.items():
        if not rid.startswith(prefix) or not inv.pack.enabled(drive):
            continue
        hand = inv.pack.recipes.get(rid.removeprefix(prefix).replace("/", ":", 1))
        if not hand or not inv.pack.enabled(hand):
            continue
        a, b = [{i for part in ingredients(row) for i in labels(part)} for row in (hand, drive)]
        either, both = a | b, a & b
        for role in WORKSHOP_STOCK.keys() & either:
            if role not in both or WORKSHOP_STOCK[role] in either:
                yield f"{rid} needs {role} on both routes"


def independent_routes(inv):
    """Jigs and deployers can have unrelated IDs. Match the output and the job, allowing different bills."""
    for item, routes in inv.after.items():
        if len(routes) < 2:
            continue
        hands = [r for r in routes if not r.conditional and r.stage == "hand"]
        driven = [r for r in routes if not r.conditional and r.stage in {"assembly", "powered"}
                  and not r.id.startswith("exile_core:workshop/")]
        if not hands or not driven:
            continue
        parts = {i for hand in hands for i in hand.names}
        for route in driven:
            names = route.names
            for role, original in WORKSHOP_STOCK.items():
                if (role in parts and original in names) or (role in names and original in parts):
                    yield f"{route.id} and the hand recipe for {item} disagree on {role}"


# These are player-facing alternatives. A surviving cheap input can otherwise mask a missing one.
CHOICES = {
    "exile_core:pack_fuel/kettle_pack": ("minecraft:coal", "minecraft:charcoal", "createbiomass:bio_pellet"),
    "exile_core:comb_wax": ("complicated_bees:beeswax", "exile_frontier:amberwax"),
    "exile_core:fin_materials": ("aquamirae:fin", "ars_nouveau:water_essence"),
    "c:resins": ("exile_wilderness:pine_resin", "hexalia:tree_resin"),
    "c:dusts/pixie": ("iceandfire:pixie_dust", "botania:pixie_dust"),
}


def alternatives(inv, choices):
    for tag, items in choices.items():
        options = inv.tags.choices({"tag": tag})
        for item in items:
            if item not in options or not active(inv.pack, item):
                yield f"#{tag} cannot use {item}"


def audit(inv, data=RESOURCES, fittings=FITTINGS):
    """Report the whole population. Apply gates only to systems with an explicit material contract."""
    totals = Counter(kind for _, kind in grids(inv))
    errors = [*paired_roles(inv), *independent_routes(inv)]
    for role, original in WORKSHOP_STOCK.items():
        options = inv.tags.choices({"tag": role[1:]})
        if original not in options or not any(not i.startswith("minecraft:") and active(inv.pack, i) for i in options):
            errors.append(f"{role} needs {original} and a live pack alternative")
    for path in sorted(fittings.glob("*.json")):
        totals["fittings"] += 1
        errors.extend(equipment(inv, "exile_tinkers:gun_perk/" + path.stem))
    groups = {"gadget": "travel gear", "trinket": "trinkets", "class_accessory": "class accessories"}
    for family, label in groups.items():
        for path in sorted((data.parent / "recipe" / family).glob("*.json")):
            totals[label] += 1
            errors.extend(device(inv, path.stem, family))
    for name in ("cloud_fly", "tandem_rig", "lure", "spinning_wheel", "bound_chest", "explosive/beenade"):
        errors.extend(equipment(inv, "exile_core:" + name))
    errors.extend(alternatives(inv, CHOICES))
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
    # Some classes start with a specific later tool. Those gifts still need live providers.
    for background in json.loads((data / "backgrounds/landfall.json").read_text())["backgrounds"]:
        if background.get("kit"):
            totals["class kits"] += 1
        for item in background.get("kit", []):
            if not active(inv.pack, item["id"]):
                errors.append(f"{background['id']} grants an unavailable {item['id']}")
    for family in ("fittings", *groups.values(), "routes", "fuelled posts", "origins", "class kits"):
        if not totals[family]:
            errors.append(f"No {family} checked")
    return errors, totals
