#!/usr/bin/env python3
"""Check every boss's drop manifest: fixed slots, each filled with a real id or held open under an issue (#2518).

    python3 tools/textures/boss_drops.py [--only BOSS ...]
    python3 tools/textures/boss_checks.py --drops        (the same check, run with the model checks by default)

The manifest is the boss's own row in the progression ledger (`docs/progression/ledger/bosses.csv`, a `mob:` row),
in its `slot` column, so there is no second table:

    trophy=todo #2984; painting=todo #1484; disc=todo #1484; dye=todo #1539; material=exile_frontier:bellbronze_ingot; artefact=todo #2510

Every boss has the six slots, each once: its trophy (part or wall trophy, #543), painting and disc (#1484), signature
dye (the dye's source item, or `exile_core:wearable_dye` for a dye the boss drops as the vial itself, #1539), material (its row in `material-roles.md`) and Artefact (the found Artefacts of its
act, #2486, #2510). A slot holds an item id, or `todo #N` naming the open issue that will make the item; only the
Artefact slot may be `none` (a boss no act's found pool names). A trophy part is a Tinkers part of the boss's own
trophy material, written `part@material` (`tconstruct:hammer_head@exile_tinkers:tolling_bell`, #2984): the part is
the id checked, and the loot table must drop that part in that material (`exile_tinkers:random_part`).

A problem (exit 1):
- a boss with a plan in `docs/bosses/` (not marked Superseded) and no manifest row, or a slot missing, repeated,
  unknown or malformed;
- an id the ledger and our mods don't know (`tools/advancements/ids.py`), or one the ledger cuts, merges or hides;
- a dye that isn't the source `docs/progression/dyes.json` gives this boss, or a todo dye where dyes.json has one;
- `artefact=none` for a boss an act's found pool names (`docs/progression/artefacts.json`, `find`);
- a loot table (`exile_frontier:entities/<boss>`, with the tables our loot modifiers add to it or to the boss's table) that
  doesn't drop the material or trophy id its manifest names.
A todo slot is listed as `todo`, and so is a built loot table still waiting on a todo material or trophy.
"""
from __future__ import annotations

import argparse
import csv
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools", "advancements"))
from ids import Ids  # noqa: E402  (the ledger's ids, and our mods' own)

LEDGER = os.path.join(ROOT, "docs", "progression", "ledger", "bosses.csv")
PLANS = os.path.join(ROOT, "docs", "bosses")
DYES = os.path.join(ROOT, "docs", "progression", "dyes.json")
ARTEFACTS = os.path.join(ROOT, "docs", "progression", "artefacts.json")
LOOT = os.path.join(ROOT, "mods", "exile-frontier", "src", "main", "resources", "data", "exile_frontier", "loot_table")

SLOTS = ("trophy", "painting", "disc", "dye", "material", "artefact")
MAY_BE_NONE = {"artefact"}
IN_LOOT = ("material", "trophy")  # what a built loot table must drop once the manifest names it
# A plan whose bosses aren't named by its file (one plan, several bosses). Others: 26-selenarch.md -> selenarch.
PLAN_BOSSES = {"21-echoes": ["echo_fall", "echo_chord", "echo_voice"],
               "aether-side-bosses": ["slider", "valkyrie_queen", "sun_spirit"],
               "31-mother": ["vulnerable_remains_dummy"]}  # Vampirism's Mother: the creature her bar and fight read by
# A boss whose loot table is not named for it: entities/<file>.json.
LOOT_FILE = {"wither": "the_wither"}
ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9/._-]+(@[a-z0-9_.-]+:[a-z0-9/._-]+)?")
TODO = re.compile(r"todo #(\d+)")
GONE = {"cut", "merge", "hide"}


def plans() -> list[tuple[str, list[str]]]:
    """(plan, the bosses it plans) for every boss plan in docs/bosses/ that a later plan hasn't superseded."""
    out = []
    for name in sorted(os.listdir(PLANS)):
        stem = name[:-3]
        if not name.endswith(".md") or not (re.match(r"\d\d-", stem) or stem in PLAN_BOSSES):
            continue
        with open(os.path.join(PLANS, name), encoding="utf-8") as f:
            head = "".join(f.readline() for _ in range(8))
        if "**Superseded" in head:
            continue
        out.append((stem, PLAN_BOSSES.get(stem, [stem[3:].replace("-", "_")])))
    return out


