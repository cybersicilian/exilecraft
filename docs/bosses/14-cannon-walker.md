# The Cannon Walker

> **Superseded (2026-12-03).** Ian found the old Act 9 trio flat and, by his cards, replaced it with a new one: this rung is now the Crane Foreman, [14-crane-foreman.md](14-crane-foreman.md). This plan and its model stay only until the Concord Engine is re-planned (#2074) and the old assets are retired (see the README roster).

**Rung / act / level band:** rung 9 (second wave), Act 9, monster level 82 (band 75 to 85). **Fight:** 4 minutes
target (3 to 5), 2 phases (3 in Dissonant). **Status:** new (#563); model, skin and clips built (GeckoLib,
2026-12-03), no fight code yet.
**Signature verb:** get under the guns: it is deadly at range and cannot fire inside its own dead zone, so the group
crosses open ground from cover to cover, reading each ranging bracket, to fight it at its feet.
**Lever (a condition, #1130):** a target inside the guns' minimum range (10 blocks from its centre for the Long Gun),
or out of their line of fire, cannot be shot. Running cover to cover is one road; a tunnel dug under the open ground,
a flier or jetpack over it, a contraption or wall carried as moving cover are others.

Siblings: the Siege Loom cuts the arena with walls you sever, the Drill Abbot moves the fight down tunnels. The
Walker is the only boss where distance is the danger and closing in is the answer. Nobody else on the ladder asks the
group to read artillery, use cover by kind, or advance under fire.

## Who it is

Range engine No. 2 of the order's proving corps: four legs, one long gun, two mortar wells, and a rangefinder that
the optics shop called its best work. It was built to shell the slag reefs before the Kiln crews went in, and parked
in its hangar under the Erg when the order scattered, still loaded, its last firing table still pinned to the
breech. The Second Starfall rang its rangefinder awake. It reads anything moving on its range as a target, as it was
built to. Ledger, margin: "Under the guns is the safest place on a range. Tell the new crews. They never believe it."

## Summon and arena

**Where.** One hangar per world, buried at the Stormglass Erg's edge where it meets the Outlands (open dunes, long
sightlines, storm light); the site is settled by the Acts 5-onward plot
(`docs/inspiration/2026-11-29-acts-5-onward.md`: the Loom under the Stonewood Barrens, the Walker at the Erg's edge, the
Abbot under the Tusk Steppe). The hangar is sealed by a Cast Lock until a hangar key is cast from Resonant motes. Beside
it lies **the Proving Range**, the corps' sunken firing range, dug out of the dunes.

**How it is called.** A **ranging charge** (4 Resonant motes, a Create Big Cannons powder charge, an impact fuze, a
titanium alloy sheet) set into the **firing table** at the Range's west end. The hangar door (20 wide, 14 high, a
block structure the arena opens over 100 ticks) grinds up, the rangefinder lenses light, and the Walker steps out.
Its first bracket waits until it is 20 blocks clear of the door, so nobody is shelled during the intro.

**Shape.** A sunken rectangle 96 blocks east-west by 56 north-south, floor 14 below the dune line, walls of **range
stone** (Foundry-stone rules: unbreakable without a beyond-tier tool, blast-proof, no vanilla spawns). The floor is
range stone under one layer of packed sand; craters form in the sand and nothing goes deeper. The hangar mouth is in
the east wall; the players' stair ramp (3 wide) and the firing table are in the west wall.

**Cover, placed by the structure, in three kinds.** One rule, taught by the arena and the Ledger: *walls stop the
gun, roofs stop the burst, only your feet stop the mortar.*

| Cover | Count and size | Stops | Wears down |
| --- | --- | --- | --- |
| Traverses (range brick walls) | 3 ranks (x = 24, 44, 64 from the west wall), 4 segments each, 7 long x 3 high x 2 thick, 7-block gaps, staggered | Long Gun splash (the outer ring) and the Phase 2 barrage's splash | 3 hits each (a Long Gun or barrage impact within 3 blocks); then a 1-high rubble line |
| Bunkers | 4, at the flanks (x = 34 and 54, against the north and south walls), 5 x 3 x 5, roofed, open on the west side | Airbursts (a roof over your head) | A mortar on the roof caves it in (one hit; nobody inside is hurt by that shell) |
| Gun pits | 2, in the west corners, 5 x 5, 2 deep, each with a Create Big Cannons cannon mount | Nothing special: walls 2 high | Never (range stone) |

