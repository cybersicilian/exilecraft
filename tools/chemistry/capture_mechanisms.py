"""Capture Create stock routes after applying progression overrides."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

PACK = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"
SOURCE = Path(__file__).with_name("mechanisms.json")
PARTS = set("""
andesite_alloy andesite_alloy_block shaft cogwheel large_cogwheel metal_girder chute smart_chute
fluid_valve fluid_pipe fluid_tank mechanical_pump hand_crank depot mechanical_bearing belt_connector
mechanical_piston piston_extension_pole propeller encased_fan brass_funnel millstone filter
andesite_casing brass_casing copper_casing mechanical_press crushing_wheel golden_sheet brass_hand
rose_quartz polished_rose_quartz electron_tube precision_mechanism
""".split())


def capture(jar, pack=PACK):
    folder = "create/recipe/"
    with ZipFile(jar) as z:
        files = {p[5:]: json.loads(z.read(p)) for p in z.namelist()
                 if p.startswith("data/" + folder) and p.endswith(".json")}
    files.update({p.relative_to(pack).as_posix(): json.loads(p.read_text())
                  for p in (pack / folder).rglob("*.json")})
    alternate = "exile_core/recipe/gtnh/assembly/precision_mechanism_screwed.json"
    files[alternate] = json.loads((pack / alternate).read_text())
    routes = {}
    for name, row in sorted(files.items()):
        if row.get("type") == "neoforge:false":
            continue
        results = row.get("results", [row.get("result")])
        if not any(isinstance(x, dict) and x.get("id") in {"create:" + k for k in PARTS}
                   for x in results):
            continue
        if row.pop("neoforge:conditions", []) not in ([], [{"type": "neoforge:mod_loaded", "modid": "create"}]):
            raise ValueError(name)
        row.pop("_comment", None)
        routes[name] = row
    return routes


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("jar", type=Path)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    rows = capture(args.jar)
    if args.write:
        SOURCE.write_text(json.dumps(rows, indent=2) + "\n")
    elif rows != json.loads(SOURCE.read_text()):
        raise SystemExit("stale Create routes")
    print(len(rows), "Create routes")
