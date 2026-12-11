#!/usr/bin/env python3
"""Write the progression graph that LAWS.curve speaks about: curve/graph.curve.

Ian, 2026-12-11: "set up curve laws as well to make sure progression is all functional". The laws (LAWS.curve, at the
repository root) are stated over plain facts, and this script only gathers the facts; Curve does the reasoning
(curve/progression.curve) and `curve PROOF.curve` is the gate. The facts are:

* seeds: every item, block, fluid and tag the ledger gives an act (docs/progression/ledger/*.csv; a tag takes its
  earliest member). Ambient fluids (water, lava, milk) seed at Act 0; bucketed or block-placed fluids inherit their
  ledger act. A seed is available from its act on.
* uses: what each checked recipe consumes at its act (inputs, fluids and stations). In default whole-pack mode
  (`--scope pack`, #3235), this covers every GTNH-style recipe (tools/progression/gtnh.json and industrial_chemistry.json)
  PLUS every ledger-placed craftable item's earliest live recipe (proving the result is makeable by its ledger act).
  `--scope gtnh` narrows uses back to GTNH-style recipes only.
* roads: live recipes producing items, fluids and tags, each tagged with its station block(s) (Create, Oritech, IE,
  TFMG, AE2, Celestech, Nuclear Science, Tinkers, Farmer's Delight, Brewin' and Chewin', Ars Nouveau, Botania, Goety)
  and whether it is a machine road (runs unattended). Only roads cited by the certificate (`certs` or `mcerts`) are
  emitted into `curve/graph.curve` so the Curve proof stays fast and compact without sacrificing soundness.
* parts: plates, rods, wire, screws and the tier parts (precision mechanism, electron tube, capacitor).

Every id becomes a number; the table of names is printed in comments beside the data, so a failed law can be read back.
`--explain` runs the same checks in Python and names what fails, since the gate only says that a law fails.

Usage: python3 tools/progression/curve_graph.py [--index DIR] [--scope pack|gtnh] [--explain] [--no-write]
"""
import argparse, glob, json, os, re, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402
import build, recipe_rules  # noqa: E402
import curve_ladders  # noqa: E402

OUT = os.path.join(REPO, "curve/graph.curve")
LAB = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/workshop_recipes/lab/industrial_chemistry.json")
PARTS = re.compile(r"^#c:(plates|rods|wires)/|^#c:screws$|^(create:precision_mechanism|create:electron_tube|createaddition:capacitor)$")
OUTK = ("result", "results", "output", "outputs", "fluidOutputs", "fluidos_salida")
FLUID_PREFIX = "fluid:"
FLUID_TAG_PREFIX = "#fluid:"
MAX_IDS = 1 << 15  # 15-bit trie in curve/progression.curve (depth() = 15n)

# Recipe types that are modifiers/meta-recipes rather than standalone item-creation recipes.
SKIP_USE_TYPES = {
    "tconstruct:modifier", "tconstruct:modifier_salvage", "tconstruct:incremental_modifier",
    "tconstruct:multilevel_modifier", "tconstruct:material", "tconstruct:material_fluid",
    "tconstruct:material_melting", "tconstruct:tool_building", "tconstruct:table_casting_material",
    "tconstruct:basin_tool_casting", "tconstruct:crafting_shaped_materials", "tconstruct:molding_table",
    "tconstruct:part_builder", "exile_core:accessory_combo",
    "minecraft:crafting_special_armordye", "minecraft:crafting_special_bannerduplicate",
    "minecraft:crafting_special_bookcloning", "minecraft:crafting_special_firework_rocket",
    "minecraft:crafting_special_firework_star", "minecraft:crafting_special_firework_star_fade",
    "minecraft:crafting_special_mapcloning", "minecraft:crafting_special_mapextending",
    "minecraft:crafting_special_repairitem", "minecraft:crafting_special_shielddecoration",
    "minecraft:crafting_special_shulkerboxcoloring", "minecraft:crafting_special_suspiciousstew",
    "minecraft:crafting_special_tippedarrow", "minecraft:crafting_decorated_pot",
}

