#!/usr/bin/env python3
"""No static trees (README rule 1: Dynamic Trees owns trees): list biomes that still place a static tree.

    python3 tools/pack-audit/static_trees.py [--run PACK_RUN] [--report]

Reads the worldgen in the pack's jars (PACK_RUN/client/mods, default pack-run) and in our mods and data packs (ours
win for a path): biomes, biome modifiers (add and remove), placed and configured features, biome tags, and every
Dynamic Trees tree pack's world_gen/feature_cancellers.json. A placed feature is a static tree when it places a tree
feature (a configured feature with a trunk placer or trunk provider, or a mod's own tree feature type, nested in selectors too; vanilla's are known by
name, since they are built in code). Biomes checked: the overworld's (either overworld tag) and every other dimension
whose woods Dynamic Trees grows (AUDITED). It is cancelled in a biome when a canceller selects the biome and lists the feature type's namespace,
as Dynamic Trees does after every modifier has run, unless the placed feature is in
#dynamictrees:feature_canceller_exclusions (the kept static trees). Exit 1 when one is left, unless --report.
StaticTreesGameTest (mods/exile-core) is the in-game twin; this one needs no game, so it misses code-built biomes.
"""
import argparse, glob, json, os, re, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DATA = re.compile(r"(?:^|/)data/([^/]+)/(worldgen/biome|worldgen/placed_feature|worldgen/configured_feature"
                  r"|neoforge/biome_modifier|tags/worldgen/biome|tags/worldgen/placed_feature)/(.+)\.json$")
CANCELLERS = re.compile(r"(?:^|/)trees/[^/]+/world_gen/feature_cancellers\.json$")
VANILLA_TREE = re.compile(r"^minecraft:(trees_.*|.*_tree(_.*)?|fancy_oak.*|oak(_.*)?|birch(_.*)?|super_birch.*|spruce.*"
                          r"|pine.*|mega_.*|jungle_bush|acacia.*|mangrove.*|cherry.*|dark_forest_vegetation"
                          r"|bamboo_vegetation|dark_oak.*|azalea_tree|tall_mangrove.*)$")
# Mod tree features with their own feature type and no trunk placer (autumnity:maple_tree, spawn:date_tree,
# alexscaves:pewen_tree): a type whose path has a "tree" word. Dynamic Trees' own features are the living trees, and coral
# "trees" (spawn:deep_coral_tree) are reef, not wood.
MOD_TREE_TYPE = re.compile(r"^(?!minecraft:|dynamictrees:|.*coral)[^:]+:(.*_)?tree(_.*)?$")
KEPT = "dynamictrees:feature_canceller_exclusions"
# The biomes whose trees must be dynamic, as Dynamic Trees selectors: the overworld, and the dimensions whose woods
# Exile Core grows (#812). Tinkers' slime islands are structures, not biome features, so no biome check reaches them:
# Exile Core overrides their structures to grow Dynamic Trees species (exile_core:species features, #1305).
AUDITED = [{"tag": "#minecraft:is_overworld"}, {"tag": "#c:is_overworld"}, {"tag": "#twilightforest:in_twilight_forest"},
           {"tag": "#aether:is_aether"}, {"tag": "#undergarden:is_undergarden"}, {"name": "deeperdarker:.*"}]
# Biomes the cancellers leave alone, as StaticTreesGameTest does: Terralith's floating alpha islands have no Dynamic
# Trees populator (dtterralith skips them too).
EXEMPT = re.compile(r"^terralith:alpha_islands.*$")
TREE_KEYS = ("trunk_placer", "trunk_provider")   # vanilla's tree config, and the Twilight Forest's giant trees


def rid(x):
    return x if ":" in x else "minecraft:" + x


def load(run):
    """{(kind, id): json} and the list of canceller entries, jars first and our sources over them."""
    files, cancellers = {}, []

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
            if kind.startswith("tags/") and key in files and not j.get("replace"):
                j = {"values": files[key].get("values", []) + j.get("values", [])}  # tags merge across packs
            files[key] = j
    for jar in sorted(glob.glob(os.path.join(run, "client/mods/*.jar"))):
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        for n in z.namelist():
            if n.endswith(".json") and (DATA.search(n) or CANCELLERS.search(n)):
                take(n, z.read(n))
    for base in glob.glob(f"{ROOT}/mods/*/src/main/resources") + glob.glob(f"{ROOT}/datapacks/*"):
        for p in glob.glob(f"{base}/**/*.json", recursive=True):
            rel = os.path.relpath(p, base)
            if DATA.search(rel) or CANCELLERS.search(rel):
                with open(p, "rb") as f:
                    take(rel, f.read())
    return files, cancellers


