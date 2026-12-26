"""Reprice a field camp and two ethanol choices from the pack files. Does not start a game.

python3 tools/progression/route_costs.py [--jar PATH]
Use --camp-only to check the first hearth without a local mod archive. Requires Python 3.11+.
"""
from __future__ import annotations

import argparse
import csv
import sys
from fnmatch import fnmatchcase
from hashlib import sha512
import json
from pathlib import Path
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
PROGRESSION = Path("datapacks/exile-progression/data")
RULES = PROGRESSION / "exile_core/exile/recipe_rules/progression"
CORE = Path("mods/exile-core/src/main/resources/data/exile_core")
DIESEL = "createdieselgenerators"


def load(root: Path, path: Path) -> dict:
    return json.loads((root / path).read_text(encoding="utf-8"))


def require(condition: bool, message: str):
    if not condition:
        raise ValueError(message)


def camp(root: Path) -> dict[str, int]:
    """Prices the world assembly, assuming a carved stump, four planks/log and four sticks/two planks."""
    rules = load(root, RULES / "minecraft.json")["remove"]
    require("minecraft:campfire" in rules, "The vanilla campfire might still compete")
    rest = {}
    for name, layout, keys, item in (
        ("campfire_by_hand", ["SS", "LL"], {"S": "c:rods/wooden", "L": "minecraft:logs_that_burn"}, "minecraft:campfire"),
        ("bow_drill", ["SC", "S "], {"S": "c:rods/wooden", "C": "exile_core:cordage"}, "exile_core:bow_drill"),
    ):
        spec = load(root, CORE / "recipe" / (name + ".json"))
        require(spec["type"] == "minecraft:crafting_shaped" and spec["pattern"] == layout, f"Recheck {name} layout")
        require(spec["key"] == {k: {"tag": v} for k, v in keys.items()}, f"Recheck {name} tags")
        require(spec["result"] == {"id": item, "count": 1}, f"Recheck {name} amount")
        rest[name] = "".join(layout)
    cord = load(root, Path("mods/exile-tinkers/src/main/resources/data/exile_tinkers/recipe/act0/cordage.json"))
    require(cord["ingredients"] == [{"item": "exile_tinkers:plant_fibre"}] * 3, "Recheck cordage inputs")
    require(cord["result"] == {"id": "exile_tinkers:cordage", "count": 1}, "Recheck cordage yield")
    sticks = 4 - rest["campfire_by_hand"].count("S")
    require(sticks == rest["bow_drill"].count("S"), "Recheck spare sticks")
    return {"logs_with_new_stump": 2 + rest["campfire_by_hand"].count("L"), "spare_planks": 2,
            "sticks_before_drill": sticks, "extra_fibre_for_drill": len(cord["ingredients"])}


def plants(root: Path, jar: Path | None = None) -> list[dict]:
    """Read only the pinned recipes. Timing here is the data field, independent of machine speed."""
    meta = tomllib.loads((root / "pack/mods/create-diesel-generators.pw.toml").read_text())
    local = jar or root / "pack-run/client/mods" / meta["filename"]
    expected = meta["download"]
    require(expected["hash-format"] == "sha512", "Unknown pack hash")
    require(sha512(local.read_bytes()).hexdigest() == expected["hash"], "Client jar does not match pack")
    banned = load(root, RULES / (DIESEL + ".json"))["remove"]
    heat = load(root, CORE / "exile/fuel/fluids.json")["fluids"]["#c:ethanol"]
    with (root / "docs/progression/ledger/create-power.csv").open(encoding="utf-8", newline="") as f:
        ledger = {row["item"]: row for row in csv.DictReader(f)}
    values = []
    with ZipFile(local) as z:
        def data(path: str):
            return json.loads(z.read(f"data/{DIESEL}/{path}.json"))
        tags = data("tags/item/fermentable")
        require("minecraft:potato" in tags["values"], "Potato eligibility changed")
        for kind in ("basin", "bulk"):
            recipe = f"{kind}_fermenting/fermentable"
            key = f"{DIESEL}:{recipe}"
            require(not any(fnmatchcase(key, pattern) for pattern in banned), "Pack removes " + key)
            require(not (root / PROGRESSION / DIESEL / ("recipe/" + recipe + ".json")).exists(),
                    "Pack has its own recipe for " + key)
            spec = data("recipe/" + recipe)
            require(spec["ingredients"] == [{"tag": f"{DIESEL}:fermentable"}, {"item": "minecraft:bone_meal"}],
                    "Recheck inputs to " + key)
            output, = spec["results"]
            require(set(output) == {"id", "amount"} and output["id"] == f"{DIESEL}:ethanol", "Recheck " + key)
            station = ledger["recipe:" + key]
            require(station["change"] == "keep", "Review ledger entry for " + key)
            recorded = f'{output["amount"]} mB in {spec["processing_time"]} recipe ticks'
            require(recorded in station["notes"], f"Ledger must confirm {recorded} for {key}")
            volume = output["amount"] * 10
            values.append(dict(machine=kind, act=int(station["act"]), skill=station["skill"],
                               level=int(station["level"]), recipe_ticks=spec["processing_time"],
                               millibuckets_for_ten=volume, gross_MJ=heat * volume / 1000))
    return values


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, help="Local pinned Diesel Generators file")
    parser.add_argument("--camp-only", action="store_true", help="Skip the pinned mod archive")
    args = parser.parse_args()
    print("Four planks per oak log and four sticks per two planks. Starts cold.", camp(ROOT))
    if args.camp_only:
        return
    print("Ten potatoes plus ten bone meal. Data only. No haul or uptime assumptions.")
    for report in plants(ROOT, args.jar):
        print(json.dumps(report, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (FileNotFoundError, ValueError, KeyError) as exc:
        sys.exit(f"Route audit stopped. {exc}")
