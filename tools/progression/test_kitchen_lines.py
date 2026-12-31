"""Compare the hand kitchen and Create routes, including entire assemblies and vessel returns."""
import argparse
from collections import Counter
from itertools import combinations
import json
from pathlib import Path

import world

DC = "delightfulcreators:"
FD = "farmersdelight:"
BOWL = "minecraft:bowl"
BOTTLE = "minecraft:glass_bottle"
ROOT = Path(world.ROOT)


def inputs(recipe):
    if "pattern" in recipe:
        return [recipe["key"][s] for line in recipe["pattern"] for s in line if s != " "]
    return recipe["ingredients"]


def token(x):
    """Keep each alternative set in one slot. Do not count exclusions as additional inputs."""
    if isinstance(x, list):
        return tuple(sorted(map(token, x), key=str))
    if "children" in x:
        return token(x["children"])
    if "base" in x:
        return ("difference", token(x["base"]), token(x["subtracted"]))
    if "amount" in x:
        return (x.get("fluid") or "#" + x["tag"], x["amount"])
    return x.get("item") or x.get("id") or "#" + x["tag"]


def count(slots, substitutes=None):
    costs = map(token, slots)
    return Counter((substitutes or {}).get(key, key) for key in costs)


def check(pack):
    errors = []
    live = {k: v for k, v in pack.recipes.items() if k not in pack.disabled and pack.possible(v)}
    line = {k[len(DC):]: v for k, v in live.items() if k.startswith(DC)}
    hand = {}
    for k, recipe in live.items():
        result = recipe.get("result")
        if k.startswith(FD) and not k.endswith("_from_slices") and isinstance(result, dict) and "id" in result:
            hand.setdefault(result["id"], []).append(recipe)

    def expect(ok, msg):
        if not ok:
            errors.append(msg)

    def same_cost(key, route, steps, substitutes=None):
        out = route["results"][0]
        for base in hand.get(out["id"], []):
            if base["result"].get("count", 1) != out.get("count", 1):
                continue
            charges = inputs(base) + ([base["container"]] if "container" in base else [])
            if count(charges) == count(steps, substitutes):
                return
        errors.append(f"{key} has no matching hand portion for {out['id']}")

    def choices(x):
        if isinstance(x, list):
            return set().union(*(choices(y) for y in x))
        if "children" in x:
            return choices(x["children"])
        if "base" in x:
            return choices(x["base"]) - choices(x["subtracted"])
        return {x["item"]} if "item" in x else set(pack.resolve(world.tag_key(x["tag"])))

    # A pressed portion spends one flour for each grain the hand recipe grinds.
    cereals = choices({"tag": "exile_core:flour_grains"})
    expect(bool(cereals) and choices({"tag": "c:crops/wheat"}) <= cereals, "wheat must still make flour")
    portions = {("#c:milk", 250): "#c:drinks/milk", ("#c:honey", 250): "minecraft:honey_bottle",
                (DC + "tomato_sauce", 333): FD + "tomato_sauce", "create:wheat_flour": "#exile_core:flour_grains"}
    soups = json.loads((ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/beverages/soups.json").read_text())
    soups[FD + "glow_berry_custard"] = {"fluid": DC + "glow_berry_custard", "container": BOTTLE, "mb": 250}
    fills = [r for r in line.values() if r["type"] == "create:filling"]
    expect(len(fills) == len(soups) == 16, "check the soup and custard serving inventory")
    for item, row in soups.items():
        fluid, mb, vessel = row["fluid"], row["mb"], row["container"]
        name = item.split(":")[1]
        expect(mb == (250 if vessel == BOTTLE else 333), item + " serving")
        fill = [r for r in fills if r["results"][0]["id"] == item]
        drain = [r for k, r in live.items() if r.get("type") == "create:emptying"
                 and r.get("ingredients") == [{"item": item}]]
        mix = [r for r in line.values() if r["type"] == "create:mixing"
               and r["results"][0].get("id") == fluid]
        if not len(fill) == len(drain) == len(mix) == 1:
            errors.append(f"{item} needs one mixer, fill and drain, found {len(mix)}, {len(fill)}, {len(drain)}")
            continue
        pour, empty, basin = fill[0], drain[0], mix[0]
        ingredient = pour["ingredients"][1]
        if "tag" in ingredient:
            ns, path = ingredient["tag"].split(":")
            tag = ROOT / f"datapacks/exile-progression/data/{ns}/tags/fluid/{path}.json"
            ids = json.loads(tag.read_text())["values"]
            expect(fluid in [x if isinstance(x, str) else x["id"] for x in ids], item + " missing fluid")
        else:
            expect(ingredient.get("fluid") == fluid, item + " wrong spout")
        expect(pour["ingredients"][0] == {"item": vessel} and ingredient["amount"] == mb
               and pour["results"][0].get("count", 1) == 1, item + " fill")
        expect(empty["results"] == [{"id": vessel}, {"amount": mb, "id": fluid}], item + " drain")
        expect(basin["results"] == [{"amount": mb, "id": fluid}] and basin.get("heat_requirement") == "heated",
               item + " mixer")
        pot = live[FD + "cooking/" + name]
        expect(pot["result"]["id"] == item and pot["result"].get("count", 1) == 1
               and count(inputs(basin), {**portions, (DC + "cooked_rice", 333): "#c:crops/rice"})
               == count(inputs(pot)), item + " pot and basin disagree")

    starter = line["deploying/incomplete_pasta_dish"]
    expect(count(inputs(starter)) == Counter([BOWL, "#c:foods/pasta"]), "pasta preparation")
    first = {}
    for key, r in line.items():
        if r["type"] != "create:sequenced_assembly":
            continue
        name = key.split("/")[-1]
        transition = r["transitional_item"]["id"]
        costs = [r["ingredient"]]
        changes = portions.copy()
        if name.startswith("pasta_") or name in ("vegetable_noodles", "squid_ink_pasta"):
            changes[DC + "incomplete_pasta_dish"] = "#c:foods/pasta"
        if name in ("fried_rice", "mushroom_rice"):
            changes[FD + "cooked_rice"] = "#c:crops/rice"
        if name == "pasta_with_meatballs":
            changes[FD + "beef_patty"] = FD + "minced_beef"
        if name == "pasta_with_mutton_chop":
            changes["#c:foods/cooked_mutton"] = "#c:foods/raw_mutton"
        steps = r["sequence"]
        first[key] = (choices(costs[0]), choices(steps[0]["ingredients"][1]))
        for step in steps:
            start, applied = step["ingredients"]
            expect(start == {"item": transition} and step["results"] == [{"id": transition}], key + " intermediate")
            expect(step["type"] == ("create:filling" if "amount" in applied else "create:deploying"), key + " station")
            if "amount" not in applied:
                expect(bool(choices(applied)), key + " empty ingredient")
            costs.extend([applied] * r["loops"])
        same_cost(key, r, costs, changes)
    expect(len(first) == 29, "assembly inventory")
    for key, (items, tools) in first.items():
        expect(items and tools, key + " missing start")
    for (a, (ia, ta)), (b, (ib, tb)) in combinations(first.items(), 2):
        expect(not (ia & ib and ta & tb), f"ambiguous first deployment for {a} and {b}")
    for key in ["compacting/cake", "compacting/honey_cookie", "compacting/sweet_berry_cookie",
                "deploying/cabbage_rolls"]:
        r = line[key]
        costs = inputs(r)
        if key == "compacting/cake":
            expect(token(costs[-1]) == ("#c:milk", 750), "cake requires three bottles of milk")
            costs = costs[:-1] + [{"tag": "c:drinks/milk"}] * 3
        same_cost(key, r, costs, portions)
    cookie = line["compacting/cookie"]
    expect(cookie["results"] == [{"id": "minecraft:cookie", "count": 8}]
           and count(inputs(cookie)) == Counter(["minecraft:cocoa_beans", "create:wheat_flour", "create:wheat_flour"]),
           "cookie press")
    juice = line["mixing/melon_juice"]
    expect(juice["results"] == [{"id": "exile_core:melon_juice", "amount": 250}], "melon juice")
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", type=Path, required=True)
    errors = check(world.load(parser.parse_args().index))
    if errors:
        raise SystemExit("\n".join(errors))
    print("Kitchen lines OK. 16 vessel cycles, 29 assemblies, four press recipes, two deployers and melon juice.")