def nested(o):
    """Placed features a selector config names: the values of "feature", "features" and "default" keys (ids or inline)."""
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


class Pack:
    def __init__(self, files, cancellers):
        self.f, self.cancellers, self._tags, self._tree = files, cancellers, {}, {}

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

    def tree_type(self, pid):
        """The feature type of the tree a placed feature places, or None."""
        pid = rid(pid)
        if pid not in self._tree:
            self._tree[pid] = None
            j = self.f.get(("worldgen/placed_feature", pid))
            cf = self.f.get(("worldgen/configured_feature", pid))
            if j is None and cf is not None:   # an inline placed feature names a configured feature
                self._tree[pid] = self.configured(cf, pid)
            elif j is None:
                self._tree[pid] = "minecraft:tree" if VANILLA_TREE.match(pid) else None
            else:
                feat = j.get("feature")
                self._tree[pid] = (self.configured(feat, None) if isinstance(feat, dict) else self.configured(
                    self.f.get(("worldgen/configured_feature", rid(str(feat)))), str(feat)))
        return self._tree[pid]

    def configured(self, j, ref):
        """The tree type of a configured feature (inline, or by id when ref names it), or None."""
        if not isinstance(j, dict):
            return "minecraft:tree" if ref and VANILLA_TREE.match(rid(ref)) else None
        if any(k in json.dumps(j.get("config", {})) for k in TREE_KEYS) or MOD_TREE_TYPE.match(rid(j.get("type", ""))):
            return rid(j.get("type", "minecraft:tree"))
        for r in nested(j.get("config", {})):
            r = r.get("feature", r) if isinstance(r, dict) else r
            t = self.tree_type(r) if isinstance(r, str) else self.configured(r, None)
            if t:
                return t
        return None

    def features(self):
        """{biome: set(placed feature)} after the add and remove modifiers."""
        out = {b: {rid(x) for s in j.get("features", []) for x in (s if isinstance(s, list) else [s])
                   if isinstance(x, str)} for (k, b), j in self.f.items() if k == "worldgen/biome"}
        mods = [j for (k, _), j in self.f.items() if k == "neoforge/biome_modifier"]
        for want in ("neoforge:add_features", "neoforge:remove_features"):
            for j in (m for m in mods if m.get("type") == want):
                fs = j.get("features")
                fs = {rid(fs)} if isinstance(fs, str) else {rid(x) for x in fs or [] if isinstance(x, str)}
                for b in self.biomes(j.get("biomes")):
                    if want.endswith("add_features"):
                        out.setdefault(b, set()).update(fs)
                    elif b in out:
                        out[b] -= fs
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

    def cancelled(self, biome, ftype):
        ns = ftype.split(":")[0]
        for c in self.cancellers:
            cc = c.get("cancellers", {})
            types = [cc.get("type")] + cc.get("types", [])
            nss = [cc.get("namespace")] + cc.get("namespaces", [])
            if "tree" in types and ns in nss and self.selects(c.get("select", {}), biome):
                return True
        return False


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--run", default=os.path.join(ROOT, "pack-run"))
    ap.add_argument("--report", action="store_true")
    a = ap.parse_args()
    pack = Pack(*load(a.run))
    kept = pack.tag("tags/worldgen/placed_feature", "#" + KEPT)
    left = []
    for biome, feats in sorted(pack.features().items()):
        if not any(pack.selects(sel, biome) for sel in AUDITED) or EXEMPT.match(biome):
            continue
        for f in sorted(feats - kept):
            t = pack.tree_type(f)
            if t and not pack.cancelled(biome, t):
                left.append(f"{biome}: {f} ({t})")
    print("\n".join(left) or "No static trees left in the audited biomes.")
    if left:
        print(f"{len(left)} static trees in {len({x.split(': ')[0] for x in left})} biomes", file=sys.stderr)
    return 1 if left and not a.report else 0


if __name__ == "__main__":
    sys.exit(main())
