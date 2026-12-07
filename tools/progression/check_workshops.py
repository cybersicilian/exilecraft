#!/usr/bin/env python3
"""Check that workshops never hold anything back: every recipe at a workshop can be made by its result's act.

    python3 tools/progression/check_workshops.py [--index DIR]              (report, exit 1 on a problem)
    python3 tools/progression/check_workshops.py --write-baseline           (record each recipe's need act)
    python3 tools/progression/check_workshops.py --list                     (every recipe and its need act)

A workshop (docs/workshops.md) is a table and the appliances touching it. A recipe there needs the table, one block of
each appliance kind it names, its ingredients, and any world block it requires (`conditions`). A stroke verb's tool and
a world condition offered as an alternative (docs/workshops-in-the-world.md) are never requirements, so they are not
counted. Its *need act* is the latest act among those, each at its earliest: a tag or an
appliance kind takes its earliest member, by the ledger's acts (docs/progression/ledger). Two failures:

  late      the need act is later than the result's ledger act: the workshop holds the item back
  raised    the need act is later than the baseline's (docs/progression/workshops-baseline.json): a change to the
            workshops made something harder to reach than it was. Ian, 2026-11-30: the in-world workshop work must not
            change progression, the early game above all.

Items with no ledger row are left out of the need act (counted as unknown). The kitchen is the Cook's Table and its
kinds are `exile_core:kitchen/<kind>`; another workshop's are `exile_core:workshop/<domain>/<kind>`, and its table is
the block Workshops.java registers for it. The kind `heat` is any lit fire: a campfire.
"""
import argparse
import csv
import glob
import json
import os
import re
import sys
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402

