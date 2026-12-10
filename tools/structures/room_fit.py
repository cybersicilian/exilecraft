"""Fit Command blueprints' rooms to the room they should be (docs/rooms.md, #3198): edits written as data, applied
losslessly with nbt_patch.py, then the building judged again with room_census.py.

A fit file is ``tools/structures/room_fits/<style>.json``:

    {"<blueprint id>": {"want": {"<room bounds or label>": "<room type>", ...},
                        "why": "one line: what the building is and why these rooms",
                        "edits": [{"file": "a_3", "pos": [x, y, z], "block": "ns:id", "props": {"facing": "north"}},
                                  {"file": "a_3", "pos": [x, y, z], "clear": true}, ...]}}

``file`` is the stage file in the blueprint's folder (``datapacks/exile-world/data/exile_command/structure/blueprints/
<style>/<id>/<file>.nbt``). Put a fixture in the stage that builds its room, so the room reads right from the stage
it stands. ``clear`` places air. Blocks keep their neighbours, loot and entities: only the cells named change.

    python3 -I tools/structures/room_fit.py apply STYLE [--only ID]   # write every edit, then judge each fitted building
    python3 -I tools/structures/room_fit.py check STYLE [--only ID]   # judge only: does each wanted room read as wanted
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from nbt_patch import Template  # noqa: E402
import room_census  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
FITS = ROOT / "tools/structures/room_fits"
TEMPLATES = ROOT / "datapacks/exile-world/data/exile_command/structure/blueprints"


def apply(style: str, fit: dict) -> None:
    by_file: dict[str, list] = {}
    for e in fit.get("edits", []):
        by_file.setdefault(e["file"], []).append(e)
    for stem, edits in by_file.items():
        path = TEMPLATES / style / fit["_id"] / f"{stem}.nbt"
        t = Template.load(path)
        for e in edits:
            if e.get("clear"):
                t.clear(tuple(e["pos"]))
            else:
                t.set_block(tuple(e["pos"]), e["block"], e.get("props") or None)
        t.save(path)


def check(style: str, bid: str, fit: dict) -> bool:
    ok = True
    for bp, stage, paths in room_census.blueprint_paths(style, bid):
        last = max(s["stage"] for v in bp["variants"] for s in v["stages"])
        if stage["stage"] != last:
            continue
        rooms = room_census.judge(*paths)
        room_census.show(paths[-1], rooms, f"{bid} {Path(paths[-1]).name}")
        got = {r["type"] for r in rooms}
        for where, want in fit.get("want", {}).items():
            if want not in got:
                print(f"  ! wanted a {want} ({where}); reads as {sorted(got)}")
                ok = False
    return ok


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("mode", choices=("apply", "check"))
    ap.add_argument("style")
    ap.add_argument("--only")
    a = ap.parse_args()
    fits = json.load(open(FITS / f"{a.style}.json"))
    bad = 0
    for bid, fit in fits.items():
        if bid.startswith("_") or (a.only and bid != a.only):
            continue
        fit["_id"] = bid
        if a.mode == "apply":
            apply(a.style, fit)
        bad += not check(a.style, bid, fit)
    print(f"{bad} building(s) still off")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
