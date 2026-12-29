#!/usr/bin/env python3
"""No static trees (README rule 1: Dynamic Trees owns trees): list what still places a static tree.

    python3 tools/pack-audit/static_trees.py [--run PACK_RUN] [--report]

Reads the data in vanilla's and NeoForge's jars (where Gradle or the launcher keeps them; a note says when one is
missing, and the biomes and tags it would give are then not checked), in the pack's jars and the jars inside them
(PACK_RUN/client/mods, or PACK_RUN/mods for an instance folder; default pack-run) and in our mods and data packs
(ours win for a path, and our own jars in the pack are skipped). It lists:

- every biome's placed feature that still places a static tree after the biome modifiers and Dynamic Trees' feature
  cancellers. A static tree is a feature with a trunk placer or trunk provider whose blocks are wood, a mod's own tree
  feature type, or a huge fungus, nested in other features too (and, where an id has no JSON, vanilla's tree names).
- every template pool element that places one (a village's or a camp's decor tree).
- every CODE_PLACED feature, which a mod's Java places by key (Blooming Nature's oasis palms), still a static tree.
- our own Java that names vanilla's tree features.

Cancelled means what Dynamic Trees 1.7.2 does: the cancellers whose selector takes the biome are pooled (types,
namespaces and stages; a canceller without stages works in vegetal decoration only), and a feature goes when it is in
one of those stages and shows a tree of those namespaces. A tree nested in a selector shows; one nested in a patch
does not (RandomPatch and the like hide it), so that needs a remove_features modifier. Kept: the placed features in
#dynamictrees:feature_canceller_exclusions, and EXCEPTIONS below, each with its reason. Structure templates with trees
built into them are not read, but a pool that still offers one of TEMPLATE_TREES (pieces that are mostly a static tree,
#1735) is listed; nor are the optional packs some mods carry (dtterralith's resourcepacks/). Exit 1 when one is left, unless --report. StaticTreesGameTest (mods/exile-core) is the
in-game twin, which also sees biomes built in code.
"""
import argparse, glob, io, json, os, re, sys, tomllib, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DATA = re.compile(r"^data/([^/]+)/(worldgen/biome|worldgen/placed_feature|worldgen/configured_feature"
                  r"|worldgen/template_pool|neoforge/biome_modifier|tags/worldgen/biome|tags/worldgen/placed_feature)"
                  r"/(.+)\.json$")
CANCELLERS = re.compile(r"^trees/[^/]+/world_gen/feature_cancellers\.json$")
VANILLA_TREE = re.compile(r"^minecraft:(trees_.*|.*_tree(_.*)?|fancy_oak.*|oak(_.*)?|birch(_.*)?|super_birch.*|spruce.*"
                          r"|pine.*|mega_.*|jungle_bush|acacia.*|mangrove(_checked|_tall.*)?|cherry.*"
                          r"|dark_forest_vegetation|bamboo_vegetation|dark_oak.*|azalea_tree|tall_mangrove.*)$")
# Mod tree features with their own feature type and no trunk placer (autumnity:maple_tree, spawn:date_tree,
# alexscaves:pewen_tree): a type whose path has a "tree" word. Dynamic Trees' own features are the living trees, and coral
# "trees" (spawn:deep_coral_tree) are reef, not wood.
MOD_TREE_TYPE = re.compile(r"^(?!minecraft:|dynamictrees:|.*coral)[^:]+:(.*_)?tree(_.*)?$")
WOOD = re.compile(r"(?<!mushroom)_(log|stem|wood|hyphae|leaves)$")
TREE_KEYS = ("trunk_placer", "trunk_provider")   # vanilla's tree config, and the Twilight Forest's giant trees
DATA_FORMAT = 48   # 1.21.1's
KEPT = "dynamictrees:feature_canceller_exclusions"
STEPS = ("raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures", "strongholds",
         "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration", "top_layer_modification")
