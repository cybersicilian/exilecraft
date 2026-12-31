"""Verify actual harvests, ingredient bills and intermediate products of regional supply routes."""
from __future__ import annotations

from collections import defaultdict

import quarry
from manufacturing.conservation import item_stacks, stacks
from manufacturing.inventory import labels, slots
from regional_sources import (BLACK, CLAY, CORE, GRAVEL, ROOT, SAND, SILT, STONE,
                              block_table, deposits, habitats, live, members, missing,
                              ordinary_drops, ordinary_entries, read, values, worldgen)

COBBLE = "minecraft:cobblestone"
BALL = "minecraft:clay_ball"
CLAY_BALLS = "exile_core:pottery/clay"
CLAY_BLOCKS = "exile_core:pottery/clay_blocks"
WOOL = "minecraft:brown_wool"
POLES = {"minecraft:bamboo", "wok_and_bowl:rattan_cane", "exile_wilderness:withy", "bloomingnature:reed"}
STALKS = {"minecraft:sugar_cane", "exile_wilderness:rush", "bloomingnature:cattail", "bloomingnature:reed"}


def quantity(recipe, product, chance=1):
    """Count guaranteed products separately from byproducts at a particular chance."""
    return sum(n for item, n, probability in item_stacks(recipe) if item == product and chance == probability)


def recovery_routes(pack, tags):
    """Walk guaranteed, single-feed processes backwards from useful stock.

    No other material can be silently assumed available. Do not credit chance
    drops, cycles without a source, conditional machines or disabled recipes.
    The specific bills below also protect costs, early tools and yields.
    """
    processes = {"minecraft:stonecutting", "minecraft:smelting", "create:crushing",
                 "create:milling", "create:splashing", "create:compacting"}
    previous = defaultdict(set)
    for rid, row in pack.recipes.items():
        if row.get("type") not in processes or rid in pack.disabled or not pack.enabled(row):
            continue
        feed = slots(row)
        if len(feed) != 1:
            continue
        for item, _ in stacks(row):
            if live(pack, item):
                previous[item].update(tags.choices(feed[0]))
    routes = {}
    for primary, stock in ((STONE, COBBLE), (CLAY, BALL), (SAND, SAND), (GRAVEL, GRAVEL)):
        seen = {stock}
        pending = [stock]
        while pending:
            for candidate in previous[pending.pop()] - seen:
                if live(pack, candidate):
                    seen.add(candidate)
                    pending.append(candidate)
        routes[primary] = seen
    return routes


def bill(pack, tags, rid, choices, count, product=None, amount=1, *, station=None):
    row = pack.recipes.get(rid)
    if not row or rid in pack.disabled or not pack.enabled(row):
        yield f"Missing enabled regional route {rid}"
        return
    if station and row.get("type") != station:
        yield f"{rid} needs {station}"
    if product and quantity(row, product) != amount:
        yield f"{rid} must guarantee {amount} {product}"
    # A symbol can occur many times. Count each occurrence, including the
    # repeated, independent slots of the hand recipe after fitting.
    offered = [tags.choices(slot) for slot in row.get("pedestalItems", slots(row))]
    bad = {item for item in choices if sum(item in group for group in offered) != count}
    if bad or not choices or sum(choices <= group for group in offered) != count:
        yield f"{rid} needs {count} interchangeable slots for {', '.join(sorted(bad or choices))}"


def sibling_gaps(pack):
    """Look for *any* role whose unfitted ingredient survives only in the machine.

    The powered pattern can have different yields, counts and fasteners. Only
    compare materials the two patterns actually use, never hand-only fittings.
    """
    roles = defaultdict(set)
    for role in pack.roles:
        roles["#" + role.to].update(role.items | {"#" + tag for tag in role.tags})
    for rid, row in pack.recipes.items():
        prefix = next((p for p in ("exile_core:workshop/", "exile_core:mechanical/",
                                   "exile_core:joinery/assembly/") if rid.startswith(p)), None)
        if not prefix or rid in pack.disabled or not pack.possible(row):
            continue
        hand = rid[len(prefix):].replace("/", ":", 1)
        source = pack.recipes.get(hand)
        if not source or hand in pack.disabled or not pack.possible(source):
            continue
        hand_inputs = set().union(*(labels(cell) for cell in slots(source)))
        for role in sorted(roles.keys() & hand_inputs):
            for cell in slots(row):
                choices = labels(cell)
                if choices and choices <= roles[role]:
                    yield f"{rid} still asks for {sorted(choices)} where {hand} accepts {role}"
                    break


