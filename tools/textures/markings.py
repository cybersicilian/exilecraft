"""Markings on named parts of a packed rig. Patterns read nose to tail on either flank.

A dot leaves the underlying hide alone. A stroke picks a local dye, keeping some of the
painter's light and grain. Paint before palette reduction, never on empty or emissive texels.
"""
from __future__ import annotations

import numpy as np

from entity_sheet import regions
from geo_paint import size


class Coat:
    def __init__(self, geo: dict, base: np.ndarray, glow: np.ndarray, colours: str):
        self.bones = {b["name"]: b.get("cubes", []) for b in geo["bones"]}
        self.k = base.shape[1] // geo["description"]["texture_width"]
        self.base, self.glow = base, glow
        self.inks = [np.array(list(bytes.fromhex(c))) for c in colours.split()]

    def mark(self, part: str, side: str, rows: str, index: int = 0, step: int = 1) -> None:
        """Centre a pixel motif. Step is model pixels per stitch, independent of sheet density."""
        cube = self.bones[part][index]
        u, v = (round(x * self.k) for x in cube["uv"])
        faces = regions((u, v, *size(cube, self.k)))
        grid = np.array([list(row) for row in rows.split()])
        grid = grid.repeat(step * self.k, 0).repeat(step * self.k, 1)
        h, w = grid.shape
        for face in ("east", "west") if side == "flanks" else (side,):
            x, y, fw, fh = faces[face]
            if w > fw or h > fh:
                raise ValueError(f"{part}[{index}] {face}: {w}x{h} exceeds {fw}x{fh}")
            x, y = x + (fw - w) // 2, y + (fh - h) // 2
            skin = self.base[y:y+h, x:x+w]
            visible = (skin[..., 3] != 0) & (self.glow[y:y+h, x:x+w, 3] == 0)
            pattern = grid[:, ::-1] if face == "east" else grid
            for symbol in set(rows) - {" ", "."}:
                pixels = visible & (pattern == symbol)
                old = skin[pixels, :3].astype(np.uint16)
                skin[pixels, :3] = (old + 3 * self.inks[int(symbol)]) // 4


# Ink, light, accent. Cold cave species carry broken chains, the sunlit ones continuous stripes.
SKINKS = {"wall_skink": "17382f e3e6a0 92bb58", "canyon_leaper": "5e281c ffd596 e46f32",
          "gloom_skink": "100c20 eac9ff 9455c4"}
TOADS = {"tadshoal": "153a36 d5ed99 69c6a2", "gulpjaw": "362c18 fde39d b88a3d",
         "sump_matron": "10272a ffe694 dc763c"}
COATS = {"moonram": "352d35 fff4d4 9e8668", "ringhorn": "191c32 d7faff 7183a2",
         "reedmare": "132f32 d1e9b3 81b66a", "dronehorn": "211831 eddcff aa90e1",
         "gloamhound": "090713 b19490 675266", "whiteout": "20405d fffff2 7ab6cd"}
BOSSES = {"selenarch": "112331 d7eadf 539b9e", "splinter_matriarch": "170e27 f6dafa b581e2"}


def skink(c: Coat, name: str) -> None:
    c.mark("head", "flanks", ".22. 0000 1111 ....")
    c.mark("head", "north", ".222. 0...0 .111.", 1)
    c.mark("head", "top", ".222. 2...2 .0.0. .....", 1)
    bar = {"wall_skink": "..00. 00000 11111 ...22", "canyon_leaper": ".022. ..00. 1..01 .11..",
           "gloom_skink": ".202. 00100 .202. ....."}[name]
    for i in range(3):
        c.mark("body", "flanks", bar, i)
        c.mark("body", "top", {"wall_skink": "10..01 10..01 10..01 10..01 10..01",
                               "canyon_leaper": ".2..2. 02..20 10..01 .1001. ..11..",
                               "gloom_skink": ".2..2. 21..12 .2..2. 00..00 ......"}[name], i)
        c.mark("body__band", "top", "10..01 10..01" if name == "wall_skink" else "2....2 .2..2.", i)
    for part, top, side in (("tail", ".... 0000 2002 1221 .... 0000", ".02..0 .002.0 .012.0 ......"),
                            ("tail_mid", "222 ... 000 202 121", "2.022 2.001 ..0.."),
                            ("tail_tip", ".. 00 22 11 11", ".0211 .02..")):
        c.mark(part, "top", top)
        c.mark(part, "flanks", side)


