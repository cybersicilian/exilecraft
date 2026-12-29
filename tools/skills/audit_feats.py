#!/usr/bin/env python3
"""Inventory feat integration evidence; references are leads, not proof of behavior (#98).

Run with --missing to show feats with neither a character effect row nor a production
Java string reference. Inspect each effect and its call sites against the feat text.
"""
import argparse
import json
import re
from pathlib import Path

from check_perks import DATA, ROOT
from check_pool import active_feats

# Keep string literals intact while discarding both kinds of Java comments.
JAVA_TOKEN = re.compile(r'"(?:\\.|[^"\\])*"|/\*.*?\*/|//[^\n]*', re.S)

def literals(source):
    return [m.group() for m in JAVA_TOKEN.finditer(source) if m.group().startswith('"')]


def audit(feats, effects, sources):
    """Return each feat's configured effect and production files naming its id."""
    rows = []
    source_literals = {path: set(literals(source)) for path, source in sources.items()}
    for feat in feats:
        feat_id = feat['id']
        literal = '"' + feat_id + '"'
        refs = sorted(path for path, tokens in source_literals.items() if literal in tokens)
        rows.append((feat_id, effects.get(feat_id), refs))
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--missing', action='store_true')
    args = parser.parse_args()
    feats = [f for f in active_feats(DATA) if not f.get('knack')]
    effects = json.loads((DATA / 'characters/feats.json').read_text())['feats']
    paths = [*ROOT.glob('mods/*/src/main/java/**/*.java'), *ROOT.glob('libs/*/src/main/java/**/*.java')]
    sources = {str(p.relative_to(ROOT)): p.read_text(encoding='utf-8', errors='ignore')
               for p in paths if not p.name.endswith('GameTest.java')}
    rows = audit(feats, effects, sources)
    # A verb declaration only routes ownership. Check for a production implementation too.
    production = set().union(*(literals(source) for source in sources.values()))
    unwired = [v for row in effects.values() for v in row.get('verbs', []) if f'"{v}"' not in production]
    for verb in unwired:
        print(f'Missing production reference for {verb}')
    for feat_id, effect, refs in rows:
        if args.missing and (effect or refs):
            continue
        print(f'{feat_id}: effects={json.dumps(effect, sort_keys=True) if effect else "none"}')
        for ref in refs:
            print(f'  {ref}')
    missing = sum(not effect and not refs for _, effect, refs in rows)
    print(f'{len(rows)} feats; {missing} without effect rows or literal references; behavior requires review')
    return int(bool(missing or unwired))


if __name__ == '__main__':
    raise SystemExit(main())
