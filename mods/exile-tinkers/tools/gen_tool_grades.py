"""Tool grade and fit overlays: how well a tool was made shows on it (Ian, 2026-11-29).

Tinkers draws a texture over a tool for each modifier it has, looked up under the tool model's modifier roots as
<root><namespace>_<modifier>.png. Grade and fit are modifiers (forge/ForgedTools), so this script writes one overlay per
tool, per root (small and large), per look:

  quality_rough       pitted head, nicked edge, knife facets on the handle
  quality_fine        a clean, slightly bright edge
  quality_superior    a bright edge and a glint
  quality_masterwork  a polished edge, a glint streak across the head and a gold maker's mark
  fit_loose           a dark seam where the head meets the rest
  fit_askew           the seam, a shim, and a shadow on one side of the head (not seated flush)

Plain is the tool as Tinkers draws it. The overlays are our own pixels (white, black and gold at partial alpha, so they
read over any material's colours); Tinkers' part textures are read only for their shapes (which pixels are the head,
which the handle). Deterministic: the same jar gives the same files.

Run from the repo root:
  python3 mods/exile-tinkers/tools/gen_tool_grades.py mods/exile-tinkers/src/main/resources [path/to/tconstruct.jar]
"""
import glob
import io
import json
import os
import sys
import zipfile

from PIL import Image

OUT = sys.argv[1]
JAR = sys.argv[2] if len(sys.argv) > 2 else None
if JAR is None:
    found = glob.glob(os.path.expanduser(
        "~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-1809650/*/*/neotinkers-*.jar"))
    found = [f for f in found if "sources" not in f]
    if not found:
        sys.exit("no Neo Tinkers' jar in the Gradle cache: pass its path")
    JAR = sorted(found)[-1]

PREFIX = "exile_tinkers_"
WHITE, BLACK, GOLD = (255, 255, 255), (0, 0, 0), (255, 214, 92)


def h(x, y, salt):
    """A stable per-pixel hash in [0, 1)."""
    v = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65536.0


def tex_path(ref):
    ns, path = ref.split(":", 1)
    return f"assets/{ns}/textures/{path}.png"


def mask(z, ref):
    """The set of opaque pixels of a texture, and its size; None when the jar lacks it."""
    try:
        data = z.read(tex_path(ref))
    except KeyError:
        return None
    img = Image.open(io.BytesIO(data)).convert("RGBA")
    w, ht = img.size
    if ht > w:   # animated strip: first frame
        img = img.crop((0, 0, w, w))
    px = img.load()
    return {(x, y) for y in range(img.size[1]) for x in range(img.size[0]) if px[x, y][3] > 0}, img.size


def neighbours(p):
    x, y = p
    return [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]


class Shapes:
    """The head (index-0 parts), the handle (handle and grip textures) and everything else of one tool size."""

    def __init__(self, head, handle, rest, size):
        self.head, self.handle, self.rest, self.size = head, handle, rest, size
        self.all = head | handle | rest
        self.edge = {p for p in head if any(n not in self.all for n in neighbours(p))}
        others = handle | rest
        self.joint = {p for p in others if any(n in head for n in neighbours(p))}


def shapes(z, textures, parts, large):
    head, handle, rest = set(), set(), set()
    size = None
    index = {p["name"]: p.get("index", 0) for p in parts}
    for name, idx in index.items():
        key = ("large_" + name) if large else name
        if key not in textures:
            continue
        got = mask(z, textures[key])
        if got is None:
            continue
        pixels, size = got
        if idx == 0:
            head |= pixels
        elif "handle" in name or "grip" in name:
            handle |= pixels
        else:
            rest |= pixels
    if not head or size is None:
        return None
    return Shapes(head - handle - rest, handle, rest, size)


def paint(size, marks):
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    px = img.load()
    for (x, y), (rgb, a) in marks.items():
        if 0 <= x < size[0] and 0 <= y < size[1]:
            px[x, y] = (*rgb, a)
    return img


def rough(s):
    m = {}
    for (x, y) in s.head:
        if h(x, y, 1) < 0.25:
            m[(x, y)] = (BLACK, 120)
    for (x, y) in s.edge:
        if h(x, y, 2) < 0.4:
            m[(x, y)] = (BLACK, 185)
    for (x, y) in s.handle:
        if (x + y) % 3 == 0:
            m[(x, y)] = (BLACK, 80)
    return m


def edge_light(s, alpha):
    return {p: (WHITE, alpha) for p in s.edge}


def glint(s, alpha, width):
    """A diagonal streak across the head, from its upper-left towards its lower-right."""
    if not s.head:
        return {}
    cx = sum(x for x, _ in s.head) / len(s.head)
    cy = sum(y for _, y in s.head) / len(s.head)
    c = round(cx + cy)
    return {(x, y): (WHITE, alpha) for (x, y) in s.head if abs((x + y) - c) < width}


def fine(s):
    return edge_light(s, 70)


def superior(s):
    m = edge_light(s, 105)
    m.update(glint(s, 120, 1))
    return m


def masterwork(s):
    m = edge_light(s, 140)
    m.update(glint(s, 150, 2))
    if s.joint:
        jx = sum(x for x, _ in s.joint) / len(s.joint)
        jy = sum(y for _, y in s.joint) / len(s.joint)
        mark = min(s.head, key=lambda p: (p[0] - jx) ** 2 + (p[1] - jy) ** 2)
        m[mark] = (GOLD, 220)
    return m


def loose(s):
    return {p: (BLACK, 150) for p in s.joint}


def askew(s):
    m = loose(s)
    # a shadow below and right of the head, where it stands proud of the handle
    for (x, y) in s.head:
        q = (x + 1, y + 1)
        if q not in s.all:
            m[q] = (BLACK, 90)
    if s.joint:
        shim = max(s.joint, key=lambda p: (p[0] - p[1], p))
        m[shim] = ((214, 178, 120), 230)
    return m


LOOKS = {
    "quality_rough": rough,
    "quality_fine": fine,
    "quality_superior": superior,
    "quality_masterwork": masterwork,
    "fit_loose": loose,
    "fit_askew": askew,
}


def roots_of(model):
    roots = model.get("modifier_roots", [])
    if isinstance(roots, dict):
        return roots.get("small", []), roots.get("large", [])
    return roots, []


def main():
    written = 0
    tools = 0
    with zipfile.ZipFile(JAR) as z:
        models = sorted(n for n in z.namelist()
                        if n.startswith("assets/tconstruct/models/item/") and n.count("/") == 4 and n.endswith(".json"))
        for name in models:
            model = json.loads(z.read(name))
            if model.get("loader") != "tconstruct:tool" or "parts" not in model:
                continue
            small, large = roots_of(model)
            done_any = False
            for roots, is_large in ((small, False), (large, True)):
                s = shapes(z, model.get("textures", {}), model["parts"], is_large)
                if s is None:
                    continue
                for root in roots:
                    ns, path = root.split(":", 1)
                    for look, draw in LOOKS.items():
                        out = os.path.join(OUT, f"assets/{ns}/textures/{path}{PREFIX}{look}.png")
                        os.makedirs(os.path.dirname(out), exist_ok=True)
                        paint(s.size, draw(s)).save(out)
                        written += 1
                    done_any = True
            tools += done_any
    print(f"{tools} tools, {written} overlays from {os.path.basename(JAR)}")


main()
