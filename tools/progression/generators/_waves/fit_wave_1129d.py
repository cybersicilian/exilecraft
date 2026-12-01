#!/usr/bin/env python3
"""Fit the 29 Nov mod wave (d): Bedspreads, Ascended Quark, Distracting Trims, Create: Hypertubes, Delightful Creators
and Seed Delight. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave_1129d.py --index DIR

DIR is a content index (tools/progression/index_jars.py over the six jars, or index_pack.sh). Writes:
  - recipe rules (data/exile_core/exile/recipe_rules/<ns>.json) and rewritten or added recipes under
    datapacks/exile-progression/data/<ns>/;
  - each mod's rows in its family ledger (every row of these mods is replaced);
  - exile_core/exile/foods/seeddelight.json (calories by kind, gen_alex_foods.KIND);
  - each mod's subsystem in its family matrix file;
  - fit_wave_1129d.json beside this file: every file written, for staging by path.

The calls are in docs/progression/DESIGN-CALLS.md, "mod wave 1129d". In short:
  - Bedspreads: keep. Verb: a banner's pattern laid over a bed. Act 0.
  - Ascended Quark: keep. Quark's block families for the Aether's woods and stones (rule 3); Every Compat skips
    Quark pieces for Aether woods when it is loaded, so nothing is made twice. Its flamerang and pickarang are gear
    (rule 6), its skyroot chests are variant chests (cut, as Quark's are), its framed glass is Create's.
  - Distracting Trims: keep. A gold trim inlaid on Tinkers armour calms piglins: gold's world job (piglins) reaches
    the trims. Act 2 (gold), useful from the Nether at Act 4.
  - Create: Hypertubes: keep. Verb: riding a powered tube between points in a base. Act 3 (brass). Trains stay the
    long haul.
  - Delightful Creators: keep as the Act 3 Create rung of Farmer's Delight's kitchen (soups as fluids in the mixer,
    dishes by sequenced assembly, the mechanical cutter on a belt), as Garnished's cider is (food call 4). Its cider
    and hot cocoa fluids are Garnished's and Confectionery's.
  - Seed Delight: keep its rosehips, cherries, pinecones and dishes. Its acorn is Critters and Companions', its
    sunflower seeds are Spawn's, its pine nut kernel is Alex's Caves' pine nuts. Its two pot wines are cut: the keg
    ferments and wine ages in racks (Vinery call). Cherries come from cherry leaves on the cutting board, since its
    own leaf drop sits at a 1.20 path the game no longer reads.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger is kept by hand now. It looks for ascended-quark* in the index (now ascended_quark-*), so it no longer runs as written.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger"), "generators/_waves/fit_wave_1129d.py")
import csv, glob, io, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression", "generators", "food"))
import gen_alex_foods as af  # noqa: E402  (KIND: calories by kind)

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
MATRIX = os.path.join(ROOT, "docs/progression/matrix")
FOODS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/foods")
REPORT = os.path.join(HERE, "fit_wave_1129d.json")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75}
GEAR = "Tinkers + Apotheosis (gear family)"
WRITTEN = []

BS, AQ, DT, HT, DC, SD = "bedspreads", "ascended_quark", "distractingtrims", "create_hypertube", "delightfulcreators", \
    "seeddelight"
JAR = {BS: "bedspreads", AQ: "ascended-quark", DT: "distracting-trims", HT: "hypertube", DC: "delightful-creators",
       SD: "seed-delight"}

# ---------------------------------------------------------------- shared helpers

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(obj, indent=2) + "\n"
    if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
        open(path, "w", encoding="utf-8").write(text)
    WRITTEN.append(os.path.relpath(path, ROOT))


def rpath(rid):
    ns, p = rid.split(":", 1)
    return os.path.join(DP, ns, "recipe", p + ".json")


def outputs(r):
    res = r.get("result", r.get("results", r.get("output", "")))
    return re.findall(r'"(?:id|item)": "([a-z0-9_.-]+:[a-z0-9_/.-]+)"', json.dumps(res))


def row(ns, item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rb="", notes=""):
    return dict(mod=ns, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                level=str(level), change=change, mechanism=mech, replaced_by=rb, notes=notes)


def cut_row(ns, i, name, kind, rb, why):
    return row(ns, i, name, kind, "-", "Cut", change="cut", mech="datapack", rb=rb, notes=why)


def write_ledger(family, rows, mods):
    """Drop these mods' lines and append the new rows; every other line keeps its bytes (other families' quoting)."""
    path = os.path.join(LEDGER, family + ".csv")
    raw = open(path, newline="", encoding="utf-8").read()
    eol = "\r\n" if "\r\n" in raw else "\n"
    lines = raw.split(eol)
    header = next(csv.reader([lines[0]]))
    keep = [ln for ln in lines if ln and ln.split(",", 1)[0] not in mods]
    buf = io.StringIO()
    csv.DictWriter(buf, header, lineterminator=eol).writerows(rows)
    open(path, "w", newline="", encoding="utf-8").write(eol.join(keep) + eol + buf.getvalue())
    WRITTEN.append(os.path.relpath(path, ROOT))


def _span(text, start):
    """End index (exclusive) of the JSON object opening at text[start] == '{'."""
    depth, i, instr = 0, start, False
    while True:
        c = text[i]
        if instr:
            if c == "\\":
                i += 1
            elif c == '"':
                instr = False
        elif c == '"':
            instr = True
        elif c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1


def write_matrix(family, ns, entry):
    """Put one mod's entry first under "mods", as text, so the rest of the file keeps its own layout."""
    path = os.path.join(MATRIX, family + ".json")
    text = open(path, encoding="utf-8").read()
    body = json.dumps(entry, indent=2, ensure_ascii=False).replace("\n", "\n    ")
    old = text.find(f'\n    "{ns}": {{')
    if old >= 0:  # re-run: drop the previous entry and its trailing comma
        end = _span(text, text.index("{", old))
        end = end + 1 if text[end] == "," else end
        text = text[:old] + text[end:]
    anchor = text.index('"mods": {') + len('"mods": {')
    text = text[:anchor] + f'\n    "{ns}": {body},' + text[anchor:]
    json.loads(text)  # still valid
    open(path, "w", encoding="utf-8").write(text)
    WRITTEN.append(os.path.relpath(path, ROOT))


