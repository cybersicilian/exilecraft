"""Urun's words and endings (docs/urun.md): the lexicon, the affixes and their joins, numbers in twelves, and coined
words for anything the lexicon lacks. Reads the tongue file the game ships, so the tool and the game share one
source. The grammar that orders words is in grammar.py."""
from __future__ import annotations

import json
import re
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TONGUE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json"
VOWELS = set("aeiou")

# English forms the suffix rules can't reach. Past and participle are separate where English keeps them apart.
IRREGULAR_PAST = {
    "went": "go", "came": "come", "took": "take", "gave": "give", "left": "leave", "kept": "keep", "made": "make",
    "built": "build", "found": "find", "lost": "lose", "saw": "see", "heard": "hear", "knew": "know", "said": "say",
    "told": "tell", "wrote": "write", "fell": "fall", "rose": "rise", "ate": "eat", "drank": "drink", "ran": "run",
    "stood": "stand", "sat": "sit", "slept": "sleep", "woke": "wake", "grew": "grow", "burnt": "burn", "dug": "dig",
    "rang": "ring", "sang": "sing", "taught": "teach", "learnt": "learn", "fought": "fight", "hid": "hide",
    "led": "lead", "held": "hold", "brought": "bring", "thought": "think", "felt": "feel", "began": "begin",
    "became": "become", "put": "put", "set": "set", "let": "let", "met": "meet", "sent": "send", "spoke": "speak",
    "lay": "lie", "laid": "lay", "had": "have", "did": "do", "cut": "cut", "cast": "cast", "read": "read",
    "sank": "sink", "hung": "hang", "hanged": "hang", "slew": "kill", "swore": "swear", "shut": "shut", "felled": "fell", "bore": "bear",
}
IRREGULAR_PART = {
    "gone": "go", "taken": "take", "given": "give", "done": "do", "seen": "see", "known": "know", "written": "write",
    "fallen": "fall", "risen": "rise", "eaten": "eat", "drunk": "drink", "grown": "grow", "sung": "sing",
    "rung": "ring", "forgotten": "forget", "hidden": "hide", "spoken": "speak", "become": "become", "begun": "begin",
    "born": "bear", "borne": "bear", "sunk": "sink", "woken": "wake", "slain": "kill", "sworn": "swear",
}
NUMBER_WORDS = {
    "zero": 0, "one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9,
    "ten": 10, "eleven": 11, "twelve": 12, "thirteen": 13, "fourteen": 14, "fifteen": 15, "sixteen": 16,
    "seventeen": 17, "eighteen": 18, "nineteen": 19, "twenty": 20, "thirty": 30, "forty": 40, "fifty": 50,
    "sixty": 60, "seventy": 70, "eighty": 80, "ninety": 90, "hundred": 100, "thousand": 1000, "dozen": 12,
    "score": 20,
}
MULTIPLIERS = {"hundred", "thousand", "dozen", "score"}
ORDINAL_WORDS = {"second": 2, "third": 3, "fourth": 4, "fifth": 5, "sixth": 6, "seventh": 7, "eighth": 8,
                 "ninth": 9, "tenth": 10, "eleventh": 11, "twelfth": 12, "thirteenth": 13, "fourteenth": 14,
                 "fifteenth": 15, "sixteenth": 16, "seventeenth": 17, "eighteenth": 18, "nineteenth": 19,
                 "twentieth": 20, "thirtieth": 30, "fortieth": 40, "fiftieth": 50, "sixtieth": 60, "hundredth": 100}


