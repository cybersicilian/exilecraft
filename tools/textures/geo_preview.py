#!/usr/bin/env python3
"""Preview a GeckoLib (Bedrock) entity model at rest, textured, from two three-quarter views, without a game.

    python3 tools/textures/geo_preview.py MODEL.geo.json TEXTURE.png OUT.png [--scale 6] [--anim FILE NAME --at S]

Warps every cube face's texels onto the screen (painter's order by face, back faces culled; HD skins with several
texels a model pixel work), keeps the ``*_glowmask.png`` texels full bright and dims the rest a little, as by dusk
light, draws see-through texels see-through, and puts the front-left and back-right views side by side on a dusk background. With ``--anim`` it
poses the bones at time S of an animation first (rotation and position keyframes, linear between them), so a tell
can be judged as a still; with ``--frames N`` it draws a strip of N frames through the clip instead. Rotations and
moves follow GeckoLib exactly (``rot``), so the preview is the game's view seen in a mirror: left and right swap,
but every twist, roll and step goes the way it will in game.
"""
from __future__ import annotations

import argparse
import json
import math
import os

import numpy as np
from PIL import Image

Mat = np.ndarray


def rot(rx: float, ry: float, rz: float) -> Mat:
    """A Bedrock rotation as GeckoLib draws it, in the model file's own axes. GeckoLib mirrors the model in x when it
    loads it and turns X and Y back ((-x, -y, z), Z then Y then X); undoing the mirror leaves (-x, +y, -z) here."""
    x, y, z = (math.radians(a) for a in (-rx, ry, -rz))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def affine(pivot: list[float], r: Mat, move: np.ndarray | None = None) -> Mat:
    """4x4: rotate by r about pivot, then move."""
    p = np.array(pivot, dtype=float)
    m = np.eye(4)
    m[:3, :3] = r
    m[:3, 3] = p - r @ p + (move if move is not None else 0)
    return m


def keyframe(channel, t: float) -> list[float] | None:
    if channel is None:
        return None
    if isinstance(channel, list):
        return [float(v) for v in channel]
    if isinstance(channel, dict) and "vector" in channel:
        return [float(v) for v in channel["vector"]]
    times = sorted((float(k), v) for k, v in channel.items())

    def vec(v):
        v = v.get("post", v.get("vector", v)) if isinstance(v, dict) else v
        if isinstance(v, dict):
            v = v.get("vector", [0, 0, 0])
        return np.array([float(c) if not isinstance(c, str) else 0.0 for c in v])

    if t <= times[0][0]:
        return list(vec(times[0][1]))
    for (t0, v0), (t1, v1) in zip(times, times[1:]):
        if t0 <= t <= t1:
            a = 0 if t1 == t0 else (t - t0) / (t1 - t0)
            return list(vec(v0) * (1 - a) + vec(v1) * a)
    return list(vec(times[-1][1]))


def transforms(geo: dict, pose: dict) -> dict[str, Mat]:
    bones = {b["name"]: b for b in geo["bones"]}
    done: dict[str, Mat] = {}

    def of(name: str) -> Mat:
        if name in done:
            return done[name]
        b = bones[name]
        r0 = b.get("rotation", [0, 0, 0])
        extra = pose.get(name, {})
        dr = extra.get("rotation") or [0, 0, 0]
        dp = extra.get("position") or [0, 0, 0]
        local = affine(b.get("pivot", [0, 0, 0]), rot(*(a + d for a, d in zip(r0, dr))),
                       np.array(dp, dtype=float))  # GeckoLib moves by (-x, y, z) in its mirrored space
        parent = b.get("parent")
        done[name] = (of(parent) if parent in bones else np.eye(4)) @ local
        return done[name]

    for name in bones:
        of(name)
    return done


def extent(geo: dict, pose: dict, skip: set[str] | None = None) -> tuple[float, float]:
    """The lowest and highest corners of the posed model, model pixels (the cubes of bones in ``skip`` left out). A
    pose gives each bone its rotation, or ``{"rotation": ..., "position": ...}``."""
    at = transforms(geo, {k: (v if isinstance(v, dict) else {"rotation": v}) for k, v in pose.items()})
    low, high = math.inf, -math.inf
    for b in geo["bones"]:
        if skip and b["name"] in skip:
            continue
        for cb in b.get("cubes", []):
            (x0, y0, z0), (w, h, d) = cb["origin"], cb["size"]
            corners = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
            if "rotation" in cb:
                corners = affine(cb["pivot"], rot(*cb["rotation"])) @ corners
            ys = (at[b["name"]] @ corners)[1]
            low, high = min(low, float(ys.min())), max(high, float(ys.max()))
    return low, high


SIDES = ("north", "south", "east", "west", "up", "down")


