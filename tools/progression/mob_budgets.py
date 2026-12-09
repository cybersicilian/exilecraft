#!/usr/bin/env python3
"""Ordinary fights as measured against the role budgets (#2477, docs/progression/balance.md section 2).

Reads the fight tallies Exile Core writes while a player records (/exile trial on): exile-trials/mobs/*.json, rows
per creature kind, its level and the player's act (trial/MobTally). Sums them per creature and act, then says which
role windows in docs/progression/balance/budgets.json each one's measured hits-to-kill and share-per-hit fall in at
the creature's act (each act multiplies Act 0's windows by rise_per_act), and flags a hit over its role's cap.

Only fights on band (the player's act equal to the creature's) are judged; the rest are listed as off band.

Run: python3 tools/progression/mob_budgets.py <run dir or exile-trials dir or tally files...> [--json out.json]
"""
import argparse
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BUDGETS = os.path.join(ROOT, 'docs/progression/balance/budgets.json')


def tally_files(paths):
    out = []
    for p in paths:
        if os.path.isdir(p):
            for sub in ('exile-trials/mobs', 'mobs', '.'):
                out += sorted(glob.glob(os.path.join(p, sub, '*.json')))
                if out:
                    break
        else:
            out.append(p)
    return out


def load_rows(files):
    rows = []
    for f in files:
        data = json.load(open(f))
        if data.get('schema') != 'exile.mobs/1':
            continue
        rows += data['rows']
    return rows


def merge(rows):
    """Sums rows per (creature, creature act, player act), weighting the averages by kills and hits taken."""
    out = {}
    for r in rows:
        k = (r['mob'], r['mob_act'], r['player_act'])
        m = out.setdefault(k, {'kills': 0, 'hits': 0.0, 'secs': 0.0, 'taken': 0, 'share': 0.0, 'deaths': 0})
        m['kills'] += r['kills']
        m['hits'] += r['hits_per_kill'] * r['kills']
        m['secs'] += r['seconds_per_kill'] * r['kills']
        m['taken'] += r['hits_taken']
        m['share'] += r['share_per_hit'] * r['hits_taken']
        m['deaths'] += r['deaths']
    return out


def windows(budgets, act):
    rise = budgets['rise_per_act'] ** act
    return {name: {'hits': [role['hits'][0] * rise, role['hits'][1] * rise],
                   'share': [role['share'][0] * rise, role['share'][1] * rise],
                   'cap': role['cap']}
            for name, role in budgets['roles'].items()}


def judge(m, wins):
    hits = m['hits'] / m['kills'] if m['kills'] else None
    share = m['share'] / m['taken'] if m['taken'] else None
    fits = [n for n, w in wins.items()
            if (hits is None or w['hits'][0] <= hits <= w['hits'][1])
            and (share is None or w['share'][0] <= share <= w['share'][1])]
    over = [n for n, w in wins.items() if share is not None and share > w['cap']]
    return hits, share, fits, over


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument('paths', nargs='+')
    ap.add_argument('--json')
    args = ap.parse_args()
    files = tally_files(args.paths)
    if not files:
        print('no fight tallies found (record with /exile trial on, then fight)')
        return 1
    budgets = json.load(open(BUDGETS))
    report = []
    print(f'{len(files)} tally file(s)')
    print(f"{'creature':40} {'act':>3} {'you':>3} {'kills':>5} {'hits/kill':>9} {'share/hit':>9} {'deaths':>6}  verdict")
    for (mob, mob_act, you), m in sorted(merge(load_rows(files)).items()):
        hits, share, fits, over = judge(m, windows(budgets, mob_act))
        if mob_act != you:
            verdict = 'off band'
        elif not fits:
            verdict = 'OUTSIDE every role'
        else:
            verdict = 'fits ' + ', '.join(fits)
        if over and mob_act == you:
            verdict += '; over cap for ' + ', '.join(over)
        h = f'{hits:9.1f}' if hits is not None else f"{'-':>9}"
        s = f'{share:9.3f}' if share is not None else f"{'-':>9}"
        print(f'{mob:40} {mob_act:>3} {you:>3} {m["kills"]:>5} {h} {s} {m["deaths"]:>6}  {verdict}')
        report.append({'mob': mob, 'mob_act': mob_act, 'player_act': you, 'kills': m['kills'], 'hits_per_kill': hits,
                       'share_per_hit': share, 'deaths': m['deaths'], 'fits': fits, 'over_cap': over,
                       'on_band': mob_act == you})
    if args.json:
        json.dump(report, open(args.json, 'w'), indent=2)
    return 0


if __name__ == '__main__':
    sys.exit(main())
