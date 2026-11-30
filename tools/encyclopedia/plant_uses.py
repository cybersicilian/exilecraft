"""What each item goes into, sorted into the three crafts a plant feeds: the kitchen, the drinks and alchemy.

    from plant_uses import Uses
    u = Uses(index_dir)            # the pack's recipes, with the exile-progression datapack laid over them
    u.of("minecraft:wheat")        # {"cooking": {...}, "brewing": {...}, "alchemy": {...}}

Recipes come from a content index (tools/progression/index_jars.py) and are overlaid by
datapacks/exile-progression (a file there replaces the jar's recipe of the same id; a
`neoforge:false` condition removes it). Exile Core's own kitchen recipes and Alchemy roster
are read too. An ingredient given as a tag matches every item in the tag. Nothing here knows
about plants; any item works.
"""
from __future__ import annotations

import glob
import json
import re
from collections import defaultdict
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/progression"))
import recipe_rules  # noqa: E402  (removals Exile Core applies from rule files)
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
OVERLAY = ROOT / "datapacks/exile-progression/data"
CRAFTS = ("cooking", "brewing", "alchemy")
# A tag wider than this ("any flower", "any planks") says nothing about one plant, so it is not followed.
BROAD = 16

# An output is a drink if its name ends in a drink word, or its recipe sits in a drinks tab.
DRINK = re.compile(r"(^|_)(ale|beer|mead|wine|cider|sake|tea|coffee|juice|cocoa|liqueur|spirits?|vodka|rum|whiske?y|kombucha|lemonade|milkshake|smoothie|latte|espresso|brew|ethanol|vinegar)$")
BREW_TYPES = re.compile(r"ferment|distill|keg|brewing")
ALCHEMY_TYPES = re.compile(r"alchemist_cauldron|potion|alchemy")
# Processing that turns a harvest into a kitchen intermediate (flour, pulp, oil); its uses count as the harvest's.
PREP_TYPES = re.compile(r"milling|crushing|juic|pressing|cutting|grinding|mortar")
PREP_FORMS = re.compile(r"flour|dough|pulp|paste|oil|juice|slice|crushed|ground|meal|sugar|starch|mash|milk|syrup|leaf|leaves|kernel|grain|seed_oil|cracked|cut_|chopped|sliced")


def craft_of(ty: str, r: dict, out: str, foods: set[str]) -> str | None:
    """Which craft making `out` by a recipe `r` of type `ty` belongs to ("cooking", "brewing", "alchemy"), or None."""
    if ALCHEMY_TYPES.search(ty):
        return "alchemy"
    if DRINK.search(out.split(":")[-1].split("/")[-1]) or r.get("recipe_book_tab") == "drinks":
        return "brewing"
    if BREW_TYPES.search(ty) and out not in foods:
        return "brewing"
    if out in foods or r.get("category") == "food":
        return "cooking"
    return None


def _disabled(r: dict) -> bool:
    return any(c.get("type") == "neoforge:false" for c in r.get("neoforge:conditions", []) if isinstance(c, dict))


def _ids(o, out: set[str], key: str) -> None:
    """Every `item`/`tag` (key='in') or `id` (key='out') named anywhere under o."""
    if isinstance(o, dict):
        if key == "in":
            for k in ("item", "tag"):
                if isinstance(o.get(k), str):
                    out.add(("#" if k == "tag" else "") + o[k])
        elif isinstance(o.get("id"), str):
            out.add(o["id"])
        for v in o.values():
            _ids(v, out, key)
    elif isinstance(o, list):
        for v in o:
            _ids(v, out, key)


def _io(r: dict) -> tuple[set[str], set[str]]:
    ins: set[str] = set()
    outs: set[str] = set()
    for k in ("ingredients", "ingredient", "key", "input", "inputs", "base_fluid", "base", "addition", "template"):
        if k in r:
            _ids(r[k], ins, "in")
    for k in ("result", "results", "output", "outputs"):
        if k in r:
            if isinstance(r[k], str):
                outs.add(r[k])
            else:
                _ids(r[k], outs, "out")
    if "base_fluid" in r:
        _ids(r["base_fluid"], ins, "out")
    return ins, outs


class Uses:
    def __init__(self, index: str | None, foods: set[str] | None = None, gone: set[str] | None = None):
        self.tags: dict[str, set[str]] = defaultdict(set)
        recipes: dict[str, dict] = {}
        for f in sorted(glob.glob(f"{index}/*.json")) if index else []:
            d = json.load(open(f, encoding="utf-8"))
            for t, members in (d.get("tags") or {}).items():
                ns, _, path = t.partition(":")
                if path.startswith("item/"):
                    self.tags[f"{ns}:{path[5:]}"].update(m for m in members if isinstance(m, str))
            for rid, r in (d.get("recipes") or {}).items():
                if isinstance(r, dict):
                    recipes[rid] = r
        for f in OVERLAY.glob("*/recipe/**/*.json"):
            ns = f.relative_to(OVERLAY).parts[0]
            rid = f"{ns}:{'/'.join(f.relative_to(OVERLAY / ns / 'recipe').with_suffix('').parts)}"
            try:
                recipes[rid] = json.load(open(f, encoding="utf-8"))
            except json.JSONDecodeError:
                continue
        recipe_rules.load().drop(recipes)
        self.foods = foods or set()
        gone = gone or set()
        self.made: dict[str, dict[str, set[str]]] = defaultdict(lambda: {c: set() for c in CRAFTS})
        self.prep: dict[str, set[str]] = defaultdict(set)
        for rid, r in recipes.items():
            if _disabled(r):
                continue
            ins, outs = _io(r)
            outs = {o for o in outs if o not in gone}
            if PREP_TYPES.search(str(r.get("type", ""))):
                for i in self._expand(ins):
                    self.prep[i].update(o for o in outs if o in self.foods or PREP_FORMS.search(o.split(":")[-1]))
            for o in outs:
                craft = craft_of(str(r.get("type", "")), r, o, self.foods)
                if craft:
                    for i in self._expand(ins):
                        self.made[i][craft].add(o)
        for out, rec in json.load(open(CORE / "kitchen_recipes/vanilla.json", encoding="utf-8")).items():
            if out.startswith("_") or out in gone:
                continue
            craft = "brewing" if DRINK.search(out.split(":")[-1]) else "cooking"
            for ing in rec.get("ingredients", []):
                for i in self._expand({("#" + ing["tag"]) if "tag" in ing else ing.get("item", "")}):
                    self.made[i][craft].add(out)
        roster = json.load(open(CORE / "alchemy_ingredients/roster.json", encoding="utf-8"))
        for name, ing in roster["ingredients"].items():
            for i in self._expand(set(ing["items"])):
                self.made[i]["alchemy"].add(name.replace("_", " "))

    def _expand(self, ins: set[str], depth: int = 0) -> set[str]:
        out: set[str] = set()
        for i in ins:
            if not i.startswith("#"):
                out.add(i)
            elif depth < 4 and len(self.tags.get(i[1:], ())) <= BROAD:
                out |= self._expand(self.tags.get(i[1:], set()), depth + 1)
        return out

    def of(self, item: str) -> dict[str, set[str]]:
        """The crafts `item` feeds, directly or through one prepared form (wheat -> flour -> bread)."""
        got = {c: set(self.made[item][c]) if item in self.made else set() for c in CRAFTS}
        for mid in self.prep.get(item, ()):
            for c in CRAFTS:
                got[c] |= self.made[mid][c] if mid in self.made else set()
        return got
