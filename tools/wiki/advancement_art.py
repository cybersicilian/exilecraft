"""Inventory artwork for Ledger entries, including items without public item pages."""
from __future__ import annotations

from advancements import Atlas
from views import Site

# An incomplete jar download must still leave a pictogram in the tree. These
# are the Ledger's own skill badges and ship in the repository with the map.
BADGES = {
    "landfall": "survivor", "tolling_ring": "smithing", "shards_and_steam": "engineering",
    "first_spark": "engineering", "foundry_keeper": "smithing", "slag_regent": "firemaking",
    "warden": "mining", "wither": "combat", "ender_dragon": "combat",
    "above_the_sky": "exploration", "hollow_star": "magic", "critters": "husbandry",
    "spellcraft": "channeling", "commons": "bartering", "botany": "foraging",
    "kitchen": "cooking", "fields": "farming", "dark_arts": "magic", "glyphcraft": "arcana",
    "library": "scholar", "apiary": "husbandry",
}


def collect(data, sprite_for, look_sprite, use):
    """Register the exact display stacks before the build discards unused textures.

    A page can be absent, grouped with variants, or show the mob instead of its
    catch. Never replace the page's own portrait or publish a hidden item page.
    """
    site = Site(data, lambda spec: None)
    atlas = Atlas(site)
    specs = {}
    for node in atlas.nodes.values():
        item = node["display"]["icon"]["id"]
        if item in specs:
            continue
        spec = sprite_for(item) or look_sprite(item) or site.info(item)["sp"]
        if item == "draconicevolution:chaos_shard" and not spec:
            # The OBJ shard uses this crystal, which the block model reader cannot draw.
            spec = {"i": "draconicevolution:item/chaos_crystal"}
        if spec:
            specs[item] = spec
            use(spec)
    for root in atlas.tabs:
        tab = root.split(":")[1].split("/")[0]
        badge = BADGES.get(tab, tab)
        specs[root] = {"i": "exile_core:gui/sprites/ledger/skill/" + badge}
        use(specs[root])
    return specs
