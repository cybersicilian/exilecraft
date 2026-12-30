"""Compile actual choices, batches and by-products into a joint material balance."""
from __future__ import annotations

from collections import Counter
from fractions import Fraction

from .checks import alive
from .conservation import TYPES, liquid_name, recovery, stacks
from .flows import Flow, Result, solve
from .inventory import Inventory, labels, slots

SEQUENCE = "create:sequenced_assembly"
ADDITIONAL = {"exile_core:shaped", "exile_core:shaped_colour", SEQUENCE}
EXTRA = {"exile_core:workshop", "exile_core:handwork", "exile_core:kiln_firing", "exile_core:clay_forming"}


def materials(row):
    """A held tool stays with the deployer. Each loop pays for all other steps again."""
    kind = row["type"]
    parts = slots(row)
    if (kind == "create:deploying" and row.get("keep_held_item")) or kind == "exile_core:handwork":
        parts = parts[:1]
    if kind != SEQUENCE:
        return parts
    extra = []
    for step in row.get("sequence", []):
        if step.get("type") not in {"create:deploying", "create:pressing", "create:cutting", "create:filling"}:
            return []
        extra.extend(materials(step)[1:])
    return parts + extra * row.get("loops", 1)


def assembly_yields(row):
    """Create sequences choose one weighted result. Ordinary processing rolls each stack."""
    results = row.get("results", [])
    total = sum(Fraction(str(r.get("chance", 1))) for r in results)
    if total > 0:
        for r in results:
            normalized = {**r, "chance": 1}
            for item, units in stacks({"result": normalized}):
                yield item, units * Fraction(str(r.get("chance", 1))) / total


FILLED_MOLD = "exile_tinkers:filled_ingot_mold"


def mold_charge(part):
    """MoldPour stores a concrete fluid ID. The face tint is cosmetic, the fill is not."""
    if not isinstance(part, dict) or part.get("strict"):
        return None
    if part.get("id") != FILLED_MOLD and not (
            part.get("type") == "neoforge:components" and part.get("items") == FILLED_MOLD):
        return None
    state = part.get("components")
    if not isinstance(state, dict) or state.keys() - {"exile_tinkers:mold_fluid", "minecraft:dyed_color"}:
        return None
    fluid = state.get("exile_tinkers:mold_fluid")
    if isinstance(fluid, str) and ":" in fluid:
        return f"{FILLED_MOLD}[{fluid}]"
    return None


def melt(fluid):
    """Match the same common molten material names as the casting and refund checks."""
    if not isinstance(fluid, dict) or not isinstance(fluid.get("amount"), int) or fluid["amount"] <= 0:
        return None
    name = liquid_name(fluid)
    if not name:
        return None
    return ("fluid/" if ":" in name else "molten/") + name


def priced(rows: list[Flow], virtual: set[str], label: str) -> Result:
    result = solve(rows, virtual)
    print(f"{label} — {result.rows:,} flows, {result.remaining:,} after pruning, "
          f"{result.stocks:,} stock and choice balances", flush=True)
    if result.finding:
        print("  Surplus " + ", ".join(f"{n} {k}" for k, n in sorted(result.finding.surplus.items())))
        for times, step in result.finding.steps:
            print(f"  {times} × {step.name}")
    else:
        print("  Verified exact material balances.", flush=True)
    return result


