#!/usr/bin/env python3
"""The Let's Do family: ledger rows, recipe moves and switches, worldgen, food, furniture and farming tables.

    python3 tools/progression/generators/letsdo/gen_letsdo.py --index DIR [--dry]

DIR is a content index holding the Let's Do jars (and Kaleidoscope Cookery and Crabber's Delight for Ian's rulings);
a full pack index (tools/progression/index_pack.sh) works too. The calls are data in rules.py. Re-runnable: files it
wrote last time (letsdo.out.json) are removed first. It never overwrites a data pack file another family wrote, and
writes no ledger row for an id another family's ledger already covers (the decor looks pass owns most furniture).

Writes:
  docs/progression/ledger/letsdo.csv
  datapacks/exile-progression/data/<ns>/recipe/...         switched off, converted (exile/...), ingredients merged
  datapacks/exile-progression/data/<ns>/neoforge/biome_modifier/<name>.json   worldgen off
  mods/exile-core/.../exile/{foods,furniture,skill_xp}/<ns>.json, beverages/brewery.json
  tools/bestiary/species.csv and genera.csv rows (appended when missing)
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/letsdo.csv is kept by hand now. A run on 30 Nov changed 33 files (letsdo.csv 1996+/2301-).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/letsdo.csv"), "generators/letsdo/gen_letsdo.py")
import argparse, csv, fnmatch, glob, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(os.path.dirname(HERE)))
import build  # noqa: E402
import rules as R  # noqa: E402

ROOT = build.ROOT
DP = os.path.join(build.DP, "data")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
LEDGER = os.path.join(build.LEDGER, "letsdo.csv")
MANIFEST = os.path.join(HERE, "letsdo.out.json")
BESTIARY = os.path.join(ROOT, "tools/bestiary")
FIELDS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
          "replaced_by", "notes"]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
HIDDEN = {"cut", "hide", "merge"}
OURS = set(R.NAMESPACES) | set(R.RULED)
ACT_TOKENS = {"netherite": 5, "diamond": 5, "quartz": 4, "blaze": 4, "obsidian": 4, "crimson": 4, "warped": 4,
              "amethyst": 3, "brass": 1, "ender": 8, "chorus": 8, "purpur": 8, "shulker": 8, "sculk": 6, "echo": 6,
              "iron": 1, "chain": 1, "lantern": 1, "gold": 1, "golden": 1, "bucket": 1, "cauldron": 1, "hopper": 1,
              "anvil": 1, "rail": 1, "redstone": 1}
WHERE = {"exile:kitchen": "kitchen", "exile:carpentry_bench": "carpentry bench", "exile:masonry_table": "masonry table",
         "exile:loom": "loom", "brewinandchewin:keg": "keg", "": "fields"}
COOK_TYPES = ("pot_cooking", "roaster", "stove", "wok", "steaming", "cutting_board_assembly", "jam_cooking",
              "kettle_brewing", "palm_bar_mixing", "meadow:cooking", "smoking", "campfire_cooking")
FURN = [("bed", "bed", 10, "bedroom"), ("sleeping_bag", "decor", 2, "bedroom"), ("chair", "seat", 3, "any"),
        ("stool", "seat", 3, "any"), ("bench", "seat", 3, "any"), ("sofa", "seat", 4, "any"), ("couch", "seat", 4, "any"),
        ("lounger", "seat", 3, "any"), ("cushion", "seat", 2, "any"), ("desk", "desk", 6, "study"),
        ("table", "table", 3, "any"), ("counter", "counter", 3, "kitchen"), ("cabinet", "storage", 4, "any"),
        ("drawer", "storage", 4, "any"), ("cupboard", "storage", 4, "kitchen"), ("wardrobe", "storage", 5, "bedroom"),
        ("sideboard", "storage", 4, "any"), ("shelf", "shelf", 4, "any"), ("rack", "shelf", 4, "any"),
        ("crate", "storage", 2, "any"), ("basket", "storage", 2, "any"), ("cubby", "storage", 2, "kitchen"),
        ("barrel", "storage", 2, "any"), ("lamp", "lamp", 2, "any"), ("lantern", "lamp", 2, "any"),
        ("candle", "lamp", 2, "any"), ("chandelier", "lamp", 3, "any"), ("torch", "lamp", 2, "any"),
        ("rug", "rug", 2, "any"), ("carpet", "rug", 2, "any"), ("mat", "rug", 2, "any"), ("trophy", "trophy", 3, "any"),
        ("frame", "decor", 1, "any"), ("vase", "decor", 1, "any"), ("amphore", "decor", 1, "any"),
        ("pot", "decor", 1, "any"), ("jar", "decor", 1, "kitchen"), ("plate", "tableware", 2, "kitchen"),
        ("cake_stand", "tableware", 2, "kitchen"), ("stove", "stove", 2, "kitchen"), ("sink", "sink", 5, "kitchen"),
        ("clock", "decor", 2, "any"), ("radio", "decor", 2, "any"), ("parasol", "decor", 1, "any"),
        ("towel", "decor", 1, "any"), ("tent", "decor", 2, "any")]
FURNITURE_NS = {"furniture", "hearth_and_timber", "candlelight", "brewery", "beachparty", "camping", "meadow",
                "lilis_pottery", "lilis_lucky_lures", "wok_and_bowl", "bakery", "farm_and_charm", "herbalbrews"}


def jdump(path, data, written):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(data, indent=2) + "\n")
    written.append(os.path.relpath(path, ROOT))


def load(index):
    jars = {}
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        for m in d.get("mods", []):
            if m.get("id") in OURS:
                jars[m["id"]] = d
    return jars


def ids_of(ns, d):
    out = {}
    lang = d.get("lang", {})
    for i in d.get("items", []) + d.get("blocks", []):
        if i.startswith(ns + ":"):
            p = i.split(":")[1]
            out[i] = lang.get(f"item.{ns}.{p}") or lang.get(f"block.{ns}.{p}") or p.replace("_", " ").title()
    return out


def kinds(ns, d):
    return {"item": set(d.get("items", [])), "block": set(d.get("blocks", []))}


def results(r):
    """Every item id a recipe makes."""
    out = []
    for k in ("result", "outputItem", "output", "catch_result"):
        v = r.get(k)
        vs = v if isinstance(v, list) else [v]
        for x in vs:
            if isinstance(x, dict):
                x = x.get("item", x)
                if isinstance(x, dict):
                    x = x.get("id") or x.get("item")
            if isinstance(x, str) and ":" in x:
                out.append(x)
    if isinstance(r.get("result"), dict) and isinstance(r["result"].get("set_block"), str):
        out.append(r["result"]["set_block"])
    return out


def ingredients(o, acc):
    if isinstance(o, dict):
        for k in ("item", "tag", "id"):
            if isinstance(o.get(k), str):
                acc.append(("#" if k == "tag" else "") + o[k])
        for k, v in o.items():
            if k not in ("result", "outputItem", "output"):
                ingredients(v, acc)
    elif isinstance(o, list):
        for v in o:
            ingredients(v, acc)
    return acc


def token_act(ident):
    toks = re.split(r"[:/_#.]", ident)
    return max([ACT_TOKENS.get(t, 0) for t in toks] + [0])


def match(ns, iid):
    if iid in R.MERGES:   # an explicit id wins over any glob
        return dict(change="merge", act=0, gate="Merged into " + R.MERGES[iid], replaced_by=R.MERGES[iid],
                    mechanism="datapack", notes="Recipes off; recipes that took it take the pack's item")
    for rns, globs, call in R.RULES:
        if rns in ("*", ns) and any(fnmatch.fnmatchcase(iid if ":" in g else iid.split(":")[1], g) for g in globs):
            return dict(call)
    d = R.NS_DEFAULTS.get(ns)
    return dict(d) if d else None


def seasons():
    """Add the kept crops to Serene Seasons' shared tags. Append-only and idempotent: other families write the same
    files (Vinery, nature), so they stay out of the manifest and are never deleted on a re-run."""
    for kind in ("block", "item"):
        by = {}
        for block, (when, seed) in R.SEASONS.items():
            for season in when:
                by.setdefault(season, []).append(block if kind == "block" else seed)
        for season, ids in by.items():
            path = os.path.join(ROOT, "datapacks/exile-progression/data/sereneseasons/tags", kind, season + "_crops.json")
            tag = json.load(open(path)) if os.path.exists(path) else {"replace": False, "values": []}
            have = {v["id"] if isinstance(v, dict) else v for v in tag["values"]}
            add = [{"id": i, "required": False} for i in ids if i and i not in have]
            if add:
                tag["values"] += add
                with open(path, "w", encoding="utf-8") as f:
                    f.write(json.dumps(tag, indent=2) + "\n")


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", required=True)
    ap.add_argument("--dry", action="store_true")
    a = ap.parse_args(argv)
    jars = load(a.index)
    missing = [n for n in R.NAMESPACES if n not in jars]
    if missing:
        print("index lacks", missing, file=sys.stderr)
    old = json.load(open(MANIFEST)) if os.path.exists(MANIFEST) else []
    if not a.dry:
        for p in old:
            if os.path.exists(os.path.join(ROOT, p)):
                os.remove(os.path.join(ROOT, p))
    mine_before = set(old)

    # ids other families already cover (their rows win; we add none for them)
    rows_other, _ = build.read_rows()
    idx = build.load_index(a.index)
    covered = set()
    for r in rows_other:
        if r["_family"] != "letsdo":
            covered.update(build.expand(r["item"], idx))

    recipes = {}  # recipe id -> (ns of jar, json)
    for ns, d in jars.items():
        for rid, r in d.get("recipes", {}).items():
            recipes[rid] = (ns, r)
    makers = {}
    for rid, (_, r) in recipes.items():
        for x in results(r):
            makers.setdefault(x, []).append(rid)

    # ---- calls per id ----
    calls, names = {}, {}
    for ns, d in jars.items():
        for iid, name in ids_of(ns, d).items():
            c = match(ns, iid)
            if c is None:
                continue
            if ns in R.RULED and c.get("change") not in HIDDEN:
                continue
            calls[iid], names[iid] = c, name
    memo = {}

    def act_of(iid, depth=0):
        if iid in memo:
            return memo[iid]
        c = calls.get(iid)
        if c and isinstance(c.get("act"), int):
            return c["act"]
        if depth > 6:
            return 0
        memo[iid] = 0
        best = None
        for rid in makers.get(iid, []):
            r = recipes[rid][1]
            if r.get("type") in R.DROP_TYPES:
                continue
            ing = ingredients({k: v for k, v in r.items() if k not in ("result",)}, [])
            v = max([act_of(i, depth + 1) if i.split(":")[0] in OURS and not i.startswith("#") else token_act(i)
                     for i in ing] + [0])
            best = v if best is None else min(best, v)
        memo[iid] = best or 0
        return memo[iid]

    rows, hidden = [], set()
    for iid in sorted(calls):
        c = calls[iid]
        ns = iid.split(":")[0]
        if iid in covered and ns not in R.RULED:
            continue
        act = c.get("act", 0)
        if act == "auto":
            act = act_of(iid)
        c["act_final"] = act
        if c["change"] in ("cut",):
            act = "-"
        gate = c.get("gate", "")
        if gate.startswith(("Kitchen", "Building", "Carpentry", "Furniture", "Camp", "Pottery")) or "," not in gate:
            if c["change"] not in HIDDEN and gate not in ("Creative only", "Not offered"):
                skill = c.get("skill", "")
                gate = f"Act {act} {WHERE.get(c.get('station', ''), 'station')}" + (
                    f", {skill.title()} {R.LEVEL.get(act, 1)}" if skill else "")
        kind = "block" if iid in jars[ns].get("blocks", []) else "item"
        lvl = R.LEVEL.get(act, "") if isinstance(act, int) and c.get("skill") and c["change"] not in HIDDEN else ""
        rows.append({"mod": ns, "item": iid, "name": R.SERVING_NAMES.get(iid, names[iid]), "kind": kind, "act": act, "gate": gate,
                     "station": c.get("station", "") if c["change"] not in HIDDEN else "",
                     "skill": c.get("skill", "") if c["change"] not in HIDDEN else "", "level": lvl,
                     "change": c["change"], "mechanism": c.get("mechanism", "datapack" if c["change"] in HIDDEN else "none"),
                     "replaced_by": c.get("replaced_by", ""), "notes": c.get("notes", "")})
        if c["change"] in HIDDEN:
            hidden.add(iid)

    # mobs
    for ns, d in jars.items():
        if ns in R.RULED:
            continue
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] != "entity" or len(p) != 3 or p[1] != ns:
                continue
            eid = ns + ":" + p[2]
            if eid not in R.MOBS and eid not in R.TAXA:
                continue
            ch, rep, *how = R.MOBS.get(eid, ("keep", ""))  # how: (mechanism, note) when not a config
            note = R.TAXA.get(eid, "")
            rows.append({"mod": ns, "item": "mob:" + eid, "name": d["lang"][k], "kind": "mob", "act": "-" if ch == "cut" else 0,
                         "gate": "Stops spawning: one animal, one mod" if ch == "worldgen" else ("Cut" if ch == "cut" else "Act 0 wilds"),
                         "station": "", "skill": "", "level": "", "change": ch,
                         "mechanism": how[0] if how else ("config" if ch != "keep" else "none"), "replaced_by": rep,
                         "notes": "; ".join(x for x in (how[1] if how else "", f"Systema: {note}" if note else "") if x)})

    written = []
    if a.dry:
        print(f"{len(rows)} rows, {len(hidden)} hidden")
        return 0
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, FIELDS)
        w.writeheader()
        w.writerows(rows)

    # ---- recipes ----
    conflicts, converted, removed, rewritten = [], 0, 0, 0
    removals = {}

    def path_of(rid):
        ns, p = rid.split(":", 1)
        return os.path.join(DP, ns, "recipe", p + ".json")

    def free(p):
        rel = os.path.relpath(p, ROOT)
        if os.path.exists(p) and rel not in mine_before and rel not in written:
            conflicts.append(rel)
            return False
        return True

    def merged(o):
        if isinstance(o, dict):
            o = {k: merged(v) for k, v in o.items()}
            for k in ("item", "id"):
                if o.get(k) in R.MERGES:
                    o[k] = R.MERGES[o[k]]
            return o
        if isinstance(o, list):
            return [merged(v) for v in o]
        return o

    for rid, (ns, r) in sorted(recipes.items()):
        t = r.get("type", "")
        outs = results(r)
        conv = R.CONVERT.get(t)
        if ns in R.RULED and t not in R.DROP_TYPES and not any(o in hidden for o in outs):
            continue
        if conv and not any(o in hidden for o in outs):
            new = convert(conv, merged(r))
            if new:
                p = os.path.join(DP, rid.split(":")[0], "recipe", "exile", rid.split(":", 1)[1] + ".json")
                if free(p):
                    jdump(p, new, written)
                    converted += 1
        if conv or t in R.DROP_TYPES:
            continue  # the whole type goes by remove_types below
        if any(o in hidden for o in outs):
            removals.setdefault(rid.split(":")[0], set()).add(rid)
            removed += 1
            continue
        if json.dumps(merged(r)) != json.dumps(r):
            p = path_of(rid)
            if free(p):
                jdump(p, merged(r), written)
                rewritten += 1

    # ---- recipe rules (Exile Core applies them at recipe load; tools/progression/recipe_rules.py) ----
    types = sorted(set(R.CONVERT) | R.DROP_TYPES)
    for ns in sorted(set(removals) | {t.split(":")[0] for t in types}):
        doc = {"_comment": "Generated by tools/progression/generators/letsdo/gen_letsdo.py from rules.py. Do not edit."}
        if removals.get(ns):
            doc["remove"] = sorted(removals[ns])
        ts = [t for t in types if t.split(":")[0] == ns]
        if ts:
            doc["remove_types"] = ts
        jdump(os.path.join(DP, "exile_core", "exile", "recipe_rules", "letsdo", ns + ".json"), doc, written)

    # ---- worldgen ----
    for ns, names_off in R.WORLDGEN_OFF.items():
        for n in names_off:
            p = os.path.join(DP, ns, "neoforge", "biome_modifier", n + ".json")
            if free(p):
                jdump(p, {"type": "neoforge:none"}, written)

    tables(jars, calls, hidden, makers, recipes, written)
    refine_written(written, a.index)
    bestiary()
    seasons()
    json.dump(sorted(set(written)), open(MANIFEST, "w"), indent=1)
    print(f"{len(rows)} rows ({len(hidden)} hidden or cut), {removed} recipes off, {converted} converted, "
          f"{rewritten} rewritten for merges, {len(written)} files")
    if conflicts:
        print("left alone (another family's files):", *sorted(set(conflicts)), sep="\n  ")
    return 0


def convert(kind, r):
    ing = r.get("ingredients") or ([r["ingredient"]] if r.get("ingredient") else [])
    res = r.get("result")
    if isinstance(res, dict) and "item" in res and isinstance(res["item"], str):
        res = {"id": res["item"], "count": res.get("count", 1)}
    cond = [{"type": "neoforge:mod_loaded", "modid": "farmersdelight"}]
    if kind == "fd_cooking":
        if not res or len(ing) > 6 or not ing:
            return None
        out = {"neoforge:conditions": cond, "type": "farmersdelight:cooking", "experience": 0.0,
               "ingredients": ing, "recipe_book_tab": "meals", "result": {"count": res.get("count", 1), "id": res["id"]}}
        if isinstance(r.get("container"), dict):
            out["container"] = {"count": 1, "id": r["container"].get("id") or r["container"].get("item")}
        return out
    if kind == "fd_cutting":
        if not res or not ing:
            return None
        return {"neoforge:conditions": cond, "type": "farmersdelight:cutting", "ingredients": ing[:1],
                "result": [{"item": {"count": res.get("count", 1), "id": res["id"]}}],
                "tool": [{"tag": "c:tools/knife"}]}
    if kind == "shapeless":
        if not res or not ing or len(ing) > 9:
            return None
        return {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ing,
                "result": {"count": res.get("count", 1), "id": res["id"]}}
    if kind in ("kc_wok", "kc_steamer"):
        if not res or not ing:
            return None
        kc = [{"type": "neoforge:mod_loaded", "modid": "kaleidoscope_cookery"}]
        res = {"count": res.get("count", 1), "id": res["id"]}
        if kind == "kc_wok":
            return {"neoforge:conditions": kc, "type": "kaleidoscope_cookery:pot", "ingredients": ing, "result": res}
        return {"neoforge:conditions": kc, "type": "kaleidoscope_cookery:steamer", "ingredient": ing[0], "result": res}
    if kind == "keg":
        if not res:
            return None
        name = res["id"].split(":")[1]
        base = "#c:water"
        if res["id"] == "brewery:beer_wheat":
            base = "#brewinandchewin:beer"
            ing = [i for i in ing if i != {"item": "farm_and_charm:yeast"}]
        slow = {"NETHERITE": 12000, "COPPER": 9600}.get(r.get("material"), 4800)
        return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "brewinandchewin"}],
                "type": "brewinandchewin:fermenting",
                "base_fluid": {"amount": 1000, "ingredient": {"tag": base}, "unit": "millibuckets"},
                "experience": 0.0, "fermenting_time": slow, "ingredients": ing[:4],
                "result": {"amount": 1000, "id": "exile_core:" + name}, "unit": "millibuckets"}
    return None


def refine_written(written, index):
    """Food rows by kind are a seed: each dish is then read from its recipe (food/refine_foods.py, #747)."""
    sys.path.insert(0, os.path.join(os.path.dirname(HERE), "food"))
    import refine_foods
    mods = [os.path.basename(p)[:-5] for p in written if "/exile/foods/" in p]
    if mods:
        refine_foods.refine_mods(mods, index)


def tables(jars, calls, hidden, makers, recipes, written):
    import tables as T
    T.write(jars, calls, hidden, makers, recipes, written, CORE, FURN, FURNITURE_NS, COOK_TYPES, jdump, ids_of)


def bestiary():
    sp = os.path.join(BESTIARY, "species.csv")
    have = {l.split(",")[0] for l in open(sp, encoding="utf-8")}
    with open(sp, "a", encoding="utf-8") as f:
        for e, taxon in sorted(R.TAXA.items()):
            if e not in have:
                f.write(f"{e},{taxon},\n")
    ge = os.path.join(BESTIARY, "genera.csv")
    have = {l.split(",")[0] for l in open(ge, encoding="utf-8")}
    with open(ge, "a", encoding="utf-8") as f:
        for g, (k, c, o, fam) in sorted(R.NEW_GENERA.items()):
            if g not in have:
                f.write(f"{g},{k},{c},{o},{fam}\n")


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    sys.exit(main(sys.argv[1:]))
