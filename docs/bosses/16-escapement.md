# The Escapement

**Rung / act / level band:** a Reach boss, between rungs 9 and 10 (Act 10, the Gearward), monster level 90 in the
85-95 band. **Fight:** 5-8 minutes (target 6.5 for four on-band players), 3 phases. **Status:** new.
**Signature verb:** walk the stopped moment. When it locks time, everything but you freezes: its blows hang half-swung
and its teeth hang in the air with their paths drawn. You move among them to where none will land when the clock
starts again.

## Who it is

The star that carried motion fell hardest of the four, through the world and out the other side, and it did not
want to fall again. So it built itself a clock and became the part that decides when the clock may move: the
escapement, which lets the going train advance one tooth at a time. Every gear in the Gearward turns because it
allows the turn. It holds the Key of Motion in its mainspring. It does not hate you. You are a fault in the
timekeeping, and it is correcting you.

## Summon and arena

**Where.** The Great Dial is the open crown of the Stillwork's keeper's hall (no citadel shield or mid-boss; cut
under the lean Reach redraft, #2286 / #3303). The dial is a flat round clock face of clockwork plate, radius 24 blocks,
floating in open sky. Twelve numerals are inlaid at the rim and a raised arbor hub sits at the center (radius 3, 1
block high). A dome of brass ribs rises 30 blocks overhead. Its ribs are 8 blocks apart, so wings and gliders still
work inside.

**The rings.** The dial floor is three concentric rings: inner (radius 3-10), middle (10-17) and outer (17-24). Each
is built as a Create mechanical bearing contraption, held by a clutch the boss controls, so players riding a ring
are carried by Create itself. The rings stay still in phase 1.

**The catch ring.** A ring of sprung brass netting hangs 14 blocks under the dial's edge (radius 16-28). It takes no
fall damage. Gear-lifts at 12, 4 and 8 o'clock carry you back up to the dial in 160 ticks. Falling off costs about
10 seconds, never your life.

**Summon.** The Winding Key is made at a Create mechanical crafter from 4 spring steel (Tensium) and 2 precision
mechanisms. Put it in the keyhole at the arbor and hold use for 100 ticks to wind the clock. You hear a ratchet click
every 20 ticks and the inlaid hands sweep from 12 back to 12. On the last click the arbor opens and the Escapement
climbs out of the shaft in 80 ticks. It is untargetable while it climbs and its first
attack waits 40 ticks after it stands.

**Arena rule.**
- **Leash.** The Escapement never steps beyond radius 22. A player counts as in the fight within radius 40 of the
  arbor and up to 30 blocks above the dial. If no player is in the fight for 200 ticks, it walks back to the arbor,
  stops time once for show, and heals 1% of max health per second until someone returns (the built bosses' pattern).
- **Placed blocks.** "The stopped moment holds only the clock's own parts": when a lock starts, every block placed
  inside the arena since the summon breaks and drops as an item. Pillars and walls last one cycle at most.
- **Digging in.** Clockwork plate is unbreakable while the boss lives, and there is only sky under it.
- **Fliers.** Tooth Fans and Tooth Rain aim at a target's real position in 3D, so hovering high is a position like
  any other. Nothing punishes flying as such.
- **Hollow seal.** A brass grille closes the dome's ribs and the rim's edge (the catch ring stays inside the seal).

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Clockwork plate holds, and placed blocks
break at each lock (the rule above). **At rest** it ticks: clocks near it keep its time, and the dial's inlaid hands
sweep with its beat. **In the fight** falling sand and flowing water within 6 of it hang still with a glint of brass
light, the stopped moment leaking out of it.

## Model

**Silhouette:** a longcase clock that stands up and walks: a clock-hood head with a dial for a face, a trunk with a
window onto a swinging pendulum, long brass arms ending in the escapement's anchor, gear-train legs, and a 6-block
escape wheel on its back like a halo. About 9.9 blocks tall (158 px) and 6 blocks across the wheel, rendered at
scale 1, so one pixel is 1/16 block.

**Part tree** (sizes w×h×d in pixels; pivots in model space, y down from the root at the feet as vanilla does):

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `pelvis` (plinth) | root | 36×10×24 plinth; 40×2×28 skirting | (0, −60, 0) hip |
| `left_leg` / `right_leg` thigh | pelvis | 12×30×12 gear-train column; 14×4×14 gear collar at knee | (±10, 0, 0) |
| `*_shin` | thigh | 12×26×12; 6×6×2 exposed wheel on the outside face | (0, 30, 0) knee |
| `*_foot` | shin | 20×4×24 bun foot | (0, 26, 0) |
| `trunk` | pelvis | back 32×44×2; sides 3×44×18 ×2; front stiles 5×44×2 ×2; rails 22×7×2 top and bottom | (0, −10, 0) waist |
| `pendulum` | trunk | rod 2×30×2; bob 10×10×3 (glow) | (0, −42, 0) top of the window |
| `hood` (head) | trunk | 36×34×22 hood; 26×26×1 dial face; pediment 38×4×24; finials 4×6×4 ×2 | (0, −44, 0) |
| `face_hour` / `face_minute` | hood | 2×8×1 and 2×11×1 blued-steel hands | dial center |
| `left_arm` / `right_arm` upper | trunk | 12×36×12 brass tube; 16×8×16 shoulder boss | (±19, −40, 0) |
| `*_forearm` | upper arm | 10×34×10 | (0, 36, 0) elbow |
| `*_anchor` | forearm | 12×12×12 arbor boss; 36×6×6 crossbar; pallets 6×14×6 ×2 angled 20° in, ruby tips 6×4×6 | (0, 34, 0) wrist |
| `escape_wheel` | trunk | hub 12×12×6; spokes 4×80×4 at 0°, 45°, 90°, 135°; rim 8 segments 34×6×4 at 45° steps | (0, −30, 10) upper back |
| `tooth_0` … `tooth_11` | escape_wheel | 6×10×4 each at 30° steps, radius 42 | on the rim |

Arms hang to 28 px above the ground (36 + 34 + 14 = 84 px from the shoulder at 112 px), which gives the gorilla
stance a reach of 5.25 blocks. A tooth hides when the synced `TEETH` mask clears its bit (the Tolling Ring's
`bellShown` pattern), so the group can count the ammunition on its back.

**Texture:** 256×256 Box UV, plus a 256×256 glow sheet. **Palette (the Gearward's brass clockwork):** polished brass
#C9A54A, aged brass #8E6B2E, bronze shadow #4A3518, enamel dial #EDE6D3 with black numerals #1E1A14, blued-steel
hands #2E3F66, ruby pallets #9B1B2A. **Glow layer:** the pendulum bob, the dial face's numerals and the twelve tooth
tips, all in Resonance blue-white #CFE3FF. The bob brightens as damage is banked during a lock.

**Multipart, and why.** It is 10 tall and its arms swing 5 blocks out, so one AABB would either miss half the model
or block shots that pass between its legs. The Escapement uses NeoForge `PartEntity` hitboxes, as the Ender Dragon
does: `body` (2.5×7.2×2.5), `hood` (2.4×2.2×1.6), each arm's `forearm_anchor` (1.2×2.2×1.2, moved every tick), and
`wheel` (5×5×0.6, hittable from behind). The server places each part from the same pose track the client
animates, so hitboxes match what is drawn (see Build plan).

**The dial hands** (phase 3) are separate entities. The minute hand is 16 blocks long, 3 tall and 0.5 thick: 8
segments of 32×48×8 px sharing one texture region, with a pierced spade at radius 11-13, a 32×32 px hole at floor
level under a 32×16 px bar. The hour hand is 10.5 blocks long with its spade at radius 6-8. Each has a 128×64 sheet.

```
        ___[]___[]___
       |  _______    |      <- hood, dial face (lock countdown on its hands)
   ()  | |  12   |   |  ()  <- escape wheel rim behind (6 blocks)
    \  |_|_______|___|  /
     \ |  |  |   |  |  /    <- arms from shoulder bosses
      \|  |  ( ) |  |/      <- trunk window, pendulum bob (glow)
       |__|__|___|__|
       [____plinth___]
        ||        ||        <- gear-train legs
       _||_      _||_
```

## Animations

Entity events from 70 on (`Keys.java` builders); state lives in synced data: `PHASE`, `LOCK` (0 running, 1 frozen
lock, 2 walking lock), `LOCK_END` (game tick), `TEETH` (12-bit mask), `MOUNTED`, `BANKED` (0-100).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 40 loop | Pendulum ±12°; escape wheel steps 30° on every `tick` sound (every 20 ticks); anchors rock 4° with it |
| walk | limb swing | — | Legs stride, trunk sways 3°, the wheel keeps stepping |
| pallet_strike | event 70 | 24 + 8 + 12 | Right arm lifts the anchor over the hood, trunk leans back; slams forward and down; anchor stays in the floor 12 |
| tooth_fan | event 71 | 30 + 6 | Wheel spins backward 90° with a whir, trunk twists 30°, left arm sweeps across and the teeth leave |
| winding_step | event 72 | 30 + 10 + 10 | It crouches 6 px and the shins coil; lunges forward; straightens |
| lock_windup | event 73 | 40 | Both arms rise to vertical, anchors cross behind the hood into the wheel; face hands spin to 12 |
| lock_clunk | event 74 | 4 | Anchors snap shut on the wheel; pendulum stops dead at its current angle |
| lock_release | event 75 | 6 | Anchors open, arms drop, pendulum resumes |
| set_strike | event 76 | 15 | One arm swings a full strike in silence; leaves the afterimage entity at the low point |
| mount_arbor | event 77 | 80 | Walks to the hub, climbs onto the arbor, the plinth locks down, legs fold under |
| tooth_rain | event 78 | 20 | Wheel tilts flat, spins once and throws teeth straight up |
| striking_hour | event 79 | 60 | Arms spread wide, hood tolls forward 12 times (5 ticks each) |
| split_second | event 80 | 40 | (Dissonant) the wheel detaches 8 px and turns the opposite way |
| death | vanilla 3 + 100 | 100 | The wheel spins backward freely and slows; the pendulum stops; trunk sags; the hood tips forward |

**Frozen lock (LOCK = 1).** The renderer holds `ageInTicks` at the lock's start tick, so the boss freezes mid-pose
exactly where it was. In a walking lock (LOCK = 2) it animates normally and everything else holds still.

## Attacks

Damage is a share of an on-band player's health. All boss damage shares one **hit grace**: after any boss hit a
player is immune to boss damage for 10 ticks (20 after a knockdown). One release can hurt a player once at its
instant. **Frozen tells keep their time:** an attack still in its tell when a lock starts freezes with its tell, and
after release it resumes with the ticks it had left, never fewer than 10.

### The Lock (every phase)

**Tell:** for 40 ticks the `tick` speeds from every 20 ticks to every 5, both arms rise (lock_windup), and the face's
hands spin to 12. Then a heavy `lock` clunk, and the arena's sound drops to the `stopped` hum. **Length** is shown on
the face: its minute hand sweeps once in the lock's length, and three rising `tock`s sound at 20, 10 and 0 ticks
left. Release comes on the third.
**While locked:** every entity in the arena except players stops (NeoForge's cancellable entity tick, stored
motion restored on release). That covers its teeth, afterimages, Winders, dropped items, your own arrows and thrown
blades. The rings' clutches open. Players are never stopped, and potion and limb timers keep running. Frozen hazards
draw their next 20 ticks of travel as amber trace particles, so every hanging threat shows where it will go.
**Banking:** hits you land on the Escapement during a lock are held in its mainspring (the bob glows brighter) and
land together at release ×1.25. The cap is 2% of max health per lock, 4% in the Striking Hour.

### Phase 1: the Going Train (100% to 65%, about 2 minutes)

The dial is still. It walks at 0.18 blocks per tick. Locks come every 400 ticks and last 80, and in this phase **it
freezes with everything else**, which teaches that things in flight hang and that a lock is a window.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Pallet Strike | Anchor raised over the hood, trunk leans back, `pallet_raise` ratchet; 24 | Slams a 3-wide, 8-long strip starting 1 block in front of it | Step sideways out of the strip; the anchor stays down 12 ticks, a free hit on its forearm | 30% |
| Tooth Fan | Wheel whirs backward, 5 tooth tips flash, `tooth_whir`; 30 | Five teeth roll out in a 60° fan at 0.6 blocks per tick, aimed at one player in 3D | Stand in a gap (2.6 blocks wide at 10 blocks out) or move across the fan. You can see the remaining teeth on its back: under 5, no fan | 15% each |
| Winding Step | Crouch, shins coil, `winding` clicks, a brass line 3 wide and 10 long on the floor; 30 | Lunges 10 blocks along the line at 1 block per tick | Leave the line; it ends facing away for 10 ticks | 25%, knockdown 4 blocks |
| The Lock (frozen) | As above; 40 | 80 ticks of stopped time with the boss frozen too | Reposition out of hanging fan lines, and bank damage | none |

**Transition at 65%: the Stopped Moment** (see "The memorable moment"). The rings start turning.

### Phase 2: Striking (65% to 30%, about 2.5 minutes)

The inner ring turns clockwise (edge speed 1.5 blocks per second) and the middle ring counter-clockwise (2 blocks per
second). The outer ring and the hub stay still, so the rim is the slow lane. Locks come every 360 ticks and last 100,
and now **it walks in them**.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Pallet Strike | As phase 1; 24 | As phase 1; you may be carried into or out of the strip | Read the ring you stand on: its carry is steady and shown by the floor's moving numerals | 30% |
| Tooth Fan | As phase 1; 30 | As phase 1. A fan thrown in a lock hangs at its start with its five lines drawn | Pre-position out of the drawn lines before release | 15% each |
| Winding Step | As phase 1; 30 | As phase 1, and it may lunge across a ring seam | As phase 1 | 25%, knockdown |
| The Walking Lock + Set Strikes | Lock tell; 40. Each Set Strike: the silent arm swing (15) and a `set_chime`, then a translucent brass arm hangs over a 3×8 strip outlined in amber | Over 100 ticks it walks and lays players + 1 Set Strikes (5 for four), one every 15 ticks from tick 10, each aimed at a player's position then; all land at release | Leave each strip. The last is laid 30 ticks before release; a 1.5-block step takes 7. Or stand where it walked from: it never lays a strike behind itself | 30% (one per release, hit grace) |
| Winders | Adds, see Adds; they climb out of the ring seams with a `winder_skitter` | Run to the boss and wind it | Kill them; they freeze in locks | +1.5% heal each wind |

**Transition at 30%: the mainspring snaps.** A crack like a whip (`mainspring_snap`), the wheel jerks backward a
full turn, and the outer ring's twelve segments glow along their seams for 60 ticks. Then they fall one by one,
clockwise from 12, 5 ticks apart, each numeral flaring as it goes. Anyone on a segment lands on the catch ring and
rides a lift back. The other rings stop for good. The Escapement walks to the hub (mount_arbor, 80 ticks,
untargetable and harmless), and the two great hands rise out of the floor at 12. The arena is now radius 17.

### Phase 3: Overwound (30% to 0, about 2 minutes)

It is mounted on the arbor and does not walk. The hub ring (radius 1.25-3) is inside the hands' pivot, so melee
fights it there while ranged players work the dial. Locks come every 280 ticks and last 60.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Hands | Always visible, grinding `hand_sweep`; they stop in locks and show a 40-tick amber sweep arc | Minute hand (radius 3-17) turns once in 600 ticks, hour hand (3-13.5) once in 1200, both clockwise. Contact with a moving hand shoves you 3 blocks along its sweep | Stay ahead of it (the minute tip moves 3.6 blocks per second, slower than a walk), walk behind it, or step through its spade's 2×2 hole (minute at radius 11-13, hour at 6-8) | 20% |
| Pallet Strike | As phase 1; 24 | Strikes from the arbor into the hub ring and out to radius 8 | Step aside; hub melee is the anchor's job, the dial is the hands' | 30% |
| Tooth Rain (in each lock) | Lock tell, then each tooth thrown straight up hangs 8 blocks over an amber circle of radius 2, with a `set_chime` | players + 2 teeth (6 for four), laid every 5 ticks from tick 5; all fall at release in 8 ticks | Leave the circles. The last is laid 25 ticks before release, plus the 8-tick fall | 20% |
| The Striking Hour (once, at 15%) | 60 ticks: numerals light one by one, 12 deep `strike_hour` tolls; then a 240-tick lock | It lays twelve wedge outlines (30° each, radius 3-17), one every 15 ticks, skipping the wedge under the hour hand. At release the wedges strike in clock order from the one after the hour hand, 6 ticks apart | Stand in the unlit wedge, on the trailing side of the frozen hour hand (it sweeps on through the wedge in 5 seconds), or step into each wedge just after it lands: a struck wedge is safe | 40%, knock-up |

**Why the Striking Hour is fair.** The 240-tick lock is longer than the walk across the dial (34 blocks, about 160
ticks). The unlit wedge is always the one the frozen hour hand points into. Struck wedges show cracked plate for 40
ticks so you can see where it is safe to step.

### Phase transitions as scenes

Each transition is a lock (same tell, same clunk) that makes the boss and its adds untargetable for its length, so
nobody is hit during a scene. Health thresholds are met only at release: banked damage can carry it past one, and
the next phase then starts at release.

## The memorable moment

**The Stopped Moment (65%).** Phase 1 has taught five or six times that a lock freezes the boss: a free window to bank damage.
At 65% the same tell plays, the same clunk, the same hum. Then, in the silence, the face's minute hand starts its
sweep, the hood turns to look at the nearest player, and the Escapement steps down out of its frozen pose and walks.
Its first Set Strike is laid on the player who banked the most in the last lock, with the full 15-tick silent swing,
and the arm's afterimage hangs over them. At release the rings begin to turn for the first time with a long
`ring_turn` grind, and the dial becomes a moving floor. Built from the walking lock (LOCK = 2) and the ring clutches;
no special code beyond a one-time flag for the target choice.

**Second beat: the mainspring snaps (30%).** The outer ring falls away segment by segment and the hands rise. This is
the screen-filling moment of the rung: twelve brass segments dropping into cloud in sequence.

## Difficulty and fairness

**A first attempt.** The group learns phase 1 in about two minutes and starts treating locks as free damage. At the
Stopped Moment two or three players are banking at the boss's feet, and the first walking lock's Set Strikes and a
hanging Tooth Fan catch them at release (30% + 15%). Phase 2 deaths come from ignoring the ring carry: standing still
on the middle ring drifts you 10 blocks in 5 seconds, into a Pallet Strike strip. Groups that reach phase 3 usually
fall to the Striking Hour, by standing in a lit wedge and trying to outrun the cascade forward rather than stepping
behind it. A first wipe at 20-35% health is the expected outcome.

**Mastery.** A skilled group spends each phase 1 lock at the boss banking the 2% cap, and walks out of Set Strikes
early in walking locks so it can bank with whatever time is left. It uses the rim lane and the ring carry to stay
out of Pallet strips, kills Winders while they are frozen, and parks its melee on the hub ring in phase 3. Visibly less
damage taken, and about 5 minutes instead of 7.5.

**Why deaths read as yours.** The lock always has the same 40-tick tell and always shows its length on the boss's
face. Every hazard laid in a lock is visible and drawn with its path. You are never frozen, never slowed, and never
carried by anything but a ring you chose to stand on. Release hurts once (hit grace). No attack lands from off
screen: a laid hazard sounds a `set_chime` where it is placed.

**Guaranteed way out.** When it chooses where to lay a Set Strike or a tooth, the server checks that every player
still has a 2×2 cell free of every laid hazard, every drawn tooth path and the hands' next 40-tick arc, within half
the distance they can walk in the ticks left before release. If not, it moves that hazard 2 blocks aside. The player
never sees the check, only that there is always somewhere to go.

**The hardest combination.** In phase 3, a short lock comes while the minute hand is 2 blocks behind a hub player and a
Pallet Strike tell is frozen mid-raise. Release brings 6 falling teeth, the resumed Pallet Strike (at least 10 ticks
of its tell left) and the moving hand. **Way out:** during the 60-tick lock the hub player steps through the hour
hand's spade (radius 6-8), which the frozen arc shows is not moving toward them, and stands outside any amber
circle. Then they step back to the hub behind the minute hand once the Pallet Strike lands.

## Adds

**Winders** (a Gearward mob, reused): clockwork beetles with a winding key on the back. Model: body 10×6×12 px, key
2×8×6 on top, six legs 1×4×1, head 6×4×4; 64×32 sheet. In phase 2, two climb out of the ring seams after every
second lock. Each runs to the boss (0.25 blocks per tick), clings to a leg and turns its key: after 60 ticks the
Escapement heals 1.5% of max health, and again every 60 ticks while it clings. One on-band hit kills a Winder, and it
freezes in a lock like everything else. Cap: 2 alive for one player, 4 for four, 6 for eight. Winders in a boss fight
drop nothing. In phase 3 none come, because the ring seams fell with the outer ring.

## Resonance modes

**Dissonant: phase 4, the Split Second (at 12%).** Tell: split_second (40 ticks), and the hands swing to 12 and 6 and
stop there, as a brass curtain of light rises along that diameter. From then on, one half of the dial is locked and the
other runs, swapping every 120 ticks. Each swap gets the three `tock`s and the curtain flares. Hazards that cross into
the locked half hang there with their paths drawn until it runs again, and Tooth Rain and Pallet Strikes keep coming on
the running side. In one sentence: half the dial is stopped and half runs, swapping every six seconds, and what is
thrown across the line waits for its side to restart. Exile Core's Adrenaline burst dodge is on, as in every Dissonant
fight. **Dissonant-only drop: Lockspring**, a Tinkers armor modifier: once every 60 seconds, a hit that would take
more than 40% of your health is held for 40 ticks (a ticking dial over your head) and then lands at half.

**Hollow: greed in the stopped moment is answered.** Each lock it remembers who banked the most. At that lock's
release a Set Strike (in phase 3, a hanging tooth) is laid on that player with its normal tell, and a ticking dial
particle marks them for the next lock. In short: bank the most and a strike waits for you. The arena seals (grille),
and the catch ring's lifts still run inside the seal.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Key of Motion** | One, set into the Stellar Cannon; opens Create's top tier, Aeronautics and kinetic implants | None |
| **Pallet stone** (Tinkers head and bow-limb material). Trait **Stopwork**: shots loosed and blades thrown while crouching hang where they leave you, up to 3, and all fly at once when you stand. Its one role is to hold a volley and release it together | 6 | 3 |
| **Anchor head** (trophy part: a pick or hammer head shaped like its anchor, with pallet stone stats) | 1 | 10% |
| Apotheosis gems | One ancient gem, plus one random gem at item level 90 | One random gem |
| Exile Core coins | 12 diamond beads, split among those present | 6 diamond beads |
| Lockspring modifier | Dissonant and Hollow only, one | Dissonant and Hollow only, 25% |

Death sets the world flag `boss/escapement` and calls `Resonance.bossFell`. The bestiary page fills as usual.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.escapement.tick` | A deep wooden-brass tock every 20 ticks, its heartbeat; audible across the dial |
| `boss.escapement.lock_windup` | The tick accelerating to a rattle, with a rising ratchet |
| `boss.escapement.lock` | A heavy anchor clunk, then the ambient sound ducks |
| `boss.escapement.stopped` | A quiet held tone, like a wet finger on a glass rim, looping during a lock |
| `boss.escapement.tock` | Three rising tocks at 20, 10 and 0 ticks left in a lock |
| `boss.escapement.release` | A ratchet burst and an inrush of air |
| `boss.escapement.set_chime` | A small glassy chime where a Set Strike or hanging tooth is laid |
| `boss.escapement.pallet_raise` / `pallet_slam` | Ratchet climbing; a hammer on an anvil the size of a house |
| `boss.escapement.tooth_whir` / `tooth_roll` | A wheel spun backward; heavy coins rolling on stone |
| `boss.escapement.winding` | Big clock-key clicks, slow then fast |
| `boss.escapement.ring_turn` | A long grind as the rings engage, then a low rumble while they turn |
| `boss.escapement.mainspring_snap` | A whip crack and a twang of a huge spring letting go |
| `boss.escapement.hand_sweep` | Steady grinding, pitch rising slightly near a player |
| `boss.escapement.strike_hour` | A great bell struck once per numeral |
| `boss.escapement.death` | Ticks slowing over 100 ticks until the last one does not come |
| `mob.winder.skitter` / `winder.wind` | Small clockwork feet; a tiny key ratchet |

## Build plan

**Classes** (Exile Frontier, `boss/escapement/`; each under 600 lines):
- `EscapementEntity`: phases as synced data, the attack scheduler, banking, transitions, drops, Resonance hooks.
- `EscapementParts`: the `PartEntity` hitboxes, placed every tick from `EscapementPoses`.
- `EscapementPoses`: common-side pose tracks (times and angles) for the arm swings. The server reads them for part
  positions and strike timing; the client turns the same tracks into `AnimationDefinition`s through `Keys`.
- `SetStrikeEntity` (a hanging afterimage arm with its strip), `EscapementToothEntity` (rolling or falling tooth),
  `DialHandEntity` (minute and hour hands, damage zone by distance to the hand's segment, spade holes).
- `GreatDial`: arena data, ring clutches, catch ring lifts, falling segments.
- `WindingKeyItem` and `DialKeyholeBlock` (hold-to-wind summon).
- Client: `EscapementModel`, `EscapementAnimations`, `DialHandModel`, `WinderModel`, renderers with glow layers.

**Data:** loot tables (first kill and repeat), `sounds.json` and OGGs, lang, the bestiary entry JSON, the Great Dial
structure NBT in the Gearward's Regulator, Tinkers material and modifier definitions (Exile Tinkers) for pallet
stone, Stopwork and Lockspring, the Winding Key mechanical crafting recipe, and a ledger row in `bosses.csv`.

**Reused:** `Resonance` (modes, `bossFell`), the built bosses' leash and heal-at-home pattern, the timed-hazard lists
(Slag Regent's `Wave`/`Eruption`, the Orrery's `Strike`), the Tolling Ring's shown-part mask for teeth, `Keys`,
`FoundryData` world flags, Exile Core's Adrenaline and `#c:bosses`. Create bearing contraptions and clutches drive
the rings.

**Shared boss primitives** (so this class stays thin and the other bosses gain them):
- **`FrontierBoss` base:** synced phase, boss bar, flags, `bossFell`, phase thresholds checked at a hook.
- **`BossArena`:** center, radius, leash with heal-at-home, the placed-block rule, Hollow seal.
- **`Telegraph`:** a timed tell, then an effect, in ticks, that can be paused and keeps its remaining ticks (floor 10).
- **`BossHitGrace`:** per-player immunity to boss damage after a hit (10 ticks; 20 after a knockdown).
- **`TimeLock`:** freeze every non-player entity in an arena (cancel the entity tick, store and restore motion,
  open Create clutches), with a list of exempt entities (the boss in a walking lock).
- **`SafeCell`:** the way-out check over a 2×2 grid, given a set of hazard shapes and player walk budgets.
- **`PoseTrack` multipart:** hitboxes that follow a common-side pose track.

**Riskiest unknown first (spike).** Before the fight code, check two things on a test world: that cancelling
`EntityTickEvent.Pre` freezes projectiles, mobs and Create contraptions cleanly and restores them, and that three
bearing contraptions of about 600 blocks each carry four players without jitter. Fallback for the rings: our own
ring blocks that add carry velocity to players standing on them.

**GameTests:**
1. A lock freezes an arrow and a tooth and restores their velocity on release; a player moves during it.
2. A block placed in the arena breaks at the next lock start.
3. Banking: hits in a lock apply at release ×1.25, capped at 2% of max health.
4. `SafeCell`: across 200 seeded random player layouts, every player has a free cell within the walk budget after
   all Set Strikes of a lock are laid.
5. Hit grace: a Set Strike and a tooth at the same tick deal one hit.
6. Phase thresholds at 65% and 30% (and 15% for the Striking Hour, 12% in Dissonant) fire once, at release.
7. Leash: with no player in the fight for 200 ticks it returns to the arbor and heals.
8. Hollow: the top banker gets the marked strike; Standard does not.
9. Drops: the first kill gives the key, a repeat kill does not.

**Bestiary page:** name and sketch; then "the Gearward, the Great Dial, level 90"; then drops; then "weak to
nothing; its stopped moment does not stop you"; lore line: "It lets the world move one tooth at a time."

**Scaling.** Health ×(1 + 0.75 × (players − 1)). Set Strikes per lock are players + 1 (min 2, max 6) and Tooth Rain
teeth players + 2 (min 3, max 8). Winders are capped at 2 / 4 / 6 for one / four / eight players. With eight, every
second Tooth Fan is thrown at two players at once. Solo: phase 1 locks last 100 ticks, so a lone player can both
reposition and bank. Lock timings and the Striking Hour are the same for every group size.

**Built, slice 2 part 1 (#3144, not compiled).** A lock now stops time on the whole dial: `boss/TimeStop` cancels the
tick of every entity within the leash but players, what they ride, and the clock, so its teeth, your arrows and dropped
items hang with their motion kept, each drawing its next 20 ticks in amber. Locks follow the phase (400/80 with 100
solo, 360/100, 280/60). In phase 2 the clock walks in its locks and lays Set Strikes, and in phase 3 it lays Tooth Rain
(`EscapementSetPieces`); both land at release.

**Built, slice 2 part 2 (#3144, not compiled).** The rest of the fight, kept by the clock about its centre so it runs
on the built dial and on any floor it is called onto:

- **The rings** (`GreatDial`). From the Stopped Moment the inner ring (radius 3-10) carries whoever stands on it
  clockwise and the middle (10-17) counter-clockwise, at the plan's edge speeds, shown by twelve brass marks moving
  round each. The carry is the clock's own (the plan's fallback), not a Create bearing: each player's client moves
  them. A lock opens the clutches.
- **The scenes.** At 65% the Stopped Moment: the usual tell and clunk, then it walks, and its first Set Strike goes to
  whoever banked the most in the lock before; the rings turn at release. At 30% the mainspring snaps: the outer ring's
  seams glow 60 ticks and its twelve segments fall from 12 on, 5 ticks apart (the floor under each goes through the
  boss's wreck, so a wipe mends it), while it walks to the hub and mounts the arbor. Nothing reaches it in either.
- **The catch.** Whoever falls 14 blocks under the dial is carried back up to the middle ring at 12, 4 or 8 o'clock
  in 160 ticks, unhurt. A fallen segment whose floor could not be taken away shoves you back onto the dial.
- **Phase 3, mounted.** It stays on the arbor and strikes out from it. The two hands (`EscapementHands`) sweep
  clockwise, once in 600 and 1,200 ticks, 20% and a 3-block shove, with a hole to step through at radius 11-13 and
  6-8; in a lock they stand and show their next 40 ticks. They are drawn in brass dust until they have models.
- **The Striking Hour** (`EscapementHour`), once at 15%: twelve tolls, a 240-tick lock, eleven wedges lit one every 15
  ticks in clock order from the one after the hour hand's (never lit), struck at release 6 ticks apart for 40% and a
  knock up. Banking is capped at 4% in it.
- **The Winders** (`EscapementWinders`): a pair from the ring seams after every second phase-2 lock, capped 2/4/6.
  Each heals it 1.5% for every 60 ticks it clings. The Stillwork's brass drone stands in for the Winder's own body.
- **The way out** (`EscapementSetPieces.fair`): a piece that would leave someone no clear 2×2 cell within half their
  walk before release is moved 2 blocks aside, or not laid. The hands' next arc is not part of the check yet.
- **Hollow's mark:** a ticking dial hangs over whoever banked the most, and the next lock's first piece is theirs.
- **Sounds:** every event the fight plays is in `sounds.json` as a vanilla stand-in.

**Built, the leftovers (#3453, not compiled).**

- **The Winding Key and its keyhole** (`WindingKeyItem`, `DialKeyholeBlock`, `EscapementRegistry`). The key is four
  spring steel and two precision mechanisms at a mechanical crafter (the Governor's Arbor is not an item yet, so it is
  not in the recipe). The keyhole is an unbreakable block at the centre of the Stillwork's hall floor
  (`ReachHalls.buildStillworkHall`), where the hall's copper column stood. Hold use on it with the key for 100 ticks:
  five ratchet clicks and one brass sweep of the dial, then the keyhole opens as its arbor (no collision), the clock
  rises through it with that block as its centre, and the key is used up. The keyhole closes again once no clock is
  within 64 blocks. `/exile boss escapement` still calls it ahead of the caller.
  **Moved (Ian, 2026-12-13, #3485):** the keyhole is the Great Dial's alone. The first court no longer holds one, and
  the key turns only in the keyhole at the Dial's hub (`StillworkDial.arbor`: this world's dial stands, the keyhole
  sits in the hub's half-step on the Tensium dais); anywhere else the key is refused and nothing is spent.
- **The placed-block rule** (`EscapementPlaced`): a block a player places on the dial while the clock stands is noted
  (512 at most), and every noted block breaks and drops at the start of the next lock.
- **Dissonant's Split Second** (`EscapementSplit`), at 12%, mounted, after the striking hour: the hands part to 12 and
  6 and hold there (no arcs), a 40-tick tell, then the east half of the dial is stopped (`TimeStop` over a half
  disc) while the west runs, and they swap every 120 ticks with a 40-tick hang between. Tooth rain goes on, laid
  every 5 ticks; a drop counts down only while its half runs, so the stopped half's rain hangs. A player in the
  stopped half is not struck by the clock's own blows, and no lock starts while it runs.
- **Choreography** (`tools/textures/boss_drafts/escapement_moves.py`, re-baked): the walk's swinging leg leads, so its
  foot no longer reaches the floor early and reads as a skate; the standing clips pin both feet in the
  self-collision pass (`bosses.py` `PINS`), so an arm or the case is turned clear and never a leg.

**Built, the last leftovers (#3459, not compiled).**

- **The Great Dial as a place** (`reach/StillworkDial`): the Stillwork's keeper hall is now the dial, built once per
  world and once over an older world's first 25 by 25 court. A round face of radius 24 in three rings of plate with a
  chased seam between them, twelve hour marks of gold at the rim (twelve north and doubled), the arbor hub a
  half-step high on its Tensium dais with the keyhole at its middle, twelve lamps flush in the middle ring, a dome of
  eighteen ribs (about 8 apart at the rim) up to an open ring 30 over the face, and the Horologist's alcove moved out
  past the rim, due north. It stands on the Stillwork's ground, not in open sky: the clock's own catch still carries
  back whoever falls where the outer ring has gone. An open arbor defers the rebuild.
- **Digging in** (`EscapementPlaced.onBreak`): the dial's plate, three deep under the arbor's foot, cannot be dug out
  while the clock lives (creative hands still can).
- **Lockspring** (`exile_tinkers:lockspring`, `LockspringModifier`), Dissonant's drop: on any armour piece, once a
  minute a hit that would take more than two fifths of your health is held 40 ticks, a dial ticking over your head,
  then lands at half (measured after armour, and landed as exactly that). The loot table pays its crystal on the
  first Dissonant or Hollow kill and one time in four after (`boss/escapement/dissonant`).
- The hall's centre is now found by its dais, not by the heightmap, so a later visit lands on the block the first
  one built round (`ReachHalls.settled`).

Art owed: the keyhole's and the key's own sheets (both are vanilla stand-ins), clockwork plate and its numerals (cut
copper and gold stand in), the hands' and the Winder's models, Lockspring's icon, and the sounds.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Banking in a lock: x1.25, capped at 2%.
- Falling off the dial: the catch ring and lifts.
- Key of Motion: one per player present at a first kill (ladder-wide).

The questions as the planning pass left them:

1. **Banking in a lock.** Hits on the Escapement during a lock land at release ×1.25 (capped at 2% a lock), which
   makes each lock a choice between greed and safety. The other options: ×1.0, so locks are only about position, or
   no damage at all in a lock, which is purer but leaves melee idle for a fifth of the fight.
2. **Falling off the Great Dial.** The plan uses a catch ring and gear-lifts (about 10 seconds lost, no death). The
   other options: a fall into the Gearward's sky kills, which is harsher and turns the phase 3 collapse into a
   wipe-check, or a grille rim in every mode, which is safer but makes the collapse only a shrink.
3. **How many Keys of Motion.** One per world (the Cannon needs one; repeat kills drop none), or one per player
   present at a first kill, so a group that splits up across the Reaches still gives each player the key's tech?
