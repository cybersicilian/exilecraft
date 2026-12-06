"""Reads a list file's [culture], [classes], [registers], [address], [idioms], [aphorisms] and [oaths] sections into a
Culture, and writes sayings back into them. The rest of the list (lexicon, grammar, examples) is not ours: `split`
hands it back untouched for spec.from_list."""
from __future__ import annotations

import re

from .model import (DOMAINS, KINDS, RULE_KEYS, SAYING_SECTIONS, SECTIONS, SEED_KEYS, Culture, Klass, Level, Saying)

HEAD = re.compile(r"^\s*\[(\w+)\]\s*$")
CONDITION = re.compile(r"^(above|below)(\s+\d+)?$|^(equal|any)$")


def split(text: str) -> tuple[str, str]:
    """(the list without its culture sections, the culture sections verbatim)."""
    rest, ours, mine = [], [], False
    for line in text.splitlines():
        m = HEAD.match(line)
        if m:
            mine = m.group(1).lower() in SECTIONS
        (ours if mine else rest).append(line)
    return "\n".join(rest) + "\n", ("\n".join(ours).strip() + "\n") if ours else ""


def parse(text: str) -> Culture:
    """The culture sections of a list file (or the whole file: other sections are skipped)."""
    c = Culture(source=split(text)[1])
    section = ""
    for n, raw in enumerate(text.splitlines(), 1):
        line = raw.split(" #")[0].strip() if not raw.strip().startswith("#") else ""
        m = HEAD.match(raw)
        if m:
            section = m.group(1).lower()
            continue
        if not line or section not in SECTIONS:
            continue
        try:
            _line(c, section, line)
        except ValueError as e:
            c.problems.append(f"line {n} [{section}]: {e}")
    return c


def _line(c: Culture, section: str, line: str) -> None:
    if section in SAYING_SECTIONS:
        c.sayings.append(_saying(line, SAYING_SECTIONS[section]))
        return
    if "=" not in line:
        raise ValueError(f"no '=': {line!r}")
    key, val = (x.strip() for x in line.split("=", 1))
    low = key.lower()
    if section == "culture":
        if low in SEED_KEYS:
            c.seeds[low] = [v.strip().lower() for v in val.split(",") if v.strip()]
        else:
            c.options[low] = val
    elif section == "classes":
        rank, _, doms = val.partition("|")
        domains = tuple(d.strip().lower() for d in doms.split(",") if d.strip())
        bad = [d for d in domains if d not in DOMAINS]
        if bad:
            raise ValueError(f"unknown domain {', '.join(bad)} (known: {', '.join(DOMAINS)})")
        c.classes.append(Klass(low, int(rank), domains))
    elif section == "registers":
        _register(c, low, val)
    elif section == "address":
        native, literal, meaning, *_ = [*(p.strip() for p in val.split("|")), "", ""]
        c.address.append(Saying("address", native, literal, meaning, key=low))


def _register(c: Culture, key: str, val: str) -> None:
    if "->" in key:
        sp, li = (x.strip() for x in key.split("->", 1))
        c.pairs[(sp, li)] = val.lower()
        return
    if "." not in key:
        cond = " ".join(val.lower().split())
        if not CONDITION.match(cond):
            raise ValueError(f"condition {val!r}: above [N], below [N], equal or any")
        c.levels.append(Level(key, cond))
        return
    name, rule = key.split(".", 1)
    lvl = next((lv for lv in c.levels if lv.name == name), None)
    if lvl is None:
        raise ValueError(f"level {name!r} is used before it is declared")
    if rule.startswith("pronoun."):
        lvl.pronouns[rule[8:]] = val
    elif rule.startswith("word."):
        lvl.words[rule[5:]] = val
    elif rule == "vocative":
        lvl.vocative = val.lower() in ("yes", "true", "1")
    elif rule in RULE_KEYS:
        setattr(lvl, rule, val)
    else:
        raise ValueError(f"unknown rule {rule!r} (pronoun.X, word.X, {', '.join(RULE_KEYS)})")


def _saying(line: str, kind: str) -> Saying:
    if not kind:
        kind, sep, line = line.partition(":")
        kind = kind.strip().lower()
        if not sep or kind not in KINDS:
            raise ValueError(f"an [oaths] line starts with its kind: {', '.join(KINDS[2:])}")
    parts = [p.strip() for p in line.split("|")] + [""] * 5
    native, literal, meaning, classes, english = parts[:5]
    if not native or not literal:
        raise ValueError("a saying needs native | literal")
    cls = tuple(x.strip().lower() for x in classes.split(",") if x.strip()) or ("all",)
    return Saying(kind, native, literal, meaning, cls, tuple(e.strip() for e in english.split(";") if e.strip()))


def render(c: Culture) -> str:
    """The culture as list sections, authored and generated lines alike (cli.py generate --write)."""
    out = ["[culture]"] + [f"{k} = {', '.join(v)}" for k, v in c.seeds.items()]
    out += [f"{k} = {v}" for k, v in c.options.items()]
    out += ["[classes]"] + [f"{k.name} = {k.rank} | {', '.join(k.domains)}".rstrip(" |") for k in c.classes]
    out.append("[registers]")
    for lv in c.levels:
        out.append(f"{lv.name} = {lv.when}")
    out += [f"{a} -> {b} = {lv}" for (a, b), lv in c.pairs.items()]
    for lv in c.levels:
        out += [f"{lv.name}.pronoun.{k} = {v}" for k, v in lv.pronouns.items()]
        out += [f"{lv.name}.word.{k} = {v}" for k, v in lv.words.items()]
        out += [f"{lv.name}.{r} = {getattr(lv, r)}" for r in RULE_KEYS[:4] if getattr(lv, r)]
        out += [f"{lv.name}.vocative = yes"] if lv.vocative else []
    out += ["[address]"] + [f"{a.key} = " + " | ".join(x for x in (a.native, a.literal, a.meaning) if x)
                            for a in c.address]
    for sec, kind in SAYING_SECTIONS.items():
        rows = [s for s in c.sayings if (s.kind == kind if kind else s.kind not in ("idiom", "aphorism"))]
        if rows:
            out.append(f"[{sec}]")
            out += [("" if kind else f"{s.kind}: ") + " | ".join(
                (s.native, s.literal, s.meaning, ", ".join(s.classes), "; ".join(s.english))).rstrip(" |")
                for s in rows]
    return "\n".join(out) + "\n"
