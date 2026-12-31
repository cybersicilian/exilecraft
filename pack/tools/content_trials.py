"""Validate the fresh-world content cut on both sides (#3751).

Supply additional --cache MODS directories for missing pins. Supply --inspect JAR
for additional local provider metadata. This check never writes a pack or world.
"""
from pathlib import Path
import argparse
import hashlib
import io
import json
import sys
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/worldgen"))
from structure_spread import holds

# pin -> (provider id, retired vanilla set, replacement, guarded upstream set)
TRIALS = {
    "colorful-hearts": ("colorfulhearts", None, None, None),
    "gravelminer": ("gravelminer", None, None, None),
    "create-diamond-factory": ("create_diamond_factory", None, None, None),
    "create-ultimate-factory": ("create_ultimate_factory", None, None, None),
    "extended-wrenches": ("extendedwrenches", None, None, None),
    "create-track-map-unofficial-fork": ("createtrackmap", None, None, None),
    "yungs-better-jungle-temples": ("betterjungletemples", "jungle_temples",
                                    "overgrown_reliquary", "jungle_temples"),
    "yungs-better-mineshafts": ("bettermineshafts", "mineshafts", "old_workings", "mineshafts"),
    "yungs-better-ocean-monuments": ("betteroceanmonuments", "ocean_monuments",
                                     "drowned_resonator", "ocean_monument"),
    "dungeons-and-taverns-ancient-city-overhaul": ("mr_dungeons_andtavernsancientcityoverhaul",
                                                  "ancient_cities", "hushed_city", None),
}
SIDES = ("client", "server")


def require(condition, why):
    if not condition:
        raise ValueError(why)


def metadata(z, label):
    for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
        if name in z.namelist():
            data = tomllib.loads(z.read(name).decode("utf-8-sig"))
            yield label, {x["modId"] for x in data.get("mods", [])}, data.get("dependencies", {})
            break
    for name in z.namelist():
        if name.startswith("META-INF/jarjar/") and name.endswith(".jar"):
            with ZipFile(io.BytesIO(z.read(name))) as nested:
                yield from metadata(nested, label + "!" + name)


def inputs(caches):
    pins = {}
    for pin in sorted((ROOT / "pack/mods").glob("*.pw.toml")):
        spec = tomllib.loads(pin.read_text())
        filename, digest = spec["filename"], spec["download"]
        require(Path(filename).name == filename, filename)
        for cache in caches:
            path = cache / filename
            if path.is_file():
                with path.open("rb") as f:
                    if hashlib.file_digest(f, digest["hash-format"]).hexdigest() == digest["hash"]:
                        break
        else:
            raise ValueError(f"no verified copy of {filename} in --cache or pack-run")
        with ZipFile(path) as z:
            pins[pin.name.removesuffix(".pw.toml")] = (path, spec["side"], list(metadata(z, filename)))
    return pins


def compare(pins, side, omitted, extra=()):
    active = {k: v for k, v in pins.items() if v[1] in ("both", side)}
    require(side in SIDES and omitted in pins, f"{side} lacks pin {omitted}")
    target = TRIALS[omitted][0]
    _, scope, providers = pins[omitted]
    require(scope in ("both", *SIDES), f"unknown side {scope} for {omitted}")
    require(any(target in ids for _, ids, _ in providers), f"provider changed for {target}")
    # A client-only comparison pairs a reduced client with the original server.
    # Still check both for duplicate providers and broken hard dependencies.
    active.pop(omitted, None)
    require({"create", "create-railways-navigator", "dungeons-and-taverns"} <= active.keys(), "lost a base mod")
    optional = check_provider(active, side, target, extra)
    return [v[0] for v in active.values()], optional


def check_provider(active, side, target, extra):
    optional = set()
    for entries in [v[2] for v in active.values()] + [extra]:
        for source, ids, groups in entries:
            require(target not in ids, f"{source} also provides {target}")
            for deps in groups.values():
                for dep in deps:
                    if dep["modId"] != target or dep.get("side", "BOTH").lower() not in ("both", side):
                        continue
                    required = dep.get("type", "required").lower() == "required" and dep.get("mandatory", True)
                    require(not required, f"{source} requires {target} on {side}")
                    optional.add(source)
    return sorted(optional)