def frame(pack, name, spec, overlay, symbol, count, materials):
    position = f"{name}.{symbol}"
    n = sum(line.count(symbol) for layer in spec["layers"] for line in layer)
    if n != count:
        yield f"{position} expected {count} blocks, found {n}"
    slot = overlay.get("slots", {}).get(symbol, {})
    for key, options in (("layout", spec["keys"].get(symbol)), ("base", slot.get("base")),
                         ("choices", slot.get("choices"))):
        blocks = set()
        for option in values(options):
            if option.startswith("#"):
                blocks.update(members(pack, "block", option[1:]))
            else:
                blocks.add(option)
        yield from missing(f"{position} {key}", materials, blocks)


def stonework(pack, tags, stats):
    for path, row in quarry.files():
        if not path.exists() or read(path) != row:
            yield f"Refresh {path.relative_to(ROOT)} with tools/progression/quarry.py"
    rocks = tags.items("exile_core:quarried_stone")
    blocks = members(pack, "block", "exile_core:quarried_stone")
    yield from missing("Quarry blocks", rocks, blocks)
    yield from missing("Quarry items", {b for b in blocks if live(pack, b)}, rocks)
    if not rocks or COBBLE in rocks:
        yield "Dressing needs regional rock and must not turn cobblestone into itself"
    stats["quarry items"] = len(rocks)
    materials = rocks | {COBBLE}
    yield from missing("Basic stonework", materials, tags.items("exile_core:rough_stone"))
    overlays = read(CORE / "exile/frame_components.json")
    for name, symbol, count, keep in (
        ("storehouse", "F", 35, {"minecraft:stone_bricks"}),
        ("windmill", "W", 37, {"minecraft:bricks", "minecraft:mud_bricks"}),
        ("gravel_riddle", "B", 2, set()),
    ):
        spec = read(CORE / f"exile/multiblocks/{name}.json")
        overlay = overlays.get("exile_core:" + name, {})
        yield from frame(pack, name, spec, overlay, symbol, count, materials | keep)
        stats["regional frame positions"] += count
    # The table itself must be reachable before the first dressed block.
    yield from bill(pack, tags, "minecraft:workbench/mason_table", materials, 2, "chipped:mason_table")
    yield from bill(pack, tags, "exile_core:stonecutting/regional_cobblestone", rocks, 1, COBBLE,
                    station="minecraft:stonecutting")
    yield from bill(pack, tags, "minecraft:stone", {COBBLE}, 1, STONE, station="minecraft:smelting")
    yield from bill(pack, tags, "minecraft:stone_bricks", {STONE}, 4, "minecraft:stone_bricks", 4)
    yield from bill(pack, tags, "exile_core:rain_cistern", {"minecraft:stone_bricks"}, 7)
    house = read(CORE / "exile/multiblocks/spring_house.json")
    if house["keys"].get(house["controller"]) != "exile_core:rain_cistern":
        yield "Review the Spring House controller supply route"


def sifter(process):
    rows = [process, *process.get("alternatives", [])]
    for feed, cost, product in ((GRAVEL, 3, "minecraft:flint"), ("minecraft:mud", 2, BALL),
                                ("minecraft:coarse_dirt", 2, GRAVEL), (SILT, 1, GRAVEL), (BLACK, 1, SAND)):
        matches = [row for row in rows if row.get("input") == feed]
        guard = feed.split(":")[0] if feed in {SILT, BLACK} else None
        if len(matches) != 1 or any(matches[0].get(k) != v for k, v in (
                ("cost", cost), ("output", product), ("count", 1), ("requires_mod", guard))):
            yield f"Sifter must turn {cost} {feed} into one {product} with the matching mod guard"


def kiln(name, feed, product):
    rows = read(CORE / f"exile/kiln_firing/{name}.json")["entries"]
    if not any(e.get("input") == feed and e.get("result") == product and e.get("count", 1) == 1
               and e.get("ticks", 0) > 0 for e in rows):
        yield f"Pit kiln needs one {feed} to make one {product}"


