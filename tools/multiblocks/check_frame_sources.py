"""Check a concrete Survival route to the stock for every plan, including machine prerequisites.

Use the checked-in progression index plus the same local recipe overlays, tag expansion,
recipe removals, unification and station assignments as check_duplicate_recipes.py. Report
one build order, not a list of everything potentially obtainable. A clue never grants its
result. Gathering is a boundary; the test does not simulate world generation, drop odds,
timing, FE transfer, skill levelling or player input.
"""
from argparse import ArgumentParser
from collections import Counter
from dataclasses import dataclass
from pathlib import Path
import json
import math
import sys

import frame_stock as stock
import working_parts as parts
import installation_stock as installation
import stellar_stock
import supply_checks

sys.path.insert(0, str(parts.ROOT / "tools/progression"))
sys.path.insert(0, str(parts.ROOT / "tools/advancements"))
import check_duplicate_recipes as recipes
from ingredient_rewrite import converts
from ids import Ids
from recipe_stations import StationModel, Unifier

GATHER = {"find", "gather", "pick", "dig", "mine", "grow", "hunt", "cut", "fell", "site", "earn"}
GRID = {"exile_core:" + x for x in ("crafting_stump", "workbench", "engineering_bench", "grand_assembly_table", "arcana_bench")}
RINGS = {3: "exile_commons:garnet_bead", 4: "job:fourth", 5: "job:fifth", 6: "job:sixth"}
FLUID = {"minecraft:water": "minecraft:water_bucket", "minecraft:lava": "minecraft:lava_bucket",
         "create_enchantment_industry:experience": "job:resonance"}


def require(test, why):
    if not test:
        raise ValueError(why)


def read_world(root=parts.ROOT):
    raw, tagdata, items, mods = recipes.load_index(recipes.CONTENT_INDEX)
    original = set(raw)
    roots = recipes.OUR_ROOTS
    origin = recipes.load_ours(raw, tagdata, mods)
    # The index omits optional entries from the bundled Oritech fork. Resolve the
    # actual clump alternatives before checking the nickel centrifuge plan.
    path = root / "mods/oritech/common/src/main/generated/data/c/tags/item/clumps/nickel.json"
    for entry in stock.load(path)["values"]:
        if isinstance(entry, dict) and entry["id"] in items:
            tagdata["c:clumps/nickel"].add(entry["id"])
    tags = recipes.Tags(tagdata)
    ctx = {"mods": mods, "items": items, "tags": tags}
    raw = {k: j for k, j in raw.items() if recipes.conditions_hold(j, ctx)}
    recipes.recipe_rules.load().drop(raw)
    installation.apply_recipes(raw)
    swaps = {}
    for root in roots:
        for path in sorted(Path(root).glob("*/exile/ingredient_swaps/*.json")):
            swaps.update(stock.load(path).get("swaps", {}))
    return Pack(raw, tags, origin, (Unifier(tags), StationModel(tags, roots), original), swaps, items)


