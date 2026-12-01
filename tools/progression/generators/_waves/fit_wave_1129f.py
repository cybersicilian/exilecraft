#!/usr/bin/env python3
"""Fit the 29 Nov mod wave (f): Create: Aeroworks, Streams Reflowing, CC:C Bridge, Mystical Agradditions and Farmer's
Spell 'n Spell Book. Async, AppleSkin and Chat Notify add no content and have no rows. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave_1129f.py --index DIR

DIR is a content index (tools/progression/index_jars.py over the jars, or index_pack.sh). Writes recipe rules and
recipes under datapacks/exile-progression/data/, each mod's rows in its family ledger, Farmer's Spell's food table,
each mod's matrix entry, and fit_wave_1129f.json beside this file (every file written, for staging by path).

The calls are in docs/progression/design-calls-mod-wave-1129f.md. In short:
  - Aeroworks: keep. Verb: holding an airship level (gyroscope) and flying it from a cockpit (joystick, control desk
    and its modules) on Aeronautics' redstone links. Act 4, as Aeronautics' ships.
  - Streams Reflowing: keep. Streams that run downhill to named rivers, lakes at their own heights. Plain water, so
    finite fluids hold: a stream bucketed dry stays dry. It turns vanilla's water and lava springs into no-ops.
  - CC:C Bridge (Ian): keep the Animatronic (a computer poses a puppet) and the Target block (a computer reads what a
    Display Link shows). The Source block is Create 6's own Display Link peripheral; the RedRouter sidesteps "redstone
    output needs power" (#534); the Scroller Pane is Create's scroll value and the computer's own input.
  - Mystical Agradditions (Ian): keep. Insanium is a sixth grist (Act 9, four pure grist around a Prometheum ingot),
    and its verb is the boss seeds: Nether Star, Dragon Egg and Gaia Spirit crops. Paxels stay (Ian), one per grist,
    made from that grist's blocks, since Mystical Agriculture's own tools are cut. Coals and apples are numbers
    (rule 2), ores and essence ingots are cut as Mystical Agriculture's are, its Tinkers fluids cast those ingots.
  - Farmer's Spell (Ian): keep the School of Gluttony and the arcane kitchen. Act 3. Its knives, blades, ladle, fork
    and chef armour are gear (rule 6), its upgrade orbs and affinity rings numbers (rule 2, as Iron's are), its stove
    a second stove (as Goety's Delight's).
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger is kept by hand now. A run on 30 Nov changed 8 files (196+/128- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger"), "generators/_waves/fit_wave_1129f.py")
import csv, io, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression", "generators", "food"))
sys.path.insert(0, HERE)
import gen_alex_foods as af  # noqa: E402  (KIND: calories by kind)
import fit_wave_1129d as w  # noqa: E402  (write, write_ledger, write_matrix, write_rules, row, cut_row, sub, take)

DP, LEVEL, GEAR = w.DP, w.LEVEL, w.GEAR
REPORT = os.path.join(HERE, "fit_wave_1129f.json")
AW, SR, CB, MAA, FS = "aeroworks", "streamsreflowing", "cccbridge", "mysticalagradditions", "farmers_spell"
MA = "mysticalagriculture"
JAR = {AW: "aeroworks", SR: "StreamsReflowing", CB: "cccbridge", MAA: "MysticalAgradditions", FS: "farmers-spell"}


def jar(idx, ns):
    for f in sorted(os.listdir(idx)):
        if f.startswith(JAR[ns]) and f.endswith(".json"):
            return json.load(open(os.path.join(idx, f), encoding="utf-8"))
    sys.exit(f"no {JAR[ns]}*.json in {idx}")


# ---------------------------------------------------------------- Aeroworks

def fit_aeroworks(d):
    rows = [w.row(AW, f"{AW}:*", "Create: Aeroworks cockpit parts", "block", 4, "Engineering 22",
                  "exile:engineering_bench", "engineering", 22, notes="Keep. Verb: flying a ship from a cockpit. The "
                  "control desk and stand take modules (lever, button, keypad, pedal, joystick, wheel, yoke, throttle "
                  "quadrant); outputs ride Create's redstone links. Copper and dyed modules are looks")]
    for i in w.ids(d):
        p, name, kind = i.split(":")[1], w.name_of(d, AW, i), w.kind_of(d, i)
        if p == "gyroscope":
            rows.append(w.row(AW, i, name, kind, 4, "Engineering 22; runs on rotation", "exile:engineering_bench",
                              "engineering", 22, notes="Keep. Verb: holding a ship level. Strength from input RPM; an "
                              "analog signal frees an axis so the ship can roll and pitch, then settles"))
        elif p.endswith("_servo"):
            rows.append(w.row(AW, i, name, kind, 4, "Engineering 22", "exile:engineering_bench", "engineering", 22,
                              notes="Keep: turns a link signal into a set angle (stepper: steps), for control surfaces"))
    w.write_ledger("vehicles", rows, {AW})
    w.write_matrix("vehicles", AW, {"name": "Create: Aeroworks", "subsystems": {"cockpit": w.sub(
        "Gyroscopes, servos and the cockpit", "move", 4,
        "Keeps an airship level and flies it from a desk of levers, joysticks, yokes and throttles on redstone links.",
        [w.take("aeronautics:airships", "host", "the assembled ship it steadies and steers"),
         w.take("create:kinetics", "power", "rotation for the gyroscope"),
         w.take("create:signals", "hook", "module outputs on redstone link frequencies"),
         w.take("exile_core:skills", "gate", "Engineering 22")],
        leaf="control: nothing is made from it")}})
    return len(rows)


# ---------------------------------------------------------------- Streams Reflowing

def fit_streams(d):
    rows = [w.row(SR, "mechanic:streamsreflowing_streams", "Streams, tiered lakes, river currents", "mechanic", 0,
                  "World generation", notes="Keep. Streams follow the land downhill into rivers and the sea; lakes sit "
                  "at their own heights; rivers flow to the ocean and carry boats. Plain water (forceBakedFluid off), "
                  "so source conversion stays off and a bucketed stream stays empty (worldgen.md, finite fluids). "
                  "Spring heads and named rivers (#485) can key off its streams"),
            w.row(SR, f"{SR}:stream", "Stream water", "block", 0, "Placed by world generation only", change="hide",
                  notes="its baked stream fluid, used only with forceBakedFluid or Flowing Fluids; neither is on")]
    w.write_ledger("bosses", rows, {SR})  # beside Terralith and Tectonic's world rows
    return len(rows)


# ---------------------------------------------------------------- CC:C Bridge

CB_CUT = {"source_block": ("create:display_link", "Create 6's Display Link peripheral already takes text from a "
                           "computer"),
          "redrouter_block": ("computercraft:wired_modem_full", "redstone from a computer must need power (#534); a "
                              "modem network already carries it far"),
          "scroller_block": ("computercraft:computer_normal", "a computer's own input: Create's scroll value and "
                             "the keyboard")}


def fit_cccbridge(d):
    rows = []
    for i in w.ids(d):
        p, name, kind = i.split(":")[1], w.name_of(d, CB, i), w.kind_of(d, i)
        if p in CB_CUT:
            rows.append(w.cut_row(CB, i, name, kind, *CB_CUT[p]))
        elif p == "animatronic_block":
            rows.append(w.row(CB, i, name, kind, 3, "Engineering 15", "exile:engineering_bench", "engineering", 15,
                              notes="Keep (Ian). Verb: a computer poses a robot puppet (head, arms, face): shop "
                              "signs, greeters, jokes"))
        elif p == "target_block":
            rows.append(w.row(CB, i, name, kind, 3, "Engineering 15", "exile:engineering_bench", "engineering", 15,
                              notes="Keep (Ian). Verb: a computer reads what a Display Link shows, so any display "
                              "source (stress, fluid, train times) becomes a number in Lua"))
    n = w.write_rules(CB, outputs_=[f"{CB}:{p}" for p in CB_CUT])
    w.write_ledger("computers", rows, {CB})
    w.write_matrix("computers", CB, {"name": "CC:C Bridge", "subsystems": {"bridge": w.sub(
        "Animatronics and Display Link reading", "build", 3,
        "Lua reads any Display Link source through the Target block and poses Animatronic puppets.",
        [w.take("computercraft:computers", "host", "the computer that drives them"),
         w.take("create:logistics", "part", "the display sources the Target block reads"),
         w.take("exile_core:skills", "gate", "Engineering 15")],
        leaf="automation and show: nothing is made from it")}})
    return len(rows), n


# ---------------------------------------------------------------- Mystical Agradditions

TIERS = {"inferium": (7, 46, "coarse"), "prudentium": (7, 50, "sifted"), "tertium": (7, 54, "fine"),
         "imperium": (8, 55, "bolted"), "supremium": (8, 60, "pure")}
BOSS_CROPS = ("nether_star", "dragon_egg", "gaia_spirit")
ABSENT = ("awakened_draconium", "neutronium", "nitro_crystal")  # Draconic Evolution, Avaritia, Powah: not in the pack
MAA_DROPS = {"withering_soul": "the Wither", "dragon_scale": "the Ender Dragon", "nether_star_shard": "its crop",
             "dragon_egg_chunk": "its crop"}
MA_MATS = "Tinkers materials (rule 6); grist blocks"


def maa_class(p):
    """(act, gate, level, change, replaced_by, notes) for one Agradditions id, or None for the fallback."""
    if p.endswith("_paxel"):
        t = p.removesuffix("_paxel")
        if t in TIERS:
            a, lv, g = TIERS[t]
            return a, f"Three blocks of {g} grist on two sticks; Farming {lv}", lv, "recipe", "", \
                "Keep (Ian): pick, axe and shovel in one. Mystical Agriculture's own tools are cut, so the paxel " \
                "takes its grist's blocks; repair it with that grist"
        return "-", "Cut", "", "cut", GEAR, "awakened supremium is cut in Mystical Agriculture"
    if any(p.startswith(x) for x in ABSENT):
        return "-", "Hidden: its mod is not in the pack", "", "hide", "", "no recipe without its source mod"
    if p.endswith(("_coal", "_coal_block")):
        return "-", "Cut", "", "cut", "minecraft:coal", "rule 2: a coal that only burns longer"
    if p.endswith("_apple"):
        return "-", "Cut", "", "cut", "minecraft:golden_apple", "rule 2: an apple of stronger effects"
    if p.endswith("_ore"):
        return "-", "Cut", "", "cut", "star grit", "Mystical Agriculture's ores are cut: grist is grown"
    if p.startswith("molten_") or p.startswith("insanium_ingot") or p.startswith("insanium_gemstone") \
            or p == "insanium_nugget":
        return "-", "Cut", "", "cut", MA_MATS, "as Mystical Agriculture's essence ingots and their Tinkers fluids"
    if p == "creative_essence":
        return "-", "Creative only", "", "hide", "", "creative item"
    if p == "insanium_essence":
        return 9, "Four pure grist around a Prometheum ingot (Act 9); Farming 65", 65, "recipe", "", \
            "Verb (rule 2): the boss seeds. Nether Star, Dragon Egg and Gaia Spirit seeds take it"
    if p in ("insanium_block", "insanium_farmland"):
        return 9, "Insanium grist", 65, "keep", "", ""
    if p in MAA_DROPS:
        return 9, f"Dropped by {MAA_DROPS[p]}", 65, "keep", "", "a boss-seed ingredient"
    return None


def fit_agradditions(d):
    rows = [w.row(MAA, f"{MAA}:*", "Mystical Agradditions", "item", 9, "Insanium; Farming 65", "", "farming", 65,
                  notes="Fallback. Keep (Ian): Insanium, a sixth grist, and the boss seeds it grows")]
    for i in w.ids(d):
        ns, p = i.split(":")
        name, kind = w.name_of(d, ns, i), w.kind_of(d, i)
        if ns == MA:  # crop, seed and essence ids it registers in Mystical Agriculture's namespace
            crop = re.sub(r"_(crop|seeds|essence)$", "", p)
            if crop in BOSS_CROPS:
                rows.append(w.row(MAA, i, name, kind, 9, "Insanium seeds at the infusion altar; Farming 65", "",
                                  "farming", 65, notes=f"boss seed: grows {crop.replace('_', ' ')}"))
            else:
                rows.append(w.row(MAA, i, name, kind, "-", "Hidden: its mod is not in the pack", change="hide"))
            continue
        c = maa_class(p)
        if c is None:
            if p.endswith("_crux") and p.removesuffix("_crux") in BOSS_CROPS:
                c = (9, "Insanium grist, diamond blocks and the boss material", 65, "keep", "", "the crop's soil block")
            else:
                continue
        a, gate, lv, change, rb, notes = c
        mech = "datapack" if change in ("cut", "recipe", "hide") else "none"
        rows.append(w.row(MAA, i, name, kind, a, gate, "", "farming" if lv else "", lv, change, mech, rb, notes))
    cut = [f"{MAA}:{r['item'].split(':')[1]}" for r in rows if r["change"] == "cut" and r["item"].startswith(MAA)]
    n = w.write_rules(MAA, outputs_=cut, remove=[f"{MAA}:{t}_paxel" for t in TIERS])
    for t, (a, lv, g) in TIERS.items():  # paxels from grist blocks, since the grist tools are cut
        w.write(os.path.join(DP, MAA, "recipe", f"paxel/{t}.json"), {
            "type": "minecraft:crafting_shaped", "pattern": ["BBB", " S ", " S "],
            "key": {"B": {"item": f"{MA}:{t}_block"}, "S": {"tag": "c:rods/wooden"}},
            "result": {"id": f"{MAA}:{t}_paxel"}})
    w.write(os.path.join(DP, MAA, "recipe", "insanium_essence.json"), {
        "type": "minecraft:crafting_shaped", "pattern": [" # ", "#X#", " # "],
        "key": {"#": {"item": f"{MA}:supremium_essence"}, "X": {"item": "oritech:prometheum_ingot"}},
        "result": {"id": f"{MAA}:insanium_essence"}})
    w.write_ledger("nature", rows, {MAA})
    w.write_matrix("nature", MAA, {"name": "Mystical Agradditions", "subsystems": {"insanium": w.sub(
        "Insanium and the boss seeds", "make", 9,
        "A sixth grist above pure grist that grows the boss materials (Nether Stars, Dragon Eggs, Gaia Spirits), "
        "plus one paxel per grist.",
        [w.take(f"{MA}:resource_crops", "host", "the infusion altar, grist and farmland"),
         w.take("oritech:machines", "material", "a Prometheum ingot per Insanium"),
         w.take("exile_core:skills", "gate", "Farming 65")],
        leaf="boss materials without the fight, at the end of the ladder")}})
    return len(rows), n


# ---------------------------------------------------------------- Farmer's Spell

FS_GEAR = ("boreal_knife", "echoing_knife", "hell_knife", "mithril_knife", "gospel", "grow_knife", "twilight_blade",
           "cherry_spoon", "iris_fork", "gluttony_chef_apron", "gluttony_chef_boots", "gluttony_chef_hat",
           "gluttony_chef_leggings")
FS_CUT = {**{g: (GEAR, "rule 6: stat gear; Farmer's Delight's knife is the kitchen's") for g in FS_GEAR},
          **{o: ("Channeling flat bonus (magic.csv)", "rule 2: an upgrade orb, cut as Iron's are")
             for o in ("gluttony_upgrade_orb", "upgrade_orb_gluttony", "glutton_upgrade_orb")},
          "affinity_ring_glutton": ("Channeling flat bonus", "rule 2: +1 spell level, numbers"),
          "foodgeist_ring": ("Channeling flat bonus", "rule 2: numbers on a ring"),
          "cinderous_stove": ("farmersdelight:stove", "a second stove, as Goety's Delight's"),
          "decrepit_scrap": ("farmersdelight:stove", "its one use was the cut stove")}
FS_HIDE = ("affinity_ring_gluttony", "scroll_gluttony", "bad_apple", "foodgeist_spawn_egg", "icebreaker_bread")
FS_FOOD = {
    "fruit": "amethyst_beetroot goodberry",
    "raw_meat": "hogskin_slice icy_egg",
    "cooked": "fired_ice_egg cinderoous_ham hogskin_sausage blood_tofu foodgeist_cheese mithril_cheese",
    "sweet": "amethyst_mooncake amethyst_sugar arcane_cocoa butter_beer catacombs_wine ceric_cross_bun cleric_heart "
             "eden_apple_tart_slice eden_baked_apple energized_candy energized_caramel evasion_milk "
             "frosted_shaved_ice glided_divine_ice_cream goodberry_juice goodberry_muffin goodberry_pie_slice "
             "holy_milkshake ice_venom_wine icebergcream ink_beer mozhao original_nectar paofu permafrost_popsicle "
             "pumpkin_juice red_velvet_cake_slice snowy_tart thunder_cotton_candy tiramisu vex_ginger amethyst_tequila",
    "dish": "amethyst_burger bowl_of_dragon_skin_aspic bowl_of_glutton_hotchpotch bowl_of_pumpkin_soup "
            "bowl_of_saingezi_chicken butter_chicken butter_potato cinderous_hotpot dragon_pizza dragonskin_aspic_slice "
            "frosted_tamago_sushi icebergcream_sandwich lasagnowledge salmon_burger wine_beef_stew wine_rice",
}


def fit_farmers_spell(d):
    lv = LEVEL[3]
    rows = [w.row(FS, f"{FS}:*", "", "item", 3, f"Act 3 arcane kitchen, Cooking {lv}", "farmers_spell:alchemist_pot",
                  "cooking", lv, notes="Fallback. Keep (Ian): the arcane kitchen. Dishes from Iron's essences, "
                  f"vials and elixirs; some need a school's spells known. Nutrition in exile/foods/{FS}.json"),
            w.row(FS, "mechanic:farmers_spell_gluttony", "School of Gluttony", "mechanic", 3,
                  "Foodgeist spice (farmers_spell:gluttony_focus) at the scroll forge", "irons_spellbooks:scroll_forge",
                  "channeling", lv, change="retag", mech="datapack", notes="Keep (Ian): a school beside Iron's: "
                  "goodberry, wicked apple, frying pan, seal coat, brining ward, butcher's fury, altar bloom, "
                  "ubiquitous. Opens at Act 3 with the arcane pot; the Foodgeist (which drops the spice) is its mob")]
    for i in w.ids(d):
        p, name, kind = i.split(":")[1], w.name_of(d, FS, i), w.kind_of(d, i)
        if p in FS_CUT:
            rows.append(w.cut_row(FS, i, name, kind, *FS_CUT[p]))
        elif p in FS_HIDE:
            rows.append(w.row(FS, i, name, kind, 3, "Creative only", change="hide",
                              notes="internal, a spell projectile, a spawn egg or marked WIP"))
        elif p == "alchemist_pot":
            rows.append(w.row(FS, i, name, kind, 3, "Arcane ingots around a cooking pot; Cooking 15", "exile:kitchen",
                              "cooking", lv, notes="Keep. Verb: cooking with magic: the pot reads which schools you "
                              "know. The one magic pot; Farmer's Delight's pot stays the plain one"))
        elif p == "wheat_book":
            rows.append(w.row(FS, i, name, kind, 3, "Baked in the arcane pot", "farmers_spell:alchemist_pot",
                              "cooking", lv, notes="Keep: Gluttony's spellbook, baked from dough; a knife cuts it back "
                              "into dough and arcane essence. Its slots against the Tinkers tomes: check at #632"))
        elif p == "glutton_rune":
            rows.append(w.row(FS, i, name, kind, 3, "The arcane pot", "farmers_spell:alchemist_pot", "channeling", lv,
                              notes="the school's rune, as Iron's"))
        elif "ember" in p:
            rows.append(w.row(FS, i, name, kind, 4, "Cinder essence (fire, Act 4)", "exile:masonry_table",
                              "construction", LEVEL[4], notes="decor: the Cinderous Vault's stone"))
    n = w.write_rules(FS, outputs_=[f"{FS}:{p}" for p in FS_CUT])
    w.write_ledger("food", rows, {FS})
    items, out = set(d["items"]), {}
    for k, ids_ in FS_FOOD.items():
        for p in ids_.split():
            if f"{FS}:{p}" not in items:
                sys.exit(f"no item {FS}:{p} in the jar")
            out[f"{FS}:{p}"] = dict(af.KIND[k])
    path = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/foods", FS + ".json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, indent=1); f.write("\n")
    w.WRITTEN.append(os.path.relpath(path, ROOT))
    w.write_matrix("magic", FS, {"name": "Farmer's Spell 'n Spell Book", "subsystems": {"gluttony": w.sub(
        "The School of Gluttony and the arcane kitchen", "magic", 3,
        "A ninth school of food spells, and an arcane pot whose dishes take Iron's essences and the schools you know.",
        [w.take("irons_spellbooks:spells", "host", "the school, scrolls and casting"),
         w.take("farmersdelight:kitchen", "part", "the cooking pot, dough and sauces"),
         w.take("exile_core:skills", "gate", f"Cooking {lv}, Channeling")],
        leaf="meals and spells: its dishes are in the food table")}})
    return len(rows), n, len(out)


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[3].strip()); return 2
    idx = argv[argv.index("--index") + 1]
    w.WRITTEN.clear()
    out = {"aeroworks": fit_aeroworks(jar(idx, AW)), "streams": fit_streams(jar(idx, SR)),
           "cccbridge": fit_cccbridge(jar(idx, CB)), "agradditions": fit_agradditions(jar(idx, MAA)),
           "farmers_spell": fit_farmers_spell(jar(idx, FS))}
    __import__("refine_foods").refine_mods([FS], idx)  # kind rows are a seed; dishes read from recipes (#747)
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps(out), "report", os.path.relpath(REPORT, ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
