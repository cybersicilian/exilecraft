# The Gleam Consort

**Rung / act / level band:** Act 9 (hardmode, after the Ender Dragon's Second Starfall; beside the second wave),
levels 75 to 85, diamond beads. **Fight:** 4:00 target (3 to 5 min), 2 phases (Dissonant adds a third at 25%).
**Status:** drafted (#55; acts and islands settled in its comment of 28 Nov 2026).
**Signature verb:** cut your friend out. It swallows one of you whole, and the rest carve the captive out of its
glaze before it digests them; cut them out fast and the Consort cracks open.

## Who it is

When the stars fell the first time, a little of their light caught in the ender slime of the outer islands and
set on it like glaze. We called what grew there the Consort, because it went looking for the Regent under the
overworld islands and never found it, and kept whatever it found instead. It slept while the sky was sealed. Now
the light is coming down again, and it is awake and wants company. It means no harm. It means to keep you.

## Summon and arena

- **Where:** an ender slime island in the outer End (Tinkers' ender islands, placed by world generation from Act
  8). Frontier adds only the boss, the summon and the drops (#55's one-mod rule).
- **Summon:** the **Glazed Crown**, crafted from 4 congealed sky slime (the Ooze Regent's drop), 4 ender slime
  crystal and 1 Act 8 optics lens (the CelesTech fork's lens, id once its code is in the repo). Use it on ender
  slime grass. It needs the hardmode flag (the Dragon's death). Before that it says "The stars aren't falling
  yet." It also checks that at least 70% of the floor within 16 blocks is solid. If not: "There isn't room for it
  here."
- **Arena:** a disc of radius 16 (33 across) centred on the crown, and 24 blocks of air above it. The crown sinks
  into a 5×5 gel bed at the centre. The Consort rises out of the bed over 60 ticks, with the boss bar filling.
- **Arena rule, the rim:** when the fight starts, a **gleam rim** rises at radius 16, 3 blocks high. It is a
  temporary block that bounces like a slime block, can't be broken during the fight and reverts when the fight
  ends. Any gap in the floor inside the rim fills with temporary **gleam glaze** floor for the fight. The arena
  records every block it changes and puts them all back on death, reset or unload (shared primitive, below).
- **The void:** a player who falls below the floor −8 within 24 blocks of the centre is caught ("it won't let
  you go"). The catch puts them 1 block inside the nearest rim point, deals 15% and gives a 40-tick grace. Nobody
  dies to the void in this fight.
- **Pillaring and building:** any block placed inside the rim glazes over, with a white shimmer that shows at once.
  100 ticks later the Consort spits it out as an item at the placer's feet, so nothing is lost and nothing stays.
- **Digging in:** a broken floor block refills with glaze after 60 ticks and pushes up whoever stands in the
  hole. Anyone below the floor −3 for 60 ticks is lifted out the same way.
- **Flying** (Act 5 wings) is fair play. Aimed attacks (fans, the lance, blink bursts) aim in 3D. Anyone more
  than 20 blocks above the floor for 100 ticks becomes the next blink burst's target.
- **Leash:** the Consort never leaves the rim. If it is pushed past radius 14, it blinks to the bed. If no living
  player is within 24 blocks for 400 ticks, it settles into the bed and heals 2% per second to full. After 200
  more ticks the rim sinks, the arena is restored and the crown drops back on the bed. **Hollow** seals the arena:
  the rim rises to 6 blocks and stays up until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The rim, glaze and bed are fight blocks the
arena records and puts back. **At rest** it settles in its gel bed at the centre, veil drifting. **In the fight** the
ender slime grass dims in a ring of 3 round it, a shimmer of glaze over the ground; look only, the ground unchanged.

## Model

**Silhouette:** a 4-block cube of translucent violet ender gel that hovers 1.5 blocks up. A cracked white-enamel
veil of eight plates sits over its top and shoulders, with crystal spikes on the crown. A prism core spins inside,
lit blue-white, and the bare lower third of the gel is clear enough to show anyone it has swallowed.

- **Size:** 4.0 wide × 4.8 tall (64 px of gel plus 3 px of plates plus up to 10 px of spikes), hovering 1.5
  blocks. Drips hang 12 px under the body. **Hitbox** 4.0 × 4.8, the gel and veil exactly. Scale 1, so 1 px is
  1/16 block everywhere. No part is scaled.
- **Two models, as vanilla's slime is built:** an opaque body model (veil, core, eyes, mouth) and a translucent
  gel layer model (gel and drips) drawn as a render layer, like `SlimeOuterLayer`. Typed `HierarchicalModel`s.

Part tree (vanilla convention: root at the feet, y negative is up; sizes in px as w × h × d):

```
root
└ body                 offset (0, 24, 0)             no boxes; hover is entity Y
  ├ [gel layer] gel    box (-32,-64,-32) 64×64×64     translucent violet
  │   └ drips          (-20,0,-12) 6×8×6, (10,0,6) 6×10×6, (-4,0,14) 4×12×4, (14,0,-20) 4×6×4
  ├ core               offset (0,-34,0), rot (45°,0,45°)   box (-7,-7,-7) 14×14×14        glow
  │   └ core_ring      four bars: 22×2×2 at z=-11 and z=9; 2×2×18 at x=-11 and x=9      chrome
  ├ eyes               offset (0,-44,-26)   two boxes 6×10×2 at x=-13 and x=7 (2×2 glint each, glow)
  ├ mouth              offset (0,-22,-27)   box (-12,-4,-1) 24×8×2   dark seam; slides to z=-31 to gape
  └ veil               offset (0,-64,0)   (top face of the gel)
      ├ plate_ne/nw/se/sw  pivot (0,0,0); each 28×3×28, set 2 px off centre (4 px cross-shaped crack)
      ├ plate_left     pivot (-33,0,0)   box (-3,0,-28) 3×40×56   hangs from the top edge
      ├ plate_right    pivot (33,0,0)    box (0,0,-28) 3×40×56
      ├ plate_back     pivot (0,0,33)    box (-28,0,0) 56×40×3
      ├ door_left      pivot (-30,0,-33) box (0,0,-3) 28×40×3    hinged on its outer vertical edge
      ├ door_right     pivot (30,0,-33)  box (-28,0,-3) 28×40×3   4 px seam between the doors
      └ spikes         centre (-4,-13,-4) 8×10×8; corners 4×6×4 at (±22,-9,±22)              glow
```

The side plates and doors cover the top 40 px of the gel and leave the lowest 24 px bare: the clear skirt.

```
 side view (1 char ≈ 4 px)
        ▲▲              spikes (glow)
   ═══════════════      top plates, 3 px
   ║ ░░░░░░░░░░░ ║      side plates / doors, 40 px
   ║ ░ ◆core░ ●● ║      eyes face front (right)
   ║ ░░░░░░░░ ▬▬ ║      mouth seam
     ░░░░░░░░░░░        clear skirt, 24 px (captive shows here)
      ¦   ¦  ¦          drips
   ~~~ 1.5 blocks ~~~   hover
```

- **Texture sheet:** 256 × 256. The gel's box UV takes 256 × 128, and the veil, core, eyes and ring fill the
  lower half. A second 256 × 256 glow texture holds the emissive pixels only. A P2 variant of the gel texture is
  clearer, with less violet.
- **Palette (Acts 8 to 9: enamel white, chrome, deep-space violet, optics):** gel #2A1A4A to #5B3A8C at about 70%
  alpha. Enamel #EDEBF2, shaded #C9C6D6. Chrome edges #9EA3B0 with #E6E9EF highlights. Glow is Resonance's soft
  blue-white (#DDEBFF, core #F4F8FF), because the starlight it eats is Resonance.
- **Glow layer:** the core, the spikes, the eye glints and the crack lines along the plate edges.
- **Not multipart:** one hierarchy moves fine. The Dissonant split spawns two half-size entities, each with its
  own half model (`consort_half`: gel 32³, top plates 14×2×14, side plates 2×20×28, doors 14×20×2, core 8³,
  centre spike 4×6×4; hitbox 2.0 × 2.5). The half has its own boxes, not a scaled copy.

## Animations

Server-driven: entity events from 70 (this entity's own id space, as the Keeper uses 71 and 72), plus the synced
`STATE` value for loops.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| glide (drift) | STATE DRIFT (loop) | 60 | Body bobs 1 px, core spins 6°/tick, top plates breathe 0.5 px |
| fan_charge | event 70 | 25 | Doors and the front of the top plates lift 4 px and tilt 15° toward the target. Spikes brighten |
| fan_release | event 71 | 6 | Body recoils 2 px back |
| rise | event 72 | 20 | Drips swing down, side plates fold 20° in |
| plunge_drop | event 73 | 6 | Plates fold flat, drips flick up |
| land | event 74 | 12 | Side plates splay 25° and settle. Body drops 2 px and recovers |
| swallow_tell | event 75 | 30 | Doors swing 70° open on their hinges, mouth slides 4 px forward, eyes rise 2 px |
| gulp | event 76 | 10 | Doors slam shut, body lurches 3 px forward |
| burdened | STATE BURDENED (loop) | 40 | Doors stand 35° open (the cradle). Crack glow pulses in time with the captive's breath |
| shatter | event 77 | 60 | All eight plates swing 45 to 80° open, spikes droop 10°, core drops 4 px and flickers |
| spit | event 78 | 10 | Doors fly open, body heaves 4 px back |
| blink_out / blink_in | events 79 / 80 | 15 / 8 | Plates fold tight, core dims (glow alpha in synced data) / plates spring out |
| lance_charge | event 81 | 35 | Spikes swing 30° out, core rises 6 px toward the top crack |
| lance | STATE LANCE | 40 | Locked pose. The server turns yaw through the sweep |
| veil | STATE VEIL | 160 | The eight plates slide out 40 px along their arms and turn flat into a star about 9.5 blocks across. Spikes rise 8 px |
| split | event 82 (Dissonant) | 100 | The cross crack opens. Left and right halves part 8 px, then the entity is replaced by two halves |
| death | event 3, then 60 | 60 | Plates drop one at a time, gel sinks to the floor, core hangs in the air and goes dark |

## Attacks

Damage is a share of an on-band Act 9 player's health with on-band armour, set as flat numbers at the first
playtest (no damage scales with max health). **The lock cue** is the same everywhere: every tell has a rising
glass chime, and when the chime cuts off, the attack is committed and can no longer track you. **The scheduler** keeps
it fair: at most one *major* (plunge, swallow, lance) and one *minor* (fan, blink burst, starfall) at a time. A
minor never lands within 15 ticks of a major landing, so nobody needs two dodges inside 15 ticks. Ground marks
never cover more than 70% of the floor at once.

**Target choice:** plunges go to whoever has been farthest from the Consort over the last 100 ticks, and swallows
go to the nearest player. Range gets plunged on, melee gets swallowed, and nobody is safe by role.

### Phase 1, "Courtship" (100% to 50%, about 110 s)

It drifts at 0.12 blocks/tick, hovering 1.5 blocks. Touching it deals 10% with a soft push (at most once per 20
ticks per player). Majors come every 200 ticks, alternating plunge and swallow. Minors come every 80 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Shard fan** (minor) | Front plates lift and glow, rising chime. 25 ticks, aim locks at tick 15 | 5 crystal shards (4×4×12 px, hitbox 0.3) in a 60° fan at the target, 0.9 blocks/tick, range 20 | Step into a lane gap (1.2 blocks wide at 8 blocks out), or out of the 60° arc. Far players get more time | 12%, at most one shard per fan per player |
| **Blink burst** (minor) | A translucent **echo** of the Consort, box for box, appears at its destination with an ender whoom there. 20 ticks | It blinks to the echo and throws 8 shards outward at 45° steps | Leave the echo's spokes. The gaps are 3 blocks wide at 4 blocks out | 10% |
| **Plunge** (major) | Rises to 10 blocks over 20 ticks. A white ring of radius 4 on the floor follows the target at 0.15 blocks/tick (slower than walking) for 30 ticks, then locks violet with the chime cut for 15 ticks | Drops in 6 ticks onto the ring. It leaves 4 gel puddles (2×2, 40% slow, 100 ticks) around the ring's edge | Walk steadily away so you sit at the ring's trailing edge, then step out during the 15-tick lock (about 2 blocks) | 35% in the ring, with an upward knock and 20 ticks of grace after |
| **Swallow** (major, the verb) | It settles to the floor. Doors swing open, the mouth gapes, and a strip 4 wide × 7 long shimmers on the floor ahead, with an inhaling hum. 30 ticks, facing locks at tick 20 | It lunges 7 blocks in 6 ticks. The nearest player in the strip is **swallowed**. Anyone else it hits takes contact damage and is pushed sideways | Step 2 to 4 blocks sideways out of the strip. Or stand in it on purpose (see mastery) | 0 on the grab |
| **Digest** (while burdened) | The captive shows in the clear skirt behind the 35°-open doors. The crack glow pulses. A 160-tick timer runs as the doors' crack light dims step by step | The captive takes 3%/s and is shielded from every other attack. The Consort sinks to the floor and can't blink or plunge. It turns 2°/tick to face whoever damages the cradle most and fans them every 60 ticks. Hits from outside the front 120° take 75% less | Get in front and hit the **cradle**. Front hits count double, and the captive's own hits count 1.5×. Cradle health is 3% of the boss's max, taken from the boss's pool. Cut out within 100 ticks and it **shatters**: 60 ticks open, no attacks, +50% damage taken from every side | 3%/s, 24% at most. At 160 ticks it spits them toward the rim for 8% (the rim bounces them back), then heals 3% |

After any release (cut out or spat), the freed player has 40 ticks in which no Consort attack can hit them or
pick them as a target. A swallow can't kill a player who started it above 35% health.

### The Veil (50%): the phase change, 160 ticks

See the memorable moment. The Consort can't be hurt during the Veil. Any tell already running fades out within 5
ticks without landing, and any captive is spat out at once with grace.

### Phase 2, "Veil" (50% to 0, about 120 s)

The gel is clearer and the core blazes. Gleamlets (adds, below) hatch from the Veil's stars and from every
starfall. Majors come every 180 ticks in rotation: plunge pair, swallow, lance. Minors come every 70 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Refracted fan** (minor) | As P1, 25 ticks. Any gleamlet in the arc turns its prism toward the Consort, glows white and draws its two output lanes in thin end-rod lines | 7 shards over 90°. A shard that enters a gleamlet leaves it as 3 shards at ±15°, still part of the same fan | Read the drawn lanes, or kill the glowing gleamlet in the 25 ticks (3 on-band hits) and its lanes vanish | 12%, still at most once per fan |
| **Starfall** (minor) | A white ring of radius 2 under each of 3 players, with a descending whistle from the sky. 40 ticks. Never within 4 blocks of a live plunge ring | A star lands in each ring and hatches a gleamlet (if under the cap; otherwise it breaks into harmless glitter) | Walk 2 blocks | 25% |
| **Plunge pair** (major) | The P1 plunge tell on two players. The second ring appears only when the first locks | Two drops 20 ticks apart. It blinks between them, with the echo shown | As P1. The second target gets the full 30 + 15 ticks after the first landing | 35% each |
| **Swallow** (major) | As P1 | As P1, and every gleamlet hops to the cradle and clings to the front face. Each one clinging cuts cradle damage by 25% (at most 3 count) | Kill the clingers first (they show white facets), then cut. Fans still come every 60 ticks: step out, then step back | As P1 |
| **Prism lance** (major) | Rises to 6 blocks. A guide line runs from the core to the floor, crystal stakes mark the two ends of a 90° arc, and the lance hum rises. 35 ticks. Gleamlets in the arc draw their split lines | A 1.5-block-wide beam runs along the floor from 3 to 20 blocks out and sweeps the 90° arc in 40 ticks. A gleamlet in the beam splits it into two 1-block beams at ±30° for the rest of the sweep | Stand outside the staked arc or in the 3 blocks under its near end. Kill gleamlets in the arc during the charge | 20%, re-hit only after 20 ticks |

### Phase transition and Dissonant

At 25% in a Dissonant world it splits (100 ticks). See Resonance modes.

## The memorable moment

**The Veil.** At half health the Consort spits out whoever it holds and rises over the bed. Then the sky answers it.

| Tick | What happens |
| --- | --- |
| 0 | Every tell fades out. The captive is spat out with grace. The bar reads "glazing" and the Consort takes no damage. A low choral swell starts (`veil`) |
| 0 to 40 | It rises from 1.5 to 14 blocks over the bed. The gleam rim crystallises from the bottom up, from bouncy gel to white crystal (a block-state swap) |
| 40 to 80 | Its eight plates slide out and turn flat into a star about 9.5 blocks across, the core blazing at its heart. The screen-filling shot |
| 60 to 140 | The Second Starfall comes to it. Twelve stars streak down out of the End sky, visible from the whole outer island chain. Six fall into the Consort, and its core flares at each. Six land on the island in starfall rings (40-tick tells, one every 13 ticks, at least 4 blocks apart, 25%), and each hatches a gleamlet |
| 140 to 160 | The plates close back. It drops to its hover with a clear-glass chime, and phase two begins |

The group isn't idle during the scene. They dodge six landings and kill gleamlets as they hatch, and every one
they kill is one that can't merge back, refract a fan or cling to the cradle later. A group that wins the Veil
starts P2 against no adds.

The other moment players will retell is the swallow itself: a friend hanging in clear gel behind the open doors,
the crack light dimming, three people hacking at the cradle while ducking fans. Cutting someone out in under five
seconds and watching all eight plates burst open is the payoff the fight is built around.

## Difficulty and fairness

- **A first attempt (four, on band):** P1 goes well until people learn the swallow costs time. A group that
  ignores the cradle lets it run to 160 ticks: the captive loses 32% and the boss heals 3%, four or five times a
  phase. Deaths come in P2 at about 30 to 40% boss health, around 3:30 in. Unkilled gleamlets have merged (each
  heals 2% and adds 2 shards to the next fan), a refracted fan crosses lanes nobody read, and the second ring of a
  plunge pair catches someone slowed in a puddle. Expect a wipe.
- **Mastery:** the front-liner stands in the swallow strip on purpose. The other three cut them out in under 100
  ticks, so the group gets a shatter (60 ticks at +50%) every swallow, about 8 a fight. They kill each gleamlet as
  it hatches, stand outside the lance stakes before the beam fires, and save movement for the 15-tick locks. That
  group finishes in about 3:00, against 4:30 or more, and takes less than half the damage.
- **Why each death is the player's own:** every hit has a tell of at least 15 ticks after the lock and 25 ticks
  or more in all. Every ground hazard is drawn at its true size: rings at radius 4 and 2, the strip 4 × 7, the
  lance's arc staked. Refraction is drawn before it fires. The biggest single hit is 35%, and the swallow can't
  kill from above 35%. The void is netted. Hitboxes are the gel and veil (4.0 × 4.8), the shards 0.3, the gleamlets
  1.0. The echo that shows a blink has no hitbox and deals no damage.
- **Stun-lock:** the swallow is the only control effect, and the captive keeps full control of attacks inside it.
  It is followed by 40 ticks of grace. The plunge's knock-up is followed by 20 ticks of grace.
- **Hardest combination, P2:** a player is swallowed, three gleamlets cling to the cradle, a refracted fan charges
  at the cutters, and a starfall lands on the rescuers. **The way out:** the scheduler allows only one minor during
  the swallow, so the fan and the starfall never come together. The fan's 25 ticks are enough to step out of the
  drawn lanes. Each clinging gleamlet dies in 3 hits. The 160-tick timer leaves about 100 ticks of cutting after
  the clingers die.
- **One player:** health is the solo base (1/3.25 of the four-player value). The captive cuts themselves out, since
  their hits count 1.5× and the cradle is 3% of the solo pool. Plunge pairs become a plunge followed by a fan. The
  gleamlet cap is 3 and starfall comes down on 1 ring.
- **Eight players:** health ×1.92 of the four-player value. Still one captive at a time, but swallows come every
  150 ticks. Plunge pairs become plunge triples, 20 ticks apart. The gleamlet cap is 8, starfall makes 5 rings and
  fans fire 9 shards.

## Adds

**Gleamlets** (*Gelatinosus scintillans*): 1-block crystal slimes hatched from stars.
- **Model:** a 16³ translucent gel cube (gel layer) with a 6³ prism inside, turned 45° (glow), a 10×2×10 enamel cap
  and two 2×3×1 eyes. Sheet 64 × 64. Hitbox 1.0 × 1.125.
- **What they do:** they hop toward the Consort at 0.12 blocks/tick. Touching one deals 6%. One that reaches the
  Consort (within 2.5 blocks) merges back in: it heals the Consort 2% and adds 2 shards to the next fan, with a
  bright chime and a flash so the group knows. They refract fans and lances, and in P2 they cling to the cradle.
  Each dies to 3 on-band hits.
- **Cap:** 6 alive at once for four players (3 solo, 8 for eight).

**The echo** is a telegraph, not an add: a `BossEcho` afterimage of the Consort at 35% alpha that lasts 20 ticks,
with no hitbox and no AI.

## Resonance modes

- **Dissonant, phase three, "The Pair" (25% to 0):** in a 100-tick split (invulnerable, every tell fades) the
  Consort tears along its cross crack into two half-size Consorts that share one health pool. New attacks:
  - **Tether:** a starlight line always runs between the two halves, 1 block thick at 1 to 2 blocks up. The pair
    orbits the bed so the line turns at 0.75°/tick (0.10 blocks/tick at 8 blocks out, slower than walking).
    Crossing it deals 10%, once per 20 ticks. Counterplay: keep pace with it, or go around a half's end. The line
    never reaches past them.
  - **Guarded swallow:** one half swallows and the other swings the tether across the cradle's front. Hitting the
    free half for 2% of max makes it flinch and drop the tether for 60 ticks.
  - **Crossfire fans:** each half fans, 15 ticks apart, so the two tells and lock cues never coincide.
  - Plunge pairs continue, one from each half.
  - **Modifier drop:** *Cradling* (Tinkers armour, chestplate). Once per 120 s, when an ally within 8 blocks
    takes a hit over 30% of their health, you take half of it instead. Its one role is to share a hit. First
    Dissonant kill only, one per player.
- **Hollow counter, "free a captive and you're next":** the player who dealt the most cradle damage in a
  successful cut-out is marked (a ring of gleam motes circles them, visible to everyone). The next swallow targets
  them wherever they stand, and its strip is 2 blocks longer (4 × 9). This answers the tank-bait strategy, and it
  is always shown in advance.

## Drops

Each participant in the arena rolls their own drops.

- **Core: the Consort's Prism.** Guaranteed. It feeds the Prism Reach line: the CelesTech optics gate for the
  Prism (Act 10). Item lore: "It still turns toward whoever holds it."
- **Tinkers:** **gleam gel**, 4 to 6 on the first kill and 2 to 3 after. It is an ender slime modifier,
  *gleaming* (light and reach), defined in Exile Tinkers. #55 settles that there are no new part materials, so
  this stands in for rule 9's material. The name collides with Deeper and Darker's item (see Open questions).
- **Trophy part:** the **veil plate**, first kill only, a trophy Tinkers part with the Consort's enamel-and-crack
  look, on the same terms as the Tolling trophy hammer head.
- **Gems:** one epic Apotheosis gem from the End pool on the first kill, then a 40% chance of a rare one.
- **Beads:** 3 diamond beads on the first kill, 1 diamond bead after. Built, not compiled (#3487): `entities/gleam_consort.json` splits them by the `boss/gleam_consort` first-kill flag; this replaces the 10 to 20 topaz beads it paid on every kill.
- **Dissonant:** the *Cradling* modifier (above).

## Sound

All under `exile_frontier:entity.gleam_consort.*` unless marked otherwise.

| Event | What it's like |
| --- | --- |
| `ambient` | A low glassy hum over a wet gel undertone, slow |
| `chime_charge` / `chime_lock` | A rising glass harmonic that every tell shares / the same note cut dead, so players learn "the chime stopped" |
| `shard_fire` | A bright crack and a hiss of glass |
| `blink_out`, `blink_in` | An ender whoom pulled backwards / the same sound landing, played at the echo's position |
| `plunge_rise`, `plunge_land` | Gel stretching / a wet crystalline crash with a bass thump |
| `inhale`, `gulp` | Wind pulled through jelly / a deep swallow, then muffled silence |
| `cradle_crack` | Glass ticking under each cradle hit, rising in pitch as the cradle nears zero |
| `shatter` | A plate-glass burst and eight enamel clatters |
| `spit` | A wet heave |
| `lance_charge`, `lance_fire` | A thin rising whine / a steady singing tone that bends at each refraction |
| `star_whistle`, `star_land` | A long descending whistle from overhead / a bright impact with tinkling glitter |
| `veil` | A slow choral swell of glass harmonics, 8 s |
| `death` | The hum detunes and stops, then one clear bell-like ring as the core goes dark |
| `gleamlet.hop` / `.merge` / `.refract` / `.pop` | A small wet tick / a bright chime / a short glass ping / a crystal pop |

## Build plan

**Classes** (Exile Frontier, `boss/consort/`):
- `GleamConsortEntity`: phases, the scheduler, targeting and synced data (PHASE, STATE, CAPTIVE entity id, CORE_GLOW).
- `ConsortCradle`: the swallow, hold, cut-out, shatter and spit.
- `ConsortMoves`: fan, blink burst, plunge and lance geometry.
- `GleamletEntity`, `ConsortShardProjectile`, `FallingStarEntity`, `GlazedCrownItem`.
- Temporary blocks `gleam_rim` (states gel and crystal, bouncy) and `gleam_glaze`.

**Client:** `GleamConsortModel`, `GleamConsortGelModel` (the layer), `ConsortHalfModel`, `GleamConsortAnimations`
(built with `Keys`), `GleamConsortRenderer` with gel and glow layers, `GleamletModel` and `GleamletRenderer`, and a
shard renderer. Each Java file stays well under 600 lines.

**Data:**
- The entity types.
- The loot table `data/exile_frontier/loot_table/entities/gleam_consort.json` and Dissonant loot by condition.
- `sounds.json` entries and lang lines.
- The Glazed Crown recipe.
- Bestiary pages `data/exile_frontier/exile/bestiary/gleam_consort.json` and `gleamlet.json` (kind `boss`, act 9,
  level 80, habitat the outer End, weakness `blunt` on the cradle, resistance to knockback).
- Systema rows `Gelatinosus consors` and `Gelatinosus scintillans` in `tools/bestiary/species.csv`.
- A ledger row in `docs/progression/ledger/bosses.csv`.

**Reused:** the PHASE synced data, the boss bar (`NOTCHED_12`, purple, which shows notches at 50% and 25%), the
leash-home-and-heal, `Resonance.dissonant/hollow/bossFell` and the world-flag-on-death pattern, all from
`SlagRegentEntity` and `GaleOrreryEntity`. The entity-event animation pattern and `Keys` come from
`claude/frontier-art-14`. Exile Core's Adrenaline turns on for Dissonant through `Resonance`.

**Shared boss primitives** (should not live in this class):
1. `FrontierBoss` base: the boss bar, seen-by, persistence, synced phase with thresholds (including the Dissonant
   third), and on death the flag, `Resonance.bossFell` and the broadcast. Every built boss duplicates this today.
2. `BossArena`: a cylinder (centre, radius, height) with the leash, temporary dressing blocks recorded in NBT and
   restored, spitting out placed blocks, refilling holes, the void catch and the Hollow seal. Slag Regent's
   fire bookkeeping is an ad-hoc case of this.
3. `Telegraph` set: `GroundRing` (follow, then lock), `Strip`, `GuideLine`, `Stakes`, with the shared chime and
   lock cue, plus the `TelegraphScheduler` (one major and one minor, a minor never lands within 15 ticks of a
   major, at most 70% of the floor marked).
4. `GraceWindow`: per-player immunity and untargetable ticks after a knockdown or release.
5. `EntityHold`: holding a player inside an entity, with break-out health, release, and the captive shielded.
   Future grab bosses can use it.
6. `BossEcho`: an afterimage telegraph entity for blinks and teleports.
7. `HollowMemory`: per-fight counter state (marked players, learned habits).

**GameTests** (they need the game slot, `tools/game-slot`):
- The crown refuses without the hardmode flag. The rim and glaze appear and are restored exactly on death and on
  reset.
- The phase goes to 2 at 50%, the Veil is invulnerable for 160 ticks, and no tell lands during it.
- Swallow: a player in the strip at the lunge becomes the captive, while one outside it is untouched. The captive
  takes 3%/s and is immune to other hits. A cut-out under 100 ticks shatters it for 60 ticks. At 160 ticks it
  spits and heals. Grace holds for 40 ticks after.
- Plunge: no damage outside the radius-4 ring. The ring stops tracking for the last 15 ticks.
- Fans: each player is hit at most once per fan, including refracted shards.
- No single hit exceeds 35% against an on-band armoured dummy. A swallow doesn't kill from 36%.
- Void catch, placed-block spit-out, hole refill, and the leash home-and-heal.
- Dissonant: the split happens at 25% only in Dissonant. Hollow: the top cutter is marked and targeted.

**Built, slice 2 part 1 (#3147, not compiled).** The verb: `ConsortSwallow`. Majors now alternate the plunge (the
farthest) and the swallow (the nearest). The swallow tells for 30 ticks with its facing locked at 20, then lunges a
strip 4 wide and 7 long in 6 ticks. It takes the nearest player in the strip and shoves the rest aside. The captive is
held in the skirt, takes 3% a second and is shielded from its other blows. It turns 2° a tick toward whoever cuts
most. The cradle is 3% of its health: front hits count double, the captive's 1.5×, and from outside the front it takes
75% less. A cut within 100 ticks shatters it open for 60 ticks at +50%. At 160 ticks it spits the captive rimward for 8%
and heals 3%. The Veil, death and unloading let the captive go with grace. Still to come: fans while burdened, the
gleamlets, the Second Starfall, the plunge pair, the lance, the rim and its catch, and the Glazed Crown.

**Built, slice 2 part 2 (#3147, not compiled).** Everything left on that list, as code:

- **The arena** (`ConsortArena`): the rim at radius 16 rises as it does (3 high, 6 under Hollow), gel until the Veil
  and crystal after, unbreakable, and it throws back whoever presses on it. Gaps in the floor glaze over. All of it is
  one `FightBlocks` box, put back on death and on a reset. The void catch (floor −8 within 24: set down inside the
  nearest rim point for 15%, with grace), placed blocks spat back at their placer after 100 ticks, floor blocks that
  give nothing and refill after 60 ticks, the lift-out for anyone 3 under the floor for 60 ticks, and the plunge's four
  gel puddles. Left alone for 400 ticks it heals; 200 more and the rim sinks and the crown lies on the bed again.
- **The Glazed Crown** (`GlazedCrownItem`): used on ender slime grass (tag `exile_frontier:gleam_bed`, or any block
  named `…ender…slime_grass`). It refuses with a dull chime and the "not yet" or "not here" cue, not with words, until
  the Dragon is dead and unless 70% of the floor within 16 is solid. Recipe: 4 sky congealed slime, 4 ender slime
  crystal, one lens (tag `exile_frontier:crown_lenses`: a spyglass until the Act 8 lens has an id).
- **Gleamlets** (`GleamletEntity`): they hop home at about 0.12 blocks a tick and merge within 2.5 (2% heal, two more
  shards on the next fan); while it is burdened up to three cling to the cradle and each takes a quarter off every cut;
  a shard through one leaves as three at ±15°, the lance through one splits ±30°; 6% to touch, three blows to kill.
  Cap 6 (3 against one player, 8 against eight).
- **After the Veil** (`ConsortLate`, `ConsortAttacks`): the Veil's Second Starfall (six stars between ticks 60 and
  140, at least 4 apart, a streak into the core for each); the starfall minor (rings of radius 2, 40 ticks, 25%, a
  gleamlet where each lands); the refracted fan (7 shards over 90°, 9 against eight, lit gleamlets and their lanes
  drawn); the plunge pair (a second whole plunge on another player; a fan instead against one; a third against eight);
  the prism lance (rise 6, 35 ticks of stakes and guide line, a 1.5-wide beam from 3 to 20 out sweeping 90° in 40
  ticks, 20%, once each 20 ticks). Majors turn plunge pair, swallow, lance. While burdened it fans at its top cutter
  every 60 ticks. Twenty blocks up for 100 ticks makes you the next blink burst's mark.
- **Dissonant's Pair** (`ConsortPair`): a 100-tick tear at 25%, then two half-size Consorts on one pool: a twin with
  no bar, whose every blow taken lands on the first. They stand 8 out either side of the bed and turn 0.75° a tick
  with the tether between them (10%, once each 20 ticks); while the first is burdened the twin circles it, and a blow
  on the twin worth 2% of the pool drops the tether for 60 ticks. The twin fans 15 ticks after the first and takes
  the pair's second plunge. Drop: *Cradling* (`exile_tinkers:cradling`, a chestplate modifier crystal).
- **Hollow's mark**: the top cutter of a cut-out wears a ring of motes and is the next swallow's target, down a strip
  9 long.
- **Drops and data:** the Consort's Prism (core, boss shares), star glaze (`exile_frontier:star_glaze`, 2 to 3 and
  twice that on the first kill; Exile Tinkers makes gleam gel of it, one glaze a unit), coins, the Dissonant crystal; its bestiary page; twenty
  `entity.gleam_consort.*` sound events.

**Stand-ins and what is owed.** The rim is slime block then amethyst block and the glaze is purple stained glass (its
own `gleam_rim` and `gleam_glaze` blocks are art owed; the rules are whole). A gleamlet wears its own model, which has no clips yet (a hop and a cling are owed).
The three items wear vanilla sprites. Every sound is a vanilla event. The starfall has no clip of its own (it holds
its idle for 20 ticks), and the falling star is drawn in particles, not as a `FallingStarEntity`. The Pair is the
same model at half scale (`Attributes.SCALE`); whether its monster parts follow the scale is a play check. The
gems from Apotheosis' End pool and the diamond-bead split are not in its loot table: it pays 10 to 20 topaz beads, named in its table.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Gleam gel: ours is renamed star glaze; Deeper and Darker's item keeps its name.
- Core: the Prism is the core.
- Row: optional side rung at Act 9, with the Prism as its core (ladder-wide).

The questions as the planning pass left them:

1. **Gleam gel's name collides** with Deeper and Darker's `deeperdarker:gleam_gel` (Act 6, in
   `docs/progression/ledger/depths.csv`). Options:
   - (a) Rename ours "star glaze", keeping the *gleaming* modifier.
   - (b) Rename Deeper and Darker's in the pack lang.
   - (c) Use D&D's item as the drop. Not recommended: it gives two sources for an Act 6 item.
2. **Core or Prism?** #55's draft makes the Consort's Prism the boss core. Ian's settling comment lists "the
   Consort's Prism (Prism-line item) and its core" as two things. The roster table also has no row for the Consort
   yet, and every boss needs a row with a core and a gate. Options:
   - (a) One item: the Prism is the core (this plan).
   - (b) Two items: a separate core that opens something at Act 9, plus the Prism as a Prism-line part.
3. **Settled: both slimes keep their insides.** The Ooze Regent's plan (`02-ooze-regent.md`) also puts players
   inside its gel, but by choice: divers walk in through an open face, strike the regulator, and walk out or get
   expelled by a Clench, with no hold and no rescue. The Consort's is the reverse: it takes one player against
   their will, holds them, and the others must cut them out. A voluntary dive and a forced swallow-and-rescue ask
   different things of a group, so no change is needed in either plan. Both may build on `EntityHold` and the
   Regent's `EnterableBody` if those are extracted.
