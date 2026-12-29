#!/usr/bin/env python3
"""Check the food table and the flora and fauna tables (#58).

    python3 tools/progression/check_foods.py [--index DIR] [--species] [--warnings]

Foods (exile_core/exile/foods/*.json, read by Exile Core's FoodTable): every row has calories and the four nutrients
(carbs, protein, fat, vitamins), a tier (raw, campfire, cooked, complex) and a group with a shelf life
(Spoilage.FoodGroup in exile-rules); every kitchen recipe's dish has a row; with --index, every row's item exists in
the pack. Warnings (not failures): a nutrient above the 0-30 scale per serving,
and a row for an item the ledger cuts, hides or merges (dead data).

Intermediates (#3031): a complex dish is built from at least one intermediate (dough, pastry, stock, sauce, cheese...;
design doc 05, "The culinary system"). Intermediates are flagged, never inferred: "intermediate": true on their food rows,
and kitchen_intermediates.json lists the ones with no food row (flour, dough, pie crust, sugar) and the tags that stand
for them. Every complex dish's kitchen recipe (the Cook's Table's, and with --index every enabled recipe in the pack
that makes a complex food row) needs an input that is an intermediate or itself a complex food (a slice of a pie, a
cake from its slices). Recipes short of one on 2026-12-09 are listed in kitchen_intermediates.json's "exempt" (a
ratchet like species_exempt.json): an unlisted one fails the run, a listed one that now passes is reported as stale.

Eat effects (#923): food gives calories, nutrients and table effects, not mob effects. A mod's foods lose their eat
effects through exile_core/exile/food_effect_strip/<mod>.json (Core's FoodEffectStrip). No ledger row may still wait
on the strip (a hook naming it), every row that names a strip file has one, and with --index every kept food exists.

Species (--species, needs --index): each species feeds at least two systems: meals (a food row), the kitchen (a kitchen
recipe), alchemy (an alchemy ingredient), soil (compostable), fuel (a furnace fuel, or pit-kiln kindling,
#exile_core:pottery/kiln_kindling) and crafting (an ingredient of an enabled recipe outside its own species' items).
Flora (exile/taxonomy/flora/<namespace>.json) feeds through the items it names; fauna (exile/taxonomy/species/
<namespace>.json, entity ids) through its drops: the items of its loot table <ns>:entities/<path> (our mods' and the data
pack's tables over the jars'; nested tables and item tags followed; global loot modifiers not read). A mob whose table
drops nothing is not judged (a bat, an allay), nor is a plant none of whose ids is in the pack. Species that feed fewer are listed; the ones in species_exempt.json
(flora, a ratchet of what was short on 2026-12-06, #1879) and fauna_exempt.json (fauna, short on 2026-12-10, #3029) do
not fail the run, and a listed species that now feeds two is reported as stale.
Exits 1 on any food error (an unexempted complex recipe with no intermediate is one), and with --species on any species under two systems that its exempt file does not list.
"""
import glob, json, os, re, sys
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build
import food_servings

