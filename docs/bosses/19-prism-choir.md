# The Prism Choir

**Rung / act / level band:** a Reach boss, between rungs 9 and 10 (Act 10, the Prism), monster level 90 in the
85-95 band. **Fight:** 5-8 minutes (target 6.5 for four on-band players), 3 phases. **Status:** new.
**Signature verb:** return the song. Each beam the Choir sings lands on one of the Belfry's mirrors, and the group
turns that mirror home, to face the centre, so the beam goes back into the bell that sang it.

## Who it is

When the stars fell, the one that carried light fell furthest and made the Prism, where light bends and every lake
is a mirror. The artificers who followed it built the Chantry to listen to it. In the Chantry's glass belfry they
found a ring of eight bells, the ring that wakes over the old world on clear nights, but in crystal and mouth-up, as
it would look in still water. The Ledger's note on the Chantry plan reads: "Same ring. Here it is the reflection that
rings. Its light has to go somewhere, and it would rather not go back." The Key of Light is the clapper in its heart,
and it sings to keep it.

**The rhyme with the Tolling Ring** (`boss/TollingRingEntity.java`): echoed, not repeated.

| The Tolling Ring (rung 1) | The Prism Choir (Reach) |
| --- | --- |
| Eight cracked bronze bells, mouth-down, on an octagonal hoop, 4 blocks across | Eight crystal bells, mouth-up, on a faceted hoop, 7.25 blocks across |
| A toll hits everyone on the ground (jump it); the Hush hits everyone in the air | No toll to jump or dodge: the light does the catching. Anyone more than 3 blocks up draws a **Solo**, returned like any other. The bronze toll comes back only as an echo: the phase 2 turn, the echo bells, the Octave's last note |
| Phase 2: bells break off and hunt; the ring takes 20% damage while any ring | The Choir takes 30% damage while it is voiced; a returned beam unvoices it. Silenced bells stay silent |
| Dissonant: the toll echoes 13 ticks later | Phase 3's **Keynote**: the bare heart sings one beam of its own, and a returned one staggers it |
| Its bells fall away when it dies | The Octave: the group shatters the bells with their own light, and the hoop breaks |

## Summon and arena

