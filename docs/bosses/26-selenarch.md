# The Selenarch, Weightless Juggernaut

**Rung / act / level band:** rung 9, Act 9 (Orbital Age), the act's closing boss. Levels 80 to 88 (monster level 84),
fought after the three hangar engines. **Fight:** 4 to 5 minutes, 3 phases (Dissonant adds a fourth). **Status:** new
(2026-12-05). Ian asked that "each age should have its own boss". Act 9's three war engines are fought on the ground,
so by his card the Orbital Age gets a boss on the Moon that closes the act. The engines stay as the act's hangar
fights, and their cores now build the Stellar Cannon ([ages.md](ages.md)).
**Signature verb:** drive it over the edge. Its plates turn every blow aside, but under the Moon's gravity this
colossus weighs little. Push it while it is light (in the air, or skidding out of a charge) and send it off the
plateau's edge. Each long fall breaks a plate.

**Lever (a condition, #1130):** a fall of 12 blocks or more off the arena's edge (the Lip, below) breaks a plate and
deals the fall's damage. Anything that moves it counts, whatever the source: a heavy hit's knockback (doubled
while it is light), an explosion, a Create piston or a deployer-driven ram, a thruster sled (Rocketnautics thrusters on
a cart), a gun's recoil round, a gravity or push spell, a servant's charge. It never asks
what moved it. **Light** has one fixed rule: it is in the air, or within 20 ticks of the end of a charge (its hooves
skid and throw sparks of glassy dust). **Braced** (hooves dug in, head low, at every other time) it takes a fifth of any
push.

## Who it is

The Starwatch read the sky off horn. They kept a flock whose horns grew a ring each orbit of the Moon, and read
calendars and star charts in the rings. When the order built its Moon observatory it sealed one ram in the dome's barn
to keep the count up there, and then the order fell and nobody came back for it. The Second Starfall put a fresh star
into the crater under the dome. The ram, long dead of the vacuum by any right, drank from it and grew. Now it stands
nine blocks at the shoulder, its horns ringed with every orbit since, and it will not let the star go. Ledger margin:
"It is light up here. So are you. Make it fall farther."

## Summon and arena

- **Where.** The Starwatch observatory in the Moon's Highlands. It is the same structure as the Astronomer's island in
  the End, placed again on the Moon ([acts 5-9 in full](../inspiration/2026-11-29-acts-5-9-in-full.md)), standing on
  the Shelf: a basalt mesa above a fresh crater. The Lodestar fragment glows at the bottom of the crater, under the
  observatory's ruined dome.
- **The call.** The Selenarch scents air as a wolf scents blood (it has had none for a thousand orbits). An **Air
  Lure** is a sealed canister of breathable air from a life-support line (Act 9's signature), with a prometheum valve
  and a horn-ring chime. Opened on the observatory's tether stone at the Shelf's centre, it hisses out a plume that
  shows white against the black sky. The ram climbs out of the crater over 120 ticks, its horns rising over the edge
  first. A summoner takes its own act's materials (README § Acts).
- **The Shelf.** A flat basalt mesa 56 blocks across, with the observatory's dome ruins at its north end (half a
  dome, 14 blocks high, the great telescope hanging off its gimbal). The Shelf's rim is **the Lip**: a crumbling edge
  with a 36-block drop to the crater floor on three sides, and the dome on the fourth. Inside the Lip stand six
  basalt **tors** (3x3, 4 to 6 high), the only cover.
- **The fall and the return.** Pushed over the Lip, the ram falls slowly. Under the Moon's gravity the 36 blocks take
  about six seconds, long enough for the whole group to watch it turn over. It lands with a plate breaking, lies
  stunned for 40 ticks, then makes **the Return**: one huge leap back up, its landing spot on the Shelf marked
  60 ticks ahead (below). Players who fall off the Lip float down just as slowly and climb the crater's switchback
  stair or rise on a jetpack. They are not killed: the Moon's low gravity is the arena's mercy.
- **Arena rule and anti-cheese.**
  - *Leash:* it never leaves the Shelf and the crater under it. Dragged away, it climbs home and heals 1% a second
    (the shared rule).
  - *Pillaring:* it rears and butts any tower over 4 blocks high down to its base (placed blocks only), and a player
    on top counts as light: the blow throws them toward the Lip.
  - *Placed blocks:* blocks placed on the Shelf mid-fight are **fight blocks**. A charge goes through them, and they
    crumble to regolith 400 ticks after placement. A wall of blocks along the Lip does not stop a push: the Lip is
    held by the tors and the dome alone.
  - *Creativity is allowed:* a piston bank, a thruster sled or a recoil gun hauled up and set behind a tor is the
    lever used at its honest cost (#1130). The ram learns (Hollow, below).
  - *Digging:* the Shelf is basalt the fight protects (`FightBlocks` restores any hole), so it can't be dug out.
- **Reset.** No player on the Shelf or in the crater for 300 ticks: it goes back down to the star and heals to full,
  and broken plates regrow. The Air Lure is spent and you make another.
- **Hollow** seals the Shelf: a pale dust curtain at the Lip that lets the ram fall through and nothing else.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** Its charges and butts break placed blocks
(the rule above). The Shelf is basalt the fight protects, and the tors and dome, which hold the Lip, are never
touched. **At rest** it stands as a statue on the crater floor by the Lodestar, dust sloughing off it. **In the
fight** each step throws up regolith dust that hangs in the low gravity for 40 ticks, so its path reads. Its steps
leave no dents: a dent that held it would take the push off the Lip away.

## Model

**Silhouette in one line:** a colossal lunar ram, nine blocks at the shoulder, in pale anorthosite plates laid like
weathered fleece over grey hide, with two great curled horns of black impact glass ringed with light, and basalt
cloven hooves.

- **Size:** 9 blocks to the shoulder, 12 to the horn tops, 15 long nose to tail. GeckoLib 4.9.5 (README § Building a
  boss's look). It needs many bones: eight fleece plates that break off one at a time, two horn spirals of 14 rings
  each that flare in phase, a jaw, four legs of two bones each that `two_bone` plants on the ground, and a stubby tail.
  It also needs long blended charge and skid clips.
- **Part tree** (pixels at model scale, Box UV, 1/16 texel, cubes only): `root` > `body` (barrel 72x64x150) >
  `plate_1..8` (fleece slabs 40x14x36, staggered over the back and flanks, each with a crack and stump state) >
  `neck` > `head` (brow shield 44x30x18, the ramming face) > `horn_l`, `horn_r` (spirals from `geo_build.py` rings,
  14 segments tapering 16 to 6 px) > `jaw`. Legs: `leg_fl/fr/bl/br` > `shin_*` > `hoof_*` (16x10x18). `tail`.
- **Texture:** one 2048² sheet (the Leviathan's `pack_tight` route). The eight plates share skins in mirrored pairs.
  Palette ramps: `anorthosite` (cream to dove grey, pitted), `hide` (slate to charcoal), `impact_glass` (black to
  deep teal, glossy, `CALM`), `mare_basalt` for the hooves.
- **Glow layer** (`AutoGlowingGeoLayer`): the horn rings, which brighten with every orbit counted: one ring per phase,
  and all of them in the set piece. Also the eyes, two dim lamps.
- **Parts:** Monster Expansion parts on the bones (`PartedBoss`). Each plate is a part with health. A plate breaks only
  in a fall: blows crack it but never take it off. Under a broken plate the hide is a ×1.5 hitzone. The brow shield
  takes ×0.2 and is never broken. Horns take ×0.5 and chip, and the left horn snaps to a stump in phase 3 (Limbs: a
  lost horn ends Horn Hook, below). The legs wound and limp in phase 3, but none breaks off: a stump on a quadruped this
  size would end the charge, and the charge is the verb's window.
- **One entity**, not multipart: one rig carries the plates as parts.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene | 120 | horns over the Lip, then forelegs, then it hauls itself up and shakes dust off in slow arcs |
| `idle_braced` | state BRACED | loop 60 | head low, hooves dug in, breath frosting out of a cracked plate |
| `charge_windup` | event 70 | 30 | rears, front hooves paw twice, horns flare |
| `charge` | state CHARGING | loop 12 | full gallop, low-gravity bounds (feet off the ground half the cycle) |
| `skid` | event 71 | 20 | hooves splay, glassy sparks, body slews: the light window |
| `bound_windup` | event 72 | 40 | crouch, all four legs gather |
| `bound` | state AIRBORNE | var | tucks in the air, turns slowly (low gravity) |
| `land` | event 73 | 16 | four-hoof impact, plates rattle |
| `hook` | event 74 | 22 | head turned, horn swept low in an arc |
| `toss` | event 75 | 28 | scoops a regolith slab on the horns and flings it |
| `fall` | state FALLING | var | flails, turns over, plates flutter |
| `fallen` | event 76 | 40 | on its side on the crater floor, a plate bursts off |
| `return_windup` | event 77 | 60 | gets up, gathers, horns blaze |
| `death` | event 78 | 100 | sinks to its knees, its horn rings go out one by one from the tips, head bows onto the star |

`"ground": {"on": ["hoof_fl", "hoof_fr", "hoof_bl", "hoof_br"]}` on every clip that touches the floor. Effects
(`selenarch.effects.json`) throw bespoke particles: `selenarch:regolith_arc` (dust that falls in clean parabolas,
because there is no air to hold it), `selenarch:glass_spark` (the skid), `selenarch:horn_ring` (a ring of light
peeling off a horn), `selenarch:frost_breath`. No vanilla stand-ins.

## Attacks

Damage is a share of an on-band player's health. Every tell holds at least the rung-9 minimum (16 ticks for a lane,
more for an area). **Knockback** is the danger that runs through the whole fight: almost every blow pushes you toward
the Lip, and that is the verb turned on you. **Crouch to clamp** (suit boots grip): knockback halved, speed halved.

### Phase 1, the Count (100 to 65%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Charge** | 30-tick windup: rears, paws twice, a lane drawn in dust from its feet to the far Lip | Gallops the lane and skids 6 blocks at its end (the light window) | Step out of the lane. Be beside the skid's end and push it, toward the Lip if the lane points there | 30%, heavy knockback |
| **Bound** | 40-tick crouch, its shadow drawn on the Shelf where it will land (a `GroundMark` circle, radius 5) | Leaps in a slow arc, lands, and throws a ring of regolith outward | Leave the circle. While it is in the air it is light: a blast or recoil round in mid-arc carries it | 25% inside, ring 8% |
| **Horn Hook** | 18 ticks: head turns and the horn drops low (a 120° arc mark) | A sweep that throws you along the arc's tangent | Get behind it or inside the arc's root, or clamp | 20%, knockback |
| **Regolith Toss** | 28 ticks: it scoops a slab, and a landing circle shows under its arc | A regolith slab (its own `BossShot`) lands and splashes dust in parabolas | Leave the circle. The dust arcs are drawn and fall where they are drawn | 18% |

At 65% it does **the First Ring**: it stops and roars, one horn ring lights, and the Shelf's two southern tors crack
and slump. The Lip is wider open from then on.

### Phase 2, the Wane (65 to 30%)

It keeps the Charge, Bound and Hook and adds:

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Double Charge** | the dust lane bends at a marked hinge point (both legs drawn at once) | Charges, skids, turns and charges again along the second leg. The skid at the hinge is light too | Stand outside both legs. The hinge skid is the better push: it faces outward | 30% per leg |
| **Plate Shed** | after a fall, the broken plate's fragments fly out in drawn parabolas | Fragments land and stay as low cover (2 high), fight blocks for 600 ticks | Hide behind them from the Bound's ring | 12% if hit |
| **Terminator** | the Moon's light line sweeps across the Shelf over 80 ticks (drawn on the floor) | Shadow side: cold, slow regen. Lit side: heat, and the ram is easier to see. It fights from the shadow side if it can | Fight it on the lit side. Drive it back into the light | none (Core's climate hazard) |

### Phase 3, Perigee (30 to 0%)

It opens with the set piece (below), then fights limping. It takes ×1.5 everywhere a plate is gone. It keeps
everything and adds:

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Stampede** | three dust lanes drawn in a fan, 36 ticks | Charges the three lanes one after another, skidding at each end | The gaps between the lanes stay safe. Three skids are three windows | 30% each |
| **Ring Flare** | its horns blaze for 24 ticks, rings of light shown expanding on the floor | Each lit horn ring throws a ring of light outward at walking pace (one per phase so far) | Step through a ring's dark gap (each has one, drawn), not over it | 15% per ring |

**Combinations keep a way out:** no two lanes cover the same tor's lee, Ring Flare's gaps never line up with a
Charge lane, and the `AttackDirector` caps tells in flight at two.

## The memorable moment

**The Long Fall** (65% and 30%, and every time the group earns it). The first fall comes when the group first
learns to push it in a skid: the ram tips over the Lip and the whole fight stops to watch. It turns slowly over
six seconds against a black sky with the Earth hanging over the crater, a plate tearing loose, and lands on the star
with a shock you feel. Then the Return: it climbs back over the Lip, or leaps from the crater floor straight up in
one vast arc, its landing spot marked on the Shelf 60 ticks ahead.

At 30%, **Perigee**: it climbs the observatory's half dome and stands on the gimbal of the great telescope, horns
blazing with every ring at once. The telescope tips under its weight, a beam of starlight from the Lodestar strikes
the dome, and it launches. It comes down across the whole Shelf in a single Bound whose shadow covers a third of the
mesa (80-tick tell). The landing breaks the Shelf's centre into a shallow bowl that tilts toward the Lip. From then
on everything in the bowl slides slowly outward, the ram included, and that makes the last pushes easier for a group
that stays out of the bowl itself.

## Difficulty and fairness

- **First attempt:** the group fights it like a damage race and loses. Blows on the plates do a fifth, and it throws
  them off the Lip more than they throw it. Most deaths come from the Bound's landing or from being knocked off
  during a Charge and getting caught by the Return on the way back up.
- **Mastery:** someone always sits beside the skid's end, the group fights with its back to the tors, not the Lip, and
  the ram falls four or five times in a fight. A skilled group finishes in under four minutes.
- **Why each death is yours:** every push on you comes from a drawn blow. Falling off never kills, and the Return's
  landing is marked for 60 ticks.
- **The hardest combination:** a Stampede during the Terminator, with the bowl tilting. The way out is the gap
  between lanes two and three: the director keeps it on the lit side.
- **Scaling:** health ×(1 + 0.75(n − 1)). Solo, the skid lasts 30 ticks, not 20. With eight players, the Stampede
  has four lanes.

## Finisher

**Hoof-Pinned** ([finishers.md](finishers.md)): it rears over the spent player and brings a forehoof down on them,
then grinds. Its verb frees them: any push that moves it (a blast, a recoil round, a piston) lifts the hoof and
skids it off.

## Adds

None. The Moon is empty, and the fight is the ram, the edge and the group. Regolith mites (the Moon's critter) scatter
from its landings as ambient life and do no harm.

## Resonance modes

- **Dissonant: Zenith** (a fourth phase at 15%). It stops coming back by the stair. Every Return is a Bound from the
  crater floor, and it lands twice (a bounce with a second marked circle). One plate regrows each time it climbs the
  dome. **Modifier drop:** *Moonstep*, an armour modifier: your knockback taken is halved while you are in the air.
- **Hollow counter:** "Push it toward the same edge twice and it braces facing that edge." After two falls over the
  same third of the Lip, it skids sideways there (its light window turns parallel to the edge), so the group has to
  work all three sides.

## Drops

- **Core: the Lodestar.** The star fragment it guarded, cut free when it falls. It opens Act 10: it points like a
  compass at the four Reach stars (the act's opening), and its first use writes the Reaches onto the Ledger's sky map.
  One per player present at the first kill (#566).
- **Material: Moonhorn**, a Tinkers head and armour plating. Its one role is **Unmoored**: a hit on anything off
  the ground (leaping, flying, knocked aloft, falling) strikes half again as hard. That is the fight's lesson, that a
  thing is weakest when it has no footing. It is not Heavyweight's *Wrecking* (the shove and wall impact), gravitite's
  *Uplift* (the launch) or Galebrass's *Ballast*: gravitite throws a target up and Moonhorn punishes it there, so the
  two combine without colliding. It is the boss's material, separate from Act 9's core material (tungsten, carbide),
  and its row is in [material-roles.md](../progression/material-roles.md).
- **Trophy:** a ringed horn (wall mount). Its rings are the Starwatch's calendar, readable on the Ledger's sky page.
- **Relic** (`RELICS` in `gen_gun_forms.py`): **Rimshot**, a muzzle whose rounds throw the target back twice as far
  in low gravity. Flavour: "Make it fall farther."
- **Gems and beads** as the act's band (15 to 30 topaz beads, named in her table). Repeat kills drop Moonhorn and gems, and no second Lodestar.

## Sound

`selenarch.rise` (stone grinding under hooves, a low bleat pitched down two octaves), `selenarch.charge` (hooves
through a suit's helmet: felt more than heard), `selenarch.skid` (a glassy scrape), `selenarch.fall` (a long
fading groan), `selenarch.land` (a dull, airless thud), `selenarch.ring` (a horn ring lighting: a soft chime),
`selenarch.death` (the rings going out, one note each). There is no air on the Moon, so every sound is what the suit
carries through the ground. Its sounds are muffled and low-passed, and that is part of the place.

## Build plan

- `boss/selenarch/SelenarchEntity` (`FrontierBoss`, `PartedBoss`), `SelenarchCharge` (lane, skid, light window),
  `SelenarchFall` (fall detection off the Lip, plate break, Return), `SelenarchAttacks`. Keep each class under 600
  lines.
- **Light and push** is a small common rule: `boss/Heft` (light or braced, push multiplier, last pusher). It is the
  verb's whole lever and the first consumer. Make it shared if a second boss needs it.
- **Reused:** `BossArena` (leash, Hollow seal), `GroundMark` lanes and circles, `AttackDirector`, `FightBlocks`
  (Shelf restore, shed plates), `BossShot` (regolith slab), `BossFinisher`, `BossCombo` for the Double Charge and the
  Stampede.
- **Structure:** the Shelf variant of the Starwatch observatory, placed in the Highlands near the Moon's first
  landing site. Built in #2425: `tools/structures/selenarch_shelf.py` writes `structure/selenarch_shelf.nbt` (83 x 56 x
  83: the 56-block mesa, the 36-block drop, six tors, the half dome with its gimbal and telescope, the star on the
  crater floor, the ledge stair); one copy by `structure_set/selenarch_shelf.json` (a landmark 320 blocks north,
  steered to `#exile_frontier:has_selenarch_shelf`: Rocketnautics' `lunar_highlands`, then `lunar_maria`).
- **Data:** the Reckoning Board row (`boss_ladder/frontier.json`, act 9), the epithet lang key, the ledger rows
  (`bosses.csv`: Air Lure, Lodestar, Moonhorn, trophy), and the act tab: `above_the_sky` ends on its kill, and the
  Act 10 tab opens on the Lodestar. The three engine cores move into the Stellar Cannon's frame recipe.
- **GameTests:** a push while braced moves it a fifth; a push in the skid window moves it fully; a fall of 12 or more
  breaks exactly one plate; the Return's mark is placed 60 ticks ahead (`SelenarchGameTest`); the Hollow brace after
  two same-side falls; a fight block crumbles on its time; a charge runs through fight blocks and nothing else; the
  Terminator's lit and shaded sides; the real Shelf, set down turned, binds, slumps its tors, breaks its bowl and is put
  back (`SelenarchShelfGameTest`).

### Slice 2 defaults (#2425)

Ian can overturn any of these.

- **The fight binds to a Shelf** when the Air Lure is opened within 3 blocks of its tether stone (a lodestone, until
  the tether's own block is drawn, #2426). The Shelf's turn is read from where the gimbal stands, so a rotated jigsaw
  placement needs no saved data. Away from a Shelf, the lure still calls it as in slice 1, without the set pieces.
- **Fight blocks** (any block a player sets inside the fight) crumble to air with regolith dust 20 seconds after they
  are set; a charge or a light skid runs through them, and a lane is never cut short by one. The Shelf's own blocks
  cannot be dug or blown up while it fights (as the Mossback's shrine); the set pieces it breaks itself are put back.
- **Anti-pillar:** a player standing 4 or more blocks over the Shelf on fight blocks is butted: a 1-second rear with
  the tower's foot marked, the tower comes down, and the player is thrown toward the Lip.
- **Hollow's curtain:** in Hollow a player on the top who walks to the Lip is turned back in, with dust where they
  meet it; the seal stands round the whole crater (radius 42), so crater players are not pulled into the cliff.
- **The Terminator:** cold side slows (frost short of freezing damage) and halves healing; warm side makes the ram
  glow; it seeks the shade between blows. The line itself deals no damage.
- **Perigee:** climbs to the gimbal (1.5 s), flares, a starlight beam from the star to its horns, the Bound drawn for
  4 seconds, and the landing breaks a bowl 10 across and 3 deep, deepest 2 blocks lipward; grounded things in it
  slide slowly outward and lipward, the ram too.
- **The First Ring** slumps the two southern tors to their first block. **Zenith:** each Return regrows one broken
  plate.
- **Clips:** `walk` now plays between blows; a placeholder `flare` clip (a rear with the horn rings swelling) plays
  for the Ring Flare and at the gimbal. Art and sound left over: #2426.
- **Bestiary page:** a scholarly account: the Starwatch flock, the horn calendar, the comic note that it "has not
  drawn breath in a thousand orbits and resents yours".

## Open questions

Defaults applied. Ian can overturn any of them.

1. **Moonhorn's role, Unmoored** (more damage to anything off the ground). The first draft's Ram (a shove along your
   line) collided with Heavyweight's Wrecking, so it was changed on 2026-12-05. The alternative is no new material,
   with the Lodestar and gems as the only loot. Default: Unmoored.
2. **Engines before the Selenarch?** Default: no hard gate. The three cores go into the Cannon's frame and the Moon
   needs only the crewed rocket, so a group may fight the ram first (soft gates).
