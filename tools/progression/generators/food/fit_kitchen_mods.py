#!/usr/bin/env python3
"""Fit Expanded Delight and Kaleidoscope Cookery into the food family (#590). Safe to re-run.

    python3 tools/progression/generators/food/fit_kitchen_mods.py --index DIR

DIR is a content index (tools/progression/index_pack.sh). Writes:
  - data pack recipe switch-offs, rewrites and moved recipes under datapacks/exile-progression/data/
    (kaleidoscope_cookery, expandeddelight, farmersdelight, minecraft and create namespaces), and two tags;
  - the food ledger rows of both mods: every row of docs/progression/ledger/food.csv whose mod is one of the two is
    replaced (the rest of the file is left as it is, CRLF kept);
  - fit_kitchen_mods.json beside this file: every file written, for staging by path.

The calls (docs/progression/families/food.md, "Expanded Delight and Kaleidoscope Cookery"):
  - Expanded Delight keeps its crops, cinnamon wood, juicer (the juice verb), casks (the cheese verb: milk ages into a
    wheel), jams and dishes. Its salt is the pack's one salt (chemlib sodium chloride), so rock salt is the source
    before Act 3. Its sweet roll is Create's. Its salted hand dough (a second FD dough route) is off.
  - Kaleidoscope Cookery keeps its in-world wok (stir-fry with oil: the verb FD has no station for), stockpot,
    steamer, teapot and rice bowls for its own dishes. Its stove is FD's, its millstone is Create's, its chopping
    board is FD's cutting board (the cuts move there), its crops are FD's or Let's Do's or Expanded Delight's, and
    its flour, dough, rice, fried egg and cooked rice are the pack's. Its knives, sickle, farmer clothes and straw
    hats are gear (rule 6), its trash can is TrashSlot's job, its scarecrow is Farm & Charm's. Station recipes that
    only repeat another station's job (cooking vanilla meat in the wok, grinding ores, gems and dyes, drying mud into
    clay) are off.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov rewrote food.csv (2021+/2021- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/fit_kitchen_mods.py")
import csv, glob, io, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
import build  # noqa: E402

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/food.csv")
PROG = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/progression")
REPORT = os.path.join(HERE, "fit_kitchen_mods.json")
KC, ED = "kaleidoscope_cookery", "expandeddelight"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75}
GEAR = "Tinkers + Apotheosis (gear family)"

# id -> what does its job; the item stays (loot, worldgen) but is not offered
MERGE = {
    f"{KC}:rice": "farmersdelight:rice", f"{KC}:rice_panicle": "farmersdelight:rice_panicle",
    f"{KC}:wild_rice": "farmersdelight:wild_rice", f"{KC}:cooked_rice": "farmersdelight:cooked_rice",
    f"{KC}:tomato": "farmersdelight:tomato", f"{KC}:tomato_seed": "farmersdelight:tomato_seeds",
    f"{KC}:lettuce": "farm_and_charm:lettuce", f"{KC}:lettuce_seed": "farm_and_charm:lettuce_seeds",
    f"{KC}:red_chili": f"{ED}:chili_pepper", f"{KC}:green_chili": f"{ED}:chili_pepper",
    f"{KC}:chili_seed": f"{ED}:chili_pepper_seeds", f"{KC}:fried_egg": "farmersdelight:fried_egg",
    f"{KC}:flour": "create:wheat_flour", f"{KC}:raw_dough": "create:dough",
    f"{KC}:straw_block": "farmersdelight:straw_bale",
    f"{ED}:salt": "chemlib:sodium_chloride_dust", f"{ED}:sweet_roll": "create:sweet_roll",
}
# how a recipe ingredient naming a merged item is rewritten (a tag where the pack has one)
INGREDIENT = {f"{ED}:salt": {"tag": "c:dusts/salt"}, f"{KC}:flour": {"tag": "c:flours/wheat"}}
CUT = {
    f"{KC}:stove": ("farmersdelight:stove", "the wok and stockpot already sit on any #farmersdelight:heat_sources"),
    f"{KC}:millstone": ("create:millstone", "its flour, rice and oil move to Create milling; ores, gems and dyes are Create crushing's"),
    f"{KC}:chopping_board": ("farmersdelight:cutting_board", "its cuts move to the cutting board"),
    f"{KC}:trash_can": ("trashslot (the inventory delete slot)", "Trash Cans was cut for the same reason"),
    f"{KC}:scarecrow": ("farm_and_charm:scarecrow", "one scarecrow"),
    f"{KC}:iron_kitchen_knife": ("tconstruct:dagger", "rule 6; the dagger is in #c:tools/knife and the kitchen knife tag"),
    f"{KC}:gold_kitchen_knife": ("tconstruct:dagger", "rule 6"),
    f"{KC}:diamond_kitchen_knife": ("tconstruct:dagger", "rule 6"),
    f"{KC}:netherite_kitchen_knife": ("tconstruct:dagger", "rule 6"),
    f"{KC}:sickle": ("tconstruct:kama", "rule 6"),
    f"{KC}:farmer_chest_plate": (GEAR, "rule 6"), f"{KC}:farmer_leggings": (GEAR, "rule 6"),
    f"{KC}:farmer_boots": (GEAR, "rule 6"),
    f"{KC}:straw_hat": ("simplehats (cosmetic hats in their own slot)", "rule 6: it is head armor"),
    f"{KC}:straw_hat_flower": ("simplehats (cosmetic hats in their own slot)", "rule 6: it is head armor"),
    f"{KC}:kitchen_shelf": ("handcrafted shelves", "its recipe needs the cut dispenser; Handcrafted's shelves hold plates"),
    f"{ED}:crushing_mallet": ("tconstruct:pickaxe", "rule 6; a pick crushes rock salt on the cutting board"),
}
KC_STATIONS = {"pot", "stockpot", "flex_pot", "flex_stockpot", "steamer", "teapot", "rice_bowl", "bamboo_tray",
               "millstone", "chopping_board"}
KEEP_TRAY = ("fresh_tea_leaves_to_dried_tea_leaves", "dried_tea_leaves_to_fresh_tea_leaves")
STATION_BLOCKS = {  # kept cookware: id -> its one verb
    f"{KC}:pot": "the wok: stir-fry with oil and the kitchen shovel, in the world",
    f"{KC}:stockpot": "simmer soups, rice dishes and candied skewers under a lid",
    f"{KC}:stockpot_lid": "the stockpot's lid", f"{KC}:steamer": "steam buns and dumplings",
    f"{KC}:bamboo_tray": "dry tea leaves", f"{KC}:kitchen_shovel": "stirs the wok",
    f"{KC}:oil_pot": "holds the wok's oil", f"{KC}:enamel_basin": "catches grease (oil)",
    f"{KC}:empty_cup": "the teapot's cup", f"{KC}:recipe_item": "a written recipe for the wok",
    f"{KC}:transmutation_lunch_bag": "carries plated food",
    f"{ED}:juicer": "the juice verb: presses fruit and sugar into a bottle",
    f"{ED}:cask": "ages milk", f"{ED}:milk_cask": "ages milk into a cheese wheel",
    f"{ED}:cheese_cask": "ages a cheese wheel", f"{ED}:goat_milk_cask": "ages goat milk",
    f"{ED}:goat_cheese_cask": "ages a goat cheese wheel", f"{ED}:glass_jar": "holds jam",
}
WRITTEN = []


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(obj, indent=2) + "\n"
    if not os.path.exists(path) or open(path).read() != text:
        open(path, "w").write(text)
    WRITTEN.append(os.path.relpath(path, ROOT))


def rpath(rid):
    ns, p = rid.split(":", 1)
    return os.path.join(DP, ns, "recipe", p + ".json")


def outputs(r):
    res = r.get("result", r.get("results", r.get("output", "")))
    return re.findall(r'"(?:id|item)": "([a-z0-9_.-]+:[a-z0-9_/.-]+)"', json.dumps(res))


def jar(idxdir, needle):
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        if os.path.basename(f).lower().startswith(needle):
            return json.load(open(f))
    sys.exit(f"no {needle}* jar in {idxdir}")


def unlock_acts():
    acts = {}
    for p in glob.glob(os.path.join(PROG, "*.json")):
        for e in json.load(open(p)).get("entries", []):
            if isinstance(e.get("act"), int) and e["act"] >= 0:
                acts[e["id"]] = max(acts.get(e["id"], 0), e["act"])
    return acts


def recipe_act(r, acts, idx, made):
    """The latest act among a recipe's ingredients (tags resolve to their earliest member)."""
    act = 0
    for m in re.finditer(r'"(item|tag)": "([a-z0-9_.-]+:[a-z0-9_/.-]+)"', json.dumps({k: v for k, v in r.items() if k not in ("result", "results", "output")})):
        kind, i = m.groups()
        if kind == "tag":
            members = build.expand("#" + i, idx)
            a = min((acts.get(x, made.get(x, 0)) for x in members), default=0)
        else:
            a = acts.get(i, made.get(i, 0))
        act = max(act, a)
    return act