class Network:
    """One token pays for one alternative. Avoid a Cartesian product across tag slots."""

    def __init__(self, inv: Inventory):
        self.inv = inv
        self.choices = {}
        self.virtual = set()
        self.fixed = []
        self.expected = []
        self.count = Counter()
        self.skipped = Counter()

    def edge(self, key, change):
        edge = Flow(key, change)
        self.fixed.append(edge)
        self.expected.append(edge)

    def select(self, part, *, output=False):
        if isinstance(part, dict):
            part = part.get("basePredicate", part)
        charge = mold_charge(part)
        if charge and alive(self.inv.pack, FILLED_MOLD):
            return charge
        options = frozenset(i for i in self.inv.tags.choices(part) if alive(self.inv.pack, i))
        if not options:
            return None
        if len(options) == 1:
            return next(iter(options))
        # Picking an output must never create a free conversion between members of an input tag.
        index = (options, output)
        if index not in self.choices:
            key = "@" + str(len(self.choices))
            self.choices[index] = key
            self.virtual.add(key)
            for item in sorted(options):
                source, dest = (key, item) if output else (item, key)
                self.edge(f"choose {source} → {dest}", {source: -1, dest: 1})
        return self.choices[index]

    def decorative(self, key, row):
        for part in slots(row):
            for tag in sorted(labels(part)):
                if not tag.startswith("#"):
                    continue
                self.virtual.add(tag)
                for item in sorted(self.inv.tags.items(tag[1:])):
                    if alive(self.inv.pack, item):
                        self.edge(f"{key} {item} → {tag}", {item: -1, tag: 1})
                        self.edge(f"{key} {tag} → {item}", {tag: -1, item: 1})

    def add(self, key, inputs, fixed, expected):
        if not inputs or not expected:
            self.skipped["no resolved cost or return"] += 1
            return
        self.count["mixed bills" if len(inputs) > 1 else "single stock"] += 1
        constant = Counter(fixed)
        constant.subtract(inputs)
        constant = {item: n for item, n in constant.items() if n}
        if fixed == expected:
            self.edge(key, constant)
        else:
            self.fixed.append(Flow(key, constant))
            variable = Counter(expected)
            variable.subtract(inputs)
            self.expected.append(Flow(key, {item: n for item, n in variable.items() if n}))

    def foundry(self, key, row):
        melting = row["type"] == "tconstruct:melting"
        fluid = row.get("result" if melting else "fluid")
        name = melt(fluid)
        if not name or row.get("rate"):
            self.skipped["other fluid or variable rate"] += 1
            return
        inputs, outputs = Counter(), Counter()
        if melting:
            stock = self.select(row["ingredient"])
            if not stock:
                self.skipped["unresolved foundry stock"] += 1
                return
            inputs[stock] += 1
            outputs[name] += fluid["amount"]
        else:
            inputs[name] += fluid["amount"]
            if row.get("cast_consumed"):
                cast = self.select(row.get("cast"))
                if not cast:
                    self.skipped["unresolved foundry stock"] += 1
                    return
                inputs[cast] += 1
            result = row.get("result")
            if isinstance(result, dict) and ("material" in result or "components" in result):
                self.skipped["component-dependent cast"] += 1
                return
            product = self.select(result, output=True)
            if not product:
                self.skipped["unresolved foundry stock"] += 1
                return
            outputs[product] += result.get("count", 1) if isinstance(result, dict) else 1
        self.count["foundry"] += 1
        self.add(key, inputs, outputs, outputs)

    def industrial(self, row, fixed, expected):
        """A press or saw can select a preferred member of an output tag."""
        def emit(stack, scale=1):
            product = self.select(stack, output=True)
            if product:
                n = scale * stack.get("count", 1)
                expected[product] += n
                if scale == 1:
                    fixed[product] += n

        emit(row["result"])
        for side in row.get("secondaries", ()):
            emit(side["output"], Fraction(str(side.get("chance", 1))))
        for side in row.get("secondaryOutputs", ()):
            emit(side)

    def recipe(self, key, row):
        kind = row["type"]
        if kind == "chipped:workbench":
            self.decorative(key, row)
            return
        if "fluid" in row or "fluids" in row:
            self.skipped["other fluid or variable rate"] += 1
            return
        inputs, fixed, expected = Counter(), Counter(), Counter()
        for part in materials(row):
            if any(i.startswith("#exile_core:tools/") for i in labels(part)):
                continue
            if isinstance(part, dict) and ("fluid" in part or "amount" in part):
                item = melt(part)
                if not item:
                    self.skipped["other fluid or variable rate"] += 1
                    return
                inputs[item] += part["amount"]
                continue
            item = self.select(part)
            n = part.get("count", 1) if isinstance(part, dict) else 1
            if not item or not isinstance(n, int) or n < 1:
                self.skipped["unresolved input"] += 1
                return
            inputs[item] += n
        if kind == SEQUENCE:
            for item, n in assembly_yields(row):
                if alive(self.inv.pack, item):
                    expected[item] += n
            if len(row.get("results", [])) == 1:
                fixed.update(expected)
            self.count["sequences"] += 1
        elif kind.startswith("immersiveengineering:"):
            self.industrial(row, fixed, expected)
        else:
            for weighted, table in [(False, fixed), (True, expected)]:
                for item, n in stacks(row, weighted):
                    if alive(self.inv.pack, item):
                        table[item] += n
            for stack in row.get("results", ()):
                charge = mold_charge(stack)
                if charge and alive(self.inv.pack, FILLED_MOLD):
                    units = stack.get("count", 1)
                    chance = Fraction(str(stack.get("chance", 1)))
                    expected[charge] += units * chance
                    if chance == 1:
                        fixed[charge] += units
                name = melt(stack)
                if name and stack.get("chance", 1) == 1:
                    expected[name] += stack["amount"]
                    fixed[name] += stack["amount"]
        self.add(key, inputs, fixed, expected)

    def compile(self):
        for key, row in sorted(self.inv.pack.recipes.items()):
            if not self.inv.pack.possible(row):
                continue
            kind = row.get("type")
            if kind in TYPES | ADDITIONAL | {"chipped:workbench"}:
                self.recipe(key, row)
            elif kind in {"create:filling", "create:emptying"}:
                # Other containers have their own empty-item and fluid semantics.
                if any(map(mold_charge, slots(row))) or any(map(mold_charge, row.get("results", ()))):
                    self.recipe(key, row)
        for key, row in recovery(self.inv):
            self.foundry(key, row)
        for routes in self.inv.after.values():
            for route in routes:
                if route.row.get("type") in EXTRA and "source" in route.row:
                    self.recipe(route.id, route.row)
        return self


def check(inv):
    network = Network(inv).compile()
    print("Material flows — " + ", ".join(f"{n:,} {label}" for label, n in network.count.items()), flush=True)
    print("Skipped among supported operations — "
          + ", ".join(f"{n:,} {label}" for label, n in network.skipped.items()), flush=True)
    fixed = priced(network.fixed, network.virtual, "Guaranteed returns")
    expected = priced(network.expected, network.virtual, "Expected returns")
    return int(bool(fixed.finding or expected.finding))
