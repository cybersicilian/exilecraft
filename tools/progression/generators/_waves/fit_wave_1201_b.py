#!/usr/bin/env python3
"""Fit mod wave 1201-b (two mods Ian listed, 1 Dec 2026). Safe to re-run; needs no content index.

    python3 -I tools/progression/generators/_waves/fit_wave_1201_b.py

The calls are in docs/progression/design-calls-mod-wave-1201-b.md. In short:
  - Cosy Critters & Creepy Crawlies (`cosycritters`, client only) is ambience made of particles, not mobs: birds that
    flock over forests and scatter when something moves near them, moths that circle a light left open to the sky,
    and tiny spiders that crawl out of cobwebs. Its verb is the tell: each one gives away something nearby (a mob or
    player moving under the canopy, an exposed light, a web). Nothing spawns on the server, so there is nothing to
    catch, kill, name in the Systema or drop: the critters you collect stay Bok's, Critters and Companions' and the
    other fauna mods'. The Hat Man stays off; birds are capped at 32 (default 50) for the fps budget.
  - Goety: Awaken has no NeoForge 1.21.1 build (Forge 1.20.1 only, built on Goety 2.5.x), so it is not added. It is a
    port candidate, with its fit sketched in the calls doc and the port in #1461.

Writes the client config, the fauna ledger rows, the fauna matrix exclusion, and fit_wave_1201_b.json beside this
file (every file written, for staging by path).
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as w  # noqa: E402

NS = "cosycritters"
REPORT = os.path.join(HERE, "fit_wave_1201_b.json")
CONFIG = os.path.join(w.ROOT, "pack/config/cosycritters.json")
CALLS = "docs/progression/design-calls-mod-wave-1201-b.md"
CHECK = "#1460"

# Only the top-level switches are written. The mod reads its config with Gson into a ConfigData built by its no-arg
# constructor, so every field left out (the bird flocking block, the biome and block lists) keeps the mod's default.
SETTINGS = {
    "configVersion": 1,
    "maxBirds": 32,       # default 50: the look pass's particle budget (#36), as Particle Rain's cap
    "maxMoths": 8,
    "maxSpiders": 16,
    "spawnHatman": False,  # the sleep-paralysis easter egg: off, its own default (Exile: SCP owns the horror)
    "spawnBird": True,
    "spawnMoth": True,
    "spawnSpider": True,
}

ROWS = [
    ("birds", "Birds (ambient flocks)", "Forests, taiga and jungle (#c:is_forest, #c:is_taiga, #c:is_jungle); they "
     "land on leaves", "keep", "config",
     "Keep. Verb: the canopy's tell. Flocks scatter when a mob, player, vehicle or arrow comes within 10 blocks, so a "
     "burst of birds gives away movement under the trees (a road for stealth and hunting, not a mechanic). Client "
     "particles: not mobs, nothing to catch, kill or name. Capped at 32 (default 50) for the fps budget"),
    ("moths", "Moths (ambient)", "Any light-emitting block open to the sky, at night", "keep", "none",
     "Keep. Verb: the light's tell. Moths circle an exposed light, so a lit window or torch shows from afar. Client "
     "particles, not the catchable moths (Aquamirae's golden moth, Alex's Caves' gloomoth stay the jar critters)"),
    ("spiders", "Tiny spiders (ambient)", "Cobwebs: they crawl out along walls, floors and ceilings", "keep", "none",
     "Keep. Verb: the web's tell. A web nearby shows by its spiders before you walk into it. Client particles; the "
     "collectable spider stays Critters and Companions' jumping spider"),
    ("hat_man", "The Hat Man", "None", "cut", "config",
     "Off (the mod's own default). A sleep-paralysis jump scare with no verb; the pack's horror is Exile: SCP's"),
]


def rows():
    out = []
    for key, name, gate, change, mech, notes in ROWS:
        out.append(w.row(NS, f"mechanic:{NS}:{key}", name, "mechanic", 0 if change == "keep" else "-", gate,
                         change=change, mech=mech, notes=f"{notes} ({CALLS}; in-world check {CHECK})"))
    return out


def write_config():
    os.makedirs(os.path.dirname(CONFIG), exist_ok=True)
    text = json.dumps(SETTINGS, indent=2) + "\n"
    if not os.path.exists(CONFIG) or open(CONFIG, encoding="utf-8").read() != text:
        open(CONFIG, "w", encoding="utf-8").write(text)
    w.WRITTEN.append(os.path.relpath(CONFIG, w.ROOT))


def write_exclusion(family, ns, why):
    """Add (or replace) one line under the family file's "excluded", as text, so the rest keeps its layout."""
    path = os.path.join(w.MATRIX, family + ".json")
    spec = json.load(open(path, encoding="utf-8"))
    if spec.get("excluded", {}).get(ns) == why:
        w.WRITTEN.append(os.path.relpath(path, w.ROOT))
        return
    text = open(path, encoding="utf-8").read()
    line = f'    {json.dumps(ns)}: {json.dumps(why, ensure_ascii=False)}'
    if ns in spec.get("excluded", {}):
        start = text.index(f'    {json.dumps(ns)}: ')
        end = text.index("\n", start)
        comma = "," if text[end - 1] == "," else ""
        text = text[:start] + line + comma + text[end:]
    else:
        anchor = text.index('"excluded": {') + len('"excluded": {')
        text = text[:anchor] + "\n" + line + "," + text[anchor:]
    json.loads(text)  # still valid
    open(path, "w", encoding="utf-8").write(text)
    w.WRITTEN.append(os.path.relpath(path, w.ROOT))


def main(argv):
    if argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    w.WRITTEN.clear()
    r = rows()
    w.write_ledger("fauna", r, {NS})
    write_config()
    write_exclusion("fauna", NS, "Client only: ambient particles (birds, moths, tiny spiders), no items, mobs or "
                    f"recipes. Its tells are in the ledger's mechanic rows ({CALLS}).")
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": len(r)}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
