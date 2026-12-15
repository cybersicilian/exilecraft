#!/usr/bin/env python3
"""Write the Compendium's Bestiary and Herbarium chapters from the pack's own data.

    python3 tools/encyclopedia/natural_history.py [--index DIR] [--check]

Reads the Systema (tools/bestiary/genera.csv, species.csv, flora.csv), the bestiary pages
(mods/*/src/main/resources/data/<ns>/exile/bestiary/*.json), the progression ledger's mob rows and
generated acts, Exile Core's foods and Alchemy roster, and, with --index, a content index of the
pack's jars (tools/progression/index_jars.py) for display names and loot. Writes src/bestiary.md
and src/herbarium.md; build.py binds them like any other chapter. --check exits 1 if either is stale.
"""
from __future__ import annotations

import argparse
import csv
import glob
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

from plant_uses import CRAFTS, Uses

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SYSTEMA = ROOT / "tools/bestiary"
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"

MODS = {
    "minecraft": "Minecraft", "alexsmobs": "Alex's Mobs", "naturalist": "Naturalist", "friendsandfoes": "Friends&Foes",
    "enderzoology": "Ender Zoology", "endermanoverhaul": "Enderman Overhaul", "creeperoverhaul": "Creeper Overhaul",
    "variantsandventures": "Variants&Ventures", "twilightforest": "Twilight Forest", "mowziesmobs": "Mowzie's Mobs",
    "irons_spellbooks": "Iron's Spells", "ars_nouveau": "Ars Nouveau", "botania": "Botania", "neovitae": "Neo Vitae",
    "tconstruct": "Tinkers", "quark": "Quark", "supplementaries": "Supplementaries", "butterflies": "Bok's Butterflies",
    "celestech": "CelesTech", "create_confectionery": "Create Confectionery", "exile_frontier": "Exile Frontier",
    "exile_commons": "Exile Commons", "exile_legends": "Exile Legends", "dynamictrees": "Dynamic Trees",
    "dynamictreesplus": "Dynamic Trees Plus", "dtterralith": "Terralith", "dtquark": "Quark", "farmersdelight": "Farmer's Delight",
    "garnished": "Garnished", "create_stats": "Create Stats", "createbb": "Broken Bad", "createcafe": "Create Cafe",
    "createmadlab": "Mad Lab", "oritech": "Oritech", "rocketnautics": "Cosmonautics",
}
KINGDOMS = {
    "Animalia": "Real animals, by their real names.",
    "Plantae": "Plants, and the creepers, which are walking plants.",
    "Fungi": "Mushrooms, moulds and lichens, and the Nether's fungal forests.",
    "Chromista": "Kelp and the other brown seaweeds.",
    "Necrota": "The risen dead: zombies, skeletons and their kin.",
    "Animae": "Spirits and souls.",
    "Vacua": "Creatures of the void: endermen and the End's fauna.",
    "Sidera": "Things from the sky and the stars.",
    "Elementa": "Living wind, flame, frost and stone.",
    "Inferna": "Natives of the Nether.",
    "Sculcata": "The sculk and what grows in the deep dark.",
    "Fae": "Pixies, sprites and the small folk of magic.",
    "Machinae": "Golems: bodies raised whole and set walking by a maker.",
    "Automata": "Clockwork and engines that act of themselves: the old Artificer order's works and its wardens.",
    "Protozoa": "Slimes and other single great cells.",
}
FOREIGN = {"cut", "hide", "merge"}


def read_csv(path: Path) -> list[dict]:
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