# recipe type -> (stations, machine?)
STATIONS = {
    # Create
    "create:pressing": (["create:mechanical_press"], True),
    "create:compacting": (["create:mechanical_press", "create:basin"], True),
    "create:mixing": (["create:mechanical_mixer", "create:basin"], True),
    "create:cutting": (["create:mechanical_saw"], True),
    "create:milling": (["create:millstone"], True),
    "create:crushing": (["create:crushing_wheel"], True),
    "create:sequenced_assembly": (["create:deployer", "create:mechanical_press"], True),
    "create:deploying": (["create:deployer"], True),
    "create:filling": (["create:spout"], True),
    "create:emptying": (["create:item_drain"], True),
    "create:mechanical_crafting": (["create:mechanical_crafter"], True),
    "create:splashing": (["create:encased_fan"], True),
    "create:haunting": (["create:encased_fan"], True),
    "create:item_application": ([], False),
    # Create addons
    "createaddition:rolling": (["createaddition:rolling_mill"], True),
    "createaddition:charging": (["createaddition:tesla_coil"], True),
    "createdieselgenerators:basin_fermenting": (["createdieselgenerators:basin_lid", "create:basin"], True),
    "createdieselgenerators:bulk_fermenting": (["createdieselgenerators:bulk_fermenter"], True),
    "create_dragons_plus:freezing": (["create:encased_fan"], True),
    # Oritech (Act 7-8 stations)
    "oritech:assembler": (["oritech:assembler_block"], True),
    "oritech:atomic_forge": (["oritech:atomic_forge_block"], True),
    "oritech:centrifuge": (["oritech:centrifuge_block"], True),
    "oritech:centrifuge_fluid": (["oritech:centrifuge_block"], True),
    "oritech:cooler": (["oritech:cooler_block"], True),
    "oritech:foundry": (["oritech:foundry_block"], True),
    "oritech:grinder": (["oritech:fragment_forge_block"], True),
    "oritech:laser": (["oritech:laser_arm_block"], True),
    "oritech:particle_collision": (["oritech:accelerator_controller"], True),
    "oritech:pulverizer": (["oritech:pulverizer_block"], True),
    "oritech:refinery": (["oritech:refinery_block"], True),
    # Immersive Engineering (Act 4 stations)
    "immersiveengineering:blast_furnace": (["immersiveengineering:blast_furnace"], True),
    "immersiveengineering:coke_oven": (["immersiveengineering:coke_oven"], True),
    # TFMG (Act 1+)
    "tfmg:coking": (["tfmg:coke_oven"], True),
    "tfmg:industrial_blasting": (["immersiveengineering:blast_furnace"], True),
    # AE2 (Act 7)
    "ae2:inscriber": (["ae2:inscriber"], True),
    "ae2:charger": (["ae2:charger"], True),
    "ae2:transform": ([], False),
    # Celestech (Act 8-9)
    "celestech:fabricador": (["celestech:stellar_fabricator"], True),
    "celestech:condensador": (["celestech:nebula_condenser"], True),
    "celestech:implant_table": (["celestech:implant_table"], False),
    "celestech:pem_electrolyzer": (["celestech:pem_electrolyzer"], True),
    "celestech:plasma_arc_furnace": (["celestech:plasma_arc_furnace"], True),
    "celestech:gas_centrifuge": (["celestech:gas_centrifuge"], True),
    # Nuclear Science (Act 8)
    "nuclearscience:chemical_extractor": (["nuclearscience:chemicalextractor"], True),
    # Tinkers
    "tconstruct:casting_table": (["tconstruct:smeltery_controller"], True),
    "tconstruct:casting_basin": (["tconstruct:smeltery_controller"], True),
    "tconstruct:melting": (["tconstruct:smeltery_controller"], True),
    "tconstruct:alloy": (["tconstruct:smeltery_controller"], True),
    # Cooking & brewing
    "farmersdelight:cooking": (["farmersdelight:cooking_pot"], False),
    "farmersdelight:cutting": (["farmersdelight:cutting_board"], False),
    "brewinandchewin:fermenting": (["brewinandchewin:keg"], False),
    "brewinandchewin:keg_pouring": (["brewinandchewin:keg"], False),
    # Magic
    "ars_nouveau:enchanting_apparatus": (["ars_nouveau:enchanting_apparatus"], False),
    "ars_nouveau:glyph": (["ars_nouveau:scribes_table"], False),
    "botania:mana_infusion": (["botania:mana_pool"], True),
    "botania:petal_apothecary": (["botania:petal_apothecary"], False),
    # Vanilla & hand stations
    "minecraft:crafting_shaped": ([], False),
    "minecraft:crafting_shapeless": ([], False),
    "exile_core:shaped": ([], False),
    "cucumber:shaped_tag": ([], False),
    "minecraft:stonecutting": ([], False),
    "minecraft:smelting": ([], False),
    "minecraft:blasting": ([], False),
    "minecraft:smoking": ([], False),
    "minecraft:campfire_cooking": ([], False),
}

