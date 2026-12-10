// Viewer entries (main.js's MODELS) for the bosses whose models landed without one: zones, hitboxes, ambient loops
// and reveals, read from each fight's BossParts.Spec and GeoModel. main.js merges these under its own entries, so an
// entry written there wins. Fields as main.js documents them; what is left out takes PLAIN's value.

/**
 * @typedef {object} ModelCfg
 * @property {string[]} [zones] BossWear's breakable bones (the Damage panel's "destroyed" boxes)
 * @property {string[]} [hitboxes] the part hitboxes' bones, for rings that follow a bone
 * @property {string[]} [cracks] every zone that cracks on its own (bosses.py CRACKS)
 * @property {string[]} [ambient] loops on controllers of their own
 * @property {string[]} [under] ambient loops registered before the action controller
 * @property {Record<string, string[]>} [reveal] bones the GeoModel hides, shown only while a listed clip plays
 */

/** @type {(prefix: string, n: number) => string[]} */
const range = (prefix, n) => Array.from({ length: n }, (_, i) => `${prefix}${i}`);
const SHINS = ['fl', 'fr', 'bl', 'br'];

/** @type {Record<string, ModelCfg>} */
export const EXTRA = {
  // ThrumRig.PARTS: body and abdomen are weak zones, the shard on her back breaks. No CRACKS entry yet, so the crack
  // panel is empty (the audit's Thrummother overhaul).
  thrummother: { zones: ['shard'], hitboxes: ['thorax', 'head', 'abdomen_2', 'abdomen_3', 'shard'] },
  // KaplanParts.spec: the mask, the axe's beard and the clamp's three hoops break; the clamp's earth and the banked fire
  // go by script. KaplanGeoModel hides his bare face until the mask breaks (shown here never).
  kaplan: { zones: ['mask', 'axe_beard', 'hoop_0', 'hoop_1', 'hoop_2'],
    hitboxes: ['torso', 'hips', 'hood', 'mask', 'left_upper_arm', 'right_upper_arm', 'left_forearm', 'right_forearm',
      'left_hand', 'right_hand', 'left_thigh', 'right_thigh', 'left_shin', 'right_shin', 'fire', 'axe_head',
      'axe_beard', 'hoop_0', 'hoop_1', 'hoop_2'],
    cracks: ['clamp', 'hoop_0', 'hoop_1', 'hoop_2', 'mask', 'axe_beard', 'fire'],
    reveal: { face: [] } },
  // VohrBody.PARTS and VohrYmTeratGeoModel.ZONES; her shade loops on a controller of its own over the action; the
  // spike shows in her hand only through Pierce.
  vohr_ym_terat: { zones: ['mask', 'spike', 'blade'],
    hitboxes: ['mask', 'spike_tail', 'blade', 'shade', 'bodice', 'waist', 'hips', 'left_forearm', 'left_shin',
      'right_shin'],
    cracks: ['mask', 'spike', 'blade', 'left_forearm', 'left_shin', 'right_shin'],
    ambient: ['shade'], reveal: { held_spike: ['pierce'] } },
  // The three engines retired on 2026-12-03 and their coupling: no fight, so zones and cracks come from bosses.py
  // CRACKS alone.
  siege_loom: { zones: ['shuttle_box_l', 'shuttle_box_r'], cracks: ['carriage', 'jacquard', 'shuttle_box_l', 'shuttle_box_r'] },
  cannon_walker: { zones: ['mortar_l', 'mortar_r', ...SHINS.map((k) => `leg_${k}_shin`)],
    cracks: ['mantlet', 'breech', 'barrel', 'mortar_l', 'mortar_r', ...SHINS.map((k) => `leg_${k}_shin`)] },
  drill_abbot: { zones: ['arm_r_fore'], cracks: ['bit', 'gearbox', 'hopper', 'censer', 'arm_r_fore'] },
  concord_engine: { zones: ['a_arm_l_fore', 'a_arm_r_fore', ...SHINS.map((k) => `w_leg_${k}_shin`)],
    cracks: ['heart', 'w_kingpin', 'a_bit', 'l_card', 'a_arm_l_fore', 'a_arm_r_fore',
      ...SHINS.map((k) => `w_leg_${k}_shin`)] },
  splinterling: { zones: ['crystal', ...['l', 'r'].flatMap((s) => range(`leg_${s}`, 5).slice(1))],
    cracks: ['crystal', ...['l', 'r'].flatMap((s) => range(`leg_${s}`, 5).slice(1))] },
};