SHOWS = {"minecraft:random_selector", "minecraft:simple_random_selector", "minecraft:random_boolean_selector"}
CANCELLER_OF = {"minecraft:huge_fungus": "fungus", "minecraft:root_system": "rooted_tree"}   # else "tree"
# Static trees the pack keeps, by placed feature or pool, with why (docs/progression/DESIGN-CALLS.md, the #812 audit).
EXCEPTIONS = {
    r"incendium:castle/.*": "potted fungi in the Nether castle's farms and statues, part of the building",
    r"trek:(village/.*|feature/tree/(oak|pine|spruce|swamp_oak))": "only Trek's villages use these, and they are off",
}
# Structure pieces that are mostly a static tree built into the template (#1735): no pool may offer one. They are out
# of their pools in datapacks/exile-world; MVS's lil house and tree monument and Trek's elven tree are whole structures,
# off by their structure sets in datapacks/exile-progression (not read here). create_ltab:dark_forest/dark_tree is kept:
# it is the descent hall's entrance.
TEMPLATE_TREES = {"nova_structures:remnant/remnant_tree", "nova_structures:ruin_town/ruin_town_event_20",
                  "irons_spellbooks:evoker_fort/halves/tree", "create_ltab:ruins/ruin19", "create_ltab:deco/plains_deco15",
                  "explorify:dark_forest_settlement/centre/02"}
# Configured features a mod's Java feature places by key, out of every canceller's sight: each must be overridden to a
# living tree (exile_core:species), so it is checked wherever the mod is in the pack.
CODE_PLACED = {
    **{f"aether:{name}_tree": "Aether island and seasonal trees" for name in ("skyroot", "holiday", "golden_oak", "crystal")},
    "bloomingnature:trees/fan_palm/fan_palm": "bloomingnature:oasis_pond plants two to four round its pond",
}


def rid(x):
    return x if ":" in x else "minecraft:" + x


def base_jars():
    """Vanilla's client jar and NeoForge's universal jar (vanilla's and the c: data), where Gradle or a launcher keeps them."""
    home, out = os.path.expanduser("~"), []
    launchers = [home + "/Library/Application Support/minecraft", home + "/.minecraft"]
    for what, pats in (("vanilla", [home + "/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"]
                        + [d + "/versions/1.21.1/1.21.1.jar" for d in launchers]),
                       ("NeoForge", [home + "/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/21.1.*/*/neoforge-*-universal.jar"]
                        + [d + "/libraries/net/neoforged/neoforge/21.1.*/neoforge-*-universal.jar" for d in launchers])):
        hit = next((sorted(g)[-1] for g in map(glob.glob, pats) if g), None)
        if hit:
            out.append(hit)
        else:
            print(f"NOTE: {what}'s data was not found: its biomes and tags are not checked", file=sys.stderr)
    return out


def jars(path):
    """(file name, open jar) for a jar and, after it, the jars inside it."""
    try:
        z = zipfile.ZipFile(path)
    except zipfile.BadZipFile:
        return
    yield z
    for n in z.namelist():
        if n.startswith("META-INF/jarjar/") and n.endswith(".jar"):
            yield from jars(io.BytesIO(z.read(n)))


def overlays(z):
    """The prefixes of a jar's data this game version reads, in the order they win: the root, then its overlays."""
    out = [""]
    try:
        for e in json.loads(z.read("pack.mcmeta"))["overlays"]["entries"]:
            f = e["formats"]
            lo, hi = (f, f) if isinstance(f, int) else f if isinstance(f, list) else (f["min_inclusive"], f["max_inclusive"])
            if lo <= DATA_FORMAT <= hi:
                out.append(e["directory"] + "/")
    except (KeyError, ValueError, TypeError):
        pass   # no overlays
    return out


def mod_ids(z):
    try:
        return {m["modId"] for m in tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode()).get("mods", [])}
    except (KeyError, ValueError):
        return set()


