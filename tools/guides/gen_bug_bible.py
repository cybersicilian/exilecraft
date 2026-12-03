#!/usr/bin/env python3
"""The Bug Collector's Bible: how to catch, keep and breed every critter in the pack, and where each one lives.

One source for the catch-and-keep system (#314). From butterflies.json (Bok's Banging Butterflies' species, refreshed
from its jar with --from-jar) and critters.json (every other critter a jar or cage holds) it writes
  - the Supplementaries capture tags in the exile-progression data pack (jar_catchable, cage_catchable,
    cage_baby_catchable), so the book and what a jar accepts never disagree,
  - the book's lang lines exile_core.guide.bug_bible.* into Exile Core's en_us.json, and
  - the recipe exile_core:bug_collectors_bible (a book and any small flower, at the crafting stump).

Run:   python3 tools/guides/gen_bug_bible.py           (add --check to fail if the outputs are stale)
Refresh the species after a Bok's update:
       python3 tools/guides/gen_bug_bible.py --from-jar path/to/butterflies-<version>.jar
"""
import json
import math
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from book import CORE_LANG, CORE_RES, PAGE_LIMIT, REPO, Book, lang_with, to_json, write_or_check  # noqa: E402

HERE = Path(__file__).resolve().parent
SPECIES = HERE / "butterflies.json"
CRITTERS = HERE / "critters.json"
RECIPE = CORE_RES / "data/exile_core/recipe/bug_collectors_bible.json"
SHELF = CORE_RES / "data/exile_core/exile/library/bug_collectors_bible.json"  # the Wake Hall library's copies
TAGS = REPO / "datapacks/exile-progression/data/supplementaries/tags/entity_type"
HOLDER_TAGS = {"jar": "jar_catchable", "cage": "cage_catchable", "cage_baby": "cage_baby_catchable"}
GILDABLE = CORE_RES / "data/exile_core/tags/entity_type/gildable.json"  # Exile Core critters/Gilding (#457)

LINE_WIDTH = 19  # characters on a book line
PAGE_LINES = 12  # body lines left under a page's title

HABITATS = [  # Bok's habitat keys, grouped into the book's pages in this order
    (("plains",), "Plains"), (("forests",), "Forests"), (("wetlands",), "Wetlands"), (("jungles",), "Jungles"),
    (("savannas",), "Savannas"), (("hills", "plateaus"), "Hills and Plateaus"), (("ice",), "Snow and Ice"),
    (("villages",), "Villages"), (("nether",), "The Nether"), (("end",), "The End"),
]
WHEN = {"diurnal": "day", "nocturnal": "night", "crepuscular": "dusk", "cathemeral": "any hour"}
FOOD_NAMES = {"sweet_berry_bush": "sweet berries", "none": "no flower"}

