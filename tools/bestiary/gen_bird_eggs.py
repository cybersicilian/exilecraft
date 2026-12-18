#!/usr/bin/env python3
"""Every bird nests (#599): eggs and Incubation nests for every Aves species in the Systema.

A bird is any entity whose genus sits in class Aves (data/exile_core/exile/taxonomy). Its egg is, in order:
  1. its mod's own egg item (EXISTING below), when the mod ships one;
  2. a kin's egg: another entity of the same binomial that has one (Naturalist's turkey lays Autumnity's turkey egg);
  3. an Exile Core egg drawn for it here, exile_core:<name>_egg (Ian, 2026-11-29: an egg per species, vanilla style).
Every egg Incubation does not nest already gets a hay and a twig nest, exile_core:{hay,twig}_<key>_nest.

Writes into mods/exile-core/src/main/resources:
  data/exile_core/exile/nests/birds.json   the plan Exile Core registers from (compat/incubation/BirdNests)
  assets/exile_core/...                    egg item models (textures too, unless layered_drafts.py draws them), nest
                                           blockstates, egg models and textures
  data/exile_core/loot_table/blocks/...    a filled nest drops its empty nest (the eggs drop as Incubation's do)
  data/incubation/tags/block/{hay,twig}_nests.json, data/c/tags/item/eggs.json
  assets/exile_core/lang/en_us.json        names, merged into the existing file

  python3 tools/bestiary/gen_bird_eggs.py           write
  python3 tools/bestiary/gen_bird_eggs.py --check   exit 1 if anything is stale
"""
import json
import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
TAX = RES / "data/exile_core/exile/taxonomy"
sys.path.insert(0, str(ROOT / "tools/textures"))
from item_drafts import drawn  # noqa: E402

# Egg items the birds' own mods ship (checked in their 1.21.1 jars, 2026-12-01).
EXISTING = {
    "minecraft:chicken": "minecraft:egg",
    # Hybrid Birds owns the turkey; Autumnity's turkey egg is cut (ledger nature.csv), so its turkeys are kin.
    "hybrid_birds:goose": "hybrid_birds:goose_egg",
    "hybrid_birds:guinea_fowl": "hybrid_birds:guinea_fowl_egg",
    "hybrid_birds:peacock": "hybrid_birds:peacock_egg",
    "hybrid_birds:swan": "hybrid_birds:swan_egg",
    "hybrid_birds:turkey": "hybrid_birds:turkey_egg",
    "alexsmobs:emu": "alexsmobs:emu_egg",
    "duckling:duck": "duckling:duck_egg",
    "enderzoology:owl": "enderzoology:owl_egg",
    "friendsandfoes:penguin": "friendsandfoes:penguin_egg",
    "naturalist:duck": "naturalist:duck_egg",
    "naturalist:ostrich": "naturalist:ostrich_egg",
    "spawn:booby": "spawn:booby_egg",
    "species:birt": "species:birt_egg",
}
# Birds whose own mod already hatches them some other way; a nest would be a second road to the same job.
HATCHED_ELSEWHERE = {"aether:moa": "Aether's Incubator hatches moas from its moa eggs (ledger aether.csv)",
                    "fossilslegacy:moa": "cut: the Aether's moa owns the egg-hatched giant bird (ledger fauna.csv)",
                    "exile_frontier:ashpicker": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "exile_frontier:pyre_kite": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "exile_frontier:bonebreaker": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "exile_frontier:gleaner": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "exile_frontier:gallows_bird": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "exile_frontier:strix": "a hostile parted beast (WildBeast, a PartedMob), not an animal that could take the nest goal",
                    "monsterexpansion:ignathos": "a large monster (AbstractLargeMonster), not an animal that could take the nest goal",
                    "exile_frontier:gale_rider": "a hostile storm-bird (PartedMob), not an animal that could take the nest goal",
                    "iceandfire:stymphalian_bird": "a Monster in its jar (StymphalianBirdEntity), not an animal that could take the nest goal"}
