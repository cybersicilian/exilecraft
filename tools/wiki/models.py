"""Inventory icons for 3D models: Java block/item models (elements) and GeckoLib geo models (bones and cubes).

Each model is projected the way Minecraft draws a block in the inventory (pitch 30, yaw 225), back faces culled
and the rest sorted far to near. The result is a list of textured quads the page draws on a canvas:

    [texture, u0, v0, u1, v1, ax, ay, bx, by, cx, cy, shade]

(u0, v0)-(u1, v1) is the texture rectangle as fractions of one frame; A, B and C are where its top-left,
top-right and bottom-left corners land on a 64x64 icon; shade darkens the sides.
With depth=True the row ends with three camera depths, one for each corner."""
from __future__ import annotations

import math

YAW, PITCH = math.radians(225), math.radians(30)
SHADE = {"up": 0.0, "down": 0.5, "north": 0.2, "south": 0.2, "east": 0.4, "west": 0.4}
NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
MAX_QUADS = 160


def _rot(p, axis: str, deg: float, origin=(0, 0, 0)):
    if not deg:
        return p
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = (p[0] - origin[0], p[1] - origin[1], p[2] - origin[2])
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + origin[0], y + origin[1], z + origin[2])


def _view(p):
    """World -> camera: yaw about Y, then pitch about X. Returns (screen x, screen y down, depth toward camera)."""
    x, y, z = p
    c, s = math.cos(YAW), math.sin(YAW)
    x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(PITCH), math.sin(PITCH)
    y, z = y * c - z * s, y * s + z * c
    return (x, -y, z)


def _corners(face: str, f, t):
    """The 3D corners of a face that the texture's top-left (A), top-right (B) and bottom-left (C) land on."""
    fx, fy, fz = f
    tx, ty, tz = t
    return {
        "up": ((fx, ty, fz), (tx, ty, fz), (fx, ty, tz)),
        "down": ((fx, fy, tz), (tx, fy, tz), (fx, fy, fz)),
        "north": ((tx, ty, fz), (fx, ty, fz), (tx, fy, fz)),
        "south": ((fx, ty, tz), (tx, ty, tz), (fx, fy, tz)),
        "west": ((fx, ty, fz), (fx, ty, tz), (fx, fy, fz)),
        "east": ((tx, ty, tz), (tx, ty, fz), (tx, fy, tz)),
    }[face]


def _default_uv(face: str, f, t):
    fx, fy, fz = f
    tx, ty, tz = t
    return {
        "down": [fx, 16 - tz, tx, 16 - fz], "up": [fx, fz, tx, tz],
        "north": [16 - tx, 16 - ty, 16 - fx, 16 - fy], "south": [fx, 16 - ty, tx, 16 - fy],
        "west": [fz, 16 - ty, tz, 16 - fy], "east": [16 - tz, 16 - ty, 16 - fz, 16 - fy],
    }[face]


