#!/usr/bin/env python3
"""Looks pass: decor pieces that do one job become Chipped groups made from one crafted base (see looks.py).

    python3 tools/progression/generators/decor/gen_looks.py --index DIR

DIR is a full content index (tools/progression/index_pack.sh). Re-runnable: it removes what it wrote last time
(listed in looks.out.json) and writes again:
  - the groups' Chipped item tags: Chipped's own group (doors, trapdoors) rewritten as Chipped's members that are
    still offered plus ours; new groups at chipped:exile/<key>, all listed in one bench recipe
    (data/chipped/recipe/exile/looks.json, any Chipped bench converts them);
  - for members and duplicates that no other ledger row covers (the Let's Do mods, Dusty Decorations, Kaleidoscope
    Cookery): their crafting recipes off, ledger rows (notes start "#looks"), their decor.json entries and, for
    duplicates, the hidden tag;
  - furniture rows: a look scores as its base (exile/furniture/looks.json);
  - Block Runner speed tags for groups with a speed (data/blockrunner/tags/block/<speed>_blocks.json): roads are
    faster by job (a path, a paving), the same for every look.
Members another generator owns (Macaw's: gen_macaws.py reads looks.py itself) are listed, not written.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/decor.csv is kept by hand now. A run on 30 Nov changed 5 files (862+/5305- lines) and failed.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/decor.csv"), "generators/decor/gen_looks.py")
import csv, io, json, os, sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(os.path.dirname(HERE)))
sys.path.insert(0, HERE)
import build, world  # noqa: E402
import looks  # noqa: E402
from gen_macaws import FIELDS, LEVEL, OFF, interleave, names, row, write_json  # noqa: E402

DP = os.path.join(build.DP, "data")
CORE = os.path.join(build.ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
LEDGER = os.path.join(build.LEDGER, "decor.csv")
HIDDEN_TAG = os.path.join(DP, "c/tags/item/hidden_from_recipe_viewers.json")
MANIFEST = os.path.join(HERE, "looks.out.json")
FURNITURE = os.path.join(CORE, "furniture/looks.json")
BENCH_RECIPE = os.path.join(DP, "chipped/recipe/exile/looks.json")
TAG = "#looks"
BENCH = {"chipped:carpenters_table": "carpenter's table", "chipped:loom_table": "loom table",
         "chipped:mason_table": "mason table", "chipped:tinkering_table": "tinkering table"}
COND = [{"type": "neoforge:mod_loaded", "modid": "chipped"}]


def is_mine(r):
    return r.get("notes", "").startswith(TAG)


def coverage(idx):
    """(live ids, {id: row} for the rows not written by this script). An id no row covers is offered as it ships."""
    rows, _ = build.read_rows()
    per = {}
    for r in rows:
        if is_mine(r):
            continue
        for i in build.expand(r["item"], idx):
            per[i] = r
    present = {i for ids in idx["ids"].values() for i in ids}
    return {i for i in present if i not in per or per[i]["change"] not in build.HIDDEN}, per


def acts_now():
    acts = {}
    for f in sorted(os.listdir(os.path.join(CORE, "progression"))):
        for e in json.load(open(os.path.join(CORE, "progression", f), encoding="utf-8"))["entries"]:
            acts[e["id"]] = max(e["act"], 0)
    return acts


def undo(manifest):
    """Remove last run's files, entries and rows."""
    for p in manifest.get("files", []):
        if os.path.exists(os.path.join(build.ROOT, p)):
            os.remove(os.path.join(build.ROOT, p))
    gone = set(manifest.get("ids", []))
    path = os.path.join(CORE, "progression/decor.json")
    doc = json.load(open(path, encoding="utf-8"))
    doc["entries"] = [e for e in doc["entries"] if e["id"] not in gone]
    write_json(path, doc)
    tag = json.load(open(HIDDEN_TAG, encoding="utf-8"))
    tag["values"] = [v for v in tag["values"] if v["id"] not in gone]
    write_json(HIDDEN_TAG, tag)


