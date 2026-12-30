"""Trace recipes by product. Retain source IDs for investigation and tier comparisons."""
from __future__ import annotations

from collections import Counter, defaultdict
import csv
from dataclasses import dataclass
from functools import lru_cache
import json

from check_duplicate_recipes import ingredient
import recipe_rules
import world

from .families import FAMILIES, family_of


HAND = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:tool_shapeless",
        "immersiveengineering:shaped_fluid", "exile_core:shaped", "exile_core:shaped_colour"}
BENCH = {"minecraft:stonecutting", "woodworks:sawmill"}
ADVANCED = {"create:mechanical_crafting", "create:sequenced_assembly",
            "create_jetpack:copy_components_mechanical_crafting"}
# A different station has to earn its classification. In particular a sawmill table
# and a driven saw cannot silently trade places in the audit.
POWER = {"create:emptying", "create:pressing", "create:cutting", "create:mixing", "create:compacting", "create:deploying",
         "create:milling", "create:crushing", "create:haunting", "create:filling", "create:splashing",
         "createaddition:rolling", "immersiveengineering:metal_press", "immersiveengineering:arc_furnace",
         "immersiveengineering:crusher", "immersiveengineering:sawmill", "immersiveengineering:assembler",
         "create_enchantment_industry:printing", "exile_core:pressing", "exile_core:cutting"}


def mode(kind):
    if kind in HAND or kind.startswith("minecraft:crafting_"):
        return "hand"
    if kind in BENCH:
        return "bench"
    if kind in ADVANCED:
        return "assembly"
    if kind in POWER:
        return "powered"
    if "melting" in kind or "recycl" in kind or "salvag" in kind or "uncraft" in kind:
        return "reclaim"
    if "casting" in kind or "kiln" in kind or "firing" in kind or kind in ("minecraft:blasting", "minecraft:smelting"):
        return "heat"
    return "other"


def outputs(row):
    """Include secondary, probabilistic, salida and nested stack outputs."""
    return set(recipe_rules.result_ids(row)) | set(world.recipe_io(
        {k: row[k] for k in world.OUT_KEYS if k in row}, None)[0])


def slots(row):
    """Preserve multiplicity. A choice of three different timbers is still one ingredient."""
    if isinstance(row.get("key"), dict) and isinstance(row.get("pattern"), list):
        return [row["key"].get(c) for line in row["pattern"] if isinstance(line, str) for c in line if c != " "]
    for key in ("ingredients", "inputs", "ingredient", "input"):
        if key in row:
            x = row[key]
            return x if isinstance(x, list) and key not in ("ingredient", "input") else [x]
    return []


def labels(value):
    if isinstance(value, list):
        return set().union(*(labels(v) for v in value))
    if isinstance(value, str):
        return {value}
    if not isinstance(value, dict):
        return set()
    if isinstance(value.get("tag"), str):
        return {"#" + value["tag"]}
    for k in ("item", "id", "base", "children", "ingredient", "value", "input", "base_ingredient"):
        if k in value:
            return labels(value[k])
    return set()


class Tags:
    """Same resolver as the rest of the progression checks, with the collision checker's interface."""
    def __init__(self, pack):
        self.pack = pack

    @lru_cache(None)
    def items(self, name):
        return frozenset(self.pack.resolve(world.tag_key(name)))

    def species(self, slot):
        """Resolve simple Moonlight swaps only where the capture identifies the target.

        Leave unrecognised swaps opaque. Resolving them all as oak makes unlike species
        collide at a station. Glass, string, wire and other inserts retain their own costs.
        """
        if not isinstance(slot, dict) or slot.get("type") != "moonlight:block_type_swap":
            return slot
        source = slot.get("ingredient", {})
        if not isinstance(source, dict):
            return slot
        if "tag" in source:
            return source
        old = slot.get("from", "").partition(":")[2]
        namespace, _, wood = slot.get("to", "").partition(":")
        mod, _, path = source.get("item", "").partition(":")
        if not old or not wood or not path:
            return slot
        if not (path.startswith(old + "_") or path.startswith("stripped_" + old + "_")):
            return source
        target = path.replace(old, wood, 1)
        if mod == "minecraft":
            candidate = f"{namespace}:{target}"
        elif mod == "create" and target.endswith("_window"):
            candidate = f"everycomp:c/{namespace}/{target}"
        else:
            return slot
        if candidate in self.pack.items:
            return {"item": candidate}
        return slot

    def resolved(self, row):
        if "key" in row and isinstance(row["key"], dict):
            return {**row, "key": {k: self.species(v) for k, v in row["key"].items()}}
        if "ingredients" in row and isinstance(row["ingredients"], list):
            return {**row, "ingredients": [self.species(v) for v in row["ingredients"]]}
        return row

    def choices(self, value):
        value = self.species(value)
        if isinstance(value, dict):
            if value.get("type") == "mantle:item_name":
                return frozenset(value.get("items", ()))
            if isinstance(value.get("item"), dict):
                return self.choices(value["item"])
            if isinstance(value.get("id"), str):
                return frozenset((value["id"],))
        return ingredient(value, self) or frozenset()


