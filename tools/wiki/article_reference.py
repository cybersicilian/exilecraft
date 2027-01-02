"""Player-facing use, room and history data, keyed by the exact registry ID."""
from collections import defaultdict
from hashlib import sha256
from pathlib import Path
import json

from player_tables import table
from views import Site, esc, slugify

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "tools/wiki/player"


def room_rules(members):
    """Resolve block tags while the pack's block registry is still available."""
    rules = {}
    for path in sorted(ROOT.glob("mods/*/src/main/resources/data/*/exile/furniture/*.json")):
        for key, spec in json.loads(path.read_text()).items():
            if not key.startswith("_"):
                rules[key] = spec
    tags = {key: members(key[1:], "block") for key in rules if key.startswith("#")}
    for name in ("doors", "fence_gates", "trapdoors", "fences", "stairs", "slabs"):
        tags[name] = members("minecraft:" + name, "block")
    for name in ("glass_blocks", "glass_panes"):
        tags[name] = members("c:" + name, "block")
    return {"rules": rules, "tags": tags}


def room_effects(site: Site):
    data = site.w.get("rooms", {})
    tags = data.get("tags", {})
    rules = dict(data.get("rules", {}))
    for tag, ids in tags.items():
        if tag.startswith("#"):
            for rid in ids:
                rules.setdefault(rid, rules[tag])
    effects = defaultdict(list)
    for key, text in (
        ("doors", "A door separates rooms. Open it to exchange heat and moisture."),
        ("fence_gates", "A gate counts as a doorway. Open it to exchange heat and moisture."),
        ("trapdoors", "A hatch counts as a doorway when neither block directly above or below it is solid."),
        ("fences", "A fence can bound a room. Use a gate for a doorway."),
        ("stairs", "Stairs can form a wall or roof. Leave space above a stair to use it as a seat."),
        ("slabs", "Slabs can form a wall, floor or roof."),
        ("glass_blocks", "Each window block adds 10 percentage points to the light multiplier, up to 100%."),
        ("glass_panes", "Each window pane adds 10 percentage points to the light multiplier, up to 100%."),
    ):
        for rid in tags.get(key, ()):
            effects[rid].append(text)
    for rid in site.by_id:
        if not rid.endswith("_window") or site.by_id[rid]["k"] != "block":
            continue
        effects[rid].append("Open the window to exchange heat and moisture. Each window cell adds 10 percentage points to the light multiplier, up to 100%.")
    states = defaultdict(list)
    for key, spec in rules.items():
        if "[" in key:
            rid, state = key[:-1].split("[", 1)
            states[rid].append((state, spec))

    def describe(rid):
        result = list(effects.get(rid, ()))
        spec = rules.get(rid) or rules.get(rid.partition(":")[0] + ":*")
        for state, row in [*states[rid], ("", spec)]:
            if not row:
                continue
            category = row["category"].replace("_", " ").title()
            room = row.get("room", "any")
            value = row.get("value", 1)
            label = f"{category} · Base value {value}"
            if category == "Garbage":
                label = f"Adds {value} to the room’s litter"
            if room != "any":
                label += " · " + room.replace("_", " ").title()
            if state:
                label = state.replace("_", " ").replace("=", " = ") + " · " + label
            result.append(label)
        return tuple(result)

    for page in (*site.pages, *site.inventory):
        if page["k"] not in ("item", "block", "set", "material"):
            continue
        ids = [(page.get("id"), page["t"])] + [(rid, name) for rid, name, *_ in page.get("var", [])]
        groups = defaultdict(list)
        for rid, name in ids:
            if rid and (effect := describe(rid)):
                groups[effect].append(name)
        if groups:
            page["room_effects"] = [(names, effect) for effect, names in groups.items()]
            if not page.get("d") and len(groups) == 1:
                first = next(iter(groups))[0]
                if first.endswith("."):
                    page["d"] = f"<p>{esc(first)}</p>"
                elif "Base value" in first:
                    category = first.split(" · Base value")[0].split(" · ")[-1].lower()
                    page["d"] = f'<p>Counts toward the room’s <a href="#room-properties">{esc(category)}</a> score.</p>'


