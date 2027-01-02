"""Resolve the same process in an article, crafting grid and recursive recipe.

Prefer exact IDs. A process without its own article gets a native, searchable
listing of its recipes and any additional results listed by the Ledger.
"""
from __future__ import annotations

import re
from collections import defaultdict
from html import escape, unescape

from recipe_chain import label
from recipe_parts import map_text

# Machines that carry out a named process. Never infer a machine by dropping
# the mod name (Oritech Grinder and a food grinder are different things).
MACHINES = {
    "Blast Furnace Hearth": "exile_core:blast_furnace",
    "Built Kiln": "exile_core:kiln_hatch",
    "Smoking Station": "smoker:smoking_station",
    "Mason Table": "chipped:mason_table",
    "Create Mechanical Crafting": "create:mechanical_crafter",
    "Create Deploying": "create:deployer",
    "Create Cutting": "create:mechanical_saw",
    "Create Pressing": "create:mechanical_press",
    "Create Compacting": "create:mechanical_press",
    "Create Crushing": "create:crushing_wheel",
    "Create Emptying": "create:item_drain",
    "Create Filling": "create:spout",
    "Create Haunting": "create:encased_fan",
    "Create Splashing": "create:encased_fan",
    "Create Milling": "create:millstone",
    "Create Mixing": "create:mechanical_mixer",
    "FD Cutting": "farmersdelight:cutting_board",
    "FD Cooking": "farmersdelight:cooking_pot",
    "Ars Nouveau Enchanting Apparatus": "ars_nouveau:enchanting_apparatus",
    "Botania Mana Infusion": "botania:mana_pool",
    "Botania Petal Apothecary": "botania:petal_apothecary",
    "Brewinandchewin Fermenting": "brewinandchewin:keg",
    "Brewinandchewin Keg Pouring": "brewinandchewin:keg",
    "Celestech Implant Table": "celestech:implant_table",
    "Kaleidoscope Cookery Stockpot": "kaleidoscope_cookery:stockpot",
    "Oritech Assembler": "oritech:assembler_block",
    "Oritech Centrifuge": "oritech:centrifuge_block",
    "Oritech Centrifuge Fluid": "oritech:centrifuge_block",
    "createaddition Rolling": "createaddition:rolling_mill",
    "Kitchen": "exile_core:cooks_table",
    "Alchemy Bench": "exile_core:alchemy_bench",
}
TITLES = {
    "Crafting grid": "Crafting Grid", "Smithing table": "Smithing Table", "Blast furnace": "Blast Furnace",
    "Core Tool Shapeless": "Tool Crafting", "Core Shaped": "Shaped Crafting",
    "FD Cutting": "Cutting Board", "FD Cooking": "Cooking Pot",
    "exile_tinkers:assembly": "Hand Assembly", "exile_tinkers:carving": "Carving",
    "Create Sequenced Assembly": "Sequenced Assembly",
    "apothic_enchanting Infusion": "Apothic Enchanting Infusion",
    "apothic_enchanting Keep Nbt Infusion": "Apothic Enchanting Infusion (Keep NBT)",
    "createaddition Charging": "Create Crafts & Additions Charging",
    "createaddition Rolling": "Create Crafts & Additions Rolling",
    "supplementaries Add Charges": "Supplementaries Add Charges",
    "supplementaries Sus Crafting": "Supplementaries Sus Crafting",
}


def assign_grids(recipes, roots, members) -> None:
    """Mirror grid size and station assignment in the existing progression checks."""
    from functools import cache
    from recipe_stations import StationModel, Unifier

    class Tags:
        @staticmethod
        @cache
        def items(name):
            return frozenset(members(name))

    tags = Tags()
    stations = StationModel(tags, roots)
    unifier = Unifier(tags)
    for row in recipes:
        if row["ty"] not in {"minecraft:crafting_shaped", "minecraft:crafting_shapeless",
                             "exile_core:shaped", "exile_core:tool_shapeless"}:
            continue
        output = next(iter(row["out"][0].get("o", [])), None)
        if not output:
            continue
        if grid := row.get("g"):
            ring = max(len(grid), max(map(len, grid)))
        else:
            cells = sum(s.get("n", 1) for s in row["in"])
            ring = next((n for n in range(1, 7) if n * n >= cells), 6)
        row["bench"] = stations.assign(row["id"], unifier.item(output), ring)[0]


