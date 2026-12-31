"""Count paid stock, include reclaim and detect multiplicative cycles with exact ratios."""
from __future__ import annotations

from collections import Counter, defaultdict
from fractions import Fraction
import re

from .checks import alive
from .families import family_of
from .inventory import labels, slots

UNITS = {"ingots": 90, "nuggets": 10, "storage_blocks": 810, "plates": 90, "rods": 45, "wires": 45, "gears": 360}
# Minimal paid metal for an intact body, even if the particular pack has no reclaimer for it.
IRON = {"bucket": 270, "chain": 110, "iron_bars": 30, "rail": 30, "minecart": 450, "hopper": 450,
        "lantern": 40, "soul_lantern": 40, "tripwire_hook": 20, "iron_ingot": 90, "iron_nugget": 10}
GLASS = {"minecraft:glass": 1000, "minecraft:glass_bottle": 1000, "minecraft:glass_pane": 250}
CLAY = {"minecraft:clay_ball": 16, "minecraft:clay": 64, "exile_core:unfired_bowl": 36,
        "exile_core:unfired_flower_pot": 40, "exile_core:unfired_bricks": 64}
TYPES = {"create:mechanical_crafting", "minecraft:crafting_shaped", "minecraft:crafting_shapeless",
         "minecraft:stonecutting", "woodworks:sawmill", "exile_core:tool_shapeless", "minecraft:smelting",
         "minecraft:blasting", "create:splashing", "create:pressing", "create:cutting", "createaddition:rolling",
         "create:compacting", "create:mixing", "create:deploying", "create:milling", "create:crushing",
         "immersiveengineering:metal_press", "immersiveengineering:crusher", "farmersdelight:cutting",
         "immersiveengineering:sawmill", "create:haunting", "twilightforest:drying", "exile_core:kiln_firing"}


def item_stacks(row):
    """Yield (item, count, chance) for plain and nested results. Skip fluids and functional components."""
    for key in ("result", "results", "output", "outputs"):
        value = row.get(key)
        for stack in (value if isinstance(value, list) else [value]):
            if isinstance(stack, str):
                yield stack, 1, 1
            if not isinstance(stack, dict) or "amount" in stack:
                continue
            chance = stack.get("chance", 1)
            if not isinstance(chance, (float, int)) or chance <= 0:
                continue
            name = stack.get("item", stack)
            if isinstance(name, dict):
                if "components" in name:
                    # A colour-only lamp or cushion still has its full material value.
                    # Pool decorative dyes but keep levels, fluid, contents and tool state opaque.
                    parts = name["components"]
                    if not isinstance(parts, dict) or set(parts) != {"minecraft:block_state"}:
                        continue
                    state = parts["minecraft:block_state"]
                    if not isinstance(state, dict) or not state or not state.keys() <= {"color", "dyed"}:
                        continue
                item = name.get("id")
                n = name.get("count", stack.get("count", 1))
            else:
                item, n = name, stack.get("count", 1)
            if isinstance(item, str) and isinstance(n, int) and n > 0:
                yield item, n, chance


def stacks(row, weighted=False):
    """The risk scan includes exact expected byproduct yields. Other callers need guaranteed quantities."""
    for item, n, chance in item_stacks(row):
        if chance == 1:
            yield item, n
        elif weighted:
            yield item, n * Fraction(str(chance))


def recovery(inv):
    for key, row in inv.pack.recipes.items():
        if row.get("type") in ("tconstruct:melting", "tconstruct:casting_table", "tconstruct:casting_basin"):
            if inv.pack.possible(row):
                yield key, row
    yield from getattr(inv, "recovery_rows", ())


