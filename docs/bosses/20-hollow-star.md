# The Hollow Star

**Rung / act / level band:** rung 10 / Act 10 (the final act), the Dark Realm / boss level 100 (band 85-100, diamond beads).
**Fight:** 12-15 minutes (target 13.5 for four on-band players), 3 phases (4 in Dissonant). **Status:** new.
**Signature verb:** carry the stars home. Weapons only crack its Nullium shell open. What lowers its bar is the
group taking the hoarded stars that spill out and carrying them back to the rift against its pull, while the
others cover the carriers.

What the verb is not: the Wither and the Warden hand a burden from player to player, but that burden is a debt or a
noise that hurts whoever holds it. A star is a prize. It is physical, it shows on the carrier's head, and it has to
travel tens of blocks against a pull you can see. The Ooze Regent's verb is going inside; this one is getting back
out with something. No other boss's health is something you carry away.

## Who it is

Every star the order rang came down but one. When the bells reached the Hollow Star it drew back, and it has kept
drawing ever since: Resonance up out of the ground, a little from each of the four stars that fell through, and the
light out of the sky. It wrapped what it took in Nullium, a shell that unmakes whatever touches it, and it hangs
full in the dark it made. It doesn't fight to win. It fights to keep what it has.

*Ledger, last page, before the fight:* "Nothing out there was built by us. Bring back what you can carry."

## Before setting out

Crouch with both hands empty and use a smithing table. The smith checks your current kit.
Spring boots halve the Draw. A fitted lining halves the direct hit from Glassfall, even if
you wear several. Fire can still catch. Grounding halves Arc Chain damage. A lens shortens
the dazzle from Glare. Check again after changing gear. Use the table standing to smith.

## Summon and arena

