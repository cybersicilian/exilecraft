#!/usr/bin/env python3
"""Z-fighting audit for block and item models (the geometry is tools/model-preview/coplanar.py).

Reads every block and item model the pack can load, in load order (vanilla's client jar, then the pack's jars and
resource packs from an instance folder with `--run`, then our mods, data packs and resource packs, later layers
winning), resolves each model's parent chain to its elements, and reports `coplanar`, `boundary` and `spill` hits
(see coplanar.py). A spill is answered when a blockstate places the model in a list of several heights (the game picks
one by position, so neighbours mostly differ). Models whose elements are vanilla's are vanilla's design and skipped.

Exit 1 when any model whose winning copy is ours has a hit; `--all` also lists third-party models. `--fix` separates
the coplanar and boundary hits in our model files in place (spills are left to the blockstate or a hand edit); a
model made by a generator is fixed there too, since `works_kit.model` separates what it writes.

    python3 tools/pack-audit/zfight.py [--run INSTANCE] [--all] [--json] [--fix]
"""
import argparse
import copy
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/model-preview'))
from coplanar import check, separate  # noqa: E402

VANILLA = Path.home() / 'Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar'
OVERRIDES = ROOT / 'mods/exile-core/src/main/resources/assets'
DEFAULT_RUN = ROOT.parent / 'fg27-build/instances/fg27-test-all'
# Known-harmless hits, each with its reason: 'namespace:path' -> reason.
PALM = ("Dynamic Trees' palm crown: a 3-block cross of fronds, one per tree; two crowns would have to stand in one row "
        "at one height, a block apart, to meet")
EXEMPT: dict[str, str] = {f'exile_core:block/{p}palm_core_top': PALM for p in ('', 'coconut_', 'date_', 'fan_')}


def model_id(path: str) -> str | None:
    """'assets/ns/models/block/x.json' -> 'ns:block/x' (block and item models only)."""
    parts = path.split('/')
    if len(parts) < 5 or parts[0] != 'assets' or parts[2] != 'models' or not path.endswith('.json'):
        return None
    if parts[3] not in ('block', 'item'):
        return None
    return f"{parts[1]}:{'/'.join(parts[3:])[:-5]}"


def norm(ref: str) -> str:
    ref = ref.split('#')[0]
    return ref if ':' in ref else f'minecraft:{ref}'


class Models:
    """Model JSON by id, later layers winning; `origin` records which layer each winning copy came from."""

    def __init__(self) -> None:
        self.raw: dict[str, dict] = {}
        self.origin: dict[str, str] = {}
        self.ours: set[str] = set()
        self.path: dict[str, Path] = {}
        self.spread: set[str] = set()

    def add(self, mid: str, text: bytes | str, origin: str, ours: bool) -> None:
        try:
            data = json.loads(text)
        except (ValueError, UnicodeDecodeError):
            return
        if not isinstance(data, dict):
            return
        self.raw[mid], self.origin[mid] = data, origin
        if ours:
            self.path[mid] = Path(origin) if Path(origin).is_absolute() else ROOT / origin
        (self.ours.add if ours else self.ours.discard)(mid)

    def add_zip(self, path: Path, ours: bool = False) -> None:
        try:
            with zipfile.ZipFile(path) as z:
                for name in z.namelist():
                    mid = model_id(name)
                    if mid:
                        self.add(mid, z.read(name), path.name, ours)
        except (zipfile.BadZipFile, OSError):
            pass

    def add_tree(self, base: Path, ours: bool = True) -> None:
        assets = base / 'assets'
        if not assets.is_dir():
            return
        for f in assets.glob('*/models/**/*.json'):
            mid = model_id(f.relative_to(base).as_posix())
            if mid:
                self.add(mid, f.read_bytes(), str(f.relative_to(ROOT) if f.is_relative_to(ROOT) else f), ours)

    def loader(self, mid: str, seen: frozenset = frozenset()) -> bool:
        """The model, or a parent, is drawn by a custom loader: its elements are not what the game shows."""
        data = self.raw.get(mid)
        if data is None or mid in seen:
            return False
        if 'loader' in data:
            return True
        parent = data.get('parent')
        return self.loader(norm(parent), seen | {mid}) if isinstance(parent, str) else False

    def elements(self, mid: str, seen: frozenset = frozenset()) -> list | None:
        """The model's effective elements: its own, else its nearest parent's."""
        data = self.raw.get(mid)
        if data is None or mid in seen:
            return None
        if 'elements' in data:
            return data['elements'] if isinstance(data['elements'], list) else None
        parent = data.get('parent')
        return self.elements(norm(parent), seen | {mid}) if isinstance(parent, str) else None


