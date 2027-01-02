"""Exact element accounting. All vectors use the same unit per item or per mB."""
from collections import Counter
from fractions import Fraction
from dataclasses import dataclass
from itertools import product
from math import prod


class Unsupported(ValueError):
    pass


def positive(n):
    if type(n) is not int or n <= 0:
        raise Unsupported(f"invalid count {n}")
    return n


def vector(row, symbols):
    if not isinstance(row, dict) or not row or row.keys() - symbols:
        raise Unsupported(f"invalid element vector {row}")
    result = {}
    for key, value in row.items():
        if type(value) not in (int, str):
            raise Unsupported("inexact quantity")
        amount = Fraction(value)
        if amount <= 0:
            raise Unsupported("nonpositive quantity")
        result[key] = amount
    return result


@dataclass(frozen=True)
class Outcome:
    inputs: Counter
    outputs: Counter
    returns: Counter
    catalysts: Counter
    waste: Counter

    def delta(self, bills):
        totals = Counter()
        for side, sign in [(self.inputs, -1), (self.outputs, 1), (self.returns, 1),
                           (self.waste, 1), (self.catalysts, 0)]:
            for key, count in side.items():
                for symbol, amount in bills[key].items():
                    totals[symbol] += sign * amount * positive(count)
        return {k: str(v) for k, v in totals.items() if v > 0}


def fields(row, allowed):
    if not isinstance(row, dict) or row.keys() - set(allowed.split()):
        raise Unsupported(f"unexpected fields {str(row)[:180]}")


def stack(row):
    if isinstance(row, str):
        row = {"id": row}
    if isinstance(row, dict) and row.get("type") == "neoforge:single" and "fluid" in row:
        row = row.copy()
        del row["type"]
    fields(row, "id item count fluid amount")
    if len(row.keys() & {"id", "item", "fluid"}) != 1:
        raise Unsupported("ambiguous stack")
    if "fluid" in row:
        fields(row, "fluid amount")
        return Counter({"fluid/" + row["fluid"]: positive(row["amount"])})
    if "amount" in row:
        raise Unsupported("unknown amount")
    key = row.get("item", row.get("id"))
    if isinstance(key, dict):
        fields(key, "id count")
        if "count" in row and "count" in key:
            raise Unsupported("nested count")
        return stack(key) if "count" not in row else stack(dict(key, count=row["count"]))
    if not isinstance(key, str) or ":" not in key or key.startswith("#"):
        raise Unsupported("invalid item")
    return Counter({key: positive(row.get("count", 1))})


def options(row, tags):
    if isinstance(row, list):
        if not row:
            raise Unsupported("empty ingredient")
        return [s for x in row for s in options(x, tags)]
    if isinstance(row, dict) and "tag" in row:
        fields(row, "tag count")
        keys = tags.get(row["tag"])
        if not keys:
            raise Unsupported("unresolved tag " + row["tag"])
        return [stack(dict(id=k, count=row.get("count", 1))) for k in keys]
    return [stack(row)]


def processing_options(row, tags):
    if isinstance(row, dict) and row.get("type") == "neoforge:tag":
        fields(row, "type amount tag")
        keys = tags.get("fluid/" + row["tag"])
        if not isinstance(keys, list) or not keys:
            raise Unsupported("unresolved fluid tag " + row["tag"])
        return [stack({"fluid": k, "amount": row["amount"]}) for k in keys]
    return options(row, tags)


def processing_results(rows):
    if not isinstance(rows, list):
        raise Unsupported("missing processing results")
    results = []
    for row in rows:
        if isinstance(row, dict) and "amount" in row and "id" in row:
            fields(row, "id amount")
            row = {"fluid": row["id"], "amount": row["amount"]}
        results.append(row)
    return results


def outputs(rows):
    if not isinstance(rows, list) or not rows:
        raise Unsupported("missing results")
    for row in rows:
        if isinstance(row, dict) and "chance" in row:
            row = row.copy()
            chance = row.pop("chance")
            if type(chance) not in (float, int) or not 0 < chance <= 1:
                raise Unsupported("invalid chance")
            if chance < 1:
                yield [Counter(), stack(row)]
                continue
        yield [stack(row)]


GRID = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", "exile_core:shaped", "exile_core:tool_shapeless"}
COOK = {"minecraft:smelting", "minecraft:blasting", "minecraft:smoking",
        "minecraft:campfire_cooking", "minecraft:stonecutting"}
