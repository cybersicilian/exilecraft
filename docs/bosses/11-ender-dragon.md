# The Ender Dragon

**Rung / act / level band:** rung 8 / Act 8 / levels 65-75 (the dragon is level 72). **Fight:** 4 minutes, 2 phases
(a third in Dissonant). **Status:** built 2026-12-13 as a layer on vanilla's dragon (#2295; not compiled, not played): `boss/dragon/` on
`boss/layer/LayerFight`, DESIGN-CALLS "The Dragon's layer". Where this plan says `SealDragonFight`, read `DragonSeal`;
the harness, the Seal's sky, the chains' renderer, the winch model and the bespoke sounds are art owed.
**Signature verb:** haul it out of the sky: harpoon the dragon from the artificers' Seal winches and crank it down
together, because it only takes full damage pinned to the ground.

## The base: YUNG's Better End Island (Ian, 2026-12-05, by card on #2372)

The fight is built on YUNG's Better End Island. It is the arena and its structures: the island's shape, the ten
pillars and their cages, the exit portal and the tower round it. The arena builder captures the pillars as templates
at first wake (Summon and arena), places the four Seal winches on that ground, and restores it from those templates.
We add the winches, the Seal ceiling and the fight. Its code and assets are not copied: the mod is used as installed,
through its config and, only where needed, a mixin. Any of its settings that change the dragon fight itself
(respawning, crystals, drops) are set so this plan's rules hold, and #2295's route spike lists them first.

## Who it is

After the first Starfall the order wanted no second one. We built the Seal across the sky of the End, where the stars
come in, a lattice of Resonance that holds nothing out unless something holds it in shape. We caught the dragon with
four winches, riveted Seal plates down its back and let it go. While it flies, the lattice holds and nothing more
falls. It does not hate you. It is the lock, and you have come to break it.

*Ledger margin:* "Two chains bring it down. Let go of the crank when it roars."

## Summon and arena

**Where.** The End's main island as YUNG's Better End Island builds it, around the exit portal at (0, y, 0). The
outer End (Nullscape) is reached only after the kill, through vanilla's gateways.

**How.** First fight: the dragon is not circling when you arrive. It lies coiled around the exit portal, wings
folded, plates glowing. The stronghold portal lands players on the obsidian platform 100 blocks out, well outside the
arena, so there is no ambush. It wakes when a player comes within 32 blocks of the portal or hits it: a 100-tick wake
scene (it uncoils, rises to 20 blocks, roars, the boss bar appears). Repeat fights keep vanilla's respawn ritual (four
End Crystals on the portal's rim); the ritual's rebuild also restores the arena, and the dragon wakes the same way.

**Shape.** A cylinder of radius 64 blocks around the portal, from the void to the Seal's underside at y = 140 (set
at first wake to 12 blocks above the tallest generated pillar, whichever is higher).
- The **exit portal** at the center (bedrock, radius 3.5): where it coils and where it perches to Flood.
- The **ten pillars** at radius about 42. At the wake all ten crystals burst into blue-white light that rises to the
  Seal: no crystal heals this dragon, and the vanilla "break the crystals" job is gone.
- The **four Seal winches**, placed by the arena builder at first wake at the inner foot of the four pillars nearest
  north, east, south and west, about 38 blocks out, facing the portal. Each is 3×3 and 3 tall: a chain drum, a
  two-handled crank on its inner face (two players), and a harpoon launcher on a swivel on top. Unbreakable, in
  `#minecraft:dragon_immune`, no drops; inert decor after the kill.