**The call.** The four keys go into the Stellar Cannon's chargers, on the crown of the gun whose bore is the south
pole's Rising ([../stellar-cannon.md](../stellar-cannon.md)). The Cannon fires when all four Reach gates run at
full output in the same minute (the Acts 5+ mechanics draft, pending verdicts on #533). The shot opens a rift above
the muzzle for one night, and the dead of the Vigil go up with it as ash. The group crosses the approach, which is drifting rubble where placed blocks crumble after
100 ticks and Hollow motes drain Resonance. They come out on the **Landing**. The fight starts when a player steps
off the Landing, or 600 ticks after the first player arrives, so nobody gets left behind.

**Layout** (coordinates relative to the rift at the Landing's center; y 0 is the field's walking level):

| Feature | Where | Size | What it is |
| --- | --- | --- | --- |
| The Landing | x −7..7, z −7..7 | 15×15 | A slab of the Cannon's crown, deepslate and scorched verdigris copper, torn through with the shot. The **Homeward Ring** (radius 5, the four key lamps on its rim) is where stars are delivered in phases 1 and 2 |
| The field | x −24..24, z 9..52 | 14 islands | Rubble islands topped at y 0, 7-13 blocks across, with gaps of 2-4 blocks (all sprint-jumpable). Each has two raised outcrops 3-6 high and 3×3 to 5×5 on top, at least 7 blocks apart. Every point on the field is within 4 blocks of an outcrop |
| The Star (phase 1) | x −12..12, y 2..26, z 56..80 | 24-block cube | Its front face (toward the Landing) is the **awake face** |
| The Star (phase 3) | opens into a cross: centre x −12..12 z 48..72; front petal z 24..48; side petals x ±12..36; back petal z 72..96 | 24×24 arms at y 2..3 | The Star becomes the floor. The second Homeward Ring (radius 4) sits at the front petal's tip, z 27 |
| Arena box | x ±44, y −20..60, z −10..100 | — | The fight's volume |

**Arena rule and anti-cheese.**
- **Placed blocks are unmade.** Every block placed in the Dark Realm cracks at once and crumbles after 100 ticks.
  The approach teaches this rule before the fight. A wall lasts five seconds: enough to block one Lance, never
  enough to build a fort. The Star's own Slag Reefs (phase 2) are the only lasting cover.
- **Digging in:** rubble and Nullium are unbreakable while the Star lives. The Landing's stone can be broken, but
  every block placed back crumbles like any other.
- **The edge.** Outside the arena box (above or to the sides), the Draw is ×4 back toward the Star. You see it as a
  dense wall of streaming dust. Fliers are fine inside the box, and every attack aims in 3D.
- **Falling: the Underdraw.** Drop 20 blocks below y 0 and the Star's draw catches you. You are lifted back to the
  Landing over 80 ticks, can't act and can't be hit while it happens, and take 15%. Falling costs time and the star
  you carried, never your life.
- **Leash and reset.** The Star itself never leaves its place. If no player is in the arena box for 1,200 ticks, it
  reseals: plates regrow, delivered stars fall back into it, and the next attempt starts at phase 1. The rift stays
  open until dawn, so a wiped group can come back the same night.
- **Hollow seal.** The rift closes behind the group when the fight starts and opens again only on a win or a wipe.
  The arena box's faces show a black Nullium lattice.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** Its pull drags dropped items and placed
blocks (which crumble anyway) toward it. Rubble, outcrops, Nullium, the Landing and the Slag Reefs never move, so
cover stays cover. **At rest** (sealed, between attempts) it draws dust and dropped items slowly in. **In the fight**
loose dust streams toward it across the field, showing the Draw's pull and its direction.

## Model

**Silhouette:** a hollow black cube 24 blocks on a side, its seams leaking cold blue-white light, with eight rays of
light running out from its corners. Seen from the field it is a star (✶) the size of a building, and the only light
in the sky. Corner tip to tip it is about 40 blocks. It is drawn at scale 1, so one pixel is 1/16 block.

**Part tree** (sizes w×h×d in pixels; the root is the cube's bottom centre; y runs down, as in vanilla):

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `shell` | root | (empty group) | (0, −192, 0), cube centre; turns only in 90° yaw steps |
| `beam_h_0..7` | shell | 384×24×24 each; the four along z are the same box rotated 90° about Y, so all eight share one UV region | on each top and bottom edge |
| `beam_v_0..3` | shell | 24×384×24 | the four vertical edges |
| `cap_top_0..3`, `cap_bottom_0..3` | shell | 168×16×168 quarter slabs sharing one UV region | top and bottom faces |
| `face_motion`, `face_heat`, `face_current`, `face_light` | shell | (group) built facing −z, rotated 0/90/180/270° about Y | hinge at the face's bottom edge (0, 180, −180) local |
| `plate_0..3` | face | 144×144×16 each, a 2×2 grid inside the frame | grid corners |
| `cross_v`, `cross_l`, `cross_r` | face | 48×336×16; 144×48×16 ×2 | the bars between plates |
| `emblem` | face | 96×96×32, sitting proud of the plates' inner corners, plus four 24×24×24 force details (gear teeth, crucible lip, coil turns, lens facets) | face centre |
| `ray_0..7` | shell | 24×24×64, 16×16×56, 8×8×40 stacked, 160 long, along the cube diagonals; glow layer only, 60% alpha | each corner |
| `heart` | root | outer 96×96×96 (translucent), `heart_mid` 48×48×48 (turns on Y), `heart_core` 16×16×16 | (0, −112, 0); exposed in phase 3 at (0, −80, 0) |

About 90 cubes in all. A plate hides when its bit clears in the synced `PLATES` mask, using the Tolling Ring's
`bellShown` pattern. The hole left behind shows the heart's light.

**Texture:** 1024×1024 Box UV and a 1024×1024 glow sheet. The largest regions are the h-beam (816×48), the
v-beam (96×408), a quarter slab (672×184), a plate (320×160, one per force) and an emblem (256×128, one per force).
**Palette (the Dark Realm: void black with a cold, hungry light):** Nullium #0B0B10 / #15151D / #22222C edge light, inner
shell violet-black #1A1426. The hoard is Resonance's one colour: blue-white #CFE3FF, core #E8F1FF, with a hungry
#9FA8D6 at the edges. Force colours on the emblems and plate seams: Motion brass #C9A54A, Heat kiln red #D2512A,
Current storm blue #3D7BD9, Light prismatic white #F2EEE4 (with single rainbow edge pixels).
**Glow layer:** seams along every beam's inner edge, the rays, the heart, the awake face's emblem and crack lines (in
four crack stages, like vanilla's block-breaking overlay), and the stars.

**Multipart, and why.** A 24-block body with damageable plates can't be a single AABB. NeoForge `PartEntity`
hitboxes, as on the Ender Dragon: `shell` (24×24×24, contact damage, never damageable), `plate_f_i` ×16 (9×9×1, at
the plate positions; only the awake face's plates take damage), `emblem_f` ×4 (6×6×2), and `heart` (6×6×6, in
phase 3). The shell rests only at 90° steps, so every part is axis-aligned and matches the drawn box exactly. While
it turns, every part is untargetable. Hits on a dormant face give a dull `null_clink` and spark, so you never
wonder whether you are doing damage.

**Small models.** Hoard star: core 6×6×6, translucent shell 10×10×10, two cross rays 2×14×2 and 14×2×2 (a
four-point star), 64×32 sheet. The Last Star is the same at 2×. Flywheel: drum 48×96×96 with eight teeth 48×16×16,
128×128 sheet. Charged spire: column 16×80×16, base 32×8×32, three coil rings 24×4×24, 64×64 sheet.

```
            \   .-----------.   /       rays (light only)
             \  |  [ ]   [ ]|  /        plates on the awake face
                |    (#)    |           emblem: the face's force
                |  [ ]   [ ]|
             /  '-----------'  \        bottom at y 2, 24 blocks up
   Landing ..... islands ..... field ..... Star       (side view, 80 blocks)
```

## Animations

Entity events 70 and up (built with `Keys.java`). State lives in synced data: `PHASE`, `FACING` (0-3), `TURN_START`
(a game tick), `PLATES` (16 bits), `EMBLEMS` (2 bits each: spills left), `ADVANCE` (0-8 blocks), `OPEN` (0 closed,
1 opening, 2 open), `GAZE` (0-3), `HOARD`, `SIGHT`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 120 loop | Bobs ±4 px; the heart's light pulses through the seams every 60; rays shimmer |
| turn_tell | event 70 | 40 | Vertical seams flare one by one; the shell shudders ±1° |
| turn | `TURN_START` + `FACING` | 60 (P1), 40 (P2) | Shell yaw +90°, eased; the new face's emblem lights 20 ticks before the turn ends |
| cast_motion / cast_heat / cast_current / cast_light | events 71-74 | 40-60 | The emblem works: the gear spins up, the crucible lip pours, the coils crackle, the lenses brighten |
| lance | event 75 | 30 + 10 | A seam slit opens 8 px on the awake face (in phase 3, on the heart) |
| plate_break_motion_0, …, plate_break_light_3 (one per plate) | event 76 + `PLATES` | 20 | The plate pops out 16 px and fades; its star leaves through the hole |
| cracking | event 77 | 120 | Two half-turns (180° each) with heavy shake; every seam brightens for good |
| opening | event 78 | 140 | The four side faces unlatch and swing out and down about their bottom hinges, front first; at the last frame `OPEN` = 2 and the petals hide (blocks take over) |
| top_lift | event 79 | 60 | The top cap lifts 40 blocks and hangs overhead as a lid |
| gaze_0, …, gaze_3 (one per petal) | `GAZE` | 40 | `heart_mid` turns to face the chosen petal; that petal's seam blocks blaze |
| wake | the summon (event 90) | 90 | The faces seat home one by one, the emblems flare, the heart beats once |
| stagger | a plate or emblem broken by hits (event 91) | 28 | The shell rocks back 3° and jumps 7 px on its stone, rings and settles; the heart flinches, the rays gutter |
| heart_pulse | event 80 | 30 | Heart scale 1.0 → 0.8 → 1.3 → 1.0 |
| last_star | event 81 | 60 | The heart collapses into one star twice the usual size |
| death | vanilla 3 + 300 | 300 | See the memorable moment |

## Attacks

Damage is a share of an on-band player's health. All boss damage shares **hit grace** (Escapement's primitive): 10
ticks of immunity after a hit, 20 after a knockdown. Shell contact has its own 40-tick grace. **The tell budget:**
no more than two attacks land within any 20 ticks; no tell starts during a turn or a scene; and no new tell starts in
the 60 ticks after a Glare flash. A given tell always means the same attack.

**The hoard.** The boss bar is the stars still in the Star: 40 for four players. Damage fills a spill: every
*spill's worth* of damage (about 12 seconds of the whole group's damage on band) knocks one star loose. A loose star
pops 8 blocks out toward the Landing (up to 3 to either side), hangs for 40 ticks (60 in phase 3) with a `star_free`
chime, then drifts back at 0.04 blocks a tick (0.06 from phase 2). Touch it to pick it up (radius 1.2). Sneak and use
to throw it 10 blocks where you look; whoever it passes within 1.5 blocks of catches it. A carrier is **laden**:
the star circles their head, they light the ground around them (light 15), and the Draw on them is doubled. A
knockdown makes you drop it; it hangs where it fell for 40 ticks. Carry it into a Homeward Ring and it rises into
the sky with a chime and stays there. The bar drops by one and never goes back up. If a loose star touches the Star
it is **taken back**: the plate, emblem or heart segment it came from grows back one spill, and the last phase's
sight shrinks by 2 blocks (see phase 3).

**The Draw (always, every phase).** Dust motes always stream toward the Star, and their speed shows how hard it is
pulling. It pulls 0.03 blocks a tick in phase 1, 0.04 in phase 2 and 0.05 in phase 3, doubled for a laden player.
(Walking is 0.216 and sprinting 0.28.) Touching the shell does 15% and pushes you out 6 blocks. Tensium (spring
steel) boots halve the Draw on you.

### Phase 1: the Turning (hoard 40 → 24, about 5 minutes)

The cube is closed. The awake face is the one toward the Landing, and only its four plates take damage; each plate
holds one spill. Every 900 ticks the Star turns a quarter turn: a 40-tick `turn_tell`, then a 60-tick turn during
which it can't be hit and nothing starts. The faces come in **the order the group took the keys**. When the fight
starts, the key lamps on the Landing light in that order, so the group knows what comes next. The awake face casts
its attack every 220 ticks, and the Lance fires every 220 ticks, offset by 110.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Hollow Lance (every face) | A seam slit opens and a pale line runs from it to the target's position, locked when the tell starts; `lance_draw` whine; 30 | A 1.5-wide beam for 10 ticks along that line, out to 64 blocks. Solid blocks stop it. It targets the player farthest from the Star | Step 2 blocks off the line, or put any block (rubble, a 5-second wall) in its way | 30% |
| Inhale (Motion) | Brass seams glow, the dust stream thickens toward the face, `inhale` rising rumble; 60 | For 80 ticks the Draw is 0.16 (0.20 laden). If you touch the face: 25% and pushed out 8 | Be more than 13 blocks from the face (standing still, you drift 12.8), or walk away during it | 25% on contact only |
| Glassfall (Heat) | The face's lower seams glow orange, glowing glass dribbles from its bottom edge, `kiln_roar`; 60 | Molten glass covers every y 0 surface within 28 blocks of the face for 160 ticks | Get up on an outcrop (always within 4 blocks), fly, or stay more than 28 blocks out. Pyrrhium lining halves it | 8% each 10 ticks, and set alight |
| Arc Chain (Current) | Copper coils crackle; a blue spark tether is drawn between every two players within 6 blocks of each other, updated live; `arc_charge`; 40 | An arc runs along every tether still drawn at the end: 20% to both ends | Spread out. A tether vanishes the moment you are 6 blocks apart, so you can see that you are safe. A Grounding band halves it | 20% a tether, 40% at most |
| Glare (Light) | The four plates brighten, a rising choir chord `glare_swell`, and the screen edge whitens for anyone facing the Star; 40 | Anyone looking within 50° of the Star's centre with line of sight is **dazzled**: the screen washes 85% white for 60 ticks, fading | Look away (down, or behind you) at the chord's peak. A Prismium lens cuts it to 20 ticks | none |

**Transition at 24 (the Cracking).** On the 16th delivery, the Star shudders and makes two half-turns in 120 ticks
(`cracking`). It can't be hit, loose stars freeze in place, and every seam splits wide.

### Phase 2: the Cracking (hoard 24 → 12, about 4.5 minutes)

The plates' holes stay open. Damage now goes to the awake face's **emblem**, which holds three spills. An emblem
whose three stars are all out goes dark, and that face's attacks stop for the rest of phase 2. Which force to
silence first is the phase's choice. A taken-back star relights its emblem by one spill. The Star turns every 600
ticks (a 40-tick turn). On each of its first four turns it **advances 2 blocks** toward the Landing (front face from
z 56 to 48), and any rubble within 2 blocks of its front face is unmade: each block flashes for 40 ticks, then
crumbles. The awake face alternates its two attacks every 180 ticks. **The face that just turned away keeps casting
its phase 1 attack every 320 ticks** until the next turn, so two forces overlap. The Lance now fires at the two
farthest players every 200 ticks. Hollow motes start (see Adds).

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Flywheel (Motion) | The emblem's drum spins up, whine rising; a brass spark lane 3 wide (the drum's width) runs along z from the face to the Landing at the target's x; 40 | The drum rolls down the lane at 0.8 blocks a tick, waits 40 ticks at the end, then rolls back. The lane stays drawn until it is home | Step out of the lane and stay out until it has gone back | 35%, knockback 4 |
| Slag Reef (Heat) | Glowing globs arc from the face; a ring of flame (radius 1.5) marks each landing; `glob_spit`; 30 | Globs land on players − 1 marked spots (1 to 5) and harden into 3×3×2 reefs of hot kiln glass. Touching a reef burns 5% every 20 ticks. A reef stops Lances and Lens Burn. Reefs crumble at the face's next turn | Leave the ring, then use the reef as cover | 25% on impact |
| Spire Fall (Current) | A blue column of light drops from the face's top edge onto a radius-2 circle at each of players ÷ 2 players; `spire_whistle` falls in pitch; 40 | A 5-block charged spire lands and stays until the next turn. It arcs to anyone within 3 blocks every 40 ticks, after a 10-tick crackle ring, and joins Arc Chain like a player | Leave the circle; keep 3 blocks from a spire, and 6 during an Arc Chain | 30% landing; 10% an arc |
| Lens Burn (Light) | A white point appears on the ground under one player (two from phase 3), `lens_focus` hum; 30 | A radius-1.5 spot follows its target at 0.15 blocks a tick for 120 ticks. Anything solid between the face and the spot puts it out | Keep walking (you outpace it), or step into shade: under an outcrop's lip or behind a reef | 6% each 10 ticks |
| Recall | Every loose star flashes red-white, a hungry falling chord `recall`; 40 | Loose stars rush back at 0.3 blocks a tick. Carried stars are safe. It only fires when 2 or more stars are loose, at most once every 600 ticks | Grab them inside the 40 ticks, or throw one to a teammate who is closer | none (stars lost) |

