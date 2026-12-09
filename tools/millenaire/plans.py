"""Millénaire building plans and village types into our blueprints and town layouts (#2508).

A Millénaire building is a plan set: variants, each a list of levels, each level a structure template that holds only
what that level changes (air where something comes out, nothing where the block stays). We keep each level as a stage
of the same name: `data/<ns>/structure/blueprints/<style>/<building>/<variant>_<stage>.nbt` with our blocks, and its
markers lifted out into the blueprint JSON as points (work spot, stall, store, door...). Library for convert.py; no
third-party packages.
"""
from __future__ import annotations

import json
import re
import sys
from collections import Counter
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "structures"))
import nbt_write  # noqa: E402
import templates  # noqa: E402

Props = dict[str, str]
LEVEL_FILE = re.compile(r"^(?P<id>.+)_(?P<variant>[a-z])_(?P<level>\d+)\.nbt$")


@dataclass
class Report:
    """What a conversion left out or could not map, for the run's summary."""
    unmapped: Counter = field(default_factory=Counter)
    missing_stages: list[str] = field(default_factory=list)
    skipped: Counter = field(default_factory=Counter)
    #: Blocks placed whose ledger row cuts, hides or merges them, and blocks no ledger row covers (counts).
    gone: Counter = field(default_factory=Counter)
    unledgered: Counter = field(default_factory=Counter)
    #: Stages by the act their blocks need, per style: {style: {act: stages}}.
    stage_acts: dict = field(default_factory=dict)
    #: Blocks at Act 2 or later and how many stages hold them, so a late block in a town plan is easy to find.
    late: Counter = field(default_factory=Counter)
    blueprints: int = 0
    stages: int = 0
    layouts: int = 0


class BlockMap:
    """block_map.json: a Millénaire block and its properties to ours, and markers to points."""

    def __init__(self, data: dict):
        self.blocks: dict = data["blocks"]
        self.mock: dict = data["mock"]
        self.points: dict = {k: v for k, v in data.get("points", {}).items() if not k.startswith("_")}

    def convert(self, name: str, props: Props) -> tuple[str | None, Props, str | None]:
        """(our block or None, its properties, a point kind or None) for one plan block."""
        if name in self.mock:
            rule = self.mock[name]
            value = props.get(rule["property"], "")
            entry = rule["entries"].get(value, rule["entries"].get("*", {}))
            block = entry.get("block")
            point = entry.get("point")
            kept = {k: props[k] for k in entry.get("keep", []) if k in props}
            kept.update(entry.get("set", {}))
            if point:
                point = point.replace("{value}", value)
                point = self.points.get(point, point)
            return (block.replace("{value}", value) if block else None), kept, point
        if name in self.blocks:
            rule = self.blocks[name]
            if "keep" in rule:
                out = {k: props[k] for k in rule["keep"] if k in props}
            else:
                out = dict(props) if rule.get("props", True) else {}
            out.update(rule.get("set", {}))
            return rule["to"], out, None
        if name.startswith("minecraft:"):
            return name, dict(props), None
        return None, {}, None


def _level_files(folder: Path, building: str) -> dict[tuple[str, int], Path]:
    out = {}
    for f in folder.glob(f"{building}_*.nbt"):
        m = LEVEL_FILE.match(f.name)
        if m and m.group("id") == building:
            out[(m.group("variant"), int(m.group("level")))] = f
    return out


def _trades(residents: list[str], rules: list[dict]) -> list[str]:
    out = []
    for r in residents:
        for rule in rules:
            if rule["has"] in r:
                if rule["trade"] and rule["trade"] not in out:
                    out.append(rule["trade"])
                break
    return out


def _district(category: str, trades: list[str], table: dict) -> str:
    by = table["by_category"]
    if by.get(category):
        return by[category]
    return table["with_trade"] if trades else table["default"]


