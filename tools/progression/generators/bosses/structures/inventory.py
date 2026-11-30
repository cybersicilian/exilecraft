"""Inventory the four structure mods: every structure with its set, spacing, dimension, biomes, earliest ring, templates,
loot tables and entities. Writes inventory.json beside this script."""
import os
HERE = os.path.dirname(os.path.abspath(__file__))                       # working files (nbt.json, inventory.json, rows.csv)
REPO = os.path.abspath(os.path.join(HERE, "../../../../.."))
JAR_DIR = os.environ.get("PACK_JARS", os.path.join(REPO, "pack-run/client/mods"))   # the installed pack's jars
IDXD = os.environ.get("PACK_INDEX", os.path.join(REPO, "pack-run/content-index"))  # tools/progression/index_pack.sh output
import json, glob, os, collections
FILES = {"nova_structures": "dungeons-and-taverns-v4.4.4.json", "trek": "trek-B0.6.2.json",
         "explorify": "Explorify_v1.6.6.mod.json", "mvs": "MoogsVoyagerStructures-universal-1.21-5.1.3.json"}
NBT = json.load(open(f"{HERE}/nbt.json"))
TEMPLATES = {}
for ns, d in NBT.items():
    TEMPLATES.update(d)
# biome tags from every jar (worldgen/biome)
BT = collections.defaultdict(set)
WG = {}
for f in glob.glob(f"{IDXD}/*.json"):
    try:
        d = json.load(open(f))
    except Exception:
        continue
    for t, v in d.get("tags", {}).items():
        if "worldgen/biome/" in t:
            ns, p = t.split(":", 1)
            BT[ns + ":" + p.split("worldgen/biome/", 1)[1]] |= set(x if isinstance(x, str) else x.get("id", "") for x in v)
for ns, f in FILES.items():
    WG.update(json.load(open(f"{IDXD}/{f}"))["worldgen"])
# also the pack's own biome tags (Exile Wilderness, Frontier)
for f in glob.glob(f"{REPO}/mods/*/src/main/resources/data/*/tags/worldgen/biome/**/*.json", recursive=True):
    ns = f.split("/data/")[1].split("/")[0]; p = f.split("/worldgen/biome/")[1][:-5]
    BT[ns + ":" + p] |= set(x if isinstance(x, str) else x.get("id", "") for x in json.load(open(f)).get("values", []))

def biomes(spec, seen=None):
    seen = seen or set()
    if isinstance(spec, list):
        out = set()
        for s in spec: out |= biomes(s, seen)
        return out
    if spec.startswith("#"):
        t = spec[1:]
        if t in seen: return set()
        seen.add(t)
        out = set()
        for v in BT.get(t, ()):
            out |= biomes(v, seen)
        return out
    return {spec}

RINGS = json.load(open(f"{REPO}/mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json"))
RING_OF = {}
for i, r in enumerate(RINGS["rings"]):
    for b in r["land"] + r["mountain"]:
        RING_OF.setdefault(b, i)
NAMES = [r["name"] for r in RINGS["rings"]]
WATER = ("ocean", "river", "beach", "shore", "cave", "caves", "deep_dark", "dripstone", "lush", "stony_shore")
NETHER = {"nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas"}
END = {"the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"}
def ring(b):
    ns, p = b.split(":", 1)
    if b in RING_OF: return RING_OF[b]
    if ns == "minecraft" and p in NETHER or ns in ("incendium", "amplified_nether") : return "nether"
    if ns == "minecraft" and p in END or ns == "nullscape": return "end"
    if any(w in p for w in WATER): return 0
    if ns == "minecraft": return 0  # vanilla biomes not listed: follow terrain
    return RINGS["unlisted_from"]

def pool_templates(pid, seen):
    key = "worldgen/" + pid.replace(":", ":template_pool/", 1)
    if pid in seen or key not in WG: return set()
    seen.add(pid)
    p = WG[key] or {}; out = set()
    def el(e):
        t = e.get("element_type", "")
        if "list" in t:
            for x in e.get("elements", []): el(x)
        elif e.get("location"):
            out.add(e["location"])
    for e in p.get("elements", []):
        el(e.get("element", {}))
    for t in list(out):
        info = TEMPLATES.get(t)
    return out

def reach(start):
    seen, tpls, todo = set(), set(), [start]
    while todo:
        pid = todo.pop()
        new = pool_templates(pid, seen)
        tpls |= new
        for t in new:
            raw_pools = TEMPLATES.get(t, {}).get("pools", [])
    return tpls

# jigsaw blocks name their target pools in NBT; scan_nbt did not keep them, so collect all pool ids reachable by prefix
POOLS = [k.split("template_pool/", 1)[1] for k in WG if ":template_pool/" in k]
def templates_for(st):
    sp = st.get("start_pool")
    if not sp: return set()
    ns, path = sp.split(":", 1)
    root = path.split("/")[0] if "/" in path else path
    # every pool in the same top folder (jigsaw children live beside the start)
    prefix = "/".join(path.split("/")[:-1]) or path
    out = set()
    for k in WG:
        if ":template_pool/" not in k: continue
        kns = k.split("worldgen/")[1].split(":")[0]; kp = k.split("template_pool/", 1)[1]
        if kns == ns and (kp == path or kp.startswith(prefix + "/")):
            out |= pool_templates(kns + ":" + kp, set())
    return out

inv = {}
SETS = {}
for k, v in WG.items():
    if ":structure_set/" in k:
        sid = k.split("worldgen/")[1].replace(":structure_set/", ":")
        v = v or {"structures": [], "placement": {}}
        for s in v.get("structures", []):
            SETS.setdefault(s["structure"], []).append((sid, v["placement"]))
for k, v in WG.items():
    if ":structure/" not in k: continue
    v = v or {}
    sid = k.split("worldgen/")[1].replace(":structure/", ":")
    bs = biomes(v.get("biomes", []))
    rings = sorted(set(ring(b) for b in bs), key=str)
    tp = templates_for(v)
    loot, ents, flags, fixed, spawners, blocks = set(), set(), collections.Counter(), set(), set(), set()
    for t in tp:
        i = TEMPLATES.get(t)
        if not i: continue
        loot |= set(i["loot"]); ents |= set(i["entities"]); fixed |= set(i["fixed_items"]); spawners |= set(i["spawners"]); blocks |= set(i["blocks"])
        if i["traders"]: flags["traders"] += i["traders"]
    inv[sid] = {"mod": [m for m, f in FILES.items() if k.startswith("worldgen/" + m) or True][0],
                "biomes_spec": v.get("biomes"), "n_biomes": len(bs), "biomes": sorted(bs)[:400], "rings": rings,
                "step": v.get("step"), "type": v.get("type"), "start_pool": v.get("start_pool"), "size": v.get("size"),
                "sets": [(s, p.get("spacing"), p.get("separation"), p.get("frequency"), p.get("type")) for s, p in SETS.get(sid, [])],
                "templates": len(tp), "loot": sorted(loot), "entities": sorted(ents), "flags": dict(flags), "fixed": sorted(fixed), "spawners": sorted(spawners),
                "special": sorted(b for b in blocks if b and any(x in b for x in ("spawner", "vault", "emerald", "diamond_block", "gold_block", "iron_block", "beacon", "enchanting", "anvil", "brewing", "crafting_table", "furnace", "smithing", "bed")))[:20],
                "spawn_overrides": list((v.get("spawn_overrides") or {}).keys())}
json.dump(inv, open(f"{HERE}/inventory.json", "w"), indent=1)
print(len(inv))
