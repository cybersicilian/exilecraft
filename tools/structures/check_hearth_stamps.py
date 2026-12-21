"""Every structure stamp that places a hearth mouth also places its chimney breast (#3438, world/Hearths).

A stove, oven or smoking station in #exile_core:hearths works only with masonry (#exile_core:hearth_masonry) behind its
back, the block behind it and FLUE above that. Stamps in structure_rewrites/stations.json are written with the station's
front to the south, so a mouth at [0,0,0] facing south needs masonry at [0,0,-1], [0,1,-1] and [0,2,-1]. This reads the
stamps and the two tags from the data and fails when a stamp's mouth would stand unformed.

  python3 -I tools/structures/check_hearth_stamps.py [REPO_ROOT]
"""
import json
import os
import re
import sys

FLUE = 2  # Hearths.FLUE
DATA = 'mods/exile-core/src/main/resources/data'


def tag(root, ref, seen=None):
    """The ids a block tag lists, its nested tags expanded; tags from outside the repo are kept as '#ns:path'."""
    seen = seen if seen is not None else set()
    if ref in seen:
        return set()
    seen.add(ref)
    ns, path = ref.lstrip('#').split(':', 1)
    f = os.path.join(root, DATA, ns, 'tags', 'block', path + '.json')
    if not os.path.exists(f):
        return {ref}
    out = set()
    for v in json.load(open(f))['values']:
        v = v['id'] if isinstance(v, dict) else v
        out |= tag(root, v, seen) if v.startswith('#') else {v}
    return out


def masonry(block, allowed):
    bid = block.split('[', 1)[0]
    if bid in allowed:
        return True
    # vanilla tags the repo doesn't hold: any wall, any terracotta
    return ('#minecraft:walls' in allowed and bid.endswith('_wall')) or \
        ('#minecraft:terracotta' in allowed and bid.endswith('terracotta') and 'glazed' not in bid)


def mouth(block, mouths):
    bid = block.split('[', 1)[0]
    if '{' not in bid:
        return bid in mouths
    pattern = re.compile('^' + re.sub(r'\\\{[a-z_]+\\\}', '[a-z_]+', re.escape(bid)) + '$')
    return any(pattern.match(m) for m in mouths)


def check(root):
    mouths = tag(root, '#exile_core:hearths')
    allowed = tag(root, '#exile_core:hearth_masonry')
    rules = json.load(open(os.path.join(root, DATA, 'exile_core/exile/structure_rewrites/stations.json')))['rules']
    faults, seen = [], 0
    for r, rule in enumerate(rules):
        for stamp in rule.get('stamps', []):
            cells = {tuple(c['at']): c['block'] for c in stamp['cells']}
            here = cells.get((0, 0, 0), '')
            if not mouth(here, mouths):
                continue
            seen += 1
            name = f"rule {r} ({rule.get('from')}) stamp {stamp.get('name')}"
            facing = re.search(r'facing=(\w+)', here)
            if facing and facing.group(1) != 'south':
                faults.append(f'{name}: {here} must face south, the stamp front')
            for up in range(FLUE + 1):
                block = cells.get((0, up, -1))
                if block is None or not masonry(block, allowed):
                    faults.append(f'{name}: no masonry at [0,{up},-1] behind {here} (found {block})')
    return seen, faults


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
    seen, faults = check(root)
    for f in faults:
        print('FAULT', f)
    if not seen:
        print('FAULT no stamp places a hearth mouth')
        return 1
    print(f'{seen} hearth stamps checked, {len(faults)} faults')
    return 1 if faults else 0


if __name__ == '__main__':
    sys.exit(main())
