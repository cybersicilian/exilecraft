#!/usr/bin/env python3
"""Alex's Caves Continued in the depths family (#574), with its Farmer's Delight bridge (#575).

    python3 -I tools/progression/generators/depths/gen_alexscaves.py CAVES_JAR_DIR

CAVES_JAR_DIR is the unzipped alexscaves-1.1.3-neoforge+1.21.1.jar. Writes, re-runnably:
  - docs/progression/ledger/depths.csv                  alexscaves rows (replaced in place on a rerun)
  - datapacks/exile-progression/data/alexscaves/...     gear recipes off; chest and mob loot held to each cave's act
  - pack/config/alexscaves-general.toml                 no block damage from nukes or Tremorzilla's beam, no enchanted
                                                        loot, no cabin-map trades
Placement follows Aquamirae: cave biomes follow the terrain, so no cave is tied to a ring (docs/biomes.md); a cave's
act comes from its depth and what it pays out, and the loot rules (bosses/gen_loot.py) hold each table to that act.
Uranium needs nothing: Alex's Caves tags it c:raw_materials, c:nuggets and c:storage_blocks/uranium, and Almost Unified
already unifies uranium onto the pack's one item.
"""
import csv, fnmatch, importlib.util, io, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
DP = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger/depths.csv")
CONFIG = os.path.join(REPO, "pack/config/alexscaves-general.toml")
_spec = importlib.util.spec_from_file_location("gen_loot", os.path.join(HERE, "..", "bosses", "gen_loot.py"))
gl = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(gl)
AC = "alexscaves"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
GEAR_REPL = "Tinkers + Apotheosis (gear family)"

CAVES = {  # cave: (act, mobs, what it pays)
    "magnetic_caves": (2, "teletor magnetron boundroid ferrouslime notor", "scarlet and azure neodymium, magnets"),
    "primordial_caves": (2, "subterranodon vallumraptor grottoceratops trilocaris tremorsaurus relicheirus "
                            "luxtructosaurus atlatitan", "amber, tough hide, heavy bone, pewen wood"),
    "candy_cavity": (2, "candicorn caniac caramel_cube gingerbread_man gum_worm gumbeeper gummy_bear licowitch "
                        "sweetish_fish", "sweets and gelatin"),
    "abyssal_chasm": (4, "lanternfish sea_pig hullbreaker gossamer_worm tripodfish deep_one deep_one_knight "
                         "deep_one_mage mine_guardian", "sea glass, pearls, the submarine"),
    "toxic_caves": (5, "nucleeper radgill brainiac gammaroach raycat tremorzilla", "uranium, sulfur, radon, fission"),
    "forlorn_hollows": (6, "gloomoth underzealot watcher corrodent vesper forsaken", "pure darkness, shadow silk"),
}
CHESTS = {"abyssal_ruins": 4, "caveman_house": 2, "forlorn_ruins": 6, "gingerbread_town": 2, "licowitch_tower*": 2,
          "magnetic_ruins": 2, "toxic_ruins": 5, "underground_cabin_abyssal_chasm": 4,
          "underground_cabin_candy_cavity": 2, "underground_cabin_forlorn_hollows": 6,
          "underground_cabin_magnetic_caves": 2, "underground_cabin_primordial_caves": 2,
          "underground_cabin_toxic_caves": 5, "underground_cabin": 1, "witch_hut": 1}
BOSSES = {"luxtructosaurus": (2, "Primordial Caves' volcano"), "hullbreaker": (4, "Abyssal Chasm"),
          "tremorzilla": (5, "Toxic Caves: hatched from an egg and tamed, its beam breaks no blocks"),
          "forsaken": (6, "Forlorn Hollows, called with the ominous catalyst")}
