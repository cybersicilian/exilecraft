#!/usr/bin/env python3
"""Give other mods' structures a sound spread over the finite worlds (the discs).

    python3 tools/worldgen/structure_spread.py [--mods DIR] [--check]

Every world is a finite disc: the overworld's land 10,000 blocks round (0, 0) with the Boundary Seas beyond, each other dimension a disc
of its own (DISCS below). Mods tuned their minecraft:random_spread spacing for endless worlds, so a sparse set can get
one copy or none in the area it may stand in. This reads every structure_set the pack ships (the jars in --mods,
default pack-run/server/mods of the main checkout, with Minecraft's and NeoForge's own data), with the repo's files
over them at the same data path (datapacks/*/data, mods/*/src/*/resources/data), and for each set:

  1. resolves its structures' biomes (tags, nested tags, optional entries) and from them its dimension;
  2. works out the annulus it may stand in. In the overworld that comes from the rings (rings/overworld.json: a ring
     allows its own biomes and every inner ring's; oceans, rivers, beaches and caves pass everywhere; unlisted biomes
     from ring unlisted_from), the minimum rings (rings/structures.json) and the Foundry clearing. Elsewhere it is the
     whole disc (the End from 1,024 out, past the main island);
  3. expects area / (spacing * 16)^2 * frequency placement attempts there. The overworld is the map of a sphere
     (docs/globe.md, "Generated on the sphere"): its area is counted on the ball for every set that stands evenly on
     it (steps 4 and 5), as LandmarkPlacement and GlobeSpreadPlacement place them;
  4. turns a set expecting fewer than MIN_ATTEMPTS into exile_wilderness:landmark with spread "even": count copies
     spread evenly by area over the annulus (by ball area, "globe" set, in the overworld), each steered toward the
     set's own biomes;
  5. thins every other overworld set on a spacing grid on the ball, so it stands as thick per area of ball from the
     Wake to the Outlands: a minecraft:random_spread set becomes exile_wilderness:globe_spread (#1617), which keeps
     each candidate with probability k = sin(r/R)/(r/R); a set on a mod's own placement type (Moogs'
     advanced_random_spread and the like), or one whose override another generator writes, is listed in the
     structure_set tag #exile_wilderness:thinned_on_the_ball instead (#1628), whose placements Exile Wilderness keeps
     with the same k (world/globe/GlobeThinned), the placement itself untouched. The report's "unthinned" lists every
     overworld set on a spacing grid left on the map's density; --check fails while there is one.
  6. switches off the sets in SWITCHED_OFF (vanilla and Terralith villages, #2698, and other sets whose houses hold
     villagers, #2743: the generated settlements stand instead): each written as its own random spread at frequency
     0, so it stays valid and places nothing.

Skipped and listed in the report: strongholds (being removed), other concentric_rings sets, switched-off sets (no
biomes, frequency 0), our exile_* sets, Twilight Forest's, sets spanning two dimensions or in one with no disc, and
sets whose repo override another generator under tools/ writes.

A converted set goes to datapacks/exile-world/data/NS/worldgen/structure_set/PATH.json, or into the repo's own
override of it when there is one, so each file has one owner. Every written file keeps what it replaced under
"_original": a rerun starts from the mod's placement again, and a hand-made override is put back as it was when its set
no longer needs converting. The report, structure_spread.json beside this script, lists every set with its dimension,
placement, spacing, annulus, expected attempts, decision and reason.

--check writes nothing and exits 1 when a written file or the report differs from what a run would write now. With no
jars at --mods it says so and exits 0, like the CI steps that need pack-run. Rerun after adding or updating a
structure mod, or after changing the rings.
"""
import argparse, collections, glob, io, json, math, os, random, re, subprocess, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
WILD = os.path.join(ROOT, "mods", "exile-wilderness", "src", "main", "resources", "data", "exile_wilderness")
RINGS = os.path.join(WILD, "rings", "overworld.json")
RING_FLOORS = os.path.join(WILD, "rings", "structures.json")
OUT = os.path.join(ROOT, "datapacks", "exile-world", "data")
REPORT = os.path.join(HERE, "structure_spread.json")
MARK = "tools/worldgen/structure_spread.py"

# ---------------------------------------------------------------- thresholds (docs/worldgen.md "The world in rings")
MIN_ATTEMPTS = 8.0      # a set expecting fewer placement attempts in its area becomes a landmark set
MIN_COUNT, MAX_COUNT = 2, 8
SPACING_SHARE = 0.6     # min_spacing as a share of the even spread's own spacing, sqrt(area / count)
STEER_MAX = 320         # blocks a copy may move toward its biomes at most: the search costs (radius / 16)^2 samples
EDGE_MARGIN = 128       # blocks kept between a copy and the disc's edge: a structure's reach past its start
DENSE_ATTEMPTS = 2000   # sets expecting this many attempts or more are listed as worth thinning later
# Ian, 2026-12-10: "There are too many structures." Every other mod's overworld set thinned on the ball stands at
# about half its density: a globe_spread set's spacing and separation grow by SPARSER (1.4^2, about 2x the area per
# copy), and a tagged set keeps half its candidates (GlobeThinned.SHARE, the Java side). Ours, landmarks and settlements
# are untouched.
SPARSER = 1.4
DEFAULT_STEER_Y = 64
GOLDEN = math.pi * (3 - math.sqrt(5))
LANDMARK = "exile_wilderness:landmark"
GLOBE_SPREAD = "exile_wilderness:globe_spread"
THINNED_TAG = "exile_wilderness:thinned_on_the_ball"  # GlobeThinned.TAG: sets on other placement types, kept with k
TAG_FILE = os.path.join(WILD, "tags", "worldgen", "structure_set", "thinned_on_the_ball.json")
OVERWORLD = "minecraft:overworld"
# dimension -> clear centre: no structure starts within this radius
CLEAR = {
    "minecraft:overworld": 724,         # the Foundry clearing, 32 chunks on either axis (FoundryClearing.RADIUS)
    "minecraft:the_nether": 48,         # the Nether landing, 3 chunks (FoundryClearing.LANDING_RADIUS)
    "undergarden:undergarden": 0,
    "minecraft:the_end": 1024,          # the main island
    "aether:the_aether": 0,
    "deeperdarker:otherside": 0,
}


def discs():
    """dimension -> (disc radius, clear centre): the overworld's disc times each dimension's scale (rings/dimensions.json,
    the rules DimensionBorders applies in game). The overworld's disc is the sphere's map out to the south pole (pi x
    boundary_sea's sphere_radius, rounded: 10,019, so the Nether's is 1,252), else world_border (#2258)."""
    rings = json.load(open(RINGS))
    r = (rings.get("boundary_sea") or {}).get("sphere_radius")
    radius = round(math.pi * r) if r else rings["world_border"]
    rules = json.load(open(os.path.join(WILD, "rings", "dimensions.json")))
    out = {}
    for dim, clear in CLEAR.items():
        rule = rules["dimensions"].get(dim, rules["default"])
        out[dim] = (int(round(radius * rule.get("scale", 1.0))), clear)
    return out


