"""Public skill pages use the same branches and level requirements as SkillTable."""
from collections import defaultdict

from player_tables import table
from views import esc, slugify, tag_name


def total_xp(level: int) -> int:
    """XpCurve.xpForLevel rounds each term before dividing the sum by four."""
    return sum(int(n + 300 * 2 ** (n / 7)) for n in range(1, level)) // 4


def progression(data: dict) -> str:
    """Keep tied levels together, including automatic unlocks at a perk level."""
    rows = defaultdict(list)
    for unlock in data["unlocks"]:
        rows[unlock["level"]].append(f'<strong>Automatic</strong> · {esc(unlock["text"])}')
    names = {node["id"]: node["name"] for branch in data["branches"] for node in branch["nodes"]}
    for branch in data["branches"]:
        previous = None
        for node in branch["nodes"]:
            required = node.get("requires", previous)
            previous = node["id"]
            label = esc(branch["name"])
            if required:
                label += f' · Requires {esc(names[required])}'
            details = []
            if node.get("needs"):
                details.append(f'<b>Needs</b> · {esc(node["needs"])}')
            if node.get("how"):
                details.append(esc(node["how"]))
            more = ('<details><summary>How to Use It</summary>' +
                    ''.join(f'<p>{text}</p>' for text in details) + '</details>') if details else ''
            rows[node["level"]].append(
                f'<div id="perk-{slugify(node["id"])}"><strong>{esc(node["name"])}</strong> · {label}'
                f'<br>{esc(node["text"])}{more}</div>')
    return table(("Level", "Unlocks and Perks"),
                 ((f'{level}<br><small>{total_xp(level):,}&nbsp;XP</small>', "<hr>".join(rows[level]))
                  for level in sorted(rows)))


def player_skill(page: dict, growth_link: str) -> None:
    data = page.pop("skill_data")
    page["ib"] = [(k, v) for k, v in page["ib"] if k != "Trained by" and v != "None"]
    sections = dict(page["sec"])
    # The Ledger description already explains both the activity and its reward.
    page["d"] = page["d"].replace("<p>", "<p><b>How to Level Up</b> · ", 1)
    if not data.get("character_level", True):
        page["d"] += "<p>Levels in this skill do not count toward your character level.</p>"
    page["sec"] = []
    if "Skills under it" in sections:
        page["sec"].append(["Skills in This Group", sections["Skills under it"]])
    examples = page.pop("xp_examples", [])
    if examples:
        rows = []
        for target, values, _ in examples:
            label = tag_name(target).capitalize() if target.startswith("#") else target.split(":")[-1].replace("_", " ").title()
            rows.append((esc(label), esc(values["xp"]), esc(values.get("calories", "—"))))
        page["sec"].append(["XP Examples", table(("Target", "Base XP", "Calories"), rows)])
    if "Flat bonuses" in sections:
        page["sec"].append(["Automatic Bonuses", sections["Flat bonuses"]])
    intro = (f'<p>XP totals show when you reach each level. Automatic unlocks apply immediately. '
             f'Perks can appear on {growth_link} once you reach that level and have the required perk. '
             'Choose a perk to gain its effect.</p>')
    page["sec"].append(["Perks by Level", intro + progression(data)])
