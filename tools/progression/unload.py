#!/usr/bin/env python3
"""Find what still loads though the ledger puts it outside progression, and keep Every Compat from copying it (#1105).

    python3 tools/progression/unload.py [--index DIR] [--mods DIR ...] [--write | --check]
    python3 tools/progression/unload.py --keep-reached FILE   # add an audit run's ids to `keep` (#1297)

Hidden and cut content costs as much as live content: its blocks, block states, items, models, recipes and worldgen
sit in the heap and on disk (#1047). Reads the ledger the way build.py does (the last row for an id wins) and reports:

  1. Jars to drop. A pack jar whose every item and block is cut or merged, with no live mechanic or recipe row for its
     mod, that no kept mod requires. Remove it with `packwiz remove` and move its ROSTER line to "Not added on
     purpose". A library that only dropped jars required is listed too. Dependencies come from the installed jars
     (--mods, default PACK_RUN/server/mods and PACK_RUN/client/mods).
  2. Every Compat. It copies a module's wood blocks onto every modded wood, so a cut original is cut for every wood:
     the entry sets whose vanilla-wood originals are all cut or hidden, and the wood types whose planks are cut,
     hidden or merged. --write puts both in pack/config/everycomp-hazardous.toml between the `unload.py` markers.
  3. Cut ids in kept mods. Most mods only hide; Exile Compat leaves the blocks and items listed here unregistered
     (unload.CutIds, #1106) and Mystical Agriculture's cut crops out of its crop map (unload.CutCropsPlugin, #1231).
     --write puts the lists in pack/config/exile_compat/unload.json; its `enabled` list, the namespaces actually pruned,
     is kept by hand (a mod goes in once a boot shows it starts without its cut ids) and survives regeneration.
     So does `keep`: ns:path ids that stay registered because their own mod's code reaches them (#1297). An audit run
     (-Dexile.unload.audit=true, unload.CutAudit) writes them to config/exile_compat/unload-reached.txt, and
     --keep-reached FILE adds that file's ids to `keep`.

--check writes nothing and exits 1 while a jar to drop is still in pack/mods or the Every Compat section is stale.
A jar is out only when every id is cut or merged (a hidden id can be an intermediate or a world block). For Every
Compat an original is out when it is cut, or hidden with a `replaced_by`; a wood type also when its planks are merged.
"""
import glob, json, os, re, sys, tomllib, zipfile, io
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build  # noqa: E402
from repo_paths import CONTENT_INDEX, PACK_RUN, REPO  # noqa: E402

PACK_MODS = os.path.join(REPO, "pack/mods")
HAZARDOUS = os.path.join(REPO, "pack/config/everycomp-hazardous.toml")
JAR_OUT = {"cut", "merge"}              # an id the pack no longer offers in any form
VANILLA_WOODS = ["dark_oak", "pale_oak", "oak", "spruce", "birch", "jungle", "acacia", "mangrove", "cherry",
                 "bamboo", "crimson", "warped"]
# Namespaces that are not Every Compat modules even though their ids name vanilla woods.
NOT_MODULES = {"minecraft", "everycomp", "chipped"}
BEGIN, END = "# unload.py begin (generated from the ledger, #1105)", "# unload.py end"
# Exile Compat's registration filter (#1106, #1231): cut ids per namespace, Mystical Agriculture's cut crops, and the
# hand-kept `enabled` namespaces. The pack ships it to server and client alike, so both build the same registries.
UNLOAD = os.path.join(REPO, "pack/config/exile_compat/unload.json")


def dispositions(idx):
    rows, errors = build.read_rows()
    per = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            per[i] = r
    return rows, per


def jars_in_pack():
    """jar filename -> pw.toml slug, for every jar packwiz installs."""
    out = {}
    for f in glob.glob(os.path.join(PACK_MODS, "*.pw.toml")):
        with open(f, "rb") as fh:
            out[tomllib.load(fh).get("filename", "")] = os.path.basename(f)[:-len(".pw.toml")]
    return out