def convert_stage(nbt: Path, blocks: BlockMap, report: Report) -> tuple[tuple[int, int, int], list, list[dict], int]:
    """A level's template as (size, our blocks, points, beds)."""
    root = templates.read_nbt(nbt.read_bytes())
    size = tuple(root.get("size") or (0, 0, 0))
    placed, points, beds = [], [], 0
    for x, y, z, name, props in templates.blocks_of(root):
        ours, ours_props, point = blocks.convert(name, props)
        if point:
            p = {"kind": point, "pos": [x, y, z]}
            if "facing" in props:
                p["facing"] = props["facing"]
            points.append(p)
        if ours is None:
            if point is None and not name.startswith("millenaire:mock_"):
                report.unmapped[name] += 1
            continue
        placed.append(((x, y, z), ours, ours_props))
    placed = whole_beds(placed)
    beds = sum(1 for _, n, p in placed if n.endswith("_bed") and p.get("part") == "foot")
    return size, placed, points, beds


FACING = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}


def whole_beds(placed: list) -> list:
    """Plans often hold one half of a bed (Millénaire's bed code adds the other); we write both halves, the head one
    step along the bed's facing from its foot."""
    at = {pos: (n, p) for pos, n, p in placed}
    out = list(placed)
    for (x, y, z), n, p in placed:
        if not n.endswith("_bed") or p.get("facing") not in FACING:
            continue
        dx, dy, dz = FACING[p["facing"]]
        sign = 1 if p.get("part") == "foot" else -1
        other = (x + sign * dx, y, z + sign * dz)
        if other not in at and min(other) >= 0:
            half = dict(p, part="head" if sign == 1 else "foot")
            at[other] = (n, half)
            out.append((other, n, half))
    return out


def work_spot(points: list[dict], pos: list[int] | None) -> list[dict]:
    """A stage's points with its work spot re-marked at `pos` (trades.json `work_spots`, #2754): the first `work` point
    moves there, or one is put first when the stage has none. A spot his marker boxes in leaves no room for the trade's
    fitting (role/growth/Fittings: a station and two crates by the spot), so we mark one on open floor."""
    if pos is None:
        return points
    out = [dict(p) for p in points]
    for p in out:
        if p["kind"] == "work":
            p["pos"] = list(pos)
            return out
    return [{"kind": "work", "pos": list(pos)}] + out


def stage_act(placed: list, acts, report: Report) -> int:
    """The act a stage's blocks need: the latest ledger act among them (an id no row covers counts as Act 0 and is
    reported, as is one the ledger cuts, hides or merges)."""
    latest = 0
    for name in {n for _, n, _ in placed if n != "minecraft:air"}:
        act = acts.act(name)
        if act is None:
            report.unledgered[name] += 1
        if acts.gone(name):
            report.gone[name] += 1
        if act is not None and act >= 2:
            report.late[name] += 1
        latest = max(latest, act or 0)
    return latest


def _list(d: dict, key: str) -> list:
    v = d.get(key) or []
    return list(v) if isinstance(v, list) else [v]