CREATE = {"create:" + k for k in ("crushing", "mixing", "compacting", "splashing",
          "milling", "pressing", "cutting", "filling", "emptying", "haunting", "deploying", "sandpaper_polishing", "item_application")}


def returned(consumed, kind, remainders):
    back = Counter()
    for key, n in consumed.items():
        if key in remainders:
            if kind not in GRID:
                raise Unsupported("machine container handling " + key)
            for item, count in stack(remainders[key]).items():
                back[item] += n * count
    return back


def witnesses(slots, drops, catalysts, kind, remainders, bills):
    """Prove independent choices without enumerating their Cartesian product.

    Every optional drop adds nonnegative quantities, so take all rolls. For
    each element choose the least net payment in each slot independently.
    This constructs a real worst case for that element, including returns.
    Never use this reduction to infer quantities or for coupled choices.
    """
    output = sum((choices[-1] for choices in drops), Counter())
    symbols = set()
    priced = []
    missing = set()
    for slot in slots:
        choices = []
        for choice in slot:
            back = returned(choice, kind, remainders)
            cost = Counter()
            for side, sign in ((choice, 1), (back, -1)):
                for key, n in side.items():
                    if not bills.get(key):
                        missing.add(key)
                        continue
                    for symbol, amount in bills[key].items():
                        cost[symbol] += sign * n * amount
                        if sign < 0:
                            symbols.add(symbol)
            choices.append((choice, back, cost))
        priced.append(choices)
    for key in output.keys() | catalysts.keys():
        if not bills.get(key):
            missing.add(key)
        else:
            symbols.update(bills[key])
    if missing:
        raise MissingStock(sorted(missing))
    seen = set()
    for symbol in sorted(symbols):
        indices = tuple(min(range(len(slot)), key=lambda i: slot[i][2][symbol]) for slot in priced)
        if indices in seen:
            continue
        seen.add(indices)
        selected = [slot[i] for slot, i in zip(priced, indices)]
        yield Outcome(sum((x[0] for x in selected), Counter()), output,
                      sum((x[1] for x in selected), Counter()), catalysts, Counter())


class MissingStock(ValueError):
    pass


def assembly(row, tags, remainders, bills):
    """A completed loop consumes each deployment. Weighted results are exclusive."""
    fields(row, "type ingredient transitional_item loops sequence results")
    base = row["ingredient"]
    fields(row["transitional_item"], "id count")
    middle = stack(row["transitional_item"])
    if not isinstance(row["sequence"], list) or not isinstance(row["results"], list):
        raise Unsupported("invalid assembly lists")
    if sum(middle.values()) != 1 or not row["sequence"] or not row["results"]:
        raise Unsupported("invalid assembly")
    # Interruption may expose the workpiece after the first operation.
    for choice in options(base, tags):
        if sum(choice.values()) != 1:
            raise Unsupported("non-unit assembly base")
    # Each workpiece is exposed only after the first operation consumes
    # its materials. Audit that prefix independently of the final payout.
    parts = []
    for index, step in enumerate(row["sequence"]):
        fields(step, "type ingredients results")
        kind = step["type"]
        raw = step["ingredients"]
        if kind not in ("create:deploying", "create:pressing") or len(raw) != (2 if kind == "create:deploying" else 1):
            raise Unsupported("unsupported assembly step")
        if options(raw[0], tags) != [middle] or list(outputs(step["results"])) != [[middle]]:
            raise Unsupported("changed workpiece")
        if any(sum(choice.values()) != 1 for slot in raw[1:] for choice in options(slot, tags)):
            raise Unsupported("non-unit deployment")
        parts.extend(raw[1:])
        if index == 0:
            prefix = {"type": "create:mixing", "ingredients": [base] + parts,
                      "results": [row["transitional_item"]]}
            yield from expand(prefix, tags, remainders, audit_bills=bills)
    loops = positive(row["loops"])
    if loops > 256 or loops * len(parts) > 1024:
        raise Unsupported("assembly too large")
    for result in row["results"]:
        fields(result, "id count chance")
        result = result.copy()
        weight = result.pop("chance", 1)
        if type(weight) not in (float, int) or not 0 < weight < float("inf"):
            raise Unsupported("invalid assembly weight")
        route = {"type": "create:mixing", "ingredients": [base] + parts * loops, "results": [result]}
        yield from expand(route, tags, remainders, audit_bills=bills)


