"""One-mod rule (#31): the redundancy audit's cut and one-per-job rows, as a pack check.

Reads the mod list (`mods/*.pw.toml`) and the exported index (`index.toml`), the same
set the pack ships. Fails when a mod the audit cut is present, or when two mods answer
the same job. Table source: design bible, 01-how-to-use-this-bible.md, "Redundancy audit".
Run: python3 -m unittest discover -s pack/tools -p test_one_mod_rule.py  (no game, no Gradle)
"""
import re
from pathlib import Path
import unittest

PACK = Path(__file__).resolve().parents[1]

# Job -> slug regexes the audit cuts ("cut" / "not added").
CUT = {
    "Power: Mekanism is cut": r"mekanism.*",
    "Transport: item and fluid pipes are cut": r"(pipez|item-?pipes?|fluid-?pipes?|thermal-?(dynamics|expansion).*)",
    "Maps: no minimap mods": r"(xaeros?-.*|journeymap.*|voxelmap.*)",
    "Quests: FTB Quests is not added": r"ftb-?quests.*",
    "Chunk loading: all other loaders are cut": r"(chunk-?loaders?|ftb-?chunks.*)",
    "Client rendering: not added": r"(embeddium.*|rubidium.*|optifine.*|sodium-options-api)",
    "Dynamic light: LambDynamicLights is not added": r"(lamb-?dynamic-?lights|lambdynlights)",
    "Server speed-ups: C2ME stays out": r"c2me.*",
    "Block variety: Rechiseled is not added": r"rechiseled.*",
    "Sound: not added": r"(ambient-environment|dynamic-surroundings)",
    "Recipe viewer: REI is not added": r"(rei|roughly-enough-items)",
    "Gear: other gear mods removed": r"(tetra|silent-gear)",
}

# Job -> alternative systems; at most one alternative may be present.
ONE_OF = {
    "Health": [r"first-aid.*", r"better-?health|body-?health.*"],
    "Seasons": [r"serene-seasons", r"ecliptic-seasons|fabric-seasons"],
    "Backpacks": [r"sophisticated-backpacks", r"traveler.?s-backpack.*|ironbackpacks.*"],
    "Drawers": [r"storagedrawers", r"functional-storage"],
    "Movement": [r"parcool.*", r"smart-?moving|parkour.*"],
}

# Slugs of one kind that must not coexist at all (JEI is allowed, see below).
EXCLUSIVE = {
    "Recipe viewer": r"jei|emi|rei",
    "Sodium-family renderer": r"sodium|embeddium|rubidium",
}

# Reviewed exceptions: slug -> why the audit still allows it. Add only with a reason.
ALLOWED = {
    "jei": "headless under the Ledger; it only feeds recipe pages (#1758, ROSTER.md)",
}


def slugs() -> list[str]:
    return sorted(p.name.removesuffix(".pw.toml") for p in (PACK / "mods").glob("*.pw.toml"))


def indexed() -> list[str]:
    """Mod slugs named by the exported index, i.e. what the pack really ships."""
    text = (PACK / "index.toml").read_text()
    return sorted(set(re.findall(r'file = "mods/([^"]+?)\.pw\.toml"', text)))


class OneModRule(unittest.TestCase):
    def test_cut_mods_are_absent(self):
        for job, rx in CUT.items():
            for source, names in (("mods/", slugs()), ("index.toml", indexed())):
                hits = [s for s in names if re.fullmatch(rx, s) and s not in ALLOWED]
                self.assertEqual(hits, [], f"{job}: {hits} present in {source}")

    def test_one_system_per_job(self):
        names = slugs()
        for job, rxs in ONE_OF.items():
            present = [g for g in ([s for s in names if re.fullmatch(rx, s)] for rx in rxs) if g]
            self.assertLessEqual(len(present), 1, f"{job}: two systems answer one job: {present}")
        for job, rx in EXCLUSIVE.items():
            hits = [s for s in names if re.fullmatch(rx, s) and s not in ALLOWED]
            self.assertLessEqual(len(hits), 1, f"{job}: {hits}")

    def test_exceptions_are_real(self):
        stale = [s for s in ALLOWED if s not in slugs()]
        self.assertEqual(stale, [], f"ALLOWED lists mods not in the pack: {stale}")


if __name__ == "__main__":
    unittest.main()
