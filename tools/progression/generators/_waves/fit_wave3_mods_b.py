#!/usr/bin/env python3
"""Fit the small mods of #274 (wave 3 lane mods-b): Chalk, Fairy Lighting, Banner Flags, Fast Item Frames and
Mannequins. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave3_mods_b.py --index DIR [--only NS ...]

DIR is a content index holding these mods' jars (tools/progression/index_jars.py over them, beside the pack's index).
Writes each mod's recipe rules, replaced recipes and data overrides, ledger rows (every row of the mod is replaced)
and matrix entry, and fit_wave3_mods_b.json beside this file (every file written, for staging by path). Helpers are
fit_wave_1129d's. The calls are in docs/progression/DESIGN-CALLS.md, "Mod verdicts, wave 3 mods-b".
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as W  # noqa: E402  (write, row, write_ledger, write_matrix, write_rules, sub, take)
from fit_wave_1129d import row, sub, take  # noqa: E402

REPORT = os.path.join(HERE, "fit_wave3_mods_b.json")
STUMP = "exile_core:crafting_stump"
FITS = {}


def fit(ns, stem):
    """Register a fitter for namespace ns, reading the index file whose name starts with stem."""
    def deco(fn):
        FITS[ns] = (stem, fn)
        return fn
    return deco


def when_loaded(modid, obj):
    """obj with a mod_loaded condition, so a data file for another mod's namespace is inert without that mod."""
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}], **obj}

# ---------------------------------------------------------------- Chalk (decor, #877)

CH = "chalk"


@fit(CH, "chalk-neoforge")
def fit_chalk(d):
    rows = [row(CH, f"{CH}:chalk", "Chalk", "item", 0, "Calcite or the Wake's chalk stone, in the grid", STUMP,
                "construction", 1, change="recipe", mech="datapack",
                notes="Keep. Verb: marks and arrows on any block face, notes friends leave each other (idea 11). One "
                "stick, dyed by its component (any dye in the grid); glow ink or glowstone makes a mark glow. Its "
                "recipe takes the Wake's chalk stone as well as calcite"),
            row(CH, f"{CH}:chalk_box", "Chalk Box", "item", 0, "Paper and a slime ball, in the grid", STUMP,
                "construction", 1, notes="Keep: carries eight chalks and draws from them, glowing when fed glow ink. "
                "The Create cardboard recipe is off (rule 1: one recipe)"),
            row(CH, f"{CH}:chalk_box_glowing", "Glowing Chalk Box", "item", 0, "A chalk box fed glow ink",
                notes="Keep: the chalk box's glowing state (its own model id), not a craft"),
            row(CH, f"{CH}:mark", "Chalk mark", "block", 0, "Drawn with chalk", change="hide",
                notes="the placed mark (block entity), never an item"),
            row(CH, f"{CH}:*_chalk", "Coloured chalk (legacy)", "item", 0, "Uncraftable", change="hide",
                notes="Chalk 1.x's sixteen coloured sticks, kept so old worlds load; Chalk 2 dyes the one stick"),
            row(CH, f"{CH}:*_chalk_mark", "Coloured chalk mark (legacy)", "block", 0, "Uncraftable", change="hide",
                notes="Chalk 1.x's mark blocks, converted to the one mark block on load"),
            row(CH, f"{CH}:dye_depot_chalks", "Dye Depot chalks", "item", 0, "Uncraftable", change="hide",
                notes="a creative-tab stand-in for Dye Depot's colours; Dye Depot is not in the pack")]
    W.write(W.rpath(f"{CH}:chalk"), when_loaded(CH, {
        "type": "minecraft:crafting_shapeless", "category": "equipment",
        "ingredients": [[{"item": "minecraft:calcite"}, {"item": "exile_wilderness:chalk"}]],
        "result": {"id": f"{CH}:chalk", "count": 1}}))
    W.write_rules(CH, remove=[f"{CH}:chalk_box_from_cardboard"])
    W.write_ledger("decor", rows, {CH})
    W.write_matrix("decor", CH, {"name": "Chalk", "subsystems": {"marks": sub(
        "Chalk marks on any face", "explore", 0,
        "Arrows, symbols and glowing marks drawn on any block face: the way friends mark mines, routes and warnings "
        "for each other, made from the soft stone of the first act.",
        [take("minecraft:terrain", "material", "calcite, or the Wake's chalk stone"),
         take("minecraft:workshop", "gate", "the stick and the box in the grid")],
        leaf="marks in the world: a verb, not a resource")}})
    return len(rows)

# ---------------------------------------------------------------- Fairy Lighting (decor, #878)

FL = "fairylights"
FL_STRINGS = {"hanging_lights": "Hanging lights: a string between two fasteners that carries lights",
              "pennant_bunting": "Pennant bunting: a string that carries pennants",
              "letter_bunting": "Letter bunting: a string that spells a word in letters",
              "garland": "Garland: a string of vine",
              "tinsel": "Tinsel: a dyed garland"}