def expand(row, tags, remainders, *, audit_bills=None):
    kind = row["type"]
    common = "type category group show_notification "
    catalysts = Counter()
    if kind == "create:sequenced_assembly":
        yield from assembly(row, tags, remainders, audit_bills)
        return
    if kind == "chipped:workbench":
        # Only entries of a matching ingredient are interchangeable. Check both
        # directions against one member to prove equality without a quadratic scan.
        fields(row, "type ingredients")
        if not isinstance(row["ingredients"], list) or not row["ingredients"]:
            raise Unsupported("missing finish groups")
        for group in row["ingredients"]:
            members = options(group, tags)
            if any(sum(member.values()) != 1 for member in members):
                raise Unsupported("non-unit finish")
            pivot = members[0]
            for member in members:
                yield Outcome(pivot, member, Counter(), Counter(), Counter())
                if member != pivot:
                    yield Outcome(member, pivot, Counter(), Counter(), Counter())
        return
    if kind in GRID or kind == "create:mechanical_crafting":
        if kind.endswith("shapeless"):
            fields(row, common + "ingredients result")
            raw = row["ingredients"]
        else:
            fields(row, common + "pattern key result accept_mirrored")
            raw = [row["key"][c] for line in row["pattern"] for c in line if c != " "]
        results = [row["result"]]
    elif kind == "kaleidoscope_cookery:millstone":
        fields(row, "type ingredient result")
        raw, results = [row["ingredient"]], [row["result"]]
    elif kind == "minecraft:smithing_transform":
        # Only the fixed substrate changes. Copied base components cancel
        # on both sides. Reject result patches and custom ingredients.
        fields(row, "type template base addition result")
        raw = [row[k] for k in ("template", "base", "addition")]
        for ingredient in raw:
            fields(ingredient, "item tag")
        fields(row["result"], "id count")
        if row["result"].get("count", 1) != 1:
            raise Unsupported("smithing would duplicate base components")
        results = [row["result"]]
    elif kind in COOK:
        fields(row, common + "ingredient result experience cookingtime")
        raw, results = [row["ingredient"]], [row["result"]]
    elif kind == "ae2:charger":
        fields(row, "type ingredient result")
        raw, results = [row["ingredient"]], [row["result"]]
    elif kind == "ae2:transform":
        # Environmental conditions do not contribute material.
        fields(row, "type ingredients result")
        raw, results = row["ingredients"], [row["result"]]
    elif kind == "ae2:inscriber":
        fields(row, "type ingredients mode result")
        slots = row["ingredients"]
        fields(slots, "top middle bottom")
        raw, results = [slots["middle"]], [row["result"]]
        if row["mode"] not in ("press", "inscribe"):
            raise Unsupported("unknown press behavior")
        for position in ("top", "bottom"):
            if position not in slots:
                continue
            if row["mode"] == "press":
                raw.append(slots[position])
            else:
                dies = options(slots[position], tags)
                if len(dies) != 1 or sum(dies[0].values()) != 1:
                    raise Unsupported("ambiguous retained die")
                catalysts.update(dies[0])
    elif kind in ("createaddition:rolling", "oritech:foundry", "oritech:assembler"):
        fields(row, "type ingredients results" + (" time" if kind.startswith("oritech:") else ""))
        raw, results = row["ingredients"], row["results"]
        if kind == "createaddition:rolling" and len(raw) != 1:
            raise Unsupported("unexpected rolling input")
    elif kind in CREATE:
        fields(row, "type ingredients results heat_requirement processing_time keep_held_item")
        raw, results = row["ingredients"], row["results"]
        if "keep_held_item" in row:
            if kind != "create:deploying" or type(row["keep_held_item"]) is not bool or len(raw) != 2:
                raise Unsupported("unknown catalyst")
            if row["keep_held_item"]:
                held = options(raw[1], tags)
                if len(held) != 1:
                    raise Unsupported("multiple catalysts")
                catalysts, raw = held[0], raw[:1]
    else:
        raise Unsupported("unhandled type " + kind)
    if not isinstance(raw, list) or not raw:
        raise Unsupported("missing inputs")
    if kind in CREATE:
        slots = [processing_options(x, tags) for x in raw]
        results = processing_results(results)
    else:
        slots = [options(x, tags) for x in raw]
    if kind == "exile_core:tool_shapeless":
        # ToolShapelessRecipe replaces the normal remainder with a worn
        # copy. Assume it survives. Breaking on this use can only lose stock.
        tools = tags.get("exile_core:tools")
        if not isinstance(tools, list) or not tools:
            raise Unsupported("missing tool membership")
        remainders = dict(remainders)
        for key in tools:
            remainders[key] = key
    drops = list(outputs(results))
    if kind == "create:emptying":
        # The drain returns the shell explicitly. Require that output on
        # every roll before suppressing the grid-only crafting remainder.
        if len(slots) != 1:
            raise Unsupported("ambiguous drain input")
        guaranteed = sum((choices[0] for choices in drops if len(choices) == 1), Counter())
        for choice in slots[0]:
            key, count = next(iter(choice.items()))
            if count != 1 or key.startswith("fluid/"):
                raise Unsupported("unknown drain container")
            if key in remainders and not stack(remainders[key]) <= guaranteed:
                raise Unsupported("missing drain return " + key)
        remainders = {}
    size = prod(map(len, slots + drops))
    if size > 256 and audit_bills is not None:
        yield from witnesses(slots, drops, catalysts, kind, remainders, audit_bills)
        return
    if size > 65536:
        raise Unsupported("branch limit")
    for combo in product(*slots):
        consumed = sum(combo, Counter())
        back = returned(consumed, kind, remainders)
        for branch in product(*drops):
            yield Outcome(consumed, sum(branch, Counter()), back, catalysts, Counter())


