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
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "pack-audit"))
from action_bar import sources  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]

SOURCES = (
    "docs/progression/matrix/*.json", "docs/progression/ladder/*.json", "docs/progression/map/map-data.json",
    "docs/progression/material-roles.md", "docs/progression/canvas/layout.json",
    "docs/progression/canvas/items.json", "docs/progression/canvas/README.md",
    "docs/progression/matrix/*.md", "docs/progression/ladder/*.md",
    "tools/advancements/tabs/**/*.json", "tools/advancements/journeys.json",
    "tools/diegetics/supplies.json", "tools/multiblocks/frame_sources.json",
    "tools/skills/ladder_perks.json", "tools/skills/perk_guides.json",
    "tools/skills/player_text.json", "tools/wiki/wiki.json", "tools/wiki/player/**/*.md",
    "tools/wiki/player/**/*.json", "tools/wiki/field/*.json", "tools/wiki/field/sections/**/*.json",
    "tools/wiki/field/media/*.svg", "mods/*/src/main/resources/assets/exile_*/installations.json",
    "mods/*/src/main/resources/assets/exile_*/exile_instruments/**/*.json",
    "mods/*/src/main/resources/data/exile_*/exile/skills/**/*.json",
)
# Match removed devices in workshop context. Keep the ranged weapon, people
# observing events, and Create's Smart Observer and Train Observer.
STALE = re.compile(
    r"(?i)(?<!\w)(?:redstone|comparators?|pulse (?:extender|repeater|timer)s?|"
    r"sequenced pulse generators?|signal (?:comparators?|repeaters?|strengths?|signals?)|"
    r"cinnabar (?:wires?|wiring|signals?|power|pulses?|sensitivity|flux)|"
    r"point (?:the |a )?repeaters? (?:from|into)|(?:vanilla|ordinary) (?:horizontal )?observers?|^observers?$|"
    r"(?:craft|point|fit|install|add) (?:the |an? |some )?observers?|"
    r"(?:place|lay|connect|insert|wire) (?:the |an? |some )?(?:(?:cinnabar )?dust (?:as|like) wire|repeaters?|observers?))\b")
DATA = re.compile(
    r"\$\([^)]*\)|\]\([^)\n]*\)|\[\[[^]|\n]+(?=\|)|"
    r"(?:[\w.-]+:|[\w.-]+/)[\w./-]+|[\w./-]+\.(?:png|svg|jpg|webp|json|md)\b", re.I)
MAYBE = re.compile("redstone|comparator|repeater|observer|pulse|signal|cinnabar|dust", re.I)
FORMAT = re.compile(r"§[0-9a-fk-or]|[_*]", re.I)
JAVA = re.compile(
    r'//[^\n]*|/\*[\s\S]*?\*/|"(?:[^"\\]|\\.)*"|'
    r'(?:\bComponent\s*\.\s*(?:literal\s*\(|translatableWithFallback\s*\(\s*"[^"]*"\s*,)'
    r'|\.\s*draw(?:Centered)?String\s*\([^,\n]+,)\s*"(?P<label>(?:[^"\\]|\\.)*)"')


def stale(text):
    """Return the first suspect phrase, ignoring markup and identifiers."""
    if not MAYBE.search(text) and not (("§" in text or "*" in text) and MAYBE.search(FORMAT.sub("", text))):
        return None
    if re.fullmatch(r"(?:control|setting)\.[a-z0-9_.]+", text):
        return None
    clean = DATA.sub(" ", text)
    match = STALE.search(" ".join(FORMAT.sub("", clean).split()))
    return match and match[0]


def java_issues(root):
    """Check display literals, leaving translation keys, game IDs and comments alone."""
    for path in sources(root):
        raw = (root / path).read_bytes()
        if not any(token in raw for token in (b"literal", b"translatableWithFallback", b"drawString", b"drawCenteredString")):
            continue
        code = raw.decode("utf-8")
        for match in JAVA.finditer(code):
            label = match["label"]
            if label and stale(label):
                number = code.count("\n", 0, match.start()) + 1
                yield f"{path}:{number}: {label}"


def strings(value, *, assembly=False):
    if isinstance(value, str):
        yield value
    elif isinstance(value, list):
        for item in value:
            yield from strings(item, assembly=assembly)
    elif isinstance(value, dict):
        for key, item in value.items():
            if key in {"id", "ref", "icon", "texture", "slug", "recipe", "url", "path", "href"}:
                continue
            # Assembly layouts list control IDs alongside objects with their own labels.
            if assembly and key in {"controls", "station"} and isinstance(item, list):
                item = [entry for entry in item if entry != "redstone"]
            yield from strings(item, assembly=assembly)


def search_labels(rows):
    """sitegen writes name, slug, kind, sprite, registry IDs and optional topics."""
    if not isinstance(rows, list):
        yield from strings(rows)
        return
    for row in rows:
        if isinstance(row, list) and len(row) >= 5:
            yield from strings([row[0], row[2], *row[5:]])
        else:
            yield from strings(row)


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
        data = json.loads(raw)
        if path.name.startswith("search"):
            candidates = search_labels(data)
        else:
            candidates = strings(data, assembly="exile_instruments/assemblies" in path.as_posix())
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


def ledger_rows(root):
    """Check both authored rows and their compact copy in the progression map."""
    for path in sorted(root.glob("docs/progression/ledger/*.csv")):
        with path.open(encoding="utf-8-sig", newline="") as handle:
            for row in csv.DictReader(handle):
                yield path, row
    path = root / "docs/progression/map/ledger.json"
    if path.is_file():
        # See progression_map.ledger for the column order.
        for _, item, name, _, act, gate, change, *_ in json.loads(path.read_bytes()):
            if act is not None:
                yield path, dict(item=item, name=name, gate=gate, change=change, act=act)


def issues(root):
    root = Path(root)
    yield from java_issues(root)
    retired = set()
    for path, row in ledger_rows(root):
        item = row.get("item") or ""
        if row.get("change") == "cut" and (item == "minecraft:observer" or
                any(term in item for term in ("redstone", "comparator", "pulse_", ":repeater"))):
            retired.add(item)
        if row.get("change") in {"cut", "hide", "merge"} or row.get("act") == "-":
            continue
        for field in ("name", "gate"):
            value = row.get(field) or ""
            if stale(value):
                yield f"{path.relative_to(root)}: {item} {field}: {value[:180]}"
    # A readout can show a retired component even when its caption is correct.
    path = root / "mods/exile-core/src/main/resources/assets/exile_core/look_at.json"
    for line in json.loads(path.read_bytes())["lines"]:
        icon = line.get("icon") or ""
        if icon.startswith("item:") and icon.removeprefix("item:") in retired:
            yield f"{path.relative_to(root)}: {line['line']} displays retired {icon}"
    for pattern in SOURCES:
        for path in sorted(root.glob(pattern)):
            if path.name != "README.md" or path.parent.name not in {"matrix", "ladder"}:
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
        for path in pages + sorted(args.site.rglob("search*.json")):
            bad.extend(check(path, args.site))
        print(f"Read {len(pages)} HTML pages.")
    for line in bad:
        print(line)
    print(f"{len(bad)} suspect power labels.")
    return int(bool(bad))


if __name__ == "__main__":
    raise SystemExit(main())
