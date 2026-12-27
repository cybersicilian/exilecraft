"""Check new player lines, late replies and branching separately from menu navigation."""
import re
import unittest

from build import DIALOGUE, JOBS, TRADES
from test_neighbours import expand, load, say


class Stories(unittest.TestCase):
    def test_every_choice_and_callback(self):
        words = load(TRADES)
        spoken = []
        callbacks = set()
        for job in JOBS:
            tree = load(DIALOGUE / (job + ".json"))
            nodes = tree["nodes"]
            self.assertIn("personal", [a["to"] for a in nodes["start"]["answers"]])
            topics = nodes["personal"]["answers"]
            self.assertEqual(5, len(topics))
            for topic in topics:
                name = topic["to"]
                self.assertEqual(topic.get("if", []), ["confides"] if name.startswith("close_") else [])
                self.assertEqual(1, sum(t["to"].startswith("close_") for t in topics))
                spoken.append(words[expand(tree, topic["label"])])
                arms = nodes[name]["answers"]
                self.assertEqual({name + "_a", name + "_b"}, {a["to"] for a in arms})
                for arm in arms:
                    branch = arm["to"]
                    spoken.append(words[expand(tree, arm["label"])])
                    node = nodes[branch]
                    late = say(node, {"later"})
                    self.assertNotEqual(say(node, set()), late)
                    callbacks.add(words[expand(tree, late)])
                    ends = node["answers"]
                    self.assertEqual({branch + "_kind", branch + "_plain"}, {e["to"] for e in ends})
                    for end in ends:
                        self.assertEqual(end["if"], ["later"])
                        self.assertFalse(nodes[end["to"]].get("answers"))
                        spoken.append(words[expand(tree, end["label"])])
        self.assertEqual(310, len(callbacks))
        self.assertEqual(1085, len(spoken))
        self.assertEqual(len(spoken), len({re.sub("[^a-z]", "", s.lower()) for s in spoken}))
        self.assertFalse(set(spoken) & {v for k, v in words.items() if ".ask_topic_" in k or ".ask_more_" in k})
