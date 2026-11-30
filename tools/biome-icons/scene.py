"""Renders one biome icon from a declarative spec (see specs.py) and the biome's own colours.

A spec is a dict:
  sky     'day' | 'dusk' | 'night' | 'overcast' | 'haze' | 'twilight' | 'aether' | 'cave' | 'nether'
          | 'end' | 'void' | 'space' | 'biome' (the biome's sky colour) | hex
  sun     True | False | 'moon' | 'planet'          clouds  int
  land    (profile, *args) - see PROFILES           layers  preset name or [(rows, material)]
  strata  [materials] banded by row                 snow    rows above this get a snow cap
  water   (level, kind)                             ceil    (material, depth, jag) for caves
  feats   [(feature, *args)] - see FEATURES
Material and palette tokens: 'G' = the biome's grass, 'F' = its foliage, a hex string or list of
hex strings = literal palette, any other string = paint.MAT entry.
"""
import zlib

from paint import N, DAY_SKY, MAT, Canvas, rgb, scale, shades, mix

WOOD = {
    'oak': ['745a36', '5f4a2b', '917142', '4c3d26'],
    'birch': ['d8d7d2', 'e6e5e0', '2b2b2b', 'cfcdc6'],
    'spruce': ['412a12', '3a2510', '4a3018', '32200d'],
    'jungle': ['5b4a2a', '6b5632', '4c3d22', '574428'],
    'acacia': ['696259', '5b554d', '7b7368', '504b40'],
    'dark': ['3c2b1e', '30231a', '4a3626', '2a1d14'],
    'cherry': ['4a2a32', '3a2028', '5a3640', '33181f'],
    'pale': ['b8b0a0', 'a8a090', 'c8c0b0', '9a9282'],
    'red': ['6a2e22', '5a2419', '7a3a2c', '4c1e14'],
    'stem': ['d8d2c0', 'cbc4b0', 'e2ddd0', 'bfb8a2'],
    'crimson': ['7a2238', '8a2a40', '6a1c30', '942f48'],
    'warped': ['2a6a6a', '226060', '327676', '1d5555'],
    'ash': ['3a3634', '2e2a28', '46423f', '26221f'],
}
LEAF = {
    'cherry': ['f2b6d0', 'e9a2c2', 'f8c8dc', 'dc8fb3'],
    'maple': ['c8452a', 'd8602e', 'b23820', 'e07a34'],
    'autumn': ['d8902a', 'c87a22', 'e0a838', 'b06a1c'],
    'gold': ['e0c040', 'd4b030', 'ecd060', 'c09a28'],
    'lavender': ['9a7ad0', '8a68c0', 'aa8ae0', '7a5ab0'],
    'snowy': ['e8f0f0', 'c8d8d8', '3a5a4a', 'f4fafa'],
    'red_cap': ['c22020', 'd83030', 'a81818', 'e8e8e8'],
    'brown_cap': ['8d6a4a', '9c7856', '7a5a3c', 'a8865e'],
    'crimson': ['9a1a1a', 'b02424', '861414', 'c03030'],
    'warped': ['167e86', '14b485', '186f69', '119b85'],
    'dead': ['6b5b4a', '5a4a3a', '7a6a58', '4a3c2e'],
    'amethyst': ['a07ae0', '8d6acc', 'b896f0', '7a58b8'],
    'glow': ['8af0d0', '6ad8b8', 'a8fff0', '50c0a0'],
}
FLOWER = {'red': 'e21212', 'yellow': 'f6e02a', 'white': 'f4f4f4', 'blue': '3a6af0', 'pink': 'f08ac0',
          'purple': 'a050e0', 'orange': 'f08a20', 'cyan': '40d0e0', 'lavender': 'b090f0'}


def grass_pal(eff):
    g = eff.get('grass') or default_grass(eff)
    return shades(scale(g, 0.83), 0.09)


def foliage_pal(eff):
    f = eff.get('foliage') or eff.get('grass') or default_grass(eff)
    return shades(scale(f, 0.55), 0.22)