# Fallback station for any other recipe type belonging to a tech mod (#3235: never silently Act 0).
MOD_FALLBACK_STATIONS = {
    "oritech": (["oritech:assembler_block"], True),
    "immersiveengineering": (["immersiveengineering:blast_furnace"], True),
    "tfmg": (["tfmg:coke_oven"], True),
    "createaddition": (["createaddition:rolling_mill"], True),
    "createdieselgenerators": (["createdieselgenerators:basin_lid", "create:basin"], True),
    "ae2": (["ae2:inscriber"], True),
    "celestech": (["celestech:implant_table"], True),
    "nuclearscience": (["nuclearscience:chemicalextractor"], True),
    "satiscraftory": ([], True),
    "minetorio": ([], True),
    "alloyed": (["create:mechanical_mixer", "create:basin"], True),
}
MACHINE_MODS = set(MOD_FALLBACK_STATIONS)
LAB_NEEDS = {"retort": "exile_core:retort", "cupel": "exile_core:cupel_hearth"}
AMBIENT_FLUIDS = {
    FLUID_PREFIX + "minecraft:water": 0,
    FLUID_PREFIX + "minecraft:lava": 0,
    FLUID_PREFIX + "minecraft:milk": 0,
}


def station_of(typ):
    """(stations, machine?) for a recipe type, or None if not a known craft/machine type."""
    if not isinstance(typ, str):
        return None
    if typ in STATIONS:
        return STATIONS[typ]
    ns = typ.split(":", 1)[0]
    if ns in MOD_FALLBACK_STATIONS:
        return MOD_FALLBACK_STATIONS[ns]
    return None


def _norm_fluid(fid):
    """Normalise a fluid id or '#tag' string into 'fluid:<id>' or '#fluid:<tag>'."""
    if not isinstance(fid, str) or not fid:
        return None
    if fid.startswith("#"):
        return FLUID_TAG_PREFIX + fid[1:]
    return FLUID_PREFIX + fid


def ids_in(x, in_fluid=False):
    """Every ingredient id (items, item tags, fluids, fluid tags) in a recipe fragment."""
    out = []
    if isinstance(x, dict):
        typ = x.get("type")
        # Fluid ingredient dicts: NeoForge/Create/Oritech/Celestech/Tinkers
        if isinstance(x.get("fluid"), str):
            f = _norm_fluid(x["fluid"])
            if f:
                out.append(f)
        elif isinstance(x.get("fluid_tag"), str):
            out.append(FLUID_TAG_PREFIX + x["fluid_tag"].lstrip("#"))
        elif isinstance(x.get("fluidTag"), str):
            out.append(FLUID_TAG_PREFIX + x["fluidTag"].lstrip("#"))
        elif (in_fluid or typ == "neoforge:tag") and isinstance(x.get("tag"), str):
            out.append(FLUID_TAG_PREFIX + x["tag"].lstrip("#"))
        elif in_fluid and isinstance(x.get("name"), str) and ":" in x["name"]:
            out.append(FLUID_PREFIX + x["name"])
        elif isinstance(x.get("tag"), str):
            out.append("#" + x["tag"].lstrip("#"))
        elif isinstance(x.get("item"), str):
            out.append(x["item"])
        elif typ == "neoforge:components" and isinstance(x.get("items"), str):
            out.append(x["items"])

        for k, v in x.items():
            if k in OUTK or k in ("neoforge:conditions", "transitional_item", "type"):
                continue
            if k in ("tag", "item", "id", "fluid", "fluid_tag", "fluidTag", "name") and not isinstance(v, (dict, list)):
                continue
            child_fluid = in_fluid or k in ("fluid", "fluidInput", "fluid_input", "fluid_ingredients", "fluidos_entrada")
            if isinstance(v, (dict, list)):
                out += ids_in(v, in_fluid=child_fluid)
    elif isinstance(x, list):
        for v in x:
            out += ids_in(v, in_fluid=in_fluid)
    return out


