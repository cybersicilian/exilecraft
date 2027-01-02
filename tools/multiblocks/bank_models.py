"""Formed battery bodies, in 1/16-block units. Front is +Z, controller at (1, 0, 1).
The original shaft remains exposed. Frame posts keep the outer mounting faces free.
"""
from math import cos, sin, pi


def box(shape, tile, x, y, z, w, h, d):
    shape.box(x/16, y/16, z/16, (x+w)/16, (y+h)/16, (z+d)/16, tile)


def ring(shape, tile, cx, cy, z, radius, width, depth, steps=16):
    """Sawn segments with their long edge tangent to the rim."""
    length = 2 * (radius + width/2) * sin(pi / steps) + .18
    for i in range(steps):
        a = 2 * pi * i / steps
        x, y = cx + radius * cos(a), cy + radius * sin(a)
        angle = (360*i/steps + 45) % 90 - 45
        w, h = (width, length) if i % (steps//2) in (0, 1, steps//2-1) else (length, width)
        origin = (x/16, y/16, (z+depth/2)/16)
        shape.box((x-w/2)/16, (y-h/2)/16, z/16, (x+w/2)/16, (y+h/2)/16, (z+depth)/16,
                  tile, ("z", angle, origin) if angle else None)


def chassis(k, iron, trim, dark):
    b = k.body
    for x in (0, 32):
        for z in (0, 16):
            box(b, iron, x+2, 0, z+2, 12, 4, 12)
            box(b, trim, x+3, 4, z+3, 10, 2, 10)
            box(b, iron, x+5, 6, z+5, 6, 22, 6)
            box(b, trim, x+4, 26, z+4, 8, 3, 8)
            box(b, iron, x+3, 29, z+3, 10, 3, 10)
    for x in (6, 38):
        box(b, dark, x, 5, 9, 4, 3, 14)
        box(b, iron, x, 24, 9, 4, 2, 14)
    box(b, dark, 10, 0, 18, 28, 4, 12)
    box(b, trim, 11, 4, 19, 26, 1, 10)
    box(b, iron, 16, 5, 17, 16, 10, 8)
    box(b, dark, 17, 6, 25, 14, 8, 1)
    for x in (17, 29):
        for y in (6, 12):
            box(b, trim, x, y, 26, 2, 2, .5)


def gauge(k, dark, trim, light, x, y, z, h):
    """A recessed sight glass with fixed divisions and a moving column."""
    b = k.body
    box(b, dark, x, y-1, z-1, 5, h+2, 1)
    for dx in (0, 4):
        box(b, trim, x+dx, y-1, z, 1, h+2, 1)
    for dy in (0, h/4, h/2, 3*h/4, h):
        box(b, trim, x+4, y+dy-.3, z+1, 1.5, .6, .35)
    fill = next((shape for name, shape, _ in k.dress if name == "level"), None)
    if fill is None:
        fill = k.dressing("level", level="bank_fill", of=1000, base=y/16, lit=True)
    box(fill, light, x+1, y, z, 3, h, .6)


def flywheel(k):
    b = k.body
    iron, trim, dark = "hb_iron", "hb_bronze", "stock_d_232634"
    gold, steel = "stock_t_ebaf56", "stock_p_8d9ba2"
    chassis(k, iron, trim, dark)
    for x in (11, 32):
        box(b, "hb_basalt", x, 6, 6, 5, 20, 12)
        box(b, trim, x-1, 8, 5, 7, 2, 14)
        box(b, trim, x-1, 23, 5, 7, 2, 14)
    box(b, iron, 12, 26, 7, 24, 4, 13)
    box(b, trim, 15, 30, 8, 18, 2, 11)
    box(b, iron, 18, 11, 15, 12, 13, 6)
    box(b, steel, 21, 14, 21, 6, 6, 7)
    wheel = k.signature("wheel", (1.5, 1.0625, 1.75), "z", "spin")
    ring(wheel, iron, 24, 17, 26, 12.5, 3, 4)
    ring(wheel, gold, 24, 17, 30, 12.5, 1.3, .7)
    for i in range(8):
        a = i*pi/4
        x, y = 24+7*cos(a), 17+7*sin(a)
        w, h = (10, 2) if i%4 in (0, 1, 3) else (2, 10)
        wheel.box((x-w/2)/16, (y-h/2)/16, 27/16, (x+w/2)/16, (y+h/2)/16, 29/16,
                  trim, ("z", 45, (x/16, y/16, 28/16)) if i%2 else None)
        x, y = 24+12.5*cos(a), 17+12.5*sin(a)
        box(wheel, steel, x-1.5, y-1.5, 30.7, 3, 3, 1)
    box(wheel, iron, 20, 13, 26, 8, 8, 5)
    box(wheel, gold, 21, 14, 31, 6, 6, 1)
    box(wheel, dark, 22, 15, 32, 4, 4, 1)
    gauge(k, dark, gold, "stock_l_a1f7ee", 3, 8, 31, 16)
    for x in (2, 34):
        box(b, trim, x, 27, 19, 12, 2, 10)
    box(b, steel, 19, 30, 6, 10, 2, 4)


def accumulator(k):
    b = k.body
    iron, trim, dark = "iron_strap_grid", "brass_fitting", "stock_d_232634"
    copper, gold = "stock_j_af6134", "stock_t_ebaf56"
    chassis(k, iron, trim, dark)
    for x in (9, 20, 31):
        box(b, dark, x, 6, 7, 8, 20, 15)
        box(b, "riveted_copper_panel", x+1, 7, 6, 6, 18, 17)
        for y in (6, 11, 16, 21, 25):
            box(b, copper, x-.5, y, 5, 9, 1.6, 19)
        box(b, gold, x+2, 26.6, 12, 4, 3, 5)
        box(b, dark, x+2, 9, 24, 4, 13, 1)
    for x in (11, 33):
        box(b, copper, x, 12, 24, 4, 4, 3)
        box(b, gold, x+.5, 12.5, 27, 3, 3, 1)
        box(b, copper, x, 22, 23, 4, 4, 3)
    box(b, copper, 10, 29, 11, 28, 2, 7)
    box(b, dark, 16, 1, 0, 16, 14, 7)
    for x in (18, 26):
        box(b, gold, x, 4, 0, 4, 8, 3)
    isolator = k.signature("isolator", (1.5, 1.625, 1.5), "y", "rock", swing=24)
    box(isolator, copper, 13, 25, 23, 22, 2, 3)
    box(isolator, gold, 22, 24, 22, 4, 4, 5)
    for x in (10, 21, 32):
        gauge(k, dark, copper, "stock_l_a1f7ee", x, 8, 28, 14)


def optical(k):
    b = k.body
    iron, trim, dark = "steel_plate", "bolted_flange", "stock_d_232634"
    blue, gold = "stock_a_283966", "stock_t_e59b42"
    chassis(k, iron, trim, dark)
    for x in (9, 31):
        box(b, blue, x, 6, 5, 8, 20, 20)
        for y in (7, 12, 17, 22):
            box(b, "glass_gauge", x+1, y, 4, 6, 3, 22)
            box(b, gold, x, y+3, 4, 8, 1, 22)
        box(b, iron, x-1, 26, 6, 10, 4, 18)
        box(b, trim, x+1, 30, 8, 6, 2, 14)
    box(b, dark, 17, 8, 3, 14, 18, 23)
    box(b, blue, 19, 12, 0, 10, 10, 2)
    for z in (1, 8, 15, 22):
        ring(b, gold, 24, 17, z, 8.5, 2, 2, 8)
    for z in (0, 26):
        ring(b, iron, 24, 17, z, 10.5, 2, 2, 8)
        ring(b, blue, 24, 17, z, 5.5, 4, 2, 8)
    box(b, blue, 19, 12, 2, 10, 10, 24)
    ring(b, gold, 24, 17, 27, 10, 1, 1, 8)
    iris = k.signature("iris", (1.5, 1.0625, 1.8125), "z", "spin")
    ring(iris, gold, 24, 17, 28, 7, 1.5, 2, 8)
    for i in range(8):
        a = i*pi/4
        x, y = 24+6*cos(a), 17+6*sin(a)
        box(iris, trim, x-1.5, y-1.5, 30, 3, 3, 1)
    box(b, dark, 20, 13, 28, 8, 8, 1)
    box(b, blue, 21, 14, 29, 6, 6, .5)
    light = k.dressing("focus", when=["working"], lit=True)
    box(light, "stock_l_9aceff", 21, 14, 29.5, 6, 6, 1)
    box(light, "stock_l_a1f7ee", 22, 15, 30.5, 4, 4, .5)
    for x in (10, 32):
        gauge(k, dark, gold, "stock_l_9aceff", x, 7, 30, 18)


def bank(p):
    from formed_models import Look, era_of
    k = Look(p, era_of(p.data["upgrades"]["act"]))
    {"flywheel_bank": flywheel, "accumulator_bank": accumulator, "optical_reservoir": optical}[p.name](k)
    # The narrow register on the right has a mark for every possible installed bank.
    slots = {"flywheel_bank": 6, "accumulator_bank": 7, "optical_reservoir": 9}[p.name]
    trim = "stock_t_ebaf56"
    box(k.body, "stock_d_232634", 40, 6, 27, 5, 20, 2)
    for i in range(slots+1):
        box(k.body, trim, 40, 7 + i*18/slots, 29, 5, .35, .6)
    register = k.dressing("banks", level="bank_count", of=slots, base=7/16, lit=True)
    box(register, "stock_l_a1f7ee", 41, 7, 29, 3, 18, .5)
    return k