def default_grass(eff):
    t, rain = eff.get('temp') or 0.8, eff.get('rain', True)
    if t >= 1.5 or rain is False:
        return 'bfb755'
    if t <= 0.3:
        return '80b497'
    return '91bd59'


def pal(tok, eff):
    if tok == 'G':
        return grass_pal(eff)
    if tok == 'F':
        return foliage_pal(eff)
    if isinstance(tok, list):
        return tok
    if tok in MAT:
        return MAT[tok]
    if tok in LEAF:
        return LEAF[tok]
    if tok in WOOD:
        return WOOD[tok]
    if tok in FLOWER:
        return [FLOWER[tok]]
    return shades(tok, 0.1)


LAYERS = {
    'grass': [(3, 'G'), (3, 'dirt'), (99, 'stone')],
    'podzol': [(2, 'podzol'), (3, 'dirt_dark'), (99, 'stone')],
    'sand': [(4, 'sand'), (99, 'sandstone')],
    'red_sand': [(3, 'red_sand'), (99, 'red_sandstone')],
    'snow': [(2, 'snow'), (2, 'dirt_dark'), (99, 'stone')],
    'stone': [(99, 'stone')],
    'gravel': [(2, 'gravel'), (99, 'stone')],
    'mud': [(1, 'mud'), (99, 'mud')],
    'moss': [(3, 'moss'), (3, 'dirt'), (99, 'stone')],
}


# ---- terrain profiles: return heights (first solid row) per column, optional bottoms ----------
def _lerp(a, b, t):
    return a + (b - a) * t


def p_flat(rng, y=12, j=0):
    return [y + (rng.randint(-j, j) if j else 0) for _ in range(N)], None


def p_hills(rng, y=11, amp=2, period=14):
    import math
    ph = rng.random() * 6
    return [round(y + amp * math.sin(x / period * 6.283 + ph)) for x in range(N)], None


def p_peaks(rng, peaks, base=12, slope=1.0):
    hs = []
    for x in range(N):
        h = base
        for px, py in peaks:
            h = min(h, round(py + abs(x - px) * slope + rng.choice([0, 0, 1])))
        hs.append(h)
    return hs, None


def p_cliff(rng, split=8, hi=6, lo=12, left_high=True):
    hs = [hi if (x < split) == left_high else lo for x in range(N)]
    return [h + rng.choice([0, 0, 1]) for h in hs], None


def p_canyon(rng, wall=6, floor=13, x0=5, x1=10):
    return [floor if x0 <= x <= x1 else wall + rng.choice([0, 0, 1]) for x in range(N)], None


def p_plateau(rng, x0=6, x1=13, top=6, low=12):
    return [top if x0 <= x <= x1 else low for x in range(N)], None


def p_island(rng, x0=4, x1=11, y=10, sea=12, floor=15):
    hs = []
    for x in range(N):
        if x0 <= x <= x1:
            edge = min(x - x0, x1 - x)
            hs.append(y + max(0, 2 - edge))
        else:
            hs.append(floor)
    return hs, None


def p_float(rng, x0=3, x1=12, y=8, depth=4):
    tops, bots = [], []
    for x in range(N):
        if x0 <= x <= x1:
            edge = min(x - x0, x1 - x)
            tops.append(y + (1 if edge == 0 else 0))
            bots.append(y + min(depth, 1 + edge))
        else:
            tops.append(N)
            bots.append(N)
    return tops, bots


def p_crater(rng, rim=8, floor=12, x0=4, x1=11, out=11):
    hs = []
    for x in range(N):
        if x0 <= x <= x1:
            hs.append(floor)
        elif x in (x0 - 1, x0 - 2, x1 + 1, x1 + 2):
            hs.append(rim + (1 if x in (x0 - 2, x1 + 2) else 0))
        else:
            hs.append(out)
    return hs, None


def p_spires(rng, base=12, xs=(3, 9, 13), top=3):
    hs = [base] * N
    for i, x in enumerate(xs):
        t = top + (i * 2 % 3)
        hs[x] = t
        if x + 1 < N:
            hs[x + 1] = t + 1
    return hs, None