@dataclass
class Urun:
    data: dict
    coined: dict[str, str] = field(default_factory=dict)

    @classmethod
    def load(cls, path: Path = TONGUE) -> "Urun":
        data = json.loads(path.read_text(encoding="utf-8"))
        return cls(data, dict(data.get("coined", {})))

    @property
    def g(self) -> dict:
        return self.data["grammar"]

    def lex(self, section: str) -> dict[str, str]:
        return self.data["lexicon"].get(section, {})

    # --- endings --------------------------------------------------------------------------------------------
    def affix(self, stem: str, suffix: str) -> str:
        """Joins an ending: a lone-consonant ending after a consonant takes the link vowel, a vowel ending after a
        vowel takes the glide."""
        if not suffix:
            return stem
        if not stem:
            return suffix
        end_v, start_v = stem[-1].lower() in VOWELS, suffix[0] in VOWELS
        if len(stem) > len(suffix) and stem.lower().endswith(suffix):  # danim, plural danimuim (Ian, 2026-12-04)
            return stem + self.g["link"] + suffix
        if len(suffix) == 1 and not start_v and not end_v:
            return stem + self.g["link"] + suffix
        if start_v and end_v:
            return stem + self.g["glide"] + suffix
        return stem + suffix

    def suffixes(self, stem: str, *ends: str) -> str:
        for e in ends:
            stem = self.affix(stem, e)
        return stem

    def negate(self, stem: str) -> str:
        return self.g["negative"] + stem

    # --- numbers ---------------------------------------------------------------------------------------------
    def number(self, n: int) -> str:
        """A count in twelves, as one word: gross, dozens, ones (59 = kavgurlom, four dozen and eleven)."""
        if n == 0:
            return self.g["zero"]
        digits, out, place = self.g["digits"], [], [(144 ** 2, None), (144, self.g["gross"]), (12, self.g["dozen"])]
        if n >= 144 ** 2:  # a gross of gross and more: say the gross count as a number of its own
            big, n = divmod(n, 144 ** 2)
            out.append(self.number(big) + self.g["gross"] + self.g["gross"])
        for size, word in place[1:]:
            k, n = divmod(n, size)
            if k:
                out.append(("" if k == 1 else self.number(k)) + word)
        if n:
            out.append(digits[n])
        return "".join(out)

    def ordinal(self, n: int) -> str:
        return self.affix(self.number(n), self.g.get("ordinal", "ta"))

    @staticmethod
    def english_number(words: list[str]) -> int | None:
        """'two hundred', 'fifty nine', '59' to a figure; None if they aren't a number."""
        if len(words) == 1 and words[0].isdigit():
            return int(words[0])
        total, cur = 0, 0
        for w in words:
            w = w.lower()
            if w in ("and", "a"):
                continue
            if w not in NUMBER_WORDS:
                return None
            v = NUMBER_WORDS[w]
            if w in ("dozen", "score"):  # two dozen is 24: a count of them
                cur = max(cur, 1) * v
            elif v in (100, 1000):
                cur = max(cur, 1) * v
                if v == 1000:
                    total, cur = total + cur, 0
            else:
                cur += v
        return total + cur

    # --- words -----------------------------------------------------------------------------------------------
    def all_words(self) -> set[str]:
        out = set(self.coined.values())
        for section in self.data["lexicon"].values():
            out.update(v for v in section.values() if v not in self.data["lexicon"]["cases"].values())
        return out

    def coin(self, lemma: str) -> str:
        """A word for one the lexicon lacks, from Urun's sounds; always the same for the same word, never one the
        lexicon already uses. Kept in `coined` once learned (urun.py --learn)."""
        lemma = lemma.lower()
        if lemma in self.coined:
            return self.coined[lemma]
        taken = self.all_words()
        s = self.data["sounds"]
        syll = 1 if len(lemma) <= 3 else 2 if len(lemma) <= 7 else 3
        for attempt in range(32):
            rng = _Rng(f"urun/{lemma}/{attempt}")
            w = ""
            for i in range(syll):
                last = i == syll - 1
                if (i == 0 and rng.chance(s["onset_chance"])) or (i > 0 and (not w or w[-1] in VOWELS or rng.chance(s["onset_chance"]))):
                    w += rng.pick(s["onsets"])
                w += rng.pick(s["nuclei"])
                if rng.chance(s["final_coda_chance"] if last else s["coda_chance"]):
                    w += rng.pick(s["codas"])
            w = re.sub(r"(.)\1\1+", r"\1\1", w)
            if len(w) >= 2 and w not in taken:
                self.coined[lemma] = w
                return w
        raise ValueError(f"could not coin a word for {lemma!r}")


class _Rng:
    """A small seeded generator (FNV-1a then xorshift), so a coined word is the same on every machine."""

    def __init__(self, seed: str):
        h = 0xcbf29ce484222325
        for c in seed.encode():
            h = ((h ^ c) * 0x100000001b3) & 0xFFFFFFFFFFFFFFFF
        self.s = h or 1

    def next(self) -> float:
        x = self.s
        x ^= (x << 13) & 0xFFFFFFFFFFFFFFFF
        x ^= x >> 7
        x ^= (x << 17) & 0xFFFFFFFFFFFFFFFF
        self.s = x
        return (x >> 11) / float(1 << 53)

    def chance(self, p: float) -> bool:
        return self.next() < p

    def pick(self, weights: dict[str, float]) -> str:
        total = sum(weights.values())
        r = self.next() * total
        for k, v in weights.items():
            r -= v
            if r < 0:
                return k
        return next(reversed(weights))
