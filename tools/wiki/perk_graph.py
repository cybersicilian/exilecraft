"""Connected paths for the skill tables. The level and branch axes swap on narrow screens."""
from __future__ import annotations

import re
from collections import Counter
from dataclasses import dataclass

from views import esc, slugify
from wiki_symbols import mark


@dataclass(frozen=True)
class Step:
    key: str
    name: str
    level: int
    branch: str
    requires: str
    lane: int
    column: int
    effect: str
    needs: str
    how: str


def steps(branches: list[dict], levels: list[int]) -> dict[str, Step]:
    """SkillTable uses an explicit prerequisite if supplied, otherwise the previous perk in this branch."""
    nodes = {}
    for lane, branch in enumerate(branches):
        previous = ""
        for row in branch["nodes"]:
            key = slugify(row["id"])
            if key in nodes:
                raise ValueError(f"Duplicate perk anchor {key}")
            parent = slugify(row["requires"]) if "requires" in row else previous
            nodes[key] = Step(key, row["name"], row["level"], branch["name"], parent, lane,
                              levels.index(row["level"]), row["text"], row.get("needs", ""), row.get("how", ""))
            previous = key
    return nodes


def wires(nodes: dict[str, Step], columns: int, lanes: int, vertical: bool) -> str:
    """Cell centres are odd coordinates. Route branch changes along the space between columns."""
    width, height = (lanes, columns) if vertical else (columns, lanes)
    shape = "down" if vertical else "across"
    paths = []
    for step in nodes.values():
        x, y = 2 * step.column + 1, 2 * step.lane + 1
        parent = nodes[step.requires] if step.requires else None
        px, py = (2 * parent.column + 1, 2 * parent.lane + 1) if parent else (0, y)
        route = f"M{py} {px}V{x - 1}H{y}V{x}" if vertical else f"M{px} {py}H{x - 1}V{y}H{x}"
        paths.append(f'<path data-to="{step.key}" d="{route}"/>')
    return (f'<svg class="perk-wires {shape}" viewBox="0 0 {width * 2} {height * 2}" '
            f'preserveAspectRatio="none" aria-hidden="true" focusable="false">{"".join(paths)}</svg>')


def description(node: Step) -> str:
    """Show the full instruction once when it includes the shorter tooltip."""
    effect, how = node.effect, node.how or ""
    passive = how.startswith("Works by itself: ")
    instruction = how.removeprefix("Works by itself: ")

    def words(text: str) -> Counter[str]:
        return Counter(re.findall(r"[\w'+-]+", text.casefold()))

    # Passive descriptions often add a location or move the trigger to the front.
    if instruction and (effect.rstrip(".").casefold() in instruction.casefold()
                        or passive and words(effect) <= words(instruction)):
        effect, instruction = instruction, ""
    label = "<b>Passive</b> · " if passive else ""
    body = f'<p class="perk-effect">{label}{esc(effect)}</p>'
    if node.needs:
        body += f'<p><b>Needs</b> · {esc(node.needs)}</p>'
    if instruction:
        body += f"<p>{esc(instruction)}</p>"
    return body


def tree(data: dict, xp: dict[int, int]) -> str:
    branches = data["branches"]
    levels = sorted(xp)
    nodes = steps(branches, levels)
    cols, lanes = len(levels), len(branches)
    if not nodes:
        return ""
    labels = "".join(f'<span>{esc(b["name"])}</span>' for b in branches)
    ticks = "".join(f'<span><span class="level-word">Level </span>{level}</span>' for level in levels)
    artwork = {slugify(n["id"]): mark(f'perk/{data["skill"]}/{n["id"]}') for b in branches for n in b["nodes"]}
    tiles, details = [], []
    for node in nodes.values():
        key, name, branch = node.key, esc(node.name), esc(node.branch)
        requires = ""
        if node.requires:
            parent = nodes[node.requires]
            requires = f'<span class="perk-required">Requires <a href="#perk-{parent.key}">{esc(parent.name)}</a></span>'
        cap = " cap" if node.level >= 90 else ""
        tiles.append(f'<a class="perk-node{cap}" href="#perk-{key}" data-key="{key}" data-parent="{node.requires}" '
                     f'data-lane="{node.lane}" data-column="{node.column}" data-level="{node.level}" '
                     f'style="--lane:{node.lane + 1};--col:{node.column + 1}" aria-controls="perk-{key}" '
                     f'aria-label="{name}, {branch}, level {node.level}">'
                     f'<span class="perk-art">{artwork[key]}</span><span class="perk-name">{name}</span></a>')
        details.append(f'<article class="perk-info" aria-label="{name}">'
                       f'<div class="perk-heading">{artwork[key]}<div id="perk-{key}"><strong>{name}</strong>'
                       f'<div class="perk-meta"><span>{branch}</span><span>Level {node.level}</span>'
                       f'<span>{xp[node.level]:,} XP</span>{requires}</div></div></div>'
                       f'{description(node)}'
                       '<a class="perk-back" href="#perk-tree">↑ Perks by Level</a></article>')
    single = " single" if lanes == 1 else ""
    return (f'<div class="perk-tree{single}" id="perk-tree" style="--cols:{cols};--lanes:{lanes}">'
            '<nav class="perk-graph" aria-label="Perk Prerequisites">'
            '<span class="perk-corner" aria-hidden="true">Level</span>'
            f'<div class="perk-levels">{ticks}</div><div class="perk-lanes">{labels}</div>'
            f'<div class="perk-plot">{wires(nodes, cols, lanes, False)}{wires(nodes, cols, lanes, True)}'
            f'{"".join(tiles)}</div></nav><div class="perk-reader" aria-live="polite">'
            '<button class="perk-close" type="button" aria-label="Close Perk Details" hidden>×</button>'
            f'{"".join(details)}</div></div>')
