#!/usr/bin/env python3
"""Audit formed model references from a frame-layout CSV; no game or generated files required.

Usage: python3 tools/multiblocks/gametest/artwork_probe.py CANDIDATE [MAIN]
Candidate takes precedence; MAIN supplies definitions and assets absent from a snapshot.
The JSON report is written to stdout. Runtime motion and visibility require client verification.
"""
import csv
import json
import sys
from pathlib import Path

RENDERER = 'mods/exile-core/src/main/java/com/cybersicilian/exile_core/multiblock/form/client/FormedBodyRenderer.java'


def index(roots, pattern):
    result = {}
    for root in roots:
        for p in sorted(root.glob(pattern)):
            # Namespace is the directory immediately below data or assets.
            parts = p.parts
            marker = 'data' if '/data/' in p.as_posix() else 'assets'
            i = len(parts) - 1 - parts[::-1].index(marker)
            namespace = parts[i + 1]
            if marker == 'data':
                key = namespace + ':' + Path(*parts[i + 4:]).as_posix().removesuffix('.json')
            else:
                rel = Path(*parts[i + 3:]).as_posix()
                key = namespace + ':' + rel.removesuffix('.json')
            result.setdefault(key, p)
    return result


def load(path):
    return json.loads(path.read_text(encoding='utf-8'))


def hierarchy(model_id, models):
    chain, seen = [], set()
    while model_id:
        if ':' not in model_id:
            model_id = 'minecraft:' + model_id
        if model_id in seen:
            return chain, 'parent cycle: ' + model_id
        seen.add(model_id)
        path = models.get(model_id)
        if path is None:
            # Vanilla parents are supplied by Minecraft, not this source tree.
            return chain, None if model_id.startswith('minecraft:') else 'missing model: ' + model_id
        data = load(path)
        chain.append({'id': model_id, 'file': str(path), 'elements': len(data.get('elements', []))})
        model_id = data.get('parent')
    return chain, None


def main():
    if len(sys.argv) not in (2, 3):
        sys.exit(__doc__)
    roots = [Path(p).resolve() for p in sys.argv[1:]]
    layouts = roots[0] / 'docs/multiblocks/frame_layouts.csv'
    definitions = index(roots, 'mods/*/src/main/resources/data/*/exile/multiblocks/**/*.json')
    models = index(roots, 'mods/*/src/main/resources/assets/*/models/**/*.json')
    rows = list(csv.DictReader(layouts.open(encoding='utf-8', newline='')))
    report = []
    for row in rows:
        ident = row['id']
        path = definitions.get(ident)
        if not path:
            report.append({'id': ident, 'classification': 'unresolved', 'issues': ['definition missing']})
            continue
        form = load(path).get('form')
        if not form:
            continue  # Native structures are not formed designs.
        issues, objects = [], []
        signature = form.get('signature')
        refs = [('body', form.get('model'))]
        if signature:
            refs.append(('signature', signature.get('model')))
        refs.extend(('dress', d.get('model')) for d in form.get('dress', []))
        for role, model_id in refs:
            if not model_id:
                issues.append('missing ' + role + ' model reference')
                continue
            chain, error = hierarchy(model_id, models)
            objects.append({'role': role, 'hierarchy': chain})
            if error:
                issues.append(role + ': ' + error)
            elif chain and not any(entry['elements'] for entry in chain):
                issues.append(role + ': no elements in model hierarchy')
        if signature:
            motion = signature.get('motion', 'spin').lower()
            if motion not in ('spin', 'rock', 'lift', 'slide'):
                issues.append('unknown motion: ' + motion)
            if motion != 'spin' and not signature.get('swing', 0):
                issues.append('non-rotating channel: zero amplitude')
            state = 'inactive' if any('zero amplitude' in issue for issue in issues) else ('unresolved' if issues else 'animated')
            source = RENDERER + ' (signature; active state and timing govern movement)'
        else:
            state = 'no signature animation'
            source = RENDERER + ' (dress layers may still move or change visibility)'
        report.append({'id': ident, 'definition': str(path), 'classification': state,
                       'motion': signature.get('motion', 'spin') if signature else None,
                       'animation_file': 'not used by this formed-model renderer',
                       'source': source, 'models': objects, 'issues': issues})
    print(json.dumps({'layout_rows': len(rows), 'formed_or_unresolved': len(report), 'designs': report}, indent=2))


if __name__ == '__main__':
    main()
