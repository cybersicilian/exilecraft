"""Writes Exile Wilderness's redwood resources: blockstates, models, loot tables, tags, recipes, lang and worldgen.

    python3 mods/exile-wilderness/tools/gen_redwood.py

Textures are the shipped redwood art in assets/exile_wilderness/textures (TEX below); rerunning on a clean checkout
reproduces the shipped files exactly (#472), so change TEX, names or TREES here rather than editing the JSON by hand. Worldgen numbers (tree sizes, how often each grows) are in TREES.
"""
import json
import pathlib

from camp_supplies import stock

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
NS = "exile_wilderness"
W = "redwood"

# The shipped redwood art (aa2dbee8 replaced the vanilla mangrove/spruce stand-ins): namespace-qualified texture paths.
TEX = {
    "log": "exile_wilderness:block/redwood_log",
    "log_top": "exile_wilderness:block/redwood_log_top",
    "stripped_log": "exile_wilderness:block/stripped_redwood_log",
    "stripped_log_top": "exile_wilderness:block/stripped_redwood_log_top",
    "planks": "exile_wilderness:block/redwood_planks",
    "leaves": "exile_wilderness:block/redwood_leaves",
    "sapling": "exile_wilderness:block/redwood_sapling",
    "door_bottom": "exile_wilderness:block/redwood_door_bottom",
    "door_top": "exile_wilderness:block/redwood_door_top",
    "door_item": "exile_wilderness:item/redwood_door",
    "trapdoor": "exile_wilderness:block/redwood_trapdoor",
    "heartwood": "exile_wilderness:block/redwood_heartwood",
    "heartwood_top": "exile_wilderness:block/redwood_heartwood_top",
    "sign_item": "exile_wilderness:item/redwood_sign",
    "hanging_sign_item": "exile_wilderness:item/redwood_hanging_sign",
    "boat_item": "exile_wilderness:item/redwood_boat",
    "chest_boat_item": "exile_wilderness:item/redwood_chest_boat",
}
# Entity textures (sign, hanging sign, hanging sign GUI, boat, chest boat) are not models: they are files at fixed
# paths; the shipped art is in textures/entity (tools/stand_in_textures.py made the old mangrove stand-ins).

# Worldgen trees: name -> (trunk width, min height, max height, hollow chance, placement)
TREES = {
    "young": (1, 22, 32, 0.0, [{"type": "minecraft:count", "count": 2}]),
    "mature": (3, 45, 70, 0.0, [{"type": "minecraft:count", "count": 1}]),
    "great": (5, 80, 110, 0.0, [{"type": "minecraft:rarity_filter", "chance": 3}]),
    # The elder: a rare landmark, hollow with a stair, a chamber and a root cellar (the living-wood analogue).
    "elder": (7, 130, 170, 1.0, [{"type": "minecraft:rarity_filter", "chance": 28}]),
}


def w(path, obj):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + "\n")


def b(name):
    return f"{NS}:block/{name}"


def model(name, parent, textures, extra=None):
    m = {"parent": parent, "textures": textures} if parent else {"textures": textures}
    if extra:
        m.update(extra)
    w(f"assets/{NS}/models/block/{name}.json", m)


def item_from_block(name, block_model=None):
    w(f"assets/{NS}/models/item/{name}.json", {"parent": b(block_model or name)})


def item_generated(name, texture):
    w(f"assets/{NS}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": texture}})


def states(name, obj):
    w(f"assets/{NS}/blockstates/{name}.json", obj)


def v(model_name, x=0, y=0, uvlock=False):
    d = {"model": b(model_name)}
    if x % 360:
        d["x"] = x % 360
    if y % 360:
        d["y"] = y % 360
    if uvlock:
        d["uvlock"] = True
    return d


def pillar(name, side, end):
    model(name, "minecraft:block/cube_column", {"side": side, "end": end})
    model(name + "_horizontal", "minecraft:block/cube_column_horizontal", {"side": side, "end": end})
    states(name, {"variants": {
        "axis=x": v(name + "_horizontal", x=90, y=90),
        "axis=y": v(name),
        "axis=z": v(name + "_horizontal", x=90)}})
    item_from_block(name)