def write_rules(ns, remove=(), outputs_=(), types=()):
    rules = {k: sorted(set(v)) for k, v in (("remove", remove), ("remove_outputs", outputs_), ("remove_types", types))
             if v}
    write(os.path.join(DP, "exile_core/exile/recipe_rules", ns + ".json"), rules)
    return sum(len(v) for v in rules.values())


def name_of(d, ns, i):
    p, L = i.split(":")[1], d.get("lang", {})
    return L.get(f"item.{ns}.{p}") or L.get(f"block.{ns}.{p}") or ""


def ids(d):
    return sorted(set(d.get("items", [])) | set(d.get("blocks", [])))


def kind_of(d, i):
    return "item" if i in d.get("items", []) else "block"


def sub(name, pillar, act, role, takes, **extra):
    return {"name": name, "pillar": pillar, "act": act, "role": role, "takes": takes, **extra}


def take(frm, via, what, **extra):
    return {"from": frm, "via": via, "what": what, **extra}

# ---------------------------------------------------------------- Bedspreads (decor)

def fit_bedspreads(d):
    rows = [row(BS, f"{BS}:decorated_bed", "Decorated bed", "block", 0,
                "A bed and a banner in the grid; the bed alone gives the banner back", "exile_core:crafting_stump",
                "construction", 1, notes="Keep. Verb: a banner's pattern laid over a bed. The look is the banner's; "
                "Handcrafted's sheets stay the colour of a fancy bed (a different bed). Scores in a room as a bed")]
    write_ledger("decor", rows, {BS})
    write_matrix("decor", BS, {"name": "Bedspreads", "subsystems": {"bedspreads": sub(
        "Banner bedspreads", "build", 0,
        "A banner's pattern laid over a bed and taken back off: the one way a bed carries heraldry.",
        [take("minecraft:workshop", "gate", "a bed and a banner in the grid")],
        leaf="a look: the bed stays a bed")}})
    return len(rows)

# ---------------------------------------------------------------- Ascended Quark (aether)

