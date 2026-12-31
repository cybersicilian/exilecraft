#!/usr/bin/env python3
"""Test a regional replacement against the work its original does.

Run with the same provider index as check_roles.py. The manufacturing replay
also runs this audit after fitting recipes to their final stations.
"""
from __future__ import annotations

import argparse
from collections import Counter
import csv
import json
from pathlib import Path

import check_foods
import petals
import world
from manufacturing.conflicts import added_conflicts
from manufacturing.inventory import Tags, outputs, slots

ROOT = Path(world.ROOT)
DATA = Path(world.DP)
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
TINKERS = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers"
WILD = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
RETIRED = {"cut", "merge", "hide"}


def read(path):
    return json.loads(path.read_bytes())


def entries(values):
    return {v if isinstance(v, str) else v["id"] for v in values}


def members(pack, kind, name):
    """Resolve the pack's block and entity additions, which aren't item tags."""
    def visit(key, seen):
        if key in seen:
            raise ValueError(f"Recursive {kind} tag {key}")
        ns, path = key.split(":")
        values = set(pack.tags.get(f"{ns}:{kind}/{path}", ()))
        file = DATA / ns / "tags" / kind / (path + ".json")
        if file.exists():
            row = read(file)
            if row.get("replace"):
                values.clear()
            values.update(entries(row["values"]))
            values.difference_update(entries(row.get("remove", ())))
        result = {k for k in values if not k.startswith("#")}
        for nested in values - result:
            result.update(visit(nested[1:], seen | {key}))
        return result
    return visit(name, set())


def live(pack, item):
    return item in pack.items and pack.last.get(item, {}).get("change") not in RETIRED


def missing(label, expected, actual):
    if absent := set(expected) - set(actual):
        yield f"{label} missing {', '.join(sorted(absent))}"


def receives(tags, recipe, expected, minimum=1):
    """All choices must work in the same slot, repeated if the job requires a batch."""
    return sum(expected <= tags.choices(slot) for slot in slots(recipe)) >= minimum


def check_job(pack, tags, label, choices, recipe_ids):
    if not choices:
        yield f"{label} has no supplies"
    for rid in recipe_ids:
        row = pack.recipes.get(rid)
        if not row or not pack.possible(row):
            yield f"{label} lost {rid}"
        elif not receives(tags, row, choices):
            offered = [tags.choices(slot) for slot in slots(row)]
            best = max(offered, key=lambda group: len(group & choices), default=set())
            yield from missing(f"{label} in {rid}", choices, best)


def dye_flowers(pack, tags):
    """Discover new candidates by what a single flower actually dyes."""
    flowers = set().union(*(tags.items(t) for t in (
        "minecraft:flowers", "minecraft:small_flowers", "minecraft:tall_flowers", "c:flowers")))
    for row in pack.recipes.values():
        if not pack.enabled(row) or row.get("type") != "minecraft:crafting_shapeless":
            continue
        result = row.get("result")
        out = result.get("id", "") if isinstance(result, dict) else ""
        if not out.startswith("minecraft:") or not out.endswith("_dye") or len(slots(row)) != 1:
            continue
        for item in tags.choices(slots(row)[0]) & flowers:
            # Both are tagged flowers by their providers. One is a shrub
            # used in herbcraft and the other is a miniature conifer.
            if live(pack, item) and item not in {"hexalia:nightshade_bush", "meadow:small_fir"}:
                yield item, out[10:-4]


