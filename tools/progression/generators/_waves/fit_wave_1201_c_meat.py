#!/usr/bin/env python3
"""Fit Drop the Meat in and extend its meat drops to the pack's own animals (Ian, 1 Dec 2026: "extend, of course").

    python3 -I tools/progression/generators/_waves/fit_wave_1201_c_meat.py --index DIR

DIR is a content index (index_pack.sh; pack-run/content-index). Safe to re-run. Writes:
  - the extension: one loot modifier per butchery cut (Alex's Mobs Delight's five cuts: game, predator, small game,
    fowl, reptile) adding that cut to every pack animal with no meat drop, chosen by its Systema class and order
    (exile_core taxonomy), and a loot table for each such animal that has none;
  - Farmer's Delight cutting-board recipes that turn Drop the Meat's species meats into the kitchen's cuts (minced
    beef, mutton chops, chicken cuts), so they reach every Farmer's Delight dish;
  - recipe rules removing the cooking of the cut items, Exile Core food rows (foods/dropthemeat.json), food.csv rows
    (upserted), the food matrix entry, and fit_wave_1201_c_meat.json beside this file (every file written).

The calls are in docs/progression/design-calls-mod-wave-1201-c.md, "Drop the Meat".
"""
import glob, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "../..")))
import fit_wave_1129d as w  # noqa: E402  (write, write_rules, write_matrix, sub, take, row, cut_row)
from ledger_rows import upsert  # noqa: E402

