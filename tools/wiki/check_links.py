"""Check a built wiki: every local href and src in every page points at a file that exists.

    python3 tools/wiki/check_links.py [tools/wiki/dist]

Exits 1 and lists the broken targets (with a page that uses each) when any is missing. External links, in-page
anchors and the search page's query strings are not checked.
"""
from __future__ import annotations

import re
import sys
from collections import defaultdict
from pathlib import Path

REF = re.compile(r"""(?:href|src)=(["'])([^"'#?]+)(?:[#?][^"']*)?\1""")


def check(dist: Path) -> dict[str, list[str]]:
    broken: dict[str, list[str]] = defaultdict(list)
    exists: dict[str, bool] = {}
    for page in sorted(dist.glob("*.html")):
        for _, ref in REF.findall(page.read_text(encoding="utf-8")):
            if re.match(r"[a-z]+:", ref) or ref.startswith("//"):
                continue
            if ref not in exists:
                exists[ref] = (dist / ref).is_file()
            if not exists[ref]:
                broken[ref].append(page.name)
    return broken


if __name__ == "__main__":
    dist = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parent / "dist")
    bad = check(dist)
    pages = sum(1 for _ in dist.glob("*.html"))
    for ref, where in sorted(bad.items(), key=lambda x: -len(x[1]))[:60]:
        print(f"missing {ref}: used by {len(where)} page(s), e.g. {where[0]}")
    print(f"{pages} pages checked, {len(bad)} missing targets")
    sys.exit(1 if bad else 0)