def mirejaw(c: Coat, name: str) -> None:
    # Paired nostrils and a notched lip. The moving jaw and tongue keep their own colours.
    c.mark("head", "north", {"tadshoal": "2.0.....0.2 2200...0022 11111111111",
                              "gulpjaw": ".00.....00. 20002.20002 11..111..11",
                              "sump_matron": "2.0..1..0.2 20002120002 1212...2121"}[name])
    c.mark("head", "flanks", "2200022 2202002 111..11" if name == "sump_matron" else "..000.. .002200 111..11")
    c.mark("head__back", "top", {"tadshoal": ".2...2. .12.21. ..121.. ...2... ...2...",
                                "gulpjaw": ".00..0. .02.02. ..0.0.. .0...00 .20..20",
                                "sump_matron": "2..1..2 12.2.21 .22222. ..020.. ...1..."}[name])
    c.mark("body__back", "top", {"tadshoal": ".2....2. .12..21. ..1221.. ...22... ..2..2.. .12..21. .2....2.",
                                "gulpjaw": ".00..00. 002..020 .0...00. ...00... .0.02.00 020...02 .0....0.",
                                "sump_matron": "10....01 020..020 .120021. ..1221.. .02..20. 12....21 2......2"}[name])
    for i in (0, 1):
        c.mark("body", "flanks", ".00.. 0220. 0210. .00.. 1..11 .11..", i)
    for eye in (0, 1):
        c.mark("eyes__skin", "flanks", ".11 000 022", eye)
        c.mark("eyes__skin", "top", "111 .2. .0.", eye)
    if name == "tadshoal":
        c.mark("tail__back", "flanks", "..22.. .21.2. .1..2. .2...2 ..2..2 ...22. ...1..")
    else:
        for side in ("l", "r"):
            c.mark("leg_" + side + "2", "flanks", "..0..00 .02.00. 02..02. 2..02..")


def beast(c: Coat, name: str) -> None:
    if name in ("moonram", "ringhorn"):
        c.mark("head", "north", ".21112. 0.111.0 00.1.00 ...1... ..212.. ....... .......")
        c.mark("head", "north", "..1.. .212. .111. 0...0 .....", 1)
        c.mark("body", "flanks", "..11..11. .1..11..1 ......... .2...22.. 212.2112. 22..22... 0..20..22 .00..002. ...00....", 0)
        for i in range(10 if name == "moonram" else 12):
            c.mark("horns", "flanks", "02 21" if i % 2 == 0 else "12 20", i)
            c.mark("horns", "top", "11 22", i)
    elif name in ("reedmare", "dronehorn"):
        c.mark("head", "north", ".111. 0.1.0 00200 ..2.. .....")
        c.mark("head", "top", ".1. .1. .2. ... ...", 1)
        c.mark("head", "flanks", ".00.. 0000. 2.100 .21.. ..2..")
        if name == "reedmare":
            c.mark("neck", "flanks", "..20... ..1202. .212.1. 210.21. 10.21.. 0.210.. ..0....")
            c.mark("body", "flanks", "...2..2. .12..21. .2..2.2. 2..2.2.. ..01.2.. .01.0.2. .0..0..2 0..0..0. ..0..0..")
            c.mark("body", "flanks", ".21... 21.2.. 2..1.2 ..2.21 .02.2. 0..0.. ..0..0", 2)
        else:
            c.mark("neck", "flanks", "0..0...0 20..0.02 .12..02. ..12..0. ...2...0 ....2...")
            c.mark("body", "flanks", ".2....2 .12..21 ..2..2. ...22.. 0..11.. .0.22.. ..2..2. .2....2")
            c.mark("body", "flanks", "..2.. .212. ..2.. ....2 ..2.1 .21.2 ..2..", 2)
    elif name == "gloamhound":
        c.mark("head", "north", "2..00..2 .200002. 0.2002.0 000..000 .12..21. ..2002.. .2....2.")
        c.mark("head", "flanks", "..00... .0000.. 000..00 12.22.. .120.2. ..00..2 ...0...")
        c.mark("muzzle", "flanks", "0...0 .222. 01210")
        c.mark("neck", "flanks", ".222.. ..122. 0..120 20..20 120..0 .120.. ..12.. ...2..")
        c.mark("body", "flanks", "0..0..0.. 20.20.20. .20.20.2. .12.12.12 ..2..2..2 ...0..0.. ....0..0. .........")
        c.mark("tail_tip", "top", "... ... 000 222 121 222 000")
    else:  # Whiteout: a dark tear stripe against the snow
        c.mark("head", "north", "2...2 .212. 00.00 .212. 1...1")
        c.mark("head", "flanks", "...22 ..20. 000.. .21.. .111.")
        c.mark("muzzle", "flanks", ".22. 0..1 .11.")
        c.mark("body", "flanks", "2...2.. 02..02. .02..02 .12..12 ..1...1 .......")
        c.mark("body__drift", "flanks", "2.2.. .212. ..12. ...2.", 1)
        c.mark("body__drift", "flanks", "2.2.. .212. ..12. ...2.", 2)
        c.mark("tail", "top", "... 121 222 020 222 111")

