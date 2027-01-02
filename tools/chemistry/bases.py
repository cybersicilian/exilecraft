"""Vanilla feedstocks outside the crafting grid."""
from timber import batch


def extend(bills):
    def put(name, row):
        key = "minecraft:" + name
        if not row or key in bills:
            raise ValueError("invalid feedstock " + key)
        bills[key] = row

    def trace(name, source, n=1, **extra):
        row = {s: x*n for s, x in bills["minecraft:" + source].items()}
        for s, x in extra.items():
            row[s] = row.get(s, 0) + x
        put(name, row)

    put("armadillo_scute", dict(C=128, H=192, O=48, N=32, S=2))
    trace("feather", "string")
    trace("spider_eye", "egg")
    trace("glow_ink_sac", "ink_sac", Ca=160, P=96, Px=32)
    trace("enchanted_golden_apple", "golden_apple", Rs=128)
    trace("creeper_head", "bone", 4)
    trace("wither_skeleton_skull", "bone", 4, Rs=128)
    trace("soul_sand", "sand", Rs=64)
    trace("soul_soil", "dirt", Rs=64)
    trace("prismarine_crystals", "prismarine_shard", 2)
    trace("mangrove_roots", "mangrove_planks", N=8)
    trace("warped_fungus", "warped_planks")
    trace("vine", "fern")
    trace("moss_block", "fern", 4)
    trace("wet_sponge", "kelp", 4, H=2000, O=1000)
    trace("sponge", "kelp", 4)
    put("disc_fragment_5", dict(C=64, H=96, Cl=32))
    put("sculk_sensor", dict(Rs=128))
    put("echo_shard", dict(Rs=32))
    put("nether_star", dict(Rs=1024))
    put("ghast_tear", dict(Rs=32, H=256, O=128, Na=8, Cl=8))
    put("gunpowder", dict(K=64, N=64, O=192, C=64, S=64))
    put("nautilus_shell", dict(Ca=256, C=256, O=768))
    trace("heart_of_the_sea", "nautilus_shell", Px=128)
    trace("shulker_shell", "nautilus_shell", Nl=128)
    trace("ender_pearl", "nautilus_shell", Nl=64)
    # A plain rocket is the minimum flight recipe divided among three.
    put("firework_rocket", batch({"minecraft:paper": 1, "minecraft:gunpowder": 1}, 3, bills))
    for stage in ("", "exposed_", "weathered_", "oxidized_"):
        trace(stage + "copper_door", "copper_ingot", 2)
        trace(stage + "copper_trapdoor", "copper_ingot", 3)
