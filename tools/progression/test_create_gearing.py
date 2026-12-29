"""Create gearing, research and the exact worktable and burner recipes (#3751)."""
import argparse
import json
from pathlib import Path

import check_matrix
import world
from catalogue_parts import models
from repo_paths import CONTENT_INDEX

ROOT = Path(world.ROOT)
CORE = ROOT / "mods/exile-core/src/main/resources"
DATA = Path(world.DP)


def read(path):
    return json.loads(path.read_text())


def check(pack):
    errors = []

    def expect(ok, message):
        if not ok:
            errors.append(message)

    def active(rid):
        value = pack.recipes.get(rid)
        return value if value and rid not in pack.disabled and pack.possible(value) else {}

    def ingredients(rid):
        return {key for key, choices in world.recipe_io(active(rid), pack)[1]}

    goggles = "exile_tinkers:modifiers/goggles"
    machine = "create_enchantment_industry:smithing/blaze_"
    template = "create_enchantment_industry:enchanting_template"
    subs = check_matrix.load_matrix()[1]
    links = {link["recipe"]: link for s in subs.values() for link in s.get("takes", []) if "recipe" in link}
    for rid in (goggles, machine + "enchanter", machine + "forger"):
        expect(rid in links and check_matrix.recipe_part(pack, links[rid])[0] == "OK", rid)
    fitting = active(goggles)
    expect(fitting.get("type") == "tconstruct:modifier" and fitting.get("inputs") == [{"item": "create:goggles"}]
           and fitting.get("tools") == {"tag": "tconstruct:modifiable/armor/helmets"}
           and fitting.get("allow_crystal") is False and not fitting.get("slots"), "single slotless helmet fitting")
    for kind, centre, sides in (("enchanter", "minecraft:bookshelf", "minecraft:lapis_block"),
                                ("forger", "create:mechanical_press", "minecraft:iron_block")):
        recipe = active(machine + kind)
        grid = [recipe.get("key", {}).get(c, {}).get("item") for row in recipe.get("pattern", []) for c in row if c != " "]
        expect(grid == [centre, sides, template, sides, "create:blaze_burner"], "blaze " + kind)
    fill = active("create_enchantment_industry:filling/enchanting_template")
    expect(fill.get("ingredients") == [{"tag": "c:plates/brass"},
           {"type": "neoforge:single", "fluid": "create_enchantment_industry:experience", "amount": 250}]
           and fill.get("results") == [{"id": template}], "spouted template")

    tiny = "exile_core:dedupe/gnkinetics/crafting/tiny_cogwheel"
    keys = read(CORE / "data/exile_core/exile/recipe_skills/pacing/kinetic-refinements.json")
    expect(keys["skill"] == "engineering" and keys["level"] == 5 and tiny in keys["recipes"]
           and ingredients(tiny) == {"create:shaft", "#minecraft:wooden_buttons"}, "tiny cogwheel pacing")
    for prefix in ("", "large_"):
        source = "gnkinetics:shaftless_" + prefix + "cogwheel"
        rid = f"petrolsparts:cutting/{prefix}coaxial_cogwheel_from_{prefix}shaftless_cogwheel"
        expect(ingredients(rid) == {source}, "coaxial saw input " + source)
    expect("gnkinetics:shaftless_cogwheel" in ingredients("petrolsparts:crafting/differential"), "differential")
    expect("gnkinetics:hollow_large_brass_gear" in ingredients("gnkinetics:crafting/ring_gear"), "brass ring")

    made = set()
    for rid in pack.recipes:
        if rid.startswith(("gnkinetics:", "petrolsparts:")) or rid == tiny:
            made.update(world.recipe_io(active(rid), pack)[0])
    for slug, ns in (("gears-n-kinetics", "gnkinetics"), ("petrols-parts", "petrolsparts")):
        ids = {f"{ns}:{part}" for part in models(slug, ns)}
        taught = set()
        for act in (1, 2):
            tech = read(DATA / f"exile/technology/act{act}/create_core.json")
            current = {i for i in tech["unlocks"] if i.startswith(ns + ":")}
            for item in sorted(current):
                expect(item in ids and item in made and str(act) == pack.last.get(item, {}).get("act"), item)
            taught |= current
        for item in sorted(made & ids):
            if pack.last.get(item, {}).get("change") not in {"hide", "merge", "cut"}:
                expect(item in taught, "no research for " + item)
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", default=CONTENT_INDEX)
    issues = check(world.load(parser.parse_args().index))
    if issues:
        raise SystemExit("\n".join(issues))
    print("Create gear research, goggles and burner recipes passed.")
