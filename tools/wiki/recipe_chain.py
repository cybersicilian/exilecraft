"""One compact, shared recipe book for the standalone chain view. No graph payload on articles."""
from __future__ import annotations

import hashlib
import json
import re
import sys
from functools import lru_cache
from pathlib import Path
from urllib.parse import urlencode

from tag_names import tag_label

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "lang"))
from power_terms import display  # noqa: E402

ROUTE = "recipe-chain.html"
WEB = Path(__file__).resolve().parent / "web"


def href(recipe: dict | None = None, item: str | None = None) -> str:
    parts = {}
    if recipe and recipe.get("id"):
        parts["recipe"] = recipe["id"]
    if item:
        parts["item"] = item
    return ROUTE + ("?" + urlencode(parts, safe=":/") if parts else "")


def keys(slot: dict, output: bool = False) -> list[str]:
    """Match the supplied variant, including the fluid in a filled mould."""
    if slot.get("fl"):
        return ["~" + f for f in ([slot["fl"]] if output else slot.get("fo", [slot["fl"]]))]
    suffix = "|" + slot["variant"] if slot.get("variant") else ""
    options = slot.get("o", [])
    return [item + suffix for item in (options[:1] if output else options)]


def results(row: dict) -> list[str]:
    return [key for slot in row["out"] for key in keys(slot, output=True)]


def for_article(site, key: str, owner: str) -> bool:
    return bool(owner) and site.info(key.partition("|")[0])["s"] == owner


def link(recipe=None, item=None, title: str = "") -> str:
    from html import escape
    name = "Recipe Chain" + (" for " + title if title else "")
    return f'<a class="chain-link" href="{escape(href(recipe, item))}" aria-label="{escape(name)}"></a>'


def chance(row: dict, slot: dict) -> float:
    # Create's sequenced assembly selects one output using relative weights.
    n = slot.get("ch", 1)
    if row.get("ty") == "create:sequenced_assembly":
        total = sum(s.get("ch", 1) for s in row["out"])
        return n / total if total else 0
    return min(1, n)


def resource(key: str) -> bool:
    """World inputs can also have a recipe for unpacking a block or processing salvage."""
    if key.startswith("~"):
        return key in ("~minecraft:water", "~minecraft:lava", "~minecraft:milk")
    name = key.partition(":")[2]
    if key in {"exile_core:starglass_shard", "exile_tinkers:plant_fibre", "ars_nouveau:sourceberry_bush"}:
        return True
    if name.startswith(("stripped_", "crushed_", "polished_")):
        return False
    if name.endswith(("_ore", "_log", "_leaves")) or re.fullmatch(r"raw_[a-z]+", name):
        return True
    return key.startswith("minecraft:") and name in {
        "sand", "red_sand", "gravel", "clay_ball", "flint", "coal", "diamond", "emerald",
        "lapis_lazuli", "redstone", "quartz", "cobblestone", "stone", "andesite", "diorite",
        "granite", "cobbled_deepslate", "dirt", "netherrack", "nether_wart", "obsidian",
        "sweet_berries", "glow_berries", "cod", "salmon", "pufferfish", "tropical_fish", "beef", "chicken",
        "porkchop", "rabbit", "mutton", "soul_sand", "soul_soil", "basalt",
        "glowstone_dust", "deepslate", "calcite", "dripstone_block", "end_stone", "ancient_debris",
        "bamboo", "sugar_cane", "kelp", "leather", "wheat", "bone", "egg", "feather",
        "rotten_flesh", "gunpowder", "string", "honeycomb", "ink_sac", "amethyst_shard", "blaze_rod",
        "potato", "carrot", "apple", "snowball", "cactus",
    }


def label(value: str) -> str:
    return display(re.sub("§.", "", value).strip())