@dataclass
class Pack:
    raw: dict
    tags: object
    origin: dict
    world: tuple
    swaps: dict
    items: set[str]

    def supply(self):
        """Check quantities and consumables that a set of ingredient ids cannot express."""
        brine = self.raw["exile_core:mixing/brine"]
        water, salt = brine["ingredients"]
        require(brine["type"] == "create:mixing" and water.get("amount") == 1000
                and water.get("fluid") == "minecraft:water" and salt == {"tag": "c:dusts/salt"}
                and "chemlib:sodium_chloride_dust" in self.tags.items(salt["tag"])
                and brine["results"] == [{"id": "exile_core:brine", "amount": 1000}], "brine yield")
        for rid, fluid, mb in (
            ("create:filling/blaze_cake", "minecraft:lava", 250),
            ("exile_core:pressing/minecraft/bone_block", "minecraft:water", 100),
            ("exile_core:pressing/minecraft/redstone_block", "minecraft:water", 100),
            ("chemlib:mixing/salt_from_water", "minecraft:water", 1000),
            ("ae2:exile/charged_certus_quartz_crystal_filling", "create_enchantment_industry:experience", 100),
        ):
            amounts = [(v["fluid"], v["amount"]) for v in self.raw[rid]["ingredients"] if "fluid" in v]
            require(amounts == [(fluid, mb)], f"{rid} fluid cost")
        for value, costs in {
            "mana": {"ars_nouveau:mana_infusion/source_gem": 5000,
                     "botania:mana_infusion/mana_diamond": 10000, "botania:mana_infusion/mana_diamond_block": 90000,
                     "botania:mana_infusion/mana_pearl": 6000, "botania:mana_infusion/managlass": 150,
                     "botania:mana_infusion/manasteel_ingot": 3000, "neovitae:resonant/infusion/tabula_rasa": 100000},
            "sourceCost": {"botania:apparatus/alfglass": 100, "botania:apparatus/terrasteel_ingot": 5000,
                           "neovitae:resonant/apparatus/blood_stained_glass": 500},
            "bloodNeeded": {"neovitae:ara_vitae/bucket_life": 1000, "neovitae:ara_vitae/sands_of_vitae": 250},
        }.items():
            for rid, amount in costs.items():
                require(self.raw[rid][value] == amount, f"{rid} changed {value} cost")
                if value == "bloodNeeded":
                    require(self.raw[rid]["minTier"] == 0, f"{rid} now requires an upgraded altar")
        for name in ("kama", "pickaxe"):
            require(self.raw["tconstruct:tools/building/" + name]["result"] == "tconstruct:" + name, name)
        hard = self.tags.items("exile_tinkers:hard_knapping_stones")
        require("minecraft:flint" in hard, "Wake flint must be knappable")
        mix = self.raw["create_enchantment_industry:mixing/liquid_resonance"]
        require(mix.get("heat_requirement") == "heated" and mix["type"] == "create:mixing", "Resonance heat")
        amethyst, lapis, water = mix["ingredients"]
        require({"amethyst", "lapis"} == {c["tag"].split("/")[-1] for c in (amethyst, lapis)},
                "Resonance gems")
        require(water.get("fluid") == "minecraft:water" and water.get("amount") == 250, "Resonance water")
        require(mix["results"] == [{"id": "create_enchantment_industry:experience", "amount": 100}],
                "Resonance yield")
        cast = self.raw["exile_tinkers:smeltery/casting/starsteel/star"]
        require(cast["type"] == "tconstruct:casting_basin" and cast["cast_consumed"]
                and cast["cast"] == {"item": "minecraft:nether_star"}
                and cast["result"] == {"item": "exile_tinkers:starsteel_ingot", "count": 8}
                and cast["fluid"] == {"tag": "c:molten_steel", "amount": 720}, "Starsteel materials")
        for tag, item in stock.EXAMPLES.items():
            require(item in self.tags.items(tag[1:]), f"{item} no longer belongs to {tag}")

    def cell(self, value):
        if isinstance(value, dict) and "fluid" in value:
            return {FLUID[value["fluid"]]}
        options = recipes.ingredient(value, self.tags) or set()
        return self.normalize(options)

    def normalize(self, options, recipe=None):
        unifier = self.world[0]
        if len(options) == 1 and next(iter(options)).startswith("{"):
            wrapper = json.loads(next(iter(options)))
            if wrapper.get("type") == "tconstruct:no_container":
                options = recipes.ingredient(wrapper["match"], self.tags)
        options = unifier.items(options)
        if len(options) == 1:
            key = next(iter(options))
            if key in self.swaps and not (recipe and converts(recipe, self.swaps[key])):
                options = unifier.items(recipes.ingredient(self.swaps[key], self.tags) or set())
        return options

    def result(self, item, result):
        if isinstance(result, str):
            return item == self.world[0].item(result)
        if isinstance(result, dict):
            if "tag" in result:
                return item in self.world[0].items(self.tags.items(result["tag"]))
            return self.result(item, result.get("id", result.get("item")))
        return False

    def inspect(self, item, rid):
        require(rid in self.raw, f"{item} cites absent or removed recipe {rid}")
        row = self.raw[rid]
        record = recipes.read(rid, row, self.tags, self.origin, self.world)
        kind = row["type"]
        results = row.get("results", [row.get("result", row.get("output"))])
        if kind == "celestech:fabricador":
            require(row["tier"] in range(1, 6), f"unknown Stellar Fabricator tier in {rid}")
            results = [row["salida"]]
        elif kind == "celestech:plasma_arc_furnace":
            if item == "celestech:solar_alloy":
                require(not row.get("fluidos_entrada") and row["ticks"] == 400, "check arc furnace alloy")
            else:
                require(row["fluidos_entrada"] == [{"amount": 100, "tag": "c:argon"}]
                        and row["ticks"] == 600, "recheck argon and timing")
            results = [slot["item"] for slot in row["salidas"]]
        result = next((out for out in results if self.result(item, out)), None)
        require(result, f"{rid} does not produce {item}")
        count = result.get("count", 1) if isinstance(result, dict) else 1
        if rid in {supply_checks.BELL, supply_checks.ANVIL}:
            cells, where = supply_checks.inputs(self, rid, row)
        elif kind in {"celestech:fabricador", "celestech:plasma_arc_furnace"}:
            cells = [self.cell(v) for v in row["entradas"] for _ in range(v.get("count", 1))]
            where = kind
        elif kind == "extendedae:crystal_assembler":
            where = kind
            cells = [self.cell(slot["ingredient"]) for slot in row["input_items"]
                     for _ in range(slot.get("amount", 1))]
        elif kind == "draconicevolution:fusion_crafting":
            catalyst = row["catalyst"]
            if catalyst.get("type") == "draconicevolution:stack":
                cells = [self.cell({"item": catalyst["items"]})] * catalyst["count"]
            else:
                cells = [self.cell(catalyst)]
            require(all(v["consume"] for v in row["ingredients"]), f"check injectors for {rid}")
            cells.extend(self.cell(v["ingredient"]) for v in row["ingredients"])
            where = kind
        elif kind == "tconstruct:retextured_casting_basin":
            # Trace each pour back through the melting recipe, including the larger paid volume.
            fluid = row["fluid"]
            metal = {"c:molten_copper": "metal/copper/ingot", "tconstruct:molten_obsidian": "obsidian/block"}
            melt = self.raw["tconstruct:smeltery/melting/" + metal[fluid["tag"]]]
            product = melt["result"]
            amount, remainder = divmod(fluid["amount"], product["amount"])
            require(product.get("fluid", product.get("tag")) == fluid["tag"] and amount and not remainder,
                    f"check casting volume for {rid}")
            cells = [self.cell(row["cast"])] + [self.cell(melt["ingredient"])] * amount
            where = "tconstruct:casting_basin"
        elif kind == "tconstruct:casting_table":
            # A table takes a fraction of a block. Quote a full melt, including repeated dry pours.
            fluid = row["fluid"]
            melt = self.raw["tconstruct:smeltery/melting/obsidian/block"]
            lava = self.raw["tconstruct:smeltery/melting/fuel/lava"]
            require("cast" not in row and fluid["tag"] == melt["result"]["fluid"]
                    and 0 < fluid["amount"] <= melt["result"]["amount"]
                    and melt["temperature"] <= lava["temperature"], f"check table or heat for {rid}")
            pours, remainder = divmod(melt["result"]["amount"], fluid["amount"])
            require(not remainder, f"check table remainder for {rid}")
            count *= pours
            cells, where = [self.cell(melt["ingredient"])], kind
        elif kind == "immersiveengineering:turn_and_copy":
            # IE accepts the original shaped crafting pattern on the stump, even if it can rotate.
            cells = [self.cell(row["key"][c]) for line in row["pattern"] for c in line if c != " "]
            where = "exile_core:crafting_stump"
        elif kind == "ars_nouveau:enchanting_apparatus":
            cells = [self.cell(v) for v in [*row["pedestalItems"], row["reagent"]]]
            where = kind
        elif kind == "botania:petal_apothecary":
            cells = [self.cell(v) for v in [*row["ingredients"], row["reagent"]]]
            where = kind
        elif record:
            cells = [self.normalize(cell, row) for cell in record.cells]
            where = record.where
            if where == "minecraft:smelting":
                # KilnRecipes.metal accepts a named ore with a smelting fallback.
                policy = stock.load(parts.DATA / "exile/kiln/pack.json")
                metal = set().union(*(self.cell(k) for k in policy["metal"]))
                if cells[0] <= metal:
                    where = "minecraft:blasting"
                elif cells[0] & metal:
                    raise ValueError(f"{rid} mixes furnace and kiln inputs")
        else:
            ingredients = row.get("ingredients")
            if row["type"] == "oritech:centrifuge_fluid":
                ingredients = [*ingredients, row["fluidInput"]]
            if row["type"] == "tconstruct:casting_basin":
                ingredients = [row["cast"]]
            if isinstance(ingredients, dict):
                ingredients = ingredients.values()
            if not ingredients:
                ingredients = [row.get("ingredient", row.get("input"))]
            cells = [self.cell(v) for v in ingredients]
            where = row["type"]
        for step in row.get("sequence", []):
            for ingredient in step["ingredients"][1:]:
                cells.extend([self.cell(ingredient)] * row.get("loops", 1))
        pattern = row.get("pattern")
        side = max(len(pattern), len(pattern[0])) if pattern else math.ceil(math.sqrt(len(cells)))
        heat = row.get("heat_requirement", "none")
        require(heat in ("none", "heated", "superheated"), f"{rid} has unmodelled heat {heat}")
        return where, cells, side, count, heat


