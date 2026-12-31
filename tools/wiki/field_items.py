"""Bind abbreviated Field Guide step captions to the item shown in that edition.

An illustration by itself cannot identify a step. Many verbs and concepts
use an item as a symbol. Use the caption together with the named illustration.
"""
from html import unescape
import re

# The final nine characters of each illustration filename are a content hash.
STEP = re.compile(r'<img class="fg-pixel" [^>]*?src="field/icon-([^"]+)-\w{9}\.png"[^>]*>'
                  r'<div><b>(.*?)</b><small>(.*?)</small></div>', re.S)
MATERIAL = {
    ("Amethyst", "amethyst-shard"): "minecraft:amethyst_shard",
    ("Book", "book"): "minecraft:book",
    ("Charcoal", "charcoal"): "minecraft:charcoal",
    ("Clock", "clock-00"): "minecraft:clock",
    ("Coal", "coal"): "minecraft:coal",
    ("Leather", "leather"): "minecraft:leather",
    ("Stone", "stone"): "minecraft:stone",
    ("Sugar", "sugar"): "minecraft:sugar",
    ("Anvil", "anvil-top"): "tconstruct:tinkers_anvil",
    ("Door", "iron-door-top"): "minecraft:iron_door",
    ("Cloud", "bunny-hoppers"): "quark:bottled_cloud",
    ("Bucket", "coal"): "exile_core:loader_bucket",
    ("Bin", "barrel-top"): "exile_core:nullium_bin",
    ("Cask", "gorging-cask"): "exile_frontier:gorging_cask",
    ("Lure", "falconers-lure"): "exile_frontier:falconers_lure",
    ("Loom", "loom-front"): "chipped:loom_table",
    ("Loom", "string"): "chipped:loom_table",
    ("One Cord", "string"): "minecraft:string",
    ("Salt", "sea-salt"): "chemlib:sodium_chloride_dust",
    ("Comparator", "comparator"): "create:stockpile_switch",
    ("Wrench", "create-wrench"): "create:wrench",
    ("2 Cogwheels", "create-b-cogwheel"): "create:cogwheel",
    ("Shaft", "create-b-gantry-shaft"): "create:gantry_shaft",
    ("Rope", "exile-wilderness-b-sea-oyster-rope-0"): "exile_wilderness:oyster_rope",
    ("Sigil", "sigil-mending"): "exile_core:sigil_mending",
    ("Wire", "red-wire"): "minetorio:red_wire",
    ("Log", "oak-log"): "minecraft:oak_log",
    ("Arrows", "arrow"): "tconstruct:arrow",
    ("Water", "water-bucket"): "minecraft:water_bucket",
}


def bind_steps(links, markup: str) -> str:
    """Keep one linked icon in the reserved step column, preserving any explicit links."""
    def step(match):
        art, label, note = match.groups()
        if "<" in label:
            return match[0]
        key = re.sub(r"^(?:minecraft-)?[bi]-", "", art)
        target = links.ids.get(MATERIAL.get((unescape(label), key), ""))
        if not target or not target.icon:
            return match[0]
        return f'<div class="step-item"><b>{links.inline(target, label)}</b><small>{note}</small></div>'
    return STEP.sub(step, markup)


def share_icons(markup: str) -> str:
    """An ordinary prose match can also decorate a complete caption."""
    def step(match):
        _, label, note = match.groups()
        if "<img " in label and "<a " in label:
            return f'<div class="step-item"><b>{label}</b><small>{note}</small></div>'
        return match[0]
    return STEP.sub(step, markup)
