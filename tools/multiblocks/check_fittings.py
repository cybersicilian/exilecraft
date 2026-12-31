"""Audit the physical service points, including all sizes and their occupied interiors."""
import argparse
import json
import subprocess
import tempfile
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
DELTAS = dict(north=(0,0,-1), south=(0,0,1), west=(-1,0,0), east=(1,0,0), up=(0,1,0), down=(0,-1,0))


def read(path):
    return json.loads(path.read_text())


def rotate(pos, turns):
    x, y, z = pos
    for _ in range(turns):
        x, z = -z, x
    return x, y, z


def interior(match):
    return all(v in ('any', 'air') for v in (match if isinstance(match, list) else [match]))


def sample(profiles):
    source = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/multiblock/form/StrokeTrack.java"
    tracks = [','.join(map(str, p['stroke'])) for p in profiles.values() if 'stroke' in p]
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(['javac', '-J-Xmx160m', '-proc:none', '-d', tmp, str(source),
                        str(Path(__file__).with_name('StrokeTrackCheck.java'))], check=True)
        subprocess.run(['java', '-Xmx64m', '-cp', tmp, 'StrokeTrackCheck', *tracks], check=True)


def catalogue():
    """One review row per layout, including variants whose drives differ from the parent."""
    profiles = read(DATA / "fittings/works.json")
    services = {}
    root = "mods/*/src/main/resources/data/*/exile/"
    for path in ROOT.glob(root + "machine_services/*.json"):
        rules = read(path)
        for rule in rules["assemblies"].values():
            for group in rule["groups"]:
                for host in rules["groups"][group]:
                    services.setdefault(host, set()).add(rule["kind"])
    print("Family", "Layout", "W×D×H", "Drive", "Layers", "Fittings", "Services", sep="\t")
    for path in sorted(ROOT.glob(root + "multiblocks/*.json")):
        data = read(path)
        form = data.get("form", {})
        family = path.parents[2].name + ":" + form.get("group", path.stem)
        layers = data["layers"]
        size = (len(layers[0][0]), len(layers[0]), len(layers))
        drive = form.get("signature", {}).get("part", "—")
        parts = [layer["model"].split("/")[-1].removeprefix(path.stem + "_") for layer in form.get("dress", [])]
        mounts = [a["role"] for a in profiles.get(family, {}).get("mounts", [])]
        print(family, path.stem, "×".join(map(str, size)), drive, ", ".join(dict.fromkeys(parts)),
              ", ".join(mounts or data.get("addons", {})), ", ".join(sorted(services[family])), sep="\t")


def check():
    profiles = read(DATA / "fittings/works.json")
    lang = read(DATA.parents[2] / "assets/exile_core/lang/en_us.json")
    links = {k.removeprefix("exile_core.machine.port.") for k in lang
             if k.startswith("exile_core.machine.port.") and k + ".help" in lang}
    used, count, roles, watched = set(), 0, Counter(), []
    for path in sorted(ROOT.glob("mods/*/src/main/resources/data/*/exile/multiblocks/*.json")):
        data = read(path)
        if "form" not in data:
            assert data.get('addon_slots') and data.get('addons'), path
            watched.append(path.stem)
            continue
        form = data["form"]
        family = path.parents[2].name + ":" + form.get("group", path.stem)
        used.add(family)
        count += 1
        p = profiles[family]
        cells = {(x,y,z): key for y,layer in enumerate(data['layers']) for z,row in enumerate(layer)
                 for x,key in enumerate(row) if key != ' '}
        controller = data['controller']
        keep = form.get('keep', [])
        def order(item):
            return 0 if item[1] == controller else 2 if item[1] in keep else 1
        parts = {pos: form['parts'].get(key, 'core' if key == controller else 'frame')
                 for pos, key in sorted(cells.items(), key=order)
                 if key in keep or not interior(data['keys'][key])}
        assert p['instrument'] in parts.values(), (path.name, p['instrument'])
        control = form['control']
        # The action part can stay centered while the classic display occupies an upright.
        station = control.get('station', control['part'])
        for role in (control['part'], station):
            assert any(name == role and cells[pos] not in keep for pos, name in parts.items()), (path, role)
        plate = next(pos for pos, name in parts.items() if name == station)
        assert cells[plate] not in keep, (path, control)
        for part, connections in p.get('ports', {}).items():
            assert part in parts.values(), (path, part)
            assert connections and len(connections) == len(set(connections)), (path, part)
            assert set(connections) <= links, (path, part, set(connections) - links)
        if 'process' in form:
            for part in ('plate', 'bed'):
                assert any(name == part and cells[pos] not in keep for pos, name in parts.items()), (path, part)
        mounts = {a['role']: a for a in p['mounts']}
        assert len(mounts) == len(p['mounts'])
        if 'process' in form:
            keys = p['stroke']
            assert 2 <= len(keys) <= 32 and keys[0] == 0 and any(keys)
            assert all(isinstance(v, int) and -800 <= v <= 800 for v in keys)
            if form['signature']['motion'] == 'spin':
                assert keys[-1] % 100 == 0
            else:
                assert keys[-1] == 0 and all(abs(v) <= 100 for v in keys)
            assert set(p['accepts']) == {'speed','extender'}
            assert ('deliver' if 'output' in form['process'] else 'patient') in mounts
        if family == 'exile_core:machine_shop':
            assert mounts['laser']['block'] == 'oritech:laser_arm_block'
        if family == 'exile_core:gas_wash_plant':
            assert mounts['acid']['block'] == 'oritech:pump_block'
        roles.update(mounts.keys())
        assert set(mounts) <= {'chime', 'dispatch', 'deliver', 'patient', 'laser', 'acid', 'brake', 'release', 'gutter', 'exhaust'}
        expected = {}
        for turns in range(4):
            occupied = {rotate(pos, turns) for pos in cells}
            above = tuple(a+b for a,b in zip(rotate(plate, turns), rotate(DELTAS[control['face']], turns)))
            assert above not in {rotate(pos, turns) for pos in parts}, (path, control, turns)
            sites = {above}
            for role, mount in mounts.items():
                assert (station, control.get('face')) != (mount['part'], mount['face']), path
                delta = rotate(DELTAS[mount['face']], turns)
                def projection(pos):
                    return sum(a*b for a,b in zip(pos,delta))
                edge = max(map(projection, occupied))
                base = next((rotate(pos, turns) for pos, name in parts.items()
                             if name == mount['part'] and projection(rotate(pos, turns)) == edge), None)
                assert base, (path, role, turns)
                match = tuple(a+b for a,b in zip(base,delta))
                assert match not in occupied and match not in sites, (path, mount, match)
                assert match == rotate(expected.setdefault(role, match), turns)
                if role == 'patient':
                    assert match[1] == 0 and (match[0],1,match[2]) not in occupied, path
                sites.add(match)
    stamps = [s for r in read(DATA / "structure_rewrites/stations.json")['rules'] for s in r.get('stamps', [])]
    assert stamps and all(s.get('aisle_height') == 2 for s in stamps)
    print(f"{count * 4} orientations, {len(stamps)} station stamps, watched controllers {watched}")
    assert used == profiles.keys(), set(profiles) - used
    print(f'{count} layouts, {len(used)} families. {dict(roles)}')


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--motion', action='store_true', help='also sample every animation with the Java renderer interpolator')
    parser.add_argument('--catalogue', action='store_true', help='print a tab-separated layout and service inventory')
    args = parser.parse_args()
    if args.catalogue:
        catalogue()
        raise SystemExit(0)
    check()
    if args.motion:
        sample(read(DATA / "fittings/works.json"))
