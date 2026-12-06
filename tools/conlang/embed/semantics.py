"""The nano embedding at run time (numpy only): a vector for any English word, and sound families for coining.

A word in the table gets its distilled vector; any other word gets the character model's guess from its 3- and
4-letter pieces (so "emberglow" lands near "ember"). `family_root` finds the language's words closest in meaning
to a lemma and returns the opening syllable they share most, weighted by closeness: a coined word starts with
it, so words alike in meaning sound alike ("fire = yehes" makes "ember" yeh-...)."""
from __future__ import annotations

import re
from functools import lru_cache
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
NANO = HERE / "nano.npz"
THRESHOLD = 0.60   # cosine in the reduced space above which two words count as one family
NEIGHBOURS = 5


@lru_cache(maxsize=1)
def _model() -> tuple[dict[str, int], np.ndarray, np.ndarray]:
    z = np.load(NANO)
    words = z["words"].tolist()
    table = z["table"].astype(np.float32) * z["scale"]
    return {w: i for i, w in enumerate(words)}, table, z["grams"].astype(np.float32)


def available() -> bool:
    return NANO.exists()


def vector(word: str) -> np.ndarray:
    from distill import grams  # the same pieces the character model was fitted on
    index, table, W = _model()
    w = word.lower()
    v = table[index[w]] if w in index else W[grams(w)].sum(0)
    n = np.linalg.norm(v)
    return v / n if n else v


def similarity(a: str, b: str) -> float:
    return float(vector(a) @ vector(b))


def nearest(word: str, candidates: list[str], k: int = NEIGHBOURS) -> list[tuple[str, float]]:
    if not candidates:
        return []
    M = np.stack([vector(c) for c in candidates])
    s = M @ vector(word)
    order = np.argsort(-s)[:k]
    return [(candidates[i], float(s[i])) for i in order]


def opening(word: str) -> str:
    """The first syllable's onset and vowel: yehes -> ye, thusa -> thu, ash -> a."""
    m = re.match(r"[^aeiouy]*[aeiouy]+", word.lower())
    return m.group(0) if m else word[:2].lower()


def family_root(pool: dict[str, str], lemma: str) -> tuple[str, list[tuple[str, float]]]:
    """pool: english -> the language's word (given and coined). The opening the nearest-in-meaning words share,
    and those neighbours; ("", []) when none is close enough."""
    if not available():
        return "", []
    near = [(w, s) for w, s in nearest(lemma, [w for w in pool if w != lemma and w.isalpha()]) if s >= THRESHOLD]
    if not near:
        return "", []
    votes: dict[str, float] = {}
    for w, s in near:
        o = opening(pool[w])
        votes[o] = votes.get(o, 0.0) + s
    return max(sorted(votes), key=lambda o: votes[o]), near