INTRO = [
    ("Bug Collector's Bible",
     "Every small thing that flies, crawls or hops, and how to keep it: the net, the bottle, the jar and the cage. "
     "The second half lists where each one lives.\n\nFor whoever caught the first one"),
    ("The Net",
     "Sticks and string make a butterfly net. Swing it at any critter and the net holds it. Use a full net to "
     "free it, or to put it in the jar, cage or bucket in your other hand. A netted butterfly can be bottled or pinned."),
    ("Nets and Fire",
     "Lava moths, and any critter that doesn't burn, burn an ordinary net. Craft the net with magma cream first "
     "to make it fireproof, and carry it whenever you hunt in the Nether."),
    ("Bottles",
     "A full net and a glass bottle make a bottled butterfly. A caterpillar, picked up by hand, and a bottle make "
     "a bottled caterpillar. Bottles count as decor in a home, more than an empty jar."),
    ("Specimens",
     "A full net, paper and an iron nugget pin a specimen to a scroll. Study scrolls at the microscope (spyglass, "
     "stick, stone slab) to fill in a Lepidopterist's Book: your record of every species."),
    ("Jars",
     "Use an empty jar on a small critter to catch it. Set the jar down and the critter lives on inside it: a "
     "terrarium for the shelf. Butterflies and caterpillars fit in jars too."),
    ("Cages",
     "Bigger critters, and the young of farm animals, go in a cage the same way. A cage is iron work. Tame a cat "
     "or parrot first: they will not go in untamed. The last pages say what fits where."),
    ("The Life Cycle",
     "Butterflies lay eggs on leaves. Eggs hatch into caterpillars, which eat the leaves, spin a chrysalis and "
     "hatch. Off leaves a caterpillar starves, so carry it to fresh leaves by hand."),
    ("Breeding",
     "Feed a butterfly its favourite flower, named on its line in this book, and it breeds. A butterfly feeder "
     "(iron, bamboo and string) holds one stack and feeds them for you."),
    ("Mud, Flowers, Silk",
     "Butterflies gather on mud beside water, and it lengthens their lives. Many pollinate the flowers they visit, "
     "which then bud. A silk moth cocoon gives silk for string or paper, and kills the moth."),
    ("Gilded Critters",
     "Rarely, one in some four hundred, a critter is born gilded: gold from wing to toe. The Systema names it the "
     "variety aurum of its kind (Apis mellifera var. aurum). It never wanders off, and stays gilded in a jar."),
    ("Gilt",
     "Draw a brush over a living gilded critter and it gives a pinch of gilt, once a day. At the Alchemy bench, gilt "
     "makes a draught Gilded: whoever drinks it shares it with everyone close by, for half as long each."),
    ("Reading the Lists",
     "Each line names a species, when it flies and the flower it eats. Rare species are marked (rare). A species "
     "can live in more than one place. Clippers come in twelve colours."),
]
RARE_FINDS_INTRO = "Five strange species keep no ordinary habitat."
OUTRO = ("Keeping a Collection",
         "Jars and bottles count toward a home's decor. A room of them is a small museum. When a new mod brings new "
         "critters, this book gains their pages.")


def food_name(food: str | None) -> str:
    key = (food or "minecraft:none").split(":")[-1].removeprefix("bud_")
    return FOOD_NAMES.get(key, key.replace("_", " "))


def short_name(name: str) -> str:
    short = name.removesuffix(" Butterfly").replace(" Butterfly (", " (")
    return name if short == "Common" else short


def species_lines(species: list[dict]) -> list[str]:
    """One line per species; the twelve clippers collapse into one."""
    out, clipper_done = [], False
    for s in species:
        if s["id"].startswith("clipper"):
            if clipper_done:
                continue
            clipper_done, name = True, "Clipper (12 colours)"
        else:
            name = short_name(s["name"])
        rare = " (rare)" if s["rarity"] == "rare" else ""
        out.append(f"{name}: {WHEN[s['when']]}, {food_name(s['food'])}{rare}")
    return out


def fits(lines: list[str]) -> bool:
    return (sum(math.ceil(len(line) / LINE_WIDTH) for line in lines) <= PAGE_LINES
            and len("\n".join(lines)) <= PAGE_LIMIT)


def paginate(title: str, lines: list[str], lead: str = "") -> list[tuple[str, str]]:
    """Spread lines evenly over the fewest pages that hold them; a lead line opens the first page."""
    items = ([lead] if lead else []) + lines
    for count in range(1, len(items) + 1):
        size = math.ceil(len(items) / count)
        pages = [items[i:i + size] for i in range(0, len(items), size)]
        if all(fits(p) for p in pages):
            break
    else:
        sys.exit(f"{title}: a single line is too long for a page")
    return [(title if i == 0 else f"{title} ({i + 1})", "\n".join(p)) for i, p in enumerate(pages)]


def species_pages(species: list[dict]) -> list[tuple[str, str]]:
    adults = [s for s in species if not s["variant"]]
    pages = []
    for keys, label in HABITATS:
        here = sorted((s for s in adults if set(keys) & set(s["habitats"]) and s["type"] != "special"),
                      key=lambda s: s["name"])
        if here:
            pages += paginate(label, species_lines(here))
    special = [s for s in adults if s["type"] == "special"]
    notes = {"lava": "the Nether; burns a plain net", "obsidian": "the End", "ice": "snow and ice; moves frozen",
             "peacemaker": "the Peacemaker's jungle lair; keep clear", "light": "glows at night; seldom seen"}
    lines = [f"{s['name']}: {notes.get(s['id'], ', '.join(s['habitats']) or 'unknown')}" for s in special]
    pages += paginate("Rare Finds", lines, RARE_FINDS_INTRO)
    return pages