# Eggs Incubation nests itself (its chicken, Environmental's duck and Autumnity's turkey nests).
INCUBATION_NESTS = {"minecraft:egg", "environmental:duck_egg", "autumnity:turkey_egg"}
# A common name where the entity's path is not one.
NAMES = {"naturalist:bird": "cardinal", "twilightforest:tiny_bird": "sparrow", "alexsmobs:seagull": "gull",
         "hybrid_birds:seagull": "gull"}

# Shells: base colour, mark colour, pattern, size. Real eggs of the species; invented birds by their lore.
SHELLS = {
    "bald_eagle": ("#e9e4d6", None, "plain", "normal"),
    "blue_jay": ("#a9c2b0", "#6f5a40", "speckled", "small"),
    "crow": ("#8fb3a2", "#4c3a2b", "blotched", "normal"),
    "hummingbird": ("#f6f3ea", None, "plain", "tiny"),
    "potoo": ("#f2efe8", "#8a7088", "spotted", "normal"),
    "roadrunner": ("#efeadf", None, "plain", "normal"),
    "gull": ("#a99c72", "#3f3224", "blotched", "normal"),
    "shoebill": ("#ece9e0", None, "plain", "large"),
    "soul_vulture": ("#a9d6d4", "#2f8f99", "speckled", "large"),
    "sunbird": ("#f2cf63", "#d9822b", "spotted", "tiny"),
    "toucan": ("#f4f2ec", None, "plain", "normal"),
    "parrot": ("#f3f0e8", None, "plain", "normal"),
    "cardinal": ("#d9dccb", "#7b5b45", "speckled", "small"),
    "vulture": ("#e7dfcc", "#7a4c33", "blotched", "large"),
    "turkey": ("#e6d5bf", "#8c6247", "speckled", "normal"),
    "flaminco": ("#f1e6e4", "#e48aa3", "speckled", "large"),
    "penguin": ("#e6eadf", None, "plain", "large"),
    "raven": ("#86a896", "#3d3024", "blotched", "normal"),
    "sparrow": ("#d8d2c4", "#6d5847", "speckled", "tiny"),
    "cassowary": ("#7fae4a", None, "plain", "large"),
    "dodo": ("#f0ecdf", None, "plain", "large"),
    "quackling": ("#c9dcc4", None, "plain", "normal"),
    "albatross": ("#f1eee6", "#a8735a", "speckled", "large"),
    "pelican": ("#f0eee8", None, "plain", "large"),
    "puffin": ("#f3f1ea", "#b9a6a9", "speckled", "normal"),
    "shima_enaga": ("#f6f2ec", "#c0715a", "speckled", "tiny"),
    "cockatrice": ("#d9d2e6", "#7a4f9a", "spotted", "large"),
    "thrush": ("#6fb6b4", "#2c2a28", "spotted", "small"),
    "wren": ("#f5f0e6", "#a5604a", "speckled", "tiny"),
    "finch": ("#c9d3cf", "#6b4038", "blotched", "tiny"),
    "woodpecker": ("#f6f4ee", None, "plain", "small"),
    "kingfisher": ("#f8f6f2", None, "plain", "small"),
    "heron": ("#9cc9c4", None, "plain", "large"),
    "crane": ("#b3a27a", "#6a4f3a", "blotched", "large"),
    "quail": ("#e2d3a8", "#4c3626", "blotched", "small"),
    # The Welkin's two (docs/sky-life.md): a lark's ground-nest egg, and a swift's plain white one.
    "driftlark": ("#d9d2bc", "#7a6a4c", "speckled", "tiny"),
    "gale_swift": ("#f3f1ea", None, "plain", "tiny"),
    # a running, leaping mount bird (#1788): a big ratite egg, lichen-green with bark-brown speckle
    "arborix": ("#b9c79a", "#4f5a33", "speckled", "large"),
    # Nest-only textures for eggs other mods draw, matched to their item art.
    "alexsmobs_emu": ("#139ead", "#077082", "plain", "large"),
    "duckling_duck": ("#b99a72", "#665046", "speckled", "normal"),
    "enderzoology_owl": ("#c6df9b", "#677451", "speckled", "normal"),
    "friendsandfoes_penguin": ("#dcdbca", "#52514c", "plain", "large"),
    "hybrid_birds_goose": ("#f6fbff", None, "plain", "large"),
    "hybrid_birds_guinea_fowl": ("#e1c5a8", "#977e69", "speckled", "normal"),
    "hybrid_birds_peacock": ("#e7e4d5", None, "plain", "large"),
    "hybrid_birds_swan": ("#e0ecea", None, "plain", "large"),
    "hybrid_birds_turkey": ("#ffe6d2", "#997f69", "speckled", "normal"),
    "naturalist_duck": ("#92d3a9", "#4e815b", "plain", "normal"),
    "naturalist_ostrich": ("#f9eec7", "#b8ae84", "plain", "large"),
    "spawn_booby": ("#94c5b6", "#4f6c60", "plain", "normal"),
    "species_birt": ("#3a4c7c", "#399cb2", "spotted", "small"),
}
# Egg silhouettes (rows: y, first x, last x), drawn for this pack: pointed end up, as vanilla's egg stands.
SHAPES = {
    "tiny": [(6, 7, 8), (7, 6, 9), (8, 5, 10), (9, 5, 10), (10, 5, 10), (11, 6, 9)],
    "small": [(4, 7, 8), (5, 6, 9), (6, 5, 10), (7, 5, 10), (8, 5, 10), (9, 5, 10), (10, 5, 10), (11, 6, 9), (12, 7, 8)],
    "normal": [(2, 7, 8), (3, 6, 9), (4, 5, 10), (5, 5, 10), (6, 4, 11), (7, 4, 11), (8, 4, 11), (9, 4, 11),
               (10, 4, 11), (11, 5, 10), (12, 6, 9)],
    "large": [(1, 7, 8), (2, 6, 9), (3, 5, 10), (4, 4, 11), (5, 4, 11), (6, 3, 12), (7, 3, 12), (8, 3, 12),
              (9, 3, 12), (10, 3, 12), (11, 3, 12), (12, 4, 11), (13, 5, 10), (14, 6, 9)],
}
# Incubation's egg models read a 16x16 sheet: the big egg's sides and top, then the small egg's (one_chicken_egg...).
SHEET = [(0, 0, 8, 4), (0, 4, 4, 6), (0, 6, 6, 9), (0, 9, 3, 10)]
COUNTS = ["one_chicken_egg", "two_chicken_eggs", "three_chicken_eggs", "four_chicken_eggs", "five_chicken_eggs",
          "six_chicken_eggs"]


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def mix(c, d, t):
    return tuple(round(a + (b - a) * t) for a, b in zip(c, d))