def results(r):
    """Every item and fluid output produced by a recipe."""
    out = []
    for k in ("result", "results", "output", "outputs"):
        v = r.get(k)
        if v is None:
            continue
        for e in v if isinstance(v, list) else [v]:
            if isinstance(e, dict):
                if isinstance(e.get("fluid"), str):
                    out.append(FLUID_PREFIX + e["fluid"])
                elif isinstance(e.get("item"), dict) and isinstance(e["item"].get("id"), str):
                    out.append(e["item"]["id"])
                elif isinstance(e.get("id"), str) and "amount" in e and "count" not in e:
                    # Create 6.0 / NeoForge fluid result: {"id": "mod:fluid", "amount": 250}
                    out.append(FLUID_PREFIX + e["id"])
                elif isinstance(e.get("id") or e.get("item"), str):
                    out.append(e.get("id") or e.get("item"))
            elif isinstance(e, str):
                out.append(e)
    for k in ("fluidOutputs", "fluidos_salida"):
        v = r.get(k)
        if v is None:
            continue
        for e in v if isinstance(v, list) else [v]:
            if isinstance(e, dict):
                fid = e.get("fluid") or e.get("id")
                if isinstance(fid, str):
                    out.append(FLUID_PREFIX + fid)
    return out


def needs_of(r, extra=()):
    """What a recipe consumes (items, fluids, stations), less its results and transitional item."""
    trans = (r.get("transitional_item") or {}).get("id")
    # Sequenced assembly also uses stations of its sub-steps
    sub_stations = []
    for step in r.get("sequence") or ():
        if isinstance(step, dict):
            st = station_of(step.get("type"))
            if st:
                sub_stations.extend(st[0])
    got = ids_in({k: v for k, v in r.items() if k not in OUTK and k != "transitional_item"})
    return sorted(set(got + list(extra) + sub_stations) - set(results(r)) - {trans})


def load_recipes(idx_dir):
    recs = {}
    def walk(d):
        recs.update(d.get("recipes") or {})
        for s in (d.get("jarjar") or {}).values():
            walk(s)
    for f in glob.glob(os.path.join(idx_dir, "*.json")):
        try:
            walk(json.load(open(f)))
        except (OSError, ValueError):
            pass
    for pat in ("datapacks/*/data", "mods/*/src/main/resources/data"):
        for root in glob.glob(os.path.join(REPO, pat)):
            for p in glob.glob(os.path.join(root, "*/recipe/**/*.json"), recursive=True):
                rel = os.path.relpath(p, root).split(os.sep)
                try:
                    o = json.load(open(p))
                except ValueError:
                    continue
                rid = rel[0] + ":" + "/".join(rel[2:])[:-5]
                if any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in o.get("neoforge:conditions", [])):
                    recs.pop(rid, None)
                else:
                    recs[rid] = o
    recipe_rules.load().drop(recs)
    return {k: v for k, v in recs.items() if isinstance(v, dict)}


def seed_fluids(seed):
    """Derive fluid seeds from ambient fluids and ledger-seeded buckets or fluid blocks."""
    for f, a in AMBIENT_FLUIDS.items():
        seed[f] = min(seed.get(f, 99), a)
    for item, a in list(seed.items()):
        if ":" not in item or item.startswith("#") or item.startswith(FLUID_PREFIX):
            continue
        ns, path = item.split(":", 1)
        if path.endswith("_bucket"):
            base = path[:-7]
            for fid in (f"{FLUID_PREFIX}{ns}:{base}", f"{FLUID_PREFIX}{ns}:still_{base}"):
                seed[fid] = min(seed.get(fid, 99), a)
        elif path.endswith("_block") and (path.startswith("still_") or "oil" in path or "fluid" in path):
            base = path[:-6]
            seed[f"{FLUID_PREFIX}{ns}:{base}"] = min(seed.get(f"{FLUID_PREFIX}{ns}:{base}", 99), a)


