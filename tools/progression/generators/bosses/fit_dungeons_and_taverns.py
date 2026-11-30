#!/usr/bin/env python3
"""Fit Dungeons and Taverns (namespace nova_structures, v4.4.4) into the act rings and the loot rules (#569).

    python3 -I tools/progression/generators/bosses/fit_dungeons_and_taverns.py --jar DIR --index IDX [--plan]

DIR is the unzipped dungeons-and-taverns jar; IDX a content index (tools/progression/index_pack.sh), read for the
pack's biome tags. --plan prints each structure's act, ring and tables and writes nothing. Otherwise writes, under
datapacks/exile-progression/data/ (re-runnable; it owns every file it lists in fit_dungeons_and_taverns.json):
  - structure sets: duplicates of our own structures removed (frequency 0 when a set has nothing left), and the two
    underground camps thinned (finite early);
  - ring floors: a biome tag of the structure's own biomes from its floor ring outward, and the structure pointed at
    it, for every structure whose fight or loot belongs past the ring its biomes would first put it in;
  - the loot tables tools/progression/structure_loot.py leaves alone (it grades every chest, pot, archaeology and
    spawner table by the ring the chest stands in, D&T's 19 new minecraft: paths too): mob equipment emptied, as the
    vanilla family does; keys, special items and mob drops by gen_loot.py's rules at their structure's act (no
    vanilla gear, emeralds to the act's coin, no XP bottles, enchantments stripped), written only when they change;
  - docs/progression/ledger/bosses.csv: the nova_structures rows (replaced in place).
How an act is found: a structure's earliest ring (mods/exile-wilderness/.../rings/overworld.json) by its biomes, its
floor if it has one, the Nether at 4 and the End at 8. A table takes the lowest act of the live structures whose
templates (walked through their jigsaw pools) or tables reach it.
"""
import copy, glob, gzip, io, json, os, re, struct, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, HERE)
import gen_loot as G  # noqa: E402  (rules only)
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import structure_loot as SL  # noqa: E402  (the one writer of structure tables; we take only what it leaves)
from ledger_rows import upsert  # noqa: E402

