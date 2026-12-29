#!/usr/bin/env python3
"""Fit Ube's Delight, Miner's Delight and Incubation into the food family (#598). Safe to re-run.

    python3 -I tools/progression/generators/food/fit_ube_miners_incubation.py --index DIR

DIR is a content index (tools/progression/index_pack.sh). Writes:
  - recipe switch-offs and rewrites, and loot-modifier switch-offs, under datapacks/exile-progression/data/;
  - the three mods' rows in docs/progression/ledger/food.csv (every row of those mods is replaced);
  - exile_core/exile/foods/{ubesdelight,minersdelight,incubation}.json (calories by kind, gen_alex_foods.KIND);
  - fit_ube_miners_incubation.json beside this file: every file written, for staging by path.

The calls (docs/progression/DESIGN-CALLS.md, "Ube's Delight, Miner's Delight and Incubation"):
  - Ube's Delight keeps its crops, crates, dishes and the baking mat (the rolling verb: dough rolled flat on a mat). One
    rolling pin, the wooden one; the iron, gold, diamond and netherite pins are stat tiers (rule 6). Its kalan is a
    second stove (Farmer's Delight's, as Kaleidoscope's was). Baking-mat recipes for vanilla bread, cake, cookies and
    pies repeat the crafting grid and are off.
  - Miner's Delight keeps the cave larder: cave carrots, arthropods, bat wings, spider legs, silverfish eggs and their
    dishes. Ocean's Delight owns squid (Crabber's Delight's tentacles went the same way): Miner's whole squid and glow
    squid drops are off, its tentacles and stuffed squid merge into Ocean's, and its squid dishes take Ocean's
    tentacles. Its copper pot is a second cooking pot that serves Farmer's Delight's soups in cups: cut, with its cups
    and cup soups (the bowl versions stay). Gossypium is cotton, off as Rustic Delight's was (#605). Its moss item
    only remakes moss carpet and mossy blocks: cut.
  - Incubation keeps its hay and twig nests (the nesting verb, #599), its egg crates and scrambled eggs. Its fried egg
    is Farmer's Delight's.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed 44 files (76+/88- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/fit_ube_miners_incubation.py")
import csv, glob, io, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_kitchen_mods as fk  # noqa: E402  (write, rpath, outputs, unlock_acts, recipe_act, OFF, LEVEL, build)
import gen_alex_foods as af  # noqa: E402  (KIND: calories by kind)

ROOT, DP, LEDGER = fk.ROOT, fk.DP, fk.LEDGER
FOODS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/foods")
REPORT = os.path.join(HERE, "fit_ube_miners_incubation.json")
UB, MD, IN, OD, FD = "ubesdelight", "minersdelight", "incubation", "oceansdelight", "farmersdelight"
JARS = {UB: "ubesdelight", MD: "minersdelight", IN: "incubation"}
GEAR = "Tinkers + Apotheosis (gear family)"

CUPS = {  # Miner's cup soup -> the bowl it copies
    "baked_cod_stew_cup": f"{FD}:baked_cod_stew", "bat_soup_cup": f"{MD}:bat_soup", "beef_stew_cup": f"{FD}:beef_stew",
    "beetroot_soup_cup": "minecraft:beetroot_soup", "bone_broth_cup": f"{FD}:bone_broth",
    "cave_soup_cup": f"{MD}:cave_soup", "chicken_soup_cup": f"{FD}:chicken_soup", "fish_stew_cup": f"{FD}:fish_stew",
    "insect_stew_cup": f"{MD}:insect_stew", "mushroom_stew_cup": "minecraft:mushroom_stew",
    "noodle_soup_cup": f"{FD}:noodle_soup", "onion_soup_cup": f"{FD}:vegetable_soup",
    "pumpkin_soup_cup": f"{FD}:pumpkin_soup", "rabbit_stew_cup": "minecraft:rabbit_stew",
    "vegetable_soup_cup": f"{FD}:vegetable_soup",
}
MERGE = {
    f"{MD}:tentacles": f"{OD}:tentacles", f"{MD}:stuffed_squid": f"{OD}:stuffed_squid",
    f"{MD}:bowl_of_stuffed_squid": f"{OD}:cooked_stuffed_squid", f"{MD}:tentacles_on_a_stick": f"{OD}:tentacle_on_a_stick",
    f"{IN}:fried_egg": f"{FD}:fried_egg",
    **{f"{MD}:{c}": b for c, b in CUPS.items()},
}
CUT = {
    f"{UB}:kalan": (f"{FD}:stove", "a second stove; the kitchen's pots sit on any #farmersdelight:heat_sources"),
    **{f"{UB}:rolling_pin_{t}": (f"{UB}:rolling_pin_wood", "rule 6: a stat tier of the one rolling pin")
       for t in ("iron", "gold", "diamond", "netherite")},
    f"{MD}:copper_pot": (f"{FD}:cooking_pot", "a second cooking pot that serves the same soups in cups"),
    f"{MD}:copper_cup": (f"{FD}:cooking_pot", "the copper pot's cup"), f"{MD}:water_cup": ("minecraft:potion", "the copper pot's cup"),
    f"{MD}:milk_cup": ("minecraft:milk_bucket", "the copper pot's cup"),
    f"{MD}:powder_snow_cup": ("minecraft:powder_snow_bucket", "the copper pot's cup"),
    f"{MD}:squid": (f"{OD}:tentacles", "Ocean's Delight owns squid; squid drop its tentacles"),
    f"{MD}:glow_squid": (f"{OD}:tentacles", "Ocean's Delight owns squid"),
    f"{MD}:baked_squid": (f"{MD}:baked_tentacles", "the whole baked squid repeats baked tentacles"),
    f"{MD}:gossypium": ("minecraft:string", "cotton is off pack-wide (Rustic Delight, #605); string has its ways"),
    f"{MD}:moss": ("minecraft:moss_block", "only remade moss carpet and mossy blocks, which vanilla already makes"),
}
INGREDIENT = {f"{MD}:tentacles": {"tag": "c:foods/tentacles"}, f"{MD}:squid": {"tag": "c:foods/tentacles"},
              f"{MD}:glow_squid": {"tag": "c:foods/tentacles"}}
STATIONS = {  # kept tools and stations: id -> its one verb
    f"{UB}:baking_mat_bamboo": "the rolling verb: roll dough flat with the rolling pin",
    f"{UB}:baking_mat_kelp": "the rolling verb (a kelp mat)", f"{UB}:rolling_pin_wood": "the one rolling pin",
    f"{IN}:hay_nest": "the nesting verb: birds lay into it (#599)", f"{IN}:twig_nest": "the nesting verb, wild (#599)",
    f"{MD}:sticky_basket": "a cobweb basket",
}
# nutrition by kind (gen_alex_foods.KIND plus a raw vegetable and a bread); ingredients that are not eaten get none
KIND = {**af.KIND,
        "veg": {"calories": 60, "carbs": 3, "protein": 1, "fat": 0, "vitamins": 8, "tier": "raw", "group": "fruit"},
        "bread": {"calories": 300, "carbs": 14, "protein": 3, "fat": 2, "vitamins": 0, "tier": "cooked", "group": "bread"}}
FOOD = {
    UB: {"veg": "garlic ginger lemongrass ube",
         "cooked": "chicken_inasal tocino lumpia",
         "dish": "arroz_caldo bangsilog bulalo chicken_inasal_rice kinilaw mechado sinangag sisig tosilog halo_halo",
         "bread": "pandesal pandesal_ube ensaymada ensaymada_ube hopia_munggo hopia_ube",
         "sweet": "cookie_ginger cookie_ube polvorone polvorone_cc polvorone_pinipig polvorone_ube leche_flan "
                  "ube_cake_slice milk_tea_ube"},
    MD: {"raw_meat": "arthropod bat_wing spider_leg silverfish_eggs",
         "veg": "cave_carrot", "fruit": "copper_carrot",
         "cooked": "cooked_arthropod smoked_bat_wing baked_spider_leg baked_cave_carrot baked_tentacles "
                   "improvised_barbecue_stick vegan_patty",
         "jerky": "crunchy_bar nutritional_bar golden_nutritional_bar",
         "dish": "bat_soup cave_soup insect_stew bat_rolls plate_of_fake_meatloaf plate_of_glazed_arachnid_limbs "
                 "pasta_with_veggieballs glow_ink_pasta takoyaki vegan_hamburger vegan_steak_and_potatoes vegan_wrap "
                 "cave_hamburger insect_sandwich insect_wrap squid_sandwich seasoned_arthropods weird_caviar",
         "sweet": "bat_cookie"},
    IN: {"cooked": "scrambled_eggs"},
}
POISON = {f"{UB}:poisonous_ube": {**KIND["veg"], "poison": 0.6}, f"{MD}:spider_leg": {**KIND["raw_meat"], "poison": 0.3}}
GLM_OFF = ("squid", "tentacles")  # Miner's loot modifiers that drop squid: Ocean's Delight owns squid


def jar(idxdir, needle):
    for f in glob.glob(os.path.join(idxdir, needle + "*.json")):
        return json.load(open(f))
    sys.exit(f"no {needle}* jar in {idxdir}")


def fit_recipes(mods, acts, idx):
    made = {}
    for ns, d in mods.items():
        for rid, r in sorted(d["recipes"].items()):
            if not rid.startswith(ns + ":"):
                continue  # the jar's override of another mod's recipe: that family's file decides it
            outs, t = fk.outputs(r), r.get("type", "")
            if rid == f"{MD}:cutting/wild_cave_carrot":
                outs = [o for o in outs if o != f"{MD}:gossypium"]  # rewritten below, not switched off
            off = any(o in MERGE or o in CUT for o in outs)
            # One stew in the pot. Keep portable cooked fillings on the grid.
            off = off or rid in (f"{MD}:alt_insect_wrap", f"{MD}:cooking/alt_insect_stew")
            off = off or (t == f"{UB}:baking_mat" and not all(o.startswith(UB + ":") for o in outs))
            off = off or t == "minecraft:smithing_transform" or rid.startswith(f"{MD}:create/")
            res_keys = ("result", "results", "output")
            ins = json.dumps({k: v for k, v in r.items() if k not in res_keys})
            # an ingredient that is cut and has no stand-in (gossypium, the whole baked squid) takes its recipe with it
            off = off or any(f'"{m}"' in ins for m in CUT if m not in INGREDIENT)
            if off:
                fk.write(fk.rpath(rid), fk.OFF)
                continue
            for m in [m for m in {**MERGE, **INGREDIENT} if f'"{m}"' in ins]:  # ingredients only, never results
                new = INGREDIENT.get(m) or {"item": MERGE[m]}
                ins = ins.replace(f'{{"item": "{m}"}}', json.dumps(new)).replace(f'"{m}"', f'"{new.get("item", m)}"')
            r2 = {**json.loads(ins), **{k: r[k] for k in res_keys if k in r}}
            if rid == f"{MD}:cutting/wild_cave_carrot":  # gossypium off: the wild carrot gives carrots only
                r2["result"] = [x for x in r2["result"] if "gossypium" not in json.dumps(x)]
            if rid == f"{MD}:cutting/vegan_patty":
                # A patty still qualifies as a full baked carrot in the feast recipe.
                drop, = r2["result"]
                r2["result"] = [{**drop, "item": {**drop["item"], "count": 1}}]
            if rid == f"{MD}:insect_wrap":
                r2["ingredients"] = [{"tag": "c:foods/bread"}, {"tag": "minersdelight:cooked_insect_meat"},
                                     {"tag": "c:foods/onion"}]
            if json.dumps(r2, sort_keys=True) != json.dumps(r, sort_keys=True):
                r = r2
                fk.write(fk.rpath(rid), r)
            for o in fk.outputs(r):
                made[o] = max(made.get(o, 0), fk.recipe_act(r, acts, idx, made))
    # Ocean's tentacles fill the tentacle tag Miner's dishes take (takoyaki, baked tentacles)
    fk.write(os.path.join(DP, "c/tags/item/foods/tentacles.json"),
             {"replace": False, "values": [{"id": f"{OD}:tentacles", "required": False}]})
    return made


def fit_loot_modifiers(jar_dir):
    """Switch off Miner's squid drops: each modifier keeps its type and gains a 0 chance (the pack's way)."""
    n = 0
    for f in sorted(glob.glob(os.path.join(jar_dir, "data", MD, "loot_modifiers", "*.json"))):
        g = json.load(open(f))
        if any(s in json.dumps({k: v for k, v in g.items() if k != "conditions"}) for s in GLM_OFF):
            g["conditions"] = [{"condition": "minecraft:random_chance", "chance": 0.0}]
            fk.write(os.path.join(DP, MD, "loot_modifiers", os.path.basename(f)), g)
            n += 1
    return n


def row(ns, item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rb="", notes=""):
    return dict(mod=ns, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                level=str(level), change=change, mechanism=mech, replaced_by=rb, notes=notes)


def rows_for(ns, d, made):
    L, label = d.get("lang", {}), {UB: "Ube's Delight", MD: "Miner's Delight", IN: "Incubation"}[ns]
    verb = {UB: "Filipino crops and dishes on Farmer's Delight's cutting board, cooking pot and the baking mat",
            MD: "cooking the cave's larder: arthropods, bat wings, spider legs, silverfish eggs and cave carrots",
            IN: "nests birds lay into (#599), egg crates and egg dishes"}[ns]
    out = [row(ns, f"{ns}:*", "", "item", 1, "Fallback: Act 1 kitchen, Cooking 5", "exile:kitchen", "cooking", 5,
               notes=f"Fallback for every {label} id. Keep: {verb}; nutrition in exile/foods/{ns}.json (#598)")]
    for i in sorted((set(d["items"]) | set(d["blocks"]))):
        p = i.split(":")[1]
        name = L.get(f"item.{ns}.{p}") or L.get(f"block.{ns}.{p}") or ""
        kind = "item" if i in d["items"] else "block"
        if i in MERGE:
            out.append(row(ns, i, name, kind, 1, f"Merged into {MERGE[i]}", change="merge", mech="datapack",
                           rb=MERGE[i], notes="recipes off; recipes that took it take the pack's item (#598)"))
        elif i in CUT:
            out.append(row(ns, i, name, kind, "-", "Cut", change="cut", mech="datapack", rb=CUT[i][0], notes=CUT[i][1]))
        elif i in STATIONS:
            a = max(0 if ns == IN else 1, made.get(i, 1))
            out.append(row(ns, i, name, kind, a, f"Act {a} workbench", "exile:workbench", "farming" if ns == IN else "cooking",
                           fk.LEVEL[a], notes="kept: " + STATIONS[i]))
        elif re.search(r"(_crop|_seeds|^wild_|^poisonous_ube$)", p) or p in ("garlic", "ginger", "lemongrass", "ube", "cave_carrot"):
            out.append(row(ns, i, name, kind, 0, "Wild patches; planted on farmland", skill="farming", level=1,
                           notes="climate band #21; herbarium row (tools/bestiary/flora.csv) #598"))
        elif p.endswith("_crate"):
            out.append(row(ns, i, name, kind, 0, "Nine of its crop at the workbench", "exile:workbench", "", "",
                           notes="storage block of its crop"))
        elif ns == IN and "nest" in p:
            out.append(row(ns, i, name, kind, 0, "Filled by a bird laying into an empty nest", notes="block state of a nest (#599)"))
        elif made.get(i, 1) > 1:
            a = made[i]
            out.append(row(ns, i, name, kind, a, f"Act {a} kitchen, Cooking {fk.LEVEL[a]}", "exile:kitchen", "cooking",
                           fk.LEVEL[a], notes="an ingredient sets its act"))
    return out


def write_ledger(rows, mods):
    raw = open(LEDGER, newline="", encoding="utf-8").read()
    rd = csv.DictReader(io.StringIO(raw))
    keep = [r for r in rd if r["mod"] not in mods]
    buf = io.StringIO()
    w = csv.DictWriter(buf, rd.fieldnames, lineterminator="\r\n" if "\r\n" in raw else "\n")
    w.writeheader()
    w.writerows(keep + rows)
    open(LEDGER, "w", newline="", encoding="utf-8").write(buf.getvalue())
    fk.WRITTEN.append(os.path.relpath(LEDGER, ROOT))


def write_foods(mods):
    n = 0
    for ns, table in FOOD.items():
        items = set(mods[ns]["items"])
        out = {}
        for k, ids in table.items():
            for p in ids.split():
                i = f"{ns}:{p}"
                if i not in items:
                    sys.exit(f"no item {i} in the {ns} jar")
                out[i] = dict(KIND[k])
        out.update({i: v for i, v in POISON.items() if i.startswith(ns + ":")})
        path = os.path.join(FOODS, ns + ".json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump(out, f, indent=1); f.write("\n")
        fk.WRITTEN.append(os.path.relpath(path, ROOT))
        n += len(out)
    return n


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    idxdir = argv[argv.index("--index") + 1]
    jar_dir = argv[argv.index("--jar") + 1] if "--jar" in argv else None
    idx = fk.build.load_index(idxdir)
    mods = {ns: jar(idxdir, n) for ns, n in JARS.items()}
    made = fit_recipes(mods, fk.unlock_acts(), idx)
    glm = fit_loot_modifiers(jar_dir) if jar_dir else 0
    rows = [r for ns, d in mods.items() for r in rows_for(ns, d, made)]
    write_ledger(rows, set(mods))
    foods = write_foods(mods)
    __import__("refine_foods").refine_mods(list(mods), idxdir)  # kind rows are a seed (#747)
    json.dump({"written": sorted(set(fk.WRITTEN))}, open(REPORT, "w"), indent=1)
    off = sum(1 for w in set(fk.WRITTEN) if "/recipe/" in w and json.load(open(os.path.join(ROOT, w))) == fk.OFF)
    print(f"{len(rows)} ledger rows, {foods} food rows, {off} recipes off, {glm} loot modifiers off; "
          f"report {os.path.relpath(REPORT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