NS, AMCD = "dropthemeat", "amcdelight"
REPORT = os.path.join(HERE, "fit_wave_1201_c_meat.json")
TAXA = os.path.join(w.ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/taxonomy")
FD = "farmersdelight"
KNIFE = {"tag": "farmersdelight:tools/knives"}

# Drop the Meat's vanilla animals: raw item -> (act of its mob in fauna.csv, nutrition, FD cut it breaks into, count)
MEATS = {"allay": (1, 2, "chicken_cuts", 1), "armadillo": (1, 2, "chicken_cuts", 1), "axolotl": (1, 2, "chicken_cuts", 1),
         "bat": (0, 1, "chicken_cuts", 1), "bear": (5, 3, "minced_beef", 2), "bee": (0, 2, None, 0),
         "camel": (3, 3, "minced_beef", 2), "cat": (0, 2, "minced_beef", 1), "dolphin": (1, 3, "minced_beef", 2),
         "fox": (1, 2, "minced_beef", 1), "goat": (3, 3, "mutton_chops", 2), "horse": (0, 3, "minced_beef", 2),
         "llama": (1, 3, "minced_beef", 2), "parrot": (3, 1, "chicken_cuts", 1), "sniffer": (1, 3, "minced_beef", 3),
         "strider": (4, 3, "minced_beef", 2), "turtle": (1, 2, "chicken_cuts", 2), "villager": (0, 3, None, 0),
         "wolf": (0, 2, "minced_beef", 1)}
MOB_OF = {"bear": "panda", "horse": "horse, donkey and mule", "llama": "llama and trader llama", "cat": "cat and ocelot",
          "villager": "villager and wandering trader"}
# Cut, each to the pack mod that already owns the animal's meat (one mod per animal) or as a construct
CUT = {"squid": ("oceansdelight:tentacles", "Ocean's Delight owns squid (tentacles); config enableSquidMeat and "
                 "enableGlowSquidMeat off"),
       "frog": ("crabbersdelight:raw_frog_leg", "Crabber's Delight owns frog legs; config enableFrogMeat off"),
       "iron_golem": ("minecraft:iron_ingot", "a golem is a construct, not meat (automata family); config off"),
       "red_meat": (f"{AMCD}:game_cut", "Alex's Mobs Delight's game cut is the one generic red meat; no source upstream"),
       "white_meat": (f"{AMCD}:fowl_cut", "Alex's Mobs Delight's fowl cut is the one generic white meat"),
       "monster_meat": ("minecraft:rotten_flesh", "rotten flesh is the monster meat; no source upstream")}
CUT_NUGGET = {"frozen_golem_nugget": "a snow golem is player-built from snow: endless food breaks finite-early (rule 5)",
              "cooked_golem_nugget": "cooked from the cut frozen golem nugget"}

# The extension. Cut by Systema class and order; Alex's Mobs and Alex's Caves are their Delights' butchery, vanilla
# is Drop the Meat's own tables, Exile mods keep their own drops; people (Primates) are never meat.
OWNED_ELSEWHERE = {"alexsmobs", "alexscaves", "minecraft", "exile_commons", "exile_legends", "exile_frontier",
                   "exile_scp", "exile_wilderness", "ribbits", "butterflies",
                   "goety"}  # Goety's beasts are summons, servants and undead, not game (#3131)
SKIP_WORDS = ("summon", "peacemaker", "_player", "follower", "servant", "_part", "_tail", "piglin")
# an undead witch's cat; a cow variant that drops beef; a boss with its own feast; the quest ram (one per world)
SKIP = {"enderzoology:wither_cat", "meadow:wooly_cow", "twilightforest:minoshroom", "twilightforest:quest_ram",
        # #3131: bosses with their own worth-money tables, summoned or undead beasts, familiars, people and mounts
        "monsterexpansion:ignathos", "monsterexpansion:leivekilth", "monsterexpansion:rakoth",
        "monsterexpansion:arborix", "goety:hellhound", "goety:stormhound", "goety:cerberus", "goety:black_beast",
        "goety:ravaged", "goety:armored_ravager", "goety:vampire_bat", "ars_nouveau:lily", "ars_nouveau:nook",
        "iceandfire:siren", "iceandfire:hippogryph", "aether:aerwhale", "mobs_of_mythology:pegasus", "quark:shiba"}
SMALL = {"Rodentia", "Lagomorpha", "Eulipotyphla", "Chiroptera", "Cingulata"}
COUNT = {"game": (1, 2), "predator": (1, 2), "small_game": (1, 1), "fowl": (1, 1), "reptile": (1, 2)}
MEATY = ("meat", "beef", "pork", "mutton", "chicken", "venison", "ribs", "fillet", "steak", "_cut", "haunch",
         "drumstick", "bushmeat", "morsel", "raw_")


def cut_for(cls, order):
    if cls == "Aves":
        return "fowl"
    if cls in ("Reptilia", "Amphibia"):
        return "reptile"
    if cls == "Mammalia" and order != "Primates":
        return "predator" if order == "Carnivora" else "small_game" if order in SMALL else "game"
    return None


def load_index(idx):
    tables = {}
    for f in glob.glob(os.path.join(idx, "*.json")):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except ValueError:
            continue
        tables.update({k: v for k, v in d.get("loot_tables", {}).items() if "entities/" in k})
    return tables


def entries(o):
    if isinstance(o, dict):
        if o.get("type") in ("minecraft:item", "minecraft:loot_table") and isinstance(o.get("name", o.get("value")), str):
            yield o["type"], o.get("name", o.get("value"))
        for v in o.values():
            yield from entries(v)
    elif isinstance(o, list):
        for v in o:
            yield from entries(v)


def has_meat(tables, key, depth=0):
    mob = key.split("/")[-1]
    for kind, name in entries(tables.get(key, {})):
        if kind == "minecraft:loot_table":
            if depth < 3 and has_meat(tables, name, depth + 1):
                return True
        elif any(m in name for m in MEATY) or name.split(":")[1] == mob:
            return True
    return False


def animals(tables):
    genera = json.load(open(os.path.join(TAXA, "genera.json"), encoding="utf-8"))
    found = {}
    for f in sorted(glob.glob(os.path.join(TAXA, "species", "*.json"))):
        ns = os.path.basename(f)[:-5]
        if ns in OWNED_ELSEWHERE:
            continue
        for mob, name in json.load(open(f, encoding="utf-8")).items():
            g = genera.get(name.split()[0]) if isinstance(name, str) else None
            eid = f"{ns}:{mob}"
            if g and eid not in SKIP and not any(s in mob for s in SKIP_WORDS):
                c = cut_for(g[1], g[2])
                if c:
                    found[eid] = c
    indexed = {t.split(":")[0] for t in tables}  # a mod whose jar the index lacks is left alone (#3131)
    return {e: c for e, c in sorted(found.items())
            if e.split(":")[0] in indexed and not has_meat(tables, table_id(e))}


def table_id(eid):
    ns, mob = eid.split(":")
    return f"{ns}:entities/{mob}"


def cut_table(cut):
    lo, hi = COUNT[cut]
    on_fire = {"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}
    fns = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}},
           {"function": "minecraft:furnace_smelt", "conditions": [on_fire]},
           {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting",
            "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]
    return {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": f"{AMCD}:{cut}_cut", "functions": fns}],
        "conditions": [{"condition": "minecraft:killed_by_player"}]}]}