NS = "nova_structures"
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/bosses.csv")
REPORT = os.path.join(HERE, "fit_dungeons_and_taverns.json")
RINGS = json.load(open(os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json")))
RNAME = [r["name"].capitalize() for r in RINGS["rings"]]
RING_ACT = [0, 1, 3, 5, 7]  # the first act of each ring (the rings file's comment)
BAND = ["1-5", "5-12", "12-20", "20-28", "28-36", "36-45", "45-55", "55-65", "65-75"]
CMT = "Dungeons and Taverns fit (#569; tools/progression/generators/bosses/fit_dungeons_and_taverns.py): "

# ------------------------------------------------------------------------------------------------ policy
W = "structure:exile_wilderness:"
CUT = {}  # structure -> (replaced_by, why)
for ids, rep, why in [
    ("village_birch village_jungle village_swamp", "structure:minecraft:village_plains",
     "villages are Commons' (#44, #131): exile-world's villages set lists only vanilla's until settlements generate"),
    ("well_spruce well_birch well_dark_oak well_jungle well_oak well_savana", W + "old_well",
     "a well: the wayside Old Well does the job (one structure per job)"),
    ("mangrove_witch_hut", W + "hedge_hut", "a witch hut: the Hedge House rebuilt the swamp hut (#157)"),
    ("remnant_bee_keeper", W + "apiary", "an apiary: the wayside Apiary, with live bees"),
]:
    for i in ids.split():
        CUT[f"{NS}:{i}"] = (rep, why)

# sets switched off whole: D&T's second set of vanilla mesa mineshafts beside its badlands outpost (60/12 chunks)
# repeats the mineshaft job, which YUNG's Better Mineshafts holds until the Old Workings rebuild (docs/worldgen.md)
SET_OFF = {"badlands_miner_outpost_mineshafts": "structure:bettermineshafts:*"}
# floor ring index and act, for structures whose fight belongs past the ring their biomes would first allow
FLOOR = {
    "shrine_combat_tier_1": (1, 1), "shrine_combat_tier_2": (1, 2), "shrine_combat_tier_3": (2, 3),
    "shrine_combat_tier_4": (2, 4), "shrine_combat_tier_5": (3, 5), "shrine_tower": (1, 2),
    "illager_camp": (1, 1), "illager_hideout": (1, 2), "illager_manor": (1, 2), "witch_villa": (1, 2),
    "creeping_crypt": (1, 2), "toxic_lair": (2, 3), "badlands_miner_outpost": (2, 3),
    "stray_fort": (3, 5), "lone_citadel": (3, 5),
}
# under water or under ground: oceans, rivers and caves pass every ring, so a biome floor cannot hold them. Act set
# here; the loot is held to it. The trident trial monument is a deep-ocean trial (drowned, guardians, a boss key),
# reached only with water breathing and a way down: Act 3, the Frontier's prismarine act (DESIGN-CALLS).
WET = {"trident_trial_monument": 3, "conduit_ruin": 1, "undead_crypt": 1, "underground_house": 1, "deepslate_camp": 1,
       "bunker": 1}
NETHER5 = {"nether_keep", "piglin_donjon"}  # the Nether's keyed boss forts: Act 5 with the Nether rework
DIM_ACT = {"nether": 4, "end": 8}
# spreads thinned: an underground camp or house every 15 to 20 chunks under every ring is an endless Act 1 supply
SPREAD = {"deepslate_camp": (40, 16), "underground_house": (40, 16)}
TRADER_WORDS = ("tavern", "remnant")  # taverns and remnant towns keep villagers and a quest trader (emeralds: #619)

# ------------------------------------------------------------------------------------------------ reading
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


def nbt(buf):
    f = io.BytesIO(buf)
    def u(fmt): return struct.unpack(">" + fmt, f.read(struct.calcsize(fmt)))[0]
    def s(): return f.read(u("H")).decode("utf8", "replace")
    def pay(t):
        if t in (1, 2, 3, 4, 5, 6): return u("bhiqfd"[t - 1])
        if t == 7: f.read(u("i")); return None
        if t == 8: return s()
        if t == 9:
            et, n = u("b"), u("i"); return [pay(et) for _ in range(n)]
        if t == 10:
            d = {}
            while (tt := u("b")) != 0:
                k = s(); d[k] = pay(tt)
            return d
        if t in (11, 12): f.read((4 if t == 11 else 8) * u("i")); return None
        raise ValueError(t)
    t = u("b"); s(); return pay(t)


def scan_template(path):
    """A template's chest loot tables and the jigsaw pools it opens."""
    raw = open(path, "rb").read()
    try:
        raw = gzip.decompress(raw)
    except OSError:
        pass
    loot, pools = set(), set()
    def walk(o):
        if isinstance(o, dict):
            for k in ("LootTable", "loot_table", "items_to_drop_when_ominous"):
                if isinstance(o.get(k), str): loot.add(o[k])
            for x in o.get("loot_tables_to_eject") or []:  # trial spawner rewards
                if isinstance(x, dict) and isinstance(x.get("data"), str): loot.add(x["data"])
            if isinstance(o.get("pool"), str): pools.add(o["pool"])
            for v in o.values(): walk(v)
        elif isinstance(o, list):
            for v in o: walk(v)
    walk(nbt(raw).get("blocks", []))
    return loot, pools


def lenient(path):
    """The jar's JSON as Minecraft's lenient reader takes it: a few files carry trailing commas or a bare id."""
    s = re.sub(r",(\s*[}\]])", r"\1", open(path, encoding="utf-8").read())
    try:
        return json.loads(s)
    except ValueError:
        return json.loads(re.sub(r'(:\s*)(?!true\b|false\b|null\b)([A-Za-z_][\w:/.-]*)(\s*[,}\]])', r'\1"\2"\3', s))


class Jar:
    def __init__(s, root):
        s.root = os.path.join(root, "data")
        s.tables = {}
        for f in glob.glob(os.path.join(s.root, "*/loot_table/**/*.json"), recursive=True):
            ns, rest = os.path.relpath(f, s.root).split("/loot_table/", 1)
            s.tables[f"{ns}:{rest[:-5]}"] = lenient(f)
        cache = os.path.join(root, ".exile_template_scan2.json")  # scanning 3,300 templates is slow: kept beside the jar
        if os.path.exists(cache):
            s.templates = {k: (set(a), set(b)) for k, (a, b) in json.load(open(cache)).items()}
        else:
            s.templates = {}
            for f in glob.glob(os.path.join(s.root, "*/structure/**/*.nbt"), recursive=True):
                ns, rest = os.path.relpath(f, s.root).split("/structure/", 1)
                s.templates[f"{ns}:{rest[:-4]}"] = scan_template(f)
            json.dump({k: (sorted(a), sorted(b)) for k, (a, b) in s.templates.items()}, open(cache, "w"))
    def wg(s, kind, rid):
        ns, p = rid.split(":", 1)
        f = os.path.join(s.root, ns, "worldgen", kind, p + ".json")
        return lenient(f) if os.path.exists(f) else None
    def ids(s, kind):
        out = []
        for f in glob.glob(os.path.join(s.root, "*/worldgen", kind, "**/*.json"), recursive=True):
            ns, rest = os.path.relpath(f, s.root).split(f"/worldgen/{kind}/", 1)
            out.append(f"{ns}:{rest[:-5]}")
        return sorted(out)
    def reach(s, start_pool):
        """Every template a jigsaw structure can place, walked pool to template to the pools its jigsaws open."""
        seen, todo, tpls = set(), [start_pool], set()
        while todo:
            pid = todo.pop()
            if pid in seen: continue
            seen.add(pid)
            pool = s.wg("template_pool", pid) or {}
            def el(e):
                if "elements" in e:
                    for x in e["elements"]: el(x)
                elif isinstance(e.get("location"), str):
                    t = e["location"] if ":" in e["location"] else "minecraft:" + e["location"]
                    if t not in tpls:
                        tpls.add(t)
                        todo.extend(s.templates.get(t, (set(), set()))[1])
            for e in pool.get("elements", []): el(e.get("element", {}))
            if pool.get("fallback"): todo.append(pool["fallback"])
        return tpls


# ------------------------------------------------------------------------------------------------ rings and acts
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


def plan(jar, rings):
    sets = defaultdict(list)
    for sid in jar.ids("structure_set"):
        for e in jar.wg("structure_set", sid)["structures"]:
            sets[e["structure"]].append(sid)
    pol = {}
    for sid in jar.ids("structure"):
        st = jar.wg("structure", sid)
        name = sid.split(":", 1)[1]
        bs = rings.biomes(st.get("biomes", []))
        land = {b for b in bs if not rings.wet(b)}
        rs = {rings.ring(b) for b in (land or bs)}
        ints = sorted(r for r in rs if isinstance(r, int))
        dim = "end" if "end" in rs else "nether" if "nether" in rs else None
        floor = None
        if name in FLOOR:
            floor, act = FLOOR[name]
            where = f"{RNAME[floor]} ring and out"
        elif name in WET:
            act, where = WET[name], "under water or ground, every ring"
        elif dim:
            act, where = (5 if name in NETHER5 else DIM_ACT[dim]), dim.capitalize()
        elif ints:
            act, where = RING_ACT[ints[0]], f"from the {RNAME[ints[0]]} ring"
        else:
            act, where = 1, "nowhere (no biomes)"
        tpls = jar.reach(st["start_pool"]) if st.get("start_pool") else set()
        loot = set().union(set(), *(jar.templates.get(t, (set(), set()))[0] for t in tpls))
        pol[sid] = {"act": act, "floor": floor, "where": where, "biomes": bs, "rings": sorted(map(str, rs)),
                    "sets": sets.get(sid, []), "cut": CUT.get(sid), "loot": sorted(loot), "st": st,
                    "live": bool(sets.get(sid)) and sid not in CUT}
    return pol


def nested(t):
    out = set()
    def walk(o):
        if isinstance(o, dict):
            if o.get("type", "").endswith("loot_table") and isinstance(o.get("value"), str): out.add(o["value"])
            for v in o.values(): walk(v)
        elif isinstance(o, list):
            for v in o: walk(v)
    walk(t)
    return out


def table_acts(jar, pol):
    act, src = {}, {}
    for sid, p in pol.items():
        if not p["live"]: continue
        for t in p["loot"]:
            if t in jar.tables and act.get(t, 99) > p["act"]:
                act[t], src[t] = p["act"], sid
    for _ in range(6):  # a table reached from another takes the lowest act that reaches it
        for t in list(act):
            for n in nested(jar.tables[t]):
                if n in jar.tables and act.get(n, 99) > act[t]:
                    act[n], src[n] = act[t], "via " + t
    for sid, p in pol.items():  # tables of cut or unplaced structures: their own structure's act
        for t in p["loot"]:
            if t in jar.tables and t not in act:
                act[t], src[t] = p["act"], sid + " (cut)"
    for t in jar.tables:  # unreached: the structure its path names, else its dimension, else Act 1, the safe floor
        if t in act: continue
        path = t.split(":", 1)[1]
        named = [(p["act"], s) for s, p in pol.items() if p["live"] and s.split(":", 1)[1] in path]
        named = named or [(p["act"], s) for s, p in pol.items() if p["live"] and
                          any(seg and seg in s.split(":", 1)[1] for seg in path.split("/")[1:2])]
        if named:
            act[t], src[t] = min(named)[0], "named for " + min(named)[1]
        elif "nether" in path or "keep" in path:
            act[t], src[t] = DIM_ACT["nether"], "a Nether table"
        elif "end_" in path:
            act[t], src[t] = DIM_ACT["end"], "an End table"
        else:
            act[t], src[t] = 1, "unreached"
    return act, src


# ------------------------------------------------------------------------------------------------ writing
WRITTEN = []


def write(rel, obj):
    full = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    WRITTEN.append(os.path.relpath(full, ROOT))


def write_worldgen(jar, pol, rings):
    for sid in jar.ids("structure_set"):
        if not sid.startswith(NS + ":"): continue
        s = jar.wg("structure_set", sid)
        name = sid.split(":", 1)[1]
        ents = s["structures"]
        cuts = [e["structure"] for e in ents if e["structure"] in CUT]
        spread = SPREAD.get(name)
        if not cuts and not spread and name not in SET_OFF: continue
        o = copy.deepcopy(s)
        notes = []
        keep = [e for e in ents if e["structure"] not in CUT]
        if cuts and keep:
            o["structures"] = keep; notes.append("removed " + ", ".join(cuts) + " (duplicates; see the ledger's replaced_by)")
        elif cuts:
            o["placement"]["frequency"] = 0.0; notes.append("every structure in it is cut; frequency 0 keeps the set valid")
        if name in SET_OFF:
            o["placement"]["frequency"] = 0.0
            notes.append(f"off: extra vanilla mesa mineshafts repeat the mineshaft job ({SET_OFF[name]})")
        if spread:
            was = (o["placement"]["spacing"], o["placement"]["separation"])
            o["placement"]["spacing"], o["placement"]["separation"] = spread
            notes.append(f"thinned from {was[0]}/{was[1]} to {spread[0]}/{spread[1]} chunks (finite early)")
        write(f"{NS}/worldgen/structure_set/{name}.json", {"_comment": CMT + "; ".join(notes) + ".", **o})
    for sid, p in pol.items():
        if p["floor"] is None or p["cut"]: continue
        ns, path = sid.split(":", 1)
        keep = sorted(b for b in p["biomes"] if not rings.wet(b) and isinstance(rings.ring(b), int) and rings.ring(b) >= p["floor"])
        p["floor_biomes"] = len(keep)
        tag = f"exile_ring/{path}"
        write(f"{ns}/tags/worldgen/biome/{tag}.json", {
            "_comment": CMT + f"{sid}'s own biomes from the {RNAME[p['floor']]} ring outward (Act {p['act']}); optional "
                        "entries, so a biome a run lacks never breaks the load.",
            "replace": True, "values": [{"id": b, "required": False} for b in keep]})
        was = p["st"]["biomes"] if isinstance(p["st"]["biomes"], str) else "a biome list"
        write(f"{ns}/worldgen/structure/{path}.json", {
            "_comment": CMT + f"ring floor: the {RNAME[p['floor']]} ring and out (Act {p['act']}); was {was}.",
            **dict(p["st"], biomes=f"#{ns}:{tag}")})


def write_loot(jar, tact, tsrc):
    stats = defaultdict(int)
    for tid, tbl in sorted(jar.tables.items()):
        ns, path = tid.split(":", 1)
        a = tact[tid]
        if SL.is_structure_table(path, tbl):  # chests, pots, archaeology, spawners: structure_loot.py grades them by ring
            stats["left to structure_loot.py"] += 1
            continue
        if path.startswith("equipment/"):
            out = {"_comment": CMT + "mob equipment emptied: no vanilla gear (rule 6), as the vanilla family does for "
                               "trial chambers.", "type": tbl.get("type", "minecraft:equipment"), "pools": []}
            stats["equipment emptied"] += 1
        else:
            ctx = G.Ctx(a, tid)
            new = G.rewrite_table(tbl, ctx)
            strip_components(new, ctx)
            if new == tbl: continue
            for c in set(ctx.changes): stats[c.split(" ")[0]] += 1
            out = {"_comment": CMT + f"Act {a} ({tsrc[tid]}): no vanilla gear, emeralds to coins, no XP bottles, "
                               "enchantments stripped, later-act items to this act's materials.", **new}
        write(f"{ns}/loot_table/{path}.json", out)
        stats["tables"] += 1
    return dict(stats)


def strip_components(tbl, ctx):
    """gen_loot replaces gear, so trims and attribute modifiers can only be left on non-gear: drop them anyway."""
    def walk(o):
        if isinstance(o, dict):
            for f in o.get("functions", []):
                c = f.get("components") if f.get("function", "").endswith("set_components") else None
                for k in ("minecraft:trim", "minecraft:attribute_modifiers", "minecraft:enchantments",
                          "minecraft:stored_enchantments"):
                    if c and k in c:
                        del c[k]; ctx.changes.append("component " + k)
            if "functions" in o:
                o["functions"] = [f for f in o["functions"] if not (f.get("function", "").endswith("set_components")
                                                                   and not f.get("components"))]
                if not o["functions"]: del o["functions"]
            for v in o.values(): walk(v)
        elif isinstance(o, list):
            for v in o: walk(v)
    walk(tbl)


# ------------------------------------------------------------------------------------------------ ledger
def title(sid):
    return sid.split(":", 1)[1].replace("_", " ").capitalize()


# Ledger calls made by hand on rows this fitter writes: they win over what it would write (#1041).
HAND = {f"structure:{NS}:{p}": dict(gate="ocean/underground, every ring, levels 5-12", change="hook", mechanism="core-hook",
                                    notes="oceans and caves pass the ring filter: every ring, loot held to Act 1 (hook 3)")
        for p in ("deepslate_camp", "undead_crypt", "underground_house")}


def ledger(pol, tact, stats):
    """Its structure and loot rows, replaced in place; rows under nova_structures it doesn't write (the traders,
    functions, enchantment) stay, and a structure the jar no longer has loses its row (#1041)."""
    new = []
    def row(**kw):
        new.append(dict(kw, mod=NS, **HAND.get(kw["item"], {})))
    for sid, p in sorted(pol.items()):
        if sid.startswith("minecraft:"):  # D&T's biome override of a vanilla village: the vanilla family's row
            continue
        if p["cut"]:
            row(item=f"structure:{sid}", name=title(sid), kind="structure", act="-", gate=p["where"], change="cut",
                mechanism="datapack", replaced_by=p["cut"][0], notes=p["cut"][1])
            continue
        notes, change, mech = [], "loot", "datapack"
        if p["floor"] is not None:
            change = "worldgen"
            notes.append(f"ring floor: biome tag {NS}:exile_ring/{sid.split(':', 1)[1]} ({p.get('floor_biomes', 0)} biomes)")
        if sid.split(":", 1)[1] in SPREAD:
            change = "worldgen"; notes.append("spread thinned to %d/%d chunks" % SPREAD[sid.split(':', 1)[1]])
        if sid.split(":", 1)[1] in WET:
            notes.append("water or underground: every ring, act held by its loot (DESIGN-CALLS)")
        if not p["sets"]:
            notes.append("in no structure set: never generates")
        if sid == f"{NS}:badlands_miner_outpost":
            notes.append("its companion set of vanilla mesa mineshafts is off (YUNG's Better Mineshafts do that job)")
        if any(w in sid for w in TRADER_WORDS):
            notes.append("villagers sell for emeralds until Commons trades reach them (#619)")
        notes.append("templates still place cut stations and blocks (#620); Lens tour deferred to #632")
        row(item=f"structure:{sid}", name=title(sid), kind="structure", act=str(p["act"]),
            gate=f"{p['where']}, levels {BAND[min(p['act'], 8)]}", change=change, mechanism=mech, notes="; ".join(notes))
    n = sum(1 for f in WRITTEN if "/loot_table/" in f)
    row(item=f"loot:{NS}:*", name="Dungeons and Taverns chests, vaults, pots, archaeology, keys and mob gear", kind="loot",
        act="0", gate="by the ring or dimension each chest stands in", change="loot", mechanism="datapack",
        notes="chests, pots, archaeology and trial spawners graded by ring by tools/progression/structure_loot.py; "
              f"fit_dungeons_and_taverns.py empties the mob equipment and rewrites keys and mob drops ({n} tables)")
    row(item="loot:minecraft:chests/illager_mansion/*", name="Dungeons and Taverns' new minecraft: tables (manor, its "
        "fortress pieces, jungle and swamp houses, ruins)", kind="loot", act="1", gate="by the ring each chest stands in",
        change="loot", mechanism="datapack", notes="19 new paths, none colliding with the vanilla family's tables; "
        "graded by structure_loot.py (its Nether glob takes nether_fortress/*)")
    upsert(LEDGER, new, owned=lambda r: r["mod"] == NS and r["item"].startswith(f"structure:{NS}:"))
    return len(new)


def main(argv):
    if "--jar" not in argv or "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    jar = Jar(argv[argv.index("--jar") + 1])
    rings = Rings(*load_index_biomes(argv[argv.index("--index") + 1]))
    pol = plan(jar, rings)
    tact, tsrc = table_acts(jar, pol)
    if "--plan" in argv:
        for sid, p in sorted(pol.items()):
            print(f"{sid:50} act {p['act']} {'CUT ' if p['cut'] else ''}{p['where']:38} rings {','.join(p['rings']):12} "
                  f"biomes {len(p['biomes']):3} tables {len(p['loot'])} sets {','.join(x.split(':')[1] for x in p['sets'])}")
        for t in sorted(tact): print(f"  {t:60} act {tact[t]}  {tsrc[t]}")
        return 0
    old = json.load(open(REPORT)).get("written", []) if os.path.exists(REPORT) else []
    for f in old:  # a rerun owns its files: drop the ones this run no longer writes
        if os.path.exists(os.path.join(ROOT, f)): os.remove(os.path.join(ROOT, f))
    write_worldgen(jar, pol, rings)
    stats = write_loot(jar, tact, tsrc)
    n = ledger(pol, tact, stats)
    json.dump({"written": sorted(set(WRITTEN)), "loot": stats, "table_acts": tact,
               "structures": {s: {"act": p["act"], "floor": p["floor"], "where": p["where"], "cut": bool(p["cut"])}
                              for s, p in sorted(pol.items())}}, open(REPORT, "w"), indent=1, sort_keys=True)
    print(f"{len(set(WRITTEN))} files, {n} ledger rows; loot {stats}; report {os.path.relpath(REPORT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
