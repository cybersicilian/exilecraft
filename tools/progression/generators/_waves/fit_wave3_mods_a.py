#!/usr/bin/env python3
"""Fit the late-game holes mods (#451's accepted rows, wave 3 lane mods-a). Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave3_mods_a.py --index DIR --jars JARS [--only NS ...]

DIR is a content index holding these mods' jars (tools/progression/index_jars.py over them, beside the pack's index);
JARS is the folder of those jars (structure sets are read from them).
Writes each mod's recipe rules, replaced recipes, ledger rows (every row of the mod is replaced) and matrix entry, and
fit_wave3_mods_a.json beside this file (every file written, for staging by path). Helpers are fit_wave_1129d's.
The calls are in docs/progression/DESIGN-CALLS.md, "Mod verdicts, wave 3 mods-a".
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger is kept by hand now. A run on 30 Nov stopped midway after rewriting 4 files (151+/164- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger"), "generators/_waves/fit_wave3_mods_a.py")
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as W  # noqa: E402  (write, row, cut_row, write_ledger, write_matrix, write_rules, sub, take)
from fit_wave_1129d import row, cut_row, sub, take, LEVEL  # noqa: E402

REPORT = os.path.join(HERE, "fit_wave3_mods_a.json")
JARS = ""
FITS = {}


def fit(ns, stem):
    """Register a fitter for namespace ns, reading the index file whose name starts with stem."""
    def deco(fn):
        FITS[ns] = (stem, fn)
        return fn
    return deco


def jar_read(d, name):
    """A file from the mod's own jar (the index names it; --jars DIR says where the jars are)."""
    import zipfile
    return json.loads(zipfile.ZipFile(os.path.join(JARS, d["jar"])).read(name))

# ---------------------------------------------------------------- Schematic Energistics (storage, #866)

SE = "schematicenergistics"


@fit(SE, "schematicenergistics")
def fit_schematic_energistics(d, idx):
    gate = "AE2 interface and engineering processor (Act 7), Engineering 55 at the engineering bench"
    rows = [row(SE, f"{SE}:*", "Cannon Interface", "block", 8, gate, "exile:engineering_bench", "engineering",
                LEVEL[8], notes="Keep. Verb: the schematicannon prints from the ME network and autocrafts what is "
                "missing, gunpowder too. Act 8 by its skill level: AE2 opens at Act 7, mass printing a step after. "
                "The panel and block forms swap one for one")]
    rows.append(row(SE, f"{SE}:display_base", "", "item", 8, "Internal", change="hide",
                    notes="the terminal's screen model, no recipe"))
    W.write_ledger("storage", rows, {SE})
    W.write_matrix("storage", SE, {"name": "Schematic Energistics", "subsystems": {"cannon_interface": sub(
        "The Cannon Interface: the schematicannon fed by AE2", "build", 8,
        "The schematicannon draws its blocks from the ME network and autocrafts the ones it lacks: late building on "
        "the one copy tool (Create's schematics) and the one storage network, with no second builder.",
        [take("ae2:network", "part", "an ME interface and an engineering processor in its recipes"),
         take("create:kinetics", "part", "brass casing, cogwheels and andesite alloy"),
         take("create:schematics", "host", "it feeds a schematicannon placed beside it"),
         take("exile_core:skills", "gate", "Engineering 55 (Act 8)")],
        leaf="a sink: it spends the network's stock on builds")}})
    return len(rows)

# ---------------------------------------------------------------- Ars Creo (ars, #862)

AC = "ars_creo"


@fit(AC, "ars_creo")
def fit_ars_creo(d, idx):
    rows = [row(AC, "mechanic:ars_creo_contraptions", "Spell turrets, Source jars and braziers on contraptions",
                "mechanic", 3, "A spell turret (Act 3) mounted on a Create contraption", "", "arcana", LEVEL[3],
                notes="Keep. Verb: a moving contraption casts: a drill train's turret breaks or harvests as it goes, "
                "jars on board feed it, a brazier rides along. Its display sources show jar and turret state on "
                "Create display boards. Reachable with the first turret (Act 3); it adds no item to gate"),
            cut_row(AC, f"{AC}:starbuncle_wheel", "Starbuncle Wheel", "block", "create:water_wheel (Create kinetics: water wheels, "
                    "windmills, engines)", "rule 1: a second rotation source (a starbuncle running a wheel); "
                    "Create's own generators make rotation")]
    W.write_rules(AC, remove=[f"{AC}:starbuncle_wheel"], outputs_=[f"{AC}:starbuncle_wheel"])
    W.write_ledger("ars", rows, {AC})
    W.write_matrix("ars", AC, {"name": "Ars Creo", "subsystems": {"contraptions": sub(
        "Spells on contraptions: turrets, jars and braziers that ride", "magic", 3,
        "Ars' turrets, Source jars and ritual braziers keep working on a moving Create contraption, so a drill rig "
        "or a train casts its spells as it goes: magic rooted in Create's machines.",
        [take("ars_nouveau:glyphs", "host", "the turrets and the spells inscribed in them"),
         take("ars_nouveau:source", "power", "Source jars carried on the contraption"),
         take("create:contraptions", "host", "pistons, bearings, carts and trains that carry them")],
        leaf="spells cast in the world: a verb, not a resource")}})
    return len(rows)

# ---------------------------------------------------------------- Create Ars Nouveau (ars, #863)

CAN = "createarscompact"
CAN_CUT = {  # path: (replaced_by, why)
    **{f"source_mechanical_{m}": (f"create:mechanical_{m}", "rule 2: the same Create machine, faster on Source")
       for m in ("drill", "mixer", "press", "saw")},
    "brass_whisk": ("create:mechanical_mixer", "a part of the Source mixer only"),
    "source_tank": ("ars_nouveau:source_jar (its fluid face, the Resonance Bridge #384)",
                    "rule 1: a second Source vessel"),
}
# Its recipes that make another mod's item a second way (rule 1), and recipes for mods the pack lacks
CAN_OFF = [f"{CAN}:{e}_essence" for e in ("abjuration", "air", "conjuration", "earth", "fire", "manipulation", "water")] \
    + [f"{CAN}:{p}_pod" for p in ("bastion", "bombegranate", "frostaya", "mendosteen")] \
    + [f"{CAN}:source_gem_{s}" for s in ("amethyst_shard", "lapis_amethyst_block", "lapis_lazuli", "lapis_lazuli_block")] \
    + ["ars_technica:runic_spanner", "createages:magia_machine", "starbunclemania:fluid_jar",
       "starbunclemania:star_bucket", "starbunclemania:star_saddle"]
# Ars Nouveau recipes it replaces with brass (gold is the metal of inscription, material-roles.md): restored as Ars ships
ARS_RESTORE = ["arcane_core", "arcane_pedestal", "basic_spell_turret", "redstone_relay", "dominion_wand",
               "enchanters_mirror", "magelight_torch"]


