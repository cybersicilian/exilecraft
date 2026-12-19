"""Check the pack's structure templates offline: footing (stair headroom, rails on drops, ladder tops, walled-up doors)
and material locality (what each template becomes in each region). docs/footing.md, docs/material-locality.md.

The rules are Exile Core's own Java (`world/footing/Footing`, `world/locality/LocalityTable` and `LocalMaterials`),
compiled here with javac and fed the templates, so there is one implementation. Python only reads the NBT and says what
each block is to someone walking (Footing.Cell), as `FootingStage.cell` does from block classes in game.

    python3 -I tools/structures/structure_checks.py footing [--fixed] [--list N] [PREFIX...]
    python3 -I tools/structures/structure_checks.py locality [--regions desert,coast,...] [PREFIX...]

PREFIX narrows to template ids (exile_command:wayworks_town/hamlet/). By default every template under mods/*/src/main/
resources is read. `footing` exits 1 when a problem the placement stage does not mend is found and `--strict` is given.
"""
from __future__ import annotations

import json
import os
import re
import struct
import subprocess
import sys
import tempfile
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from templates import blocks_of, read_nbt  # noqa: E402

CORE = ROOT / 'mods/exile-core/src/main/java/com/cybersicilian/exile_core/world'
SOURCES = [CORE / 'footing/Footing.java', CORE / 'locality/LocalityTable.java', CORE / 'locality/LocalMaterials.java']
TABLE = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/material_locality/base.json'
CELLS = ['VOID', 'AIR', 'PASS', 'SOLID', 'LOW', 'HIGH', 'STAIR', 'LADDER', 'DOOR', 'GUARD', 'HATCH', 'FLUID', 'KEEP', 'GROUND']
C = {name: i for i, name in enumerate(CELLS)}
FACE = {'east': 0, 'south': 1, 'west': 2, 'north': 3}
_TEMPLATE = re.compile(r'mods/[^/]+/src/main/resources/data/([a-z0-9_.-]+)/structures?/(.+)\.nbt$')

PASSABLE = ('torch', 'button', 'pressure_plate', 'sign', 'banner', 'carpet', 'flower', 'grass', 'fern', 'sapling',
            'rail', 'redstone_wire', 'candle', 'cobweb', 'vine', 'tripwire', 'lever', 'snow', 'moss_carpet', 'dandelion',
            'poppy', 'tulip', 'orchid', 'allium', 'bluet', 'daisy', 'cornflower', 'lily_of_the_valley', 'bush',
            'mushroom', 'roots', 'sprouts', 'pickle', 'kelp', 'seagrass', 'lichen', 'dripleaf_stem', 'petals', 'item_frame')
SOLID_ENDS = ('planks', 'bricks', 'stone', 'cobblestone', '_log', '_wood', '_block', 'terracotta', 'concrete', 'wool',
              'dirt', 'grass_block', 'sand', 'gravel', 'sandstone', 'deepslate', 'tuff', 'calcite', 'andesite', 'diorite',
              'granite', 'basalt', 'blackstone', 'mud', 'tiles', 'glass', 'quartz', 'pillar', 'copper', 'prismarine',
              'podzol', 'mycelium', 'clay', 'ice', 'netherrack', 'end_stone', 'purpur_block', 'hay_block', 'bookshelf',
              'mosaic', 'path', 'farmland', 'shingles', 'thatch', 'plaster', 'leaves', 'stem', 'hyphae', 'ore')
GROUND = ('grass_block', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'mycelium', 'sand', 'red_sand', 'gravel', 'mud',
          'dirt_path', 'farmland', 'moss_block', 'snow_block', 'clay', 'suspicious_sand', 'suspicious_gravel')
KEEP = ('chest', 'barrel', 'furnace', 'smoker', 'bed', 'shulker', 'hopper', 'dispenser', 'dropper', 'spawner', 'lectern',
        'anvil', 'cauldron', 'campfire', 'lantern', 'pot', 'table', 'chair', 'stool', 'shelf', 'counter', 'crate')


