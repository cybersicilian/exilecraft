#!/usr/bin/env python3
"""Check paid flaws against every species, class and even the union of all boon immunities.

The proof factors by flaw. Unique verbs ensure taking another flaw cannot remove this
one's contribution. Upper bounds include unavailable boons and impossible combinations.
Timing and gameplay interactions have separate trials in docs/creation-playtests.md.
"""
from collections import Counter

from check_traits import DATA, DRAWS, active_feats, gate_tags, load, verbs


def immunity(effects):
    return frozenset(key for key, value in effects.get("sickness", {}).items() if value == 0)


def check_trigger(who, body, flaw):
    """Distinct verb IDs alone cannot show that the player can incur the penalty or avoid it."""
    rule = flaw.get("trigger")
    if not rule:
        return
    if "set_pace" in body and rule["cost"] in {"slow", "fatigue"}:
        raise ValueError(f"{who}: immune to {flaw['id']}")
    if ("unfed" in body and rule["on"] == "eat") or ("dry" in body and rule["on"] == "drink"):
        raise ValueError(f"{who}: no ordinary need for {flaw['id']}")
    tags = set(gate_tags(rule["when"]))
    for slot, verb in (("helm", "bare_head"), ("chest", "bare_chest"), ("legs", "bare_legs"), ("boots", "bare_feet")):
        if verb in body and tags.intersection({slot, "full_armour"}):
            raise ValueError(f"{who}: cannot change {slot} to play around {flaw['id']}")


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

    blocked = {}
    for a, others in rules["exclusions"].items():
        for b in others:
            blocked.setdefault(a, set()).add(b)
            blocked.setdefault(b, set()).add(a)
    repeated = [v for v, n in Counter(v for f in flaws.values() for v in verbs(f)).items() if n > 1]
    if repeated:
        raise ValueError(f"shared flaw verbs need pairwise review: {repeated}")
    worst = frozenset().union(*boons.values())
    # A drawn class can already hold two paid boons, three flaws and one random boon.
    # At most six of these exclude other boons, and three are boons already in hand.
    max_loss = max((len(ids & ordinary) for ids in blocked.values()), default=0)
    if len(ordinary) - 3 - 6 * max_loss < 1:
        raise ValueError("cannot guarantee two distinct compatible Unremembered boons")

    checked = 0
    for race in species:
        sid, effects = race["id"], race["effects"]
        eligible = {key for key, flaw in flaws.items() if sid not in flaw.get("spares", [])}
        body = set(verbs(effects))
        for key in eligible:
            check_trigger(sid, body, flaws[key])
            check_price(sid, effects, [flaws[key]], worst | immunity(effects))
            checked += 1
        for bg in classes:
            name, grant, price = bg["id"], bg.get("boon"), bg["flaw"]
            if price not in eligible:
                price = rules["class_substitutes"][price]
            if (name in DRAWS) != (not grant) or (grant and grant not in boons):
                raise ValueError(f"{name}: inconsistent class grant")
            expected = 2 if name in DRAWS else prices.get(grant, 1)
            if price not in eligible or prices.get(price, 1) != expected or grant in blocked.get(price, ()):
                raise ValueError(f"{sid}/{name}: invalid class price {price}")
            removed = {price, grant} | blocked.get(price, set()) | blocked.get(grant, set())
            # Count one only when every possible representative of a family is available.
            families = {f.get("family") for f in flaws.values() if f.get("family")}
            available = sum(not flaws[k].get("family") for k in eligible - removed)
            available += sum(all(k in eligible - removed for k, f in flaws.items() if f.get("family") == family)
                             for family in families)
            if available < 10 or len(boons.keys() - removed) < 10:
                raise ValueError(f"{sid}/{name}: fewer than ten choices")
    print(f"{len(species) * len(classes):,} race/class pairs, {checked:,} species/flaw costs "
          f"against combined immunities, {sum(map(len, blocked.values())) // 2} exclusions passed")


def boon_effects():
    effects = load("characters/feats.json")["feats"]
    for feat in active_feats(DATA):
        if not feat.get("knack"):
            yield feat, effects.get(feat["id"], {})


if __name__ == "__main__":
    audit()
