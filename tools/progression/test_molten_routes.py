"""Effective mixer, smeltery and mould contracts for the full pack (#3751)."""
import argparse
import json
from collections import defaultdict
from pathlib import Path

import world
from repo_paths import CONTENT_INDEX

SPEC = Path(__file__).parent / "generators/_waves/fit_wave_1201_molten.json"
MOLD = "molten_metals:ingot_mold"
FILLED = "exile_tinkers:filled_ingot_mold"
LATE = {"manyullyn", "hepatizon", "queens_slime", "cinderslime", "netherite", "titanium_alloy"}
SOLIDS = {
    ("cinderslime", "tconstruct:scorched_stone", 250): {"item": "tconstruct:scorched_brick"},
    ("cinderslime", "c:molten_cobalt", 10): {"tag": "c:nuggets/cobalt"},
    ("hepatizon", "tconstruct:molten_quartz", 100): {"tag": "c:gems/quartz"},
    ("queens_slime", "c:magma", 250): {"item": "minecraft:magma_cream"},
    ("slimesteel", "tconstruct:seared_stone", 250): {"item": "tconstruct:seared_brick"},
}


def check(pack):
    spec = json.loads(SPEC.read_text())
    errors, seen = [], {MOLD}
    melts = defaultdict(list)
    for key, r in pack.recipes.items():
        if key in pack.disabled or not pack.possible(r) or r.get("type") != "tconstruct:melting":
            continue
        if isinstance(r.get("ingredient"), dict) and "tag" in r["ingredient"]:
            melts[r["ingredient"]["tag"]].append(r["result"])

    def expect(ok, detail):
        if not ok:
            errors.append(detail)

    def fluids(tag, visited=frozenset()):
        if tag in visited:
            return set()
        ns, name = tag.split(":")
        out = set()
        for item in pack.tags.get(f"{ns}:fluid/{name}", ()):
            if item.startswith("#"):
                out.update(fluids(item[1:], visited | {tag}))
            else:
                out.add(item)
        return out

    def same(out, fluid, amount):
        return out.get("amount") == amount and (
            out.get("fluid") == fluid or ("tag" in out and fluid in fluids(out["tag"])))

    def route(path, kind, ins, outs, heat=None):
        key = "molten_metals:" + path
        seen.add(key)
        r = pack.recipes.get(key, {})
        expect(key not in pack.disabled and pack.possible(r), key + " disabled")
        expect(r.get("type") == "create:" + kind and r.get("heat_requirement") == heat, key + " process")
        expect(r.get("ingredients") == ins and r.get("results") == outs, key + " inputs or output")
        for cond in r.get("neoforge:conditions", []):
            if cond["type"] == "neoforge:item_exists":
                expect(cond["item"] in pack.items, key + " missing " + cond["item"])
        for x in ins:
            if "tag" in x and "amount" not in x:
                expect(pack.resolve(world.tag_key(x["tag"])).difference(pack.cut), key + " empty " + x["tag"])

    native_casts = [v for k,v in pack.recipes.items() if k not in pack.disabled and pack.possible(v)
                    and v.get("type") == "tconstruct:casting_table" and isinstance(v.get("cast"),dict)
                    and isinstance(v.get("fluid"),dict)]
    paired = 0
    for metal in spec["covered"]:
        name, fluid = metal["metal"], metal["fluid"]
        expect(fluid in fluids(metal["tag"]), name + " pour tag")
        heat = "superheated" if metal["act"] >= 4 else "heated"
        for form, group, amount in [("ingot", "ingots", 90), ("nugget", "nuggets", 10), ("block", "storage_blocks", 810)]:
            if form != "ingot" and not metal[form]:
                continue
            tag = f"c:{group}/{name}"
            route(f"melting/{name}_from_{form}", "mixing", [{"tag": tag}], [{"id": fluid, "amount": amount}], heat)
            if tag in melts:
                paired += 1
                expect(all(same(x, fluid, amount) for x in melts[tag]), tag + " smeltery disagreement")
        for use, consumed in (("single_use", True), ("multi_use", False)):
            choices = [v for v in native_casts if v["cast"].get("tag") == f"tconstruct:casts/{use}/ingot"
                       and same(v["fluid"], fluid, 90)]
            expect(len(choices)==1, f"{name} {use}: {len(choices)} table recipes")
            for recipe in choices:
                result = recipe["result"]
                expect(result in (metal["ingot"], {"tag":"c:ingots/"+name}), name+" ingot output "+str(result))
                expect(recipe.get("cast_consumed",False)==consumed and recipe.get("cooling_time",0)>0, name+" cast or cooling")
        held = {"exile_tinkers:mold_fluid": fluid}
        filled = [{"type": "neoforge:components", "items": FILLED, "components": held}]
        for old in ("pouring/", "quenching/"):
            expect("molten_metals:" + old + name not in pack.recipes, name + " retained competing casting recipe")
        route("draining/" + name, "emptying", filled, [{"id": MOLD}, {"id": fluid, "amount": 90}])
    recovery = pack.recipes.get(MOLD, {})
    expect(recovery.get("type") == "tconstruct:melting" and recovery.get("ingredient") == {"item": MOLD}
           and recovery.get("result") == {"tag": "c:molten_iron", "amount": 450}, "legacy mold recovery")
    expect(paired >= 124, f"only {paired} shared smeltery melts")

    late = {a["alloy"]: a["result"]["id"] for a in spec["alloys"] if a["act"] >= 5}
    expect(late.keys() == LATE and fluids("exile_core:keeper_alloys") == set(late.values()), "Keeper alloys")
    expect("exile_frontier:keepers_crucible" in pack.tags.get("exile_tinkers:block/alloy_crucibles", ()), "crucible tag")
    for a in spec["alloys"]:
        name, result = a["alloy"], a["result"]
        r = pack.recipes.get(a["recipe"], {})
        expect(a["recipe"] not in pack.disabled and pack.possible(r) and r.get("type") == "tconstruct:alloy"
               and same(r.get("result", {}), result["id"], result["amount"]), name + " alloy yield")
        expect([{k: v for k, v in x.items() if k != "type"} for x in a["inputs"]] == r.get("inputs"), name + " alloy inputs")
        ins = [SOLIDS.get((name, x.get("tag"), x["amount"]), x) for x in a["inputs"]]
        expect(sum("amount" in x for x in ins) == 2 and a["opens"] >= a["act"], name + " basin or act")
        route("alloying/" + name, "mixing", ins, [result], "superheated" if a["opens"] >= 4 else "heated")

    active = {k for k, v in pack.recipes.items() if k.startswith("molten_metals:") and k not in pack.disabled and pack.possible(v)}
    expect(active == seen and len(seen) == 201, f"unexpected metal routes {sorted(active ^ seen)}")
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", default=CONTENT_INDEX)
    issues = check(world.load(parser.parse_args().index))
    if issues:
        raise SystemExit("\n".join(issues))
    print("53 legacy drains, 135 melts and 12 alloy recipes passed.")
