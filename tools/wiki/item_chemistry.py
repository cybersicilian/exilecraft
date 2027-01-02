"""Complete the authored item table. Keep compound identities independent of machine yields."""
from __future__ import annotations

import re
from functools import cache

from makeup import merge, merge_compounds


def chemicals(elements: list[dict], compounds: dict[str, dict]) -> dict[str, list[str]]:
    """Expand ChemLib components, including references to other compounds."""
    symbols = {e["name"]: e["abbreviation"] for e in elements}

    @cache
    def resolve(name: str, path: tuple[str, ...] = ()) -> list[str]:
        if name in symbols:
            return [symbols[name]]
        if name in path or name not in compounds:
            raise ValueError("Invalid chemical component " + " -> ".join((*path, name)))
        return merge(*(resolve(part["name"], (*path, name)) for part in compounds[name]["components"]))

    return {name: resolve(name) for name in (*symbols, *compounds)}


def chemical_form(path: str, substances: dict[str, list[str]]) -> list[str] | None:
    if path.endswith("_lamp_block") and path[:-11] in substances:
        return merge(substances[path[:-11]], ["Si", "O", "Cu"])
    return substances.get(path) or substances.get(re.sub(
        r"_(?:metal_block|block|dust|plate|nugget|ingot|bucket|gas|fluid|liquid)$", "", path))


def mineral_symbols(label: str) -> list[str]:
    # Skip title words. Include trace elements and the water in hydrated minerals.
    return merge(re.findall(r"[A-Z][a-z]?(?![a-z])", label.replace("nH₂O", "H₂O")))


def complete(items: dict[str, list[str]], minerals: dict[str, str], formulas: dict[str, str],
             substances: dict[str, list[str]]) -> None:
    for key in items:
        if key.startswith("chemlib:") and (row := chemical_form(key.split(":")[1], substances)):
            items[key] = row
    for key, label in minerals.items():
        symbols = mineral_symbols(label)
        if symbols:
            items[key] = merge(items.get(key, []), symbols)
    for key, formula in formulas.items():
        items[key] = merge(re.findall(r"[A-Z][a-z]?", formula))


def assemblies(items: dict[str, list[str]], bills: dict[str, dict]) -> None:
    """A paid assembly retains its fixed parts. Alternatives cannot establish an identity."""
    visiting: set[str] = set()
    done: set[str] = set()

    def visit(key: str) -> None:
        if key in done or key not in bills:
            return
        if key in visiting:
            raise ValueError(f"Cyclic assembly at {key}")
        visiting.add(key)
        parts = bills[key]["fixed"]
        for part in parts:
            visit(part)
        if parts:
            required = merge(*(items[part] for part in sorted(parts)))
            if sum(parts.values()) == bills[key]["slots"]:
                items[key] = required
            else:
                items[key] = merge(items.get(key, []), required)
        visiting.remove(key)
        done.add(key)

    for key in bills:
        visit(key)


def profiles(groups: dict[str, list[str]]) -> dict[str, list[str]]:
    rows = {}
    for symbols, keys in groups.items():
        for key in keys:
            if key in rows:
                raise ValueError(f"Conflicting item material for {key}")
            rows[key] = symbols.split()
    return rows


def author(items: dict[str, list[str]], materials: dict, minerals: dict[str, str], formulas: dict[str, str],
           elements: list[dict], compounds: dict[str, dict], bills: dict, parts: dict) -> None:
    """Approximate family profiles fill unresolved IDs. Explicit formulae and bills win."""
    for key, symbols in profiles(materials["estimates"]).items():
        items.setdefault(key, symbols)
    items.update(profiles(materials["fixed"]))
    substances = chemicals(elements, compounds) if elements else {}
    for name, symbols in substances.items():
        items.setdefault("chemlib:" + name, symbols)
    complete(items, minerals, formulas, substances)
    # A compound part contributes to the assembled item, but stays reloadable on its own stock.
    effective = dict(items)
    if parts:
        effective.update(merge_compounds(
            {k: " ".join(items.get(k, [])) for k in parts["items"]},
            {k: v["elements"] for k, v in parts["compounds"].items()}, parts["items"]))
    available = {k: bill for k, bill in bills.items() if all(p in effective for p in bill["fixed"])}
    assemblies(effective, available)
    items.update({k: effective[k] for k in available if k in effective})


def estimated_keys(items: dict[str, str], materials: dict) -> list[str]:
    return sorted(key for key, row in profiles(materials["estimates"]).items()
                  if items.get(key) == " ".join(row))


def generated(items: dict[str, list[str]], ids, definitions: dict, *, fitted: bool = False) -> None:
    """Project the requested registry IDs using the same stock as GeneratedMaterials.expand."""
    rules = [(re.compile(r["pattern"]), r["stock"], r.get("fitting")) for r in definitions["families"]]
    woods: dict[str, list[str]] = {}
    for key in items:
        if key.endswith("_planks"):
            mod, species = key.removesuffix("_planks").split(":", 1)
            woods.setdefault(mod, []).append(species)
    for names in woods.values():
        names.sort(key=len, reverse=True)
    for key in ids:
        mod, _, path = key.partition(":")
        if mod not in definitions["namespaces"]:
            continue
        stock = []
        for pattern, parts, fitting in rules:
            if pattern.fullmatch(key):
                stock.extend(parts)
                if fitted and fitting:
                    stock.append(fitting)
        if not stock:
            continue
        segments = path.split("/")
        if len(segments) >= 2:
            family, name = segments[-2:]
            wood = next((w for w in woods.get(family, ()) if f"_{w}_" in f"_{name}_"), None)
            if wood:
                stock = [f"{family}:{wood}_planks" if s == "minecraft:oak_planks" else s for s in stock]
        symbols = merge(items.get(key, []), *(items.get(part, []) for part in stock))
        if symbols:
            items[key] = symbols