def select(key, cells, known, chosen):
    used = set()
    take = []
    for cell in cells:
        options = set(cell) & known
        require(options, f"{key} needs one of {sorted(cell)[:6]}")
        # Explicit choices win. For generic tags use ordinary oak and glass before
        # alphabetically earlier Archwood or Crystal Glass from a later act.
        preferred = (*chosen, "minecraft:oak_log", "minecraft:oak_planks", "minecraft:oak_slab", "minecraft:glass")
        pick = next((x for x in preferred if x in options), min(options))
        used.add(pick)
        take.append(pick)
    require(set(chosen) <= used, f"{key} cannot use {sorted(set(chosen) - used)}")
    return take


def graph(pack, plans, sources, services):
    needs, evidence = stock.extensions(plans), {}
    for name, jobs in services["jobs"].items():
        needs["job:" + name] = set(jobs)
    for name, example in services["examples"].items():
        key = "job:build_" + name
        bill = example["bill"]
        require(key not in needs and bill and all(type(n) == int and n > 0 for n in bill.values()),
                f"invalid bill for {name}")
        needs[key] = set(bill) | set(example.get("requires", []))
    for name, doc in plans.items():
        required = set(stock.materials(doc))
        if doc.get("form"):
            required.add(stock.TOOL)
        needs["frame:" + name] = required
    needs.update(installation.loader_jobs(sources))
    results = dict(installation.targets())
    for result in set(results.values()):
        require(results.get(sources[result].get("recipe")) == result, f"missing installed result {result}")
    for key, row in sources.items():
        extra = set(row.get("requires", []))
        deps = set(extra)
        if "recipe" in row:
            where, cells, side, count, heat = pack.inspect(key, row["recipe"])
            require(where in services["stations"], f"no equipment defined for {where} in {key}")
            require(cells, f"no inputs for {key}")
            picked = select(key, cells, set(sources) | set(needs), row.get("choose", []))
            deps.update(services["stations"][where])
            recipe = pack.raw[row["recipe"]]
            if where == "draconicevolution:fusion_crafting":
                grades = {"draconium": "basic", "wyvern": "wyvern", "draconic": "awakened", "chaotic": "chaotic"}
                tool = "draconicevolution:" + grades[recipe["techLevel"]] + "_crafting_injector"
                require(tool in extra, f"incorrect injector grade for {key}")
            if where == "celestech:fabricador":
                deps.add(installation.machine(installation.FABRICATOR, recipe["tier"]))
            if where == "celestech:plasma_arc_furnace" and recipe.get("fluidos_entrada"):
                deps.add("job:argon")
            if where in GRID:
                for ring in range(3, side + 1):
                    deps.add(RINGS[ring])
            if heat != "none":
                deps.add("job:superheat" if heat == "superheated" else "job:heat")
            evidence[key] = dict(station=where, count=count, cells=Counter(picked), requires=sorted(deps))
            # Tool wear is separate from the stock spent per batch.
            if recipe["type"] == "exile_core:tool_shapeless":
                tools = {"files": "exile_tinkers:file", "soft_mallets": "exile_tinkers:soft_mallet"}
                retained = {item for tag, item in tools.items()
                            if {"tag": "exile_core:tools/" + tag} in recipe["ingredients"]}
                require(len(retained) == 1 and retained <= set(picked), f"model the tool for {key}")
            elif where == "ae2:inscriber" and recipe["mode"] == "inscribe":
                retained = {k for k in picked if k.endswith("_press")}
            else:
                retained = set()
            for tool in sorted(retained):
                evidence[key]["cells"].pop(tool)
                evidence[key]["requires"].append(tool)
            deps.update(picked)
        else:
            require(deps or row["action"] in GATHER, f"{key} is not a raw material")
            evidence[key] = dict(action=row["action"], requires=sorted(deps))
            if paid := row.get("consumes"):
                require(all(type(n) is int and n > 0 for n in paid.values()), f"bad quantity for {key}")
                evidence[key].update(count=1, cells=paid)
                deps.update(paid)
        needs[key] = deps
    missing = set().union(*needs.values()) - set(needs)
    require(not missing, f"missing sources: {sorted(missing)}")
    return needs, evidence


