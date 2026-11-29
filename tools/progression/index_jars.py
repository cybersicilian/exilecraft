#!/usr/bin/env python3
"""Index every mod jar's content: items, blocks, entities, names, recipes, loot tables, tags, worldgen.
Usage: python3 index_jars.py OUT_DIR JAR_OR_DIR...   Writes OUT_DIR/<jarstem>.json and OUT_DIR/index.tsv."""
import sys, os, io, json, zipfile, re

try:
    import tomllib
except ImportError:
    tomllib = None

def mods_toml(z):
    for n in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
        if n in z.namelist():
            raw = z.read(n).decode("utf-8", "replace")
            ids = re.findall(r'modId\s*=\s*"([^"]+)"', raw)
            vers = re.findall(r'version\s*=\s*"([^"]+)"', raw)
            names = re.findall(r'displayName\s*=\s*"([^"]+)"', raw)
            return [{"id": i, "name": names[k] if k < len(names) else "", "version": vers[k] if k < len(vers) else ""} for k, i in enumerate(ids)]
    if "fabric.mod.json" in z.namelist():
        try:
            d = json.loads(z.read("fabric.mod.json"))
            return [{"id": d.get("id"), "name": d.get("name", ""), "version": d.get("version", "")}]
        except Exception:
            pass
    return []

def loadjson(z, n):
    try:
        return json.loads(z.read(n).decode("utf-8", "replace"))
    except Exception:
        return None

def index(z, out, src):
    out.setdefault("mods", []).extend(mods_toml(z))
    for n in z.namelist():
        if n.endswith("/"):
            continue
        p = n.split("/")
        if n.startswith("META-INF/jarjar/") and n.endswith(".jar"):
            try:
                inner = zipfile.ZipFile(io.BytesIO(z.read(n)))
                sub = {}
                index(inner, sub, n)
                out.setdefault("jarjar", {})[os.path.basename(n)] = sub
            except Exception as e:
                out.setdefault("errors", []).append(f"{n}: {e}")
            continue
        if len(p) >= 4 and p[0] == "assets" and p[2] == "lang" and p[3] == "en_us.json":
            d = loadjson(z, n) or {}
            lang = out.setdefault("lang", {})
            for k, v in d.items():
                if k.count(".") >= 2 and k.split(".")[0] in ("item", "block", "entity", "effect", "enchantment", "biome", "fluid", "fluid_type") and k.count(".") == 2:
                    lang[k] = v
            continue
        if len(p) >= 5 and p[0] == "assets" and p[2] == "models" and p[3] == "item" and n.endswith(".json"):
            out.setdefault("items", []).append(p[1] + ":" + "/".join(p[4:])[:-5]); continue
        if len(p) >= 4 and p[0] == "assets" and p[2] == "blockstates" and n.endswith(".json"):
            out.setdefault("blocks", []).append(p[1] + ":" + "/".join(p[3:])[:-5]); continue
        if len(p) >= 4 and p[0] == "data" and n.endswith(".json"):
            ns, kind = p[1], p[2]
            rid = ns + ":" + "/".join(p[3:])[:-5]
            if kind in ("recipe", "recipes"):
                out.setdefault("recipes", {})[rid] = loadjson(z, n)
            elif kind in ("loot_table", "loot_tables"):
                out.setdefault("loot_tables", {})[rid] = loadjson(z, n)
            elif kind == "tags":
                d = loadjson(z, n) or {}
                tid = ns + ":" + "/".join(p[3:])[:-5]
                out.setdefault("tags", {})[tid] = d.get("values", [])
            elif kind == "worldgen" or (ns == "neoforge" and kind in ("biome_modifier",)) or kind in ("neoforge", "forge") or kind == "structure":
                out.setdefault("worldgen", {})[kind + "/" + rid] = loadjson(z, n)
            elif kind in ("advancement", "advancements"):
                out["advancements"] = out.get("advancements", 0) + 1
            elif kind in ("data_maps",):
                out.setdefault("data_maps", {})[rid] = loadjson(z, n)
            else:
                out.setdefault("other_data", []).append(kind + "/" + rid)
        elif len(p) >= 4 and p[0] == "data" and p[2] in ("structure", "structures") and n.endswith(".nbt"):
            out.setdefault("structures_nbt", []).append(p[1] + ":" + "/".join(p[3:])[:-4])

def main():
    outdir = sys.argv[1]; os.makedirs(outdir, exist_ok=True)
    jars = []
    for a in sys.argv[2:]:
        if os.path.isdir(a):
            jars += [os.path.join(a, f) for f in sorted(os.listdir(a)) if f.endswith(".jar")]
        else:
            jars.append(a)
    rows = []
    for j in jars:
        out = {"jar": os.path.basename(j)}
        try:
            index(zipfile.ZipFile(j), out, j)
        except Exception as e:
            out["errors"] = [str(e)]
        stem = os.path.basename(j)[:-4]
        with open(os.path.join(outdir, re.sub(r"[^A-Za-z0-9._+-]", "_", stem) + ".json"), "w") as f:
            json.dump(out, f, separators=(",", ":"), sort_keys=True)
        ids = ",".join(m["id"] for m in out.get("mods", []) if m.get("id"))
        rows.append("\t".join(map(str, [out["jar"], ids, len(out.get("items", [])), len(out.get("blocks", [])),
            len(out.get("recipes", {})), len(out.get("loot_tables", {})), len(out.get("tags", {})),
            len(out.get("worldgen", {})), len([k for k in out.get("lang", {}) if k.startswith("entity.")]), len(out.get("jarjar", {}))])))
    with open(os.path.join(outdir, "index.tsv"), "w") as f:
        f.write("jar\tmodids\titems\tblocks\trecipes\tloot\ttags\tworldgen\tentities\tjarjar\n" + "\n".join(rows) + "\n")

main()
