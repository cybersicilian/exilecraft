"""Storage stock from reviewed recipes, including stripped log alternatives."""
from collections import Counter
from copy import deepcopy
from fractions import Fraction
from functools import reduce
import json
from operator import and_
from pathlib import Path

from finishes import COLORS
from ordinary import retained
from timber import BARK, BOARD, WHOLE, SAWN, batch, fibre

SOURCE = Path(__file__).with_name("storage_inputs.json")
TAGS = {"c:rods/copper": ["createaddition:copper_rod"],
        "minecraft:wool": ["minecraft:" + color + "_wool" for color in COLORS],
        "exile_core:cordage": ["minecraft:string", "exile_tinkers:cordage"]}


def recipe_id(wood, kind):
    prefix = "" if (wood, kind) == ("oak", "specimen_case") else wood + "_"
    return "exile_core:" + prefix + kind


def recipes(graph):
    for wood, family in graph["woods"].items():
        for kind, template in graph["patterns"].items():
            row = deepcopy(template)
            key = recipe_id(wood, kind)
            row["key"]["P"]["item"] = family["board"]
            row["result"]["id"] = key
            yield key, row


def log_stock(key, board, bills):
    if key in bills:
        return bills[key]
    stripped = key.split(":")[1].startswith("stripped_")
    ratio = Fraction(SAWN if stripped else WHOLE, BOARD)
    return {s: n * ratio for s, n in bills[board].items()}


def extend(bills, items):
    graph = json.loads(SOURCE.read_text())

    def put(key, row):
        if not row or key in bills:
            raise ValueError("invalid storage stock " + key)
        bills[key] = dict(row)

    bark = fibre(BARK)
    put("exile_tinkers:bark_strip", bark)
    put("exile_tinkers:plant_fibre", batch({"minecraft:paper": 8, "chemlib:protein": 1}, 1, bills))
    put("exile_tinkers:cordage", retained(graph["cordage"], {}, bills))
    for wood, family in graph["woods"].items():
        board = family["board"]
        if board not in bills:
            if wood in ("blossom", "cactus", "mango", "mangosteen", "nut", "peach", "pear"):
                put(board, bills["minecraft:cherry_planks"])
            elif wood in ("chorus", "corrupt_chorus", "enderbark"):
                put(board, {**fibre(BOARD), "Nl": 8})
            elif wood == "echo":
                put(board, {**fibre(BOARD), "Rs": 8})
            elif wood == "charred":
                put(board, fibre(BOARD))
            else:
                raise ValueError("unpriced board " + board)
        if "logs" not in family:
            continue
        payments = []
        for key in family["logs"]:
            stripped = key.split(":")[1].startswith("stripped_")
            stock = log_stock(key, board, bills)
            # A block tag may include a block without a standalone item.
            if key not in bills and key in items:
                put(key, stock)
            net = Counter(stock)
            if not stripped:
                net.subtract(bark)
            if any(n < 0 for n in net.values()):
                raise ValueError("unpaid bark " + key)
            payments.append(net)
        put("exile_core:" + wood + "_crafting_stump", +reduce(and_, payments))
    for product, row in recipes(graph):
        put(product, retained(row, TAGS, bills))
