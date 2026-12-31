"""Original small diagrams for the public edition when source art is private.

Keep registry data and labels. The public export must never redistribute the
port's sprites (see mods/terramity/FORK.md). No mod textures, geometry or
palettes are inputs here. Registered recipe components are preferred where
their icon describes the ingredient, and captioned as such.
"""
from __future__ import annotations

import icons
import models

PRIVATE = "terramity:"
INK = "211d29"
# Shadow, midtone, lit face, accent. Marks are drawn on a 16-pixel grid.
PALETTES = {
    "slate": ("474353", "777185", "c6bcd2", "efcd72"),
    "gold": ("7a482a", "cc8336", "ffe899", "fff7de"),
    "red": ("672a3d", "b94040", "ff925a", "ffe68c"),
    "rose": ("782f59", "da5799", "ffabca", "ffeab7"),
    "moon": ("31365f", "6369a5", "b2c7fa", "fbefa1"),
    "ember": ("482836", "8d4240", "d97547", "ffc956"),
    "violet": ("492751", "954a95", "ce86ea", "ffdc89"),
    "green": ("20544f", "278b7c", "83d697", "ffdd6c"),
    "ice": ("264566", "327b9d", "7bdef1", "faf9cb"),
}

# 'o' outline, 's' shadow, 'm' midtone, 'h' highlight, '*' spark, '#' white.
MARKS = {
    "gnome": (
        ".......oo", "......ohmo", ".....ohmmo", "....ohmmso", "...ohmmmso", "..ohhmmmmso",
        ".ohhhmmmmmsso", ".oooooooooooo", "..om*osso*mo", "..ohm****hmo", "..ohhhmmhhmo",
        "...ohhhhhmo", "..ohmommosmo", ".ohhhoooommso", ".oooooooooooo"),
    "cap": (".......ooo", "......ohmso", ".....ohmso", "....ohmmmo", "...ohhmmmso",
            "..ohhmmmmso", ".ohhmmmmmmsso", "ohhhhhhhmmmso", "ossssssssssso", ".ooooooooooo"),
    "lock": ("...oooooo", "..ohhhhmm o".replace(" ", ""), ".ohmosssomo", ".ohso...oso", ".ohso...oso",
             "oooooooooooo", "ohhmmmmmmmso", "ohmmm**mmmso", "ohmm*oo*mmso", "ommm*oo*mmso",
             "ommmmoommmso", "osssssssssso", "oooooooooooo"),
    "key": (".........ooo", "........o*hmo", ".......o*ooso", ".......oh.oso", "......ohhmsso",
            ".....ohmsooo", "....ohmso", "...ohmso", "..ohmso", ".ohhmso", "ohmsooo", "omsho", ".ooo"),
    "spikes": ("......o", ".....oho", "..o..oho..o", ".oho.ohmo.oho", ".ohmoohmoohmo",
               ".ohmoohmoohmo", "ohhmoohmsohmso", "ohmsohmmsohmso", "ossoommsoomsso",
               "oooooooooooooo", "ohhhmmmmmmmmso", "oooooooooooooo"),
    "drop": (".....o", "....omo", "....omo", "...ohmso", "..ohmmmso", "..ohmmmso", ".ohhmmmmso",
             "ohhmmmmmmso", "oh*mmmmmmso", "ohmmmmmmmso", ".ommmmmmso", "..ossssso", "...ooooo"),
    "bud": (".....o", "..o.omo..o", ".ohohmsoho", ".ohhhmmhmo", "..ohhhmso", "...o***o",
            "....omo..ooo", ".oo.omo.ohmo", "ohmoohoomos", ".ohmmmmso", "..oosmo", "....oso", "....ooo"),
    "wisp": ("......o", ".....omo", "..o.ohmso..o", ".ohoohmmsooho", "ohhhhmmmmmmo", "ohhmmmmmmso",
             ".ohmoommomo", ".ohm**mm*mo", "..ohmmmmso", "...ohmso", "...omso", "..oso", "..oo"),
    "sentinel": (".....oo", ".oo.o**o.oo", ".ohoohhooho", "ohhhmmmmmmso", "ohmssssssmso", "ohso****osso",
                 ".omssoossso", ".ommmhhmmso", "osohhmmmmsoso", "ohoommmmssoho", "ooo.oooooo.oo",
                 "..ohmo.ohmo", "..oooo.oooo"),
    "beast": ("..oooo.oooo", ".ohhmo.ohhmo", "ohhhmooommmso", "ohhmmmmmmmmso", "ohmmmooommmso",
              "ommoohhmoooso", "oss*ohhmo*sso", "oossooooossoo", ".oh********o", ".oh*oo**oo*o", "..om******o",
              "...ooooooo"),
    "barrel": (".........ooo", "........ohhmo", ".......ohosso", "......ohmmso", ".....ohmmso", "....ohmmso",
               "..ooohmso", ".ohhmmoo", "ohhhmmooo", "ommo**omso", "osso**osso", "..oooooo", ".ohmmmmso", ".oooooooo"),
    "bolt": (".......ooo", "......ohho", ".....ohhmo", "....ohhmo", "...ohhmo", "..ohhmmoooo",
             ".ohh*******o", ".ooooommmmo", "....ohmmmo", "....ohmmo", "...ohmmo", "..ohmmo", "..omo", "..oo"),
    "jewel": (".....oo", "....o#mo", "...o#hhmo", "..o#hhhmm o".replace(" ", ""), ".ohhhhmmsso", "ohhhhmmmssso",
              "ommmhhmsssso", ".ommmhmssso", "..ommhmsso", "...omhmso", "....omso", ".....oo"),
    "vein": (".........*...", "..h.....**...", ".h*h..m..*...", "..h...mh.....", ".....mhh..mm.", "..mm.h*m..hm.",
             "..hh*hm..mm..", "...hm...mm...", ".....mhh.....", "...mm.hh..h..", "..hh.m...h*h.", ".....m....h.."),
    "window": ("oooooooooooo", "ohhhhhhhhhmo", "ohsoooooooso", "ohso.h..hoso", "ohsoh..h.oso", "ohso..h..oso",
               "ohso.h..hoso", "ohso...h.oso", "ohso..h..oso", "ohsoooooooso", "ohmmmmmmmso", "oooooooooooo"),
    "star": (".....o", "..o.o#o....*", ".ohoh#ho..*#*", "..ohh#hho..*", ".ohh###hho", "ohh#####hho", ".ohh###hho",
             "..ohh#hho", "...oh#ho..o", ".*..o#o..oho", "*#*..o....o", ".*"),
    "fairy": ("......oo", ".oo..o**o..oo", "ohhooohhoooho", "ohhhohmmohhho", ".ohhhoooohho", "..ommh*hmmo",
              "...ooh*hoo", ".ohhohmsohho", ".omohhmmsomo", "..oohmmmsoo", "....ooooo", "...*..o..*"),
    "gate": ("oo..oooo..oo", "ohoohhmmoomo", "ohhhmmmmmmso", "ohmoooooomso", "ohmo.**.omso",
             "ohmo****omso", "ohmo.**.omso", "ohmo....omso", "ohmo....omso", "ommo....omso", "osso....osso",
             "oooooooooooo"),
    "flame": (".....o", "....omo", "....omo", "..o.ohmo", ".omoohmso", ".ohhohmso.o", "ohhh*hmsoomo",
              "ohh**hhmmmso", "oh*##**hmmso", "om*###*hmmso", ".om*#*hmmso", "..osmmmmso", "....oooo"),
}

