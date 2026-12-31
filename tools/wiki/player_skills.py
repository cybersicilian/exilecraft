"""Public skill pages use the same branches and level requirements as SkillTable."""
from functools import cache

from perk_graph import tree
from player_tables import table
from views import Page, Site, esc, tag_name
from wiki_symbols import mark


@cache
def total_xp(level: int) -> int:
    """XpCurve.xpForLevel rounds each term before dividing the sum by four."""
    return sum(int(n + 300 * 2 ** (n / 7)) for n in range(1, level)) // 4


def heading(site: Site, page: Page) -> str:
    """Leave the full article width for the prerequisite paths."""
    fields = dict(page.get("ib", []))
    group = site.fix_links(fields.get("Superskill", "")) or esc(page.get("sub"))
    facts = [group, "Levels " + fields.get("Levels", "1–99"), site.fix_links(fields.get("Stations", ""))]
    meta = " · ".join(fact for fact in facts if fact)
    return (f'<header class="skill-title">{site.slot(page.get("sp"), page["t"], "skill")}'
            f'<div><h1>{esc(page["t"])}</h1><div class="skill-facts">{meta}</div></div></header>')


def unlocks(data: dict) -> str:
    rows = []
    for unlock in sorted(data["unlocks"], key=lambda u: u["level"]):
        level = unlock["level"]
        symbol = mark(f'unlock/{data["skill"]}/{level}')
        rows.append((str(level), f'{total_xp(level):,}', symbol + esc(unlock["text"])))
    return table(("Level", "Total XP", "Unlock"), rows)


def player_skill(page: dict, growth_link: str, target_link=None) -> None:
    data = page.pop("skill_data")
    page["ib"] = [(k, v) for k, v in page["ib"] if k != "Trained by" and v != "None"]
    sections = dict(page["sec"])
    page["d"] = page["d"].replace("<p>", "<p><b>How to Level Up</b> · ", 1)
    if not data.get("character_level", True):
        page["d"] += "<p>Levels in this skill do not count toward your character level.</p>"
    page["sec"] = []
    levels = {n["level"] for b in data["branches"] for n in b["nodes"]}
    if levels:
        page["perk_art"] = {n["name"]: n["id"] for b in data["branches"] for n in b["nodes"]}
        intro = (f'<p class="perk-intro">Choose a perk to see its effect. {growth_link} can offer it '
                 'when you reach its level and have the preceding perk.</p>')
        graph = tree(data, {level: total_xp(level) for level in levels})
        page["sec"].append(["Perks by Level", intro + graph])
    if data["unlocks"]:
        page["sec"].append(["Automatic Unlocks", unlocks(data)])
    if "Flat bonuses" in sections:
        page["sec"].append(["Automatic Bonuses", sections["Flat bonuses"]])
    if "Skills under it" in sections:
        page["sec"].append(["Skills in This Group", sections["Skills under it"]])
    examples = page.pop("xp_examples", [])
    if examples:
        rows = []
        for target, values, _ in examples:
            label = tag_name(target) if target.startswith("#") else target.split(":")[-1].replace("_", " ").title()
            rows.append((target_link(target) if target_link else esc(label), esc(values["xp"]), esc(values.get("calories", "—"))))
        page["sec"].append(["XP Examples", table(("Target", "Base XP", "Calories"), rows)])
