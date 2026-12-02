"""Draws the overworld ring layout (rings and cells, not biomes) for a seed, bit for bit as RingCells.java and
geo/SphereCells.java lay it: the map on the left, the globe seen over each pole on the right, where the cells are round.

    python3 mods/exile-wilderness/tools/ring_map.py mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json 2027 rings.png
    python3 mods/exile-wilderness/tools/ring_map.py <overworld.json> 2027 --digest

The cells are laid on the sphere the overworld maps (docs/globe.md § Generated on the sphere): centres from a 3D
jittered lattice, kept within half a cell of the surface and pulled onto it; a column's cell is the centre nearest its
ball point by chord, after a 3D warp renormalised onto the sphere. --digest prints the check RingCellsTest holds the
Java to (a hash of every cell and ring on a grid), with the cells per ring.
"""
import json
import math
import sys

M = (1 << 64) - 1
C1, C2, C3, C4 = 0x9E3779B97F4A7C15, 0xC2B2AE3D27D4EB4F, 0x165667B19E3779F9, 0xD6E8FEB86659FD93
WARP_SCALE = 160.0


def hsh(seed, x, z, salt):
    """Seeded.hash."""
    h = (seed ^ (x * C1) ^ (z * C2) ^ (salt * C3)) & M
    h ^= h >> 33
    h = (h * 0xFF51AFD7ED558CCD) & M
    h ^= h >> 33
    h = (h * 0xC4CEB9FE1A85EC53) & M
    h ^= h >> 33
    return h


def hsh3(seed, x, y, z, salt):
    """Seeded.hash3: hash with y folded into the seed."""
    return hsh(seed ^ (y * C4), x, z, salt)


def unit(h):
    return (h >> 11) * 2.0 ** -53


def ease(t):
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t


# GlobeMap's sphere maths.
def area_scale(r, R):
    if r < 1e-6:
        return 1.0
    return max(0.0, math.sin(r / R) / (r / R))


def to_sphere(x, z, R):
    r = math.hypot(x, z)
    t = area_scale(r, R)
    return (x * t, R * math.cos(r / R), z * t)


def from_sphere(sx, sy, sz, R):
    m = math.sqrt(sx * sx + sy * sy + sz * sz)
    phi = math.acos(max(-1.0, min(1.0, 1.0 if m == 0 else sy / m)))
    h = math.hypot(sx, sz)
    r = R * phi
    if h < 1e-9:
        return (0.0, r if phi > math.pi / 2 else 0.0)
    return (sx / h * r, sz / h * r)


def over_pole(x, z, pole):
    r = math.hypot(x, z)
    if r <= pole:
        return (x, z)
    k = max(0.0, 2 * pole - r) / r
    return (-x * k, -z * k)


def sphere_radius(cfg):
    """RingCells.sphereFor(BoundarySea.parse(boundary_sea), the last ring's outer)."""
    last = cfg['rings'][-1]['outer'] if cfg['rings'] else 0
    bs = cfg.get('boundary_sea')
    if bs is not None:
        width = bs.get('width', 256)
        land = (math.floor(math.pi * bs['sphere_radius'] + 0.5) - width) if 'sphere_radius' in bs else cfg.get('world_border', 0)
        if land > 0 and width > 0:
            return (land + width) / math.pi
    return max(last, 1000) / math.pi


