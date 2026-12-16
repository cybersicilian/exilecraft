# The Archon

**Rung / act / level band:** Afterlight, past rung 10 (after the Hollow Star; the three Echoes are optional before him), Act 10, boss
level 100 (band 95-100). **Fight:** 8-10 minutes (target 9 for four on-band players), 3 phases (Dissonant adds a fourth).
**Status:** new (one line in #182).
**Signature verb:** choose where you'll be put back. On his Count the pods take a pattern of each of you where you
stand, and five seconds later they put you back there, as you were then. Stand somewhere you will want to be, or break
your pattern before it takes you.

## Who it is

The Archon led the order at its end. He wrote the war plan: the war engines, the Stellar Cannon, the four keys. He
also built the Wake Hall, whose pods rebuild a person from a pattern each time they die. He chose eleven, took their
memories and sealed them in to wake when the Hollow Star came close. Then he sealed himself into the twelfth, set to
open when it fell. It has fallen, and he wakes to finish the work as he wrote it: ring every freed star down again, for
good, so the Resonance stays where machines can use it. He made your pattern. He has never used his own, because he has
never died.

## Summon and arena

**The hatch.** When the Hollow Star falls (flag `boss/hollow_star`), a 3×2 patch of the Wake Hall's floor at x −1..1,
z −5..−6 (in front of the north wall's middle pod) frosts into pod glass. Under it you can see the twelfth pod lying
face up, its panel reading `Iteration 0`. Then the hatch drops away onto the Archon's Stair: 3 wide, 26 steps going
north and down. Nothing else is asked; the Echoes stay optional, as the roster has them.

**The Cold Room.** This is the Archon's workshop, where he built the eleven pods. It is a round vault of Foundry stone
with an interior radius of 20, centred 34 blocks north of the hall and floored 28 blocks under it, so it is clear of
the stair shaft and the Archive. The walls are 16 high and the dome rises to 20. In the middle stands **the twelfth
pod**: a 5×5 plinth 1 high carrying a 3×4×3 casing with a pod-glass front. Its 2-block-wide body is the room's only
cover. The wall holds twelve alcoves at 30° steps, 12 o'clock to the north. The 6 o'clock alcove is the door off the
stair, and the other eleven each hold a prototype cryopod (a real `CryopodBlock`, facing in). A **lane** of ice-glass
3 wide runs along the floor from each pod to the plinth. At radius 20 the lanes are about 10 blocks apart; inside
radius 5 they meet. Twelve relay lamps on chains light the room.

**The wake.** When the first player crosses the door, the twelfth pod runs the wake cycle every player knows from
their own deaths (`CryopodBlockEntity`): hiss at 0, vent at 22, unseal at 46, the door open at 70. The Archon steps
out over 20 ticks, and his fifteen Count lamps light one every 4 ticks. He can't be targeted until he raises the fork,
and his first attack waits 40 ticks after that.

**Arena rule.**
- **Leash.** He never steps beyond radius 17. A player counts as in the fight anywhere in the room. If nobody is in the
  room for 200 ticks, he walks to the plinth, steps into his casing and heals 1% of max health a second until someone
  returns (the built bosses' home-and-heal). The Count resets.
- **Deaths.** The dead wake in their own Wake Hall pods as usual (a new Iteration) and may walk back down. That takes
  about 12 seconds in Standard and Dissonant.
- **Placed blocks are put back with the room.** At every Count's zero, every block placed in the room since the wake
  breaks and drops as an item. A pillar or wall lasts one Count at most.
- **Digging in.** The walls, floor and dome are Archon's stone (the Keeper's Seal block's rules: unbreakable) until
  he falls. After that they turn to ordinary Foundry stone.
- **Pillaring.** The plinth is the only cover. Stars fall from the dome and vents run along the floor, so standing
  behind the pod saves you from neither. His Long Step reaches players who hide.
- **Hollow seal.** At his first attack a rime gate shuts the door. The dead stay out and can watch through its bars.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Archon's stone holds, and placed blocks
break at each Count's zero (the rule above). **At rest** he lies in the twelfth pod, its panel reading `Iteration 0`,
frost breathing from its vents. **In the fight** frost runs along the ice-glass lanes from the pods to the plinth at
each Count's zero; look only.

## Model

**Silhouette:** a tall, thin artificer in a long work coat and breather hood. He wears the twelfth pod's inner shell
on his back like a cabinet: a back plate, two glass door halves that swing out like wings, and an inverted U of
fifteen lamps over his head (the Count). He carries the Long Fork, a two-tined tuning fork as long as a pole, which is
the full-size version of the Cracked Tuning Fork that called the Tolling Ring. Scale 1 (one pixel is 1/16 block). The
body is 44 px tall (2.75 blocks), the shell and lamps reach 65 px (4.1 blocks), and he is 28 px wide (1.75 blocks)
across the lamp posts or 42 px (2.6 blocks) with the wings open.

**Part tree** (w×h×d in pixels; heights given up from the feet for reading; the code uses vanilla's y-down):

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `left_leg` / `right_leg` | root | 5×20×5 leg; 6×4×7 boot, toe 1 px forward | (±3, 20, 0) hip |
| `body` | root | 12×16×6 coat torso (20-36); 13×2×7 belt; 10×3×8 rimed collar at 34-37 | (0, 20, 0) waist |
| `coat_tail` | body | 12×14×1 back flap (20→6); 1×12×6 side panels ×2 | (0, 20, 3) |
| `panel` | body | 6×4×1 brass plate on the chest at 28-32; the digit is a 4×2 glow region (0 or 1) | on the chest |
| `head` | body | 7×8×7 hood; 8×6×3 hood back; 5×3×2 breather; 5×2×1 visor (glow) | (0, 36, 0) neck |
| `left_arm` / `right_arm` | body | 4×13×4 upper; 5×3×5 shoulder cap | (±8, 35, 0) |
| `*_forearm` | upper arm | 4×11×4; 5×3×5 cuff | (0, −13, 0) elbow |
| `*_hand` | forearm | 3×3×4 palm in collier leather, four 1 px fingers and a thumb of two 2.5 px joints (`glove.py`, 2026-12-16) | (0, −11, 0) wrist |
| `fork` | right hand | 4×4×4 pommel; 2×25×2 haft over a 2×8×2 grip bound in the coat's lining; 10×3×3 yoke; 2×22×2 tines at x ±4 (glow when ringing). 63 px | grip, 18 px up the haft |
| `shell` | body | 14×34×3 back plate (28-62); 2×34×4 rails ×2 at x ±8; 16×3×6 cradle at 26-29; 18×3×7 cap at 62-65 | (0, 28, 4) upper back |
| `left_wing` / `right_wing` | shell | 12×32×1 pod glass with the frame drawn on it; closed, they fold one over the other behind the plate (z +6, +7) | (±9, 30-62, 6) hinge, vertical axis |
| `count_frame` | shell | 2×22×2 posts at x ±13 (40-62); 28×2×2 top bar at 62-64; 4×2×2 struts to the rails | (0, 40, 2) |
| `lamp_0` … `lamp_14` | count_frame | 3×3×3 each (glow): left post at 42, 46, 50, 54, 58; top bar at x −8, −4, 0, 4, 8; right post at 58, 54, 50, 46, 42 | own pose each |

The lamps go out in that order: up the left post, along the top, then down the right post. Each lamp's part dims by the
synced `COUNT` (the Tolling Ring's `bellShown` pattern), so "only the right post lit" always means five seconds left.

**Hitbox.** 1.75 × 4.0 blocks (28 × 64 px) while he wears the shell, which covers the body, the plate and the posts.
The wings are thin glass and drawn see-through, so they take no hits. In phase 3 he leaves the shell in the casing, and
his dimensions change to 1.0 × 2.75 (16 × 44 px) with the model. The Long Fork's sweep is a damage volume whose radius
is the tines' tip at 5 blocks, timed from the same pose track the client plays (see Build plan).

**Texture:** 128×128 Box UV plus a 128×128 glow sheet. **Palette** (the order at its end, against the Dark Realm's void black):
coat oil-black #1B1D24, lining deep-space violet #2C2440, brass fittings #B8923F, pod enamel #E6E4DC, chrome #A9B2BC,
rime #DCEBF5. **Glow:** the visor, the fifteen lamps, the chest digit and the tines, all in Resonance blue-white
#CFE3FF. Not multipart: he is humanoid, and one box hierarchy with one hitbox per phase matches what is drawn.

**The casing's renderer** (the twelfth pod at the centre) draws the shell parts from the same `ArchonModel` once he
leaves the shell there in phase 3, and adds two cradle arms: 2×2×40 boxes that slide out along a line for Cradle Pull.

```
       [o o o o o]        <- top of the Count (lamps 5-9)
      o|  ___  |o
      o| |hood||o         <- left post lit = more than 10 s; right post only = 5 s left
      o| |_=_| |o            (visor glow; the breather below it)
      o|/|[0]|\|o   ||    <- chest panel: Iteration 0; the shell plate behind
       / |   | \    ||    <- long arms; the Long Fork's haft
      |  |___|  |   ||
         || ||     _||_   <- coat tail, legs, the fork's pommel on the floor
        _|| ||_
```

## Animations

Entity events from 70 (`Keys.java` builders). Synced data: `PHASE` (1-4), `COUNT` (0-15 lamps lit), `ITERATION` (0 or
1), `WINGS` (shut or open), `SHELLED` (true until phase 3), `VENT_MASK` (11 bits for lanes in tell or venting).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 60 loop | Wings breathe 2°; the fork rests tines-down; the head turns to the nearest player |
| walk | limb swing | — | Long strides, the coat tail lags 10°, the fork trails |
| tuning_stroke | event 70 | 18 + 6 + 10 | The fork is drawn across the body to the left shoulder while the tines brighten; it sweeps 210° flat at waist height; recover |
| stroke_return | event 71 | 16 + 6 + 10 | The same arc back the other way from where the first ended (phase 2 on) |
| ring_down | event 72 | 20 + 4 + 16 | The fork rises overhead, tines up; its pommel hits the floor; it shivers while ringing |
| vent_call | event 73 | 12 | The left hand is raised palm-out to the lit pods |
| take | event 74 | 8 | Lamp flare; his left fist closes |
| put_back | event 75 | 6 | The fist opens |
| seal_draw | event 76 | 30 | The left hand traces the order's seal in the air; the sigil hangs before him |
| long_step | event 77 | 14 + 12 + 6 | Crouch on the planted fork with the wings flared; a vault of 10 blocks; landing |
| point_cradle | event 78 | 24 | The fork points at the target; the casing's arms extend (its own block event) |
| iteration_one | event 79 | 140 | Falls to his knees and drops the fork; the cradle takes him in; the pod cycle; he steps out without the shell |
| starfall | event 80 | 30 | Both arms up with the fork held level overhead; the tines ring three times |
| over_again | event 81 | 40 | (Dissonant) the casing's lamps run backward once, 15 → 0 → 15 |
| death | vanilla 3 + 120 | 120 | He kneels, sets the fork down tines-up, and it rings on its own as the lamps go out one by one |

## Attacks

Damage is a share of an on-band player's health, applied through Exile Core's limbs to the limb struck. **Hit grace:**
after any boss hit a player can't take another boss hit for 10 ticks (20 after knockback). After a put-back, the player
has 20 ticks in which nothing of his lands. **Scheduler:** no more than two damaging tells resolve on the same player
within any 20 ticks, and only the combinations named below overlap on purpose. Nothing hits harder than 40% in one
instance.

### The Count (every phase): the signature

| Step | Tell | What happens | Counterplay |
| --- | --- | --- | --- |
| Light | The 15 lamps light one per 4 ticks (60) with a rising relay chime | The count begins | Look at the posts |
| Count | One lamp goes out every 20 ticks with a relay click, heard room-wide (300 in all) | Nothing yet | Plan where you'll stand when only the right post is lit |
| **Take** (5 lamps left) | The pod hiss, a snowflake puff on everyone, his fist closes | Each player in the room leaves a **pattern**: a frost outline of themselves (their own model and skin, tinted blue-white) holding where they stand, their facing, their per-limb health, burning and Rime | Be where you'll want to be in 100 ticks |
| **Put back** (0) | The pod unseal sound; a 6-tick blue-white streak from you to your pattern | Each unbroken pattern puts its player back there, as they were: damage taken since is undone, healing since is lost, and the pattern shatters | Break your pattern first (one hit from anyone, melee or shot) to stay where and how you are |

The Count deals no damage itself. It is the frame every other attack is read against. A group at full health at the
Take can be greedy for five seconds, because what they take is given back. A pattern left in the wrong place drops
you into whatever he has set there. Period: 500 ticks in phase 1, 420 in phase 2, 360 in phase 3 (lighting plus count,
with no rest). A player who joins mid-count gets no pattern until the next Take. Dying shatters your pattern, and
death is never undone. A put-back onto his body moves you to the nearest clear floor, at most 1.5 blocks away.

### Phase 1 (100% to 65%): the work

He fights like a man defending his workshop. He attacks every 60-80 ticks, and outside the Count no two tells end
within 20 ticks of each other.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Count | above | above | above | 0 |
| Tuning Stroke | The fork drawn back to his left shoulder, tines brightening, `fork_hum` rising; 18 | A 210° flat sweep in front of him, reach 5 blocks, 1-2.5 blocks up (too high to duck, too low to jump); knockback 1.5 | Back out past 5, or stand in the 150° behind him | 30% |
| Ring Down | Fork overhead, pommel to the floor, a room-wide ring; a radius-2.5 circle on the floor under each of up to three players, a star forming 18 blocks above each, `star_fall` whistle; 50 | Impact in the circle; a star-glass crater burns there for 120 ticks | Walk out (2.5 blocks takes 12 ticks). Then remember the crater if your pattern is in it | 40%; crater 8% per 10 ticks |
| Pod Vent | Six alternate wall pods hiss and frost creeps along their lanes' edges; his hand is raised; 46 (the pod's own unseal timing; the vent sound at 22) | Those lanes fill with freezing vapour, wall to plinth, for 60 ticks; Rime is Slowness II while inside and for 40 ticks after, never a root | Stand in a dark lane or a wedge between lanes. Inside radius 5 every vent covers the floor | 12% on entry, 6% per 10 ticks |
| Long Step | A crouch on the planted fork, wings flared; the landing circle (radius 3) is marked at once; 26 | Vaults 10 blocks at the player farthest from him and lands with a shock | Step out of the marked circle | 20% |

**Into phase 2 (at 65%).** He steps back to the plinth (60 ticks, untargetable) and opens the wings. Each of the
eleven wall pods lights its panel with a sleeper's name: yours, from the Wake Hall ledger. Chat, in the Pod Log's
voice: "Iteration. Stand where I put you."

### Phase 2 (65% to 30%): the pattern

He now takes his own pattern at every Take, and the vents breathe in two halves. Spent Iterations walk out of the
pods (Adds). He attacks every 50-60 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Count, with his pattern | At the Take a 4-block frost outline of him stands where he stood | Unless broken, at zero he is put back to it with the health he had then (about 3% of his health, five seconds of a group's damage) | Break it: 6 hits from anyone (3 solo, 8 for eight), and any hit of 1 or more counts. It never fights back | 0 |
| Stroke and Return | Tuning Stroke's tell, then a second hum from where the first ended; 18, then 16 | The 210° sweep, then the same arc swept back, so behind him is unsafe for the second | After the first, step out past 5 blocks (16 ticks is 3.4 blocks sprinting) | 30% each |
| Ring Down on patterns | As Ring Down. Inside a Count's last 100 ticks the circles are drawn on the patterns, not on the players | Stars land 30 ticks after the put-back, on the spots you are put back to. Outside that window he rings up to five stars on players as in phase 1 | Break your pattern, or take the put-back and walk out in the 30 ticks | 40%; crater as before |
| Seal Arc | His hand traces the seal (30); glyphs run along the floor in a 120° arc of radius 9 around him, facing the player he looks at | A 4-high wall of sigil light stands on the arc for 160 ticks, blocking movement and shots but not the put-back. It is never drawn within 1.5 blocks of a pattern | Walk round its ends (it never closes), or let a pattern on the far side carry you over | 5% on touch, pushes 1 block |
| Breathing Vents | Odd lanes hiss (46), then even lanes hiss as the odd ones go active | Odd lanes vent for 60 ticks, then even lanes for 60 | Wait in a wedge, or move one lane over at the swap | As Pod Vent |

**Overlap on purpose:** Ring Down on patterns, Seal Arc and Breathing Vents all resolve around a Count's zero. The way
out: the wedges between lanes beyond radius 6 are never vented, seals never touch a pattern, and you have the 20-tick
grace plus the stars' 30 ticks after the put-back.

**Into phase 3 (at 30%): Iteration One.** The memorable moment, below (140 ticks, untargetable).

### Phase 3 (30% to 0): Iteration One

He has left the shell in the casing, so his Count lamps now shine from the centre of the room, where everyone can see
them. He is smaller (1.0 × 2.75), faster (speed 0.30 from 0.24) and no longer takes his own pattern. The room's lamps
are at half and all eleven pods stand open. **The cold comes in:** at every Count's zero the outer floor frosts one
block further in, from radius 20 to no closer than 14. The frost edge is drawn as a white rim line and costs 5% per 20
ticks plus Rime while you stand on it. He attacks every 40-50 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Count, from the casing | As before, on the casing's lamps | Players only; the stars-on-patterns rule stays | As before | 0 |
| Stroke and Return, quick | 14, then 14 | As phase 2 | As phase 2 (14 ticks is 2.9 blocks walking) | 30% each |
| Starfall | Arms up with the fork level, three rings; 12 circles (radius 3) appear in three waves of four, 20 ticks apart, each wave landing 50 ticks after it appears, spiralling out from the plinth | Twelve impacts and craters (craters last 80 ticks). A wave never covers more than 35% of the open floor, and never lands where an earlier wave's crater still burns | Follow the spiral: the floor behind the last wave is clear | 40%; crater 8% per 10 ticks |
| Twelve Vents | All eleven pods hiss at once; 46 | Every lane vents for 60 ticks | The wedges beyond radius 7 are safe; get out of the middle | As Pod Vent |
| Cradle Pull | The casing's door swings open, its arms run out along a straight line to one player (locked at the start), `cradle_winch` whine; 24 | Anyone within 1 block of the line is drawn to 3 blocks from the casing. No damage. It always lands at least 30 ticks before any vent goes active | Sidestep 1.5 blocks out of the line. If pulled, walk out of radius 7 (19 ticks) before the cold arrives | 0 |

## The memorable moment

**Iteration One.** At exactly 30% (damage past the threshold is discarded) the man who made the loop dies for the first
time. He falls to his knees and the Long Fork clatters on the floor (ticks 0-20). The twelfth pod's casing opens and
its cradle arms draw him in (20-50). Then the room hears the sound every player knows from their own deaths: the hiss
(50), frost venting from the seams (72), the unseal (96). All eleven wall pods open together with the same hiss, frost
rolls across the floor to the walls, and the relay lamps drop to half. The chest panel on the figure that steps out
reads `Iteration 1` (120). He has left the shell, wings and lamps hanging in the casing, so the Count now shines from
the middle of the room. He looks at his hands for 20 ticks, and the chat says, in his voice: "Iteration one. It is
colder than I wrote." Every pattern in the room shatters without putting anyone back, Spent Iterations crumble and all
hazards end, so this is the group's breather. His first attack waits 40 ticks after he stands.

**Built from:** the `CryopodBlockEntity` cycle (its VENT 22, UNSEAL 46, DONE 70 offsets and its three sounds),
synced `ITERATION` and `SHELLED`, `refreshDimensions` for the smaller hitbox, and the casing's block entity drawing the
shell. The reveal lands because Act 0 taught every player that sound at their own deaths: the Archon gets the same.

## Difficulty and fairness

**A first attempt.** The group learns the Count in phase 1 and wins it. The usual wipe is phase 2. Healers heal in the
five seconds before zero and see it undone. Players stand their patterns in a crater and are put back into it. Nobody
breaks his pattern, so the bar keeps creeping back. A Seal Arc plus a vent then funnels people into Stroke and Return.
Groups that survive reach phase 3 with two or three Counts' worth of his health restored, and the cold coming in
during Starfall finishes them.

**Mastery.** At each Take, a good group stands at full health in a dark wedge, then spends the five seconds in front of
him, because the damage is returned. One ranged player owns his pattern and breaks it in about 2 seconds. Healers heal
in the window after zero. Patterns are broken only when a star circle is coming. That group takes visibly less damage
and finishes about 90 seconds sooner, with no Counts' worth of health returned to him.

**Why a death is your own.** Every Count's state is on lamps you can read from anywhere, and the same lamps always mean
the same thing. The put-back takes you to a spot you chose and can see, and you can cancel it with one hit. Every
placed hazard (circle, lane, arc, line) is drawn before it lands, for at least 24 ticks and usually 46-50. Nothing comes
from off screen without a sound: stars whistle, pods hiss, the fork hums and the cradle whines. Nothing roots or
stuns. Rime only slows you, and after a put-back you get 20 ticks of grace.

**The hardest combination and its way out.** In phase 3, a Count's zero lands with Twelve Vents active, a Starfall
wave on the way, a Cradle Pull line on one player and the frost edge at radius 15. The way out: a pattern taken in a
wedge between radius 8 and 14 puts you somewhere no vent reaches. The Starfall spiral leaves the floor behind its last
wave clear. The Pull is a line you can sidestep, and it lands 30 ticks before any cold. If your pattern sits badly, one
hit on it keeps you where you are.

## Adds

**Spent Iterations** (phases 2 and 3): frost shapes of the earlier wakers who didn't last (Act 0's cold camps). When a
vent ends, if the cap allows, one vented pod whose panel bears a name lets one out. It walks at 0.20. At 2 blocks it
raises both arms (20 ticks, a creak of ice) and bear-hugs: 12% plus Rime for 60 ticks, and no hold. Two on-band hits
kill it. It drops nothing and ignores patterns. **Cap:** 1 solo, 2 for four (3 in phase 3), 4 for eight (5).
**Model:** hunched and player-sized, 2.1 blocks: head 8×8×8 crusted in rime with a 6×3×1 cracked visor (faint glow);
body 8×12×5 with a 12×3×7 pod collar; arms 4×14×4, the left frozen to its side; legs 4×12×4 fused at the knee by a
5×3×5 ice cuff; four 1×4×1 frost spikes on the shoulders. Texture 64×64, translucent, with a glow sheet for the visor.

## Resonance modes

**Dissonant: phase 4, Over Again (at 12%).** Tell: over_again (40 ticks), as the casing's lamps run backward once. From
then on, every Count's zero also replays the room. Every star, vent, seal and cradle line that landed in the 100 ticks
before zero lands again in the same places and order over the next 100 ticks, each with its full tell drawn in pale
outline. While the room replays, he only swings. In one sentence: the last five seconds happen twice, and you have
already seen them once. Adrenaline's burst dodge is on, as in every Dissonant fight.
**Dissonant-only drop: Rewake**, a Tinkers armor modifier. Once every 120 seconds, a hit that would take you under 20%
health instead puts you back where and as you were 60 ticks before, with the 20-tick grace.

**Hollow: break your pattern and he takes it again.** Once per Count, 40 ticks after you break your own pattern, a
hiss at your feet marks a fresh Take where you then stand, if 40 or more ticks remain before zero. Breaking late still
works, and breaking early no longer does. The rime gate seals the door at his first attack.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **The Archon's Key**: used on any Wake Hall pod's panel, it sets the pods to the Recurrence | One (per world) | None |
| **Starforge Plate**: set on the Forge to make it the Starforge (lift one trophy part's modifier onto a tool of another archetype, once per tool) | One per player present | None |
| **Wakesteel** (Tinkers head material). Trait **Put Back**: a creature you strike is put back where it was struck 100 ticks later (once per creature per 300 ticks; bosses and players are immune). Its one role is to send a creature back to a place | 6 | 3 |
| **Long Fork tines** (trophy part, Bard: an instrument head). Its song takes each listener's pattern and puts them back 100 ticks later, as they were (sneak to break your own) | 1 | 10% |
| Apotheosis gems | One mythic gem, plus one random gem at item level 100 | One random gem |
| Exile Core coins | 20 diamond beads, split among those present | 8 diamond beads |
| Rewake modifier | Dissonant and Hollow only, one | Dissonant and Hollow only, 25% |

Death sets `boss/archon`, calls `Resonance.bossFell`, unlocks the Pod Log's last entry and turns the Cold Room's
Archon's stone to plain Foundry stone. The casing stays, empty, its panel reading `Iteration 1`.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.archon.count_light` | Fifteen quick rising relay chimes |
| `boss.archon.count_tick` | A dry relay click every 20 ticks, room-wide; lower and doubled at five lamps left |
| `boss.archon.take` | `exile_frontier:cryopod_hiss` pitched down, with a glassy crackle as patterns form |
| `boss.archon.put_back` | `exile_frontier:cryopod_unseal` and a short inrush of air |
| `boss.archon.pattern_break` | A thin pane of frost shattering |
| `boss.archon.fork_hum` / `stroke` | A tuning fork's note rising in pitch; a whoosh that rings |
| `boss.archon.ring` | One deep fork note struck on stone, heard everywhere in the room |
| `boss.archon.star_form` / `star_fall` / `star_impact` | A high glassy whine; a falling whistle; a bright crash with a bell overtone |
| `boss.archon.crater` | A low crackle loop, like cooling glass |
| `boss.archon.vent` | The pod's own `cryopod_hiss` and `cryopod_vent`, from the venting pods' positions |
| `boss.archon.seal_draw` / `seal_rise` | Chalk scraping with a soft chime; a sheet of light humming up |
| `boss.archon.long_step` | Coat flap and a hollow thud with a brass rattle |
| `boss.archon.cradle_winch` | A rising ratchet whine from the casing |
| `boss.archon.death` | The fork left ringing on the floor, decaying over 120 ticks while the lamps click out |
| `mob.spent_iteration.step` / `hug` | Crunching frost; ice creaking under strain |

## Build plan

**Built, slice 2 part 1 (2026-12-10, #3112, not yet compiled).** The patterns live in `ArchonPatterns` (the plan's
`ArchonCount` work, kept beside the Count's lamp clock in `ArchonEntity`). At the Take each player in the room leaves an
`ArchonPattern` that holds where they stood, their facing, health, burning and Rime; one hit of 1 or more breaks it.
At zero each unbroken pattern puts its player back (with a streak, and moved off his body by up to 1.5 blocks), and
it shatters. A dead owner's pattern shatters with them. In phase 2 he takes his own (6 hits, 3 solo, 8 for eight).
Patterns are drawn as rime particles until the frost-tinted player model exists. Still to come: per-limb health, the
pods and vents, his attacks and scheduler, Over Again, the Hollow retake, and Counted Out's free.

**Built, the room and the hatch (2026-12-13, #3221, not yet compiled).** `foundry/ColdRoom` builds the Cold Room, the
Archon's Stair and the sealed hatch with the Foundry, and fits an older world on its next start (flag
`wake_hall/cold_room`). The plan's own numbers did not meet (a stair that drops 28 going north ends 28 blocks north of
the hatch, not 8), so the built ones are: hatch x −1..1, z −5..−7 (three long, so the third step clears the hall's
floor); 28 steps north to the door at z −34; the room's centre at z −55, floor 28 under the hall's, radius 20, walls 16,
dome 20. The twelfth pod is a real cryopod in a copper casing on the plinth, facing the door; the eleven prototypes
stand in the wall at 30° steps with a lane of ice-glass each (light blue glass as a stand-in: ice would slide).
Archon's stone is a rule, not a block: nothing of the stair's shell breaks before the hatch opens (`wake_hall/hatch`),
nothing of the room's own before `boss/archon`. With `boss/hollow_star` set and a player in the hall the hatch frosts
for 100 ticks and drops away. A player crossing the door runs the twelfth pod's cycle, and he steps out at its end
(`ColdRoom.wake`), again whenever he has not fallen and is not there. Not built: the twelfth pod lying under the hatch
glass (it wants a lying pod model), `TwelfthPodBlock` and its renderer (the shell hung in the casing, the cradle arms),
and the pods' panels lighting with the sleepers' names in phase 2. GameTests: `ColdRoomGameTest`.

**Built, slice 2 part 2 (2026-12-13, #3112, #3223, not yet compiled).** `ArchonAttacks`: Tuning Stroke and its
Return, Ring Down (on the patterns inside a Count's last 100 ticks), Pod Vent, Breathing Vents and Twelve Vents (the
real pods run their cycle), Long Step, Starfall, Cradle Pull, the cold coming in, the leash (17) and home-and-heal,
placed blocks put back at zero, the two-tells-in-20-ticks rule and the 20-tick grace after a put-back, and
Dissonant's Over Again (phase 4 at 12%). The Count now lights over 60 ticks and runs 500, 420 and 360 ticks by phase
(the last five lamps always a second apiece). Hollow's retake and Counted Out's free are in. Stars, lanes and lines
are particles from the server, not yet synced telegraph zones. **Drops** (`loot_table/entities/archon.json`): the
Archon's Key (first kill, one), a Starforge Plate per player present (first kill), gems, 20 then 8 diamond beads; his
trophy part (Archon's Edge) comes from Exile Tinkers' trophy table. Wakesteel, Rewake and the Pod Log's last entry
came with #3454 (below). The Seal Arc, the Spent Iterations, per-limb health and the fight's GameTests are part 3, below.

**Built, slice 2 part 3 (2026-12-13, #3112, not yet compiled, not played).** The rest of the issue's list:

- **Seal Arc** (`ArchonSeals`): the 30-tick trace with glyphs running out along the floor, then a wall 4 high on a
  120° arc 9 blocks from where he stood, toward the player he looked at, for 160 ticks; a second behind him with
  eight in the room. It is a rule, not blocks: a player at it, or through it since the last tick, is set a block clear
  on the side they came from and takes 5% (once a second); a shot that reaches it is spent. It is open within 1.5
  blocks of every unbroken pattern, and a put-back carries its player over. Phase 2 only.
- **Spent Iterations** (`SpentIterationEntity`, registered in `ArchonRegistry`): when a vent ends in phases 2 and 3,
  one of its named pods lets one out, up to the cap (1 solo, 2 and 3, 4 and 5). It walks at 0.20, raises its arms for
  20 ticks at 2 blocks, then hugs everyone within 2.5 for 12% and 60 ticks of Rime; 24 health with no hit over 12; it
  drops nothing and crumbles at Iteration One, at his death and when he walks home. It is drawn as a stray's frame
  with its arms out until its own model exists.
- **Per-limb health**: with Exile Core's part health in play a pattern holds each of its owner's six parts and the
  put-back sets each to what it was (`ExileBody.restore`; the chest is never left under 1). Four blows name their
  limb (`ArchonAttacks.Blow.limbs`: a crater and the Long Step on the legs, a seal on the arms, a hug on the chest and
  arms) and land there by their own damage type (`ExileBody.hurt` with a source); the Stroke, stars, vents and cold
  stay plain hurts.
- **The frost cast** (`client/ArchonPatternRenderer`): a player's pattern is their own model and skin in see-through
  blue-white, facing as they faced, each limb darker the more it was hurt at the Take. His own pattern is still rime
  particles.
- **Into phase 2**: he walks to the plinth's lip for 60 ticks with nothing landing on him, the wings open (synced
  `WINGS`; the model turns them 70° on top of the clips) and each wall pod lights its panel with a sleeper's name from
  the Wake Hall ledger (`ColdRoom.namePods`; a vent's cycle keeps the name). The line "Iteration. Stand where I put
  you." is his bark at 65%.
- **Synced `VENT_MASK`**: the lanes in tell or venting, a bit a pod. Each client reads it (#3454, below) and draws
  the frost along those lanes' edges; the vapour of an active lane is still the server's particles.
- **Sizes**: 1.75 × 4.0 in the shell, 1.0 × 2.75 out of it, changed with `SHELLED`.
- **Wing stumps**: `left_wing_stump` and `right_wing_stump` (the snapped hinge post and hinges) in `archon_build.py`,
  written through `archon_assets.py write`; `boss_coverage.py --only archon` is whole.
- **Sounds**: stand-ins for `seal_draw`, `seal_rise`, `pattern_break`, `wings` and `mob.spent_iteration.step`, `hug`
  and `crumble`. Every `boss.archon.*` sound is still a vanilla stand-in; `count_tick`, `star_form`, `crater` and
  `vent` of the table above are played as `relay`, `star_fall`, particles and the pods' own sounds.
- **GameTests** (`ArchonFightGameTest`): the seal's shape, its doorway round a pattern and the side it sets you back
  on; the Spent Iterations' cap; a pattern's per-limb record; his size in the shell; the step back into phase 2. The
  rest are in `ArchonRulesGameTest` (#3454, below).

Still not built: stars, circles and lines as synced telegraph zones (they are server particles); the Spent
Iteration's own model and skin; a frost cast of his own pattern; `TwelfthPodBlock` and its renderer; his recorded
sounds.

**Built, the leftovers ([#3454](https://github.com/cybersicilian/exilecraft/issues/3454), 2026-12-13, not compiled,
not played).**

- **Wakesteel**: `exile_frontier:wakesteel_ingot` (6 on his first fall, 3 after; a Cinderite ingot's icon stands
  in) is Exile Tinkers' `wakesteel`, a head material forged on the steel anvil, never melted. Its trait **Put Back**
  (`PutBackModifier`): a creature struck is put back where it was struck 100 ticks later, once a creature each 300
  ticks; bosses (`#c:bosses`) and players are not moved.
- **Rewake** (`RewakeModifier`, a chestplate's crystal; Dissonant and Hollow: one on the first fall, 25% after):
  once every 2400 ticks, a hit that would take the wearer under 20% of their health deals nothing and puts them
  back where and as they were 60 ticks before (place, facing, health, burning), with 20 ticks in which nothing
  lands. It keeps a 60-tick trail of each wearer and never crosses a dimension.
- **The Pod Log's last entry**: the Pod Log is the Wake Hall's own lectern (`foundry/PodLog`). The Wake Log's book
  lists `entries`, pages a world flag adds; his fall (`boss/archon`) adds two pages in his voice and lays the book
  again. The other ten entries are data to write: one `{flag, page}` line and a lang string each.
- **The client reads `VENT_MASK`**: `ArchonEntity.aiStep` on the client draws rime along the edges of each masked
  lane every fourth tick, from the room's centre (synced as `CENTRE` when the mask changes). The server stopped
  sending the tell's frost.
- **GameTests** (`ArchonRulesGameTest`, mock players from `gametest/TestPlayers`): zero puts a player back and a
  broken pattern keeps them; no third tell inside 20 ticks and the put-back's 20-tick grace; home-and-heal after 200
  empty ticks; a placed block breaks at zero; Iteration One is untouchable for 140 ticks, clears the patterns and
  takes the shell off; phase 4 only when Dissonant; the Hollow retake; the lanes a mask names; the Pod Log's
  pages. The plan's 10,000-tick soak is not written: a GameTest that long holds its batch for minutes, so the
  scheduler's rule is tested directly. Starfall's 65% of clear floor and the Twelve Vents' clear wedges have no
  test.

**Built, the Key and the Recurrence (2026-12-13, #3224, not yet compiled).** The Archon's Key (`ArchonKeyItem`) used
on a Wake Hall pod sets the pods to the Recurrence (`recurrence/pods_set`; the key is spent). The Starseed keeps
starting the run at the Stellar Cannon (#1114), and the chargers now ask for the pods to be set first. The Archon is
`Recurrence.LADDER`'s last rung: the group wakes in the Cold Room's wall pods with no Iteration added, he steps out
again, and the run is won, lost and rewarded there. GameTest: `ArchonKeyGameTest`.

**Classes** (Exile Frontier, `boss/archon/`, each under 600 lines):
- `ArchonEntity`: phases as synced data, the attack scheduler, transitions (Iteration One), the leash, drops and
  Resonance hooks.
- `ArchonCount`: the Count state machine (lamps, Take, put back, his own pattern, Hollow's retake, Dissonant's replay
  buffer of resolved hazards).
- `PatternEntity`: holds a player UUID, position, facing and a `PlayerPattern`. One hit shatters it, or 6 for his.
  Its renderer draws the player's own `PlayerModel` and skin tinted blue-white, or `ArchonModel` for his.
- `FallingStarEntity` (circle, fall, crater), `SealArcEntity` (arc wall segments), `SpentIterationEntity`.
- `TwelfthPodBlock` and its block entity: the casing, which runs the wake cycle, holds the shell in phase 3 and
  drives the cradle arms. It reuses `CryopodBlockEntity`'s timing through a shared `WakeCycle`.
- `ArchonKeyItem`.
- Client: `ArchonModel`, `ArchonAnimations` (built with `Keys`), `SpentIterationModel`, `TwelfthPodRenderer`,
  renderers with glow layers.

**World:** `FoundryBuilder` gains `coldRoom()` and `archonStair()`, built at world creation in Archon's stone (a
`FoundryBarrierBlock` kind) behind the hatch, so the room can't be dug into before the finale. The flag
`boss/hollow_star` opens the hatch through `FoundryBarrierBlock.open`, as `takeSeals` does for the Keeper.

**Recurrence:** the Archon's Key on a Wake Hall pod calls `Recurrence.start`, replacing `/recurrence start`, which
stays for operators. The Archon joins `LADDER` as the last rung. For that stage the group wakes in the Cold Room's
eleven wall pods (`CryoWake.recall`'s cycle, with no Iteration added), because his fight needs his lanes and pods.

**Data:** loot tables (first and repeat), `sounds.json` and OGGs, lang and chat lines, the bestiary entry JSON and its
page in `docs/bestiary.md`, the Pod Log's last entry, Tinkers definitions in Exile Tinkers (Wakesteel, Put Back,
Rewake, the Long Fork tines), the Starforge Plate's upgrade recipe, and a `bosses.csv` ledger row.

**Reused:** `Resonance` (modes, `bossFell`), the built bosses' leash and home-and-heal, `FoundryData` flags, `Keys`,
the Tolling Ring's shown-part mask for lamps, the cryopod's three sounds and cycle, Exile Core's limbs (per-limb
health in a pattern) and Adrenaline.

**Should become shared boss primitives** rather than living here:
1. **Telegraph zones**: a circle, lane, arc or line with a land tick, synced once to clients.
2. **Tell scheduler**: enforces the "two damaging tells per player per 20 ticks" rule and named overlaps.
3. **Boss hit grace**: 10 ticks, 20 after knockback, and 20 after any forced move.
4. **Arena rule**: leash, home-and-heal, placed-block sweep and Hollow seal.
5. **Phase machine**: synced `PHASE`, untargetable transitions, Dissonant's extra phase.
6. **Pose track**: the server reads strike timing and sweep volumes from the same track the client animates.
7. **`PlayerPattern`** (Exile Core): capture and restore position, facing, per-limb health, fire and effects. The
   Rewake modifier, Wakesteel's trait and the Long Fork tines use it too.
8. **Falling star**: for the Echoes, the Hollow Star and Starfall nights.

**GameTests:** a pattern taken at five lamps moves its player back and restores per-limb health at zero, and a broken
one doesn't. His pattern heals him only when unbroken and breaks at exactly 6 hits. A scheduler soak test runs 10,000
ticks per phase against four mock targets: no player gets three damaging tells in 20 ticks, every Starfall wave leaves
65% of the floor clear, and every Twelve Vents leaves the wedges beyond radius 7 clear. With nobody in the room for 200
ticks he goes home and heals. Placed blocks break at zero. Iteration One is untargetable for 140 ticks, sets
`ITERATION` to 1 and clears hazards. Phase 4 starts only when Dissonant, and the Hollow retake happens only when
Hollow. First-kill and repeat drops are as tabled.

**One, four, eight.** Health ×(1 + 0.75 × (players − 1)): ×1, ×3.25, ×6.25. The health budget is about 330 seconds of an
on-band four's full damage: phase 1 35%, phase 2 35%, phase 3 30%. Ring Down stars equal the players in the room (at
least 2; at most 3 in phase 1 and 5 in phase 2), and his pattern takes 3, 6 or 8 hits. Solo, Long Step always targets the one player
and fires half as often. With eight, Seal Arcs come in pairs at 180° and the Spent Iteration cap is 4/5.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Summon: the hatch opens on the Hollow Star; the Echoes are optional.
- Length: 8 to 10 minutes, 3 phases.
- Put-back: position and health, both ways.

The questions as the planning pass left them:

1. **What calls him.** (a) The hatch frosts and opens by itself when the Hollow Star falls and the Echoes stay
   optional (the roster's gate, as written). (b) The three Echo Cores set into the twelfth pod's panel, which makes the
   Echoes required; that changes the roster's gate, so it is Ian's call, and the Echoes plan would need the same change.
2. **Fight length.** The Bosses table has no row for Afterlight. (a) 8-10 minutes and 3 phases as written, between the
   Reach bosses and the finale. (b) Hollow Star length (12-15 minutes, 4 phases), as the true last fight.
3. **What a put-back restores.** (a) Position and health both ways (as written), so healing before zero is wasted
   and damage is returned. (b) Position only, which is simpler to read but drops the five greedy seconds that give
   mastery. (c) Position and health, but only ever upward, which is kinder to healers but makes patterns a free heal.