def layers(needs, removed=()):
    """Least fixed point. Cost, time and location are kept separate from reachability."""
    blocked = set(removed)
    reached = {}
    while True:
        step = [k for k in needs.keys() - reached.keys() - blocked if needs[k] <= reached.keys()]
        if not step:
            return reached
        for key in sorted(step):
            reached[key] = 1 + max((reached[k] for k in needs[key]), default=-1)


def solve(needs):
    reached = layers(needs)
    waiting = needs.keys() - reached.keys()
    if waiting:
        path = [min(waiting)]
        while True:
            choices = needs[path[-1]] & waiting
            follow = min(choices)
            path.append(follow)
            if follow in path[:-1]:
                break
        raise ValueError(f"{len(waiting)} unreachable. " + " -> ".join(path))
    return reached


def controls(graph):
    # Prove that the test notices the original loops and missing power, tools and site services.
    for forgotten, target in [
        ("exile_core:wooden_frame", "exile_core:workbench"),
        ("exile_core:sawhorse", "chipped:carpenters_table"),
        ("exile_core:spalling_stone", "chipped:mason_table"),
        ("job:pit", "exile_core:kiln_bricks"),
        ("job:kiln", "exile_core:firebricks"),
        ("exile_core:firebricks", "frame:bloomery_3"),
        ("exile_core:primitive_machine_frame", "frame:windmill"),
        ("exile_core:wooden_frame", "exile_core:duratium_machine_frame"),
        ("exile_core:steel_machine_frame", "exile_core:hydraulic_press"),
        ("exile_core:firebricks", "frame:greenhouse_5x5"),
        ("exile_core:red_signal_wire", "frame:rbmk_3"),
        ("exile_core:silver_wire", "frame:accumulator_bank"),
        ("tconstruct:pickaxe", "frame:gravel_riddle"),
        ("tconstruct:tool_binding", "minecraft:cobblestone"),
        ("tconstruct:small_blade", "tconstruct:pickaxe"),
        ("exile_core:blast_furnace", "minecraft:iron_ingot"),
        ("tfmg:coal_coke", "minecraft:iron_ingot"),
        ("exile_core:kiln_hatch", "minecraft:glass"),
        ("job:rotation", "create:iron_sheet"),
        ("frame:latex_works", "oritech:processing_unit"),
        ("job:electricity", "oritech:carbon_fibre_strands"),
        ("oritech:machine_fluid_addon", "oritech:nickel_gem"),
        ("create:crushed_raw_nickel", "oritech:nickel_gem"),
        ("frame:grand_assembly", "oritech:atomic_forge_block"),
        ("job:heat", "minecraft:copper_block"),
        ("create:deployer", "create:precision_mechanism"),
        ("exile_core:riddle_mesh", "frame:gravel_riddle"),
        ("minecraft:nether_star", "exile_tinkers:starsteel_ingot"),
        ("exile_core:larder", "frame:curing_chamber"),
        ("tconstruct:seared_drain", "job:build_smeltery"),
        ("tconstruct:seared_table", "job:build_scorched_foundry"),
        ("iceandfire:dragonbone", "job:build_dragonforge_fire"),
        ("iceandfire:dragonforge_ice_input", "job:build_dragonforge_ice"),
        ("iceandfire:dragonforge_lightning_input", "job:build_dragonforge_lightning"),
        ("immersiveengineering:rs_engineering", "job:build_excavator_full"),
        ("complicated_bees:mellarium_output_hatch", "job:build_mellarium"),
        ("frame:heartblood_circle", "botania:gaia_ingot"),
        ("ae2:cell_component_4k", "ae2:quantum_entangled_singularity"),
        ("ae2:quantum_link", "job:build_bridge_pair"),
        ("ae2:singularity", "job:build_bridge_pair"),
        ("ae2:crafting_accelerator", "job:build_crafting_cpu"),
        ("create:mechanical_crafter", "job:build_wheel_crafters"),
        ("oritech:machine_core_1", "job:build_deep_drill"),
        ("create:blaze_cake", "exile_core:sapphire_glass"),
        ("chemlib:sodium_chloride_dust", "chemlib:titanium_ingot"),
        ("tconstruct:tool_binding", "minecraft:white_wool"),
        ("exile_core:brine_bucket", "chemlib:lithium_dust"),
        ("minecraft:glass", "ars_nouveau:source_jar"),
        ("celestech:air_intake", "exile_core:lumen_lens"),
        (installation.LOADER, "celestech:air_intake"),
        ("exile_core:installation_ignition_tower", "celestech:launch_platform"),
        ("exile_core:installation_chaos_cage", "draconicevolution:reactor_core"),
        ("tconstruct:scorched_bricks", "tconstruct:foundry_controller"),
        ("celestech:flare_plasma", "celestech:solar_alloy"),
        ("celestech:solar_alloy_plate", "celestech:degenerate_matter"),
        ("celestech:degenerate_plate", "celestech:pulsing_crystal"),
        ("job:pulsar", "celestech:neutronium"),
        ("celestech:containment_cell_5", "celestech:gravitons"),
        ("celestech:core_iron", "celestech:quantum_circuit"),
        ("celestech:condensed_stellar_wind", "celestech:matter_injector"),
        ("exile_core:installation_stellar_spindle", "celestech:gas_centrifuge"),
        ("exile_core:installation_tank_hoop", "create:fluid_tank"),
        ("exile_core:installation_indexing_carriage", "oritech:assembler_block"),
        ("exile_core:installation_grinding_hub", "create:crushing_wheel"),
        ("frame:sintering_furnace", "superbwarfare:cemented_carbide_ingot"),
        ("botania:pure_daisy", "botania:managlass"),
        ("ars_nouveau:arcane_core", "botania:alfglass"),
        ("minecraft:wheat_seeds", "botania:mana_pool"),
        ("exile_core:engineering_bench", "frame:catalytic_plant"),
        ("exile_tinkers:loose_stone", "frame:windmill"),
    ]:
        require(target not in layers(graph, [forgotten]), f"{target} lost prerequisite {forgotten}")
    for key, late, target in [
        ("oritech:centrifuge_block", "oritech:processing_unit", "exile_core:grand_assembly_table"),
        ("celestech:containment_glass", "oritech:superconductor", "oritech:atomic_forge_block"),
        ("create:mechanical_press", "minecraft:iron_block", "create:iron_sheet"),
        ("minecraft:coal_block", "job:heat", "minecraft:copper_block"),
    ]:
        copy = {**graph, key: graph[key] | {late}}
        require(target not in layers(copy), f"missed circular route for {key}")
    # The first port must work without the vanilla observer, which the pack retires.
    for removed in (stock.EYE, stock.FIRST_CORE):
        missing = layers(graph, [removed])
        for node in graph:
            if node.startswith(("yard:", "cap:")):
                require(node not in missing, f"{node} bypasses {removed}")
        require("frame:gravel_riddle" in missing, "service stock delayed a base machine")
    fresh = layers(graph, ["job:pour", "job:heat", "job:pit", "exile_core:workbench", "exile_commons:garnet_bead"])
    require("frame:gravel_riddle" in fresh, "the first screen must be reachable before firing or buying slots")
    cold = layers(graph, ["job:heat"])
    require("minecraft:coal_block" in cold, "the first burner must be reachable cold")