def birds():
    genera = json.loads((TAX / "genera.json").read_text())
    out = {}
    for f in sorted((TAX / "species").glob("*.json")):
        for path, name in json.loads(f.read_text()).items():
            genus = name.split()[0]
            entity = f"{f.stem}:{path}"
            # an excluded body's pieces (ignathos_part, ignathos_tail) share its name and go with it
            if entity in HATCHED_ELSEWHERE or any(entity.startswith(x + "_") for x in HATCHED_ELSEWHERE):
                continue
            if genus in genera and genera[genus][1] == "Aves":
                out[entity] = " ".join(name.split()[:2])
    return out


def plan():
    table = birds()
    eggs = {}
    for entity, binomial in sorted(table.items()):
        if entity in EXISTING:
            eggs[entity] = EXISTING[entity]
            continue
        kin = sorted(EXISTING[k] for k, b in table.items() if b == binomial and k in EXISTING)
        eggs[entity] = kin[0] if kin else "exile_core:" + NAMES.get(entity, entity.split(":")[1]) + "_egg"
    own = sorted({e for e in eggs.values() if e.startswith("exile_core:")})
    if len(own) != len({e for b, e in eggs.items() if e.startswith("exile_core:")}):
        sys.exit("two birds would share one Exile Core egg id; add a NAMES entry")
    nests = {}
    for egg in sorted(set(eggs.values()) - INCUBATION_NESTS):
        ns, path = egg.split(":")
        stem = path[:-4] if path.endswith("_egg") else path
        nests[egg] = stem if ns == "exile_core" else f"{ns}_{stem}"
    return eggs, own, nests