def read_jar_mods(dirs):
    """modId -> {"jar": filename, "deps": [required modIds]}, nested jars included."""
    mods = {}

    def read(z, jar):
        for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
            if name not in z.namelist():
                continue
            try:
                t = tomllib.loads(z.read(name).decode("utf-8", "replace"))
            except tomllib.TOMLDecodeError:
                break
            deps = t.get("dependencies", {}) if isinstance(t.get("dependencies"), dict) else {}
            for m in t.get("mods", []):
                mid = m.get("modId")
                req = [d.get("modId") for d in deps.get(mid, [])
                       if str(d.get("type", "required" if d.get("mandatory", True) else "optional")).lower()
                       in ("required", "true")]
                mods.setdefault(mid, {"jar": jar, "deps": req})
            break
        for n in z.namelist():
            if n.startswith("META-INF/jarjar/") and n.endswith(".jar"):
                try:
                    read(zipfile.ZipFile(io.BytesIO(z.read(n))), jar)
                except zipfile.BadZipFile:
                    pass

    for d in dirs:
        for j in sorted(glob.glob(os.path.join(d, "*.jar"))):
            try:
                read(zipfile.ZipFile(j), os.path.basename(j))
            except zipfile.BadZipFile:
                pass
    return mods


def read_index(index_dir):
    """(jar filename -> the namespaces its items and blocks register under, every block id)."""
    jars, blocks = defaultdict(set), set()
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            continue
        blocks.update(b for b in d.get("blocks", []) if ":" in b)
        for i in d.get("items", []) + d.get("blocks", []):
            if ":" in i:
                jars[d.get("jar", "")].add(i.split(":")[0])
    return jars, blocks


def ours(item):
    """A `recipe:ns:path` row our own data packs serve (datapacks/*/data/ns/recipe/path.json, globs allowed) needs no
    jar: Chromatic Return's create:mixing recipes make Create's refined radiance without Chromatic Return, and Create
    Stuff Additions' haunting and filling recipes use only Create's and vanilla's types (#1106)."""
    if not item.startswith("recipe:"):
        return False
    ns, _, path = item[len("recipe:"):].partition(":")
    return bool(glob.glob(os.path.join(REPO, "datapacks", "*", "data", ns, "recipe", path + ".json")))


def jars_to_drop(idx, rows, per, jar_ns, mod_dirs):
    in_pack = jars_in_pack()
    mods = read_jar_mods(mod_dirs)
    modids = defaultdict(set)
    for m, v in mods.items():
        modids[v["jar"]].add(m)
    ns_ids = defaultdict(set)
    for ns, ids in idx["ids"].items():
        ns_ids[ns] |= ids
    live_rows = defaultdict(list)  # mod -> rows that keep a mechanic, recipe, loot or the like
    for r in rows:
        if r["item"].startswith(build.PREFIXES) and r["change"] not in JAR_OUT and not ours(r["item"]):
            live_rows[r["mod"]].append(r["item"])
    out_jars = {}
    all_modids = set(mods)
    for jar, nss in jar_ns.items():
        if jar not in in_pack:
            continue
        # judge a jar on its own namespaces: Mixed Casing also registers a few create: ids
        nss = {n for n in nss if n in modids[jar] or n not in all_modids} or nss
        ids = set().union(*(ns_ids[n] for n in nss))
        # the ledger's mod column is a mod id or a namespace (immersive_portals_core registers immersive_portals:)
        if ids and all(per.get(i, {}).get("change") in JAR_OUT for i in ids) \
                and not any(live_rows[n] for n in nss | modids[jar]):
            out_jars[jar] = sorted(nss)
    dropping = {m for m, v in mods.items() if v["jar"] in out_jars}
    users = defaultdict(set)
    for m, v in mods.items():
        for d in v["deps"]:
            users[d].add(m)
    # A jar a kept mod requires stays; a library only dropped jars require goes with them. Repeat until stable.
    changed = True
    while changed:
        changed = False
        for m in sorted(dropping):
            keepers = users[m] - dropping
            if keepers and mods[m]["jar"] in out_jars:
                out_jars.pop(mods[m]["jar"])
                dropping -= {x for x, v in mods.items() if v["jar"] == mods[m]["jar"]}
                changed = True
        for m, v in mods.items():
            if m not in dropping and users[m] and not users[m] - dropping and v["jar"] in in_pack:
                out_jars.setdefault(v["jar"], [f"library: only {', '.join(sorted(users[m]))} required it"])
                dropping.add(m)
                changed = True
    return {in_pack[j]: why for j, why in out_jars.items()} if mods else {}


def entry_key(path):
    """chair from oak_chair, stripped_chair from stripped_oak_chair: Every Compat's entry-set name."""
    for w in VANILLA_WOODS:
        m = re.search(rf"(^|_){w}(_|$)", path)
        if m:
            return (path[:m.start()] + ("_" if m.start() and m.end() < len(path) else "") + path[m.end():]).strip("_")
    return None


def replaced(r, merge_ok=False):
    """Out of progression: cut, merged into another item, or hidden in favour of a named replacement. A hide with
    nothing replacing it (a world-only block such as a Dynamic Trees branch, a creative block, structure wood) stays."""
    return r["change"] == "cut" or (merge_ok and r["change"] == "merge") or \
        (r["change"] == "hide" and bool(r.get("replaced_by")))


