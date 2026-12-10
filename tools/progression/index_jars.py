#!/usr/bin/env python3
"""Index every mod jar's content: items, blocks, entities, names, recipes, loot tables, tags, worldgen.
Usage: python3 index_jars.py OUT_DIR [--vanilla] JAR_OR_DIR...   Writes OUT_DIR/<jarstem>.json and OUT_DIR/index.tsv.
Structure pieces (.nbt) are listed by id (`structures_nbt`) and with the namespaced strings inside each
(`structure_strings`: loot tables, jigsaw pools, spawner mobs), which check_purpose.py reads (#1545).
A directory argument is a folder of jars, or a resource root (it holds assets/ or data/, as a source tree's
src/main/resources does), indexed as if it were a jar: that is how mods we build from source enter the index.
--vanilla also indexes Minecraft's client jar (vanilla's items, names, recipes and tags) and NeoForge's universal jar
(the `#c:` tags it defines, such as `c:glass_blocks/colorless`), found in the Gradle caches at the versions in
pack/pack.toml; index_pack.sh passes those jars explicitly instead. The whole pack's index: tools/progression/index_pack.sh."""
import sys, os, io, json, zipfile, re, glob
import tomllib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nbt_strings import nbt_ids

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

try:
    import tomllib
except ImportError:
    tomllib = None

class DirZip:
    """A resource root read like a jar."""
    def __init__(self, root):
        self.root = root
        self._names = [os.path.relpath(os.path.join(d, f), root).replace(os.sep, "/")
                       for d, _, fs in os.walk(root) for f in fs]

    def namelist(self):
        return self._names

    def read(self, n):
        with open(os.path.join(self.root, n), "rb") as f:
            return f.read()


def is_resource_root(d):
    return os.path.isdir(os.path.join(d, "assets")) or os.path.isdir(os.path.join(d, "data"))


def mods_toml(z):
    for n in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
        if n in z.namelist():
            raw = z.read(n).decode("utf-8", "replace")
            # Only the jar's own [[mods]] tables: a [[dependencies.x]] table also carries a modId, and reading those
            # listed every optional dependency (Cataclysm, Atmospheric, Mekanism...) as a mod the pack ships, so
            # recipes waiting on an absent mod read as live (#1403).
            try:
                own = tomllib.loads(raw).get("mods", [])
                return [{"id": m.get("modId"), "name": str(m.get("displayName", "")), "version": str(m.get("version", ""))}
                        for m in own if isinstance(m, dict) and m.get("modId")]
            except tomllib.TOMLDecodeError:
                raw = re.split(r'^\s*\[+\s*dependencies', raw, maxsplit=1, flags=re.M)[0]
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
        return json.loads(z.read(n).decode("utf-8-sig", "replace"))  # -sig: some jars (Goety) write a BOM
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
            if kind in ("recipes", "loot_tables", "advancements"):
                # 1.20's plural folders. 1.21 loads only recipe/, loot_table/ and advancement/, so these files are
                # dead; a jar that ships both trees (Goety 3.2.3) would otherwise have its live files overwritten
                out["legacy_data"] = out.get("legacy_data", 0) + 1
            elif kind == "recipe":
                out.setdefault("recipes", {})[rid] = loadjson(z, n)
            elif kind == "loot_table":
                out.setdefault("loot_tables", {})[rid] = loadjson(z, n)
            elif kind == "tags":
                d = loadjson(z, n) or {}
                tid = ns + ":" + "/".join(p[3:])[:-5]
                out.setdefault("tags", {})[tid] = d.get("values", [])
            elif kind == "worldgen" or (ns == "neoforge" and kind in ("biome_modifier",)) or kind in ("neoforge", "forge") or kind == "structure":
                out.setdefault("worldgen", {})[kind + "/" + rid] = loadjson(z, n)
            elif kind == "advancement":
                out["advancements"] = out.get("advancements", 0) + 1
            elif kind in ("data_maps",):
                out.setdefault("data_maps", {})[rid] = loadjson(z, n)
            else:
                out.setdefault("other_data", []).append(kind + "/" + rid)
                # Mantle's item-fluid transfers make and take items as recipes do, and Tinkers' fluid effects give a
                # fluid a use: both kept whole, by id without their folder, for world.py (#1624)
                if len(p) >= 5 and (kind, p[3]) in (("mantle", "fluid_transfer"), ("tinkering", "fluid_effects")):
                    out.setdefault(p[3], {})[ns + ":" + "/".join(p[4:])[:-5]] = loadjson(z, n)
        elif len(p) >= 4 and p[0] == "data" and p[2] in ("structure", "structures") and n.endswith(".nbt"):
            piece = p[1] + ":" + "/".join(p[3:])[:-4]
            out.setdefault("structures_nbt", []).append(piece)
            # what the piece holds (loot tables, jigsaw pools, spawner mobs), so the purpose audit can look inside
            # pieces it finds in no jar it reads: Minecraft's own, a jar inside a jar (#1545)
            out.setdefault("structure_strings", {})[piece] = sorted(nbt_ids(z.read(n)))

