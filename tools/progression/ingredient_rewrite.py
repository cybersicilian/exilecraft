#!/usr/bin/env python3
"""Exile Core's load-time ingredient rewrite, for the tooling (crafting/IngredientSwaps and IngredientRoles).

After recipes and tags load, Core walks every recipe's ingredient slots. A slot that asks only for a cut part (the swap
tables, data/*/exile/ingredient_swaps/*.json) takes its replacement; failing that, a slot an ingredient role stands for
(data/*/exile/ingredient_roles/*.json), in a recipe the role covers, takes the role's tag. One-ingredient recipes hand
Core a copy of their list: vanilla's stonecutting and cooking recipes are re-pointed on their field instead
(SingleItemRecipeAccess, AbstractCookingRecipeAccess), and other mods' copies take nothing (#1624). Rewriter.recipe() does the same to recipe JSON, so every tool
that reads world.load (or act_audit) sees the recipes the game plays, and check_roles.py reports what it did.

A slot is an ingredient object ({"item": ...} or {"tag": ...}, no custom "type") under an input key, or a list of them
standing as one ingredient (a shaped key's value, an "ingredient", an entry of an ingredient list); the entries of an
ingredient list (SLOT_LISTS) are slots of their own. Matching follows Core: a swap takes a slot whose items are all one
cut item; a role takes a slot that is exactly one of its stands_for tags, or whose items are all one stands_for item.
"""
import glob, json, os
from dataclasses import dataclass, field
import recipe_rules

# keys whose list holds several slots rather than one slot's alternatives (act_audit.SLOT_LISTS, plus the ritual and
# altar lists: Ars' pedestal items, Botania's catalysts, Hexalia's offerings, CelesTech's entradas)
SLOT_LISTS = {"ingredients", "inputs", "input_items", "items", "additions", "pedestalItems", "catalysts", "offerings",
              "entradas"}
# recipe types that hand out a copy of their one ingredient: Core re-points them on their field instead (#1624)
# (IngredientSwaps.put through SingleItemRecipeAccess and AbstractCookingRecipeAccess)
FIELD_SET_TYPES = {"minecraft:stonecutting", "minecraft:smelting", "minecraft:blasting", "minecraft:smoking",
                   "minecraft:campfire_cooking"}


def copies_ingredients(j):
    """True when Core's rewrite can't reach this recipe's slots: a recipe of another mod's type with one `ingredient`
    and no list or pattern (its getIngredients() is built fresh on every call, #1624). Vanilla's stonecutting and
    cooking recipes copy too, but Core sets their field (FIELD_SET_TYPES)."""
    if j.get("type") in FIELD_SET_TYPES:
        return False
    return "ingredient" in j and not any(k in j for k in ("ingredients", "key", "pattern"))


@dataclass(eq=False)
class Role:
    file: str                 # repository-relative path of the role file
    to: str                   # the role tag, without '#'
    items: frozenset          # stands_for items
    tags: frozenset           # stands_for tags, without '#'
    recipes: recipe_rules.IdPatterns
    except_: recipe_rules.IdPatterns
    patterns: tuple           # the recipes list as written

    def covers(self, rid):
        return self.recipes.matches(rid) and not self.except_.matches(rid)


@dataclass
class Entry:
    """One slot the rewrite matched: kind "swap" or "role", source the role file (or the swap's target), from and to
    labels ('#tag' or an item id), landed False when the recipe copies its ingredients (#1624)."""
    recipe: str
    kind: str
    source: str
    before: str
    after: str
    landed: bool
    also: tuple = field(default=())   # other roles that match the same slot (Core's order between them is undefined)


def _files(kind, roots):
    for base in roots:
        yield from sorted(glob.glob(os.path.join(base, "*", "exile", kind, "*.json")))


def load_roles(roots=None, registered=None):
    """Every role file under the data roots; stands_for items not registered are dropped, as Core drops them."""
    out = []
    for p in _files("ingredient_roles", roots or recipe_rules.data_roots()):
        j = json.load(open(p, encoding="utf-8"))
        sf = j["stands_for"]
        out.append(Role(os.path.relpath(p, recipe_rules.ROOT), j["role"].lstrip("#"),
                        frozenset(s for s in sf if not s.startswith("#") and (registered is None or s in registered)),
                        frozenset(s[1:] for s in sf if s.startswith("#")),
                        recipe_rules.IdPatterns(j["recipes"]), recipe_rules.IdPatterns(j.get("except", [])),
                        tuple(j["recipes"])))
    return out


