#!/usr/bin/env python3
"""Roofing and stone pass (#320): Macaw's Roofs and Stoneworks into the ledger, data pack, Chipped groups and families.

    python3 tools/progression/generators/decor/gen_roofing_stone.py --index DIR
    python3 tools/progression/build.py --index DIR --write # then regenerate the hidden tag and per-act data

DIR is a content index built by tools/progression/index_jars.py over a pack-run with both mods installed.
Re-runnable: it drops the rows, files and tag entries it wrote last time before writing them again.

The rule it applies (decor family, wave 3: one block per job, judged by English name):
  - Stoneworks against a block the pack already offers (Quark's bricks, Create's pillars, Bits 'n' Bobs' and
    Supplementaries' tiles, a Chipped pillar other mods merged into): the block already in the pack wins and
    Stoneworks' copy is hidden, its recipes switched off. Stoneworks cuts everything from the raw stone, so nothing
    it keeps depends on a hidden copy.
  - Chipped's bench copy against a Stoneworks block: Stoneworks wins (a real stonecutter block, with stairs, slabs and
    walls), Chipped's copy is hidden and Stoneworks' block takes its place in the stone's Chipped group.
  - Every kept Stoneworks full block joins its stone's Chipped group: a block's cosmetic variants are one group.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/decor.csv is kept by hand now. It fails on decor.csv as it is now (a row with more fields than columns).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/decor.csv"), "generators/decor/gen_roofing_stone.py")
import csv, glob, io, json, os, re, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(os.path.dirname(HERE)))
import build  # noqa: E402

ROOT = build.ROOT
LEDGER = os.path.join(build.LEDGER, "decor.csv")
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
FAMILIES = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/families/pack.json")
TAG = "#320"  # every row this script writes has notes starting with this
NS = ("mcwroofs", "stoneworks")
FIELDS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
          "replaced_by", "notes"]

# Stone -> (act, Chipped group). Order matters for globs: later rows win, so a name that contains another
# (red_sandstone in *sandstone*, dark_prismarine in *prismarine*) comes after it.
STONES = [("sandstone", 0, "sandstone"), ("red_sandstone", 0, "red_sandstone"), ("andesite", 0, "andesite"),
          ("granite", 0, "granite"), ("diorite", 0, "diorite"), ("calcite", 0, "calcite"), ("tuff", 0, "tuff"),
          ("deepslate", 0, "deepslate"), ("prismarine", 3, "prismarine"),
          ("dark_prismarine", 3, "dark_prismarine"), ("basalt", 4, "basalt"), ("blackstone", 4, "blackstone"),
          ("netherrack", 4, "netherrack"), ("nether_brick", 4, "nether_bricks"), ("quartz", 4, "quartz_block"),
          ("end_stone", 8, "end_stone"), ("purpur", 8, "purpur_block")]
MASON = "exile:masonry_table"
CARPENTER = "exile:carpentry_bench"
GATE_STONE = {0: "Quarried stone cut at the masonry table (Act 0)",
              3: "Prismarine from ocean monuments (Act 3); cut at the masonry table",
              4: "Nether stone, through the Descent (Act 4); cut at the masonry table",
              8: "End stone, from the End (Act 8); cut at the masonry table"}
LEVEL = {0: 1, 1: 5, 3: 15, 4: 22, 8: 55}

WOODS = [(w, 0) for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry",
                          "bamboo")] + [("crimson", 4), ("warped", 4)]
ROOF_STONES = [("cobblestone", 0), ("stone", 0), ("granite", 0), ("diorite", 0), ("andesite", 0),
               ("deepslate", 0), ("sandstone", 0), ("red_sandstone", 0), ("bricks", 0), ("mud_brick", 1),
               ("prismarine_brick", 3), ("dark_prismarine", 3), ("blackstone", 4), ("nether_bricks", 4),
               ("red_nether_bricks", 4)]
THATCH = "quark:thatch"
THATCH_TAG = "c:thatch"  # the pack's one thatch, so recipes name a tag, not a mod's item


def row(**kw):
    r = {k: "" for k in FIELDS}
    r.update({k: str(v) for k, v in kw.items()})
    return r


def names(index_dir):
    """id -> English name, from every jar's lang."""
    out = {}
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        for k, v in json.load(open(f, encoding="utf-8")).get("lang", {}).items():
            p = k.split(".")
            if p[0] in ("block", "item") and len(p) == 3:
                out.setdefault(p[1] + ":" + p[2], v)
    return out


def jar(index_dir, prefix):
    f = [p for p in glob.glob(os.path.join(index_dir, "*.json")) if os.path.basename(p).startswith(prefix)]
    if len(f) != 1:
        sys.exit(f"need exactly one indexed jar starting with {prefix!r} in {index_dir}")
    return json.load(open(f[0], encoding="utf-8"))


