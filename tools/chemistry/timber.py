"""Paid joinery stock. Counts are per finished piece, never per crafting operation."""
from collections import Counter
from fractions import Fraction
import json
from pathlib import Path
from balance import positive

DATA = Path(__file__).with_name("timber_inputs.json")
# A cellulose repeat has six carbon, ten hydrogen and five oxygen units.
# A board carries 64 repeats. The mill pays six boards, a kerf and a bark strip.
# The modeled kerf and bark strip each occupy one eighth board.
BOARD = 64
KERF = BARK = BOARD // 8
SAWN = 6 * BOARD + KERF
WHOLE = SAWN + BARK


def fibre(repeats):
    return {s: Fraction(n * repeats) for s, n in {"C": 6, "H": 10, "O": 5}.items()}


def timber(items, species):
    """Only use cellulose-only stock. Composite and mineralized woods need separate bills."""
    rows = {}
    def put(key, count):
        if items.get(key) == "C H O":
            rows[key] = fibre(count)
    put("minecraft:stick", BOARD // 2)
    put("immersiveengineering:sawdust", KERF)
    put("immersive_weathering:bark", BARK)
    for wood in species:
        name, stem = wood.split(":")
        if items.get(wood + "_planks") != "C H O":
            continue
        for form, amount in {"planks": BOARD, "log": WHOLE, "wood": WHOLE, "slab": BOARD // 2,
                             "stairs": BOARD, "fence": BOARD, "beam": BOARD * 2}.items():
            put(wood + "_" + form, amount)
        for form in ("log", "wood"):
            put(f"{name}:stripped_{stem}_{form}", SAWN)
        put(f"immersive_weathering:{stem}_bark", BARK)
    return rows


def batch(inputs, yield_count, bills):
    if not inputs or inputs.keys() - bills.keys():
        return None
    total = Counter()
    for key, count in inputs.items():
        for symbol, amount in bills[key].items():
            total[symbol] += positive(count) * Fraction(amount)
    return {symbol: n / positive(yield_count) for symbol, n in total.items()}


def add_timber(bills, items):
    data = json.loads(DATA.read_text())
    rows = timber(items, data["species"])
    if rows.keys() & bills.keys():
        raise ValueError("overlap in timber anchors")
    bills.update(rows)
    pending = dict(data["recipes"])
    while pending:
        resolved = {}
        for product, (count, inputs) in pending.items():
            amounts = batch(inputs, count, bills)
            if amounts:
                if not product.startswith("everycomp:") or product in bills:
                    raise ValueError("invalid captured output " + product)
                resolved[product] = amounts
        if not resolved:
            raise ValueError("cyclic or missing timber stock " + min(pending))
        bills.update(resolved)
        for product in resolved:
            del pending[product]
