#!/usr/bin/env python3
"""Kaplan's reveal, previewed (docs/bosses/23-kaplan.md, The call): his current rig and clips (kneel, then rise), the
Great Span, the dais, the hall's walls and fire cages and three player stand-ins on bay 0, drawn in flat shades in
perspective from a scene file's camera track (libs/exile-rules CameraTrack's Catmull-Rom and easing, ported) with the
intro bars and the card. The close shots must show nothing that gives his size; the wide shot must hold both him and
the players. Rerun it whenever his kneel or rise changes, and move the keys if a shot loses its subject.

    python3 kaplan_reveal_preview.py SCENE.json OUT_DIR [--rise BEAT] [--phase SECONDS] [--fps 6] [--stills]
    python3 kaplan_reveal_preview.py --measure hood,mask,cage,right_hand,axe_head
Writes keys.png (a frame at every camera key and just before it) and, without --stills, scene.gif. --measure prints
where those bones are in the scene's frame (blocks: x his right, y up, z toward the players) while he kneels and rises.
The arena's numbers are KaplanArena's (scene z = keep z + 66); the cages' z are a guess.
"""
from __future__ import annotations

import json
import math
import os
import pickle
import sys
import tempfile

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
# The skin and its model as bosses.py baked them into Exile Frontier: each face is shaded by its mean colour.
ASSETS = os.path.join(ROOT, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets",
                      "exile_frontier")
sys.path.insert(0, ROOT)
sys.path.insert(0, HERE)
from geo_grip import Rig, held, sample  # noqa: E402
from geo_preview import affine, rot  # noqa: E402
import kaplan_rig  # noqa: E402
import kaplan_clips as kc  # noqa: E402

W, H = 640, 360
BAR = 0.12
TPS = 20
MC_FOV = 70.0


# ---------------- camera track (libs/exile-rules CameraTrack) ----------------
def ease(u, a, b):
    if a and b:
        return u * u * (3 - 2 * u)
    if a:
        return u * u * (2 - u)
    if b:
        return u * (1 + u - u * u)
    return u


def cr(p0, p1, p2, p3, u):
    u2, u3 = u * u, u * u * u
    return 0.5 * ((2 * p1) + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u2 + (-p0 + 3 * p1 - 3 * p2 + p3) * u3)


def track_at(keys, t):
    i = 0
    while i + 1 < len(keys) and keys[i + 1]["t"] <= t:
        i += 1
    k1 = keys[i]
    if k1.get("eye"):
        return None
    if i == len(keys) - 1 or t <= k1["t"]:
        return k1["pos"], k1["look"], k1["fov"]
    k2 = keys[i + 1]
    if k2.get("eye") or k2.get("cut"):
        return k1["pos"], k1["look"], k1["fov"]
    u = (t - k1["t"]) / max(1e-9, k2["t"] - k1["t"])
    rs = i == 0 or k1.get("cut") or keys[i - 1].get("eye")
    re = i + 1 == len(keys) - 1 or keys[i + 2].get("cut") or keys[i + 2].get("eye")
    u = ease(u, rs, re)
    p0 = 2 * k1["pos"] - k2["pos"] if rs else keys[i - 1]["pos"]
    p3 = 2 * k2["pos"] - k1["pos"] if re else keys[i + 2]["pos"]
    l0 = 2 * k1["look"] - k2["look"] if rs else keys[i - 1]["look"]
    l3 = 2 * k2["look"] - k1["look"] if re else keys[i + 2]["look"]
    return cr(p0, k1["pos"], k2["pos"], p3, u), cr(l0, k1["look"], k2["look"], l3, u), k1["fov"] + (k2["fov"] - k1["fov"]) * u


