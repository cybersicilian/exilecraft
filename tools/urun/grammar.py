"""English into Urun (docs/urun.md): each sentence is cut into clauses, each clause into its subject, verb and the
phrases round them, and set down in Urun's order: subject, places, object, verb (SOV), case endings on the last word
of each phrase, adjectives after their noun, numbers in twelves before it.

The parser is made for plain written sentences, the pack's voice (docs/feedback.md § Plain words). Every word out
carries its gloss (`oak-PL-ACC`) and its English lemma, which the game uses to show the words a reader knows."""
from __future__ import annotations

import re
from dataclasses import dataclass, field

from lang import IRREGULAR_PART, IRREGULAR_PAST, MULTIPLIERS, NUMBER_WORDS, ORDINAL_WORDS, Urun

BE = {"am", "is", "are", "was", "were", "be", "been", "being"}
HAVE = {"has", "have", "had"}
DO = {"do", "does", "did"}
FUTURE = {"will", "shall", "would"}
MODAL = {"can": "pa", "could": "pa", "must": "tel", "should": "tel", "may": "pa", "might": "pa"}
NEG = {"not", "never", "n't"}
ARTICLES = {"the", "a", "an"}
REPORT = {"say", "tell", "know", "think", "hope", "fear", "remember", "forget", "hear", "learn", "write", "dream"}
TIME = {"year", "day", "night", "spring", "summer", "autumn", "winter", "morning", "evening", "dawn", "dusk",
        "season", "month", "time"}
TOKEN = re.compile(r"\u0001\d+\u0001|[A-Za-z]+(?:'[A-Za-z]+)?|\d+|[^\sA-Za-z\d]")


@dataclass
class Tok:
    urun: str
    gloss: str = ""
    lemma: str = ""  # the English word it stands for ("" for endings-only and punctuation)


@dataclass
class Word:
    text: str           # as written
    low: str
    lemma: str
    pos: set[str]       # noun verb adj adv pron det num name prep conj aux
    feats: set[str] = field(default_factory=set)  # past part ing pl gen cmp sup 3s
    value: int | None = None
    name: str | None = None  # an Urun name standing for a phrase


