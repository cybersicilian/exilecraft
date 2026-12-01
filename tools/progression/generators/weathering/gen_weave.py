#!/usr/bin/env python3
"""Weave Immersive Weathering's moss, cracks and rust through every block family of the pack.

    python3 gen_weave.py --index DIR --mods DIR --repo DIR [--write]

IW's own moss, crack and rust pairs are hard-coded BiMaps (Mossable/Crackable/Rustable); its tags `mossable`,
`crackable`, `rustable` drive nothing for other mods. Its data-driven `block_growths` can turn a ticking block into
another (`target_self`), so every modded weathered pair whose two blocks already exist becomes one growth file. A
`target_self` growth places the target's default state, but Exile Core's GrowthShapeMixin (#648) copies every property
the two blocks share, so shaped pairs (slabs, stairs, walls, pillars) are paired when both blocks have the same
block-state properties. Two-block shapes (doors, beds, tall plants) are left out: only one half would turn.

Pairs are found by name inside one mod (or a mod's weathered copy of a vanilla block): mossy_X, cracked_X, rusty_X or
rusted_X, weathered_X (thatch only). Pairs that IW already weathers, and snowy/sandy copies (IW owns those), are left
out. Writes datapacks/exile-progression/data/immersive_weathering/block_growths/weave/... and two tags, and prints the
pairs and the dynamic bark ids (Moonlight names them immersive_weathering:<ns>/<wood>_bark) for the ledger.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 6 files (20+ lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/weathering/gen_weave.py")
import glob, json, os, re, sys, zipfile

TWO_BLOCK = re.compile(r"_(door|bed|tall_\w+)$")
SHAPED = re.compile(r"_(slab|stairs|stair|wall|fence|fence_gate|door|trapdoor|button|pressure_plate|pillar|pane|bars|"
                    r"bridge|bridge_pier|bridge_stair|pier|railing|balcony|platform|path|carpet|layer|vertical_slab|"
                    r"stairs_left|stairs_right)$")
KINDS = {"mossy": "moss", "cracked": "crack", "rusty": "rust", "rusted": "rust"}
IW_HANDLED = {  # vanilla blocks IW already weathers in code (Mossable/Crackable BiMaps)
    "moss": {"minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:bricks", "minecraft:stone",
             "minecraft:chiseled_stone_bricks"},
    "crack": {"minecraft:stone_bricks", "minecraft:bricks", "minecraft:nether_bricks",
              "minecraft:polished_blackstone_bricks", "minecraft:deepslate_bricks", "minecraft:deepslate_tiles",
              "minecraft:prismarine_bricks", "minecraft:end_stone_bricks"},
}
SKIP_NS = {"immersive_weathering", "minecraft", "tfmg"}  # tfmg: its reinforcement is a blast furnace part
SKIP_PAIR = {"botania:petal_apothecary",  # holds water and items; replacing the block would drop its contents
             "minecraft:oak_planks"}  # IW never moss-covers planks; every dock by the water would turn


def blocks_by_ns(index):
    out = {}
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        for b in d.get("blocks", []):
            out[b] = d.get("jar", "")
    return out


class States:
    """Reads blockstate files from the installed jars and our mods' resources."""

    def __init__(self, mods, repo, jar_of):
        self.mods, self.repo, self.jar_of, self.zips = mods, repo, jar_of, {}

    def raw(self, bid):
        ns, path = bid.split(":")
        rel = f"assets/{ns}/blockstates/{path}.json"
        for p in glob.glob(os.path.join(self.repo, "mods/*/src/main/resources", rel)):
            return json.load(open(p, encoding="utf-8"))
        jar = self.jar_of.get(bid)
        if not jar:
            return None
        z = self.zips.get(jar)
        if z is None:
            try:
                z = self.zips[jar] = zipfile.ZipFile(os.path.join(self.mods, jar))
            except Exception:
                self.zips[jar] = False
                return None
        if not z:
            return None
        try:
            return json.loads(z.read(rel))
        except Exception:
            return None

    def props(self, bid):
        """The block-state property names, read from its blockstate file, or None when unknown.

        Vanilla blockstates aren't in the mods folder: a vanilla block counts as one-state unless its name is shaped."""
        if bid.startswith("minecraft:"):
            return None if SHAPED.search(bid.split(":")[1]) else frozenset()
        s = self.raw(bid)
        if s is None:
            return None
        names = set()
        for key in (s.get("variants") or {}):
            names.update(kv.split("=")[0] for kv in key.split(",") if "=" in kv)
        for part in s.get("multipart") or []:
            when = part.get("when") or {}
            for cond in when.get("OR", when.get("AND", [when])):
                names.update(cond)
        if not s.get("variants") and not s.get("multipart"):
            return None
        return frozenset(names)

    def same_shape(self, a, b):
        """True when a growth from a to b keeps the shape: both blocks have the same properties (#648)."""
        pa, pb = self.props(a), self.props(b)
        return pa is not None and pa == pb


