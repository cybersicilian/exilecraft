"""Give every recipe a grid at its result. Show the grid beside each use and link to its result."""
from __future__ import annotations

from pathlib import Path

import recipe_chain
from paging import Write, page_url, pager, row_index
from views import Page, Site, drop_heading, esc, slugify

GRIDS = 6
USES = 24
COLUMNS = ("Result", "Recipe", "Station")


class RecipePages:
    def __init__(self, site: Site, write: Write, out: Path):
        self.site, self.write, self.out = site, write, out
        self.title = site.w["meta"].get("title", "Starfall Wiki")
        self.recipes = site.w.get("recipes", [])
        self.all_recipes = site.recipes
        self.lists, self.rows, self.fluid_members = {}, {}, {}
        for recipe in self.all_recipes:
            for slot in recipe["in"]:
                if name := slot.get("ft"):
                    self.fluid_members.setdefault(name, slot.get("fo", []))
        self.anchors: dict[int, str] = {}
        self.targets: dict[int, str] = {}
        taken = set()
        for i, recipe in enumerate(self.all_recipes):
            key = "recipe-" + slugify(recipe.get("id") or str(i))
            if key in taken:
                key += f"--{i}"
            self.anchors[i] = key
            taken.add(key)

        # Resolve cross-references before writing the first page. Multi-output recipes
        # are listed at every result, but an ingredient needs just one destination.
        self.by_result: dict[tuple[int, str], str] = {}
        for p in (*site.pages, *site.inventory):
            for pos, i in enumerate(p.get("rc") or []):
                url = page_url(p["s"], pos // GRIDS + 1) + "#" + self.anchors[i]
                self.by_result[i, p["s"]] = url
                self.targets.setdefault(i, url)
        # Fluid-only outputs and some byproducts don't have a result article.
        for p in (*site.pages, *site.inventory):
            ids = p.get("ru") or []
            missing = [i for i in ids if i not in self.targets]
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

    def products(self, i: int) -> str:
        """Link each product individually, including secondary outputs.

        Prefer its own recipe grid, falling back to its article or the
        common grid for outputs without their own article.
        """
        products = []
        for slot in self.all_recipes[i]["out"]:
            key = next(iter(recipe_chain.keys(slot, output=True)), "").partition("|")[0]
            slug = self.site.info(key)["s"]
            target = self.by_result.get((i, slug))
            if slug not in self.site.by_slug:
                target = self.targets.get(i)
            products.append(self.site.ingredients.item(slot, target=target))
        return " ".join(products) or "Recipe"

    def compact(self, i: int, owner: str = "") -> str:
        r = self.all_recipes[i]
        result = f"<div>{self.products(i)}</div>"
        station = self.site.stations.link(r, illustrated=True)
        chain = self.site.chain_link(r, owner)
        return (f'<tr class="usage"><td><div class="result-set">{result}{chain}</div></td>'
                f'<td>{self.site.craft_ui(r)}</td><td class="st">{station}</td></tr>')

    def section(self, p: Page, ids: list[int], making: bool) -> str:
        title = "Crafting" if making else "Used In"
        key = "crafting" if making else "uses"
        base = p["s"] if making else p["s"] + "--uses"
        size = GRIDS if making else USES
        rows = [self.compact(i, p["s"] if making else "") for i in ids]
        search = ""
        if len(ids) > size:
            search = row_index(self.out, p["s"] + "--" + key, COLUMNS, rows, "crafting recipes" if making else "uses")
        first = ""
        for start in range(0, len(ids), size):
            n = start // size + 1
            nav = pager(base, n, len(ids), size, title + " Pages", self.site.href(p["s"]), "#" + key) if len(ids) > size else ""
            if making:
                table = self.site.recipe_table(ids[start:start + size], "", self.anchors, p["s"])
            else:
                head = "".join(f"<th>{label}</th>" for label in COLUMNS)
                table = (f'<div class="tw"><table class="wt uses"><thead><tr>{head}</tr></thead>'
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
        from player_tables import table

        links = []
        for key, anchor, label in (
            ("room_effects", "room-properties", "Room Properties"), ("sources", "references", "References"),
            ("hab", "found-in", "Found In"), ("dr", "drops", drop_heading(p)),
            ("fr", "obtained-from", "Obtained From"), ("rc", "crafting", "Crafting"), ("ru", "uses", "Used In"),
        ):
            if p.get(key):
                count = len(set(map(tuple, p[key]))) if key == "fr" else len(p[key])
                links.append((f'<a href="#{anchor}">{label}</a>', f'{count:,}'))
        for key, anchor, label in (("usedby", "brews", "Used in Brews"), ("var", "variants", "Forms" if p["k"] == "material" else "Variants")):
            if p.get(key):
                links.append((f'<a href="#{anchor}">{label}</a>', f'{len(p[key]):,}'))
        for key, label in (("facts", "Fun Facts"), ("history", "Changelog")):
            if p.get(key):
                links.append((f'<a href="#{slugify(label)}">{label}</a>', str(len(p[key]))))
        if ids := p.get("rc"):
            choices = [self.all_recipes[i] for i in ids]
            keys = [key for recipe in choices for key in recipe_chain.results(recipe)
                    if recipe_chain.for_article(self.site, key, p["s"])]
            if keys:
                key = p.get("id") if p.get("id") in keys else keys[0]
                chain = recipe_chain.link(item=key, title=self.site.ingredients.index.title(key))
            else:
                chain = self.site.chain_link(choices[0])
            if chain:
                links.append(("Recipe Chain", chain))
        if not links:
            return ""
        contents = table(("On This Page", "Entries"), links)
        return f'<nav class="article-jumps" aria-label="On This Page">{contents}</nav>'

    def use_row(self, i: int) -> str:
        if i not in self.rows:
            self.rows[i] = self.compact(i)
        return self.rows[i]

    def render(self, p: Page) -> str:
        made, used = p.get("rc") or [], p.get("ru") or []
        crafting = (self.site.recipe_table(made, "Crafting", self.anchors, p["s"], "crafting") if len(made) <= GRIDS
                    else self.section(p, made, True))
        if p.get("inventory"):
            import inventory_pages
            return crafting + inventory_pages.uses(self, used)
        return crafting + (self.section(p, used, False) if used else "")
