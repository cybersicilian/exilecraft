#!/usr/bin/env python3
"""Converts Millénaire cultures into our data (#2508, design #2495): building plans into Exile Command blueprints with
their upgrade levels kept as stages, village types into town layouts for the growth queue (`role/growth/TownGrowth`),
and namelists into training text for Exile Core's name engine.

Kinniken's permission covers adapting his work; his files are never committed. The source is a path you pass (an
unpacked Millénaire jar's `millenaire/` folder, or one `cultures/<name>` folder in it), and the output goes to
`build/millenaire/` by default, which git ignores. Point `--out` at a data pack to try it in game; nothing converted
from his plans or lists belongs in the repository until Ian says so.

    python3 -I tools/millenaire/convert.py SRC [--out build/millenaire] [--ns exile_command]
        [--culture norman --culture byzantines ...] [--peoples norman=settler ...]

Writes, under OUT:
  data/<ns>/command_blueprints/<style>/<building>.json    a blueprint: variants, stages, points, trades, district
  data/<ns>/structure/blueprints/<style>/<building>/<v>_<n>.nbt  each stage's blocks, ours (block_map.json)
  data/<ns>/command_town_layouts/<style>/<village>.json   slots in order with their tiers (trades.json)
  data/exile_core/exile/naming/cultures/<style>.json            a name-engine culture (Markov, novel)
  names/<style>/<corpus>.txt                                    the training text, one word a line
  report.json                                                   what was skipped or could not be mapped

`--peoples STYLE=CULTURE` says which Peoples culture's towns raise that style's buildings (a layout with none serves
any town that has no layout of its own culture). The Millénaire culture names never reach players.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import names  # noqa: E402
import plans  # noqa: E402

REPO = HERE.parent.parent


def cultures_in(src: Path) -> list[Path]:
    """The culture folders under SRC: SRC itself when it is one, else SRC/cultures/* (or SRC/*)."""
    if (src / "culture.json").exists():
        return [src]
    root = src / "cultures" if (src / "cultures").is_dir() else src
    return sorted(p for p in root.iterdir() if (p / "culture.json").exists())


def _write(path: Path, data: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")


def convert_culture(folder: Path, out: Path, ns: str, blocks: plans.BlockMap, trades: dict, peoples: list[str],
                    report: plans.Report) -> None:
    style = folder.name
    known: set[str] = set()
    for path in sorted((folder / "buildings").glob("*/*.json")):
        bp = plans.convert_building(path, style, ns, out, blocks, trades, report)
        if bp is not None:
            known.add(bp["id"])
            _write(out / "data" / ns / "command_blueprints" / style / f"{bp['id']}.json", bp)
    for path in sorted((folder / "villages").glob("*.json")):
        layout = plans.convert_layout(path, style, ns, known, trades["tiers"], peoples, report)
        if layout is not None:
            _write(out / "data" / ns / "command_town_layouts" / style / f"{path.stem}.json", layout)
    corpora = names.read_corpora(folder / "namelists")
    for corpus, ws in corpora.items():
        target = out / "names" / style / f"{corpus}.txt"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text("\n".join(ws) + "\n", encoding="utf-8")
    culture = names.culture(style, corpora)
    if culture is not None:
        _write(out / "data" / "exile_core" / "exile" / "naming" / "cultures" / f"{style}.json", culture)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("src", type=Path, help="Millénaire's unpacked millenaire/ folder, or one culture folder")
    ap.add_argument("--out", type=Path, default=REPO / "build" / "millenaire")
    ap.add_argument("--ns", default="exile_command")
    ap.add_argument("--culture", action="append", default=[], help="convert only these (repeatable)")
    ap.add_argument("--peoples", action="append", default=[], help="STYLE=CULTURE, repeatable")
    ap.add_argument("--block-map", type=Path, default=HERE / "block_map.json")
    ap.add_argument("--trades", type=Path, default=HERE / "trades.json")
    args = ap.parse_args(argv)

    blocks = plans.BlockMap(json.loads(args.block_map.read_text(encoding="utf-8")))
    trades = json.loads(args.trades.read_text(encoding="utf-8"))
    to_peoples: dict[str, list[str]] = {}
    for pair in args.peoples:
        style, _, culture = pair.partition("=")
        to_peoples.setdefault(style, []).append(culture)
    folders = [f for f in cultures_in(args.src) if not args.culture or f.name in args.culture]
    if not folders:
        print(f"no culture folders under {args.src}", file=sys.stderr)
        return 1
    report = plans.Report()
    for folder in folders:
        convert_culture(folder, args.out, args.ns, blocks, trades, to_peoples.get(folder.name, []), report)
    summary = {"cultures": [f.name for f in folders], "blueprints": report.blueprints, "stages": report.stages,
               "layouts": report.layouts, "skipped": dict(report.skipped), "missing_stages": report.missing_stages,
               "unmapped_blocks": dict(report.unmapped.most_common())}
    _write(args.out / "report.json", summary)
    print(f"{report.blueprints} blueprints, {report.stages} stages, {report.layouts} layouts from "
          f"{len(folders)} cultures -> {args.out}")
    if report.unmapped:
        print(f"{len(report.unmapped)} block kinds unmapped (left out; see report.json)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
