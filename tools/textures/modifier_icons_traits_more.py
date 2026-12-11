"""Pixel maps for the Tinkers traits that had no icon left after the first pass (#1733's 2026-12-09 list): the tools of
the field (shears, shovel, hoe), the bones of the skull materials, and a few marks on the shield, sword and boot
(modifier_icons.py; same letters and rules as modifier_icons_art.py)."""
from modifier_icons_shapes import (BONE, BOOT, BOLT, CHEVRONS, DOWN, DROP, FLAME, HEART, HELM, LEAF, LIFE, PEARL, PLUS,
                                   SHIELD, SKULL, SNOW, SPARK, SWORD, UP, on)

SHEARS = """
ss......ss..
sSs....sSs..
.sSs..sSs...
..sSssSs....
...sSSs.....
....ss......
...k..k.....
..kk..kk....
.kk....kk...
kk......kk..
k........k..
"""

SHOVEL = """
.........sss
........sSSs
.......sSSs.
......sSss..
.....ww.....
....ww......
...ww.......
..ww........
.ww.........
ww..........
"""

HOE = """
.....sssss..
....sSSSSs..
.......ww.s.
......ww....
.....ww.....
....ww......
...ww.......
..ww........
.ww.........
ww..........
"""

MORE: dict[str, "str | tuple[str, dict[str, str]]"] = {
    # Worn: what the shield, the boot or the heart answers.
    "barkskin": (on(SHIELD, (LEAF, 3, 3)), {"s": "wood"}),
    "flame_barrier": (on(SHIELD, (FLAME, 4, 3)), {"s": "gold"}),
    "invariant": (on(SHIELD, (PLUS, 3, 3)), {"s": "quartz"}),
    "mithridatism": (on(SHIELD, (DROP, 4, 3)), {"u": "ergot", "s": "silver"}),
    "sturdy": (on(SHIELD, (HELM, 3, 3)), {"s": "stone"}),
    "snow_boots": on(BOOT, (SNOW, 4, 0)),
    "resurrected": on(HEART, (UP, 3, 2)),
    "shell_storage": (on(PEARL, (DOWN, 3, 2)), {"y": "fired_clay"}),
    # Blows: the sword, and what rides on it.
    "charge_attack": on(SWORD, (CHEVRONS, 0, 0)),
    "war_charge": on(SWORD, (BOLT, 0, 0)),
    "revenge": on(SWORD, (LIFE, 0, 0)),
    "frosttouch": on(SWORD, (SNOW, 0, 0)),
    "sharpweight": (on(SWORD, (DOWN, 0, 0)), {"s": "blackened_iron"}),
    "lustrous": (on(SWORD, (SPARK, 0, 0)), {"s": "gold"}),
    # The field's tools.
    "shears": SHEARS,
    "silky_shears": on(SHEARS, (SPARK, 7, 6)),
    "silky_aoe_shears": (on(SHEARS, (SPARK, 7, 6)), {"s": "gold"}),
    "path_maker": SHOVEL,
    "plowing": HOE,
    # The skull materials' bones.
    "decayed_bones": (on(BONE, (SKULL, 0, 7)), {"n": "fired_clay"}),
    "flaming_bones": on(BONE, (FLAME, 0, 6)),
    "magic_bones": (on(BONE, (SPARK, 0, 7)), {"q": "resonance"}),
}
