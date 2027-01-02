"""Metal family shares in ingot units and reviewed alloy inputs."""
from fractions import Fraction
from timber import batch


def alloys(metals, bills):
    # Form the same netherite stock later checked by equipment.extend.
    sources = {key: rows[0] for key, rows in metals.items() if len(rows) == 1}
    sources["scrap"] = {"W": 1024, "Py": 64}
    sources["diamond"] = bills["minecraft:diamond"]
    sources["carbon"] = {"C": 1024}
    for name, count, inputs in (
        ("cast_iron", 1, {"iron": 1, "carbon": 1}),
        ("brass", 3, {"copper": 2, "zinc": 1}),
        ("bronze", 4, {"copper": 3, "tin": 1}),
        ("electrum", 2, {"gold": 1, "silver": 1}),
        ("netherite", 1, {"scrap": 4, "gold": 4}),
        ("duratium", 1, {"platinum": 1, "netherite": 1}),
        ("adamant", 1, {"nickel": 1, "diamond": 1}),
    ):
        row = batch(inputs, count, sources)
        if not row or name in metals:
            raise ValueError("unknown or conflicting alloy " + name)
        sources[name] = row
        metals[name].append(row)


def extend(bills, items, metals):
    def put(key, row):
        if not row or key in bills and bills[key] != row:
            raise ValueError("conflicting hardware " + key)
        bills[key] = row

    # A powered press quarters a plate. Two wires yield two powered
    # springs. Two rods yield eight screws. Hand routes can lose stock.
    ratios = {"screw": (1, 8), "foil": (1, 4), "gear": (4, 1), "spring": (1, 2),
              "chain": (11, 9), "bars": (6, 16), "door": (2, 1), "trapdoor": (3, 1),
              "bricks": (9, 4), "tiles": (9, 4), "pillar": (9, 4), "grate": (9, 4)}
    put("exile_core:wooden_peg", batch({"minecraft:stick": 1}, 2, bills))
    put("exile_core:raw_tin_block", batch({"chemlib:tin_oxide_dust": 9}, 1, bills))
    for metal, rows in metals.items():
        if len(rows) != 1:
            continue
        ingot = rows[0]
        wire = "immersiveengineering:wire_" + metal
        if wire in items:
            put(wire, {s: units * Fraction(1, 2) for s, units in ingot.items()})
        for form, (n, d) in ratios.items():
            key = f"exile_core:{metal}_{form}"
            if key in items:
                put(key, {s: units * Fraction(n, d) for s, units in ingot.items()})
        cut = "exile_core:cut_" + metal
        if cut in items:
            put(cut, {s: units * Fraction(9, 4) for s, units in ingot.items()})
        lantern = f"exile_core:{metal}_lantern"
        if lantern in items:
            row = batch({"minecraft:glass_pane": 2, "minecraft:torch": 1}, 1, bills)
            for s, units in ingot.items():
                row[s] = row.get(s, 0) + units * Fraction(6, 9)
            put(lantern, row)
