#!/usr/bin/env python3
"""Find consolidation candidates across the pack: look-alike items, dead-end items and single-use craft steps.

    python3 tools/progression/consolidate.py [--index DIR] [--out DIR]

Works on the pack as the ledger leaves it: effective recipes (jar recipes minus the data pack's disabled ones plus its
own), and only items the ledger still offers (not cut, hidden or merged). Writes, per family, into --out
(default docs/progression/consolidate/):
  lookalikes  items in two or more namespaces with the same English name, or the same c: material tag
              (e.g. two "Copper Wire"s), where neither is hidden: one should merge into the other
  deadends    intermediate-looking items (ingot, plate, dust, gear, wire, circuit, ...) that no enabled recipe uses
              and no tag offers to one: made for nothing, so cut the item and the recipes that make it
  chains      items made by exactly one recipe and used by exactly one recipe, in no tag and not placeable: a craft
              step that can fold into the next recipe
Families come from the item's namespace (README Families table). Everything is a candidate list for a person or
agent to judge, not a verdict.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build
import recipe_rules

ROOT = build.ROOT
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
INTERMEDIATE = re.compile(r"(ingot|nugget|plate|sheet|dust|gear|wire|rod|circuit|casing|mechanism|component|alloy|"
                          r"crystal|shard|fragment|powder|pellet|chip|coil|tube|pipe|frame|core|clump|crushed|"
                          r"compound|mixture|blend|incomplete|unfinished|mesh|filament|fiber|fibre|cloth|string|bar)s?$")
MATERIAL_FORMS = {"ingots", "nuggets", "dusts", "plates", "gears", "rods", "wires", "gems", "raw_materials", "storage_blocks",
                  "sheets", "coal_coke", "silicon", "rubber", "plastics", "salts", "oils", "flours", "doughs"}
STRIP = re.compile(r"^$")


def rid_from(path, base):
    rel = os.path.relpath(path, base).split(os.sep)
    return rel[0] + ":" + "/".join(rel[2:])[:-5]


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    out = argv[argv.index("--out") + 1] if "--out" in argv else os.path.join(ROOT, "docs/progression/consolidate")
    names, tags, recipes, blocks, mods = {}, defaultdict(set), {}, set(), set()

    def walk(d):
        for m in d.get("mods", []):
            if m.get("id"):
                mods.add(m["id"])
        blocks.update(d.get("blocks", []))
        for k, v in d.get("lang", {}).items():
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                names.setdefault(p[1] + ":" + p[2], v)
        for t, v in d.get("tags", {}).items():
            tags[t] |= set(x if isinstance(x, str) else x.get("id", "") for x in v)
        recipes.update(d.get("recipes", {}))
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            walk(json.load(open(f)))
        except Exception:
            pass
    mods |= {"minecraft", "neoforge", "exile_core", "exile_frontier", "exile_commons", "exile_tinkers", "exile_wilderness"}
    for p in glob.glob(os.path.join(DP, "*/recipe/**/*.json"), recursive=True):
        try:
            j = json.load(open(p))
        except Exception:
            continue
        r = rid_from(p, DP)
        if any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in j.get("neoforge:conditions", [])):
            recipes.pop(r, None)
        else:
            recipes[r] = j
    recipe_rules.load().drop(recipes)
    for p in glob.glob(os.path.join(DP, "*/tags/item/**/*.json"), recursive=True):
        rel = os.path.relpath(p, DP).split(os.sep)
        try:
            j = json.load(open(p))
        except Exception:
            continue
        t = rel[0] + ":item/" + "/".join(rel[3:])[:-5]
        vals = set(x if isinstance(x, str) else x.get("id", "") for x in j.get("values", []))
        tags[t] = vals if j.get("replace") else tags[t] | vals

    idx = build.load_index(idxdir)
    rows, _ = build.read_rows()
    last = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            last[i] = r
    gone = {i for i, r in last.items() if r["change"] in ("cut", "hide", "merge")}
    nsfam = {ns: f for f, nss in build.families_from_readme().items() for ns in nss}
    offered = {i for i in names if i not in gone and i.split(":")[0] in nsfam}

    # tag membership (direct) for items
    member = defaultdict(set)
    for t, vs in tags.items():
        if ":item/" in t:
            for v in vs:
                if v and not v.startswith("#"):
                    member[v].add(t)
    def resolve(t, seen=None):
        seen = seen or set()
        if t in seen:
            return set()
        seen.add(t)
        o = set()
        for v in tags.get(t, ()):
            if v.startswith("#"):
                n, p = v[1:].split(":", 1)
                o |= resolve(f"{n}:item/{p}", seen)
            elif v:
                o.add(v)
        return o

    def cond_ok(c):
        if not isinstance(c, dict):
            return True
        t = c.get("type", "")
        if t in ("neoforge:mod_loaded", "forge:mod_loaded"):
            return c.get("modid") in mods
        if t in ("neoforge:not", "forge:not"):
            return not cond_ok(c.get("value"))
        if t == "neoforge:false":
            return False
        return True

    made, used, used_tag = defaultdict(set), defaultdict(set), defaultdict(set)
    def scan(o, rid, key=None):
        if isinstance(o, dict):
            if isinstance(o.get("tag"), str) and key not in ("result", "results", "output", "outputs"):
                t = o["tag"]
                used_tag[(t.split(":", 1)[0] if ":" in t else "minecraft") + ":item/" + t.split(":", 1)[-1]].add(rid)
            for k in ("item", "id"):
                v = o.get(k)
                if isinstance(v, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", v):
                    (made if key in ("result", "results", "output", "outputs") else used)[v].add(rid)
            for k, v in o.items():
                if k in ("neoforge:conditions", "conditions", "type"):
                    continue
                scan(v, rid, k if k in ("result", "results", "output", "outputs", "key", "ingredients", "ingredient") else key)
        elif isinstance(o, list):
            for v in o:
                scan(v, rid, key)
        elif isinstance(o, str) and key in ("result", "output") and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", o):
            made[o].add(rid)
    for rid, j in recipes.items():
        if isinstance(j, dict) and all(cond_ok(c) for c in (j.get("neoforge:conditions") or [])):
            scan(j, rid)
    for t, rids in used_tag.items():
        for i in resolve(t):
            used[i] |= rids

    found = defaultdict(lambda: defaultdict(list))
    # look-alikes by English name
    byname = defaultdict(set)
    for i in offered:
        n = STRIP.sub("", names[i].lower().strip())
        byname[n].add(i)
    for n, ids in sorted(byname.items()):
        if len({i.split(":")[0] for i in ids}) > 1:
            line = f"{names[sorted(ids)[0]]}: " + ", ".join(sorted(ids))
            for f in {nsfam[i.split(':')[0]] for i in ids}:
                found[f]["lookalikes"].append(line)
    # look-alikes by c: material tag (two offered namespaces in one c: tag)
    for t, vs in sorted(tags.items()):
        if not t.startswith("c:item/") or t.count("/") < 2:
            continue
        ids = {v for v in resolve(t) if v in offered}
        if len({i.split(":")[0] for i in ids}) > 1 and t.split("/")[1] in MATERIAL_FORMS:
            line = f"#{t.replace(':item/', ':')}: " + ", ".join(sorted(ids))
            for f in {nsfam[i.split(':')[0]] for i in ids}:
                found[f]["lookalikes"].append(line)
    # dead ends and single-use chains
    for i in sorted(offered):
        f = nsfam[i.split(":")[0]]
        path = i.split(":", 1)[1]
        if not used[i] and made[i] and INTERMEDIATE.search(path) and i not in blocks and not member[i]:
            found[f]["deadends"].append(f"{i} ({names[i]}): made by {len(made[i])} recipe(s), e.g. {sorted(made[i])[0]}; used by none")
        if (len(made[i]) == 1 and len(used[i]) == 1 and made[i] != used[i] and i not in blocks and not member[i]
                and not re.search(r"(^|_)(partial|partially|incomplete|unfinished)", path)):
            found[f]["chains"].append(f"{i} ({names[i]}): {next(iter(made[i]))} -> {next(iter(used[i]))}")

    os.makedirs(out, exist_ok=True)
    tot = defaultdict(int)
    for f, kinds in sorted(found.items()):
        with open(os.path.join(out, f + ".md"), "w", encoding="utf-8") as fh:
            fh.write(f"# Consolidation candidates: {f}\n\nGenerated by `tools/progression/consolidate.py`. Candidates, not verdicts.\n")
            for k in ("lookalikes", "deadends", "chains"):
                ls = sorted(set(kinds.get(k, [])))
                tot[k] += len(ls)
                fh.write(f"\n## {k} ({len(ls)})\n\n" + "".join(f"- {l}\n" for l in ls))
        print(f, {k: len(set(v)) for k, v in kinds.items()})
    print("total", dict(tot))


if __name__ == "__main__":
    main(sys.argv[1:])