Craters (3 wide, 1 deep) appear wherever a heavy shell lands. A crouched player in a crater counts as behind a wall
for the Long Gun, by the same blast-cover test. So the cover moves through the fight: walls first, then holes.

**Arena rule and anti-cheese.**
- **Leash.** The Walker cannot leave the pit (its navigation is bounded to the floor box). The fight is live while
  any player is inside the pit box raised 8 blocks. If none is for 200 ticks, it walks back into the hangar, heals 2%
  of max health per second, and the door closes when it is full; the summon is spent only on a kill.
- **Digging in.** The floor is range stone under one sand layer; a 1-deep foxhole is allowed and counts as a crater.
- **Placed blocks are loose.** Every player-placed block in the pit is tracked. Any of its blasts within 4 blocks
  breaks them (they drop as items, nothing is lost). A player with player-placed blocks over their head for 60 ticks
  becomes the next mortar target. Blocks placed inside a gun pit (a player's cannon) are exempt.
- **Pillaring and flying.** Anyone above the rim (floor + 14) for 40 ticks gets an airburst set at their height, with
  the normal airburst tell. Shooting from the rim is allowed: it is open ground with no cover and in full view.
- **Reset.** The structure snapshots the floor, cover and door at summon. On a kill or a reset, craters, broken cover
  and the fallen mantlet are restored over 200 ticks, so the next attempt starts on the same range.
- **Hollow** seals the pit: a soft blue-white Resonance pane over the ramp and the rim until the fight ends.

## Model

**Silhouette:** a long white-enamel gun deck carried high on four heron-kneed legs, a turret with a long barrel
thrust forward, a twin-lens rangefinder across its brow, and two stubby mortar tubes standing on its back.

**Overall size:** 8 blocks to the mortar collars, 8 blocks foot to foot side to side, 7 foot to foot front to back,
11.5 blocks nose to tail including the barrel. Deck underside 74 px (4.6 blocks) above the ground, so players walk
under it. Rendered at scale 1.0 (every pixel is 1/16 block; no mixels). Texture sheet 256 x 512.

Part tree (sizes w x h x d in pixels; heights are above the ground at rest; pivots in model space):

```
root (0, 0, 0)
└ hull                 48x20x72 deck, pivot (0, 84 up, 0); keel 32x6x56 under it; 3 armour bands 50x4x4
  ├ turret             32x16x32, pivot (0, 104 up, -12), turns on Y (synced yaw)
  │ ├ rangefinder      44x6x6 bar across the turret brow; two lens boxes 6x6x2 at its ends (glow)
  │ ├ mantlet          36x24x4 front plate, pivot at its top bolts (P2: shed)
  │ ├ breech           16x16x10 at the turret back; 3 vent louvres 16x2x1 (glow when venting)
  │ └ cradle           trunnion block 12x10x12, pivot (0, 110 up, -16), turns on X (synced elevation)
  │   └ barrel         jacket 12x12x20, tube 10x10x72, muzzle ring 14x14x6 (98 px, about 6 blocks)
  ├ mortar_left/right  tube 14x28x14 standing on the hull's rear corners, collar 16x4x16 (glow: bore)
  └ leg_fl/fr/bl/br    hip 12x12x12 at the hull corners (x ±24, z ±28)
    └ thigh            8x44x8, rises outward 50° to a knee about 112 px up
      └ shin           10x112x10, down to the ground
        └ foot         20x6x24 spade foot, with a 4x8x2 spade blade on its back edge
```

The four legs share one UV block (mirrored), as do the two mortars. Hull 240 x 92 of the sheet, barrel 164 x 82,
shin 40 x 122, turret 128 x 64; everything else fits in the remaining space.

**Palette (Acts 8 to 9):** enamel white deck and turret with chipped edges showing gunmetal (warm bronze-grey),
chrome on the barrel jacket and muzzle ring, deep-space violet on the rangefinder housing and the leg cylinders,
stencilled corps numerals ("2") in faded violet on the deck sides. Heat colours appear only on the breech and bores.

**Glow layer (`cannon_walker_glow.png`):** the two rangefinder lenses (soft blue-white, the Resonance colour; they
brighten as it aims), the mortar bores (dull orange after firing), the breech louvres (orange while hot). Nothing
else glows, so a glowing breech always means "hot and open".

**Multipart: yes, for hitboxes only.** One entity and one box hierarchy draw it, but its body is an open frame: a
single bounding box would be a solid 8-block cube that players could not walk under and arrows would hit in empty
air. So it carries vanilla-style part entities (as the Ender Dragon does) that follow the bones each tick:

| Part | Box (blocks) | Takes | Note |
| --- | --- | --- | --- |
| Deck | 3 x 1.6 x 4.5 | 100% | Main target |
| Turret and mantlet | 2.2 x 1.5 x 2.2 | 100%; 50% from the front beyond 8 blocks while the mantlet is on | P2: mantlet gone, always 100% |
| Breech | 1 x 1 x 0.7 | 150% while it glows (60 ticks after each Long Gun shot), else 100% | The flanker's prize |
| Barrel | 3 boxes 0.8 x 0.8 x 2 along the bore | 100% | Follows elevation |
| Mortar wells (2) | 1 x 1.8 x 1 | 100%, each holds a 5% share | At 5% taken the well wrecks: half the mortar volley gone |
| Legs (4) | shin 0.7 x 7 x 0.7, foot 1.3 x 0.4 x 1.5 | 50% | Feet only hurt during a stomp |


**Built 2026-12-03** on the GeckoLib pipeline ([README § Building a boss's look](README.md#building-a-bosss-look-geckolib-2026-12-03)): the rig is
`tools/textures/boss_drafts/cannon_walker_rig.py`, its clips, springs and effects `cannon_walker_moves.py`;
`bosses.py --only cannon_walker` bakes them into Exile Frontier (`geo/entity/cannon_walker.geo.json`, `animations/entity/cannon_walker.animation.json`, `textures/entity/cannon_walker.png` with its `_glowmask` and `_cracks`). Every pose plants its feet: the moves solve each leg to its foot under the posed hull
(`geo_rig.two_bone`), so a bob, a recoil, a kneel or a stride never slides a foot that should stand. Clips: `idle`,
`walk`, `fire`, `vent`, `mortar`, `fuze_set`, `stomp_fl` / `_fr` / `_bl` / `_br`, `displace`, `dig_in`,
`shed_mantlet`, `star_shell`, `kneel`, `summon`, `death`. **The game's model still owes** (`CannonWalkerGeoModel`):
the turret's yaw and the cradle's elevation from the synced aim, except while `summon`, `star_shell`, `shed_mantlet`
or `death` plays (those key them); a wrecked well's `mortar_*` hidden and its `mortar_*_stump` shown; the `mantlet`
hidden once it has shed. The spotter kite's model is not built yet (#2075).

## Animations

Turret yaw and gun elevation are synced floats, interpolated on the client, so the aim is never a keyframe guess.
Entity events use Frontier's numbers from 70 on; 80 to 92 are proposed here and checked against `Keys.java`'s list.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 80 loop | Deck bobs 1 px, lenses tick left-right, mortar bores breathe |
| walk | movement | 40 per stride | Legs in diagonal pairs, knees lift 10 px, deck rolls 2° |
| aim | synced yaw and elevation | continuous | Turret turns, cradle elevates; lenses brighten with lock |
| fire | event 80 | 23 | Barrel recoils 8 px in 3 ticks, returns in 20; muzzle flash; deck rocks back 2° |
| vent | event 81 | 10 | Breech louvres open; steam jets backward |
| mortar | event 82 | 12 | Each tube kicks down 3 px, collar flashes |
| fuze_set | event 83 | 20 | Breech hatch opens and shuts, three ratchet clicks |
| lift_leg | synced byte (leg index or none) | 24 up, 6 down | One leg lifts its foot 2 blocks over a target and slams |
| displace | event 84 | 40 | Deck rises 8 px, legs straighten, steam whistle |
| dig_in | event 85 | 40 | Feet splay, spades bite into the sand, deck sinks 4 px |
| shed_mantlet | event 86 | 60 | Four bolts pop in turn (10 ticks apart), plate tips forward and falls |
| star_shell | event 87 | 30 | Barrel at full elevation, one slow shot |
| kneel | synced state | 30 down, 100 hold, 30 up | Legs splay wide, deck drops from 74 to 24 px clearance |
| batteries_wake | event 88 (Dissonant) | 60 | Not the Walker: the cliff guns' shutters open (block animation) |
| death | event 89 | 80 | Legs buckle one by one (20 apart), deck drops, barrel droops, a last misfire click |

## Attacks

Damage is a share of an on-band player's maximum health with on-band armour, before limb spread (Exile Core's body
places each blast across the parts it reaches; no single hit breaks a limb from full). **No single hit exceeds 50%.**
All shells are visible projectiles with a smoke tracer; every gun shot has a report heard across the whole pit, and
every incoming shell whistles for at least its last 20 ticks.

**Dead zone.** The Long Gun never targets anything within 10 blocks of the Walker's centre, and the mortars nothing
within 12. When a player is inside, the turret depresses to its stop with a loud clank and the lenses flicker: the
machine tells you it cannot shoot you. Inside, only its feet (and in P2 its kneel) can hurt you.

**Positioning (P1).** It holds 24 to 40 blocks from the group's centre, walking at 1.6 blocks per second (a sprinting
player makes 5.6). Its deck and mantlet face the nearest cluster.

### Phase 1: the range (100% to 50%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Ranging bracket (every 160) | Lenses lock on one player (they brighten, a faint blue line runs from lens to target for 10 ticks). Shot 1 lands 6 blocks *over* the target: white puff column. 30 ticks later shot 2 lands 6 blocks *short*: orange puff. Both puffs stand 60 ticks. | Fire for effect lands exactly at the puffs' midpoint (where the target stood when shot 2 was fired) 40 ticks after the orange puff. Radius 2 inner, 4 outer. | Leave the midpoint by 4 blocks after the orange puff, or put a wall between you and the midpoint (stops the outer ring). | 40% inner, 20% outer, 0 behind cover in the outer ring |
| Plunging fire (every 240) | Both tubes thump (deep hollow "thoomp"); a falling whistle rises in pitch for 50 ticks; a shadow 2.5 blocks wide darkens on the ground under each shell. | 4 mortar shells (2 per well) on the players most covered from the Long Gun (behind walls or under roofs longest), one per player first. Ignores cover; a roof hit caves the roof. | Step out of the shadow. | 25% each |
| Airburst (every 200, only when 2+ players stand within 5 blocks of each other) | Fuze set: breech hatch, three ratchet clicks (20 ticks); then a high shot with a sparking fuze trail; a ring of sparks marks the ground under the burst point (20 ticks of flight). | Bursts 4 blocks over the cluster; shrapnel rains on everyone within 5 blocks horizontally who has open sky above. | Spread out, or get a roof (bunker, a traverse's lee does not count) over your head. | 20% |
| Stomp (whenever someone is under it, one leg every 40) | A leg lifts and its foot hovers 2 blocks over the target, its shadow on the sand, hydraulic hiss (24 ticks). | Foot slams: 2 blocks around it, knockback 1.2 blocks outward. | Step out of the foot's shadow; watch which leg is up. Grace: no stomp on the same player for 40 ticks after one lands. | 30% |
| Breech vent (after every Long Gun shot) | The shot itself; then a steam hiss 10 ticks later. | A 6-block, 60° cone of hot steam behind it for 10 ticks; then the breech glows (150% damage taken) for 60 ticks. | Don't stand behind it as it fires; step in after the hiss. | 15% and 3 s burning |

**Displace (P1 movement, not an attack).** When at least half the living players have been inside the dead zone for
100 ticks in total, it gives a two-tone steam whistle and rises (40 ticks), then strides 20 blocks away from the
group at 5 blocks per second for 80 ticks, crushing any traverse its feet land on (1 hit) and stomping only where its
foot shadows show (16 ticks each, 15%). It does not shoot while it strides, and waits 40 ticks after before the next
bracket. So P1 plays as a rhythm: cross, fight at its feet, it pulls away, cross again.

**Combination rules (P1).** One bracket and one mortar volley at most in the air at once. A mortar never lands within
5 blocks of a live bracket midpoint. No two impacts may land on the same player within 20 ticks unless both were shown
at least 40 ticks before. An airburst is never set while a bracket on a member of that cluster is live.

**Transition (at 50%).** The memorable moment, below: it walks back to the hangar mouth, digs in, sheds its mantlet
and fires the first walking barrage. It takes normal damage throughout and does not stomp.

### Phase 2: fire for effect (50% to 0%)

It no longer displaces: it is dug in within 12 blocks of the hangar mouth, turning in place. The group has to come to
it across the whole range, and the range is now being ploughed.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Quick bracket (every 120) | As P1, but the short lands 20 ticks after the over. | Effect lands at the midpoint 30 ticks after the orange puff. At 8 players: two brackets on different targets 12+ blocks apart. | As P1; 30 ticks is 8 sprinting blocks, you need 4. | 45% inner, 22% outer |
| Plunging fire (every 200) | As P1. | 6 shells (3 per well; 3 if one well is wrecked, 0 if both). | As P1. Wrecking a well early halves the volleys. | 25% each |
| Airburst (every 200) | As P1. | As P1. | As P1, but bunker roofs may be gone by now: spread. | 20% |
| Walking barrage (at the transition, then every 900) | Every gun report rolls into one long thunder. The *next* line is always pre-marked 30 ticks ahead by red ranging flares on the sand at each impact point; the gap is the dark stretch with no flare. | Lines of 12 overlapping impacts across the full 56-block width, one 6-block gap each, starting 10 blocks from its feet and stepping 5 blocks west every 30 ticks to the far wall (15 lines, 22 seconds). A gap moves at most 10 blocks between lines. Each impact breaks cover and leaves a crater. | Go through a gap toward it: once behind the line, the barrage cannot reach you. Retreating only delays it. While it walks there are no brackets. | 35%, once per line per player |
| Kneel (when half the players have been in the dead zone 80 ticks) | Metal groan, legs splay, dust falls in a 4 x 6 rectangle under the deck: its shadow (30 ticks). | The deck drops to 1.5 blocks: anyone in the shadow is crushed. Then it holds low for 100 ticks: the whole deck, turret and breech are in sword reach and take 200% damage. | Step out of the shadow, then punish. The biggest damage window in the fight. | 50% |

Stomps and the breech vent carry over unchanged (stomps pause while it kneels).

**Combination rules (P2).** During a barrage the Long Gun fires only the barrage; mortars land only in the ground the
barrage has already passed (between the line and the Walker) and never within 6 blocks of the next line's gap. A
kneel never starts while a barrage line is less than 15 blocks from its feet. These rules are what make the hardest
moment (below) survivable.

### Phase 3 (Dissonant only, at 25%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Hangar batteries | event 88: three shutters open in the cliff over the hangar door, each with its own blue-lensed sight | Three fixed guns (part entities, 3% of max health each) run their own brackets (white then orange, 40 ticks to effect) on a 90-tick cycle, never within 8 blocks of the Walker's live bracket | Read two brackets at once; silence the guns (ranged, or one Big Cannons hit each) | 35% inner, 18% outer |
| Rolling shot (every 160) | Turret traverses to a lane; a scorched furrow draws itself along the sand for 40 ticks | A solid shot skips along the furrow: 3 bounces 8 blocks apart, 2 blocks around each; through rubble, stopped by intact walls | Step off the furrow | 30% per bounce |

Barrages come every 600 ticks instead of 900. The batteries stop during a barrage, and a rolling shot never shares a
lane with a barrage gap.

## The memorable moment

**The mantlet falls and the barrage walks.** At 50% the two-tone whistle sounds and the Walker turns its back on the
group and strides home to the hangar mouth (100 ticks, no attacks). It plants: the spade feet bite into the sand with
four thumps (event 85). The four mantlet bolts blow one at a time, 10 ticks apart, and the 36 x 24 px plate tips off
the turret and slams flat 6 blocks in front of it, a new 5 x 3 x 1 wall of mantlet plate (6 hits) right where the
group will need cover. The gun rises to full elevation and fires one slow star shell that bursts high over the range
and hangs there for 30 seconds, a hard white light that makes every flare and shadow on the sand easy to read. Then
the whole range erupts: the first walking barrage rolls out from its feet toward the west wall, line after line, every
traverse it crosses chipping, a row of craters ploughed behind it. Players who stayed near it watch it go past them;
players who hung back have to pick a gap and run toward the guns. Afterwards the range looks different: fewer walls,
more holes, a fallen plate in front of a machine that has stopped moving.

Built from: the shared telegraphed-strike primitive (each impact is one strike; a barrage is a list of line strikes
generated at once with a seeded gap walk), a falling-slab entity that becomes blocks on landing and is listed in the
arena snapshot for restoring, and a flare entity with a light source (the star shell). The barrage is never random to
the player: the next line is always on the ground before the current one lands.

## Difficulty and fairness

**A first attempt.** The group sees cover and hides behind the first rank of traverses. It works against the Long Gun
and teaches the bracket, but the mortars come for exactly the people who hide longest, and bunching behind one wall
draws airbursts. Ranged players stay at the west end shooting the mantlet for half damage, so P1 drags. At 50% the
first barrage catches anyone still far away and unsure where the gap is; the kneel crushes the first melee player who
does not watch the dust. A typical first wipe is in early P2, in the first or second barrage.

**Mastery.** A skilled group moves as soon as the orange puff lands, closes into the dead zone after every displace
in under five seconds, flanks to the breech after each hiss (150%), wrecks both mortar wells in P1 so P2's volleys are
gone, crosses each barrage on its first line, and lands every kneel window (200%). That group finishes in about three
minutes and takes perhaps a third of the damage. A group with Big Cannons in the gun pits gets counter-battery hits
(3% each, at most one counted per 80 ticks), but the Walker answers: its next bracket targets the pit that fired.

**Why each death reads as the player's own.** Every shell follows the same tell every time: white then orange means
the midpoint, clicks mean a burst overhead, a thump means shadows, a lifted foot means its shadow, red flares mean the
next barrage line. Smoke never hurts. Nothing lands within 20 ticks of another hit on the same player unless both were
on the ground 40 ticks before. Hitboxes are the drawn parts, and the open frame under the deck is truly open. The
stomp's knockback is followed by 40 ticks of grace; there are no stuns. Off-screen shots always have the report and
the whistle first.

**The hardest combination and its way out.** P2 (or P3), a barrage line closing on you, a mortar volley in the air,
and in Dissonant a battery bracket. The way out is guaranteed by the rules: the next gap is marked 30 ticks ahead, no
mortar lands within 6 blocks of it, batteries are silent during the barrage, and no rolling shot uses its lane. Walk
to the dark stretch and through. In Dissonant, Adrenaline's burst dodge passes through one line if you misjudge it.

**Scaling.** Health: base 600 (solo) before level scaling, ×(1 + 0.75 × (players − 1)), so 1950 for four, tuned in
playtest to the 4-minute target; armour 20, toughness 10, no knockback. One player: mortar volleys 2 / 3, barrage gaps
9 blocks, displace and kneel trigger after 140 / 120 ticks alone in the dead zone, airbursts rarely fire. Eight
players: two quick brackets at once in P2, mortar volleys 6 / 8, barrage lines carry two gaps of 6, three spotters.

## Adds

**Spotter kites (P2 only, cap 2; 3 at eight players).** Small enamel box kites on a wire, launched from the turret
(a reel whine), that fly to hover 6 blocks over the player farthest from the Walker. A spotter shines a thin blue beam
down on its player, and that player is the next bracket's target, *with no extra tell*: the beam is the tell. A kite
dies to two on-band arrow or spell hits (or one melee hit if it dips, which it does over bunkers); killing it cancels
that bracket. It gives the ranged players a job in P2 and never attacks.
Model: a 10 x 10 x 16 px box kite frame (four 1 x 10 x 1 struts, two 10 x 4 x 1 enamel sails), a 4 x 4 x 2 lens box
(glow), a 1 x 16 x 1 tail; 64 x 32 sheet.

Hangar musters (engine crews raiding a town once per hangar opened) belong to Invasions, not to this fight.

## Resonance modes

**Dissonant:** Phase 3 at 25% (the hangar batteries and the rolling shot, above), barrages every 600 ticks, and
Adrenaline is on. Dissonant-only Tinkers modifier: **Ranging** (bows and crossbows): a projectile hit marks the target
for 3 seconds, and your next projectile hit on a marked target deals 40% more. Drops only from a Dissonant Walker.

**Hollow counter: hold one piece of cover and it fires through it.** A player who stays covered by the same wall,
roof or crater for 100 ticks becomes the next bracket's target, and that bracket is armour-piercing: the ranging puffs
are red instead of white and orange, the shell glows red-hot in flight, and the effect punches through one block of
cover (destroying it) to hit the full 40 / 45% behind it. Same timings as a normal bracket; the colour is the warning.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Walker Core (opens the CelesTech space tier) | One per player present | One |
| Gunmetal ingots (Tinkers armour material, trait **Mantlet**: blast and shrapnel damage from within 60° of where you face is cut by 8% per piece, 32% for a full set; no other material blocks by direction) | 14 to 18 | 6 to 8 |
| Trophy part: **Walker's spade foot**, a gunmetal sledge-hammer head with its own model | One | Never |
| Apotheosis gem at the boss's level (ancient-eligible at 75+) | One per player, epic or better | One, rolled |
| Exile Core coins | 2 diamond beads per player | 1 diamond bead |
| Ranging modifier (Dissonant and Hollow only) | One | One, 25% chance |

No finished gear. The firing table keeps its charge slot for repeat summons (one new ranging charge each).

## Sound

| Event | What it is like |
| --- | --- |
| `boss.cannon_walker.stride` | A hydraulic hiss and a heavy, slightly metallic step; the ground thumps |
| `boss.cannon_walker.rangefinder` | Lens whir and two clicks as it locks; the lock tone rises with confidence |
| `boss.cannon_walker.depression_stop` | A hard clank of a barrel hitting its stop, then a frustrated whir |
| `boss.cannon_walker.gun_report` | A deep cannon boom with a long rolling tail, heard across the whole pit |
| `boss.cannon_walker.ranging_puff` | A lighter crack and a soft puff (no damage sound, ever) |
| `boss.cannon_walker.incoming` | A doppler shell whistle, last 20 ticks before any Long Gun impact |
| `boss.cannon_walker.impact` | A heavy blast with sand patter |
| `boss.cannon_walker.mortar_thump` | Two hollow "thoomp"s from the tubes |
| `boss.cannon_walker.mortar_whistle` | A falling whistle that rises in pitch over 50 ticks |
| `boss.cannon_walker.fuze_set` | A breech hatch and three ratchet clicks |
| `boss.cannon_walker.airburst` | A sharp crack overhead and a shower of metal patter |
| `boss.cannon_walker.vent` | A steam hiss and louvre clatter |
| `boss.cannon_walker.stomp_lift` / `stomp` | A hiss as the leg rises; a ground-shaking slam |
| `boss.cannon_walker.whistle` | A two-tone steam whistle: displace, and the phase change |
| `boss.cannon_walker.mantlet_bolt` / `mantlet_fall` | Four sharp bolt pops; a huge metal slab crash |
| `boss.cannon_walker.star_shell` | A pop high up, then a long fizzing flare |
| `boss.cannon_walker.barrage` | Rolling thunder of many guns, one line per beat |
| `boss.cannon_walker.kneel` | A long metal groan and settling hydraulics |
| `boss.cannon_walker.kite` | A reel whine and a wind flutter |
| `boss.cannon_walker.battery` | A cliff shutter grinding open; a slightly higher report than the Long Gun |
| `boss.cannon_walker.death` | Legs giving way one by one, a final misfire click, silence |

## Build plan

**Classes (Exile Frontier, `boss/walker/`):**
- `CannonWalkerEntity` (Monster): phase as synced data (`PHASE`, as the built bosses), turret yaw and elevation,
  lifted leg and kneel as synced data; damage routing by part; leash, reset and snapshot hooks; death sets
  `boss/cannon_walker` in `FoundryData` and calls `Resonance.bossFell`.
- `WalkerGunnery`: the attack scheduler (brackets, mortars, airbursts, barrages, batteries, rolling shot) and the
  combination rules; kept out of the entity so the entity stays small.
- `WalkerPart` (NeoForge `PartEntity`): the hitboxes, each with a bone, a box and a damage multiplier.
- `WalkerShellProjectile`: a visible ballistic shell with its landing point and flight time fixed at firing (so the
  client draws the same arc the server scores). Kinds: ranging, effect, armour-piercing, airburst, mortar, rolling.
- `SpotterKiteEntity`, `FallenMantletEntity` (falls, becomes blocks), `StarShellEntity` (a light-giving flare).
- `RangingChargeItem`, `FiringTableBlock` (summon, as `KindledCrucibleItem` and `StormLensItem` do).
- Client, on the art branch's pattern: `CannonWalkerModel` (`HierarchicalModel`), `CannonWalkerAnimations` (with
  `Keys`), renderer with the glow layer, `SpotterKiteModel`; tooling in `tools/model-preview/` for posing.

**Data:** entity types, sounds.json and .ogg slots, lang (names, defeat line), loot table, recipe for the ranging
charge, the Proving Range and hangar structure templates plus a structure set at the Erg's edge (worldgen thread),
range stone, range brick and mantlet plate blocks, bestiary page.

**Reused:** the phase-as-synced-int, leash-home-and-heal and `Resonance` checks from `SlagRegentEntity`; the
telegraph-then-strike lists from the Regent's waves and eruptions and the Orrery's strikes; Foundry-stone rules for
range stone; Cast Locks for the hangar; Exile Core's body for limb spread and Adrenaline for Dissonant.

**Should become shared boss primitives (not live in this class):**
1. **Telegraphed strike**: shape (circle, ring, line, cone, column), tell ticks, tell particles and sound, damage
   share, once per player, cover test. The Regent's `Wave` and `Eruption` and the Orrery's `Strike` are three copies.
2. **Fairness director**: per-player threat budget (no two impacts within 20 ticks unless both shown 40 ahead), keep-
   out zones (no mortar near a bracket midpoint or a barrage gap), and a grace window after knockback.
3. **Boss arena**: bounds box, leash and reset-heal, Hollow seal, placed-block policy (loose blocks), and a snapshot
   that restores the arena after the fight.
4. **Multipart hitboxes**: part entities bound to model bones with per-part damage multipliers and per-part pools.
5. **Blast cover test**: a block ray from the blast centre to the player's eyes; also "open sky above" for bursts.
6. **Dwell tracker**: how long each player has been in a state (above the boss, still, under cover, in the dead
   zone). The Regent's `aboveTicks`, the Orrery's `stillFor` and this boss's Hollow and displace triggers are one thing.
7. **Group scaling**: the ×(1 + 0.75 × (players − 1)) health set at summon, plus a per-boss table for counts.

**GameTests (each a structure with dummy players):**
- A bracket's effect lands within 0.5 blocks of the puffs' midpoint, exactly 40 (P1) / 30 (P2) ticks after the short.
- A player 3 blocks from an effect behind a traverse takes nothing; in the open, 20%.
- The Long Gun never targets a player within 10 blocks; the mortars never within 12.
- Displace starts after 100 ticks with half the group in the dead zone; kneel after 80 in P2.
- Damage routing: breech 150% only while hot, legs 50%, mantlet 50% from the front past 8 blocks, kneel 200%.
- Every barrage line has a gap of at least 6 blocks; consecutive gaps lie within 10 blocks; no mortar lands within 6
  of the next gap; no bracket fires during a barrage.
- No player is stomped twice within 40 ticks; no player takes two impacts within 20 ticks unless both were shown 40
  ahead.
- A player-placed block within 4 blocks of a blast breaks; range stone and blocks in a gun pit do not.
- No player in the pit for 200 ticks: it walks home, heals, and the arena restores.
- Hollow: 100 ticks behind one wall makes the next bracket armour-piercing with red puffs, and it breaks that wall.
- Phase reaches the client: `PHASE` is 2 after 50% and 3 at 25% only in Dissonant.

**Bestiary page:** the Cannon Walker, *Tormentum gradiens*, with its three cover rules, the bracket diagram, and a
Ledger margin note. Its kill and Resonance mode go in the ledger (`docs/progression/ledger/bosses.csv` gets a row).

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Material: gunmetal, a Tinkers armour material with Mantlet.
- Counter-battery: players bring their own Create Big Cannons.

The questions as the planning pass left them:

1. **The Walker's Tinkers material.** Material call C8 recommends merging gunmetal into nethersteel. Options:
   (a) gunmetal stays, as the armour material with **Mantlet** (directional blast shield), the plan above;
   (b) follow C8: the Walker drops nethersteel (no Tinkers role of its own) and Mantlet moves to another material;
   (c) the Walker drops engine bronze with Mantlet, and gunmetal goes.
2. **Big Cannons counter-battery.** (a) As planned: two gun pits with cannon mounts, players bring their own cannon
   and shells, hits count 3% each and draw a bracket back; (b) the pits come with a pre-built cannon and shells in the
   hangar's loot, so every group can try it; (c) no counter-battery: the pits are only cover.
