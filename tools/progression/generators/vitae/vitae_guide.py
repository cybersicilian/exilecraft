#!/usr/bin/env python3
"""Scriptura Vitae (Neo Vitae's Modonomicon guide) drops what the pack cut (#1366).

    python3 -I tools/progression/generators/vitae/vitae_guide.py           # rewrite the overrides
    python3 -I tools/progression/generators/vitae/vitae_guide.py --check   # exit 1 if they are stale

Reads the book from the Neo Vitae jar ($PACK_JARS, else pack-run/client/mods), the ledger's cuts (every rule file's
`remove_outputs`, i.e. ledger_cuts.json) and the recipe rules, and the guide's English text (the jar's lang with the
pack's resource-pack overrides laid over it). Writes datapacks/exile-progression/data/neovitae/modonomicon/books/guide/,
which this tool owns whole (each run replaces it):

  - a page goes when it shows a cut item, shows a recipe the rules remove, or its text names a cut item;
  - an entry goes (Modonomicon's `load_condition` false) when its icon, name or description is cut content, its first
    page went, or no page is left; a category goes, entries and all, when its name or description is cut content
    or none of its entries is left, and takes its first entry's icon when its own is cut;
  - an entry that unlocks by reading an entry that went goes too; a kept entry loses parents that went, so the book
    still opens (Modonomicon refuses a book with dangling links).

Cut item names and CUT_TERMS are matched whole-word, case-insensitive, against the English the player reads; a kept
entry's text that only mentions cut content in passing is rewritten in one_resonance's lang override instead. Re-run
after a ledger cut, a lang override change or a Neo Vitae update.
"""
import argparse, copy, glob, json, os, re, shutil, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "../.."))
import recipe_rules  # noqa: E402
from repo_paths import REPO, PACK_RUN  # noqa: E402

BOOK = "data/neovitae/modonomicon/books/guide/"
OUT = os.path.join(REPO, "datapacks/exile-progression", BOOK)
LANG_OVERRIDES = "mods/*/src/main/resources/resourcepacks/*/assets/neovitae/lang/en_us.json"
GONE = {"type": "modonomicon:false"}
ITEM_KEYS = ("item", "entity_id")          # page fields that show a thing (spotlight item, entity page)
RECIPE_KEYS = ("recipe_id_1", "recipe_id_2")
TEXT_KEYS = ("text", "title", "title1", "title2", "name", "multiblock_name")


def jar_path(jars):
    found = sorted(glob.glob(os.path.join(jars, "neovitae-*.jar")))
    if not found:
        sys.exit(f"vitae_guide: no neovitae-*.jar in {jars} (set PACK_JARS)")
    return found[-1]


def read_jar(path):
    """The book's JSON files by path under BOOK, the jar's English, and its recipes by id."""
    book, recipes = {}, {}
    with zipfile.ZipFile(path) as z:
        lang = json.loads(z.read("assets/neovitae/lang/en_us.json"))
        for n in z.namelist():
            if n.endswith(".json") and n.startswith(BOOK):
                book[n[len(BOOK):]] = json.loads(z.read(n))
            elif n.endswith(".json") and n.startswith("data/neovitae/recipe/"):
                recipes["neovitae:" + n[len("data/neovitae/recipe/"):-5]] = json.loads(z.read(n))
    return book, lang, recipes


def with_pack_recipes(recipes):
    """The jar's recipes with the data pack's neovitae recipes laid over them (a removal file drops its id)."""
    for _, rid, j in recipe_rules.recipe_files(os.path.join(REPO, "datapacks/exile-progression/data")):
        if rid.startswith("neovitae:"):
            if recipe_rules.is_removal(j):
                recipes.pop(rid, None)
            else:
                recipes[rid] = j
    return recipes


def english(lang):
    for p in sorted(glob.glob(os.path.join(REPO, LANG_OVERRIDES))):
        with open(p, encoding="utf-8") as f:
            lang.update(json.load(f))
    return lang


