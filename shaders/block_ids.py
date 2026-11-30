#!/usr/bin/env python3
"""Sort every modded block in the pack into Exile Lantern's material ids.

    python3 shaders/block_ids.py [PACK_RUN]   # writes shaders/exile-lantern/block.mods.properties

Reads the jars pack/tools/boot-test.sh installed (PACK_RUN, default pack-run/: client/mods and server/mods) and the
Exile mods' resource roots. A block's group comes from what the game data says about it, not from a hand list:
its blockstate (lit, half), its model's parent (leaves, cross, crop) and the pickaxe-mineable tag (stone and
metal), with the name only to tell a lantern from a crate or quartz from oak. build.py merges the result into the
zip's block.properties; the hand-written block.properties (vanilla, Exile) always wins, so a hand id is never
moved by this file. Ids Iris doesn't find are skipped, so a cut mod's blocks are harmless.
"""
import glob, json, os, re, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
OUT = os.path.join(HERE, "exile-lantern", "block.mods.properties")

# Material ids (lib/common.glsl). Order is priority: a block lands in the first group that takes it.
LEAVES, PLANT, PLANT_TALL, FLAME, GLOW, GLASS, GLOSSY, POLISHED, METAL, WORN = (
    10001, 10002, 10003, 10020, 10021, 10040, 10050, 10051, 10052, 10053)
TITLES = {
    LEAVES: "Leaves and vines: sway, and glow when the sun is behind them.",
    PLANT: "Short plants, saplings and crops (cross and crop models): the tip sways.",
    PLANT_TALL: "Upper halves of tall plants.",
    FLAME: "Flames and lamps (lit ones only, where the block has a lit state): only the hot texels glow.",
    GLOW: "Whole-block glow.",
    GLASS: "Glass: tinted light through it, from Hearth.",
    GLOSSY: "Glossy: glazed, concrete, quartz, marble, obsidian, amethyst, prismarine (pickaxe blocks).",
    POLISHED: "Polished and dressed stone, bricks and tiles (pickaxe blocks): a soft sheen and deep mortar lines.",
    METAL: "Bright metal blocks, casings and plates (pickaxe blocks): reflections tinted by the metal.",
    WORN: "Weathered copper: half metal, half verdigris.",
}

def tokens(name):
    return set(name.split("_"))

FLAME_WORDS = {"torch", "lantern", "lanterns", "candle", "candles", "campfire", "sconce", "brazier", "fire", "lamp", "lamps",
               "firepit", "fireplace", "chandelier"}
HEARTH_WORDS = {"furnace", "stove", "oven", "kiln", "smoker", "grill", "forge", "hearth", "foundry", "bloomery", "smeltery"}
DARK_WORDS = {"unlit", "snuffed", "extinguished", "burnt", "spent", "dead", "off", "broken", "coral", "proof", "resistant",
              "charge", "charred"}
GLOW_WORDS = {"froglight", "glowstone", "shroomlight", "glowshroom", "glowing"}
GLOSSY_WORDS = {"glazed", "concrete", "quartz", "marble", "obsidian", "amethyst", "prismarine", "porcelain", "enamel",
                "lacquered", "jade", "onyx"}
DRESSED_WORDS = {"polished", "smooth", "bricks", "brick", "tiles", "tile", "cut", "chiseled", "pillar", "pavers", "paving",
                 "carved", "engraved", "masonry", "ashlar"}
METALS = {"iron", "gold", "golden", "copper", "brass", "zinc", "bronze", "steel", "tin", "lead", "silver", "nickel",
          "aluminum", "aluminium", "platinum", "titanium", "electrum", "invar", "constantan", "osmium", "uranium", "cobalt",
          "manyullyn", "netherite", "signalum", "lumium", "enderium", "tungsten", "chromium", "mithril", "gravitite",
          "zanite", "hepatizon", "slimesteel", "queens", "metal", "industrial"}
METAL_SHAPES = {"block", "casing", "plate", "plates", "sheet", "sheetmetal", "beam", "girder", "bars", "chain", "pipe",
                "tank", "grate", "anvil", "door", "trapdoor", "ladder", "scaffolding", "shingles", "frame", "panel"}
CRYSTAL_WORDS = {"cluster", "bud", "crystal", "crystals", "cobweb", "web", "shard", "geode"}
ROUGH_WORDS = {"rough", "raw", "ore", "dust", "powder", "cluster", "bud", "deposit", "rubble", "debris", "cobbled", "cobblestone"}
WEATHERED = {"exposed", "weathered", "oxidized"}


class Dir:
    """A resource root read like a jar."""
    def __init__(self, root):
        self.root = root
        self.names = [os.path.relpath(os.path.join(d, f), root).replace(os.sep, "/") for d, _, fs in os.walk(root) for f in fs]
    def namelist(self): return self.names
    def read(self, n):
        with open(os.path.join(self.root, n), "rb") as f: return f.read()


def sources(run):
    jars = sorted(glob.glob(os.path.join(run, "client", "mods", "*.jar")))
    seen = {os.path.basename(j) for j in jars}
    jars += [j for j in sorted(glob.glob(os.path.join(run, "server", "mods", "*.jar"))) if os.path.basename(j) not in seen]
    roots = [r for r in sorted(glob.glob(os.path.join(REPO, "mods", "*", "src", "main", "resources"))) if "exile-lens" not in r]
    return jars + roots


def load(z, n):
    try: return json.loads(z.read(n))
    except Exception: return None


