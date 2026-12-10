"""A language, as data: its grammar choices, endings, numbers, sounds and words. Everything the compiler needs to
write a translator's weights comes from here; nothing about any one language is in the code.

Two ways in:
  - JSON (the canonical form; `Spec.save` writes it), and
  - a vocabulary list, one word a line, which is what a person writes:

        # name: Brennic
        # order: SVO                 (S subject, V verb, O object, X places and adverbs)
        # np: det num adj N of       (of owner num N adj det, in the order said)
        # plural: -en                (-x suffix, x- prefix, +x particle after, x+ particle before)
        # case.acc: -t
        oak = dru (noun)
        [verbs]
        plant = sev
        [prepositions]
        in = @loc                    (@case: the preposition becomes that case's ending)
        under = sab

Anything left out gets a plain default (no ending, no case) and is listed by `needs()`, so it can be asked for."""
from __future__ import annotations

import csv
import io
import json
import re
from dataclasses import dataclass, field
from pathlib import Path

from english import CLOSED

SECTIONS = ("nouns", "verbs", "adjectives", "adverbs", "pronouns", "determiners", "conjunctions", "prepositions")
POS_SECTION = {"noun": "nouns", "n": "nouns", "verb": "verbs", "v": "verbs", "adj": "adjectives", "a": "adjectives",
               "adjective": "adjectives", "adv": "adverbs", "adverb": "adverbs", "pron": "pronouns",
               "pronoun": "pronouns", "det": "determiners", "determiner": "determiners", "conj": "conjunctions",
               "conjunction": "conjunctions", "prep": "prepositions", "preposition": "prepositions",
               "adp": "prepositions", "postposition": "prepositions"}
AFFIXES = ("plural", "past", "future", "imperative", "participle", "gerund", "comparative", "superlative", "adverb",
           "ordinal", "negative", "dual")
ASPECTS = ("progressive", "perfect")              # aspect.X: an ending on the main verb ("was building", "has built")
EVIDENTIALS = ("direct", "inferred", "reported")  # evidential.X: an ending on the finite word, cued by an adverb
NP_PARTS = ("of", "owner", "num", "N", "adj", "det")   # and "art", optional: where an article word stands
ARTICLES = ("definite", "indefinite")
PERSONS = ["none", "1sg", "2sg", "3sg", "1pl", "2pl", "3pl", "1du", "2du", "3du"]  # a dual falls back to the plural
ROLES = ("object", "possessor", "time", "recipient", "complement")
DEFAULT_GRAMMAR = {
    "order": "SVOX", "np": ["det", "owner", "num", "adj", "N", "of"], "adposition": "pre", "case_on": "phrase_end",
    "verb_group": ["mod", "cop", "V"], "plural_with_count": True, "affixes": {}, "cases": {},
    "roles": {"object": "acc", "possessor": "gen", "time": "loc", "recipient": "all"},
    "copula": {"present": "", "past": "", "future": ""}, "modals": {}, "question": {"word": "", "at": "end"},
    "article": {"definite": "", "indefinite": ""}, "families": True,
    "person": {}, "pro_drop": False, "complement": {"at": "end", "mark": ""},
    "aspect": {"progressive": "", "perfect": ""}, "evidential": {"direct": "", "inferred": "", "reported": ""},
    "object": {"complement": "after"},  # "left the hazel long": the adjective after the object, or in its phrase
    "wh": {"at": "in_situ"},  # "what did the king build?": the question word where its answer goes, or first
    "relative": {"place": "after", "mark": ""},  # "the king who built the hall": the clause after or before its
    # noun; the relative pronoun is dropped, the clause marked by `mark` on its edge word (a word, an ending or none)
    "gender": {"classes": [], "default": "", "marks": {}, "endings": {}, "agree": ["adj", "det", "art"],
               "on_noun": False},
    "sandhi": {"link": "", "glide": ""}, "numbers": {"base": 10, "digits": [], "places": [], "zero": "", "join": " "},
}
DEFAULT_SOUNDS = {"onsets": {"k": 3, "t": 3, "r": 3, "n": 3, "m": 2, "s": 2, "l": 2, "d": 2, "v": 1, "th": 1},
                  "nuclei": {"a": 4, "e": 3, "i": 2, "o": 3, "u": 2}, "codas": {"n": 3, "r": 2, "l": 2, "s": 1, "th": 1},
                  "onset_chance": 0.8, "coda_chance": 0.3, "final_coda_chance": 0.5}
