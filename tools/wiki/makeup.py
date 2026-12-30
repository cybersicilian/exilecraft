"""Makeup: which elements every item is made of (design doc, Chemistry and alchemy: every item has a makeup).

Independent of the wiki. Give it the item ids to solve, recipes in the wiki's normalised shape (each slot
{'o': [ids], 'tag': ..., 'fl': fluid, 'n': count}), a function from an id to its tags, and the rules
(makeup.json's shape). An id's makeup is an ordered list of element symbols, the main one first. Solving runs
in passes until nothing changes:

1. Seeds: rules whose word pattern matches the id's path (or its display name) give a raw material its elements.
   Strong seeds win over recipes: an iron ingot is iron, whatever it was smelted from.
2. Recipes: an unseeded item gets the elements of its main recipe's inputs, in order of how much of each goes
   in. The main recipe is the one its own mod defines, then a crafting-grid one, then the one with fewest
   inputs; when its inputs are not known yet (an ingot made back from its block, a part from its cable form), the
   next recipe in that order is used, so storage cycles don't leave both sides unsolved (#1099). Only a recipe's
   first output is made by it (the rest are byproducts). Recipes whose type breaks things down (crushing,
   recycling) are not used this way.
3. Breakdown: an item with no makeup yet gets the elements of what breaking it down returns, or else of what was
   broken down to give it (crushed ilmenite dust is ilmenite, #1099).
4. Tags: an item still without one is matched against its tags' names (c:ingots/iron reads as "ingots iron").
5. Shape seeds: weak rules (a door is wood, a gear is iron) fill what is left.
"""
from __future__ import annotations

import re
from typing import Callable, Iterable, TypedDict


class Slot(TypedDict, total=False):
    o: list[str]   # item ids that fit the slot
    tag: str       # the tag the slot names
    fl: str        # a fluid id
    n: int         # how many


Recipe = TypedDict("Recipe", {"id": str, "ty": str, "in": list[Slot], "out": list[Slot]}, total=False)


class Rule(TypedDict, total=False):
    re: str        # word pattern; matched against the path with '_', '/' and '-' read as spaces
    el: str        # element symbols, space-separated, main first
    weak: bool     # a shape, not a material: used only when nothing better is known


class RuleSet(TypedDict, total=False):
    rules: list[Rule]
    fixed: dict[str, str]       # id -> symbols, for what no rule says well
    breakdown: str              # recipe types (regex) that break things down rather than make them
    skip_tags: str              # tag names (regex) too generic to read as materials


def words(rid: str) -> str:
    """'minecraft:deepslate_iron_ore' -> 'deepslate iron ore': the text rules match against."""
    return re.sub(r"[_/\-.]+", " ", rid.split(":", 1)[-1]).strip().lower()


def merge(*lists: Iterable[str]) -> list[str]:
    return list(dict.fromkeys(e for lst in lists for e in lst))


def merge_compounds(base: dict[str, str], compounds: dict[str, str],
                    rows: dict[str, dict[str, int]]) -> dict[str, list[str]]:
    """Match Makeup.of: keep base order, then add the largest parts first. Ties keep file order."""
    out = {item: symbols.split() for item, symbols in base.items() if symbols}
    for item, row in rows.items():
        parts = sorted(row.items(), key=lambda pair: -pair[1])
        additions = (compounds[key].split() for key, n in parts if n > 0 and key in compounds)
        elements = merge(out.get(item, []), *additions)
        if elements:
            out[item] = elements
    return out


