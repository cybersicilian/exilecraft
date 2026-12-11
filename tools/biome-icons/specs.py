"""One scene per biome. Grammar: see scene.py's docstring."""


def T(kind, xs, size=1.0, leaf='F', wood='oak'):
    return ('trees', kind, xs, size, leaf, wood)


def cave(back, floor=None, feats=(), ceil=None, land=('hills', 12, 1, 7)):
    floor = floor or back
    return {'sky': 'cave', 'back': back, 'ceil': (ceil or back, 2, 2), 'land': land,
            'layers': floor if isinstance(floor, list) and isinstance(floor[0], tuple) else [(99, floor)],
            'feats': list(feats)}


def moon(land, mat='regolith', feats=()):
    return {'sky': 'space', 'sun': 'planet', 'land': land, 'layers': [(99, mat)], 'feats': list(feats)}


def float_isle(trees, leaf='F', wood='oak', layers='grass', snow=None, feats=()):
    s = {'sky': 'day', 'land': ('float', 2, 13, 9, 5), 'layers': layers, 'feats': [*trees, *feats]}
    if snow:
        s['snow'] = 16
    return s


SKYROOT_LEAF = ['8ad8a8', '9ae8b8', '7ac898', 'aaf0c0']
SKYROOT_WOOD = ['a89a7a', '988a6a', 'b8aa8a', '8a7c5e']
AETHER_LAYERS = [(1, 'G'), (2, ['a89880', 'b8a890', '98886e']), (99, ['c8c8c8', 'b8b8b8', 'd4d4d4'])]
AETHER = dict(sky='aether', land=('float', 1, 14, 9, 6), layers=AETHER_LAYERS)
TC = ['903e2f', 'a25326', 'bd8824', '965d43', '876a62', 'd0b0a0']  # terracotta bands
NETHER_DARK = ['2a0a0a', '3a1010']
TWI = 'twilight'

