"""Compile formula units, nested compounds, and metal forms in the pack's atom units."""
from collections import Counter
from fractions import Fraction
import json
from pathlib import Path
from balance import positive
from timber import batch, fibre

SOURCE = Path(__file__).with_name("substances.json")


def formulas(elements, compounds):
    rows = {name: {symbol: 1} for name, symbol in elements.items()}
    if elements.keys() & compounds.keys():
        raise ValueError("ambiguous substance")
    active = set()

    def visit(name):
        if name in rows:
            return rows[name]
        if name in active or name not in compounds or not compounds[name]:
            raise ValueError("invalid formula dependency " + name)
        active.add(name)
        counts = Counter()
        for part, units in compounds[name]:
            for symbol, count in visit(part).items():
                counts[symbol] += positive(units) * count
        active.remove(name)
        rows[name] = dict(counts)
        return rows[name]

    for name in compounds:
        visit(name)
    return rows


def extend_metals(metals, items):
    data = json.loads(SOURCE.read_text())
    for name, symbol in data["elements"].items():
        key = f"chemlib:{name}_ingot"
        if key not in items or name in metals:
            continue
        # Match the standard iron/copper ingot scale in the absence of a rarer stock anchor.
        metals[name].append({symbol: Fraction(1024)})


def substances(bills, items, metals):
    data = json.loads(SOURCE.read_text())
    rows = formulas(data["elements"], data["compounds"])
    def put(key, bill):
        if not bill or any(n <= 0 for n in bill.values()):
            raise ValueError("missing input " + key)
        if key in bills and bills[key] != bill:
            raise ValueError("conflicting counts " + key)
        bills[key] = bill

    # In-game sample units. A free molecule represents one formula unit. Powder
    # from a smeltable metal must instead fund a complete ingot.
    for name, formula in rows.items():
        key = "chemlib:" + name
        if key in items:
            put(key, formula)
        dust = key + "_dust"
        if dust in items:
            if name == "tin_oxide":
                # Cassiterite dust smelts to one tin ingot, retaining SnO2 stoichiometry.
                put(dust, {s: n * metals["tin"][0]["Sn"] for s, n in formula.items()})
            else:
                put(dust, metals[name][0] if name in metals else formula)
        if name in data["compounds"] and key + "_plate" in items:
            put(key + "_plate", formula)
        bucket = key + "_bucket"
        if bucket in items:
            fluid = "fluid/" + key
            put(fluid, formula)
            put(bucket, batch({fluid: 1000, "minecraft:bucket": 1}, 1, bills))
        if key + "_fluid" in items:
            put(key + "_fluid", formula)
        if key + "_lamp_block" in items:
            put(key + "_lamp_block", batch({key: 5, "minecraft:glass": 4}, 1, bills))
    # A reed segment yields one paper sheet. Recover one cellulose repeat per sheet.
    put("minecraft:paper", fibre(1))
    put("chemlib:periodic_table", batch({"minecraft:paper": 1, "chemlib:hydrogen": 8}, 1, bills))