# What the guide calls cut content in its own words, beyond the cut items' names. Each line is a cut ledger row of
# docs/progression/ledger/vitae.csv (the mechanic in brackets); a pattern is matched whole-word, case-insensitive.
CUT_TERMS = {
    r"orbs?(?: of vitae)?": "blood orbs (mechanic:soul_network)",
    r"anima|soul network": "the soul network (mechanic:soul_network)",
    r"(?:specialized|specialised) (?:runes?|variants?)|(?:displacement|dislocation|acceleration|capacity|"
    r"augmented capacity|speed|sacrifice|self-sacrifice|charging|orb) runes?": "specialised runes (mechanic:altar_rune_maths)",
    r"(?:alchemy |crafting |movement |day/night |day |night )?arrays?": "alchemy arrays (mechanic:alchemy_arrays)",
    r"sentient|upgrade tomes?|downgrades?": "sentient equipment (mechanic:sentient_equipment)",
    r"spiritus|demon will": "Spiritus (mechanic:spiritus)",
    r"routing nodes?|routers?": "item routing (mechanic:routing)",
    r"incense|tranquility": "tranquility (mechanic:tranquility)",
    r"hellforged": "hellforged metal (neovitae:ingot_hellforged)",
    r"well of suffering|ritual stones?|activation crystals?": "the ritual grammar (mechanic:rituals)",
    r"JEI": "a recipe viewer the pack hides (the Ledger shows recipes)",
}
# Page types that only show cut mechanics: sentient tables, rituals, flasks and Tabula Vitae, forge, athanor, arrays,
# meteors, Spiritus gems, orbs, and the rune table (it lists the specialised runes).
CUT_PAGE_TYPES = {"neovitae:" + t for t in (
    "sentient_upgrade_table", "sentient_downgrade_recipe", "ritual_info", "flask_recipe", "tabula_vitae_recipe",
    "hellfire_forge_recipe", "athanor_recipe", "alchemy_array_recipe", "meteor_catalog", "spiritus_gem_stats",
    "blood_orb_stats", "altar_tier_info")}


def cut_terms(rules, lang):
    """Pattern -> what it names: every cut Neo Vitae item's English name, then CUT_TERMS."""
    terms = {}
    for key, name in lang.items():
        m = re.fullmatch(r"(?:item|block)\.neovitae\.([a-z0-9_]+)", key)
        if m and rules.outputs.matches("neovitae:" + m.group(1)) and len(name) > 3:
            terms[re.escape(name)] = "neovitae:" + m.group(1)
    terms.update(CUT_TERMS)
    return terms


class Pruner:
    def __init__(self, rules, lang, recipes):
        self.rules, self.lang, self.recipes = rules, lang, recipes
        self.terms = [(re.compile(r"(?<![\w-])(?:" + t + r")(?![\w-])", re.I), what)
                      for t, what in sorted(cut_terms(rules, lang).items(), key=lambda kv: -len(kv[0]))]

    def item_cut(self, i):
        return isinstance(i, str) and self.rules.outputs.matches(i)

    def text_cut(self, key):
        """What cut content a lang key's English names, or None."""
        text = self.lang.get(key, "") if isinstance(key, str) else ""
        return next((what for rx, what in self.terms if rx.search(text)), None)

    def recipe_gone(self, rid):
        """Removed by the rules, or a Neo Vitae recipe the game no longer has (the page would fail to load)."""
        if rid not in self.recipes:
            return rid.startswith("neovitae:")
        return self.rules.removes(rid, self.recipes[rid]) or \
            any(self.item_cut(i) for i in recipe_rules.result_ids(self.recipes[rid]))

    def page_why(self, page):
        if page.get("type") in CUT_PAGE_TYPES:
            return f"page type {page['type']} shows cut content"
        for k in ITEM_KEYS:
            v = page.get(k)
            v = v.get("item") or v.get("id") if isinstance(v, dict) else v
            if self.item_cut(v):
                return f"shows {v}"
        for k in RECIPE_KEYS:
            if page.get(k) and self.recipe_gone(page[k]):
                return f"recipe {page[k]} is removed"
        for k in TEXT_KEYS:
            hit = self.text_cut(page.get(k))
            if hit:
                return f"{k} names {hit}"
        return None

    def entry_why(self, entry):
        icon = (entry.get("icon") or {}).get("item")
        if self.item_cut(icon):
            return f"icon {icon} is cut"
        for k in ("name", "description"):
            hit = self.text_cut(entry.get(k))
            if hit:
                return f"{k} names {hit}"
        return None


