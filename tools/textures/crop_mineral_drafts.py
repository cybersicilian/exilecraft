"""Indexed specimens from the kernel and mineral sheets. Cell numbers start at one."""
from functools import cache
from pathlib import Path

import numpy as np
from PIL import Image

from sprite_fit import cells, keyed, ramp, rimmed, vote


@cache
def samples(sheet: str):
    return list(cells(keyed(Path(__file__).with_name("item_drafts") / f"{sheet}_raw.png"), 6, 6))


@cache
def grades(sheet: str, number: int, size: int):
    if sheet == "kernels" and number == 23:
        # Fine dandelion filaments disappear in the vote. Join the down into lit tufts.
        rows = ("......00......", "...00.050.00..", "..04504500450.", ".00430430430..",
                "0540324323000.", ".034223234540.", "..0003420000..", "....0300......",
                "...030........", "..0430........", ".054320.......", "054320........",
                "043210........", ".0000.........")
        field = np.array([[-1 if ch == "." else int(ch) for ch in line] for line in rows])
        return field if size == 14 else np.pad(field, 1, constant_values=-1)
    part = samples(sheet)[number - 1].copy()
    # Preserve the deep blue facets just above the ink threshold.
    if sheet in ("precious", "arcane_grist"):
        part[..., :3] = 44 + part[..., :3] * .82
    colours = [ramp("222222 555555 888888 aaaaaa cccccc eeeeee".split())]
    if sheet == "kernels" or (sheet == "arcane_kernels" and number in (9, 16, 22, 25, 26, 30)):
        colours = [ramp("301414 793513 b85d19 e99427 ffc443 fff5ce".split()),
                   ramp("132b14 3f6215 799924 a8c431 d4e841 ffffad".split())]
    mat, value = vote(part, colours, size)
    rimmed(mat, value)
    return np.where(mat < 0, -1, value + mat * 6)


def paint(grid, shades):
    palette = np.zeros((len(shades)+1, 4), np.uint8)
    palette[:-1, :3] = ramp(shades)
    palette[:-1, 3] = 255
    return Image.fromarray(palette[grid])


# One family per drawing. Each cultivar gets its own companion grain, husk or shoot.
KERNELS = (
    "wood ironwood bronze gold dark_steel", "nature inferium manasteel silver",
    "saltpeter aluminum tin energized_steel uraninite", "graphite steel netherite lead conductive_alloy",
    "stone dirt basalt copper terrasteel", "steeleaf sky_stone starmetal soularium",
    "rubber copper_alloy pig_iron honey", "iron zinc electrum invar quartz_enriched_iron",
    "emerald peridot uranium enderium pulsating_alloy", "brass nickel platinum constantan end_steel",
    "sculk redstone_alloy refined_obsidian manyullyn", "cobalt menril hepatizon dye",
    "diamond silicon end fluorite prismarine", "redstone coral lapis_lazuli grains_of_infinity",
    "rose_gold elementium ruby queens_slime", "mystical_flower iridium slimesteel vibrant_alloy",
    "nether deepslate coal draconium", "obsidian hop_graphite marble limestone",
    "amethyst amethyst_bronze osmium knightmetal", "glowstone sulfur lumium yellorium refined_glowstone",
    "certus_quartz rock_crystal nether_quartz ice compressed_iron",
    "fiery_ingot blazing_crystal energetic_alloy flux_infused_ingot signalum",
    "apatite fluix spirited_crystal cyanite", "sapphire aquamarine flux_infused_gem niotic_crystal",
)
BINDINGS = {name: (number, variant) for number, group in enumerate(KERNELS, 1)
            for variant, name in enumerate(group.split())}

# Local 16 px edits. Lower values are shell, upper values are germ.
GERMS = (
    (0, 0, ()),
    (0, 10, (".0000", "054430", "043210", "03210", ".000")),
    (10, 0, ("..0000", ".0ba90", "0a980", "08970", "0700", "00")),
    (10, 10, ("..00", ".0540", "054320", "043210", ".0210", "..00")),
    (0, 0, ("0000", "0ba90", "0a9870", ".08770", "..0070", "....00")),
    (0, 7, ("..00", ".0540", "04320", "03210", ".010", "..0")),
)


def kernel(number: int, variant: int, colours: list[str]) -> Image.Image:
    x, y, rows = GERMS[variant]
    size = 14 if rows else 16
    grid = np.full((16, 16), -1, int)
    left, top = (2 if x == 0 and rows else 0), (2 if y == 0 and rows else 0)
    grid[top:top+size, left:left+size] = grades("kernels", number, size)
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch != ".":
                grid[y+dy, x+dx] = int(ch, 16)
    if variant == 2:
        y, x = np.indices(grid.shape)
        grid[(x+y >= 19) & (grid >= 2) & (grid < 6)] -= 1
    if variant == 4:
        # Fold the first leaf toward the light, shade the underside of the kernel.
        grid[1, 1:4] = [11, 11, 10]
        grid[2, 2:5] = [11, 10, 9]
        y, x = np.indices(grid.shape)
        shade = (x+y >= 19) & (grid >= 2) & (grid < 6)
        grid[shade] -= 1
    return paint(grid, colours + "1c341f 305426 507831 77a337 a3cd53 e1f78d".split())
