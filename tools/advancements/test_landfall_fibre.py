"""Landfall controls for the first binding. No world or installed pack required.

The survey counts blocks before the road goes in. Model individual independent,
harvestable plants, not double-height blocks, player behavior or seed frequency.
"""
import json
import math
import re
import unittest
from collections import defaultdict
from fractions import Fraction
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TINKERS = ROOT / "mods/exile-tinkers/src/main/resources/data"
DATA = TINKERS / "exile_tinkers"
CORE = ROOT / "mods/exile-core/src/main/resources"
FRONTIER = ROOT / "mods/exile-frontier/src/main"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def yields(entry):
    chance = Fraction(str(entry["entry"]["conditions"][0]["chance"]))
    functions = entry["functions"]
    counts = functions[0]["count"] if functions else {"min": 1, "max": 1}
    numbers = range(int(counts["min"]), int(counts["max"]) + 1)
    return {0: 1 - chance, **{n: chance / len(numbers) for n in numbers}}


HAND = read(DATA / "loot_modifiers/plant_fibre.json")
BLADE = read(DATA / "loot_modifiers/plant_fibre_cut.json")
TWIST = read(DATA / "recipe/act0/cordage.json")
NODES = read(ROOT / "tools/advancements/tabs/landfall.json")["nodes"]
NEED = NODES["twist"]["criteria"][0]["count"] * len(TWIST["ingredients"])
GROVE = FRONTIER / "java/com/cybersicilian/exile_frontier/foundry/WakeGrove.java"
LIMIT = int(re.search(r"MIN_GRASS = (\d+);", GROVE.read_text()).group(1))


def shortfall(plants, cut_when, starting_fibre=0):
    """Exact probability, with a choice conditioned on earlier harvests."""
    hand, cut = yields(HAND), yields(BLADE)
    masses = {starting_fibre: Fraction(1)}
    for index in range(plants):
        following = defaultdict(Fraction)
        for have, mass in masses.items():
            for count, chance in (cut if cut_when(index, have) else hand).items():
                following[have + count] += mass * chance
        masses = following
    assert sum(masses.values()) == 1
    return sum((mass for count, mass in masses.items() if count < NEED), Fraction(0))


class PlantRoute(unittest.TestCase):
    def test_materials_and_eligibility(self):
        self.assertEqual(TWIST["result"], {"id": "exile_tinkers:cordage", "count": 1})
        self.assertEqual(TWIST["ingredients"], [{"item": "exile_tinkers:plant_fibre"}] * 3)
        self.assertEqual(NEED, 6)
        self.assertTrue(NODES["route_cordage"]["required"])
        self.assertEqual(NODES["twist"]["criteria"][0]["match"], "#exile_core:cordage")
        self.assertIn("#c:strings", read(TINKERS / "exile_core/tags/item/cordage.json")["values"])
        self.assertEqual(HAND["conditions"][0], BLADE["conditions"][0])
        self.assertEqual(HAND["conditions"][1]["term"], BLADE["conditions"][1])
        self.assertEqual(HAND["conditions"][1]["condition"], "minecraft:inverted")
        self.assertEqual(BLADE["conditions"][1]["predicate"]["items"], "#exile_tinkers:fibre_cutters")
        self.assertIn("#exile_tinkers:bare_blades", read(DATA / "tags/item/fibre_cutters.json")["values"])
        self.assertIn("tconstruct:small_blade", read(DATA / "tags/item/bare_blades.json")["values"])
        self.assertEqual(BLADE["functions"][0]["count"]["type"], "minecraft:uniform")

    def test_cue_precedes_binding(self):
        hints = read(CORE / "data/exile_core/exile/hints/first_steps.json")
        pickup = hints["first_plant_fibre"]
        self.assertEqual(pickup["trigger"], "pickup")
        self.assertEqual(pickup["match"], "exile_tinkers:plant_fibre")
        self.assertTrue(pickup["tooltip"])
        text = read(CORE / "assets/exile_core/lang/en_us.json")[pickup["text"]].lower()
        for word in ("bare", "blade", "stump", "three", "two", "string"):
            self.assertIn(word, text)
        wake = read(FRONTIER / "resources/assets/exile_frontier/lang/en_us.json")
        self.assertIn("blade", wake["exile_frontier.hint.wake_tree"])

    def test_independent_minimum_survey(self):
        p = yields(HAND)[1]
        expected = sum(math.comb(LIMIT, n) * p**n * (1 - p)**(LIMIT - n) for n in range(NEED))
        observed = [shortfall(LIMIT, f) for f in (
            lambda i, have: False, lambda i, have: have >= 3,
            lambda i, have: i >= LIMIT // 2, lambda i, have: True)]
        self.assertEqual(observed[0], expected)
        self.assertTrue(all(a > b for a, b in zip(observed, observed[1:])))
        self.assertEqual(shortfall(0, lambda *_: True), 1)
        self.assertEqual(shortfall(0, lambda *_: True, NEED), 0)
        print(f"{LIMIT} plants, fewer than {NEED} fibre. Hand / switch at 3 / half / cut:",
              *(f"{float(x):.3%}" for x in observed))


if __name__ == "__main__":
    unittest.main()
