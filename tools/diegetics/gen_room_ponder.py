#!/usr/bin/env python3
"""Writes a Ponder scene for every Commons room type into ponder/rooms.json.

A room is shown the way a player makes one: four walls with a door and a light go up (no words), then each thing the
room needs is set inside, saying its checklist line (exile_commons.room_need.<need>, the room card's own words), and
last the room's name and who in town gains which verb there. The data rooms come from room_types.json; the older
rooms whose needs live in code (RoomTypeNeeds) are listed in ENUM_ROOMS below, which must follow that file.

Each need shows one block that meets it: a furniture category's block (exile/furniture/*.json, preferring PREFER),
a work fragment's block (WORK), a trait's station (TRAITS) or a shape (windows, volume, bars, an iron door). A room
with a need that no block here can show is left out and listed. Scenes hang on the blocks the room needs, so holding
W on a bed shows the bunkroom, the bedroom and the clinic.

    gen_room_ponder.py           write rooms.json (then run gen_ponder.py for the schematics and lang)
    gen_room_ponder.py --check   exit non-zero if rooms.json is stale

Stdlib only.
"""
from __future__ import annotations

import argparse
import glob
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_ponder import dump_scenes  # noqa: E402
COMMONS = ROOT / "mods" / "exile-commons" / "src" / "main" / "resources"
ROOMS = COMMONS / "data" / "exile_commons" / "exile" / "room_types.json"
LANG = COMMONS / "assets" / "exile_commons" / "lang" / "en_us.json"
OUT = ROOT / "mods" / "exile-core" / "src" / "main" / "resources" / "assets" / "exile_core" / "ponder" / "rooms.json"

# A furniture category's block in a scene: the first of these its category lists, else its first exile_/minecraft one.
ENTITIES = {"minecraft:painting", "minecraft:item_frame", "minecraft:armor_stand"}   # placed as creatures, not blocks
PREFER = {"bed": "minecraft:red_bed", "table": "handcrafted:oak_table", "seat": "handcrafted:oak_chair",
          "storage": "exile_core:oak_chest", "crate": "chipped:oak_crate", "desk": "handcrafted:oak_desk",
          "shelf": "handcrafted:oak_shelf", "counter": "handcrafted:oak_counter", "lamp": "minecraft:lantern",
          "tool_rack": "create:brown_toolbox", "wardrobe": "furniture:oak_wardrobe", "rug": "farmersdelight:canvas_rug",
          "food_storage": "farmersdelight:oak_cabinet", "plant": "minecraft:flower_pot", "picture": "minecraft:painting",
          "stove": "farmersdelight:stove", "sink": "minecraft:water_cauldron",
          "meeting_table": "minecraft:bell", "trophy": "exile_core:specimen_case", "basin": "exile_core:brew_shelf"}
# A work fragment's block: the room scan matches the fragment inside a block id.
WORK = {"_drying_rack": "twilightforest:oak_drying_rack", "_mould": "exile_core:ingot_mould",
        "ammo_crate": "exile_core:munitions_rack", "arrow_rack": "exile_core:arrow_rack",
        "baker_station": "bakery:baker_station", "blast_furnace": "exile_core:blast_furnace",
        "cauldron": "exile_core:cauldron", "create:crushing_wheel": "create:crushing_wheel",
        "create:mechanical_saw": "create:mechanical_saw", "crucible": "exile_core:crucible",
        "culturaldelights:oven": "culturaldelights:oven", "dye_cauldron": "amendments:dye_cauldron",
        "exile_core:basket": "exile_core:basket", "exile_core:brine": "exile_core:brine_barrel",
        "exile_core:drawing_bench": "exile_core:drawing_bench", "exile_core:well": "exile_core:well",
        "factory_controller": "exile_core:factory_controller", "fermentation_barrel": "vinery:fermentation_barrel",
        "jukebox": "minecraft:jukebox", "keg": "brewinandchewin:keg", "kiln": "exile_core:kiln_hatch",
        "mason_table": "chipped:mason_table", "millstone": "create:millstone", "note_block": "minecraft:note_block",
        "notice_board": "exile_legends:notice_board", "pickling_crock": "exile_core:crock",
        "rod_holder": "exile_core:rod_holder", "salt_pan": "exile_core:salt_pan", "sawhorse": "exile_core:sawhorse",
        "smoking_station": "smoker:smoking_station",
        "supplementaries:cage": "supplementaries:cage", "toll_post": "exile_legends:toll_post",
        "munitions_rack": "exile_core:munitions_rack", "storage_jar": "exile_core:storage_jar",
        "steam_engine": "create:steam_engine", "schematic_table": "create:schematic_table",
        "schematicannon": "create:schematicannon", "computercraft:computer": "computercraft:computer_normal",
        "ae2:controller": "ae2:controller", "ae2:drive": "ae2:drive", "dustydecorations:globe": "dustydecorations:globe",
        "goety:dark_altar": "goety:dark_altar", "ritual_brazier": "ars_nouveau:ritual_brazier",
        "hide_sack": "exile_core:hide_sack", "rain_cistern": "exile_core:rain_cistern",
        "disco_ball": "exile_legends:disco_ball", "glassblower": "chipped:glassblower", "lightroom": "exposure:lightroom",
        "stamp_mill": "exile_core:crank_stamp_mill", "stone_saw": "exile_core:stone_saw", "sawmill": "exile_core:crank_sawmill",
        "smeltery": "tconstruct:smeltery_controller", "generator": "exile_core:generator",
        "rocker_box": "exile_core:rocker_box", "toll_bar": "exile_legends:toll_bar",
        "enchanting_apparatus": "ars_nouveau:enchanting_apparatus", "imbuement_chamber": "ars_nouveau:imbuement_chamber",
        "minecraft:bell": "minecraft:bell", "minecraft:lectern": "minecraft:lectern", "ars_nouveau:scribes_table": "ars_nouveau:scribes_table",
        "apple_press": "vinery:apple_press", "crab_trap": "crabbersdelight:crab_trap",
        "pulley": "create:rope_pulley"}
