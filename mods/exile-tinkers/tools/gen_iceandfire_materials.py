"""Ice and Fire's three Tinkers materials (Ian, 2026-12-06, "Materials next"; #2496): dragon bone, dragon scale and sea
serpent scale. Each has its own verb (docs/progression/material-roles.md): dragon bone strikes dragons harder
(Dragonbane, data-only, an entity tag), dragon scale turns fire and magic aside (Dragonhide), sea serpent scale
lets a wearer breathe and swim deep (Tinkers' own respiration and depth strider). Writes definition, stats, traits,
recipe, render, the dragons entity tag, two data-only modifiers and lang. Run from the repo root:
    python3 mods/exile-tinkers/tools/gen_iceandfire_materials.py mods/exile-tinkers/src/main/resources
"""
import json, os, sys

R = sys.argv[1]
COND = {"type": "neoforge:mod_loaded", "modid": "iceandfire"}
SERPENT = ["blue", "bronze", "deepblue", "green", "purple", "red", "teal"]
MATERIALS = {
    "dragonbone": dict(
        sort=40, tier=3, items=[{"item": "iceandfire:dragonbone"}], fallbacks=["bone", "metal"],
        palette=["2a2118", "4a3d2e", "7a6a52", "a8987a", "cdbf9f", "e6dcc2", "f7f1e0"],
        stats={"tconstruct:arrow_shaft": {}, "tconstruct:binding": {},
               "tconstruct:grip": {"accuracy": 0.05, "durability": 0.0, "melee_damage": 2.5},
               "tconstruct:handle": {"durability": 0.1, "melee_damage": 0.05, "melee_speed": 0.05, "mining_speed": 0.0},
               "tconstruct:head": {"durability": 700, "melee_attack": 3.0, "mining_speed": 4.0,
                                   "mining_tier": "minecraft:iron"},
               "tconstruct:limb": {"accuracy": 0.05, "draw_speed": 0.0, "durability": 700, "velocity": 0.1}},
        trait="exile_tinkers:dragonbane", name="Dragon Bone", flavor="Bone that remembers its owner's kin"),
    "dragonscale": dict(
        sort=41, tier=3, items=[{"item": "iceandfire:dragonscales"}], fallbacks=["metal"],
        palette=["1a1d16", "2c3324", "44503a", "5f7050", "7f9468", "a3b887", "cbddb0"],
        stats={"tconstruct:maille": {},
               "tconstruct:plating_boots": {"armor": 3.0, "durability": 460, "toughness": 2.5},
               "tconstruct:plating_chestplate": {"armor": 8.0, "durability": 590, "toughness": 2.5},
               "tconstruct:plating_helmet": {"armor": 3.0, "durability": 480, "toughness": 2.5},
               "tconstruct:plating_leggings": {"armor": 6.0, "durability": 550, "toughness": 2.5},
               "tconstruct:plating_shield": {"durability": 640, "toughness": 2.5}},
        trait="exile_tinkers:dragonhide", name="Dragon Scale", flavor="Fire slides off, and so does magic"),
    "sea_serpent_scale": dict(
        sort=42, tier=3, items=[{"item": f"iceandfire:sea_serpent_scales_{c}"} for c in SERPENT], fallbacks=["metal"],
        palette=["06222a", "0b3a44", "12586a", "1c7a8a", "2fa0aa", "6cc8c8", "b8ecea"],
        stats={"tconstruct:maille": {},
               "tconstruct:plating_boots": {"armor": 2.0, "durability": 400, "toughness": 1.0},
               "tconstruct:plating_chestplate": {"armor": 7.0, "durability": 520, "toughness": 1.0},
               "tconstruct:plating_helmet": {"armor": 2.0, "durability": 420, "toughness": 1.0},
               "tconstruct:plating_leggings": {"armor": 5.0, "durability": 490, "toughness": 1.0},
               "tconstruct:plating_shield": {"durability": 560, "toughness": 1.0}},
        trait=None, name="Sea Serpent Scale", flavor="Light armour for the deep; any colour of scale"),
}


def w(path, obj):
    p = os.path.join(R, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main():
    lang = {}
    for n, m in MATERIALS.items():
        base = "data/exile_tinkers/tinkering/materials"
        w(f"{base}/definition/{n}.json", {"condition": COND, "craftable": False, "hidden": False,
                                           "sortOrder": m["sort"], "tier": m["tier"]})
        w(f"{base}/stats/{n}.json", {"stats": m["stats"]})
        traits = [{"level": 1, "name": m["trait"]}] if m["trait"] else [
            {"level": 1, "name": "tconstruct:respiration"}, {"level": 1, "name": "tconstruct:depth_strider"}]
        w(f"{base}/traits/{n}.json", {"default": traits})
        w(f"data/exile_tinkers/recipe/materials/{n}.json",
          {"neoforge:conditions": [COND], "type": "tconstruct:material",
           "ingredient": m["items"][0] if len(m["items"]) == 1 else m["items"],
           "material": f"exile_tinkers:{n}", "needed": 1, "value": 1})
        pal = {k: "FF" + c.upper() for k, c in zip(("000", "063", "102", "140", "178", "216", "255"), m["palette"])}
        w(f"assets/exile_tinkers/tinkering/materials/{n}.json",
          {"color": "FF" + m["palette"][5].upper(), "fallbacks": m["fallbacks"],
           "generator": {"transformer": {"type": "tconstruct:recolor_sprite",
                                         "color_mapping": {"type": "tconstruct:grey_to_color", "palette": pal}}}})
        lang[f"material.exile_tinkers.{n}"] = m["name"]
        lang[f"material.exile_tinkers.{n}.flavor"] = m["flavor"]
    w("data/exile_tinkers/tags/entity_type/dragons.json", {"values": [
        {"id": f"iceandfire:{e}", "required": False} for e in
        ("fire_dragon", "ice_dragon", "lightning_dragon", "black_frost_dragon")] + ["minecraft:ender_dragon"]})
    mods = "data/exile_tinkers/tinkering/modifiers"
    w(f"{mods}/dragonbane.json", {"level_display": "tconstruct:single_level", "modules": [
        {"type": "tconstruct:conditional_melee_damage", "each_level": 4.0, "percent": False,
         "target": {"type": "mantle:tag", "tag": "exile_tinkers:dragons"}}]})
    prot = lambda tag: {"type": "tconstruct:protection", "each_level": 3.0, "damage_source": {
        "type": "mantle:and", "predicates": ["mantle:can_protect", {"type": "mantle:tag", "tag": tag}]}}
    w(f"{mods}/dragonhide.json", {"level_display": "tconstruct:single_level", "modules": [
        prot("tconstruct:protection/fire"), prot("tconstruct:protection/magic")]})
    lang.update({
        "modifier.exile_tinkers.dragonbane": "Dragonbane",
        "modifier.exile_tinkers.dragonbane.flavor": "A dragon's own bone, turned on its kin",
        "modifier.exile_tinkers.dragonbane.description": "Extra damage against dragons.",
        "modifier.exile_tinkers.dragonhide": "Dragonhide",
        "modifier.exile_tinkers.dragonhide.flavor": "Fire slides off, and so does magic",
        "modifier.exile_tinkers.dragonhide.description": "Protects against fire and magic damage."})
    path = os.path.join(R, "assets/exile_tinkers/lang/en_us.json")
    with open(path) as f:
        d = json.load(f)
    d.update({k: v for k, v in lang.items() if k not in d})
    with open(path, "w") as f:
        json.dump(d, f, indent=2, ensure_ascii=False)
        f.write("\n")


main()