def offered(idx):
    """id -> ledger row for every id the ledger still offers, ignoring this script's own rows."""
    rows, _ = build.read_rows()
    per_id, targets = {}, set()
    for r in rows:
        if r["mod"] in NS or r.get("notes", "").startswith(TAG):
            continue
        for i in build.expand(r["item"], idx):
            per_id[i] = r
        if r.get("replaced_by"):
            targets.add(r["replaced_by"])
    return {i: r for i, r in per_id.items() if r["change"] not in build.HIDDEN}, targets


def stone_of(path):
    best = None
    for s, act, group in STONES:
        if re.search(rf"(^|_){s}(_|$)", path) and (best is None or len(s) >= len(best[0])):
            best = (s, act, group)
    if best is None and re.match(r"(cracked_)?stone_", path):
        best = ("stone", 0, "stone")
    return best


def settle(sw_ids, name, live, merge_targets):
    """Return (hidden stoneworks id -> survivor, hidden chipped id -> stoneworks id)."""
    by_name = defaultdict(list)
    for i in live:
        if name.get(i) and not i.startswith(("stoneworks:", "everycomp:")):
            by_name[name[i].lower()].append(i)
    hide_sw, hide_chipped = {}, {}
    for i in sw_ids:
        twins = sorted(by_name.get(name.get(i, "").lower(), []))
        real = [t for t in twins if not t.startswith("chipped:")]
        chip = [t for t in twins if t.startswith("chipped:")]
        if real:
            hide_sw[i] = real[0]
        elif any(c in merge_targets for c in chip):
            hide_sw[i] = next(c for c in chip if c in merge_targets)
        else:
            for c in chip:
                hide_chipped[c] = i
    return hide_sw, hide_chipped


def stoneworks_rows(sw_ids, name, hide_sw, hide_chipped):
    rows = []
    for s, act, _ in STONES:
        rows.append(row(mod="stoneworks", item=f"stoneworks:*{s}*", name=f"Stoneworks {s.replace('_', ' ')}",
                        kind="block", act=act, gate=GATE_STONE[act], station=MASON, skill="construction",
                        level=LEVEL[act], change="keep", mechanism="none",
                        notes=f"{TAG}: cobbled, bricks, tiles, pillars, shingles, pavers and plates with stairs, slabs"
                              " and walls, stonecut from the raw stone; full blocks are in the stone's Chipped group"))
    rows.append(row(mod="stoneworks", item="stoneworks:stone_*", name="Stoneworks stone", kind="block", act=0,
                    gate=GATE_STONE[0], station=MASON, skill="construction", level=1, change="keep",
                    mechanism="none", notes=f"{TAG}: stone tiles, pillar, shingles, pavers and plates"))
    rows.append(row(mod="stoneworks", item="stoneworks:cracked_stone_tiles", name="Cracked Stone Tiles",
                    kind="block", act=0, gate=GATE_STONE[0], station=MASON, skill="construction", level=1,
                    change="keep", mechanism="none", notes=f"{TAG}"))
    covered = set()
    for r in rows:
        covered.update(i for i in sw_ids if re.fullmatch(r["item"].replace("*", ".*"), i))
    missing = sorted(set(sw_ids) - covered)
    if missing:
        sys.exit(f"stoneworks ids no row covers: {missing}")
    for i, survivor in sorted(hide_sw.items()):
        st = stone_of(i.split(":")[1])
        rows.append(row(mod="stoneworks", item=i, name=name.get(i, ""), kind="block", act=st[1] if st else 0,
                        gate=f"Not offered: {survivor} does this job", change="hide", mechanism="datapack",
                        replaced_by=survivor,
                        notes=f"{TAG}: same name as a block already in the pack, which stays; recipes off"))
    for c, sw in sorted(hide_chipped.items()):
        st = stone_of(c.split(":")[1])
        rows.append(row(mod="chipped", item=c, name=name.get(c, ""), kind="block", act=st[1] if st else 0,
                        gate=f"Not offered: an exact-name copy of {sw}", change="hide", mechanism="datapack",
                        replaced_by=sw,
                        notes=f"{TAG}: Chipped's bench copy of a Stoneworks block; {sw} takes its place in the group"))
    return rows


