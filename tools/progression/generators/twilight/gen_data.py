import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os
UP = os.path.join(os.path.dirname(os.path.abspath(__file__)), "upstream")  # TF 1.21.1 generated data from GitHub
D = _REPO + "/datapacks/exile-progression/data/twilightforest"
def w(p, o):
    f = os.path.join(D, p); os.makedirs(os.path.dirname(f), exist_ok=True)
    json.dump(o, open(f, "w"), indent=2); open(f, "a").write("\n")
def kill(t): return {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"type": t}}]}}
def has(i): return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": i}]}}
def tick(*advs): return {"trigger": "minecraft:tick", "conditions": {"player": [{"condition": "minecraft:entity_properties", "entity": "this",
                         "predicate": {"type_specific": {"type": "minecraft:player", "advancements": {a: True for a in advs}}}}]}}
# act markers (no display: hidden, no toast)
# The kills read the act tabs' boss nodes, whose exile_core:slain credits every fighter near the kill (vanilla's
# player_killed_entity credited only the killer, so a partymate was held out of the Act 6-7 zones; 2026-12-16).
w("advancement/exile/keeper_slain.json", {"criteria": {"kill": tick("exile_frontier:foundry_keeper/keeper"), "crucible": has("exile_frontier:keepers_crucible")},
  "requirements": [["kill", "crucible"]]})
w("advancement/exile/warden_slain.json", {"criteria": {"kill": tick("exile_frontier:warden/warden_falls")}, "requirements": [["kill"]]})
w("advancement/exile/wither_slain.json", {"criteria": {"kill": tick("exile_frontier:wither/wither_falls"), "star": has("minecraft:nether_star")}, "requirements": [["kill", "star"]]})
# composite gates for TF biome restrictions (TF reads only the first advancement in a restriction's list)
G = {"gate_act6_lich": ("twilightforest:progress_lich", "twilightforest:exile/warden_slain"),
     "gate_act6_knights": ("twilightforest:progress_knights", "twilightforest:exile/warden_slain"),
     "gate_act6_yeti": ("twilightforest:progress_yeti", "twilightforest:exile/warden_slain"),
     "gate_act7_merge": ("twilightforest:progress_merge", "twilightforest:exile/wither_slain"),
     "gate_act7_troll": ("twilightforest:progress_troll", "twilightforest:exile/wither_slain")}
for k, advs in G.items():
    w(f"advancement/exile/{k}.json", {"criteria": {"done": tick(*advs)}, "requirements": [["done"]]})
RS = {"snowy_forest": "gate_act6_lich", "dark_forest_center": "gate_act6_knights", "glacier": "gate_act6_yeti",
      "highlands": "gate_act7_merge", "thornlands": "gate_act7_troll", "final_plateau": "gate_act7_troll"}
for b, g in RS.items():
    o = json.load(open(f"{UP}/restr/{b}.json"))
    o["advancements"] = ["twilightforest:exile/" + g]
    w(f"twilight/restrictions/{b}.json", o)
# portal activator: Scorchsteel (Foundry Keeper drop, Act 4) instead of diamond (Act 6)
w("tags/item/portal/activator.json", {"replace": True, "values": [{"id": "exile_frontier:scorchsteel_ingot", "required": False}]})
# hollow hills: no diamond (Act 6) or emerald (gone) stalactites
o = json.load(open(f"{UP}/stal/large_hollow_hill.json"))
o["ore_stalactites"] = [s for s in o["ore_stalactites"] if "diamond" not in s and "emerald" not in s]
w("twilight/stalactites/large_hollow_hill.json", o)
# TF's own ore generation and oreberry bushes off in every TF biome: the one ore table decides
IDX = json.load(open(_IDX + "/twilightforest-1.21.1-4.8.3345-universal.json"))["worldgen"]
biomes = sorted(k.split("worldgen/")[1].replace("biome/", "") for k in IDX if k.startswith("worldgen/twilightforest:biome/"))
feats = sorted("twilightforest:" + k.split("placed_feature/")[1] for k in IDX if "twilightforest:placed_feature/" in k and ("legacy_" in k or "oreberries" in k))
w("neoforge/biome_modifier/remove_tf_ores.json", {"type": "neoforge:remove_features", "biomes": biomes, "features": feats})