PROFILES = {'flat': p_flat, 'hills': p_hills, 'peaks': p_peaks, 'cliff': p_cliff, 'canyon': p_canyon,
            'plateau': p_plateau, 'island': p_island, 'float': p_float, 'crater': p_crater,
            'spires': p_spires}


# ---- sky -----------------------------------------------------------------------------------------
def draw_sky(cv, spec, eff):
    sky = spec.get('sky', 'day')
    sun, clouds = spec.get('sun'), spec.get('clouds')
    stars = 0
    if sky == 'day':
        cv.sky(DAY_SKY)
        sun = True if sun is None else sun
        clouds = 2 if clouds is None else clouds
    elif sky == 'dusk':
        cv.sky('6a6ab8', 'f2a877')
        sun = sun if sun is not None else False
    elif sky == 'night':
        cv.sky('141a3a', '2a3466')
        stars, sun = 8, sun if sun is not None else 'moon'
    elif sky == 'overcast':
        cv.sky('a4b4c4', 'c4ccd4')
        clouds = 3 if clouds is None else clouds
    elif sky == 'haze':
        cv.sky('c8b49a', 'e0cfb0')
    elif sky == 'twilight':
        cv.sky('20204a', '3a3a70')
        stars = 6
    elif sky == 'aether':
        cv.sky('a8c8ff', 'd8e4ff')
        sun = True if sun is None else sun
        clouds = 3 if clouds is None else clouds
    elif sky == 'nether':
        fog = eff.get('fog', '330808')
        cv.sky(scale(fog, 0.55), scale(fog, 0.9))
    elif sky == 'end':
        cv.sky('464545', noise=['464545', '474646', '494848', '454545', '4b4a4a'])
    elif sky == 'void':
        cv.sky('0c0a14', '1a1628')
        stars = 5
    elif sky == 'space':
        cv.sky('05050c')
        stars = 14
    elif sky == 'cave':
        rock = spec.get('back', 'stone')
        cv.sky('000000', noise=[scale(c, 0.55) for c in pal(rock, eff)])
    elif sky == 'biome':
        s = eff.get('sky', '7fabfe')
        cv.sky(s, mix(s, eff.get('fog', s), 0.6))
    else:
        cv.sky(sky)
    if stars:
        cv.dots(stars, ['fefefe', 'cfd4ff', 'e8e8f8'], 0, 9)
    if sun is True:
        cv.sun(*spec.get('sun_at', (3, 2)))
    elif sun == 'moon':
        cv.moon()
    elif sun == 'planet':
        cv.planet()
    for i in range(clouds or 0):
        cv.cloud(*[(9, 1, 4), (0, 4, 4), (12, 5, 4)][i % 3])


# ---- features ------------------------------------------------------------------------------------
def f_trees(cv, eff, kind, xs, size=1.0, leaf='F', wood='oak'):
    cv.trees(kind, xs, pal(leaf, eff), pal(wood, eff), size)


def f_flowers(cv, eff, colors, n=5, y=None):
    xs = [cv.rng.randrange(N) for _ in range(n)]
    for x in xs:
        cv.on_surface([x], [FLOWER.get(c, c) for c in [cv.rng.choice(colors)]])


def f_tufts(cv, eff, n=4, color='G'):
    cv.on_surface([cv.rng.randrange(N) for _ in range(n)], [scale(c, 1.08) for c in pal(color, eff)])


def f_reeds(cv, eff, n=3, color='5a7a2a', tip='6a4a2a'):
    for _ in range(n):
        x = cv.rng.randrange(N)
        cv.on_surface([x], [tip], h=3, stem=[color])


def f_cactus(cv, eff, xs, h=3):
    for x in xs:
        cv.on_surface([x], ['649832', '5b8c2b', '527d26'], h=h, stem=['5b8c2b', '527d26'])


def f_crystals(cv, eff, color, xs, h=4):
    for x in xs:
        cv.crystal(x, pal(color, eff), h)


def f_spikes(cv, eff, color, xs, hmin=2, hmax=5):
    cv.spikes(xs, pal(color, eff), hmin, hmax)


