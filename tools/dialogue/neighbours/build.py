#!/usr/bin/env python3
"""Emit vanilla lang files and native dialogue data. Run with --check to catch stale resources."""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

from personal import extend, read_stories
from fields import FIELDS, Exchange
from lessons import LESSONS
from roads import ROADS
from shops import SHOPS
from square import SQUARE
from ui import UI

ROOT = Path(__file__).resolve().parents[3]
RES = Path("mods/exile-legends/src/main/resources")
DATA = RES / "data/exile_legends"
DIALOGUE = DATA / "exile/dialogue/neighbours"
PHRASES = DATA / "legends/speech/work.json"
LANG = RES / "assets/exile_neighbours/lang/en_us.json"
TRADES = RES / "assets/exile_trades/lang/en_us.json"
PREFIX = "exile_legends.neighbours."
JOBS = {**FIELDS, **SHOPS, **SQUARE}


def require(ok: bool, message: str) -> None:
    if not ok:
        raise ValueError(message)


def pretty(data: object) -> str:
    return json.dumps(data, indent=2, ensure_ascii=False) + "\n"


def language(keys: dict[str, str]) -> str:
    return pretty({PREFIX + k: v for k, v in sorted(keys.items())})


def conversation(name: str, exchanges: tuple[Exchange, ...], openings: list[object]) -> tuple[dict, dict]:
    """Use the standard tree's one-level answer borrowing. A follow-up keeps the other topics in reach."""
    labels = {}
    choices = []
    nodes = {"start": {"line": openings, "answers": choices}}
    for i, (question, reply, more, detail) in enumerate(exchanges, 1):
        topic, follow = f"topic_{i}", f"more_{i}"
        for key, value in [(topic, reply), (follow, detail), ("ask_" + topic, question), ("ask_" + follow, more)]:
            labels[f"{name}.{key}"] = value
        choices.append({"label": ".ask_" + topic, "to": topic})
        nodes[topic] = {"line": "." + topic, "answers": [{"label": ".ask_" + follow, "to": follow}],
                        "answers_from": "start"}
        nodes[follow] = {"line": "." + follow, "answers_from": "start"}
    return {"start": "start", "keys": PREFIX + name + ".", "nodes": nodes}, labels


def scenes(root: Path) -> tuple[dict[Path, str], dict[str, str]]:
    ordinary = root / "mods/exile-commons/src/main/resources/data/exile_commons/exile/economy/defaults.json"
    roles = set(json.loads(ordinary.read_text())["professions"]) | {"lamplighter", "guard", "local"}
    require(len(JOBS) == len(FIELDS) + len(SHOPS) + len(SQUARE), "duplicate job")
    require(roles == JOBS.keys(), f"check conversations for {roles ^ JOBS.keys()}")
    files, trades, roads = {}, {}, {}
    stories = read_stories()
    require(stories.keys() == roles, "missing personal stories")
    for name, job in JOBS.items():
        require(len(job.exchanges) >= 3, f"{name} needs three conversations")
        tree, labels = conversation(name, job.exchanges, [
            {"line": ".friend", "if": ["seen:start", "friendly"]},
            {"line": ".again", "if": ["seen:start"]},
            ".first",
        ])
        extend(name, stories[name], tree, labels)
        files[DIALOGUE / (name + ".json")] = pretty(tree)
        trades.update(labels)
        for k in ("first", "again", "friend"):
            trades[f"{name}.{k}"] = getattr(job, k)
    files[TRADES] = language(trades)
    spine = json.loads((root / "tools/stages/spine.json").read_text())["acts"]
    for i, road in enumerate(ROADS):
        name = "road_" + str(i)
        namespace, tab = road.tab.split(":")
        book = json.loads((root / f"tools/advancements/tabs/{tab}.json").read_text())
        require(book["mod"] == namespace and book["act"] == i, road.tab)
        marks = [s["id"] for s in spine[str(i)]]
        require(set(marks) == road.hints.keys(), f"{tab} hints {set(marks) ^ road.hints.keys()}")
        openings = []
        for mark in marks:
            key = "route_" + mark
            require(book["nodes"][key]["required"], f"{tab}/{key}")
            openings.append({"line": "." + key, "unless": [f"earned:{road.tab}/{key}"]})
            roads[f"{name}.{key}"] = road.hints[mark]
        roads[f"{name}.complete"] = road.complete
        tree, labels = conversation(name, road.exchanges, [*openings, ".complete"])
        files[DIALOGUE / (name + ".json")] = pretty(tree)
        roads.update(labels)
    replies = [v for k, v in {**trades, **roads}.items() if ".ask_" not in k]
    require(len(replies) == len(set(replies)), "repeated scripted response")
    require(len(replies) >= 350, "missing scripts")
    return files, roads


def grammar(root: Path) -> dict[str, str]:
    """Use the same orders as the pack compiler. The game supplies its actual, persistent vocabulary."""
    compiler = root / "tools/conlang"
    sys.path.insert(0, str(compiler))
    from spec import Spec

    orders = {}
    for src in sorted((compiler / "tongues").glob("*.txt")):
        order = Spec.load(src).grammar["order"].replace("X", "")
        require(sorted(order) == list("OSV"), src.name)
        orders[src.stem] = order
    require(len(orders) >= 12, "missing grammars")
    return orders


def sentence(word: str, phrase: str, order: str) -> str:
    """Short, present-tense listening drills. Keep every noun identical to the term heard in town speech."""
    subject, verb, *obj = phrase.removesuffix(".").lower().split()
    require(obj[-1] == word and obj[:-1] in ([], ["a"], ["the"], ["an"]), phrase)
    require(len({subject, verb, word}) == 3 and re.fullmatch("[a-z]+", word) is not None, word)
    parts = {"S": subject, "V": verb, "O": word}
    return " ".join("~|" + parts[key] for key in order) + "."


def resources(root: Path) -> dict[Path, str]:
    files, roads = scenes(root)
    words = {row[0] for row in LESSONS.values()}
    require(len(words) == len(LESSONS) and JOBS.keys() <= LESSONS.keys(), "lesson keys or duplicate words")
    orders = grammar(root)
    ui = {**UI, **roads}
    rows = []
    for name, (word, phrase, use) in LESSONS.items():
        ui.update({f"word.{name}": word, f"phrase.{name}": phrase, f"use.{name}": use})
        lines = {tid: sentence(word, phrase, order) for tid, order in orders.items()}
        rows.append(f'  "{name}": ' + json.dumps({"word": word, "lines": lines}, ensure_ascii=False))
    files[LANG] = language(ui)
    files[PHRASES] = "{\n" + ",\n".join(rows) + "\n}\n"
    return files


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    expected = resources(ROOT)
    stale = []
    for path, body in expected.items():
        dest = ROOT / path
        if dest.is_file() and dest.read_text() == body:
            continue
        if args.check:
            stale.append(str(path))
        else:
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(body)
    if stale:
        print("Stale files", *stale, sep="\n", file=sys.stderr)
        return 1
    print(f"{len(JOBS)} roles, {sum(len(r.hints) for r in ROADS)} milestones, {len(LESSONS)} lessons,"
          f" {len(expected)} resources")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