def find_pairs(blocks, states):
    pairs = []
    for b in sorted(blocks):
        ns, path = b.split(":")
        if ns in SKIP_NS or ns == "chipped" and path.startswith("chipped_"):
            continue
        for pre, kind in list(KINDS.items()) + [("weathered", "age"), ("aged", "age")]:
            if not path.startswith(pre + "_"):
                continue
            base = path[len(pre) + 1:]
            if kind == "age" and "thatch" not in base:
                continue
            cands = [f"{ns}:{base}", f"{ns}:{base}s", f"{ns}:{base.rstrip('s')}", f"minecraft:{base}"]
            if pre == "aged":
                cands = [f"{ns}:weathered_{base}"]
            src = next((c for c in cands if c in blocks), None)
            if not src or src in IW_HANDLED.get(kind, ()) or src in SKIP_PAIR:
                continue
            if TWO_BLOCK.search(base) or TWO_BLOCK.search(src.split(":")[1]):
                continue
            if states.same_shape(src, b):
                pairs.append((kind, src, b))
    return pairs


def neighbor(tag):
    return {"type": "neighbor_based_generation",
            "must_have": {"predicate_type": "minecraft:tag_match", "tag": tag},
            "must_not_have": {"predicate_type": "minecraft:block_match", "block": "minecraft:lava"}}


def growth(src, dst, chance, area=None, ticks=None, rarity=2):
    g = {"_comment": f"Pack weave (docs/progression/families/weathering.md): {src} weathers into {dst}.",
         "growth_chance": chance, "target_self": True, "owners": [src],
         "replacing_target": {"predicate_type": "minecraft:always_true"},
         "position_predicates": [{"type": "pos_random", "rarity": rarity}],
         "growth_for_face": [{"growth": [{"data": {"block": {"Name": dst}}, "weight": 1}]}]}
    if area:
        g["area_condition"] = area
    if ticks:
        g["tick_sources"] = ticks
    return g


def files_for(kind, src, dst):
    if kind == "moss":
        return {"": growth(src, dst, 0.02, neighbor("immersive_weathering:weave/moss_sources"))}
    if kind == "crack":
        return {"": growth(src, dst, 0.02, neighbor("immersive_weathering:crack_source"))}
    if kind == "rust":
        wet = {"type": "neighbor_based_generation",
               "must_have": {"predicate_type": "immersive_weathering:fluid_match", "fluids": "#minecraft:water"}}
        return {"": growth(src, dst, 0.03, wet), "_rain": growth(src, dst, 0.05, None, ["rain"], 1)}
    return {"_rain": growth(src, dst, 0.05, None, ["rain"], 1)}  # thatch ages in the rain


def dynamic_barks(blocks):
    """Moonlight wood types (planks with a log or stem) outside vanilla, as IW names their bark items."""
    out = []
    for b in sorted(blocks):
        ns, path = b.split(":")
        if ns in ("minecraft", "dynamictrees", "everycomp", "chipped") or not path.endswith("_planks") or "/" in path:
            continue
        name = path[:-7]
        logs = [f"{ns}:{name}_{x}" for x in ("log", "stem", "stalk")] + [f"{ns}:log_{name}"]
        if any(l in blocks for l in logs):
            burns = not any(f"{ns}:{name}_{x}" in blocks for x in ("stem", "hyphae")) or ns == "minecraft"
            out.append(f"immersive_weathering:{ns}/{name}_{'bark' if burns else 'scales'}")
    return out


def main(argv):
    arg = lambda k, d=None: argv[argv.index(k) + 1] if k in argv else d
    index, mods, repo = arg("--index"), arg("--mods"), arg("--repo")
    jar_of = blocks_by_ns(index)
    blocks = set(jar_of)
    for p in glob.glob(os.path.join(repo, "mods/*/src/main/resources/assets/*/blockstates/*.json")):
        ns = p.split("/assets/")[1].split("/")[0]
        blocks.add(f"{ns}:{os.path.basename(p)[:-5]}")
    states = States(mods, repo, jar_of)
    pairs = find_pairs(blocks, states)
    root = os.path.join(repo, "datapacks/exile-progression/data/immersive_weathering")
    out = {}
    for kind, src, dst in pairs:
        for suffix, body in files_for(kind, src, dst).items():
            ns, path = dst.split(":")
            out[f"block_growths/weave/{kind}/{ns}/{path}{suffix}.json"] = body
    req = lambda ids: [{"id": i, "required": False} for i in sorted(ids)]
    mossy = [d for k, _, d in pairs if k == "moss"]
    cracked = [d for k, _, d in pairs if k == "crack"]
    out["tags/block/mossy.json"] = {"replace": False, "values": req(mossy)}
    out["tags/block/cracked.json"] = {"replace": False, "values": req(cracked)}
    out["tags/block/weave/moss_sources.json"] = {"replace": False, "values": [
        "#immersive_weathering:moss_source", "#immersive_weathering:mossy"]}
    if "--write" in argv:
        old = glob.glob(os.path.join(root, "block_growths/weave/**/*.json"), recursive=True)
        for p in old:
            os.remove(p)
        for rel, body in out.items():
            p = os.path.join(root, rel)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w", encoding="utf-8") as f:
                json.dump(body, f, indent=2)
                f.write("\n")
    json.dump({"pairs": pairs, "barks": dynamic_barks(blocks)}, sys.stdout, indent=1)


if __name__ == "__main__":
    main(sys.argv[1:])
