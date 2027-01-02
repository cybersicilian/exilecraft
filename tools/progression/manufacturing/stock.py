"""Check finished stock and timber profiles after every provider and recipe rule has run."""
from __future__ import annotations

from collections import Counter

from recipe_stations import Unifier
import workshop_stock
from .families import FRAME, PEG
from .inventory import labels, slots

TOOLS = "exile_core:tool_shapeless"
SAW = "#exile_core:tools/saws"
WOODEN_RODS = {"minecraft:stick", "#c:rods/wooden"}
SCREWS = "#c:screws"


def stock_routes(inv):
    """Look up products, not recipe IDs. Old variants remain legal inputs only."""
    problems = []
    unifier = Unifier(inv.tags)
    forms = {"rods": workshop_stock.RODS, "wires": workshop_stock.WIRES, "plates": workshop_stock.PLATES}
    owners = {PEG, workshop_stock.SCREWS}
    for form, choices in forms.items():
        for metal, item in choices.items():
            tag = f"c:{form}/{metal}"
            owners.add(item)
            if item not in inv.tags.items(tag) or unifier.item(item) != item:
                problems.append(f"{item} is not the preferred stock in {tag}")
    # Include tagged parts from other metal families, even when this generator has no recipe for them.
    for name in inv.pack.tags:
        namespace, _, path = name.partition(":item/")
        form, _, metal = path.partition("/")
        if namespace != "c" or form not in ("rods", "wires", "plates", "gears"):
            continue
        if f"c:item/ingots/{metal}" in inv.pack.tags:
            owners.update(unifier.items(inv.tags.items("c:" + path)))
    for item, owner in unifier.map.items():
        if item != owner and owner in owners:
            for route in inv.after.get(item, ()):
                problems.append(f"{route.id} produces {item} instead of {owner}")

    # Reuse the generator's input and tool pairs. Check the final bills independently of their paths.
    for _, bill in workshop_stock.outputs():
        if bill.get("type") != TOOLS:
            continue
        item, count = bill["result"]["id"], bill["result"]["count"]
        material, tool = bill["ingredients"]
        routes = inv.after.get(item, ())
        hands = [r for r in routes if r.stage in ("hand", "bench")]
        if (len(hands) != 1 or hands[0].row.get("type") != TOOLS or hands[0].count != count
                or len(hands[0].bill) != 2 or material not in hands[0].bill or tool not in hands[0].bill):
            problems.append(f"{item} needs one hand route for {count} with {tool} and {material}")
        machines = [r for r in routes if r.row.get("type") in ("create:cutting", "createaddition:rolling")]
        if not machines or any(r.bill != [material] or r.count != count * 2 for r in machines):
            problems.append(f"{item} needs powered batches of {2 * count} from one {material}")
    for item in owners:
        stations = Counter(r.row.get("type") for r in inv.after.get(item, ()))
        for kind in ("create:cutting", "createaddition:rolling", "create:pressing"):
            if stations[kind] > 1:
                problems.append(f"{item} has {stations[kind]} competing {kind} recipes")
    return problems


def ingot_stock(route):
    return any(name.startswith("#c:ingots/") or name.endswith("_ingot") for name in route.names)


def profile(r):
    """Identify the initial hand build. Recolouring and turning finished parts are separate."""
    item = r.product
    if r.stage != "hand":
        return None
    if item.endswith(("_stairs", "_stair")) or item.startswith("immersiveengineering:stairs_"):
        if not item.endswith("_vertical_stairs") and {PEG, FRAME} <= r.names:
            return "stairs"
    if item.endswith("_slab") or item.startswith("immersiveengineering:slab_"):
        if SAW in r.names:
            return "slabs"
    if item.endswith("_fence") and ({PEG, SCREWS}.intersection(r.names) or ingot_stock(r)):
        return "fences"
    return None


def wooden_rod(part):
    """Stock is fitted before ingredient roles run. A mixed slot may still contain a board."""
    names = labels(part)
    return bool(names) and names <= WOODEN_RODS