**Where.** The Glass Belfry, the open crown of the Long Noon's keeper's hall (no citadel shield or mid-boss; cut under
the lean Reach redraft, #2286 / #3303).

**Summon.** The Mended Fork: a Cracked Tuning Fork and 4 Prismium at CelesTech's assembler. Used on the tuning stone at
the Belfry's centre it lodges there and rings; anywhere else it fizzles with `Cue.no`, as the Cracked Tuning Fork does.
The Long Noon's sky stands at fixed noon, so it can be used at any time. The eight inner mirrors rise from the floor
(40 ticks), then the Choir comes down through the dome's open oculus over 100 ticks, untargetable, and the bar appears
("The Prism Choir", white, `NOTCHED_10`) for everyone within 40 blocks. **The fork is spent only on a kill.** If the
fight resets, the fork is returned from the tuning stone. If the world refuses the summon or
the stone changes before the Choir arrives, the caller keeps the fork. Replacing an occupied
stone releases its lodged fork immediately. A later reset cannot release a second one.

**Shape and size.** A round floor of radius 24 in polished Chantry glass under a crystal-lattice dome 22 blocks
high. The only door is the south arch. Floor lamps light it to level 12.
- **Inner mirrors:** 8 at radius 11, on the compass and diagonal bearings (0°, 45° ... 315°).
- **Rim mirrors:** 8 at radius 20, offset 22.5° (22.5°, 67.5° ...). They rise from the floor at the phase 2
  transition: the arena changes.

**Choir mirrors** are fight blocks: a 1-block pedestal holding a pane 2 blocks wide and 2 tall (from 1 to 3 blocks
above the floor, 2 px thick) that faces one of 8 horizontal bearings.
- **Use** turns the pane 45° clockwise, and **sneak-use** turns it counter-clockwise. It works with an empty hand or
  any non-block item, from up to vanilla's 4.5-block reach. A turn takes 8 ticks. Up to 3 clicks queue, so tapping
  three times sets three steps. Two players can work one mirror, and their clicks share the queue.
- **Home** is facing the centre. A notch on the pedestal glows white when the pane is home and shows the bell's tint
  when it is not.
- A faint guide line always runs 6 blocks along the floor from each pane, the way it faces. When a beam is aimed at a
  mirror, that mirror draws its **whole reflection path** on the floor in the beam's tint, as far as the beam would go
  if it fired now. The path redraws as the mirror turns.
- A pane locks while a beam is on it and cannot be turned. Mobs cannot turn mirrors.

**Beam rules** (they hold for the whole fight):
1. A beam is a 1-block-wide ray. It runs from its source to its target, and after a reflection it runs horizontally
   at the pane's centre, 2 blocks up.
2. **Prism mirrors aim; they don't bounce.** A beam that strikes the front of a pane leaves along the pane's facing,
   whatever angle it came in at. A beam that strikes the back of a pane, a pedestal, a shard or a placed block stops
   there. A beam reflects 3 times at most, and then it ends.
3. A beam stops at the first player it meets and hits that player once. So a player can body-block a beam for a
   teammate, and pays for it.
4. **Returned:** a beam reflected by a pane that faces the beam's source goes back into that source. For a bell, the
   source is on the home line, so "home" and "facing the singer" are the same thing until phase 3.

**Arena rule and anti-cheese.**
- **Leash.** The Choir is anchored over the tuning stone and never moves more than 6 blocks from it. If no player is
  within 32 blocks for 200 ticks, it rises out of the oculus. The fight then resets: full health, the mirrors home and
  sunk, the fork returned, and the boss can be called again 600 ticks later.
- **Flight and pillaring.** Players have wings by now (the Orrery Gimbal), and the verb is the answer to hovering: a
  player more than 3 blocks above the floor for 20 ticks draws the next **Solo** (in phase 1 it is the only reason a
  Solo fires). It has the Solo's 50-tick thread and is returned like any Solo, so the way out is to come down behind a
  home pane. A jump never reaches 3 blocks. A player more than 6 blocks up for 60 ticks is also marked by the **Dome
  Focus**: a white spot gathers on them for 40 ticks with a rising chime, then a column of light hits them for 20% and
  pushes them 4 blocks down. It is the same rule every time and the same tell every time.
- **Digging in.** The floor and the walls are Chantry glass, which cannot be broken during the fight (like Foundry
  stone, it cuts at a normal rate only with a Prismium-tier tool, and never mid-fight).
- **Placed blocks.** Allowed. They turn clouded, block one beam and then shatter, or shatter on their own after 100
  ticks (tracked by `FightBlocks`, restored on reset). A placed block is an honest one-use shield, not a fortress.
- **The door** stays open in Standard and Dissonant. A beam that reaches the arch stops at its light curtain. In
  Hollow the curtain is solid until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Chantry glass can't be broken in the fight.
**At rest** (over the tuning stone, before it rises away) it sings scales, and light walks across the walls. **In the
fight** glass near it rings with its hymn: a sound and a shimmer on the dome's lattice, never on a mirror, a pane or
the floor, so the beams' paths stay the only light lines on the floor.

## Model

**Silhouette:** the Tolling Ring turned over: eight mouth-up crystal bells sit in cradles on a faceted octagonal
hoop, with four spokes running in to a hanging prism heart that has the key's glow inside. It is 7.25 blocks across
(116 px) and 2.6 blocks tall (42 px), rendered at scale 1.

**Part tree** (sizes w×h×d in px; pivots in model space, y down from the root at the hoop's centre):

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `hoop` | root | 8 segments 42×3×3 at 45° steps, radius 50 (the Ring's 26 px hoop, doubled); 8 knuckles 5×5×5 at the corners | (0, 0, 0) |
| `spoke_0`…`spoke_3` | hoop | 38×2×2 each, from radius 12 to 50, at 0°, 90°, 180°, 270° | hoop centre |
| `bell_0`…`bell_7` | hoop | cradle bar 8×2×2; posts 2×4×2 ×2; crown 6×2×6; shoulder 10×4×10; waist 12×6×12; lip 16×3×3 ×2 and 3×3×10 ×2 (an open square mouth, 16 across) | on the hoop at radius 50, 22.5° between knuckles |
| `bell_N_clapper` | bell_N | 2×4×2 crystal that floats 2 px above the mouth (glow) | bell's mouth |
| `heart` | root | core 16×16×16; band 24×8×24 turned 45°; caps 12×6×12 top and bottom; tips 6×4×6 top and bottom (36 px tall) | (0, 6, 0), hanging below the hoop |
| `heart_facet_0`…`3` | heart | 1×12×10 plates on the band's four faces, which slide 2 px out for the Flare | band faces |
| `key` | heart | 4×10×4 shank with a 6×4×2 bit (glow), seen through the core | heart centre |

The bells are the same box list with shared UVs (the Tolling Ring's `bell()` pattern). Each bell is 19 px from cradle
to lip, with the clapper above. A bell hides when its bit in the synced `BELLS` state reads *shattered*. Its crack
overlay (0, 1, 2) comes from the same state.

**Texture:** 256×128 Box UV, with the body drawn translucent (`entityTranslucent`) so the key shows through the core,
and a 256×128 glow sheet. **Palette (the Prism's prismatic white):** frost white #F2F4F8, shaded #CDD3DE, edge
#9AA3B5, deep facet #6E7891. Each bell's waist carries one pale tint band, and that tint is the colour of its beam:
rose #F4C6CF, amber #F6DDB0, lemon #F2F0B8, mint #C8EBD2, sky #C6E2F2, lilac #DCCCF0, peach #F7D2BE, pearl #E8E4DA.
The tints are starlight split by the prism, not Resonance. **Glow layer:** the clappers and the key glow in Resonance
blue-white #DDEBFF, and each bell's tint band glows in its tint while that bell sings.

**Multipart, and why.** The ring is 7 blocks wide with an empty middle, so one AABB would take hits in empty air and
miss the bells. Like the Ender Dragon, it uses NeoForge `PartEntity` hitboxes: `heart` (1.5×2.25×1.5, the main
entity) and 8 `bell` parts (1.0×1.2×1.0). The server moves the bells from the same hoop angle the client animates.
Hits on a bell go to the shared health. The hoop and spokes have no hitbox and do no contact damage. In phase 3 only
`heart` remains.

```
   [U]      [U]      [U]        <- mouth-up bells, clappers floating above (glow)
 ==[]===\===[]===/===[]==       <- faceted hoop, 7.25 blocks
         \  <##>  /             <- spokes to the prism heart
            <#K#>               <- heart, key glowing inside
             \/
```

## Animations

Entity events from 70 on (`Keys.java`). Synced data: `PHASE`; `BELLS` (8 × 2 bits: whole, cracked once, cracked
twice or silenced, shattered); `SINGING` (8-bit mask); `UNVOICED_UNTIL` (game tick); `HOOP_ANGLE` (the server's, so
bell hitboxes and beams match the model); `HEART_FREE`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 360 loop | The hoop turns once per 360 ticks (the Ring's 180, halved); clappers bob 1 px in a ripple, a beat apart |
| descend | event 70 | 100 | It drops through the oculus as the bells turn upright one by one |
| hymn_aim_0, …, hymn_aim_7 (one per bell) | `SINGING` bit set | 50 (P1) / 45 | The hoop turns the singer onto the target's bearing; the bell tilts 20° toward it; its clapper rises 2 px and its band glows |
| hymn_fire_0, …, hymn_fire_7 | event 71 | 30 | The singer's lip flares (scale 1.1) and the bell shivers ±3° |
| crack_0, …, crack_7 | event 72 | 10 | The struck bell jolts back 15° and springs upright; a crack overlay step |
| unvoiced | `UNVOICED_UNTIL` | 15 in, then held | It sinks until the hoop is 2.5 blocks above the floor; the bells droop 30° outward and the clappers dim |
| rising_chord | event 73 | 20 | The bells snap upright together and it rises back to its height |
| keynote | event 74 | 40 + 30 | Phase 3: one facet slides out toward the target mirror and glows, the key brightens; on fire the heart shivers ±2°; returned, it reels (tips 20° and drops 1 block) for the stagger |
| invert | event 75 | 60 | Phase 2: the bells turn over in their cradles one by one, 7 ticks apart, swing once mouth-down (the Ring's toll swing), and turn back |
| octave | `PHASE` = 25 (the Octave) | 220 | The hoop stops; every bell turns outward to its mirror; all the bands glow, brighter each second |
| shatter | event 76 | 60 | The bells burst in order; the hoop breaks into 8 segments that fall; the heart drops 1 block |
| flare | event 77 | 40 | The heart's facets slide out 2 px; the core goes from translucent to white |
| sweep | synced, 120 | 120 | The heart turns on y with the beam; facets lit on the beam side |
| split | event 78 | 40 | (Dissonant) the heart cracks along the band into three parts that drift 3 blocks apart |
| stagger | a bell broken by hits (event 90) | 30 | The ring lurches: it tips 8° and drops 6 px, every bell swings in its cradle and rings down, the heart shivers; upright by 28 |
| death | vanilla 3 + 60 | 60 | The heart cracks from the tips inward; the key slides out of the core and drops, ringing |

## Attacks

Damage is a share of an on-band player's health. **Hit grace:** after any boss hit a player is immune to boss damage
for 10 ticks (20 after the Rising Chord's knockback). No single hit is above 30%. **The scheduler's rule:** no two
attacks land within 10 ticks of each other on the same player. The same tell always means the same attack.

**Damage taken.** While voiced, the Choir takes 30% of weapon damage, plus 5% for each silenced bell (up to 70%).
**Unvoiced** (after a returned beam) it sinks within melee reach and takes 150%. Ranged players can always chip it.
Melee has the windows, and ranged has the steady pressure.

### Phase 1: the Reflection (100% to 65%, about 2 minutes)

The hoop hangs 5 blocks above the floor. A hymn comes every 140 ticks, with a Facet Fall between hymns. **The first hymn
of every fight** targets a mirror whose reflection runs into the wall, so the group sees a beam before it costs
anyone.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Hymn** | 50. A bell glows its tint, the hoop turns it to a mirror, and a tinted thread runs from bell to pane. The pane is knocked 1-2 steps off home and its reflection path draws on the floor; `hymn_aim` rises a fifth | It holds a beam on that mirror for 30 ticks. Returned: the bell cracks and the Choir is **unvoiced** for 80 ticks. A second crack silences that bell for the rest of the fight. Not returned: the beam runs along the drawn path | Someone within reach turns the pane home (1-2 clicks, 8-16 ticks). Everyone else steps off the drawn path or puts a pane, shard or block across it | 30% on the path |
| **Skyward Solo** | 50, as the phase 2 Solo: a tinted thread from a bell to a player who has been more than 3 blocks up for 20 ticks, and its rising note | As the phase 2 Solo. It fires only at a flier in this phase | Come down behind a home pane and it is **returned**, a hymn return; or keep under 3 blocks and it never comes. The first one each fight deals 5%: the lesson | 25% (5% first) |
| **Facet Fall** | 30. A column of light from the dome marks 3 spots per player, 2×2 each; a shimmering ding | Crystal facets fall on the marks. Each mark leaves a 1-block **shard** for 400 ticks | Step off the marks. Shards block one beam each, so use them as cover or break them (one hit) when they block a return | 12% |
| **Rising Chord** | 20. The bells snap upright together; one deep chord | It ends every unvoiced window: a ring from the centre out to 6 blocks along the floor, with 3 blocks of knockback | Leave the 6-block circle when the bells chime together | 10% + knockback |

### Phase 2 transition, at 65%: the Ring Remembers (60 ticks, invulnerable)

`invert`: the bells turn over one by one and toll once, mouth-down, in the Tolling Ring's own voice (bronze, through
glass). It is a sound, not a hit. The eight rim mirrors grind up from the floor at radius 20 and every shard shatters. The Choir rises until its
hoop is 8 blocks up.

### Phase 2: the Choir (65% to 30%, about 2.5 minutes)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Duet** | 45, as Hymn, but two bells at once: one at an inner mirror and one at a rim mirror on the far side. Each pane is knocked 2 steps | Two beams for 30 ticks. Both returned: unvoiced for 100 ticks. One returned: 50 ticks | Split the work: two players at the two mirrors, or one sprinting player saves one. The other two clear both paths | 30% per path |
| **Solo** | 50. A tinted thread links a bell to one player; a rising note, the same bell pitch as a hymn. Targets rotate: the player not targeted longest, except that a player more than 3 blocks up for 20 ticks is always next | The beam fires down the thread and follows that player at 2° a tick for 40 ticks | Put a pane between you and the Choir. If the pane faces home the Solo is **returned**, and it counts as a hymn return. Its back face or a shard just blocks it. A pane that is not home sends the Solo along its drawn path | 25% |
| **Echo bells** (adds) | A small bronze ding from the dome; an echo bell drifts down over 40 ticks toward a named mirror (a line drawn to it) | It clings to that pane and **fogs** it: a fogged pane absorbs beams and returns nothing. Every 60 ticks it tolls a bronze ring of radius 4 around its mirror | Kill it (two hits), or jump its little toll. Hymns never target a fogged mirror. See Adds | 8% per toll |
| **Facet Fall** | As phase 1, 3 marks per player every 240 ticks | As phase 1 | As phase 1 | 12% |

The Rising Chord ends each unvoiced window, as in phase 1.

### The Octave, at 30% (220 ticks; see "The memorable moment")

Every bell still singing turns to its inner mirror. Silenced bells stay dark and sing nothing. The tell is the
fight's longest: 220 ticks. A light wave spins every targeted mirror off home, 1-3 steps each and 2 per bell in all
(16 clicks for 8 bells). The floor lamps go out and the clinging echo bells drop off. No other attack lands during
the Octave. At 220 the beams fire for 30 ticks.
- **Every beam returned:** the cascade. The bells shatter in order around the ring, the hoop breaks, and the heart
  falls stunned for 100 ticks at 150%.
- **Some not returned:** those beams run along their drawn paths (30%), and their bells survive. They hover on the
  ring line and sing Solos in phase 3. The hoop breaks anyway. Failure makes phase 3 harder; it is not a wipe or a
  replay.

### Phase 3: the Heart (30% to 0%, about 1.75 minutes)

The bare heart hangs with its bottom 2.4 blocks above the floor, in melee reach, and takes 100% damage. The floor
lamps come back to level 8.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Lighthouse** | 40. One facet glows toward the start bearing; a line draws from the heart to the wall, with a particle arrow showing the turn direction; a rising hum | A beam 2 blocks up, from 2 blocks out to the wall, turns 3° a tick: one turn in 120 ticks. A home-facing pane it passes **returns** it: 1% of the boss's health and a 20-tick stagger. The light then pushes that pane one step off home | Take shelter in a pane's shadow or behind a shard or block. Turn panes home between sweeps, to return more and to shelter in them. Standing under the heart (inside 2 blocks) is safe from the beam, but no pane is in reach there, so it returns nothing | 25%, once per sweep |
| **Keynote** | 40. A facet slides out toward one inner mirror and a white thread runs to it; the pane is knocked 1-2 steps off home and its path draws on the floor; the key's tone rises (`keynote_charge`) | Every 200 ticks, only between sweeps: the heart holds a beam on that mirror for 30 ticks. Returned: the heart reels for 40 ticks and takes 150%. Not returned: the beam runs along the drawn path | As a Hymn: whoever is nearest turns the pane home (1-2 clicks); everyone else steps off the drawn path | 25% on the path |
| **Flare** | 40. The facets slide out, the core goes white, a high whine; the lamps dim | Everyone with line of sight who faces within 70° of the heart gets a white wash that fades over 60 ticks (half gone by tick 20). No damage. The next tell never starts until 20 ticks after it | Look away, put a pane between you and the heart, or wear a tinted lens (the Prism's hazard answer, the Act 2 Focus lens line). Sounds still carry every tell | 0% |
| **Surviving bells' Solos** | As the phase 2 Solo, from each bell left after the Octave, one every 240 ticks, staggered | As Solo. "Home" for these is facing the bell, so the mirror's path line, not the notch, is the guide | As Solo | 25% |
| **Twin Lighthouse** (from 10%) | As Lighthouse, two lines drawn 180° apart | Two beams, opposite each other, 3° a tick | The same shelter works, and two passes mean two returns per pane turned home | 25% |

## The memorable moment

**The Octave.** At 30% the Choir stops turning. Every bell swings outward to face its mirror, the floor lamps go
dark, and the Belfry is lit only by eight tinted threads and eight pedestal notches. The bells start a crescendo, one
voice per bell, a fifth apart and climbing for 220 ticks. The group divides the ring, two mirrors each, and works the
panes home in the dark. Each notch turns white as its pane comes home, which shows everyone what is left. When the
beams fire, every returned beam goes back into its bell, and the bells burst one after another around the ring, 6
ticks apart, each a step lower. The last note is the Tolling Ring's toll, the first boss's voice. The hoop breaks into
eight pieces, and the heart drops with the key glowing inside.

It is built from parts the group has already used thirty times by then (hymn tells, mirror turns, notches), so it
reads at once. The only new thing is scale. A group that silenced bells in phases 1 and 2 has fewer beams to fix, so
the Octave also shows mastery. The second beat is smaller and comes at the transition to phase 2, when the bells turn
mouth-down and toll in bronze: veterans of rung 1 hear their first boss.

## Difficulty and fairness

**A first attempt.** Phase 1 goes well once the group sees the first safe hymn. The first player to wing up over the
mirrors eats a 5% Solo and learns to fly low. Phase 2 is where groups die. Duets knock two panes far apart, and a half-turned pane sends a beam through a
teammate. A Solo walked behind an un-homed pane does the same. Echo bells fog the mirror someone was counting on.
Groups that reach the Octave usually return five or six beams of eight, then meet a phase 3 with two or three Solos
on top of the Lighthouse and the Keynote, and wipe around 15%.

**Mastery.** Assign mirrors by quarter from the first hymn, silence 3-4 bells in phases 1 and 2 (each adds 5% to
voiced damage and removes a beam from the Octave), kill echo bells before they toll twice, return all of the Octave
and spend the 100-tick stun. Then turn panes home between sweeps, so each Lighthouse gives back 6-10%, and return
every Keynote for its 40-tick reel. A skilled
group takes about half the hits and finishes near 5 minutes.

**Why each death is the player's.** Every beam's path is drawn on the floor for its whole tell, in the beam's colour,
and redraws as the mirror turns. If a beam hits you, it is because you were on the drawn line or you turned the pane
that drew it there, or you flew above 3 blocks and its thread found you. The only damaging toll is the echo bell's
small bronze ring, drawn round its mirror. The first beam and the first skyward Solo are lessons. The Flare does no damage, and nothing lands while its wash
is thick. Knockback comes only from the Rising Chord, which has its own tell and 20 ticks of grace after it. Hitboxes
are the bells and the heart, not the empty ring.

**The hardest combination** (phase 3 under 10%, Octave failed twice): Twin Lighthouse, a Keynote, a Flare and two
Solos. **The way out:** stand behind a home-facing inner pane. It blocks the sweep from the heart and the Flare's line
of sight. If the Keynote knocks your own pane, you are already in reach: turn it home inside the 40-tick tell (the
Keynote never fires during a sweep). Step around the pedestal for a Solo from a side bell, whose 50-tick thread tells
you which side.

## Adds

**Echo bells.** Small bronze-glass bells that fall from the dome in phase 2, reflections of the Tolling Ring's loose
bells. They use the Ring's bell model (`TollingBellModel`, about 0.75 blocks) with a glass texture, and have 30 base
health before level scaling (two hits from on-band gear). Each one drifts to a named mirror (a line is drawn to it),
fogs the pane and tolls a radius-4 bronze ring every 60 ticks. One arrives every 200 ticks. **Cap:** 1 for one
player, 3 for four, 5 for eight. All of them drop off when the Octave starts. They never appear in phase 1 or 3.

## Resonance modes

**Dissonant: Discord (it changes phase 3).** At 15% the heart **splits** into three shards (rose, mint, sky), each
with a third of the remaining health. They orbit at radius 3, once per 400 ticks. The eight rim mirrors are glazed in
fixed tints (rose, mint, sky, repeating). A Lighthouse beam returned by a glazed pane carries its tint and bends home
to the shard of that colour: in the Prism, light bends. A lit shard takes 100% for 100 ticks; an unlit shard takes
20%. The Keynote sings at two opposite inner mirrors at once, and players have Adrenaline's burst dodge, which passes through a
beam. **Dissonant-only modifier:** *Returning* (Exile Tinkers, ranged): a projectile that hits a block goes once more
toward the nearest enemy within 8 blocks, at 70% damage. It is the Choir's verb, handed to the bow.

**Hollow: "Wait by a mirror and it sings to the one nobody is near."** After three hymns are returned by a player who
was within 3 blocks of the target mirror when the tell began, every later hymn, Duet half and Octave scramble favours
the mirrors farthest from any player (ties go clockwise). The answer is to spread out, one player per quarter, which
a group of four can do. The curtain seals the door.

## Drops

- **Key of Light** (first kill in the world): the clapper from its heart, one of the four keys loaded into the
  Stellar Cannon's chargers (#1962). Repeat kills drop a **Prism facet** (the Reach token) instead.
- **Tinkers material:** 6-10 Prismium (8-12 on the first kill). Prismium is the Prism's exotic, a head and armor
  material whose role is "light into power". The proposed trait, *Lit*, gives +1% damage per light level at the
  target, up to +15% at 15, and nothing in the dark (see Open questions).
- **Trophy:** the **Choir prism**, the Healer's trophy focus: a healing cast splits across every ally its light
  reaches (`docs/progression/combat-classes.md`).
- **Gems:** 2 Apotheosis gems at item level 90. The first kill guarantees one ancient.
- **Coins:** 6 diamond beads on the first kill and 3 on repeats, plus the Prism's own currency drop.
- **Dissonant:** the *Returning* modifier.
- Its death sets the `boss/prism_choir` flag and calls `Resonance.bossFell`.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.prism_choir.descend` | A long glass shimmer falling in pitch, with eight soft bell onsets |
| `boss.prism_choir.hymn_aim` | A sung glass tone rising a fifth over the tell. Each bell has its own pitch on one scale |
| `boss.prism_choir.hymn_fire` | A sustained bright tone with a crackle, as long as the beam |
| `boss.prism_choir.returned` | The same tone slurred back down, then a clean struck bell |
| `boss.prism_choir.crack` / `silence` | A glass tick / a muffled clunk, as when you put a hand on a bell |
| `boss.prism_choir.rising_chord` | All eight pitches struck at once, low |
| `boss.prism_choir.bronze_toll` | The Ring's toll (vanilla `BELL_BLOCK` at 0.5 pitch) through a glass reverb, with glass ring-off; the phase 2 turn, and the last note of `shatter` |
| `boss.prism_choir.keynote_charge` / `keynote` | A single pure tone climbing to the key's note / a held white tone that cracks off when returned |
| `boss.prism_choir.octave` | An eight-voice crescendo, 220 ticks, a voice dropping out as each pane comes home and its bell's note holds |
| `boss.prism_choir.shatter` | A cascade of eight bursts, each a step lower, ending on the Ring's toll |
| `boss.prism_choir.flare_charge` / `flare` | A rising whine / a soft white thump |
| `boss.prism_choir.sweep` | A steady hum that rises in pitch as the beam nears you |
| `block.choir_mirror.turn` / `home` | Stone grinding on glass with a click per step / a soft chime |
| `entity.echo_bell.toll` | A small bronze ding |
| `boss.prism_choir.death` | The heart cracking from the tips, then the key ringing on the floor |

## Build plan

**Built, slice 2 (2026-12-10, #3101; written, not yet compiled or played):** the Belfry (`PrismBelfry`: eight inner
mirrors at r11 when the fight starts, eight rim mirrors at r20 at phase 2, shards, all laid through
`FightBlocks.Laid` and gone when the fight ends); `ChoirMirrorBlock` with sixteen bearings (so the rim's half-step
homes are reachable), use to turn clockwise and sneak-use counter-clockwise, a turn queue of 3, and the beam lock;
`LightBeam` (front aims, back stops, 3 reflections, stops at the first player or a solid block or shard; returned when
a pane sends it back into its singer); `ChoirBeams` (tell, hold, one hit per player per beam, a 10-tick grace between
any two of its blows); `PrismChoirSong` (Hymn, Duet, Solo and the Skyward Solo, Facet Fall, Rising Chord, Dome Focus,
the damage-taken rule by voice); `PrismChoirOctave` (both branches); `PrismChoirHeart` (Lighthouse and Twin,
Keynote, Flare, survivors' Solos); the leash (nobody within 32 for 200 ticks: it leaves and the Belfry lowers); a
GameTest of the beam rules. Departures from the plan: the tracer reads the level (a mirror is a block, so a level
is its natural index), the pane sits 1.5 over its floor (a block model can't reach 2), the path is drawn with
particles rather than a block entity renderer, and the Flare's white wash is blindness until its overlay is drawn.
Deferred to [#3199](https://github.com/cybersicilian/exilecraft/issues/3199): the echo bells and their
toll, the Dissonant split, fogged panes, the Mended Fork and tuning stone's reset, and the mirrors' own textures (art).

**Built, #3199 part 1 (2026-12-13, not compiled):** the echo bells (`EchoBellEntity`: one every 200 ticks in phase
2, cap 1, 3 or 5, a 40-tick drift to a named mirror, a radius-4 toll every 60 ticks told 20 ticks ahead, 8%, grounded
players only; all drop off at the Octave, the leash and its death) and fogged panes (`ChoirMirrorBlock.FOGGED`: the
tracer stops a beam at a fogged pane, and no hymn or Duet half sings at one). The bell is drawn as a small block of
glass until the Tolling Ring's bell model is lent to it.

**Built, #3199 part 2 (2026-12-13, not compiled, not played):**

- **The Mended Fork and the tuning stone** (`MendedForkItem`, `TuningStoneBlock`, in `PrismRegistry`): the fork used
  on the stone lodges and the Choir comes down over it; anywhere else it fizzles. The Long Noon's hall sets the
  stone on its dais (`ReachHalls.buildLongNoonHall`; the beacon over it is gone). The recipe is a Cracked Tuning Fork
  and four Prismium ingots on the stump until CelesTech's assembler format is to hand.
- **The reset**: with nobody within 32 blocks for 200 ticks the Choir leaves, the mirrors sink, clouded blocks
  shatter and the stone gives the fork back; the stone then rests 600 to 700 ticks. A kill spends the fork. A stone
  that holds a fork and finds no Choir within 64 blocks gives it back too.
- **Placed blocks** (`PrismBelfry.placed`, `PrismPlaced`): a block set within 24 of the centre clouds (white breath
  over it), stops one beam and shatters, or goes after 100 ticks; it drops as the block it was.
- **Dissonant's Discord** (`PrismChoirDiscord`, phase 4 at 15%): the `split` clip, three pools of a third each
  turning at radius 3 once in 400 ticks, the rim glazed rose, mint, sky; a Lighthouse beam returned by a glazed pane
  lights its shard for 100 ticks (whole damage; a fifth unlit); the Keynote sings at two opposite inner mirrors. One
  body and one bar: see DESIGN-CALLS. Shards and glaze are drawn as tinted light.
- **The Flare's wash** (`client/PrismFlareOverlay`): white over the screen of those the server picks, 92% at its
  peak, half gone at tick 20, gone at 60. Blindness is no longer used.
- **GameTests** (`PrismChoirGameTest`, batch `prism_choir`): phases at 65% and 30%, the 10 ticks between blows, the
  reset (fork back, mirrors sunk, the stone resting), a kill's spend, a placed block's clouding and shatter, the
  Discord's rules and the wash's curve. The rest are in `PrismChoirRulesGameTest` (#3454, below).

**Built, the leftovers ([#3454](https://github.com/cybersicilian/exilecraft/issues/3454), 2026-12-13, not compiled,
not played):**

- **The hall is the Belfry's size** (`reach/LongNoonHall`): a round floor of radius 24, the dais and tuning stone at
  its centre, sixteen floor lamps, eight reflector columns at radius 23 behind the rim mirrors' sites, a lattice of
  glass ribs up to an open oculus 22 over the floor, and the Lens-grinder's alcove moved north of the rim. A world
  with the first 25 by 25 hall gets this one the next time a Mended Fork is used on its stone.
- **The tinted lens** (`TintedLensItem`, `exile_frontier:tinted_lens`: a Prismium ingot ringed by tinted glass): set
  in a Tinkers helmet at the worktable (Exile Tinkers' slotless `tinted` modifier), its wearer is not washed by the
  Flare, and the Hollow Star's dazzle clears in 20 ticks. It does nothing carried.
- **Returning** (Exile Tinkers `ReturningModifier`, on launchers): a shot that hits a block goes once more toward the
  nearest enemy within 8 blocks it has a clear line to, at 70% damage. The Choir drops its crystal in Dissonant.
- **The burst dodge passes through a beam:** `LightBeam` does not stop at a player inside Adrenaline's burst roll
  (`Adrenaline.bursting`), so the light goes on behind them.
- **Hollow** (`PrismChoirSong.singsFar`): a hymn is camped when a player stood within 3 blocks of its mirror as its
  tell began; after three camped returns every hymn and Duet half sings at the free mirror farthest from any player
  (ties clockwise), and the Octave knocks the far third of the mirrors three steps, the middle two, the near one.
- **`/exile boss prism_choir`** (`BossCallTable`, `MendedForkItem.callNear`): over the nearest ready tuning stone
  within 24 blocks, as a fork calls it; with none, over the caller.
- **A beam is returned only by a pane that faces its singer:** `LightBeam.backInto` measured its slack on a unit
  vector, so a pane up to a quarter turn off home still returned the beam. It is measured in blocks now.
- **GameTests** (`PrismChoirRulesGameTest`, batch `prism_choir_rules`): both Octave branches, the skyward Solo (and a
  centre-facing pane returning a Solo), the Keynote's reel, Hollow's far mirror, the burst roll through a beam;
  `LongNoonGameTest` checks the hall's plan against the mirror sites.

Still not built: CelesTech's assembler recipe for the fork, and the art: the mirror pane, pedestal and shard textures,
a fogged and a glazed pane's look, the echo bell's model, the tuning stone, the Mended Fork's and the Tinted Lens's
icons (chiselled quartz, the Cracked Tuning Fork's and the Starlit Lens's icons stand in), a modifier icon each for
Returning and Tinted.

**Classes** (Exile Frontier, `boss/prism/`; every file under 600 lines, no `any`-style raw types):
- `PrismChoirEntity` (`exile_frontier:prism_choir`, extends `Monster`): phases, synced data, the damage-taken rule,
  lifecycle, drops, flag. Base health 3600 before Exile Core's level scaling and the group formula. Armour 12,
  knockback resistance 1, no gravity, `noPhysics` (the Ring's pattern).
- `ChoirBellPart` (`PartEntity<PrismChoirEntity>`), placed from `HOOP_ANGLE` each tick.
- `ChoirMoves`: the attack scheduler, with typed records per attack (`Hymn`, `Duet`, `Solo`, `FacetFall`,
  `Lighthouse`, `Keynote`, `Flare`, `Octave`) holding tell, lock and fire ticks, and the 10-tick spacing rule.
- `ChoirMirrorBlock` and `ChoirMirrorBlockEntity`: facing 0-7, turn queue, beam lock, fogged flag, fight id. A block
  entity renderer draws the pane and the guide and path lines.
- `MendedForkItem`, `TuningStoneBlock` (holds the lodged fork, returns it on reset), `EchoBellEntity` (extends
  `TollingBellEntity`'s behaviour with a target mirror and a toll), `FacetShardBlock` (temporary).
- Client: `PrismChoirModel`, `PrismChoirAnimations` (built with `Keys`), `PrismChoirRenderer` (translucent body,
  glow pass), and the echo bell renderer, which reuses `TollingBellModel` with its own texture.
- Data: the Mended Fork recipe (CelesTech assembler), loot tables, the `boss/prism_choir` flag, lang, the `#c:bosses`
  tag (for Adrenaline), and the bestiary page `data/exile_frontier/exile/bestiary/prism_choir.json` (stages: name,
  "mirrors aim", "home is the centre", "fly low", the Octave, drops).

**Shared boss primitives** (the other plans name the same ones):
- `BossArena` (centre, leash, players in reach, reset on empty, Hollow seal), `Telegraph` (a synced tell with lock
  and fire ticks and a drawn floor shape: line, ring, disc, mark), `BossPhases` (thresholds, Dissonant's change,
  invulnerable transitions), `FightBlocks` (shards, placed-block decay, risen mirrors, restored on reset),
  `MultipartBoss` (parts posed from the server's pose track).
- **New: `LightBeam` and `Reflector`** (`exile_frontier.light`). A pure tracer: given a source, a target, the
  reflectors (facing, front or back, locked, fogged, tint) and the blockers, it returns the path segments, the first
  player hit and whether the beam was returned. It has no world access, so it can be unit-tested, and it syncs a path
  for clients to draw. The Prism Reach's door puzzles ("turn mirrors to send a beam that opens doors") use the same
  `ChoirMirrorBlock` and tracer. So the Reach teaches the mirrors, and the Choir tests returning a beam. The Gleam Consort's prism lance could also move onto it.
- **New: `Toll`**, pulled out of `TollingRingEntity.toll()`: a tell, a land tick and a catch predicate (on the ground
  or off it, for the Ring's toll and Hush). The Choir needs it only for the bronze rhyme: the echo bells' small toll.

**GameTests:** the tracer (a home pane returns, a back face blocks, 3 reflections at most, a placed block blocks
once and shatters, a player body-blocks); the mirror turn queue and beam lock; phases at 65% and 30%; both Octave
branches (all returned leads to the stun, a partial return leaves surviving bells that Solo); the skyward Solo (a
player 3 blocks up for 20 ticks is the next Solo target, and a home pane returns it); the echo bell's toll catches only
grounded players; a returned Keynote reels the heart; the scheduler never lands two hits within 10 ticks; a reset returns the fork, sinks the mirrors and restores the blocks; Hollow's far-mirror
targeting; Dissonant's split at 15%.

**Scaling.** Health follows ×(1 + 0.75 × (players − 1)). **One player:** turns take 5 ticks, the Duet is one bell
(the Solo never overlaps it), the Octave scramble is 1 click per bell over 300 ticks, and the echo bell cap is 1.
**Eight players:** the Duet becomes a Trio, the Octave scramble is 3 per bell, the echo bell cap is 5, and Solos
target two players at once.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Mirrors aim in 8 facings.
- Failed Octave: surviving bells Solo in phase 3.
- Material: Prismium with Lit.

The questions as the planning pass left them:

1. **Do prism mirrors aim or bounce?** The plan has them aim: a beam leaves along the pane's facing, whatever angle
   it came in at. That makes 8 positions per mirror, "home" is one notch, and every path can be drawn and read. The
   other options are true angle-of-incidence reflection, which is more physical but makes paths hard to predict at a
   glance, or aim for the boss but bounce for the Reach's door puzzles, which teaches one rule and then tests a
   different one.
2. **What does a failed Octave cost?** The plan has the surviving bells sing Solos all through phase 3: a harder
   ending, not a wipe. The other options: the Octave repeats 300 ticks later until it is fully returned, a cleaner
   gate that adds about 20 seconds per failure, or the unreturned beams fire for 60% as a wipe-check, which is harsher
   and less fair.
3. **The boss's Tinkers material.** The plan drops Prismium with the proposed head trait *Lit* (damage from light
   level, the material's "light into power" role). The other option is a separate boss material, *Choir glass*, a
   binding whose trait splits a heal or buff to allies in line of sight. It is closer to the trophy, but it risks
   colliding with Shardglass's binding role from Act 2.
