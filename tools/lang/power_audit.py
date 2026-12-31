"""Check authored power guidance and, optionally, rendered player pages.

Run directly with an optional --site DIR, or use power_words.py --check-owned
for this check plus all source and overlay translations. Keys, item IDs,
resource locations and the destinations of links are data, not prose.
"""
from __future__ import annotations

import argparse
import csv
from html.parser import HTMLParser
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
SOURCES = (
    "docs/progression/matrix/*.json", "docs/progression/ladder/*.json", "docs/progression/map/map-data.json",
    "docs/progression/material-roles.md", "docs/progression/canvas/layout.json",
    "tools/advancements/tabs/*.json", "tools/advancements/journeys.json",
    "tools/diegetics/supplies.json", "tools/multiblocks/frame_sources.json",
    "tools/skills/ladder_perks.json", "tools/skills/perk_guides.json",
    "tools/skills/player_text.json", "tools/wiki/wiki.json", "tools/wiki/player/*.md",
    "tools/wiki/player/*.json", "tools/wiki/field/*.json", "tools/wiki/field/sections/*.json",
    "tools/wiki/field/media/*.svg", "mods/*/src/main/resources/assets/exile_*/installations.json",
    "mods/*/src/main/resources/assets/exile_*/exile_instruments/cabinet.json",
    "mods/*/src/main/resources/data/exile_*/exile/skills/**/*.json",
)
# The ranged weapon and its modifier still exist. Match the retired workshop
# part in context, without banning the unrelated, single-word weapon name.
STALE = re.compile(
    r"(?i)(?<!\w)(?:redstone|comparators?|pulse (?:extender|repeater|timer)s?|"
    r"sequenced pulse generators?|signal (?:comparators?|repeaters?|strengths?|signals?)|"
    r"cinnabar (?:wires?|wiring|signals?|power|pulses?|sensitivity|flux)|"
    r"point (?:the |a )?repeaters? (?:from|into)|"
    r"(?:place|lay|connect|insert|wire) (?:the |an? |some )?(?:(?:cinnabar )?dust (?:as|like) wire|repeaters?))\b")
DATA = re.compile(
    r"\$\([^)]*\)|\]\([^)\n]*\)|\[\[[^]|\n]+(?=\|)|"
    r"(?:[\w.-]+:|[\w.-]+/)[\w./-]+|[\w./-]+\.(?:png|svg|jpg|webp|json|md)\b", re.I)
MAYBE = re.compile("redstone|comparator|repeater|pulse|signal|cinnabar|dust", re.I)


def stale(text):
    """Return the first suspect phrase, ignoring markup and identifiers."""
    if not MAYBE.search(text) or re.fullmatch(r"(?:control|setting)\.[a-z0-9_.]+", text):
        return None
    clean = DATA.sub(" ", text)
    match = STALE.search(" ".join(re.sub(r"§[0-9a-fk-or]|[_*]", "", clean, flags=re.I).split()))
    return match and match[0]


def strings(value):
    if isinstance(value, str):
        yield value
    elif isinstance(value, list):
        for item in value:
            yield from strings(item)
    elif isinstance(value, dict):
        for key, item in value.items():
            if key not in {"id", "ref", "icon", "texture", "slug", "recipe", "url", "path", "href"}:
                yield from strings(item)


class Labels(HTMLParser):
    """Extract visible runs, including accessible labels and inline emphasis."""
    def __init__(self):
        super().__init__()
        self.labels, self.runs = [], []
        self.hidden = False

    def handle_starttag(self, tag, attrs):
        if tag in {"script", "style"}:
            self.hidden = True
        if self.hidden:
            return
        for key, value in attrs:
            if key in {"alt", "aria-label", "title", "placeholder"} and value:
                self.labels.append(value)
        if tag not in {"i", "em", "b", "strong", "span", "u", "a", "code"}:
            self.runs.append("\n")

    def handle_endtag(self, tag):
        if tag in {"script", "style"}:
            self.hidden = False
        if tag not in {"i", "em", "b", "strong", "span", "u", "a", "code"}:
            self.runs.append("\n")

    def handle_data(self, data):
        if not self.hidden:
            self.runs.append(data)


def labels(text):
    parser = Labels()
    parser.feed(text)
    parser.close()
    yield from parser.labels
    yield from "".join(parser.runs).splitlines()


def check(path, base):
    raw = path.read_text(encoding="utf-8-sig")
    if path.suffix == ".json":
        candidates = strings(json.loads(raw))
    elif path.suffix in {".html", ".svg"}:
        candidates = labels(raw)
    else:
        candidates = raw.splitlines()
    # Historical play records preserve the observation. Check its labels as
    # sitegen.player_page presents them, and keep authored instructions strict.
    if path.relative_to(base).as_posix() == "tools/wiki/field/observed.json":
        from power_terms import display
        candidates = map(display, candidates)
    for line in candidates:
        if stale(line):
            yield f"{path.relative_to(base)}: {line.strip()[:180]}"


def issues(root):
    root = Path(root)
    # The ledger also records cut parts and their history. Active names and
    # requirements feed both the wiki and the progression map.
    for path in sorted(root.glob("docs/progression/ledger/*.csv")):
        with path.open(encoding="utf-8-sig", newline="") as handle:
            for row in csv.DictReader(handle):
                if row.get("change") in {"cut", "hide", "merge"} or row.get("act") == "-":
                    continue
                for field in ("name", "gate"):
                    value = row.get(field) or ""
                    if stale(value):
                        yield f"{path.relative_to(root)}: {row.get('item')} {field}: {value[:180]}"
    for pattern in SOURCES:
        for path in sorted(root.glob(pattern)):
            yield from check(path, root)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--site", type=Path, help="also scan generated player HTML and search results")
    args = parser.parse_args()
    bad = list(issues(ROOT))
    if args.site:
        pages = list(args.site.rglob("*.html"))
        if not pages:
            parser.error(f"No HTML under {args.site}")
        for path in pages + list(args.site.glob("search*.json")):
            bad.extend(check(path, args.site))
        print(f"Read {len(pages)} HTML pages.")
    for line in bad:
        print(line)
    print(f"{len(bad)} suspect power labels.")
    return int(bool(bad))


if __name__ == "__main__":
    raise SystemExit(main())