def _src(self: 'Models', mid: str, seen: frozenset = frozenset()) -> str:
    """The id of the model whose elements `mid` uses (vanilla's are vanilla's design, not ours to fix)."""
    data = self.raw.get(mid)
    if data is None or mid in seen or 'elements' in data:
        return mid
    p = data.get('parent')
    return _src(self, norm(p), seen | {mid}) if isinstance(p, str) else mid


Models.element_source = _src


def load(run: Path | None) -> Models:
    m = Models()
    if VANILLA.is_file():
        m.add_zip(VANILLA)
    if run and (run / 'mods').is_dir():
        for jar in sorted((run / 'mods').glob('*.jar')):
            m.add_zip(jar)
    if run and (run / 'resourcepacks').is_dir():
        for rp in sorted((run / 'resourcepacks').iterdir()):
            m.add_zip(rp) if rp.suffix == '.zip' else m.add_tree(rp, ours=False)
    for res in sorted(ROOT.glob('mods/*/src/main/resources')):
        m.add_tree(res)
    for base in sorted(ROOT.glob('datapacks/*')) + sorted(ROOT.glob('pack/resourcepacks/*')):
        if base.is_dir():
            m.add_tree(base)
    return m


def audit(m: Models, include_all: bool) -> dict[str, list[str]]:
    out = {}
    for mid in sorted(m.raw):
        if mid in EXEMPT or (not include_all and mid not in m.ours):
            continue
        els = m.elements(mid)
        if not els or m.loader(mid) or (mid in m.ours and m.element_source(mid).startswith('minecraft:')):
            continue
        hits = check(els, mid.split(':', 1)[1].startswith('block/'))
        if any(h.startswith('spill') for h in hits) and mid in m.spread:
            hits = [h for h in hits if not h.startswith('spill')]
        if hits:
            out[mid] = hits
    return out


def spread_models(m: Models, run: Path | None) -> set[str]:
    """Models a winning blockstate places as a weighted list (several heights), which answers a spill."""
    states: dict[str, dict] = {}

    def take(name: str, text: bytes) -> None:
        parts = name.split('/')
        if len(parts) == 4 and parts[0] == 'assets' and parts[2] == 'blockstates' and name.endswith('.json'):
            try:
                states[f'{parts[1]}:{parts[3][:-5]}'] = json.loads(text)
            except ValueError:
                pass
    if run and (run / 'mods').is_dir():
        for jar in sorted((run / 'mods').glob('*.jar')):
            try:
                with zipfile.ZipFile(jar) as z:
                    for n in z.namelist():
                        if '/blockstates/' in n:
                            take(n, z.read(n))
            except (zipfile.BadZipFile, OSError):
                pass
    for res in sorted(ROOT.glob('mods/*/src/main/resources')):
        for f in res.glob('assets/*/blockstates/*.json'):
            take(f.relative_to(res).as_posix(), f.read_bytes())
    spread = set()
    for st in states.values():
        for v in (st.get('variants') or {}).values() if isinstance(st, dict) else []:
            if isinstance(v, list) and len(v) > 1:
                spread |= {norm(x['model']) for x in v if isinstance(x, dict) and 'model' in x}
    # A spread variant's models are siblings of the spilled one; the spill lives in their shared parent.
    parents = set()
    for mid in spread:
        cur, seen = mid, set()
        while cur in m.raw and cur not in seen:
            seen.add(cur)
            parents.add(cur)
            p = m.raw[cur].get('parent')
            cur = norm(p) if isinstance(p, str) else ''
    return spread | parents


NUM = re.compile(r'-?\d+(?:\.\d+)?(?:[eE][-+]?\d+)?')


def _num(v) -> str:
    return str(int(v)) if float(v).is_integer() else repr(round(float(v), 4))