TRAITS = {"workroom/arcana": "exile_core:arcana_bench", "workroom/smithy": "tconstruct:tinkers_anvil",
          "workroom/joinery": "exile_core:workbench", "workroom/apothecary": "exile_core:alchemy_bench",
          "workroom/lab": "exile_core:chemists_bench", "workroom/textile": "chipped:loom_table",
          "kept": "supplementaries:jar", "sauna_stove": "exile_core:salt_pan"}
# A stove is a vertical pair in the room scan. A salt pan on its own only meets the saltworks requirement.
SUPPORT = {"sauna_stove": "minecraft:campfire[lit=true]"}
# The rooms whose needs live in RoomTypeNeeds.java: need id -> (block, count). Keep in step with that file.
ENUM_ROOMS = {
    "bedroom": [("bed", "bed", 1)], "kitchen": [("stove", "stove", 1), ("counter", "counter", 1)],
    "tavern": [("bar", "bar", 1), ("table", "table", 1), ("seat_4", "seat", 4)],
    "workshop": [("workbench", "@exile_core:workbench", 1)], "storehouse": [("storage_3", "storage", 3)],
    "study": [("desk", "desk", 1), ("shelf", "shelf", 1)], "shrine": [("altar", "altar", 1)],
    "clinic": [("basin", "basin", 1), ("bed", "bed", 1)],
    "guardhouse": [("weapon_rack", "weapon_rack", 1), ("armor_stand", "armor_stand", 1)],
    "town_hall": [("town_ledger", "@exile_commons:town_ledger", 1), ("meeting_table", "meeting_table", 1)],
    "grave": [("coffin", "coffin", 1), ("headstone", "headstone", 1)],
    "smithy": [("smithy_station", "@tconstruct:tinkers_anvil", 1)],
    "joinery": [("joinery_station", "@exile_core:workbench", 1)],
    "apothecary": [("apothecary_station", "@exile_core:alchemy_bench", 1)],
    "laboratory": [("lab_station", "@exile_core:chemists_bench", 1)],
    "weaving_room": [("textile_station", "@chipped:loom_table", 1)],
    "dining_room": [("table", "table", 1), ("seat_2", "seat", 2)],
    "library": [("shelf_4", "shelf", 4), ("seat", "seat", 1)],
}
WALL, FLOOR, DOOR = "minecraft:spruce_planks", "minecraft:oak_planks", "minecraft:oak_door"
DOC = ["Ponder scenes for the Commons room types, WRITTEN by tools/diegetics/gen_room_ponder.py from",
       "exile_commons room_types.json and the furniture data: edit those or the generator, never this file. Same",
       "format as scenes.json, with a title and per-beat say lines in place of a process card."]


def furniture() -> dict[str, list[str]]:
    out: dict[str, list[str]] = {}
    for path in sorted(glob.glob(str(ROOT / "mods" / "*" / "src" / "main" / "resources" / "data" / "*" / "exile" / "furniture" / "*.json"))):
        for block, v in json.load(open(path)).items():
            if isinstance(v, dict) and not block.startswith("#"):
                out.setdefault(v.get("category"), []).append(block)
    return out


