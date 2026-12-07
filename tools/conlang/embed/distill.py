#!/usr/bin/env python3
"""Distil a nano word-embedding model from a big local one, once.

  python3 tools/conlang/embed/distill.py            embed, reduce, fit, write tools/conlang/embed/nano.npz

The teacher is nomic-embed-text through the local Ollama server (no download). Each English word of the
vocabulary (the project's own docs and lore, the example languages, english.py's tables) is embedded once as
"the word: <w>", centred, reduced to DIMS dimensions by PCA and stored as int8: the table. A character model
(hashed 3- and 4-letter pieces, a linear map fitted to the table by ridge regression) places any word the table
lacks. At run time only numpy is needed (semantics.py). Raw embeddings are cached in ~/.cache/conlang-embed, so a
stopped run resumes where it stopped. A progress bar shows each stage."""
from __future__ import annotations

import json
import re
import sys
import urllib.request
from collections import Counter
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
CONLANG = HERE.parent
ROOT = CONLANG.parents[1]
sys.path.insert(0, str(CONLANG))
from english import IRREGULAR_PART, IRREGULAR_PAST, NUMBER_WORDS  # noqa: E402
from progress import Bar  # noqa: E402
from spec import CORE, SECTIONS, Spec  # noqa: E402

MODEL, PREFIX, URL = "nomic-embed-text", "the word: ", "http://localhost:11434/api/embed"
DIMS, BUCKETS, BATCH, MAX_WORDS = 32, 4096, 64, 30000
CACHE = Path.home() / ".cache" / "conlang-embed"
OUT = HERE / "nano.npz"


def vocabulary() -> list[str]:
    """English words this project uses, most frequent first, that are real words (in the system dictionary)."""
    dictionary = {w.strip() for w in Path("/usr/share/dict/words").read_text().splitlines() if w.strip().islower()}
    counts: Counter[str] = Counter()
    files = list(_texts())
    bar = Bar("reading the project's words", len(files))
    for p in files:
        try:
            counts.update(w for w in re.findall(r"[a-z]{3,14}", p.read_text(errors="ignore").lower()) if w in dictionary)
        except OSError:
            pass
        bar.step(p.name[:30])
    bar.close(f"{len(counts):,} distinct words")
    must: set[str] = set(NUMBER_WORDS) | set(IRREGULAR_PAST.values()) | set(IRREGULAR_PART.values())
    for ws in CORE.values():
        must |= set(ws)
    for f in (CONLANG / "examples").glob("*.txt"):
        s = Spec.load(f)
        for sec in SECTIONS:
            must |= {w for w in s.lex(sec) if w.isalpha()}
    words = sorted(must) + [w for w, _ in counts.most_common() if w not in must]
    return words[:MAX_WORDS]


SKIP = {"build", "run", ".gradle", "node_modules", ".git", "out", "bin", "generated", "libs", "cache"}


def _texts():
    """The project's prose and data (docs, lang and lore files, tools), never build output."""
    import os
    bar = Bar("finding the project's text", 3)
    for d in ("docs", "mods", "tools"):
        for dirpath, dirs, names in os.walk(ROOT / d):
            dirs[:] = [x for x in dirs if x not in SKIP and not x.startswith(".")]
            for n in names:
                if n.endswith((".md", ".txt")) or (n.endswith(".json") and ("lang" in dirpath or "lore" in dirpath)):
                    p = Path(dirpath) / n
                    if p.stat().st_size < 2_000_000:
                        yield p
        bar.step(d)
    bar.close()


def teacher(words: list[str]) -> np.ndarray:
    """768-d embeddings from the local model, cached per word so a stopped run resumes."""
    CACHE.mkdir(parents=True, exist_ok=True)
    store = CACHE / f"{MODEL}.npz"
    have: dict[str, np.ndarray] = {}
    if store.exists():
        z = np.load(store)
        have = dict(zip(z["words"].tolist(), z["vecs"]))
    todo = [w for w in words if w not in have]
    bar = Bar(f"embedding with {MODEL}", len(words))
    bar.step(f"{len(words) - len(todo):,} cached", len(words) - len(todo))
    for i in range(0, len(todo), BATCH):
        chunk = todo[i:i + BATCH]
        req = urllib.request.Request(URL, json.dumps({"model": MODEL, "input": [PREFIX + w for w in chunk]}).encode(),
                                     {"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=600) as r:
            vecs = json.load(r)["embeddings"]
        for w, v in zip(chunk, vecs):
            have[w] = np.asarray(v, np.float16)
        bar.step(chunk[-1], len(chunk))
        if (i // BATCH) % 20 == 19 or i + BATCH >= len(todo):  # save every ~1,300 words
            np.savez(store, words=np.array(list(have)), vecs=np.stack(list(have.values())))
    bar.close()
    return np.stack([have[w] for w in words]).astype(np.float32)


def grams(word: str) -> list[int]:
    w = f"<{word}>"
    out = [len(w) % 7]  # a little length signal
    for n in (3, 4):
        out += [_hash(w[i:i + n]) % BUCKETS for i in range(len(w) - n + 1)]
    return out


def _hash(s: str) -> int:
    h = 0x811C9DC5
    for c in s.encode():
        h = ((h ^ c) * 0x01000193) & 0xFFFFFFFF
    return h


def main() -> int:
    words = vocabulary()
    E = teacher(words)
    bar = Bar("reducing and fitting", 3)
    mean = E.mean(0)
    X = E - mean
    X /= np.linalg.norm(X, axis=1, keepdims=True)
    _, S, Vt = np.linalg.svd(X - X.mean(0), full_matrices=False)
    T = (X - X.mean(0)) @ Vt[:DIMS].T
    kept = float((S[:DIMS] ** 2).sum() / (S ** 2).sum())
    bar.step(f"PCA to {DIMS} dims keeps {kept:.0%} of the variance")
    scale = np.abs(T).max(0) / 127.0
    q = np.round(T / scale).astype(np.int8)
    bar.step("int8 table")
    F = np.zeros((len(words), BUCKETS), np.float32)  # the character model: pieces -> table vector, ridge
    for i, w in enumerate(words):
        for g in grams(w):
            F[i, g] += 1.0
    lam = 3.0
    W = np.linalg.solve(F.T @ F + lam * np.eye(BUCKETS, dtype=np.float32), F.T @ T).astype(np.float16)
    bar.step("character model")
    bar.close()
    np.savez_compressed(OUT, words=np.array(words), table=q, scale=scale.astype(np.float32), grams=W,
                        meta=np.array(json.dumps({"teacher": MODEL, "prefix": PREFIX, "dims": DIMS,
                                                  "buckets": BUCKETS, "variance_kept": kept})))
    print(f"wrote {OUT.relative_to(ROOT)}: {len(words):,} words x {DIMS} dims, {OUT.stat().st_size / 1e6:.1f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