VOWELS = set("aeiouy")
# The words a translator leans on most: asked for first. Closed classes come from english.CLOSED.
CORE = {
    "nouns": ["person", "man", "woman", "child", "name", "god", "king", "house", "road", "water", "fire", "stone",
              "tree", "wood", "earth", "sky", "sun", "moon", "star", "day", "night", "year", "hand", "eye", "head",
              "heart", "blood", "bone", "word", "door", "hall", "city", "war", "death", "life", "gold", "iron"],
    "verbs": ["be", "have", "go", "come", "see", "know", "say", "make", "give", "take", "build", "die", "live",
              "fight", "kill", "find", "hold", "keep", "speak", "fall", "rise", "sleep", "eat", "drink", "write"],
    "adjectives": ["good", "bad", "old", "new", "great", "small", "long", "dark", "bright", "cold", "hot", "deep",
                   "high", "first", "last", "true", "dead", "holy"],
}


@dataclass
class Spec:
    name: str
    grammar: dict
    lexicon: dict[str, dict[str, str]]
    sounds: dict | None = None
    names: dict[str, str] = field(default_factory=dict)
    coined: dict[str, str] = field(default_factory=dict)
    examples: list[dict[str, str]] = field(default_factory=list)
    seed: str = ""
    genders: dict[str, str] = field(default_factory=dict)   # english lemma -> gender class, where the list says
    structure: list[dict[str, str]] = field(default_factory=list)  # [structure]: {"en", "mock"} (structure.py)
    # sections beyond the spec's own fields, by KIND (culture, script, dialect provenance, ...): what a list's
    # claimed lines parse to (sections/: parse) or what a .conlang stored (sections/: load). Not in to_json.
    extra: dict[str, object] = field(default_factory=dict)

    def __post_init__(self):
        g = json.loads(json.dumps(DEFAULT_GRAMMAR))
        for k, v in self.grammar.items():
            g[k] = {**g[k], **v} if isinstance(g.get(k), dict) and isinstance(v, dict) else v
        self.grammar = g
        for s in SECTIONS:
            self.lexicon.setdefault(s, {})
        self.seed = self.seed or self.name.lower()
        validate(self)

    # --- reading -----------------------------------------------------------------------------------------------
    @classmethod
    def load(cls, path: Path) -> "Spec":
        text = path.read_text(encoding="utf-8")
        if path.suffix == ".json":
            return cls.from_json(json.loads(text))
        if path.suffix == ".csv":
            return cls.from_csv(text, path.stem)
        return cls.from_list(text, path.stem)

    @classmethod
    def from_json(cls, d: dict) -> "Spec":
        return cls(d["name"], d.get("grammar", {}), d.get("lexicon", {}), d.get("sounds"), d.get("names", {}),
                   d.get("coined", {}), d.get("examples", []), d.get("seed", ""), d.get("genders", {}),
                   d.get("structure", []))

    @classmethod
    def from_csv(cls, text: str, name: str) -> "Spec":
        lex: dict[str, dict[str, str]] = {}
        for row in csv.reader(io.StringIO(text)):
            if len(row) >= 2 and row[0].strip() and not row[0].startswith("#") and row[0].lower() != "english":
                _add(lex, row[0], row[1], row[2] if len(row) > 2 else "")
        return cls(name, {}, lex)

    @classmethod
    def from_list(cls, text: str, name: str) -> "Spec":
        grammar: dict = {}
        lex: dict[str, dict[str, str]] = {}
        names: dict[str, str] = {}
        examples: list[dict[str, str]] = []
        structure: list[dict[str, str]] = []
        genders: dict[str, str] = {}
        coined: dict[str, str] = {}
        seed, sounds = "", None
        section = ""
        import sections  # a [section] or header key this reader doesn't own goes to the section module that does
        claimed: dict[str, list[str]] = {}
        owner = None
        for raw in text.splitlines():
            line = raw.strip()
            m = re.match(r"\[(\w+)\]$", line)
            if m:
                section = m.group(1).lower()
                owner = sections.owner_of_head(section)
                if owner:
                    claimed.setdefault(owner.kind, []).append(raw)
                continue
            if owner:  # every line of a claimed block, as written, up to the next [section]
                claimed[owner.kind].append(raw)
                continue
            if not line:
                continue
            m = re.match(r"#\s*([\w.]+)\s*:\s*(.*)$", line)
            if m:
                key, val = m.group(1).lower(), m.group(2).split("(")[0].strip()
                by = sections.owner_of_key(key) if key != "name" else None
                if by:
                    claimed.setdefault(by.kind, []).append(raw)
                elif key == "name":
                    name = val
                elif key == "seed":  # the coinage seed and sound weights (to_list writes them)
                    seed = val
                elif key == "sounds":
                    sounds = json.loads(m.group(2))
                else:
                    _header(grammar, key, val)
                continue
            if line.startswith("#"):
                continue
            if section == "examples" and "=>" in line:
                en, out = line.split("=>", 1)
                examples.append({"en": en.strip(), "out": out.strip()})
                continue
            if section == "structure":  # an English sentence and its mock-up in the language's order
                if "=>" in line:
                    en, mock = line.split("=>", 1)
                    structure.append({"en": en.strip(), "mock": mock.strip()})
                continue
            if "=" not in line:
                continue
            eng, rest = (x.strip() for x in line.split("=", 1))
            if section == "names":
                names[eng] = rest
                continue
            if section == "coined":
                coined[eng.lower()] = rest
                continue
            m = re.match(r"(.*?)\s*(?:\(([\w ,]+)\))?\s*$", rest)
            tags = [t for t in re.split(r"[ ,]+", m.group(2) or "") if t]
            pos = next((t for t in tags if t.lower() in POS_SECTION or t.lower() in SECTIONS), section)
            for t in tags:  # anything else in the brackets is the word's gender: "queen = reine (f)"
                if t.lower() not in POS_SECTION and t.lower() not in SECTIONS:
                    genders[eng.lower()] = t
            _add(lex, eng, m.group(1), pos)
        return cls(name, grammar, lex, sounds, names, coined, examples, seed, genders, structure,
                   sections.parse_claimed(claimed))

    def to_json(self) -> dict:
        return {"name": self.name, "seed": self.seed, "grammar": self.grammar, "sounds": self.sounds,
                "lexicon": self.lexicon, "names": self.names, "coined": self.coined, "examples": self.examples,
                "genders": self.genders, "structure": self.structure}

    def to_list(self) -> str:
        """The spec as a vocabulary list from_list reads back to the same spec (grammar written where it differs
        from the defaults; sections in spec.extra written by their module's `render`, when it has one)."""
        return to_list(self)

    def save(self, path: Path) -> None:
        path.write_text(json.dumps(self.to_json(), indent=1, ensure_ascii=False) + "\n", encoding="utf-8")

    # --- lookups -----------------------------------------------------------------------------------------------
    @property
    def g(self) -> dict:
        return self.grammar

    def lex(self, section: str) -> dict[str, str]:
        return self.lexicon.get(section, {})

    def prep_case(self, prep: str) -> str | None:
        v = self.lex("prepositions").get(prep, "")
        return v[1:] if v.startswith("@") else None

    def prep_word(self, prep: str) -> str | None:
        v = self.lex("prepositions").get(prep, "")
        return v if v and not v.startswith("@") else None

    def known(self, section: str, lemma: str) -> bool:
        """For the English analyser: is this lemma a word of that class (the language's own or English's)."""
        if section == "adpositions":
            section = "prepositions"
        return lemma in self.lex(section)

    def article(self, kind: str, gender: str = "") -> tuple[str, str]:
        """("word", w) for an article said as its own word, ("affix", a) for one joined to the phrase, ("", "")
        for none. kind: definite or indefinite; a gender picks its own form (article.definite.f) when there is one."""
        v = self.g["article"].get(f"{kind}.{gender}", "") if gender else ""
        v = v or self.g["article"].get(kind, "")
        if not v:
            return "", ""
        return ("affix", v) if re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", v) else ("word", v)

    def relative_mark(self) -> str:
        """relative.mark in affix notation: x+ or x- on the relative clause's first word, +x or -x on its last. A bare
        word is a particle on the edge beside the noun: before the clause's first word when the clause follows its
        noun (after), after its last when it goes before (before)."""
        m = self.g["relative"]["mark"]
        if not m or m[0] in "+-" or m[-1] in "+-":
            return m
        return m + "+" if self.g["relative"]["place"] == "after" else "+" + m

    def np_template(self) -> list[str]:
        """The noun-phrase order with an `art` place when an article is a word: where `np` puts it, or else beside
        det on det's far side from the noun ("all the kings", "kings the all")."""
        np_ = list(self.g["np"])
        if "art" in np_ or not any(self.article(k)[0] == "word" for k in ARTICLES):
            return np_
        d, n = np_.index("det"), np_.index("N")
        np_.insert(d if d < n else d + 1, "art")
        return np_

    def gender_classes(self) -> list[str]:
        """Gender one-hot: 'none' first, then the classes."""
        return ["none"] + list(self.g["gender"]["classes"])

    def gender_of(self, lemma: str, word: str = "") -> str:
        """A noun's (or pronoun's) gender: the list's, else by the word's ending, else the default; 'none' in a
        language without genders."""
        gd = self.g["gender"]
        if not gd["classes"]:
            return "none"
        if lemma in self.genders:
            return self.genders[lemma]
        for end, cls in sorted(gd["endings"].items(), key=lambda kv: -len(kv[0])):
            if word and word.endswith(end):
                return cls
        return gd["default"] or "none"

    def cases(self) -> list[str]:
        """Case names in a fixed order, 'none' first: the network's case one-hot."""
        return ["none"] + sorted(self.g["cases"])

    def role(self, role: str) -> str:
        c = self.g["roles"].get(role, "")
        return c if c in self.g["cases"] else "none"

    def all_words(self) -> set[str]:
        out = set(self.coined.values())
        for sec in self.lexicon.values():
            out.update(v for v in sec.values() if not v.startswith("@"))
        return out


