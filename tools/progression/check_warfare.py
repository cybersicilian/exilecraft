#!/usr/bin/env python3
"""Check the survival roster against the pinned Superb Warfare jar and pack overrides."""
import csv
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import sys
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "datapacks/exile-progression/data"
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
NS = "superbwarfare:"
ASSEMBLY = NS + "vehicle_assembling"


def read(path):
    return json.loads(path.read_text())


def load_recipes(jar):
    recipes = {}
    prefix = "data/superbwarfare/recipe/"
    for name in jar.namelist():
        if name.startswith(prefix) and name.endswith(".json"):
            recipes[NS + name[len(prefix):-5]] = json.loads(jar.read(name))
    for path in (PACK / "superbwarfare/recipe").rglob("*.json"):
        name = path.relative_to(PACK / "superbwarfare/recipe").with_suffix("")
        recipes[NS + str(name)] = read(path)
    for path in (PACK / "exile_core/recipe").glob("*/superbwarfare/*.json"):
        recipes["exile_core:" + str(path.relative_to(PACK / "exile_core/recipe").with_suffix(""))] = read(path)
    powder = "create:compacting/raw_cemented_carbide_powder"
    recipes[powder] = read(PACK / "create/recipe/compacting/raw_cemented_carbide_powder.json")
    removed = set()
    for path in (PACK / "exile_core/exile/recipe_rules").rglob("*.json"):
        removed.update(read(path).get("remove", []))
    cuts = set(read(PACK / "exile_core/exile/recipe_rules/ledger_cuts.json")["remove_outputs"])
    return {key: value for key, value in recipes.items()
            if key not in removed and output(value) not in cuts}, cuts


def output(recipe):
    if recipe.get("results"):
        return recipe["results"][0].get("id")
    result = recipe.get("result", {})
    if isinstance(result, dict):
        return result.get("id") or result.get("item")
    return result


def ingredients(recipe):
    for value in recipe.get("inputs", []):
        yield value.split()[-1]
    for value in [*recipe.get("key", {}).values(), *recipe.get("ingredients", [])]:
        if isinstance(value, dict):
            if "item" in value:
                yield value["item"]
            if "tag" in value:
                yield "#" + value["tag"]


def rotations(frame):
    cells = {(x, y, z): k for y, layer in enumerate(frame["layers"])
             for z, row in enumerate(layer) for x, k in enumerate(row) if k != " "}
    x0, y0, z0 = next(pos for pos, k in cells.items() if k == frame["controller"])
    blocks = {(x - x0, y - y0, z - z0): frame["keys"][key] for (x, y, z), key in cells.items()}
    for _ in range(4):
        yield blocks
        blocks = {(-z, y, x): block for (x, y, z), block in blocks.items()}


