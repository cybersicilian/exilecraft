"""Gem powder (Ian, 2026-12-17: "We can use gem powder to make stained glass"): writes its milling and glass-staining
recipes, item models and English names. One powder per dye colour; every gem of docs/progression/gems.json grinds into
the powder nearest its own colour, so a new gem joins by being in that file.

    python3 tools/progression/generators/nature/gem_powder_gen.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
RECIPES = ROOT / "datapacks/exile-progression/data/exile_core/recipe"
ASSETS = ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers"
DYES = {"white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA, "yellow": 0xFED83D,
        "lime": 0x80C71F, "pink": 0xF38BAA, "gray": 0x474F52, "light_gray": 0x9D9D97, "cyan": 0x169C9C,
        "purple": 0x8932B8, "blue": 0x3C44AA, "brown": 0x835432, "green": 0x5E7C16, "red": 0xB02E26, "black": 0x1D1D21}
# Where the nearest dye is not the colour anyone would call the stone.
NAMED = {"padparadscha": "orange", "green_sapphire": "green", "malachite": "green", "jade": "green",
         "aquamarine": "light_blue", "bloodstone": "green", "pyrite": "yellow", "autunite": "lime", "charoite": "purple",
         "smoky_quartz": "gray", "tourmaline": "magenta"}
# Rough stones that grind as they are. Ores of something else, vanilla currency and fossils are left out.
ROUGH = {"red": ["quark:red_corundum_cluster", "quark:jasper"], "orange": ["quark:orange_corundum_cluster"],
         "yellow": ["quark:yellow_corundum_cluster", "exile_core:rough_citrine"],
         "green": ["quark:green_corundum_cluster", "exile_core:malachite", "goety:jade"],
         "light_blue": ["exile_core:beryl_crystal"], "blue": ["quark:blue_corundum_cluster", "quark:indigo_corundum_cluster"],
         "purple": ["quark:violet_corundum_cluster", "minecraft:amethyst_shard"], "pink": ["create:rose_quartz"],
         "white": ["quark:white_corundum_cluster", "exile_core:rough_opal"],
         "black": ["quark:black_corundum_cluster", "exile_core:rough_jet"]}
CREATE = {"type": "neoforge:mod_loaded", "modid": "create"}


def lab(rgb: int) -> tuple[float, float, float]:
    c = [((rgb >> s) & 255) / 255 for s in (16, 8, 0)]
    c = [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c]
    xyz = ((.4124 * c[0] + .3576 * c[1] + .1805 * c[2]) / .95047, .2126 * c[0] + .7152 * c[1] + .0722 * c[2],
           (.0193 * c[0] + .1192 * c[1] + .9505 * c[2]) / 1.08883)
    x, y, z = (t ** (1 / 3) if t > .008856 else 7.787 * t + 16 / 116 for t in xyz)
    return 116 * y - 16, 500 * (x - y), 200 * (y - z)


def nearest(rgb: int) -> str:
    """The dye nearest in hue; lightness counts half, so a pale red is still red."""
    a = lab(rgb)
    return min(DYES, key=lambda d: sum((w * (p - q)) ** 2 for w, p, q in zip((.5, 1, 1), lab(DYES[d]), a)))


def write(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n")


def main() -> None:
    gems: dict[str, list[str]] = {d: [] for d in DYES}
    for g in json.loads((ROOT / "docs/progression/gems.json").read_text())["gems"]:
        gems[NAMED.get(g["id"]) or nearest(int(g["colour"], 16))].append(g["gem"])
    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text())
    for dye in DYES:
        powder = f"exile_tinkers:{dye}_gem_powder"
        if not gems[dye]:
            raise SystemExit(f"no gem grinds to {dye}")
        stones = [{"item": i} for i in ROUGH.get(dye, [])] + [
            {"type": "neoforge:components", "items": "apotheosis:gem", "components": {"apotheosis:gem": gem}}
            for gem in gems[dye]]
        write(RECIPES / f"milling/{dye}_gem_powder.json", {
            "_comment": "Gem powder (gem_powder_gen.py): any gem of the colour, rough or cut, under the millstone.",
            "neoforge:conditions": [CREATE, {"type": "neoforge:mod_loaded", "modid": "apotheosis"}],
            "type": "create:milling", "ingredients": [stones], "processing_time": 200,
            "results": [{"id": powder, "count": 2}]})
        write(RECIPES / f"mixing/{dye}_stained_glass_from_gem_powder.json", {
            "_comment": "Gem powder in the melt (gem_powder_gen.py): one stains eight glass, where a dye stains two.",
            "neoforge:conditions": [CREATE], "type": "create:mixing", "heat_requirement": "heated",
            "ingredients": [{"item": powder}] + [{"item": "minecraft:glass"}] * 8,
            "results": [{"id": f"minecraft:{dye}_stained_glass", "count": 8}]})
        old = RECIPES / f"mixing/{dye}_stained_glass.json"
        recipe = json.loads(old.read_text())
        if {"tag": f"c:dyes/{dye}"} in recipe["ingredients"]:   # the oxides of glass chemistry (#984) keep their yield
            recipe["ingredients"] = [{"tag": f"c:dyes/{dye}"}] + [{"item": "minecraft:glass"}] * 2
            recipe["results"][0]["count"] = 2
            recipe["_comment"] = "Most of a dye burns off in the melt, so it stains two glass; gem powder stains eight."
            write(old, recipe)
        write(ASSETS / f"models/item/{dye}_gem_powder.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": "exile_tinkers:item/gem_powder"}})
        lang[f"item.exile_tinkers.{dye}_gem_powder"] = f"{dye.replace('_', ' ').title()} Gem Powder"
    lang_path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