ILLUSTRATIONS = {
    "gnome_statue": "gnome slate", "golden_gnome_statue": "gnome gold", "red_gnome_hat_helmet": "cap red",
    "guardians_padlock": "lock gold", "spire_keyhole": "lock slate block", "spire_key": "key moon",
    "spikes": "spikes slate", "stygian_blood": "drop red", "stygian_blood_bucket": "drop violet",
    "stygian_bud": "bud red", "cave_gnome": "gnome green", "royal_gnome": "gnome violet", "gob": "gnome red",
    "dungeon_effigy": "sentinel slate", "dungeon_sentry": "sentinel gold", "stygian_soul": "wisp rose",
    "trial_guardian": "sentinel moon", "super_sniffer": "beast green", "ultra_sniffer": "beast ice",
    "moondrill_cannon": "barrel moon", "battery": "bolt gold block", "moonstone_rock": "jewel moon",
    "chthonic_crystal_block": "jewel ice block", "brimslag": "vein ember block", "chthonic_lamp": "flame ice block",
    "one_way_stone": "window slate", "permeable_one_way_stone": "window ice",
    "fairy_dust": "star rose", "pink_fairy": "fairy rose", "igneostone": "vein slate block",
    "moonstone": "vein moon block", "polished_igneostone": "vein violet block",
    "polished_igneostone_button": "jewel slate", "amethyst_block": "jewel violet block",
}
# These recipes have a distinctive ingredient already illustrated on its own page.
COMPONENTS = {
    "accursed_lamp": ("minecraft:redstone_torch", "Signal Torch"),
    "omen_lamp": ("minecraft:lantern", "Lantern"),
    "soul_lamp": ("minecraft:soul_lantern", "Soul Lantern"),
    "fairystone": ("minecraft:stone", "Stone"),
    "reinforced_blackstone": ("minecraft:polished_blackstone", "Polished Blackstone"),
}