S = {
    # --- Applied Energistics, Aether, Ars Nouveau, Blueprint, TerraBlender, Neo Vitae ----------
    'ae2:spatial_storage': {'sky': '111111', 'sun': False, 'land': ('float', 3, 12, 6, 8),
                            'layers': [(1, ['8a5ae0', 'b08af0']), (99, 'fluix')],
                            'feats': [('dots', 8, ['8a5ae0', 'b08af0', 'd0b8ff'], 0, 6)]},
    'aether:skyroot_forest': {**AETHER, 'feats': [T('round', [3, 8, 12], 1.0, SKYROOT_LEAF, SKYROOT_WOOD)]},
    'aether:skyroot_grove': {**AETHER, 'feats': [T('round', [4], 1.0, SKYROOT_LEAF, SKYROOT_WOOD),
                                                 T('round', [11], 1.0, 'gold', SKYROOT_WOOD)]},
    'aether:skyroot_meadow': {**AETHER, 'feats': [T('round', [11], 0.8, SKYROOT_LEAF, SKYROOT_WOOD),
                                                  ('flowers', ['white', 'lavender', 'cyan'], 6)]},
    'aether:skyroot_woodland': {**AETHER, 'feats': [T('big', [2, 9], 1.0, SKYROOT_LEAF, SKYROOT_WOOD),
                                                    T('round', [6], 1.0, SKYROOT_LEAF, SKYROOT_WOOD)]},
    'ars_nouveau:archwood_forest': {'land': ('flat', 13, 0), 'feats': [
        T('round', [2], 1.0, ['3a6ad8', '4a7ae8', '2a5ac0', '5a8af0']),
        T('round', [8], 1.0, ['c83a2a', 'd84a32', 'b02a1c', 'e0602a']),
        T('round', [13], 1.0, ['8a4ad0', '9a5ae0', '7a3ac0', 'aa6af0'])]},
    'ars_nouveau:jar': {'sky': '1a1a2a', 'sun': False, 'land': ('float', 4, 11, 9, 4),
                        'feats': [T('round', [8], 0.8), ('dots', 5, ['b08af0', '8af0f0'])]},
    'blueprint:original_source_marker': {'land': ('hills', 12, 1), 'feats': [('tufts', 4)]},
    'terrablender:deferred_placeholder': {'land': ('hills', 12, 1), 'feats': [('tufts', 4)]},
    'neovitae:dungeon_void': {'sky': 'void', 'land': ('float', 2, 13, 11, 3),
                              'layers': [(99, ['6a6a6a', '5a5a5a', '7a7a7a', '4a4a4a'])],
                              'feats': [('houses', [(4, 8)], ('6a6a6a', '5a5a5a', '7a7a7a'), ('4a4a4a', '3a3a3a'))]},

    # --- Alex's Caves -----------------------------------------------------------------------
    'alexscaves:abyssal_chasm': {'sky': '061430', 'sun': False, 'land': ('canyon', 5, 13, 5, 10),
                                 'layers': [(99, ['2a3440', '222c38', '323e4a', '1c2430'])],
                                 'feats': [('dots', 8, ['40e0f0', '80fff0', '2ac0e0'], 0, 13),
                                           ('spikes', ['c03030', 'e04040'], [7, 9], 1, 3)]},
    'alexscaves:candy_cavity': cave('candy', feats=[('spikes', ['f4f4f4', 'e03040'], [3, 7, 12], 3, 6),
                                                    ('pool', 9, 11, 'candy'), ('drips', 'candy', [2, 6, 10, 14])]),
    'alexscaves:forlorn_hollows': cave('gloom', 'guano', feats=[('drips', 'gloom', [1, 5, 9, 13], 2, 4),
                                                                ('dots', 4, ['c8c0a8', 'a8a090'], 4, 10)]),
    'alexscaves:magnetic_caves': cave('scarlet', 'scarlet', ceil='azure', feats=[
        ('crystals', 'azure', [3, 12], 4), ('crystals', ['c84040', 'e05050'], [8], 3),
        ('dots', 4, ['4466ee', 'ee4444'], 4, 10)]),
    'alexscaves:primordial_caves': cave('limestone', [(1, 'G'), (99, 'limestone')], feats=[
        T('palm', [4], 0.8), T('bush', [11]), ('drips', 'limestone', [2, 8, 14])]),
    'alexscaves:toxic_caves': cave('toxic', feats=[('pool', 5, 10, 'toxic'), ('dots', 6, ['9be04a', '7cc22c'], 3, 11),
                                                   ('drips', ['5a5a50', '4a4a42'], [2, 7, 12])]),

    # --- Blooming Nature --------------------------------------------------------------------
    'bloomingnature:aspen_forest': {'land': ('flat', 13, 0), 'feats': [
        T('narrow', [2, 7, 12], 1.1, 'gold', 'birch'), ('tufts', 4)]},
    'bloomingnature:baobab_savanna': {'land': ('flat', 13, 0), 'feats': [T('baobab', [6], 1.0), ('tufts', 4)]},
    'bloomingnature:brushland': {'land': ('hills', 12, 1), 'feats': [
        T('bush', [2, 7, 12]), ('rocks', 'stone', [9]), ('tufts', 5)]},
    'bloomingnature:cold_grassland': {'sky': 'overcast', 'land': ('hills', 12, 1),
                                      'feats': [('tufts', 8), ('rocks', 'stone', [4])]},
    'bloomingnature:cold_river': {'land': ('canyon', 11, 14, 5, 10), 'layers': 'snow', 'water': (12, 'cold'),
                                  'feats': [T('cone', [2], 0.8, 'snowy', 'spruce')]},
    'bloomingnature:cypress_fields': {'land': ('flat', 13, 0), 'feats': [
        T('narrow', [3, 11], 1.3, ['2a4a22', '345a2a', '223e1c', '3c6630'], 'spruce'),
        ('flowers', ['yellow', 'white', 'red'], 5)]},
    'bloomingnature:desert_oasis': {'land': ('canyon', 11, 13, 6, 10), 'layers': 'sand', 'water': (12, 'warm'),
                                    'feats': [T('palm', [3], 0.9, 'F', 'jungle'), ('cactus', [13], 3)]},
    'bloomingnature:desert_river': {'land': ('canyon', 11, 14, 5, 10), 'layers': 'sand', 'water': (12, 'river'),
                                    'feats': [('cactus', [2], 3)]},
    'bloomingnature:fen': {'land': ('hills', 13, 1), 'layers': 'mud', 'water': (13, 'swamp'),
                           'feats': [T('willow', [8], 1.0), ('reeds', 4)]},
    'bloomingnature:flower_glade': {'land': ('flat', 13, 0), 'feats': [
        T('round', [12], 1.0), ('flowers', ['red', 'yellow', 'pink', 'purple', 'white'], 10)]},
    'bloomingnature:forest_edge': {'land': ('flat', 13, 0), 'feats': [
        T('round', [2, 6], 1.0), ('flowers', ['yellow', 'white'], 4), ('tufts', 4)]},
    'bloomingnature:golden_glade': {'land': ('flat', 13, 0), 'feats': [
        T('round', [4, 11], 1.0, 'gold', 'birch'), ('flowers', ['yellow'], 5)]},
    'bloomingnature:highland_woods': {'land': ('hills', 11, 2), 'feats': [
        T('cone', [2, 8, 13], 0.9, 'F', 'spruce'), ('rocks', 'stone', [5])]},
    'bloomingnature:jungle_river': {'land': ('canyon', 12, 14, 5, 10), 'water': (13, 'river'), 'feats': [
        T('tall', [2, 13], 1.0, 'F', 'jungle')]},
    'bloomingnature:larch_forest': {'land': ('flat', 13, 0), 'feats': [
        T('cone', [2, 7, 12], 1.0, 'gold', 'spruce')]},
    'bloomingnature:marshland': {'land': ('hills', 13, 1, 5), 'water': (13, 'swamp'), 'feats': [('reeds', 6)]},

    # --- Creating Space, Rocketnautics ------------------------------------------------------
    'creatingspace:mars_cave': cave('mars', feats=[('drips', 'mars', [2, 7, 12])]),
    'creatingspace:mars_plains': {'sky': 'd89f78', 'sun': True, 'sun_at': (11, 2),
                                  'land': ('hills', 12, 1), 'layers': [(99, 'mars')],
                                  'feats': [('rocks', ['6a2a14', '7a3418'], [3, 10])]},
    'creatingspace:moon_cave': cave('regolith', feats=[('drips', 'regolith', [3, 9, 13])]),
    'creatingspace:moon_plains': moon(('crater', 11, 13, 6, 10, 12)),
    'creatingspace:space': {'sky': 'space', 'sun': 'planet', 'feats': [('dots', 3, ['fefdd4'])]},
    'creatingspace:venus': {'sky': 'd9b86a', 'land': ('hills', 12, 1), 'layers': [(99, 'venus')],
                            'feats': [('rocks', 'basalt', [4, 11])]},
    'creatingspace:venus_hellground': {'sky': 'd99a4a', 'land': ('hills', 12, 1), 'layers': [(99, 'venus')],
                                       'feats': [('pool', 4, 8, 'lava'), ('rocks', 'basalt', [12])]},
    'rocketnautics:lunar_aged_chasm': moon(('canyon', 8, 14, 5, 9)),
    'rocketnautics:lunar_aged_spikes': moon(('spires', 12, (3, 8, 13), 5)),
    'rocketnautics:lunar_basalt_chasm': moon(('canyon', 8, 14, 5, 9), 'maria'),
    'rocketnautics:lunar_basalt_spikes': moon(('spires', 12, (3, 8, 13), 5), 'maria'),
    'rocketnautics:lunar_highlands': moon(('hills', 10, 2)),
    'rocketnautics:lunar_maria': moon(('flat', 12, 0), 'maria', [('rocks', 'regolith', [4])]),
    'rocketnautics:lunar_megaregolith': moon(('hills', 11, 1, 5), 'regolith', [('rocks', 'maria', [3, 11])]),

    # --- Deeper and Darker, Quark, Terramity ------------------------------------------------
    'deeperdarker:blooming_caverns': cave('sculk', feats=[('mushrooms', ['b04ae0', 'c860f0'], [3, 9]),
                                                          ('mushrooms', ['29dfeb', '50f0f8'], [6, 13]),
                                                          ('dots', 5, ['29dfeb'], 3, 11)]),
    'deeperdarker:deeplands': {'sky': '061418', 'sun': False, 'land': ('hills', 11, 2),
                               'layers': [(1, 'sculk'), (99, 'deepslate')],
                               'feats': [('dots', 5, ['29dfeb', '1ab0bb'], 0, 10)]},
    'deeperdarker:echoing_forest': {'sky': '061418', 'sun': False, 'land': ('flat', 13, 0),
                                    'layers': [(1, 'sculk'), (99, 'deepslate')],
                                    'feats': [T('big', [3], 1.0, ['1a5a60', '22707a', '134a50', '29dfeb'], 'dark'),
                                              T('round', [12], 1.0, ['1a5a60', '22707a', '134a50'], 'dark')]},
    'deeperdarker:overcast_columns': {'sky': '0c1a1e', 'sun': False, 'land': ('flat', 13, 0),
                                      'layers': [(99, 'gloom')],
                                      'feats': [('columns', 'gloom', [2, 7, 12], 2), ('dots', 4, ['29dfeb'], 0, 12)]},
    'quark:glimmering_weald': cave('deepslate', feats=[('mushrooms', ['40c0f0', '60e0ff'], [3, 8, 13]),
                                                       ('drips', ['3ab0e0', '60e0ff'], [5, 11], 1, 3),
                                                       ('dots', 4, ['80f0ff'], 3, 11)]),
    'terramity:scorched_caves': cave('basalt', [(1, 'magma'), (99, 'blackstone')], feats=[
        ('pool', 6, 9, 'lava'), ('dots', 5, ['f0a030', 'de7821'], 3, 11)]),

    # --- Exile (this pack) ------------------------------------------------------------------
    'exile_frontier:verdigris_wilds': {'land': ('hills', 12, 1), 'feats': [
        T('round', [3, 12], 1.0), ('rocks', 'verdigris', [7]), ('dots', 5, ['f0a0c8', 'e080b0'], 0, 10)]},
    'exile_scp:the_quiet': {'sky': 'biome', 'sun': False, 'land': ('flat', 13, 0), 'feats': [
        ('houses', [(2, 4), (9, 5)]), ('tufts', 3)]},
    'exile_wilderness:chalk_downs': {'land': ('hills', 9, 2, 14), 'layers': [(1, 'G'), (99, 'chalk')],
                                     'feats': [('tufts', 4), ('rocks', ['3a3a40', '2a2a30'], [11], 1)]},
    'exile_wilderness:hazel_coppice': {'land': ('flat', 13, 0), 'feats': [
        T('bush', [2, 6, 10, 14]), T('round', [8], 0.8), ('flowers', ['yellow', 'white'], 4)]},
    # The old coppice round the Sunken Foundry (docs/grove-of-einhar.md): oak standards over cut stools, bluebells.
    'exile_wilderness:grove_of_einhar': {'land': ('flat', 13, 0), 'feats': [
        T('round', [3, 12], 1.2), T('bush', [7, 9]), ('flowers', ['blue', 'white'], 5)]},
    'exile_wilderness:redwood_grove': {'land': ('flat', 13, 0), 'layers': 'podzol', 'feats': [
        T('tall', [3, 11], 1.6, ['2a4a22', '345a2a', '223e1c'], 'red'), T('bush', [7])]},
    'exile_wilderness:sedgemere': {'land': ('hills', 13, 1, 6), 'water': (13, 'river'),
                                   'feats': [('reeds', 7, '6a8a3a', '8a7a3a')]},
    # The ring biomes (#1659, gen_ring_biomes.py).
    'exile_wilderness:blackmoss_fen': {'sky': 'overcast', 'land': ('flat', 13, 0), 'layers': [(1, 'moss'), (99, 'peat')],
                                       'feats': [('pool', 3, 6, ['2a281c', '3a3424']), ('pool', 12, 13, ['2a281c']),
                                                 T('cone', [9], 0.6, 'F', 'spruce'), ('reeds', 3, '4a4a30', 'f0f0e8')]},
    'exile_wilderness:heathmoor': {'land': ('hills', 10, 2, 12), 'layers': [(1, 'G'), (99, 'stone')],
                                   'feats': [('rocks', 'granite', [11], 2), ('flowers', ['purple', 'lavender'], 7),
                                             ('tufts', 3)]},
    'exile_wilderness:fogwood': {'sky': 'haze', 'land': ('flat', 13, 0), 'layers': 'podzol',
                                 'feats': [T('cone', [2, 7, 12], 1.2, 'F', 'spruce'), ('rocks', 'moss', [10], 2)]},
    'exile_wilderness:banded_scarps': {'land': ('cliff', 8, 5, 13), 'layers': [(1, 'gravel'), (99, 'stone')],
                                       'strata': ['5a5a60', 'd8d0b8', 'b5502e', '5a5a60', '2e2e32', 'd8d0b8']},
    'exile_wilderness:barrier_reef': {'water': (6, 'warm'), 'land': ('hills', 12, 2), 'layers': [(1, ['e0567a', 'e8b838', '8a4ad0']), (99, 'sand')],
                                      'feats': [('dots', 6, ['f06a8a', 'f0c040', '9a50e0'], 9, 13)]},
    'exile_wilderness:saltcrust_flats': {'land': ('flat', 12, 0), 'layers': [(1, 'calcite'), (99, 'sand')],
                                         'feats': [('pool', 4, 7, ['c9a3a0', 'd8b4b0']), ('tufts', 2, '9ca38a')]},
    'exile_wilderness:sinkwater_karst': {'land': ('hills', 11, 1), 'layers': [(1, 'G'), (1, 'dirt'), (99, 'limestone')],
                                         'feats': [('pool', 6, 9, ['2fc2b8', '3fd0c4']), T('round', [2, 13], 1.0, 'F', 'jungle'),
                                                   ('vines', 'F', [3, 12], 2, 4)]},
    'exile_wilderness:stormglass_erg': {'sky': 'overcast', 'land': ('hills', 10, 3, 7), 'layers': 'sand',
                                        'feats': [('dots', 2, ['f0f0ff'], 1, 4)]},
    'exile_wilderness:smokewater_hollows': {'land': ('hills', 11, 1), 'layers': [(1, 'snow'), (1, 'G'), (99, 'stone')],
                                            'feats': [('pool', 6, 10, ['3fa3a0', '4fb3b0']), ('cloud', 7, 6, 3, 'e8eef0'),
                                                      ('tufts', 3)]},
    'exile_wilderness:tusk_steppe': {'land': ('flat', 13, 0), 'feats': [('tufts', 8)]},
    'exile_wilderness:stonewood_barrens': {'land': ('plateau', 5, 14, 7, 12), 'layers': [(1, 'red_sand'), (99, 'red_sandstone')],
                                           'strata': TC, 'feats': [T('dead', [9], 0.8, 'dead', 'pale')]},
    # The Wake and Settling's eight (#1661, ring_home.py).
    'exile_wilderness:orchard_vale': {'land': ('hills', 13, 1), 'feats': [
        T('round', [3], 1.3, ['4a8a30', '3c7a28', '5a9a3a', 'd83a2a']),
        T('round', [12], 1.3, ['4a8a30', '3c7a28', '5a9a3a', 'e8c840']), ('tufts', 5)]},
    'exile_wilderness:hedgerow_country': {'land': ('hills', 12, 1), 'feats': [
        T('bush', [1, 3, 5, 7, 9, 11, 13, 15], 0.8), T('round', [7], 0.9), ('dots', 3, ['c8302a'], 9, 11)]},
    'exile_wilderness:hay_meads': {'land': ('hills', 12, 1), 'feats': [
        ('tufts', 12), ('flowers', ['white', 'blue', 'yellow'], 7)]},
    'exile_wilderness:gall_oak_pasture': {'land': ('flat', 13, 0), 'feats': [T('big', [4], 1.2), ('tufts', 3)]},
    'exile_wilderness:pinewood_barrens': {'land': ('hills', 13, 1), 'layers': [(1, ['d8c898', 'c8b888', '8a9a50']), (99, 'sand')],
                                          'feats': [T('cone', [3, 11], 1.1, 'F', 'spruce'), ('tufts', 2)]},
    'exile_wilderness:wild_rice_mere': {'land': ('hills', 13, 1, 6), 'water': (13, 'river'),
                                        'feats': [('reeds', 8, '7a9a3a', 'c8b060')]},
    'exile_wilderness:loess_bluffs': {'land': ('cliff', 8, 4, 13), 'layers': [(1, 'G'), (99, ['c8b088', 'bca27a', 'd4bc94'])],
                                      'feats': [('tufts', 3)]},
    'exile_wilderness:gorse_common': {'land': ('hills', 12, 2), 'feats': [
        T('bush', [2, 6, 11, 14], 0.8, 'gold'), ('flowers', ['yellow'], 5), ('tufts', 3)]},
    # The far rings' nine (#1663, ring_far.py).
    'exile_wilderness:tepui': {'land': ('plateau', 4, 12, 4, 13), 'layers': [(1, 'moss'), (99, 'sandstone')],
                               'feats': [T('round', [14], 0.9, 'F', 'jungle'), ('tufts', 3)]},
    'exile_wilderness:termite_savanna': {'land': ('flat', 13, 0), 'layers': [(1, 'G'), (99, 'red_sand')],
                                         'feats': [('columns', 'a05a3a', [4, 5], 8), ('columns', 'a05a3a', [11], 9),
                                                   T('flat', [14], 0.7, 'F', 'acacia'), ('tufts', 5)]},
    'exile_wilderness:cactus_forest': {'land': ('hills', 12, 1), 'layers': 'sand',
                                       'feats': [('cactus', [2, 7, 12], 5), ('cactus', [5, 10], 2), ('dots', 2, ['c83a5a'], 9, 12)]},
    'exile_wilderness:cork_dehesa': {'land': ('flat', 13, 0), 'feats': [T('big', [4], 1.1), T('big', [12], 0.9),
                                                                       ('flowers', ['red'], 3), ('tufts', 4)]},
    'exile_wilderness:polygon_tundra': {'land': ('flat', 13, 0), 'layers': [(1, ['8a9a6a', '888788', '8a9a6a', '7a8a5c']), (99, 'dirt_dark')],
                                        'feats': [('rocks', 'gravel', [2, 7, 12], 1), ('tufts', 3, '8a9a6a')]},
    'exile_wilderness:lichen_woodland': {'land': ('hills', 12, 1), 'layers': [(1, ['c8ccb0', 'b8bc9c', 'd4d6c0']), (99, 'podzol')],
                                         'feats': [T('cone', [3, 12], 1.0, 'F', 'spruce')]},
    'exile_wilderness:outwash_plain': {'land': ('flat', 13, 0), 'layers': 'gravel',
                                       'feats': [('pool', 2, 5, ['9ac4d0', '8ab8c4']), ('pool', 9, 13, ['9ac4d0', '8ab8c4'])]},
    'exile_wilderness:obsidian_flows': {'sky': 'overcast', 'land': ('hills', 12, 1), 'layers': [(1, 'obsidian'), (99, 'basalt')],
                                        'feats': [('pool', 7, 8, 'lava'), ('dots', 3, ['f0a030'], 11, 12)]},
    'exile_wilderness:titans_rest': {'land': ('flat', 13, 0), 'layers': [(1, 'calcite'), (99, 'sand')],
                                     'feats': [('columns', 'e8e4d0', [3, 4], 7), ('columns', 'e8e4d0', [7, 8], 9), ('columns', 'e8e4d0', [12, 13], 8)]},

    # --- Goety, Incendium, Nullscape --------------------------------------------------------
    'goety:windswept_peaks': {'sky': 'overcast', 'land': ('peaks', [(5, 3), (12, 5)], 13), 'layers': 'stone',
                              'snow': 7, 'feats': [T('cone', [1, 15], 0.6, 'F', 'spruce')]},
    'incendium:ash_barrens': {'sky': 'nether', 'land': ('hills', 12, 1), 'layers': [(2, 'ash'), (99, 'basalt')],
                              'feats': [T('dead', [4, 11], 1.0, 'dead', 'ash'), ('dots', 6, ['9e9a97', 'c0bcb8'])]},
    'incendium:infernal_dunes': {'sky': 'nether', 'land': ('hills', 11, 2), 'layers': [(3, 'red_sand'), (99, 'netherrack')],
                                 'feats': [('dots', 4, ['f0a030'], 0, 10)]},
    'incendium:inverted_forest': {'sky': 'nether', 'ceil': ('netherrack', 3, 1), 'land': ('flat', 13, 0),
                                  'layers': [(1, 'crimson'), (99, 'netherrack')],
                                  'feats': [('vines', 'crimson', [2, 3, 8, 9, 13], 3, 6),
                                            ('vines', 'crimson', [3, 9], 5, 7)]},
    'incendium:quartz_flats': {'sky': 'nether', 'land': ('flat', 12, 0), 'layers': [(99, 'quartz')],
                               'feats': [('crystals', 'quartz', [3, 10], 4), ('crystals', 'quartz', [13], 2)]},
    'incendium:toxic_heap': {'sky': 'nether', 'land': ('hills', 11, 2), 'layers': [(99, 'blackstone')],
                             'water': (12, 'toxic'), 'feats': [('dots', 6, ['9be04a', '7cc22c'], 0, 11)]},
    'incendium:volcanic_deltas': {'sky': 'nether', 'land': ('flat', 12, 0), 'layers': [(99, 'basalt')],
                                  'feats': [('columns', 'basalt', [2, 6, 12], 5), ('pool', 8, 10, 'lava')]},
    'incendium:weeping_valley': {'sky': 'nether', 'ceil': ('netherrack', 2, 1), 'land': ('canyon', 9, 13, 4, 11),
                                 'layers': [(2, 'soul'), (99, 'netherrack')],
                                 'feats': [('vines', 'crimson', [3, 6, 8, 12], 3, 7)]},
    'incendium:withered_forest': {'sky': 'nether', 'land': ('flat', 13, 0), 'layers': [(2, 'soul'), (99, 'blackstone')],
                                  'feats': [T('dead', [3, 9, 14], 1.0, 'dead', 'ash'), ('dots', 4, ['c8c8c8'])]},
    'nullscape:crystal_peaks': {'sky': 'void', 'land': ('peaks', [(4, 5), (12, 7)], 14), 'layers': [(99, ['3a2e4a', '2e2440', '46385a', '332a44'])],
                                'feats': [('crystals', 'amethyst', [7, 10], 3)]},
    'nullscape:shadowlands': {'sky': 'void', 'land': ('hills', 11, 2), 'layers': [(1, ['4a4058', '3e3650']), (99, 'gloom')],
                              'feats': [('spikes', ['2a2236', '3a3048', '1e1828'], [3, 8, 13], 3, 6), ('dots', 4, ['a080e0', '8060c0'], 0, 10)]},
    'nullscape:void_barrens': {'sky': 'void', 'land': ('float', 2, 9, 10, 3), 'layers': [(99, 'end_stone')],
                               'feats': [('cloud', 11, 6, 3, 'd5da94')]},

    # --- Spawn ------------------------------------------------------------------------------
    'spawn:ant_gardens': {'land': ('flat', 13, 0), 'feats': [
        ('rocks', 'dirt', [3, 10], 3), ('flowers', ['red', 'yellow', 'pink'], 6), ('tufts', 3)]},
    'spawn:cold_island': {'land': ('island', 4, 11, 10, 12, 15), 'layers': 'snow', 'water': (12, 'cold'),
                          'feats': [T('cone', [8], 0.7, 'snowy', 'spruce')]},
    'spawn:deep_warm_ocean': {'water': (6, 'warm'), 'land': ('hills', 14, 1),
                              'layers': [(99, 'sand')], 'feats': [('dots', 6, ['f06a8a', 'f0c040', '9a50e0'], 10, 14)]},
    'spawn:dodo_island': {'land': ('island', 3, 12, 10, 12, 15), 'layers': 'grass', 'water': (12, 'warm'),
                          'feats': [T('round', [5], 0.8), T('palm', [10], 0.8, 'F', 'jungle')]},
    'spawn:rocky_shore': {'land': ('cliff', 7, 9, 15), 'layers': 'stone', 'water': (12, 'ocean'),
                          'feats': [('rocks', 'stone', [9])]},
    'spawn:sandy_island': {'land': ('island', 4, 11, 11, 12, 15), 'layers': 'sand', 'water': (12, 'ocean'),
                           'feats': [('tufts', 2, ['8aa04a'])]},
    'spawn:seagrass_meadow': {'land': ('flat', 14, 0), 'layers': 'sand', 'water': (8, 'warm'),
                              'feats': [('spikes', ['3c8a3a', '4a9a40', '2e7a30'], [1, 3, 5, 8, 10, 12, 14], 2, 4)]},
    'spawn:tide_pool': {'land': ('hills', 12, 1, 4), 'layers': 'stone', 'water': (12, 'ocean'),
                        'feats': [('pool', 4, 6, 'warm'), ('dots', 3, ['f06a2a', 'e04a8a'], 10, 14)]},
    'spawn:tropical_island': {'land': ('island', 3, 12, 11, 12, 15), 'layers': 'sand', 'water': (12, 'warm'),
                              'feats': [T('palm', [5, 10], 0.9, 'F', 'jungle')]},
    'spawn:volcanic_island': {'land': ('peaks', [(7, 4)], 16, 1.2), 'layers': [(99, 'basalt')],
                              'water': (12, 'ocean'), 'feats': [('pool', 7, 8, 'lava'), ('dots', 3, ['8f8b88'], 0, 4)]},
}