def load_scene(path):
    s = json.load(open(path))
    unit = 60.0 / s["bpm"] if s.get("clock") == "beats" else 1.0 / TPS  # seconds per unit
    keys = []
    for k in s["track"]:
        d = {"t": k["t"] * unit, "eye": k.get("eye", False), "cut": k.get("cut", False) or k.get("eye", False)}
        if not d["eye"]:
            d.update(pos=np.array(k["pos"], float), look=np.array(k["look"], float), fov=k.get("fov", 1.0))
        keys.append(d)
    keys.sort(key=lambda k: k["t"])
    cards = [(c["t"] * unit, c.get("length", 80) * unit) for c in s.get("cues", []) if "card" in c]
    return s, unit, keys, s["length"] * unit, cards


# ---------------- Kaplan (his rig and clips as kaplan_rig.py and kaplan_clips.py make them now) ----------------
def kaplan_frames():
    geo = kaplan_rig.model()["minecraft:geometry"][0]
    rig = Rig(geo)
    names = [b["name"] for b in geo["bones"]]
    stamp = os.path.getmtime(kc.__file__)
    cache_file = os.path.join(tempfile.gettempdir(), f"kaplan_reveal_clips_{int(stamp)}.pkl")
    if os.path.exists(cache_file):
        clips = pickle.load(open(cache_file, "rb"))
    else:
        clips = {}
        for name in ("kneel", "rise"):
            c = held(getattr(kc, name)(rig), rig, {"axe": kc.AXE}, kc.GRIPS, kc.ARMS)
            c.pop("_grip_miss", None)
            clips[name] = c
        pickle.dump(clips, open(cache_file, "wb"))
    pv = json.load(open(os.path.join(ASSETS, "geo/entity/kaplan.geo.json")))["minecraft:geometry"][0]
    tex = np.array(Image.open(os.path.join(ASSETS, "textures/entity/kaplan.png")).convert("RGBA")).astype(float)
    k = tex.shape[1] / pv["description"]["texture_width"]
    pvb = {b["name"]: b for b in pv["bones"]}

    def colour(bone, ci, cube):
        b = pvb.get(bone)
        if b and ci < len(b.get("cubes", [])) and b["cubes"][ci]["size"] == cube["size"]:
            u, v = b["cubes"][ci]["uv"]
            w, h, d = cube["size"]
            x0, y0, x1, y1 = int((u + d) * k), int((v + d) * k), int((u + d + w) * k), int((v + d + h) * k)
            px = tex[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)]
            px = px[px[..., 3] > 0]
            if len(px):
                return px[:, :3].mean(0)
        if bone.startswith("axe_head") or bone.startswith("axe_edge") or bone.startswith("axe_beard"):
            return np.array([90, 92, 96.0])
        if bone.startswith("axe"):
            return np.array([92, 64, 40.0])
        return np.array([70, 62, 58.0])

    glowy = {"mask_eyes", "face_eyes", "cage_fire", "fire", "vent_0_glow", "vent_1_glow", "vent_2_glow"}

    def parts(clip, t, names_wanted):
        pose = sample(clips[clip], names, t)
        out = {}
        for b in geo["bones"]:
            if b["name"] not in names_wanted:
                continue
            m = rig.matrix(pose, b["name"])
            pts = []
            for cube in b.get("cubes", []):
                (x0, y0, z0), (w, h, d) = cube["origin"], cube["size"]
                c = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
                p = (m @ c)[:3].T
                pts.append(np.stack([-p[:, 0], p[:, 1], -p[:, 2]], 1) / 8.0)
            if pts:
                out[b["name"]] = np.concatenate(pts)
        return out

    def boxes(clip, t):
        pose = sample(clips[clip], names, t)
        out = []
        for b in geo["bones"]:
            m = rig.matrix(pose, b["name"])
            for ci, cube in enumerate(b.get("cubes", [])):
                cm = m
                if "rotation" in cube:
                    cm = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"]))
                (x0, y0, z0), (w, h, d) = cube["origin"], cube["size"]
                c = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
                p = (cm @ c)[:3].T
                scene = np.stack([-p[:, 0], p[:, 1], -p[:, 2]], 1) / 8.0
                col = colour(b["name"], ci, cube)
                out.append((scene, col, b["name"] in glowy))
        return out

    boxes.parts = parts
    return boxes, clips


