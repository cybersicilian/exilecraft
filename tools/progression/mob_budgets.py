#!/usr/bin/env python3
"""Ordinary fights as measured against the role budgets (#2477, docs/progression/balance.md section 2).

Reads the fight tallies Exile Core writes while a player records (/exile trial on): exile-trials/mobs/*.json, rows
per creature kind, its level and the player's act (trial/MobTally). Sums them per creature and act, then says which
role windows in docs/progression/balance/budgets.json each one's measured hits-to-kill and share-per-hit fall in at
the creature's act (each act multiplies Act 0's windows by rise_per_act), and flags a hit over its role's cap.

Only fights on band (the player's act equal to the creature's) are judged; the rest are listed as off band.

Run: python3 tools/progression/mob_budgets.py <run dir or exile-trials dir or tally files...> [--json out.json]

The normaliser's side (#2250, balance.md section 4), same arithmetic as libs/exile-rules combat/RoleBudget:
  --seed-roles   give every bestiary monster without one a role in balance/mob_roles.json, read from its behaviour
                 text (a page's own "role" wins; hand edits are kept, only missing creatures are added)
  --write        write Exile Core's data/exile_core/exile/mob_budgets/budgets.json: the yardstick's role windows per
                 act (health and raw damage) and the role of every creature, which MobBudgets applies at spawn
  --check        exit 1 when that file is stale or a bestiary monster has no role
  --dump FILE    with /exile balance dump's exile-balance/attributes.json: each creature's multipliers at every act
                 it is met in, written to balance/mob_multipliers.json; exit 1 when a hostile non-boss has no role, no
                 health, or lands outside its window
"""
import argparse
import glob
import json
import math
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BUDGETS = os.path.join(ROOT, 'docs/progression/balance/budgets.json')
YARDSTICK = os.path.join(ROOT, 'docs/progression/balance/yardstick.json')
ROLES = os.path.join(ROOT, 'docs/progression/balance/mob_roles.json')
MULTIPLIERS = os.path.join(ROOT, 'docs/progression/balance/mob_multipliers.json')
RUNTIME = os.path.join(ROOT, 'mods/exile-core/src/main/resources/data/exile_core/exile/mob_budgets/budgets.json')
SCALING = os.path.join(ROOT, 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/Scaling.java')
HOSTILE_ROLES = ('swarm', 'common', 'skirmisher', 'bruiser')
# Read in this order from a creature's behaviour text; the first that matches names its role, else it is a common.
ROLE_WORDS = [
    ('swarm', r'\bswarms?\b|\bin (?:great )?numbers\b|\bin packs\b|\bbrood\b|\bhordes?\b|\bwakes the others\b|'
              r'\btiny\b|\bskitters?\b|\bscurr(?:y|ies)\b|\bmites?\b|\blarva'),
    ('bruiser', r'\bgiant\b|\bhuge\b|\bhulking\b|\bmassive\b|\bheavy\b|\bheavily\b|\brams?\b|\btrample|'
                r'\bcharges? (?:at|down|in)\b|\bsmash|\bslam|\bgolem\b|\bbrute\b|\bknight\b|\barmou?red\b|\bmutant\b|'
                r'\bslow\b|\bslowly\b'),
    ('skirmisher', r'\bshoots?\b|\barrows?\b|\bspits?\b|\bthrows?\b|\bfires?\b(?! at night)|\bfrom range\b|'
                   r'\bat range\b|\bkeeps its distance\b|\bflies\b|\bfly\b|\bswoops?\b|\bdives?\b|\bdarts?\b|'
                   r'\bteleport|\bleaps?\b|\bpounces?\b|\bfast\b|\bquick|\bcasts?\b|\bspells?\b|\bfireballs?\b|'
                   r'\bbeam\b|\bcircles\b'),
]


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


def act_bands():
    """Scaling.ACT_BANDS from Exile Core's rules, the one source of the act level bands."""
    text = open(SCALING, encoding='utf-8').read()
    body = re.search(r'ACT_BANDS\s*=\s*\{(.*?)\};', text, re.S).group(1)
    return [(int(a), int(b)) for a, b in re.findall(r'\{\s*(\d+)\s*,\s*(\d+)\s*\}', body)]


def monster_pages():
    """Bestiary pages of hostile monsters (kind "monster"), by entity id."""
    pages = {}
    for path in glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/data/*/exile/bestiary/**/*.json'), recursive=True):
        try:
            page = json.load(open(path, encoding='utf-8'))
        except (OSError, ValueError):
            continue
        if page.get('kind') == 'monster' and 'entity' in page:
            pages[page['entity']] = page
    return pages


def lang():
    out = {}
    for path in glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/assets/*/lang/en_us.json')):
        try:
            out.update(json.load(open(path, encoding='utf-8')))
        except (OSError, ValueError):
            continue
    return out


def role_from_behaviour(text):
    for role, words in ROLE_WORDS:
        m = re.search(words, text, re.I)
        if m:
            return role, f'behaviour: "{m.group(0).lower()}"'
    return 'common', 'behaviour: no swarm, bruiser or skirmisher word'


def read_roles():
    if not os.path.exists(ROLES):
        return {'_note': '', 'roles': {}}
    return json.load(open(ROLES, encoding='utf-8'))


def seed_roles():
    data, pages, words = read_roles(), monster_pages(), lang()
    data['_note'] = ('A role per hostile mob (#2250, docs/progression/balance.md section 2): swarm, common, skirmisher or '
                     'bruiser, read from its bestiary behaviour by tools/progression/mob_budgets.py --seed-roles and '
                     'kept once written, so a hand edit stands (set "why" to say why). A bestiary page\'s own "role" '
                     'wins over this table. Bosses have none: they keep their hand-tuned numbers.')
    roles, added = data.setdefault('roles', {}), 0
    for entity, page in sorted(pages.items()):
        if entity in roles:
            continue
        if page.get('role') in HOSTILE_ROLES:
            roles[entity] = {'role': page['role'], 'why': 'bestiary page'}
        else:
            role, why = role_from_behaviour(words.get(page.get('behaviour', ''), ''))
            roles[entity] = {'role': role, 'why': why}
        added += 1
    data['roles'] = dict(sorted(roles.items()))
    with open(ROLES, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=1)
        f.write('\n')
    print(f'{added} role(s) added, {len(roles)} in all: {ROLES}')


def roles_by_entity():
    """Entity -> role: a page's own role, else the table's."""
    out = {e: r['role'] for e, r in read_roles().get('roles', {}).items() if r.get('role') in HOSTILE_ROLES}
    for entity, page in monster_pages().items():
        if page.get('role') in HOSTILE_ROLES:
            out[entity] = page['role']
    return dict(sorted(out.items()))


def runtime():
    """The data MobBudgets reads: each act's band and its role windows (the yardstick's, today's kit), and the roles."""
    bands, ys = act_bands(), json.load(open(YARDSTICK, encoding='utf-8'))
    acts = []
    for row in ys['acts']:
        lo, hi = bands[row['act']]
        acts.append({'act': row['act'], 'levels': [lo, hi],
                     'roles': {r: {'health': row['budgets'][r]['health'], 'damage': row['budgets'][r]['raw_damage']}
                               for r in HOSTILE_ROLES if r in row['budgets']}})
    return {'_note': 'Generated by tools/progression/mob_budgets.py --write from docs/progression/balance/yardstick.json '
                     'and mob_roles.json; do not edit. Exile Core\'s MobBudgets sets a mob with a role to its role\'s '
                     'window at its level (#2250).',
            'acts': acts, 'entities': roles_by_entity()}


def dumps(data):
    return json.dumps(data, indent=1) + '\n'


def window(acts, role, level):
    """RoleBudget.window: the nearest act row outside the band middles, the geometric step between them inside."""
    rows = [a for a in acts if role in a['roles']]
    if not rows:
        return None
    mid = [(a['levels'][0] + a['levels'][1]) / 2 for a in rows]
    if level <= mid[0]:
        return rows[0]['roles'][role]
    for i in range(len(rows) - 1):
        if level < mid[i + 1]:
            t = (level - mid[i]) / (mid[i + 1] - mid[i])
            a, b = rows[i]['roles'][role], rows[i + 1]['roles'][role]
            return {k: [math.exp(math.log(a[k][j]) * (1 - t) + math.log(b[k][j]) * t) for j in (0, 1)] for k in a}
    return rows[-1]['roles'][role]


def fit(acts, role, level, health, damage):
    """RoleBudget.fit: the mob's health and hit at a level, keeping its shape inside the window."""
    if not health or health <= 0:
        return None
    r, b = window(acts, role, level), window(acts, role, 0)
    if r is None:
        return None
    mid = lambda w: (w[0] + w[1]) / 2
    clamp = lambda w, v: max(w[0], min(w[1], v))
    d0 = damage if damage and damage > 0 else mid(b['damage'])
    tilt = math.sqrt((health / d0) / (mid(b['health']) / mid(b['damage'])))
    h, d = clamp(r['health'], mid(r['health']) * tilt), clamp(r['damage'], mid(r['damage']) / tilt)
    return {'health': round(h, 2), 'damage': round(d, 2), 'health_factor': round(h / health, 4),
            'damage_factor': round(d / d0, 4), 'shape_clamped': abs(tilt - 1) > 1e-9 and (
                h in r['health'] or d in r['damage']), 'window': r}


def check_dump(path):
    """Per-creature multipliers from a booted server's attribute dump; problems make the exit code 1."""
    dump = json.load(open(path, encoding='utf-8'))
    if dump.get('schema') != 'exile.attributes/1':
        print(f'{path}: not an /exile balance dump (schema exile.attributes/1)')
        return 1
    acts, pages, roles = runtime()['acts'], monster_pages(), roles_by_entity()
    bands = act_bands()
    out, problems = {}, []
    for row in dump['entities']:
        entity, role = row['id'], roles.get(row['id'])
        if role is None:
            if row.get('category') == 'monster' and not row.get('boss'):
                problems.append(f'{entity}: hostile, no role (add it to mob_roles.json)')
            continue
        page = pages.get(entity, {})
        first, last = page.get('acts') or [page.get('act', 0), page.get('act', 0)]
        by_act = {}
        for act in range(first, last + 1):
            level = round(sum(bands[act]) / 2)
            f = fit(acts, role, level, row.get('max_health'), row.get('attack_damage'))
            if f is None:
                problems.append(f'{entity}: no max health to scale')
                break
            w = f.pop('window')
            if not (w['health'][0] - 1e-6 <= f['health'] <= w['health'][1] + 1e-6
                    and w['damage'][0] - 1e-6 <= f['damage'] <= w['damage'][1] + 1e-6):
                problems.append(f'{entity}: outside the {role} window at act {act}')
            by_act[str(act)] = f
        out[entity] = {'role': role, 'native': {'health': row.get('max_health'), 'damage': row.get('attack_damage')},
                       'by_act': by_act}
    with open(MULTIPLIERS, 'w', encoding='utf-8') as f:
        f.write(dumps({'_note': f'Generated by tools/progression/mob_budgets.py --dump from {os.path.basename(path)}; '
                                'each creature\'s budgeted numbers at the middle of every act it is met in.',
                       'entities': out}))
    print(f'{len(out)} creature(s) budgeted: {MULTIPLIERS}')
    for p in problems:
        print('  ' + p)
    return 1 if problems else 0


def normaliser(args):
    if args.seed_roles:
        seed_roles()
    status = 0
    if args.write:
        os.makedirs(os.path.dirname(RUNTIME), exist_ok=True)
        open(RUNTIME, 'w', encoding='utf-8').write(dumps(runtime()))
        print(f'wrote {RUNTIME}')
    if args.check:
        fresh = dumps(runtime())
        if not os.path.exists(RUNTIME) or open(RUNTIME, encoding='utf-8').read() != fresh:
            print(f'stale: {RUNTIME} (run --write)')
            status = 1
        roles = roles_by_entity()
        missing = sorted(e for e in monster_pages() if e not in roles)
        for e in missing:
            print(f'  {e}: bestiary monster with no role (run --seed-roles)')
        status |= 1 if missing else 0
        if not status:
            print(f'mob budgets current: {len(roles)} creature(s) with a role')
    if args.dump:
        status |= check_dump(args.dump)
    return status


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument('paths', nargs='*')
    ap.add_argument('--json')
    ap.add_argument('--seed-roles', action='store_true')
    ap.add_argument('--write', action='store_true')
    ap.add_argument('--check', action='store_true')
    ap.add_argument('--dump')
    args = ap.parse_args()
    if args.seed_roles or args.write or args.check or args.dump:
        return normaliser(args)
    if not args.paths:
        ap.error('give fight tallies, or one of --seed-roles, --write, --check, --dump')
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