def category_block(cat: str, fm: dict[str, list[str]]) -> str | None:
    if cat in PREFER:
        return PREFER[cat]
    ids = fm.get(cat, [])
    return next((b for b in ids if b.startswith(("exile_", "minecraft:"))), ids[0] if ids else None)


def group_blocks(g: dict, fm: dict[str, list[str]]) -> tuple[list[tuple[str, int]], dict] | None:
    """The blocks one need shows (block, count), and any change to the shell (windows, bars, door, size)."""
    # Both profiles use the hot pool route. The old bath furniture is absent.
    if g.get("need") == "hot_bath":
        return [("minecraft:magma_block", g["materials"]["magma_block"])], {}
    if g.get("need") == "basins_2":
        return [("exile_core:plumbed_basin", g["furniture"]["sink"])], {}
    for cat, n in g.get("furniture", {}).items():
        b = category_block(cat, fm)
        if b:
            return [(b, n)], {}
    for frag in g.get("work", []):
        if frag in WORK:
            return [(WORK[frag], 1)], {}
    for trait, n in g.get("traits", {}).items():
        if trait in TRAITS:
            return [(TRAITS[trait], n)], {}
    if "shape" in g:
        return [], dict(g["shape"])
    if "materials" in g:
        return [], {"materials": dict(g["materials"])}
    return None


class Room:
    """A walled room on the plate: allocates floor cells for furniture, beds taking two."""

    def __init__(self, side: int):
        self.side, self.door_x = side, side // 2
        self.free = [(x, z) for z in range(1, side - 1) for x in range(1, side - 1)
                     if not (x == self.door_x and z >= side - 3) and (x, z) != (1, side - 2)]

    def take(self, two: bool) -> list[tuple[int, int]] | None:
        for x, z in self.free:
            if not two:
                self.free.remove((x, z))
                return [(x, z)]
            if (x, z + 1) in self.free:
                self.free.remove((x, z))
                self.free.remove((x, z + 1))
                return [(x, z), (x, z + 1)]
        return None