def convert_building(path: Path, style: str, ns: str, out: Path, blocks: BlockMap, trades: dict,
                     report: Report, acts=None) -> dict | None:
    """One building JSON and its level templates; returns our blueprint, or None when skipped. With `acts` (an
    acts.Acts), each stage also carries the act its blocks need."""
    src = json.loads(path.read_text(encoding="utf-8"))
    category = src.get("category", "")
    if category in trades["skip_categories"]:
        report.skipped[category] += 1
        return None
    building = src["building_id"]
    residents = _list(src, "male") + _list(src, "female")
    jobs = _trades(residents, trades["trades"])
    files = _level_files(path.parent, building)
    variants = []
    for v in src.get("variants", []):
        name = v["variant"]
        stages = []
        for lv in v.get("levels", []):
            n = int(lv["level"])
            nbt = files.get((name, n))
            if nbt is None:
                report.missing_stages.append(f"{style}/{building}/{name}_{n}")
                break  # a stage past a missing one could never be reached
            size, placed, points, beds = convert_stage(nbt, blocks, report)
            points = work_spot(points, trades.get("work_spots", {}).get(f"{style}/{building}/{name}_{n}"))
            rel = f"blueprints/{style}/{building}/{name}_{n}"
            nbt_write.write_template(out / "data" / ns / "structure" / f"{rel}.nbt", size, placed)
            stage = {"stage": n}
            if acts is not None:
                stage["act"] = stage_act(placed, acts, report)
                by = report.stage_acts.setdefault(style, {})
                by[stage["act"]] = by.get(stage["act"], 0) + 1
            stages.append(stage | {
                "structure": f"{ns}:{rel}", "size": list(size),
                "priority": int(lv.get("priority", 1)), "move_in": int(lv.get("priority_move_in", 0)),
                "ground": int(lv.get("ground_level", v.get("ground_level", 0))), "beds": beds,
                "tags": _list(lv, "tags"), "clear_tags": _list(lv, "clear_tags"),
                "required_tags": _list(lv, "required_tags"),
                "forbidden_village_tags": _list(lv, "forbidden_tags_in_village"),
                "required_village_tags": _list(lv, "required_village_tags"), "points": points,
            })
            report.stages += 1
        if stages:
            variants.append({"variant": name, "orientation": int(v.get("building_orientation", 0)),
                             "tags": _list(v, "tags"), "stages": stages})
    if not variants:
        return None
    report.blueprints += 1
    bp = {"style": style, "id": building, "category": category, "district": _district(category, jobs, trades["districts"]),
          "max_count": int(src.get("max_count", 1 if src.get("is_town_hall") else 0)), "trades": jobs,
          "residents": len(residents), "town_hall": bool(src.get("is_town_hall", False)),
          "tags": _list(src, "tags"), "variants": variants}
    if src.get("is_sub_building"):
        bp["sub_of"] = (src.get("parent_building") or {}).get("id")
    return bp


#: Millénaire biome tags with no counterpart in the pack, as the tag or biome id that does exist (#2569): his own
#: `millenaire:` tags, and `c:is_dark_forest`, which NeoForge 1.21.1 does not define. Anything else passes through.
BIOME_TAGS = {
    "#millenaire:is_temperate_forest": "#c:is_forest",
    "#millenaire:is_cherry_grove": "minecraft:cherry_grove",
    "#millenaire:is_meadow": "minecraft:meadow",
    "#c:is_dark_forest": "minecraft:dark_forest",
}


def biome_tags(src: list) -> list[str]:
    """A layout's biome tags with BIOME_TAGS applied, in order, without repeats."""
    return list(dict.fromkeys(BIOME_TAGS.get(t, t) for t in src))


def convert_layout(path: Path, style: str, ns: str, known: set[str], tiers: dict, peoples: list[str],
                   report: Report) -> dict | None:
    """One village type: its slots in order, each a blueprint of ours and its growth tier."""
    src = json.loads(path.read_text(encoding="utf-8"))
    if src.get("lone_building") or src.get("special_type") or src.get("player_controlled"):
        report.skipped["village:" + path.stem] += 1
        return None
    slots = []
    for s in src.get("layout", []):
        building = s["plan"].split("/")[-1]
        tier = tiers.get(s.get("role", "extra"))
        if building in known and tier:
            slot = {"blueprint": f"{ns}:{style}/{building}", "tier": tier}
            if "priority" in s:
                slot["priority"] = int(s["priority"])
            slots.append(slot)
    if not slots:
        return None
    report.layouts += 1
    return {"style": style, "weight": int(src.get("weight", 1)), "peoples": peoples,
            "biome_tags": biome_tags(_list(src, "biome_tags")), "never": _list(src, "never"),
            "max_constructions": int(src.get("max_simultaneous_constructions", 1)), "slots": slots}