**Arena rule and anti-cheese.**
- **Leash:** the dragon never leaves the cylinder and never targets a player outside it. Damage from outside radius
  64 is refused (projectiles fizz on the Seal's curtain with a glass ping).
- **Ceiling:** a flier touching y = 140 meets the Seal's underside (a faint blue-white hex lattice) and is pushed down
  1 block a tick, without damage. You can't glide above its flight path.
- **Placed blocks:** every block a player places in the cylinder during the fight is logged. It crumbles 600 ticks
  after placement, dissolves after 40 ticks in a breath pool, and breaks when the dragon's body passes through it
  (vanilla's wall-breaking, limited to logged blocks). Pillars, end stone and winches are dragon-immune, as in vanilla.
- **Digging in:** breath pools spawn at the lowest air block in their column, so a hole fills first.
- **Explosions:** beds and respawn anchors (`minecraft:bad_respawn_point`) and End Crystal blasts do nothing to it;
  other explosions deal 25%. Bed-bombing the perch is gone.
- **Endermen:** at the wake every enderman within 80 blocks teleports out in a puff; none spawn in the cylinder until
  the fight ends, so nobody dies to a stray glance.
- **Respawns:** a player who dies while the fight is live respawns on the obsidian landing platform and walks or
  glides back (about 18 seconds). A **wipe** (every fighter dead at once) or 600 ticks with no living player in the
  cylinder resets the fight: it re-coils, heals to full over 100 ticks, chains drop, toppled pillars are rebuilt from
  the templates captured at first wake, ridges are cleared and the sky's crack closes.
- **Hollow:** the curtain at radius 64 is solid both ways, void to ceiling, until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy, as this plan has it.** Pillars topple
(`PillarToppler`) and its strikes raise ridges; its body breaks only logged placed blocks, not vanilla's sweep, and
the winches, end stone and pillar stumps are `#minecraft:dragon_immune`. A wipe rebuilds the pillars from their
templates. **At rest** it lies coiled round the exit portal, wings folded, plates glowing, and each breath lifts a
drift of purple mist (first fight and every repeat). **In the fight** vanilla's breath pools are its passive; nothing
is added over the harpoon's read.

## Model

**Silhouette:** vanilla's dragon, unchanged, wearing the artificers' harness: an enamel collar at the base of the
neck, three Seal plates straddling the spine, chrome cuffs on both wing bones and a plumb weight on the tail tip.
**Size:** about 16 blocks nose to tail, 15.5 blocks wingspan, body 1.5×1.5×4 blocks, drawn at vanilla's scale.

**What stays from vanilla:** the entity (`minecraft:ender_dragon`, so gateways, the egg, the respawn ritual,
advancements and other mods keep working); every box and pivot of vanilla's `DragonModel`; `dragon.png` and
`dragon_eyes.png` (256×256) untouched; the procedural neck and tail chain that trails `getLatencyPos`; the wing flap;
its multipart hurtboxes (two changes below); the 200-tick death beams; the breath particle and cloud. It is the vanilla
mob itself, not a recolour, so rule 7's "original design" applies to the harness, which is new.

Vanilla's parts, for reference (w×h×d px, pivots relative to parent; check against decompiled 1.21.1):

| Part | Boxes | Pivot |
| --- | --- | --- |
| `head` | upper head 16×16×16; upper lip 12×5×16; two scales 2×4×6; two nostrils 2×2×4 | procedural |
| `jaw` | 12×4×16 | (0, 4, -8) |
| `neck` (drawn 5 times) and tail (drawn 12 times) | 10×10×10; scale 2×4×6 | procedural chain |
| `body` | 24×24×64; three spine scales 2×6×12 at z -10, 10, 30 | (0, 4, 8) |
| `left_wing` / `right_wing` | bone 56×8×8; membrane 56×0×56 | (∓12, 5, 2) |
| `*_wing_tip` | bone 56×4×4; membrane 56×0×56 | (∓56, 0, 0) |
| front legs | leg 8×24×8; tip 6×24×6; foot 8×4×16 | (∓12, 20, 2) |
| rear legs | leg 16×32×16; tip 12×32×12; foot 18×6×24 | (∓16, 16, 42) |

The harness, on its own sheet `seal_harness.png` (128×64, Box UV, 1/16 texel, no mixels), drawn by a render layer that
copies the vanilla parts' poses:

| Part | Parent | Boxes (w×h×d px) | Placement |
| --- | --- | --- | --- |
| `collar` | body | ring of four bars around the 10×10 neck base: top and bottom 14×2×4, sides 2×10×4; lens 4×4×1 on the top bar (glow) | body front, z -20 |
| `seal_plate_1..3` | body | each two halves 5×2×8 either side of the spine scale; one lens 2×1×2 per half (glow) | y -2, at z 2, 20, 38 |
| `wing_cuff` (×2) | each wing bone | 6×10×10 enclosing the 8×8 bone; chain eye 2×3×2 below | x -32 along the bone |
| `bridle` | head | band 18×2×4 over the skull; two cheek straps 1×10×4; brow lens 4×2×1 (glow) | z -6 |
| `plumb` | last tail segment | 12×12×8 chrome block; violet face 8×8×1 at its end (glow) | tail tip |

**Palette (Act 8: enamel white, chrome, deep-space violet, CelesTech optics):** enamel #e9e5da with shade #bdb6a6;
chrome #c3cad2, #7b8592; violet glass #3b2a6b; the lenses Resonance blue-white #cfe6ff. Vanilla's black scales and
violet eyes stay. **Glow layer** (`seal_harness_glow.png`): the collar lens, the six plate lenses, the brow lens and the
plumb's face; vanilla's eye layer as is. A lens's brightness rises with synced state during tells (plates during
Flood and Starfall, plumb during Plumb).

**Torn membranes:** two copies of `dragon.png` with only membrane pixels cut: stage 1 has three 6×6 holes per
membrane, stage 2 a ragged trailing edge 12 px deep. Each wing binds its own stage, so a torn wing shows on one side.

**Tail curl:** the tail chain stays procedural; a synced `TAIL_POSE` (0 to 1) adds a lift to segments 6 to 12 so
the plumb rises over its back for the Plumb tell.

**Hurtboxes, multipart: yes, vanilla's own** (`EnderDragonPart`): one entity already moves a 16-block flier well.
Two changes so hits match the drawing: the wing parts widen from 4×2 to 6×2 and move out under the cuffs, so an arrow
or harpoon that visibly strikes the inner wing lands; and vanilla's "every part but the head takes a quarter" rule
goes, replaced by head ×1.5, body, neck and wings ×1.0, tail ×0.6.

```
                 ___________________ wing (cuff *)
   bridle  collar \         *       \
  [head]=o==o==o=[#|plate|plate|plate]=o=o=o=o=o=o=o=o=[plumb]
     jaw          /  legs       legs \
                 ¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯¯
```

## Animations

Fight state rides vanilla's own synced `DATA_PHASE`: our phases are registered as new `EnderDragonPhase`s, so every
client knows "Tethered", "Grounded" or "Flood" at the same tick. Stage (1 to 3), tether count, `TAIL_POSE` and the
haul meter ride a small `DragonFightSync` payload. Poses are vanilla `AnimationDefinition`s (built with `Keys.java`)
started by entity events from 70, through a mixin on `EnderDragon.handleEntityEvent`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| coiled | phase Coiled | loop 80 | wings folded flat, head on the portal rim, plates pulse |
| wake | event 70 | 100 | uncoils, wings open to full, head up -40° X, jaw 35° |
| bolt_inhale | event 71 | 30 + 6 | head down 25°, jaw opens 30°, mouth lens on; recoil on fire |
| stoop | event 72 | 40 + 20 | wings sweep back 50° (tuck), head forward; flare at pull-up |
| wingbeat | event 73 | 20 + 10 | wings up +60° Z, then down -40° in 4 ticks |
| thrash | event 74 | 20 + 6 | head rears -50° X, jaw wide, wings flare, cuffs shake |
| chain_whip | event 75 | 30 + 10 | root rolls 35° to the banking side, the latched wing low |
| crash | phase Crash | 30 | wings splay, legs reach forward, body pitches nose-up 20° |
| grounded | phase Grounded | loop 40 | belly low, wings spread flat under the chains, tail sways |
| plumb | event 76 | 30 + 8 | `TAIL_POSE` 0 to 1 over 30; slam down in 8 |
| snap | event 77 | 12 + 4 | head back 20°, jaw 40°; strike forward 4 px |
| coil_spin | event 78 | 30 + 20 | crouch 4 px, tail rigid; root yaws 360° in 20 |
| break_free | event 79 | 30 | plates flare, roar, wings beat once hard |
| flood | phase Flood | 60 + 90 | rears on hind legs, neck sweeps 270° at 60° a second |
| star_call | event 80 | 40 | head to the sky -70° X, jaw wide, every lens to full |
| sky_break | phase SkyBreak | 200 | climbs, butts the lattice twice, hangs, roars |
| blink (Dissonant) | event 81 | 25 | scale 1 to 0.9 with violet motes; reappears at full |
| last_haul | phase LastHaul | loop 20 | wings beating fast, claws raking at the crack |
| death | vanilla | 200 | vanilla beams; plates and collar fly off in the last 40 |

## Attacks

Damage is a share of an on-band level-72 player's health (fixed numbers, not a share of the victim's own pool).
The dragon takes ×0.3 from everything while airborne or perched, ×1.0 while Grounded. **Health:** vanilla's 200 at
level 72 (×22.8) is about 4,550 solo and 14,800 for four (×3.25), the first playtest's starting value; the budget is
about 30% of the damage dealt while airborne and 70% in grounded windows. Director rules for every phase:
at most two attacks in tell at once; nothing timed to land on one player within 20 ticks of another hit (the later
waits); 30 ticks of grace from new attacks after any knockback; no passive contact damage (vanilla's head bite and
wing shove on contact are removed: only an attack in progress hurts); every tell has a positional sound.

