# The Ooze Regent

**Rung / act / level band:** proposed side rung 1b, Act 1 into 2 (after the Tolling Ring, before the Splinter
Matriarch), level band 5-12; the boss is level 10. **Fight:** 2.5 minutes (2-3), 2 phases (Dissonant adds a third).
**Status:** slice 1 built, not yet compiled or seen in a game (2026-12-07, `boss/ooze/`): go inside, the fixed
cycles of both phases, the Drink, reset, loot and a GameTest; the spawn egg raises it anywhere. Slice 2 written, not
compiled (2026-12-07, #2579): the Sounding Weight raises it from a slime island's pool (`SoundingWeightItem`, the
arena sized from the island, then held to 12-16 blocks; the earth skin on an earth island), Spit
and Spray throw its own `gel_glob` (`OozeSpit`, `GelGlobProjectile`), gel corks pop, hop and seat on open faces
(`OozeCorks`, `GelCorkEntity`), and the film (`regent_gel`, `GelFilm`) lies under the 40% cap; GameTests for corks,
the film cap and a Spray volley. Slice 3 written, not compiled (2026-12-07, #2650): the leash is per boss
(`BossArena.setLeash`, saved as `ArenaLeash`; old saves keep the default), so a weighed arena reaches 20 with its leash
at R + 4 and the Hollow curtain at R + 1 (`ArenaSeal.setRadius`); Dissonant's third phase at 25% (the wake, 40 ticks
untouchable; the 280-tick cycle; the Pulse, `OozePulse`; film lies 600 ticks); the Drink drains the pool a layer every
20 ticks into a film-floored pit and leaves a 5 x 5 x 3 crater (`OozeTerrain`, FightBlocks boxes saved with the boss);
placed blocks crack at 40 ticks and melt at 100, their items owed back at the fight's end; the Seep fills a dug hole
with `regent_gel_fill` (climbable, honey-thick, no damage); the Hollow face pick; reset after 100 ticks with every
player out of the ground (`OozeGround`); GameTests in `OozeGroundGameTest`. The curtain is drawn in the Regent's own
particles over the shared seal, not built of blocks. Slice 4 written, not compiled (2026-12-08, #2655): who is in the
fight and whom it targets are measured from the pool's centre out to the leash (`present()`, `inPlay`), so the far rim
counts, and the Hollow curtain seals round the pool (`ArenaSeal.anchorAt`); a Spit glob's blow goes to the legs, split
between them (`ExileBody.hurt`), or is a plain hit without Exile Core's body; the weight is made at the engineering
bench (its station file names the recipe); the loot adds a chipped Apotheosis gem and 30-40 copper (by kill since #2730, below); a fallen Regent's
quiet corks go in a jar (`tools/guides/critters.json`); GameTest `theFarRimIsInTheFight`. Its sounds are its own (§ Sound, #3024). Left: the
film's and the Seep gel's own textures, and the art for its two Tinkers drops (#2732 left them on vanilla stand-ins). Modelled and
animated on GeckoLib (2026-12-03).
**Signature verb:** go inside. Its heart can only be struck from within its gel, so the group chooses who dives in
through the opening, and gets them out again before it clenches.

## Who it is

The order cured its slime bindings in sounding pools on the slime islands, feeding Resonance into each pool a measure
at a time so the gel set evenly. One pool was overfed and never tapped off. It drank for a hundred years, the
Resonance clotted in it into a heart, and it learned to want. Slime crystals grew up through its top like a crown. It
swallows whatever falls in. The Ledger's note on the pool reads: "Found the fault. Lost two apprentices and a good
anvil finding it. Do not reach in for the anvil."

## Summon and arena

- **The Sounding Weight.** A cast copper plumb bob on a rope: 3 copper ingots cast in the smeltery's first ingot cast
  (Act 1, after the Tuned Core), 1 rope, 1 seared brick, 1 iron nugget, at the engineering bench. You use it on a
  slime pool on a Tinkers earth or sky slime island. The rope pays out for 60 ticks (creaking line), goes taut, tugs
  twice, the pool heaves for 40 ticks, and the Regent rises out of it over 60 ticks. It is invulnerable and does
  nothing until it has risen. The boss bar ("The Ooze Regent", blue, `NOTCHED_10`) shows for everyone within 32
  blocks.
- **Where it works.** The pool needs an island top with at least a 12-block radius of standing room around it. On a
  smaller island, or anywhere else, the weight comes back up dry (`Cue.no`) and is not used up. One Regent per island
  at a time.
- **Shape.** A disc of radius R round the pool's centre, where R is the island top's radius minus 2, clamped to 12-20
  blocks. It is built of what the island already has: congealed slime, slime grass, skyroot or greenheart trees and
  the pool itself (about 7 x 7 and 3 deep in Tinkers' generation). The earth island variant sits in the sea, so a
  fall off its rim lands in water. The sky island variant floats, so a fall off its rim is a real fall (see the rim
  rule).
- **The rim rule.** No Regent attack pushes anyone outward by more than 1 block. Settle never lands within 4 blocks
  of the rim, and Undertow pulls inward. Walking off the edge is the only way off the island.
- **Leash.** The Regent never goes more than R + 4 blocks from the pool's centre. Dragged further, it drops its
  target, hops home, and heals 1% of its health per second. A player more than R + 4 out, more than 6 blocks below
  the island top or more than 12 above it is out of the arena. Once every player has been out for 100 ticks, it
  sinks into the pool and the fight resets. After 600 empty ticks it is gone, and the weight lies at the pool's
  edge, so a wipe never costs you the summon.
- **Pillaring.** Blocks a player places in the arena during the fight soften. At 40 ticks they show a dripping
  crack overlay, and at 100 ticks they melt. Their items go back to whoever placed them when the fight ends.
- **Digging in.** A player whose feet stay 2 or more blocks below the island top inside the arena for 60 ticks gets
  a Seep. Gel drips from the ceiling of the hole for 40 ticks (a dripping sound), then the hole fills with
  swimmable gel (`regent_gel`, as thick as honey; no suffocation, no damage). They swim up and out.
- **Hollow** seals the arena (#183): a 4-block gel curtain rises at radius R + 1 and holds until the fight ends. On a
  sky island it also stops rim falls.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** It dissolves leaves, plants, wool and
carpet it slides over, nothing harder; the island's congealed slime, slime grass, pool and tree trunks are never
touched, and a wipe mends it all. **At rest** it drinks: settled in its pool, it sips, and the pool's gel rises and
falls with its breath. **In the fight** it leaves a gel trail where it slid, plainly wet and dripping, that slows
anyone on it (no damage) and dries after 100 ticks, so a rescuer is never slowed long getting a diver out.

## Model

**Built (2026-12-03) on the GeckoLib pipeline** ([README](README.md#building-a-bosss-look-geckolib-2026-12-03)): the rig
is `tools/textures/boss_drafts/ooze_regent_rig.py`, its clips `ooze_regent_clips.py` and its effects
`ooze_regent_fx.py`; `python3 tools/textures/boss_drafts/ooze_regent_rig.py && python3 tools/textures/bosses.py
--only ooze_regent` writes `ooze_regent` and `gel_cork` (geo, animations, skins, glowmasks, the crack map) into Exile
Frontier's assets. Play it in the geo viewer at `/tools/textures/geo_viewer/?model=ooze_regent`.

**No clockwork (Ian, 2026-12-03): everything it is, is slime.** **Silhouette:** one drop of see-through sky-blue
gel, tucked in at its foot, straight-walled, then rounding to a cap that slumps askew, with lumps sagging off it
(two bulges over the base, one at the back of the middle) and strands dripping from the bulges' undersides. Its heart,
the **nucleus**, hangs at chest height with what it swallowed floating round it (a pick, the anvil, an apprentice's
femur and skull), and slime crystals stand up through the cap like a crown. **Size:** 64 x 61 px of gel (4 blocks),
80 with the puddle it sits in; 49 px of gel, 58.5 to the crown's tips (3.65 blocks).

**Built of layers.** Each tier is a stack of layers, each layer a squircle of three crossed boxes (two when it is
small), whose width follows the drop's profile (`girth`). The skin's `gel` + `layered` finish (`skin.py`) gives each
face one calm shade, its side's light, with no frame or band (either would draw every layer as a box): the ledges
catch the light, a wide ledge takes a vanilla slime's glint, and a few bubbles float in it (alpha 120; the rinds'
`dense` 155). `geo_paint` clears every gel face that lies inside the body, so the stack draws as one shell: within a
bone, any face another of its cubes covers, and of two flush faces the earlier one only; across the tiers, which
share the look's `shell` ("body"), any face another tier covers, its cover shrunk 3 px across the face so the seam
holds while the tiers wobble on each other. The rinds lie `on` the body: it hides their inner faces, and they hide
none of its. The pseudopod is a shell of its own ("pod").

**One model, drawn translucent.** `BossGeoRenderer` draws every boss with `entityTranslucent` (no back-face culling,
sorted back to front), so the gel shows the opaque nucleus and flotsam inside, and a player inside sees the walls from
within. Squash and stretch are scales: the whole `gel` about its foot (keeping its volume), each tier in y about its
own foot, so the gel stretches and never comes apart.

| Bone | Parent | What it is |
| --- | --- | --- |
| `aim` | root | turned by the GeoModel toward the target for Surge, Sky Slam and Subsume, so the body's own yaw stays on quarter turns |
| `gel` | aim | the body's squash, stretch and slosh (scale about its foot, and position) |
| `wob` > `mid_wob`, `top_wob` | gel | the jiggle: only the ambient loop keys them, a wobble that runs up the tiers under every other clip |
| `base` > `skirt` | wob | the drop's lower slice (six layers to 26 px, 62 x 60, and two sagging bulges); the puddle under it (a 70 x 68 squircle, 1.5 deep, with four runs) |
| `rind_front/back/left/right` | base | the firm skin on the flat of each side: a strip on each layer below 22 px, about 38 wide; a gape slides the front one 22 px into the ground |
| `drip_<side><n>`, `_bead` | rind | runnels down the rinds (so a gape takes them down too); each bead swells and falls |
| `drip_sag1`, `drip_sag2`, `_bead` | base | strands off the bulges' undersides, beading and dropping |
| `septum` | base | lies flat in the skirt (58 x 2 x 1) and stands up (scale y 11) across the middle for a Half-Clench |
| `mid` > `top_wob` > `top` > `crown` | mid_wob | the drop's middle (26-38 px, a bulge at the back) and its cap (38-49, slumped toward the front left); the seven slime crystals on the cap, leaning out, a small one between each pair, the crown itself askew |
| `nucleus` | wob | the weak point: a lobed clot of dense gel (12 px across, at 16 px) with Resonance forking through it; it beats in the ambient loop |
| `pod_1`..`pod_8` > `pod_bulb` | aim | the Sky Slam's pseudopod: eight 20 px segments tapering from 24 to 16 wide, and its bulb; at scale 0 except in that clip |
| `flotsam` > `pick`, `anvil`, `femur`, `skull` | wob | what it swallowed; they drift in the ambient loop |
| `bubbles` > `bubble_1`..`6` | wob | rise and pop in the ambient loop |

**The open face is always the front.** A gape cue first turns the Regent a quarter turn at a time to bring its front
to the face it opens, so the one rind that moves is `rind_front` (and `rind_back` for a two-faced gape), and its body
yaw stays on quarter turns, so its axis-aligned part boxes stay square. Its other turns are the `aim` bone's (Surge,
Sky Slam, Subsume) and the top tier's yaw (Spray), set by the GeoModel, never the body's.

**Hitboxes match the tiers** (multipart, `PartedBoss`). The entity's own box is the base, 3.9 x 1.625. Its parts:
`mid` (3.4 x 0.75), `top` (2.6 x 0.6875) and `crown` (1.25 x 0.5). The `nucleus` part (0.75 x 0.75) is the weak point,
and it is reachable only from inside. Hits on any gel part or the crown deal ×0.25. Hits on the nucleus deal ×1.0.
**Cracks:** the nucleus cracks by its own hits, and the crown's crystals as the body is hurt; gel never cracks.

**Palette:** Tinkers' sky slime (`sky_slime` in `palette.json`, #7cc8d6 body, #4f9fb3 rind); the earth variant is the
same UVs in `earth_slime` (#7fb35a, #5a8a3c), written as `ooze_regent_earth.png` by `bosses.py`'s `VARIANTS`, and the
synced `VARIANT` byte picks the texture. The crown is slime crystal (opaque, faceted, sparkling); the nucleus is clotted
gel. **Glow:** the Resonance forking through the nucleus, blue-white. Dissonant phase three's veins through the gel are
left to the entity (#55): a glow-only skin the renderer fades in, so they never show outside it.

## Animations

Four controllers, registered in this order, each keying its own bones: **move**, **gel** (ambient), **gape**,
**action**. A later controller's keys win on a bone both key, so an action overrides the ambient loop where it must
(the pseudopod's scale, the nucleus's beat); the geo viewer layers it the same way (`under` in its `MODELS`). Each clip
is cued by an entity event (ids from 70, per entity) or synced data, so every client sees each tell on the same tick;
the action controller's transition is 0. **Springs** (in the choreography) make every lean carry through and wobble
out: the middle follows the body, the cap follows the middle, and in Sky Slam the bulb follows the pod's tip.

- **move:** `idle` (3 s loop: the tiers sway out of phase and the drop breathes), `walk` (1.2 s: a flow; it pools
  forward, low and long, then draws itself after, gathering tall).
- **gel** (ambient): the jiggle (a slow wobble on `wob`, `mid_wob` and `top_wob`, each later and wider than the one
  below), the nucleus's beat every 1.5 s, the pseudopod held at nothing, the bubbles rising and popping, the beads
  swelling, stretching and falling with a splash, the flotsam drifting.
- **gape** (the rinds and septum, which hold the gape's state between cues, so the Regent can Spit with its face open):

| Clip | Ticks | What moves |
| --- | --- | --- |
| gape_open / gape_two | 30, then held | the front rind (and back) quivers, then sags 22 px into the ground |
| clench / clench_two | 40 + 10 | the nucleus races, the closed rinds bulge, the tiers sink; tick 40 the face snaps shut in a squeeze, and the drop shivers |
| half_clench_front / _back | 30 + 10, then held | the septum stands at tick 10; it expels on tick 30 and the gape stays open. Cued with `half_squeeze_*` on the action controller (the body's lean), so the held gape never freezes the idle |

- **action:**

| Clip | Ticks | What moves |
| --- | --- | --- |
| summon | 60 | the crown alone stands above the pool (the omen's first frame), lifts, dips; the drop heaves up tall and thin, splats and settles |
| settle | 50 (lands on 40) | the 24-tick gather squash, the launch stretch, the fall, the splat, the rebound and a shiver |
| spit | 25 (glob on 15) | the top stretches up (the gulp), rears, snaps forward |
| spray | 32 (fan on 20) | three pumps of the top, then the release |
| corks | 20 (pops on 10 and 13) | the top pumps twice |
| inhale | 90 (pull 20-80) | the tiers stretch up and swell, pulsing as it pulls, then exhale |
| buffet | 15 (slap on 8) | the gel leans 10° forward and snaps back |
| drink | 60, held | it gathers and pours itself down thin into the pool; the crown goes last |
| erupt | 20 (burst on 6) | up from 50 px below, stretched, with an overshoot and a splat |
| surge | 65 (surges on 30, the wave on 37) | it draws back, squashed and leaning away; it throws itself down its lane, long and low (twice its depth, 36 px on); then draws itself back and reforms with a shiver |
| sky_slam | 80 (locks on 24, lands on 40) | a pseudopod grows up out of the cap, 10 blocks into the sky; it bows back, curls over in an even arc (every joint bending alike) and brings its bulb down on the target; the bulb splats flat; the pod draws back in and the drop shivers |
| subsume | 56 (seizes on 28) | it rears, its front gaping wide; it lunges, flowing over the crimson ring with its top curling over, closes on them and gulps them back to its middle, beside the beating nucleus |
| subsume_kill | 32 (kills on 20) | it clenches round them |
| expel | 18 (out on 8) | the flinch: it heaves and spits them out the front |
| wake (Dissonant) | 40 | a squeeze; the nucleus shudders and flares |
| death | 70, held (body gone at 56) | a full clench; each tier slumps; the crown slides off; the nucleus slides 50 px out the front and rests there |

Each clip's effects (`ooze_regent.effects.json`: its own particles and its own sounds) are baked on its clock:
splashes on every landing and clench, drips off a sliding rind, bubbles in the clenched half, the cloud drawn in by
Undertow, the wave's spray down Surge's lane, the bulb's splash, a heartbeat through Subsume, sparks from the nucleus
as it wakes. **Its own particles** (`boss_particles/ooze_regent.json`, sprites hand-pixeled in
`boss_drafts/ooze_regent.particles.txt`, thrown by the Regent and its corks): `glob` (a gobbet of gel flung off a
landing), `drip` (off the rinds and strands), `bubble` (popping at the skin), `spray` (a splat's fine spray), `mist`
(drawn in by Undertow), `spark` and `mote` (Resonance off the waking nucleus, lit) and `clod` (slime-island earth
where it bursts up). They are drawn in sky slime: the earth variant's recolour (an earth set the entity picks by
`VARIANT`) is part of the entity (#55). **Gel corks** (`gel_cork`, same materials and variants): `idle`, `walk` (hops), `pop` (the tumble off the
top, wobbling), `seat` (flattened on a face, held), `bite`, `death` (squashed, the crystal pops out).

## Attacks

Damage is a share of an on-band player's full health. **Grace rule:** after any Regent hit of 20% or more, that
player takes no Regent or cork damage for 30 ticks. A player who is expelled or launched also gets 30 ticks of grace
and takes no fall damage.

**Interior rules (the verb).** A gape is an open face: its rind is down, and you can see straight into the clear gel.
Walking into an open face takes you inside. Closed faces push you back out with vanilla entity push. Inside, you move
at 35% speed, the camera gets a pale gel fog (it ends at 6 blocks) and sounds are muffled. Pressure costs 2% per
second. Your hits on the nucleus deal full damage. You can always walk out through any face. Projectiles you shoot
from inside ignore the gel parts. Up to 4 players fit inside at once. When it is full, the open face's edge glows
and the gel pushes the next player back. A Clench expels everyone inside 4 blocks out through the nearest open face,
and those caught take its damage. A player who left before it lands takes nothing. Inside tells: the fog darkens
over the clench tell, the nucleus's beat races, and a creak rises. Outside tells: the nucleus races, seen through the
gel, and the closed rinds bulge.

### Phase one (100% to 50%): the pool

It runs a fixed 260-tick cycle, so a group can learn the rhythm. Gape tell t0-t30, open t30-t130, Spit at t50 and
t110, corks at t40, clench tell t130-t170, Clench at t170. It is closed t170-t260, with Settle landing at t220 and
Spit at t240. Every second cycle, Surge takes Settle's slot: cued at t190, it surges at t220.

| Attack | Tell (see / hear, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Gape and Clench | One face's rind quivers, then sags into the ground with a suction draw (30 ticks before you can enter). Clench: the nucleus races, the rinds bulge and the creak rises (40 ticks) | One face stays open for 100 ticks; then Clench expels anyone inside | Divers stand by the opening face, go in, strike the nucleus, and walk out on the creak. From the centre to the wall is 2 blocks, about 27 ticks at 35% speed, inside the 40-tick tell | Clench 20%; pressure 2%/s |
| Settle | gather (24 ticks, wet gurgle), then it is airborne for 16 ticks while a 6 x 6 shadow marks the landing: 40 ticks in all | It hops at the nearest player and lands its 4 x 4 footprint | Get out of the shadow. Damage covers only the 4 x 4; the 1-block margin is warning | 25%, pushed out to the footprint's edge |
| Surge | its lane is drawn on the ground the moment it is cued (6 blocks down its aim, 4 wide), and it draws back, squashed and leaning away, with a rising slosh (30 ticks) | It throws itself down the lane as a wave and reforms where it stood | Step out of the lane, sideways: it never turns once cued | 20%, carried 1 block on along the lane, never outward past the rim rule |
| Spit | spit (15 ticks, a gulp); a shadow follows the glob for its 20-30 tick flight | It lobs a gel glob (0.625 hitbox) at the farthest player. It lands a 3 x 3 puddle of `regent_gel` film that lasts 300 ticks | Sidestep the shadow; don't stand in puddles (50% slower, jumping still works) | 10%, to the legs (Exile Core limbs) |
| Gel corks (adds) | Corks pop off the top tier and arc for 20 ticks (pop sound) | Two corks crawl to the open face and seat on it; a seated cork blocks entry there | Archers and the outside players kill corks before they seat (2 sword hits or 1 full-draw arrow) | bite 5% |
| Buffet | buffet lean (10 ticks, slap of wet gel) | Hits a player hugging a closed face | Don't hug the rind; go in through the gape | 12% |

Rules: it never Settles or Surges while a face is open, and it never Spits during a clench tell.

### Transition at 50%: the Drink (the set piece, below)

### Phase two (50% to 0%; to 25% in Dissonant): the drained island

It runs a 300-tick cycle. Two opposite faces gape at t30-t150. Spray at t50 and t280, corks at t60, Half-Clench tell
t70-t100, Undertow tell t90-t110 with the pull t110-t140, clench tell t150-t190. It is closed t190-t300, with the
Double Settle landing at t240 and t270. On every second cycle Sky Slam takes the Double Settle's slot: cued at t200, its
shadow locks at t224 and the bulb lands at t240.

| Attack | Tell (see / hear, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Two-faced Gape and Clench | as phase one, on two opposite faces | Open for 120 ticks; Clench at the end as before | as before; the second face halves the walk out | 20% |
| Half-Clench | the septum rises across the middle at tick 10 of a 30-tick tell. The clenched half's rind darkens and bubbles fill it | The clenched half expels its occupants through its own face | Cross to the other half (1-2 blocks). The nucleus sits at the centre, so it stays reachable from either half | 15% |
| Undertow | inhale (20 ticks, a hiss rising, drips streaming inward), then a 60-tick pull | Everyone within 12 blocks is pulled toward it at 0.09 blocks per tick, slower than a walk, even a walk on gel film | Walk away to hold your ground, or let it carry you into an open face. It always comes during a gape | 0 |
| Spray | spray (20 ticks). A line of drips runs along the ground down the middle of the fan | A fan of 5 globs over 60°, 12° apart, at one player. Each glob leaves a 3 x 3 puddle | Stand in a gap or step out of the arc. The gaps run straight out from the Regent, so a player being pulled stays in their gap | 8%, at most one glob per player |
| Double Settle | as Settle. The second shadow appears as the first lands, 30 ticks before the second | Two hops. Each landing leaves a 6 x 6 puddle for 300 ticks | Leave the first shadow toward clear floor, not into film | 25% each |
| Sky Slam | a pseudopod grows up out of its cap into the sky while a 3 x 3 shadow follows its target (24 ticks); the shadow locks as the pod reaches full height, and the pod curls over in an arc onto it (16 ticks more: 40 in all) | The bulb slams down on the locked 3 x 3 and leaves a 3 x 3 puddle for 300 ticks | Walk out of the shadow once it locks; it never follows again | 25% |
| Gel corks | as before | Three per gape (at most 4 alive) | as before | 5% |

Puddles never cover more than 40% of the arena. When a new one would push the film past that, the oldest dries
first.

### Dissonant phase three (25% to 0%): the nucleus wakes

Transition: it clenches, and the nucleus shudders and flares Resonance blue-white, veins light through the gel and every puddle brightens (40 ticks, invulnerable). It then runs a 280-tick cycle: two
faces gape t30-t150, the first Pulse lands at t130, the clench tell runs t130-t170, the Double Settle lands at t224
and t254, and the second Pulse lands at t260.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Pulse | every puddle brightens blue-white and a hum rises (30 ticks) | Everyone standing on gel film takes damage; anyone inside the Regent takes none | The first Pulse of a cycle: be inside, or on clear floor. The second, while it is closed: clear floor | 12% |
| Clench after Pulse | the usual 40-tick tell, starting the tick the Pulse lands | The Half-Clench is gone; the full Clench follows each inside-safe Pulse | Dive for the Pulse, then leave on the creak | 20% |
| Lasting film | - | Puddles last 600 ticks (the 40% cap still holds) | Keep the floor clear by fighting away from old film | - |

Spray, Undertow, corks and the Double Settle (Sky Slam on every second cycle) carry on as in phase two.

## Finisher: Subsume

Under the shared rule ([finishers.md](finishers.md)): a spent player in its grip ring, the crimson ring and their own
heartbeat for 30 ticks, a 60-tick hold, then the kill.

- **The ring:** 1.5 blocks in radius, centred 3.5 blocks in front of it, on the `aim` bone's bearing.
- **The reach:** `subsume`. It rears, its front gaping wide, lunges and flows over the ring with its top curling over,
  closes on the player on its tick 28 and gulps them back to its middle.
- **The grip:** they hang inside it at its middle, beside the nucleus, behind its own gel: they can see out and swing,
  not move. The nucleus beats beside them.
- **The kill:** `subsume_kill` clenches round them; it kills on its tick 20. The death line: "Ana was subsumed by The
  Ooze Regent".
- **Its verb frees:** the held player is inside it, so their own blows land on the nucleus at full damage, and 3% of
  its health from them, or from a diver who comes in after them, breaks it, as do the shared ways out from outside.
  Broken, it plays `expel`: it heaves and spits them out the front, and they drop free with the 40-tick grace.
- **Code:** a `BossFinishers` entry, `new Spec("ooze_regent", Rung.EARLY, 1.5, 3.5, Grip.at(0.0, 1.0), new
  Clips(null, "subsume", 28, "subsume_kill", 20, "expel"), ...)`: the grip a fixed point at its middle, 1 block up.
  **Built** (#3023): `OozeFinisher.SPEC`; `OozeInside` counts the pinned player in (no push, no pressure, no Clench)
  and spits them out of its front when the hold lets go of them alive; `OozeRegentEntity.hurtPart` calls `free()` at
  3% struck on the nucleus from inside; GameTest `OozeFinisherGameTest`.

## The memorable moment

**The Drink, at 50%.** This is the scene that changes the arena: it is under the island, under your feet.

1. **Down (60 ticks).** It expels everyone inside without damage, hops to the pool and sinks into it. The pool
   drains a layer every 20 ticks with a long gurgle, and its 3-deep basin becomes a pit floored with gel film.
2. **Beneath (140 ticks).** The boss bar empties to a slow throb. The Regent moves through the island's gel and the
   whole island top heaves. There are three Upwells, 40 ticks apart, one under every player each time. Each spot
   bubbles and spits drips for 40 ticks, then a geyser of gel throws whoever is on it 4 blocks up (15%). No fall
   damage; the 30-tick grace applies.
3. **Up (40 ticks).** A 5 x 5 patch at the middle of the group bubbles, darkens and cracks. Then the Regent bursts
   up through it (30% to anyone in the patch). It leaves a 5 x 5 x 3 crater, and phase two begins.

The arena is now different: a drained pit at the centre, a crater where the group stood, and puddles everywhere it
has been. Every change is a `FightBlocks` entry, restored on death or reset. It is built as an `ArenaScene` step list
(down, beneath, up), with the Regent invisible and untargetable during "beneath". The 12 seconds count in the fight
length.

## Difficulty and fairness

**A first attempt.** The group stands round it hitting gel for a quarter damage, and Settle and Spit wear them down.
Someone goes in on the second gape, stays one swing too long and eats the Clench. They took pressure, a Spit and a
Settle earlier, and they fall at the Drink's Upwells. In phase two, players caught in film can't clear the Double
Settle's second shadow. Undertow drags them in while Spray comes, and they panic sideways across the fan. A typical
first-attempt group reaches phase two with three alive and wipes near 30%.

**Mastery.** Two divers wait where the rind starts to quiver, enter at t30, take four or five swings at the nucleus and
walk out on the creak. Two outside players kill corks, bait Spit to the rim side and keep the middle free of film.
Each gape is worth about 25% of the boss's damage per diver. A skilled group finishes in about 2 minutes, against
about 3 for a group that has only just learned it, and takes Clench damage only when it chooses to.

**Why each death is your own.**
- Every attack has one tell, and the tell always means that attack: a quivering rind means a gape, the nucleus racing
  means Clench, the septum means Half-Clench, a shadow means a landing (one that stops following, Sky Slam), a lane
  drawn on the ground means Surge, a drip line means Spray, a hiss means Undertow, a crimson ring means Subsume.
- The shortest tell is 30 ticks. Every exit fits inside its tell at the slowest speed the fight imposes.
- Hitboxes follow the tiers, and Settle, Surge and Sky Slam hurt only the shape drawn on the ground.
- No hit is above 30%, the 30-tick grace stops stacking, nothing stuns, and nothing knocks you off the island.
- Every spit or glob is heard from where it is thrown, and the gulp plays at the Regent's position.
- Melee and range both have jobs: divers fight inside (bows work in there too), the outside players hold the faces.
  Only the nucleus is restricted, and that is the verb.

**The hardest combination** (phase two, at t110-t140): Undertow pulling, Spray incoming, the Half-Clench just landed,
and film round the faces. **The way out:** walk straight back. The pull is weaker than a walk on film, and the fan's
gaps lie along the pull, so holding a gap and walking away clears both. Or let the pull carry you into the open
face, where Spray can't reach. In phase three, the hardest moment is the second Pulse landing as the two Settle
shadows close. The 40% film cap leaves at least 200 clear blocks at R = 12.

## Adds

**Gel corks.** Squat gel domes, each round a knot of the Regent's clot.
- **Model:** a gel body (10 x 6 x 10 on a 12 x 1.5 x 12 foot) and a top (6 x 3 x 6) round a knot of dense gel
  (4 x 4 x 4), a slime crystal sticking 3 px out of the top (what it seats with) and two dark eyes in its front. Sky
  and earth variants.
- **Behaviour:** health is 2 on-band sword hits. They hop toward the nearest open face and seat on it (1 per face),
  and a seated cork blocks entry. They bite for 5% when touched, with a 40-tick cooldown.
- **Caps:** at most 4 alive (6 at eight players). They dissolve if the Regent leaves its arena.
- After the Regent dies, surviving corks turn passive, and you can catch them in a jar through the critter table
  (`tools/guides/critters.json`) as decor.

## Resonance modes

- **Dissonant:** phase three, above. **Dissonant-only modifier: Gummed** (a Tinkers weapon modifier). Hits coat the
  target in gel, and the fifth hit within 4 seconds roots a mob for 20 ticks (a boss is slowed 30% for 40 ticks
  instead), once per target every 10 seconds. Its one role is pinning.
- **Hollow:** the arena seals (the gel curtain). **Its counter: wait at the gape and it opens behind you.** 20 ticks
  before each gape tell, it opens the face (or pair of faces) with the fewest players within 5 blocks; ties go to the
  face toward its target. The tell is unchanged at 30 ticks, so a group that watches the rinds still makes it in.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Regent's Nucleus** (core; see Open questions for what it opens) | 1 per player (per-player loot) | 25% per player |
| Congealed sky slime (the slimesteel ingredient; the earth variant drops congealed earth slime plus 2-4 sky) | 6-10 | 4-8 |
| The slime binding upgrade: a **Cured Slime Binding**, which sets Cured Binding (one more upgrade slot) in any Tinkers tool, once a tool | 1 | 1 |
| Tinkers material: **slimesteel** via its ingredient, no new part material (#55). Its one role is overslime: tools that mend themselves | - | - |
| Trophy part: **crystal crown shield face**, a Neo Tinkers shield face set with the Regent's slime crystals, with the stats of the metal it is cast in | 1 | 5% |
| Relic: **Gape** (gun barrel, `RELICS` in `gen_gun_forms.py`): rounds go in and out the far side, passing through two targets; slower rounds. "Strike it from within." | 35% (the relic loot modifier) | 35% |
| Apotheosis gems | 1 uncommon | 1 common |
| Garnet beads (named in its table; Ian, 2026-12-13: "we're on beads") | 30-40 | 20-30 |
| Dissonant: Gummed modifier, as **Clotted Gel** set in a melee weapon | 1 (first Dissonant kill) | 10% |

Built (#2730): the table reads first and repeat kills from the world's `boss/ooze_regent` flag (the shared
`exile_frontier:first_kill` condition, `boss/BossLoot`), and "per player" is a pool rolled once for each player in the
fight, counted from the pool's centre (`exile_frontier:fighters`). The earth skin is read from the Regent's `Variant`.
Uncommon gems are chipped and common ones cracked. The binding and Clotted Gel (#2732) are Frontier items set as
Exile Tinkers modifiers (`exile_tinkers:cured_binding`, data; `exile_tinkers:gummed`, `GummedModifier`), as the
Thrummother's Queen's Pipe is; Clotted Gel drops only in Dissonant (`exile_frontier:dissonant`), its first from the
world's first Dissonant kill (`boss/ooze_regent/dissonant`).

Its death sets `boss/ooze_regent` and calls `Resonance.bossFell`. Items from softened placed blocks are returned to
whoever placed them.

## Sound

**Built** (#3024): every cue is its own, synthesised by `tools/sounds/ooze_regent_sounds.py` (no recordings, no vanilla
stand-ins) into `sounds/entity/ooze_regent/<cue>_<n>.ogg`, listed in `sounds.json` as
`exile_frontier:entity.ooze_regent.<cue>` with a subtitle each. The server plays them by name (`OozeRig.sound`), its
parts crack and shatter with them (`OozeRig.PARTS`), its hurt sound is `squelch`, and the clips' keyframes name them
(`boss_drafts/ooze_regent_fx.py`, baked into both models' animations). Nothing of the Regent's or its corks' plays a
vanilla sound but its Seep gel and film blocks, which step and break as honey.

| Cue | What it is | Where it plays |
| --- | --- | --- |
| `squelch` | bubbles, a wet burst and a falling "thup" | most landings and clenches; its hurt sound |
| `slap`, `land`, `splat` | a sharp wet slap; a deep wet thud; a glob hitting the floor | Buffet, a let-go spit; Settle and Sky Slam landings; a glob's splat |
| `heartbeat` | a muffled lub-dub | the nucleus racing through a clench tell, Subsume's kill, the wake |
| `stretch`, `creak` | sticky goo pulling apart; the rind's stick-slip rubber creak | gapes, Surge, Sky Slam; clench and half-clench tells |
| `gape`, `clench`, `suck` | a wet unsealing; a creaking squeeze to a hard squelch; a suction draw | the face opening; the Clench; gape and Subsume's lunge |
| `gurgle`, `gulp`, `drink`, `slosh` | low bubbling; a glug; four descending gulps over a whirlpool; liquid swell | summon, Drink, the weight's heave; Spit, Subsume; the Drink; Surge |
| `splash`, `geyser`, `spit`, `spray` | a big splash with droplets; a gel jet; a spit; three spits | Surge and Sky Slam; the Drink's geysers; Spit; Spray |
| `inhale`, `whoosh`, `swell`, `hiss` | air drawn in through gel; the pseudopod's swing; inflating; gas out | Undertow; Sky Slam; expel; death, a deflation |
| `erupt`, `rise`, `curtain`, `melt`, `drip` | a ground burst; rising from the pool; a falling gel sheet; a block softening; a drip | Erupt; the rise; Hollow's curtain; placed blocks; a Seep |
| `pulse_hum`, `pulse`, `wake`, `crack`, `shatter` | crystal hum; a chime and a wump; a rising charge; a crystal crack; the crown bursting | Dissonant's Pulse; the nucleus waking; part cracks and the crown's break |
| `death` | a long falling moan, squelches, bubbles and the final slump | its death |
| `bounce` | a springy jelly boing | Settle and Sky Slam's hop |
| `line`, `tug` | rope paying out; a taut twang | the Sounding Weight |
| `cork_pop`, `cork_seat`, `cork_squish`, `cork_hop`, `cork_death` | a cork popping; seating with a crystal tick; a small squish; a tiny hop; a burst | its gel corks |

## Build plan

**Classes** (`boss/regent/`; each under 600 lines):
- `OozeRegentEntity`: attributes, synced data (`PHASE`, `GAPE` face bits, `CLENCH`, `SUBMERGED`, `VARIANT`), the
  cycle scheduler per phase and its tick tables as data, parts, and the damage multipliers.
- `RegentInterior`: who is inside (eye inside the base box), slow, pressure, capacity, expel, and the
  nucleus-only ×1.0 rule. Its client half (`RegentInteriorClient`) adds the fog, the muffle and the pick rule: gel
  parts are not pickable while the local camera is inside, so the nucleus is.
- `RegentSettle`, `RegentSurge` (the lane, cued 30 ticks before it surges, and the wave's carry along it),
  `RegentSkySlam` (the shadow following its target to tick 24, then locked; the bulb lands on tick 40, then the
  puddle), `RegentSpit` / `GelGlobProjectile`, `RegentUndertow`, `RegentDrink` (an `ArenaScene`), `GelCorkEntity`.
- The finisher: a `BossFinisher` spec (Finisher, above), its verb's check in `RegentInterior` (the held player is
  inside, so their own blows count).
- `SoundingWeightItem` (the summon, the pool and radius check, `Cue.no`), `RegentNucleusItem`.
- Client: the model and clips are built (Model, above). Left: `OozeRegentGeoModel` (the `VARIANT` texture, the top
  tier's yaw for Spray, the `aim` bone's yaw toward the target for Surge, Sky Slam and Subsume, the nucleus's glow by
  phase, Dissonant's veins) and `GelCorkGeoModel` on `BossGeoRenderer`; the entity's four controllers in the order
  Animations lists them (move, gel, gape, action, so an action's keys win over the ambient loop's); its omen
  (`playSummon()`).

**Data:** the `regent_gel` film and swimmable gel blocks, the loot tables (`entities/ooze_regent`,
`entities/gel_cork`), the weight recipe, sounds.json, lang, the `#c:bosses` tag (Adrenaline), and its bestiary
pages: `data/exile_frontier/exile/bestiary/ooze_regent.json` (kind boss, act 1, level 10, habitats the earth and sky
islands, weaknesses `inside`, resistances `blunt`, stages as on the Slag Regent's page) and `gel_cork.json`. Its
Systema name for the bestiary is *Myxarchus coronatus*. It also needs a row in `docs/progression/ledger/bosses.csv`,
which is the owner's job, not this plan's.

**Reused from the built bosses:** the leash, walk-home and heal (the Slag Regent's 32 and the Keeper's 30), the
synced `PHASE` and its Dissonant check, the boss bar handling, `Resonance.dissonant` and `hollow`, the flag on death
through `FoundryData`, and the Slag Regent's timed fire map, extended into puddles.

**Should be shared boss primitives** (the same names as the Warden's and the Drill Abbot's plans):
- `BossArena`: centre, radius, vertical bounds, leash, players in reach, reset on empty, the Hollow seal, softening
  of placed blocks, the dig-in Seep.
- `Telegraph`: floor shapes (square shadow, disc, fan with gaps, drip line) with a lock tick and a fire tick, synced.
- `BossPhases`: thresholds, Dissonant's third phase, invulnerable transitions.
- `FightBlocks`: temporary block edits (the pool drained, the crater, film, gel fill) saved across reloads and
  restored after the fight.
- `ArenaScene`: the Drink's step list.
- Weak-point parts: multipart `PartEntity` boxes with per-state damage multipliers.
- Player grace: 30 ticks of immunity after a big hit.
- `BossBarHost`.
- **`EnterableBody`** stays inside this boss until a second boss wants it. Its extraction path is
  `RegentInterior`'s interface: inside test, multipliers, expel, client fog.

**GameTests** (`OozeRegentGameTest`):
1. The weight spawns the Regent at a valid pool, and returns dry (not consumed) at a small island or in plain water.
2. A player walking into an open face is inside. A closed face pushes back. A seated cork blocks entry.
3. Damage: gel and crown ×0.25, the nucleus ×1.0 only from inside, arrows shot from inside reach the nucleus.
4. Clench lands exactly 40 ticks after its tell. A player who leaves at tick 39 takes 0, and one inside takes 20%
   and is expelled 4 blocks with 30 ticks of grace.
5. From the nucleus to the nearest open face at 35% speed takes 30 ticks or less (the exit fits the tell).
6. Settle's shadow is down 40 ticks or more before landing, never within 4 of the rim; damage covers only the
   footprint.
7. No attack pushes anyone outward more than 1 block (fuzzed over 500 cycles).
8. The Spray's gaps hold: a player in a gap being pulled by Undertow takes 0 (fuzzed).
9. Film never covers more than 40% of the arena; the Seep fills a dug hole after 60 + 40 ticks, with no damage.
10. The Drink: the pool drains and the crater forms, and both are restored on death and on reset, including after a
    reload.
11. Leash and reset: dragged past R + 4 it goes home and heals; 600 empty ticks returns the weight.
12. Phase three only in Dissonant at 25%; the Hollow face pick; drops and the flag on death.
13. Surge: the lane is drawn 30 ticks before it surges and never turns; damage only in the 6 x 4 lane; nobody is
    carried more than 1 block.
14. Sky Slam: the shadow follows to tick 24 and then never moves; the bulb lands on tick 40 on that 3 x 3 only and
    leaves its puddle under the 40% cap.
15. Subsume: only on a spent player in the ring; the grip lands 30 ticks after the ring; 3% of its health in the
    held player's own blows on the nucleus frees them; unbroken, it kills on the hold's last tick with its death line.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- The Regent's Nucleus (the core; the Gel Regulator until the clockwork went, 2026-12-03) opens slimesteel alloying
  in Act 1-2.
- Row: optional side rung 1b, with its core and gate.
- Name: The Sounding Pool (no clash with the Slag Regent); the file keeps its name until the rename lands.

The questions as the planning pass left them:

1. **What the Regent's Nucleus opens.** (a) **Slimesteel alloying at Act 1-2.** Set on a smeltery controller, it lets
   the smeltery alloy that one recipe before alloying opens at Act 4 (hook 4). Slimesteel's sky-island ingredients
   are already Act 1, so the material table and the core finally agree. (b) Tinkers' slime movement gear (slime
   boots, slimesling), as a bounce tier. (c) No tech: a trophy-only side boss. Recommend (a).
2. **Its place on the ladder (the roster row).** (a) A side rung 1b beside the Tolling Ring, optional like Mowzie's
   bosses beside rung 5. The row would read: "1b | The Ooze Regent (ours) | a Tinkers earth or sky island's slime pool,
   with a Sounding Weight | Regent's Nucleus | slimesteel alloying". (b) A required rung between the Ring and the
   Matriarch, with the Matriarch's summon needing a slimesteel part. Recommend (a).
3. **Two Regents.** The Slag Regent (rung 5) already uses the word, and players will mix up "Regent's Ember" and the
   Regent drops (the more so with the core named "Regent's Nucleus"). Options: keep both names, or rename this boss
   to one of these:
   - The Sounding Pool (what it was)
   - The Ooze Sovereign (#55's family name for the slime bosses)

   Recommend the Sounding Pool.
