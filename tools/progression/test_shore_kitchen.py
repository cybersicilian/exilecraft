import world
from pathlib import Path
import json

LURES = "lilis_lucky_lures:"
SACK = LURES + "fish_bag"
PLATES = {LURES + name for name in (
    "salmon_rolls", "uncooked_cod_meal", "cooked_cod_meal", "uncooked_puffer_plater",
    "puffer_plater", "uncooked_tropical_fish", "grilled_tropical_fish",
)}


def check(pack):
    errors = []

    def expect(ok, message):
        if not ok:
            errors.append(message)

    hidden = Path(world.DP) / "c/tags/item/hidden_from_recipe_viewers.json"
    masked = {v["id"] if isinstance(v, dict) else v for v in json.loads(hidden.read_text())["values"]}
    expect(PLATES <= masked and SACK not in masked, "viewer must show only the sack of these eight")
    for item in sorted(PLATES):
        expect(item in pack.items and item in pack.cut, "retain registration but retire " + item)
    owners = {pack.last[i]["replaced_by"] for i in PLATES if i in pack.last}
    expect(len(owners) == len(PLATES), "each dish needs a distinct existing food or ingredient")
    live = {k: v for k, v in pack.recipes.items() if k not in pack.disabled and pack.possible(v)}
    rods, made = set(), set()
    for key, recipe in live.items():
        outputs, ingredients = world.recipe_io(recipe, pack)
        made.update(outputs)
        if any(i.endswith("fishing_rod") for i in outputs):
            rods.add(key)
        expect(PLATES.isdisjoint(outputs), key + " makes a retired dish")
        for label, choices in ingredients:
            if label in PLATES or (choices and PLATES.issuperset(choices)):
                errors.append(key + " needs retired " + label)
    expect(rods == {"tconstruct:tools/building/fishing_rod"}, "rod routes " + str(sorted(rods)))
    for item in sorted(owners - {"minecraft:tropical_fish"}):
        expect(item in made and item not in pack.cut, "no active replacement for " + item)
    sack = live.get(SACK, {})
    expect(sack.get("pattern") == ["###"] * 3 and sack.get("key", {}).get("#") == {"tag": "minecraft:fishes"}
           and SACK in made and SACK not in pack.cut, "pack nine fish for a dock display")
    slab = live.get("oceansdelight:cutting/cutting/elder_guardian_slab", {})
    expect(any(r.get("item") == {"id": "oceansdelight:elder_guardian_slice", "count": 9}
               for r in slab.get("result", [])), "elder guardian slab should yield nine cuts")
    for part in ("elder_guardian_slice", "guardian_tail", "elder_guardian_roll"):
        row = pack.last.get("oceansdelight:" + part, {})
        expect(row.get("act") == "5" and row.get("change") != "cut", part + " follows its source in Act 5")
    return errors


if __name__ == "__main__":
    import argparse
    import os
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", default=os.getenv("CONTENT_INDEX"))
    problems = check(world.load(parser.parse_args().index))
    if problems:
        raise SystemExit("\n".join(problems))
    print("Verified rod progression, dock display, kitchen replacements and guardian cuts.")
