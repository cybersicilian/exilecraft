"""Ledger rows for the weave pass's small families (2026-11-29): AstikorCarts Redux (vehicles), Exposure and Immersive
Melodies (pastimes), Create: Integrated Farming (fishing), Numismatics' creative vendor (create-core). Iron's Artifice's
hidden ids live in generators/guns/guns_gen.py, which owns guns.csv. Idempotent: drops these mods' rows from each CSV
(for create-core only the ids listed) and re-appends them.

    python3 tools/progression/generators/pastimes/ledger_small_families.py"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger is kept by hand now. A run on 30 Nov changed 4 ledgers (172+/172- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger"), "generators/pastimes/ledger_small_families.py")
import csv, os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
L = os.path.join(ROOT, "docs/progression/ledger") + os.sep
HEAD = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
        "replaced_by", "notes"]


def R(mod, item, name, kind, act, gate, station, skill, level, change, mech, repl, notes):
    return dict(zip(HEAD, [mod, item, name, kind, str(act), gate, station, skill, str(level), change, mech, repl,
                           notes]))


A = "astikorcartsredux"
VEH = [
    R(A, f"{A}:wheel", "Wheel", "item", 0, "Construction 1 at the carpentry bench; sticks and planks (Act 0)",
      "exile:carpentry_bench", "construction", 1, "recipe", "datapack", "",
      "Sticks are #c:rods/wooden. The wooden cart wheel; Simulated's rubber wheels are the Act 3 vehicle rung"),
    R(A, f"{A}:*_hand_cart", "Hand carts (11 woods)", "item", 0,
      "Construction 1 at the carpentry bench; planks, a chest, cordage and two wheels (Act 0)",
      "exile:carpentry_bench", "construction", 1, "recipe", "datapack", "",
      "The design's Act 0 hand cart, pulled by the player. Copper left the recipe (copper carries power). Hooks: "
      "nearby storage like the supply cart, and a calorie cost to pull (families/vehicles.md, 2026-11-29)"),
    R(A, f"{A}:*_supply_cart", "Supply carts (11 woods)", "item", 1,
      "Construction 5 at the carpentry bench; an iron axle (Act 1)", "exile:carpentry_bench", "construction", 5,
      "recipe", "datapack", "",
      "The design's Act 1 ox cart (#335): pulled by a horse, donkey, mule or other saddleable animal. Counts as "
      "nearby storage (PackAnimals.mobileStorage, b1c28933; its GameTest has not run). Iron replaces copper"),
    R(A, f"{A}:*_animal_cart", "Animal carts (11 woods)", "item", 1,
      "Construction 5 at the carpentry bench; an iron axle (Act 1)", "exile:carpentry_bench", "construction", 5,
      "recipe", "datapack", "", "Hauls livestock between pens and towns (husbandry); no other mod moves animals"),
    R(A, f"{A}:*_plow", "Plows (11 woods)", "item", 1,
      "Farming 5; an iron share (Act 1); tills with the hoes put in it", "exile:carpentry_bench", "farming", 5,
      "recipe", "datapack", "",
      "Driven field work: a draft animal pulls it, its three tool slots take hoes (Tinkers hoes wear down), and each "
      "block tilled with a hoe pays Farming 1 to the driver (Core's UsePlowCriterionMixin). Create's mechanical "
      "plough is the unattended rung and trains nothing"),
    R(A, f"{A}:*_seed_drill", "Seed drills (11 woods)", "item", 1,
      "Farming 5; a chest seed box and an iron feed (Act 1)", "exile:carpentry_bench", "farming", 5, "hook",
      "core-hook", "",
      "Sows from its seed box (#c:crops, #c:seeds) behind a draft animal; no Create part sows. The hopper became "
      "iron (the hopper waits for Create's chute). Hook: sowing pays Farming and follows the soil rules (#101)"),
    R(A, f"{A}:crimson_*", "Crimson carts and implements", "item", 4,
      "Crimson planks, through the Descent (Act 4); otherwise as the oak one", "exile:carpentry_bench",
      "construction", 22, "recipe", "datapack", "", "Nether wood sets the act; fireproof wood like the vanilla set"),
    R(A, f"{A}:warped_*", "Warped carts and implements", "item", 4,
      "Warped planks, through the Descent (Act 4); otherwise as the oak one", "exile:carpentry_bench",
      "construction", 22, "recipe", "datapack", "", "Nether wood sets the act"),
    R(A, f"{A}:*_reaper", "Reapers (11 woods)", "item", "-", "Cut", "", "", "", "cut", "datapack",
      "create:mechanical_harvester (unattended) and RightClickHarvest (by hand: Farming XP, replants)",
      "Its swath harvest breaks and drops crops, skipping RightClickHarvest's replant, XP and soil rules (#101); a "
      "third harvester at Act 1 is one job done twice. Recipes off (design call, families/vehicles.md)"),
    R(A, f"mechanic:{A}:draft_animals", "Who pulls a cart", "mechanic", 1,
      "Config default: every saddleable animal not steered by an item (horses, donkeys, mules, llamas); the hand "
      "cart is pulled by the player", "", "", "", "keep", "none", "",
      "pull_animals left at default. Feed for draft animals is the husbandry hook (#330)"),
    R(A, f"mechanic:{A}:carts_as_storage", "Carts as nearby storage", "mechanic", 0,
      "Supply carts done (b1c28933); hand carts not yet", "", "", "", "hook", "core-hook", "",
      "Add astikorcartsredux:hand_cart to PackAnimals.mobileStorage, and let carts hold blocks like pack animals "
      "(decisions.md 2026-11-29: a moving inventory, not a chest)"),
]

P_E, P_M = "exposure", "immersive_melodies"
PAST = [
    R(P_E, f"{P_E}:*", "Exposure render and state ids", "item", 0,
      "Not obtainable: camera states and parts, album and chromatic-sheet fill states, frame size blocks, the flash "
      "light block", "", "", "", "hide", "datapack", "", "Fallback for every Exposure id; real items below"),
    R(P_E, f"{P_E}:camera", "Camera", "item", 2,
      "Engineering 10 at the engineering bench; a brass body, a glass lens and a silvered mirror (silver, Act 2)",
      "exile:engineering_bench", "engineering", 10, "recipe", "datapack", "",
      "Brass for the mechanism, silver for the mirror (material roles). Its lens slot takes a spyglass (Act 2), the "
      "flash slot the Act 3 light bulb. A photo stamps the room's survey for builder commissions (#459)"),
    R(P_E, f"{P_E}:camera_stand", "Camera Stand", "item", 1, "Iron and smooth stone (Act 1)", "exile:workbench",
      "construction", 5, "keep", "none", "", "A tripod; self-timer and stand shots"),
    R(P_E, f"{P_E}:black_and_white_film", "Black and White Film", "item", 2,
      "Alchemy 10; a silver nugget for the emulsion, bone meal (gelatin), gunpowder (nitrate base), kelp (Act 2)",
      "exile:alchemy_bench", "alchemy", 10, "recipe", "datapack", "", "Silver halide: iron nugget became silver"),
    R(P_E, f"{P_E}:high_sensitivity_black_and_white_film", "High-Sensitivity Black and White Film", "item", 3,
      "Alchemy 15; prismarine crystals (Act 3)", "exile:alchemy_bench", "alchemy", 15, "recipe", "datapack", "",
      "Faster film for low light"),
    R(P_E, f"{P_E}:color_film", "Color Film", "item", 3, "Alchemy 15; silver nugget and lapis dye layers (Act 3)",
      "exile:alchemy_bench", "alchemy", 15, "recipe", "datapack", "", "Gold left the recipe (gold is inscription)"),
    R(P_E, f"{P_E}:high_sensitivity_color_film", "High-Sensitivity Color Film", "item", 3,
      "Alchemy 15; prismarine crystals and lapis (Act 3)", "exile:alchemy_bench", "alchemy", 15, "recipe",
      "datapack", "", ""),
    R(P_E, f"{P_E}:developed_black_and_white_film", "Developed Black and White Film", "item", 2,
      "Develop: the film, a water bottle and salt (sodium chloride, Act 0)", "exile:alchemy_bench", "alchemy", 10,
      "recipe", "datapack", "",
      "Talbot's salt fix. Create's sequenced assembly (fill water, deploy salt) runs the same recipe faster"),
    R(P_E, f"{P_E}:developed_color_film", "Developed Color Film", "item", 3,
      "Develop: the film, a water bottle, potash lye (potassium hydroxide, Act 1) and salt", "exile:alchemy_bench",
      "alchemy", 15, "recipe", "datapack", "",
      "Replaces the awkward, thick and mundane potions (vanilla brewing is cut). Create: fill, deploy lye, deploy salt"),
    R(P_E, f"{P_E}:lightroom", "Lightroom", "block", 1, "Planks, an iron trapdoor and a red glass safelight (Act 1)",
      "exile:carpentry_bench", "construction", 5, "recipe", "datapack", "",
      "Prints photographs (paper and dyes); red glass replaces the redstone torch (wiring, #22). Its vanilla XP per "
      "print is 0 (pack/config/exposure-server.toml)"),
    R(P_E, f"{P_E}:photograph", "Photograph", "item", 0,
      "Old photographs in village, mineshaft and dungeon loot (Act 0); printed in the lightroom from Act 2", "", "",
      "", "keep", "none", "", "Copying (paper and dyes) and stacking kept"),
    R(P_E, f"{P_E}:aged_photograph", "Aged Photograph", "item", 0, "Loot, or a photograph aged with brown dye and a brush",
      "", "", "", "keep", "none", "", ""),
    R(P_E, f"{P_E}:stacked_photographs", "Stacked Photographs", "item", 0, "Photographs stacked in hand", "", "", "",
      "keep", "none", "", ""),
    R(P_E, f"{P_E}:chromatic_sheet", "Chromatic Sheet", "item", 2,
      "Three black-and-white exposures through red, green and blue filters (Act 2)", "", "", "", "keep", "none", "",
      "Tri-colour printing before colour film"),
    R(P_E, f"{P_E}:album", "Photo Album", "item", 0, "A book and quill and a phantom membrane", "", "", "", "keep",
      "none", "", ""),
    R(P_E, f"{P_E}:signed_album", "Signed Photo Album", "item", 0, "An album signed in hand", "", "", "", "keep",
      "none", "", ""),
    R(P_E, f"{P_E}:photograph_frame", "Photograph Frame", "item", 0, "An item frame, planks and sticks", "", "", "",
      "keep", "none", "",
      "Hung like a painting (an entity). Hook: the room scan should score hung photographs and paintings as decor"),
    R(P_E, f"{P_E}:glass_photograph_frame", "Glass Photograph Frame", "item", 0, "A frame behind glass panes", "", "",
      "", "keep", "none", "", ""),
    R(P_E, f"{P_E}:interplanar_projector", "Interplanar Projector", "item", 4,
      "An eye of ender and tinted glass (Act 4)", "", "", "", "keep", "none", "",
      "A filter that loads an image from a file or URL on the photographer's PC. Its prints carry no survey stamp, "
      "so commissions ignore them. Design call (families/pastimes.md)"),
    R(P_E, f"{P_E}:broken_interplanar_projector", "Broken Interplanar Projector", "item", 0,
      "No source in this pack (no loot or trade places it)", "", "", "", "hide", "datapack", "", ""),
    R(P_E, f"loot:{P_E}:chests/*", "Exposure's chest additions", "loot", 0,
      "Old photographs and a few film rolls in village, mineshaft, dungeon, shipwreck and stronghold chests", "", "",
      "", "keep", "none", "", "Photographs only: no gear, coins, emeralds or XP items"),
    R(P_E, f"recipe:create:sequenced_assembly/*film_developing", "Create film developing", "recipe", 2,
      "Spout and deployer: water, then lye (colour) and salt", "create:deployer", "", "", "recipe", "datapack", "",
      "Same chemistry as the bench, faster (rule 1); was water and vanilla potion fluids"),
    R(P_E, f"mechanic:{P_E}:survey_photos", "Survey photos", "mechanic", 2,
      "A photo stamps the room it was taken in; a builder resident's commission takes a print that meets it", "",
      "", "", "keep", "none", "", "Done in Exile Commons (compat/ExposureSurveys, #459)"),
    R(P_E, f"mechanic:{P_E}:exploration_photos", "Photographs train Exploration", "mechanic", 2,
      "The first photograph of each biome, structure or named place pays Exploration", "exile:survey_desk",
      "exploration", 10, "hook", "core-hook", "",
      "Core hook on Exposure's frame event (beside ExposureSurveys): ExileXp.awardFirst(Exploration, 'photo:<place>')"),
    # Immersive Melodies
    R(P_M, f"{P_M}:*_hand", "Held-instrument model ids", "item", 0, "Not obtainable: render models", "", "", "",
      "hide", "datapack", "", ""),
    R(P_M, f"{P_M}:trumpet", "Trumpet (the Brass horn)", "item", 1,
      "Smithing 5 at the forge; brass ingots and sheet (Act 1)", "exile:forge", "summoning", 5, "hook", "core-hook",
      "", "The Bard's Brass horn (combat-classes.md): calls, one blast spends Inspiration on an instant effect. "
      "Copper and iron became brass (brass's role is instruments). Hook #576; trains Performance once #547 lands"),
    R(P_M, f"{P_M}:lute", "Lute", "item", 4, "Steel wire strings (Act 4), planks and a stick", "exile:carpentry_bench",
      "summoning", 22, "hook", "core-hook", "",
      "The Bard's Lute: held songs, the effect lasts while you play. String became steel (the first metal drawn to "
      "wire: #c:wires/steel, IE's steel wire, #858). Hook #576"),
    R(P_M, f"{P_M}:flute", "Flute", "item", 0, "A bone and sticks (Act 0)", "", "", "", "keep", "none", "",
      "Pastime instrument: plays songs, no Bard effect (design call, families/pastimes.md)"),
    R(P_M, f"{P_M}:vielle", "Vielle", "item", 0, "Logs, string and a stick (Act 0)", "", "", "", "keep", "none", "",
      "Pastime instrument"),
    R(P_M, f"{P_M}:tiny_drum", "Tiny Drum", "item", 0, "Leather, string and a log (Act 0)", "", "", "", "keep",
      "none", "", "Pastime instrument"),
    R(P_M, f"{P_M}:bagpipe", "Bagpipe", "item", 0, "Flutes and leather (Act 0)", "", "", "", "keep", "none", "",
      "Pastime instrument"),
    R(P_M, f"{P_M}:didgeridoo", "Didgeridoo", "item", 0, "Planks and blue dye (Act 0)", "", "", "", "recipe",
      "datapack", "", "Lapis (Act 3) became #c:dyes/blue: a painted hollow log is an Act 0 instrument"),
    R(P_M, f"{P_M}:piano", "Piano", "item", 1, "Bones and note blocks (Act 1)", "", "", "", "keep", "none", "",
      "Pastime instrument (an item played in hand)"),
    R(P_M, f"{P_M}:ender_bass", "Ender Bass", "item", 1, "Note blocks and an ender pearl (Act 1)", "", "", "", "keep",
      "none", "", "Pastime instrument"),
    R(P_M, f"{P_M}:handpan", "Handpan", "item", 1, "Brass ingots and sheet (Act 1)", "exile:forge", "smithing", 5,
      "recipe", "datapack", "", "Copper became brass (copper carries power; brass is instruments)"),
    R(P_M, f"{P_M}:triangle", "Triangle", "item", 1, "Brass nuggets (Act 1)", "exile:forge", "smithing", 5, "recipe",
      "datapack", "", "Copper became brass"),
    R(P_M, f"mechanic:{P_M}:mob_instruments", "Mobs carrying instruments", "mechanic", 0,
      "Off: no mob spawns with or drops an instrument", "", "", "", "config", "config", "",
      "pack/config/immersive_melodies.json (mobInstrumentFactors {}, mobInstrumentDropFactor 0), so an Act 4 lute "
      "never drops from an Act 0 zombie"),
    R(P_M, f"mechanic:{P_M}:bard_songs", "The Bard's calls and songs", "mechanic", 1,
      "Horn calls from Act 1, lute songs from Act 4; players in earshot (48 blocks) get the effect", "", "summoning",
      5, "hook", "core-hook", "",
      "#576: Core reads Immersive Melodies' play state (InstrumentItem playback, ItemActionMessage) for trumpet and "
      "lute only, applies the call or song effect, fills and spends Inspiration, trains Performance"),
    R(P_M, f"mechanic:{P_M}:midi_upload", "Uploading songs", "mechanic", 0, "Any player may upload a MIDI song", "",
      "", "", "keep", "none", "", "uploadPermissionLevel 0 (default): a friends' server"),
]

CIF = "create_integrated_farming"
FISH = [
    R(CIF, f"{CIF}:fishing_net", "Fishing Net", "block", 3,
      "Engineering 15; cordage on a bronze frame (bronze faces water, Act 3), two per craft",
      "exile:engineering_bench", "engineering", 15, "recipe", "datapack", "",
      "The Fishing tab's trawler (#352). With Tide loaded it fishes through Tide (TideFishingNetCatchProvider) as "
      "FishingNetFakePlayer, a ServerPlayer at Fishing 1, so Core's fish gate should leave it river-and-lake fish "
      "only and ExileXp pays nothing (check in a dev world). Farmer's Delight's safety net left the recipe (rule 7)"),
    R(CIF, f"{CIF}:roost", "Roost", "block", 0, "Farming 1; hay, bamboo and wheat (Act 0)", "exile:workbench",
      "farming", 1, "recipe", "datapack", "",
      "A nest box: a leashed chicken lays into an item handler, fed from #minecraft:chicken_food or plant oil (its "
      "data maps). Farmer's Delight's canvas became hay (the mod's own fallback recipe)"),
    R(CIF, f"{CIF}:chicken_roost", "Chicken Roost", "block", 0, "A chicken put on a roost (Act 0)", "", "", "",
      "keep", "none", "", "Eggs need feed, so it is husbandry, not a free source (rule 5)"),
    R(CIF, f"{CIF}:*roost_*", "Roosts for bird mods not in the pack", "block", 0,
      "Not obtainable: ducks, geese and cold or warm chickens of untitledduckmod, confluence and vanillabackport",
      "", "", "", "hide", "datapack", "", "Their loot tables load only with those mods"),
    R(CIF, f"{CIF}:environmental_duck_roost", "Duck Roost (Environmental)", "block", 0,
      "Not obtainable: Environmental is not in the pack", "", "", "", "hide", "datapack", "", ""),
    R(CIF, f"{CIF}:autumnity_turkey_roost", "Turkey Roost (Autumnity)", "block", 0,
      "Not obtainable: Autumnity is not in the pack", "", "", "", "hide", "datapack", "", ""),
    R(CIF, f"{CIF}:lava_fishing_net", "Lava Fishing Net", "block", "-", "Cut", "", "", "", "cut", "datapack",
      "Tide lava fishing (Fishing 60, lava hook)", "A net would skip the Fishing 60 gate (#352). Recipe off"),
    R(CIF, f"{CIF}:vacuum_harvester", "Vacuum Harvester", "block", "-", "Cut", "", "", "", "cut", "datapack",
      "create:mechanical_harvester with a chute or funnel",
      "A harvester, fan and chute in one block: one job done twice (#352). Recipe off"),
]

GUNS = [R("irons_artifice", f"irons_artifice:{i}", n, "item", 0, g, "", "", "", "hide", "datapack", "", note)
        for i, n, g, note in [
            ("antigravity_modifer", "Antigravity Modifier", "Not obtainable: no recipe or loot",
             "Misspelt duplicate of antigravity_powder_modifier"),
            ("fairy_dust_modifier", "Fairy Dust Modifier", "Not obtainable: no recipe or loot", "Unfinished upstream"),
            ("heavy_bolt_modifier", "Heavy Bolt Modifier", "Not obtainable: no recipe or loot", "Unfinished upstream"),
            ("infinity_modifier", "Infinity Modifier", "Not obtainable: no recipe or loot",
             "Creative only; endless ammo would break rule 5"),
            ("gun", "Gun (model)", "Not obtainable: render item", "Named in gun oil's recipe only as an internal id"),
            ("gun_display", "Gun display", "Not obtainable: render item", ""),
            ("pistol_display", "Pistol display", "Not obtainable: render item", ""),
            ("example_gun_display", "Example gun display", "Not obtainable: render item", ""),
            ("illificer_spawn_egg", "Illificer Spawn Egg", "Creative only", ""),
        ]]

CC = [R("numismatics", "numismatics:creative_vendor", "Creative Vendor", "block", 0, "Creative only", "", "", "",
        "hide", "datapack", "", "Sells without stock; no recipe")]


def rewrite(fname, rows, mods=None, ids=None):
    path = L + fname
    exists = os.path.exists(path)
    old = list(csv.DictReader(open(path, newline="", encoding="utf-8"))) if exists else []
    crlf = exists and b"\r\n" in open(path, "rb").read(4096)
    keep = [r for r in old if not ((mods and r["mod"] in mods) or (ids and r["item"] in ids))]
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=HEAD, lineterminator="\r\n" if crlf else "\n")
        w.writeheader()
        for r in keep + rows:
            w.writerow({k: r.get(k, "") for k in HEAD})
    print(fname, len(keep), "kept +", len(rows))


rewrite("vehicles.csv", VEH, mods={A})
rewrite("pastimes.csv", PAST, mods={P_E, P_M})
rewrite("fishing.csv", FISH, mods={CIF})
rewrite("create-core.csv", CC, ids={"numismatics:creative_vendor"})