def _twilight():
    tw = {'sky': TWI}
    dark = ['1e3a14', '183010', '24441a', '12260c']
    return {
        'twilightforest:clearing': {**tw, 'land': ('flat', 13, 0), 'feats': [('flowers', ['red', 'yellow', 'white'], 6), ('tufts', 4)]},
        'twilightforest:dark_forest': {**tw, 'land': ('flat', 13, 0), 'layers': 'podzol', 'feats': [
            T('big', [1, 9], 1.2, dark, 'dark')]},
        'twilightforest:dark_forest_center': {**tw, 'land': ('flat', 13, 0), 'layers': 'podzol', 'feats': [
            T('big', [0, 11], 1.2, dark, 'dark'), ('dots', 3, ['f0d040'], 6, 12)]},
        'twilightforest:dense_forest': {**tw, 'land': ('flat', 13, 0), 'feats': [
            T('round', [1, 5, 9, 13], 1.0), T('round', [3, 11], 0.7)]},
        'twilightforest:dense_mushroom_forest': {**tw, 'land': ('flat', 13, 0), 'layers': [(1, ['6a5a6a', '7a6a7a', '5a4a5a']), (3, 'dirt'), (99, 'stone')],
                                                 'feats': [T('mushroom', [3], 1.2, 'red_cap', 'stem'), T('mushroom', [11], 1.0, 'brown_cap', 'stem')]},
        'twilightforest:enchanted_forest': {**tw, 'land': ('flat', 13, 0), 'feats': [
            T('round', [3], 1.0, ['40d0e0', '60e8f0', '30b0c8', '80f0ff'], 'oak'),
            T('round', [11], 1.0, ['d060e0', 'e080f0', 'b040c8', 'f0a0ff'], 'oak'),
            ('dots', 6, ['ffffff', 'a0f0ff', 'f0a0ff'], 0, 12)]},
        'twilightforest:final_plateau': {**tw, 'land': ('plateau', 3, 12, 5, 14), 'layers': [(99, ['6a6a62', '5a5a52', '7a7a70'])],
                                         'feats': [('spikes', ['4a4a42'], [6, 9], 1, 2)]},
        'twilightforest:fire_swamp': {**tw, 'land': ('hills', 13, 1, 6), 'layers': 'mud', 'water': (13, 'swamp'),
                                      'feats': [('pool', 3, 5, 'lava'), T('willow', [10], 1.0), ('dots', 4, ['f0a030', 'de7821'], 4, 12)]},
        'twilightforest:firefly_forest': {**tw, 'land': ('flat', 13, 0), 'feats': [
            T('round', [3, 12], 1.0), ('dots', 8, ['f0f060', 'e0ff80'], 2, 12)]},
        'twilightforest:forest': {**tw, 'land': ('flat', 13, 0), 'feats': [T('round', [3, 11], 1.0), ('tufts', 3)]},
        'twilightforest:glacier': {**tw, 'land': ('hills', 10, 2), 'layers': [(3, 'snow'), (99, 'packed_ice')],
                                   'feats': [('spikes', 'ice', [4, 11], 3, 5)]},
        'twilightforest:highlands': {**tw, 'land': ('hills', 11, 2), 'layers': 'podzol', 'feats': [
            T('cone', [3, 12], 1.0, 'F', 'spruce'), ('rocks', 'stone', [7])]},
        'twilightforest:highlands_underground': cave('stone', 'podzol', feats=[('drips', 'stone', [2, 7, 12]), ('mushrooms', 'brown_cap', [5, 10])]),
        'twilightforest:lake': {**tw, 'land': ('canyon', 12, 15, 3, 12), 'water': (12, 'river'), 'feats': [('reeds', 2)]},
        'twilightforest:mushroom_forest': {**tw, 'land': ('flat', 13, 0), 'feats': [
            T('mushroom', [4], 1.0, 'red_cap', 'stem'), T('round', [11], 1.0), ('mushrooms', 'brown_cap', [8, 14])]},
        'twilightforest:oak_savannah': {**tw, 'land': ('flat', 13, 0), 'feats': [T('flat', [4], 1.0, 'F', 'oak'), ('tufts', 6)]},
        'twilightforest:snowy_forest': {**tw, 'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [
            T('cone', [3, 9, 14], 1.0, 'snowy', 'spruce'), ('dots', 6, ['ffffff'])]},
        'twilightforest:spooky_forest': {**tw, 'land': ('flat', 13, 0), 'layers': 'podzol', 'feats': [
            T('dead', [3, 11], 1.0, 'dead', 'dark'), ('dots', 4, ['e8e8e8'], 4, 12), ('mushrooms', ['f08a20'], [7])]},
        'twilightforest:stream': {**tw, 'land': ('canyon', 12, 14, 5, 10), 'water': (13, 'river'), 'feats': [T('round', [2], 0.8)]},
        'twilightforest:swamp': {**tw, 'land': ('hills', 13, 1, 6), 'layers': 'mud', 'water': (13, 'swamp'),
                                 'feats': [T('willow', [4, 12], 1.0), ('reeds', 3)]},
        'twilightforest:thornlands': {**tw, 'land': ('flat', 13, 0), 'layers': [(1, ['6a5a3a', '5a4a2a']), (99, 'stone')],
                                      'feats': [('spikes', ['5a4a2a', '6a5a32', '4a3a22'], [1, 3, 4, 7, 10, 11, 14], 3, 8)]},
        'twilightforest:underground': cave('stone', feats=[('drips', 'stone', [3, 8, 13]), ('dots', 3, ['f0f060'], 4, 11)]),
    }