def load(run):
    """({(kind, id): json}, the canceller entries, the loaded mod ids): the base jars, the pack's, then our sources."""
    files, cancellers, mods = {}, [], {"minecraft", "neoforge"}

    def take(path, raw):
        if CANCELLERS.search(path):
            cancellers.extend(json.loads(raw))
            return
        m = DATA.search(path)
        if m:
            ns, kind, name = m.groups()
            try:
                j = json.loads(raw)
            except ValueError:
                return
            key = (kind, f"{ns}:{name}")
            if not isinstance(j, dict):
                return
            if kind.startswith("tags/") and key in files and not j.get("replace"):
                j = {"values": files[key].get("values", []) + j.get("values", [])}  # tags merge across packs
            files[key] = j
    packed = [p for d in ("client/mods", "mods") for p in sorted(glob.glob(os.path.join(run, d, "*.jar")))
              if not os.path.basename(p).startswith("exile")]
    for jar in base_jars() + packed:
        for z in jars(jar):
            mods |= mod_ids(z)
            for pre in overlays(z):
                for n in z.namelist():
                    rel = n[len(pre):]
                    if n.startswith(pre) and n.endswith(".json") and (DATA.search(rel) or CANCELLERS.search(rel)):
                        take(rel, z.read(n))
    mods |= {os.path.basename(d).replace("-", "_") for d in glob.glob(f"{ROOT}/mods/exile-*")}
    for base in glob.glob(f"{ROOT}/mods/*/src/main/resources") + glob.glob(f"{ROOT}/datapacks/*"):
        for p in glob.glob(f"{base}/**/*.json", recursive=True):
            rel = os.path.relpath(p, base)
            if DATA.search(rel) or CANCELLERS.search(rel):
                with open(p, "rb") as f:
                    take(rel, f.read())
    return files, cancellers, mods


def nested(o):
    """Features a config names: the values of "feature", "features" and "default" keys (ids or inline)."""
    if isinstance(o, dict):
        for k, v in o.items():
            if k in ("feature", "features", "default", "placed_feature"):
                for x in v if isinstance(v, list) else [v]:
                    if isinstance(x, (str, dict)):
                        yield x
            if isinstance(v, (dict, list)):
                yield from nested(v)
    elif isinstance(o, list):
        for x in o:
            yield from nested(x)


def wooden(config):
    """Whether a tree's trunk and leaves are wood: a "tree" of basalt, glowstone or water is a shape, not a tree."""
    names = [n for k in ("trunk_provider", "foliage_provider", "stem_state", "hat_state") if k in config
             for n in re.findall(r'"(?:Name|id)": "([^"]+)"', json.dumps(config[k]))]
    return not names or any(WOOD.search(n) for n in names)