def drop_self(name):
    w(f"data/{NS}/loot_table/blocks/{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        "random_sequence": f"{NS}:blocks/{name}"})


LANG = {}

# Logs and wood
pillar(f"{W}_log", TEX["log"], TEX["log_top"])
pillar(f"stripped_{W}_log", TEX["stripped_log"], TEX["stripped_log_top"])
pillar(f"{W}_wood", TEX["log"], TEX["log"])
pillar(f"stripped_{W}_wood", TEX["stripped_log"], TEX["stripped_log"])
pillar(f"{W}_heartwood", TEX["heartwood"], TEX["heartwood_top"])
LANG.update({f"{W}_log": "Redwood Log", f"stripped_{W}_log": "Stripped Redwood Log", f"{W}_wood": "Redwood Wood",
             f"stripped_{W}_wood": "Stripped Redwood Wood", f"{W}_heartwood": "Redwood Heartwood"})

# Planks
P = f"{W}_planks"
model(P, "minecraft:block/cube_all", {"all": TEX["planks"]})
states(P, {"variants": {"": v(P)}})
item_from_block(P)
LANG[P] = "Redwood Planks"

# Stairs
S = f"{W}_stairs"
st = {"bottom": TEX["planks"], "top": TEX["planks"], "side": TEX["planks"]}
model(S, "minecraft:block/stairs", st)
model(S + "_inner", "minecraft:block/inner_stairs", st)
model(S + "_outer", "minecraft:block/outer_stairs", st)
rot = {"east": 0, "south": 90, "west": 180, "north": 270}
variants = {}
for facing, r in rot.items():
    for half in ("bottom", "top"):
        for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
            m = S if shape == "straight" else S + ("_inner" if shape.startswith("inner") else "_outer")
            y = r
            if half == "bottom" and shape.endswith("left"):
                y = r - 90
            if half == "top" and shape.endswith("right"):
                y = r + 90
            x = 180 if half == "top" else 0
            variants[f"facing={facing},half={half},shape={shape}"] = v(m, x=x, y=y, uvlock=bool(x or y % 360))
states(S, {"variants": variants})
item_from_block(S)
LANG[S] = "Redwood Stairs"

# Slab
SL = f"{W}_slab"
model(SL, "minecraft:block/slab", st)
model(SL + "_top", "minecraft:block/slab_top", st)
states(SL, {"variants": {"type=bottom": v(SL), "type=top": v(SL + "_top"), "type=double": v(P)}})
item_from_block(SL)
LANG[SL] = "Redwood Slab"

# Fence
F = f"{W}_fence"
model(F + "_post", "minecraft:block/fence_post", {"texture": TEX["planks"]})
model(F + "_side", "minecraft:block/fence_side", {"texture": TEX["planks"]})
model(F + "_inventory", "minecraft:block/fence_inventory", {"texture": TEX["planks"]})
states(F, {"multipart": [{"apply": v(F + "_post")}] + [
    {"when": {d: "true"}, "apply": v(F + "_side", y=yy, uvlock=True)}
    for d, yy in (("north", 0), ("east", 90), ("south", 180), ("west", 270))]})
item_from_block(F, F + "_inventory")
LANG[F] = "Redwood Fence"

# Fence gate
G = f"{W}_fence_gate"
for suffix, parent in (("", "template_fence_gate"), ("_open", "template_fence_gate_open"),
                       ("_wall", "template_fence_gate_wall"), ("_wall_open", "template_fence_gate_wall_open")):
    model(G + suffix, f"minecraft:block/{parent}", {"texture": TEX["planks"]})
grot = {"south": 0, "west": 90, "north": 180, "east": 270}
variants = {}
for facing, r in grot.items():
    for in_wall in ("false", "true"):
        for open_ in ("false", "true"):
            m = G + ("_wall" if in_wall == "true" else "") + ("_open" if open_ == "true" else "")
            variants[f"facing={facing},in_wall={in_wall},open={open_}"] = v(m, y=r, uvlock=True)
states(G, {"variants": variants})
item_from_block(G)
LANG[G] = "Redwood Fence Gate"

# Door
D = f"{W}_door"
dt = {"bottom": TEX["door_bottom"], "top": TEX["door_top"]}
for part in ("bottom_left", "bottom_left_open", "bottom_right", "bottom_right_open",
             "top_left", "top_left_open", "top_right", "top_right_open"):
    model(f"{D}_{part}", f"minecraft:block/door_{part}", dt, {"render_type": "minecraft:cutout"})
variants = {}
for facing, r in rot.items():
    for half in ("lower", "upper"):
        hp = "bottom" if half == "lower" else "top"
        for hinge in ("left", "right"):
            for open_ in ("false", "true"):
                m = f"{D}_{hp}_{hinge}" + ("_open" if open_ == "true" else "")
                y = r + ((90 if hinge == "left" else 270) if open_ == "true" else 0)
                variants[f"facing={facing},half={half},hinge={hinge},open={open_}"] = v(m, y=y)
states(D, {"variants": variants})
item_generated(D, TEX["door_item"])
LANG[D] = "Redwood Door"

# Trapdoor
T = f"{W}_trapdoor"
for part in ("bottom", "top", "open"):
    model(f"{T}_{part}", f"minecraft:block/template_orientable_trapdoor_{part}", {"texture": TEX["trapdoor"]},
          {"render_type": "minecraft:cutout"})
trot = {"north": 0, "east": 90, "south": 180, "west": 270}
variants = {}
for facing, r in trot.items():
    for half in ("bottom", "top"):
        for open_ in ("false", "true"):
            if open_ == "true":
                vv = v(f"{T}_open", x=180, y=r + 180) if half == "top" else v(f"{T}_open", y=r)
            else:
                vv = v(f"{T}_{half}", y=r)
            variants[f"facing={facing},half={half},open={open_}"] = vv
states(T, {"variants": variants})
item_from_block(T, T + "_bottom")
LANG[T] = "Redwood Trapdoor"

# Leaves (tinted by the biome's foliage colour in code)
L = f"{W}_leaves"
model(L, "minecraft:block/leaves", {"all": TEX["leaves"]}, {"render_type": "minecraft:cutout_mipped"})
states(L, {"variants": {"": v(L)}})
item_from_block(L)
LANG[L] = "Redwood Leaves"

# Sapling
SA = f"{W}_sapling"
model(SA, "minecraft:block/cross", {"cross": TEX["sapling"]}, {"render_type": "minecraft:cutout"})
states(SA, {"variants": {"stage=0": v(SA), "stage=1": v(SA)}})
item_generated(SA, TEX["sapling"])
LANG[SA] = "Redwood Sapling"

# Loot tables
for name in (f"{W}_log", f"stripped_{W}_log", f"{W}_wood", f"stripped_{W}_wood", f"{W}_heartwood", P, S, F, G, T, SA):
    drop_self(name)
w(f"data/{NS}/loot_table/blocks/{SL}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [
    {"type": "minecraft:item", "name": f"{NS}:{SL}", "functions": [
        {"function": "minecraft:set_count", "count": 2, "add": False, "conditions": [
            {"condition": "minecraft:block_state_property", "block": f"{NS}:{SL}", "properties": {"type": "double"}}]},
        {"function": "minecraft:explosion_decay"}]}]}], "random_sequence": f"{NS}:blocks/{SL}"})
