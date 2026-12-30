"""Check the surviving recipe map, including foreign and generated-looking IDs."""
from __future__ import annotations

from collections import defaultdict, deque

from check_workshops import ledger_acts
from .families import FAMILIES, FRAME, HINGE, NAIL, PEG, ROD, SHEET, TWINE, WIRE, family_of

PADDLE = "#exile_core:boat_paddles"
JOINT = "#exile_core:boat_fasteners"
SEAL = "#exile_core:seals"
CHISEL = "#exile_core:tools/chisels"
PANE = "#c:glass_panes minecraft:glass_pane"
IRON = "#c:ingots/iron minecraft:iron_ingot"
SLEEPER = "#minecraft:wooden_slabs"
GATES = {
    "minecraft:bucket": (ROD, IRON),
    "minecraft:hopper": (SHEET, "#c:chests/wooden minecraft:chest"),
    "minecraft:chain": (NAIL, ROD),
    "minecraft:iron_bars": (ROD, IRON),
    "minecraft:rail": (SLEEPER, PEG),
    "minecraft:ladder": (TWINE,),
    "minecraft:lead": (HINGE,),
    "minecraft:scaffolding": (PEG,),
    "minecraft:composter": (PEG, FRAME),
    "minecraft:book": (TWINE,),
    "minecraft:painting": (FRAME, TWINE),
    "minecraft:item_frame": (FRAME, PEG),
    "minecraft:candle": (TWINE,),
    "minecraft:redstone_torch": (NAIL,),
    "minecraft:note_block": (FRAME, TWINE),
    "minecraft:jukebox": ("minecraft:note_block",),
    "minecraft:tripwire_hook": (ROD, PEG),
    "minecraft:lever": (PEG,),
    "create:redstone_contact": (WIRE, SHEET),
    "create:mechanical_bearing": (PEG,),
    "create:water_wheel": (FRAME,),
    "create:belt_connector": (TWINE,),
    "create_high_seas:rudder": (TWINE, SEAL),
    "create_high_seas:oar_of_boat": (TWINE,),
    "farm_and_charm:water_trough": (FRAME,),
    "farm_and_charm:water_sprinkler": (FRAME, ROD),
    "create_high_seas:buoy": (TWINE,),
    "meadow:oil_lantern": (PANE,),
    "mcwlights:lava_lamp": (PANE,),
    "candlelight:lamp": (PANE,),
    "bellsandwhistles:headlight": (PANE,),
    "exile_core:davy_lamp": (TWINE, "minecraft:iron_bars"),
    "create:desk_bell": ("#c:springs/copper #c:wires/copper",),
    "create:peculiar_bell": ("#c:rods/brass",),
    "alloyed:bronze_bell": ("#c:rods/bronze",),
    "railways:conductor_whistle": ("#c:foils/brass #c:plates/brass",),
    "create_things_and_misc:portable_whistle": ("#c:foils/brass #c:plates/brass",),
    "immersive_melodies:tiny_drum": (FRAME,),
    "immersive_melodies:flute": (TWINE,),
    "immersive_melodies:handpan": ("#c:rods/brass",),
}
PAID = {"minecraft:minecart": ("create:minecart_contraption",),
        "create:mechanical_bearing": ("#create:mechanical_bearings",)}
EARLY = "exile_tinkers:plant_fibre exile_core:raw_hide exile_wilderness:rush minecraft:oak_log " \
        "minecraft:bamboo minecraft:andesite minecraft:copper_ingot minecraft:clay_ball minecraft:sugar_cane " \
        "minecraft:glass minecraft:brick minecraft:white_wool minecraft:torch minecraft:leather minecraft:string " \
        "minecraft:honeycomb minecraft:flint minecraft:cobblestone"
IRON_AGE = "minecraft:iron_ingot minecraft:redstone"
TOOLS = "saw chisel file soft_mallet screwdriver wire_cutters"
BASICS = ("exile_tinkers:cordage", "exile_core:paddle", "exile_core:wooden_frame", "exile_core:wooden_peg",
          "exile_core:rope_hinge", "create:andesite_alloy", "create:shaft", "create:cogwheel", "minecraft:book",
          "minecraft:oak_pressure_plate")
WROUGHT = ("createaddition:iron_rod", "minecraft:chain", "minecraft:iron_bars", "exile_core:oak_chest")


def alive(pack, name):
    return name in pack.items and name not in pack.cut