class Pack:
    def __init__(self, files, cancellers, mods=None):
        self.f, self.cancellers, self.mods, self._tags = files, cancellers, mods, {}

    def tag(self, kind, t):
        """Members of a tag, nested tags expanded."""
        key = (kind, rid(t.lstrip("#")))
        if key not in self._tags:
            self._tags[key] = set()
            vals = (self.f.get((kind, key[1])) or {}).get("values", [])
            for v in vals:
                v = v.get("id") if isinstance(v, dict) else v
                self._tags[key] |= self.tag(kind, v) if v.startswith("#") else {rid(v)}
        return self._tags[key]

    def biomes(self, sel):
        """A biome modifier's biomes field: an id, a #tag or a list."""
        if isinstance(sel, str):
            return self.tag("tags/worldgen/biome", sel) if sel.startswith("#") else {rid(sel)}
        return set().union(*(self.biomes(s) for s in sel)) if isinstance(sel, list) else set()

    def placed(self, sel):
        """A modifier's or a biome step's features: an id, a #tag or a list."""
        if isinstance(sel, str):
            return self.tag("tags/worldgen/placed_feature", sel) if sel.startswith("#") else {rid(sel)}
        return set().union(*(self.placed(s) for s in sel)) if isinstance(sel, list) else set()

    def met(self, j):
        """Whether a file's neoforge:conditions hold (mod_loaded, not, and, or, false; any other counts as met)."""
        def ok(c):
            t = rid(c.get("type", "")).split(":")[1]
            if t == "mod_loaded":
                return self.mods is None or c["modid"] in self.mods
            if t == "not":
                return not ok(c["value"])
            if t in ("and", "or"):
                return (all if t == "and" else any)(map(ok, c["values"]))
            return t != "false"
        return all(map(ok, j.get("neoforge:conditions", [])))

    def configured(self, x):
        """The configured feature JSON a reference (a placed or configured id, or inline) comes to; None when unknown."""
        if isinstance(x, str):
            x = self.f.get(("worldgen/placed_feature", rid(x)), x)
        if isinstance(x, dict) and "type" not in x:
            x = x.get("feature")   # a placed feature: it names a configured one, often of its own id
        if isinstance(x, str):
            x = self.f.get(("worldgen/configured_feature", rid(x)))
        return x if isinstance(x, dict) and "type" in x else None

    def trees(self, x, shows=True, seen=()):
        """(feature type, whether Dynamic Trees' cancellers see it) for every static tree a feature reference places."""
        c = self.configured(x)
        if c is None:
            name = x if isinstance(x, str) else x.get("feature") if isinstance(x, dict) else None
            if isinstance(name, str) and VANILLA_TREE.match(rid(name)):
                yield "minecraft:tree", shows
            return
        if any(c is s for s in seen):
            return
        t, cfg = rid(c["type"]), c.get("config") or {}
        if any(k in cfg for k in TREE_KEYS) or t == "minecraft:huge_fungus":
            if wooden(cfg):
                yield t, shows
        elif MOD_TREE_TYPE.match(t) or t in {"exile_wilderness:redwood", "the_sift:cave_willow", "exile_frontier:glassed_tree"}:
            yield t, shows
        elif t == "minecraft:root_system":
            if any(True for r in nested(cfg) for _ in self.trees(r, shows, (*seen, c))):
                yield t, shows
        else:
            for r in nested(cfg):
                yield from self.trees(r, shows and t in SHOWS, (*seen, c))

    def tree_type(self, x):
        """The feature type of the first static tree a feature reference places, or None."""
        return next((t for t, _ in self.trees(x)), None)

    def features(self):
        """{biome: set((placed feature, step))} after the add and remove modifiers."""
        out = {b: {(f, STEPS[i]) for i, s in enumerate(j.get("features", [])[:len(STEPS)]) for f in self.placed(s)}
               for (k, b), j in self.f.items() if k == "worldgen/biome"}
        mods = [j for (k, _), j in self.f.items() if k == "neoforge/biome_modifier" and self.met(j)]
        for want in ("neoforge:add_features", "neoforge:remove_features"):
            for j in (m for m in mods if m.get("type") == want):
                fs, steps = self.placed(j.get("features")), j.get("step") or j.get("steps") or STEPS
                steps = {steps} if isinstance(steps, str) else set(steps)
                for b in self.biomes(j.get("biomes")):
                    if want.endswith("add_features"):
                        out.setdefault(b, set()).update((f, s) for f in fs for s in steps)
                    elif b in out:
                        out[b] -= {(f, s) for f in fs for s in steps}
        return out

    def selects(self, sel, biome):
        """Dynamic Trees' biome selector: name(s) as regexes ("!" excludes), tag(s), OR; keys combine with AND."""
        if isinstance(sel, str):
            return re.fullmatch(sel, biome) is not None
        ok = True
        for k, v in sel.items():
            if k in ("name", "names"):
                vs = [v] if isinstance(v, str) else v
                pos = [p for p in vs if not p.startswith("!")]
                ok &= (not pos or any(re.fullmatch(p, biome) for p in pos)) and \
                    not any(re.fullmatch(p[1:], biome) for p in vs if p.startswith("!"))
            elif k in ("tag", "tags"):
                ok &= all(biome in self.tag("tags/worldgen/biome", t) for t in ([v] if isinstance(v, str) else v))
            elif k == "OR":
                ok &= any(self.selects(s, biome) for s in v)
        return ok

    def cancelling(self, biome):
        """(types, namespaces, stages) of the cancellers that take a biome, pooled as Dynamic Trees pools them."""
        types, spaces, stages = set(), set(), set()
        for c in self.cancellers:
            if self.selects(c.get("select", {}), biome):
                cc = c.get("cancellers", {})
                types |= {cc.get("type"), *cc.get("types", [])}
                spaces |= {cc.get("namespace"), *cc.get("namespaces", [])}
                stages |= {s.lower() for s in [cc.get("stage"), *cc.get("stages", [])] if s} or {"vegetal_decoration"}
        return types, spaces, stages

    def cancelled(self, biome, ftype, step="vegetal_decoration"):
        types, spaces, stages = self.cancelling(biome)
        return step in stages and CANCELLER_OF.get(ftype, "tree") in types and ftype.split(":")[0] in spaces

    def landmark_redwood(self, name):
        """Only the two dedicated giant placements keep their own geometry and per-tree Logging (#71)."""
        width = {"exile_wilderness:redwood_great": 5, "exile_wilderness:redwood_elder": 7}.get(name)
        if width is None or self.f.get(("worldgen/placed_feature", name), {}).get("feature") != name:
            return False
        feature = self.configured(name)
        return bool(feature and feature["type"] == "exile_wilderness:redwood"
                    and (feature.get("config") or {}).get("width") == width)

    def biome_trees(self):
        """One line per static tree a biome still places."""
        kept = self.tag("tags/worldgen/placed_feature", "#" + KEPT)
        for biome, feats in sorted(self.features().items()):
            if ("worldgen/biome", biome) not in self.f:
                continue
            for f, step in sorted(feats):
                if f in kept or excepted(f) or self.landmark_redwood(f):
                    continue
                ts = list(self.trees(f))
                if ts and not any(shows and self.cancelled(biome, t, step) for t, shows in ts):
                    why = "" if any(s for _, s in ts) else ", hidden from the cancellers in a patch"
                    yield f"{biome}: {f} ({ts[0][0]}, {step}{why})"

    def pool_trees(self):
        """One line per static tree a template pool places."""
        def elements(e):
            if isinstance(e, dict):
                if rid(e.get("element_type", "")) == "minecraft:feature_pool_element":
                    yield e
                dt = str(e.get("element_type", "")).startswith("dynamictrees")
                for k, v in e.items():
                    if not (dt and k == "disabled"):   # what Dynamic Trees' own element places when switched off
                        yield from elements(v)
            elif isinstance(e, list):
                for x in e:
                    yield from elements(x)
        for (kind, pool), j in sorted(self.f.items()):
            if kind == "worldgen/template_pool" and not excepted(pool):
                for e in elements(j.get("elements", [])):
                    t = self.tree_type(e.get("feature"))
                    if t:
                        yield f"pool {pool}: {json.dumps(e.get('feature'))} ({t})"
                for e in j.get("elements", []):
                    loc = (e.get("element") or {}).get("location") if isinstance(e, dict) else None
                    if loc in TEMPLATE_TREES:
                        yield f"pool {pool}: {loc} (a static tree built into the template, #1735)"


    def code_trees(self):
        """One line per CODE_PLACED feature that is still a static tree."""
        for name, why in sorted(CODE_PLACED.items()):
            t = self.tree_type(name) if ("worldgen/configured_feature", name) in self.f else None
            if t:
                yield f"code {name}: {why} ({t})"


def excepted(name):
    return any(re.fullmatch(p, name) for p in EXCEPTIONS)


def java_trees():
    """One line per place our Java names vanilla's tree features."""
    for p in sorted(glob.glob(f"{ROOT}/mods/*/src/main/java/**/*.java", recursive=True)):
        try:
            with open(p, encoding="utf-8") as f:
                lines = f.readlines()
        except FileNotFoundError:   # moved by another session since the listing
            continue
        for n, line in enumerate(lines, 1):
            if re.search(r"\b(TreeFeatures|TreePlacements)\.[A-Z]|\bVegetation(Features|Placements)\.TREES_", line):
                yield f"{os.path.relpath(p, ROOT)}:{n}: {line.strip()}"


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--run", default=os.path.join(ROOT, "pack-run"), help="a pack run or an instance folder")
    ap.add_argument("--report", action="store_true")
    a = ap.parse_args()
    pack = Pack(*load(a.run))
    left = [*pack.biome_trees(), *pack.pool_trees(), *pack.code_trees(), *java_trees()]
    print("\n".join(left) or "No unapproved static trees left.")
    if left:
        print(f"{len(left)} static trees", file=sys.stderr)
    return 1 if left and not a.report else 0


if __name__ == "__main__":
    sys.exit(main())