@fit(CAN, "createarscompact")
def fit_create_ars_nouveau(d, idx):
    ars = W.load(idx, "ars_nouveau")
    rows = [row(CAN, f"{CAN}:*", "", "block", 7, "Source casing and sorcerer cage: brass and sourcestone",
                "exile:engineering_bench", "engineering", LEVEL[7], notes="Keep: the Sorcerer Blaze Burner and its "
                "parts. Casings and encased shafts are a casing look")]
    for i in W.ids(d):
        p, name, kind = i.split(":")[1], W.name_of(d, CAN, i), W.kind_of(d, i)
        if p in CAN_CUT:
            rows.append(cut_row(CAN, i, name, kind, *CAN_CUT[p]))
        elif p.endswith("_essence_crate"):
            rows.append(row(CAN, i, name, kind, 7, "No recipe", change="hide", notes="an essence storage block "
                            "the mod ships without a recipe"))
        elif p == "incomplete_source_engine":
            rows.append(row(CAN, i, name, kind, 7, "Sequenced assembly intermediate", change="hide"))
        elif p == "source_engine":
            rows.append(row(CAN, i, name, kind, 7, "Sequenced assembly on a precision mechanism: fire essence, "
                            "certus quartz (Act 7), a source tube", "create:sequenced_assembly", "engineering",
                            LEVEL[7], change="recipe", mech="datapack", notes="Used on a blaze burner or a sorcerer "
                            "cage, it makes the Sorcerer Blaze Burner. Certus (it stores Resonance charge) replaces "
                            "the source gem step: that holds the burner at Act 7"))
        elif p == "sorcerer_blaze_burner":
            rows.append(row(CAN, i, name, kind, 7, "A source engine used on a blaze burner or a sorcerer cage", "",
                            "engineering", LEVEL[7], notes="Keep. Verb: Source as Create heat. Source from nearby jars "
                            "heats basins and boilers (Heated); four source tubes raise it to Superheated. On the "
                            "heat ladder beside the blaze (tools/encyclopedia/src/materials.md)"))
    W.write_rules(CAN, remove=CAN_OFF + [f"{CAN}:{p}" for p in ("brass_whisk", "source_tank", "source_tank_from_jar")]
                  + [f"{CAN}:source_mechanical_{m}" for m in ("drill", "mixer", "press", "saw")],
                  outputs_=[f"{CAN}:{p}" for p in CAN_CUT])
    eng = json.loads(json.dumps(d["recipes"][f"{CAN}:source_engine"]))
    step = next(s for s in eng["sequence"] if {"tag": "c:gems/source"} in s["ingredients"])
    step["ingredients"][step["ingredients"].index({"tag": "c:gems/source"})] = {"tag": "c:gems/certus_quartz"}
    W.write(W.rpath(f"{CAN}:source_engine"), eng)
    for p in ARS_RESTORE:
        W.write(W.rpath(f"ars_nouveau:{p}"), ars["recipes"][f"ars_nouveau:{p}"])
    W.write_ledger("ars", rows, {CAN})
    W.write_matrix("ars", CAN, {"name": "Create Ars Nouveau", "subsystems": {"sorcerer_burner": sub(
        "The Sorcerer Blaze Burner: Source as Create heat", "power", 7,
        "A burner that burns Source from nearby jars instead of fuel: Heated, and Superheated with four source "
        "tubes, under basins and boilers. Magic's one way onto the heat ladder.",
        [take("ars_nouveau:source", "power", "Source drawn from jars and relays"),
         take("ars_nouveau:apparatus", "part", "the source tube is made at the enchanting apparatus"),
         take("create:processing", "part", "a precision mechanism and electron tube in the engine and tubes"),
         take("ae2:certus", "material", "certus quartz in the source engine (Act 7)"),
         take("exile_core:skills", "gate", "Engineering 46")])}})
    seam(os.path.join(W.MATRIX, "create-core.json"), '{"from": "createbiomass", "via": "material", "what": '
         '"bio-pellets as burner fuel"},', {"from": f"{CAN}:sorcerer_burner", "via": "power", "optional": True,
                                             "what": "from Act 7 Source heats a sorcerer burner (Create Ars Nouveau)"})
    return len(rows)


def seam(path, after, link):
    """Add one link to another family's subsystem, as text after an existing line, so its file keeps its layout."""
    text, line = open(path, encoding="utf-8").read(), json.dumps(link, ensure_ascii=False) + ","
    if line not in text:
        at = text.index(after) + len(after)
        indent = text[text.rindex("\n", 0, at) + 1:at - len(after)]
        text = text[:at] + "\n" + indent + line + text[at:]
        json.loads(text)
        open(path, "w", encoding="utf-8").write(text)
    W.WRITTEN.append(os.path.relpath(path, W.ROOT))

# ---------------------------------------------------------------- Not Enough Glyphs (ars, #864)

NEG = "not_enough_glyphs"
TIER = {27: (1, 3), 55: (2, 5), 160: (3, 8)}  # a glyph recipe's exp -> (tier, the act of that tier's book)
BOOK = {1: "novice", 2: "apprentice", 3: "archmage"}
NEG_CUT = {"glyph_plow": ("ars_nouveau:glyph_harvest and a Tinkers hoe", "rule 1: tilling is the hoe's (and "
                          "Harvest's) job"),
           "spell_binder": ("ars_nouveau spell books", "rule 1: a second spell book")}
# cut gear and emeralds in its glyph recipes (rules 6 and 8), as the ars family swapped Ars' own
NEG_SWAP = {"minecraft:emerald": {"item": "minecraft:item_frame"}, "minecraft:iron_helmet": {"item": "minecraft:armor_stand"},
            "minecraft:leather_chestplate": {"item": "minecraft:armor_stand"},
            "minecraft:iron_shovel": {"tag": "c:ingots/iron"}}