EXILE = os.path.join(build.ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
NUTRIENTS = ("carbs", "protein", "fat", "vitamins")
TIERS = {"raw", "campfire", "cooked", "complex"}
SPOILAGE = os.path.join(build.ROOT, "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/Spoilage.java")


def groups():
    """The FoodGroup enum's ids, read from exile-rules so the two can't drift."""
    src = open(SPOILAGE, encoding="utf-8").read()
    body = src.split("enum FoodGroup", 1)[1].split(";", 1)[0]
    return {m.lower() for m in re.findall(r"\b([A-Z_]+)\(", body)}


def load_dir(sub):
    out = {}
    for p in sorted(glob.glob(os.path.join(EXILE, sub, "*.json"))):
        for k, v in json.load(open(p, encoding="utf-8")).items():
            if not k.startswith("_"):
                out[k] = (os.path.basename(p), v)
    return out


def check_foods(foods, kitchen, last, ids):
    errs, warns, G = [], [], groups()
    for i, (f, v) in sorted(foods.items()):
        where = f"{f} {i}"
        if not isinstance(v.get("calories"), (int, float)) or v["calories"] < 0:
            errs.append(f"{where}: no calories")
        portions = food_servings.portions(i)
        for n in NUTRIENTS:
            if not isinstance(v.get(n), (int, float)) or v[n] < 0:
                errs.append(f"{where}: no {n}")
            elif v[n] > 30 * portions:
                warns.append(f"{where}: {n} {v[n] / portions:g} per serving above the 0-30 dish scale")
        if v.get("tier") not in TIERS:
            errs.append(f"{where}: tier {v.get('tier')!r} not one of {sorted(TIERS)}")
        if v.get("group") not in G:
            errs.append(f"{where}: group {v.get('group')!r} has no shelf life (Spoilage.FoodGroup)")
        if "variety" in v and (not isinstance(v["variety"], str) or not v["variety"].strip()):
            errs.append(f"{where}: variety must be a nonempty family name")
        r = last.get(i)
        if r and r["change"] in build.HIDDEN:
            warns.append(f"{where}: the ledger {r['change']}s it ({r['_family']}), so the row is dead")
        if ids is not None and i not in ids and not i.startswith("exile_"):
            errs.append(f"{where}: no such item in the pack")
    for dish in sorted(kitchen):
        if dish not in foods and not (last.get(dish) and last[dish]["change"] in build.HIDDEN):
            errs.append(f"kitchen_recipes {dish}: a dish with no food row")
    return errs, warns


INTERMEDIATES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "kitchen_intermediates.json")


DISH_FORMS = {"slice", "slices", "block", "feast", "piece", "layer"}


def load_intermediates():
    return json.load(open(INTERMEDIATES, encoding="utf-8"))


def heated_batch(pack, recipe):
    """Only count a live, multi-input preparation. A drain is never a source."""
    if (recipe.get("type") != "create:mixing" or recipe.get("heat_requirement") not in ("heated", "superheated")
            or len(recipe.get("ingredients", [])) < 2):
        return False
    import world as W
    conditions = []
    for c in recipe.get("neoforge:conditions", []):
        if c.get("type") == "neoforge:not" and c.get("value", {}).get("type") == "neoforge:tag_empty":
            ids = pack.resolve(W.tag_key(c["value"]["tag"]))
            # Conditions run on the loaded tag. The ingredient may already
            # have been rewritten from its old tag to a replacement item.
            if not ids:
                return False
        else:
            conditions.append(c)
    for ingredient in recipe.get("ingredients", []):
        if isinstance(ingredient, dict) and "amount" not in ingredient:
            slots = W.recipe_io({"ingredients": [ingredient]}, pack)[1]
            if slots and not any(pack.last.get(i, {}).get("change") not in build.HIDDEN for _, ids in slots for i in ids):
                return False
    return pack.enabled({**recipe, "neoforge:conditions": conditions})


def serves_batch(recipe, prepared):
    """An exact fluid serving can come from a keg or a spout."""
    if recipe.get("type") == "brewinandchewin:keg_pouring":
        return recipe.get("fluid", {}).get("id") in prepared
    if recipe.get("type") == "create:filling":
        return any(isinstance(i, dict) and i.get("amount", 0) > 0 and i.get("fluid") in prepared
                   for i in recipe.get("ingredients", []))
    return False