DISCS = discs()


def spheres():
    """dimension -> the radius of the sphere its map stands for (0: flat). The overworld's is boundary_sea's
    sphere_radius, read as BoundarySea does: the pole rounded to a whole block, over pi."""
    sea = json.load(open(RINGS)).get("boundary_sea") or {}
    r = sea.get("sphere_radius")
    return {OVERWORLD: round(math.pi * r) / math.pi} if r else {}


SPHERES = spheres()
OWN_PLACEMENT = {"twilightforest:twilight_forest"}  # places its own progression
PASSING = ["#minecraft:is_ocean", "#minecraft:is_deep_ocean", "#minecraft:is_river", "#minecraft:is_beach",
           "#c:is_cave", "#c:is_underground", "#exile_wilderness:rings_pass"]  # RingBiomeSource.classify: these cross every ring
DIM_TAGS = {"minecraft:overworld": ["#minecraft:is_overworld", "#c:is_overworld"],
            "minecraft:the_nether": ["#minecraft:is_nether", "#c:is_nether"],
            "minecraft:the_end": ["#minecraft:is_end", "#c:is_end"]}
KINDS = ("worldgen/structure_set", "worldgen/structure", "worldgen/biome", "tags/worldgen/biome", "dimension",
         "dimension_type")
DATA_RE = re.compile(r"^data/([^/]+)/(%s)/(.+)\.json$" % "|".join(re.escape(k) for k in KINDS))
KEPT_FIELDS = ("frequency_reduction_method", "frequency", "exclusion_zone", "locate_offset")
REMOVED_SETS = {"minecraft:strongholds", "betterstrongholds:stronghold"}  # an exclusion zone against these is dropped
# set -> why nothing of it generates: written as its own random spread at frequency 0, so it stays valid (#2698)
SETTLED = "the generated settlements (exile_command:settlement_*) stand instead (#131, #2698)"
STRAY = "its houses hold vanilla villagers, each of whom would found a stray Commons town; towns are the settlements (#2743)"
DELVED = "its fight (waves, a key each, a vault) is the delves' rising, folded in (Ian, 2026-12-10; docs/emergent-dungeons.md)"
LOVERS = ("a real-world legend's names on a plain spruce sign, and a lone grave the wayside's cold camps already make "
          "in our own look (Ian, 2026-12-11; docs/worldgen.md, \"Other mods' structures\")")
WAYWORKS = "a dwelling, farm, well or camp: Wayworks towns and homesteads are the pack's buildings (Ian, 2026-12-13; #3488)"
REBUILT = "rebuilt as an Exile Wilderness landmark (#157; docs/worldgen.md, \"Vanilla structures, rebuilt\")"
SWITCHED_OFF = {"minecraft:villages": SETTLED, "terralith:rare_village": SETTLED,
                "minecraft:jungle_temples": REBUILT, "betterjungletemples:jungle_temples": REBUILT,
                "minecraft:shipwrecks": REBUILT, "minecraft:ocean_ruins": REBUILT,
                "minecraft:buried_treasures": REBUILT, "minecraft:trail_ruins": REBUILT,
                "minecraft:mineshafts": REBUILT, "bettermineshafts:mineshafts": REBUILT,
                "minecraft:ocean_monuments": REBUILT, "betteroceanmonuments:ocean_monument": REBUILT,
                "minecraft:ancient_cities": REBUILT, "minecraft:end_cities": REBUILT,
                "additionalstructures:villager_structures": STRAY, "explorify:dark_forest_settlements": STRAY,
                "minecraft:trial_chambers": DELVED, "butterflies:liangshanbo_grave": LOVERS}
SWITCHED_OFF["additionalstructures:wells"] = WAYWORKS
SWITCHED_OFF["additionalstructures:statues"] = WAYWORKS
SWITCHED_OFF["bloomingnature:cottage"] = WAYWORKS
SWITCHED_OFF["bloomingnature:little_house"] = WAYWORKS
SWITCHED_OFF["explorify:farmsteads"] = WAYWORKS
SWITCHED_OFF["explorify:taverns"] = WAYWORKS
SWITCHED_OFF["explorify:campsites"] = WAYWORKS
SWITCHED_OFF["meadow:logging_camp"] = WAYWORKS
SWITCHED_OFF["mvs:azelea_house"] = WAYWORKS
SWITCHED_OFF["mvs:deepslate_house"] = WAYWORKS
SWITCHED_OFF["mvs:desert_house"] = WAYWORKS
SWITCHED_OFF["mvs:diorite_and_deepslate_house"] = WAYWORKS
SWITCHED_OFF["mvs:fox_hut"] = WAYWORKS
SWITCHED_OFF["mvs:house"] = WAYWORKS
SWITCHED_OFF["mvs:lil_house"] = WAYWORKS
SWITCHED_OFF["mvs:mud_brick_house_1"] = WAYWORKS
SWITCHED_OFF["mvs:out_house"] = WAYWORKS
SWITCHED_OFF["mvs:small_swamp_house"] = WAYWORKS
SWITCHED_OFF["mvs:tall_house"] = WAYWORKS
SWITCHED_OFF["mvs:windmill"] = WAYWORKS
SWITCHED_OFF["mvs:wooden_wheat_farm"] = WAYWORKS
SWITCHED_OFF["mvs:other_wells"] = WAYWORKS
SWITCHED_OFF["mvs:rare_well"] = WAYWORKS
SWITCHED_OFF["mvs:small_tower_well"] = WAYWORKS
SWITCHED_OFF["mvs:villager_statue"] = WAYWORKS
SWITCHED_OFF["mvs:campsite"] = WAYWORKS
SWITCHED_OFF["mvs:horse_campsite"] = WAYWORKS
SWITCHED_OFF["mvs:fire_camp"] = WAYWORKS
SWITCHED_OFF["mvs:small_campfire_lantern"] = WAYWORKS
SWITCHED_OFF["nova_structures:villages_birch"] = WAYWORKS
SWITCHED_OFF["nova_structures:villages_jungle"] = WAYWORKS
SWITCHED_OFF["nova_structures:villages_swamp"] = WAYWORKS
SWITCHED_OFF["nova_structures:taverns"] = WAYWORKS
SWITCHED_OFF["nova_structures:wells"] = WAYWORKS
SPREAD_FIELDS = {"type", "salt", "spacing", "separation", "spread_type", "config", "min_distance_from_world_origin",
                 *KEPT_FIELDS}