@fit(NEG, "not_enough_glyphs")
def fit_not_enough_glyphs(d, idx):
    """Every item it registers, in whatever namespace (it carries glyphs of retired addons under their own ids)."""
    rows, rewrites, off = [], 0, []
    by_output = {r["output"]["id"]: (rid, r) for rid, r in d["recipes"].items() if r.get("type") == "ars_nouveau:glyph"}
    for i in W.ids(d):
        ns, p = i.split(":")
        name = W.name_of(d, ns, i) or p.replace("glyph_", "").replace("_", " ").title()
        if ns == "ars_nouveau":
            continue  # its armour threads in Ars' namespace: the ars family's ars_nouveau:thread_* cut row covers them
        if p in NEG_CUT:
            rows.append(cut_row(NEG, i, name, "item", *NEG_CUT[p]))
        elif p.startswith("thread_"):
            icon = p.endswith("_icon")
            rows.append(row(NEG, i, name, "item", 0 if icon else "-", "Not obtainable: a model item" if icon else "Cut",
                            change="hide" if icon else "cut",
                            mech="datapack", rb="" if p.endswith("_icon") else "Tinkers armor and modifiers (gear family)",
                            notes="a thread icon" if p.endswith("_icon") else "armour perks for Ars' robes, cut as "
                            "Ars' own threads are"))
        elif i in by_output:
            rid, r = by_output[i]
            contingency = p.startswith("glyph_contingency_")
            tier, act = (3, 8) if contingency else TIER[r["exp"]]
            new = {**r, "exp": 0, "inputs": [NEG_SWAP.get(x.get("item"), x) for x in r["inputs"]]}
            if contingency:
                new["inputs"] = new["inputs"] + [{"item": "minecraft:dragon_breath"}]
            W.write(W.rpath(rid), new)
            rewrites += 1
            gate = f"Tier {'I' * tier} glyph ({BOOK[tier]} book, Act {act})"
            rows.append(row(NEG, i, f"Glyph: {name}", "item", act, gate + (": dragon's breath in its recipe, as "
                            "Linger and Wall" if contingency else ""), "ars_nouveau:scribes_table", "arcana",
                            LEVEL[act], change="gate", mech="datapack", notes="exp 0 (XP cost becomes a hook)" + (
                                "; " + ", ".join(f"{k.split(':')[1]} (cut) becomes {list(v.values())[0]}" for k, v in
                                                 NEG_SWAP.items() if {"item": k} in r["inputs"]) if any(
                                    {"item": k} in r["inputs"] for k in NEG_SWAP) else "") + (
                                "; a stored spell that fires when its condition happens, gated to the archmage book"
                                if contingency else "")))
    for rid, r in d["recipes"].items():
        out = (r.get("result") or r.get("output") or {}).get("id", "")
        if out.split(":")[-1].startswith("thread_") or out in (f"{NEG}:{p}" for p in NEG_CUT):
            off.append(rid)
    W.write_rules(NEG, remove=off, outputs_=[f"{NEG}:{p}" for p in NEG_CUT])
    W.write_ledger("ars", rows, {NEG})
    W.write_matrix("ars", NEG, {"name": "Not Enough Glyphs", "subsystems": {"glyphs": sub(
        "More glyphs for the same books: filters, propagators, Trail, Feed, Ride, contingencies", "magic", 3,
        "Glyphs scribed into Ars' own books by tier: target filters and propagators from Act 3, the Plane and "
        "Trail forms later, and at Act 8 contingencies, a stored spell that fires on its own when its condition "
        "happens (a fall, low health, fire, death).",
        [take("ars_nouveau:glyphs", "host", "scribed at the scribe's table into the novice, apprentice and archmage "
              "books"),
         take("ars_nouveau:source", "part", "essences in every glyph recipe"),
         take("minecraft:end", "drop", "dragon's breath gates the contingencies to Act 8")],
        leaf="spells the player casts: a verb, not a resource")}})
    return len(rows), rewrites

# ---------------------------------------------------------------- Ars Additions (ars, #865)

AA = "ars_additions"
TRAVEL = ("the travel rule (#29): roads, rails and flight", "no teleport or recall (#29)")
REMOTE = ("ae2 wireless terminals (ae2wtlib)", "AE2 owns remote access to storage")
CODEX = ("Ars' scribe's table", "codex pages are loot from its cut structures")
AA_CUT = {  # exact path, or a suffix starting with "_": (replaced_by, why)
    "glyph_mark": TRAVEL, "glyph_recall": TRAVEL, "unstable_reliquary": TRAVEL, "exploration_warp_scroll": TRAVEL,
    "nexus_warp_scroll": TRAVEL, "warp_nexus": TRAVEL, "warp_index": REMOTE, "stabilized_warp_index": REMOTE,
    "ritual_chunk_loading": ("exile_commons:outpost_deed (chunk keeping)", "the pack's one chunk loader is paid upkeep"),
    "ritual_locate_structure": ("exile:survey_desk maps", "Exploration's maps find places"),
    "wayfinder": ("exile:survey_desk maps", "a structure compass; Exploration's maps find places"),
    "xp_jar": ("Resonance (Liquid Resonance)", "rule 8: no vanilla XP"),
    "handy_haversack": ("sophisticatedbackpacks", "rule 1: a second bag"),
    "source_spawner": ("the world's own spawning", "rule 5: a mob spawner in a box"),
    "advanced_dominion_wand": ("ars_nouveau:dominion_wand", "rule 2: the wand with more links at once"),
    "memory_crystal": ("ars_nouveau:dominion_wand", "copies block settings: a convenience, not one of the three"),
    "imbued_spell_parchment": ("Ars spell books and Iron's scrolls", "free casts from a parchment beside the books"),
    "thread_reach": ("Tinkers armor and modifiers (gear family)", "Ars' armour threads are cut"),
    "codex_entry": CODEX, "ancient_codex_entry": CODEX, "lost_codex_entry": CODEX,
    "_charm": ("the accessory pool (docs/accessories.md)", "rule 1: a second accessory line of flat buffs"),
}
AA_DECOR = ("ars_nouveau sourcestone and archwood sets; mcwlights lamps; supplementaries chains",
            "decor beside Ars' own sourcestone set and the pack's lamp and chain mods: not one of the three pieces")
AA_KEEP_RECIPES = [f"{AA}:apparatus/ender_source_jar", f"{AA}:glyph_retaliate"]
# reshaped elsewhere, so not kept: the replacement is exile_core:dedupe/<ns>/<path> (#2231, duplicates.json)
AA_DEDUPED = {f"{AA}:crafting/buttons/polished_sourcestone_button"}
# the shapes Ars' sourcestone family lacks (rule 3); cracked ones are Immersive Weathering's job
AA_FAMILY = {f"{AA}:{s}sourcestone_{shape}" for s in ("", "polished_") for shape in ("wall", "button", "door",
                                                                                      "trapdoor")}


def aa_cut(p):
    return AA_CUT.get(p) or next((v for k, v in AA_CUT.items() if k.startswith("_") and p.endswith(k)), AA_DECOR)