def write_extension(found, tables):
    by_cut, mods = {}, []
    for eid, cut in found.items():
        by_cut.setdefault(cut, []).append(eid)
    for cut, mobs in sorted(by_cut.items()):
        w.write(os.path.join(w.DP, NS, "loot_table/exile/butchery", cut + ".json"), cut_table(cut))
        have = [table_id(e) for e in mobs if table_id(e) in tables]
        for e in mobs:  # an animal with no loot table of its own gets one: the cut alone
            if table_id(e) not in tables:
                ns, mob = e.split(":")
                if not any(t.startswith(ns + ":") for t in tables):
                    continue  # the index lacks this mod's jar: its own table may hold meat (#3131)
                path = os.path.join(w.DP, ns, "loot_table/entities", mob + ".json")
                if os.path.exists(path):  # never overwrite a table the data pack already has (#3131): add to it
                    have.append(table_id(e))
                    continue
                w.write(path, cut_table(cut))
        if have:
            terms = [{"condition": "neoforge:loot_table_id", "loot_table_id": t} for t in have]
            w.write(os.path.join(w.DP, NS, "loot_modifiers/exile/butchery", cut + ".json"), {
                "type": "neoforge:add_table", "conditions": [{"condition": "minecraft:any_of", "terms": terms}],
                "table": f"{NS}:exile/butchery/{cut}"})
            mods.append(f"{NS}:exile/butchery/{cut}")
    glm = os.path.join(w.DP, "neoforge/loot_modifiers/global_loot_modifiers.json")
    cur = json.load(open(glm, encoding="utf-8"))
    keep = [e for e in cur["entries"] if not e.startswith(f"{NS}:exile/") or e in mods]  # existing order stays
    cur["entries"] = keep + [m for m in mods if m not in keep]
    w.write(glm, cur)
    return by_cut


