"""Remove hidden and coincident faces within rigid groups, before the block UV cuts.

Sections are measured in blocks. A later shape wins a flush joint, so a deliberate
inlay can share a panel's plane. Never mask against another moving group.
"""
from collections import defaultdict

PLANES = (('west','east'), ('down','up'), ('north','south'))


def subtract(rect, mask):
    x, y, r, b = rect
    l, t, u, v = mask
    l, t, u, v = max(x,l), max(y,t), min(r,u), min(b,v)
    if l >= u or t >= v:
        yield rect
        return
    if x < l:
        yield x, y, l, b
    if r > u:
        yield u, y, r, b
    if y < t:
        yield l, y, u, t
    if b > v:
        yield l, v, u, b


def merge(rects):
    """Coalesce adjacent spans cut by different neighbours on a shared face."""
    for _ in range(2):
        spans = []
        for x, y, r, b in sorted(rects, key=lambda t: (t[1], t[3], t[0])):
            if spans and spans[-1][0] == y and spans[-1][2:] == (b, x):
                spans[-1] = (y, spans[-1][1], b, r)
            else:
                spans.append((y, x, b, r))
        rects = spans
    return rects


def skin(shape):
    # Retain the hidden-face cull. Long visible spans still need block-density UVs.
    shape.tile = True
    source = [tuple(round(n, 8) for n in box[:6]) + box[6:] for box in shape.boxes]
    planes = defaultdict(list)
    for axis, pair in enumerate(PLANES):
        a, b = (axis+1) % 3, (axis+2) % 3
        rects = [(box[a], box[b], box[a+3], box[b+3]) for box in source]
        for i, box in enumerate(source):
            assert box[7] is None and not box[8]
            for side, face in enumerate(pair):
                plane = box[axis+side*3]
                visible = [rects[i]]
                for j, mask in enumerate(source):
                    if i == j or not mask[axis] <= plane <= mask[axis+3]:
                        continue
                    if j < i and mask[axis+side*3] == plane:
                        continue
                    visible = [r for piece in visible for r in subtract(piece, rects[j])]
                    if not visible:
                        break
                planes[axis, side, plane, box[6]].extend(visible)
    faces = defaultdict(set)
    for (axis,side,plane,tex), rects in planes.items():
        a, b = (axis+1) % 3, (axis+2) % 3
        for x,y,r,bottom in merge(rects):
            coords = [plane] * 6
            coords[a], coords[b], coords[a+3], coords[b+3] = x, y, r, bottom
            # Bake just the visible quad, with its unused back inside the model bounds.
            coords[axis + 3*(1-side)] += (-1 if side else 1) / 1024
            faces[(*coords,tex)].add(PLANES[axis][side])
    shape.boxes.clear()
    for key, keep in faces.items():
        shape.box(*key, skip=[face for pair in PLANES for face in pair if face not in keep])


def mortise(shape, opening):
    """Subtract a rectangular travel channel, leaving the reveal visible."""
    hole = [v / 16 for v in opening]
    assert len(hole) == 6 and all(hole[i] < hole[i+3] for i in range(3))
    boxes, shape.boxes = shape.boxes, []
    for box in boxes:
        rest = list(box[:6])
        if any(rest[i] >= hole[i+3] or rest[i+3] <= hole[i] for i in range(3)):
            shape.boxes.append(box)
            continue
        for axis in range(3):
            for i in (axis, axis+3):
                if rest[axis] < hole[i] < rest[axis+3]:
                    piece = rest.copy()
                    piece[(i+3) % 6] = rest[i] = hole[i]
                    shape.box(*piece, box[6])
