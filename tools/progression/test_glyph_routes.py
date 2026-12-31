"""Verify active glyphs, school materials and act floors against the effective pack.

Run with python3 -B tools/progression/test_glyph_routes.py [--index DIR].
The ledger supplies gathering and loot acts. A recipe tag needs one live alternative.
Scribing also needs the book, any glyph consumed and the block below a Mana Pool.
"""
import argparse
import csv
import re
from collections import Counter
from pathlib import Path

import world
from repo_paths import CONTENT_INDEX

ROOT = Path(world.ROOT)
BANNED = {"minecraft:redstone", "minecraft:redstone_block", "minecraft:repeater",
          "minecraft:comparator", "#c:storage_blocks/redstone", "#c:dusts/redstone"}


BOOKS = ("ars_nouveau:novice_spell_book", "ars_nouveau:apprentice_spell_book",
         "ars_nouveau:archmage_spell_book")


def glyphs():
    with (ROOT / "docs/progression/ledger/ars.csv").open(encoding="utf-8") as f:
        return {r["item"]: (int(r["act"]), len(t.group(1))) for r in csv.DictReader(f)
                if (t := re.match(r"Tier (I{1,3}) glyph\b", r["gate"]))}


def check(pack):
    gates = glyphs()
    errors, choices, seen = [], {}, {}
    acts = {k: int(r["act"]) for k, r in pack.last.items() if r["act"].isdigit()
            and r["change"] not in {"hide", "cut", "merge"}}
    for rid, recipe in pack.recipes.items():
        if not rid.startswith("ars_nouveau:mana_infusion/") or not rid.endswith("_essence"):
            continue
        block = recipe.get("catalyst", {}).get("block")
        if block:
            output = recipe["output"]["id"]
            acts[output] = max(acts.get(output, 99), acts.get(block, 99))
    if tuple(acts.get(k) for k in BOOKS) != (3, 5, 8):
        errors.append("unexpected book progression")
    # Unlock labels alone cannot catch a later material in a required book or table.
    paths = ("novice_spell_book", "apprentice_book_upgrade", "archmage_book_upgrade", "scribes_table")
    for path, output in zip(paths, (*BOOKS, "ars_nouveau:scribes_table"), strict=True):
        rid = "ars_nouveau:" + path
        recipe = pack.recipes.get(rid)
        if (not recipe or not pack.enabled(recipe) or rid in pack.disabled
                or recipe.get("result", {}).get("id") != output or output not in pack.items):
            errors.append(f"{rid} missing or disabled")
            continue
        act = acts.get(output, 99)
        slots = recipe.get("ingredients") or list(recipe.get("key", {}).values())
        if not slots or act == 99:
            errors.append(f"{rid} missing ingredients or Act")
        for slot in slots:
            ids = {slot["item"]} if "item" in slot else pack.resolve(world.tag_key(slot["tag"]))
            if not any(i in pack.items and i not in pack.cut and acts.get(i, 99) <= act for i in ids):
                errors.append(f"{rid} Act {act} cannot use {slot}")
    if Counter(t for a, t in gates.values()) != {1: 55, 2: 39, 3: 24}:
        errors.append("unexpected glyph tiers")
    visiting = set()
    resolved = {}

    def visit(key):
        if key in resolved:
            return resolved[key]
        if key in visiting:
            errors.append(f"{key} needs itself")
            return 99
        visiting.add(key)
        act, tier = gates[key]
        school = re.search(r"school opens Act (\d+)", pack.last[key]["gate"])
        ready = max(acts.get(BOOKS[tier - 1], 99), acts.get("ars_nouveau:scribes_table", 99),
                    int(school[1]) if school else 0)
        recipe = pack.recipes.get(key, {})
        if (not recipe.get("inputs") or recipe.get("type") != "ars_nouveau:glyph"
                or recipe.get("output", {}).get("id") != key or recipe.get("exp") != 0
                or recipe.get("output", {}).get("count", 1) != 1
                or key in pack.disabled or key in pack.cut or not pack.enabled(recipe)):
            errors.append(f"{key} missing or disabled")
        labels = []
        choices[key] = []
        for slot in recipe.get("inputs", []):
            name = slot.get("item") or "#" + slot["tag"]
            labels.append(name)
            ids = pack.resolve(world.tag_key(name[1:])) if name.startswith("#") else {name}
            options = sorted((visit(i) if i in gates else acts.get(i, 99), i)
                             for i in ids if i in pack.items and i not in pack.cut and i not in BANNED)
            eligible = [i for floor, i in options if floor <= act]
            if not eligible or name in BANNED:
                errors.append(f"{key} Act {act} cannot use {name} ({options[:2]})")
            choices[key].append(eligible)
            ready = max(ready, options[0][0] if options else 99)
        signature = tuple(sorted(labels))
        if signature in seen:
            errors.append(f"{key} duplicates {seen[signature]}")
        seen[signature] = key
        if ready != act:
            errors.append(f"{key} has material/book floor {ready}, expected {act}")
        visiting.remove(key)
        resolved[key] = ready
        return ready

    for key in gates:
        visit(key)
    return errors, choices



def check_log(path, choices):
    """Check the actual stacks consumed by each server case, including duplicate slots."""
    gates = glyphs()
    errors, seen = [], set()
    pattern = re.compile(r"GLYPH_PASS (\S+) act=(\d+) fee=(\d+) starter=(true|false) inputs=\[([^\]]*)\]")
    for match in pattern.finditer(path.read_text(errors="replace")):
        key, act, fee, _starter, names = match.groups()
        if key in seen or key not in choices:
            errors.append(f"duplicate or unexpected scribing result {key}")
            continue
        seen.add(key)
        expected, tier = gates[key]
        if int(act) != expected or int(fee) != (3, 5, 10)[tier - 1]:
            errors.append(f"{key} incorrect act or payment")
        items = names.split(", ")
        if len(items) != len(choices[key]) or any(i not in options for i, options in zip(items, choices[key])):
            errors.append(f"{key} invalid ingredient list {items}")
    if seen != set(gates):
        errors.append(f"missing results {sorted(set(gates) - seen)}")
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", default=CONTENT_INDEX)
    parser.add_argument("--log", type=Path, help="also check the isolated server scribing receipts")
    args = parser.parse_args()
    problems, routes = check(world.load(args.index))
    if args.log:
        problems.extend(check_log(args.log, routes))
    if problems:
        raise SystemExit("\n".join(problems))
    print(f"{len(routes)} glyphs, {sum(map(len, routes.values()))} eligible ingredient slots")
