# The Tolling Ring

**Rung / act / level band:** rung 1, Act 1, levels 5 to 12 (bestiary level 10). **Fight:** about 2.5 minutes,
2 phases (3 in Dissonant). **Status:** built (Sympathy, the Falter, Dissonant Chords, the echo at 16 ticks and
Hollow's held draw, `TollingRingResonance`, 2026-12-10, #3097, uncompiled; phases 1 and 2, Dissonant echo, Hollow lateness, fork summon; the
GeckoLib model, its idle, toll, break, death and summon clips and the bells as part hitboxes, 2026-12-03, below;
bell sorties from phase 1 and a breakable frame, #2038, 2026-12-03; the Hush, from 75% Toll, Toll, Hush, with its
bells turning out in model code (`TollingRingNotes`, 2026-12-07, #561), and the loose bell's lunge drawing back through
its hum (#2168); the toll line, the Peal, the leash and rest, and the Last Hour with its stars, 2026-12-07, #2592:
`TollingRingLine`, `TollingRingLastHour`, `StarStreak`; links 2 to 5, the Ring's own sounds and its line and star sprites are
still stand-ins). This plan is the final fight and lists what changes in that code.
**Signature verb:** be off the ground on the beat. Every toll hits everyone touching the world at once, wherever
they stand, so you read the Ring's rhythm and jump on it. Its pair, the Hush, hits everyone in the air, so you read
which note is coming as well as when.

## Who it is

The old order hung tuning crowns over their towers to hear Resonance settle after the Starfall: a hoop of bells,
each cast a little out of true, that rang when the ground beneath it was out of tune. When the towers fell, one
crown kept ringing. It keeps the hours of a service nobody remembers, and to its ear everything that stands on the
ground is out of tune. The Ledger's note in the margin: "We built it to listen. It has started to correct."

## Summon and arena

- **Summon (built).** A Cracked Tuning Fork, struck at night under open sky (`CrackedTuningForkItem`). It also
  fizzles in rain and thunder: the roster says "cloudless nights". Tuning towers (the wayside's, on the Settling
  ring's high ground, #43) are where it hung: the Ring's omen rises over each, and the tuner's log there tells of the
  fork and the clear sky. Any open ground works.
- **Arrival.** The Ring appears 14 blocks above the strike point and comes down over 60 ticks to its orbit height,
  with the summon note. It can't be hurt and doesn't attack during the arrival. Hostile mobs in reach that don't
  need to persist are shaken apart by the arrival toll (a puff and a crack). After that, natural hostile spawns
  are suppressed in reach until the fight ends, so the night's zombies never add random damage.
- **The Bell Floor.** The strike point becomes the arena's anchor. The **toll line** is a circle of radius 20 around
  it, drawn as blue-white sparks on the ground every 1.5 blocks and refreshed every 10 ticks, following the
  terrain. At the Breaking (phase 2) it shrinks to 14 over 60 ticks, and in the Last Hour to 10, each time with a
  grinding chord. Anyone **in the fight** (within 32 blocks of the anchor across, and 24 up or down) who is outside
  the line when a toll or Hush lands is caught by the **Peal**: the same hit, airborne or not.
- **Leash.** The Ring orbits the anchor, not its target, and never goes past the toll line. If nobody is in the
  fight for 200 ticks it returns to the anchor and **rests**, getting back 1% of its maximum health a second, up to
  the top of its current phase (phase 2 can't heal back into phase 1). Leaving to eat is allowed, but it costs time.
- **Anti-cheese.** Tolls come through the ground, so a bunker, a hole or a pillar top is still the ground. Water,
  lava, ladders, vines, scaffolding and a mount on the ground all count as touching the world. Anyone who stays in
  the air (towering, slow falling, gliding) is what the Hush is for. Ranged players can't camp past the line,
  because of the Peal.
- **Blocks placed mid-fight** stay. Nothing in the fight breaks them, and the Ring and its bells pass through them.
  Strike circles are drawn over them too. The fight never changes terrain, because it can be
  summoned beside someone's base.
- **Ending.** It fades at dawn (built), and only one Ring can be awake within 128 blocks (built). Hollow seals the
  arena (see Resonance modes).

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The fight never changes terrain, since the
Ring can be called beside someone's base, so its tolls break nothing. **At rest** (home at its anchor with nobody in
the fight, until dawn takes it) it tolls the hour: one deep note each game hour, heard across its valley, its bells
swaying. **In the fight** each toll shivers the ground: a ring of dust runs out from the anchor on the beat, and loose
snow and leaves shed their particles. The shiver is shown and changes nothing; it puts the beat under your feet as
well as in your ears.

## Model

**Silhouette:** a crown of eight bronze bells hung from an iron hoop, with a great tenor bell hanging under the hub
and a snapped chain rising from it into the sky. It is a chandelier hanging from nothing. **Size:** 98 px across
(6.1 blocks) and 65 px tall (4.1 blocks) with the chain, 2.8 blocks without it. This is the batch 05b model grown by
half again, with the tenor bell and the chain added, so it reads as a rung-1 boss from 30 blocks away.

The part tree is below. Heights are px above the entity's feet (the tenor's clapper). Boxes are W × H × D. Every
size is a whole pixel; the art branch's hoop side length (21.9 px, computed) is rounded to whole pixels here.

```
root
└ ring                     pivot (0, 41, 0); turns 0.02 rad a tick (built)
  ├ hub                    10×6×10 at 37–43; underside window on the glow layer
  │ ├ rivet ×4             2×2×2 on the top corners, 43–45
  │ └ sky_chain            three links, 2×7×5 / 5×7×2 alternating, 45–65; the top link a snapped 2×4×5 half
  ├ spoke_0..3             33×3×3 from the hub's edge to the hoop, 40–43, at 0°, 90°, 180°, 270°
  ├ hoop_0..7              32×4×4 at 39–43, apothem 38.6 px (vertices at radius 41.8)
  ├ bell_0..7              pivot at a hoop vertex, yoke top at 39 (one shared cube list, two UV sets)
  │   yoke beam 10×2×3 (37–39) · posts 2×4×2 ×2 (33–37) · crown 6×2×6 (31–33) · shoulder 8×4×8 (27–31)
  │   waist 10×5×10 (22–27) · lip 14×3×2 ×2 + 2×3×10 ×2 (19–22) · clapper rod 2×4×2 (17–21) · ball 4×3×4 (14–17)
  └ tenor                  pivot under the hub at 37
    ├ link_0..1            2×6×4 / 4×6×2 (25–37); link_2..5 hidden, shown in the Last Hour (no stretching)
    └ tenor_bell           hanger 4×4×2 (21–25) · crown 8×3×8 (18–21) · shoulder 12×5×12 (13–18)
                           waist 16×7×16 (6–13) · lip 20×4×3 ×2 + 3×4×14 ×2 (2–6) · ball 5×4×5 (0–4)
```

- **As built (2026-12-03):** a GeckoLib model with this tree, made by `tools/textures/boss_drafts/tolling_ring_rig.py`
  and painted and baked by `tools/textures/bosses.py` like the Slag Regent and the Gale Orrery (bones `ring`, `hub`,
  `hub_window`, `chain_0..2`, `spoke_0..3`, `hoop_0..7`, `bell_N` with `bell_N_yoke`, `bell_N_clapper` and
  `bell_N_glow`, `tenor`, `tenor_bell`, `tenor_clapper`). Each bell is turned so its yoke lies along the hoop and it
  swings out and in. Every clapper (the loose bell's too) hangs free in its bell, a gravity pendulum (anim.py's
  hangs; Ian, 2026-12-03: "The clapper in the tolling bell should be separate"): it stays plumb as the bell tips, lags
  each swing and is knocked along by the lip 28° off the bell's axis (24° in the tenor). The loose bell's lunge runs on
  0.4 s at rest while its clapper rings down. The tenor's links 2 to 5 for the Last Hour
  wait for that move.
- **Texture:** the HD skin `geo_paint` paints at two texels a pixel (`bellbronze`, `iron`, `blackened_iron`), not
  hand-laid UVs: the six bells that ever break carry Resonance crack forks, the rest only verdigris.
- **Palette (Acts 0 to 3):** bronze #6B4A2B, #9C6B3C and highlight #C99A5B; verdigris streaks #4F8F7A where rain
  ran off the lips; riveted iron #4A4A4F and #6E6E74 for the hoop and chain; warm brown rust at the hoop joints.
- **Glow layer** (Resonance blue-white #CFE6FF; as built, the skin's glow mask, GeckoLib's glowing layer):
  - The hub's underside window pulses once a beat.
  - The cracks on the six breakable bells always glow, so the group can see which bells will come loose.
  - The inner lips of the bells light while a toll or Hush is drawing.
  - As built (#2088): the frame reads at night. A Resonance rim runs under each hoop segment and along each spoke
    (`hoop_N_rim`, `spoke_N_rim`), and Resonance forks run through the hoop's and spokes' iron. The model
    (`TollingRingGeoModel`, a `BossGeoRenderer.GlowStrength`) keeps the rims at 40%, runs a pulse round the hoop once
    every 2 s, breathes the spokes on the beat, and flares the whole frame through a toll's, a drop's or a swoop's
    tell. Embers in the joints are not built yet.
- **Multipart:** yes. The ring turns, so one axis-aligned box can't match what is drawn.
  - The main entity box covers the hub and tenor: 1.4 × 2.8 blocks (built).
  - As built, each bell on the hoop is one of Monster Expansion's part hitboxes on its bone (`boss/parts`, as the
    Regent's and the Orrery's), not a NeoForge `PartEntity`. The idle that turns the ring runs on the world clock on
    the server's hitboxes and on every client, so a bell is hit where it is drawn. Hits on a bell pass to the Ring
    (hitzone 1.0).
  - The six cracked bells (0, 1, 2, 4, 5, 6) break off at 7.5% of the Ring's health taken on them. One knocked off
    before its phase never rises as a loose bell (DESIGN-CALLS, "The Tolling Ring on boss parts"); at its phase the
    bells still on break off as before. Bells 3 and 7 never come loose, but like every part they are destroyed at
    full damage, 20% of the Ring's health taken on them (Ian, 2026-12-03).
  - The frame is parts too (#2038; Ian, 2026-12-03: "the tolling_ring's frame should be damageable"). The eight hoop
    segments and four spokes are hitboxes on their bones (the 4 px and 3 px bars stand at least 0.4 blocks thick to
    hit), plain iron (hitzone 1.0), each destroyed at 6% of the Ring's health taken on it (the Slag Regent's plates'
    share), so a group can cut a segment while its bell is out on one sortie. Bell N hangs on hoop
    segment N (from its corner to the next): cut that segment and the bell is grounded. On the hoop it falls off;
    out on a sortie it can't come home and drops silent where it is. Either way it is knocked off and never rises
    as a loose bell, so the frame's verb is cutting the hoop to ground the bell you fear. The hub and tenor stay the
    Ring's own box.
  - Damage cracks spread over the hub, chain and tenor as its health falls, and over each bell, hoop segment and
    spoke as it takes its own hits (`BossCracks`, `tolling_ring_cracks.png`).
- **Loose bell:** the same bell cubes with a snapped 2×3×2 yoke stub and the cracked bronze. Its entity is 0.9 × 1.5
  (built). Its GeckoLib model sways as it hunts and lunges (draw back, ring forward) with its mouth lit. A bell out on
  a sortie flies as the same entity, still the Ring's; while it's out its hook on the Ring's model hangs empty.

```
side view, low hang (feet 0.5 block above the ground)
                 ‖  snapped chain
              ┌──┴──┐ hub
   ═══╤═══════╪══╤══╪═══════╤═══  hoop
     ╱█╲      │ ╱██╲│      ╱█╲     bells, lips at 1.4 blocks
    ▔▔▔▔▔     ╱████╲      ▔▔▔▔▔
             ▔▔▔▔▔▔▔▔  tenor, lip at 0.6 blocks
```

## Animations

Ids from 70 up are per entity class, so they don't clash with the Keeper's.

| Animation | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | client, always (built) | 40, loops | Bells sway ±6° in a ripple a beat apart; hub glow pulses on each beat (from synced `BEAT_ORIGIN`) |
| arrival | synced `STATE` ARRIVING | 60 | Ring level, bells hanging still, sky chain taut, glow at 30% rising to 100% |
| toll | event 70 (built) | 32, impact at 20 | Bells draw back −24° by tick 10, swing through +42° at 20, settle (built) |
| toll hold (Hollow) | tell at 20 + late, event 70 at 20 before impact (built, #3097) | late, then 32 | The tell (sound, circles) comes on time; the toll clip waits, so the swing-through lands as always. A quivering hold clip is art (#3097) |
| hush | event 71 | 32, impact at 20 | Bells turn mouths out to 75° and shiver ±3° at 4 Hz; tenor rises 4 px into the hub |
| hourstrike | event 72 | 40, impact at 30 | Ring leans 12° toward the mark, bells flare out 20°; it drops at 30 and bounces 2 px |
| drop (built, the Hourstrike) | event 72 | 81, impact at 36 | Bells drawn out −28° and quivering, a −12° flare as it falls, a +38° ring on landing, the tenor drawn up 3 px; it bounces and hangs limp from 42 |
| swoop (built) | event 73 | 90, dive 30 to 50 | Leans back −14° as it pulls up the lane, dives nose first +15°, bells flared out −32° and fluttering on the run, swing in +30° at the end, then hang limp |
| low hang | synced `STATE` LOW | 40 / 20 | Ring tilted 6°, bells still, a hum |
| breaking | `PHASE` 1→2 (built, extended) | 80 | A full peal ripples round the hoop twice (40); then the breakable bells snap and fall (built `breakOff`) |
| falter | synced `STATE` FALTER | 100 | Hoop tilts 15°, bells hang limp, turning stops, glow dims to 30% |
| last hour | event 76 | 310 | Tenor drops 24 px as links 2 to 5 show; the ring rises; one stroke swing per stroke (reuses toll and hush) |
| death | vanilla event 3, extended (built, #2084) | 110, holds | Each bell rings a last damped swing and falls still, one every 4 ticks round the hoop; the hoop cracks at 36; the chains whip and it drops from 50, crashes at 64 tilted, bells splayed, hoop sagging; the wreck breaks apart at 110 |
| bell hum (loose) | synced `LOOK` on the bell (built) | 15 | Bell shivers ±5°, its lip glows (model code, no clip) |
| bell lunge (loose) | event 4 (built) | 12 | Draws back and rings forward (built, cut from 0.6 s to 12 ticks to match the lunge) |

## Attacks

Damage is a share of an on-band Act 1 player's health, about 24 after Act 1 armour. No attack takes more than
40%. After any hit from the Ring or its bells, that player has 20 ticks of grace from this fight's damage, so two
mistakes in a row still leave a window to act. Each attack has its own damage type, so a death message names the
mistake: "was caught on the ground by the Tolling Ring".

**As built (2026-12-03, Ian: "more dynamic, fluid, and exciting fights", the Slag Regent's model):**

- **Its phrase.** It hovers 4.5 blocks over its target, circling at 6 (5 from the Breaking), its bells out of a
  sword's reach, and tolls every 70 ticks (50 from the Breaking). The beat after an odd toll it sends a sortie; after
  an even one, a big slow swing, the drop and the swoop in turn. A move or a reel holds the phrase; when it is back
  up, the next toll's tell comes 15 ticks later. Every toll shakes the ground a little. The toll strikes alike in every
  phase (6): the phases add verbs, not damage.
- **The drop** (`TollingRingDrop`, the Hourstrike): a low warning toll, a circle of radius 3.2 marked round its
  partner's spot; it glides over it, holds, and drops at 36 ticks. Everyone in the circle takes 30% and is thrown
  out; shake and hit-stop. It hangs 0.4 blocks off the ground for 45 ticks, its bells at head height, then rises.
- **The swoop** (`TollingRingSwoop`): a low warning toll and a lane 6 wide marked from a run-up at least 10 behind
  its partner to 4 past them; it pulls back up the lane, leans back, dives at 30 and runs the lane low until 50,
  striking everyone it passes for 25% (thrown aside, shake, hit-stop). It hangs at the far end 40 ticks, then rises.
  Step out of the lane; a jump doesn't clear it.
- **Strings** (`TollingRingCombos`, `BossCombo`): one move in phase one, two from the Breaking, three Dissonant. At
  each blow it reads its partner: far (10 or more) gets the swoop next, near the drop. A string read clean leaves it
  hanging dazed 20 ticks longer.
- **Punishes** (`TollingRingPunish`): whoever stands under the crown 40 ticks gets the drop; whoever hangs back 13
  or more for 40 ticks gets the swoop. Never while a toll is told.
- **The Breaking** (its phase beat): it reels 40 ticks, the ground shakes, the cracked bells break away and the bells
  still on the hoop ring out in turn round it, each lower. The loose bells rise from where each hung.
- **Loose bells** (#2083, `TollingBellEntity`): each is its Ring's by UUID, saved with it. A loose bell circles its
  player 4.5 off and 1.2 over their head, all one way round, keeping 2.5 from the other bells and 3 from every
  player. When the Ring allows (no drop or swoop being told, landing at least 12 ticks from a toll, its echo or
  another lunge, and the attack director's word), it hums 15 ticks, lip lit and shivering, while sparks draw its line
  through the player's chest; then dashes the line in 8 ticks (20%), and rests 30 ticks at the far end, low enough
  to hit. The Ring's shield counts only its own bells. With the Ring dead, gone at dawn or missing 30 ticks, every
  bell shivers up to 24 ticks, drops and breaks in its own shards; one struck down bursts at once.
- **Fairness:** every blow follows a toll (or a bell's hum), the drop's and swoop's tells are 1.8 and 1.5 s with a
  mark on the ground, and every big move ends low and limp for 2 s or more.
- **Death** (#2084, `TollingRingDeath`, 110 ticks): the bells fall silent one by one round the hoop, each a last
  note a step lower, lit for it and then dark; the hoop cracks at 36; it drops from 50 to the floor and crashes at 64
  (a big shake, the last toll); the toll runs out over the ground in seven widening rings; the wreck breaks apart
  into shards and dust. The model holds the ring's turn where death found it.

### Phase 1, the Hours (100% to 50%)

The Ring orbits the anchor at radius 6, 6 blocks up, and keeps time. A soft wooden tick sounds every 10 ticks and
the hub pulses with it. A bar is 70 ticks (seven beats), and the toll lands on the seventh beat.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Toll** | Bells draw back, inner lips light, a low bronze swell (`toll_draw`), orange sparks in a ring at every player's feet: 20 ticks. The first toll of the fight has 40 ticks. | Everyone in the fight touching the world takes the shockwave | Jump so you're off the ground at impact (feet 0.4 above any surface: from 1 to 11 ticks after a jump) | 25% (the first toll 12%) |
| **Low hang** | Follows every toll | The Ring sinks until its feet are 0.5 blocks up, bell lips at 1.4, and hangs for 40 ticks | It isn't an attack: it's melee's window, and ranged players get it too | none |
| **Hourstrike** (every second bar, landing 35 ticks after a toll) | A circle of radius 3 in sparks round one player's spot, fixed once drawn; the Ring leans over it (`hourstrike_draw`, a rising iron creak): 30 ticks | The Ring drops onto its footprint with a crash, then low-hangs there for 40 ticks | Step 3 blocks out; it takes players in turn, skipping anyone hit in the last 40 ticks | 30% |
| **Bell sortie** (built, #2038; every second bar, from the beat after the toll) | It picks the next player in reach in turn; the hooked bell nearest them shivers, its lip lights and it hums (`BELL_RESONATE`, high), while a line of sparks runs from it to the spot it will strike, their feet as the hum began: 15 ticks | It unhooks and flies the line in 10 ticks, striking anyone it passes within 1.2 blocks once; it rests 30 ticks where it lands, then flies home, harmless | Sidestep the line. Hit it while it rests: the blow lands on the Ring as a blow on that bell, cracking it. Or cut its hoop segment while it's out and it lies silent | 20% |
| **Hush** (from 75%: every third toll becomes a Hush) | Bells turn their mouths out, a high glassy ping (`hush`), blue-white sparks in a ring at every player's **head** height: 20 ticks | Everyone in the fight who is **in the air** takes it | Stay on the ground; don't jump | 25% |

The order is fixed, so it can be learned: Toll, Toll, Hush. The tells differ in sound (low swell or high ping), in
where the sparks are (feet or head), in colour (orange or blue-white) and in what the bells do (swing or turn out).

**The Breaking (at 50%, 80 ticks; the Ring can't be hurt).**
1. It stops, rises to 10 blocks above the anchor, and rings a full peal twice round the hoop.
2. The toll line grinds in from 20 to 14.
3. The four cracked bells (0, 2, 4 and 6, as built) snap and fall onto four marks drawn 20 ticks before they land.
   The marks are 1.5-block circles at radius 8 around the anchor; a bell landing on you does 20%.
4. The bells rise as loose bells. A cracked bell out on a sortie at the Breaking doesn't fall: its chain snaps where
   it is and it hunts from there (built, #2038).

### Phase 2, the Peal (50% to 0)

A bar is now 50 ticks; the low hang is 20 ticks and the phrase is the same. Hourstrike comes every third bar.

| Attack | Tell (ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Toll / Hush** | As in phase 1, still 20 ticks | As in phase 1, on the 50-tick bar | As in phase 1 | 30% / 30% |
| **Bell sortie** (built) | As in phase 1, every bar, by the bells still on the hoop | As in phase 1. A cracked bell out at the Breaking snaps its chain and hunts as a loose bell from where it is | As in phase 1 | 20% |
| **Loose bells** (four; the Ring takes a fifth of damage while any rings, built) | A bell shivers, its lip glows, and a rising hum comes from where it is (`bell_hum`, positional): 15 ticks | It lunges 6 blocks in a straight line in 8 ticks, then rests 30 ticks where it stopped | Sidestep the line. Hit it while it rests: 51 health for four players | 20% |
| **Sympathy** (built, #3097) | During each toll's 20-tick draw, every loose bell's lip glows blue-white and it rings with the draw | When the toll lands, each loose bell rings too, in a 3-block sphere | Be 3 blocks from any bell at impact. Jumping doesn't save you, distance does | 15% |
| **Falter** (when the last loose bell falls; built, #3097, no clip yet) | The Ring cries a cracked hum (`falter`) and drops | 100 ticks low and limp: no attacks, no shield | Everyone in, the big damage window | none |

Loose bells never start a lunge in the 20 ticks before a toll; they glow for Sympathy instead. You never have to
sidestep a lunge and jump at once. After the Falter the Ring rises back to its orbit and runs the phase 2 phrase
again (Toll, Toll, Hush on the 50-tick bar, Hourstrike every third bar) with its shield off, until the Last Hour.

**The Last Hour (at 15%, once).** It is described under The memorable moment. If the group doesn't bring it down
in time, the Hour lands and the Ring goes back to the toll/Hush bar with its shield off until it dies.

### Scheduling rules (true of every phase)

- Two impacts on the same player are always at least 15 ticks apart, except a toll and its Dissonant echo.
- A tell is never shortened by another attack, and an attack never starts while its own tell would overlap the
  tell of the same kind.
- Hourstrike never marks a player who is outside the toll line, or who is still in grace.
- Group size: one Hourstrike target per four players. Loose bells come at 2 for one player, 4 for two to five, and
  6 for six or more (every cracked bell breaks at phase 2; Dissonant's phase 3 then breaks the two whole bells, 3
  and 7, which crack open on the glow layer first). Bell health is ×(1 + 0.375
  × (players − 1)). Ring health is the pack's ×(1 + 0.75 × (players − 1)).
- Health: 1000 for one player, 3250 for four, 6250 for eight (2026-12-06, Ian: raise bosses to the yardstick's
  window, [yardstick.md](../progression/balance/yardstick.md)). The first figure, 480, started from four players at
  about 16 damage a second together and 100 seconds of exposed time; the window asks 3-6 minutes solo at 40% uptime. A GameTest with scripted damage
  checks it before playtest tunes it.

## The memorable moment

**The Last Hour, and the first star.** At 15% the Ring stops everything else.
1. It rises to 10 blocks over the anchor. The toll line grinds in to 10. The tenor bell drops on its chain until
   its lip is 2 blocks above the ground, at the anchor, in reach of every melee player.
2. The shield is off and the bells stop hunting: any loose bells still alive return to the hoop.
3. It strikes twelve. The phrase is fixed, and it is the one the group has been learning all fight:
   - strokes 1 to 4 are tolls 30 ticks apart;
   - stroke 5 is a Hush;
   - strokes 6 to 8 are tolls 25 ticks apart;
   - stroke 9 is a Hush;
   - strokes 10 to 12 are tolls 20 ticks apart.
4. Every stroke has its normal 20-tick tell and does 25%. With each stroke a star streaks across the sky. A
   melee player jumping each toll falls on the tenor and lands a vanilla critical hit, so the rhythm the group
   has been surviving becomes the rhythm it hits with. The twelve take 310 ticks.
5. If the twelve end with the Ring alive, the twelfth is the Hour: a 40-tick tell with every bell and the tenor
   swinging, and 40% to anyone on the ground. The fight goes on.

The death plays the same whether it comes in the Last Hour or after it:
1. The bells fall silent one at a time round the hoop.
2. The hoop comes apart into its eight segments, and the tenor drops and sticks in the ground at the anchor, where
   the loot spills.
3. Then the first star of the Second Starfall falls: a long streak from the zenith to the horizon, with a distant
   whistle and, seconds later, a far thump.
4. The `boss/tolling_ring` flag (built) starts Starfall craters. The first crater lands where the streak pointed,
   200 to 400 blocks out, so the group's next trip is in front of them as they stand there.

It's built from the synced `STATE` LAST_HOUR, event 76, the reused toll and Hush tells, and a `StarStreak` effect
entity (server-spawned, client-drawn, no hitbox) that the crater event takes its direction from.

As built (#2592): the Ring hangs 3.5 blocks over the anchor through the Last Hour, not 10, so that its tenor, dropped
24 px in model code, has its lip 2 blocks off the ground and in reach (its hitbox is the hub and tenor). The Hour lands
40 ticks after the eleventh stroke, not 20, so its 40-tick tell starts as the eleventh lands and never runs over another
tell; the twelve take 350 ticks. The strokes are shares of each player's health, so the Ring's damage types
(`toll`, `hush`, `peal`) never scale with difficulty, and a shield doesn't stop them. All twelve stars streak on one
bearing, and the crater comes down that way.

## Difficulty and fairness

**A first attempt (four players, on-band, Standard).** Phase 1 goes well once the first warning toll has taught the
jump. Most groups jump the first Hush at 75% and lose a quarter of everyone's health. Phase 2 is where groups die:
- The loose bells chase the melee players, so Sympathy catches people who jumped perfectly but stood beside a bell.
- Players who panic-hop drain their stamina (5 a jump, no regeneration while spending, Exile Core) and then can't
  sprint out of an Hourstrike.
- The Last Hour's fifth stroke, a Hush in a run of tolls, catches anyone jumping by habit.

The expected first attempt dies in phase 2 or the Last Hour at 10 to 30% health.

**What mastery looks like.** A group that has learned the phrase:
- jumps only on tolls, so its stamina stays full;
- kills the bells in their rests instead of chasing them;
- spends the Falter all in;
- crits the tenor through the Last Hour and kills it before the twelfth.

Such a group takes perhaps a third of the damage and finishes in about 110 seconds instead of 150 or more.

**Why each death reads as the player's own.**
- Every hit has a tell of at least 15 ticks (20 for the Ring, 15 for a bell's hum, 30 for Hourstrike, 40 for the
  Hour), and the same tell always means the same attack.
- Tolls and Hushes hit everyone in the fight, so there is no off-screen surprise, and each has a sound you can hear
  through walls.
- No attack takes more than 40%. Grace and impact spacing mean nothing can land twice inside 15 ticks.
- Hitboxes are the drawn bells and tenor.
- Melee and ranged both get the low hangs, the Falter and the tenor. Neither is safe from the Peal or the bells.

**The hardest combination and its way out.** In phase 2, an Hourstrike circle lands under you 25 ticks before a
toll while a loose bell, glowing for Sympathy, rests 2 blocks away. The way out: sprint 3 blocks out of the circle
on the side away from the bell (8 ticks), then jump the toll. The bell can't lunge during the draw, and the
Hourstrike's impact and the toll's are 25 ticks apart. Hollow adds the held draw on top: watch the swing, not the
clock.

## Adds

**Loose bells** (built: `TollingBellEntity`, own model). Four break off at the Breaking, and they are the shield.
- Each hunts its nearest player, drifting at 0.15 blocks a tick between lunges, with a lunge cooldown of 60 ticks.
  It hums 15 ticks before each lunge, and it rings in Sympathy with every toll.
- 24 health for one player (51 for four), plus the 0 to 1 bell shard drop (built). They are capped by the hoop:
  at most 6 ever, and only 4 at once in Standard.
- They no longer expire after 2400 ticks while the Ring is awake (today, kiting them for two minutes drops the
  shield). They go when the Ring dies, fades or reaches the Last Hour.
- They no longer pass on contact hits every 20 ticks: the lunge is their only attack.

## Resonance modes

**Dissonant (built in part): phase 3 at 25%, then the Last Hour at 10%.**
- **Echo tolls (built):** every toll rings twice. The echo moved from 13 to 16 ticks (2026-12-10) after the first, so a held
  jump or a second press clears it. Its tell is a second ring of sparks just outside the first. 20%.
- **Two more bells (built):** bells 1 and 5 snap off, and the shield returns while they ring.
- **Chords (built, #3097):** two loose bells stop, and over 20 ticks a dotted blue-white line draws between them at knee
  height (0.5 blocks), up to 10 blocks long. The line holds solid for 100 ticks and then fades. Jump over it or go
  round it. 15%. Only one chord is up at a time; this is the roster's "bells ring in pairs".
- When both bells fall, there is a second Falter of 60 ticks (built).
- Adrenaline (Exile Core, on in Dissonant) gives every player one dodge through any of it.
- **Dissonant-only Tinkers modifier: Afterring.** A hit rings again on the same target 16 ticks later for 25% of
  its damage. Bellbronze's own trait, Tolling, rings nearby enemies, so Afterring is the delayed repeat on one
  target instead: a different role.

**Hollow: "Count the beat and it drags the beat."**
- Built: after a toll everyone cleared, the next lands 4 to 11 ticks late. The change is to make the tell honest.
  The bells now hold at the top of their draw (event 70 then 73), and the swing-through always starts exactly 10
  ticks before impact. Players who jump on the swing are never caught; players who count are.
- The arena seals: the 32-block edge of the fight becomes a wall of sound that pushes players back in, with no
  damage. Resting is off. Dawn still ends it.

## Drops

| Drop | First kill | Repeat kills |
| --- | --- | --- |
| Tuned Core (opens the brass tier; built) | 1 for each player in the fight | 1 |
| Bellbronze ingots: Tinkers head material, trait Tolling (hits ring nearby enemies), as in `material-roles.md` | 6 to 12 (built) | 6 to 12 |
| Bell shards (fork and Clapper Charm crafting; built) | 3 to 6 | 3 to 6 |
| Trophy: the Tolling hammer head (a Tinkers hammer head in Bellbronze with its own cracked-bell look) | 1 | 10% |
| Clapper Charm (accessory: a second jump that rings nearby enemies) | 1 for each player in the fight | 25% |
| Apotheosis gem, common rarity | 1 | 1 |
| Garnet beads (built, not compiled: fixed beads named in `entities/tolling_ring.json`, one roll per fighter, split by the `boss/tolling_ring` first-kill flag; #3487) | 60 for each player | 40 for each player |
| Afterring modifier (Dissonant and Hollow only) | 1 | 20% |

No finished weapons or armour. The Clapper Charm's second jump makes later kills easier, which is the point of a
signature accessory.

## Sound

Each is a `SoundEvent` under `exile_frontier:boss.tolling_ring.*`. Until the art pass makes them (`tools/sounds`
has the generator pattern), placeholders are vanilla `BELL_BLOCK` and `BELL_RESONATE` at the pitches given.

| Sound | What it is like |
| --- | --- |
| `summon` | A low note that rolls across the hills (placeholder `BELL_RESONATE` 0.7) |
| `beat` | A soft wooden tick from the hub, once every 10 ticks, quiet (note block hat, 0.3 volume) |
| `toll_draw` | A low bronze swell rising over 20 ticks (`BELL_BLOCK` 0.5) |
| `toll` | A deep strike with a sub-bass thump you feel (`BELL_BLOCK` 0.8 and a `GENERIC_EXPLODE` tail at 0.2) |
| `hush` | A high glassy ping that rises, clearly not a toll (`BELL_BLOCK` 2.0 and an amethyst chime) |
| `hourstrike_draw`, `hourstrike` | A rising iron creak, then a dropped-chandelier crash |
| `peal` | Eight notes falling round the hoop, for the Breaking and the death |
| `snap` | A metal crack as a bell breaks off |
| `bell_hum`, `bell_lunge` | A loose bell's rising hum (positional, 16-block range), then a short clang |
| `sympathy` | A thin ringing at the same pitch as the toll |
| `falter` | A cracked, dying hum |
| `line_contract` | A grinding chord as the toll line moves in |
| `stroke`, `the_hour` | The tenor's stroke, lower than any toll; the Hour, all bells and the tenor at once |
| `star_fall` | A distant whistle, and a far thump about 3 seconds later |
| `drop_iron` | The drop's slam into the floor, iron on stone (stand-in anvil landing, #2163) |
| `crash_iron`, `hoop_crack` | The crash's iron when it falls dead; its hoop cracking at the joints (stand-ins: anvil landing, anvil breaking) |
| `swoop_rush` | The swoop's dive, a rush of air through the bells (stand-in phantom swoop, in the clip's effects) |

## Build plan

**Prerequisite:** merge `claude/frontier-art-14` (models, `Keys`, `TollingRingBells`, events 70 and 4, `GlowLayer`)
and `claude/frontier-playtest-9` (`TollingRingGameTest`, `TestPlayers`). This plan builds on both.

**Changes to the code as it is:**
- `TollingRingEntity`:
  - Becomes a state machine: synced `PHASE` (built) plus synced `STATE` (ARRIVING, ORBIT, LOW, BREAKING, FALTER,
    LAST_HOUR), synced `LINE_RADIUS` and synced `BEAT_ORIGIN`.
  - Orbits the anchor (radius 6, 6 up) instead of the target (radius 9, 7 up), with the low hang after each toll.
  - Replaces `playersInReach()` (a box around the moving Ring) with the arena's in-fight set.
  - `toll()` uses "touching the world" instead of `onGround()`.
  - The first toll gets 40 ticks; the 70/50 periods stay.
  - Replaces `bellsRinging()` (any bell within 48 blocks) with the Ring's own list of bell UUIDs.
  - `ECHO_TICKS` goes from 13 to 16 (built). Hollow's `lateBy` gets the hold and release (built: the toll clip
    starts at the release, event 70, since 73 is the swoop's).
  - Health goes from 320 to 1000 before scaling (the yardstick's low end, 2026-12-06). `ATTACK_DAMAGE` is unused and goes.
- `TollingBellEntity`: hum, lunge, rest, Sympathy and chord behaviours replace its contact hit (built). It keeps its
  owner's UUID, and no longer expires while the owner is awake.
- `TollingRingBells` becomes `TollingRingGeometry`: bell vertex positions, part offsets turned by the ring's
  rotation and pose, and which bells break when (built). It is shared by the server parts, the model and the tests.
- `CrackedTuningForkItem`: fizzle in rain or thunder, `setArena(strike point)`, start the arrival.
- `FrontierRegistries`: the ring 1.4 × 2.8 with eight `TollingBellPart`s; the loose bell 0.9 × 1.5.
- Client: the final `TollingRingModel` and `TollingBellModel` geometry (above); `TollingRingAnimations` gains
  hush, hourstrike, hold, falter, last hour and death.
- Data:
  - Cut (2026-12-10, #3097): `exile/boss/tolling_ring.json`. No boss reads a tuning file; the tells and shares stay
    as named constants beside the code that uses them, as every other boss keeps them.
  - Damage types `toll`, `hush`, `peal`, `hourstrike`, `sympathy`, `bell`, with death messages.
  - The loot table gains the trophy, charm, gem, bead and Afterring rows.
  - `sounds.json` and lang.
  - The bestiary page's behaviour text.

**Shared boss primitives** (a `boss/kit` package; Keeper, Regent and Orrery adopt them in a follow-up issue):
- `BossArena`: anchor, toll-line radius as synced data, in-fight set, leash, resting capped at the phase's top,
  spawn suppression, and the Hollow seal (this is #183's seal). The built `LEASH` constants fold into it.
- `Telegraph`: a scheduled attack with tell ticks, an entity event, an impact callback and a scheduler that enforces
  15-tick impact spacing. In GameTests it logs tell and impact ticks.
- `TelegraphRing`: the spark circles (at feet, at head, a strike circle, a chord line) used by the Ring,
  the Regent's wave and the Keeper's pour.
- `Grounded.touchingWorld(player)`: ground, fluid, climbable, mount on the ground, feet within 0.4 of a surface.
  The Regent's wave uses `onGround()` today and has the same holes.
- `BossGrace`: 20 ticks of grace for each player after a hit from a boss source; no stun-lock.
- `BossScaling`: health and add counts by players in the fight, counted at the start of each phase. No scaling
  exists in code today.
- `BossParts`: multipart hitboxes over NeoForge `PartEntity`, with positions from a shared geometry class.
- `AddShield`: the built "takes a fifth while adds live" (the Ring's bells, the Orrery's planets), keyed to owned
  UUIDs.

**GameTests** (extending `TollingRingGameTest`):
1. A toll hits players on the ground, in water and on a ladder, and spares an airborne one.
2. The first toll's tell is 40 ticks and does half damage.
3. A Hush hits airborne players and spares grounded ones.
4. The Peal hits outside the line.
5. A player hit by a toll is spared its echo (grace).
6. Every impact comes at least its declared tell after its event (the `Telegraph` log), and the Hollow release is
   always 10 ticks before impact.
7. Four bells at 50%, the shield holds while one rings, and the Falter starts when the last one dies.
8. Health is 1560 with four test players.
9. Resting stops at the phase's top.
10. No natural spawns in reach.
11. The Last Hour runs twelve strokes in the fixed order.

**Bestiary:** update `tolling_ring` and `tolling_bell`'s behaviour lines to name the Hush, Sympathy and the Falter.
Add the sketch of the final silhouette at stage 1.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Model: grows to 6 blocks with the tenor and chain.
- First-kill core and drops: one per player present (ladder-wide).
- Slag wave: cut (ladder-wide).

The questions as the planning pass left them:

1. **The verb overlaps the Slag Regent's.** Its slag wave is also "jump it, or step through a gap" (built). (a) The
   Regent drops the jump and keeps only the gaps: step through the wave. (b) Both keep jumping, and the Ring's verb
   is the rhythm and the Hush, not the jump. (c) The Ring changes verb. This plan recommends (a).
2. **Model size.** (a) Grow the batch 05b model to 6 blocks with the tenor and chain, as above: a redraw of the
   texture and new parts. (b) Keep the 4-block batch 05b model and add only the tenor: it is cheaper, but the bells
   are 10 px and read small from 7 blocks up. This plan recommends (a).
3. **First-kill drops for each player.** The plan gives each player in the fight a Tuned Core and a Clapper Charm on
   the first kill, so nobody has to re-summon for a gate item. (a) Do that, for every boss. (b) One of each per kill,
   and the group shares or re-fights. The answer should hold pack-wide.