class RecipeIndex:
    """Index by registry ID. Article slugs can represent several hundred different materials."""

    def __init__(self, site):
        self.site = site
        self.items: list = []
        self.tags: list = []
        self.slots: list = []
        self.item_ids: dict[str, int] = {}
        self.rows: dict[int, str] = {}
        self.tag_ids: dict[str, int] = {}
        self.slot_ids: dict[tuple, int] = {}
        self.tools = set(site.w.get("tools", ()))
        # Membership is independent of the in-game recipe viewer's visibility.
        self.hidden = set(site.w.get("hidden_items", ()))

    def hidden_item(self, index: int) -> bool:
        return self.items[index][0].partition("|")[0] in self.hidden

    def item(self, key: str) -> int:
        if key in self.item_ids:
            return self.item_ids[key]
        site = self.site
        base, _, variant = key.partition("|")
        fluid = key.startswith("~")
        if fluid:
            name = site.w.get("fluids", {}).get(key[1:]) or key.split(":")[-1].replace("_", " ").title()
            info = site.info(key)
            page = info["s"] if info["s"] in site.by_slug else ""
            icon = site.icon(site.w.get("fluid_icons", {}).get(key[1:]) or info.get("sp")) or ""
        else:
            it = site.info(base)
            page = it["s"] if it["s"] in site.by_slug else ""
            icon = site.icon(it["sp"]) or ""
            name = it["t"]
        if variant:
            name += " (" + variant.partition(":")[2].replace("_", " ").title() + ")"
        # Only attribute sources to the exact article ID. A material page
        # for an entire family can mix drops from different variants.
        sources = []
        if page and (article := site.by_slug.get(page)) and article.get("id") == key:
            for how, source in article.get("fr", []):
                if source in site.by_slug and source != page:
                    sources.append((how, site.by_slug[source]["t"], source))
                    if len(sources) == 2:
                        break
        idx = self.item_ids[key] = len(self.items)
        if hasattr(site, "item_url"):
            url = site.item_url(base, info if fluid else it)
            if "#" in url:
                self.rows[idx] = url
        self.items.append((key, label(name), icon, page, int(resource(key)), int(key in self.tools), *([sources] if sources else [])))
        return idx

    def title(self, key: str) -> str:
        return self.items[self.item(key)][1]

    def tag(self, key: str, members: list[str], fluid=False) -> int:
        prefix = "~" if fluid else ""
        handle = prefix + key
        if handle not in self.tag_ids:
            self.tag_ids[handle] = len(self.tags)
            indices = [self.item(prefix + item) for item in dict.fromkeys(members)]
            indices.sort(key=lambda i: (self.items[i][1].casefold(), self.items[i][0]))
            self.tags.append((handle, indices))
        return self.tag_ids[handle]

    def input(self, s: dict):
        if s.get("fl"):
            tags = [self.tag(s["ft"], s.get("fo", []), True)] if s.get("ft") else []
        else:
            names = s.get("tags", [s["tag"]] if s.get("tag") else [])
            tags = [self.tag(t, self.site.w.get("tags", {}).get(t, s.get("o", []) if len(names) == 1 else [])) for t in names]
        allowed = tuple(dict.fromkeys(self.item(o) for o in keys(s)))
        token = (allowed, tuple(tags), int(bool(s.get("all"))))
        if token not in self.slot_ids:
            self.slot_ids[token] = len(self.slots)
            self.slots.append(token)
        return self.slot_ids[token], s.get("n", 1), int(bool(s.get("tool")))

    def recipe(self, row: dict, grid: str):
        inputs = [self.input(s) for s in row["in"]]
        outputs = []
        for s in row["out"]:
            for key in keys(s, output=True):
                outputs.append((self.item(key), s.get("n", 1), chance(row, s)))
        station, url = self.site.stations.resolve(row)
        return (row["id"], row.get("ty", ""), station, grid,
                inputs, outputs, row.get("time") or "", url)

    def export(self, targets: dict) -> dict:
        public = self.site.w["recipes"]
        rows = [self.recipe(r, targets.get(i, "")) for i, r in enumerate(public)]
        rows.extend(self.recipe(r, targets.get(i, "")) for i, r in
                    enumerate(self.site.w.get("intermediates", ()), len(public)))
        for name in self.site.w.get("catalogue_tags", {}).values():
            self.tag(name, self.site.w["tags"][name])
        return {"version": 1, "items": self.items, "tags": self.tags, "slots": self.slots, "public": len(public),
                "rows": self.rows, "hidden": [i for i in range(len(self.items)) if self.hidden_item(i)],
                "tagLabels": {name: tag_label(name) for name, _ in self.tags},
                "recipes": rows}



# These public page numbers predate the current fitted bills. Only emit a
# fallback where pagination no longer produces that URL. The item index stays
# canonical, and a surviving recipe fragment can still find its grid.
EARLIER_PAGES = {
    2: ("process-neo-tinkers-ore-melting "
        "flint--uses alfglass--uses bifrost-block--uses bifrost-pane--uses brick-stairs-block "
        "brick-wall-block brown-mushroom-brick cobbled-cragstone--uses cobbled-laterit--uses "
        "cobbled-marlstone--uses cobbled-slate--uses draconium-core--uses fluid-tank-create--uses "
        "layered-alpine-gneiss managlass--uses managlass-pane--uses mossy-alpine-gneiss "
        "mossy-cobbled-limestone mossy-layered-alpine-gneiss mossy-limestone polished-petrified-wood "
        "rebar--uses wooden-bucket-of-milk--uses empty-fan-catalyst--uses"),
    3: "alpine-gneiss-block mossy-laterit mossy-marlstone-block mossy-slate-block mossy-travertin-block rebar--uses "
       "empty-fan-catalyst process-create-item-application",
    4: "empty-fan-catalyst torch--uses", 5: "gunpowder--uses",
    6: "mossy-cobbled lead", 7: "mossy-cobbled platinum",
    8: "process-neo-tinkers-melting", 9: "cat-mods",
    58: "process-stonecutter", 59: "process-stonecutter",
}


