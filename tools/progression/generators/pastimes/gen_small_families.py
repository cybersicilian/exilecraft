"""Writes the data pack and config files for the weave pass's small families (2026-11-29):
AstikorCarts Redux (vehicles), Exposure and Immersive Melodies (pastimes), Create: Integrated Farming (fishing).
Idempotent.

    python3 tools/progression/generators/pastimes/gen_small_families.py"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 17 files (31+/34- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/pastimes/gen_small_families.py")
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def put(rel, body):
    path = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(body, f, indent=2)
        f.write("\n")


def T(tag):
    return {"tag": tag}


def I(item):
    return {"item": item}


def shaped(pattern, key, result, count=1, category="misc", group=None):
    r = {"type": "minecraft:crafting_shaped", "category": category, "key": key, "pattern": pattern,
         "result": {"count": count, "id": result}}
    if group:
        r["group"] = group
    return r


# ---------- AstikorCarts Redux (vehicles, #335) ----------
# Copper's role is power, so it leaves the carts; iron is hardware (axles, plowshare, seed box), Act 1.
WOODS = ["acacia", "bamboo", "birch", "cherry", "crimson", "dark_oak", "jungle", "mangrove", "oak", "spruce",
         "warped"]
CORD = T("exile_core:cordage")
IRON = T("c:ingots/iron")
WHEEL = I("astikorcartsredux:wheel")
CHEST = I("minecraft:chest")
for w in WOODS:
    p = I(f"minecraft:{w}_planks")
    ns = "astikorcartsredux/recipe/"
    # Act 0 (design: the hand cart): no metal.
    put(ns + f"{w}_hand_cart.json", shaped(["rs ", "ppp", "w w"], {"r": CORD, "s": CHEST, "p": p, "w": WHEEL},
                                            f"astikorcartsredux:{w}_hand_cart"))
    # Act 1 (design: the ox cart and wagon): iron axle.
    put(ns + f"{w}_supply_cart.json", shaped(["psp", "rir", "wpw"],
                                              {"p": p, "s": CHEST, "r": CORD, "i": IRON, "w": WHEEL},
                                              f"astikorcartsredux:{w}_supply_cart"))
    put(ns + f"{w}_animal_cart.json", shaped(["prp", "pip", "wpw"], {"p": p, "r": CORD, "i": IRON, "w": WHEEL},
                                              f"astikorcartsredux:{w}_animal_cart"))
    # The plow holds the hoes it tills with (Tinkers hoes); its own frame needs only an iron share.
    put(ns + f"{w}_plow.json", shaped(["r p", "pip", "w w"], {"r": CORD, "p": p, "i": IRON, "w": WHEEL},
                                       f"astikorcartsredux:{w}_plow"))
    put(ns + f"{w}_seed_drill.json", shaped(["pcp", "pip", "wpw"], {"p": p, "c": CHEST, "i": IRON, "w": WHEEL},
                                             f"astikorcartsredux:{w}_seed_drill"))
    # Cut: Create's harvester and RightClickHarvest harvest (one job, one way at Act 1).
    put(ns + f"{w}_reaper.json", OFF)
put("astikorcartsredux/recipe/wheel.json",
    shaped(["sss", "sps", "sss"], {"s": T("c:rods/wooden"), "p": T("minecraft:planks")}, "astikorcartsredux:wheel"))

# ---------- Exposure (pastimes) ----------
EX = "exposure/recipe/"
put(EX + "camera.json", shaped(["LBb", "BGB", "BMB"], {
    "L": I("minecraft:lever"), "b": T("minecraft:buttons"), "B": T("c:ingots/brass"),
    "G": T("c:glass_panes/colorless"), "M": T("c:plates/silver")}, "exposure:camera", category="equipment",
    group="camera"))
SILVER_N = T("c:nuggets/silver")
FILMS = {
    "black_and_white_film": ("NBB", {"B": I("minecraft:bone_meal"), "G": I("minecraft:gunpowder")}),
    "high_sensitivity_black_and_white_film": ("NBB", {"B": I("minecraft:bone_meal"),
                                                      "G": I("minecraft:prismarine_crystals")}),
    "color_film": ("NBB", {"B": I("minecraft:lapis_lazuli"), "G": I("minecraft:gunpowder")}),
    "high_sensitivity_color_film": ("NBB", {"B": I("minecraft:lapis_lazuli"),
                                            "G": I("minecraft:prismarine_crystals")}),
}
for film, (top, key) in FILMS.items():
    k = {"N": SILVER_N, "I": IRON, "K": I("minecraft:dried_kelp"), **key}
    put(EX + f"{film}.json", shaped([top, "IGG", "IKK"], k, f"exposure:{film}", category="equipment"))

WATER_BOTTLE = [{"type": "neoforge:components", "items": "minecraft:potion",
                 "components": {"minecraft:potion_contents": {"potion": "minecraft:water"}}}]
SALT = "c:dusts/sodium_chloride"          # Talbot's salt fix
LYE = "c:dusts/potassium_hydroxide"       # the alkaline developer
put(EX + "black_and_white_film_developing.json", {
    "type": "exposure:film_developing", "film": T("exposure:black_and_white_film_rolls"),
    "ingredients": [WATER_BOTTLE, [T(SALT)]],
    "result": {"id": "exposure:developed_black_and_white_film"}})
put(EX + "color_film_developing.json", {
    "type": "exposure:film_developing", "film": T("exposure:color_film_rolls"),
    "ingredients": [WATER_BOTTLE, [T(LYE)], [T(SALT)]],
    "result": {"id": "exposure:developed_color_film"}})


def seq(film, developed, deploys):
    steps = [{"type": "create:filling", "ingredients": [
        I(f"exposure:{film}"), {"type": "neoforge:single", "fluid": "minecraft:water", "amount": 250}],
        "results": [{"id": f"exposure:{film}"}]}]
    for tag in deploys:
        steps.append({"type": "create:deploying", "ingredients": [I(f"exposure:{film}"), T(tag)],
                      "results": [{"id": f"exposure:{film}"}]})
    return {"type": "create:sequenced_assembly", "ingredient": I(f"exposure:{film}"), "loops": 1,
            "results": [{"id": f"exposure:{developed}"}], "sequence": steps,
            "transitional_item": {"id": f"exposure:{film}"}}


for film in ["black_and_white_film", "high_sensitivity_black_and_white_film"]:
    put(f"create/recipe/sequenced_assembly/{film}_developing.json",
        seq(film, "developed_black_and_white_film", [SALT]))
for film in ["color_film", "high_sensitivity_color_film"]:
    put(f"create/recipe/sequenced_assembly/{film}_developing.json",
        seq(film, "developed_color_film", [LYE, SALT]))
# The lightroom's safelight is red glass, not a redstone torch (redstone waits for wiring, #22).
put(EX + "lightroom.json", shaped(["IG ", "PP ", "PP "], {
    "I": I("minecraft:iron_trapdoor"), "G": I("minecraft:red_stained_glass_pane"), "P": T("minecraft:planks")},
    "exposure:lightroom"))
# Flash: the Act 3 light bulb (the redstone lamp is cut).
put("exposure/tags/item/flashes.json", {"replace": False, "values": [
    {"id": "light_bulb_addon_create_crafts_and__addions:light_bulb", "required": False}]})

# ---------- Immersive Melodies (pastimes, #576) ----------
IM = "immersive_melodies/recipe/"
BRASS = T("c:ingots/brass")
# The Brass horn (Act 1): brass's role is instruments.
put(IM + "trumpet.json", shaped(["ICC", " IC"], {"I": T("c:plates/brass"), "C": BRASS},
                                "immersive_melodies:trumpet"))
put(IM + "handpan.json", shaped(["BBB", "CCC"], {"B": BRASS, "C": T("c:plates/brass")},
                                "immersive_melodies:handpan"))
put(IM + "triangle.json", shaped([" C ", "C C", "CCC"], {"C": T("c:nuggets/brass")}, "immersive_melodies:triangle"))
# The Lute (Act 4): steel is the first metal drawn to wire, so steel strings.
put(IM + "lute.json", shaped(["I  ", "PS ", "PP "], {"I": I("minecraft:stick"), "P": T("minecraft:planks"),
                                                     "S": T("c:wires/steel")}, "immersive_melodies:lute"))  # IE's steel wire (#858)
put(IM + "didgeridoo.json", shaped(["P  ", " PL", "  P"], {"P": T("minecraft:planks"), "L": T("c:dyes/blue")},
                                   "immersive_melodies:didgeridoo"))

# ---------- Create: Integrated Farming (fishing, #352) ----------
CIF = "create_integrated_farming/recipe/crafting/"
# A cordage net on a bronze frame (bronze faces water), Act 3, two per craft as upstream.
put(CIF + "fishing_net.json", shaped(["#/", "/a"], {"#": CORD, "/": T("c:rods/wooden"), "a": T("c:ingots/bronze")},
                                     "create_integrated_farming:fishing_net", count=2))
# The roost's canvas was Farmer's Delight's own item; hay is the mod's own fallback.
put(CIF + "roost.json", shaped(["b b", "#c#", "b#b"], {"#": I("minecraft:hay_block"), "b": I("minecraft:bamboo"),
                                                      "c": T("c:crops/wheat")}, "create_integrated_farming:roost"))
put(CIF + "lava_fishing_net.json", OFF)
put(CIF + "vacuum_harvester.json", OFF)

# ---------- Configs ----------
with open(os.path.join(ROOT, "pack/config/immersive_melodies.json"), "w") as f:
    # JSON has no comments: mobs spawn with no instruments and drop none, so instruments come only from their act's
    # recipe (rule: nothing reachable before its materials). "version" must match or the mod resets the file.
    json.dump({"version": 1, "mobInstrumentFactors": {}, "mobInstrumentDropFactor": 0.0}, f, indent=2)
    f.write("\n")
with open(os.path.join(ROOT, "pack/config/exposure-server.toml"), "w") as f:
    f.write("# Pack changes only (docs/progression/families/pastimes.md); NeoForge fills in the rest.\n"
            "[lightroom]\n"
            "\t# Rule 8, no vanilla XP: printing a photograph gives none (upstream 2, 4 and 4).\n"
            "\texperience_black_and_white = 0\n"
            "\texperience_color = 0\n"
            "\texperience_chromatic = 0\n")
print("written")