GEAR = {  # id: the verb a Tinkers material or modifier should carry on (gear family), or ""
    "primitive_club": "Stun (dazes on a heavy hit)", "limestone_spear": "", "extinction_spear": "Extinction (fang "
    "strikes from the ground)", "frostmint_spear": "", "ortholance": "Ortholance (dash and wave strikes)",
    "dreadbow": "Dread (arrows split into dread darts)", "desolate_dagger": "Desolate (summons spectral daggers)",
    "sharpened_candy_cane": "", "sea_staff": "Bubble bolts (abyssal channeling)", "sugar_staff": "",
    "raygun": "Ray (a gamma beam; Oritech energy weapons may already carry it)", "galena_gauntlet": "Magnetism "
    "(pulls and throws blocks)", "resistor_shield": "Polarity (repels attackers)", "quarry_smasher": "",
    "primordial_helmet": "", "primordial_tunic": "", "primordial_pants": "", "gingerbread_helmet": "",
    "gingerbread_chestplate": "", "gingerbread_leggings": "", "gingerbread_boots": "", "rainbounce_boots": "Bounce",
    "hood_of_darkness": "", "cloak_of_darkness": "Flight in the dark (Create's jetpack and elytra fly elsewhere)",
}
DIVING = ["diving_helmet", "diving_chestplate", "diving_leggings", "diving_boots"]
HAZMAT = ["hazmat_mask", "hazmat_chestplate", "hazmat_leggings", "hazmat_boots"]
KEYS = {  # material: (act, gate)
    "raw_scarlet_neodymium": (2, "Magnetic Caves"), "raw_azure_neodymium": (2, "Magnetic Caves"),
    "scarlet_neodymium_ingot": (2, "Magnetic Caves"), "azure_neodymium_ingot": (2, "Magnetic Caves"),
    "amber_curiosity": (2, "Primordial Caves"), "tough_hide": (2, "Primordial Caves"),
    "heavy_bone": (2, "Primordial Caves"), "sea_glass_shards": (4, "Abyssal Chasm"), "pearl": (4, "Abyssal Chasm"),
    "submarine": (4, "Abyssal Chasm"), "uranium": (5, "Toxic Caves (one uranium: Almost Unified)"),
    "uranium_shard": (5, "Toxic Caves"), "sulfur_dust": (5, "Toxic Caves"), "radon_bottle": (5, "Toxic Caves"),
    "fissile_core": (5, "Toxic Caves"), "pure_darkness": (6, "Forlorn Hollows"), "shadow_silk": (6, "Forlorn Hollows"),
    "occult_gem": (6, "Forlorn Hollows"),
}


def W(rel, obj):
    full = os.path.join(DP, rel); os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f: json.dump(obj, f, indent=2); f.write("\n")


_cut = {f"{AC}:{g}" for g in list(GEAR) + DIVING}  # hazmat is a hook: it stays in recipes and loot
_base_is_gear = gl.is_gear
gl.is_gear = lambda i: i in _cut or _base_is_gear(i)
MOB_ACT = {m: act for act, mobs, _ in CAVES.values() for m in mobs.split()}


def table_act(kind, name):
    if kind == "chests":
        return next((a for g, a in CHESTS.items() if fnmatch.fnmatch(name, g)), 1)
    return MOB_ACT.get(name)


def datapack(jar):
    rec = os.path.join(jar, "data", AC, "recipe")
    for g in list(GEAR) + DIVING + HAZMAT:
        path = os.path.join(DP, AC, "recipe", g + ".json")
        if g in HAZMAT:
            if os.path.exists(path): os.remove(path)
            continue
        if os.path.exists(os.path.join(rec, g + ".json")):
            W(f"{AC}/recipe/{g}.json", OFF)
    n = 0
    for kind in ("chests", "entities"):
        src = os.path.join(jar, "data", AC, "loot_table", kind)
        for f in sorted(os.listdir(src)):
            act = table_act(kind, f[:-5])
            if act is None:
                continue
            out = gl.rewrite_table(json.load(open(os.path.join(src, f))), gl.Ctx(act, f"{AC}:{kind}/{f[:-5]}"))
            W(f"{AC}/loot_table/{kind}/{f}", out); n += 1
    return n


