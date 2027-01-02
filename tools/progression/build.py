#!/usr/bin/env python3
"""Build the progression ledger into game data, and check it.

    python3 tools/progression/build.py [--index DIR] [--coverage [FAMILY]] [--check] [--verify | --write]

Reads docs/progression/ledger/*.csv (columns in docs/progression/README.md) and, with --write, writes:
  - datapacks/exile-progression/data/c/tags/item/hidden_from_recipe_viewers.json  (cut, hide and merge rows)
  - mods/exile-core/src/main/resources/data/exile_core/exile/progression/<family>.json  (act and gate per id)
  - docs/progression/cuts.md  (every cut and merge with what replaces it)
  - mods/exile-core/src/main/resources/data/exile_core/exile/mob_levels/ledger.json  (mob rows' level bands, #671)
  - docs/progression/coverage.md  (per mod: how many of its items and blocks have a row)
  - docs/progression/map/ledger.json and map-data.json  (the progression map's data: progression_map.py, #1294)
Globs and tags in the item column are expanded against the content index (default $CONTENT_INDEX, else pack-run/content-index, built by
index_jars.py). Without an index only cuts.md, the mob level bands and the map are generated (the rest needs the
index) and the rows are validated.
Only --write writes files; every other run is a report that names how many generated files a --write would change.
--check exits non-zero on any invalid row, on a row made at a station (Exile's or another mod's) that its act can't
build yet (station_acts.py, #1341, #1348), and on a stale output that needs no index (cuts.md, the mob level bands,
the map): those can't drift from one content index to another, so a stale one is a ledger edit nobody regenerated.
Every run also fails a `hook` row whose cited issues are all closed, against the saved list open_issues.txt
(hook_issues.py, #2644; refresh it with hook_issues.py --refresh). --coverage prints the ids no row covers (for one family, or all).
With an index, every merge owner (a cut, merge or hide row's replaced_by id) that no row covers prints as a NOTE
(merge_owners.py, #1318): the act tools would read it as Act 0.
--verify (needs --index) exits non-zero when a committed output differs from what a regeneration would write, naming
the files (a hand merge or a ledger edit nobody regenerated). tools/progression/regen.sh runs them.
A partial index (index_pack.sh's missing.txt names pack jars it could not index) keeps what the committed outputs hold
for namespaces it has no ids for, so a pack-run lacking a jar shows no phantom drift (#1250); regenerate from a full
index to drop the entries of a mod that left the pack.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, fnmatch, glob, json, os, re, sys
from collections import defaultdict

VALID_ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9/._-]+")

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
README = os.path.join(ROOT, "docs/progression/README.md")
DP = os.path.join(ROOT, "datapacks/exile-progression")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/progression")
MOB_LEVELS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/mob_levels")

CHANGES = {"keep", "gate", "recipe", "retag", "config", "loot", "worldgen", "merge", "hide", "cut", "hook"}
HIDDEN = {"cut", "hide", "merge"}
SKILLS = {"mining", "logging", "farming", "fishing", "construction", "exploration", "agility", "smithing",
          "engineering", "cooking", "alchemy", "arcana", "tailoring", "trade", "blades", "blunt", "polearms",
          "archery", "defense", "channeling", "summoning"}
# Every skill a skill table file defines is known too (data skills such as Chemistry, #1121, and the niche ones).
_SKILL_DIR = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/skills")
if os.path.isdir(_SKILL_DIR):
    for _f in os.listdir(_SKILL_DIR):
        if _f.endswith(".json"):
            SKILLS.add(_f[:-5])
MECHANISMS = {"datapack", "config", "core-hook", "fork", "none", ""}
REQUIRED = ["mod", "item", "act", "gate", "change"]
PREFIXES = ("mob:", "structure:", "loot:", "recipe:", "mechanic:", "dimension:", "fluid:", "config:", "biome:", "effect:", "enchantment:")


def families_from_readme():
    """Family -> namespaces, from the Families table of the README."""
    fam = {}
    text = open(README, encoding="utf-8").read()
    sec = text.split("## Families", 1)[-1]
    for line in sec.splitlines():
        m = re.match(r"\|\s*`([a-z0-9-]+)`\s*\|(.*)\|\s*$", line)
        if m:
            names = re.findall(r"\b([a-z0-9_]+)\b", re.sub(r"\([^)]*\)", "", m.group(2).split(";")[0]))  # "(cut)" is a note
            fam[m.group(1)] = [n for n in names if n not in ("and", "our", "fork", "in", "mods", "oritech_fork", "bundled", "every", "owns")]
    return fam


def load_index(path):
    """ns -> set of item/block ids; also tag -> values; entity ids; and fluid ids (from their names)."""
    ids, tags, ents, fluids, mods = defaultdict(set), defaultdict(set), set(), set(), set()
    if not path or not os.path.isdir(path):
        return None
    def walk(d):
        mods.update(m.get("id") for m in d.get("mods", []) if isinstance(m, dict) and m.get("id"))
        for i in d.get("items", []) + d.get("blocks", []):
            ids[i.split(":")[0]].add(i)
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] == "entity" and len(p) == 3:
                ents.add(p[1] + ":" + p[2])
            if p[0] == "fluid" and len(p) == 3:
                fluids.add(p[1] + ":" + p[2])
            if p[0] in ("item", "block") and len(p) == 3:
                ids[p[1]].add(p[1] + ":" + p[2])
        for t, v in d.get("tags", {}).items():
            tags[t] |= set(x if isinstance(x, str) else x.get("id", "") for x in v)
        if not d.get("lang"):
            # a jar with no names (vanilla's server jar): take ids from its tags, recipe results and loot entries
            def harvest(o):
                if isinstance(o, dict):
                    for k in ("id", "item", "name"):
                        v = o.get(k)
                        if isinstance(v, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", v) and o.get("type", "minecraft:item") in ("minecraft:item", None) or (k == "id" and isinstance(v, str) and ":" in v and "count" in o):
                            ids[v.split(":")[0]].add(v)
                    for v in o.values():
                        harvest(v)
                elif isinstance(o, list):
                    for v in o:
                        harvest(v)
            for t, v in d.get("tags", {}).items():
                if t.split(":", 1)[-1].startswith(("item/", "block/")):
                    for x in v:
                        x = x if isinstance(x, str) else x.get("id", "")
                        if x and not x.startswith("#"):
                            ids[x.split(":")[0]].add(x)
            harvest(d.get("recipes", {}))
            harvest(d.get("loot_tables", {}))
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(path, "*.json")):
        try:
            walk(json.load(open(f, encoding="utf-8")))
        except Exception:
            pass
    # index_pack.sh lists the pack jars it could not index (not installed in that pack-run): a partial index (#1250)
    miss = os.path.join(path, "missing.txt")
    missing = [l.strip() for l in open(miss, encoding="utf-8") if l.strip()] if os.path.exists(miss) else []
    return {"ids": ids, "tags": tags, "entities": ents, "fluids": fluids, "mods": mods, "missing": missing}


def committed(path, key):
    """The committed list `key` of a generated JSON file, or []."""
    try:
        return json.load(open(path, encoding="utf-8")).get(key, [])
    except (OSError, ValueError):
        return []


def keep_absent(idx, per_id, path, key, values, id_of):
    """A partial index can't see the mods of the jars it lacks, so their glob rows expand to nothing. Rather than drop
    what an earlier, fuller index generated for them (phantom drift, #1250), keep every committed value whose namespace
    this index has no ids for and that no row's expansion covers now. A full index regenerates them for real."""
    if not idx["missing"]:
        return values
    kept = [v for v in committed(path, key) if id_of(v) not in per_id and not idx["ids"].get(id_of(v).split(":")[0])]
    return sorted(values + kept, key=id_of) if kept else values


# Namespaces with ids that are libraries or engines, not content a player meets: no family needs them.
LIBRARY_NAMESPACES = {"moonlight", "ftblibrary", "irons_patreon_lib", "dragonlib", "azimuth", "scena",
                      "vslab_compat", "destroy", "immersive_portals", "neoforge", "c"}


def expand(item, idx):
    """Expand an item column into concrete ids (items and blocks)."""
    if item.startswith(PREFIXES):
        return []
    if idx is None:
        return [item] if "*" not in item and not item.startswith("#") else []
    if item.startswith("#"):
        t = item[1:]
        # item tags live under <ns>:item/<path> in the index
        ns, path = t.split(":", 1) if ":" in t else ("minecraft", t)
        out, seen = set(), set()
        def rec(tag):
            if tag in seen:
                return
            seen.add(tag)
            for v in idx["tags"].get(tag, ()):
                if v.startswith("#"):
                    n2, p2 = v[1:].split(":", 1)
                    rec(f"{n2}:item/{p2}")
                elif v:
                    out.add(v)
        rec(f"{ns}:item/{path}")
        return sorted(out)
    if "*" in item or "?" in item:
        ns = item.split(":")[0]
        pool = idx["ids"].get(ns, set()) if "*" not in ns else set().union(*idx["ids"].values())
        return sorted(i for i in pool if fnmatch.fnmatchcase(i, item))
    return [item]


def read_rows():
    rows, errors = [], []
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        fam = os.path.basename(f)[:-4]
        with open(f, newline="", encoding="utf-8") as fh:
            rd = csv.DictReader(fh)
            missing = [c for c in REQUIRED if c not in (rd.fieldnames or [])]
            if missing:
                errors.append(f"{fam}: missing columns {missing}")
                continue
            seen = {}  # row -> its first line: an exact repeat is a union-merge leftover (#1286)
            for n, r in enumerate(rd, start=2):
                r = {k: (v or "").strip() for k, v in r.items() if k}
                where = f"{fam}.csv:{n}"
                first = seen.setdefault(tuple(r.values()), n)
                if first != n:
                    errors.append(f"{where}: repeats line {first} exactly; keep one")
                r["_family"], r["_line"] = fam, n
                for c in REQUIRED:
                    if not r.get(c):
                        errors.append(f"{where}: empty {c}")
                ch = r.get("change", "")
                if ch not in CHANGES:
                    errors.append(f"{where}: change '{ch}' not one of {sorted(CHANGES)}")
                act = r.get("act", "")
                if ch == "cut":
                    if act not in ("-", "") and not act.isdigit():
                        errors.append(f"{where}: act '{act}'")
                elif not (act.isdigit() and 0 <= int(act) <= 10):
                    errors.append(f"{where}: act '{act}' must be 0-10")
                if ch in ("cut", "merge") and not r.get("replaced_by"):
                    errors.append(f"{where}: {ch} needs replaced_by")
                sk = r.get("skill", "").lower()
                if sk and sk not in SKILLS:
                    errors.append(f"{where}: skill '{sk}' unknown")
                lv = r.get("level", "")
                if lv and not (lv.isdigit() and 1 <= int(lv) <= 99):
                    errors.append(f"{where}: level '{lv}'")
                if r.get("mechanism", "") not in MECHANISMS:
                    errors.append(f"{where}: mechanism '{r.get('mechanism')}'")
                rows.append(r)
    return rows, errors


OUT = {}  # path -> text this run would write; written (or, with --verify, compared) at the end


def write_json(path, obj):
    OUT[path] = json.dumps(obj, indent=2, sort_keys=False) + "\n"


def write_text(path, text):
    OUT[path] = text


def flush(write):
    """Write every output whose file differs (write), or only list them; return the paths that differ."""
    stale = []
    for path, text in sorted(OUT.items()):
        old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        if old == text:
            continue
        stale.append(os.path.relpath(path, ROOT))
        if write:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
    return stale


BAND = re.compile(r"level band (\d+)-(\d+)")


def mob_level_bands(rows):
    """Exile Core's per-creature level bands (#671): every kept mob row whose gate says "level band A-B"."""
    bands = []
    for r in rows:
        m = BAND.search(r.get("gate", ""))
        if not m or not r["item"].startswith("mob:") or r["change"] == "cut" or "*" in r["item"]:
            continue
        bands.append({"entity": r["item"][4:], "levels": [int(m.group(1)), int(m.group(2))]})
    return {"_comment": "Generated by tools/progression/build.py from the ledger's mob rows (gate: level band A-B). Do not edit.",
            "bands": bands}


def main(argv):
    idx_path = _IDX
    if "--index" in argv:
        idx_path = argv[argv.index("--index") + 1]
    rows, errors = read_rows()
    # One row per id across families: two family files naming the same id with a different act or change leave the
    # winner to file order, and the loser's hook, level band or recipe note silently stops counting (19 such ids on
    # 2026-12-01: the instruments in gear and pastimes, two bosses in bosses and magic, #1403).
    by_item = defaultdict(list)
    for r in rows:
        by_item[r["item"]].append(r)
    for item, rs in sorted(by_item.items()):
        if len({r["_family"] for r in rs}) > 1 and (len({r["act"] for r in rs}) > 1 or len({r["change"] for r in rs}) > 1):
            where = ", ".join(f"{r['_family']}.csv:{r['_line']} ({r['change']}, act {r['act']})" for r in rs)
            errors.append(f"{item} has rows in two families that disagree: {where}. Keep one")
    # A later glob beats an earlier exact row (later rows win), so an exact cut, hide or merge placed above its mod's
    # catch-all is silently undone, and an exact keep above a cut glob is dead. 85 ids stood that way on 2026-12-01
    # (a Tinkers coin cast was castable again; Monster Expansion's maces and spears were live). Put the exception
    # below the glob, or drop the dead row (#1403).
    hidden = {"cut", "hide", "merge"}
    prefixed = ("mob:", "structure:", "loot:", "recipe:", "mechanic:", "fluid:", "dimension:")
    space = lambda it: it.split(":")[1] if it.startswith(prefixed) and it.count(":") > 1 else it.split(":")[0]
    globs, last_exact = defaultdict(list), {}
    for n, r in enumerate(rows):
        if "*" in r["item"] or "[" in r["item"]:
            globs[space(r["item"])].append((n, r))
        else:
            last_exact[r["item"]] = (n, r)
    for item, (n, r) in sorted(last_exact.items()):
        winner = None
        for gn, g in globs.get(space(item), ()):
            if gn > n and fnmatch.fnmatchcase(item, g["item"]):
                winner = g
        if winner is not None and (r["change"] in hidden) != (winner["change"] in hidden):
            errors.append(f"{r['_family']}.csv:{r['_line']}: {item} is {r['change']} here, but the later glob {winner['item']} "
                          f"({winner['_family']}.csv:{winner['_line']}, {winner['change']}) wins: move this row below it, or drop it")
    import hook_issues  # every hook row cites an open issue, from a saved list (#2644)
    open_issues = hook_issues.load()
    if open_issues is None:
        print("NOTE no tools/progression/open_issues.txt: hook rows' issues not checked (hook_issues.py --refresh)")
    else:
        errors += hook_issues.errors(rows, open_issues)
    for e in errors:
        print("ERROR", e)
    idx = load_index(idx_path)
    fams = families_from_readme()
    print(f"{len(rows)} rows in {len(set(r['_family'] for r in rows))} families; {len(errors)} errors; index {'loaded' if idx else 'missing'}")

    per_id = None
    if idx is not None:
        # later rows win over earlier ones for the same id (specific rows after globs)
        per_id = {}
        for r in rows:
            for i in expand(r["item"], idx):
                per_id[i] = r
        # Only real resource locations go in the tag: one malformed id (a capital, a glob left unexpanded) makes
        # Minecraft drop the whole tag at load, and every cut item shows in the Catalogue again.
        hidden = sorted(i for i, r in per_id.items() if r["change"] in HIDDEN and VALID_ID.fullmatch(i))
        tag = os.path.join(DP, "data/c/tags/item/hidden_from_recipe_viewers.json")
        write_json(tag, {"replace": False, "values": keep_absent(
            idx, per_id, tag, "values", [{"id": i, "required": False} for i in hidden], lambda v: v["id"])})
        # Survival's recipe viewer also hides working Creative supplies. Only explicit Creative
        # gates qualify, never cuts, merged duplicates or incidental mentions in design notes.
        creative = sorted(i for i in hidden if per_id[i]["change"] == "hide"
                          and per_id[i]["gate"].strip().lower() in
                          {"creative", "creative only", "creative or admin only", "creative only (no recipe)"})
        allowed = os.path.join(DP, "data/exile_core/tags/item/creative_only.json")
        write_json(allowed, {"replace": False, "values": keep_absent(
            idx, per_id, allowed, "values", [{"id": i, "required": False} for i in creative], lambda v: v["id"])})
        # A cut item loses every recipe that makes it, by output (#607): survives a mod renaming its recipe ids and
        # catches the second routes no per-id removal named. Only `cut`: a `merge` item's recipes are rewritten to its
        # owner by Almost Unified at runtime, and a `hide` item is kept (creative-only, unreachable, an intermediate).
        cut = sorted(i for i, r in per_id.items() if r["change"] == "cut" and VALID_ID.fullmatch(i))
        cuts_path = os.path.join(DP, "data/exile_core/exile/recipe_rules/ledger_cuts.json")
        cut = keep_absent(idx, per_id, cuts_path, "remove_outputs", cut, lambda v: v)
        write_json(cuts_path, {
            "_comment": "Generated by tools/progression/build.py: every item the ledger cuts loses its recipes by output "
                        "(#607). Do not edit; change the ledger row.",
            "remove_outputs": cut})
        byfam = defaultdict(list)
        for i, r in sorted(per_id.items()):
            e = {"id": i, "act": int(r["act"]) if r["act"].isdigit() else -1, "change": r["change"]}
            for k in ("skill", "level", "station"):
                if r.get(k):
                    e[k] = int(r[k]) if k == "level" else r[k].lower() if k == "skill" else r[k]
            byfam[r["_family"]].append(e)
        for fam, es in byfam.items():
            path = os.path.join(CORE, fam + ".json")
            write_json(path, {
                "_comment": "Generated by tools/progression/build.py from docs/progression/ledger/" + fam + ".csv. Do not edit.",
                "entries": keep_absent(idx, per_id, path, "entries", es, lambda v: v["id"])})
        # coverage
        covered = set(per_id)
        lines = ["# Ledger coverage", "", "Generated by `tools/progression/build.py`. Items and blocks per mod with a ledger row.", "",
                 "| Family | Mod | Ids | Covered | Missing |", "| --- | --- | --- | --- | --- |"]
        cov_path = os.path.join(ROOT, "docs/progression/coverage.md")
        # a partial index keeps the committed line of a family's mod it has no ids for (keep_absent, #1250)
        had = {tuple(c.strip() for c in l.split("|")[1:3]): l for l in
               (open(cov_path, encoding="utf-8").read().splitlines() if idx["missing"] and os.path.exists(cov_path) else [])
               if l.startswith("| ")}
        want = argv[argv.index("--coverage") + 1] if "--coverage" in argv and argv.index("--coverage") + 1 < len(argv) and not argv[argv.index("--coverage") + 1].startswith("--") else None
        for fam, nss in fams.items():
            for ns in nss:
                allids = idx["ids"].get(ns, set())
                if not allids:
                    if (fam, ns) in had:
                        lines.append(had[(fam, ns)])
                    continue
                miss = sorted(allids - covered)
                lines.append(f"| {fam} | {ns} | {len(allids)} | {len(allids) - len(miss)} | {len(miss)} |")
                if "--coverage" in argv and (want is None or want == fam) and miss:
                    print(f"-- {fam}/{ns}: {len(miss)} uncovered: " + " ".join(miss[:400]))
        # a mod in the pack that no family lists is invisible to the rows above, so name it. Our own exile_* mods are
        # under no family on purpose (their rows sit in their topic's family), so each gets an (exile) line (#1325)
        listed = {ns for nss in fams.values() for ns in nss}
        # only installed mod ids: compat lang files also name mods that aren't in the pack
        for ns in sorted((set(idx["ids"]) & idx["mods"]) - listed - LIBRARY_NAMESPACES):
            if not idx["ids"][ns]:
                continue
            ours = ns.startswith("exile_")
            fam = "(exile)" if ours else "(no family)"
            n, miss = len(idx["ids"][ns]), sorted(idx["ids"][ns] - covered)
            lines.append(f"| {fam} | {ns} | {n} | {n - len(miss)} | {len(miss)} |")
            if "--coverage" in argv and want in (None, fam):
                hint = ": " + " ".join(miss[:400]) if ours else "; list it under a family in docs/progression/README.md"
                print(f"-- {fam}/{ns}: {n} ids, {len(miss)} uncovered" + (hint if miss or not ours else ""))
        write_text(cov_path, "\n".join(lines) + "\n")
        # an owner (replaced_by) no row covers reads as Act 0 to every act tool: name each, so none hides (#1318)
        import merge_owners
        for o, rs in merge_owners.unrowed(rows, per_id):
            print(f"NOTE merge owner {o} has no row: named by {len(rs)} row(s), first {rs[0]['_family']}.csv:{rs[0]['_line']}")
        if idx["missing"]:
            print(f"partial index: it lacks {len(idx['missing'])} pack jars ({', '.join(idx['missing'])}); what their "
                  "mods' glob rows generated before is kept as committed, not checked")

    import station_acts  # a station later than its row's act is a wall once enforced (#1341)
    station_holes = station_acts.report(rows, per_id)

    cuts = [r for r in rows if r["change"] in ("cut", "merge")]
    text = ("# Cuts and merges\n\nGenerated by `tools/progression/build.py` from the ledger. Each thing the pack no longer offers, and what does its job.\n\n"
            "| Family | Mod | What | Change | Replaced by | Why |\n| --- | --- | --- | --- | --- | --- |\n")
    for r in cuts:
        what = (r.get("name") or "") + (" " if r.get("name") else "") + "`" + r["item"] + "`"
        text += f"| {r['_family']} | {r['mod']} | {what} | {r['change']} | {r.get('replaced_by', '')} | {r.get('notes', '').replace('|', '/')} |\n"
    index_free = {os.path.join(ROOT, "docs/progression/cuts.md"), os.path.join(MOB_LEVELS, "ledger.json")}
    write_text(os.path.join(ROOT, "docs/progression/cuts.md"), text)
    write_json(os.path.join(MOB_LEVELS, "ledger.json"), mob_level_bands(rows))
    import progression_map  # the map reads the ledger too; it drifted silently while only it wrote itself (#1294)
    for name, text in progression_map.build().items():
        index_free.add(os.path.join(ROOT, "docs/progression/map", name))
        write_text(os.path.join(ROOT, "docs/progression/map", name), text)
    verify, write = "--verify" in argv, "--write" in argv
    if verify and (write or idx is None):
        print("ERROR --verify needs --index DIR (a full content index: tools/progression/index_pack.sh) and no --write")
        sys.exit(2)
    stale = flush(write)
    if write:
        print(f"{len(OUT)} generated files; wrote {len(stale)}")
    else:
        for f in stale:
            print("STALE", f)
        print(f"{len(OUT)} generated files; {len(stale)} differ from a regeneration" + (": run with --write, or tools/progression/regen.sh" if stale else ""))
    free_stale = [f for f in stale if os.path.join(ROOT, f) in index_free] if not write else []
    if free_stale and "--check" in argv:
        print(f"ERROR {len(free_stale)} outputs that need no index are stale: run with --write")
    if ("--check" in argv and (errors or free_stale or station_holes)) or (verify and stale):
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
