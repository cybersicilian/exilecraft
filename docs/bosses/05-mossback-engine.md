# The Mossback Engine

**Rung / act / level band:** rung 3, Act 3, levels 20-28. **Fight:** 2.5 to 3 minutes, 2 phases
(a third in Dissonant). **Status:** slices 1 and 2 built, not yet compiled or seen in a game (2026-12-07,
`boss/mossback/`). Slice 1 (#2297): the burrow verb, cogvines and the root rule, slams, stamp, plough, exhaust, the
Burn-off, reset, loot and four GameTests. Slice 2 (#2578): the shrine (`tools/structures/mossback_shrine.py`, the
`mossback_shrine` jigsaw structure), the heart plinth and its mound (`MossbackPlinthBlockEntity`, `MossbackMound`), the
cog toss with its own projectile (`MossbackCogToss`, `MossbackCog`), Dissonant's Gyre (`MossbackGyre`) and four more
GameTests (`MossbackShrineGameTest`). Slice 2's second half, also #2578: the vent cycle (`MossbackVents`, the
shrine's copper grates found on the ring), the burrow crushing blocks placed in the fight, the Burn-off burrowing to
the plinth (a harmless marked lane, `MossbackBurrow.approach`), Hollow's arch walls and the arena block guard
(`MossbackGuard`), with three more GameTests. #2653 finished the anti-cheese: blasts spare the arena as breaking
does (`MossbackGuard.onDetonate`), and vines sprout on whoever stays dug in or on a pier top (`MossbackLinger`), with
three more GameTests. A spawn egg still wakes one anywhere (no guard, no vents). The rolling
plates' entity is `MossbackPlate` (#3100, written 2026-12-10, not yet compiled: shed as Dissonant's phase 3 begins, three
lanes, topples into a stall that flips the burrow once, then cracks; GameTest `toppledPlateFlipsIt`); the cog's model, the plinth's and tile's art and the sounds are #2648 (the cog and the Selenarch's
slab fly placeholder cubes until then).
**Signature verb:** lead its burrow: aim the Engine's tunnelling charge so it ploughs the cogvines out by the root and
breaks itself on the footings of the shrine's piers.

## Who it is

We built the Mossback to keep the copper terraces clear, and it was the first thing the order ever built out of something
alive. Inside it is a woodlouse the size of a cart, bred in the terrace damp: the order cased it in brass, geared its
joints and set Resonance gears in its belly. The bell masters called it **the First Heresy**, because the order tuned
metal and left living things to their own note (Ian, 2026-12-03: "the first biomechanical creation"). They let it work
anyway, and it was not the last. Every morning it tunnelled under the terraces and ploughed the cogvine roots out so the
steam lines stayed open, and it did the job for ninety years without a complaint. When the order left,
nobody shut it down; it dug in on its last instruction and the moss took it. Mend its heart and it remembers that one order: keep the floor
clear. You are standing on the floor.

