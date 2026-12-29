"""Validate the materials behind in-world hints, together with check.py and check_frame_sources.py.

Test kits can construct a site or summon a creature. A test command is never a player's source.
Check the pack's effective recipes including removals. Actions such as harvesting are directions,
not simulated world generation. Run this file after the ordinary Python kit check.
"""
from argparse import ArgumentParser
from collections import Counter
from itertools import product
from pathlib import Path
import json
import re
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "tools/multiblocks"))
import frame_stock as stock
import installation_stock as installation
from check_frame_sources import read_world, require

# These two operator-only commands supply fully built stacks with material and gem data.
HANDOUTS = {
    "exile demo_state socket_stock": ["tconstruct:sword", "apotheosis:gem"],
    "exile demo_state filing_tool": ["exile_tinkers:file"],
}
# The player's action or world state provides the Exilecraft object. No fabricated gear gate.
CONTEXT = {
    "exile_core:first_clay": "Clay Forming starts on the first crouched use of a ball.",
    "exile_core:clay_forming": "The outline is the placed clay, before the vessel is baked.",
    "exile_core:thief_lift": "Pickpocketing requires an empty hand and a person.",
    "exile_frontier:looted_corpse": "The Wake supplies the corpse.",
    "exile_frontier:ascent_gate": "The party must already be at the lower landing.",
    "exile_frontier:egress_stone": "The party must have cleared the first ziggurat floor.",
}
SITE_STATES = {
    "exile_frontier:looted_corpse": "wake_corpse",
    "exile_frontier:ascent_gate": "foundry_landing",
    "exile_frontier:egress_stone": "ziggurat_run",
}


def fixture(entry):
    parts = set()
    for raw in entry.get("items", []):
        item, _, count = raw.partition(" ")
        require(not count or count.isdecimal() and int(count) > 0, f"bad item quantity {raw}")
        parts.add(item.split("[")[0])
    for row in entry.get("blocks", []):
        parts.add(row["block"].split("[")[0])
    parts.update(row["type"] for row in entry.get("entities", []))
    for cmd in entry.get("commands", []):
        parts.update(HANDOUTS.get(cmd, ()))
    return parts


def coverage(data, routes):
    kits = {k: v for k, v in data.items() if not k.startswith("_")}
    situations = data["_situations"]
    require(kits.keys().isdisjoint(situations), "a kit is also listed as an encounter")
    require(all(v.strip() for v in situations.values()), "missing world condition")
    reported, contextual = {}, set()
    for key, kit in kits.items():
        require(kit.get("note") and not kit.get("gap"), key + " lacks usable steps")
        parts = fixture(kit)
        require(parts <= routes.keys(), f"{key} still needs directions for {sorted(parts-routes.keys())}")
        if all(k.startswith("minecraft:") for k in parts):
            contextual.add(key)
        if not parts:
            require("exile demo_state " + SITE_STATES.get(key, "?") in kit.get("commands", []),
                    key + " provides neither stock nor a usable site")
        reported[key] = sorted(parts)
    require(contextual == set(CONTEXT), f"review vanilla-only kit changes {contextual ^ set(CONTEXT)}")
    for item, row in routes.items():
        if row.get("action") == "demo":
            require(item == "createaddition:creative_energy" and "Alternator" in row["hint"],
                    "test supply without a Survival alternative")
    return reported


def court(kit):
    """Apply the kit's keep-fills in order on a clear test pad, including all four headings."""
    for turns in range(4):
        def rotate(x, y, z):
            for _ in range(turns):
                x, z = -z, x
            return x, y, z

        blocks = {}
        for row in kit["blocks"]:
            require(row.get("mode") == "keep", "the practice court must not replace existing blocks")
            for pos in product(*(range(a, b + 1) for a, b in zip(row["at"], row["to"], strict=True))):
                blocks.setdefault(rotate(*pos), row["block"])
        lids = {p for p, b in blocks.items() if b == "exile_frontier:grave_lid"}
        require(lids == {rotate(x, 1, z) for x in (-8, 0, 8) for z in (2, 10, 18)},
                "the practice court needs nine evenly spaced lids")
        require(blocks.get(rotate(0, 2, 0)) == "exile_frontier:sextons_lectern", "lectern at lip")
        require(all((x, y - depth, z) not in blocks for x, y, z in lids for depth in (1, 2)),
                "blocked graves")
        require(all(rotate(x, 1, z) in blocks for x in range(-10, 11) for z in range(21)),
                "gaps in practice court")


