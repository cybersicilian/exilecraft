"""Build public reading paths from the shipped game, guide links and recipe graph."""
from __future__ import annotations

import re
from pathlib import Path

from advancements import Atlas, slug
from player_sources import Copy, english, hints, instructions, item_sources, remedies, resident_pages, specimens
from player_tables import insert_tables, read, table
from views import Page, Site, esc

HERE = Path(__file__).resolve().parent
GUIDES = {
    "npc": "towns", "room": "shelter", "food": "cooking", "act": "progression",
    "potion": "alchemy", "ingredient": "alchemy", "background": "character",
}
ACT_GUIDES = {0: "getting-started", 1: "automation", 2: "towns", 3: "magic", 4: "foundry"}


def relate(site: Site, p: Page, guide: str) -> None:
    key = f"guide-{guide}"
    links = site.guide_links[p["s"]]
    if key in site.by_slug and key not in links:
        links.append(key)


def connect(site: Site, atlas: Atlas) -> None:
    """Cross-link deliberate mentions before expanding any reference tables."""
    for g in site.w["guides"]:
        key = g["s"]
        if not key.startswith("guide-"):
            continue
        for target in re.findall(r"""href=['"]#([^'"]+)['"]""", g.get("html", "")):
            page = site.by_slug.get(target)
            if page and page["k"] != "guide":
                relate(site, page, key[6:])
        g["html"] = insert_tables(site, g.get("html", ""))

    for root, tab in atlas.tabs.items():
        act = tab.get("act")
        page = site.act_by_no.get(act)
        if not page:
            continue
        goal = atlas.about(root)
        page.update(map=slug(root), goal=goal)
        steps = [node for node in tab["nodes"] if node in atlas.nodes and atlas.roles.get(node) == "main"
                 and "/route_" in node]
        # Give readers a few landmarks before the long act catalogue.
        milestones = dict.fromkeys(steps[i] for i in (0, len(steps) // 2, -1)) if steps else {}
        links = [site.link(slug(root), "Open Map")] + [atlas.link(step, root) for step in milestones]
        page["d"] = f'<p>{esc(goal)}</p><p><b>Ledger</b> · {" · ".join(links)}</p>'
        relate(site, page, ACT_GUIDES.get(act, "boss-ladder"))

    fights = read(HERE / "player/encounters.json")
    for p in site.pages:
        if p.get("order") and p.get("id") in fights:
            info = fights[p["id"]]
            start = esc(info["start"])
            if info.get("step") in atlas.nodes:
                info["map"] = slug(info["step"])
                start += " " + site.link(info["map"], "Open Ledger Step →")
            p["encounter"] = info
            p["d"] = f'<p><b>Start the fight.</b> {start}</p>' + p.get("d", "")
            p.get("led", {}).pop("gate", None)
            relate(site, p, "boss-ladder")
        if p["k"] in GUIDES:
            relate(site, p, GUIDES[p["k"]])
        if p.get("ore") or p.get("specimen") == "lapidary":
            relate(site, p, "mining")
        if p.get("specimen") == "herbarium":
            relate(site, p, "fields")
        if p.get("id", "").startswith("exile_core:herbal_"):
            relate(site, p, "shelter")


def clean_gate(copy: Copy, p: Page) -> None:
    ledger = p.get("led")
    if not ledger:
        return
    text = ledger.pop("gate", "")
    # Some gates include a file reference or repeated act, others are editorial stubs.
    text = re.sub(r"\s*\([^()]*(?:\.json|loot_modifiers/|crafting_shapeless|crafting_shaped)[^()]*\)", "", text)
    text = re.sub(r"\s*\((?:Act \d+|structure set [\w./-]+)\)$", "", text).strip()
    text = re.sub(r"^Spawn by world tier in exile_\w+:([\w_]+)$",
                  lambda m: "Spawns by world tier in " + m[1].replace("_", " ").title(), text)
    text = re.sub(r";?\s*level band [\d-]+$", "", text).strip()
    text = re.sub(r"\s*\((?:flex_|[a-z]+:[a-z_]+/)[^()]*\)", "", text)
    if not text or re.search(
        r"^(?:its recipe|a mob drop or gathered|act \d+$|another look|off$|as above|none$|"
        r"n/a$|unknown$|as in |vanilla$|a variant|one technique|assembled from (?:an intermediate|parts)|default$|"
        r"act \d+ kitchen$|food: raw from the world|cooked at the kitchen$)"
        r"|\b(?:not in |no direct|as upstream|mod default|unused|palette.only|level band|disabled|"
        r"nothing yet|not used|still uses|built.in recipe|no gate|TerraBlender|has no|pack pin)\b", text, re.I):
        return
    text = re.sub(r"^from (wake|settling|frontier|hardlands)\b", lambda m: "From the " + m[1].title() + " ring", text)
    if gate := copy.clean(text):
        ledger["gate"] = gate[:1].upper() + gate[1:]


def joined(parts: list[str]) -> str:
    if len(parts) <= 2:
        return " and ".join(parts)
    return ", ".join(parts[:-1]) + " and " + parts[-1]


def recipes(site: Site, p: Page) -> str:
    """Name guaranteed results, including recipes that accept this item through a tag."""
    data = site.recipes
    rid = p.get("id")
    ids = {rid, *(v[0] for v in p.get("var", ()))}
    if not rid and not p.get("var"):
        return ""
    for i in p.get("rc", []):
        recipe = data[i]
        if not recipe["out"] or recipe["out"][0].get("o") != [rid] or recipe["out"][0].get("ch", 1) != 1:
            continue
        if recipe.get("ty") == "exile_core:kitchen":
            needs = recipe["st"].partition(": ")[2].lower().replace(" + ", " and ").replace("prep", "prep surface")
            count = recipe["out"][0].get("n", 1)
            time = recipe.get("time", "").replace(" s", " seconds")
            gear = f" with {esc(needs)}" if needs else ""
            servings = f" Each batch makes {count}." if count > 1 else ""
            return f'<p>At the {site.station_link("exile_core:cooks_table")}{gear}, this dish takes {esc(time)}.{servings}</p>' if time else ""
    outputs = {}
    for i in p.get("ru", []):
        recipe = data[i]
        if not recipe.get("out") or not any(ids.intersection(s.get("o", ())) for s in recipe["in"]):
            continue
        out = recipe["out"][0]
        if len(out.get("o", [])) != 1 or out.get("ch", 1) != 1:
            continue
        info = site.info(out["o"][0])
        key = info["s"]
        if key in site.by_slug and key != p["s"]:
            outputs.setdefault(key, site.link(key, info["t"]))
    if not outputs:
        return ""
    sample = joined(list(outputs.values())[:3])
    more = f' and <a href="#uses">{len(outputs) - 3} other products</a>' if len(outputs) > 3 else ""
    return f"<p>Use it to make {sample}{more}.</p>"


def lead(site: Site, p: Page) -> str:
    """Put a useful known fact first. Leave sparse entries to the detail panel."""
    if food := p.get("food"):
        p["rc"] = sorted(p.get("rc", []), key=lambda i: site.w["recipes"][i]["ty"] != "exile_core:kitchen")
        if p["rc"] and site.w["recipes"][p["rc"][0]]["ty"] == "exile_core:kitchen":
            return recipes(site, p)
        if food.get("calories"):
            return f'<p>One serving provides <b>{esc(food["calories"])} Cal</b>.</p>'
    if ore := p.get("ore"):
        return f'<p>Look between <b>Y {esc(ore["min_y"])} and {esc(ore["max_y"])}</b>.</p>'
    if p["k"] == "biome":
        mobs = [site.by_slug[x] for x in p.get("mobs", []) if x in site.by_slug]
        if mobs:
            return "<p>Look for " + joined([site.link(m["s"], m["t"]) for m in mobs[:3]]) + ".</p>"
    if p["k"] == "ingredient":
        brews = [site.by_slug[x] for x in p.get("usedby", []) if x in site.by_slug]
        if brews:
            return "<p>Use this ingredient for " + joined([site.link(q["s"], q["t"]) for q in brews[:3]]) + ".</p>"
    if p["k"] in ("block", "item", "material", "food", "ingredient"):
        return recipes(site, p)
    return ""


def usage_text(text: str) -> str:
    """Keep instructions for using the finished item, even when it has a crafting recipe."""
    def placement(sentence):
        return (re.match(r"^(?:Place|Put|Lay|Stack|Arrange|Set|Fill|Surround|Line|Pair|Combine|Mix|Fit)\b", sentence)
                and re.search(r"\b(?:row|column|grid|stump|slot|centre|middle|above|below|over|between|either side|diagonally|corners?)\b", sentence))
    return " ".join(line for line in re.split(r"(?<=[.!?]) +", text) if not placement(line))


def prepare(site: Site, atlas: Atlas) -> None:
    lang = english()
    copy = Copy(lang)
    steps, tips = instructions(site, lang, copy), hints(site, lang, copy)
    sources = item_sources(site, lang, copy)
    for page in site.pages:
        key = page["s"]
        gate = page.get("led", {}).get("gate", "")
        if re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", gate) and gate in site.by_id:
            target = site.by_id[gate]
            if target["s"] != key:
                page["d"] = "<p>See " + site.link(target["s"], target["t"]) + ".</p>"
        clean_gate(copy, page)
        if page.get("fr"):
            page["fr"] = [[how, s] for how, s in page["fr"] if s in site.by_slug and (s != key or page.get("var"))]
        # Strip the boilerplate in older snapshots and Ledger imports, preserving actual tooltips.
        if re.match(r"<p><b>.*?</b> is an? ", page.get("d", "")):
            page["d"] = page["d"].partition("</p>")[2]
        facts = sources.get(key, {})
        source = facts.get(page.get("id"))
        if source or key in steps or key in tips:
            page.get("led", {}).pop("gate", None)
        if page.get("rc"):
            facts = {rid: usage_text(text) for rid, text in facts.items()}
            source = facts.get(page.get("id"))
        if source:
            page["d"] = f"<p>{esc(source)}</p>" + page.get("d", "")
        if page.get("rc"):
            if key in steps:
                steps[key] = [use for line in steps[key] if (use := usage_text(line))]
            if key in tips:
                tips[key] = usage_text(tips[key])
        if steps.get(key):
            body = "<ol>" + "".join(f"<li>{esc(line)}</li>" for line in steps[key]) + "</ol>"
            page.setdefault("sec", []).insert(0, ["How to Use It", body])
        elif tips.get(key) and tips[key] != source:
            page["d"] = page.get("d", "") + f"<p>{esc(tips[key])}</p>"
        if page.get("var") and facts:
            rows = [(esc(label), esc(facts[rid])) for rid, label, _ in page["var"] if facts.get(rid)]
            if len(rows) == 1 and not page.get("d"):
                label, method = rows[0]
                page["d"] = f"<p><b>{label}</b> · {method}</p>"
            elif rows:
                page.setdefault("sec", []).append(["How to Get the Parts", table(("Form", "Method"), rows)])
        if not page.get("d") and not steps.get(key):
            page["d"] = lead(site, page)
    for page in site.inventory:
        if not page.get("d") and page.get("ru"):
            page["d"] = recipes(site, page)
    for page in (*site.pages, *site.inventory):
        if not page.get("id") or page["k"] not in ("block", "item", "material", "station"):
            continue
        prefix = "exile_core.adv.operation." + page["id"].replace(":", ".")
        operation = [copy.instructions(lang.get(prefix + "." + part, "")) for part in ("run", "result")]
        if any(operation):
            page["d"] = "".join(f"<p>{esc(line)}</p>" for line in operation if line)
    specimens(site, lang, copy)
    remedies(site, lang, copy)
    resident_pages(site, lang, copy)
    connect(site, atlas)