def boss(c: Coat, name: str) -> None:
    if name == "selenarch":
        # A chipped crescent in the anorthosite brow. Both horns share one set of UVs.
        c.mark("brow", "north", ".....1111..... ....12002..... ...1200....... ..1200........ "
               ".21200.....2.. 2.12000...02.2 ...12000002... ....122222.... .....1111.....", step=3)
        c.mark("brow", "flanks", "11.... 021... .021.. ..02.. ...0.. ..22.. .21... 11....", step=3)
        c.mark("head", "north", ".1....1. .21..12. 0.2112.0 .0.22.0. ...11... ........", 1, 3)
        c.mark("head", "north", ".00..00. 020..020 ........", 2, 2)
        for i in range(14):
            c.mark("horn_l", "flanks", "22222 .222. ..2.. ..0.. ..0.." if i < 9 else "22 .2 00", i, 2)
            c.mark("horn_l", "top", "22222 .22.. .2... .2... .0..." if i < 9 else ".2 12 20", i, 2)
        c.mark("body", "flanks", "2..2............... .2.12.....2...2.... .2..2...2.2..2.2... "
               "..2..2..12.2.2..2.. ...0..2.02..2....0. ....0..0..0..0.....", step=7)
        c.mark("neck", "north", "1......1 21....12 .21..12. ..2112.. ...22... ...00...", step=3)
    else:
        # The violet shell carries split diamonds below the crystal crown, away from the glowing tips.
        c.mark("head", "north", "2...1221...2 .220.11.022. ..020..020.. ...000000... ..00000000.. "
               "000000000000 .20..00..02. .12......21. ..2......2..")
        c.mark("thorax", "top", "2......2 .2....2. .12..21. ..2002.. ...00... ..2002.. .2....2.", step=2)
        c.mark("abdomen", "flanks", "....22.... ...2112... ..210012.. .21022012. 2102..2012 .200..002. ..2....2..", 2, 2)
        c.mark("abdomen", "south", "...22... ..2112.. .210012. 210..012 .210012. ..2112.. ...22...", 5, 2)
        for side in ("l", "r"):
            for i in range(1, 5):
                c.mark(f"leg_{side}{i}_tibia", "flanks", "02210 02120 01220", 1)


def paint_marks(name: str, geo: dict, base: np.ndarray, glow: np.ndarray) -> None:
    for palette, draw in ((SKINKS, skink), (TOADS, mirejaw), (COATS, beast), (BOSSES, boss)):
        if name in palette:
            draw(Coat(geo, base, glow, palette[name]), name)
            return