class Stations:
    def __init__(self, site):
        self.site = site
        self.titles = defaultdict(list)
        for page in site.pages:
            self.titles[page["t"].casefold()].append(page)
        self.cache = {}
        self.icons = {}

    def key(self, source) -> str:
        if isinstance(source, dict):
            name = source.get("bench") or source.get("st") or "Crafting Grid"
            # The underlying tool-building serializer also supplies parts
            # for hand assembly. The output Ledger determines which is used.
            if source.get("ty") == "tconstruct:tool_building":
                for slot in source.get("out", []):
                    for rid in slot.get("o", []):
                        page = self.site.by_id.get(rid, {})
                        station = page.get("led", {}).get("station")
                        if station:
                            return station.strip("\x05\x06")
        else:
            name = source
        return name.strip("\x05\x06")

    @staticmethod
    def machine_id(name: str) -> str:
        """Only a registered ID can disambiguate a namesake in prose."""
        rid = "exile_core:cooks_table" if name.startswith("Kitchen: ") else MACHINES.get(name, name)
        return rid if re.fullmatch(r"[\w.-]+:[\w./-]+", rid) else ""

    def resolve(self, source) -> tuple[str, str]:
        name = self.key(source)
        if name in self.cache:
            return self.cache[name]
        site = self.site
        rid = self.machine_id(name)
        info = site.info(rid) if rid else None
        text = TITLES.get(name) or (info["t"] if rid == name and info else name)
        if text.islower():
            text = text.replace("_", " ").title()
        text = label(text)
        page = site.by_slug.get(info["s"]) if info else None
        if name in ("exile_core:hand", "exile_core:crafting_stump"):
            text = "Crafting Grid" if name == "exile_core:hand" else "Crafting Stump"
            page = site.by_slug.get("crafting-grid" if name == "exile_core:hand" else "crafting-stump")
        matches = self.titles[text.casefold()]
        if not page and not info and len(matches) == 1 and name != "Forge":
            page = matches[0]
        if page:
            url = site.href(page["s"])
        else:
            slug = re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")
            url = f"process-{slug}.html"
        self.cache[name] = text, url
        return text, url

    def link(self, source, *, illustrated=False) -> str:
        text, url = self.resolve(source)
        body = escape(text)
        if illustrated:
            if url not in self.icons:
                page = self.site.by_slug.get(url.removesuffix(".html"))
                self.icons[url] = self.site.icon(page.get("sp")) if page else None
            if icon := self.icons[url]:
                body = f'<img src="icons/{escape(icon)}" alt="" loading="lazy"><span>{body}</span>'
        return f'<a class="station-link" href="{escape(url)}">{body}</a>'

    def publish(self, book) -> None:
        from paging import page_url, pager, row_index

        site = self.site
        groups, related = defaultdict(list), defaultdict(dict)
        for i, row in enumerate([*book.recipes, *site.w.get("intermediates", [])]):
            text, url = self.resolve(row)
            if url.startswith("process-"):
                groups[text, url].append((row, i))
        for page in site.pages:
            station = page.get("led", {}).get("station")
            if not station:
                continue
            text, url = self.resolve(station)
            if url.startswith("process-"):
                related[text, url][page["s"]] = page
        for title, url in sorted(groups.keys() | related.keys()):
            rows, seen = [], set()
            columns = ("Result", "Ingredients") if groups[title, url] else ("Items",)
            for recipe, index in groups[title, url]:
                result = book.products(index)
                for slot in recipe["out"]:
                    seen.update(site.info(k)["s"] for k in slot.get("o", ()))
                rows.append(f'<tr class="usage"><td><div class="result-set"><div>{result}</div>'
                            f'{site.chain_link(recipe)}</div></td><td>{site.ingredients.parts(recipe["in"])}</td></tr>')
            for slug, page in related[title, url].items():
                if slug not in seen:
                    link = site.link(slug, page["t"])
                    rows.append(f'<tr class="usage"><td colspan="{len(columns)}">{site.slot(page.get("sp"), page["t"], page["k"])} {link}</td></tr>')
            size = 24
            base = url[:-5]
            head = "".join(f"<th>{k}</th>" for k in columns)
            filter_box = row_index(book.out, base, columns, rows, "items") if len(rows) > size else ""
            intro = self.intro(title)
            for start in range(0, len(rows), size):
                n = 1 + start // size
                nav = pager(base, n, len(rows), size, "Result Pages") if filter_box else ""
                page_title = escape(title) + (f" · Page {n}" if n > 1 else "")
                body = (f'<article class="page">{site.crumbs("Crafting")}<h1>{page_title}</h1>{intro}'
                        f'<section class="lookup" id="results">{filter_box}<div class="unfiltered">{nav}'
                        f'<div class="tw"><table class="wt uses"><thead><tr>{head}</tr></thead>'
                        f'<tbody>{"".join(rows[start:start + size])}</tbody></table></div>{nav}</div></section></article>')
                book.write(page_url(base, n), f"{title} · {book.title}", body)

    def intro(self, title: str) -> str:
        if title == "Hand Assembly" and {"crafting-stump", "guide-knapping"} <= self.site.by_slug.keys():
            return ('<p>Sneak to lay the parts on a <a href="crafting-stump.html">crafting stump</a>. '
                    'Check the outline, then <a href="guide-knapping.html">seat the head</a> '
                    'with a loose rock or hammer.</p>')
        if title == "Tool Crafting" and "crafting-grid" in self.site.by_slug:
            return ('<p>Place the tool and materials in any open cells of the <a href="crafting-grid.html">crafting grid</a>. '
                    'The tool loses durability with each use.</p>')
        return ""


