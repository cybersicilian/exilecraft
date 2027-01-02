#!/usr/bin/env python3
"""Guns in the pack: Iron's Arms 'n Artifice and Create: Gunsmithing (on NTGL), each with its own job
(docs/guns-and-brewing.md). Every gun is put together on the Tinkers assembly bench from a barrel, a lock and a stock
(Exile Tinkers gun plans), so no gun keeps its crafting recipe; guns are modified at the gunsmith's vise, so no gun
keeps NTGL's attachment screen.

    python3 tools/progression/generators/guns/guns_gen.py IRONS_JAR CGS_JAR NTGL_JAR

Writes (idempotent; it owns these folders and clears them first):
  - docs/progression/ledger/guns.csv (then run tools/progression/build.py --write)
  - datapacks/exile-progression/data/irons_artifice/: gun, hat and black powder recipes off; black powder becomes
    minecraft:gunpowder in every recipe and loot table (and a stray one converts); components and two cores rewritten
    to act metals; a lead bullet recipe (Act 2) for the iron one; emeralds leave its mobs' loot (the bead drop hook pays them, #3487).
  - datapacks/exile-progression/data/cgs/: gun recipes off; the cut guns' parts, attachments and ammo off; its own
    lead, steel, niter and guano production off (the pack's #c: metals and ChemLib do it); its ores' biome modifiers
    off; every weapon config overridden with modules.attachmentScreen false.
  - datapacks/exile-progression/data/ntgl/ (and its one minecraft-namespace recipe): example guns' recipe off, every
    weapon config with the attachment screen off.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/guns.csv is kept by hand now. A run on 30 Nov changed 87 files (3+/85- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/guns.csv"), "generators/guns/guns_gen.py")
import csv
import json
import os
import re
import shutil
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/guns.csv")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
NONE_MODIFIER = {"type": "neoforge:none"}
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by",
        "notes"]
BENCH = "exile_tinkers:assembly"
PARTS = "a barrel, lock and stock (Exile Tinkers) trimmed individually to grade tolerance on the assembly bench"

# gun -> (act, fittings in words); the plans themselves are Exile Tinkers data (gun_plans/).
IRONS_GUNS = {
    "flintlock": (1, "flint"), "musket": (1, "flint"), "blunderbuss": (2, "a lead ingot"),
    "blackpowder_revolver": (2, "simple mechanical components"), "six_shooter": (3, "a precision mechanism"),
    "arquebus": (4, "clockwork components"), "clockwork_rifle": (5, "clockwork components and a cobalt ingot"),
}
CGS_GUNS = {
    "nailgun": (3, "a precision mechanism and a fluid container (the air tank)"),
    "gatling": (4, "a CGS steam engine and a belt"),
    "blazegun": (4, "a blaze burner and a precision mechanism"),
    "launcher": (5, "a precision mechanism and a cobalt ingot"),
}
CGS_CUT_GUNS = {"flintlock": "irons_artifice:flintlock", "revolver": "irons_artifice:blackpowder_revolver",
                "shotgun": "irons_artifice:blunderbuss", "hammer": "exile_tinkers:warhammer",
                "axe": "tconstruct:hand_axe"}
# What only the cut CGS guns used: their parts, attachments and ammo.
CGS_CUT_PARTS = {
    "flintlock_long_barrel", "flintlock_mortar_barrel", "blunderbuss_barrel", "blunderbuss_barrel_long",
    "flintlock_chambers", "flintlock_axe", "bayonet", "long_barrel", "round_belt", "auto_fire", "shotgun_long_barrel",
    "shotgun_spread_barrel", "shotgun_drum", "shotgun_pump", "hammer_chamber", "paper_cartridge", "paper_shot",
    "lead_balls", "round_revolver", "round_revolver_blank", "round_revolver_piercing", "shell_revolver",
    "press_form_revolver", "round_shotgun", "round_shotgun_blank", "round_shotgun_flechette",
    "round_shotgun_flechette_steel", "round_shotgun_incendiary", "shell_shotgun", "press_form_shotgun",
} | {f"{k}_{m}" for k in ("hammer", "axe") for m in ("stone", "iron", "diamond", "netherite")}
# CGS materials -> the pack's one item (materials family; Almost Unified unifies through the #c: tags CGS ships).
CGS_MERGE = {
    "raw_lead": "chemlib:lead_ingot", "raw_lead_block": "chemlib:lead_ingot", "lead_ingot": "chemlib:lead_ingot",
    "lead_nugget": "#c:nuggets/lead", "lead_block": "#c:storage_blocks/lead", "steel_ingot": "alloyed:steel_ingot",
    "steel_nugget": "#c:nuggets/steel", "steel_block": "#c:storage_blocks/steel", "steel_sheet": "#c:plates/steel",
    "sulfur": "chemlib:sulfur_dust", "niter": "chemlib:potassium_nitrate_dust",
}
CGS_CUT_MATERIALS = {"lead_ore": "the pack's lead ore (datapacks/exile-ores)",
                     "deepslate_lead_ore": "the pack's lead ore (datapacks/exile-ores)",
                     "sulfur_ore": "chemlib:sulfur_dust (the pack's sulfur route)",
                     "guano": "chemlib:potassium_nitrate_dust", "charcoal_dust": "minecraft:charcoal"}
# Ingredients by item id that become tags or the pack's item.
CGS_INGREDIENTS = {"cgs:steel_nugget": {"tag": "c:nuggets/steel"}, "cgs:lead_ingot": {"tag": "c:ingots/lead"},
                   "cgs:steel_ingot": {"tag": "c:ingots/steel"}, "cgs:lead_nugget": {"tag": "c:nuggets/lead"}}
IRONS_INGREDIENTS = {"irons_artifice:blackpowder": {"item": "minecraft:gunpowder"}}
# Recipe -> {ingredient key: new ingredient}: the components and two cores take act metals (rule: verbs by act).
IRONS_REWRITES = {
    "simple_mechanical_components": {"I": {"tag": "c:ingots/brass"}},     # brass, Act 1
    "mechanical_components": {"B": {"tag": "c:ingots/bronze"}},            # bronze, Act 3
    "clockwork_components": {"I": {"tag": "c:ingots/steel"}},              # steel, Act 4
    "lead_core_modifier": {"S": {"tag": "c:ingots/lead"}},                 # lead, Act 2
    "steel_core_modifier": {"S": {"tag": "c:ingots/steel"}},               # steel, Act 4
}
# whole-recipe replacements: the bayonet asked for the cut iron sword, so it is a blade of two iron ingots instead
IRONS_REPLACE = {
    "bayonet_attachment_modifier": {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"#": {"tag": "c:ingots/iron"}, "*": {"item": "irons_artifice:simple_mechanical_components"}},
        "pattern": ["*", "#", "#"], "result": {"count": 1, "id": "irons_artifice:bayonet_attachment_modifier"}},
}
# ids with no recipe or loot (render items, unfinished or creative-only modifiers): hidden, never offered
IRONS_HIDDEN = {
    "antigravity_modifer": ("Antigravity Modifier", "Misspelt duplicate of antigravity_powder_modifier"),
    "fairy_dust_modifier": ("Fairy Dust Modifier", "Unfinished upstream"),
    "heavy_bolt_modifier": ("Heavy Bolt Modifier", "Unfinished upstream"),
    "infinity_modifier": ("Infinity Modifier", "Creative only; endless ammo would break rule 5"),
    "gun": ("Gun (model)", "Render item, named in gun oil's recipe only as an internal id"),
    "gun_display": ("Gun display", "Render item"),
    "pistol_display": ("Pistol display", "Render item"),
    "example_gun_display": ("Example gun display", "Render item"),
    "illificer_spawn_egg": ("Illificer Spawn Egg", "Creative only"),
}
IRONS_OFF = {"blackpowder", "blackpowder_from_charcoal", "blackpowder_from_gunpowder", "bullet_from_iron",
             "cowboy_hat", "tricorne"} | set(IRONS_GUNS)
# Modifier act from its ingredients: the highest act any of them opens at, Act 1 otherwise.
INGREDIENT_ACT = {"c:ingots/lead": 2, "minecraft:amethyst_shard": 3, "minecraft:amethyst_cluster": 3,
                  "irons_artifice:mechanical_components": 3, "irons_artifice:clockwork_components": 4,
                  "c:ingots/steel": 4, "minecraft:blaze_powder": 4, "minecraft:ghast_tear": 4, "minecraft:quartz": 4,
                  "minecraft:netherite_scrap": 5, "minecraft:soul_lantern": 4, "minecraft:ender_eye": 5}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def jar_json(z, prefix):
    """{relative path: parsed json} for every json under prefix in the jar."""
    return {n[len(prefix):]: json.loads(z.read(n)) for n in z.namelist() if n.startswith(prefix) and n.endswith(".json")}


def swap(obj, table):
    """Replace every {"item": id} ingredient named in table, anywhere in a recipe or loot body."""
    if isinstance(obj, dict):
        for key in ("item", "name"):
            v = obj.get(key)
            if isinstance(v, str) and v in table and "count" not in obj:
                if key == "name":
                    return {**obj, "name": next(iter(table[v].values()))}
                return dict(table[v])
        return {k: swap(v, table) for k, v in obj.items()}
    if isinstance(obj, list):
        return [swap(v, table) for v in obj]
    return obj


def ingredients(body):
    text = json.dumps({k: v for k, v in body.items() if k not in ("result", "results")})
    return set(re.findall(r'"(?:item|tag)"\s*:\s*"([^"]+)"', text))


def outputs(body):
    return set(re.findall(r'"(?:id|item)"\s*:\s*"([^"]+)"', json.dumps(body.get("result", body.get("results", "")))))


def screen_off(config):
    config = json.loads(json.dumps(config))
    config.setdefault("modules", {})["attachmentScreen"] = False
    return config


def row(mod, item, name, kind, act, gate, change, mechanism, replaced_by="", notes="", station="", skill="",
        level=""):
    return dict(zip(COLS, [mod, item, name, kind, str(act), gate, station, skill, str(level), change, mechanism,
                           replaced_by, notes]))


def irons(z, rows):
    out = os.path.join(DP, "irons_artifice")
    recipes = jar_json(z, "data/irons_artifice/recipe/")
    for path, body in sorted(recipes.items()):
        rid = path[:-5]
        if rid in IRONS_OFF:
            write_json(os.path.join(out, "recipe", path), OFF)
            continue
        new = swap(body, IRONS_INGREDIENTS)
        for key, ing in IRONS_REWRITES.get(rid, {}).items():
            new["key"][key] = ing
        new = IRONS_REPLACE.get(rid, new)
        if new != body:
            write_json(os.path.join(out, "recipe", path), new)
        if rid.endswith("_modifier"):
            act = max([1] + [INGREDIENT_ACT.get(i, 1) for i in ingredients(new)])
            rows.append(row("irons_artifice", f"irons_artifice:{rid}", rid[:-9].replace("_", " ").title(), "item", act,
                            "its recipe's materials", "recipe", "datapack", station="exile:engineering_bench",
                            notes="seated in a gun at the gunsmith's vise (hammer); black powder is gunpowder"))
    write_json(os.path.join(out, "recipe", "bullet_from_lead.json"), {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"#": {"tag": "c:ingots/lead"}, "^": {"item": "minecraft:gunpowder"}}, "pattern": ["#", "^"],
        "result": {"count": 12, "id": "irons_artifice:bullet"}})
    write_json(os.path.join(out, "recipe", "blackpowder_to_gunpowder.json"), {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "irons_artifice:blackpowder"}], "result": {"count": 1, "id": "minecraft:gunpowder"}})
    loot = {"irons_artifice:blackpowder": {"name": "minecraft:gunpowder"},
            "minecraft:emerald": {"name": "exile_commons:garnet_bead"}}
    for path, body in jar_json(z, "data/irons_artifice/loot_table/entities/").items():
        write_json(os.path.join(out, "loot_table/entities", path), swap(body, loot))
    for i, (name, why) in IRONS_HIDDEN.items():
        rows.append(row("irons_artifice", f"irons_artifice:{i}", name, "item", 0, "Not obtainable: no recipe or loot",
                        "hide", "datapack", notes=why))
    for gun, (act, fittings) in IRONS_GUNS.items():
        rows.append(row("irons_artifice", f"irons_artifice:{gun}", gun.replace("_", " ").title(), "item", act,
                        f"{PARTS}, with {fittings}", "recipe", "core-hook", station=BENCH, skill="smithing",
                        notes="Exile Tinkers gun plan; stats from the parts (exile_tinkers:gun_build); recipe off"))
    rows += [
        row("irons_artifice", "irons_artifice:blackpowder", "Blackpowder", "item", 0, "none", "merge", "datapack",
            "minecraft:gunpowder", "every recipe and loot table takes gunpowder; a stray one converts"),
        row("irons_artifice", "irons_artifice:bullet", "Bullet", "item", 1,
            "copper ball (Act 1), lead (Act 2, 12 a craft)", "recipe", "datapack", station="exile:workbench"),
        row("irons_artifice", "irons_artifice:bullet_box", "Bullet Box", "item", 1, "gold and bullets", "keep", "none"),
        row("irons_artifice", "irons_artifice:simple_mechanical_components", "Simple Mechanical Components", "item", 1,
            "brass (Act 1)", "recipe", "datapack", station="exile:engineering_bench"),
        row("irons_artifice", "irons_artifice:mechanical_components", "Mechanical Components", "item", 3,
            "bronze (Act 3)", "recipe", "datapack", station="exile:engineering_bench"),
        row("irons_artifice", "irons_artifice:clockwork_components", "Clockwork Components", "item", 4,
            "steel (Act 4)", "recipe", "datapack", station="exile:engineering_bench"),
        row("irons_artifice", "irons_artifice:cowboy_hat", "Cowboy Hat", "item", "-", "none", "cut", "datapack",
            "Tinkers armor (gear rule)", "its reload-on-kill verb becomes a Tinkers armor modifier later"),
        row("irons_artifice", "irons_artifice:tricorne", "Tricorne", "item", "-", "none", "cut", "datapack",
            "Tinkers armor (gear rule)", "its first-shot verb becomes a Tinkers armor modifier later"),
        row("irons_artifice", "mechanic:modifier_menu", "The gun modifier menu (G)", "mechanic", "-", "none", "cut",
            "core-hook", "exile_tinkers:gunsmith_vise", "packet refused server-side (mixin); key unbound"),
        row("irons_artifice", "mob:irons_artifice:illificer", "Illificer", "mob", 2, "raids and patrols", "loot",
            "datapack", notes="its emeralds are out; it drops beads from the kill hook (CoinDrops, #3487); the Hollowed Muster's gunner from its second wave (#494)"),
        row("irons_artifice", "mob:irons_artifice:drowned_pirate", "Drowned Pirate", "mob", 1, "oceans", "loot",
            "datapack", notes="its emeralds are out; it drops beads from the kill hook (CoinDrops, #3487)"),
    ]


def cgs(z, rows):
    out = os.path.join(DP, "cgs")
    guns = set(CGS_GUNS) | set(CGS_CUT_GUNS)
    cut = {f"cgs:{i}" for i in CGS_CUT_PARTS | set(CGS_CUT_GUNS) | set(CGS_MERGE) | set(CGS_CUT_MATERIALS)}
    removed = 0
    for path, body in sorted(jar_json(z, "data/cgs/recipe/").items()):
        made = outputs(body)
        if made & ({f"cgs:{g}" for g in guns} | cut) or ingredients(body) & cut - set(CGS_INGREDIENTS):
            write_json(os.path.join(out, "recipe", path), OFF)
            removed += 1
            continue
        new = swap(body, CGS_INGREDIENTS)
        if new != body:
            write_json(os.path.join(out, "recipe", path), new)
    # CGS also ships recipes in other namespaces (charcoal crushed to its dust, gunpowder from that dust): any that
    # makes or needs a cut CGS item is off too; fold turns these files into that namespace's rules (#850).
    for name in sorted(z.namelist()):
        m = re.fullmatch(r"data/([a-z0-9_.-]+)/recipe/(.+\.json)", name)
        if not m or m.group(1) == "cgs":
            continue
        body = json.loads(z.read(name))
        if (outputs(body) | ingredients(body)) & cut:
            write_json(os.path.join(DP, m.group(1), "recipe", m.group(2)), OFF)
            removed += 1
    for path in jar_json(z, "data/cgs/neoforge/biome_modifier/"):
        write_json(os.path.join(out, "neoforge/biome_modifier", path), NONE_MODIFIER)
    for path, body in jar_json(z, "data/cgs/weapons/").items():
        write_json(os.path.join(out, "weapons", path), screen_off(body))
    for gun, (act, fittings) in CGS_GUNS.items():
        rows.append(row("cgs", f"cgs:{gun}", gun.title(), "item", act, f"{PARTS}, with {fittings}", "recipe",
                        "core-hook", station=BENCH, skill="smithing",
                        notes="Exile Tinkers gun plan; stats written into ntgl:weapon_component; recipe off"))
    rows.append(row("cgs", "cgs:frag_grenade", "Frag Grenade", "item", 3, "brass and iron plates, gunpowder",
                    "keep", "none", station="exile:engineering_bench"))
    for gun, by in CGS_CUT_GUNS.items():
        rows.append(row("cgs", f"cgs:{gun}", gun.title(), "item", "-", "none", "cut", "datapack", by,
                        "one job each (docs/guns-and-brewing.md)"))
    for part in sorted(CGS_CUT_PARTS):
        rows.append(row("cgs", f"cgs:{part}", part.replace("_", " ").title(), "item", "-", "none", "cut", "datapack",
                        "the kept guns' own attachments and ammo", "used only by a cut CGS gun"))
    for mat, to in CGS_MERGE.items():
        rows.append(row("cgs", f"cgs:{mat}", mat.replace("_", " ").title(), "item", 2 if "lead" in mat else 4
                        if "steel" in mat else 1, "the pack's material", "merge", "datapack", to,
                        "its own production recipes off; Almost Unified through the #c: tags CGS ships"))
    for mat, to in CGS_CUT_MATERIALS.items():
        rows.append(row("cgs", f"cgs:{mat}", mat.replace("_", " ").title(), "block" if "ore" in mat else "item", "-",
                        "none", "cut", "datapack", to, "ores and worldgen off; recipes off"))
    rows += [
        row("cgs", "mechanic:cgs_ore_worldgen", "CGS lead and sulfur ores", "mechanic", "-", "none", "cut",
            "datapack", "datapacks/exile-ores", "biome modifiers replaced with neoforge:none"),
        row("cgs", "mechanic:attachment_screen", "NTGL attachment screen (Z)", "mechanic", "-", "none", "cut",
            "datapack", "exile_tinkers:gunsmith_vise", "every CGS weapon config: modules.attachmentScreen false"),
        row("cgs", "cgs:*", "Create: Gunsmithing attachments and ammo", "item", 3,
            "Create's mechanical crafter and sequenced assembly", "keep", "none",
            notes="glob first: the specific rows above and below win (build.py)"),
    ]
    rows.sort(key=lambda r: r["item"] != "cgs:*")   # the glob first, so later specific rows win
    return removed


def ntgl(z, rows):
    out = os.path.join(DP, "ntgl")
    for path, body in jar_json(z, "data/ntgl/weapons/").items():
        write_json(os.path.join(out, "weapons", path), screen_off(body))
    for path in jar_json(z, "data/minecraft/recipe/"):
        write_json(os.path.join(DP, "minecraft/recipe", path), OFF)   # NTGL's example pistol, in vanilla's namespace
    rows += [
        row("ntgl", "ntgl:*", "NTGL workbench, example guns, rounds, scopes, stocks, grips, grenades", "item", "-",
            "none", "cut", "datapack", "Create: Gunsmithing's guns (bench-built) and Iron's Arms",
            "NTGL is CGS's runtime only"),
        row("ntgl", "mechanic:attachment_screen", "NTGL attachment screen (Z)", "mechanic", "-", "none", "cut",
            "datapack", "exile_tinkers:gunsmith_vise", "every NTGL weapon config: attachmentScreen false"),
    ]


def main(argv):
    if len(argv) != 3:
        print(__doc__)
        return 2
    for ns in ("irons_artifice", "cgs", "ntgl"):
        shutil.rmtree(os.path.join(DP, ns), ignore_errors=True)
    rows = []
    with zipfile.ZipFile(argv[0]) as z:
        irons(z, rows)
    cgs_rows = []
    with zipfile.ZipFile(argv[1]) as z:
        removed = cgs(z, cgs_rows)
    rows += cgs_rows
    with zipfile.ZipFile(argv[2]) as z:
        ntgl(z, rows)
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS)
        w.writeheader()
        w.writerows(rows)
    print(f"{len(rows)} ledger rows; {removed} CGS recipes off -> {os.path.relpath(LEDGER, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
