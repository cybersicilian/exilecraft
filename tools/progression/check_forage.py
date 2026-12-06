#!/usr/bin/env python3
"""Check that wild food plants follow the local season (#2361).

    python3 tools/progression/check_forage.py [--index DIR] [--list]

Wild food plants are the kept rows (not hide, cut or merge) of the food and Let's Do ledgers (LEDGERS) that name a wild
plant block (WILD_ID: wild_*, *_bush, *_shrub, *_plant) and say it grows wild or is foraged (a "wild"/"forage" gate,
or a wild_* id), plus ALSO (wild bushes other ledgers carry). A plant follows the season when Serene Seasons'
fertility tags (sereneseasons:{spring,summer,autumn,winter,year_round}_crops) name it: Serene Seasons cancels a
tagged block's random tick out of its seasons (its MixinBlockStateBase), and Core's ModFertilityMixin reads the season
where the block stands. The tags come from Serene Seasons' jar (its defaults: through --index, else the jar in
$PACK_RUN/*/mods), every data pack (datapacks/*) and our mods' resources, with NeoForge's "remove" entries applied.
A #tag of another mod's jar is read only with --index; without it it covers nothing (a NOTE says so).

Exits 1 when a wild food plant has no season tag and is not in ASEASONAL (plants of places with no seasons). Warns,
without failing, when one is fertile in winter outside WINTER_OK (the rule: almost nothing fruits in winter,
docs/seasons.md), and when a Dynamic Trees fruit species has no fruiting season (trees/exile_core/species, read by
Core's SereneSeasonsSeasonProviderMixin). --list prints every wild food plant with its seasons.
"""
import csv, fnmatch, glob, json, os, re, sys, zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build
from repo_paths import PACK_RUN

LEDGERS = ("food.csv", "letsdo.csv", "nature.csv")
SEASONS = ("spring", "summer", "autumn", "winter")
WILD_GATE = re.compile(r"\bwild\b|\bforag", re.I)
WILD_ID = re.compile(r"^wild_|_bush\b|bush$|_shrub$|_plant$|_colony$")
NOT_BLOCK = re.compile(r"_seeds?$")
DROPPED = {"hide", "cut", "merge"}

# Wild fruiting bushes the food ledger doesn't carry as blocks.
ALSO = ("minecraft:sweet_berry_bush", "autumnity:foul_berry_bush", "autumnity:tall_foul_berry_bush")

# Wild food plants of places with no seasons: Serene Seasons only turns the Overworld's year.
ASEASONAL = {
    "garnished:sepia_fungus_colony": "the Nether",
    "minersdelight:wild_cave_carrots": "caves, below Serene Seasons' underground fertility level",
}
# Rows the id rule catches that are not wild food plants.
NOT_PLANTS = {"bloomingnature:wild_sunflower": "a flower", "bloomingnature:wild_vines": "a vine",
              "bloomingnature:dry_bush": "dead scrub", "bloomingnature:dry_bush_tall": "dead scrub",
              "kaleidoscope_cookery:wild_mushroom_rabbit_soup": "a dish"}
# Wild food plants that may fruit in winter (year-round mushrooms).
WINTER_OK = {"farmersdelight:brown_mushroom_colony", "farmersdelight:red_mushroom_colony"}

TAG_DIRS = [os.path.join(build.ROOT, "datapacks/*/data/sereneseasons/tags/block"),
            os.path.join(build.ROOT, "mods/*/src/main/resources/data/sereneseasons/tags/block")]
SPECIES = os.path.join(build.ROOT, "mods/exile-core/src/main/resources/trees/exile_core/species")


def wild_plants():
    """id -> where it came from, for every wild food plant the ledgers name."""
    out = {i: "ALSO" for i in ALSO}
    for name in LEDGERS:
        for r in csv.DictReader(open(os.path.join(build.ROOT, "docs/progression/ledger", name), encoding="utf-8")):
            i = r["item"]
            if r["change"] in DROPPED or ":" not in i or i in NOT_PLANTS or "potted" in i:
                continue
            path = i.split(":", 1)[1]
            if WILD_ID.search(path.replace("*", "")) and not NOT_BLOCK.search(path) and (WILD_GATE.search(r["gate"]) or path.startswith("wild_")):
                out[i] = name
    return out