def gather(idx_dir, scope="pack"):
    idx = build.load_index(idx_dir)
    rows, _ = build.read_rows()
    seed = {}
    for r in rows:
        a = r.get("act", "")
        if not a.isdigit() or r.get("change") in ("cut", "merge", "hide"):
            continue
        for x in build.expand(r["item"], idx):
            seed[x] = min(seed.get(x, 99), int(a))
    seed_fluids(seed)

    tags = defaultdict(set, {k: set(v) for k, v in (idx["tags"] if idx else {}).items()})
    for pat in ("datapacks/*/data", "mods/*/src/main/resources/data"):  # our tag files, newer than the index
        for root in glob.glob(os.path.join(REPO, pat)):
            for kind in ("item", "fluid"):
                for p in glob.glob(os.path.join(root, f"*/tags/{kind}/**/*.json"), recursive=True):
                    rel = os.path.relpath(p, root).split(os.sep)
                    try:
                        o = json.load(open(p))
                    except ValueError:
                        continue
                    key = f"{rel[0]}:{kind}/" + "/".join(rel[3:])[:-5]
                    vals = {v if isinstance(v, str) else v.get("id") for v in o.get("values", []) if v}
                    tags[key] = vals if o.get("replace") else tags[key] | vals

    def members(t, seen=None):
        """Expand an item tag ('c:plates/iron') or fluid tag ('fluid:c:crude_oil') to member node ids."""
        seen = seen if seen is not None else set()
        if t.startswith(FLUID_PREFIX):
            kind, raw = "fluid", t[len(FLUID_PREFIX):]
            prefix = FLUID_PREFIX
        else:
            kind, raw = "item", t
            prefix = ""
        if ":" not in raw:
            return set()
        ns, p = raw.split(":", 1)
        out = set()
        for v in tags.get(f"{ns}:{kind}/{p}", ()):
            if not isinstance(v, str):
                continue
            if v.startswith("#"):
                sub = (FLUID_PREFIX if kind == "fluid" else "") + v[1:]
                if sub not in seen:
                    seen.add(sub)
                    out |= members(sub, seen)
            else:
                out.add(prefix + v)
        return out

    recs = load_recipes(idx_dir)
    conf = json.load(open(os.path.join(HERE, "gtnh.json")))

    # 1. GTNH-style uses (always included).
    gtnh_uses = []  # (name, act, needs)
    for rid, spec in conf["parts"].items():
        r = recs.get(rid)
        if r:
            res = results(r)
            act = seed.get(res[0], spec["act"]) if res else spec["act"]
            st = station_of(r.get("type"))
            gtnh_uses.append((rid, max(act, spec["act"]), needs_of(r, st[0] if st else ())))
    for rid, r in conf.get("recipes", {}).items():
        r = recs.get("exile_core:gtnh/" + rid, r)
        res = results(r)
        st = station_of(r.get("type"))
        act = conf["recipes"][rid].get("_act", seed.get(res[0], 0) if res else 0)
        gtnh_uses.append(("exile_core:gtnh/" + rid, act, needs_of(r, st[0] if st else ())))
    lab = {k: v for k, v in json.load(open(LAB)).items() if isinstance(v, dict)}
    roads = []  # (name, out, machine, needs)
    for rid, r in lab.items():
        needs = ["#" + g["tag"] if "tag" in g else g["item"] for g in r["ingredients"]]
        needs += [LAB_NEEDS[n] for n in r.get("needs", []) if n in LAB_NEEDS]
        act = max(seed.get(r["result"]["item"], 0), r.get("ring", 0)) if r["result"]["item"] in seed else r.get("ring", 0)
        gtnh_uses.append((rid, act, sorted(set(needs) - {"minecraft:bucket"})))
        for o in [r["result"]] + r.get("byproducts", []):
            roads.append((rid, o["item"], False, sorted(set(needs))))

    # 2. Index every live craft/machine recipe into candidate roads (for items, fluids, and tags).
    # First collect all referenced tags across GTNH uses and live recipes so member_of is complete.
    all_tags = set()
    for _, _, ns in gtnh_uses:
        all_tags |= {n for n in ns if n.startswith("#")}
    parsed_recs = []  # (rid, typ, res_list, st_list, machine, needs)
    for rid, r in recs.items():
        typ = r.get("type")
        st_info = station_of(typ)
        if st_info is None:
            continue
        st, machine = st_info
        res = results(r)
        cast = (r.get("result") or {}).get("tag") if isinstance(r.get("result"), dict) else None
        if cast:
            res = res + ["#" + cast]
        if not res:
            continue
        needs = needs_of(r, st)
        parsed_recs.append((rid, typ, res, machine, needs))
        all_tags |= {n for n in needs if n.startswith("#")}
        all_tags |= {x for x in res if x.startswith("#")}

    member_of = defaultdict(set)
    tag_of = {}
    for t in all_tags:
        ms = members(t[1:])
        tag_of[t] = ms
        for m in ms:
            member_of[m].add(t)
        acts = [seed[m] for m in ms if m in seed]
        if acts and t not in seed:
            seed[t] = min(acts)

    gtnh_wanted = {n for _, _, ns in gtnh_uses for n in ns}
    parts = sorted(n for n in gtnh_wanted if PARTS.search(n))

    if scope == "gtnh":
        # Legacy scoped road expansion: 3 hops from unplaced GTNH needs and parts.
        wanted = set(gtnh_wanted)
        # A need the ledger places later than its first use is searched too: an earlier road may make it
        # (the item drain pours the scrubber's Act 1 acid into Oritech's Act 7 sulphuric acid fluid).
        need_act = {}
        for _, a, ns in gtnh_uses:
            for n in ns:
                need_act[n] = min(need_act.get(n, 99), a)
        frontier = {n for n in wanted if seed.get(n, 99) > need_act.get(n, 0)} | set(parts)
        for _ in range(3):
            targets = set()
            for n in frontier:
                targets |= tag_of.get(n, set()) | ({n} if not n.startswith("#") else set())
            nxt = set()
            for rid, _, res, machine, needs in parsed_recs:
                hits = [x for x in res if x in targets or (x.startswith("#") and x in frontier | set(parts))]
                if not hits:
                    continue
                for x in hits:
                    for o in [x] + sorted(member_of.get(x, ())):
                        roads.append((rid, o, machine, needs))
                nxt |= {n for n in needs if n not in seed}
            frontier = nxt - wanted
            wanted |= nxt
        roads = sorted(set((a, b, c, tuple(d)) for a, b, c, d in roads))
        return seed, gtnh_uses, roads, parts, (recs, lab, members)

    # 3. Widened whole-pack scope (#3235): every live recipe becomes a road for its outputs (items, fluids, tags).
    by_result = defaultdict(list)  # result_id -> list of (rid, needs)
    for rid, typ, res, machine, needs in parsed_recs:
        for x in res:
            outs = [x] + sorted(member_of.get(x, ()))
            for o in outs:
                roads.append((rid, o, machine, needs))
            if not x.startswith("#") and not x.startswith(FLUID_PREFIX) and typ not in SKIP_USE_TYPES:
                by_result[x].append((rid, needs))
    roads = sorted(set((a, b, c, tuple(d)) for a, b, c, d in roads))

    # Certify once over the full graph so we can select each ledger-placed item's earliest live recipe.
    all_names = sorted(
        set(seed) | {n for _, _, ns in gtnh_uses for n in ns}
        | {o for _, o, _, _ in roads} | {n for *_, ns in roads for n in ns} | set(parts)
    )
    cert, _ = certify(seed, roads, all_names)

    uses = list(gtnh_uses)
    seen_use = {name for name, _, _ in uses}
    for out, candidates in sorted(by_result.items()):
        if out not in seed:
            continue
        act = seed[out]
        # Pick the live recipe whose needs are earliest (or fewest missing if none are ready by `act`).
        def score(cand):
            rid, ns = cand
            miss = sum(1 for n in ns if cert.get(n, (99,))[0] > act)
            worst = max((cert.get(n, (99,))[0] for n in ns), default=0)
            return (miss, worst, len(ns), rid)
        best_rid, best_needs = min(candidates, key=score)
        if best_rid not in seen_use:
            seen_use.add(best_rid)
            uses.append((best_rid, act, best_needs))

    return seed, uses, roads, parts, (recs, lab, members)


