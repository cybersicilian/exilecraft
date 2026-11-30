#!/usr/bin/env python3
"""Write the bestiary's lore and behaviour lines (book.py and hostile_book.py) onto the pages that exist.

    python3 tools/progression/generators/fauna/book_lines.py [--check]

Touches only the lore and behaviour of pages already under Exile Core's data/<ns>/exile/bestiary/, and their keys in
Core's en_us.json (new keys go after the last exile_core.bestiary line, so the file keeps its order). It never adds,
removes or reshapes a page, so it is safe to run without the content index that gen.py and gen_fauna.py need (#426).
--check writes nothing and exits 1 if anything would change.
"""
import json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from book import BOOK as WAVE_ONE  # noqa: E402
from hostile_book import BOOK as HOSTILE  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources")
LANG = os.path.join(CORE, "assets/exile_core/lang/en_us.json")


def key(entity):
    ns, path = entity.split(":", 1)
    return f"exile_core.bestiary.{ns}.{path}"


def lang_line(k, v):
    return "  " + json.dumps(k, ensure_ascii=False) + ": " + json.dumps(v, ensure_ascii=False)


def main():
    check = "--check" in sys.argv
    stale = []
    lines = {}
    for entity, (lore, behaviour) in {**WAVE_ONE, **HOSTILE}.items():
        ns, path = entity.split(":", 1)
        page_path = os.path.join(CORE, "data", ns, "exile/bestiary", path + ".json")
        if not os.path.exists(page_path):
            continue
        text = open(page_path, encoding="utf-8").read()
        page = json.loads(text)
        page["lore"], page["behaviour"] = key(entity) + ".lore", key(entity) + ".behaviour"
        new = json.dumps(page, indent=2, ensure_ascii=False) + "\n"
        if new != text:
            stale.append(os.path.relpath(page_path, ROOT))
            if not check:
                open(page_path, "w", encoding="utf-8").write(new)
        lines[page["lore"]], lines[page["behaviour"]] = lore, behaviour

    text = open(LANG, encoding="utf-8").read()
    have = json.loads(text)
    rows = text.split("\n")
    for i, row in enumerate(rows):
        for k, v in lines.items():
            if k in have and have[k] != v and row.lstrip().startswith(json.dumps(k) + ":"):
                rows[i] = lang_line(k, v) + ("," if row.rstrip().endswith(",") else "")
    add = [lang_line(k, v) + "," for k, v in lines.items() if k not in have]
    if add:
        last = max(i for i, row in enumerate(rows) if row.lstrip().startswith('"exile_core.bestiary.'))
        if not rows[last].rstrip().endswith(","):
            rows[last] += ","
            add[-1] = add[-1][:-1]
        rows[last + 1:last + 1] = add
    out = "\n".join(rows)
    json.loads(out)
    if out != text:
        stale.append(os.path.relpath(LANG, ROOT))
        if not check:
            open(LANG, "w", encoding="utf-8").write(out)
    print(f"{len(lines) // 2} pages with lines; {len(stale)} files {'stale' if check else 'written'}")
    if check and stale:
        print("\n".join("  " + s for s in stale))
        sys.exit(1)


if __name__ == "__main__":
    main()