def roof_rows():
    rows = []
    def add(item, nm, act, gate, station=MASON, change="keep", mech="none", note=""):
        rows.append(row(mod="mcwroofs", item=item, name=nm, kind="block", act=act, gate=gate, station=station,
                        skill="construction", level=LEVEL[act], change=change, mechanism=mech,
                        notes=f"{TAG}: {note}" if note else TAG))
    for w, act in WOODS:
        where = "Nether wood, through the Descent (Act 4); " if act else ""
        add(f"mcwroofs:{w}_*", f"Macaw's {w.replace('_', ' ')} roofs", act,
            f"{where}logs or planks and sticks at the carpentry bench", CARPENTER,
            note="roof, steep, lower, upper, top and attic shapes; log and planks sets")
    for s, act in ROOF_STONES:
        add(f"mcwroofs:{s}_*", f"Macaw's {s.replace('_', ' ')} roofs", act,
            GATE_STONE.get(act, "Mud bricks (Act 1); cut at the masonry table"), note="stonecut from the block")
    for c in ("black", "gray", "light_gray", "white"):
        add(f"mcwroofs:{c}_*", f"Macaw's {c.replace('_', ' ')} roofs", 0,
            "Dyed terracotta cut at the masonry table", note="the plain clay-tile roofs")
    add("mcwroofs:base_*", "Macaw's terracotta roofs", 0, "Terracotta cut at the masonry table")
    add("mcwroofs:grass_*", "Macaw's sod roofs", 0, "A grass block cut at the masonry table")
    add("mcwroofs:*_terracotta_*", "Macaw's terracotta roofs", 0, "Dyed terracotta cut at the masonry table",
        note="16 colours")
    add("mcwroofs:*_concrete_*", "Macaw's concrete roofs", 0, "Concrete cut at the masonry table",
        note="16 colours")
    add("mcwroofs:*_striped_awning", "Striped awnings", 0, "Carpets at the loom bench", "exile:loom",
        note="decor over shop counters and windows")
    add("mcwroofs:rain_gutter", "Rain gutter", 1, "Iron nuggets at the forge (Act 1)", "exile:forge",
        note="fills with rain; dyed gutter bases and middles from it")
    add("mcwroofs:gutter_*", "Gutter bases and middles", 1, "Rain gutters, dyed at the workbench",
        "exile:workbench")
    add("mcwroofs:thatch_*", "Macaw's thatch roofs", 0, "Thatch (c:thatch, Quark's) and sticks at the carpentry bench",
        CARPENTER, "recipe", "datapack", f"one thatch: the roof shapes take #{THATCH_TAG} ({THATCH}) instead of a hay bale")
    rows.append(row(mod="mcwroofs", item="mcwroofs:roofing_hammer", name="Roofing Hammer", kind="item", act=1,
                    gate="Iron at the forge (Act 1)", station="exile:forge", skill="smithing", level=5,
                    change="keep", mechanism="none", notes=f"{TAG}: turns a placed roof to its other shapes"))
    return rows


def write_ledger(new_rows):
    with open(LEDGER, newline="", encoding="utf-8") as f:
        old = list(csv.DictReader(f))
    keep = [r for r in old if r["mod"] not in NS and not (r.get("notes") or "").startswith(TAG)]
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=FIELDS, lineterminator="\n")
    w.writeheader()
    w.writerows(keep + new_rows)
    open(LEDGER, "w", encoding="utf-8").write(buf.getvalue())


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def write_recipes(sw, roofs, hide_sw):
    off = {"neoforge:conditions": [{"type": "neoforge:false"}]}
    out_dir = os.path.join(DP, "stoneworks/recipe")
    for f in glob.glob(os.path.join(out_dir, "*.json")):
        os.remove(f)
    n = 0
    for rid, rec in sw["recipes"].items():
        if (rec.get("result") or {}).get("id") in hide_sw:
            write_json(os.path.join(out_dir, rid.split(":")[1] + ".json"), off)
            n += 1
    for rid, rec in roofs["recipes"].items():
        if rid.startswith("mcwroofs:thatch_"):
            text = json.dumps(rec).replace('{"item": "minecraft:hay_block"}', f'{{"tag": "{THATCH_TAG}"}}')
            write_json(os.path.join(DP, "mcwroofs/recipe", rid.split(":")[1] + ".json"), json.loads(text))
    ns, path = THATCH_TAG.split(":")
    write_json(os.path.join(DP, ns, "tags/item", path + ".json"), {"replace": False, "values": [THATCH]})
    return n


def chipped_groups(sw_ids, hide_sw, hide_chipped, chipped_jar):
    """Rewrite each stone's Chipped group (block and item tags): hidden copies out, kept Stoneworks blocks in."""
    full = [i for i in sw_ids if i not in hide_sw and not re.search(r"_(stairs|slab|wall)$", i)]
    joins = defaultdict(list)
    for i in full:
        st = stone_of(i.split(":")[1])
        joins[st[2] if st else "stone"].append(i)
    for group, ids in sorted(joins.items()):
        for kind in ("block", "item"):
            path = os.path.join(DP, f"chipped/tags/{kind}/{group}.json")
            if os.path.exists(path):
                tag = json.load(open(path, encoding="utf-8"))
            else:
                tag = {"replace": True, "values": list(chipped_jar["tags"].get(f"chipped:{kind}/{group}", []))}
            vals = [v for v in tag["values"] if not (isinstance(v, str) and v.startswith("stoneworks:"))]
            vals = [v for v in vals if v not in hide_chipped] + sorted(ids)
            write_json(path, {"replace": True, "values": vals})
    return {g: len(v) for g, v in joins.items()}