def face_rects(cube: dict) -> dict[str, tuple[float, float, float, float]]:
    """Each face's texture rect (x, y, w, h) in model pixels, read the way the box-UV layout reads it. A box-UV cube
    unfolds from its ``uv`` corner; a per-face cube (``uv`` a dict, Blockbench's per-face export) names each face's
    ``uv`` corner and ``uv_size``, where a negative size reads the rect backwards. Box UV reads every face forwards
    except the underside, which Blockbench writes with a negative height, so that one is the face read as is. A face a
    per-face cube leaves out is not drawn. A negative w or h in the result means: read that way backwards."""
    (w, h, d), uv = cube["size"], cube["uv"]
    if not isinstance(uv, dict):
        u, v = uv
        return dict(zip(SIDES, [(u + d, v + d, w, h), (u + 2 * d + w, v + d, w, h), (u, v + d, d, h),
                                (u + d + w, v + d, d, h), (u + d, v, w, d), (u + d + w, v + d, w, -d)]))
    out = {}
    for side in SIDES:
        f = uv.get(side)
        if f is None:
            continue
        (fu, fv), (fw, fh) = f["uv"], f.get("uv_size", [0, 0])
        if fw == 0 or fh == 0:
            continue
        out[side] = (fu, fv, fw, fh)
    return out


def faces(cube: dict):
    """Each face of a cube: its texture rect (x, y, w, h, never negative) and its 3D origin and edge vectors (s across
    the rect, t down it). A rect read backwards turns its edge vector round instead, so callers read every rect
    forwards; a box-UV cube gives exactly the rects and vectors of its unfolded layout."""
    (x0, y0, z0), (w, h, d) = cube["origin"], cube["size"]
    x1, y1, z1 = x0 + w, y0 + h, z0 + d
    P = lambda *c: np.array(c, dtype=float)
    geom = {  # s x t is each face's outward normal
        "north": (P(x0, y1, z0), P(w, 0, 0), P(0, -h, 0)),     # front, -z
        "south": (P(x1, y1, z1), P(-w, 0, 0), P(0, -h, 0)),
        "east": (P(x1, y1, z0), P(0, 0, d), P(0, -h, 0)),      # +x
        "west": (P(x0, y1, z1), P(0, 0, -d), P(0, -h, 0)),     # -x
        "up": (P(x1, y1, z0), P(-w, 0, 0), P(0, 0, d)),
        "down": (P(x1, y0, z0), P(-w, 0, 0), P(0, 0, d)),      # read backwards in v: the box-UV underside
    }
    if not isinstance(cube["uv"], dict):  # box UV, exactly as unfolded (no arithmetic on the rects)
        u, v = cube["uv"]
        geom["down"] = (P(x1, y0, z1), P(-w, 0, 0), P(0, 0, -d))
        rects = [(u + d, v + d, w, h), (u + 2 * d + w, v + d, w, h), (u, v + d, d, h), (u + d + w, v + d, d, h),
                 (u + d, v, w, d), (u + d + w, v, w, d)]
        return [(r, *geom[side]) for side, r in zip(SIDES, rects)]
    out = []
    for side, (fx, fy, fw, fh) in face_rects(cube).items():
        o, s, t = geom[side]
        if fw < 0:
            fx, fw, o, s = fx + fw, -fw, o + s, -s
        if fh < 0:
            fy, fh, o, t = fy + fh, -fh, o + t, -t
        out.append(((fx, fy, fw, fh), o, s, t))
    return out