def sediment(pack, tags):
    yield from sifter(read(CORE / "exile/multiblocks/gravel_riddle.json")["form"]["process"])
    for rid, feed, product, kind in (
        ("exile_core:milling/silt", SILT, GRAVEL, "milling"),
        ("exile_core:splashing/silt", SILT, BALL, "splashing"),
        ("exile_core:splashing/black_sand", BLACK, SAND, "splashing"),
        ("create:crushing/gravel", GRAVEL, SAND, "crushing"),
        ("create:milling/gravel", GRAVEL, "minecraft:flint", "milling"),
        ("create:milling/cobblestone", COBBLE, GRAVEL, "milling"),
    ):
        yield from bill(pack, tags, rid, {feed}, 1, product, station="create:" + kind)
        if len(slots(pack.recipes.get(rid, {}))) != 1:
            yield f"{rid} must work with the regional feed alone"
    wash = pack.recipes.get("exile_core:splashing/black_sand", {})
    if quantity(wash, "chemlib:iron_oxide_dust", 0.5) != 1:
        yield "Black sand lost its half-chance iron oxide byproduct"
    if BLACK in tags.items("minecraft:smelts_to_glass"):
        yield "Clean the magnetite out of black sand before ordinary glass smelting"
    yield from kiln("glass", SAND, "minecraft:glass")
    yield from bill(pack, tags, "minecraft:glass", {SAND}, 1, "minecraft:glass")
    yield from bill(pack, tags, "exile_core:laser/lead_glass", {SAND}, 4, "exile_core:lead_glass", 4)


def ledger(name, criterion, count, match, *, tally=None):
    record = read(CORE / f"advancement/landfall/{name}.json")["criteria"].get(criterion, {})
    c = record.get("conditions", {})
    expected = "exile_core:hint" if tally else "exile_core:holding"
    if (record.get("trigger") != expected or c.get("match") != match or c.get("count") != count
            or tally and (c.get("tally") != tally or c.get("trigger") != "place")):
        yield f"Landfall {name}.{criterion} must credit {count} {match} and keep its progress key"


def clay(pack, tags, tables, stats):
    blocks, balls = tags.items(CLAY_BLOCKS), tags.items(CLAY_BALLS)
    colours = {item for item in pack.items if item.startswith("lilis_pottery:") and item.endswith("_clay")
               and live(pack, item)}
    yield from missing("Packed river clay", colours | {CLAY}, blocks)
    yield from missing("Clay for shaping", {BALL}, balls)
    paired = set()
    for block in sorted(blocks):
        entries = list(ordinary_entries(block_table(tables, block)))
        mined = {entry["name"] for entry in entries}
        if len(mined) != 1 or not mined <= balls:
            yield f"{block} needs ordinary clay drops accepted for shaping, got {sorted(mined)}"
            continue
        for entry in entries:
            counts = [op.get("count") for op in entry.get("functions", ())
                      if op.get("function") == "minecraft:set_count" and not op.get("add")]
            if counts != [4]:
                yield f"{block} needs four clay balls per ordinary harvest"
        paired.update(mined)
        yield from bill(pack, tags, block, mined, 4, block)
        if any(tags.choices(slot) != mined for slot in slots(pack.recipes.get(block, {}))):
            yield f"Pack four matching balls for {block} without changing colour"
    yield from missing("Clay with a harvest and packing recipe", balls, paired)
    stats["clay colours including plain"] = len(paired)
    yield from ledger("clay", "c0", 4, "#" + CLAY_BALLS)
    yield from kiln("pottery", "#" + CLAY_BLOCKS, "minecraft:terracotta")
    yield from bill(pack, tags, "create:milling/clay", blocks, 1, BALL, 4, station="create:milling")
    yield from bill(pack, tags, "exile_core:manufacturing/brick_tray", blocks, 1, "exile_core:unfired_bricks")
    bulk = "tconstruct:smeltery/seared/grout_multiple"
    yield from bill(pack, tags, bulk, blocks, 1, "tconstruct:grout", 8)
    for other in (SAND, GRAVEL):
        yield from bill(pack, tags, bulk, {other}, 4)
    for rid, n, product, amount in (
        ("tconstruct:smeltery/seared/grout", 1, "tconstruct:grout", 2),
        ("exile_core:rain_cistern", 1, "exile_core:rain_cistern", 1),
        ("exile_core:working_part/workbench/installation_coke_flue", 3, "exile_core:installation_coke_flue", 1),
        ("exile_core:working_part/workbench/installation_tuyere_liner", 2, "exile_core:installation_tuyere_liner", 1),
        ("exile_core:manufacturing/pot_mould", 5, "exile_core:unfired_flower_pot", 2),
        ("exile_core:manufacturing/bowl_mould", 9, "exile_core:unfired_bowl", 4),
        ("oritech:assembler/claybeads", 2, "oritech:clay_catalyst_beads", 32),
        ("tfmg:mixing/cement", 1, "tfmg:cement", 4),
    ):
        yield from bill(pack, tags, rid, balls, n, product, amount)
    pickup = read(CORE / "exile/hints/first_steps.json").get("first_clay", {})
    if pickup.get("trigger") != "pickup" or pickup.get("match") != "#" + CLAY_BALLS:
        yield "The clay pickup hint needs the forming tag"