LEDGER = os.path.join(REPO, "docs/progression/ledger")
BASELINE = os.path.join(REPO, "docs/progression/workshops-baseline.json")
HIDDEN = {"cut", "hide", "merge"}
SOURCES = [os.path.join(REPO, "mods/*/src/main/resources"), os.path.join(REPO, "datapacks/*")]
WORKSHOPS_JAVA = os.path.join(REPO, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/workshop/Workshops.java")
HEAT = "minecraft:campfire"
# "power": an electric appliance whose wire covers its draw (WorkshopScanner.POWER, #2294); the wire comes with the
# first alternator, so the kind is as early as the alternator's ledger row.
POWER = "createaddition:alternator"


def ledger_acts():
    acts = {}
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            if r.get("change") in HIDDEN or not r.get("act", "").isdigit():
                continue
            item, act = r["item"], int(r["act"])
            acts[item] = min(act, acts.get(item, act))
    return acts


def act_of(item, acts):
    if item in acts:
        return acts[item]
    return acts.get(item.split(":")[0] + ":*")


def load_tags(index):
    """{'block'|'item': {tag: set of members, '#tag' for a nested one}} from the jars and our mods and data packs."""
    tags = {"block": defaultdict(set), "item": defaultdict(set)}

    def add(kind, tag, values, replace=False):
        if replace:
            tags[kind][tag] = set()
        for v in values:
            tags[kind][tag].add(v if isinstance(v, str) else v.get("id", ""))

    for f in glob.glob(os.path.join(index, "*.json")):
        for key, vals in (json.load(open(f, encoding="utf-8")).get("tags") or {}).items():
            ns, _, rest = key.partition(":")
            for kind in ("block", "item"):
                if rest.startswith(kind + "/"):
                    add(kind, f"{ns}:{rest[len(kind) + 1:]}", vals)
    for root in SOURCES:
        for f in glob.glob(os.path.join(root, "data/*/tags/*/**/*.json"), recursive=True):
            m = re.search(r"/data/([^/]+)/tags/(block|item)/(.+)\.json$", f)
            if m:
                j = json.load(open(f, encoding="utf-8"))
                add(m.group(2), f"{m.group(1)}:{m.group(3)}", j.get("values", []), j.get("replace", False))
    return tags


def members(tag, table, seen=None):
    seen = seen if seen is not None else set()
    if tag in seen:
        return set()
    seen.add(tag)
    out = set()
    for v in table.get(tag, ()):
        out |= members(v[1:], table, seen) if v.startswith("#") else {v}
    return out


def earliest(ids, acts):
    known = [a for a in (act_of(i, acts) for i in ids) if a is not None]
    return min(known) if known else None


def recipe_files():
    """(domain, path) for every workshop recipe file: the kitchen's and each other workshop's folder."""
    for root in SOURCES:
        for f in glob.glob(os.path.join(root, "data/*/exile/kitchen_recipes/*.json")):
            yield "kitchen", f
        for f in glob.glob(os.path.join(root, "data/*/exile/workshop_recipes/*/**/*.json"), recursive=True):
            yield re.search(r"/workshop_recipes/([^/]+)/", f).group(1), f


def tables():
    out = {"kitchen": "exile_core:cooks_table"}
    if os.path.exists(WORKSHOPS_JAVA):
        for domain, name in re.findall(r'table\("([a-z_]+)",\s*"([a-z_]+)"', open(WORKSHOPS_JAVA).read()):
            out[domain] = "exile_core:" + name
    return out


def ref_ids(ref, kind, tags):
    """The ids an {item|block|tag} reference may be filled by."""
    if kind in ref or "item" in ref:
        return {ref.get(kind) or ref["item"]}
    if "tag" in ref:
        return members(ref["tag"].lstrip("#"), tags[kind])
    return set()


def need(domain, key, r, tags, acts, table_of):
    """[(what, act)] for every requirement of recipe r; act None when no ledger row places it."""
    parts = [("table " + table_of.get(domain, "?"), act_of(table_of.get(domain, ""), acts))]
    for kind in r.get("needs", []):
        if kind == "heat":
            parts.append(("heat", act_of(HEAT, acts)))
            continue
        if kind == "power":
            parts.append(("power", act_of(POWER, acts)))
            continue
        tag = f"exile_core:kitchen/{kind}" if domain == "kitchen" else f"exile_core:workshop/{domain}/{kind}"
        parts.append((kind, earliest(members(tag, tags["block"]), acts)))
    for ing in r.get("ingredients", []):
        ids = ref_ids(ing, "item", tags)
        parts.append((ing.get("item") or "#" + ing.get("tag", ""), earliest(ids, acts)))
    for cond in r.get("conditions", []):
        parts.append(("condition", earliest(ref_ids(cond, "block", tags), acts)))
    return parts


def result_of(key, r):
    res = r.get("result")
    return res["item"] if isinstance(res, dict) else key


def audit(index):
    tags, acts, table_of = load_tags(index), ledger_acts(), tables()
    rows = []
    for domain, f in recipe_files():
        for key, r in json.load(open(f, encoding="utf-8")).items():
            if key.startswith("_") or not isinstance(r, dict):
                continue
            parts = need(domain, key, r, tags, acts, table_of)
            known = [a for _, a in parts if a is not None]
            out = result_of(key, r)
            rows.append({"domain": domain, "id": key, "result": out, "result_act": act_of(out, acts),
                         "need_act": max(known) if known else None,
                         "latest": max((p for p in parts if p[1] is not None), key=lambda p: p[1], default=("", None))[0],
                         "unknown": [w for w, a in parts if a is None]})
    return rows


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--index", default=CONTENT_INDEX)
    ap.add_argument("--write-baseline", action="store_true")
    ap.add_argument("--list", action="store_true")
    a = ap.parse_args(argv)
    rows = audit(a.index)
    keyed = {f"{r['domain']}/{r['id']}": r for r in rows}
    if a.write_baseline:
        json.dump({k: r["need_act"] for k, r in sorted(keyed.items())}, open(BASELINE, "w"), indent=1)
        open(BASELINE, "a").write("\n")
        print(f"wrote {len(keyed)} recipes to {os.path.relpath(BASELINE, REPO)}")
        return 0
    base = json.load(open(BASELINE)) if os.path.exists(BASELINE) else {}
    problems = []
    for k, r in sorted(keyed.items()):
        if a.list:
            print(f"{k}: needs act {r['need_act']} (latest: {r['latest']}), result act {r['result_act']}")
        if r["need_act"] is not None and r["result_act"] is not None and r["need_act"] > r["result_act"]:
            problems.append(f"late    {k}: needs act {r['need_act']} ({r['latest']}), result is act {r['result_act']}")
        was = base.get(k)
        if was is not None and r["need_act"] is not None and r["need_act"] > was:
            problems.append(f"raised  {k}: needs act {r['need_act']} ({r['latest']}), was {was}")
    unknown = sum(1 for r in rows if r["unknown"])
    print(f"{len(rows)} workshop recipes, {unknown} with a requirement the ledger doesn't place, "
          f"{len(problems)} problems" + ("" if base else " (no baseline yet: --write-baseline)"))
    for p in problems:
        print("  " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