**Transition at 12: the Opening** (see "The memorable moment"). 240 ticks.

### Phase 3: the Opened Star (hoard 12 → 0, about 4 minutes)

The Star is now a floor in the shape of a cross. The heart (6×6×6, y 5..11 above the centre square) holds 11
spills; the twelfth star is the Last Star. Stars spill 6-10 blocks from the heart onto the floor, never off its
edge, and are delivered at the ring on the front petal's tip, z 27. **Sight:** the Inhale of Light leaves the realm
dark. You see 40 blocks, less 2 for every star taken back during the fight, and never under 12. Every attack's tell
is lit (the heart, the petal seams, the attack's own glow) and carries its sound.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Quartering (every 300 ticks) | `gaze`: the heart turns to a petal, in key order, and that petal's seams blaze its colour with its force's sound; 40 | That petal casts its **whole force at once**. Motion: Inhale toward the heart plus two Flywheel lanes down the bridge. Heat: Glassfall over the centre and its own petal (cover from Reefs dropped on the other petals). Current: Arc Chain across the floor plus Spire Fall. Light: Glare from the heart, then Lens Burn on two players starting only after the dazzle ends | As each attack, with the order known in advance: the key lamps show which petal is next | As each attack |
| Heart Pulse | After every spill the heart contracts and thrums, `heart_pulse`; 30 | Everyone within 8 blocks of the heart is pushed out 6 blocks | Step back, or let it push you toward the star you are about to grab | 10% |
| Twin Lance (every 240 ticks) | As the Hollow Lance, from the heart; 30 | Two beams at the two players farthest from the heart | As phase 1; 5-second walls are the ranged players' cover | 30% |
| The Unmaking Edge | Each tip row of the side and back petals flashes for 40 ticks | One row of the side and back petals crumbles from the tip every 300 ticks (24 deep down to 8 by the end). The front petal, the way home, never crumbles | Don't stand on a flashing row | fall: the Underdraw |
| Recall | As phase 2 | As phase 2 | As phase 2 | none |

**The Last Star.** When the heart's 11th spill is out, `last_star` plays (60 ticks, untargetable) and the heart
collapses into one star twice the usual size. Its carrier moves at 70% speed, can't glide or fly (the wing icon
folds), and can still jump and throw it. The Draw becomes 0.10 on everyone, laden or not, and the petals Quarter
every 200 ticks. It is 33 blocks from the heart to the ring: about 17 seconds sprinting for one carrier, less with
throws down a line of teammates. If it is taken back, it re-forms over the heart after 40 ticks.

