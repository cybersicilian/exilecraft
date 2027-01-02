#!/usr/bin/env python3
"""Compare statically recognizable Exile Core registrations at two Git revisions."""
import argparse
import json
import re
import subprocess

ROOT = 'mods/exile-core/src/main/java/'
DECL = re.compile(r'DeferredRegister(?:\.(Blocks|Items|DataComponents)|\s*<\s*(BlockEntityType\s*<\s*\?>\s*>))\s+(\w+)\s*=')
CALL = re.compile(r'\b(\w+)\.(register(?:Block|Item|SimpleBlockItem|SimpleItem|ComponentType)?)\s*\(\s*([^,\n)]+)')
BLOCK = re.compile(r'DeferredBlock\s*<[^>]+>\s+(\w+)\s*=\s*\w+\.registerBlock\(\s*"([^"]+)"')
LITERAL = re.compile(r'^"([a-z0-9_./-]+)"$')
KINDS = ('block', 'item', 'block_entity', 'component')


def inventory(sources):
    found = {kind: {} for kind in KINDS}
    unresolved = []
    for path, source in sources.items():
        registers = {m.group(3): {'Blocks': 'block', 'Items': 'item', 'DataComponents': 'component', None: 'block_entity'}[m.group(1)] for m in DECL.finditer(source)}
        blocks = dict(BLOCK.findall(source))
        for m in CALL.finditer(source):
            owner, method, expr = m.groups()
            if owner not in registers:
                continue
            kind = registers[owner]
            expr = expr.strip()
            # register(modBus) attaches the deferred register, not an entry.
            if method == 'register' and expr in ('modBus', 'bus', 'eventBus'):
                continue
            match = LITERAL.fullmatch(expr)
            name = match.group(1) if match else (blocks.get(expr) if method == 'registerSimpleBlockItem' else None)
            line = source.count('\n', 0, m.start()) + 1
            if name:
                found[kind].setdefault(name, []).append({'path': path, 'line': line})
            else:
                unresolved.append({'kind': kind, 'path': path, 'line': line, 'expression': expr, 'method': method})
    return {'registrations': found, 'unresolved': unresolved}


def sources_at(revision):
    paths = subprocess.check_output(['git', 'grep', '-l', 'DeferredRegister', revision, '--', ROOT], text=True).splitlines()
    paths = [p.split(':', 1)[1] for p in paths]
    return {p: subprocess.check_output(['git', 'show', f'{revision}:{p}'], text=True)
            for p in paths if p.endswith('.java')}


def compare(old, new):
    a, b = inventory(old), inventory(new)
    return {'missing': {kind: [{'id': name, 'old': locations} for name, locations in sorted(a['registrations'][kind].items()) if name not in b['registrations'][kind]] for kind in KINDS},
            'counts': {kind: {'old': len(a['registrations'][kind]), 'new': len(b['registrations'][kind])} for kind in KINDS},
            'unresolved': {'old': a['unresolved'], 'new': b['unresolved']}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--old', default='0dfe37565')
    parser.add_argument('--new', default='HEAD')
    args = parser.parse_args()
    result = compare(sources_at(args.old), sources_at(args.new))
    result['revisions'] = {'old': args.old, 'new': args.new}
    print(json.dumps(result, indent=2))
    return 1 if any(result['missing'].values()) or any(result['unresolved'].values()) else 0


if __name__ == '__main__':
    raise SystemExit(main())