def gate(route):
    """Fresh construction must pay for the joint. Charged repairs and finished conversions keep their own bill."""
    item = route.product
    names = route.names
    path = item.partition(":")[2]
    if any(n in names for n in PAID.get(item, ())):
        return ()
    if item in GATES:
        return GATES[item]
    timber = any(n.endswith(("_planks", ":planks", "_logs", "_log", "_stem", "_wood")) for n in names)
    if item == "minecraft:minecart":
        return (SHEET, ROD, NAIL)
    if item in ("minecraft:lantern", "minecraft:soul_lantern"):
        return (PANE,)
    if item == "minecraft:paper" and any(n.endswith(("sugar_cane", ":reeds", "paper_plants", "bark_strips")) for n in names):
        return (FRAME,)
    if item.startswith("createcasing:") and path.endswith("_shaft") and any(
            n.endswith(("_log", "_stem", "_bamboo_block")) for n in names):
        return (PEG,)
    if item.startswith("aeronautics:") and path.endswith("_envelope") and any(n.endswith("_wool") for n in names):
        return (TWINE,)
    if item == "create:shaft" and "create:andesite_alloy" in names:
        return (PEG,)
    if item == "create:cogwheel" and "create:shaft" in names:
        return (PEG,)
    if path.endswith(("_chest_boat", "_chest_raft")) and timber:
        return (item.replace("_chest_boat", "_boat").replace("_chest_raft", "_raft"),)
    if timber and path.endswith(("_boat", "_raft")):
        return (FRAME, PADDLE, JOINT, TWINE)
    if item.startswith(("mcwdoors:", "everycomp:mcd/")) and path.endswith("_door"):
        if any(n.endswith("_door") for n in names):
            return ()
        if names.intersection(("minecraft:iron_bars", "minecraft:iron_ingot")) and not timber:
            return ("minecraft:copper_ingot", "minecraft:lever")
        if timber or any(n.endswith("_slab") for n in names):
            return (FRAME, HINGE)
    if path.endswith("_ranch_trapdoor") and timber:
        return (HINGE, FRAME)
    if path.endswith("_blinds") and any(n.endswith("_slab") for n in names):
        return (TWINE,)
    if path.endswith("_ceiling_fan_light") and "minecraft:glowstone_dust" in names:
        return (WIRE,)
    if path.endswith("_roof") and timber and names.intersection(("minecraft:stick", "minecraft:glass")):
        return (SEAL if "minecraft:glass" in names else "#exile_core:fasteners",)
    if timber and path.endswith("_sign") and not any(n.endswith("_sign") for n in names):
        return (PEG,)
    if timber and path.endswith("_pressure_plate"):
        return (PEG, TWINE)
    if item.startswith("exile_core:") and path.endswith("_chest") and timber and "#c:ingots/copper" in names:
        return (HINGE,)
    if path.endswith("_ladder") and (timber or names == {"#c:rods/wooden"}):
        return (TWINE,)
    if path.endswith("_pane") and len(route.bill) >= 6 and any(n.endswith(("glass", "_window")) for n in names):
        return (CHISEL,)
    if path.endswith("_window") and timber and any("glass_blocks" in n for n in names):
        return (SEAL,)
    if path.endswith("_carpet") and any(n.endswith(("_wool", "_fur_block", ":linen")) for n in names):
        return (TWINE,)
    if path.endswith("_banner") and any(n.endswith("_wool") for n in names):
        return (TWINE,)
    if item.startswith("createdeco:") and path.endswith("_lamp") and any("plates/" in n for n in names):
        return (PANE,)
    if item.startswith("mcwlights:") and path.endswith("_lantern") and "minecraft:torch" in names:
        return ("minecraft:lantern",)
    if item.startswith("create:") and path.endswith("_seat") and SLEEPER in names:
        return (TWINE,)
    return ()


def bypasses(inv):
    problems = []
    for item, routes in inv.after.items():
        if not (family_of(item) or item in GATES) or not alive(inv.pack, item):
            continue
        for r in routes:
            if r.stage not in ("hand", "bench"):
                continue
            needs = gate(r)
            missing = [key for key in needs if not r.names.intersection(key.split())]
            if missing:
                problems.append(f"{r.id} makes {item} without {', '.join(missing)} ({r.describe()})")
    return problems