w(f"data/{NS}/loot_table/blocks/{D}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [
    {"type": "minecraft:item", "name": f"{NS}:{D}", "conditions": [
        {"condition": "minecraft:block_state_property", "block": f"{NS}:{D}", "properties": {"half": "lower"}}]}],
    "conditions": [{"condition": "minecraft:survives_explosion"}]}], "random_sequence": f"{NS}:blocks/{D}"})
shears_or_silk = {"condition": "minecraft:any_of", "terms": [
    {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
    {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
w(f"data/{NS}/loot_table/blocks/{L}.json", {"type": "minecraft:block", "pools": [
    {"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "name": f"{NS}:{L}", "conditions": [shears_or_silk]},
        {"type": "minecraft:item", "name": f"{NS}:{SA}", "conditions": [
            {"condition": "minecraft:survives_explosion"},
            # Saplings are scarce on purpose: a 7x7 grove takes 49 of them, so growing a giant is a project.
            {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
             "chances": [0.025, 0.0333, 0.05, 0.08]}]}]}]},
    {"rolls": 1, "bonus_rolls": 0, "conditions": [{"condition": "minecraft:inverted", "term": shears_or_silk}],
     "entries": [{"type": "minecraft:item", "name": "minecraft:stick", "functions": [
         {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}, "add": False},
         {"function": "minecraft:explosion_decay"}], "conditions": [
         {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.02, 0.022, 0.025, 0.033, 0.1]}]}]}],
    "random_sequence": f"{NS}:blocks/{L}"})

