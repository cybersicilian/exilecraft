#!/usr/bin/env python3
"""Follows the Wayfinder through the generated act tabs, the way a player who only does what it names would.

Exile Core's Progress.next names one node: an unearned, shown node of the player's act tab whose parent is earned; a
required node first, then one whose earlier steps (`after`) are all earned, then the furthest along in its own steps. This walks that
rule over the generated advancements (gen.py's output, every pack mod present) from a new player: do the named node's
own steps, let the `after` and act-opening criteria settle, ask again. It fails when the Wayfinder names a node twice
running without it finishing (it waits on something the Wayfinder never names), names a hidden node, or the walk ends
with a required node of a reached act unearned. Those fail the check in the written acts (up to
labels.LABELLED_THROUGH_ACT, every act since #1895); any later act's findings are printed as notes.
WayfinderGameTest runs the same walk in game over Exile Core's tabs.

    python3 tools/advancements/walk.py            # every act tab; prints each act's steps in order
    python3 tools/advancements/walk.py --quiet    # problems only; exit 1 on any
"""
import argparse
import glob
import json
import os
import sys

import labels

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
EARNED = "exile_core:earned"
MAX_STEPS = 2000


def load():
    advs, tabs = {}, []
    for mod_dir in sorted(glob.glob(os.path.join(ROOT, "mods", "*", "src", "main", "resources", "data", "*"))):
        ns = os.path.basename(mod_dir)
        for f in glob.glob(os.path.join(mod_dir, "advancement", "**", "*.json"), recursive=True):
            rel = os.path.relpath(f, os.path.join(mod_dir, "advancement"))[:-5].replace(os.sep, "/")
            with open(f) as fh:
                advs[f"{ns}:{rel}"] = json.load(fh)
        for f in sorted(glob.glob(os.path.join(mod_dir, "exile", "tabs", "*.json"))):
            with open(f) as fh:
                t = json.load(fh)
            t["id"] = f"{ns}:{os.path.basename(f)[:-5]}"
            tabs.append(t)
    return advs, [t for t in tabs if t.get("act", -1) >= 0]


class Player:
    def __init__(self, advs, tabs):
        self.advs, self.tabs = advs, sorted(tabs, key=lambda t: t["act"])
        self.done = {a: set() for a in advs}

    def has(self, a):
        adv = self.advs.get(a)
        if adv is None:
            return False
        groups = adv.get("requirements") or [[c] for c in adv.get("criteria", {})]   # vanilla's default: every one
        return all(any(c in self.done[a] for c in group) for group in groups)

    def act(self):
        return max([t["act"] for t in self.tabs if self.has(t["root"])], default=0)

    def award_own(self, a):
        for name, c in self.advs[a].get("criteria", {}).items():
            if c["trigger"] != EARNED:
                self.done[a].add(name)

    def settle(self):
        """The earned check, run until nothing more is met (each earning triggers another check in game)."""
        changed = True
        while changed:
            changed = False
            for a, adv in self.advs.items():
                if self.has(a):
                    continue
                for name, c in adv.get("criteria", {}).items():
                    if c["trigger"] != EARNED or name in self.done[a]:
                        continue
                    cond = c["conditions"]
                    names = cond.get("advancements", [])
                    if cond.get("any"):
                        known = [n for n in names if n in self.advs]   # none known: met, as EarnedTrigger
                        met = not known or any(self.has(n) for n in known)
                    else:
                        met = all(n not in self.advs or self.has(n) for n in names)
                    if met:
                        self.done[a].add(name)
                        changed = True

    def next(self):
        act = self.act()
        tab = next((t for t in self.tabs if t["act"] == act), None)
        if tab is None:
            return None
        best, best_score = None, -1
        for a in tab["nodes"]:
            adv = self.advs.get(a)
            if adv is None or "display" not in adv or adv["display"].get("hidden") or self.has(a):
                continue
            parent = adv.get("parent")
            if parent and not self.has(parent):
                continue
            remaining = [n for n in adv["criteria"] if n not in self.done[a]]
            ready = not any(n.startswith("after") for n in remaining)
            own = [n for n in adv["criteria"] if not n.startswith("after")]   # `after` is readiness, not progress
            left = [n for n in own if n in remaining]
            score = (4 if a in tab.get("required", []) else 0) + (2 if ready else 0) \
                + (0 if not own else 0.99 * (len(own) - len(left)) / len(own))
            if score > best_score:
                best, best_score = a, score
        return self.through(best, 0) if best else None

    def through(self, a, depth):
        """As Progress.through: a node whose remaining criteria are all other advancements (its earlier steps, or a core
        route step's ways) names the first unearned, shown one of them, earlier steps first."""
        if depth > 3:
            return a
        way = None
        crit = self.advs[a]["criteria"]
        for name in sorted(crit, key=lambda n: not n.startswith("after")):   # its earlier steps before its ways
            c = crit[name]
            if name in self.done[a]:
                continue
            if c["trigger"] != EARNED:
                return a
            for n in c["conditions"].get("advancements", []):
                adv = self.advs.get(n)
                if way is None and adv and not self.has(n) and "display" in adv and not adv["display"].get("hidden"):
                    way = n
        return self.through(way, depth + 1) if way else a


def walk(advs, tabs):
    """Returns each act's steps in order and the problems found, each as (act, text)."""
    p, steps, problems = Player(advs, tabs), {}, []
    for t in tabs:   # a live player's tick earns the roots' own criteria
        if t["root"] in advs:
            p.award_own(t["root"])
    p.settle()
    last, repeat = None, 0
    for _ in range(MAX_STEPS):
        a = p.next()
        if a is None:
            break
        repeat = repeat + 1 if a == last else 0
        if repeat > 1:
            left = [n for n in advs[a]["criteria"] if n not in p.done[a]]
            problems.append((p.act(), f"the Wayfinder keeps naming {a}, which waits on {left}"))
            break
        last = a
        act = p.act()
        p.award_own(a)
        p.settle()
        if p.has(a):
            steps.setdefault(act, []).append(a.split("/", 1)[-1])
    reached = p.act()
    for t in tabs:
        if t["act"] > reached:
            continue
        missed = [r for r in t.get("required", []) if r in advs and not p.has(r)]
        if missed:
            problems.append((t["act"], f"act {t['act']} ({t['id']}): required nodes left unearned: {missed}"))
    top = max((t["act"] for t in tabs), default=0)
    if reached < top:
        problems.append((reached, f"the walk stopped in act {reached} of {top}"))
    return steps, problems


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--quiet", action="store_true")
    args = ap.parse_args()
    advs, tabs = load()
    steps, problems = walk(advs, tabs)
    if not args.quiet:
        for act in sorted(steps):
            print(f"Act {act}: {len(steps[act])} steps: " + ", ".join(steps[act]))
    written = [text for act, text in problems if act <= labels.LABELLED_THROUGH_ACT]
    for act, text in problems:
        if act > labels.LABELLED_THROUGH_ACT and not args.quiet:
            print(f"note (act {act} is not written yet): {text}")
    for text in written:
        print("PROBLEM:", text)
    if not written and not args.quiet:
        print(f"OK: the Wayfinder leads a new player through acts 0-{labels.LABELLED_THROUGH_ACT}")
    sys.exit(1 if written else 0)


if __name__ == "__main__":
    main()
