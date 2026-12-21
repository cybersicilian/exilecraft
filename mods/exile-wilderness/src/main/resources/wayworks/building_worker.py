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
AIR = ('minecraft:air', {})
# What the pack's room rules ask of a trade's work room, beyond what Wayworks furnishes (exilecraft Commons
# RoomTypeNeeds; the pack's own blocks where the vanilla one is cut): a building lacking one gets it against a wall
# of its largest room. A block the running game lacks is left out when the template is placed.
FITTINGS = {
    'farmhouse': ['minecraft:composter', 'minecraft:hay_block'],
    'bakehouse': ['exile_core:roasting_hearth'],
    'shrine': ['exile_core:shrine_altar'],
    'inn': ['brewery:bar_counter'],
    'storehouse': ['exile_core:oak_barrel'] * 3,
}
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))


def joined(room):
    """Whether a set of floor cells is one piece to walk."""
    if not room:
        return True
    seen, todo = set(), [next(iter(room))]
    while todo:
        c = todo.pop()
        if c in seen or c not in room:
            continue
        seen.add(c)
        todo.extend((c[0]+dx, c[1]+dz) for dx, dz in SIDES)
    return len(seen) == len(room)


def fit(cells, trade):
    """Stands the trade's missing fittings in the largest room: by a wall, off the doors, and never cutting the room
    in two. Cells are template cells with the floor at y 0."""
    have = [b for b, _ in cells.values()]
    want = [b for i, b in enumerate(FITTINGS.get(trade, ())) if FITTINGS[trade][:i+1].count(b) > have.count(b)]
    if not want:
        return

    def at(x, y, z):
        return cells.get((x, y, z), AIR)[0]

    def free(x, y, z):
        return at(x, y, z) == AIR[0]

    top = max(y for _, y, _ in cells)
    floor = {(x, z) for (x, y, z) in cells if y == 0 and not free(x, 0, z) and free(x, 1, z) and free(x, 2, z)
             and any(not free(x, h, z) for h in range(3, top+1))}
    rooms, left = [], set(floor)
    while left:
        room, todo = set(), [next(iter(left))]
        while todo:
            c = todo.pop()
            if c in left:
                left.discard(c)
                room.add(c)
                todo.extend((c[0]+dx, c[1]+dz) for dx, dz in SIDES)
        rooms.append(room)
    if not rooms:
        return
    room = max(rooms, key=lambda r: (len(r), sorted(r)))

    def walls(c):
        return sum((c[0]+dx, c[1]+dz) not in floor and not free(c[0]+dx, 1, c[1]+dz) for dx, dz in SIDES)

    def by_door(c):
        return any(at(c[0]+dx, y, c[1]+dz).endswith('_door') for dx, dz in SIDES for y in (1, 2))

    for block in want:
        spots = [c for c in room if walls(c) and not by_door(c) and joined(room - {c})]
        if not spots:
            return
        c = min(spots, key=lambda c: (-walls(c), c))
        cells[(c[0], 1, c[1])] = (block, {})
        room.discard(c)
        floor.discard(c)


class Commissioned(Raised):
    def template(self):
        """As Raised's, without its course of dirt: the town's builders level the ground themselves, and every block
        here is one their stores pay for. The floor is the template's bottom layer, as in the pack's own stamps."""
        low = [min(p[i] for p in self.f.c.cells) for i in range(3)]
        cells = {(x-low[0], y-low[1], z-low[2]): s for (x, y, z), s in self.f.c.cells.items()}
        fit(cells, self.trade)
        pane = self.window_pane
        cells = {pos: (pane, props) if block == 'minecraft:glass_pane' else (block, props)
                 for pos, (block, props) in cells.items()}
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
    home.window_pane = dress.get('pane', 'exile_wilderness:crude_glass_pane')
    if home.window_pane == 'minecraft:glass_pane':
        home.window_pane = 'exile_wilderness:crude_glass_pane'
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
