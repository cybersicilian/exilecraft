"""Retained stock from selected ordinary grid and furnace recipes."""
from collections import Counter, defaultdict
from fractions import Fraction
from functools import reduce
import json
from operator import and_
from pathlib import Path

from balance import fields, options, positive

SOURCE = Path(__file__).with_name("ordinary.json")


def ingredients(recipe):
    kind = recipe["type"]
    common = "type category group result show_notification "
    if kind == "minecraft:smelting":
        fields(recipe, common + "ingredient experience cookingtime")
        return [recipe["ingredient"]]
    if kind == "minecraft:crafting_shapeless":
        fields(recipe, common + "ingredients")
        return recipe["ingredients"]
    if kind != "minecraft:crafting_shaped":
        raise ValueError("unexpected stock route " + kind)
    fields(recipe, common + "key pattern")
    return [recipe["key"][c] for line in recipe["pattern"] for c in line if c != " "]


def retained(recipe, tags, bills):
    # Each slot pays only the elements guaranteed by every substitution.
    # These selected recipes have no catalysts, containers or byproducts.
    total = Counter()
    for slot in ingredients(recipe):
        choices = []
        for choice in options(slot, tags):
            key, count = next(iter(choice.items()))
            if count != 1 or key.endswith(("_bucket", "_bottle")):
                raise ValueError("unexpected stock ingredient " + key)
            if key not in bills:
                return None
            choices.append(Counter(bills[key]))
        total.update(reduce(and_, choices))
    result = recipe["result"]
    fields(result, "id count")
    return Counter({s: Fraction(n, positive(result.get("count", 1))) for s, n in total.items()})


def extend(bills):
    graph = json.loads(SOURCE.read_text())
    pending = defaultdict(list)
    for row in graph["recipes"].values():
        pending[row["result"]["id"]].append(row)
    while pending:
        before = len(pending)
        for key, rows in list(pending.items()):
            values = [retained(row, graph["tags"], bills) for row in rows]
            if None in values:
                continue
            stock = reduce(and_, values)
            if not stock or key in bills:
                raise ValueError("empty or duplicate retained stock " + key)
            bills[key] = dict(stock)
            del pending[key]
        if len(pending) == before:
            raise ValueError("unresolved stock routes " + str(sorted(pending)))