def joinery_routes(inv):
    """Match the actual timber, including the complete species swap, without inferring it from the ID."""
    problems = []
    counts = Counter()
    for item, routes in inv.after.items():
        hands = [(r, role) for r in routes if (role := profile(r))]
        if not hands and not any(r.id.startswith(("exile_core:joinery/saw/", "exile_core:joinery/assembly/"))
                                 for r in routes):
            continue
        if len(hands) != 1:
            problems.append(f"{item} has {len(hands)} fitted hand profiles")
            continue
        hand, role = hands[0]
        fittings = {PEG, FRAME, SAW, SCREWS}
        stock = [x for x in hand.bill if not labels(x).intersection(fittings)]
        paid = Counter(key for part in hand.bill for key in labels(part) & fittings)
        timber = [x for x in stock if not wooden_rod(x)]
        if role == "stairs" and paid != {PEG: 2, FRAME: 1}:
            problems.append(f"{item} needs two pegs and a frame")
        if role == "fences":
            if ingot_stock(hand) and paid != {SCREWS: 2}:
                problems.append(f"{item} needs two sets of screws for metal stock")
            elif paid not in ({PEG: 2}, {SCREWS: 2}):
                problems.append(f"{item} needs a matched pair of fasteners")
        if role == "slabs" and (paid != {SAW: 1} or len(stock) != 2 or hand.count != 4):
            problems.append(f"{item} needs a saw and two boards for four slabs")
        for r in routes:
            if r.stage == "bench" or (r.stage == "hand" and r is not hand and any(x in stock for x in r.bill)):
                problems.append(f"{r.id} skips the hand fittings for {item}")
        saws = [r for r in routes if r.row.get("type") == "create:cutting"]
        assemblies = [r for r in routes if r.row.get("type") == "create:mechanical_crafting"]
        if not stock:
            problems.append(f"{item} has no profile stock")
        elif (role == "fences" and assemblies) or not timber or any(x != timber[0] for x in timber):
            counts["assembled " + role] += 1
            batch = max(4, len(stock)) if role == "stairs" else hand.count
            if saws or len(assemblies) != 1 or assemblies[0].bill != stock or assemblies[0].count != batch:
                problems.append(f"{item} needs one powered assembly with all structural parts for {batch}")
        else:
            counts["sawn " + role] += 1
            if role == "stairs":
                expected = 6 if item.endswith("_compact_stairs") else 3
                if len(stock) != expected or hand.count != (3 if item.endswith("_loft_stairs") else 4):
                    problems.append(f"{item} has the wrong timber bill or yield")
            if role == "fences" and (len(stock) != 6 or len(timber) != 2 or hand.count != 4):
                problems.append(f"{item} needs two boards and four wooden rods for four fence sections")
            count = 2 if role == "slabs" else 1
            if (assemblies or len(saws) != 1 or saws[0].bill != [timber[0]] or saws[0].count != count
                    or saws[0].row.get("processing_time") != 50):
                problems.append(f"{item} needs one 50-tick saw recipe for {count} from the matching wood")
    return problems, counts


def work_finishes(inv):
    """Do not let an unresolved template masquerade as a stock item or as a free finish."""
    problems, counts = [], Counter()
    for key, row in inv.pack.recipes.items():
        if not inv.pack.possible(row):
            continue
        for part in slots(row):
            if not isinstance(part, dict) or part.get("type") != "moonlight:block_type_swap":
                continue
            actual = inv.tags.species(part)
            if actual is part:
                problems.append(f"{key} unresolved {part.get('to')} profile for {part.get('ingredient')}")
            elif not any(i in inv.pack.items and i not in inv.pack.cut for i in inv.tags.choices(actual)):
                problems.append(f"{key} no stock for {part.get('to')} profile {actual}")
            counts["wood slots"] += 1

    def check_pair(product, inspect):
        stages = set()
        for row in inv.after.get(product, ()):
            if row.stage not in ("hand", "assembly"):
                continue
            stages.add(row.stage)
            inspect(row)
        if stages != {"hand", "assembly"}:
            problems.append(f"{product} needs both a bench and a driven finish")

    def table(route):
        coffee = route.product.removesuffix("glass_table") + "coffee_table"
        end = route.product.removesuffix("glass_table") + "end_table"
        slots = [inv.tags.choices(p) for p in route.bill]
        if not any(coffee in s and s <= {coffee, end} for s in slots) or not inv.after.get(coffee):
            problems.append(f"{route.id} needs a craftable matching base {coffee}")
        size = 3 if route.stage == "hand" else 2
        clear = inv.tags.items("c:glass_blocks/colorless") | {"minecraft:glass"}
        tops = sum("minecraft:glass" in s and s <= clear for s in slots)
        if len(slots) != size or tops != 1 or route.count != 1:
            problems.append(f"{route.id} needs one full glass top per table")
        if (route.stage == "hand") != ("#exile_core:seals" in route.names):
            problems.append(f"{route.id} should use a seal only by hand")

    def wire(route):
        bare = route.product.removesuffix("_ins")
        bill = Counter(name for p in route.bill for name in labels(p))
        canvas = 5 if route.stage == "hand" else 2
        if route.count != 4 or bill != {bare: 4, "farmersdelight:canvas": canvas}:
            problems.append(f"{route.id} expected four matching coils and {canvas} canvas per four")

    for product in inv.before.keys() | inv.after.keys():
        if product in inv.pack.cut or product not in inv.pack.items:
            continue
        if product.startswith(("mcwfurnitures:", "everycomp:mcfur/")) and product.endswith("_glass_table"):
            check_pair(product, table)
            counts["glass tables"] += 1
        if product.startswith("immersiveengineering:wirecoil_") and product.endswith("_ins"):
            check_pair(product, wire)
            for strip in inv.after.get(product.removesuffix("_ins"), ()):
                if product in strip.names and strip.count > sum(product in labels(p) for p in strip.bill):
                    problems.append(f"{strip.id} strips more wire than it takes")
            counts["insulated coils"] += 1
        if product.startswith("interiors:") and product.endswith("_chair"):
            kind = "floor_chair" if product.endswith("_floor_chair") else "chair"
            chair = "#interiors:" + kind + "s"
            colour = product.split(":")[1].removesuffix("_" + kind)
            original = any(chair in labels(part) for key in inv.before.get(product, ())
                           for part in slots(inv.prior[key]))
            tints = [r for r in inv.after.get(product, ()) if chair in r.names]
            if original and not tints:
                problems.append(f"{product} lost its {kind} recolouring route")
            for route in tints:
                cost = Counter(name for p in route.bill for name in labels(p))
                pigments = ("#c:dyes/" + colour, "#exile_core:finishes/" + colour)
                if route.count != 1 or not any(cost == {chair: 1, tint: 1} for tint in pigments):
                    problems.append(f"{route.id} must recolour one matching chair with {colour} pigment")
                counts["chair tints"] += 1
    return problems, counts