# Entry sets that are items, which this tool cannot see (it reads blocks): Every Compat builds Twilight's hollow log
# item from its three hollow log blocks with no null check, so the item's set must be blacklisted with them (#1591).
# Entry sets where an original merged into another mod's block counts as out. Not the rule in general: Quark's
# vertical planks are merged into Chipped's for vanilla woods, and Every Compat's copies are what modded woods have.
# Twilight's hollow logs: seven woods hidden for Quark's, mangrove merged into it (#1591).
MERGED_IS_OUT = {"twilightforest:hollow_log_horizontal", "twilightforest:hollow_log_vertical",
                 "twilightforest:hollow_log_climbable"}
WITH_BLOCK_SETS = {"twilightforest:hollow_log": ("twilightforest:hollow_log_horizontal", "twilightforest:hollow_log_vertical",
                                                 "twilightforest:hollow_log_climbable")}


def everycomp(per, blocks, live_ns):
    """Every Compat copies wood blocks a module has in several vanilla woods; an entry set is out when every
    vanilla-wood original is out, and a wood type is out when its planks are."""
    sets = defaultdict(list)
    for i, r in per.items():
        ns, _, path = i.partition(":")
        key = entry_key(path) if ns in live_ns and ns not in NOT_MODULES and i in blocks else None
        if key and not key.startswith("pale"):
            sets[f"{ns}:{key}"].append(replaced(r, merge_ok=f"{ns}:{key}" in MERGED_IS_OUT))
    entries = {k for k, v in sets.items() if len(v) >= 3 and all(v)}
    for item_set, block_sets in WITH_BLOCK_SETS.items():   # an item's set goes with the block sets it is built from
        if all(b in entries for b in block_sets):
            entries.add(item_set)
    entries = sorted(entries)
    woods = sorted({i[:-len("_planks")] for i, r in per.items()
                    if i.endswith("_planks") and ":" in i and not i.split(":")[1].startswith("vertical_")
                    and i.split(":")[0] in live_ns and replaced(r, merge_ok=True)})
    return entries, woods


def cut_ids(per, ids, live_ns):
    """namespace -> sorted paths the ledger cuts or merges, for every namespace a pack jar registers except vanilla's
    and our own (whose content the ledger does not cut by refusal)."""
    out = defaultdict(list)
    for i in sorted(ids):
        ns, _, path = i.partition(":")
        if ns in live_ns and ns != "minecraft" and not ns.startswith("exile") \
                and per.get(i, {}).get("change") in JAR_OUT:
            out[ns].append(path)
    return dict(sorted(out.items()))


def ma_crops(per, ids):
    """Mystical Agriculture crops whose crop block, essence and seeds are all cut or merged: CutCropsPlugin removes
    them from MA's crop map, so none of the three is registered."""
    out = []
    for i in sorted(ids):
        if i.startswith("mysticalagriculture:") and i.endswith("_crop"):
            base = i[:-len("_crop")]
            three = [x for x in (i, base + "_essence", base + "_seeds") if x in ids]
            if all(per.get(x, {}).get("change") in JAR_OUT for x in three):
                out.append(base)
    return out


def write_section(text, table, values, why):
    """Replace (or add) the generated block inside `[table]`'s `blacklist = [...]` (comment lines skipped)."""
    m = re.search(rf"^\[{re.escape(table)}\]\n(?:[ \t]*(?:#.*)?\n)*[ \t]*blacklist = \[((?:\n[^\]\n]*)*?)\n?[ \t]*\]",
                  text, re.M)
    if not m:
        raise SystemExit(f"{HAZARDOUS}: no [{table}] blacklist")
    lines = [l for l in m.group(1).split("\n") if l.strip()]
    at = len(lines)  # the block stays where it is, so hand entries added after it keep their place
    if BEGIN in "\n".join(lines):
        at = next(i for i, l in enumerate(lines) if BEGIN in l)
        z = next(i for i, l in enumerate(lines) if END in l)
        lines = lines[:at] + lines[z + 1:]
    lines = [l if l.rstrip().endswith(",") or l.strip().startswith("#") else l.rstrip() + "," for l in lines]
    values = [v for v in values if not any(f'"{v}"' in l for l in lines)]  # a hand-written entry stays as written
    block = [f"\t\t{BEGIN}", f"\t\t# {why}"] + [f'\t\t"{v}",' for v in values] + [f"\t\t{END}"]
    body = "\n" + "\n".join(lines[:at] + block + lines[at:]) + "\n\t"
    return text[:m.start(1)] + body + text[m.end(1):].lstrip("\n \t")


