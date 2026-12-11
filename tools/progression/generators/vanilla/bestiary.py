#!/usr/bin/env python3
"""Bestiary pages for every vanilla living entity that spawns in survival (#362, docs/progression/vanilla-rework.md 5).

    python3 tools/progression/generators/vanilla/bestiary.py           write the pages and lang lines
    python3 tools/progression/generators/vanilla/bestiary.py --check   report staleness, write nothing
    python3 tools/progression/generators/vanilla/bestiary.py --read [JAR]   refresh spawns.json from vanilla's jar

Sources:
- bestiary.json (next to this file): kind, lore, behaviour, extra habitat, weaknesses, resistances, level (when
  not act x 10) and drops (a loot table other than the mob's own, such as Drop the Meat's) per mob. "from" borrows
  another mob's spawn biomes (a mule lives where horses and donkeys do);
  "job": "proposed" marks a pack job that no doc gives yet, for a human to confirm.
- docs/progression/ledger/vanilla.csv: the act (the mob and boss rows).
- spawns.json: what --read took from the vanilla 1.21.1 jar: each mob's biomes (data/minecraft/worldgen/biome/*.json
  spawners), the structures whose spawn_overrides add it, the biome tags used to shorten lists, and which loot tables
  have pools. Vanilla is fixed at 1.21.1, so the cache only changes when the reader does.
- The pack's own loot overrides (datapacks/exile-progression/data/minecraft/loot_table/entities) win over vanilla's.

Habitat: a mob in at least 80% of overworld biomes lives in minecraft:overworld; all Nether or End biomes collapse to
that dimension; a whole #minecraft:is_* family becomes its tag. A page lists drops only when its loot table has a pool
(the Wither's star and the dragon's egg come from code, not the table).
"""
import csv, glob, json, os, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.abspath(os.path.join(HERE, "../..")))
from bestiary_pages import ROOT, Species, Table, cli  # noqa: E402

TABLE = os.path.join(HERE, "bestiary.json")
SPAWNS = os.path.join(HERE, "spawns.json")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/vanilla.csv")
BOSSES = os.path.join(ROOT, "docs/progression/ledger/bosses.csv")
PACK_LOOT = os.path.join(ROOT, "datapacks/exile-progression/data/minecraft/loot_table/entities")
JARS = ["neoformruntime/artifacts/minecraft_1.21.1_client.jar", "fabric-loom/1.21.1/minecraft-extracted_server.jar",
        "modules-2/files-2.1/net.minecraft/client/1.21.1/*/*client-extra*.jar", "**/*1.21.1*client-extra*.jar"]
DIMENSIONS = {"is_overworld": "minecraft:overworld", "is_nether": "minecraft:the_nether", "is_end": "minecraft:the_end"}
WHOLE_OVERWORLD = 0.8


def find_jar() -> str:
    caches = os.path.expanduser("~/.gradle/caches")
    for pattern in JARS:
        for jar in sorted(glob.glob(os.path.join(caches, pattern), recursive=True)):
            if "data/minecraft/worldgen/biome/plains.json" in zipfile.ZipFile(jar).namelist():
                return jar
    sys.exit("vanilla bestiary: no Minecraft 1.21.1 jar with data/ under ~/.gradle/caches; pass one to --read")


def read_jar(jar: str) -> dict:
    z = zipfile.ZipFile(jar)
    names = sorted(z.namelist())

    def files(prefix):
        return [(n[len(prefix):-5], json.loads(z.read(n))) for n in names
                if n.startswith(prefix) and n.endswith(".json") and "/" not in n[len(prefix):]]

    biomes, structures = {}, {}
    for biome, data in files("data/minecraft/worldgen/biome/"):
        for spawns in data["spawners"].values():
            for s in spawns:
                biomes.setdefault(s["type"], set()).add(f"minecraft:{biome}")
    for structure, data in files("data/minecraft/worldgen/structure/"):
        for override in data.get("spawn_overrides", {}).values():
            for s in override.get("spawns", []):
                structures.setdefault(s["type"], []).append(f"minecraft:{structure}")
    tags = {}
    for tag, data in files("data/minecraft/tags/worldgen/biome/"):
        if tag.startswith("is_"):
            tags[tag] = data["values"]
    loot = sorted(f"minecraft:{p}" for p, data in files("data/minecraft/loot_table/entities/") if data.get("pools"))
    return {"jar": os.path.basename(jar), "biome_tags": tags, "loot": loot,
            "biomes": {m: sorted(b) for m, b in sorted(biomes.items())},
            "structures": {m: sorted(set(s)) for m, s in sorted(structures.items())}}


