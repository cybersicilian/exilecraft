#!/usr/bin/env python3
"""The mobs Apotheosis may make elites of, beyond its own vanilla list (Ian, 2026-12-12: "make sure mobs can have the
Apotheosis modifiers").

Apotheosis 8 names its elites' hosts by entity type, and its own elites name only vanilla mobs, so the pack's own
mobs (Exile Frontier, Exile SCP, Legends' wanderer, MineTorio's biters) and the other mods' monsters could never be
elites. Exile Core's elite data/exile_core/apothic_elites/hardened.json names the entity tag this writes:

    mods/exile-core/src/main/resources/data/exile_core/tags/entity_type/apothic_elite_hosts.json

Hosts are every creature with a role in docs/progression/balance/mob_roles.json (the bestiary's hostile non-bosses)
except vanilla's (Apotheosis's own elites cover them), the swarm role (fodder, not elites) and SKIP below. Entries are
optional, so a mod that leaves the pack drops out quietly. An elite also takes a verb from the variant table's
apothic row (Core variant/ApothicVerbs).

    python3 tools/progression/apothic_hosts.py [--check]

--check writes nothing and exits 1 when the tag is stale.
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ROLES = ROOT / "docs/progression/balance/mob_roles.json"
OUT = ROOT / "mods/exile-core/src/main/resources/data/exile_core/tags/entity_type/apothic_elite_hosts.json"
# Boss parts and summons that carry a role for budgets but are never met on their own.
SKIP = {"exile_frontier:orrery_planet", "exile_frontier:tolling_bell", "exile_frontier:shardling",
        "exile_frontier:bailey_clamp", "exile_frontier:gleamlet", "exile_frontier:merlin", "exile_frontier:plate_louse",
        "exile_frontier:rigger", "exile_frontier:spent_iteration", "draconicevolution:guardian_wither",
        "terramity:royal_gnome", "terramity:stygian_soul"}
GONE = {"ars_nouveau"}  # removed from the pack (pack/ROSTER.md)
# Non-boss pack monsters outside mob_roles.json that should still be eligible as Apothic elites (#3425).
EXTRA_HOSTS = (
    "exile_frontier:amp_eel",
    "exile_frontier:surveyor",
    "exile_frontier:arc_stalker",
    "exile_frontier:spire_raider",
    "exile_frontier:sparkcur",
    "exile_frontier:stormhound",
    "exile_frontier:coilgnaw",
    "exile_frontier:glint_hunter",
    "exile_frontier:mirror_raider",
    "exile_frontier:kiln_stalker",
    "exile_frontier:slag_raider",
    "exile_frontier:pendulum_stalker",
    "exile_frontier:gear_raider",
    "exile_wilderness:larvikite_elemental",
    "exile_wilderness:larvikite_golem",
    "exile_wilderness:hoplite",
    "exile_wilderness:gorgon",
    "exile_legends:magpie",
    "exile_legends:former_self",
    "exile_scp:stalker",
)


def hosts():
    roles = json.loads(ROLES.read_text())["roles"]
    seen = set()
    for mob, row in sorted(roles.items()):
        role = row if isinstance(row, str) else row.get("role")
        ns = mob.split(":")[0]
        if ns == "minecraft" or ns in GONE or mob in SKIP or role == "swarm":
            continue
        seen.add(mob)
    seen.update(EXTRA_HOSTS)
    return [{"id": mob, "required": False} for mob in sorted(seen)]


def main():
    text = json.dumps({"replace": False, "values": hosts()}, indent=2) + "\n"
    if "--check" in sys.argv:
        if not OUT.exists() or OUT.read_text() != text:
            print(f"{OUT.relative_to(ROOT)} is stale: run tools/progression/apothic_hosts.py")
            return 1
        return 0
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text)
    print(f"wrote {len(json.loads(text)['values'])} hosts to {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