def patch(data: dict, before: str) -> str | None:
    """The file's own text with only the moved coordinates rewritten, or None when it cannot be matched up."""
    els = data.get('elements') or []
    out = before
    for key in ('from', 'to'):
        spots = list(re.finditer(r'"%s"\s*:\s*\[([^\]]*)\]' % key, out))
        if len(spots) != len(els):
            return None
        for spot, el in reversed(list(zip(spots, els))):
            nums = list(NUM.finditer(spot.group(1)))
            if len(nums) != 3:
                return None
            inner = spot.group(1)
            for n, v in reversed(list(zip(nums, el[key]))):
                if abs(float(n.group()) - float(v)) > 1e-9:
                    inner = inner[:n.start()] + _num(v) + inner[n.end():]
            out = out[:spot.start(1)] + inner + out[spot.end(1):]
    return out


def dump(data: dict, before: str) -> str:
    """The separated model in the file's own layout: its text patched where it moved when the elements were its own,
    else (elements newly copied from a parent) two-space JSON with arrays of numbers on one line."""
    patched = patch(data, before) if before and 'elements' in json.loads(before) else None
    if patched is not None:
        return patched
    text = json.dumps(data, indent=2).replace('\n', '\r\n' if '\r\n' in before else '\n')
    text = re.sub(r'\[\s*([-\d.eE,\s]+?)\s*\]', lambda g: '[' + ', '.join(g.group(1).split()).replace(',,', ',') + ']', text)
    return text + ('\r\n' if '\r\n' in before else '\n')


def fix(m: 'Models', found: dict[str, list[str]]) -> int:
    """Separate the hits of each of our models that has its own elements, rewriting its file."""
    n = 0
    for mid in found:
        data = m.raw[mid]
        if mid not in m.ours or mid not in m.path or m.loader(mid):
            continue
        # A model of ours drawing a third-party parent's elements takes its own, separated, copy of them.
        own = isinstance(data.get('elements'), list)
        if not own and m.element_source(mid) in m.ours:
            continue  # fixed where its elements are, in our parent
        els = data['elements'] if own else copy.deepcopy(m.elements(mid) or [])
        if els and separate(els, mid.split(':', 1)[1].startswith('block/')):
            data['elements'] = els
            before = m.path[mid].read_bytes().decode()
            with open(m.path[mid], 'w', newline='') as f:  # keeps the file's own line endings
                f.write(dump(data, before))
            n += 1
    return n


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--run', type=Path, default=DEFAULT_RUN, help='instance folder whose mods/ are the pack jars')
    ap.add_argument('--all', action='store_true', help='also list third-party models')
    ap.add_argument('--json', action='store_true')
    ap.add_argument('--fix', action='store_true', help='separate coplanar and boundary hits in our model files')
    ap.add_argument('--override', nargs='+', metavar='ID', default=[],
                    help="write separated copies of these third-party models into Exile Core's assets (it must load "
                         'after their mod: a dependency with ordering AFTER in its neoforge.mods.toml)')
    a = ap.parse_args(argv)
    run = a.run if a.run and a.run.is_dir() else None
    m = load(run)
    m.spread = spread_models(m, run)
    for mid in a.override:
        ns, path = mid.split(':', 1)
        data = copy.deepcopy(m.raw[mid])
        data['elements'] = copy.deepcopy(m.elements(mid) or [])
        if separate(data['elements'], path.startswith('block/')):
            out = OVERRIDES / ns / 'models' / f'{path}.json'
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_text(dump(data, ''))
            m.add(mid, out.read_bytes(), str(out.relative_to(ROOT)), True)
            print(f'override written: {out.relative_to(ROOT)}', file=sys.stderr)
    found = audit(m, a.all)
    if a.fix:
        fixed = fix(m, found)
        print(f'separated faces in {fixed} model file(s)', file=sys.stderr)
        found = audit(m, a.all)
    if a.json:
        print(json.dumps({k: {'origin': m.origin[k], 'ours': k in m.ours, 'hits': v} for k, v in found.items()},
                         indent=1))
    else:
        for mid, hits in found.items():
            print(f"{mid}  [{'ours' if mid in m.ours else m.origin[mid]}]")
            for h in hits:
                print(f'  {h}')
        print(f'{len(found)} model(s) with hits; {len(m.raw)} models read'
              f"{'' if run else ' (no --run: pack jars not read, parents may be missing)'}", file=sys.stderr)
    return 1 if any(k in m.ours for k in found) else 0


if __name__ == '__main__':
    sys.exit(main())
