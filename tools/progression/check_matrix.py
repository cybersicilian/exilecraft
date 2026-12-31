#!/usr/bin/env python3
"""Check the compatibility matrix: every content mod's subsystems have a place, a role and links into the rest.

    python3 tools/progression/check_matrix.py --index DIR [--out FILE] [--check]   (--check: report, write nothing)
    python3 tools/progression/check_matrix.py --format      (rewrite the family files in their house layout)

Reads docs/progression/matrix/*.json (one file per family; schema in docs/progression/matrix/README.md) and the
pack's effective recipes (world.py). A subsystem is placed (pillar, act, role), rooted (it takes from something, or
is a declared root) and useful (some other subsystem takes from it, or it is a declared leaf). Reports:
  unplaced    ledger namespaces that are in no family file's mods or excluded
  invalid     a bad pillar, act or carrier, or a reference to no subsystem (or to a mod with several subsystems)
  parts       'part' links checked against recipes: OK, MISSING (no recipe of the consumer's mod takes a part of the
              supplier's mod; or, with items, check_weave's check), UNCHECKED (an external mod missing from
              the index). Custom moulds and prefab plans are checked directly against their data files.
  act         a part, material, fluid or power taken from a later act than the consumer's (unless the link is
              optional: a later source feeding something that already works without it)
  orphans     unrooted or dead-end subsystems with no 'gap' issue that owns the work
  seams       recipe links between two mods that no declared link explains (information only)
Writes docs/progression/matrix.md (or --out). Exits 1 on any unplaced, invalid, MISSING, act (ACT) or orphan line.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os, sys
from collections import Counter, defaultdict
from pathlib import Path
from types import SimpleNamespace
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import world, check_weave, split_report

MATRIX = os.path.join(world.ROOT, "docs/progression/matrix")
REPORT = os.path.join(world.ROOT, "docs/progression/matrix.md")
PILLARS = {"survive": "Survive", "settle": "Settle", "build": "Build", "make": "Make", "power": "Power",
           "store": "Store", "move": "Move", "magic": "Magic", "fight": "Fight", "explore": "Explore"}
CARRIERS = {"part", "material", "fluid", "power", "gate", "drop", "place", "carry", "host", "hook", "trade"}
TIMED = {"part", "material", "fluid", "power"}
OURS = ("exile_",)
SEAM_MIN = 3


def load_matrix():
    fams, subs, mods, excluded = {}, {}, {}, {}
    for p in sorted(glob.glob(os.path.join(MATRIX, "*.json"))):
        spec = json.load(open(p, encoding="utf-8"))
        fam = spec["family"]
        fams[fam] = spec
        for mid, m in spec.get("mods", {}).items():
            mods[mid] = dict(m, family=fam)
            for sid, s in m.get("subsystems", {}).items():
                subs[f"{mid}:{sid}"] = dict(s, mod=mid, family=fam, key=f"{mid}:{sid}")
        excluded.update({k: (fam, v) for k, v in spec.get("excluded", {}).items()})
    return fams, subs, mods, excluded


def dump(spec):
    """A family file in its house layout: one line of name, pillar and act, then role, one line per link."""
    j = lambda v: json.dumps(v, ensure_ascii=False)
    L = ["{"] + [f"  {j(k)}: {j(spec[k])}," for k in spec if k not in ("mods", "excluded")] + ['  "mods": {']
    for mi, (mid, m) in enumerate(spec.get("mods", {}).items()):
        L += [f"    {j(mid)}: {{"] + [f"      {j(k)}: {j(v)}," for k, v in m.items() if k != "subsystems"] + ['      "subsystems": {']
        items = list(m.get("subsystems", {}).items())
        for si, (sid, sub) in enumerate(items):
            head = ", ".join(f"{j(k)}: {j(sub[k])}" for k in ("name", "pillar", "act") if k in sub)
            rest = [f"          {j(k)}: {j(v)}" for k, v in sub.items() if k not in ("name", "pillar", "act", "takes")]
            if sub.get("takes"):
                rest.append('          "takes": [\n' + ",\n".join(f"            {j(t)}" for t in sub["takes"]) + "\n          ]")
            L.append(f"        {j(sid)}: {{{head}" + ("," if rest else "") + ("\n" + ",\n".join(rest) if rest else "") + "}" + ("," if si < len(items) - 1 else ""))
        L += ["      }", "    }" + ("," if mi < len(spec["mods"]) - 1 else "")]
    L.append("  }" + ("," if "excluded" in spec else ""))
    if "excluded" in spec:
        ex = list(spec["excluded"].items())
        L += ['  "excluded": {'] + [f"    {j(k)}: {j(v)}" + ("," if i < len(ex) - 1 else "") for i, (k, v) in enumerate(ex)] + ["  }"]
    return "\n".join(L + ["}"]) + "\n"


def resolve(ref, subs, mods):
    """The subsystem key a reference names, or (None, why)."""
    if ref in subs:
        return ref, None
    if ref in mods:
        keys = [k for k in subs if subs[k]["mod"] == ref]
        return (keys[0], None) if len(keys) == 1 else (None, f"`{ref}` has {len(keys)} subsystems: name one")
    return None, f"`{ref}` is no subsystem or mod in the matrix"


def act(s):
    return s["act"] if isinstance(s.get("act"), int) else None


def recipe_part(pack, link):
    """A modifier result may be a registered effect instead of an inventory item."""
    rid = link["recipe"]
    recipe = pack.recipes.get(rid)
    if rid in pack.disabled or not recipe or not pack.enabled(recipe):
        return "MISSING", f"no available recipe at `{rid}`"
    src, dst = link["items"]
    outputs, inputs = world.recipe_io(recipe, pack)
    if dst not in outputs or not any(src in choices for _, choices in inputs):
        return "MISSING", f"`{rid}` must take {src} to make {dst}"
    return "OK", f"`{rid}`"


def custom_part(pack, link):
    """Assembly fittings and clay moulds are loaded by their own data listeners."""
    src, dst = link["items"]
    route = "prefab" if "prefab" in link else "mould"
    key = link[route]
    if not key or not key.replace("_", "").isalnum():
        return "MISSING", "invalid plan name"
    root = Path(world.ROOT) / "mods"
    if route == "prefab":
        folder = root / "exile-tinkers/src/main/resources/data/exile_tinkers/exile_tinkers/prefab_plans"
    else:
        folder = root / "exile-core/src/main/resources/data/exile_core/exile/mould_casting"
    path = folder / (key + ".json")
    if not path.is_file():
        return "MISSING", str(path.relative_to(world.ROOT))
    body = json.loads(path.read_text())
    if route == "prefab":
        inputs = set(body["parts"]) | {v["item"] for v in body["fittings"] if "item" in v}
        found = src in inputs and body["output"] == dst
    else:
        found = any(row["mould"] == src and row["result"]["item"] == dst and row["amount"] > 0
                    for row in body["entries"])
    if not found or src in pack.cut or dst in pack.cut:
        return "MISSING", f"{path.name} must take {src} to make {dst}"
    return "OK", f"{folder.name}/{path.name}"


def main(argv):
    if "--format" in argv:
        for p in sorted(glob.glob(os.path.join(MATRIX, "*.json"))):
            text = dump(json.load(open(p, encoding="utf-8")))
            assert json.loads(text) == json.load(open(p, encoding="utf-8")), p
            open(p, "w", encoding="utf-8").write(text)
        return 0
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    out = argv[argv.index("--out") + 1] if "--out" in argv else REPORT
    fams, subs, mods, excluded = load_matrix()
    w = world.load(idxdir)
    # count recipes behind a mod's own feature flag (Copycats+, Supplementaries): they are content, not cut
    loose = SimpleNamespace(**dict(vars(w), enabled=w.possible))
    makers, edges, examples = check_weave.scan(loose, {n: n for n in set(w.nsfam) | set(mods) | {"minecraft"}})

    invalid, parts, acts, links = [], [], [], []   # links: (consumer key, supplier key, take)
    for k, s in subs.items():
        if s.get("pillar") not in PILLARS:
            invalid.append(f"`{k}`: pillar `{s.get('pillar')}` is not one of {', '.join(PILLARS)}")
        if act(s) is None or not 0 <= s["act"] <= 10:
            invalid.append(f"`{k}`: act must be 0 to 10")
        if not s.get("role"):
            invalid.append(f"`{k}`: no role")
        for t in s.get("takes", []):
            if t.get("via") not in CARRIERS:
                invalid.append(f"`{k}`: carrier `{t.get('via')}` is not one of {', '.join(sorted(CARRIERS))}")
            src, why = resolve(t.get("from", ""), subs, mods)
            if not src:
                invalid.append(f"`{k}` takes from {why}")
                continue
            if src == k:
                invalid.append(f"`{k}` takes from itself")
                continue
            links.append((k, src, t))
            a, b = act(subs[src]), act(s)
            if t.get("via") in TIMED and not t.get("optional") and a is not None and b is not None and a > b:
                acts.append(f"`{k}` (Act {b}) takes {t['via']} from `{src}` (Act {a}): {t.get('what', '')}")
            if t.get("via") == "part":
                cm, sm = s["mod"], subs[src]["mod"]
                if cm == sm:
                    continue
                witnesses = t.keys() & {"recipe", "prefab", "mould"}
                if witnesses:
                    if (len(witnesses) != 1 or not isinstance(t[next(iter(witnesses))], str)
                            or not isinstance(t.get("items"), list)
                            or len(t["items"]) != 2 or not all(isinstance(v, str) for v in t["items"])):
                        invalid.append(f"{k} requires one route and an input/result pair")
                        continue
                    status, note = recipe_part(w, t) if "recipe" in t else custom_part(w, t)
                elif t.get("items"):
                    status, note = check_weave.check_part(w, makers, {"from": t["items"][0], "to": t["items"][1]})
                elif cm.startswith(OURS) or sm.startswith(OURS):
                    status, note = "MISSING", "name the recipe, mould or prefab for an in-house part"
                elif unindexed := [m for m in (cm, sm) if m not in w.mods]:
                    status, note = "UNCHECKED", f"`{unindexed[0]}` is not in the content index"
                else:
                    n = edges[cm][sm]
                    status, note = ("OK", f"{n} recipes, e.g. " + ", ".join(f"`{l}`" for l in sorted(examples[(cm, sm)])[:3])) if n else ("MISSING", "no recipe of the consumer takes a part of the supplier")
                parts.append((status, k, src, t.get("what", ""), note))

    inbound = {k: [l for l in links if l[0] == k] for k in subs}
    outbound = {k: [l for l in links if l[1] == k] for k in subs}
    orphans, gaps = [], []
    for k, s in subs.items():
        problem = []
        if not inbound[k] and not s.get("root"):
            problem.append("unrooted: takes from nothing and is no root")
        if not outbound[k] and not s.get("leaf"):
            problem.append("dead end: nothing takes from it and it is no leaf")
        if problem:
            (gaps if s.get("gap") else orphans).append((k, "; ".join(problem), s.get("gap", "")))

    placed = set(mods) | set(excluded)
    unplaced = sorted(ns for ns in w.nsfam if ns not in placed)

    declared = {(subs[c]["mod"], subs[p]["mod"]) for c, p, _ in links}
    # Suppliers come from sets. Break equal recipe counts by both mod IDs.
    seams = sorted(((c, s, n) for c in edges for s, n in edges[c].items()
                    if c != s and "minecraft" not in (c, s) and n >= SEAM_MIN and c in mods and s in mods and (c, s) not in declared),
                   key=lambda x: (-x[2], x[0], x[1]))

    L = ["# The compatibility matrix", "",
         "Generated by `tools/progression/check_matrix.py` from `docs/progression/matrix/*.json` and the effective recipes. "
         "Do not edit: change the family files (schema in `matrix/README.md`).", "",
         f"{len(mods)} content mods, {len(subs)} subsystems, {len(links)} links; {len(excluded)} mods excluded as libraries, "
         f"client-only or cut. Every subsystem has a pillar, an act and a role, takes from something (or is a root) and "
         f"feeds something (or is a leaf).", ""]
    problems = [("Unplaced mods", [f"`{n}` (ledger family {w.nsfam[n]})" for n in unplaced]),
                ("Invalid entries", invalid),
                ("Part links with no recipe", [f"`{k}` ← `{p}`: {what} ({note})" for st, k, p, what, note in parts if st == "MISSING"]),
                ("Taken before it exists", acts + [f"`{k}` ← `{p}`: {what} ({note})" for st, k, p, what, note in parts if st == "ACT"]),
                ("Orphans", [f"`{k}`: {why}" for k, why, _ in orphans])]
    L += ["## Problems", ""]
    if not any(v for _, v in problems):
        L += ["None.", ""]
    for title, rows in problems:
        if rows:
            L += [f"### {title} ({len(rows)})", ""] + [f"- {r}" for r in rows] + [""]

    L += ["## Where everything sits", "", "Subsystems per pillar and act.", "",
          "| Pillar | " + " | ".join(str(a) for a in range(12)) + " |", "|---" * 13 + "|"]
    grid = Counter((s.get("pillar"), act(s)) for s in subs.values())
    for p, pn in PILLARS.items():
        L.append(f"| {pn} | " + " | ".join(str(grid[(p, a)] or "") for a in range(12)) + " |")

    famnames = sorted(fams)
    fm = Counter((subs[c]["family"], subs[p]["family"]) for c, p, _ in links if subs[c]["family"] != subs[p]["family"])
    L += ["", "## Which family takes from which", "", "Declared links between families (row takes from column).", "",
          "| Takes from → | " + " | ".join(famnames) + " |", "|---" * (len(famnames) + 1) + "|"]
    for f in famnames:
        L.append(f"| **{f}** | " + " | ".join("·" if g == f else str(fm[(f, g)] or "") for g in famnames) + " |")
    L += ["", "Carriers: " + ", ".join(f"{v} {n}" for v, n in Counter(t.get("via") for _, _, t in links).most_common()), ""]

    for p, pn in PILLARS.items():
        rows = sorted((k for k, s in subs.items() if s.get("pillar") == p), key=lambda k: (act(subs[k]) or 0, k))
        if not rows:
            continue
        L += [f"## {pn}", "", "| Act | Mod | Subsystem | Role | Takes from | Feeds |", "| --- | --- | --- | --- | --- | --- |"]
        for k in rows:
            s = subs[k]
            # Several recipes can prove the same link. Keep each proof in the parts report.
            ins = "; ".join(dict.fromkeys(f"`{p}` ({t['via']})" for _, p, t in inbound[k])) or ("root" if s.get("root") else "")
            outs = "; ".join(dict.fromkeys(f"`{c}`" for c, _, _ in outbound[k])) or ("leaf" if s.get("leaf") else "")
            gap = f" Gap: {s['gap']}." if s.get("gap") else ""
            L.append(f"| {act(s)} | {mods[s['mod']].get('name', s['mod'])} | {s.get('name', k)} (`{k}`) | {s.get('role', '')}{gap} | {ins} | {outs} |")
        L.append("")

    L += ["## Part links checked against recipes", "", "| | Consumer | Supplier | What | Recipes |", "| --- | --- | --- | --- | --- |"]
    L += [f"| {st} | `{k}` | `{p}` | {what} | {note} |" for st, k, p, what, note in sorted(parts)]
    L += ["", "## Known gaps (each owned by an issue)", ""] + ([f"- `{k}`: {why} ({g})" for k, why, g in gaps] or ["None."])
    L += ["", "## Seams in the recipes that no link declares", "",
          f"Recipe links ({SEAM_MIN} or more recipes) between two placed mods that the matrix doesn't name, leaving out vanilla on "
          "either side (the index holds Minecraft's and NeoForge's jars, `index_jars.py --vanilla`, so a vanilla or `#c:` tag is "
          "no one mod's part). Not an error: "
          "either declare the link (it is part of the weave) or leave it (incidental, such as a shared decorative block).", "",
          "| Consumer | Supplier | Recipes | Example parts |", "| --- | --- | --- | --- |"]
    L += [f"| {c} | {s} | {n} | " + ", ".join(f"`{l}`" for l in sorted(examples[(c, s)])[:4]) + " |" for c, s, n in seams]
    L += ["", "## Excluded", "", "| Mod | Family | Why |", "| --- | --- | --- |"]
    L += [f"| `{m}` | {f} | {why} |" for m, (f, why) in sorted(excluded.items())]
    text = "\n".join(L) + "\n"
    # split into parts past the size limit, as the committed report is (split_report.py); --check writes nothing (#1069)
    stale = split_report.check(out, text) if "--check" in argv else split_report.write(out, text)
    print(f"{os.path.relpath(out, world.ROOT)}: " + ("up to date" if not stale else
          f"{len(stale)} file(s) " + ("would change (run without --check to rewrite)" if "--check" in argv else "rewritten")))

    failing = sum(len(v) for _, v in problems)
    print(f"{len(mods)} mods, {len(subs)} subsystems, {len(links)} links; parts "
          + ", ".join(f"{n} {st}" for st, n in Counter(p[0] for p in parts).items())
          + f"; {len(orphans)} orphans, {len(gaps)} gaps, {len(seams)} undeclared seams; {failing} problems; " + ("checked " if "--check" in argv else "wrote ") + os.path.relpath(out, world.ROOT))
    for title, rows in problems:
        for r in rows[:40]:
            print(f"{title}: {r}")
    return 1 if failing else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
