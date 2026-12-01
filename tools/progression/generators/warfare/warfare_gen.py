#!/usr/bin/env python3
"""Superb Warfare in the pack, shaped around base defence (docs/warfare.md; Ian, 2026-11-29).

Kept: barbed wire (Act 1), sandbags and dragon teeth (3), traps (3), crewed guns (mortar 4, Type-63 4, TOW 5,
Annihilator 10), the H/PJ-11 CIWS (7, shoots down incoming fire), the Wave-Force tower (9), every vehicle (9 and 10).
Held to docs/progression/README.md's rules (2026-11-29 pass): the laser tower, EDD and FuMO25 radar cut for the pack's
own turrets, claymore and fire control; its motors merged into the pack's; battery-pack tiers merged into one; every
recipe metal picked by its role (material-roles.md), never as an act gate: the act is Engineering's level.
Cut: every hand gun and its blueprint, research, parts and ammo (Iron's Arms and Create: Gunsmithing own guns); the
perk items and reforge table (perks become gun modifiers at the gunsmith's vise, #609); the naval
guns (Create Big Cannons with fire control); anti-tank mines; its tools and armor (gear rule); its ores and metals
(the pack's); its mobs, chest loot and mobs spawning with guns.

    python3 tools/progression/generators/warfare/warfare_gen.py SBW_JAR

Writes (idempotent; it owns these and clears them first):
  - docs/progression/ledger/warfare.csv (then run tools/progression/build.py)
  - datapacks/exile-progression/data/superbwarfare/: recipes off or rewritten (no blueprints, no cut parts,
    role metals), loot modifiers at chance 0, ore and mob biome modifiers off, no mob spawns with guns, and two entity
    tags (the CIWS shoots down fireballs and wither skulls; towers never seek townsfolk).
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/warfare.csv is kept by hand now. A run on 30 Nov changed 399 files (3+/12464- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/warfare.csv"), "generators/warfare/warfare_gen.py")
import csv, json, os, re, shutil, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/superbwarfare")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/warfare.csv")
NS = "superbwarfare"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
        "replaced_by", "notes"]
TABLE = "superbwarfare:vehicle_assembling_table"
GUNS = "Iron's Arms and Create: Gunsmithing guns (docs/guns-and-brewing.md)"
VISE = "gun modifiers seated at the gunsmith's vise (docs/warfare.md, Perks)"

# Kept items: id -> (act, gate in words, skill, note).
KEEP = {
    # Fortifications
    "sandbag": (3, "sand and paper", "construction", "soaks blasts: resistance 20, three times stone bricks; the Undermining's wall"),
    "barbed_wire": (1, "iron bars", "construction", "slows and cuts whatever walks through it: the approach"),
    "dragon_teeth": (3, "smooth stone and iron", "construction", "blast-proof (500) obstacle: stops big bodies and charges, not people"),
    # Traps
    "high_energy_explosives": (3, "gunpowder (chemistry), sugar, sand", "engineering", "the traps' charge"),
    "fusee": (3, "redstone and iron", "engineering", ""),
    "claymore_mine": (3, "a tripwire hook and explosives", "engineering", "directional mine: the gate trap"),
    "c4_bomb": (3, "explosives and a clock", "engineering", "timed or set off by the detonator"),
    "detonator": (3, "a redstone torch and a copper sheet", "engineering", "plastic swapped for copper: a switch carries power"),
    "defuser": (3, "its recipe", "engineering", "makes a mine safe to lift"),
    "m18_smoke_grenade": (4, "its recipe", "engineering", "smoke screen; hides a sortie from turrets and mobs"),
    "vehicle_smoke_ammo": (9, "an M18", "engineering", ""),
    # Power and parts
    "cell": (3, "redstone, gold and iron", "engineering", ""), "battery": (3, "copper and redstone", "engineering", ""),
    "small_battery_pack": (5, "copper, lead, glass and redstone", "engineering", "lead-acid: iron swapped for lead; the one battery pack"),
    "charging_station": (7, "a blast furnace and cells", "engineering", "relays FE to towers and vehicles in range; its fuel burner is off"),
    "laser_unit": (9, "diamond, steel, amethyst", "engineering", "the Wave-Force tower's and Annihilator's emitter"),
    "cannon_core": (5, "steel and a precision mechanism", "engineering", "gun action swapped for Create's precision mechanism"),
    "primer": (3, "flint and copper", "engineering", ""), "grain": (3, "copper and gunpowder", "engineering", "propellant"),
    "he_head": (4, "steel and explosives", "engineering", ""), "seeker": (5, "quartz, compass, comparator", "engineering", ""),
    "missile_engine": (5, "copper, iron, a firework rocket", "engineering", ""),
    "iff": (7, "copper, lapis, redstone", "engineering", "friend or foe: towers spare whoever carries it"),
    "vehicle_assembling_table": (4, "steel and a smithing table", "engineering", "the emplacement and vehicle bench"),
    "container": (4, "made by the assembling table", "engineering", "an emplacement or vehicle, packed to place"),
    "small_container": (4, "made by the assembling table", "engineering", ""),
    "vehicle_deployer": (9, "its recipe", "engineering", ""), "superb_item_interface": (4, "a hopper and steel", "engineering", "loads emplacements from pipes and funnels"),
    # Crewed guns and their ammunition
    "mortar_barrel": (4, "steel sheets", "engineering", ""), "mortar_bipod": (4, "steel", "engineering", ""),
    "mortar_base_plate": (4, "steel sheets", "engineering", ""),
    "mortar_deployer": (4, "barrel, bipod, base plate", "engineering", "indirect fire over the wall"),
    "mortar_shell": (4, "steel, explosives, a fuse", "engineering", ""), "mortar_shell_wp": (4, "blaze powder (Act 4)", "engineering", ""),
    "mortar_shell_smoke": (4, "its recipe", "engineering", ""),
    "firing_parameters": (4, "a target block and paper", "engineering", ""),
    "monitor": (4, "amethyst and a brass sheet", "engineering", "plastic swapped for brass: an instrument"),
    "artillery_indicator": (4, "a spyglass and a monitor", "engineering", "marks where the mortars fall"),
    "small_rocket": (4, "copper, explosives, grain", "engineering", "Type-63 rounds"),
    "medium_rocket_ap": (4, "its recipe", "engineering", ""), "medium_rocket_he": (4, "its recipe", "engineering", ""),
    "medium_rocket_cm": (4, "its recipe", "engineering", ""), "ap_head": (4, "steel", "engineering", "tungsten rod swapped for steel"),
    "cm_head": (4, "its recipe", "engineering", ""), "gs_head": (4, "its recipe", "engineering", ""),
    "wp_head": (4, "blaze powder", "engineering", ""),
    "grenade_40mm": (4, "its recipe", "engineering", "cluster bomblets for cluster warheads"),
    "wheel": (4, "wool and iron", "engineering", "the Type-63's carriage; vehicles"),
    "tow_missile": (5, "its recipe", "engineering", "TOW round"),
    "medium_anti_ground_missile": (5, "a warhead, seeker and missile engine", "engineering", "TOW round; recipe was a Javelin missile"),
    "small_shell_ap": (7, "lead and copper", "engineering", "CIWS round; tungsten rod swapped for lead (mass)"),
    "small_shell_he": (7, "its recipe", "engineering", ""), "small_shell_aa": (7, "its recipe", "engineering", "anti-air"),
    "small_shell_gs": (7, "its recipe", "engineering", ""),
    # Act 9 metals that are this mod's own
    "tungsten_rod": (9, "tungsten (Act 9)", "smithing", ""),
    "raw_cemented_carbide_powder": (9, "tungsten dust", "smithing", ""),
    "cemented_carbide_ingot": (9, "tungsten dust, blasted", "smithing", "the towers' and tanks' armor metal"),
    "cemented_carbide_block": (9, "nine ingots", "smithing", ""),
    # Late towers and parts
    "drone": (5, "a motor, propellers, a cell", "engineering", "the watch's eye: scout the approach"),
    "propeller": (5, "planks and iron", "engineering", ""),
}
# Vehicle parts, ammunition and tools that only vehicles use: Act 9 unless listed in KEEP.
VEHICLE_PARTS = {"wheel", "track", "large_propeller", "light_armament_module", "medium_armament_module",
                 "heavy_armament_module", "armor_plate", "vehicle_key", "creative_vehicle_key", "towline", "tow_bar",
                 "repair_tool", "vehicle_damage_analyzer", "vehicle_reset_kit", "flying_flare_ammo", "skin_spray",
                 "small_aerial_bomb", "medium_aerial_bomb", "large_aerial_bomb", "medium_anti_air_missile",
                 "large_anti_air_missile", "large_anti_ground_missile", "extra_large_anti_ground_missile",
                 "medium_shell_ap", "medium_shell_he", "medium_shell_gs", "medium_shell_aa", "large_shell_he",
                 "large_shell_ap", "large_shell_cm", "large_shell_gs", "large_shell_wp", "swarm_drone",
                 "rifle_ammo", "heavy_ammo", "rifle_ammo_box", "ammo_box", "aircraft_catapult", "catapult_controller",
                 "catapult_shuttle", "tactical_terminal", "monitor_clear"}
# Emplacements and vehicles (entity results of the assembling table): id -> act.
EMPLACEMENTS = {"mortar": 4, "type_63": 4, "tow": 5, "hpj_11": 7, "waveforce_tower": 9, "annihilator": 10}
VERBS = {"mortar": "indirect fire over the wall", "type_63": "a rocket salvo saturates one spot",
         "tow": "a wire-guided missile for one big target", "hpj_11": "shoots down incoming fire and fliers",
         "waveforce_tower": "self-aiming area blast on FE", "annihilator": "crewed energy cannon, the last muster's gun"}
HEAVY = {"yx_100", "t_90a", "m_1a_2", "ztz_99a", "prism_tank", "a_10a", "ac_130h", "kirov", "mi_28", "ju_87",
         "kv_16", "tom_6", "j_16", "fh_77bw", "plz_05"}
CUT_EMPLACEMENTS = {
    "mk_42": ("createbigcannons cannons with Exile fire control", "naval gun: repeats Create Big Cannons"),
    "mle_1934": ("createbigcannons cannons with Exile fire control", "naval gun: repeats Create Big Cannons"),
    "bl_132": ("createbigcannons cannons with Exile fire control", "naval gun: repeats Create Big Cannons"),
    "laser_tower": ("creategbd guardian beam turret", "a self-aiming beam with no ammunition: Guardian Beam's job"),
}
# Cut items: id (or a regex) -> (replaced_by, why).
CUT = [
    (r".*_blueprint$|.*_blueprint_data_chip$|data_chip_substrate|.*_research_module$|blueprint_research_table|"
     r".*_material_pack$|ancient_cpu|transcript", "Exile Tinkers gun plans and the act ladder",
     "blueprint research and loot packs: plans, not drops, set what can be built"),
    (r"(iron|steel|cemented_carbide|netherite|crystal)_(barrel|action|spring|trigger)$|empty_gun|vehicle_gun",
     "Exile Tinkers barrel, lock and stock", "gun parts for cut guns"),
    (r".*_perk_data_chip$|reforging_table|empty_perk|reforging|battle_of_wits", VISE, "perks go to the vise"),
    (r"(handgun|shotgun|sniper)_ammo(_box)?$|buckshot|taser_electrode|rpg_rocket_.*|javelin_missile|"
     r"creative_ammo_box|shortcut_pack|potion_mortar_shell", "Iron's Arms and CGS rounds", "ammunition for cut guns"),
    (r"knife|.*hammer$|cemented_carbide_(sword|pickaxe|axe|shovel|hoe)|t_baton|electric_baton|steel_pipe|crowbar|"
     r"military_shovel", "Tinkers tools and weapons", "gear rule"),
    (r"(ru|us|ge)_(helmet|chest)_.*|handsome_goggles|thermal_imaging_goggles|parachute|dog_tag",
     "Tinkers armor and the accessory pool", "gear rule"),
    (r"hand_grenade|rgo_grenade|lunge_mine", "cgs:frag_grenade", "one grenade (CGS, Act 3)"),
    (r"tm_62|ptkm_1r|blu_43_mine", "superbwarfare:claymore_mine", "anti-tank mines: no raider drives a vehicle"),
    (r"medical_kit", "First Aid and the medic role", "healing is First Aid's"),
    (r"biogas_generator", "the pack's power (Create, Crafts and Additions, Oritech)", "a second biomass generator"),
    (r"jump_pad|target_deployer|dps_generator_deployer|lucky_container|creative_charging_station|"
     r"creative_superb_item_interface|senpai_spawn_egg|steel_coil_spawn_egg|crust|beast|super_star_shooter",
     "nothing (test, joke or creative items)", ""),
    (r"engineering_plastic|slime_covered_leather", "the pack's plastic (Act 7)", "one plastic"),
    (r"edd", "superbwarfare:claymore_mine", "a second tripwire charge"),
    (r"fumo_25", "Exile fire control (CBC) and the artillery indicator", "a second fire-control system"),
    (r"(medium|large)_battery_pack", "superbwarfare:small_battery_pack (9 and 36)", "a bigger number of the same pack"),
]
# Metals and ores that are the pack's: id -> canonical.
MERGE = {"lead_ingot": "chemlib:lead_ingot", "lead_block": "chemlib:lead_metal_block", "steel_ingot": "alloyed:steel_ingot",
         "steel_block": "#c:storage_blocks/steel", "silver_ingot": "chemlib:silver_ingot",
         "silver_block": "chemlib:silver_metal_block", "tungsten_ingot": "chemlib:tungsten_ingot",
         "tungsten_block": "#c:storage_blocks/tungsten", "copper_plate": "#c:plates/copper",
         "steel_plate": "#c:plates/steel", "galena": "chemlib:lead_ingot", "raw_silver": "chemlib:silver_ingot",
         "scheelite": "chemlib:tungsten_ingot", "raw_galena_block": "chemlib:lead_ingot",
         "raw_silver_block": "chemlib:silver_ingot", "raw_scheelite_block": "chemlib:tungsten_ingot",
         "coal_powder": "#c:dusts/coal", "iron_powder": "#c:dusts/iron", "coal_iron_powder": "alloyed:steel_ingot",
         "tungsten_powder": "#c:dusts/tungsten", "motor": "createaddition:electric_motor",
         "large_motor": "oritech:motor"}
MERGE_ACT = {"electric_motor": 3, "motor": 7, "lead": 2, "silver": 2, "steel": 4, "tungsten": 9, "copper": 0, "coal": 0, "iron": 1}
ORES = {"galena_ore", "deepslate_galena_ore", "scheelite_ore", "deepslate_scheelite_ore", "silver_ore",
        "deepslate_silver_ore"}
# Ingredients from cut or merged items, swapped in kept recipes.
SUBST = {
    "superbwarfare:steel_barrel": {"item": "superbwarfare:mortar_barrel"},
    "superbwarfare:cemented_carbide_barrel": {"item": "superbwarfare:mortar_barrel"},
    "superbwarfare:cemented_carbide_action": {"item": "create:precision_mechanism"},
    "superbwarfare:common_material_pack": {"item": "create:precision_mechanism"},
    "superbwarfare:rare_material_pack": {"item": "create:precision_mechanism"},
    "superbwarfare:epic_material_pack": {"item": "create:precision_mechanism"},
    "superbwarfare:legendary_material_pack": {"item": "create:precision_mechanism"},
    "#c:plates/plastic@detonator": {"tag": "c:plates/copper"},
    "minecraft:netherite_block@annihilator": {"item": "superbwarfare:cemented_carbide_block"},
    "#c:ingots/netherite@heavy_armament_module": {"tag": "superbwarfare:ingots/cemented_carbide"},
    "minecraft:iron_ingot@small_battery_pack_assembling": {"tag": "c:ingots/lead"},
    "superbwarfare:tungsten_rod@small_shell_ap": {"tag": "c:ingots/lead"},
    "superbwarfare:tungsten_rod@ap_head": {"tag": "c:ingots/steel"},
    "#c:plates/plastic@early": {"tag": "c:plates/brass"},
}
# Recipes written whole: the TOW round was a converted Javelin missile.
CUSTOM = {"medium_anti_ground_missile": {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["h", "s", "e"],
    "key": {"h": {"item": "superbwarfare:he_head"}, "s": {"item": "superbwarfare:seeker"},
            "e": {"item": "superbwarfare:missile_engine"}},
    "result": {"count": 1, "id": "superbwarfare:medium_anti_ground_missile"}}}
# Recipes that may go off for a cut or later ingredient without a warning (reverse conversions).
QUIET_OFF = {"m18_smoke_grenade_from_vehicle_smoke_ammo"}
# Cut battery-pack tiers, counted in small packs.
PACK_COUNT = {"superbwarfare:medium_battery_pack": 9, "superbwarfare:large_battery_pack": 36}
# Entity tags the pack adds to: what the CIWS shoots down, and what no tower seeks.
TAGS = {"destroyable_projectile": ["minecraft:fireball", "minecraft:small_fireball", "minecraft:wither_skull"],
        "seek_blacklist": ["minecraft:villager", "minecraft:iron_golem", "minecraft:wandering_trader",
                           {"id": "exile_commons:townsperson", "required": False}]}


def cut_reason(i):
    for pat, by, why in CUT:
        if re.fullmatch(pat, i):
            return by, why
    return None


def classify(i, guns, vehicles, perks):
    """-> (act, change, replaced_by, gate, skill, notes)."""
    if i in perks:
        return "-", "cut", VISE, "", "", "perk"
    if i in KEEP:
        a, g, s, n = KEEP[i]
        return a, "keep" if "swapped" not in n and "was" not in n else "recipe", "", g, s, n
    if i in guns:
        return "-", "cut", GUNS, "", "", "hand guns are Iron's Arms' and CGS's"
    if i in ORES:
        return "-", "cut", "the pack's ores (datapacks/exile-ores)", "", "", "biome modifier off"
    if i in MERGE:
        m = MERGE[i]
        return MERGE_ACT[re.sub(r".*[:/]|_(ingot|metal_block|plate)$", "", m)], "merge", m, f"one item: {m}", "", \
            "one item per material (Almost Unified)"
    r = cut_reason(i)
    if r:
        return "-", "cut", r[0], "", "", r[1]
    if i in VEHICLE_PARTS or i in vehicles:
        return 9, "keep", "", "the assembling table, Engineering 65", "engineering", "vehicles are Act 9 and 10"
    return None


def ingredient_walk(node, recipe, act):
    """Swap cut ingredients in place; returns False when one is left that cannot be swapped."""
    ok = True
    if isinstance(node, list):
        for k, v in enumerate(node):
            if isinstance(v, str):
                m = re.fullmatch(r"(\d+ )?(#?[a-z0-9_]+:[a-z0-9_/]+)", v)
                if m and m.group(2).endswith("_blueprint"):
                    node[k] = None
                elif m and m.group(2) in PACK_COUNT:
                    node[k] = f"{int((m.group(1) or '1 ').strip()) * PACK_COUNT[m.group(2)]} superbwarfare:small_battery_pack"
                elif m:
                    new = swap(m.group(2), recipe, act)
                    if new:
                        node[k] = (m.group(1) or "") + (("#" + new["tag"]) if "tag" in new else new["item"])
            else:
                ok &= ingredient_walk(v, recipe, act)
        node[:] = [v for v in node if v is not None]
    elif isinstance(node, dict):
        ref = ("#" + node["tag"]) if isinstance(node.get("tag"), str) else node.get("item")
        if isinstance(ref, str) and set(node) <= {"item", "tag", "count"}:
            new = swap(ref, recipe, act)
            if new:
                node.clear(); node.update(new)
        else:
            for v in node.values():
                ok &= ingredient_walk(v, recipe, act)
    return ok


def swap(ref, recipe, act):
    if f"{ref}@{recipe}" in SUBST:
        return SUBST[f"{ref}@{recipe}"]
    if ref == "#c:plates/plastic" and isinstance(act, int) and act < 7:
        return SUBST["#c:plates/plastic@early"]
    if ref in SUBST:
        return SUBST[ref]
    i = ref.split(":", 1)[1] if ref.startswith(NS + ":") else None
    if i in MERGE:
        m = MERGE[i]
        return {"tag": m[1:]} if m.startswith("#") else {"item": m}
    return None


def result_of(d):
    r = d.get("result")
    if isinstance(r, dict):
        r = r.get("id") or r.get("item") or r.get("entity")
    return r if isinstance(r, str) else None


def refs(d):
    return set(re.findall(r'superbwarfare:[a-z0-9_]+', json.dumps({k: v for k, v in d.items() if k != "result"})))


def main(jar):
    z = zipfile.ZipFile(jar)
    lang = json.loads(z.read(f"assets/{NS}/lang/en_us.json").decode("utf-8-sig"))
    ids = {k.split(".", 2)[2]: v for k, v in lang.items() if k.count(".") == 2 and k.split(".")[0] in ("item", "block")}
    guns = {os.path.basename(n)[:-5] for n in z.namelist() if re.fullmatch(rf"data/{NS}/sbw/guns/[a-z0-9_]+\.json", n)}
    vehicles = {os.path.basename(n)[:-5] for n in z.namelist() if re.fullmatch(rf"data/{NS}/sbw/vehicles/[a-z0-9_]+\.json", n)}
    perks = {m.group(3) for n in z.namelist() for m in [re.fullmatch(
        rf"data/{NS}/(sbw/perks|scripts/perks|recipes?/perk)/(.+/)?([a-z0-9_]+)\.jso?n?s?", n)] if m}
    vehicles -= {"vehicles"} | set(EMPLACEMENTS) | set(CUT_EMPLACEMENTS)
    shutil.rmtree(OUT, ignore_errors=True)
    rows, acts = [], {}
    missing = [i for i in sorted(ids) if classify(i, guns, vehicles, perks) is None]
    if missing:
        sys.exit("unclassified: " + " ".join(missing))
    for i, name in sorted(ids.items()):
        c = classify(i, guns, vehicles, perks)
        a, ch, by, g, s, n = c
        acts[i] = a
        kind = "block" if f"block.{NS}.{i}" in lang else "item"
        rows.append([NS, f"{NS}:{i}", name, kind, a, g or "cut", TABLE if ch != "cut" and a != "-" and a >= 4 else "",
                     s, "", ch, "datapack" if ch != "keep" else "none", by, n])
    for v in sorted(vehicles | set(EMPLACEMENTS) | set(CUT_EMPLACEMENTS)):
        name = lang.get(f"entity.{NS}.{v}", v)
        if v in CUT_EMPLACEMENTS:
            acts["@" + v] = "-"
            by, why = CUT_EMPLACEMENTS[v]
            rows.append([NS, f"recipe:{NS}:{v}", name, "recipe", "-", "cut", "", "", "", "cut", "datapack", by, why])
            continue
        a = EMPLACEMENTS.get(v, 10 if v in HEAVY else 9)
        acts["@" + v] = a
        rows.append([NS, f"recipe:{NS}:{v}", name, "recipe", a, f"the assembling table, Engineering by act", TABLE,
                     "engineering", "", "recipe", "datapack", "",
                     ("emplacement: " + VERBS[v]) if v in VERBS else "vehicle; blueprint dropped"])
    for m, why in (("senpai", "joke mob"), ("steel_coil", "joke mob")):
        rows.append([NS, f"mob:{NS}:{m}", lang.get(f"entity.{NS}.{m}", m), "mob", "-", "cut", "", "", "", "cut",
                     "datapack", "nothing", f"{why}; biome modifier off"])
    rows.append([NS, f"mechanic:mobs_with_guns", "Mobs spawn with guns", "mechanic", "-", "cut", "", "", "", "cut",
                 "datapack", "Legends raid roles (gunners)", "sbw/mob_guns/skeleton.json probability 0"])
    rows.append([NS, f"loot:{NS}:chest_loot", "Blueprints and material packs in chests", "loot", 0, "-", "", "", "",
                 "loot", "datapack", "Exile Tinkers gun plans", "its four loot modifiers at chance 0"])

    def write(path, data):
        p = os.path.join(OUT, path)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as f:
            json.dump(data, f, indent=2); f.write("\n")

    problems = []
    for n in sorted(z.namelist()):
        m = re.fullmatch(rf"data/{NS}/recipe/(.+)\.json", n)
        if not m:
            continue
        rid, d = m.group(1), json.loads(z.read(n))
        res = result_of(d)
        key = res.split(":", 1)[1] if res and res.startswith(NS + ":") else None
        if d.get("type") == f"{NS}:vehicle_assembling" and key in vehicles | set(EMPLACEMENTS) | set(CUT_EMPLACEMENTS):
            act = acts["@" + key]
        else:
            act = acts.get(key, "-")  # a non-SBW result (iron from its powder) is the pack's own route
        if act == "-" or key in MERGE or rid.startswith("compat/patchouli"):
            write(f"recipe/{rid}.json", OFF); continue
        if rid in CUSTOM:
            write(f"recipe/{rid}.json", CUSTOM[rid]); continue
        new = json.loads(json.dumps(d))
        ingredient_walk({k: v for k, v in new.items() if k != "result"}, os.path.basename(rid), act)
        left = [r for r in refs(new) if acts.get(r.split(":")[1]) == "-"]
        late = [r for r in refs(new) if isinstance(acts.get(r.split(":")[1]), int) and acts[r.split(":")[1]] > act]
        if left or late:
            if rid not in QUIET_OFF:
                problems.append(f"{rid}: cut {left} later {late}")
            write(f"recipe/{rid}.json", OFF); continue
        if new != d:
            write(f"recipe/{rid}.json", new)
    for n in z.namelist():
        if re.fullmatch(rf"data/{NS}/loot_modifiers/.+\.json", n):
            d = json.loads(z.read(n)); d["conditions"] = [{"condition": "minecraft:random_chance", "chance": 0.0}]
            write(n.split(f"data/{NS}/", 1)[1], d)
        elif re.fullmatch(rf"data/{NS}/neoforge/biome_modifier/.+\.json", n):
            write(n.split(f"data/{NS}/", 1)[1], {"type": "neoforge:none"})
        elif re.fullmatch(rf"data/{NS}/sbw/mob_guns/[a-z0-9_]+\.json", n):
            t = re.sub(r"//.*", "", z.read(n).decode()); d = json.loads(re.sub(r",(\s*[}\]])", r"\1", t))
            d["Probability"] = 0
            write(n.split(f"data/{NS}/", 1)[1], d)
    for t, values in TAGS.items():
        write(f"tags/entity_type/{t}.json", {"replace": False, "values": values})
    os.makedirs(os.path.dirname(LEDGER), exist_ok=True)
    with open(LEDGER, "w", newline="") as f:
        w = csv.writer(f); w.writerow(COLS); w.writerows(rows)
    print(f"{len(rows)} rows; {sum(1 for r in rows if r[9] in ('cut', 'merge'))} cut or merged")
    for p in problems:
        print("turned off (needs a cut or later ingredient):", p)


if __name__ == "__main__":
    main(sys.argv[1])
