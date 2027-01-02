"""Link current Ledger objectives to builds, including older Field Guide editions."""
from __future__ import annotations

from collections import defaultdict
from typing import TYPE_CHECKING

if TYPE_CHECKING:
    from construction_pages import ConstructionPages
    from fieldguide import FieldGuide

# The Field Guide has stable entry IDs. Names change by edition (Gravel Riddle
# became Sifter), and a fitting or stock list may never name its host.
HOSTS = {
    "arrastra": "G060", "rocker_box": "G061",
    "gravel_riddle": "E037 E020 E022 E024", "glazing_lehr": "E039", "pulp_beater": "E041",
    "ballast_breaker": "E043", "cinder_bath": "E045 E023", "quartz_splitter": "E047",
    "soul_winnower": "E049", "relay_stripper": "E051", "soul_condenser": "E053",
    "charge_retort": "E055", "descent_rig": "E057", "horizon_scope": "E059",
    "pearl_recovery": "E061", "void_anchor": "E063", "vacuum_freezer": "E065",
    "ember_chimney": "E067", "escapement_mill": "E069", "prism_veil": "E086",
    "starfire_temper": "E100", "storm_ground": "E110",
    "great_cauldron": "E029", "machine_shop": "E030", "gas_wash_plant": "E031",
    "windmill": "E032", "fish_weir": "E033", "greenhouse": "G163 E034",
    "kiln": "G049 E035 G224", "storehouse": "G088 E036", "bloomery": "G167 G051",
    "trip_hammer_forge": "G168", "curing_chamber": "G133 G019", "factory_hall": "G067",
    "cloning_vat": "G271", "teleporter_pad": "G284", "deep_bore": "E137",
    "hbm:rbmk": "G141 G142 G143 G144", "catalytic_plant": "E133 E021",
    "heartblood_circle": "E156 U010", "power_loom": "G046 G160", "grand_assembly": "G025",
}
SECTIONS = {"plant": "catalytic_plant", "rites": "heartblood_circle", "cairn": "heartblood_circle"}
# Specific objectives for construction techniques and native installations.
STEPS = {
    "exile_core:landfall/sifter_mesh": "E013 E014",
    "exile_core:landfall/sifter_frame": "E020 E013 E014",
    "exile_core:engineering/blueprint": "E018 E015 E016 E017 E019",
    "exile_frontier:wither/machine_core": "E025 E026 E027 E028 E029",
    "exile_frontier:tolling_ring/night_bells": "E155",
    "exile_frontier:ender_dragon/beacon": "E165",
    "exile_core:botany/gaia": "E167",
    "exile_frontier:ender_dragon/fusion": "G145 G146",
    "exile_frontier:ender_dragon/energy_core": "G147 U006",
    "exile_frontier:hollow_star/stellar_cannon": "G194",
    "exile_frontier:hollow_star/cannon_frame": "G194",
    "exile_frontier:hollow_star/lens": "G194",
    "exile_frontier:hollow_star/cannon_fired": "G194",
    "exile_frontier:hollow_star/draconic_reactor": "G150",
}


def connect(plans: ConstructionPages, book: FieldGuide) -> None:
    """Use the same filtered goals and current plan URLs as the construction pages."""
    atlas = plans.atlas
    goals: dict[str, dict[str, None]] = defaultdict(dict)
    builds: dict[str, dict[str, None]] = defaultdict(dict)

    def bind(key: str, family: str, *, primary: bool = False) -> None:
        host = family if ":" in family else "exile_core:" + family
        if host not in plans.families:
            raise ValueError(f"Unknown Field Guide build {host} for {key}")
        builds[key][host] = None
        for step in plans.steps[host]:
            if step != atlas.roots[step]:
                goals[key][step] = None
                if primary:
                    atlas.walkthroughs[step] = book.item(key)

    # The first entry is the primary walkthrough for the return trip.
    for family, keys in HOSTS.items():
        primary, *related = keys.split()
        bind(primary, family, primary=True)
        for key in related:
            bind(key, family)
    # Fortifications share controllers. Match the exact block used to inspect
    # each post, not the ammunition supply or the advancement's display icon.
    controls = {item: row["id"] for row in book.current if row["section"] == "town"
                for item in row.get("targets", [])}
    for host, layouts in plans.families.items():
        if not host.startswith("exile_core:fortifications/"):
            continue
        for layout in layouts:
            if key := controls.get(layout["choices"][layout["ctrl"]]):
                bind(key, host, primary=True)

    # Specific steps can return to a more precise guide than the whole family.
    for step, keys in STEPS.items():
        if step in atlas.nodes:
            atlas.walkthroughs[step] = book.item(keys.split()[0])
            for key in keys.split():
                goals[key][step] = None
    for row in book.contents:
        if family := SECTIONS.get(row["section"]):
            bind(row["id"], family)

    for row in book.contents:
        key = row["id"]
        current = row.get("newer", key)
        if hosts := builds.get(current):
            book.build_plans[key] = " · ".join(map(plans.plan_link, hosts))
        if steps := goals.get(current):
            book.advancements[key] = tuple(map(plans.step_link, steps))