def garden(pack, tags, stats):
    blooms = {}
    colours = read(ROOT / "docs/progression/dyes.json")["colours"]
    edible = tags.items("exile_core:foraged_mushrooms")
    harvest = {"exile_wilderness:" + f.stem for f in (WILD / "worldgen/configured_feature/mushroom").glob("*.json")
               if f.stem not in {"death_cap", "truffle"}}
    if edible != harvest | {"minecraft:red_mushroom", "minecraft:brown_mushroom", "pamhc2crops:whitemushroomitem"}:
        yield f"Review the foraged mushroom palette {sorted(edible)}"
    if not edible <= tags.items("c:mushrooms"):
        yield "The forest caps must still count as mushrooms in the kitchen"
    for colour in colours:
        petal = f"botania:{colour}_mystical_petal"
        mushroom = f"botania:{colour}_shimmering_mushroom"
        alternatives = tags.items(f"botania:petals/{colour}")
        yield from missing(f"{colour} apothecary", {petal, mushroom}, alternatives)
        if other := alternatives - {petal, mushroom}:
            yield f"Review extra {colour} apothecary alternatives {sorted(other)}"
        for length, amount in (("", 2), ("tall_", 4)):
            flower = f"{colour}_{length}mystical_flower"
            rid = f"{petal}_from_{flower}"
            row = pack.recipes.get(rid, {})
            if (not pack.enabled(row) or row.get("result") != {"id": petal, "count": amount}
                    or slots(row) != [{"item": f"botania:{flower}"}]):
                yield f"{rid} must still give {amount} petals for one flower"
        path = petals.TAGS / f"{colour}.json"
        if not path.exists():
            continue
        named = entries(read(path)["values"])
        actual = tags.items(f"exile_core:petal_sources/{colour}")
        yield from missing(f"{colour} flower tag", named, {s for s in actual if live(pack, s)})
        for item in actual:
            if item in blooms or item.startswith("botania:"):
                yield f"{item} needs a single ordinary flower colour"
            blooms[item] = colour
    for item, colour in dye_flowers(pack, tags):
        if blooms.get(item) != colour:
            yield f"{item} makes {colour} dye. Review petal_sources/{colour}"
    for file, expected in petals.recipes():
        ns, _, *path = file.relative_to(DATA).with_suffix("").parts
        rid = ns + ":" + "/".join(path)
        if pack.recipes.get(rid) != expected or not pack.enabled(expected):
            yield f"{rid} missing, disabled or changed during recipe loading"
    hydro = pack.recipes.get("botania:petal_apothecary/hydroangeas", {})
    if (not all(receives(tags, hydro, tags.items("botania:petals/" + c), 2) for c in ("blue", "cyan"))
            or len(slots(hydro)) != 4 or not hydro.get("reagent")):
        yield "Hydroangeas needs two blue, two cyan and a seed"
    if (hydro.get("reagent") != {"tag": "botania:seed_apothecary_reagent"}
            or "minecraft:wheat_seeds" not in tags.items("botania:seed_apothecary_reagent")):
        yield "Hydroangeas needs its regular seed reagent"
    if not tags.items("c:dyes/green") or not blooms:
        yield "Missing ordinary flowers or green dye"
    stats["wildflowers"] = len(blooms)
    stats["flower colours"] = len(set(blooms.values()))
    stats["mushrooms"] = len(edible)
    stats["mushroom colours"] = len(colours)


def entity_tables(pack):
    tables = dict(pack.entity_loot)
    for path in DATA.glob("*/loot_table/entities/**/*.json"):
        ns, _, *parts = path.relative_to(DATA).with_suffix("").parts
        tables[ns + ":" + "/".join(parts)] = read(path)
    return tables