# ---------------------------------------------------------------- reading data the way the game does
def lenient(raw):
    """JSON as Minecraft's lenient reader takes it: comments and trailing commas allowed."""
    try:
        return json.loads(raw)
    except ValueError:
        text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", raw, flags=re.S)
        return json.loads(re.sub(r",(\s*[}\]])", r"\1", text))


def holds(cond, mods):
    """A NeoForge load condition; config and tag conditions are taken to hold."""
    t = cond.get("type", "") if isinstance(cond, dict) else ""
    if t == "neoforge:mod_loaded":
        return cond.get("modid") in mods
    if t == "neoforge:not":
        return not holds(cond.get("value", {}), mods)
    if t == "neoforge:and":
        return all(holds(c, mods) for c in cond.get("values", []))
    if t == "neoforge:or":
        return any(holds(c, mods) for c in cond.get("values", []))
    return t != "neoforge:false"


def rl(rid):
    """A resource id with its namespace: Minecraft reads "warped_forest" as minecraft:warped_forest."""
    return rid if ":" in rid else "minecraft:" + rid


def ours(obj):
    return isinstance(obj, dict) and str(obj.get("_comment", "")).startswith(MARK)


def restore(obj):
    """A hand-made override this script took over, as it was before."""
    orig = obj["_original"]
    out = {"_comment": orig["comment"]} if "comment" in orig else {}
    out.update((k, v) for k, v in obj.items() if k not in ("_comment", "_original", "placement"))
    out["placement"] = orig["placement"]
    return out


Entry = collections.namedtuple("Entry", "rank source obj")


class Pack:
    """Minecraft's, NeoForge's and the jars' data, then the repo's over it (mods' sources, then the data packs)."""

    def __init__(self, mods_dir, vanilla, neoforge):
        self.files = {k: collections.defaultdict(list) for k in KINDS}
        self.jar_mods = {}
        self.conflicts = {}
        repo_mods = {m for f in glob.glob(os.path.join(ROOT, "mods", "*", "gradle.properties"))
                     for m in re.findall(r"^mod_id\s*=\s*(\S+)", open(f).read(), re.M)}
        self.repo_mods = repo_mods
        self.mods = {"minecraft", "neoforge", "c"} | repo_mods
        for rank, jar in ((0, vanilla), (1, neoforge)):
            if jar:
                self.read_zip(zipfile.ZipFile(jar), "jar:" + os.path.basename(jar), lambda ns, r=rank: r)
        for jar in sorted(glob.glob(os.path.join(mods_dir, "*.jar"))):
            z = zipfile.ZipFile(jar)
            name, mods = os.path.basename(jar), self.modids(z)
            if mods and set(mods) <= repo_mods:
                continue  # one of ours, built: the repo is its source
            self.jar_mods[name] = mods
            self.mods.update(mods)
            self.read_zip(z, "jar:" + name, lambda ns, m=set(mods): 2 if ns in m else 3)
            for inner in (n for n in z.namelist() if n.startswith("META-INF/jarjar/") and n.endswith(".jar")):
                zz = zipfile.ZipFile(io.BytesIO(z.read(inner)))
                self.mods.update(self.modids(zz))
                self.read_zip(zz, "jar:" + name, lambda ns: 2)
        for rank, pattern in ((4, "mods/*/src/*/resources/data"), (5, "datapacks/*/data")):
            for top in sorted(glob.glob(os.path.join(ROOT, pattern))):
                self.read_dir(top, rank)
        self.biomes = {b for b in self.files["worldgen/biome"] if self.get("worldgen/biome", b)}
        self.tag_memo = {}
        self.missing = collections.defaultdict(set)  # tag -> required ids no data defines

    @staticmethod
    def modids(z):
        """The mods a jar declares: modId lines in its [[mods]] tables (not its dependencies')."""
        try:
            text = z.read("META-INF/neoforge.mods.toml").decode("utf-8", "replace")
        except KeyError:
            return []
        out, table = [], ""
        for line in text.splitlines():
            bare = line.split("#", 1)[0].strip()
            if bare.startswith("["):
                table = bare
            elif re.match(r"mods\s*=\s*\[", bare):
                table = "mods = ["  # the inline form: mods = [ { modId = '...' }, ... ]
            if table in ("[[mods]]", "mods = ["):
                out += re.findall(r'modId\s*=\s*["\']([^"\']+)', bare)
        return out

    def add(self, name, rank_of, source, obj):
        ns, kind, path = DATA_RE.match(name).groups()
        self.files[kind][f"{ns}:{path}"].append(Entry(rank_of(ns), source, obj))

    def read_zip(self, z, source, rank_of):
        for n in z.namelist():
            if DATA_RE.match(n):
                try:
                    self.add(n, rank_of, source, lenient(z.read(n).decode("utf-8-sig")))
                except (ValueError, UnicodeDecodeError):
                    print(f"warning: {source} {n} does not parse; left out", file=sys.stderr)

    def read_dir(self, top, rank):
        for d, _, names in sorted(os.walk(top)):
            for n in sorted(names):
                full = os.path.join(d, n)
                rel = os.path.relpath(full, ROOT)
                name = "data/" + os.path.relpath(full, top).replace(os.sep, "/")
                if not DATA_RE.match(name):
                    continue
                try:
                    obj = lenient(open(full).read())
                except ValueError:
                    print(f"warning: {rel} does not parse; left out", file=sys.stderr)
                    continue
                if ours(obj):
                    if obj["_original"].get("source") != rel:
                        continue  # a file this script made: the layers under it are the truth
                    obj = restore(obj)
                self.add(name, lambda ns: rank, rel, obj)

    def present(self, e):
        return isinstance(e.obj, dict) and all(holds(c, self.mods) for c in e.obj.get("neoforge:conditions") or [])

    def entry(self, kind, rid):
        """The file the game uses: the highest layer's; jars on the same layer are a conflict, kept in the report."""
        live = sorted((e for e in self.files[kind].get(rid, []) if self.present(e)), key=lambda e: (e.rank, e.source))
        if not live:
            return None
        top = [e for e in live if e.rank == live[-1].rank]
        if len(top) > 1:
            self.conflicts[f"{kind} {rid}"] = [e.source for e in top]
        return top[-1]

    def get(self, kind, rid):
        e = self.entry(kind, rid)
        return e.obj if e else None

    def resolve(self, spec):
        """Biome ids a holder set names: an id, a #tag, a list of either, a tag entry {id, required}, or one of
        NeoForge's holder sets (neoforge:and, or, not, any)."""
        if isinstance(spec, list):
            return set().union(*(self.resolve(s) for s in spec)) if spec else set()
        if isinstance(spec, dict):
            t = spec.get("type", "")
            if t == "neoforge:and":
                parts = [self.resolve(v) for v in spec.get("values", [])]
                return set.intersection(*parts) if parts else set()
            if t == "neoforge:or":
                return self.resolve(spec.get("values", []))
            if t == "neoforge:not":
                return self.biomes - self.resolve(spec.get("value", []))
            if t == "neoforge:any":
                return set(self.biomes)
            return self.resolve(spec.get("id", ""))
        spec = str(spec)
        if spec.startswith("#"):
            return self.tag(rl(spec[1:]))
        return {rl(spec)} & self.biomes

    def tag(self, rid):
        if rid in self.tag_memo:
            return self.tag_memo[rid]
        self.tag_memo[rid] = set()  # a cycle resolves to nothing
        values, removed = [], []
        live = sorted((e for e in self.files["tags/worldgen/biome"].get(rid, []) if self.present(e)),
                      key=lambda e: (e.rank, e.source))
        for e in live:
            if e.obj.get("replace"):
                values, removed = [], []
            values += e.obj.get("values", [])
            removed += e.obj.get("remove", [])
        out = set()
        for v in values:
            got = self.resolve(v)
            vid = rl(str(v.get("id") if isinstance(v, dict) else v).lstrip("#"))
            is_tag = str(v.get("id") if isinstance(v, dict) else v).startswith("#")
            if not got and not is_tag and (not isinstance(v, dict) or v.get("required", True)):
                self.missing[rid].add(vid)
            out |= got
        self.tag_memo[rid] = out - self.resolve(removed)
        return self.tag_memo[rid]