class Solver:
    def __init__(self, rules: RuleSet):
        self.rules = [(re.compile(r"\b(?:" + r["re"] + ")"), r["el"].split(), bool(r.get("weak"))) for r in rules.get("rules", [])]
        self.fixed = {k: merge(v.split()) for k, v in rules.get("fixed", {}).items()}  # each element once (#1070)
        self.breakdown = re.compile(rules.get("breakdown", r"(?!)"))
        self.skip_tags = re.compile(rules.get("skip_tags", r"(?!)"))

    def seed(self, text: str, weak: bool) -> list[str]:
        return merge(*(el for rx, el, w in self.rules if w == weak and rx.search(text)))

    def solve(self, ids: Iterable[str], recipes: list[Recipe], tags_of: Callable[[str], Iterable[str]],
              names: dict[str, str] | None = None) -> dict[str, list[str]]:
        names = names or {}
        want = set(ids)
        make: dict[str, list[tuple[tuple, list[Slot]]]] = {}  # id -> (rank, inputs) of each recipe, best first
        broken: dict[str, list[Slot]] = {}  # id -> outputs of breaking it down
        broken_from: dict[str, list[Slot]] = {}  # id -> inputs of a breakdown that gives it first
        for r in recipes:
            ins, outs = r.get("in", []), r.get("out", [])
            want.update(o for sl in ins + outs for o in sl.get("o", [])[:1])
            if self.breakdown.search(r.get("ty", "")):
                for s in ins:
                    for o in s.get("o", [])[:1]:
                        broken.setdefault(o, outs)
                for o in (outs[0].get("o", [])[:1] if outs else []):
                    broken_from.setdefault(o, ins)
                continue
            for o in (outs[0].get("o", [])[:1] if outs else []):
                ty = r.get("ty", "")
                key = (r.get("id", "").split(":")[0] != o.split(":")[0], 0 if ty == "minecraft:crafting_shaped" else 1 if ty.startswith("minecraft:") else 2,
                       len(ins), sum(float(x.get("n", 1)) for x in ins))
                make.setdefault(o, []).append((key, ins))
        for cands in make.values():
            cands.sort(key=lambda c: c[0])
        want |= set(make)
        out: dict[str, list[str]] = {}
        for i in want:
            el = self.fixed.get(i) or self.seed(words(i), False) or self.seed(words(names.get(i, "")), False)
            if el:
                out[i] = el

        def of(s: Slot) -> list[str]:
            if s.get("fl"):
                return out.get(s["fl"], [])
            return next((out[o] for o in s.get("o", []) if out.get(o)), [])

        guess: dict[str, list[str]] = {}

        def fallback(i: str) -> list[str]:  # passes 4-5; they don't depend on other makeups, so each id is read once
            if i not in guess:
                guess[i] = (merge(*(self.seed(words(t), False) for t in tags_of(i) if not self.skip_tags.search(t)))
                            or self.seed(words(i), True) or self.seed(words(names.get(i, "")), True))
            return guess[i]

        from_recipe: set[str] = set()  # recipe-made makeups are redone as their inputs fill in; seeds are not
        for _ in range(40):  # passes 2-5 until nothing changes
            changed = False
            for i, cands in make.items():
                if i in out and i not in from_recipe:
                    continue
                el = next((e for _, ins in cands if (e := merge(*(of(s) for s in sorted(ins, key=lambda s: -float(s.get("n", 1))))))), [])
                if el and el != out.get(i):
                    out[i] = el
                    from_recipe.add(i)
                    changed = True
            for i in want - set(out):
                el = (merge(*(of(s) for s in broken.get(i, []))) or merge(*(of(s) for s in broken_from.get(i, [])))
                      or fallback(i))
                if el:
                    out[i] = el
                    changed = True
            if not changed:
                break
        result = {i: out[i] for i in want if out.get(i)}
        twice = [i for i, el in result.items() if len(el) != len(set(el))]
        assert not twice, f"makeups list an element twice: {twice[:5]}"
        return result


if __name__ == "__main__":  # self-check on a tiny world
    s = Solver({"rules": [{"re": r"iron", "el": "Fe"}, {"re": r"coal", "el": "C"}, {"re": r"stick|plank", "el": "C H O"},
                          {"re": r"stone", "el": "Si O"}, {"re": r"door", "el": "C H O", "weak": True}],
                "fixed": {"minecraft:piston": "C H O Si O Fe"}, "breakdown": "crushing"})
    rec: list[Recipe] = [
        {"ty": "minecraft:crafting_shaped", "in": [{"o": ["minecraft:iron_ingot"], "n": 3}, {"o": ["minecraft:stick"], "n": 2}], "out": [{"o": ["minecraft:iron_pickaxe"]}]},
        {"ty": "minecraft:crafting_shaped", "in": [{"o": ["x:steel"], "n": 1}], "out": [{"o": ["x:steel_rod"]}]},
        {"ty": "minecraft:blasting", "in": [{"o": ["minecraft:iron_ingot"]}, {"o": ["minecraft:coal"]}], "out": [{"o": ["x:steel"]}]},
        {"ty": "create:crushing", "in": [{"o": ["x:widget"]}], "out": [{"o": ["minecraft:iron_nugget"]}]},
    ]
    m = s.solve(["minecraft:redstone_torch", "x:widget", "x:oak_door", "minecraft:redstone"], rec, lambda i: [])
    assert m["minecraft:iron_pickaxe"] == ["Fe"], m  # seeded by its name: iron
    assert m["x:steel_rod"] == ["Fe", "C"], m        # through two recipes
    assert m["x:widget"] == ["Fe"], m                # from what crushing it returns
    assert m["x:oak_door"] == ["C", "H", "O"], m     # a shape seed
    assert "minecraft:redstone" not in m, m          # 'stone' must not match inside 'redstone'
    cyc: list[Recipe] = [  # an ingot made back from its block, the block from ingots, the ingot first by infusion (#1099)
        {"id": "x:a", "ty": "minecraft:crafting_shapeless", "in": [{"o": ["x:gild_block"]}], "out": [{"o": ["x:gild_ingot"], "n": 9}]},
        {"id": "x:b", "ty": "minecraft:crafting_shaped", "in": [{"o": ["x:gild_ingot"], "n": 9}], "out": [{"o": ["x:gild_block"]}]},
        {"id": "x:c", "ty": "x:infusion", "in": [{"o": ["minecraft:iron_ingot"]}], "out": [{"o": ["x:gild_ingot"]}]},
    ]
    m = s.solve(["x:gild_ingot", "x:gild_block"], cyc, lambda i: [])
    assert m["x:gild_ingot"] == ["Fe"] and m["x:gild_block"] == ["Fe"], m
    m = s.solve(["x:iron_dust"], [{"ty": "create:crushing", "in": [{"o": ["x:iron_ore"]}], "out": [{"o": ["x:grit"]}]}], lambda i: [])
    assert m["x:grit"] == ["Fe"], m  # what crushing iron ore gives is iron
    m = s.solve(["minecraft:piston"], rec, lambda i: [])
    assert m["minecraft:piston"] == ["C", "H", "O", "Si", "Fe"], m  # a fixed makeup lists each element once (#1070)
    print("ok:", len(m), "makeups")