def monster_drops(pack, tags, stats):
    tables = entity_tables(pack)
    pearl = "minecraft:ender_pearl"
    powder = "minecraft:gunpowder"
    recipe = pack.recipes.get("endermanoverhaul:ender_pearl", {})
    usable = {pearl}
    if (pack.enabled(recipe) and len(slots(recipe)) == 1 and
            recipe.get("result") == {"id": pearl, "count": 1}):
        usable.update(i for i in tags.choices(slots(recipe)[0]) if live(pack, i))
    # Use the taxonomy as well as table names. A new species with no table
    # (or a new provider ahead of the taxonomy) must still get a review.
    genera = {"Displodia": ("creepers", {powder}), "Transitor": ("endermen", usable),
              "Ossarius": ("skeletons", {"minecraft:bone"}), "Necrosus": ("zombies", {"minecraft:rotten_flesh"})}
    for mod in ("creeperoverhaul", "endermanoverhaul", "variantsandventures", "enderzoology"):
        species = read(CORE / f"exile/taxonomy/species/{mod}.json")
        prefix = mod + ":entities/"
        names = set(species) | {k[len(prefix):] for k in tables if k.startswith(prefix)}
        for name in sorted(names):
            mob = f"{mod}:{name}"
            if mob in pack.retired_mobs or name.endswith("pet_enderman"):
                continue
            genus = species.get(name, "").partition(" ")[0]
            if genus not in genera:
                if name.endswith(("_creeper", "_enderman")) or mod == "variantsandventures":
                    yield f"Review the supply family for {mob}"
                continue
            group, goods = genera[genus]
            stats[group] += 1
            key = prefix + name
            loot = tables.get(key, {})
            if not goods.intersection(check_foods.drops(loot, tables, pack)):
                yield f"{mob} supplies none of {sorted(goods)}"
    for mod, source, changed, item in (
        ("creeperoverhaul", "jungle_creeper", ("bamboo", "ocean", "savannah", "snowy"), powder),
        ("endermanoverhaul", "flower_fields_enderman", ("crimson_forest", "warped_forest"), pearl),
    ):
        prefix = mod + ":entities/"
        pool = [p for p in pack.entity_loot.get(prefix + source, {}).get("pools", ())
                if any(entry.get("name") == item for entry in p["entries"])]
        if len(pool) != 1:
            yield f"Review the common drop on {source}"
            continue
        for variant in changed:
            key = prefix + variant + ("_creeper" if item == powder else "_enderman")
            original = pack.entity_loot.get(key, {})
            # The two Nether pearls were merged into plain ender pearls.
            removed = f"{mod}:{variant.removesuffix('_forest')}_pearl"
            kept = [p for p in original.get("pools", []) if item != pearl
                    or [e.get("name") for e in p["entries"]] != [removed]]
            if not kept or tables.get(key) != {**original, "pools": kept + pool}:
                yield f"{key} must keep its local drops and one ordinary {item} roll"


def hand_drops(tree):
    """Possible hand drops in the grass providers' item and alternative pools.

    Removing the shears-only branches exposes a grass which returns itself
    when punched. Those plants need consuming recipes, never free bonus rolls.
    """
    for condition in tree.get("conditions", ()):
        if (condition.get("condition") == "neoforge:can_item_perform_ability" and
                condition.get("ability") == "shears_dig"):
            return
        if (condition.get("condition") == "minecraft:match_tool" and
                condition.get("predicate", {}).get("items") in ("minecraft:shears", ["minecraft:shears"])):
            return
    if tree.get("type") == "minecraft:item":
        yield tree["name"]
    for group in ("pools", "entries", "children"):
        for child in tree.get(group, ()):
            yield from hand_drops(child)


def block_table(tables, item):
    return tables.get(item.replace(":", ":blocks/")) or {}


def gathered(pack, tags, tables, stats):
    grass = members(pack, "block", "exile_core:field_grasses")
    fibre = members(pack, "block", "exile_tinkers:yields_plant_fibre")
    cuttings = tags.items("exile_core:grass_cuttings")
    bases = {"minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern"}
    yield from missing("Grass and fern fibre", bases | grass, fibre)
    if not grass or not cuttings:
        yield "The regional grass or cutting palette is empty"
    if grass & bases or fibre & cuttings:
        yield "Duplicate harvest. Separate native plants, bonus rolls and consumable cuttings"
    for plant in fibre - bases:
        table = block_table(tables, plant)
        if not table or any(item in fibre | cuttings for item in hand_drops(table)):
            yield f"Review {plant} before giving bonus fibre or straw on each break"
    for plant in cuttings:
        if plant not in hand_drops(block_table(tables, plant)):
            yield f"{plant} no longer drops a cutting by hand"
    # Compare the field guide and the kiln's independent list. Lemongrass and
    # scent grass are crops, Zostera is aquatic, and some grasses are turf.
    candidates = set(tags.items("exile_core:pottery/kiln_kindling"))
    candidates.update(k for k in pack.items if k.startswith(("bloomingnature:", "alpinewhispers:")))
    for taxon, plants in check_foods.taxonomy("flora").items():
        if taxon.split()[0] in {"Cymbopogon", "Zostera"} or taxon in {"Poa mutabilis", "Poa maledicta"}:
            candidates.difference_update(plants)
        else:
            candidates.update(plants)
    for plant in sorted(candidates - tags.items("c:hidden_from_recipe_viewers")):
        if (not plant.endswith(("grass", "_fern")) or plant.startswith("mcwholidays:") or
                ":potted_" in plant or not live(pack, plant) or not block_table(tables, plant)):
            continue
        if plant not in fibre | cuttings:
            yield f"{plant} displaced a grass or fern. Check its hand drops and assign a fibre route"
        elif (plant.endswith("grass") and plant in fibre - bases and
              not plant.startswith("tconstruct:") and plant not in grass):
            yield f"Check the straw roll on {plant}"
    rid = "exile_core:fibre_from_cuttings"
    row = pack.recipes.get(rid, {})
    if (not pack.enabled(row) or len(slots(row)) != 3 or not receives(tags, row, cuttings, 3)
            or row.get("result") != {"id": "exile_tinkers:plant_fibre", "count": 1}):
        yield f"{rid} must consume three cuttings for one fibre"
    rule = read(DATA / "exile_core/loot_modifiers/straw_from_field_grasses.json")
    additions = read(DATA / "neoforge/loot_modifiers/global_loot_modifiers.json")["entries"]
    if (additions.count("exile_core:straw_from_field_grasses") != 1 or
            rule.get("item") != "farmersdelight:straw" or
            rule.get("conditions") != [
                {"condition": "minecraft:match_tool", "predicate": {"items": "#farmersdelight:straw_harvesters"}},
                {"condition": "minecraft:random_chance", "chance": 0.2},
                {"condition": "mantle:block_tag", "tag": "exile_core:field_grasses"}] or
            "tconstruct:dagger" not in tags.items("farmersdelight:straw_harvesters")):
        yield "Field grasses need the single knife-only straw roll"
    stats.update({"fibre plants": len(fibre), "straw grasses": len(grass), "cuttings": len(cuttings)})