# Preserve saved catalogue URLs when corrected mod names change their slug.
CATEGORY_MOVES = {
    "aeronautics": "create-aeronautics", "alexscaves": "alex-s-caves-continued",
    "avaritia-integration": "avaritiaintegration", "createaddition": "create-crafts-additions",
    "createdeco": "create-deco", "deep-aether": "deep-aether-ids", "dtquark": "dynamic-trees-for-quark",
    "dtterralith": "dynamic-trees-terralith", "mcwdoors": "macaw-s-doors", "mcwtrpdoors": "macaw-s-trapdoors",
    "modulargolems": "modular-golems", "mysticalagradditions": "mystical-agradditions",
    "ntgl": "nukateam-s-gun-lib", "railways": "create-steam-n-rails-1-21-1",
    "simulated": "create-simulated", "starbunclemania": "starbuncle-mania-ids",
}

# A pack without an optional recipe provider has no process to display.
# Retain the station article where it exists, otherwise open the active book.
PROCESS_MOVES = {
    "twilightforest-drying": "drying-rack",
    "lab": "process-laboratory", "part-builder": "process-part-builder-wood",
    "apothic-enchanting-infusion-keep-nbt": "apothic-enchanting",
    "dark-altar": "inventory-goety-dark-altar", "farmersrespite-brewing": "recipe-chain",
    "framing-table": "inventory-storagedrawers-framing-table",
    "mekanism-crushing": "recipe-chain", "mekanism-enriching": "recipe-chain",
    "oak-drying-rack": "inventory-twilightforest-oak-drying-rack", "oak-sign": "inventory-minecraft-oak-sign",
    "stone-altar": "inventory-werewolves-stone-altar",
}


# A handful of mods had both a manifest article and a second namespace
# entry. Keep the namespace slug, with one search result for each mod.
MOD_MOVES = {
    "create-aeronautics": "aeronautics",
    "create-let-the-adventure-begin": "create-ltab",
    "dungeons-and-taverns-ancient-city-overhaul": "mr-dungeons-andtavernsancientcityoverhaul",
    "mes-moog-s-end-structures": "mes",
}


# Retain bookmarks when a player-facing name changes. These URLs use
# the same registry entry or the renamed mechanic, including paged uses.
RENAMED_PAGES = {
    "computer-redstone-runs-on-electricity": "computer-signals-need-power",
    "glyph-redstone-signal": "glyph-power-source",
    "guanostone-redstone-ore": "guanostone-cinnabar-ore",
    "incendium-s-minecraft-overrides-wither-ghast-and-log-loot-redstone-recipes": "incendium-s-world-and-loot-overrides",
    "list-filter": "filter",
    "mana-detector": "resonance-detector",
    "package-filter": "routing-filter",
    "pulse-mana-spreader": "pulse-resonance-spreader",
    "redstone-air": "temporary-signal-source",
    "redstone-breaker": "signal-breaker",
    "redstone-converter": "signal-converter",
    "redstone-crop": "cinnabar-crop",
    "redstone-detector-tube-attachment": "signal-detector-tube-attachment",
    "redstone-grist": "cinnabar-grist",
    "redstone-jack-o-lanterns": "signal-jack-o-lanterns",
    "redstone-lantern": "signal-lantern",
    "redstone-link": "signal-link",
    "redstone-magnet": "signal-magnet",
    "redstone-relay": "signal-relay",
    "redstone-relay-block": "signal-relay-block",
    "redstone-requester": "signal-requester",
    "redstone-root": "cinnabar-root",
    "redstone-seeds": "cinnabar-seeds",
    "redstone-torch": "signal-torch",
    "redstone-torch--uses--p2": "signal-torch--uses--p2",
    "redstone-wall-torch": "signal-wall-torch",
}

# The removed-content ledger sends saved legacy filters to these two
# supported filters. Keep old bookmarks out of the search catalogue.
FILTER_REPLACEMENTS = {
    "attribute-filter": "filter",
    "item-scroll-allow": "filter",
    "item-scroll-deny": "filter",
    "mimic-scroll": "routing-filter",
}