def casting(inv, reclaim, issues, count):
    """A cast cannot melt back into more than it took. Check every possible tag member."""
    for key, row in recovery(inv):
        if row.get("type") == "tconstruct:melting" or row.get("cast_consumed"):
            continue
        fluid, result = row.get("fluid", {}), row.get("result")
        if not isinstance(fluid, dict) or not isinstance(fluid.get("amount"), int):
            continue
        liquid = liquid_name(fluid)
        if not liquid or liquid not in reclaim:
            continue
        if isinstance(result, str):
            choices, n = [result], 1
        elif isinstance(result, dict) and not result.get("material"):
            choices, n = inv.tags.choices(result), result.get("count", 1)
        else:
            continue
        for item in choices:
            refund = reclaim[liquid].get(item)
            if not refund:
                continue
            count["casting refunds"] += 1
            if refund * n > fluid["amount"]:
                issues.append(f"{key} casts {n} {item} from {fluid['amount']} and recovers {refund * n} {liquid}")


def liquid_name(liquid):
    """The common tag and the concrete molten fluid have the same material unit."""
    name = liquid.get("tag", liquid.get("fluid", liquid.get("id", "")))
    if not isinstance(name, str):
        return None
    if name in {"tconstruct:seared_stone", "tconstruct:scorched_stone"}:
        return name
    # Oritech registers the still form under this prefix in the same common molten tags.
    if name.startswith("oritech:still_molten_"):
        return name.removeprefix("oritech:still_molten_")
    if ":molten_" in name:
        return name.partition(":molten_")[2]
    return None


def profile_bills(inv, reclaim, problems, count):
    """Compare a whole batch with the cheapest eligible melting stock for its shape.

    Stone stairs, walls and slabs can mix whole blocks, half blocks and mortar.
    Only compare like fluids. Unrelated mortar and a reusable tool add no stock.
    """
    for liquid, values in reclaim.items():
        for item, amount in values.items():
            if not item.endswith(("_slab", "_stairs", "_wall")):
                continue
            for route in inv.after.get(item, ()):
                if not route.bill or route.row.get("type") not in TYPES:
                    continue
                paid = 0
                for part in route.bill:
                    if isinstance(part, dict) and part.get("tag", "").startswith("exile_core:tools/"):
                        continue
                    if isinstance(part, dict) and part.get("tag") == "exile_core:mortar":
                        # The joint may be prepared mortar or grout. No clay or seared refund is guaranteed.
                        continue
                    if isinstance(part, dict) and part.get("item") == "minecraft:clay_ball":
                        paid += values.get("minecraft:clay_ball", 0)
                        continue
                    choices = {i for i in inv.tags.choices(part) if alive(inv.pack, i)}
                    if not choices or not choices.issubset(values):
                        break  # A source material without a melt price needs the wider flow check.
                    paid += min(values[i] for i in choices)
                else:
                    count["profile bills"] += 1
                    if route.count * amount > paid:
                        problems.append(f"{route.id} pays {paid} of {liquid} and recovers "
                                        f"{route.count * amount} from {route.count} {item}")


def melt_values(inv):
    reclaim = defaultdict(dict)
    for _, row in recovery(inv):
        if row.get("type") != "tconstruct:melting" or row.get("rate"):
            continue
        liquid = row["result"]
        metal = liquid_name(liquid)
        if not metal:
            continue
        for item in inv.tags.choices(row["ingredient"]):
            if alive(inv.pack, item):
                reclaim[metal][item] = max(reclaim[metal].get(item, 0), liquid["amount"])
    return reclaim


def amounts_paid(inv, reclaim):
    """Millibuckets for metals and glass. Clay uses sixteenths of a ball."""
    values = defaultdict(dict)
    for k, n in IRON.items():
        values["iron"]["minecraft:" + k] = n
    values["glass"].update(GLASS)
    values["clay"].update(CLAY)
    for ball in inv.tags.items("exile_core:pottery/clay"):
        values["clay"][ball] = CLAY["minecraft:clay_ball"]
    for block in inv.tags.items("exile_core:pottery/clay_blocks"):
        values["clay"][block] = CLAY["minecraft:clay"]
    for tag in inv.pack.tags:
        m = re.fullmatch(r"c:item/(ingots|nuggets|storage_blocks|plates|rods|wires|gears)/([a-z_]+)", tag)
        # Nine ingots make a metal block. Gems and clay use different casting units.
        if m and m[2] in reclaim and ("c:item/ingots/" + m[2]) in inv.pack.tags:
            for i in inv.tags.items("c:" + m[1] + "/" + m[2]):
                values[m[2]][i] = UNITS[m[1]]
    for tag, n in (("c:glass_blocks", 1000), ("c:glass", 1000), ("c:glass_panes", 250)):
        for i in inv.tags.items(tag):
            values["glass"][i] = n
    for i in inv.after:
        # These parts are cut from windows and washed through the #c:glass_panes recipe.
        if i.startswith("create:") and i.endswith("_window") and i + "_pane" in values["glass"]:
            values["glass"][i] = 1000
        if i.endswith("_stained_glass_pane"):
            values["glass"].setdefault(i, 250)
        if i.endswith("_glass"):
            values["glass"].setdefault(i, 500 if ":slab_" in i else 1000)
    return values


