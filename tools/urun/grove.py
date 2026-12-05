"""The Urun cut in the Grove of Einhar (docs/grove-of-einhar.md § Lore, docs/urun.md), written from English here so
every inscription follows the grammar: the name stone and the grave (with their plain words beside them), the colliers'
charm at the hearth, the boundary stone on the road, the fourteen cant posts round the wood, and Hodd's letter key in
the lodge. `script` says how the game cuts each line: plain, loose runes (one per letter) or bound runes (a consonant
and its vowel in one), in Urun's font (docs/urun-script.md).

The cant posts follow the round: in year y the order cut cant ((y - 1) mod 14) + 1, so each post carries the year its
cant last came down, and the near cant, due in year 59, the year Einhar died, was left uncut (his tally's last page).
The colliers' reckoning gives years 40 to 52 in figures, so posts 4 to 10 can be read against it."""
from __future__ import annotations

import json
from pathlib import Path

from grammar import Translator

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/grove/inscriptions.json"
BOOKS = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/books"
ROUND, LAST_YEAR, SIGN_WIDTH = 14, 59, 15
# Urun cut in runes, a consonant and its vowel bound in one (docs/urun-script.md § Bound syllables), takes about
# half the width of our letters: a sign line holds this many of our letters' worth.
RUNE_WIDTH = 26
ORDINALS = ["first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth",
            "eleventh", "twelfth", "thirteenth", "fourteenth"]

# id: (English, whether the plain words stand beside the Urun on the same face)
INSCRIPTIONS = {
    "name_stone": ("Grove of Einhar", True),
    "grave": ("Einhar, woodward of the order, planted oaks for bells.", False),
    "charm": ("Burn the wood to charcoal. Carry the charcoal up the road to the bells.", False),
    "boundary": ("The wood of the order ends here. Do not cut the oaks.", False),
}
# Stones cut outside the Grove: id -> (plain lines, English that the Urun under them says). Gepetto's cairn stands by
# the corpse west of the Wake Library's door, the man dug up out of the mound beside it (#2248).
CARVED = {
    "cairn_gepetto": (["Gepetto", "Loyal Father"], "Gepetto, loyal father."),
}
# Hodd's boards on the lodge wall: some of Urun's letters cut under ours, each alone (loose), and the marks a vowel
# leaves over the consonant before it (bound); the rest are matched from the name stone and the posts.
# Each line: (text, how it is cut: plain, loose runes or bound runes).
KEYS = {
    "key": [("a e i o u", "plain"), ("a e i o u", "loose"), ("k r n t d sh", "plain"), ("k r n t d sh", "loose")],
    "key_marks": [("ka ke ki", "plain"), ("ka ke ki", "bound"), ("ko ku", "plain"), ("ko ku", "bound")],
}


def last_cut(cant: int) -> int:
    """The last year the round brought this cant down, up to the year Einhar died."""
    return max(y for y in range(1, LAST_YEAR + 1) if (y - 1) % ROUND + 1 == cant)


def cant_text(cant: int) -> str:
    year = last_cut(cant)
    if year == LAST_YEAR:
        return f"The {ORDINALS[cant - 1]} cant was left uncut in year {year}."
    return f"The {ORDINALS[cant - 1]} cant was cut in year {year}."


def wrap(text: str, width: int) -> list[str]:
    lines: list[str] = []
    for word in text.split():
        if lines and len(lines[-1]) + 1 + len(word) <= width:
            lines[-1] += " " + word
        else:
            lines.append(word)
    return lines


def inscriptions(t: Translator) -> dict:
    from urun import render
    out = {}
    entries = {k: v for k, v in INSCRIPTIONS.items()}
    entries.update({f"cant_{c}": (cant_text(c), False) for c in range(1, ROUND + 1)})
    for key, (english, beside) in entries.items():
        urun = render(t.translate(english))
        plain, cut = ([english] if beside else []), wrap(urun, RUNE_WIDTH)
        if len(plain) + len(cut) > 4 or any(len(l) > SIGN_WIDTH for l in plain):
            raise ValueError(f"{key}: '{urun}' does not fit a sign ({plain + cut})")
        out[key] = {"en": english, "urun": urun, "lines": plain + cut, "script": ["plain"] * len(plain) + ["bound"] * len(cut)}
    for key, (plain, english) in CARVED.items():
        urun = render(t.translate(english))
        cut = wrap(urun, RUNE_WIDTH)
        if len(plain) + len(cut) > 4 or any(len(l) > SIGN_WIDTH for l in plain):
            raise ValueError(f"{key}: '{urun}' does not fit a sign ({plain + cut})")
        out[key] = {"en": english, "urun": urun, "lines": plain + cut, "script": ["plain"] * len(plain) + ["bound"] * len(cut)}
    for key, rows in KEYS.items():
        out[key] = {"en": "", "urun": "", "lines": [l for l, _ in rows], "script": [m for _, m in rows]}
    return out


def books(t: Translator) -> dict[Path, dict]:
    """Every lore book in Urun with its pages written again from its English `source`."""
    from urun import inline
    out = {}
    for p in sorted(BOOKS.glob("*.json")):
        data = json.loads(p.read_text(encoding="utf-8"))
        if data.get("tongue") == "urun":
            data["text"] = [inline(t.translate(page)) for page in data["source"]]
            out[p] = data
    return out


def generated(t: Translator) -> dict[Path, str]:
    """Each file this writes, as it should read."""
    files = {OUT: json.dumps({"about": "Written by tools/urun/urun.py --write from tools/urun/grove.py; do not edit.",
                              "inscriptions": inscriptions(t)}, indent=2, ensure_ascii=False) + "\n"}
    for path, data in books(t).items():
        files[path] = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    return files
