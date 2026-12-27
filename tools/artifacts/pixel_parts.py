"""Native 16px part drawings for the heirloom library (#3285).

Run with --check for pixel parity, --into DIR for an alternate library, or --write to update resources.
Coordinates are local to layouts.json. Shared join lines let any grip, wrapping or stone fit its socket.
"""
import argparse
from pathlib import Path

from PIL import Image

from artparts import HERE, LIBRARY, SIZE, library, load

LAYOUTS = load(HERE / "layouts.json")
MATERIALS = load(HERE / "materials.json")
RAMPS = load(HERE.parent / "textures/palette.json")["ramps"]

# Six steps from the cut edge to the glint. Dots leave the layer underneath visible.
PIECES = {
    "blade/head": """
        .......000
        ......0540
        .....05530
        ....054210
        ...054210.
        ..054210..
        .054210...
        054210....
        04310.....
        0000......""",
    "blade/handle": """
        ..00.....
        ..050....
        ...0430..
        ....0420.
        ...03.210
        ..03.0.00
        003.0....
        0520.....
        000......""",
    "blade/binding": """
        ..000
        .0540
        04210
        0310.
        000..""",
    "axe/head": """
        ..0000...
        ..055500.
        ...044430
        000433340
        043322340
        032112340
        .00.02440
        ...04340.
        ...0000..""",
    "axe/handle": """
        ..........00
        .........040
        ........0310
        .......0310.
        ......0310..
        .....0410...
        ....0420....
        ...0420.....
        ..0420......
        .0420.......
        0530........
        000.........""",
    "axe/binding": """
        0540
        5430
        0432
        0031""",
    "helm/plate": """
        ....000000....
        ..0055544300..
        .054444333320.
        .054433332210.
        05433223222210
        05444453333310
        01000043000010
        04311043011210
        04232031023120
        04212021022120
        03212011022110
        .032212122210.
        ..0000000000..""",
    "helm/binding": """
        00......00
        040....030
        0520000420
        .04333220.
        ..000000..""",
    "ring/setting": """
        ...000000...
        ..05444320..
        .0542223310.
        054300003210
        0430....0320
        0420....0210
        0310....0210
        0320....0420
        042100004320
        .0432235430.
        ..03222210..
        ...000000...""",
    "amulet/setting": """
        ..0000..
        .054430.
        05444320
        05433320
        04322210
        04311230
        04432210
        .054320.
        ..0000..""",
    "amulet/binding": """
        50........40
        40........30
        040......030
        .040....030.
        ..40....30..
        ..040..030..
        ...030030...
        ....0420....
        .....00.....""",
    "crown/setting": """
        .......00.......
        ...00.0550.00...
        00.0400540030.00
        0504505443040030
        0544304433033320
        .05434322332220.
        .04322111122210.
        .01111111111110.
        .05554444443320.
        .04333332222210.
        ..000000000000..""",
    "chalice/setting": """
        ..00000000..
        005554443300
        041111111120
        055554444330
        054433332220
        044332222110
        .0432222110.
        .0433221210.
        ..04222210..
        ...004300...
        ....0420....
        ....0320....
        ...054320...
        .0054433200.
        054443332210
        000000000000""",
    "idol/plate": """
        ...0000...
        ..054430..
        .05433220.
        .04323210.
        .04100120.
        .04322310.
        ..043210..
        .00433200.
        0543443220
        0434332320
        0323332210
        .03222210.
        0542104320
        0432103210
        0544333220
        0000000000""",
    "banner/cloth": """
        00000000000
        05554433320
        04334322210
        04334322210
        04334322210
        04334322210
        04334322210
        04334222210
        04332012210
        04320.01220
        0320...0120
        000.....000""",
    "banner/handle": """
        .00.
        0540
        0320
        0400
        0400
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0420
        000.""",
    "book/cloth": """
        .0000000000000
        05443333333220
        04315333333210
        04314333332210
        04314333332210
        04314333332210
        04314333322210
        04314333222210
        04314332222210
        04314322222210
        03213322222210
        03211111111110
        02555444444430
        .0000000000000""",
    "book/setting": """
        .0000....00000
        05430....04530
        0430......0320
        030........020
        00..........00
        ..........0000
        .........05430
        .........03210
        ..........0000
        00..........00
        040........030
        0430......0310
        05430....04320
        .0000....00000""",
    "instrument/frame": """
        .........0000...
        .........05430..
        ........0544320.
        ........05433300
        .......054433210
        ......0544332210
        .....0544332210.
        00..0544332210..
        0500544322210...
        045543222110....
        .0322211000.....
        ..000000........""",
    "instrument/setting": """
        .00....
        0540...
        04530..
        004430.
        0404320
        .040320
        ..04020
        ...0000""",
}

