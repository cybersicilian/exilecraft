"""Gun forms (docs/gun-forms.md): every house, barrel form, stock form and relic in one table, and everything made
from it: the form files (data/exile_tinkers/exile_tinkers/gun_forms/), the anvil rows that forge barrel and lock forms
(exile/forging/parts/), the carving rows that cut stock forms (exile/knapping/), the salvage loot modifiers and the
lang lines (merged into assets/exile_tinkers/lang/en_us.json). Each form's pattern is the plain part's pattern changed
by a few pixels, checked to stay one connected piece.

The pattern is the sprite (#728): each form also gets its own greyscale part sprite (textures/item/gun/form/), the
plain part's sprite with the same pixels cleared and added, and a Tinkers material model for it
(models/item/gun_form/<part>/<form>.json), which GunFormModels swaps in for a part stamped with that form. Run
gen_part_sprites.py afterwards to recolour the new sprites for every material. Deterministic; run from the repo root:

  python3 mods/exile-tinkers/tools/gen_gun_forms.py mods/exile-tinkers/src/main/resources
"""
import json
import os
import sys

from PIL import Image

OUT = sys.argv[1]
NS = "exile_tinkers"

# --- the table -----------------------------------------------------------------------------------------------------
# (id, word in the name, what it does, pattern edit, effects). An effect is (when, stat, "multiply"|"add", amount).

HOUSES = [  # edit positions placed on the drawn lock sprite (#492, #989)
    ("kickwell", "Kickwell", "Kicks you back with every shot; hits hardest fired off the ground",
     ("spur", 11, 4), [("always", "blowback", "add", 0.6), ("always", "knockback", "add", 1.0),
                       ("airborne", "damage", "multiply", 1.6)]),
    ("steadman", "Steadman", "Settles as you keep firing: steady fire tightens it",
     ("spur", 0, 3), [("sustained", "spread", "multiply", 0.35), ("sustained", "recoil", "multiply", 0.5)]),
    ("harrow", "Harrow", "Fires and reloads faster on the run, but scatters",
     ("spur", 14, 7), [("running", "fire_rate", "multiply", 1.5), ("running", "reload", "multiply", 0.7),
                       ("always", "spread", "multiply", 1.25)]),
    ("lastwick", "Lastwick", "The first shot after a pause bites hardest and ricochets",
     ("spur", 9, 2), [("patient", "damage", "multiply", 1.75), ("patient", "ricochet", "add", 1)]),
    ("spitefire", "Spitefire", "Hurt, it never runs dry and fires faster",
     ("notch", 5, 6), [("hurt", "ammo_save", "add", 1.0), ("hurt", "fire_rate", "multiply", 1.25)]),
    ("redhand", "Redhand", "After a kill it runs hot: full auto, quick reloads",
     ("notch", 9, 4), [("blooded", "auto", "add", 1), ("blooded", "fire_rate", "multiply", 1.4),
                        ("blooded", "reload", "multiply", 0.5)]),
    ("bracewright", "Bracewright", "Braced, every round fires twice, tighter",
     ("spur", 1, 12), [("braced", "projectiles", "add", 1), ("braced", "spread", "multiply", 0.6)]),
    ("endmark", "Endmark", "The last round in the gun hits for triple and goes through",
     ("notch", 12, 9), [("last_round", "damage", "multiply", 3.0), ("last_round", "piercing", "add", 2)]),
]

BARRELS = [
    ("long", "Long", "Flies faster and flatter, fires slower",
     ("grow", 2), 4, [("always", "bullet_speed", "multiply", 1.35), ("always", "gravity", "multiply", 0.5),
                      ("always", "fire_rate", "multiply", 0.85)]),
    ("snub", "Snub", "Fires faster, scatters wider, hits lighter",
     ("cut", 4), 2, [("always", "fire_rate", "multiply", 1.25), ("always", "spread", "multiply", 1.4),
                     ("always", "damage", "multiply", 0.9)]),
    ("heavy", "Heavy", "Hits and shoves harder, fires and flies slower",
     ("thicken",), 4, [("always", "damage", "multiply", 1.25), ("always", "knockback", "add", 0.5),
                       ("always", "fire_rate", "multiply", 0.85), ("always", "bullet_speed", "multiply", 0.85)]),
    ("ported", "Ported", "Vented: half the recoil, a little slower",
     ("ports", 3), 3, [("always", "recoil", "multiply", 0.5), ("always", "bullet_speed", "multiply", 0.9)]),
    # the gun loads from charge cells, not bullets (#1173; Exile Core gear/ChargeCells): a 7th field is its feed
    ("coil", "Coil", "Fires from charge cells, not bullets; rounds fly faster, fire a little slower",
     ("windings", 5, 8, 11), 4, [("always", "bullet_speed", "multiply", 1.2), ("always", "fire_rate", "multiply", 0.85)],
     "cells"),
]