def transfers(kits):
    """A structural hopper is inert until formed. No demonstration may use one as transport."""
    hopper = "minecraft:hopper"
    holders = {key for key, kit in kits.items() if not key.startswith("_") and hopper in fixture(kit)}
    require(holders == {"exile_core:catalytic_plant"}, "check every hopper socket, vanilla transfer is off")
    factory = kits["exile_core:process_factory"]
    blocks = {tuple(b["at"]): b["block"] for b in factory["blocks"] if "to" not in b}
    require(blocks.get((3, 0, 3)) == "exile_core:factory_port[role=item_in]"
            and blocks.get((4, 0, 3), "").split("[")[0] == "exile_core:oak_chest",
            "the outside container must touch the low, right-hand item port")
    require({"minecraft:stick", "create:andesite_funnel", "create:wrench"} <= fixture(factory),
            "use a non-block sample and extract from the inside twin")
    collector = kits["exile_core:collector"]
    blocks = {tuple(b["at"]): b["block"].split("[")[0] for b in collector["blocks"]}
    require(blocks == {(0, 0, 0): "exile_core:oak_chest", (0, 1, 0): "avaritia:neutron_collector"}
            and "Active Output" in collector["note"], "direct the collector's active output into the chest below")


def materials(kits):
    """IMaterialItem.setMaterialForced stores the variant under Material in minecraft:custom_data."""
    parts = {"tconstruct:" + name for name in ("small_blade", "pick_head", "tool_handle", "tool_binding", "repair_kit")}
    parts.update("exile_tinkers:gun_" + name for name in ("stock", "lock", "barrel"))
    for key, kit in kits.items():
        if key.startswith("_"):
            continue
        for value in kit.get("items", []):
            part = value.split("[")[0].split()[0]
            if part in parts:
                require(re.fullmatch(r'[^\[]+\[(?:minecraft:)?custom_data=\{Material:"[a-z0-9_]+:[a-z0-9_/#.-]+"\}\](?: [1-9][0-9]*)?', value),
                        f"{key} needs a material variant on {part}")


def fixtures(kits):
    transfers(kits)
    materials(kits)
    installation.first_batch(kits["exile_core:process_celestech_structures"])
    for key, expected in {
        "exile_core:vise": {"tconstruct:sword", "apotheosis:gem", "apotheosis:sigil_of_socketing",
                            "exile_tinkers:loose_granite"},
        "exile_core:bench_vise": {"exile_tinkers:file", "createaddition:iron_rod"},
        "exile_tinkers:socket": {"tconstruct:sword", "apotheosis:gem", "apotheosis:sigil_of_socketing",
                                  "apotheosis:sigil_of_withdrawal", "exile_tinkers:loose_granite"},
        "exile_core:curing_chamber": {"exile_core:drying_beam", "minecraft:chain"},
        "exile_frontier:noon_reader": {"exile_frontier:starlit_lens", "minecraft:amethyst_shard",
                                       "exile_core:heartblood_altar"},
        "exile_core:process_fermentation_barrel": {"vinery:red_grapejuice", "minecraft:sugar",
                                                   "vinery:wine_bottle", "vinery:fermentation_barrel"},
        "exile_core:mortar": {"exile_core:mortar_and_pestle", "minecraft:sugar", "exile_core:paddle",
                              "minecraft:campfire", "minecraft:water_bucket", "exile_core:cauldron"},
        "exile_core:process_wiring": {"createaddition:creative_energy", "exile_core:red_wire"},
    }.items():
        missing = expected - fixture(kits[key])
        require(not missing, f"{key} missing required setup {sorted(missing)}")
    court(kits["exile_frontier:discovery_sextons_lectern"])


def catalytic(kit, frame):
    """The plated side faces the player. The demo supply touches the power port, never the feed."""
    placed = {tuple(row["at"]): row["block"] for row in kit["blocks"]}
    def first(block):
        return block[0] if isinstance(block, list) else block
    needed = {(x - 1, y, 0): first(frame["keys"][symbol])
              for y, course in enumerate(frame["layers"]) for x, symbol in enumerate(course[0])}
    needed[-2, 1, 0] = "createaddition:creative_energy"
    require(placed == needed and len(placed) == len(kit["blocks"]), "wrong plant layout")
    require(kit["items"] == ["exile_tinkers:loose_stone", "minecraft:lapis_lazuli",
                             "create_enchantment_industry:experience_bucket", "minecraft:cobblestone 8"],
            "incomplete practice batch")
    lot = next(r for r in stock.runs(frame) if r["sample"] == "minecraft:lapis_lazuli")
    require(stock.act(frame) == 7 and lot["feed"] == "minecraft:cobblestone"
            and [lot[k] for k in ("units", "mb", "fe", "ticks", "amount")] == [8, 250, 12000, 100, 8],
            "lapis practice batch changed")