The Engine is a living pill bug inside a machine in Create's own look: seven segments of brass casing over an
andesite keel, a Create cogwheel at every joint, three pairs of piston legs on wooden extension poles, two brass gauges
for eyes over a stepped drill, copper pipes for antennae, two steam whistles on its tail, and a heart of Resonance-driven
gears in its belly. It curls into a drill wheel and screws itself into the ground, and it travels under the floor with
only its whistles showing (Ian, 2026-12-03: "a steampunk / create design aesthetic and be a burrowing enemy"). The
animal shows where the casing parts: living chitin between the bands, its pale underside when it curls, its own legs in
the piston sleeves, and shell under every crack ([#2062](https://github.com/cybersicilian/exilecraft/issues/2062),
§ Model). Its grudge is not with you; you are one more thing
growing where it was told nothing should.

## Summon and arena

**Where.** One Mossback shrine per Verdigris Wilds region (structure `exile_frontier:mossback_shrine`, placed by the
worldgen thread like the biome's `verdigris_boulder`). From outside it is a sunken round courtyard with a moss-covered
mound in its north quarter. The mound is the sleeping Engine, curled and dug in to its tail, and it looks like one of
the biome's verdigris boulders with two brass pipes in its top. It foreshadows the fight before anyone knows what it is.

**How it is called.** The heart plinth at the centre holds an open gear frame with three sockets. Fit two Create
cogwheels, one Create shaft and one bronze ingot (`#c:ingots/bronze`, Act 3's alloy, so the fight ends Act 3 rather
than opening it, #1326; it was a brass hand, an Act 1 part) (use each on the plinth; a missing part shows through Exile Core's
`Cue.want` ghost). Then turn the frame with a Create hand crank for 3 seconds. The shaft spins, a line of gears in the
floor lights up from the plinth to the mound, and over 100 ticks the mound blows its whistles, heaves itself out of the
ground and unrolls (the wake, with no attacks).
*Built (#2578):* the crank is Create's hand crank worked on the plinth (held use, 60 ticks); the frame reads the
parts by item tags (`exile_frontier:mossback/cogwheels`, `/shafts`, `/cranks`, and `#c:ingots/bronze`), so Exile
Frontier needs no Create code. The gear line shows as sparks along the floor. The plinth heaps the mound 12 blocks
along its `facing` whenever no Engine is awake and nobody is within 30 blocks; a reset sends the Engine back to sleep
there (it is removed and the mound heaped again), so a retry is a fresh wake.
Everyone within 30 blocks of the plinth when the wake ends sets the group size the boss health scales to.

**Shape (all in blocks, the plinth is 0,0).**

| Feature | Size and place | Role |
| --- | --- | --- |
| Floor | Disc of radius 20, verdigris tile, sunk 3 below the land | Where cogvines grow |
| Wall | Radius 20 to 21, 4 high and 4 deep below the floor, 4 open arches (3 wide, 4 high) at N, E, S, W | A burrow that meets it erupts, dazed |
| Heart plinth | 3×3, 1 high, at the centre; the floor within radius 3 never grows vines | Summon, phase-change dock, always-safe ground |
| Piers | Four, 3×3, 5 high, at (±8, ±8), about 11 out on the diagonals; footings 4 deep under the floor | A burrow that meets a footing throws the Engine out onto its back; two strikes break a pier |
| Steam vents | Eight 2×2 grates at radius 16, at 22.5° plus every 45° (never lined up with a pier) | Phase 2 eruptions |

**Arena rule.** The Engine never goes more than 19 from the plinth; the wall keeps it in. Its leash is 28 from the
plinth, as with the built bosses (Keeper 30, Regent 32). If no player has been within 30 blocks for 200 ticks it
resets: it burrows back to its sleeping place and settles into its mound, and its health refills. Vines wither, and broken piers set
back up over 200 ticks (the shrine stone is artificer work and holds its shape). A retry finds the same arena.

**Anti-cheese.**
- *Digging in.* Shrine tile, pier and wall blocks cannot be broken while the Engine is awake (the Foundry stone rule,
  scoped to the arena). A player who stands 2 or more blocks below floor level for 60 ticks has vines sprout over
  them, with the normal 30-tick sprout tell, and then the normal root rule applies.
- *Pillaring.* Standing on a pier top works for a while, since the Engine can't reach it. Vines grow where you linger,
  though: 100 ticks on a pier top sprouts vines there (30-tick tell). A burrow that strikes a pier's footing throws
  whoever is on top 2 blocks outward, for no damage, with 20 ticks of grace.
- *Blocks placed mid-fight.* They never stop a burrow; the furrow heaves up and crushes any player-placed block in its
  lane (removed, no drop). Only the piers' footings, the wall and Dissonant's toppled plates (they bite into the tile)
  stop it.
- *Hitting it underground.* While it tunnels it is under the floor and takes no damage; only the whistles show. Flips,
  dazes and slams are the windows.
- *Ranged from the arches.* The arches count as inside. Past the wall you are outside the boss bar's 30-block count,
  and cog tosses still reach you (see Attacks).

**Hollow** seals the four arches with grown cogvine walls for the whole fight.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** It rolls through plants, fences and
saplings in its path, nothing harder. Shrine tile, piers and wall are arena blocks; a pier's footing breaks only to
its own burrow, as above (the lever). **At rest** it sleeps in its mound, which is its foreshadowing: the two whistle
pipes puff steam on a slow breath, and the moss within 3 blocks of the mound is grazed bare in patches, a boulder that
eats. **In the fight** moss sloughs off its back where it walks, soft mats on the tile, until the Burn-off strips it.
The mats are look only, never ground the cogvines favour, so where the vines come from stays the root rule's alone.

## Model

**Built 2026-12-03** on the GeckoLib pipeline (README § Building a boss's look): the rig is
`tools/textures/boss_drafts/mossback_engine_rig.py`, its clips `mossback_engine_clips.py` (the toolkit) and
`mossback_engine_moves.py` (the clips), its effects `mossback_engine.effects.json`; `bosses.py --only mossback_engine`
bakes them into Exile Frontier (`geo/entity/mossback_engine.geo.json`, `animations/entity/mossback_engine.animation.json`,
`textures/entity/mossback_engine.png` with its `_glowmask` and `_cracks`). Open it in the geo viewer with
`?model=mossback_engine`.

**Look: Create's.** Ian, 2026-12-03: "I'd like this to have a steampunk / create design aesthetic and be a burrowing
enemy." The keel and the legs are andesite casing, the shell is brass casing in two bands (the upper band riveted and
streaked with verdigris, the lower one dark), a Create cogwheel turns on its axle at every joint on both sides, the eyes
are two brass-cased gauges with amber dials and red needles, the nose is a stepped steel drill on a brass mount over an
iron plough, the antennae are copper pipes, and the tail carries two copper fluid pipes topped with Create steam
whistles. The moss stays: mats and tufts over every plate until the Burn-off. HD skin (2× texels) painted from
`palette.json`'s ramps; the casing finish draws Create's planked casing faces.

**The animal under the casing** (the First Heresy, #2062, 2026-12-09). The woodlouse shows wherever the casing parts:
- **Joints:** `chitin_N`, grey living chitin (`hide`), fills the groove between each pair of brass shells. It opens
  wide as the body curls, and from phase 2 it lies under the heat seam. A chitin collar stands behind every cogwheel.
- **Back:** `<seg>_carapace` is its own living back, whole inside each brass shell. It is bared when a shell sheds
  (Dissonant).
- **Belly:** `<seg>_belly` is the soft, pale underside (`tallow`) under every keel, in two strips either side of the
  heart on the middle plate. Curled, it is the inside of the wheel.
- **Legs:** `leg_{l,r}N_limb` and `_tarsus` are its own jointed legs, gripped in the piston sleeves. They show under
  each cylinder to a knee knob, then down the inside of each pole to a claw by the foot.
- **Wounds:** the keel, bands and shells crack `breach` (`geo_cracks.py`). The casing splits with a lit metal lip, but
  what it gouges open is living shell (the shells' and bands' `under`, `hide`; the keel's, the pale belly), and the
  crack itself bleeds, as the boss-parts rule asks of organic parts. The chitin wounds, never cracks.

**Silhouette:** a segmented brass pill bug with a mossy back, a drill for a nose and two whistles on its tail. Standing
it is 98 px long (6.1 blocks; 7.6 with the antennae), 56 wide (3.5) and 35 tall at its mossy back (2.2; 50, 3.1 blocks,
to the whistles). Curled it is a drill wheel 59 px across (3.7 blocks) with its moss, 53 (3.3) once the moss is gone:
the drill on the rim, the twelve cogs ringing the hub like a planet gear set and the heart glowing in the middle.

Model pixels, y up, front −z, feet at 0. Seven segments 14 long, jointed 20 up at their keels' edges; each joint turns
360/7° (51.4°) about x to close the wheel, +x forward of the middle and −x behind it.

```
root
└ wheel                  pivot (0, 29.5, 0): the curled wheel's centre; turned to face its target when curled
  └ body                 the middle; rises 24 px as it curls so the wheel stands on the ground
    └ plate3             andesite keel 40×7×13.5, the middle segment
      ├ plate3_shell     brass upper band 44×6 + lip 52×1; carries plate3_band (lower band 56×8) and moss3
      ├ plate3_carapace  living chitin back inside the shell; plate3_belly (pale underside, two strips)
      ├ heart            brass gear 18×2×18 under the keel, teeth; heart_core [glow: Resonance]
      ├ leg_l3 / leg_r3  hip, cylinder, knee (andesite) > _limb (its chitin leg), _shin (wooden pole, rod)
      │                  > _tarsus (chitin, claw) and _foot (pad, toes)
      ├ plate2 ─ plate1 ─ head        each jointed at its keel's front edge (y 20)
      │   every segment: _carapace, _belly;  plate2: with leg_l2/r2
      │   every joint: seam_N [glow: P2], chitin_N (groove and cog collars), cog_{l,r}N + _hub
      │   head: drill_mount > drill (5 stepped tiers, spins about z); gauges > lamps [glow], lamps_lit,
      │         needle_l/r; scoop (plough); cog_a/cog_b (inside, raised for a toss); antenna_{l,r} > _tip
      └ plate4 ─ plate5 ─ tail        each jointed at its keel's back edge
          plate4: with leg_l4/r4;  tail: uropods, stacks > stack_{l,r} (copper pipe) > whistle_{l,r}
          > cap_{l,r} (hinged lid) and stack_{l,r}_mouth [glow: P2]
```

- **Glow:** the heart's core (Resonance blue-white), the gauge dials (amber; white when `lamps_lit` slides out over
  them on a lock), and from phase 2 the heat seams at the joints and the whistles' mouths.
- **Particles: its own** (Ian: "particle effects should be bespoke for bosses too"; #2061). The set is
  `boss_particles/mossback_engine.json`, its sprites hand-pixeled in `boss_drafts/mossback_engine.particles.txt`:
  `steam` off the whistles, `jet` (the exhaust's blast), `soot` (burning moss), `spark` and `swarf` (gears and drill),
  `moss_fire`, `dust` (landings), `heave` (the floor breaking open), `chips` (casing and rivets), `clod` (the shrine's
  soil as it digs) and `moss` (shreds off its back). The clips throw them; the fight's server effects send them with
  `BossParticles.of("mossback_engine").get(name)`, never vanilla's.
- **What the fight code sets** (none of it is in the clips): phase 2 hides the moss bones (`moss_head`, `moss1` ..
  `moss5`, `moss_tail`) and shows `seam_1` .. `seam_6` and `stack_{l,r}_mouth`, hidden in phase 1. Without the moss a
  curled or flipped pose stands 3 px high, so the GeoModel lowers `root` 3 px in those stances in phase 2. `whirr` (the
  heart and cogs turning) runs on its own controller all fight. The buried clips (`dig`'s end, `lock`, `tunnel`) draw
  the Engine sunk so only its whistles show; the entity's position stays on the floor. The heart cracks (the `heart`
  zone) by its own hits, doubled while flipped; the shell cracks from the middle plate out; moss never cracks.
- **Multipart, and why.** One square vanilla hitbox can't match a body nearly twice as long as it is wide. Standing,
  the Engine uses two NeoForge `PartEntity` boxes, each 3.5 wide and 2.25 high, at ±1.5 blocks along its facing.
  Curled above ground (flipped, gyre), one 3.7 box (3.3 in phase 2). Tunnelling, none: it is under the floor. Its
  attacks on players are tested against the drawn shape, as an oriented box or lane, never against the AABBs.

## Animations

Long states are synced data (`STANCE` byte: DORMANT, WALK, DIGGING, LOCKED, TUNNELLING, FLIPPED, DOCKING, GYRE; plus
`PHASE` int and `AIM_YAW` float for the lane), so a late joiner sees the right pose. One-shots are entity events:
vanilla 4 for melee, Frontier's own numbers from 70. Every clip below is in `mossback_engine.animation.json`; "hold"
clips stop on their last frame until the next state.

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `idle` | STANCE WALK, no target | 40 loop | Gauge needles twitch, plates rise in turn, a whistle lid ticks |
| `walk` | limb swing | 20 loop | Legs step in a front-to-back wave, body bobs |
| `summon` | STANCE DORMANT → WALK | 100 (11 beats at 132 bpm) | The mossy mound, tail up, raises its whistles and shrieks, heaves out of the ground rolling back, unrolls plate by plate, stands, lays its antennae out, revs its drill |
| `dig` | STANCE DIGGING | 20, hold | It rears, the drill spins up, and it screws itself into the floor nose first, curling until only its whistles show |
| `lock` | STANCE LOCKED | 20, hold | Buried; the whistles rise and shriek at tick 10, the lane fixed |
| `tunnel` | STANCE TUNNELLING | 10 loop | The whistles plough along the lane, leaning into it |
| `erupt` | event 73 (wall, lane end, Hollow brake) | 20 | It bursts up out of the floor, uncurls and lands, dazed (gauges stutter) |
| `erupt_flip` | event 71 (pier footing) | 12, hold | It bursts up against the footing and lands on its back |
| `flipped` | STANCE FLIPPED | 20 loop | On its back, legs kicking in pairs, heart to the sky |
| `right_itself` | event 72 | 14 | Over onto its side, then its feet |
| `slam` | event 4 | 40 (impact 30) | Head and front plates rear up, heart showing, drill spinning; the slam |
| `double_slam_l` / `_r` | event 74 | 60 (impacts 30, 50) | A slam, a 90° grinding turn left or right, a second slam |
| `stamp` | event 75 | 10 (impact 7) | All six feet lift and stamp at once |
| `cog_toss` / `cog_toss_two` | event 76 | 20 (release 15) | The head dips, one or two cogs rise onto the plough, then it flicks them |
| `exhaust` | event 77 | 45 (blow 25) | The stacks swivel back toward the target, the whistle lids chatter, then they blow |
| `dock` | STANCE DOCKING | 100 | It sits astride the plinth, legs braced; the moss burns off plate by plate from the middle out; gauges pinned |
| `gyre` (Dissonant) | STANCE GYRE | 10 loop | Curled, spinning in place at the wall, drill out |
| `shed_plates` (Dissonant) | event 78 | 20 | Shells 1 and 5 tear off and fly clear |
| `death` | vanilla death | 40, hold | It topples onto its back, kicks, folds its legs; the drill spins down and the needles fall |
| `whirr` | always, own controller | 60 loop | The heart gear turns; the joint cogs turn, each opposite its neighbour |
| `stagger` | event 83 (a leg comes off while it stands, no blow winding) | 12 | The shell jolts back, the head ducks, the needles swing; it steadies |
| `finisher_mark` | finisher mark (event 100) | 20, hold | It rears over the marked player, heart showing, drill grinding |
| `finisher_seize` | finisher seize (101) | 12, hold | Its front comes down and it rolls shut round them |
| `finisher_kill` | finisher kill (102) | 20 (bears down 14) | Rolled shut, the wheel works back and forth and bears down |
| `finisher_break` | finisher break (103) | 18 | It springs open, drops them and shakes its head |

### Legs and Rolled (built 2026-12-13, #3096, #2737; not compiled)

- **Its six legs are limbs** (`MossbackRig.LIMBS`). Each one lost slows it by 8% and its body lists toward the side it
  lost legs on and sinks (`Sag`); the legs it has left are swung at the hip so their feet stay on the floor
  (`MossbackEngineGeoModel.plant`). With three gone it lies on its belly: it can't lift its feet for the Cogvine Stamp
  or rear for a Shell Slam or Double Slam, so neither starts, and its burrows come a quarter sooner. Breaking its legs
  trades the sprouts and the slams for more of the lane it has to be led down. A reset grows them back.
- **Rolled** is its finisher (`MossbackFinisher`, `docs/bosses/finishers.md`): it rolls shut round a spent player and
  grinds. Blows on its soft underside free them: all of the held player's, and anyone's on its flesh or heart; 1.5% of
  its health. It rolls nobody while it burrows, lies flipped, docks or spins its Gyre.

## Attacks

Shares are of an on-band player's total health. Exile Core's body places each hit by its cause: burrows on torso and
legs, slams on torso, vents and fire on legs. No attack lands on the head limb, so no hit is a head one-shot.
Minimum tell at this rung is 20 ticks. At most two tells run at once, and never two that land on the same player in
the same tick. After any hit from the Engine a player gets 20 ticks of grace from its damage.

**The root rule (both phases).** Cogvines grow on the floor in two visible stages. A *sprout* is a pale shoot on the
tile with a soft rustle, and lasts 30 ticks. A *grown vine* is a dark green tangle with small copper cogs in it. Stand
on grown vine for 10 ticks in a row and you are rooted: a snap, and vine loops round your legs. While rooted you can
turn, attack and use items, but not move. To get free, press jump 3 times (about 6 ticks), or an ally hits the vine at
your feet once. Roots let go on their own after 60 ticks. After any release you have 40 ticks of root grace, and the
tile you stood on withers. Sprinting across grown vine never roots you.

### Phase 1: Moss-backed (100% to 50%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Lead burrow** (every 200) | The lamp beam lands on one player and follows them while it rears and screws itself into the floor (20, drill whine and grinding soil, `dig`). Then it locks (20): its whistles rise out of the floor and shriek (`lock`) and crushed-moss dust marks a 3.5-wide lane to the first pier or wall, while a rumble rises | It tunnels the lane at 0.9 blocks a tick, up to 30 blocks, the floor heaving over it. It tears out every vine in the lane by the root and crushes any placed blocks. Into a pier's footing: it **erupts onto its back and is flipped for 60 ticks**, its heart takes ×2 damage, and the pier cracks (the second strike breaks it into a 1-high rubble mound). Into the wall: it erupts 2 back and is dazed for 20 | The target picks the lane: stand so a pier is behind you, or with the vines between you, then step 2 blocks sideways after the shriek. Everyone else stays out of the dust lane | 40%, thrown 1.5 blocks sideways out of the lane |
| **Shell slam** (cooldown 60, only with a player within 4.5 blocks in front) | It rears (26): the head and front plates go up, the heart shows, and gears grind (`slam_rear`) | The front comes down over the drawn area: 3.5 wide, from its middle to 2 blocks past its head | Step to its side or behind it. The flanks are always safe | 35% |
| **Cogvine stamp** (every 240, 120 after each burrow) | All six feet stamp (10, `stamp`), then sprouts appear (30, `vine_sprout`) | A ring of vine tiles from 4 to 9 blocks around it, about 40% of the tiles in that ring, grows in | Get off the sprouts before they grow, or plan a burrow lane through them | None; it sets up roots |
| **Cog toss** (every 100, never during a lock) | The head dips toward a player more than 8 blocks off who is not the burrow target. A cog shows on the scoop with a clank (`cog_toss`, 15), audible from anywhere in the arena | A 1-block cog bounces along the ground toward them, twice, and stops at the wall | Sidestep or jump it. Range is not safe, but it reads | 15% |

**At 75%: the Plough.** From here a stamp is followed 30 ticks later by a burrow, and the burrow goes for whoever is
nearest the new sprouts. Done right, the burrow ploughs out the sprouts it just sowed. Done wrong, the target is still
standing in them when the vines grow.

**Phase change at 50%: the Burn-off** (see The memorable moment). During it the Engine makes no other attacks.

### Phase 2: Burned clean (50% to 0; to 25% in Dissonant)

The moss is gone. The shell is hot brass with glowing seams, and the Engine is louder and quicker (walk speed 0.24 → 0.3).

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Hot burrow, twice** (every 180) | First burrow: the same dig (20) and lock (20). The second goes for a different player if there is one; it never surfaces, it turns under the floor and gives only a 25-tick lock: the whistles rise and shriek and the dust lane appears | Same lane rules at 1.0 blocks a tick. Grown vines over its lane catch fire from the hot shell for 60 ticks, then are gone. Into a pier's footing it **erupts onto its back for 45 ticks** (×2 heart). If the first burrow flips it, the second is cancelled | As phase 1. Listen for the second shriek, and don't run into the burning lane the first burrow left | 40% |
| **Double slam** (cooldown 80) | The same 26-tick rear, then after the first impact a 90° turn with a grind (16) | Two slams. The second lands on its new front, and its impact sows a stamp's ring of sprouts (30-tick tell) | Stay on a flank. After the turn, the flank you were on may be the new front, so move with it | 35% each |
| **Exhaust breath** (cooldown 100, a player within 8 blocks behind it for 20 ticks) | The stacks swivel toward that player and the caps chatter as a whistle rises (`exhaust_whistle`, 25) | A steam cone 8 long and 60° wide behind it, for 20 ticks | Get to its flanks. Front and back are now both dangerous; the flanks still aren't | 30% over the 20 ticks |
| **Vent cycle** (every 300) | Each grate rattles and gives off wisps 30 ticks before it bursts (`vent_rattle`). The bursts go clockwise, 10 ticks apart, starting at the vent nearest the Engine | Each bursts as a 2×2 column 6 high, and vines within 4 of a vent grow straight to grown, with no sprout stage (on that vent's 30-tick tell) | Inside radius 13 there are no vents. Follow the sequence round, or stand in the gap behind the burst | 25%, lifted 1 block (no fall damage) |
| **Cog toss, two cogs** (every 100) | The same tell, two cogs on the scoop | Two cogs, 20° apart | Step out between them or past them | 15% each |

### Phase 3, Dissonant only (25% to 0)

See Resonance modes.

## The memorable moment

**The Burn-off, at 50%.** The Engine stops whatever it is doing and burrows to the centre. The lane it takes is marked
like a burrow's but does no damage, and it erupts beside the plinth. It docks on its own heart, the frame you fixed. The floor gears spin up with a rising
whine, and every vine in the arena starts to smoke and glow orange. For 100 ticks (5 seconds) it sits there and its moss
burns off its back, plate by plate. At tick 100 a wall of fire runs out from the plinth at 0.4 blocks a tick **along the
vines only**. Anyone on vine when it arrives takes 45% and burns for 4 seconds. Bare tile does not carry it, so the
furrows your burrows ploughed are firebreaks. So are the plinth's 3-block clear ring, pier tops, rubble and the arches.

This is the payoff for phase 1's verb. A group that led the burrows well has a clear arena and watches the fire go round
them. A group that didn't is running for the middle through smoking vines, and that is a story too. When the fire is
out, the floor is scorched black (a `scorched_tile` blockstate on shrine tile). The vines are all gone, and the Engine
gets up with its seams and whistles glowing and comes off the plinth. The second set piece is flipping it: the drill
wheel bursting up out of the floor against a pier's footing, turning over and kicking its legs in the air with its blue
heart shining. Everyone gets to that part.

Build: the docking is a `STANCE DOCKING` timer. The fire front is a Telegraph ring (see Build plan) that spreads by
flood fill over the cogvine blocks at 0.4 blocks a tick, so its edge is exactly the vine edge. The scorch is a
blockstate, so every client sees the same floor.

## Difficulty and fairness

**A first attempt.** A new group spreads out and hits it, and gets rooted in a stamp ring they didn't notice. The
first burrow locks on someone in vines and they learn the jump-to-struggle. They waste burrows into the wall. They reach
50% with vines everywhere, and one or two die to the Burn-off because nobody ploughed. In phase 2 the second hot burrow's
shriek catches someone running from a vent. A typical first try ends around 30%, with three of the four dead.

**Mastery.** The burrow target calls it ("digging at me, NE pier"), stands with a pier at their back and steps clear
on the shriek. That gives about four flips in phase 1 and three in phase 2. With each flip worth 3 seconds of ×2
damage, a skilled group finishes in about 2 minutes 20, against 3 minutes 30 for a group that only chips at it. A
skilled group also spends its piers carefully. The piers are a finite resource (eight flips in all in Standard), and
the end of phase 2 is hardest because by then the piers are rubble.

**Why each death reads as yours.** Every damaging attack has a tell of 20 ticks or more, and the same tell always
means the same attack. The lamp beam on you means a burrow; the whistles' shriek means the lane is fixed; rearing means a slam to
the front; chattering stacks mean steam to the back; a rattling grate means that vent. The root rule is the same
everywhere: a rustle and a pale shoot always come 30 ticks before a grown vine, and 10 more ticks before it can root
you. A rooted player at the moment a burrow picks them has 40 ticks of tell against about 14 needed (6 to struggle free,
8 to step out). The biggest hit is the Burn-off at 45% plus fire, behind a 100-tick tell with nothing else happening.
No hit kills a healthy player. Hitboxes are the drawn shape: the lane is the wheel's width, the slam is the front
half that comes down, the cone comes from the stacks you can see.

**The hardest combination and its way out.** Late phase 2 (35-50%): a vent cycle running, a double hot burrow, a
double slam's sprout ring, and vines grown fast near the vents. The way out is the inner ring. There are no vents
inside radius 13, vines never grow within 3 of the plinth, and the lanes and fire are drawn on the floor. Stand
between the plinth and a surviving pier, take the burrow into the pier, and the vents never reach you. Exhaust plus slam
is the other squeeze: front and back are both closed, but the two flanks, about 90° each, are never covered by either.

## Adds

None in Standard. The fight is the Engine, the vines and the arena.

**Dissonant: rolling plates** (cap 2 alive). When it sheds plates 1 and 5, each becomes a rolling plate (32 health).
Its model is built (#2052, 2026-12-09): `mossback_plate` (rig `boss_drafts/rolling_plate_rig.py`, the Engine's
materials plus `mossback_plate.materials.json`) is the shed shell itself, its brass-casing lower band (52 px), the lip
and the upper band, moss gone, in two halves either side of a glowing ember seam. Of the two shapes it takes the
tumble: the band turns end over end about its long axis like a log, so its lane is 3.25 blocks wide and 0.9 high.
Clips: `wobble` (10 ticks, its tell, rocking on its face), `roll` (looped, two tumbles a half second), `topple` (it
slams flat and bites 4 px into the tile, held), `crack` (the halves sag and the seam flares, held) and `death` (it
breaks in two and sinks, held). The entity that rolls it is #3100. A plate rolls a straight lane three times: a 10-tick wobble, then a 20-tick dust lane and a smaller click.
It rolls at 0.7 blocks a tick for 15% a hit. Then it topples flat as a 3.5×0.6×0.75 block slab, which bites into the
tile and stops the Engine's burrow (one flip) and then cracks. Killing a plate early also topples it where it stands.

## Resonance modes

**Dissonant: phase 3, "Thrown gear" (25% to 0).** The heart overspins and its blue-white light flickers. It keeps
every phase 2 attack (hot burrows every 140) and adds:
- **Gyre.** It curls against the wall and spins in place, drill out, throwing sparks (`gyre_spin`, 30). Then it digs
  in and tunnels three laps of the arena at radius 15, along a ring of dust marked during the 30 ticks, and erupts where
  it started. Vines over its track burn for 100 ticks,
  so the arena's edge is on fire. Counterplay: be inside radius 12 or on a pier top. Damage 40%.
- **Shed plates.** Once, as the phase starts (20-tick lift with a shriek of metal), it sheds two rolling plates (see
  Adds). The toppled plates are the new stalls once the piers are gone.

**Dissonant-only modifier: Curl** (armor; a trait for one armor part). If you are sneaking when a hit for a quarter
of your health or more lands, you take half and roll 3 blocks back along the ground. 15-second cooldown. It is a
defensive verb; Adrenaline's burst dodge is a different one.

**Hollow counter: "Lead it into the same pier twice and it brakes short."** The Engine remembers each pier that has
flipped it. A burrow whose lane ends at a remembered pier's footing stops 3 blocks short and erupts early, braking
with a shower of sparks and a squeal (`brake`). It uncurls facing the nearest player and goes straight into a Shell slam, with the normal 26-tick
rear. Each pier is good for one flip in Hollow, so the group has to spread its leads and use the toppled plates.
Hollow also seals the arches with vine walls.

## Starborn: the Engine returned (after the Seal)

Tempered reruns ([#3380](https://github.com/cybersicilian/exilecraft/issues/3380);
[mobs for scaling](../inspiration/2026-12-06-mobs-for-scaling.md) § P10). Ian, 2026-12-14: the Mossback Engine is the
first boss to return, there is one shared Starborn Plate, and the returned form comes only after the Seal is broken.
Ian, 2026-12-14 again ([#3509](https://github.com/cybersicilian/exilecraft/issues/3509)): the plate is also Tinkers
plating, the Recurrence's Mossback rung is the Starborn form, and after the Seal the shrine always wakes the Starborn
form (no choice at the crank). **Status:** written 2026-12-14 and 2026-12-15, not compiled, not seen in a game.

**When.** Once the Seal is broken (Act 8, `killed/minecraft:ender_dragon`) and the world has beaten the Engine
(`boss/mossback_engine`), the heart plinth wakes it **Starborn**: the gear line carries starlight while the crank
turns, the bar reads "The Starborn Mossback Engine", and motes of starlight lift off its seams all fight. Until both
hold, the plinth wakes the Engine you know. From then on the shrine wakes the Starborn form every time (Ian,
2026-12-14: there is no choice at the crank; the first form is called only by `/exile boss mossback_engine`). Its first
Starborn kill sets `boss/mossback_engine/starborn`.

**In the Recurrence.** The Mossback rung is the Starborn form (Ian, 2026-12-14; `Recurrence.returned`,
`Tempered.recurs`): same piers, with the Lodestar. The Recurrence does not ask the world's flags, so an operator's
early run meets the same rung. Like every rung it drops nothing, Starborn Plates included: the Recurrence pays once,
at its end, and a run that could be seeded for plates would be a second farm.

**What changes.** Nothing is a bigger number of its own. Its level moves from Act 3's band to the same place in Act
8's (the band-up Starborn mobs already take, `Tempered.level`), so Exile Core's level gap weighs the fight against an
Act 8 character. Phases, attacks, legs, finisher, loot table and Resonance modes are the Engine's. Two things are new:

| New | What it is |
| --- | --- |
| **The Lodestar** (its one new move, every phase, every 20 s, first at 8 s) | Its heart lifts clear of the shell. For 30 ticks two rings of starlight show on the floor: how far the heart sees (16 blocks) and where its flare will land (5). Then for 60 ticks it **draws in every player it can see**, a thread of light from each to the heart, at a walk's pace; running only slows it. When the draw ends the heart flares on everyone within 5 blocks (the burrow's blow) and throws them out. **Answer: put a pier between you and the heart.** A player the heart cannot see is not drawn at all, so the piers you lead its burrow into are now also your cover, and a pier broken to rubble is cover lost. It needs no legs, so an Engine on its belly still does it. It stands still and can be struck throughout |
| **Starborn Plates** | Each part broken off the returned form (a leg; the shell if it ever breaks) drops one Starborn Plate where it broke, once a part: a leg that regrows after a reset pays nothing the second time. **A part then rests for a day of world time** (24000 ticks; a bed does not shorten it), and the rest is kept with the world, not the body: leave the shrine to reset, crank it again, and the new Engine's same leg pays nothing until the day is out (`Tempered.rested`, `Tempering.Rests`; [#3509](https://github.com/cybersicilian/exilecraft/issues/3509)). So a day's fighting pays six plates at most, one a leg. The form you first beat drops none, and a boss the Recurrence called drops nothing, as ever |

**Starborn Plate** (`exile_frontier:starborn_plate`) is the one part every returned boss will share. It is star matter
(`#exile_frontier:star_matter`): one wakes a charger on the Stellar Cannon's crown, as CelesTech's star matter does.
It is also armour plating (Ian, 2026-12-14): Exile Tinkers' **Starborn** material (`exile_tinkers:starborn`, tier 4,
dropped only, like the other boss materials) makes the four armour platings and the shield's, at one plate an ingot's
worth. Its armour is the Wither's Tithebone's, no more; what it brings is its trait, **Lodestar**: while you sneak,
every foe within 8 blocks that can see you is drawn toward you at a slow walk (0.1 blocks a tick, half the Engine's
draw), to arm's length and no nearer. The verb is to gather a fight onto yourself. It keeps the Lodestar's answer
turned round (a foe behind a wall is not drawn), strikes nobody, slows nobody, and knockback resistance scales it, so
a boss stays put. One worn piece is enough; more pieces draw no harder.

**Trials.** `/exile boss mossback_engine_starborn` (and its row on the trial screen's Bosses tab) calls the returned
form anywhere, whatever the Seal; a recorded fight carries `context.form` (`base` or `starborn`) and the form's own
name, and the Fights tab filters by form ([trials.md](trials.md)).

**Code.** The rule is Exile Rules' `boss/Tempered` (with `Tempered.Lodestar`, JUnit `TemperedTest`); the shared half is
Frontier's `boss/Tempering` (the item, `returns`, `raise`, `partBroke`) and `FrontierBoss.form`; the Engine's is
`MossbackEngineEntity.temper`, `MossbackLodestar`, and `MossbackPlinthBlockEntity.returnsStarborn`. GameTests:
`MossbackStarbornGameTest` (plates once a part; a new Engine's legs rest a day; the Recurrence's rung is Starborn and
pays none; the draw and a pier's shelter; the plinth's form by the two flags). The plating is Exile Tinkers'
`LodestarModifier` on the `starborn` material (rule `Tempered.Plating`; GameTest `StarbornPlatingGameTest`).

**Owed.** Art: the Starborn Plate's sprite (a vanilla stand-in now), a `lodestar` clip (it plays the lift of
`shed_plates`), a Starborn skin or glowmask, and its own sounds (it borrows `brake`, `slam` and the beacon's hum).
Play: whether the level gap makes the Act 3 health pool a fair Act 8 fight, and how the plating's draw feels in a
crowd.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Gearwork Heart** (core; heads Act 4's tab, and is crafted with the Foundry Keeper's Cold Crucible into the Keeper's Crucible, enabling Tinkers alloying: Ian's Q7, 2026-12-16, #3567. Its old job, opening first electricity, is stale: electricity is Act 3's work before the fight, #1326) | One for each player present at the wake who is still in range | 1 in 3, one per kill |
| **Verdigris scrapings** (raw verdigris; mixed with copper in a Create mixer into Verdigris alloy, the Tinkers head, binding and armor material, "Grows back durability in sunlight", act 3; see Open questions) | 8-12 | 4-6 |
| **Mossback plating** (trophy part: Tinkers chestplate plating, moss-grown look, Verdigris alloy stats) | 1 | 1 in 10 |
| Apotheosis gems | 1 uncommon, 20% chance of a rare | 1 common, 10% chance of an uncommon |
| Beads | 15-20 topaz beads | 6-10 topaz beads (the table as built pays 15-20 on every kill) |
| Dissonant only: **Curl** modifier | 1 | 1 in 4 |

No finished non-Tinkers gear. Death sets the flag `boss/mossback_engine` and calls `Resonance.bossFell`. The plinth's
gear frame keeps its parts, so a repeat summon only needs the crank.

## Sound

All `exile_frontier:boss.mossback.*`.

| Event | What it is like |
| --- | --- |
| `ambient` | Slow gear ticking under a rustle of moss, like a clock in a hedge |
| `wake` | A long rising crank-and-ratchet, then a hiss of old steam and both whistles |
| `dig` | A drill whining up, then soil and stone grinding as it screws itself in |
| `lock` | Both steam whistles shrieking up out of the floor over a brass click, the one sound every player learns |
| `tunnel` | A deep rumble under the floor that follows the whistles, with tearing roots in it |
| `erupt` | The floor breaking open with a boom of stone and brass; on a flip, legs scrabbling on the shell |
| `flipped` | Legs kicking: rhythmic piston thumps, faster as the timer runs out |
| `brake` (Hollow) | A metal squeal with sparks |
| `slam_rear`, `slam` | A gear grind as it rears, then a flat heavy impact with dust |
| `stamp`, `vine_sprout`, `vine_root`, `root_break` | Six hard footfalls; a soft rustle; a wet snap; a tearing pop |
| `cog_toss` | A clank and a ringing spin as the cog leaves |
| `dock`, `burn_off` | A rising gear whine with crackle; a roaring whoosh that runs outward |
| `vent_rattle`, `vent_burst` | A grate rattling with a rising hiss; a steam burst |
| `exhaust_whistle`, `exhaust` | A kettle whistle rising in pitch; a long roaring vent |
| `gyre_spin`, `plate_shed` (Dissonant) | A grinding spin with sparks; a metal shriek and a ringing fall |
| `hurt`, `death` | A dull brass knock; the gears running down to silence |

Until these are made, the clips' sounds (`tools/textures/boss_drafts/mossback_engine.effects.json`) are vanilla
stand-ins: pistons, a grindstone for the drill, rooted dirt breaking for the digging, an anvil for landings, a flute for
the whistles. Its particles are already its own (see Model).

## Build plan

**Classes (Exile Frontier, `boss/`):**
- `MossbackEngineEntity`: phases, `STANCE`, attack timers, the root rule's scheduling, the Hollow pier memory.
  Built like `FoundryKeeperEntity` and `SlagRegentEntity` (a `ServerBossEvent`, `PHASE` synced, attributes on
  `createAttributes`, flag and `Resonance.bossFell` on death), but with each attack in its own small class (`LeadBurrow`,
  `ShellSlam`, `VentCycle`, ...) so no file grows long.
- `MossbackPart extends PartEntity<MossbackEngineEntity>`: the two standing boxes and the one curled box.
- `RollingPlateEntity`: the Dissonant add.
- `CogvineCarpetBlock`: a non-solid carpet with `stage` (sprout, grown, burning) and `rooting` (true in the arena,
  false where it grows wild in the biome, so the biome's cogvines and the fight's are one block).
- `ShrineHeartBlock` + its block entity: the sockets, the crank's rotation (read from Create's kinetic API), the
  wake. `ShrinePierBlock` with `cracks` 0-2.
- Data: structure `mossback_shrine` (template, structure set, biome tag `exile_frontier:has_mossback_shrine`);
  loot table `entities/mossback_engine`; the sound events; the lang entries.
- Client: GeckoLib on the shared `BossGeoRenderer`. The model, skin, glow mask, cracks and every clip are built (see
  Model). Still to write: a `MossbackEngineGeoModel` that hides the moss and shows the seams and whistle mouths in
  phase 2 and lowers `root` 3 px for curled poses without moss, a controller per stance plus `whirr`'s own. (The
  rolling plate's entity is written: `MossbackPlate`, #3100.)

**Attributes (before Exile Core's level multiplier):** health solo base 222 (720 for four, 1385 for eight, from
×(1 + 0.75 × (players − 1)) counted at the wake), armor 6 (8 until 2026-12-16, Ian's Q5), knockback resistance 1.0, walk speed 0.24 (0.3 in phase 2),
follow range 48. Damage is given as health shares above; it is turned into points from the on-band player health at
level 24.

**One, four, eight.** Solo: the same patterns. The lead burrow always picks the solo player, the struggle-free is the
only escape from roots (3 jumps), the second hot burrow waits 40 ticks instead of 25, and the stamp ring covers 25% of
tiles instead of 40%. Eight: stamp coverage goes to 50%, three cog tosses instead of two in phase 2, and a third hot
burrow above six players. The pier count stays the same; flips become shorter in relative terms because damage per
second rises with the group.

**Shared boss primitives this plan wants** (none of these should live in this class):
1. **Telegraph**: a scheduled ground hazard with a shape (lane, oriented rectangle, cone, ring, column, flood fill
   over a block set), a tell length in ticks, synced markers, and the damage applied with per-player grace. The
   Keeper's `pourLine`, the Regent's `Wave` and the Orrery's `Strike` are three hand-rolled copies of this today.
2. **BossArena**: centre, leash radius, reset when empty, an arena-scoped block-break guard, the placed-block policy,
   the Hollow seal, and a template restore on reset (piers, tile, vines).
3. **Multipart hitbox**: a set of `PartEntity` boxes laid out per stance and turned with yaw, and oriented-box tests
   for the boss's own hits.
4. **Boss phases + group scaling**: `PHASE` sync, the boss bar, Resonance thresholds (50% / 25%), and health set from
   the group size counted at the wake.
5. **Exile Core `rooted` effect**: struggle-to-break (jump presses), ally free, a maximum duration, then a grace
   window. Other bosses and mobs (the Splinter Matriarch's webs, Act 3's Naga) could use it.
6. **Hollow learner hook**: a small interface each boss implements to observe and answer, so `Resonance.hollow`
   checks stop being scattered through each boss.

**GameTests** (`MossbackEngineTest`, Frontier's GameTest server through `tools/game-slot`):
- A lead burrow at a pier flips the Engine for 60 ticks; the second strike on that pier turns it to rubble; a burrow
  at the wall gives a 20-tick daze and no flip. It takes no damage while it tunnels.
- A burrow tears out every cogvine in its 3.5-wide lane and crushes a placed block in the lane.
- Grown vine roots after 10 ticks, never while sprinting; 3 jumps free you; root grace lasts 40 ticks.
- The Burn-off front damages a player on vine and not one on cleared tile, in the plinth ring or on a pier top.
- Every attack's tell is 20 ticks or more (read from the attack classes' constants); no two land on one player in
  one tick.
- Leash and reset: with no players for 200 ticks it refills, and piers, tile and vines restore.
- Dissonant starts phase 3 at 25% and sheds two plates; Hollow brakes short of a remembered pier and slams.
- Health scales 222 / 720 / 1385 for 1 / 4 / 8 players at the wake.

**Bestiary:** a page in Core's format (`docs/bestiary.md`, #18), a line in Frontier's `BestiaryCheck.LIVING`, and a
Systema row: *Volvomachina muscosa* (a new genus, *Volvomachina*, "rolling machine", in `genera.csv`), with the
rolling plate as *V. muscosa*, shed plate. The study stages give lore, the root rule, "it digs where it is led", and
the heart's ×2 weakness.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Verdigris trait: sun-fed, stronger in daylight (C3).
- Piers break after two flips.

The questions as the planning pass left them:

1. **Verdigris alloy's trait.** The materials table says "grows back durability in sunlight". `material-roles.md`
   C3 recommends (a) leaving regrowth to the slime metals and making Verdigris sun-fed, stronger in daylight.
   Options: (a) sun-fed, stronger in daylight; (b) keep regrowth in sunlight. The drop is written so either works.
2. **Should piers break?** As written, each pier is good for two flips and then crumbles. Flips are a resource
   spent across the fight, and the end of phase 2 has none left (Dissonant's plates add a few). Options: (a) as
   written; (b) piers never break, which is more forgiving and keeps the arena more stable; (c) piers break, but
   the Burn-off sets one back up, which gives phase 2 a fresh stall.
3. **The Gearwork Heart on first kill.** Options: (a) one for each player present, as written, so everyone can start
   their own electricity; (b) one per kill, shared, which keeps the core scarce and asks the group to share a base.
