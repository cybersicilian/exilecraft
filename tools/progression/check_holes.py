#!/usr/bin/env python3
"""Find holes the ledger and data pack leave: recipes the pack offers that can't be made, and cut things still made.

    python3 tools/progression/check_holes.py [--index DIR] [--family FAMILY] [--out FILE]

Effective recipes = every jar's recipes (content index), minus the data pack's disabled ones, plus its new or replaced
ones. Reports, per family (by recipe namespace):
  empty-tag    a recipe ingredient names a tag no item is in (vanilla, NeoForge, jars, the data pack and our mods)
  missing-item a recipe names an item no jar or mod registers
  cut-made     a recipe still makes an item the ledger cuts (a leak)
  cut-used     an enabled recipe needs an item the ledger cuts (it can never be made)
Only recipes the data pack touched are checked for empty-tag and missing-item, unless --all.
"""
import glob, json, os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build

ROOT = build.ROOT
DP = os.path.join(ROOT, "datapacks/exile-progression/data")


def rid_from(path, base, kind):
    rel = os.path.relpath(path, base).split(os.sep)
    ns = rel[0]
    k = kind.split("/")
    return ns + ":" + "/".join(rel[1 + len(k):])[:-5]


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else "/home/user/content-index"
    fam_only = argv[argv.index("--family") + 1] if "--family" in argv else None
    check_all = "--all" in argv
    items, tags, recipes = set(), defaultdict(set), {}
    def walk(d):
        for i in d.get("items", []) + d.get("blocks", []):
            items.add(i)
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                items.add(p[1] + ":" + p[2])
        for t, v in d.get("tags", {}).items():
            tags[t] |= set(x if isinstance(x, str) else x.get("id", "") for x in v)
        for r, j in d.get("recipes", {}).items():
            recipes[r] = j
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            walk(json.load(open(f)))
        except Exception:
            pass
    idx = build.load_index(idxdir)
    for ids in idx["ids"].values():
        items |= ids
    # our mods: item models and tags
    for p in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/assets/*/models/item/*.json")):
        ns = p.split(os.sep)[-4]
        items.add(ns + ":" + os.path.basename(p)[:-5])
    for p in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/assets/*/blockstates/*.json")):
        items.add(p.split(os.sep)[-3] + ":" + os.path.basename(p)[:-5])
    for java in glob.glob(os.path.join(ROOT, "mods/*/src/main/java/**/*.java"), recursive=True):
        txt = open(java, errors="replace").read()
        m = re.search(r'MODID\s*=\s*"([a-z_]+)"', txt)
        for name in re.findall(r'register(?:Simple)?(?:Item|Block)\("([a-z0-9_]+)"', txt):
            for ns in ("exile_core", "exile_frontier", "exile_commons", "exile_tinkers", "exile_wilderness"):
                if ns.replace("_", "-") in java:
                    items.add(ns + ":" + name)
    tagroots = [DP] + glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data"))
    for base in tagroots:
        for p in glob.glob(os.path.join(base, "*/tags/item/**/*.json"), recursive=True) + glob.glob(os.path.join(base, "*/tags/items/**/*.json"), recursive=True):
            rel = os.path.relpath(p, base).split(os.sep)
            t = rel[0] + ":item/" + "/".join(rel[3:])[:-5]
            try:
                j = json.load(open(p))
            except Exception:
                continue
            vals = set(x if isinstance(x, str) else x.get("id", "") for x in j.get("values", []))
            if j.get("replace"):
                tags[t] = vals
            else:
                tags[t] |= vals
    # data pack recipes
    touched, disabled = {}, set()
    for p in glob.glob(os.path.join(DP, "*/recipe/**/*.json"), recursive=True):
        r = rid_from(p, DP, "recipe")
        try:
            j = json.load(open(p))
        except Exception:
            continue
        conds = j.get("neoforge:conditions", [])
        if any(c.get("type") == "neoforge:false" for c in conds if isinstance(c, dict)):
            disabled.add(r)
            recipes.pop(r, None)
        else:
            recipes[r] = j
            touched[r] = j

    def resolve(tag, seen=None):
        seen = seen or set()
        if tag in seen:
            return set()
        seen.add(tag)
        out = set()
        for v in tags.get(tag, ()):
            if v.startswith("#"):
                ns, path = v[1:].split(":", 1)
                out |= resolve(f"{ns}:item/{path}", seen)
            elif v in items:
                out.add(v)
        return out

    # cut items from the ledger
    rows, _ = build.read_rows()
    # later rows win for the same id, as in build.py (a precise keep row after a cut glob keeps the id)
    last = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            last[i] = r
    cut = {i: r["_family"] for i, r in last.items() if r["change"] == "cut"}
    nsfam = {ns: f for f, nss in build.families_from_readme().items() for ns in nss}

    problems = defaultdict(list)
    def scan(o, rid, out_ids, in_ids, key=None):
        if isinstance(o, dict):
            if "tag" in o and isinstance(o["tag"], str) and key != "result":
                if not resolve(o["tag"].split(":", 1)[0] + ":item/" + o["tag"].split(":", 1)[1] if ":" in o["tag"] else "minecraft:item/" + o["tag"]):
                    in_ids.append(("#" + o["tag"], "empty"))
            for k in ("item", "id"):
                v = o.get(k)
                if isinstance(v, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", v):
                    (out_ids if key in ("result", "results", "output", "outputs") else in_ids).append((v, "item"))
            for k, v in o.items():
                if k in ("neoforge:conditions", "conditions", "type"):
                    continue
                scan(v, rid, out_ids, in_ids, k if k in ("result", "results", "output", "outputs", "key", "ingredients", "ingredient") else key)
        elif isinstance(o, list):
            for v in o:
                scan(v, rid, out_ids, in_ids, key)
        elif isinstance(o, str) and key in ("result", "output") and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", o):
            out_ids.append((o, "item"))

    mods = set()
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            d = json.load(open(f))
        except Exception:
            continue
        def mw(d):
            for m in d.get("mods", []):
                if m.get("id"):
                    mods.add(m["id"])
            for sub in d.get("jarjar", {}).values():
                mw(sub)
        mw(d)
    mods |= {"minecraft", "neoforge", "exile_core", "exile_frontier", "exile_commons", "exile_tinkers", "exile_wilderness"}

    def cond_ok(c):
        """True, False, or None (unknown: a mod's own condition, e.g. a Quark module flag)."""
        if not isinstance(c, dict):
            return None
        t = c.get("type", "")
        if t in ("neoforge:mod_loaded", "forge:mod_loaded"):
            return c.get("modid") in mods
        if t in ("neoforge:not", "forge:not"):
            v = cond_ok(c.get("value"))
            return None if v is None else not v
        if t in ("neoforge:and", "forge:and"):
            vs = [cond_ok(x) for x in c.get("values", [])]
            return False if False in vs else (None if None in vs else True)
        if t in ("neoforge:or", "forge:or"):
            vs = [cond_ok(x) for x in c.get("values", [])]
            return True if True in vs else (None if None in vs else False)
        if t in ("neoforge:true",):
            return True
        if t in ("neoforge:false",):
            return False
        if t in ("neoforge:tag_empty",):
            return None
        return None

    for rid, j in recipes.items():
        if not isinstance(j, dict):
            continue
        conds = j.get("neoforge:conditions") or j.get("conditions") or []
        vs = [cond_ok(c) for c in conds] if isinstance(conds, list) else []
        if False in vs or None in vs:
            continue
        ns = rid.split(":")[0]
        fam = nsfam.get(ns, "?")
        if fam_only and fam != fam_only:
            continue
        outs, ins = [], []
        scan(j, rid, outs, ins)
        for o, _ in outs:
            if o in cut:
                problems[fam].append(f"cut-made {rid} -> {o} (cut by {cut[o]})")
        for i, kind in ins:
            if kind == "item" and i in cut:
                problems[fam].append(f"cut-used {rid} needs {i} (cut by {cut[i]})")
        if rid in touched or check_all:
            for i, kind in ins:
                if kind == "empty":
                    problems[fam].append(f"empty-tag {rid} needs {i}")
                elif i not in items and not i.startswith("minecraft:") and i != "minecraft:air":
                    problems[fam].append(f"missing-item {rid} names {i}")
            for o, _ in outs:
                if o not in items and not o.startswith("minecraft:"):
                    problems[fam].append(f"missing-item {rid} makes {o}")
    out = []
    for fam in sorted(problems):
        ps = sorted(set(problems[fam]))
        counts = defaultdict(int)
        for p in ps:
            counts[p.split()[0]] += 1
        out.append(f"## {fam}: " + ", ".join(f"{k} {v}" for k, v in sorted(counts.items())))
        out += ps
    text = "\n".join(out) + "\n"
    if "--out" in argv:
        open(argv[argv.index("--out") + 1], "w").write(text)
    print("\n".join(l for l in out if l.startswith("## ")))

if __name__ == "__main__":
    main(sys.argv[1:])
