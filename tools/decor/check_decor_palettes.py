"""Checks the landmark decor palettes (data/*/exile/decor_palettes/*.json, #602).

Fails when an entry names a block the generated progression ledger cuts, hides or merges (what the pack itself loads,
not one sheet of it), when a role has no fallback, a fallback is neither vanilla nor Exile Core's (the palette
loader's own mod, so always present), or a standing block (UPRIGHT) names no facing. With --blocks
(tools/decor/block_ids.py's JSON from the pack's jars; our own mods' blockstates are read from the checkout) it also
fails on ids no jar registers and on state properties the block doesn't have. Every {wood} template is tried over WOODS
for the ledger check, since builders may pick another wood.

Fallbacks get the ledger check too (a role whose other entries are all missing from the pack places its fallback, and
some roles have nothing but a fallback), and the structure builders' Java (Exile Wilderness and Exile Frontier,
GameTests aside) is read for every vanilla block placed as Blocks.X the ledger takes out, unless PLACED_OK says why it
may stand or NOT_PLACED says the line never puts it in the world. Both checks warned until #3215 gave each cut
workstation its stand-in; they fail now. --strict is kept as a no-op for old callers.

Usage: python3 -I tools/decor/check_decor_palettes.py [--blocks blocks.json] [--strict]
"""
import glob, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
# Blocks that stand on their base but have a six-way facing. The builders turn an entry's facing to the room unless it
# names one (DecorPalettes.state), which lays these on their side, so each entry must say "facing" itself.
UPRIGHT = {'supplementaries:hourglass', 'create:desk_bell', 'ars_nouveau:arcane_pedestal', 'alexscaves:bone_nodule',
           'minecraft:lightning_rod', 'minecraft:end_rod', 'minecraft:amethyst_cluster', 'minecraft:large_amethyst_bud',
           'minecraft:medium_amethyst_bud', 'minecraft:small_amethyst_bud', 'tconstruct:sky_slime_crystal_cluster'}
ALWAYS = ('minecraft:', 'exile_core:')
# Vanilla cauldrons the ledger merges or hides, which may still stand in a structure: Exile Core turns any of them
# into its own Cauldron when used, keeping the water (AlchemyEvents.convert).
CONVERTED = {f'minecraft:{c}cauldron' for c in ('', 'water_', 'lava_', 'powder_snow_')}
# Ledger-hidden blocks our builders place on purpose, with the ledger's reason.
PLACED_OK = {
    'minecraft:infested_stone_bricks': "the Sealed Gates' walls hide silverfish (ledger: minecraft:infested_*)",
    'minecraft:infested_cracked_stone_bricks': 'as above',
    'minecraft:infested_mossy_stone_bricks': 'as above',
    'minecraft:bedrock': 'the layer seams of the globe, worldgen not decor',
    'minecraft:vault': "a boss's reward vault (BossVault, #1482); the ledger hides it from the creative tab, its loot table is the reward",
}
# Vanilla blocks the builders' Java names without placing them in the world: a boss's break particles, a renderer's
# model (#3215). Keyed by file name and block, so the same block placed elsewhere is still caught.
NOT_PLACED = {
    ('FoundryKeeperEntity.java', 'minecraft:anvil'): "the Keeper's armour chips as anvil when struck",
    ('TyrantRig.java', 'minecraft:copper_bulb'): "the Tyrant's segments chip as copper bulbs",
    ('SurveyorRenderer.java', 'minecraft:redstone_lamp'): "the Surveyor's lamp, drawn on the entity",
}
BUILDERS = ('mods/exile-wilderness/src/main/java', 'mods/exile-frontier/src/main/java')
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped']


def ledger_gone():
    sys.path.insert(0, os.path.join(ROOT, 'tools/progression'))
    import structure_loot as S
    S.G.load_ledger(S.LEDGER)
    return {i for i, (_, change) in S.G.LEDGER.items() if change in ('cut', 'hide', 'merge')} - CONVERTED


def own_blocks():
    """Our mods' blocks, which no jar in the pack's folder need hold yet: id -> None (properties unchecked)."""
    return {f'{p.split(os.sep)[-3]}:{os.path.basename(p)[:-5]}': None
            for p in glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/assets/*/blockstates/*.json'))}


def fill(t, vars_):
    for k, v in vars_.items():
        t = t.replace('{' + k + '}', v)
    return t


def placed_blocks(gone):
    """Vanilla blocks the builders' Java names (Blocks.X) that the ledger takes out, file:line each."""
    out = []
    for d in BUILDERS:
        for path in sorted(glob.glob(os.path.join(ROOT, d, '**/*.java'), recursive=True)):
            if path.endswith('GameTest.java'):
                continue
            for n, line in enumerate(open(path), 1):
                for name in re.findall(r'\bBlocks\.([A-Z0-9_]+)', line):
                    b = 'minecraft:' + name.lower()
                    if b in gone and b not in PLACED_OK and (os.path.basename(path), b) not in NOT_PLACED:
                        out.append(f'{os.path.relpath(path, ROOT)}:{n}: places {b}, which the ledger cuts, hides or merges')
    return out


def main(argv):
    blocks = None
    if '--blocks' in argv:
        blocks = {**own_blocks(), **json.load(open(argv[argv.index('--blocks') + 1]))}
    gone = ledger_gone()
    errors, warnings = [], []
    files = sorted(glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/data/*/exile/decor_palettes/*.json')))
    for path in files:
        name = os.path.relpath(path, ROOT)
        p = json.load(open(path))
        vars_ = p.get('vars', {})
        for role, entries in p['roles'].items():
            entries = [e if isinstance(e, dict) else {'block': e} for e in entries]
            if not any(e.get('fallback') for e in entries):
                errors.append(f'{name}: role {role} has no fallback')
            for e in entries:
                t = e['block']
                if fill(t, vars_) in UPRIGHT and 'facing' not in e.get('state', {}):
                    errors.append(f'{name}: {role} places {t} with no facing, so it is laid on its side')
                if e.get('fallback') and not fill(t, vars_).startswith(ALWAYS):
                    errors.append(f'{name}: {role} fallback {t} is neither vanilla nor exile_core')
                for wood in (WOODS if '{wood}' in t else [None]):
                    b = fill(t, {**vars_, **({'wood': wood} if wood else {})})
                    if b in gone:
                        (warnings if e.get('fallback') else errors).append(f'{name}: {role} names {b}, which the ledger cuts, hides or merges')
                b = fill(t, vars_)
                if blocks is not None and not b.startswith('minecraft:'):
                    if b not in blocks:
                        errors.append(f'{name}: {role} names {b}, which no jar registers')
                    else:
                        for prop in e.get('state', {}):
                            if blocks[b] is not None and prop not in blocks[b]:
                                errors.append(f'{name}: {role} sets {prop} on {b}, which has {blocks[b]}')
    errors += placed_blocks(gone)   # strict since #3215: every cut workstation has its stand-in
    errors += warnings
    warnings = []
    for w in warnings:
        print('WARN', w)
    for e in errors:
        print('FAIL', e)
    print(f'{len(files)} palettes, {len(errors)} problems, {len(warnings)} warnings')
    return 1 if errors else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
