#!/usr/bin/env python3
"""Every Tinkers melee weapon the pack keeps has a Better Combat swing (Ian, 2 Dec 2026: "All weapons should have
animations"). Better Combat's name-matching fallback only reads an item's default attributes; Tinkers tools carry
theirs on the stack, so each one needs a weapon_attributes file or it swings as vanilla does.

    python3 tools/progression/check_weapon_animations.py [--index IDX]

Reads the Tinkers modifiable tags of the content index and of the repo (so prefabs added since the index was built
count) and the repo's weapon_attributes. A tool that mines, tills or shoots is not a melee weapon: it is listed in
NOT_WEAPONS with its reason, or is tagged ranged or harvest and not melee/primary or melee/sword. Exits 1 when a weapon
has no swing, a swing names a preset Better Combat does not ship, or an attack names an animation of ours (not
bettercombat:) that no assets/<ns>/player_animations/ file in the repo provides (#1456, Celestisynth's cs_*).
"""
import argparse, glob, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO

NOT_WEAPONS = {  # mining and field tools keep vanilla's swing; bows and crossbows have their own draw poses
    "tconstruct:pickaxe", "tconstruct:pickadze", "tconstruct:excavator", "tconstruct:vein_hammer",
    "tconstruct:flint_and_brick", "tconstruct:fishing_rod", "tconstruct:longbow", "tconstruct:crossbow",
    "exile_tinkers:rootshaper", "exile_tinkers:thornbow",
}
ROOTS = ["datapacks/exile-progression/data", *sorted(
    os.path.relpath(p, REPO) for p in glob.glob(os.path.join(REPO, "mods/*/src/main/resources/data")))]
MODIFIABLE = "tconstruct:item/modifiable/"
PRESETS = set("anchor axe battlestaff claw claymore coral_blade cutlass dagger double_axe fist glaive halberd hammer "
              "heavy_axe katana lance mace pickaxe rapier scythe sickle soul_knife spear staff sword trident twin_blade "
              "vanilla_mace wand".split())


def weapons(index):
    tags = {}
    for f in glob.glob(os.path.join(index, "*.json")):
        for k, v in (json.load(open(f)).get("tags") or {}).items():
            if k.startswith(MODIFIABLE):
                tags.setdefault(k, set()).update(x if isinstance(x, str) else x.get("id", "") for x in v)
    for r in ROOTS:  # the repo's own tags too, so weapons added since the index was built are checked
        for f in glob.glob(os.path.join(REPO, r, "*/tags/item/**/*.json"), recursive=True):
            ns, path = os.path.relpath(f, os.path.join(REPO, r)).split(os.sep, 1)
            k = f"{ns}:item/{path[len('tags/item/'):-5]}"
            if k.startswith(MODIFIABLE) or k.startswith(f"{ns}:item/artefacts/"):
                tags.setdefault(k, set()).update(
                    x if isinstance(x, str) else x.get("id", "") for x in json.load(open(f)).get("values", []))

    def members(name, seen=()):
        for x in tags.get(name, ()):
            if x.startswith("#"):
                sub = x[1:].replace(":", ":item/", 1)
                if sub not in seen and "/unarmed" not in sub:
                    yield from members(sub, (*seen, sub))
            else:
                yield x
    def of(*names):
        return {w for n in names for w in members(MODIFIABLE + n)}
    # a bow, crossbow or mining tool that is only tagged a weapon (it can hit) keeps its own pose or vanilla's swing
    other_use = of("ranged", "harvest") - of("melee/primary", "melee/sword")
    return of("melee/weapon") - NOT_WEAPONS - other_use


def animations():
    """The player animations the repo's mods ship, as ns:name (Better Combat reads them by id from player_animations/)."""
    return {f"{p.split(os.sep)[-3]}:{os.path.basename(p)[:-5]}"
            for p in glob.glob(os.path.join(REPO, "mods/*/src/main/resources/assets/*/player_animations/*.json"))}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", default=CONTENT_INDEX)
    a = ap.parse_args()
    swings = {}
    for r in ROOTS:
        for f in glob.glob(os.path.join(REPO, r, "*/weapon_attributes/*.json")):
            swings[f"{os.path.basename(os.path.dirname(os.path.dirname(f)))}:{os.path.basename(f)[:-5]}"] = f
    missing = sorted(weapons(a.index) - set(swings))
    bad = []
    ours = animations()
    for w, f in sorted(swings.items()):
        d = json.load(open(f))
        parent = d.get("parent", "bettercombat:sword")
        if parent.startswith("bettercombat:") and parent[13:] not in PRESETS:
            bad.append(f"{w}: no Better Combat preset {parent}")
        for atk in (d.get("attributes") or {}).get("attacks") or []:
            anim = atk.get("animation", "")
            if anim and not anim.startswith("bettercombat:") and anim not in ours:
                bad.append(f"{w}: no player animation {anim}")
    for m in missing:
        print(f"no swing: {m} (add data/{m.split(':')[0]}/weapon_attributes/{m.split(':')[1]}.json)")
    for b in bad:
        print(b)
    print(f"{len(weapons(a.index))} Tinkers melee weapons, {len(missing)} without a swing, {len(bad)} bad parents or animations")
    return 1 if missing or bad else 0


if __name__ == "__main__":
    sys.exit(main())
