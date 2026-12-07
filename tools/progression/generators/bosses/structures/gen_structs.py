#!/usr/bin/env python3
"""Bosses family, structure mods (Dungeons and Taverns, Explorify, Trek, Moog's Voyager Structures), 2026-11-29.

Reads inventory.json and nbt.json (beside this script, from inventory.py and scan_nbt.py) and the content index, then:
  1. decides each structure's act, change and replacement (POLICY below),
  2. writes structure_set overrides in the mods' namespaces (cut entries removed; frequency 0.0 when every entry is cut),
  3. writes ring floors as biome tags in the mods' namespaces plus structure overrides pointing at them,
  4. writes every loot table that changes under the vanilla family's loot rules at the table's act,
  5. writes ledger rows to rows.csv and a report to report.json (the caller merges rows into bosses.csv).
Usage: gen_structs.py --index <idx> --repo <repo>."""
import argparse, collections, copy, csv, glob, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ap = argparse.ArgumentParser()
ap.add_argument("--index", required=True)
ap.add_argument("--repo", required=True)
A = ap.parse_args()
sys.path.insert(0, os.path.join(A.repo, "tools/progression/generators/vanilla"))
import vanilla_loot as VL  # the pack's loot rules (gear to casts, emeralds to coins, books, potions, act swaps)

FILES = {"nova_structures": "dungeons-and-taverns-v4.4.4.json", "trek": "trek-B0.6.2.json",
         "explorify": "Explorify_v1.6.6.mod.json", "mvs": "MoogsVoyagerStructures-universal-1.21-5.1.3.json"}
