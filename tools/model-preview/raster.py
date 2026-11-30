#!/usr/bin/env python3
"""Draw the quads ModelPreview.java wrote as a contact sheet of textured orthographic views.

    uv run --with pillow --with numpy python raster.py quads.txt sheet.png PREFIX=texture.png ... [--yaw 35] [--pitch 25] [--px 46]

Each label's texture is the one whose PREFIX the label starts with. --px is screen pixels per block."""
import argparse
import math, numpy as np
from PIL import Image, ImageDraw

def load(path):
  models, cur = {}, None
  for line in open(path):
    if line.startswith("#"):
        cur = line.split()[1]; models[cur] = []
    else:
        models[cur].append([float(v) for v in line.split()])
  return models

def render(t, verts, yaw=35, pitch=25, px=46, size=300):
    th, tw = t.shape[:2]
    v = np.array(verts); P = v[:, :3]
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    x = P[:, 0] * cy - P[:, 2] * sy; z = P[:, 0] * sy + P[:, 2] * cy
    y = P[:, 1] * cp - z * sp; d = P[:, 1] * sp + z * cp
    sx = size / 2 + x * px; syy = size * 0.78 - y * px
    img = np.zeros((size, size, 3)) + [216, 208, 192]; zb = np.full((size, size), 1e9)
    for q in range(0, len(v), 4):
        idx = [q, q + 1, q + 2, q + 3]
        a, b, c = P[q], P[q + 1], P[q + 2]
        n = np.cross(b - a, c - a); nl = np.linalg.norm(n)
        if nl == 0: continue
        n /= nl; shade = 0.65 + 0.35 * abs(n @ np.array([0.3, 0.8, -0.5]) / np.linalg.norm([0.3, 0.8, -0.5]))
        for tri in ([0, 1, 2], [0, 2, 3]):
            ii = [idx[k] for k in tri]
            X = sx[ii]; Y = syy[ii]; D = d[ii]; U = v[ii, 3] * tw; V = v[ii, 4] * th
            x0, x1 = int(max(0, X.min())), int(min(size - 1, X.max() + 1)); y0, y1 = int(max(0, Y.min())), int(min(size - 1, Y.max() + 1))
            if x1 < x0 or y1 < y0: continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
            den = (Y[1] - Y[2]) * (X[0] - X[2]) + (X[2] - X[1]) * (Y[0] - Y[2])
            if abs(den) < 1e-9: continue
            l0 = ((Y[1] - Y[2]) * (gx - X[2]) + (X[2] - X[1]) * (gy - Y[2])) / den
            l1 = ((Y[2] - Y[0]) * (gx - X[2]) + (X[0] - X[2]) * (gy - Y[2])) / den
            l2 = 1 - l0 - l1
            m = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
            if not m.any(): continue
            dd = l0 * D[0] + l1 * D[1] + l2 * D[2]
            uu = np.clip((l0 * U[0] + l1 * U[1] + l2 * U[2]).astype(int), 0, tw - 1)
            vv = np.clip((l0 * V[0] + l1 * V[1] + l2 * V[2]).astype(int), 0, th - 1)
            col = t[vv, uu]; m &= col[..., 3] > 0
            sub = zb[y0:y1 + 1, x0:x1 + 1]; m &= dd < sub
            sub[m] = dd[m]; img[y0:y1 + 1, x0:x1 + 1][m] = col[..., :3][m] * shade
    return Image.fromarray(img.astype(np.uint8))



def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("quads"); ap.add_argument("out"); ap.add_argument("textures", nargs="+")
    ap.add_argument("--yaw", type=float, default=35); ap.add_argument("--pitch", type=float, default=25)
    ap.add_argument("--px", type=float, default=46); ap.add_argument("--cols", type=int, default=4)
    a = ap.parse_args()
    tex = {k: np.asarray(Image.open(p).convert("RGBA")).astype(float) for k, p in (t.split("=", 1) for t in a.textures)}
    models = load(a.quads); size = 300
    sheet = Image.new("RGB", (a.cols * size, math.ceil(len(models) / a.cols) * (size + 18)), (60, 52, 44))
    dr = ImageDraw.Draw(sheet)
    for i, (k, verts) in enumerate(models.items()):
        t = next(v for p, v in tex.items() if k.startswith(p))
        X, Y = (i % a.cols) * size, (i // a.cols) * (size + 18)
        sheet.paste(render(t, verts, a.yaw, a.pitch, a.px, size), (X, Y + 18)); dr.text((X + 6, Y + 3), k, fill=(240, 230, 210))
    sheet.save(a.out); print("wrote", a.out)


if __name__ == "__main__":
    main()