def certify(seed, roads, names):
    """Search: when each node is first in hand, and how (its seed, or the road index that makes it), in rank order."""
    cert, rank = {}, 0
    # Index roads by output for fast closure over whole-pack graphs.
    roads_by_need = defaultdict(list)
    zero_need = []
    for k, (_, o, _, ns) in enumerate(roads):
        if not ns:
            zero_need.append(k)
        else:
            for n in ns:
                roads_by_need[n].append(k)
    unmet = [len(set(ns)) for _, _, _, ns in roads]
    # Track which unique needs of each road are still uncertified
    seen_need_certified = set()
    ready_queue = list(zero_need)

    def mark_certified(node, act):
        nonlocal rank
        if node in cert:
            return
        cert[node] = (act, rank, None)  # caller overwrites how when by road
        rank += 1
        if node not in seen_need_certified:
            seen_need_certified.add(node)
            for k in roads_by_need.get(node, ()):
                unmet[k] -= 1
                if unmet[k] == 0:
                    ready_queue.append(k)

    by_seed = defaultdict(list)
    for n in names:
        a = seed.get(n, 99)
        if a <= 10:
            by_seed[a].append(n)

    for a in range(11):
        for n in by_seed.get(a, ()):
            if n not in cert:
                mark_certified(n, a)
        qi = 0
        while qi < len(ready_queue):
            k = ready_queue[qi]
            qi += 1
            o = roads[k][1]
            if o not in cert:
                r = rank
                mark_certified(o, a)
                cert[o] = (a, r, k)
        ready_queue.clear()

    mcert = {}
    for k, (_, o, m, ns) in enumerate(roads):
        if m and all(n in cert for n in ns):
            a = max([cert[n][0] for n in ns] + [0])
            if a < mcert.get(o, (99,))[0]:
                mcert[o] = (a, k)
    return cert, mcert


