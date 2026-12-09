"""conlang.py learn: write the words a text had to coin back into the language's list, under their class, so the
next coinage hears them (sound families) and every later run spells them the same."""
from __future__ import annotations

import json
import re
from pathlib import Path

from spec import Spec
from tokens import Vocab, sentences

CLASS = (("can_verb", "verbs"), ("can_adj", "adjectives"), ("can_adv", "adverbs"), ("can_noun", "nouns"))


def coined_words(s: Spec, text: str) -> list[tuple[str, str, str]]:
    """(english, word, section) for each word the text coins, in order, each once."""
    V = Vocab.build(s)
    out: dict[str, tuple[str, str, str]] = {}
    for row in sentences(V, text):
        for t in row:
            if t.slot < 0 or t.lex & {"name", "num"} or t.lemma not in s.coined or t.lemma in out:
                continue
            sec = next((sec for tag, sec in CLASS if tag in t.lex), "")
            if not sec:  # a closed-class word (by, upon): the list's author says what it is, not a coinage
                continue
            out[t.lemma] = (t.lemma, s.coined[t.lemma], sec)
    return list(out.values())


def write_back(path: Path, found: list[tuple[str, str, str]]) -> None:
    if path.suffix == ".json":
        d = json.loads(path.read_text(encoding="utf-8"))
        for en, w, sec in found:
            d.setdefault("lexicon", {}).setdefault(sec, {})[en] = w
        path.write_text(json.dumps(d, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
        return
    if path.suffix == ".csv":
        with path.open("a", encoding="utf-8") as f:
            f.writelines(f"{en},{w},{sec.rstrip('s')}\n" for en, w, sec in found)
        return
    lines = path.read_text(encoding="utf-8").splitlines()
    for en, w, sec in found:
        head = next((i for i, x in enumerate(lines) if x.strip().lower() == f"[{sec}]"), None)
        if head is None:  # a new section, before [examples] if there is one
            at = next((i for i, x in enumerate(lines) if x.strip().lower() == "[examples]"), len(lines))
            lines[at:at] = [f"[{sec}]", f"{en} = {w}", ""]
            continue
        end = head + 1
        while end < len(lines) and lines[end].strip() and not re.match(r"\s*\[", lines[end]):
            end += 1
        lines.insert(end, f"{en} = {w}")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def learn(path: Path, text: str, dry: bool = False) -> list[tuple[str, str, str]]:
    s = Spec.load(path)
    found = coined_words(s, text)
    if found and not dry:
        write_back(path, found)
    return found
