"""Checklist lines for the tree (guide: docs/progression/advancements.md § What the player sees).

Better Advancements lists an unearned node's criteria under its description, `+ done` in green and `x to do` in red
(`criteriaDetail = "All"` in pack/config/betteradvancements-client.toml), when the node has two or more requirements.
Each line is the lang key Better Advancements asks for, betteradvancements.criterion.<advancement id>.<criterion name>,
which gen.py writes beside the node's title. A source criterion's `say` is its line; without one, a line is made from
its kind and match (a stopgap, never as plain as a written one). Every trade tab, and every act tab up to
LABELLED_THROUGH_ACT (all of them since #1895), must `say` every criterion and keep its descriptions short.
"""

LABELLED_THROUGH_ACT = 10  # Acts 0-3 written 2026-12-02, Acts 4-10 and the trades 2026-12-10 (#1895). WayfinderGameTest.WRITTEN_THROUGH_ACT matches it
SAY_MAX = 40               # one cell of the checklist grid
DESCRIPTION_MAX = 220      # a written tab's descriptions: what to do and how, not a paragraph
# An `after` naming more steps than this becomes one criterion (and one line) per step, so the player sees which are
# missing. A shorter one stays a single `after` criterion: renaming a criterion un-earns the node on every save, and
# earning it again replays its toast.
SPLIT_AFTER = 3

HINT_VERBS = {"place": "Place", "pickup": "Pick up", "craft": "Make", "eat": "Eat", "stockpile": "Rope off a stockpile",
              "night": "Live through a night", "hungry": "Go hungry", "respawn": "Wake again"}


PREFIX = "betteradvancements.criterion."


def key(adv_id, name):
    return f"{PREFIX}{adv_id}.{name}"


def after(titles):
    return "After: " + ", ".join(titles)


def thing(match):
    """A readable stand-in for a match (`ns:id`, `#tag`, glob, `a|b`): the first two alternatives' last path words."""
    alts = [a.strip() for a in (match or "").split("|") if a.strip()]
    words = []
    for a in alts[:2]:
        path = a.lstrip("#").split(":", 1)[-1].split("/")[-1]
        words.append(" ".join(path.replace("*", " ").replace("_", " ").split()) or "anything")
    return " or ".join(words) + (" or another" if len(alts) > 2 else "")


def auto(c):
    kind, n = c.get("kind"), c.get("count", 1)
    times = f" ×{n}" if n > 1 else ""
    if kind == "have":
        text = f"Hold {thing(c['match'])}{times}"
    elif kind == "kill":
        text = f"Kill {thing(c['match'])}{times}"
    elif kind == "hint":
        trig = c.get("trigger", "")
        verb = HINT_VERBS.get(trig) or thing(trig)
        text = f"{verb} {thing(c['match'])}{times}" if c.get("match") else f"{verb}{times}"
    elif kind == "skill":
        text = f"{thing(c['skill'])} level {c.get('level', 1)}"
    elif kind in ("biome", "dimension"):
        text = f"Visit {thing(c['match'])}"
    elif kind == "advancement":
        text = f"Earn {thing(c['match'])}"
    elif c.get("trigger") == "minecraft:location":
        text = "Find the place"
    else:
        text = thing(c.get("trigger", "")) or "Do it"
    return text[:1].upper() + text[1:]


def label(c):
    return c.get("say") or auto(c)


def check(tabs, problems):
    """Written tabs (every trade tab, act tabs up to LABELLED_THROUGH_ACT) say every criterion and keep descriptions
    short; any `say` fits one cell."""
    for t in tabs:
        f = t["_file"]
        written = "act" not in t or t["act"] <= LABELLED_THROUGH_ACT
        lists = [("opens", t.get("opens", []))] + [(nid, n.get("criteria", [])) for nid, n in t.get("nodes", {}).items()]
        for where, crits in lists:
            for i, c in enumerate(crits):
                say = c.get("say")
                if say is not None and not (isinstance(say, str) and say.strip()):
                    problems.append(f"{f} {where} c{i}: empty say")
                elif say and len(say) > SAY_MAX:
                    problems.append(f"{f} {where} c{i}: say is {len(say)} characters, more than {SAY_MAX}")
                elif written and not say:
                    problems.append(f"{f} {where} c{i}: a written tab says every criterion (`say`)")
        if written:
            descs = [("root", t.get("description", ""))] + [(nid, n.get("description", ""))
                                                           for nid, n in t.get("nodes", {}).items()]
            for where, d in descs:
                if len(d) > DESCRIPTION_MAX:
                    problems.append(f"{f} {where}: description is {len(d)} characters, more than {DESCRIPTION_MAX}")
