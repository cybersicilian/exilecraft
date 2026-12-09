"""Urun's tongue file (the one the game ships) as a conlang spec: the adapter that proves the general compiler
reproduces the hand-built Urun translator (tools/urun/wsp) and its rule reference (tools/urun/grammar.py)."""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from spec import Spec  # noqa: E402

ROOT = Path(__file__).resolve().parents[3]
TONGUE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json"
AFFIX_KEYS = {"plural": "plural", "past": "past", "future": "future", "imperative": "imperative",
              "participle": "participle", "gerund": "gerund", "comparative": "comparative",
              "superlative": "superlative", "adverb": "adverb", "ordinal": "ordinal"}


def urun_spec(path: Path = TONGUE) -> Spec:
    d = json.loads(path.read_text(encoding="utf-8"))
    g, lx = d["grammar"], d["lexicon"]
    affixes = {k: "-" + g[src] for k, src in AFFIX_KEYS.items() if g.get(src)}
    affixes["ordinal"] = "-" + g.get("ordinal", "ta")
    affixes["negative"] = g["negative"] + "-"
    preps = {e: "@" + c for e, c in lx.get("cases", {}).items()}
    preps.update(lx.get("postpositions", {}))
    lexicon = {s: dict(lx.get(s, {})) for s in ("nouns", "verbs", "adjectives", "adverbs", "pronouns", "determiners",
                                                 "conjunctions")}
    lexicon["prepositions"] = preps
    for lemma, root in lexicon["nouns"].items():  # Urun's reference: a word that is also a noun keeps its noun
        if lemma in lexicon["adjectives"]:          # root as an adjective ("the dark wood": mokan)
            lexicon["adjectives"][lemma] = root
    grammar = {
        "order": "SXOV", "np": ["of", "owner", "num", "N", "adj", "det"], "adposition": "post",
        "case_on": "phrase_end", "verb_group": ["V", "cop", "mod"], "plural_with_count": False, "families": False,
        "affixes": affixes, "cases": {c: "-" + e for c, e in g["cases"].items()},
        "roles": {"object": "acc", "possessor": "gen", "time": "loc", "recipient": "all"},
        "copula": {"present": "", "past": g["past_copula"], "future": g["future_copula"]},
        "modals": {"can": "pa", "must": "tel"}, "question": {"word": g["question"], "at": "end"},
        "complement": {"at": "O", "mark": "+" + lexicon["conjunctions"]["that"]},  # what was said, then ya
        "object": {"complement": "phrase"},  # "left the hazel long": kola sorut, as the rule translator says
        "sandhi": {"link": g["link"], "glide": g["glide"]},
        "numbers": {"base": g["base"], "digits": g["digits"], "places": [g["dozen"], g["gross"]], "zero": g["zero"],
                    "join": ""},
    }
    sounds = {k: v for k, v in d["sounds"].items() if k != "kind"}
    return Spec(d["name"], grammar, lexicon, sounds, dict(d.get("names", {})), dict(d.get("coined", {})), [], "urun")


if __name__ == "__main__":
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    s = urun_spec()
    if out:
        s.save(out)
        print(f"wrote {out}")
    else:
        print(json.dumps(s.to_json()["grammar"], indent=1))