class Pack:
    """Everything the two chapters read, in one place."""

    def __init__(self, index: str | None):
        self.index = index
        self.genera = {r["genus"]: [r["kingdom"], r["class"], r["order"], r["family"]] for r in read_csv(SYSTEMA / "genera.csv")}
        self.lang: dict[str, str] = {}
        self.loot: dict[str, dict] = {}
        for f in sorted(glob.glob(f"{index}/*.json")) if index else []:
            d = json.load(open(f, encoding="utf-8"))
            self.lang.update(d.get("lang", {}))
            self.loot.update(d.get("loot_tables", {}))
        self.pages = {}
        for f in glob.glob(str(ROOT / "mods/*/src/main/resources/data/*/exile/bestiary/*.json")):
            page = json.load(open(f, encoding="utf-8"))
            self.pages[page.get("entity", "")] = page
        self.mob_rows = {}
        self.acts: dict[str, tuple[int, str]] = {}
        for f in sorted((ROOT / "docs/progression/ledger").glob("*.csv")):
            for r in read_csv(f):
                if r["item"].startswith("mob:"):
                    self.mob_rows[r["item"][4:]] = r
        for f in sorted(CORE.glob("progression/*.json")):
            for e in json.load(open(f, encoding="utf-8")).get("entries", []):
                self.acts[e["id"]] = (e.get("act", 0), e.get("change", "keep"))
        self.kcal = {}
        for f in sorted(CORE.glob("foods/*.json")):
            for k, v in json.load(open(f, encoding="utf-8")).items():
                if isinstance(v, dict) and "calories" in v:
                    self.kcal[k] = v["calories"]
        self.reagents = defaultdict(list)
        roster = json.load(open(CORE / "alchemy_ingredients/roster.json", encoding="utf-8"))
        for name, ing in roster["ingredients"].items():
            for item in ing["items"]:
                self.reagents[item].append(name.replace("_", " "))

    def name(self, kind: str, ident: str) -> str:
        ns, _, p = ident.partition(":")
        for k in (kind, "item", "block"):
            v = self.lang.get(f"{k}.{ns}.{p}")
            if v and "%" not in v:
                return v
        return p.split("/")[-1].replace("_", " ").capitalize()

    def names(self, ids: set[str], n: int = 4) -> str:
        """Display names of up to n items or fluids, then how many more."""
        found = sorted({self.fluid(i) for i in ids})
        return ", ".join(found[:n]) + (f" and {len(found) - n} more" if len(found) > n else "")

    def fluid(self, ident: str) -> str:
        ns, _, p = ident.partition(":")
        for k in ("fluid_type", "fluid", "item", "block"):
            v = self.lang.get(f"{k}.{ns}.{p.replace('/', '.')}")
            if v and "%" not in v:
                return v
        return p.split("/")[-1].replace("_", " ").capitalize()

    def drops(self, entity: str, n: int = 4) -> str:
        ns, _, p = entity.partition(":")
        table = self.loot.get(f"{ns}:entities/{p}")
        found: list[str] = []

        def walk(o):
            if isinstance(o, dict):
                if o.get("type") in ("minecraft:item", "item") and isinstance(o.get("name"), str):
                    nm = self.name("item", o["name"])
                    if nm not in found:
                        found.append(nm)
                for v in o.values():
                    walk(v)
            elif isinstance(o, list):
                for v in o:
                    walk(v)
        walk(table or {})
        return ", ".join(found[:n]) + (" and more" if len(found) > n else "")


def words(habitat: list[str]) -> str:
    out = []
    for h in habitat:
        w = h.lstrip("#").split(":")[-1].replace("is_", "").replace("_", " ")
        out.append({"overworld": "the Overworld", "the nether": "the Nether", "the end": "the End"}.get(w, w))
    return ", ".join(dict.fromkeys(out))


def cell(text: str) -> str:
    return str(text).replace("|", "/").replace("\n", " ").strip() or "—"


def mods_of(ids: list[str]) -> str:
    return "; ".join(dict.fromkeys(MODS.get(i.split(":")[0], i.split(":")[0]) for i in ids))


def tree(rows: list[dict], genera: dict) -> dict:
    """kingdom -> class -> order -> rows, each level sorted."""
    t: dict = defaultdict(lambda: defaultdict(lambda: defaultdict(list)))
    for r in rows:
        k, c, o, _ = genera[r["taxon"].split()[0]]
        t[k][c][o].append(r)
    return t


def taxon_cell(r: dict, genera: dict) -> str:
    return f"*{r['taxon']}*"


