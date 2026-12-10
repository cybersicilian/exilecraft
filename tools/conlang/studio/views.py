"""What each part of the Studio shows, as plain data: the try box both ways, and the tables under the tabs."""
from __future__ import annotations

import base64
import itertools
import re
import tempfile
from pathlib import Path

import sections
from spec import AFFIXES, SECTIONS, needs
from studio.docs import Doc

ORDERS = ["".join(p) for p in itertools.permutations("SVOX")]
CLASS_ICON = {"nouns": "◼", "verbs": "▶", "adjectives": "◆", "adverbs": "▷", "pronouns": "●", "determiners": "▪",
              "conjunctions": "&", "prepositions": "⊂"}
AFFIX_SAMPLE = {"plural": "The kings built many halls.", "past": "The king built the hall.",
                "future": "The king will build the hall.", "negative": "The king did not build the hall.",
                "imperative": "Build the hall!", "participle": "The hall is built.", "gerund": "Building is good.",
                "comparative": "The hall is greater.", "superlative": "The hall is the greatest.",
                "adverb": "He built it quickly.", "ordinal": "The third king built the hall."}
BASE = "The old king built the great hall in the city."


def switch_rows(g: dict) -> list[dict]:
    """Every grammar switch as {key, label, group, kind, value, options, sample}: the `# key: value` line it writes."""
    def row(key, label, group, value, kind="text", options=(), sample=BASE):
        return {"key": key, "label": label, "group": group, "kind": kind, "value": value, "options": list(options),
                "sample": sample}
    yes = ("yes", "no")
    rows = [row("order", "Word order", "Order", g["order"], "choice", ORDERS),
            row("np", "Noun phrase order", "Order", " ".join(g["np"]), sample="All my three old kings of the city."),
            row("verb_group", "Verb group", "Order", " ".join(g["verb_group"]), sample="The king could not have built it."),
            row("adposition", "Adpositions", "Order", g["adposition"], "choice", ("pre", "post")),
            row("case_on", "Case ending on", "Order", g["case_on"], "choice", ("phrase_end", "head")),
            row("question", "Question", "Order", f"{g['question']['word'] or '_'} {g['question']['at']}",
                sample="Did the king build the hall?"),
            row("complement", "Clause goes", "Order", g["complement"]["at"], "choice", ("end", "S", "X", "O", "V"),
                sample="He said that the king built the hall."),
            row("complementizer", "Clause marker", "Order", g["complement"]["mark"],
                sample="He said that the king built the hall.")]
    rows += [row(a, a.capitalize(), "Endings", g["affixes"].get(a, ""), sample=AFFIX_SAMPLE.get(a, BASE)) for a in AFFIXES]
    rows += [row("plural_with_count", "Plural after a number", "Endings",
                 "yes" if g["plural_with_count"] else "no", "choice", yes, "Three kings built the hall."),
             row("pro_drop", "Drop the subject pronoun", "Endings", "yes" if g["pro_drop"] else "no", "choice", yes,
                 "He built the hall."),
             row("families", "Words alike in meaning sound alike", "Endings",
                 "yes" if g.get("families", True) else "no", "choice", yes)]
    for c in sorted(g["cases"]) + ["(new)"]:
        rows.append(row(f"case.{c}", f"Case: {c}", "Cases", g["cases"].get(c, ""), sample=BASE))
    for r in ("object", "possessor", "time", "recipient"):
        rows.append(row(f"role.{r}", f"Role: {r}", "Cases", g["roles"].get(r, ""), "choice",
                        [""] + sorted(g["cases"])))
    for k in ("present", "past", "future"):
        rows.append(row(f"copula.{k}", f"Is ({k})", "Verbs", g["copula"].get(k, ""), sample="The king is old."))
    for k in sorted(set(g["modals"]) | {"can", "must"}):
        rows.append(row(f"modal.{k}", f"Modal: {k}", "Verbs", g["modals"].get(k, ""), sample=f"The king {k} build the hall."))
    for k in ("definite", "indefinite"):
        rows.append(row(f"article.{k}", f"Article: {k}", "Articles", g["article"].get(k, ""), sample="A king saw the hall."))
    gd = g["gender"]
    rows += [row("genders", "Genders", "Gender", " ".join(gd["classes"])),
             row("gender.default", "Default gender", "Gender", gd["default"], "choice", [""] + gd["classes"]),
             row("agree", "Agrees in gender", "Gender", " ".join(gd["agree"]))]
    rows += [row(f"gender.{c}", f"Mark: {c}", "Gender", gd["marks"].get(c, "")) for c in gd["classes"]]
    for k, v in sorted(g["person"].items()):
        rows.append(row(f"person.{k}", f"Person: {k}", "Verbs", v, sample="We built the hall."))
    nb = g["numbers"]
    rows += [row("base", "Number base", "Numbers", str(nb.get("base", 10)), sample="The king built 25 halls."),
             row("digits", "Digits", "Numbers", " ".join(x or "_" for x in nb.get("digits", [])), sample="The king built 25 halls."),
             row("places", "Places", "Numbers", " ".join(x or "_" for x in nb.get("places", [])), sample="The king built 125 halls."),
             row("zero", "Zero", "Numbers", nb.get("zero", "") or "_", sample="The king built 0 halls."),
             row("join", "Join", "Numbers", nb.get("join", " ") or "_", sample="The king built 25 halls."),
             row("link", "Link sound", "Sounds", g["sandhi"].get("link", "")),
             row("glide", "Glide", "Sounds", g["sandhi"].get("glide", ""))]
    return rows