def fit_recipes(mods, acts, idx):
    """Switch off, rewrite and move recipes. Returns {output id: act it is made at}."""
    made, dishes = {}, {}
    for ns, d in mods.items():
        for rid, r in sorted(d["recipes"].items()):
            if not rid.startswith(ns + ":") and rid != "farmersdelight:wheat_dough_from_eggs" \
                    and not (rid.startswith("minecraft:") and (not os.path.exists(rpath(rid))
                                                               or json.load(open(rpath(rid))) == OFF)):
                continue  # the jar's override of another mod's recipe: that family's file decides it
            outs = outputs(r)
            t = r.get("type", "")
            station = t.split(":", 1)[1] if t.startswith(KC + ":") else ""
            off = any(o in MERGE or o in CUT for o in outs)
            if station == "bamboo_tray":
                off = off or not rid.endswith(KEEP_TRAY)
            elif station in ("millstone", "chopping_board"):
                off = True
                for o in outs:
                    if o.startswith(KC + ":") and o not in MERGE:
                        moved = move(station, rid, r, o)
                        if moved:
                            write(*moved)
            elif station in KC_STATIONS and not all(o.startswith(KC + ":") for o in outs):
                off = True  # the wok cooking vanilla meat, eggs, kelp: the campfire, smoker and skillet's job
            if rid == "farmersdelight:wheat_dough_from_eggs" or rid == f"{ED}:sweet_roll":
                off = True
            if off:
                if os.path.exists(rpath(rid)) and rpath(rid) not in [os.path.join(ROOT, w) for w in WRITTEN] \
                        and json.load(open(rpath(rid))) != OFF and not rid.startswith((KC, ED)):
                    print("SKIP (another family's file):", rid)
                    continue
                write(rpath(rid), OFF)
                continue
            text = json.dumps(r)
            hits = [m for m in MERGE if f'"{m}"' in text]
            if hits:
                for m in hits:
                    new = INGREDIENT.get(m)
                    text = text.replace(f'{{"item": "{m}"}}', json.dumps(new) if new else f'{{"item": "{MERGE[m]}"}}')
                    text = text.replace(f'"{m}"', f'"{MERGE[m]}"')
                r = json.loads(text)
                write(rpath(rid), r)
            for o in outputs(r):
                made[o] = max(made.get(o, 0), recipe_act(r, acts, idx, made))
                dishes.setdefault(o, station or t.split(":")[-1])
    # Expanded Delight's rock salt is the pack's one salt before Act 3 (food.md requests: materials)
    write(rpath(f"{ED}:cutting/salt_rock"), {
        "type": "farmersdelight:cutting", "ingredients": [{"item": f"{ED}:salt_rock"}],
        "result": [{"item": {"count": 2, "id": "chemlib:sodium_chloride_dust"}},
                   {"chance": 0.15, "item": {"count": 1, "id": "chemlib:sodium_chloride_dust"}}],
        "tool": {"tag": "expandeddelight:crushing_tools"}})
    write(os.path.join(DP, ED, "tags/item/crushing_tools.json"),
          {"replace": False, "values": [{"id": "tconstruct:pickaxe", "required": False}]})
    write(os.path.join(DP, KC, "tags/item/kitchen_knife.json"),
          {"replace": False, "values": [{"id": "#c:tools/knife", "required": False}]})
    # tags only Kaleidoscope's merged items filled: the pack's item joins them, so no recipe loses its ingredient
    for tag, members in {"c/tags/item/crops/chilipepper.json": [f"{ED}:chili_pepper"],
                         "c/tags/item/vegetables/chilipepper.json": [f"{ED}:chili_pepper"],
                         "c/tags/item/grain/rice.json": ["farmersdelight:rice"],
                         "c/tags/item/vegetables/tomato.json": ["farmersdelight:tomato"],
                         "c/tags/item/vegetables/lettuce.json": ["farm_and_charm:lettuce"],
                         f"{KC}/tags/item/straw_bale.json": ["farmersdelight:straw_bale"]}.items():
        write(os.path.join(DP, tag), {"replace": False, "values": [{"id": m, "required": False} for m in members]})
    return made, dishes