def config():
    open(CONFIG, "w").write("""# Alex's Caves, fitted to the pack (#574, docs/progression/DESIGN-CALLS.md). Keys left out keep the defaults.

[mob-behavior]
\t# Tremorzilla's beam burns, but it breaks no blocks.
\tdevastating_tremorzilla_beam = false
\ttremorzilla_beam_breaks_blocks = false

[item-behavior]
\t# The nuclear bomb is a blast and fallout, not a crater: no block breaks (resistance cap 0) and nothing drops.
\tnuke_max_block_explosion_resistance = 0
\tnuke_spawn_item_drops = false

[vanilla-changes]
\t# Apotheosis owns enchanting; townsfolk replace villagers and merchants replace wandering traders.
\tenchantments_in_loot = false
\tcartographers_sell_cabin_maps = false
\twandering_traders_sell_cabin_maps = false
""")


def rows():
    out = []
    def add(item, name, kind, act, gate, change, mech="none", repl="", notes="", skill="", level=""):
        out.append({"mod": AC, "item": item, "name": name, "kind": kind, "act": str(act), "gate": gate,
                    "station": "", "skill": skill, "level": str(level), "change": change, "mechanism": mech,
                    "replaced_by": repl, "notes": notes})
    add(f"{AC}:*", "", "item", 2, "Fallback: found in Alex's Caves' cave biomes (act by cave)", "keep", notes=
        "Fallback for every Alex's Caves id; specific rows below")
    for m, (act, gate) in KEYS.items():
        add(f"{AC}:{m}", "", "item", act, gate, "keep")
    for cave, (act, mobs, pays) in CAVES.items():
        add(f"biome:{AC}:{cave}", cave.replace("_", " ").title(), "biome", act,
            "Under any ring: cave biomes follow the terrain", "loot", "datapack", "",
            f"Pays {pays}; its chests and mobs drop Act {act} materials (gen_loot rules)")
    for b, (act, where) in BOSSES.items():
        add(f"mob:{AC}:{b}", b.title(), "mob", act, where, "loot", "datapack", "",
            "Boss: band and first-kill drop in docs/bosses (#574); loot held to its act")
    for g, verb in GEAR.items():
        add(f"{AC}:{g}", "", "item", "-", "Gear rule: weapons, armour and tools come from Tinkers", "cut", "datapack",
            GEAR_REPL, (f"Tinkers modifier idea: {verb}; " if verb else "") + "recipe off, out of every loot table")
    for g in DIVING:
        add(f"{AC}:{g}", "", "item", "-", "removed: diving gear", "cut", "datapack",
            "create:copper_diving_helmet (Create's diving gear)", "recipe off, out of every loot table")
    for g in HAZMAT:
        add(f"{AC}:{g}", "", "item", 5, "Toxic Caves (Act 5): kept until a Tinkers hazmat modifier lands", "hook",
            "datapack", "Tinkers armour with a hazmat modifier (gear family)",
            "Never leave a hole: radiation needs protection today. Recipe and loot stay until the hook lands")
    add(f"{AC}:spawn_egg_*", "", "item", 0, "No source", "hide")
    add(f"config:{AC}:nuke", "Nuclear bomb and Tremorzilla's beam", "config", 5, "Toxic Caves", "config", "config",
        "", "No block damage, no drops (alexscaves-general.toml)")
    return out


def ledger():
    with open(LEDGER, newline="", encoding="utf-8") as f:
        rd = list(csv.DictReader(f))
    head = list(rd[0].keys()) if rd else ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level",
                                          "change", "mechanism", "replaced_by", "notes"]
    body = [r for r in rd if r["mod"] != AC]
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=head, lineterminator="\n", extrasaction="ignore")
    w.writeheader(); w.writerows(body + rows())
    open(LEDGER, "w", encoding="utf-8").write(buf.getvalue())


if __name__ == "__main__":
    print(datapack(sys.argv[1]), "Alex's Caves loot tables rewritten")
    config()
    ledger()
