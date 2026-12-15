#!/usr/bin/env python3
"""Generates the forging step's data (#141): metals, the part wheel, heat sources, anvils, quench baths, the hammer
and stone-anvil tags, the quality and temper modifiers, and the steel anvil's block assets with placeholder textures.

Run from anywhere: python3 mods/exile-tinkers/tools/gen_forging.py. Edit the tables below, rerun, commit the output.
`--profiles` writes only the profile rows, their lean modifiers and their lang (#2912): those read our own sprites,
so they need no Tinkers jar.
"""
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

from tinkers_sprites import jar, rows

ROOT = Path(__file__).resolve().parents[1] / "src" / "main" / "resources"
DATA = ROOT / "data" / "exile_tinkers"
ASSETS = ROOT / "assets" / "exile_tinkers"
FORGING = DATA / "exile" / "forging"

# Metals: Materials tab "On the anvil" column. work_temp in °C; anvil tier 0 stone, 1 iron (vanilla), 2 steel.
METALS = {
    "copper": dict(tag="c:ingots/copper", material="tconstruct:copper", work_temp=300, cold_work=True, anvil=0,
                   treatment="work_harden"),
    "bronze": dict(tag="c:ingots/bronze", material="tconstruct:bronze", work_temp=600, cold_work=True, anvil=1,
                   treatment="work_harden"),
    "iron": dict(tag="c:ingots/iron", material="tconstruct:iron", work_temp=900, anvil=1, treatment="hot_work"),
    "steel": dict(tag="c:ingots/steel", material="tconstruct:steel", work_temp=950, anvil=2, treatment="quench",
                  quench_in=["exile_tinkers:water", "exile_tinkers:brine", "exile_tinkers:oil",
                             "exile_tinkers:forge_oil"]),
    # The rest of the Materials tab (#305). Soft metals are worked cold and never temper.
    "rose_gold": dict(tag="c:ingots/rose_gold", material="tconstruct:rose_gold", work_temp=300, cold_work=True,
                      anvil=0, treatment="work_harden"),
    "electrum": dict(tag="c:ingots/electrum", material="tconstruct:electrum", work_temp=300, cold_work=True,
                     anvil=0, treatment="work_harden"),
    "lead": dict(tag="c:ingots/lead", material="tconstruct:lead", work_temp=150, cold_work=True, anvil=0,
                 treatment="work_harden"),
    "silver": dict(tag="c:ingots/silver", material="tconstruct:silver", work_temp=300, cold_work=True, anvil=0,
                   treatment="work_harden"),
    "amethyst_bronze": dict(tag="c:ingots/amethyst_bronze", material="tconstruct:amethyst_bronze", work_temp=600,
                            cold_work=True, anvil=1, treatment="work_harden"),
    # Verdigris alloy (#934), Act 3: copper with verdigris, soft (Materials tab "On the anvil"), so worked cold like
    # bronze and work-hardened.
    "verdigris_alloy": dict(tag="c:ingots/verdigris_alloy", material="exile_tinkers:verdigris_alloy", work_temp=600,
                            cold_work=True, anvil=1, treatment="work_harden"),
    # Bell metal is brittle: struck cold it cracks, so it is worked hot.
    "bellbronze": dict(tag="c:ingots/bellbronze", material="exile_tinkers:bellbronze", work_temp=700, anvil=1,
                       treatment="hot_work"),
    "scorchsteel": dict(tag="c:ingots/scorchsteel", material="exile_tinkers:scorchsteel", work_temp=1000, anvil=2,
                        treatment="quench", quench_in=["exile_tinkers:lava"]),
    # Hot-worked at Blazing: their working heat is above a Hot fire's (1400 °C), so only a seething blaze reaches it.
    "cobalt": dict(tag="c:ingots/cobalt", material="tconstruct:cobalt", work_temp=1500, anvil=2, treatment="hot_work"),
    "manyullyn": dict(tag="c:ingots/manyullyn", material="tconstruct:manyullyn", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    "hepatizon": dict(tag="c:ingots/hepatizon", material="tconstruct:hepatizon", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    # The Undergarden's metals (#616): froststeel takes a cold quench like steel; forgotten metal is Act 5, worked
    # at a seething blaze like cobalt.
    "froststeel": dict(tag="c:ingots/froststeel", material="exile_tinkers:froststeel", work_temp=900, anvil=2,
                       treatment="quench", quench_in=["exile_tinkers:water", "exile_tinkers:brine"]),
    "forgotten": dict(tag="c:ingots/forgotten_metal", material="exile_tinkers:forgotten", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    # Cinderite (#1337), Act 5: the Slag Regent's metal, the one that cuts Foundry stone; a Nether metal worked at a
    # seething blaze on the steel anvil, like cobalt.
    "cinderite": dict(tag="c:ingots/cinderite", material="exile_tinkers:cinderite", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    # Oritech's adamant (#934), Act 7: hot-worked at a seething blaze on the steel anvil, like cobalt.
    "adamant": dict(tag="c:ingots/adamant", material="exile_tinkers:adamant", work_temp=1500, anvil=2,
                    treatment="hot_work"),
    # Starsteel (#934), Act 7: steel cast over a Nether Star; "quench and temper" (the materials table), so it takes
    # steel's quench at a seething blaze's heat on the steel anvil.
    "starsteel": dict(tag="c:ingots/starsteel", material="exile_tinkers:starsteel", work_temp=1500, anvil=2,
                      treatment="quench", quench_in=["exile_tinkers:water", "exile_tinkers:brine"]),
    # Enderite (#1073), Act 8: Exile Wilderness's outer-End metal, hot-worked at a seething blaze on the steel anvil.
    "enderite": dict(tag="c:ingots/enderite", material="exile_tinkers:enderite", work_temp=1500, anvil=2,
                     treatment="hot_work"),
    # Chiavellite (#3002), Act 9: the Iron Harrier's key metal. It is never melted (no smeltery fluid): hot-worked at
    # a seething blaze on the steel anvil, and pressed hot into hangar keys.
    "chiavellite": dict(tag="c:ingots/chiavellite", material="exile_tinkers:chiavellite", work_temp=1500, anvil=2,
                        treatment="hot_work"),
    # Drawsteel (#3078), Act 7: the Hundredcar's drawbar steel. Never melted (no smeltery fluid): hot-worked at a
    # seething blaze on the steel anvil.
    "drawsteel": dict(tag="c:ingots/drawsteel", material="exile_tinkers:drawsteel", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    # The six mod metals (#3511; Ian, 2026-12-14: "they all get tinkers materials"). Nickel is worked at a Hot fire;
    # the rest at a seething blaze, on the steel anvil. Sky steel and iridium alloy have no #c:ingots tag of their
    # mods' own that the pack can rely on, so INGOT_TAGS below gives them one.
    "nickel": dict(tag="c:ingots/nickel", material="exile_tinkers:nickel", work_temp=1200, anvil=2,
                   treatment="hot_work"),
    "energite": dict(tag="c:ingots/energite", material="exile_tinkers:energite", work_temp=1500, anvil=2,
                     treatment="hot_work"),
    "sky_steel": dict(tag="c:ingots/sky_steel", material="exile_tinkers:sky_steel", work_temp=1500, anvil=2,
                      treatment="hot_work"),
    "prometheum": dict(tag="c:ingots/prometheum", material="exile_tinkers:prometheum", work_temp=1500, anvil=2,
                       treatment="hot_work"),
    "titanium": dict(tag="c:ingots/titanium", material="exile_tinkers:titanium", work_temp=1500, anvil=2,
                     treatment="hot_work"),
    "iridium": dict(tag="c:ingots/iridium_alloy", material="exile_tinkers:iridium", work_temp=1500, anvil=2,
                    treatment="hot_work"),
}
# Materials-tab metals with no row, and why (#305).
NO_ROW = {
    "cast iron (tconstruct:pig_iron)": "cast only, can't be hammered (Materials tab); it stays a smeltery cast",
    "brass": "casts cleanly; not a Tinkers material in the pack",
    "platinum": "Tinkers' platinum has no tool stats (catalysts and coins, not gear)",
    "netherite": "no Tinkers material in this Tinkers build; add a hot-worked row (1500 °C, steel anvil) with one",
    "duratium, engine bronze, gunmetal, drill carbide": "machine metals, not gear (material roles, #404)",
    "biosteel": "a machine metal, not gear (nickel, energite and prometheum have rows since #3511)",
}
# Ingot tags the pack's own metals need (Frontier makes the ingots; Tinkers tags its own).
INGOT_TAGS = {"bellbronze": "exile_frontier:bellbronze_ingot", "scorchsteel": "exile_frontier:scorchsteel_ingot",
              "cinderite": "exile_frontier:cinderite_ingot", "chiavellite": "exile_frontier:chiavellite_ingot",
              "drawsteel": "exile_frontier:drawsteel_ingot",
              "sky_steel": "megacells:sky_steel_ingot", "iridium_alloy": "celestech:iridium_alloy"}

# The part wheel: result, ingots in, the root (sprite pixel [x, y] where the lump is laid and drawn out from: a
# head's eye, a blade's tang), wheel order. The pattern is the part's own sprite, read from Tinkers' jar (#409);
# a namespaced part (the gun parts) reads its sprite through Exile Tinkers' own item model.
PARTS = [
    ("pick_head", 2, [9, 3], 10),
    ("small_axe_head", 2, [7, 5], 20),
    ("adze_head", 2, [12, 6], 30),
    ("small_blade", 2, [4, 11], 40),
    ("tool_binding", 1, [7, 7], 50),
    ("hammer_head", 4, [11, 5], 60),
    ("broad_axe_head", 4, [5, 5], 70),
    ("broad_blade", 4, [4, 12], 80),
    ("large_plate", 4, [8, 8], 90),
    ("exile_tinkers:gun_barrel", 3, [2, 13], 100),   # drawn from the breech (bottom left of the drawn sprite, #492)
    ("exile_tinkers:gun_lock", 1, [4, 6], 110),
    # Plate armor (#305): ingots as Tinkers' casts take them, the lump laid at the plate's centre.
    ("helmet_plating", 3, [7, 5], 120),
    ("chestplate_plating", 6, [7, 7], 130),
    ("leggings_plating", 5, [7, 6], 140),
    ("maille", 2, [7, 8], 150),
    # No boots plating yet: its two boots don't touch, so one lump can't be drawn into both (DrawGrid has one root).
]
# Profiles (#2912): a blade or a plate drawn out to another outline. Each is a part-wheel row of its own, right after
# the straight part it shapes, with the same ingots: (part, sprite set, ingots, the straight row's order). The outline
# is the profile's own sprite (textures/item/tool/parts/profile/<set>_<profile>.png, docs/sprite-style.md), and the
# root is where the lump is laid on it. The straight part is the plain row above: a part with no stamp is straight.
PROFILED = [
    ("small_blade", "blade", 2, 40),
    ("broad_blade", "blade", 4, 80),
    ("large_plate", "plate", 4, 90),
]
PROFILE_ROOTS = {
    "blade": {"curved": [3, 12], "leaf": [3, 12], "broad": [3, 12]},   # the tang, bottom left
    "plate": {"curved": [8, 8], "leaf": [8, 8], "broad": [8, 8]},     # the centre
}
# Profile leans: {stat: multiplier}, name, flavour, description. Straight has none.
PROFILES = {
    "curved": ({"tconstruct:attack_speed": 0.10, "tconstruct:durability": -0.05}, "Curved", "Draws as it cuts",
               "Drawn out to a curve: 10% more attack speed, 5% less durability."),
    "leaf": ({"tconstruct:attack_damage": 0.08, "tconstruct:attack_speed": -0.05}, "Leaf", "Weight to the point",
             "Drawn out to a leaf: 8% more damage, 5% less attack speed."),
    "broad": ({"tconstruct:durability": 0.15, "tconstruct:attack_speed": -0.05}, "Broad", "Metal behind the edge",
              "Drawn out broad: 15% more durability, 5% less attack speed."),
}

# Keys of the work bar this replaced, and of the action-bar lines the cue kit replaced (#392), dropped from the lang file.
DROPPED = ["exile_tinkers.forging.too_cold"] + [f"exile_tinkers.forging.move.{m}"
                                                 for m in ("draw", "hit", "punch", "bend", "upset")] + [
    f"exile_tinkers.forging.{k}" for k in ("status", "status_idle", "heating", "heat_ready", "anvil_too_soft",
                                           "needs_ingots", "no_parts", "already_worked", "done", "cooled",
                                           "wrong_bath", "quenched", "quenched_unread", "cracked")]

# Exile Core's Heat.at answers first (a lit Kiln Hatch, the Blast Furnace hearth, #exile_core:heat/* tags); these rows
# are the fallback for blocks that don't know their own heat. The vanilla furnace and blast furnace are retired (#416).
HEAT_SOURCES = [
    {"block": "minecraft:campfire", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:soul_campfire", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:smoker", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:lava", "heat": "hot"},
    {"block": "minecraft:lava_cauldron", "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "smouldering"}, "heat": "fire"},
    {"block": "create:blaze_burner", "state": {"blaze": "fading"}, "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "kindled"}, "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "seething"}, "heat": "blazing"},
]

# The Anvil is Tinkers' anvil, named and tiered by its metal (Ian's card, 2026-12-06): it works any metal no harder
# than its own, so its tier is its metal's own "anvil" below. The pack's iron and steel anvils are retired into it;
# their rows stay so placed ones still forge.
ANVILS = [
    {"blocks": "#exile_tinkers:forging/stone_anvils", "tier": 0, "cap": "plain"},
    {"blocks": "#exile_tinkers:forging/metal_anvils", "tier": 1, "tier_from_metal": True},
    {"blocks": "exile_tinkers:iron_anvil", "tier": 1},
    {"blocks": "exile_tinkers:steel_anvil", "tier": 2},
]
METAL_ANVILS = ["tconstruct:tinkers_anvil", "tconstruct:scorched_anvil"]

QUENCH = {
    "water": dict(fluid_tag="minecraft:water", blocks=["minecraft:water_cauldron"], crack_chance=0.15),
    "brine": dict(fluid_tag="c:brine", crack_chance=0.05),
    "oil": dict(fluid_tag="c:plant_oil", crack_chance=0.0),
    "forge_oil": dict(fluid_tag="c:forge_oil", crack_chance=0.0, quality_bonus=1),
    "lava": dict(fluid_tag="minecraft:lava", blocks=["minecraft:lava_cauldron"], crack_chance=0.0),
}

STONE_ANVILS = ["minecraft:stone", "minecraft:smooth_stone", "minecraft:andesite", "minecraft:polished_andesite",
                "minecraft:granite", "minecraft:polished_granite", "minecraft:diorite", "minecraft:polished_diorite",
                "minecraft:deepslate", "minecraft:polished_deepslate", "minecraft:tuff", "minecraft:polished_tuff",
                "minecraft:basalt", "minecraft:polished_basalt", "minecraft:smooth_basalt"]
HAMMERS = ["#exile_tinkers:hammerstones", "tconstruct:sledge_hammer", "tconstruct:vein_hammer",
           "exile_tinkers:warhammer"]

STATS = ["tconstruct:durability", "tconstruct:attack_damage", "tconstruct:mining_speed"]
# Grade: (stat multiplier, extra upgrade slots, extra ability slots, name, flavour, description)
QUALITY = {
    "rough": (-0.10, 0, 0, "Rough", "Hammered, not forged", "A clumsy forging: 10% less durability, damage and mining speed."),
    "fine": (0.05, 1, 0, "Fine", "A clean forging", "A clean forging: 5% more durability, damage and mining speed, and one more upgrade slot."),
    "superior": (0.10, 1, 0, "Superior", "Every blow told", "An efficient forging: 10% more durability, damage and mining speed, and one more upgrade slot."),
    "masterwork": (0.15, 2, 1, "Masterwork", "Struck without a wasted blow", "A perfect forging: 15% more durability, damage and mining speed, two more upgrade slots and one more ability slot."),
}
# Temper: {stat: multiplier}, name, flavour, description
TEMPER = {
    "soft": ({"tconstruct:durability": -0.10, "tconstruct:mining_speed": -0.10}, "Soft", "Never hardened",
             "Steel left soft (never quenched, or quenched too cold): 10% less durability and mining speed."),
    "straw": ({"tconstruct:attack_damage": 0.10, "tconstruct:mining_speed": 0.10, "tconstruct:durability": -0.15},
              "Straw temper", "Holds an edge", "Quenched hot: 10% more damage and mining speed, 15% less durability."),
    "bronze": ({"tconstruct:attack_damage": 0.03, "tconstruct:durability": 0.05}, "Bronze temper", "Hard and tough",
               "Quenched after a short wait: 3% more damage and 5% more durability."),
    "blue": ({"tconstruct:durability": 0.25, "tconstruct:attack_damage": -0.05}, "Blue temper", "Springs back",
             "Quenched after a long wait: 25% more durability, 5% less damage."),
}

# Folds (#302, Smithing 30): one ingot of a partner folded into a piece before the first blow; the row's id names the
# pattern the part shows (FoldPattern). With the Damascus perk (Smithing 40) the part carries the trait onto the tool.
# Mokume-gane (Act 2): copper with silver or gold. Damascus (Act 4): steel with the other Act 4 steels.
FOLDS = {
    "mokume_gane": {"metal": "exile_tinkers:copper", "with": ["c:ingots/silver", "c:ingots/gold"]},
    "damascus": {"metal": "exile_tinkers:steel", "with": ["c:ingots/scorchsteel", "c:ingots/froststeel"]},
}
# Fold traits: {stat: multiplier}, extra upgrade slots, name, flavour, description
FOLD_TRAITS = {
    "mokume_gane": ({}, 1, "Mokume-gane", "Wood-grain metal",
                    "Copper folded with silver or gold: one more upgrade slot."),
    "damascus": ({"tconstruct:durability": 0.10, "tconstruct:attack_damage": 0.05}, 0, "Damascus", "Watered steel",
                 "Two steels folded together: 10% more durability and 5% more damage."),
}

LANG = {
    "block.exile_tinkers.workpiece": "Workpiece",
    "block.exile_tinkers.steel_anvil": "Steel Anvil",
    "exile_tinkers.forging.tooltip.heat": "%1$s °C",
    "exile_tinkers.forging.blank": "%1$s Blank",
    "exile_tinkers.forging.tooltip.work": "%1$s of %2$s drawn out",
    "exile_tinkers.forging.tooltip.forged": "%1$s, forged by %2$s",
    "exile_tinkers.forging.tooltip.temper": "Temper: %1$s",
    "exile_tinkers.forging.temper.soft": "soft",
    "exile_tinkers.forging.temper.straw": "straw",
    "exile_tinkers.forging.temper.bronze": "bronze",
    "exile_tinkers.forging.temper.blue": "blue",
    "exile_tinkers.forging.quality.rough": "Rough",
    "exile_tinkers.forging.quality.plain": "Plain",
    "exile_tinkers.forging.quality.fine": "Fine",
    "exile_tinkers.forging.quality.superior": "Superior",
    "exile_tinkers.forging.quality.masterwork": "Masterwork",
}


def write(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def modifier(boosts: dict, upgrades: int = 0, abilities: int = 0) -> dict:
    modules = [{"type": "tconstruct:stat_boost", "each_level": v, "operation": "multiply_base", "stat": k}
               for k, v in boosts.items()]
    if upgrades:
        modules.append({"type": "tconstruct:modifier_slot", "name": "upgrades", "flat": upgrades})
    if abilities:
        modules.append({"type": "tconstruct:modifier_slot", "name": "abilities", "flat": abilities})
    return {"level_display": "tconstruct:no_levels", "modules": modules}


def textures() -> None:
    from PIL import Image  # gap filler only: tools/textures/wake_hall.py draws the steel anvil

    def make(name: str, base: tuple, edge: tuple) -> None:
        out = ASSETS / "textures" / "block" / f"{name}.png"
        if out.exists():  # drawn art (f490c11d) is owned by hand; only fill a gap
            return
        img = Image.new("RGBA", (16, 16), base)
        for i in range(16):
            for j in (0, 15):
                img.putpixel((i, j), edge)
                img.putpixel((j, i), edge)
        for i in range(2, 14, 3):
            img.putpixel((i, 7), edge)
        out.parent.mkdir(parents=True, exist_ok=True)
        img.save(out)

    make("steel_anvil", (92, 98, 108, 255), (58, 62, 70, 255))
    make("steel_anvil_top", (128, 134, 146, 255), (74, 78, 88, 255))


def profile_rows(path: Path) -> list:
    """A profile sprite as 16 rows of '#' and '.', top row first; it must be one piece, so one lump draws it all."""
    img = Image.open(path).convert("RGBA")
    if img.size != (16, 16):
        raise SystemExit(f"{path.name}: expected a 16x16 sprite, got {img.size}")
    px = img.load()
    grid = ["".join("#" if px[x, y][3] > 0 else "." for x in range(16)) for y in range(16)]
    cells = {(x, y) for y in range(16) for x in range(16) if grid[y][x] == "#"}
    if not cells:
        raise SystemExit(f"{path.name}: draws nothing")
    seen, todo = set(), [next(iter(cells))]
    while todo:
        x, y = todo.pop()
        if (x, y) in seen:
            continue
        seen.add((x, y))
        todo += [c for c in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if c in cells]
    if seen != cells:
        raise SystemExit(f"{path.name}: the outline is in more than one piece")
    return grid


def profiles() -> dict:
    """Writes the profile rows and their lean modifiers; returns their lang keys."""
    lang = {}
    sprites = ASSETS / "textures" / "item" / "tool" / "parts" / "profile"
    for part, kind, ingots, order in PROFILED:
        for step, name in enumerate(PROFILES, start=1):
            pattern = profile_rows(sprites / f"{kind}_{name}.png")
            root = PROFILE_ROOTS[kind][name]
            if pattern[root[1]][root[0]] != "#":
                raise SystemExit(f"{part} {name}: root {root} is not on the sprite")
            write(FORGING / "parts" / f"{part}_{name}.json", {"result": f"tconstruct:{part}", "profile": name,
                                                              "ingots": ingots, "root": root, "order": order + step,
                                                              "pattern": pattern})
    for name, (boosts, title, flavor, desc) in PROFILES.items():
        write(DATA / "tinkering" / "modifiers" / f"profile_{name}.json", modifier(boosts))
        lang[f"modifier.exile_tinkers.profile_{name}"] = title
        lang[f"modifier.exile_tinkers.profile_{name}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.profile_{name}.description"] = desc
        lang[f"exile_tinkers.forging.profile.{name}"] = f"{title} profile"
    return lang


def write_lang(lang: dict, dropped=()) -> None:
    lang_path = ASSETS / "lang" / "en_us.json"
    existing = json.loads(lang_path.read_text(encoding="utf-8"))
    existing.update(lang)
    for key in dropped:
        existing.pop(key, None)
    lang_path.write_text(json.dumps(existing, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> None:
    if "--profiles" in sys.argv[1:]:
        lang = profiles()
        write_lang(lang)
        print(f"forging: {len(PROFILED) * len(PROFILES)} profile rows, {len(PROFILES)} leans, {len(lang)} lang keys")
        return
    for name, row in METALS.items():
        write(FORGING / "metals" / f"{name}.json", row)
    with zipfile.ZipFile(jar()) as z:
        for name, ingots, root, order in PARTS:
            pattern = rows(z, name)
            if pattern[root[1]][root[0]] != "#":
                raise SystemExit(f"{name}: root {root} is not on the sprite")
            result = name if ":" in name else f"tconstruct:{name}"
            write(FORGING / "parts" / f"{result.split(':')[1]}.json", {"result": result, "ingots": ingots,
                                                       "root": root, "order": order, "pattern": pattern})
    for metal, item in INGOT_TAGS.items():
        write(DATA.parent / "c" / "tags" / "item" / "ingots" / f"{metal}.json",
              {"values": [{"id": item, "required": False}]})
    write(FORGING / "heat_sources.json", {"sources": HEAT_SOURCES})
    write(FORGING / "anvils.json", {"anvils": ANVILS})
    for name, row in QUENCH.items():
        write(FORGING / "quench" / f"{name}.json", row)
    write(DATA / "tags" / "block" / "forging" / "stone_anvils.json", {"values": STONE_ANVILS})
    write(DATA / "tags" / "block" / "forging" / "metal_anvils.json",
          {"values": [{"id": b, "required": False} for b in METAL_ANVILS]})
    # Every forging metal makes an Anvil (the Tinkers material the anvil recipe takes, datapack tables/tinkers_anvil_material).
    write(DATA / "tinkering" / "tags" / "materials" / "anvil_metals.json",
          {"values": [{"id": row["material"], "required": False} for row in METALS.values()]})
    write(DATA / "tags" / "item" / "forging" / "hammers.json",
          {"values": [v if v.startswith("#") or v.startswith("exile_tinkers") else {"id": v, "required": False}
                      for v in HAMMERS]})
    lang = dict(LANG)
    for grade, (mult, up, ab, name, flavor, desc) in QUALITY.items():
        write(DATA / "tinkering" / "modifiers" / f"quality_{grade}.json", modifier({s: mult for s in STATS}, up, ab))
        lang[f"modifier.exile_tinkers.quality_{grade}"] = name
        lang[f"modifier.exile_tinkers.quality_{grade}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.quality_{grade}.description"] = desc
    for name, row in FOLDS.items():
        write(FORGING / "folds" / f"{name}.json", row)
    for fold, (boosts, up, name, flavor, desc) in FOLD_TRAITS.items():
        write(DATA / "tinkering" / "modifiers" / f"fold_{fold}.json", modifier(boosts, up))
        lang[f"modifier.exile_tinkers.fold_{fold}"] = name
        lang[f"modifier.exile_tinkers.fold_{fold}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.fold_{fold}.description"] = desc
    for temper, (boosts, name, flavor, desc) in TEMPER.items():
        write(DATA / "tinkering" / "modifiers" / f"temper_{temper}.json", modifier(boosts))
        lang[f"modifier.exile_tinkers.temper_{temper}"] = name
        lang[f"modifier.exile_tinkers.temper_{temper}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.temper_{temper}.description"] = desc

    # The retired steel anvil (placed ones stay): vanilla's template_anvil model with our textures, its blockstate
    # rotations and drop. No recipe: the Anvil of steel is Tinkers' anvil.
    write(ASSETS / "models" / "block" / "steel_anvil.json",
          {"parent": "minecraft:block/template_anvil",
           "textures": {"particle": "exile_tinkers:block/steel_anvil", "body": "exile_tinkers:block/steel_anvil",
                        "top": "exile_tinkers:block/steel_anvil_top"}})
    write(ASSETS / "models" / "item" / "steel_anvil.json", {"parent": "exile_tinkers:block/steel_anvil"})
    write(ASSETS / "blockstates" / "steel_anvil.json", {"variants": {
        "facing=north": {"model": "exile_tinkers:block/steel_anvil", "y": 180},
        "facing=east": {"model": "exile_tinkers:block/steel_anvil", "y": 270},
        "facing=south": {"model": "exile_tinkers:block/steel_anvil"},
        "facing=west": {"model": "exile_tinkers:block/steel_anvil", "y": 90}}})
    # The workpiece is drawn by its renderer; the model only gives breaking particles.
    write(ASSETS / "models" / "block" / "workpiece.json", {"textures": {"particle": "minecraft:block/iron_block"}})
    write(ASSETS / "blockstates" / "workpiece.json", {"variants": {"": {"model": "exile_tinkers:block/workpiece"}}})
    write(DATA / "loot_table" / "blocks" / "steel_anvil.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "exile_tinkers:steel_anvil"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write(DATA.parent / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json",
          merge_tag(DATA.parent / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json",
                    "exile_tinkers:steel_anvil"))
    textures()

    lang.update(profiles())
    write_lang(lang, DROPPED)
    print(f"forging: {len(METALS)} metals, {len(PARTS)} parts, {len(QUENCH)} baths, {len(lang)} lang keys")


def merge_tag(path: Path, value: str) -> dict:
    tag = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"values": []}
    if value not in tag["values"]:
        tag["values"].append(value)
    return tag


if __name__ == "__main__":
    main()