@dataclass
class Route:
    id: str
    product: str
    row: dict
    stage: str
    changed: bool
    conditional: bool

    @property
    def bill(self):
        return slots(self.row)

    @property
    def names(self):
        return set().union(*(labels(x) for x in self.bill))

    def has(self, *parts):
        return all(self.names.intersection(p) for p in parts)

    @property
    def count(self):
        for key in ("result", "results", "output", "outputs", "salida"):
            result = self.row.get(key)
            for stack in (result if isinstance(result, list) else [result]):
                if not isinstance(stack, dict):
                    continue
                name = stack.get("id", stack.get("item"))
                if isinstance(name, dict):
                    stack = {**stack, **name}
                    name = name.get("id")
                if name == self.product:
                    n = stack.get("count", 1)
                    return int(n) if isinstance(n, (int, float)) else 1
        return 1

    def describe(self):
        costs = Counter("|".join(sorted(labels(slot))) or "?" for slot in self.bill)
        return ", ".join(f"{n}x {s}" if n != 1 else s for s, n in costs.items())


class Inventory:
    def __init__(self, pack, prior):
        self.pack = pack
        self.prior = prior
        self.tags = Tags(pack)
        self.before = defaultdict(list)
        self.after = defaultdict(list)
        self.rows = defaultdict(list)
        self.modes = Counter()
        self.changed = set()
        for rid, row in prior.items():
            if pack.possible(row):
                for item in outputs(row):
                    self.before[item].append(rid)
        for rid, row in sorted(pack.recipes.items()):
            if not pack.possible(row):
                continue
            kind = row.get("type", "")
            self.modes[kind] += 1
            # Exclude unrelated ingredient swaps from the set attributed to this pass.
            edited = pack.original.get(rid, row) != prior.get(rid)
            if edited:
                self.changed.add(rid)
            for item in outputs(row):
                route = Route(rid, item, row, mode(kind), edited, not pack.enabled(row))
                self.after[item].append(route)
                family = family_of(item)
                if family:
                    self.rows[family].append(route)

    def counts(self):
        for key, family in FAMILIES.items():
            rows = self.rows[key]
            stats = Counter(r.stage for r in rows)
            yield (family.name, len({r.product for r in rows}), len({r.product.split(":")[0] for r in rows}),
                   sum(r.changed for r in rows), stats["hand"], stats["bench"], stats["powered"], stats["assembly"],
                   stats["heat"], stats["reclaim"] + stats["other"], sum(r.conditional for r in rows))

    def write(self, path):
        with path.open("w", encoding="utf-8", newline="") as f:
            writer = csv.writer(f)
            writer.writerow(["Family", "Product", "Recipe", "Serializer", "Route", "Transformed",
                             "Unresolved Condition", "Materials", "JSON"])
            for key, family in FAMILIES.items():
                for r in sorted(self.rows[key], key=lambda x: (x.product, x.id)):
                    writer.writerow([family.name, r.product, r.id, r.row.get("type"), r.stage,
                                     int(r.changed), int(r.conditional), r.describe(),
                                     json.dumps(r.row, separators=(",", ":"), sort_keys=True)])