def first(cands, live_or_sw):
    return next((c for c in cands if c in live_or_sw), None)


def families(live, sw_kept):
    """Fill the stone family's members from what the pack offers after this pass; add shingles and roofs."""
    have = set(live) | set(sw_kept)
    fam = json.load(open(FAMILIES, encoding="utf-8"))
    stone = fam["families"]["stone"]
    if "shingles" not in stone["required"]:
        stone["required"].insert(stone["required"].index("pillar") + 1, "shingles")
    wood = fam["families"]["wood"]
    if "roof" not in wood["required"]:
        wood["required"].insert(wood["required"].index("macaw_furniture") + 1, "roof")
    for s, members in stone["variants"].items():
        mc, sw = "minecraft:", "stoneworks:"
        c = {
            "raw": [mc + s],
            "cobbled": [f"{mc}cobbled_{s}", f"{sw}cobbled_{s}"],
            "polished": [f"{mc}polished_{s}", f"{sw}polished_{s}", f"quark:polished_{s}"],
            "bricks": [f"{mc}{s}_bricks", f"{mc}polished_{s}_bricks", f"{sw}{s}_bricks", f"quark:{s}_bricks"],
            "cracked_bricks": [f"{mc}cracked_{s}_bricks", f"{mc}cracked_polished_{s}_bricks",
                               f"{sw}cracked_{s}_bricks"],
            "mossy_bricks": [f"{sw}mossy_{s}_bricks"],
            "tiles": [f"{mc}{s}_tiles", f"{sw}{s}_tiles", f"bits_n_bobs:{s}_tiles", f"supplementaries:{s}_tile"],
            "pillar": [f"create:{s}_pillar", f"{sw}{s}_pillar", f"chipped:{s}_pillar"],
            "shingles": [f"{sw}{s}_shingles"],
            "chiseled": [f"{mc}chiseled_{s}", f"{mc}chiseled_polished_{s}", f"{mc}chiseled_{s}_bricks",
                         f"{sw}chiseled_{s}", f"quark:chiseled_{s}_bricks"],
            "stairs": [f"{mc}{s}_stairs", f"{mc}cobbled_{s}_stairs", f"{sw}cobbled_{s}_stairs"],
            "slab": [f"{mc}{s}_slab", f"{mc}cobbled_{s}_slab", f"{sw}cobbled_{s}_slab"],
            "wall": [f"{mc}{s}_wall", f"{mc}cobbled_{s}_wall", f"{sw}cobbled_{s}_wall"],
            "create_cut": [f"create:cut_{s}"],
        }
        m = {}
        for key in stone["required"]:
            if key == "chisel_variants":
                m[key] = {"item": f"minecraft:{s}", "tags": [f"chipped:{s}"]}
                continue
            got = first(c.get(key, []), have)
            if got:
                m[key] = {"item": got}
        members["members"] = m
    write_json(FAMILIES, fam)
    return {s: sorted(set(stone["required"]) - set(v["members"])) for s, v in stone["variants"].items()}


def main(argv):
    if "--index" not in argv:
        sys.exit(__doc__)
    index_dir = argv[argv.index("--index") + 1]
    idx = build.load_index(index_dir)
    name = names(index_dir)
    sw, roofs = jar(index_dir, "Stoneworks"), jar(index_dir, "mcw-roofs")
    chipped_jar = jar(index_dir, "chipped")
    sw_ids = sorted(sw["items"])
    live, merge_targets = offered(idx)
    hide_sw, hide_chipped = settle(sw_ids, name, live, merge_targets)
    new_rows = roof_rows() + stoneworks_rows(sw_ids, name, hide_sw, hide_chipped)
    write_ledger(new_rows)
    n = write_recipes(sw, roofs, hide_sw)
    groups = chipped_groups(sw_ids, hide_sw, hide_chipped, chipped_jar)
    live_after = {i for i in live if i not in hide_chipped}
    gaps = families(live_after, [i for i in sw_ids if i not in hide_sw])
    print(f"{len(new_rows)} rows; {len(hide_sw)} Stoneworks copies hidden ({n} recipes off); "
          f"{len(hide_chipped)} Chipped copies hidden; Chipped groups joined: {groups}")
    for i, s in sorted(hide_sw.items()):
        print(f"  hide {i} -> {s}")
    for c, s in sorted(hide_chipped.items()):
        print(f"  hide {c} -> {s}")
    print("stone family gaps after the pass:", {k: v for k, v in gaps.items() if v})


if __name__ == "__main__":
    main(sys.argv[1:])
