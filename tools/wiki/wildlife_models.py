"""Static poses from the pack's Java client models for the wiki's existing 3D renderer."""
from __future__ import annotations

from pathlib import Path
import re

from model_boxes import layer, posed_boxes

SOURCE = Path(__file__).resolve().parents[2] / "mods"
WILD = "exile_wilderness"


def read(namespace: str, name: str) -> str:
    root = SOURCE / namespace.replace("_", "-") / "src/main/java/com/cybersicilian" / namespace
    return (root / (name + ".java")).read_text(encoding="utf-8")


def birds():
    shapes = read(WILD, "client/WildBirdModel")
    kinds = read(WILD, "entity/WildBird")
    for species, build in re.findall(r"(\w+)\(Build\.(\w+),", kinds):
        method = "wader" if build == "WADING" else "small"
        code = shapes.split("LayerDefinition " + method + "(", 1)[1].split("\n    }", 1)[0]
        bill, tail = 3 if build == "LONG_BILLED" else 1, 1 if build == "GROUND" else 4
        code = code.replace("-2 - bill", str(-2 - bill)).replace(", bill)", f", {bill})")
        code = code.replace(", tail)", f", {tail})")
        # Expand the paired left and right boxes using WildBirdModel's helpers.
        def pair(m):
            parts = m[2].split(", CubeListBuilder.")
            if m[1] == "legs":
                box, x, y = m[2].rsplit(", ", 2)
                left, right, z = box, box, "0.4F"
            else:
                left = parts[0]
                right, x, y, z = ("CubeListBuilder." + parts[1]).rsplit(", ", 3)
            return (f'root.addOrReplaceChild("left", {left}, PartPose.offset({x}, {y}, {z})); '
                    f'root.addOrReplaceChild("right", {right}, PartPose.offset(-{x}, {y}, {z}));')
        yield species.lower(), posed_boxes(re.sub(r"(wings|legs)\(root, (.*?)\);", pair, " ".join(code.split())))


def insects():
    source = read(WILD, "client/WildInsectRenderer")
    switch, limbs = source.split('root.addOrReplaceChild("left_hind"', 1)
    for kinds, parts in re.findall(r"case ([A-Z_, ]+) -> (.*?)(?=\s+case |$)", switch, re.S):
        selected = 'root.addOrReplaceChild("left_hind"' + limbs.partition("return LayerDefinition")[0]
        for key in ("arm", "hind"):
            shape = re.search(rf"\b{key} = (CubeListBuilder[^;]+);", parts)
            if shape:
                selected = selected.replace(f", {key},", f", {shape[1]},")
                parts = parts.replace(shape[0], "")
        for kind in kinds.split(", "):
            yield kind.lower(), layer(parts + selected, 32, 32)


def local_models():
    sea = read(WILD, "client/sea/SeaShapes")
    for name, body, size in re.findall(r'case "(\w+)" -> \{(.*?)yield (\d+);', sea, re.S):
        yield WILD, name, layer(body, int(size), int(size))
    for name, model in birds():
        yield WILD, name, model
    for name, model in insects():
        yield WILD, name, model

    sky = read(WILD, "client/SkyCritterRenderer")
    bell, wings = sky.split("if (jelly) {", 1)[1].split("} else {", 1)
    prefix = "MeshDefinition mesh = new MeshDefinition();"
    yield WILD, "skyjelly", posed_boxes(prefix + bell + "return LayerDefinition.create(mesh, 32, 32)")
    for kind in ("mere_skater", "petal_skimmer", "sky_moth"):
        yield WILD, kind, posed_boxes(prefix + wings)

    for species, file in (("crystalback", "CrystalbackRenderer"), ("glowworm", "GlowwormRenderer"),
                          ("gorgon", "cavern/GorgonRenderer"), ("hoplite", "cavern/HopliteRenderer"),
                          ("larvikite_elemental", "cavern/LarvikiteElementalRenderer"),
                          ("larvikite_golem", "cavern/LarvikiteGolemRenderer"),
                          ("thrown_javelin", "cavern/ThrownJavelinRenderer")):
        yield WILD, species, posed_boxes(read(WILD, "client/" + file))

    salamander = read(WILD, "client/SalamanderRenderer")
    salamander = salamander.replace("i % 2 == 0 ? 0 : -2", "at[i][2]")
    # The leg boxes extend outwards on each side.
    def leg_offset(match):
        return "{" + match[1] + ", " + match[2] + (", -2}" if match[1].startswith("-") else ", 0}")
    salamander = re.sub(r"\{(-?1\.4F), (-?[\d.F]+)\}", leg_offset, salamander)
    for kind in ("newt", "fire_salamander"):
        yield WILD, kind, posed_boxes(salamander)

    yield "exile_frontier", "caretaker", posed_boxes(read("exile_frontier", "client/model/CaretakerModel"))
    yield "exile_scp", "composer", posed_boxes(read("exile_scp", "client/ComposerModel"))
    crab = read("exile_scp", "client/GemCrabModel")
    leg = re.search(r'parts\.addOrReplaceChild\("leg"[^;]+;', crab)[0]
    legs = []
    for i in range(6):
        part = leg.replace(", z,", f", {-2 + (i % 3) * 2},")
        legs.append(re.sub(r"right \? ([-.\dF]+) : ([-.\dF]+)", lambda m: m[1 if i < 3 else 2], part))
    yield "exile_scp", "gem_crab", posed_boxes(crab.replace(leg, "\n".join(legs)))
    # The segment and tip are rendered separately when the tongue is extended.
    host = read("exile_scp", "client/CarbuncleModel")
    yield "exile_scp", "carbuncle", posed_boxes(re.sub(r'parts\.addOrReplaceChild\("(segment|tip)"[^;]+;', "", host))
    yield "exile_legends", "rhev_boul", posed_boxes(read("exile_legends", "emporium/RhevModel"))

    # The market beast's three pairs of limbs share offsets and alternate
    # the two shoulder textures. Expand the static loop, never execute Java.
    beast = read("exile_legends", "emporium/MeatboyModel")
    sides = re.search(r'for \(int s : new int\[\]\{-1,1\}\) \{(.*?)\n        \}', beast, re.S)
    limbs = []
    for side in (-1, 1):
        code = sides[1].replace("s<0 ? 0 : 32", "0" if side < 0 else "32")
        limbs.append(re.sub(r"\bs\*(\d+)", lambda m: str(side * int(m[1])), code))
    yield "exile_legends", "meatboy", posed_boxes(beast.replace(sides[0], "\n".join(limbs)))
