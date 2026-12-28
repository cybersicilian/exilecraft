"""Audit the workshop's actual parts, including swept bearings and recovery endpoints."""
import json
import math
from hashlib import sha256

import hand_models as h
from workshop_mesh import skin


def radius(box, axis, pin):
    edges = [(box[j]-pin[j], box[j+3]-pin[j]) for j in range(3) if j != axis]
    return (math.hypot(*(max(lo, -hi, 0) for lo,hi in edges)),
            math.hypot(*(max(-lo, hi) for lo,hi in edges)))


def sweep(box, axis, travel, pin):
    if travel is None:
        return (box[axis], *radius(box,axis,pin)[:1], box[axis+3], radius(box,axis,pin)[1])
    edge = list(box[:6])
    edge[axis] += min(travel)
    edge[axis+3] += max(travel)
    return edge


def clashes(moving, body, axis, travel, pin):
    # Radial intervals cover every angle, including between sampled ticks.
    for i,b in enumerate(moving):
        swept = sweep(b,axis,travel,pin)
        for j,fixed in enumerate(body):
            other = sweep(fixed,axis,None if travel is None else [0],pin)
            n = len(other)//2
            depth = min(min(swept[k+n], other[k+n])-max(swept[k], other[k]) for k in range(n))
            if depth > .05:
                yield i,j,round(depth, 2)


def pixels(shape):
    return [tuple(16*v for v in b[:6]) for b in shape.boxes]


def check():
    definitions = h.fm.CORE/'data/exile_core/exile'
    works = json.loads((definitions/'fittings/works.json').read_text())
    # A buried face contributes no area. A partial inlay owns its shared plane exactly once.
    shape = h.fm.Shape()
    shape.box(0,0,0,1,1,1,'a')
    shape.box(.25,.25,.25,.75,.75,1,'b')
    skin(shape)
    areas = {'a':0, 'b':0}
    for box in shape.boxes:
        lengths = sorted(box[i+3] - box[i] for i in range(3))
        areas[box[6]] += lengths[1]*lengths[2]
    assert areas == {'a':5.75, 'b':.25}, areas
    distinct = [set() for _ in range(4)]
    count = 0
    for path in sorted(h.DRAWINGS.glob('*.json')) + sorted(h.works.DRAWINGS.glob('*.json')):
        industrial = path.parent == h.works.DRAWINGS
        family = path.stem.removesuffix('_works') if industrial else path.stem
        data = json.loads((definitions/'multiblocks'/(family+'.json')).read_text())
        if industrial:
            data, spec = h.works.compile_works(path, data)
        else:
            spec = json.loads(path.read_text())
        p = h.fm.Pattern(path.stem, data)
        look = h.geometry(p, spec, {k:k for k in 'BFGTJPCAEL'}, h.fm.era_of(p.data['upgrades']['act']))
        _,axis,motion,step,*pin = spec['drive']
        track = works['exile_core:'+family]['stroke']
        travel = [t*step/100 for t in track] if motion == 'slide' else None
        groups = [('main', look.sig[1], axis, travel)]
        for name, part, opt in look.dress:
            if 'slide' in opt:
                assert opt['slide'] in ('$pulse', '$stroke', '$turn')
                turn = opt['slide'] == '$turn'
                if turn:
                    assert travel is None and axis == opt['axis']
                groups.append((name, part, opt['axis'], None if turn else [0, opt['step']]))
            else:
                assert opt.get('lit') and opt['when'] == ['until:stroke_ready']
        assert len(groups) >= 2 and len(groups) <= len(look.dress)
        for i, (label, shape, k, span) in enumerate(groups):
            assert span is None or max(span) != min(span)
            hits = list(clashes(pixels(shape), pixels(look.body), 'xyz'.index(k), span, pin))
            assert not hits, (path.stem, label, hits[:2])
            for label2, other, axis2, step2 in groups[i+1:]:
                swept = [sweep(box, 'xyz'.index(axis2), step2, pin) if step2 is not None else box for box in pixels(other)]
                hits = list(clashes(pixels(shape), swept, 'xyz'.index(k), span, pin))
                assert not hits, (path.stem, label, label2, hits[:1])
        values = [pixels(look.body), pixels(look.sig[1]), spec['finish']]
        if not industrial:  # Variants reuse the family stroke profile.
            values.append(track)
        for seen, value in zip(distinct[:len(values)], values, strict=True):
            key = sha256(json.dumps(value).encode()).digest()
            assert key not in seen, (path, 'duplicate body, mechanism, timing or finish')
            seen.add(key)
        count += 1
    assert count
    print(f'{count} distinct bodies, mechanisms, finishes and {len(distinct[3])} family timing tracks')


if __name__ == '__main__':
    check()
