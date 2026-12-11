#!/usr/bin/env python3
"""Audit: our Java names only classes and members that exist, without a compiler.

Most of the pack's Java lands unbuilt ("write the code and we'll test it later", AGENTS.md), so a class renamed or
an enum constant dropped in one lane leaves another lane's file pointing at nothing, and only Ian's next build says
so. This reads every `com.cybersicilian.*` source under mods/ and libs/ and fails on:

- an import (plain, static or wildcard) of one of our classes, nested types or packages that does not exist;
- `Type.member` where `Type` is one of our top-level classes (imported or in the same package) and `member` is
  declared nowhere in it or in any of our superclasses and interfaces (on 2026-12-11 `RoomType.GATEHOUSE` in
  exile-commons' RoomVerbsTest, a room type that never existed).

It is a token check, not a type checker: a member counts as present when its name appears anywhere in the class's
own source, an outside superclass is assumed to supply anything, and calls on instances are not checked. So it
misses things, but what it reports is real. Enum built-ins (values, valueOf, ordinal, name) always pass.

Run: python3 tools/pack-audit/java_refs.py [PATH...]   (exit 1 lists the offenders; PATHs limit the files reported)
"""
from __future__ import annotations

import os
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OURS = 'com.cybersicilian.'
SKIP_DIRS = {'build', '.gradle', 'generated', 'bin', 'out'}
BUILTINS = {'class', 'this', 'super', 'new', 'values', 'valueOf', 'ordinal', 'name', 'length'}

PACKAGE = re.compile(r'^\s*package\s+([\w.]+)\s*;', re.M)
IMPORT = re.compile(r'^\s*import\s+(static\s+)?([\w.]+?)(\.\*)?\s*;', re.M)
DECL = re.compile(r'\b(?:class|interface|enum|record)\s+([A-Z]\w*)')
SUPERS = re.compile(r'\b(?:extends|implements)\s+([\w.<>,\s?]+?)\s*\{', re.S)
QUALIFIED = re.compile(r'(?<![\w.])([A-Z]\w*)\s*\.\s*([a-zA-Z_]\w*)\b')
TOKEN = re.compile(r'\b([A-Za-z_]\w*)\b')


def strip(src: str) -> str:
    """The source without comments, string and char literals (so names inside them are not read as code)."""
    src = re.sub(r'"""[\s\S]*?"""', '""', src)
    out: list[str] = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith('//', i):
            j = src.find('\n', i)
            i = n if j < 0 else j
        elif src.startswith('/*', i):
            j = src.find('*/', i + 2)
            i = n if j < 0 else j + 2
            out.append(' ')
        elif c in '"\'':
            j = i + 1
            while j < n and src[j] != c and src[j] != '\n':
                j += 2 if src[j] == '\\' else 1
            out.append('""')
            i = j + 1
        else:
            out.append(c)
            i += 1
    return ''.join(out)


class Source:
    def __init__(self, path: Path, text: str):
        self.path = path
        self.text = text
        m = PACKAGE.search(text)
        self.pkg = m.group(1) if m else ''
        self.name = path.stem
        self.fqn = f'{self.pkg}.{self.name}'
        self.code = strip(text)
        self.tokens = set(TOKEN.findall(self.code))
        self.nested = {d for d in DECL.findall(self.code) if d != self.name}
        self.imports: dict[str, str] = {}
        for static, name, star in IMPORT.findall(text):
            if not static and not star:
                self.imports[name.rsplit('.', 1)[1]] = name
        head = self.code[:self.code.find('{') + 1] if '{' in self.code else self.code
        self.supers: list[str] = []
        for group in SUPERS.findall(head):
            flat = re.sub(r'<[^<>]*>', '', re.sub(r'<[^<>]*>', '', group))
            self.supers += [t for t in re.split(r'[,\s]+', flat) if t[:1].isupper()]


class Index:
    def __init__(self, sources: list[Source]):
        self.by_fqn = {s.fqn: s for s in sources}
        self.packages: dict[str, set[str]] = defaultdict(set)
        for s in sources:
            self.packages[s.pkg].add(s.name)

    def exists(self, name: str) -> bool:
        """A top-level class, or a nested chain under one (Reward.Title.Rank)."""
        if name in self.by_fqn:
            return True
        parts = name.split('.')
        for i in range(len(parts) - 1, 0, -1):
            top = self.by_fqn.get('.'.join(parts[:i]))
            if top is not None:
                return all(p in top.tokens for p in parts[i:])
        return False

    def resolve(self, simple: str, src: Source) -> str | None:
        if simple in src.imports:
            return src.imports[simple]
        if simple in self.packages.get(src.pkg, ()):
            return f'{src.pkg}.{simple}'
        return None

    def has_member(self, fqn: str, member: str, seen: frozenset[str] = frozenset()) -> bool:
        src = self.by_fqn.get(fqn)
        if src is None or fqn in seen:
            return True  # not ours, or a loop: assume it is there
        if member in src.tokens:
            return True
        for sup in src.supers:
            target = self.resolve(sup.split('.')[0], src)
            if target is None or self.has_member(target, member, seen | {fqn}):
                return True  # an outside superclass may supply it
        return False


def problems(src: Source, index: Index) -> list[str]:
    out = []
    for static, name, star in IMPORT.findall(src.text):
        if not name.startswith(OURS):
            continue
        if star:
            if name not in index.packages and not index.exists(name):
                out.append(f'import of a missing package or class: {name}.*')
        elif static:
            cls, member = name.rsplit('.', 1)
            if not index.exists(cls):
                out.append(f'static import of a missing class: {name}')
            elif cls in index.by_fqn and not index.has_member(cls, member):
                out.append(f'static import of a missing member: {name}')
        elif not index.exists(name):
            out.append(f'import of a missing class: {name}')
    for cls, member in sorted(set(QUALIFIED.findall(src.code))):
        if member in BUILTINS or cls in src.nested:
            continue
        target = index.resolve(cls, src)
        if target and target in index.by_fqn and not index.has_member(target, member):
            out.append(f'{cls}.{member}: {target} has no member {member}')
    return out


def load(root: Path) -> list[Source]:
    sources = []
    for top in ('mods', 'libs'):
        for dirpath, dirnames, filenames in os.walk(root / top):
            dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
            for f in filenames:
                if f.endswith('.java'):
                    p = Path(dirpath) / f
                    sources.append(Source(p, p.read_text(encoding='utf-8', errors='replace')))
    return sources


def main(argv: list[str]) -> int:
    sources = load(ROOT)
    index = Index(sources)
    wanted = {str((Path.cwd() / a).resolve()) for a in argv}
    bad = 0
    for src in sources:
        if not src.fqn.startswith(OURS) or (wanted and str(src.path.resolve()) not in wanted):
            continue
        for p in problems(src, index):
            print(f'{src.path.relative_to(ROOT)}: {p}')
            bad += 1
    if bad:
        print(f'{bad} reference(s) to classes or members that do not exist (would not compile)')
        return 1
    print(f'java_refs: {len(sources)} sources, every checked import and Type.member resolves')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
