"""Vanilla mixed fibre feedstocks and plank-tag recipes."""
from fractions import Fraction

from timber import BOARD, SAWN, WHOLE, batch, fibre


def extend(bills):
    def put(name, row):
        key = "minecraft:" + name
        if not row or key in bills and bills[key] != row:
            raise ValueError("missing or inconsistent stock " + key)
        bills[key] = row

    def mix(name, count=1, **inputs):
        put(name, batch({"minecraft:" + k: v for k, v in inputs.items()}, count, bills))

    # Per board, retain four N in plant tissue or eight N and two S in fungal
    # tissue. Sticks and generic tools retain only the common cellulose.
    for wood in ("cherry", "bamboo", "crimson", "warped"):
        fungal = wood in ("crimson", "warped")

        def tissue(size):
            row = fibre(size)
            row["N"] = Fraction(size * (8 if fungal else 4), BOARD)
            if fungal:
                row["S"] = Fraction(size * 2, BOARD)
            return row

        for shape in ("planks", "stairs", "fence", "slab"):
            put(wood + "_" + shape, tissue(BOARD // 2 if shape == "slab" else BOARD))
        if wood == "bamboo":
            # Two stalks make one stick. A block binds nine stalks and
            # provides two planks after stripping and trimming.
            put("bamboo", tissue(BOARD // 4))
            mix("bamboo_block", bamboo=9)
            put("stripped_bamboo_block", tissue(2 * BOARD + 8))
            for suffix in ("", "_stairs", "_slab"):
                put("bamboo_mosaic" + suffix, tissue(BOARD // 2 if suffix == "_slab" else BOARD))
            mix("scaffolding", 6, bamboo=6, string=1)
        else:
            for shape in (("stem", "hyphae") if fungal else ("log", "wood")):
                put(wood + "_" + shape, tissue(WHOLE))
                put("stripped_" + wood + "_" + shape, tissue(SAWN))

    for wood in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
                 "cherry", "bamboo", "crimson", "warped"):
        board = wood + "_planks"
        mix(wood + "_button", **{board: 1})
        mix(wood + "_pressure_plate", **{board: 2})
        mix(wood + "_sign", 3, stick=1, **{board: 6})
        mix(wood + "_fence_gate", stick=4, **{board: 2})
        fungal = wood in ("crimson", "warped")
        stem = "stem" if fungal else "block" if wood == "bamboo" else "log"
        mix(wood + "_hanging_sign", 6, chain=2, **{"stripped_" + wood + "_" + stem: 6})
        if not fungal:
            boat = "raft" if wood == "bamboo" else "boat"
            mix(wood + "_" + boat, **{board: 5})
            mix(wood + "_chest_" + boat, chest=1, **{wood + "_" + boat: 1})

    for tool, boards in (("sword", 2), ("hoe", 2), ("shovel", 1), ("pickaxe", 3), ("axe", 3)):
        mix("wooden_" + tool, oak_planks=boards, stick=1 if tool == "sword" else 2)
    mix("loom", oak_planks=2, string=2)
    mix("grindstone", oak_planks=2, stone_slab=1, stick=2)
    mix("crafting_table", oak_planks=4)
    mix("bowl", 4, oak_planks=3)
    mix("composter", oak_slab=7)