# ---------------- the arena (docs/bosses/23-kaplan.md, KaplanArena; scene z = keep z + 66) ----------------
def env_boxes():
    out = []
    def box(x0, x1, y0, y1, z0, z1, col, glow=False):
        c = np.array([[x, y, z] for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)], float)
        out.append((c, np.array(col, float), glow))
    for bay in range(5):
        south = -5 - bay * 14
        north = south - 10
        z0, z1 = north + 66, south + 1 + 66
        for row in range(z0, z1):  # one plank course per block, so the block grid shows scale
            col = (118, 86, 52) if row % 2 else (104, 76, 46)
            box(-15, 16, -1, 0, row, row + 1, col)
        if bay < 4:
            box(-15, 16, -41, 0, z0 - 3, z0, (88, 86, 84))  # the pier north of it
    box(-24, 25, -4, 0, 62, 66, (96, 94, 92))     # the landing
    box(-29, 30, 0, 44, 66, 74, (70, 66, 64))     # the inner wall (a gate arch cut below)
    box(-30, -29, -41, 56, -26, 66, (62, 58, 56))  # the Pit Hall's walls
    box(29, 30, -41, 56, -26, 66, (62, 58, 56))
    box(-29, 30, -42, -41, -26, 66, (230, 110, 30), True)  # the lava
    for s in range(4):  # the dais's four steps and the throne
        box(-15, 16, 0, s + 1, -26, -6 - s * 2, (84, 80, 78))
    box(-5, 6, 4, 18, -24, -18, (60, 40, 38))
    box(-30, 31, 0, 84, -48, -27, (54, 50, 50))   # the donjon
    for x in (-20, 20):
        for z in (8, 30, 52):
            box(x - 1.5, x + 1.5, 30, 34, z - 1.5, z + 1.5, (240, 140, 40), True)
            box(x - 0.1, x + 0.1, 34, 56, z - 0.1, z + 0.1, (40, 40, 40))
    for x, z in ((0.2, 59.0), (-2.6, 56.6), (3.1, 60.6)):  # three players
        box(x - 0.3, x + 0.3, 0, 1.8, z - 0.3, z + 0.3, (60, 170, 255))
    return out


# ---------------- drawing ----------------
FACES = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
SKY = (26, 16, 16)


def draw(boxes, cam, look, fov, card=False):
    to_w = np.array([-1.0, 1.0, 1.0])  # scene (x his right) to a right-handed world at yaw 0
    eye, at = cam * to_w, look * to_w
    f = at - eye
    f /= np.linalg.norm(f)
    r = np.cross(f, [0, 1, 0])
    r /= np.linalg.norm(r)
    u = np.cross(r, f)
    focal = (H / 2) / math.tan(math.radians(MC_FOV * fov) / 2)
    light = np.array([0.3, 0.8, 0.5])
    light /= np.linalg.norm(light)
    polys = []
    for corners, col, glow in boxes:
        cw = corners * to_w
        centre = cw.mean(0)
        for fc in FACES:
            q = cw[list(fc)]
            n = np.cross(q[1] - q[0], q[3] - q[0])
            if np.linalg.norm(n) < 1e-9:
                continue
            n /= np.linalg.norm(n)
            if np.dot(n, q.mean(0) - centre) < 0:
                n = -n
            if np.dot(n, q.mean(0) - eye) >= 0:
                continue
            d = q - eye
            z = d @ f
            if (z < 0.2).any():
                continue
            sx = W / 2 + (d @ r) / z * focal
            sy = H / 2 - (d @ u) / z * focal
            shade = 1.0 if glow else 0.45 + 0.55 * max(0.0, float(n @ light))
            fog = math.exp(-float(z.mean()) / 160.0)
            c = col * shade * fog + np.array(SKY) * (1 - fog)
            polys.append((float(z.mean()), list(zip(sx, sy)), tuple(int(v) for v in np.clip(c, 0, 255))))
    polys.sort(key=lambda p: -p[0])
    img = Image.new("RGB", (W, H), SKY)
    g = ImageDraw.Draw(img)
    for _, pts, c in polys:
        g.polygon(pts, fill=c)
    bar = int(H * BAR)
    g.rectangle([0, 0, W, bar], fill=(0, 0, 0))
    g.rectangle([0, H - bar, W, H], fill=(0, 0, 0))
    if card:
        g.rectangle([int(W * 0.07), H - bar - 18, int(W * 0.6), H - bar + 14], fill=(110, 36, 20))
        g.text((int(W * 0.07) + 8, H - bar - 14), "KAPLAN  -  Lieutenant of Einhar", fill=(255, 210, 122))
    return img


