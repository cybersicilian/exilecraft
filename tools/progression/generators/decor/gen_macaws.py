#!/usr/bin/env python3
"""Macaw's pass (#570): the ten newer Macaw's mods into the decor ledger, data pack, furniture table and Every Compat.

    python3 tools/progression/generators/decor/gen_macaws.py --index DIR

DIR is a content index built by tools/progression/index_jars.py over a pack-run that has the ten jars. Re-runnable:
it drops its own ledger rows (mod in NS), data pack folders (data/<ns>/ for NS) and table entries, then writes them.

Rules it applies (decor family, wave 3: one block per job, judged by English name; every block gated):
  - Act from inputs. A block unlocks at the latest act among its cheapest recipe's inputs (a fixed point over the
    mod's own intermediates: window bases, prints, small presents). Inputs' acts come from exile/progression/*.json.
  - Station and skill by material: wood at the carpentry bench, stone at the masonry table, metal at the forge,
    cloth at the loom, glass and seasonal bits at the workbench (STATIONS, first match wins).
  - A block with the same English name (any word order) as one the pack already offers is hidden, replaced by it;
    TWINS_KEPT lists name twins that do a different job. HIDE lists duplicates the names miss (Quark's hedges,
    Chipped's carved faces). Pale oak is not in 1.21.1: its blocks have no recipe and are hidden.
  - Recipes: hidden results off (oak templates kept live for Every Compat, as Macaw's Furniture); inputs the pack cut
    or merged swapped (SWAP), hidden Macaw's inputs swapped for what replaces them.
  - Lights score as lamps and Holidays as decor in exile/furniture/; the rest are building blocks.
  - Looks (looks.py, looks.json): a piece that is another look of a job the pack crafts once (Macaw's door styles of
    an oak door, paving patterns of a stone's pavers) is made from that base at a Chipped bench; its recipe is off
    (oak templates kept live for Every Compat) and its row names the bench. gen_looks.py writes the Chipped tags.
Ledger rows are compressed into one catch-all row per mod, one glob per material and exact rows for the rest; the
script expands them back and stops if any id would get a different act, station or change than computed.

Because the local index is not the canonical content index, decor.json and the hidden tag are merged for NS only
(build.py --index with a full index writes the same entries).
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/decor.csv is kept by hand now. A run on 30 Nov deleted 1750 lines in 48 files and failed.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/decor.csv"), "generators/decor/gen_macaws.py")
import csv, fnmatch, glob, io, json, os, re, shutil, sys
from collections import Counter, defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(os.path.dirname(HERE)))
import build, recipe_rules, world  # noqa: E402
sys.path.insert(0, HERE)
import looks  # noqa: E402

ROOT = build.ROOT
LEDGER = os.path.join(build.LEDGER, "decor.csv")
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
HIDDEN_TAG = os.path.join(DP, "c/tags/item/hidden_from_recipe_viewers.json")
EC_ENTRIES = os.path.join(ROOT, "pack/config/everycomp-entries.toml")
EC_HAZARD = os.path.join(ROOT, "pack/config/everycomp-hazardous.toml")
TAG = "#570"
FIELDS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
          "replaced_by", "notes"]
LABEL = {"mcwwindows": "Macaw's Windows", "mcwfences": "Macaw's Fences and Walls", "mcwbridges": "Macaw's Bridges",
         "mcwdoors": "Macaw's Doors", "mcwstairs": "Macaw's Stairs", "mcwpaths": "Macaw's Paths and Pavings",
         "mcwtrpdoors": "Macaw's Trapdoors", "mcwholidays": "Macaw's Holidays", "mcwlights": "Macaw's Lights and Lamps",
         "mcwpaintings": "Macaw's Paintings"}
NS = tuple(LABEL)
NSP = tuple(n + ":" for n in NS)  # id prefixes
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55}
CARP, MASON, FORGE, LOOM, BENCH = ("exile:carpentry_bench", "exile:masonry_table", "exile:forge", "exile:loom",
                                   "exile:workbench")
SKILL = {CARP: "construction", MASON: "construction", FORGE: "smithing", LOOM: "tailoring", BENCH: "construction"}
PLACE = {CARP: "carpentry bench", MASON: "masonry table", FORGE: "forge", LOOM: "loom", BENCH: "workbench"}

WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped",
         "pale_oak"]
STONES = ["stone", "cobblestone", "mossy_cobblestone", "mossy_stone", "stone_brick", "mossy_stone_brick", "granite",
          "diorite", "andesite", "deepslate", "cobbled_deepslate", "deepslate_brick", "deepslate_tile", "sandstone",
          "red_sandstone", "orange_sandstone", "brick", "bricks", "mud_brick", "prismarine", "prismarine_brick",
          "prismarine_bricks", "dark_prismarine", "dark_prismarine_brick", "blackstone", "blackstone_brick",
          "nether_brick", "nether_bricks", "quartz", "end_brick", "end_stone_bricks", "ender_brick"]
COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
           "purple", "blue", "brown", "green", "red", "black"]
MATERIALS = sorted(set(WOODS + STONES + COLOURS + ["iron", "metal", "golden", "copper", "soul", "glass"]),
                   key=lambda m: (len(m), m))

# (namespace or None, regex on the path, station). First match wins; None namespace applies to every mod.
STATIONS = [
    ("mcwholidays", r"leaves|snowy_|pine_|fern|grass|unmeltable|hay|candy_cane", BENCH),
    ("mcwholidays", r"ghost(?!_balloon)|stocking|witch_hat|santa_hat|doormat|scarecrow", LOOM),
    ("mcwholidays", r"gravestone|stone_cross|(ground|sitting)_skeleton", MASON),
    ("mcwholidays", r"pile_of|sled|wooden_cross|standing_(broomstick|rake|shovel)|wheelbarrow", CARP),
    ("mcwholidays", r"cauldron|bell", FORGE),
    ("mcwholidays", r".", BENCH),
    ("mcwlights", r"tiki_torch|ceiling_fan", CARP),
    ("mcwlights", r"_slab$", MASON),
    ("mcwlights", r"street_lamp|lava_lamp", FORGE),
    ("mcwlights", r"lamp$|ceiling_light|rustic_torch", BENCH),
    ("mcwlights", r".", FORGE),
    ("mcwdoors", r"garage|metal|iron|jail|store_door|sliding_glass", FORGE),
    ("mcwwindows", r"(^|_)curtain$", LOOM),
    ("mcwwindows", r"mosaic|one_way", BENCH),
    ("mcwwindows", r"metal|iron|golden|window_(base|bar|half_bar|centre)|^key$|^hammer$", FORGE),
    ("mcwbridges", r"iron|pliers|lantern|torch", FORGE),
    ("mcwbridges", r"glass", BENCH),
    ("mcwfences", r"metal|iron_cheval", FORGE),
    (None, r"^metal|(^|_)(iron|golden|copper)_", FORGE),
    (None, r"(^|_)(%s)(_|$)|log|plank|stem|wooden|rope|print_" % "|".join(WOODS), CARP),
]

# Name twins that do a different job: kept.
TWINS_KEPT = {"mcwlights:framed_torch": "a torch in an iron frame; FramedBlocks' takes a camo",
              "mcwwindows:andesite_pane_window": "an andesite stone frame; Create Deco's is andesite alloy",
              "mcwdoors:oak_swamp_door": "a swamp-pattern oak door; Blooming Nature's is a door of swamp oak wood",
              "mcwtrpdoors:oak_swamp_trapdoor": "a swamp-pattern oak trapdoor; Blooming Nature's is of swamp oak wood",
              "mcwholidays:witch_hat": "a placed decor block; Simple Hats' is worn",
              "mcwholidays:mistletoe": "a hanging decor block; Simple Hats' is worn"}
# Duplicates the names miss: id glob -> (replacement, why). {w} is the wood or leaves in the id.
HIDE = {
    "mcwfences:*_hedge": ("quark:{w}_hedge", "Quark's leaf hedges do this job"),
    "mcwholidays:carved_smile_pumpkin": ("chipped:smiling_carved_pumpkin", "Chipped's carved faces"),
    "mcwholidays:lit_smile_pumpkin": ("chipped:smiling_jack_o_lantern", "Chipped's carved faces"),
    "mcwholidays:carved_*_pumpkin": ("minecraft:carved_pumpkin", "carved faces are Chipped's group on the pumpkin"),
    "mcwholidays:lit_*_pumpkin": ("minecraft:jack_o_lantern", "carved faces are Chipped's group on the lantern"),
    "mcwlights:wall_lantern": ("minecraft:lantern", "Amendments hangs any lantern on a wall"),
    "mcwlights:redstone_lamp_slab": ("light_bulb_addon_create_crafts_and__addions:industrial_lamp",
                                     "the redstone lamp is cut (lamps run on FE)"),
}
# Ian, 2026-11-29 (#594): Stoneworks' pavers are the paving. A Macaw's paving (block, slab, stairs) of a stone Stoneworks
# paves is hidden for its paver; pavings of other stones (brick, mud brick, cobbled deepslate, mossy stone, cobblestone,
# dark prismarine) and every path form stay, since Stoneworks has neither.
PAVED = ("andesite", "blackstone", "deepslate", "diorite", "granite", "red_sandstone", "sandstone", "stone")
PAVING = re.compile(r"^mcwpaths:(%s)_(basket_weave_paving|clover_paving|crystal_floor|diamond_paving|dumble_paving|"
                    r"flagstone|honeycomb_paving|running_bond|square_paving|windmill_weave)(_slab|_stairs)?$"
                    % "|".join(PAVED))
PAVER = {"": "pavers", "_slab": "paver_slab", "_stairs": "paver_stairs"}
# Inputs the pack cut or merged -> what recipes take instead.
SWAP = {"minecraft:redstone_lamp": ("minecraft:glowstone", "the redstone lamp is cut: recipes that took one take "
                                    "glowstone (vanilla ledger)"),
        "minecraft:cauldron": ("exile_core:cauldron", "the pack's only cauldron")}
# Mods Every Compat makes per-wood copies of. A hidden wood piece's entry (its id without the wood) is switched off
# there, so it is not made for modded woods either; hedges are a leaves-type entry.
EC_MODULES = ("mcwdoors", "mcwtrpdoors", "mcwwindows", "mcwfences", "mcwbridges", "mcwstairs", "mcwpaths", "mcwlights")
FURNITURE = {"mcwlights": ("lamp", 2, r"chain$|_slab$"),
             "mcwholidays": ("decor", 1, r"leaves|candy_cane_(block|slab|stairs|slim)|snowy_|unmeltable|^pine_")}
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


# Recipes switched off go straight into the folded rule file (#606), in the form recipe_rules.py fold writes.
RULE_NOTE = ("Generated by tools/progression/recipe_rules.py fold from the progression generators' removals. Edit by "
             "rerunning the generator, then fold.")


def rule_file(ns):
    return os.path.join(recipe_rules.FOLDED, ns + ".json")


def row(**kw):
    r = {k: "" for k in FIELDS}
    r.update({k: str(v) for k, v in kw.items()})
    return r


def names(index_dir):
    out = {}
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        for k, v in json.load(open(f, encoding="utf-8")).get("lang", {}).items():
            p = k.split(".")
            if p[0] in ("block", "item") and len(p) == 3:
                out.setdefault(p[1] + ":" + p[2], v)
    return out


def progression_acts():
    """id -> act (None when hidden, cut or merged) over every exile/progression file except our own NS entries."""
    acts = {}
    for f in glob.glob(os.path.join(CORE, "progression/*.json")):
        for e in json.load(open(f, encoding="utf-8"))["entries"]:
            if not e["id"].startswith(NSP):
                acts[e["id"]] = None if e["change"] in build.HIDDEN else max(e["act"], 0)
    return acts


def offered(idx):
    rows, _ = build.read_rows()
    per = {}
    for r in rows:
        if r["mod"] in NS:
            continue
        for i in build.expand(r["item"], idx):
            if i.startswith(NSP):
                sys.exit(f"{r['_family']}.csv:{r['_line']} ({r['item']}) covers {i}: NS ids must be this script's")
            per[i] = r
    return {i for i, r in per.items() if r["change"] not in build.HIDDEN}


def look_groups(idx, hide):
    """looks.Looks over what the pack offers once `hide` is in."""
    rows, _ = build.read_rows()
    per = {}
    for r in rows:
        if r["mod"] not in NS:
            for i in build.expand(r["item"], idx):
                per[i] = r
    present = {i for v in idx["ids"].values() for i in v}
    live = {i for i in present if (i not in per or per[i]["change"] not in build.HIDDEN) and i not in hide}
    return looks.resolve(present, live)


def look_members(idx, hide):
    """NS id -> its looks.Group."""
    return {m: g for m, g in look_groups(idx, hide).member_of().items() if m.startswith(NSP)}


def look_related(idx):
    """id -> the keys of the looks groups it is in (base or member), before any hide."""
    rel = defaultdict(set)
    for g in look_groups(idx, {}).groups:
        for i in (g.base,) + g.members:
            rel[i].add(g.key)
    return rel


def word_key(n):
    return tuple(sorted(n.lower().replace("-", " ").split()))


def settle(ids, name, live, related=None):
    """id -> (replacement, why) for every Macaw's block the pack does not offer.

    related: id -> the looks groups it is in. Two pieces of one group are looks of a job, not twins."""
    related = related or {}
    by = defaultdict(list)
    for i in live:
        if name.get(i) and not i.startswith(NSP + ("everycomp:",)):
            by[word_key(name[i])].append(i)
    hide = {}
    for i in ids:
        p = i.split(":")[1]
        if re.search(r"(^|_)pale_oak(_|$)", p):
            hide[i] = ("", "pale oak is not in 1.21.1: no recipe")
            continue
        m = PAVING.match(i)
        if m:
            hide[i] = (f"stoneworks:{m.group(1)}_{PAVER[m.group(3) or '']}",
                       "Stoneworks' pavers are the paving (Ian, #594)")
            continue
        for pat, (rep, why) in HIDE.items():
            if fnmatch.fnmatchcase(i, pat):
                w = re.sub(r"_hedge$", "", p)
                hide[i] = (rep.format(w=w), why)
                break
        else:
            twins = sorted(t for t in by.get(word_key(name.get(i, "")), [])
                           if not related.get(t, set()) & related.get(i, set()))
            if twins and i not in TWINS_KEPT:
                hide[i] = (twins[0], f"same name as {twins[0]}, which the pack already offers")
    for i, (rep, _) in hide.items():
        if rep and rep not in live and not rep.startswith("minecraft:"):
            sys.exit(f"{i}: replacement {rep} is not offered")
    return hide


def recipes_out(w, hide, look_ids=frozenset()):
    """Rewrite or switch off NS recipes. Returns ({recipe id: json written}, effective recipes for acts).

    A recipe whose results are all hidden or looks is switched off (a look is made at a Chipped bench instead)."""
    swap = {k: v[0] for k, v in SWAP.items()}
    swap.update({i: rep for i, (rep, _) in hide.items() if rep})
    written, effective = {}, {}
    for rid, j in w.recipes.items():
        if not rid.startswith(NSP) or not isinstance(j, dict):
            continue
        outs, _ = world.recipe_io(j, w)
        if outs and all(o in hide or o in look_ids for o in outs):
            template = re.match(r"[a-z]+:(stripped_)?oak_", rid) and rid.split(":")[0] in EC_MODULES
            if not template:
                written[rid] = OFF
            continue
        text = json.dumps(j)
        new = text
        for old, rep in swap.items():
            new = new.replace(f'"item": "{old}"', f'"item": "{rep}"')
        if new != text:
            written[rid] = json.loads(new)
        effective[rid] = json.loads(new)
    return written, effective


def solve_acts(w, effective, ids, base):
    makes = defaultdict(list)
    for rid, j in effective.items():
        outs, ins = world.recipe_io(j, w)
        for o in outs:
            makes[o].append(ins)
    inf = 99
    cur = {i: inf for i in ids}

    def a_of(x):
        if x in cur:
            return cur[x]
        v = base.get(x, 0)
        return inf if v is None else v

    for _ in range(30):
        changed = False
        for i in ids:
            best = min((max([min([a_of(x) for x in got] or [inf]) for _, got in ins] or [0]) for ins in makes[i]),
                       default=inf)
            if best != cur[i]:
                cur[i], changed = best, True
        if not changed:
            break
    return cur, makes


def station_of(i):
    ns, p = i.split(":")
    for want, rx, st in STATIONS:
        if (want is None or want == ns) and re.search(rx, p):
            return st
    return MASON if ns in ("mcwpaths", "mcwstairs", "mcwfences", "mcwbridges", "mcwwindows") else CARP


def material(p):
    best = ""
    for m in MATERIALS:
        if re.search(rf"(^|_){m}(_|$)", p) and len(m) >= len(best):
            best = m
    return best


def ec_template(i):
    ns, p = i.split(":")
    return ns in EC_MODULES and re.match(r"(stripped_)?oak_", p)


def look_target(i, g, acts, base_acts, name):
    a = acts[g.base] if acts.get(g.base, 99) < 99 else base_acts.get(g.base) or 0
    own = ("its oak recipe stays live as Every Compat's template" if ec_template(i) else "its own recipe is off")
    return dict(act=a, change="recipe", mechanism="datapack", replaced_by="", station=g.bench, skill="construction",
                level=LEVEL[a], gate=f"Another look of a crafted piece (looks.json): made from it at a Chipped bench, "
                                     f"Construction {LEVEL[a]}",
                notes=f"{TAG}: one job, one recipe (looks.py); {own}")


def targets(ids, acts, makes, hide, name, written, mem=None, base_acts=None):
    """id -> the row fields it must end up with."""
    out = {}
    for i in ids:
        if mem and i in mem and i not in hide:
            out[i] = look_target(i, mem[i], acts, base_acts or {}, name)
            continue
        if i in hide:
            rep, why = hide[i]
            out[i] = dict(act=0 if not rep else max(acts[i], 0) if acts[i] < 99 else 0, change="hide",
                          mechanism="datapack", replaced_by=rep, station="", skill="", level="",
                          gate=f"Not offered: {rep} does this job" if rep else "Not offered: no recipe",
                          notes=f"{TAG}: {why}; recipes off")
            continue
        a = acts[i]
        if a >= 99:
            # no recipe of its own (an in-world variant: stripped by an axe, toggled by hand): its material's act
            sib = [acts[j] for j in ids if j not in hide and acts[j] < 99 and j.split(":")[0] == i.split(":")[0]
                   and material(j.split(":")[1]) == material(i.split(":")[1])]
            a = min(sib) if sib else 0
        st = station_of(i)
        changed = any(rid.split(":")[1] == i.split(":")[1] and v is not OFF for rid, v in written.items()
                      if rid.startswith(i.split(":")[0] + ":"))
        out[i] = dict(act=a, change="recipe" if changed else "keep", mechanism="datapack" if changed else "none",
                      replaced_by="", station=st, skill=SKILL[st], level=LEVEL[a],
                      gate=f"Inputs open at Act {a}; at the {PLACE[st]}, {SKILL[st].title()} {LEVEL[a]}",
                      notes=TAG + (": recipe swaps an input the pack cut or hides" if changed else ""))
    return out


KEY = ("act", "change", "replaced_by", "station")


def compress(ns, tgt, name, kinds):
    """Catch-all row, one glob row per material (shortest first, so longer materials win), then exact rows."""
    ids = sorted(tgt)
    k_of = lambda i: tuple(str(tgt[i][k]) for k in KEY)
    rows = []

    def mk(item, t, nm, extra=""):
        return row(mod=ns, item=item, name=nm, kind=kinds.get(item, "block"), act=t["act"], gate=t["gate"],
                   station=t["station"], skill=t["skill"], level=t["level"], change=t["change"],
                   mechanism=t["mechanism"], replaced_by=t["replaced_by"], notes=t["notes"] + extra)

    top = Counter(k_of(i) for i in ids).most_common(1)[0][0]
    first = next(i for i in ids if k_of(i) == top)
    rows.append(mk(f"{ns}:*", dict(tgt[first], notes=TAG), LABEL[ns],
                   ": catch-all; the rows below set each material and every exception"))
    by_mat = defaultdict(list)
    for i in ids:
        by_mat[material(i.split(":")[1])].append(i)
    for m in MATERIALS:
        grp = by_mat.get(m)
        if not grp:
            continue
        kk = Counter(k_of(i) for i in grp).most_common(1)[0][0]
        rep = next(i for i in grp if k_of(i) == kk)
        t = dict(tgt[rep], notes=TAG)
        paths = [i.split(":")[1] for i in grp]
        for pat, test in ((f"{m}_*", lambda p: p.startswith(m + "_")), (f"*_{m}_*", lambda p: f"_{m}_" in p),
                          (f"*_{m}", lambda p: p.endswith("_" + m))):
            if any(test(p) for p in paths):
                rows.append(mk(f"{ns}:{pat}", t, f"{LABEL[ns]}: {m.replace('_', ' ')}"))
    for _ in range(3):
        got = resolve(rows, ids)
        bad = [i for i in ids if got.get(i) != k_of(i)]
        if not bad:
            return rows
        rows += [mk(i, tgt[i], name.get(i, "")) for i in bad]
    sys.exit(f"{ns}: rows do not reproduce the computed acts: {bad[:10]}")


def resolve(rows, ids):
    got = {}
    for r in rows:
        for i in ids:
            if fnmatch.fnmatchcase(i, r["item"]):
                got[i] = tuple(r[k] for k in KEY)
    return got


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def write_ledger(new_rows):
    with open(LEDGER, newline="", encoding="utf-8") as f:
        old = list(csv.DictReader(f))
    buf = io.StringIO()
    wr = csv.DictWriter(buf, fieldnames=FIELDS, lineterminator="\n")
    wr.writeheader()
    wr.writerows([r for r in old if r["mod"] not in NS] + new_rows)
    open(LEDGER, "w", encoding="utf-8").write(buf.getvalue())


def interleave(old, new, key):
    """Merge sorted `new` into `old` without reordering `old` (generated files are not strictly sorted)."""
    out, new = [], sorted(new, key=key)
    for e in old:
        while new and key(new[0]) < key(e):
            out.append(new.pop(0))
        out.append(e)
    return out + new


def merge_generated(tgt):
    """decor.json entries and the hidden tag, for NS ids only (what build.py writes for them)."""
    path = os.path.join(CORE, "progression/decor.json")
    doc = json.load(open(path, encoding="utf-8"))
    es, mine = [e for e in doc["entries"] if not e["id"].startswith(NSP)], []
    for i, t in tgt.items():
        e = {"id": i, "act": int(t["act"]), "change": t["change"]}
        for k in ("skill", "level", "station"):
            if t[k] != "":
                e[k] = int(t[k]) if k == "level" else t[k]
        mine.append(e)
    doc["entries"] = interleave(es, mine, lambda e: e["id"])
    write_json(path, doc)
    tag = json.load(open(HIDDEN_TAG, encoding="utf-8"))
    vals = [v for v in tag["values"] if not v["id"].startswith(NSP)]
    tag["values"] = interleave(vals, [{"id": i, "required": False} for i, t in tgt.items()
                                      if t["change"] in build.HIDDEN], lambda v: v["id"])
    write_json(HIDDEN_TAG, tag)


def furniture(tgt):
    for ns, (cat, value, skip) in FURNITURE.items():
        table = {i: {"category": cat, "value": value + (1 if "chandelier" in i else 0), "room": "any",
                     "act": int(t["act"])}
                 for i, t in sorted(tgt.items()) if i.startswith(ns + ":") and t["change"] not in build.HIDDEN
                 and not re.search(skip, i.split(":")[1])}
        write_json(os.path.join(CORE, f"furniture/{ns}.json"), table)


def ec_entries(hide):
    """ns -> (entry kind, sorted entry names) for hidden pieces of a vanilla wood in an Every Compat module."""
    out = defaultdict(set)
    rx = re.compile(r"^(%s)_(.+)$" % "|".join(sorted(set(WOODS) - {"pale_oak"}, key=len, reverse=True)))
    for i in hide:
        ns, p = i.split(":")
        m = rx.match(p)
        if ns in EC_MODULES and m and "pale_oak" not in p:
            out[ns].add(m.group(2))
    return {ns: ("leaves_type" if ns == "mcwfences" else "wood_type", sorted(e)) for ns, e in sorted(out.items())}


def every_compat(hide):
    """Switch the hidden pieces off in Every Compat (entries and the hazardous blacklist), keeping other lines."""
    EC_OFF = ec_entries(hide)
    begin, end = "# #570 begin (gen_macaws.py)", "# #570 end"
    text = re.sub(rf"\n?{re.escape(begin)}.*?{re.escape(end)}\n", "", open(EC_ENTRIES, encoding="utf-8").read(),
                  flags=re.S)
    block = f"{begin}: Macaw's pieces hidden in the pack (their twins in Chipped, Create and Quark stay)\n"
    for ns, (kind, entries) in EC_OFF.items():
        block += f"[entries.{kind}.{ns}]\n" + "".join(f"\t{e} = false\n" for e in entries)
    open(EC_ENTRIES, "w", encoding="utf-8").write(text.rstrip("\n") + "\n" + block + end + "\n")
    hz = open(EC_HAZARD, encoding="utf-8").read()
    m = re.search(r"(\[entryset\].*?\n[ \t]*blacklist = \[)(.*?)(\])", hz, re.S)
    items = [x for x in re.findall(r'"([^"]+)"', m.group(2)) if not x.startswith(EC_MODULES)]
    items += [f"{ns}:{e}" for ns, (_, entries) in EC_OFF.items() for e in entries]
    body = "".join(f'\n\t\t"{x}",' for x in items).rstrip(",") + "\n\t"
    open(EC_HAZARD, "w", encoding="utf-8").write(hz[:m.start(2)] + body + hz[m.end(2):])


def main(argv):
    if "--index" not in argv:
        sys.exit(__doc__)
    index_dir = argv[argv.index("--index") + 1]
    for ns in NS:  # our own overrides and removal rules go first, so the world below holds the jars' recipes
        shutil.rmtree(os.path.join(DP, ns), ignore_errors=True)
        if os.path.exists(rule_file(ns)):
            os.remove(rule_file(ns))
    idx, w, name = build.load_index(index_dir), world.load(index_dir), names(index_dir)
    ids = sorted(i for ns in NS for i in idx["ids"].get(ns, ()))
    kinds = {}
    for f in glob.glob(os.path.join(index_dir, "mcw-*.json")):
        d = json.load(open(f, encoding="utf-8"))
        kinds.update({i: "item" for i in set(d.get("items", [])) - set(d.get("blocks", []))})
    live = offered(idx)
    hide = settle(ids, name, live, look_related(idx))
    mem = look_members(idx, hide)
    written, effective = recipes_out(w, hide, set(mem))
    base_acts = progression_acts()
    acts, makes = solve_acts(w, effective, ids, base_acts)
    tgt = targets(ids, acts, makes, hide, name, written, mem, base_acts)
    rows = []
    for ns in NS:
        mine = {i: t for i, t in tgt.items() if i.startswith(ns + ":")}
        if mine:
            rows += compress(ns, mine, name, kinds)
    rows.append(row(mod="mcwpaintings", item="mechanic:mcwpaintings_variants", name="Macaw's painting variants",
                    kind="mechanic", act=0, gate="Vanilla's painting (planks and wool at the carpentry bench)",
                    station=CARP, skill="construction", level=1, change="keep", mechanism="none",
                    notes=f"{TAG}: the mod adds painting variants only (no blocks or items); they come up when a painting "
                          "is placed"))
    write_ledger(rows)
    removed = defaultdict(list)
    for rid, j in sorted(written.items()):
        ns, p = rid.split(":", 1)
        if j is OFF:
            removed[ns].append(rid)
        else:
            write_json(os.path.join(DP, ns, "recipe", p + ".json"), j)
    for ns, rids in removed.items():
        write_json(rule_file(ns), {"_comment": RULE_NOTE, "remove": rids})
    merge_generated(tgt)
    furniture(tgt)
    every_compat(hide)
    c = Counter((i.split(":")[0], t["change"]) for i, t in tgt.items())
    print(f"{len(ids)} ids, {len(rows)} rows; {sum(1 for v in written.values() if v is OFF)} recipes off, "
          f"{sum(1 for v in written.values() if v is not OFF)} rewritten")
    print(" ".join(f"{ns}:{ch}={n}" for (ns, ch), n in sorted(c.items())))
    print("acts:", dict(sorted(Counter((i.split(":")[0], t["act"]) for i, t in tgt.items()).items())))
    print(f"{len(mem)} looks made at a Chipped bench (looks.py)")
    for i, (rep, why) in sorted(hide.items()):
        if "pale_oak" not in i:
            print(f"  hide {i} -> {rep} ({why})")


if __name__ == "__main__":
    main(sys.argv[1:])