def herds(pack, stats):
    livestock = members(pack, "entity_type", "exile_core:livestock")
    milked = members(pack, "entity_type", "exile_core:milked_when_fed")
    rawhide = members(pack, "entity_type", "exile_tinkers:drops_rawhide")
    hooves = members(pack, "entity_type", "exile_core:drops_hooves")
    cattle = {"minecraft:cow", "minecraft:mooshroom", "meadow:wooly_cow", "meadow:water_buffalo",
              "friendsandfoes:moobloom", "aether:flying_cow"}
    yield from missing("Cattle at the milking parlour", cattle, livestock & milked)
    yield from missing("Cattle for hide glue", cattle, hooves)
    beasts = {v for v in livestock if v.endswith(("_cow", "_sheep", ":sheep", ":phyg", ":pig", ":minisheep", ":sheepuff"))}
    # Umbra and warped are coat and loot IDs of meadow:wooly_cow.
    beasts -= {"meadow:umbra_cow", "meadow:warped_cow"}
    yield from missing("Adult rawhide", cattle | beasts | {"alpinewhispers:alpine_sheep"}, rawhide)
    rule = read(TINKERS / "loot_modifiers/rawhide.json")
    if not any(c.get("predicate", {}).get("type") == "#exile_tinkers:drops_rawhide" and
               c["predicate"].get("flags", {}).get("is_baby") is False for c in rule["conditions"]):
        yield "Rawhide strips require an adult of a tagged species"
    stats["cattle types"] = len(cattle)