def translate_line(doc: Doc, text: str, gloss: bool = True) -> dict:
    from learn import coined_words
    from translator import translate
    s, fwd, FV, _, _ = doc.nets()
    before = set(s.coined)
    out = translate(fwd, FV, text)
    new = {k for k in s.coined if k not in before}
    coined = [{"en": en, "word": w, "section": sec} for en, w, sec in coined_words(s, text) if en in new]
    coined += [{"en": k, "word": s.coined[k], "section": ""} for k in sorted(new) if k not in {c["en"] for c in coined}]
    return {"out": out, "gloss": translate(fwd, FV, text, True) if gloss else "", "coined": coined}


def classes(doc: Doc) -> list[str]:
    """The culture's classes, highest rank first, for the try box's speaker and listener; [] with no culture."""
    import speak
    t = speak._tongue(doc.nets()[0])
    return [k.name for k in sorted(t.culture.classes, key=lambda k: -k.rank)] if t is not None else []


def _lines(text: str) -> list[str]:
    return [x for x in re.split(r"(?<=[.!?])\s+|\n+", text.strip()) if x.strip()]


def forward(doc: Doc, text: str, speaker: str = "", listener: str = "") -> dict:
    lines = _lines(text)
    rows = [translate_line(doc, x) for x in lines]
    res = {"out": " ".join(r["out"] for r in rows), "gloss": " ".join(r["gloss"] for r in rows),
           "coined": [c for r in rows for c in r["coined"]], "level": ""}
    if speaker and listener and classes(doc):  # the register the culture picks for this pair (speak.py)
        import speak
        s = doc.nets()[0]
        said = [speak.say(s, x, speaker, listener) for x in lines]
        res |= {"out": " ".join(o for o, _ in said), "level": ", ".join(sorted({lv for _, lv in said if lv})),
                "gloss": " ".join(speak.say(s, x, speaker, listener, True)[0] for x in lines)}
    res["glyphs"] = glyphs(doc, res["out"]) if res["out"] else ""
    return res


def back(doc: Doc, text: str, speaker: str = "", listener: str = "") -> dict:
    import speak
    from translator import translate
    s, fwd, FV, rev, RV = doc.nets()
    sec = sections.get("script")
    if sec and getattr(sec.module, "looks_written", None) and sec.module.looks_written(s, text):
        text = sec.module.read(s, text)
    lines = _lines(text)
    read = [speak.read(s, x) for x in lines]  # (English, level): the plain reverse network with no culture
    outs = [e for e, _ in read]
    plain = [re.sub(r"[<>]", "", e) for e in outs]  # <word>: one English lacks, as read
    again = [speak.say(s, e, speaker, listener)[0] if lv else translate(fwd, FV, e) for e, (_, lv) in zip(plain, read)]
    return {"out": " ".join(outs), "again": " ".join(again), "level": ", ".join(sorted({lv for _, lv in read if lv})),
            "round_trip": all(a.strip() == x.strip() for a, x in zip(again, lines))}


def glyphs(doc: Doc, text: str) -> str:
    """A line in the language's script, as a data: URL (a PNG), when a script section is registered."""
    sec = sections.get("script")
    if not sec or not getattr(sec.module, "png", None) or not text.strip():
        return ""
    try:
        with tempfile.TemporaryDirectory() as d:
            p = sec.module.png(doc.spec, text, Path(d) / "line.png", 3)
            return "data:image/png;base64," + base64.b64encode(p.read_bytes()).decode()
    except Exception as e:  # the script can't write this line: say so in the box, don't fail the translation
        return f"error: {e}"


def words(doc: Doc) -> list[dict]:
    s = doc.spec
    ex = " ".join(e["en"].lower() for e in s.examples)
    rows = []
    for sec in list(SECTIONS) + [k for k in s.lexicon if k not in SECTIONS]:
        for en, w in (s.lexicon.get(sec) or {}).items():
            rows.append({"section": sec, "icon": CLASS_ICON.get(sec, "·"), "en": en, "word": w,
                         "gender": s.genders.get(en, ""), "uses": len(re.findall(rf"\b{re.escape(en)}\w*", ex))})
    return rows


