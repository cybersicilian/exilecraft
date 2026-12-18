#!/usr/bin/env python3
"""How alive is each biome: sound, air, small life and ground cover. See README.md ("Ambience").

    python3 ambience.py [SERVER_FOLDER] [--client CLIENT_FOLDER] [--json OUT.json]

Reads every biome file, biome tag and NeoForge biome modifier from a booted pack's jars and data packs (default
pack-run/server), lays this checkout's own files over them (mods/*/src/main/resources and datapacks/*), and reads
AmbientSounds' regions from the client's jar plus any stacked region files in this checkout. For each biome it says:

- sound: the AmbientSounds regions that name it (by id or by tag), and any sound in its own file (loop, additions)
- air: its particle
- life: its passive spawns by kind (land creatures, ambient, water), from its file and from add_spawns modifiers
- cover: how many features its vegetal step holds, from its file and from add_features modifiers

and writes docs/biome-ambience.md. AmbientSounds also plays by what stands near the listener (trees, grass, water,
sand), whatever the biome, so "no region" means no bed of its own, not silence.
"""
from __future__ import annotations

import collections
import glob
import json
import os
import re
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
PAT = re.compile(r"^(?:.*/)?data/([^/]+)/(worldgen/biome|tags/worldgen/biome|tags/entity_type|neoforge/biome_modifier)/(.+)\.json$")
REGION = re.compile(r"^(?:.*/)?assets/ambientsounds/basic/regions/([^/]+)\.json$")
#: Kinds of spawn that count as small life; monsters are not ours to count or change here.
PASSIVE = ("creature", "ambient", "water_ambient", "water_creature", "underground_water_creature", "axolotls")
VEGETAL = 9
UNREACHABLE_NS = {"fossilslegacy"}


def dimension(b: str) -> str:
    """The same sorting as analyse.py's, so the two reports read together."""
    ns, n = b.split(":", 1)
    by_ns = {"twilightforest": "Twilight Forest", "undergarden": "Undergarden", "aether": "Aether",
             "deeperdarker": "Otherside", "nullscape": "End", "incendium": "Nether", "rocketnautics": "Moon",
             "the_sift": "The Sift", "alexscaves": "Overworld caves", "cyberspace": "Cyberspace", "ae2": "Utility",
             "neovitae": "Utility", "terrablender": "Utility", "blueprint": "Utility", "exile_scp": "The Quiet",
             "werewolves": "Utility", "terramity": "Overworld caves"}
    if ns in by_ns:
        return by_ns[ns]
    if ns == "ars_nouveau" and n == "jar":
        return "Utility"
    if ns == "minecraft":
        if n in ("nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas"):
            return "Nether"
        if n in ("the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"):
            return "End"
        if n == "the_void":
            return "Utility"
        if n in ("lush_caves", "dripstone_caves", "deep_dark"):
            return "Overworld caves"
    if ns == "exile_wilderness":
        if n in ("welkin", "sky_isle", "bloom_isle", "gale_isle", "sky_fen"):
            return "Welkin"
        if n == "core":
            return "The Core"
        if n in ("brine_caves", "foxfire_hollows", "guano_caves", "rime_caves", "selenite_caves"):
            return "Overworld caves"
    if ns == "exile_frontier" and n in ("glassmelt", "long_noon", "stillwork", "strikefields"):
        return "Reaches"
    if "cave" in n:
        return "Overworld caves"
    return "Overworld"


def sources(server: str, client: str | None):
    """(name, bytes) for every file we read, later sources laid over earlier ones."""
    # Vanilla's and NeoForge's own data first (their biome tags are what most spawns and beds are keyed on).
    jars = sorted(glob.glob(os.path.join(server, "libraries", "net", "minecraft", "server", "*", "*-extra.jar")))
    jars += sorted(glob.glob(os.path.join(server, "libraries", "net", "neoforged", "neoforge", "*", "*-universal.jar")))
    jars += sorted(glob.glob(os.path.join(server, "mods", "*.jar")))
    if client:
        jars += sorted(glob.glob(os.path.join(client, "mods", "AmbientSounds*.jar")))
    for p in jars:
        try:
            z = zipfile.ZipFile(p)
        except Exception:
            continue
        for n in z.namelist():
            if PAT.match(n) or REGION.match(n):
                yield n, z.read(n)
    folders = sorted(glob.glob(os.path.join(server, "datapacks", "*")))
    folders += sorted(glob.glob(os.path.join(ROOT, "mods", "*", "src", "main", "resources")))
    folders += sorted(glob.glob(os.path.join(ROOT, "datapacks", "*")))
    for d in folders:
        for sub in ("data", "assets/ambientsounds"):
            for root, _, fs in os.walk(os.path.join(d, sub)):
                for f in fs:
                    full = os.path.join(root, f)
                    n = os.path.relpath(full, d).replace(os.sep, "/")
                    if PAT.match(n) or REGION.match(n):
                        yield n, open(full, "rb").read()