def sample_routes(inv):
    problems = []
    for group in FAMILIES.values():
        routes = inv.after.get(group.sample, [])
        hand = [r for r in routes if r.stage == "hand" and r.has(*group.parts)]
        drive = [r for r in routes if r.row.get("type") == "create:mechanical_crafting"]
        if not hand or not drive:
            problems.append(f"{group.name} missing {'hand' if not hand else 'driven'} route to {group.sample}")
        elif not any(a.count < b.count or a.names - b.names or len(a.bill) > len(b.bill)
                     for a in hand for b in drive):
            problems.append(f"{group.sample} has no observable benefit from power")
    for item in GATES:
        if not any(r.stage == "hand" for r in inv.after.get(item, ())):
            problems.append(f"No hand route for {item}")
    return problems


def availability(inv):
    problems = []
    # The generated grids and saw cuts are under our control. None may fall
    # outside the family audit just because its provider names the variant first.
    for item, routes in inv.after.items():
        if family_of(item):
            continue
        for r in routes:
            if r.stage in ("hand", "powered", "assembly", "bench") and r.id.startswith((
                    "exile_core:workshop/", "exile_core:joinery/")):
                problems.append(f"{r.id} has no manufacturing family for {item}")
    for item, ids in inv.before.items():
        if family_of(item) and alive(inv.pack, item) and not inv.after.get(item):
            problems.append(f"Lost all recipes for {item} from {', '.join(ids[:3])}")
    seen = set()
    for routes in inv.rows.values():
        for r in routes:
            if r.id in seen:
                continue
            seen.add(r.id)
            authored = r.id.startswith(("exile_core:manufacturing/", "exile_core:stock/", "exile_core:joinery/"))
            if not (r.changed or authored) or r.stage not in ("hand", "powered", "assembly", "bench"):
                continue
            if not alive(inv.pack, r.product) and not authored:
                continue
            if not r.bill:
                problems.append(f"{r.id} no inspectable ingredients")
            for part in r.bill:
                choices = inv.tags.choices(part)
                if any(i.startswith("{") for i in choices):
                    # Typed components and fluids have no item-only membership test.
                    continue
                if not any(alive(inv.pack, i) for i in choices):
                    problems.append(f"{r.id} no live choice for {part!r}")
    return problems


def reachable(inv, seeds, act, stages):
    """Forward closure over recipe alternatives. A conversion cycle cannot introduce its own first copy."""
    acts = ledger_acts()
    pool = set()
    queue = deque(seeds)
    waiting = defaultdict(list)
    remaining = {}
    for item, routes in inv.after.items():
        if item in seeds or not alive(inv.pack, item) or acts.get(item, 0) > act:
            continue
        for r in routes:
            if r.stage not in stages and r.row.get("type") != "twilightforest:drying":
                continue
            if r.conditional or not r.bill:
                continue
            # Ignore random by-products, remainder stacks and unmodelled custom recipes.
            result = r.row.get("result")
            if isinstance(result, dict) and result.get("id", result.get("item")) != item:
                continue
            by_slot = [inv.tags.choices(x) for x in r.bill]
            if any(not slot for slot in by_slot):
                continue
            ref = (item, r.id)
            remaining[ref] = set(range(len(by_slot)))
            for index, choices in enumerate(by_slot):
                for i in choices:
                    waiting[i].append((ref, index))
    while queue:
        i = queue.popleft()
        if i in pool or not alive(inv.pack, i) or acts.get(i, 0) > act:
            continue
        pool.add(i)
        for ref, index in waiting.pop(i, ()):
            if ref[0] in pool:
                continue
            remaining[ref].discard(index)
            if not remaining[ref]:
                queue.append(ref[0])
    return pool


def access(inv):
    """Check component closure given gathered stock and the Tool Station. No press, mill or trading required."""
    problems = []
    seeds = set(EARLY.split())
    for name in TOOLS.split():
        item = "exile_tinkers:" + name
        if not any(r.row.get("type") == "tconstruct:tool_building" for r in inv.after.get(item, [])):
            problems.append(f"No Tool Station recipe for {item}")
        else:
            seeds.add(item)
    acts = ledger_acts()
    for act in (0, 1):
        if act:
            seeds.update(IRON_AGE.split())
        required = set(BASICS)
        if act:
            required.update(WROUGHT)
        required.update(f.sample for f in FAMILIES.values() if acts.get(f.sample, 1) <= act)
        pool = reachable(inv, seeds, act, {"hand"})
        for item in sorted(required - pool):
            problems.append(f"Act {act} needs {item} before a powered workshop or trade")
    return problems
