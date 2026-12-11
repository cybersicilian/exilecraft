"""Yield ladders for the third Curve law (yields_rise): how much a road gives, carried through a chain of recipes.

A ladder (tools/progression/gtnh.json, `ladders`) names `from` (an item or #tag, or null for per craft), `to`, and rungs,
each a chain of recipe ids. A rung's yield is the expected count of `to` per one `from`: each step's output that the next
step eats (or `to`, at the end) over what it ate of the step before. Expected counts read Create's chances as
probabilities, except a sequenced assembly's, which are weights among its results. Yields are per thousand. A rung's act
is the latest of the chain's ingredients' seed acts and its recipes' declared acts (gtnh.json `_act`, the lab's ring). Used by curve_graph.py.
"""


def ingredients(r):
    """(id or #tag, count) of what one craft eats."""
    if "pattern" in r and isinstance(r.get("key"), dict):
        out = []
        for ch, ing in r["key"].items():
            n = sum(row.count(ch) for row in r["pattern"])
            out += [(x, n) for x in one(ing)]
        return out
    if isinstance(r.get("ingredients"), list):
        out = []
        for g in r["ingredients"]:
            out += [(x, g.get("count", 1) if isinstance(g, dict) else 1) for x in one(g)]
        return out
    if "ingredient" in r:
        return [(x, 1) for x in one(r["ingredient"])]
    return []


def one(g):
    if isinstance(g, list):
        return [x for e in g for x in one(e)]
    if isinstance(g, dict):
        if "tag" in g:
            return ["#" + g["tag"]]
        if "item" in g:
            return [g["item"]]
    return []


def outputs(r):
    """(id, expected count) of what one craft gives."""
    if "result" in r and "byproducts" in r:  # the lab
        return [(o["item"], o.get("count", 1)) for o in [r["result"]] + r["byproducts"]]
    res = r.get("results")
    if isinstance(res, list):
        weights = r.get("type") == "create:sequenced_assembly"
        total = sum(e.get("chance", 1) for e in res) if weights else 1
        return [(e.get("id") or e.get("item"), e.get("count", 1) * (e.get("chance", 1) / total if weights else e.get("chance", 1)))
                for e in res]
    res = r.get("result")
    if isinstance(res, dict):
        return [(res.get("id") or res.get("item"), res.get("count", 1))]
    return []


def matches(x, want, members):
    if x == want:
        return True
    if want.startswith("#") and not x.startswith("#"):
        return x in members(want[1:])
    return False


def rung_yield(chain, frm, to, recs, members):
    y, carrier = 1.0, frm
    for i, rid in enumerate(chain):
        r = recs[rid]
        if carrier is not None:
            ate = sum(n for x, n in ingredients(r) if matches(x, carrier, members) or x == carrier)
            if not ate:
                raise SystemExit(f"ladder: {rid} eats no {carrier}")
            y /= ate
        if i + 1 < len(chain):
            nxt = ingredients(recs[chain[i + 1]])
            made = [(o, n) for o, n in outputs(r) if any(o == x or matches(o, x, members) for x, _ in nxt)]
            if not made:
                raise SystemExit(f"ladder: {rid} makes nothing {chain[i + 1]} eats")
            carrier, n = max(made, key=lambda t: t[1])
            y *= n
        else:
            y *= sum(n for o, n in outputs(r) if matches(o, to, members))
    return int(round(y * 1000))


def ladders(spec, recs, lab, members, seed, declared):
    allr = dict(recs)
    allr.update(lab)
    out = []
    for name, lad in spec.items():
        if name.startswith("_"):
            continue
        rungs = []
        for chain in lad["rungs"]:
            missing = [c for c in chain if c not in allr]
            if missing:
                raise SystemExit(f"ladder {name}: no recipe {missing}")
            act = max([seed.get(x, 0) for c in chain for x, _ in ingredients(allr[c])] + [declared.get(c, 0) for c in chain])
            rungs.append((act, rung_yield(chain, lad["from"], lad["to"], allr, members)))
        out.append((name, rungs))
    return out
