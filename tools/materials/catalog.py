#!/usr/bin/env python3
"""Compile explicit stock and physical form evidence. Recipes and registry tags retain all gameplay authority."""
from pathlib import Path
from collections import Counter, defaultdict
import argparse
import json

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
DATA = RES / "data/exile_core"
TARGET = DATA / "exile/makeup/structures.json"
METALS = {"Fe","Cu","Au","Ag","Pb","Co","Ni","Ti","Ir","Sn","Zn","W","Al","Pt","Mg","Cr"}
STOCK = ("gears","rods","foils","plates","screws","springs","wires","storage_blocks")
FORMS = {
    "ROCK": "flint basalt granite diorite andesite tuff chiseled_deepslate polished_andesite polished_basalt polished_blackstone polished_deepslate smooth_basalt smooth_stone crying_obsidian",
    "GLASS": "tinted_glass",
    "METAL": "cauldron iron_bars iron_door iron_trapdoor chain copper_grate lightning_rod heavy_weighted_pressure_plate light_weighted_pressure_plate",
    "TIMBER": "barrel chest crafting_table",
}
EXTRA = {
    "METAL": "create:fluid_pipe create:copper_sheet create:iron_sheet create:brass_sheet oritech:magnetic_coil",
    "TIMBER": "farmersdelight:wooden_basket farmersdelight:cutting_board exile_core:oak_crafting_stump",
    "REFRACTORY": "tfmg:fireproof_brick tfmg:fireproof_bricks",
    "CRYSTAL": "minecraft:amethyst_shard minecraft:quartz",
}


def read(path):
    return json.loads(path.read_text())


def fixed_inputs(recipe):
    if recipe.get("type") not in ("exile_core:shaped","minecraft:crafting_shaped") or "neoforge:conditions" in recipe:
        raise ValueError("Unverified recipe")
    counts = Counter("".join(recipe["pattern"]))
    counts.pop(" ",None)
    slots = sum(counts.values())
    if not 0 < slots <= 36:
        raise ValueError("Unsupported grid")
    exact = Counter()
    for symbol,count in counts.items():
        ingredient=recipe["key"][symbol]
        if isinstance(ingredient,dict) and set(ingredient)=={"item"}:
            exact[ingredient["item"]]+=count
    return {"slots":slots,"fixed":dict(exact)}


def compile_catalog():
    rows = read(RES/"assets/exile_core/makeup.json")["items"]
    # Hand-authored mappings live separately from derived stock.
    forms = read(ROOT/"tools/materials/forms.json")["forms"]
    for form, names in FORMS.items():
        for name in names.split():
            if "minecraft:"+name in rows:
                forms["minecraft:"+name] = form
    for form, names in EXTRA.items():
        for name in names.split():
            if name in rows:
                forms[name] = form
    # Oxidation and seals belong to the exposed shape, including cut blocks and fittings.
    for shape in ("chiseled_copper","cut_copper","cut_copper_slab","cut_copper_stairs",
                  "copper_door","copper_grate","copper_trapdoor","copper_bulb"):
        for oxide in ("","exposed_","weathered_","oxidized_"):
            for seal in ("","waxed_"):
                key="minecraft:"+seal+oxide+shape
                if rows.get(key,"").split()[:1]==["Cu"]:
                    forms[key]="METAL"
    for key, symbols in rows.items():
        path = key.split(":")[-1]
        if not symbols:
            continue
        elements = symbols.split()
        if path.endswith(("_ingot","_metal_block")) and elements[0] in METALS:
            forms[key] = "METAL"
        if key.startswith("minecraft:") and path.endswith(("_stairs","_slab","_door","_trapdoor","_fence","_fence_gate","_wood","_planks","_log")):
            if elements[0]=="C" and {"H","O"}<=set(elements):
                forms[key]="TIMBER"
            elif {"Si","O"}<=set(elements) and any(path.startswith(p) for p in ("stone","blackstone","andesite","cobblestone","deepslate","granite","diorite")):
                forms[key]="ROCK"

    # Only accept a stock alias if all measured ingots agree. Never derive chemistry from an ID alone.
    sources = defaultdict(set)
    for key, symbols in rows.items():
        name = key.split(":")[-1]
        if name.endswith("_ingot") and symbols and symbols.split()[0] in METALS:
            sources[name[:-6]].add((symbols,key))
    aliases = {}
    ambiguous = set()
    for group in STOCK:
        for path in sorted((RES/"data/c/tags/item"/group).glob("*.json")):
            values = sources[path.stem]
            if len({s for s,k in values})!=1:
                continue
            parent = min(k for s,k in values)
            for value in read(path)["values"]:
                part = value if isinstance(value,str) else value["id"]
                if part.startswith("#"):
                    continue
                if part not in rows:
                    if part in aliases and rows[aliases[part]] != rows[parent]:
                        ambiguous.add(part)
                    aliases[part] = parent
                if rows.get(part, rows[parent]).split()[0] in METALS:
                    forms[part] = "METAL"

    for part in ambiguous:
        aliases.pop(part)
        forms.pop(part,None)

    # Retain mandatory ingredient counts separately. No grant for a tag, alternative, or unknown ingredient.
    assemblies = {}
    for path in sorted((DATA/"recipe/working_part").rglob("*.json")):
        recipe = read(path)
        product=recipe["result"]["id"]
        if product in assemblies:
            raise ValueError(f"Conflicting bill for {product}")
        # A provider-dependent route cannot prove an unconditional assembly.
        # Leave it to the loaded recipe audit. Reject other conditions as before.
        if recipe.get("neoforge:conditions") == [{"type":"neoforge:mod_loaded","modid":"create"}]:
            continue
        assemblies[product]=fixed_inputs(recipe)
    return {"forms":forms,"stock":aliases,"assemblies":assemblies}


if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--write",action="store_true")
    args=parser.parse_args()
    catalog=compile_catalog()
    compiled=json.dumps(catalog,sort_keys=True,indent=2)+"\n"
    if args.write:
        TARGET.write_text(compiled)
    if TARGET.read_text()!=compiled:
        raise SystemExit("Material profiles stale. Run python3 tools/materials/catalog.py --write")
    print({k:len(v) for k,v in catalog.items()})