def symbol(mark: tuple[str, ...], colors: tuple[str, ...], block: bool) -> bytes:
    """An original pictogram, optically centered on the inventory grid."""
    scale = dict(zip("osmh*#", (INK, *colors, "fff7de")))
    width = max(map(len, mark))
    left, top = (16 - width) // 2, (16 - len(mark)) // 2
    pixels = bytearray()
    for y in range(16):
        for x in range(16):
            color = "."
            if top <= y < top + len(mark):
                row = mark[y - top]
                if left <= x < left + len(row):
                    color = row[x - left]
            if block and color == ".":
                color = "o" if min(x, y, 15 - x, 15 - y) == 0 else "s"
            pixels += bytes.fromhex(scale[color] + "ff") if color != "." else bytes(4)
    return icons.encode((16, 16, pixels))


def public_symbols(tex, captions, item):
    """Return specs keyed by inventory or mob ID, with an explicit infobox caption."""
    result = {}
    for name, description in ILLUSTRATIONS.items():
        shape, palette, *options = description.split()
        key = PRIVATE + name
        texture = "wiki:figure/" + name
        tex[texture] = symbol(MARKS[shape], PALETTES[palette], "block" in options)
        result[key] = {"b": [texture, texture]} if options else {"i": texture}
        captions[key] = "Wiki illustration"
    for name, (component, label) in COMPONENTS.items():
        key = PRIVATE + name
        if spec := item(component):
            result[key] = spec
            captions[key] = label + " (ingredient)"
    return result


# Generic masonry sketches for members of the private stone families.
# Registry names provide the shape. All patterns and geometry are original.
MASONRY = {
    "igneostone": "violet", "moonstone": "moon",
    "reinforced_blackstone": "slate", "reinforced_red_nether": "red",
}


def masonry_pattern(name: str, palette: str) -> bytes:
    dark, base, light, glint = PALETTES[palette]
    pixels = bytearray()
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if "brick" in name:
                joints = (x + 4 * (y // 4)) % 8
                color = INK if y % 4 == 3 or not joints else light if y % 4 == 0 else base
            elif "tile" in name:
                color = INK if x % 8 == 0 or y % 8 == 0 else light if x % 8 == 1 or y % 8 == 1 else base
            elif "pillar" in name:
                color = dark if x % 5 == 0 else light if x % 5 == 1 else base
                if "rune" in name and 5 <= y <= 10 and (x == 7 or abs(x - 7) == 10 - y):
                    color = glint
            elif "chiseled" in name:
                color = light if abs(x - 8) + abs(y - 8) in (3, 6) else dark if edge < 2 else base
            elif "polished" in name:
                color = dark if not edge else light if x + y in (7, 8, 16) else base
            else:
                color = (base, dark, base, light, base, base)[((x // 3) * 5 + y // 3 + (x + y) // 4) % 6]
            pixels.extend(bytes.fromhex(color + "ff"))
    return icons.encode((16, 16, pixels))


def masonry(rid: str, textures: dict, quads: dict) -> dict | None:
    if not rid.startswith(PRIVATE):
        return None
    name = rid[len(PRIVATE):]
    palette = next((v for k, v in MASONRY.items() if k in name), None)
    if not palette:
        return None
    key = "wiki:figure/masonry/" + name
    if key not in quads:
        def box(low, high):
            return {"from": low, "to": high,
                    "faces": {face: {"texture": key} for face in ("up", "north", "east", "west", "south")}}
        if name.endswith("_stairs"):
            parts = [box([0, 0, 0], [16, 8, 16]), box([0, 8, 8], [16, 16, 16])]
        elif name.endswith("_slab"):
            parts = [box([0, 0, 0], [16, 8, 16])]
        elif name.endswith("_wall"):
            parts = [box([4, 0, 4], [12, 16, 12]), box([0, 0, 5], [4, 13, 11]), box([12, 0, 5], [16, 13, 11])]
        elif name.endswith("_pressure_plate"):
            parts = [box([1, 0, 1], [15, 1, 15])]
        else:
            parts = [box([0, 0, 0], [16, 16, 16])]
        textures[key] = masonry_pattern(name, palette)
        quads[key] = models.java_quads(parts, lambda ref: ref, depth=True)
    return {"q": key}
