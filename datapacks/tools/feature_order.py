"""Finds feature-order cycles in the overworld without booting the pack (#199).

    python3 datapacks/tools/feature_order.py --mods pack-run/server/mods --vanilla VANILLA_DATA [ROOT ...]

Minecraft orders every placed feature by the order biomes list them, step by step (FeatureSorter); two biomes that
list two features in opposite orders form a cycle, which vanilla rejects and Biolith breaks by dropping an edge. This
reads every overworld biome (vanilla, each jar under --mods, then each ROOT, later ones overriding), applies every JSON
`neoforge:add_features` / `remove_features` biome modifier (adds in id order, then removals, as NeoForge's phases do),
and reports the cycles with the biomes on each edge. ROOTs are resource folders holding `data/`: by default our mods'
and data packs'. Biome modifiers registered in code (Quark's, Dynamic Trees') are not seen.

VANILLA_DATA is vanilla's generated data (worldgen JSON isn't in the jar). Make it once with the server jar Gradle
caches: java -DbundlerMainClass=net.minecraft.data.Main -jar \
    ~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_server.jar --server --output /tmp/vanilla
"""
import argparse, collections, io, json, pathlib, re, sys, zipfile

STEPS = ['raw_generation', 'lakes', 'local_modifications', 'underground_structures', 'surface_structures', 'strongholds',
         'underground_ores', 'underground_decoration', 'fluid_springs', 'vegetal_decoration', 'top_layer_modification']
# Biomes of other dimensions (each dimension's generator sorts only its own) and placeholders.
OTHER_NS = {'twilightforest', 'nullscape', 'incendium', 'creatingspace', 'rocketnautics', 'ae2', 'neovitae',
            'terrablender'}
OTHER_BIOMES = {'ars_nouveau:jar'}
NETHER_END = ('nether', 'the_end', 'end_', 'small_end', 'warped', 'crimson', 'soul_sand', 'basalt')
ENTRY = re.compile(r'data/([^/]+)/(worldgen/biome|tags/worldgen/biome|neoforge/biome_modifier)/(.+)\.json$')
REPO = pathlib.Path(__file__).resolve().parents[2]


class World:
    def __init__(self):
        self.biomes, self.tags, self.modifiers = {}, collections.defaultdict(list), {}

    def read(self, name, text):
        m = ENTRY.search(name)
        if not m:
            return
        try:
            d = json.loads(text)
        except ValueError:
            return
        rid = f'{m.group(1)}:{m.group(3)}'
        if m.group(2) == 'worldgen/biome':
            if not (m.group(1) in OTHER_NS or rid in OTHER_BIOMES or m.group(3).startswith(NETHER_END)):
                self.biomes[rid] = [list(s) for s in d.get('features', [])]
        elif m.group(2) == 'tags/worldgen/biome':
            vals = [v if isinstance(v, str) else v.get('id') for v in d.get('values', [])]
            self.tags[rid] = vals if d.get('replace') else self.tags[rid] + vals
        else:
            self.modifiers[rid] = d

    def jar(self, data):
        z = zipfile.ZipFile(io.BytesIO(data))
        for n in z.namelist():
            if n.endswith('.jar'):
                self.jar(z.read(n))
            elif ENTRY.search(n):
                self.read(n, z.read(n).decode('utf-8', 'replace'))

    def folder(self, root):
        for p in sorted(root.rglob('*.json')):
            self.read(p.as_posix(), p.read_text(errors='replace'))

    def resolve(self, spec, seen=()):
        if isinstance(spec, str):
            if not spec.startswith('#'):
                return {spec}
            return set().union(set(), *[self.resolve(v, seen + (v,)) for v in self.tags.get(spec[1:], [])
                                        if v and v not in seen])
        if isinstance(spec, list):
            return set().union(set(), *[self.resolve(s, seen) for s in spec])
        if isinstance(spec, dict):
            kind, vals = spec.get('type', ''), spec.get('values', [])
            if kind.endswith(':and'):
                sets = [self.resolve(v, seen) for v in vals]
                return set.intersection(*sets) if sets else set()
            if kind.endswith(':or'):
                return self.resolve(vals, seen)
            if kind.endswith(':not'):
                return set(self.biomes) - self.resolve(spec.get('value'), seen)
        return set()

    def apply_modifiers(self):
        def features(d):
            f = d.get('features')
            return [f] if isinstance(f, str) else [x for x in f or [] if isinstance(x, str)]
        ordered = sorted(self.modifiers.items())
        for _, d in ordered:
            if 'add_features' in d.get('type', '') and d.get('step') in STEPS:
                s = STEPS.index(d['step'])
                for b in self.resolve(d.get('biomes')) & set(self.biomes):
                    self.biomes[b] += [[] for _ in range(s + 1 - len(self.biomes[b]))]
                    self.biomes[b][s] += features(d)
        for _, d in ordered:
            if 'remove_features' in d.get('type', ''):
                steps = d.get('steps', STEPS)
                steps = {steps} if isinstance(steps, str) else set(steps)
                gone = set(features(d))
                for b in self.resolve(d.get('biomes')) & set(self.biomes):
                    for s, lst in enumerate(self.biomes[b][:len(STEPS)]):
                        if STEPS[s] in steps:
                            self.biomes[b][s] = [f for f in lst if f not in gone]

    def cycles(self):
        edges, who = collections.defaultdict(set), collections.defaultdict(set)
        for b, steps in self.biomes.items():
            flat = [(s, f) for s, fs in enumerate(steps) for f in fs if isinstance(f, str)]
            for a, c in zip(flat, flat[1:]):
                edges[a].add(c)
                who[(a, c)].add(b)
        color, stack, found = {}, [], []

        def visit(u):
            color[u] = 1
            stack.append(u)
            for v in edges[u]:
                if color.get(v) == 1:
                    found.append(stack[stack.index(v):] + [v])
                elif v not in color:
                    visit(v)
            stack.pop()
            color[u] = 2
        sys.setrecursionlimit(100000)
        for n in list(edges):
            if n not in color:
                visit(n)
        return [[(a[1], c[1], sorted(who[(a, c)])) for a, c in zip(cyc, cyc[1:])] for cyc in found]


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--mods', type=pathlib.Path, required=True, help='folder of the pack\'s mod jars')
    ap.add_argument('--vanilla', type=pathlib.Path, required=True, help='vanilla generated data (see above)')
    ap.add_argument('roots', nargs='*', type=pathlib.Path)
    args = ap.parse_args()
    roots = args.roots or [*sorted(REPO.glob('mods/exile-*/src/main/resources')), *sorted(REPO.glob('datapacks/exile-*'))]
    world = World()
    world.folder(args.vanilla)
    for j in sorted(args.mods.glob('*.jar')):
        world.jar(j.read_bytes())
    for r in roots:
        world.folder(r)
    world.apply_modifiers()
    found = world.cycles()
    for cyc in found:
        print('Cycle:')
        for a, c, biomes in cyc:
            print(f'  {a} -> {c}   in {", ".join(biomes[:4])}{" ..." if len(biomes) > 4 else ""}')
    print(f'{len(world.biomes)} overworld biomes, {len(world.modifiers)} biome modifiers: {len(found)} cycle(s)')
    sys.exit(1 if found else 0)


if __name__ == '__main__':
    main()
