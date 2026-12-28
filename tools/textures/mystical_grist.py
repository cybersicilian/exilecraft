"""Crop grist. Fit the sample once per drawing, then bank a spill of grains against it.

Cells are in reading order in grist_raw.png. The crop's own colours, including each
animation frame, stay local to the grist. Seeds and living plants keep their ramps.
"""
from functools import cache
from pathlib import Path

import numpy as np

from pixel_style import Canvas, N
from sprite_fit import cells, keyed, ramp, rimmed, vote

# First name in each cell also describes the subject. A leading @ binds a tinted template.
SAMPLES = (
    "stone @rock", "amethyst fluix spirited_crystal", "coal sky_stone", "basalt", "deepslate", "dirt",
    "obsidian silicon", "end", "nether", "marble", "limestone", "wood @rod",
    "diamond flux_infused_gem @diamond", "emerald peridot niotic_crystal @tall_gem",
    "nether_quartz certus_quartz rock_crystal apatite @quartz", "ice fluorite",
    "ruby sapphire aquamarine @gem", "lapis_lazuli prismarine menril",
    "nature steeleaf", "honey", "redstone saltpeter dye @dust", "glowstone grains_of_infinity",
    "sculk coral", "sulfur uraninite",
    "iron aluminum nickel platinum lead manasteel invar", "gold brass rose_gold tin end_steel cyanite",
    "copper bronze silver electrum constantan", "steel dark_steel compressed_iron cobalt graphite terrasteel @ingot",
    "osmium uranium pig_iron zinc iridium yellorium", "hop_graphite refined_obsidian netherite elementium",
    "copper_alloy conductive_alloy redstone_alloy vibrant_alloy ironwood slimesteel",
    "fiery_ingot blazing_crystal signalum energetic_alloy draconium @flame",
    "starmetal mystical_flower refined_glowstone lumium",
    "amethyst_bronze quartz_enriched_iron enderium manyullyn flux_infused_ingot",
    "knightmetal soularium energized_steel hepatizon",
    "queens_slime rubber pulsating_alloy",
)
CELL = {name: (i, j) for i, group in enumerate(SAMPLES) for j, name in enumerate(group.split())}

# The short, broken lower edge distinguishes a grist from a finished bar or gem.
SPILLS = (
    (".....00.........",
     "....05300..00...",
     "..004325200430..",
     ".053223114332100",
     "0322111122101430",
     ".0000000000.000."),
    (".........00.....",
     "...00...0540....",
     "..043005432300..",
     "003212442112430.",
     "0521032211012210",
     ".00.000000.0000."),
    ("......00........",
     "..00.05430......",
     ".054033214300...",
     ".03221123321000.",
     "0011012211100530",
     "..00.000000..00."),
    (".......00.......",
     ".....00540..00..",
     "....05332100430.",
     ".003432123432210",
     "043011211211100.",
     ".00.000000000..."),
    ("....00..........",
     "...0540..00.....",
     "..04321005300...",
     ".05321433212430.",
     "0321110022112100",
     ".00000..000000.."),
    ("........00......",
     "....00.05300....",
     ".0004303321400..",
     "043321231112430.",
     ".021101100322210",
     "..000.00..00000."),
    ("......00........",
     ".....05400......",
     "...004332100.00.",
     ".005432112430430",
     "043210012210.00.",
     ".0000..0000....."),
)

# Recut the crevice, crystal faces and other details that collapse at 16 pixels.
# x, y, shade runs. A dot clears the cell.
FACETS = {
    0: [(8, 3, "455542"), (6, 4, "5444321"), (5, 5, "44043221"), (4, 6, "444101122"),
        (3, 7, "4544211111"), (3, 8, "5443143321"), (2, 9, "4442133221"), (2, 10, "432123221")],
    1: [(8, 1, "050"), (7, 2, "05430"), (6, 3, "0554320"), (6, 4, "0545320"),
        (6, 5, "0434120"), (6, 6, "0333120"), (2, 4, "00"), (1, 5, "0540"),
        (0, 6, "055420"), (0, 7, "034310"), (0, 8, "023210"), (0, 9, "022110"),
        (10, 7, "00540"), (10, 8, "054320"), (10, 9, "043210"), (10, 10, "032110")],
    3: [(5, 4, "3311"), (5, 5, "3211"), (5, 6, "3211"), (5, 7, "3211"), (5, 8, "3211")],
    11: [(2, 6, "45543"), (1, 7, "452224"), (1, 8, "424432"), (1, 9, "424232"), (1, 10, "43223")],
    20: [(0, 9, ".00014422122000."), (3, 10, "0433231120"), (4, 11, "3222110")],
    22: [(10, 0, "00000"), (11, 1, "0530"), (5, 3, "0440"), (6, 4, "030")],
    26: [(8, 0, "...."), (8, 1, "00000"), (8, 2, "044310"), (11, 3, "0210"),
         (5, 6, "04320455430"), (6, 7, "00453310"), (6, 8, "043210"), (5, 9, "04320")],
    31: [(6, 0, "..00"), (5, 1, "..050"), (5, 2, ".05400"), (5, 3, "0543040"),
         (5, 4, "04434540"), (5, 5, "03455210"), (4, 6, ".02332110")],
}


