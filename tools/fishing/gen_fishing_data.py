#!/usr/bin/env python3
"""Writes Exile Core's Fishing data from the Tide fork's fish data (#322): the water tags, and the food and kitchen rows.

A fish's water is what the Fishing skill must open before it bites (libs/exile-rules FishingRules.Water):
  cave         Tide's underground fish (Fishing 10: "cave fish in the dark pools underground", #2189)
  sky          the Welkin's sky fish, frontier_waters.json "sky" (Fishing 20; they leave the cave water, #2189)
  sea          Tide's saltwater fish (Fishing 30: "sea fish")
  lava         Tide's lava fish (Fishing 60)
  night_storm  fish that bite only at night, only in rain or storm, or only under a moon phase (Fishing 75)
  void         Tide's void fish (the Abyssal node)
  legendary    Tide's #tide:legendary_fish (Fishing 99)
River and lake fish (Tide's freshwater, and vanilla fish) carry no tag. A fish in several tags counts as the hardest.
crates.json takes Tide's #tide:crates. Entries are optional, so Exile Core loads without Tide.

Quest fish (#1182): the Angler's ask (exile_commons:fish_request) picks one fish a day from quest.json, or, where the
town lies in one of Exile Frontier's fishing regions (frontier_waters.json), from quest/<region>.json: that region's
fresh fish, the river's, the fish that bite in any fresh water, and Tide's own regional fish whose biome tag falls in
it (QUEST_REGIONS). quest.json is every such fresh fish plus the sea's. Never a fish of a water above the sea
(cave, sky, lava, night and storm, void) nor a legendary, so the ask stays in Acts 0-5.
Other mods' fish data that the Tide fork ships itself (TIDE_SHIPPED: data/<mod>/fishing/fish, for mods in the pack, #1398)
take their water by folder too, with their legal lengths loading only with their mod; their food rows (raw, and the
mod's own cooked fish) go to exile/foods/<mod>.json at one of the Tide dish sizes (SHIPPED_FOOD).
Other mods' fish ported from Tide Extra Compatibility (tools/fishing/port_tide_compat.py, listed in
tide_compat_ported.json) take their water the same way, by folder, and their legal lengths load only with their own mod;
their food stays their mod's own.

Legal lengths (data_maps/item/legal_length.json, #817): each fish's typical low length in cm, Tide's 10th percentile, so
about one catch in ten is undersized and may be let go at Fishing 45 (skills/FishRelease). Each entry loads only with Tide.

Food (exile/foods/tide.json): a raw fish's calories follow the cooked fish it becomes (Tide's #tide:cookable/<dish>
tags); fish that cook into nothing (Nether and legendary fish) are eaten raw. Kitchen (exile/kitchen_recipes/tide.json):
each cooked dish takes any fish of its tag over a fire, as vanilla cod does.

Run from the repository root after taking a new Tide release: python3 tools/fishing/gen_fishing_data.py
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[2]
TIDE = ROOT / "mods/tide/src/generated-1.21.1/resources/data/tide"
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
OUT = CORE / "tags/item/fishing"
COMPAT = ROOT / "tools/fishing/tide_compat_ported.json"  # paths under mods/exile-core/src/main/resources/data/
# Other mods' fish data the Tide fork ships under data/<mod>/: only the mods the pack carries. Vanilla's (data/minecraft)
# stays out on purpose: cod and the rest must keep biting at Fishing 1.
TIDE_SHIPPED = ["fishofthieves"]
# Their food: raw and cooked rows (exile/foods/<mod>.json) at one of DISHES' sizes; cooked = the mod's cooked item id.
SHIPPED_FOOD = {"fishofthieves": ("cooked_fish", "fishofthieves:cooked_{}")}  # every Fish of Thieves fish is 25-60 cm
# dish -> (raw kcal, cooked kcal, protein raw/cooked, fat raw/cooked, kitchen seconds); vanilla cod is 200 raw, 300 cooked
DISHES = {
    "small_cooked_fish": (90, 150, 4, 6, 1, 2, 4),
    "cooked_fish": (200, 300, 8, 12, 2, 4, 6),
    "large_cooked_fish": (400, 600, 16, 24, 4, 8, 10),
    "grilled_tuna": (350, 520, 16, 22, 4, 6, 10),
}
RAW_ONLY_KCAL = 220  # fish with no cooked dish (Nether, End and legendary fish)
# Tide's regional fish (their found_in biome tags) by the Frontier region they belong to, for the quest tags
QUEST_REGIONS = {
    "#tide:has_cherry_grove_fish": ["temperate"],
    "#tide:has_frozen_fish": ["frozen"],
    "#tide:has_desert_fish": ["arid"],
    "#tide:has_swamp_fish": ["wet"],
    "#tide:has_jungle_fish": ["wet"],
}


def food(kcal, protein, fat, tier, group, poison=None):
    row = {"calories": kcal, "carbs": 0, "protein": protein, "fat": fat, "vitamins": 1 if tier == "raw" else 2,
           "tier": tier, "group": group}
    if poison is not None:
        row["poison"] = poison
    return row


def write_food(all_fish):
    foods, kitchen, cooked_by = {}, {}, {}
    for dish, (rk, ck, rp, cp, rf, cf, secs) in DISHES.items():
        raw = json.loads((TIDE / f"tags/item/cookable/{dish}.json").read_text())["values"]
        for fish in raw:
            cooked_by[fish] = dish
            foods.setdefault(fish, food(rk, rp, rf, "raw", "raw_fish", 0.1))
        foods[f"tide:{dish}"] = food(ck, cp, cf, "campfire", "cooked")
        kitchen[f"tide:{dish}"] = {"ingredients": [{"tag": f"tide:cookable/{dish}", "count": 1}], "needs": ["fire"],
                                   "seconds": secs, "calories": 10}
    for fish in all_fish - cooked_by.keys():
        foods[fish] = food(RAW_ONLY_KCAL, 8, 2, "raw", "raw_fish", 0.1)
    foods["tide:fish_slice"] = food(60, 3, 1, "raw", "raw_fish", 0.1)
    foods["tide:cooked_fish_slice"] = food(100, 4, 1, "campfire", "cooked")
    (CORE / "exile/foods/tide.json").write_text(json.dumps(dict(sorted(foods.items())), indent=2) + "\n")
    for ns, (dish, cooked) in SHIPPED_FOOD.items():
        rk, ck, rp, cp, rf, cf, _ = DISHES[dish]
        path = CORE / f"exile/foods/{ns}.json"
        # This file also contains hand-maintained foods from the same mod (for example fruit).
        rows = json.loads(path.read_text()) if path.exists() else {}
        for f in sorted((TIDE.parent / ns / "fishing/fish").glob("*/*.json")):
            fish = json.loads(f.read_text())["fish"]
            rows[fish] = food(rk, rp, rf, "raw", "raw_fish", 0.1)
            rows[cooked.format(fish.split(":", 1)[1])] = food(ck, cp, cf, "campfire", "cooked")
        path.write_text(json.dumps(dict(sorted(rows.items())), indent=2) + "\n")
        print(f"foods/{ns}: {len(rows)}")
    (CORE / "exile/kitchen_recipes/tide.json").write_text(json.dumps(kitchen, indent=2) + "\n")
    print(f"foods: {len(foods)}, kitchen dishes: {len(kitchen)}")
NIGHT = (12000, 24000)


def night_only(cond):
    """A time_of_day condition whose every range lies inside the night."""
    ranges = cond.get("ranges", [])
    return bool(ranges) and all(NIGHT[0] <= r["min"] and r["max"] <= NIGHT[1] for r in ranges)


def is_night_or_storm(conditions):
    for c in conditions:
        if c["type"] in ("tide:weather", "tide:moon_phase"):
            return True
        if c["type"] == "tide:time_of_day" and night_only(c):
            return True
    return False


def optional(ids):
    return [{"id": i, "required": False} for i in sorted(set(ids))]


def write_quest(tags, legendary):
    """quest.json and quest/<region>.json (#1182), from Tide's fresh fish and the sea's."""
    table = json.loads((ROOT / "tools/fishing/frontier_waters.json").read_text())
    regions, placed = list(table["regions"]), table["fish"]
    hard = set(legendary).union(*(tags[w] for w in ("cave", "sky", "lava", "night_storm", "void")))
    by_region = {r: [] for r in regions}
    fresh = []
    for f in sorted((TIDE / "fishing/fish/freshwater").glob("*.json")):
        data = json.loads(f.read_text())
        fish = data["fish"]
        if fish in hard:
            continue
        fresh.append(fish)
        found = [b for c in data.get("conditions", []) if c["type"] == "tide:found_in" for b in c.get("biomes", [])]
        if fish in placed:
            homes = regions if "river" in placed[fish] else [r for r in placed[fish] if r in by_region]
        elif not found:
            homes = regions
        else:
            homes = sorted({r for b in found for r in QUEST_REGIONS.get(b, [])})
        for r in homes:
            by_region[r].append(fish)
    (OUT / "quest.json").write_text(json.dumps({"values": optional(fresh + [f for f in tags["sea"] if f not in hard])}, indent=2) + "\n")
    (OUT / "quest").mkdir(exist_ok=True)
    for r, ids in by_region.items():
        (OUT / "quest" / f"{r}.json").write_text(json.dumps({"values": optional(ids)}, indent=2) + "\n")
        print(f"quest/{r}: {len(ids)}")


def main():
    tags = {"cave": [], "sky": [], "sea": [], "lava": [], "night_storm": [], "void": []}
    all_fish, legal = set(), {}
    folder_water = {"saltwater": "sea", "underground": "cave", "lava": "lava", "void": "void"}
    sky = set(json.loads((ROOT / "tools/fishing/frontier_waters.json").read_text()).get("sky", {}).get("fish", []))
    ported = [CORE.parent / rel for rel in json.loads(COMPAT.read_text()) if "/fishing/fish/" in rel]
    ported += [f for ns in TIDE_SHIPPED for f in sorted((TIDE.parent / ns / "fishing/fish").glob("*/*.json"))]
    for f in sorted((TIDE / "fishing/fish").glob("*/*.json")) + ported:
        data = json.loads(f.read_text())
        if f.is_relative_to(TIDE):
            all_fish.add(data["fish"])
        if "size" in data:
            legal[data["fish"]] = (data["size"]["typical_low_cm"], data.get("associated_mods") or [data["fish"].split(":")[0]])
        water = "sky" if data["fish"] in sky else folder_water.get(f.parent.name)
        if water:
            tags[water].append(data["fish"])
        if is_night_or_storm(data.get("conditions", [])):
            tags["night_storm"].append(data["fish"])
    legendary = json.loads((TIDE / "tags/item/legendary_fish.json").read_text())["values"]
    OUT.mkdir(parents=True, exist_ok=True)
    for name, ids in tags.items():
        (OUT / f"{name}.json").write_text(json.dumps({"values": optional(ids)}, indent=2) + "\n")
    (OUT / "legendary.json").write_text(json.dumps({"values": optional(legendary)}, indent=2) + "\n")
    write_quest(tags, legendary)
    (OUT / "crates.json").write_text(json.dumps({"values": [{"id": "#tide:crates", "required": False}]}, indent=2) + "\n")
    for name, ids in {**tags, "legendary": legendary}.items():
        print(f"{name}: {len(set(ids))}")
    write_food(all_fish)
    maps = CORE / "data_maps/item"
    maps.mkdir(parents=True, exist_ok=True)
    # Conditions go on each entry: NeoForge reads them per value in a data map, not on the file.
    def loaded(mods):
        return [{"type": "neoforge:mod_loaded", "modid": m} for m in dict.fromkeys(["tide", *mods])]
    (maps / "legal_length.json").write_text(json.dumps({"values": {
        fish: {"neoforge:conditions": loaded(mods), "value": cm} for fish, (cm, mods) in sorted(legal.items())}},
        indent=2) + "\n")
    print(f"legal lengths: {len(legal)}")


if __name__ == "__main__":
    main()
