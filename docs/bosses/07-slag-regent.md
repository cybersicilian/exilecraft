# The Slag Regent

**Rung / act / level band:** rung 5 (beside the Gale Orrery and Mowzie's bosses) / Act 5 / levels 36–45 (the
Regent is level 44). **Fight:** 4 minutes (3:20 for a skilled group, 6 or more for one that never chokes it), 2
phases (3 in Dissonant). **Status:** built (stand-in fight and Blaze look, PR #196, #181); this plan replaces the
fight's middle and gives it its real model.
**Signature verb:** choke its draught: crank the court's four flue dampers shut while it stokes them open; starved
of air it gutters, and only then does it really bleed.
**Lever (a condition, #1130):** a flue is choked when its top has no open air: its damper shut, or anything solid
spanning the top of the stack. The wheel by hand is one road; redstone or a Create contraption on the damper, a block,
slab or sail laid over the stack, or a summoned servant on the wheel are others, and the Regent never asks which.
**Built (#1130), a stand-in until the court is built:** `Draught` in exile-rules, `RegentFlues` and `RegentDraught`.
The summon stamps four 3-tall forge-pillar stacks at (±7, ±7) from where it stands, each topped with a crimson
trapdoor for its damper (shut by hand, by redstone or by a machine). Draught, gutter, backdraft and stoke run as below,
and the stacks crumble when it dies.

**Built (#3095, 2026-12-13; not compiled, not played):** the slag wave is cut and the plan's replacements stand in its
place, each a class beside the entity in `boss/`.
- `RegentBellows`: Bellows Breath, phase 1 only (24-tick tell, a marked 60° cone 8 blocks long, 30/35 of the slam and
  3 s burning).
- `RegentCrank` and `RegentCourt.cranked`: a damper is cranked shut by holding use on it (60/90/120/160 crank-ticks by
  party, one per hand per tick, half again in the Overpour; a hit pauses, progress is kept). **Stand-in:** the wheel
  is the damper itself, the crimson trapdoor; the damper wheel block is art and a block owed. A block or redstone
  over the vent still chokes it at once.
- `RegentStoke`: Stoke is the walk (2.5 blocks/s banked) and the 30-tick wrench, a slam first on whoever stands at
  the damper; fallen, the stack blows open at its call as before. It also keeps the Hollow counter (the first damper
  shut last cycle is flung open from range, a soot ring on its stack).
- `RegentTap`: the Tapping (100 ticks, 45% floor, the leap and three strikes, the plug bursting on the third), the
  tap run (the Regent's slag kept molten on the floor from the tap hole to the south wall, three wide), three
  polished-blackstone bridges that rise as the front passes, and the Tap Surge (every 400 ticks, 40-tick tell, seven
  wide for 60). **As built, not the plan's:** the run lies on the floor rather than in a sunk channel with a sump;
  the bridges cross at z −9, 0 and 9 so the north one clears the furnace's face; away from the court there is no run
  and the crust simply sheds at half health.
- `RegentOverpour`: Dissonant's third phase (60-tick surge, 20% floor, every damper banged open, the run seven wide,
  Stoke every 160 ticks, a 60-tick gutter), Slag Trail and Crucible Rain. It stands for the surge rather than
  climbing into the furnace.
- Stoke's pace is the plan's: 300 ticks banked and 200 tapped (400 and 300 solo), through `Draught.pace`.
- Ladle Fling now comes in phase 1 too (every 7 s), aims at whoever is cranking, and throws five globs beside the run.
- Clips `bellows`, `stoke_wrench`, `tapping`, `overpour`, `crucible_rain`, `stagger` and its own four finisher clips
  are baked (`boss_drafts/slag_regent_plan07.py`).

**Not built from this plan:** the gutter's plate shatter and crust slabs, the clinker mortars, the pillar eruption in
every mode, the 22-block leash and `BossDamage.share`.

**Wreck and passives (Ian, 2026-12-07: "certain bosses, like the Slag Regent, should be more destructive";
[wreck-and-passives.md](wreck-and-passives.md), `RegentWreck`).** The Regent is heavy. The maul's slam dents the
floor where it lands; the jump smash digs a stepped crater the size of its ring (two deep at the middle, one at the
edge, so it can be climbed out of); from the shed on, both fill with molten slag. The pummel's bonk breaks the block
that stops it, two high, no harder than deepslate and never the court's wall: a wall saves you once. Slam and leap cut
its own Forge stone. Its passives: it wades through anything softer than stone in its way; its heat scorches the
ground within 4.5 (nylium to netherrack, grass to dirt, snow and ice to nothing and water, leaves and plants burnt
off), each change puffing clinker; shed, each footfall leaves a cell of molten slag (don't follow in its steps); and at
rest it walks its four flues in turn, plays its stoke and throws each damper open. The flue stacks are never touched. A
wipe mends it all; after a kill only the Forge stone comes back.

## Who it is

The order set a Regent over every forge it could not staff. This one kept the Nether forges at the foot of the
Descent: a furnace that walks, built round a coal of fallen star and fed by four great flues so it would never go
out. When the order left they shut the dampers and banked it inside its own great furnace, and the slag set over it
like a shell. Pour Keeper's metal into the furnace and it wakes, throws the dampers open, and keeps the forge.
(Ledger margin, beside the flue plan: "It breathes through the stacks. Shut them and it chokes. It will not like
that.")

## Summon and arena

**Where.** The Regent's Forge, a round court in the Nether on the polar axis (#1594, built: `RegentCourt`), under
the roof's arrival hollow at (0, 0). Digging down through the Undergarden's floor at the Descent's landing comes out
there (the seams map at ×0.5, #1574). The court is built once per world, the first time the server starts with a
Nether (older worlds on their next start); its floor is 26 blocks under the Nether's roof (y 101 in a vanilla-height
Nether), its ceiling closed so no lava pours in. The way in: a lined antechamber round the arrival hollow, a tunnel
west above the court's ceiling, a ladder well down outside the wall and the court's west gate. The causeway from the
old Nether landing is gone with that landing (#1573).

**Summon.** Use a Kindled Crucible on the **great furnace's mouth**, a 3×3 cold opening in the furnace on the
court's north rim. It pours (20 ticks), the furnace lights over 60 ticks (glow runs along the floor seams, all four
stacks belch flame as their dampers bang open), and the Regent climbs out of the mouth (the emerge, 60 ticks; it
takes no damage and deals none). The boss bar appears when it stands. Built (#1594): the Crucible must click the mouth’s coal or sill within
5 blocks; flame and lava particles flare at the mouth and the Regent appears six blocks out. The timed pour, lighting
and emerge beats, and the mouth’s persistent lit state, are still to build.

**Shape (court centre 0,0; north is −z).**
- A disc of radius 15 (31 across) of Forge stone floor, walled 5 high. Forge stone is
  `#exile_frontier:foundry_stone`: no tool cuts it at a useful speed until Cinderite, which this boss opens (#65), so
  nobody digs in or out.
- The great furnace: 9 wide, 11 tall, 5 deep, set into the north wall from x −4 to 4, with its tap hole at floor
  level under the mouth, plugged with cast iron.
- Four **flue stacks**, 2×2 blackened iron, 7 tall, at (±9, ±9). Each has a **damper wheel** on its inward face at
  chest height. An open stack roars and throws a 2-block flame from its top, visible from anywhere in the court; a
  shut one only smokes.
- No pillars, galleries or ledges besides the stacks, which are 7 tall with sheer sides.

**Arena rule (every mode).**
- **Leash:** 22 blocks from the court centre. Past it the Regent walks home, opens every damper and heals 1% a
  second (as built, measured from the centre instead of the summon spot).
- **Pillaring:** anyone more than 3 blocks above the floor for 60 ticks (the top of a stack counts) gets a magma
  column: 10 ticks of bubbling under them, then a 2×2 column to 3 blocks above them (20%, launch). This is the built
  Hollow counter, made the standing rule.
- **Placed blocks** inside the wall glow at once and slump to nothing after 20 ticks, with a hiss, except on top of a
  stack: a cap over a flue is the lever (#1130), and the Regent answers it the way it answers a shut damper, by
  stoking it off. That is creativity inside the arena at its honest cost; cheese is leaving the fight.
- **Fire resistance doesn't trivialise it:** its hits use a new damage type `exile_frontier:slag`, not in
  `#is_fire`; the burning a hit leaves is ordinary fire, which fire resistance does stop.
- **Wipe or walk-off:** no player within 64 blocks for 600 ticks and it walks back into the furnace. The court
  resets: dampers open, the tap run crusts over, clinker and crust slabs clear.
- **Hollow** seals the west gate with a portcullis of Forge stone bars until the fight ends.

## Model

**Silhouette:** a hunched walking blast furnace with a crown of five chimney flues, a knuckle-dragging maul for a
right fist and a long-handled slag ladle in the left, shelled in four slag plates.
**Size:** 3.5 blocks wide (56 px across the pauldrons), 4.4 tall (70 px to the top of the centre flue), 3 deep.
Hitbox 3.5 × 4.4 (the stand-in is 1.3 × 3.6); both arms and the ladle cup sit inside it. Rendered at scale 1, so one
pixel is 1/16 block everywhere.

**Part tree.** Heights are pixels above the ground (model y = 24 − h). Sizes are w × h × d; x is the model's left.

| Part (parent) | Boxes | Pivot |
| --- | --- | --- |
| `left_leg`, `right_leg` (root) | leg 12×16×12 at h 4–20; clinker foot 14×4×16, 2 px forward, three toes of two joints that bend with the step (`geo_toes.py`, 2026-12-16) | hip, x ±9, h 20 |
| `body` (root) | pelvis 28×8×18 at h 18–26; four tuyere pipes 4×4×6 out the sides at h 22 | waist, h 26 |
| `torso` (body) | furnace 36×30×24 at h 26–56; iron band 38×3×26 at h 40 | waist, h 26 |
| `door` (torso) | furnace door 14×12×2 on the front, h 28–40 (glow) | left hinge, x −7, h 34, front face |
| `plate_chest` (torso) | slag plate 30×12×3 on the front, h 43–55 | its centre |
| `plate_back` (torso) | slag plate 30×22×3 on the back, h 30–52 | its centre |
| `core` (torso) | star coal 8×8×2 behind the chest plate, h 45–53 (Resonance glow, seen once that plate is gone) | its centre |
| `head` (torso) | smelter's hood 14×12×12, h 52–64, 4 px forward; visor slit 10×2×1 (glow) | neck, h 54 |
| `flue_centre` (torso) | stack 6×14×6, h 56–70, 6 px back, cobalt rim 1 px | top of torso, h 56 |
| `flue_1`…`flue_4` (torso) | two 4×10×4 at x ±10, two 4×7×4 at x ±15, cobalt rims; mouths glow | top of torso, h 56 |
| `right_arm` (torso) | upper arm 12×18×12, h 34–52 | shoulder, x −22, h 52 |
| `plate_right` (right_arm) | pauldron 16×10×16, h 50–60 | its centre |
| `right_forearm` (right_arm) | forearm 12×16×12, h 18–34 | elbow, h 34 |
| `maul` (right_forearm) | clinker maul 16×14×16, h 4–18 (cracks glow) | wrist, h 18 |
| `tongs` (right_forearm) | lazy tongs: 12 pairs of crossed rusted-iron bars 1.5×8.5×1.5, pinned at their ends and crossings, folded flat inside the forearm; the maul rides their far end (`boss_drafts/slag_regent_arm.py`) | elbow, h 34 |
| `left_arm` (torso) | upper arm 12×18×12, h 34–52 | shoulder, x 22, h 52 |
| `plate_left` (left_arm) | pauldron 16×10×16, h 50–60 | its centre |
| `left_forearm` (left_arm) | forearm 10×14×10, h 20–34 | elbow, h 34 |
| `ladle` (left_forearm) | haft 3×3×14 pointing forward; cup of five boxes (floor 14×1×14, walls 1 thick, 8 tall); slag surface 12×1×12, 2 px under the rim (glow) | wrist, h 20 |

About 40 boxes. **The crown reads the court:** each outer flue is tied to one court damper and its mouth glows only
while that damper is open, so a glance at the Regent shows its draught. Each `plate_*` part hides when its bit in
its zone breaks (wear 3 in `BossParts`, below); the base texture under it shows glowing seams.

**Texture sheet:** 256 × 256, Box UV. Four images on one layout: `slag_regent.png` (base), `slag_regent_glow.png`
(molten mask: door, seams, ladle surface, visor, maul cracks), `slag_regent_flues.png` (the four outer flue mouths,
drawn per flue by the renderer), `slag_regent_core.png` (the star coal).

**Palette (Acts 4 to 5: blackened iron, cobalt blue, molten orange, foundry soot):** slag crust #3b3431, #514641,
highlight #6a5a50, rust #7a4a32; blackened iron #26262b, #36363d; the order's cobalt on flue rims #2c4a96, #3d63b8;
molten #c8461a, #ff7a1a, #ffb347; white heat #fff0c8; the star coal is Resonance's soft blue-white #cfe3ff, the one
place it shows.

**Glow layers (`GlowLayer`, from `claude/frontier-art-14`):** molten, brightness 0.3 + 0.175 per open damper (1.0
at four); flues, per flue on or off with its damper; core, 1.0 once `plate_chest` is gone, pulsing while it gutters.

**As built (2026-12-03):** a GeckoLib model from the pipeline in the [README](README.md) (`boss_drafts/slag_regent.*`,
`SlagRegentGeoModel`, `BossGeoRenderer`), one 2× HD skin with a glowmask in place of the four images above. Fourteen
clips (`slag_regent.choreo.json`): idle, walk, the maul slam (it lands 0.95 s after the cue, `SLAM_IMPACT`, on the
spot 3.2 blocks ahead), the stamp, the ladle fling (the glob leaves at 0.6 s, `FLING_RELEASE`), the stoke call,
gutter, shed, backdraft, the summon (16 beats of B07 at 136 bpm), the pummel (the accordion fist, below), the jump
smash (it leaves the floor at 1.0 s and lands at 1.8 s, `RegentLeap`; written by `boss_drafts/slag_regent_leap.py`,
below), the organ barrage (its stacks fire in a run from 0.9 s, 0.15 s apart, `RegentOrgan`; written by
`boss_drafts/slag_regent_barrage.py`, below) and death (2.2 s). The crown's dampers swing open
and shut with `DRAWING`; broken plates hide through `BossWear`. Two loops run on controllers of their own over all of
it: `slag` (the ladle's slag bubbles, pops and drips) and `breathe` (Ian, 2026-12-03: "the slag regent's plates
should breathe and pulse with magma"). On each 3 s breath every plate swells 3% and lifts half a pixel off the body
while the magma seam under it (`plate_*_heat`, a frame of ember just past the plate's edge) widens and flares to full
glow, then cools as the plate settles (`SlagRegentGeoModel.glow`, through `BossGeoRenderer.GlowStrength`). As the
Regent nears the shed (`strain`, 0 at full health to 1 at half) it breathes up to twice as fast and its seams cool
less between breaths; a broken plate takes its seam with it, so the shed ends the breathing. The crown breathes too, on
past the shed (Ian, 2026-12-03: "the slag regent's 'organ' at the back should be animated too"; the Ledger's "it
breathes through the stacks"): on each exhale the breath leaves through the five stacks in a run, from the short stack
on one side up to the tall centre and down the other, each stretching while its cobalt rim lifts and flares and its
molten mouth wells up out of it in a tongue. A choked stack's mouth is hidden, so a choked stack only strains against
its damper. `boss_drafts/slag_regent_organ.py` writes these tracks into `breathe`; they key only scale and position, so
the stacks' springs still sway under them. The ladle's hang stays out of both loops: a loop's controller runs after the
clips', and the hang baked into `breathe` had held the ladle still in every clip.

**Multipart, on Monster Expansion's parts (Ian, 2026-12-03: "use the monster parts system"; #890).** The Regent is
a `boss/parts/PartedBoss`: Monster Expansion's part hitboxes ride the GeckoLib model's bones, posed on the server by
its `AnimationPlayer` from the same `geo/entity/slag_regent.geo.json` and `animations/entity/slag_regent.animation.json`
the client draws (`BedrockRig`), so a hitbox swings with the maul through every clip. Each hitbox lands on a zone:

| Hitbox (bone) | Zone | Hitzone | Breaks at (share of max health, whole hits) | Once broken |
| --- | --- | --- | --- | --- |
| `head` | head | 1.25 (the visor, a weak spot) | 20% | destroyed: the head is smashed off, its hitbox with it |
| `plate_chest` | plate_chest, then core | 0.6 | 6% | the star coal shows: core, 2.0, destroyed at 20%, its hitbox with it |
| `plate_back` | plate_back | 0.6 | 6% | bare iron, 1.0 |
| `plate_left`, `plate_right` | the pauldrons | 0.6 | 4% each | bare iron, 1.0 |
| `maul` | maul | 0.8 | 8% | its clinker head breaks off and spills 2 Cinderite; the stump, 1.0 |
| `ladle` | ladle | 1.0 | 5% | it pours out as three globs, its hitbox goes, and the fling ends |
| `left_shin`, `right_shin` | each shin | 0.8 | 6% each | one gone, it drops onto that knee (#2093, `Kneel`; `kneel_left`/`kneel_right`) and hobbles: pushes off its good foot, the stump's knee dragging and that side's arm planted as a crutch, the body coming forward only while the foot pushes (19.5 px a 20-tick step, 1.2 blocks/s, `hobble_*`/`crutch_*`), turning 7° a tick, no jump smash; its slam and its wave stamp become both fists driven into the floor before its knees (`kneel_strike`, 20 ticks, a 2.2-block ring 2.4 out). Both gone, it **falls on its face** (`Gait`, `Fall`): every blow it was winding is called off, the strip it will land on (its 4.4-block length, its width) is marked in slagfire, it sways back on its stumps for 8 ticks and goes over, hitting the floor at 24 ticks for 0.6× its attack on anyone still under it (shoved out to the side); it lies `downed` till 92, pushes up onto its arms by 112, then **crawls**: an arm reaches, plants and hauls the body up to it, then the other, 0.8 blocks/s in lurches (each haul thuds and scrapes clinker), turning 2.5° a tick (half that per arm lost). Fallen it pummels, leaps, lobs and flings nothing; its one blow is the maul raised off the floor and brought down 3-4 blocks ahead (`prone_strike`, 20 ticks, a 2.2-block ring, only at what lies within 35° of its facing, then 40 ticks still), and the same strike starts each wave, which rolls from where the maul lands. It shoves no one and isn't knocked back, steps up a block at most, and its box is as low as it lies (2.7 blocks). Killed fallen, it sinks flat where it lies |

A hit counts against the Regent's health times the hitzone (then armour and the draught as before), and the whole hit
against the zone's own health. A zone shows its wear as it goes: cracked at a third, shattering at two thirds, broken
(synced, two bits a zone; the renderer hides the bone and shows `<zone>_crack1`, `_crack2`, `_stump`). The half-health
shed breaks every plate still on. A blow on its own box whose line (your aim, an arrow's flight) runs through a hitbox
lands on that part, so the star coal inside the body box can be hit; other hits on the box (legs, belly) count as
plain. Its walk and idle run on the world clock on both sides (`BossParts` on the server, `WorldClockController` on
the client), so the maul's hitbox swings where the maul is drawn. Every hit shows Monster Expansion's damage number, bigger and brighter on a weak spot. Fire,
lava and its own globs never land on a part.

**Weight, slag and death (2026-12-03; `BossImpact`, `RegentSlag`, #2086).** Its blows shake the camera
(`BossImpact.shake`, scaled by the player's Screen Effect Scale and Bravery) and stop on a hit (`BossImpact.hitStop`:
its body, AI, wind-ups and clips hold 2 to 5 ticks; the struck player's view kicks, scaled by Damage Tilt): the slam
(a 4-tick stop on a hit), the pummel's jabs (2) and bonk (4), the jump smash's landing (the biggest shake it has; a
3-tick stop on the floor, 5 on a hit), the stamp as its ring starts rolling, each organ stack's thump and each jet's
burst, a damper banging open, a Hollow eruption. Its phase beats: the shed roars and shakes the court while it stands
through the shed clip; the Dissonant third phase is its stoke call under a sharper jolt. Its globs and jets no longer
set vanilla fire: they leave its own slag (`RegentSlagBlock`, a pixel-thick layer on the floor drawn by
`tools/textures/regent_slag.py`) that cools through four looks, molten, cooling, setting (about 5.5 s in all, glowing,
fuming and hissing, burning 4, 3, then 2 a touch as a hot floor, at most twice a second) and a black crust that harms
nobody and crumbles away 2 s later. Only standing in it burns (leaping over it does not), and every burn the fight sets
is now 1 s, timed to its hit, so a player is alight only when they were hit or chose to stand in slag. When it falls,
its slag crusts over at once. Its death runs 3.8 s: the organ wheezes out stack by stack along its run, the slag in its
body sets (fume, its last cinders, every glow on the model going dark over 2.5 s), it hangs slumped while its crust
cracks, then it bursts apart in clinker and ash under the biggest shake of the fight, never vanilla's puff of dust.

```
         ▐▌ ▐█▌ ▐▌          crown flues, each lit while its court damper is open
     ▄▄▄▄▐▌▄▐█▌▄▐▌▄▄▄▄
   ▐████▌[hood]▐████▌       pauldrons (plates)
   ▐▓▓▌ ███chest██ ▐▓▓▌
   ▐▓▓▌ ██[door]██ ▐▓▓▌     furnace torso; door glows
   ▐▓▓▌ ██████████ ╞═══╗    ladle held forward
   ███  ▐▌      ▐▌  ╚═══╝
  ▐███▌ ██      ██          maul hangs 4 px off the floor
```

## Animations

Every tell starts on the server, as an entity event (Frontier's numbers from 70) or synced state, so every client
sees it on the same tick. Synced data: `PHASE`, `DAMPERS` (4-bit open mask), `STATE` (normal, stoking, guttering,
backdraft, scene), `PLATES` (4-bit mask), `STOKE_TARGET` (damper index or −1).

| Animation | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always (loop) | 80 | torso swells 2% and settles like a bellows; flues bob 1 px; ladle sways |
| walk | limb swing | 30 (loop) | heavy stride ±22°, body rolls ±3°, maul drags |
| emerge | event 81 | 60 | climbs out of the furnace mouth: hands on the rim, hauls up, stands |
| maul_slam | event 70 | 30 | 18 windup (arm overhead, torso back 8°), 4 strike, 8 recover |
| bellows | event 71 | 44 | door swings 100° open over 24, torso leans in for the 20-tick blast |
| ladle_fling | event 72 | 36 | 24 scoop (dips to the floor or the tap run), 12 fling up and over |
| stoke_call | event 73 | 20 | head snaps to the damper it wants, arms spread, bellow |
| stoke_wrench | `STATE` stoking at the wheel | 30 | both hands on the wheel, torso twists 40° and back; the wheel spins |
| gutter | `STATE` guttering, event 74 on entry | 100 | slumps to one knee over 10, flues go dark, chest heaves slowly, rises over the last 14 |
| plate_shatter | event 75 + `PLATES` | 6 | the plate jumps 2 px out and hides; a crust slab lands beside it |
| backdraft | event 76 | 50 | 40 drawing in (torso swells 8%, flue particles stream inward), 10 burst upright, arms out |
| tapping | event 77 | 100 | 20 leap to the furnace, three maul strikes on the plug at 40, 60 and 80, steps back into the pour |
| overpour | event 79 (Dissonant) | 60 | climbs into the furnace mouth, the furnace roars, it steps out |
| crucible_rain | event 80 (Dissonant) | 60 | ladle raised high overhead, held, flicked |
| death | vanilla death | 20 | slumps onto the maul; every glow fades to 0 |
| pummel | `PUMMEL_CUE` (78 in the code) | 64 | arm comes up level over 18; the tongs shoot the maul out half way twice (jabs at 20 and 28) and all the way at 40 (the bonk, 84 px), hold, then fold home by 55 |
| organ_barrage | `ORGAN_CUE` (80 in the code) | 50 | 11 brace (feet planted, the furnace tipped 12° so the crown leans toward the court, shoulders hunched, ladle arm out), 17 draws breath (tipped 18°, fire welling in every open mouth); from 18 the stacks fire in a run from its right to its left, one every 3 ticks (short, tall, centre, tall, short): each whips back on its spring as its jet leaves, the furnace bucks 4° under each shot, and each sounds the next note of a minor chord; the stacks smoke as it straightens by 50. Only rotation is keyed on the stacks, since the `breathe` loop's controller runs after the clips' and keys their scale and position; a choked stack's mouth is hidden, so it throws no fire and only coughs soot off its damper (`boss_drafts/slag_regent_barrage.py`) |
| jump_smash | `LEAP_CUE` (79 in the code) | 60 | 18 crouch (knees deep, maul hauled overhead, ladle arm out, stacks roaring), push-off at 20 (legs straight, toes down), tucked at the top of the arc with the maul cocked behind its head, the swing from 32, the maul into the floor at 36 (its head bites 3 to 7 px in), bent over it to 49, wrenches it free and stands by 60; the server carries the body along the arc, the clip only poses it (feet grounded in every frame) |

## Attacks

Damage is a share of an on-band player's health after on-band armour, turned into numbers by level (see Build
plan). No single hit is above 45%: one mistake never kills a healthy player, two can.

**The verb: draught.** The Regent takes damage according to how many dampers stand open: four ×0.35, three ×0.5,
two ×0.7, one ×0.9. **Cranking** a damper shut is a held use on its wheel: 120 crank-ticks at four players (60 solo,
90 for two or three, 160 for seven or eight), and every player on the same wheel adds one per tick, so two on a wheel
shut it in 60 ticks. A hit pauses cranking; progress is kept. Shutting the last open damper makes it **gutter**: the
flues go dark and it slumps to one knee for 100 ticks, taking ×2, and one plate shatters (chest, back, right, left in
that order) into a 3×2×1 crust slab, 2 blocks high, that stays on the floor. Then it answers with a Backdraft (below),
which bangs every damper open again. A cranking player can't attack, so every group decides who works the wheels and
who works the Regent.

### Phase 1: Banked (100% to 50% of the bar)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Maul Slam | right arm rises overhead, maul cracks brighten, iron scrape `maul_raise`; 18 ticks; only when a player is within 5 blocks in front | a 3-wide, 5-long strip straight ahead (the maul's reach) | step sideways out of the strip; its 20-tick recovery is the melee window | 35%, knockback 1.5 blocks |
| Accordion Pummel (Ian, 2026-12-03: "accordion pummel its fist and extend it to do a ranged bonk") | every 6 s, when a player stands between 4.5 blocks and the bonk's reach with a clear line: it turns so its fist's line runs through them and holds that facing, the right arm comes up level, the tongs grind; a flame lane marks the ground from the cue, its bar meeting the far end as the bonk lands; 40 ticks to the bonk | the lazy tongs in its forearm shoot the maul out half way twice (jabs at 20 and 28 ticks, about 5 blocks), then all the way (about 8 blocks), down a lane 1.2 blocks wide; the fist stops at the first block in its way | step out of the lane, close inside 4.5 blocks or put a block in the lane; the fist is the maul's hitbox, so strike it while it is out, and once the maul breaks it has no fist to throw | jabs 0.35× the slam's damage, the bonk 0.85× and a 1.6-block shove (`RegentPummel`) |
| Jump Smash (Ian, 2026-12-03: "The Slag Regent should have a jump smash too") | every 10 s, when a player stands 9 to 18 blocks off on the floor in sight, and the arc and landing are clear and inside the court: it turns on them and crouches with the maul hauled overhead, the stacks roar, knees grind; a ring of radius 3.5 is marked on the floor round where they stood from the cue, filling out to its edge; 36 ticks to the blow (20 crouching, 16 in the air) | it leaps along a scripted arc 3.5 blocks high (`Leap`) and drives the maul into the floor in the ring, its body coming down inside it; it stays bent over the maul for 24 ticks | walk out of the ring (at a walk, 3.5 blocks takes under a second); it never leaps through a wall or out of its forge, so cover between you is a way out too; its 24 ticks bent over the maul are the melee window; guttered in the crouch it stays down, guttered in the air it lands without swinging | 1.0× the slam's (35%), thrown 1.2 blocks out of the ring (`RegentLeap`); with the maul broken it comes down from the forearm's stump as the slam does: its body lands nearer the mark, the ring is 0.6× (2.1 blocks) and the blow 0.6× (#2097) |
| Flue Barrage (Ian, 2026-12-03: "The slag regent should lob jets of fire from its pipe organ") | every 10 s (7 s once shed), at everyone within 24 blocks: it turns on its target, plants its feet and hunches so its crown of stacks leans toward the court, fire wells in every open mouth; a ring of radius 2 is marked on the floor for each jet from the cue, filling out to its edge as that jet comes down; 36 to 60 ticks to each landing | each stack that draws lobs one jet of fire (`FlueJetProjectile`, its own model) in a run from its right to its left, 3 ticks apart: up to five at full draught, the centre stack firing while any other draws. Jets are dealt round the players in turn, the first on each where they stand, any more on the same player 4.5 blocks off to either side, then behind and before. Each flies a fixed arc onto its ring and bursts there, spilling the Regent's slag on the spot (three cells along its way; below) | walk out of your ring, between the others (their gaps run on the diagonals); a block overhead or in the arc stops a jet where it hits; every damper shut is one jet fewer, and shutting one while it draws breath takes that stack's jet out (its ring goes); it stands braced through the whole barrage, the window to hit it | 0.55× the slam's (about 20%) and 1 s burning (`RegentOrgan`) |
| Bellows Breath | furnace door swings open, wheeze `bellows_open`; 24 ticks; embers rise from the floor inside the cone | 60° cone, 8 blocks | get beside or behind it | 30% and 3 s burning |
| Ladle Fling | ladle dips and scrapes, slosh `ladle_scoop`; 24 ticks; it aims at a player on a wheel if there is one (that wheel rattles: `wheel_warn`), else the farthest player | three molten globs in a spread (as built), the Regent's slag in a plus where each lands (below) | step off the wheel and sidestep the arc (progress is kept); the globs are visible all flight | 15% each |
| Stoke | every 300 ticks while any damper is shut: head snaps round and it bellows (`stoke_call`, 20 ticks), the target damper's wheel glows; it walks there (2.5 blocks/s) and wrenches it open over 30 ticks (`stoke_wrench`) | that damper opens; it uses Maul Slam on anyone at the wheel when it arrives | it ignores everyone on the way, so shut the other dampers while it walks, and clear the wheel it wants; it stands still for the 30-tick wrench, a free window to hit it | (Maul Slam's) |
| Backdraft | after every gutter: it draws breath, particles stream into it from all four stacks, the floor within 8 blocks glows orange, `backdraft_draw` rises; 40 ticks; each stack's base glows too | an 8-block blast from its feet, and a 3-block flame burst round the base of each stack as its damper bangs open | be past 8 blocks from it and 3 from any stack when it lands (a sprint covers 8 in 28 ticks) | 45% blast, 20% stack burst |

**Transition, the Tapping (at 50%).** See the memorable moment. 100 ticks, during which it can be hit but its health
can't fall below 45%, so burst damage can't skip phase 2.

### Phase 2: Tapped (50% to 0; to 25% in Dissonant)

The court now has the **tap run**: a 3-wide channel of molten slag from the furnace's tap hole south along x = 0 to
a sump at the south wall. Its surface is 7/16 of a block below the floor, so anyone who steps in can walk straight
out. It burns 20% a second (in 10-tick steps) and sets you alight. Three cast-blackstone **bridges**, 3 wide and one
block proud of the floor with stair ends, cross at z −10, 0 and 10. Two stacks stand on each side. The Regent wades
the run at 70% speed and walks 3.2 blocks/s elsewhere. Bellows Breath ends (the tap is the door now) and Stoke comes
every 200 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Maul Slam | as P1 | as P1 | as P1 | 35% |
| Accordion Pummel | as P1 | as P1 | as P1 | as P1 |
| Jump Smash | as P1; it leaps the tap run where the arc clears | as P1 | as P1; a bridge is no shelter, but the run is no barrier to it either | as P1 |
| Ladle Fling | as P1; within 4 blocks of the run it scoops from it (the cup flares brighter) | five globs instead of three | as P1; spread so one arc can't catch two | 15% each |
| Flue Barrage | as P1, every 7 s (the plan's clinker mortars, one per player besides, are not built: slag spills where each jet lands instead) | as P1 | as P1 | as P1 |
| Tap Surge | the furnace roars, the run brightens and bubbles, `surge_swell`; 40 ticks; the floor 2 blocks either side glows | for 60 ticks slag spills 2 blocks either side of the channel (7 wide); bridges stay dry | get clear of the run or onto a bridge | 20% a second |
| Stoke and Backdraft | as P1, Stoke every 200 ticks, wading the run if it must | as P1 | as P1, now routing round clinker, slabs and the run; a bridge is the fast way across | as P1 |

**The attack director** (unseen by players): at most two tells run at once, big hits (30% and up) land at least 40
ticks apart, a Tap Surge never starts within 40 ticks of a Backdraft, and Ladle Fling never picks the same wheel
twice running. Every combination therefore leaves a safe spot that its tells show.

## The memorable moment

**The Tapping**, at half health. The Regent stops mid-stride, turns to the furnace, and the furnace answers with a
roar that shakes the screen (camera shake 10 ticks). It leaps to the tap hole: a 20-tick crouch first, and the
landing spot glows on the floor during it. It strikes the plug three times, at ticks 40, 60 and 80, each a deep
`tap_strike` clang across the court, the plug cracking more each time. On the third it bursts. A front of molten slag
runs down the court at half a block a tick (`tap_burst`, a rushing pour), taking 60 ticks to cross 31 blocks, so
anyone in its path has three seconds and a channel only 3 wide to step out of. The Nether ceiling over the court
lights orange. The Regent steps back into the pour with its plates smoking, and phase 2 begins.

It is built from parts in this plan: the event-77 animation, a 100-tick `scene` in `BossPhases` with a 45% health
floor, and `RegentCourt.openTapRun`, which sets the slag front block by block from the tap hole as `TempBlocks`.

The beat players will remember second: the **first gutter**. The last wheel spins shut, all four stacks fall quiet at
once, the Regent's crown goes dark, it drops to one knee wheezing, and its chest plate falls away to show a
blue-white star coal, the one Resonance light in the fight.

## Difficulty and fairness

**First attempt (on-band four).** Nobody cranks at first; they hit it at ×0.35 and wonder why the bar barely moves.
Someone notices the stacks and the crown. All four rush the wheels, so nobody is on the Regent, and it walks over and
Maul Slams the pair at the first stack it stokes. When they first make it gutter, they hit it, stay close, and the
Backdraft catches two. A group that survives that meets the Tapping front on x = 0, then phase 2's mortars (eight at
full draught) and surges. Expected first result: a wipe in phase 2, around 30%.

**Mastery.** Two crank, two fight. The crankers shut the far pair of dampers while the Regent is busy, then the near
pair while it walks to stoke the far ones, so it guts on the way. Fighters keep it facing away from the wheels. Every
cycle ends in a gutter at about 300 ticks, all four plates are off by early phase 2, and with shut dampers the Flue
Barrage fires half as many mortars. Skilled kill: about 3:20 with little damage. A group that never cranks still wins
in about 6 minutes, if it survives that long against full-draught barrages.

**Why every death is the player's own.**
- Each attack has one tell that means only it, 18 to 60 ticks long, shown on the floor where it lands.
- Its draught is always visible twice over: the stacks' flames and its own crown.
- It never walks faster than a walking player (4.3 blocks/s), and nothing stuns: after a knockback, 20 ticks pass
  before it can hit the same player again. Its one fast move is the jump smash, and its landing ring is on the floor
  for the 1.8 s before it comes down.
- Slag damage counts in 10-tick steps and every pool can be walked out of. Burns that land on the legs through
  Exile Core's per-limb health don't break a leg during this fight (the slow would turn one mistake into a second),
  so burns hurt but never trap.
- Maul and Bellows punish standing in front (melee, mostly); the pummel answers keeping just past the maul and the jump
  smash keeping further off; Ladle Fling picks a cranker or the farthest player (range, mostly); the Backdraft punishes
  staying close. Neither melee nor range is the safe answer.

**The hardest combination and its way out.** Phase 2: a Stoke walks it towards the east pair, a Ladle Fling is aimed
at the cranker on the west wheel, eight mortar rings land, and a Tap Surge widens the run. The director has kept the
surge clear of any Backdraft and the big hits 40 ticks apart. The way out: the west cranker steps off (progress is
kept) and onto the middle bridge, which the surge never reaches and where no ring can sit for long; the east pair
gives the Regent its wheel and crosses behind it while it wrenches.

## Adds

None. The fight is one big body and the court's machinery; adds would muddy who is cranking and who is fighting. The
clinker from Flue Barrage and the slabs from shattered plates are the terrain that fills the court as it goes.

## Resonance modes

**Dissonant: the Overpour (25% to 0).** At a quarter health it climbs back into the furnace (60 ticks, health floor
20%), the furnace surges, and every damper bangs open. Remaining plates blow off. The run stays 7 wide (no more Tap
Surge, and the bridges are the only crossing). Dampers stiffen: cranking takes 1.5 times as long. A gutter lasts 60
ticks. Attacks:
- **Slag Trail:** every block it walks on turns molten for 100 ticks, so its Stoke walks draw hazards across the
  court.
- **Crucible Rain** (every 600 ticks): ladle raised high for 60 ticks, `crucible_rise`; the safe places are cool
  circles of radius 3 round the base of every shut stack, shown as clear floor inside the falling embers. Everywhere
  else takes 35%. No shut damper, no shelter.
- **Maul Slam, Flue Barrage, Stoke and Backdraft** as in phase 2, Stoke every 160 ticks.

The Adrenaline dodge (Exile Core, on in Dissonant and Hollow) passes through a Maul Slam, a Backdraft and a mortar.
**Dissonant-only drop: the Smother modifier** (Exile Tinkers, one slot): a hit on a burning target puts its fire out
and deals 1.5 damage for each second of fire it had left. Its one role: it turns an enemy's fire into your damage.

**Hollow counter: "shut the same damper first and it learns to knock it open from range."** It remembers which damper
the group shut first in the last cycle. Next cycle, the first time that damper shuts, it Ladle Flings it open from
wherever it stands instead of walking (the same 24-tick tell, aimed at the wheel; the glob hitting the wheel opens
it). That stack wears a soot ring so the group sees what it learned. Change your order and it learns nothing.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Regent's Ember (the core: opens Cinderite in the foundry and Create's superheated tier) | 1 per player present, up to 4 | 1 |
| Cinderite ingots (Tinkers head and binding metal; its one role is breaker: it cuts Foundry and Forge stone, #65) | 8 | 2 |
| Trophy part: the Regent's maul head, a Tinkers hammer head cast in Cinderite with its own look | 1 | 10% |
| Apotheosis gem, epic (Act 5's rarity floor is 36) | 1 | 50% |
| Exile Core coins | 3 sapphire beads | 1 sapphire bead |
| Dissonant only: Smother modifier | 1 | 1 |

The death sets `boss/slag_regent` and calls `Resonance.bossFell` (as built). The Stoker resident (Act 5 plan) moves
into the landing after the first kill.

## Sound

All under `exile_frontier:entity.slag_regent.*`, subtitled.

| Event | What it's like |
| --- | --- |
| `ambient` | a furnace breathing: a low draw and slow crackle, louder with more dampers open |
| `hurt` / `hurt_bare` | iron on slag, a dull clink / a hiss with a bright ring once bare |
| `death` | a long cooling tick and settle, like a forge left overnight |
| `emerge` | stone grinding at the furnace mouth, then a heavy footfall |
| `maul_raise` / `maul_land` | iron dragged on stone / a deep anvil thud |
| `leap` / `leap_land` | knees grinding and a heave / the maul into the floor, an anvil thud under a blast (vanilla stand-ins in the clip and `RegentLeap` until these are made) |
| `bellows_open` / `bellows_blast` | a door creak and wheeze / a flat roar of flame |
| `ladle_scoop` / `ladle_fling` | a thick slosh / a wet whoosh |
| `stoke_call` / `stoke_wrench` | a bellow / iron screeching round on its spindle |
| `gutter` | flame dying in a flue, then slow wheezing |
| `plate_shatter` | ceramic and iron breaking |
| `backdraft_draw` / `backdraft_blast` | air sucked down four chimneys / a whump and a rush of flame |
| `tap_strike` / `tap_burst` | a bell-like clang on cast iron / a rushing pour |
| `surge_swell` | slag bubbling up and over |
| `flue_thoomp` / `mortar_land` | a mortar cough / a heavy splat and sizzle (stand-ins: a low firework launch with a didgeridoo note up a minor chord per stack in the clip; a fire charge and lava pop where a jet bursts) |
| `overpour` / `crucible_rise` | the furnace at full draught / a rising whistle |
| `block.damper.crank` / `.wheel_warn` / `.open` / `.shut` | a ratcheting wheel / a hard rattle / a bang and a roar / a clank and quiet |
| `slag_hiss` / `slag_pop` | slag setting and burning a foot / a hot pool bubbling (`RegentSlagBlock`; stand-ins lava extinguish / lava pop, #2163) |
| `organ_wheeze` / `crust_crack` | the death's organ wheezing out stack by stack / its crust ticking and cracking as it cools (`deathBeat`; stand-ins fire out / basalt breaking) |
| `phase_roar` | its phase change, the furnace roaring (stand-in blaze ambience) |

A boss with no ambient call roars `exile_frontier:boss.phase_roar` at a phase change (`FrontierBoss.phaseBeat`;
stand-in ravager roar, #2163).

## Build plan

**Classes** (new package `boss/regent/`; the built entity is already 507 lines, so the fight splits):
- `SlagRegentEntity`: attributes, synced data, goals, save and load, drops; hitbox `sized(3.5F, 4.4F)`.
- `RegentDraught`: damper state, the damage multiplier, Stoke, gutter, plates, Backdraft.
- `RegentMoves`: Maul Slam, Bellows Breath, Ladle Fling, Flue Barrage, Tap Surge, Slag Trail, Crucible Rain, each a
  small record of tell, shape and effect run through the shared `Telegraph`.
- `RegentCourt`: court geometry (stacks, bridges, tap run), the Tapping front, the wipe reset, and a portable kit
  for the Recurrence (four temporary stacks at (±9, ±9) round its arena and a temporary run).
- Blocks: `FlueStackBlock` with a `DamperWheelBlock` (OPEN, crank progress in its block entity; a held use spins it,
  like Create's valve handle but needing no network), `MoltenSlagBlock` (not a fluid, light 15, slag damage),
  `ClinkerBlock`, `CrustSlabBlock`, `GreatFurnaceMouthBlock` (LIT), the tap plug.
- `KindledCrucibleItem`: used at the furnace mouth (built, #1594); `RegentCourt` builds the court, the furnace, the
  four stacks and the way in on the Nether's axis (built: 2×2 stacks of forge pillar with the damper on top of the
  inner corner, 3 high so it is in reach, as #1130's flues read it; the side damper wheels and 7-high stacks are
  still the plan).
- Client: `SlagRegentModel`, `SlagRegentAnimations` (using `Keys`), `SlagRegentRenderer` with the three glow layers,
  replacing the Blaze stand-in.
- Data: damage type `exile_frontier:slag` (not `#is_fire`), loot table, sounds, lang, the existing bestiary entry
  `data/exile_frontier/exile/bestiary/slag_regent.json` updated (habitat the Regent's Forge, level 44; drops;
  weakness "shut its dampers"; the Ledger margin as its lore line), and its row in `bosses.csv`.

**Built beside the plan:** `RegentPummel` (the accordion fist) and `RegentLeap` (the jump smash) are their own classes
in `boss/`, each with its GameTest (`RegentPummelGameTest`, `RegentLeapGameTest`). The jump smash flies on `boss/Leap`,
the scripted arc the Splinter Matriarch's pounce brought, moved out of her package as its second user arrived.
`RegentOrgan` (the Flue Barrage) is one too, with `RegentOrganGameTest`; its jets (`FlueJetProjectile`, drafted by
`boss_drafts/flue_jet_rig.py`) fly on `Leap` as well, timed on the world clock so the server and every client draw the
same arc and each comes down as its ring fills.

**Reused:** `MoltenGlobProjectile` as is (Ladle Fling, and the Hollow glob that opens a wheel); the fire bookkeeping
(generalised below); the leash and boss bar; the built Hollow pillar eruption (now the standing rule); `Resonance`;
`GlowLayer`, `Keys` and server-sent animation events from `claude/frontier-art-14`; Forge stone's breaker rule;
Exile Core's per-limb health and Adrenaline.

**Shared boss primitives** (a `boss/core/` package, not this class):
1. `BossPhases`: synced phase, health thresholds, Dissonant's extra phase, scripted scenes with a health floor.
2. `Telegraph` and `AttackDirector`: a tell with ticks, entity event, sound and floor shape, landing on a callback;
   the director caps concurrent tells and spaces big landings.
3. `FloorMarker`: circle, ring, cone and strip shapes drawn on the floor (the Keeper's pour line and the Ring's toll
   would use it).
4. `ArenaRule`: leash with return and heal, anti-pillar eruption, placed blocks slumping, the Hollow seal, wipe reset.
5. `TempBlocks`: blocks a boss set, with expiry, saved across reloads, cleared on death or reset (the built `fires`
   map, generalised).
6. `BreakableParts`: built as `boss/parts/BossParts` (#890): zones with hitzones, part health, wear synced two bits a
   zone for the model to hide, crack and stump bones (the Mossback Engine's moss would use it).
7. `ArenaControl`: a held-use block with shared progress, scaled by group size and paused by damage, that a boss
   can read and undo. The Regent's dampers are the first; any fight over machinery reuses it.
8. `BossDamage.share(level, fraction)`: turns a health share into damage on the level curve, so every plan's table
   means the same thing.

**GameTests** (`RegentGameTest`):
- Written for #1130 (not yet run): `BossLeverGameTest.regentChokedByACappedStack`, a block over an open damper chokes
  that flue, shutting the last gutters it at ×2, and the backdraft blows the cap off and the damper open.
- Draught: with 4, 3, 2 and 1 dampers open the same hit deals ×0.35, ×0.5, ×0.7 and ×0.9; shutting the last one
  gutters it for 100 ticks at ×2 and clears one plate bit.
- Cranking scales: one player shuts a damper in 120 ticks at four in range, two players on it in 60; a hit pauses
  progress without resetting it.
- Stoke: 300 ticks after a damper shuts it walks to it and opens it; a player at that wheel gets the Maul Slam tell.
- Backdraft: a player at 7 blocks takes the blast, one at 9 doesn't; a player at a stack's base takes the burst.
- The Tapping: at 50% the scene runs 100 ticks, health stays at or above 45% during it, the run is open after it.
- Arena rule: a placed block is gone after 20 ticks; a player on a stack top for 60 ticks gets the eruption; dragged
  past 22 blocks it walks home, opens every damper and heals.
- Hollow: the damper shut first last cycle is flung open at its next shutting.
- No entry in the attack table deals more than 45% at level 44.
- Recurrence: spawned with no court, it lays its portable kit and clears it on death.

**What changes from the code as it is:**
- The slag wave goes: jumping a ring is the Tolling Ring's verb, so the two collided. (Done, #3095; its `Wave` code
  was dropped, `GroundArc` and `GroundMark` already serving as the shared tells.)
- The phase-2 crust-shed (armour 18 to 4, speed 0.2 to 0.3) becomes the draught multiplier; armour drops to the
  vanilla base so Apotheosis and level scaling don't stack on it.
- The Dissonant twin waves become the Overpour; the Hollow pillar eruption becomes the rule in every mode, and Hollow
  gets the damper counter.
- The leash is 22 blocks from the court centre, not 32 from the summon spot.
- Health is 5400 as the solo base (17550 for four, 33750 for eight; 1400, then 2400 on 2026-12-06, then 5400 on
  2026-12-16 by Ian's Q1 so it sits inside the yardstick's Act 5 window, [yardstick.md](../progression/balance/yardstick.md)) until a playtest; attack damage moves to
  `BossDamage.share`.

**One and eight players.** Health ×(1 + 0.75 × (players − 1)). Solo: a damper takes 60 crank-ticks, Stoke comes
every 400 ticks in P1 (300 in P2), Flue Barrage fires one mortar per open damper and no more. Eight: 160 crank-ticks,
so pairs are needed; Ladle Fling aims at two crankers at once; Flue Barrage fires one per open damper plus one per
player (up to 12).

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Regent's Ember: one per player present (ladder-wide).
- Phases: three at rung 5 and up (#181).
- The built slag wave is cut.

The questions as the planning pass left them:

1. **Phases.** #181 says both rung-5 bosses need three phases; the Bosses table gives Acts 5 to 9 two, with
   Dissonant adding a third. This plan follows the table. Options: (a) keep that; (b) make the Overpour a Standard
   third phase and give Dissonant a new one.
2. **Ember count.** (a) One Regent's Ember per player present on the first kill (this plan), so each player can open
   Create's superheated tier in their own base; (b) one per kill, so the group shares one and refights for more.
3. **The built slag wave.** (a) Cut it, as planned, because jumping a ring is the Tolling Ring's verb; (b) keep it in
   phase 1 as an unjumpable wall 2 blocks high with gaps, so stepping through a gap is the answer and it no longer
   collides.