def critter_pages(critters: list[dict]) -> list[tuple[str, str]]:
    pages = []
    for holder, label in (("jar", "Jar Critters"), ("cage", "Cage Critters"), ("cage_baby", "Young in Cages")):
        rows = sorted((c for c in critters if c["holder"] == holder), key=lambda c: c["name"])
        pages += paginate(label, [f"{c['name']}: {c['where']}" for c in rows])
    return pages


def tag(ids: list[str]) -> dict:
    seen = list(dict.fromkeys(ids))
    return {"_comment": "Generated by tools/guides/gen_bug_bible.py from critters.json and butterflies.json.",
            "replace": False, "values": [{"id": i, "required": False} for i in seen]}


def tags(species: list[dict], critters: list[dict]) -> dict[Path, str]:
    ids = {holder: [c["id"] for c in critters if c["holder"] == holder] for holder in HOLDER_TAGS}
    bugs = [f"butterflies:{s['id']}" for s in species] + [f"butterflies:{s['id']}_caterpillar" for s in species]
    ids["jar"] = bugs + ids["jar"]
    gild = [f"butterflies:{s['id']}" for s in species] + [c["id"] for c in critters if c.get("gild")]
    return {TAGS / f"{name}.json": to_json(tag(ids[holder])) for holder, name in HOLDER_TAGS.items()} \
        | {GILDABLE: to_json(tag(gild))}


def from_jar(jar: Path) -> None:
    """Refresh butterflies.json from a Bok's Banging Butterflies jar."""
    z = zipfile.ZipFile(jar)
    lang = json.loads(z.read("assets/butterflies/lang/en_us.json"))
    rows = []
    for n in sorted(z.namelist()):
        if n.startswith("data/butterflies/butterfly_data/") and n.endswith(".json"):
            d = json.loads(z.read(n))
            sid = d["entityId"]
            rows.append({"id": sid, "name": lang.get(f"item.butterflies.{sid}") or lang[f"entity.butterflies.{sid}"],
                         "type": d.get("type", "butterfly"), "variant": n.split("/")[-2] == "variant",
                         "habitats": d.get("habitats", []), "when": d.get("diurnality", "diurnal"),
                         "food": d.get("foodSource"), "rarity": d.get("rarity", "common"),
                         "traits": d.get("traits", [])})
    rows.sort(key=lambda r: r["id"])
    out = {"_comment": f"Extracted from {jar.name} by gen_bug_bible.py --from-jar; do not edit by hand.",
           "species": rows}
    SPECIES.write_text(to_json(out))
    print(f"{len(rows)} species -> {SPECIES.relative_to(REPO)}")


def main() -> None:
    if "--from-jar" in sys.argv:
        from_jar(Path(sys.argv[sys.argv.index("--from-jar") + 1]))
        return
    species = json.loads(SPECIES.read_text())["species"]
    critters = json.loads(CRITTERS.read_text())["critters"]
    book = Book(prefix="exile_core.guide.bug_bible", title="Bug Collector's Bible", author="Those who kept the jars",
                lore="Where every critter lives, and how to keep it",
                pages=INTRO + species_pages(species) + critter_pages(critters) + [OUTRO])
    recipe = {
        "_comment": "Generated by tools/guides/gen_bug_bible.py; edit the text there.",
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "minecraft:book"}, {"tag": "minecraft:small_flowers"}],
        "result": book.stack(),
    }
    shelf = {"_comment": "Generated by tools/guides/gen_bug_bible.py; edit the text there.", "order": 10,
             "books": [book.stack()]}
    outputs = {CORE_LANG: lang_with(book), RECIPE: to_json(recipe), SHELF: to_json(shelf)} | tags(species, critters)
    write_or_check(outputs, "tools/guides/gen_bug_bible.py")
    print(f"{len(book.pages)} pages")


if __name__ == "__main__":
    main()
