#!/usr/bin/env python3
"""Every hostile mob's span of acts, from the places it lives (#2487; balance.md § Mobs; levels from the place, #2474).

A mob is not one tier (Ian, 2026-12-06): its level comes from the place it is met (LevelBands: biome > ring > dimension),
so it is met in every act its places hold, and its bestiary page carries `"acts": [first, last]`. The span is

    first = the page's "act" (a gate, a spawn rule or a call: places never pull a mob earlier than its page says)
    last  = the furthest act any habitat reaches, never below first

where a habitat reaches
- an overworld biome (or #tag of them), or the overworld itself, or the Welkin (it reads the ring under it): the
  Outlands' last act, since a ring allows its own biomes and every inner ring's (rings/overworld.json) and the
  outermost ring meets the world border;
- a structure: as far as the biomes it generates in reach (its worldgen JSON in the content index), since its place
  is only a floor (places.json, RingStructures' minimum rings); one with no biomes we can read reaches as far as the
  overworld unless its namespace lies in another dimension;
- a dimension, or a biome or structure inside one: that dimension's act (places.json, Scaling.ACT_BANDS);
- anything unknown (a place no band names yet, such as a Reach before #2378 gives it one): no further than first.

Our own forms (an exile_* entity whose page already carries "acts") keep the span their design gave them.

    python3 tools/progression/mob_spans.py [--check] [--index DIR] [--list]

Writes "acts" after "act" on every monster page in any mod (bestiary_pages.py keeps it on the pages it writes);
--check writes nothing and exits 1 when a page is stale; --list prints each mob's span and the habitat that set it.
Needs the content index for the pack's biome tags (rings.load_index_biomes).
"""
import argparse, glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402
from rings import RINGS, RING_ACT, Rings, load_index_biomes  # noqa: E402

PAGES = os.path.join(REPO, "mods/*/src/main/resources/data/*/exile/bestiary/**/*.json")
PLACES = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/mob_levels/places.json")
HOSTILE = {"monster"}
OVERWORLD = "minecraft:overworld"
# The world past the last ring is Act 10 (rings/overworld.json ring_levels "default"); the Outlands end the act before.
PAST_RINGS = 10
OVERWORLD_LAST = PAST_RINGS if RINGS["rings"][-1]["outer"] < RINGS["world_border"] else PAST_RINGS - 1
# Dimensions whose places read the overworld's rings (gen_place_bands.py NO_BAND; the Welkin reads the ring under it).
READS_RINGS = {OVERWORLD, "exile_wilderness:welkin"}
# Namespaces whose biomes and structures all lie in one other dimension.
NAMESPACE_DIMENSION = {
    "twilightforest": "twilightforest:twilight_forest", "aether": "aether:the_aether",
    "undergarden": "undergarden:undergarden", "deeperdarker": "deeperdarker:otherside",
    "minetorio": "minetorio:biter_dimension", "neovitae": "neovitae:dungeon", "rocketnautics": "rocketnautics:moon",
    "incendium": "minecraft:the_nether", "eternalnether": "minecraft:the_nether", "amplified_nether": "minecraft:the_nether",
    "betterfortresses": "minecraft:the_nether", "nullscape": "minecraft:the_end",
}
# Vanilla's structures outside the overworld (its biomes go by rings.py's NETHER and END).
VANILLA_ELSEWHERE = {"fortress": "minecraft:the_nether", "bastion_remnant": "minecraft:the_nether",
                     "nether_fossil": "minecraft:the_nether", "ruined_portal_nether": "minecraft:the_nether",
                     "end_city": "minecraft:the_end"}
RING_DIMENSION = {"nether": "minecraft:the_nether", "end": "minecraft:the_end"}


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def dumps(data):
    return json.dumps(data, indent=2, ensure_ascii=False) + "\n"