def workshops(pack, tags, tables, stats):
    rocks = set(read(WILD / "rings/overworld.json")["country_rock"]["rocks"])
    quarry = set(rocks)
    for rock in rocks:
        drops = check_foods.drops(block_table(tables, rock), tables, pack)
        if not drops:
            yield f"{rock} has no mining drops to review"
        quarry.update(drops)
    families = read(CORE / "exile/families/pack.json")["families"]
    for variant in families["stone"]["variants"].values():
        forms = variant["members"]
        raw = forms.get("raw", {}).get("item", "")
        if raw.startswith("exile_frontier:") or raw == "exile_wilderness:petrified_log":
            continue
        for shape in ("raw", "cobbled"):
            item = forms.get(shape, {}).get("item")
            if item and live(pack, item):
                quarry.add(item)
    yield from check_job(pack, tags, "Fieldstone", quarry, (
        "exile_core:quern", "exile_core:spalling_stone", "exile_core:primitive_machine_frame",
        "exile_core:bench_vise", "minecraft:lever", "botania:petal_apothecary"))
    boards = {v["members"]["planks"]["item"] for v in families["wood"]["variants"].values()
              if "item" in v["members"].get("planks", {}) and live(pack, v["members"]["planks"]["item"])}
    yield from check_job(pack, tags, "Timber", boards, (
        "exile_core:primitive_machine_frame", "exile_core:crank_sawmill", "exile_core:work_crate"))
    stalks = tags.items("c:reeds") | {"exile_wilderness:rush"}
    yield from check_job(pack, tags, "Reed paper", stalks, ("minecraft:paper",))
    yield from missing("Basket weaving", stalks | {"minecraft:bamboo"}, tags.items("exile_core:weaving_stalks"))
    yield from missing("Pine for the charcoal pit", tags.items("meadow:pine_logs"),
                       tags.items("minecraft:logs_that_burn") & members(pack, "block", "minecraft:logs_that_burn"))
    if "aether:skyroot_planks" in tags.items("minecraft:planks"):
        yield "Skyroot sticks would compete with ordinary sticks"
    colours = read(ROOT / "docs/progression/dyes.json")["colours"]
    for colour in colours:
        rid = f"exile_core:mixing/{colour}_concrete_powder"
        row = pack.recipes.get(rid, {})
        if (not receives(tags, row, tags.items("c:sands") | tags.items("minecraft:smelts_to_glass"), 4)
                or not receives(tags, row, tags.items("c:gravels"), 4)):
            yield f"{rid} needs four regional sands and four gravels"
    glass = pack.recipes.get("exile_core:mixing/glass_batch", {})
    if (not receives(tags, glass, tags.items("minecraft:smelts_to_glass")) or
            receives(tags, glass, {"exile_wilderness:black_sand"})):
        yield "The glass batch needs glassmaking sands. Keep iron-bearing black sand separate"
    stats.update({"country rocks": len(rocks), "workshop stone forms": len(quarry),
                  "timbers": len(boards), "concrete colours": len(colours)})


def fieldwork(pack, tags, tables):
    # Some rice grows on one block and is harvested from another. Test
    # the crops a player actually gathers against the carry and silo steps.
    rows = members(pack, "block", "exile_core:ledger/grain_rows")
    ripe = members(pack, "block", "exile_core:ledger/ripe_grain")
    crops = members(pack, "block", "exile_core:ledger/field_cereals")
    yield from missing("Cereal planting and harvest", crops, rows & ripe)
    goods = tags.items("exile_core:ledger/harvest_grain")
    grains = {i for i in tags.items("exile_core:quern_grain") if live(pack, i)}
    yield from missing("Grain stores", grains, tags.items("exile_core:silo_grains"))
    yield from missing("Grain harvest", grains - {"minecraft:wheat"}, goods)
    for crop in sorted(crops):
        drops = check_foods.drops(block_table(tables, crop), tables, pack)
        if not goods.intersection(drops):
            yield f"{crop} has no grain the Ledger counts"


