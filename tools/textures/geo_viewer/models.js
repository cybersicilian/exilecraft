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
const CONSORT_PLATES = ['door_l', 'door_r', 'plate_l', 'plate_r', 'plate_back', 'plate_ne', 'plate_nw', 'plate_se',
  'plate_sw'];
/** @type {string[]} */
const WYRM_SHELLS = Array.from({ length: 18 }, (_, i) => `bead_${String(i + 1).padStart(2, '0')}_shell`);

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
  // AnuRig.PARTS: the gold mask and the two tusks break off, his arms break to stumps; the pans and heart crack.
  anu: { zones: ['mask', 'tusk_l', 'tusk_r', 'arm_l', 'arm_r'],
    hitboxes: ['head', 'tusk_l', 'tusk_r', 'body', 'shroud', 'arm_l', 'arm_r', 'beam', 'pan_l', 'pan_r', 'heart'],
    cracks: ['mask', 'tusk_l', 'tusk_r', 'arm_l', 'arm_r'] },
  // DreadLichRig.PARTS: the iron ribs crack off (baring the fire), the staff snaps, the right arm breaks to a stump.
  dread_lich: { zones: ['ribs', 'staff', 'arm_r'],
    hitboxes: ['ribs', 'body', 'robe', 'robe_mid', 'hood', 'arm_l', 'arm_r', 'staff', 'lantern'],
    cracks: ['ribs', 'staff', 'lantern', 'arm_l', 'arm_r'] },
  // DreadQueenRig.PARTS: the crown cracks off (phase 2), the throne breaks up and the sword arm goes to a stump (3).
  dread_queen: { zones: ['crown', 'throne', 'arm_r'],
    hitboxes: ['throne', 'body', 'gown', 'gown_mid', 'head', 'crown', 'arm_l', 'arm_r', 'sword_blade', 'staff'],
    cracks: ['crown', 'arm_r', 'arm_l', 'throne'] },
  // DreadRiderEntity.PARTS: the standard tears away and the forelegs break (each unseats the knight); the pole clangs.
  dread_rider: { zones: ['rider_cloth', 'rider_leg_fl', 'rider_leg_fr'],
    hitboxes: ['rider_horse', 'rider_head', 'rider_knight', 'rider_pole', 'rider_cloth',
      ...SHINS.map((k) => `rider_leg_${k}`)],
    cracks: ['rider_knight', 'rider_cloth', ...SHINS.map((k) => `rider_leg_${k}`)] },
  // The Hundredcar's head (no Java yet, #3078): six petals and the eye crack; each car's lenses and drawbar.
  hundredcar: { zones: range('petal_', 6), cracks: [...range('petal_', 6), 'lens_eye'] },
  hundredcar_car: { cracks: ['car_lens_l', 'car_lens_r', 'car_drawbar'] },
  // PrismChoirRig.PARTS: eight bells (shattered by script as returned beams crack them) and the heart; the hoop hides
  // once the heart hangs free (PrismChoirGeoModel), shown here always.
  prism_choir: { zones: range('bell_', 8), hitboxes: [...range('bell_', 8), 'heart'],
    cracks: [...range('bell_', 8), 'heart'] },
  // HollowStarRig.PARTS: four plates and an emblem on each of the four faces, and the heart inside.
  hollow_star: { zones: ['motion', 'heat', 'current', 'light'].flatMap((f) => [...range(`face_${f}_plate_`, 4), `face_${f}_emblem`]),
    hitboxes: [...['motion', 'heat', 'current', 'light'].flatMap((f) => [...range(`face_${f}_plate_`, 4), `face_${f}_emblem`]), 'heart'],
    cracks: [...['motion', 'heat', 'current', 'light'].flatMap((f) => [...range(`face_${f}_plate_`, 4), `face_${f}_emblem`]), 'heart'] },
  // EchoesRig.Echo: each Echo's shell plates break off its core.
  remembered_fall: { zones: ['fall_shell_top', 'fall_shell_bottom', 'fall_shell_left', 'fall_shell_right'],
    hitboxes: ['fall_shell_top', 'fall_shell_bottom', 'fall_shell_left', 'fall_shell_right', 'fall_core'],
    cracks: ['fall_shell_top', 'fall_shell_bottom', 'fall_shell_left', 'fall_shell_right', 'fall_core'] },
  broken_chord: { zones: ['n', 's', 'e', 'w', 'up', 'down'].map((k) => `chord_plate_${k}`),
    hitboxes: [...['n', 's', 'e', 'w', 'up', 'down'].map((k) => `chord_plate_${k}`), 'chord_heart'],
    cracks: [...['n', 's', 'e', 'w', 'up', 'down'].map((k) => `chord_plate_${k}`), 'chord_heart'] },
  first_voice: { zones: ['voice_left_plate', 'voice_right_plate'],
    hitboxes: ['voice_left_plate', 'voice_right_plate', 'voice_head'],
    cracks: ['voice_left_plate', 'voice_right_plate', 'voice_head'] },
  // ArchonRig.PARTS: the glass wings, the left forearm, the Long Fork and each shin break (the shell comes off by
  // script in Iteration One); the breather is weak.
  archon: { zones: ['left_wing', 'right_wing', 'left_forearm', 'fork', 'left_shin', 'right_shin'],
    hitboxes: ['body', 'head', 'shell', 'left_wing', 'right_wing', 'left_forearm', 'fork', 'left_shin', 'right_shin'],
    cracks: ['shell', 'left_wing', 'right_wing', 'head', 'left_forearm', 'fork', 'left_shin', 'right_shin'] },
  // ConsortRig.PARTS (#3025): the doors, side, back and top plates and the centre spike break off the gel; the gel is
  // the body zone. The core glows by script (GleamConsortGeoModel), shown lit here.
  gleam_consort: { zones: [...CONSORT_PLATES, 'spike_c'], hitboxes: ['gel', ...CONSORT_PLATES, 'spike_c'],
    cracks: [...CONSORT_PLATES, 'spike_c'] },
  // EscapementRig.PARTS (#3103): the hood and escape wheel crack, both anchor arms and both shins break to stumps. The
  // wheel's turn is the GeoModel's (one tooth a beat), so no clip turns it here.
  escapement: { zones: ['hood', 'escape_wheel', 'left_forearm', 'right_forearm', 'left_shin', 'right_shin'],
    hitboxes: ['trunk', 'hood', 'escape_wheel', 'left_forearm', 'right_forearm', 'left_shin', 'right_shin'],
    cracks: ['left_forearm', 'right_forearm', 'hood', 'escape_wheel', 'left_shin', 'right_shin'] },
  // WyrmRig.PARTS (#3104): eighteen bead shells shatter to bare cores, the tail's first bead breaks (the lash goes);
  // the head is the body zone.
  crucible_wyrm: { zones: [...WYRM_SHELLS, 'tail_a'], hitboxes: ['head', ...WYRM_SHELLS, 'tail_a'],
    cracks: [...WYRM_SHELLS, 'tail_a'] },
  // TyrantRig.PARTS (#3105): the coil, both forearms and the crown's eight segments break; the chest and head are
  // the body zone. The crown's spin is the GeoModel's, so no clip turns it here.
  arc_tyrant: { zones: ['coil', 'left_forearm', 'right_forearm', ...range('crown_seg_', 8)],
    hitboxes: ['chest', 'head', 'tail_1', 'coil', 'left_forearm', 'right_forearm', ...range('crown_seg_', 8)],
    cracks: ['left_forearm', 'right_forearm', 'coil', ...range('crown_seg_', 8)] },
  // AnuRig.PARTS: the gold mask and the two tusks break off, his arms break to stumps; the pans and heart crack.
  anu: { zones: ['mask', 'tusk_l', 'tusk_r', 'arm_l', 'arm_r'],
    hitboxes: ['head', 'tusk_l', 'tusk_r', 'body', 'shroud', 'arm_l', 'arm_r', 'beam', 'pan_l', 'pan_r', 'heart'],
    cracks: ['mask', 'tusk_l', 'tusk_r', 'arm_l', 'arm_r'] },
  // DreadLichRig.PARTS: the iron ribs crack off (baring the fire), the staff snaps, the right arm breaks to a stump.
  dread_lich: { zones: ['ribs', 'staff', 'arm_r'],
    hitboxes: ['ribs', 'body', 'robe', 'robe_mid', 'hood', 'arm_l', 'arm_r', 'staff', 'lantern'],
    cracks: ['ribs', 'staff', 'lantern', 'arm_l', 'arm_r'] },
  // DreadQueenRig.PARTS: the crown cracks off (phase 2), the throne breaks up and the sword arm goes to a stump (3).
  dread_queen: { zones: ['crown', 'throne', 'arm_r'],
    hitboxes: ['throne', 'body', 'gown', 'gown_mid', 'head', 'crown', 'arm_l', 'arm_r', 'sword_blade', 'staff'],
    cracks: ['crown', 'arm_r', 'arm_l', 'throne'] },
  // DreadRiderEntity.PARTS: the standard tears away and the forelegs break (each unseats the knight); the pole clangs.
  dread_rider: { zones: ['rider_cloth', 'rider_leg_fl', 'rider_leg_fr'],
    hitboxes: ['rider_horse', 'rider_head', 'rider_knight', 'rider_pole', 'rider_cloth',
      ...SHINS.map((k) => `rider_leg_${k}`)],
    cracks: ['rider_knight', 'rider_cloth', ...SHINS.map((k) => `rider_leg_${k}`)] },
  // The Hundredcar's head (no Java yet, #3078): six petals and the eye crack; each car's lenses and drawbar.
  hundredcar: { zones: range('petal_', 6), cracks: [...range('petal_', 6), 'lens_eye'] },
  hundredcar_car: { cracks: ['car_lens_l', 'car_lens_r', 'car_drawbar'] },
};
