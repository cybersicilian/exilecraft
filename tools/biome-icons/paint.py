"""Pixel primitives for 16x16 biome icons in EMI Ores' style.

General-purpose: a Canvas with noise-shaded fills, terrain columns, trees and small props.
Nothing here knows about a particular biome; specs.py composes these into scenes.
"""
import random

N = 16
DAY_SKY = '7fabfe'  # EMI Ores' shared overworld sky


def rgb(c):
    if isinstance(c, tuple):
        return c
    c = c.lstrip('#')
    return int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16)


def scale(c, f):
    r, g, b = rgb(c)
    return tuple(max(0, min(255, int(v * f))) for v in (r, g, b))


def mix(a, b, t):
    a, b = rgb(a), rgb(b)
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def shades(c, spread=0.12, n=4):
    """A small palette of brightness variants around one colour, as vanilla textures use."""
    return [scale(c, 1 + spread * (i / (n - 1) * 2 - 1)) for i in range(n)]


# Base materials: each a list of shades (hex), sampled or derived from vanilla textures.
MAT = {
    'dirt': ['745a36', '5f4a2b', '4c3d26', '917142'],
    'dirt_dark': ['4a3626', '3c2b1e', '30231a', '5b422e'],
    'podzol': ['5b3d1f', '4a3218', '6a4826', '3e2a14'],
    'mud': ['3c3837', '4a4544', '332f2e', '423c3a'],
    'sand': ['fbe9a3', 'f5da90', 'fff3af', 'f0cc7f'],
    'red_sand': ['cb6e24', 'bf6721', 'b2601f', 'd97b30'],
    'gravel': ['888788', '6e6d6d', '7f7c7c', '99908f'],
    'stone': ['7b7877', '706d6c', '6b6867', '858281', '5e5d5c'],
    'andesite': ['8a8a8a', '7e7e7e', '949494', '737373'],
    'diorite': ['cfcfcf', 'bdbdbd', 'dcdcdc', 'a9a9a9'],
    'granite': ['9a6b5a', '8d5f4f', 'a8786a', '7e5446'],
    'tuff': ['6c6d66', '5f6059', '787971', '575852'],
    'deepslate': ['4d4d50', '3f3f43', '58585c', '36363a'],
    'calcite': ['e2e3de', 'd6d7d0', 'eeeee8', 'cbccc5'],
    'basalt': ['4c4c50', '3e3e42', '5c5c60', '333336'],
    'blackstone': ['2e2a30', '3a353b', '252227', '433d44'],
    'netherrack': ['6f2f2f', '5f2525', '7a3838', '572121'],
    'soul': ['4f3b2d', '5a4434', '46342a', '3d2d22'],
    'snow': ['f7fefe', 'f0fdfd', 'e1fafa', 'ffffff'],
    'ice': ['a6c4ff', 'abd1ff', 'a8c9ff', 'bed4ff'],
    'packed_ice': ['8db4f5', '9ec0ff', '83a9ee', 'a9c8ff'],
    'moss': ['596e2d', '4f6328', '657a33', '465a23'],
    'sandstone': ['e0d4a0', 'd8c890', 'ccbb80', 'e8dcaa'],
    'red_sandstone': ['ba6326', 'a85820', 'c66d2c', '9c501c'],
    'end_stone': ['eef6b4', 'd5da94', 'dee6a4', 'cdc68b'],
    'obsidian': ['1a1429', '100c1c', '151024', '06030b'],
    'quartz': ['ece6df', 'ddd4ca', 'f5f2ee', 'd2c8bc'],
    'regolith': ['a8a8a8', '9a9a9a', 'b4b4b4', '8e8e8e'],
    'maria': ['5e5e62', '535357', '68686c', '4a4a4e'],
    'mars': ['b5532d', 'a64a27', 'c4623a', '8f3c1f'],
    'venus': ['c9a04a', 'b08835', 'd8b45c', '9c7a2e'],
    'sculk': ['0d2a33', '0a1f27', '123842', '082028'],
    'chalk': ['f0efe6', 'e4e2d6', 'faf9f0', 'd8d6c8'],
    'peat': ['3a2c20', '31251a', '43332a', '2a2017'],
    'ash': ['8f8b88', '7d7976', '9e9a97', '6c6866'],
    'magma': ['8a2f10', 'c04a14', 'e06a1c', '6a2008'],
    'candy': ['f7b3d6', 'fbd3e8', 'e98fc0', 'fff0f8'],
    'toxic': ['3b4a2a', '33402a', '45562f', '2a3520'],
    'scarlet': ['8a2b2b', '9e3838', '7a2222', 'aa4444'],
    'azure': ['2b4a8a', '38589e', '22407a', '4466aa'],
    'limestone': ['d8c8a0', 'cbb98e', 'e2d4b0', 'bfad82'],
    'guano': ['4a4038', '3e352e', '564c42', '332b25'],
    'fluix': ['2a1f40', '3a2a5a', '201833', '4a3870'],
    'verdigris': ['4c8a76', '3f7866', '5a9c86', '336655'],
    'gloom': ['2a2a33', '22222a', '33333d', '1b1b22'],
}

