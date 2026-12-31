"""Inventory icons rendered to PNG at build time, so a wiki page is plain HTML with <img> tags.

The same five sprite kinds the old canvas code drew in the browser, with the same geometry:

    {"i": tex}            a flat item (first frame, optional integer RGB "tint")
    {"l": [tex, ...]}     a layered item with optional per-layer RGB "tints"
    {"b": [top, side, right]}  an isometric cube from three textures
    {"q": key}            a 3D model: textured quads from models.py, drawn back to front
    {"f": tex} / {"e": tex}    the front of a skin's head (64x64 humanoid and creeper layouts)

Pure Python (zlib only): a PNG reader for every colour type and bit depth Minecraft textures use, an RGBA writer,
and an affine rasterizer with nearest-texel sampling. No Minecraft or wiki types: callers pass texture bytes.
"""
from __future__ import annotations

import hashlib
import json
import struct
import zlib

Image = tuple[int, int, bytearray]  # width, height, RGBA rows

_SIG = b"\x89PNG\r\n\x1a\n"


def _paeth(a: int, b: int, c: int) -> int:
    p = a + b - c
    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
    return a if pa <= pb and pa <= pc else b if pb <= pc else c


def decode(data: bytes) -> Image | None:
    """PNG bytes to (w, h, RGBA). None for anything else (JPEG art is not an icon source)."""
    if not data.startswith(_SIG):
        return None
    pos, idat, plte, trns = 8, bytearray(), b"", b""
    w = h = depth = ctype = interlace = 0
    while pos < len(data):
        n, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + n]
        pos += 12 + n
        if kind == b"IHDR":
            w, h, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
        elif kind == b"PLTE":
            plte = body
        elif kind == b"tRNS":
            trns = body
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break
    if not w or not h or interlace not in (0, 1):
        return None
    chans = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    bpp = max(1, chans * depth // 8)
    raw = zlib.decompress(bytes(idat))
    if not interlace:
        return w, h, _pixels(w, h, depth, ctype, chans, bpp, raw, plte, trns)
    # Adam7 filters restart on each pass, even on a one-pixel-wide texture.
    out, pos = bytearray(w * h * 4), 0
    for x, y, dx, dy in ((0, 0, 8, 8), (4, 0, 8, 8), (0, 4, 4, 8), (2, 0, 4, 4),
                         (0, 2, 2, 4), (1, 0, 2, 2), (0, 1, 1, 2)):
        cols, rows = len(range(x, w, dx)), len(range(y, h, dy))
        if not cols or not rows:
            continue
        end = pos + rows * (1 + (cols * chans * depth + 7) // 8)
        pixels = _pixels(cols, rows, depth, ctype, chans, bpp, raw[pos:end], plte, trns)
        for row in range(rows):
            for col in range(cols):
                src = (row * cols + col) * 4
                dst = ((y + row * dy) * w + x + col * dx) * 4
                out[dst:dst + 4] = pixels[src:src + 4]
        pos = end
    return (w, h, out) if pos == len(raw) else None


def _pixels(w, h, depth, ctype, chans, bpp, raw, plte, trns) -> bytearray:
    stride = (w * chans * depth + 7) // 8
    rows, prev = [], bytearray(stride)
    for y in range(h):
        f, line = raw[y * (stride + 1)], bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + prev[x]) & 255
            elif f == 3:
                line[x] = (line[x] + ((a + prev[x]) >> 1)) & 255
            elif f == 4:
                line[x] = (line[x] + _paeth(a, prev[x], prev[x - bpp] if x >= bpp else 0)) & 255
        rows.append(line)
        prev = line
    out = bytearray(w * h * 4)
    maxv = (1 << depth) - 1
    for y, line in enumerate(rows):
        for x in range(w):
            if depth < 8:
                bit = x * depth
                v = (line[bit >> 3] >> (8 - depth - (bit & 7))) & maxv
                samples = [v]
            else:
                step = depth // 8
                o = x * chans * step
                samples = [line[o + i * step] for i in range(chans)]
            if ctype == 3:
                i = samples[0]
                r, g, b = plte[i * 3:i * 3 + 3] if i * 3 + 3 <= len(plte) else (0, 0, 0)
                al = trns[i] if i < len(trns) else 255
            elif ctype in (0, 4):
                v = samples[0] * 255 // maxv if depth < 8 else samples[0]
                r = g = b = v
                al = samples[1] if ctype == 4 else (0 if trns and depth <= 8 and v == trns[1] else 255)
            else:
                r, g, b = samples[0], samples[1], samples[2]
                al = samples[3] if ctype == 6 else 255
            o = (y * w + x) * 4
            out[o:o + 4] = bytes((r, g, b, al))
    return out


def encode(img: Image) -> bytes:
    """(w, h, RGBA) to an RGBA PNG."""
    w, h, px = img
    raw = b"".join(b"\x00" + bytes(px[y * w * 4:(y + 1) * w * 4]) for y in range(h))

    def chunk(kind: bytes, body: bytes) -> bytes:
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)
    return _SIG + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")