## The memorable moment

**The Opening (hoard at 12).** This happens on the 28th delivery. Every attack cancels, loose stars freeze, every
seam goes white, and the realm's hum cuts out for 40 ticks. A `latch` crack sounds four times as the side faces come
free. Then the front face, 24 blocks square, tips toward the Landing and falls over 100 ticks. Its footprint on the
field (x −12..12, z 24..48) is lit from above by its own glow and outlined in white on every surface, and the
groan rises as it comes. At tick 140 it slams: 50% and a knockdown to anyone still under it (the longest walk out is
12 blocks, about 55 ticks), and every outcrop in the footprint is crushed. This is the only attack inside a scene,
and it has the longest tell in the pack. The side and back faces fall between ticks 100 and 160. At tick 160 the
server places Nullium petal blocks exactly where the faces came to rest, and the model hides them. The top cap lifts
40 blocks and hangs overhead as a lid. Then comes **the Inhale of Light** (ticks 180-240): a long inward rush, and
every light in the realm goes out except the heart, the petal seams, the carried stars and the stars already
delivered, which now hang over the Landing as the brightest things in the sky. Last, the four key lamps fly from the
Landing to the bridge's tip and make the new Homeward Ring. The Star has become the ground you fight on, and you can
see exactly as much as you took back.