def check_intermediates(foods, kitchen, ids, world, spec, last):
    """(errors, warnings) for complex dishes made with no intermediate (see the module docstring)."""
    errs, warns = [], []
    flagged = {i for i, v in foods.items() if v.get("intermediate")}
    listed, tags, exempt = set(spec["items"]), set(spec["tags"]), set(spec["exempt"])
    for i in sorted(listed & set(foods)):
        errs.append(f"kitchen_intermediates.json {i}: has a food row; flag the row \"intermediate\": true instead")
    for i in sorted(listed - ids if ids is not None else ()):
        errs.append(f"kitchen_intermediates.json {i}: no such item in the pack")
    for i in sorted(listed):
        if last.get(i) and last[i]["change"] in build.HIDDEN:
            warns.append(f"kitchen_intermediates.json {i}: the ledger {last[i]['change']}s it, so the entry is dead")
    parts = flagged | listed | {i for i, v in foods.items() if v.get("tier") == "complex"}
    # an item the ledger merges into an intermediate is one: recipes that took it take the pack's item (#598)
    parts |= {i for i, r in last.items() if r["change"] == "merge" and r.get("replaced_by") in parts}

    def same_dish(a, b):
        """a and b are one dish in two forms: a pie and its slices, a feast and its servings."""
        pa, pb = sorted((a.split(":", 1)[-1], b.split(":", 1)[-1]), key=len)
        return pb.startswith(pa + "_") and pb[len(pa) + 1:] in DISH_FORMS

    def judge(key, slots, outs=()):
        """slots: [(label, ids)]; a complex dish's recipe passes with one intermediate or complex input, or with
        another form of the dish itself (a whole pie from its slices, servings cut from a feast)."""
        ok = any(lab[1:] in tags if lab.startswith("#") else False for lab, _ in slots) \
            or any(ids_ & parts for _, ids_ in slots) \
            or any(same_dish(o, i) for o in outs for _, ids_ in slots for i in ids_)
        if ok and key in exempt:
            warns.append(f"{key}: has an intermediate now; remove it from kitchen_intermediates.json's exempt")
        elif not ok and key not in exempt:
            errs.append(f"{key}: a complex dish made with no intermediate (flag one on its food row or in "
                        f"kitchen_intermediates.json, or give the recipe one)")
        return ok

    seen = set()
    for dish, r in sorted(kitchen.items()):
        if foods.get(dish, {}).get("tier") != "complex":
            continue
        key = f"kitchen_recipes {dish}"
        seen.add(key)
        judge(key, [("#" + x["tag"], set()) if x.get("tag") else (x.get("item"), {x.get("item")})
                    for x in r.get("ingredients", []) if isinstance(x, dict)])
    if world is not None:
        import world as W
        # A pour is a serving of an already prepared liquid. Only accept a live,
        # heated mixing recipe with multiple inputs, never emptying the drink back.
        prepared_fluids = {out["id"] for rid, recipe in world.recipes.items()
                           if rid not in world.disabled and isinstance(recipe, dict) and heated_batch(world, recipe)
                           for out in recipe.get("results", [])
                           if isinstance(out, dict) and out.get("amount", 0) > 0 and "id" in out}
        complex_ = {i for i, v in foods.items() if v.get("tier") == "complex"}
        for rid, j in sorted(world.recipes.items()):
            if rid in world.disabled or not world.possible(j):
                continue
            outs, ins = W.recipe_io(j, world)
            if not complex_ & set(outs):
                continue
            seen.add(rid)
            if serves_batch(j, prepared_fluids):
                if rid in exempt:
                    warns.append(f"{rid}: prepared fluid now tracked, remove it from kitchen_intermediates.json")
                continue
            judge(rid, ins, [o for o in outs if o in complex_])
        for key in sorted(exempt - seen):
            warns.append(f"{key}: exempt in kitchen_intermediates.json but no longer a complex dish's recipe")
    return errs, warns


STRIP_FILE = re.compile(r"exile/food_effect_strip/([a-z0-9_]+)\.json")


def check_effect_strips(rows, ids):
    """Errors for food-effect rows the strip files don't back (see the module docstring)."""
    errs, strips = [], {}
    for p in sorted(glob.glob(os.path.join(EXILE, "food_effect_strip", "*.json"))):
        strips[os.path.basename(p)[:-5]] = json.load(open(p, encoding="utf-8")).get("keep", [])
    for r in rows:
        where, text = f"{r['_family']}.csv:{r['_line']} {r['item']}", r.get("replaced_by", "") + " " + r.get("notes", "")
        if r["change"] == "hook" and "strips food-sourced" in text:
            errs.append(f"{where}: still a hook waiting on the food-effect strip; add exile/food_effect_strip/{r['mod']}.json")
        for ns in STRIP_FILE.findall(text):
            if ns not in strips:
                errs.append(f"{where}: names exile/food_effect_strip/{ns}.json, which does not exist")
    for ns, keep in sorted(strips.items()):
        for k in keep:
            if not k.startswith(ns + ":") or (ids is not None and k not in ids):
                errs.append(f"food_effect_strip/{ns}.json keep {k}: not an item of {ns} in the pack")
    return errs