def read(server: str, client: str | None):
    biomes, tags, etags, mods, regions = {}, {}, {}, {}, collections.defaultdict(list)
    for n, raw in sources(server, client):
        try:
            j = json.loads(raw.decode("utf-8", "replace"))
        except Exception:
            continue
        r = REGION.match(n)
        if r:
            regions[r.group(1)].append(j)
            continue
        ns, typ, path = PAT.match(n).groups()
        rid = f"{ns}:{path}"
        if typ == "worldgen/biome":
            biomes[rid] = j
        elif typ.startswith("tags/"):
            store = tags if typ.endswith("biome") else etags
            vals = [v if isinstance(v, str) else v.get("id") for v in j.get("values", [])]
            store[rid] = vals if (j.get("replace") or rid not in store) else store[rid] + vals
        else:
            mods[rid] = j
    return biomes, tags, mods, regions


def resolver(tags: dict, universe: set):
    def tag(t, seen=None):
        seen = seen or set()
        if t in seen:
            return set()
        seen.add(t)
        out = set()
        for v in tags.get(t, []):
            if not v:
                continue
            out |= tag(v[1:], seen) if v.startswith("#") else {v}
        return out

    def holders(x):
        if x is None:
            return set()
        if isinstance(x, str):
            return tag(x[1:]) if x.startswith("#") else {x}
        if isinstance(x, list):
            return set().union(*[holders(y) for y in x]) if x else set()
        if isinstance(x, dict):
            t = x.get("type", "")
            if "not" in t:
                return universe - holders(x.get("value"))
            if "any" in t or "or" in t:
                return holders(x.get("values"))
            if "and" in t:
                vs = [holders(v) for v in x.get("values", [])]
                return set.intersection(*vs) if vs else set()
        return set()

    return tag, holders


def region_names(regions: dict):
    """region -> (id patterns, tag patterns, bad id patterns), from every stacked file and its variants."""
    out = {}
    for name, files in regions.items():
        ids, tgs, bad = [], [], []
        for j in files:
            for cond in [j] + list(j.get("variants") or []):
                for b in cond.get("biomes") or []:
                    (tgs if b.startswith("#") else ids).append(re.compile(".*" + b.lstrip("#").replace("*", ".*") + ".*"))
                for b in cond.get("bad-biomes") or []:
                    bad.append(re.compile(".*" + b.replace("*", ".*") + ".*"))
        if ids or tgs:
            out[name] = (ids, tgs, bad)
    return out