def move(station, rid, r, out):
    """A millstone or chopping-board recipe for one of Kaleidoscope's own items, as Create milling or FD cutting."""
    ing = r.get("ingredient") or (r.get("ingredients") or [None])[0]
    if not ing:
        return None
    if ing.get("item") in MERGE:
        ing = INGREDIENT.get(ing["item"]) or {"item": MERGE[ing["item"]]}
    res = r.get("result", {})
    res = next((x for x in res if out in json.dumps(x)), {}) if isinstance(res, list) else res
    count = res.get("count", res.get("item", {}).get("count", 1) if isinstance(res.get("item"), dict) else 1)
    p = rid.split(":", 1)[1].replace("/", "_")
    if station == "millstone":
        return (os.path.join(DP, "create/recipe/milling", f"{KC}_{p}.json"),
                {"type": "create:milling", "ingredients": [ing], "processing_time": 100,
                 "results": [{"id": out, "count": count}]})
    return (os.path.join(DP, "farmersdelight/recipe/cutting", f"{KC}_{p}.json"),
            {"type": "farmersdelight:cutting", "ingredients": [ing], "tool": {"tag": "c:tools/knife"},
             "result": [{"item": {"count": count, "id": out}}]})


def kind_of(i, d):
    p = i.split(":")[1]
    if i in CUT or i in MERGE or i in STATION_BLOCKS:
        return "cookware"
    if re.search(r"(seed|seeds|_crop|^wild_(asparagus|chili_pepper|peanuts|sweet_potato)$|sapling|cranberry_plant|^cranberries$|^asparagus$|^peanut$|^sweet_potato$|^chili_pepper$|^cinnamon$|_leaves$)", p) and "tea_leaves" not in p:
        return "crop"
    if re.search(r"cinnamon_(log|wood|planks|slab|stairs|fence|door|trapdoor|button|pressure|sign|hanging|wall|ceiling|boat|chest|cabinet)|stripped_cinnamon", p):
        return "wood"
    if "salt" in p:
        return "salt"
    return "dish"