@fit(AA, "ars_additions")
def fit_ars_additions(d, idx):
    rows = [
        row(AA, f"{AA}:ender_source_jar", "Ender Source Jar", "block", 8, "Apparatus: a Source jar, ender pearls and "
            "popped chorus fruit (the End)", "ars_nouveau:enchanting_apparatus", "arcana", LEVEL[8], notes="Keep. "
            "Verb: one Source pool reachable from every Ender jar, so a base's Resonance travels with you (Source, "
            "not items: AE2 keeps remote storage)"),
        row(AA, f"{AA}:glyph_retaliate", "Glyph: Retaliate", "item", 8, "Tier III glyph (archmage book, Act 8)",
            "ars_nouveau:scribes_table", "arcana", LEVEL[8], change="recipe", mech="datapack", notes="Keep. Verb: "
            "the spell lands on whoever last hurt you. exp 0 (XP cost becomes a hook); the netherite sword (cut "
            "gear) becomes a netherite ingot"),
        row(AA, f"{AA}:enchanting_wixie_cauldron", "Wixie's Enchanting Apparatus", "block", 4, "A wixie charm used "
            "on an enchanting apparatus while sneaking", "", "arcana", LEVEL[4], notes="Keep. Verb: a wixie crafts "
            "apparatus recipes on a signal, from linked storage: the apparatus automated. Made in the world, so it "
            "comes with the apparatus and wixies (Act 4), not at Act 8"),
        row(AA, f"structure:{AA}:*", "Arcane library, nexus tower, ruined warp portals", "structure", "-", "Cut",
            change="cut", mech="datapack", rb="Ars' own world and the pack's structures",
            notes="Their structure sets are at frequency 0: they hold the warp and codex loot the cuts remove"),
    ]
    kept = {r["item"] for r in rows}
    for i in W.ids(d):
        p, name, kind = i.split(":")[1], W.name_of(d, AA, i), W.kind_of(d, i)
        if i in kept:
            continue
        if i in AA_FAMILY:
            rows.append(row(AA, i, name, kind, 3, "Sourcestone or smooth sourcestone in the grid",
                            "exile:masonry_table", "construction", LEVEL[3], notes="Keep: the wall, button, door and "
                            "trapdoor Ars' sourcestone family lacks (rule 3)"))
        elif p.startswith(("handy_haversack_", "wayfinder/")):
            rows.append(row(AA, i, name, kind, 0, "Not obtainable: a model item", change="hide",
                            notes="a model state of a cut item"))
        else:
            rows.append(cut_row(AA, i, name, kind, *aa_cut(p)))
    ret = json.loads(json.dumps(d["recipes"][f"{AA}:glyph_retaliate"]))
    ret["exp"] = 0
    ret["inputs"] = [{"tag": "c:ingots/netherite"} if x.get("item") == "minecraft:netherite_sword" else x
                     for x in ret["inputs"]]
    W.write(W.rpath(f"{AA}:glyph_retaliate"), ret)
    cut = sorted(r["item"] for r in rows if r["change"] == "cut" and not r["item"].startswith("structure:"))
    W.write(os.path.join(W.DP, "exile_core/exile/recipe_rules", AA + ".json"),
            {"remove": [f"{AA}:*"], "remove_outputs": cut, "keep": AA_KEEP_RECIPES + sorted(
                rid for rid, r in d["recipes"].items()
                if (r.get("result") or {}).get("id") in AA_FAMILY and rid not in AA_DEDUPED)})
    for s in ("arcane_library", "nexus_tower", "ruined_portal"):
        base = jar_read(d, f"data/{AA}/worldgen/structure_set/{s}.json")
        base.pop("neoforge:conditions", None)
        base["placement"]["frequency"] = 0.0
        W.write(os.path.join(W.DP, AA, "worldgen/structure_set", s + ".json"),
                {"_comment": "Ars Additions' structures are cut (#865, DESIGN-CALLS 'Mod verdicts, wave 3 mods-a'); "
                 "frequency 0 keeps the set valid.", **base})
    W.write_ledger("ars", rows, {AA})
    W.write_matrix("ars", AA, {"name": "Ars Additions", "subsystems": {
        "ender_jar": sub("The Ender Source Jar: one Source pool everywhere", "magic", 8,
                         "Every Ender Source Jar opens onto one shared pool, so Source stored at the base is spent "
                         "anywhere: Ars' Act 8 vessel.",
                         [take("ars_nouveau:source", "part", "a Source jar is its base"),
                          take("minecraft:end", "material", "ender pearls and popped chorus fruit")],
                         leaf="a vessel the player draws on: Source, not items"),
        "retaliate": sub("Retaliate: a spell aimed at your attacker", "magic", 8,
                         "A tier III glyph that sends the spell to whatever last hurt you.",
                         [take("ars_nouveau:glyphs", "host", "scribed into the archmage book")],
                         leaf="a spell the player casts"),
        "wixie_apparatus": sub("Wixie's Enchanting Apparatus: the apparatus automated", "magic", 4,
                               "A wixie charm turns an enchanting apparatus into one that crafts its recipes on a "
                               "signal from linked storage.",
                               [take("ars_nouveau:apparatus", "host", "the apparatus it automates"),
                                take("ars_nouveau:workers", "host", "the wixie charm")],
                               leaf="automation of an existing station: it makes nothing new")}})
    return len(rows)

# ---------------------------------------------------------------- MES, Moog's End Structures (bosses, #867)

MES = "mes"
END_OUTER = ["minecraft:end_highlands", "minecraft:end_midlands", "minecraft:end_barrens", "minecraft:small_end_islands",
             {"id": "#c:is_outer_end_island", "required": False}]


@fit(MES, "MoogsEndStructures")
def fit_mes(d, idx):
    sets = sorted(w.split(":", 1)[1].split("/", 1)[1] for w in d.get("worldgen", []) if "structure_set/" in w)
    rows = [row(MES, f"structure:{MES}:*", f"Moog's End Structures ({len(sets)} sets)", "structure", 8,
                "The outer End (Act 8), on Nullscape's islands", change="worldgen", mech="datapack",
                notes="Keep. Verb: something to find on the outer islands: the Phantom Citadel, Ender Spire, crashed "
                "mega ships, Manuscript Shrine, Astral Meteorite and the rest, vanilla blocks and mobs only. Its "
                "biome tag mes:has_structure/end_biomes is narrowed to the outer End's biomes, so nothing lands on "
                "the dragon's island. Placement on Nullscape's terrain is checked in the playtest (#672)"),
            row(MES, f"loot:{MES}:*", "Its chests, barrels and suspicious sand", "loot", 8, "In its structures",
                change="loot", mech="datapack", notes="Rebuilt for the End's act by structure_loot.py (mes:* in the "
                "End place): no gear, emeralds to coins, Act 8 coin pools. Lootr makes each chest per player")]
    W.write(os.path.join(W.DP, MES, "tags/worldgen/biome/has_structure/end_biomes.json"),
            {"replace": True, "values": END_OUTER})
    W.write_ledger("bosses", rows, {MES})
    W.write_matrix("bosses", MES, {"name": "MES - Moog's End Structures", "subsystems": {"end_structures": sub(
        "End structures: citadels, spires, crashed ships, shrines", "explore", 8,
        "Twenty-odd vanilla-block structures on the outer End islands, each with Act 8 loot: the reason to travel "
        "the End after the dragon.",
        [take("nullscape:outer_end", "place", "the outer islands they stand on"),
         take("lootr:per_player_loot", "host", "every chest is per player")],
        leaf="places to find: their loot is the act's own")}})
    return len(rows)

# ---------------------------------------------------------------- Wither: Reincarnated (bosses, #869)

WR = "witherreincarnated"


@fit(WR, "witherreincarnated")
def fit_wither_reincarnated(d, idx):
    rows = [row(WR, f"mechanic:{WR}_fight", "The Wither, reworked", "boss", 7, "Summoned at the Nether fortress altar "
                "(Act 7, Frontier's arena)", change="keep", notes="Try. Verb: the Act 7 rung's fight made worth the "
                "rung: a first phase that wrecks terrain, a laser, a charge a shield stuns, skulls you knock back, "
                "nearby undead possessed. Its defaults stay (600 health, no fire through mob griefing). Drops are "
                "the Wither's own: the Nether Star (Act 7: starsteel, the beacon, the AE2 controller); the vanilla "
                "entity table stays empty. The first phase against the arena and land claims is a playtest check "
                "(#672)")]
    W.write_ledger("bosses", rows, {WR})
    W.write_matrix("bosses", WR, {"name": "Wither: Reincarnated", "subsystems": {"wither_fight": sub(
        "The Wither's fight, reworked", "fight", 7,
        "Turns the Act 7 boss into a fight of phases: terrain-wrecking, a laser, a shield-stunned charge, deflectable "
        "skulls and possessed undead, in Frontier's altar arena.",
        [take("minecraft:bosses", "host", "the vanilla Wither it reworks, and its Nether Star"),
         take("exile_frontier:bosses", "place", "the fortress altar arena and its summon")],
        leaf="a fight: the Nether Star it drops reaches Act 7 through minecraft:bosses")}})
    return len(rows)