AQ_CUT = {
    "phoenix_flamerang": (GEAR, "rule 6: a thrown weapon"),
    "valkyrie_pickarang": (GEAR, "rule 6: a thrown tool"),
    "skyroot_chest": ("minecraft:chest", "Variant chests are cut, as Quark's are (quark.csv); chests hold items, "
                      "stockpiles hold blocks (#16)"),
    "trapped_skyroot_chest": ("minecraft:trapped_chest", "as Quark's variant trapped chests"),
    "quicksoil_framed_glass": ("createframed (framed glass)", "framed glass is Create's and Create: Framed's, as "
                               "Quark's was merged"),
    "quicksoil_framed_glass_pane": ("createframed (framed glass)", "as the framed glass"),
}


def fit_ascended_quark(d):
    rows = [row(AQ, f"{AQ}:*", "Ascended Quark blocks (anything not listed)", "block", 5,
                "Aether materials at the carpentry bench or masonry table, as Quark's own pieces", "exile:carpentry_bench",
                "construction", LEVEL[5], notes="Keep: Quark's block families for the Aether's woods and stones "
                "(rule 3). Every Compat skips Quark pieces for Aether woods while Ascended Quark is loaded, so there "
                "is one skyroot set. Known upstream: its recipes may break with Every Compat; check at #632")]
    for i in ids(d):
        p, name, kind = i.split(":")[1], name_of(d, AQ, i), kind_of(d, i)
        if p in AQ_CUT:
            rows.append(cut_row(AQ, i, name, kind, *AQ_CUT[p]))
        elif "in_a" in p and "bucket" in p:
            rows.append(row(AQ, i, name, kind, 5, "Catch a swet or slime in a bucket", notes="as Quark's slime in a "
                            "bucket: a small world touch"))
        elif p == "ambrosium_torch_arrow":
            rows.append(row(AQ, i, name, kind, 5, "An arrow and an ambrosium torch", "exile:workbench", "archery",
                            LEVEL[5], notes="as Quark's torch arrow: ammo for Tinkers bows"))
        elif p == "holystone_furnace":
            rows.append(row(AQ, i, name, kind, 5, "Holystone, as Quark's deepslate furnace", "exile:masonry_table",
                            "construction", LEVEL[5], notes="Variant furnaces stay (quark.csv): same furnace, the "
                            "stone's look"))
        elif p == "blue_berry_crate":
            rows.append(row(AQ, i, name, kind, 5, "Nine blue berries at the workbench", "exile:workbench",
                            notes="storage block of its crop"))
        elif p == "zanite_button":
            rows.append(row(AQ, i, name, kind, 5, "Zanite and a wooden button", "exile:workbench", "engineering",
                            LEVEL[5], change="hook", mech="core-hook", rb="wiring (#22)", notes="as Quark's iron and "
                            "gold buttons"))
    write_rules(AQ, outputs_=[f"{AQ}:{p}" for p in AQ_CUT])
    write_ledger("aether", rows, {AQ})
    write_matrix("aether", AQ, {"name": "Ascended Quark", "subsystems": {"blocks": sub(
        "Quark's block families in Aether materials", "build", 5,
        "Completes the Aether's palette with Quark's shapes: skyroot posts, hedges, ladders and vertical slabs, "
        "icestone and quicksoil brick families, holystone vertical slabs, the ambrosium lamp.",
        [take("aether:blocks", "material", "skyroot, holystone, icestone, quicksoil, aerogel"),
         take("quark:building_blocks", "host", "Quark's shapes and its Variant flags"),
         take("exile_core:stations", "gate", "the carpentry bench and masonry table")],
        leaf="building blocks: rooms score them")}})
    return len(rows)

# ---------------------------------------------------------------- Distracting Trims (gear)

def fit_distracting_trims(d):
    rows = [row(DT, "mechanic:distractingtrims_gold_trim", "Gold trims calm piglins", "mechanic", 2,
                "A gold trim inlaid on Tinkers armour at the assembly bench", "exile_tinkers:assembly", "smithing",
                LEVEL[2], notes="Keep. Gold's world job is piglins (material-roles.md); the trim carries it onto real "
                "armour, since the pack has no gold armour (rule 6). The tag distractingtrims:distracts_piglins "
                "holds gold only. Check at #632 that the inlaid trim is the vanilla trim component the mod reads")]
    write_ledger("gear", rows, {DT})
    write_matrix("gear", DT, {"name": "Distracting Trims", "subsystems": {"piglin_trims": sub(
        "Gold trims calm piglins", "fight", 2,
        "A gold trim on any Tinkers armour piece keeps piglins neutral: gold's piglin role on the pack's real armour.",
        [take("tconstruct:armor", "hook", "trims inlaid by hand on Tinkers armour"),
         take("minecraft:nether", "place", "the piglins it calms")],
        leaf="a world rule: nothing is made from it")}})
    return len(rows)

