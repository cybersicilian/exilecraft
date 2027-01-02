"""Natural stock and batch limits for the magnetic and coke supply chains."""
from collections import Counter
from functools import reduce
from operator import and_
import json

from timber import batch

COKE = ("tfmg:coal_coke", "immersiveengineering:coal_coke", "pantographsandwires:coal_coke")
DUSTS = ("immersiveengineering:dust_coke", "tfmg:coal_coke_dust",
         "pantographsandwires:crushed_coal_coke", "superbwarfare:coal_powder")
CHARGES = ("minecraft:coal", "minecraft:charcoal", "undergarden:ditchbulb_paste")
GRAPHITE = "pantographsandwires:graphite_ingot"
TAGS = {"c:plates/nickel": ["chemlib:nickel_plate"], "c:coal_coke": list(COKE),
        "c:glass_blocks/cheap": ["minecraft:glass"], "c:silicon": ["ae2:silicon"],
        "c:gems/diamond": ["minecraft:diamond"], "c:gems/fluix": ["ae2:fluix_crystal"],
        "c:gems/certus_quartz": ["ae2:certus_quartz_crystal"],
        "c:dusts/certus_quartz": ["ae2:certus_quartz_dust"],
        "ae2:all_quartz_dust": ["ae2:certus_quartz_dust"],
        "c:ingots/nickel": ["chemlib:nickel_ingot"], "c:ingots/graphite": [GRAPHITE],
        "c:dusts/coal_coke": list(DUSTS), "alexscaves:ingots/iron": ["minecraft:iron_ingot"]}


def sources(data):
    paths = [
        "oritech/recipe/crafting/magnet",
        "oritech/recipe/assembler/magnet",
        "createaddition/recipe/mechanical_crafting/electric_motor",
        "createaddition/recipe/mechanical_crafting/alternator",
        "createaddition/recipe/crafting/servo_motor",
        "exile_core/recipe/mechanical/createaddition/crafting/servo_motor",
        "tfmg/recipe/crafting/materials/magnet_heart_of_iron",
        "tfmg/recipe/crafting/materials/magnet_nickel",
        "tfmg/recipe/crafting/materials/magnet_lodestone",
    ]
    return {name: json.loads((data / (name + ".json")).read_text()) for name in paths}


def extend(bills):
    def put(key, value):
        if not value or key in bills and bills[key] != value:
            raise ValueError("missing or conflicting motor stock " + key)
        bills[key] = dict(value)

    # Natural fuel bulb, calibrated to half a coal of carbon. Its paste
    # can pay for two torches with one stick and two upgraded hearth outputs.
    put("undergarden:ditchbulb", {"C": 512, "H": 896, "O": 448, "N": 16})
    put("undergarden:ditchbulb_paste", {"C": bills["undergarden:ditchbulb"]["C"]})
    coke = reduce(and_, (Counter(batch({k: 1}, 2, bills) or {}) for k in CHARGES))
    for key in COKE + DUSTS:
        put(key, coke)
    for provider in ("tfmg", "pantographsandwires"):
        put(provider + ":coal_coke_block", batch({provider + ":coal_coke": 9}, 1, bills))
    # GTNH mixing takes two dusts instead of four. Credit no carbon from
    # the fluid. Eight cultivated essences also produce five ingots.
    put("mysticalagriculture:graphite_essence", {"C": 512, "Rs": 8})
    graphite = Counter(batch({"mysticalagriculture:graphite_essence": 8}, 5, bills))
    for dust in DUSTS:
        graphite &= Counter(batch({dust: 2}, 1, bills))
    put(GRAPHITE, graphite)
    put("pantographsandwires:graphite_block", batch({GRAPHITE: 9}, 1, bills))

    # A naturally dropped heart contains one iron unit. Each raw piece
    # carries a third of an Nd ingot. Fortune and node crafting both cap at five.
    put("alexscaves:heart_of_iron", bills["minecraft:iron_ingot"])
    for color in ("azure", "scarlet"):
        name = color + "_neodymium"
        raw = "alexscaves:raw_" + name
        essence = "mysticalagriculture:" + name + "_essence"
        ingot = "alexscaves:" + name + "_ingot"
        put(raw, batch({"chemlib:neodymium_ingot": 1}, 3, bills))
        put("alexscaves:" + name + "_node", batch({raw: 5}, 1, bills))
        put(essence, {"Nd": 768, "Rs": 8})
        ordinary = batch({raw: 3, "minecraft:iron_ingot": 3}, 1, bills)
        put(ingot, Counter(ordinary) & Counter(batch({essence: 8}, 6, bills)))
        put("alexscaves:block_of_" + name, batch({ingot: 9}, 1, bills))

    # Native certus contains quartz and a resonance contribution. Its
    # recycling cycle requires identical stock before and after grinding.
    certus = dict(bills["minecraft:quartz"], Rs=16)
    for name in ("certus_quartz_crystal", "charged_certus_quartz_crystal", "certus_quartz_dust"):
        put("ae2:" + name, certus)
    put("ae2:fluix_crystal", batch({"ae2:charged_certus_quartz_crystal": 1,
                                    "minecraft:redstone": 1, "minecraft:quartz": 1}, 2, bills))
    put("ae2:fluix_dust", bills["ae2:fluix_crystal"])
    put("ae2:fluix_block", batch({"ae2:fluix_crystal": 4}, 1, bills))
    # Quartz dust alternatives share only the silica component.
    put("ae2:quartz_glass", batch({"minecraft:quartz": 5, "minecraft:glass": 4}, 4, bills))
    put("ae2:silicon_press", bills["minecraft:iron_block"])
    put("ae2:printed_silicon", bills["ae2:silicon"])
    for kind, base in (("logic", "minecraft:gold_ingot"), ("engineering", "minecraft:diamond")):
        key = kind + "_processor"
        put("ae2:" + key + "_press", bills["minecraft:iron_block"])
        put("ae2:printed_" + key, bills[base])
        put("ae2:" + key, batch({"ae2:printed_" + key: 1, "ae2:printed_silicon": 1,
                                 "minecraft:redstone": 1}, 1, bills))
