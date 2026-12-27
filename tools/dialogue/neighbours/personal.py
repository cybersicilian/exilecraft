"""Short personal branches for the native neighbour dialogue trees. IDs persist in world saves."""
from pathlib import Path
import re

PREFIX = "exile_legends.neighbours."


def read_stories(path: Path = Path(__file__).with_suffix(".txt")) -> dict:
    roles = {}
    for block in path.read_text().strip().split("#")[1:]:
        header, *stories = block.strip().split("\n\n")
        role, greeting = header.strip().split("|")
        if role in roles or len(stories) != 5:
            raise ValueError(f"expected one set of five stories for {role}")
        roles[role] = greeting, stories
    return roles


def extend(role: str, source: tuple, tree: dict, labels: dict) -> None:
    greeting, stories = source
    nodes = tree["nodes"]
    nodes["start"]["answers"].append({"label": PREFIX + "personal.ask", "to": "personal"})
    nodes["personal"] = {"line": ".personal", "answers": []}
    labels[role + ".personal"] = greeting

    def link(parent: str, node: str, question: str, answer: str, **gate):
        if node in nodes or not question or not answer or len(question) > 48 or len(answer) > 154:
            raise ValueError(f"bad exchange {role} {node}")
        labels[f"{role}.ask_{node}"] = question
        labels[f"{role}.{node}"] = answer
        nodes[parent].setdefault("answers", []).append({"label": ".ask_" + node, "to": node, **gate})
        nodes[node] = {"line": "." + node}

    for story in stories:
        title, *rows = story.splitlines()
        name, question, reply = title.split("|")
        private = name.startswith("*")
        name = name.removeprefix("*")
        if not re.fullmatch("[a-z]+", name) or len(rows) != 6:
            raise ValueError(f"bad story {title}")
        root = ("close_" if private else "story_") + name
        link("personal", root, question, reply, **({"if": ["confides"]} if private else {}))
        for i, arm in [(0, "a"), (3, "b")]:
            choice, first, later = rows[i].strip().split("|")
            path = root + "_" + arm
            link(root, path, choice, first)
            labels[f"{role}.{path}_later"] = later
            nodes[path]["line"] = [{"line": "." + path + "_later", "if": ["later"]}, "." + path]
            for row in rows[i+1:i+3]:
                option, response = row.strip().split("|")
                suffix = "_kind" if option.startswith("+") else "_plain"
                link(path, path + suffix, option.removeprefix("+"), response, **{"if": ["later"]})