def _first_frame(img: Image) -> Image:
    w, h, px = img
    return img if h <= w else (w, w, px[:w * w * 4])


def _blank(size: int) -> Image:
    return size, size, bytearray(size * size * 4)


def _over(dst: bytearray, o: int, r: int, g: int, b: int, a: int) -> None:
    """Source-over one straight-alpha pixel."""
    if a == 255:
        dst[o:o + 4] = bytes((r, g, b, 255))
        return
    sw, dw = a * 255, dst[o + 3] * (255 - a)  # both weights in 255² units, so the colour never rounds past 255
    tot = sw + dw
    if not tot:
        return
    for i, c in enumerate((r, g, b)):
        dst[o + i] = (c * sw + dst[o + i] * dw) // tot
    dst[o + 3] = tot // 255


def _quad(dst: Image, tex: Image, src: tuple[float, float, float, float], a: tuple[float, float], u: tuple[float, float],
          v: tuple[float, float], pad: float, shade: float, atop: bool, depths=(), buffer=None) -> None:
    """Draw texture rectangle src = (sx, sy, sw, sh) onto the parallelogram a + s*u + t*v, s and t in [-pad, 1 + pad].
    shade darkens what was drawn: atop (the model renderer) darkens only covered pixels, otherwise (the cube's
    fillRect) it lays translucent black over the whole face."""
    size, _, px = dst
    tw, th, tp = tex
    sx, sy, sw, sh = src
    det = u[0] * v[1] - u[1] * v[0]
    if abs(det) < 1e-9:
        return
    corners = [(a[0] + s * u[0] + t * v[0], a[1] + s * u[1] + t * v[1]) for s in (-pad, 1 + pad) for t in (-pad, 1 + pad)]
    x0, x1 = max(0, int(min(c[0] for c in corners))), min(size - 1, int(max(c[0] for c in corners)) + 1)
    y0, y1 = max(0, int(min(c[1] for c in corners))), min(size - 1, int(max(c[1] for c in corners)) + 1)
    iu, iv = (v[1] / det, -v[0] / det), (-u[1] / det, u[0] / det)
    lo, hi, span = -pad, 1 + pad, 1 + 2 * pad
    sxi, syi = int(sx), int(sy)
    sxm, sym = min(tw - 1, int(sx + sw - 1e-6)), min(th - 1, int(sy + sh - 1e-6))
    dark = 255 - int(shade * 255 + .5)
    ds, dt = iu[0], iv[0]  # s and t are linear along a row: step them instead of solving per pixel
    ku, kv = sw / span, sh / span
    for y in range(y0, y1 + 1):
        py = y + .5 - a[1]
        # the span of x where both s and t lie in [lo, hi]
        xa, xb = float(x0), float(x1)
        for d, c in ((ds, py * iu[1] - a[0] * ds + .5 * ds), (dt, py * iv[1] - a[0] * dt + .5 * dt)):
            if abs(d) < 1e-12:
                if not lo <= c <= hi:
                    xa, xb = 1.0, 0.0
                continue
            e0, e1 = (lo - c) / d, (hi - c) / d
            xa, xb = max(xa, min(e0, e1)), min(xb, max(e0, e1))
        if xa > xb:
            continue
        xs, xe = max(x0, int(xa) if xa == int(xa) else int(xa) + 1), min(x1, int(xb))
        for x in range(xs, xe + 1):
            pxx = x + .5 - a[0]
            s = pxx * ds + py * iu[1]
            t = pxx * dt + py * iv[1]
            o = (y * size + x) * 4
            tx = int(sx + (s + pad) * ku)
            ty = int(sy + (t + pad) * kv)
            tx = sxi if tx < sxi else sxm if tx > sxm else tx
            ty = syi if ty < syi else sym if ty > sym else ty
            q = (ty * tw + tx) * 4
            al = tp[q + 3]
            if buffer is not None and depths:
                if not al:
                    continue
                za, zb, zc = depths
                near = za + s * (zb - za) + t * (zc - za)
                if near < buffer[o // 4]:
                    continue
                buffer[o // 4] = near
            if al == 255:
                px[o] = tp[q]
                px[o + 1] = tp[q + 1]
                px[o + 2] = tp[q + 2]
                px[o + 3] = 255
            elif al:
                _over(px, o, tp[q], tp[q + 1], tp[q + 2], al)
            if shade:
                if atop:
                    if px[o + 3]:
                        for i in range(3):
                            px[o + i] = px[o + i] * dark // 255
                else:
                    _over(px, o, 0, 0, 0, int(shade * 255 + .5))


def _scaled(dst: Image, src: Image, sx: int, sy: int, sw: int, sh: int) -> None:
    """Nearest-neighbour blit of a source rectangle over the whole destination."""
    dw, dh, dp = dst
    w, _, sp = src
    for y in range(dh):
        ty = sy + y * sh // dh
        for x in range(dw):
            q = (ty * w + sx + x * sw // dw) * 4
            if sp[q + 3]:
                _over(dp, (y * dw + x) * 4, sp[q], sp[q + 1], sp[q + 2], sp[q + 3])


def cube(top: Image, side: Image, right: Image) -> Image:
    out, s = _blank(64), 64
    for img, a, u, v, shade in ((top, (0, s / 4), (s / 2, -s / 4), (s / 2, s / 4), 0),
                                (side, (0, s / 4), (s / 2, s / 4), (0, s / 2), .18),
                                (right, (s / 2, s / 2), (s / 2, -s / 4), (0, s / 2), .36)):
        w = img[0]
        _quad(out, img, (0, 0, w, w), a, u, v, 0, shade, False)
    return out


def uses_atlas(spec: dict) -> bool:
    """Geometry UVs use the whole skin. Block UVs use one animation frame."""
    return spec.get("q", "").startswith("geo:")


def model(quads: list, tex: dict[str, Image], *, atlas=False) -> Image | None:
    """quads: [texture, u0, v0, u1, v1, ax, ay, bx, by, cx, cy, shade] in 64-unit space, drawn at 128."""
    out, k = _blank(128), 2
    drawn = False
    buffer = [float("-inf")] * (out[0] * out[1]) if quads and len(quads[0]) == 15 else None
    for t, u0, v0, u1, v1, ax, ay, bx, by, cx, cy, shade, *depths in quads:
        img = tex.get(t)
        if not img:
            continue
        w, h = img[:2] if atlas else (img[0], min(img[:2]))
        src = (u0 * w, v0 * h, max((u1 - u0) * w, .01), max((v1 - v0) * h, .01))
        # a negative extent mirrors the face: start from the far edge
        sx, sy, sw, sh = src
        _quad(out, img, (min(sx, sx + sw), min(sy, sy + sh), abs(sw), abs(sh)), (ax * k, ay * k),
              ((bx - ax) * k, (by - ay) * k), ((cx - ax) * k, (cy - ay) * k), .02, shade, True, depths, buffer)
        drawn = True
    return out if drawn else None


def face(skin: Image, size: int | None = None) -> Image:
    w = skin[0]
    u = w // 64 or 1
    out = _blank(size or 8 * u)
    _scaled(out, skin, 8 * u, 8 * u, 8 * u, 8 * u)
    if skin[1] == skin[0]:  # hat layer on 64x64 skins
        _scaled(out, skin, 40 * u, 8 * u, 8 * u, 8 * u)
    return out


def layered(layers: list[Image], *, atlas=False) -> Image:
    w, h = layers[0][:2]
    out = (w, h, bytearray(w * h * 4)) if atlas else _blank(w)
    for img in layers:
        _scaled(out, img, 0, 0, img[0], img[1] if atlas else min(img[:2]))
    return out


PORTRAIT = "portrait:"  # texture-key prefix for tools/wiki/portraits pictures


def tint(img: Image, rgb: int | None) -> Image:
    """Multiply only the selected layer. Cached pixels and the alpha channel stay intact."""
    if rgb is None:
        return img
    w, h, original = img
    pixels = original.copy()
    for channel, shift in enumerate((16, 8, 0)):
        factor = (rgb >> shift) & 255
        pixels[channel::4] = bytes((v * factor + 127) // 255 for v in pixels[channel::4])
    return w, h, pixels


def render(spec: dict, textures: dict[str, bytes], quads: dict[str, list], cache: dict[str, Image | None] | None = None) -> bytes | None:
    """One sprite spec to PNG bytes, or None when its textures are missing. Pass one cache dict across calls to
    decode each texture once (decoded images are never modified)."""
    cache = {} if cache is None else cache

    def img(name: str | None) -> Image | None:
        if not name:
            return None
        if name not in cache:
            raw = textures.get(name)
            cache[name] = decode(raw) if raw else None
        return cache[name]
    if "p" in spec:  # a finished picture (tools/wiki/portraits): served as it is, the page scales it
        return textures.get(PORTRAIT + spec["p"])
    if "i" in spec:
        im = img(spec["i"])
        if not im:
            return None
        return encode(tint(_first_frame(im), spec.get("tint")))
    if "b" in spec:
        t, s, r = (img(x) for x in (list(spec["b"]) + [None, None])[:3])
        if not t and not s:
            return None
        t, s = t or s, s or t
        return encode(cube(_first_frame(t), _first_frame(s), _first_frame(r or s)))
    if "l" in spec:
        colors = spec.get("tints", ())
        ims = [tint(_first_frame(i), colors[n] if n < len(colors) else None)
               for n, i in enumerate(map(img, spec["l"])) if i]
        return encode(layered(ims)) if ims else None
    if "q" in spec:
        qs = quads.get(spec["q"]) or []
        out = model(qs, {t: i for t in {q[0] for q in qs} if (i := img(t))}, atlas=uses_atlas(spec))
        return encode(out) if out else None
    if "f" in spec:
        im = img(spec["f"])
        return encode(face(im)) if im and im[0] >= 64 else None
    if "e" in spec:
        im = img(spec["e"])
        if not im:
            return None
        w, h = im[0], im[1]
        if not (w >= 64 and (h == w or h * 2 == w)):
            return encode(_first_frame(im))
        return encode(face(im, 64))
    return None


def key(spec: dict) -> str:
    """A stable file name for a sprite spec: the same spec on any page is one file."""
    return hashlib.sha1(json.dumps(spec, sort_keys=True).encode()).hexdigest()[:16]
