"""Retained components in vanilla equipment, smithing and workstations."""
from timber import batch


def extend(bills):
    def put(name, row):
        key = "minecraft:" + name
        if not row or key in bills and bills[key] != row:
            raise ValueError("missing or conflicting equipment " + key)
        bills[key] = row

    def mix(name, count=1, **inputs):
        put(name, batch({"minecraft:" + k: v for k, v in inputs.items()}, count, bills))

    put("rabbit_hide", dict(C=128, H=192, O=48, N=32, S=2))
    mix("leather", rabbit_hide=4)
    put("turtle_scute", dict(C=128, H=192, O=144, N=32, S=2, Ca=32))
    mix("turtle_helmet", turtle_scute=5)
    # Blackstone and deepslate pay the same cobble substrate plus inclusions.
    tools = {"sword": 2, "shovel": 1, "hoe": 2, "pickaxe": 3, "axe": 3}
    armor = {"helmet": 5, "chestplate": 8, "leggings": 7, "boots": 4}
    for family, stock in (("iron", "iron_ingot"), ("golden", "gold_ingot"),
                          ("diamond", "diamond"), ("stone", "cobblestone"),
                          ("leather", "leather"), ("chainmail", "iron_bars")):
        if family not in ("leather", "chainmail"):
            for shape, n in tools.items():
                mix(f"{family}_{shape}", stick=1 if shape == "sword" else 2, **{stock: n})
        if family != "stone":
            for shape, n in armor.items():
                mix(f"{family}_{shape}", **{stock: n})
        if family not in ("stone", "chainmail"):
            mix(f"{family}_horse_armor", **{stock: 7})

    put("ancient_debris", dict(W=1024, Py=64))
    mix("netherite_scrap", ancient_debris=1)
    mix("netherite_ingot", netherite_scrap=4, gold_ingot=4)
    mix("netherite_block", netherite_ingot=9)
    for part in (*tools, *armor):
        mix("netherite_" + part, netherite_ingot=1, **{"diamond_" + part: 1})

    put("wind_charge", dict(Rs=16, N=128, O=32))
    mix("breeze_rod", wind_charge=4)
    put("heavy_core", dict(Fe=8192, W=1024, Nl=128))
    mix("mace", heavy_core=1, breeze_rod=1)
    put("blaze_powder", dict(S=128, Py=16))
    mix("blaze_rod", blaze_powder=6)
    mix("brewing_stand", blaze_rod=1, cobblestone=3)
    # One original and seven diamonds plus backing make two templates.
    mix("netherite_upgrade_smithing_template", diamond=7, netherrack=1)
    for backing, labels in {
        "blackstone": "snout", "cobbled_deepslate": "ward silence",
        "cobblestone": "vex coast sentry", "terracotta": "raiser host wayfinder shaper",
        "prismarine": "tide", "netherrack": "rib", "end_stone": "eye", "sandstone": "dune",
        "mossy_cobblestone": "wild", "breeze_rod": "flow", "purpur_block": "spire",
        "copper_block": "bolt",
    }.items():
        for label in labels.split():
            mix(label + "_armor_trim_smithing_template", diamond=7, **{backing: 1})

    mix("tripwire_hook", 2, iron_ingot=1, stick=1, oak_planks=1)
    mix("crossbow", stick=3, iron_ingot=1, string=2, tripwire_hook=1)
    mix("bow", stick=3, string=3)
    mix("fishing_rod", stick=3, string=2)
    mix("shield", oak_planks=6, iron_ingot=1)
    mix("shears", iron_ingot=2)
    mix("painting", stick=8, white_wool=1)
    mix("item_frame", stick=8, leather=1)
    mix("iron_door", iron_ingot=2)
    mix("iron_trapdoor", iron_ingot=4)
    mix("anvil", iron_ingot=31)
    mix("smithing_table", iron_ingot=2, oak_planks=4)
    mix("hopper", chest=1, iron_ingot=5)
    mix("piston", redstone=1, cobblestone=4, iron_ingot=1, oak_planks=3)
    mix("furnace", cobblestone=8)
    mix("blast_furnace", iron_ingot=5, smooth_stone=3, furnace=1)
