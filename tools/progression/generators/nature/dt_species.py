#!/usr/bin/env python3
"""Exile Core's Dynamic Trees species (#812): every wood gets a living tree (README rule 1, Dynamic Trees owns trees).

    python3 tools/progression/generators/nature/dt_species.py [--run PACK_RUN] [--check]

Reads dt_woods/*.json beside this file (the one declaration, a file per wood mod: families, leaves and species; ids
are unique across files) and writes, under
mods/exile-core/src/main/resources:

    trees/exile_core/{families,leaves_properties,species,soil_properties}/*.json   what Dynamic Trees builds blocks from
    trees/exile_core/jo_codes/*.txt                                   the shapes world generation grows, per species
    assets/exile_core/{blockstates,models}/...                        branch, stripped branch, surface root, leaves,
                                                                      sapling, seed, rooty soil
    data/exile_core/loot_table/{blocks,trees/...}/*.json              leaves, voluntary seed drops, felled branches
    data/dynamictrees/tags/{block,item}/*.json                        leaves, saplings, seeds, branches that burn,
                                                                      rooty soils

Textures come from the wood's own mod, read from its jar in the pack run (default pack-run/client/mods): the log's
model gives bark and rings, the primitive leaves' blockstate gives the leaves model, the primitive sapling's item model
gives the seed sprite (our own textures/item/<species>_seed.png, drawn by tools/textures/item_drafts.py, wins). A wood whose mod has no jar there is written with the conventional paths and reported.
World generation (trees/exile_core/world_gen) and the cancellers stay hand-kept: they are choices per biome.

dt_woods/<mod>.json, per entry (anything under "extra" is merged into the Dynamic Trees JSON as is):
  families.<id>: mod, log, stripped_log?, type?, burns? (default true; false files the branches as fungus branches,
                 like crimson), name (the branch's name), extra?, common?
                 (its common species: default the species of the family's own id, else the first by id),
                 log_item? (what felled branches drop, default the log), drops? (loot entries added to the felled
                 branches' table, rolled once a tree: amber, resin); extra.generate_surface_root writes the root's model
  leaves.<id>:   primitive, type?, model? (the primitive's model when its first blockstate variant is not the plain
                 leaves), extra?, drops? (loot entries added to every leaves table: fruit, nuts, resin), leaves_item?
                 (what sheared leaves drop, default the primitive: the kept leaves when the primitive was merged);
                 type dynamictrees:palm writes the frond blockstate and models, their sprite frond? (default the
                 leaves texture; ours are drawn by tools/textures/designs_palms.py for the fronds' UV, #1313);
                 type dynamictrees:wart (a fungus's cap, like crimson) is the block <id>_wart, which drops its primitive
  species.<id>:  family (ours, or another pack's such as "dynamictrees:oak"; then log? names its log, default
                 minecraft:<name>_log), leaves (ours, or a full id such as dynamictrees:bare), sapling?, name, seed_name?,
                 fruit? (a fruits entry the species hangs from its leaves), season? (spring, summer, autumn or winter:
                 when the fruit sets, as a Serene Seasons offset), seed_drop? (an item id its leaves and voluntary
                 drops give instead of its own seed, or false for none: a grafted tree doesn't come true from seed),
                 sapling_model? (parent, default dynamictrees:block/smartmodel/sapling), sapling_textures? (its
                 textures, default leaves and log: a cactus's are bottom, side and top), fruit_feature? (the feature
                 that sets its fruit, default fruit; a cactus's is dynamictreesplus:cactus_fruit), jo_codes? (a species whose
                 JoCodes, read from the pack run's jars, this one grows from in world generation, or a list of
                 "radius:code" lines; Dynamic Trees generates nothing for a species without codes, so a species
                 without the field takes its shape's default donor (default_jo_codes, #1370); roots codes, lines
                 starting *, are left out), extra?.
                 Every species gets a seed and sapling (Dynamic Trees gives them only to a family's common species)
                 unless extra turns generate_seed off. A mushroom names cap (ours, or a full id such as
                 dynamictreesplus:red_mushroom) instead of leaves: it is a dynamictreesplus:mushroom species, its
                 sapling a small cap (Dynamic Trees+'s mushroom_round), its sapling and seed in #fungus_caps; mod?
                 guards a species whose mod is not its family's (another pack's family, or a fruit tree on our wood). Its family is a dynamictreesplus:mushroom (type, and stick
                 air in extra), with bark? and rings? when the stem's blockstate is a multipart
  caps.<id>:     primitive (the huge mushroom block), item (what a broken cap drops), mod?, extra?, drops? (loot entries
                 added to the felled caps' table): a Dynamic Trees+ cap, blocks <id>_cap and <id>_cap_center drawn
                 from the primitive's blockstate, with Dynamic Trees+'s red mushroom loot
  soils.<id>:    primitive, acceptable? (default ["dirt_like"]), extra?: a modded ground trees root in (a rooty block)
  fruits.<id>:   item, sprite? (default the item's own), extra?: a Dynamic Trees fruit block <id>_fruit hanging under
                 the leaves, four ages, the item when ripe (like dynamictrees:apple)
  pods.<id>:     name? (default the item's, else the id's), item?, ages (one per age: null, or {texture, uv, size} a flat patch on the bark), minimum_radius?,
                 extra?: a Dynamic Trees pod block <id> on thick trunks (like cocoa); no item means no loot
  files.<path>:  any extra file, written as is (palm fronds' models and the like)
Every block and item Dynamic Trees registers from these files is named in exile_core's en_us.json (Dynamic Trees
names none at run time; its lang_overrides only feed its own data generation): branches and saplings by the family's
and species' name, leaves, caps, soils and fruit by their primitive's own name.
Exit 1 with --check when a written file would change (CI: the table and the resources must agree).
"""
import argparse, glob, json, os, re, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "../../../.."))
RES = os.path.join(ROOT, "mods/exile-core/src/main/resources")
NS = "exile_core"
SHEARS_OR_SILK = {"condition": "minecraft:any_of", "terms": [
    {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
    {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
SEED = {"type": "dynamictrees:seed_item", "conditions": [
    {"condition": "minecraft:survives_explosion"},
    {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.015625, 0.03125, 0.046875, 0.0625]},
    {"condition": "dynamictrees:seasonal_seed_drop_chance"}]}
STICKS = {"type": "minecraft:item", "name": "minecraft:stick", "conditions": [
    {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.02, 0.022222223, 0.025, 0.033333335, 0.1]}],
    "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}, "add": False},
                  {"function": "minecraft:explosion_decay"}]}


WART = "dynamictrees:wart"
SEASON = {"spring": -1.0, "summer": 0.0, "autumn": 1.0, "winter": 2.0}   # Dynamic Trees fruits peaks mid-summer (1.5)
FRUIT_SIZES = [(2, 1, 0), (3, 3, 0), (5, 5, 0), (5, 5, 1)]   # width, height, stem per age: dynamictrees:apple's

# JoCodes (#1370): Dynamic Trees' Species.generate places nothing for a species without codes, and codes are branch
# shapes only (the species' own wood and leaves fill them). A species without jo_codes takes the default donor of its
# shape: its type, else its growth logic kit, else the Dynamic Trees family it borrows, else oak. Small trees (signal
# energy 10 or less) take the small donor of their shape, bushes (2 or less) the undergrowth. No jar ships palm codes
# (Dynamic Trees has the palm type but no palm species), so palms get plain trunks, radius + 4..6 blocks tall, whose
# top end the palm crown grows from. JoCode packs two moves a character, high bits first: J is up, up; P is up, end.
SHAPE_OF_TYPE = {"dynamictrees:palm": "palm", "dynamictrees:swamp": "swamp", "dynamictrees:nether_fungus": "fungus"}
SHAPE_OF_KIT = {"dynamictrees:conifer": "spruce", "dynamictrees:jungle": "jungle", "dynamictrees:dark_oak": "dark_oak",
                "dynamictrees:palm": "palm"}
DONOR = {"oak": "dynamictrees:oak", "birch": "dynamictrees:birch", "spruce": "dynamictrees:spruce",
         "jungle": "dynamictrees:jungle", "acacia": "dynamictrees:acacia", "dark_oak": "dynamictrees:dark_oak",
         "cherry": "dynamictrees:cherry", "mangrove": "dynamictrees:mangrove", "swamp": "dynamictrees:swamp_oak",
         "fungus": "dynamictrees:crimson",
         "palm": [f"{r}:" + "J" * (h // 2) + "P" * (h % 2) for r in range(8, 1, -1) for h in (r + 4, r + 5, r + 6)]}
SMALL = {"oak": "dynamictrees:apple_oak", "jungle": "dynamictrees:cocoa", "spruce": "dtterralith:sparse_spruce"}
UNDERGROWTH = {"jungle": "dynamictrees:jungle_undergrowth"}


def default_jo_codes(s):
    """The donor a species without jo_codes grows from in world generation: its shape's (see DONOR)."""
    e, fam = s.get("extra", {}), s["family"]
    kit = e.get("growth_logic_kit")
    kit = kit.get("name") if isinstance(kit, dict) else kit
    borrowed = fam.split(":")[1] if fam.startswith("dynamictrees:") else None
    shape = SHAPE_OF_TYPE.get(e.get("type")) or SHAPE_OF_KIT.get(kit) or (borrowed if borrowed in DONOR else "oak")
    energy = e.get("signal_energy", 12.0)
    if energy <= 2:
        return UNDERGROWTH.get(shape, "dynamictrees:oak_undergrowth")
    return SMALL.get(shape, DONOR[shape]) if energy <= 10 else DONOR[shape]


def pool(*entries, conditions=None):
    p = {"rolls": 1.0, "bonus_rolls": 0.0, "entries": list(entries)}
    if conditions:
        p["conditions"] = conditions
    return p


def table(seq, *pools):
    return {"type": "minecraft:block", "pools": list(pools), "random_sequence": f"{NS}:{seq}"}


def seed_entry(drop):
    """The leaves' seed entry: the species' own seed, another item (seed_drop), or none (seed_drop false)."""
    if drop is None:
        return SEED
    return {"type": "minecraft:item", "name": drop, "conditions": SEED["conditions"]} if drop else None


def hanging(size, stem):
    """A fruit's model: its sprite on two crossed planes hanging from the block's top, like dynamictrees:apple's."""
    lo, hi, top = 8 - size / 2, 8 + size / 2, 16 - stem
    rot = {"angle": 45, "axis": "y", "origin": [8, 8, 8], "rescale": True}
    face = {"uv": [0, 0, 16, 16], "texture": "#fruit"}
    return {"ambientocclusion": False, "render_type": "minecraft:cutout", "textures": {"particle": "#fruit"},
            "elements": [{"from": [lo, top - size, 8], "to": [hi, top, 8], "shade": False, "rotation": rot,
                          "faces": {"north": face, "south": face}},
                         {"from": [8, top - size, lo], "to": [8, top, hi], "shade": False, "rotation": rot,
                          "faces": {"east": face, "west": face}}]}


def patch(age, radius):
    """A pod's model at one age on a trunk of one radius: a flat patch on the bark (facing south: the trunk is south)."""
    if not age:
        return {"textures": {"particle": "minecraft:block/oak_log"}, "elements": []}
    (w, h), z = age["size"], 24 - radius - 0.02
    return {"ambientocclusion": False, "render_type": "minecraft:cutout",
            "textures": {"particle": age["texture"], "patch": age["texture"]},
            "elements": [{"from": [8 - w / 2, 8 - h / 2, z], "to": [8 + w / 2, 8 + h / 2, z],
                          "faces": {"north": {"uv": age["uv"], "texture": "#patch"}}}]}


class Jars:
    """Asset lookups across the pack run's jars: first jar that has the path wins."""

    def __init__(self, run):
        self.files = {}
        for jar in sorted(glob.glob(os.path.join(run, "client/mods/*.jar"))):
            try:
                z = zipfile.ZipFile(jar)
            except zipfile.BadZipFile:
                continue
            for n in z.namelist():
                if (n.startswith("assets/") and n.endswith(".json")) or (n.startswith("trees/") and n.endswith(".txt")):
                    self.files.setdefault(n, (z, n))
        self.missing, self.no_codes = [], []
        self.lang = {}   # our mods' sources first (the pack run's jars may be stale), then the jars
        for p in sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/assets/*/lang/en_us.json"))):
            self.lang.update(json.load(open(p)))
        for n, (z, _) in self.files.items():
            if n.endswith("/lang/en_us.json"):
                try:
                    for k, v in json.loads(z.read(n)).items():
                        self.lang.setdefault(k, v)
                except ValueError:
                    pass

    def name(self, rid, kind="block"):
        """An id's English name: its own mod's (block, else item), else the id in title case."""
        ns, path = rid.split(":", 1)
        kinds = (kind, "item" if kind == "block" else "block")
        hit = next((self.lang[k] for k in (f"{t}.{ns}.{path}" for t in kinds) if k in self.lang), None)
        return hit or path.replace("_", " ").title()

    def jo_codes(self, species):
        """A species' JoCodes from the jars (trees/<ns>/jo_codes/<path>.txt), without roots codes; None when absent.
        A list is codes as they are ("radius:code" lines)."""
        if isinstance(species, list):
            return "".join(line + "\n" for line in species)
        ns, path = species.split(":", 1)
        hit = self.files.get(f"trees/{ns}/jo_codes/{path}.txt")
        if not hit:
            self.missing.append(species + " (jo codes)")
            return None
        lines = hit[0].read(hit[1]).decode().splitlines()
        return "".join(line.strip() + "\n" for line in lines if line.strip() and not line.startswith("*"))

    def json(self, rid, kind):
        ns, path = rid.split(":", 1)
        hit = self.files.get(f"assets/{ns}/{kind}/{path}.json")
        if not hit:
            return None
        try:
            return json.loads(hit[0].read(hit[1]))
        except ValueError:
            return None

    def model(self, rid):
        """The parent-resolved textures of a block or item model id."""
        tex, seen = {}, set()
        while rid and rid not in seen:
            seen.add(rid)
            rid = rid if ":" in rid else "minecraft:" + rid
            m = self.json(rid, "models")
            if not m:
                break
            for k, v in m.get("textures", {}).items():
                tex.setdefault(k, v)
            rid = m.get("parent")
        return {k: self.deref(v, tex) for k, v in tex.items()}

    @staticmethod
    def deref(v, tex, depth=0):
        while v.startswith("#") and depth < 8:
            v, depth = tex.get(v[1:], v), depth + 1
        return v if ":" in v or v.startswith("#") else "minecraft:" + v

    def state_model(self, block):
        """The first model a block's blockstate names (variants or multipart)."""
        s = self.json(block, "blockstates")
        if not s:
            self.missing.append(block)
            return None
        for _, v in sorted((s.get("variants") or {}).items(), key=lambda kv: "snowy=true" in kv[0]):
            v = v[0] if isinstance(v, list) else v
            return v.get("model")
        for part in s.get("multipart", []):
            a = part.get("apply")
            a = a[0] if isinstance(a, list) else a
            return a.get("model")
        return None

    def log_textures(self, log):
        tex = self.model(self.state_model(log) or "")
        ns, name = log.split(":", 1)
        return (tex.get("side") or tex.get("all") or f"{ns}:block/{name}",
                tex.get("end") or tex.get("top") or f"{ns}:block/{name}_top")

    def leaves_texture(self, model, primitive):
        tex = self.model(model or "")
        ns, name = primitive.split(":", 1)
        return tex.get("all") or tex.get("leaves") or next(iter(tex.values()), f"{ns}:block/{name}")

    def sprite(self, sapling):
        ns, name = sapling.split(":", 1)
        item = self.model(f"{ns}:item/{name}")
        if item.get("layer0"):
            return item["layer0"]
        block = self.model(self.state_model(sapling) or f"{ns}:block/{name}")
        return block.get("cross") or block.get("plant") or f"{ns}:block/{name}"


def palm_leaves(lid, primitive_model, frond, core):
    """A palm's leaves block as Dynamic Trees' PalmLeavesStateGenerator draws it: fronds at distance 1-2, the crown's
    core (top, then bottom) at 3 and 4, and the primitive leaves model at the crown's centre and further out (5-7)."""
    m = f"{NS}:block/{lid}"
    return {
        f"assets/{NS}/models/block/{lid}_fronds.json": {"loader": "dynamictrees:large_palm_fronds", "textures": {"frond": frond}},
        f"assets/{NS}/models/block/{lid}_core_top.json": {"parent": "dynamictrees:block/smartmodel/palm/core_top",
                                                           "textures": {"frond": frond}},
        f"assets/{NS}/models/block/{lid}_core_bottom.json": {"parent": "dynamictrees:block/smartmodel/palm/core_bottom",
                                                              "textures": {"core_bottom": core}},
        f"assets/{NS}/blockstates/{lid}_leaves.json": {"multipart": [
            {"apply": {"model": f"{m}_fronds"}, "when": {"distance": "1|2"}},
            {"apply": {"model": f"{m}_core_top"}, "when": {"distance": "3"}},
            {"apply": {"model": f"{m}_core_bottom"}, "when": {"distance": "4"}},
            {"apply": {"model": primitive_model},
             "when": {"OR": [{"direction": "0", "distance": "1|2"}, {"distance": "5|6|7"}]}}]}}


AGES = "1|2|3|4|5|6|7|8"
SILK = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
    {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}


def vanilla_cap_state(prim):
    """Vanilla's huge mushroom block blockstate (no jar in the pack run holds it): outside model on a face that shows,
    the inside model where the face is hidden."""
    out, faces = prim.replace(":", ":block/", 1), (("north", {}), ("east", {"y": 90}), ("south", {"y": 180}),
                                                     ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90}))
    return {"multipart": [{"apply": {"model": out, **({"uvlock": True, **r} if r else {})}, "when": {d: "true"}} for d, r in faces]
            + [{"apply": {"model": "minecraft:block/mushroom_block_inside", **({"uvlock": False, **r} if r else {})},
                "when": {d: "false"}} for d, r in faces]}


VANILLA_CAPS = {p: vanilla_cap_state(p) for p in ("minecraft:red_mushroom_block", "minecraft:brown_mushroom_block")}


def cap_files(cid, c, jars, put):
    """A Dynamic Trees+ cap: its properties, the cap and cap-centre blockstates drawn from the primitive huge mushroom
    block's (a six-face multipart, like vanilla's, or one model), and Dynamic Trees+'s red mushroom loot. Returns the
    cap's outside texture (the sapling's cap)."""
    prim, item = c["primitive"], c["item"]
    put(f"trees/{NS}/cap_properties/{cid}.json", {"only_if_loaded": c.get("mod") or prim.split(":")[0],
                                                   "primitive_cap": prim, "mushroom_item": item, **c.get("extra", {})})
    state = jars.json(prim, "blockstates") or VANILLA_CAPS.get(prim) or {}
    face = {json.dumps(p.get("when"), sort_keys=True): (p["apply"][0] if isinstance(p["apply"], list) else p["apply"])["model"]
            for p in state.get("multipart", [])}
    outside, inside = face.get('{"north": "true"}'), face.get('{"north": "false"}')
    if outside and inside:
        tex = lambda m: (lambda t: t.get("texture") or t.get("all") or next(iter(t.values()), m))(jars.model(m))
        out_tex, in_tex = tex(outside), tex(inside)
        age0 = f"{NS}:block/mushroom/{cid}_cap_center_age0"
        put(f"assets/{NS}/models/block/mushroom/{cid}_cap_center_age0.json", {
            "parent": "minecraft:block/cube_bottom_top", "textures": {"bottom": in_tex, "side": out_tex, "top": out_tex}})
        put(f"assets/{NS}/blockstates/{cid}_cap.json", state)
        put(f"assets/{NS}/blockstates/{cid}_cap_center.json", {"multipart": [
            {"apply": {"model": age0}, "when": {"age": "0"}},
            {"apply": {"model": outside, "uvlock": True, "x": 270}, "when": {"age": AGES}},
            *[{"apply": {"model": inside, **rot}, "when": {"age": AGES}}
              for rot in ({}, {"y": 90}, {"y": 180}, {"y": 270}, {"x": 90})]]})
    else:   # one model for every face (the Undergarden's caps)
        model = jars.state_model(prim) or prim.replace(":", ":block/", 1)
        t = jars.model(model)
        out_tex = t.get("all") or t.get("texture") or next(iter(t.values()), model)
        for name in (f"{cid}_cap", f"{cid}_cap_center"):
            put(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": {"model": model}}})
    kept = {"type": "minecraft:item", "name": prim, "conditions": [SILK]}
    put(f"data/{NS}/loot_table/blocks/{cid}_cap.json", table(f"blocks/{cid}_cap", pool({"type": "minecraft:alternatives", "children": [
        kept, {"type": "minecraft:item", "name": item, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": -6.0, "max": 2.0}, "add": False},
            {"function": "minecraft:limit_count", "limit": {"min": 0.0}}, {"function": "minecraft:explosion_decay"}]}]})))
    felled = pool({"type": "minecraft:alternatives", "children": [kept, {"type": "minecraft:item", "name": item}]},
                  conditions=[{"condition": "minecraft:table_bonus", "enchantment": "minecraft:silk_touch",
                               "chances": [0.2, 0.2333333, 0.2666666, 0.3]}])
    put(f"data/{NS}/loot_table/trees/mushroom_caps/{cid}.json", table(f"trees/mushroom_caps/{cid}", felled,
                                                                       *[pool(e) for e in c.get("drops", [])]))
    return (out_tex,)


def ref(rid):
    """Our id for a bare name, or the full id as given (another pack's leaves)."""
    return rid if ":" in rid else f"{NS}:{rid}"


def build(woods, jars):
    out = {}

    def put(path, obj):
        out[path] = obj

    lang = {}   # every block and item Dynamic Trees registers from these files: it names none of them itself

    def named(kind, rid, text):
        lang[f"{kind}.{NS}.{rid}"] = text

    fams, leaves, species = woods.get("families", {}), woods.get("leaves", {}), woods.get("species", {})
    caps = woods.get("caps", {})
    tags = {k: [] for k in ("block/leaves", "block/saplings", "block/branches_that_burn", "block/rooty_soil",
                            "block/stripped_branches_that_burn", "item/seeds", "item/branches_that_burn",
                            "block/fungus_branches", "block/stripped_fungus_branches", "item/fungus_branches",
                            "block/wart_blocks", "block/fungus_caps", "item/fungus_caps")}
    for fid, f in sorted(fams.items()):
        mine = [s for s, sp in sorted(species.items()) if sp["family"] == fid]   # the family's namesake, else the first
        common = f.get("common") or (fid if fid in mine else next(iter(mine), None))
        fam = {"only_if_loaded": f["mod"]} if f.get("mod") else {}
        if f.get("type"):
            fam["type"] = f["type"]
        crown = ("common_cap", species[common]["cap"]) if common and species[common].get("cap") else \
            ("common_leaves", species[common]["leaves"] if common else None)
        fam.update({"common_species": f"{NS}:{common}", crown[0]: ref(crown[1]) if crown[1] else None,
                    "primitive_log": f["log"], "max_branch_radius": 8, "lang_overrides": {"branch": f["name"]}})
        if f.get("stripped_log"):
            fam["primitive_stripped_log"] = f["stripped_log"]
        else:
            fam["generate_stripped_branch"] = False
        fam.update(f.get("extra", {}))
        put(f"trees/{NS}/families/{fid}.json", {k: v for k, v in fam.items() if v is not None})
        named("block", f"{fid}_branch", f["name"])
        if f.get("stripped_log"):
            named("block", f"stripped_{fid}_branch", "Stripped " + f["name"])
        if fam.get("generate_surface_root"):
            named("block", f"{fid}_root", re.sub(r" Tree$", "", f["name"]) + " Roots")
        bark, rings = jars.log_textures(f["log"])
        bark, rings = f.get("bark", bark), f.get("rings", rings)   # a multipart stem's faces aren't its first model
        variants = [("", f["log"], bark, rings)]
        if f.get("stripped_log"):
            sb, sr = jars.log_textures(f["stripped_log"])
            sb, sr = f.get("stripped_bark", sb), f.get("stripped_rings", sr)
            variants.append(("stripped_", f["stripped_log"], sb, sr))
        for pre, _, b, r in variants:
            name = f"{pre}{fid}_branch"
            put(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": {"model": f"{NS}:block/{name}"}}})
            put(f"assets/{NS}/models/block/{name}.json", {"loader": f.get("branch_loader", "dynamictrees:branch"),
                                                          "textures": {"bark": b, "rings": r}})
            if not pre:
                put(f"assets/{NS}/models/item/{name}.json", {"parent": "dynamictrees:item/branch",
                                                             "textures": {"bark": b, "rings": r}})
            kind = "branches_that_burn" if f.get("burns", True) else "fungus_branches"
            tags[f"block/{'stripped_' if pre else ''}{kind}"].append(f"{NS}:{name}")
            if not pre:
                tags[f"item/{kind}"].append(f"{NS}:{name}")
        if fam.get("generate_surface_root"):
            put(f"assets/{NS}/blockstates/{fid}_root.json", {"variants": {"": {"model": f"{NS}:block/{fid}_root"}}})
            put(f"assets/{NS}/models/block/{fid}_root.json", {"loader": "dynamictrees:surface_root", "textures": {"bark": bark}})
        put(f"data/{NS}/loot_table/trees/branches/{fid}.json", table(
            f"trees/branches/{fid}",
            pool({"type": "minecraft:item", "name": f.get("log_item", f["log"]), "functions": [
                {"function": "dynamictrees:multiply_logs_count"}, {"function": "minecraft:explosion_decay"}]}),
            *([] if fam.get("stick") == "air" else [pool({"type": "minecraft:item", "name": "minecraft:stick", "functions": [
                {"function": "dynamictrees:multiply_sticks_count"}, {"function": "minecraft:explosion_decay"}]})]),
            *[pool(e) for e in f.get("drops", [])]))

    def log_of_species(s):   # ours, or another pack's family (dynamictrees:oak), which names its log
        return fams[s["family"]]["log"] if ":" not in s["family"] else s.get("log", "minecraft:%s_log" % s["family"].split(":")[1])

    leaf_models, log_of = {}, {s["leaves"]: log_of_species(s) for s in species.values() if "leaves" in s}
    seed_of = {sp["leaves"]: sp["seed_drop"] for sp in species.values() if "seed_drop" in sp and "leaves" in sp}
    cap_faces = {cid: cap_files(cid, c, jars, put) for cid, c in sorted(caps.items())}
    for cid, c in caps.items():
        for block in (f"{cid}_cap", f"{cid}_cap_center"):
            named("block", block, jars.name(c["primitive"]))
    for lid, l in sorted(leaves.items()):
        props = {"primitive_leaves": l["primitive"]}
        if l.get("type"):
            props["type"] = l["type"]
        mod = l.get("mod") or l["primitive"].split(":")[0]
        props = {"only_if_loaded": mod, **props, **l.get("extra", {})}
        put(f"trees/{NS}/leaves_properties/{lid}.json", props)
        named("block", f"{lid}_{'wart' if l.get('type') == WART else 'leaves'}", jars.name(l["primitive"]))
        model = l.get("model") or jars.state_model(l["primitive"])
        leaf_models[lid] = (model, jars.leaves_texture(model, l["primitive"]))
        model = model or l["primitive"].replace(":", ":block/", 1)
        if l.get("type") == "dynamictrees:palm":
            out.update(palm_leaves(lid, model, l.get("frond") or leaf_models[lid][1], jars.log_textures(log_of[lid])[0]))
        elif l.get("type") in (None, WART):   # other special leaves bring their own state and models through "files"
            put(f"assets/{NS}/blockstates/{lid}_{'wart' if l.get('type') else 'leaves'}.json", {"variants": {"": {"model": model}}})
        extra = [pool(e) for e in l.get("drops", [])]
        not_sheared = [{"condition": "minecraft:inverted", "term": SHEARS_OR_SILK}]
        seed = seed_entry(seed_of.get(lid))
        if l.get("type") == WART:   # a cap block: it drops itself, like Dynamic Trees' crimson wart
            tags["block/wart_blocks"].append(f"{NS}:{lid}_wart")
            put(f"data/{NS}/loot_table/blocks/{lid}_wart.json", table(f"blocks/{lid}_wart", pool(
                {"type": "minecraft:item", "name": l["primitive"]}, conditions=[{"condition": "minecraft:survives_explosion"}]), *extra))
        else:
            tags["block/leaves"].append(f"{NS}:{lid}_leaves")
            put(f"data/{NS}/loot_table/blocks/{lid}_leaves.json", table(
                f"blocks/{lid}_leaves",
                pool({"type": "minecraft:alternatives", "children": [
                    {"type": "minecraft:item", "name": l.get("leaves_item", l["primitive"]), "conditions": [SHEARS_OR_SILK]},
                    *([seed] if seed else [])]}),
                pool(STICKS, conditions=not_sheared), *extra))
        put(f"data/{NS}/loot_table/trees/leaves/{lid}.json",
            table(f"trees/leaves/{lid}", *([pool(seed)] if seed else []), pool(STICKS), *extra))

    for sid, s in sorted(species.items()):
        ours = ":" not in s["family"]   # else another pack's family (dynamictrees:oak): guard on the leaves' mod
        log, cap = log_of_species(s), s.get("cap")
        crown = ("cap_properties", cap) if cap else ("leaves_properties", s["leaves"])
        if ours:   # mod? guards a species of another pack's wood on ours (a fruit tree on its rootstock)
            sp = {"only_if_loaded": s["mod"]} if s.get("mod") else {}
        elif s.get("mod") or cap:
            sp = {"only_if_loaded": s.get("mod") or (caps.get(cap) or {}).get("mod") or ref(cap).split(":")[0]}
        else:
            sp = {"only_if_loaded": leaves[s["leaves"]].get("mod") or leaves[s["leaves"]]["primitive"].split(":")[0]}
        if cap:
            sp["type"] = "dynamictreesplus:mushroom"
        sp.update({"family": f"{NS}:{s['family']}" if ours else s["family"], crown[0]: ref(crown[1]),
                   "generate_seed": True, "generate_sapling": True})
        if s.get("sapling"):
            sp["primitive_sapling"] = s["sapling"]
        else:   # Dynamic Trees makes a seed and sapling only for a primitive sapling or a family's common species
            sp.update({"generate_seed": True, "generate_sapling": True})
        sp["lang_overrides"] = {"species": s["name"], "seed": s.get("seed_name", s["name"] + " Seed")}
        sp.update(s.get("extra", {}))
        if s.get("fruit"):
            sp["fruits"] = [f"{NS}:{s['fruit']}"]
            sp["features"] = sp.get("features", []) + [{"name": s.get("fruit_feature", "fruit"),
                                                         "properties": {"fruit": f"{NS}:{s['fruit']}"}}]
        if s.get("season"):
            sp["seasonal_offsets"] = {"fruiting": {"temperate": SEASON[s["season"]], "cold": SEASON[s["season"]]}}
        put(f"trees/{NS}/species/{sid}.json", sp)
        named("species", sid, s["name"])
        named("item", f"{sid}_seed", sp["lang_overrides"]["seed"])
        named("block", f"{sid}_sapling", sp["lang_overrides"]["seed"] if cap else re.sub(r" Tree$", "", s["name"]) + " Sapling")
        codes = jars.jo_codes(s.get("jo_codes") or default_jo_codes(s))
        if codes:
            put(f"trees/{NS}/jo_codes/{sid}.txt", codes)
        elif not os.path.exists(os.path.join(RES, f"trees/{NS}/jo_codes/{sid}.txt")):
            jars.no_codes.append(sid)   # no donor in the pack run and none committed: it would never generate
        if not sp["generate_seed"]:
            continue
        bark = fams[s["family"]].get("bark") if ours else None
        bark = bark or jars.log_textures(log)[0]
        if cap:   # a mushroom's sapling is a small cap on a stem, as Dynamic Trees+'s
            textures, parent = {"cap": cap_faces.get(cap, (bark,))[0], "stem": bark}, "dynamictrees:block/smartmodel/mushroom_round"
        else:
            textures = s.get("sapling_textures") or {
                "leaves": leaf_models[s["leaves"]][1] if s["leaves"] in leaf_models else bark, "log": bark}
            parent = "dynamictrees:block/smartmodel/sapling"
        put(f"assets/{NS}/blockstates/{sid}_sapling.json", {"variants": {"": {"model": f"{NS}:block/saplings/{sid}"}}})
        put(f"assets/{NS}/models/block/saplings/{sid}.json", {"parent": s.get("sapling_model", parent),
                                                               "render_type": "minecraft:cutout_mipped", "textures": textures})
        own = os.path.exists(os.path.join(RES, f"assets/{NS}/textures/item/{sid}_seed.png"))  # drawn: item_drafts.py
        put(f"assets/{NS}/models/item/{sid}_seed.json", {"parent": "dynamictrees:item/standard_seed",
                                                          "textures": {"layer0": f"{NS}:item/{sid}_seed" if own
                                                                       else jars.sprite(s["sapling"]) if s.get("sapling")
                                                                       else "dynamictrees:item/oak_seed"}})
        drop = s.get("seed_drop", f"{NS}:{sid}_seed")
        put(f"data/{NS}/loot_table/trees/voluntary/{sid}.json", table(f"trees/voluntary/{sid}", *([pool(
            {"type": "minecraft:item", "name": drop,
             "conditions": [{"condition": "dynamictrees:voluntary_seed_drop_chance", "rarity": 1.0}]})] if drop else [])))
        tags["block/fungus_caps" if cap else "block/saplings"].append(f"{NS}:{sid}_sapling")   # as Dynamic Trees+ files
        tags["item/fungus_caps" if cap else "item/seeds"].append(f"{NS}:{sid}_seed")            # its mushrooms

    for oid, o in sorted(woods.get("soils", {}).items()):
        props = {"only_if_loaded": o["primitive"].split(":")[0], "primitive_soil": o["primitive"],
                 "acceptable_soils": o.get("acceptable", ["dirt_like"]), **o.get("extra", {})}
        put(f"trees/{NS}/soil_properties/{oid}.json", props)
        named("block", f"rooty_{oid}", "Rooty " + jars.name(o["primitive"]))
        put(f"assets/{NS}/blockstates/rooty_{oid}.json", {"multipart": [
            {"apply": {"model": jars.state_model(o["primitive"]) or o["primitive"].replace(":", ":block/", 1)}},
            {"apply": {"model": "dynamictrees:block/roots"}}]})
        tags["block/rooty_soil"].append(f"{NS}:rooty_{oid}")

    for fid, fr in sorted(woods.get("fruits", {}).items()):
        block, (ns, name) = f"{fid}_fruit", fr["item"].split(":", 1)
        # Dynamic Trees checks only_if_loaded for every registry entry (JsonRegistryResourceLoader.prepareJson), fruits too (#1315).
        named("block", block, jars.name(fr["item"], "item"))
        put(f"trees/{NS}/fruits/{fid}.json", {"only_if_loaded": fr.get("mod") or ns, "block_registry_name": block,
                                              "item_stack": fr["item"], "block_shapes": [
            {"function": "fruit", "parameters": {"width": w, "height": h, "stem_length": st}} for w, h, st in FRUIT_SIZES],
            **fr.get("extra", {})})
        sprite = fr.get("sprite") or jars.model(f"{ns}:item/{name}").get("layer0") or f"{ns}:item/{name}"
        put(f"assets/{NS}/blockstates/{block}.json", {"variants": {
            f"age={a}": {"model": f"{NS}:block/fruit/{fid}_age{a}"} for a in range(len(FRUIT_SIZES))}})
        for a, (w, h, st) in enumerate(FRUIT_SIZES):
            put(f"assets/{NS}/models/block/fruit/hanging_age{a}.json", hanging(h + 1, st))
            put(f"assets/{NS}/models/block/fruit/{fid}_age{a}.json",
                {"parent": f"{NS}:block/fruit/hanging_age{a}", "textures": {"fruit": sprite}})
        put(f"data/{NS}/loot_table/blocks/{block}.json", table(f"blocks/{block}", pool(
            {"type": "minecraft:item", "name": fr["item"], "functions": [{"function": "minecraft:explosion_decay"}],
             "conditions": [{"condition": "minecraft:block_state_property", "block": f"{NS}:{block}",
                             "properties": {"age": str(len(FRUIT_SIZES) - 1)}}]})))

    for pid, pd in sorted(woods.get("pods", {}).items()):
        ages, low = pd["ages"], pd.get("minimum_radius", 4)
        sides = {"south": 0, "west": 90, "north": 180, "east": 270}
        shape = {"function": "pod", "parameters": {"width": 4, "height": 5, "stem_length": 4, "side_offset": 5}}
        mod = pd.get("mod") or (pd["item"] if pd.get("item") else next(g["texture"] for g in ages if g)).split(":")[0]
        named("block", pid, pd.get("name") or (jars.name(pd["item"], "item") if pd.get("item") else pid.replace("_", " ").title()))
        put(f"trees/{NS}/pods/{pid}.json", {"only_if_loaded": mod, "block_registry_name": pid,
                                            **({"item_stack": pd["item"]} if pd.get("item") else {}),
                                            "max_age": len(ages) - 1, "minimum_radius": low, "block_shapes": {
            side: [{**shape, "parameters": {**shape["parameters"], "side": side}} for _ in ages] for side in sides},
            **pd.get("extra", {})})
        put(f"assets/{NS}/blockstates/{pid}.json", {"variants": {
            f"age={a},facing={side},radius_offset={r}": {"model": f"{NS}:block/pod/{pid}_age{a}_radius{r}", **({"y": y} if y else {})}
            for a in range(len(ages)) for side, y in sides.items() for r in range(low, 9)}})
        for a, age in enumerate(ages):
            for r in range(low, 9):
                put(f"assets/{NS}/models/block/pod/{pid}_age{a}_radius{r}.json", patch(age, r))
        put(f"data/{NS}/loot_table/blocks/{pid}.json", table(f"blocks/{pid}", *([pool(
            {"type": "minecraft:item", "name": pd["item"], "conditions": [{"condition": "minecraft:block_state_property",
             "block": f"{NS}:{pid}", "properties": {"age": str(len(ages) - 1)}}]})] if pd.get("item") else [])))

    for tag, values in tags.items():   # required: false, so a wood whose mod is absent leaves no broken tag
        if not values:
            continue
        put(f"data/dynamictrees/tags/{tag}.json", {"replace": False,
                                                   "values": [{"id": v, "required": False} for v in sorted(values)]})
    for path, obj in woods.get("files", {}).items():
        put(path, obj)
    return out, lang


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", default=os.path.join(ROOT, "pack-run"), help="a pack run with client/mods (worktrees: the main checkout's)")
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    woods = {}
    for path in sorted(glob.glob(os.path.join(HERE, "dt_woods", "*.json"))):
        for section, entries in json.load(open(path)).items():
            if section.startswith("_"):
                continue
            clash = set(entries) & set(woods.setdefault(section, {}))
            if clash:
                sys.exit(f"{os.path.basename(path)}: {section} already declared: {', '.join(sorted(clash))}")
            woods[section].update(entries)
    jars = Jars(a.run)
    out, lang = build(woods, jars)
    stale = []
    lang_path = os.path.join(RES, f"assets/{NS}/lang/en_us.json")   # shared: only our keys change, in place or appended
    shared = json.load(open(lang_path))
    if any(shared.get(k) != v for k, v in lang.items()):
        stale.append(os.path.relpath(lang_path, RES))
        if not a.check:
            shared.update(lang)
            open(lang_path, "w").write(json.dumps(shared, indent=2, ensure_ascii=False) + "\n")
    for path, obj in sorted(out.items()):
        full = os.path.join(RES, path)
        text = obj if isinstance(obj, str) else json.dumps(obj, indent=2) + "\n"
        if os.path.exists(full) and open(full).read() == text:
            continue
        stale.append(path)
        if not a.check:
            os.makedirs(os.path.dirname(full), exist_ok=True)
            open(full, "w").write(text)
    if jars.missing:
        print("no blockstate in the pack run for:", ", ".join(sorted(set(jars.missing))), file=sys.stderr)
    if jars.no_codes:   # #1370: a species without JoCodes never grows in world generation
        print("species without JoCodes:", ", ".join(sorted(jars.no_codes)), file=sys.stderr)
    print(f"{len(out)} files, {len(lang)} names, {len(stale)} {'stale' if a.check else 'written'}")
    sys.exit(1 if a.check and (stale or jars.no_codes) else 0)


if __name__ == "__main__":
    main()