def vessels(root):
    kiln = root / "mods/exile-core/src/main/resources/data/exile_core/exile"
    loads = {}
    for p in (kiln / "kiln_firing").glob("*.json"):
        for rows in stock.load(p).values():
            if isinstance(rows, list):
                loads.update((r["input"], r) for r in rows if isinstance(r, dict) and isinstance(r.get("input"), str))
    for name, count in {"storage_jar": 9, "crock": 7, "toilet": 7,
                        "clay_cauldron": 9, "bowl": 3, "cooking_pot": 6}.items():
        blank = stock.load(kiln / "clay_forming" / (name + ".json"))
        clay = sum(row.count("#") for course in blank["layers"] for row in course)
        require((clay + 15) // 16 == count, f"clay count for {name}")
        firing = loads.get(blank["result"], {})
        require(firing.get("ticks") == (12000 if name == "bowl" else 16000), f"firing for {name}")


def citations(pack, supplies):
    checked = Counter()
    for item, row in supplies.items():
        require(("recipe" in row) != ("action" in row), f"{item} needs one source")
        if "recipe" not in row:
            checked["action"] += 1
            continue
        rid = row["recipe"]
        require(rid in pack.raw, f"missing or removed {rid}")
        recipe = pack.raw[rid]
        outputs = recipe.get("results", [recipe.get("result", recipe.get("output"))])
        require(any(pack.result(item, o) for o in outputs), f"{rid} no longer makes {item}")
        checked["recipe"] += 1
    honey = pack.raw["complicated_bees:pressing/honey_comb"]
    require(honey["ingredients"][0]["components"]["complicated_bees:comb_type"] == "complicated_bees:honey"
            and {"id": "complicated_bees:honey_droplet", "chance": 0.7} in honey["results"], "honey comb pressing")
    powder = stock.frames()["sintering_furnace"]["properties"]["sintering_furnace"]
    require(powder["ticks"] == 600 and powder["recipes"] == [{
        "in": "superbwarfare:raw_cemented_carbide_powder", "in_count": 2,
        "out": "superbwarfare:cemented_carbide_ingot", "out_count": 2, "argon_mb": 100, "fe": 48000,
    }], "carbide directions disagree with the furnace")
    wine = pack.raw["vinery:wine_fermentation/red_wine"]
    require(wine.get("ingredients") == [{"item": "minecraft:sugar"}]
            and wine["juice"] == {"type": "red_general", "amount": 10}
            and wine["wine_bottle"]["required"], "fermentation kit and wine recipe disagree")
    require("exile_tinkers:file" in pack.tags.items("exile_core:tools/files"), "vise file tag")
    require("exile_tinkers:loose_granite" in pack.tags.items("exile_tinkers:forging/hammers"), "vise hammer tag")
    for name, tier in (("nether_crafting_table", 1), ("end_crafting_table", 2),
                       ("extreme_crafting_table", 3), ("neutron_collector", 4)):
        row = pack.raw[supplies["avaritia:" + name]["recipe"]]
        require(row["type"] == "avaritia:shaped_table" and row["tier"] == tier,
                f"{name} table tier changed")
    return checked


def cold_kettle(kit, recipe):
    """HerbalBrews 1.1.4 starts a campfire kettle cold. Each powder use adds 35 heat."""
    expect = {slot["item"] for slot in recipe["ingredients"]} | {"minecraft:water_bucket"}
    stocked = Counter()
    for stack in kit["items"]:
        name, _, qty = stack.partition(" ")
        stocked[name] += int(qty or "1")
    require(expect <= stocked.keys(), f"missing tea stock {expect - stocked.keys()}")
    require(recipe["heat_amount"] == 40 and recipe["fluid_amount"] == 10, "recheck kettle heat and water")
    require(stocked["minecraft:blaze_powder"] * 35 >= recipe["heat_amount"], "campfire kettle needs two powders")


def check(data, pack, root=ROOT, report=None):
    directions = stock.all_directions(stock.sources())
    reported = coverage(data, directions)
    fixtures(data)
    cold_kettle(data["exile_core:process_tea_kettle"], pack.raw["herbalbrews:kettle_brewing/green_tea"])
    catalytic(data["exile_core:catalytic_plant"], stock.frames(root)["catalytic_plant"])
    vessels(root)
    result = citations(pack, stock.supplies())
    if report:
        Path(report).write_text(json.dumps({"kits": reported, "directions": directions,
            "encounters": data["_situations"], "context": CONTEXT}, ensure_ascii=False,
            indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(len(reported), "kits,", len(set().union(*reported.values())), "supplies and creatures,",
          len(data["_situations"]), "encounters,", len(directions), "directions,",
          result["recipe"], "extra recipes,", result["action"], "additional actions and sites.")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--report")
    args = parser.parse_args()
    check(stock.load(HERE / "processes.json"), read_world(), report=args.report)
