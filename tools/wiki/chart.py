"""The Chemist's Chart as a static star chart (design doc, Chemistry and alchemy): the fallen star at the centre, acts as
rings going outward, families as sectors. build.py's element_table() gives the elements (elements.py, makeup.py).

The SVG is drawn here; each element's card is a <template> beside it, and web/wiki.js swaps the card in on hover or
focus and dims later acts from the act chips. Makeup chips (an item's elements) link to the element's page or here.
"""
from __future__ import annotations

import math
from typing import Callable

from views import esc

FAMS = [("life", "Life"), ("earth", "Earth and salts"), ("metal", "Working metals"), ("precious", "Precious and heavy"), ("starfall", "Starfall")]
TILE, CORE, RING_GAP, LABEL_GAP = 34, 54, 6, 0.3  # px, px, px, radians kept clear at the top for the act labels

Href = Callable[[str], str]


def _act(e: dict) -> int:
    a = e.get("a")
    return a if isinstance(a, int) else 99


def layout(els: list[dict]) -> dict:
    """Rings and sectors, laid out from the inside: each sector of a ring fills rows outward until its elements fit."""
    acts = sorted({_act(e) for e in els})
    fams = [(f, lab) for f, lab in FAMS if any(e.get("fam") == f for e in els)]
    weight = [max(3, max(sum(1 for e in els if e.get("fam") == f and _act(e) == a) for a in acts)) for f, _ in fams]
    total, span = sum(weight), 2 * math.pi - LABEL_GAP
    a0 = -math.pi / 2 + LABEL_GAP / 2
    sectors = []
    for (f, lab), w in zip(fams, weight):
        sectors.append({"f": f, "label": lab, "from": a0, "to": a0 + span * w / total})
        a0 = sectors[-1]["to"]
    placed, rings, r = [], [], CORE
    for act in acts:
        rows = 1
        for s in sectors:
            group = sorted(((e, i) for i, e in enumerate(els) if e.get("fam") == s["f"] and _act(e) == act), key=lambda x: x[0].get("z") or 999)
            k = row = 0
            while k < len(group):
                rr = r + (row + .5) * TILE
                cap = max(1, int(((s["to"] - s["from"]) * rr - 6) // TILE))
                take = group[k:k + cap]
                step = (s["to"] - s["from"]) / len(take)
                for j, (e, i) in enumerate(take):
                    t = s["from"] + step * (j + .5)
                    placed.append((e, i, rr * math.cos(t), rr * math.sin(t)))
                k += len(take)
                row += 1
            rows = max(rows, row)
        rings.append((act, r, r + rows * TILE))
        r += rows * TILE + RING_GAP
    return {"sectors": sectors, "rings": rings, "placed": placed, "R": r + 26}


def card(e: dict, href: Href) -> str:
    kind = "Starfall element" if e.get("fan") else " ".join(x for x in (e.get("st"), e.get("mt")) if x)
    row = lambda k, v: f"<tr><th>{k}</th><td>{v}</td></tr>" if v else ""
    ex = ", ".join(f"<a href='{href(s)}'>{esc(t)}</a>" for s, t in e.get("ex") or [])
    n = e.get("in") or 0
    in_items = f"{n} item{'' if n == 1 else 's'}{', such as ' + ex if ex else ''}" if n else ""
    when = "" if e.get("a") is None else (f" · in items from Act {e['a']}; no ledger row isolates it yet" if e.get("iso") is False
                                         else f" · isolated from Act {e['a']}")
    return (f"<div class='pc-sym' style='--el:#{esc(e.get('col'))}'><small>{'✦' if e.get('fan') else e.get('z', '')}</small><b>{esc(e['y'])}</b></div>"
            f"<div><h3>{esc(e['n'])}</h3><p class='sub'>{esc(kind)}{when}</p>"
            f"<table>{row('Where from', esc(e.get('src') or ''))}{row('What it does', esc(e.get('job') or ''))}"
            f"{row('Makes', esc(e.get('makes') or ''))}{row('In', in_items)}</table>"
            + (f"<a href='{href(e['s'])}'>Open its page →</a>" if e.get("s") else "<p class='sub'>No page of its own.</p>") + "</div>")


def chart(els: list[dict], href: Href) -> str:
    if not els:
        return "<p>No element data in this build: ChemLib's jar was not read.</p>"
    L = layout(els)
    R, f1 = L["R"], (lambda n: f"{n:.1f}")
    pt = lambda r, a: f"{f1(r * math.cos(a))} {f1(r * math.sin(a))}"
    arc = lambda r, a, b: f"M{pt(r, a)}A{f1(r)} {f1(r)} 0 {1 if b - a > math.pi else 0} 1 {pt(r, b)}"
    back = lambda r, a, b: f"M{pt(r, a)}A{f1(r)} {f1(r)} 0 {1 if a - b > math.pi else 0} 0 {pt(r, b)}"
    sec = L["sectors"]
    svg = []
    for act, r0, r1 in L["rings"]:
        svg.append(f"<path class='st-ring' d='{arc(r1 + RING_GAP / 2, sec[0]['from'], sec[-1]['to'])}'/>"
                   f"<text class='st-act' x='0' y='{f1(-(r0 + r1) / 2)}' data-a='{act}'>{'?' if act == 99 else act}</text>")
    for s in sec:
        svg.append(f"<line class='st-spoke' x1='{f1(CORE * math.cos(s['from']))}' y1='{f1(CORE * math.sin(s['from']))}' "
                   f"x2='{f1((R - 24) * math.cos(s['from']))}' y2='{f1((R - 24) * math.sin(s['from']))}'/>")
    for k, s in enumerate(sec):
        r, low = R - 12, math.sin((s["from"] + s["to"]) / 2) > .2  # lower half: run the arc backwards so the words read upright
        d = back(r + 8, s["to"], s["from"]) if low else arc(r, s["from"], s["to"])
        svg.append(f"<path id='st-fl{k}' d='{d}' fill='none'/><text class='st-fam'><textPath href='#st-fl{k}' startOffset='50%'>{esc(s['label'])}</textPath></text>")
    star = "".join(f"{'L' if k else 'M'}{pt(12 if k % 2 else 30, -math.pi / 2 + k * math.pi / 5)}" for k in range(10))
    svg.append(f"<g class='st-core'><circle r='{CORE - 10}'/><path d='{star}Z'/><text y='{CORE - 16}'>the fallen star</text></g>")
    for e, i, x, y in L["placed"]:
        cls = "st-el" + (" fan" if e.get("fan") else "") + (" noiso" if e.get("iso") is False else "")
        a = "" if e.get("a") is None else e["a"]
        g = (f"<g class='{cls}' data-i='{i}' data-a='{a}' style='--el:#{esc(e.get('col'))}' tabindex='0' transform='translate({f1(x)} {f1(y)})'>"
             f"<circle r='{TILE // 2 - 2}'/><text class='sy' y='4'>{esc(e['y'])}</text><text class='z' y='-8'>{'✦' if e.get('fan') else e.get('z', '')}</text>"
             f"<title>{esc(e['n'])}</title></g>")
        svg.append(f"<a href='{href(e['s'])}'>{g}</a>" if e.get("s") else g)
    acts = [a for a, _, _ in L["rings"] if a != 99]
    real = sum(1 for e in els if not e.get("fan"))
    chips = ("<div class='filters' id='ptf'><button class='chip on' data-a=''>Everything</button>"
             + "".join(f"<button class='chip' data-a='{a}'>By Act {a}</button>" for a in acts) + "</div>") if len(acts) > 1 else ""
    first = next((e for e in els if e.get("fan")), els[0])
    cards = "".join(f"<template id='el-{i}'>{card(e, href)}</template>" for i, e in enumerate(els))
    return (f"<p>Every item in the pack is made of the elements on this chart: the {real} real ones its world uses and the "
            f"{len(els) - real} that only the Starfall brought. Rings are acts, going outward from the fallen star: the act you can first "
            "isolate an element in. Sectors are families. Point at an element for its card and what it is in; click it for its page. "
            "A dashed ring means no ledger row isolates it yet.</p>" + chips
            + f"<div class='starchart'><svg class='stchart' viewBox='{-R} {-R} {2 * R} {2 * R}' role='img' aria-label=\"The Chemist's Chart\">"
            + "".join(svg) + f"</svg><div class='ptcard' id='ptcard'>{card(first, href)}</div></div>{cards}")


def makeup_chips(mk: str, els: list[dict], chart_slug: str | None, href: Href) -> str:
    """An item's elements, main element first, each linking to its page (or to the chart)."""
    by = {e["y"]: e for e in els}
    out = []
    for y in str(mk).split():
        e = by.get(y)
        target = (e or {}).get("s") or chart_slug
        at = (f"class='mk-el{' fan' if e and e.get('fan') else ''}' style='--el:#{esc(e.get('col') if e else '888888')}' "
              f"title='{esc(e['n'] if e else y)}'")
        out.append(f"<a href='{href(target)}' {at}><b>{esc(y)}</b></a>" if target else f"<span {at}><b>{esc(y)}</b></span>")
    return f"<span class='mk'>{''.join(out)}</span>"