class Translator:
    def __init__(self, urun: Urun | None = None):
        self.u = urun or Urun.load()
        self.unknown: set[str] = set()

    # --- words -----------------------------------------------------------------------------------------------
    def classify(self, text: str, first: bool) -> Word:
        low = text.lower()
        w = Word(text, low, low, set())
        L = self.u.lex
        if low.isdigit():
            w.pos, w.value = {"num"}, int(low)
            return w
        if low in NUMBER_WORDS:
            w.pos, w.value = {"num"}, NUMBER_WORDS[low]
        if low in ORDINAL_WORDS:
            w.pos.add("adj"); w.feats.add("ord"); w.value = ORDINAL_WORDS[low]
        if low in ARTICLES:
            w.pos.add("art")
        for sec, tag in (("pronouns", "pron"), ("determiners", "det"), ("conjunctions", "conj"),
                         ("postpositions", "prep"), ("cases", "prep"), ("adverbs", "adv")):
            if low in L(sec):
                w.pos.add(tag)
        if low in BE | HAVE | DO | FUTURE | MODAL.keys() | NEG:
            w.pos.add("aux")
        if low in IRREGULAR_PAST:
            w.pos.add("verb"); w.lemma = IRREGULAR_PAST[low]; w.feats |= {"past", "part"}
        if low in IRREGULAR_PART:
            w.pos.add("verb"); w.lemma = IRREGULAR_PART[low]; w.feats.add("part")
        for sec, tag in (("nouns", "noun"), ("verbs", "verb"), ("adjectives", "adj")):
            if low in L(sec):
                w.pos.add(tag)
        if not (w.pos - {"aux"}) or (w.pos <= {"noun", "verb", "adj"} and "verb" not in w.pos):
            self._inflected(w)
        if not w.pos:
            if text[0].isupper() and not (first and low in self.u.coined):  # a coined word may open a sentence
                w.pos.add("name")
                if low.endswith(("'s", "s'")):  # "Einhar's oak": a name owns in the genitive (Einharun ruk)
                    w.feats.add("gen")
                self.unknown.discard(low)
                return w
            elif low.endswith("ly"):
                w.pos.add("adv"); w.lemma = low[:-2]
            elif low.endswith("ed"):
                w.pos.add("verb"); w.feats |= {"past", "part"}; w.lemma = _strip_ed(low)
            elif low.endswith("ing"):
                w.pos.add("verb"); w.feats.add("ing"); w.lemma = _strip_ing(low)
            else:
                w.pos.add("noun")
                if low.endswith("s") and not low.endswith("ss") and len(low) > 3:
                    w.lemma = low[:-1]; w.feats.add("pl")
            self.unknown.add(w.lemma)
        if text[0].isupper() and not first and "name" not in w.pos and not w.pos & {"pron"} and low != "i":
            if not any(low in L(s) for s in ("nouns", "verbs", "adjectives")) and w.lemma == low:
                w.pos, w.feats = {"name"}, set()
                self.unknown.discard(low)
        return w

    def _inflected(self, w: Word):
        L, low = self.u.lex, w.low
        tries: list[tuple[str, set[str], str]] = []
        if low.endswith("'s"):
            tries.append((low[:-2], {"gen"}, "noun"))
        if low.endswith("ies"):
            tries += [(low[:-3] + "y", {"pl"}, "noun"), (low[:-3] + "y", {"3s"}, "verb")]
        if low.endswith("es"):
            tries += [(low[:-2], {"pl"}, "noun"), (low[:-2], {"3s"}, "verb")]
        if low.endswith("s") and not low.endswith("ss"):
            tries += [(low[:-1], {"pl"}, "noun"), (low[:-1], {"3s"}, "verb")]
        if low.endswith("ied"):
            tries.append((low[:-3] + "y", {"past", "part"}, "verb"))
        if low.endswith("ed"):
            for base in (low[:-2], low[:-1], low[:-3]):
                tries.append((base, {"past", "part"}, "verb"))
            tries.append((low[:-1], {"part"}, "adj"))
        if low.endswith("ing"):
            for base in (low[:-3], low[:-3] + "e", low[:-4]):
                tries.append((base, {"ing"}, "verb"))
        if low.endswith("er"):
            tries += [(low[:-2], {"cmp"}, "adj"), (low[:-1], {"cmp"}, "adj"), (low[:-3], {"cmp"}, "adj")]
        if low.endswith("est"):
            tries += [(low[:-3], {"sup"}, "adj"), (low[:-2], {"sup"}, "adj"), (low[:-4], {"sup"}, "adj")]
        if low.endswith("ly"):
            tries += [(low[:-2], {"ly"}, "adj"), (low[:-3] + "y", {"ly"}, "adj")]
        sec = {"noun": "nouns", "verb": "verbs", "adj": "adjectives"}
        for base, feats, tag in tries:
            if base in L(sec[tag]) or (tag == "verb" and (base in IRREGULAR_PAST.values())):
                if tag == "adj" and "ly" in feats:
                    w.pos.add("adv")
                else:
                    w.pos.add(tag)
                w.lemma, w.feats = base, w.feats | feats
                if tag == "noun" and "pl" in feats and base in L("verbs"):
                    w.pos.add("verb"); w.feats.add("3s")
                return

    def root(self, w: Word, tag: str) -> str:
        sec = {"noun": "nouns", "verb": "verbs", "adj": "adjectives", "adv": "adverbs", "pron": "pronouns",
               "det": "determiners", "prep": "postpositions"}[tag]
        lex = self.u.lex(sec)
        if w.lemma in lex:
            return lex[w.lemma]
        for other in ("nouns", "verbs", "adjectives", "adverbs"):
            if w.lemma in self.u.lex(other):
                return self.u.lex(other)[w.lemma]
        self.unknown.add(w.lemma)
        return self.u.coin(w.lemma)

    # --- sentences ---------------------------------------------------------------------------------------------
    def translate(self, text: str, proper: tuple[str, ...] = ()) -> list[Tok]:
        """`proper` are names of the text's own (a place, a house) that stay as written, whole, whatever words they
        are made of: "Bellmere Watch" is one name, not a watch."""
        names: list[str] = []
        table = {**{p: p for p in proper}, **self.u.data.get("names", {})}

        def hold(m: re.Match) -> str:
            if m.group(0) in proper and m.group(0) not in self.u.data.get("names", {}):
                names.append((m.group(0), m.group(0)))  # its own name, whole
            else:
                names.append((table[m.group(0)], m.group(0).removeprefix("the ").removeprefix("The ")))
            return f"\u0001{len(names) - 1}\u0001"

        keys = sorted(table, key=len, reverse=True)
        if keys:
            text = re.sub("|".join(r"\b" + re.escape(k) + r"\b" for k in keys), hold, text)
        out: list[Tok] = []
        for sentence in re.split(r"(?<=[.!?;:])\s+|\n+", text.strip()):
            if sentence.strip():
                out += self.sentence(sentence.strip(), names)
        return out

    def sentence(self, s: str, names: list[str]) -> list[Tok]:
        raw = TOKEN.findall(s)
        end = raw[-1] if raw and raw[-1] in ".!?;:" else ""
        if end:
            raw = raw[:-1]
        words: list[Word] = []
        for i, t in enumerate(raw):
            if t.startswith("\u0001"):
                urun, english = names[int(t.strip("\u0001"))]
                words.append(Word(english, t, english, {"name"}, name=urun))
            elif re.match(r"[A-Za-z\d]", t):
                prev = raw[i - 1] if i else ""
                words.append(self.classify(t, i == 0 or prev in '"“(—-'))
            else:
                words.append(Word(t, t, "", {"punct"}))
        words = self._join_numbers(words)
        words = [w for i, w in enumerate(words) if not (w.low == "," and i + 1 < len(words) and "conj" in words[i + 1].pos)]
        words, called = self._vocative(words)
        out: list[Tok] = []
        for clause_conj, clause in self._clauses(words):
            if clause_conj:
                out.append(Tok(self.u.lex("conjunctions")[clause_conj.low], clause_conj.low.upper(), clause_conj.low))
            out += self.clause(clause, question=end == "?")
        out += self.np(called, None)
        if out and out[0].urun:
            out[0].urun = out[0].urun[0].upper() + out[0].urun[1:]
        if end:
            out.append(Tok(end))
        return out

    def _vocative(self, words: list[Word]) -> tuple[list[Word], list[Word]]:
        """The one spoken to ("Keep safe, daddy." / "Daddy, keep safe."): set off by a comma, nouns or a name with no
        verb or preposition, beside a clause that has one. Urun says it bare, with no comma, after the verb, last."""
        def called(ws: list[Word]) -> bool:
            return bool(ws) and len(ws) <= 3 and not self._has_verb(ws) and any(w.pos & {"noun", "name"} for w in ws) \
                and all(w.pos & {"noun", "name", "adj"} or "gen" in w.feats or w.low in ("my", "our") for w in ws)
        commas = [i for i, w in enumerate(words) if w.low == ","]
        if commas and called(words[commas[-1] + 1:]) and self._has_verb(words[:commas[-1]]):
            return words[:commas[-1]], words[commas[-1] + 1:]
        if commas and called(words[:commas[0]]) and self._verb_index(words[commas[0] + 1:]) == 0:
            return words[commas[0] + 1:], words[:commas[0]]
        return words, []

    def _join_numbers(self, words: list[Word]) -> list[Word]:
        """A number spelled in several words ("one hundred and forty-four", "two dozen") becomes one figure."""
        out: list[Word] = []
        i = 0
        while i < len(words):
            w = words[i]
            if "num" not in w.pos or w.low not in NUMBER_WORDS:
                out.append(w)
                i += 1
                continue
            run, j = [w.low], i + 1
            while j < len(words):
                nxt = words[j].low
                if nxt in ("and", "-") and j + 1 < len(words) and _continues(run, words[j + 1].low):
                    j += 1  # the joining word: "hundred and four", "forty-four"
                    continue
                if not _continues(run, nxt):
                    break
                run.append(nxt)
                j += 1
            value = self.u.english_number(run)
            out.append(Word(" ".join(run), " ".join(run), " ".join(run), {"num"}, value=value))
            i = j
        return out

    def _clauses(self, words: list[Word]):
        """Cuts at a conjunction or comma when both sides have a verb of their own; otherwise the 'and' joins
        nouns in one phrase."""
        cuts, start = [], 0
        for i, w in enumerate(words):
            joins = "conj" in w.pos and w.low not in ("that", "who", "which", "where")
            if (joins or w.low == ",") and self._has_verb(words[start:i]) and self._has_verb(words[i + 1:]):
                cuts.append(i)
                start = i + 1
        start, conj = 0, None
        for c in cuts + [len(words)]:
            part = [w for w in words[start:c] if w.low != ","] if c != len(words) or cuts else words[start:c]
            while part and part[0].low == ",":
                part = part[1:]
            while part and part[-1].low == ",":
                part = part[:-1]
            if part:
                yield conj, part
            if c < len(words):
                conj = words[c] if words[c].low != "," else None
                if conj and conj.low not in self.u.lex("conjunctions"):
                    conj = None
            start = c + 1

    def _has_verb(self, ws: list[Word]) -> bool:
        return any(("verb" in w.pos and "noun" not in w.pos) or ("verb" in w.pos and w.feats & {"past", "3s"})
                   or w.low in BE | HAVE | FUTURE | MODAL.keys() for w in ws)

    # --- one clause --------------------------------------------------------------------------------------------
    def clause(self, ws: list[Word], question: bool) -> list[Tok]:
        if ws and "conj" in ws[0].pos and ws[0].low in ("if", "when", "because", "while", "until", "before",
                                                          "after", "since", "though", "although", "so", "then"):
            lead = [Tok(self.u.lex("conjunctions")[ws[0].low], ws[0].low.upper(), ws[0].low)]
            return lead + self.clause(ws[1:], question)
        vi = self._verb_index(ws)
        if vi is None:  # no verb: a heading, a name, a line on a stone
            return self.phrases(ws)
        head, rest = ws[:vi], ws[vi:]
        group, k = [], 0
        while k < len(rest) and (rest[k].low in BE | HAVE | DO | FUTURE | MODAL.keys() | NEG
                                 or ("adv" in rest[k].pos and k + 1 < len(rest) and "verb" in rest[k + 1].pos and group)):
            group.append(rest[k]); k += 1
        main = None
        if k < len(rest) and "verb" in rest[k].pos and not (group and group[-1].low in BE and "adj" in rest[k].pos and "part" not in rest[k].feats):
            main = rest[k]; k += 1
        tail = rest[k:]
        # questions put the auxiliary before the subject: "did he plant it?"
        if question and not head and group and tail:
            sub_end = self._verb_index(tail)
            if sub_end:
                head, main, tail = tail[:sub_end], tail[sub_end], tail[sub_end + 1:]
        lows = {w.low for w in group}
        past = bool(lows & {"was", "were", "had", "did"}) or (main is not None and "past" in main.feats and not lows & (BE | HAVE | FUTURE)
                                                            and not (not head and main.low == main.lemma))
        if lows & HAVE and main is not None and "part" in main.feats:
            past = True
        future = bool(lows & FUTURE)
        neg = bool(lows & NEG)
        modal = next((MODAL[w.low] for w in group if w.low in MODAL), None)
        passive = bool(lows & BE) and main is not None and "part" in main.feats and "ing" not in main.feats
        copula = main is None and bool(lows & BE)
        imperative = (not head and main is not None and lows <= DO | NEG and not question and "ing" not in main.feats
                      and "3s" not in main.feats and ("past" not in main.feats or main.low == main.lemma))

        lead, subject = self._split_lead(head)
        if not subject and lead and all(w.low in ("here", "there") for w in lead) and main is not None and tail:
            end = self._np_end(tail, 0)
            subject, tail = tail[:end], tail[end:]
            imperative = False
        out = self.phrases(lead)
        if copula and not subject and [w.low for w in lead] == ["there"]:
            out = []  # there was a hearth: no "there" in Urun
        if subject and not (len(subject) == 1 and subject[0].low == "there"):
            out += self.np(subject, None)
        chunks = self._chunks(tail, report=main is not None and main.lemma in REPORT)
        objects = [c for c in chunks if c[0] == "np"]
        pps = [c for c in chunks if c[0] != "np"]
        for kind, prep, phrase in pps:
            out += self._pp(kind, prep, phrase)
        if copula:
            for _, _, phrase in objects:
                out += self.np(phrase, None)
            marker = self.u.g["future_copula"] if future else self.u.g["past_copula"] if past else ""
            if neg:
                out.append(Tok(self.u.negate(marker), "NEG-BE" + ("-PAST" if past else "-FUT" if future else ""), "not"))
            elif marker:
                out.append(Tok(marker, "BE-PAST" if past else "BE-FUT", "was" if past else "will"))
        else:
            if len(objects) >= 2 and objects[0][2][-1].pos & {"pron", "name"}:
                out += self.np(objects[0][2], "all")
                objects = objects[1:]
            for _, _, phrase in objects:
                head = next((phrase[i - 1] for i, w in enumerate(phrase) if w.low == "of" and i), phrase[-1])
                when = head.lemma in TIME
                state = all("adj" in w.pos or "art" in w.pos for w in phrase)  # went cold, grew tall
                out += self.np(phrase, "loc" if when else None if passive or state else "acc")
            if main is not None:
                out += self.verb(main, past=past, future=future, neg=neg, passive=passive, imperative=imperative)
            if passive and (past or future):
                out.append(Tok(self.u.g["past_copula"] if past else self.u.g["future_copula"],
                               "BE-PAST" if past else "BE-FUT", "was" if past else "will"))
        if modal:
            out.append(Tok(modal, "CAN" if modal == "pa" else "MUST", "can" if modal == "pa" else "must"))
        if question:
            out.append(Tok(self.u.g["question"], "Q", "ask"))
        return out

    def _verb_index(self, ws: list[Word]) -> int | None:
        for i, w in enumerate(ws):
            prev = ws[i - 1] if i else None
            if w.low in BE | HAVE | DO | FUTURE | MODAL.keys():
                return i
            if "verb" not in w.pos or (prev and (prev.pos & {"art", "det", "adj", "num"} or "gen" in prev.feats or prev.low in self.u.lex("pronouns") and prev.low in ("my", "his", "her", "their", "our", "your", "its"))):
                continue
            if prev and "prep" in prev.pos and prev.low not in ("to",):
                continue
            if "noun" in w.pos and not w.feats & {"past", "3s"} and i > 0 and not (prev and prev.pos & {"pron", "name"}):
                continue
            if w.feats & {"ing"} and i == 0:
                continue
            return i
        return None

    def _split_lead(self, head: list[Word]):
        """Leading phrases ('In year 59,' 'Then') stay in front; the subject is what follows them."""
        i = 0
        while i < len(head):
            w = head[i]
            if "prep" in w.pos and "pron" not in w.pos:
                j = i + 1
                while j < len(head) and head[j].low != "," and not ("prep" in head[j].pos and head[j].low != "of") and not (
                        j > i + 1 and head[j].pos & {"pron", "name", "art"} and head[j - 1].pos & {"noun", "num", "name"}):
                    j += 1
                i = j
            elif w.low == ",":
                i += 1
            elif "adv" in w.pos and not w.pos & {"noun", "pron", "name", "det"}:
                i += 1
            else:
                break
        return head[:i], head[i:]

    def _chunks(self, ws: list[Word], report: bool = False):
        """After the verb: noun phrases, preposition phrases, adverbs and 'to' + verb, in order."""
        chunks, i = [], 0
        while i < len(ws):
            w = ws[i]
            if w.low == ",":
                i += 1; continue
            if w.low == "that" and self._has_verb(ws[i + 1:]):
                chunks.append(("sub", None, ws[i + 1:]))
                break
            if w.low == "to" and i + 1 < len(ws) and "verb" in ws[i + 1].pos and "noun" not in ws[i + 1].pos:
                chunks.append(("inf", None, ws[i + 1:]))
                break
            after_art = i > 0 and ws[i - 1].pos & {"art", "det"}
            if "prep" in w.pos and not after_art and "pron" not in w.pos and w.low != "of" and not ("adv" in w.pos and (i + 1 >= len(ws) or ws[i + 1].pos & {"prep", "punct"})):
                prep = w.low
                if w.low == "out" and i + 1 < len(ws) and ws[i + 1].low == "of":
                    i += 1
                j = self._np_end(ws, i + 1)
                chunks.append(("pp", prep, ws[i + 1:j]))
                i = j
            elif "adv" in w.pos and not w.pos & {"noun", "adj", "pron", "det"}:
                chunks.append(("adv", None, [w])); i += 1
            elif "verb" in w.pos and "ing" in w.feats:
                chunks.append(("inf", None, ws[i:])); break
            else:
                j = max(self._np_end(ws, i), i + 1)
                if report and j < len(ws) and (ws[j].low in BE | HAVE | FUTURE | MODAL.keys()
                                               or ("verb" in ws[j].pos and ws[j].feats & {"past", "3s"} and "noun" not in ws[j].pos)):
                    chunks.append(("sub", None, ws[i:]))  # what was said, without its "that"
                    break
                chunks.append(("np", None, ws[i:j]))
                i = j
        return chunks

    def _np_end(self, ws: list[Word], i: int) -> int:
        j, seen_head = i, False
        while j < len(ws):
            w = ws[j]
            if w.low == "of" and seen_head:
                j += 1; seen_head = False; continue
            if w.low == "and" and seen_head and j + 1 < len(ws) and not self._has_verb(ws[j + 1:j + 2]):
                j += 1; seen_head = False; continue
            leads = j + 1 < len(ws) and ws[j + 1].pos & {"art", "det", "noun", "name", "num"}
            if "prep" in w.pos and "pron" not in w.pos and ("adv" not in w.pos or leads) and not (
                    j > 0 and ws[j - 1].pos & {"art", "det"}):
                break
            if w.low == "," and seen_head and j + 1 < len(ws) and not self._has_verb(ws[j + 1:j + 2]) \
                    and not ws[j + 1].pos & {"prep", "conj"}:
                j += 1; seen_head = False; continue
            if w.pos & {"conj", "punct"} and w.low not in ("that", "this"):
                break
            if seen_head and w.low in BE | HAVE | FUTURE | MODAL.keys():
                break
            if seen_head and "num" in w.pos and ws[j - 1].lemma in TIME:  # year 59
                j += 1; continue
            if seen_head and w.pos & {"art", "det", "num"} and w.low not in ("all", "both"):
                break
            if seen_head and "adv" in w.pos and not w.pos & {"noun", "adj", "pron", "det", "prep"}:
                break
            if seen_head and w.pos & {"noun", "name", "pron"} and not ws[j - 1].pos & {"adj", "num", "art", "det"} and "gen" not in ws[j - 1].feats and ws[j - 1].low not in ("my", "his", "her", "their", "our", "your", "its"):
                if not (w.pos & {"noun"} and ws[j - 1].pos & {"noun"}):  # a compound: oak frame
                    break
            if seen_head and "verb" in w.pos and not w.pos & {"noun", "adj"}:
                break
            if w.pos & {"noun", "name", "pron"} or "part" in w.feats:
                seen_head = True
            j += 1
        return j

    def _pp(self, kind: str, prep: str | None, phrase: list[Word]) -> list[Tok]:
        if kind == "adv":
            return [t for w in phrase for t in self._word(w, None)]
        if kind == "inf":
            return self.infinitive(phrase)
        if kind == "sub":  # what was said or known: the clause, then ya
            return self.clause(phrase, False) + [Tok(self.u.lex("conjunctions")["that"], "THAT", "that")]
        case = self.u.lex("cases").get(prep)
        if prep == "by" and phrase:
            case = "ins"
        if case:
            return self.np(phrase, case)
        post = self.u.lex("postpositions").get(prep)
        return self.np(phrase, None) + ([Tok(post, prep.upper(), prep)] if post else [])

    def infinitive(self, ws: list[Word]) -> list[Tok]:
        verb, rest = ws[0], ws[1:]
        out: list[Tok] = []
        for kind, prep, phrase in self._chunks(rest):
            out += self._pp(kind, prep, phrase) if kind != "np" else self.np(phrase, "acc")
        stem = self.root(verb, "verb")
        out.append(Tok(self.u.affix(stem, self.u.g["gerund"]), f"{verb.lemma}-GER", verb.lemma))
        return out

    def verb(self, w: Word, *, past, future, neg, passive, imperative) -> list[Tok]:
        stem, gloss = self.root(w, "verb"), w.lemma
        if neg:
            stem, gloss = self.u.negate(stem), "NEG-" + gloss
        if passive:
            return [Tok(self.u.affix(stem, self.u.g["participle"]), gloss + "-PTCP", w.lemma)]
        end, tag = (self.u.g["imperative"], "IMP") if imperative else (self.u.g["past"], "PAST") if past else (
            self.u.g["future"], "FUT") if future else ("", "")
        return [Tok(self.u.affix(stem, end), gloss + ("-" + tag if tag else ""), w.lemma)]

    # --- phrases -----------------------------------------------------------------------------------------------
    def phrases(self, ws: list[Word]) -> list[Tok]:
        out: list[Tok] = []
        for kind, prep, phrase in self._chunks(ws):
            out += self._pp(kind, prep, phrase) if kind != "np" else self.np(phrase, None)
        return out

    def np(self, ws: list[Word], case: str | None) -> list[Tok]:
        """A noun phrase in Urun order: owners (in the genitive), count, noun, adjectives, then this/that/all; the
        case ending goes on the phrase's last word."""
        ws = [w for w in ws if "art" not in w.pos]
        if not ws:
            return []
        ws = [w for i, w in enumerate(ws) if not (w.low == "," and (i == 0 or i == len(ws) - 1))]
        for i, w in enumerate(ws):  # apposition: each part takes the same case
            if w.low == ",":
                return self.np(ws[:i], case) + self.np(ws[i + 1:], case)
        # "X and Y" inside a phrase: each part, joined by e, the case on the last
        for i, w in enumerate(ws):
            if w.low == "and" and 0 < i < len(ws) - 1:
                return self.np(ws[:i], None) + [Tok(self.u.lex("conjunctions")["and"], "AND", "and")] + self.np(ws[i + 1:], case)
        # "the frames of bells": the owner comes first, in the genitive
        for i, w in enumerate(ws):
            if w.low == "of" and 0 < i < len(ws) - 1:
                return self.np(ws[i + 1:], "gen") + self.np(ws[:i], case)
        if len(ws) >= 2 and "num" in ws[-1].pos and ws[-1].value is not None and "noun" in ws[-2].pos:
            date = Tok(self.u.ordinal(ws[-1].value), f"{ws[-1].value}-ORD", ws[-1].low)
            return [date] + self.np(ws[:-1], case)
        owners, count, nouns, adjs, after = [], [], [], [], []
        plural = False
        for w in ws:
            if "gen" in w.feats or (w.low in self.u.lex("pronouns") and w.low in ("my", "his", "her", "their", "our", "your", "its", "whose") and len(ws) > 1):
                owners.append(w)
            elif "num" in w.pos and w.value is not None:
                count.append(w)
            elif "det" in w.pos or (w.low in ("this", "that", "these", "those") and len(ws) > 1):
                after.append(w)
                plural |= w.low in ("these", "those", "many", "all", "few", "some")
            elif "adj" in w.pos and w is not ws[-1] and not w.pos & {"pron"}:
                adjs.append(w)
            else:
                nouns.append(w)
        toks: list[Tok] = []
        for o in owners:
            if o.low in self.u.lex("pronouns"):
                toks.append(Tok(self.u.lex("pronouns")[o.low], o.low.upper(), o.low))
            else:
                toks += self._word(o, "gen")
        for c in count:
            toks.append(Tok(self.u.number(c.value), str(c.value), c.low))
        for idx, n in enumerate(nouns):
            pl = ("pl" in n.feats or plural) and not count and idx == len(nouns) - 1
            toks += self._word(n, None, plural=pl)
        for a in adjs:
            toks += self._word(a, None)
        for d in after:
            toks.append(Tok(self.root(d, "det") if "det" in d.pos else self.u.lex("pronouns")[d.low], d.low.upper(), d.low))
        if case and toks:
            last = toks[-1]
            last.urun = self.u.affix(last.urun, self.u.g["cases"][case])
            last.gloss += "-" + case.upper()
        return toks

    def _word(self, w: Word, case: str | None, plural: bool = False) -> list[Tok]:
        if w.name:
            text, gloss = w.name, w.name
            lemma = w.lemma if w.name != w.lemma else ""
        elif "name" in w.pos:
            text, gloss = w.text.removesuffix("'s"), w.text.removesuffix("'s")
        elif "pron" in w.pos:
            text, gloss = self.u.lex("pronouns")[w.low], w.low.upper()
        elif "num" in w.pos and w.value is not None:
            text, gloss = self.u.number(w.value), str(w.value)
        elif "ord" in w.feats:
            text, gloss = self.u.ordinal(w.value), f"{w.value}-ORD"
        elif "adj" in w.pos and ("part" not in w.feats or "noun" not in w.pos) and not ("noun" in w.pos and w.lemma in self.u.lex("nouns")):
            text, gloss = self.root(w, "adj"), w.lemma
            if "cmp" in w.feats:
                text, gloss = self.u.affix(text, self.u.g["comparative"]), gloss + "-CMP"
            if "sup" in w.feats:
                text, gloss = self.u.affix(text, self.u.g["superlative"]), gloss + "-SUP"
        elif "adv" in w.pos and not w.pos & {"noun"}:
            if w.lemma in self.u.lex("adverbs"):
                text = self.u.lex("adverbs")[w.lemma]
            else:
                text = self.u.affix(self.root(w, "adj"), self.u.g["adverb"])
            gloss = w.lemma + ("-ADV" if w.lemma not in self.u.lex("adverbs") else "")
        elif "verb" in w.pos and "part" in w.feats and "noun" not in w.pos:
            text, gloss = self.u.affix(self.root(w, "verb"), self.u.g["participle"]), w.lemma + "-PTCP"
        elif "verb" in w.pos and "ing" in w.feats and "noun" not in w.pos:
            text, gloss = self.u.affix(self.root(w, "verb"), self.u.g["gerund"]), w.lemma + "-GER"
        else:
            text, gloss = self.root(w, "noun"), w.lemma
        if plural:
            text, gloss = self.u.affix(text, self.u.g["plural"]), gloss + "-PL"
        if case:
            text, gloss = self.u.affix(text, self.u.g["cases"][case]), gloss + "-" + case.upper()
        if not w.name:
            lemma = "" if "name" in w.pos else w.lemma
        return [Tok(text, gloss, lemma)]


def _continues(run: list[str], word: str) -> bool:
    """Whether {@code word} goes on with the number spelled so far: ones after a tens word, anything smaller after a
    multiplier, a multiplier after a count (and thousand after hundred)."""
    if word not in NUMBER_WORDS:
        return False
    last, v = run[-1], NUMBER_WORDS[word]
    if word in MULTIPLIERS:
        return last not in MULTIPLIERS or (last == "hundred" and word == "thousand")
    if last in MULTIPLIERS:
        return v < NUMBER_WORDS[last]
    return NUMBER_WORDS[last] in range(20, 100, 10) and 1 <= v <= 9


def _strip_ed(low: str) -> str:
    base = low[:-2]
    return base[:-1] if len(base) > 2 and base[-1] == base[-2] else base


def _strip_ing(low: str) -> str:
    base = low[:-3]
    return base[:-1] if len(base) > 2 and base[-1] == base[-2] else base
