# Vohr Ym Terat, Harlequin of Charon

**Rung / act / level band:** a side boss of Act 9, on the crossing to the Vigil, monster level 84 in the 75-85 band
(the Gleam Consort's tier; on the roster as 9 *side* until Ian places her, #2068). **Fight:** about 4 minutes,
2 phases (3 in Dissonant). **Status:** slice 1 built (2026-12-03): model, every clip, phases one and two, the
Intermission, parts and the omen; the Masque Stage arena, the Dissonant encore and the Hollow counter are still plan.
**Signature verb:** move the light. Her scythe reaps along her shadow, so set the light that casts it: throw the
shadow off your friends, and a reap that takes no one leaves her staggered.

Ian, 2026-12-03: "Vohr Ym Terat, Harlequin of Charon. Her defining trait is she's a blazingly white, towering persona
of death, with a reaper, moves in stretching, unnatural, haunting ways, and has a golden phantom of the opera mask
affixed to a shadowy mass by a long golden spike."

**Lever (a condition, #1130):** her shadow falls straight away from the brightest light near her. It never asks how
the light got there: a torch or lantern placed or carried in a hand, a campfire, a fire set on the floor, a Create
lamp on a contraption, a light spell's block. In the dark she aims her shadow herself, at whoever she likes. What
counts is any block or held item that gives light 12 or more, within 16 blocks.

## Who it is

The Vigil's acolytes call the Stellar Cannon *Charon*: the ferry that will carry the dead across when it fires. Every
year of their waiting they played the crossing as a masque on the shore, and one of them played Death in it: a white
gown, a ruff, a gold mask and a scythe, dancing the dead down to the ferry. Her name in the masque was Vohr Ym
Terat. The part never ended. Her face went first, then the rest of her, until there was only the costume and the
shadow it was cut for; the acolytes drove a gold spike through the mask so the part could not be taken off. She
still dances on the shore, and she reaps anyone who would cross before the ferry sails. The living are her audience.

The voice rule holds: nothing says this. The shore shows it (the stage, the costume racks, the masque's playbill
with one name on it, crossed out and written again), and her bestiary page says what she does, not why.

## Summon and arena

- **Call.** A **Charon's Obol** (a gold coin with a square hole, the ferry's fare) used on the ground at night. She
  steps out of the dark where it lands, her back to the group, and plays her summon (below) with the reveal scene.
  Until the Masque Stage is built ([#2068](https://github.com/cybersicilian/exilecraft/issues/2068)) she is called by
  the obol, her spawn egg or `/summon` anywhere; the obol drops at the Vigil (same issue).
- **Arena (plan).** **The Masque Stage**, a ruined open-air theatre on the Vigil's shore: a stage 25 x 17 of
  bleached boards, a proscenium arch, a row of footlights along the front (lanterns), two limelight towers in the
  wings (redstone lamps on posts), a chandelier over the stage, and the seats of the dead in tiers below it. Every
  light on it is one the group can break, carry or relight, so the stage is built for the verb.
- **Arena rule.** A 24-block leash from where she was called; outside it she walks home and heals to the top of her
  phase (`BossArena`). Placed blocks are allowed: lights are the lever, and a wall is just a wall. Pillaring: anyone
  4 blocks over the floor for 60 ticks becomes the next Long Step's target, and the Long Step reaches anything 10
  blocks up. Hollow seals the arena (#183).

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Her lights-out is an attack, not wreck: it
snuffs the light blocks within 14, and a light held in hand is beyond her. Nothing else on the stage breaks, and
placed blocks stand (lights are the lever). **At rest** she rehearses a routine alone on her stage, the stretching
steps of her dance, to no music. **In the fight** the seats of the dead applaud a reap that takes someone, a ripple of
ghostly clapping along the tiers, and stay silent at one that takes no one (her stagger).

## Model

**As built (2026-12-03).** A GeckoLib model from `tools/textures/boss_drafts/vohr_ym_terat_rig.py`, painted and
written by `bosses.py --only vohr_ym_terat`, drawn by `BossGeoRenderer` with `VohrYmTeratGeoModel`. Ian's notes on the
first pass shaped it: "Doesn't look polished, threatening, or ornate enough", "that nail driving the mask into her face
just ain't right" and "her limbs collide with each other". So the second pass gilded her (pauldrons with spikes, gold
claws, a gorget, a stomacher, gold-edged dags and hems), turned the spike from a nail through the mask into a spire
driven down through the shadow with the mask clasped to it, and set her arms out past the ruff so she stands clean.

**Third pass (2026-12-16).** Ian: "Vohr looks like shit". Her white had blown out to one flat glare over a scribble of
gold lines, and her body read as a stack of thin boxes. Now she is an empty costume with a shadow in it: the coat's
tails fall in lapped, fanned pleats to points of different lengths, the sleeves open to bells with the shadow's own
black hands and gold talons coming out of them, one cartwheel ruff of set pleats with a gold rim replaces three rings,
the pauldrons are three petals and a gold horn, the mask is one clean curve of gold with a brow, a nose and a tear, and
the motley is true harlequin: white and midnight lozenges that run on round her bodice and tights, gold where they
meet, against the plain white of coat and sleeves. Her white is painted a step down (`skin_form.BRIGHT`), so it still
blazes full bright but its folds show. Where the table below differs, `vohr_ym_terat_rig.py` is right.

**Silhouette:** a towering, thin, blazing-white dancer en pointe, legs far too long in diamond tights wound with
ribbons, a long dagged coat whose tails sweep the floor, a great layered ruff over a gold gorget, spiked pauldrons,
arms that hang below her knees ending in long gloved fingers with gold claws, and in place of a head a mass of shadow
wearing a gold Phantom half-mask. A long gold spike is driven down through the shadow from above; the mask hangs from
it by a gold clasp, and its spire rises well over her, with a thin gold nimbus of rays behind the shadow. She holds a
reaper's scythe taller than she is. **Size:** 6 blocks to the crown of the shadow (96 px), the spire's finial at 125
px; 1.5 blocks across the shoulders. Scale 1.0. **Hitbox** 1.6 x 6.0.

Part tree, model pixels, y up from the floor, front at -z, her left at +x. Bones without boxes are pivots.

| Part | Parent | Pivot | Boxes |
| --- | --- | --- | --- |
| left_leg / right_leg | root | (±3, 48, 0) | thigh 4x23x4 in diamond tights |
| *_shin, *_foot, *_ribbon | the leg | (±3, 25, 0) | shin, a pointed foot en pointe, a ribbon wound up the shin in spiral bands |
| body, hips, peplum, peplum_left / peplum_right | root | (0, 48, 0), (±4.5, 51.5, 0.5) | the hip pivot; hips 9x5x6; a peplum of gold-edged tabs, the side tab over each hip its own bone, hinged at its top |
| coat_back, coat_left / coat_right (+ hems) | hips | (0, 51, 3), (±5, 51, 0) | the coat's tails: a dagged 14x46x1 panel behind, the side tails flared 5° out; sprung |
| waist, belt | body | (0, 52, 0) | 6x8x4.5, stretched by her reaching moves; an ornate belt with a buckle |
| chest | body | (0, 60, 0) | none: the torso pivot, leaning 5° forward |
| bodice, stomacher, chest_trim | chest | (0, 60, 0) | the bodice in three tiers (8 to 17 wide), a gold stomacher; its own bone, so her torso hitbox leaves the arms and scythe out |
| gorget, ruff, ruff_trim | chest | (0, 73, 0.5) | a gold gorget ring; three tiers of pleats out to radius 6, gold-edged at 7.9 |
| neck | chest | (0, 73, 0) | a 3x7x3 column; stretched by her reaching moves |
| shade, wisp_1..5, shadow_eye | chest | (0, 79, 0) | the shadow mass, uneven lumps of umbra; wisps that drift off on their own loops; one pale eye in the dark |
| mask, mask_trim, mask_clasp, mask_eye, mask_glint | shade | (-1, 86, -4.5) | the gold Phantom half-mask: a stepped contour over the right half and the brow, a raised trim, a clasp of rods up to the spike, the lit eye hole and its glint |
| spike, spike_tail | shade | (0, 76, 1.5) | the gold spike driven down through the shadow (shaft to 98 px), a collar, and its spire to 125 px with a knop |
| nimbus | shade | (0, 88, 6.5) | a thin gold ring (radius 7) with rays, behind the shadow |
| left_arm / right_arm, *_pauldron, *_pauldron_spike | chest | (±9, 70, 0) | the upper arm, set out past the ruff and resting 8° out from her sides; three tilted pauldron plates and their gold spikes |
| *_forearm, *_cuff, *_hand, *_claws | the arm | (±9.5, 47.5, 0) | forearm with a dagged bell cuff and a gold ring, a glove, long fingers with gold claw tips |
| scythe, scythe_fittings | right_hand | (-9.5, 28, 0) | the haft 1.5x98x1.5 from the floor to over her head, gold bands and a spur ring |
| blade, blade_spine, blade_edge | scythe | (-9.5, 98, 0) | the blade, an arc of 20 boxes (radius 22) from the haft's top forward and down; a raised spine; the cutting edge |
| held_spike | left_hand | (9.5, 27, -1) | the spike in her left fist, shown only through Pierce |
| `vohr_spike` (its own model) | | | the spike in flight: the same gold shaft, knop and point laid along its run, point first, twisting once a second (`vohr_spike_rig.py`, a `BossShot` that `VohrAttacks` carries down the lane and back, #2065) |
| mask_stump, spike_stump, blade_stump, left_forearm_stump | | | what is left when each breaks (`BossWear`) |

- **Palette:** `wraith_white` (a new ramp, blazing white with cool blue-grey shadows) for the coat, bodice, ruff,
  tights and gloves, with the `harlequin` finish (large pale lozenges with fine seams and gold pips) on the tights,
  bodice and coat; the `gilt` finish (a lit gold rim) on her ornament; `gold` for the mask (glowing), spike, nimbus,
  claws and trim; `umbra` (a new near-black violet ramp) for the shadow; plain `silver` for the blade.
- **Glow:** her white is full bright (the `glow` finish), so she blazes in the dark, the only thing on the stage
  when the lights go out. Unpaid, her light gutters (`VohrYmTeratGeoModel` flickers it); dying, it goes out.
- **Cracks:** her white is porcelain, so she cracks like a doll (dark splits); the mask, spike and blade crack as
  metal. `CRACKS` in `bosses.py`: zones mask, spike, blade, left_forearm, left_shin, right_shin; origins bodice, waist, right_arm, left_leg.
- **Parts** (`VohrBody`): hitboxes on the mask, the spike (with its spire), the blade and her costume (shade, bodice,
  waist, hips) and her left forearm; the scythe arm carries none, so the six-block haft never swells her box. The **mask** is a weak spot (×1.5;
  it chips gold); the **spike** breaks at 4% and ends Pierce (the mask then hangs crooked off its empty clasp); the
  **blade** breaks at 6% and her sweeps lose their reach (the bare haft); the **left forearm**, the hand that throws
  and catches the spike, breaks at the elbow at 5% and also ends Pierce, leaving a stump in the cuff (#2095); each
  **shin** (5%) breaks at the knee and brings her to her knees (#2093, `Kneel`; one shin: down on that knee, hobbling
  on her good foot with the scythe's butt as her crutch, 1.6 blocks/s): 40% slower a shin, no long step,
  pirouette, fouettés, arabesque or Turning, and every other turn, if you are within 5.6 blocks, she brings the scythe
  down over her head into the floor before her (`kneel_strike`, 20 ticks, a 2-block ring 3.6 out). With **both**
  shins gone she topples forward onto the haft (`Gait`, #2736, `tools/textures/hook_haul.py`): the haft swung down
  like a pick as she goes over, its point biting into the floor ahead at the impact, her length marked on the floor in
  ink from the break. She lies downed, then pushes herself up on the haft and crawls by its hook, both hands on the
  haft in every frame: she hauls her body up to the bitten point, works it free, swings the blade forward and bites
  again, one long lurch a hook (30 px, 0.55 blocks/s). Her only blow there is the sweep from the floor
  (`prone_strike`, 20 ticks): the blade swung out to her right and raised, then swept across the floor before her,
  edge leading, through a 2.6-block ring where it passes the front; nothing else she dances plays while she lies. The
  costume cracks with her health.
- **Particles (her own, #2061):** `boss_particles/vohr_ym_terat.json`, sprites in
  `boss_drafts/vohr_ym_terat.particles.txt`: **ink** her shadow sheds, **mote** of shadow on the ground, **glint** off
  gold and steel, **reap** (the scythe's crescent), white motley **ash** off her hems, grave-mist **pall** where she
  lands, a **fare** (a wailing soul) her reap takes, **gilt** flakes off the mask, and the **snuff** off a light she
  puts out. Tells stay on the shared ground tells.
- **Limbs:** `tools/textures/geo_collide.py` poses every clip and reports where parts pass through each other; her
  rest pose is clean, and the clips' crossings are [#2072](https://github.com/cybersicilian/exilecraft/issues/2072).

## Animations

Server-driven: entity events 70 to 85 on the "action" controller (`VohrYmTeratEntity.Act`), `PHASE` and a synced
state byte (staggered, lights out). Clips: `tools/textures/boss_drafts/vohr_ym_terat_clips.py`.

How she moves is the trait, and it is two things at once, each making the other worse (Ian, 2026-12-03, of the first
cut: "don't feel nearly elegant or eerily uncanny valley enough"; then "she should feel like a lethal ballerina"):
- **A ballerina.** Every move is in a ballet's vocabulary, en pointe and turned out, with long lines through the
  scythe: rounded arms whose wrists lead and fingers trail (a wave down the arm, each joint a little after the one
  above it, and springs on the hands and talons), a body that sways in an S over its toes, a bourrée to cross the
  floor, a fouetté in every sweep, an arabesque, a grand jeté, a port de bras, a grand battement, pirouettes and
  fouettés en dehors with the head spotting, a révérence to bow and to die on. Moves glide on long eases and finish
  on a held line. Her clothes keep clear of her limbs on their own (`dressed` in the clips): a coat panel and the
  peplum's side tab open with a leg raised to their side, the peplum lifts ahead of a leg raised in front, a pauldron stays seated as its arm opens.
- **Something wearing one.** Her head is steadied (`anim.py` "steady"): it holds where it looks while the body
  sways, winds, folds and spins under it, so the mask floats and always faces where the blow lands. It moves on its
  own clock and in dropped frames, as on film with frames missing. She holds still too long, creeping, then snaps.
  Joints go past where a body stops (the head 120° round, the torso 140°, the elbow backwards, the shins half again
  their length), slowly and calmly. She never winds up and never lands heavily.

| Clip | Trigger | Length | What moves |
| --- | --- | --- | --- |
| idle | always | 8 s loop | circles slowly over her toes, hips and chest in an S, the head floating level; the left arm rises through second and falls, wrist first, fingers last; the head skips sideways in three dropped frames and hangs there, then turns slowly after the falling hand to 120° and is back in one frame |
| walk | moving | 1.6 s loop | pas de bourrée couru: tiny quick steps on pointe, the feet close in fifth and shimmering, the body above them dead still and level, so she slides over the boards; the left arm floats in a low second, rippling; the head perfectly still |
| shade (ambient) | always | 4 s loop | wisps of shadow peel off the mass, swell and fade; the ruff breathes |
| summon | reveal | 8 s | her back to you, bowed and still; the head comes round to you in dropped frames before the body does; then the body turns under the head, which never moves, as the arms unfurl to full length, wrists leading; the scythe is drawn up on beat 10 |
| shadow_reap | event 70 | 2.4 s | she rises out of herself slowly into a fifth overhead (body and neck lengthen), still growing while the mask bows to look down her shadow; the head ticks as the line is set (1.0 s); the whole height folds onto the cut in a tenth of a second (1.5 s), holds dead still, and unfolds head first |
| sweep | event 71 | 1.8 s | wound 120° round on her right toe, the left leg drawn up in passé, the mask staring on ahead while the torso unscrews under it; creeps on to 140°; at 0.9 s whips through as the leg is flung out to the side (a fouetté); spins on past and unwinds slowly |
| turning | event 72 | 1.6 s | her body dead still while her head goes round to face behind her in dropped frames; the right elbow bends the wrong way and the scythe hooks behind her at 1.0 s, the left arm and leg stretched the other way in a held arabesque line; the head is back in a frame |
| long_step | event 73 | 1.8 s | a grand jeté with no run and no plié: the right leg unfolds forward and she simply rises, the legs passing a split in the air (0.9 to 1.12 s), the scythe out along the front leg, the left arm high, the head level and staring; she lifts the blade coming down and lands on the right toe at 1.2 s in a deep plié as it comes down with her, the left leg stretched behind; the shins reel back in with a snap |
| pierce | event 74 | 3.4 s | she rises and draws the spike up out of her shadow like a sword (0.6 s), the mask sagging; winds away from the lane while the mask stares down it; throws at 1.3 s and holds the long line; waits with her head tilted, fingers beckoning one by one; snaps her hand shut on it at 2.6 s and drives it home at 3.0 s |
| lights_out | event 75 | 6 s | arms rise through a slow port de bras to a wide second, the coat lifting, the head tipping back; the left closes overhead at 2.0 s (every light dies); she freezes; then turns like a figure on a music box, the scythe level overhead, while her head holds and snaps on ahead of her body each quarter; the Great Reap spins at 5.0 s |
| unpaid | event 76 | 3 s | a reap took no one: her strings are cut one at a time (arm, head, body and knees), she bobs on the slack and hangs swaying; then she is hauled up as a marionette, in jerks and in the wrong order: head, wrists with the hands dangling, body, and last the legs snapped straight |
| stamp | event 77 | 1.2 s | a phase starts: a grand battement, the right leg kicked straight up and held a beat, brought down like a dropped blade at 0.6 s as the scythe's foot rings on the boards |
| sweep_back | event 80 | 1.3 s | the backhand, cut in from a sweep's follow-through: she coils further left, the head glancing back after the body, and whips back round to her right at 0.6 s, the leg drawn in |
| sweep_held | event 81 | 2.2 s | an arabesque: by 0.5 s she has risen on the right pointe and turned away into it, the left leg lifted behind above her hips and the scythe laid out along it, the left arm reaching ahead, the mask on you over her shoulder; then nothing moves but a creak, a tick of the head and one finger's twitch at 0.9 s; at 1.3 s the leg whips round into second and the blade with it, in a frame |
| pirouette | event 82 | 1.6 s | a pirouette en dehors: up on her right pointe, the left leg in passé, the scythe at full reach and the coat flaring; one turn toward the raised leg with the blade level all round (0.75 s), her head spotting; a half turn more, slowing; then her body turns back under her still head |
| feint | event 83 | 1.0 s | a port de bras that promises the cut: the arms rise through first into fifth overhead, the scythe lifted high as if to bring it down, and hold, creeping; at 0.7 s they are open wide in second in a frame and the head is cocked hard: the blow that never comes |
| bow | event 84 | 1.8 s | a révérence, the curtsey at the curtain: the right leg drawn back and crossed behind on its toe, the left knee deep, the torso folded down over it until the mask hangs at sword height (0.4 to 1.3 s), the left arm swept wide; upright in a frame at 1.4 s |
| fouette | event 85 | 2.6 s | fouetté turns: three whipping turns en dehors on the right pointe, the standing knee sinking between them while the left leg unfolds in front and whips out to second, snapping into passé as she rises and goes round; the scythe at full reach passes all round at 0.75, 1.4 and 2.05 s (15, 28, 41 ticks); the mask holds on you through the first half of each turn and whips round ahead of the body; out of the third she closes into fifth by 2.4 s, arms high and the scythe up |
| death | death | 3 s, held | a révérence, the left arm swept out and down; the spike slides out, the mask falls and rings on the floor, the shadow thins away and the empty costume folds down onto it |

## Attacks

Damage is a share of an on-band player's effective health (level 84). **The tell rule:** her mask always looks where
the blow lands, and every blow lands on its clip's frame through `FrontierBoss.windup`.

**Her shadow (every phase).** A lane on the floor 3 blocks wide, drawn in dark motes from her feet away from the key
light: the brightest light within 16 blocks, by its light over the square of its distance (a held torch counts where
it is held). Its length is 12 blocks, shorter when the key light stands above her head (a light straight over her
leaves almost none). With no light near she points it at her target. It is drawn all the time, faint, and dark
through a reap's tell.

### Phase 1: the first act (100% to 50%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Shadow Reap (the verb) | she turns her back to the light and stretches tall, scythe high; the shadow darkens from her feet to its tip; 30 ticks, its line set 10 ticks before it lands | the scythe comes down into her shadow and everyone standing in it is reaped. **Fare taken:** she heals 2% per player reaped. **Unpaid:** a reap that takes no one staggers her for 60 ticks, ×1.5 damage taken | step out of the lane; or move the light (carry a torch round her, place one, break one) so the lane swings off your friends | 30% |
| Scythe Sweep | the torso winds round past where a body turns, the arc marked on the floor; 18 ticks | a 200° arc ahead from 2 to 5.5 blocks (3.5 with the blade broken) | step in against her, get behind her, or back out | 25% |
| The Turning | her head creaks round to face behind her; the arc behind her is marked; 20 ticks | the scythe hooks a 140° arc behind her, 1.5 to 5 blocks | the mask has turned to you: leave her back | 25% |
| Long Step | she leans far forward at her partner (her target, or whoever her string has turned to), a ring at their feet; 24 ticks | she covers up to 12 blocks in one stride and lands on the ring, 2 blocks round | leave the ring | 20% |

### The Intermission (50%): lights out

She stops at the centre, unhurt for 120 ticks. Her arms spread and she claps over her head: **every light within 14
blocks goes out** (placed lights drop as items; held ones are fine). The dark is her shadow: a disc 12 blocks round
her, drawn thick. For 60 ticks she turns slowly with the scythe level over her head; then the **Great Reap** spins
through the whole disc.
- **Safe:** anyone holding a light, or standing within 3 blocks of a light that is burning when it spins.
- **Hit:** 45%, and the Great Reap is never Unpaid.
- So the group re-lights the stage, or holds its torches, and the fight goes on in the light it made.

### Phase 2: the second act (50% to 0%, or to 25% in Dissonant)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Twin Reap | as the Shadow Reap, but the two brightest lights each cast a shadow (two lanes; in the dark both aim at the two nearest players) | as the Shadow Reap, on both lanes at once; Unpaid only if both take no one | two lights to manage: set them so both shadows fall on empty floor | 30% |
| Scythe Sweep | as P1 | as P1; the return pass is now the backhand, a link danced only on whoever stayed in front (§ Combos). Until the backhand clip is baked she plays the fixed pair (16 ticks, the return 12 later) | as P1, and stay out for the return | 25% each |
| The Turning | as P1 | as P1 | as P1 | 25% |
| Long Step | as P1 | as P1 | as P1 | 20% |
| Pierce | she pulls the gold spike from her mask; a lane to her partner, who backed away, is marked; 26 ticks | the spike flies 16 blocks down the lane and back to her hand (out at 1.3 s, back by 2.6 s), hitting everyone on the lane each pass | step off the lane and stay off it until it is back. Breaking the spike (4%) or her left forearm (5%) ends Pierce | 22% a pass |

## Combos

Ian, 2026-12-03: "Vohr Ym Terat as a boss should really feel like she's executing detailed, dynamic, combos", and
"she should feel like a lethal ballerina".

She dances. Her moves chain into **strings** (`boss/BossCombo`, her choreography as data in `VohrCombos.LINKS`):
each blow lands, she reads where her partner went, and the next blow is the one that answers it. Its clip starts 1 to
6 ticks after the blow and cuts the last one's recovery (`CutBlend` smooths the cut), so a string plays as one dance. A
string runs up to **3 links in the first act and 5 in the second**; then she rests 24 ticks.

**She keeps count.** Her count is two to each beat of her 90 bpm waltz (6⅔ ticks). The first blow of a string is the
downbeat, and every gap after it stretches (never shortens) until the next blow lands on a count, so her strings keep
time with the music: a group that counts with her knows when the next blade falls.

**She never stops moving.** Between links she glides on pointe (a pas de bourrée, up to 0.4 blocks a tick), her mask
spotting her partner: in to 3.5 blocks before a cut when they stand past 4.5, and back to 7 before the spike when they
are nearer. She stays put where the floor won't hold her. The glide is not a blow: every move's mark is drawn where she
stands when it starts.

| Her partner, on the beat | Her answer |
| --- | --- |
| Behind her (110° or more off her facing, within 5) | the Turning; in the second act, still behind after it, the pirouette |
| In front, in her reach (2 to 5.5) | after a sweep, the backhand; after the Turning, a step or a feint, the sweep; in the second act the pirouette, the fouettés or the arabesque |
| In her shadow, or hugging her (under 2) | the reap, which always ends the string |
| Backed off (5.5 to 12) | the grand jeté (her long step); in the second act the spike |
| Still running (over 12) | the grand jeté again |
| On her flank (100° to 110°), or out of her reads | the string ends |

Where more than one answer fits, she picks by weight, so the same opening plays out differently.

**The links the strings add** (their own clips, entity events 80 to 85):

| Link | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Backhand | the sweep's follow-through coils on and whips back; the same arc marked; 12 ticks | the sweep's arc, the other way round | you stayed in front for the sweep: now go behind her or back out | 25% |
| Arabesque (P2) | the held sweep: wound as the sweep, then held on one leg too long while the arc fills; 26 ticks | the sweep's arc | dodge the fill, not the wind | 25% |
| Pirouette (P2) | she rises en pointe, scythe out at full reach; a ring marked all round her; 15 ticks | a ring 2 to 5 blocks round her (3.5 with the blade broken) | inside 2 blocks or past 5 | 23% |
| Fouettés (P2) | three whipped turns on the spot, the ring marked for all three; the turns cut at 15, 28 and 41 ticks, two counts apart | the pirouette's ring, three times; each player is cut once at most | out of the ring before the first turn, or between turns | 23% |
| Port de bras (P2) | the feint: the sweep's wind with no arc on the floor; 14 ticks | nothing; the real blow follows a tick later | no mark, no blow: keep your dodge for the arc | none |
| Révérence | her bow, after a clean string (below) | nothing: 36 ticks of opening | strike the mask | none |

**The rules** (the runner's, so every boss that dances keeps them):
- **Every link is a whole move:** its own clip and tell, marked on the floor and admitted by the AttackDirector. A
  link refused ends the string, and a link whose clip is not baked into her model is never picked.
- **No partner is struck twice in one string.** A link that draws blood turns the dance to the nearest player within
  12 blocks who is not in grace, or ends it. Solo, a string lands at most one blow.
- **The floor never lies.** The port de bras is the only unmarked link, and it lands nothing.
- **The reap is always last.** It takes its fare or leaves her Unpaid, and either ends the string.
- **The révérence.** A string of two or more links that drew no blood ends in her bow: she folds over until her mask,
  the weak spot (×1.5), hangs at sword height for 36 ticks. Reading her dance is how the group reaches her face.
- **The light is in it.** Whoever stands in her shadow, or hugs her on its dark side, gets the reap. In the dark her
  shadow aims at her partner, so any link may fall to the reap; a group that sets its lights keeps the reap on empty
  floor and turns her strings into bows and Unpaids.

**Dances a group will learn** (common paths, not scripts):
- *The waltz* (P1): sweep, backhand, reap. Three counts; the reap takes whoever stepped in under the blade.
- *The hook* (P1): sweep, Turning, reap, for the player who circles her.
- *The chase*: grand jeté, sweep (in P2 the arabesque), Turning.
- *The danse macabre* (P2): sweep, backhand, pirouette, spike, reap. The ring clears her skirts, the spike takes
  whoever backed out of it, the reap closes it.
- *The coda* (P2): backhand, fouettés, spike, reap: three turns on the spot, then the spike for whoever fled them.
- *The curtain* (P2): port de bras, then the sweep: the cut that never comes, then the one that does.

## The memorable moment

**Lights out.** At half health she claps, and every lantern on the stage dies at once. In the dark there is only her:
six blocks of blazing white with a gold mask, the scythe raised, turning slowly. Someone is holding a torch; someone
is fumbling one back onto the boards. The Great Reap goes round, and whoever stood in the dark is gone from their
feet. The fight goes on in the light the group made itself.

**Build:** `lights_out` (event 75); the snuff breaks every light block within 14 blocks (`Block.dropResources`), and
the Great Reap tests each player for a held light or a burning light within 3 blocks.

## Difficulty and fairness

- **First attempt.** The group fights a tall melee boss and stands round her. Her first reap comes down along her
  shadow, which in the dark she aims at the target: one player takes 30% and she heals. A group that notices the
  lane steps out of it; a group that notices the light starts carrying torches. Lights out catches anyone who put
  their torches away. Usually a wipe in phase two, where the twin shadows and the spike come together.
- **Mastery.** One player carries a torch and walks it round her to keep both shadows on empty boards; every reap is
  Unpaid, so she staggers every 12 seconds and takes half again. The rest read her strings, counting with her: every
  string they dodge clean ends in her bow, her mask at sword height. Kill in about 3 minutes against 5 for a group that only dodges.
- **Why each death is yours.** Every opener's tell is 16 ticks or more with its own sound; a link's is 12 or more
  and starts only once the blow before it has landed, so a string reads one blow at a time. The shadow is drawn the whole fight
  and its line is set 10 ticks before a reap lands. The mask always looks where the blow lands. The largest hit is
  45% (the Great Reap), behind a 60-tick countdown in the dark with one plain answer (hold a light).
- **The hardest combination** is the danse macabre in P2: sweep, backhand, pirouette, spike, Twin Reap, five blows
  in about six seconds. **The way out:** every link has its own marked tell and the next starts only after the last
  has landed; no link strikes a player twice in one string; and a player hugging her inside 2 blocks, in front of
  her and on the lit side of her shadow, is in none of them (every cut starts at 2 blocks, the Turning is behind her,
  the spike's lane leads away, the reap falls on the dark side), so the reap that closes the string comes down empty
  and leaves her Unpaid. Her glide moves her at most 2 blocks before a cut, so the hugger stays on her heels; every
  mark is drawn where she stands once she has glided.
- **Group size.** Health ×(1 + 0.75 × (players − 1)). Solo, her shadow in the dark points at you every time, so a
  soloist must carry a light; the fare heals 2% per player, so it is no worse alone. For eight, a third shadow in P2
  (the three brightest lights).

## Adds

None. Her shadow is the pressure; the stage and its lights are the group's tool.

## Resonance modes

- **Dissonant: the encore (25% to 0%, built 2026-12-09).** She tears the mask off its spike for the last act (phase
  3; the model drops the mask); the spike stays in the shadow, so Pierce is gone (`VohrBody.canPierce`). Her shadow
  walks: once a reap lands, each lane that took someone stays on the floor for 100 ticks as a hazard, inked, cutting
  whoever stands in it each second for a third of the reap's weight (about 10% of an on-band player's health;
  `VohrAttacks.walk`). Dissonant-only modifier: *Encore* (Exile Tinkers): a hit that would kill you is taken by your
  shadow instead, once a minute (built 2026-12-13, not compiled: `exile_tinkers:encore`, an armour upgrade set from
  its modifier crystal; her first Dissonant kill pays the crystal and a repeat pays it one time in five; a death nobody
  dealt that goes through invulnerability, the void or `/kill`, is not taken).
- **Hollow: she learns your light (built 2026-12-09).** After her first Unpaid, she snuffs the key light (breaks it, as
  lights out does) at the start of every reap's tell, so the group must have a second light ready, or carry one: a
  light held in hand is beyond her (`VohrShadow.snuffKey`). The arena seals (#183).

## Drops

- **Core:** none (a side boss). A **Charon's Obol** for each player present, the fare that opens the Vigil's ferry
  stage (plan, #2068).
- **Material:** *Masque gold*, a Tinkers binding whose role is *Persona*: wearing it, the first hit after you are
  unseen for 3 seconds (out of every hostile's sight) deals +25%. Placeholder until the materials pass gives it a row.
- **Trophy part:** *the Harlequin's mask*, a Tinkers helmet plating with her mask's look; one per world, to the
  top-damage player.
- **Gems and beads:** one epic Apotheosis gem per player present; 120-180 topaz beads' worth each, named in the table as 1 sapphire bead and 20-80 topaz beads (the fewest beads; Ian, 2026-12-13). Built, not compiled (#3487): `entities/vohr_ym_terat.json` rolls both once per fighter, first kill and repeat alike.
- As built (slice 1): her loot table drops gold nuggets and the obol until the materials land.

## Sound

Under `exile_frontier:entity.vohr_ym_terat.*` (#2070). Her clips' effects, her reveal and her code name only these
events; each still stands in for one vanilla sound in `sounds.json` (marked "Stand-in") until its own `.ogg` is made,
and the swap touches `sounds.json` alone. Her theme is B23 (`docs/music.md`), pushed from the reveal's first frame.

| Event | What it sounds like |
| --- | --- |
| `step` | a dancer's pointe shoe on boards, too light for her size |
| `creak` | a wooden doll's joints turning past where they should |
| `reap_windup`, `reap` | a long indrawn breath and a whetstone on a blade; a heavy cut that rings in the floor |
| `unpaid` | a music box winding down and stopping |
| `fare` | one coin dropped in a dish |
| `spike_pull`, `spike_throw`, `spike_drive` | a nail drawn from wood; a thrown spear; a nail driven home with a mallet |
| `lights_out` | a theatre's hush; every flame guttering at once; a single clap |
| `great_reap` | a scythe drawn round a full circle, then silence |
| `death` | a curtain falling, a mask ringing on stone |

The rest of her events, each with its stand-in today: `snap` (bone breaking: the elbow the wrong way), `draw` (riptide:
the scythe raised), `whet` (grindstone), `sweep` (a sweep: each cut), `stomp` (mace on the ground), `spike_catch`
(trident return), `gutter` and `snuff` (candle out; anchor depleting: the flames, then every light), `clap` (a
knockback hit), `great_reap_rush` (wither shot: the air after the circle), `music_box` (chime: her bow and her
death), `strings_cut` (bamboo falling), `toll` (bell resonating: the summon and the stamp), `swirl` (phantom flap:
the costume in the reveal), `mask` (the mask breaking or falling), `spike_snap`, `arm_snap`, `blade_shear` (her parts
breaking), `hit` and `part_break` (porcelain struck and breaking). `lights_out` stands in with the cave ambience,
`unpaid` and `music_box` with a chime, `fare` with a chain placed, `death` with wool falling.

## Build plan

**Slice 1 (built 2026-12-03):**
- `boss/vohr/VohrYmTeratEntity` (sync, phases, the Intermission, stagger and fare, parts), `VohrShadow` (the key
  light and its lanes), `VohrAttacks` (reap, sweep, turning, long step, pierce, the Great Reap).
- `client/model/VohrYmTeratGeoModel` (glow by state, `BossWear` for the mask, spike and blade; the held spike shown
  only in Pierce).
- `CharonsObolItem` (summons her at night), her spawn egg and omen, lang, bestiary page, loot table.
- Combos (2026-12-03): `boss/BossCombo` (the shared runner: a graph of links read on each beat, the director's
  rules, no partner struck twice, a count to dance to, a clean end), `VohrCombos` (her choreography, reads, count and
  glide), the backhand, arabesque, pirouette, fouettés, port de bras and révérence in `VohrAttacks` (events 80 to 85);
  `BossComboGameTest` proves the runner's rules, and `VohrGameTest` proves them on her: a player who slips behind her
  during the sweep gets the Turning, and a lone player is struck once in a string (batches `vohr_turning`,
  `vohr_lone`; `VohrCombos.rehearseForTest` narrows her moves to one branch). The six link clips are baked (efce22be);
  a link whose clip is missing is never danced ([#2073](https://github.com/cybersicilian/exilecraft/issues/2073)).
- Art: `vohr_ym_terat_rig.py` (model, materials, choreography), `vohr_ym_terat_clips.py`, `vohr_ym_terat.effects.json`,
  the `wraith_white` and `umbra` ramps and the `harlequin` and `gilt` finishes in `skin.py`; her particle set
  (`vohr_ym_terat.particles.txt`, `boss_particles/vohr_ym_terat.json`); her reveal scene
  (`scenes/vohr_ym_terat_reveal.json`, 12 beats at 90 bpm, her name card on beat 8); `tools/textures/geo_collide.py`
  for the limbs.

**Slice 2 (written 2026-12-09, #2069, not yet compiled or run):** the Dissonant encore and the Hollow counter (above);
GameTests `vohrShadowFallsFromTheLight`, `vohrUnpaidStaggers`, `vohrGreatReapSparesTheLit` in `VohrGameTest`
(batches `vohr_shadow`, `vohr_unpaid`, `vohr_great_reap`).

**Slice 3 (written 2026-12-13, #2069, not compiled or run):** the Curtain Call finisher (`VohrFinisher`,
`VohrYmTeratEntity.curtain`; docs/bosses/finishers.md); the knee and floor strikes' effects (`kneel_strike`,
`prone_strike` in `vohr_ym_terat.effects.json`, baked); the Encore modifier and her Dissonant loot pools; her relic,
the Footlight lock (docs/gun-forms.md).

**To build:** the Masque Stage and the obol's place at the Vigil (#2068); her own sounds and theme B23 (#2070); the
obol's sprite (#2071); the clips' last limb crossings (#2161); her own finisher clips (she borrows `pierce`,
`shadow_reap` and `unpaid`), Encore's modifier icon, and a client check of the whole fight. The fallen crawl was solved and checked offline only
(`gait.py vohr_ym_terat`: nothing under the floor, both fists on the haft); it wants a look in game.

**Shared:** `VohrShadow`'s key-light search is general ("where does the brightest light near X come from"); if a
second boss reads light, move it to `boss/`.

## Open questions

Questions 1 and 2 take (a) by agent default (2026-12-13, DESIGN-CALLS § needs-ian sweep, call 8; Ian may overrule):
an Act 9 side boss, her stage on the Vigil's shore. The stage is still to build (#2068).

1. **Placement.** (a) An Act 9 side boss on the crossing to the Vigil (as written), (b) a main rung, (c) an
   Afterlight boss after the Cannon fires, when the Vigil's dead have gone up and she has no one left to dance down.
2. **Is the Vigil a fight?** The Vigil's acolytes never fight (by Ian's card). She stands on the shore outside it, on
   her own stage. (a) The shore, as written, (b) inside the Vigil after all, (c) somewhere unrelated to the Vigil.
3. **The material:** (a) Masque gold with *Persona* (as written), (b) no material: the mask trophy and beads only.