def manifests() -> dict[str, dict[str, str]]:
    """Boss (the path of its mob id) to its ledger row, for every bosses.csv mob row with a slot cell."""
    out = {}
    with open(LEDGER, newline="", encoding="utf-8") as f:
        for n, row in enumerate(csv.DictReader(f), start=2):
            if row["item"].startswith("mob:") and (row.get("slot") or "").strip():
                out[row["item"].rsplit(":", 1)[1]] = {**row, "_line": str(n)}
    return out


def parse(cell: str) -> tuple[dict[str, str], list[str]]:
    """The slots of a manifest cell, and what is wrong with its shape."""
    slots: dict[str, str] = {}
    bad = []
    for part in (p.strip() for p in cell.split(";")):
        key, eq, value = part.partition("=")
        key, value = key.strip(), value.strip()
        if not eq or key not in SLOTS:
            bad.append(f"'{part}' is not one of the slots ({', '.join(SLOTS)})")
        elif key in slots:
            bad.append(f"{key} twice")
        elif not (ID.fullmatch(value) or TODO.fullmatch(value) or value == "none" and key in MAY_BE_NONE):
            bad.append(f"{key}={value}: an item id or 'todo #N'" + (" or 'none'" if key in MAY_BE_NONE else ""))
        else:
            slots[key] = value
    bad += [f"no {s} slot" for s in SLOTS if s not in slots and not any(b.startswith(f"{s}=") for b in bad)]
    return slots, bad


def added_tables(table_id: str) -> list[str]:
    """The loot tables our mods' loot modifiers add to `table_id` (neoforge:add_table on its loot_table_id), as paths."""
    out = []
    for mod in sorted(os.listdir(os.path.join(ROOT, "mods"))):
        data = os.path.join(ROOT, "mods", mod, "src", "main", "resources", "data")
        if not os.path.isdir(data):
            continue
        for ns in os.listdir(data):
            folder = os.path.join(data, ns, "loot_modifiers")
            if not os.path.isdir(folder):
                continue
            for name in os.listdir(folder):
                if not name.endswith(".json"):
                    continue
                with open(os.path.join(folder, name), encoding="utf-8") as f:
                    glm = json.load(f)
                if glm.get("type") != "neoforge:add_table" or not isinstance(glm.get("table"), str):
                    continue
                if any(c.get("loot_table_id") == table_id for c in glm.get("conditions", []) if isinstance(c, dict)):
                    tns, tpath = glm["table"].split(":", 1)
                    out.append(os.path.join(ROOT, "mods", mod, "src", "main", "resources", "data", tns, "loot_table",
                                            tpath + ".json"))
    return out


def loot_items(table: str, seen: set[str] | None = None, path: str | None = None) -> set[str] | None:
    """Every item an exile_frontier loot table can drop, through the tables it rolls (None: no such table). `path`
    reads another mod's table file instead."""
    path = path or os.path.join(LOOT, table + ".json")
    if not os.path.exists(path):
        return None
    seen = set() if seen is None else seen
    if table in seen:
        return set()
    seen.add(table)
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    out: set[str] = set()

    def walk(node):
        if isinstance(node, dict):
            kind = node.get("type")
            if kind == "minecraft:item" and isinstance(node.get("name"), str):
                out.add(node["name"])
                for fn in node.get("functions", []):   # a Tinkers part in a set material: part@material
                    if isinstance(fn, dict) and fn.get("function") == "exile_tinkers:random_part":
                        out.update(f"{node['name']}@{m}" for m in fn.get("materials", []))
            elif kind == "minecraft:loot_table":
                ref = node.get("value", node.get("name"))
                if isinstance(ref, str) and ref.startswith("exile_frontier:"):
                    out.update(loot_items(ref.split(":", 1)[1], seen) or set())
            for v in node.values():
                walk(v)
        elif isinstance(node, list):
            for v in node:
                walk(v)

    walk(data)
    return out


def dye_sources() -> dict[str, set[str]]:
    """Boss entity id to the source items of the dyes dyes.json gives it."""
    with open(DYES, encoding="utf-8") as f:
        effects = json.load(f).get("effects", [])
    out: dict[str, set[str]] = {}
    for e in effects:
        if isinstance(e, dict) and e.get("boss"):
            out.setdefault(e["boss"], set()).update(e.get("source", []))
            if e.get("drop"):  # dropped as the vial itself (gen_dyes.py boss_drops)
                out[e["boss"]].add("exile_core:wearable_dye")
    return out


