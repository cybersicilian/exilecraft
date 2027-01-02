"""Host rock, mineral inclusions and simultaneous Create recovery."""
from timber import batch


def extend(bills):
    def mix(key, **inputs):
        stock = batch({k if ":" in k else "minecraft:" + k: n for k, n in inputs.items()}, 1, bills)
        if not stock or key in bills:
            raise ValueError("invalid mineral " + key)
        bills[key] = stock

    bills["create:experience_nugget"] = {"Rs": 1}
    mix("create:experience_block", **{"create:experience_nugget": 9})
    for metal, inclusion in (("iron", "redstone"), ("gold", "quartz"), ("copper", "clay_ball")):
        # Start with the mineral formula. The concentrate must also contain
        # the recoverable inclusion. Crushing separates experience first.
        raw = "minecraft:raw_" + metal
        crushed = "create:crushed_raw_" + metal
        mix(crushed, **{raw: 1, inclusion: 1})
        bills[raw] = batch({crushed: 1, "create:experience_nugget": 2 if metal == "gold" else 1}, 1, bills)
        bills[raw + "_block"] = batch({raw: 9}, 1, bills)

    for name, product, stone, deep in (
        ("coal", "coal", 2, 3), ("diamond", "diamond", 2, 3),
        ("emerald", "emerald", 2, 3), ("lapis", "lapis_lazuli", 11, 13),
        ("redstone", "redstone", 7, 8), ("iron", "raw_iron", 2, 3),
        ("copper", "raw_copper", 6, 8), ("gold", "raw_gold", 2, 3),
    ):
        for prefix, host, amount in (("", "cobblestone", stone), ("deepslate_", "cobbled_deepslate", deep)):
            inputs = {product: amount, host: 1}
            if not product.startswith("raw_"):
                inputs["create:experience_nugget"] = 1
            mix("minecraft:" + prefix + name + "_ore", **inputs)
    mix("minecraft:nether_quartz_ore", quartz=3, netherrack=1, **{"create:experience_nugget": 1})
    mix("minecraft:nether_gold_ore", raw_gold=2, netherrack=1)
