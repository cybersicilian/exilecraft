"""A language's culture as plain data: its classes, register levels, address terms and sayings. Nothing here reads a
network; parse.py fills it from a list file, generate.py adds what the seeds make, register.py applies a level."""
from __future__ import annotations

from dataclasses import asdict, dataclass, field

SEED_KEYS = ("environment", "livelihood", "values", "faith", "hierarchy")
KINDS = ("idiom", "aphorism", "oath", "curse", "insult", "euphemism")
SAYING_SECTIONS = {"idioms": "idiom", "aphorisms": "aphorism", "oaths": ""}
SECTIONS = ("culture", "classes", "registers", "address", *SAYING_SECTIONS)
DOMAINS = ("rule", "war", "kin", "faith", "craft", "trade", "work", "land", "low")
# Which seed each domain draws its motifs from (docs/conlang-culture.md § [classes]).
DOMAIN_SEED = {"rule": "values", "war": "values", "kin": "values", "faith": "faith", "craft": "livelihood",
               "trade": "livelihood", "work": "livelihood", "land": "environment", "low": "environment"}
DEFAULT_CLASSES = (("ruler", 4, ("rule", "war")), ("priest", 3, ("faith",)), ("artisan", 2, ("craft", "trade")),
                   ("commoner", 1, ("work", "kin")), ("outcast", 0, ("low",)))
FLAT_RANKS = {"ruler": 2, "priest": 2, "artisan": 1, "commoner": 1, "outcast": 0}
RULE_KEYS = ("verb", "honorific", "humble", "particle", "vocative")


@dataclass
class Klass:
    name: str
    rank: int
    domains: tuple[str, ...] = ()


@dataclass
class Level:
    """One register level: when it is used and what it changes. Affixes in the list's -x / x- / +x / x+ notation."""
    name: str
    when: str = "any"                                       # above [N] | equal | below [N] | any
    pronouns: dict[str, str] = field(default_factory=dict)  # english pronoun -> native word at this level
    words: dict[str, str] = field(default_factory=dict)     # english lemma -> native word at this level
    verb: str = ""
    honorific: str = ""
    humble: str = ""
    particle: str = ""
    vocative: bool = False
    title: str = ""                                         # filled by Culture.level: the listener's title
    generated: bool = False

    def holds(self, gap: int) -> bool:
        parts = self.when.split()
        n = int(parts[1]) if len(parts) > 1 else 1
        return {"above": gap >= n, "below": gap <= -n, "equal": gap == 0}.get(parts[0], True)

    @property
    def key(self) -> str:
        return f"{self.name}:{sorted(self.pronouns.items())}:{sorted(self.words.items())}"


@dataclass
class Saying:
    """An idiom, aphorism, oath, curse, insult or euphemism, or an address term (kind 'address')."""
    kind: str
    native: str
    literal: str
    meaning: str = ""
    classes: tuple[str, ...] = ("all",)
    english: tuple[str, ...] = ()
    key: str = ""               # address terms: title.warchief, greet.plain ...
    generated: bool = False

    def said_by(self, klass: str) -> bool:
        return "all" in self.classes or klass in self.classes


@dataclass
class Culture:
    seeds: dict[str, list[str]] = field(default_factory=dict)
    options: dict[str, str] = field(default_factory=dict)       # generate, per_class
    classes: list[Klass] = field(default_factory=list)
    levels: list[Level] = field(default_factory=list)
    pairs: dict[tuple[str, str], str] = field(default_factory=dict)
    address: list[Saying] = field(default_factory=list)
    sayings: list[Saying] = field(default_factory=list)
    source: str = ""            # the culture sections of the list, verbatim (the .conlang keeps this)
    problems: list[str] = field(default_factory=list)

    @property
    def empty(self) -> bool:
        return not (self.seeds or self.classes or self.levels or self.address or self.sayings)

    def klass(self, name: str) -> Klass | None:
        return next((k for k in self.classes if k.name == name.lower()), None)

    def term(self, key: str) -> Saying | None:
        return next((a for a in self.address if a.key == key), None)

    def level(self, speaker: str, listener: str) -> Level | None:
        """The level a speaker of one class uses to a listener of another; None when there is no culture."""
        if not self.levels:
            return None
        sp, li = self.klass(speaker), self.klass(listener)
        if sp is None or li is None:
            missing = speaker if sp is None else listener
            raise ValueError(f"no class {missing!r}; the classes are {', '.join(k.name for k in self.classes)}")
        name = self.pairs.get((sp.name, li.name))
        lvl = next((lv for lv in self.levels if lv.name == name), None) if name else None
        lvl = lvl or next((lv for lv in self.levels if lv.holds(li.rank - sp.rank)), self.levels[-1])
        title = self.term(f"title.{li.name}")
        return Level(**{**asdict(lvl), "title": title.native if title else ""})

    def saying(self, english: str) -> Saying | None:
        """The native line for an English sentence that is a known saying: its English idiom, literal or meaning."""
        want = _norm(english)
        for s in self.sayings + [a for a in self.address if a.literal]:
            if want in {_norm(e) for e in (*s.english, s.literal, s.meaning) if e}:
                return s
        return None

    def reading(self, native: str) -> Saying | None:
        want = _norm(native)
        return next((s for s in self.sayings + self.address if _norm(s.native) == want), None)

    def to_json(self) -> dict:
        return {"seeds": self.seeds, "options": self.options, "classes": [asdict(k) for k in self.classes],
                "levels": [asdict(lv) for lv in self.levels],
                "pairs": [{"speaker": a, "listener": b, "level": lv} for (a, b), lv in self.pairs.items()],
                "address": [asdict(a) for a in self.address], "sayings": [asdict(s) for s in self.sayings]}

    @classmethod
    def from_json(cls, d: dict) -> "Culture":
        say = lambda x: Saying(**{**x, "classes": tuple(x["classes"]), "english": tuple(x["english"])})  # noqa: E731
        return cls(d.get("seeds", {}), d.get("options", {}),
                   [Klass(k["name"], k["rank"], tuple(k["domains"])) for k in d.get("classes", [])],
                   [Level(**lv) for lv in d.get("levels", [])],
                   {(p["speaker"], p["listener"]): p["level"] for p in d.get("pairs", [])},
                   [say(a) for a in d.get("address", [])], [say(s) for s in d.get("sayings", [])])


def _norm(text: str) -> str:
    return " ".join("".join(c for c in text.lower() if c.isalnum() or c.isspace() or c in "-'").split())
