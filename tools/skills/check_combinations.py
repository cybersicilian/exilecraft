#!/usr/bin/env python3
"""Check paid drawbacks on every creation sheet, including unordered Unremembered draws.

Group boon sets by the immunities they supply and their price. Every member of such a
group has the same result for these checks. Timing and damage rules have separate Java
tests and in-game scenarios in docs/creation-playtests.md. Run alongside check_traits.py.
"""
from collections import Counter
from functools import lru_cache
from itertools import combinations

from check_traits import DATA, DRAWS, active_feats, load, verbs


def picks(pool):
    for slots in range(3):
        yield from combinations(pool, slots)


def immunity(effects):
    return frozenset(key for key, value in effects.get("sickness", {}).items() if value == 0)


def check_price(who, effects, flaws, immune):
    """A paid effect must add something even after all immunities on the sheet."""
    seen = set(verbs(effects))
    if "set_pace" in seen:
        seen.update(("old_wound", "glass_bones", "vertigo"))
    if "unfed" in seen:
        seen.add("picky_eater")
    if effects.get("damage", {}).get("minecraft:on_fire") == 0:
        seen.add("kindled")
    for flaw in flaws:
        price = flaw["effects"]
        adds = set(verbs(price)) - seen
        illness = {key for key, factor in price.get("sickness", {}).items() if factor > 1}
        modifiers = [m for m in price.get("attributes", []) if m["amount"] < 0]
        if not adds and not modifiers and not illness - immune:
            raise ValueError(f"{who}: {flaw['id']} has no remaining cost with {sorted(immune)}")
        seen.update(adds)


def audit():
    rules = load("characters/trait_groups.json")
    prices = rules["trait_points"]
    species = load("characters/species.json")["species"]
    classes = load("backgrounds/landfall.json")["backgrounds"]
    flaws = {f["id"]: f for f in load("characters/flaws.json")["flaws"]}
    boons = {f["id"]: immunity(loadout) for f, loadout in boon_effects()}
    ordinary = {key for key in boons if prices.get(key, 1) == 1}

    def cost(ids):
        return sum(prices.get(key, 1) for key in ids)

    @lru_cache(None)
    def draws(excluded):
        # Removing a non-immune pick changes only the number of interchangeable draws.
        immune, plain = excluded
        available = [(key, boons[key]) for key in ordinary if key not in immune]
        options = [mask for key, mask in available if mask]
        options += [frozenset()] * (len(available) - len(options) - plain)
        if len(options) < 2:
            raise ValueError("too few distinct one-point draws")
        return Counter(a | b for a, b in combinations(options, 2))

    @lru_cache(None)
    def bundles(grant):
        groups = Counter()
        for chosen in picks(boons.keys() - {grant}):
            mask = frozenset().union(*(boons[key] for key in chosen))
            price = cost(chosen)
            if grant:
                groups[price, mask | boons[grant]] += 1
            else:
                held = ordinary.intersection(chosen)
                special = frozenset(key for key in held if boons[key])
                for other, n in draws((special, len(held - special))).items():
                    groups[price, mask | other] += n
        return groups

    @lru_cache(None)
    def affordable(grant, budget):
        totals = Counter()
        for (price, mask), n in bundles(grant).items():
            if price <= budget:
                totals[mask] += n
        return totals

    total = 0
    checked = set()
    for race in species:
        sid, effects = race["id"], race["effects"]
        eligible = {key for key, flaw in flaws.items() if sid not in flaw.get("spares", [])}
        for bg in classes:
            name, grant, price = bg["id"], bg.get("boon"), bg["flaw"]
            if price not in eligible:
                price = rules["class_substitutes"][price]
            if price not in eligible or cost([price]) != (2 if name in DRAWS else cost([grant])):
                raise ValueError(f"{sid}/{name}: invalid class price {price}")
            if (name in DRAWS) != (not grant):
                raise ValueError(f"{name}: inconsistent class grant")
            for extra in picks(eligible - {price}):
                families = [flaws[f]["family"] for f in extra if flaws[f].get("family")]
                if len(families) != len(set(families)):
                    continue
                budget = effects.get("trait_points", 0) + cost(extra)
                charged = frozenset((price, *extra))
                for mask, count in affordable(grant, budget).items():
                    immune = mask | immunity(effects)
                    key = (sid, charged, immune)
                    if key not in checked:
                        check_price(f"{sid}/{name}/{sorted(extra)}", effects,
                                    [flaws[f] for f in sorted(charged)], immune)
                        checked.add(key)
                    total += count
    print(f"{len(species) * len(classes):,} race/class pairs, {total:,} legal sheets including draw outcomes, "
          f"{len(checked):,} distinct race/flaw/immunity cases passed")


def boon_effects():
    effects = load("characters/feats.json")["feats"]
    for feat in active_feats(DATA):
        if not feat.get("knack"):
            yield feat, effects.get(feat["id"], {})


if __name__ == "__main__":
    audit()