def available_by(plans, needs, depth, ledger):
    """Earliest act of each chosen path, including the equipment needed to get there."""
    early = {}
    for key in sorted(depth, key=depth.get):
        if key.startswith("frame:"):
            gate = stock.act(plans[key.removeprefix("frame:")])
        elif key.startswith(("job:", "service:", "mount:", "cap:", "yard:", "bay:")):
            gate = 0
        else:
            row = ledger.look("item", key)
            require(row and row.act is not None and row.change not in {"cut", "hide", "merge", "drop"},
                    f"{key} is unavailable in the progression ledger")
            gate = row.act
        early[key] = max([gate, *(early[k] for k in needs[key])])
    for name, frame in plans.items():
        terms = {"frame:" + name, *stock.inputs(name, frame)}
        if stock.runs(frame):
            terms.update({"job:electricity", "job:resonance"})
        for key in terms:
            require(key in early and early[key] <= stock.act(frame),
                    f"{name} in act {stock.act(frame)} needs {key} in act {early.get(key)}")
    return early


def hand_feeds(plans, early):
    """Price optional feeds separately so late materials never gate the first stroke."""
    rows = {}
    for name, frame in plans.items():
        base = frame.get("form", {}).get("process", {})
        if "alternatives" not in base:
            continue
        choices = rows[name] = {}
        for row in [base, *base["alternatives"]]:
            key, product = row["input"], row["output"]
            require(key not in choices and key != product and "effect" not in row, f"{name}: ambiguous feed {key}")
            require(row is base or "alternatives" not in row, f"{name}: nested feeds")
            require(all(type(row[k]) is int and 0 < row[k] <= limit
                        for k, limit in (("cost", 64), ("count", 64), ("recovery", 72000))), f"{name}: bad charge")
            require("requires_mod" not in row or row["requires_mod"] in {key.split(":")[0], product.split(":")[0]},
                    f"{name}: wrong supplier")
            available = max(early["frame:" + name], early[key])
            require(early[product] <= available, f"{name}: {key} skips the gate for {product}")
            choices[key] = dict(act=available, cost=row["cost"], product=product,
                                count=row["count"], ticks=row["recovery"])
    return rows


