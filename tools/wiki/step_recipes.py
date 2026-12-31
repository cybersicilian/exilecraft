"""Show one way to make each requested item, using the wiki's final pack recipes."""
from collections import defaultdict

from views import esc, tag_name
from recipe_chain import link, results as result_keys


class StepRecipes:
    def __init__(self, site, targets):
        self.site = site
        self.targets = targets
        wanted = {item for choices in targets.values() for item in choices}
        self.by_item = defaultdict(list)
        for i, recipe in enumerate(site.w.get("recipes", [])):
            if not recipe.get("in"):
                continue
            for result in recipe["out"]:
                for item in result.get("o", []):
                    if item in wanted and not any(item in s.get("o", []) for s in recipe["in"]):
                        self.by_item[item].append(i)

    def choices(self, rid):
        # Prefer a direct recipe to a byproduct or a recycling route.
        def rank(i):
            r = self.site.w["recipes"][i]
            return (item not in r["out"][0].get("o", []), r["id"] != item,
                    not r.get("g"), not r["ty"].startswith("minecraft:crafting"), r["id"])

        seen = set()
        for item in self.targets.get(rid, []):
            if rows := self.by_item.get(item):
                i = min(rows, key=rank)
                # A conversion can own the bare item ID (e.g. white sail).
                # Teach the grid from ingredients before swapping a variant.
                chosen = self.site.w["recipes"][i]
                if (chosen["ty"] == "minecraft:crafting_shapeless" and len(chosen["in"]) == 1
                        and chosen["in"][0].get("n", 1) == chosen["out"][0].get("n", 1) == 1):
                    grids = (j for j in rows if (r := self.site.w["recipes"][j]).get("g")
                             and len(r["in"]) > 1 and item in r["out"][0].get("o", []))
                    i = min(grids, key=rank, default=i)
                if i not in seen:
                    seen.add(i)
                    yield self.site.w["recipes"][i]

    def label(self, slot):
        qty = slot.get("n") or 1
        if slot.get("fl"):
            fluid = slot["fl"]
            name = tag_name(slot["ft"]) if slot.get("ft") else self.site.w["fluids"].get(fluid, fluid)
            return f"{qty} mB {name}" if slot.get("n") else name
        if slot.get("tag"):
            name = " or ".join(tag_name(t) for t in slot.get("tags", [slot["tag"]]))
        else:
            names = [self.site.info(key)["t"] for key in slot.get("o", [])]
            name = " or ".join(names[:2]) + ("…" if len(names) > 2 else "")
        return (f"{qty} × " if qty != 1 else "") + name

    def figure(self, r, item=None):
        if item:
            item = next((k for k in result_keys(r) if k.partition("|")[0] == item), None)
        station = self.site.stations.link(r)
        if time := r.get("time"):
            station += f" · {esc(time)}" + ("" if str(time).endswith("s") else " ticks")
        ingredients = self.site.ingredients.parts(r["in"])
        results = " + ".join(map(self.label, r["out"]))
        outputs = " + ".join(self.site.slot_for(slot) for slot in r["out"])
        return ('<figure class="step-recipe"><figcaption>'
                f'<strong>{outputs}</strong> · {station} {link(r, item, results)}'
                f'<div aria-label="{esc(" + ".join(map(self.label, r["in"])))}">{ingredients}</div></figcaption>'
                f'<div class="step-diagram">{self.site.craft_ui(r)}</div></figure>')

    def preview(self, rid, slug):
        recipe = next(self.choices(rid), None)
        if recipe is None:
            return ""
        return f'<div hidden id="make-{slug}">{self.figure(recipe, rid)}</div>'

    def section(self, rid):
        figures = "".join(map(self.figure, self.choices(rid)))
        return '<h2 id="making">How to Make It</h2>' + figures if figures else ""
