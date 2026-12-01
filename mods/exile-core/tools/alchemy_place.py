"""3D placement and route checks for the alchemy maps (Ian, 1 Dec 2026).

Imported by gen_alchemy.py. Position alone decides what a brew becomes, so:

* every node sits where its ideal recipe (its herb keys, then its reagents) takes the marker, nudged to the nearest
  free spot in 3D; a crowded spot tries the brew's other depths before moving sideways, so the cauldron's volume
  fills instead of its surface;
* each node is a field (gen_alchemy.FIELD): between neighbours the fields overlap and a brew pumped there blends weaker
  versions of both (AlchemyCauldron.heat), so dense regions give the most varied potions;
* `route` mirrors AlchemySolver's greedy search (exile-rules), and `check` asserts three roads to every node: its
  ideal ingredients alone, a creative recipe without its herb keys, and, for a node above or below the surface,
  other reagents than its own.
"""
import math

U = 0.35  # AlchemyConfig.ungroundScale: share of a leg an unground ingredient walks
GRINDS = (1, 0.75, 0.5, 0.25, 0)  # AlchemySolver.GRINDS
AIM = 0.2  # AlchemySolver.AIM
MIN_SEP = 2.1  # centres apart in 3D: each node keeps a core where it brews alone
CURDLE_ROOM = 1.5  # a node's centre stays a field radius clear of any curdle sphere


def scale(g):
    return U + (1 - U) * g


def legs3(path):
    return [(l[0], l[1], l[2] if len(l) > 2 else 0.0) for l in path]


class Pot:
    """One map as the route check sees it: nodes (id -> (pos, field radius)), curdle spheres, rim and depth."""

    def __init__(self, outer, depth, nodes, curdles):
        self.outer, self.depth, self.nodes, self.curdles = outer, depth, nodes, curdles

    def strongest(self, p):
        """The strongest field at p (ties by id), as AlchemyCauldron.fields() orders them, or None outside every field."""
        inside = [(-(1 - math.dist(p, c) / r), i) for i, (c, r) in self.nodes.items() if math.dist(p, c) <= r]
        return min(inside)[1] if inside else None

    def _hits(self, a, b):
        d = [b[k] - a[k] for k in range(3)]
        qa = sum(x * x for x in d)
        for (cx, cy, cz, r) in self.curdles:
            f = (a[0] - cx, a[1] - cy, a[2] - cz)
            if sum(x * x for x in f) < r * r:
                return True
            if qa == 0:
                continue
            qb = 2 * sum(f[k] * d[k] for k in range(3))
            qc = sum(x * x for x in f) - r * r
            disc = qb * qb - 4 * qa * qc
            if disc > 0:
                t = (-qb - math.sqrt(disc)) / (2 * qa)
                if 0 <= t <= 1:
                    return True
        return False

    def stir_out(self, marker, path, grind):
        """The marker after adding one ingredient at a grind and stirring it out, or None (curdled, or stopped at the rim)."""
        k = scale(grind)
        at = marker
        for leg in path:
            at = (at[0] + leg[0] * k, at[1] + leg[1] * k, at[2] + leg[2] * k)
            tgt = (at[0], at[1], max(-self.depth, min(self.depth, at[2])))
            if math.hypot(tgt[0], tgt[1]) > self.outer + 1e-9 or self._hits(marker, tgt):
                return None
            marker = tgt
        return marker


def route(pot, target, pool, ingredients, max_adds=8):
    """AlchemySolver.steer on a fresh cauldron: the ingredients added, or None when the target can't be brought to strongest."""
    goal, r = pot.nodes[target]
    marker, used = (0.0, 0.0, 0.0), []
    for _ in range(max_adds):
        if math.dist(marker, goal) <= r * AIM:
            break
        best = (math.dist(marker, goal) - 1e-9, None, None)
        for i in pool:
            for g in GRINDS:
                m = pot.stir_out(marker, ingredients[i], g)
                if m is not None and math.dist(m, goal) < best[0]:
                    best = (math.dist(m, goal), m, i)
        if best[1] is None:
            break
        marker = best[1]
        used.append(best[2])
    return used if pot.strongest(marker) == target else None


def settle(order, ideal, depths, fits, placed):
    """Places each id in order at the free 3D spot nearest its ideal plan point. depths[id] lists (z, reagents) choices,
    preferred first; at each ring outward every choice is tried before the ring grows. Returns id -> reagents chosen."""
    chosen = {}
    for i in order:
        x0, y0 = ideal[i]
        spot = None
        for ring in range(0, 160):
            r = ring * 0.15
            for z, reagents in depths[i]:
                for step in range(max(1, ring * 6)):
                    t = 2 * math.pi * step / max(1, ring * 6)
                    p = (x0 + r * math.sin(t), y0 + r * math.cos(t), z)
                    if fits(i, p) and all(math.dist(p, q) >= MIN_SEP for q in placed.values()):
                        spot = (p, reagents)
                        break
                if spot:
                    break
            if spot:
                break
        assert spot, ("no room on the map for", i)
        placed[i] = spot[0]
        chosen[i] = spot[1]
    return chosen


def depth_choices(target, sign, palette, act):
    """Single-reagent depths for an auto-assigned node: the brew's side (rise or sink) first, nearest the target first,
    then the other side. palette: reagent -> (rise, act)."""
    ok = [(rise, r) for r, (rise, a) in palette.items() if a <= act]
    same = sorted((p for p in ok if p[0] * sign > 0), key=lambda p: (abs(abs(p[0]) - target), p[1]))
    other = sorted((p for p in ok if p[0] * sign < 0), key=lambda p: (abs(abs(p[0]) - target), p[1]))
    return [(rise, [r]) for rise, r in same + other]


def check(pots, homes, keys, ingredients, reagent_act, acts):
    """Every node's three roads (module docstring). Returns the failures as (node, road) pairs."""
    fails = []
    rising = {i for i, p in ingredients.items() if any(l[2] for l in p)}
    for i, b in homes.items():
        pot = pots[b]
        act = acts[i]
        fair = [g for g in ingredients if g not in rising or reagent_act.get(g, 0) <= act]
        if route(pot, i, list(dict.fromkeys(keys[i])), ingredients) is None:
            fails.append((i, "ideal"))
        herbs = {k for k in keys[i] if k not in rising}
        if route(pot, i, [g for g in fair if g not in herbs], ingredients, 10) is None:
            fails.append((i, "creative"))
        if abs(pot.nodes[i][0][2]) > 1e-9:
            own = {k for k in keys[i] if k in rising}
            if route(pot, i, [g for g in fair if g not in own], ingredients, 10) is None:
                fails.append((i, "other reagents"))
    return fails
