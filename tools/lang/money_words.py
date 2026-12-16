#!/usr/bin/env python3
"""Money is beads, not coins (audit of Acts 0-7, 2026-12-16).

The pack's money is gem beads (exile_commons topaz, garnet, sapphire and diamond beads), paid by kills, chests and
trade. Text that tells the player how money works says beads. Speech, lore, idioms and description may still say
"coin" as a word for money (a trader's "No coin, no fire.", a wren that "weighs about as much as a coin"), so the
keys under FLAVOR are left alone. A mechanical line that still says coin when the check came in is listed in
money_words_known.json, with where its text comes from; it shrinks off that list as it is reworded. A new one fails.

    python3 tools/lang/money_words.py           # check: exits 1 on a coin line that is neither flavour nor known
    python3 tools/lang/money_words.py --known   # rewrite the known list from today's lines (only to shrink it)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
KNOWN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "money_words_known.json")
COIN = re.compile(r"\bcoins?\b", re.IGNORECASE)
# Speech, books, lore and natural history: "coin" there is a figure of speech, not a rule.
FLAVOR = re.compile(r"\.(topic|voice|law_talk|story|thanok|bestiary|account|anatomy|note|lore)\.|^exile_(bestiary|cabinet)\.|"
                    r"^book\.|^subtitles\.|\.boss\.[a-z_]+\.summoned$|^affix\.|\.verb\.[a-z_]+\.short$")


def coin_lines():
    """{"mod:key": text} of every line that says coin outside FLAVOR, across the pack's own mods."""
    out = {}
    for path in sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/assets/*/lang/en_us.json"))):
        mod = path.split(os.sep)[-3]
        with open(path, encoding="utf-8") as f:
            lang = json.load(f)
        for k, v in lang.items():
            if isinstance(v, str) and COIN.search(v) and not FLAVOR.search(k):
                out[f"{mod}:{k}"] = v
    return out


def main():
    lines = coin_lines()
    known = json.load(open(KNOWN, encoding="utf-8")) if os.path.exists(KNOWN) else {}
    if "--known" in sys.argv:
        kept = {k: known.get(k, "") for k in sorted(lines)}
        with open(KNOWN, "w", encoding="utf-8") as f:
            f.write(json.dumps(kept, indent=2, ensure_ascii=False) + "\n")
        print(f"{len(kept)} known coin lines")
        return 0
    new = sorted(k for k in lines if k not in known)
    gone = sorted(k for k in known if k not in lines)
    for k in new:
        print(f"says coin, not beads: {k}: {lines[k]}")
    for k in gone:
        print(f"reworded, drop from money_words_known.json: {k}")
    print(f"{len(lines)} mechanical coin lines, {len(known)} known, {len(new)} new, {len(gone)} gone")
    return 1 if new or gone else 0


if __name__ == "__main__":
    sys.exit(main())