# A bare name can belong to a different object ("Golem Workbench", "Pitch
# Kiln") or an action ("Casting"). Only link a machine or a specific process
# that exists in this edition. Never link substrings of a longer proper name.
_NOUNS = {"Workbench", "Crucible", "Campfire", "Smoker", "Furnace", "Stonecutter", "Stockpot",
          "Deployer", "Millstone", "Assembler", "Spout", "Centrifuge", "Kiln"}
_PREFIX = re.compile(r"\b([A-Z][\w’'-]*) $")
_LEAD = {"A", "An", "The", "At", "In", "On", "By", "From", "Your", "Use", "Make", "Form", "Place",
         "Build", "Craft", "Open", "Connect", "Power", "First", "Each", "One", "Two", "Three", "Visit"}


class StationMentions:
    """Resolve unmarked names once, including aliases for process machines."""
    def __init__(self, site):
        targets = defaultdict(set)
        handled = set()
        for row in [*site.w.get("recipes", []), *site.w.get("intermediates", [])]:
            key = site.stations.key(row)
            if key in handled:
                continue
            handled.add(key)
            text, url = site.stations.resolve(row)
            page = site.by_slug.get(url.removesuffix(".html"))
            for name in {text, page["t"] if page else ""}:
                if name in _NOUNS or " " in name and ":" not in name:
                    targets[name].add(url)
        for rid in ("exile_core:alchemy_bench", "exile_core:cooks_table", "exile_core:joinery_bench"):
            if page := site.by_id.get(rid):
                targets[page["t"]].add(site.href(page["s"]))
        self.links = {}
        for name, urls in targets.items():
            if len(urls) == 1:
                for spelling in (name, name.lower()):
                    self.links[spelling.replace("’", "'")] = next(iter(urls))
        # An index by first word avoids a long alternation over every wiki page.
        self.words = defaultdict(list)
        for term in sorted(self.links, key=len, reverse=True):
            self.words[term.split()[0]].append(term)
        self.first = re.compile(r"(?<![\w-])(?:" + "|".join(map(re.escape, self.words)) + r")\b")

    def __call__(self, markup: str, here: str) -> str:
        if not self.links:
            return markup

        def rewrite(text):
            if len(text) < 4:
                return text
            raw = unescape(text)
            plain = raw.replace("’", "'")
            start, out = 0, []
            for match in self.first.finditer(plain):
                i = match.start()
                if i < start:
                    continue
                lead = _PREFIX.search(plain[:i])
                if lead and lead[1] not in _LEAD:
                    continue
                for term in self.words[match[0]]:
                    if not plain.startswith(term, i):
                        continue
                    end = i + len(term)
                    url = self.links[term]
                    if url == here or re.match(r"[\w-]|'s\b| [A-Z]", plain[end:]):
                        break
                    if term.islower() and " " not in term and not re.search(
                            r"\b(?:a|an|the|in|on|at|or|and|lit|with|using|into|your|from|one) $", plain[:i], re.I):
                        break
                    out.extend((escape(raw[start:i]), f'<a class="station-link" href="{escape(url)}">{escape(raw[i:end])}</a>'))
                    start = end
                    break
            return "".join(out) + escape(raw[start:]) if out else text

        return map_text(markup, rewrite)
