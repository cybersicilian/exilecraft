# The Crane Foreman, Grasping Taskmaster

**Rung / act / level band:** rung 9 (second wave, any order with the Sapper Leviathan and the Iron Harrier) / Act 9 /
monster level 82 (band 75 to 85). **Fight:** 4 minutes (3 to 5), 2 phases (3 in Dissonant). **Status:** new
(2026-12-03). It takes the Cannon Walker's place: Ian found the old trio flat and asked for a new one from scratch
([#563](https://github.com/cybersicilian/exilecraft/issues/563)). Model, skin, clips, effects and its own particles
are written ([#2079](https://github.com/cybersicilian/exilecraft/issues/2079)). The fight is written, not compiled
([#3000](https://github.com/cybersicilian/exilecraft/issues/3000), `boss/foreman/`): the chalk and the knot, all its
attacks and three phases, riggers, Clamshelled, the loot, core and trophy ball, and the Pincer modifier. The Raising
Yard is the structure `exile_frontier:raising_yard` (`tools/structures/raising_yard.py`, one copy in the Stormglass
Erg): the work order is hung on its tally board, and the girder stacks and tower frames are raised then as
`FightBlocks`. Away from the yard the order still calls it on open ground (an operator's fight). Owed: a play check,
the clip re-keys of the animation audit, drawn item art and the board's face, real sounds.
**Signature verb:** knot its booms. Each of its heads hunts the player it last struck, so swap sides with your partner
and make two strikes cross: the booms foul, lock together, and bare their hoses.

**Lever (a condition, #1130):** two booms are knotted when their strike paths pass within 1.5 blocks of each other in
the same strike window. It never asks how: two players swapping sides, a marked servant or tamed beast led across, an
armour stand on a contraption the hook snagged once and now chases, a blink spell that puts a marked player on the far
side. Whatever a head strikes, it chalks with its own mark, and it goes on hunting that mark.

## Who it is

The order raised its siege towers in a yard at the Erg's edge, and the Foreman raised them: a crane with a mind in its
mast, five arms and no patience. It dug footings, slung girders, cut plate and knocked down whatever was built wrong,
and it marked every timber and every worker with its chalk so it never lost track of either. When the order scattered,
its crews left it standing over a tower it never finished. The Second Starfall flashed in its lamp. It has looked down
at the yard ever since and found it full of loose work, and loose work is chalked, and chalked work is driven home.
Ledger margin: "It never forgets who it chalked. Make it reach across itself."

## Summon and arena

- **Where.** The Raising Yard, sunk 16 deep into the dunes at the Stormglass Erg's edge where it meets the Outlands
  (the hangar row in the Act 9 plot), open to the storm sky, with the Foreman's bay in its east wall behind a Cast
  Lock, opened by a hangar key (what it is cast from is open: Resonant motes were dropped, #533 call 2).
- **Call.** A **work order**: a sheet of titanium alloy stamped in a Create mechanical press,
  hung on the tally board at the yard's west stair. The bay door grinds up, the mast lamp lights, and the Foreman
  crawls out on its outriggers, booms folded, to the middle of the yard (100 ticks, invulnerable; the intro card
  stamps *The Crane Foreman, Grasping Taskmaster*).
- **Shape.** A square yard 56 by 56, walls of yard stone (Foundry-stone rules: unbreakable without a beyond-tier tool,
  blast-proof, no vanilla spawns), floor of yard stone under one layer of packed sand.
- **What stands in it.**

| Piece | Count and size | What it is for |
| --- | --- | --- |
| Tower frames | 3, at the yard's thirds, 5 × 5 footprint, 14 high, ladders inside, a platform at 12 | The half-raised siege towers. In phase two their platforms are level with its belly |
| Girder stacks | 6, 4 long × 2 high × 2 deep | Low cover from the torch and the hook. The hook lifts girders off them in phase two, so they shrink |
| The gantry rail | Along the top of the north and south walls | Its hold in Dissonant (Slew) |

- **Arena rule and anti-cheese.**
  - **Leash.** The fight is live while any player is in the yard or on its rim. If none is for 200 ticks, it crawls
    back into its bay and heals 2% of max health a second to the top of its phase; the summon is spent only on a kill.
  - **Rim.** Standing on the rim is allowed (open ground, in full view of the lamp); anyone on it for 40 ticks is
    chalked by the foreman head and becomes the next strike's target.
  - **Placed blocks.** Any of its blows within 2 blocks breaks player-placed blocks, which drop as items. A built
    pillar is a tower frame it did not order: the bucket scoops it away (the normal bucket tell).
  - **Digging.** One sand layer over yard stone: a 1-deep scrape is all there is.
  - **Reset.** The yard snapshots at summon; girders, frames and scorched sand are restored over 200 ticks.
  - **Hollow** seals the stair and the rim behind a soft blue-white Resonance pane until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: light.** Its blows knock down scaffolding and
placed blocks within 2 (the rule above). The girder stacks and tower frames are the cover and phase two's ground: only
the hook's own lift takes girders, as Attacks says. **At rest**, in its bay behind the Cast Lock, it works: its hook
swings girders from rack to rack, chains clanking, heard through the door. **In the fight** a plain white tally stays
chalked on the sand where a blow landed, for 200 ticks: never a head's glyph or colour, so it never reads as a
target's chalk.

## Model

**Silhouette in one line:** a squat, blued-black crane on four splayed outriggers, five arms rising off it like the
necks of a beast, each ending in a different tool in its own enamel colour, a brass mast in the middle with one amber
lamp for an eye. **Size:** 6.5 blocks to the deck, 12 to the lamp, booms reaching 14 from their shoulders; standing in
phase two, 10 to the belly and 20 to the lamp. **GeckoLib**, bones for every boom section, parts on the hoses and heads.

| Bone | Size (blocks) | Pivot | Notes |
| --- | --- | --- | --- |
| `root` > `chassis` | 7 × 4 × 9, with deck, bumper and counterweight | the slewing ring | Riveted nethersteel plate, oil-sheened; `furnace` under its belly (3 × 1 × 3 grate) behind `furnace_shutter_l/r` |
| `outrigger_fl` / `fr` / `bl` / `br` | beam 1.2 × 1.2 × 6 > `_jack` (the jack's cylinder, 4 tall, hanging plumb) > `_tube` (7.7 long) > `_ram` (5 long) > `_pad` 2.5 × 0.6 × 2.5 | chassis corners | Plant like a crab's legs; in phase two each ram runs out 3.5 blocks and then its tube as far, and the chassis rises the 7 blocks; neither stage leaves the one above it |
| `slew` | ring 6 across, 1 high, with the four shoulder housings | `chassis` | The turntable; the upper works (booms and mast) turn on it |
| `boom_<head>_0` / `_1` | 6 long, then 5, each with its chrome ram `ram_<head>_0` / `_1` | the shoulder on the slew; the elbow | Two sections each; -x on `_0` raises the boom, +x on `_1` folds the forearm. Bucket and torch reach straight ahead, hook and ball 15° off straight back, so a hanging head clears the diagonal outriggers |
| `hose_<head>` | three 0.3-thick hoses looped over the elbow | `boom_<head>_0`, at the elbow | The hitzone a knot bares |
| `head_bucket` | a clamshell grab 3 × 2.5 × 3, `bucket_jaw_l/r` toothed | `boom_bucket_1` tip | Cadmium-yellow enamel; the jaws hinge open and bite shut |
| `head_torch` | 1.5 × 1.5 × 3.5, a cluster of nozzles, `torch_flame` | `boom_torch_1` tip | Signal-red enamel; a blue pilot flame (glow) |
| `head_hook` | `hook_cable_0..3` (the cable, short bones the code pays out) > `hook_block` > `hook` | `boom_hook_1` tip | Cobalt-blue enamel; hangs a block clear of the ground, on a gripped pendulum so a sway never throws it into a leg |
| `head_ball` | `ball_chain` > `ball` (2.5-block stepped) > `ball_band` | `boom_ball_1` tip | Cast iron with a bone-white enamel band; the chain hangs (a pendulum `hang`) |
| `mast` | 1.2 × 6 brass lattice of rods | `slew` | Brass |
| `head_foreman` | 2.5 × 2 × 2 brass helm, `foreman_lamp` (the amber lens), `foreman_whistle` (a speaking-trumpet whistle on a spring) | `mast` top | The only face it has; the lamp turns to whatever it chalks |

The l and r outriggers, the four booms, rams and hoses share skins through `geo_paint`'s `"same"` key (62 bones, 210
cubes). The heads hang plumb from their forearms at rest whatever the booms' angles.

**The chalk.** Whatever a head strikes carries that head's glyph (a bucket, a flame, a hook, a ball) in its colour,
floating small over the head of the target and seen by everyone: icons, not words. A strike that misses does not
chalk. A target keeps one head's chalk at a time; a newer strike overwrites it.

**Texture.** 2× HD skin from palette ramps: blued nethersteel with oil sheen and rivet rows, chrome rams, black
rubber hoses, brass mast and helm, and four enamels on the heads (one colour and one shape each, so a call of "red"
or "the ball" is never ambiguous). **Glow:** the amber lamp, the torch's pilot flame, the
furnace grate once its shutters open. **Cracks:** three stages per boom section; a head that goes limp (below) hangs
from a dropped boom with its hoses split and spitting.

**Parts.** Chassis ×0.3 (clang), booms ×0.5, hoses ×3 while a knot bares them and ×0 otherwise (hidden behind the
rams), each head ×1 on its own pool (a share of the boss bar), the furnace ×2 once open (phase two), the foreman helm
×1.

## Animations

The slew angle, each boom's reach and the outriggers' extension are synced (the server aims, the client draws the
same). One-shots are entity events from 70, on the action controller with transition 0 and the shared cut blend.

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `idle` | loop | 60 | Rams breathe, the ball sways on its chain, the lamp sweeps the yard |
| `crawl` | synced speed | 40 cycle | Outriggers lift and plant in turn, crab-like, diagonal pairs together |
| `idle_tall` | loop, phase two | 60 | `idle` on the telescoped legs, the furnace shutters open |
| `bucket_scoop` / `torch_sweep` / `hook_cast` / `ball_swing` | events 70 to 73 | 20 to 30 wind-up + strike | Each head's own wind-up (below) and strike along its boom |
| `two_hand` | event 74 | 30 + 10 | The lamp flashes twice, two booms draw back together |
| `knot` | event 75 | 70 (P1) / 50 (P2) | Two booms locked at the crossing: they shudder, rams strain, hoses swell and bare |
| `wrench` | event 76 | 16 | The knot tears apart with a shriek and the booms whip back |
| `limp_bucket` / `_torch` / `_hook` / `_ball` | event 77 (+ the head) | 30, held | A head's hoses split; its boom drops and drags (one clip a head, since a clip can't choose its bones). The rear heads, hook and ball, sag only till what hangs from them rests between the rear legs, never onto a leg (#2160) |
| `stand` | event 78 | 160 | The set piece (below) |
| `ram` | event 79 | 30 + 8, then 22 rising | Phase two: the mast drives the helm down like a pile driver |
| `stride` | synced speed | 50 cycle | Phase two: long steps on the telescoped legs |
| `girder_drop` | event 80 | 24 + 10 | Phase two: the hook lifts a girder off a stack, swings it over a target and lets go |
| `slew` | event 81 | 30 + 40 | Dissonant: the upper works spin a full turn, every boom out |
| `summon`, `death` | 82 / 83 | 100 / 120 | Unfold from the bay; topple with every boom dropping, the lamp going out last |

Effects (`crane_foreman.effects.json`): steam from the rams on every strike, sparks on a knot and the hook's landing,
torch flame and scorch, sand from the bucket's bite and every step, the hook's cable rattling out, chain links on the
ball, hose spit and oil from a split hose, embers from the open furnace. The move controller plays `idle` and `crawl`
in phase one and `idle_tall` and `stride` in phase two; the action clips key only the booms, heads, slew and mast, so
they play over either stance. Its own particles (`boss_particles/crane_foreman.json`: steam, sand, torch flame,
scorch, welding sparks, hose spit, oil, furnace embers).

## Attacks

No single hit tops 40%; 40 ticks of grace after any knockdown; two tells in flight at most. Each head strikes alone
every 60 to 80 ticks at its chalked target (the nearest, if it has chalked no one), and **Two-Hand** comes every 160.

### Phase one: the work (100% to 50%, about 2 minutes)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Bucket Scoop** (yellow) | The bucket swings over the target, jaws gaping; a yellow circle (radius 2) under it. 24 ticks | It drops and bites a scoop out of the sand: the circle becomes a 1-deep hole, and it dumps the load on a second yellow circle nearby as a heap (cover from the torch, 300 ticks) | Leave the first circle; mind the dump circle | 25%, 15% under the dump |
| **Torch Sweep** (red) | The torch lights with a pop and a roar; a red arc on the sand. 24 ticks | A 10-block flame jet sweeps the arc; the sand scorches for 100 ticks (burns while you stand on it) | Leave the arc, or crouch behind a girder stack (it stops the jet) | 30% |
| **Hook Cast** (blue) | The hook block swings back on its cable with a rattle; a blue lane from the boom tip to the target. 20 ticks | The hook flies the lane on its cable and snags the first player on it, yanking them 5 blocks toward the chassis, then lets go | Step off the lane, or put a girder stack or a heap across it (the hook catches on it) | 20% |
| **Wrecking Swing** (white) | The ball draws back on its chain with a creak; a white arc band. 30 ticks | The ball swings the arc at chest height and knocks outward | Leave the band, or step in under the boom, inside the ball's radius | 35% |
| **Two-Hand** (the verb) | The lamp flashes twice and the whistle gives two blasts; two booms draw back together at their two chalked targets, both lanes on the sand in their colours. 30 ticks | Both strike at once. If the lanes cross (paths within 1.5 blocks), the booms **knot**: locked at the crossing for 70 ticks, both heads silent, their hoses bared (×3). Cut through a knotted head's hoses (its pool) and the head goes **limp** for the rest of the fight | Swap sides with the other chalked player before the lanes draw, so each head must reach across the other. If not crossing, step off your lane | the heads' own |

A limp head drops its boom to drag on the sand; it strikes no more, and the boss takes 6% of its max health. The last
two working heads can be knotted but never cut limp (their hoses spit and reseal), so the verb always has a pair.

**Transition, Standing Order (at 50%):** the set piece below. 160 ticks, invulnerable, nothing else lands.

### Phase two: standing (50% to 0%, or to 25% in Dissonant; about 2 minutes)

It stands on its telescoped outriggers, with any limp booms planted as extra legs. The furnace grate under its belly
opens (×2), level with the tower frames' platforms.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Each working head | As phase one, from above (the lanes still drawn on the sand, now steeper) | As phase one | As phase one | As phase one |
| **Three-Hand** (the verb) | Three lamp flashes, three whistle blasts, three lanes. 30 ticks | Three heads strike their chalked targets together; any two whose paths cross knot (50 ticks) | Cross any pair; the third steps off its lane | the heads' own |
| **Ram** | The lamp locks on a player and the mast draws up with a ratcheting climb; a circle (radius 2.5) on the sand. 30 ticks | The helm drives down like a pile driver | Leave the circle. The helm hangs low for 30 ticks after, ×2 | 40% |
| **Stride** | A foot lifts with a hiss; its pad's shadow shows where it will land. 24 ticks | It steps; 2 blocks round the pad | Out of the shadow | 25% |
| **Girder Drop** (hook only) | The hook lifts a girder off a stack with a screech and swings it over a target; its shadow (2 × 4) on the sand. 24 ticks | The girder (its own projectile) falls and lies as rubble for 200 ticks; the stack is one girder lower | Out of the shadow. Stacks wear down, so cover moves | 30% |

### Phase three, Dissonant only: overtime (25% to 0%, about 1 minute)

The whistle screams without stopping. Every knot now spits burning oil in a 3-block circle at the crossing for its
first 20 ticks (strike the hoses after it burns out, or from range); knots last 40 ticks.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Slew** | The slewing ring clanks and grinds; every working boom swings out level; four coloured spokes on the sand begin to turn. 30 ticks | The upper works spin one full turn in 40 ticks, every head out at chest height | Stand in a gap between spokes and walk round with it, or get under the chassis, or outside the reach | 35% |
| **Four-Hand** | Four flashes, four blasts | As Three-Hand, every working head | As Three-Hand | the heads' own |
| **Rail Grab** | The hook latches onto the gantry rail on the north or south wall with a clang (20 ticks) | It drags itself along that wall at a stride's pace for 60 ticks, every head striking from there | Keep to the far side of the yard; the tower frames block the torch | as each head |

## The memorable moment

**Standing Order.** At 50% the foreman lamp flares red and the whistle holds one long scream. Every head swings back to
the mast and is still. The outriggers' jack pads punch into the sand, and the chassis begins to rise in three
ratcheting heaves, the inner tubes sliding out of the beams with a hydraulic shriek, sand pouring off the deck. Any
boom that went limp in phase one is driven into the floor as a fifth or sixth leg. At the top the furnace shutters
bang open under its belly and the yard is lit orange from above; the mast lamp turns to look at each player in turn,
chalking every one of them in amber; then the heads come up off the mast and spread against the storm sky like the
necks of something that was never a crane. Built as an `ArenaScene`: the `stand` clip, a synced outrigger extension
the hitboxes follow, the shutters as a glow switch, the chalk pass as one tick per player.

## Difficulty and fairness

**A first attempt.** The group spreads out and fights the heads one at a time, dodging lanes, and the plating shrugs
off damage. Two-Hand lands on two players who don't move; nobody has noticed the chalk. The torch catches whoever
hides behind the wrong girder stack, and the ball whoever doesn't step in under it. In phase two the Ram and the
Strides catch melee under the belly. A typical first wipe is in early phase two, often to a Three-Hand.

**Mastery.** The group pairs off: two players stand where two heads have chalked them and swap sides on the double
flash; each knot is 70 ticks of hoses at ×3. They cut the torch and the ball limp first (the attacks that wear them
down) and keep the hook for last so that phase two's Girder Drop comes late, or never. In phase two a climber goes up
a tower frame to hit the furnace while the rest cross the Three-Hands. That group finishes in about three minutes.

**Why each death reads as the player's own.** Every strike draws its lane in its head's colour; every target wears the
head's glyph; the double flash and the double whistle always mean Two-Hand. A knot never strikes. Hitboxes are the
drawn heads, booms and pads. The Ram and the Strides show where they land. Nothing comes from off screen without the
whistle first.

**The hardest combination and its way out.** Phase two (or three): a Three-Hand drawn, a Ram circle on the sand, a
Stride rising. The way out is fixed by rule: the Ram never lands on a lane, a Stride never lands within 3 blocks of a
crossing, and the `AttackDirector` holds the fourth tell. Cross your pair and stand at the crossing's edge.

**Scaling.** Health: base 600 (solo) before level scaling, ×(1 + 0.75 × (players − 1)); armour 20, toughness 10, no
knockback. One player: Two-Hand needs only one chalked target, and a knot happens when the second lane is aimed at a
marked servant, a decoy or the player's own last position (chalk stays on the spot for 60 ticks). Eight players:
Two-Hand comes every 120 ticks, Three-Hand at once in phase two, and each head strikes twice as often.

## Adds

**Riggers** (phase two, cap 3): knee-high brass automata with spanners who climb its legs to splice a knot's bared
hoses; a spliced knot wrenches free 30 ticks early. One hit knocks one off. Model: a 10 × 20 × 8 px automaton with a
spanner arm and a coil of hose. They are also this yard's hangar muster (Act 9 plot), sent to raid the nearest town.

## Resonance modes

**Dissonant:** phase three at 25% (overtime, above), and Adrenaline is on. Dissonant-only Tinkers modifier:
**Pincer** (melee weapons): a hit on a target an ally struck from its far side (120° or more round it) in the last
second deals 25% more. Drops only from a Dissonant or Hollow kill.

**Hollow counter: knot the same pair twice and it never pairs them again.** If the same two heads knot twice in a row,
it will not send that pair together again this fight. The group has to read the chalk and cross a different pair.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Foreman Core (goes into the Stellar Cannon's frame, Ian's card 2026-12-05 on #563) | One per player present | One |
| Nethersteel plate off its booms (gunmetal is nethersteel's form, DESIGN-CALLS C8) | 14 to 18 ingots | 6 to 8 |
| Trophy part: **Wrecking ball**, a nethersteel sledge-hammer head with its own model | One | Never |
| Apotheosis gem at the boss's level (ancient-eligible at 75+) | One per player, epic or better | One, rolled |
| Exile Core coins | 2 diamond beads per player | 1 diamond bead |
| Pincer modifier (Dissonant and Hollow only) | One | One, 25% chance |

No finished gear. The tally board takes a new work order for a repeat.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.crane_foreman.idle` | A low hydraulic hum, ram hiss, the ball's chain chinking |
| `boss.crane_foreman.crawl` / `stride` | Jack pads thudding into sand; telescopes sliding with a long hiss |
| `boss.crane_foreman.lamp` | A shutter clack and the hum of the lamp swinging |
| `boss.crane_foreman.chalk` | A scratch of chalk, close to the chalked player |
| `boss.crane_foreman.whistle` | A steam whistle: one blast a head, two for Two-Hand, three for Three-Hand |
| `boss.crane_foreman.bucket` | Jaws grinding open; a bite into sand and a long pour |
| `boss.crane_foreman.torch` | A gas pop and a roaring jet |
| `boss.crane_foreman.hook` | A cable rattling out, a heavy hook's clank, a winch reeling in |
| `boss.crane_foreman.ball` | A creaking chain wind-up, a whoosh, a hollow boom |
| `boss.crane_foreman.knot` | A long shriek of steel on steel, rams straining |
| `boss.crane_foreman.hose_cut` | A hose bursting with a spray; a boom thudding down |
| `boss.crane_foreman.wrench` | A tearing screech and a whip-crack |
| `boss.crane_foreman.stand` | Three heaves of ratcheting hydraulics and a whistle held to its end |
| `boss.crane_foreman.ram` | A ratcheting climb and a pile-driver slam |
| `boss.crane_foreman.slew` | A slewing ring grinding round, every boom whooshing past |
| `boss.crane_foreman.death` | Rams venting one by one, booms dropping, the lamp humming down to nothing |

## Build plan

**Classes (Exile Frontier, `boss/foreman/`):**
- `CraneForemanEntity` (`FrontierBoss`, `PartedBoss`): phase, slew and outrigger extension, damage routing, leash and
  reset; death sets `boss/crane_foreman` and calls `Resonance.bossFell`.
- `ForemanBooms`: the four heads and the foreman's mast; each head's chalked target, its reach, its strike path as a
  segment, the knot test (the lever: two paths within 1.5 blocks in one window), limp and reseal. One place answers
  "did these two cross?".
- `ForemanChalk`: who carries which head's glyph, synced to every client in range (a small icon over the target).
- `ForemanMoves`: the strikes as `windup` tells with `GroundLane` / `GroundArc` / `GroundMark` in each head's colour,
  with `BossCombo` for Two-, Three- and Four-Hand.
- `GirderShot` (`BossShot`, its own model and flight clip), `RiggerEntity`.
- `WorkOrderItem`, `TallyBoardBlock` (summon).
- Client: `CraneForemanGeoModel` sets the slew, each boom's reach and the outriggers from synced data; the chalk is a
  small world-space icon layer.

**Data:** entity types, sounds, lang (name, epithet, defeat and finisher lines), loot table, the work order recipe,
the Raising Yard structure (worldgen thread), yard stone, tower frame and girder stack templates, bestiary page,
particle set, the finisher row (Clamshelled, [finishers.md](finishers.md)).

**Reused:** `FrontierBoss`, `BossArena`, `GroundMark` and its lanes and arcs, `AttackDirector`, `BossCombo` (the
paired strikes are a string's links fired on one beat), `BossParts` (hoses as gated hitzones, heads on their own
pools), `FightBlocks` (girder stacks, scorched sand), `BossFinisher`, `BossParticles`, the intro card.

**Should become shared:** **Target marks**: a boss marking what it means to hit next with a glyph everyone sees (the
chalk). The Warden's noise and the Wither's brand already show a target in their own way; a shared mark keeps them
consistent.

**GameTests:**
- A head that strikes a player chalks them; a miss chalks nothing; the head's next lone strike goes to its chalk.
- Two-Hand on two players standing on their own heads' sides does not knot; after they swap, it knots, and both hoses
  take ×3 for exactly 70 ticks.
- A marked armour stand moved across on a contraption knots a pair with no player crossing.
- Cutting a knotted head's hoses makes it limp and takes 6% of max health; the last two heads never go limp.
- Standing Order is invulnerable for 160 ticks; limp booms become legs; the furnace opens at ×2.
- A Ram never lands on a drawn lane; a Stride never within 3 blocks of a crossing.
- The torch jet stops at a girder stack or a dumped heap; a girder drop lowers its stack by one; a scoop leaves its hole and its heap.
- An ally's Two-Hand knot crossing the bucket's boom frees a player held by Clamshelled.
- Hollow: the same pair knotting twice is never sent together again.
- No player in the yard for 200 ticks: it crawls home, heals to its phase top, and the yard restores.

**Bestiary page:** the Crane Foreman, *Tormentum polycheirum* (the many-handed engine), in the scholarly voice: five
arms and one eye, the chalk, the yard it never finished.

**For the Concord Engine re-plan** (Ian: the three combine into one boss, plan 25): the Foreman rides the Sapper
Leviathan's collar in place of the goad-seat, driving it with its booms, and the Iron Harrier perches on its mast.

## Open questions

1. **Titanium in the work order.** Default applied: the call needs a titanium alloy sheet (Cosmonautics, Act 9), as the
   Walker's ranging charge did. Or keep it to nethersteel only (motes were dropped, #533 call 2).
