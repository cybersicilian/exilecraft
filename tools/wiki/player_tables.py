"""Player guide tables. All values are read from the same resources as the stations."""
from __future__ import annotations

import csv
import json
import math
import re
from collections import Counter, defaultdict
from pathlib import Path
from typing import Iterable

from paging import row_filter
from views import Site, esc
from wiki_symbols import mark

ROOT = Path(__file__).resolve().parents[2]


def resources(mod: str) -> Path:
    return ROOT / "mods" / mod.replace("_", "-") / "src/main/resources"


def rules(mod: str) -> Path:
    return resources(mod) / "data" / mod / "exile"


CORE = rules("exile_core")
TINKERS = rules("exile_tinkers")


def read(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def table(columns: tuple[str, ...], rows: Iterable[tuple[str, ...]]) -> str:
    """Cells are preformatted. Keep header relationships for narrow, scrollable views."""
    head = "".join(f'<th scope="col">{esc(name)}</th>' for name in columns)
    body = "".join(f'<tr><th scope="row">{label}</th>' +
                   "".join(f"<td>{value}</td>" for value in values) + "</tr>" for label, *values in rows)
    if not body:
        return ""
    return (f'<div class="tw"><table class="wt field-table"><thead><tr>{head}</tr></thead>'
            f'<tbody>{body}</tbody></table></div>')


def item(site: Site, rid: str, label: str) -> str:
    slug = site.info(rid)["s"]
    return site.link(slug, label) if slug in site.by_slug else esc(label)


def clock(ticks: int) -> str:
    seconds = ticks / 20
    return f"{int(seconds // 60)} min {seconds % 60:g} s" if seconds >= 60 else f"{seconds:g} s"


def part_patterns(parts: Iterable[tuple[str, str]], hint: str) -> str:
    # The media have different resolutions. Keep the north edge at the top.
    drawings = []
    for key, name in parts:
        part = read(TINKERS / "knapping" / f"{key}.json")
        pattern = part["pattern"]
        cells = []
        keep = []
        for y, row in enumerate(pattern):
            columns = []
            for x, mark in enumerate(row):
                if mark == "#":
                    columns.append(str(x + 1))
                    cells.append(f'<rect x="{x}" y="{y}" width="1" height="1"/>')
                else:
                    cells.append(f'<path d="M{x+.36} {y+.36}l.28 .28m0 -.28l-.28 .28"/>')
            if columns:
                keep.append(f"row {y+1} columns {', '.join(columns)}")
        description = f"{name}. Keep " + ". ".join(keep) + ". Remove all other cells."
        drawings.append(f'<figure><svg viewBox="0 0 {len(pattern[0])} {len(pattern)}" role="img" '
                        f'aria-label="{esc(description)}">{"".join(cells)}</svg>'
                        f'<figcaption>{esc(name)}</figcaption></figure>')
    return ('<h3>Which Cells to Keep</h3><p>Keep the solid shape. Remove the cells marked ×. '
            f'{esc(hint)}</p>'
            f'<div class="patterns">{"".join(drawings)}</div>')


def patterns(site: Site) -> str:
    return part_patterns((("knife_blade", "Knife Blade"), ("pick_head", "Pick Head"),
                          ("axe_head", "Axe Head"), ("tool_handle", "Wooden Handle")),
                         "The first three patterns use stone. The handle uses a stick.")


def wand_parts(site: Site) -> str:
    return part_patterns((("focus_crystal", "Focus Crystal"), ("wand_shaft", "Wand Shaft"),
                          ("wand_binding", "Wand Binding")),
                         "Read from the north edge. Start with a shard, a stick and string, respectively.")


def focus_crystals(site: Site) -> str:
    """Show the base values carried by an untuned focus, including those found in built vessels."""
    materials = read(resources("exile_tinkers") / "assets/exile_tinkers/lang/en_us.json")
    words = read(resources("exile_core") / "assets/exile_core/lang/en_us.json")
    rows = []
    for path in (TINKERS.parent / "tinkering/materials/stats").glob("*.json"):
        stats = read(path)["stats"].get("exile_tinkers:crystal")
        if stats is None:
            continue
        name = materials[f"material.exile_tinkers.{path.stem}"]
        schools = ", ".join(words[f"exile_core.spellcraft.school.{key}"] for key in stats["schools"])
        rows.append((esc(name), str(stats["capacity"]), str(stats["draw"]), esc(schools or "All")))
    return table(("Focus Crystal", "Wand Slots", "Draw", "Schools"),
                 sorted(rows, key=lambda row: (int(row[2]), int(row[1]), row[0])))


# The school tags vary with the pack. Short labels are enough for broad ingredient families.
GLYPH_FAMILIES = {
    "c:cobblestones": "Cobblestone", "c:crops/nether_wart": "Nether Wart", "c:dyes": "Any Dye",
    "c:dyes/black": "Black Dye", "c:eggs": "Egg", "c:ender_pearls": "Ender Pearl",
    "c:feathers": "Feather", "c:foods": "Food", "c:gems/certus_quartz": "Certus Quartz Crystal",
    "c:gems/diamond": "Diamond", "c:gems/source": "Source Gem", "c:glass_blocks": "Glass Block",
    "c:ingots/bronze": "Bronze Ingot", "c:ingots/iron": "Iron Ingot", "c:ingots/netherite": "Netherite Ingot",
    "c:leathers": "Leather", "c:nuggets/iron": "Iron Nugget", "c:rods/blaze": "Blaze Rod",
    "c:seeds": "Seeds", "c:slime_balls": "Slimeball", "c:storage_blocks/diamond": "Block of Diamond",
    "c:storage_blocks/redstone": "Block of Redstone", "minecraft:arrows": "Arrow", "minecraft:boats": "Boat",
    "minecraft:buttons": "Button", "minecraft:coals": "Coal or Charcoal", "minecraft:skulls": "Skull",
    "minecraft:wooden_pressure_plates": "Wooden Pressure Plate", "minecraft:wool": "Wool",
}


def glyph_ingredient(site: Site, kind: str, rid: str) -> str:
    def link(key: str) -> str:
        return item(site, key, site.info(key)["t"])

    if kind == "item":
        return link(rid)
    if rid in GLYPH_FAMILIES:
        return esc(GLYPH_FAMILIES[rid])
    choices = site.w.get("tags", {}).get(rid, [])
    if choices:
        return " or ".join(link(key) for key in choices)
    return esc(rid.split(":")[-1].replace("_", " ").title())


GLYPH_COLUMNS = ("Glyph", "What It Does", "Ingredients")
GLYPH_BOOKS = (("I", "Novice", 3), ("II", "Mage’s", 5), ("III", "Archmage", 10))


def glyph_recipes(site: Site) -> str:
    """Use the book labels, progression data and scribing inputs for the same item ID.

    Not Enough Glyphs supplies several namespaces. Its ledger mod can differ from its item namespace.
    """
    data = ROOT / "datapacks/exile-progression/data"
    glossary = read(ROOT / "tools/wiki/player/glyphs.json")
    schools = {}
    for mapping in sorted((data / "exile_core/exile/spellcraft/glyph_schools").glob("*.json")):
        schools.update(read(mapping)["glyphs"])
    by_tier = defaultdict(list)
    with (ROOT / "docs/progression/ledger/ars.csv").open(encoding="utf-8", newline="") as src:
        for row in csv.DictReader(src):
            if tier := re.match(r"Tier (I{1,3}) glyph\b", row["gate"]):
                by_tier[tier[1]].append(row)
    active = {row["item"] for group in by_tier.values() for row in group}
    if active != glossary.keys():
        raise ValueError(f"Check glyph descriptions for {sorted(active ^ glossary.keys())}")

    sections = []
    for tier, book, fee in GLYPH_BOOKS:
        rows = []
        for row in sorted(by_tier[tier], key=lambda r: glossary[r["item"]]["name"].casefold()):
            rid = row["item"]
            ns, key = rid.split(":")
            recipe = read(data / ns / "recipe" / f"{key}.json")
            if recipe["type"] != "ars_nouveau:glyph" or recipe["output"]["id"] != rid or recipe["exp"] != 0:
                raise ValueError(f"Check scribing output and cost for {rid}")
            needs = Counter(next(iter(i.items())) for i in recipe["inputs"])
            ingredients = ", ".join((f"{n} × " if n > 1 else "") + glyph_ingredient(site, *spec)
                                    for spec, n in needs.items())
            word = glossary[rid]
            name = item(site, rid, word["name"])
            school = esc(schools.get(rid, "—").title())
            detail = f'Act {esc(row["act"])} · {school}'
            heading = f'{name}<br><span class="sub">{detail}</span>'
            price = f'<span class="sub">{book} · {fee} Resonance</span>'
            cost = f'<span class="sub">{esc(word["role"])} · Base cost {word["base_cost"]}</span>'
            rows.append((heading, f'{esc(word["use"])}<br>{cost}', f'{ingredients}<br>{price}'))
        sections.append(f"<h2>{book} Book · Tier {tier}</h2>" + table(GLYPH_COLUMNS, rows))
    search = row_filter(GLYPH_COLUMNS, "glyphs by name, role, use, school or ingredient", len(active))
    return (f'<div id="glyphs" class="lookup">{search}'
            f'<div class="unfiltered">{"".join(sections)}</div></div>')


def clay(site: Site) -> str:
    firing = {e["input"]: e for e in read(CORE / "kiln_firing/pottery.json")["entries"]}
    default = read(CORE / "fuel/fuel.json")["kiln"]["default_energy"]
    rows = []
    for path in sorted((CORE / "clay_forming").glob("*.json")):
        shape = read(path)
        recipe = firing.get(shape["result"])
        if not recipe:
            continue
        cells = sum(row.count("#") for layer in shape["layers"] for row in layer)
        label = path.stem.replace("_", " ").title()
        if recipe.get("count", 1) > 1:
            label = f'{recipe["count"]} {label}'
        rows.append((item(site, recipe["result"], label), str(math.ceil(cells / 16)),
                     str(math.ceil(recipe.get("energy", default) / 300)), clock(recipe["ticks"])))
    return ('<h3>Plan a Batch</h3><p>Count clay balls for each shape. The log column assumes ordinary logs '
            'and one piece of kindling. Use the largest fuel figure in your batch.</p>' +
            table(("Fired Piece", "Clay Balls", "Logs", "Time"), rows))


def casting(site: Site) -> str:
    pours = defaultdict(list)
    for path in sorted((CORE / "mould_casting").glob("*.json")):
        for recipe in read(path)["entries"]:
            metal = recipe["fluid"].split("molten_")[-1].title()
            key = (metal, recipe["amount"], recipe["cool_ticks"])
            rid = recipe["mould"]
            name = rid.split(":")[-1].removesuffix("_mould").replace("_", " ").title()
            pours[key].append(item(site, rid, name))
    rows = [(metal, " · ".join(pours[(metal, amount, ticks)]), f"{amount} mB", clock(ticks))
            for metal, amount, ticks in sorted(pours, key=lambda k: (k[0] != "Copper", k))]
    return ('<p>One ingot fills 90 mB. A nugget or a piece of native copper adds 10 mB. '
            'Cooling times start with a full mould.</p>' +
            table(("Metal", "Mould", "Pour", "Cooling"), rows))


def ore_bands(site: Site) -> str:
    ores = read(ROOT / "datapacks/exile-ores/data/exile_ores/ore_table.json")["ores"]
    rows = []
    for ore in sorted(ores, key=lambda o: (o["act"], o["name"])):
        rid = next((i for i in ore["blocks"] if site.info(i)["s"] in site.by_slug), None)
        if not rid:
            continue
        label = ore["name"].replace("_", " ").title()
        sample = ore.get("sample")
        found = item(site, sample, "Loose sample") if sample else "—"
        rows.append((item(site, rid, label), f'{ore["min_y"]} to {ore["max_y"]}', found,
                     f'Act {ore["act"]}'))
    return table(("Deposit", "Y Range", "Surface Clue", "Mining Tier"), rows)


def species(site: Site | None) -> str:
    data = read(CORE / "characters/species.json")["species"]
    rows = []
    for s in data:
        base = f'species/{s["id"]}/'
        advantage = mark(base + "verb") + esc(s["verb_text"])
        cost = mark(base + "price") + esc(s["price_text"]) if s["price_text"] else "—"
        rows.append((esc(s["name"]), advantage, cost))
    return table(("Species", "Advantage", "Trade-Off"), rows)


def backgrounds(site: Site | None) -> str:
    origins = read(CORE / "characters/origins.json")["origins"]
    return table(("Background", "Before the Pod", "Keepsake"),
                 ((mark(f'origin/{s["id"]}') + esc(s["name"]), esc(s["text"]), esc(s["keepsake_text"]))
                  for s in origins))


def classes(site: Site) -> str:
    sources = read(CORE / "backgrounds/landfall.json")["backgrounds"]
    rows = []
    pages = {p["t"]: p["s"] for p in site.pages if p["k"] == "background"}
    for s in sources:
        name = s["name"]
        label = site.link(pages[name], name) if name in pages else esc(name)
        badge = mark(f'background/{s["id"]}')
        flaw = mark(f'flaw/{s["flaw"]}') if s.get("flaw") and s["flaw_text"] else ""
        rows.append((badge + label, esc(s["kit_text"]), flaw + esc(s["flaw_text"].split(".")[0])))
    return table(("Class", "Starting Kit", "Usual Flaw"), rows)


def meals(site: Site) -> str:
    recipes = {}
    for path in sorted((CORE / "kitchen_recipes").glob("*.json")):
        recipes.update(read(path))
    rows = []
    for rid in ("minecraft:baked_potato", "minecraft:mushroom_stew", "minecraft:beetroot_soup",
                "minecraft:bread", "minecraft:cookie", "minecraft:pumpkin_pie", "exile_core:lamplit_chowder"):
        recipe = recipes[rid]
        label = site.info(rid)["t"]
        if recipe.get("count", 1) > 1:
            label = f"{label} × {recipe['count']}"
        things = []
        for step in recipe["ingredients"]:
            key = step["item"]
            name = item(site, key, site.info(key)["t"])
            things.append((f"{step['count']} × " if step.get("count", 1) > 1 else "") + name)
        needs = " + ".join("Prep surface" if x == "prep" else x.title() for x in recipe["needs"])
        rows.append((item(site, rid, label), ", ".join(things), esc(needs), f'{recipe["seconds"]} s'))
    return table(("Dish", "Ingredients", "Equipment", "Time"), rows)


TABLES = {"knapping": patterns, "wand-parts": wand_parts, "focus-crystals": focus_crystals,
          "glyph-recipes": glyph_recipes,
          "clay": clay, "casting": casting, "ore-bands": ore_bands,
          "species": species, "backgrounds": backgrounds, "classes": classes, "meals": meals}


def insert_tables(site: Site, body: str) -> str:
    return re.sub(r"<p>\{\{([a-z-]+)\}\}</p>", lambda m: TABLES[m[1]](site), body)


def reckoning_board(site: Site) -> str:
    """Use the same order, tactics and start conditions as the individual encounters."""
    rows = []
    for boss in sorted((p for p in site.pages if p.get("order")), key=lambda p: p["order"]):
        info = boss.get("encounter", {})
        name = site.link(boss["s"], boss["t"])
        act = site.act_by_no.get(boss["a"])
        if act:
            name += f'<br><small>{site.link(act["s"], "Act " + str(boss["a"]))}</small>'
        start = esc(info.get("start", ""))
        if info.get("map"):
            start += " " + site.link(info["map"], "Ledger →")
        rows.append((name, start, esc(info.get("counter", ""))))
    return '<h2 id="board">Reckoning Board</h2>' + table(("Boss", "Start the Fight", "Watch For"), rows)