class Rings:
    """SphereCells and RingCells for one seed."""

    def __init__(self, cfg, seed):
        self.seed = seed
        self.S = cfg.get('cell_size', 320)
        self.W = cfg.get('warp', 96)
        self.outers = [r['outer'] for r in cfg['rings']]
        self.R = R = sphere_radius(cfg)
        S = self.S
        self.L = L = math.ceil(R / S) + 2
        self.span = 2 * L + 1
        self.noise = {}
        self.ball, self.map, self.ring = {}, {}, {}
        self.buckets = {}
        for ix in range(-L, L + 1):
            for iy in range(-L, L + 1):
                for iz in range(-L, L + 1):
                    x = (ix + 0.1 + 0.8 * unit(hsh3(seed, ix, iy, iz, 1))) * S
                    y = (iy + 0.1 + 0.8 * unit(hsh3(seed, ix, iy, iz, 2))) * S
                    z = (iz + 0.1 + 0.8 * unit(hsh3(seed, ix, iy, iz, 4))) * S
                    m = math.sqrt(x * x + y * y + z * z)
                    if abs(m - R) > S / 2.0:
                        continue
                    key = self.id(ix, iy, iz)
                    p = (x * R / m, y * R / m, z * R / m)
                    self.ball[key] = p
                    c = from_sphere(p[0], p[1], p[2], R)
                    self.map[key] = c
                    d = math.hypot(c[0], c[1]) + (unit(hsh3(seed, ix, iy, iz, 3)) - 0.5) * S * 0.9
                    k = 0
                    while k < len(self.outers) and d >= self.outers[k]:
                        k += 1
                    self.ring[key] = k
                    b = tuple(math.floor(v / S) for v in p)
                    self.buckets.setdefault(b, []).append((key, p))

    def id(self, ix, iy, iz):
        return ((ix + self.L) * self.span + (iy + self.L)) * self.span + (iz + self.L)

    def lattice(self, key):
        s = self.span
        return key // (s * s) - self.L, key // s % s - self.L, key % s - self.L

    def shade(self, key):
        return 0.85 + 0.3 * unit(hsh3(self.seed, *self.lattice(key), 99))

    def u3(self, x, y, z, salt):
        k = (x, y, z, salt)
        v = self.noise.get(k)
        if v is None:
            v = self.noise[k] = unit(hsh3(self.seed, x, y, z, salt))
        return v

    def plane(self, x0, y0, z, tx, ty, salt):
        a = lerp(self.u3(x0, y0, z, salt), self.u3(x0 + 1, y0, z, salt), tx)
        b = lerp(self.u3(x0, y0 + 1, z, salt), self.u3(x0 + 1, y0 + 1, z, salt), tx)
        return lerp(a, b, ty)

    def noise3(self, x, y, z, salt):
        """Seeded.noise3."""
        x0, y0, z0 = math.floor(x), math.floor(y), math.floor(z)
        tx, ty, tz = ease(x - x0), ease(y - y0), ease(z - z0)
        return lerp(self.plane(x0, y0, z0, tx, ty, salt), self.plane(x0, y0, z0 + 1, tx, ty, salt), tz)

    def bend(self, p, salt):
        return 2 * self.noise3(p[0] / WARP_SCALE, p[1] / WARP_SCALE, p[2] / WARP_SCALE, salt) - 1

    def warped(self, x, z):
        R = self.R
        ax, az = over_pole(x, z, math.pi * R)
        p = to_sphere(ax, az, R)
        wx = p[0] + self.W * self.bend(p, 11)
        wy = p[1] + self.W * self.bend(p, 12)
        wz = p[2] + self.W * self.bend(p, 13)
        m = R / math.sqrt(wx * wx + wy * wy + wz * wz)
        return (wx * m, wy * m, wz * m)

    def nearest(self, w):
        S = self.S
        b = [math.floor(v / S) for v in w]
        best, best_d = -1, math.inf
        r = 1
        while True:
            for dx in range(-r, r + 1):
                for dy in range(-r, r + 1):
                    for dz in range(-r, r + 1):
                        if r > 1 and max(abs(dx), abs(dy), abs(dz)) < r:
                            continue  # scanned at a smaller r
                        for key, p in self.buckets.get((b[0] + dx, b[1] + dy, b[2] + dz), ()):
                            ex, ey, ez = p[0] - w[0], p[1] - w[1], p[2] - w[2]
                            d = ex * ex + ey * ey + ez * ez
                            if d < best_d or (d == best_d and key < best):
                                best, best_d = key, d
            clear = min(min(w[a] - (b[a] - r) * S, (b[a] + r + 1) * S - w[a]) for a in range(3))
            if best_d <= clear * clear or r >= self.span:
                return best
            r += 1

    def cell_at(self, x, z):
        return self.nearest(self.warped(x, z))


def digest(rings):
    """The grid hash RingCellsTest checks the Java against."""
    h = 0
    for i in range(201):
        for j in range(201):
            c = rings.cell_at(-10300 + 103 * i, -10300 + 103 * j)
            h = ((h ^ c) * 0x100000001B3 + rings.ring[c]) & M
    return h


COLOURS = [(238, 214, 160), (140, 190, 110), (70, 140, 90), (120, 140, 170), (170, 100, 140), (90, 90, 90)]


def colour(rings, key):
    f = rings.shade(key)
    return tuple(min(255, int(v * f)) for v in COLOURS[min(rings.ring[key], 5)])


def draw(rings, cfg, out, px=800):
    from PIL import Image, ImageDraw
    R = rings.R
    pole = math.pi * R
    half = pole * 1.04
    step = 2 * half / px
    g = px // 2
    img = Image.new('RGB', (px + g, px), (24, 24, 28))
    pix = img.load()
    for i in range(px):
        for j in range(px):
            pix[i, j] = colour(rings, rings.cell_at(-half + (i + 0.5) * step, -half + (j + 0.5) * step))
    # The globe over the Foundry (north, top) and over the Rising (south, below, seen from outside so east stays east).
    for panel, sign in ((0, 1), (1, -1)):
        for i in range(g):
            for j in range(g):
                u = (i + 0.5) / (g / 2) - 1
                v = (j + 0.5) / (g / 2) - 1
                if u * u + v * v >= 1:
                    continue
                X, Z = u * sign * R, v * R
                Y = sign * math.sqrt(max(0.0, R * R - X * X - Z * Z))
                mx, mz = from_sphere(X, Y, Z, R)
                pix[px + i, panel * g + j] = colour(rings, rings.cell_at(mx, mz))
    d = ImageDraw.Draw(img)
    c = px / 2
    for o in rings.outers:
        r = o / step
        d.ellipse([c - r, c - r, c + r, c + r], outline=(255, 255, 255))
        s = math.sin(min(math.pi, o / R)) * g / 2
        cy = g / 2 if o / R < math.pi / 2 else g + g / 2
        d.ellipse([px + g / 2 - s, cy - s, px + g / 2 + s, cy + s], outline=(255, 255, 255))
    bs = cfg.get('boundary_sea')
    if bs is not None:
        land = (pole - bs.get('width', 256)) / step
        d.ellipse([c - land, c - land, c + land, c + land], outline=(90, 150, 220))
    d.rectangle([c - 3, c - 3, c + 3, c + 3], fill=(200, 40, 40))
    img.save(out)
    print('ok', img.size)


def main():
    cfg = json.load(open(sys.argv[1]))
    seed = int(sys.argv[2])
    rings = Rings(cfg, seed)
    if sys.argv[3] == '--digest':
        per = [0] * (len(rings.outers) + 1)
        for k in rings.ring.values():
            per[k] += 1
        print('seed %d radius %.4f cells %d per ring %s digest 0x%016X' % (seed, rings.R, len(rings.ring), per, digest(rings)))
    else:
        draw(rings, cfg, sys.argv[3], int(sys.argv[4]) if len(sys.argv) > 4 else 800)


if __name__ == '__main__':
    main()
