"""Player-facing facts keyed by the exact game IDs used in the Ledger and hints."""
from __future__ import annotations

import re
from collections import defaultdict

from player_tables import CORE, ROOT, read, resources
from player_text import gameplay_text
from views import Site, esc


def english() -> dict[str, str]:
    lang = {}
    for path in sorted((ROOT / "mods").glob("*/src/main/resources/assets/exile_*/lang/en_us.json")):
        lang.update(read(path))
    return lang


# Authored Ledger copy can name levels. Item lookups must leave those discoveries in game.
_UNSUITABLE = re.compile(
    r"\b(?:ledger row|design ledger|upstream|unimplemented|developer|default config|config file|"
    r"unregistered|unobtainable|pack override|data pack|modpack config|unplaced|fallback|disabled by|"
    r"temporary|disabled in|stand-ins?|out of scope|internal only|todo|workaround|not shipped|"
    r"no recipe yet|no survival|unwired|unavailable until implemented|as the mod has it)\b"
    r"|\.(?:json|toml|java|md|csv)\b|[a-z0-9_]+:[a-z0-9_]+[/_]|[a-z]+_[a-z_]+|%\d*\$?[sdf]|\{[0-9]\}", re.I)


class Copy:
    def __init__(self, lang: dict[str, str]):
        skills = {name for key, name in lang.items() if re.fullmatch(r"exile_core\.skill\.\w+", key) and name}
        skills.update(k.split(".")[-1].replace("_", " ") for k in lang if k.startswith("exile_core.skill_blurb."))
        skills.discard("")
        names = "|".join(map(re.escape, sorted(skills))) or r"(?!)"
        self.gate = re.compile(r"\b(?:" + names + r")\s+(?:level\s+)?\d+\b", re.I)

    def clean(self, text: str) -> str:
        text = gameplay_text(text or "")
        if not text or _UNSUITABLE.search(text) or self.gate.search(text):
            return ""
        return text

    def instructions(self, text: str) -> str:
        # Omit a whole sentence containing a skill gate, never leave a broken clause.
        return " ".join(filter(None, map(self.clean, re.split(r"(?<=[.?!])\s+", text))))


def instructions(site: Site, lang: dict[str, str], copy: Copy) -> dict[str, list[str]]:
    """In-world demonstrations use subjects or tags. Only exact matches become page instructions."""
    tags = site.w.get("tags", {})
    index = {}
    for path in sorted((resources("exile_core") / "assets/exile_core/exile_guides").glob("*.json")):
        data = read(path)
        steps = [copy.instructions(lang.get(f"exile_core.guide.{path.stem}.{i}", ""))
                 for i in range(1, len(data.get("steps", [])) + 1)]
        if not steps or not all(steps):
            continue
        for subject in data.get("subjects") or [data["category"]]:
            for rid in tags.get(subject[1:], []) if subject.startswith("#") else [subject]:
                slug = site.info(rid)["s"]
                if slug in site.by_slug:
                    index[slug] = steps
    return index


def hints(site: Site, lang: dict[str, str], copy: Copy) -> dict[str, str]:
    index = {}
    for path in sorted((ROOT / "mods").glob("*/src/main/resources/data/*/exile/hints/*.json")):
        for entry in read(path).values():
            if not isinstance(entry, dict) or entry.get("trigger") not in ("look", "place", "pickup", "craft"):
                continue
            tip = copy.instructions(lang.get(entry.get("text"), ""))
            if not tip:
                continue
            for match in (entry.get("match") or "").split("|"):
                # Wildcards and tags may cover things with different uses. Keep them in-game.
                if not re.fullmatch(r"[\w.-]+:[\w./-]+", match) or match.startswith("formed:"):
                    continue
                slug = site.info(match)["s"]
                if slug in site.by_slug and site.by_slug[slug].get("id") == match:
                    index.setdefault(slug, tip)
    return index


def item_sources(site: Site, lang: dict[str, str], copy: Copy) -> dict[str, dict[str, str]]:
    """Retain form labels on merged pages, e.g. copper sheets and native copper."""
    sources = defaultdict(dict)
    for k, text in lang.items():
        if not k.startswith("exile_core.ledger.source."):
            continue
        rid = k.removeprefix("exile_core.ledger.source.").replace(".", ":", 1)
        key = site.info(rid)["s"]
        if key in site.by_slug and (source := copy.instructions(text)):
            sources[key][rid] = source
    return sources