# Elder redwood loot: the hollow's chamber and the root cellar.
def chest(name, table):
    # Only the supply pool belongs to this generator. Preserve the pack's later bead and treatise rolls.
    path = f"data/{NS}/loot_table/chests/{name}.json"
    stock(name, table["pools"][0])
    if (ROOT / path).is_file():
        table["pools"].extend(json.loads((ROOT / path).read_text())["pools"][1:])
    w(path, table)


chest("elder_redwood_chamber", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        {"type": "minecraft:item", "name": f"{NS}:{SA}", "weight": 6, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}]},
        {"type": "minecraft:item", "name": "minecraft:candle", "weight": 4, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]},
        {"type": "minecraft:item", "name": "minecraft:paper", "weight": 4, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 5}}]},
        {"type": "minecraft:item", "name": "minecraft:raw_copper", "weight": 3, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}]},
        {"type": "minecraft:item", "name": "minecraft:dried_kelp", "weight": 3, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 8}}]},
        {"type": "minecraft:item", "name": "minecraft:sweet_berries", "weight": 3, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 8}}]}]}]})
chest("elder_redwood_cellar", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": [
        {"type": "minecraft:item", "name": f"{NS}:{SA}", "weight": 8, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 4, "max": 10}}]},
        {"type": "minecraft:item", "name": "minecraft:bone_meal", "weight": 4, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}]},
        {"type": "minecraft:item", "name": "minecraft:potato", "weight": 4, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}]},
        {"type": "minecraft:item", "name": "minecraft:glow_berries", "weight": 3, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 5}}]},
        {"type": "minecraft:item", "name": "minecraft:raw_iron", "weight": 2, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}]}]}]})


# Tags
TAGS = {}


def tag(kind, path, values):
    # Several sections add to the same tag (mineable/axe), so values accumulate across calls; the first call starts
    # from the file on disk, because gen_wake.py writes into the same tags.
    if (kind, path) not in TAGS:
        f = ROOT / f"data/{path.split(':')[0]}/tags/{kind}/{path.split(':')[1]}.json"
        TAGS[(kind, path)] = json.loads(f.read_text())["values"] if f.exists() else []
    values = TAGS[(kind, path)] + [x for x in values if x not in TAGS[(kind, path)]]
    TAGS[(kind, path)] = values
    w(f"data/{path.split(':')[0]}/tags/{kind}/{path.split(':')[1]}.json", {"replace": False, "values": values})


logs = [f"{NS}:{n}" for n in (f"{W}_log", f"stripped_{W}_log", f"{W}_wood", f"stripped_{W}_wood", f"{W}_heartwood")]
for kind in ("block", "item"):
    tag(kind, f"{NS}:{W}_logs", logs)
    tag(kind, "minecraft:logs_that_burn", [f"#{NS}:{W}_logs"])
    tag(kind, "minecraft:planks", [f"{NS}:{P}"])
    tag(kind, "minecraft:wooden_stairs", [f"{NS}:{S}"])
    tag(kind, "minecraft:wooden_slabs", [f"{NS}:{SL}"])
    tag(kind, "minecraft:wooden_fences", [f"{NS}:{F}"])
    tag(kind, "minecraft:fence_gates", [f"{NS}:{G}"])
    tag(kind, "minecraft:wooden_doors", [f"{NS}:{D}"])
    tag(kind, "minecraft:wooden_trapdoors", [f"{NS}:{T}"])
    tag(kind, "minecraft:leaves", [f"{NS}:{L}"])
    tag(kind, "minecraft:saplings", [f"{NS}:{SA}"])
