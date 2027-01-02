"""Piece accounting for 1.21.1. Feedstocks use game units, not real-world gram weights."""
from fractions import Fraction
import json
from pathlib import Path
from balance import positive
from timber import batch
from finishes import COLORS

CUTS = Path(__file__).with_name("stonecutting.json")


def cuts(bills, routes):
    """Solve one-to-many transformations, checking paths even after reaching a product."""
    pending = list(routes)
    while pending:
        deferred = []
        for source, product, count in pending:
            if source not in bills:
                deferred.append((source, product, count))
                continue
            candidate = {s: Fraction(n, positive(count)) for s, n in bills[source].items()}
            if product in bills:
                if any(n > candidate.get(s, 0) for s, n in bills[product].items()):
                    raise ValueError(f"unpaid cut {source} -> {product}")
            else:
                bills[product] = candidate
        if len(deferred) == len(pending):
            break
        pending = deferred
    return pending


def extend(bills):
    def key(name):
        return name if ":" in name else "minecraft:" + name

    def put(name, row):
        k = key(name)
        if not row or any(n <= 0 for n in row.values()) or k in bills and bills[k] != row:
            raise ValueError("invalid or conflicting stock " + k)
        bills[k] = row

    def mix(name, count=1, **ingredients):
        put(name, batch({key(k): n for k, n in ingredients.items()}, count, bills))

    def units(name, source, count=1):
        mix(name, **{source: count})

    def trace(name, source, **extra):
        row = bills[key(source)].copy()
        for symbol, amount in extra.items():
            row[symbol] = row.get(symbol, 0) + amount
        put(name, row)

    # Mechanical and grid routes. The sand and gravel in a
    # concrete batch are retained. Pigment is a spent finishing input.
    mix("diorite", 2, cobblestone=2, quartz=2)
    mix("andesite", 2, diorite=1, cobblestone=1)
    mix("granite", diorite=1, quartz=1)
    units("calcite", "chemlib:calcium_carbonate", 1024)
    units("pointed_dripstone", "chemlib:calcium_carbonate", 256)
    units("dripstone_block", "pointed_dripstone", 4)
    units("smooth_sandstone", "sandstone")
    units("smooth_quartz", "quartz_block")
    trace("red_sand", "sand", Fe=256, O=384)
    units("red_sandstone", "red_sand", 4)
    units("smooth_red_sandstone", "red_sandstone")
    units("mossy_cobblestone", "cobblestone")
    units("mossy_stone_bricks", "stone_bricks")
    # Regional rocks may be cut back to cobble. Preserve the host plus inclusions.
    trace("deepslate", "stone", Fe=128, Mg=128, O=256)
    units("cobbled_deepslate", "deepslate")
    trace("basalt", "stone", Fe=256, Mg=256, O=512)
    units("smooth_basalt", "basalt")
    units("polished_basalt", "basalt")
    units("blackstone", "basalt")
    units("tuff", "stone")
    trace("end_stone", "stone", Nl=64)
    units("crying_obsidian", "obsidian")
    # One quarter of a water block per snowball.
    put("snowball", {"H": 500, "O": 250})
    units("snow_block", "snowball", 4)
    units("mud", "dirt")
    units("packed_mud", "mud")
    units("mud_bricks", "packed_mud")
    # Cotton/silk substitutions still have to pay for all retained fibres.
    units("string", "chemlib:keratin", 8)
    units("cobweb", "string", 9)
    mix("ladder", 3, stick=7)
    mix("barrel", oak_planks=6, oak_slab=2)
    mix("cauldron", iron_ingot=7)
    # 32 hydroxyapatite units and eight glycine residues in the collagen.
    put("bone_meal", dict(Ca=160, P=96, O=424, H=56, C=16, N=8))
    # Milling can recover six meal plus white pigment in one operation.
    units("bone", "bone_meal", 7)
    units("bone_block", "bone_meal", 9)
    for color in COLORS:
        units(color + "_wool", "string", 4)
        mix(color + "_carpet", 3, **{color + "_wool": 2})
        mix(color + "_concrete_powder", 8, sand=4, gravel=4)
        units(color + "_concrete", color + "_concrete_powder")
    # Ore concentrates. Raw storage blocks compact nine pieces, never nine ores.
    trace("raw_iron", "iron_ingot", O=1536)
    trace("raw_gold", "gold_ingot", Ag=128)
    trace("raw_copper", "copper_ingot", Fe=1024, S=2048)
    for metal in ("iron", "gold", "copper"):
        units(f"raw_{metal}_block", f"raw_{metal}", 9)
    put("emerald", {"Be": 768, "Al": 512, "Si": 1536, "O": 4608})
    put("lapis_lazuli", {"Na": 384, "Ca": 128, "Al": 384, "Si": 384, "O": 1536, "S": 128})
    put("redstone", {"Hg": 128, "S": 128, "Fg": 32})
    put("glowstone_dust", {"Ca": 160, "P": 96, "Px": 32})
    units("glowstone", "glowstone_dust", 4)
    for material, source in (("redstone", "redstone"), ("lapis", "lapis_lazuli"), ("emerald", "emerald")):
        units(material + "_block", source, 9)
    mix("redstone_lamp", redstone=4, glowstone=1)
    mix("redstone_torch", redstone=1, stick=1)
    mix("torch", 4, stick=1, charcoal=1)
    mix("lantern", iron_nugget=8, torch=1)
    put("prismarine_shard", dict(Si=256, O=512, Px=8))
    for name, n in (("prismarine", 4), ("prismarine_bricks", 9), ("dark_prismarine", 8)):
        units(name, "prismarine_shard", n)
    put("chorus_fruit", dict(Nl=32, C=384, H=640, O=320, N=8))
    units("popped_chorus_fruit", "chorus_fruit")
    units("purpur_block", "popped_chorus_fruit")
    put("netherrack", dict(Si=768, O=1728, Fe=128, S=128))
    units("nether_brick", "netherrack")
    units("nether_bricks", "nether_brick", 4)
    put("nether_wart", dict(C=384, H=640, O=320, N=16, S=8))
    mix("red_nether_bricks", nether_wart=2, nether_brick=2)
    # Track the copper substrate through weathering. Cut waxed pieces
    # split the coating on the original block in proportion to yield.
    put("honeycomb", dict(C=736, H=1472, O=32))
    for name in ("copper_block", "exposed_copper", "weathered_copper", "oxidized_copper"):
        units(name, "copper_block")
        mix("waxed_" + name, honeycomb=1, **{name: 1})
    missing = cuts(bills, json.loads(CUTS.read_text())["routes"])
    if missing:
        raise ValueError(f"unresolved stonecutting inputs: {missing[:3]}")
