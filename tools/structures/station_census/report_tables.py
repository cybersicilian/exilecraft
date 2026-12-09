"""Markdown tables from census.json (stations_census.py). Prints to stdout; REPORT.md wraps them with findings."""
import json
import sys

d = json.load(open(sys.argv[1]))
T = list(d['totals'])
short = lambda n: n.split(':', 1)[1]
out = []
w = out.append

w(f"Templates read: {d['templates_read']} ({d['templates_unique']} unique paths, {d['duplicate_paths_dropped']} "
  f"duplicate paths dropped, mod copy kept over vanilla). Templates placing a target: {d['templates_with_targets']}. "
  f"Target placements: {sum(d['totals'].values())}.\n")
w('## 1. Counts\n')
w('| Block | Placements | Templates | Top namespaces |')
w('|---|---:|---:|---|')
for n in sorted(T, key=lambda n: -d['totals'][n]):
    ns = ', '.join(f'{k} {v}' for k, v in list(d['by_namespace'][n].items())[:6])
    w(f"| {short(n)} | {d['totals'][n]} | {d['templates_per_block'][n]} | {ns} |")
w('\nContext blocks (not targets): ' + ', '.join(f"{short(k)} {v}" for k, v in d['context_totals'].items()) + '\n')

w('### Placements by namespace (all targets, top 15)\n')
agg = {}
for n in T:
    for ns, c in d['by_namespace'][n].items():
        agg[ns] = agg.get(ns, 0) + c
w('| Namespace | Placements |')
w('|---|---:|')
for ns, c in sorted(agg.items(), key=lambda t: -t[1])[:15]:
    w(f'| {ns} | {c} |')

w('\n### Top 20 templates by target placements\n')
w('| Template | Kind | Size | Placements | Stations |')
w('|---|---|---|---:|---|')
for t in d['top_templates_overall'][:20]:
    st = ', '.join(f'{short(k)} {v}' for k, v in sorted(t['stations'].items(), key=lambda kv: -kv[1]))
    w(f"| `{t['template']}` | {t['kind']} | {'x'.join(map(str, t['size']))} | {t['placements']} | {st} |")

w('\n### Template kinds\n')
w('| Kind | Templates | Placements |')
w('|---|---:|---:|')
for k, v in d['kind_counts'].items():
    w(f"| {k} | {v} | {d['placements_by_kind'].get(k, 0)} |")

classes = ['smithy', 'kitchen', 'library', 'apothecary', 'workshop', 'textile', 'cartographer', 'outdoor/ruin', 'other']
w('\n## 2. Context classes (roofed placements by room contents; unroofed ones are outdoor/ruin)\n')
w('| Block | ' + ' | '.join(classes) + ' |')
w('|---|' + '---:|' * len(classes))
for n in sorted(T, key=lambda n: -d['totals'][n]):
    c = d['class_counts'][n]
    w(f'| {short(n)} | ' + ' | '.join(str(c.get(k, 0)) for k in classes) + ' |')

w('\n### Decor use (stations placed as ornament, not a work place)\n')
w('| Block | work place | other |')
w('|---|---:|---|')
for n in sorted(T, key=lambda n: -d['totals'][n]):
    c = d['decor_use'][n]
    w(f"| {short(n)} | {c.get('work place', 0)} | " + ', '.join(f'{k} {v}' for k, v in c.items() if k != 'work place') + ' |')

stamps = ['pair', 'row3', 'corner', 'bench2x2']
w('\n## 3. Fit\n')
w('### Floor stamps: air / carve / merge / no-fit (blocked, unsupported, out of bounds or void)\n')
w('air: every extra cell is placed air with a block under it. carve: one or more cells hold decor (see REPORT). '
  'merge: one or more cells hold another target station, so the two would fold into one multiblock.\n')
w('| Block | n | ' + ' | '.join(stamps) + ' |')
w('|---|---:|' + '---|' * len(stamps))


def cell(f):
    nb = f.get('nofit:blocked', 0)
    nu = f.get('nofit:unsupported', 0)
    no = f.get('nofit:bounds', 0)
    return f"{f.get('air', 0)} / {f.get('carve', 0)} / {f.get('merge', 0)} / {nb + nu + no} ({nb}b {nu}u {no}o)"


for n in sorted(T, key=lambda n: -d['totals'][n]):
    w(f"| {short(n)} | {d['totals'][n]} | " + ' | '.join(cell(d['fit'][n][s]) for s in stamps) + ' |')

w('\n### Shaft and kiln stamps: air / fit (air or full block to brick over) / carve / no-fit\n')
w('| Block | n | shaft (column open) | shaft_roof (column may punch a ceiling) | kiln3 (centred) | kiln3_floor (hatch at floor) |')
w('|---|---:|---|---|---|---|')