def kitchen(pack, tags, stats):
    # Grinding.first takes the first output of the first single-input milling
    # recipe that matches. A tag alone or a second mill recipe can hide a gap.
    grains = tags.items("exile_core:flour_grains")
    alternatives = grains - {"minecraft:wheat"}
    mortar = read(CORE / "exile/handwork/exile_core.json")["exile_core:wheat_flour"]
    if (not grains <= tags.choices(mortar["input"]) or mortar["output"] != {"id": "create:wheat_flour", "count": 1}
            or mortar["strokes"] != 6):
        yield "The prep table must grind the same grains for one flour in six strokes"
    yield from missing("Hand quern", grains, tags.items("exile_core:quern_grain"))
    yield from missing("Millable crops", tags.items("c:crops/wheat") | tags.items("exile_core:alternative_grains"), grains)
    if any(i in grains for i in ("farmersdelight:rice", "farm_and_charm:corn", "wok_and_bowl:sticky_rice")):
        yield "Oil seeds have their own mill recipe"
    yield from missing("Other cereals", {"farm_and_charm:barley", "farm_and_charm:oat",
                       "pamhc2crops:ryeitem", "pamhc2crops:milletitem"}, alternatives)
    mills = [(rid, r) for rid, r in pack.recipes.items() if pack.enabled(r)
             and r.get("type") == "create:milling" and len(slots(r)) == 1]
    for grain in grains:
        routes = [(key, row) for key, row in mills if receives(tags, row, {grain})]
        if len(routes) != 1:
            yield f"{grain} needs one mill recipe, found {[key for key, _ in routes]}"
            continue
        rid, mill = routes[0]
        first = mill.get("results", [{}])[0]
        if first.get("id") != "create:wheat_flour" or first.get("chance", 1) != 1 or first.get("count", 1) != 1:
            yield f"{rid} must guarantee one flour"
        if grain in alternatives and "minecraft:wheat_seeds" in outputs(mill):
            yield f"{rid} would turn {grain} into wheat seeds"
    yield from check_job(pack, tags, "Cereals", grains, ("exile_core:flour_by_hand", "minecraft:bread"))
    eggs = tags.items("exile_core:ledger/farm_eggs") | {"minecraft:egg"}
    if eggs != tags.items("exile_core:cooking_eggs"):
        yield "Reserve hatching and exotic eggs when adding everyday farm eggs"
    yield from check_job(pack, tags, "Poultry", eggs, ("farm_and_charm:exile/roaster/omelet",))
    yield from missing("Eggs for baking", eggs, tags.items("c:egg") & tags.items("c:eggs"))
    if tags.items("exile_core:frying_eggs") != eggs - {"alexsmobs:emu_egg"}:
        yield "Only chicken, duck and goose eggs fry. Emu eggs boil separately"
    yield from check_job(pack, tags, "Frying", tags.items("exile_core:frying_eggs"),
                         ("farmersdelight:fried_egg", "farmersdelight:fried_egg_from_smoking",
                          "farmersdelight:fried_egg_from_campfire_cooking"))
    milk = tags.items("exile_core:dairy_pails")
    if not milk or any(not pail.endswith("_milk_bucket") and pail != "minecraft:milk_bucket" for pail in milk):
        yield "Dairy recipes requiring a pail must not accept a partial serving"
    yield from missing("Full milk pails", milk, tags.items("c:buckets/milk") & tags.items("c:milk"))
    goat = {"expandeddelight:goat_milk_bucket"}
    yield from check_job(pack, tags, "Dairy", milk, ("spawn:escargot", "enderzoology:enderios"))
    yield from check_job(pack, tags, "Bottling", milk - goat, ("farmersdelight:milk_bottle",))
    yield from check_job(pack, tags, "Goat milk", goat, ("expandeddelight:goat_milk_bottle",))
    if tags.items("exile_core:bottling_pails") != milk - goat:
        yield "The goat milk pail has a dedicated bottling recipe"
    meat = tags.items("exile_core:game_meat")
    yield from missing("Game", meat, tags.items("c:foods/raw_meat") & tags.items("c:raw_meats") & tags.items("c:rawmeats"))
    catch = tags.items("exile_core:table_fish")
    legendary = tags.items("tide:legendary_fish")
    ordinary = (tags.items("tide:cookable_fish") - legendary) | tags.items("fishofthieves:thieves_fish")
    yield from missing("Ordinary catches", ordinary, catch)
    yield from missing("Fish dishes", catch, tags.items("c:rawfish") & tags.items("c:raw_fishes") & tags.items("c:foods/raw_fish"))
    if catch & (legendary | {"minecraft:pufferfish"}):
        yield "Check the names of dangerous or legendary catches in table_fish"
    stats.update({"flour grains": len(grains), "farm eggs": len(eggs), "dairy pails": len(milk),
                  "additional game meats": len(meat), "table fish": len(catch)})


def supply_grids(pack, tags):
    """Check new batches, and compare substituted slots against their original grids.

    A pair of cattails is sticks. Four reeds make thatch. An overlapping
    shapeless recipe can intercept either even when the tags differ.
    """
    batches = {"exile_core:fibre_from_cuttings"}
    for path, _ in petals.recipes():
        ns, _, *parts = path.relative_to(DATA).with_suffix("").parts
        batches.add(ns + ":" + "/".join(parts))
    roles = {"paper_stalks", "workshop_planks", "rough_stone", "dairy_pails", "bottling_pails",
             "flour_grains", "foraged_mushrooms", "frying_eggs", "cooking_eggs",
             "aggregate_gravel", "aggregate_sand", "glass_sand"}
    jobs = {e.recipe for e in pack.rewrites if e.landed and Path(e.source).stem in roles}
    prior = {rid: pack.original.get(rid, row) if rid in jobs else row
             for rid, row in pack.recipes.items() if rid not in batches}
    for case, a, b in added_conflicts(pack, tags, prior, jobs | batches):
        yield f"{case} between {a[0]} and {b[0]}"
    for rid in sorted(jobs):
        other = "exile_core:workshop/" + rid.replace(":", "/")
        if other in pack.recipes and other not in jobs:
            yield f"Check the same materials on {rid} and {other}"