@cache
def drawings() -> list[np.ndarray]:
    parts = cells(keyed(Path(__file__).with_name("item_drafts") / "grist_raw.png"), 6, 6)
    result = []
    for cell, part in enumerate(parts):
        if part is None:
            raise ValueError(f"empty grist drawing {cell}")
        # Preserve dark facets above the ink cutoff on this high-contrast sheet.
        part[..., :3] = 36 + part[..., :3] * 0.85
        mat, idx = vote(part, [ramp(["222222", "555555", "888888", "aaaaaa", "cccccc", "eeeeee"])], size=N)
        rimmed(mat, idx)
        sample = np.where(mat >= 0, idx, -1)
        for x, y, run in FACETS.get(cell, ()):
            sample[y, x:x + len(run)] = [-1 if ch == "." else int(ch) for ch in run]
        result.append(sample)
    return result


def crop_grist(kind: str, mat: str, seed: int) -> tuple[Canvas, None]:
    """Keep the seed argument for the existing template specs. Named crops use fixed spills."""
    name = mat.removeprefix("crop:") if mat != "neutral" else "@" + kind
    cell, variant = CELL[name] if name in CELL else (CELL["@" + kind][0], seed % len(SPILLS))
    grid = drawings()[cell].copy()
    grid[12:] = -1  # replace the base, overlap the sample by two rows
    spill = SPILLS[variant]
    for y, row in enumerate(spill, 10):
        for x, ch in enumerate(row):
            if ch.isdigit():
                grid[y, x] = int(ch)
    mask, shades = np.where(grid >= 0, 0, -1), np.maximum(grid, 0)
    rimmed(mask, shades)
    c = Canvas(mat)
    c.idx[:] = shades
    c.clear(grid < 0)
    return c, None


# The least saturated blocks need cooler shadows, and hot or vitreous materials a brighter glint.
CUTS = {
    "stone": "302c35 4a4752 706f7a 96969b bfbbb4 e2dcd0",
    "amethyst": "341947 58278c 8244bb af74eb d8acff fff1fc",
    "coal": "211d2d 322f40 484456 676579 9490a5 c6c5cf",
    "basalt": "24202e 3c3748 514e5a 6e6b77 9f9caa d1ccd3",
    "obsidian": "211931 32224d 49336c 6f52a2 a188d8 e6ddfd",
    "redstone": "420f21 85162b b42629 e54a37 fc7c54 ffe29d",
    "sculk": "18202b 10424e 20626f 299699 52d5c4 b9fbdf",
    "glowstone": "51281c 94501e d3832c f8b13f ffd972 fffadb",
    "lapis_lazuli": "172242 253a75 2b50b2 3b73de 78a9f4 b6d8fc",
    "wood": "3c211e 65351e 945632 be814a e2af69 f6d599",
    "starmetal": "211934 233967 3256a0 527dc7 87b9f7 bbeeff",
}


def grist_ramp(name: str, shades: list[str]) -> list[str]:
    """Give even narrow block palettes a dark rim and a sunlit face at inventory scale."""
    if name in CUTS:
        return CUTS[name].split()
    src = ramp(shades)
    mid = src[3]
    dark = src[0] * 0.18 + [32, 26, 36]
    light = src[-1] * 0.51 + 123
    body = 0.50 * mid + 0.50 * (dark + light) / 2
    steps = (dark, dark * 0.52 + body * 0.48, body, body * 0.63 + light * 0.37, body * 0.26 + light * 0.74, light)
    return [bytes(np.rint(s).astype(np.uint8)).hex() for s in steps]