tag("block", "minecraft:mineable/axe", [f"#{NS}:{W}_logs", f"{NS}:{P}", f"{NS}:{S}", f"{NS}:{SL}", f"{NS}:{F}",
                                        f"{NS}:{G}", f"{NS}:{D}", f"{NS}:{T}"])
tag("block", "minecraft:mineable/hoe", [f"{NS}:{L}"])
tag("block", "minecraft:overworld_natural_logs", [f"{NS}:{W}_log"])
tag("block", "minecraft:fences", [f"{NS}:{F}"])
tag("block", "minecraft:wooden_fences", [f"{NS}:{F}"])


# Recipes (vanilla grid shapes; the crafting overhaul, #20, moves them onto stations)
def shaped(name, pattern, key, result, count):
    w(f"data/{NS}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "building",
                                        "pattern": pattern, "key": key,
                                        "result": {"count": count, "id": f"{NS}:{result}"}})


w(f"data/{NS}/recipe/{P}.json", {"type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
                                  "ingredients": [{"tag": f"{NS}:{W}_logs"}], "result": {"count": 4, "id": f"{NS}:{P}"}})
pl = {"#": {"item": f"{NS}:{P}"}}
shaped(f"{W}_wood", ["##", "##"], {"#": {"item": f"{NS}:{W}_log"}}, f"{W}_wood", 3)
shaped(f"stripped_{W}_wood", ["##", "##"], {"#": {"item": f"{NS}:stripped_{W}_log"}}, f"stripped_{W}_wood", 3)
shaped(S, ["#  ", "## ", "###"], pl, S, 4)
shaped(SL, ["###"], pl, SL, 6)
shaped(F, ["W#W", "W#W"], {"W": {"item": f"{NS}:{P}"}, "#": {"item": "minecraft:stick"}}, F, 3)
shaped(G, ["#W#", "#W#"], {"W": {"item": f"{NS}:{P}"}, "#": {"item": "minecraft:stick"}}, G, 1)
shaped(D, ["##", "##", "##"], pl, D, 3)
shaped(T, ["###", "###"], pl, T, 2)

# The rest of the vanilla wood family (logical completion: every wood block has a redwood variant).
PP = f"{W}_pressure_plate"
model(PP, "minecraft:block/pressure_plate_up", {"texture": TEX["planks"]})
model(PP + "_down", "minecraft:block/pressure_plate_down", {"texture": TEX["planks"]})
states(PP, {"variants": {"powered=false": v(PP), "powered=true": v(PP + "_down")}})
item_from_block(PP)
LANG[PP] = "Redwood Pressure Plate"

BU = f"{W}_button"
model(BU, "minecraft:block/button", {"texture": TEX["planks"]})
model(BU + "_pressed", "minecraft:block/button_pressed", {"texture": TEX["planks"]})
model(BU + "_inventory", "minecraft:block/button_inventory", {"texture": TEX["planks"]})
bv = {}
for face, fx in (("floor", 0), ("wall", 90), ("ceiling", 180)):
    for facing, fy in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for powered in ("false", "true"):
            y = (fy + 180) % 360 if face == "ceiling" else fy
            bv[f"face={face},facing={facing},powered={powered}"] = v(BU + ("_pressed" if powered == "true" else ""),
                                                                     x=fx, y=y, uvlock=face == "wall")
states(BU, {"variants": bv})
item_from_block(BU, BU + "_inventory")
LANG[BU] = "Redwood Button"

# Signs: the block models only carry the particle texture; the sign itself is drawn by the vanilla renderer.
SG, WSG = f"{W}_sign", f"{W}_wall_sign"
HS, WHS = f"{W}_hanging_sign", f"{W}_wall_hanging_sign"
model(SG, None, {"particle": TEX["planks"]})
model(HS, None, {"particle": TEX["stripped_log"]})
for n, m in ((SG, SG), (WSG, SG), (HS, HS), (WHS, HS)):
    states(n, {"variants": {"": v(m)}})