MODNAME = {"nova_structures": "Dungeons and Taverns", "trek": "Trek", "explorify": "Explorify", "mvs": "Moog's Voyager Structures"}
DP = os.path.join(A.repo, "datapacks/exile-progression/data")
IDX = {ns: json.load(open(os.path.join(A.index, f))) for ns, f in FILES.items()}
INV = json.load(open(os.path.join(HERE, "inventory.json")))
RINGS = json.load(open(os.path.join(A.repo, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json")))
RNAME = [r["name"] for r in RINGS["rings"]]
RING_ACT = {0: 0, 1: 1, 2: 3, 3: 5, 4: 7}
BAND = {0: "1-50", 1: "50-120", 2: "120-200", 3: "200-280", 4: "280-360", 5: "360-450", 6: "450-550", 7: "550-650", 8: "650-750", 9: "750-850", 10: "850-999"}

# ----------------------------------------------------------------------------------------------- item acts (progression)
PROG = {}
for f in glob.glob(os.path.join(A.repo, "mods/exile-core/src/main/resources/data/exile_core/exile/progression/*.json")):
    for e in json.load(open(f)).get("entries", []):
        PROG[e["id"]] = (e.get("act", -1), e.get("change", "keep"))

# ----------------------------------------------------------------------------------------------- biomes and rings
BT = collections.defaultdict(set)
for f in glob.glob(os.path.join(A.index, "*.json")):
    try:
        d = json.load(open(f))
    except Exception:
        continue
    for t, v in d.get("tags", {}).items():
        if "worldgen/biome/" in t:
            ns_, p = t.split(":", 1)
            BT[ns_ + ":" + p.split("worldgen/biome/", 1)[1]] |= set(x if isinstance(x, str) else x.get("id", "") for x in v)
for f in glob.glob(f"{A.repo}/mods/*/src/main/resources/data/*/tags/worldgen/biome/**/*.json", recursive=True):
    ns_ = f.split("/data/")[1].split("/")[0]; p = f.split("/worldgen/biome/")[1][:-5]
    BT[ns_ + ":" + p] |= set(x if isinstance(x, str) else x.get("id", "") for x in json.load(open(f)).get("values", []))


def biomes(spec, seen=None):
    seen = seen if seen is not None else set()
    if isinstance(spec, list):
        out = set()
        for s in spec:
            out |= biomes(s, seen)
        return out
    if spec.startswith("#"):
        t = spec[1:]
        if t in seen:
            return set()
        seen.add(t)
        out = set()
        for v in BT.get(t, ()):
            out |= biomes(v, seen)
        return out
    return {spec}


RING_OF = {}
for i, r in enumerate(RINGS["rings"]):
    for b in r["land"] + r["mountain"]:
        for x in (biomes(b) if b.startswith("#") else {b}):
            RING_OF.setdefault(x, i)
WATER = ("ocean", "river", "beach", "shore", "cave", "deep_dark", "dripstone", "lush_caves")
NETHER = {"nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas"}
END = {"the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"}


def ring(b):
    ns_, p = b.split(":", 1)
    if b in RING_OF:
        return RING_OF[b]
    if (ns_ == "minecraft" and p in NETHER) or ns_ in ("incendium", "amplified_nether"):
        return "nether"
    if (ns_ == "minecraft" and p in END) or ns_ == "nullscape":
        return "end"
    if any(w in p for w in WATER):
        return 0  # oceans, rivers, beaches and caves follow the terrain: every ring
    return RINGS["unlisted_from"]


# ----------------------------------------------------------------------------------------------- policy
W = "structure:exile_wilderness:"
CUT = {}  # id -> (replaced_by, why)
def cut(ids, rep, why):
    for i in ids.split():
        CUT[i] = (rep, why)

VILLAGE = "structure:minecraft:village_plains"
cut("nova_structures:village_birch nova_structures:village_jungle nova_structures:village_swamp", VILLAGE,
    "villages off (Ian, #573): vanilla villages stay until Commons settlements generate (#131)")
cut(" ".join("trek:village/" + v for v in "plains desert savanna snowy taiga swamp_vanilla cherry mushroom".split()), VILLAGE,
    "Trek's village replacement off (Ian: \"villages off\", #573); vanilla villages stay until Commons settlements (#131)")
cut(" ".join("nova_structures:well_" + v for v in "birch dark_oak jungle oak savana spruce".split()) +
    " trek:overworld/common/well trek:overworld/common/well_pillager_small trek:overworld/medium/well_pillager_medium " +
    " ".join("mvs:" + v for v in "acacia_well birch_well dark_oak_well desert_well jungle_well oak_well rare_well rocky_well "
             "small_copper_well small_tower_well small_well snowy_well spruce_well well mushroom_well".split()),
    W + "old_well", "a well: our wayside Old Well does the job (one structure per job)")
cut("nova_structures:mangrove_witch_hut explorify:mangrove_hut trek:overworld/medium/witch_tower", W + "hedge_hut",
    "a witch hut: the Hedge House rebuilt the swamp hut (#157)")
cut("mvs:small_igloo mvs:medium_igloo_1 mvs:medium_igloo_2 trek:overworld/medium/igloo_village", W + "trapper_lodge",
    "an igloo: the Trapper's Lodge rebuilt it (#157)")
cut("trek:overworld/medium/desert_outpost trek:overworld/medium/jungle_outpost mvs:small_pillager_tower "
    "minecraft:pillager_outpost_dark_forest minecraft:pillager_outpost_forest minecraft:pillager_outpost_mangrove "
    "minecraft:pillager_outpost_swamp minecraft:pillager_outpost", W + "hollowed_watch",
    "a pillager outpost: the Hollowed Watch rebuilt it (#157)")
cut("trek:overworld/medium/small_pyramide trek:overworld/rare/pyramide_of_anubis explorify:badlands_pyramid", W + "reliquary",
    "a desert pyramid: the Reliquary rebuilt it (#157)")
cut("trek:overworld/rare/maya", "structure:betterjungletemples:*", "a jungle temple: YUNG's Better Jungle Temples")
cut("trek:overworld/rare/pillager_mansion", "structure:nova_structures:illager_manor", "a third mansion: D&T's manor and the vanilla mansion stay")
cut("minecraft:stronghold_big", "structure:betterstrongholds:*", "a second stronghold: YUNG's Better Strongholds")
cut("explorify:campsite mvs:campsite mvs:fire_camp mvs:horse_campsite trek:overworld/medium/camp_1 trek:overworld/medium/camp_2 "
    "trek:overworld/medium/camp_3 trek:overworld/medium/camp_4 trek:overworld/medium/spruce_camp", W + "cold_camp",
    "a campsite: our wayside Cold Camp")
cut("mvs:cart mvs:large_cart_1 mvs:large_cart_2 mvs:medium_bamboo_cart", "feature:exile_core:wayside_hand_cart",
    "a cart built of blocks: a real Astikor cart stands there instead, with the same loot (Ian, 2026-12-06; "
    "exile_core:wayside_vehicle)")
cut("trek:overworld/medium/beehive_house mvs:bee_dome nova_structures:remnant_bee_keeper", W + "apiary", "an apiary: our wayside Apiary")
cut("explorify:watchtower/plains explorify:watchtower/savanna explorify:watchtower/taiga trek:overworld/medium/tour "
    "trek:overworld/medium/tour_desert trek:overworld/medium/square_tower trek:overworld/medium/mangrove_watchtower",
    "structure:nova_structures:firewatch_tower_*", "a lookout tower: D&T's firewatch towers cover every biome")
cut("explorify:tavern", "structure:nova_structures:tavern_*", "a tavern: D&T's eleven taverns")
cut("explorify:end_shipwreck", "structure:nova_structures:end_ship", "an End wreck: D&T's End ship")
cut("explorify:mausoleum", "structure:nova_structures:undead_crypt", "a crypt: D&T's crypts")
cut("trek:overworld/medium/graveyard", "structure:nova_structures:remnant_graveyard", "a graveyard: D&T's remnant graveyards")
cut("trek:overworld/medium/street_vendor_stall", "structure:mvs:red_stall", "a market stall: Moog's stalls")
cut("mvs:small_ship", "structure:minecraft:shipwreck", "a wreck: vanilla shipwrecks (adopted)")
cut(" ".join("trek:monster_room/" + v for v in "lower/deep_dark lower/default lower/dripstone lower/lush upper/default "
             "upper/dripstone upper/lush upper/oak".split()), "structure:betterdungeons:*",
    "spawner rooms: YUNG's Better Dungeons (Trek also zeroes vanilla's monster_room features)")
cut(" ".join("mvs:" + v for v in "acacia_tree big_oak_tree birch_tree cherry_tree dark_oak_tree jungle_palm_tree jungle_tree "
             "oak_tree spruce_tree dead_tree_acacia dead_tree_birch dead_tree_cherry dead_tree_dark_oak dead_tree_jungle "
             "dead_tree_mangrove dead_tree_oak dead_tree_spruce".split()), "mod:dynamictrees",
    "a static tree: Dynamic Trees owns trees (nature family)")
cut("mvs:floating_islands mvs:large_floating_island", "structure:exile_wilderness:minor_sky_island",
    "a floating island: our minor floating islands (Ian 2026-12-01)")
cut("trek:overworld/very_rare/floating_farm_large",
    "none (docs/worldgen.md rule 2: no floating junk)", "floating junk (worldgen rule 2)")
cut("mvs:crimson_enchanting_table", "structure:incendium:*", "a shrine to the enchanting table, which the pack holds back (hook)")

# acts and ring floors: id -> (act, floor ring index); floors are written as biome tags
FLOOR = {
    "nova_structures:shrine_combat_tier_1": (1, 1), "nova_structures:shrine_combat_tier_2": (2, 1),
    "nova_structures:shrine_combat_tier_3": (3, 2), "nova_structures:shrine_combat_tier_4": (4, 2),
    "nova_structures:shrine_combat_tier_5": (5, 3), "nova_structures:shrine_tower": (2, 1),
    "nova_structures:lone_citadel": (5, 3), "nova_structures:stray_fort": (5, 3),
    "nova_structures:creeping_crypt": (3, 2), "nova_structures:toxic_lair": (3, 2),
    "nova_structures:illager_camp": (1, 1), "nova_structures:illager_hideout": (2, 1),
    "nova_structures:illager_manor": (2, 1), "nova_structures:witch_villa": (2, 1),
    "nova_structures:badlands_miner_outpost": (3, 2),
}
# structures the biome filter cannot hold (oceans, caves): act set here, minimum ring requested for hook 2
HOOK2 = {"nova_structures:trident_trial_monument": (5, 3), "nova_structures:conduit_ruin": (2, 1),
         "nova_structures:undead_crypt": (1, None), "nova_structures:underground_house": (1, None),
         "nova_structures:deepslate_camp": (1, None), "trek:overworld/rare/sunken_city": (3, 2),
         "trek:overworld/medium/underwater_sword": (1, None)}
DIM_ACT = {"nether": 4, "end": 8}
NETHER5 = {"nova_structures:nether_keep", "nova_structures:piglin_donjon"}
TRADERS = re.compile(r"tavern|remnant|wandering_trader|_trade$|street_vendor|birch_trade")


def name_of(sid):
    ns, p = sid.split(":", 1)
    segs = [x for x in p.split("/") if x not in ("overworld", "medium", "rare", "common", "very_common", "very_rare", "end", "nether")]
    return " ".join(segs).replace("_", " ").strip().capitalize()


VANILLA_ROWS = {"minecraft:village_taiga", "minecraft:pillager_outpost"}  # rows live in vanilla.csv: requested, not duplicated


def structure_rings(sid):
    v = INV[sid]
    bs = biomes(json.loads(json.dumps(v["biomes_spec"]))) if v["biomes_spec"] else set()
    land = {b for b in bs if not any(w in b.split(":")[1] for w in WATER)}
    # water biomes follow the terrain's climate, so a structure with land biomes is placed by those
    return bs, sorted(set(ring(b) for b in (land or bs)), key=str)


def OWNER(sid):
    ns = sid.split(":")[0]
    if ns in IDX:
        return ns
    return next(n for n, d in IDX.items() if "worldgen/" + sid.replace(":", ":structure/", 1) in d["worldgen"])


POL = {}
for sid, v in INV.items():
    bs, rs = structure_rings(sid)
    ints = [r for r in rs if isinstance(r, int)]
    dims = [r for r in rs if isinstance(r, str)]
    floor = None
    if sid in FLOOR:
        act, floor = FLOOR[sid]
    elif sid in HOOK2:
        act = HOOK2[sid][0]
    elif dims:  # a Nether or End structure: modded biomes of those dimensions read as unlisted overworld ones
        act = DIM_ACT["end" if "end" in dims else "nether"]
        ints = []
    elif ints:
        act = RING_ACT[min(ints)]
    else:
        act = 1
    if sid in NETHER5:
        act = 5
    gen = bool(v["sets"])
    where = (f"{RNAME[floor]} ring and out" if floor is not None else
             ("Nether" if "nether" in dims else "End") if dims and not ints else
             f"from {RNAME[min(ints)]}" if ints else "nowhere")
    if sid in HOOK2:
        where = (f"ocean/underground, {RNAME[HOOK2[sid][1]]} ring and out" if HOOK2[sid][1] is not None
                 else "ocean/underground, every ring")
    POL[sid] = {"act": act, "floor": floor, "gen": gen, "where": where, "biomes": bs, "rings": rs,
                "cut": CUT.get(sid), "traders": bool(v["flags"].get("traders")) or bool(TRADERS.search(sid.split(":")[1])),
                "mod": OWNER(sid)}

# ----------------------------------------------------------------------------------------------- writers
WRITTEN = collections.Counter()
FILES_OUT = []


def W_(rel, obj):
    full = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    FILES_OUT.append(rel)


CMT = "Bosses family (docs/progression/families/bosses.md, 2026-11-29 structure mods): "
# 2. structure sets in our namespaces
for ns, d in IDX.items():
    for k, s in d["worldgen"].items():
        if ":structure_set/" not in k or not k.startswith("worldgen/" + ns + ":"):
            continue
        sid = k[len("worldgen/"):].replace(":structure_set/", ":", 1)
        ents = s.get("structures", [])
        cuts = [e["structure"] for e in ents if e["structure"] in CUT]
        if not cuts:
            continue
        o = copy.deepcopy(s)
        keep = [e for e in ents if e["structure"] not in CUT]
        if keep:
            o["structures"] = keep
            note = "removed " + ", ".join(cuts) + " (duplicates; see the ledger's replaced_by)."
        else:
            o["placement"] = dict(o["placement"], frequency=0.0)
            note = "every structure in this set is cut (" + ", ".join(cuts) + "); frequency 0 keeps the set valid."
        o = {"_comment": CMT + note, **o}
        W_(f"{ns}/worldgen/structure_set/{sid.split(':', 1)[1]}.json", o)
        WRITTEN["structure_set"] += 1

# 3. ring floors: a biome tag of the structure's own biomes at or past the floor ring, and the structure pointed at it
for sid, p in POL.items():
    ns, path = sid.split(":", 1)
    if ns not in IDX:
        continue
    key = f"worldgen/{ns}:structure/{path}"
    st = IDX[ns]["worldgen"].get(key)
    if st is None:
        continue
    if p["floor"] is not None and not p["cut"]:
        keep = sorted(b for b in p["biomes"] if isinstance(ring(b), int) and ring(b) >= p["floor"] and not any(w in b.split(":")[1] for w in WATER))
        tag = f"exile_ring/{path.replace('/', '_')}"
        W_(f"{ns}/tags/worldgen/biome/{tag}.json", {"_comment": CMT + f"{sid}'s own biomes from the {RNAME[p['floor']]} ring outward (Act {p['act']}); optional entries so a missing biome never breaks the load.", "replace": True, "values": [{"id": b, "required": False} for b in keep]})
        o = copy.deepcopy(st)
        o["biomes"] = f"#{ns}:{tag}"
        W_(f"{ns}/worldgen/structure/{path}.json", {"_comment": CMT + f"ring floor: {RNAME[p['floor']]} and out (Act {p['act']}, levels {BAND[p['act']]}); was {st['biomes'] if isinstance(st['biomes'], str) else 'a biome list'}.", **o})
        WRITTEN["ring_floor"] += 1
        p["floor_biomes"] = len(keep)
    # cut structures that sit in a minecraft: set we cannot edit: no biomes, so they never start
    if p["cut"] and any(s[0].startswith("minecraft:") for s in INV[sid]["sets"]):
        o = copy.deepcopy(st)
        o["biomes"] = []
        W_(f"{ns}/worldgen/structure/{path}.json", {"_comment": CMT + f"cut ({p['cut'][1]}). It sits in {INV[sid]['sets'][0][0]}, a vanilla set, so it gets no biomes and never starts.", **o})
        WRITTEN["structure_off"] += 1

# ----------------------------------------------------------------------------------------------- loot
ALL_LOOT = {}
for ns, d in IDX.items():
    for k, t in d["loot_tables"].items():
        ALL_LOOT[k] = (ns, t)
GENERIC = {"overworld", "medium", "rare", "common", "very_common", "very_rare", "chests", "chest", "village", "default", "loot"}


def matches(sid, tid):
    s = sid.split(":", 1)[1].split("/")[-1]
    segs = [x for x in re.split(r"[/]", tid.split(":", 1)[1]) if x not in GENERIC and len(x) >= 4]
    return any(x.startswith(s[:6]) or s.startswith(x[:6]) for x in segs)


refs = collections.defaultdict(set)
for sid, v in INV.items():
    for t in v["loot"]:
        refs[t].add(sid)
TACT, TSRC = {}, {}
for tid in ALL_LOOT:
    c = refs.get(tid, set())
    fine = {s for s in c if matches(s, tid)}
    use = fine or c
    live = {s for s in use if POL[s]["gen"] and not POL[s]["cut"]}
    pick = live or use
    if pick:
        TACT[tid] = min(POL[s]["act"] for s in pick)
        TSRC[tid] = sorted(pick)


def nested(t):
    out = set()
    def walk(o):
        if isinstance(o, dict):
            if o.get("type") == "minecraft:loot_table" and isinstance(o.get("value"), str):
                out.add(o["value"])
            for x in o.values():
                walk(x)
        elif isinstance(o, list):
            for x in o:
                walk(x)
    walk(t)
    return out


for _ in range(4):  # a table reached from another table takes the lowest act that reaches it
    for tid, (ns, t) in ALL_LOOT.items():
        if tid in TACT:
            for n in nested(t):
                if n in ALL_LOOT and (n not in TACT or TACT[n] > TACT[tid]):
                    TACT[n] = TACT[tid]; TSRC[n] = ["via " + tid]
# unreferenced tables: the lowest act of the mod's live structures whose name matches, else Act 1
for tid in ALL_LOOT:
    if tid in TACT:
        continue
    ns = tid.split(":")[0]
    cand = [s for s, p in POL.items() if s.startswith(ns + ":") and p["gen"] and not p["cut"] and matches(s, tid)]
    TACT[tid] = min((POL[s]["act"] for s in cand), default=1)
    TSRC[tid] = ["name: " + ", ".join(sorted(cand)[:3])] if cand else ["unreferenced: Act 1 default"]

KEEP_ITEMS = {"minecraft:trial_key", "minecraft:ominous_trial_key", "minecraft:map", "minecraft:filled_map", "minecraft:book",
              "minecraft:writable_book", "minecraft:written_book"}
HIDE_SWAP = {"minecraft:furnace_minecart": "minecraft:minecart"}  # arrows are hidden too (Tinkers arrows): dropped
XSTATS = collections.Counter()


def extra(e, act):
    """Rules past vanilla_loot.fix_entry: hidden items swapped or dropped, cut items dropped, items above the act dropped."""
    t = e.get("type")
    if t in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence"):
        kids = [x for x in (extra(c, act) for c in e.get("children", [])) if x]
        return dict(e, children=kids) if kids else None
    if t == "minecraft:loot_table" and isinstance(e.get("value"), dict):
        v = copy.deepcopy(e["value"])
        for p in v.get("pools", []):
            p["entries"] = [x for x in (extra(c, act) for c in p.get("entries", [])) if x]
        v["pools"] = [p for p in v.get("pools", []) if p["entries"]]
        return dict(e, value=v)
    if t != "minecraft:item":
        return e
    n = e["name"]
    if n in KEEP_ITEMS or n.startswith("exile_commons:"):
        return e
    if n.startswith("tconstruct:") and n.endswith("_cast"):
        # vanilla_loot gives gold casts from Act 1 and sand casts at Act 0; the ledger puts sand casts at Act 1 and
        # gold casts at Act 2. Hold to the ledger: gold falls back to sand, and an Act 0 table gets no cast.
        for c in (n, n.replace("_sand_cast", "_cast").replace("_cast", "_sand_cast")):
            a, _ = PROG.get(c, (0, "keep"))
            if a <= act:
                if c != n:
                    XSTATS["cast_to_sand"] += 1
                return dict(e, name=c)
        XSTATS["cast_dropped_act0"] += 1
        return None
    if n in HIDE_SWAP:
        XSTATS["hidden_swapped"] += 1
        fs = [f for f in e.get("functions", []) if f.get("function") not in ("minecraft:set_potion", "minecraft:set_components")]
        e = dict(e, name=HIDE_SWAP[n], functions=fs)
        if not fs:
            del e["functions"]
        return e
    a, ch = PROG.get(n, (None, None))
    if ch in ("cut", "hide"):
        XSTATS[ch + "_dropped"] += 1
        return None
    if a is not None and a > act:
        XSTATS["above_act_dropped"] += 1
        return None
    return e


def norm(o):
    """Some tables name items without a namespace ("potion"); the rules match full ids."""
    if isinstance(o, dict):
        if o.get("type") in ("minecraft:item", "item") and isinstance(o.get("name"), str) and ":" not in o["name"]:
            o["name"] = "minecraft:" + o["name"]
        if o.get("type") == "item":
            o["type"] = "minecraft:item"
        if isinstance(o.get("function"), str) and ":" not in o["function"]:
            o["function"] = "minecraft:" + o["function"]
        for v in o.values():
            norm(v)
    elif isinstance(o, list):
        for v in o:
            norm(v)
    return o


def fix(t, act):
    t = VL.fix_table(norm(copy.deepcopy(t)), act)
    for p in t.get("pools", []):
        p["entries"] = [x for x in (extra(e, act) for e in p["entries"]) if x]
    t["pools"] = [p for p in t.get("pools", []) if p["entries"]]
    return t


REQ_MC = {}
LOOT_ROWS = collections.defaultdict(list)
for tid, (ns, t) in sorted(ALL_LOOT.items()):
    act = TACT[tid]
    tns, path = tid.split(":", 1)
    if path.startswith("equipment/"):
        continue  # mob gear: scrub_gear_loot.py rebuilds it as Tinkers builds (#145)
    new = fix(t, act)
    if new == t:
        continue
    out = {"_comment": CMT + f"Act {act} ({'; '.join(TSRC[tid])[:160]}). No vanilla gear (Tinkers casts), no emeralds (coins), no XP bottles, no enchanted books or brewed potions, nothing above the act.", **new}
    if tns == "minecraft":
        REQ_MC[tid] = out  # vanilla family's folder: requested, not written
        continue
    W_(f"{tns}/loot_table/{path}.json", out)
    WRITTEN["loot"] += 1
    LOOT_ROWS[tns].append((tid, act))
os.makedirs(os.path.join(HERE, "request_minecraft_loot"), exist_ok=True)
for tid, o in REQ_MC.items():
    dest = os.path.join(HERE, "request_minecraft_loot", tid.split(":", 1)[1] + ".json")
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    json.dump(o, open(dest, "w"), indent=2)

# ----------------------------------------------------------------------------------------------- ledger rows
rows = []
for sid in sorted(POL, key=lambda s: (POL[s]["mod"], s)):
    if sid in VANILLA_ROWS:
        continue
    p = POL[sid]
    mod = p["mod"]
    if p["cut"]:
        rep, why = p["cut"]
        rows.append([mod, f"structure:{sid}", name_of(sid), "structure", "-", p["where"], "", "", "", "cut", "datapack", rep, why])
        continue
    act = p["act"]
    gate = f"{p['where']}, levels {BAND[act]}"
    notes = []
    change, mech = "keep", "none"
    if p["floor"] is not None:
        change, mech = "worldgen", "datapack"
        notes.append(f"ring floor: biome tag {sid.split(':')[0]}:exile_ring/{sid.split(':')[1].replace('/', '_')}")
    if sid in HOOK2 and HOOK2[sid][1] is not None:
        change, mech = "worldgen", "datapack"
        notes.append("oceans and caves pass the ring filter: minimum ring in exile_wilderness rings/structures.json (#618)")
    elif sid in HOOK2:
        change, mech = "hook", "core-hook"
        notes.append("oceans and caves pass the ring filter: every ring, loot held to Act 1 (hook 3)")
    if not p["gen"]:
        notes.append("no structure set: never generates")
    if p["traders"] and not p["cut"]:
        notes.append("traders sell for emeralds: Commons trades hook (mechanic row)")
    if sid.startswith("minecraft:"):
        notes.append("minecraft: path owned by vanilla/world generation (requested)")
        change, mech = ("worldgen", "datapack") if change == "keep" else (change, mech)
    rows.append([mod, f"structure:{sid}", name_of(sid), "structure", str(act), gate, "", "", "", change, mech, "", "; ".join(notes)])
for ns in FILES:
    lt = sorted(LOOT_ROWS[ns])
    if lt:
        acts = sorted(set(a for _, a in lt))
        rows.append([ns, f"loot:{ns}:*", f"{MODNAME[ns]} chests, vaults, keys and archaeology", "loot", str(min(acts)), f"per structure (Acts {acts[0]}-{acts[-1]})", "", "", "", "loot", "datapack", "", f"{len(lt)} tables rewritten by the pack's loot rules at their structure's act; mob equipment by scrub_gear_loot.py as Tinkers builds"])
json.dump({"written": WRITTEN, "xstats": XSTATS, "vl_stats": VL.STATS, "requests_minecraft_loot": sorted(REQ_MC),
           "table_acts": TACT, "table_src": TSRC, "files": FILES_OUT,
           "floors": {s: (p["act"], p["floor"], p.get("floor_biomes")) for s, p in POL.items() if p["floor"] is not None}},
          open(os.path.join(HERE, "report.json"), "w"), indent=1, default=list)
with open(os.path.join(HERE, "rows.csv"), "w", newline="") as f:
    csv.writer(f).writerows(rows)
print(dict(WRITTEN), dict(XSTATS), VL.STATS, "rows", len(rows), "mc requests", len(REQ_MC))
