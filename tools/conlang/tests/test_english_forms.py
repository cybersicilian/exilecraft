"""English word forms (#2195): python3 tools/conlang/tests/test_english_forms.py

Every form reads as its lemma plus marks, so a language coins one root per lemma: possessives, plurals (regular and
irregular), comparatives and superlatives (regular, -ier, doubled, suppletive, "more"/"most"), past, participle,
gerund and -ly. Words that only look like forms ("tower", "hunter", "nothing") stay words."""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from english import TOKEN, classify, join_degree  # noqa: E402

KNOWN = {("nouns", "king"), ("adjectives", "great"), ("adjectives", "old"), ("verbs", "build")}
CASES = {  # form: (lemma, marks), against a lexicon that knows only king, great, old and build
    "king's": ("king", {"gen"}), "kings'": ("king", {"gen", "pl"}), "prince's": ("prince", {"gen"}),
    "princes'": ("prince", {"gen", "pl"}), "children": ("child", {"pl"}), "children's": ("child", {"gen", "pl"}),
    "men": ("man", {"pl"}), "feet": ("foot", {"pl"}), "kings": ("king", {"pl"}), "buses": ("bus", {"pl"}),
    "towers": ("tower", {"pl"}), "greater": ("great", {"cmp"}), "greatest": ("great", {"sup"}),
    "older": ("old", {"cmp"}), "mightier": ("mighty", {"cmp"}), "mightiest": ("mighty", {"sup"}),
    "bigger": ("big", {"cmp"}), "latest": ("late", {"sup"}), "better": ("good", {"cmp"}), "worst": ("bad", {"sup"}),
    "built": ("build", {"past", "part"}), "building": ("build", {"ing"}), "carved": ("carve", {"past", "part"}),
    "carving": ("carve", {"ing"}), "tried": ("try", {"past", "part"}), "happily": ("happy", set()),
    "tower": ("tower", set()), "hunter": ("hunter", set()), "builder": ("builder", set()),
    "water": ("water", set()), "forest": ("forest", set()), "nothing": ("nothing", set()),
}


def main() -> int:
    bad = []
    for form, (lemma, marks) in CASES.items():
        w = classify(form, False, lambda sec, x: (sec, x) in KNOWN)
        if (w.lemma, w.feats - {"base", "3s"}) != (lemma, marks):
            bad.append(f"{form}: {w.lemma} {sorted(w.feats)}, want {lemma} {sorted(marks)}")
    first = classify("Nothing", True, lambda sec, x: False)
    if "name" in first.pos:
        bad.append("Nothing (first word) read as a name")
    toks = TOKEN.findall("The kings' halls and Einhar's oak.")
    if toks != ["The", "kings'", "halls", "and", "Einhar's", "oak", "."]:
        bad.append(f"tokens {toks}")
    ws = join_degree([classify(x, False, lambda sec, x: (sec, x) in KNOWN) for x in ("most", "great", "king")])
    if [w.low for w in ws] != ["great", "king"] or "sup" not in ws[0].feats:
        bad.append(f"most great: {[(w.low, sorted(w.feats)) for w in ws]}")
    print(f"{len(CASES) + 3 - len(bad)}/{len(CASES) + 3} English forms", *bad, sep="\n  ")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