item_generated(SG, TEX["sign_item"])
item_generated(HS, TEX["hanging_sign_item"])
LANG.update({SG: "Redwood Sign", WSG: "Redwood Wall Sign", HS: "Redwood Hanging Sign", WHS: "Redwood Wall Hanging Sign"})
for n, item in ((SG, SG), (WSG, SG), (HS, HS), (WHS, HS)):
    w(f"data/{NS}/loot_table/blocks/{n}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{item}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        "random_sequence": f"{NS}:blocks/{n}"})
drop_self(PP)
drop_self(BU)

BO, CBO = f"{W}_boat", f"{W}_chest_boat"
item_generated(BO, TEX["boat_item"])
item_generated(CBO, TEX["chest_boat_item"])
ITEM_LANG = {BO: "Redwood Boat", CBO: "Redwood Boat with Chest"}

for kind in ("block", "item"):
    tag(kind, "minecraft:wooden_pressure_plates", [f"{NS}:{PP}"])
    tag(kind, "minecraft:wooden_buttons", [f"{NS}:{BU}"])
tag("block", "minecraft:standing_signs", [f"{NS}:{SG}"])
tag("block", "minecraft:wall_signs", [f"{NS}:{WSG}"])
tag("block", "minecraft:ceiling_hanging_signs", [f"{NS}:{HS}"])
tag("block", "minecraft:wall_hanging_signs", [f"{NS}:{WHS}"])
tag("block", "minecraft:mineable/axe", [f"{NS}:{n}" for n in (PP, BU, SG, WSG, HS, WHS)])
tag("item", "minecraft:signs", [f"{NS}:{SG}"])
tag("item", "minecraft:hanging_signs", [f"{NS}:{HS}"])
tag("item", "minecraft:boats", [f"{NS}:{BO}"])
tag("item", "minecraft:chest_boats", [f"{NS}:{CBO}"])

shaped(PP, ["##"], pl, PP, 1)
w(f"data/{NS}/recipe/{BU}.json", {"type": "minecraft:crafting_shapeless", "category": "redstone", "group": "wooden_button",
                                   "ingredients": [{"item": f"{NS}:{P}"}], "result": {"count": 1, "id": f"{NS}:{BU}"}})
shaped(SG, ["###", "###", " X "], {"#": {"item": f"{NS}:{P}"}, "X": {"item": "minecraft:stick"}}, SG, 3)
shaped(HS, ["X X", "###", "###"], {"#": {"item": f"{NS}:stripped_{W}_log"}, "X": {"item": "minecraft:chain"}}, HS, 6)
shaped(BO, ["# #", "###"], pl, BO, 1)
w(f"data/{NS}/recipe/{CBO}.json", {"type": "minecraft:crafting_shapeless", "category": "transportation", "group": "chest_boat",
                                    "ingredients": [{"tag": "c:chests/wooden"}, {"item": f"{NS}:{BO}"}],
                                    "result": {"count": 1, "id": f"{NS}:{CBO}"}})

# Lang (merged into the file on disk: gen_wake.py and hand-written landmark lines share it)
_lang_file = ROOT / f"assets/{NS}/lang/en_us.json"
w(f"assets/{NS}/lang/en_us.json", {
    **(json.loads(_lang_file.read_text()) if _lang_file.exists() else {}),
    **{f"block.{NS}.{k}": val for k, val in LANG.items()},
    **{f"item.{NS}.{k}": val for k, val in ITEM_LANG.items()},
    f"biome.{NS}.redwood_grove": "Redwood Grove",
    f"landmark.{NS}.observatory": "Starfall Observatory",
    f"landmark.{NS}.hedge_hut": "Hedge House",
    f"landmark.{NS}.failed_gate": "Failed Gate",
    f"landmark.{NS}.sealed_gate": "Sealed Gate",
    f"landmark.{NS}.hollowed_watch": "Hollowed Watch",
    f"landmark.{NS}.reliquary": "Reliquary",
    f"landmark.{NS}.trapper_lodge": "Trapper's Lodge",
    f"itemGroup.{NS}": "Exile Wilderness"})

# Worldgen: one configured + placed feature per tree size, the podzol floor, and the biome.
for name, (width, lo, hi, hollow, placement) in TREES.items():
    w(f"data/{NS}/worldgen/configured_feature/redwood_{name}.json", {"type": f"{NS}:redwood", "config": {
        "width": width, "min_height": lo, "max_height": hi, "hollow_chance": hollow}})
    w(f"data/{NS}/worldgen/placed_feature/redwood_{name}.json", {"feature": f"{NS}:redwood_{name}", "placement": placement + [
        {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:biome"}]})
w(f"data/{NS}/worldgen/configured_feature/podzol_floor.json", {"type": "minecraft:disk", "config": {
    "state_provider": {"fallback": {"type": "minecraft:weighted_state_provider", "entries": [
        {"weight": 3, "data": {"Name": "minecraft:podzol", "Properties": {"snowy": "false"}}},
        {"weight": 1, "data": {"Name": "minecraft:coarse_dirt"}}]}, "rules": []},
    "target": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:grass_block", "minecraft:dirt"]},
    "radius": {"type": "minecraft:uniform", "min_inclusive": 2, "max_inclusive": 5},
    "half_height": 1}})
w(f"data/{NS}/worldgen/placed_feature/podzol_floor.json", {"feature": f"{NS}:podzol_floor", "placement": [
    {"type": "minecraft:count", "count": 4},
    {"type": "minecraft:in_square"},
    {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
    {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -1},
    {"type": "minecraft:biome"}]})

w(f"data/{NS}/worldgen/biome/redwood_grove.json", {
    "has_precipitation": True,
    "temperature": 0.45,
    "downfall": 0.9,
    "effects": {
        # A cool, damp coastal forest: grey-green fog, deep foliage.
        "fog_color": 12109248,
        "sky_color": 8103167,
        "water_color": 4159204,
        "water_fog_color": 329011,
        "grass_color": 6984543,
        "foliage_color": 4157242,
        "mood_sound": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave", "tick_delay": 6000}},
    "carvers": {"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
    # Vanilla features keep vanilla's steps and order (the feature-order check); ores come from exile-ores.
    "features": [
        [],
        ["minecraft:lake_lava_underground", "minecraft:lake_lava_surface"],
        ["minecraft:amethyst_geode", "minecraft:forest_rock"],
        ["minecraft:monster_room", "minecraft:monster_room_deep"],
        [], [],
        ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_granite_upper", "minecraft:ore_granite_lower",
         "minecraft:ore_diorite_upper", "minecraft:ore_diorite_lower", "minecraft:ore_andesite_upper",
         "minecraft:ore_andesite_lower", "minecraft:ore_tuff", "minecraft:disk_sand", "minecraft:disk_clay",
         "minecraft:disk_gravel"],
        [],
        ["minecraft:spring_water", "minecraft:spring_lava"],
        ["minecraft:glow_lichen", "minecraft:patch_large_fern",
         f"{NS}:podzol_floor", f"{NS}:redwood_elder", f"{NS}:redwood_great",   # young and mature: Dynamic Trees (#1374)
         "minecraft:patch_grass_taiga", "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
         "minecraft:patch_berry_common"],
        ["minecraft:freeze_top_layer"]],
    "spawn_costs": {},
    "spawners": {
        "ambient": [{"type": "minecraft:bat", "maxCount": 8, "minCount": 8, "weight": 10}],
        "axolotls": [], "misc": [], "underground_water_creature": [
            {"type": "minecraft:glow_squid", "maxCount": 6, "minCount": 4, "weight": 10}],
        "water_ambient": [], "water_creature": [],
        "creature": [
            {"type": "minecraft:wolf", "maxCount": 4, "minCount": 2, "weight": 8},
            {"type": "minecraft:fox", "maxCount": 4, "minCount": 2, "weight": 8},
            {"type": "minecraft:rabbit", "maxCount": 3, "minCount": 2, "weight": 6},
            {"type": "minecraft:sheep", "maxCount": 4, "minCount": 4, "weight": 6}],
        "monster": [
            {"type": "minecraft:spider", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:zombie", "maxCount": 4, "minCount": 4, "weight": 95},
            {"type": "minecraft:skeleton", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:creeper", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:enderman", "maxCount": 4, "minCount": 1, "weight": 10}]}})
for t in ("is_overworld", "is_forest", "is_taiga"):
    tag("worldgen/biome", f"minecraft:{t}", [f"{NS}:redwood_grove"])

print("ok")
