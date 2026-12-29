"""Check that one block cannot age through both a native transition and a second weathering rule."""
import argparse
import json
from pathlib import Path
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"


def native_maps(mods):
    pin = tomllib.loads((ROOT / "pack/mods/dusty-decorations.pw.toml").read_text())
    with ZipFile(mods / pin["filename"]) as jar:
        def targets(table, field):
            rows = json.loads(jar.read(f"data/neoforge/data_maps/block/{table}.json"))["values"]
            return {key: entry[field] for key, entry in rows.items()}
        return targets("oxidizables", "next_oxidation_stage"), targets("waxables", "waxed")


def rust_routes(folder, oxidation, wax):
    """A native waxable pair owns its weather. Other rusty twins need both wet contexts."""
    found = {}
    for path in sorted(folder.rglob("*.json")):
        rule = json.loads(path.read_text())
        source, = rule["owners"]
        target = rule["growth_for_face"][0]["growth"][0]["data"]["block"]["Name"]
        if not rule.get("target_self") or rule.get("growth_chance", 0) <= 0:
            yield f"{path} must weather the source block in place"
        if source in oxidation or source in wax.values():
            yield f"{path} overlaps native oxidation or bypasses wax on {source}"
        pair = source, target
        if rule.get("tick_sources") == ["rain"]:
            trigger = "rain"
        elif rule.get("area_condition", {}).get("must_have", {}).get("fluids") == "#minecraft:water":
            trigger = "water"
        else:
            yield f"{path} has no water or rain trigger"
            continue
        if trigger in found.setdefault(pair, set()):
            yield f"{source} has two {trigger} transitions to {target}"
        found[pair].add(trigger)
    expected = {("quark:iron_plate" + part, "quark:rusty_iron_plate" + part)
                for part in ("", "_stairs", "_slab", "_vertical_slab")}
    expected.update(("alexscaves:scrap_metal" + part, "alexscaves:rusty_scrap_metal" + part)
                    for part in ("", "_plate"))
    for pair in sorted(expected | found.keys()):
        if pair not in expected:
            yield f"unreviewed rust transition {pair}"
        if found.get(pair) != {"water", "rain"}:
            yield f"{pair} needs one water and one rain transition"
    for shape in ("block", "button", "door", "fence", "fence_gate", "grate", "pressure_plate",
                  "roofing", "slab", "stairs", "trapdoor"):
        fresh = "dustydecorations:corrugated_metal_" + shape
        rusty = "dustydecorations:rusted_corrugated_metal_" + shape
        if oxidation.get(fresh) != rusty:
            yield f"lost the native rust stage for {fresh}"
        for key in (fresh, rusty):
            if wax.get(key) != key.replace(":", ":waxed_") or wax.get(key) in oxidation:
                yield f"wax fails to protect {key}"


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--mods", type=Path, required=True)
    problems = list(rust_routes(DATA / "immersive_weathering/block_growths/weave/rust",
                                *native_maps(parser.parse_args().mods)))
    for problem in problems:
        print(problem)
    raise SystemExit(bool(problems))