def expand(tag: str, tags: dict) -> set[str]:
    out = set()
    for v in tags[tag]:
        out |= expand(v.split(":", 1)[1], tags) if v.startswith("#") else {v}
    return out


def group(biomes: set[str], tags: dict) -> list[str]:
    """Dimensions first, then whole biome families as tags, then the biomes left over."""
    left, out = set(biomes), []
    for tag, dim in DIMENSIONS.items():
        members = expand(tag, tags)
        share = len(biomes & members) / len(members)
        if share >= (WHOLE_OVERWORLD if tag == "is_overworld" else 1.0):
            out.append(dim)
            left -= members
    families = sorted((t for t in tags if t not in DIMENSIONS), key=lambda t: (-len(expand(t, tags)), t))
    for tag in families:
        members = expand(tag, tags)
        if members <= biomes and members & left:
            out.append(f"#minecraft:{tag}")
            left -= members
    return out + sorted(left)


def has_loot(spawns: dict):
    def check(entity: str) -> bool:
        override = os.path.join(PACK_LOOT, entity.split(":", 1)[1] + ".json")
        if os.path.exists(override):
            with open(override, encoding="utf-8") as f:
                return bool(json.load(f).get("pools"))
        return entity in spawns["loot"]
    return check


def ledger_acts() -> dict[str, tuple[int, str]]:
    """Vanilla's mob and boss rows: the vanilla ledger's, and the bosses ledger's minecraft: rows (the Warden, the
    Wither and the Ender Dragon moved there with the boss ladder)."""
    out = {}
    for path in (LEDGER, BOSSES):
        with open(path, encoding="utf-8") as f:
            out |= {r["item"][len("mob:"):]: (int(r["act"]), r["kind"]) for r in csv.DictReader(f)
                    if r["kind"] in ("mob", "boss") and r["item"].startswith("mob:minecraft:")}
    return out


def load(path: str) -> dict:
    if not os.path.exists(path):
        sys.exit(f"vanilla bestiary: {os.path.relpath(path, ROOT)} is missing (run with --read for spawns.json)")
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def table() -> Table:
    rows, spawns, acts = load(TABLE), load(SPAWNS), ledger_acts()
    species, errors = [], []
    for mob, row in rows.items():
        if mob.startswith("_"):
            continue
        if mob not in acts:
            errors.append(f"{mob}: no mob or boss row in the vanilla ledger")
            continue
        act, ledger_kind = acts[mob]
        if (ledger_kind == "boss") != (row["kind"] == "boss"):
            errors.append(f"{mob}: the ledger says {ledger_kind}, the table says {row['kind']}")
        biomes = set(spawns["biomes"].get(mob, []))
        for other in row.get("from", []):
            biomes |= set(spawns["biomes"].get(other, []))
        habitat = group(biomes, spawns["biome_tags"]) + spawns["structures"].get(mob, []) + row.get("habitat", [])
        species.append(Species(mob, row["kind"], act, tuple(dict.fromkeys(habitat)), row["lore"], row["behaviour"],
                               tuple(row.get("weaknesses", [])), tuple(row.get("resistances", [])), row.get("level"),
                               row.get("drops")))
    if errors:
        sys.exit("vanilla bestiary: " + "; ".join(errors))
    return Table(species, has_loot(spawns), frozenset({"minecraft"}), "vanilla bestiary")


def proposed() -> list[str]:
    return [m for m, row in load(TABLE).items() if not m.startswith("_") and row.get("job") == "proposed"]


if __name__ == "__main__":
    if "--read" in sys.argv[1:]:
        rest = [a for a in sys.argv[1:] if a != "--read"]
        data = read_jar(rest[0] if rest else find_jar())
        with open(SPAWNS, "w", encoding="utf-8") as out:
            json.dump(data, out, indent=1)
            out.write("\n")
        print(f"vanilla bestiary: spawns.json from {data['jar']}: {len(data['biomes'])} mobs in biomes, "
              f"{len(data['structures'])} in structures, {len(data['loot'])} loot tables with pools")
    else:
        cli(table)