class Places:
    """The acts a habitat reaches: dimensions and structures from places.json, biomes through the rings."""

    def __init__(self, rings, structure_tags, structure_biomes):
        bands = load(PLACES)["bands"]
        self.dimension = {b["dimension"]: b["act"] for b in bands if "dimension" in b}
        self.structure = {b["structure"]: b["act"] for b in bands if "structure" in b}
        self.rings, self.structure_tags, self.structure_biomes = rings, structure_tags, structure_biomes

    def dimension_reach(self, dim):
        return OVERWORLD_LAST if dim in READS_RINGS else self.dimension.get(dim)

    def elsewhere(self, place):
        """The dimension a biome or structure id lies in, when it is not the overworld; None for the overworld."""
        ns, path = place.split(":", 1)
        if ns == "minecraft":
            return VANILLA_ELSEWHERE.get(path)
        return NAMESPACE_DIMENSION.get(ns)

    def reach_all(self, habitats):
        known = [r for r in (self.reach(h) for h in habitats if isinstance(h, str)) if r is not None]
        return max(known) if known else None

    def reach(self, habitat):
        """The last act this habitat holds, or None when no band names it."""
        if habitat.startswith("#"):
            return self.reach_all([*self.rings.biomes(habitat), *self.structure_tags.get(habitat[1:], ())])
        if habitat in self.dimension or habitat in READS_RINGS:
            return self.dimension_reach(habitat)
        dim = self.elsewhere(habitat)
        if dim is not None:
            return self.dimension_reach(dim)
        if habitat in self.structure_biomes or habitat in self.structure:
            biomes = self.structure_biomes.get(habitat)
            r = self.reach_all(biomes if isinstance(biomes, list) else [biomes]) if biomes else None
            return OVERWORLD_LAST if r is None else r  # a floor: it starts there and keeps on outward
        if habitat in self.rings.known:
            ring = self.rings.ring(habitat)
            return self.dimension_reach(RING_DIMENSION[ring]) if ring in RING_DIMENSION else OVERWORLD_LAST
        return None


def structures(index):
    """(structure tag -> structure ids, structure id -> its "biomes" spec), from the content index's jars."""
    out, biomes = {}, {}
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            jar = load(f)
        except (OSError, ValueError):
            continue
        for k, v in (jar.get("worldgen") or {}).items():
            if ":structure/" in k:
                biomes[k[len("worldgen/"):].replace(":structure/", ":", 1)] = v.get("biomes") if isinstance(v, dict) else None
        for t, v in (jar.get("tags") or {}).items():
            if "worldgen/structure/" in t:
                ns, p = t.split(":", 1)
                out.setdefault(ns + ":" + p.split("worldgen/structure/", 1)[1], set()).update(
                    x if isinstance(x, str) else x.get("id", "") for x in v)
    return out, biomes


def span(page, places):
    """([first, last], the habitat that set last or None), for one monster page."""
    first = page["act"]
    best, why = first, None
    for h in page.get("habitat", ()):
        r = places.reach(h)
        if r is not None and r > best:
            best, why = r, h
    return [first, best], why


def kept(page):
    return page["entity"].startswith("exile") and "acts" in page


def with_acts(page, acts):
    """The page with "acts" placed right after "act", the order bestiary_pages.page() writes."""
    out = {}
    for k, v in page.items():
        if k == "acts":
            continue
        out[k] = v
        if k == "act":
            out["acts"] = acts
    return out


def relaid(text, page, acts):
    """The page's new text: rewritten whole when it is laid out the standard way, else only an "acts" line put after
    its "act" line in the page's own style (a hand-laid page keeps its short arrays)."""
    if text == dumps(page):
        return dumps(with_acts(page, acts))
    text = re.sub(r'\n[ \t]*"acts":[^\n]*\n', "\n", text)
    return re.sub(r'(\n([ \t]*)"act":\s*-?\d+,\n)', lambda m: f'{m.group(1)}{m.group(2)}"acts": [{acts[0]}, {acts[1]}],\n',
                  text, count=1)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--list", action="store_true")
    ap.add_argument("--index", default=CONTENT_INDEX)
    a = ap.parse_args(argv)
    if not os.path.isdir(a.index):
        sys.exit(f"no content index at {a.index} (tools/progression/regen.sh builds it)")
    places = Places(Rings(*load_index_biomes(a.index)), *structures(a.index))
    stale, unknown = [], set()
    for path in sorted(glob.glob(PAGES, recursive=True)):
        text = open(path, encoding="utf-8").read()
        page = json.loads(text)
        if page.get("kind") not in HOSTILE or "entity" not in page or page.get("act") is None or kept(page):
            continue
        acts, why = span(page, places)
        unknown |= {h for h in page.get("habitat", ()) if places.reach(h) is None}
        if a.list:
            print(f"{page['entity']}: {acts[0]}-{acts[1]}" + (f" ({why})" if why else ""))
        new = relaid(text, page, acts)
        if page.get("acts") != acts:
            stale.append(os.path.relpath(path, REPO))
            if not a.check:
                with open(path, "w", encoding="utf-8") as f:
                    f.write(new)
    if unknown:
        print(f"{len(unknown)} habitats no band names (they carry a span no further than the page's act): "
              + ", ".join(sorted(unknown)))
    print(f"mob spans: {len(stale)} {'stale' if a.check else 'written'}" + "".join(f"\n  {s}" for s in stale[:20])
          + (f"\n  ... and {len(stale) - 20} more" if len(stale) > 20 else ""))
    if a.check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
