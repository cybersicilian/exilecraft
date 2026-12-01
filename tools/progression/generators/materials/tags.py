# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/c/tags is kept by hand now. A run on 30 Nov added a tag file that is not committed.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/c/tags"), "generators/materials/tags.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json, os
REPO = _REPO
C = REPO + "/datapacks/exile-progression/data/c/tags"
def t(kind, path, ids, remove=None):
    o = {"replace": False, "values": [{"id": i, "required": False} for i in ids]}
    if remove:
        o["remove"] = [{"id": i, "required": False} for i in remove]
    p = f"{C}/{kind}/{path}.json"
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(o, open(p, "w"), indent=2); open(p, "a").write("\n")
I = "item"; B = "block"
# steel: drop biosteel (a different Oritech alloy wrongly tagged steel), add Celestech's English id
t(I, "ingots/steel", ["alloyed:steel_ingot", "celestech:steel_ingot"], remove=["oritech:biosteel_ingot"])
t(I, "plates/steel", ["celestech:steel_plate"])
# Celestech's own tags point at Spanish ids that do not exist; tag the real ids
for m in ["nickel", "lithium", "titanium", "invar"]:
    t(I, f"ingots/{m}", [f"celestech:{m}_ingot"])
for m in ["nickel", "titanium"]:
    t(I, f"plates/{m}", [f"celestech:{m}_plate"])
# wave 3: late-tech merges celestech:iridium_plate into chemlib:iridium_plate, so it leaves the c: tag
t(I, "plates/iridium", [], remove=["celestech:iridium_plate"])
t(I, "plates/solar_alloy", ["celestech:solar_alloy_plate"])
t(I, "plates/degenerate_matter", ["celestech:degenerate_plate"])
for m, ore in [("nickel", "pentlandite"), ("lithium", "spodumene"), ("titanium", "ilmenite")]:
    ores = [f"celestech:{ore}_ore", f"celestech:deepslate_{ore}_ore"]
    for k in (I, B):
        t(k, f"ores/{m}", ores)
        t(k, "ores_in_ground/stone", [f"celestech:{o}_ore" for o in ("pentlandite", "spodumene", "ilmenite")])
        t(k, "ores_in_ground/deepslate", [f"celestech:deepslate_{o}_ore" for o in ("pentlandite", "spodumene", "ilmenite")])
    t(I, f"raw_materials/{m}", [f"celestech:{ore}"])
t(I, "silicon", ["celestech:silicon", "tfmg:silicon_ingot"])
# coke: TFMG's coal coke is canonical and was missing from c:coal_coke
t(I, "coal_coke", ["tfmg:coal_coke"])
# plastic: one sheet (Oritech); TFMG files its sheet under ingots/plastic
t(I, "plates/plastic", ["tfmg:plastic_sheet"])
# fluix: Oritech fluxite merges into AE2 fluix
t(I, "gems/fluix", ["oritech:fluxite"])
t(I, "storage_blocks/fluix", ["ae2:fluix_block", "oritech:fluxite_block"])
t(B, "storage_blocks/fluix", ["ae2:fluix_block", "oritech:fluxite_block"])
# saltpeter is KNO3: ChemLib's potassium nitrate is the one item
t(I, "dusts/saltpeter", ["chemlib:potassium_nitrate_dust"])
# salt is NaCl
t(I, "dusts/salt", ["chemlib:sodium_chloride_dust"])
t(I, "salts", ["chemlib:sodium_chloride_dust"])
# Chromatic Return copies merge into Create's own items
t(I, "ingots/refined_radiance", ["createchromaticreturn:refined_radiance"])
t(I, "ingots/shadow_steel", ["createchromaticreturn:shadow_steel"])
t(I, "chromatic_compounds", ["create:chromatic_compound", "createchromaticreturn:chromatic_compound"])
# tin ingot form siblings (ChemLib only) and cast iron (TFMG canonical)
t(I, "ingots/cast_iron", ["tfmg:cast_iron_ingot"])
print("ok")
# requests from other families
t(I, "ingots/steel", ["alloyed:steel_ingot", "celestech:steel_ingot"], remove=["oritech:biosteel_ingot"])
# bosses: Exile Frontier's scorchsteel (not in the content index yet, so optional)
t(I, "ingots/scorchsteel", ["exile_frontier:scorchsteel_ingot"])
# nature: one wax tag
t(I, "wax", ["complicated_bees:beeswax", "minecraft:honeycomb"])
# quark: Create's limestone is a stone; Quark bookshelves are bookshelves
t(I, "stones", ["create:limestone"])
t(B, "stones", ["create:limestone"])
qb = ["quark:%s_bookshelf" % w for w in ["acacia", "ancient", "azalea", "bamboo", "birch", "blossom", "cherry", "crimson",
      "dark_oak", "jungle", "mangrove", "spruce", "warped"]]
t(I, "bookshelves", qb)
t(B, "bookshelves", qb)
# Wave 2
t(I, "ingots/scorchsteel", ["exile_frontier:scorchsteel_ingot"])
t(I, "ingots/bellbronze", ["exile_frontier:bellbronze_ingot"])
t(I, "dusts/resonium", ["exile_core:resonium_salts", "minecraft:amethyst_shard"])
t(I, "gems/resonium", ["exile_core:resonium_salts", "minecraft:amethyst_shard"])
t(I, "gems/starglass", ["exile_core:starglass", "minecraft:glass"])
t(I, "gems/shardglass", ["exile_core:shardglass", "minecraft:tinted_glass"])
t(I, "asphalt", ["createdieselgenerators:asphalt_block"])
t(I, "flours/nut", ["garnished:nut_flour"])
t(I, "dusts/ilmenite", ["celestech:ilmenite_dust"])
t(I, "dusts/salt", ["chemlib:sodium_chloride_dust"])
# wave 3 (late-tech): ChemLib's sulfuric acid joins the fluid tag Oritech and TFMG already fill
t("fluid", "sulfuric_acid", ["chemlib:sulfuric_acid_fluid", "chemlib:sulfuric_acid_flowing"])
print("ok2")
