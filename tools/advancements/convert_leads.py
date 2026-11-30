#!/usr/bin/env python3
"""One-time converter: the old Leads data (data/<ns>/exile/leads/*.json, format in git history's docs/leads.md) into
progression tab sources, tools/advancements/tabs/<chapter>.json. Run once, then tools/advancements/gen.py.

One tab per chapter (the chapter's namespace is the tab's mod); a lead in a file without a chapter joins the chapter
it names. Lead -> node: title and body become literal English from the mod's lang; the first `after` lead in the
same chapter becomes the parent (else the root), every other `after` lead an `after` id; a lead found only by
stumbling on it (`early`, no `after`) is hidden; steps become criteria (`trigger` -> `hint`); `learn` -> `flags`.
"""
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "tools", "advancements", "tabs")
BACKGROUNDS = {0: "sand", 1: "amethyst_block", 2: "copper_block", 3: "redstone_block", 4: "polished_blackstone_bricks",
               5: "basalt_side", 6: "deepslate_tiles", 7: "soul_sand", 8: "end_stone", 9: "obsidian"}
TAB_ICONS = {"landfall": "minecraft:flint", "first_spark": "createaddition:alternator"}  # else the first boss's
# Leads whose steps name no plain item (a dimension, the night, a mob) and carry no icon of their own.
NODE_ICONS = {"orbit": "rocketnautics:rocket_thruster", "moon": "rocketnautics:lunar_regolith",
              "monument": "minecraft:prismarine_shard", "first_night": "minecraft:torch"}
# Vanilla advancements are filtered out of the pack (AdvancementFilter), so a step that waited on one waits on what
# that advancement tested instead.
VANILLA_ADVANCEMENTS = {
    "minecraft:story/follow_ender_eye": {
        "kind": "raw", "trigger": "minecraft:location",
        "conditions": {"player": [{"condition": "minecraft:entity_properties", "entity": "this",
                                   "predicate": {"location": {"structures": "minecraft:stronghold"}}}]}},
}


def ns(default, ident):
    return ident if ":" in ident else f"{default}:{ident}"


def plain_item(match):
    """The first alternative that is one plain id (no tag, no glob)."""
    for a in (match or "").split("|"):
        a = a.strip()
        if ":" in a and not a.startswith("#") and "*" not in a:
            return a
    return None


def icon_for(steps):
    if steps and steps[0].get("icon"):
        return steps[0]["icon"]
    for s in steps:
        if s["kind"] in ("have", "trigger") and plain_item(s.get("match")):
            return plain_item(s["match"])
    for s in steps:
        if s.get("icon"):
            return s["icon"]
    return "minecraft:paper"


def criterion(s):
    kind = s["kind"]
    if kind == "advancement" and s.get("match") in VANILLA_ADVANCEMENTS:
        return dict(VANILLA_ADVANCEMENTS[s["match"]])
    c = {"kind": "hint" if kind == "trigger" else kind}
    for key in ("trigger", "match", "count", "skill", "level"):
        if key in s:
            c[key] = s[key]
    return c


def is_boss(steps):
    """A kill of one named beast is a boss; a hunt over several kinds of game is not."""
    return any(s["kind"] == "kill" and "|" not in s.get("match", "") for s in steps)


def main():
    lang = {}
    for p in glob.glob(f"{ROOT}/mods/*/src/main/resources/assets/*/lang/en_us.json"):
        lang.update(json.load(open(p, encoding="utf-8")))
    chapters, leads = {}, {}
    for p in sorted(glob.glob(f"{ROOT}/mods/*/src/main/resources/data/*/exile/leads/*.json")):
        n = p.split("/data/")[1].split("/")[0]
        d = json.load(open(p, encoding="utf-8"))
        own = None
        if "chapter" in d:
            c = d["chapter"]
            own = ns(n, c.get("id", os.path.basename(p)[:-5]))
            chapters[own] = c
        for k, lead in d.get("leads", {}).items():
            lead["_ns"], lead["_key"] = n, k
            lead["_chapter"] = ns(n, lead["chapter"]) if "chapter" in lead else own
            leads[ns(n, k)] = lead
    if not leads:
        sys.exit("no Leads data left to convert")
    node_of = {}  # lead id -> (chapter, node id)
    for lid, lead in leads.items():
        ch = lead["_chapter"]
        if ch not in chapters:
            sys.exit(f"{lid}: unknown chapter {ch}")
        cns, cid = ch.split(":")
        node_of[lid] = (ch, f"{cns}:{cid}/{lead['_key']}")
    os.makedirs(OUT, exist_ok=True)
    for ch, c in chapters.items():
        mod, tab = ch.split(":")
        mine = sorted((lead for lead in leads.values() if lead["_chapter"] == ch), key=lambda x: x["order"])
        nodes = {}
        for i, lead in enumerate(mine):
            steps, after_ids = lead["steps"], [ns(lead["_ns"], a) for a in lead.get("after", [])]
            in_tab = [a for a in after_ids if a in node_of and node_of[a][0] == ch]
            node = {}
            if in_tab:
                node["parent"] = leads[in_tab[0]]["_key"]
            after = [node_of[a][1] for a in after_ids if a in node_of and a != (in_tab[0] if in_tab else None)]
            missing = [a for a in after_ids if a not in node_of]
            if missing:
                print(f"warning: {ch} {lead['_key']}: after unknown leads {missing}", file=sys.stderr)
            if after:
                node["after"] = after
            if is_boss(steps):
                node["frame"] = "challenge"
            elif i == len(mine) - 1 or any(s["kind"] == "trigger" and s.get("trigger") == "place" for s in steps):
                node["frame"] = "goal"
            if "early" in lead and not lead.get("after"):
                node["hidden"] = True
            node["icon"] = icon_for(steps)
            if node["icon"] == "minecraft:paper":
                node["icon"] = NODE_ICONS.get(lead["_key"], "minecraft:paper")
            node["title"] = lang[lead["title"]]
            node["description"] = lang[lead["body"]]
            node["criteria"] = [criterion(s) for s in steps]
            if lead.get("notes"):
                node["notes"] = [ns(lead["_ns"], h) for h in lead["notes"]]
            if lead.get("learn"):
                node["flags"] = [f.split(":", 1)[-1] for f in lead["learn"]]
            if lead.get("give"):
                node["give"] = list(lead["give"])
            nodes[lead["_key"]] = node
        act = c["act"]
        closing = lang.get(c.get("closing", ""), "") or lang.get(mine[-1].get("closing", ""), "")
        boss = [k for k, v in nodes.items() if v.get("frame") == "challenge"]
        icon = TAB_ICONS.get(tab) or nodes[boss[0] if boss else next(iter(nodes))]["icon"]
        out = {"tab": tab, "mod": mod, "act": act, "title": lang[c["title"]], "description": closing, "icon": icon,
               "background": f"minecraft:textures/block/{BACKGROUNDS[act]}.png", "nodes": nodes}
        path = os.path.join(OUT, f"{tab}.json")
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(json.dumps(out, indent=2, ensure_ascii=False) + "\n")
        print(f"{os.path.relpath(path, ROOT)}: act {act}, {len(nodes)} nodes")


if __name__ == "__main__":
    main()