def specimens(site: Site, lang: dict[str, str], copy: Copy) -> None:
    """Add the Ledger's locations to exact specimens, never a whole material family."""
    for book in ("herbarium", "lapidary"):
        for entry in read(CORE / f"cabinet/{book}.json")["specimens"]:
            key = entry["id"].partition(":")[2]
            notes = {k: copy.clean(lang.get(f"exile_cabinet.{k}.{key}", ""))
                     for k in ("name", "found", "habits", "use", "grown")}
            if not notes["name"] or not notes["found"]:
                continue
            for rid in entry.get("items", []):
                page = site.by_id.get(rid)
                if not page or page.get("var"):
                    continue
                text = f'<p><b>{esc(notes["name"])}</b> · {esc(notes["found"])}</p>'
                for label, k in (("", "habits"), ("Use", "use"), ("Growing Crystals", "grown")):
                    if notes[k]:
                        prefix = f"<b>{label}</b> · " if label else ""
                        text += f"<p>{prefix}{esc(notes[k])}</p>"
                page.setdefault("sec", []).append((book.title(), text))
                page["specimen"] = book


def remedies(site: Site, lang: dict[str, str], copy: Copy) -> None:
    for key, value in lang.items():
        if not key.startswith("exile_core.medicine.recipe."):
            continue
        form = key.rsplit(".", 1)[1]
        page = site.by_id.get("exile_core:herbal_" + form)
        if page and (action := copy.clean(value)):
            tip = lang["exile_core.medicine.use"] if form != "dried" else "Keep dried herbs for the Alchemy Bench."
            page["d"] = f"<p>{esc(action)}</p><p>{esc(tip)}</p>"


def resident_pages(site: Site, lang: dict[str, str], copy: Copy) -> None:
    """Separate the bedroom every arrival occupies from its additional room and work block."""
    pages = {(p.get("m"), p["t"]): p for p in site.pages if p["k"] == "npc"}
    definitions = {}
    for file in sorted((ROOT / "mods").glob("*/src/main/resources/data/*/exile/townsfolk/*.json")):
        ns = file.parents[2].name
        data = read(file)
        name = data.get("name") or file.stem.replace("_", " ").title()
        if (ns, name) in pages:
            definitions[f"{ns}:{file.stem}"] = pages[ns, name], data
    for page, data in definitions.values():
        arrival = data.get("arrival", {})
        kind = arrival.get("kind", arrival.get("type"))
        flag = arrival.get("flag", "")
        needs = ["Leave a free bedroom in the town."]
        room = data.get("room", "bedroom")
        if room != "bedroom":
            label = lang.get("exile_commons.room." + room, room.replace("_", " ").title())
            needs.append(f"Provide a separate room for work ({esc(label)}).")
        if block := data.get("work_block"):
            needs.append(f"Place {site.item_link(block)} within eight blocks of the town centre along each horizontal axis and four vertically.")
        if kind in ("holding", "player_has_item"):
            options = [site.item_link(rid) for rid in arrival["items"]]
            needs.append("Have someone in town carry " + " or ".join(options) + ".")
        elif kind == "flag":
            label = lang.get("exile_commons.arrival.flag." + re.sub("[/:]", ".", flag))
            if flag.startswith(("boss/", "invasion/")) or flag == "killed/minecraft:wither":
                name = re.split(r"[/:]", flag)[-1].replace("_", " ").title()
                needs.append(f"Defeat the {esc(name)}.")
            elif flag == "killed/goety":
                needs.append("Defeat a Goety boss.")
            elif label:
                needs.append("Wait until " + esc(label.replace(" freed ", " is freed ")) + ".")
        elif kind in ("faction", "core_faction"):
            name = flag.split(":")[-1].replace("_", " ").title()
            start = "Bring the town into good standing with " if kind == "faction" else "Have a character hold rank with "
            needs.append(start + esc(name) + ".")
        elif kind == "underworld":
            needs.append("The settlement must be a town or larger, with at least three crimes reported here.")
        elif kind == "cavern_town":
            needs.append("Choose a cavern hamlet or hub.")
        for rid in arrival.get("with", []):
            if rid in definitions:
                other = definitions[rid][0]
                needs.append(f'Settle the {site.link(other["s"], other["t"])} here first.')
        rows = [(k, v) for k, v in page.get("ib", []) if k != "Arrives when"]
        verb = data.get("verb", {}).get("id", "")
        button = lang.get(verb.replace(":", ".verb.") + ".button", "")
        if button and copy.clean(button):
            rows.append(("Ask", esc(button)))
        page["ib"] = rows
        greetings = [text for key in data.get("dialogue", {}).get("greet", [])
                     if (text := copy.clean(lang.get(key, "")))]
        quote = f"<blockquote>“{esc(greetings[0])}”</blockquote>" if greetings else ""
        page["d"] = ('<h2>How to Attract This Resident</h2><ul>' +
                     "".join(f"<li>{line}</li>" for line in needs) + "</ul>" + quote)