def _face(tex, uv, A, B, C, rot, xf, face_n, shade):
    """One face: rotate the texture, make u0 < u1 and v0 < v1, transform the corners, cull back faces."""
    D = tuple(B[i] + C[i] - A[i] for i in range(3))
    ring = [A, B, D, C]
    k = (int(rot or 0) // 90) % 4
    A, B, C = ring[k], ring[(k + 1) % 4], ring[(k + 3) % 4]
    u0, v0, u1, v1 = uv
    if u0 > u1:
        A, B, C = B, A, tuple(C[i] + B[i] - A[i] for i in range(3))
        u0, u1 = u1, u0
    if v0 > v1:
        A, B, C = C, tuple(B[i] + C[i] - A[i] for i in range(3)), A
        v0, v1 = v1, v0
    if u1 - u0 < 1e-6 or v1 - v0 < 1e-6:
        return None
    n = xf(face_n, normal=True)
    if _view(n)[2] <= 1e-6:
        return None
    a, b, c = (_view(xf(P)) for P in (A, B, C))
    depth = (a[2] + b[2] + c[2]) / 3 + (b[2] - a[2]) / 2 * 0 + 0
    return [depth, tex, u0, v0, u1, v1, a, b, c, shade]


def _finish(quads: list, limit: int = MAX_QUADS, *, depth=False) -> list | None:
    quads = [q for q in quads if q]
    if not quads:
        return None
    quads.sort(key=lambda q: q[0])  # far first (depth grows toward the camera)
    quads = quads[-limit:]
    pts = []
    for q in quads:
        a, b, c = q[6], q[7], q[8]
        d = (b[0] + c[0] - a[0], b[1] + c[1] - a[1])
        pts += [a[:2], b[:2], c[:2], d]
    x0, x1 = min(p[0] for p in pts), max(p[0] for p in pts)
    y0, y1 = min(p[1] for p in pts), max(p[1] for p in pts)
    span = max(x1 - x0, y1 - y0) or 1
    k = 60 / span
    ox, oy = (64 - (x1 - x0) * k) / 2, (64 - (y1 - y0) * k) / 2
    out = []
    for _, tex, u0, v0, u1, v1, a, b, c, shade in quads:
        p = lambda P: (round((P[0] - x0) * k + ox, 1), round((P[1] - y0) * k + oy, 1))
        (ax, ay), (bx, by), (cx, cy) = p(a), p(b), p(c)
        face = [tex, round(u0, 4), round(v0, 4), round(u1, 4), round(v1, 4), ax, ay, bx, by, cx, cy, shade]
        if depth:
            # Intersecting boxes need the depth of each corner, e.g.
            # a chest latch crossing the lid, or a snout over a face.
            face.extend(round(v[2], 6) for v in (a, b, c))
        out.append(face)
    return out


def java_quads(elements: list, resolve, *, depth=False) -> list | None:
    """elements: a Java model's "elements"; resolve("#side") -> texture id or None."""
    quads = []
    for el in elements[:200]:
        f, t = el.get("from"), el.get("to")
        if not (isinstance(f, list) and isinstance(t, list) and len(f) == 3 and len(t) == 3):
            continue
        r = el.get("rotation") or {}
        def xf(P, normal=False, r=r):
            if normal:
                return _rot(P, r.get("axis", "y"), r.get("angle", 0))
            P = _rot(P, r.get("axis", "y"), r.get("angle", 0), r.get("origin", (8, 8, 8)))
            return (P[0] - 8, P[1] - 8, P[2] - 8)
        for face, spec in (el.get("faces") or {}).items():
            if face not in NORMAL or not isinstance(spec, dict):
                continue
            tex = resolve(spec.get("texture", ""))
            if not tex:
                continue
            uv = spec.get("uv") or _default_uv(face, f, t)
            A, B, C = _corners(face, f, t)
            q = _face(tex, [x / 16 for x in uv], A, B, C, spec.get("rotation", 0), xf, NORMAL[face], SHADE[face])
            quads.append(q)
    return _finish(quads, depth=depth)


def bedrock_geometry(doc: dict, name: str, parents: dict | None = None) -> dict | None:
    """The geometry for one entity from a Bedrock file, old (1.8 "geometry.x") or new ("minecraft:geometry") format."""
    cands = []
    for g in doc.get("minecraft:geometry") or []:
        if isinstance(g, dict):
            cands.append((g.get("description", {}).get("identifier", ""), g))
    for k, v in doc.items():
        if k.startswith("geometry.") and isinstance(v, dict) and v.get("bones"):
            d = {"texture_width": v.get("texturewidth", 64), "texture_height": v.get("textureheight", 32)}
            cands.append((k, {"description": d, "bones": v["bones"]}))
    cands = [c for c in cands if c[1].get("bones")]
    if not cands:
        return None
    cands.sort(key=lambda c: (c[0].split(":")[0].replace("geometry.", "").split(".v")[0] != name, "armor" in c[0], len(c[0])))
    best = cands[0]
    if ":" in best[0]:
        base_id = best[0].split(":", 1)[1]
        # The same-file sheep layer is wool over the ordinary sheared model.
        parent = next((c for c in cands if c[0] == base_id), None)
        if parent:
            best = parent
        elif parents and base_id in parents:
            # External model extensions add cubes to existing bones. The
            # witch's nose wart shares a joint with the villager nose.
            bones = {b["name"]: b for b in parents[base_id]}
            for bone in best[1]["bones"]:
                inherited = bones.get(bone["name"], {})
                cubes = [*inherited.get("cubes", []), *bone.get("cubes", [])]
                bones[bone["name"]] = {**inherited, **bone, "cubes": cubes}
            return {"minecraft:geometry": [{**best[1], "bones": list(bones.values())}]}
    return {"minecraft:geometry": [best[1]]}


def geo_quads(geo: dict, tex: str, size: tuple | None = None, *, depth=False) -> list | None:
    """A GeckoLib / Bedrock geometry file drawn with one texture (size: the texture's real pixel size)."""
    g = (geo.get("minecraft:geometry") or [None])[0]
    if not isinstance(g, dict):
        return None
    desc = g.get("description", {})
    tw, th = float(desc.get("texture_width") or 64), float(desc.get("texture_height") or 64)
    if size and size[0] and size[1]:
        th = size[1] * tw / size[0]  # uv is in the declared size; the image may be taller (64x64 vs 64x32)
    bones = {b.get("name"): b for b in g.get("bones", []) if isinstance(b, dict)}

    def bone_xf(name, P, normal=False, depth=0):
        b = bones.get(name)
        if not b or depth > 32:
            return P
        rx, ry, rz = (b.get("rotation") or b.get("bind_pose_rotation") or [0, 0, 0])
        piv = b.get("pivot") or [0, 0, 0]
        piv = (-piv[0], piv[1], piv[2])
        o = (0, 0, 0) if normal else piv
        P = _rot(_rot(_rot(P, "x", rx, o), "y", -ry, o), "z", -rz, o)
        return bone_xf(b.get("parent"), P, normal, depth + 1)

    quads = []
    for name, b in bones.items():
        if b.get("neverRender") or (name or "").lower() in ("armor", "helmet", "brim", "bodyarmor", "leftitem", "rightitem", "held_item") or "armor" in (name or "").lower():
            continue
        for cube in (b.get("cubes") or [])[:400]:
            o, s = cube.get("origin"), cube.get("size")
            if not (o and s):
                continue
            inf = cube.get("inflate", 0) or 0
            # Bedrock x runs the other way from Java's
            f = (-(o[0] + s[0]) - inf, o[1] - inf, o[2] - inf)
            t = (-o[0] + inf, o[1] + s[1] + inf, o[2] + s[2] + inf)
            cr = cube.get("rotation") or [0, 0, 0]
            cp = cube.get("pivot") or [0, 0, 0]
            cp = (-cp[0], cp[1], cp[2])
            def xf(P, normal=False, cr=cr, cp=cp, name=name):
                oo = (0, 0, 0) if normal else cp
                P = _rot(_rot(_rot(P, "x", cr[0], oo), "y", -cr[1], oo), "z", -cr[2], oo)
                return bone_xf(name, P, normal)
            uv = cube.get("uv")
            w, h, d = s
            faces = {}
            if isinstance(uv, list) and len(uv) == 2:
                u, v = uv
                faces = {"north": (u + d, v + d, w, h), "east": (u, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h),
                         "west": (u + d + w, v + d, d, h), "up": (u + d, v, w, d), "down": (u + d + w, v, w, d)}
                if cube.get("mirror"):
                    faces = {k: (fu + fw, fv, -fw, fh) for k, (fu, fv, fw, fh) in faces.items()}
                faces["east"], faces["west"] = faces["west"], faces["east"]  # x is mirrored into Java space
            elif isinstance(uv, dict):
                for k, fs in uv.items():
                    if isinstance(fs, dict) and fs.get("uv") is not None:
                        su = fs.get("uv_size") or [0, 0]
                        faces[k] = (fs["uv"][0], fs["uv"][1], su[0], su[1])
            for face, (fu, fv, fw, fh) in faces.items():
                if face not in NORMAL:
                    continue
                A, B, C = _corners(face, f, t)
                layer = cube.get("_atlas", tex) if depth else tex
                q = _face(layer, [fu / tw, fv / th, (fu + fw) / tw, (fv + fh) / th], A, B, C, 0, xf, NORMAL[face], SHADE[face])
                quads.append(q)
    # A rig can have hundreds of bones. The block-model limit clips limbs
    # and bodies behind the nearest faces of complex creatures.
    return _finish(quads, limit=8192, depth=depth)