# ---------------------------------------------------------------- where each biome lies
def dimension_biomes(pack):
    """dimension -> its biome ids, from its biome source, the dimension tags and the ring layout."""
    dims = {}
    for did in sorted(pack.files["dimension"]):
        d = pack.get("dimension", did)
        if not d:
            continue
        gen = d.get("generator", {})
        src = gen.get("biome_source", {})
        t, ids = src.get("type", ""), set()
        if isinstance(src.get("biomes"), list):
            ids = {e["biome"] for e in src["biomes"] if isinstance(e, dict) and "biome" in e} or pack.resolve(src["biomes"])
        elif "biomes" in src:
            ids = pack.resolve(src["biomes"])
        elif "biome" in src:
            ids = pack.resolve(src["biome"])
        elif src.get("preset") == "minecraft:overworld":
            ids = pack.tag("minecraft:is_overworld")
        elif src.get("preset") == "minecraft:nether" or t == "minecraft:the_end":
            ids = pack.tag("minecraft:is_nether" if "nether" in src.get("preset", "") else "minecraft:is_end")
        elif gen.get("type") == "minecraft:flat":
            ids = pack.resolve(gen.get("settings", {}).get("biome", "minecraft:plains"))
        if not ids:  # a biome source of its own (Twilight Forest): the dimension's namespace
            ns = did.split(":")[0]
            ids = {b for b in pack.biomes if b.startswith(ns + ":")}
        dims[did] = ids & pack.biomes
    for did, tags in DIM_TAGS.items():
        dims.setdefault(did, set()).update(*(pack.resolve(t) for t in tags))
    return dims


def biome_home(dims, biomes):
    """biome -> the one dimension it counts for: the discs first, then Twilight Forest, then the rest. A biome no
    dimension lists, outside every modded dimension's namespace, is one a mod adds to the overworld in code (Alex's
    Caves, TerraBlender regions without the tag)."""
    order = list(DISCS) + sorted(OWN_PLACEMENT) + sorted(set(dims) - set(DISCS) - OWN_PLACEMENT)
    home = {}
    for did in order:
        for b in dims.get(did, ()):
            home.setdefault(b, did)
    dim_spaces = {d.split(":")[0] for d in dims} - {"minecraft"}
    for b in biomes - set(home):
        if b.split(":")[0] not in dim_spaces:
            home[b] = "minecraft:overworld"
    return home


class Rings:
    """The overworld's rings: from which radius each biome may stand (RingBiomeSource), and the structures' floors."""

    def __init__(self, pack):
        data = json.load(open(RINGS))
        self.names = [r["name"] for r in data["rings"]]
        self.radii = [0] + [r["outer"] for r in data["rings"]]
        self.unlisted = self.radii[min(data.get("unlisted_from", 2), len(self.names) - 1)]
        self.passing = set().union(*(pack.resolve(t) for t in PASSING))
        self.retired = pack.resolve(data.get("retired", []))
        self.first = {}
        for k, ring in enumerate(data["rings"]):
            for b in pack.resolve(ring.get("land", []) + ring.get("mountain", [])):
                self.first.setdefault(b, k)
        floors = json.load(open(RING_FLOORS))["structures"]
        self.floor = {s: self.radii[self.names.index(r)] for s, r in floors.items() if r in self.names}

    def biome_from(self, b):
        if b in self.passing:
            return 0
        if b in self.retired:
            return None
        return self.radii[self.first[b]] if b in self.first else self.unlisted

    def structure_from(self, sid, biomes):
        starts = [r for r in map(self.biome_from, biomes) if r is not None]
        return max(min(starts), self.floor.get(sid, 0)) if starts else None


# ---------------------------------------------------------------- one set
def number(v, configs):
    """A placement number, or a config value named "@KEY" (Aquamirae's configurable spread)."""
    if isinstance(v, str) and v.startswith("@"):
        v = configs().get(v[1:].lower())
    return float(v) if isinstance(v, (int, float)) and not isinstance(v, bool) else None


def start_y(st, dim_type):
    """A structure's absolute start height (the middle of a range), or None when it starts on the surface."""
    if not isinstance(st, dict) or st.get("project_start_to_heightmap"):
        return None
    bottom = (dim_type or {}).get("min_y", 0)
    top = bottom + (dim_type or {}).get("height", 256) - 1

    def anchor(a):
        if not isinstance(a, dict):
            return None
        if "absolute" in a:
            return a["absolute"]
        if "above_bottom" in a:
            return bottom + a["above_bottom"]
        return top - a["below_top"] if "below_top" in a else None

    h = st.get("start_height")
    if not isinstance(h, dict):
        return None
    if "value" in h:
        return anchor(h["value"])
    if "min_inclusive" in h and "max_inclusive" in h:
        lo, hi = anchor(h["min_inclusive"]), anchor(h["max_inclusive"])
        return None if lo is None or hi is None else (lo + hi) // 2
    return anchor(h)


# ---------------------------------------------------------------- the sphere (world/globe/GlobeMap, GlobeDensity)
def area(inner, outer, sphere=0):
    """The ground between two circles round the centre: on the ball on a sphere's map (GlobeDensity.annulusArea)."""
    if sphere <= 0:
        return math.pi * max(0, outer * outer - inner * inner)
    return 2 * math.pi * sphere * sphere * max(0, math.cos(inner / sphere) - math.cos(outer / sphere))