def plain(name: str) -> str:
    """A boss's name as the Artefact pools write it: 'The Selenarch' and 'Kaplan, Lieutenant of Einhar' -> 'selenarch', 'kaplan'."""
    name = name.split(",")[0].strip().lower()
    return name[4:] if name.startswith("the ") else name


def artefact_bosses() -> set[str]:
    """The bosses some act's found Artefacts drop from (artefacts.json `find`: 'the Tolling Ring or the Ooze Regent')."""
    with open(ARTEFACTS, encoding="utf-8") as f:
        acts = json.load(f).get("acts", [])
    out = set()
    for act in acts:
        for name in re.split(r",\s*|\s+or\s+", act.get("find", "")):
            if name.strip():
                out.add(plain(name))
    return out


def report(only: list[str] | None = None) -> tuple[list[str], list[str]]:
    """(problems, todo), a line each, for every planned boss (or the ones `only` names)."""
    problems: list[str] = []
    todo: list[str] = []
    known = Ids.load()
    rows = manifests()
    dyes = dye_sources()
    pools = artefact_bosses()
    for plan, bosses in plans():
        for boss in bosses:
            if only and boss not in only:
                continue
            row = rows.get(boss)
            if row is None:
                problems.append(f"{boss}: no drop manifest (docs/bosses/{plan}.md plans it; give its bosses.csv mob row a slot cell)")
                continue
            where = f"{boss} (bosses.csv:{row['_line']})"
            slots, bad = parse(row["slot"])
            problems += [f"{where}: {b}" for b in bad]
            open_: list[str] = []
            for slot, value in slots.items():
                if value == "none":
                    continue
                m = TODO.fullmatch(value)
                if m:
                    open_.append(f"{slot} #{m.group(1)}")
                    continue
                look = known.look("item", value.split("@", 1)[0])
                if look is None:
                    problems.append(f"{where}: {slot} {value} is no id the ledger or our mods know")
                elif look.change in GONE:
                    problems.append(f"{where}: {slot} {value} is {look.change} in the ledger ({look.where})")
            entity = row["item"][4:]
            dye, given = slots.get("dye", ""), dyes.get(entity, set())
            if ID.fullmatch(dye) and dye not in given:
                problems.append(f"{where}: dye {dye} is not the source of a dye dyes.json gives {entity}")
            elif TODO.fullmatch(dye) and given:
                problems.append(f"{where}: dyes.json gives it a dye from {', '.join(sorted(given))}, but its dye slot is todo")
            if slots.get("artefact") == "none" and plain(row["name"]) in pools:
                problems.append(f"{where}: an act's found Artefacts drop from it (artefacts.json), so its artefact slot can't be none")
            table = "entities/" + LOOT_FILE.get(boss, boss)
            drops = loot_items(table)
            vault_drops = loot_items("vaults/" + LOOT_FILE.get(boss, boss))
            if vault_drops is not None:
                drops = vault_drops if drops is None else drops | vault_drops
            # what loot modifiers add to the boss's own table counts as its drop (a trophy part, #2984)
            ns, path = entity.split(":", 1)
            checked = IN_LOOT if drops is not None else ("trophy",)   # another mod's own table: only what we add
            # ... and to the fight's own table, where a layered fight drops that one instead (#3455)
            for extra in added_tables(f"{ns}:entities/{path}") + added_tables(f"exile_frontier:{table}"):
                more = loot_items("", set(), extra) or set()
                drops = more if drops is None else drops | more
            if drops is not None:
                for slot in checked:
                    value = slots.get(slot, "")
                    if ID.fullmatch(value) and value not in drops:
                        problems.append(f"{where}: exile_frontier:{table} doesn't drop its {slot} {value}")
                    elif TODO.fullmatch(value):
                        open_.append(f"{slot} in exile_frontier:{table}")
            if open_:
                todo.append(f"{boss}: {', '.join(open_)}")
    return problems, todo


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", action="append", default=[], help="bosses to check (the path of the mob id)")
    args = ap.parse_args()
    problems, todo = report(args.only)
    for line in problems:
        print(line)
    for line in todo:
        print("todo: " + line)
    print(f"{len(problems)} drop problems; {len(todo)} bosses with open slots")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