def data_maps(idx_dir):
    """Item data maps (compostables, furnace fuels) from every indexed jar and our own mods' and data pack's files."""
    maps = defaultdict(set)
    def add(name, vals):
        maps[name] |= {k for k in (vals.get("values", vals) if isinstance(vals, dict) else {}) if ":" in k}
    for jf in glob.glob(os.path.join(idx_dir, "*.json")):
        stack = [json.load(open(jf, encoding="utf-8"))]
        while stack:
            d = stack.pop()
            for name, vals in (d.get("data_maps") or {}).items():
                add(name, vals)
            stack += list((d.get("jarjar") or {}).values())
    for p in glob.glob(os.path.join(build.ROOT, "mods/exile-*/src/main/resources/data/*/data_maps/item/*.json")) + \
             glob.glob(os.path.join(build.ROOT, "datapacks/*/data/*/data_maps/item/*.json")):
        ns = p.split("/data/")[-1].split("/")[0]
        add(f"{ns}:item/{os.path.basename(p)[:-5]}", json.load(open(p, encoding="utf-8")))
    return maps


def taxonomy(kind):
    """{species name: {ids}} from exile/taxonomy/<kind>/<namespace>.json (flora: items; species: entities)."""
    out = defaultdict(set)
    for p in glob.glob(os.path.join(EXILE, "taxonomy", kind, "*.json")):
        ns = os.path.basename(p)[:-5]
        for path, name in json.load(open(p, encoding="utf-8")).items():
            if not path.startswith("_"):
                out[name].add(path if ":" in path else f"{ns}:{path}")
    return out


def loot_tables(idx_dir):
    """Every loot table by id: the indexed jars', then our mods', then the data packs' (which win in game)."""
    tables = {}
    for jf in glob.glob(os.path.join(idx_dir, "*.json")):
        stack = [json.load(open(jf, encoding="utf-8"))]
        while stack:
            d = stack.pop()
            tables.update(d.get("loot_tables") or {})
            stack += list((d.get("jarjar") or {}).values())
    for base in ("mods/*/src/main/resources/data", "datapacks/*/data"):
        for p in sorted(glob.glob(os.path.join(build.ROOT, base, "*/loot_table/**/*.json"), recursive=True)):
            rel = p.split("/data/")[-1].split("/")
            try:
                tables[f"{rel[0]}:{'/'.join(rel[2:])[:-5]}"] = json.load(open(p, encoding="utf-8"))
            except ValueError:
                pass
    return tables


def drops(table, tables, world, seen=None):
    """The item ids a loot table can drop, through nested tables, alternatives and item tags."""
    import world as W
    seen, out = seen if seen is not None else set(), set()
    def entry(e):
        kind, name = e.get("type", "").removeprefix("minecraft:"), e.get("value", e.get("name"))
        if kind == "item" and isinstance(name, str):
            out.add(name)
        elif kind == "tag" and isinstance(name, str):
            out.update(world.resolve(W.tag_key(name)))
        elif kind == "loot_table" and isinstance(name, dict):
            out.update(drops(name, tables, world, seen))
        elif kind == "loot_table" and isinstance(name, str) and name not in seen:
            seen.add(name)
            out.update(drops(tables.get(name) or {}, tables, world, seen))
        for c in e.get("children", []):
            entry(c)
    for pool in table.get("pools", []) if isinstance(table, dict) else []:
        for e in pool.get("entries", []):
            entry(e)
    return out


def fauna(idx_dir, world):
    """{species name: {items its mobs drop}}; a species whose mobs drop nothing is left out."""
    tables, out = loot_tables(idx_dir), {}
    for name, mobs in taxonomy("species").items():
        items = set()
        for mob in mobs:
            ns, path = mob.split(":", 1)
            key = f"{ns}:entities/{path}"
            items |= drops(tables.get(key) or {}, tables, world, {key})
        if items:
            out[name] = items
    return out


KINDLING = "exile_core:pottery/kiln_kindling"


