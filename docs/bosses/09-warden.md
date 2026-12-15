# The Warden

**Rung / act / level band:** rung 6, Act 6, level band 45-55 (the boss is level 52). **Fight:** 4 minutes (3-5),
2 phases (Dissonant adds a third). **Status:** built 2026-12-13 as a layer on vanilla's Warden (#2292; not compiled,
not played): `boss/warden/` on `boss/layer/LayerFight`, DESIGN-CALLS "The vanilla reworks are layers". Where this plan
says `WardenBossEntity`, read `WardenFight`; the rig (plates, heart) and the bespoke clips and particles are art owed.
**Signature verb:** pass the noise. It is blind and hunts the loudest sound, so the group decides who is loud and
who goes silent, and hands its attention from player to player.
**Lever (a condition, #1130):** the noise that reaches it picks its target (How it hears, below). Anything that
changes what reaches it counts: sneaking, a decoy (a thrown projectile, the bell, a brass speaker), the Hushed
modifier, wool underfoot, soundproof glass between you and it.

## Who it is

The artificers did not build the Warden. They found it under the Hushed City when they dug for echo shards, and it
was already listening. The city's bells and shriekers were their attempt to tune it: as long as the city stayed
quiet, it stayed below. The Ledger's margin note on the last page of the city survey reads "It does not see you. It
hears what you do." Ring the Sculk Tuning Bell and you are telling it the city is yours now. It comes up to argue.

## Summon and arena

- **Where.** The heart of the Hushed City (vanilla's Ancient City, renamed in `docs/worldgen.md`): the plaza in front
  of the reinforced deepslate frame, which is also Deeper and Darker's Otherside portal.
- **The Sculk Tuning Bell.** A block. Recipe at the engineering bench: 4 echo shards, 1 sculk shrieker, 2 Bellbronze
  ingots (the Tolling Ring's metal, so rung 1 tunes rung 6). Placed and rung (empty-hand use) inside the
  `minecraft:ancient_city` structure's `city_center` piece bounding box, it calls the Warden. Anywhere else, `Cue.no`
  (a dull knock and dust). The bell's position is the arena's centre.
- **Emergence.** The floor 6 blocks in front of the bell (towards the frame) cracks with sculk particles for 40
  ticks, then the Warden plays vanilla's emerge (134 ticks), invulnerable and passive. The fight starts when it stands.
  The boss bar ("The Warden", cyan, `NOTCHED_10`) appears for everyone within 40 blocks.
- **Shape and size.** A disc of radius 22 blocks round the bell, 18 blocks tall from the bell's floor, built of what is
  there: the plaza's deepslate tiles, its two shallow tiers and the frame's base. If fewer than 4 sculk shriekers stand
  within 18 blocks, the setup places the missing ones at radius 14 on the compass points (fight-placed, removed after).
- **The bell stays.** It is part of the arena (see "Ring the bell" below) and cannot be broken while the fight runs.
- **Leash.** The Warden never goes more than 24 blocks from the bell. Dragged further, it drops its target, walks back,
  and heals 1% of its health a second until it is home (the Slag Regent's rule).
- **Reset.** If no player is within 30 blocks for 200 ticks, it digs into the floor (vanilla's dig, 100 ticks) and the
  fight resets at full health. The bell can be rung again after 1200 ticks.
- **Anti-cheese.**
  - *Pillaring:* it is blind, so walls and height do not hide you; its Sonic Lance passes through blocks (shown on the
    floor, see Attacks). A player more than 4 blocks above the bell's floor counts double noise.
  - *Digging in:* if its heard target is below the arena floor or has no path to it, it digs (vanilla dig, 100 ticks,
    with sound) and emerges under the target's last heard spot (emerge cut to 40 ticks, with a 1-block shockwave). Long
    tell, honest, vanilla's own move.
  - *Placed blocks:* placing a block is loud (+40 noise). Every block placed in the arena during the fight turns to
    sculk vein and drops nothing 200 ticks later ("the city takes it back").
  - *Wool and carpet:* a road, not a skip (#1130). Standing on wool halves a player's step and landing noise, and
    noise that passes through wool or soundproof glass on its way to the Warden is halved. Placing them is as loud
    as any placed block (+40) and the city takes them back in 200 ticks, so a carpeted plaza is not a silent one.
- **Hollow** seals the arena: a sculk veil (barrier blocks dressed as sculk vein, removed after) stands at radius 23.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light, its field only.** Its blows break nothing
beyond vanilla's (they break nothing). **At rest** it listens, sniffs and settles, and sculk creeps from where it
stood: plain sculk, never sensors or shriekers (the fight's noise is the players'), never over wool or carpet (the
quiet road stays), mended on a reset. **In the fight** vanilla's darkness is its passive.

## Model

**Kept and extended.** The Warden keeps vanilla's geometry and texture (it is a rework, and players must recognise it
in one look), drawn by our own `HierarchicalModel` that uses vanilla's part names and box sizes, so vanilla's
`WardenAnimation` definitions (emerge, dig, roar, sniff, sonic boom) drive it unchanged. The vanilla texture and its
four emissive layers are referenced by resource location, not copied. We add a rig of our own parts with our own
64x64 texture: the Echo Heart, bone carapace plates that shatter at half health, and ribs that open.

**Silhouette:** vanilla's hunched, armless-faced sculk giant, wearing bone-white plates on its shoulders and back;
at half health the plates fall and the ribcage swings open on a glowing heart.
**Size:** renderer scale 1.25 (uniform, so every part keeps the same texel density): 3.6 blocks tall, 2.7 blocks
across the arms. **Hitbox:** 1.6 wide x 3.6 tall (covers the body and the inner arms; the swing reach is the attack's
own arc, below). Single entity, not multipart: one hierarchy moves right and vanilla's animations need one tree.

Part tree (pixels at scale 1; pivots relative to the parent; vanilla's numbers for vanilla parts):

| Part | Parent | Box (origin; size) | Pivot | Ours? |
| --- | --- | --- | --- | --- |
| `bone` | root | none | (0, 24, 0) | vanilla |
| `body` | bone | (-9, -13, -4); 18 x 21 x 11 | (0, -21, 0) | vanilla |
| `right_ribcage` / `left_ribcage` | body | 9 x 21 x 0 planes | (-7, -2, -4) / (7, -2, -4) | vanilla; we swing them open |
| `head` | body | (-8, -16, -5); 16 x 16 x 10 | (0, -13, 0) | vanilla |
| `right_tendril` / `left_tendril` | head | 16 x 16 x 0 planes | (-8, -12, 0) / (8, -12, 0) | vanilla |
| `right_arm` / `left_arm` | body | (-4, 0, -4); 8 x 28 x 8 | (-13, -13, 1) / (13, -13, 1) | vanilla |
| `right_leg` / `left_leg` | bone | 6 x 13 x 6 | (-5.9, -13, 0) / (5.9, -13, 0) | vanilla |
| `echo_heart` | body | (-3, -3, -2); 6 x 6 x 4 | (0, -4, -1) | ours, glow |
| `heart_core` | echo_heart | (-1, -1, -2.5); 2 x 2 x 1 | (0, 0, 0) | ours, glow (Resonance blue-white) |
| `heart_roots` | echo_heart | (-6, -0.5, -0.5); 12 x 1 x 1, and (-0.5, -6, -0.5); 1 x 12 x 1 | (0, 0, 0) | ours, glow |
| `carapace_right` / `carapace_left` | right_arm / left_arm | (-5, -3, -5); 10 x 5 x 10 | (0, 0, 0) | ours |
| `carapace_back` | body | (-8, -12, 7); 16 x 14 x 2 | (0, 0, 0) | ours |
| `carapace_crown` | head | (-6, -18, -3); 12 x 2 x 6 | (0, 0, 0) | ours |

**Textures.** Vanilla `minecraft:textures/entity/warden/warden.png` (128 x 128) for vanilla parts; ours
`exile_frontier:textures/entity/warden_rig.png` (64 x 64) for the rig, with `warden_rig_glow.png` for the heart.
Palette (Act 6: sculk teal, echo crystal, bone white): carapace bone #E8E0CC shading to #B8AE96 with #6F6A5E cracks;
heart deep teal #0A4C55, mid #1F9AA3, glow #52E5E7, core Resonance blue-white #D8ECFF; roots #29DFEB on the glow
layer only. Plates show a hairline crack per hit band (three texture states swapped at 75%, 60%, 50%).

```
        ____crown____
       |  head  /\  |~~ tendril (plane)
  plate|________|___|plate
  [===]|  ribs ()  |[===]     () echo heart behind the ribs, lit through the gap
   |  ||  body     ||  |
   |  ||___________||  |      arms hang to the knee
   |  |  |leg| |leg|   |
        ~~~~~~~~~~~~          side view: hunched forward 10 degrees, head low
```

## Animations

Server-driven: entity events (vanilla 4 for melee, ours from 70) and synced data `PHASE`, `HEARD` (entity id of the
target, -1 for a decoy), `HEART_RATE` (ticks per beat), `RIBS_OPEN` (bool).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| Idle, walk | always; limb swing | loop | vanilla's tendril sway and walk; tendrils flare (glow up) on the side `HEARD` lies |
| Heartbeat | `HEART_RATE` | loop | `echo_heart` scales 1.0 to 1.15 per beat; vanilla heart layer pulses with it |
| Emerge | event 70 | 134 (40 when digging in) | vanilla `WARDEN_EMERGE` |
| Swing | event 4 | 14 tell + 6 | both arms rise behind the head (x -150 degrees), slam forward |
| Lance charge | event 71 | 34 + 16 recover | vanilla `WARDEN_SONIC_BOOM`; ribs part 20 degrees, heart flares at tick 20 (the lock) |
| Listen | event 72 | 30 tell + 40 hold | kneels, both palms flat on the floor, head tilted, tendrils spread flat |
| Roar | event 73 | 84 | vanilla `WARDEN_ROAR` |
| Sniff | event 74 | 40 (short) or 83 | vanilla `WARDEN_SNIFF` |
| Dig | event 75 | 100 | vanilla `WARDEN_DIG` |
| Heart opens | event 76 | 60 | ribs swing out 70 degrees on y; carapace parts hidden as plate particles burst; chest arches back |
| Leap | event 77 | 20 tell + flight | crouches, arms back, heart flashes white; arms forward in flight |
| Sound step (Dissonant) | event 78 | 24 | sinks to the waist, gone; rises at the mark |
| Death | death | 100 | kneels, heart dims over 3 beats, sinks to the shoulders, sculk burst |

## Attacks

Damage is a share of an on-band player's health (level 50, Act 6 armour). It walks at 0.25 in phase 1 (slower than a
sprint, faster than a sneak: you can outrun it only by being loud).

### How it hears (the rule every attack uses)

- Each player has **noise**, 0 to 100. Sprinting +8 a second, walking +3, a jump or a landing +6, a melee hit on the
  Warden +12, a bow or crossbow shot +5, an arrow that hits it +8 more, a spell cast +10, placing or breaking a block
  +40 (+12 for breaking a placed one). Sneaking or standing still: -20 a second. Walking on fight sculk (phase 2):
  x1.5.
- **What it hears:** noise times falloff (1.0 within 8 blocks, falling to 0.5 at 24). It targets the loudest heard
  source above 20. A new source must beat the current target by 15 to take it (so the target is sticky, not twitchy).
- **Decoys.** A projectile's landing spot is a source of 25 for 40 ticks. **Ring the bell:** an empty-hand use on the
  Sculk Tuning Bell is a source of 80 at the bell for 60 ticks; then the bell's tongue goes dark for 200 ticks
  (120 solo) before it can ring again.
- **Being hit clears you.** Taking a hit of 20% or more sets your noise to 0 and you cannot be targeted for 40 ticks
  ("ringing in its ears"). This is the stun-lock rule and it passes the aggro on.
- **What players see.** Every player's noise shows as teal ripples round their feet (bigger when louder, seen by all).
  The heard target's ripples turn bone-white, the Warden's head and tendrils point at them, and they alone hear its
  heartbeat close to their ear. No HUD.
- **Darkness.** It never casts vanilla's Darkness effect (it would hide the tells). The arena's soul lanterns dim
  instead, and every tell is emissive, so the fight reads in any light. Exile Core's Muffling hazard (Act 6 idea) is
  suspended inside an active arena.

### Phase 1: The Listening (100% to 50%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Swing | arms rise behind the head; `warden.attack_wind` chuff; 14 ticks | 100-degree arc, 3.5 blocks, at the heard target only | step back or sideways out of 3.5 blocks; a shield blocks half | 35% |
| Sonic Lance | lance charge; `warden.sonic_charge` (vanilla); 34 ticks. At tick 20 the aim locks and a teal line burns along the floor from its chest through the locked spot to 24 blocks | 1.5-block-wide beam, through blocks, armour-piercing; only at a heard target 6+ blocks away; cooldown 120 ticks | after the lock (14 ticks left) step 1 block off the line; a shield blocks half | 40% |
| The Listen | kneels, palms on the floor; `exile_frontier:warden.listen_drone` rising for 30 ticks, then 40 ticks of silence but its heartbeat | for those 40 ticks anyone who moves without sneaking, jumps, attacks or casts is heard at 60; 15 ticks later a sculk spike rises under where they were (1 x 1 x 3, crackle and teal glow 15 ticks first). If nobody is heard, it roars in frustration and takes +50% damage for 60 ticks | freeze or sneak through it; if heard, step off the glowing spot | 25% (legs, Exile Core limbs) |
| Listener buds | at 75% a roar (event 73, invulnerable); two sculk buds sprout at radius 10 with a squelch | each bud doubles the noise of anyone within 5 blocks and ignores falloff for them | kill them (one hit each, killing is +12 noise), or fight away from them | none |

Every 600 ticks it does the Listen; otherwise it hunts the heard target with Swing at range 3.5 and Lance at 6+. A bud
regrows 800 ticks after one dies (cap 2 in phase 1).

### Transition: The Stalk (at 50%)

The set piece (below): roar, the lanterns go out, sculk floods the plaza, it stalks the group in silence, then its
heart opens. About 344 ticks, during which it takes no damage.

### Phase 2: The Heart (50% to 0%)

The carapace is gone (armour 10 to 4), it walks at 0.3, the heart beats every 20 ticks, and fight sculk covers the
floor out to radius 14 (loud, x1.5). The outer ring (14 to 22) stays deepslate.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Rending Leap | crouch, heart flashes white, `exile_frontier:warden.leap_chuff`; 20 ticks; a white ring marks the landing (the target's spot at tick 5) | leaps up to 8 blocks to the heard target; landing shock radius 3 on the ground | leave the ring, or jump as it lands (the shock hits only the grounded) | 30% in the ring, 15% shock |
| Triple Lance | as Sonic Lance; three lines 25 degrees apart lock at tick 20 | three beams at once | stand between lines (2.6 blocks apart at 6 blocks out); a volley that fires always leaves one 2 x 2 clear patch within 3 blocks of the target; if the target's own Sound Marks cover every patch, the Warden holds the charge unlocked until one exists | 40% per beam (one beam per player per volley) |
| Sound Marks | every noise event of 8 or more leaves a teal ring 1.5 blocks wide on the floor where it happened, at once; it brightens over its last 20 ticks and clicks rising at 10 left | each mark bursts 60 ticks after it was made (at most one mark per player per 20 ticks) | do not stand in your own trail; moving quietly leaves none | 15% |
| Deep Listen | as the Listen, and the floor sculk glows only where someone is heard | as the Listen; the spike also bursts any Sound Marks within 2 blocks of it | freeze; do not freeze inside a live mark | 25% |
| The open heart | always on | melee and projectiles hitting its front between 1.6 and 2.8 blocks up (the heart's height, drawn) do x1.5 | attack the chest from the front, which is where its swing goes | none |

Listener buds cap at 4 in phase 2 and regrow every 600 ticks.

**Death.** At 0 it kneels and its heart dims over three beats (100 ticks). The sculk recedes over 600 ticks, the
lanterns relight one by one, and fight-placed shriekers sink back into the floor.

## The memorable moment

**The Stalk.** At 50% it roars (84 ticks, invulnerable). As it roars, the plaza's soul lanterns blow out four a second
and the plate carapace cracks off in bone-white shards. Sculk floods out from its feet at 1 block every 6 ticks to
radius 14. Then silence, and one sound: its heartbeat, one beat a second, loud.

For 200 ticks it stalks. It walks to each player's spot from the moment the roar ended, nearest first, at 0.2, and at
each spot it stoops and sniffs for 30 ticks with its head at chest height. It is blind, so it goes to where you were,
not where you are. Within 6 blocks of it, anything but standing still is heard; beyond 6, sneaking is silent. Stand
still and let a 3.6-block monster sniff past your face, or sneak away before it arrives.

- **Nobody heard:** it walks back to the frame, the ribs swing open (event 76) and the heart is exposed: x2 damage for
  100 ticks. The group's reward for nerve.
- **Somebody heard:** it swings at them (35%) and the stalk ends; the ribs open with no bonus window.
- **Ring the bell:** it turns and goes to the bell, sniffs it for 30 ticks, and the stalk ends safe, but without the
  bonus window. The cautious way out, chosen by the group.

The stalk plays the same in every mode (Hollow's counter waits until it ends), so the scene's rule never changes.
Built from the fight's own parts: noise, the sniff animation, the fight-block tracker (lanterns, sculk), and an
`ArenaScene` step list (see Build plan).

## Difficulty and fairness

- **A first attempt.** Four players who fight it like a melee boss all hit at once: all four are loud, it swings and
  lances whoever is loudest, and nobody can tell why it switched. They learn the ripples. Then the Stalk: someone
  sprints in the dark, takes a swing, and the group loses the 100-tick window. Phase 2 kills most first groups:
  players sprint to dodge a Leap and lay a trail of Sound Marks, then a Triple Lance pins them between the marks.
- **Mastery.** A group names a caller (the loud one): they sprint circles in the outer ring, ring the bell when the
  hitters' ripples go white, and draw Lances along the edge. The hitters attack in bursts of three hits and sneak off.
  Every Listen ends in a frustrated roar (+50% for 60 ticks), the Stalk ends in the open heart, and phase 2 is a quiet
  dance at the chest with a caller pulling Leaps away. A skilled group takes Lances only on purpose and finishes near 3
  minutes; a learning group takes 5.
- **Why each death is yours.** It only attacks the target it heard, and the target is shown to everyone (white
  ripples, head, tendrils, the heartbeat in your ear). Every attack has a tell of 14 ticks or more and a drawn floor
  shape (line, ring, mark) where its damage will be. Its lance passes through walls, but the line is drawn through the
  walls too. Sound Marks are your own noise, placed where you made it.
- **Rules that hold.** No hit above 40%. After a hit of 20% or more you are untargetable for 40 ticks and your marks
  cannot hurt you in that time, so no chain from full health kills. It never starts a Lance at a player whose Swing or
  Leap is in flight. No Darkness effect. Same tell, same attack, every time.
- **The hardest combination** (phase 2, two buds up): a Deep Listen ends, a Triple Lance locks on the loudest player who
  is standing among their own live Sound Marks, with a bud doubling their noise. **The way out:** the lance plan
  guarantees a 2 x 2 patch within 3 blocks that is free of lines and live marks (it rotates the fan by 12 degrees until
  one exists; where the marks alone cover every patch, about 1 shot in 125 of the test's, it holds the volley and looks
  again every 4 ticks, for 60 ticks at most, then lets the charge go: Ian, 2026-12-14), and the 14 ticks after the lock are enough to walk 2 blocks into it (walking is 4.3 blocks a second and leaves no
  mark; a sprint leaves one, which bursts 60 ticks later, long after the lance).
- **Hidden help** (never seen): the stickiness of 15, the guaranteed safe patch, and Listen timing that never starts
  within 40 ticks of a Lance.

**Group size** (tuned for four):

- **Four:** health 2200 solo base at level 52 times Exile Core's curve, x3.25 for four.
- **One:** health x1 (the base). No one to pass the noise to, so decoys carry it: the bell recharges in 120 ticks, projectile
  decoys are 40, and the Listen's frustrated window is 100 ticks. Buds cap at 1 and 2.
- **Eight:** health x6.25. Buds cap at 3 and 6. In phase 2 a second Triple Lance locks 30 ticks after the first on the
  second-loudest player, and only players over 30 noise leave Sound Marks, so the floor stays readable.

## Adds

**Listener buds** (`exile_frontier:listener_bud`): a stationary sculk bud that amplifies the noise of anyone within 5
blocks (x2, no falloff). Health: one on-band hit. Cap 2 in phase 1, 4 in phase 2 (3 and 6 for eight players). It
pulses teal with every heartbeat so it reads in the dark. Model: `bulb` 6 x 5 x 6 at (0, 24, 0), `cap` 8 x 2 x 8 on
top, two tendril planes 8 x 10 x 0 crossed at 90 degrees; 0.75 blocks tall; texture 32 x 32 (sculk teal, glow on the
cap's rim).

## Resonance modes

- **Dissonant, phase 3 at 25%: The Otherside Answers.** It roars (84 ticks), the reinforced frame behind it lights
  with the Otherside's gloom (a portal shimmer that does not take you anywhere), and the four shriekers wake.
  - *Sound Step:* it sinks into the loudest live Sound Mark (event 78, the mark flares white and hums for 24 ticks) and
    rises there with a radius-3 shock (25%). Counterplay: leave a flaring mark; keep your trail short.
  - *Choir:* every 100 ticks one shrieker, in turn round the compass, lances the loudest player within 10 blocks of
    it (same 34-tick tell, line drawn from the shrieker; 30%). Counterplay: do not be loud near the lit shrieker.
  - *Short fuses:* Sound Marks burst after 40 ticks instead of 60.
  - Leap, Triple Lance and Deep Listen continue.
  - **Dissonant-only drop:** the **Hushed** Tinkers modifier (armour or tool): your footsteps, hits and block changes
    raise no vibrations. Sculk sensors, shriekers and anything that hunts by sound do not hear you. One per kill.
- **Hollow counter: go silent too long and it sniffs you out.** A player within 10 blocks whose noise stays under 10
  for 100 ticks gets sniffed: it turns its head to them and plays the sniff (40 ticks, sound at their position), then
  hears them at 60. Counterplay: the quiet players rotate; move every 5 seconds or be the caller for a while.

## Drops

- **Echo Heart** (Deeper and Darker's Heart of the Deep, renamed in the style pass): the rung 6 core. It opens echo
  resonators (Apotheosis enchanting tiers, Ars tier) and lights the Otherside portal. First kill: one per player
  present; repeat kills: one.
- **Warden carapace** (Exile Tinkers material, #347; built #3455): armour and binding. Trait **Listening**: sneak
  still for 20 ticks and every mob within 16 blocks that is hunting you glows through walls for 60 ticks. Its one
  role is knowing what has heard you (sculk bone's Echolocation already shows what moves). 8-12 per kill.
- **Trophy part:** the Sculk Tine, a focus crystal (the trophy ladder's, #2984), guaranteed on the first kill, for a
  fighter trained in summoning. **Second trophy: the Tendril Guard** (Ian, 2026-12-13, #3485), a large plate of its
  own material (`exile_tinkers:tendril_guard`, trait Afterring) for a fighter trained in melee; same odds.
- **Gems:** one epic Apotheosis gem (level 52), with a 10% mythic chance.
- **Coins:** 10-16 diamond beads, named in its own table (Ian, 2026-12-13: "beads are correct"; there are no gold
  or platinum coin sizes, #3485).
- **Also:** 4-8 echo shards and 1 sculk catalyst (vanilla's). The `boss/warden` world flag and the
  `exile/warden_slain` advancement (the Twilight Forest's Act 6 cross-lock reads it).
- **Moved, not added:** Deeper and Darker's `warden_heart_from_warden` loot modifier is conditioned to our entity
  type, and vanilla's `minecraft:entities/warden` loot loses the heart, so the shrieker Warden is not a back door.

## Sound

Vanilla, reused: `entity.warden.heartbeat` (the fight's clock), `sonic_charge`, `sonic_boom`, `roar`, `sniff`,
`dig`, `emerge`, `tendril_clicks` (hearing), `listening_angry` (to the heard target only), `attack_impact`, `death`.

Ours (`exile_frontier:`):
- `warden.listen_drone`: a low organ drone rising a fifth over 30 ticks, cut dead.
- `warden.attack_wind`: a wet chuff and creak of plates.
- `warden.lance_lock`: a glassy tick as the line burns in.
- `warden.leap_chuff`: a deep exhale and floor scrape.
- `warden.heart_crack`: bone plates splitting, then a tinkle of shards.
- `warden.sound_mark` / `warden.sound_burst`: a reversed tendril click; a short sonic pop.
- `sculk_bell.toll`: the Tuning Bell, a bronze toll with a sculk shriek under it.
- `listener_bud.pulse`: a soft wet tick on the heartbeat.
- `warden.choir`: four shriekers in a chord (Dissonant).

## Build plan

**Classes** (Exile Frontier, `boss/warden/`; each file under 600 lines):
- `WardenBossEntity` (`exile_frontier:warden`, extends `Monster`, not vanilla `Warden`: vanilla's brain, anger and
  Darkness would fight ours). Phases, synced data, lifecycle, drops, flag. Attributes: base health 2200 (before Exile
  Core's level scaling and the group formula), armour 10 then 4, toughness 4, knockback resistance 1, speed 0.25 then
  0.3.
- `WardenMoves`: the attack scheduler and each attack's state (tell, lock, fire), with typed records per attack.
- `ListenerBudEntity`, `SculkTuningBellBlock` (+ block entity for the cooldown), `SoundMark` (a record in a list, not
  an entity).
- Client: `HushedWardenModel` (vanilla part names and sizes plus the rig), `WardenBossRenderer` (two passes: vanilla
  texture with rig hidden, rig texture with vanilla parts hidden; vanilla's emissive textures as glow layers),
  `WardenBossAnimations` (swing, listen, heart opens, leap, sound step, death; built with `Keys`), `ListenerBudModel`.
- Data: the bell recipe, loot tables, the Deeper and Darker modifier override, the vanilla warden loot override,
  `exile/warden_slain`, lang (Echo Heart rename), `#c:bosses` tag (Adrenaline), bestiary page
  `data/exile_frontier/exile/bestiary/warden.json` (stages: name, "hears, not sees", the bell, drops, the open heart,
  the carpet line).

**Shared boss primitives** this fight wants (the built bosses each repeat these):
- `BossArena`: centre, leash radius, walk-home-and-heal, players in reach, reset on empty, Hollow seal, and placed-block
  decay.
- `Telegraph`: a scheduled tell with a lock tick and a fire tick and a drawn floor shape (line, ring, disc, mark),
  synced so every client draws the same shape at the same tick.
- `BossPhases`: synced phase, health thresholds, Dissonant's extra phase, invulnerable transitions.
- `FightBlocks`: temporary block changes (sculk flood, lanterns out, placed shriekers, the veil) tracked and restored
  after the fight or on reset, saved across reloads (the Slag Regent's fire map, generalised).
- `NoiseField` (new, in `boss/sense/`): per-player noise with sources, decay, falloff, decoys, stickiness and the
  hit-clears rule. Reusable by any sound-hunting mob (the Otherside's, the Delver's city) and by the Hushed modifier.
- `ArenaScene`: a scripted step list (roar, lanterns, flood, stalk, reveal) for set pieces.
- `BossBarHost`: boss bar add/remove and the mode in the bar (#183).

**GameTests** (`WardenGameTest`):
1. The loudest source is targeted; a challenger must beat it by 15.
2. A hit of 20% or more zeroes noise and makes the player untargetable for 40 ticks.
3. A player who steps 2 blocks off a locked Lance line at lock + 1 takes no damage; one who stays takes 40%.
4. A sneaking or still player takes nothing in a Listen; a jumper gets a spike at their spot 15 ticks later; an empty
   Listen opens the +50% window.
5. A Sound Mark bursts at its spot after 60 ticks and spares a player in the 40-tick grace.
6. A Triple Lance that fires always leaves a clear 2 x 2 within 3 blocks; it is held only when the player's own marks
   leave none, never with no marks, and rarely (random positions, 500 runs).
7. The Stalk: all still gives the x2 window; a mover gets the swing; ringing the bell ends it without the window.
8. Leash: dragged past 24 it walks home and heals; empty arena for 200 ticks resets it.
9. Placed blocks become sculk vein after 200 ticks; sculk, lanterns and shriekers are restored after death.
10. Phase 3 only in Dissonant; the Hollow sniff after 100 quiet ticks; drops and the flag on death.

**Vanilla's own Warden** stays as the Hushed City's hazard (shriekers still call it, it still digs away after 60
seconds), with no heart in its loot; see Open questions.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Shrieker Warden: a vanilla hazard with no drops.
- Size: scale 1.25, 3.6 blocks.
- Darkness: none; dimming lanterns carry the dread.

The questions as the planning pass left them:

1. **The shrieker Warden.** (a) Keep vanilla's shrieker-summoned Warden as a drop-less hazard ("it comes up to look;
   the bell makes it stay"), which is the plan's choice; (b) shriekers call only Listener buds, so the Warden exists
   only as the boss; (c) shriekers call the boss itself, un-leashed (unfair for a group that is not ready; not
   recommended).
2. **Size.** (a) Scale 1.25, 3.6 blocks tall (the plan: it reads as a boss, and the plaza is open); (b) vanilla's
   2.9 blocks, exactly the mob players know.
3. **Darkness.** (a) No Darkness effect; the lanterns dim and the tells glow (the plan: honest tells); (b) keep
   vanilla's Darkness pulses in phase 2 only, for the Warden's feel, with every tell made brighter to cut through it.
