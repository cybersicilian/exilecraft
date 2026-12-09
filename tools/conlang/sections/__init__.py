"""The sections of a `.conlang` (v2): each part of a language is a module here, found by the registry at import.

A section module (`sections/<kind>.py`) defines:

  KIND: str                     its name, and its folder in the zip (`<KIND>/...`)
  VERSION: int                  its format; a bundle whose section is newer than the module is carried, not read
  REQUIRES: tuple[str, ...]     sections it needs (default none); the loader refuses a bundle missing one
  DERIVED: bool                 rebuilt from the source and hash-checked by `verify` (default False: source, lossless)
  HEADS: tuple[str, ...]        the `[section]` names it reads in a vocabulary list (default none)
  KEYS: tuple[str, ...]         the `# key:` header prefixes it reads in a list, e.g. "script" for `# script.look:`
  parse(text) -> object         its lines of a list (its headers and `[HEADS]` blocks, as written) to its object;
                                optional for a section that reads nothing from a list (a derived one)
  pack(lang) -> {path: bytes}   its files, paths relative to its folder; {} when the language has none of it
  load(files) -> object         the inverse of pack for a source section; a derived one returns what it stored
  check(obj) -> [str]           problems a person should fix, in plain words; [] when it is sound

and may define:

  describe(obj) -> str          a line for the bundle's README
  render(obj) -> str            its lines of a list again (the inverse of parse), for Spec.to_list
  score(lang, obj, lines) -> dict   figures for the manifest's "scores" (the translator's example checks; lines
                                are further English sentences to try, from `pack --check`)

A parsed or loaded object lives on the language: `spec.extra[KIND]` for sections beyond the spec's own fields
(culture, script, dialect provenance, ...). The spec's own sections (lexicon, grammar, corpus) also define
SPEC_KEYS, the `Spec.to_json` keys they hold: their `load` returns those keys and the loader builds the Spec from
them. Adding a section means adding a module; `bundle.py` never names one."""
from __future__ import annotations

import importlib
import pkgutil
import re
from dataclasses import dataclass
from types import ModuleType
from typing import Callable, Protocol

Files = dict[str, bytes]
NAME = re.compile(r"[a-z][a-z0-9_]*")


class Language(Protocol):
    """What `pack` is handed: the spec (with `extra`), and the name a bundle is filed under."""
    spec: "SpecLike"


class SpecLike(Protocol):
    name: str
    extra: dict[str, object]

    def to_json(self) -> dict: ...


@dataclass(frozen=True)
class Section:
    """A registered section module, with its optional attributes filled in."""
    module: ModuleType
    kind: str
    version: int
    requires: tuple[str, ...]
    derived: bool
    heads: tuple[str, ...]
    keys: tuple[str, ...]
    spec_keys: tuple[str, ...]

    def parse(self, text: str) -> object:
        f: Callable[[str], object] | None = getattr(self.module, "parse", None)
        return f(text) if f else None

    def pack(self, lang: Language) -> Files:
        return self.module.pack(lang)

    def load(self, files: Files) -> object:
        return self.module.load(files)

    def check(self, obj: object) -> list[str]:
        return list(self.module.check(obj))

    def describe(self, obj: object) -> str:
        f: Callable[[object], str] | None = getattr(self.module, "describe", None)
        return f(obj) if f else ""

    def render(self, obj: object) -> str:
        f: Callable[[object], str] | None = getattr(self.module, "render", None)
        return f(obj) if f else ""

    def score(self, lang: Language, obj: object, lines: list[str]) -> dict:
        f: Callable[[Language, object, list[str]], dict] | None = getattr(self.module, "score", None)
        return f(lang, obj, lines) if f else {}


_REGISTRY: dict[str, Section] = {}
_FOUND = False


def register(module: ModuleType) -> Section:
    """Add a section module (the registry finds the ones in this package itself; call this for one elsewhere)."""
    for attr in ("KIND", "VERSION", "pack", "load", "check"):
        if not hasattr(module, attr):
            raise TypeError(f"section module {module.__name__} lacks {attr}")
    kind = module.KIND
    if not NAME.fullmatch(kind):
        raise ValueError(f"section KIND {kind!r}: lower-case letters, digits and _")
    sec = Section(module, kind, int(module.VERSION), tuple(getattr(module, "REQUIRES", ())),
                  bool(getattr(module, "DERIVED", False)), tuple(h.lower() for h in getattr(module, "HEADS", ())),
                  tuple(k.lower() for k in getattr(module, "KEYS", ())), tuple(getattr(module, "SPEC_KEYS", ())))
    old = _REGISTRY.get(kind)
    if old and old.module is not module:
        raise ValueError(f"two modules claim section {kind!r}: {old.module.__name__} and {module.__name__}")
    for other in _REGISTRY.values():
        if other.kind == kind:
            continue
        clash = (set(other.heads) & set(sec.heads)) | (set(other.keys) & set(sec.keys))
        if clash:
            raise ValueError(f"sections {other.kind} and {kind} both read {', '.join(sorted(clash))}")
    _REGISTRY[kind] = sec
    return sec


def _discover() -> None:
    global _FOUND
    if _FOUND:
        return
    _FOUND = True
    for info in sorted(pkgutil.iter_modules(__path__), key=lambda i: i.name):
        if info.name.startswith(("_", "test")):
            continue
        mod = importlib.import_module(f"{__name__}.{info.name}")
        if hasattr(mod, "KIND"):
            register(mod)


def get(kind: str) -> Section | None:
    _discover()
    return _REGISTRY.get(kind)


def ordered() -> list[Section]:
    """Every registered section, each after the ones it requires (then by name)."""
    _discover()
    out: list[Section] = []
    seen: set[str] = set()

    def visit(s: Section, path: tuple[str, ...]) -> None:
        if s.kind in seen:
            return
        if s.kind in path:
            raise ValueError("sections require each other in a loop: " + " > ".join(path + (s.kind,)))
        for r in s.requires:
            if r in _REGISTRY:
                visit(_REGISTRY[r], path + (s.kind,))
        seen.add(s.kind)
        out.append(s)
    for s in sorted(_REGISTRY.values(), key=lambda x: x.kind):
        visit(s, ())
    return out


# --- the vocabulary-list hook (spec.from_list) -------------------------------------------------------------------
def owner_of_head(head: str) -> Section | None:
    """The section that reads `[head]` in a list, if any."""
    _discover()
    return next((s for s in _REGISTRY.values() if head.lower() in s.heads), None)


def owner_of_key(key: str) -> Section | None:
    """The section that reads the header `# key:` (by its prefix before the first dot), if any."""
    _discover()
    k = key.lower()
    return next((s for s in _REGISTRY.values() if k in s.keys or k.split(".", 1)[0] in s.keys), None)


def parse_claimed(lines: dict[str, list[str]]) -> dict[str, object]:
    """{KIND: the lines of a list it claimed, as written} -> {KIND: its parsed object}."""
    out: dict[str, object] = {}
    for kind, ls in lines.items():
        sec = get(kind)
        if sec:
            out[kind] = sec.parse("\n".join(ls) + "\n")
    return out
