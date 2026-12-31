#!/usr/bin/env python3
"""Check native-controller CSV evidence against installed mod jars.

Example: python3 tools/multiblocks/native_assets.py --csv celes.csv --csv oritech.csv
    --csv create.csv --jars /path/to/mods

Existence checks do not establish registration, renderer bindings, formation,
resource use at runtime, or coverage of dynamic models. Those remain unresolved.
Exit 1 for warnings, 2 for invalid inputs; ordinary nonassemblies are excluded.
"""
import argparse
import collections
import csv
import json
import re
import sys
import zipfile
from pathlib import Path

ASSET = re.compile(r'assets/[\w./-]+\.json')
CLASS = re.compile(r'\b(?:[a-zA-Z_$][\w$]*\.)*[A-Z][\w$]*(?:Renderer|Visual|Entity|BE)\b')
RESOURCE = re.compile(r'([\w.-]+):([\w./-]+)')
REQUIRED = {'controller_id', 'entity_class', 'geometry', 'animation', 'renderer', 'eligibility'}


def references(value, key):
    if isinstance(value, dict):
        for k, v in value.items():
            if k == key and isinstance(v, str):
                yield v
            yield from references(v, key)
    elif isinstance(value, list):
        for v in value:
            yield from references(v, key)


class Index:
    def __init__(self, directory):
        self.files = collections.defaultdict(list)
        self.archives = []
        for path in sorted(directory.glob('*.jar')):
            jar = zipfile.ZipFile(path)
            self.archives.append(jar)
            for name in jar.namelist():
                self.files[name].append(jar)
        if not self.archives:
            raise ValueError(f'no jars in {directory}')

    def close(self):
        for jar in self.archives:
            jar.close()

    def read_json(self, path, warnings):
        jars = self.files.get(path, [])
        if not jars:
            warnings.append(f'missing resource: {path}')
            return None
        if len(jars) > 1:
            warnings.append(f'ambiguous resource: {path} in {", ".join(j.filename for j in jars)}')
            return None
        try:
            return json.loads(jars[0].read(path))
        except (ValueError, UnicodeError, OSError) as exc:
            warnings.append(f'invalid JSON: {path}: {exc}')
            return None

    def class_check(self, name, warnings):
        if '.' in name:
            matches = [name.replace('.', '/') + '.class']
            matches = [p for p in matches if p in self.files]
        else:
            matches = [p for p in self.files if p.endswith('/' + name + '.class')]
        locations = [(p, j.filename) for p in matches for j in self.files[p]]
        if not locations:
            warnings.append(f'missing class: {name}')
        elif len(locations) > 1:
            warnings.append(f'ambiguous class: {name}: ' + ', '.join(f'{p} in {j}' for p, j in locations))


def check_row(index, row):
    warnings = []
    ident = row['controller_id'].strip()
    if not re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+', ident):
        return [f'invalid controller ID: {ident!r}']
    namespace, block = ident.split(':', 1)
    state_path = f'assets/{namespace}/blockstates/{block}.json'
    state = index.read_json(state_path, warnings)
    models = set(references(state, 'model')) if state is not None else set()
    if state is not None and not models:
        warnings.append(f'no model references in blockstate: {state_path}')
    # Only check explicitly referenced models, not their transitive parents: vanilla,
    # loader-provided and generated models may live outside these mod jars.
    for model in sorted(models):
        ns, path = model.split(':', 1) if ':' in model else ('minecraft', model)
        if ns != 'minecraft' and not path.startswith('builtin/'):
            index.read_json(f'assets/{ns}/models/{path}.json', warnings)
    for field in ('geometry', 'animation'):
        for path in ASSET.findall(row[field]):
            data = index.read_json(path, warnings)
            if field == 'animation' and data is not None and 'keys=' in row[field]:
                keys = row[field].split('keys=', 1)[1].split('|')
                animations = data.get('animations', {}) if isinstance(data, dict) else {}
                for key in keys:
                    if key.strip() not in animations:
                        warnings.append(f'missing animation key: {path}: {key.strip()}')
    if row['geometry'].startswith('blockstate models:'):
        for ns, path in RESOURCE.findall(row['geometry']):
            model = f'{ns}:{path}'
            if model not in models:
                warnings.append(f'cited model absent from blockstate: {model}')
            index.read_json(f'assets/{ns}/models/{path}.json', warnings)
    for field in ('entity_class', 'renderer'):
        for name in CLASS.findall(row[field]):
            index.class_check(name, warnings)
    return list(dict.fromkeys(warnings))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--csv', action='append', required=True, type=Path, help='controller CSV; repeat for each input')
    parser.add_argument('--jars', required=True, type=Path, help='directory containing installed jars')
    args = parser.parse_args()
    index = None
    try:
        index = Index(args.jars)
        total = excluded = unresolved = warning_count = 0
        for path in args.csv:
            with path.open(newline='', encoding='utf-8-sig') as stream:
                reader = csv.DictReader(stream)
                if not reader.fieldnames or not REQUIRED.issubset(reader.fieldnames):
                    raise ValueError(f'{path}: missing columns {sorted(REQUIRED - set(reader.fieldnames or []))}')
                for line, row in enumerate(reader, 2):
                    if any(row.get(key) is None for key in REQUIRED):
                        raise ValueError(f'{path}:{line}: malformed row')
                    if 'nonassembly' in row['eligibility'].lower():
                        excluded += 1
                        print(f'EXCLUDED {path.name}:{line} {row["controller_id"]}: ordinary single block')
                        continue
                    total += 1
                    warnings = check_row(index, row)
                    unresolved += 1
                    print(f'UNRESOLVED {path.name}:{line} {row["controller_id"]}: registration, bindings and runtime behavior not established by archive inspection')
                    for warning in warnings:
                        warning_count += 1
                        print(f'WARNING {path.name}:{line} {row["controller_id"]}: {warning}')
        print(f'SUMMARY checked={total} excluded={excluded} unresolved={unresolved} warnings={warning_count}')
        return 1 if warning_count else 0
    except (OSError, ValueError, zipfile.BadZipFile, csv.Error) as exc:
        print(f'ERROR: {exc}', file=sys.stderr)
        return 2
    finally:
        if index:
            index.close()


if __name__ == '__main__':
    sys.exit(main())