def main():
    if sys.argv[1] == "--measure":
        boxes, clips = kaplan_frames()
        times = [("kneel", clips["kneel"]["length"] * i / 8) for i in range(8)]
        times += [("rise", 0.0), ("rise", 3.1), ("rise", clips["rise"]["length"] - 0.001)]
        for clip, t in times:
            ps = boxes.parts(clip, t, set(sys.argv[2].split(",")))
            for n, pts in ps.items():
                lo, hi = pts.min(0), pts.max(0)
                print(f"{clip} {t:4.1f} {n:18s} x {lo[0]:6.1f}..{hi[0]:6.1f}  y {lo[1]:6.1f}..{hi[1]:6.1f}  z {lo[2]:6.1f}..{hi[2]:6.1f}")
        return
    path, out = sys.argv[1], sys.argv[2]
    rise = float(sys.argv[sys.argv.index("--rise") + 1]) if "--rise" in sys.argv else None
    fps = float(sys.argv[sys.argv.index("--fps") + 1]) if "--fps" in sys.argv else 6
    # where in his kneel loop the scene starts: it has played since he spawned, so every phase must hold
    phase = float(sys.argv[sys.argv.index("--phase") + 1]) if "--phase" in sys.argv else 0.0
    os.makedirs(out, exist_ok=True)
    spec, unit, keys, length, cards = load_scene(path)
    rise_s = rise * unit if rise is not None else None
    boxes, clips = kaplan_frames()
    env = env_boxes()
    cache = {}

    def him(t):
        if rise_s is None or t < rise_s:
            clip, ct = "kneel", (t + phase) % clips["kneel"]["length"]
        else:
            clip, ct = "rise", min(t - rise_s, clips["rise"]["length"] - 0.001)
        key = (clip, round(ct * 10) / 10)
        if key not in cache:
            cache[key] = boxes(*key)
        return cache[key]

    def frame(t):
        p = track_at(keys, t)
        if p is None:
            return None
        card = any(c0 <= t < c0 + cl for c0, cl in cards)
        img = draw(him(t) + env, p[0], p[1], p[2], card)
        ImageDraw.Draw(img).text((6, 4), f"{t / unit:5.2f} b  {t:5.2f} s  fov {p[2]:.2f}", fill=(200, 200, 200))
        return img

    stills = []
    times = sorted({k["t"] for k in keys if not k["eye"]} | {k["t"] - 0.01 for k in keys if k["t"] > 0})
    for t in times:
        im = frame(max(0.0, t))
        if im is not None:
            stills.append(im)
    cols = 3
    rows = (len(stills) + cols - 1) // cols
    sheet = Image.new("RGB", (W * cols, H * rows), (0, 0, 0))
    for i, im in enumerate(stills):
        sheet.paste(im, ((i % cols) * W, (i // cols) * H))
    sheet.save(os.path.join(out, "keys.png"))
    if "--stills" in sys.argv:
        print("wrote", len(stills), "stills")
        return
    frames = []
    t = 0.0
    while t < length:
        im = frame(t)
        if im is not None:
            frames.append(im)
        t += 1.0 / fps
    frames[0].save(os.path.join(out, "scene.gif"), save_all=True, append_images=frames[1:], duration=int(1000 / fps), loop=0)
    print("wrote", len(stills), "stills and", len(frames), "frames")


if __name__ == "__main__":
    main()