**Second beat: the Sky Fills (death, 300 ticks).** This happens when the Last Star enters the ring. The heart
gutters out, the petals and the lid crumble to Nullium dust from their edges inward (ticks 0-100), and there are 40
ticks of total silence. Then every delivered star rises, and with them the hoard of every star the Hollow Star ever
drew back. The Dark Realm's sky goes from starless to a full starfield over 160 ticks, and players are lifted gently
back to the Landing. The world flag `boss/hollow_star` turns on the full starfield in the overworld sky (Core's
`Sky`, art batch 10), and the Ledger writes its last page.

## Difficulty and fairness

**A first attempt.** Phase 1 teaches the rhythm, but carriers die to a Glassfall caught on low ground while a Lance
lines up on them, and stars are taken back while the group is busy dodging. Phase 2 is the usual wall. A lingering
Arc Chain overlaps with the awake Current face's spires on raised rubble, a Recall comes while three stars are
loose, and a Flywheel lane runs along the carry route. The Advance takes outcrops the group relied on. Groups that
lost stars reach phase 3 with 20-28 blocks of sight and fall to the Last Star carry in the dark. The expected first
wipe is between hoard 14 and 4.

**Mastery.** Two breakers and two runners, swapping roles each turn. Breakers stand on outcrops 13 or more blocks
out during a Motion face and use reefs against Lances. The group silences the Current emblem first in phase 2, so
spires stop stacking with Arc Chain. Nobody lets a star be taken back, so phase 3 has 40 blocks of sight. The Last
Star moves down a line of three throws. Visibly less damage taken, and about 11 minutes instead of 15 or more.

**Why deaths read as yours.**
- Every attack has a fixed tell of 30-60 ticks, with its own sound and colour. The face that is awake tells you which
  attacks are possible, and the key order tells you which face comes next.
- Nothing aims from behind you without a sound: the Lance's whine plays at its target.
- The Draw never kills you. It only moves you, and you can always see how hard it pulls.
- Falling is never death (the Underdraw).
- A dazzled player is never hit by an attack whose tell they couldn't see, because of the 60-tick blackout after a
  Glare.
- Pressure is shared between melee and ranged: face attacks press whoever is close, and the Lances hunt whoever is
  farthest away.

**Guaranteed way out (`SafeCell`).** Whenever it lays a hazard (reef, spire, lane, spot), the server checks that
every player has a 2×2 cell reachable in the ticks left before it lands (at walking speed minus the Draw). The cell
must be out of glass, spire arc and lanes, at least 6 blocks from every other player's cell during Arc Chain, and on
an outcrop during Glassfall. If there is no such cell, it moves the hazard 2 blocks aside. The field's layout rule
(an outcrop within 4 blocks of every point, outcrops 7 or more apart) makes this cheap to satisfy.

**The hardest combination.** In phase 2, Heat lingers (Glassfall on low ground) while Current is awake (Spire Fall,
then Arc Chain), and the Lance is lined up on a carrier. Glassfall pushes everyone up onto outcrops, Arc Chain
punishes standing together, and a spire lands on one outcrop. **Way out:** outcrops are 7 or more blocks apart, so
each player takes their own outcrop. The `SafeCell` rule keeps any spire from making two players share one, and the
tell budget holds the Arc Chain back until 20 ticks after the glass is down. The carrier puts the outcrop's own rock
between them and the Lance's drawn line, or throws the star to a teammate who is off the line.

## Adds

**Hollow motes** (from the approach). A dark 6×6×6 px core with four 1×1×4 wisps, an inverted glow (black with a
thin blue-white rim) and a faint dark thread drawn to whoever it hunts; 32×16 sheet. From phase 2, two leave the top
cap every 400 ticks. Each drifts at 0.1 blocks a tick toward the nearest carrier. If one touches a carried star, the
star is knocked loose (it hangs for 40 ticks) and the carrier loses 20 mana or one spell charge. One on-band hit
kills a mote. Cap: 2 alive for one player, 4 for four, 6 for eight. They drop nothing.

## Resonance modes

**Dissonant: phase 4, Starless (hoard at 10%, 4 stars for four).** The dark comes back one star at a time, and every
star you carry home buys light back. Sight shrinks by 1 block every 100 ticks, down to 12, and each delivery restores
6. The Quartering casts two petals at once (adjacent in key order, the second 40 ticks after the first). Exile Core's
Adrenaline burst dodge is on, as in every Dissonant fight. **Dissonant-only drop: Drawing**, a Tinkers tool
modifier: every fifth hit pulls enemies within 4 blocks of the target 2 blocks toward it.

**Hollow: it learns your way home.** It records each delivery's path (sampled every 10 ticks) and keeps the last
two. A carrier within 3 blocks of a remembered path becomes the Lance's first target, with its normal tell, and a
ribbon of dark motes traces the remembered paths so the group can see them. In short: take the same way home twice
and it waits on that way. The arena seals (see the arena rule).