# ---------------------------------------------------------------- Create: Hypertubes (vehicles)

def fit_hypertube(d):
    rows = [row(HT, f"{HT}:*", "Create: Hypertubes", "block", 3,
                "Act 3 brass: brass sheets, a smart chute and precision mechanisms", "exile:workbench", "engineering",
                LEVEL[3], notes="Keep. Verb: riding a powered tube between points in a base, with junctions, "
                "accelerators and detectors. Trains stay the long haul and packages the freight. The entrance runs on "
                "rotation (a cogwheel)")]
    for i in ids(d):
        p = i.split(":")[1]
        if p in ("coghweel_hole", "tube_path", "tube_scanner_unfinished"):
            rows.append(row(HT, i, name_of(d, HT, i), kind_of(d, i), 3, "Internal", change="hide",
                            notes="a placed-state block or a sequenced-assembly intermediate"))
    write_ledger("vehicles", rows, {HT})
    write_matrix("vehicles", HT, {"name": "Create: Hypertubes", "subsystems": {"tubes": sub(
        "Hypertubes: riding powered tubes", "move", 3,
        "Players and mobs ride a powered glass tube between entrances across a base: the short-range people mover; "
        "trains stay the long haul.",
        [take("create:kinetics", "power", "rotation drives the entrance and accelerators"),
         take("create:processing", "part", "brass sheets and precision mechanisms"),
         take("exile_core:skills", "gate", "Engineering 15")],
        leaf="travel: nothing is made from it")}})
    return len(rows)

# ---------------------------------------------------------------- Delightful Creators (food)

DC_CUT = {"apple_cider_bucket": ("garnished:apple_cider", "one cider fluid: Garnished's (Vinery call)"),
          "hot_cocoa_bucket": ("create_confectionery:hot_chocolate", "one hot chocolate fluid: Confectionery's")}


def fit_delightful_creators(d):
    rows = [row(DC, f"{DC}:*", "", "item", 3, "Act 3 Create kitchen, Cooking 15", "exile:kitchen", "cooking", 15,
                notes="Keep: the Create rung of Farmer's Delight's kitchen. Soups and stews as fluids from the mixer, "
                "bottled into bowls by the spout and drained back on an item drain (beverage table soups.json); dishes by sequenced assembly; the kitchen pot and board stay the "
                "hand route and pay Cooking XP. It also makes mixer versions of pot recipes at load "
                "(CookingPotFallbackRecipes): check what EMI shows at #632")]
    for i in ids(d):
        p, name, kind = i.split(":")[1], name_of(d, DC, i), kind_of(d, i)
        if p in DC_CUT:
            rows.append(cut_row(DC, i, name, kind, *DC_CUT[p]))
        elif p == "mechanical_cutter":
            rows.append(row(DC, i, name, kind, 3, "Andesite casing, a shaft and iron plates", "exile:workbench",
                            "engineering", 15, notes="Keep. Verb: the cutting board's cuts on a belt, the Act 3 rung "
                            "of the board (the board with a dagger stays the hand route)"))
        elif p.startswith("incomplete_"):
            rows.append(row(DC, i, name, kind, 3, "Sequenced assembly intermediate", change="hide",
                            notes="Create hides its own intermediates the same way"))
    removed = [rid for rid, r in d["recipes"].items() if rid.startswith(DC + ":")
               and any(f'"{DC}:{p.removesuffix("_bucket")}' in json.dumps(r) for p in DC_CUT)]  # the bucket or its fluid
    write_rules(DC, remove=removed, outputs_=[f"{DC}:{p}" for p in DC_CUT])
    write_matrix("food", DC, {"name": "Delightful Creators", "subsystems": {"kitchen": sub(
        "Farmer's Delight by Create: soup fluids, assembled dishes, the mechanical cutter", "survive", 3,
        "The Act 3 machine rung of the hand kitchen: the mixer makes soups as fluids, the spout bowls them, sequenced "
        "assembly builds Farmer's Delight's dishes and the mechanical cutter runs the board's cuts on a belt.",
        [take("farmersdelight:kitchen", "part", "the dishes and intermediates it automates"),
         take("create:kinetics", "power", "rotation for the mixer, deployers and cutter"),
         take("create:processing", "part", "the mixer, spout and deployer recipes"),
         take("exile_core:skills", "gate", "Cooking 15")],
        leaf="its dishes are Farmer's Delight's, already in the food table")}})
    return rows