# ---------------------------------------------------------------- DnT Ancient City Overhaul (bosses, #870)

ACO = "mr_dungeons_andtavernsancientcityoverhaul"  # its mod id; its files are minecraft: and nova_structures: ones


@fit(ACO, "dungeons-and-taverns-ancient-city-overhaul")
def fit_ancient_city_overhaul(d, idx):
    rows = [row(ACO, "mechanic:dnt_ancient_city_overhaul", "The ancient city, overhauled", "structure", 6,
                "The deep dark, as vanilla's ancient city (Act 6, the Warden's arena)", change="worldgen",
                mech="datapack", notes="Try. Verb: the Warden's city becomes a place to explore: houses, alarm "
                "towers, archaeology rubble, a bigger centre. It replaces minecraft:ancient_city's structure, set and "
                "pools. Its three city centres keep reinforced deepslate in their palettes (the Otherside portal "
                "frame, Deeper and Darker); the frame's shape is a playtest check (#672)"),
            row(ACO, "loot:nova_structures:*ancient_city*", "Its city chests, ice boxes, pots and rubble", "loot", 6,
                "In the city", change="loot", mech="datapack", notes="Rebuilt by structure_loot.py at Act 6 by ring, "
                "as vanilla's ancient city chests: its iron and diamond gear is gone (rule 6), emeralds are coins. "
                "Also minecraft:chests/ancient_city_center and minecraft:archaelogy/ancient_city. Its copies of "
                "Dungeons and Taverns' illager mansion tables are the ones the pack already rebuilds")]
    W.write_ledger("bosses", rows, {ACO})
    W.write_matrix("bosses", ACO, {"name": "DnT Ancient City Overhaul", "subsystems": {"ancient_city": sub(
        "The ancient city, overhauled", "explore", 6,
        "Vanilla's ancient city rebuilt bigger, with houses, alarm towers and archaeology rubble: Act 6's place to "
        "explore around the Warden and the Otherside's portal.",
        [take("minecraft:structures", "host", "it replaces the vanilla ancient city's pieces"),
         take("deeperdarker:otherside", "place", "the portal frame in its centre opens the Otherside"),
         take("lootr:per_player_loot", "host", "every chest is per player")],
        leaf="a place to find: its loot is the act's own")}})
    return len(rows)

# ---------------------------------------------------------------- Better Fishtanks (fishing, #873)

BFT = "betterfishtanks"
TIDE_AQUATIC = "mods/tide/src/generated-1.21.1/resources/data/minecraft/tags/entity_type/aquatic.json"
BFT_BIG = ("shark", "whale", "manta_ray", "darkness_eater", "abyss_angler", "judgment_fish", "vengeance")
# The pack's small water critters that live on (kept or hooked in their ledgers), beside Tide's fish
BFT_CRITTERS = [
    "crittersandcompanions:koi_fish", "crittersandcompanions:dumbo_octopus", "alexscaves:lanternfish",
    "alexscaves:tripodfish", "alexscaves:sweetish_fish", "alexsmobs:blobfish", "alexsmobs:catfish",
    "alexsmobs:comb_jelly", "alexsmobs:devils_hole_pupfish", "alexsmobs:flying_fish", "alexsmobs:lobster",
    "alexsmobs:mantis_shrimp", "alexsmobs:mimic_octopus", "naturalist:bass", "naturalist:jellyfish",
    "naturalist:piranha", "naturalist:ray", "naturalist:starfish", "spawn:bluefish", "spawn:clam", "spawn:octopus",
    "spawn:pilot_fish", "spawn:spider_crab", "species:deepfish", "quark:crab", "friendsandfoes:crab",
    "undergarden:gwibling"]


def bft_catchable():
    tide = json.load(open(os.path.join(W.ROOT, TIDE_AQUATIC)))["values"]
    fish = [e for e in tide if isinstance(e, str) and not any(b in e for b in BFT_BIG)]
    return fish + BFT_CRITTERS


