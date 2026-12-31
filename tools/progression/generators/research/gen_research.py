#!/usr/bin/env python3
"""Research kits and technologies for Manifold's lab (#1145), from research.json beside this file.

    python3 tools/progression/generators/research/gen_research.py           # write
    python3 tools/progression/generators/research/gen_research.py --check   # fail if a written file differs or is stale

Writes, all under datapacks/exile-progression/data/:
  - exile_core/recipe/research/<kit>.json: each kit's one recipe, Create sequenced assembly (base, steps, the shared
    transitional item), loading only with Create and every other mod a step names;
  - <namespace>/technology/act<N>/<family>.json: one technology per act and ledger family (a family with few items
    joins the act's workshop technology), in MineTorio's format
    (Technology.CODEC in mods/manifold): the family's act-N items worked at the spec's stations become its unlocks
    (item ids: exile-compat teaches every hand recipe making each), a unit costs the act's kit and the kit before it,
    and the same family's previous technology is its prerequisite.
The kits themselves are registered in Exile Core (research/ResearchKits.java); their acts must match the spec's.
"""
import csv, glob, json, math, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(os.path.dirname(HERE)))
from repo_paths import REPO  # noqa: E402

DATA = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger")
KITS_JAVA = os.path.join(REPO, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/research/ResearchKits.java")
ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")
ALWAYS = {"minecraft", "c", "exile_core", "create", "neoforge"}


def ingredient(ref):
    return {"tag": ref[1:]} if ref.startswith("#") else {"item": ref}


def mods_named(refs):
    return sorted({r.lstrip("#").split(":")[0] for r in refs} - ALWAYS)


def kit_recipe(kit, transitional):
    t = {"item": transitional}
    sequence = []
    for step in kit["steps"]:
        ings = [t] + ([ingredient(step[1])] if len(step) > 1 else [])
        sequence.append({"type": "create:" + step[0], "ingredients": ings, "results": [{"id": transitional}]})
    refs = [kit["base"]] + [s[1] for s in kit["steps"] if len(s) > 1]
    conditions = [{"type": "neoforge:mod_loaded", "modid": m} for m in ["create"] + mods_named(refs)]
    return {
        "_comment": f"Act {kit['act']} research kit (#1145), written by tools/progression/generators/research/"
                    f"gen_research.py. {kit['why']}",
        "type": "create:sequenced_assembly",
        "ingredient": ingredient(kit["base"]),
        "loops": 1,
        "results": [{"id": kit["item"]}],
        "sequence": sequence,
        "transitional_item": {"id": transitional},
        "neoforge:conditions": conditions,
    }


def ledger_items(spec, reserved=None):
    """{(act, group): [item ids]} for the items the technologies teach: a ledger family, or the act's small families
    together under spec["small"]. Items reserved for an act's capstone stay out of the regular family tech."""
    stations, changes, exclude = set(spec["stations"]), set(spec["changes"]), set(spec["exclude"])
    capstone_stations = set(spec.get("capstone_stations", ()))
    reserved = reserved or {}
    found = {}
    all_by_act = {}
    for path in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        family = os.path.basename(path)[:-4]
        with open(path, newline="") as f:
            for row in csv.DictReader(f):
                act = row.get("act", "")
                if not (act.isdigit() and 1 <= int(act) <= 9 and row.get("change") in changes
                        and row.get("kind") in ("item", "block") and ID.match(row["item"])
                        and row["item"] not in exclude):
                    continue
                a, item = int(act), row["item"]
                is_reserved = item in reserved.get(a, ())
                # A capstone's assembly station does not make every part built there a workshop unlock.
                if row.get("station") not in stations and not (is_reserved and row.get("station") in capstone_stations):
                    continue
                all_by_act.setdefault(a, set()).add(item)
                if not is_reserved:
                    found.setdefault((a, family), set()).add(item)
    for act_str, items in spec.get("kitchen_unlocks", {}).items():
        a = int(act_str)
        for item in items:
            if ID.match(item) and item not in exclude:
                all_by_act.setdefault(a, set()).add(item)
                if item not in reserved.get(a, ()):
                    found.setdefault((a, "food"), set()).add(item)
    grouped = {}
    for (act, family), items in found.items():
        # Keep existing workshop unlocks together when a new recipe crosses the family threshold.
        shared = family in spec.get("workshop_families", {}).get(str(act), ())
        key = (act, spec["small"] if shared or len(items) < spec["min_items"] else family)
        grouped.setdefault(key, set()).update(items)
    return {k: sorted(v) for k, v in grouped.items()}, all_by_act


def kit_for(act, kits):
    """The newest kit at or before this act, and the one before that (None in Act 1)."""
    acts = sorted(a for a in kits if a <= act)
    return kits[acts[-1]], (kits[acts[-2]] if len(acts) > 1 else None)


def technologies(spec, kits, capstones):
    ns, cost = spec["namespace"], spec["count"]
    reserved = {c["act"]: set(c["unlocks"]) for c in capstones}
    items, all_by_act = ledger_items(spec, reserved)
    families = sorted({f for _, f in items})
    out = {}
    by_act = {}
    problems = []
    for (act, family), unlocks in sorted(items.items()):
        name = family.replace("-", "_")
        kit, before = kit_for(act, kits)
        previous = [a for (a, f) in items if f == family and a < act]
        tech_id = f"{ns}:act{act}/{name}"
        by_act.setdefault(act, []).append(tech_id)
        tech = {
            "_comment": f"Act {act} {family} (#1145): its {len(unlocks)} items worked at the bench become patterns "
                        "every machine may run. Written by gen_research.py from the ledger.",
            "prerequisites": [f"{ns}:act{max(previous)}/{name}"] if previous else [],
            "ingredients": [{"item": kit}] + ([{"item": before}] if before else []),
            "count": min(cost["max"], cost["per_act"] * act + math.ceil(len(unlocks) / cost["items_per_unit"])),
            "time": spec["time_per_act"] * act,
            "unlocks": unlocks,
            "order": act * 100 + families.index(family),
        }
        out[os.path.join(DATA, ns, "technology", f"act{act}", name + ".json")] = tech
    for cap in sorted(capstones, key=lambda c: c["act"]):
        act = cap["act"]
        name = cap["name"].replace("-", "_")
        kit, before = kit_for(act, kits)
        missing = sorted(set(cap["unlocks"]) - all_by_act.get(act, set()))
        if missing:
            problems.append(f"capstone act{act}/{name} names unlocks not in Act {act} ledger bench items: {missing}")
        tech = {
            "_comment": f"Act {act} capstone ({name}, #3258): {cap['why']} Written by gen_research.py from research.json.",
            "prerequisites": sorted(by_act.get(act, [])),
            "ingredients": [{"item": kit}] + ([{"item": before}] if before else []),
            "count": cap["count"],
            "time": spec["time_per_act"] * act,
            "unlocks": sorted(cap["unlocks"]),
            "order": act * 100 + 99,
        }
        out[os.path.join(DATA, ns, "technology", f"act{act}", name + ".json")] = tech
    return out, problems


def check_java(kits):
    """The acts ResearchKits.java registers must be the spec's."""
    text = open(KITS_JAVA).read()
    java = {int(a): "exile_core:" + n for a, n in re.findall(r'kit\((\d+), "([a-z_]+)"\)', text)}
    return [] if java == kits else [f"ResearchKits.java registers {java}, research.json says {kits}"]


def main(check):
    spec = json.load(open(os.path.join(HERE, "research.json")))
    kits = {k["act"]: k["item"] for k in spec["kits"]}
    files = {os.path.join(DATA, "exile_core/recipe/research", k["item"].split(":")[1] + ".json"):
             kit_recipe(k, spec["transitional"]) for k in spec["kits"]}
    tech_files, tech_problems = technologies(spec["technologies"], kits, spec.get("capstones", []))
    files.update(tech_files)
    owned = set(glob.glob(os.path.join(DATA, "exile_core/recipe/research/*.json")))
    owned |= set(glob.glob(os.path.join(DATA, spec["technologies"]["namespace"], "technology/act*/*.json")))
    problems = check_java(kits) + tech_problems
    for path, body in files.items():
        text = json.dumps(body, indent=2) + "\n"
        if check:
            if not os.path.exists(path) or open(path).read() != text:
                problems.append("differs: " + os.path.relpath(path, REPO))
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w") as f:
                f.write(text)
    for stale in sorted(owned - set(files)):
        if check:
            problems.append("stale: " + os.path.relpath(stale, REPO))
        else:
            os.remove(stale)
    for p in problems:
        print(p)
    print(f"{len(spec['kits'])} kits, {len(files) - len(spec['kits'])} technologies"
          + (f", {len(problems)} problems" if check else " written"))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
