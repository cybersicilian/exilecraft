#!/usr/bin/env python3
"""Where a crafting recipe is worked, and what Almost Unified makes of its items: the two things that decide
whether two grid recipes meet in the game.

    StationModel(tags, roots).assign(rid, recipe_out, ring)  -> station id
    StationModel.meet(a, b)                                    -> whether one grid sees both recipes
    Unifier(tags).item(i)                                      -> the item Almost Unified turns i into

StationModel mirrors exile_core crafting/StationAssignments.java: a recipe id, then an id prefix, then an output tag,
then the result's food tier (exile/foods rows, else the exile_core:food/<tier> tags), then the mod; otherwise the
default station; a recipe too big for its station's grid moves to the smallest general station that fits it
(StationKind caps). A station's `also` list makes those stations' recipes too, and every station makes your own
grid's (exile_core:hand).

Unifier mirrors Almost Unified's materials config in pack/config/almostunified (tags with {material} placeholders,
mod priorities, priority overrides, ignored items, tag substitutions).
"""
import glob, json, os

from repo_paths import REPO

HAND = "exile_core:hand"
CAPS = {"exile_core:crafting_stump": 3, "exile_core:workbench": 4, "exile_core:engineering_bench": 5,
        "exile_core:grand_assembly_table": 6, "exile_core:prep_table": 3, "exile_core:arcana_bench": 3,
        "exile_core:sewing_table": 3, "exile_core:heartblood_altar": 3}
BY_RING = {4: "exile_core:workbench", 5: "exile_core:engineering_bench", 6: "exile_core:grand_assembly_table"}
TIERS = ("complex", "cooked", "campfire")


class StationModel:
    def __init__(self, tags, roots):
        self.tags = tags
        self.by_recipe, self.by_prefix, self.by_tag, self.by_tier, self.by_mod = {}, [], [], {}, {}
        self.also, self.default, self.food = {}, "exile_core:crafting_stump", {}
        for root in roots:
            for path in sorted(glob.glob(os.path.join(root, "*/exile/stations/*.json"))):
                with open(path, encoding="utf-8") as f:
                    o = json.load(f)
                sid = o["station"]
                if o.get("default"):
                    self.default = sid
                for r in o.get("recipes", []):
                    if r.endswith("*"):
                        self.by_prefix.append((r[:-1], sid))
                    else:
                        self.by_recipe[r] = sid
                self.by_tag += [(t, sid) for t in o.get("output_tags", [])]
                self.by_tier.update({t: sid for t in o.get("output_food_tiers", [])})
                self.by_mod.update({m: sid for m in o.get("mods", [])})
                self.also[sid] = set(o.get("also", []))
            for path in glob.glob(os.path.join(root, "*/exile/foods/*.json")):
                with open(path, encoding="utf-8") as f:
                    for item, row in json.load(f).items():
                        if isinstance(row, dict):
                            self.food[item] = row.get("tier", "raw")

    def tier(self, item):
        if item in self.food:
            return self.food[item]
        for t in TIERS:
            if item in self.tags.items(f"exile_core:food/{t}"):
                return t
        return None

    def assign(self, rid, out, ring):
        """(station, named) for a recipe id, its result item and the side of the grid it needs."""
        if rid in self.by_recipe:
            return self.by_recipe[rid], True
        for p, sid in self.by_prefix:
            if rid.startswith(p):
                return sid, True
        for t, sid in self.by_tag:
            if out in self.tags.items(t):
                return sid, True
        sid = self.by_tier.get(self.tier(out))
        if sid:
            return sid, True
        sid = self.by_mod.get(rid.split(":")[0])
        st, named = (sid, True) if sid else (self.default, False)
        if ring > CAPS.get(st, 3) and ring in BY_RING:
            return BY_RING[ring], True
        return st, named

    def grids(self, station):
        """Every grid that makes this station's recipes."""
        out = {station} | {s for s, also in self.also.items() if station in also}
        if station == HAND:
            out |= set(CAPS) | {HAND}
        return out

    def meet(self, a, b):
        """Whether some grid offers both: there the game makes only one of them from the same items."""
        return bool(self.grids(a) & self.grids(b))


class Unifier:
    def __init__(self, tags, config=os.path.join(REPO, "pack/config/almostunified")):
        self.map = {}
        try:
            with open(os.path.join(config, "unification/materials.json"), encoding="utf-8") as f:
                cfg = json.load(f)
            with open(os.path.join(config, "placeholders.json"), encoding="utf-8") as f:
                materials = json.load(f).get("material", [])
            with open(os.path.join(config, "tags.json"), encoding="utf-8") as f:
                subs = json.load(f).get("tag_substitutions", {})
        except OSError:
            return
        prio = cfg.get("mod_priorities", [])
        overrides = cfg.get("priority_overrides", {})
        ignored = set(cfg.get("ignored_items", []))
        names = []
        for t in cfg.get("tags", []):
            names += [t.replace("{material}", m) for m in materials] if "{material}" in t else [t]
        for tag in names:
            items = set(tags.items(tag))
            for s in subs.get(tag, []):
                items |= tags.items(s)
            items -= ignored
            if len(items) < 2:
                continue
            order = [overrides[tag]] if tag in overrides else prio
            best = next((i for m in order for i in sorted(items) if i.split(":")[0] == m), None)
            if best:
                for i in items:
                    self.map.setdefault(i, best)

    def item(self, i):
        return self.map.get(i, i)

    def items(self, s):
        return frozenset(self.map.get(i, i) for i in s)