def check_trims(row, tags, remainders, bills, evidence):
    """Require the observed single output to equal the base plus the new coating.

    This is stricter than the surplus check. No template or previous trim may
    subsidize the result. Replacing a coating discards the old one.
    """
    fields(row, "type template base addition")
    if not isinstance(evidence, dict) or not evidence:
        raise Unsupported("missing trim evidence")

    def members(role):
        fields(row[role], "item tag")
        keys = []
        for choice in options(row[role], tags):
            key, count = next(iter(choice.items()))
            if count != 1 or key in remainders:
                raise Unsupported("unexpected trim ingredient " + key)
            keys.append(key)
        return keys

    slots = [members(role) for role in ("template", "base", "addition")]
    missing = sorted(k for k in set().union(*slots) if not bills.get(k))
    if missing:
        raise MissingStock(missing)
    for template, base, material in product(*slots):
        expected = Counter(bills[base])
        expected.update(bills[material])
        actual = vector(evidence[template][base][material], expected.keys())
        if actual != expected:
            raise Unsupported(f"trim quantity mismatch {base} + {material}")


def check_pots(row, tags, remainders, bills, evidence):
    """The component stores four independent faces. Blank faces default to brick."""
    fields(row, "type category")
    tag = "minecraft:decorated_pot_ingredients"
    brick, pot = "minecraft:brick", "minecraft:decorated_pot"
    faces = tags.get(tag)
    if not isinstance(faces, list) or brick not in faces or not isinstance(evidence, dict):
        raise Unsupported("missing pot ingredients or samples")
    missing = sorted(k for k in {*faces, pot} if not bills.get(k))
    if missing:
        raise MissingStock(missing)
    if bills[pot] != {s: 4 * n for s, n in bills[brick].items()}:
        raise Unsupported("incorrect blank pot")
    for key in faces:
        if key in remainders:
            raise Unsupported("unexpected pot return " + key)
        samples = evidence[key]
        if not isinstance(samples, list) or len(samples) != 4:
            raise Unsupported("incomplete pot faces " + key)
        expected = Counter({s: 3 * n for s, n in bills[brick].items()})
        expected.update(bills[key])
        for sample in samples:
            if vector(sample, expected.keys()) != expected:
                raise Unsupported("incorrect pot face " + key)


def audit(recipes, bills, tags, remainders, *, trims=None, pots=None):
    for name, row in recipes.items():
        try:
            if row["type"] == "minecraft:crafting_decorated_pot":
                check_pots(row, tags, remainders, bills, (pots or {}).get(name))
                continue
            if row["type"] == "minecraft:smithing_trim":
                check_trims(row, tags, remainders, bills, (trims or {}).get(name))
                continue
            branches = expand(row, tags, remainders, audit_bills=bills)
            for index, outcome in enumerate(branches):
                required = set().union(outcome.inputs, outcome.outputs, outcome.returns,
                                       outcome.catalysts, outcome.waste)
                missing = sorted(k for k in required if not bills.get(k))
                if missing:
                    yield name, index, "missing", missing
                    continue
                delta = outcome.delta(bills)
                if delta:
                    yield name, index, "unbalanced", delta
        except MissingStock as err:
            yield name, None, "missing", err.args[0]
        except (ValueError, TypeError, KeyError, AttributeError) as err:
            yield name, None, "unsupported", str(err)