def batches(plans):
    """Use the live batch costs. Template and companion stay seated after the run."""
    out = {}
    for name, frame in plans.items():
        for r in stock.runs(frame):
            sample = r["sample"]
            require(sample not in out, f"ambiguous sample {sample}")
            require(all(isinstance(r[k], int) and r[k] > 0 for k in ("units", "mb", "fe", "ticks", "amount")),
                    f"{sample} needs positive batch costs and output")
            require(r["mb"] <= 16000 and r["units"] <= 64, f"batch too large for {name}")
            out[sample] = dict(r, plan=name, example=stock.EXAMPLES.get(r["feed"], r["feed"]),
                               mixes=math.ceil(r["mb"] / 100))
    return out


def first_tools():
    """The first screen can use two pieces of flint before it ever produces one."""
    table = parts.ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/loot_table/chests/wake_supplies.json"
    first = stock.load(table)["pools"]
    guaranteed = [p for p in first if p.get("rolls") == 1 and not p.get("conditions")
                  and len(p.get("entries", [])) == 1 and p["entries"][0].get("name") == "minecraft:flint"]
    require(any(fn["count"]["min"] >= 2 for p in guaranteed for fn in p["entries"][0].get("functions", [])
                if fn["function"] == "minecraft:set_count"), "first blade and pick need two flints")
    folder = parts.ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile/knapping"
    for pattern, output in (("pick_head", "pick_head"), ("knife_blade", "small_blade")):
        cut = stock.load(folder / (pattern + ".json"))
        require(cut["result"] == "tconstruct:" + output and
                ("materials" not in cut or "tconstruct:flint" in cut["materials"]), pattern)