def write_recipes():
    for meat, (_, _, fd_cut, n) in MEATS.items():
        if fd_cut:
            w.write(os.path.join(w.DP, NS, "recipe/exile/cutting", f"raw_{meat}.json"), {
                "type": "farmersdelight:cutting", "ingredients": [{"item": f"{NS}:raw_{meat}"}], "tool": KNIFE,
                "result": [{"item": {"id": f"{FD}:{fd_cut}", "count": n}}],
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": FD}]})
    gone = [f"{NS}:{p}_{m}" for m in CUT for p in ("raw", "cooked")] + [f"{NS}:{n}" for n in CUT_NUGGET]
    w.write_rules(NS, outputs_=gone)


def write_foods():
    foods = {}
    for meat, (_, nut, _, _) in MEATS.items():
        kc = nut * 80
        foods[f"{NS}:raw_{meat}"] = dict(calories=kc, carbs=0, protein=kc // 30, fat=kc // 60, vitamins=0, tier="raw",
                                         group="raw_meat", poison=0.3 if meat in ("bat", "bee", "villager") else 0.1)
        foods[f"{NS}:cooked_{meat}"] = dict(calories=kc + 120, carbs=0, protein=(kc + 120) // 30, fat=(kc + 120) // 60,
                                            vitamins=0, tier="campfire", group="cooked")
    for p, kc in (("piglin_porkchop", 300), ("cooked_piglin_porkchop", 400), ("villager_nose", 80)):
        foods[f"{NS}:{p}"] = dict(calories=kc, carbs=0, protein=kc // 30, fat=kc // 40, vitamins=0,
                                  tier="campfire" if p.startswith("cooked") else "raw",
                                  group="cooked" if p.startswith("cooked") else "raw_meat", **({} if p.startswith("cooked") else {"poison": 0.2}))
    w.write(os.path.join(w.FOODS, NS + ".json"), foods)


def ledger(by_cut):
    R, rows = w.row, []
    camp = dict(station="minecraft:campfire", skill="cooking", level=1)
    rows.append(R(NS, f"{NS}:*", "", "item", 0, "Dropped by its vanilla animal (Drop the Meat's loot modifiers)",
                  notes="Catch-all; rows below override. Verb: every animal is meat. Butcher trades off (config; no emeralds)"))
    for meat, (act, _, fd_cut, n) in MEATS.items():
        mob = MOB_OF.get(meat, meat.replace("_", " "))
        tail = f"; cutting board with a dagger: {n} {FD}:{fd_cut}" if fd_cut else ""
        rows.append(R(NS, f"{NS}:raw_{meat}", f"Raw {meat.title()}", "item", act, f"Dropped by the {mob}",
                      notes=f"Keep: the {mob}'s meat{tail}"))
        rows.append(R(NS, f"{NS}:cooked_{meat}", f"Cooked {meat.title()}", "item", act,
                      f"Campfire, smoker or furnace: raw {meat}", **camp))
    rows.append(R(NS, f"{NS}:piglin_porkchop", "Piglin Porkchop", "item", 4, "Dropped by piglins and brutes",
                  notes="Keep: cutting board with a dagger gives three Farmer's Delight bacon (upstream)"))
    rows.append(R(NS, f"{NS}:cooked_piglin_porkchop", "Cooked Piglin Porkchop", "item", 4,
                  "Campfire, smoker or furnace: piglin porkchop", **camp))
    rows.append(R(NS, f"{NS}:villager_nose", "Villager Nose", "item", 0, "Now and then dropped by villagers",
                  notes="Keep: cooks into a slime ball (upstream)"))
    for m, (rb, why) in CUT.items():
        for p in ("raw", "cooked"):
            rows.append(w.cut_row(NS, f"{NS}:{p}_{m}", f"{p.title()} {m.replace('_', ' ').title()}", "item", rb, why))
    for n, why in CUT_NUGGET.items():
        rows.append(w.cut_row(NS, f"{NS}:{n}", n.replace("_", " ").title(), "item", "minecraft:snowball", why))
    rows.append(R(NS, "mechanic:dropthemeat:butcher_trades", "Butcher meat trades", "mechanic", "-", "Off (config)",
                  change="cut", mech="config", rb="exile_commons coins", notes="No emeralds (rule 8)"))
    total = sum(len(v) for v in by_cut.values())
    detail = "; ".join(f"{c} cut: {', '.join(sorted(m))}" for c, m in sorted(by_cut.items()))
    rows.append(R(NS, "mechanic:dropthemeat:pack_butchery", "Meat from every pack animal", "mechanic", 0,
                  "Killed by a player: an animal with no meat drop gives Alex's Mobs Delight's cut for its Systema "
                  "class and order (game, predator, small game, fowl, reptile); cooked if it burned",
                  change="loot", mech="datapack", notes=f"{total} animals (fit_wave_1201_c_meat.py). {detail}"))
    upsert(os.path.join(w.LEDGER, "food.csv"), rows)
    w.WRITTEN.append("docs/progression/ledger/food.csv")
    return len(rows)


MATRIX = {"name": "Drop the Meat (extended to the pack's animals)", "subsystems": {"meat": w.sub(
        "Meat from every animal", "survive", 0,
        "Every animal you kill feeds you: vanilla animals drop their own meat, every pack animal with none drops "
        "the butchery cut of its kind, and the meats break into Farmer's Delight's cuts on the cutting board.",
        [w.take("exile_core:taxonomy", "gate", "Systema class and order pick the cut"),
         w.take("amcdelight:dishes", "hook", "the butchery hands out its five cuts (game, predator, small game, fowl, "
                "reptile) through loot modifiers, for every pack animal with no meat of its own"),
         w.take("farmersdelight:kitchen", "gate", "the cutting board, where its meats are cut"),
         w.take("exile_core:food", "hook", "calories and spoilage")],
        leaf="Ends in the body.")}}


def write_matrix():
    path = os.path.join(w.ROOT, "docs/progression/matrix/food.json")
    if json.load(open(path, encoding="utf-8")).get("mods", {}).get(NS) == MATRIX:
        return  # unchanged: leave the hand-laid file as it is (#3131)
    w.write_matrix("food", NS, MATRIX)


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip())
        return 2
    tables = load_index(argv[argv.index("--index") + 1])
    w.WRITTEN.clear()
    by_cut = write_extension(animals(tables), tables)
    write_recipes()
    write_foods()
    n = ledger(by_cut)
    write_matrix()
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": n, "animals": {c: len(m) for c, m in by_cut.items()}}), "report",
          os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