def chipped_tag(jar_tags, path, live):
    vals = jar_tags.get(f"chipped:item/{path}", set())
    vals = {v if ":" in v else "minecraft:" + v for v in vals if isinstance(v, str) and not v.startswith("#")}
    return {v for v in vals if v in live}


def tag_values(ids):
    """A group's tag entries. Chipped's and vanilla's ids are required; another mod's are optional, because one id
    that mod doesn't register at runtime fails the whole tag and every tag that includes it (the #632 boot: Macaw's
    nether doors missing from chipped:crimson_door took minecraft:mineable/axe down with it)."""
    return [i if i.split(":")[0] in ("chipped", "minecraft") else {"id": i, "required": False} for i in sorted(ids)]


def tags_out(lk, jar_tags, live, files):
    new = []
    for g in lk.groups:
        vals = (chipped_tag(jar_tags, g.chipped, live) if g.chipped else {g.base}) | set(g.members)
        for kind in ("item", "block") if g.chipped else ("item",):
            p = os.path.join(DP, f"chipped/tags/{kind}/{g.tag}.json")
            write_json(p, {"replace": True, "values": tag_values(vals)})
            files.append(os.path.relpath(p, build.ROOT))
        if not g.chipped:
            new.append(g)
    write_json(BENCH_RECIPE, {"neoforge:conditions": COND, "type": "chipped:workbench",
                              "ingredients": [{"tag": "chipped:" + g.tag} for g in new]})
    files.append(os.path.relpath(BENCH_RECIPE, build.ROOT))
    return len(new)


def recipes_off(w, mine, files):
    n = 0
    for rid, j in w.recipes.items():
        if not isinstance(j, dict) or rid.split(":")[0] not in {i.split(":")[0] for i in mine}:
            continue
        outs, _ = world.recipe_io(j, w)
        if outs and all(o in mine for o in outs):
            ns, p = rid.split(":", 1)
            path = os.path.join(DP, ns, "recipe", p + ".json")
            if os.path.exists(path):
                sys.exit(f"{path} exists and is not this script's: settle who owns {rid}")
            write_json(path, OFF)
            files.append(os.path.relpath(path, build.ROOT))
            n += 1
    return n


def targets(lk, mine, acts, name):
    out = {}
    member = lk.member_of()
    for i in sorted(mine):
        if i in lk.duplicates:
            rep, why = lk.duplicates[i]
            a = acts.get(rep, 0)
            out[i] = dict(act=a, change="hide", mechanism="datapack", replaced_by=rep, station="", skill="", level="",
                          gate=f"Not offered: {rep} does this job", notes=f"{TAG}: {why}; recipes off")
            continue
        g = member[i]
        a = acts.get(g.base, 0)
        out[i] = dict(act=a, change="recipe", mechanism="datapack", replaced_by="", station=g.bench,
                      skill="construction", level=LEVEL[a],
                      gate=f"A look of {name.get(g.base, g.base)}: made from it at a Chipped bench "
                           f"({BENCH[g.bench]}), Construction {LEVEL[a]}",
                      notes=f"{TAG}: one job, one recipe ({g.base}); its own recipe is off")
    return out


def rows_out(tgt, name, kinds):
    with open(LEDGER, newline="", encoding="utf-8") as f:
        old = [r for r in csv.DictReader(f) if not is_mine(r)]
    new = [row(mod=i.split(":")[0], item=i, name=name.get(i, ""), kind=kinds.get(i, "block"), **t)
           for i, t in sorted(tgt.items())]
    buf = io.StringIO()
    wr = csv.DictWriter(buf, fieldnames=FIELDS, lineterminator="\n")
    wr.writeheader()
    wr.writerows(old + new)
    open(LEDGER, "w", encoding="utf-8").write(buf.getvalue())
    return len(new)


def merge_generated(tgt):
    path = os.path.join(CORE, "progression/decor.json")
    doc = json.load(open(path, encoding="utf-8"))
    mine = []
    for i, t in tgt.items():
        e = {"id": i, "act": int(t["act"]), "change": t["change"]}
        for k in ("skill", "level", "station"):
            if t[k] != "":
                e[k] = int(t[k]) if k == "level" else t[k]
        mine.append(e)
    doc["entries"] = interleave(doc["entries"], mine, lambda e: e["id"])
    write_json(path, doc)
    tag = json.load(open(HIDDEN_TAG, encoding="utf-8"))
    tag["values"] = interleave(tag["values"], [{"id": i, "required": False} for i, t in tgt.items()
                                               if t["change"] in build.HIDDEN], lambda v: v["id"])
    write_json(HIDDEN_TAG, tag)