def restricted_stone_yield(route, prior):
    """Excluding partial stone profiles does not introduce the provider's original ore yield."""
    if route.row.get("type") not in ("create:crushing", "create:milling") or len(route.bill) != 1:
        return False
    slot = route.bill[0]
    # Create disambiguates item and fluid tags with a one-entry alternatives list.
    if isinstance(slot, list) and len(slot) == 1:
        slot = slot[0]
    if not isinstance(slot, dict) or slot.get("type") != "neoforge:difference" or not slot.get("subtracted"):
        return False
    base = slot.get("base")
    if not isinstance(base, dict) or ":stone_types/" not in str(base.get("tag", "")):
        return False
    # Putting back the exact input must reproduce everything, including secondary chances and yields.
    return {**route.row, "ingredients": [base]} == prior.get(route.id)


def bills(inv, problems, count):
    reclaim = melt_values(inv)
    casting(inv, reclaim, problems, count)
    profile_bills(inv, reclaim, problems, count)
    values = amounts_paid(inv, reclaim)
    for stock, parts in values.items():
        for item, n in parts.items():
            refund = reclaim.get(stock, {}).get(item, 0)
            if stock == "clay":
                # Compare the clay voxel budget with molten clay in the same units.
                n = Fraction(n * 250, 16)
            if refund and refund > n:
                problems.append(f"{item} gives back {refund} of {stock}, paid {n}")
    count["melt pairs"] = sum(len(items) for items in reclaim.values())
    for stock, items in values.items():
        for item, n in items.items():
            if not family_of(item) and stock != "clay":
                continue
            if not alive(inv.pack, item):
                continue
            for r in inv.after.get(item, ()):
                if r.row.get("type") not in TYPES or not r.bill:
                    continue
                if not (r.changed or r.id.startswith(("exile_core:manufacturing/", "exile_core:stock/"))
                        or r.row.get("type") in {"createaddition:rolling", "create:pressing"}
                        or (item in GLASS or item in {"minecraft:" + s for s in IRON})
                        or (stock == "glass" and item.endswith("_glass_pane"))):
                    continue
                # Returning a full container, recolouring and deco conversion are not forming from raw inputs.
                have = 0
                for slot in r.bill:
                    choices = [x for x in inv.tags.choices(slot) if alive(inv.pack, x)]
                    amounts = [items.get(i, 0) for i in choices]
                    if any(amounts) and not all(amounts) and len(choices) > 1:
                        # Some cosmetic blocks have no melting recipe but count as full glass in that tag.
                        if stock != "glass":
                            problems.append(f"{r.id} accepts unpriced {stock} stock {slot}")
                    have += min(amounts, default=0)
                if not have and not (r.changed or r.id.startswith("exile_core:manufacturing/")):
                    continue
                if not have and restricted_stone_yield(r, inv.prior):
                    continue
                if not have and stock == "glass" and any("seaglass" in x for x in r.names):
                    continue
                count["material bills"] += 1
                want = r.count * max(n, reclaim.get(stock, {}).get(item, 0))
                if want > have:
                    problems.append(f"{r.id} uses {have} of {stock} but yields {want} as {item}")
    return values