def entries(obj, key):
    return [v if isinstance(v, str) else v.get("id", "") for v in obj.get(key, [])]


def jar_defaults(idx):
    """Serene Seasons' own tag files, as {season: (values, removes)}."""
    if idx:
        return {s: (sorted(idx["tags"].get(f"sereneseasons:block/{s}_crops", ())), []) for s in SEASONS + ("year_round",)}
    jars = sorted(glob.glob(os.path.join(PACK_RUN, "*/mods/SereneSeasons-*.jar")))
    if not jars:
        print("NOTE no Serene Seasons jar under PACK_RUN and no --index: its default tags are not read")
        return {}
    out = {}
    with zipfile.ZipFile(jars[0]) as z:
        for s in SEASONS + ("year_round",):
            obj = json.loads(z.read(f"data/sereneseasons/tags/block/{s}_crops.json"))
            out[s] = (entries(obj, "values"), entries(obj, "remove"))
    return out


def season_tags(idx):
    """{season: set of block ids (and #tags) fertile then}, every source merged, removals applied."""
    raw = {s: ([], []) for s in SEASONS + ("year_round",)}
    for s, (vals, rem) in jar_defaults(idx).items():
        raw[s][0].extend(vals); raw[s][1].extend(rem)
    for pattern in TAG_DIRS:
        for d in glob.glob(pattern):
            for s in raw:
                p = os.path.join(d, f"{s}_crops.json")
                if os.path.exists(p):
                    obj = json.load(open(p, encoding="utf-8"))
                    raw[s][0].extend(entries(obj, "values")); raw[s][1].extend(entries(obj, "remove"))
    flat = {s: set(v) - set(r) for s, (v, r) in raw.items()}
    for s in SEASONS:   # Serene Seasons' own season tags each hold #sereneseasons:year_round_crops
        flat[s] |= flat["year_round"]
    return flat


def resolve(tagged, idx, notes):
    """Block ids in the tag, other mods' #tags expanded through the index (without one they count for nothing)."""
    ids = set()
    for v in tagged:
        if not v.startswith("#"):
            ids.add(v)
        elif not v.startswith("#sereneseasons:"):
            ns, path = v[1:].split(":", 1)
            if idx:
                ids |= set(idx["tags"].get(f"{ns}:block/{path}", ()))
            else:
                notes.add(f"{v} is read only with --index")
    return ids


def fertile(i, ids):
    return i in ids or ("*" in i and any(fnmatch.fnmatch(t, i) for t in ids))


def main(argv):
    idx = build.load_index(argv[argv.index("--index") + 1]) if "--index" in argv else None
    tags, notes = season_tags(idx), set()
    resolved = {s: resolve(tags[s], idx, notes) for s in SEASONS}
    plants = wild_plants()
    errs, warns = [], []
    for i, src in sorted(plants.items()):
        seasons = [s for s in SEASONS if fertile(i, resolved[s])]
        if "--list" in argv:
            print(f"  {i:48} {','.join(seasons) or '-':28} {src}")
        if not seasons and i not in ASEASONAL:
            errs.append(f"{i} ({src}): no season tag (sereneseasons:<season>_crops) and not in ASEASONAL")
        if "winter" in seasons and i not in WINTER_OK:
            warns.append(f"{i}: fertile in winter (not in WINTER_OK)")
    for p in sorted(glob.glob(os.path.join(SPECIES, "*.json"))):
        d = json.load(open(p, encoding="utf-8"))
        if d.get("fruits") and "fruiting" not in d.get("seasonal_offsets", {}):
            warns.append(f"trees/exile_core/species/{os.path.basename(p)}: bears fruit with no seasonal_offsets.fruiting")
    for n in sorted(notes):
        print("NOTE", n)
    for w in warns:
        print("WARN", w)
    for e in errs:
        print("ERROR", e)
    print(f"{len(plants)} wild food plants; {len(errs)} without a season; {len(warns)} warnings")
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