def _terralith():
    G, SAND = 'grass', 'sand'
    mt = lambda peaks, snow=None, layers='stone', feats=(), sky='day': dict(
        sky=sky, land=('peaks', peaks, 14), layers=layers, **({'snow': snow} if snow else {}), feats=list(feats))
    c = lambda back, floor=None, feats=(): cave(back, floor, feats)
    tl = {
        'alpha_islands': {'land': ('island', 3, 12, 10, 12, 15), 'water': (12, 'ocean'), 'layers': [(1, ['5ac83a', '4ab02e', '62d042']), (3, 'dirt'), (99, 'stone')],
                          'feats': [T('round', [8], 0.9, ['3aa020', '2e8a1a', '48b02a'])]},
        'alpha_islands_winter': {'land': ('island', 3, 12, 10, 12, 15), 'water': (12, 'cold'), 'layers': 'snow',
                                 'feats': [T('round', [8], 0.9, 'snowy')]},
        'alpine_grove': {'land': ('hills', 11, 2), 'layers': 'snow', 'feats': [T('cone', [2, 8, 13], 1.0, 'snowy', 'spruce')]},
        'alpine_highlands': mt([(11, 3)], 7, G, [T('cone', [2, 5], 0.8, 'F', 'spruce')]),
        'amethyst_canyon': {'land': ('canyon', 5, 13, 5, 10), 'layers': 'stone', 'feats': [('crystals', 'amethyst', [7, 9], 4)]},
        'amethyst_rainforest': {'land': ('flat', 13, 0), 'feats': [T('tall', [3, 12], 1.0, 'F', 'jungle'), ('crystals', 'amethyst', [7], 4)]},
        'ancient_sands': {'land': ('spires', 12, (4, 11), 5), 'layers': [(2, 'sand'), (99, 'sandstone')], 'feats': [('cactus', [8], 2)]},
        'arid_highlands': {'land': ('hills', 10, 2), 'layers': [(1, 'G'), (2, 'dirt'), (99, 'red_sandstone')], 'feats': [T('flat', [8], 0.8, 'F', 'acacia'), ('tufts', 3)]},
        'ashen_savanna': {'land': ('hills', 12, 1), 'layers': [(1, 'ash'), (3, 'dirt'), (99, 'stone')], 'feats': [T('flat', [5], 1.0, 'F', 'acacia'), ('dots', 5, ['8f8b88'])]},
        'basalt_cliffs': {'land': ('cliff', 8, 5, 15), 'layers': [(99, 'basalt')], 'water': (12, 'ocean'), 'feats': [('columns', 'basalt', [10], 9)]},
        'birch_taiga': {'land': ('flat', 13, 0), 'feats': [T('narrow', [3, 12], 1.0, 'F', 'birch'), T('cone', [8], 1.0, ['2e422a', '364e32', '243522'], 'spruce')]},
        'blooming_plateau': {'land': ('plateau', 4, 13, 8, 13), 'feats': [('flowers', ['red', 'yellow', 'pink', 'white'], 8)]},
        'blooming_valley': {'land': ('canyon', 7, 12, 4, 11), 'feats': [('flowers', ['pink', 'purple', 'yellow'], 7), T('round', [1], 0.7)]},
        'brushland': {'land': ('hills', 12, 1), 'feats': [T('bush', [2, 6, 13]), ('tufts', 5)]},
        'bryce_canyon': {'land': ('spires', 13, (2, 7, 12), 3), 'layers': [(1, 'red_sand'), (99, 'red_sand')], 'strata': TC},
        'caldera': {'land': ('crater', 7, 13, 4, 11, 11), 'layers': [(1, 'G'), (99, 'stone')], 'water': (11, 'river'), 'feats': [T('cone', [0, 15], 0.6, 'F', 'spruce')]},
        'cave/andesite_caves': c('andesite'),
        'cave/deep_caves': c('deepslate', feats=[('drips', 'deepslate', [3, 9, 13], 2, 4)]),
        'cave/diorite_caves': c('diorite'),
        'cave/frostfire_caves': c('packed_ice', [(1, 'magma'), (99, 'stone')], [('drips', 'ice', [2, 6, 11], 2, 4), ('dots', 3, ['f0a030'], 6, 11)]),
        'cave/fungal_caves': c('stone', [(1, ['6a5a6a', '7a6a7a']), (99, 'stone')], [('mushrooms', 'red_cap', [3, 12]), ('mushrooms', ['50c0e0', '70e0f0'], [7]), ('dots', 4, ['80e0f0'], 4, 11)]),
        'cave/granite_caves': c('granite'),
        'cave/infested_caves': c('stone', feats=[('dots', 7, ['e8e8e8', 'd0d0d0'], 3, 11), ('drips', 'stone', [4, 10])]),
        'cave/mantle_caves': c('deepslate', [(1, 'magma'), (99, 'blackstone')], [('pool', 4, 9, 'lava')]),
        'cave/thermal_caves': c('basalt', [(1, 'magma'), (99, 'basalt')], [('dots', 6, ['d8d8d8', 'eeeeee'], 3, 11), ('pool', 7, 9, 'lava')]),
        'cave/tuff_caves': c('tuff', feats=[('drips', 'tuff', [2, 8, 13])]),
        'cave/underground_jungle': c('stone', 'moss', [('vines', ['3a6a2a', '2e5a22', '4a7a32'], [1, 3, 7, 10, 14], 2, 6), T('bush', [5]), T('bush', [12])]),
        'cloud_forest': {'land': ('hills', 9, 2), 'feats': [T('round', [3, 12], 1.0), ('cloud', 0, 9, 6), ('cloud', 9, 10, 6)]},
        'cold_shrubland': {'sky': 'overcast', 'land': ('hills', 12, 1), 'feats': [T('bush', [3, 9, 13]), ('tufts', 4)]},
        'deep_warm_ocean': {'water': (5, 'warm'), 'land': ('hills', 14, 1), 'layers': 'sand', 'feats': [('spikes', ['f06a8a', 'f0c040', '9a50e0'], [3, 8, 12], 1, 3)]},
        'desert_canyon': {'land': ('canyon', 5, 13, 6, 10), 'layers': [(1, 'sand'), (99, 'sandstone')], 'strata': ['sandstone', 'sand', 'sandstone', 'red_sandstone']},
        'desert_oasis': {'land': ('canyon', 11, 13, 5, 10), 'layers': 'sand', 'water': (12, 'warm'), 'feats': [T('palm', [3], 0.9, 'F', 'jungle'), T('bush', [12])]},
        'desert_spires': {'land': ('spires', 12, (3, 10), 2), 'layers': [(2, 'sand'), (99, 'sandstone')], 'feats': [('cactus', [7], 2)]},
        'emerald_peaks': mt([(6, 2), (13, 5)], 6, 'stone', [('dots', 5, ['17dd62', '0aa040'], 6, 16)]),
        'forested_highlands': {'land': ('hills', 11, 2), 'feats': [T('round', [2, 12], 1.0), T('cone', [7], 0.9, 'F', 'spruce')]},
        'fractured_savanna': {'land': ('cliff', 7, 7, 12), 'layers': [(1, 'G'), (99, 'stone')], 'feats': [T('flat', [3], 0.8, 'F', 'acacia'), ('tufts', 3)]},
        'frozen_cliffs': {'land': ('cliff', 8, 4, 15), 'layers': [(2, 'snow'), (99, 'packed_ice')], 'water': (12, 'cold'), 'feats': [('rocks', 'ice', [12])]},
        'glacial_chasm': {'land': ('canyon', 4, 14, 6, 9), 'layers': [(1, 'snow'), (99, 'packed_ice')], 'feats': [('drips', 'ice', [6, 9], 1, 2)]},
        'granite_cliffs': {'land': ('cliff', 9, 4, 12), 'layers': [(1, 'G'), (99, 'granite')], 'feats': [T('round', [3], 0.7)]},
        'gravel_beach': {'land': ('cliff', 9, 11, 15), 'layers': 'gravel', 'water': (12, 'ocean')},
        'gravel_desert': {'land': ('hills', 12, 1), 'layers': 'gravel', 'feats': [T('dead', [10], 0.6, 'dead', 'oak'), ('rocks', 'stone', [4])]},
        'haze_mountain': mt([(8, 3)], None, G, [T('round', [3, 13], 0.8)], 'haze'),
        'highlands': {'land': ('hills', 10, 2), 'feats': [('tufts', 6), ('rocks', 'stone', [10])]},
        'hot_shrubland': {'land': ('hills', 12, 1), 'feats': [T('bush', [2, 8, 13]), T('flat', [5], 0.6, 'F', 'acacia')]},
        'ice_marsh': {'land': ('hills', 13, 1, 5), 'layers': 'snow', 'water': (13, 'ice'), 'feats': [('reeds', 4, '8a9a6a', '6a5a3a')]},
        'jungle_mountains': mt([(5, 3), (12, 5)], None, G, [T('round', [5], 0.8, 'F', 'jungle'), T('round', [12], 0.8, 'F', 'jungle')]),
        'lavender_forest': {'land': ('flat', 13, 0), 'feats': [T('round', [3, 11], 1.0, 'lavender'), ('flowers', ['lavender'], 4)]},
        'lavender_valley': {'land': ('canyon', 9, 12, 3, 12), 'feats': [('flowers', ['lavender', 'purple'], 12)]},
        'lush_desert': {'land': ('hills', 12, 1), 'layers': 'sand', 'feats': [('cactus', [4], 3), T('bush', [10]), ('flowers', ['yellow', 'orange'], 4)]},
        'lush_valley': {'land': ('canyon', 7, 12, 4, 11), 'feats': [T('round', [6], 0.9), ('tufts', 6), ('flowers', ['white', 'yellow'], 3)]},
        'mirage_isles': {'sky': 'dusk', 'water': (11, 'ocean'), 'land': ('island', 6, 11, 9, 11, 15), 'layers': 'sand',
                         'feats': [T('palm', [8], 0.7, 'F', 'jungle'), ('cloud', 1, 7, 3, 'f2c8a0')]},
        'moonlight_grove': {'sky': 'night', 'land': ('flat', 13, 0), 'feats': [T('round', [3, 12], 1.0), ('flowers', ['cyan', 'white'], 5)]},
        'moonlight_valley': {'sky': 'night', 'land': ('canyon', 8, 12, 4, 11), 'feats': [('flowers', ['cyan', 'lavender', 'white'], 8)]},
        'orchid_swamp': {'land': ('hills', 13, 1, 6), 'layers': 'mud', 'water': (13, 'swamp'), 'feats': [T('willow', [4], 1.0), ('flowers', ['blue', 'pink'], 6)]},
        'painted_mountains': {'land': ('peaks', [(4, 4), (12, 3)], 14), 'layers': [(1, 'G'), (99, 'stone')], 'strata': TC},
        'red_oasis': {'land': ('canyon', 11, 13, 5, 10), 'layers': 'red_sand', 'water': (12, 'warm'), 'feats': [T('palm', [3], 0.9, 'F', 'jungle')]},
        'rocky_jungle': {'land': ('hills', 12, 1), 'feats': [T('tall', [3], 1.0, 'F', 'jungle'), ('rocks', 'stone', [8], 3), T('bush', [13])]},
        'rocky_mountains': mt([(5, 2), (12, 4)], 5, 'stone', [T('cone', [1, 15], 0.6, 'F', 'spruce')]),
        'rocky_shrubland': {'land': ('hills', 12, 1), 'layers': [(1, 'G'), (99, 'stone')], 'feats': [('rocks', 'stone', [3, 11]), T('bush', [7])]},
        'sakura_grove': {'land': ('flat', 13, 0), 'feats': [T('round', [3, 12], 1.0, 'cherry', 'cherry'), ('flowers', ['pink'], 5)]},
        'sakura_valley': {'land': ('canyon', 10, 14, 6, 9), 'water': (13, 'river'), 'feats': [T('round', [2, 13], 1.0, 'cherry', 'cherry')]},
        'sandstone_valley': {'land': ('canyon', 6, 12, 5, 10), 'layers': [(1, 'G'), (99, 'sandstone')], 'feats': [('tufts', 3)]},
        'savanna_badlands': {'land': ('plateau', 6, 15, 7, 12), 'layers': [(1, 'G'), (99, 'red_sand')], 'strata': TC, 'feats': [T('flat', [10], 0.7, 'F', 'acacia')]},
        'savanna_slopes': {'land': ('hills', 10, 3), 'feats': [T('flat', [4], 0.9, 'F', 'acacia'), ('tufts', 4)]},
        'scarlet_mountains': mt([(8, 3)], None, G, [T('round', [3, 13], 0.8, 'maple'), T('round', [8], 0.7, 'maple')]),
        'shrubland': {'land': ('hills', 12, 1), 'feats': [T('bush', [3, 10]), T('round', [7], 0.6), ('tufts', 4)]},
        'shield': {'land': ('hills', 12, 1), 'layers': [(1, 'G'), (99, 'granite')], 'water': (13, 'river'), 'feats': [T('cone', [2, 9], 1.0, 'F', 'spruce'), ('rocks', 'granite', [13])]},
        'shield_clearing': {'land': ('hills', 12, 1), 'layers': [(1, 'G'), (99, 'granite')], 'feats': [T('cone', [13], 0.9, 'F', 'spruce'), ('rocks', 'granite', [5]), ('tufts', 4)]},
        'siberian_grove': {'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [T('narrow', [3, 12], 1.0, 'snowy', 'birch'), T('cone', [8], 0.9, 'snowy', 'spruce')]},
        'siberian_taiga': {'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [T('cone', [2, 7, 12], 1.1, 'snowy', 'spruce'), ('dots', 5, ['ffffff'])]},
        'skylands_autumn': float_isle([T('round', [5], 0.9, 'autumn'), T('round', [10], 0.8, 'maple')]),
        'skylands_spring': float_isle([T('round', [7], 0.9, 'cherry', 'cherry')], feats=[('flowers', ['pink', 'white'], 3)]),
        'skylands_summer': float_isle([T('round', [5, 10], 0.9)]),
        'skylands_winter': float_isle([T('cone', [6, 10], 0.8, 'snowy', 'spruce')], layers='snow'),
        'snowy_badlands': {'land': ('plateau', 5, 14, 6, 12), 'layers': [(2, 'snow'), (99, 'red_sand')], 'strata': TC},
        'snowy_cherry_grove': {'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [T('round', [4, 11], 1.0, 'cherry', 'cherry')]},
        'snowy_maple_forest': {'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [T('round', [3, 12], 1.0, 'maple'), T('round', [8], 0.8, 'autumn')]},
        'snowy_shield': {'land': ('hills', 12, 1), 'layers': [(2, 'snow'), (99, 'granite')], 'feats': [T('cone', [3, 11], 1.0, 'snowy', 'spruce'), ('rocks', 'granite', [7])]},
        'steppe': {'land': ('flat', 12, 0), 'feats': [('tufts', 7, ['a8a050', '98904a']), ('cloud', 2, 6, 5)]},
        'stony_spires': {'land': ('spires', 13, (2, 7, 12), 2), 'layers': 'stone', 'feats': [('tufts', 2)]},
        'temperate_highlands': {'land': ('hills', 10, 2), 'feats': [T('round', [3], 0.9), T('narrow', [11], 0.9, 'F', 'birch')]},
        'tropical_jungle': {'land': ('flat', 13, 0), 'feats': [T('tall', [2, 11], 1.2, 'F', 'jungle'), T('bush', [7])]},
        'valley_clearing': {'land': ('canyon', 8, 12, 3, 12), 'feats': [('flowers', ['yellow', 'white'], 4), ('tufts', 4), T('round', [1], 0.6)]},
        'volcanic_crater': {'land': ('crater', 6, 12, 5, 10, 10), 'layers': [(99, 'basalt')], 'water': (11, 'lava'), 'feats': [('dots', 4, ['8f8b88'], 0, 6)]},
        'volcanic_peaks': {'land': ('peaks', [(8, 3)], 14), 'layers': [(99, 'basalt')], 'snow': 5, 'feats': [('pool', 8, 8, 'lava'), ('dots', 4, ['8f8b88'], 0, 3)]},
        'warm_river': {'land': ('canyon', 11, 14, 5, 10), 'layers': 'sand', 'water': (12, 'warm'), 'feats': [T('palm', [2], 0.7, 'F', 'jungle')]},
        'warped_mesa': {'land': ('plateau', 3, 12, 5, 12), 'layers': [(1, ['16a8a0', '14b485']), (99, 'stone')],
                        'strata': [['3a7a8a'], ['4a5a8a'], ['6a4a8a'], ['2a6a7a'], ['5a6a9a']]},
        'white_cliffs': {'land': ('cliff', 9, 5, 15), 'layers': [(1, 'G'), (99, 'chalk')], 'water': (12, 'ocean')},
        'white_mesa': {'land': ('plateau', 4, 13, 6, 12), 'layers': [(1, 'sand'), (99, 'calcite')], 'strata': ['calcite', 'diorite', 'calcite', ['d0b0a0']]},
        'windswept_spires': {'sky': 'overcast', 'land': ('spires', 12, (2, 7, 12), 2), 'layers': 'stone', 'snow': 5},
        'wintry_forest': {'land': ('flat', 13, 0), 'layers': 'snow', 'feats': [T('cone', [3, 12], 1.0, 'snowy', 'spruce'), T('round', [8], 0.8, 'snowy')]},
        'wintry_lowlands': {'land': ('canyon', 12, 13, 6, 11), 'layers': 'snow', 'water': (12, 'ice'), 'feats': [T('cone', [2], 0.7, 'snowy', 'spruce')]},
        'yellowstone': {'land': ('flat', 12, 0), 'layers': [(1, ['c8a850', 'd8b860', 'b89840']), (99, 'stone')], 'feats': [
            ('pool', 2, 6, ['2aa0c0', '40b8d0']), ('pool', 9, 13, ['e08a20', 'f0a030']), ('spikes', ['e8e8e8', 'f4f4f4', 'd8d8d8'], [4, 11], 3, 6)]},
        'yosemite_cliffs': {'land': ('cliff', 10, 2, 13), 'layers': [(99, ['c8c8c0', 'b8b8b0', 'd4d4cc', 'a8a8a0'])], 'feats': [T('cone', [12, 15], 0.8, 'F', 'spruce')]},
        'yosemite_lowlands': {'land': ('flat', 13, 0), 'feats': [T('cone', [2, 8], 1.0, 'F', 'spruce'), ('tufts', 4), ('flowers', ['yellow'], 2)]},
    }
    return {f'terralith:{k}': v for k, v in tl.items()}


S.update(_twilight())
S.update(_terralith())

def _undergarden():
    """A dark cavern world: depthrock under a rock ceiling, deepturf floor, virulent-mix seas."""
    rock = ['625c56', '57514b', '6e6862', '4c4743']
    soil = ['3a2f26', '30271f', '45382d', '2a221b']
    shiver = ['8ea6b8', '7e96a8', '9eb6c8', '6e8698']
    tremble = ['5a4a42', '4e3f38', '66554c', '443630']
    virulent = ['2a5a6a', '24505e', '306878', '1e4652']
    smog = ['8a8270', '7a7262', '9a9280', '6a6252']
    smog_leaf = ['5a8a6a', '4e7a5e', '68987a', '426a52']
    wiggle = ['9a6238', '8a542e', 'aa7044', '7a4826']
    grongle = ['5a3a5a', '4a2e4a', '6a466a', '3e2440']
    turf = [(1, 'G'), (2, soil), (99, rock)]
    frost = [(1, 'G'), (99, shiver)]
    caps = {'blood': ['a02020', '8a1818', 'b83030', '701010'], 'indigo': ['3a3aa0', '2e2e8a', '4a4ab8', '5a5ac8'],
            'ink': ['4a3e5a', '56486a', '3e3450', 'd8d8e0'], 'veil': ['c8b870', 'b8a860', 'd8c880', 'a89850']}
    ug = lambda floor, feats, land=('hills', 12, 1, 7), back=rock: cave(back, floor, feats, land=land)

    def sea(floor, water, feats=()):
        s = ug(floor, feats, ('hills', 14, 1, 5))
        s['water'] = (10, water)
        return s

    def bog(cap):
        s = ug(turf, [T('mushroom', [3], 1.0, caps[cap], 'stem'), T('mushroom', [12], 0.8, caps[cap], 'stem'),
                      ('mushrooms', caps[cap], [8])], ('hills', 13, 1, 6))
        s['water'] = (13, virulent)
        return s

    ug_ = {
        'ancient_sea': sea(turf, virulent, [('dots', 3, ['5ac06a', '7ae08a'], 11, 15)]),
        'barren_abyss': ug(turf, [('rocks', rock, [4, 11]), ('drips', rock, [3, 8, 13], 1, 3)], ('canyon', 9, 14, 5, 10)),
        'blood_mushroom_bog': bog('blood'),
        'dead_sea': sea([(99, rock)], virulent, [('rocks', rock, [3])]),
        'dense_forest': ug(turf, [T('tall', [1, 6, 11], 1.0, smog_leaf, smog), T('round', [14], 0.8, smog_leaf, smog)], ('flat', 13, 0)),
        'depths': ug([(1, 'G'), (99, 'deepslate')], [('drips', 'deepslate', [2, 7, 12], 2, 4), ('rocks', rock, [9])],
                     ('hills', 12, 1, 5), 'deepslate'),
        'forgotten_field': ug(turf, [('tufts', 7, ['8aa88a', '7a987a']), ('rocks', rock, [10]),
                                    ('flowers', ['white', 'cyan'], 3)], ('flat', 13, 0)),
        'frostfields': ug(frost, [('spikes', 'ice', [4, 11], 2, 3), ('dots', 4, ['ffffff'], 3, 11)], back=shiver),
        'frosty_smogstem_forest': ug(frost, [T('tall', [3, 11], 1.0, 'snowy', smog)], ('flat', 13, 0), shiver),
        'gronglegrowth': ug(turf, [T('big', [3], 1.1, ['3a8a3a', '2e7a2e', '48a048', '246a24'], grongle),
                                    T('round', [12], 0.9, ['3a8a3a', '2e7a2e', '48a048'], grongle)], ('flat', 13, 0)),
        'icy_sea': sea(frost, 'ice', [('spikes', 'ice', [3, 12], 1, 2)]),
        'indigo_mushroom_bog': bog('indigo'),
        'infected_depths': ug([(99, rock)], [('crystals', ['c02a2a', 'e04040', '901818'], [4, 11], 4),
                                             ('dots', 5, ['e04040', 'f06060'], 3, 11)]),
        'ink_mushroom_bog': bog('ink'),
        'puff_mushroom_forest': ug(turf, [('mushrooms', ['e8e8e0', 'd8d8d0', 'f4f4ee'], [2, 5, 9, 13]),
                                          ('dots', 6, ['e8e8e0', 'c8c8c0'], 4, 11)], ('flat', 13, 0)),
        'rogdorium_grove': ug(turf, [T('round', [3, 12], 1.0, 'F', smog), ('crystals', ['4a7ae0', '6a9af0', '3a5ac0'], [8], 3)],
                              ('flat', 13, 0)),
        'smog_spires': ug([(99, tremble)], [('dots', 7, ['8a8a8a', 'a0a0a0', '6a6a6a'], 3, 9)],
                          ('spires', 13, (2, 7, 12), 4), tremble),
        'smogstem_forest': ug(turf, [T('tall', [3, 11], 1.0, smog_leaf, smog), ('tufts', 3)], ('flat', 13, 0)),
        'veil_mushroom_bog': bog('veil'),
        'wigglewood_forest': ug(turf, [T('narrow', [2, 7, 12], 1.0, 'F', wiggle), ('tufts', 3)], ('flat', 13, 0)),
    }
    return {f'undergarden:{k}': v for k, v in ug_.items()}


S.update({
    'autumnity:maple_forest': {'land': ('flat', 13, 0), 'feats': [
        T('round', [3], 1.0, 'maple'), T('round', [8], 0.9, 'autumn'), T('round', [13], 1.0, 'gold'),
        ('dots', 3, ['d8602e', 'e0a838'], 12, 13)]},
    'autumnity:pumpkin_fields': {'land': ('flat', 13, 0), 'feats': [
        ('rocks', ['e08a20', 'd07a18', 'f09a30'], [3, 9], 2), ('rocks', ['e08a20', 'd07a18'], [13], 1),
        ('tufts', 5), T('round', [6], 0.7, 'autumn')]},
    'cyberspace:cyberspace_biome': {'sky': '06060f', 'sun': False, 'land': ('flat', 12, 0),
                                    'layers': [(1, ['20e0e0', '10c0c0', '40f0f0']), (99, ['101828', '0c1420', '141c30'])],
                                    'feats': [('columns', ['1a2a40', '20e0e0', '1a2a40'], [3, 12], 5),
                                              ('dots', 8, ['20e0e0', 'e020e0', '40f0f0'], 0, 11)]},
    'fishofthieves:tropical_island': {'land': ('island', 3, 12, 10, 12, 15), 'layers': 'sand', 'water': (12, 'warm'),
                                      'feats': [T('palm', [5, 11], 1.0, 'F', 'jungle'), ('rocks', ['8a6a3a', '6a4a2a'], [8], 1)]},
})
S.update(_undergarden())


def _vanilla():
    """The game's own biomes."""
    G = [(2, 'G'), (3, 'dirt'), (99, 'stone')]
    SNOW, STONE = [(1, 'snow'), (99, 'stone')], [(99, 'stone')]
    NETHER = [(99, 'netherrack')]

    def sea(kind, floor, deep=False, feats=(), **kw):
        return {'land': ('hills', 15 if deep else 13, 1, 6), 'layers': floor, 'water': (6 if deep else 8, kind), 'feats': list(feats), **kw}

    def wood(*feats, **kw):
        return {'land': ('flat', 13, 0), 'feats': list(feats), **kw}

    def peak(tops, layers, feats=(), **kw):
        return {'land': ('peaks', tops, 14), 'layers': layers, 'feats': list(feats), **kw}

    def isle(x0, x1, y, depth, feats=()):
        return {'sky': 'end', 'land': ('float', x0, x1, y, depth), 'layers': [(99, 'end_stone')], 'feats': list(feats)}

    CHORUS = [('columns', ['8e678d', '7a567a', 'a07aa0'], [5, 10], 5), ('dots', 4, ['f0d8f0', 'c8a0c8'], 3, 6)]
    v = {
        'plains': {'land': ('hills', 12, 1), 'feats': [('tufts', 5), ('flowers', ['yellow', 'red'], 3)]},
        'sunflower_plains': {'land': ('hills', 12, 1), 'feats': [('reeds', 5, '5a8a2a', 'f6c81a'), ('tufts', 3)]},
        'meadow': {'land': ('hills', 10, 2), 'layers': G, 'feats': [('flowers', ['white', 'blue', 'yellow', 'pink'], 9)]},
        'forest': wood(T('round', [3, 12], 1.0), T('round', [8], 0.9, 'F', 'birch')),
        'flower_forest': wood(T('round', [4, 12], 0.9), ('flowers', ['red', 'pink', 'white', 'blue', 'yellow', 'orange'], 9)),
        'birch_forest': wood(T('round', [3, 8, 13], 1.0, 'F', 'birch')),
        'old_growth_birch_forest': wood(T('tall', [3, 8, 13], 1.1, 'F', 'birch')),
        'dark_forest': wood(T('big', [3, 12], 1.0, 'F', 'dark'), T('mushroom', [8], 0.8, 'red_cap', 'stem')),
        'cherry_grove': {'land': ('hills', 12, 1), 'feats': [T('round', [4, 11], 1.1, 'cherry', 'cherry'), ('flowers', ['pink'], 7)]},
        'taiga': wood(T('cone', [3, 8, 13], 1.0, 'F', 'spruce')),
        'snowy_taiga': wood(T('cone', [3, 8, 13], 1.0, 'snowy', 'spruce'), layers='snow'),
        'old_growth_pine_taiga': wood(T('tall', [3, 9], 1.2, 'F', 'spruce'), ('rocks', 'moss', [13]), layers='podzol'),
        'old_growth_spruce_taiga': wood(T('cone', [4, 11], 1.4, 'F', 'spruce'), layers='podzol'),
        'jungle': wood(T('big', [3, 12], 1.1, 'F', 'jungle'), T('bush', [8]), ('vines', '3f7a1c', [2, 13], 2, 4)),
        'sparse_jungle': wood(T('round', [4], 1.1, 'F', 'jungle'), T('bush', [11]), ('tufts', 4)),
        'bamboo_jungle': wood(('columns', ['6a9a22', '5a8a1a', '7aaa2e'], [2, 5, 9, 12], 3), ('dots', 6, ['8ac03a', '5a8a1a'], 2, 8), layers='podzol'),
        'swamp': {'land': ('hills', 13, 1, 6), 'layers': 'mud', 'water': (13, 'swamp'), 'feats': [T('willow', [5], 1.0), ('reeds', 3)]},
        'mangrove_swamp': {'land': ('hills', 14, 1, 5), 'layers': 'mud', 'water': (13, 'swamp'), 'feats': [T('willow', [4, 11], 1.0, 'F', 'red')]},
        'savanna': wood(T('flat', [4, 12], 1.0, 'F', 'acacia'), ('tufts', 5)),
        'savanna_plateau': {'land': ('plateau', 3, 13, 8, 12), 'layers': G, 'feats': [T('flat', [8], 0.9, 'F', 'acacia'), ('tufts', 4)]},
        'windswept_savanna': {'land': ('cliff', 8, 6, 12), 'layers': G, 'feats': [T('flat', [4], 0.8, 'F', 'acacia'), ('rocks', 'stone', [12])]},
        'windswept_hills': {'land': ('hills', 8, 3, 9), 'layers': [(1, 'G'), (99, 'stone')], 'feats': [T('cone', [4], 0.7, 'F', 'spruce')]},
        'windswept_gravelly_hills': {'land': ('hills', 8, 3, 9), 'layers': 'gravel', 'feats': [T('cone', [12], 0.6, 'F', 'spruce')]},
        'windswept_forest': {'land': ('hills', 9, 3, 9), 'layers': [(1, 'G'), (99, 'stone')], 'feats': [T('cone', [2, 6], 0.8, 'F', 'spruce'), T('round', [12], 0.8)]},
        'stony_peaks': peak([(5, 3), (12, 6)], [(99, 'calcite')], [('rocks', 'stone', [8])]),
        'jagged_peaks': peak([(3, 5), (8, 1), (13, 4)], SNOW, snow=8),
        'frozen_peaks': peak([(5, 3), (12, 5)], [(1, 'snow'), (99, 'packed_ice')], snow=10),
        'snowy_slopes': {'land': ('cliff', 9, 5, 13), 'layers': SNOW, 'snow': 16},
        'grove': {'land': ('hills', 11, 3), 'layers': 'snow', 'feats': [T('cone', [3, 10], 1.0, 'snowy', 'spruce')]},
        'snowy_plains': {'sky': 'overcast', 'land': ('hills', 12, 1), 'layers': 'snow', 'feats': [T('cone', [12], 0.7, 'snowy', 'spruce')]},
        'ice_spikes': {'land': ('spires', 12, (3, 8, 13), 3), 'layers': [(99, 'packed_ice')]},
        'desert': {'land': ('hills', 12, 1), 'layers': 'sand', 'feats': [('cactus', [4], 4), ('cactus', [11], 3)]},
        'badlands': {'land': ('plateau', 4, 12, 5, 12), 'strata': TC, 'layers': [(1, 'red_sand'), (99, 'red_sandstone')]},
        'eroded_badlands': {'land': ('spires', 13, (3, 7, 12), 4), 'strata': TC, 'layers': [(1, 'red_sand'), (99, 'red_sandstone')]},
        'wooded_badlands': {'land': ('plateau', 3, 13, 8, 12), 'layers': [(1, 'G'), (99, TC)], 'feats': [T('round', [6, 11], 0.8)]},
        'mushroom_fields': {'land': ('hills', 12, 1), 'layers': [(2, ['6f6265', '7b6d73', '635760', '857a7e']), (3, 'dirt'), (99, 'stone')],
                            'feats': [T('mushroom', [4], 1.0, 'red_cap', 'stem'), T('mushroom', [11], 1.0, 'brown_cap', 'stem')]},
        'beach': {'land': ('cliff', 8, 11, 15), 'layers': 'sand', 'water': (12, 'ocean')},
        'snowy_beach': {'sky': 'overcast', 'land': ('cliff', 8, 11, 15), 'layers': [(1, 'snow'), (99, 'sand')], 'water': (12, 'cold')},
        'stony_shore': {'land': ('cliff', 8, 8, 15), 'layers': STONE, 'water': (12, 'ocean')},
        'river': {'land': ('canyon', 11, 14, 4, 11), 'water': (12, 'river'), 'feats': [('reeds', 3)]},
        'frozen_river': {'land': ('canyon', 11, 14, 4, 11), 'layers': 'snow', 'water': (12, 'ice')},
        'ocean': sea('ocean', 'gravel'), 'deep_ocean': sea('ocean', 'gravel', True),
        'warm_ocean': sea('warm', 'sand', feats=[('dots', 5, ['f04a6a', 'f0c030', 'a050e0'], 12, 14)]),
        'lukewarm_ocean': sea('warm', 'sand'), 'deep_lukewarm_ocean': sea('warm', 'sand', True),
        'cold_ocean': sea('cold', 'gravel', sky='overcast'), 'deep_cold_ocean': sea('cold', 'gravel', True, sky='overcast'),
        'frozen_ocean': sea('cold', 'gravel', sky='overcast', feats=[('rocks', 'packed_ice', [4, 11], 3)]),
        'deep_frozen_ocean': sea('cold', 'gravel', True, sky='overcast', feats=[('rocks', 'packed_ice', [8], 4)]),
        'dripstone_caves': cave('stone', [(99, ['866b5c', '7a6052', '947a6a'])], [('drips', ['866b5c', '7a6052'], [3, 6, 10, 13], 2, 4), ('spikes', ['866b5c', '947a6a'], [4, 11], 2, 4)]),
        'lush_caves': cave('stone', 'moss', [('vines', '6aa02a', [3, 7, 12], 2, 5), ('dots', 4, ['f0a838', 'f0c060'], 3, 8), ('flowers', ['pink'], 3)], 'moss'),
        'deep_dark': cave('deepslate', 'sculk', [('dots', 6, ['1a8a98', '2ab8c8'], 10, 15)]),
        'nether_wastes': {'sky': 'nether', 'ceil': ('netherrack', 2, 1), 'land': ('canyon', 11, 14, 5, 10), 'layers': NETHER, 'water': (12, 'lava'),
                          'feats': [('drips', ['f0c060', 'e0a040'], [4, 12], 1, 2)]},
        'crimson_forest': {'sky': 'nether', 'land': ('flat', 13, 0), 'layers': [(1, 'crimson'), (99, 'netherrack')], 'feats': [T('mushroom', [4, 12], 1.0, 'crimson', 'crimson')]},
        'warped_forest': {'sky': '1a0a1e', 'sun': False, 'land': ('flat', 13, 0), 'layers': [(1, 'warped'), (99, 'netherrack')], 'feats': [T('mushroom', [4, 12], 1.0, 'warped', 'warped')]},
        'soul_sand_valley': {'sky': '1b4745', 'sun': False, 'land': ('canyon', 9, 13, 5, 10), 'layers': [(99, 'soul')], 'feats': [('columns', ['d8d2b0', 'c4be9c'], [12], 6)]},
        'basalt_deltas': {'sky': '685f70', 'sun': False, 'land': ('spires', 13, (3, 7, 12), 5), 'layers': [(99, 'basalt')], 'feats': [('dots', 6, ['d14f0c', 'f0a030'], 12, 16)]},
        'the_end': isle(1, 14, 10, 4, [('columns', 'obsidian', [4, 11], 3)]), 'end_highlands': isle(1, 14, 10, 5, CHORUS),
        'end_midlands': isle(1, 14, 11, 4), 'end_barrens': isle(2, 9, 12, 3), 'small_end_islands': isle(5, 10, 8, 3),
        'the_void': {'sky': 'void', 'land': ('float', 4, 11, 11, 1), 'layers': STONE},
    }
    return {f'minecraft:{k}': x for k, x in v.items()}


S.update(_vanilla())

S.update({
    'exile_frontier:scintillant_sands': {'land': ('hills', 12, 1), 'layers': 'sand', 'feats': [('crystals', 'amethyst', [4, 11], 4), ('dots', 5, ['f4f4ff', 'b090f0', '40d0e0'], 11, 14)]},
    'exile_wilderness:boundary_sea': {'sky': 'haze', 'land': ('hills', 15, 1, 6), 'layers': 'stone', 'water': (7, 'cold')},
    'exile_wilderness:core': {'sky': '1a0604', 'sun': False, 'ceil': ('magma', 2, 1), 'land': ('canyon', 10, 14, 4, 11), 'layers': [(99, 'magma')], 'water': (12, 'lava')},
    'exile_wilderness:foxfire_hollows': {'sky': 'night', 'land': ('canyon', 9, 13, 4, 11), 'layers': 'podzol', 'feats': [T('mushroom', [4], 0.8, 'glow', 'stem'), ('dots', 7, ['8af0d0', '50c0a0'], 8, 13)]},
    'exile_wilderness:sky_isle': float_isle([T('round', [8], 0.9)]),
    'exile_wilderness:welkin': {'sky': 'day', 'land': ('float', 5, 11, 11, 3), 'layers': 'grass', 'feats': [('cloud', 1, 6, 4), ('cloud', 10, 8, 4), ('cloud', 4, 14, 5)]},
})