# Local tool marks. A dot keeps the light from the shape, + and - raise or cut it.
# These repeat inside each piece, leaving its silhouette and holes intact.
FINISH = {
    "oak": "..-/..-/..+/.../..-",
    "dragon_bone": "...++/++.../..---/...++/++...",
    "moonhorn": "..+./.+../+..-/-..+",
    "stone": "..-../...+./.+.../.-..-",
    "flint": "..-+/.-+./-+../+..-",
    "leather": "..../.-../.+../....",
    "dreadvelvet": ".-..+/.+..+/.+..-",
    "cordage": "..+/.+./+..",
    "copper": ".-.../..+../..-../...+.",
    "bellbronze": ".../+++/---/.../...",
    "cast_iron": "....-/.-.../..-../....+",
    "iron": "...-./...+./.-.../..+..",
    "lead": "..../----/..../....",
    "silver": "....+/...+./..+../.+.../+....",
    "gold": ".+..-/..+../..-../...+.",
    "electrum": "....++/...++./..++../.++.../++...-",
    "brass": ".+..-/.+..-/.+.../.+...",
    "rose_gold": "...../..+../.+-+./..+../.....",
    "bronze": "....../---.../+++.../....../...---/...+++",
    "steel": "..+.-./.+.-../+.-.../.-...+/-...+.",
    "scorchsteel": ".5.../...5./..5../.5.../..5..",
    "obsidian": ".+.../..+../.--+./....+",
    "manasteel": "..+./.+../..+./...+",
    "knightmetal": "...../..+../.+.+./..-../.....",
    "cobalt": "...-/..-+/-+../+...",
    "manyullyn": "...+./..+-./.+-../..+../...+.",
    "terrasteel": "...../..+.+/...+./..+../.+...",
    "elementium": "...+./..+.+/.+.../..+..",
    "gravewax": "...../.-.../.+.-./...+./..+..",
    "starsteel": "....../..+.../.+5+../..+.../.....5/......",
    "adamant": "...+../..+.+./.+...+/..+.+./...+..",
    "enderite": "...-./..-+./...+./....+",
    "nullium": "..5../.5.5./..0../...5./....5",
}

# Cuts are per socket, from a tiny triangular cabochon to a six-pixel signet.
SOCKETS = {
    "blade": "050/431/010", "helm": "040/531/020",
    "ring": ".0000./054430/543321/432211/032140/.0000.",
    "amulet": ".54./5431/2321/.12.", "crown": "0550/5431/3211/0120",
    "chalice": ".55./4321/3213/.11.", "idol": "0540/4321/3214/0110",
}
FACETS = {
    "starglass": "5.5/.5./5.5", "shardglass": ".5./5../..4", "amethyst": ".4./.2./.4.",
    "ruby": "5../.3./..4", "sapphire": "..4/.4./3..", "quartz": ".55/5../.3.", "amber": "5../..4/.4.",
}


def colour(ramp, step):
    shades = RAMPS[ramp]
    return bytes.fromhex(shades[round(step * (len(shades) - 1) / 5)] + "ff")


# Keep the entire stack within 16 colours, reserving three for inlay and two for wear.
# In particular the blade can have four independent materials under both marks.
STEPS = {
    2: (0, 0, 0, 4, 4, 4),
    3: (0, 0, 3, 3, 5, 5),
    4: (0, 2, 2, 3, 5, 5),
    5: (0, 1, 2, 3, 3, 5),
}
BUDGETS = {
    "blade": {"head": 4, "binding": 2, "handle": 3, "gem": 2},
    "axe": {"head": 5, "binding": 3, "handle": 3},
    "helm": {"plate": 5, "binding": 3, "gem": 3},
    "amulet": {"setting": 5, "binding": 3, "gem": 3},
}


def piece(form, slot, material):
    gem = slot == "gem"
    design = SOCKETS[form].split("/") if gem else PIECES[f"{form}/{slot}"].split()
    relief = (FACETS if gem else FINISH)[material].split("/")
    x0, y0, x1, y1 = LAYOUTS[form][slot]["box"]
    assert len(design) == y1 - y0 and all(len(row) == x1 - x0 for row in design), (form, slot)
    ramp = MATERIALS[material]["ramps"][0]
    budget = BUDGETS.get(form, {}).get(slot, 5 if slot in {"gem", "cloth", "frame"} else 6)
    steps = STEPS.get(budget, range(6))
    pixels = {}
    for y, row in enumerate(design):
        for x, cell in enumerate(row):
            if cell == ".":
                continue
            step = int(cell)
            line = relief[y % len(relief)]
            cut = line[x % len(line)]
            if step:
                if cut.isdigit():
                    step = int(cut)
                elif cut != ".":
                    step = max(1, min(5, step + (1 if cut == "+" else -1)))
            pixels[x0 + x, y0 + y] = colour(ramp, steps[step])
    return pixels