# ---------------------------------------------------------------- Seed Delight (food)

SD_MERGE = {f"{SD}:acorn": "crittersandcompanions:acorn", f"{SD}:sunflower_seed": "spawn:sunflower_seeds",
            f"{SD}:fried_sunflower_seed": "spawn:roasted_sunflower_seeds", f"{SD}:pine_nut_kernel": "alexscaves:pine_nuts"}
SD_CUT = {f"{SD}:cherry_wine": ("brewinandchewin keg; vinery wine racks", "a pot is not a fermenter: the keg ferments "
                                "and wine ages in racks (Vinery call)"),
          f"{SD}:pine_needle_wine": ("brewinandchewin keg; vinery wine racks", "as the cherry wine")}
# recipes whose job another mod's source does (the merged item's own source)
SD_OFF = [f"{SD}:cutting/acorn", f"{SD}:cutting/acorn_2", f"{SD}:cutting/sunflower_seed",
          f"{SD}:m_fried_sunflower_seed", f"{SD}:m_fried_sunflower_seed_2", f"{SD}:m_fried_sunflower_seed_3"]
SD_FOOD = {
    "fruit": "cherry rosehip acorn_kernel",
    "sweet": "cherry_ice_cream cherry_jam_jar rosehip_jam_jar rose_cookie rosehip_cake rosehip_pie_slice "
             "milk_cherry_mouss sunflower_seed_crisp pinenut_cake rosehip_tea seed_rosehip_pie dried_pumpkin_seed "
             "dried_watermelon_seed",
    "cooked": "acorn_bread acorn_tofu sunflower_seed_toast cherry_jam_sandwich rosehip_jam_sandwich",
    "dish": "cherry_pork pinenut_gruel pinenut_with_meatballs roasted_beef_with_seed seed_tart "
            "stir_fried_cabbage_with_acorn",
}


def fit_seed_recipes(d):
    n = 0
    for rid, r in sorted(d["recipes"].items()):
        if not rid.startswith(SD + ":"):
            continue
        if rid in SD_OFF or any(o in SD_CUT for o in outputs(r)):
            write(rpath(rid), OFF); n += 1
            continue
        text = json.dumps(r)
        for old, new in SD_MERGE.items():
            text = text.replace(f'"{old}"', f'"{new}"')
        if text != json.dumps(r):
            write(rpath(rid), json.loads(text)); n += 1
    # cherries: the jar's leaf drop is at data/minecraft/loot_tables (1.20); 1.21.1 reads loot_table. A knife takes
    # them off cherry leaves on the board instead, like its acorns and pinecones from saplings.
    write(rpath(f"{SD}:cutting/cherry"), {
        "type": "farmersdelight:cutting", "ingredients": [{"item": "minecraft:cherry_leaves"}],
        "result": [{"item": {"id": f"{SD}:cherry", "count": 1}, "chance": 0.5}], "tool": {"tag": "c:tools/knife"}})
    # its seed tags list its own seeds: the merged ones join through Spawn's ids
    for tag in ("can_eat_seed", "cant_eat_seed"):
        vals = [v if isinstance(v, str) else v.get("id") for v in d.get("tags", {}).get(f"{SD}:item/{tag}", [])]
        add = sorted({SD_MERGE[v] for v in vals if v in SD_MERGE})
        if add:
            write(os.path.join(DP, SD, "tags/item", tag + ".json"),
                  {"replace": False, "values": [{"id": a, "required": False} for a in add]})
    return n + 1