def load_swaps(roots=None, registered=None):
    """cut item -> its replacement ('#tag' or an item id), over every swap table; unregistered cut items skipped."""
    out = {}
    for p in _files("ingredient_swaps", roots or recipe_rules.data_roots()):
        for k, v in json.load(open(p, encoding="utf-8")).get("swaps", {}).items():
            if registered is None or k in registered:
                out[k] = v
    return out


def _plain(o):
    return (isinstance(o, dict) and "type" not in o and
            (isinstance(o.get("item"), str)) != (isinstance(o.get("tag"), str)))


def _label(o):
    return o["item"] if isinstance(o.get("item"), str) else "#" + o["tag"].lstrip("#")


def converts(recipe, target):
    """Mirror IngredientSwaps.converts for a plain, one-for-one shapeless exchange."""
    if recipe.get("type") != "minecraft:crafting_shapeless" or target.startswith("#"):
        return False
    result = recipe.get("result")
    return (len(recipe.get("ingredients") or []) == 1 and isinstance(result, dict)
            and result.get("id") == target and result.get("count", 1) == 1 and not result.get("components"))


class Rewriter:
    """Re-points recipe JSON as Core does. items: registered item ids; resolve(tag) -> item ids for a bare tag id
    ('c:paper'); out_keys/in_keys: the recipe keys that hold results and inputs (world.OUT_KEYS, world.IN_KEYS)."""

    def __init__(self, items, resolve, out_keys, in_keys, roots=None):
        self.items, self.resolve = items, resolve
        self.out_keys, self.ctx_keys = set(out_keys), set(out_keys) | set(in_keys)
        self.swaps = load_swaps(roots, items)
        self.roles = load_roles(roots, items)

    def _members(self, values):
        out = set()
        for o in values:
            out |= {o["item"]} if isinstance(o.get("item"), str) else set(self.resolve(o["tag"].lstrip("#")))
        return out

    def _target(self, values, rid):
        """(kind, source, replacement label, other roles) for one slot, or None."""
        members = self._members(values)
        only = next(iter(members)) if len(members) == 1 else None
        if only in self.swaps:
            to = self.swaps[only]
            # an unregistered target leaves the slot alone, and no role is tried (Core: the cut wins the slot)
            return ("swap", to, to, ()) if to.startswith("#") or to in self.items else None
        tag = values[0]["tag"].lstrip("#") if len(values) == 1 and isinstance(values[0].get("tag"), str) else None
        hits = [r for r in self.roles if r.covers(rid) and ((tag is not None and tag in r.tags) or only in r.items)]
        if not hits:
            return None
        return "role", hits[0].file, "#" + hits[0].to, tuple(r.file for r in hits[1:])

    def _slot(self, node, values, rid, log, landed):
        t = self._target(values, rid)
        if t is None:
            return node
        kind, source, to, also = t
        log.append(Entry(rid, kind, source, "|".join(_label(v) for v in values), to, landed, also))
        if not landed:
            return node
        new = {k: v for k, v in (node.items() if isinstance(node, dict) else ()) if k not in ("item", "tag")}
        new.update({"tag": to[1:]} if to.startswith("#") else {"item": to})
        return new

    def _walk(self, o, key, rid, log, landed, one_slot):
        if isinstance(o, dict):
            if key in self.out_keys:
                return o
            if key is not None and _plain(o):
                return self._slot(o, [o], rid, log, landed)
            out, changed = {}, False
            for k, v in o.items():
                if k in ("neoforge:conditions", "conditions", "type"):
                    out[k] = v
                    continue
                nv = self._walk(v, k if k in self.ctx_keys else key, rid, log, landed, k not in SLOT_LISTS)
                changed |= nv is not v
                out[k] = nv
            return out if changed else o
        if isinstance(o, list):
            if key is not None and key not in self.out_keys and one_slot and o and all(_plain(x) for x in o):
                return self._slot(o, o, rid, log, landed)
            out = [self._walk(x, key, rid, log, landed, True) for x in o]
            return out if any(a is not b for a, b in zip(out, o)) else o
        return o

    def recipe(self, rid, j):
        """(recipe JSON as the game plays it, [Entry]); the same object when nothing changed."""
        if not isinstance(j, dict) or not (self.swaps or self.roles):
            return j, []
        log = []
        new = self._walk(j, None, rid, log, not copies_ingredients(j), True)
        if len(log) == 1 and log[0].kind == "swap" and converts(j, log[0].after):
            return j, []
        return new, log

    def all(self, recipes):
        """Rewrites a {id: recipe} dict in place; returns ({id: original JSON} for the rewritten ones, [Entry])."""
        original, log = {}, []
        for rid, j in recipes.items():
            new, entries = self.recipe(rid, j)
            log += entries
            if new is not j:
                original[rid] = j
                recipes[rid] = new
        return original, log
