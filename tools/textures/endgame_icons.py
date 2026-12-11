"""Draconic Evolution's and Re:Avaritia's kept item icons, redrawn in the pack's sprite style (#3293,
docs/sprite-style.md, design-calls-endgame-1211.md § 5).

    python3 tools/textures/endgame_icons.py current --assets DIR   # the current icons as redraw sheets (jar textures)
    python3 tools/textures/endgame_icons.py prompts               # each sheet's redraw prompt
    python3 tools/textures/endgame_icons.py models                # item models without Avaritia's halo

`current` lays each sheet's icons, as the jars ship them (DIR holds their assets/), 5 by 4 on a 1024 px sheet:
item_drafts/endgame_NN_current.png. `item_drafts/redraw.sh endgame_01 ...` then has Codex redraw each sheet with the
style guide and that sheet attached (endgame_NN_raw.png), and `item_drafts.py` fits the drafts to 16 px in the ramps
`item_drafts/sheets.json` names, into Exile Compat's assets for each namespace, where they override the jars'.
`models` writes item models for Avaritia's kept items that drop its "halo" (the spinning glow behind them), which no
other pack item has.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DRAFTS = HERE / "item_drafts"
COMPAT = ROOT / "mods/exile-compat/src/main/resources/assets"

# sheet -> [(texture, what it is, ramps)], 5 by 4, in order
SHEETS: dict[str, list[tuple[str, str, list[str]]]] = {
    "endgame_01": [
        ("draconicevolution:item/components/draconium_ingot", "draconium ingot", ["void_violet"]),
        ("draconicevolution:item/components/draconium_nugget", "draconium nugget", ["void_violet"]),
        ("draconicevolution:item/components/draconium_dust", "draconium dust", ["void_violet"]),
        ("draconicevolution:item/components/awakened_draconium_ingot", "awakened draconium ingot", ["ember", "gold"]),
        ("draconicevolution:item/components/awakened_draconium_nugget", "awakened draconium nugget", ["ember", "gold"]),
        ("draconicevolution:item/components/awakened_draconium_dust", "awakened draconium dust", ["ember"]),
        ("draconicevolution:item/components/dragon_heart", "dragon heart", ["garnet", "ember"]),
        ("draconicevolution:item/components/draconium_core", "draconium core", ["void_violet", "steel"]),
        ("draconicevolution:item/components/wyvern_core", "wyvern core", ["sapphire", "steel"]),
        ("draconicevolution:item/components/awakened_core", "awakened core", ["ember", "gold"]),
        ("draconicevolution:item/components/chaotic_core", "chaotic core", ["umbra", "garnet"]),
        ("draconicevolution:item/components/wyvern_energy_core", "wyvern energy core", ["void_violet", "sapphire", "brass"]),
        ("draconicevolution:item/components/draconic_energy_core", "draconic energy core", ["ember", "sapphire", "brass"]),
        ("draconicevolution:item/components/chaotic_energy_core", "chaotic energy core", ["umbra", "garnet", "brass"]),
        ("draconicevolution:item/tools/wyvern_capacitor", "wyvern capacitor", ["void_violet", "brass"]),
        ("draconicevolution:item/tools/draconic_capacitor", "draconic capacitor", ["ember", "brass"]),
        ("draconicevolution:item/tools/chaotic_capacitor", "chaotic capacitor", ["umbra", "garnet"]),
        ("draconicevolution:item/crystal_binder", "crystal binder", ["ember", "sapphire"]),
    ],
    "endgame_02": [
        ("avaritia:item/resource/infinity/infinity_ingot", "infinity ingot", ["prism_glass", "prism_deep"]),
        ("avaritia:item/resource/infinity/infinity_nugget", "infinity nugget", ["prism_glass", "prism_deep"]),
        ("avaritia:item/resource/infinity/infinity_catalyst", "starseed (infinity catalyst)", ["prism_glass", "starglass"]),
        ("avaritia:item/resource/neutron/neutron_pile", "neutron pile", ["gunmetal"]),
        ("avaritia:item/resource/neutron/neutron_nugget", "neutronium nugget", ["gunmetal"]),
        ("avaritia:item/resource/neutron/neutron_ingot", "neutronium ingot", ["gunmetal"]),
        ("avaritia:item/resource/neutron/neutron_gear", "neutronium gear", ["gunmetal"]),
        ("avaritia:item/resource/crystal/crystal_matrix_ingot", "crystal matrix ingot", ["chord_teal", "diamond"]),
        ("avaritia:item/resource/crystal/diamond_lattice", "diamond lattice", ["diamond"]),
        ("avaritia:item/resource/blaze/blaze_cube", "blaze cube", ["ember", "gold"]),
        ("avaritia:item/resource/fuel/refined_coal", "refined coal", ["carbon"]),
        ("avaritia:item/resource/fuel/star_fuel", "star fuel", ["sapphire", "starglass"]),
        ("avaritia:item/misc/matter_cluster/empty", "matter cluster", ["ink", "iron"]),
        ("avaritia:item/misc/matter_cluster/full_matter_cluster", "full matter cluster", ["ink", "prism_glass"]),
        ("avaritia:item/misc/enhancement_core", "enhancement core", ["brass", "prism_glass"]),
        ("avaritia:item/misc/infinity_upgrade", "infinity upgrade", ["gunmetal", "prism_glass"]),
        ("avaritia:item/misc/upgrade_smithing_template", "upgrade smithing template", ["gunmetal", "prism_glass"]),
        ("avaritia:item/misc/side_config_card", "side config card", ["circuit", "iron"]),
        ("avaritia:item/misc/endest_pearl/layer_0", "endest pearl", ["ender", "umbra"]),
        ("avaritia:item/misc/endless_cake", "endless cake", ["parchment", "prism_glass"]),
    ],
    "endgame_03": [
        ("avaritia:item/misc/infinity_bucket", "infinity bucket", ["iron", "prism_glass"]),
        ("avaritia:item/misc/infinity_clock", "infinity clock", ["gold", "prism_glass"]),
        ("avaritia:item/misc/infinity_clock_up", "infinity clock, turned", ["gold", "prism_glass"]),
        ("avaritia:item/misc/infinity_umbrella", "infinity umbrella, closed", ["ink", "chord_teal"]),
        ("avaritia:item/misc/infinity_umbrella_rain", "infinity umbrella, rain", ["ink", "chord_teal", "sapphire"]),
        ("avaritia:item/misc/infinity_umbrella_storm", "infinity umbrella, storm", ["ink", "chord_teal", "storm_cloud"]),
        ("avaritia:item/misc/infinity_umbrella_sun", "infinity umbrella, sun", ["ink", "chord_teal", "gold"]),
        ("avaritia:item/foods/cosmic_meatballs/layer_0", "cosmic meatballs", ["spice", "wood", "prism_glass"]),
        ("avaritia:item/foods/ultimate_stew/layer_0", "ultimate stew", ["wood", "spice", "prism_glass"]),
    ],
}

# Avaritia's kept items whose jar models carry a halo (the cut gear's are left alone)
CALM = {"endest_pearl", "enhancement_core", "infinity_bucket", "infinity_catalyst", "infinity_clock_up",
        "infinity_ingot", "infinity_nugget", "infinity_umbrella", "infinity_upgrade", "neutron_gear",
        "neutron_ingot", "neutron_nugget", "neutron_pile", "singularity", "star_fuel", "upgrade_smithing_template"}

GRID = (5, 4)
SIZE = 1024


def current(assets: Path) -> None:
    for sheet, cells in SHEETS.items():
        out = Image.new("RGBA", (SIZE, SIZE), (139, 139, 139, 255))
        cw, ch = SIZE // GRID[0], SIZE // GRID[1]
        for i, (tex, _, _) in enumerate(cells):
            ns, rest = tex.split(":")
            icon = Image.open(assets / ns / "textures" / f"{rest}.png").convert("RGBA")
            icon = icon.crop((0, 0, icon.width, icon.width))   # animated strips: the first frame
            big = icon.resize((16 * 11, 16 * 11), Image.NEAREST)
            x, y = (i % GRID[0]) * cw + (cw - big.width) // 2, (i // GRID[0]) * ch + (ch - big.height) // 2
            out.alpha_composite(big, (x, y))
        out.save(DRAFTS / f"{sheet}_current.png")
        print(f"{sheet}: {len(cells)} icons")


def prompts() -> None:
    for sheet, cells in SHEETS.items():
        names = "; ".join(f"{i + 1} {what}" for i, (_, what, _) in enumerate(cells))
        n = len(cells)
        (DRAFTS / f"{sheet}_prompt.txt").write_text(
            "Two images are attached. The FIRST is the style guide: follow its drawing style. The SECOND is a sheet of the "
            "current 16x16 game icons, 5 columns, enlarged. Redraw EACH icon of the second sheet in the style of the first, "
            "in the same order and the same cell, keeping what it depicts and its main colours, but better drawn and calmer: "
            "one whole object by itself, bold silhouette filling about 85% of its cell, a one-pixel near-black outline, light "
            "from the top left, 4 or 5 clear shades per material in clean clusters, no gradients, no rainbow shimmer, no "
            "sparkles or stars around it, no glow or halo, no dithering, no noise, details few and at least two sprite pixels "
            "wide so it still reads when reduced to 16x16. A rainbow or 'infinite' material is drawn as pale pearl with one "
            "or two soft coloured highlights, not every colour at once. Draw it as Minecraft-style pixel art, as if each were "
            "a 16x16 item enlarged with hard square pixels.\n"
            f"Flat pure magenta #FF00FF background everywhere, no grid lines, labels, text or shadows. 5 columns by 4 rows "
            f"({n} icons; any remaining cells empty magenta), every icon centred in its own equal cell, none touching a "
            f"neighbour.\nIcons, left to right, top to bottom: {names}.\n")
        print(f"{sheet}: prompt")


def sheets_json() -> None:
    """Adds (or refreshes) the endgame sheets in item_drafts/sheets.json, in its own one-cell-per-line form."""
    path = DRAFTS / "sheets.json"
    data = json.loads(path.read_text())
    for sheet in SHEETS:
        data.pop(sheet, None)
    def block(name: str, grid, cells) -> str:
        rows = ",\n".join("    " + json.dumps(c) for c in cells)
        return f'  {json.dumps(name)}: {{"grid": {json.dumps(list(grid))}, "cells": [\n{rows}\n  ]}}'
    blocks = [block(k, v["grid"], v["cells"]) for k, v in data.items()]
    blocks += [block(k, GRID, [{tex: ramps} for tex, _, ramps in cells]) for k, cells in SHEETS.items()]
    path.write_text("{\n" + ",\n".join(blocks) + "\n}\n")


def models(assets: Path) -> None:
    """Write the jar's own item models without their halo: same overrides, same layers, no loader."""
    src = assets / "avaritia/models/item"
    out = COMPAT / "avaritia/models/item"
    out.mkdir(parents=True, exist_ok=True)
    n = 0
    for f in sorted(src.glob("*.json")):
        model = json.loads(f.read_text())
        if f.stem not in CALM or model.get("loader") != "avaritia:halo":
            continue
        model.pop("loader")
        model.pop("halo", None)
        model.get("textures", {}).pop("halo", None)
        (out / f.name).write_text(json.dumps(model, indent=2) + "\n")
        n += 1
    print(f"{n} models")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("step", choices=["current", "prompts", "sheets", "models"])
    ap.add_argument("--assets", type=Path)
    a = ap.parse_args()
    if a.step == "current":
        current(a.assets)
    elif a.step == "prompts":
        prompts()
    elif a.step == "sheets":
        sheets_json()
    else:
        models(a.assets)


if __name__ == "__main__":
    main()