def compact(seed, uses, roads, parts, cert, mcert):
    """Prune to nodes and roads cited by uses, certs, mcerts and parts so graph.curve stays fast and small."""
    used_roads = sorted({k for _, _, k in cert.values() if k is not None} | {k for _, k in mcert.values()})
    remap = {old: new for new, old in enumerate(used_roads)}
    c_roads = [roads[k] for k in used_roads]
    c_cert = {n: (a, r, None if k is None else remap[k]) for n, (a, r, k) in cert.items()}
    c_mcert = {n: (a, remap[k]) for n, (a, k) in mcert.items()}
    # Keep only names referenced by uses, parts, or transitively by their certificates.
    needed = {n for _, _, ns in uses for n in ns} | set(parts)
    work = list(needed)
    while work:
        n = work.pop()
        if n in c_cert and c_cert[n][2] is not None:
            for dep in c_roads[c_cert[n][2]][3]:
                if dep not in needed:
                    needed.add(dep); work.append(dep)
        if n in c_mcert:
            for dep in c_roads[c_mcert[n][1]][3]:
                if dep not in needed:
                    needed.add(dep); work.append(dep)
    c_cert = {n: v for n, v in c_cert.items() if n in needed}
    c_mcert = {n: v for n, v in c_mcert.items() if n in needed}
    # Second road prune after node prune
    used_roads2 = sorted({k for _, _, k in c_cert.values() if k is not None} | {k for _, k in c_mcert.values()})
    remap2 = {old: new for new, old in enumerate(used_roads2)}
    c_roads = [c_roads[k] for k in used_roads2]
    c_cert = {n: (a, r, None if k is None else remap2[k]) for n, (a, r, k) in c_cert.items()}
    c_mcert = {n: (a, remap2[k]) for n, (a, k) in c_mcert.items()}
    # Re-pack ranks densely (0..N-1) preserving topological order
    ordered = sorted(c_cert.items(), key=lambda kv: kv[1][1])
    c_cert = {n: (a, new_r, k) for new_r, (n, (a, _, k)) in enumerate(ordered)}
    names = sorted(needed | {o for _, o, _, _ in c_roads} | {n for *_, ns in c_roads for n in ns})
    return names, c_roads, c_cert, c_mcert


def emit(seed, uses, roads, parts, ladders, write=True):
    all_names = sorted({n for _, _, ns in uses for n in ns} | {o for _, o, _, _ in roads}
                       | {n for *_, ns in roads for n in ns} | set(parts))
    cert_full, mcert_full = certify(seed, roads, all_names)
    names, c_roads, c_cert, c_mcert = compact(seed, uses, roads, parts, cert_full, mcert_full)
    if write:
        assert len(names) < MAX_IDS and len(c_roads) < MAX_IDS, (
            f"ids ({len(names)} names, {len(c_roads)} roads) pass 15 bits: raise depth() in curve/progression.curve"
        )
        num = {n: i for i, n in enumerate(names)}
        L = ["# Generated by tools/progression/curve_graph.py from the ledger, gtnh.json, the lab's industrial chemistry",
             "# and the live recipes. Do not edit: rerun the script. Ids are numbers; the table below names them.", "",
             "import Base", "import ./progression.curve as P", ""]
        L += [f"# {num[n]:5d} {n}" + (f"  (Act {seed[n]})" if n in seed else "") for n in names]
        lst = lambda xs: "[" + ", ".join(str(num[x]) for x in xs) + "]"
        L += ["", "def seeds() -> +List<P.Seed>:", "  [" + ", ".join(f"P.Seed{{{num[n]}, {seed[n]}}}" for n in names if n in seed) + "]", ""]
        L += ["def uses() -> +List<P.Use>:", "  [" + ",\n   ".join(f"P.Use{{{a}, {lst(ns)}}}" for n, a, ns in uses) + "]", ""]
        L += ["def roads() -> +List<P.Road>:", "  [" + ",\n   ".join(
            f"P.Road{{{num[o]}, {'True' if m else 'False'}{{}}, {lst(ns)}}}" for _, o, m, ns in c_roads) + "]", ""]
        L += ["def parts() -> +List<U32>:", "  " + lst(parts), ""]
        how = lambda k: "P.Seeded{}" if k is None else f"P.ByRoad{{{k}}}"
        L += ["def certs() -> +List<P.Cert>:", "  [" + ",\n   ".join(
            f"P.Cert{{{num[n]}, {a}, {r}, {how(k)}}}" for n, (a, r, k) in sorted(c_cert.items(), key=lambda x: x[1][1])) + "]", ""]
        L += ["def mcerts() -> +List<P.MCert>:", "  [" + ",\n   ".join(
            f"P.MCert{{{num[n]}, {a}, {k}}}" for n, (a, k) in sorted(c_mcert.items())) + "]", ""]
        L += ["def ladders() -> +List<P.Ladder>:", "  [" + ",\n   ".join(
            "P.Ladder{[" + ", ".join(f"P.Rung{{{a}, {y}}}" for a, y in rungs) + "]}" for _, rungs in ladders) + "]", ""]
        L += ["# The ladders, in order: " + "; ".join(f"{n} {r}" for n, r in ladders)]
        L += ["# The uses, in order: " + "; ".join(n for n, _, _ in uses)]
        os.makedirs(os.path.dirname(OUT), exist_ok=True)
        open(OUT, "w").write("\n".join(L) + "\n")
    return c_cert, c_mcert, (len(names), len(c_roads))


