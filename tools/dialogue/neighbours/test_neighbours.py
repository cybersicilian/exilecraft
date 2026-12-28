"""Fast resource checks. The Legends game tests exercise the real talk box and stock transfer."""
from __future__ import annotations

import json
import re
import unittest
from collections import deque
from pathlib import Path

import build
from build import DIALOGUE, JOBS, LANG, LESSONS, PHRASES, PREFIX, ROADS, TRADES

ROOT = Path(__file__).resolve().parents[3]
FRONTIER = Path("mods/exile-frontier/src/main/resources")
KEEPER = FRONTIER / "data/exile_frontier/exile/dialogue/caretaker.json"
HALL_LANG = FRONTIER / "assets/exile_landfall/lang/en_us.json"
HALL = "exile_frontier.caretaker.talk.first_steps."


def load(path: Path) -> dict:
    return json.loads((ROOT / path).read_text())


def expand(tree: dict, short: str) -> str:
    return tree["keys"] + short[1:] if short.startswith(".") else short


def lines(node: dict) -> list[dict]:
    items = node["line"] if isinstance(node["line"], list) else [node["line"]]
    return [{"line": item} if isinstance(item, str) else item for item in items]


def say(node: dict, facts: set[str]) -> str:
    return next(item["line"] for item in lines(node)
                if facts.issuperset(item.get("if", [])) and facts.isdisjoint(item.get("unless", [])))


class Conversations(unittest.TestCase):
    def test_packaged_resources(self):
        for path, expected in build.resources(ROOT).items():
            self.assertEqual(expected, (ROOT / path).read_text(), path)
        for path in [TRADES, LANG, HALL_LANG]:
            self.assertTrue(all(isinstance(v, str) and v.strip() for v in load(path).values()))
        self.assertTrue(load(TRADES).keys().isdisjoint(load(LANG)))

    def test_dialogue_paths(self):
        lang = {**load(TRADES), **load(LANG), **load(HALL_LANG)}
        found = set()
        replies = []
        for path in [KEEPER, *sorted((ROOT / DIALOGUE).glob("*.json"))]:
            tree = load(path)
            todo = deque([tree["start"]])
            visited = set()
            while todo:
                name = todo.popleft()
                if name in visited:
                    continue
                visited.add(name)
                node = tree["nodes"][name]
                own = node.get("answers", [])
                borrowed = tree["nodes"].get(node.get("answers_from"), {}).get("answers", [])
                offers = own + [a for a in borrowed if a["to"] != name and a not in own]
                # Room for the work, shop and back buttons added to scripted scenes.
                self.assertLessEqual(len(offers), 15, name)
                for offer in offers:
                    label = expand(tree, offer["label"])
                    if path != KEEPER or label.startswith(HALL):
                        self.assertIn(label, lang)
                        found.add(label)
                    todo.append(offer["to"])
                for line in lines(node):
                    key = expand(tree, line["line"])
                    if path == KEEPER and not key.startswith(HALL):
                        continue
                    self.assertIn(key, lang)
                    self.assertEqual(len(line.get("args", [])), lang[key].count("%s"), key)
                    if path != KEEPER:
                        self.assertFalse(node.get("do") or line.get("args"), name)
                    self.assertLessEqual(len(lang[key]), 154, key)
                    found.add(key)
                    replies.append(lang[key])
            self.assertEqual(visited, set(tree["nodes"]))
        self.assertEqual(len(replies), len(set(replies)))
        self.assertGreaterEqual(len(replies), 450)
        self.assertFalse((load(TRADES).keys() | load(HALL_LANG).keys()) - found)
        self.assertFalse({k for k in load(LANG) if k.startswith(PREFIX + "road_")} - found)

    def test_greetings(self):
        for name in JOBS:
            start = load(DIALOGUE / (name + ".json"))["nodes"]["start"]
            self.assertEqual(say(start, set()), ".first")
            self.assertEqual(say(start, {"friendly"}), ".first")
            self.assertEqual(say(start, {"seen:start"}), ".again")
            self.assertEqual(say(start, {"seen:start", "friendly"}), ".friend")

    def test_every_missing_mark_including_out_of_order(self):
        spine = load(Path("tools/stages/spine.json"))["acts"]
        self.assertEqual([len(spine[str(i)]) for i in range(4)], [25, 24, 26, 24])
        for i, road in enumerate(ROADS):
            start = load(DIALOGUE / f"road_{i}.json")["nodes"]["start"]
            marks = [s["id"] for s in spine[str(i)]]
            gates = [f"earned:{road.tab}/route_{mark}" for mark in marks]
            for j, gate in enumerate(gates):
                for earned in (set(gates[:j]), set(gates) - {gate}):
                    self.assertEqual(say(start, earned), ".route_" + marks[j])
                    if i == 0:
                        hall = load(KEEPER)["nodes"]["first_steps"]
                        self.assertEqual(say(hall, earned), ".first_steps." + marks[j])
            self.assertEqual(say(start, set(gates)), ".complete")

    def test_private_home(self):
        hall = load(KEEPER)["nodes"]["birthplace"]
        self.assertEqual(say(hall, set()), ".first_steps.birthplace.new")
        self.assertEqual(say(hall, {"home"}), ".first_steps.birthplace.away")
        self.assertEqual(say(hall, {"local_home", "home"}), ".first_steps.birthplace.local")

    def test_each_lesson_preserves_the_traded_word(self):
        orders = build.grammar(ROOT)
        self.assertEqual(len(set(orders.values())), 6)
        terms = set()
        book = load(PHRASES)
        self.assertEqual(LESSONS.keys(), book.keys())
        for name, (word, phrase, _) in LESSONS.items():
            terms.add(word)
            self.assertEqual(orders.keys(), book[name]["lines"].keys())
            self.assertEqual(word, book[name]["word"])
            for tid, text in book[name]["lines"].items():
                tokens = re.findall(r"~\|([a-z]+)", text)
                self.assertEqual(len(tokens), 3)
                self.assertEqual(tokens[orders[tid].index("O")], word)
                self.assertEqual(tokens[orders[tid].index("S")], phrase.split()[0].lower())
                self.assertEqual(tokens[orders[tid].index("V")], phrase.split()[1])
        self.assertEqual(len(terms), len(book))


if __name__ == "__main__":
    unittest.main()