def survey(server: str, client: str | None):
    biomes, tags, mods, regions = read(server, client)
    universe = set(biomes)
    tag, holders = resolver(tags, universe)
    of_biome = collections.defaultdict(set)
    for t in tags:
        for b in tag(t):
            of_biome[b].add(t)
    names = region_names(regions)
    added_mobs, added_feats = collections.defaultdict(set), collections.defaultdict(int)
    for m in mods.values():
        t = m.get("type") or ""
        if t.endswith("add_spawns"):
            sp = m.get("spawners")
            sp = sp if isinstance(sp, list) else [sp] if isinstance(sp, dict) else []
            for b in holders(m.get("biomes")):
                added_mobs[b].update(x.get("type") for x in sp if isinstance(x, dict) and x.get("type"))
        elif t.endswith("add_features") and m.get("step") == "vegetal_decoration":
            f = m.get("features")
            k = len(f) if isinstance(f, list) else 1
            for b in holders(m.get("biomes")):
                added_feats[b] += k
    rows = []
    for b, j in sorted(biomes.items()):
        if b.split(":")[0] in UNREACHABLE_NS:
            continue
        ef = j.get("effects") or {}
        sp = j.get("spawners") or {}
        life = {k: sorted({e.get("type") for e in sp.get(k) or [] if isinstance(e, dict)}) for k in PASSIVE}
        beds = []
        for name, (ids, tgs, bad) in sorted(names.items()):
            if any(p.fullmatch(b) for p in bad):
                continue
            if any(p.fullmatch(b) for p in ids) or any(p.fullmatch(t) for t in of_biome[b] for p in tgs):
                beds.append(name)
        feats = j.get("features") or []
        veg = len(feats[VEGETAL]) if len(feats) > VEGETAL and isinstance(feats[VEGETAL], list) else 0
        part = ((ef.get("particle") or {}).get("options") or {}).get("type")
        rows.append(dict(b=b, dim=dimension(b), beds=beds, loop=bool(ef.get("ambient_sound")),
                         additions=bool(ef.get("additions_sound")), particle=part,
                         prob=(ef.get("particle") or {}).get("probability"), life=life,
                         added=sorted(added_mobs[b]), veg=veg + added_feats[b], temp=j.get("temperature")))
    return rows


def short(xs, k=4):
    xs = [x.split(":")[1] for x in xs]
    return ", ".join(xs[:k]) + (f" +{len(xs) - k}" if len(xs) > k else "")


def write(rows, out):
    order = ["Overworld", "Overworld caves", "Reaches", "Welkin", "Nether", "Undergarden", "Twilight Forest", "Aether",
             "End", "Otherside", "The Sift", "Moon", "The Core", "The Quiet", "Cyberspace", "Utility"]
    by = collections.defaultdict(list)
    for r in rows:
        by[r["dim"]].append(r)
    L = ["# Every biome's ambience", "",
         "Generated by `tools/worldgen/biome_content/ambience.py` (see its README). Read with docs/biome-audit.md, "
         "\"Ambience pass\".", "",
         "**Bed**: the AmbientSounds regions that name the biome (its own file's loop or additions sound shown as "
         "`own`). **Air**: its particle. **Small life**: passive spawns that are ambient or water life, then land "
         "creatures. **Cover**: features in its vegetal step. Weakest first.", ""]
    for dm in order + [x for x in by if x not in order]:
        rs = by.get(dm)
        if not rs:
            continue
        dead = sum(1 for r in rs if score(r) <= 1)
        L += [f"## {dm} ({len(rs)}; {dead} with one sign of life or none)", "",
              "| Biome | Bed | Air | Small life | Creatures | Cover |", "|---|---|---|---|---|---|"]
        for r in sorted(rs, key=lambda r: (score(r), r["b"])):
            small = [m for k in PASSIVE[1:] for m in r["life"][k]]
            bed = ", ".join(r["beds"] + (["own"] if r["loop"] or r["additions"] else []))
            air = r["particle"].split(":")[-1] if r["particle"] else ""
            L.append(f"| `{r['b']}` | {bed} | {air} | {short(small)} | {short(r['life']['creature'] + r['added'])} | {r['veg']} |")
        L.append("")
    open(out, "w").write("\n".join(L))


def score(r) -> int:
    small = any(r["life"][k] for k in PASSIVE[1:])
    return (int(bool(r["beds"]) or r["loop"] or r["additions"]) + int(bool(r["particle"])) + int(small)
            + int(bool(r["life"]["creature"] or r["added"])))


def main():
    args = sys.argv[1:]
    client = json_out = None
    if "--client" in args:
        client = args.pop(args.index("--client") + 1)
        args.remove("--client")
    if "--json" in args:
        json_out = args.pop(args.index("--json") + 1)
        args.remove("--json")
    server = args[0] if args else os.path.join(ROOT, "pack-run", "server")
    client = client or os.path.join(os.path.dirname(server.rstrip("/")), "client")
    rows = survey(server, client)
    if json_out:
        json.dump(rows, open(json_out, "w"), indent=1)
    write(rows, os.path.join(ROOT, "docs", "biome-ambience.md"))
    print(len(rows), "biomes;", sum(1 for r in rows if score(r) <= 1), "with one sign of life or none")


if __name__ == "__main__":
    main()