def furniture(lk, acts, files):
    """A look scores as its base, unless a table already lists it."""
    rows = {}
    for f in sorted(os.listdir(os.path.join(CORE, "furniture"))):
        if f != os.path.basename(FURNITURE):
            rows.update(json.load(open(os.path.join(CORE, "furniture", f), encoding="utf-8")))
    table = {}
    for g in lk.groups:
        if g.base in rows:
            for m in g.members:
                if m not in rows:
                    table[m] = dict(rows[g.base], act=max(rows[g.base].get("act", 0), acts.get(g.base, 0)))
    write_json(FURNITURE, dict(sorted(table.items())))
    files.append(os.path.relpath(FURNITURE, build.ROOT))
    return len(table)


def speeds(lk, files):
    """Block Runner tags: each group with a speed, base and looks alike (added to the mod's own tag)."""
    by = {sp: set(ids) for sp, ids in lk.speeds.items()}
    for g in lk.groups:
        if g.speed:
            by.setdefault(g.speed, set()).update((g.base,) + g.members)
    for sp, ids in sorted(by.items()):
        p = os.path.join(DP, f"blockrunner/tags/block/{sp}_blocks.json")
        write_json(p, {"replace": False, "values": [{"id": i, "required": False} for i in sorted(ids)]})
        files.append(os.path.relpath(p, build.ROOT))
    return {sp: len(ids) for sp, ids in by.items()}


def main(argv):
    if "--index" not in argv:
        sys.exit(__doc__)
    index_dir = argv[argv.index("--index") + 1]
    manifest = json.load(open(MANIFEST, encoding="utf-8")) if os.path.exists(MANIFEST) else {}
    undo(manifest)
    idx, w, name = build.load_index(index_dir), world.load(index_dir), names(index_dir)
    present = {i for ids in idx["ids"].values() for i in ids}
    live, per = coverage(idx)
    lk = looks.resolve(present, live)
    jar_tags = {}
    kinds = {}
    for f in sorted(x for x in os.listdir(index_dir) if x.endswith(".json")):
        d = json.load(open(os.path.join(index_dir, f), encoding="utf-8"))
        for t, vs in d.get("tags", {}).items():
            if t.startswith("chipped:item/"):
                jar_tags.setdefault(t, set()).update(vs)
        kinds.update({i: "item" for i in set(d.get("items", [])) - set(d.get("blocks", []))})
    wanted = set(lk.member_of()) | set(lk.duplicates)
    mine = {i for i in wanted if i not in per}
    elsewhere = Counter(per[i]["_family"] + "/" + i.split(":")[0] for i in wanted - mine)
    files = []
    acts = acts_now()
    n_new = tags_out(lk, jar_tags, live, files)
    n_off = recipes_off(w, mine, files)
    tgt = targets(lk, mine, acts, name)
    n_rows = rows_out(tgt, name, kinds)
    merge_generated(tgt)
    n_furn = furniture(lk, acts, files)
    n_speed = speeds(lk, files)
    write_json(MANIFEST, {"_comment": "Written by gen_looks.py: what it wrote last run, removed on the next.",
                          "files": sorted(files), "ids": sorted(tgt)})
    print(f"{len(lk.groups)} groups ({n_new} new, {len(lk.groups) - n_new} Chipped's own), "
          f"{sum(len(g.members) for g in lk.groups)} looks, {len(lk.duplicates)} duplicates")
    print(f"written here: {n_rows} rows, {n_off} recipes off, {n_furn} furniture rows, Block Runner {n_speed}")
    print("members other generators own:", dict(sorted(elsewhere.items())))
    print("looks by namespace:", dict(sorted(Counter(m.split(":")[0] for m in lk.member_of()).items())))


if __name__ == "__main__":
    main(sys.argv[1:])