def room_section(page):
    rows = []
    for names, effects in page.get("room_effects", ()):
        label = ", ".join(dict.fromkeys(names))
        rows.append((esc(label), "<br>".join(map(esc, effects))))
    if not rows:
        return ""
    score = ""
    if any("Base value" in effect for _, effects in page["room_effects"] for effect in effects):
        score = "The first piece of each kind counts in full. Additional pieces of the same kind add less. "
    return ('<h2 id="room-properties">Room Properties</h2>' + table(("Block", "Effect"), rows)
            + f'<p class="meta">{score}<a href="guide-shelter.html">Shelter and First Aid</a></p>')


def notes(site):
    entries = json.loads((DATA / "article_notes.json").read_text())
    releases = {r["versionId"]: r for r in json.loads((ROOT / "launcher/changes.json").read_text())["entries"]
                if "versionId" in r}
    climate = "0.1.0-alpha.20261227.7"
    for rid in [*site.w.get("rooms", {}).get("tags", {}).get("doors", ()),
                "exile_core:casement_window", "exile_core:wattle_window"]:
        entries.setdefault(rid, {}).setdefault("changes", {})[climate] = (
            "Open doors and windows let heat and moisture pass between rooms or outdoors.")
    for rid, note in entries.items():
        page = site.by_slug.get(note.get("page") or site.info(rid)["s"])
        if not page:
            continue
        if lead := note.get("lead"):
            page["d"] = "".join(f"<p>{esc(line)}</p>" for line in lead)
            if note.get("page"):
                page["sec"] = [(title, body) for title, body in page.get("sec", []) if title != "How to Use It"]
        if facts := note.get("facts"):
            page["facts"] = facts
        for version, change in note.get("changes", {}).items():
            if version in releases and (version, change) not in page.get("history", ()):
                page.setdefault("history", []).append((version, change))


def end_sections(page):
    html = ""
    if facts := page.get("facts"):
        html += '<h2 id="fun-facts">Fun Facts</h2>' + "".join(f"<p>{esc(fact)}</p>" for fact in facts)
    if history := page.get("history"):
        html += '<h2 id="changelog">Changelog</h2>' + table(("Version", "Change"),
                                                           [(esc(v), esc(s)) for v, s in history])
    return html


def disambiguate(site, write, title):
    """Keep every original route and ID lookup. Only equal display names share a page."""
    from power_terms import display
    groups = defaultdict(list)
    for page in site.by_slug.values():
        groups[display(page["t"]).casefold()].append(page)
    index = []
    for name, pages in sorted(groups.items()):
        if len(pages) < 2:
            continue
        label = display(pages[0]["t"])
        suffix = sha256(name.encode()).hexdigest()[:10]
        slug = f"disambiguation-{slugify(label)[:80]}-{suffix}"
        rows = []
        for p in pages:
            p["namesakes"] = slug
            link = site.link(p["s"], p["t"])
            icon = site.slot(p.get("sp"), p["t"], p["k"])
            mod = site.mod_link(p["m"]) if p.get("m") else ""
            act = site.act_link(p["a"]) if p.get("a") is not None else ""
            rows.append((f'<span class="il">{icon}{link}</span>', esc(site.kind(p)), mod, act,
                         f'<code>{esc(p.get("id", ""))}</code>'))
        body = table(("Page", "Type", "Mod", "Act", "ID"), rows)
        heading = f"{label} (Disambiguation)"
        write(site.href(slug), f"{heading} · {title}", f'<article class="page"><h1>{esc(heading)}</h1>{body}</article>')
        index.append([label, slug, "Disambiguation", "", ""])
    return index


def namesakes(site, page):
    if slug := page.get("namesakes"):
        return f'<p class="related wiki-banner">{site.link(slug, "Other Pages Named " + page["t"])}</p>'
    return ""