def present(path, mods):
    data = json.loads(path.read_text())
    return all(holds(c, mods) for c in data.get("neoforge:conditions", []))


def check_sites():
    world = ROOT / "datapacks/exile-world/data"
    wilderness = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
    all_ids = {"minecraft", "neoforge", "exile_wilderness", "yungsapi"} | {v[0] for v in TRIALS.values()}
    for absent in [set(), *[{v[0]} for v in TRIALS.values()], {v[0] for v in TRIALS.values()}]:
        mods = all_ids - absent
        for provider, vanilla, replacement, upstream in TRIALS.values():
            if not vanilla:
                continue
            original = world / f"minecraft/worldgen/structure_set/{vanilla}.json"
            successor = wilderness / f"worldgen/structure/{replacement}.json"
            require(present(original, mods) and json.loads(original.read_text())["placement"]["frequency"] == 0,
                    f"{vanilla} can return without {absent}")
            require(present(successor, mods), f"{successor} unavailable without {absent}")
            if upstream:
                path = world / provider / f"worldgen/structure_set/{upstream}.json"
                require(not path.exists(), f"retired structure set still present: {path}")


def check_factory():
    """Only the eight retained processes remain, backed by Create and the pack's coral tag."""
    root = ROOT / "datapacks/exile-progression/data"
    recipes = root / "exile/recipe/factory"
    expected = {"compacting_calcite", "compacting_deepslate", "crushing_brownmushroom",
                "crushing_redmushroom", "crushing_cryingobsidian", "crushing_deadcorals",
                "mixing_dripstone", "splashing_terracotta"}
    rows = {f.stem: json.loads(f.read_text()) for f in recipes.glob("*.json")}
    require(rows.keys() == expected, "unexpected Create process set")
    for name, row in rows.items():
        require(row["type"] == "create:" + name.split("_")[0], name)
        require(row["neoforge:conditions"] == [{"type": "neoforge:mod_loaded", "modid": "create"}], name)
    require(rows["crushing_deadcorals"]["ingredients"] == [{"tag": "exile:dead_corals"}], "coral tag")
    values = json.loads((root / "exile/tags/item/dead_corals.json").read_text())["values"]
    require(values and all(k.startswith("minecraft:dead_") for k in values), "empty or invalid coral tag")
    for name in ("create_diamond_factory", "create_ultimate_factory", "extendedwrenches"):
        require(not (root / name / "recipe").exists(), f"retired recipes for {name}")


def check_cut(pins, side, extra=()):
    require(side in SIDES, side)
    require(not set(TRIALS).intersection(pins), "a retired pin is still present")
    active = {k: v for k, v in pins.items() if v[1] in ("both", side)}
    require({"create", "create-railways-navigator", "dungeons-and-taverns"} <= active.keys(), "lost a base mod")
    for target, *_ in TRIALS.values():
        check_provider(active, side, target, extra)
    return len(active)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--cache", type=Path, action="append", default=[])
    ap.add_argument("--inspect", type=Path, action="append", default=[], help="additional jar metadata only")
    args = ap.parse_args()
    pins = inputs(args.cache + [ROOT / "pack-run" / side / "mods" for side in SIDES])
    extra = []
    for jar in args.inspect:
        with ZipFile(jar) as z:
            extra.extend(metadata(z, jar.name))
    for side in SIDES:
        print(f"{side} verified {check_cut(pins, side, extra)} pins")
    with ZipFile(pins["create"][0]) as create:
        tag = json.loads(create.read("data/c/tags/item/tools/wrench.json"))
        require("create:wrench" in tag["values"], "lost the ordinary wrench tag")
        require("assets/create/models/item/wrench.json" in create.namelist(), "lost the ordinary wrench model")
    check_sites()
    check_factory()


if __name__ == "__main__":
    main()