STOCKS = [
    ("skeleton", "Light", "Quick to reload, kicks harder",
     ("holes", 3), [("always", "reload", "multiply", 0.75), ("always", "recoil", "multiply", 1.3)]),
    ("cheekpiece", "Steady", "Holds tighter and kicks less, slower to reload",
     ("thicken",), [("always", "recoil", "multiply", 0.6), ("always", "spread", "multiply", 0.85),
                    ("always", "reload", "multiply", 1.2)]),
    ("pistol_grip", "Quick", "Fires faster, holds a little looser",
     ("cut", 3), [("always", "fire_rate", "multiply", 1.15), ("always", "spread", "multiply", 1.15)]),
    ("hooked", "Stalking", "Braced, it hits harder and holds true",
     ("spur", 6, 13), [("braced", "damage", "multiply", 1.2), ("braced", "spread", "multiply", 0.7)]),
]

# (id, part, boss entity, name ("%s" is the gun), what it does, flavour, effects)
RELICS = [
    ("last_toll", "barrel", "exile_frontier:tolling_ring", "Last Toll %s",
     "After a pause, a shot that rings: triple damage, a great shove; slow to fire",
     "Stay down for the Hush.",
     [("patient", "damage", "multiply", 2.5), ("patient", "knockback", "add", 2.0),
      ("always", "fire_rate", "multiply", 0.7)]),
    ("quenchbore", "barrel", "exile_frontier:foundry_keeper", "Quenchbore %s",
     "Hits harder; held down it runs white-hot, faster and wilder",
     "It glows before it bites.",
     [("always", "damage", "multiply", 1.3), ("sustained", "fire_rate", "multiply", 1.5),
      ("sustained", "spread", "multiply", 1.5)]),
    ("damper", "stock", "exile_frontier:slag_regent", "Damper %s",
     "Hurt, it barely kicks, reloads in half the time and often spares the round",
     "Choke the draught, and breathe.",
     [("hurt", "recoil", "multiply", 0.3), ("hurt", "reload", "multiply", 0.5), ("hurt", "ammo_save", "add", 0.5)]),
    ("leeward", "lock", "exile_frontier:gale_orrery", "Leeward %s",
     "Rounds ride the wind and barely drop; in the air they split and seek",
     "Find the lee.",
     [("always", "gravity", "multiply", 0.3), ("always", "blowback", "add", 1.5),
      ("airborne", "projectiles", "add", 1), ("airborne", "seeking", "add", 0.5)]),
    ("rimshot", "barrel", "exile_frontier:selenarch", "Rimshot %s",
     "A muzzle whose rounds throw the target back twice as far",
     "Make it fall farther.",
     [("always", "knockback", "multiply", 2.0)]),
    # The Ooze Regent's verb is going inside (#3138): its rounds do, and come out the far side.
    ("gape", "barrel", "exile_frontier:ooze_regent", "Gape %s",
     "Rounds go in and out the far side: they pass through two; slower rounds",
     "Strike it from within.",
     [("always", "piercing", "add", 2), ("always", "bullet_speed", "multiply", 0.8)]),
    # Kaplan is felled stroke on stroke (#3133). Double damage to what holds is Bellwood's Unpinning, so the relic
    # takes the felling's rhythm, not a second copy of that verb.
    ("fellshot", "barrel", "exile_frontier:kaplan", "Fellshot %s",
     "Keep cutting: steady fire bites deeper and goes through one; kicks harder",
     "Cut what holds him.",
     [("sustained", "damage", "multiply", 1.6), ("sustained", "piercing", "add", 1),
      ("always", "recoil", "multiply", 1.3)]),
    # Vohr Ym Terat's verb is moving the light round her (#2069): the gun wants its bearer moving too.
    ("footlight", "lock", "exile_frontier:vohr_ym_terat", "Footlight %s",
     "Fired on the run it hits harder and holds true",
     "Move the light.",
     [("running", "damage", "multiply", 1.4), ("running", "spread", "multiply", 0.6)]),
    # The Mossback is led into the piers while it ploughs (#3096): dug in, its rounds plough on through.
    ("ploughshare", "barrel", "exile_frontier:mossback_engine", "Ploughshare %s",
     "Braced, rounds plough through two and shove hard; slower to fire",
     "Lead it into the pier.",
     [("braced", "piercing", "add", 2), ("braced", "knockback", "add", 1.0),
      ("always", "fire_rate", "multiply", 0.85)]),
    # The Thrummother's dance is a count (#3093): the round you counted down to is the one that lands.
    ("tally", "stock", "exile_frontier:thrummother", "Tally %s",
     "The last round of each load hits far harder and shoves; quicker to reload",
     "Count the buzzes.",
     [("last_round", "damage", "multiply", 2.2), ("last_round", "knockback", "add", 1.0),
      ("always", "reload", "multiply", 0.85)]),
]