def scan(run):
    """{block id: {"props": {name: set(values)}, "parents": set(model parents)}}, and the pickaxe tag's members."""
    blocks, tags = {}, {}
    for src in sources(run):
        try: z = zipfile.ZipFile(src) if src.endswith(".jar") else Dir(src)
        except (OSError, zipfile.BadZipFile): continue
        names = set(z.namelist())
        for n in sorted(names):
            m = re.match(r"data/([^/]+)/tags/blocks?/(.+)\.json$", n)
            if m:
                j = load(z, n) or {}
                key = f"{m.group(1)}:{m.group(2)}"
                vals = [v if isinstance(v, str) else v.get("id", "") for v in j.get("values", [])]
                tags.setdefault(key, set()).update(vals)
                continue
            m = re.match(r"assets/([^/]+)/blockstates/([^/]+)\.json$", n)
            if not m or m.group(1) == "minecraft": continue
            bid = f"{m.group(1)}:{m.group(2)}"
            if bid in blocks: continue
            bs = load(z, n) or {}
            props, models = {}, set()
            for key, v in (bs.get("variants") or {}).items():
                for kv in key.split(","):
                    if "=" in kv:
                        k, val = kv.split("=", 1)
                        props.setdefault(k, set()).add(val)
                models.update(x["model"] for x in (v if isinstance(v, list) else [v]) if isinstance(x, dict) and "model" in x)
            for part in bs.get("multipart") or []:
                for k, val in (part.get("when") or {}).items():
                    if k not in ("OR", "AND") and isinstance(val, str): props.setdefault(k, set()).update(val.split("|"))
                a = part.get("apply")
                models.update(x["model"] for x in (a if isinstance(a, list) else [a]) if isinstance(x, dict) and "model" in x)
            parents = set()
            for model in sorted(models)[:4]:
                cur = model
                for _ in range(6):
                    ns, _, path = cur.partition(":") if ":" in cur else ("minecraft", "", cur)
                    j = load(z, f"assets/{ns}/models/{path}.json") if f"assets/{ns}/models/{path}.json" in names else None
                    if not j or not j.get("parent"): break
                    cur = j["parent"]
                    parents.add(cur.split(":")[-1].removeprefix("block/"))
            blocks[bid] = {"props": props, "parents": parents}
    return blocks, resolve(tags, "minecraft:mineable/pickaxe")


def resolve(tags, key, seen=None):
    seen = seen if seen is not None else set()
    if key in seen: return set()
    seen.add(key)
    out = set()
    for v in tags.get(key, ()):
        v = v.rstrip("?")
        if v.startswith("#"): out |= resolve(tags, v[1:], seen)
        else: out.add(v)
    return out


def classify(bid, info, pickaxe):
    """[(material id, iris entry)] for one block, or []."""
    name = bid.split(":")[1]
    t = tokens(name)
    props, parents = info["props"], info["parents"]
    lit = "lit" in props and "true" in props["lit"]
    if name.startswith("potted_") or "pot" in t: return []
    if t & DARK_WORDS: return []
    # Light first: a lantern of brass is a lantern. A block with a lit state glows only when lit.
    plant = parents & {"cross", "tinted_cross", "crop", "flower_bed", "cross_emissive"} and not t & CRYSTAL_WORDS
    if {"sea", "lantern"} <= t and not plant: return [(GLOW, bid)]
    if lit and t & (FLAME_WORDS | HEARTH_WORDS): return [(FLAME, f"{bid}:lit=true")]
    if t & FLAME_WORDS and "lit" not in props and "powered" not in props: return [(FLAME, bid)]
    if t & GLOW_WORDS and "lit" not in props and not plant: return [(GLOW, bid)]
    if "glass" in t and not t & {"door", "trapdoor", "bottle", "jar", "cup", "bowl", "shard", "shards", "item"}:
        return [(GLASS, bid)]
    if name.endswith("leaves") or "leaves" in parents or name.endswith(("_vine", "_vines", "_vines_plant")):
        return [(LEAVES, bid)]
    if plant:
        half = props.get("half", set())
        if half >= {"lower", "upper"}: return [(PLANT, f"{bid}:half=lower"), (PLANT_TALL, f"{bid}:half=upper")]
        return [(PLANT, bid)]
    if bid not in pickaxe or t & ROUGH_WORDS: return []
    if t & METALS:
        if "copper" in t and t & WEATHERED: return [(WORN, bid)]
        if t & METAL_SHAPES or name.endswith("_block"): return [(METAL, bid)]
    if t & GLOSSY_WORDS: return [(GLOSSY, bid)]
    if t & DRESSED_WORDS: return [(POLISHED, bid)]
    return []


def write(groups):
    lines = ["# Generated by shaders/block_ids.py from the pack's jars; do not edit (edit block.properties to override).",
             "# build.py merges these into the zip's block.properties after the hand-written ids, which win.", ""]
    for mat in sorted(groups):
        ids = sorted(groups[mat])
        lines.append(f"# {TITLES[mat]} ({len(ids)})")
        body = " \\\n  ".join(" ".join(ids[i:i + 8]) for i in range(0, len(ids), 8))
        lines.append(f"block.{mat} = {body}")
        lines.append("")
    with open(OUT, "w") as f: f.write("\n".join(lines))


def main():
    run = sys.argv[1] if len(sys.argv) > 1 else os.path.join(REPO, "pack-run")
    if not os.path.isdir(os.path.join(run, "client", "mods")):
        raise SystemExit(f"no {run}/client/mods: run pack/tools/boot-test.sh (or packwiz-installer) first")
    blocks, pickaxe = scan(run)
    groups = {}
    for bid in sorted(blocks):
        for mat, entry in classify(bid, blocks[bid], pickaxe):
            groups.setdefault(mat, set()).add(entry)
    write(groups)
    print(f"{len(blocks)} modded blocks; " + ", ".join(f"{m}: {len(v)}" for m, v in sorted(groups.items())) + f" -> {os.path.relpath(OUT, REPO)}")


if __name__ == "__main__":
    main()
