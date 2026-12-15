# The Wither

**Rung / act / level band:** rung 7 / Act 7 / levels 55-65. **Fight:** 4 minutes, 2 phases (a third in Dissonant).
**Status:** built 2026-12-13 as a layer on vanilla's Wither (#2293; not compiled, not played): `boss/wither/` on
`boss/layer/LayerFight`, DESIGN-CALLS "The Wither's layer". Where this plan says `TheWitherEntity`, read `WitherTithe`;
the redrawn yoke, cage and jaws, the court's textures and the bespoke sounds are art owed.
**Signature verb:** settle the tithe: the Wither brands one of you at a time with a timed debt, and the group
clears it by touching hands (each contact resets its fuse) or banks it at a Tithe Post before it comes due.

## The base: Wither: Reincarnated (Ian, 2026-12-05, by card on #2372)

The rework is built on top of Wither: Reincarnated. That mod already gives the Wither the right bones for this rung: a
first phase that wrecks terrain, a laser, a charge a shield stuns, skulls you can knock back, and undead nearby taken
over. Our fight adds what is ours: the tithe brand and its posts, the Tithe Court and its rules, the leash, the
Collection, the Resonance modes and the pack's drops.

- **Extend it, never copy it.** Wither: Reincarnated is ARR, so none of its code or assets are copied into ours. We
  reach it through its config (`witherreincarnated-common.toml`: which of its attacks run, their numbers), through
  NeoForge events on the vanilla `WitherBoss` it works on, and through mixins on its own goals where a hook is missing.
- **One entity:** the vanilla `WitherBoss` as Wither: Reincarnated runs it. The `TheWitherEntity` in the Build plan
  below is replaced by `WitherTithe`, a server-side layer attached to that entity (data attachment plus event handlers)
  that holds the brands, phases, leash and Collection.
- **Its attacks against ours:** each of its moves is kept, tuned or turned off by config so that the attack table
  below holds. The verb stays the brand. Its moves fill the attack slots where they fit (its laser is the beam slot,
  its shield-stunned charge stays as its own, and its knock-back skulls are the ash skulls). A move that would steal
  the verb, or break the court's rules (terrain wrecking inside the court's protected brick), is turned off or held to
  placed blocks.
- **The look:** our redrawn yoke, cage and jaws are a render layer over its renderer or a renderer registered over
  it, whichever its client code leaves room for. #2293's first step is to read its renderer and goals and list the
  hooks.

The rest of this plan is the fight as designed. Where a section says "ours" for a move Wither: Reincarnated already
has, read it as "its move, tuned".

## Who it is

The star that fell into the Nether did not cool. We caged it in a frame of soul sand and polished steel and set it
in the fortress court, and it gave heat without end, which nothing else here does. The frame wanted holding
together, so the order paid it a tithe: the skull of every artificer who died in the fortresses. It kept count
after we stopped paying, and it collects from whoever stands in the court.

*Ledger margin:* "Three skulls on the frame and it wakes. Do not let one of you carry what it is owed."

## Summon and arena

**Where.** The Tithe Court, a structure piece attached to Better Fortresses' bridges. At least one generates within
1,000 blocks of the Descent's landing (the Ledger's map marks it once a player has seen it); others generate at
about one fortress in six. The court is the only place the Wither can be called.

