"""Read the game appearance kit for specialists without prebaked wiki faces."""
from __future__ import annotations

import json
import random

import icons


class Residents:
    """Mirror LookKit's layer order as in tools/skins/folk_sheet.py, using the wiki PNG reader."""
    def __init__(self, roots):
        self.people, self.tones, self.parts, self.colors = {}, {}, {}, {}
        self.casting, self.roles = {}, {}
        self.slots = []
        self.iris = ""
        for _, resource in roots:
            assets = resource / "assets"
            for file in sorted(assets.glob("*/exile_looks/*.json")):
                data = json.loads(file.read_text(encoding="utf-8"))
                self.people.update(data.get("people", {}))
                self.casting.update(data.get("casting", {}))
                self.roles.update(data.get("roles", {}))
            for file in sorted(assets.glob("*/exile_appearance/*.json")):
                kit = json.loads(file.read_text(encoding="utf-8"))
                self.parts.update(((p["slot"], p["id"]), p) for p in kit.get("parts", []))
                self.tones.update((t["id"], t) for t in kit.get("tones", []))
                self.slots.extend(kit.get("slots", []))
                for palette, values in kit.get("palettes", {}).items():
                    self.colors.update(((palette, c["id"]), c["tint"]) for c in values)
                self.iris = kit.get("iris", self.iris)
        self.slots.sort(key=lambda slot: slot["z"])

    def sample(self, key: str, slim: bool, role: str) -> dict | None:
        """UUID-cast humans have no fixed portrait. Draw one stable example
        from the game's weights using the same choices as folk_sheet.cast.
        A wiki example never stands in for a specialist's named preset.
        """
        if not self.casting or not self.tones:
            return None
        rng = random.Random(key)
        cast, gender = self.casting, "female" if slim else "male"

        def weight(entry):
            return entry.get(gender, entry.get("weight", 1))

        def pick(weights):
            return rng.choices(list(weights), list(weights.values()) if any(weights.values()) else None)[0]

        # Only skin layers which can affect the face enter the portrait.
        chosen = {}
        for slot in self.slots:
            name = slot["id"]
            rule = cast["slots"].get(name)
            chance = weight(rule) if rule else slot.get("slender" if slim else "broad", 0)
            if not chance or rng.randrange(100) >= chance:
                continue
            parts = [part for (group, part), data in self.parts.items() if group == name and not data.get("species")]
            if not parts:
                continue
            pool = (rule or {}).get("parts", {})
            ident = pick({part: weight(pool[part]) if part in pool else 0 for part in parts})
            choice = chosen[name] = {"part": ident}
            palette = slot.get("palette")
            if palette and ((rule or {}).get("colours") or not slot.get("follows")):
                colors = (rule or {}).get("colours") or {c: 1 for group, c in self.colors if group == palette}
                if colors:
                    choice["colour"] = pick(colors)
        look = {"tone": pick(cast["tones"]), "eyes": pick(cast["eyes"]), "picks": chosen}
        hats = self.roles.get(role, {}).get("wears", {}).get("head", [])
        hat = rng.choices(hats, [weight(h) for h in hats])[0] if hats else {}
        return {"look": look, "wears": {"head": [hat] if "layers" in hat else []}}

    def face(self, resident: str, slim: bool, textures: dict, role: str = "") -> bytes | None:
        person = self.people.get(resident) or self.sample(resident, slim, role)
        if not person:
            return None
        look = person["look"]
        tone = self.tones[look["tone"]]
        eyes = look["eyes"] if look["eyes"] in tone["eyes"] else tone["eyes"][0]
        body = tone["body"].format(eyes=eyes, sex="female" if slim else "male")
        layers = [(body, None)]
        if eyes != look["eyes"]:
            layers.append((self.iris, self.colors["eyes", look["eyes"]]))
        picks = look["picks"]
        for slot in self.slots:
            if not (pick := picks.get(slot["id"])):
                continue
            part = self.parts[slot["id"], pick["part"]]
            ident = pick.get("colour") or picks.get(slot.get("follows"), {}).get("colour")
            color = self.colors.get((slot.get("palette"), ident), tone["light"])
            for layer in part["layers"]:
                tint = layer.get("tint", "none")
                path = layer.get("slim", layer["texture"]) if slim else layer["texture"]
                layers.append((path, {"none": None, "tone": tone["light"], "colour": color}.get(tint, tint)))
        for hat in person.get("wears", {}).get("head", []):
            for layer in hat["layers"]:
                tint = layer.get("tint", "")
                layers.append((layer["texture"], tint if tint.startswith("#") else None))
        images = []
        for path, tint in layers:
            key = path.replace(":textures/", ":").removesuffix(".png")
            source = textures.get(key)
            if not source:
                return None
            img = icons.decode(source if isinstance(source, bytes) else source.read_bytes())
            if not img:
                return None
            if tint:
                # The look kit truncates channel products (skin_kit.tint).
                pixels = img[2]
                rgb = bytes.fromhex(tint.lstrip("#"))
                for channel, value in enumerate(rgb[:3]):
                    pixels[channel::4] = bytes(c * value // 255 for c in pixels[channel::4])
            images.append(img)
        return icons.encode(icons.layered(images))