def supply_sources(pack, tags, tables):
    """Index likely gathering tables. The taxonomies include unfamiliar plant names."""
    names = {kind: {key: name for name, ids in check_foods.taxonomy(kind).items() for key in ids}
             for kind in ("flora", "species")}
    resources = ("_ore", "sand", "gravel", "grass", "_log", "stone", "shale", "marble", "tuff", "dirt",
                 "snow", "mud", "clay", "netherrack", "moss", ":ice", "_ice", "cactus", "vine", "vines", "planks")
    hidden = tags.items("c:hidden_from_recipe_viewers")
    for key, table in tables.items():
        if ":entities/" in key:
            source = key.replace(":entities/", ":")
            if source in pack.retired_mobs:
                continue
            kind = "species"
        elif ":blocks/" in key:
            source = key.replace(":blocks/", ":")
            if source not in names["flora"] and not source.endswith(resources):
                continue
            kind = "flora"
        else:
            continue
        drops = check_foods.drops(table, tables, pack, {key})
        items = sorted(i for i in drops - hidden if live(pack, i))
        # Preserve tables with no visible item. A missing common drop is easy
        # to overlook if the report starts from recipe ingredients instead.
        for item in items or [""]:
            yield key, names[kind].get(source, ""), item


def item_inputs(value, tags):
    """Keep item candidates separate from e.g. the identically named milk fluid tag."""
    if isinstance(value, list):
        return [item_inputs(v, tags) for v in value]
    if not isinstance(value, dict):
        return value
    if "amount" in value and ("tag" in value or "id" in value):
        return {}
    if value.get("type") in {"neoforge:difference", "neoforge:intersection"}:
        return [{"item": item} for item in tags.choices(value)]
    return {k: item_inputs(v, tags) for k, v in value.items() if "fluid" not in k and k != "subtracted"}


def survey_rows(pack, tags, sources):
    """Rank possible drops by distinct enabled recipe IDs. This estimates breadth, not spawn rates."""
    rows = list(sources)
    wanted = {item for _, _, item in rows if item}
    uses = Counter()
    examples = {}
    for rid, row in sorted(pack.recipes.items()):
        if rid in pack.disabled or not pack.enabled(row):
            continue
        _, inputs = world.recipe_io(item_inputs(tags.resolved(row), tags), pack)
        for item in set().union(*(choices for _, choices in inputs)) & wanted:
            uses[item] += 1
            examples.setdefault(item, rid)
    for source, taxon, item in sorted(rows, key=lambda r: (-uses[r[2]], r[2], r[0])):
        yield item, uses[item], examples.get(item, ""), taxon, source


def write_survey(path, pack, tags, tables):
    with path.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream)
        writer.writerow(["Possible Drop", "Enabled Recipes", "Example Recipe", "Source Species", "Loot Table"])
        writer.writerows(survey_rows(pack, tags, supply_sources(pack, tags, tables)))


def audit(pack, index, survey=None):
    tags = Tags(pack)
    stats = Counter()
    tables = check_foods.loot_tables(index)
    if survey:
        write_survey(survey, pack, tags, tables)
    problems = [*garden(pack, tags, stats), *gathered(pack, tags, tables, stats),
                *herds(pack, stats), *monster_drops(pack, tags, stats),
                *workshops(pack, tags, tables, stats), *fieldwork(pack, tags, tables),
                *kitchen(pack, tags, stats), *supply_grids(pack, tags)]
    print("Regional supplies", ", ".join(f"{n} {name}" for name, n in sorted(stats.items())))
    return problems


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", required=True)
    parser.add_argument("--supply-survey", type=Path, help="Write possible drops and enabled recipe counts to CSV.")
    args = parser.parse_args()
    problems = audit(world.load(args.index), args.index, args.supply_survey)
    for issue in problems:
        print(issue)
    return int(bool(problems))


if __name__ == "__main__":
    raise SystemExit(main())