def boxcell(f):
    nofit = sum(v for k, v in f.items() if k.startswith('nofit'))
    return f"{f.get('air', 0)} / {f.get('fit', 0)} / {f.get('carve', 0)} / {nofit}"


for n in sorted(T, key=lambda n: -d['totals'][n]):
    sh = d['fit'][n]['shaft']
    shc = f"- / {sh.get('fit', 0)} / {sh.get('carve', 0)} / {sum(v for k, v in sh.items() if k.startswith('nofit'))}"
    w(f"| {short(n)} | {d['totals'][n]} | {shc} | {boxcell(d['fit'][n]['shaft_roof'])} | {boxcell(d['fit'][n]['kiln3'])} | "
      f"{boxcell(d['fit'][n]['kiln3_floor'])} |")

w('\nShaft parts (column above the station; 8-cell walls around it):\n')
w('| Block | column air | column carve | column out/void | column blocked | walls air | walls fit | walls carve | walls blocked | walls out/void |')
w('|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|')
for n in sorted(T, key=lambda n: -d['totals'][n]):
    p = d['shaft_parts'][n]
    w(f"| {short(n)} | {p.get('column air', 0)} | {p.get('column carve', 0)} | {p.get('column nofit:bounds', 0)} | "
      f"{p.get('column nofit:blocked', 0)} | {p.get('walls air', 0)} | {p.get('walls fit', 0)} | {p.get('walls carve', 0)} | "
      f"{p.get('walls nofit:blocked', 0)} | {p.get('walls nofit:bounds', 0)} |")

import collections as _c
work = [p for p in d['placements'] if not p['decor']]
wfit = _c.defaultdict(lambda: _c.defaultdict(_c.Counter))
wcls = _c.defaultdict(_c.Counter)
for p in work:
    wcls[p['block']][p['class']] += 1
    for st, r in p['fit'].items():
        wfit[p['block']][st][r] += 1
wn = _c.Counter(p['block'] for p in work)
w(f'\n## 3b. Work places only ({len(work)} of {len(d["placements"])} placements; decor and building-material uses left out)\n')
w('Context classes:\n')
w('| Block | n | ' + ' | '.join(classes) + ' |')
w('|---|---:|' + '---:|' * len(classes))
for n in sorted(T, key=lambda n: -wn[n]):
    w(f'| {short(n)} | {wn[n]} | ' + ' | '.join(str(wcls[n].get(k, 0)) for k in classes) + ' |')
w('\nFloor stamps (air / carve / merge / no-fit):\n')
w('| Block | n | ' + ' | '.join(stamps) + ' |')
w('|---|---:|' + '---|' * len(stamps))
for n in sorted(T, key=lambda n: -wn[n]):
    w(f"| {short(n)} | {wn[n]} | " + ' | '.join(cell(wfit[n][s]) for s in stamps) + ' |')
w('\nShaft and kiln stamps (air / fit / carve / no-fit):\n')
w('| Block | n | shaft | shaft_roof | kiln3 | kiln3_floor |')
w('|---|---:|---|---|---|---|')
for n in sorted(T, key=lambda n: -wn[n]):
    f = wfit[n]
    sh = f['shaft']
    shc = f"- / {sh.get('fit', 0)} / {sh.get('carve', 0)} / {sum(v for k, v in sh.items() if k.startswith('nofit'))}"
    w(f"| {short(n)} | {wn[n]} | {shc} | {boxcell(f['shaft_roof'])} | {boxcell(f['kiln3'])} | {boxcell(f['kiln3_floor'])} |")
tot = _c.Counter()
for p in work:
    f = p['fit']
    if f['pair'] in ('air', 'carve', 'merge'):
        tot['pair-or-better'] += 1
    if f['row3'] in ('air', 'carve', 'merge') or f['bench2x2'] in ('air', 'carve', 'merge'):
        tot['row3-or-bench'] += 1
    if f['pair'].startswith('nofit'):
        tot['not even a pair'] += 1
w('\nAcross work places: ' + ', '.join(f'{k} {v}' for k, v in tot.items()) + '\n')

w('\n## 5. Station clusters (stations within 4 of each other, one template), by distinct types\n')
w('| Template | Kind | Size | Distinct | Count | Stations |')
w('|---|---|---|---:|---:|---|')
seen = set()
k = 0
for h in d['hard_cases']:
    if h['template'] in seen:
        continue
    seen.add(h['template'])
    st = ', '.join(f'{a} {b}' for a, b in sorted(h['stations'].items(), key=lambda kv: -kv[1]))
    w(f"| `{h['template']}` | {h['kind']} | {'x'.join(map(str, h['size']))} | {h['distinct']} | {h['count']} | {st} |")
    k += 1
    if k == 15:
        break
print('\n'.join(out))
