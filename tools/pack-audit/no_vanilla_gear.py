#!/usr/bin/env python3
"""No vanilla gear (README rule 6, #145): find vanilla tools, weapons and armour the pack still hands out.

    python3 tools/pack-audit/no_vanilla_gear.py --index DIR [--run PACK_RUN] [--report]

Recipes: every effective recipe (tools/progression/world.py: the jars' recipes with the data pack's removals and
replacements) whose output is vanilla gear the ledger cuts. Loot tables (bartering and mob drops included): every
loot table in the pack's jars (PACK_RUN/client/mods and server/mods, default pack-run) and in the data pack, the data
pack's file winning for its path, that can roll vanilla gear the ledger cuts. Mount and pet armour are kept by the
ledger, so they never count; nor do the bows, crossbows and tridents of a mob-equipment table (`minecraft:equipment`),
which the mob's AI needs (AI_RANGED; tools/progression/scrub_gear_loot.py rebuilds the rest as Tinkers gear). Exit 1
when anything is found, unless --report.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../progression'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os, re, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import world  # noqa: E402

GEAR = re.compile(r"minecraft:((wooden|stone|iron|golden|diamond|netherite)_(sword|pickaxe|axe|shovel|hoe)"
                  r"|(leather|chainmail|iron|golden|diamond|netherite)_(helmet|chestplate|leggings|boots)"
                  r"|bow|crossbow|trident|shield|mace|turtle_helmet)$")
OUT_KEYS = ("result", "results", "output", "outputs")
LOOT = re.compile(r"^data/([^/]+)/loot_tables?/(.+)\.json$")
# Ranged weapons a mob's AI checks for by class (skeletons, drowned, pillagers, piglins): kept on worn gear (#145).
AI_RANGED = {"minecraft:bow", "minecraft:crossbow", "minecraft:trident"}


def outputs(o, acc):
    """Item ids under a recipe's result keys."""
    if isinstance(o, dict):
        for k, v in o.items():
            if k in OUT_KEYS:
                for x in v if isinstance(v, list) else [v]:
                    if isinstance(x, str):
                        acc.append(x)
                    elif isinstance(x, dict):
                        acc += [x[k2] for k2 in ("id", "item") if isinstance(x.get(k2), str)]
            elif k != "neoforge:conditions":
                outputs(v, acc)
    elif isinstance(o, list):
        for x in o:
            outputs(x, acc)
    return acc


def loot_items(o, acc):
    """Item entries ({"type": "minecraft:item", "name": ...}) anywhere in a loot table."""
    if isinstance(o, dict):
        if o.get("type") == "minecraft:item" and isinstance(o.get("name"), str):
            acc.add(o["name"])
        for v in o.values():
            loot_items(v, acc)
    elif isinstance(o, list):
        for x in o:
            loot_items(x, acc)
    return acc


OUR_TABLES = {}   # table id -> source path, for the tables loot_tables() last read from our own mods' sources


def indexed(idx):
    """The jar names the content index lists (index.tsv's first column); empty (read every jar) without one."""
    tsv = os.path.join(idx, "index.tsv")
    return {ln.split("\t", 1)[0] for ln in open(tsv).read().splitlines()[1:] if ln} if os.path.isfile(tsv) else set()


def loot_tables(run, idx=_IDX):
    """{table id: parsed json}: the jars' tables, our own mods' sources over them, then the data pack's. A pack-run
    keeps jars of mods that left the pack; only the jars the content index lists are read (as structure_loot.py)."""
    tables, listed = {}, indexed(idx)
    jars = glob.glob(os.path.join(run, "client/mods/*.jar")) + glob.glob(os.path.join(run, "server/mods/*.jar"))
    mc = os.path.expanduser("~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar")
    for jar in ([mc] if os.path.exists(mc) else []) + sorted(jars):
        b = os.path.basename(jar)
        if b.startswith("exile_"):
            continue   # our own mods: read from their sources below, so a table the tree dropped is gone here too
        if listed and jar != mc and b not in listed:
            continue   # a mod that left the pack
        try:
            z = zipfile.ZipFile(jar)
        except (zipfile.BadZipFile, OSError):
            continue
        for n in z.namelist():
            m = LOOT.match(n)
            if m:
                try:
                    tables[f"{m[1]}:{m[2]}"] = json.loads(z.read(n))
                except ValueError:
                    pass
    # our own mods' tables as the sources have them (a jar in pack-run may be older than the tree), then the data pack
    OUR_TABLES.clear()
    for root in world.our_resources() + [os.path.join(ROOT, "datapacks/exile-progression")]:
        dp = os.path.join(root, "data")
        for p in glob.glob(os.path.join(dp, "*/loot_table/**/*.json"), recursive=True):
            rel = os.path.relpath(p, dp).split(os.sep)
            tid = rel[0] + ":" + "/".join(rel[2:])[:-5]
            tables[tid] = json.load(open(p))
            if root.startswith(os.path.join(ROOT, "mods")):
                OUR_TABLES[tid] = os.path.relpath(p, ROOT)
            else:
                OUR_TABLES.pop(tid, None)
    return tables


def disabled(table):
    return any(c.get("type") == "neoforge:false" for c in table.get("neoforge:conditions") or [])


def main(argv):
    idx = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    run = argv[argv.index("--run") + 1] if "--run" in argv else os.path.join(ROOT, "pack-run")
    w = world.load(idx)
    cut = lambda i: GEAR.match(i) and i in w.cut  # noqa: E731
    found = []
    for rid, r in sorted(w.recipes.items()):
        if w.possible(r):
            found += [f"recipe {rid} -> {o}" for o in outputs(r, []) if cut(o)]
    for tid, t in sorted(loot_tables(run, idx).items()):
        if disabled(t):
            continue
        worn = AI_RANGED if t.get("type") == "minecraft:equipment" else set()
        gear = sorted(i for i in loot_items(t, set()) - worn if cut(i))
        if gear:
            found.append(f"loot {tid}: {', '.join(gear)}")
    print("\n".join(found) if found else "OK: no vanilla gear in recipes or loot tables")
    if found:
        print(f"{len(found)} found", file=sys.stderr)
    return 1 if found and "--report" not in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