## Drops

No core: it ends the Ledger.

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Nullium** (Exile Tinkers head material). Trait **Unmake**: what it breaks is gone. Blocks it mines (up to its tier) break at dirt speed and leave no drop, item or XP. On a weapon, a swing deletes projectiles in its arc. Its one role is deletion, the last Build tool | 4 per player present | 2 per player |
| **Ray blade** (trophy part: a Tinkers broad blade shaped like one of its rays, Nullium stats, glows blue-white) | 1 per player present | 10% each |
| Apotheosis gems | One ancient gem per player present, plus one random gem at item level 100 | One random gem per player |
| Exile Core coins | 40 diamond beads, split among those present | 20 diamond beads |
| Drawing modifier | Dissonant and Hollow only, one | Dissonant and Hollow only, 25% |
| The ending | The Ledger's last page (an objective), Pod Log entry 11, the overworld starfield, the twelfth pod opens (Afterlight, #182), the Dark Realm becomes the emptied Realm where the Echoes rise | none |

Death sets `boss/hollow_star` and calls `Resonance.bossFell`. The bestiary page fills.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.hollow_star.hum` | The realm's ambient: a low, endless inward breath, quieter as the hoard empties |
| `boss.hollow_star.turn_grind` / `turn_tell` | Stone the size of a hill dragged a quarter turn; seams ticking as they flare |
| `boss.hollow_star.null_clink` | A dead, muffled tap: you hit a dormant face |
| `boss.hollow_star.plate_break` | A plate of black glass cracking, then a high clear ring |
| `boss.hollow_star.star_free` / `star_home` | A small bright chime; the same chime rising an octave as it goes up into the sky |
| `boss.hollow_star.lance_draw` | A thin rising whine, played at the target as well as at the seam |
| `boss.hollow_star.inhale` | A rumble building into a huge indrawn breath |
| `boss.hollow_star.kiln_roar` / `glob_spit` | A furnace door opened; wet glass thrown |
| `boss.hollow_star.arc_charge` | Crackle rising between players, loudest on the tethers |
| `boss.hollow_star.spire_whistle` | A falling whistle ending in a copper clang |
| `boss.hollow_star.glare_swell` / `lens_focus` | A choir chord climbing to a peak; a glass hum that sharpens |
| `boss.hollow_star.flywheel` | A drum spinning up, then iron rolling on stone |
| `boss.hollow_star.recall` | A hungry falling chord, and the stars whimpering |
| `boss.hollow_star.cracking` / `latch` / `face_fall` | A deep split; four heavy latches; a groan rising to a slam |
| `boss.hollow_star.light_inhale` | Every sound drawn inward and gone |
| `boss.hollow_star.heart_pulse` | A slow, heavy heartbeat with a glass edge |
| `boss.hollow_star.sky_fills` | Silence, then thousands of small chimes, building like rain |
| `mob.hollow_mote.drift` / `drink` | A faint inverted whisper; a sip |

## Build plan

**Built, slice 2 (2026-12-10, #3102; written, not yet compiled or played):** the hoard as stars (`HollowHoard`:
damage fills a spill, each spill knocks a star loose from a phase 1 plate, a phase 2 emblem (three each, dark at three)
or the phase 3 heart (eleven, then the Last Star); the Star's health stands for the stars not yet home, so the bar,
its phases and its death follow deliveries; a star taken back regrows its spill); `HoardStarEntity` (pops 8 toward
the Landing, hangs, drifts back, is carried laden over the head, thrown by holding sneak for 10 ticks, caught within
1.5, dropped on a knockdown, rises from the Homeward Ring); the Draw by phase, laden and Inhale, four times outside
the arena, with shell contact and the Underdraw (`HollowDraw`); hit grace (`HollowStrikes`); the Hollow Lance and all
eight casts (`HollowForces`) on the plan's timers (`HollowCasts`), with the turned-away face's cast in phase 2, the
reefs and spires going at each turn; the advance (2 blocks on each of phase 2's first four turns); the Opening's slam
at tick 140 and the cross of petals laid at 160; phase 3's Quartering, Twin Lance, Heart Pulse and Unmaking Edge
(`HollowHeart`); the Recall; the reseal after 1,200 ticks alone. Departures: the throw is a held sneak (a bare-hand
use never reaches the server), the petals are blackstone until a Nullium block exists, and the dazzle is blindness
until its overlay is drawn. (All three of these are replaced in the next slice, except the held sneak.)

**Built, slice 3 (2026-12-13, [#3200](https://github.com/cybersicilian/exilecraft/issues/3200); written, not yet
compiled or played):**
- **The faces turn.** The four faces sit in the order the group took the Reach keys (`HollowKeys` notes the order the
  four kill flags were first seen set; a world with none keeps Motion, Heat, Current, Light). The part hitboxes turn
  with the shell (`HollowStarRig.solve`), only the awake face's plates and emblem take blows, and anything else rings
  off Nullium (`null_clink`). The client turns the shell and seats each face by the same order
  (`HollowStarGeoModel`).
- **The arena** (`DarkRealmArena`): the Landing with its copper Homeward Ring, the fourteen islands in four rows with
  two outcrops each, and the four key lamps, which light in key order as the fight starts (a player steps off the
  Landing, or 600 ticks after the first arrives) and fly to the bridge's tip at the Opening. Placed blocks crack and
  crumble after 100 ticks; rubble can't be broken while the Star lives; the advance flashes then unmakes the ground
  ahead of it; the falling faces crush what they land on.
- **Phase 3's dark** (`HollowDark`): the light is inhaled at tick 180 of the Opening and the dark falls at 240. Sight
  is a synced number (40 blocks, down 2 per delivery to 12; Starless starts lower and gives 6 back per delivery) that
  the client turns into fog (`HollowStarClient`). The Starless phase (Dissonant, hoard at a tenth) is phase 4.
- **Gear** (`HollowGear`). Check the equipment preview before swapping. A plus, minus or equals
  sign shows protection gained, lost or kept. Only items in their natural armour slot count.
  The gear tags and fitted modifiers share one test. A second lining adds no reduction and
  ignition still lasts three seconds. Tensium boots halve the Draw, a Pyrrhium lining halves direct Glassfall damage, grounding
  halves Arc Chain, a Prismium lens cuts the dazzle from 60 ticks to 20. The dazzle is its own white overlay now
  (`HollowNet.Dazzle`), not blindness.
- **Hollow motes** (`HollowMoteEntity`): pairs every 400 ticks from phase 2 (cap 2/4/6 by players), drifting to the
  nearest carrier; a touch drops the star and drinks 20 mana; one hit kills one.
- **The death** (`HollowDark.death`): the petals crumble over 100 ticks, every living player is set on the Landing,
  the delivered stars rise from tick 140, and the client draws the filled sky. Afterwards the overworld's night sky
  keeps its stars: `HollowNet.Stars` tells every client, which mends the broken sky, draws the starfield, and sets
  Exile Lantern's `exileStarsHome` uniform (`exile_core.sky.StarsHome`).
- **Petals are Nullium** (`exile_frontier:nullium`, `nullium_seam`; unbreakable, no item), **20 sound events** of its
  own (vanilla stand-ins in `sounds.json`), and **four GameTests** (`HollowStarGameTest`: a delivery lowers the bar a
  fortieth, a taken-back star regrows its plate, the Underdraw lifts a faller to the Landing, an empty arena
  reseals).
- **Also set right from slice 2:** a faller stays the fight's until the Underdraw catches them, a plate or emblem
  worn through by hits gives its star, the most-cracked plate pops first, and the petals stay through the death.

Stand-ins and departures: the arena is laid in code around the Star wherever it is summoned
(in the Dark Realm it hangs 68 south of the Landing; the arrival is below),
its Yaw is pinned north, Nullium wears vanilla blackstone textures and the lamps are vanilla lights until their art
is drawn, the mote is drawn as particles.

**Built, the arrival ([#3454](https://github.com/cybersicilian/exilecraft/issues/3454), 2026-12-13, not compiled,
not played).**

- **The Dark Realm** is a dimension, `exile_frontier:dark_realm`: empty, black, no skylight (data only). The
  Landing's middle is at 0, 100, 0.
- **The rift** (`HollowRift`): the Cannon's shot (`StellarCannonFiredEvent`) opens it in the gun's mouth for one
  night. Whoever steps off the crown into the bore, within 13 blocks of its middle, comes out on the Landing, and
  those who watched S4 are carried there when the scene ends (`CannonScene.afterShot`). The first arrival brings the
  Star, which lays its arena. The approach across drifting rubble is not built.
- **The way back**: before the fight starts, or after a reset, sneak at the Landing's middle for 40 ticks while the
  rift is open, and you stand on the crown again.
- **The pods**: when the Star falls, everyone in the Realm wakes in their own pod in the Wake Hall with no Iteration
  added (`CryoWake.recall`): at the end of S5 for those who watched it, 300 ticks after its death for the rest.
  The Wake Hall's roof does not open.
- **After the first fall** a shot brings no Star: the Realm is the emptied one, where the Starwatch charts raise the
  Echoes (`21-echoes.md`). The Star's repeat fights are the Recurrence's.
- **The closed Star is solid underfoot** (`WalkableBody`): its plates can be stood on until it opens.
- **GameTests** (`HollowRiftGameTest`): the rift's night, the mouth, where arrivals stand, the solid shell, the
  Echoes' wells and sky stars. Nothing in them crosses a dimension.

**Classes** (Exile Frontier, `boss/hollowstar/`, each under 600 lines):
- `HollowStarEntity`: synced state, the hoard and spills, phases and thresholds, Resonance hooks, drops.
- `HollowStarForces`: the four forces as data (a record per attack: tell ticks, cadence, P1/P2/P3 variant, targets),
  so the scheduler reads a table, not branches.
- `HollowStarScenes`: the Cracking, the Opening (petal block handoff), the Last Star, the Sky Fills.
- `HollowStarParts`: the `PartEntity` hitboxes, placed from `FACING`, `ADVANCE` and `OPEN`.
- `HoardStarEntity` (carry, throw, catch, drift, take-back, deliver), `FlywheelEntity`, `ChargedSpireEntity`,
  `HollowMoteEntity`. Slag Reef globs are its own `BossShot`, `reef_glob` (a clot of
  black star-slag with a violet core, landing as reef; not the Regent's `MoltenGlobProjectile`, #2065).
- `DarkRealmArena`: the field, outcrops, Landing, Homeward Rings, placed-block crumbling, the Underdraw, the
  Advance, the Unmaking Edge, the petal blocks.
- Client: `HollowStarModel`, `HollowStarAnimations`, `HoardStarModel`, `FlywheelModel`, `SpireModel`,
  `HollowMoteModel`, glow layers, `HollowNightFog` (fog distance from `SIGHT`), `DazzleOverlay`.

**Data:** the arena structure NBT (`dark_realm/arena`), loot tables (first and repeat), `sounds.json` and OGGs, lang,
bestiary JSON, Exile Tinkers definitions (Nullium, Unmake, Drawing), the Ledger's last-page objective and Pod Log
entry 11 (book JSON), and a ledger row in `docs/progression/ledger/bosses.csv`.

**Reused:** `Resonance` (modes, `bossFell`); the built bosses' timed-hazard lists (Slag Regent's `Wave`/`Eruption`,
the Orrery's `Strike`); the Tolling Ring's shown-part mask; `Keys`; `FoundryData` flags; the `BossShot` kit (its `reef_glob`); Core's
Adrenaline, `Sky` and `#c:bosses`; the Escapement plan's primitives below.