def prune(book, pr):
    """Returns ({path: JSON to write}, {entry id: reason}) for the whole book."""
    entries = {p[len("entries/"):-5]: j for p, j in book.items() if p.startswith("entries/")}
    cut_chapters = {p[len("categories/"):-5]: pr.entry_why(dict(c, icon=None))
                    for p, c in book.items() if p.startswith("categories/")}
    gone, pages = {}, {}
    for eid, e in entries.items():
        chapter = cut_chapters.get(e.get("category"))
        why = f"its chapter's {chapter}" if chapter else pr.entry_why(e)
        kept, dropped = [], []
        for i, p in enumerate(e.get("pages", [])):
            (dropped if pr.page_why(p) else kept).append(i)
        if not why and 0 in dropped:
            why = "its first page " + pr.page_why(e["pages"][0])
        if not why and not kept:
            why = "every page is cut content"
        if why:
            gone[eid] = why
        else:
            pages[eid] = kept
    while True:                                   # an entry that opens only by reading a cut one is about it too
        more = {eid: f"it opens from {cond}, which went" for eid, e in entries.items() if eid not in gone
                for cond in [(e.get("condition") or {}).get("entry_id")] if cond in gone}
        if not more:
            break
        gone.update(more)
    out = {}
    for eid, e in entries.items():
        path = f"entries/{eid}.json"
        if eid in gone:
            out[path] = dict(e, load_condition=GONE)
            continue
        new = copy.deepcopy(e)
        new["pages"] = [e["pages"][i] for i in pages[eid]]
        new["parents"] = [p for p in e.get("parents", []) if p.get("entry") not in gone]
        new = {k: v for k, v in new.items() if k in e or v}
        if new != e:
            out[path] = new
    live = {e["category"] for eid, e in entries.items() if eid not in gone}
    for path, c in book.items():
        cid = path[len("categories/"):-5]
        if not path.startswith("categories/"):
            continue
        if cid not in live or cut_chapters.get(cid):
            out[path] = dict(c, load_condition=GONE)
        elif pr.item_cut((c.get("icon") or {}).get("item")):
            first = min((e for eid, e in entries.items() if e["category"] == cid and eid not in gone),
                        key=lambda e: e.get("sort_number", 0))
            out[path] = dict(c, icon=first["icon"])
    return out, gone


def render(j):
    return json.dumps(j, indent=2, ensure_ascii=False) + "\n"


def existing(out):
    have = {}
    for p in glob.glob(os.path.join(out, "**/*.json"), recursive=True):
        with open(p, encoding="utf-8") as f:
            have[os.path.relpath(p, out)] = f.read()
    return have


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--jars", default=os.environ.get("PACK_JARS", os.path.join(PACK_RUN, "client/mods")))
    ap.add_argument("--check", action="store_true", help="exit 1 if the overrides differ from a fresh run")
    ap.add_argument("--out", default=OUT, help="where the book overrides go (default: the data pack)")
    ap.add_argument("--why", action="store_true", help="print every entry that goes and why")
    a = ap.parse_args(argv)
    book, lang, recipes = read_jar(jar_path(a.jars))
    out, gone = prune(book, Pruner(recipe_rules.load(), english(lang), with_pack_recipes(recipes)))
    want = {p: render(j) for p, j in out.items()}
    if a.why:
        for eid in sorted(gone):
            print(f"  {eid}: {gone[eid]}")
    n_entries = sum(1 for p in book if p.startswith("entries/"))
    print(f"vitae_guide: {len(gone)} of {n_entries} entries go, "
          f"{sum(1 for p, j in out.items() if p.startswith('categories/') and 'load_condition' in j)} categories go, "
          f"{sum(1 for p, j in out.items() if p.startswith('entries/') and 'load_condition' not in j)} entries trimmed")
    if a.check:
        stale = want != existing(a.out)
        print("vitae_guide: " + ("stale: re-run without --check" if stale else "up to date"))
        return 1 if stale else 0
    shutil.rmtree(a.out, ignore_errors=True)
    for p, text in want.items():
        os.makedirs(os.path.dirname(os.path.join(a.out, p)), exist_ok=True)
        with open(os.path.join(a.out, p), "w", encoding="utf-8") as f:
            f.write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
