#!/usr/bin/env python3
"""The act rings (mods/exile-wilderness/.../rings/overworld.json) as the generators read them: which ring a biome first
appears in, through the pack's biome tags. Shared by the Dungeons and Taverns fit (structures' floors) and the fauna
generator (a creature's act is at least its habitat's ring act, #1087).

    from rings import Rings, load_index_biomes, RING_ACT
    rings = Rings(*load_index_biomes(INDEX_DIR))
    rings.ring("minecraft:jungle")         # 2: the Frontier
    rings.first_act(["#c:is_jungle"])      # 3: no jungle biome is nearer than the Frontier
"""
import glob, json, os
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RINGS = json.load(open(os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json")))
RNAME = [r["name"].capitalize() for r in RINGS["rings"]]
RING_ACT = [0, 1, 3, 5, 7]  # the first act of each ring (the rings file's comment)


def ring_of_act(act):
    """The ring an act belongs to: the last ring whose first act is at or below it (Act 4 is the Frontier's)."""
    return max(i for i, a in enumerate(RING_ACT) if a <= act)


def load_index_biomes(idx):
    """The pack's biome tags, and the biomes it registers (D&T's tags name many from mods not in the pack)."""
    bt, known = defaultdict(set), set()
    for f in glob.glob(os.path.join(idx, "*.json")):
        try:
            d = json.load(open(f))
        except (OSError, ValueError):
            continue
        known |= {k[len("worldgen/"):].replace(":biome/", ":", 1) for k in (d.get("worldgen") or {}) if ":biome/" in k}
        for t, v in (d.get("tags") or {}).items():
            if "worldgen/biome/" in t:
                ns, p = t.split(":", 1)
                bt[ns + ":" + p.split("worldgen/biome/", 1)[1]] |= {x if isinstance(x, str) else x.get("id", "") for x in v}
    for f in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/tags/worldgen/biome/**/*.json"), recursive=True):
        ns, p = f.split("/data/")[1].split("/")[0], f.split("/worldgen/biome/")[1][:-5]
        bt[ns + ":" + p] |= {x if isinstance(x, str) else x.get("id", "") for x in json.load(open(f)).get("values", [])}
    for f in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/worldgen/biome/*.json")):
        known.add(f.split("/data/")[1].split("/")[0] + ":" + os.path.basename(f)[:-5])
    return bt, known


UNDERGROUND = ("cave", "deep_dark", "underground")
WATER = ("ocean", "river", "beach", "shore", "cave", "deep_dark", "dripstone", "lush")
NETHER = {"nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas"}
END = {"the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"}


class Rings:
    def __init__(s, bt, known):
        s.bt, s.known, s.of = bt, known, {}
        for i, r in enumerate(RINGS["rings"]):
            for b in r["land"] + r["mountain"]:
                for x in s.biomes(b):
                    s.of.setdefault(x, i)
    def biomes(s, spec, seen=None):
        seen = set() if seen is None else seen
        if isinstance(spec, list):
            return set().union(*(s.biomes(x, seen) for x in spec)) if spec else set()
        if isinstance(spec, dict): spec = spec.get("id", "")
        if not spec.startswith("#"): return {spec} & s.known
        if spec in seen: return set()
        seen.add(spec)
        return set().union(set(), *(s.biomes(v, seen) for v in s.bt.get(spec[1:], ())))
    def ring(s, b):
        ns, p = b.split(":", 1)
        if b in s.of: return s.of[b]
        if (ns == "minecraft" and p in NETHER) or ns in ("incendium", "amplified_nether", "eternal_nether"): return "nether"
        if (ns == "minecraft" and p in END) or ns == "nullscape": return "end"
        if any(w in p for w in WATER) or ns == "minecraft": return 0  # water follows the terrain; vanilla land is listed
        return RINGS["unlisted_from"]
    @staticmethod
    def wet(b): return any(w in b.split(":", 1)[1] for w in WATER)
    def first_act(s, habitat):
        """The act of the nearest ring any of these biomes (ids or #tags) appears in, for a creature's habitat. Only
        land the rings file lists counts: rivers and shores follow the land around them, and an unlisted biome
        (often underground, such as a cave mod's) proves nothing. 0 when any biome is underground (caves run under
        every ring) or no listed land is left (water only, a dimension)."""
        bs = s.biomes(habitat)
        if any(w in b.split(":", 1)[1] for b in bs for w in UNDERGROUND):
            return 0
        listed = [s.of[b] for b in bs if b in s.of and not s.wet(b)]
        return RING_ACT[min(listed)] if listed else 0