WATER = {
    'ocean': ['34599b', '335696', '385fa7', '3f757e'],
    'river': ['1e50b3', '2259c7', '1d4baa', '1e50b3'],
    'warm': ['3aa0d8', '43aee0', '359acc', '4cc0e8'],
    'cold': ['2d4a8a', '2a4580', '30508f', '28427a'],
    'swamp': ['3e4d33', '465638', '36442d', '4b5c3c'],
    'lava': ['d14f0c', 'dc711d', 'de7821', 'f0a030'],
    'toxic': ['7cc22c', '8bd33a', '6fae25', '9be04a'],
    'candy': ['fa4ef8', 'ff6efa', 'e83ee6', 'ff8cfb'],
    'ice': ['a6c4ff', 'abd1ff', 'bed4ff', 'c8dcff'],
    'void': ['0c0a14', '120f1e', '08060e', '161226'],
}


class Canvas:
    def __init__(self, seed):
        self.px = [[(0, 0, 0, 0)] * N for _ in range(N)]
        self.rng = random.Random(seed)
        self.top = [N] * N  # first solid row per column (N = none)

    def put(self, x, y, c, a=255):
        if 0 <= x < N and 0 <= y < N:
            self.px[y][x] = (*rgb(c), a)

    def get(self, x, y):
        return self.px[y][x] if 0 <= x < N and 0 <= y < N else None

    def pick(self, pal):
        return rgb(self.rng.choice(pal))

    def fill(self, pal, cells):
        for x, y in cells:
            self.put(x, y, self.pick(pal))

    # --- sky -------------------------------------------------------------------------------
    def sky(self, top, bottom=None, noise=None):
        for y in range(N):
            c = rgb(top) if bottom is None else mix(top, bottom, y / (N - 1))
            for x in range(N):
                self.put(x, y, self.pick(noise) if noise else c)

    def sun(self, x=3, y=2, c='fefdd4', core='fefefe'):
        for dx in range(3):
            for dy in range(3):
                self.put(x + dx, y + dy, c)
        self.put(x + 1, y + 1, core)

    def moon(self, x=11, y=2, c='e8e8f0', shade='c0c0cc'):
        for dx in range(2):
            for dy in range(2):
                self.put(x + dx, y + dy, c)
        self.put(x + 1, y + 1, shade)

    def planet(self, x=10, y=2):
        """Earth seen from the moon: a 4x4 blue-green disc."""
        art = ['.bb.', 'bgbb', 'bbgb', '.bb.']
        cols = {'b': '3f6fd8', 'g': '4c9a3a'}
        for dy, row in enumerate(art):
            for dx, ch in enumerate(row):
                if ch in cols:
                    self.put(x + dx, y + dy, cols[ch])

    def cloud(self, x, y, w=4, c='f0f0f0'):
        pal = ['ebebeb', 'f4f4f4', 'ededed', 'f5f5f5'] if c == 'f0f0f0' else shades(c, 0.05)
        for dx in range(w):
            self.put(x + dx, y + 1, self.pick(pal))
        for dx in range(1, w - 1):
            self.put(x + dx, y, self.pick(pal))

    def dots(self, n, pal, y0=0, y1=N, only_air=True, sky=None):
        for _ in range(n):
            x, y = self.rng.randrange(N), self.rng.randrange(y0, y1)
            if not only_air or y < self.top[x]:
                self.put(x, y, self.pick(pal))

    # --- terrain ---------------------------------------------------------------------------
    def ground(self, heights, layers, bottoms=None, strata=None, snow_above=None):
        """Fill each column from heights[x] down. layers: [(thickness, material)], last fills.
        strata: materials banded by absolute row (badlands). snow_above: cap rows above y."""
        for x in range(N):
            t = heights[x]
            b = bottoms[x] if bottoms else N
            self.top[x] = min(self.top[x], t)
            for y in range(max(t, 0), min(b, N)):
                d = y - t
                if strata and d >= layers[0][0]:
                    mat = strata[y % len(strata)]
                else:
                    acc, mat = 0, layers[-1][1]
                    for th, m in layers:
                        if d < acc + th:
                            mat = m
                            break
                        acc += th
                if snow_above is not None and t < snow_above and d < 2:
                    mat = 'snow'
                self.put(x, y, self.pick(MAT[mat] if isinstance(mat, str) else mat))

    def water(self, level, kind='ocean', heights=None):
        pal = WATER[kind] if isinstance(kind, str) else kind
        hs = heights or self.top
        for x in range(N):
            for y in range(level, min(hs[x], N)):
                c = self.pick(pal)
                self.put(x, y, scale(c, 1.12) if y == level else c)
            if hs[x] > level:
                self.top[x] = min(self.top[x], level)

    def ceiling(self, depths, mat):
        for x in range(N):
            for y in range(0, depths[x]):
                self.put(x, y, self.pick(MAT[mat] if isinstance(mat, str) else mat))

    # --- props -----------------------------------------------------------------------------
    def blob(self, cx, cy, rx, ry, pal, ragged=0.25):
        for y in range(cy - ry, cy + ry + 1):
            for x in range(cx - rx, cx + rx + 1):
                dx, dy = (x - cx) / (rx + 0.5), (y - cy) / (ry + 0.5)
                if dx * dx + dy * dy <= 1 and not (dx * dx + dy * dy > 0.6 and self.rng.random() < ragged):
                    self.put(x, y, self.pick(pal))

    def trunk(self, x, y0, y1, pal, w=1):
        for y in range(y1, y0 + 1):
            for dx in range(w):
                self.put(x + dx, y, self.pick(pal))

    def tree(self, kind, x, base, leaf, wood, size=1.0):
        """base = row the tree stands on (its ground row); draws upward from base-1."""
        r = self.rng
        s = size
        if kind == 'round':
            th = int(3 * s) + r.randint(0, 1)
            self.trunk(x, base - 1, base - th, wood)
            self.blob(x, base - th - int(2 * s), int(2 * s) + 1, int(2 * s), leaf)
        elif kind == 'big':
            th = int(3 * s)
            self.trunk(x, base - 1, base - th, wood, w=2)
            self.blob(x + 1, base - th - int(2.5 * s), int(3.5 * s), int(2.5 * s), leaf)
        elif kind == 'cone':
            h = int(7 * s) + r.randint(0, 1)
            self.trunk(x, base - 1, base - h, wood)
            for i in range(h - 1):
                y = base - h + i
                w = min(i // 2, int(2 * s))
                if i % 2 == 1 and i > 2:
                    w = max(w - 1, 1)
                for dx in range(-w, w + 1):
                    self.put(x + dx, y, self.pick(leaf))
        elif kind == 'tall':
            th = int(6 * s)
            self.trunk(x, base - 1, base - th, wood)
            self.blob(x, base - th - 1, int(2.5 * s), max(1, int(1.5 * s)), leaf)
        elif kind == 'flat':
            th = int(4 * s)
            for i in range(th):
                self.put(x + (1 if i > th // 2 else 0), base - 1 - i, self.pick(wood))
            y = base - th - 1
            for dx in range(-int(3 * s), int(3 * s) + 2):
                self.put(x + dx, y, self.pick(leaf))
                if abs(dx) < int(2 * s):
                    self.put(x + dx + 1, y - 1, self.pick(leaf))
        elif kind == 'narrow':
            h = int(7 * s)
            self.trunk(x, base - 1, base - 2, wood)
            for i in range(h - 2):
                y = base - 3 - i
                w = 0 if i in (0, h - 3) else 1
                for dx in range(-w, w + 1):
                    self.put(x + dx, y, self.pick(leaf))
        elif kind == 'palm':
            th = int(6 * s)
            for i in range(th):
                self.put(x + (1 if i > th * 0.6 else 0), base - 1 - i, self.pick(wood))
            tx, ty = x + 1, base - th - 1
            for dx in range(-3, 4):
                self.put(tx + dx, ty + (1 if abs(dx) > 1 else 0) + (1 if abs(dx) > 2 else 0), self.pick(leaf))
            self.put(tx, ty - 1, self.pick(leaf))
        elif kind == 'dead':
            th = int(5 * s)
            self.trunk(x, base - 1, base - th, wood)
            self.put(x - 1, base - th + 1, self.pick(wood))
            self.put(x - 2, base - th, self.pick(wood))
            self.put(x + 1, base - th + 2, self.pick(wood))
            self.put(x + 2, base - th + 1, self.pick(wood))
        elif kind == 'mushroom':
            th = int(4 * s)
            self.trunk(x, base - 1, base - th, wood)
            w = int(2 * s) + 1
            for dx in range(-w, w + 1):
                self.put(x + dx, base - th - 1, self.pick(leaf))
            for dx in range(-w + 1, w):
                self.put(x + dx, base - th - 2, self.pick(leaf))
        elif kind == 'baobab':
            th = int(5 * s)
            self.trunk(x, base - 1, base - th, wood, w=2)
            for dx in (-1, 2):
                self.put(x + dx, base - th, self.pick(wood))
            self.blob(x, base - th - 1, 2, 1, leaf)
            self.blob(x + 2, base - th - 1, 2, 1, leaf)
        elif kind == 'willow':
            th = int(3 * s)
            self.trunk(x, base - 1, base - th, wood)
            cy = base - th - 2
            self.blob(x, cy, 3, 2, leaf)
            for dx in (-3, -1, 2, 3):
                for dy in range(r.randint(1, 3)):
                    self.put(x + dx, cy + 2 + dy, self.pick(leaf))
        elif kind == 'bush':
            self.blob(x, base - 1, 1, 1, leaf, ragged=0.4)

    def trees(self, kind, xs, leaf, wood, size=1.0):
        for x in xs:
            self.tree(kind, x, self.top[x], leaf, wood, size)

    def on_surface(self, xs, pal, h=1, stem=None):
        """Plants a column of h pixels on each x (flowers, tufts, reeds, cactus)."""
        for x in xs:
            t = self.top[x]
            for i in range(h):
                c = stem if (stem and i < h - 1) else pal
                self.put(x, t - 1 - i, self.pick(c if isinstance(c, list) else [c]))

    def spikes(self, xs, pal, hmin=2, hmax=5, down=False, base=None):
        for x in xs:
            h = self.rng.randint(hmin, hmax)
            y0 = (base[x] if base else self.top[x]) if not down else base[x]
            for i in range(h):
                self.put(x, (y0 + i) if down else (y0 - 1 - i), self.pick(pal))

    def crystal(self, x, pal, h=4):
        t = self.top[x]
        for i in range(h):
            self.put(x, t - 1 - i, self.pick(pal))
        for i in range(h // 2):
            self.put(x - 1, t - 1 - i, self.pick(pal))
            self.put(x + 1, t - 1 - i, scale(self.pick(pal), 0.8))

    def png(self, path):
        from PIL import Image
        im = Image.new('RGBA', (N, N))
        im.putdata([p for row in self.px for p in row])
        im.save(path)
