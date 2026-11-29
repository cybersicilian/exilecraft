"""Placeholder 16x16 item textures for the hand-made bindings: plant fibre, cordage, bark strip, rawhide strip.

Run from the repo root: python3 mods/exile-tinkers/tools/gen_binding_textures.py
Four-shade palettes in the style of the loose rock textures (dark outline, two mids, one highlight). Replace with
real art when the art pipeline reaches them.
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "../src/main/resources/assets/exile_tinkers/textures/item")

PAL = {
    # grass greens, a little dried: between vanilla short grass and the vine palette
    "plant_fibre": [(38, 61, 24), (64, 99, 37), (96, 134, 52), (139, 168, 82)],
    # straw cordage, the cordage material colour B9A062
    "cordage": [(59, 48, 26), (127, 106, 61), (185, 160, 98), (214, 192, 131)],
    # oak bark browns, the bark material colour 6B4F2F
    "bark_strip": [(34, 24, 13), (58, 42, 23), (107, 79, 47), (133, 102, 63)],
    # untanned hide, the rawhide material colour C9A27E
    "rawhide_strip": [(74, 51, 36), (143, 106, 77), (201, 162, 126), (226, 195, 162)],
}

# 0 transparent, 1..4 palette shades (outline, dark, mid, light)
SHAPES = {
    # a loose hank of long blades, bent at the top
    "plant_fibre": [
        "................",
        ".........1......",
        "........141.....",
        "...1...1431.1...",
        "..141..1321141..",
        "..1431.13211431.",
        "...1321132113321",
        "....132113213321",
        ".....1321332131.",
        "......13332131..",
        "......1333231...",
        ".....13323231...",
        ".....1323131....",
        "....13231.1.....",
        "....1231........",
        ".....11.........",
    ],
    # a coil of twisted cord
    "cordage": [
        "................",
        ".....111111.....",
        "...1134343411...",
        "..134211112431..",
        ".13421....12431.",
        ".1421.1111.1241.",
        "1341.134431.1431",
        "1421.142241.1241",
        "1341.134431.1431",
        ".1421.1111.1241.",
        ".13421....12431.",
        "..134211112431..",
        "...1134343411...",
        ".....111111.4...",
        "............41..",
        ".............1..",
    ],
    # a curled strip of bark, rough outside, pale inside
    "bark_strip": [
        "................",
        "............111.",
        "..........11341.",
        ".........13231..",
        "........132321..",
        ".......1323241..",
        "......13232341..",
        ".....132323441..",
        "....1323234411..",
        "...13232344 1...",
        "..1323234411....",
        ".132323441......",
        ".12323441.......",
        "1323441.........",
        "13341...........",
        "111.............",
    ],
    # a knotted strip of hide
    "rawhide_strip": [
        "................",
        "..11............",
        ".1341...........",
        ".13431..........",
        "..13431.........",
        "...13431........",
        "....134311......",
        ".....1344311....",
        "......1322231...",
        "......1322231...",
        ".......1344311..",
        "........113431..",
        "..........13431.",
        "...........1341.",
        "............131.",
        ".............1..",
    ],
}

for name, rows in SHAPES.items():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row[:16]):
            if c.isdigit():
                img.putpixel((x, y), PAL[name][int(c) - 1] + (255,))
    img.save(os.path.join(OUT, name + ".png"))
    print("wrote", name)
