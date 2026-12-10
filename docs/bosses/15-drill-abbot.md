# The Drill Abbot

> **Superseded (2026-12-03).** Ian found the old Act 9 trio flat and, by his cards, replaced it with a new one: this rung is now the Iron Harrier, [15-iron-harrier.md](15-iron-harrier.md). This plan and its model stay only until the Concord Engine is re-planned (#2074) and the old assets are retired (see the README roster).

**Rung / act / level band:** rung 9 (second wave, any order with the Siege Loom and the Cannon Walker) / Act 9 /
levels 75–85. **Fight:** 4 minutes (3.5 for a skilled group, 5 for a scraping win), 2 phases (3 in Dissonant).
**Status:** new (#563); model, skin and clips built (GeckoLib, 2026-12-03) with its Lay-brother's, no fight code
yet.
**Signature verb:** dig in: the spoil deck is the one arena floor on the ladder built to be dug, so cut a trench down
to the plate across the Abbot's Undercut; the plume breaks into the open trench, the drill stalls in the floor, and
the gearbox opens.
**Lever (a condition, #1130):** the drill stalls when the plume meets open space across its Undercut, i.e. the spoil
above the plate is gone on its line. A pickaxe and shovel are one road; a Create drill contraption, explosives or
artillery, or a breaking spell are others. The deck records removed spoil, not who removed it.

## Who it is

The Drill Abbot kept the delving house, the order's mining chapter. It bored the shafts the order drew Resonance
from, and it counted fathoms the way other abbots count prayers. When the order put its war engines to sleep, the
Abbot was laid in the bay under its own hangar deck, with its drill still seated in the keel. The Second Starfall
shook it awake, and it does what it was built for: it digs, and whatever stands between it and stone is stone.
(Ledger margin, beside the hangar plan: "It bores by bite. Give it open air under the floor and it bites on
nothing. Keep a spade on the deck.")

## Summon and arena

**Where.** The Delving House, the Abbot's buried hangar 40 blocks under the Tusk Steppe (one of the three hangars in
`docs/inspiration/2026-11-29-acts-5-onward.md`). It stays sealed until a hangar key is cast from Resonant motes at
its Cast Lock; the lock opens a spiral ramp down to the deck.

**Summon.** A **Tally Chain**: drill bits strung on brass wire like beads (Resonant motes, drill carbide bits from
hangar-muster crews, a CelesTech optic lens), set in the lectern at the deck's centre. The lectern sinks, the deck
cracks in a star from the centre over 60 ticks, and the Abbot bores up through it (the intro, 100 ticks, during
which it takes no damage and deals none). The shock shakes the deck's spoil level, so any trench dug before the
summon fills during the intro: the digging happens in the fight.

**Shape.** One round shaft, three floors, all inside a hangar-plate wall:

| Floor | Phase | Size | Height | What is on it |
| --- | --- | --- | --- | --- |
| The deck | 1 | radius 20 (41 across) | 22 to the ceiling | Eight carbide ribs, 3×3, floor to ceiling, at radius 15, every 45°. Lectern pad 5×5 at the centre. Floor is packed drill spoil, 2 deep, over hangar decking |
| The undercroft | 2 | radius 20 | 9 below the deck | The same eight ribs continue down; four short ribs (3×3, 6 tall) at radius 7. Low choir walls (1 tall, 5 long) between them. Floor is drill spoil, 2 deep, over keel plate |
| The sump | 3 (Dissonant) | radius 15 (31 across) | 6 below the undercroft | Bare round pit; floor is spoil, 2 deep, over keel plate |

**Arena rule.** The hangar wall, the ribs, the decking and the keel plate cannot be mined while the fight runs
(break events in the arena volume are cancelled for players; only the Abbot breaks decking). The spoil can: any
shovel digs it (an on-band shovel takes about 4 ticks a block), down to the plate and no further. The fight is about
that layer. The Abbot's drill runs its Undercut through the spoil just above the plate, so a trench a player digs
**2 deep, down to the plate,** is open air in its path: when the plume reaches one, the drill bites on nothing and
**stalls**. Its own Undercut trenches are only 1 deep (the buckle heaves the top layer), so they never stall it.
The arena records which spoil blocks a player removed; each stall caves that stretch of trench (the 3 blocks the
plume broke into slump back to 1 deep), so a dug stretch is good for one stall. Spoil covers every floor except the
lectern pad and the rib bases, so there is always open ground to dig.

**Placed blocks** turn to loose spoil when placed and crumble after 200 ticks; the drill and the spoil throws
break them at once. You can drop an emergency step or a short wall, never a pillar, a bunker or a roof over a trench.

**Pillaring and digging in.** Digging in is the verb, so it is bounded rather than banned: the plate under the
spoil stops every hole at 2 deep, there is nothing to tunnel under (a block over a trench is a placed block and
crumbles), and a trench is cover only from the Censer Sweep and the Spoil Throw, never from the charge (below). The
ceiling is 22 above the deck and the ribs meet it, so there is no top to stand on. Anyone more than 5 blocks above the floor the Abbot stands on for 60 ticks (outside the descents) gets a
**spoil spout**: a churning circle under them for 25 ticks, then a column of spoil that knocks them down (10%).

**Leash.** The Abbot never leaves the shaft. If no player is within 32 blocks for 200 ticks, it walks to the
centre of its floor, re-seats its drill and heals 1% of max health a second until someone returns (as the Slag
Regent cools). Hollow seals the ramp door until the fight ends.

## Model

**Silhouette:** a hunched, hooded monk on tank treads, carrying a huge conical drill forward at chest height like
a crozier, a spoil hopper on its back like a pack, and (from phase 2) a censer swinging from its left hand.

**Size:** 4.75 blocks tall (76 px), 4.25 wide (68 px), 6.6 long with the drill (106 px). Drawn at 1 px = 1/16 block,
no renderer scale, so its texels match the blocks around it.

**Multipart, and why.** One vanilla AABB is a square column; this boss is a long box with a drill sticking out of
it and a weak point at its back. A square box either misses the drill or hits players two blocks behind the
model. So: the body entity (AABB 4.0 × 4.5 tall, treads and hull) plus two NeoForge `PartEntity` children:
**drill** (2.0 × 2.0 cube, centred 1.25 above the floor, 3.0 ahead of the hull front) and **gearbox** (1.5 wide ×
1.0 tall × 0.5, at the rear, 0.5–1.5 above the floor). Hitboxes then match what is drawn.

**Part tree** (box sizes w × h × d in pixels; pivots relative to the parent; root pivot at the floor).

```
root (0, 0, 0)
├─ tread_l      14×16×60, box from (18, 0, -30)                      pivot (25, 8, 0)
│  └─ wheel_l_0..3  3×12×12 each, outer face, at z -22, -8, 6, 20    pivot at each wheel centre (xRot rolls)
├─ tread_r      mirror of tread_l
├─ hull         36×18×52, box from (-18, 14, -26)                    pivot (0, 14, 0)
│  ├─ skirt_l   2×14×48 plate over the tread, hinged at its top      pivot (34, 32, 0)   (zRot lifts it)
│  ├─ skirt_r   mirror
│  ├─ gearbox   inside the rear: gear_a 12×12×2, gear_b 8×8×2,
│  │            core 6×6×6 (glow)                                    pivot (0, 23, 24)   (zRot turns the gears)
│  ├─ hatch     22×14×2 rear door                                    pivot (0, 30, 26)   (xRot -110 opens it)
│  ├─ drill_shaft 10×10×20 forward from the hull front               pivot (0, 20, -26)
│  │  └─ bit    rings 30×30×6, 24×24×6, 18×18×6, 12×12×6, 6×6×6,
│  │            tip 2×2×4; one 2×2×6 flute ridge per ring, stepping
│  │            round the corners so it reads as a spiral            pivot (0, 0, -20)   (zRot spins it)
│  └─ torso     30×22×26                                             pivot (0, 32, -6)   (rest xRot +20: hunched)
│     ├─ hood   24×20×22, brim 26×4×4 across its front,
│     │         face recess 16×12×1 (dark)                           pivot (0, 22, -8)
│     │  └─ lantern  6×6×6 (glow) behind an 8×8×1 lens              pivot (0, 10, -11)  (yRot/xRot aim)
│     ├─ hopper 22×12×14 open-topped, spoil fill 20×2×12             pivot (0, 20, 13)   (xRot tips to throw)
│     ├─ arm_r  shoulder 10×10×10, forearm 8×16×8 gripping the shaft pivot (-15, 18, -6)
│     └─ arm_l  shoulder 10×10×10, forearm 8×16×8, hand 8×6×8        pivot (15, 18, -6)
│        └─ chain_0..5  2×2×6 links, each pivoted at its top         chain_0 pivot (0, -6, 0)
│           └─ censer   10×12×10, cap 12×3×12, four 2×6 slits (glow) pivot at chain_5's foot
```

The drill bit's centre sits 20 px (1.25 blocks) up: chest height on a standing player, so the line on the floor and
the thing that hits you agree. Until phase 2 the censer hangs latched at the hip (chain_5 pinned to the hull).

**Texture:** 256×256, Box UV. **Palette (Acts 8–9):** enamel white plates aged to ivory and chipped to grey primer
at the edges; tarnished chrome on the drill rings and tread wheels; deep-space violet on the lens glass and the hood
lining; carbide grey-black on the bit; rust-brown spoil in the hopper. **Glow layer:** the lantern and the gearbox
core in Resonance's soft blue-white; the censer slits in ember orange; the bit's flute ridges glow orange only while
the drill spins (a second glow texture switched on by the synced `SPINNING` flag).

```
            ___
          _/   \___          hood + lantern (violet lens, blue-white light)
   [hop]_|  (o)    |
   |____|  torso   |\__
   |       hull        |==[shaft]=<<<<|>    drill bit at chest height
   |_[hatch]___________|
    (o)(o) treads (o)(o)
```

**Lay-brother** (the add, below): 24 px tall. Robe 10×16×8, hood 8×8×8 with a 2×2×1 glow eye, one roller 8×4×6 under
the robe, a hand drill arm 4×4×10 ending in a 4/3/2 px stepped bit. 64×64 texture, same palette.

**Built 2026-12-03** on the GeckoLib pipeline ([README § Building a boss's look](README.md#building-a-bosss-look-geckolib-2026-12-03)): the rig is `tools/textures/boss_drafts/drill_abbot_rig.py`
(it writes the Lay-brother too), its clips, springs, hangs and effects `drill_abbot_moves.py`; `bosses.py --only drill_abbot` bakes them into Exile Frontier (`geo/entity/drill_abbot.geo.json`, `animations/entity/drill_abbot.animation.json`, `textures/entity/drill_abbot.png` with its `_glowmask` and `_cracks`),
and `lay_brother`'s beside it. The right hand never leaves the drill's grip (the moves solve the arm to it), and the
censer's chain is six pendulums (`hangs`), so it trails every lurch. Clips: `idle`, `roll`, `mark`, `spin_up`,
`spin`, `charge`, `undercut`, `stall`, `tear_free`, `tread_pivot`, `spoil_throw`, `censer_raise`, `censer_sweep`,
`descent`, `burrow`, `surface`, `summon`, `death`; the Lay-brother's `idle`, `walk`, `tamp`, `drill`, `death`. **The
game's model still owes** (`DrillAbbotGeoModel`): the cleats (`tread_*_top` / `_bottom`) slid by the distance rolled,
modulo their 6 px spacing; `bit_flutes` lit only while the bit spins; `arm_l`'s chain and censer hidden until phase 2;
the `lantern` aimed at its target.

## Animations

Server-driven: entity events for one-shots (vanilla 4 for the melee, Frontier's own from 70), synced data for
held states (`PHASE`, `ACTION`, `SPINNING`, `STALLED`), so every client sees each tell on the same tick.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 80 loop | hood sways 2°, hopper spoil settles, lantern sweeps ±15° |
| roll | limb swing | loop | wheels roll, skirts bob 1 px |
| mark | event 70 | 20 | lantern swings to the target and holds; hood dips 10° |
| spin_up | `SPINNING` on | 30, then loop | bit spins up (zRot to 720°/s), torso leans 10° lower, flutes glow |
| charge | `ACTION` = CHARGE | held | treads at speed, skirts flared back 15°; the shaft pitches down 30° for the 3 ticks it crosses a trench |
| stall | event 73, `STALLED` on | 10 + held | from the undercut pose, the buried bit lurches 2 px deeper and stops dead, body tips forward 3°, hatch swings open, gears turn |
| tear_free | event 74 | 20 | treads spin in place, skirts lift, body rocks 4 px, drill wrenches up out of the floor |
| tread_pivot | event 4 | 20 tell + 10 | skirts lift on both sides, treads counter-rotate, body yaws 90° |
| spoil_throw | event 75 | 20 tell + 10 | hopper tips back 40°, arms brace |
| undercut | event 76 | 15 | drill swings down 35° and buries its tip in the floor |
| censer_raise | event 77 | 25 | arm_l lifts overhead, chain hangs straight, censer slits brighten |
| censer_sweep | event 78 | 40 | arm_l circles 360°, chain links trail 10° each |
| descent | event 79 | 160 | drill points straight down, whole model sinks 9 blocks with the deck |
| burrow / surface | event 80 / 81 | 30 / 20 | body sinks into spoil to the lantern; rises drill-first |
| death | vanilla 3 | 60 | stalls one last time in the keel, bit winds down over 40 ticks, lantern fades, hatch falls open |

## Attacks

Health shares are of an on-band player's health with on-band armour. Ticks are from the start of the tell. Every
Abbot hit also gives the player hit 30 ticks of **grace** from the Abbot and its adds, so no combination chains.

**Damage taken.** The hull takes 25% of damage. The gearbox, while stalled, takes 200%. Outside a stall the gearbox
is shut and counts as hull. The gearbox faces the rear and sits low, so arrows, spells and thrown blades hit it from
anywhere in a 120° cone behind the Abbot: a stall rewards every role, not only melee, and someone has to dig.

### Phase 1: the deck (100% to 50%)

The Abbot rolls slowly (0.18 blocks/tick) and cycles: an Undercut every 200 ticks, with two of the other three
attacks between (a Bore Charge in at least every second gap).

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Undercut** (the verb) | The drill swings down into the deck (15 ticks), grinding moves underfoot, and a dust plume travels along the floor toward one player at 0.6 blocks/tick, straight, aim locked at the plant | 20 ticks behind the plume's front, the spoil along its path buckles up 3 wide: a knock-up. It leaves a trench 3 wide, 1 deep, up to 20 long. If the plume's front reaches a player-dug trench 2 deep (down to the plate), grit bursts out of the trench wall, the plume and the buckle stop there, and the drill **stalls** in the floor for 100 ticks, hatch open; that stretch of trench caves to 1 deep | Sidestep the plume's line; the buckle follows the dust, never ahead of it. Bait: dig a trench to the plate across the line between you and the Abbot (3 long is enough) and stand behind it. Everyone else heads for the rear | 20% |
| **Tear free** | 60 ticks into a stall, the treads grind in place and the skirts lift (20 ticks) | It rips its drill out of the floor; everyone within 3 blocks of its rear is pushed 6 blocks back | Leave the rear on the grind; you have had 80 ticks of open gearbox | 10% |
| **Bore Charge** | Mark: the lantern turns on one player and a single low chant note sounds (20 ticks). Spin-up: the bit whines up and a rust-red dust stripe 4 blocks wide is painted on the floor from the Abbot along its path, to the first rib or the wall (30 ticks). Aim locks when the stripe appears | It charges straight down the stripe at 1.0 block/tick, up to 26 blocks, and ends at the rib or wall with a 20-tick stagger (sparks, no hatch). The drill dips into every trench it crosses, so a trench in the stripe is no cover | The marked player has 30 ticks after the stripe to be 2.5 blocks clear of it (sprint covers 8). It is a dodge, nothing more: use the charge's end to get behind it for the next Undercut | 40%, knocked sideways out of the stripe |
| **Spoil Throw** | The hopper tips back with a clatter (20 ticks); as it fires, five dust circles (radius 2) appear where the rocks will land, 30 ticks of flight | Rocks land on the circles and leave 3×3×1 spoil heaps for 600 ticks. Up to two circles fall on dug trenches near players: a heap fills that stretch | Step out of the circle, or crouch in a trench under it: the rock breaks on the lip and hurts no one in the trench, but fills 3 blocks of it. Rocks never land inside an active charge stripe or within 3 blocks of the marked player | 15% each |
| **Tread Pivot** | Both skirts lift with a clank (20 ticks) | It spins 90° on its treads; anyone within 3 blocks of either flank is thrown 5 blocks | Do not loiter at the sides; front and rear are safe from this one | 20% |

Combination pressure in phase 1 comes from the floor: spoil heaps fill the trenches you dug, the Abbot's own 1-deep
cuts look like trenches but never stall it, and a player with a shovel out is not hitting the gearbox and may have a
stripe coming.

### Transition: the Descent (at 50%)

Described under The memorable moment. 160 ticks; the Abbot takes no damage and deals none; fall damage is off in
the arena for 200 ticks from its start; then 60 ticks of quiet while it re-seats its drill.

### Phase 2: the undercroft (50% to 0%)

Faster (0.22 blocks/tick); stalls are 80 ticks; the censer comes off the hip; Lay-brothers arrive 200 ticks in.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Forked Undercut** (the verb) | As Undercut, and where the plume splits (10 blocks out) a spray of grit marks the fork 20 ticks before the branches buckle | The plume forks into a Y; both branches buckle and leave 1-deep trenches in the spoil. If either branch, or the stem, reaches a player-dug trench to the plate, the whole drill stalls for 80 ticks, hatch open | Sidestep the stem, then the branch coming your way; the fork mark shows both lines. Bait: a dug trench across the stem catches it before it forks | 20% |
| **Double Bore** | As the Bore Charge, but the mark plays two chant notes, not one (20 ticks), and the same 30-tick stripe | Charge as before, then it marks again at once (20 ticks) and charges a second stripe (30 ticks). Both end in a stagger, never a stall | Two notes means two charges: after the first, look for the second stripe, not the gearbox | 40% each, grace between |
| **Censer Sweep** | The censer rises overhead with a chain rattle and a rising hiss (25 ticks) | The censer circles once in 40 ticks at 3 to 8 blocks out, 1 to 2.5 blocks above the floor, trailing hot grit | Stand within 2.5 blocks (under the chain), beyond 8, or crouch in any trench, dug or cut (a crouched player in a 1-deep trench is below the band) | 30% and 60 ticks of fire |
| **Spoil Throw** | As phase 1 | Seven rocks; same rules, up to three on dug trenches | As phase 1 | 15% each |
| **Lay-brothers** | Two climb out of the newest trench's ends with a rattle of hand drills (20 ticks before they move) | Each walks to the nearest player-dug trench and tamps it full of spoil over 80 ticks (the fill rises in three stages). A filled trench does not stall the plume | Kill them (two on-band hits each), or dig the fill out again (it is loose spoil). They are slow (0.15) | 8% from a hand drill |

**Full office (20% to 0%).** No new attack: the Abbot now follows every Double Bore with a Censer Sweep, and
Lay-brothers come three at a time. The way out: the second charge always ends against a rib or the hangar wall,
so the open floor behind it is more than 8 blocks from the censer for anyone who did not chase it, and any trench is
a crouch away for anyone who did.

### Phase 2's look

The undercroft is the order's old choir: rib lanterns at light 12, the Abbot's own lantern sweeping, choir walls
breaking up the floor, and the hole in the ceiling where the deck was, with the stumps of its trenches hanging.

## The memorable moment

**The Descent.** At half health the Abbot breaks off whatever it is doing, rolls to the centre (or stops where it
is, if a player blocks it, which costs it nothing), points its drill straight down and intones one long chant
note. Then it drills into the keel. For 100 ticks the deck comes apart from the centre outward, and it breaks
**along the trenches of phase one, the ones the group dug and the ones it let the Abbot cut**: those plates go first, as falling-block entities that
drop away under the players' feet, then the plates between them, ring by ring, until only the eight ribs stand.
Everyone falls 9 blocks onto 2 blocks of spoil with the plates crashing down around them (the plates fall under
players, never onto them), lit by the Abbot's lantern spinning in the dust. The Abbot lands last, drill-first,
and the censer unlatches from its hip with a clang. A group that dug only where it meant to gets a tidy collapse
from the centre; a group that trenched the whole deck, or let the Abbot carve it up, watches the floor go out from
under them in strips. Either
way it is free, and nobody forgets the first time.

**Built from:** an `ArenaStage` that removes the deck's blocks in a scheduled order (trench blocks first, then
rings by distance from the centre), spawns cosmetic falling plates, and holds a fall-cushion flag on the arena
volume. The Abbot is invulnerable and silent apart from the chant for the 160 ticks.

The intro (it bores up through the lectern) and the death (it stalls in the keel one last time, the bit winds
down, the hatch falls open and the Abbot Core is in the gearbox) bracket it.

## Difficulty and fairness

**A first attempt.** Groups spend phase one chasing the Abbot and hitting the hull for a quarter damage, stall it by
accident twice when a plume happens to run into a hole someone dug to hide from the rocks, and reach the Descent at
about three minutes with flasks spent. In phase two they die three ways: dodging the first stripe of a Double Bore
into the second; standing on a filled trench 4 to 7 blocks out, digging it clear, when the censer rises; and getting
penned by spoil heaps and choir walls with a stripe coming. An on-band four usually loses.

**Mastery.** Someone keeps a shovel on the hotbar. When the drill plants, the player it aims at already has a short
trench to the plate between them and the Abbot, or digs one on the 15-tick plant; everyone else is behind the Abbot
when it stalls. A skilled group stalls about 8 of 10 Undercuts, kills brothers on sight, digs only where it means
to so the Descent is tidy, and finishes in about 3.5 minutes with most of its damage taken from spoil rocks. Health
budget: the boss holds about 150 seconds of a four-player on-band group's full damage against an unarmoured target.
A stall gives about 10 of those seconds; hitting the hull between stalls gives about 1. A group that stalls half its
Undercuts runs a minute longer, and that minute is where it dies.

**Why each death is your own.** Every big hit has a mark, a sound and a stripe, line or circle on the floor first;
the same tell always means the same attack and the same timing (mark 20, stripe 30, plant 15, every time). Aim
locks when the telegraph appears and nothing curves. The stripe is exactly the body's width, and the drill part is
exactly where the bit is drawn. The stall rule never changes: a player-dug trench to the plate stops the plume, a
1-deep cut never does, and you can see the depth. Grace after every hit means no attack can chain into another.
Quiet tuning the player never sees: the Abbot prefers to mark or plume the player targeted least recently, and
among those, one with a dug trench between them and it, so baiting is always possible and nobody is singled out.

**The hardest combination and its way out.** Full office in phase two: a Double Bore, followed by a censer sweep,
with seven rocks in the air, the trench you dug being tamped full by a brother. Way out: rocks never land in a
stripe or near the marked player; the censer's band is 3 to 8 blocks from where the charge ended, and the charge
ended at the far side of the room from where it started, so the open floor you dodged into is safe; any trench,
dug or cut, is a crouch away if you are caught inside the band.

## Adds

**Lay-brothers**, the delving house's drill monks (phase two and three only). Two per Forked Undercut, three in full
office; at most 4 alive with four players (2 solo, 6 with eight). Each fills one dug trench and then wanders toward
the nearest player. They die in two on-band hits, take no damage modifiers, and drop nothing but spoil.

## Resonance modes

**Dissonant: the Second Descent (at 25%).** The same scene, smaller: the undercroft's spoil drains into the sump
like sand in a glass over 80 ticks, everyone slides 6 blocks down the funnel unhurt, and the Abbot goes under the
floor. Phase three's attacks:

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Breach** | A churning circle (radius 3) of spoil under one player and one chant note (30 ticks); the circle is where they stood when it appeared | It erupts drill-first through the circle | Step off the circle (3 blocks) | 35% and a knock-up |
| **Fin run** (the verb, under the floor) | Its drill tip and lantern break the surface with a grinding hiss and a dust line is drawn ahead along its run (20 ticks before it moves) | It travels under the floor along that straight line; the fin strikes anyone it passes. If the fin reaches a player-dug trench to the plate, it breaks out into it and stalls half out of the floor for 60 ticks, hatch up | Watch the fin; it moves at 0.4 and never turns mid-run. Bait: dig across the dust line at least 10 blocks ahead of it (a 3-long cut to the plate takes about 25 ticks, in which the fin covers 10 blocks) | 15% |
| **Undertow** | Spoil particles start flowing toward the fin (20 ticks) | For 60 ticks the floor drags everyone 0.06 blocks/tick toward it | Keep walking away (walking is 3.5× the drag). Never on a player who is circled by a Breach | none |
| **Spoil geysers** | Six circles (radius 1.5) bubble (25 ticks) | Columns of spoil burst up | Step out | 15% |

Each dug stretch caves after one stall, as above. **Dissonant-only modifier drop: Undermine.** A Tinkers modifier for
shovels and mattocks: dig out a block an enemy is standing on and it loses its footing, held in place for 20 ticks
(8-second cooldown per target; bosses for 5 ticks). The Abbot's own lesson, handed back.

**Hollow: dig the same trench twice and it fills it.** The Abbot remembers every spot where a trench stalled it (per
floor). Re-dig a trench through a remembered spot and the next plume or fin run aimed across it is preceded by a
Spoil Throw at that trench: the usual hopper tell and circles, 20 ticks before the plant, and the rocks fill it, so
the plume runs on. Each spot is good for one stall: the group has to dig new ground every time, and by the end of a
floor the spoil is a map of where digging no longer works.

## Drops

- **Abbot Core** (opens, with the Loom and Walker Cores, CelesTech's space tier): one per player present on their
  first kill, one per kill after.
- **Drill carbide**, a Tinkers head material (first kill 8 ingots, repeat 4). Its one role, the trait **Drive**: each
  block mined in a straight line from the last mines 15% faster, to +90% at six; turning or stopping resets it. The
  tunneller's metal: no other material rewards a straight bore.
- **Trophy part:** the **crown bit**, a Tinkers pickaxe head cast in drill carbide with the Abbot's stepped-cone look
  (first kill only).
- **Apotheosis gems:** one mythic gem; 25% for an ancient gem instead (rarity ancient starts at 75).
- **Coins:** Exile Core platinum, 6 on the first kill, 3 after.
- Recurrence kills drop nothing, as for every boss.

## Sound

| Event | What it is like |
| --- | --- |
| `drill_abbot.intone` | One low plainchant note from the hood: the mark. Two in quick succession for a Double Bore |
| `drill_abbot.spin_up` | A rising drill whine over 30 ticks, ending at a steady scream |
| `drill_abbot.charge` | Tread roar under the whine |
| `drill_abbot.stall` | The underfoot grind breaking into open air: a burst of grit, a sudden empty whine, then a dead stop and a heavy clunk |
| `drill_abbot.hatch` | A hatch clanking open on a hiss of steam; gears ticking behind it |
| `drill_abbot.tear_free` | Treads grinding in place, rising |
| `drill_abbot.undercut` | A grind that comes from under the player's feet, moving |
| `drill_abbot.buckle` | Plates bending and bursting up |
| `drill_abbot.hopper` | Rocks clattering in a tipping hopper; a whump on landing |
| `drill_abbot.pivot` | Two skirt plates clanking up, then a tread squeal |
| `drill_abbot.censer` | Chain rattle and a hiss that rises; a heavy whoosh on each quarter turn |
| `drill_abbot.descent` | One long chant note held under a cascade of cracking plate |
| `drill_abbot.burrow` / `.breach` | Spoil hissing like sand; a muffled thump and an eruption |
| `drill_abbot.death` | The drill winding down over two seconds, the chant stopping mid-note |
| `lay_brother.ambient` / `.pack` | A small hand drill; spoil being tamped |
| `drill_abbot.cave` | A trench wall slumping in after a stall, or a heap landing in a trench |

## Build plan

**Classes** (`com.cybersicilian.exile_frontier.boss.abbot`):
- `DrillAbbotEntity`: the body, phase and action machine, synced `PHASE`, `ACTION`, `SPINNING`, `STALLED`, the leash.
- `AbbotPart`: the drill and gearbox `PartEntity`s, each with a damage multiplier the body sets per state.
- `Undercut`: plans the plume (locked origin and line, the fork for phase 2), walks its front block by block, and
  stalls when the next block is a player-dug trench to the plate; caves that stretch. `BoreCharge` (stripe to the
  first rib or wall, stagger, dips over trenches), `SpoilThrow` and `FinRun` likewise, one small class per attack.
- `DelvingHouseArena`: the three floors, the diggable spoil layer and its dug-block record (who removed each block,
  which spots stalled it), the brothers' fill, the placed-block rule, the intro re-level, the Descent schedule.
- `LayBrotherEntity`, `TallyChainItem`, carbide rib / hangar decking / keel plate / drill spoil blocks.
- Client (on the art branch pattern): `DrillAbbotModel`, `DrillAbbotAnimations` (built with `Keys`),
  `LayBrotherModel`, renderers with glow layers.

**Data:** the Delving House structure (three NBT pieces, one per floor), the hangar's Cast Lock entry, loot tables
(first kill and repeat), `sounds.json`, lang, the drill carbide Tinkers material and Drive trait, the Undermine modifier,
the bestiary page JSON (name and sketch; habitat "the Delving House, under the Tusk Steppe"; level 80; drops;
weakness "stalls when its undercut breaks into a dug trench; gearbox takes double"; the Ledger margin line). Ledger row in `bosses.csv` if bosses get
rows there.

**Reuse from the built bosses:** the boss bar, leash and home-heal from `SlagRegentEntity`; the phase-threshold
pattern (half, and a quarter when `Resonance.dissonant`); `Recurrence.TAG` for no drops; `Resonance.bossFell` on death; the
art branch's entity-event animation states and `Keys`.

**Should become shared boss primitives, not live here:**
- **Ground telegraph shapes**: stripe (line with width), circle, ring, Y-fork, with a fixed lead time, drawn as
  particles from synced data. The Slag Regent's ring and the Keeper's pour lines are the same idea.
- **Phase machine**: thresholds, Dissonant third phase, invulnerable transition windows, as data.
- **Weak-point parts**: multipart `PartEntity` hitboxes with per-state damage multipliers.
- **Player grace**: 30 ticks of immunity from one boss and its adds after a hit.
- **Arena volume rules**: no mining, placed blocks crumble after N ticks, anti-pillar spout, fall cushion, Hollow seal.
- **Diggable arena layer**: an exception to no-mining for one block type down to a set depth, with a record of who
  removed each block (player, boss, add) that attacks can query, re-levelled at summon and restored after; reusable
  for any fight about reshaping the floor.
- **ArenaStage**: scheduled removal and swap of arena blocks (the Descent), restorable after the fight.
- **Hollow place memory**: a set of spots that worked against the boss, which it answers next time (the Mossback
  Engine's pier memory is the same shape).

**GameTests:**
1. An Undercut whose line crosses a player-dug trench to the plate stalls there for 100 ticks and opens the gearbox,
   and that stretch caves to 1 deep; a 1-deep player cut or an Abbot-cut trench does not stall it.
2. Aim locks: a target that moves after the plant or the stripe does not change the path. A Bore Charge ends at a
   rib or wall in a 20-tick stagger and never opens the hatch.
3. A brother-filled trench does not stall; digging the fill out restores it. Trenches dug before the summon are
   filled by the end of the intro.
4. Spoil rocks never land inside the active stripe or within 3 blocks of the marked player (fuzzed over 500 throws);
   a player crouched in a trench under a circle takes no damage and the trench fills 3 blocks.
5. Damage: hull 25%, gearbox 200% only while `STALLED`.
6. Grace: a player hit by a charge takes no Abbot damage for 30 ticks.
7. The Descent at 50%: invulnerable for 160 ticks, no fall damage for 200, deck removed trench-first (dug and cut).
8. Placed blocks crumble after 200 ticks; mining ribs, decking or plate fails during the fight; spoil digs only
   down to the plate.
9. Leash: no player within 32 for 200 ticks and it walks home and heals.
10. Dissonant: phase three at 25% only in Dissonant, and a fin run stalls in a dug trench; Hollow: re-digging a spot
    that stalled it draws a filling Spoil Throw before the next plume crosses it.
11. Every attack's tell lasts the same ticks every time (assert the `ACTION` timeline).

**Group size** (health ×(1 + 0.75 × (players − 1))): solo — rocks 3, no fork on Undercut, Double Bore stays single,
brothers cap 2, every mark is on you, stalls last 20 ticks longer (one player both digs and hits). Eight — rocks 9,
Double Bore becomes triple in full office, brothers cap 6, and each Undercut sends two plumes at two players (either
one stalling stalls the drill).

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Recurrence: stamp a one-floor Delving House.
- Hull damage outside a stall: 25% (stalling is the fight).
- The Descent: the whole deck falls.

The questions as the planning pass left them:

1. **The Recurrence.** Its arena is open sky, and this fight needs a spoil floor over plate and a deck to drop.
   Options: (a) `ArenaStage` stamps a one-floor Delving House (spoil deck and ribs, no Descent) at the Recurrence
   arena and restores it after; (b) in the Recurrence the ground around it turns to spoil 2 deep over plate as it
   surfaces and phase two happens on the same floor; (c) the run walks the group to the hangar for this rung.
2. **How hard the verb is enforced.** Hull at 25% makes stalling the fight (a group that never digs can barely win);
   hull at 50% makes stalling a big bonus, and the fight is friendlier to groups who struggle with digging under
   pressure. 25% is written here.
3. **The fall.** The whole deck goes (written here: everyone drops together, no one can stay up and shoot down), or
   a 2-block ledge stays round the rim so players drop when they choose, with the anti-pillar spout covering anyone
   who stays up.