# Read across in groups of three. Each motif has four different incisions.
SIGILS = {
    "house_mark": ("75752", "75572", "75772", "75722"),
    "battle":     ("55275", "57252", "52257", "52725"),
    "knot":       ("25752", "65253", "35256", "25252"),
    "chain":      ("64113", "36413", "34613", "65213"),
    "star":       ("22722", "02720", "25720", "02752"),
}

# On narrow surfaces keep the incision within three rows.
SMALL = {
    "house_mark": ("752", "772", "572", "757"),
    "battle": ("525", "527", "725", "522"),
    "knot": ("252", "656", "353", "653"),
    "chain": ("641", "346", "163", "463"),
    "star": ("272", "262", "232", "727"),
}

# Centre of each three-pixel row. Narrow or curved surfaces bend the stripe.
LINES = {
    "blade": [(13, 2), (12, 3), (11, 4), (10, 5), (9, 6)],
    "axe": [(11, 1), (11, 2), (12, 3), (13, 4), (14, 5)],
    "helm": [(5, 2), (5, 3), (5, 4), (5, 5), (5, 6)],
    "ring": [(3, 8), (3, 9), (3, 10), (3, 11), (4, 12)],
    "amulet": [(6, 10), (7, 11), (7, 12), (8, 13), (8, 14)],
    "crown": [(3, 7), (3, 8), (3, 9), (3, 10), (3, 11)],
    "chalice": [(4, 3), (4, 4), (4, 5), (4, 6), (4, 7)],
    "idol": [(8, 8), (8, 9), (8, 10), (8, 11), (8, 12)],
    "banner": [(9, 4), (9, 5), (9, 6), (9, 7), (9, 8)],
    "book": [(8, 4), (8, 5), (8, 6), (8, 7), (8, 8)],
    "instrument": [(10, 6), (10, 7), (9, 8), (8, 9), (7, 10)],
}

# Two exposed edges of each object, kept away from the engraving and stone.
WEAR = {
    "blade": ((13, 1), (7, 8)), "axe": ((13, 7), (8, 4)), "helm": ((11, 5), (4, 10)),
    "ring": ((12, 9), (8, 14)), "amulet": ((9, 7), (10, 12)), "crown": ((12, 9), (7, 12)),
    "chalice": ((11, 4), (6, 14)), "idol": ((9, 1), (5, 13)), "banner": ((12, 3), (6, 10)),
    "book": ((12, 2), (4, 11)), "instrument": ((12, 5), (4, 12)),
}


def marks(form, slot, name):
    pixels = {}
    if slot == "engraving":
        motif, variant = name.rsplit("_", 1)
        small = form in {"blade", "axe", "amulet", "chalice", "ring", "crown", "instrument"}
        lines = LINES[form]
        if small:
            lines = lines[2:] if form == "amulet" else lines[1:4]
        drawing = (SMALL if small else SIGILS)[motif][int(variant)]
        for (cx, cy), bits in zip(lines, drawing):
            for col in range(3):
                if int(bits) & (4 >> col):
                    x = cx + col - 1
                    pixels.setdefault((x, cy + 1), colour("ink", 1))
                    pixels[x, cy] = colour("gold", 5 if col == 1 else 3)
    else:
        (x, y), (u, v) = WEAR[form]
        if name == "worn":
            pixels[x, y] = pixels[u, v] = colour("silver", 4)
            pixels[x - 1, y + 1] = colour("silver", 3)
        elif name == "battered":
            pixels[x, y] = pixels[x - 1, y] = pixels[u, v] = colour("ink", 0)
            pixels[x - 1, y + 1] = pixels[u + 1, v] = colour("silver", 5)
        elif name == "tarnished":
            pixels[x, y] = pixels[u, v] = pixels[u + 1, v] = colour("verdigris", 2)
            pixels[x - 1, y] = pixels[u, v - 1] = colour("verdigris", 3)
            pixels[x - 1, y + 1] = colour("verdigris", 3)
        else:
            raise ValueError(name)
    return pixels


def draw(pid):
    form, slot, name = pid.split("/")
    if slot in {"engraving", "wear"}:
        pixels = marks(form, slot, name)
        x0, y0, x1, y1 = LAYOUTS[form]["marks"]
        pixels = {(x, y): c for (x, y), c in pixels.items() if x0 <= x < x1 and y0 <= y < y1}
    else:
        pixels = piece(form, slot, name)
    data = b"".join(pixels.get((x, y), bytes(4)) for y in range(SIZE) for x in range(SIZE))
    return Image.frombytes("RGBA", (SIZE, SIZE), data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--write", action="store_true")
    mode.add_argument("--into", type=Path)
    args = parser.parse_args()
    stale = []
    for ids in library().values():
        for pid in ids:
            path = (args.into or LIBRARY) / f"{pid}.png"
            image = draw(pid)
            if args.check:
                if not path.exists() or Image.open(path).convert("RGBA") != image:
                    stale.append(pid)
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                image.save(path)
    if stale:
        raise SystemExit("Stale parts: " + ", ".join(stale))


if __name__ == "__main__":
    main()
