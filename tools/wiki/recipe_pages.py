"""Give every recipe a grid at its result. Link back from ingredients without copying hundreds of grids."""
from __future__ import annotations

from pathlib import Path

import recipe_chain
from paging import Write, page_url, pager, row_index
from step_recipes import StepRecipes
from views import Page, Site, esc, slugify

GRIDS = 6
USES = 24
COLUMNS = ("Result", "Ingredients", "Station")


class RecipePages:
    def __init__(self, site: Site, write: Write, out: Path):
        self.site, self.write, self.out = site, write, out
        self.title = site.w["meta"].get("title", "Starfall Wiki")
        self.labels = StepRecipes(site, {})
        self.recipes = site.w.get("recipes", [])
        self.anchors: dict[int, str] = {}
        self.targets: dict[int, str] = {}
        taken = set()
        for i, recipe in enumerate(self.recipes):
            key = "recipe-" + slugify(recipe.get("id") or str(i))
            if key in taken:
                key += f"--{i}"
            self.anchors[i] = key
            taken.add(key)

        # Resolve cross-references before writing the first page. Multi-output recipes
        # are listed at every result, but an ingredient needs just one destination.
        for p in site.pages:
            for pos, i in enumerate(p.get("rc") or []):
                self.targets.setdefault(i, page_url(p["s"], pos // GRIDS + 1) + "#" + self.anchors[i])
        # Fluid-only outputs and some byproducts don't have a result article.
        for p in site.pages:
            ids = p.get("ru") or []
            missing = [i for i in ids if i not in self.targets] if len(ids) > GRIDS else []
            for start in range(0, len(missing), GRIDS):
                group = missing[start:start + GRIDS]
                name = page_url(p["s"] + "--other", start // GRIDS + 1)
                for i in group:
                    self.targets[i] = name + "#" + self.anchors[i]
                self.publish(p, name, "Other Uses", self.site.recipe_table(group, "", self.anchors))

    def publish(self, p: Page, name: str, title: str, body: str) -> None:
        heading = p["t"] + " · " + title
        crumbs = self.site.crumbs(self.site.link(p["s"], p["t"]))
        self.write(name, f"{heading} · {self.title}", f'<article class="page">{crumbs}<h1>{esc(heading)}</h1>{body}</article>')

    def compact(self, i: int, owner: str = "") -> str:
        r = self.recipes[i]
        result = " + ".join(map(self.labels.label, r["out"])) or "Recipe"
        ingredients = " + ".join(map(self.labels.label, r["in"]))
        station = self.site.station_link(r.get("st") or "")
        keys = recipe_chain.results(r)
        item = next((k for k in keys if recipe_chain.for_article(self.site, k, owner)), None)
        chain = recipe_chain.link(r, item if len(keys) > 1 else None)
        return (f'<tr><td><a href="{self.targets[i]}">{esc(result)}</a></td>'
                f'<td>{esc(ingredients)}</td><td>{station}<div>{chain}</div></td></tr>')

    def section(self, p: Page, ids: list[int], making: bool) -> str:
        title = "Crafting" if making else "Used In"
        key = "crafting" if making else "uses"
        base = p["s"] if making else p["s"] + "--uses"
        size = GRIDS if making else USES
        rows = [self.compact(i, p["s"] if making else "") for i in ids]
        search = row_index(self.out, p["s"] + "--" + key, COLUMNS, rows, "crafting recipes" if making else "uses")
        first = ""
        for start in range(0, len(ids), size):
            n = start // size + 1
            nav = pager(base, n, len(ids), size, title + " Pages", self.site.href(p["s"]), "#" + key) if len(ids) > size else ""
            if making:
                table = self.site.recipe_table(ids[start:start + size], "", self.anchors, p["s"])
            else:
                head = "".join(f"<th>{label}</th>" for label in COLUMNS)
                table = (f'<div class="tw"><table class="wt"><thead><tr>{head}</tr></thead>'
                         f'<tbody>{"".join(rows[start:start + size])}</tbody></table></div>')
            heading = f"<h2>{title}</h2>" if n == 1 else ""
            body = (f'<section class="lookup" id="{key}">{heading}{search}'
                    f'<div class="unfiltered">{nav}{table}{nav}</div></section>')
            if n == 1:
                first = body
            else:
                self.publish(p, page_url(base, n), f"{title} · Page {n}", body)
        return first

    def shortcuts(self, p: Page) -> str:
        links = []
        if ids := p.get("rc"):
            # A material article may cover several forms. Prefer a primary
            # output and always leave a method-specific link at each grid.
            choices = [self.recipes[i] for i in ids]
            keys = [x for r in choices for x in recipe_chain.results(r)
                    if recipe_chain.for_article(self.site, x, p["s"])]
            if keys:
                key = p.get("id") if p.get("id") in keys else keys[0]
                links.append(recipe_chain.link(item=key))
            else:
                links.append(recipe_chain.link(choices[0]))
        for key, anchor, label in (("rc", "crafting", "Crafting"), ("ru", "uses", "Used In")):
            count = len(p.get(key) or [])
            if count > GRIDS:
                links.append(f'<a href="#{anchor}">{label} ({count:,}) ↓</a>')
        return '<nav class="related" aria-label="Recipes">' + " · ".join(links) + '</nav>' if links else ""

    def render(self, p: Page) -> str:
        made, used = p.get("rc") or [], p.get("ru") or []
        crafting = (self.site.recipe_table(made, "Crafting", self.anchors, p["s"]) if len(made) <= GRIDS
                    else self.section(p, made, True))
        uses = (self.site.recipe_table(used, "Used In") if len(used) <= GRIDS
                else self.section(p, used, False))
        return crafting + uses
