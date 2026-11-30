"""Inventory every biome in a server's mods (docs/biomes.md "The whole map"): where each is defined, which dimension
tags and sources reach it, and which mods add biomes to the overworld by code (TerraBlender regions) or data (Terralith's parameter list)."""
# Usage: python3 biome_inventory.py SERVER/mods OUT.json   (vanilla's biomes come from SERVER/libraries)
import json, re, sys, zipfile, glob, os
mods = sys.argv[1]; out = sys.argv[2]
jars = sorted(glob.glob(os.path.join(mods, "*.jar")))
mc = glob.glob(os.path.join(os.path.dirname(mods), "libraries/net/minecraft/server/*/server-*-extra.jar"))
biomes, tags, dims, params, tb, jarof = {}, {}, {}, {}, [], {}
BIO = re.compile(r"^data/([^/]+)/worldgen/biome/(.+)\.json$")
TAG = re.compile(r"^data/([^/]+)/tags/worldgen/biome/(.+)\.json$")
DIM = re.compile(r"^data/([^/]+)/dimension/(.+)\.json$")
PAR = re.compile(r"^data/([^/]+)/worldgen/multi_noise_biome_source_parameter_list/(.+)\.json$")
def load(z, n):
    try: return json.loads(z.read(n).decode("utf-8", "replace"))
    except Exception: return None
for j in mc + jars:
    name = os.path.basename(j)
    try: z = zipfile.ZipFile(j)
    except Exception: continue
    names = z.namelist()
    for n in names:
        m = BIO.match(n)
        if m:
            bid = f"{m.group(1)}:{m.group(2)}"
            d = load(z, n) or {}
            biomes.setdefault(bid, {"jar": name, "temperature": d.get("temperature"), "downfall": d.get("downfall"),
                                    "precip": d.get("has_precipitation")})
            continue
        m = TAG.match(n)
        if m:
            d = load(z, n) or {}
            key = f"{m.group(1)}:{m.group(2)}"
            for v in d.get("values", []):
                v = v if isinstance(v, str) else v.get("id", "")
                tags.setdefault(key, set()).add(v)
            continue
        m = DIM.match(n)
        if m:
            d = load(z, n) or {}
            src = (d.get("generator") or {}).get("biome_source") or {}
            ids = set()
            if isinstance(src.get("biomes"), list):
                ids |= {b.get("biome") if isinstance(b, dict) else b for b in src["biomes"]}
            if isinstance(src.get("biome"), str): ids.add(src["biome"])
            dims[f"{m.group(1)}:{m.group(2)}"] = {"jar": name, "type": src.get("type"), "preset": src.get("preset"),
                                                 "biomes": sorted(i for i in ids if i)}
            continue
        m = PAR.match(n)
        if m:
            d = load(z, n) or {}
            ids = {b.get("biome") for b in (d.get("biomes") or []) if isinstance(b, dict)}
            params[f"{m.group(1)}:{m.group(2)}@{name}"] = sorted(i for i in ids if i)
    if any(n.endswith(".class") for n in names):
        hit = False
        for n in names:
            if n.endswith(".class") and ("region" in n.lower() or "biome" in n.lower() or "terrablender" in n.lower()):
                try:
                    if b"terrablender/api/Region" in z.read(n): hit = True; break
                except Exception: pass
        if hit: tb.append(name)
json.dump({"biomes": biomes, "tags": {k: sorted(v) for k, v in tags.items()}, "dimensions": dims,
           "parameter_lists": params, "terrablender_regions": tb}, open(out, "w"), indent=1)
print(len(biomes), "biomes;", len(dims), "dimensions;", len(params), "parameter lists;", len(tb), "TerraBlender region mods")
