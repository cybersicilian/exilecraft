#!/usr/bin/env python3
"""Which biomes share which climate slots, worked out offline from a pack server's world (no game, no slot).

Slot sharing (docs/biome-expansion.md § 1, `RingBiomeSource.shares`): where the climate map puts biome b in ring k, the
pool is b plus up to `most - 1` biomes ring k allows, of b's kind, within `reach` of b's niche (ClimateMatch.distance),
nearest first. A palette-only biome (#1654) is placed by nothing else, so a biome that makes no pool never appears.

This reads the same inputs as the game: the niches the world saved (`<world>/data/exile_wilderness_rings.dat`), every
biome's temperature, downfall and precipitation and the biome tags from the server's jars and datapacks, and the ring
data from this checkout (so an edited `like` row or biome JSON is tried before any build). It reports, for each listed
biome of ours, the slots it shares in its own ring and how much of that ring's climate-map land those slots hold.

    python3 tools/worldgen/slot_sharing.py <server dir> [--world globe] [--export <world>/exile_worldmap/x.json]
        [--biome exile_wilderness:tusk_steppe ...] [--sweep exile_wilderness:stormglass_erg]

--sweep tries every biome the world saw in that biome's ring (of its kind) as its `like` ground and ranks them by the
estimated share, so a `like` row can be chosen for both fit and reach (it needs --export).

With --export, a biome's share of its ring is estimated from the export: for each slot it joins, that slot biome's
count in the export over its pool's size. It ranks options, it doesn't measure them: against the 2 Dec 2026 globe
export it came within about three times the measured share either way (ecoregions give whole 640-block patches to one
pool member, so a small slot may go all one way). Two limits: the world doesn't record the climate map's possible
biomes, so they are guessed (every overworld-tagged biome); and an unseen candidate scores own*2, so a guess wrong
there moves pools. Measure with an export and tools/worldgen/biome_audit.py. Without --export, slots are unweighted.
"""
from __future__ import annotations

import argparse
import gzip
import json
import math
import struct
import sys
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OURS = ROOT / "mods/exile-wilderness/src/main/resources"
RINGS = OURS / "data/exile_wilderness/rings/overworld.json"
WEIGHT = (1.0, 1.0, 0.7, 0.7, 0.35)  # ClimateMatch.WEIGHT
SNOW_BREAK = 1.0
PASS_TAGS = ("minecraft:is_ocean", "minecraft:is_deep_ocean", "minecraft:is_river", "minecraft:is_beach",
             "c:is_cave", "c:is_underground", "exile_wilderness:rings_pass")
MOUNTAIN_TAGS = ("minecraft:is_mountain", "c:is_mountain")


# --- NBT (just enough for a SavedData file) -------------------------------------------------------------------------
def nbt(path: Path) -> dict:
    raw = path.read_bytes()
    data = gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw
    pos = 0

    def take(fmt: str):
        nonlocal pos
        v = struct.unpack_from(">" + fmt, data, pos)
        pos += struct.calcsize(">" + fmt)
        return v[0]

    def string() -> str:
        nonlocal pos
        n = take("H")
        s = data[pos:pos + n].decode("utf-8", "replace")
        pos += n
        return s

    def payload(t: int):
        if t == 1: return take("b")
        if t == 2: return take("h")
        if t == 3: return take("i")
        if t == 4: return take("q")
        if t == 5: return take("f")
        if t == 6: return take("d")
        if t == 7: return [take("b") for _ in range(take("i"))]
        if t == 8: return string()
        if t == 9:
            et, n = take("b"), take("i")
            return [payload(et) for _ in range(n)]
        if t == 10:
            out = {}
            while (ct := take("b")) != 0:
                name = string()
                out[name] = payload(ct)
            return out
        if t == 11: return [take("i") for _ in range(take("i"))]
        if t == 12: return [take("q") for _ in range(take("i"))]
        raise ValueError(f"NBT tag {t}")

    take("b")
    string()
    return payload(10)


