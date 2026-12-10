#!/usr/bin/env python3
"""tools/lens/make_boss_trailer.py: writes mods/exile-lens/tours/boss-trailer.json, the boss trailer's shoot.

Each built boss is summoned for real (its reveal scene and summon clip play, filmed from the player's view, which the
scene takes over), then pushed through its phases by health while a standing camera (Exile Lens "@cam") films the
fight from a new angle each phase (standing and drifting, circling the boss, or over the player's shoulder, so a boss
that travels stays large in frame), and the player stands in the arena as the boss's target. One mp4
per boss lands in <game>/recordings (LensRecorder), with marks for tools/lens/cut.py (tools/lens/boss-trailer.json).

The game runs at a third of its speed ("/tick rate", SLOW) so a loaded machine with shaders on still renders enough
frames; the edit plays it back at speed (the cut list's "speed"). Shaders: Exile Core's "/graphics ultra" (Exile
Lantern). tools/lens/boss-trailer.sh writes this, gathers the mods and config, films it and cuts the film.

The camera player is survival and immune, not creative: a creative player is no boss's target, a spectator sees no
reveal. Dissonant resonance gives the bosses their third phases.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / 'mods/exile-lens/tours/boss-trailer.json'
Y = 219  # floor; the player stands at Y + 1
SLOW = 3  # the game runs at 20 / SLOW ticks a second while filming; cut.py's "speed" plays it back at speed
REC_FPS = 12  # frames taken a second: 30 fps of film at SLOW 3 needs 10; the encoder manages about 12 on a loaded Mac


def arena(x, z, r, floor, accent, pillar, lamp, dim='overworld', walls=True, rim=None, ledge=None, pillars=True):
    """A floating floor (above the clouds), lit by invisible light lines, corner pillars and, unless asked not to,
    invisible walls that keep a pushed player on it. rim: a block for real walls round it instead, 14 high, for a boss
    that climbs and pegs strands to walls (the Splinter Matriarch, #2085). ledge: a block for a finished edge, a
    parapet 2 high round the floor and a stone skirt tapering under it, so the floor reads as a crag, not a slab over
    the void (the Nether stop, #2089). pillars=False drops the corner pillars and their lamps, which hid a boss that
    the orbit camera circles (the Slag Regent, #2089)."""
    ex = f'execute in minecraft:{dim} run '
    c = [
        f'{ex}fill {x-r} {Y+1} {z-r} {x+r} {Y+21} {z+r} minecraft:air',
        f'{ex}fill {x-r} {Y} {z-r} {x+r} {Y} {z+r} minecraft:{floor}',
        f'{ex}fill {x-r//2} {Y} {z-r//2} {x+r//2} {Y} {z+r//2} minecraft:{accent}',
        f'{ex}fill {x-r//2+1} {Y} {z-r//2+1} {x+r//2-1} {Y} {z+r//2-1} minecraft:{floor}',
    ]
    for dx, dz in ((-r, -r), (-r, r), (r, -r), (r, r)) if pillars else ():
        c.append(f'{ex}fill {x+dx} {Y+1} {z+dz} {x+dx} {Y+6} {z+dz} minecraft:{pillar}')
        c.append(f'{ex}setblock {x+dx} {Y+7} {z+dz} minecraft:{lamp}')
    for d in (-r // 2, r // 2):
        c.append(f'{ex}fill {x+d} {Y+4} {z-r} {x+d} {Y+4} {z+r} minecraft:light[level=15]')
        c.append(f'{ex}fill {x-r} {Y+4} {z+d} {x+r} {Y+4} {z+d} minecraft:light[level=15]')
    if rim:
        R = r + 1
        c += [f'{ex}fill {x-R} {Y+1} {z-R} {x+R} {Y+14} {z-R} minecraft:{rim}',
              f'{ex}fill {x-R} {Y+1} {z+R} {x+R} {Y+14} {z+R} minecraft:{rim}',
              f'{ex}fill {x-R} {Y+1} {z-R} {x-R} {Y+14} {z+R} minecraft:{rim}',
              f'{ex}fill {x+R} {Y+1} {z-R} {x+R} {Y+14} {z+R} minecraft:{rim}']
    elif walls:
        R = r + 1
        c += [f'{ex}fill {x-R} {Y+1} {z-R} {x+R} {Y+7} {z-R} minecraft:barrier',
              f'{ex}fill {x-R} {Y+1} {z+R} {x+R} {Y+7} {z+R} minecraft:barrier',
              f'{ex}fill {x-R} {Y+1} {z-R} {x-R} {Y+7} {z+R} minecraft:barrier',
              f'{ex}fill {x+R} {Y+1} {z-R} {x+R} {Y+7} {z+R} minecraft:barrier']
    if ledge:
        R = r + 1
        # Parapet over the barriers' foot, then a skirt: each layer down steps in, the deepest a quarter as wide.
        c += [f'{ex}fill {x-R} {Y} {z-R} {x+R} {Y+2} {z-R} minecraft:{ledge}',
              f'{ex}fill {x-R} {Y} {z+R} {x+R} {Y+2} {z+R} minecraft:{ledge}',
              f'{ex}fill {x-R} {Y} {z-R} {x-R} {Y+2} {z+R} minecraft:{ledge}',
              f'{ex}fill {x+R} {Y} {z-R} {x+R} {Y+2} {z+R} minecraft:{ledge}']
        step = max(1, r // 6)
        for i in range(1, 5):
            k = R - i * step
            c.append(f'{ex}fill {x-k} {Y-i} {z-k} {x+k} {Y-i} {z+k} minecraft:{ledge}')
    return c


def ph(commands, wait):
    return {'commands': commands, 'wait_ticks': wait}


def place(name, x, z, r, build, tp, dim='overworld', before=()):
    """An arena stop: force-load its chunks (fill refuses unloaded ones), build it, stand the player on it."""
    ex = f'execute in minecraft:{dim} run '
    return {'name': name, 'phases': [
        ph(list(before) + [f'{ex}forceload add {x-r-2} {z-r-2} {x+r+2} {z+r+2}'], 100),
        ph(build + [tp], 60)]}


def health(boss, frac):
    sel = f'@e[type=exile_frontier:{boss},limit=1]'
    return f'execute store result entity {sel} Health float {frac} run attribute {sel} minecraft:generic.max_health get'


def cam(a, b=None, seconds=None):
    """A standing camera at a, drifting to b over that many game seconds."""
    s = ' '.join(f'{v:g}' for v in a)
    if b:
        s += ' ' + ' '.join(f'{v:g}' for v in b) + f' {seconds:g}'
    return f'@cam {s}'


def orbit(dist, lift, bearing, spin=0):
    """A camera circling the tracked boss: dist blocks out, lift above its feet, from that compass bearing (0 south,
    90 west), turning spin degrees a game second. It trails the boss, so a boss that travels stays in frame."""
    return f'@cam orbit {dist:g} {lift:g} {bearing:g} {spin:g}'


def shoulder(dist, lift, side):
    """A camera behind the player, away from the boss, side blocks to the right (negative: left): both in frame."""
    return f'@cam shoulder {dist:g} {lift:g} {side:g}'


def shot(s):
    """A phase's camera: a moving one as written, or a standing one from its points."""
    return s if isinstance(s, str) else cam(*s)


CLEAN = 'kill @e[type=!minecraft:player,distance=..96]'
UNLOAD = 'forceload remove all'
WAIT = {'phase1': 230, 'phase2': 290, 'phase3': 260, 'death': 140}  # deaths play out: the Ring's is 110 ticks


def fight(boss, film, summon, track_h, reveal_wait, moves, shots, after_reveal=None, after=()):
    """Film one boss: summon it (its reveal plays in the player's view), then phase 1, then 2 and 3 by health, each
    from its own standing camera, then its death. moves: where the player stands for phases 2 and 3."""
    phases = [
        ph(['exile scene forget @s', f'@record {film} {REC_FPS}'], 20),
        ph(['@mark summon'] + summon + [f'@track exile_frontier:{boss} {track_h}'], reveal_wait),
    ]
    if after_reveal:
        phases.append(ph(after_reveal, 20))
    phases.append(ph(['@mark phase1', shot(shots['phase1'])], WAIT['phase1']))
    phases.append(ph(['@mark phase2', f'tp @s {moves[0]}', shot(shots['phase2']), health(boss, 0.49)], WAIT['phase2']))
    phases.append(ph(['@mark phase3', f'tp @s {moves[1]}', shot(shots['phase3']), health(boss, 0.24)], WAIT['phase3']))
    phases.append(ph(['@mark death', shot(shots['death']), f'kill @e[type=exile_frontier:{boss}]'], WAIT['death']))
    phases.append(ph(['@cam off', '@track off', '@record stop', CLEAN, UNLOAD, *after], 20))
    return {'phases': phases, 'settle': False}


def main():
    stops = []
    # 1. The Tolling Ring: midnight (it answers the fork only at night) on an open belfry floor, the cracked tuning
    #    fork rung under the sky. Night vision for this fight alone, so the ring reads against the dark.
    stops.append(place('ring-arena', 0, 0, 16,
                       ['time set 18000', 'weather clear', 'effect give @s minecraft:night_vision infinite 0 true']
                       + arena(0, 0, 16, 'polished_deepslate', 'deepslate_tiles', 'deepslate_bricks', 'soul_lantern'),
                       'tp @s 0.5 220 0.5 0 -25'))
    stops.append(fight('tolling_ring', 'b1-tolling-ring',
                       ['item replace entity @s weapon.mainhand with exile_frontier:cracked_tuning_fork', '@useitem'],
                       0.5, 175, ['9.5 220 7.5', '-8.5 220 -6.5'], {
                           'phase1': shoulder(5, 2, 1.5),
                           'phase2': ((12, 220.8, -4), (10, 221.5, -9), 14),
                           'phase3': shoulder(6, 2.5, -2),
                           'death': ((5, 220.6, -10),)},
                       after=['effect clear @s minecraft:night_vision']))
    # 2. The Splinter Matriarch: dusk, a calcite and amethyst floor walled in calcite 14 high, her hollow's stand-in
    #    (#2085): her strands' rays from the centre meet the walls within their 16 blocks, her diagonals stand on posts
    #    on the floor, and her wall perches are near the player. Summoned at the centre, so the web is the arena's. No
    #    reveal scene: her arrival is filmed from the standing camera, inside the walls.
    stops.append(place('matriarch-arena', 400, 0, 15, ['time set 12600', 'weather clear']
                       + arena(400, 0, 15, 'calcite', 'amethyst_block', 'polished_diorite', 'lantern', rim='calcite'),
                       'tp @s 400.5 220 -7.5 0 5'))
    stops.append({'phases': [
        ph(['exile scene forget @s', f'@record b2-splinter-matriarch {REC_FPS}'], 20),
        ph(['@mark summon', 'summon exile_frontier:splinter_matriarch 400.5 220 0.5',
            '@track exile_frontier:splinter_matriarch 0.5', cam((392, 221.5, -13), (396, 222, -14), 7)], 150),
        ph(['@mark phase1', cam((413, 223, 2), (413, 224, -6), 15)], 300),
        ph(['@mark cut', 'tp @s 409.5 220 -4.5', cam((388, 221, 10), (392, 221, 13), 6)], 120),
        # Her Dropped state: snap the peg of a strand she rides.
        ph(['@mark dropped', cam((403, 226, -14), (397, 227, -14), 11),
            'damage @e[type=exile_frontier:strand_peg,limit=1,sort=nearest] 25 minecraft:player_attack by @s'], 220),
        ph(['@mark death', cam((410, 221, 8)), 'kill @e[type=exile_frontier:splinter_matriarch]'], 90),
        ph(['@cam off', '@track off', '@record stop', CLEAN, UNLOAD], 20)], 'settle': False})
    # 3. The Foundry Keeper: dawn on an iron and copper casting floor; it wakes to the first player it turns on.
    stops.append(place('keeper-arena', 800, 0, 16, ['time set 23200', 'weather clear']
                       + arena(800, 0, 16, 'deepslate_tiles', 'waxed_cut_copper', 'polished_blackstone_bricks', 'lantern'),
                       'tp @s 800.5 220 -8.5 0 5'))
    stops.append(fight('foundry_keeper', 'b3-foundry-keeper', ['summon exile_frontier:foundry_keeper 800.5 220 6.5'],
                       0.6, 175, ['810.5 220 -2.5', '791.5 220 4.5'], {
                           'phase1': orbit(9, 2, 200, 7),
                           'phase2': shoulder(5, 2, 1.5),
                           'phase3': orbit(8, 1.5, 20, -8),
                           'death': orbit(10, 2.5, 140)}))
    # 4. The Slag Regent: the Nether, above its roof by x0 z0; the kindled crucible, used facing open floor. A blackstone
    #    parapet and skirt finish the edge over the void; no corner pillars, which hid him from the orbit camera.
    stops.append(place('regent-arena', 0, 0, 18,
                       arena(0, 0, 18, 'polished_blackstone', 'magma_block', 'basalt', 'lantern', dim='the_nether',
                             ledge='polished_blackstone_bricks', pillars=False),
                       'execute in minecraft:the_nether run tp @s 0.5 220 -11.5 0 10', dim='the_nether'))
    stops.append(fight('slag_regent', 'b4-slag-regent',
                       ['item replace entity @s weapon.mainhand with exile_frontier:kindled_crucible', '@useitem'],
                       0.6, 175, ['11.5 220 -9.5', '-10.5 220 8.5'], {
                           'phase1': orbit(11, 2.5, 200, 7),
                           'phase2': shoulder(6, 2.5, 2),
                           'phase3': orbit(10, 2, 30, -8),
                           'death': orbit(12, 3, 150)}))
    # 5. The Gale Orrery: a daytime thunderstorm over a copper floor at y 220; the storm lens, used beside a lightning
    #    rod. The storm is called before the floor is built: it is thunder only once it has fully come in (~90 ticks).
    stops.append(place('orrery-arena', 1200, 0, 18,
                       arena(1200, 0, 18, 'waxed_oxidized_cut_copper', 'waxed_copper_block', 'waxed_weathered_copper', 'lantern')
                       + ['execute in minecraft:overworld run setblock 1200 220 10 minecraft:lightning_rod'],
                       'execute in minecraft:overworld run tp @s 1200.5 220 9.5 0 -30',
                       before=['time set 6000', 'weather thunder 999999']))
    stops.append(fight('gale_orrery', 'b5-gale-orrery',
                       ['item replace entity @s weapon.mainhand with exile_frontier:storm_lens', '@useitem'],
                       0.5, 215, ['1211.5 220 -6.5', '1189.5 220 -9.5'], {
                           'phase1': orbit(13, 3, 200, 7),
                           'phase2': shoulder(6, 3, 2),
                           'phase3': orbit(12, 2, 30, -8),
                           'death': orbit(14, 4, 150)},
                       after_reveal=['tp @s 1200.5 220 -9.5']))
    stops.append({'commands': ['weather clear', 'tick rate 20'], 'wait_ticks': 20, 'settle': False})

    tour = {
        '_comment': ('The boss trailer\'s shoot, written by tools/lens/make_boss_trailer.py (edit that, not this): each '
                     'built boss summoned for real, then pushed through its phases by health and filmed from standing '
                     'cameras, at a third of game speed; one mp4 per boss in recordings/. Edited into one film by '
                     'tools/lens/cut.py tools/lens/boss-trailer.json.'),
        'render_distance': 12,
        'clouds': True,
        'wait_ticks': 20,
        'setup': [
            'graphics ultra', f'tick rate {20 / SLOW:.4f}',
            'difficulty normal', 'gamemode survival', 'resonance dissonant',
            'gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'gamerule doMobSpawning false',
            'gamerule doFireTick false', 'gamerule doInsomnia false', 'gamerule doPatrolSpawning false',
            'gamerule doTraderSpawning false', 'gamerule keepInventory true', 'gamerule doImmediateRespawn true',
            'gamerule announceAdvancements false', 'gamerule sendCommandFeedback false',
            'effect give @s minecraft:resistance infinite 4 true', 'effect give @s minecraft:fire_resistance infinite 0 true',
            'effect give @s minecraft:regeneration infinite 4 true', 'effect give @s minecraft:saturation infinite 0 true',
            'attribute @s minecraft:generic.knockback_resistance base set 1',
        ],
        'stops': stops,
    }
    OUT.write_text(json.dumps(tour, indent=2) + '\n')
    n = sum(len(s.get('phases', [1])) for s in stops)
    print(f'{OUT.relative_to(ROOT)}: {len(stops)} stops, {n} phases')


if __name__ == '__main__':
    main()
