"""Check the art actually addressed by process models and workshop bodies.

Use --client PATH with a Minecraft 1.21.1 client jar for the exact vanilla parent models.
The default check needs just this checkout. Test pads, entities and the player are separate
from the stock. An entry in 'textures', a particle or a filename alone does not count.
"""
from argparse import ArgumentParser
from collections import defaultdict
from functools import lru_cache
import hashlib
import json
from pathlib import Path
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / "tools/blender"), str(ROOT / "tools/multiblocks")]
import block_model
import frame_stock
import check_supplies

# Only a fallback when vanilla resources are absent. Explicit elements always take precedence.
TEMPLATES = {
    "cube": "up down north south east west", "cube_all": "all", "cube_column": "end side",
    "cube_bottom_top": "top side bottom", "orientable": "front top side",
    "orientable_vertical": "front side", "stairs": "top side bottom", "cross": "cross", "soul_torch": "torch",
    "template_lantern": "lantern", "pressure_plate_up": "texture", "pressure_plate_down": "texture",
}
FACES = {"rift_stabilizer": "rift_threshold", "heartblood_circle": "hb_wine"}
# These models draw their entire body in the renderer. The stationary model has no elements.
MOVING = {"exile_core:clay_cauldron": ("exile_core:block/works/clay_cauldron_pot",)}
STATION = "exile_core:block/stations/"


def require(condition, detail):
    if not condition:
        raise ValueError(detail)


def refs(value):
    """All models addressed by variants, multipart apply lists and weighted alternatives."""
    if isinstance(value, dict):
        if "model" in value:
            yield value["model"]
        for child in value.values():
            yield from refs(child)
    elif isinstance(value, list):
        for child in value:
            yield from refs(child)


def resolve(model, ref):
    target = block_model.texture(ref, model["textures"])
    require(target, f"unresolved {ref} in {model['textures']}")
    return target


def used(model):
    return {resolve(model, face["texture"]) for part in model["elements"]
            for face in part["faces"].values()} | {resolve(model, "#" + layer)
            for layer in model.get("layers", ())}


class Assets:
    def __init__(self, root, client=None):
        self.client = client
        self.assets = {}
        for path in (root / "mods").glob("*/src/*/resources/assets/*"):
            if path.is_dir() and (path.name.startswith("exile_") or path.name == "hbm"):
                require(path.name not in self.assets, f"ambiguous assets for {path.name}")
                self.assets[path.name] = path

    def path(self, key, folder, suffix=".json"):
        ns, name = key.split(":", 1)
        return self.assets[ns] / folder / (name + suffix)

    @lru_cache(None)
    def model(self, name):
        if ":" not in name:
            return self.model("minecraft:" + name)
        blank = {"textures": {}, "elements": []}
        if name in ("neoforge:item/default", "neoforge:item/default-tool"):
            return blank
        if name.startswith("minecraft:"):
            leaf = name.split("/")[-1]
            if name in ("minecraft:item/generated", "minecraft:builtin/generated", "minecraft:builtin/entity"):
                return {**blank, "sprite": True}
            if self.client is None and name in ("minecraft:item/handheld", "minecraft:item/handheld_rod"):
                return {**blank, "sprite": True}
            if self.client is None:
                slots = TEMPLATES.get(leaf, "").split()
                return {**blank, "layers": slots}
            key = "assets/minecraft/models/" + name.split(":")[1] + ".json"
            row = json.loads(self.client.read(key))
        else:
            row = frame_stock.load(self.path(name, "models"))
        tinkers = row.get("loader") in ("tconstruct:tool", "tconstruct:material")
        parent_id = row.get("parent")
        # Upstream Tinkers display parents supply transforms, not the part textures.
        if tinkers and parent_id and parent_id.startswith("tconstruct:item/"):
            parent = blank
        else:
            parent = self.model(parent_id) if parent_id else blank
        textures = {**parent["textures"], **row.get("textures", {})}
        layers = [k for k in textures if k.startswith("layer")] if parent.get("sprite") else parent.get("layers", [])
        if tinkers:
            require(not parent.get("sprite"), f"{name} loses its named textures to item generation")
        if row.get("loader") == "tconstruct:material":
            layers = ["texture"]
        if row.get("loader") == "tconstruct:tool":
            layers = [part["name"] for part in row["parts"]]
        return {"textures": textures, "elements": row.get("elements", parent["elements"]),
                "layers": [] if row.get("elements") else layers, "sprite": parent.get("sprite", False)}

    def sheets(self):
        return (self.assets["exile_core"] / "textures/block/stations").glob("*.png")

    def states(self, key):
        return sorted(set(refs(frame_stock.load(self.path(key, "blockstates")))))

    def inventory(self, key):
        name = key.replace(":", ":item/")
        return used(self.model(name)) if self.path(name, "models").is_file() else set()

    @lru_cache(None)
    def digest(self, texture):
        data = self.path(texture, "textures", ".png").read_bytes()
        require(data[:8] == b"\x89PNG\r\n\x1a\n", f"bad PNG {texture}")
        if texture.startswith(STATION):
            require(data[16:24] == (16).to_bytes(4, "big") * 2, f"not native size {texture}")
        return hashlib.sha256(data).digest()

    def check_vanilla(self, references):
        if self.client:
            for texture in references:
                if texture.startswith("minecraft:"):
                    self.client.getinfo("assets/minecraft/textures/" + texture.split(":")[1] + ".png")

    def check_scope(self, records, what):
        owners = defaultdict(set)
        for key, textures in records.items():
            self.check_vanilla(textures)
            for tile in textures:
                if tile.startswith("exile_"):
                    owners[self.digest(tile)].add(key)
        lost = records.keys() - {next(iter(v)) for v in owners.values() if len(v) == 1}
        require(not lost, f"{what} missing an exclusive surface among these {what}s {sorted(lost)}")
        return set(owners)