def species_systems(world, foods, kitchen, maps, species):
    """Species -> (the systems its items feed, its items) (see the module docstring)."""
    import world as W
    alchemy = {i for ing in json.load(open(os.path.join(EXILE, "alchemy_ingredients/roster.json"), encoding="utf-8"))
               .get("ingredients", {}).values() for i in ing.get("items", [])}
    kitchen_in = {x.get("item") for r in kitchen.values() for x in r.get("ingredients", []) if isinstance(x, dict)}
    for r in kitchen.values():
        for x in r.get("ingredients", []):
            if isinstance(x, dict) and x.get("tag"):
                kitchen_in |= world.resolve(W.tag_key(x["tag"]))
    used = defaultdict(set)  # ingredient -> outputs
    for rid, j in world.recipes.items():
        if rid in world.disabled or not world.possible(j):
            continue
        outs, ins = W.recipe_io(j, world)
        for _, s in ins:
            for i in s:
                used[i].update(outs)
    def expand(keys):  # a data map key may be a tag ("#dynamictrees:seeds")
        return set().union(*[world.resolve(W.tag_key(k[1:])) if k.startswith("#") else {k} for k in keys]) if keys else set()
    compost, fuel = expand(maps["neoforge:item/compostables"]), expand(maps["neoforge:item/furnace_fuels"])
    fuel |= world.resolve(W.tag_key(KINDLING))  # the pit kiln burns its kindling (PitKilnBlockEntity)
    feeds = {}
    for name, items in species.items():
        sys_ = set()
        for i in items:
            if i in foods: sys_.add("meals")
            if i in kitchen or i in kitchen_in: sys_.add("kitchen")
            if i in alchemy: sys_.add("alchemy")
            if i in compost: sys_.add("soil")
            if i in fuel: sys_.add("fuel")
            if used.get(i, set()) - items: sys_.add("crafting")
        feeds[name] = (sys_, items)
    return feeds


def main(argv):
    idx_dir = argv[argv.index("--index") + 1] if "--index" in argv else None
    rows, _ = build.read_rows()
    idx = build.load_index(idx_dir) if idx_dir else None
    last = {}
    for r in rows:
        for i in (build.expand(r["item"], idx) if idx else [r["item"]]):
            last[i] = r
    foods_f = load_dir("foods")
    foods, kitchen = {k: v for k, (_, v) in foods_f.items()}, {k: v for k, (_, v) in load_dir("kitchen_recipes").items()}
    ids = set().union(*idx["ids"].values()) if idx else None
    errs, warns = check_foods(foods_f, kitchen, last, ids)
    errs += check_effect_strips(rows, ids)
    import world as W
    world = W.load(idx_dir) if idx_dir else None
    errs += food_servings.check(foods, NUTRIENTS, world)
    e2, w2 = check_intermediates(foods, kitchen, ids, world, load_intermediates(), last)
    errs, warns = errs + e2, warns + w2
    for e in errs:
        print("ERROR  ", e)
    if "--warnings" in argv:
        for w in warns:
            print("warn   ", w)
    print(f"{len(foods)} food rows, {len(kitchen)} kitchen recipes: {len(errs)} errors, {len(warns)} warnings"
          + ("" if "--warnings" in argv else " (--warnings lists them)"))
    short, stale = [], []
    if "--species" in argv:
        if not idx_dir:
            sys.exit("--species needs --index DIR")
        maps, here = data_maps(idx_dir), os.path.dirname(os.path.abspath(__file__))
        plants = {n: i for n, i in taxonomy("flora").items() if i & world.items}  # a plant with no id in the pack is moot
        for kind, species, file in (("flora", plants, "species_exempt.json"),
                                    ("fauna", fauna(idx_dir, world), "fauna_exempt.json")):
            feeds, before = species_systems(world, foods, kitchen, maps, species), len(short)
            exempt = set(json.load(open(os.path.join(here, file), encoding="utf-8"))["species"])
            for name, (s, items) in sorted(feeds.items()):
                if len(s) < 2 and name not in exempt:
                    short.append(name)
                    print(f"{kind} {name}: feeds {', '.join(sorted(s)) or 'nothing'} ({', '.join(sorted(items)[:3])})")
            gone = sorted(n for n in exempt if n in feeds and len(feeds[n][0]) >= 2)
            stale += gone
            for n in gone:
                print(f"warn    {kind} {n} now feeds two systems: remove it from {file}")
            for n in sorted(exempt - feeds.keys()):
                stale.append(n)
                print(f"warn    {kind} {n} is not judged (not in the pack, or drops nothing): remove it from {file}")
            print(f"{len(feeds)} {kind} species: {len(short) - before} feed fewer than two systems and are not exempt "
                  f"({len([n for n in exempt if n in feeds and len(feeds[n][0]) < 2])} exempt in {file})")
    return 1 if errs or short else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