# --- the pack's biomes and tags ---------------------------------------------------------------------------------------
class Pack:
    def __init__(self) -> None:
        self.climate: dict[str, tuple[float, float, bool]] = {}
        self.tags: dict[str, list[str]] = defaultdict(list)

    def read(self, name: str, text: bytes) -> None:
        parts = name.split("/")
        if len(parts) < 5 or parts[0] != "data" or not name.endswith(".json"):
            return
        ns, rest = parts[1], "/".join(parts[2:])[:-5]
        try:
            if rest.startswith("worldgen/biome/"):
                d = json.loads(text)
                self.climate[f"{ns}:{rest[len('worldgen/biome/'):]}"] = (
                    float(d.get("temperature", 0.5)), float(d.get("downfall", 0.5)),
                    bool(d.get("has_precipitation", True)))
            elif rest.startswith("tags/worldgen/biome/"):
                d = json.loads(text)
                key = f"{ns}:{rest[len('tags/worldgen/biome/'):]}"
                if d.get("replace"):
                    self.tags[key] = []
                for v in d.get("values", []):
                    self.tags[key].append(v["id"] if isinstance(v, dict) else v)
        except (ValueError, UnicodeDecodeError):
            pass

    def jar(self, path: Path) -> None:
        try:
            with zipfile.ZipFile(path) as z:
                for n in z.namelist():
                    if n.startswith("data/") and ("/worldgen/biome/" in n or "/tags/worldgen/biome/" in n):
                        self.read(n, z.read(n))
        except zipfile.BadZipFile:
            pass

    def folder(self, root: Path) -> None:
        for p in root.rglob("*.json"):
            self.read(p.relative_to(root).as_posix(), p.read_bytes())

    def expand(self, ref: str, seen: frozenset = frozenset()) -> set[str]:
        if not ref.startswith("#"):
            return {ref.rstrip("?")}
        key = ref[1:]
        if key in seen:
            return set()
        out: set[str] = set()
        for v in self.tags.get(key, []):
            out |= self.expand(v, seen | {key})
        return out

    def has(self, biome: str, tag: str) -> bool:
        return biome in self.expand("#" + tag)


def load_pack(server: Path, world: Path) -> Pack:
    pack = Pack()
    for p in sorted((server / "libraries/net/minecraft/server").rglob("server-*.jar")):
        if "extra" in p.name or p.name.count("-") == 1:
            pack.jar(p)
    for p in sorted((server / "libraries/net/neoforged/neoforge").rglob("neoforge-*-universal.jar")):
        pack.jar(p)  # the c: tags
    for p in sorted((server / "mods").glob("*.jar")):
        pack.jar(p)
    for p in sorted((world / "datapacks").iterdir()) if (world / "datapacks").exists() else []:
        pack.jar(p) if p.suffix == ".zip" else pack.folder(p)
    pack.folder(OURS)  # this checkout wins: edits are tried before a build
    return pack


# --- ClimateMatch ----------------------------------------------------------------------------------------------------
def niche(pack: Pack, b: str, means: dict, like: dict) -> tuple:
    t, d, rain = pack.climate.get(b, (0.5, 0.5, True))
    m = means.get(b)
    if m is None and b in like:
        m = means.get(like[b])
    return m, t, d, rain and t < 0.15


def distance(a: tuple, b: tuple) -> float:
    own = 0.5 * abs(a[1] - b[1]) + 0.35 * abs(a[2] - b[2]) + (0 if a[3] == b[3] else SNOW_BREAK)
    if a[0] is None or b[0] is None:
        return own * 2
    return own + math.sqrt(sum(((x - y) * w) ** 2 for x, y, w in zip(a[0], b[0], WEIGHT)))


def kind(pack: Pack, b: str) -> str:
    if any(pack.has(b, t) for t in PASS_TAGS):
        return "pass"
    return "mountain" if any(pack.has(b, t) for t in MOUNTAIN_TAGS) else "land"


def ring_shares(export: Path | None, names: list[str]) -> dict[int, Counter]:
    if export is None:
        return {}
    sys.path.insert(0, str(Path(__file__).parent))
    import biome_audit as ba
    e = json.loads(export.read_text())
    ids = [b["id"] for b in e["biomes"]]
    g, rg = ba.grid(e["grids"]["biome"], "H"), ba.grid(e["grids"]["ring"], "B")
    out: dict[int, Counter] = defaultdict(Counter)
    for s, b in enumerate(g):
        if b != ba.VOID:
            out[rg[s]][ids[b]] += 1
    return out