def _add(lex: dict[str, dict[str, str]], eng: str, word: str, pos: str) -> None:
    from english import guess_pos
    eng, word, pos = eng.strip().lower(), word.strip(), pos.strip().lower()
    if not eng or not word:
        return
    sec = POS_SECTION.get(pos) or (pos if pos in SECTIONS else "")
    if not sec:
        sec = next((s for s, c in (("pronouns", CLOSED["pronouns"]), ("determiners", CLOSED["determiners"]),
                                   ("prepositions", CLOSED["adpositions"]), ("conjunctions", CLOSED["conjunctions"]),
                                   ("adverbs", CLOSED["adverbs"])) if eng in c), POS_SECTION[guess_pos(eng)])
    lex.setdefault(sec, {})[eng] = word


def _header(g: dict, key: str, val: str) -> None:
    lists = {"np", "verb_group", "digits", "places"}
    gd = g.setdefault("gender", {})
    if key == "genders":
        gd["classes"] = val.split()
        return
    if key == "agree":
        gd["agree"] = val.split()
        return
    if key == "gender_on_noun":
        gd["on_noun"] = val.lower() in ("yes", "true", "1")
        return
    if key.startswith("gender."):
        sub = key.split(".", 1)[1]
        if sub == "default":
            gd["default"] = val
        elif sub.startswith("ending."):
            gd.setdefault("endings", {})[sub.split(".", 1)[1]] = val
        else:
            gd.setdefault("marks", {})[sub] = val
        return
    if key in ("order", "adposition", "case_on"):
        g[key] = val.replace(" ", "") if key == "order" else val
    elif key in lists:
        g.setdefault("numbers", {}) if key in ("digits", "places") else None
        target = g["numbers"] if key in ("digits", "places") else g
        target[key] = [("" if x == "_" else x) for x in val.split()]
    elif key in ("plural_with_count", "pro_drop", "families"):
        g[key] = val.lower() in ("yes", "true", "1")
    elif key in AFFIXES:
        g.setdefault("affixes", {})[key] = val
    elif key in ("base", "zero", "join"):
        g.setdefault("numbers", {})[key] = int(val) if key == "base" else ("" if val == "_" else val)
    elif key in ("link", "glide"):
        g.setdefault("sandhi", {})[key] = val
    elif key in ("complement", "complementizer"):
        g.setdefault("complement", {"at": "end", "mark": ""})["at" if key == "complement" else "mark"] = val
    elif key == "question":
        g["question"] = {"word": val.split()[0], "at": val.split()[1] if len(val.split()) > 1 else "end"}
    elif "." in key:
        group, sub = key.split(".", 1)
        group = {"case": "cases", "role": "roles", "modal": "modals"}.get(group, group)
        g.setdefault(group, {})[sub] = val
    else:
        raise ValueError(f"unknown grammar line: # {key}: {val}")