**Shared boss primitives** (asked for by the Escapement plan too, marked *; new ones are general mechanisms):
- *`FrontierBoss` base, *`BossArena` (leash and reset, placed-block rule, Hollow seal), *`Telegraph`,
  *`BossHitGrace`, *`SafeCell`, *`PoseTrack` multipart.
- **`AttackBudget`**: the scheduler rule. At most N landings in any window, blackout windows (after a dazzle),
  nothing during scenes.
- **`DrawField`**: a radial pull with per-entity multipliers (laden, Tensium, Last Star), drawn by dust particles.
  The Orrery's gusts and any vortex can use it.
- **`Carryable`**: an entity a player carries, throws and passes, dropped on knockdown, delivered into a zone.
  General enough for any objective carry.
- **`PoseToBlocks`**: at an animation's last keyframe, place a block set where the model's parts came to rest and
  hide those parts, with no tick where neither exists.
- **`ArenaSight`**: a synced fog radius per arena (here, and for any boss fought in the dark).
- **`FallCatch`**: below a depth, lift the player to a point, invulnerable, with a fixed cost (also the Escapement's
  catch ring).

**Riskiest unknowns first (spike, before the fight code).** (1) A 24-block entity: render culling bounds, a tracking
range of 160 blocks, frame time with about 90 cubes and 1024² sheets under the pack's default shader, and visibility
from the Landing at 80 blocks. (2) Whether a `PartEntity` can be solid for players, or whether contact push-out is
enough. (3) The `PoseToBlocks` seam with four players standing near the falling face. Fallback for (1): split the
shell into four entities (one per face plus the caps).

