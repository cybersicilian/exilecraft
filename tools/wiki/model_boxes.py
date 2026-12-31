"""Read literal Java model layers into the existing textured bone renderer.

Only the CubeListBuilder and PartPose subset used by the wiki's local client
sources is accepted. No Java is executed. Reject incomplete layers instead of
silently drawing disconnected appendages or a section of the texture atlas.
"""
from __future__ import annotations

import math
import re

CHILD = re.compile(
    r'(?:(?:PartDefinition|var) (\w+) = )?(\w+)\.addOrReplaceChild\(([^,]+),\s*'
    r'([^;]+?),\s*PartPose\.(ZERO|offset(?:AndRotation)?\([^)]+\))\);')
BOX = re.compile(r"\.texOffs\(([^)]+)\)(\.mirror\(\))?\.addBox\(([^()]+?)(?:, new CubeDeformation\(([^)]+)\))?\)")


def arguments(raw: str) -> list[float]:
    return [float(v.strip().rstrip("Ff")) for v in raw.split(",")]


def layer(source: str, width: int, height: int) -> dict:
    """Read a single layer. Origins are relative in Java and absolute in Bedrock."""
    source = " ".join(source.replace("mesh.getRoot()", "root").split()).replace(") .", ").")
    parts = {"root": ([0, 0, 0], ""), "parts": ([0, 0, 0], "")}
    for root in re.findall(r"(?:var|PartDefinition) (\w+) = root;", source):
        parts[root] = parts["root"]
    bones = []
    count = 0
    for part in CHILD.finditer(source):
        var, parent, _, builder, pose = part.groups()
        pivot, parent_name = parts[parent]
        coords = [] if pose == "ZERO" else arguments(pose.partition("(")[2][:-1])
        if len(coords) not in (0, 3, 6):
            raise ValueError(pose)
        dx, dy, dz, rx, ry, rz = (coords + [0] * 6)[:6]
        x, y, z = pivot[0] + dx, pivot[1] + dy, pivot[2] + dz
        name = "part" + str(len(bones))
        if var:
            parts[var] = ([x, y, z], name)
        cubes = []
        for uv, mirror, dims, inflate in BOX.findall(builder):
            a, b, c, w, h, d = arguments(dims)
            cubes.append({"origin": [x + a, 24 - y - b - h, z + c], "size": [w, h, d],
                          "uv": arguments(uv), "mirror": bool(mirror)})
            if inflate:
                cubes[-1]["inflate"] = arguments(inflate)[0]
            count += 1
        bones.append({"name": name, "parent": parent_name, "pivot": [x, 24 - y, z],
                      "rotation": [math.degrees(n) for n in (-rx, ry, -rz)], "cubes": cubes})
    if not count or count != source.count(".addBox(") or len(bones) != source.count(".addOrReplaceChild("):
        raise ValueError(f"Unsupported geometry in {source[:72]}")
    desc = {"texture_width": width, "texture_height": height}
    return {"minecraft:geometry": [{"description": desc, "bones": bones}]}


def posed_boxes(source: str) -> dict:
    """One static client layer with optional repeated parts at explicit offsets."""
    mesh = re.search(r"(?:MeshDefinition|var) \w+ = new MeshDefinition\(\);(.*?)"
                     r"return LayerDefinition\.create\(mesh,\s*(\d+),\s*(\d+)\)", source, re.S)
    if not mesh:
        raise ValueError("Missing static model layer and sheet size")
    body, w, h = mesh.groups()
    body = body.replace("(float) (Math.PI / 2)", str(math.pi / 2))
    body = body.replace("(float) (-Math.PI / 2)", str(-math.pi / 2)).replace("(float) Math.PI", str(math.pi))
    body = re.sub(r"//[^\n]*", "", body)
    for name, values in re.findall(r"float\[\]\[\] (\w+) = \{([^;]+)\};", body):
        offsets = re.findall(r"\{([^}]+)\}", values)
        loop = re.search(r"\w+\.addOrReplaceChild\([^;]*" + name + r"\[i\][^;]+;", body)
        if not loop:
            continue
        lengths = re.search(r"int\[\] lengths = \{([^}]+)\}", body)
        copies = []
        for i, row in enumerate(offsets):
            step = loop[0].replace("i * 2", str(2 * i))
            if lengths:
                step = step.replace("lengths[i]", lengths[1].split(",")[i].strip())
            for j, value in enumerate(row.split(",")):
                step = step.replace(f"{name}[i][{j}]", value.strip())
            copies.append(step)
        body = body.replace(loop[0], "\n".join(copies))
    return layer(body, int(w), int(h))
