#!/usr/bin/env python3
"""Writes the Drawn trait onto every Tinkers limb material (#3565): `exile_tinkers:drawn` at the material's act + 1 in
its traits file's `tconstruct:limb` list, after the traits the limb had (its own limb list, or the material's default).
Also writes the modifier itself from limb_draw.json, with a second module for one-limb launchers (crossbows) so their
shot carries a longbow's whole Drawn. A material whose traits file is the jar's gets an override in
Exile Tinkers' data. `--check` exits 1 when a written file would change.

    python3 tools/materials/limb_draw.py [--check]
"""
import glob
import json
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import yardstick  # noqa: E402
import yardstick_owed  # noqa: E402

CFG = os.path.join(os.path.dirname(os.path.abspath(__file__)), "limb_draw.json")
OURS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data")
LIMB = "tconstruct:limb"


def acts(cfg):
    """Material name -> act: the role table's, then limb_draw.json's extras."""
    budgets = json.load(open(os.path.join(ROOT, "docs/progression/balance/budgets.json"), encoding="utf-8"))
    files, _ = yardstick_owed.tinkers_source(budgets["owed"])
    stats, _ = yardstick.material_stats(files)
    out = {m: a for m, a in yardstick.role_table_acts(budgets, stats).items() if "limb" in stats.get(m, {})}
    for m, a in cfg["extra_acts"].items():
        if "limb" in stats.get(m, {}):
            out.setdefault(m, a)
    return out


def traits_sources():
    """Material name -> [(namespace, our file or None, the jar's traits or None)] for every material definition."""
    found = {}
    jar = yardstick_owed.tinkers_jar()
    jar_traits = {}
    if jar:
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                parts = n.split("/")
                if len(parts) == 6 and parts[2:5] == ["tinkering", "materials", "definition"] and n.endswith(".json"):
                    found.setdefault(parts[5][:-5], set()).add(parts[1])
                if len(parts) == 6 and parts[2:5] == ["tinkering", "materials", "traits"] and n.endswith(".json"):
                    jar_traits[(parts[1], parts[5][:-5])] = json.loads(z.read(n))
    for path in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/tinkering/materials/definition/*.json")):
        ns = path.split(os.sep)[-5]
        found.setdefault(os.path.basename(path)[:-5], set()).add(ns)
    out = {}
    for name, nss in found.items():
        for ns in sorted(nss):
            mine = glob.glob(os.path.join(ROOT, f"mods/*/src/main/resources/data/{ns}/tinkering/materials/traits/{name}.json"))
            out.setdefault(name, []).append((ns, mine[0] if mine else None, jar_traits.get((ns, name))))
    return out


def drawn(traits, modifier, level):
    """The traits with Drawn set on the limb list."""
    t = json.loads(json.dumps(traits or {}))
    per = t.setdefault("perStat", {})
    limb = [x for x in per.get(LIMB, t.get("default", [])) if x.get("name") != modifier]
    per[LIMB] = limb + [{"level": level, "name": modifier}]
    return t


def main(check):
    cfg = json.load(open(CFG, encoding="utf-8"))
    mod = cfg["modifier"]
    ns, path = mod.split(":")
    writes = {os.path.join(OURS, ns, "tinkering/modifiers", path + ".json"): {
        "level_display": "tconstruct:default",
        "modules": [{"type": "tconstruct:stat_boost", "each_level": cfg["each_level"], "operation": "add",
                     "stat": "tconstruct:projectile_damage"}]
        + [{"type": "tconstruct:stat_boost", "each_level": o["each_level"], "operation": "add",
            "stat": "tconstruct:projectile_damage", "tool": {"type": "mantle:tag", "tag": o["tag"]}}
           for o in cfg.get("one_limb", [])]}}
    sources = traits_sources()
    missing = []
    for name, act in sorted(acts(cfg).items()):
        if name not in sources:
            missing.append(name)
            continue
        for mns, mine, jar in sources[name]:
            current = json.load(open(mine, encoding="utf-8")) if mine else jar
            target = mine or os.path.join(OURS, mns, "tinkering/materials/traits", name + ".json")
            writes[target] = drawn(current, mod, act + 1)
    stale = []
    for target, data in writes.items():
        text = json.dumps(data, indent=2) + "\n"
        old = open(target, encoding="utf-8").read() if os.path.exists(target) else None
        if old is not None and json.loads(old) == data:
            continue
        stale.append(os.path.relpath(target, ROOT))
        if not check:
            os.makedirs(os.path.dirname(target), exist_ok=True)
            open(target, "w", encoding="utf-8").write(text)
    if missing:
        print("no material definition found for:", ", ".join(missing))
    print(("stale: " if check else "wrote: ") + str(len(stale)) + " files")
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