def bestiary(pack: Pack) -> str:
    by_taxon: dict[str, list[str]] = defaultdict(list)
    forms: dict[str, str] = {}
    for r in read_csv(SYSTEMA / "species.csv"):
        by_taxon[r["taxon"]].append(r["entity"])
        if r["forms"]:
            forms[r["taxon"]] = ", ".join(s.strip("_").replace("_", " ") for s in r["forms"].split())
    rows = [{"taxon": t, "ids": ids} for t, ids in by_taxon.items()]
    t = tree(rows, pack.genera)
    total = sum(len(v) for v in by_taxon.values())
    out = ["This chapter is every creature in the pack, filed by its scientific name. It is generated from the Systema, "
           "the table the in-game Artificer's Bestiary reads (`tools/bestiary/`), together with each creature's bestiary "
           "page, its row in the progression ledger, and its loot table. "
           f"It holds {len(by_taxon)} species and subspecies, covering {total} creatures from {len(set(e.split(':')[0] for ids in by_taxon.values() for e in ids))} mods.",
           "",
           "## Reading an entry",
           "",
           "- **Names.** Each creature has a genus and a species, and a biome variant adds a subspecies: the desert creeper "
           "is *Displodia sibilans deserti*, a subspecies of the creeper, *Displodia sibilans*. Real animals keep their real names. "
           "Castes, life stages, morphs and summons share their parent's name, and creatures from two mods that share a name are one row.",
           "- **Found** gives the act and the places it lives: from its bestiary page where it has one, otherwise from the ledger.",
           "- **Weak and resists** are the damage kinds its page lists: blunt, blades, piercing, ranged, fire, cold, lightning.",
           "- **Drops** are the first items in its loot table.",
           "",
           "## The kingdoms",
           "",
           "| Kingdom | What lives in it | Species |",
           "| --- | --- | --- |"]
    for k in sorted(t):
        n = sum(len(rs) for c in t[k].values() for rs in c.values())
        out.append(f"| {k} | {KINGDOMS.get(k, '')} | {n} |")
    for k in sorted(t):
        out += ["", f"## {k}", "", KINGDOMS.get(k, "")]
        for c in sorted(t[k]):
            out += ["", f"### {c}"]
            for o in sorted(t[k][c]):
                out += ["", f"#### {o}", "",
                        "| Creature | Scientific name | Family | Found | Weak / resists | Drops |",
                        "| --- | --- | --- | --- | --- | --- |"]
                for r in sorted(t[k][c][o], key=lambda r: (pack.genera[r["taxon"].split()[0]][3], r["taxon"])):
                    ids = r["ids"]
                    names = list(dict.fromkeys(pack.name("entity", e) for e in ids))
                    creature = " / ".join(names) + f" ({mods_of(ids)})"
                    if r["taxon"] in forms:
                        creature += f"; also {forms[r['taxon']]}"
                    page = next((pack.pages[e] for e in ids if e in pack.pages), None)
                    row = next((pack.mob_rows[e] for e in ids if e in pack.mob_rows), None)
                    if page:
                        found = f"Act {page.get('act', 0)}: {words(page.get('habitat', []))}"
                    elif row:
                        found = f"Act {row['act']}: {row['gate'].split(';')[0].removeprefix('Spawns: ')}"
                    else:
                        found = ""
                    wr = ""
                    if page and (page.get("weaknesses") or page.get("resistances")):
                        wr = ", ".join(page.get("weaknesses", [])) or "—"
                        if page.get("resistances"):
                            wr += " / " + ", ".join(page["resistances"])
                    drops = next((d for d in (pack.drops(e) for e in ids) if d), "")
                    family = pack.genera[r["taxon"].split()[0]][3]
                    out.append(f"| {cell(creature)} | *{r['taxon']}* | {family} | {cell(found)} | {cell(wr)} | {cell(drops)} |")
    return "\n".join(out) + "\n"


WOOD = ("sapling", "seed", "_log", "propagule", "fungus_stem")