SALVAGE_MATERIALS = ["tconstruct:iron", "tconstruct:copper", "tconstruct:bronze", "tconstruct:steel",
                     "tconstruct:wood", "tconstruct:bone", "tconstruct:rose_gold", "tconstruct:cobalt"]
RAIDER_CHANCE = 0.05
RELIC_CHANCE = 0.35


# --- pixel edits ---------------------------------------------------------------------------------------------------

def grid(rows):
    return [list(r) for r in rows]


def text(g):
    return ["".join(r) for r in g]


def filled(g):
    return [(x, y) for y, r in enumerate(g) for x, c in enumerate(r) if c == "#"]


def connected(g):
    cells = set(filled(g))
    if not cells:
        return False
    seen, todo = set(), [next(iter(cells))]
    while todo:
        x, y = todo.pop()
        if (x, y) in seen:
            continue
        seen.add((x, y))
        todo += [(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, y + dy) in cells]
    return seen == cells


def edit(rows, op, root=None):
    """root: the anvil's lump pixel [x, y], which no edit may clear (#989)."""
    g = grid(rows)
    kind = op[0]
    if kind == "spur":  # a 2x2 lug at (x, y), joined to the body
        x, y = op[1], op[2]
        for dx in (0, 1):
            for dy in (0, 1):
                if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                    g[y + dy][x + dx] = "#"
    elif kind == "notch":  # a 2x2 cut at (x, y)
        x, y = op[1], op[2]
        for dx in (0, 1):
            for dy in (0, 1):
                g[y + dy][x + dx] = "."
    elif kind == "thicken":  # one more pixel on the right of every row
        for r in g:
            xs = [i for i, c in enumerate(r) if c == "#"]
            if xs and xs[-1] + 1 < 16:
                r[xs[-1] + 1] = "#"
    elif kind == "cut":  # drop the top n filled rows
        rows_with = [y for y, r in enumerate(g) if "#" in r][:op[1]]
        for y in rows_with:
            g[y] = ["."] * 16
    elif kind == "grow" and min(y for y, r in enumerate(g) if "#" in r) == 0:
        # a part drawn to the sprite's edge (#492) can't grow longer: it is drawn slimmer, the long bore's look (#989)
        for r in g:
            xs = [i for i, c in enumerate(r) if c == "#"]
            if len(xs) >= op[1] + 3:
                r[xs[-1]] = "."
    elif kind == "grow":  # extend the top of a diagonal part by n rows up and right
        top = min(y for y, r in enumerate(g) if "#" in r)
        for i in range(1, op[1] + 1):
            if top - i < 0:
                break
            src = [x for x, c in enumerate(g[top - i + 1]) if c == "#"]
            g[top - i] = ["#" if (x - 1) in src else "." for x in range(16)]
    elif kind == "windings":  # a coil wound round the bore: one more pixel each side of the rows named
        for y in op[1:]:
            xs = [x for x, c in enumerate(g[y]) if c == "#"]
            for x in (xs[0] - 1, xs[-1] + 1):
                if 0 <= x < 16:
                    g[y][x] = "#"
    elif kind in ("ports", "holes"):  # a one-pixel hole in every n-th filled row, inside its run
        for k, y in enumerate([y for y, r in enumerate(g) if "#" in r]):
            xs = [x for x, c in enumerate(g[y]) if c == "#"]
            if k % op[1] == 1 and len(xs) >= 3:
                g[y][xs[len(xs) // 2]] = "."
                if not connected(text(g)) or root == [xs[len(xs) // 2], y]:  # a hole that would cut the part in two (a thin end) is left out (#989)
                    g[y][xs[len(xs) // 2]] = "#"
    out = text(g)
    if root and out[root[1]][root[0]] != "#":
        raise SystemExit(f"edit {op} clears the root {root}")
    if not connected(out):
        raise SystemExit(f"edit {op} breaks the part into pieces")
    if out == list(rows) or out in MADE:
        raise SystemExit(f"edit {op} makes no new shape")
    MADE.append(out)
    return out


MADE = []


# --- writers -------------------------------------------------------------------------------------------------------

def write(rel, obj):
    path = os.path.join(OUT, "data", NS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def read(rel):
    with open(os.path.join(OUT, "data", NS, rel)) as f:
        return json.load(f)


def sprite(part, form, plain_rows, form_rows):
    """The form's own sprite: the plain part's greyscale sprite with the pixels its edit clears made clear and the ones
    it adds drawn in the nearest kept pixel's shade, so the form keeps the part's shading. Also its material model."""
    base = Image.open(os.path.join(OUT, "assets", NS, "textures/item/gun", part + ".png")).convert("RGBA")
    if [''.join("#" if base.getpixel((x, y))[3] else "." for x in range(16)) for y in range(16)] != list(plain_rows):
        raise SystemExit(f"the plain {part}'s row is not its sprite: re-run gen_carving.py / gen_forging.py")
    img = base.copy()
    on = {(x, y) for y, r in enumerate(form_rows) for x, c in enumerate(r) if c == "#"}
    kept = [(x, y) for (x, y) in sorted(on) if plain_rows[y][x] == "#"]
    for y in range(16):
        for x in range(16):
            if (x, y) not in on:
                img.putpixel((x, y), (0, 0, 0, 0))
            elif plain_rows[y][x] != "#":  # nearest kept pixel; ties go to the one below, then left, as light falls
                near = min(kept, key=lambda p: (max(abs(p[0] - x), abs(p[1] - y)), -p[1], p[0]))
                img.putpixel((x, y), base.getpixel(near))
    name = f"{part}_{form}"
    path = os.path.join(OUT, "assets", NS, "textures/item/gun/form", name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    model = os.path.join(OUT, "assets", NS, "models/item/gun_form", part, form + ".json")
    os.makedirs(os.path.dirname(model), exist_ok=True)
    with open(model, "w") as f:
        json.dump({"parent": "neoforge:item/default", "loader": "tconstruct:material",
                   "textures": {"texture": f"{NS}:item/gun/form/{name}"}}, f, indent=2)
        f.write("\n")


def effects(rows):
    return [{"when": w, "stat": s, op: a} for w, s, op, a in rows]


LANG = {}


def lang(form, word, desc, extra=None):
    key = f"{NS}.gun_form.{NS}.{form.replace('/', '.')}"
    LANG[key] = word
    LANG[key + ".desc"] = desc
    for k, v in (extra or {}).items():
        LANG[key + "." + k] = v


base_barrel = read("exile/forging/parts/gun_barrel.json")
base_lock = read("exile/forging/parts/gun_lock.json")
base_stock = read("exile/knapping/gun_stock.json")

for i, (hid, word, desc, op, fx) in enumerate(HOUSES):
    row = dict(base_lock, pattern=edit(base_lock["pattern"], op, base_lock["root"]), order=base_lock["order"] + 1 + i)
    write(f"exile/forging/parts/gun_lock_{hid}.json", row)
    sprite("lock", hid, base_lock["pattern"], row["pattern"])
    write(f"exile_tinkers/gun_forms/lock/{hid}.json", {
        "part": "lock", "house": True, "made": {"forging": f"{NS}:parts/gun_lock_{hid}"}, "effects": effects(fx)})
    lang(f"lock/{hid}", word, desc)

for i, (fid, word, desc, op, ingots, fx, *feed) in enumerate(BARRELS):
    row = dict(base_barrel, pattern=edit(base_barrel["pattern"], op, base_barrel["root"]), ingots=ingots,
               order=base_barrel["order"] + 1 + i)
    write(f"exile/forging/parts/gun_barrel_{fid}.json", row)
    sprite("barrel", fid, base_barrel["pattern"], row["pattern"])
    write(f"exile_tinkers/gun_forms/barrel/{fid}.json", {
        "part": "barrel", "made": {"forging": f"{NS}:parts/gun_barrel_{fid}"}, **({"feed": feed[0]} if feed else {}),
        "effects": effects(fx)})
    lang(f"barrel/{fid}", word, desc)

for i, (fid, word, desc, op, fx) in enumerate(STOCKS):
    row = dict(base_stock, pattern=edit(base_stock["pattern"], op), order=base_stock["order"] + 1 + i)
    write(f"exile/knapping/gun_stock_{fid}.json", row)
    sprite("stock", fid, base_stock["pattern"], row["pattern"])
    write(f"exile_tinkers/gun_forms/stock/{fid}.json", {
        "part": "stock", "made": {"carving": f"{NS}:gun_stock_{fid}"}, "effects": effects(fx)})
    lang(f"stock/{fid}", word, desc)

for rid, part, boss, name, desc, flavour, fx in RELICS:
    write(f"exile_tinkers/gun_forms/relic/{rid}.json", {
        "part": part, "relic": {"from": [boss]}, "effects": effects(fx)})
    lang(f"relic/{rid}", name.replace(" %s", ""), desc, {"name": name, "flavour": flavour})

write("tags/entity_type/gun_salvage.json", {"values": ["#minecraft:raiders"]})
write("tags/entity_type/relic_bearers.json", {
    "values": [{"id": boss, "required": False} for _, _, boss, *_ in RELICS]})


def salvage(tag, chance, relic):
    return {
        "type": "mantle:add_entry",
        "conditions": [
            {"condition": "minecraft:killed_by_player"},
            {"condition": "minecraft:entity_properties", "entity": "this",
             "predicate": {"type": f"#{NS}:{tag}"}},
            {"condition": "minecraft:random_chance", "chance": chance},
        ],
        "entry": {"type": "minecraft:item", "name": f"{NS}:gun_barrel"},
        "functions": [{"function": f"{NS}:salvage", "materials": SALVAGE_MATERIALS, "relic": relic}],
        # Mantle's add_entry codec needs the key even when empty (#1840).
        "post_conditions": [],
    }


write("loot_modifiers/gun_salvage.json", salvage("gun_salvage", RAIDER_CHANCE, False))
write("loot_modifiers/gun_relics.json", salvage("relic_bearers", RELIC_CHANCE, True))
glm_path = os.path.join(OUT, "data", "neoforge", "loot_modifiers", "global_loot_modifiers.json")
with open(glm_path) as f:
    glm = json.load(f)
for entry in (f"{NS}:gun_salvage", f"{NS}:gun_relics"):
    if entry not in glm["entries"]:
        glm["entries"].append(entry)
with open(glm_path, "w") as f:
    json.dump(glm, f, indent=2)
    f.write("\n")

LANG.update({
    f"{NS}.gun.tooltip.rarity": "%s, made by %s",
    f"{NS}.gun.tooltip.form": "  %s: %s",
    f"{NS}.gun.house.none": "a hedge smith",
    f"{NS}.gun.rarity.worn": "Worn",
    f"{NS}.gun.rarity.common": "Common",
    f"{NS}.gun.rarity.fine": "Fine",
    f"{NS}.gun.rarity.superior": "Superior",
    f"{NS}.gun.rarity.masterwork": "Masterwork",
    f"{NS}.gun.rarity.relic": "Relic",
})
lang_path = os.path.join(OUT, "assets", NS, "lang", "en_us.json")
with open(lang_path) as f:
    current = json.load(f)
current.update(LANG)
with open(lang_path, "w") as f:
    json.dump(current, f, indent=2, ensure_ascii=False)
    f.write("\n")
print(f"{len(HOUSES)} houses, {len(BARRELS)} barrels, {len(STOCKS)} stocks, {len(RELICS)} relics; "
      f"{len(LANG)} lang lines")