def field_fibres(pack, tags, fitted):
    stalks = tags.items("c:reeds") | STALKS
    poles = tags.items("exile_core:scaffold_poles")
    yield from missing("Scaffold poles", POLES, poles)
    yield from missing("Paper planting", stalks, members(pack, "block", "exile_core:ledger/paper_stalks"))
    yield from missing("Basket and wicker stock", stalks | {"minecraft:bamboo", "wok_and_bowl:rattan_cane"},
                       tags.items("exile_core:weaving_stalks"))
    yield from ledger("trail_paper", "c0", 3, "minecraft:sugar_cane|#exile_core:ledger/paper_stalks",
                      tally="minecraft:sugar_cane")
    yield from bill(pack, tags, "minecraft:paper", stalks, 3, "minecraft:paper", 3)
    rune = "botania:apparatus/rune_of_water"
    yield from bill(pack, tags, rune, stalks, 1, "botania:rune_of_water", 2)
    row = pack.recipes.get(rune, {})
    if (row.get("sourceCost") != 52 or row.get("reagent") != {"item": "botania:livingrock"}
            or len(row.get("pedestalItems", ())) != 5):
        yield "Water rune must retain the livingrock, five pedestals and 52 Source"
    for rid, binding in (("minecraft:scaffolding", "minecraft:string"),
                         ("farmersdelight:scaffolding_from_canvas", "farmersdelight:canvas")):
        jobs = [rid]
        if fitted:
            jobs.append("exile_core:workshop/" + rid.replace(":", "/"))
            yield from bill(pack, tags, rid, {"exile_core:wooden_peg"}, 1)
        for job in jobs:
            yield from bill(pack, tags, job, poles, 6, "minecraft:scaffolding", 6)
            yield from bill(pack, tags, job, {binding}, 1)
    if fitted:
        yield from bill(pack, tags, "exile_core:workshop/minecraft/paper", stalks, 3, "minecraft:paper", 3)


def local_sources(pack, tags, tables, features, coats, stats):
    for biome, kind, sources, key in habitats(pack, features, coats):
        stats["affected biome needs"] += 1
        if kind == "wool":
            if sources & coats.keys():
                continue
        elif kind in {"poles", "stalks"}:
            harvest = set()
            for plant in sources:
                harvest.update(ordinary_drops(block_table(tables, plant)))
            accept = tags.items("exile_core:" + ("scaffold_poles" if kind == "poles" else "paper_stalks"))
            if harvest & accept:
                continue
        yield f"{key} removes a source of {kind} in {biome}. Check a local replacement"


def forage(pack, tags):
    # Naturalist reads these tags for feeding. A swamp flock cannot depend
    # on imported melons. Keep breeding foods as well as local forage.
    meals = {"naturalist:capybara_food_items": STALKS | {"minecraft:melon_slice"},
             "naturalist:boar_food_items": {"minecraft:carrot", "minecraft:potato", "minecraft:beetroot"},
             "alexsmobs:gazelle_breedables": {"minecraft:wheat"},
             "minecraft:horse_food": {"minecraft:golden_carrot"}}  # Zebra inherits horse feeding.
    for tag, foods in meals.items():
        yield from missing(tag, foods, {item for item in tags.items(tag) if live(pack, item)})


