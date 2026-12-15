#!/usr/bin/env python3
"""The vectors the Java port of this translator is held to (libs/exile-rules `urun/`, UrunTest; #3462).

  python3 tools/urun/vectors.py            write libs/exile-rules/src/test/resources/urun_vectors.json
  python3 tools/urun/vectors.py --check    exit 1 if that file is not what this would write

One tongue, read once, translates every line in order, as the Java test does: a coined word depends on the words coined
before it. The lines are the fixtures, everything the Grove cuts, every Urun lore book's source, the sentences Legends
writes from a world's Founding Record (UrunLines), and figures."""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import grove  # noqa: E402
from grammar import Translator  # noqa: E402
from lang import Urun  # noqa: E402
from urun import FIXTURES, inline, render  # noqa: E402

OUT = grove.ROOT / "libs/exile-rules/src/test/resources/urun_vectors.json"

# What Legends writes from a world's ledger (UrunLines in exile-legends), with names a history coins, and sentences
# that take the parser's other branches.
EXTRA = [
    "Greymantle raised Ashford in year 212.",
    "Ashford fell in year 41.",
    "Ashford was burned in year 41.",
    "Ashford was taken in year 7.",
    "Ashford stands.",
    "The Hollow Bell raised Thornwick in year 300.",
    "Thornwick was left in year 1.",
    "A beast took Thornwick in year 12.",
    "The fire took Marlow in year 88.",
    "Marlow was a town of House Wrenhollow.",
    "Remember Ashford.",
    "Do not forget Ashford.",
    "Who raised Ashford?",
    "Did Einhar plant the oaks?",
    "Einhar's oak stands beside the way.",
    "The woodward's old oak fell in the night.",
    "The colliers and the masters left the wood.",
    "He gave Einhar the bell.",
    "The masters will not come.",
    "We must keep the round.",
    "If the hall opens, ring the bells.",
    "Keep safe, daddy.",
    "Daddy, keep safe.",
    "The frames of the bells were cut from oak.",
    "The taller oak is the oldest.",
    "The hearth was not cold.",
    "They went slowly up the road.",
    "The order hoped to open the hall.",
    "The lanterns burned brightly.",
    "Two hundred and forty-four oaks stand in the wood.",
    "Two dozen rods; three score bells.",
    "The Sunken Foundry sank in the Starfall.",
    "Here stood the Wake Hall of the order.",
    "There is a grave under the oak.",
    "The second cant was cut in year 44.",
]


# Lines with names of their own, kept whole (Translator.translate's `proper`): what GroveTally writes for a world.
PROPER = [
    ("Einhar wrote the names of the road.", []),
    ("Bellmere Watch was burned 12 years before the Starfall.", ["Bellmere Watch"]),
    ("Ashmere was left 4 years before the Starfall.", ["Ashmere"]),
    ("the crypt of House Vell was taken by a beast 1 year before the Starfall.", ["the crypt of House Vell"]),
    ("The beast of the Hollow Bell's Deep was killed 30 years before the Starfall.", ["the Hollow Bell's Deep"]),
    ("Thornwick Hall was burned.", ["Thornwick Hall"]),
    ("The Foundry stands.", ["The Foundry"]),
    ("Marlow (the old town) stands.", ["Marlow (the old town)"]),
    ("Remember them.", []),
]


def lines() -> list[str]:
    out = [c["en"] for c in json.loads(FIXTURES.read_text(encoding="utf-8"))]
    out += [english for english, _ in grove.INSCRIPTIONS.values()]
    out += [grove.cant_text(c) for c in range(1, grove.ROUND + 1)]
    out += [english for _, english in grove.CARVED.values()]
    for p in sorted(grove.BOOKS.glob("*.json")):
        data = json.loads(p.read_text(encoding="utf-8"))
        if data.get("tongue") == "urun":
            out += data["source"]
    out += EXTRA
    out += [f"{n} oaks." for n in (0, 1, 11, 12, 13, 59, 60, 143, 144, 145, 200, 1728, 20735, 20736, 50000)]
    return out


def vectors() -> str:
    u = Urun.load()
    t = Translator(u)
    cases = []
    for en in lines():
        toks = t.translate(en)
        cases.append({"en": en, "urun": render(toks), "inline": inline(toks), "gloss": render(toks, "gloss")})
    for en, proper in PROPER:
        toks = t.translate(en, tuple(proper))
        cases.append({"en": en, "proper": proper, "urun": render(toks), "inline": inline(toks),
                      "gloss": render(toks, "gloss")})
    numbers = [[n, u.number(n), u.ordinal(n)] for n in [*range(0, 150), 200, 288, 1000, 1728, 20735, 20736, 20737, 99999]]
    fresh = Urun.load()
    coined = [[w, fresh.coin(w)] for w in ("lantern", "ox", "Greymantle", "wheelbarrow", "sky", "threshold")]
    data = {"about": "Written by tools/urun/vectors.py from the Python translator; do not edit.",
            "cases": cases, "numbers": numbers, "coined": coined}
    return json.dumps(data, indent=1, ensure_ascii=False) + "\n"


def main() -> int:
    text = vectors()
    if "--check" in sys.argv:
        ok = OUT.exists() and OUT.read_text(encoding="utf-8") == text
        print("urun vectors: " + ("ok" if ok else "out of date: run tools/urun/vectors.py"))
        return 0 if ok else 1
    OUT.write_text(text, encoding="utf-8")
    print("wrote", OUT.relative_to(grove.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