def missing(doc: Doc, text: str = "") -> list[str]:
    """English words the examples (and the try box) use that the language has no word for."""
    s = doc.spec
    body = " ".join([e["en"] for e in s.examples] + [text])
    return next((ws for group, ws in needs(s, body, core=False) if group == "words in the text"), [])


def coin(doc: Doc, english: list[str]) -> list[dict]:
    from edit import _guess
    from words import coin as coin_word
    s = doc.scratch()
    return [{"en": e.lower(), "word": coin_word(s, e), "section": _guess(e.lower())} for e in english if e.strip()]


def examples(doc: Doc) -> list[dict]:
    from translator import translate
    s, fwd, FV, rev, RV = doc.nets()
    from reverse import english
    out = []
    for e in doc.spec.examples:
        got = translate(fwd, FV, e["en"])
        out.append({"en": e["en"], "want": e.get("out", ""), "got": got, "ok": got == e.get("out", ""),
                    "trip": translate(fwd, FV, english(rev, RV, got)) == got,
                    "gloss": translate(fwd, FV, e["en"], True)})
    return out


def switches(doc: Doc) -> list[dict]:
    from translator import translate
    s, fwd, FV, _, _ = doc.nets()
    cache: dict[str, str] = {}
    rows = switch_rows(doc.spec.grammar)
    for r in rows:
        en = r["sample"]
        if en not in cache:
            try:
                cache[en] = translate(fwd, FV, en)
            except Exception as e:
                cache[en] = f"({e})"
        r["said"] = cache[en]
    return rows


def structure_suggest(doc: Doc, text: str, mock: str = "") -> dict:
    """A mock-up to start from: the network's own gloss of the line (lemmas with their tags, PAST, PL, NEG, ...),
    in the order the language says it now, its unknown words (<rule>) tagged by the decision list (suggest.py).
    With a mock typed in plain words: the tags each word should carry, as changes to accept one by one."""
    import suggest
    from translator import translate
    s, fwd, FV, _, _ = doc.nets()
    lines = [x for x in re.split(r"(?<=[.!?])\s+", text.strip()) if x.strip()]
    gloss = " ".join(translate(fwd, FV, x, True) for x in lines)
    return suggest.suggest(s, " ".join(lines), gloss, mock)


def structure_find(doc: Doc) -> dict:
    import structure
    s = doc.scratch()
    mocks = [structure.Mock(m["en"], m["mock"]) for m in s.structure]
    if not mocks:
        return {"matched": 0, "of": 0, "lines": {}, "report": ["no mock-ups yet"]}
    best, res, said = structure.search(s, mocks)
    return {"matched": res.exact, "of": len(mocks), "lines": structure.header_lines(best, said),
            "report": structure.report(res)}


def structure_rows(doc: Doc) -> list[dict]:
    import structure
    s = doc.scratch()
    mocks = [structure.Mock(m["en"], m["mock"]) for m in s.structure]
    if not mocks:
        return []
    import suggest
    res = structure.evaluate(s, mocks)
    lines = structure.report(res)
    cands = structure.moves(s, mocks)
    rows = []
    for m in mocks:
        ok = not any(x.startswith(("ODD", "DIFF")) and m.en in x for x in lines)
        rows.append({"en": m.en, "mock": m.mock, "ok": ok, "likely": "" if ok else suggest.likely(s, m, cands)})
    return rows


def parts(doc: Doc) -> list[dict]:
    """Every registered section beyond the spec's own, with what this language has of it."""
    out = []
    for sec in sections.ordered():
        if sec.spec_keys or sec.kind == "translator":
            continue
        obj = doc.spec.extra.get(sec.kind)
        out.append({"kind": sec.kind, "derived": sec.derived, "heads": list(sec.heads), "keys": list(sec.keys),
                    "has": obj is not None, "describe": sec.describe(obj) if obj is not None else "",
                    "problems": sec.check(obj) if obj is not None else [],
                    "text": doc.section_text(sec.kind), "editable": bool(sec.heads or sec.keys)})
    return out


def summary(doc: Doc) -> dict:
    s = doc.spec
    return {"path": str(doc.path), "name": s.name, "kind": doc.kind, "dirty": doc.dirty, "version": doc.version,
            "undo": len(doc.history), "words": sum(len(v) for v in s.lexicon.values()), "examples": len(s.examples),
            "structure": len(s.structure), "switches": len(s.grammar), "dialect": s.extra.get("dialect") or None,
            "bundle": str(doc.bundle_path()), "bundled": doc.bundle_path().exists(),
            "parts": [k for k in s.extra if k not in ("dialect", "translator")]}