def moved_pages():
    yield from RENAMED_PAGES.items()
    yield from FILTER_REPLACEMENTS.items()
    yield "traced-signature-of-s", "skill-forgery"
    yield from MOD_MOVES.items()
    for old, new in CATEGORY_MOVES.items():
        yield "cat-" + old, "cat-" + new
    for number in range(2, 6):
        yield f"cat-alexscaves--p{number}", f"cat-alex-s-caves-continued--p{number}"
    for old, new in PROCESS_MOVES.items():
        yield "process-" + old, new
        if old == "twilightforest-drying":
            yield f"process-{old}--p2", new + "--p2"
        elif old in {"dark-altar", "mekanism-crushing", "mekanism-enriching"}:
            yield f"process-{old}--p2", new
    for number in range(16, 26):
        yield f"copper--uses--p{number}", "copper"
    for number in range(6, 16):
        yield f"coral-fragments--p{number}", "coral-fragments"
    for number, slugs in EARLIER_PAGES.items():
        for slug in slugs.split():
            yield f"{slug}--p{number}", slug.removesuffix("--uses")


def bookmarks(out: Path, targets: dict) -> None:
    """Load the index only when a recipe fragment is missing on the requested page."""
    routes = {}
    for url in targets.values():
        path, _, fragment = url.partition("#")
        if fragment:
            routes[fragment] = path
    (out / "recipe-routes.json").write_text(json.dumps(routes, separators=(",", ":")), encoding="utf-8")
    for old, new in moved_pages():
        target = new + ".html"
        page = out / (old + ".html")
        if not page.exists() and (new == "recipe-chain" or (out / target).is_file()):
            page.write_text(f'<!doctype html><html lang="en"><meta charset="utf-8"><title>Starfall Wiki</title>'
                            f'<script>location.replace("{target}" + location.hash)</script>'
                            f'<noscript><meta http-equiv="refresh" content="0; url={target}"></noscript>'
                            f'<a href="{target}">Open Wiki Page</a></html>', encoding="utf-8")


ARTICLE_ASSETS = ("recipe-chain.css", "recipe-wiki.css", "recipe-hints.js", "recipe-choices.js", "recipe-wiki.js")


def asset(name: str, raw: bytes) -> str:
    url = name + "?v=" + hashlib.sha256(raw).hexdigest()[:12]
    return f'<link rel="stylesheet" href="{url}">' if name.endswith(".css") else f'<script defer src="{url}"></script>'


@lru_cache(maxsize=1)
def article_assets() -> str:
    return "".join(asset(name, (WEB / name).read_bytes()) for name in ARTICLE_ASSETS)


def publish(site, book, write, out: Path, title: str):
    site.stations.publish(book)
    site.ingredients.write(out)
    from paging import illustrate_rows
    illustrate_rows(out, site.references)
    bookmarks(out, book.targets)
    data = RecipeIndex(site).export(book.targets)
    # A plain external script makes a downloaded wiki usable over file:// too.
    encoded = json.dumps(data, ensure_ascii=False, separators=(",", ":"), allow_nan=False)
    assets = {"recipe-index.js": "window.recipeIndex=" + encoded + ";\n"}
    for name in ("recipe-chain.css", "recipe-wiki.css", "recipe-plan.js", "recipe-layout.js", "recipe-hints.js",
                 "recipe-choices.js", "recipe-chain.js"):
        assets[name] = (WEB / name).read_text(encoding="utf-8")
    refs = []
    for name, text in assets.items():
        raw = text.encode()
        (out / name).write_bytes(raw)
        refs.append(asset(name, raw))
    (out / "recipe-wiki.js").write_bytes((WEB / "recipe-wiki.js").read_bytes())
    intro = 'Trace a recipe to its raw materials. Change ingredients or processes and see how much to gather.'
    html = f'''{''.join(refs)}
<article id="chain" class="page">
<nav class="crumbs" aria-label="Breadcrumbs"><a href="index.html">Starfall Wiki</a> › <a href="guide-crafting.html">Crafting and Research</a> › Recipe Chain</nav>
<div id="plan"><h1>Recipe Chain</h1>
<p role="status" id="chain-load">Loading recipes…</p>
<noscript>Use the Crafting and Ingredients sections on each <a href="cat-items.html">item</a> or <a href="cat-blocks.html">block</a> page to follow a recipe without JavaScript.</noscript>
</div></article>'''
    write(ROUTE, f"Recipe Chain · {title}", html, intro, "chains")
    return ["Recipe Chain", ROUTE[:-5], "Tool", "", "", "crafting graph ingredients raw materials planner tags"]