def split(graph):
    """Strongly connected components without recursive DFS or a third-party graph library."""
    reverse = defaultdict(set)
    for a, choices in graph.items():
        for b in choices:
            reverse[b].add(a)
    seen, order = set(), []
    for node in graph:
        stack = [(node, False)]
        while stack:
            v, done = stack.pop()
            if done:
                order.append(v)
            elif v not in seen:
                seen.add(v)
                stack.append((v, True))
                stack.extend((x, False) for x in graph.get(v, ()) if x not in seen)
    while order:
        root = order.pop()
        if root not in seen:
            continue
        component, todo = set(), [root]
        while todo:
            v = todo.pop()
            if v in seen:
                seen.remove(v)
                component.add(v)
                todo.extend(reverse[v] & seen)
        yield component


def gains(graph, nodes):
    """Relax exact yield products. An improvement on pass |V| is a repeatable positive cycle."""
    value, parent = dict.fromkeys(nodes, Fraction(1)), {}
    edges = [(a, b, r, key) for a in sorted(nodes) for b, (r, key) in graph.get(a, {}).items() if b in nodes]
    for _ in range(len(nodes)):
        last = None
        for a, b, ratio, key in edges:
            candidate = value[a] * ratio
            if candidate > value[b]:
                parent[b] = (a, key, ratio)
                value[b] = candidate
                last = b
        if last is None:
            return None
    for _ in range(len(nodes)):
        last = parent[last][0]
    chain, current, factor = [], last, Fraction(1)
    while True:
        prev, key, ratio = parent[current]
        chain.append(f"{prev} via {key}")
        factor *= ratio
        current = prev
        if current == last:
            return f"{factor}x " + " -> ".join(reversed(chain)) + " -> " + last


def conversions(inv, count, weighted=False):
    """One-stock edges. A tool is reusable, a second material or process fluid is a cost."""
    graph = defaultdict(dict)

    def add(a, b, out, used, key):
        ratio = Fraction(out, used)
        if b not in graph[a] or graph[a][b][0] < ratio:
            graph[a][b] = (ratio, key)

    for key, row in sorted(inv.pack.recipes.items()):
        if not inv.pack.possible(row):
            continue
        kind = row.get("type")
        if kind == "chipped:workbench":
            for part in slots(row):
                for tag in labels(part):
                    if not tag.startswith("#"):
                        continue
                    members = [i for i in inv.tags.items(tag[1:]) if alive(inv.pack, i)]
                    if not members:
                        continue
                    count["decorative groups"] += 1
                    for i in members:
                        add(i, tag, 1, 1, key)
                        add(tag, i, 1, 1, key)
            continue
        if kind not in TYPES:
            continue
        yields = Counter()
        for item, n in stacks(row, weighted):
            if alive(inv.pack, item):
                yields[item] += n
        if not yields:
            continue
        choices, used = None, 0
        for part in slots(row):
            if any(i.startswith("#exile_core:tools/") for i in labels(part)):
                continue
            if isinstance(part, dict) and ("fluid" in part or "amount" in part):
                choices = None
                break
            options = inv.tags.choices(part)
            choices = options if choices is None else choices & options
            if not choices:
                break
            used += part.get("count", 1) if isinstance(part, dict) else 1
        if not choices or not used:
            continue
        for a in sorted(choices):
            if alive(inv.pack, a):
                for b, n in yields.items():
                    add(a, b, n, used, key)
    count["conversion edges"] = sum(len(options) for options in graph.values())
    return graph


def examine(inv, economy, *, weighted=True):
    problems, count = [], Counter()
    bills(inv, problems, count)
    graph = conversions(inv, count, weighted)
    priced = {item for ids in economy.items.values() for item in ids}
    for nodes in split(graph):
        if not any(family_of(i) or i in priced for i in nodes):
            continue
        if len(nodes) == 1:
            first = next(iter(nodes))
            if first not in graph.get(first, {}):
                continue
        count["reversible groups"] += 1
        issue = gains(graph, nodes)
        if issue:
            problems.append("Conversion loop " + issue)
    return sorted(set(problems)), dict(count)
