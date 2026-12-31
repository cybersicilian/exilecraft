#!/usr/bin/env python3
"""Write the dye roster's data from docs/progression/dyes.json (docs/dyes.md, #1532).

    python3 tools/progression/gen_dyes.py           (write)
    python3 tools/progression/gen_dyes.py --check   (fail when a written file is stale, missing or orphaned)

Writes, and owns every file in these folders:
    datapacks/exile-progression/data/exile_core/exile/ingredient_roles/finish_*.json  mineral pigments for surfaces
    mods/exile-core/src/main/resources/data/exile_core/tags/item/finishes/  dye and milled gem by colour
    datapacks/exile-progression/data/exile_core/recipe/dyestuff/        new plant and animal dye routes, by hand
    datapacks/exile-progression/data/exile_core/recipe/milling/dyestuff_*  the same in bulk at Create's millstone
    mods/exile-core/src/main/resources/data/exile_core/exile_core/dye_kind/  one wearable dye kind per file
    mods/exile-core/src/main/resources/data/exile_core/recipe/wearable_dye/  how each kind is made
    mods/exile-core/src/main/resources/data/exile_core/tags/item/nacre.json  the lustre mordant
    mods/exile-core/src/main/resources/data/exile_core/recipe/paint/  the 16 paints and the two coats (#1555)
    mods/exile-core/src/main/resources/data/exile_core/tags/item/paint_binders.json  what binds a paint
    mods/exile-wilderness/src/main/resources/data/exile_wilderness/tags/worldgen/biome/dye_plant/  where each rare
        dye plant grows
    mods/exile-commons/src/main/resources/data/exile_commons/exile/profession_wares/dyer.json  the Dyer's stock (#1537)
    datapacks/exile-progression/data/exile_core/loot_table/boss_dyes/  one vial table per boss-dropped dye (#1539)
    datapacks/exile-progression/data/exile_core/loot_modifiers/boss_dyes/  adds each to its boss's kill table
and keeps its own entries (exile_core:boss_dyes/...) in the datapack's shared global_loot_modifiers.json.

Every recipe carries a neoforge:item_exists condition on the items that may not exist yet (a source from a mod, a
new item, the wearable dye), so nothing errors before its lane lands.

Dye kind file (the contract Exile Core's DyeKind codec reads):
    name      English name, shown as the item's name
    program   how it is drawn (dyes.json "programs")
    colours   palette, six hex digits each, in order
    act       the act it can first be made
    reads     status dyes only: health, depth, hour, warmth or speed

A boss's signature dye (#1539) is either made from its drop (a source, as the Warden's sculk catalyst) or, with no
source, dropped as the vial itself: its "drop" names the loot table the boss's kill rolls, and a global loot modifier
adds 1-2 vials of the kind there. A boss not built yet rolls no table, so its vial waits for its loot table.
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROSTER = os.path.join(ROOT, "docs/progression/dyes.json")
DP = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core")
WILD = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness")
COMMONS = os.path.join(ROOT, "mods/exile-commons/src/main/resources/data/exile_commons")
OWNED = {  # folder -> filename prefix the generator owns in it
    os.path.join(DP, "recipe/dyestuff"): "",
    os.path.join(DP, "exile/ingredient_roles"): "finish_",
    os.path.join(CORE, "tags/item/finishes"): "",
    os.path.join(DP, "recipe/milling"): "dyestuff_",
    os.path.join(CORE, "exile_core/dye_kind"): "",
    os.path.join(CORE, "recipe/wearable_dye"): "",
    os.path.join(CORE, "recipe/paint"): "",
    os.path.join(WILD, "tags/worldgen/biome/dye_plant"): "",
    os.path.join(DP, "loot_table/boss_dyes"): "",
    os.path.join(DP, "loot_modifiers/boss_dyes"): "",
}
GLM = os.path.join(ROOT, "datapacks/exile-progression/data/neoforge/loot_modifiers/global_loot_modifiers.json")
BOSS_DYES = "exile_core:boss_dyes/"
ITEM = "exile_core:wearable_dye"
# Vanilla's DyeColor texture diffuse colours, the base each mordant works from.
DIFFUSE = {"white": "f9fffe", "orange": "f9801d", "magenta": "c74ebd", "light_blue": "3ab3da", "yellow": "fed83d",
           "lime": "80c71f", "pink": "f38baa", "gray": "474f52", "light_gray": "9d9d97", "cyan": "169c9c",
           "purple": "8932b8", "blue": "3c44aa", "brown": "835432", "green": "5e7c16", "red": "b02e26",
           "black": "1d1d21"}


def slug(item_id):
    return item_id.replace(":", "_").replace("/", "_")


def exists(*items):
    """The NeoForge condition that every named item is registered."""
    return [{"type": "neoforge:item_exists", "item": i} for i in items]


def ingredient(ref):
    return {"tag": ref[1:]} if ref.startswith("#") else {"item": ref}


def dyestuff(d):
    out = {}
    for s in d["sources"]:
        if s.get("existing"):
            continue
        routes = s.get("routes", ["grid", "milling"])
        dye = f"minecraft:{s['colour']}_dye"
        name = f"{s['colour']}_dye_from_{slug(s['item'])}.json"
        if "grid" in routes:
            out[os.path.join(DP, "recipe/dyestuff", name)] = {
                "neoforge:conditions": exists(s["item"]),
                "type": "minecraft:crafting_shapeless", "category": "misc", "group": f"{s['colour']}_dye",
                "ingredients": [{"item": s["item"]}],
                "result": {"id": dye, "count": d["routes"]["grid"]}}
        if "milling" in routes:
            out[os.path.join(DP, "recipe/milling", "dyestuff_" + name)] = {
                "neoforge:conditions": exists(s["item"]),
                "type": "create:milling", "ingredients": [{"item": s["item"]}], "processing_time": 50,
                "results": [{"id": dye, "count": d["routes"]["milling"]}]}
    return out


def wearable(item_kind, ingredients, needs, count=1):
    return {"neoforge:conditions": exists(ITEM, *needs), "type": "minecraft:crafting_shapeless",
            "category": "misc", "group": "exile_core:wearable_dye",
            "ingredients": ingredients + [{"item": "minecraft:glass_bottle"}],
            "result": {"id": ITEM, "count": count, "components": {"exile_core:dye_kind": f"exile_core:{item_kind}"}}}


def kinds(d):
    out = {}
    kdir, rdir = os.path.join(CORE, "exile_core/dye_kind"), os.path.join(CORE, "recipe/wearable_dye")
    for m in d["mordants"]:
        mordant = {"tag": m["tag"]} if m.get("tag") else {"item": m["item"]}
        needs = [] if m.get("tag") else [m["item"]]
        for c in d["colours"]:
            kid = f"{m['id']}_{c}"
            out[os.path.join(kdir, kid + ".json")] = {
                "name": f"{m['name']} {c.replace('_', ' ').title()}", "program": m["program"],
                "colours": [DIFFUSE[c]], "act": 0}
            out[os.path.join(rdir, kid + ".json")] = wearable(kid, [{"tag": f"c:dyes/{c}"}, mordant], needs)
    for e in d["effects"]:
        kind = {"name": e["name"], "program": e["program"], "colours": e["colours"], "act": e["act"]}
        if e.get("reads"):
            kind["reads"] = e["reads"]
        out[os.path.join(kdir, e["id"] + ".json")] = kind
        if not e["source"]:
            continue  # a boss drops this one as the vial itself (boss_drops)
        out[os.path.join(rdir, e["id"] + ".json")] = wearable(
            e["id"], [ingredient(s) for s in e["source"]], [s for s in e["source"] if not s.startswith("#")],
            e.get("makes", 1))
    nacre = next(m for m in d["mordants"] if m.get("tag") == "exile_core:nacre")
    out[os.path.join(CORE, "tags/item/nacre.json")] = {
        "values": [{"id": i, "required": False} for i in nacre["items"]]}
    return out


def finishes(d):
    """Dry pigments work as surface colour. Keep food, dye mixing, effects and glass staining separate."""
    recipes = [
        "ae2:network/cables/*", "create:crafting/*", "railways:crafting/palettes/*", "simulated:*",
        "tfmg:crafting/materials/*", "dndecor:crafting/*", "dndesires:crafting/*",
        "farmersdelight:*canvas_sign", "hearth_and_timber:*_plaster", "wok_and_bowl:*", "mcwholidays:*",
        "mcwroofs:gutter_*", "tide:bobbers/*", "modulargolems:*_config_card", "fossilslegacy:*_cultivator",
        "exile_core:paint/*",
    ]
    out = {}
    for color in d["colours"]:
        dye = "#c:dyes/" + color
        out[os.path.join(CORE, "tags/item/finishes", color + ".json")] = {
            "values": [dye, {"id": f"exile_tinkers:{color}_gem_powder", "required": False}]}
        out[os.path.join(DP, "exile/ingredient_roles", f"finish_{color}.json")] = {
            "role": "#exile_core:finishes/" + color, "stands_for": [dye, f"minecraft:{color}_dye"],
            "recipes": recipes}
    return out


def paint(d):
    """A dye (or a coat's source), a binder and a bottle make one pot of paint."""
    p, out = d["paint"], {}
    item, binder = p["item"], {"tag": p["binder_tag"]}
    rdir = os.path.join(CORE, "recipe/paint")

    def pot(kind, first, needs):
        return {"neoforge:conditions": exists(item, *needs), "type": "minecraft:crafting_shapeless", "category": "misc",
                "group": "exile_core:paint", "ingredients": [first, binder, {"item": "minecraft:glass_bottle"}],
                "result": {"id": item, "count": 1, "components": {"exile_core:paint": kind}}}
    for c in d["colours"]:
        out[os.path.join(rdir, c + ".json")] = pot(c, {"tag": f"c:dyes/{c}"}, [])
    for coat in p["coats"]:
        for s in coat["sources"]:
            out[os.path.join(rdir, f"{coat['id']}_from_{slug(s)}.json")] = pot(coat["id"], {"item": s}, [s])
    out[os.path.join(CORE, "tags/item/paint_binders.json")] = {
        "values": [{"id": b["item"], "required": False} for b in p["binders"]]}
    return out


def biomes(d):
    return {os.path.join(WILD, "tags/worldgen/biome/dye_plant", p["id"] + ".json"):
            {"values": [{"id": b, "required": False} for b in p["biomes"]]} for p in d["rare_plants"]}


# The Dyer's prices in copper (100 to a topaz). A rare plant sells to the Dyer for a third of what an effect dye from it
# costs; both rise with the act the plant opens at. A pot of paint costs about a dozen plain dyes and a bottle.
PLANT_COPPER, EFFECT_COPPER, PAINT_COPPER, COAT_COPPER = 20, 60, 24, 60


def dyer(d):
    """The Dyer's stock, as Terraria's dye trader and painter (#1537): every paint and coat; the effect dyes of the
    rare plants growing round the town (each ware tagged with its plant's biome tag, so a town sells the dyes of its
    own land), each from its act; and the rare plants bought back for coins by their act."""
    effects = {e["id"]: e for e in d["effects"]}
    wares, seen = [], set()
    for c in d["colours"]:
        wares.append({"item": d["paint"]["item"], "components": {"exile_core:paint": c}, "copper": PAINT_COPPER,
                      "per_day": 4})
    for coat in d["paint"]["coats"]:
        wares.append({"act": coat["act"], "item": d["paint"]["item"], "components": {"exile_core:paint": coat["id"]},
                      "copper": COAT_COPPER, "per_day": 2})
    for p in d["rare_plants"]:
        for eid in p["feeds"]:
            if (p["id"], eid) in seen:
                continue
            seen.add((p["id"], eid))
            act = max(p["act"], effects[eid]["act"])
            wares.append({"act": act, "item": ITEM, "components": {"exile_core:dye_kind": f"exile_core:{eid}"},
                          "copper": EFFECT_COPPER * (1 + act), "per_day": 1,
                          "biomes": f"#exile_wilderness:dye_plant/{p['id']}"})
    buys = [{"act": p["act"], "item": f"exile_wilderness:{p['id']}", "copper": PLANT_COPPER * (1 + p["act"]),
             "per_day": 8} for p in d["rare_plants"]]
    return {os.path.join(COMMONS, "exile/profession_wares/dyer.json"): {
        "_comment": "The Dyer's stock (#1537, docs/dyes.md): the 16 paints and two coats; the effect dyes of the rare "
                    "dye plants whose biome tag holds the town's centre, from their act; and the rare plants bought "
                    "for coins by their act. Written by tools/progression/gen_dyes.py from docs/progression/dyes.json.",
        "picks": len(wares), "wares": wares, "buys": buys}}


def boss_drops(d):
    """Each boss-dropped dye: a table of 1-2 vials of its kind, and a modifier adding it to the boss's kill table; the
    shared modifier list keeps every entry not ours in order, ours after them."""
    out, names = {}, []
    for e in d["effects"]:
        if not e.get("drop"):
            continue
        out[os.path.join(DP, "loot_table/boss_dyes", e["id"] + ".json")] = {
            "type": "minecraft:generic", "pools": [{"rolls": 1, "entries": [{
                "type": "minecraft:item", "name": ITEM, "functions": [
                    {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                    {"function": "minecraft:set_components",
                     "components": {"exile_core:dye_kind": f"exile_core:{e['id']}"}}]}]}]}
        out[os.path.join(DP, "loot_modifiers/boss_dyes", e["id"] + ".json")] = {
            "type": "neoforge:add_table", "table": BOSS_DYES + e["id"],
            "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": e["drop"]}]}
        names.append(BOSS_DYES + e["id"])
    with open(GLM) as f:
        glm = json.load(f)
    keep = [n for n in glm.get("entries", []) if not n.startswith(BOSS_DYES)]
    out[GLM] = {"replace": glm.get("replace", False), "entries": keep + names}
    return out


def main():
    with open(ROSTER) as f:
        d = json.load(f)
    files = {**dyestuff(d), **kinds(d), **paint(d), **finishes(d), **biomes(d), **dyer(d), **boss_drops(d)}
    texts = {p: json.dumps(v, indent=2) + "\n" for p, v in files.items()}
    check = "--check" in sys.argv
    errs = []
    for folder, prefix in OWNED.items():
        if os.path.isdir(folder):
            for name in os.listdir(folder):
                p = os.path.join(folder, name)
                if name.startswith(prefix) and name.endswith(".json") and p not in texts:
                    if check:
                        errs.append(f"orphan {os.path.relpath(p, ROOT)}")
                    else:
                        os.remove(p)
    for p, text in sorted(texts.items()):
        try:
            with open(p) as f:
                same = f.read() == text
        except OSError:
            same = False
        if same:
            continue
        if check:
            errs.append(f"stale {os.path.relpath(p, ROOT)}")
        else:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w") as f:
                f.write(text)
    for e in errs:
        print("FAIL", e)
    print(f"{len(texts)} files" + (f": {len(errs)} problems, run tools/progression/gen_dyes.py" if errs else ""))
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main())
