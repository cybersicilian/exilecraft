"""Scan structure NBT templates of the four structure jars with a small NBT reader: per template, its loot tables,
the jigsaw pools it names, entity ids (with whether they carry trade Offers), and block entities with fixed items."""
import os
HERE = os.path.dirname(os.path.abspath(__file__))                       # working files (nbt.json, inventory.json, rows.csv)
REPO = os.path.abspath(os.path.join(HERE, "../../../../.."))
JAR_DIR = os.environ.get("PACK_JARS", os.path.join(REPO, "pack-run/client/mods"))   # the installed pack's jars
IDXD = os.environ.get("PACK_INDEX", os.path.join(REPO, "pack-run/content-index"))  # tools/progression/index_pack.sh output
import zipfile, gzip, struct, json, io
JARS = {"nova_structures": "dungeons-and-taverns-v4.4.4.jar", "trek": "trek-B0.6.2.jar", "explorify": "Explorify v1.6.6.mod.jar",
        "mvs": "MoogsVoyagerStructures-universal-1.21-5.1.3.jar"}

def read(buf):
    f = io.BytesIO(buf)
    def u(fmt): return struct.unpack(">" + fmt, f.read(struct.calcsize(fmt)))[0]
    def s(): n = u("H"); return f.read(n).decode("utf8", "replace")
    def payload(t):
        if t == 1: return u("b")
        if t == 2: return u("h")
        if t == 3: return u("i")
        if t == 4: return u("q")
        if t == 5: return u("f")
        if t == 6: return u("d")
        if t == 7: n = u("i"); f.read(n); return None
        if t == 8: return s()
        if t == 9:
            et = u("b"); n = u("i"); return [payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                tt = u("b")
                if tt == 0: return d
                k = s(); d[k] = payload(tt)
        if t == 11: n = u("i"); f.read(4 * n); return None
        if t == 12: n = u("i"); f.read(8 * n); return None
        raise ValueError(t)
    t = u("b"); s(); return payload(t)

def walk(o, fn):
    fn(o)
    if isinstance(o, dict):
        for v in o.values(): walk(v, fn)
    elif isinstance(o, list):
        for v in o: walk(v, fn)

out = {}
for ns, jar in JARS.items():
    z = zipfile.ZipFile(f"{JAR_DIR}/{jar}")
    res = {}
    for n in z.namelist():
        if not n.endswith(".nbt") or "/structure/" not in n or not n.startswith("data/"):
            continue
        raw = z.read(n)
        try: raw = gzip.decompress(raw)
        except Exception: pass
        try: root = read(raw)
        except Exception as e:
            print("unreadable", n, e); continue
        tid = n.split("data/", 1)[1].replace("/structure/", ":", 1)[:-4]
        info = {"loot": set(), "pools": set(), "entities": set(), "traders": 0, "fixed_items": set(), "spawners": set(), "blocks": set()}
        pal = root.get("palette") or (root.get("palettes") or [[]])[0]
        for p in pal or []:
            info["blocks"].add(p.get("Name"))
        def fn(o):
            if isinstance(o, dict):
                for lk in ("LootTable", "loot_table", "override_loot_table_to_display"):
                    if isinstance(o.get(lk), str): info["loot"].add(o[lk])
                for lk in ("loot_tables_to_eject",):
                    for x in o.get(lk) or []:
                        if isinstance(x, dict) and isinstance(x.get("data"), str): info["loot"].add(x["data"])
                if isinstance(o.get("pool"), str): info["pools"].add(o["pool"])
                if isinstance(o.get("id"), str) and "Pos" in o and "Rotation" in o:
                    info["entities"].add(o["id"])
                    if "Offers" in o: info["traders"] += 1
                if isinstance(o.get("Items"), list) and "LootTable" not in o:
                    for it in o["Items"]:
                        if isinstance(it, dict) and isinstance(it.get("id"), str): info["fixed_items"].add(it["id"])
                for k in ("Item", "HandItems", "ArmorItems"):
                    v = o.get(k)
                    for it in (v if isinstance(v, list) else [v]):
                        if isinstance(it, dict) and isinstance(it.get("id"), str): info["fixed_items"].add(it["id"])
                if isinstance(o.get("spawn_data"), dict) or isinstance(o.get("SpawnData"), dict):
                    sd = o.get("spawn_data") or o.get("SpawnData")
                    e = sd.get("entity", sd)
                    if isinstance(e, dict) and isinstance(e.get("id"), str): info["spawners"].add(e["id"])
                if isinstance(o.get("spawn_potentials"), list) or isinstance(o.get("SpawnPotentials"), list): pass
        for b in root.get("blocks", []):
            if "nbt" in b: walk(b["nbt"], fn)
        for e in root.get("entities", []):
            nb = e.get("nbt", {})
            if isinstance(nb.get("id"), str):
                info["entities"].add(nb["id"])
                if "Offers" in nb: info["traders"] += 1
            walk(nb, fn)
        res[tid] = {k: (sorted(x for x in v if x) if isinstance(v, set) else v) for k, v in info.items()}
    out[ns] = res
json.dump(out, open(f"{HERE}/nbt.json", "w"))
print({k: len(v) for k, v in out.items()})