def validate(s: Spec) -> None:
    g = s.g
    if sorted(g["order"]) != sorted("SVOX"):
        raise ValueError(f"order must use S, V, O and X once each, not {g['order']!r}")
    if sorted(p for p in g["np"] if p != "art") != sorted(NP_PARTS) or g["np"].count("art") > 1:
        raise ValueError(f"np must order {' '.join(NP_PARTS)} (and art, if you like), each once: {g['np']}")
    nb = g["numbers"]
    if nb.get("digits") and len(nb["digits"]) != nb.get("base", 10):
        raise ValueError(f"digits: base {nb.get('base', 10)} needs {nb.get('base', 10)} digits (zero first, _ for "
                         f"none), not {len(nb['digits'])}")
    gd = g["gender"]
    classes = gd["classes"]
    for name, cls in [("default", gd["default"])] + [(f"ending.{e}", c) for e, c in gd["endings"].items()] + \
            [(f"gender of {w}", c) for w, c in s.genders.items()]:
        if cls and cls not in classes:
            raise ValueError(f"{name}: {cls!r} is not one of the genders ({' '.join(classes) or 'none declared'})")
    for cls, v in gd["marks"].items():
        if cls not in classes or (v and not re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", v)):
            raise ValueError(f"gender.{cls}: {v!r} (a declared gender, marked as -x, x-, +x or x+)")
    cm = g["complement"]
    if cm["at"] not in ("S", "X", "O", "V", "end") or \
            (cm["mark"] and not re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", cm["mark"])):
        raise ValueError(f"complement: S, X, O, V (just before that part of the main clause) or end, not "
                         f"{cm['at']!r}; complementizer marked as -x, x-, +x or x+, not {cm['mark']!r}")
    for k, v in g["person"].items():
        pn, _, cls = k.partition(".")
        if pn not in PERSONS[1:] or (cls and cls not in classes) or (v and not re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", v)):
            raise ValueError(f"person.{k}: {v!r} (1sg 2sg 3sg 1pl 2pl 3pl, optionally .gender, marked as -x, x-, +x or x+)")
    if g["object"].get("complement") not in ("after", "phrase") or set(g["object"]) - {"complement"}:
        raise ValueError(f"object.complement: after (its own word after the object) or phrase (inside the object's "
                         f"phrase, like an adjective of its noun), not {g['object'].get('complement')!r}")
    if g["wh"].get("at") not in ("in_situ", "front") or set(g["wh"]) - {"at"}:
        raise ValueError(f"wh.at: in_situ (the question word where its answer would go) or front (first in its "
                         f"clause), not {g['wh'].get('at')!r}")
    rl = g["relative"]
    if rl.get("place") not in ("after", "before") or set(rl) - {"place", "mark"} or \
            not re.fullmatch(r"|-\S+|\S+-|\+\S+|\S+\+|[^\s+-]+", rl.get("mark", "")):
        raise ValueError(f"relative.place: after or before (the clause after or before its noun), not "
                         f"{rl.get('place')!r}; relative.mark: a word, an ending as -x, x-, +x or x+, or none, not "
                         f"{rl.get('mark')!r}")
    for group, names in (("aspect", ASPECTS), ("evidential", EVIDENTIALS)):
        for k, v in g[group].items():
            if k not in names or (v and not re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", v)):
                raise ValueError(f"{group}.{k}: {v!r} ({' '.join(names)}, marked as -x, x-, +x or x+)")
    if any(a not in ("adj", "det", "art", "num") for a in gd["agree"]):
        raise ValueError(f"agree lists adj, det, art, num: {gd['agree']}")
    for k, v in g["article"].items():
        if k.split(".")[0] not in ARTICLES or (k.count(".") and k.split(".", 1)[1] not in classes) or (v and not re.fullmatch(r"[^\s+-]+|-\S+|\S+-|\+\S+|\S+\+", v)):
            raise ValueError(f"article.{k}: {v!r} (a word, or an ending as -x, x-, +x, x+)")
    if g["adposition"] not in ("pre", "post") or g["case_on"] not in ("phrase_end", "head"):
        raise ValueError("adposition is pre or post; case_on is phrase_end or head")
    if sorted(g["verb_group"]) != ["V", "cop", "mod"]:
        raise ValueError("verb_group orders V, cop and mod")
    for k, v in list(g["affixes"].items()) + list(g["cases"].items()):
        if v and not re.fullmatch(r"-\S+|\S+-|\+\S+|\S+\+", v):
            raise ValueError(f"{k}: write an ending as -x, a prefix as x-, a particle as +x (after) or x+ (before)")
    for prep, v in s.lex("prepositions").items():
        if v.startswith("@") and v[1:] not in g["cases"]:
            raise ValueError(f"{prep} = {v}: no case called {v[1:]!r} (add # case.{v[1:]}: -x)")


def needs(s: Spec, text: str = "", core: bool = True) -> list[tuple[str, list[str]]]:
    """What the language still lacks, most useful first: grammar, the closed classes every sentence uses, then
    core words and the words of `text`. Each item: (group, [english words or grammar keys])."""
    from english import TOKEN, classify, join_numbers
    out: list[tuple[str, list[str]]] = []
    g = s.g
    gram = [a for a in ("plural", "past", "future", "negative") if not g["affixes"].get(a)]
    gram += [f"copula.{k}" for k in ("past", "future") if not g["copula"].get(k)]
    gram += [f"modal.{k}" for k in ("can", "must") if not g["modals"].get(k)]
    if not g["numbers"].get("digits"):
        gram.append("digits")
    if gram:
        out.append(("grammar", gram))
    for sec, words in (("pronouns", ["i", "me", "my", "we", "us", "our", "you", "your", "he", "him", "his", "she",
                                     "her", "it", "its", "they", "them", "their", "this", "that", "these", "those",
                                     "who", "what"]),
                       ("determiners", ["all", "every", "each", "many", "some", "no", "other"]),
                       ("conjunctions", ["and", "but", "or", "if", "when", "because", "so", "until", "that"]),
                       ("prepositions", ["of", "in", "at", "on", "to", "into", "from", "with", "by", "for", "under",
                                         "over", "beside", "before", "after", "through", "near", "beyond"])):
        missing = [w for w in words if w not in s.lex(sec)]
        if missing:
            out.append((sec, missing))
    if text:
        seen: list[str] = []
        for sent in re.split(r"(?<=[.!?;:])\s+|\n+", text):
            raw = TOKEN.findall(sent)
            ws = join_numbers([classify(t, i == 0, s.known) for i, t in enumerate(raw) if re.match(r"[A-Za-z]", t)])
            for w in ws:
                if w.pos & {"name", "num", "art", "aux"} or w.low in s.names:
                    continue
                if not any(w.lemma in s.lex(sec) for sec in SECTIONS) and w.lemma not in seen:
                    seen.append(w.lemma)
        if seen:
            out.append(("words in the text", seen))
    if core:
        for sec, words in CORE.items():
            missing = [w for w in words if w not in s.lex(sec) and w not in ("be", "have")]
            if missing:
                out.append((f"core {sec}", missing))
    return out


# --- writing a list (the inverse of from_list) ---------------------------------------------------------------------
_ALIAS = {"cases": "case", "roles": "role", "modals": "modal"}


def _grammar_lines(g: dict) -> list[str]:
    d = DEFAULT_GRAMMAR
    out: list[str] = []

    def put(key: str, val: str) -> None:
        out.append(f"# {key}: {val}")

    def words(xs: list[str]) -> str:
        return " ".join(x or "_" for x in xs)
    for k in ("order", "adposition", "case_on"):
        if g[k] != d[k]:
            put(k, g[k])
    for k in ("np", "verb_group"):
        if g[k] != d[k]:
            put(k, words(g[k]))
    for k in ("plural_with_count", "pro_drop", "families"):
        if g.get(k, d.get(k)) != d.get(k):
            put(k, "yes" if g[k] else "no")
    for k, v in g["affixes"].items():
        put(k, v)
    q = g["question"]
    if q["word"]:  # (a question with no word has no line: `at` alone means nothing)
        put("question", f"{q['word']} {q['at']}")
    cm = g["complement"]
    if cm["at"] != d["complement"]["at"]:
        put("complement", cm["at"])
    if cm["mark"]:
        put("complementizer", cm["mark"])
    gd, gd0 = g["gender"], d["gender"]
    if gd["classes"]:
        put("genders", " ".join(gd["classes"]))
    if gd["agree"] != gd0["agree"]:
        put("agree", " ".join(gd["agree"]))
    if gd["on_noun"] != gd0["on_noun"]:
        put("gender_on_noun", "yes" if gd["on_noun"] else "no")
    if gd["default"]:
        put("gender.default", gd["default"])
    for e, c in gd["endings"].items():
        put(f"gender.ending.{e}", c)
    for c, v in gd["marks"].items():
        put(f"gender.{c}", v)
    for k in ("link", "glide"):
        if g["sandhi"].get(k):
            put(k, g["sandhi"][k])
    nb, nb0 = g["numbers"], d["numbers"]
    if nb.get("base", 10) != nb0["base"]:
        put("base", str(nb["base"]))
    for k in ("digits", "places"):
        if nb.get(k):
            put(k, words(nb[k]))
    for k in ("zero", "join"):
        if nb.get(k, nb0[k]) != nb0[k]:
            put(k, nb[k] or "_")
    done = {"order", "adposition", "case_on", "np", "verb_group", "plural_with_count", "pro_drop", "families",
            "affixes", "question", "complement", "gender", "sandhi", "numbers"}
    for k, v in g.items():  # cases, roles, modals, copula, article, person, and any group a line made (script.*)
        if k in done or not isinstance(v, dict):
            continue
        for sub, x in v.items():
            if x != (d.get(k) or {}).get(sub) and not isinstance(x, dict):
                put(f"{_ALIAS.get(k, k)}.{sub}", str(x))
    return out


def to_list(s: Spec) -> str:
    lines = [f"# name: {s.name}"]
    if s.seed != s.name.lower():
        lines.append(f"# seed: {s.seed}")
    if s.sounds is not None:
        lines.append("# sounds: " + json.dumps(s.sounds, ensure_ascii=False))
    lines += _grammar_lines(s.grammar)
    for sec in list(SECTIONS) + [x for x in s.lexicon if x not in SECTIONS]:
        ws = s.lexicon.get(sec) or {}
        if ws:
            lines.append(f"[{sec}]")
            lines += [f"{en} = {w}" + (f" ({s.genders[en]})" if en in s.genders else "") for en, w in ws.items()]
    for head, rows in (("names", s.names), ("coined", s.coined)):
        if rows:
            lines.append(f"[{head}]")
            lines += [f"{en} = {w}" for en, w in rows.items()]
    for head, rows, k in (("examples", s.examples, "out"), ("structure", s.structure, "mock")):
        if rows:
            lines.append(f"[{head}]")
            lines += [f"{r['en']} => {r.get(k, '')}" for r in rows]
    import sections
    for kind, obj in s.extra.items():
        sec = sections.get(kind)
        text = sec.render(obj) if sec else ""
        if text:
            lines += text.rstrip("\n").splitlines()
    return "\n".join(lines) + "\n"