def main(path_to_jar):
    pin = tomllib.loads((ROOT / "pack/mods/superb-warfare.pw.toml").read_text())["download"]
    with path_to_jar.open("rb") as source:
        if hashlib.file_digest(source, pin["hash-format"]).hexdigest() != pin["hash"]:
            sys.exit("Jar does not match the pack pin")
    with (ROOT / "docs/progression/ledger/warfare.csv").open() as f:
        rows = {row["item"]: row for row in csv.DictReader(f)}
    roster = {key.split(":", 1)[1]: row for key, row in rows.items()
              if key.startswith(("recipe:" + NS, "mechanic:" + NS)) and row["act"].isdigit()}
    frames = {}
    errors = []
    for path in (CORE / "multiblocks/emplacements").glob("*.json"):
        frame = read(path)
        job = frame["properties"]["deployment"]
        entity = job["entity"]
        if entity in frames or entity != NS + path.stem:
            errors.append(f"{path}: wrong or duplicate deployment")
        frames[entity] = frame
        cells = Counter("".join("".join(layer) for layer in frame["layers"]))
        cells.pop(" ", None)
        if cells["C"] != 1 or set(cells) != set(frame["keys"]) or not frame.get("form"):
            errors.append(f"{path}: incomplete frame or controller")
        if not frame["properties"].get("strike_controller") or not job["parts"]:
            errors.append(f"{path}: missing hammer strike or parts")
        if any(not isinstance(n, int) or not 0 < n <= 4096 for n in job["parts"].values()):
            errors.append(f"{path}: invalid material count")
    # The matcher leaves blanks unconstrained. No complete frame should also fit a second plan.
    shapes = {key: list(rotations(frame)) for key, frame in frames.items()}
    for key, variants in shapes.items():
        for other, choices in shapes.items():
            if other != key and any(part.items() <= full.items() for full in variants for part in choices):
                errors.append(f"{key}: also matches {other}")
    aircraft = {v["id"] for v in read(CORE.parent / "tags/entity_type/aircraft.json")["values"]}
    expected_aircraft = set()
    for path in (CORE / "recipe_skills").rglob("*.json"):
        rule = read(path)
        if rule.get("hard") and any(k.startswith(NS) or k == "exile_commons:asphalt_paver" for k in rule["recipes"]):
            errors.append(f"{path}: hard skill gate on production")
    ammo = set()
    with ZipFile(path_to_jar) as jar:
        recipes, cuts = load_recipes(jar)
        for entity, row in roster.items():
            name = entity.removeprefix(NS)
            vehicle = "data/superbwarfare/sbw/vehicles/" + name + ".json"
            if vehicle not in jar.namelist():
                errors.append(f"{entity}: no vehicle definition")
                continue
            body = jar.read(vehicle).decode()
            ammo.update(re.findall(r'"(?:Ammo|AmmoType)"\s*:\s*"(superbwarfare:\w+)"', body))
            for alias, item in (("@RifleAmmo", "rifle_ammo"), ("@HeavyAmmo", "heavy_ammo")):
                if alias in body:
                    ammo.add(NS + item)
            if re.search(r'"(?:EngineType|Type)"\s*:\s*"(?:Aircraft|Airplane|Helicopter|AirShip|Tom6)"', body):
                expected_aircraft.add(entity)
            if row["kind"] == "mechanic":
                if entity not in frames or frames[entity]["act"] != int(row["act"]):
                    errors.append(f"{entity}: missing frame or wrong act")
                if entity in recipes or (name == "mortar" and NS + "mortar_deployer" in recipes):
                    errors.append(f"{entity}: duplicate crafting route")
            else:
                recipe = recipes.get(entity, {})
                if recipe.get("type") != ASSEMBLY or recipe.get("result", {}).get("entity") != entity:
                    errors.append(f"{entity}: no matching build")
    if expected_aircraft != aircraft:
        errors.append(f"Aircraft tag mismatch: {expected_aircraft ^ aircraft}")
    if frames.keys() - roster.keys():
        errors.append(f"Unlisted frames: {frames.keys() - roster.keys()}")
    for key, recipe in recipes.items():
        if recipe.get("type") == ASSEMBLY:
            target = recipe["result"].get("entity")
            if target and (target in frames or target not in roster):
                errors.append(f"{key}: unexpected assembly result {target}")
    # Follow reachable item recipes from the components supplied by other mods and the formed furnace.
    supplied = set()
    furnace = read(CORE / "multiblocks/sintering_furnace.json")["properties"]["sintering_furnace"]
    if not any(r["in"] == NS + "raw_cemented_carbide_powder" and r["out"] == NS + "cemented_carbide_ingot"
               for r in furnace["recipes"]):
        errors.append("Sintering Furnace no longer fires carbide")

    def available(item):
        if item == "#" + NS + "ingots/cemented_carbide":
            return NS + "cemented_carbide_ingot" in supplied
        return item not in cuts and (not item.startswith(NS) or item in supplied)

    while True:
        made = {output(recipe) for recipe in recipes.values()
                if output(recipe) and all(available(item) for item in ingredients(recipe))}
        if NS + "raw_cemented_carbide_powder" in supplied:
            made.add(NS + "cemented_carbide_ingot")
        if made <= supplied:
            break
        supplied.update(made)
    for key, recipe in recipes.items():
        if recipe.get("type") == ASSEMBLY:
            for item in ingredients(recipe):
                if not available(item):
                    errors.append(f"{key}: missing {item}")
    for entity, frame in frames.items():
        for item in [*frame["keys"].values(), *frame["properties"]["deployment"]["parts"]]:
            if not available(item):
                errors.append(f"{entity}: missing {item}")
    paver = read(ROOT / "mods/exile-commons/src/main/resources/data/exile_commons/recipe/asphalt_paver.json")
    for item in ingredients(paver):
        if not available(item):
            errors.append(f"asphalt_paver: missing {item}")
    for key in sorted(ammo - supplied):
        errors.append(f"{key}: vehicle ammunition unavailable")
    for key, row in rows.items():
        if key.startswith(NS) and row["change"] in ("keep", "recipe") and key not in supplied:
            if key not in (NS + "container", NS + "small_container"):
                errors.append(f"{key}: no reachable item recipe")
    if errors:
        sys.exit("\n".join(errors))
    print(f"{len(roster) - len(frames)} vehicles, {len(frames)} frames, {len(aircraft)} aircraft, {len(ammo)} ammunition IDs. "
          "All retained item recipes reachable within Superb Warfare.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: check_warfare.py SBW_JAR")
    main(Path(sys.argv[1]))
