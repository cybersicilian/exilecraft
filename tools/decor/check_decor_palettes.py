"""Checks the landmark decor palettes (data/*/exile/decor_palettes/*.json, #602).

Fails when an entry names a block the decor ledger hides or cuts (a duplicate the pack took out), when a role has
no vanilla fallback, or a fallback isn't vanilla. With --blocks (tools/decor/block_ids.py's JSON from the pack's
jars) it also fails on ids no jar registers and on state properties the block doesn't have. Every {wood} template
is tried over WOODS for the ledger check, since builders may pick another wood.

Usage: python3 -I tools/decor/check_decor_palettes.py [--blocks blocks.json]
"""
import csv, fnmatch, glob, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped']


def ledger_gone():
    ids, globs = set(), []
    with open(os.path.join(ROOT, 'docs/progression/ledger/decor.csv')) as f:
        for r in csv.DictReader(f):
            if r['change'] in ('hide', 'cut'):
                for it in r['item'].split(';'):
                    it = it.strip()
                    (globs.append(it) if '*' in it else ids.add(it))
    return lambda b: b in ids or any(fnmatch.fnmatch(b, g) for g in globs)


def fill(t, vars_):
    for k, v in vars_.items():
        t = t.replace('{' + k + '}', v)
    return t


def main(argv):
    blocks = None
    if '--blocks' in argv:
        blocks = json.load(open(argv[argv.index('--blocks') + 1]))
    gone = ledger_gone()
    errors = []
    files = sorted(glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/data/*/exile/decor_palettes/*.json')))
    for path in files:
        name = os.path.relpath(path, ROOT)
        p = json.load(open(path))
        vars_ = p.get('vars', {})
        for role, entries in p['roles'].items():
            entries = [e if isinstance(e, dict) else {'block': e} for e in entries]
            if not any(e.get('fallback') for e in entries):
                errors.append(f'{name}: role {role} has no fallback')
            for e in entries:
                t = e['block']
                if e.get('fallback'):
                    if not fill(t, vars_).startswith('minecraft:'):
                        errors.append(f'{name}: {role} fallback {t} is not vanilla')
                    continue
                for wood in (WOODS if '{wood}' in t else [None]):
                    b = fill(t, {**vars_, **({'wood': wood} if wood else {})})
                    if gone(b):
                        errors.append(f'{name}: {role} names {b}, which the decor ledger hides or cuts')
                b = fill(t, vars_)
                if blocks is not None and not b.startswith("minecraft:"):
                    if b not in blocks:
                        errors.append(f'{name}: {role} names {b}, which no jar registers')
                    else:
                        for prop in e.get('state', {}):
                            if prop not in blocks[b]:
                                errors.append(f'{name}: {role} sets {prop} on {b}, which has {blocks[b]}')
    for e in errors:
        print('FAIL', e)
    print(f'{len(files)} palettes, {len(errors)} problems')
    return 1 if errors else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