**How.** Vanilla's summon is kept as players know it: four soul sand in a T and three wither skeleton skulls on
top, placed on the court's dais, where inlaid steel marks the T. The same pattern anywhere else does nothing: the
last skull sits on the sand, and Exile Core's `Cue.want` shows a ghost of the court's dais over it. (Issue #127's
"Wither summon needs Ignitium" line is out of date: Ignitium left with L_Ender's Cataclysm.)

**Shape.** A round court 37 blocks across (radius 18), floored in tithe brick, on a fortress bridge junction over the
Nether's lava sea, open to the cavern above.
- The **dais** at the center: 9 blocks across (radius 4), 1 block high, obsidian with a steel rim.
- The **walls**: nether brick 4 blocks high topped with fence, with four gates (north, east, south, west), each 3
  wide and closed by a soul-fire grate during the fight. You can walk through a grate (4% health and you are out of
  the fight); in Hollow the grates are solid until the fight ends.
- The four **Tithe Posts** on the diagonals (NE, SE, SW, NW), 14 blocks from the center: a 2-block obsidian post
  with a 3×3 soul sand plate at its foot and an empty skull bracket on top.
- The **soul furrows**: four lanes, 3 blocks wide, of soul sand set into the brick from the dais edge to each gate
  (north, east, south, west). Inert until phase two.

**Arena rule and anti-cheese.**
- **Leash:** the Wither stays within 24 blocks of the dais (horizontally) and 20 blocks above the floor. Pulled
  past either, it drops its target, flies home at double speed, heals 1% of its health every 20 ticks until it is
  back, and every brand out is cleared without ripening (no free damage while it is away, no free punishment either).
- **Damage from outside the court is refused.** Arrows, spells and thrown blades that cross the wall line from
  beyond radius 20 burn up at the fence with a soul-fire fizz. You fight it from inside the court or not at all.
- **Placed blocks crumble.** Any block a player places inside the court cracks with soul-soil particles at once and
  breaks after 100 ticks; soul skulls break them on contact. Tithe brick, the dais and the posts are unbreakable
  while the Wither lives (blast- and wither-proof, like Foundry stone).
- **Digging in:** the floor cannot be dug. The court is open above, so pillaring means placed blocks, which crumble.
- **Reset:** if no player is inside the court for 600 ticks the Wither returns to the dais at full health and
  sleeps there: no bar, out of reach, the gates open, the posts relit, every placed block and furrow fire gone. It
  wakes as it first did (the charge-up and the blast, then phase one from the top) when a living player walks back
  inside the walls. The skulls are **not** lost (Ian, 2026-12-13, #3485; the first build discarded it and asked for
  three more). `WitherTithe.emptied`, state `RESTING`; `WitherGameTest.aWipeReturnsTheWitherToTheDais`.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy, as vanilla.** Its skull blasts and its rage
break blocks. The court (tithe brick, dais, posts, walls and gate grates) is boss-proof, so what breaks is placed
blocks and the fortress beyond the walls within its leash. A wipe or reset mends it all, and the bridge's nether brick
is `#exile_frontier:arena_built`, so a kill mends it too and the way back is never cut. **At rest** (between a reset
and the next player) it hovers over the dais, its three heads turning to watch the gates. **In the fight** the ground
goes ashen: ash falls where it hovers, and netherrack and soil beyond the court turn to soul soil. The soul furrows
and the posts' soul sand plates are levers and never change.

## Model

**Silhouette:** the vanilla Wither's, kept and redrawn: three skulls on a shoulder yoke, a ribcage on a spine, and a
legless tail it floats on. **Size:** about 5.1 blocks tall and 4.1 wide, drawn at native scale (no renderer scale).

What stays from vanilla: the three-head-on-a-yoke silhouette, the bone spine and ribs, the tapering tail with no
legs, each head turning on its own to its own target (vanilla syncs three head targets; so does ours), the
charge-up on summon, and the shimmering shield overlay. What changes: every box is new and larger, the yoke is
obsidian bound in polished steel, the heads have hinged jaws and long necks, the ribcage is two hinged doors with
the Nether Star visible inside, and the tail has three segments.

Part tree (vanilla model axes: +y is down; sizes w×h×d in pixels; pivots relative to the parent):

| Part | Parent | Boxes (w×h×d px) | Pivot |
| --- | --- | --- | --- |
| `yoke` | root | bar 64×7×9; two steel bands 4×9×11 at x ±12; center collar 12×9×12 | (0, 0, 0), the model's origin |
| `neck_center` | yoke | 6×6×6 | (0, -4, 0) |
| `head_center` | neck_center | skull 14×11×14; obsidian brow plate 16×3×4; star socket 4×4×1 (glow) | (0, -6, 0) |
| `jaw_center` | head_center | 12×3×12, hinged at its back edge | (0, 0, 5) |
| `neck_left` / `neck_right` | yoke | 5×8×5, set 15° outward | (±24, -3, 0) |
| `head_left` (ash) | neck_left | skull 10×8×10; two bone spurs 2×4×2 | (4, -8, 0) |
| `head_right` (soul) | neck_right | skull 10×8×10; cracked brow 10×2×3 | (-4, -8, 0) |
| `jaw_left` / `jaw_right` | the side head | 8×2×8, hinged at the back | (0, 0, 4) |
| `spine` | yoke | 6×24×6 | (0, 3.5, 0) |
| `cage_left` / `cage_right` | spine | four ribs 10×3×4 at y 2, 7, 12, 17; sternum half 3×18×3 at the front | (∓3, 2, 3), hinged on the spine's back edge |
| `star` | spine | center 6×6×2; vertical bar 2×12×2; horizontal bar 12×2×2 (all glow) | (0, 10, -1) |
| `tail_upper` | spine | 5×12×5 | (0, 24, 0) |
| `tail_mid` | tail_upper | 4×10×4 | (0, 12, 0) |
| `tail_tip` | tail_mid | 3×8×3 | (0, 10, 0) |

Heights: head top 24 px above the yoke, tail tip 57.5 px below, 81.5 px in all. The 2 px gaps between ribs show the
star in phase one; with the cage open it is in full view.

**Texture:** 256×128 (the yoke alone unwraps 146 px wide), Box UV, 1/16 texel throughout, no mixels.
**Palette (Act 7: Nether Star white-gold, obsidian, polished steel):** bone charcoal #2a2a2e, #3d3b40, #57545a with
dusty highlights #6e6a70; obsidian #140f1f with purple sheen #2b1d3d; polished steel #8f969c, #c2c8cc, edge #e3e7ea;
Nether Star white-gold #fff6d8, #f2d98a, #c9a64a. The star's middle 2×2 texels are Resonance blue-white, because a
fallen star is Resonance.
**Glow layer (`the_wither_glow.png`):** the star, the center head's socket, the ash head's eye sockets (ember
#ff8a3d), the soul head's eye sockets (soul-fire teal #3fd8d8), and each jaw's mouth interior (lit only while its
head's tell runs, through a per-part alpha the renderer sets from synced state).

**Multipart: yes, for hitboxes only.** One box hierarchy animates it, but a single box around a 4-block yoke and a
thin tail would be mostly air, which breaks "hitboxes match what is drawn". So it uses NeoForge `PartEntity` parts,
as the Ender Dragon does: `head_center` 0.9×0.9, `head_left` and `head_right` 0.65×0.65, `yoke` 4.0×0.45, `cage`
1.5×1.4, `tail` 0.4×1.9, and `star` 0.6×0.75 (live only while the cage is open). All damage routes to the one
health pool; the star takes ×1.5 while the cage is open and ×2 while it is pinned.

```
        [ash]    [CENTER]    [soul]
          \___[==yoke==]___/
                 |cage*|        * star inside
                 |cage |
                   ||
                   |      tail
                   '
```

## Animations

Entity events are Frontier's own numbers from 70 (this class's, as `Keys.java` on the art branch shows the others);
states come from synced data (`STATE`: waking, fight, collection, pinned, grounded, dying). Head facing is procedural
from three synced target ids, as vanilla does it.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle_float | STATE fight | loop 40 | root bobs 2 px; tail segments sway ±8° in sequence |
| waking | STATE waking | 220 | rises 3 blocks from the dais; heads hang at +40° X and lift; shield shimmer on |
| tithe_mark | event 70 | 30 | center head lowers 10°, jaw opens 25°, socket pulses twice |
| ash_charge | event 71 | 20 + 4 per skull | left neck rears -30° X, jaw 35°; 4-tick recoil per skull |
| soul_charge | event 72 | 20 | right head tilts 20° Z, jaw 20°, eyes flare |
| tail_coil | event 73 | 25 coil + 8 sweep | tail_upper -60°, mid -40°, tip -30° X; then root yaws 300° |
| collection | STATE collection | 40 rise, then held | rises to 10 blocks; all three heads tilt up -35° |
| pinned | STATE pinned | 10 open, then held | cage halves swing out 70° on Y; heads slack +40° X; star spins 9° a tick |
| gaze | event 74 | 40 + 20 | center head turns onto the line, jaw 30°; socket brightens over the 40 |
| dive | event 75 | 30 draw + up to 25 | root pitches +20°, tail locks straight back; ribs flare 10° |
| grounded | STATE grounded | 40 | root low (yoke at 3 blocks), heads level with players |
| heads_tear | event 76 (Dissonant) | 30 | steel bands burst, side necks shake ±15° then hide |
| death | vanilla death (3), deathTime | 100 | cage opens, star rises out and hangs over the dais, skulls drop away one by one |

## Attacks

Damage is a share of an on-band player's health at level 60 (fixed numbers tuned to that, not a share of the
victim's own health, so a tanky build still benefits). Fair-play rules the scheduler enforces: at most two tells in
flight; no two attacks timed to land on the same player within 20 ticks (the later one waits); after any knockback a
player has 20 ticks of grace from further knockback and a brand's fuse pauses for those 20 ticks.

**The brand, in full.** A brand is the Wither's tithe on one player. It has a **fuse** (time on the current holder)
and a **debt** (480 ticks of total life). The holder wears a white-gold flame column 3 blocks tall that everyone sees
across the court, and three skull motes orbit at their chest and go out one by one as the fuse burns; the holder's
own screen edge tightens with a white-gold vignette and a dry tick (`tithe_count`) that quickens at a third and two
thirds. **Pass it** by standing within 2.5 blocks of an eligible ally for 10 ticks (a white-gold tether draws between
you as it moves); eligible means not holding a brand and not having held one in the last 200 ticks. A pass restarts
the fuse. **Bank it** by standing on a Tithe Post's plate for 20 ticks: the brand ends at once and the post goes dark
for 400 ticks. **Paid:** when its debt runs out the brand fades harmlessly. **Ripe:** if the fuse runs out first, it
comes due. **The brand draws no attacks.** The heads keep their own targets whoever holds it: the ash head takes
the nearest player, the soul head the farthest, and the tail and the dive answer crowding. Each head turns to look at
its target before its tell starts (head facing is synced), so you can always see whom it has picked. A brand is only a
debt to clear, never the boss's attention.

### Phase one (100% to 50%, about 110 s)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| The Waking (opener) | it rises from the dais shimmering, boss bar filling, `waking` rising drone, 220 | a blast 7 blocks around the dais | be off the dais and 3 blocks clear of it | 30% |
| The Tithe | center head turns to the chosen player and stares, motes lift off them, `tithe_mark` cracked toll, 30 | brands that player: fuse 160, debt 480; one brand out at a time, the next marked 80 ticks after one ends; it picks whoever has gone longest without one | pass it (about three passes pay it off) or bank it at a post | ripe: 45% to the torso, no healing for 100 ticks, and the Wither heals 3% |
| Ash volley | left head rears, ember glow in its jaw, `ash_charge` hiss, 20 | three black skulls 8 ticks apart at the nearest player's position when each fires; 0.9 blocks a tick; burst 1.5 blocks | keep moving sideways; each skull aims where you are, not where you will be | 12% each, no healing for 60 ticks |
| Soul skull | right head's eyes flare teal, `soul_wail` rising, 20 | one slow blue skull (0.35 blocks a tick) that homes on the farthest player (3° a tick) for 120 ticks; breaks placed blocks it touches | shoot or hit it (2 hits, 0.75-block hitbox) or outrun it until it pops; do not lead it into a teammate you are meeting for a hand-off | 20% |
| Grave sweep | tail coils up and back, bones rattle (`tail_coil`), dust ring on the floor at 6 blocks, 25 | answers crowding, not melee: when two or more players stay within 6 blocks of the body for 40 ticks, the tail sweeps everything within 6 blocks except a 60° wedge in front of the center head | step past 6 blocks or into the wedge under its face; one player alone in melee is never swept | 18%, knocked back 6 blocks |

The combinations phase one teaches: a hand-off needs two players close together, and crowding near the body calls
the sweep, so meet away from it. The soul skull hunts whoever stands farthest out, often the player walking to a post
or to a hand-off, so a careless meeting drags it onto the receiver; kill it first or meet well ahead of it. Banking is
the safety valve, and every bank is a post that may still be dark when phase one ends.

**Transition: the Collection** (at 50%, the set piece, below). The Wither is untouchable until it is pinned. Phase
two starts when the chains snap.

### Phase two (50% to 0%, about 110 s)

The arena changes as phase two opens: the four soul furrows ignite with soul fire and stay lit, cutting the court
into four quadrants joined at the dais. Standing in a furrow costs 4% every 10 ticks; a sprint-jump clears the 3-block
lane. The cage stays cracked open: the star is a live weak point (×1.5) for melee during groundings and for range
all phase.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Double tithe | as the Tithe, 30 | two brands out at once (with three or more players); fuse 140, debt 480; two holders cannot pass to each other | rotate both brands around the court; cross furrows by jumping, not walking | ripe: 45%, as before |
| Leading ash volley | left head rears and its gaze swings visibly ahead of you, `ash_charge` deeper, 20 | five skulls 5 ticks apart, each aimed where you would be if you held your course for its flight | stop, or turn hard; running straight is what it reads | 10% each |
| Soul skull pair | as the soul skull, 20 | two homing skulls, one at the farthest player and one at the second farthest | as before; ranged players shoot them down | 20% |
| Reckoning gaze | white-gold motes trace a 2-block strip across the whole court through the dais, `gaze_hum` rising, 40 | a beam down that strip for 20 ticks; the strip always runs on a diagonal, through the quadrant holding the most players, never along a furrow; at most once per 200 ticks | step 2 blocks sideways inside your quadrant | 35% |
| Grave dive | it rises 2 blocks, ribs flare, tail locks straight, `dive_draw` creak, 30 | dives in a straight line at the midpoint of the two players standing closest together when the tell began, 3 blocks past it, 1.2 blocks a tick, 1.5 blocks either side of its path; then grounded for 40 ticks, and if two or more players are within 6 blocks, it grave-sweeps on rising | the closest pair splits off the spot when the creak starts; everyone else uses the 40 grounded ticks on the star, then leaves before the coil | 25%, knocked sideways |

**The hardest combination:** late phase two, holder B's fuse has 40 ticks left, the only eligible ally C is across a
furrow, a gaze strip is marked through their quadrant, and a grave dive's creak starts on the closest pair, A and D.
The way out: A and D split (the dive only follows their old midpoint), B jumps the furrow to C on the far side of the
dais from the dive line and completes the hand-off in 10 ticks, and the gaze strip is a diagonal 2 blocks wide in one
quadrant, so B and C step clear of it as they meet. B and C are now the closest pair and will draw the next dive, so
they part once the brand moves. The scheduler guarantees the gaze and the dive never land within 20 ticks of each other
on the same player.

## The memorable moment

**The Collection.** At half health the Wither stops fighting. It rises 10 blocks over the dais, all three heads turn
up, and it tolls three times (`collection_toll`, a cracked bell under a choir of skull chatter, heard across the
fortress). Forty ticks later it brands everyone at once, with staggered fuses: 200, 260, 320 and 380 ticks, in the
order of who has gone longest without one, so each player can see their own place by their motes. Passing is
impossible now (everyone holds one); each brand must go into a Tithe Post. When a brand is banked the post's skull
bracket lights white-gold and a chain of white-gold links (block-display links, 1 block apart) shoots from the post
into the Wither's ribcage and draws taut. While players run for posts, the Wither keeps firing: ash volleys at
the nearest player, and one soul skull every 100 ticks at whoever is farthest from an unlit post.

When the fourth post is lit (or the last fuse runs out) the chains haul it down onto the dais. The yoke strikes
obsidian, the cage cracks open (`rib_crack`), and the Nether Star hangs there, spinning, pinned for 160 ticks and
taking double damage. Each post still dark when the pull comes takes 40 ticks off the pin (40 at least). Then the
chains snap one by one (`chain_snap`), the soul furrows ignite in a ring of flame that runs out from the dais to the
gates, and phase two begins.

Why it lands: it is the verb turned inside out. All phase one the group settles one debt between them; now each player
carries their own, in sight of the others, and the reward for doing it well is the boss chained at their feet.
Groups that banked brands carelessly in phase one arrive with dark posts and see it (posts relight 400 ticks after
use, so planning starts at about 60% health). Built from: the Tithe Post block entity (plate, bracket light, chain
anchor), `BlockDisplay` links stepped toward the cage each tick, the `pinned` state, and the furrow ignition run as
a ring of soul-fire blocks placed outward over 30 ticks.

## Difficulty and fairness

**First attempt.** An on-band group of four usually wipes at or just after the Collection. Where groups die:
handing off the brand right under the body and eating the grave sweep; a careless hand-off dragging a soul skull onto
the receiver; banking brands freely in phase one and arriving at the Collection with two dark posts, so a short pin and
two ripened brands; and in phase two, sidestepping a grave dive straight into a soul furrow.

**Mastery.** A practised group runs a fixed rotation (A to B to C to D, clockwise round the court, always meeting
on the far side from the body), stops banking at about 60%, keeps one ranged player on soul-skull duty, and lands
burst on the star during every 40-tick grounding. It takes a third less damage, gets the full 160-tick pin, and
finishes near 3 minutes instead of 5.

**Why each death reads as the player's own.** Every damage source answers something the player did: held the brand
too long, stood in a marked strip, ran straight under a leading volley, crowded, walked through a furrow. The brand
holder is never a surprise: the column shows who it is, the motes show how long is left, and who gets marked next is
round-robin, not random. Nothing one-shots from full health: the heaviest single hit is a ripened brand at 45%,
which takes 140-160 ticks of not passing to happen. Off-screen threats are positional and loud first (the soul wail
at volume 3, the gaze hum across the court). The ash head takes the nearest player and the soul head the farthest, and
the sweep and the dive answer crowding, so neither melee nor range alone is punished, and holding the brand never
draws fire.

## Adds

None in Standard or in phases one and two: the three heads are the pressure.

**Dissonant only: the severed heads** (phase three). The ash head and the soul head tear off the yoke and fly on
their own: small `WitherHeadEntity` models reusing `head_left` / `head_right` and their jaws, with a 4×6×4 stub of
neck. Each has 6% of the Wither's health and its own hitbox matching the 10 px skull; the ash head hunts the nearest player and the soul head the
farthest, each with its own volley. Cap: exactly two, never respawned. Killing one stops its volleys.

## Resonance modes

**Dissonant: phase three, "the Last Count", at 25%.** The heads tear free (above, `heads_tear`). Fuse 120 and
eligibility 120 (faster rotations), posts relight at 300. **Crossed gaze:** both diagonals at once, a 40-tick tell,
leaving the four quadrants' sides as safe ground. **Double dive:** two dives back to back, each at the closest pair when its tell begins, 20
ticks apart, each with its own 30-tick tell. Adrenaline's burst dodge passes through skulls, gaze and dives.
Dissonant-only drop: the **Tithing** Tinkers modifier, found nowhere else: a hit marks the target for 160 ticks, and
when the mark runs out it deals a quarter of all the damage you dealt it meanwhile again. Its role is delayed payoff:
it rewards a group that focuses one target.

**Hollow: "Pass it on at once and it comes due sooner."** A brand passed within 40 ticks of being received has
its next fuse cut by 30 ticks (to 70 at least), so the hot-potato shuffle that beats Standard ends in short fuses.
The tell: the holder's motes crack and burn faster. The court's grates are solid until the fight ends.

## Drops

The Incendium override of `minecraft:entities/wither` (a named netherite sword) is replaced with an empty table, and
the vanilla Wither never spawns in this pack anyway; ours drops from `exile_frontier:entities/the_wither`.

- **Core: the Nether Star.** First kill: one per player who took part (up to four), since AE2, Oritech power and the
  endless well each want one. Repeat kills: one per kill.
- **Tinkers material: Tithebone** (the Wither's ribs; armor only, built #3455). Trait **Denying**: what strikes you
  cannot heal for 60 ticks. Its one role is denying an attacker its healing from the worn side; the weapon's half is
  Gravewax's Hush, so Tithebone makes no binding. First kill 6, repeat 3.
- **Trophy part: the Starheart**, a focus crystal (the trophy ladder's, #2984), guaranteed on the first kill, for a
  fighter trained in magic. **Second trophy: the Tithe Jaw** (Ian, 2026-12-13, #3485), a broad axe head shaped from
  the centre jaw (`exile_tinkers:tithe_jaw`, trait Withering) for a fighter trained in melee; same odds.
- **Gems:** one mythic Apotheosis gem (mythic starts at 55), repeat kills at 25%.
- **Coins:** 8-12 diamond beads, named in its own table (Ian, 2026-12-13: "beads are correct", #3485).
- **Wither roses:** 4-8, the only source (Create: Ultimate Factory's recipe is cut for this).
- Sets the `boss/wither` progression flag and calls `Resonance.bossFell`. Recurrence runs drop nothing.

## Sound

All under `exile_frontier:boss.the_wither.*`, hostile category.

| Event | What it is like |
| --- | --- |
| `waking` | vanilla's spawn drone slowed and deepened, with steel creak, 11 s |
| `tithe_mark` | a cracked bell struck once, a dry skull rattle after |
| `tithe_count` | a dry tick in the holder's ears only; it quickens at each third |
| `tithe_pass` | a rising chime like a coin dropped down a chain |
| `tithe_ripen` | a bell struck hard and choked, bone crunch |
| `tithe_bank` | the post's skull bracket catches with a soft roar |
| `ash_charge` / `ash_fire` | an ember hiss, then a coughed pop per skull |
| `soul_wail` / `soul_pop` | a thin rising wail you can place by ear; a hollow pop |
| `tail_coil` / `sweep` | bones rattling up tight; a heavy whoosh |
| `collection_toll` | three cracked tolls under skull chatter, heard 64 blocks off |
| `chain_bind` / `chain_snap` | a chain drawn taut, ringing; a chain parting |
| `rib_crack` | ribs splitting like dry timber, and the star's high hum under it |
| `gaze_hum` / `gaze_fire` | a hum rising over 2 s; a searing hiss |
| `dive_draw` / `dive` | a long creak of steel; a rushing roar |
| `heads_tear` | steel bands bursting, two screams |
| `death` | the star's hum alone, bones falling around it |

## Build plan

**Classes** (Exile Frontier, `boss/wither/`; each kept short):
- `WitherTithe` (a data attachment and event handlers on the vanilla `WitherBoss` that Wither: Reincarnated runs;
  see "The base"): synced `PHASE`, `STATE`, three head-target ids, the brand holders' ids; phases, leash, the
  Collection and pin, drops, save and load. Superseded 2026-12-05: the first draft's own `TheWitherEntity`, which
  avoided vanilla's goals, is dropped now that Ian keeps Wither: Reincarnated as the base.
- `WitherAttacks`: the attack table per phase and each attack's targeting rule (nearest, farthest, most-crowded
  quadrant, closest pair), run through the shared scheduler; no rule reads the brand.
- `TitheBrand`: the fight's brands (fuse, debt, eligibility, banking, passing, the Hollow fuse cut).
- `TithePostBlock` and `TithePostBlockEntity`: the plate, the bracket light, relight timer and chain anchor.
- `AshSkullProjectile` (straight or leading aim) and `SoulSkullProjectile` (homing, shootable, breaks placed blocks).
  Each is a `BossShot` with a model of its own from the Wither's palette, never vanilla's wither skull (#2065):
  `ash_skull`, a jawless skull of packed ash shedding flakes behind it, and `soul_skull`, the same skull hollow and lit
  blue from inside, its jaw working as it homes.
- `WitherHeadEntity`: the Dissonant severed heads.
- `WitherSummon` plus a `WitherSkullBlockMixin` on `checkSpawn`: the pattern spawns ours on a court dais and nothing
  elsewhere.
- `TitheCourt`: the structure piece (and a compact court the Recurrence builds at its arena).
- Client (on the art branch's pattern): `TheWitherModel` (`HierarchicalModel`), `TheWitherAnimations` (via `Keys`),
  `TheWitherRenderer` with the glow layer, `BrandRenderer` (column, motes, tether), and a `BrandVignette` overlay.

**Data:** the loot table and the empty `minecraft:entities/wither` override; tag `#c:bosses`; tithe brick in
`#minecraft:wither_immune` and the dragon-immune tag; `sounds.json`; lang; the bestiary JSON (scientific name
*Tricephalus decimator*); a Recurrence ladder entry between the Warden and the Ender Dragon; the ledger row for
Incendium's override in `bosses.csv` changes from `hook` once the override ships.

**Reused:** the built bosses' synced phase, boss bar, leash and return-to-heal, Dissonant third phase at a quarter
and Hollow flag from `Resonance`; `FoundryData` flags; the Keeper's entity-event pattern; Exile Core's `Cue`,
Adrenaline (`#c:bosses`) and body (the ripened brand lands on the torso through First Aid).

**Shared primitives this wants instead of living in this class** (the built bosses each hand-roll these):
- `Telegraph`: a timed tell (entity event, sound, ground marker as ring, strip or line) that fires its attack on
  the tick it says, so every client sees the same tell at the same tick.
- `AttackScheduler`: picks attacks per phase and enforces the fairness rules (two tells at most, 20-tick landing
  separation per player, knockback grace).
- `ArenaLeash`: center, radius, ceiling, return-and-heal, and clearing pending attacks.
- `ArenaRules`: placed-block decay, damage refused from outside a radius, reset when empty, the Hollow seal.
- `PassableMark`: a timed mark players hand to each other by proximity, with fuse, debt, eligibility and sinks. New
  here, general enough for other bosses or events.
- `BossParts`: multipart hitboxes routed to one health pool with per-part multipliers.

**GameTests** (run through the game slot): a brand passes after 10 ticks within 2.5 blocks to an eligible player and
not to an ineligible one, and the fuse restarts; passing a brand leaves every head's target unchanged; a brand with 480 ticks of debt fades unripened after three passes;
a ripened brand deals 45% and never kills from full; banking ends a brand and darkens the post for 400 ticks; the
Collection pins for 160 ticks with four banks and 120 with three; across 6,000 simulated ticks (seeded) no player is
hit by two scheduled landings within 20 ticks; the gaze strip is never along a furrow; leashing clears brands;
placed blocks break at 100 ticks; damage from beyond radius 20 is refused; the pattern off a dais spawns nothing.

**Scaling.** Health 800 × (1 + 0.75 × (players − 1)): 2,600 for four (first draft, against the Slag Regent's
1,400 at rung 5). Solo: one brand at a time, fuse 200, banking is the way to end it (four posts, relight 400); the
Collection brands twice (fuses 200 and 320). Two players: one brand in phase two. Eight: three brands in phase two;
the Collection brands the four who have gone longest without one, while the rest shoot down soul skulls and hold the near ground.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Summon: the vanilla pattern on the Tithe Court dais.
- Nether Stars: one per player present, up to four (ladder-wide).
- Act 7 material: Tithebone stays (Denying: what strikes the wearer cannot heal for 60 ticks).

The questions as the planning pass left them:

1. **The summon.** (a) Vanilla's pattern only, on the court's dais (the skulls, hunted from Act 4-5 wither
   skeletons, are the work); or (b) the pattern plus a crafted Tithe Frame of Act 6 parts fitted into the dais, to
   keep "you build the thing that calls the boss". I lean (a), since the skulls are the most recognisable summon in
   Minecraft.
2. **Nether Stars on the first kill.** (a) One per player who took part (up to four), so each player's first AE2 or
   Oritech line can start; or (b) one per kill, so each infinite source costs a refight.
3. **Tithebone or star alloys.** The act table gives Act 7 "Nether Star alloys". (a) Keep Tithebone as the Wither's
   own binding and armor material (Denying), beside the star alloys; or (b) drop it, and the Wither's material drop
   is star grit for those alloys only.