def keep_reached(path):
    """Add the ids of an audit run's unload-reached.txt (`ns:path<TAB>caller` per line) to unload.json's `keep`."""
    with open(path, encoding="utf-8") as f:
        found = {line.split("\t", 1)[0].strip() for line in f if line.strip() and not line.startswith("#")}
    with open(UNLOAD, encoding="utf-8") as f:
        data = json.load(f)
    keep = set(data.get("keep", []))
    new = sorted(found - keep)
    data["keep"] = sorted(keep | found)
    order = ["_comment", "enabled", "keep", "cut", "crops"]  # the layout main() writes
    data = {k: data[k] for k in order if k in data} | {k: v for k, v in data.items() if k not in order}
    with open(UNLOAD, "w", encoding="utf-8") as f:
        f.write(json.dumps(data, indent=1) + "\n")
    print(f"keep: {len(new)} ids added from {path} ({len(keep | found)} kept)")
    for i in new:
        print(f"  {i}")
    return 0


def main(argv):
    if "--keep-reached" in argv:
        return keep_reached(argv[argv.index("--keep-reached") + 1])
    index_dir = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    mod_dirs = [argv[i + 1] for i, a in enumerate(argv) if a == "--mods"] or \
        [os.path.join(PACK_RUN, "server/mods"), os.path.join(PACK_RUN, "client/mods")]
    idx = build.load_index(index_dir)
    if idx is None:
        raise SystemExit(f"no content index at {index_dir} (tools/progression/index_pack.sh)")
    rows, per = dispositions(idx)
    jar_ns, blocks = read_index(index_dir)
    bad = 0

    drop = jars_to_drop(idx, rows, per, jar_ns, mod_dirs)
    print(f"Jars outside progression still in pack/mods: {len(drop)}")
    for slug, why in sorted(drop.items()):
        print(f"  {slug}: {', '.join(why)}")
    bad += len(drop)

    in_pack = jars_in_pack()
    live_ns = set().union(*(nss for jar, nss in jar_ns.items() if jar in in_pack))
    entries, woods = everycomp(per, blocks, live_ns)
    text = open(HAZARDOUS, encoding="utf-8").read()
    new = write_section(text, "entryset", entries,
                        "Entry sets whose vanilla-wood originals the ledger cuts, or hides for a named replacement")
    new = write_section(new, "woodtype", woods,
                        "Wood types whose planks the ledger cuts, merges, or hides for a named replacement")
    print(f"Every Compat: {len(entries)} entry sets and {len(woods)} wood types out of progression"
          f"{'' if new == text else ' (section ' + ('written' if '--write' in argv else 'stale') + ')'}")
    if new != text:
        if "--write" in argv:
            open(HAZARDOUS, "w", encoding="utf-8").write(new)
        else:
            bad += 1
    all_ids = set().union(*idx["ids"].values())
    have = open(UNLOAD, encoding="utf-8").read() if os.path.exists(UNLOAD) else ""
    enabled = json.loads(have).get("enabled", []) if have else []
    keep = json.loads(have).get("keep", []) if have else []  # by hand: cut ids an enabled mod's own code reaches (#1297)
    cut, crops = cut_ids(per, all_ids, live_ns), ma_crops(per, all_ids)
    want = json.dumps({
        "_comment": "cut and crops: generated by tools/progression/unload.py from the ledger (#1106). enabled: by hand, "
                    "the namespaces Exile Compat prunes; add a mod once a boot shows it starts without its cut ids. "
                    "keep: by hand (or unload.py --keep-reached after an audit run), ns:path ids that stay registered "
                    "because their own mod's code reaches them (#1297).",
        "enabled": enabled, "keep": keep, "cut": cut, "crops": crops}, indent=1) + "\n"
    kept = {(ns, path) for ns, _, path in (k.partition(":") for k in keep)}
    pruned = sum(1 for n in enabled for p in cut.get(n, []) if (n, p) not in kept)
    print(f"Cut ids in kept mods: {sum(map(len, cut.values()))} in {len(cut)} namespaces, {len(crops)} Mystical "
          f"Agriculture crops; {len(enabled)} namespaces enabled ({pruned} ids pruned)"
          f"{'' if want == have else ' (list ' + ('written' if '--write' in argv else 'stale') + ')'}")
    if want != have:
        if "--write" in argv:
            os.makedirs(os.path.dirname(UNLOAD), exist_ok=True)
            open(UNLOAD, "w", encoding="utf-8").write(want)
        else:
            bad += 1
    return 1 if bad and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