**The haul.** Stand on a winch's platform and use an empty hand to fire its harpoon along your look: 3 blocks a tick,
slight drop, 56-block range, a chain trailing it. At its usual 40 blocks the dragon moves about 6 blocks in flight
time: lead it by its own length. A miss reloads in 80 ticks.
- **Latch:** a harpoon touching any part latches. A chain lasts 300 ticks (P2: 240, P3: 200), then it tears free with
  a `chain_snap` and the winch reloads in 160.
- **Tethered (one chain):** speed ×0.6, can't climb above y 100, its circle becomes an arc 40 blocks from the winch.
  Wingbeat, Thrash and (P2) Chain Whip unlock.
- **Haul meter** (a second boss bar, white, "Haul", shown while a chain is latched): +0.5 a tick per player holding a
  latched winch's crank (two handles a winch). With one chain it stops at 50: one chain drags it low, two bring it down.
  Two chains and one cranker each fill it in 100 ticks, less what Thrash takes back.
- **Create drive:** a shaft turning at 128 RPM or more into the drum's back face counts as one cranker. A Thrash
  throws its clutch (it counts as released), so a prepared group frees a pair of hands.
  **Built 2026-12-13 (Ian: build the 3×3×3 winch with a Create shaft input now, #3485; not compiled):** the winch
  stands 3 by 3 and 3 tall, made of `seal_winch` blocks in four parts (frame, drum, crank, launcher); a hand on any of
  them is a hand on the winch. The shaft stands against the middle of the back face (the side away from the portal,
  one block up), its axis into the face. It is one of the winch's two hands, never a third. A thrown clutch stays out
  for 100 ticks. The winches stand from the first wake, 38 blocks out on the four compass points, so the drive is laid
  after a first attempt or measured out beforehand.
- **Crash (haul 100):** chains converge on a point midway between the two winches, pulled 10 blocks toward the portal
  so it never lands on a winch; its shadow (the drawn footprint, 15×6 blocks) shows there 30 ticks ahead. Anyone in
  the footprint at impact takes 25%.
- **Grounded:** 200 ticks (P2: 160, P3: 140), wings pinned under the chains. Each wing's membrane has 6% of the
  dragon's health of its own; emptying it tears the wing a stage (two stages): a torn stage adds 20 ticks to later
  grounded windows and slows its flight 15%. Wing damage still counts against its health.
- **Break free:** plates flare and it roars for 30 ticks (`break_free`), then a takeoff beat shoves everyone within 8
  blocks out 6 blocks for 8%; chains snap and winches reload in 100.

**Phase one (100% to 55%): the keystone.** Holding pattern: a circle of radius 44 at y 95, one lap in 600 ticks. It
picks an attack every 80 to 120 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Breath bolt | head drops, jaw opens, mouth glows violet; `bolt_inhale` hiss audible at 64 blocks; 30 | a slow bolt (1.2 blocks a tick) at where you stood when the tell ended; bursts into a breath pool, radius 3, 100 ticks | sidestep once it fires (it needs 15+ ticks to cross 20 blocks); stay out of pools | 15%; pool 5% per 10 ticks |
| Stoop | climbs to y 110 with a falling screech; its shadow, the drawn 15×6 footprint pointing the dive line, appears under the target; 40 | dives along the shadow and pulls up; everyone in the footprint is hit and thrown 6 blocks | step 3 blocks sideways out of the shadow (two seconds of walking for one) | 30% |
| Wingbeat | within 20 blocks of a player, or tethered: wings lift to full height, a hollow `wingbeat_windup` whump, dust lifts in the cone; 20 | a 90° cone 16 blocks deep ahead of its chest: shoves 8 blocks and knocks gliders out of their glide | get behind it, outside the cone, or behind a winch or pillar | 6% |
| Thrash (tethered) | rears and roars (`thrash_roar`); each latched chain glows violet-red and creaks; 20 | each winch whose crank is held loses 25 haul and its crankers are jerked 2 blocks toward it; a released winch loses 8 | let go on the roar, take the crank again after | 4% to a held cranker |
| Plumb and snap (grounded) | Plumb: tail curls over its back, plumb glows, chain rattle (`plumb_lift`), a circle of radius 4 drawn under it; 30. Snap: head pulls back, jaw opens; 12 | Plumb slams the circle; Snap bites a 3×3×3 box 4 blocks ahead of the head | leave the circle; don't stand in front of the head, work the flanks and wings | 25%; 18% |

**Transition (55%): the Sky Breaks** (200 ticks, it takes no damage; see The memorable moment). Six pillars fall and
become ridges; the sky stays cracked for the rest of the fight.

**Phase two (55% to 0): the crack.** Holding pattern radius 40 at y 90; an attack every 70 to 100 ticks; Thrash every
50 ticks while tethered. Breath bolt carries over.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Trailing stoop | as Stoop, and the shadow's edge drips violet; 40 | as Stoop, and the dive leaves a breath trail 3 wide for 100 ticks | as Stoop; don't step back into the trail | 30%; trail 5% per 10 ticks |
| Starfall call | hangs in the air (or rears where it lies), head to the crack, every lens flares, `star_call`; 40. Then per target a streak in the sky and a blue-white ring, radius 3, at that player's feet; 50 | two stars (four players) land in their rings and leave hot craters for 200 ticks; a star whose ring holds the grounded dragon hits it for 4% of its health and adds 40 ticks to the window | step out of your ring. Mastery: stand by the pinned dragon so your star lands on it, then step out | 30%; crater 4% per 10 ticks |
| Chain whip (tethered) | banks hard to one side (35° roll, the latched wing dips), chain glows violet and rattles; 30 | the taut chain sweeps 45° along the ground the way it banks, chest high (2.5 blocks), pivoting at the winch; shoves 4 | the winch end is the pivot, so crankers are safe; everyone else gets onto the side it banks away from | 20% |
| Seal Flood (perch, every 50 s) | lands on the portal, rears onto its hind legs, every lens glows, a long `flood_inhale`; wisps mark where the sweep starts and which way it turns; 60 | a breath wall 3 tall sweeps 270° at 60° a second out to 40 blocks. The quarter behind its tail is never swept, and pools there evaporate as the tell starts | get behind a ridge or a winch, or into the tail quarter. Players late in the sweep have up to 150 ticks | 8% per 10 ticks inside |
| Coil (grounded; Plumb and Snap stay) | crouches, tail goes rigid and low, ground rumble (`coil_rumble`); 30 | spins once in 20 ticks; the tail sweeps a ring from 4 to 12 blocks out | hug its body inside 4 blocks or stand beyond 12 | 22%, shove 5 |

**The Last Haul (5%).** It cannot die in the air: damage that would take it below 5% while airborne stops there. At
5%, wherever it is, it breaks free (30-tick tell), climbs to the crack and claws at it to get out through the Seal. A
600-tick countdown shows on the Haul bar. All four winches reload at once, chains last until it is down, there is no
Thrash, and it spits a Breath bolt at a cranker every 60 ticks. Haul to 100 and it crashes, grounded until it dies,
taking ×1.5. If the countdown runs out it tears every chain, falls back into the arena at 20% and phase two resumes:
a second chance, never a wipe.

## The memorable moment

**The Sky Breaks, at 55%.** Every chain snaps at once. The dragon climbs straight up to the Seal's underside and
butts it twice; the lattice over the whole End cracks with a sound like a frozen lake (`seal_crack`, heard
everywhere in the dimension). Through the crack come the first stars of the Second Starfall: six, 20 ticks apart,
each aimed at one of the six pillars without a winch. Each pillar's fall is drawn on the floor 80 ticks ahead, a line
of blue-white sparks 5 wide and as long as the pillar, laid so the six fall outward and fan about 60° apart. The
pillar comes down in falling obsidian and becomes a **ridge**, 3 wide, 3 tall and about 24 long: the cover that
phase two's Flood is built around. Anyone under a falling pillar takes 35%; anyone standing on top of a doomed pillar
is caught by the Seal's light (Slow Falling for 60 ticks) as it drops. Then it comes down roaring and phase two starts.
The island looks different from here on, and the sky stays broken.

Built from: a `SealSkyRenderer` (`RenderLevelStageEvent`, after the sky, in the End only) drawing the lattice in three
states (whole, cracked, gone) from the synced stage and the world flag; `FallingStarEntity` (shared with Starfall
craters); a `PillarToppler` that captured each pillar's blocks at first wake, plays the fall with falling-block
visuals and places the ridge from a template. The kill ends it: in the dragon's last 40 death ticks its plates tear
loose, the cracked lattice shatters and drifts away, and the End sky shows stars for the first time.

**The Last Haul** is the second beat: the whole group on the cranks while it claws at the sky, which is how the
fight ends nearly every time.

## Difficulty and fairness

**A first attempt.** Four players on band, new to it. Harpoons miss for the first minute (nobody leads enough); the
first chain tears free before the second latches; crankers hold through roars and get jerked and lose haul. Most
groups land two hauls in phase one and take Stoops while watching the dragon instead of the ground. The Sky Breaks
startles but rarely kills. Phase two is where they wipe, around 30%: a Flood catches two people in the open, a Chain
Whip clips the runner crossing the chain line, and a star ring lands on a breath pool. About 6 minutes in.

**Mastery.** Roles settle: two harpooners who latch within 3 seconds of each other, two crankers who let go on every
roar, swaps when one is hit. Wings get torn early for longer windows. Stars get baited onto the pinned dragon. A
practised group does phase one in three hauls and phase two in four plus the Last Haul, about 4:00, each player
drinking under one flask.

**Why each death is yours.** Every tell is at least 20 ticks for hits up to 10%, 30 for hits up to 25%, 40 for 30%,
80 for the one 35% (a falling pillar, once per fight). No single hit is above 35%, nothing stacks past 60% on one
player inside 20 ticks, nothing hurts without an attack in progress, and every attack has a positional sound, so the
Stoop from behind is heard and its shadow is seen before it arrives. The same tell always means the same attack; the
shadow is the hitbox. Cranking never locks you in: letting go is instant.

**The hardest combination:** phase two, tethered, a Chain Whip during a Starfall call with a breath trail down the
middle. The way out: the chain pivots at the winch, so the winch end is always safe from the whip, and the director
never rings a star within the whip's sweep while it is in tell; step toward the winch along the chain and out of
your ring in the same move. For Flood plus pools: the tail quarter is always clear and every spot on the floor is
within 12 blocks of a ridge or a winch after the Sky Breaks.

**Group size.** Solo: one chain grounds it (cranks fill at 0.8 a tick), Thrash every 100 ticks, one star per call,
and the health multiplier makes it about a third of the four-player pool. Eight: still two chains, haul target 160,
three stars per call, two Breath bolts at once at different players.

## Adds

None, by design: the chains are the second job. Endermen are cleared from the arena at the wake and kept out.

## Resonance modes

**Dissonant: phase three at 25%, Unbound.** A 100-tick scene: it rips off its collar and plates and they fall
burning into the floor. From here, harpoons latch only on the wing cuffs (aim for the wings), chains last 200 ticks,
the haul target is 140 (all four hands, or Create drives) and Grounded lasts 140. New attacks, with the phase-two set:

| Attack | Tell (ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Blink | its body bursts into violet motes with a high `blink` chime while a mote silhouette of it forms at the destination; 25 | teleports to the silhouette (inside the cylinder, never within 8 blocks of a player) and starts a Stoop at once | watch the silhouette, then the shadow (still 40) | 0 (Stoop 30%) |
| Undertow pools | pools hum low and swirl inward | breath pools pull players within 4 blocks toward their center at 0.08 blocks a tick | walk out at an angle; sprinting beats it | 5% per 10 ticks |
| Double stoop | as Stoop, a second shadow appears behind the first | a second dive 30 ticks after the first, along a crossing line | step out of both footprints, which never cover the same spot | 30% each |

**Dissonant-only drop: Anchorline**, a Tinkers modifier for bows, crossbows and thrown blades. A hit on an airborne
target hooks a short chain that pulls it 0.5 blocks a tick toward the ground for 20 ticks (phantoms, the Orrery's
planets, blazes, ghasts). Its one role: grounding fliers. Once per Dissonant kill.

**Hollow: it guards a winch.** Harpoon it twice from the same winch and it learns that winch: its circle bends to
stay 48 blocks from it, and its next Breath bolt or Flood is aimed at it, scorching it with violet frost so it can't
fire for 300 ticks. One winch is guarded at a time (the latest to reach two latches). Answer: rotate winches. Hollow
also makes the curtain solid until the fight ends.

## Drops

| Drop | First kill | Repeat (respawn ritual) |
| --- | --- | --- |
| **Seal Shard** (core): Hardmode; sets `boss/ender_dragon`, starts the Second Starfall, and is the key part of the fifth accessory harness (the Seal Harness: the shard, 2 membrane, 3 leather and 2 enderite; used once, it opens one accessory slot for good, #3455) | one per player in the fight | one |
| **Dragon membrane** (Tinkers armor material, maille only: the lining of a worn piece) | 4, +1 per torn wing stage (up to 8) | 2, +1 per stage |
| **The Perch Crystal** (the trophy ladder's focus crystal, #2984), for a fighter trained in summoning | one | 10% |
| **The Seal Plumb** (second trophy; Ian, 2026-12-13, #3485): a hammer head in the tail plumb's shape (`exile_tinkers:seal_plumb`, trait Smash), for a fighter trained in melee | one | 10% |
| Dragon egg (vanilla trophy) | one | none (vanilla) |
| Apotheosis gems (level 72) | one mythic per player | one epic per player; 25% mythic |
| Coins (diamond beads, named in its own table; Ian, 2026-12-13: "beads are correct", #3485) | 6 diamond beads per player | 2 diamond beads per player |
| Anchorline (Dissonant only) | one | one |

**Dragon membrane's trait: Wingbeat.** While gliding, jump once to beat: up 6 blocks and 2 forward; regained on
landing. It works from any worn piece lined with membrane, whatever the wings are. The Orrery Gimbal's wings only glide; this one climbs. Dragon's breath is still bottled from pools (vanilla).
Vanilla's 12,000 XP is suppressed (Exile Core gives character XP on boss kills), and vanilla's gateway still opens to
the outer End on each kill.

## Sound

| Event | What it's like |
| --- | --- |
| `boss.ender_dragon.wake` | vanilla growl pitched down, chains settling, plates ringing like struck enamel |
| `.bolt_inhale` | a long hiss drawn in through teeth, rising |
| `.stoop_screech` | a falling scream that drops in pitch over 40 ticks, positional |
| `.wingbeat_windup` | one hollow whump, like a sail filling |
| `.harpoon_fire` / `.chain_latch` | a crossbow thunk with chain paying out; a heavy iron clank on the latch |
| `.chain_strain` / `.chain_snap` | a creak rising under tension; a whip-crack and links scattering |
| `.winch_crank` | a ratchet clicking, faster with two hands |
| `.thrash_roar` | vanilla growl, louder, with the chain shrieking |
| `.crash` | a long scrape and a ground-shaking thud |
| `.plumb_lift` / `.plumb_slam` | chain rattle climbing; a deep anvil hit |
| `.coil_rumble` | ground rumble, scales grinding |
| `.flood_inhale` | three seconds of breath drawn in, the plates humming up |
| `.star_call` / `.star_fall` / `.star_impact` | a bell-like call; a rising whistle from above; a glassy boom |
| `.seal_crack` | ice cracking over a lake, heard everywhere in the End |
| `.pillar_topple` | stone groaning, then rolling thunder |
| `.blink` | a high chime and a pop, like an ender pearl played slow |
| `.last_haul` | its wings beating hard and claws on glass, looping |
| `.seal_shatter` | the whole lattice breaking, falling chimes for 3 seconds |

## Build plan

Keep the vanilla entity and drive it, rather than replace it. All in `boss/dragon/`:
- `SealDragonFight`: the fight's server state for the End (stage, winch positions, chains, haul, director, guarded
  winch, pillar templates), saved in a `SavedData` in the End level; hooked from an `EndDragonFightMixin` (tick, wake,
  kill, respawn ritual, reset). Its death path sets `boss/ender_dragon` through `FoundryData`, calls
  `Resonance.bossFell`, rolls `exile_frontier:entities/ender_dragon` and fires the Second Starfall hook.
- `DragonPhases`: an access transformer on `EnderDragonPhase.create` registers our `DragonPhaseInstance`s (Coiled,
  SealHolding, SealStoop, Tethered, Crash, Grounded, BreakFree, SkyBreak, Flood, LastHaul, Blink). Vanilla's
  holding-pattern transitions are redirected into ours; vanilla's strafe, landing and charge phases go unused.
- `EnderDragonMixin`: damage rule and air floor, crystal healing off, passive contact damage off, wider wing parts, XP
  off, entity events 70-81, wall-breaking limited to logged blocks.
- `SealWinchBlock` / `SealWinchBlockEntity` (crank holders, reload, latch); `compat/CreateWinchDrive`, loaded only
  with Create (Frontier has no Create dependency today; compile-only). As built: `SealWinchBlock` has no block entity
  (the fight keeps the winch's state) and a `part` state for the 27 blocks; the drive is `DragonSeal.driven`, which
  reads the shaft's speed through Exile Core's `KineticSpeed`, so Frontier still names no Create class.
- `HarpoonEntity`, `ChainTether` (winch to dragon part: length, life, tension) and a client `TetherRenderer` (chain
  links drawn like a lead).
- `BreathBoltProjectile` (the Breath bolt: its own `BossShot`, `breath_bolt`, a violet knot of breath with a pale
  core trailing frost; never vanilla's dragon fireball, #2065).
- `FallingStarEntity` (the shared FallingStar primitive, README; this plan first called it `StarShardEntity`), `PillarToppler`, `HaulBar` (the second boss bar), `DragonFightSync` payload.
- Client: `SealDragonRenderer`, registered for `EntityType.ENDER_DRAGON`, with a typed `SealDragonModel` (vanilla's
  boxes copied as a `HierarchicalModel` for head, jaw, body, wings and legs; neck and tail drawn as vanilla's
  procedural chain), `SealHarnessLayer`, `SealDragonAnimations` (Keys.java), `SealSkyRenderer`.
- Data: sounds, lang, loot table, `#minecraft:dragon_immune` (+ winch), the five textures; the bestiary entry
  `exile-core/.../data/minecraft/exile/bestiary/ender_dragon.json` and its lore line ("heals from the crystals") need
  rewriting to the winches (stages, weaknesses "grounded" and "head", resistances "fire" and "bed blasts").

**Shared boss primitives** (should live in `boss/` for every boss, not in this class): a **telegraph** set (ring,
line, cone and footprint-shadow shapes with a tick countdown; the Regent's wave and the Orrery's spark ring are
hand-rolled versions); an **attack director** (at most two tells, the 20-tick landing spacing, the 30-tick knockback
grace); the **arena** (leash cylinder, refusal of outside damage, wipe reset, Hollow curtain); a **placed-block
ledger** (crumble timers, dissolve on hazards); a **tether** (block to entity chain with life and tension: the Siege
Loom and the Anchorline modifier want it); **phases on a vanilla entity** (synced phase plus a stage payload, shared
with the Warden and Wither reworks); a **Hollow counter tracker** (per-player or per-object counts, as the Orrery's
`stillFor` does by hand); a **second boss bar** for meters; a **health floor** that hands off to a scripted finale;
and **arena template capture and restore**.

**GameTests** (an End-like test structure: an obsidian ring, four winches, a spawned dragon with a stub fight
center): two latches and haul 100 enter Grounded, one latch stops at 50; air ×0.3, grounded ×1.0, bed blast 0; a held
crank loses 25 on Thrash and a released one 8; 55% runs the Sky Breaks and leaves six ridges, none on a winch, within
300 ticks; a player outside radius 64 is never targeted and their arrows are refused; a wipe restores health,
pillars and sky; a placed block dissolves after 40 ticks in a pool; the Flood's tail quarter holds no pool at tell
start; health floors at 5% in the air and the Last Haul's timeout returns it at 20%; Dissonant enters phase three at
25% and Hollow guards a winch used twice; the kill sets the flag, locks Resonance and drops no XP orbs.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Entity: vanilla's, driven by mixins and an access transformer.
- Respawn mid-fight: on the End platform.
- Create on winches: a shaft at 128 RPM or more counts as one cranker.

The questions as the planning pass left them:

1. **Vanilla entity or our own?** (a) Keep `minecraft:ender_dragon` and drive it with mixins and an access
   transformer (recommended: gateways, egg, ritual, advancements and other mods keep working; the cost is mixins into
   `EnderDragon`, `EndDragonFight` and the phase registry). (b) Cancel the vanilla spawn and register our own dragon:
   cleaner code, but we rebuild the gateway, egg and ritual and break vanilla advancements.
2. **Respawning in the End while the fight is live.** (a) On the obsidian landing platform (recommended: a group
   that loses one player keeps fighting; a wipe still resets). (b) Vanilla: at your bed in the Overworld, a
   stronghold trip per death, which makes the "lose the first attempt" plan slow to retry.
3. **Create drives on the winches.** (a) A shaft counts as one cranker (recommended: prep pays off, Create matters in
   the End). (b) Hands only, so the haul stays a pure group job. (c) No cap: a fully driven winch hauls alone, which
   turns the verb into a build.