def rows_for(ns, d, made, dishes, decor_ids):
    rows = []
    ids = sorted((set(d["items"]) | set(d["blocks"])) - decor_ids)
    L = d.get("lang", {})
    for i in ids:
        p = i.split(":")[1]
        name = L.get(f"item.{ns}.{p}") or L.get(f"block.{ns}.{p}") or ""
        k = kind_of(i, d)
        r = dict(mod=ns, item=i, name=name, kind="block" if i not in d["items"] else "item", act="1",
                 gate="Act 1 kitchen, Cooking 5", station="exile:kitchen", skill="cooking", level="5",
                 change="keep", mechanism="none", replaced_by="", notes="")
        if i in MERGE:
            r.update(act="0" if re.search(r"seed|rice|tomato|lettuce|chili|straw", p) else "1",
                     gate=f"Merged into {MERGE[i]}", station="", skill="", level="", change="merge", mechanism="datapack",
                     replaced_by=MERGE[i], notes="recipes off; recipes that took it take the pack's item (#590)")
        elif i in CUT:
            rb, why = CUT[i]
            r.update(act="-", gate="Cut", station="", skill="", level="", change="cut", mechanism="datapack",
                     replaced_by=rb, notes=why)
        elif i in STATION_BLOCKS:
            r.update(notes="kept: " + STATION_BLOCKS[i])
        elif k == "crop" and ns == KC and p.endswith("_crop") and f"{KC}:{p[:-5]}" in MERGE | {f"{KC}:chili": 1}:
            r.update(act="0", gate="Its seed is merged", station="", skill="", level="", change="hide",
                     mechanism="datapack", notes="the crop of a merged seed; only a village crop processor places it")
        elif k == "crop":
            r.update(act="0", gate="Wild patches; planted on farmland", station="", skill="farming", level="1",
                     notes="climate band #21; herbarium row (tools/bestiary/flora.csv) #590")
        elif k == "wood":
            r.update(act="0", gate="Cinnamon trees (Expanded Delight worldgen)", station="", skill="logging",
                     level="1", notes="Every Compat completes the set (#88)")
        elif k == "salt":
            r.update(act="0", gate="Rock salt ore under oceans; crushed with a pick on the cutting board", station="",
                     skill="mining", level="1", change="keep" if "ore" in p or "rock" in p else r["change"],
                     notes="the pack's first salt (chemlib sodium chloride), before Garnished's Act 3 chain")
        else:
            a = max(1, made.get(i, 1))
            st = dishes.get(i, "")
            r.update(act=str(a), gate=f"Act {a} kitchen, Cooking {LEVEL[a]}" + (f" ({st})" if st else ""),
                     level=str(LEVEL[a]), notes="placed dish or block state" if i not in d["items"] else "")
        rows.append(r)
    return rows