def kit_stock(kits):
    fixtures = [v for k, v in kits.items() if not k.startswith("_")]
    placed = {row["block"].split("[")[0] for v in fixtures for row in v.get("blocks", [])}
    hand = {item for v in fixtures for item in check_supplies.fixture(v)}
    hand -= {row["type"] for v in fixtures for row in v.get("entities", [])} - {raw.split()[0] for v in fixtures for raw in v.get("items", [])}
    return sorted(i for i in placed if i.startswith("exile_")), sorted(i for i in hand - placed if i.startswith("exile_"))


def kit_art(art, kits):
    blocks, items = kit_stock(kits)
    inventory = {i: art.inventory(i) for i in items}
    world = {}
    mounted = {t for held in inventory.values() for t in held if t.startswith(STATION)}
    paired = states = 0
    for key in blocks:
        union = set()
        for name in (*art.states(key), *MOVING.get(key, ())):
            references = used(art.model(name))
            union.update(references)
            states += 1
        world[key] = union
        held = art.inventory(key)
        art.check_vanilla(held)
        tiles = {v for v in union if v.startswith(STATION)}
        if tiles and held and not any(x.startswith("exile_") and ":item/" in x for x in held):
            require(tiles & held, f"{key} still held with a different surface")
            paired += 1
        mounted.update(tiles)
    art.check_scope(world, "block")
    art.check_scope(inventory, "item")
    expected = {STATION + p.stem for p in art.sheets()}
    require(mounted == expected, f"check unused or missing station art {expected ^ mounted}")
    print(f"{len(world)} kit blocks, {states} models, {len(inventory)} other kit items, "
          f"{len(mounted)} station tiles, {paired} inlaid 3D pairs")
    return world


def frame_art(art, frames, fittings):
    seen = {}
    formed = 0
    for name, plan in frames.items():
        group = frame_stock.family(name, plan)
        form = plan.get("form", {})
        if not form:
            require("controller" in plan.get("properties", {}).get("plan", {}), f"{name} missing controller")
            continue
        model = form["model"]
        assignment = fittings.get(group, {})
        tile = assignment.get("face", assignment.get("id", FACES.get(group, "face_" + group)))
        painted = used(art.model(model))
        face = {t for t in painted if t.endswith("/" + tile)}
        require(len(face) == 1, f"{model} lacks {tile}")
        for t in painted:
            if t.startswith("exile_"):
                art.digest(t)
        marker, = face
        if assignment:
            item = "exile_core:" + assignment["id"]
            require(marker in art.inventory(item), f"{name} part lost its face in the hand")
            for m in art.states(item):
                piece = art.model(m)
                require(marker in used(piece), f"{name} fitting art")
                for side in ("north", "south", "east", "west"):
                    # Follow the structural renderer's first culled face, including inherited models.
                    tiles = [resolve(piece, face["texture"]) for part in piece["elements"]
                             for face in part["faces"].values() if face.get("cullface") == side]
                    require(tiles and tiles[0] == assignment["casing"] and marker in tiles[1:],
                            f"{item} {side} must show the stock edge before its inlay")
                top = [resolve(piece, element["faces"]["up"]["texture"]) for element in piece["elements"]
                       if "up" in element["faces"]]
                require(top and top[0] != marker and marker in top, f"{item} missing rim or stamp on lid")
                art.check_vanilla([assignment["casing"]])
                if assignment["casing"].startswith("exile_"):
                    art.digest(assignment["casing"])
        require(seen.setdefault(group, marker) == marker, f"family mismatch in {name}")
        formed += 1
    require(len({art.digest(v) for v in seen.values()}) == len(seen), "two formed families share a face")
    require(fittings.keys() <= seen.keys(), "unassigned parts")
    print(f"{formed} formed layouts, {len(seen)} families, {len(fittings)} paired parts, "
          f"{len(frames) - formed} buildings")


def tool_art(art):
    """Check every named Tinkers layer, including loot variants outside the workshop kits."""
    models = art.assets["exile_tinkers"] / "models"
    checked = 0
    for path in (models / "item").rglob("*.json"):
        row = frame_stock.load(path)
        if row.get("loader") not in ("tconstruct:tool", "tconstruct:material"):
            continue
        name = "exile_tinkers:" + path.relative_to(models).with_suffix("").as_posix()
        tiles = used(art.model(name))
        require(tiles, f"{name} has no part textures")
        for tile in tiles:
            if tile.startswith("exile_"):
                art.digest(tile)
        checked += 1
    require(checked, "no Tinkers item models found")
    print(f"{checked} Tinkers item models with named layers")


def check(client=None):
    art = Assets(ROOT, client)
    tool_art(art)
    kit_art(art, frame_stock.load(ROOT / "tools/diegetics/processes.json"))
    frame_art(art, frame_stock.frames(), frame_stock.parts.FIT)


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--client", type=Path)
    args = parser.parse_args()
    if args.client:
        with ZipFile(args.client) as vanilla:
            check(vanilla)
    else:
        check()
