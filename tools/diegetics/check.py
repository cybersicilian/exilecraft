#!/usr/bin/env python3
"""Checks the diegetics kits: every id a kit gives or places is known to the pack and not cut, merged or hidden;
the process registry and Ponder examples avoid retired items and blocks;
every diegetic process (a hint with "tooltip": true) has its own kit in processes.json or is listed there as a
situation; and the process kits are up to date with processes.json (gen_processes.py).

Uses the progression ledger through tools/advancements/ids.py. Creative test sources (ALLOWED) may be hidden. Run from
anywhere; exits non-zero on a problem.
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "advancements"))
sys.path.insert(0, os.path.join(ROOT, "tools", "diegetics"))
from ids import Ids  # noqa: E402
import gen_processes  # noqa: E402
import gen_ponder  # noqa: E402

KITS = os.path.join(ROOT, "tools", "diegetics", "pack", "data", "diegetics", "function")
BAD = {"cut", "merge", "hide"}
# A process kit may place a hidden block: some processes are worked only on blocks that stand in structures.
PROCESS_KITS = os.path.join(KITS, "process")
PROCESS_BAD = {"cut", "merge"}
ALLOWED = {"manifold:producer", "createaddition:creative_energy"}  # creative test sources
ID = re.compile(r"(?:give @s|setblock \S+ \S+ \S+|fill(?: \S+){6}) ([a-z0-9_]+:[a-z0-9_/]+)")
MOB = re.compile(r"^\$?summon ([a-z0-9_]+:[a-z0-9_/]+)")
HINTS = os.path.join(ROOT, "mods", "*", "src", "main", "resources", "data", "*", "exile", "hints", "*.json")


def cards():
    """Every diegetic process's hint id: a hint with "tooltip": true."""
    found = set()
    for path in glob.glob(HINTS):
        ns = path.split(os.sep + "data" + os.sep)[1].split(os.sep)[0]
        for k, v in json.load(open(path)).items():
            if not k.startswith("_") and isinstance(v, dict) and v.get("tooltip"):
                found.add(k if ":" in k else f"{ns}:{k}")
    return found


def coverage():
    """A card with no process kit and no situation line; a kit or situation for no card; two kits on one key."""
    data, problems = gen_processes.load(), []
    kits, situations = gen_processes.processes(data), data.get("_situations", {})
    hints = cards()
    for hint in sorted(hints):
        if hint not in kits and hint not in situations:
            problems.append(f"processes.json: no kit for {hint} (or a _situations line saying why none)")
    for hint in sorted(set(kits) | set(situations)):
        if hint not in hints:
            problems.append(f"processes.json: {hint} is no diegetic process (no hint with \"tooltip\": true)")
    for hint in sorted(kits.keys() & situations.keys()):
        problems.append(f"processes.json: {hint} has both a kit and a situation")
    keys = {}
    for hint in kits:
        keys.setdefault(gen_processes.key(hint), []).append(hint)
    problems += [f"processes.json: {' and '.join(v)} share the kit name {k}" for k, v in keys.items() if len(v) > 1]
    problems += [f"stale: process/{p} (run tools/diegetics/gen_processes.py)" for p in gen_processes.stale(data)]
    return problems


def teaching_items(scene):
    """The physical things demonstrated. Block states can stand in a room without being inventory items."""
    yield from scene.get("components", [])
    yield from scene.get("ground", [])
    for beat in scene["beats"]:
        if beat.get("item"):
            yield beat["item"]
        for name in ("show", "set", "drop"):
            for entry in beat.get(name, []):
                yield entry["id"].split("[")[0]


def teaching(known):
    """Retired stations or tools in a card can mislead even if its test kit is correct."""
    where = {}
    for path in gen_ponder.SCENE_FILES:
        for key, scene in json.loads(path.read_text())["scenes"].items():
            where[f"{path.name}/{key}"] = set(teaching_items(scene))
    for path in sorted(gen_ponder.PROCESSES.glob("*.json")):
        for key, process in json.loads(path.read_text())["processes"].items():
            where[f"{path.name}/{key}"] = {value for field in ("blocks", "icons", "in", "out")
                                           for value in process.get(field, [])
                                           if not value.startswith("#") and "*" not in value}
    rows = {item: known.look("item", item) for item in sorted(set().union(*where.values()))}
    problems = []
    for key, items in where.items():
        for item in sorted(items):
            row = rows[item]
            if row is None:
                problems.append(f"{key}: unknown {item}")
            elif row.change == "cut":
                problems.append(f"{key}: retired {item} ({row.where})")
    return problems


def main():
    known, problems = Ids.load(), coverage()
    problems.extend(teaching(known))
    for path in sorted(glob.glob(os.path.join(KITS, "**", "*.mcfunction"), recursive=True)):
        for n, line in enumerate(open(path), 1):
            for kind, ident in [("item", i) for i in ID.findall(line)] + [("mob", i) for i in MOB.findall(line)]:
                row = known.look(kind, ident)
                where = f"{os.path.relpath(path, KITS)}:{n}"
                if row is None:
                    problems.append(f"{where}: unknown {ident}")
                elif row.change in (PROCESS_BAD if path.startswith(PROCESS_KITS) else BAD) and ident not in ALLOWED:
                    problems.append(f"{where}: {ident} is {row.change} ({row.where})")
    print("\n".join(problems) or "diegetics kits, process records and Ponder examples use supported stock")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
