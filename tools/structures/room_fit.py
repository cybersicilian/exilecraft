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

Structures that spawn in the world are fitted the same way from ``tools/structures/room_fits/world/<family>.json``,
keyed by template id (``ns:path``) instead of blueprint id, with no ``file`` in an edit (a world piece is one
template). The first apply copies the mod jar's template into the exile-world data pack, as an override, unless the
pack already ships one; the override is what spawns, and the jar is never touched.

    python3 -I tools/structures/room_fit.py apply world/FAMILY --mods pack-run/client/mods [--only NS:PATH]
    python3 -I tools/structures/room_fit.py check world/FAMILY --mods pack-run/client/mods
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


OVERRIDE_TO = ROOT / "datapacks/exile-world/data"


INDEX: dict = {}  # tid -> path, from a room_census --json report (--index), so a fit need not open every jar


def world_path(tid: str, mods: str) -> tuple[str, str]:
    """(the file that spawns for template ``tid``, the file an apply writes): the pack's override, or the jar's."""
    ns, rel = tid.split(":", 1)
    have = room_census.override_of(ns, rel)
    if have:
        return have, have
    if tid in INDEX and "!" in INDEX[tid]:
        return INDEX[tid], str(OVERRIDE_TO / ns / "structure" / f"{rel}.nbt")
    for t, src in room_census.jar_templates(mods):
        if t == tid:
            return src, str(OVERRIDE_TO / ns / "structure" / f"{rel}.nbt")
    raise SystemExit(f"no template {tid} in {mods}")


def world(mode: str, family: str, fits: dict, mods: str, only: str | None) -> int:
    bad = 0
    for tid, fit in fits.items():
        if tid.startswith("_") or (only and tid != only):
            continue
        src, dest = world_path(tid, mods)
        if mode == "apply":
            if src != dest:
                Path(dest).parent.mkdir(parents=True, exist_ok=True)
                Path(dest).write_bytes(room_census.raw(src))
            t = Template.load(dest)
            for e in fit.get("edits", []):
                if e.get("clear"):
                    t.clear(tuple(e["pos"]))
                else:
                    t.set_block(tuple(e["pos"]), e["block"], e.get("props") or None)
            t.save(dest)
            src = dest
        rooms = room_census.judge(src)
        room_census.show(src, rooms, tid)
        got = {r["type"] for r in rooms}
        for where, want in fit.get("want", {}).items():
            if want not in got:
                print(f"  ! wanted a {want} ({where}); reads as {sorted(got)}")
                bad += 1
                break
    return bad


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("mode", choices=("apply", "check"))
    ap.add_argument("style")
    ap.add_argument("--only")
    ap.add_argument("--mods", default=str(ROOT / "pack-run/client/mods"), help="where world templates' jars are")
    ap.add_argument("--index", help="a room_census.py --jars --json report: where each world template is")
    a = ap.parse_args()
    if a.index:
        INDEX.update({k: v["path"] for k, v in json.load(open(a.index)).items()})
    fits = json.load(open(FITS / f"{a.style}.json"))
    if a.style.startswith("world/"):
        bad = world(a.mode, a.style, fits, a.mods, a.only)
        print(f"{bad} template(s) still off")
        sys.exit(1 if bad else 0)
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
