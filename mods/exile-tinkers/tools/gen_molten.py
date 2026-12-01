#!/usr/bin/env python3
"""Writes the data for Exile Tinkers' molten metals (#1494) from src/main/resources/exile_tinkers/molten_metals.json,
the table MoltenMetals.java registers its fluids from: per metal, the fluid texture (Tinkers' molten texture tinted),
the fluid block's blockstate, the bucket model, the fluid tags (exile_tinkers:molten_<m> and c:molten_<m>), Tinkers'
smeltery melting (ingot 90 mB, nugget 10, block 810) and casting (ingot and nugget on the table, gold or sand cast;
block in the basin) recipes, and the lang lines.

Run from anywhere: python3 mods/exile-tinkers/tools/gen_molten.py. Edit the table, rerun, commit the output; then
rerun tools/progression/generators/_waves/fit_wave_1201_molten.py so Create's melt and pour cover the new fluids.

Optional row keys (#1519): "forms" limits the melting and casting to those forms (lithium: its nugget and block are
hidden, so no cast may make them); "alloy" ({"inputs": [{"tag", "amount"}], "amount"}) writes Tinkers' smeltery alloy
for an alloy metal, which alloys only with the Keeper's Crucible in the shell (#930). The table's "reused" rows are
metals whose molten fluid is another mod's: only their #c:molten_<metal> tag is written (one fluid per metal).

No part casting (tconstruct:material_fluid): these metals' parts are forged at the anvil. No alloy unless the row
names one: the rest come from a boss, an ore, a mana pool or a machine, so a fluid alloy would skip a gate.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src" / "main" / "resources"
NS = "exile_tinkers"
ASSETS, DATA = ROOT / "assets" / NS, ROOT / "data"
FORMS = [("ingot", "ingots", 90), ("nugget", "nuggets", 10), ("block", "storage_blocks", 810)]
MOLTEN = "tconstruct:fluid/molten/"  # Tinkers' grey molten texture: tinted per metal, no new art


def write(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def time(temperature: int, amount: int) -> int:
    """Tinkers' IMeltingRecipe.calcTimeForAmount: melting and cooling time in ticks."""
    return round((temperature + 300) ** 0.585 * (amount / 90) ** 0.5)


def filled(tag: str) -> list:
    return [{"type": "mantle:tag_filled", "tag": tag}]


def metal(row: dict, lang: dict) -> None:
    m, temp = row["metal"], row["temperature"]
    fluid, title = f"molten_{m}", "Molten " + m.replace("_", " ").title()
    write(ASSETS / "mantle/fluid_texture" / f"{fluid}.json", {
        "camera": MOLTEN + "camera", "camera_opacity": 0.1, "color": "FF" + row["color"].upper(),
        "flowing": MOLTEN + "flowing", "fog": {"calculate_color": True, "end": 2.0, "shape": "sphere", "start": 0.25},
        "still": MOLTEN + "still"})
    write(ASSETS / "blockstates" / f"{fluid}_fluid.json", {"variants": {"": {"model": "tconstruct:block/fluid"}}})
    write(ASSETS / "models/item" / f"{fluid}_bucket.json", {
        "parent": "neoforge:item/bucket_drip", "flip_gas": False, "fluid": f"{NS}:{fluid}",
        "loader": "tconstruct:fluid_container"})
    ids = [f"{NS}:{fluid}", f"{NS}:flowing_{fluid}"]
    write(DATA / NS / "tags/fluid" / f"{fluid}.json", {"values": ids})
    write(DATA / "c/tags/fluid" / f"{fluid}.json", {"values": ids})
    recipes = DATA / NS / "recipe/smeltery"
    for form, tag, mb in [f for f in FORMS if f[0] in row.get("forms", [g[0] for g in FORMS])]:
        items, t = f"c:{tag}/{m}", time(temp, mb)
        write(recipes / "melting" / m / f"{form}.json", {
            "neoforge:conditions": filled(items), "type": "tconstruct:melting", "ingredient": {"tag": items},
            "result": {"amount": mb, "tag": f"c:{fluid}"}, "temperature": temp, "time": t})
        out = {"fluid": {"amount": mb, "tag": f"c:{fluid}"}, "result": {"tag": items}}
        if form == "block":
            write(recipes / "casting" / m / "block.json", {"neoforge:conditions": filled(items),
                  "type": "tconstruct:casting_basin", "cooling_time": t, **out})
            continue
        for cast, use, extra in (("gold", "multi_use", {}), ("sand", "single_use", {"cast_consumed": True})):
            write(recipes / "casting" / m / f"{form}_{cast}_cast.json", {
                "neoforge:conditions": filled(items), "type": "tconstruct:casting_table",
                "cast": {"tag": f"tconstruct:casts/{use}/{form}"}, **extra, "cooling_time": t, **out})
    if "alloy" in row:
        a = row["alloy"]
        write(recipes / "alloys" / f"{m}.json", {
            "neoforge:conditions": filled(f"c:ingots/{m}"), "type": "tconstruct:alloy", "inputs": a["inputs"],
            "result": {"amount": a["amount"], "tag": f"c:{fluid}"}, "temperature": temp})
    lang.update({f"fluid.{NS}.{fluid}": title, f"fluid.{NS}.flowing_{fluid}": f"Flowing {title}",
                 f"block.{NS}.{fluid}_fluid": title, f"item.{NS}.{fluid}_bucket": f"{title} Bucket"})


def main() -> None:
    data = json.loads((ROOT / NS / "molten_metals.json").read_text(encoding="utf-8"))
    table = data["metals"]
    for row in data.get("reused", []):
        write(DATA / "c/tags/fluid" / f"molten_{row['metal']}.json", {"values": [row["fluid_tag"]]})
    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text(encoding="utf-8"))
    for row in table:
        metal(row, lang)
    write(lang_path, lang)
    print(f"{len(table)} molten metals written")


if __name__ == "__main__":
    main()
