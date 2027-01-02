"""Count the visible controller once and distinguish reusable tools from batch stock."""
from collections import Counter

import frame_stock as stock
import working_parts as parts

TINKERS = parts.ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers"
BELL = "exile_core:casting/bell"
ANVIL = "tconstruct:tables/tinkers_anvil_material"


def check(ok, message):
    if not ok:
        raise ValueError(message)


def inputs(pack, rid, row):
    if rid == BELL:
        melt = "tconstruct:smeltery/melting/"
        ingot = pack.raw[melt + "metal/gold/ingot"]
        bell = pack.raw[melt + "metal/gold/bell"]
        check(row["type"] == "tconstruct:casting_basin" and row.get("cast_consumed")
              and row["cast"] == {"item": "createaddition:iron_rod"}
              and row["result"] == {"item": "minecraft:bell", "count": 1}
              and bell["ingredient"] == {"item": "minecraft:bell"}
              and row["fluid"] == bell["result"] == dict(tag="c:molten_gold", amount=360)
              and ingot["result"] == dict(tag="c:molten_gold", amount=90)
              and "minecraft:gold_ingot" in pack.cell(ingot["ingredient"])
              and ingot["temperature"] <= pack.raw[melt + "fuel/lava"]["temperature"], "bell pour")
        return [pack.cell(row["cast"])] + [{"minecraft:gold_ingot"}] * 4, row["type"]
    metal = row["key"]["m"]
    allowed = stock.load(TINKERS / "tinkering/tags/materials/anvil_metals.json")["values"]
    check(rid == ANVIL and row["type"] == "tconstruct:crafting_shaped_materials"
          and row["pattern"] == ["mmm", " f ", "sss"] and row["parts"] == [metal]
          and row["key"]["f"] == {"item": "exile_core:firebricks"}
          and metal["material"]["tag"] == "exile_tinkers:anvil_metals"
          and any(v.get("id") == "tconstruct:iron" for v in allowed if isinstance(v, dict))
          and "tconstruct:seared_bricks" in pack.cell(row["key"]["s"]), "anvil material")
    return [{"minecraft:iron_block"}] * 3 + [{"exile_core:firebricks"}] + [{"tconstruct:seared_bricks"}] * 3, "exile_core:crafting_stump"


def fittings(pack, sources):
    data = TINKERS / "exile"
    for name in ("bow_limb", "bow_grip", "bowstring", "gun_stock"):
        piece = stock.load(data / f"knapping/{name}.json")
        medium, item = ("cut", "minecraft:string") if name == "bowstring" else ("wood", "minecraft:stick")
        check(medium in piece["media"] and sources[piece["result"]]["consumes"] == {item: 1}, name)
    copper = stock.load(data / "forging/metals/copper.json")
    check(copper["cold_work"] and copper["anvil"] == 0, "cold copper")
    for name in ("gun_barrel", "gun_lock"):
        piece = stock.load(data / f"forging/parts/{name}.json")
        check(sources[piece["result"]]["consumes"] == {"minecraft:copper_ingot": piece["ingots"]}, name)
    gun = stock.load(TINKERS / "exile_tinkers/gun_plans/irons_artifice_musket.json")
    bill = Counter("exile_tinkers:gun_" + p for p in ("stock", "barrel", "lock"))
    bill.update(v["item"] for v in gun["fittings"])
    check(sources[gun["output"]]["consumes"] == bill, "musket fittings")
    bow = pack.raw["tconstruct:tools/building/longbow"]
    check(bow["result"] == "tconstruct:longbow" and bow["result_count"] == 1
          and sources[bow["result"]]["consumes"] == {"tconstruct:bow_limb": 2, "tconstruct:bow_grip": 1,
                                                     "tconstruct:bowstring": 1}, "longbow parts")
    drop, = stock.load(parts.DATA / "loot_table/entities/rumble_sac.json")["pools"]
    check(drop["conditions"] == [{"condition": "minecraft:killed_by_player"}]
          and drop["entries"][0]["name"] == "exile_core:rumble_sac", "drum hide")