def wool(pack, tags, coats):
    fibres = set(coats.values()) | {"alexsmobs:bison_fur", "naturalist:fur"}
    yield from missing("Brushed species", {"naturalist:capybara", "naturalist:boar",
                                         "naturalist:zebra", "alexsmobs:gazelle"}, coats)
    if "minecraft:sheep" in coats:
        yield "Sheep need their normal feeding and shearing rules"
    yield from missing("Live coat products", fibres, {v for v in fibres if live(pack, v)})
    yield from bill(pack, tags, "minecraft:brush", {"minecraft:feather"}, 1, "minecraft:brush")
    yield from bill(pack, tags, "alexsmobs:bison_fur_to_wool", fibres, 4, WOOL)
    yield from ledger("field_lambs", "c2", 3, "#minecraft:wool")
    yield from bill(pack, tags, "minecraft:brown_bed", {WOOL}, 3, "minecraft:brown_bed")
    yield from bill(pack, tags, "paraglider:paraglider", {WOOL}, 3, "paraglider:paraglider")
    yield from bill(pack, tags, "create:splashing/wool", {WOOL}, 1, "minecraft:white_wool")
    fallback = "minecraft:white_wool_from_string"
    yield from bill(pack, tags, fallback, {"minecraft:string"}, 4, "minecraft:white_wool")
    if any(tags.choices(slot) != {"minecraft:string"} for slot in slots(pack.recipes.get(fallback, {}))):
        yield "Cordage cannot replace actual string in white wool"


def binders(pack, tags, fitted):
    # Kitchen and altar products do the work of a glue, not elastic slime.
    common = {"minecraft:slime_ball", "culturaldelights:rice_ball", "exile_core:congealed_blood"}
    for rid, n in (("minecraft:lead", 1), ("chiselsandbits:sealant", 1),
                   ("tconstruct:tables/book_substitute", 1), ("create:crafting/kinetics/super_glue", 2)):
        yield from bill(pack, tags, rid, common, n)
    sealant = pack.recipes.get("chiselsandbits:sealant", {})
    if any(tags.choices(slot) & tags.items("c:foods/dough/wheat") for slot in slots(sealant)):
        yield "Honey with wheat dough must only make sweet buns"
    # This second lead depends on Tinkers' slime_recipe_fix flag. Its input
    # must work when selected, but no mandatory route depends on the flag.
    alternate = "tconstruct:common/slime/lead"
    lead = pack.recipes.get(alternate)
    if lead and pack.possible(lead) and not any(common <= tags.choices(slot) for slot in slots(lead)):
        yield f"{alternate} lost the binder choices"
    yield from bill(pack, tags, "culturaldelights:rice_ball", {"farmersdelight:cooked_rice"}, 2,
                    "culturaldelights:rice_ball", 5)
    altar = pack.recipes.get("exile_core:roles/congealed_blood", {})
    if (not pack.enabled(altar) or quantity(altar, "exile_core:congealed_blood") != 2
            or altar.get("bloodNeeded") != 500 or altar.get("minTier") != 1
            or altar.get("input") != {"tag": "c:dusts/salt"}):
        yield "The blood binder needs two portions from salt and 500 LP at the first altar"
    block = "exile_core:pressing/minecraft/slime_block" if fitted else "minecraft:slime_block"
    for slot in slots(pack.recipes.get(block, {})):
        if tags.choices(slot) & (common - {"minecraft:slime_ball"}):
            yield f"Glue substitutes leaked into {block}"
            break


def audit(pack, tags, tables, index, stats, *, fitted):
    features = {key: row for key, row in worldgen(index).items() if pack.possible(row)}
    coats = {animal: row["value"] for animal, row in
             read(CORE / "data_maps/entity_type/brushable_coats.json")["values"].items()
             if animal not in pack.retired_mobs and pack.enabled(row)}
    yield from deposits(pack, tags, tables, features, recovery_routes(pack, tags), stats)
    yield from local_sources(pack, tags, tables, features, coats, stats)
    yield from stonework(pack, tags, stats)
    yield from clay(pack, tags, tables, stats)
    yield from sediment(pack, tags)
    yield from forage(pack, tags)
    yield from wool(pack, tags, coats)
    yield from field_fibres(pack, tags, fitted)
    yield from binders(pack, tags, fitted)
    yield from sibling_gaps(pack)