def shell(key):
    if key not in SHELLS:
        sys.exit(f"no shell for {key}: add it to SHELLS")
    base, mark, pattern, size = SHELLS[key]
    return rgb(base), rgb(mark) if mark else None, pattern, size


def marks(rng, pixels, mark, pattern, base):
    """Speckles one pixel, spots two, blotches three; the rest of the shell stays clean."""
    if mark is None or pattern == "plain":
        return {}
    share = {"speckled": 0.16, "spotted": 0.1, "blotched": 0.07}[pattern]
    out = {}
    for p in pixels:
        if rng.random() < share:
            out[p] = mark
            if pattern != "speckled":
                q = (p[0] + 1, p[1]) if rng.random() < 0.5 else (p[0], p[1] + 1)
                if q in pixels:
                    out[q] = mix(mark, base, 0.35)
            if pattern == "blotched":
                q = (p[0] - 1, p[1] + 1)
                if q in pixels:
                    out[q] = mix(mark, base, 0.2)
    return out


def item_png(key):
    base, mark, pattern, size = shell(key)
    rng = random.Random(key)
    rows = SHAPES[size]
    inside = {(x, y) for y, a, b in rows for x in range(a, b + 1)}
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    edge = mix(base, (0, 0, 0), 0.45)
    shade = mix(base, (0, 0, 0), 0.18)
    light = mix(base, (255, 255, 255), 0.55)
    top = rows[0][0]
    bottom = rows[-1][0]
    interior = {p for p in inside if all(q in inside for q in ((p[0] - 1, p[1]), (p[0] + 1, p[1]), (p[0], p[1] - 1), (p[0], p[1] + 1)))}
    spots = marks(rng, interior, mark, pattern, base)
    for (x, y) in inside:
        if (x, y) not in interior:
            c = edge
        elif (x + 1, y) not in interior or (x, y + 1) not in interior or y >= bottom - 1:
            c = shade
        else:
            c = spots.get((x, y), base)
        im.putpixel((x, y), c + (255,))
    # the highlight: two pixels high on the left of the dome
    hx = min(x for x, y in interior if y == top + 2) if any(y == top + 2 for _, y in interior) else None
    if hx is not None:
        im.putpixel((hx, top + 2), light + (255,))
        if (hx, top + 3) in interior:
            im.putpixel((hx, top + 3), mix(light, base, 0.5) + (255,))
    return im


def sheet_png(key):
    base, mark, pattern, _ = shell(key)
    rng = random.Random("sheet:" + key)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cells = {(x, y) for x0, y0, x1, y1 in SHEET for x in range(x0, x1) for y in range(y0, y1)}
    spots = marks(rng, cells, mark, pattern, base)
    shade = mix(base, (0, 0, 0), 0.15)
    for (x, y) in cells:
        bottom_row = y in (3, 5, 8, 9) and (x, y + 1) not in cells
        im.putpixel((x, y), (shade if bottom_row else spots.get((x, y), base)) + (255,))
    return im


# Where the id's spelling is not the name players read (Ian: "Flamingo, not Flaminco", 45be8d864).
SPELLED = {"flaminco": "flamingo"}


def title(s):
    return " ".join(w.capitalize() for w in SPELLED.get(s, s).split("_"))


