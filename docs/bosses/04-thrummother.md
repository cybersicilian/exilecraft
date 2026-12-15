# The Thrummother

**Rung / act / level band:** Act 2 side boss beside the Splinter Matriarch (not a ladder gate; #53 answers), level
band 12-20, fought at level 18. **Fight:** 2 to 3 minutes, 2 phases (Dissonant adds a third). **Status:** slice 1
built, not yet compiled or seen in a game (2026-12-07, `boss/thrummother/`): the dance, charge and double charge,
Thrum, Pipe with guard drones, Fan, the Swarming's coat, reset, loot and a GameTest; the spawn egg wakes her anywhere
and the danced spoke is drawn on the floor. Slice 2 (#2581, 2026-12-07, also uncompiled): the curtain
(`ThrumCurtains`, shown by `ThrumCurtainEntity`) turning, reversing on a pipe, its gaps and a strike's peel, dances kept
2 spokes clear of it, the Fan aimed behind it; the Swarming's honey round band 4 and the curtain standing on spoke 0
(`ThrumFlood`, a state of the dial with honey's slow and no jump until the chamber's wax exists); Dissonant's Cluster
(second curtain, band 3's outer half); Hollow's lean (`ThrumHabits`); the 20-tick big-hit grace; the glow by alpha; and
GameTests 4, 8 and 9. The Royal Chamber (#2580, 2026-12-07, uncompiled): `RoyalChamber` lays the dial, pillars,
pots, dome lights, the Sealed Royal Comb and the south tunnel, built as the deepest room of a Waxen Hollow
(`WaxenHollowFeature`, #53, 2026-12-10, uncompiled; `RoyalChamberFeature` is the bare chamber for `/place`); the Uncapping Knife opens the comb, which hums 60
ticks and lets her out; `ThrumChamber` carries the smoke (dances, stings, darts and the curtain keep out of it; the Fan
puts pots out), the Swarming's covered lights, honeyed wax (her honey and the charge's wall patches), the soft-wax door
(Hollow's can't be broken), the arena blocks' no-mining rule and the wax-over of placed blocks; a reset sends her back
into the comb; GameTests 2, 5 and 6 (`ThrumChamberGameTest`). Block and knife art are vanilla stand-ins. Still to
come: her own sounds, particles and curtain renderer (issues from #2581). The heat ball and Piping (#2651, 2026-12-07,
uncompiled): `ThrumHeat` alternates heat and strike dances in Dissonant's third phase and balls the player nearest the
landing (`ThrumHeatBallEntity`, 4 hits or smoke break it, `thrum_heat` damage never scaled, 27.5% at most), the Fan
waits while a ball is up; a Dissonant kill drops a Queen's Pipe, which sets Piping (`exile_tinkers:piping`) in a
helmet. Model, skin and
clips drafted with ChatGPT and `thrummother_clips.py`.
**Signature verb:** read her dance. The spoke she waggles along and the number of buzzes she makes say where the swarm
will land, a second or more before the landing shows.

## Who it is

We kept bees in the Hollow before the order fell, and the bees kept us honest. After the first Starfall they drank
from flowers that grew over buried shards, and they built their comb to the hum the shards made. Their queen never
swarmed and never died. The hive grew comb over her back until she carried the oldest brood cells, and a shard sits
in that comb and hums with her. She is not cruel. She dances to send her bees, and when you uncap her cell she is
sending them at you.

## Summon and arena

- **Where:** the Royal Chamber, the deepest room of a Waxen Hollow (jungles, the Verdigris Wilds and, for the
  Settling ring, the Heathmoor; Terraria audit F1). Each Hollow has one chamber, 30 blocks under the ground. Over its
  dome lie five honeycomb-lined gallery rooms (moss floors, azalea and heather on them, spore blossoms and amber
  lights overhead), a mouth up to the ground from the south room, and a stair from the west room down to the chamber's
  south tunnel (`WaxenHollow`). Wild hives hang from the gallery ceilings: Waxen bees (`exile:waxen`) everywhere, with
  Verdigris bees (`exile:verdigris`) in the Wilds. Frontier places no hive block itself; each hive is a Complicated
  Bees nest feature named in the Hollow's configured feature (`hives`, `hives_per_room`, `surface`), in the pack's
  datapack with the species and their flowers (`exile_core:bee_flowers/waxen` and `/verdigris`).
- **Summon:** an **Uncapping Knife** (a brass sheet, a stick and a Starglass shard, Act 1 materials), used on the
  **Sealed Royal Comb**, a 3 × 5 block cell set in the chamber's north wall. Uncapping takes 40 ticks of use. Then the
  comb hums for 60 ticks, rising in pitch, and she crawls out over 40 ticks. Players have 100 ticks to get into place.
  She can't be hurt until she is fully out. The comb can't be broken any other way, so no fight starts by accident.
- **Shape:** a round chamber with a 16-block radius (33 across) and a comb dome 14 blocks high at the centre and 8 at
  the wall. The floor is drawn as a **dial**, and the dial is the fight's language:
  - the **dance floor**, a disc of pale royal wax with a radius of 4 at the centre;
  - **bands** marked by glowing propolis rings at radii 4, 8 and 12: band 1 is 0-4, band 2 is 4-8, band 3 is 8-12 and
    band 4 is 12-16;
  - **12 spokes**, dark propolis lines every 30° from the dance floor to the wall, like a clock face. Spoke 0 points
    at the royal comb (north).
  - The ring and spoke lines are glow wax (light 7), so the dial stays readable after the room dims in phase 2.
- **Fixtures:** 6 **comb pillars** (2 × 2, full height) at radius 8 on the odd spokes (1, 3, 5, 7, 9, 11). 3 **smoke
  pots** (wax censers) at radius 10 on spokes 0, 4 and 8. Anyone can light a pot with flint and steel, a fire charge or
  a burning arrow. A lit pot raises a smoke column with a radius of 3 for 300 ticks; once it goes out, its wick takes
  400 ticks to regrow. **Smoke calms every bee but her:** the swarm won't land in it, guards won't dart in it, and the
  curtain parts around it.
- **Arena rule:**
  - **Door.** When she wakes, the 3-wide entry tunnel fills with soft wax. In Standard a player can break it by hand in
    40 ticks: an honest exit. In Hollow it is unbreakable until the fight ends.
  - **Leash.** Her home is the chamber centre, and she never goes past radius 16. If no player is within 24 blocks of
    the centre for 200 ticks, she climbs back into the royal comb and heals to full. The arena then resets (honey,
    pots) after 2400 ticks with nobody in the chamber.
  - **Arena blocks.** Royal wax, comb walls and pillars (tag `exile_frontier:boss_arena`) can't be mined while she
    lives, and her charges pull up short of them, so nothing in the arena breaks.
  - **Placed blocks.** Workers wax over any block placed inside radius 16 during the fight. It cracks visibly at 60
    ticks and breaks at 100 ticks, and the item drops back. A pillar of placed blocks lasts five seconds.
  - **Digging in.** The floor can't be mined, and the swarm can reach anyone in reach of a band.

```
 Top view (north up)              S0 = royal comb, P = pillar (r8, odd spokes), * = smoke pot (r10, spokes 0/4/8)
            S0 *
        P         P              band 4 r12-16  (floods with honey in phase 2)
     *     .---.     *           band 3 r8-12
        P  | D |  P              band 2 r4-8
        P  '---'  P              D = dance floor r0-4
           P   P
```

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Her comb, wax and pillars are
`#exile_frontier:boss_proof` and arena blocks. **At rest** the hive works: drones carry wax along the spokes and patch
the comb, and the royal comb hums. **In the fight** her hum warms the comb and honey drips from the dome in plain
drips with a drip sound, harmless. No drip lands on a ring or spoke line or on a smoke pot, so the dial stays
readable; phase 2's honey flood stays its own attack.

## Model

**Silhouette:** a bloated, long-bodied queen bee with a cathedral of old comb grown over her back and a blue-white
shard in it, a dragging five-segment abdomen, four glassy wings, and elbowed antennae.
**Size at scale 1:** 87 px nose to stinger (5.4 blocks), 26 px across at the widest abdomen segment (1.6 blocks),
42 px to the shard tip (2.6 blocks), and 84 px of wingspan spread (5.25 blocks). Big for Act 2: she fills a third of
the chamber's width when she charges.

Part tree. Sizes are w × h × d in pixels; heights are above the ground (the build converts them to vanilla's y = 24
baseline); z is negative toward the head.

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `thorax` | root | 20 × 18 × 20, from 8 to 26 up | (0, 17, 0) |
| `mantle` | thorax | comb slab 18 × 5 × 16 (26-31 up); upper tier 10 × 4 × 8 (31-35 up) | (0, 26, 0) |
| `royal_cell_l1`, `_l2`, `_r1` | mantle | 4 × 6 × 4 each, hanging from the slab's flanks (two left, one right; asymmetric) | slab edge |
| `shard` | mantle | 4 × 9 × 4, tilted 15° back and left (glow) | (-4, 31, 4) |
| `head` | thorax | 14 × 12 × 10 | (0, 15, -10) |
| `mandible_l`, `_r` | head | 3 × 2 × 5 | head front, ±4 |
| `antenna_l`, `_r` | head | base 1 × 1 × 7, rising forward | head top, ±3 |
| `antenna_tip_l`, `_r` | antenna | 1 × 1 × 8, elbowed 70° down-forward; tip texel glows | end of base |
| `forewing_l`, `_r` | thorax | 34 × 0 × 14 (zero-thick, like vanilla's bee) | (±8, 31, 6) |
| `hindwing_l`, `_r` | thorax | 22 × 0 × 9 | (±8, 30.5, 9) |
| `leg_{front,mid,hind}_{l,r}` | thorax | femur 3 × 8 × 3, angled 40° out | (±9, 8, -6 / 0 / 6) |
| `tibia_*` | femur | 2 × 9 × 2; the hind tibia is 3 × 11 × 2 with a 4 × 4 × 3 pollen load | femur end |
| `abdomen_1` | thorax | 22 × 19 × 12, from 6 to 25 up | (0, 16, 10) |
| `abdomen_2` | abdomen_1 | 26 × 22 × 14 (the bulge), its bottom 1 px off the ground | front face |
| `abdomen_3` | abdomen_2 | 22 × 18 × 12 | front face |
| `abdomen_4` | abdomen_3 | 14 × 12 × 10 | front face |
| `stinger` | abdomen_4 | 2 × 2 × 9 | front face |

- **The abdomen is a chain.** Each segment pivots on the one before it, so the waggle swings all of it and each
  segment turns 1.4 times as far as the one ahead.
- **At rest** the wings sweep back over the abdomen, out past the body and tipped up: forewings yaw 60° back and
  roll 12° up, hindwings 66° and 8°, the forewing over the hindwing (`thrummother_build.WING_REST`). Redone
  2026-12-09 (Ian: "and the wings on the thrummother"): they had hinged at y 26 inside the comb and lain buried in
  it, the left wing crossed the midline, and spreading turned each wing across to the other side, so in flight the
  forewings pointed forward. The hinges moved to the back of the thorax under the comb's rim, the pane lost its
  own bind turn, and `thrummother_clips.wings()` spreads by turning the yaw back to 0 and beats on the roll.
  Swarming holds them up and spread instead of sweeping them down and snapping them back.
- **Texture:** 256 × 128, Box UV, every box at 1/16 texel. No part is scaled.
- **Palette:** Acts 1 to 3 look.
  - chitin: umber `#3B2A1E`, dark bands `#241912`;
  - fuzz and stripes: honey amber `#D9932B`;
  - comb: wax cream `#EBD9A0` and comb gold `#C8A24A`;
  - wings: pale glass `#E8F0F4` at alpha cutout, veins drawn in umber;
  - shard: Starglass pale gold at the base.
- **Glow layer** (`thrummother_glow.png`): the shard's top 5 px, a 2 px stripe across the top of each abdomen
  segment, and the antenna tips, all in Resonance blue-white `#CFE6FF`. The renderer drives the layer's alpha from
  synced state: 0.35 at rest, 1.0 on each buzz (6 ticks), and up to 1.0 over a Thrum's charge. In Dissonant, a
  heat-ball dance tints the stripes orange `#FF8A2A` instead, so a different colour means a different attack.
- **Multipart:** yes, for hitboxes only; there is one model. Three NeoForge `PartEntity` hitboxes follow the
  abdomen chain's yaw each tick:
  - `body`: the head and thorax, 2.0 × 2.25 (the main entity);
  - `abdomen_front`: segments 1 and 2, 1.6 × 1.5, centred 1.6 blocks behind the thorax;
  - `abdomen_rear`: segments 3 and 4, 1.4 × 1.2, centred 2.9 blocks behind.

  One square vanilla box can't cover a 5.4-block body that swings, so hits would land on empty air or miss a drawn
  abdomen. The wings are glassy and have no hitbox; that is said in the bestiary.
- **Guard drone** (add): body 6 × 6 × 8, abdomen 5 × 5 × 6, stinger 1 × 1 × 2, head 4 × 4 × 3, a wax plate 4 × 1 × 5
  on the back, wings 7 × 0 × 4, and legs as 3 × 2 × 0 planes. 64 × 32 sheet. About 1.1 blocks long, hitbox
  0.8 × 0.7.
- **Swarm bee** (used by the cloud): a 2 × 2 × 3 box with 2 × 0 × 2 wings, instanced 24 times per cloud.
- **The curtain** is drawn as a stack of 1-block translucent boxes with an animated 16 × 16 swarm texture (block
  texel density, so no mixels), plus 40 instanced swarm bees crawling its faces.

```
 Side view (head left)          shard
                                 /\
                     __mantle___/  \___
             antenna/  |cells|  comb   \___
              \__  [ head ][  thorax  ][ ab1 ][  ab2  ][ab3][a4]--stinger
                 '-  mand   /|\ /|\ /|\   (ab2 nearly drags)
```

## Animations

Entity events are numbered per entity class, so these ids from 70 up don't clash with other bosses' 70s. Looping
states come from one synced `STATE` int.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | client loop | 40 | Wings fold and twitch; the abdomen pumps (segment 2 slides 0.5 px); the antennae sweep ±10° |
| walk | limb swing | - | Legs in tripod gait (front and hind of one side with the middle of the other); the abdomen drags with a ±4° sway |
| stagger | event 81 | 12 | A leg breaks off at the knee: she flinches down onto the side that gave, wings flaring (#3093) |
| fly | `STATE` = FLYING or CHARGING | loop | Wings blur: zRot ±40° every 2 ticks; legs tuck 30° |
| dance_turn | event 70 | 10 (P2: 8) | The body yaws to the dance spoke; the antennae point down it |
| buzz | event 71, once per buzz | 8 (P2: 6) | The abdomen chain swings left then right (±25° at segment 4); the stripes flash; wings shiver |
| launch | event 72 | 12 | The mantle cells lift 1 px; the swarm pours out of the comb |
| charge_windup | event 73 | 30 | She rises 16 px, the abdomen curls under (segment 1 xRot +30°), the head lowers 15°, the wings blur |
| charge_turn | event 74 | 20 | She brakes with her legs splayed, the abdomen swings wide and the body yaws round to face the centre; the wings stay blurred |
| thrum | event 75 | 30 | Wings press flat; the thorax jitters ±0.5 px every 2 ticks; the shard's glow ramps up |
| pipe | event 76 | 20 | The head lifts 25°, the antennae lie back, the thorax shudders once |
| fan | event 77 | 40 wind-up + 60 | The legs plant and the wings spread flat; slow sweeps of ±60° every 6 ticks |
| swarming | event 78 | 100 | She rears onto her hind legs with the abdomen raised; the royal cells crack (hidden at tick 40); the wings spread; she is coated in bees |
| hurt | vanilla 2 | 10 | A red flash and a 3° flinch |
| death | vanilla 3 | 60 | She settles; the wings droop; the abdomen segments slide 2 px into each other; the shard dims to 0 |

## Attacks

Damage is a share of an on-band player's health at level 18, Standard. No single hit exceeds 30%. After any hit of 20%
or more, you get 20 ticks of grace against every other hit of 20% or more (lingering swarm and guard stings still
count, so grace is never a free pass).

**The sequencer rule.** She runs one telegraphed attack at a time. In phase 2 the curtain runs underneath at all
times, at a steady, visible speed. A new tell never starts until the last attack has landed and 20 ticks have passed.

### Phase 1: the hive defends (100% to 50%)

The loop: dance, charge, dance, then Thrum if someone has been hugging her, otherwise another dance. A pipe slots in
between attacks every 400 ticks while guards are under the cap.

| Attack | Tell (see, hear, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Waggle run** (the verb) | She walks to the dance floor and turns to a spoke (10 ticks, rising chirp). She waggles along it once per buzz: n buzzes (1-4) of 8 ticks each, each a sharp countable buzz and a stripe flash. Then a 12-tick return loop. The swarm boils out of her mantle, and the landing circle shimmers gold for 20 ticks before the landing. Total 42 + 8n ticks: 50 to 74. | The swarm lands in a circle with a radius of 3.5 on that spoke, centred in band n (2, 6, 10 or 14 blocks out), and lingers 40 ticks. Then it flies back along the same line. | Read the spoke and count the buzzes, and you're clear before the shimmer starts. If you only react to the shimmer, 20 ticks is enough to walk out from the middle. Smoke cells are never chosen. She stays on the dance floor from the turn until the swarm flies back, so a player who has read where it lands can stand at her and hit her the whole time: this is where good groups gain time (leave before the Thrum's 40 ticks). | 25% on landing, 5%/s while lingering, 10% for touching it in flight |
| **Charge** | She lifts and faces one player (30 ticks, rising wing whine). A 3-wide lane of wax dust scrapes along the floor to the wall, or to the first pillar in its way, and stays fixed for the whole wind-up. | She charges the lane at 1.2 blocks/tick and pulls up at its end without touching the wall or pillar. Where the lane ends at the wall, a 3 × 3 honey patch bleeds from the comb and stays all fight. She wheels round for 20 ticks (no extra damage taken) and flies back to the dance floor. | Step out of the lane, which never moves. The charge is a dodge, not an opening: her damage windows are the dances. | 30%, with knockback 1.5 blocks sideways out of the lane (never into the wall) |
| **Thrum** | Only when a player has stayed within 6 blocks of her for 40 ticks, and at most once per 160 ticks. Her wings press flat and the shard brightens; wax dust jumps in a ring at radius 6 (30 ticks, a deep building drone). | A pulse inside radius 6 pushes everyone out to radius 8. | Walk out (6.5 blocks in 30 ticks at walking speed), or don't camp her. | 15% |
| **Pipe** (adds) | She stops and pipes, a high warbling toot (20 ticks). Two wall cells on the spokes nearest the farthest player crack at the same moment. | 2 guard drones come out (cap 4). | Kill them; one or two hits each. Smoke stops their darts. | see Adds |

**Arena drift in phase 1:** each charge that reaches the wall adds a honey patch there; a charge that ends at a pillar
adds nothing. By 50% a typical fight has 2 or 3 honey patches. Honey floor works like vanilla honey blocks: slow, and
no jump.

**Transition (at 50%): the Swarming.** 100 ticks, during which her coat of bees takes no damage (the boss bar
flashes). The timeline is under "The memorable moment". After it, band 4 is honey, the room is dim, and the curtain
stands on spoke 0.

### Phase 2: the swarm leaves the hive (50% to 0%)

The loop: dance, double charge, dance, fan, then Thrum if triggered. A pipe comes once per curtain revolution (every
480 ticks).

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **The curtain** (constant) | A floor-to-dome wall of bees, 3 blocks thick, from radius 4 to the wall. You hear it at its own position (a loud swarm drone), so it is never silent behind you. It turns 30° (one spoke) every 40 ticks, clockwise. One 3-wide gap glows gold where the bees thin, in band 2 or band 3; the gap's next position glows 40 ticks before it moves. | Touching it pushes you out the side it has already passed. Smoke columns part it, which makes a second gap. | Move ahead of it (its tip moves 3.1 blocks/s at radius 12, slower than walking at 4.3), go through the gap, or light a pot in its path. The dance floor (radius 0-4) is always clear of it, but she is there. | 20% |
| **Waggle run** | As in phase 1 but faster: turn 8 ticks, buzzes of 6 ticks, return 10, shimmer 20. Total 38 + 6n ticks: 44 to 62. | The strike peels off the curtain, which **opens a gap at that band** for 60 ticks. It never lands within 2 spokes of where the curtain will be at landing. | As in phase 1. The peel is also an exit through the curtain. | 25%, 5%/s, 10% |
| **Double charge** | As in phase 1. At the end of the first lane she wheels round for 20 ticks while a new lane scrapes out, then charges again. | Two lanes. After the second she wheels round and flies back to the dance floor, with no opening. She passes through her own curtain. | Clear the first lane, then watch the second scrape. | 30% each |
| **Fan** | She plants on the dance floor and spreads her wings flat; dust blows outward in a 90° cone on the floor (40 ticks, a rising whoosh). | Wind for 60 ticks out to 14 blocks: a push of 0.15 blocks/tick away from her. It puts out lit pots in the cone. Honey holds you, so the wind stops moving anyone standing in honey. She only fans toward the 2 to 4 spokes the curtain has just left, so nothing can blow you into it. | Leave the cone, get behind a pillar (the wind is blocked behind it), or walk against it (walking beats the push). She prefers cones with lit pots, so put pots where she won't fan. | 0 |
| **Thrum** | As in phase 1, with radius 7. | A pulse that pushes out to radius 9. | As in phase 1. | 18% |
| **Pipe** | As in phase 1. The curtain also stalls for 20 ticks, then turns the other way. | 1 guard (cap 3), and the curtain reverses direction. | Re-plan your route when you hear the toot. | - |

## The memorable moment

**The Swarming, at half health.** This 100-tick scene turns the room inside out:

| Ticks | What happens |
| --- | --- |
| 0-20 | She rears up and pipes, the loudest sound in the fight, and her coat of bees covers her. |
| 20-60 | The royal cells on her back crack, and the whole swarm boils out of her mantle into the dome. The comb ceiling's light blocks are covered and drop from light 12 to light 4. The room goes from amber-bright to dim, lit by the glowing dial, her shard and the swarm's glints. |
| 30-90 | The royal comb behind spoke 0 splits and honey pours out around band 4 in both directions, one spoke per 10 ticks each way. The two fronts meet at spoke 6 at tick 90. Anyone in band 4 is slowed, not hurt. |
| 80-100 | Bees rain down on spoke 0 for 20 ticks, and the curtain stands there. Anyone inside it is pushed out with no damage. |
| 100 | The curtain starts to turn. |

Built from blocks the arena already owns:
- honey: royal wax swapped for honeyed wax, a ring front placed by the boss each tick;
- the dimming: a covered state on the light comb;
- the curtain: its own entity.

Nothing is random: the same timeline plays in every fight, so a group that dies to it once knows to stand in band 2
or band 3 on spoke 6 next time.

## Difficulty and fairness

- **A first attempt:** four on-band players who don't count buzzes react only to the 20-tick shimmer and get clipped
  at the circle's edge. They take charges while they look at the swarm, and they ignore the pots. Phase 1 usually
  costs one player. In phase 2 the group splits around the curtain, and someone ends up in band 4 honey as the
  curtain comes. They can't outrun it in honey (1.7 blocks/s against 3.1), take 20%, and then take a strike or a
  charge. The usual wipe is during the second curtain revolution.
- **Mastery:** players call the dance at the turn ("spoke 4, three"), so they move about 60 ticks early, and the
  melee players spend the dance at her side hitting her while the swarm lands where the dance said. They bait charges
  into pillars or toward the wall away from their route, so the honey lands where nobody needs to walk. A ranged
  player lights pots with burning arrows ahead of the curtain. A practised group finishes in about 2:00 and
  takes under half the damage of a first try.
- **Why each death is the player's:**
  - every attack has its own tell, and the same tell always means the same attack;
  - the landing is shown twice, at the dance and in the shimmer;
  - the charge lane is drawn and never moves;
  - honey only slows and is always visible;
  - the curtain moves at a fixed, heard speed;
  - wind can't move you while you stand in honey, and is never aimed at the curtain's side;
  - no single hit is over 30%;
  - knockback gives 20 ticks of grace.
- **The hardest combination:** Dissonant phase 3, with you on the dry band between two curtains. A heat-ball dance
  points at you while a second strike cell is shimmering beside you. **The way out:** the strike peels a gap in the
  nearer curtain (it always opens at the strike's band), and a lit pot breaks the ball, or one hit each from three
  allies. The sequencer never fans while a ball is active. The worst stack that is actually possible (curtain 20%,
  then strike 25% after the grace window, then lingering) is about 55%, not a death from full.

## Adds

- **Guard drones.**
  - They come from cracked wall cells after a pipe, health 10 (pre-level), and chase the nearest player at 0.6
    blocks/tick.
  - **Dart:** 12 ticks of tell (the drone rears back and its buzz pitch rises), then a straight 5-block dart at
    0.6 blocks/tick for 8%. Then it hovers for 30 ticks, open to a hit.
  - They won't dart inside smoke.
  - Cap: 4 in phase 1 and 3 in phase 2 for four players; 2 solo, 6 for eight.
  - They die with her and drop nothing. They give ranged and caster players a job, and they keep the far side of the
    dial from being a free spot.
- **Workers** are particles only: they crawl over placed blocks to show the wax-over. They have no hitbox.

## Finisher: Heat Ball (built 2026-12-13, #3093; not compiled)

`ThrumFinisher` (`docs/bosses/finishers.md`, rung 4). On a spent player before her she pipes and sends the swarm; it
balls them where they hang and buzzes until it cooks them. The ball is the Dissonant heat ball's own entity, drawn
round the held player. She dances the ball's count while it cooks, so any player's blow on her through the hold throws
the count and the swarm scatters; three blows on the ball break it too, which the held player can land from inside.
She balls nobody under her coat of bees, in her cluster, on the wing, mid-dance, mid-charge or with a heat ball already
up. It borrows `pipe`, `launch`, `buzz_fast` and `dance_turn` until her model's next pass gives her finisher clips.

## Resonance modes

- **Dissonant, phase 3 at 25%: the Cluster.**
  - She pipes. Bees rain on the spoke opposite the curtain for 40 ticks, and a **second curtain** stands there. Both
    turn together, each with its own gap.
  - Band 3's outer half (radius 10-12) floods, so the dry floor is radius 0-10.
  - **Heat ball**, a new dance: the stripes glow orange and the buzz has a low sizzle. Heat-ball dances alternate with
    strike dances. The swarm balls the player nearest the end of the run (the dance still points at them).
    - The ball's heat ramps from 3% to 8% per second over 100 ticks, then it falls apart.
    - The victim moves at 80% speed and can still fight.
    - It breaks on 4 hits from anyone (melee or arrows; its hitbox is a 1.2-block sphere around the victim) or when
      the victim steps into smoke. One ball at a time; it does at most about 27% in all.
  - Adrenaline's burst dodge passes through a curtain unhurt.
  - **Modifier drop:** **Piping** (Tinkers armor, helmet slot). When you drop below 25% health, hostile non-boss mobs
    within 8 blocks freeze for 40 ticks, once per 60 seconds. It's the queen's pipe that stills the hive. Dissonant
    kills only.
- **Hollow counter: "Dodge the same way twice and she dances where you dodge to."** For each player, it tracks
  whether they left the last two strike circles clockwise or counter-clockwise along the band. After two exits the
  same way, her next dance at that player aims one spoke further that way. The dance still shows the true landing.
  The arena door seals until the fight ends.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| **Royal Comb** (core) | One per player present | One per kill |
| **Amberwax** (Tinkers binding and armor plating) | 6-9 | 3-5 |
| Propolis (a reagent for the #54 bee system) | 4-8 | 4-8 |
| **Royal Stinger** (trophy part, dagger blade, Amberwax) | Yes | 10% |
| One Apotheosis gem, rolled at level 18 (uncommon; rare chance near the band top) | Yes | Yes |
| Beads | 2 topaz beads | 60 garnet beads |
| Exile Core character XP | Granted on the kill, as for the other bosses | Same |
| Piping modifier (Dissonant) | 1 | 1 |

- **Royal Comb:** it gates the wooden apiary recipe (queen breeding). Placed in a skep, it opens the Ledger's Breeding
  page and gives the first royal jelly. The kill sets the `boss/thrummother` world flag.
- **Amberwax trait: Waggle.** A hit marks the target for 8 seconds, and every player within 32 blocks sees the mark
  as an outline through walls. Its one role is pointing a target out to the group, and the trait changes no damage.
  Check it against `docs/progression/material-roles.md` before adding it.

## Sound

All under `exile_frontier:entity.thrummother.*` unless noted.
- `hum`: a looping 110 Hz drone with a wax rattle; she always hums.
- `turn`: a short rising chirp as she faces a spoke.
- `buzz`: one sharp buzz per waggle, the same pitch each time, so it can be counted.
- `buzz_heat`: the heat-ball version, lower and sizzling.
- `launch`: the swarm boiling up, like a roar.
- `land`: a hiss and a thick hum.
- `charge_windup`: a whine that rises over 30 ticks.
- `charge`: a doppler buzz.
- `charge_turn`: a scrape of claws on wax as she brakes and wheels round.
- `thrum_charge`: a deep build-up.
- `thrum`: a low boom with comb rattling.
- `pipe`: the queen's toot, high and warbling.
- `fan_windup`, `fan`: a whoosh, then steady wind.
- `swarming`: a long pipe over pouring honey.
- `curtain`: a loud swarm drone, played at the curtain's own position.
- `curtain_reverse`: a stall, then a pitch drop.
- `heat_ball`: a rising sizzle.
- `hurt`, `death` (a deflating whine and cracking comb).
- `uncap`: the knife in wax.
- `royal_comb_wake`: a 60-tick rising hum.
- Guards: `exile_frontier:entity.guard_drone.buzz`, `.dart_windup`.

## Build plan

- **Classes**, in a new `boss/thrummother/` package so no one file grows past what it needs:
  - `ThrummotherEntity`: phases, `STATE` and `DANCE` synced data (bearing 0-11, buzzes 1-4, kind), the attack loop,
    and its Resonance hooks;
  - `ThrummotherPart`: the `PartEntity` hitboxes;
  - `ThrumSwarmEntity`: the strike cloud and the heat ball;
  - `ThrumCurtainEntity`: anchored at the arena centre, with a render box the size of the arena so it renders even
    when she is off screen. Its angle, direction and gap are synced.
  - `GuardDroneEntity`;
  - `UncappingKnifeItem`, `SealedRoyalCombBlock`, `SmokePotBlock`, `RoyalWaxBlock` (the arena blocks and their
    honeyed and covered states);
  - client: `ThrummotherModel`, `ThrummotherAnimations` (using `Keys` from `claude/frontier-art-14`),
    `ThrummotherRenderer` with its glow layer, `GuardDroneModel`, `SwarmRenderer`, `CurtainRenderer`.
- **Data:**
  - the bestiary entry `exile/bestiary/thrummother.json` (kind boss, act 2, level 18, habitat the Waxen Hollow,
    weaknesses ranged and fire, resistances poison; stages as in `gale_orrery.json`);
  - the loot table `entities/thrummother`;
  - an entry in `c:bosses`;
  - `sounds.json`, lang entries, and the Royal Chamber structure template;
  - `exile_frontier:boss_arena`.
  - Amberwax, Waggle and Piping are Exile Tinkers rows (#52).
- **Reused as built:** the `PHASE` synced int, `ServerBossEvent`, `Resonance.dissonant/hollow/bossFell`,
  `FoundryData` flags, and the home-and-heal leash pattern from `FoundryKeeperEntity` and `SlagRegentEntity`.
- **Shared boss primitives** for `boss/common/`, instead of living in this class:
  - `BossArena`: centre, radius, leash, reset timer, door seal (soft or Hollow), the no-mining rule for arena blocks,
    and wax-over of placed blocks;
  - `GroundTelegraph`: circle, lane and cone shimmers with a tick countdown, sent as particles;
  - `BossSequencer`: one telegraph lane, minimum gaps, and slot conditions;
  - `BossScaling`: health ×(1 + 0.75 × (players − 1)) / 3.25 from a base tuned for four, plus add caps per group
    size;
  - `MultipartHitbox`: parts that follow a model chain's yaw;
  - `SweepHazard`: a rotating arm with gaps, a direction and a reverse;
  - `HabitTracker`: a per-player record of the habits Hollow counters read.
  The Ring, Regent, Keeper and Orrery could move onto these later.
- **Numbers (first draft, set in playtest):**
  - Health: solo base 160, so 520 for four players at Standard (x3.25) and 1,000 for eight through `BossScaling`; the
    four-player figure sits between the Ring's old 320 and the Keeper (900).
  - For six or more players, a dance splits the swarm into two strikes, one run after the other.
  - Armor 4.
  - The rest stays as in the tables.
- **GameTests:**
  1. A dance with bearing b and n buzzes lands its circle at spoke b, 4n − 2 blocks out, exactly 42 + 8n ticks after
     `dance_turn` (phase 2: 38 + 6n).
  2. A strike never targets a cell inside smoke, or within 2 spokes of the curtain's position at landing.
  3. A charge lane is fixed at wind-up start, ends at the wall or the first pillar, breaks no block, and is followed
     by a 20-tick turn with no damage multiplier.
  4. The curtain turns 30° per 40 ticks, reverses on a pipe, parts at smoke, and opens a gap where a strike peeled.
  5. Fan wind doesn't move a player on honeyed wax, and its cone never contains the curtain.
  6. A placed block breaks at 100 ticks and drops its item.
  7. Leaving radius 24 for 200 ticks resets her to full health.
  8. Dissonant reaches phase 3 at 25% with two curtains; Hollow shifts the next dance after two same-side exits and
     keeps the door sealed.
  9. No player takes two hits of 20% or more within 20 ticks.
- **Bestiary page:** a sketch of the dial with one dance drawn on it (spoke and buzz count), so the Ledger teaches
  the verb.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Third movement: Thrum is a push with no stun.
- Material: Amberwax with Waggle.
- Summon: the Uncapping Knife. Row: optional side rung at Act 2, with its core and gate (ladder-wide).

The questions as the planning pass left them:

1. **The draft's third movement.** #53's third movement was a pulse that stuns anyone who isn't moving. It is cut
   here: "keep moving" is already the Gale Orrery's Hollow counter, and a stun breaks the no-stun-lock rule. Options:
   (a) as planned, with Thrum as a push and no stun; (b) bring back a short slow (not a stun) on standing players in
   Dissonant only; (c) drop Thrum and give phase 1 a fourth dance variant.
2. **Her Tinkers material.** #53 offers Chitin or Amberwax. Options: (a) Amberwax binding and armor with Waggle
   (marks targets for the group), as planned; (b) Chitin heads with a trait still to find; (c) both, Chitin armor
   and Amberwax binding, if the materials table wants two Act 2 rows.
3. **The summon.** The roster says you build the thing that calls a boss, and #53 says break or offer at the royal
   comb. Options: (a) the crafted Uncapping Knife, as planned; (b) an offering, a bottle of honey with a Resonant
   shard set into the comb; (c) both, with the knife for a fight now and the offering to wake her at dusk.