def shell(side: int, shape: dict) -> tuple[list[dict], dict[tuple[int, int, int], str]]:
    """Walls three high with a wooden door and a light, and the cells the shape's own need later turns into windows,
    bars or an iron door (set by that need's beat, so the need shows its own change)."""
    special: dict[tuple[int, int, int], str] = {}
    ring = [(x, z) for x in range(side) for z in range(side) if x in (0, side - 1) or z in (0, side - 1)]
    windowed = [(x, 2, z) for x, z in ring if 0 < x < side - 1 or 0 < z < side - 1]
    windowed = [c for c in windowed if not (c[0] == side // 2 and c[2] == side - 1)]
    for c in windowed[:shape.get("windows", 0)]:
        special[c] = "minecraft:glass_pane"
    for c in windowed[shape.get("windows", 0):][:shape.get("materials", {}).get("iron_bars", 0)]:
        special[c] = "minecraft:iron_bars"
    if "iron_door" in shape.get("materials", {}):
        special[(side // 2, 1, side - 1)] = "minecraft:iron_door[half=lower,facing=south]"
        special[(side // 2, 2, side - 1)] = "minecraft:iron_door[half=upper,facing=south]"
    out = [{"id": DOOR + "[half=lower,facing=south]", "at": [side // 2, 1, side - 1]},
           {"id": DOOR + "[half=upper,facing=south]", "at": [side // 2, 2, side - 1]},
           {"id": "minecraft:lantern", "at": [1, 1, side - 2]}]
    out.append({"id": "minecraft:air", "from": [1, 1, 1], "to": [side - 2, 3, side - 2]})   # first: it keeps the inside
    out.append({"id": WALL, "from": [0, 1, 0], "to": [side - 1, 3, side - 1]})
    return out, special


def scene(rid: str, needs: list[tuple[str, list[tuple[str, int]], dict]], unlocks: list[dict], lang: dict) -> dict:
    volume = max([s.get("volume", 0) for _, _, s in needs] + [0])
    side = 7
    while (side - 2) ** 2 * 3 < volume and side < 11:
        side += 2
    shape: dict = {}
    for _, _, s in needs:
        shape.update(s)
    room = Room(side)
    mid = [side // 2, 1, side // 2]
    walls, special = shell(side, shape)
    beats: list[dict] = [{"show": walls, "item": WALL, "focus": [side // 2, 2, side - 1]}]
    hang: list[str] = []
    for need, blocks, own in needs:
        show, spawned, item = [], [], None
        kinds = {"windows": "glass_pane", "iron_bars": "iron_bars", "iron_door": "iron_door"}
        wants = [kinds[k] for k in [*own, *own.get("materials", {})] if k in kinds]
        sets = [{"id": b, "at": list(c)} for c, b in special.items() if any(w in b for w in wants)]
        for block, count in blocks:
            item = item or block
            hang.append(block)
            for _ in range(min(count, 8)):
                cells = room.take(block.endswith("_bed") or block == "smoker:smoking_station")
                if not cells:
                    break
                if block == "smoker:smoking_station":
                    show.append({"id": block + "[facing=south]", "at": [cells[1][0], 1, cells[1][1]]})
                    show.extend({"id": "minecraft:cobblestone", "at": [cells[0][0], y, cells[0][1]]} for y in (1, 2, 3))
                elif len(cells) == 2:
                    show += [{"id": block + "[part=head,facing=north]", "at": [cells[0][0], 1, cells[0][1]]},
                             {"id": block + "[part=foot,facing=north]", "at": [cells[1][0], 1, cells[1][1]]}]
                elif need == "hot_bath":
                    x, z = cells[0]
                    sets.append({"id": block, "at": [x, 0, z]})
                    show.append({"id": "minecraft:water", "at": [x, 1, z]})
                elif need in SUPPORT:
                    x, z = cells[0]
                    show += [{"id": block, "at": [x, 2, z]}, {"id": SUPPORT[need], "at": [x, 1, z]}]
                elif block in ENTITIES:   # a painting is an entity, not a block: stood on its cell, facing in
                    spawned.append({"id": block, "at": [cells[0][0], 1, cells[0][1]]})
                else:
                    show.append({"id": block, "at": [cells[0][0], 1, cells[0][1]]})
        beat = {"focus": show[0]["at"] if show else mid, "say": lang.get(f"exile_commons.room_need.{need}", need.replace("_", " "))}
        if show:
            beat["show"] = show
        if spawned:
            beat["entity"] = spawned
            beat["focus"] = beat.get("focus") if show else spawned[0]["at"]
        if sets:
            beat["set"], beat["focus"] = sets, sets[0]["at"]
            item = item or sets[0]["id"].split("[")[0]
        if item:
            beat["item"] = "minecraft:cauldron" if item == "minecraft:water_cauldron" else item
        beats.append(beat)
    name = lang.get(f"exile_commons.room.{rid}", rid.replace("_", " ").title())
    verbs = " ".join(f"{u['who'].replace('_', ' ').capitalize()}: {u['verb']}." for u in unlocks)
    beats.append({"focus": mid, "say": f"{name}. {verbs}".strip()})
    components = [b for b in dict.fromkeys(hang) if b not in ("minecraft:chest", "minecraft:water_cauldron")][:2]
    return {"family": "rooms", "requires": "exile_commons", "title": name, "components": components or [WALL],
            "plate": side, "ground": [FLOOR], "beats": beats}


def build() -> tuple[dict, list[str]]:
    lang = json.load(open(LANG, encoding="utf-8"))
    fm, skipped, scenes = furniture(), [], {}
    for rid, need_list in ENUM_ROOMS.items():
        needs = []
        for need, what, count in need_list:
            block = what[1:] if what.startswith("@") else category_block(what, fm)
            needs.append((need, [(block, count)] if block else [], {}))
        scenes[f"room_{rid}"] = scene(rid, needs, [], lang)
    for rid, room in json.load(open(ROOMS)).items():
        if rid.startswith("_"):
            continue
        needs, lost = [], []
        for g in room["requires"]:
            got = group_blocks(g, fm)
            if got is None:
                lost.append(g.get("need", "?"))
            else:
                needs.append((g.get("need", "?"), *got))
        if lost:
            skipped.append(f"{rid}: no block shows {', '.join(lost)}")
            continue
        scenes[f"room_{rid}"] = scene(rid, needs, room.get("unlocks", []), lang)
    return {"_doc": DOC, "scenes": scenes}, skipped


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    data, skipped = build()
    text = dump_scenes(data)
    for s in skipped:
        print("left out:", s)
    if args.check:
        stale = not OUT.exists() or OUT.read_text(encoding="utf-8") != text
        print(f"{OUT.name} is stale; run gen_room_ponder.py" if stale else f"{OUT.name} is up to date")
        return 1 if stale or skipped else 0
    OUT.write_text(text, encoding="utf-8")
    print(f"{len(data['scenes'])} room scenes -> {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
