"""Read registry names and block properties from copies only. Never open a world for play."""
from collections import Counter, defaultdict
from hashlib import file_digest
import json
from pathlib import Path
import sys


def digest(path):
    with path.open("rb") as stream:
        return file_digest(stream, "sha256").digest()


def fixtures(repo, world):
    sys.path.insert(0, str(repo / "tools/perf"))
    from wall_lanterns import chunks, read_nbt

    counts = Counter()
    states = defaultdict(set)
    items = set()
    recipes = set()
    fluids = Counter()

    def collect_stacks(data, field=None):
        if isinstance(data, dict):
            if isinstance(data.get("id"), str) and ("count" in data or "Count" in data):
                # Soft fluid tanks also use id and count. Keep the evidence separate.
                if field == "fluid":
                    fluids[data["id"]] += 1
                else:
                    items.add(data["id"])
            for key, value in data.items():
                collect_stacks(value, key)
        elif isinstance(data, list):
            for value in data:
                collect_stacks(value, field)

    def add(palette):
        for entry in palette:
            if "Name" in entry:
                states[entry["Name"]].add(tuple(sorted(entry.get("Properties", {}).items())))

    def player(data):
        collect_stacks(data)
        book = data.get("recipeBook", {})
        for key in ("recipes", "toBeDisplayed"):
            recipes.update(book.get(key, []))

    def read_copy(path):
        before = digest(path)
        data = read_nbt(path.read_bytes())
        if before != digest(path):
            raise ValueError("file changed during the scan")
        return data

    if (world / "level.dat").is_file():
        player(read_copy(world / "level.dat").get("Data", {}).get("Player", {}))
    for path in sorted((world / "playerdata").glob("*.dat")):
        player(read_copy(path))
        counts["player_files"] += 1
    for path in sorted([*world.rglob("region/*.mca"), *world.rglob("entities/*.mca")]):
        entities = path.parent.name == "entities"
        before = digest(path)
        with path.open("rb") as stream:
            slots = stream.read(4096)
        if slots and path.stat().st_size < 8192:
            raise ValueError(f"truncated region header in {path.name}")
        if not slots:
            counts["empty_files"] += 1
        expected = sum(slots[i:i + 4] != bytes(4) for i in range(0, len(slots), 4))
        read = 0
        for raw in chunks(path):
            root = read_nbt(raw)
            if entities:
                collect_stacks(root.get("Entities", []))
            else:
                for section in root.get("sections", []):
                    add(section.get("block_states", {}).get("palette", []))
                collect_stacks(root.get("block_entities", []))
            read += 1
        if read != expected:
            raise ValueError(f"{expected - read} unreadable or unsupported chunks in {path.name}")
        if before != digest(path):
            raise ValueError("region changed during the scan")
        counts["entity_regions" if entities else "regions"] += int(bool(slots))
        counts["entity_chunks" if entities else "chunks"] += read
    if not counts["chunks"]:
        raise ValueError("supply an existing disposable world copy with chunks")
    print("world", dict(counts), "block IDs", len(states), "state rows", sum(map(len, states.values())),
          "item IDs", len(items))
    world_blocks = set(states)
    world_items = items.copy()
    print("recipe book IDs", len(recipes))
    for path in sorted((repo / "mods").glob("*/src/main/resources/data/*/structure/**/*.nbt")):
        root = read_nbt(path.read_bytes())
        for palette in root.get("palettes", [root.get("palette", [])]):
            add(palette)
        collect_stacks(root.get("blocks", []))
        collect_stacks(root.get("entities", []))
        counts["structures"] += 1
    print("with templates", dict(counts), "block IDs", len(states), "state rows", sum(map(len, states.values())),
          "item IDs", len(items))
    print("fluid IDs", len(fluids), "records", fluids.total())
    return states, items, recipes, world_blocks, world_items


def main(repo, world, catalog):
    states, items, recipes, world_blocks, world_items = fixtures(repo, world)
    all_blocks, all_items, all_recipes = set(), set(), set()
    for scope in ("release", "source", "extra"):
        source = catalog / scope
        paths = set((source / "paths").read_text().splitlines())
        blocks = {key for key in states if key.replace(":", ":blockstates/", 1) + ".json" in paths}
        stacks = {key for key in items if key.replace(":", ":models/item/", 1) + ".json" in paths}
        book = recipes.intersection((source / "recipe-ids").read_text().splitlines())
        all_blocks.update(blocks)
        all_items.update(stacks)
        all_recipes.update(book)
        print(scope, "world block paths", len(world_blocks & blocks), "item paths", len(world_items & stacks),
              "recipe paths", len(book))
        covered = set()
        selectors = 0
        # Include partial selectors when every named property matches. Multipart-only
        # models are covered by filename checks and require a live client for resolution.
        for file in ("furniture.tsv", "variants.tsv"):
            with (source / file).open() as stream:
                for line in stream:
                    key, payload = line.split("\t", 1)
                    if key not in states:
                        continue
                    for row in json.loads(payload)["variants"]:
                        pairs = [token.split("=", 1) for token in row.split(",") if token]
                        if any(len(pair) != 2 for pair in pairs):
                            continue
                        requirements = set(map(tuple, pairs))
                        if any(requirements.issubset(candidate) for candidate in states[key]):
                            covered.add(key)
                            selectors += 1
        print(scope, "saved block paths", len(blocks), "item paths", len(stacks), "block IDs with matched selectors",
              len(covered), "matched selectors", selectors)
    print("unmatched paths across all scopes", "blocks", len(states.keys() - all_blocks),
          "items", len(items - all_items), "recipes", len(recipes - all_recipes))


if __name__ == "__main__":
    main(*map(Path, sys.argv[1:]))