@fit(FL, "fairylights")
def fit_fairy_lighting(d):
    gate = "Iron, gold nuggets, string, paper and dyes in the grid (Act 1); glowstone makes a light twinkle (Act 4)"
    rows = [row(FL, f"{FL}:*", "Fairy Lighting lights and pennants", "item", 1, gate, STUMP, "construction", 5,
                notes="Keep: the pieces a string carries. Each light or pennant is a look on the one string; the "
                "lanterns place as lamps too, as looks of Macaw's lamps (decor 4-6). Dyed in the grid")]
    for p, why in FL_STRINGS.items():
        rows.append(row(FL, f"{FL}:{p}", "", "item", 1, gate, STUMP, "construction", 5,
                        notes=f"Keep. Verb: hanging decor strung between two points. {why}"))
    rows += [row(FL, f"{FL}:fastener", "Fastener", "block", 1, "Placed with a string", change="hide",
                 notes="the knot a string is tied to, never an item"),
             row(FL, f"{FL}:ladder", "Ladder", "item", 1, "Uncraftable", change="hide",
                 notes="a creative-only reach helper with no recipe; scaffolding does the job")]
    for i in W.ids(d):
        for r in rows:
            if r["item"] == i and not r["name"]:
                r["name"] = W.name_of(d, FL, i)
    W.write_ledger("decor", rows, {FL})
    W.write_matrix("decor", FL, {"name": "Fairy Lighting", "subsystems": {"strings": sub(
        "Light strings, bunting and garlands", "build", 1,
        "Lights, pennants, letters and garlands strung between two points: festival halls, the Harvest Moon feast "
        "and a town's streets dressed by hand.",
        [take("minecraft:workshop", "gate", "iron, string, paper, dyes and glowstone in the grid")],
        leaf="a look: decor hung in the world")}})
    return len(rows)

# ---------------------------------------------------------------- Banner Flags (decor, #880)

BF = "bannerflags"
GURKIS = ("root", "bannerflags", "endlanding", "flipit", "importantflag", "netherlands", "rotateit", "theflagisup",
          "waveit")


@fit(BF, "banner-flags")
def fit_banner_flags(d):
    rows = [row(BF, "mechanic:bannerflags_flags", "Banners flown as flags", "mechanic", 0,
                "A banner placed sneaking on a fence, wall, pane, bar, chain, rod or bamboo",
                notes="Keep. Verb: a banner flies as a flag from a pole, and waves; hunt banners fly over a town "
                "(#299). Data pack in a jar: functions and item displays, no items. Its Gurkis tip advancements are "
                "hidden (rule 4: the Ledger explains); its own trigger advancements stay, they run the functions")]
    for a in GURKIS:  # no display and an impossible criterion: the tab disappears, nothing else changes
        W.write(os.path.join(W.DP, "gurkis", "advancement", a + ".json"), when_loaded(
            "mr_banner_flags", {"criteria": {"never": {"trigger": "minecraft:impossible"}}}))
    W.write_ledger("decor", rows, {BF})
    W.write_matrix("decor", BF, {"name": "Banner Flags", "subsystems": {"flags": sub(
        "Banners flown as flags", "build", 0,
        "Any banner, hunt banners included, placed on a pole flies as a waving flag.",
        [take("minecraft:building", "host", "a banner and a fence, wall or pole to fly it from")],
        leaf="a look: the banner stays a banner")}})
    return len(rows)

# ---------------------------------------------------------------- Fast Item Frames (decor, #881)

FF = "fastitemframes"


@fit(FF, "FastItemFrames")
def fit_fast_item_frames(d):
    rows = [row(FF, "mechanic:fastitemframes_frames", "Item frames as blocks", "mechanic", 0,
                "Any item frame", notes="Keep. Verb: an item frame dyed or made invisible, drawn as a cheap block "
                "model: museum labels and shop counters. Frames stay vanilla's items")]
    rows += [row(FF, i, W.name_of(d, FF, i) or "Placed " + i.split(":")[1].replace("_", " "), "block", 0, "Placed from vanilla's frame",
                 change="hide", notes="the placed frame's block form; it drops vanilla's frame")
             for i in W.ids(d) if i.startswith(FF + ":")]
    W.write_ledger("decor", rows, {FF})
    W.write_matrix("decor", FF, {"name": "Fast Item Frames", "subsystems": {"frames": sub(
        "Dyed and invisible item frames", "build", 0,
        "Vanilla's item frames dyed or made invisible, and drawn as blocks: labels and counters that cost little.",
        [take("minecraft:building", "host", "vanilla's item and glow item frames")],
        leaf="a look: the frame stays a frame")}})
    return len(rows)

# ---------------------------------------------------------------- Mannequins (decor, #886)

MQ = "mannequins"


@fit(MQ, "mannequins")
def fit_mannequins(d):
    rows = [row(MQ, f"{MQ}:mannequin", "Mannequin", "block", 0, "Planks, sticks and a smooth stone slab, in the grid",
                STUMP, "construction", 1, notes="Try (release candidate). Verb: armour and held items on show in a "
                "pose you set, and a training dummy you strike to try a swing. A block entity, not a mob: striking "
                "it trains no skill and drops nothing (no XP, rule 8). The armour stand stays until the trial ends"),
            row(MQ, f"{MQ}:statue", "Statue", "block", 0, "Stone and a smooth stone slab, in the grid", STUMP,
                "construction", 1, notes="Try: the mannequin's stone look, posed the same way")]
    W.write_ledger("decor", rows, {MQ})
    W.write_matrix("decor", MQ, {"name": "Mannequins", "subsystems": {"mannequins": sub(
        "Posed mannequins and statues", "build", 0,
        "Tinkers armour and held items shown on a posed figure at home or in the museum; struck, it sways like a "
        "training dummy and gives nothing back.",
        [take("minecraft:workshop", "gate", "planks, sticks and smooth stone in the grid"),
         take("tconstruct:armor", "host", "the armour it wears", optional=True)],
        leaf="a look: a display stand")}})
    return len(rows)

# ---------------------------------------------------------------- main


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[3].strip())
        return 2
    idx = argv[argv.index("--index") + 1]
    only = set(argv[argv.index("--only") + 1:]) if "--only" in argv else set(FITS)
    counts = {ns: fn(W.load(idx, stem)) for ns, (stem, fn) in FITS.items() if ns in only}
    json.dump({"written": sorted(set(W.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"ledger rows {counts}; report {os.path.relpath(REPORT, W.ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