def cell(name: str, props: dict) -> tuple[int, int]:
    """(Footing.Cell, facing or -1) for a block, as FootingStage.cell reads it from the block's class in game."""
    path = name.split(':', 1)[-1]
    face = FACE.get(props.get('facing', ''), -1)
    if path in ('air', 'cave_air', 'void_air'):
        return C['AIR'], -1
    if path in ('structure_void', 'structure_block', 'jigsaw'):   # markers the placement removes
        return C['VOID'], -1
    if path in ('water', 'lava', 'bubble_column'):
        return C['FLUID'], -1
    if path in ('ladder', 'scaffolding') or path.endswith('_ladder'):
        return C['LADDER'], -1
    if path.endswith('_door'):
        return C['DOOR'], face
    if path.endswith('_trapdoor'):
        return C['HATCH'], -1
    if path.endswith('_stairs'):
        return (C['STAIR'], face) if props.get('half', 'bottom') == 'bottom' else (C['HIGH'], -1)
    if path.endswith('_slab'):
        kind = props.get('type', 'bottom')
        return C['LOW' if kind == 'bottom' else 'HIGH' if kind == 'top' else 'SOLID'], -1
    if 'wall_' not in path and (path.endswith(('_fence', '_wall', '_pane', '_fence_gate', '_balcony')) or path in (
            'iron_bars', 'glass_pane', 'chain') or 'railing' in path):
        return C['GUARD'], -1
    if path in GROUND:
        return C['GROUND'], -1
    if any(p in path for p in PASSABLE):
        return C['PASS'], -1
    if any(k in path for k in KEEP):
        return C['KEEP'], -1
    if path.endswith(SOLID_ENDS):
        return C['SOLID'], -1
    return C['KEEP'], -1


def local_templates(prefixes: list[str]):
    """(id, nbt root) for every template in the pack's own mods, narrowed to the prefixes."""
    for path in sorted(ROOT.glob('mods/*/src/main/resources/data/*/structure*/**/*.nbt')):
        m = _TEMPLATE.search(path.as_posix())
        if not m:
            continue
        tid = f'{m.group(1)}:{m.group(2)}'
        if prefixes and not any(tid.startswith(p) for p in prefixes):
            continue
        try:
            root = read_nbt(path.read_bytes())
        except (ValueError, IndexError, struct.error, EOFError, OSError):
            continue
        if isinstance(root, dict) and 'blocks' in root:
            yield tid, root


def classpath() -> str:
    jars = []
    caches = Path.home() / '.gradle/caches/modules-2/files-2.1'
    for group, name in (('com.google.code.gson', 'gson'), ('com.google.code.findbugs', 'jsr305')):
        found = [j for j in (caches / group / name).glob('*/*/*.jar') if 'sources' not in j.name]
        found.sort(key=lambda j: tuple(int(n) for n in re.findall(r'\d+', j.parent.parent.name)))
        if not found:
            sys.exit(f'{name} is not in the Gradle cache; build the pack once first')
        jars.append(str(found[-1]))
    return os.pathsep.join(jars)


PROBE = r'''
import com.cybersicilian.exile_core.world.footing.Footing;
import com.cybersicilian.exile_core.world.locality.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Probe {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("footing")) footing(Path.of(a[1])); else locality(a);
    }

    static void footing(Path dir) throws Exception {
        Footing.Cell[] kinds = Footing.Cell.values();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.grid")) {
            for (Path f : files) {
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(f)))) {
                    String id = in.readUTF();
                    int w = in.readInt(), h = in.readInt(), d = in.readInt();
                    Footing g = new Footing(w, h, d);
                    for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
                        int c = in.readByte(), face = in.readByte();
                        g.set(x, y, z, kinds[c], face);
                    }
                    Footing.Plan p = g.plan(true);
                    StringBuilder s = new StringBuilder("{\"id\":\"" + id + "\",\"findings\":[");
                    for (int i = 0; i < p.findings().size(); i++) {
                        Footing.Finding fi = p.findings().get(i);
                        s.append(i == 0 ? "" : ",").append("[\"").append(fi.problem()).append("\",").append(fi.x()).append(',')
                         .append(fi.y()).append(',').append(fi.z()).append(',').append(fi.fixed()).append(']');
                    }
                    System.out.println(s.append("]}"));
                }
            }
        }
    }

    static void locality(String[] a) throws Exception {
        LocalityTable t = LocalityTable.parse(List.of(com.google.gson.JsonParser.parseString(Files.readString(Path.of(a[1]))).getAsJsonObject()));
        com.google.gson.JsonObject counts = com.google.gson.JsonParser.parseString(Files.readString(Path.of(a[2]))).getAsJsonObject();
        String[] regions = a[3].split(",");
        com.google.gson.JsonObject out = new com.google.gson.JsonObject();
        for (var e : counts.entrySet()) {
            Map<String, Integer> c = new HashMap<>();
            e.getValue().getAsJsonObject().entrySet().forEach(b -> c.put(b.getKey(), b.getValue().getAsInt()));
            com.google.gson.JsonObject per = new com.google.gson.JsonObject();
            var rule = t.rule(e.getKey());
            for (String r : regions) {
                Map<String, String> plan = LocalMaterials.plan(t, t.regions().get(r), t.wealth(rule), c, id -> true);
                per.add(r, new com.google.gson.Gson().toJsonTree(plan));
            }
            per.addProperty("_wealth", t.wealth(rule).name());
            out.add(e.getKey(), per);
        }
        System.out.println(out);
    }
}
'''