def equal_area_radius(inner, outer, share, sphere=0):
    """The circle enclosing share of the ground between two circles (GlobeDensity.equalAreaRadius)."""
    if sphere <= 0:
        return math.sqrt(inner * inner + share * (outer * outer - inner * inner))
    a, b = math.cos(inner / sphere), math.cos(min(outer, math.pi * sphere) / sphere)
    return sphere * math.acos(max(-1, min(1, a - share * (a - b))))


def to_sphere(x, z, sphere):
    """The point on the ball a map position stands for (GlobeMap.toSphere)."""
    r = math.hypot(x, z)
    t = 1 if r < 1e-6 else max(0, math.sin(r / sphere) / (r / sphere))
    return x * t, sphere * math.cos(r / sphere), z * t


def distance(a, b, sphere=0):
    """Between two map positions: the great circle on a sphere's map (GlobeMap.arc), else the straight line."""
    if sphere <= 0:
        return math.dist(a, b)
    chord = math.dist(to_sphere(*a, sphere), to_sphere(*b, sphere))
    return 2 * sphere * math.asin(min(1, chord / (2 * sphere)))


def sunflower_gap(inner, outer, n, sphere=0, trials=64):
    """How close two of n copies come when spread evenly by area as LandmarkPlacement does (golden angle, with its
    jitter of 0.3 of a share and 0.2 radians): the 10th percentile of the closest pair over seeds, by great circle
    on a sphere's map."""
    rng, gaps = random.Random(n), []
    for _ in range(trials):
        turn, pts = rng.random(), []
        for i in range(n):
            share = (i + 0.5 + 0.3 * (rng.random() - 0.5)) / n
            r = equal_area_radius(inner, outer, share, sphere)
            a = 2 * math.pi * turn + i * GOLDEN + 0.2 * (rng.random() - 0.5)
            pts.append((r * math.cos(a), r * math.sin(a)))
        gaps.append(min(distance(a, b, sphere) for i, a in enumerate(pts) for b in pts[i + 1:]))
    return sorted(gaps)[trials // 10]


def even_spread(inner, outer, n, sphere=0):
    """outer_radius, min_spacing and steer_radius for n copies spread evenly by area from inner out: the outer edge
    EDGE_MARGIN inside the disc, and no steering that could bring two copies within min_spacing or take one out of
    the annulus (LandmarkPlacement's jitter keeps the copies between 0.35/n and (n - 0.35)/n of the area). On a
    sphere's map the area and the spacing are the ball's."""
    hi = outer - EDGE_MARGIN
    spacing = SPACING_SHARE * math.sqrt(area(inner, hi, sphere) / n)
    ring = lambda share: equal_area_radius(inner, hi, share, sphere)
    room = [STEER_MAX, hi - ring((n - 0.35) / n), (sunflower_gap(inner, hi, n, sphere) - spacing) / 2]
    if inner > 0:
        room.append(ring(0.35 / n) - inner)
    snap = lambda v: max(0, int(v // 16 * 16))
    return hi, snap(spacing), snap(min(room))


class World:
    def __init__(self, pack, config_dirs):
        self.pack = pack
        self.dims = dimension_biomes(pack)
        self.home = biome_home(self.dims, pack.biomes)
        self.rings = Rings(pack)
        self.claims = ToolClaims()
        self.config_dirs = config_dirs
        self._configs = None

    def configs(self):
        """Numbers in the pack's config files (the repo's pack/config over the run's), by lower-case key."""
        if self._configs is None:
            self._configs = {}
            for top in self.config_dirs:
                for f in sorted(glob.glob(os.path.join(top, "**", "*.toml"), recursive=True)):
                    for k, v in re.findall(r"^\s*([A-Za-z0-9_]+)\s*=\s*(-?[\d.]+)\s*$", open(f).read(), re.M):
                        self._configs.setdefault(k.lower(), float(v))
        return self._configs

    def dim_type(self, dim):
        d = self.pack.get("dimension", dim) or {}
        t = d.get("type")
        return t if isinstance(t, dict) else self.pack.get("dimension_type", t or dim)

    def annulus(self, dim, structures, placement):
        """(inner, outer) radii the set may stand in, or None."""
        radius, clear = DISCS[dim]
        if dim == "minecraft:overworld":
            starts = [r for r in (self.rings.structure_from(s, b) for s, b in structures.items()) if r is not None]
            if not starts:
                return None
            inner = min(starts)
        else:
            inner = 0
        inner = max(inner, clear, number(placement.get("min_distance_from_world_origin"), self.configs) or 0)
        return (int(inner), radius) if inner < radius else None


def analyse(sid, entry, world):
    """The report row for one set, and the landmark set to write when it is converted."""
    pack, eff = world.pack, entry.obj
    p = eff.get("placement") or {}
    ns = sid.split(":")[0]
    row = {"set": sid, "source": entry.source, "placement": p.get("type")}
    struct_ids = [e.get("structure") for e in eff.get("structures", []) if isinstance(e, dict)]
    biomes, starts, homes = {}, {}, collections.Counter()
    for s in struct_ids:
        st = pack.get("worldgen/structure", s)
        if st is None:
            row.setdefault("missing_structures", []).append(s)
            continue
        b = pack.resolve(st.get("biomes", []))
        if b:
            biomes[s] = b
            starts[s] = st
            homes.update(world.home[x] for x in b if x in world.home)
    spacing = number(p.get("spacing", (p.get("config") or {}).get("spacing")), world.configs)
    freq = number(p.get("frequency", 1.0), world.configs)
    row.update(spacing=spacing and int(spacing), separation=p.get("separation"), frequency=freq)
    discs = [d for d in DISCS if d in homes]  # in DISCS order: set order changes with each run's hash seed
    row["dimension"] = discs[0] if len(discs) == 1 else "mixed" if discs else (
        max(sorted(homes), key=homes.get) if homes else None)
    if len(discs) > 1:
        row["dimensions"] = sorted(discs)

    def attempts(dim):
        # counted on the ball where the set will stand evenly on it: thinned (step 5) or converted (step 4)
        ring_biomes = {s: {x for x in b if world.home.get(x) == dim} for s, b in biomes.items()}
        span = world.annulus(dim, {s: b for s, b in ring_biomes.items() if b}, p)
        if span is None or not spacing:
            return span, (0.0 if spacing else None)
        sphere = SPHERES.get(dim, 0)  # every spacing grid there is thinned on the ball (globe_spread or the tag)
        return span, area(*span, sphere) / (spacing * 16) ** 2 * freq

    for d in discs:
        span, a = attempts(d)
        row.setdefault("annulus_by_dimension", {})[d] = span and list(span)
        row.setdefault("attempts_by_dimension", {})[d] = a if a is None else round(a, 2)
    if len(discs) == 1:
        row["annulus"] = row.pop("annulus_by_dimension")[discs[0]]
        row["attempts"] = row.pop("attempts_by_dimension")[discs[0]]
    override = entry.source if not entry.source.startswith("jar:") else None
    owner = override and world.claims.owner(sid, eff.get("_comment"))
    if owner:
        row["written_by"] = owner

    def done(decision, reason):
        row.update(decision=decision, reason=reason)
        return row, None

    structure_text = " ".join([sid] + struct_ids)
    if sid in SWITCHED_OFF:
        return switch_off(row, eff, entry, world)
    if ns.startswith("exile_"):
        return done("skip", "ours: placed by our own code or the landmark placement")
    if ns == "twilightforest" or row["dimension"] in OWN_PLACEMENT:
        return done("skip", "Twilight Forest places its own progression")
    if "stronghold" in structure_text:
        return done("skip", "a stronghold set: strongholds are being removed")
    if p.get("type") == "minecraft:concentric_rings":
        return done("skip", "concentric_rings: placed by distance from the centre, not by spacing")
    if "search_chunks" in p:
        return done("skip", f"placement {p.get('type')} stands beside another structure (search_chunks)")
    if freq == 0:
        return done("skip", "switched off (frequency 0)")
    if not struct_ids:
        return done("skip", "switched off: it lists no structures")
    if not biomes:
        return done("skip", "switched off: no biome in its structures' data (or a mod fills them in from code or config)")
    if len(discs) > 1:
        thin = [d for d, a in row["attempts_by_dimension"].items() if a is not None and a < MIN_ATTEMPTS]
        return done("skip", "spans " + " and ".join(discs) + (": " + ", ".join(thin) + " would need a set of its own"
                                                                 if thin else ""))
    if not discs:
        return done("skip", f"its dimension ({row['dimension']}) has no disc radius")
    if spacing is None:
        return done("skip", f"placement {p.get('type')} has no spacing to count")
    if row["annulus"] is None:
        return done("skip", "no allowed area: none of its biomes may stand inside the disc")
    a = row["attempts"]
    if a >= MIN_ATTEMPTS and SPHERES.get(row["dimension"]):
        if p.get("type") == "minecraft:random_spread" and not owner:
            return thin_on_ball(row, eff, entry, world)
        if p.get("type") not in (GLOBE_SPREAD, LANDMARK):
            return thin_by_tag(row, owner)
    if a >= MIN_ATTEMPTS:
        return done("keep", f"{a:,.1f} attempts expected in its area")
    if owner:
        return done("skip", f"{a:,.1f} attempts, but its override is {owner}'s: change it there")
    return convert(row, eff, entry, world, biomes, starts)


def convert(row, eff, entry, world, biomes, starts):
    dim, p = row["dimension"], eff["placement"]
    radius = DISCS[dim][0]
    n = max(MIN_COUNT, min(MAX_COUNT, int(round(row["attempts"]))))
    lo = row["annulus"][0]
    hi, spacing, steer = even_spread(lo, row["annulus"][1], n, SPHERES.get(dim, 0))
    dim_type = world.dim_type(dim)
    ys = [start_y(st, dim_type) for st in starts.values()]
    steer_y = int(sorted(ys)[len(ys) // 2]) if ys and None not in ys else DEFAULT_STEER_Y
    preferred = sorted(b for bs in biomes.values() for b in bs if world.home.get(b) == dim
                       and (dim != "minecraft:overworld" or b not in world.rings.retired))
    placement = {"type": LANDMARK, "salt": p.get("salt", 0)}
    placement.update((k, p[k]) for k in KEPT_FIELDS if k in p)
    if placement.get("exclusion_zone", {}).get("other_set") in REMOVED_SETS:
        del placement["exclusion_zone"]  # nothing of that set generates any more
    placement.update(spread="even", inner_radius=lo, outer_radius=hi, count=n, guaranteed_within=radius,
                     min_spacing=spacing, steer_radius=steer)
    if steer_y != DEFAULT_STEER_Y:
        placement["steer_y"] = steer_y
    if SPHERES.get(dim):
        placement["globe"] = dim
    placement["preferred_biomes"] = sorted(set(preferred))
    dropped = sorted(set(p) - SPREAD_FIELDS)
    reason = (f"{row['attempts']:,.1f} placement attempts expected in its area at spacing {row['spacing']}, so "
              f"{n} guaranteed copies spread evenly over {lo:,} to {hi:,} blocks")
    if dropped:
        reason += " (dropped " + ", ".join(dropped) + ")"
    row.update(decision="convert", reason=reason, count=n, landmark={
        k: placement[k] for k in ("inner_radius", "outer_radius", "min_spacing", "steer_radius")})
    row["landmark"]["steer_y"] = steer_y
    return row, override(row, eff, entry, world, placement, reason)


# These sets have dependent placements which derive candidate positions from the original grid.
# Goety 3.2.3 has eight optional wing slots. Stairs that collide with the parent are skipped.
# Expansion placements reconstruct the original parent grid within 12 chunks (#3644).
GRID_LINKED = {"goety:wind_shrine"}


def thin_on_ball(row, eff, entry, world):
    """The set as exile_wilderness:globe_spread: its random spread, each candidate kept with probability k."""
    p = eff["placement"]
    placement = {"type": GLOBE_SPREAD}
    placement.update((k, p[k]) for k in ("salt", "spacing", "separation", "spread_type", *KEPT_FIELDS) if k in p)
    linked = row["set"] in GRID_LINKED
    if linked:
        # Match the expected attempts per area of the wider grid, without moving its candidates.
        placement["frequency"] = placement.get("frequency", 1.0) / SPARSER**2
    elif isinstance(placement.get("spacing"), int) and isinstance(placement.get("separation"), int):
        spacing = min(4096, round(placement["spacing"] * SPARSER))
        placement["spacing"] = spacing  # half as thick (SPARSER), its gap scaled with it and kept under the spacing
        placement["separation"] = min(spacing - 1, round(placement["separation"] * SPARSER))
    if placement.get("exclusion_zone", {}).get("other_set") in REMOVED_SETS:
        del placement["exclusion_zone"]  # nothing of that set generates any more
    placement["globe"] = row["dimension"]
    dropped = sorted(set(p) - SPREAD_FIELDS)
    reason = (f"{row['attempts']:,.1f} attempts on the ball at spacing {row['spacing']}: thinned to stand evenly on it "
              "(globe_spread keeps a candidate with probability k), ")
    reason += (f"keep the linked grid and divide frequency by {SPARSER} squared" if linked
               else f"spacing x{SPARSER} (half as thick)")
    if dropped:
        reason += " (dropped " + ", ".join(dropped) + ")"
    row.update(decision="thin", reason=reason)
    return row, override(row, eff, entry, world, placement, reason)


def thin_by_tag(row, owner):
    """A set on another mod's placement type, or one whose override another generator writes: listed in THINNED_TAG,
    whose placements GlobeThinned keeps with probability k, its placement untouched (#1628)."""
    by = f"its override is {owner}'s" if owner else f"its own placement type ({row['placement']})"
    row.update(decision="thin", thinned_by="tag", file=os.path.relpath(TAG_FILE, ROOT),
               reason=f"{row['attempts']:,.1f} attempts on the ball; {by}, so #{THINNED_TAG} thins it to stand "
                      f"evenly on it (a candidate kept with probability k)")
    return row, None


def tag_file(rows):
    """The THINNED_TAG file: every set thinned by the tag, each optional (its mod may leave the pack)."""
    sets = sorted(r["set"] for r in rows if r.get("thinned_by") == "tag")
    return dump({"_comment": f"Written by {MARK} (#1628): overworld structure sets on another mod's placement type, "
                             f"or whose override another generator writes, thinned on the ball by "
                             f"world/globe/GlobeThinned. Rerun the script to change it; don't edit by hand.",
                 "replace": False, "values": [{"id": sid, "required": False} for sid in sets]})


def unthinned(rows):
    """Overworld sets on a spacing grid still at the map's density: neither globe_spread, a landmark nor tagged."""
    return sorted(r["set"] for r in rows if SPHERES.get(r.get("dimension")) and r["decision"] == "keep")


def switch_off(row, eff, entry, world):
    """A SWITCHED_OFF set at frequency 0 on a plain random spread: valid, places nothing, a rerun can put it back."""
    p = eff["placement"]
    placement = {"type": "minecraft:random_spread"}
    placement.update((k, p[k]) for k in ("salt", "spacing", "separation", "spread_type") if k in p)
    placement["frequency"] = 0.0
    reason = SWITCHED_OFF[row["set"]]
    row.update(decision="off", reason="switched off: " + reason)
    return row, override(row, eff, entry, world, placement, reason)


def override(row, eff, entry, world, placement, reason):
    """(path, json) of the file that puts this placement on the set: the repo's own override, else a new one in
    datapacks/exile-world, keeping what it replaced under _original."""
    p = eff["placement"]
    adopted = not entry.source.startswith("jar:") and not own_data(world, row["set"], entry.source)
    target = entry.source if adopted else os.path.relpath(
        os.path.join(OUT, row["set"].split(":")[0], "worldgen", "structure_set", row["set"].split(":", 1)[1] + ".json"), ROOT)
    row["file"] = target
    why = {"thin": "on the ball", "off": "switched off"}.get(row["decision"], "finite discs")
    out = {"_comment": f"{MARK} ({why}): {reason}. Rerun the script to change it; don't edit by hand."}
    conditions = list(eff.get("neoforge:conditions") or [])
    if not adopted:
        conditions += [{"type": "neoforge:mod_loaded", "modid": m} for m in mods_needed(world, row["set"], eff)]
    if conditions:
        out["neoforge:conditions"] = conditions
    out.update((k, v) for k, v in eff.items() if k not in ("_comment", "neoforge:conditions", "placement"))
    out["placement"] = placement
    out["_original"] = {"source": entry.source, "placement": p}
    if adopted and "_comment" in eff:
        out["_original"]["comment"] = eff["_comment"]
    return target, out


def own_data(world, sid, source):
    """True for a repo mod's own set (a port's data, in its own namespace): it is overridden from a data pack, never
    edited, so the port keeps no tie to Exile Wilderness's placement types."""
    return source.startswith("mods/") and sid.split(":")[0] in world.pack.repo_mods


def mods_needed(world, sid, eff):
    """The mods whose jars hold the set and its structures: a created override must go when they leave the pack."""
    # An add-on can override both of these vanilla entries. Removing its jar
    # must not restore vanilla cities alongside the Hushed City (#3751).
    if sid == "minecraft:ancient_cities" and eff.get("structures") == [
            {"structure": "minecraft:ancient_city", "weight": 1}]:
        return []
    need = set()
    for kind, rid in [("worldgen/structure_set", sid)] + [("worldgen/structure", e.get("structure"))
                                                          for e in eff.get("structures", []) if isinstance(e, dict)]:
        e = world.pack.entry(kind, rid)
        mods = world.pack.jar_mods.get(e.source[4:], []) if e and e.source.startswith("jar:") else []
        ns = rid.split(":")[0]
        if e and own_data(world, rid, e.source):
            mods = [ns]  # a port's own data: the override goes with the port
        if mods:
            need.add(ns if ns in mods else mods[0])
    return sorted(need - {"minecraft", "neoforge"})


# ---------------------------------------------------------------- other generators' files
class ToolClaims:
    """Which generator under tools/ writes a repo file: its path, its set's name with its namespace, or its comment."""

    def __init__(self):
        self.texts = []
        for top in ("tools", "datapacks/tools"):
            for d, _, names in sorted(os.walk(os.path.join(ROOT, top))):
                for n in sorted(names):
                    full = os.path.join(d, n)
                    rel = os.path.relpath(full, ROOT)
                    if n.endswith((".py", ".sh", ".json", ".toml")) and not rel.startswith("tools/worldgen/structure_spread"):
                        try:
                            self.texts.append((rel, open(full, errors="replace").read()))
                        except OSError:
                            pass

    def owner(self, sid, comment):
        ns, path = sid.split(":", 1)
        data_path = f"{ns}/worldgen/structure_set/{path}.json"
        head = str(comment or "").split(": ")[0][:60]
        for f, text in self.texts:
            code = f.endswith((".py", ".sh"))
            if data_path in text:
                return f
            quoted = lambda x: f'"{x}' in text or f"'{x}" in text
            if code and "structure_set" in text and (
                    f"structure_set/{path}.json" in text and ns in text
                    or quoted(ns) and any(q % path in text for q in ('"%s"', "'%s'"))):
                return f
            if code and len(head) >= 20 and head in text:
                return f
        return None


# ---------------------------------------------------------------- run
def main_checkout():
    try:
        common = subprocess.run(["git", "-C", ROOT, "rev-parse", "--path-format=absolute", "--git-common-dir"],
                                capture_output=True, text=True, check=True).stdout.strip()
        return os.path.dirname(common)
    except (OSError, subprocess.CalledProcessError):
        return None


def default_mods():
    for root in (ROOT, main_checkout()):
        if root and glob.glob(os.path.join(root, "pack-run", "server", "mods", "*.jar")):
            return os.path.join(root, "pack-run", "server", "mods")
    return os.path.join(ROOT, "pack-run", "server", "mods")


def library(run, pattern):
    found = sorted(glob.glob(os.path.join(run, "libraries", pattern)))
    return found[-1] if found else None


def vanilla_jar(run):
    for j in (os.environ.get("MC_JAR"),
              os.path.expanduser("~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar"),
              os.path.expanduser("~/.minecraft/versions/1.21.1/1.21.1.jar"),
              library(run, "net/minecraft/server/*/server-*-extra.jar")):
        if j and os.path.isfile(j):
            return j
    return None


def dump(obj):
    return json.dumps(obj, indent=2) + "\n"


def dump_report(report):
    """The report with one line per set, so a rerun's diff reads set by set."""
    head = json.dumps({k: v for k, v in report.items() if k != "sets"}, indent=1)[:-2]
    return head + ',\n "sets": [\n  ' + ",\n  ".join(json.dumps(r) for r in report["sets"]) + "\n ]\n}\n"


def our_files():
    """Every structure_set file in the repo this script wrote: rel path -> its content."""
    out = {}
    for pattern in ("datapacks/*/data/*/worldgen/structure_set", "mods/*/src/*/resources/data/*/worldgen/structure_set"):
        for top in glob.glob(os.path.join(ROOT, pattern)):
            for f in glob.glob(os.path.join(top, "**", "*.json"), recursive=True):
                try:
                    obj = lenient(open(f).read())
                except ValueError:
                    continue
                if ours(obj):
                    out[os.path.relpath(f, ROOT)] = obj
    return out


def plan(mods_dir):
    run = os.path.dirname(os.path.abspath(mods_dir))
    pack = Pack(mods_dir, vanilla_jar(run), library(run, "net/neoforged/neoforge/*/neoforge-*-universal.jar"))
    world = World(pack, [os.path.join(ROOT, "pack", "config"), os.path.join(run, "config")])
    rows, files = [], {}
    for sid in sorted(pack.files["worldgen/structure_set"]):
        entry = pack.entry("worldgen/structure_set", sid)
        if entry is None:
            continue
        row, written = analyse(sid, entry, world)
        rows.append(row)
        if written:
            files[written[0]] = dump(written[1])
    # files this script wrote before that no set needs now: a hand-made override goes back, a made one goes
    for rel, obj in our_files().items():
        if rel not in files:
            files[rel] = dump(restore(obj)) if obj["_original"].get("source") == rel else None
    files[os.path.relpath(TAG_FILE, ROOT)] = tag_file(rows)
    summary = collections.defaultdict(collections.Counter)
    for r in rows:
        summary[r.get("dimension") or "unknown"][r["decision"]] += 1
    report = {
        "_comment": f"Written by {MARK}; see its docstring. Every structure set the pack ships, with what was decided.",
        "thresholds": {"min_attempts": MIN_ATTEMPTS, "count": [MIN_COUNT, MAX_COUNT], "spacing_share": SPACING_SHARE,
                       "steer_max": STEER_MAX, "edge_margin": EDGE_MARGIN, "dense_attempts": DENSE_ATTEMPTS},
        "discs": {d: {"radius": r, "clear": c, **({"sphere": round(SPHERES[d], 2)} if d in SPHERES else {})}
                  for d, (r, c) in DISCS.items()},
        "summary": {d: dict(sorted(c.items())) for d, c in sorted(summary.items())},
        "written": sorted(k for k, v in files.items() if v is not None),
        "unthinned": unthinned(rows),
        "conflicts": dict(sorted((k, v) for k, v in pack.conflicts.items() if k.startswith("worldgen/structure"))),
        "missing_required_biomes": {k: sorted(v) for k, v in sorted(pack.missing.items()) if v},
        "dense": {r["set"]: r["attempts"] for r in sorted(rows, key=lambda r: -(r.get("attempts") or 0))
                  if (r.get("attempts") or 0) >= DENSE_ATTEMPTS},
        "sets": rows,
    }
    files[os.path.relpath(REPORT, ROOT)] = dump_report(report)
    return report, files


def print_summary(report):
    print(f"{'dimension':28} {'sets':>5} {'convert':>8} {'thin':>5} {'keep':>5} {'off':>4} {'skip':>5}")
    for d, c in report["summary"].items():
        print(f"{d:28} {sum(c.values()):5} {c.get('convert', 0):8} {c.get('thin', 0):5} {c.get('keep', 0):5} "
              f"{c.get('off', 0):4} {c.get('skip', 0):5}")
    conv = [r for r in report["sets"] if r["decision"] == "convert"]
    if conv:
        print(f"\nconverted to {LANDMARK} (spread even):")
        for r in conv:
            print(f"  {r['set']:52} {r['dimension']:22} {r['attempts']:6.2f} attempts -> {r['count']} copies"
                  f"  {r['landmark']['inner_radius']:>5}..{r['landmark']['outer_radius']:<5}")
    near = sorted((r for r in report["sets"] if r["decision"] == "keep"), key=lambda r: r["attempts"])[:6]
    print("\nclosest kept: " + ", ".join(f"{r['set']} {r['attempts']:.1f}" for r in near))
    if report["unthinned"]:
        print("\nnot thinned on the ball (still at the map's density toward the rim):")
        for sid in report["unthinned"]:
            print(f"  {sid}")
    thin = [r for r in report["sets"] if r["decision"] == "skip" and r.get("attempts") is not None
            and r["attempts"] < MIN_ATTEMPTS and not r["reason"].startswith(("switched", "a stronghold", "ours"))]
    if thin:
        print("\nsparse but skipped:")
        for r in thin:
            print(f"  {r['set']:52} {r['attempts']:6.2f}  {r['reason']}")


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--mods", default=None, help="the pack's mod jars (default: pack-run/server/mods)")
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 when a written file is out of date")
    args = ap.parse_args(argv)
    mods_dir = args.mods or default_mods()
    if not glob.glob(os.path.join(mods_dir, "*.jar")):
        print(f"no jars in {mods_dir}: structure_spread.py skipped", file=sys.stderr)
        return 0 if args.check else 2
    if not vanilla_jar(os.path.dirname(os.path.abspath(mods_dir))):
        print("no Minecraft 1.21.1 jar (set MC_JAR): its biome tags and structures are needed", file=sys.stderr)
        return 2
    report, files = plan(mods_dir)
    stale = []
    for rel, text in sorted(files.items()):
        full = os.path.join(ROOT, rel)
        have = open(full).read() if os.path.isfile(full) else None
        if have == text:
            continue
        stale.append(rel)
        if args.check:
            continue
        if text is None:
            os.remove(full)
        else:
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as f:
                f.write(text)
    print_summary(report)
    if args.check:
        for rel in stale:
            print(f"out of date: {rel}", file=sys.stderr)
        print(f"\n{len(stale)} file(s) out of date; rerun python3 {MARK}" if stale else "\nall up to date")
        if report["unthinned"]:
            print(f"{len(report['unthinned'])} overworld set(s) not thinned on the ball", file=sys.stderr)
        return 1 if stale or report["unthinned"] else 0
    print(f"\n{len(report['written'])} set file(s) written; {len(stale)} file(s) changed, report "
          f"{os.path.relpath(REPORT, ROOT)} included")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