def f_drips(cv, eff, color, xs, hmin=1, hmax=3, depth=None):
    base = depth or [0] * N
    cv.spikes(xs, pal(color, eff), hmin, hmax, down=True, base=base)


def f_dots(cv, eff, n, color, y0=0, y1=N):
    cv.dots(n, pal(color, eff), y0, y1)


def f_rocks(cv, eff, mat, xs, w=2):
    for x in xs:
        t = cv.top[x]
        for dx in range(w):
            cv.put(x + dx, t - 1, cv.pick(pal(mat, eff)))
        cv.put(x, t - 2, cv.pick(pal(mat, eff)))


def f_pool(cv, eff, x0, x1, kind='river'):
    from paint import WATER
    for x in range(x0, x1 + 1):
        t = cv.top[x]
        cv.put(x, t, cv.pick(kind if isinstance(kind, list) else WATER.get(kind, [kind])))


def f_columns(cv, eff, mat, xs, top=4):
    for i, x in enumerate(xs):
        t = top + (i * 3 % 4)
        for y in range(t, cv.top[x]):
            cv.put(x, y, cv.pick(pal(mat, eff)))
        cv.top[x] = t


def f_cloud(cv, eff, x, y, w=4, color='f0f0f0'):
    cv.cloud(x, y, w, color)


def f_vines(cv, eff, color, xs, lmin=2, lmax=5, depth=None):
    base = depth or [0] * N
    cv.spikes(xs, pal(color, eff), lmin, lmax, down=True, base=base)


def f_mushrooms(cv, eff, color, xs):
    for x in xs:
        cv.on_surface([x], pal(color, eff), h=2, stem=WOOD['stem'])


def f_houses(cv, eff, spots, wall=('8a8a86', '7a7a76', '96968f'), roof=('4a3a3a', '3a2e2e')):
    """Small gabled houses: spots = [(x, width)], standing on the surface."""
    for x0, w in spots:
        base = min(cv.top[x] for x in range(x0, x0 + w))
        for x in range(x0, x0 + w):
            for y in range(base - 3, base):
                cv.put(x, y, cv.pick(list(wall)))
        for i in range((w + 1) // 2):
            for x in range(x0 + i, x0 + w - i):
                cv.put(x, base - 4 - i, cv.pick(list(roof)))
        cv.put(x0 + w // 2, base - 2, '1a1a20')


FEATURES = {'houses': f_houses, 'trees': f_trees, 'flowers': f_flowers, 'tufts': f_tufts, 'reeds': f_reeds,
            'cactus': f_cactus, 'crystals': f_crystals, 'spikes': f_spikes, 'drips': f_drips,
            'dots': f_dots, 'rocks': f_rocks, 'pool': f_pool, 'columns': f_columns,
            'cloud': f_cloud, 'vines': f_vines, 'mushrooms': f_mushrooms}


def render(bid, spec, eff):
    cv = Canvas(zlib.crc32(bid.encode()))
    draw_sky(cv, spec, eff)
    ceil = None
    if 'ceil' in spec:
        mat, depth, jag = spec['ceil']
        ceil = [depth + cv.rng.randint(0, jag) for _ in range(N)]
        cv.ceiling(ceil, [c for c in pal(mat, eff)])
    if 'land' in spec:
        prof, *args = spec['land']
        tops, bots = PROFILES[prof](cv.rng, *args)
        layers = spec.get('layers', 'grass')
        layers = LAYERS[layers] if isinstance(layers, str) else layers
        layers = [(n, pal(m, eff)) for n, m in layers]
        strata = [pal(m, eff) for m in spec['strata']] if 'strata' in spec else None
        cv.ground(tops, layers, bots, strata, spec.get('snow'))
    if 'water' in spec:
        level, kind = spec['water']
        cv.water(level, kind if kind != 'biome' else shades(scale(eff.get('water', '3f76e4'), 0.8), 0.08))
    for feat in spec.get('feats', []):
        name, *args = feat
        if name in ('drips', 'vines') and ceil:
            FEATURES[name](cv, eff, *args, depth=ceil)
        else:
            FEATURES[name](cv, eff, *args)
    return cv
