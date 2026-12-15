# The Echoes of the fallen stars

**Rung / act / level band:** Afterlight (optional, after the Hollow Star, past rung 10), Act 10 (the final act) in the Dark Realm, monster
level 100 (band 95-100). **Fight:** three separate fights, any order, each 5-6 minutes (target 5.5 for four on-band
players), 3 phases each (100-50%, 50-25%, 25-0%), as the Reach bosses before them; Dissonant changes the third.
**Status:** new (issue #182).
**Signature verbs, one per Echo:**
- **The Remembered Fall: live three seconds ahead.** Its ghost does every attack exactly 60 ticks before the star
  does, in the same place, so you dodge what you saw three seconds ago while you watch what comes next.
- **The Broken Chord: stand together or stand apart, on its call.** Each note it plants says how many of you must
  share it, or that the player it circles must be left alone, and the chord only holds if the group sorts itself.
- **The First Voice: strike the first voice.** It stands among identical answers that repeat everything it does a
  beat later, clockwise. The one that moves first is real, and only it can be hurt.

Checked against the ladder: not the Tolling Ring's beat, the Warden's noise (that is the players' sound), the
Escapement's stopped moment (time never stops here; the ghost runs ahead), the Gleam Consort's afterimage (a 20-tick
blink tell, not a planner), the Wither's and the Dragon's pins, the Prism Choir's returns (nothing is sent back
here), or the Archon's trick (he pulls players to where they stood 5 s ago; the Fall shows its own future).

## Who it is

When the Hollow Star fell, its shell broke and the hoard spilled: every star it had drawn back, freed at once. Most
went home to the sky. Three could not. They were the first the order ever rang down, and being rung is all they
remember, so their Echoes rise from the shell's three great shards and do it again. The Ledger's last margin note,
in the Archon's hand: "They will not stay up. Ring them down again, properly, and be done." Beating an Echo does the
opposite. Its light climbs and stays, and the Realm's black sky gets its first fixed star.

- **The Remembered Fall** was the first star rung down. It took a night and a day to come, and the whole order
  watched. It still falls, in its memory: a ghost three seconds ahead, the star following like a man walking in his
  own footprints.
- **The Broken Chord** was rung by four towers at once and came apart on the way down into four notes and a cracked
  heart. The notes want to sound together and cannot agree how.
- **The First Voice** was rung down in the Starwatch's hall of bells, and the hall rang back. It has heard itself so
  many times that it cannot tell which voice is its own. Neither can you, at first.

## Summon and arena

**Getting there.** After the Hollow Star falls, the Stellar Cannon's rift opens on any night with all four chargers
at full output, keys or not (assumption; the Hollow Star's plan owns the rift). The approach is the same as before
the finale: drifting rubble, Nullium unmaking placed blocks after 100 ticks, wings, gliders and grapples. The three
shards drift 150 to 250 blocks from the old arena's centre, each with a well of pale light at its middle.

**Summon.** A **Starwatch chart**, sold by the Astronomer once `boss/hollow_star` is set (one kind per Echo, 5
diamond beads each): the Starwatch's record of where that star was rung from. Use it standing in the matching well. The
chart unrolls, the well rings for 60 ticks, and the Echo rises out of it over 100 ticks, untargetable. Its first
attack waits 40 ticks after it stands. The chart is spent only on a kill; a reset returns it (the Prism Choir's
fork rule). One Echo fight at a time per shard.

**The arena rule (all three).**
- **Leash.** The Echo never leaves radius 24 of its well. A player is in the fight within radius 44 and 32 blocks
  above or below the shard's top. With nobody in the fight for 200 ticks, it sinks to the well and heals 1% of max
  health per second until someone returns (the built bosses' pattern).
- **Placed blocks.** The Realm's own rule: Nullium unmakes any placed block after 100 ticks, with a crumbling
  outline from tick 60. No pillars, no bridges, no walls. Shard stone (the Hollow Star's shell) cannot be mined.
- **Falling.** Anyone who drops 16 blocks below the shard is caught by the Gleam Consort's void catch (`BossArena`):
  a column of the star's light lifts them over 60 ticks to 1 block inside the nearest rim point, for 10% and a
  40-tick grace. Falling off costs time, never a life.
- **Flight.** Wings and gliders work. Every Echo has at least one attack that reaches fliers, so flying is a way to
  dodge, never a place to hide.
- **Hollow** seals each shard in a dome of Nullium dark at radius 34 until the fight ends; the catch still runs
  inside.

**The three shards.**

| Echo | Shard | What is on it | How it changes |
| --- | --- | --- | --- |
| Remembered Fall | Flat disc, radius 26, slightly dished (centre 1 block lower) | Low shell ridges 1 block high, 4 to 6 long, about 10 of them, for footing, not cover | At 50% it cracks along six fissures into a centre disc (radius 5) and six wedges that drift 2-3 blocks apart and turn once per 1200 ticks. At 25% they turn once per 600 |
| Broken Chord | Square-ish slab, 44 × 44, flat | Nothing: a chord needs room to gather and scatter | At 50% it splits along a cross into four quadrant islands with 3-block gaps (one sprint jump, or wings). At 25% the islands turn slowly round the well (one turn per 2400 ticks), gaps unchanged |
| First Voice | Round, radius 26 | Eight sounding boards (shell slabs 3 wide, 7 tall, 1 thick) at radius 20, every 45°, facing in | At 50% the four boards on the diagonals crack and fall into the void; at 25% the last four follow |

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** Shard stone can't be mined; the shards'
splits at 50% and 25% are the fights' own changes. **At rest** each Echo replays its last fight in its well, a faint
ghost going through it. **In the fight** none beyond each one's verb: every Echo is a read (a ghost ahead, a chord, a
first voice), and a passive would be noise on it.

## Model

**Moved onto GeckoLib (2026-12-09).** The Echoes now follow [README § Building a boss's look](README.md) like every
other boss, not the `HierarchicalModel` route below: ChatGPT drew the concept (`tools/textures/boss_drafts/echoes_raw.png`
from `echoes_prompt.txt`) and drafted four GeckoLib models, `remembered_fall`, `broken_chord`, `chord_note` and
`first_voice` (`echoes_model_prompt.txt`), painted from shared `echoes.materials.json` ramps (`nullium`, `starglass`,
`chord_teal`, `bone_white`, `resonance`), with clips choreographed in `echoes_clips.py` and its own particles. Each
Echo is a GeoEntity on `FrontierBoss` with its parts in `BossParts`; the ghost of the Fall is the same model drawn
see-through. The part tables below still give each model's shape and sizes; where they say Box UV, a sheet size or
`AnimationDefinition`, read the GeckoLib pipeline instead.

All three are boxes only, Box UV, 1/16 texel, no scaled parts, typed `HierarchicalModel` classes with vanilla
`AnimationDefinition`s through `Keys`. Palette from the Dark Realm: void-black shell (the Hollow Star's Nullium, cracked and
clinging), with each star's own light. Every core glows Resonance blue-white, because they are stars; the second
colour tells them apart. Dissonant parts take the Dissonance's ink-violet.

### The Remembered Fall

**Silhouette:** a caged star with a long burning tail, like a comet that never finishes landing. About 2.25 blocks
across the body and 7 blocks of tail; hitbox 2.25 cube on the body, tail as pose-track parts.

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `core` | root | 24×24×24 heart (glow) | (0, −20, 0) body centre |
| `shell_top` / `shell_bottom` | core | 36×8×36 cracked plate each | (0, ∓16, 0) |
| `shell_left` / `shell_right` | core | 8×20×36 side plates, hinged at the inner edge | (∓14, 0, 0) |
| `ray_0` … `ray_3` | core | 6×6×18 each, on the four diagonals, pointing out (glow) | core corners |
| `tail_0` … `tail_5` | chain from core back | 20×20×24, 16×16×24, 12×12×20, 10×10×16, 6×6×16, 4×4×12 (112 px) | front face of each |

Sheet 256 × 128. Glow: core, rays, and the tail's inner faces in Starglass gold (the burning of the fall). The
**ghost** is the same model and texture drawn at 35% alpha in blue-white through a translucent render type (Gleam
Consort's `BossEcho`), no glow, so it never reads as solid. One entity; the ghost is a second entity.

```
          ray  ┌─shell─┐
            ╲  │ ▓core▓│═══tail_0══tail_1═tail_2=tail_3-tail_4-·
               └───────┘
```

### The Broken Chord

**Silhouette:** a cracked black cube leaking light, with four tall crystal notes circling it. Core 1.75 blocks;
notes 3.1 blocks tall; about 10 blocks across with the notes in orbit.

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `heart` | root | 20×20×20 (glow) | (0, −14, 0); the cube floats 1.5 blocks up |
| `plate_*` (6) | heart | 28×28×2, one per face, 2 px gaps at the edges so seams of light show | heart centre, each pushed out 13 |
| `crack_*` (4) | heart | 2×24×2 bright seams across the front plates (glow) | on the plates |

**Notes** (`ChordNoteEntity`, four, each its own entity): shaft 10×30×10, caps 6×8×6 top and bottom, four fins
2×12×6, a pip window 4×4×1 (glow). Sheet 128 × 128 (heart) and 64 × 64 (note). Note hitbox 0.75 × 3.1. Multipart
because the notes fly across the shard on their own (to a spot or to a player), as the Orrery's planets do.

### The First Voice

**Silhouette:** a tall robed figure of pale light with a star for a head and cymbal-plates for hands, floating over
a skirt of hanging chime rods. 5.6 blocks to the crown, 6.25 with rays; hitbox 1.5 × 5.5.

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `belt` | root | 24×4×14 | (0, −34, 0); floats 6 px off the ground |
| `rod_0` … `rod_5` | belt | 2×28×2 each, hanging in a 3 × 2 grid | belt underside |
| `body` | belt | torso 20×36×12; mantle 28×8×16 at the shoulders | (0, −4, 0) waist |
| `head` | body | 16×16×16 star (glow face); rays 2×10×2 up, left, right and back | (0, −36, 0) neck |
| `left_arm` / `right_arm` | body | 6×30×6 | (±13, −32, 0) shoulder |
| `*_plate` | arm | 14×22×2 sound plate | wrist (0, 30, 0) |

Sheet 128 × 128, bone white and silver with the shell's black at the hem; head and the plates' rims glow. **The
answers** are the same model, texture and hitbox, exactly. Nothing drawn tells them apart; only timing does.

## Animations

Server-sent entity events from 70 (per entity class) or synced state, so every client sees each tell on the same
tick. The Fall's ghost receives each event 60 ticks before the body does.

| Echo | Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- | --- |
| Fall | idle | always | 60 loop | Plates breathe 2 px; the tail ripples 8° per segment; rays turn |
| Fall | dive_rise / dive | 70 / 71 | 20 / 10 + 30 | Tail straightens up, plates close; dive; plates splay 20° on landing and it lies 30 |
| Fall | tail_coil / tail_spin | 72 / 73 | 20 / 12 | Tail curls 90° round its left; the root yaws 270° with the tail straight |
| Fall | shell_open | 74 | 15 + 10 | Side plates swing open 40°, core pulses, plates snap shut |
| Fall | trail | synced `TRAIL` | 40 | Body pitched 15°, tail fully out and burning |
| Fall | wedge_slam | 75 | 20 + 10 | Rises 4 px, tail tucks under, slams |
| Fall | fall_climb / fall | 76 / 77 | 60 / 100 | Climbs with the tail hanging; tumbles twice, plates flaring |
| Fall | crater_dive | 78 | 30 + 20 | Climbs 16 blocks with the tail hanging, tumbles once, lands with all four plates splayed |
| Chord | idle | always | 40 loop | Plates hum 1 px; notes orbit at radius 4, one turn per 80 ticks |
| Chord | call | 70 | 20 | Plates part 3 px, a seam flares, one note snaps out of orbit |
| Chord | arpeggio | 71 | 25 + 24 | Notes rise over the heart in order, then dive one by one, 8 ticks apart |
| Chord | sweep | 72 | 30 + 90 | Notes drift out to radius 9 and spin |
| Chord | stagger | 73 | 40 | Plates sag open 6 px, heart dims, it drops to the floor |
| Chord | hold_the_chord | 74 | 300 | Heart rises 6 blocks, plates wide; the notes circle the centre |
| Voice | idle | always | 60 loop | Rods sway, head rays turn slowly, plates hang |
| Voice | voice | 70 | 4 | Head flares; a ring of light runs out from its feet (every action begins with this) |
| Voice | clap | 71 | 20 + 4 | Arms swing back 70°, plates face forward; clap |
| Voice | rod_fling | 72 | 15 | Rods swing back and fling forward; they regrow over 20 |
| Voice | sing_line | 73 | 25 + 10 | Right arm rises to point, plate toward the target |
| Voice | fold | 74 | 20 | Arms cross, body sinks 20 px, it goes to a streak of light; reversed on standing |
| Voice | glide | synced `CONVERGE` | 60 | Leans 20° forward, arms trailing |
| All | death (set in the sky) | vanilla 3 + 100 | 100 | Shell plates drift off; the core rises as a point of light and keeps rising |

## Attacks

Damage is a share of an on-band level-100 player's health. Shared rules: one **hit grace** for all Echo damage (10
ticks per player). No Echo stuns, roots or knocks down; knockback is at most 4 blocks. No single hit is over 50%.
Every telegraph is at least 20 ticks.

### The Remembered Fall

**How the ghost works.** The ghost is the planner: it moves and attacks, and the star replays its exact position,
heading and attack events 60 ticks behind. The ghost never hurts (until Dissonant). Every ground strike the ghost
makes leaves a gold outline that fills from the edge inward over the 60 ticks, so a mark that is full is landing now.
Airborne moves leave a gold light trail in the air for the same 60 ticks. Because the whole next 60 ticks are known,
the server checks before the ghost commits that every player has a 2 × 2 cell clear of every pending strike within
their walk budget (`SafeCell`); if not, the ghost waits 20 ticks.

**Phase 1 (100% to 50%).** The ghost acts every 80 ticks, so one real attack and one ghost attack at most are live.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Starfall Dive | Ghost climbs 12 blocks over a player (20) and dives (10); a gold ring of radius 4 where it lands, filling over 60; a quiet whistle, then the real `fall_whistle` | The star dives to the ghost's spot, not the player's. An airborne target gets the ring in the air, and the burst is a sphere | Leave the ring. The star then lies 30 ticks: the melee window | 35%, knockback 3 |
| Tail Sweep | Ghost coils (20) and spins once; a gold arc of radius 8 drawn on the floor with a dark 90° wedge where the tail starts and ends | The star spins the same 270° at the same heading, 0-3 blocks high | Stand in the dark wedge, beyond radius 8, or above 3 blocks | 25% |
| Shell Shards | Ghost's plates open (15); six shards arc out and leave six gold circles of radius 1.5 | The star throws six shards onto the same circles | Stay out of the circles | 15% each (2 at most, grace) |
| Burning Trail | Ghost flies a smooth curve 1.5 blocks up for 40 ticks, laying a gold ribbon 3 wide; it never doubles back within 6 blocks | The star flies the ribbon 60 ticks later; the ribbon burns for 40 ticks behind it | Cross ahead of the star (you can see where it is on the ribbon) or wait behind it for the burn to go out | 30% body, 5% per 10 ticks in the burn |

**The transition: the Fall Remembered** (50%, see The memorable moment). Both untargetable for its 220 ticks.

**Phase 2 (50% to 25%).** The ghost acts every 40 ticks: you dodge the star's last move while reading the ghost's
next, with up to two marks pending. The shard is seven drifting pieces.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Comet Chain (replaces the Dive) | Three ghost dives 20 ticks apart at up to three players, three rings | The star dives each 60 ticks later: its first lands as the ghost's third does | Leave your ring when it fills, not when the ghost lands on it | 35% each |
| Tail Sweep | As phase 1; may follow a dive at the landing spot | As phase 1, possibly across a gap | As phase 1; the wedge may be over the void, so use range | 25% |
| Shell Shards | As phase 1, eight circles | As phase 1 | As phase 1 | 15% each |
| Burning Trail | As phase 1; the ribbon may cross gaps | As phase 1 | As phase 1 | 30% / 5% |
| Wedge Slam | Ghost slams one wedge's outer edge (20 + 10); the wedge's outline flashes gold and fills | The star slams it 60 ticks later and the wedge tilts 25° outward for 100 ticks: people on it slide to the catch | Jump to the next wedge or the disc | 20% to those on it, plus the catch's 10% |

**The transition: the Last Night** (25%). Ghost and star both climb 20 blocks out of reach and hang there,
untargetable, for 60 ticks; the bells' choir from the great fall sounds once, far off, and the wedges speed up. The
ghost's first act on coming down is a Crater Echo.

**Phase 3 (25% to 0%).** The ghost acts every 40 ticks, up to three marks pending, and the great fall comes back
small. Every phase-2 attack stays; Shell Shards drop out to keep the floor readable.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Crater Echo (new, every 400 ticks) | Ghost climbs 16 blocks and tumbles onto one piece (30 + 20, `crater` whistle); lit rings at radius 0-3 and 6-9 round its landing, with unlit bands at 3-6 and beyond 9, filling over 60 | The star lands there 60 ticks later, as the Fall Remembered in small | Wait it out in an unlit band, or on another piece | 40% in the lit rings |
| Comet Chain | As phase 2; one ring may sit in a Crater Echo's unlit band | As phase 2 | As phase 2; `SafeCell` never lets a ring cover the last unlit band in reach | 35% each |
| Tail Sweep | As phase 2 | As phase 2 | As phase 2 | 25% |
| Burning Trail | As phase 2; may cross a Crater Echo, never through its unlit bands | As phase 2 | As phase 2 | 30% / 5% |
| Wedge Slam | As phase 2; never on the piece a Crater Echo is filling on | As phase 2 | As phase 2 | 20% + 10% |

### The Broken Chord

**How calls work.** A note leaves its orbit (the `call` pose, 20 ticks) and either plants itself over the floor or
circles a player. Its fuse is 80 ticks, shown as its pip window and a floor clock that fills clockwise.
- **Unison** (gather): a circle of radius 3 under the note, with N pips around it. Each player inside lights one
  pip. At the end, N lit: the chord holds, the note returns to orbit, and the heart takes 4% of max health and
  **staggers** for 40 ticks (on the floor, 150% damage taken). Fewer lit: everyone inside takes 15% per dark pip.
  Nobody inside: the note bursts, 40% within 8 blocks.
- **Discord** (scatter): a ring of radius 5 drawn around one player, with the note circling them. At the end,
  every other player inside the ring takes 30%; the marked player takes nothing. A marked player lights no pips.
- **The count always works.** N is never more than the players in the fight, not in the catch, minus the discord
  marks, and every circle is placed so that N players can reach it in 60 ticks at a walk (`SafeCell`'s walk budget).

**Phase 1 (100% to 50%).** A call every 120 ticks, alternating, N = 2.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Unison | Call (20), the circle and N pips, `chord_unison` two-note swell; fuse 80 | As above | Send N players in, and only that many need go | 0 held / 15% per dark pip / 40% burst |
| Discord | Call (20), the ring round you, a sour `chord_discord` interval; fuse 80 | As above | The marked player walks to open ground; everyone else keeps 5 blocks off | 30% to others in the ring |
| Arpeggio | Notes rise over the heart in order (25) with four rising pitches; a 2-block circle under each of up to four players, filling | Notes dive one at a time, 8 ticks apart, each on its own circle | Step out of your circle. A group inside a unison steps out and back in (the unison is 3 wide, a dive 2) | 20% each |
| Sweep | Notes drift to radius 9 (30) with a rising whir; a pale ring on the floor at radius 7.5 to 10.5 | Notes spin at radius 9 for 90 ticks, 4° a tick, 1-3 blocks up | Stand inside radius 6 or outside 11, or cross through a 90° gap (22 ticks between notes) | 25% |

**The transition: Hold the Chord** (50%, see The memorable moment).

**Phase 2 (50% to 25%).** Four islands. A call every 100 ticks; N = 3 with four players.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Unison and Discord together | Both calls at once (20), fuse 80; the discord is always on a player not needed for the count | One player is marked, a 3-pip circle is planted: the other three must gather while the marked one leaves | Sort: marked out, the rest in. Crossing a gap takes one jump | as above |
| Chord Pair | Two circles on different islands, 2 pips each (20), fuse 80 | Two unisons at once | Split two and two | as above; both held: stagger 60 |
| Arpeggio | As phase 1 | As phase 1, and dives may land in a unison | As phase 1 | 20% each |
| Sweep | As phase 1; now across the gaps | As phase 1 | As phase 1 | 25% |
| Hum Break | One gap's edges glow and crackle (40) | The heart rings and the gap widens to 6 for 160 ticks (wings or a grapple to cross) | Cross before it opens, or wait it out; no call needs that crossing while it is open | 0 |

**The transition: the Cracked Heart** (25%). The heart sheds its two side plates with a cracked chord (40 ticks,
untargetable), its light now leaking from two open faces, and the islands begin to turn round the well.

**Phase 3 (25% to 0%).** A call every 80 ticks; N = 3 with four players. Hum Break opens two gaps at once.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Walking Unison (new) | Call (20); a 3-pip circle and a pale path 6 blocks long drawn from it, perhaps over a gap; fuse 80 | The circle slides along the path at a walk over the fuse; pips count only feet inside it | Walk with it, and jump the gap together | as Unison |
| Unison and Discord together | As phase 2 | As phase 2 | As phase 2 | as above |
| Chord Pair | As phase 2 | As phase 2 | As phase 2 | as above |
| Cadence (new) | A Sweep's tell and an Arpeggio's tell together (30) | Sweep and Arpeggio at once; the dive circles are never placed in the sweep ring | Stand inside radius 6 or outside 11, then step out of your circle | 25% / 20% |
| Hum Break | As phase 2, two gaps; no call needs either crossing while open | As phase 2 | As phase 2 | 0 |

### The First Voice

**How the answers work.** The Voice floats on a slow circle (radius 6 to 14) round the well; its answers stand at
equal turns round the well from it (three at 90° in phase 1), so they move with it. Every action begins with the
`voice` flare and a ring of light from the feet. The answer one turn clockwise begins the same action 15 ticks later,
the next 15 after that, and so on. The first to flare is the Voice; equally, the cascade always runs clockwise from
it. Answers have hitboxes; a hit on one rings hollow (`answer_tink`, a crack of light) and does nothing. Only the
Voice takes damage.

**Voice Swap.** Each time the Voice loses 7% of max health (or after 600 ticks without), a rising chord (20), then
every figure folds into light (20), streaks through the well and stands again in the same places, the Voice in any
one of them. All untargetable while folded. Its next action shows which.

**Phase 1 (100% to 50%).** The Voice and three answers; an action every 70 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Plate Clap | Flare, arms swing back (20), a pale 60° wedge 10 blocks long on the floor before it; `clap_draw` cymbal swell | Each figure in turn claps its wedge (the answers' wedges are turned with them), 15 ticks apart | Leave the wedge you are in; the next one round is coming 15 ticks later and you can see it drawing | 25%, knockback 2 |
| Chime Rods | Flare, rods fling (15); six rods stand in a line 2 to 12 blocks out, glowing | Rods ring 30 ticks after they land, each a burst of radius 1.5 | Step off the rod line | 20% |
| Sung Line | Flare, arm points (25): a thin light line from the figure to a player, thickening | A 1-block beam along the line, 30 blocks or to a sounding board, for 10 ticks. The answers' lines run along the turned bearings and can cross other players | Step off any line you are on, or put a board between you and its figure | 30% |
| Voice Swap | As above | Shuffle | Watch who flares first after it | 0 |

**The transition: the Hall of Voices** (50%, see The memorable moment).

**Phase 2 (50% to 25%).** The Voice and seven answers at 45°, 10 ticks apart (a 70-tick round); an action every 90
ticks. Four boards are left.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Plate Clap, Chime Rods, Sung Line | As phase 1, with eight figures | As phase 1 | As phase 1; fewer boards to hide behind | as phase 1 |
| The Round | The Voice flares and begins one attack; each next figure begins the next attack in the fixed cycle Clap, Rods, Line | Eight attacks of three kinds, clockwise | Know the cycle: the figure next in line does the next kind | as each |
| Converge | Flare, then every figure turns inward and glides to the well over 60 ticks (the Voice first); the floor inside radius 6 glows; a rising chord | They burst together at the well | Be outside radius 6 when they meet; gliding figures push you aside without damage | 40% |
| Voice Swap | As phase 1, among eight places | As phase 1 | As phase 1 | 0 |

**The transition: the Bare Hall** (25%). Every figure folds into light (40 ticks, untargetable), the last four boards
crack and fall, and the eight stand again closer in, on a circle of radius 6 to 10.

**Phase 3 (25% to 0%).** The Voice and seven answers, 10 ticks apart; an action every 80 ticks; no boards. The rule
is unchanged: first, then clockwise.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Round | As phase 2 | As phase 2 | As phase 2; no boards, so step off lines | as each |
| Crossed Lines (new) | Flare; every figure in turn points (25) at the one spot where a player stood at the Voice's flare; eight thin lines all cross there | Each line fires as a Sung Line, 10 ticks apart | Step away from the crossing: every line passes through that one spot, so 3 blocks clears them all | 30% |
| Converge | As phase 2, from the nearer circle (40-tick glide) | As phase 2 | Be outside radius 6 when they meet | 40% |
| Chime Rods | As phase 1, from all eight in turn | As phase 1 | Step off each rod line | 20% |
| Voice Swap | Every 5% lost (or 600 ticks), as phase 1 | As phase 1 | As phase 1 | 0 |

## The memorable moment

Each Echo has one scene, and the three together have a fourth.

**The Fall Remembered** (the Remembered Fall at 50%). The ghost climbs 64 blocks into the void and the light on the
shard dims (60 ticks). Then it falls for 100 ticks, tumbling, a burning trail 3 blocks wide behind it, and strikes
the shard's centre. Its impact draws the crater in light: lit rings at radius 0-5, 9-13 and 17-21, and six lit
fissures 2 blocks wide. The star itself has only now started to fall: everyone has 60 ticks, with the ghost's crater
filling at their feet, to stand in an unlit band (radius 5-9 or 13-17, off the fissures) or beyond 21. The star lands
for 50% in the lit shapes, and the shard breaks along the fissures into the seven drifting pieces of phase 2. It is
the verb at full size: you have watched the whole fall happen, and now you have three seconds to remember it.

**Hold the Chord** (the Broken Chord at 50%). The heart rises 6 blocks and draws one circle of radius 4 at the
centre with a pip for every player. The four notes circle the circle at radius 7. For 300 ticks the pips fill while
everyone is inside and drain while anyone is out; 160 ticks of full house wins. Meanwhile the notes play an Arpeggio
into the circle every 60 ticks (2-block dives, so you step within the circle, not out of it) and one Discord mark
lands on a player every 100 ticks, which they must carry out of the circle and back in before its fuse ends. Win:
the chord holds, the heart's plates blow off with one great chord, and it lies **Struck** on the floor for 160 ticks
(200% damage taken). Lose: a 40% burst within 8, and phase 2 starts with no Struck window. Four friends packed into
a ring of light while stars drop into it, shoving one of them out and pulling them back.

**The Hall of Voices** (the First Voice at 50%). The shard's light goes out; only the figures glow. Each of the eight
sounding boards lets out an answer, and four more step from the well's rim: twelve figures stand in a ring of radius
14 facing in. For 360 ticks they sing single notes, clockwise from the Voice, 10 ticks apart, three times round. No
attacks. A hit on the Voice silences the hall: the eleven answers shatter into light, the shard relights, and the
Voice is **Struck** for 160 ticks (200% damage taken). Three hollow hits on answers in total (`answer_tink` turns
sour) or the end of the third round, and the hall rings wrong: twelve Plate Claps inward, clockwise, 6 ticks apart
(each 60° wedge 10 blocks long, so the well itself, inside radius 4, and outside radius 15 are safe), then phase 2.

**The sky.** When an Echo dies its core climbs out of sight and the Dark Realm's sky gains a fixed star where there
were none (a world flag per Echo read by the Realm's sky renderer). After the third, the three stars and the Hollow
Star's empty place make one of the order's machine-sign constellations, and the line from the Afterlight row of the
story becomes literal: the stars hold their places.

## Difficulty and fairness

**The Remembered Fall.** *First attempt:* players dodge the ghost, which is harmless, and walk back into its mark
just as it fills; in phase 2 the Comet Chain catches people who step out of the third ring too early, onto the
first. The Fall Remembered kills those who run for the rim and get caught on a fissure. *Mastery:* the group treats
the ghost as a forecast, parks melee on the star's landing spot just after each dive, and stands still on a safe band
in the crater scene. *Why deaths are yours:* every strike was shown 60 ticks earlier, in the same place, with a mark
that counts down. *Hardest combination:* phase 3, a Crater Echo filling round you, a Comet Chain ring in its unlit
band, and a Burning Trail ribbon between you and the next piece. *Way out:* the server checked it before the ghost
committed: the other unlit band, or the piece behind the star on its ribbon, is always in walk reach.

**The Broken Chord.** *First attempt:* the whole group crowds every circle, so the discord marks burst on three
people; or nobody goes, and the 40% bursts pile up. Hold the Chord usually fails the first time, because the marked
player does not leave quickly enough. *Mastery:* the group calls numbers ("two, me and you"), gathers only N, and
turns each held unison into a stagger and burst damage. *Why deaths are yours:* the pips and the ring say exactly
what the call wants, and the count is always possible. *Hardest combination:* phase 3, a Walking Unison crossing a
gap while a Discord marks one of you and a Cadence spins and dives. *Way out:* the discord is always on a player the
count does not need, the path is drawn before the circle moves, the Sweep's gaps are 22 ticks, and the circle is 3
wide where a dive is 2.

**The First Voice.** *First attempt:* everyone hits whatever is closest and nothing happens; Sung Lines from the
answers cross players who were watching only the Voice; the Hall of Voices rings wrong. *Mastery:* one player calls
the first flare ("north board!"), the group follows the cascade by eye, kills during Struck windows and stands
outside the Converge. *Why deaths are yours:* the rule never changes (first, then clockwise), every line and wedge is
drawn before it fires, and the answers' hollow hits tell you plainly that you chose wrong. *Hardest combination:*
phase 3, Crossed Lines on you during a Round with a Converge after it, and no boards. *Way out:* the lines all cross
at one spot you can see, the Round's next attack is known from the cycle, and the Converge's 40-tick glide leaves
time to step past radius 6.

For all three, a first wipe in phase 3 (25-10% health) is expected for four on-band players, and a skilled group
finishes in about 4.5 minutes instead of 6.

## Adds

None. The Fall's ghost, the Chord's notes and the Voice's answers are parts of their bosses: they have no health of
their own and drop nothing. Caps: one ghost (two in Dissonant), four notes, three answers in phase 1 and seven in
phases 2 and 3 (eleven during the Hall).

## Resonance modes

**The Remembered Fall.** *Dissonant changes phase 3, the Second Memory:* a fainter ghost edged in violet now leads by
60 ticks, and the first ghost turns half-solid and strikes for half damage. In one sentence: every move happens three
times, 60 ticks apart: shown, struck at half, then struck in full. *Dissonant-only drop:* **Afterimage**, a Tinkers
armor modifier: once every 20 seconds, a hit that would take more than 30% of your health lands 60 ticks later on
the spot where you stood instead, and misses if you have moved. *Hollow:* wait out the ghost in the same safe band
twice and the real strike widens into that band, shown by the ghost. For each player it records the safe band they
stood in when the last two banded strikes landed (a Crater Echo's or the Fall Remembered's unlit bands, or a Tail
Sweep's dark wedge, inside, beyond or above); after two the same, the ghost's next strike of that kind is drawn with
that band lit too, filling over the usual 60 ticks, and `SafeCell` still keeps another band in walk reach.

**The Broken Chord.** *Dissonant changes phase 3, Exact Chord:* a unison (walking ones too) now wants exactly N;
more feet than pips sour it (15% to all inside, no stagger), and two discords can come at once. In one sentence: a chord takes the
number shown, no more and no fewer. *Dissonant-only drop:* **Close order**, a Tinkers armor modifier: while another
player is within 3 blocks of you, you both take 8% less damage. *Hollow:* huddle when it has not asked and it splits
you. Two players within 3 blocks of each other for 200 ticks outside a unison get the next call as a discord on one.

**The First Voice.** *Dissonant changes phase 3, Two Voices:* two of the eight figures are real, four turns apart,
and each starts its own clockwise round (Crossed Lines come from one Voice's round at a time); both take damage from one pool, and each swaps on its own. In one sentence:
two first voices now, each the start of its own round. *Dissonant-only drop:* **Thrown voice**, a Tinkers armor
modifier: once every 30 seconds, a mob that targets you from more than 8 blocks away targets a voice of you 3 blocks
to your side for 40 ticks. *Hollow:* crowd the Voice and it slips away. If three or more players hit it within 40
ticks, it Voice Swaps at once, with the normal 20-tick chord.

Exile Core's Adrenaline (its burst dodge through attacks) is on in Dissonant and Hollow, as in every fight.

## Drops

| Drop | First kill (per Echo, per world) | Repeat kill |
| --- | --- | --- |
| **Echo Core** (built: Ian, 2026-12-13, #3485; `exile_tinkers:echo_core_fall`, `_chord`, `_voice`) | One. The Starforge (top Tinkers tier) takes all three, one from each Echo: a vise with the Archon's plate lifts nothing until each is set in it | 25% (a second Starforge) |
| **Echo glass** (see Open questions) | 3, the Starforge's fuel: one transfer costs one | 2 |
| **Echo focus** (trophy, Magic): your echo casts the same spell again a beat later | To each Magic-main player present, by the trophy rule | 10% |
| Apotheosis gems | One ancient gem, plus one random gem at item level 100 | One random gem at item level 100 |
| Exile Core coins | 15 diamond beads, split among those present | 8 diamond beads |
| Dissonant modifier (that Echo's own) | Dissonant and Hollow only, one | 25% |

Death sets `boss/echo_fall`, `boss/echo_chord` or `boss/echo_voice`, calls `Resonance.bossFell`, and adds the star
to the Realm's sky. The three Echoes join `Recurrence.LADDER` after the Hollow Star, before the Archon, in the order Fall,
Chord, Voice.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.echo.rise` | A well of light ringing up from nothing, one long struck-glass note swelling over 100 ticks |
| `boss.echo.set_in_sky` | The note again, rising and thinning until it is gone; the void's hum drops out for a second |
| `boss.remembered_fall.whistle_ghost` / `whistle` | A falling whistle, faint and dry for the ghost; loud with a roar of fire for the star |
| `boss.remembered_fall.impact` | A heavy thud with rubble skitter and a glassy crack |
| `boss.remembered_fall.mark_fill` | A soft ticking that speeds up as a mark fills, positional at the mark |
| `boss.remembered_fall.sweep` / `shards` / `trail` | A whoosh of flame; plates clanking open and stones whistling; a long crackling roar |
| `boss.remembered_fall.great_fall` | A falling whistle stretched over 100 ticks, deepening, under a choir of the order's bells far off |
| `boss.remembered_fall.crater` | The great fall's whistle cut to 50 ticks, no choir; faint for the ghost, full for the star |
| `boss.broken_chord.unison` / `discord` | Two notes a fifth apart swelling together; two notes a semitone apart, grinding |
| `boss.broken_chord.pip` / `held` / `burst` | A small bright ding per lit pip; a full major chord ringing out; a cracked chord blown apart |
| `boss.broken_chord.arpeggio` / `sweep` | Four rising plucked notes, then four dives; a spinning glassy whir |
| `boss.broken_chord.hold` | A sustained chord that gains a voice for each player inside and loses one for each who leaves |
| `boss.first_voice.voice` | A single sung syllable with a bell-like edge, positional, the same pitch every time |
| `boss.first_voice.answer_tink` / `answer_sour` | A hollow tin tap; the same tap gone flat |
| `boss.first_voice.clap` / `rods` / `line` | Two cymbals crashing; chime rods thrown and ringing; a held sung note that thins to a hiss |
| `boss.first_voice.fold` / `converge` | A rising chord and an inrush of air; many voices rising together to one note |
| `boss.first_voice.hall` | Twelve voices taking turns, the first a touch louder and nearer the listener's left if it is to their left |

Subtitles name the first voice as "Voice sings (first)" and answers as "Answer sings", so the Voice can be found with
the sound off.

## Build plan

**Built (2026-12-13, #3111; not compiled, not played).** All of it is in Exile Frontier, `boss/echoes/`.

- **The shards** (`EchoShard`, block `echo_shard_stone`). No generator places the Dark Realm's shards yet, so each
  Echo lays its own where it rises, over air only: the Fall's disc with its ten ridges, the Chord's slab, the Voice's
  disc with its eight sounding boards. A shard's shape is a rule of place, phase and turn, and the stone is brought to
  the rule every 4 ticks: the Fall's disc breaks into a centre and six wedges whose fissures turn, the Chord's slab
  splits into four islands that turn, a Hum Break widens one gap, a slammed wedge slides whoever stands on it to its
  rim. Turning stone moves its gaps and does not carry the players on it. Set in the sky, the shard is made whole and
  stays; a discarded Echo takes its shard with it. Shard stone cannot be mined.
- **The Afterlight's rules** (`EchoArena`): in the fight within 44 of the well and 32 up or down; the leash at 24; 200
  empty ticks and it sinks to its well and heals 1% a second; a placed block crumbles from tick 60 and breaks (and
  drops) at 100; a fall of 16 is caught and lifted over 60 ticks to the nearest rim for 10% and a 40-tick grace; one
  10-tick hit grace for all Echo damage; a blow from outside the fight never lands. Hollow's seal is at radius 34.
- **The Remembered Fall** (`FallFight`, `FallMarks`, `FallGhostEntity`, `SafeCell`): the ghost plans every move and the
  star replays its place, heading and clips 60 ticks behind. Starfall Dive (the star lies 30 ticks), Comet Chain, Tail
  Sweep, Shell Shards, Burning Trail, Wedge Slam, Crater Echo, the Fall Remembered (the shard breaks when the star
  lands it) and the Last Night. Before the ghost commits, `SafeCell` checks that every player has a clear 2 × 2 cell in
  walking reach, and it waits 20 ticks if not. Dissonant's Second Memory: the planner leads by another 60, a second
  ghost strikes at half, the star in full. Hollow's band record lights the band a player waited in twice.
- **The Broken Chord** (`ChordFight`, `ChordFlights`, `ChordGround`, `HoldTheChord`, `ChordNoteEntity`): Unison,
  Discord, both together, Chord Pair, Walking Unison, Arpeggio, Sweep, Cadence, Hum Break, Hold the Chord and the
  Cracked Heart. The count is cut to the players who can reach the circle at a walk without a humming crossing.
  Arpeggio and Sweep are flown by the notes no call holds, two at most. In Hold the Chord a discord mark falls off its
  player when they carry it out of the circle. Dissonant's Exact Chord and Hollow's huddle are in.
- **The First Voice** (`VoiceFight`, `HallOfVoices`, `VoiceAnswerEntity`): Plate Clap, Chime Rods, Sung Line (stopped
  by a standing board), the Round, Converge, Crossed Lines, Voice Swap, the Hall of Voices and the Bare Hall.
  Dissonant's Two Voices (the second is an answer whose blows land on the Voice) and Hollow's crowd swap are in.
- **Finishers' ways out**: Foreseen lets go when a strike (not a shard) lands on nobody; Unison when a chord is held;
  Last Word when the Voice is struck.
- **Scaling**: one player and eight players as below, except that the Fall dives at one player at a time for any group
  (one body), and the Chord's "third unison" for eight is the Chord Pair grown to three circles.
- **GameTests** (`EchoesGameTest`): the shards' shapes, the boards, the craters' bands, `SafeCell`, the Chord's counts,
  the Voice's wedge and line, the arena's reach. They ask the rules and spawn nothing. The plan's tests that need a
  mock player in a fight (2, 4, 5, 7 to 10 below) are not written.
- **Built with #3454** (2026-12-13, not compiled, not played):
  - **The Starwatch charts** (`StarwatchChartItem`, three items): paper, Nullium dust and blaze powder (the Fall), an
    amethyst shard (the Chord) or an echo shard (the Voice). No Astronomer sells them. Unrolled on the Landing in the
    Dark Realm once `boss/hollow_star` is set, a chart carries everyone on the Landing to its Echo's shard, 200
    blocks out (the Fall west, the Chord north, the Voice east), and the Echo rises there. The chart is spent when
    the Echo rises; while that Echo lives a chart is not spent and only carries the group. Sneaking at a shard's
    well for 40 ticks carries a player back to the Landing. The Star Tomb's chamber chest holds a Starwatch chart
    page (a written book of two pages).
  - **Drops** (`loot_table/entities/remembered_fall.json`, `broken_chord.json`, `first_voice.json`): Echo glass 3
    then 2, two gems then one, 15 then 8 diamond beads, and in Dissonant that Echo's crystal (one, then 25%). Exile
    Tinkers' trophy tables now key to these tables.
  - **The Echo Cores** (Ian, 2026-12-13, #3485: "add an Echo Core"; this overrules the first build's "no Echo
    Core"): each Echo drops its own core on its first kill in a world and at 25% after (`echo_core_first`,
    `echo_core_repeat`). They are Exile Tinkers items beside Echo Glass. The Archon's plate still makes a vise the
    Starforge, but it is dark until one core from each Echo is set in it (`ViseBlockEntity.setCore`, `lit`): a
    trophy part or an Echo Glass offered before then shows the core it still wants. A core is spent into the vise,
    a second of the same Echo is refused, and breaking the vise gives plate and cores back.
  - **The three Dissonant modifiers** (Exile Tinkers, a chestplate's crystal each): `AfterimageModifier`,
    `CloseOrderModifier`, `ThrownVoiceModifier`, as the Resonance modes above describe them.
  - **The sky star**: each Echo's fall syncs a mask (`HollowNet.EchoStars`) and every client draws one large fixed
    star for it (ember, blue-white, pale gold) in the Dark Realm and in the overworld's night.
- **Not built here**: the Astronomer's trades and the Recurrence entry (#182); the slab's 1-block dish; the dimmed light in the two scenes. Sounds are vanilla stand-ins in `sounds.json`.
  The shard stone and the boards use polished blackstone's texture until theirs is drawn.

**Classes as first planned** (the built ones are named above; every file under 600 lines):
- `EchoBoss`: the shared base for the three (extends the shared `FrontierBoss`): summon from the well, the shard's
  `BossArena`, the Starwatch chart rule, drops, the sky flag, Recurrence entry.
- `RememberedFallEntity` (the star, replaying) and `RememberedFallGhost` (the planner and its AI); `FallMarks` (ring,
  arc, circle, ribbon, wedge and crater marks with their fill timers, and the Hollow band record); `FallScene` (the
  great fall, the Crater Echo that reuses its rings at small size, and the shard break).
- `BrokenChordEntity` (heart), `ChordNoteEntity` (four notes), `ChordCall` (unison, walking unison and discord: pips,
  rings, path, fuse, outcome), `HoldTheChord` (the scene).
- `FirstVoiceEntity` (the Voice), `VoiceAnswerEntity` (answers), `HallOfVoices` (the scene).
- `StarwatchChartItem` (three kinds by data component), the Astronomer's trades as data.
- Client: `RememberedFallModel`, `BrokenChordModel`, `ChordNoteModel`, `FirstVoiceModel`, their `*Animations` via
  `Keys`, renderers with glow layers, and a translucent render type for the ghost.

**Data:** three shard structure NBTs placed by the Dark Realm's generator, loot tables (first and repeat), `sounds.json`
and OGGs, lang with subtitles, bestiary JSON per Echo, the three modifiers in Exile Tinkers, the trade file, ledger
rows in `bosses.csv`.

**Reused:** `Resonance` (modes, `bossFell`), the leash and heal-at-home pattern from the built bosses, the Orrery's
planet orbit (`OrreryPlanetEntity.setOrbit`) for the notes, the Orrery's `Strike` and Slag Regent's `Wave` timed
hazard lists, `FoundryData` world flags, `Recurrence.LADDER`, Exile Core's Adrenaline, `Keys`, and from other plans
the Gleam Consort's `BossEcho` render and `BossArena` void catch.

**Shared boss primitives this plan wants:**
- **`FrontierBoss`** base (synced phase, boss bar, flags, `bossFell`, threshold hooks) and **`BossArena`** (leash,
  heal-at-home, placed-block rule (here the Realm's Nullium timer), void catch, Hollow seal).
- **`Telegraph`** (timed tell, then effect) with a **fill mark** renderer (an outline that fills to show time left).
- **`BossHitGrace`** (10 ticks per player across every part of a boss).
- **`SafeCell`** (the way-out check against pending hazard shapes and walk budgets), used by the Fall's ghost and the
  Chord's circle placement.
- **`DelayedReplay`**: a leader entity whose position, heading and entity events are buffered and replayed by a
  follower a fixed number of ticks later. The Fall is built on it; the Archon's rewind could read the same buffer.
- **`Cascade`**: one action played by a set of copies at a fixed tick stagger in a fixed order, with their geometry
  turned per copy. The Voice is built on it; the Prism Choir's toll pair or any echoing attack could use it.
- **`Scene`**: a scripted transition (boss untargetable, attacks paused, its own timeline, an outcome that sets the
  next phase), as the Fall Remembered, Hold the Chord and the Hall of Voices all need.
- **`StruckWindow`**: a timed damage-taken multiplier with a pose (stagger, Struck).
- **`PoseTrack`** multipart hitboxes for the Fall's tail.

**Riskiest unknown first (spike).** `DelayedReplay` for the Fall: run the ghost's AI for 6000 ticks on a test world
and check that the star's position and every attack event match the ghost's exactly 60 ticks earlier, including
across a chunk save and reload (the buffer must save with the entity). Fallback: the ghost plans a queue of moves
(not ticks) and both play the queue; the lag is then exact per move rather than per tick.

**GameTests:**
1. `DelayedReplay`: the star's state equals the ghost's 60 ticks earlier, through save and reload.
2. `SafeCell` on the Fall: across 200 seeded player layouts in phases 2 and 3, every player has a clear cell at every real
   strike.
3. Fall Remembered and Crater Echo: a player on an unlit band takes nothing; on a fissure or lit ring takes the
   listed share; the shard breaks into seven. Hollow: after a player waits twice in the same band, the ghost's next
   strike of that kind draws that band lit, and another band is still in walk reach.
4. Chord counts: N players in a unison hold it and stagger the heart; N − 1 take 15% each; a discord-marked player
   lights no pip; N never exceeds the eligible players; a walking unison's path is always walkable in its fuse.
5. Hold the Chord: 160 ticks of full house wins; a leaver drains; time out bursts and skips the Struck window.
6. `Cascade`: answer k flares 15k ticks after the Voice, with its geometry turned; hits on answers do no damage.
7. Voice Swap at each 7% lost; Hollow crowding swaps at once; Dissonant Two Voices share one pool.
8. Nullium: a placed block in an arena crumbles at 100 ticks; void catch returns a player to the rim with 10%.
9. Leash: no player in the fight for 200 ticks, it sinks and heals.
10. Drops: the first kill of each Echo gives one core; a repeat gives a core at 25%; the sky flag sets.

**Bestiary pages:** name and sketch; then "the Dark Realm, its shard, level 100"; then drops; then the weakness line;
then the lore line. Fall: weak to "standing where it has already been"; lore "It falls every night in its memory. You
see it first." Chord: "a held chord"; "Four towers rang it. It still cannot agree with itself." Voice: "being found";
"It heard itself so often it forgot which voice was its own."

**Scaling.** Health ×(1 + 0.75 × (players − 1)), set in playtest so four on-band players win in 5 to 6 minutes.
Tells and the ghost's 60-tick lead are the same for every group size. *One player:* the Fall's ghost acts every 100
ticks (60 in phases 2 and 3) and the Comet Chain is two dives; the Chord's N is 1, discords are replaced by
Arpeggios, and Hold the Chord needs 100 ticks; the Voice keeps three answers in phases 2 and 3 and the Hall has eight
figures. *Eight players:* the Fall dives at two players at once and Shell Shards are 12; the Chord's N runs to 5, with
two discords and a third unison in phases 2 and 3; the Voice has eleven answers in phases 2 and 3 at 6-tick steps,
and the Hall has sixteen figures.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Fight size: 3 phases, 5 to 6 minutes each.
- Gate: any order; the pod opens on the Hollow Star.
- Afterlight material: Echo glass as Starforge fuel.

The questions as the planning pass left them:

1. **Fight size.** Each Echo is now 3 phases and 5-6 minutes, Dissonant changing the third, about 17 minutes for
   all three, so the curve does not dip after the Hollow Star. The bosses table gives Afterlight no row: should it
   say "Echoes: 5-6 min, 3 phases" (as here), or should the Echoes run the full Reach 6-8 minutes, with phase 3's
   new attacks staying and a longer health bar?
2. **Order and gate.** The plan lets the three be fought in any order, and the twelfth pod opens when the Hollow Star
   falls, as the roster says. Should the Archon's pod instead need all three Echo Cores set into the Wake Hall floor,
   so "three Echoes, then the Archon" is a gate and not only a suggestion?
3. **Afterlight's material.** Rule 9 asks for a Tinkers material, but the progression map gives the Dark Realm no materials and
   makes the Starforge transfer its gear verb. The plan drops **Echo glass** as the Starforge's fuel instead. The
   other options: a real material (afterglass, binding and armor, whose one role would be holding a blow as the
   Afterimage modifier does), or nothing beyond the cores, trophy, gems and coins.