def audit(pack, plans, sources, services, report=None):
    first_tools()
    pack.supply()
    stellar_stock.check(pack.raw)
    sources, services = supply_checks.extend(pack, sources, services)
    stock.check_routes(sources, plans)
    needs, evidence = graph(pack, plans, sources, services)
    depth = solve(needs)
    for part, _ in stock.part_rows():
        require(any(item.startswith("exile_") for item in evidence[part]["cells"]),
                f"{part} must use an earlier Exilecraft ingredient")
    supply_checks.native(services, needs, evidence)
    import production_routes
    import production_balance
    routes = {f"{p.stem}/{k}": r for p in production_routes.ROUTES.glob("*.json")
              for k, r in production_routes.read(p).items()}
    production_balance.validate(routes, evidence)
    controls(needs)
    supply_checks.controls(needs, layers)
    for name, doc in plans.items():
        for item in stock.inputs(name, doc):
            require(item in depth, f"{name} cannot get {item}")
    early = available_by(plans, needs, depth, Ids.load())
    feeds = hand_feeds(plans, early)
    production_balance.check_access(routes, early)
    comparisons = production_balance.compare_lines(routes, evidence, pack)
    for part in installation.fittings():
        key = installation.item(part)
        require(early[key] <= part["act"], f"{key} is not reachable in act {part['act']}")
    for name, details in installation.LOADERS.items():
        require(early[name] == details["act"], f"{name} first available in act {early[name]}")
        for tier in details["tiers"]:
            key = installation.machine(name, int(tier))
            require(early[key] <= 9, f"late material in {name} tier {tier}")
    for name, example in services["examples"].items():
        when = early["job:build_" + name]
        require(when <= example["act"], f"{name} cannot be built until act {when}")
    lots = batches(plans)
    if report:
        payload = dict(hand_feeds=feeds, comparisons=comparisons, quotes=production_balance.quotes(services["examples"], depth, evidence),
                       rates=production_balance.rates(routes), depth=depth, rows=evidence, batches=lots, acts=early, examples=services["examples"],
                       needs={k: sorted(v) for k, v in needs.items()})
        Path(report).write_text(json.dumps(payload, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(len(plans), "plans checked by act,", len(lots), "batches,", len(sources), "directions,",
          sum("recipe" in row for row in sources.values()), "recipes,", len(depth), "reachable nodes,",
          max(depth.values()), "steps on the longest chain. Negative controls passed.")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--report", help="Optional JSON build order and chosen alternatives")
    args = parser.parse_args()
    pack = read_world()
    # MultiblockTable skips requires_item plans on profiles without optional Material Blocks.
    plans = stock.frames()
    sources = stock.sources()
    for name, plan in list(plans.items()):
        if "requires_item" in plan and plan["requires_item"] not in pack.items:
            plans.pop(name)
            print("Inactive in this index:", name)
    for key, row in list(sources.items()):
        if "requires_item" in row and row["requires_item"] not in pack.items:
            sources.pop(key)
    audit(pack, plans, sources, stock.load(stock.HERE / "frame_equipment.json"), args.report)