@fit(BFT, "betterfishtanks")
def fit_better_fishtanks(d, idx):
    lvl = LEVEL[4]
    tank = "Glass panes and an iron ingot at the workbench, Fishing %d" % lvl
    rows = []
    for i in W.ids(d):
        p, name, kind = i.split(":")[1], W.name_of(d, BFT, i), W.kind_of(d, i)
        if p == "fish_tank_block":
            rows.append(row(BFT, i, name, kind, 4, tank, "exile:workbench", "fishing", lvl, change="gate",
                            mech="datapack", notes="Keep. Verb: keep live fish: water or lava, fish breed when fed and "
                            "lay eggs. The jar's next size (Supplementaries' jar holds one critter as a display)"))
        elif p == "aquarist_table":
            rows.append(row(BFT, i, name, kind, 4, "Planks, sticks and a crafting table at the carpentry bench, "
                            "Fishing %d" % lvl, "exile:carpentry_bench", "fishing", lvl, change="gate", mech="datapack",
                            notes="Makes tank decor and fish food, and opens fish eggs. Its aquarist villager is a "
                            "Commons fisher (exile_commons workplaces)"))
        elif p.startswith("fish_bag"):
            rows.append(row(BFT, i, name, kind, 4, "String and dried kelp at the workbench, Fishing %d" % lvl,
                            "exile:workbench", "fishing", lvl, change="gate", mech="datapack",
                            notes="Carries a live fish or water critter to a tank (betterfishtanks:catchable_fish "
                            "takes Tide's fish and the pack's water critters)"))
        elif p in ("icon", "translucent_lava_block", "deco_cave_block"):
            rows.append(row(BFT, i, name, kind, 0, "Not obtainable: a model block (tab icon, a tank's lava, a decor "
                            "base)", change="hide", mech="datapack"))
        elif p.endswith("_container_block"):
            rows.append(row(BFT, i, name, kind, 4, "Its container, placed", notes="Fish food on a shelf"))
        elif p == "random_fish_bag":
            rows.append(row(BFT, i, name, kind, 0, "Not obtainable: the aquarist's trade, and aquarists are Commons "
                            "fishers", change="hide", mech="datapack", notes="rule 8: no emerald trades"))
        elif "emerald" in p:
            rows.append(cut_row(BFT, i, name, kind, "the diamond, lapis, redstone and amethyst caves",
                                "Emerald blocks are not in the pack (rule 8)"))
        elif p.endswith("_fish_egg"):
            rows.append(row(BFT, i, name, kind, 4, "Laid by fed fish in a tank", notes="Opened at the aquarist table "
                            "for sea things (betterfishtanks-common.toml [eggLoot]: no diamonds, emeralds, books or "
                            "hearts of the sea)", change="config", mech="config"))
        elif p in ("raw_minishrimp", "cooked_minishrimp"):
            rows.append(row(BFT, i, name, kind, 0, "A Tide catch in any overworld water (Tide makes fish data for it "
                            "from the vanilla fish table it joins)" if p.startswith("raw") else "Raw mini shrimp, "
                            "cooked", "", "fishing" if p.startswith("raw") else "", 1 if p.startswith("raw") else "",
                            notes="Fish food; c:shrimp"))
        elif p in ("pellet_mix", "glass_container", "guide_book") or p.endswith("_container"):
            rows.append(row(BFT, i, name, kind, 4, "Its own recipe (wheat and fish, glass and a slab, or kelp, "
                            "flakes, pellets and shrimp in a glass container)", notes="Fish food and its manual; "
                            "useful only beside a tank"))
        else:
            rows.append(row(BFT, i, name, kind, 4, "At the aquarist table", notes="Tank decor"))
    rows.append(row(BFT, "structure:betterfishtanks:aquarist_house_plains", "Aquarist house", "structure", 0,
                    "Plains villages", change="keep", notes="Its table and tanks are the find; its aquarist is a "
                    "Commons fisher"))
    rows.append(row("mint_lib", "mint_lib:template_spawn_egg", "Template Spawn Egg", "item", 0,
                    "Not obtainable: a library's template", change="hide", mech="datapack",
                    notes="MINT Lib is Better Fishtanks' library"))
    W.write_ledger("fishing", rows, {BFT, "mint_lib"})
    W.write(os.path.join(W.DP, "betterfishtanks/tags/entity_type/catchable_fish.json"), {
        "_comment": "Generated by fit_wave3_mods_a.py (#873): Tide's fish (not its sharks or bosses) and the pack's "
        "small water critters go in a tank.",
        "replace": False, "values": [{"id": e, "required": False} for e in bft_catchable()]})
    W.write_matrix("fishing", BFT, {"name": "Better Fishtanks", "subsystems": {"tanks": sub(
        "Fish tanks", "settle", 4,
        "A living tank: water or lava, decor, and fish that breed when fed and lay eggs to open for sea things. "
        "The terrarium's next size after the jar.",
        [take("tide:fishing", "host", "Tide's fish live in a tank; mini shrimp become a Tide catch"),
         take("alexsmobs:creatures", "host", "small sea creatures go in a tank"),
         take("naturalist:animals", "host", "small sea creatures go in a tank"),
         take("crittersandcompanions:animals", "host", "koi and the dumbo octopus"),
         take("exile_core:skills", "gate", "Fishing %d" % lvl),
         take("exile_core:stations", "gate", "the workbench and the carpentry bench")],
        leaf="a display: it shows the fish it keeps")}})
    return len(rows)

# ---------------------------------------------------------------- Immersive Engineering (immersive-engineering, #796)

IE = "immersiveengineering"
IE_FAM = "immersive-engineering"
# A material's act (README acts table); constantan has no role once the thermoelectric generator is cut
IE_METAL = {"copper": 0, "iron": 1, "gold": 1, "lead": 2, "silver": 2, "electrum": 2, "steel": 4, "netherite": 5,
            "nickel": 7, "uranium": 8, "aluminum": 9, "coke": 1, "saltpeter": 1, "sulfur": 1}
IE_KIND = {"ingot": "ingots", "nugget": "nuggets", "dust": "dusts", "plate": "plates", "raw": "raw_materials",
           "storage": "storage_blocks", "stick": "rods", "wire": "wires", "raw_block": "storage_blocks/raw"}
