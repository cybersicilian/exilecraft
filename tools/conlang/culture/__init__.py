"""A language's culture (#2176): classes, register levels, address terms, idioms, aphorisms and oaths, read from a list
file, filled by a deterministic generator and applied by the translator both ways. docs/conlang-culture.md.

`Tongue` is the glue for tools: a spec, its culture resolved, and the networks (cached by level), with `say` (English
to the language at a register) and `read` (the language to English, naming the level and any saying)."""
from __future__ import annotations

import sys
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
for p in (HERE, HERE / "back", HERE / "adapters"):
    if str(p) not in sys.path:
        sys.path.insert(0, str(p))

from spec import Spec  # noqa: E402
import words as W  # noqa: E402

from .model import Culture, Level, Saying  # noqa: E402
from .parse import parse, render, split  # noqa: E402
from .generate import lint, resolve  # noqa: E402
from . import register  # noqa: E402


PERSONAL = ("i", "you", "we", "me", "my", "your", "us", "our")  # speaker and listener, most used first
OTHERS = ("he", "she", "it", "they", "him", "her", "them", "his", "its", "their")


def steady(s: Spec) -> Spec:
    """Pins a word for each first- and second-person pronoun the lexicon lacks (each coined on its own, as a line that
    uses only it would coin it; a clash coins again), so every level's forward and reverse networks share it and a
    level's "I" reads back as I. A pin that would leave a third-person pronoun nothing to coin is left out (the
    translator coins that one in the line, as without a culture). Changes `s` in place: pass a copy (Tongue does)."""
    pron = s.lexicon.setdefault("pronouns", {})
    for lemma in PERSONAL:
        if lemma in pron:
            continue
        try:
            word = W.coin(register.copy(s), lemma)
            if word in pron.values():
                word = W.coin(register.copy(s), lemma + " " + lemma)
            trial = register.copy(s)
            trial.lexicon["pronouns"][lemma] = word
            for other in OTHERS:
                if other not in pron:
                    W.coin(trial, other)
        except ValueError:
            continue
        pron[lemma] = word
    return s


@dataclass
class Tongue:
    spec: Spec
    authored: Culture
    _nets: dict = field(default_factory=dict)
    _culture: Culture | None = None

    @classmethod
    def load(cls, path: str | Path) -> "Tongue":
        """A list file, or a .conlang (its culture section, spec.extra["culture"])."""
        path = Path(path)
        if path.suffix == ".conlang":
            from bundle import load_spec
            return cls.of(load_spec(str(path)))
        rest, _ = split(path.read_text(encoding="utf-8"))
        return cls(steady(register.copy(Spec.from_list(rest, path.stem))), parse(path.read_text(encoding="utf-8")))

    @classmethod
    def of(cls, s: Spec) -> "Tongue":
        """A spec that already carries its culture (from_list's hook or a bundle) in spec.extra["culture"]."""
        c = s.extra.get("culture") or Culture()
        return cls(steady(register.copy(s)), c)

    @property
    def culture(self) -> Culture:
        if self._culture is None:
            scratch = register.copy(self.spec)  # coining remembers; keep the culture's out of the spec
            self._culture = resolve(self.authored, self.spec.seed, self.plain, lambda e: W.coin(scratch, e))
        return self._culture

    def net(self, level: Level | None = None):
        key = level.key if level and (level.pronouns or level.words) else ""
        if key not in self._nets:
            from translator import compile_spec
            s = register.forward_spec(level, self.spec)
            self._nets[key] = (s, *compile_spec(s), dict(s.coined))
        s, model, V, coined = self._nets[key]
        s.coined.clear()  # every line coins from the same state, so a line reads the same whatever came before
        s.coined.update(coined)
        return s, model, V

    def plain(self, english: str) -> str:
        from translator import translate
        _, model, V = self.net()
        return translate(model, V, english)

    def say(self, english: str, speaker: str = "", listener: str = "", gloss: bool = False) -> tuple[str, str]:
        """(the line, the level used). A known saying is its native line; otherwise the network, then the level."""
        lvl = self.culture.level(speaker, listener) if speaker and listener else None
        known = self.culture.saying(english)
        if known:
            return (known.literal if gloss else known.native), (lvl.name if lvl else "")
        from translator import run
        s, model, V = self.net(lvl)
        pairs = register.dress(lvl, run(model, V, english), english, s)
        return W.render([p[1 if gloss else 0] for p in pairs]), (lvl.name if lvl else "")

    def read(self, native: str) -> dict:
        """Back into English: a known saying's literal and meaning, else the plain text's reading and the level."""
        known = self.culture.reading(native)
        if known:
            return {"saying": known.kind, "literal": known.literal, "meaning": known.meaning,
                    "classes": list(known.classes), "level": ""}
        plain, level, notes = register.undress(self.culture, native, self.spec)
        lvl = next((lv for lv in self.culture.levels if lv.name == level), None)
        key = "back:" + (lvl.key if lvl and (lvl.pronouns or lvl.words) else "")
        if key not in self._nets:
            from reverse import compile_reverse
            self._nets[key] = compile_reverse(register.forward_spec(lvl, self.spec))
        from reverse import english
        return {"english": english(*self._nets[key], plain), "plain": plain, "level": level, "marks": notes}


__all__ = ["Tongue", "steady", "lint", "Culture", "Level", "Saying", "parse", "render", "split", "resolve", "register"]