def fit_seed_delight(d):
    rows = [row(SD, f"{SD}:*", "", "item", 1, "Fallback: Act 1 kitchen, Cooking 5", "exile:kitchen", "cooking", 5,
                notes="Keep: forage foods from rosehips, cherries and pinecones, and dishes from them and from acorns, "
                "sunflower seeds and pine nuts. Nutrition in exile/foods/seeddelight.json")]
    for i in ids(d):
        p, name, kind = i.split(":")[1], name_of(d, SD, i), kind_of(d, i)
        if i in SD_MERGE:
            rows.append(row(SD, i, name, kind, 0, f"Merged into {SD_MERGE[i]}", change="merge", mech="datapack",
                            rb=SD_MERGE[i], notes="its recipes are off; recipes that took it take the pack's item"))
        elif i in SD_CUT:
            rows.append(cut_row(SD, i, name, kind, *SD_CUT[i]))
        elif p in ("rosehip", "pinecone", "cherry"):
            src = {"rosehip": "a rose bush", "pinecone": "a spruce sapling", "cherry": "cherry leaves (half the time)"}
            rows.append(row(SD, i, name, kind, 0, f"Cut from {src[p]} on the cutting board with a knife",
                            "farmersdelight:cutting_board", "farming", 1, notes="herbarium row #598"))
        elif p.endswith(("_crate", "_bag")):
            rows.append(row(SD, i, name, kind, 0, "Nine of its forage at the workbench", "exile:workbench",
                            notes="storage block of its forage"))
        elif p.startswith("rosehip_pie_slice_") or p == "rosehip_pie":
            rows.append(row(SD, i, name, kind, 1, "A placed pie and its slices", "exile:kitchen", "cooking", 5,
                            change="hide" if p != "rosehip_pie" else "keep",
                            notes="placed-pie states" if p != "rosehip_pie" else "a placed pie, cut into slices"))
    write_rules(SD, outputs_=list(SD_CUT))
    write_ledger("food", rows + DC_ROWS, {SD, DC})
    write_matrix("food", SD, {"name": "Seed Delight", "subsystems": {"forage": sub(
        "Rosehips, cherries, pinecones and seed dishes", "survive", 0,
        "Forage cut on the board from rose bushes, cherry leaves and spruce saplings, cooked with acorns, sunflower "
        "seeds and pine nuts into jams, teas, pies and nut dishes.",
        [take("minecraft:farming", "material", "rose bushes, cherry leaves, saplings, pumpkin and melon seeds"),
         take("crittersandcompanions:animals", "material", "acorns from oak leaves"),
         take("spawn:creatures", "material", "sunflower seeds and roasted seeds (Spawn's sunflower)"),
         take("alexscaves:caves", "material", "pine nuts: a spruce pinecone cracks into them from Act 0",
              optional=True),
         take("farmersdelight:kitchen", "part", "the cutting board and cooking pot"),
         take("exile_core:skills", "gate", "Cooking 5")],
        leaf="dishes end in the body through the food table")}})
    out = {}
    items = set(d["items"])
    for k, names in SD_FOOD.items():
        for p in names.split():
            i = f"{SD}:{p}"
            if i not in items:
                sys.exit(f"no item {i} in the {SD} jar")
            out[i] = dict(af.KIND[k])
    path = os.path.join(FOODS, SD + ".json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, indent=1); f.write("\n")
    WRITTEN.append(os.path.relpath(path, ROOT))
    return len(rows), len(out)

# ---------------------------------------------------------------- main

DC_ROWS = []


def load(idx, stem):
    for f in glob.glob(os.path.join(idx, stem + "*.json")):
        return json.load(open(f))
    sys.exit(f"no {stem}* in {idx}")


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[3].strip()); return 2
    idx = argv[argv.index("--index") + 1]
    d = {ns: load(idx, stem) for ns, stem in JAR.items()}
    counts = {BS: fit_bedspreads(d[BS]), AQ: fit_ascended_quark(d[AQ]), DT: fit_distracting_trims(d[DT]),
              HT: fit_hypertube(d[HT])}
    DC_ROWS.extend(fit_delightful_creators(d[DC]))
    counts[DC] = len(DC_ROWS)
    recipes = fit_seed_recipes(d[SD])
    counts[SD], foods = fit_seed_delight(d[SD])
    __import__("refine_foods").refine_mods([SD], idx)  # kind rows are a seed; dishes read from recipes (#747)
    json.dump({"written": sorted(set(WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"ledger rows {counts}; {foods} Seed Delight food rows; {recipes} Seed Delight recipe files; "
          f"report {os.path.relpath(REPORT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