def files():
    eggs, own, nests = plan()
    out = {}
    j = lambda o: json.dumps(o, indent=2) + "\n"
    out["data/exile_core/exile/nests/birds.json"] = j({
        "_comment": "Generated by tools/bestiary/gen_bird_eggs.py from the taxonomy (class Aves, #599). Do not edit.",
        "birds": eggs,
        "nests": nests,
    })
    lang = {}
    drafts = drawn()
    for egg in own:
        path = egg.split(":")[1]
        key = path[:-4]
        if f"exile_core:item/egg/{path}" not in drafts:
            out[f"assets/exile_core/textures/item/egg/{path}.png"] = item_png(key)
        out[f"assets/exile_core/models/item/{path}.json"] = j({"parent": "minecraft:item/generated",
                                                                 "textures": {"layer0": f"exile_core:item/egg/{path}"}})
        lang[f"item.exile_core.{path}"] = title(key) + " Egg"
    hay, twig = [], []
    for egg, key in nests.items():
        out[f"assets/exile_core/textures/block/nest_eggs/{key}.png"] = sheet_png(key)
        for n, parent in enumerate(COUNTS, 1):
            out[f"assets/exile_core/models/block/nest_eggs/{key}_{n}.json"] = j({
                "parent": f"incubation:block/{parent}", "textures": {"eggs": f"exile_core:block/nest_eggs/{key}"}})
        # another mod's egg is named from its own path: the key's namespace prefix may itself hold underscores
        egg_name = lang.get(f"item.exile_core.{egg.split(':')[1]}") or title(key if egg.startswith("exile_core:") else egg.split(":")[1].removesuffix("_egg")) + " Egg"
        for kind, tag in (("hay", hay), ("twig", twig)):
            block = f"{kind}_{key}_nest"
            tag.append({"id": f"exile_core:{block}", "required": False})
            parts = [{"apply": {"model": f"incubation:block/{kind}_nest"}}]
            parts += [{"apply": {"model": f"exile_core:block/nest_eggs/{key}_{n}"}, "when": {"eggs": str(n)}} for n in range(1, 7)]
            out[f"assets/exile_core/blockstates/{block}.json"] = j({"multipart": parts})
            out[f"data/exile_core/loot_table/blocks/{block}.json"] = j({
                "type": "minecraft:block",
                "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                           "entries": [{"type": "minecraft:item", "name": f"incubation:{kind}_nest"}], "rolls": 1.0}],
                "random_sequence": f"exile_core:blocks/{block}"})
            lang[f"block.exile_core.{block}"] = f"{title(kind)} Nest of {egg_name}s"
    out["data/incubation/tags/block/hay_nests.json"] = j({"replace": False, "values": hay})
    out["data/incubation/tags/block/twig_nests.json"] = j({"replace": False, "values": twig})
    out["data/c/tags/item/eggs.json"] = j({"replace": False, "values": [{"id": e, "required": False} for e in own]})
    return out, lang


def same(path, content):
    if not path.exists():
        return False
    if isinstance(content, Image.Image):
        return Image.open(path).convert("RGBA").tobytes() == content.tobytes()
    return path.read_text() == content


def main():
    check = "--check" in sys.argv
    out, lang = files()
    stale = []
    for rel, content in out.items():
        path = RES / rel
        if same(path, content):
            continue
        stale.append(rel)
        if not check:
            path.parent.mkdir(parents=True, exist_ok=True)
            content.save(path) if isinstance(content, Image.Image) else path.write_text(content)
    lang_path = RES / "assets/exile_core/lang/en_us.json"
    current = json.loads(lang_path.read_text())
    if any(current.get(k) != v for k, v in lang.items()):
        stale.append("assets/exile_core/lang/en_us.json")
        if not check:
            current.update(lang)
            lang_path.write_text(json.dumps(current, indent=2, ensure_ascii=False) + "\n")
    if check and stale:
        print("stale (run tools/bestiary/gen_bird_eggs.py):", *stale, sep="\n  ")
        sys.exit(1)
    print(f"{len(out)} files, {len(stale)} {'stale' if check else 'written'}")


if __name__ == "__main__":
    main()
