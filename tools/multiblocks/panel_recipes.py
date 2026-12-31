"""Each column follows the frame grades. Letters locate real parts in the assembly."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Panel:
    part: str
    purpose: str
    # One layout and list of working parts (A, B, D, E) per grade.
    designs: tuple[tuple[str, str], ...]

    def name(self, grade):
        # Retain unprefixed identifiers in saved inventories and mounted face racks.
        if grade == 'primitive' and self.part == 'hand_crank':
            return self.part
        if grade == 'brass' and self.part in ('operator_panel', 'signal_interface',
                                               'mechanical_power_receiver', 'alternator_module'):
            return self.part
        return grade + '_' + self.part


PANELS = {
    'input': Panel('input_hatch', 'Draw stock through the intake', (
        ('SAS/BCB', 'woven_panel rope_hinge'),
        ('SAS/BCB/ P ', 'create:chute brass_spring'),
        ('SAAS/BCDP/ PP ', 'create:chute bronze_spring create:filter'),
        ('SAAS/PBBP/RCDR/S  S', 'create:chute steel_spring create:smart_chute'),
        ('SPAPS/RB BR/ RDC / PEP / S S ', 'create:smart_chute steel_spring create:filter createaddition:servo_motor'),
        ('SPAAPS/RB  BR/ RDDR / PEC P/ RPPR / S  S ', 'create:smart_chute nickel_spring create:filter oritech:superconductor'),
    )),
    'output': Panel('output_hatch', 'Feed the discharge belt', (
        ('BCB/SAS', 'create:belt_connector create:shaft'),
        (' P /BCB/SAS', 'create:belt_connector copper_gear'),
        (' PP /BCDB/SAAS', 'create:belt_connector bronze_gear create:shaft'),
        ('S  S/RCDR/PBBP/SAAS', 'create:belt_connector steel_gear actuator'),
        (' S S / PEP / RDC /RB BR/SPAPS', 'create:belt_connector steel_gear create:brass_funnel createaddition:servo_motor'),
        (' S  S / RPPR / PEC P/ RDDR /RB  BR/SPAAPS', 'create:belt_connector steel_gear actuator oritech:superconductor'),
    )),
    'fluid': Panel('fluid_hatch', 'Regulate the sealed inlet', (
        ('SAS/BCB', 'clay_cauldron exile_tinkers:cordage'),
        ('SAS/PCP/SBS', 'create:fluid_pipe create:fluid_valve'),
        ('SAAS/PBCP/SRDS', 'create:fluid_pipe create:fluid_valve bronze_spring'),
        ('SAAS/PBBP/RCDR/SAAS', 'create:fluid_pipe steel_spring create:mechanical_pump'),
        ('SPAPS/R B R/PDCEP/R B R/SPAPS', 'create:fluid_pipe steel_spring create:fluid_valve create:mechanical_pump'),
        ('SPAAPS/R BB R/P DC P/P EE P/R BB R/SPAAPS', 'create:fluid_pipe nickel_spring create:mechanical_pump sapphire_glass'),
    )),
    'receiver': Panel('power_receiver', 'Admit power through paired contacts', (
        ('ABA/SCS', 'create:shaft create:mechanical_bearing'),
        ('ASA/BCB/PSP', 'brass_wire copper_spring'),
        ('ASSA/BCDB/PSSP', 'bronze_wire createaddition:copper_spool createaddition:capacitor'),
        ('ASSA/BPPB/RCDR/SPPS', 'red_wire createaddition:copper_spool createaddition:capacitor'),
        ('ASPSA/B R B/PDCDP/R E R/SPPPS', 'red_wire createaddition:copper_spool createaddition:capacitor create:electron_tube'),
        ('ASPPSA/B RR B/P DC P/P EE P/B RR B/SPRRPS', 'oritech:superconductor platinum_wire resonance_coil createaddition:capacitor'),
    )),
    'generator': Panel('generator_module', 'Couple the generator to the output contacts', (
        ('SCS/ABA', 'create:shaft create:hand_crank'),
        ('PSP/BCB/ASA', 'brass_wire copper_gear'),
        ('PSSP/BCDB/ASSA', 'bronze_wire createaddition:copper_spool bronze_gear'),
        ('SPPS/RCDR/BPPB/ASSA', 'red_wire createaddition:copper_spool steel_gear'),
        ('SPPPS/R E R/P DCP/B R B/ASPSA', 'red_wire createaddition:copper_spool steel_gear createaddition:servo_motor'),
        ('SPRRPS/B RR B/P EE P/P DC P/B RR B/ASPPSA', 'oritech:superconductor platinum_wire resonance_coil steel_gear'),
    )),
    'panel': Panel('operator_panel', 'Control work and read or switch on charge', (
        ('ASA/BCB', 'create:hand_crank rope_hinge'),
        ('SAS/BCB/SPS', 'create:hand_crank red_signal_wire'),
        ('SAAS/BCDB/SPPS', 'red_signal_wire bronze_spring create:precision_mechanism'),
        ('SAAS/PBBP/DCRD/SPPS', 'red_signal_wire actuator steel_spring'),
        ('SPPPS/R A R/PBCBP/RD ED/SPPPS', 'create:precision_mechanism actuator red_signal_wire createaddition:servo_motor'),
        ('SPPPPS/RAAAAR/P BC P/P DD P/RE  ER/SPRRPS', 'sapphire_glass resonance_coil actuator platinum_wire'),
    )),
    'drain': Panel('drain_hatch', 'Draw liquid and gas out of a sealed vessel', (
        ('BCB/SAS', 'create:spout clay_cauldron'),
        ('PCP/SBS/ A ', 'create:fluid_pipe create:fluid_valve'),
        (' PP /BCDB/SAAS', 'create:fluid_pipe create:fluid_valve bronze_spring'),
        ('S  S/RCDR/PBBP/SAAS', 'create:fluid_pipe create:mechanical_pump steel_spring'),
        (' S S / PEP / RDC /PBBBP/SA AS', 'create:fluid_pipe create:mechanical_pump actuator createaddition:servo_motor'),
        (' S  S / RPPR / PEC P/ RDDR /PBBBBP/SA  AS', 'create:fluid_pipe create:mechanical_pump actuator sapphire_glass'),
    )),
    'signal': Panel('signal_interface', 'Read and emit named numerical signals', (
        ('ASB/ C ', 'woven_panel rope_hinge'),
        ('A A/SCS/ B ', 'red_signal_wire starglass_shard'),
        ('A  A/SCBS/ RDR', 'red_signal_wire create:electron_tube blue_signal_wire'),
        ('A  A/SBBS/RCDR/ PP ', 'red_signal_wire create:electron_tube and_gate'),
        ('A P A/SB BS/RD CR/ PEP /SPPPS', 'red_signal_wire create:electron_tube and_gate logic_gate_lamp'),
        ('A PP A/SB  BS/R DD R/P CE P/R PP R/SPRRPS', 'platinum_wire sapphire_glass and_gate resonance_coil'),
    )),
    'shaft': Panel('mechanical_power_receiver', 'Connect a turning shaft to the machine drive', (
        ('SAS/BCB', 'create:shaft create:mechanical_bearing'),
        ('SAS/BCB/RPR', 'create:shaft copper_gear'),
        ('SAAS/BCDB/PRRP', 'create:shaft bronze_gear bronze_spring'),
        ('SPPS/RAAR/BCDB/SRRS', 'create:shaft steel_gear create:mechanical_bearing'),
        ('SPAPS/R A R/PBCBP/RD ED/SPPPS', 'create:shaft steel_gear create:mechanical_bearing steel_spring'),
        ('SPPPPS/RAAAAR/P BC P/P DD P/RE  ER/SPRRPS', 'create:shaft steel_gear nickel_spring oritech:superconductor'),
    )),
    'dynamo': Panel('alternator_module', 'Convert shaft work into electrical output', (
        ('BCB/SAS', 'create:shaft create:belt_connector'),
        ('RPR/BCB/SAS', 'create:shaft copper_gear'),
        ('PRRP/BCDB/SAAS', 'create:shaft bronze_wire createaddition:alternator'),
        ('SRRS/BCDB/RAAR/SPPS', 'create:shaft red_wire createaddition:alternator'),
        ('SPPPS/RD ER/PBCBP/R A R/SPAPS', 'create:shaft red_wire createaddition:alternator steel_gear'),
        ('SPRRPS/RE  ER/P DD P/P BC P/RAAAAR/SPPPPS', 'create:shaft platinum_wire createaddition:alternator resonance_coil'),
    )),
    'crank': Panel('hand_crank', 'Apply hand power at an exposed crank', (
        ('SA /BCS', 'create:hand_crank rope_hinge'),
        ('SA /BCS/RPR', 'create:hand_crank copper_gear'),
        ('SAA /BCDS/PRRP', 'create:hand_crank bronze_gear bronze_spring'),
        ('SPPS/RAA /BCDS/SRRS', 'create:hand_crank steel_gear steel_spring'),
        ('SPAPS/R A R/PBCBP/RD ED/SPPPS', 'create:hand_crank steel_gear steel_spring create:mechanical_bearing'),
        ('SPPPPS/RAAAAR/P BC P/P DD P/RE  ER/SPRRPS', 'create:hand_crank steel_gear nickel_spring sapphire_glass'),
    )),
}

# Steel uses the proven bronze drive. Duratium adds precision fittings to the cobalt core.
BASE = {'primitive': 'wooden_frame', 'brass': 'brass_machine_core',
        'bronze': 'bronze_machine_core', 'steel': 'bronze_machine_core',
        'cobalt': 'cobalt_machine_core', 'duratium': 'cobalt_machine_core'}


def item(part):
    return {'item': part if ':' in part else 'exile_core:' + part}


def module_recipe(panel, grade, tiers):
    index = tuple(tiers).index(grade)
    layout, stock = panel.designs[index]
    pattern = layout.split('/')
    frame = tiers[grade][2]
    assert len(pattern) == len(frame) and all(len(r) == len(frame[0]) for r in pattern), (grade, layout)
    cells = ''.join(pattern)
    assert cells.count('C') == 1 and 'S' in cells, (grade, layout)
    key = {'C': item(BASE[grade])}
    if grade == 'primitive':
        key['S'] = item('wooden_peg')
    else:
        for letter, form in [('P','plates'), ('S','screws'), ('R','rods')]:
            if letter in cells:
                key[letter] = {'tag': f'c:{form}/{grade}'}
    key.update({k: item(v) for k,v in zip('ABDE', stock.split())})
    assert set(key) == set(cells) - {' '}, (grade, layout, key)
    return {'type': 'exile_core:shaped', 'category': 'misc', 'pattern': pattern,
            'key': key, 'result': {'id': 'exile_core:' + panel.name(grade), 'count': 1}}