**GameTests:**
1. A spill's worth of damage on the awake face breaks one plate and frees one star; damage to a dormant face does
   nothing.
2. An untouched star drifts back and is taken back; its plate regrows one spill, and sight drops by 2.
3. A delivery lowers the hoard by one, and phase thresholds fire once at 24, 12 and 0 (scaled).
4. Laden doubles the Draw; Tensium halves it; the Last Star sets it to 0.10 for all.
5. A placed block crumbles after 100 ticks; rubble can't be broken.
6. The Underdraw returns a player to the Landing with 15% damage, and their star is taken back.
7. The tell budget: after a Glare flash, no tell starts for 60 ticks; never more than two landings in 20 ticks.
8. Arc Chain tethers only players (and spires) within 6 blocks when it lands.
9. `PoseToBlocks`: the petal blocks fill exactly the petal parts' final AABBs.
10. `SafeCell` across 200 seeded layouts of four players: every player has a cell after every hazard is laid.
11. Hollow: a carrier on a remembered path is the Lance's target; in Standard it isn't.
12. Reset: with no player in the box for 1,200 ticks, it reseals at phase 1. Drops: the first kill writes the
    Ledger's last page and opens the twelfth pod; a repeat kill doesn't.

**Scaling.** The damage pool is ×(1 + 0.75 × (players − 1)), and so is the hoard: round(12.3 × that factor), so 12
stars solo, 40 for four and 77 for eight, split 40/30/30 across the phases. A spill is the same amount of damage at
every size. Slag Reef globs are players − 1 (1 to 5), Spire Fall players ÷ 2 (1 to 4), Lance targets are 1 in
phase 1 (2 for eight players) and 2 from phase 2 (1 solo, 3 for eight), and motes are capped at 2/4/6. Solo: Arc Chain
tethers the player to any spire, or to the awake face within 12 blocks; Recall waits for 3 loose stars. A solo run is
about 16 minutes. Turn timings and tells are the same at every size.

**Bestiary page:** name and sketch; then "the Dark Realm, level 100"; then drops; then "weak to nothing; it can only
be emptied"; lore line: "It never fell. It only took."

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Health: only carried stars lower the bar.
- Resonance drink: only through Hollow motes.
- After the first kill the Cannon refires for the repeat table.

The questions as the planning pass left them:

1. **The hoard as its health.** In the plan, only carried stars lower the bar, and weapons only knock them loose.
   Option B: weapons take half the bar directly and stars the other half (a more ordinary damage race, less
   carrying). Option C: stars are a bonus that skips spills, so a group can ignore the verb and just hit harder.
2. **Does it drink Resonance in its arena?** The mechanics draft has mana regenerating at a quarter and
   Resonance-powered gear at half, so that current, heat and motion carry the fight, which is the story's payoff.
   The plan drains Resonance only through motes, because the global drink weakens magic and healer builds for 13
   minutes. Options: global drink as drafted, motes only (the plan), or the global drink only in Hollow.
3. **After the first kill.** Option A: the Cannon can fire again (the keys aren't used up), the Star re-forms, and
   repeats drop the repeat table (as planned). Option B: once per world, so the realm stays the emptied Realm of
   Afterlight and the Star is fought again only in the Recurrence. With B, the repeat column only applies in the
   Recurrence.
