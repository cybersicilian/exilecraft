"""Inventory-only resources that don't live at textures/item/<registry path>.

The model, fluid descriptor or registered drink is authoritative. A similarly
named texture from another namespace is not evidence of a replacement item.
"""
from __future__ import annotations

from pathlib import Path
import json
import re
import zipfile

import icons


def spawn_egg(rid: str, textures: dict, models: dict, palette: dict) -> dict | None:
    """Use an entity's dedicated item art or its registered egg colors.

    Each palette row binds the entity ID to a specific item model and the
    base and spot RGB values from its SpawnEggItem registration, in that order.
    Never tint a replacement model or borrow colors from another creature.
    """
    ns, _, name = rid.partition(":")
    for path in (f"spawn_egg/{name}", f"{name}_spawn_egg", f"spawn_egg_{name}"):
        texture = f"{ns}:item/{path}"
        if texture in textures:
            return {"i": texture}
    if row := palette.get(rid):
        model = models.get(f"{ns}:item/{row['model']}", {})
        layers = ["minecraft:item/spawn_egg", "minecraft:item/spawn_egg_overlay"]
        if (model.get("parent") in ("minecraft:item/template_spawn_egg", "item/template_spawn_egg")
                and all(key in textures for key in layers)):
            return {"l": layers, "tints": [int(c[1:], 16) for c in row["colors"]]}
    return None


def still(spec: dict, textures: dict) -> dict | None:
    path = spec.get("still")
    if not path or path not in textures:
        return None
    color = str(spec.get("color", "")).lstrip("#")
    if re.fullmatch(r"(?:[\da-fA-F]{2})?[\da-fA-F]{6}", color):
        return {"i": path, "tint": int(color[-6:], 16)}
    return {"i": path}


def fluid_texture(rid: str, textures: dict) -> dict:
    namespace, _, name = rid.partition(":")
    for folder in ("block", "block/fluid", "block/fluids", "fluid"):
        key = f"{namespace}:{folder}/{name}_still"
        if key in textures:
            return {"still": key}
    return {}


def masks(folder: Path, textures: dict) -> None:
    """Load the loader's bucket stencils and milk base from the verified inputs."""
    jar = folder / "wiki/neoforge.jar"
    if not jar.is_file():
        return
    with zipfile.ZipFile(jar) as archive:
        for name in ("item/mask/bucket_fluid", "item/mask/bucket_fluid_drip", "block/milk_still"):
            filename = f"assets/neoforge/textures/{name}.png"
            if filename in archive.namelist():
                textures["neoforge:" + name] = archive.read(filename)


def skin_overlay(base: str, overlay: str, textures: dict, *, eye_mask: str | None = None) -> str:
    """Preserve the skin's atlas dimensions and the separate emissive eye pass."""
    sources = {"base": base, "overlay": overlay}
    if eye_mask:
        sources["eye_mask"] = eye_mask
    key = "wiki:skin/" + icons.key(sources)
    if key in textures:
        return key
    layers = []
    for name in sources.values():
        if name not in textures:
            return base
        src = textures[name]
        image = icons.decode(src if isinstance(src, bytes) else src.read_bytes())
        if not image:
            return base
        if name == eye_mask:
            # A black pixel in the eyes shader emits no light, even when opaque.
            rgba = image[2]
            for pos in range(0, len(rgba), 4):
                if not any(rgba[pos:pos + 3]):
                    rgba[pos + 3] = 0
        layers.append(image)
    textures[key] = icons.encode(icons.layered(layers, atlas=True))
    return key


def bucket(model: dict, fluid: dict, textures: dict) -> dict | None:
    """Project a fluid's still through the same mask as a dynamic bucket model."""
    spec = still(fluid, textures)
    if not spec:
        return None
    parent = model.get("parent")
    base = "minecraft:item/bucket"
    mask = "neoforge:item/mask/bucket_fluid" + ("_drip" if parent == "neoforge:item/bucket_drip" else "")
    if base not in textures or mask not in textures:
        return spec
    key = "wiki:bucket/" + icons.key({"model": parent, "fluid": spec})
    if key not in textures:
        def image(path):
            src = textures[path]
            return icons.decode(src if isinstance(src, bytes) else src.read_bytes())
        shape, liquid = image(mask), image(spec["i"])
        if not shape or not liquid:
            return spec
        w, h, stencil = shape
        tw, th, pixels = icons.tint(liquid, spec.get("tint"))
        overlay = bytearray(w * h * 4)
        for y in range(h):
            for x in range(w):
                dest = (y*w + x) * 4
                pos = (y * min(th, tw) // h * tw + x * tw // w) * 4
                overlay[dest:dest + 3] = pixels[pos:pos + 3]
                overlay[dest + 3] = pixels[pos + 3] * stencil[dest + 3] // 255
        textures[key] = icons.encode((w, h, overlay))
    return {"l": [base, key]}


def brews(directories: list[Path]) -> dict[str, list[str]]:
    """Beverage definitions bind a liquid ID to the item served in game."""
    items: dict[str, list[str]] = {}
    for folder in directories:
        for file in sorted(folder.glob("*.json")):
            for item, row in json.loads(file.read_text(encoding="utf-8")).items():
                if isinstance(row, dict) and (value := row.get("fluid")) and item != value:
                    items.setdefault(value, []).append(item)
    return items


def inventory_texture(rid: str, textures: dict) -> dict | None:
    """Exact named assets and the inventory faces of formed installations."""
    ns, _, name = rid.removeprefix("modifier:").partition(":")
    candidates = [f"{ns}:gui/modifiers/{name}"]
    if ns == "exile_tinkers":
        if f"{ns}:gui/modifiers/celestial_{name}" in textures:
            candidates.append("celestisynth:item/" + name)
        if name == "spectralibur":
            candidates.append("species:item/spectralibur_small_0")
    if ns == "exile_core":
        candidates.extend(f"exile_core:formed/{family}/face_{name}" for family in ("hearth", "mill", "foundry", "star"))
        candidates.append(f"exile_core:gui/room_emblem/{name}")
        if name.endswith("palm_leaves"):
            candidates.append("exile_core:block/" + name.removesuffix("_leaves") + "_frond")
    for texture in candidates:
        if texture in textures:
            return {"i": texture}
    return None


def material_samples(recipes, members, registered) -> dict[str, str]:
    """Find a registered example of a tool material in the active data pack.

    Melting a part names a material type, not a particular item. Prefer
    the canonical one-unit form, such as an ingot or a slime crystal.
    """
    choices = {}
    for row in recipes:
        if row.get("type") != "tconstruct:material":
            continue
        key, part = row.get("material"), row.get("ingredient")
        if not isinstance(key, str) or not isinstance(part, dict):
            continue
        ids = members(part["tag"]) if part.get("tag") else [part.get("item")]
        for rid in ids:
            if rid and registered(rid):
                rank = (row.get("value", 1) != row.get("needed", 1), rid)
                if key not in choices or rank < choices[key]:
                    choices[key] = rank
    return {name: result[1] for name, result in choices.items()}
