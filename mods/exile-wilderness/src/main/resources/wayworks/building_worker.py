"""Exilecraft's live building helper: one commissioned building per request line, as a length-prefixed gzip NBT.

A request is `trade style width depth seed [role=block,...]`: a Wayworks trade (town_net.TRADES), a tradition
(traditions with a dress in model/town_dress.json), the most ground it may take, a signed long, and the blocks to dress
it in instead of the tradition's own (roles as in town_dress.json: wall, frame, floor, pitch, ridge, edge, door, ...).
The pack draws the outline from its Command Post and chooses the trade from the town's workers and the blocks from its
stores (exilecraft docs/commissions.md); Wayworks plans and furnishes the building. The plan is a plain rectangle, so
the building keeps inside the outline but for its eaves. A bad request answers a zero length and the helper goes on.

The pack ships this file and runs it with the Wayworks checkout as its working directory, beside town_worker and
site_worker, which live there.
"""
from pathlib import Path
from random import Random
import os
import sys
import traceback

sys.path.insert(0, os.getcwd())
from floor_plan import boxed
from site_kit import Canvas
from site_net import STYLES
from site_yard import Frame
from town_build import FAMILIES, stem
from town_home import TownKit
from town_net import DEPTHS, HOMES, ROOFS, SHAPES, TRADES, WIDTHS, load
from rooms import encode
from town_raise import Raised

SMALLEST = 9


class Commissioned(Raised):
    def template(self):
        """As Raised's, without its course of dirt: the town's builders level the ground themselves, and every block
        here is one their stores pay for. The floor is the template's bottom layer, as in the pack's own stamps."""
        low = [min(p[i] for p in self.f.c.cells) for i in range(3)]
        cells = {(x-low[0], y-low[1], z-low[2]): s for (x, y, z), s in self.f.c.cells.items()}
        return encode([max(p[i] for p in cells)+1 for i in range(3)], cells)


def building(net, trade, style, width, depth, seed, dress):
    if trade not in TRADES or style not in FAMILIES:
        raise ValueError(f'unknown building {trade} {style}')
    if width < SMALLEST or depth < SMALLEST:
        raise ValueError(f'an outline of {width} by {depth} is under {SMALLEST} a side')
    rng = Random(f'commission:{style}:{trade}:{width}:{depth}:{seed}')
    s = net.score('form', {trade: 1, **STYLES[style], **{'n_'+o: rng.random() for o in WIDTHS+DEPTHS+ROOFS+SHAPES}})
    widths = [int(o[1:]) for o in WIDTHS if SMALLEST <= int(o[1:]) <= width]
    depths = [int(o[1:]) for o in DEPTHS if SMALLEST <= int(o[1:]) <= depth]
    form = {o: s[o] > 0 for o in SHAPES}
    form.update(w=max(widths), d=max(depths), roof=max(ROOFS, key=s.get), wing=None, wing_wide=False, rambling=False)
    family = {**FAMILIES[style], **dress}
    plan = boxed(net, rng, trade, form, 2 if trade in HOMES else 0)
    kit = TownKit(net, style, rng, family, family['wall'], (stem(family['pitch']), stem(family['ridge'])))
    home = Commissioned(net, kit, rng, trade, Frame(Canvas(), (0, 0), (0, -1)), form, plan)
    home.build()
    return home.template()


def parse(line):
    trade, style, width, depth, seed, *rest = line.split()
    dress = dict(pair.split('=', 1) for pair in rest[0].split(',') if '=' in pair) if rest else {}
    return trade, style, int(width), int(depth), int(seed), dress


def main():
    output, sys.stdout = sys.stdout.buffer, sys.stderr
    net = load()
    for line in sys.stdin:
        try:
            raw = building(net, *parse(line))
        except Exception:
            traceback.print_exc()
            raw = b''
        output.write(len(raw).to_bytes(4))
        output.write(raw)
        output.flush()


if __name__ == '__main__':
    main()
