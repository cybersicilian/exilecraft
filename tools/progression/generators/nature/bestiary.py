#!/usr/bin/env python3
"""Bestiary pages for Bok's Banging Butterflies (#362), one per species, from tools/guides/butterflies.json.

    python3 tools/progression/generators/nature/bestiary.py [--check]

Lines are written from the species data (type, hours, flower, rarity, traits), so a Bok's update that refreshes
butterflies.json (gen_bug_bible.py --from-jar) refreshes the pages. Habitat keys become biome tags; a variant with no
habitat of its own lives where its species does. Acts follow the nature ledger's butterflies row: every species at
act 0, except the lava moth (the Nether, Act 4) and the obsidian butterfly (the End, Act 8).
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.abspath(os.path.join(HERE, "../..")))
from bestiary_pages import ROOT, Species, Table, cli  # noqa: E402

SOURCE = os.path.join(ROOT, "tools/guides/butterflies.json")
HABITAT = {"forests": "#minecraft:is_forest", "plains": "#c:is_plains", "jungles": "#minecraft:is_jungle",
           "wetlands": "#c:is_swamp", "savannas": "#minecraft:is_savanna", "villages": "#minecraft:village",
           "hills": "#minecraft:is_hill", "plateaus": "#c:is_plateau", "ice": "#c:is_icy",
           "nether": "minecraft:the_nether", "end": "minecraft:the_end"}
NO_HABITAT = {"light": ["minecraft:overworld"], "peacemaker": ["minecraft:overworld"]}  # Bok's spawns these in code: peacemakers come from the lairs it places under every overworld biome (butterflies:peacemaker_lair) and latch onto villagers, illagers, witches and cows anywhere
ACTS = {"lava": 4, "obsidian": 8}
PLACES = {"nether": "the Nether", "end": "the End", "ice": "snow and ice", "villages": "villages", "wetlands": "wetlands"}
WHEN = {"diurnal": "by day", "nocturnal": "by night", "crepuscular": "at dusk", "cathemeral": "at any hour"}
TRAITS = {"silk": "its cocoon spins silk", "hummingbird": "it hovers at flowers like a hummingbird",
          "glow": "it glows", "poisonous": "it is poisonous to eat", "inedible": "birds leave it alone",
          "christmassy": "it has midwinter colours", "mimicry": "it looks like a poisonous kind",
          "catfriend": "cats follow it", "mothwanderer": "it wanders far",
          "icy": "it freezes what it touches", "lava": "it burns an ordinary net",
          "tough": "it is hard to kill", "peacemaker": "it ends fights around it",
          "fearless": "it does not flee"}


def flower(food) -> str:
    path = (food or "minecraft:none").split(":", 1)[1]
    return {"none": "", "sweet_berry_bush": "sweet berries"}.get(path, path.replace("_", " "))


def joined(words: list[str]) -> str:
    return " and ".join(words) if len(words) < 3 else ", ".join(words[:-1]) + " and " + words[-1]


def lines(s: dict, keys: list[str]) -> tuple[str, str]:
    kind = {"butterfly": "butterfly", "moth": "moth"}.get(s["type"], "insect")
    article = "An" if s["rarity"] == "uncommon" else "A"
    lore = f"{article} {s['rarity']} {kind} of {joined([PLACES.get(k, k) for k in keys]) or 'many places'}."
    traits = [TRAITS.get(t, t) for t in s["traits"]]
    if traits:
        lore = lore[:-1] + "; " + ", and ".join(traits) + "."
    food = flower(s["food"])
    behaviour = f"Flies {WHEN.get(s['when'], 'by day')}" + (f" and feeds on {food}" if food else "") + \
                ". Can be caught in a net or a jar."
    # The displayed study page covers all forms. Keep variant hours and ranges visible.
    if s["id"] == "peacock-pansy-dry":
        lore = "A common butterfly of plains. Look for the dry form in savannas and the wet form in wetlands."
    if s["id"] == "spongy":
        behaviour = "Females fly at dusk and males fly by night. Both feed on budding orange tulips. Can be caught in a net or a jar."
    if s["id"] == "spongymale":
        behaviour = behaviour.replace("bud orange tulip", "budding orange tulips")
    return lore, behaviour


def table() -> Table:
    with open(SOURCE, encoding="utf-8") as f:
        rows = json.load(f)["species"]
    homes = {s["id"]: s["habitats"] for s in rows if s["habitats"]}
    species = []
    for s in rows:
        kin = max(homes, key=lambda b: len(os.path.commonprefix([b, s["id"]])))  # the nearest-named species
        keys = s["habitats"] or (homes[kin] if s["variant"] else [])
        habitat = [HABITAT[k] for k in keys] or NO_HABITAT.get(s["id"], ["minecraft:overworld"])
        lore, behaviour = lines(s, keys)
        species.append(Species(f"butterflies:{s['id']}", "critter", ACTS.get(s["id"], 0), tuple(habitat), lore, behaviour))
    return Table(species, lambda _: False, frozenset({"butterflies"}), "butterflies bestiary")


if __name__ == "__main__":
    cli(table)