def explain(seed, uses, roads, parts, cert, mcert, limit=50):
    """The laws, in Python, naming what fails (the gate only says that a law fails)."""
    bad = 0
    shown = 0
    for name, a, ns in uses:
        miss = [n for n in ns if cert.get(n, (99,))[0] > a]
        if miss:
            bad += 1
            if shown < limit:
                shown += 1
                print(f"inputs_ready: {name} (Act {a}) lacks {miss}")
        for p in [n for n in ns if n in parts and mcert.get(n, (99,))[0] > a]:
            bad += 1
            if shown < limit:
                shown += 1
                print(f"parts_by_machine: {p} has no machine road by Act {a} (needed by {name})")
    if bad > shown:
        print(f"... ({bad - shown} more problem(s) omitted; pass --limit 0 to show all)")
    print(f"{len(uses)} uses, {len(roads)} roads, {len(parts)} parts: {bad} problem(s)")
    return bad


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", default=CONTENT_INDEX)
    ap.add_argument("--scope", choices=("pack", "gtnh"), default="pack",
                    help="pack (default, #3235): all ledger-placed live recipes; gtnh: GTNH-style recipes only")
    ap.add_argument("--explain", action="store_true")
    ap.add_argument("--no-write", action="store_true", help="run checks without writing curve/graph.curve")
    ap.add_argument("--force-write", action="store_true", help="write curve/graph.curve even without content-index")
    ap.add_argument("--limit", type=int, default=50, help="max failures to print with --explain (0 = all)")
    a = ap.parse_args()
    has_index = bool(glob.glob(os.path.join(a.index, "*.json")))
    write = (not a.no_write) and (has_index or a.force_write)
    if not a.no_write and not has_index and not a.force_write:
        print(f"note: content index not found at {a.index}; skipping curve/graph.curve write (pass --force-write to override)")
    seed, uses, roads, parts, (recs, lab, members) = gather(a.index, scope=a.scope)
    conf = json.load(open(os.path.join(HERE, "gtnh.json")))
    declared = {"exile_core:gtnh/" + k: v["_act"] for k, v in conf["recipes"].items() if "_act" in v}
    declared.update({k: v.get("ring", 0) for k, v in lab.items()})
    ladders = []
    if has_index:
        ladders = curve_ladders.ladders(conf.get("ladders", {}), recs, lab, members, seed, declared)
    else:
        print("note: skipping yields_rise ladders (needs full content-index for mod-jar smelting recipes)")
    cert, mcert, (n_names, n_roads) = emit(seed, uses, roads, parts, ladders, write=write)
    action = "curve/graph.curve:" if write else "checked (dry run):"
    print(f"{action} {len(uses)} uses, {n_roads}/{len(roads)} roads (pruned/all), {n_names} nodes, {len(parts)} parts, {len(seed)} seeds")
    if a.explain:
        explain(seed, uses, roads, parts, cert, mcert, limit=(10**9 if a.limit == 0 else a.limit))
        for n, rungs in ladders:
            ok = all(a1 <= a2 and y1 < y2 for (a1, y1), (a2, y2) in zip(rungs, rungs[1:]))
            print(("ok  " if ok else "FAIL") + f" yields_rise: {n}: " + ", ".join(f"Act {act} {y / 1000:g}" for act, y in rungs))


if __name__ == "__main__":
    main()