def write_ledger(rows):
    raw = open(LEDGER, newline="", encoding="utf-8").read()
    rd = csv.DictReader(io.StringIO(raw))
    keep = [r for r in rd if r["mod"] not in (KC, ED)]
    buf = io.StringIO()
    w = csv.DictWriter(buf, rd.fieldnames, lineterminator="\r\n")
    w.writeheader()
    w.writerows(keep + rows)
    open(LEDGER, "w", newline="", encoding="utf-8").write(buf.getvalue())
    WRITTEN.append(os.path.relpath(LEDGER, ROOT))


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    idxdir = argv[argv.index("--index") + 1]
    idx = build.load_index(idxdir)
    mods = {KC: jar(idxdir, "kaleidoscopecookery"), ED: jar(idxdir, "expandeddelight")}
    decor_ids = set()
    with open(os.path.join(ROOT, "docs/progression/ledger/decor.csv"), newline="", encoding="utf-8") as f:
        for r in csv.DictReader(f):
            if r["mod"] in mods:
                decor_ids.add(r["item"])
    made, dishes = fit_recipes(mods, unlock_acts(), idx)
    rows = [r for ns, d in mods.items() for r in rows_for(ns, d, made, dishes, decor_ids)]
    write_ledger(rows)
    json.dump({"written": sorted(set(WRITTEN))}, open(REPORT, "w"), indent=1)
    off = sum(1 for w in WRITTEN if w.endswith(".json") and "/recipe/" in w
              and json.load(open(os.path.join(ROOT, w))) == OFF)
    print(f"{len(rows)} ledger rows; {len(set(WRITTEN))} files ({off} recipes off); report {os.path.relpath(REPORT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
