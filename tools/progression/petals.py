"""Build the stump recipes from the flower tags and the pack's colour roster."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
TAGS = DATA / "exile_core/tags/item/petal_sources"
WILD = DATA / "exile_core/recipe/petals"
BOTANIA = DATA / "botania/recipe"


def recipes():
    colours = json.loads((ROOT / "docs/progression/dyes.json").read_text())["colours"]
    if unknown := {file.stem for file in TAGS.glob("*.json")} - set(colours):
        raise ValueError(f"Unknown flower colours {sorted(unknown)}")

    def loaded(mod):
        return {"type": "neoforge:mod_loaded", "modid": mod}

    def bloom_conditions(tag):
        # Some palettes have no vanilla bloom. Omit them in a dev pack without
        # their providers. The ordinary dye recipes keep working independently.
        path = TAGS / (tag.rsplit("/", 1)[-1] + ".json")
        values = json.loads(path.read_text())["values"]
        mods = {(v if isinstance(v, str) else v["id"]).split(":")[0] for v in values}
        if not mods or any(ns.startswith("#") for ns in mods):
            raise ValueError(f"List the individual flowers in {path}")
        if "minecraft" in mods:
            return []
        return [{"type": "neoforge:or", "values": [loaded(m) for m in sorted(mods)]}]

    def petals(colour, inputs, count=2):
        return {
            "neoforge:conditions": [loaded("botania"), *bloom_conditions(inputs[0]["tag"])],
            "type": "minecraft:crafting_shapeless", "category": "misc", "group": "botania:petal",
            "ingredients": inputs,
            "result": {"count": count, "id": f"botania:{colour}_mystical_petal"},
        }

    for colour in colours:
        # One bloom makes dye. Two vanilla sunflowers already make Spawn seeds.
        # Keep one petal per ordinary bloom and leave both recipes intact.
        if (TAGS / f"{colour}.json").is_file():
            bloom = {"tag": f"exile_core:petal_sources/{colour}"}
            count = 3 if colour == "yellow" else 2
            yield WILD / f"{colour}.json", petals(colour, [bloom] * count, count)

        # The original two alternatives occupy one slot. A role for either individual
        # mushroom does not match that slot. Keep its ID, count and exact dye.
        yield BOTANIA / f"{colour}_shimmering_mushroom.json", {
            "neoforge:conditions": [loaded("botania")],
            "type": "minecraft:crafting_shapeless", "category": "misc", "group": "botania:mushroom",
            "ingredients": [{"tag": "exile_core:foraged_mushrooms"}, {"item": f"minecraft:{colour}_dye"}],
            "result": {"count": 1, "id": f"botania:{colour}_shimmering_mushroom"},
        }

    # Pitchers are the only ordinary cyan dye flower. A blue bloom supplies the
    # blue half of the usual blue + green mixture without spending a second flower.
    yield WILD / "cyan_from_blue.json", petals("cyan", [
        {"tag": "exile_core:petal_sources/blue"}, {"tag": "c:dyes/green"}])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    expected = dict(recipes())
    stale = set(WILD.glob("*.json")) - expected.keys()
    stale.update(set(BOTANIA.glob("*_shimmering_mushroom.json")) - expected.keys())
    for path, recipe in expected.items():
        text = json.dumps(recipe, indent=2) + "\n"
        if path.is_file() and path.read_text() == text:
            continue
        if args.check:
            stale.add(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
    if stale:
        raise SystemExit("Check petal recipes\n" + "\n".join(str(p.relative_to(ROOT)) for p in sorted(stale)))
    print(f"{len(expected)} flower and mushroom recipes")


if __name__ == "__main__":
    main()