def render(geo: dict, tex: np.ndarray, glow: np.ndarray | None, yaw: float, scale: int, pose: dict,
           frame: float | None = None) -> Image.Image:
    mats = transforms(geo, pose)
    k = tex.shape[1] / geo["description"]["texture_width"]  # texels a model pixel (HD skins have more than one)
    lit = tex.astype(float).copy()
    dim = np.ones(tex.shape[:2], dtype=bool) if glow is None else glow[..., 3] == 0
    lit[dim, :3] *= 0.82  # lit by the world (dusk); glowing texels stay full bright, as in game
    lit = Image.fromarray(np.clip(lit, 0, 255).astype(np.uint8), "RGBA")
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    pitch = math.radians(22)
    view = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    view = np.array([[1, 0, 0], [0, math.cos(pitch), -math.sin(pitch)], [0, math.sin(pitch), math.cos(pitch)]]) @ view
    quads = []
    for bone in geo["bones"]:
        m = mats[bone["name"]]
        for cube in bone.get("cubes", []):
            cm = m
            if "rotation" in cube:
                cm = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"]))
            for (fx, fy, fw, fh), o, s, t in faces(cube):
                if fw <= 0 or fh <= 0:
                    continue
                o3 = view @ (cm[:3, :3] @ o + cm[:3, 3])
                s3, t3 = view @ (cm[:3, :3] @ s), view @ (cm[:3, :3] @ t)
                if np.cross(s3, t3)[2] < 0:
                    continue
                corners = [o3, o3 + s3, o3 + s3 + t3, o3 + t3]
                rect = (int(round(fx * k)), int(round(fy * k)), int(round(fw * k)), int(round(fh * k)))
                quads.append((float(np.mean([p[2] for p in corners])), o3, s3, t3, rect))
    quads.sort(key=lambda q: q[0])
    pts = np.array([p[:2] for _, o, s, t, _ in quads for p in (o, o + s, o + s + t, o + t)]) if quads else np.zeros((1, 2))
    lo, hi = pts.min(axis=0) - 4, pts.max(axis=0) + 4
    if frame is not None:  # one frame for every image of a strip, so motion reads against it
        lo, hi = np.array([-frame, -frame * 0.35]), np.array([frame, frame * 1.25])
    img = Image.new("RGBA", (int((hi[0] - lo[0]) * scale), int((hi[1] - lo[1]) * scale)), (28, 26, 34, 255))
    for _, o, s, t, (tx, ty, tw, th) in quads:
        p0 = np.array([(o[0] - lo[0]) * scale, (hi[1] - o[1]) * scale])
        sv, tv = np.array([s[0], -s[1]]) * scale, np.array([t[0], -t[1]]) * scale
        cs = [p0, p0 + sv, p0 + sv + tv, p0 + tv]
        bx0, by0 = (int(math.floor(min(c[i] for c in cs))) for i in (0, 1))
        bx1, by1 = (int(math.ceil(max(c[i] for c in cs))) for i in (0, 1))
        if bx1 <= bx0 or by1 <= by0:
            continue
        mtx = np.array([[sv[0], tv[0]], [sv[1], tv[1]]])
        if abs(np.linalg.det(mtx)) < 1e-9:
            continue
        inv = np.linalg.inv(mtx)
        ca = inv @ (np.array([bx0 + 0.5, by0 + 0.5]) - p0)
        coeffs = (tw * inv[0, 0], tw * inv[0, 1], tw * ca[0], th * inv[1, 0], th * inv[1, 1], th * ca[1])
        face = lit.crop((tx, ty, tx + tw, ty + th))
        warped = face.transform((bx1 - bx0, by1 - by0), Image.AFFINE, coeffs, resample=Image.NEAREST,
                                fillcolor=(0, 0, 0, 0))
        img.alpha_composite(warped, (bx0, by0))
    return img.convert("RGB")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("texture")
    ap.add_argument("out")
    ap.add_argument("--scale", type=int, default=6)
    ap.add_argument("--anim", nargs=2, metavar=("FILE", "NAME"))
    ap.add_argument("--at", type=float, default=0.0)
    ap.add_argument("--hide", default="", help="bones to leave out, comma separated (with their children)")
    ap.add_argument("--yaws", default="150,-30", help="view yaws in degrees, comma separated (180 is straight on)")
    ap.add_argument("--frames", type=int, default=0, help="with --anim: a strip of this many frames at the first yaw")
    ap.add_argument("--frame", type=float, default=90.0, help="half-size of the fixed frame a strip is drawn in")
    args = ap.parse_args()
    geo = json.load(open(args.model))["minecraft:geometry"][0]
    hidden = {b for b in args.hide.split(",") if b}
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}

    def shown(name):
        while name is not None:
            if name in hidden:
                return False
            name = parents.get(name)
        return True

    for bone in geo["bones"]:
        if not shown(bone["name"]):
            bone["cubes"] = []
    tex = np.asarray(Image.open(args.texture).convert("RGBA"))
    gpath = args.texture[:-4] + "_glowmask.png"
    glow = np.asarray(Image.open(gpath).convert("RGBA")) if os.path.exists(gpath) else None
    pose: dict = {}
    if args.anim:
        anims = json.load(open(args.anim[0]))["animations"]
        name = next(k for k in anims if k == args.anim[1] or k.endswith("." + args.anim[1]))
        for bone, ch in anims[name].get("bones", {}).items():
            pose[bone] = {"rotation": keyframe(ch.get("rotation"), args.at),
                          "position": keyframe(ch.get("position"), args.at)}
    if args.anim and args.frames:
        # A strip of the clip at the first yaw, evenly spaced from its start to its end, framed alike.
        clip = anims[name]
        length = float(clip.get("animation_length", 1.0))
        yaw = float(args.yaws.split(",")[0])
        views = []
        for i in range(args.frames):
            t = length * i / max(1, args.frames - 1)
            fpose = {bone: {"rotation": keyframe(ch.get("rotation"), t), "position": keyframe(ch.get("position"), t)}
                     for bone, ch in clip.get("bones", {}).items()}
            views.append(render(geo, tex, glow, yaw, args.scale, fpose, frame=args.frame))
    else:
        views = [render(geo, tex, glow, yaw, args.scale, pose) for yaw in (float(y) for y in args.yaws.split(","))]
    out = Image.new("RGB", (sum(v.width for v in views), max(v.height for v in views)), (28, 26, 34))
    x = 0
    for v in views:
        out.paste(v, (x, out.height - v.height))
        x += v.width
    out.save(args.out)
    print("wrote", args.out)


if __name__ == "__main__":
    main()