def forts():
    folder = parts.DATA / "exile"
    prefix = "exile_core:fortifications/"
    layouts = stock.load(folder / "frame_components.json")
    jobs = {}
    for path in sorted((folder / "multiblocks/fortifications").glob("*.json")):
        doc = stock.load(path)
        table = layouts[prefix + path.stem]
        mark = doc["controller"]
        check(table["controller"] == mark and mark not in table["slots"]
              and doc["keys"][mark] == [doc["properties"]["plan"]["controller"]]
              and sum(line.count(mark) for layer in doc["layers"] for line in layer) == 1, path.stem)
        for key, slot in table["slots"].items():
            check(doc["keys"][key] == slot["base"], f"stale palette {path.stem} {key}")
            doc["keys"][key] = slot["choices"]
        # Unlike a frame with a loose starter, this controller is in the structure.
        jobs["fort_" + path.stem] = dict(act=doc["act"], bill=stock.materials(dict(doc, properties={})))
    check(len(jobs) == 13, "reconcile fort plans")
    return jobs


def extend(pack, sources, services):
    config = stock.load(stock.HERE / "installation_bills.json")
    additions = stock.supplies()
    routes = dict(sources)
    for key, extra in config["directions"].items():
        check(key not in routes, f"duplicate source {key}")
        routes[key] = {**additions[key], **extra}
    fittings(pack, routes)
    provider = pack.raw["extendedae:assembler/ex_pattern_provider"]
    check({"amount": 3, "ingredient": {"tag": "exile_core:crafting_stumps"}} in provider["input_items"],
          "custom assembler needs three crafting stumps")
    examples = {**services["examples"], **forts(), **config["examples"]}
    stations = dict(services["stations"])
    stations["extendedae:crystal_assembler"] = ["extendedae:crystal_assembler", "job:electricity"]
    return routes, dict(services, examples=examples, stations=stations)


def controls(needs, layers):
    parts = stock.load(stock.HERE / "installation_bills.json")["fortStock"]
    check(len(set(parts)) == 13, "reconcile fortification stock")
    for item, job in (("extendedae:concurrent_processor_press", "matrix"), ("cyberspace:virtual_machine_casing", "virtual_machine"),
                      ("oritech:reactor_fuel_port", "reactor"), ("draconicevolution:reactor_injector", "draconic_reactor")):
        check("job:build_" + job not in layers(needs, [item]), f"absent component {item}")
    for item in parts:
        targets = {k for k, v in needs.items() if k.startswith("job:build_fort_") and item in v}
        check(targets and not targets.intersection(layers(needs, [item])), f"missing stock control {item}")


def native(services, needs, rows):
    import installations
    import installation_stock as stockroom
    config = stock.load(stock.HERE / "installation_bills.json")
    refs = config["installations"]
    check(len(refs) == len(installations.SPECS), "installation bindings")
    for spec in installations.SPECS:
        ref = refs[spec["name"]]
        if "host" in spec:
            check(ref["loader"] == spec["host"] in stockroom.LOADERS, spec["name"])
            continue
        results = set(spec["recipes"].values())
        for target in results:
            row = rows[target]
            if "part" in spec:
                part = stockroom.item(spec)
                check(row["cells"].get(part) == spec["count"], f"{target} fitting count")
            for name in ref["examples"]:
                bill = services["examples"][name]["bill"]
                # Count crafted subassemblies as well as the blocks on the ground.
                seen, todo = set(), list(bill)
                while todo:
                    key = todo.pop()
                    if key not in seen:
                        seen.add(key)
                        todo.extend(rows.get(key, {}).get("cells", {}))
                check(target in seen or (len(results) > 1 and results.intersection(seen)), f"{target} missing from {name}")
    for item in ("extendedae:assembler_matrix_crafter", "extendedae:assembler_matrix_pattern",
                 "extendedae:assembler_matrix_speed"):
        check("extendedae:crystal_assembler" in needs[item], item)
    check("extendedae:concurrent_processor_press" in needs["extendedae:concurrent_processor_print"]
          and "extendedae:concurrent_processor_press" not in rows["extendedae:concurrent_processor_print"]["cells"],
          "retain the concurrent press")