def vanilla_jars():
    """Minecraft's client jar and NeoForge's universal jar at the pack's versions, from the Gradle caches."""
    pack = open(os.path.join(ROOT, "pack/pack.toml"), encoding="utf-8").read()
    mc, neo = (re.search(rf'^{k}\s*=\s*"([^"]+)"', pack, re.M).group(1) for k in ("minecraft", "neoforge"))
    caches = os.path.expanduser("~/.gradle/caches")
    found = []
    for pattern in (f"neoformruntime/artifacts/minecraft_{mc}_client.jar",
                    f"modules-2/files-2.1/net.neoforged/neoforge/{neo}/*/neoforge-{neo}-universal.jar"):
        hits = sorted(glob.glob(os.path.join(caches, pattern)))
        if not hits:
            sys.exit(f"--vanilla: no {pattern} under {caches} (build any of our mods once to fetch it)")
        found.append(hits[0])
    return found


def main():
    args = sys.argv[1:]
    outdir = args.pop(0); os.makedirs(outdir, exist_ok=True)
    jars = []
    if "--vanilla" in args:
        args.remove("--vanilla")
        jars += vanilla_jars()
    for a in args:
        if os.path.isdir(a) and not is_resource_root(a):
            jars += [os.path.join(a, f) for f in sorted(os.listdir(a)) if f.endswith(".jar")]
        else:
            jars.append(a)
    rows = []
    for j in jars:
        src = os.path.isdir(j)
        # a resource root is named by its path below mods/ (tide/src/main/resources), so roots of one mod don't collide
        name = re.sub(r"^.*?/mods/", "", os.path.abspath(j)) + "/" if src else os.path.basename(j)
        out = {"jar": name}
        try:
            index(DirZip(j) if src else zipfile.ZipFile(j), out, j)
        except Exception as e:
            out["errors"] = [str(e)]
        stem = name.strip("/") if src else os.path.basename(j)[:-4]
        with open(os.path.join(outdir, re.sub(r"[^A-Za-z0-9._+-]", "_", stem) + ".json"), "w") as f:
            json.dump(out, f, separators=(",", ":"), sort_keys=True)
        ids = ",".join(m["id"] for m in out.get("mods", []) if m.get("id"))
        rows.append("\t".join(map(str, [out["jar"], ids, len(out.get("items", [])), len(out.get("blocks", [])),
            len(out.get("recipes", {})), len(out.get("loot_tables", {})), len(out.get("tags", {})),
            len(out.get("worldgen", {})), len([k for k in out.get("lang", {}) if k.startswith("entity.")]), len(out.get("jarjar", {}))])))
    with open(os.path.join(outdir, "index.tsv"), "w") as f:
        f.write("jar\tmodids\titems\tblocks\trecipes\tloot\ttags\tworldgen\tentities\tjarjar\n" + "\n".join(rows) + "\n")

main()