MB, CB, EB, WB = "exile:masonry_table", "exile:carpentry_bench", "exile:engineering_bench", "exile:workbench"
RM = "createaddition:rolling_mill"
# (regex, act, station, skill, note); first match wins. Acts from DESIGN-CALLS § Immersive Engineering
IE_KEEP = [
    # rods and wires come off the rolling mill, the one machine that rolls them (create-power ledger; #797 dedup)
    (r"stick_aluminum$", 9, RM, "engineering", "Rolled from aluminium on the rolling mill (#797); HV wire's part, so "
     "aluminium's act (Act 9)"),
    (r"wire_steel$", 4, RM, "engineering", "Rolled from a steel plate on the rolling mill (#797); the MV coil's and "
     "electronic component's part, and the lute's strings (#c:wires/steel, #858)"),
    (r"(hammer|wirecutter|voltmeter|screwdriver)$", 3, WB, "engineering", "IE's tools: form the kept multiblocks, "
     "cut and read wire (not gear, rule 6)"),
    (r"(wirecoil_copper(_ins)?|connector_lv(_relay)?|breaker_switch)$", 3, EB, "engineering",
     "LV overhead wire between buildings: IE's coils are the one overhead wire (call 4a)"),
    (r"(wirecoil_electrum(_ins)?|connector_mv(_relay)?|transformer|post_transformer|current_transformer|"
     r"feedthrough)$", 4, EB, "engineering", "MV wire, its transformer, meter and wall feedthrough (call 4a)"),
    (r"(wirecoil_steel|connector_hv(_relay)?|transformer_hv|coil_hv)$", 9, EB, "engineering",
     "HV wire: aluminum connectors and coils, so aluminum's act (Act 9)"),
    (r"coil_lv$", 3, EB, "engineering", "A spool block of LV wire (a transformer part); steel wire"),
    (r"(coil_mv|component_electronic)$", 4, EB, "engineering", "A spool block of MV wire and the electronic component, the transformers' parts (component: a plain recipe, the blueprint workbench is cut)"),
    (r"(treated_wood_\w+|slab_treated_wood_\w+|stairs_treated_wood_\w+|stick_treated|treated_\w+)$", 3, CB,
     "construction", "Treated wood, one verb: weatherproof wood, the posts and poles wires hang on. Creosote from "
     "TFMG's coke oven (Act 1) or IE's (Act 4)"),
    (r"(coke_oven|cokebrick|slab_cokebrick|creosote_bucket|creosote_fluid_block)$", 4, MB, "construction",
     "IE's coke oven at Act 4: the larger oven over TFMG's coal-to-coke recipe (call 1c)"),
    (r"(blast_furnace|blastbrick|slab_blastbrick|slag)$", 4, MB, "construction",
     "The blast furnace: the one steel recipe at Act 4, iron and coke in a brick multiblock (call 2a)"),
    (r"(advanced_blast_furnace|blastbrick_reinforced|slab_blastbrick_reinforced|blastfurnace_preheater)$", 5, MB,
     "construction", "The improved blast furnace: the same steel, faster, with powered preheaters"),
    (r"(slag_brick|slag_glass|slag_gravel|(slab|stairs|wall)_slag_brick)$", 4, MB, "construction",
     "Slag's looks: the blast furnace's by-product as building blocks"),
    (r"(excavator|bucket_wheel|sample_drill|coresample|survey_tools|light_engineering|heavy_engineering|"
     r"rs_engineering|radiator|component_iron|component_steel|(slab_|stairs_)?steel_scaffolding_\w+)$", 6, EB,
     "engineering", "Core samples and the excavator: the one vein system, finite veins (call 3); its parts"),
    (r"(steel_\w+|(slab_|stairs_)?alu_\w+|metal_ladder_\w+|aluminum_\w*sign|reinforced_window)$", None, MB, "construction",
     "IE's own metal pieces no other mod makes (posts, wallmounts, slopes, windows, gates, signs) and the "
     "aluminium set (Act 9); its other steel pieces are looks of Alloyed's (DESIGN-CALLS IE call 5, #996)"),
    (r"((slab_)?sheetmetal_\w+)$", None, MB, "construction", "Each metal's sheet cladding; the painted ones are looks of the iron one "
     "(DESIGN-CALLS IE call 5, #996)"),
    (r"((slab_|stairs_|wall_)?concrete(?!_bucket|_fluid_block)\w*)$", 4, MB, "construction",
     "Leaded concrete shields radiation (#938); sheets and quarters are shapes no other "
     "concrete has; the rest are looks of TFMG's (DESIGN-CALLS IE call 5, #996)"),
    (r"((slab_|stairs_|wall_)?clinker_brick\w*|(slab_)?insulating_glass)$", 1, MB, "construction", "Brick and glass looks"),
    (r"warning_sign_\w+$", 3, WB, "construction", "Warning signs (decor)"),
]
IE_HIDE = r"(fake_icon_\w+|ie_item_base|basic_engineering|resonanz_engineering|robot_wolf|fake_light|capacitor_creative|\w+_spawn_egg|manual|potted_hemp)$"
IE_CUT = [  # (regex, replaced_by, why)
    (r"(dynamo|thermoelectric_generator|generator|diesel_generator|windmill\w*|watermill|waterwheel_segment|"
     r"lightning_rod)$", "CA alternator, Create's sails and wheels, Diesel's engines", "Rule 1: power has owners"),
    (r"(crusher|arc_furnace|alloy_smelter|(slab_)?alloybrick|metal_press|assembler|auto_workbench|bottling_machine|"
     r"mixer|sawmill|sawblade|sawdust|fiberboard|dust_wood|grit_sand|squeezer|fermenter|refinery|cloche|"
     r"furnace_heater|graphite_electrode|\w+_hop_graphite|(plate_)?duroplast|mold_\w+)$",
     "Create's crushing, press, crafter, spout, mixer and saw; Oritech from Act 7; Diesel's oils",
     "Rule 1: processing has owners (design call 10: every tier starts from raw ore)"),
    (r"(silo|tank|fluid_\w+|pipe_valve|conveyor_\w+|chute_\w+|sorter|item_batcher|turntable|crate|reinforced_crate|"
     r"wooden_barrel|metal_barrel|minecart_\w+|shelf|toolbox(_block)?|jerrycan|craftingtable|workbench|blueprint\w*|"
     r"circuit_\w+|logic_\w+|electron_tube|component_electronic_adv|strip_curtain)$",
     "Create vaults, tanks, pipes, belts and funnels; Sophisticated Backpacks", "Rule 1: logistics and storage"),
    (r"(revolver|railgun|chemthrower|drill|drillhead_\w+|buzzsaw|grindingdisk|rockcutter|skyhook|\w+_steel|"
     r"armor_\w+|faraday_suit_\w+|shield|turret_\w+|bullet_\w+|gunpart_\w+|speedloader|empty_casing|empty_shell|"
     r"toolupgrade_\w+|powerpack|maneuver_gear|glider|earmuffs|maintenance_kit|charging_station|razor_wire|"
     r"tesla_coil|shader\w*|bannerpattern_\w+|gunpowder_barrel|wooden_grip)$",
     "Tinkers, the guns family, Big Cannons", "Rule 6: no vanilla-style gear; its shaders and patterns go with it"),
    (r"(hemp\w*|(slab_|stairs_|wall_)?hempcrete\w*|seed|ersatz_leather|cushion|fertilizer)$",
     "Farmer's Delight rope and canvas", "Rule 1: hemp's jobs have owners"),
    (r"(\w+_bucket|\w+_fluid_block)$", "Diesel Generators' oils and ethanol, Biomass", "Rule 1: its fluids go with "
     "the cut refinery, fermenter and squeezer"),
    (r"(capacitor_\w+|connector_(redstone|bundled|probe|structural)|wirecoil_(redstone|structure_\w+)|"
     r"redstone_\w+|machine_interface|radio_tower|chunk_loader|siren|electromagnet|balloon|lantern|cagelamp|"
     r"electric_lantern|floodlight|fluorescent_tube|light_bulb|(slab_)?coke|wire_lead|hatch)$",
     "CA's accumulator, Create's redstone links, the pack's lights and ropes", "Rule 1: an owner exists"),
]


def ie_material(p):
    """An elemental item: merged into the pack's one item of it, or cut (constantan; ores are not placed)."""
    import re
    m = re.fullmatch(r"(deepslate_ore|ore|raw_block|raw|ingot|nugget|dust|plate|storage|slab_storage|stick|wire)_"
                     r"(\w+)", p) or re.fullmatch(r"(coal)_(coke)", p)
    if not m or m.group(2) not in IE_METAL and m.group(2) != "constantan":
        return None
    kind, metal = m.groups()
    if metal == "constantan" or kind in ("ore", "deepslate_ore", "slab_storage"):
        why = "Constantan has no role once the thermoelectric generator is cut" if metal == "constantan" else \
            "IE ore placement off: ores come from exile-ores (#7)" if "ore" in kind else "A slab of a metal block"
        return "cut", why, "exile-ores' ores" if "ore" in kind else "the metal's block" if kind == "slab_storage" \
            else "none: no job needs it (rule 1)"
    if p in ("stick_aluminum", "wire_steel"):
        return None  # the pack's only one: kept with the wire
    tag = "#c:coal_coke" if kind == "coal" else "#c:dusts/coal_coke" if p == "dust_coke" else \
        f"#c:storage_blocks/raw_{metal}" if kind == "raw_block" else f"#c:{IE_KIND[kind]}/{metal}"
    return "merge", IE_METAL[metal], tag