def logged_possible(path: Path) -> set[str]:
    return {ln.strip() for ln in path.read_text().splitlines() if ln.strip() and not ln.startswith("#")}


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("server", type=Path)
    ap.add_argument("--world", default="globe")
    ap.add_argument("--export", type=Path)
    ap.add_argument("--no-palette-first", action="store_true", help="the pool order before palette biomes went first")
    ap.add_argument("--narrow", action="store_true", help="possible = seen, palette-only and listed biomes only")
    ap.add_argument("--possible-log", type=Path, help="a file of biome ids the climate map can return, one a line")
    ap.add_argument("--biome", action="append", help="report these (default: every exile_* biome a ring lists)")
    ap.add_argument("--sweep", help="rank every seen biome of this biome's ring as its like ground")
    args = ap.parse_args()
    world = args.server / args.world
    cache = nbt(world / "data/exile_wilderness_rings.dat")["data"]
    means = {e["biome"]: tuple(e["mean"]) for e in cache["means"]}
    pack = load_pack(args.server, world)
    rings_json = json.loads(RINGS.read_text())
    s = rings_json["slot_sharing"]
    reach, most, like = s["reach"], s["most"], s.get("like", {})
    unlisted_from = rings_json.get("unlisted_from", 2)
    retired = set().union(*(pack.expand(r) for r in rings_json.get("retired", [])))
    own_slot = pack.expand("#exile_wilderness:own_slot")
    palette = pack.expand("#exile_wilderness:palette_only")
    rings = rings_json["rings"]
    allowed, so_far, home = [], set(), {}
    for k, r in enumerate(rings):
        for ref in r.get("land", []) + r.get("mountain", []):
            for b in pack.expand(ref):
                so_far.add(b)
                home.setdefault(b, k)
        allowed.append(set(so_far))
    listed = set(so_far)
    # The climate map's possible biomes. The world doesn't record them, so: those it was seen to return, the
    # palette-only ones, and every overworld biome (--narrow: every listed one instead). An unseen biome is judged on
    # its own climate alone, doubled (ClimateMatch.distance), so one with the slot's very climate scores 0 and wins.
    wide = listed if args.narrow else pack.expand("#minecraft:is_overworld") | pack.expand("#c:is_overworld")
    possible = {b for b in set(means) | palette | wide if b in pack.climate}
    if args.possible_log:
        possible &= logged_possible(args.possible_log) | palette
    land = ring_shares(args.export, [r["name"] for r in rings])

    def allowed_in(k: int, b: str) -> bool:
        return b not in retired and (b in allowed[k] or (k >= unlisted_from and b not in listed))

    report = args.biome or sorted(b for b in listed if b.startswith("exile_") and b in pack.climate)
    missing = [b for b in like if b not in pack.climate or like[b] not in pack.climate]
    for b in missing:
        print(f"!! like row {b} -> {like[b]}: a biome is unknown to the pack")
    kinds = {b: kind(pack, b) for b in possible}

    def ring_pools(k: int, slots: list[str], like: dict) -> dict[str, list[tuple[str, float]]]:
        niches = {c: niche(pack, c, means, like) for c in possible}
        pools = {}
        for b in slots:
            scored = sorted(((distance(niches[b], niches[c]), c) for c in sorted(possible)
                             if c != b and kinds[c] == kinds[b] and c not in own_slot and allowed_in(k, c)))
            within = [(c, d) for d, c in scored if d <= reach]
            if not args.no_palette_first:  # RingBiomeSource.shares: palette-only biomes take their places first
                within = [x for x in within if x[0] in palette] + [x for x in within if x[0] not in palette]
            pools[b] = within[:most - 1]
        return pools

    def share(k: int, t: str, pools: dict, total: int) -> tuple[int, float]:
        held = [b for b, pool in pools.items() if t in (c for c, _ in pool)]
        weight = sum(land.get(k, Counter()).get(b, 0) / (1 + len(pools[b])) for b in held)
        return len(held), (100 * weight / total if total else 0.0)

    def sweep(k: int, slots: list[str], total: int) -> None:
        t = args.sweep
        rows = []
        for ref in sorted(b for b in means if kinds.get(b) == kinds.get(t) and allowed_in(k, b)):
            n, pct = share(k, t, ring_pools(k, slots, {**like, t: ref}), total)
            if n:
                rows.append((pct, n, ref))
        print(f"{rings[k]['name']}: {t} (now like {like.get(t, '-')}), the best like grounds by estimated share")
        for pct, n, ref in sorted(rows, reverse=True)[:15]:
            print(f"    {ref:<40} slots {n:<3} ~{pct:.2f}% of the ring")
    for k, r in enumerate(rings):
        # Every slot the climate map can fill in this ring with a biome the ring allows, and its pool.
        slots = sorted(b for b in possible if b not in palette and kinds[b] != "pass" and allowed_in(k, b)
                       and b not in own_slot)
        total = sum(n for b, n in land.get(k, Counter()).items() if kinds.get(b) not in (None, "pass"))
        pools = ring_pools(k, slots, like)
        if args.sweep:
            if home.get(args.sweep) == k:
                sweep(k, slots, total)
            continue
        for t in report:
            if home.get(t) != k:
                continue
            held = [(b, d) for b, pool in pools.items() for c, d in pool if c == t]
            ref = like.get(t)
            near = []
            if not held:
                nt = niche(pack, t, means, like)
                near = sorted((distance(niche(pack, b, means, like), nt), b) for b in slots)[:3]
            # A slot's export count over its pool's size: a rough, empirical estimate (see the module note).
            weight = sum(land.get(k, Counter()).get(b, 0) / (1 + len(pools[b])) for b, _ in held)
            flag = "GHOST " if not held else ""
            share = f"  ~{100 * weight / total:.2f}% of the ring" if total and held else ""
            print(f"{flag}{r['name']:<9} {t:<38} like {ref or '-':<28} {kinds.get(t, '?'):<8} "
                  f"slots {len(held)}{share}")
            for b, d in sorted(held, key=lambda x: x[1])[:6]:
                rank = [c for c, _ in pools[b]].index(t) + 1
                print(f"            shares {b} (d {d:.2f}, {rank} of {len(pools[b])})")
            for d, b in near:
                pool = pools[b]
                cut = f", pool full at {pool[-1][1]:.2f}" if len(pool) >= most - 1 else ""
                print(f"            nearest slot {b} at d {d:.2f}{cut}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
