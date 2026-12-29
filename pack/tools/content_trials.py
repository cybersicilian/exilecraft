"""Compare external packwiz inputs on both sides, one omission at a time (#3751).

Offline only. Supply additional --cache MODS directories for missing pins. Optionally
--stage NAME --out NEW_DIRECTORY to copy the exact external inputs of one trial.
Use matching internal builds, configs, packs and a disposable world for game tests.
No writes to installed instances or saves. A clean report cannot certify saved data.
"""
from pathlib import Path
import argparse
import hashlib
import io
import json
import shutil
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
    return [v[0] for v in active.values()], sorted(optional)


def present(path, mods):
    data = json.loads(path.read_text())
    return all(holds(c, mods) for c in data.get("neoforge:conditions", []))


def check_sites():
    world = ROOT / "datapacks/exile-world/data"
    pool = ROOT / "datapacks/exile-progression/data/betterjungletemples/worldgen/template_pool/floor_2_room.json"
    wilderness = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
    all_ids = {"minecraft", "neoforge", "exile_wilderness", "yungsapi"} | {v[0] for v in TRIALS.values()}
    for absent in [set(), *[{v[0]} for v in TRIALS.values()], {v[0] for v in TRIALS.values()}]:
        mods = all_ids - absent
        require(present(pool, mods) == ("betterjungletemples" in mods), str(pool))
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
                require(present(path, mods) == (provider in mods), str(path))
                require(json.loads(path.read_text())["placement"]["frequency"] == 0, str(path))


def check_factory(jar):
    """Eight routes survive with Create alone. Verify their mechanics against the pinned reference."""
    import fnmatch
    root = ROOT / "datapacks/exile-progression/data"
    name = "create_ultimate_factory"
    rules = root / f"exile_core/exile/recipe_rules/progression/{name}.json"
    removed = json.loads(rules.read_text())["remove"]
    owned = {f.stem: json.loads(f.read_text()) for f in (root / name / "recipe").glob("*.json")}
    with ZipFile(jar) as z:
        prefix = f"data/{name}/recipe/"
        kept = {p[len(prefix):-5]: json.loads(z.read(p)) for p in z.namelist()
                if p.startswith(prefix) and p.endswith(".json") and not
                any(fnmatch.fnmatchcase(name + ":" + p[len(prefix):-5], rule) for rule in removed)}
        require(len(kept) == 8 and owned.keys() == kept.keys(), "unexpected factory recipe set")
        for rid, row in owned.items():
            conditions = row.pop("neoforge:conditions")
            require(conditions == [{"type": "neoforge:mod_loaded", "modid": "create"}], rid)
            require(row == kept[rid], f"factory ingredients or yields changed for {rid}")
        tag = f"{name}/tags/item/dead_corals.json"
        values = json.loads((root / tag).read_text())["values"]
        require(set(values) == set(json.loads(z.read("data/" + tag))["values"]), "dead coral inputs changed")


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--cache", type=Path, action="append", default=[])
    ap.add_argument("--inspect", type=Path, action="append", default=[], help="additional jar metadata only")
    ap.add_argument("--stage", choices=TRIALS)
    ap.add_argument("--out", type=Path)
    args = ap.parse_args()
    if bool(args.stage) != bool(args.out):
        ap.error("use --stage and --out together")
    pins = inputs(args.cache + [ROOT / "pack-run" / side / "mods" for side in SIDES])
    print(f"{len(pins)} verified pins")
    with ZipFile(pins["create"][0]) as create:
        tag = json.loads(create.read("data/c/tags/item/tools/wrench.json"))
        require("create:wrench" in tag["values"], "lost the ordinary wrench tag")
        require("assets/create/models/item/wrench.json" in create.namelist(), "lost the ordinary wrench model")
    check_sites()
    check_factory(pins["create-ultimate-factory"][0])
    extra = []
    for jar in args.inspect:
        with ZipFile(jar) as z:
            extra.extend(metadata(z, jar.name))
    results = {}
    for name in TRIALS:
        results[name] = {}
        for side in SIDES:
            paths, optional = compare(pins, side, name, extra)
            results[name][side] = paths
            action = "omit" if pins[name][1] in ("both", side) else "unchanged"
            print(f"{name} {side} ({action}): {len(paths)} kept, optional or incompatible declarations {optional}")
    if args.stage:
        args.out.mkdir(exist_ok=False)
        for side, paths in results[args.stage].items():
            dest = args.out / side / "mods"
            dest.mkdir(parents=True)
            for path in paths:
                shutil.copyfile(path, dest / path.name)
        (args.out / "trial.json").write_text(json.dumps(
            {"omitted": args.stage, "external_pins_only": True,
             "changed_sides": [s for s in SIDES if pins[args.stage][1] in ("both", s)],
             "sides": {s: [p.name for p in paths] for s, paths in results[args.stage].items()}}, indent=2) + "\n")


if __name__ == "__main__":
    main()
