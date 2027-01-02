"""Food, crops and their containers. Fluid quantities use millibuckets."""
from fractions import Fraction
from timber import batch


def extend(bills):
    def key(name):
        return name if ":" in name else "minecraft:" + name

    def put(name, row):
        if not row or key(name) in bills and bills[key(name)] != row:
            raise ValueError("missing or conflicting food stock " + name)
        bills[key(name)] = row

    def mix(name, count=1, **inputs):
        put(name, batch({key(k): n for k, n in inputs.items()}, count, bills))

    def fill(name, container, contents, volume):
        mix(name, **{container: 1, contents: volume})

    # Three sucrose portions per milled cane or bottle of honey.
    mix("sugar", **{"chemlib:sucrose": 8})
    mix("sugar_cane", sugar=3, paper=4)
    mix("fluid/create:honey", 250, sugar=3, **{"fluid/minecraft:water": 64})
    mix("fluid/create:flowing_honey", **{"fluid/create:honey": 1})
    mix("honey_block", **{"fluid/create:honey": 1000})
    fill("honey_bottle", "glass_bottle", "fluid/create:honey", 250)
    fill("create:honey_bucket", "bucket", "fluid/create:honey", 1000)
    mix("honeycomb_block", honeycomb=4)
    # The milk stays in the cake. Its three iron buckets are returned.
    # Per bucket: water, lactose, protein and calcium phosphate.
    milk = dict(C=120, H=2032, O=1012, N=8, P=2, S=8, Ca=3)
    put("fluid/minecraft:milk", {s: Fraction(n, 1000) for s, n in milk.items()})
    mix("fluid/minecraft:flowing_milk", **{"fluid/minecraft:milk": 1})
    fill("milk_bucket", "bucket", "fluid/minecraft:milk", 1000)
    put("egg", dict(C=128, H=320, O=128, N=24, Ca=32, P=4, S=4))
    mix("create:wheat_flour", **{"chemlib:starch": 12, "chemlib:protein": 4})
    mix("wheat", wheat_seeds=1, **{"create:wheat_flour": 3})
    mix("hay_block", wheat=9)
    # Splashing has no measured water debit. Credit only dry solids throughout.
    mix("create:dough", **{"create:wheat_flour": 1})
    mix("bread", **{"create:dough": 1})
    mix("cookie", 8, wheat=2, cocoa_beans=1)
    mix("cake", wheat=3, sugar=2, egg=1, **{"fluid/minecraft:milk": 3000})

    for name in ("apple", "carrot", "potato", "melon_slice", "pumpkin", "brown_mushroom", "red_mushroom"):
        put(name, dict(C=192, H=448, O=224, N=8))
    mix("baked_potato", potato=1)
    mix("pumpkin_seeds", 8, pumpkin=1)
    mix("carved_pumpkin", 2, pumpkin=1)
    mix("jack_o_lantern", carved_pumpkin=1, torch=1)
    mix("pumpkin_pie", pumpkin=1, sugar=1, egg=1)
    mix("melon", melon_slice=9)
    mix("melon_seeds", melon_slice=1)
    mix("golden_apple", apple=1, gold_ingot=8)
    mix("golden_carrot", carrot=1, gold_nugget=8)
    mix("glistering_melon_slice", melon_slice=1, gold_nugget=8)
    mix("create:honeyed_apple", apple=1, **{"fluid/create:honey": 250})
    mix("carrot_on_a_stick", fishing_rod=1, carrot=1)
    put("dried_kelp", dict(C=96, H=160, O=80, N=8, Mg=2))
    mix("dried_kelp_block", dried_kelp=9)
    mix("kelp", dried_kelp=1, **{"fluid/minecraft:water": 64})

    for animal in ("beef", "porkchop", "mutton", "chicken", "rabbit", "cod", "salmon"):
        cooked = "cooked_" + animal
        tissue = dict(C=192, H=320, O=96, N=48, P=4, S=4)
        if animal == "rabbit":
            tissue["Nl"] = 4
        put(cooked, tissue)
        mix(animal, **{cooked: 1, "fluid/minecraft:water": 128})
    mix("mushroom_stew", bowl=1, brown_mushroom=1, red_mushroom=1)
    mix("rabbit_stew", bowl=1, cooked_rabbit=1, baked_potato=1, carrot=1, brown_mushroom=1)
    mix("beetroot_soup", bowl=1, beetroot=6)
    # Create's dough-and-lime recipe supplies no exotic element. Retain
    # the dough substrate and discard spent tint as for other colorings.
    mix("slime_ball", **{"create:dough": 1})
    mix("slime_block", slime_ball=9)
    mix("lead", 2, slime_ball=1, string=4)
    mix("sticky_piston", slime_ball=1, piston=1)
    mix("magma_cream", slime_ball=1, blaze_powder=1)
    mix("magma_block", magma_cream=4)