def compile_probe(tmp: Path) -> str:
    cp = classpath()
    (tmp / 'Probe.java').write_text(PROBE)
    subprocess.run(['javac', '-proc:none', '-nowarn', '-d', str(tmp), '-cp', cp, *map(str, SOURCES), str(tmp / 'Probe.java')],
                   check=True)
    return os.pathsep.join([str(tmp), cp])


def write_grid(tmp: Path, n: int, tid: str, root: dict) -> None:
    w, h, d = root['size']
    cells = bytearray(w * h * d * 2)
    for i in range(0, len(cells), 2):
        cells[i], cells[i + 1] = C['VOID'], 0xFF
    for x, y, z, name, props in blocks_of(root):
        k, f = cell(name, props)
        i = ((y * d + z) * w + x) * 2
        cells[i], cells[i + 1] = k, f & 0xFF
    raw = tid.encode()
    with open(tmp / f'{n:05}.grid', 'wb') as out:
        out.write(struct.pack('>H', len(raw)) + raw + struct.pack('>iii', w, h, d) + bytes(cells))


def group(tid: str) -> str:
    """A template's folder with trailing variant numbers dropped: exile_command:wayworks_town/hamlet."""
    return tid.rsplit('/', 1)[0] if '/' in tid else tid


def footing(args: list[str]) -> int:
    listing = int(args[args.index('--list') + 1]) if '--list' in args else 0
    strict = '--strict' in args
    prefixes = [a for a in args if ':' in a]
    with tempfile.TemporaryDirectory() as t:
        tmp = Path(t)
        cp = compile_probe(tmp)
        (tmp / 'grids').mkdir()
        n = 0
        for n, (tid, root) in enumerate(local_templates(prefixes), 1):
            write_grid(tmp / 'grids', n, tid, root)
        if not n:
            print('no templates')
            return 0
        res = subprocess.run(['java', '-Xmx3g', '-cp', cp, 'Probe', 'footing', str(tmp / 'grids')], check=True,
                             capture_output=True, text=True)
    totals: dict[str, Counter] = defaultdict(Counter)
    worst: list[tuple[int, str]] = []
    left = 0
    for line in res.stdout.splitlines():
        r = json.loads(line)
        g = totals[group(r['id'])]
        g['templates'] += 1
        open_here = 0
        for problem, _x, _y, _z, fixed in r['findings']:
            g[(problem, fixed)] += 1
            open_here += not fixed
        left += open_here
        worst.append((open_here, r['id']))
    problems = ['HEADROOM', 'UNRAILED', 'LADDER_TOP', 'DOOR_BLOCKED']
    print(f"{'group':52} {'n':>4} " + ' '.join(f'{p.lower():>16}' for p in problems))
    print(' ' * 58 + ' '.join(f"{'mended/left':>16}" for _ in problems))
    for name in sorted(totals):
        g = totals[name]
        print(f"{name:52} {g['templates']:>4} " + ' '.join(f"{g[(p, True)]:>8}/{g[(p, False)]:<7}" for p in problems))
    if listing:
        print('\nmost left unmended:')
        for count, tid in sorted(worst, reverse=True)[:listing]:
            print(f'  {count:6}  {tid}')
    return 1 if strict and left else 0


def locality(args: list[str]) -> int:
    regions = args[args.index('--regions') + 1] if '--regions' in args else 'desert,coast,boreal,wetland,deep'
    prefixes = [a for a in args if ':' in a] or ['exile_command:wayworks_town/']
    counts: dict[str, dict[str, int]] = {}
    for tid, root in local_templates(prefixes):
        counts[tid] = dict(Counter(name for *_, name, _ in blocks_of(root) if not name.endswith(('air', 'structure_void'))))
    with tempfile.TemporaryDirectory() as t:
        tmp = Path(t)
        cp = compile_probe(tmp)
        (tmp / 'counts.json').write_text(json.dumps(counts))
        res = subprocess.run(['java', '-cp', cp, 'Probe', 'locality', str(TABLE), str(tmp / 'counts.json'), regions],
                             check=True, capture_output=True, text=True)
    plans = json.loads(res.stdout)
    for tid in sorted(plans):
        p = plans[tid]
        print(f"\n{tid}  ({p.pop('_wealth')})")
        for region, plan in p.items():
            changed = sum(counts[tid].get(k, 0) for k in plan)
            total = sum(counts[tid].values())
            pairs = ', '.join(f"{a.split(':')[1]}>{b.split(':')[1]}" for a, b in sorted(plan.items(), key=lambda kv: -counts[tid].get(kv[0], 0))[:6])
            print(f"  {region:10} {changed:6}/{total:<6} {pairs or '(all local)'}")
    return 0


if __name__ == '__main__':
    cmd, rest = (sys.argv[1], sys.argv[2:]) if len(sys.argv) > 1 else ('', [])
    if cmd == 'footing':
        sys.exit(footing(rest))
    if cmd == 'locality':
        sys.exit(locality(rest))
    sys.exit(__doc__)
