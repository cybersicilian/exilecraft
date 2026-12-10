"""Roads into brews that are already on the map: a path for a new ingredient that carries the marker onto one node.

A side-file ingredient (another mod's herb, a critter part) often keys no brew of its own: it is one more road to a
brew that exists (README rule 13). This finds it a plan path that, ground and stirred with the brew's own reagents
(the ones that walk up or down; an element reagent also walks out, and the path covers the rest), brings that brew to
strongest, checked with alchemy_place.route against the maps as written, so the
road is real rather than a guess. It moves no node and changes no other ingredient.

    roads = alchemy_roads.Roads(data_dir)          # data/exile_core/exile, read as written
    path = roads.find("starwort", "arcane")        # [[east, north], ...] or an AssertionError
"""
import json
import math
import os

import alchemy_place

# A road is n of the ingredient (more for a far node), each a bent pair of legs so it is not a straight core heading.
COUNTS = (2, 3, 1, 4, 5)
BENDS = (0.35, -0.35, 0.0, 0.6, -0.6)


class Roads:
    def __init__(self, data):
        self.data = data
        self.pots, self.homes = {}, {}
        acts = []
        for f in sorted(os.listdir(os.path.join(data, "alchemy_maps"))):
            with open(os.path.join(data, "alchemy_maps", f)) as fh:
                m = json.load(fh)
            nodes = {n["id"]: ((n["x"], n["y"], n.get("z", 0)), n["radius"]) for n in m["nodes"]}
            self.pots[m["base"]] = alchemy_place.Pot(m["outer_radius"], m["inner_radius"] / 2, nodes,
                                                     [(c["x"], c["y"], c.get("z", 0), c["radius"]) for c in m["curdles"]])
            acts.append((m["act"], m["base"]))
        for _, base in sorted(acts):  # a node's home is the earliest base that holds it
            for i in self.pots[base].nodes:
                self.homes.setdefault(i, base)
        with open(os.path.join(data, "alchemy_ingredients", "roster.json")) as fh:
            self.legs = {i: alchemy_place.legs3(o["path"]) for i, o in json.load(fh)["ingredients"].items()}
        with open(os.path.join(data, "alchemy_effects", "roster.json")) as fh:
            self.effects = json.load(fh)["effects"]

    def reagents(self, brew):
        """The brew's own ingredients that move the marker up or down: a road still needs them to reach its depth."""
        return [k for k in self.effects[brew]["ingredients"] if k in self.legs and any(l[2] for l in self.legs[k])]

    def find(self, ing, brew):
        """A plan path for `ing` that, with the brew's reagents, brings `brew` to strongest on its home base."""
        pot = self.pots[self.homes[brew]]
        (gx, gy, _), _ = pot.nodes[brew]
        pool = self.reagents(brew)
        # an element reagent walks out across the plan as well: the plant covers what is left (a far brew's second herb)
        gx -= sum(l[0] for k in pool for l in self.legs[k])
        gy -= sum(l[1] for k in pool for l in self.legs[k])
        for n in COUNTS:
            vx, vy = gx / n, gy / n
            length = math.hypot(vx, vy)
            if length > 9:  # no single ingredient walks further than an element reagent
                continue
            for bend in BENDS:
                px, py = -vy * bend, vx * bend  # a sideways push out on the first leg and back on the second
                path = [[round(vx / 2 + px, 3), round(vy / 2 + py, 3)], [round(vx / 2 - px, 3), round(vy / 2 - py, 3)]]
                legs = dict(self.legs, **{ing: alchemy_place.legs3(path)})
                used = alchemy_place.route(pot, brew, [ing] + pool, legs)
                if used is not None and ing in used:
                    return path
        raise AssertionError(("no road found", ing, brew, self.homes[brew]))

    def check(self, ing, path, brew):
        """True when `path` is still a road into `brew` (for an audit after the maps are regenerated)."""
        pot = self.pots[self.homes[brew]]
        legs = dict(self.legs, **{ing: alchemy_place.legs3(path)})
        used = alchemy_place.route(pot, brew, [ing] + self.reagents(brew), legs)
        return used is not None and ing in used
