#!/usr/bin/env python3
"""Check the survival roster against the pinned Superb Warfare jar and pack overrides."""
import csv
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
LEVEL = {4: 22, 5: 30, 7: 46, 9: 65, 10: 75}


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


def main(path_to_jar):
    pin = tomllib.loads((ROOT / "pack/mods/superb-warfare.pw.toml").read_text())["download"]
    with path_to_jar.open("rb") as source:
        if hashlib.file_digest(source, pin["hash-format"]).hexdigest() != pin["hash"]:
            sys.exit("Jar does not match the pack pin")
    with (ROOT / "docs/progression/ledger/warfare.csv").open() as f:
        rows = {row["item"]: row for row in csv.DictReader(f)}
    roster = {key.removeprefix("recipe:"): int(row["act"]) for key, row in rows.items()
              if key.startswith("recipe:" + NS) and row["act"].isdigit()}
    gates = {}
    for path in (CORE / "recipe_skills/warfare").glob("*.json"):
        rule = read(path)
        if rule["skill"] != "engineering" or not rule["hard"]:
            sys.exit(f"{path}: expected a hard Engineering rule")
        for key in rule["recipes"]:
            if key in gates:
                sys.exit(f"Duplicate skill rule for {key}")
            gates[key] = rule["level"]
    errors = []
    ammo = set()
    with ZipFile(path_to_jar) as jar:
        recipes, cuts = load_recipes(jar)
        for entity, act in roster.items():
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
            key = NS + "mortar_deployer" if name == "mortar" else entity
            recipe = recipes.get(key, {})
            if name == "mortar":
                valid = output(recipe) == key
            else:
                valid = recipe.get("type") == ASSEMBLY and recipe.get("result", {}).get("entity") == entity
            if not valid:
                errors.append(f"{entity}: no matching build")
            if gates.get(key) != LEVEL[act]:
                errors.append(f"{entity}: expected Engineering {LEVEL[act]}")
    for key in gates:
        if key not in recipes:
            errors.append(f"{key}: gated recipe missing")
    for key, recipe in recipes.items():
        if recipe.get("type") == ASSEMBLY and key not in gates:
            errors.append(f"{key}: assembly missing skill gate")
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
    for key in gates:
        if key in recipes:
            for item in ingredients(recipes[key]):
                if not available(item):
                    errors.append(f"{key}: missing {item}")
    for key in sorted(ammo - supplied):
        errors.append(f"{key}: vehicle ammunition unavailable")
    for key, row in rows.items():
        if key.startswith(NS) and row["change"] in ("keep", "recipe") and key not in supplied:
            if key not in (NS + "container", NS + "small_container"):
                errors.append(f"{key}: no reachable item recipe")
    if errors:
        sys.exit("\n".join(errors))
    print(f"{len(roster)} builds, {len(gates)} gated recipes, {len(ammo)} vehicle ammunition IDs. "
          "All retained item recipes reachable within Superb Warfare.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: check_warfare.py SBW_JAR")
    main(Path(sys.argv[1]))