def herbarium(pack: Pack) -> str:
    gone = {i for i, (_, ch) in pack.acts.items() if ch in FOREIGN}
    uses = Uses(pack.index, set(pack.kcal), gone)
    rows = []
    for r in read_csv(SYSTEMA / "flora.csv"):
        ids = r["ids"].split()
        fates = [pack.acts[i] for i in ids if i in pack.acts]
        if fates and all(ch in FOREIGN for _, ch in fates):
            continue
        r["ids"], r["acts"] = ids, [a for a, ch in fates if ch not in FOREIGN]
        r["uses"] = {c: set() for c in CRAFTS}
        for i in ids:
            for c, made in uses.of(i).items():
                r["uses"][c] |= made - set(ids)
        r["tree"] = all(any(w in i for w in WOOD) for i in ids)
        rows.append(r)
    woven = {c: sum(1 for r in rows if r["uses"][c]) for c in CRAFTS}
    every = [r for r in rows if all(r["uses"].values())]
    bare = [r for r in rows if not any(r["uses"].values())]
    t = tree(rows, pack.genera)
    out = ["This chapter is every plant, tree, fungus and seaweed in the pack, filed by its scientific name, and what each "
           "one feeds in the three crafts that live on plants: the kitchen, drinks and Alchemy. It is generated from the "
           "same Systema as the Bestiary (`tools/bestiary/flora.csv`), the pack's recipes as the exile-progression datapack "
           "leaves them, Exile Core's kitchen recipes and foods, and the Alchemy roster. "
           f"It holds {len(rows)} species from {len(set(i.split(':')[0] for r in rows for i in r['ids']))} mods.",
           "",
           "## Reading an entry",
           "",
           "- **Names.** Real plants keep their real names. Plants of the Nether, the End, the Twilight Forest and of magic have "
           "genera of their own. A colour or climate form of one plant is a subspecies (Quark's blossom trees are one species, "
           "*Florarbor polychroma*, in five climates). The seed, sapling, crop and wild forms of a plant are one row.",
           "- **Act** is the earliest act any of its items belongs to in the progression ledger.",
           "- **Kitchen** is the dishes it goes into (and its calories eaten raw). **Drinks** is what it is brewed, "
           "fermented, juiced or distilled into. **Alchemy** is its name as a cauldron ingredient and the elixirs it makes. "
           "A use through a prepared form counts: wheat feeds bread through flour.",
           "",
           "## The weave",
           "",
           "Every plant should feed at least one of the three crafts, and a crop, fruit or herb should feed more than one: "
           "a field is a kitchen, a cellar and an apothecary at once. The table counts where the pack stands today.",
           "",
           "| Measure | Plants | Share |",
           "| --- | --- | --- |"]
    n = len(rows) or 1
    for label, k in (("Feeds the kitchen", woven["cooking"]), ("Feeds drinks", woven["brewing"]), ("Feeds Alchemy", woven["alchemy"]),
                     ("Feeds all three", len(every)), ("Feeds none (gaps)", len(bare)),
                     ("Gaps that are timber trees", sum(1 for r in bare if r["tree"]))):
        out.append(f"| {label} | {k} | {round(100 * k / n)}% |")
    out += ["", "### Plants that feed all three", "", ", ".join(sorted(r["name"] for r in every)) + ".",
            "", "### Gaps", "",
            "These feed no craft yet. Each needs at least one use that fits it: an herb an Alchemy ingredient, a fruit or "
            "grain a dish and a drink, a tree its sap, bark, resin or leaves.",
            "", "| Plant | Scientific name | Kind |", "| --- | --- | --- |"]
    for r in sorted(bare, key=lambda r: (r["tree"], r["name"])):
        out.append(f"| {cell(r['name'])} ({mods_of(r['ids'])}) | *{r['taxon']}* | {'tree' if r['tree'] else 'plant'} |")
    out += ["", "## The kingdoms", "", "| Kingdom | What grows in it | Species |", "| --- | --- | --- |"]
    for k in sorted(t):
        out.append(f"| {k} | {KINGDOMS.get(k, '')} | {sum(len(rs) for c in t[k].values() for rs in c.values())} |")
    for k in sorted(t):
        out += ["", f"## {k}", "", KINGDOMS.get(k, "")]
        for c in sorted(t[k]):
            out += ["", f"### {c}"]
            for o in sorted(t[k][c]):
                out += ["", f"#### {o}", "",
                        "| Plant | Scientific name | Found | Act | Kitchen | Drinks | Alchemy |",
                        "| --- | --- | --- | --- | --- | --- | --- |"]
                for r in sorted(t[k][c][o], key=lambda r: (pack.genera[r["taxon"].split()[0]][3], r["taxon"])):
                    kcal = [pack.kcal[i] for i in r["ids"] if i in pack.kcal]
                    kitchen = pack.names(r["uses"]["cooking"])
                    if kcal:
                        kitchen = f"raw, {max(kcal)} kcal" + (f"; {kitchen}" if kitchen else "")
                    reag = sorted(n for n in r["uses"]["alchemy"] if ":" not in n)
                    alch = ", ".join(reag + [pack.names({n for n in r["uses"]["alchemy"] if ":" in n})]).strip(", ")
                    family = pack.genera[r["taxon"].split()[0]][3]
                    act = str(min(r["acts"])) if r["acts"] else ""
                    out.append(f"| {cell(r['name'])} ({mods_of(r['ids'])}) | *{r['taxon']}* ({family}) | {cell(r['found'])} | "
                               f"{cell(act)} | {cell(kitchen)} | {cell(pack.names(r['uses']['brewing']))} | {cell(alch)} |")
    return "\n".join(out) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", help="content index directory (names and loot)")
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    pack = Pack(a.index)
    stale = []
    for name, text in (("bestiary.md", bestiary(pack)), ("herbarium.md", herbarium(pack))):
        path = HERE / "src" / name
        if path.exists() and path.read_text(encoding="utf-8") == text:
            continue
        if a.check:
            stale.append(name)
        else:
            path.write_text(text, encoding="utf-8")
            print(f"wrote src/{name}: {text.count(chr(10))} lines")
    if stale:
        print("stale: " + ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
