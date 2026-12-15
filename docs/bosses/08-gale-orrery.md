# The Gale Orrery

**Rung / act / level band:** rung 5 / Act 5 / 36–45 (the Orrery is level 42). **Fight:** 4 minutes, 2 phases (a
third in Dissonant). **Status:** built (#181); this plan gives it a real model and rebuilds the fight around its verb.
**Signature verb:** find the lee: read which way the next gust will blow, and put something solid between you and it.
**Lever (a condition, #1130):** you are in lee when the wind's ray to you is blocked. A crag, a planet, the boss, a
storm pin, a wall you build, a Create sail, a golem or servant or friend standing upwind all block it; heavy armour or
the anchor draught's weight (knockback resistance) takes off up to 80% of a shove on top. **Built (#1130):** `Lee` in
exile-rules and `GaleOrreryEntity.inLee`: every gust, the sweeping one and Hollow's aimed one, checks the ray.

No other boss on the ladder asks this. Bracing (crouching) is the fallback and works against most gusts, but the
Orrery's best attacks ignore bracing. Only lee saves you then: shelter on the side of a rock, a pin, a planet or the
boss itself that faces away from the wind. Unlike "break line of sight", lee depends on the wind's bearing and not on
where the boss is, and the things that give it move.

## Who it is

We built it to keep the sky's time: three rings, two weights and a lens to read the stars by. When the stars came down
it kept turning with nothing left to read, and the storms got into its gears. It still answers a lens held up to the
lightning. The only test it has left for whoever calls it is whether they can stay where they stand.

## Summon and arena

- **Call.** A Storm Lens used on a lightning rod at y ≥ 140 in a thunderstorm, as built (`StormLensItem`). New: the
  rod must stand on a summit. At least 60% of the columns within 12 blocks of the rod must have ground no more than 6
  blocks below it. Otherwise the lens fizzles with `Cue.no` and the lore line "The peak is too narrow to hold it."
- **Where to call it.** Any summit that passes the test. The Welkin's storm-watches stand only on such summits, each
  with its rod already up (`docs/welkin.md`, "Summits"), so a player who finds one has found a place to call it.
  The weather engine makes no storms above the clouds; the Welkin's own thunderheads build readiest over summits
  (`docs/welkin.md`, "Storms over the cloud sea", #1608), so a caller waits a few minutes for one.
- **Arrival (100 ticks, boss can't be hurt).** A visual-only bolt hits the rod. The Orrery sinks out of the clouds
  from rod+30 to its hover height. Three more visual-only bolts drive three **storm pins** into the summit, 7 blocks
  from the rod, 120° apart, at a random starting bearing. Its outer ring spins up with a rising roar. Then the boss bar
  shows.
- **Arena.** A cylinder centred on the rod: radius 20, from rod − 10 to rod + 24. The summit's own crags and boulders
  are part of the fight, because they give lee.
- **The storm holds.** While the Orrery lives, it keeps the thunderstorm over the arena (`Sky.summonThunder`, as the
  Recurrence does). The built flight when the storm ends is removed: weather the players can't control must never end a
  fight.
- **Rim draft (the leash for players).** A band of streaming cloud particles marks radius 20. A player who is blown
  past it, or drops below rod − 6 inside it, is **caught**. Their fall distance resets, the wind lifts them straight up
  until they are 2 blocks above the rod, then carries them inward and sets them down on the summit. This takes about
  40 ticks. They take a 20% buffet, and for those 40 ticks no attack can touch them. Being thrown off the peak costs
  health and time, but it never kills from fall damage. In Standard and Dissonant, a player who walks out (not thrown)
  passes the draft. In Hollow it seals: everyone inside is turned back.
- **Leash for the boss.** It hovers within 10 blocks of the rod horizontally, rod + 2 to rod + 18. A low pass may carry
  it to 18 blocks out. If no player is inside radius 36 for 400 ticks, it climbs into the cloud and leaves at full
  health. The lens is spent.
- **Pillars and walls.** A block a player places inside the arena during the fight cracks over 40 ticks (block-break
  particles), then the next gust tears it loose and it drops as an item. You can't build lee. At the arrival and at every
  Conjunction, blocks inside the arena outside the tag `#exile_frontier:summit_natural` (stone, the stone variants,
  snow, ice, dirt, gravel, calcite, tuff and similar) are torn loose too. That covers windbreaks built before the summon.
- **Digging in.** A player whose head has no sky above it inside the arena for 60 ticks is "under cover". Bearing drops
  and Planet swings choose them first. A planet swinging at a covered player bores through up to 3 natural blocks to
  reach them. The blocks drop as items, and the same 25-tick aim line shows through the rock first. A hole gives lee
  against the wind but not against the weights.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** Its wind strips leaves, snow layers and
loose plants in the arena, nothing harder. The summit's crags and boulders (`#exile_frontier:summit_natural`) and the
storm pins give lee and are never touched (placed blocks are torn loose by the rule above, not by this). **At rest**
(waiting with nobody inside radius 36) its rings turn to the true sky, following sun and moon behind the storm. **In
the fight** its gusts blow out candles and campfires within its rings (their lit state, mended after); torches stay,
so the storm-dark summit keeps its light.

## Model

**As built (2026-12-03):** a GeckoLib armillary from the pipeline in the [README](README.md)
(`boss_drafts/gale_orrery_rig.py` and `gale_orrery_choreo.py`, `GaleOrreryGeoModel`, `BossGeoRenderer`), on the one
entity the fight has today, with part hitboxes on its bones (below); the detachable gale ring of the plan is not built.
From the outside in:

- **Gale ring:** eight cracked brass slabs with engraved filigree, verdigris, finials and a Resonance jewel each,
  turning once every 12 s about the upright, pinned on the stem above and the bob's axle below (the outer gimbal).
  Their inner lips glow only through a gust's tell.
- **Gimbal:** a fine gilt hoop with tick marks and beads, pinned to the gale ring at its sides, rocking ±35°: eight
  segments (`gimbal_0` to `gimbal_7`, a bead in each), each one a part of its own. The hoop also turns in its own
  plane (`gimbal_spin`, #2043, Ian, 2026-12-03: "I would like the outer gimbal of segments on the orrery to rotate as
  well"), back through a collar on each pin once every 24 s, so it creeps round the world once a turn of the clock
  while the ring sweeps twice; a tumble about the pins would cut the stem and the bob's axle.
- **Orbits:** each planet rides its own arm at its own height and speed: the green one rising from the lower cap
  (three times round in 12 s), the blue one hanging from the upper (twice, the other way) with a moon on a crank
  above it; each spins on its axis, and a fine wire track runs under each orbit, in quarters (`orbit_a_0` to `_3`,
  `orbit_b_0` to `_3`). At half health the orbit winds back and
  whips, and the planets fly loose 0.45 s into it (`RELEASE_TICKS`), then hunt as `OrreryPlanetEntity` (the same
  models, the blue one with its moon), rising and shuddering for 1.25 s before every swing.
- **Storm glass:** the lens, its storm churning inside; lightning shows in it as a strike lands. Between strikes
  the glass crackles (#2003, Ian, 2026-12-03: "The glass vial in the orrery should have animated electricity"):
  the cloud is drawn in to 80% of the draft's so clear glass shows round it, and six stepped bolts (`bolt_N`)
  cross it to the wall and the collars. The crackle clip (a 4 s loop on its own controller) flicks a bolt on for
  2 or 3 frames, never more than two at once, and turns it at least 60° about the upright before it strikes
  again, so the strikes jump about the glass. Three bolts strike at full health, all six under a quarter, and the
  clip runs up to twice as fast as the Orrery is hurt; the bolts go with the storm when the glass shatters and
  die with the Orrery. The lightning is drawn full bright in the model's own pass (`GaleOrreryRenderer`), since
  the glowmask pass would be hidden behind the glass.
- **Clearances** (Ian, 2026-12-03: "The orrery's rotating rings shouldn't cut through the planets"): the glass reaches
  14.8 px from the centre, the planets (band and moon included) 15 to 30.4, the gimbal 31 to 33 and the gale ring 33
  to 42.5 (finials 45), so no ring, glass or wire passes through a planet in any clip; the summon's dead slabs hang
  slack outward and the dying ones are thrown clear of the arms. The armillary is about 5.6 blocks across.
- **Weathervane:** a long gilt arrow with a stepped head and fletched tail, built as a cross so it reads from any
  side, above a compass cross that does not turn. It swings free on a damped spring (#2043, Ian, 2026-12-03: "the
  compass pointer at the top should also freely move and have an attack"): it sways in the wind between gusts,
  overshoots and wobbles when it turns, is spun round by each gust as it lands, and settles inside a gust's 1 s tell on
  the way that gust will shove you (synced `VANE`). It aims the vane lance (below): it locks on, dips its head down the
  line (synced `VANE_DIP`) and its head lights (`vane_glow`, full bright). It is a part of its own and can be broken
  off, which ends the lance.

Clips: idle (24 s loop), gust_windup (the ring opens and the body rears through the 1 s tell), gust (the slabs clap
shut and it lunges as the shove lands), lightning_call (the storm gathers for 1.5 s and cracks with the bolt),
release, summon (B08's 24 beats at 150 bpm, as the reveal scene cuts them), and the moves of the fight in motion
(below, 2026-12-03): sweep (1.5 s: it coils with the ring spread and at 0.8 s pitches forward and round, the ring
scything low), downdraft (2.4 s: it hunkers, the bob wound up into the cage, and slams at 1.3 s), pass (2.8 s: it
rears and draws back through the 1.5 s tell, runs nose down to 2.2 s, flares out to brake), syzygy (3.4 s: it rises,
the ring opening wider and the storm drawn into the glass, discharges at 2.5 s and sags) and settle (3.5 s: its lull,
sagging low and askew, slabs drooping, vane lolling, gathering itself in the last half second). Death is 5 s, held:
the gears jam in six jolts, each harder, it sags, falls from 2.5 s tipping onto its side and crashes at 3.75 s, its
slabs torn off and thrown about the wreck. The planet and the moon are lit with the storm's light (`lightning`
finish), the orbit arms and the blue planet's band striped and the moon frosted, so they read through the rain at
night. Its own particles (`boss_particles/gale_orrery.json`) add `tell`, the gilt ring every ground tell is drawn in
(warm gold against blue rain and wet ground, lit, seen from afar), and `flash`, the white-blue starburst where a bolt
lands.

**Multipart, on Monster Expansion's parts (#1953, as the Regent's, #890).** The Orrery is a `boss/parts/PartedBoss`:
Monster Expansion's part hitboxes ride the model's bones, posed on the server from the same geo and animation files
the client draws. Its idle runs on the world clock on both sides (`BossParts` on the server, `WorldClockController` on
the client), so the spinning ring's and the orbiting planets' hitboxes stand where they are drawn, and each move's clip
plays on the hitboxes on the same cue as on the clients.

| Hitbox (bone) | Zone | Hitzone | Breaks at (share of max health, whole hits) | Once broken |
| --- | --- | --- | --- | --- |
| `vane` | the weathervane | 0.8 | 3% | it snaps off: no more vane lance, and a gust's tell is the wind streams alone |
| `glass` | the storm glass | 1.5 (a weak spot) | 6% (it cracks, the storm's light leaking through) | it shatters, leaving teeth at its collars and the storm loose (below); the empty cage takes 2.0, and the Orrery calls no lightning of its own |
| `bob` | the plumb bob | 1.0, the low target | 20% | destroyed: the bob falls away, its hitbox with it |
| `segment_0` to `segment_7` | each slab of the gale ring | 0.6 (brass) | 2.5% each | it tears off and its hitbox goes; every gust loses its share, down to 40% with the ring bare |
| `planet_a`, `planet_b` | the arm planets | 0.8 | 5% each | it snaps off; at half health only the planets left fly loose, so a planet broken first shortens the planets' shield or skips it |
| `gimbal_0` to `gimbal_7` | each segment of the gimbal hoop | 0.6 (gilt) | 2% each | it snaps out and leaves a lane of still air (below) |
| `orbit_a_0` to `_3`, `orbit_b_0` to `_3` | each quarter of a planet's wire track | 0.6 (wire) | 1.5% each | it snaps; the planet on that track derails when it runs onto the gap (below) |

**Every ring segment breaks on its own** (Ian, 2026-12-03: "each individual ring segment should be individually
destructible"; `OrreryRings`). The gale ring's slabs did already; now the gimbal's eight segments and the tracks' eight
quarters do too, each with its own verb:

- **A gap in the gimbal is a lane of still air.** Anyone in line with a broken gimbal segment, seen from above, is
  spared the sweeping gust. The lane turns with the gale ring and the hoop (a turn every 24 s, the hoop creeping
  through its pins as the ring sweeps), so you step into it as it comes round.
  The gust's tell shows it: no wind streams through you when you will stand in the lane as the gust lands. Aimed
  gusts (Hollow) still reach you there.
- **A gap in a track derails its planet.** While the planets ride their arms (phase one), a planet that runs onto a
  broken quarter of its own track comes off its arm with a grind of sparks and flies loose there and then, as at the
  release. You fight it while the Orrery still takes full damage, rather than behind the planets' shield at half
  health. Breaking a planet off outright (its own hitbox) still removes it with no add.

At the release both planets' hitboxes leave the arms. A loose planet cracks as it is hurt (under two thirds and a
third of its health) and, knocked out, tumbles and bursts apart in its own metal (Ian, 2026-12-03: "The orrery's
glass middle should be destructible as should the planets"). A blow on its own box whose line (your aim, an arrow's flight)
runs through a hitbox lands on that part, so the glass inside the body box can be hit. Other hits on the box count as
plain. Lightning never hurts it, and the planets' shield (a fifth of the damage) applies to part hits too.

**The loose storm** (Ian, 2026-12-03: "The storm should run loose when the glass is broken"). When the glass shatters
the storm inside escapes as its own entity, `loose_storm` (`LooseStormEntity`, model and clips from
`boss_drafts/loose_storm.py`): the glass's thundercloud grown about 4 blocks across, its puffs roiling (each drifts
round a small ellipse and swells on a beat of its own). Rain falls from its thick middle to the ground in steady
streaks, 40 columns of them, and splashes where it lands; anvil crawlers run along its belly, a bright worm of a bolt
crossing it segment by segment, and short bolts snap out of its flanks (#2043, Ian, 2026-12-03: "the loose storm
needs more rain and lightning fluidity"). Half its crawlers and flicks play at rest; while a strike gathers all of
them do, twice as fast. It drifts over the
fight 7 blocks above one player and then another (it turns to someone else every 8 s), at most 0.12 blocks a tick, about
half a walk. Every 3.5 s (2.25 s once Dissonant) it gathers a strike: the cloud flickers, a thunder rumble, and the
Orrery's spark ring marks the ground under it, on a player standing within 3 blocks of its middle or else straight down;
1.5 s later real lightning lands in the ring. One strike at a time, and its tells go through the Orrery's attack
director with everything else. Nothing hurts it; it blows apart when the Orrery falls or leaves, or the thunderstorm
passes. It is never saved: an Orrery whose glass is broken lets it out again (after a reload). So breaking the glass is
a trade: a 2.0 weak spot early, for lightning from the first phase on in every Resonance mode.

**Planned (before the GeckoLib model; the parts above replace the `PartEntity` bob and the ring's "no hitbox"):**

**Silhouette:** a brass armillary sphere almost 6 blocks across. A spinning outer ring with eight canvas sails turns it
into a sky windmill. A wind vane rides on top and a plumb bob hangs underneath, and both point the way the next gust
will blow.

Three entities, multipart because the bob's hitbox must follow what is drawn and the gale ring leaves the body at the
Conjunction:

1. **Body** (`GaleOrreryEntity`), hitbox 4.0 × 4.0 blocks (64 × 64 px): the lens, cage, inner and middle rings and the
   arms. Texture 256 × 128.
2. **Plumb bob** (a NeoForge `PartEntity` of the body), hitbox 0.5 × 1.5 blocks. It hangs below the body and shares
   its damage ×1.0. Melee hit it while the Orrery hovers or settles, so the low target is real and not an empty corner of a box.
3. **Gale ring** (`OrreryRingEntity`): the outer ring. It never has a hitbox and never deals damage; blows pass
   through it to the body inside. Attached, it circles the body flat. In Ring jet it tips to face along the bearing and
   spins up. At the Conjunction it lifts off and stands on edge upwind of the body, a windmill turning the Great Gale.
   Its pose is synced (`RING_POSE`). Texture 128 × 64.

Planets become their own entities in phase two (`OrreryPlanetEntity`, hitbox 1.0 × 1.0) and use the same boxes as
the arm planets. One builder makes both, so nothing is rescaled.

Part tree for the body. Model pixels, vanilla axes (y down), feet at y = 24. Boxes are given as size (w × h × d) at
corner offset.

| Part | Parent | Pivot | Boxes |
| --- | --- | --- | --- |
| `core` | root | 0, −8, 0 | none (centre of the 64-px hitbox) |
| `lens` | core | 0, 0, 0 | 12×12×12 at (−6,−6,−6): the Storm Lens glass, **glow** |
| `cage` | core | 0, 0, 0 | bands 16×2×16 at (−8,−8,−8) and (−8,6,−8); four struts 2×12×2 at (±7−1, −6, ±7−1) |
| `axle` | core | 0, 0, 0 | 2×64×2 at (−1,−32,−1) |
| `inner_ring` | core | 0, 0, 0, rest xRot 30° | 12 segments 8×2×2 on radius 14 (yaw-placed like the Tolling Ring hoop); enamel stripe **glow** |
| `middle_ring` | core | 0, 0, 0, rest zRot −35° | 12 segments 12×3×3 on radius 22 |
| `arm_a`, `arm_b` | core | 0, 2, 0, yRot 0° / 180° | beam 24×2×2 at (3,−1,−1); socket 4×4×4 at (26,−2,−2) |
| `planet_a` (verdigris) | arm_a | 32, 0, 0 | 16×12×12, 12×16×12, 12×12×16, all centred (reads round), 1 block across |
| `planet_b` (cobalt) | arm_b | 32, 0, 0 | 14×10×10, 10×14×10, 10×10×14 centred; band frame 18×1×2 ×2 and 2×1×14 ×2 at its waist |
| `vane` | core | 0, −32, 0, yRot = synced `VANE_YAW` | shaft 2×10×2 at (−1,−10,−1); beam 1×1×20 at (−0.5,−9,−10); head 3×3×4 at (−1.5,−10.5,−14); tail fin 1×8×8 at (−0.5,−13,6) |
| `cups` | vane | 0, −6, 0 | three arms 8×1×1 at 120°, a cup 3×3×3 on each (spins with gust wind-up) |
| `bob` | core | 0, 32, 0 | chain links 2×4×2 at y 0, 5, 10; bob 6×6×6 at (−3,14,−3), 4×4×4 at (−2,20,−2), tip 2×3×2 at (−1,24,−1) |

Gale ring entity: 16 segments 18×4×4 on radius 44, yaw-placed. Eight sails 1×10×14 on alternate segments, pitched 30°
like windmill sails. Overall 92 px (5.75 blocks) across. Height of the whole Orrery, from the vane tip to the bob tip,
is about 6.5 blocks.

**Palette (Act 4–5 with old-order brass):** storm-tarnished brass rings with verdigris in the grooves, blackened-iron
axle, cage and arms, sun-bleached canvas sails with tar-dark stitching, a cobalt-enamel planet_b and a copper-green
planet_a. **Glow layer** (`GlowLayer`, soft Resonance blue-white only): the lens, always on and pulsing with the
wind-up. The inner ring's enamel stripe, which brightens to full during Conjunction. The gale ring's inner edge, lit
only while it throws a jet, so a lit ring always means a jet is coming.

```
            ▲ vane (points downwind)
            |
     .-''''-+-''''-.        <- gale ring with sails (separate entity)
   /   .-'''''''-.   \
  |   |  ( lens )  |  |  o  <- planet on its arm
   \   '-._____.-'   /
     '-.....|.....-'
            |
            ▼ plumb bob (part entity, melee target)
```

## The fight in motion (as built, 2026-12-03)

Ian, of the trailer: "we generally need more dynamic, fluid, and exciting fights that don't feel flat and monotonous.
The slag regent is the best by far." The Orrery had hung eleven blocks up, turning like a turret. Now, on the Regent's
model in its own idiom (`GaleOrreryEntity` and the `Orrery*` classes beside it):

- **It moves** (`OrreryCourse`). It comes down into the fight: its feet 3.25 blocks over the party's ground, the bob in
  a sword's reach, gliding an epicycle round the party's middle (a 7-block circle, 8.5 from phase two, a 2.5-block
  loop riding on it), turning to face its target. Between a string's links it glides to the next move's mark. Its big
  move lifts it out of reach and brings it back down; after a heavy move it settles low and askew, the glass at head
  height (`settle` clip): the lull, when blows land a quarter harder and the planets don't shield it.
- **Every blow is marked on the ground first**, in its gilt `tell`, and goes through the attack director; nothing hits
  from the sky unmarked. Each point of a mark lies on the ground under it (`GroundTell.surface`, up to 4 blocks up or
  down from the party's ground), so on a peak's broken rock a band or lane follows the rocks (#2167). Lightning is drawn real but does nothing of vanilla's (no fire, no three-block splash): a bolt
  strikes only whoever stands in its marked ring (`OrreryStorm.bolt`), the loose storm's too.
- **Strings that branch on the dodge** (`OrreryCombos`, `BossCombo`), in the gusts' quiet: strings never run through
  a gust's tell, and gusts and lances wait for a string to end. Phase one strings two links, two three, Dissonant four;
  a string read clean leaves it sagging, dazed, 3 s. The opener goes by where its partner stands:

| Move | Range | Tell | Blow | Then (the read) |
| --- | --- | --- | --- | --- |
| Sweep (quick) | near (under 6) | 0.8 s: it turns on them and coils; a 150° band in front of it marked, 1 to 6.5 blocks out, its bars closing | the ring scythes low through the band: 70% of its attack, thrown round and out; hit-stop | still under it: downdraft; near: sweep back; backed off: a pass or a transit |
| Downdraft (heavy) | under (2.5) | 1.3 s: it hunkers, a 4.5-block ring marked under it | it slams down two blocks: 90%, everyone blown out of the ring; a big shake | ends the string; it settles 3.5 s (the lull) |
| Low pass | 6 and out | 1.5 s: a lane marked from under it through them and 5 past (up to 24), 1.75 either side; it rears and draws back up it | it runs the lane nose down, ring and bob through head height: 80%, thrown out of the lane; it brakes and hangs low 1 s | came in at the lane's end: sweep; ran: storm walk, transit or another pass |
| Storm walk (phase 2) | 7 and out, glass whole | 1.5 s: three rings marked in a line out to them, the glass gathering | the bolts walk down the line 0.3 s apart, the last where they stood: 90% each | near: sweep; far: pass or transit |
| Transit (phase 2) | far | 1.25 s: the free planet nearest them stops, rises and shudders (`aim`), a lane marked from under it through them | the planet is thrown down the lane low and fast: its full attack, thrown along it; it swings back to orbit | near: sweep; far: pass or storm walk |
| Perihelion (phase 2) | sometimes | 1.5 s: a band marked all the way round it through where they stand; the ring opens | it holds still while the orbit widens into the band and the planets sweep a lap of it at waist height (70%), the band drawn | ducked inside: downdraft; stepped out: pass |

- **Phase two (half health): the release** (its own beat: the orbit whips the planets loose, a shake, it reels). The
  planets are actors (`OrreryPlanets`, `OrreryPlanetEntity`): they circle it harmlessly and act only when sent, the
  transit and the perihelion above. While any circles it, it takes a fifth of the damage, except in its lulls.
- **Syzygy, its great strike** (`OrrerySyzygy`, phase two on, every 21 s, 16 s Dissonant; the first 12 s after the
  release). It rises 4.5 blocks out of reach, the ring opening and the glass gathering, and its planets leave orbit
  and line up in front of it on one bearing: the alignment is the tell, with a 4-block-wide lane marked 22 blocks down
  that bearing. At 2.5 s the storm runs down the line: bolts all along it, 140% to everyone in it, thrown out
  sideways, a big shake. Then it comes down spent and sags for about 4 s: the window to punish it.
- **Dissonant (a quarter health):** the storm breaks open on it (a harmless bolt strikes the Orrery itself, a shake),
  and from then a ring is marked under one player every 2.25 s and lightning comes down on it 1.5 s later, while the
  Orrery goes on with its moves.
- **Pressure at every range:** under it the downdraft; near it the sweep; off a few blocks the pass; far back the
  storm walk, the transit, the lance and the loose storm; everyone the gusts and the syzygy.
- **Weight:** heavy blows shake the ground (`BossImpact.shake`) and freeze it a few ticks on a hit (`hitStop`).
- **Its death** (`OrreryDeath`, 5 s): its gears jam and grind in six jolts, each harder; its planets fall out of orbit
  one by one and thud into the ground, lie a moment and burst; it drops from 2.5 s and crashes at 3.75 s in a spill of
  cogs and filings; then a last roll of thunder, the clouds blown up and away, and the storm breaks: under Weather2 the
  storms over the wreck clear (`Sky.clearStorms`) and weather elsewhere is left alone. On vanilla weather, one storm
  for the whole world, the rain goes on: its death never clears the world's weather (`Sky.local`, #2167).

**Plan against build (#2167, settled 2026-12-10, #3098).** The sections below (Animations, Attacks, the memorable
moment, Difficulty, Build plan) are the plan this rework started from. What is built is the list above, and it stands
on its own. The plan's moves that were never built are **cut**, marked *(cut, #3098)* where they appear: the **ring
jet**, the **Conjunction** and its Great Gale (the Syzygy is its great strike instead), the **bearing drop**, the gusts'
**wall slam** and **rim draft**, the **storm pins** (lee comes from crags, planets and the body), and Dissonant's
**Retrograde gust**. The gale ring is not a part of the model, and the gusts shove and brace (`Lee`, #1130) without
slamming anyone into walls. A later rework that wants one back takes it up as a new issue.

## Animations

Entity event ids are per entity class (70 up, as on `claude/frontier-art-14`). Ring spin, vane yaw, bob swing and
ring pose are synced data that the model reads every frame, so every client sees the same angle at the same tick.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | synced `RING_SPIN` | loop | inner and middle rings turn opposite ways; the lens bobs 1 px; the gale ring turns its sails |
| gust_windup | event 70 | 30 | the vane snaps to the gust bearing in 6 ticks; the cups spin up; the bob swings 25° downwind |
| downdraft | event 71 | 25 + 10 | the bob winds up into the cage; inner rings stop, then spin backwards; slam at 25 |
| bearing_shed *(cut, #3098)* | event 72 | 30 | the gale ring tips 15° toward each marked player in turn; its sails feather |
| ring_jet *(cut, #3098)* | event 73, then synced `RING_POSE` | 30 + 20 | the vane snaps to the bearing; the gale ring tips to face down it, its sails spin to a blur and its inner edge lights; it blows for 20 |
| low_pass | event 74 | 30 + pass | the body climbs 4 blocks, the lens flares, the arms fold back, then it dives |
| arms_open | event 75 | 100 | phase change: all rings lock, the arms swing level, the planets let go with a recoil |
| conjunction *(cut, #3098)* | event 76 | 60 + 40 + 40 | the rings stop dead and line up flat; the stripe glows full; it sinks to the ground; the gale ring lifts off and stands on edge upwind, its sails at full speed through the Gale |
| retrograde | event 77 | 30 | the vane spins a full turn in 20 ticks, then points (Dissonant) |
| lightning_call | event 78 | 10 | the lens flashes white-blue and the cups stop (Dissonant) |
| crackle | its own controller | loop (80, faster as hurt) | bolts flick on and off in the storm glass and jump between places |
| planet aim / knockout / relaunch | planet events 70 / 71 / 72 | 25 / 20 / 40 | the planet holds and brightens / wobbles and drops / shakes in its crater, then lifts |
| death | vanilla 3 | 80 | the rings slow and stop one by one; the vane spins loose; the gimbal (the inner ring) comes free and falls |

## Attacks

Damage is a share of an on-band level-42 player's health: a fixed table value, not a share of the actual player's
health, so armour still matters. No single hit is more than 35%. Gusts themselves do no damage. They hurt through what
they throw you into: a **wall slam** *(cut, #3098)* (15%, if you are moving faster than 0.8 blocks a tick when you hit a block within
15 ticks of a shove) and the **rim draft** *(cut, #3098)* (20%).

**Shove rules (one `WindField`):** unbraced, a gust pushes you 8–10 blocks. Braced (crouching on the ground) ×0.3,
about 2.5 blocks. In lee ×0.1. Braced in lee, nothing. **Lee** means a ray cast upwind 3 blocks from your chest (feet
+ 0.9) hits a solid block, a storm pin, an embedded planet or the Orrery's body. During the Great Gale the ray runs 10
blocks. Bodies count too: anything at least half a block wide (not items, orbs or projectiles) the ray passes through.

**Grace (no stun-lock):** after any damaging hit, a player has 20 ticks in which no attack damages them and gusts move
them at half strength. After the rim catch they have 40 ticks. An Adrenaline dodge (Dissonant, Hollow) also gives 20
ticks of wind immunity.

**Spacing:** only one of Downdraft, Bearing drop, Ring jet, Low pass, Planet swing and Conjunction is in its tell at a
time per source (each planet is its own source). Crosswind, Ring jet and Vane lance all point the vane, so their tells
never overlap: the lance only locks on in the quiet after a gust lands, with room for its whole tell before the next
gust's, and a gust's tell waits while a lance is aiming (as built, #2043). A gust's landing is scheduled at least 15 ticks from any other
landing. The tell itself never stretches or shrinks: the same tell always means the same attack on the same count.

### Phase 1 (100% to 50%, about 110 s)

The Orrery hovers 6 blocks out from the rod and does one lap every 600 ticks. The body's bottom is 4 blocks above the
ground, so the bob hangs 2.5 blocks up, in reach of a sword.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Crosswind (every 80 ticks) | 30 ticks: the vane and bob point downwind, `gust_windup` whistles up in pitch, wind ribbons stream through each player along the bearing | a shove along the bearing | crouch on the ground, or step into lee; best both | 0 (wall slam 15%, rim 20%) |
| Downdraft (when someone has stood within 4 blocks under it for 20 ticks; at most every 240 ticks) | 25 ticks: a 4-block ring of cloud on the ground spirals inward, the bob winds up, a falling whoosh | everyone in the ring is slammed down and pushed 3 blocks out | step out of the ring | 20% |
| Bearing drop *(cut, #3098)* (every 300 ticks) | 30 ticks: a 2-block ring of sparks under each player (up to 6), ticking clicks; the brass bearings are seen falling for the last 15 | a bearing lands on each ring | leave your ring; don't stack rings | 20% each, 2-block radius |
| Vane lance (every 200 ticks, in the quiet after a gust lands; as built, #2043) | 25 ticks: the vane stops swinging and locks on one player, dipping its head at them; its arrowhead lights, a breeze inhales and whistles twice, rising; a dotted line of wind runs from the head to them with a mote running down it, and a ring where they stand | a narrow bolt of wind (1 block wide) shoots down the line, up to 40 blocks or the first block: whoever it passes through is hit and thrown along it | sidestep out of the ring; the line is fixed when the vane locks on. Break the vane off and there is no more lance | ¾ of its attack (6 as built), and a shove |
| Ring jet *(cut, #3098)* (from 75%, every 400 ticks) | 30 ticks: the vane snaps to a bearing, the gale ring tips to face down it with a grinding, its sails blur and its inner edge glows, a rising roar; a 4-block-wide lane of wind ribbons streams from the Orrery to the rim along the bearing | a 20-tick jet down the lane that ignores bracing: anyone in it and not in lee is thrown 14 blocks downwind | step sideways out of the lane, or get behind a crag, pin, planet or the boss inside it; crouching does not help | 0 (wall slam 15%, rim 20%) |

**Melee and range both pay.** Downdraft punishes standing under it. Bearing drops spread everyone out. Crosswinds
throw players near the rim off it, and ranged players stand near the rim.

**Transition (at 50%): the arms open, 100 ticks, boss can't be hurt.** It climbs to rod + 14 and every ring locks.
`arms_open` swings the arms level. A visual-only bolt hits each planet, and with a clang the planets drop away into a
low orbit around the rod (radius 9, 1.5 to 3 blocks off the ground, one lap every 200 ticks). The arms are left
empty. The gale ring spins back up with a roar, and the first phase-two Crosswind tell starts as the bar unlocks.

### Phase 2 (50% to 0, or to 25% in Dissonant, about 125 s)

While planets orbit, it takes less damage: 25% with both up, 50% with one, 100% with none. A planet has 6% of the
Orrery's health. Knocked to 0, it is not killed. It wobbles for 20 ticks, drops and sits in a crater with its top 1.25
blocks above the ground. There it is solid lee for 400 ticks. Then it shakes for 40 ticks and lifts back into orbit,
with full health.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Crosswind (every 70 ticks, stronger: 10–12 blocks unbraced) | as phase 1 | as phase 1; orbiting planets now give moving lee | brace, or keep a planet upwind of you | 0 (+15% / 20%) |
| Planet swing (each planet, every 160 ticks, never within 30 ticks of the other) | 25 ticks: the planet stops in its orbit, brightens, whistles; a cloud line marks a straight path through its target's position at that moment. Planet A aims at the player farthest from the boss; B at a random one | it flies the line at 0.8 blocks a tick, 6 blocks past the mark, then returns. The line is locked and the planet does not home | sidestep the 1.5-block line | 25% and a shove along the line |
| Low pass (every 400 ticks) | 30 ticks: it climbs 4 blocks, the lens flares, a low horn; its shadow streaks a 4-block lane through the rod | it dives across the summit 2 blocks up, through the centre | leave the lane | 30% and thrown out of the lane |
| Settle (after every Low pass) | it stops at the far rim with its bob 0.5 blocks up and its rings slowed | 60 ticks with no Downdraft: the melee window | run in and hit the bob and body | none |
| Vane lance | as phase 1, every 150 ticks | as phase 1 | as phase 1 | as phase 1 |
| Ring jet *(cut, #3098)* | as phase 1, every 360 ticks | as phase 1; an orbiting planet crossing the lane is moving lee | as phase 1 | 0 (+15% / 20%) |
| **The Conjunction** *(cut, #3098; the Syzygy is built in its place)* (first at 600 ticks into phase 2, then every 900) | 60 ticks: the rings stop dead and line up, the stripe glows full, the planets swing into line with it on one bearing (embedded planets stay put), a rising organ drone, and it sinks to the summit's centre and sits on the ground | the **Great Gale**: 40 ticks of steady wind along the line that ignores bracing. Then it sits there for 40 more ticks, taking 150% damage | get into its lee (a 4-block-wide shadow behind it, 10 deep) or behind an embedded planet or a pin; then hit its back | 10% per 10 ticks outside lee (up to 40%), plus the rim buffet 20% |

No other attack lands during a Conjunction, and planets don't swing.

## The memorable moment

**"When the planets line up, hide behind it."** The first Conjunction comes 30 seconds into phase two. The storm's
noise is ducked under one rising drone. The rings that have spun all fight stop dead, the stripe goes bright
blue-white, and the boss comes down to the ground. Everyone's reflex is to crouch, because crouching has worked against every gust that filled the
summit for two minutes, and the Great Gale ignores crouching. The Ring jet taught the answer in a single lane; now the
whole summit is the lane. Groups who figure it out run toward the boss and pack into the shadow
behind its body. Four players stand shoulder to shoulder while the gale tears every loose block, pin and snow layer
off the summit around them. Then it's on the ground in front of them, taking half again the damage, for 2 seconds.

Built from: the Orrery's `STATE` (CONJUNCTION) synced, `VANE_YAW` locked to the line, `WindField` with
`ignoresBrace=true` and lee ray length 10, and the `BossArena` tear-loose pass. Storm pins are torn out at the end of
each Gale. After it, two new pins are driven in at new bearings (visual-only bolts), so the arena is a different shape
every time.

Mastery shows here. A skilled group knocks both planets down in the 30 seconds before each Conjunction. The embedded
planets are then extra lee during the Gale, and the boss takes full damage, ×1.5, in its window.

## Difficulty and fairness

- **First attempt (on-band four):** usually lost at the first Conjunction. Most of the group crouches, eats 40% from
  the Gale plus the 20% buffet, and the next Planet swing and Crosswind finish two of them. Before that, groups lose
  health to wall slams and to bearings dropped on stacked players.
- **Where groups die:** stacked Bearing rings; crouching in a Ring jet lane and riding it into the rim; chasing a planet
  to the rim during a Crosswind; the Conjunction.
- **Mastery:** reads the vane, not the ribbons. Braces in lee by habit. Knocks planets down on the Conjunction clock.
  Melee save their big hits for the Settle and Conjunction windows. A skilled group takes about half the damage and
  wins in about 3 minutes instead of 4 to 5.
- **Why each death is the player's mistake:** every damaging attack has at least 25 ticks of tell, seen and heard. The
  vane, bob and lens are big, glowing and synced. The worst single hit is 35% (Dissonant lightning). Falls can't kill.
  Grace windows stop juggling. Lanes and rings are fixed when marked and never track.
- **Hardest combination (phase 2):** a Ring jet lane is marked, a planet's aim line crosses it, and the next Crosswind's
  tell starts as the jet ends. **Way out:** step sideways out of the lane on the side the aim line doesn't cross (2
  blocks clears it), then crouch for the Crosswind. Spacing keeps all three landings at least 15 ticks apart, and the
  Crosswind tell can't start until the jet's has finished, so the vane never shows two bearings at once.
- **Hardest (Dissonant phase 3):** a Retrograde gust while a lightning mark sits by a storm pin. **Way out:** brace in
  the open, away from pins. Bracing holds against both halves of the Retrograde.

## Adds

The two planets are the only adds (three with six or more players: a blackened-iron planet_c with the cobalt
planet's boxes). They are never killed, only knocked out, so their number is capped by construction. Besides them
there is only the loose storm once the glass breaks (above), one cloud that nothing can hurt. No other minions: the
wind is the crowd.

## Resonance modes

- **Dissonant, phase 3 (25% to 0):** everything from phase two, plus:
  - **Called lightning.** Every 45 ticks it marks one player's spot: a 1.5-block spark ring and a bright chime, 40
    ticks. A real bolt then lands there for 35%. If a storm pin stands within 3 blocks of the mark, the bolt strikes
    the pin instead and splashes 15% within 2 blocks of it, so lee posts become a risk. The mark never moves.
  - **Retrograde gust** *(cut, #3098)*. A tell of its own: the vane spins a full turn and the whistle sounds twice, 30 ticks. Then
    two gusts come 20 ticks apart, the second the opposite way. Lee only covers one side; bracing covers both.
  - **No Settle.** Low pass becomes a double pass in an X, with both lanes shown at once in the 30-tick tell.
  - Crosswind every 60 ticks; Conjunction every 600.
  - **Drop:** the Dissonant-only Tinkers modifier **Gale Step** (`exile_tinkers:gale_step`; the design name Updraft is taken by the Leeward Bow's verb) (boots or wings). Crouch-jump launches you 5 blocks
    straight up, once per 200 ticks, with no fall damage from that launch.
- **Hollow:** the rim draft seals, and the Orrery learns **"brace too long and it aims at you"**. A player who stays
  still on the ground for 60 ticks gets an aimed gust: a 25-tick wind line from the Orrery to them, with its own low
  flap. The aimed gust ignores bracing but not lee. Built today with a 15-tick tell; lee shelters from it since #1130, and the
  tell still changes to 25.

## Drops

- **Core:** the Orrery Gimbal (the inner ring, which kept the lens level in any wind). Every player in the arena gets
  one on their first kill; on repeat kills, 20% each. It opens Exile Tinkers' first wings.
- **Tinkers material: Galebrass** (binding and armour plating), 4–6 ingots each. Trait **Ballast**: the knockback you
  take is halved, and while you crouch, wind can't move you at all (gusts, Weather2 storms). Its one role is "stay
  put", which is the lesson of the fight, kept.
- **Trophy part:** the Orrery Vane, a Tinkers axe head shaped like the vane's arrow, with Galebrass stats.
- **Gems:** one Apotheosis gem each, epic rarity (level 42).
- **Beads:** 3-5 sapphire beads each, a fixed count named in the table (Ian, 2026-12-13). Built, not compiled (#3487): `entities/gale_orrery.json` rolls it once per fighter, first kill and repeat alike.
- First kill also sets `boss/gale_orrery` (built) and `Resonance.bossFell`.

## Sound

All `exile_frontier:entity.gale_orrery.*` unless noted. Subtitles for every tell.

| Event | Like |
| --- | --- |
| `ambient_turn` | a slow loop of big brass bearings grinding, with canvas flapping |
| `gust_windup` | a 30-tick whistle rising a fifth in pitch, panned from upwind |
| `gust` | a deep whump and a rush of air |
| `downdraft_windup` / `downdraft` | a falling whoosh / a low thud with snow hiss |
| `bearing_tick` / `bearing_land` | dry clock-escapement clicks / a heavy metal clunk |
| `ring_spinup` / `ring_jet` | grinding brass as it tips, then a roar rising as the sails blur / a narrow howling blast, like air forced through a gap |
| `low_pass_horn` | a single low horn, like a ship's |
| `arms_open` | ratchets, then two clangs as the planets let go |
| `conjunction_drone` | a rising organ-pipe drone that ducks the rain for its 60 ticks |
| `great_gale` | a 40-tick roar, flapping sails at full speed |
| `retrograde_windup` | the gust whistle twice, the second falling |
| `strike_mark` | a bright chime (replaces the built beacon sound) |
| `planet.swing_windup` / `planet.embed` / `planet.relaunch` | a thin whistle / a crunch of rock / a rising hum |
| `rim_draft` | a soft rushing lift |
| `hurt` / `death` | a brass clang / gears winding down over 4 s, ending in one bell-like ring |
| `gear_jam` / `crash` | its death's jolts, the gears jamming / its fall hitting the floor (`OrreryDeath`; stand-ins grindstone, anvil landing, #2163) |
| `syzygy_discharge` | the storm running down the line (`OrrerySyzygy`; stand-in thunder) |
| `planet_thud` | a planet dropping to the floor (`OrreryPlanetEntity`; stand-in anvil landing) |

## Build plan

*The plan this rework started from (#2167): what was built is in "The fight in motion" above.*

**Shared boss primitives** (new, in `boss/common/`, so the Gearward's gusts, the Escapement and later bosses reuse
them):

- `WindField`: shove along a bearing with brace and lee factors, wall-slam detection, `ignoresBrace`, lee ray length and
  an optional lane (origin, width) so a jet shoves only inside it.
  It is a pure function plus a per-player slam tracker, independent of the Orrery.
- `BossArena`: centre, radius, height span, boss leash, player-block tracking (`BlockEvent.EntityPlaceEvent` inside the
  cylinder → crack and tear loose), a natural-tag tear-loose pass, cover detection, the rim catch and the Hollow seal.
  The Slag Regent's and Keeper's `LEASH` fields move onto it.
- `AttackClock`: per-source tells, a minimum spacing between landings, and per-player grace windows. It asserts the
  35% cap on any hit.
- `GroundMarks`: telegraph ring, lane and aim-line particles, sent on a fixed cadence.
- `BossLightning`: visual-only bolts and marked strikes with a damage share (the built `Strike` moves here).
- `RingParts.segments(radius, count, w, h)`: the Tolling Ring's yaw-placed hoop builder, extracted and shared.

**Orrery classes:**

- `boss/GaleOrreryEntity.java` (rework, under 400 lines): phase, `STATE`, `VANE_YAW`, `RING_SPIN` synced, orbit around
  the arena centre instead of the target, storm held, abandonment exit, damage reduction by planets in orbit, the bob
  `PartEntity`, entity events.
- `boss/orrery/OrreryAttacks.java`: the phase tables above, run through `AttackClock`.
- `boss/orrery/OrreryRingEntity.java`: attached, jet and Conjunction (lifted, on edge) poses, with `RING_POSE` synced;
  no hitbox.
- `boss/OrreryPlanetEntity.java` (rework): orbit the rod, a locked swing line, knock-out → embed → relaunch instead of
  death, solid while embedded (`canBeCollidedWith`), boring through 3 blocks at covered players.
- `boss/orrery/StormPinBlock.java`: unbreakable during the fight, cleared at the end or the abandonment exit; it has no
  item.
- `StormLensItem`: the summit check.
- **Client:** `GaleOrreryModel`, `GaleOrreryAnimations`, `OrreryRingModel`, `OrreryPlanetModel` (planet builders shared
  with the arms), renderers with `GlowLayer`. These replace `OrreryRenderer`. Textures `gale_orrery.png` 256×128 with
  `_glow`, `orrery_ring.png` 128×64 with `_glow`, `orrery_planet_{verdigris,cobalt,iron}.png` 64×64. Posed offline with
  `tools/model-preview` from the art branch.
- **Data:** the `#exile_frontier:summit_natural` tag, the loot table `entities/gale_orrery`, the Galebrass Tinkers
  material and its Materials-table row, the Updraft modifier, `sounds.json`, and updated lang lines. Today's bestiary
  text says "Leaves when the storm ends" and "Knock them out first" (as kills), and both stop being true. A bestiary
  sketch `textures/bestiary/gale_orrery.png`, and its row in `docs/progression/ledger/bosses.csv`.
- **Reused:** `Sky.summonThunder`, `Cue`, `Resonance`, `FoundryData` flags, `GlowLayer`, `Keys`, Exile Core
  Adrenaline. Exile Body routes a wall slam to the limb that hit and the rim buffet to the legs.

**GameTests** (`GaleOrreryGameTest`; they run under the game slot):

0. Written for #1130 (not yet run): `BossLeverGameTest.orreryGustBlockedByAWallOrABody`, a placed wall upwind cuts
   the shove to ×0.1, so does an iron golem standing upwind, and nothing downwind does.

1. An unbraced player is shoved at least 6 blocks; braced at most 3; in lee at most 1; braced in lee 0. In a Ring jet
   lane a braced player is thrown; one behind a pin in the lane is not; one beside the lane is not moved.
2. A player pushed past the rim ends up back on the summit with fall distance 0 and 20% damage, alive at 25% health.
3. A player placed in the Orrery's lee takes 0 from the Great Gale; one outside takes at most 60%.
4. No player takes two attack hits within 20 ticks.
5. Planet knock-out → embed (400 ticks) → relaunch, and the damage taken is 25%, 50% or 100%.
6. A block placed in the arena is gone after the next gust, dropped as an item.
7. The boss stays within its leash; with no player inside radius 36 for 400 ticks, it leaves.
8. The phase changes at 50%; phase 3 starts at 25% only in Dissonant.
9. Every attack's tell is at least 25 ticks, and no hit is above 35%.

**Changes from the built code:** the orbit centre moves from the target to the rod, and hover drops from 11 to 4 blocks
up so melee can reach the bob. The flight when the storm ends goes, replaced by the abandonment exit. The gust tell
goes from 20 to 30 ticks, and the shove gains lee, wall slam and rim catch. Planets stop dying: a 0.2 flat damage
multiplier becomes 0.25, 0.5 or 1, and their swing becomes a locked line instead of homing on the target's eyes. The
Hollow aimed-gust tell goes from 15 to 25 ticks, and lee works against it. Dissonant lightning gets a 40-tick tell and
share damage, and is drawn to pins. The arrival scene, storm pins, Downdraft, Bearing drop, Ring jet, Low pass with
Settle, Conjunction and Retrograde are new.

**Scaling:** health ×(1 + 0.75 × (players − 1)), and planets take the same scaling. **Solo:** one planet (the
Conjunction lines it up alone), Bearing drop marks 2, all else the same. **Eight:** three planets, with damage taken
25%, 50% or 100% by how many are in orbit (all, some, none), Bearing marks capped at 6, and Planet swings spaced 20
ticks instead of 30.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Falls: the rim catch in every mode.
- Material: none new; the Gimbal is the reward and Sailcloth the drop (rule 11: no material without its own verb, and lean).
- Phases: three (#181).

The questions as the planning pass left them:

1. **Falls.** Rim draft catches everyone (planned: thrown off costs 20% and 2 s, never a fall death), or the catch
   only in Standard, with real, lethal falls in Dissonant and Hollow (scarier, but a death from a fall a mountain high
   is harder to read as "my mistake")?
2. **Phase count.** #181 says "both need three phases, with a third in Dissonant". The brief's table gives Act 5 two.
   This plan keeps two plus Dissonant's third. Is that right, or should Standard get the Conjunction as its own third
   phase at 25%?
3. **The material.** Galebrass with Ballast ("stay put", binding and armour), or no new Tinkers material here, leaving
   the Gimbal as the reward, because it opens wings (and a wing membrane material, "Sailcloth", could be the drop
   instead)?