def ie_recipes():
    """Kept pieces whose recipes took a cut item: same id, a pack input in its place (never leave a hole)."""
    r = os.path.join(W.DP, IE, "recipe")
    shaped = lambda pat, key, out, n=1: {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pat,
                                         "key": key, "result": {"id": f"{IE}:{out}", "count": n}}
    W.write(os.path.join(r, "crafting/radiator.json"), {**shaped(  # copper plates for constantan's
        ["scs", "cwc", "scs"], {"s": {"tag": "c:sheetmetals/steel"}, "c": {"tag": "c:plates/copper"},
                                "w": {"item": "minecraft:water_bucket"}}, "radiator", 2),
        "_comment": "#796: copper plates stand in for constantan (cut)"})
    W.write(os.path.join(r, "crafting/blastfurnace_preheater.json"), {**shaped(
        ["sss", "scs", "sbs"], {"s": {"tag": "c:sheetmetals/iron"}, "c": {"item": f"{IE}:coil_lv"},
                                "b": {"tag": "c:bricks"}}, "blastfurnace_preheater"),
        "_comment": "#796: an LV coil heats it; the cut furnace heater and fluid pipe are gone"})
    W.write(os.path.join(r, "crafting/survey_tools.json"), {
        "type": "minecraft:crafting_shapeless", "category": "misc", "_comment": "#796: leather for the cut hemp fabric",
        "ingredients": [{"item": "minecraft:leather"}, {"item": f"{IE}:hammer"}, {"item": "minecraft:glass_bottle"},
                        {"item": "minecraft:writable_book"}], "result": {"id": f"{IE}:survey_tools", "count": 1}})
    W.write(os.path.join(r, "crafting/component_electronic.json"), {
        "type": "minecraft:crafting_shapeless", "category": "misc", "_comment": "#796: the blueprint's inputs, at "
        "the engineering bench (the engineer's workbench is cut)",
        "ingredients": [{"tag": "immersiveengineering:treated_wood_slab"}, {"tag": "c:gems/quartz"},
                        {"tag": "c:dusts/redstone"}, {"tag": "c:wires/electrum"}],
        "result": {"id": f"{IE}:component_electronic", "count": 1}})


def ie_looks():
    """IE ids looks.json names as members of a group (#996): gen_looks.py writes their rows, tags and recipe offs."""
    import re
    sys.path.insert(0, os.path.join(os.path.dirname(HERE), "decor"))
    import looks
    table = looks.load_table()
    pats = [re.compile(m.format(**sub)) for g in table["groups"] for sub in looks._subs(g, table)
            for m in g["members"] if m.lstrip("^").startswith(IE + ":")]
    return lambda i: any(p.match(i) for p in pats)


@fit(IE, "ImmersiveEngineering")
def fit_immersive_engineering(d, idx):
    import re
    rows = []
    is_look = ie_looks()
    for i in W.ids(d):
        p, name, kind = i.split(":")[1], W.name_of(d, IE, i), W.kind_of(d, i)
        if is_look(i):
            continue  # a look of a crafted piece: gen_looks.py owns its row (#996)
        mat = ie_material(p)
        if mat and mat[0] == "merge":
            rows.append(row(IE, i, name, kind, mat[1], "The pack's one item of it", change="merge", mech="datapack",
                            rb=mat[2], notes="One item per element (Almost Unified; materials family)"))
            continue
        if mat:
            rows.append(cut_row(IE, i, name, kind, mat[2], mat[1]))
            continue
        if re.fullmatch(IE_HIDE, p):
            rows.append(row(IE, i, name, kind, 0, "Not obtainable: an icon, a model or creative only",
                            change="hide", mech="datapack", rb="the Ledger" if p == "manual" else "",
                            notes="Rule 4: the Ledger is the manual" if p == "manual" else ""))
            continue
        keep = next((k for k in IE_KEEP if re.fullmatch(k[0], p)), None)
        if keep and "constantan" in p:
            rows.append(cut_row(IE, i, name, kind, "the other metals' sheet", "Constantan has no role once the thermoelectric generator is cut"))
            continue
        if keep:
            act = keep[1] if keep[1] is not None else next(
                (a for m, a in IE_METAL.items() if m in p or (m == "aluminum" and ("alu_" in p or p.endswith("_alu")))), 4)
            rows.append(row(IE, i, name, kind, act, f"At the {keep[2].split(':')[1].replace('_', ' ')}, "
                            f"{keep[3].capitalize()} {LEVEL[act]}", keep[2], keep[3], LEVEL[act], change="gate",
                            mech="datapack", notes=keep[4]))
            continue
        cut = next((c for c in IE_CUT if re.fullmatch(c[0], p)), None)
        if not cut:
            raise SystemExit(f"IE: no verdict for {i}")
        rows.append(cut_row(IE, i, name, kind, cut[1], cut[2]))
    rows += [row(IE, "mechanic:ie_mineral_veins", "Mineral veins", "mechanic", 6, "Found with core samples (Act 6)",
                 change="config", mech="config", notes="Finite veins: depletion on in immersiveengineering-server.toml "
                 "(#797)"),
             cut_row(IE, "mob:immersiveengineering:*", "Fusilier, Commando, Bulwark", "mob", "the pack's raiders",
                     "IE's gunner illagers go with its guns (rule 6); they never spawn: IE's raid upgrade needs "
                     "the advancement main/kill_illager and the progression pack switches it off (#997)")]
    path = os.path.join(W.ROOT, "docs/progression/ledger", IE_FAM + ".csv")
    if not os.path.exists(path):
        open(path, "w", encoding="utf-8").write(
            "mod,item,name,kind,act,gate,station,skill,level,change,mechanism,replaced_by,notes\n")
    W.write_ledger(IE_FAM, rows, {IE})
    st, sk = take("exile_core:stations", "gate", "the masonry table and the engineering bench"), \
        take("exile_core:skills", "gate", "Construction and Engineering")
    entry = {"name": "Immersive Engineering", "subsystems": {
        "wires": sub("Overhead wire", "power", 3, "Coils, connectors and transformers carry power between buildings "
                     "(LV Act 3, MV 4, HV 5) on treated-wood or steel posts; wires inside buildings stay Create's.",
                     [take("createaddition:power", "power", "the alternator's charge rides the wire"),
                      take("createaddition:rolling", "material", "copper and electrum wire from the rolling mill"),
                      st, sk], leaf="the grid between buildings"),
        "steelworks": sub("Coke oven and blast furnace", "make", 4, "Brick multiblocks: the coke oven makes coke and "
                          "creosote, the blast furnace makes the pack's one steel from iron and coke.",
                          [take("minecraft:terrain", "material", "bricks, nether bricks, sand and clay"), st, sk],
                          leaf="steel (#c:ingots/steel) and coke for every later act"),
        "excavation": sub("Core samples and the excavator", "make", 6, "A sample drill finds a mineral vein; the "
                          "excavator's bucket wheel mines it until it runs dry (finite veins).",
                          [take("createaddition:power", "power", "the excavator runs on charge"), st, sk],
                          leaf="raw ore for the processing chain")}}
    mpath = os.path.join(W.MATRIX, IE_FAM + ".json")
    W.write(mpath, {"family": IE_FAM, "mods": {IE: entry}})  # the family's only mod: the file is this generator's
    ie_recipes()
    return len(rows)

# ---------------------------------------------------------------- main


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip())
        return 2
    global JARS
    idx = argv[argv.index("--index") + 1]
    JARS = argv[argv.index("--jars") + 1] if "--jars" in argv else ""
    only = set(argv[argv.index("--only") + 1:]) if "--only" in argv else set(FITS)
    counts = {ns: fn(W.load(idx, stem), idx) for ns, (stem, fn) in FITS.items() if ns in only}
    json.dump({"written": sorted(set(W.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"ledger rows {counts}; report {os.path.relpath(REPORT, W.ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
